package com.example.dpi

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader


enum class ShizukuStatus {
    NOT_INSTALLED,
    INSTALLED_NEEDS_BINDING,
    AUTHORIZED_READY
}

data class DpiCommandResult(
    val executed: Boolean,
    val verified: Boolean,
    val command: String,
    val adbFallbackCommand: String,
    val status: ShizukuStatus,
    val beforeDpi: Int,
    val afterDpi: Int,
    val message: String,
    val rawOutput: String = ""
)

object ShizukuDpiEngine {
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val SAFE_MIN_DPI = 200
    const val SAFE_MAX_DPI = 720
    private const val REQUEST_CODE = 7401

    @Volatile private var listenersRegistered = false

    /** Register once so the official provider-delivered binder is tracked for this process. */
    fun initialize() {
        if (listenersRegistered) return
        synchronized(this) {
            if (listenersRegistered) return
            runCatching {
                Shizuku.addBinderReceivedListenerSticky {
                    // Binder is now available. Status is always queried from the live API.
                }
                Shizuku.addBinderDeadListener {
                    // A subsequent checkStatus() will report that the service is unavailable.
                }
                listenersRegistered = true
            }
        }
    }

    fun checkStatus(context: Context): ShizukuStatus {
        if (!isShizukuInstalled(context)) return ShizukuStatus.NOT_INSTALLED
        return runCatching {
            if (!Shizuku.pingBinder()) return@runCatching ShizukuStatus.INSTALLED_NEEDS_BINDING
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                ShizukuStatus.AUTHORIZED_READY
            } else {
                ShizukuStatus.INSTALLED_NEEDS_BINDING
            }
        }.getOrDefault(ShizukuStatus.INSTALLED_NEEDS_BINDING)
    }

    /** Requests authorization from Shizuku itself. The callback reports the actual result. */
    fun requestAuthorization(
        activity: Activity,
        onResult: (granted: Boolean, message: String) -> Unit
    ) {
        initialize()
        if (!isShizukuInstalled(activity)) {
            onResult(false, "Shizuku is not installed. Install and start Shizuku first.")
            return
        }
        if (!runCatching { Shizuku.pingBinder() }.getOrDefault(false)) {
            onResult(false, "Shizuku service is not running. Start it in Shizuku, then tap Connect Shizuku again.")
            return
        }
        val alreadyGranted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        if (alreadyGranted) {
            onResult(true, "SONIC is already authorized by Shizuku.")
            return
        }

        val listener = object : Shizuku.OnRequestPermissionResultListener {
            override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                if (requestCode != REQUEST_CODE) return
                Shizuku.removeRequestPermissionResultListener(this)
                val granted = grantResult == PackageManager.PERMISSION_GRANTED &&
                    runCatching { Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }
                        .getOrDefault(false)
                onResult(
                    granted,
                    if (granted) "Shizuku authorization granted. SONIC is now authorized."
                    else "Shizuku authorization was denied or could not be verified."
                )
            }
        }

        runCatching {
            Shizuku.addRequestPermissionResultListener(listener)
            Shizuku.requestPermission(REQUEST_CODE)
        }.onFailure { error ->
            runCatching { Shizuku.removeRequestPermissionResultListener(listener) }
            onResult(false, "Could not request Shizuku permission: ${error.message ?: error.javaClass.simpleName}")
        }
    }

    fun isShizukuInstalled(context: Context): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        }.getOrDefault(false)
    }

    fun openShizukuApp(context: Context): Boolean {
        return runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE) ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun buildDensityCommand(densityDpi: Int): String = "wm density ${densityDpi.coerceIn(SAFE_MIN_DPI, SAFE_MAX_DPI)}"
    fun buildDensityResetCommand(): String = "wm density reset"
    fun buildSizeCommand(widthPx: Int, heightPx: Int): String = "wm size ${widthPx}x${heightPx}"
    fun buildSizeResetCommand(): String = "wm size reset"

    suspend fun applyDensity(
        context: Context,
        targetDpi: Int,
        applyResolution: Boolean = false,
        widthPx: Int = 0,
        heightPx: Int = 0
    ): DpiCommandResult = withContext(Dispatchers.IO) {
        val clamped = targetDpi.coerceIn(SAFE_MIN_DPI, SAFE_MAX_DPI)
        val before = DisplayMetricsReader.readCurrent(context)
        val commands = mutableListOf(buildDensityCommand(clamped))
        if (applyResolution && widthPx > 320 && heightPx > 480) commands.add(buildSizeCommand(widthPx, heightPx))
        val combined = commands.joinToString(" && ")
        val adbCmd = commands.joinToString(" && ") { "adb shell $it" }
        executeAndVerify(context, combined, adbCmd, before.densityDpi, expectedDpi = clamped)
    }

    suspend fun restoreDefault(
        context: Context,
        originalDpi: Int,
        restoreResolution: Boolean
    ): DpiCommandResult = withContext(Dispatchers.IO) {
        val before = DisplayMetricsReader.readCurrent(context)
        val commands = mutableListOf(buildDensityResetCommand())
        if (restoreResolution) commands.add(buildSizeResetCommand())
        val combined = commands.joinToString(" && ")
        val adbCmd = commands.joinToString(" && ") { "adb shell $it" }
        executeAndVerify(context, combined, adbCmd, before.densityDpi, expectedDpi = originalDpi)
    }

    private fun executeAndVerify(
        context: Context,
        shellCommand: String,
        adbFallback: String,
        beforeDpi: Int,
        expectedDpi: Int
    ): DpiCommandResult {
        val status = checkStatus(context)
        if (status == ShizukuStatus.AUTHORIZED_READY) {
            val execAttempt = runViaShizuku(shellCommand)
            // Read after a short command completion; DisplayMetricsReader reads the live system value.
            val after = DisplayMetricsReader.readCurrent(context)
            val verified = after.densityDpi == expectedDpi || kotlin.math.abs(after.densityDpi - expectedDpi) <= 2
            return DpiCommandResult(
                executed = execAttempt.first,
                verified = verified,
                command = shellCommand,
                adbFallbackCommand = adbFallback,
                status = status,
                beforeDpi = beforeDpi,
                afterDpi = after.densityDpi,
                message = when {
                    verified -> "Verified: display density is now ${after.densityDpi} DPI."
                    execAttempt.first -> "Command ran, but system reported ${after.densityDpi} DPI (expected $expectedDpi DPI)."
                    else -> "Shizuku command failed: ${execAttempt.second}"
                },
                rawOutput = execAttempt.second
            )
        }

        val after = DisplayMetricsReader.readCurrent(context)
        val reason = if (status == ShizukuStatus.NOT_INSTALLED) {
            "Shizuku is not installed. System-wide wm density requires Shizuku or ADB shell."
        } else {
            "Shizuku is not running or SONIC is not authorized. Connect Shizuku before applying DPI."
        }
        return DpiCommandResult(
            executed = false,
            verified = false,
            command = shellCommand,
            adbFallbackCommand = adbFallback,
            status = status,
            beforeDpi = beforeDpi,
            afterDpi = after.densityDpi,
            message = reason
        )
    }

    @Suppress("DEPRECATION")
    private fun runViaShizuku(command: String): Pair<Boolean, String> {
        return runCatching {
            if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                return@runCatching false to "Shizuku binder or authorization is unavailable"
            }
            val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
                ?: return@runCatching false to "Shizuku.newProcess returned null"
            val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
            val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
            val exitCode = process.waitFor()
            val output = buildString {
                if (stdout.isNotBlank()) append(stdout.trim())
                if (stderr.isNotBlank()) {
                    if (isNotEmpty()) append("\n")
                    append(stderr.trim())
                }
                if (isEmpty()) append("Exit code: $exitCode")
            }
            (exitCode == 0) to output
        }.getOrElse { error ->
            false to (error.message ?: error.javaClass.simpleName)
        }
    }
}
