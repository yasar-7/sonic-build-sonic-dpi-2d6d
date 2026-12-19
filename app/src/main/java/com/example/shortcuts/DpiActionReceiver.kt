package com.example.shortcuts

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.SonicDatabase
import com.example.data.SonicRepository
import com.example.dpi.ShizukuDpiEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DpiActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = SonicRepository(context, SonicDatabase.getInstance(context).sonicDao())
                val settings = repo.getSettingsOnce()
                val backup = repo.getBackupOnce() ?: return@launch
                val profiles = repo.getProfilesOnce()
                val selected = profiles.find { it.id == settings.activeProfileId }
                    ?: profiles.firstOrNull { !it.isDefault }
                    ?: profiles.firstOrNull()

                val res = when (action) {
                    ShortcutHelper.ACTION_GAMING -> {
                        val target = selected?.densityDpi ?: 480
                        ShizukuDpiEngine.applyDensity(
                            context, target,
                            selected?.applyResolution ?: false,
                            selected?.widthPx ?: 0,
                            selected?.heightPx ?: 0
                        )
                    }
                    ShortcutHelper.ACTION_NORMAL, ShortcutHelper.ACTION_EMERGENCY -> {
                        ShizukuDpiEngine.restoreDefault(
                            context, backup.originalDensityDpi,
                            backup.resolutionModified
                        )
                    }
                    else -> return@launch
                }

                val isGaming = action == ShortcutHelper.ACTION_GAMING && res.verified
                repo.saveBackup(
                    backup.copy(
                        gamingModeActive = isGaming,
                        lastAppliedSummary = res.message,
                        lastAppliedAt = System.currentTimeMillis()
                    )
                )
                if (settings.notificationControlsEnabled) {
                    DpiNotificationManager.showControlNotification(context, res.afterDpi, isGaming)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
