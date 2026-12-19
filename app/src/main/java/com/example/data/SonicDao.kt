package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SonicDao {
    // Profiles
    @Query("SELECT * FROM dpi_profiles ORDER BY isDefault DESC, lastUsedAt DESC, name ASC")
    fun observeProfiles(): Flow<List<DpiProfileEntity>>

    @Query("SELECT * FROM dpi_profiles ORDER BY isDefault DESC, lastUsedAt DESC, name ASC")
    suspend fun getProfilesOnce(): List<DpiProfileEntity>

    @Query("SELECT * FROM dpi_profiles WHERE id = :id LIMIT 1")
    suspend fun getProfileById(id: Long): DpiProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: DpiProfileEntity): Long

    @Update
    suspend fun updateProfile(profile: DpiProfileEntity)

    @Delete
    suspend fun deleteProfile(profile: DpiProfileEntity)

    @Query("SELECT COUNT(*) FROM dpi_profiles")
    suspend fun countProfiles(): Int

    // Display Backup
    @Query("SELECT * FROM display_backup WHERE id = 1 LIMIT 1")
    fun observeBackup(): Flow<DisplayBackupEntity?>

    @Query("SELECT * FROM display_backup WHERE id = 1 LIMIT 1")
    suspend fun getBackupOnce(): DisplayBackupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBackup(backup: DisplayBackupEntity)

    // Settings
    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettingsOnce(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: AppSettingsEntity)

    // File Records (recents / favorites)
    @Query("SELECT * FROM file_records ORDER BY lastOpenedAt DESC LIMIT 100")
    fun observeFileRecords(): Flow<List<FileRecordEntity>>

    @Query("SELECT * FROM file_records WHERE isFavorite = 1 ORDER BY displayName ASC")
    fun observeFavorites(): Flow<List<FileRecordEntity>>

    @Query("SELECT * FROM file_records WHERE uriOrPath = :path LIMIT 1")
    suspend fun getFileRecord(path: String): FileRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFileRecord(record: FileRecordEntity)

    @Query("DELETE FROM file_records WHERE uriOrPath = :path")
    suspend fun deleteFileRecord(path: String)

    // Reader Extensions
    @Query("SELECT * FROM reader_extensions ORDER BY isEnabled DESC, name ASC")
    fun observeExtensions(): Flow<List<ReaderExtensionEntity>>

    @Query("SELECT * FROM reader_extensions WHERE isEnabled = 1")
    suspend fun getEnabledExtensionsOnce(): List<ReaderExtensionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExtension(ext: ReaderExtensionEntity)

    @Query("UPDATE reader_extensions SET isEnabled = :enabled WHERE id = :id")
    suspend fun setExtensionEnabled(id: String, enabled: Boolean)

    @Query("DELETE FROM reader_extensions WHERE id = :id")
    suspend fun deleteExtension(id: String)

    // Edit History
    @Query("SELECT * FROM project_edit_history ORDER BY timestamp DESC LIMIT 120")
    fun observeEditHistory(): Flow<List<ProjectEditHistoryEntity>>

    @Query("SELECT * FROM project_edit_history WHERE filePath = :path ORDER BY timestamp DESC LIMIT 40")
    fun observeHistoryForFile(path: String): Flow<List<ProjectEditHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEditHistory(entry: ProjectEditHistoryEntity)

    // Build History
    @Query("SELECT * FROM build_history ORDER BY timestamp DESC LIMIT 60")
    fun observeBuildHistory(): Flow<List<BuildHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBuildHistory(entry: BuildHistoryEntity)

    // UI Themes
    @Query("SELECT * FROM ui_theme_configs ORDER BY isActive DESC, name ASC")
    fun observeThemes(): Flow<List<UiThemeConfigEntity>>

    @Query("SELECT * FROM ui_theme_configs WHERE id = :id LIMIT 1")
    suspend fun getThemeById(id: String): UiThemeConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTheme(theme: UiThemeConfigEntity)

    @Query("UPDATE ui_theme_configs SET isActive = (id = :activeId)")
    suspend fun setActiveTheme(activeId: String)

    // AI Models
    @Query("SELECT * FROM ai_model_configs ORDER BY sizeMb ASC")
    fun observeAiModels(): Flow<List<AiModelConfigEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAiModel(model: AiModelConfigEntity)

    @Query("DELETE FROM ai_model_configs WHERE id = :id")
    suspend fun deleteAiModel(id: String)

    // Diagnostics & Error History
    @Query("SELECT * FROM diagnostic_logs ORDER BY timestamp DESC LIMIT 200")
    fun observeDiagnosticLogs(): Flow<List<DiagnosticLogEntity>>

    @Query("SELECT * FROM diagnostic_logs ORDER BY timestamp DESC LIMIT 200")
    suspend fun getDiagnosticLogsOnce(): List<DiagnosticLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDiagnosticLog(entry: DiagnosticLogEntity)

    @Query("DELETE FROM diagnostic_logs")
    suspend fun clearDiagnosticLogs()

    // Backup Snapshots
    @Query("SELECT * FROM backup_snapshots ORDER BY createdAt DESC")
    fun observeBackupSnapshots(): Flow<List<BackupSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBackupSnapshot(snapshot: BackupSnapshotEntity): Long

    @Delete
    suspend fun deleteBackupSnapshot(snapshot: BackupSnapshotEntity)

    // Setup Guide Progress
    @Query("SELECT * FROM setup_progress")
    fun observeSetupSteps(): Flow<List<SetupStepEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSetupStep(step: SetupStepEntity)
}
