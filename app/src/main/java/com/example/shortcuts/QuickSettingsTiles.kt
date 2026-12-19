package com.example.shortcuts

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.data.SonicDatabase
import com.example.data.SonicRepository
import com.example.dpi.DisplayMetricsReader
import com.example.dpi.ShizukuDpiEngine
import com.example.dpi.ShizukuStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class GamingDpiTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        CoroutineScope(Dispatchers.IO).launch {
            val repo = SonicRepository(this@GamingDpiTileService, SonicDatabase.getInstance(this@GamingDpiTileService).sonicDao())
            val settings = repo.getSettingsOnce()
            val backup = repo.getBackupOnce()
            val profiles = repo.getProfilesOnce()
            val selected = profiles.find { it.id == settings.activeProfileId } ?: profiles.firstOrNull { !it.isDefault }
            val targetDpi = selected?.densityDpi ?: 480

            val result = ShizukuDpiEngine.applyDensity(
                this@GamingDpiTileService,
                targetDpi,
                selected?.applyResolution ?: false,
                selected?.widthPx ?: 0,
                selected?.heightPx ?: 0
            )
            if (backup != null) {
                repo.saveBackup(
                    backup.copy(
                        gamingModeActive = result.verified,
                        lastAppliedSummary = result.message,
                        lastAppliedAt = System.currentTimeMillis()
                    )
                )
            }
            refreshTile()
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val status = ShizukuDpiEngine.checkStatus(this)
        val live = DisplayMetricsReader.readCurrent(this)
        tile.label = if (status == ShizukuStatus.AUTHORIZED_READY) "Gaming DPI" else "DPI (${live.densityDpi})"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when (status) {
                ShizukuStatus.AUTHORIZED_READY -> "${live.densityDpi} DPI"
                ShizukuStatus.NOT_INSTALLED -> "No Shizuku"
                ShizukuStatus.INSTALLED_NEEDS_BINDING -> "Authorize"
            }
        }
        tile.state = if (status == ShizukuStatus.AUTHORIZED_READY) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}

class NormalDpiTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        CoroutineScope(Dispatchers.IO).launch {
            val repo = SonicRepository(this@NormalDpiTileService, SonicDatabase.getInstance(this@NormalDpiTileService).sonicDao())
            val backup = repo.getBackupOnce()
            val live = DisplayMetricsReader.readCurrent(this@NormalDpiTileService)
            val result = ShizukuDpiEngine.restoreDefault(
                this@NormalDpiTileService,
                backup?.originalDensityDpi ?: live.densityDpi,
                backup?.resolutionModified ?: false
            )
            if (backup != null) {
                repo.saveBackup(
                    backup.copy(
                        gamingModeActive = false,
                        resolutionModified = false,
                        lastAppliedSummary = result.message,
                        lastAppliedAt = System.currentTimeMillis()
                    )
                )
            }
            refreshTile()
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val status = ShizukuDpiEngine.checkStatus(this)
        val live = DisplayMetricsReader.readCurrent(this)
        tile.label = "Normal DPI"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (status == ShizukuStatus.AUTHORIZED_READY) "Reset (${live.densityDpi})" else "Needs Shizuku"
        }
        tile.state = Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
