package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DpiProfileEntity::class,
        DisplayBackupEntity::class,
        AppSettingsEntity::class,
        FileRecordEntity::class,
        ReaderExtensionEntity::class,
        ProjectEditHistoryEntity::class,
        BuildHistoryEntity::class,
        UiThemeConfigEntity::class,
        AiModelConfigEntity::class,
        DiagnosticLogEntity::class,
        BackupSnapshotEntity::class,
        SetupStepEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class SonicDatabase : RoomDatabase() {
    abstract fun sonicDao(): SonicDao

    companion object {
        @Volatile
        private var INSTANCE: SonicDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS diagnostic_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        module TEXT NOT NULL,
                        description TEXT NOT NULL,
                        technicalDetails TEXT NOT NULL,
                        troubleshooting TEXT NOT NULL,
                        timestamp INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS backup_snapshots (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        label TEXT NOT NULL,
                        filePath TEXT NOT NULL,
                        sizeBytes INTEGER NOT NULL,
                        categoriesCsv TEXT NOT NULL,
                        profileCount INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS setup_progress (
                        stepId TEXT PRIMARY KEY NOT NULL,
                        completed INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): SonicDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SonicDatabase::class.java,
                    "sonic_dpi_manager.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
