package com.example.update

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.StatFs
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class InstalledAppIdentity(
    val applicationId: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val apkSizeBytes: Long,
    val signingSha256: String,
    val sourceDir: String
)

data class BuildEnvironmentStatus(
    val availableRamMb: Long,
    val totalRamMb: Long,
    val freeStorageMb: Long,
    val hasLocalJavac: Boolean,
    val hasLocalGradle: Boolean,
    val canCompileLocally: Boolean,
    val honestExplanation: String
)

data class ApkVerificationResult(
    val fileName: String,
    val localApkFile: File,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val signingSha256: String,
    val packageMatches: Boolean,
    val signatureMatches: Boolean,
    val isUpgrade: Boolean,
    val safeToInstallInPlace: Boolean,
    val message: String
)

object ApkUpdateManager {

    fun getInstalledIdentity(context: Context): InstalledAppIdentity {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val info = pm.getPackageInfo(context.packageName, flags)
        val verCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else {
            @Suppress("DEPRECATION") info.versionCode.toLong()
        }
        val sha256 = extractSignatureSha256(info)
        val apkFile = File(info.applicationInfo?.sourceDir ?: "")

        return InstalledAppIdentity(
            applicationId = info.packageName,
            versionName = info.versionName ?: "1.0.0",
            versionCode = verCode,
            minSdk = info.applicationInfo?.minSdkVersion ?: 24,
            targetSdk = info.applicationInfo?.targetSdkVersion ?: 37,
            apkSizeBytes = if (apkFile.exists()) apkFile.length() else 0L,
            signingSha256 = sha256,
            sourceDir = apkFile.absolutePath
        )
    }

    fun checkBuildEnvironment(context: Context): BuildEnvironmentStatus {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val stat = StatFs(context.filesDir.absolutePath)
        val freeStorageMb = (stat.availableBlocksLong * stat.blockSizeLong) / (1024L * 1024L)
        val availRamMb = memInfo.availMem / (1024L * 1024L)
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)

        val hasJavac = commandExists("javac")
        val hasGradle = commandExists("gradle")
        val canCompile = hasJavac && hasGradle && freeStorageMb > 2048

        val explanation = if (canCompile) {
            "Local Java/Gradle tools detected."
        } else {
            "Full Gradle/Kotlin APK compilation is NOT installed inside this device environment (${totalRamMb} MB RAM). Compile signed APK updates via Android Studio / PC / CI, then import the APK here for signature verification & in-place install."
        }

