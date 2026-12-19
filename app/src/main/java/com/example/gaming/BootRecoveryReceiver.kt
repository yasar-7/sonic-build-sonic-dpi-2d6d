package com.example.gaming

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.SonicDatabase
import com.example.data.SonicRepository
import com.example.dpi.ShizukuDpiEngine
import com.example.shortcuts.DpiNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = SonicRepository(context, SonicDatabase.getInstance(context).sonicDao())
                val settings = repo.getSettingsOnce()
                val backup = repo.getBackupOnce()
                if (settings.rebootRecoveryEnabled && backup != null && backup.gamingModeActive) {
                    val result = ShizukuDpiEngine.restoreDefault(
                        context = context,
                        originalDpi = backup.originalDensityDpi,
                        restoreResolution = backup.resolutionModified
                    )
                    if (result.verified) {
                        repo.saveBackup(
                            backup.copy(
                                gamingModeActive = false,
                                resolutionModified = false,
                                lastAppliedSummary = "Reboot recovery restored ${result.afterDpi} DPI",
                                lastAppliedAt = System.currentTimeMillis()
                            )
                        )
                    } else if (settings.notificationControlsEnabled) {
                        DpiNotificationManager.showControlNotification(
                            context,
                            currentDpi = result.afterDpi,
                            gamingActive = true
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
