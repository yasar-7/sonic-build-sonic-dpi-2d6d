package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "dpi_profiles")
data class DpiProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val densityDpi: Int,
    val widthPx: Int,
    val heightPx: Int,
    val applyResolution: Boolean = false,
    val targetGamePackage: String = "",
    val targetGameLabel: String = "",
    val notes: String = "",
    val isDefault: Boolean = false,
    val lastUsedAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "display_backup")
data class DisplayBackupEntity(
    @PrimaryKey val id: Int = 1,
    val originalDensityDpi: Int,
    val originalWidthPx: Int,
    val originalHeightPx: Int,
    val originalSmallestWidthDp: Int,
    val lastKnownGoodDensityDpi: Int,
    val lastKnownGoodWidthPx: Int,
    val lastKnownGoodHeightPx: Int,
    val lastAppliedProfileId: Long? = null,
    val lastAppliedProfileName: String = "Original Default",
    val lastAppliedSummary: String = "Initial baseline captured from device",
    val lastAppliedAt: Long = System.currentTimeMillis(),
    val gamingModeActive: Boolean = false,
    val resolutionModified: Boolean = false
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val screenOffRestoreEnabled: Boolean = true,
    val screenOffDelaySeconds: Int = 10,
    val cancelOnScreenOn: Boolean = true,
    val gameExitRestoreEnabled: Boolean = false,
    val floatingControllerEnabled: Boolean = false,
    val floatingAlpha: Float = 0.88f,
    val floatingSizeDp: Int = 48,
    val floatingHideInGaming: Boolean = false,
    val floatingPosXFraction: Float = 0.92f,
    val floatingPosYFraction: Float = 0.42f,
    val notificationControlsEnabled: Boolean = false,
    val rebootRecoveryEnabled: Boolean = false,
    val selectedGamePackage: String = "",
    val selectedGameLabel: String = "",
    val activeProfileId: Long? = null,
    val activeThemeId: String = "sonic_cyan_amoled",
    val selectedSafProjectUri: String = ""
)

@Entity(tableName = "file_records")
data class FileRecordEntity(
    @PrimaryKey val uriOrPath: String,
    val displayName: String,
    val extension: String,
    val mimeType: String,
    val sizeBytes: Long,
    val isFavorite: Boolean = false,
    val lastOpenedAt: Long = System.currentTimeMillis(),
    val openCount: Int = 1,
    val sourceType: String = "WORKSPACE"
)

@Entity(tableName = "reader_extensions")
data class ReaderExtensionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val version: String,
    val description: String,
    val supportedExtensionsCsv: String,
    val mimeTypesCsv: String,
    val engineType: String,
    val syntaxKeywordsCsv: String = "",
    val commentPrefix: String = "//",
    val maxFileSizeKb: Int = 2048,
    val permissionsCsv: String = "READ_ONLY",
    val compatibility: String = "Sonic DPI >= 1.0",
    val isEnabled: Boolean = true,
    val installedAt: Long = System.currentTimeMillis(),
    val manifestRawJson: String = "{}"
)

@Entity(tableName = "project_edit_history")
data class ProjectEditHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val filePath: String,
    val fileName: String,
    val summary: String,
    val previousContent: String,
    val newContent: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "build_history")
data class BuildHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val buildType: String,
    val versionName: String,
    val versionCode: Int,
    val applicationId: String,
    val status: String,
    val logSummary: String,
    val artifactPath: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "ui_theme_configs")
data class UiThemeConfigEntity(
    @PrimaryKey val id: String,
    val name: String,
    val accentHex: String,
    val secondaryAccentHex: String,
    val cornerRadiusDp: Int = 16,
    val cardGlassAlpha: Float = 0.72f,
    val spacingScale: Float = 1.0f,
    val fontScaleMultiplier: Float = 1.0f,
    val buttonStyle: String = "GRADIENT",
    val isActive: Boolean = false
)

@Entity(tableName = "ai_model_configs")
data class AiModelConfigEntity(
    @PrimaryKey val id: String,
    val name: String,
    val quantization: String,
    val sizeMb: Int,
    val minRamGb: Float,
    val contextTokens: Int,
    val status: String,
    val localPath: String = "",
    val description: String
)

@Entity(tableName = "diagnostic_logs")
data class DiagnosticLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val module: String,
    val description: String,
    val technicalDetails: String = "",
    val troubleshooting: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "backup_snapshots")
data class BackupSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val filePath: String,
    val sizeBytes: Long,
    val categoriesCsv: String,
    val profileCount: Int,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "setup_progress")
data class SetupStepEntity(
    @PrimaryKey val stepId: String,
    val completed: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