        return BuildEnvironmentStatus(
            availableRamMb = availRamMb,
            totalRamMb = totalRamMb,
            freeStorageMb = freeStorageMb,
            hasLocalJavac = hasJavac,
            hasLocalGradle = hasGradle,
            canCompileLocally = canCompile,
            honestExplanation = explanation
        )
    }

    suspend fun backupWorkspaceZip(workspaceDir: File, backupsDir: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                backupsDir.mkdirs()
                val outZip = File(backupsDir, "sonic_workspace_backup_${System.currentTimeMillis()}.zip")
                ZipOutputStream(FileOutputStream(outZip)).use { zos ->
                    workspaceDir.walkTopDown().filter { it.isFile }.forEach { f ->
                        val rel = f.relativeTo(workspaceDir).path
                        zos.putNextEntry(ZipEntry(rel))
                        f.inputStream().use { it.copyTo(zos) }
                        zos.closeEntry()
                    }
                }
                outZip
            }
        }

    suspend fun verifyCandidateApk(
        context: Context,
        sourceUri: Uri,
        displayName: String,
        updatesDir: File
    ): Result<ApkVerificationResult> = withContext(Dispatchers.IO) {
        runCatching {
            updatesDir.mkdirs()
            val copy = File(updatesDir, "candidate_${System.currentTimeMillis()}.apk")
            context.contentResolver.openInputStream(sourceUri)?.use { inp ->
                FileOutputStream(copy).use { out -> inp.copyTo(out) }
            } ?: error("Unable to read selected APK stream.")

            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
            @Suppress("DEPRECATION")
            val candidateInfo = context.packageManager.getPackageArchiveInfo(copy.absolutePath, flags)
                ?: error("Selected file is not a valid Android APK package.")

            val installed = getInstalledIdentity(context)
            val candVerCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) candidateInfo.longVersionCode else {
                @Suppress("DEPRECATION") candidateInfo.versionCode.toLong()
            }
            val candSha = extractSignatureSha256(candidateInfo)
            val pkgMatches = candidateInfo.packageName == installed.applicationId
            val sigMatches = candSha.isNotBlank() && candSha == installed.signingSha256
            val isUpgrade = candVerCode >= installed.versionCode
            val safe = pkgMatches && sigMatches && isUpgrade

            val msg = when {
                !pkgMatches -> "Blocked: applicationId mismatch (${candidateInfo.packageName} ≠ ${installed.applicationId}). In-place updates require identical applicationId."
                !sigMatches -> "Blocked: signing certificate SHA-256 mismatch. Android will reject this update to protect user data. Do NOT uninstall unless you export a backup first."
                !isUpgrade -> "Blocked: versionCode ($candVerCode) is older than installed (${installed.versionCode})."
                else -> "Verified compatible in-place update! Ready to launch Android Package Installer."
            }

            ApkVerificationResult(
                fileName = displayName,
                localApkFile = copy,
                packageName = candidateInfo.packageName,
                versionName = candidateInfo.versionName ?: "?",
                versionCode = candVerCode,
                signingSha256 = candSha,
                packageMatches = pkgMatches,
                signatureMatches = sigMatches,
                isUpgrade = isUpgrade,
                safeToInstallInPlace = safe,
                message = msg
            )
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else true
    }

    fun openInstallUnknownAppsSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
        }
    }

    fun launchSystemInstaller(context: Context, apkFile: File): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun validateProjectFiles(workspaceDir: File): List<Pair<String, Boolean>> {
        val checks = mutableListOf<Pair<String, Boolean>>()
        val files = workspaceDir.walkTopDown().filter { it.isFile }.toList()
        checks.add("Workspace contains readable files (${files.size} found)" to files.isNotEmpty())
        val jsonFiles = files.filter { it.extension.equals("json", true) }
        var jsonValid = true
        jsonFiles.forEach { jf ->
            if (runCatching { org.json.JSONObject(jf.readText()) }.isFailure &&
                runCatching { org.json.JSONArray(jf.readText()) }.isFailure
            ) jsonValid = false
        }
        checks.add("JSON configuration syntax valid (${jsonFiles.size} file(s))" to jsonValid)

        val ktFiles = files.filter { it.extension.equals("kt", true) }
        val bracesOk = ktFiles.all { f ->
            val t = f.readText()
            t.count { it == '{' } == t.count { it == '}' }
        }
        checks.add("Kotlin brace balance check (${ktFiles.size} file(s))" to bracesOk)
        checks.add("Manifest present in workspace (AndroidManifest.xml)" to files.any { it.name == "AndroidManifest.xml" })
        return checks
    }

    private fun extractSignatureSha256(info: android.content.pm.PackageInfo): String {
        val sigBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val si = info.signingInfo ?: return ""
            val sigs = if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory
            sigs?.firstOrNull()?.toByteArray() ?: return ""
        } else {
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()?.toByteArray() ?: return ""
        }
        return runCatching {
            val md = MessageDigest.getInstance("SHA-256")
            md.digest(sigBytes).joinToString(":") { "%02X".format(it) }
        }.getOrDefault("")
    }

    private fun commandExists(cmd: String): Boolean {
        return runCatching {
            val path = System.getenv("PATH") ?: return false
            path.split(":").any { dir -> File(dir, cmd).canExecute() }
        }.getOrDefault(false)
    }
}
