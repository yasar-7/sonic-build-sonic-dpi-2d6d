package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class SonicRepository(
    private val context: Context,
    private val dao: SonicDao
) {
    val profiles: Flow<List<DpiProfileEntity>> = dao.observeProfiles()
    val backup: Flow<DisplayBackupEntity?> = dao.observeBackup()
    val settings: Flow<AppSettingsEntity?> = dao.observeSettings()
    val fileRecords: Flow<List<FileRecordEntity>> = dao.observeFileRecords()
    val favorites: Flow<List<FileRecordEntity>> = dao.observeFavorites()
    val extensions: Flow<List<ReaderExtensionEntity>> = dao.observeExtensions()
    val editHistory: Flow<List<ProjectEditHistoryEntity>> = dao.observeEditHistory()
    val buildHistory: Flow<List<BuildHistoryEntity>> = dao.observeBuildHistory()
    val themes: Flow<List<UiThemeConfigEntity>> = dao.observeThemes()
    val aiModels: Flow<List<AiModelConfigEntity>> = dao.observeAiModels()
    val diagnosticLogs: Flow<List<DiagnosticLogEntity>> = dao.observeDiagnosticLogs()
    val backupSnapshots: Flow<List<BackupSnapshotEntity>> = dao.observeBackupSnapshots()
    val setupSteps: Flow<List<SetupStepEntity>> = dao.observeSetupSteps()

    suspend fun getSettingsOnce(): AppSettingsEntity = dao.getSettingsOnce() ?: AppSettingsEntity()
    suspend fun getBackupOnce(): DisplayBackupEntity? = dao.getBackupOnce()
    suspend fun getProfilesOnce(): List<DpiProfileEntity> = dao.getProfilesOnce()
    suspend fun getProfileById(id: Long): DpiProfileEntity? = dao.getProfileById(id)
    suspend fun getEnabledExtensionsOnce(): List<ReaderExtensionEntity> = dao.getEnabledExtensionsOnce()

    suspend fun saveProfile(profile: DpiProfileEntity): Long = dao.upsertProfile(profile)
    suspend fun updateProfile(profile: DpiProfileEntity) = dao.updateProfile(profile)
    suspend fun deleteProfile(profile: DpiProfileEntity) = dao.deleteProfile(profile)
    suspend fun saveBackup(backup: DisplayBackupEntity) = dao.upsertBackup(backup)
    suspend fun saveSettings(settings: AppSettingsEntity) = dao.upsertSettings(settings)

    suspend fun recordFileOpen(
        uriOrPath: String,
        displayName: String,
        extension: String,
        mimeType: String,
        sizeBytes: Long,
        sourceType: String
    ) {
        val existing = dao.getFileRecord(uriOrPath)
        dao.upsertFileRecord(
            FileRecordEntity(
                uriOrPath = uriOrPath,
                displayName = displayName,
                extension = extension.lowercase(),
                mimeType = mimeType,
                sizeBytes = sizeBytes,
                isFavorite = existing?.isFavorite ?: false,
                lastOpenedAt = System.currentTimeMillis(),
                openCount = (existing?.openCount ?: 0) + 1,
                sourceType = sourceType
            )
        )
    }

    suspend fun toggleFavorite(
        uriOrPath: String,
        displayName: String,
        extension: String,
        mimeType: String,
        sizeBytes: Long,
        sourceType: String
    ): Boolean {
        val existing = dao.getFileRecord(uriOrPath)
        val nextFav = !(existing?.isFavorite ?: false)
        dao.upsertFileRecord(
            FileRecordEntity(
                uriOrPath = uriOrPath,
                displayName = displayName,
                extension = extension.lowercase(),
                mimeType = mimeType,
                sizeBytes = sizeBytes,
                isFavorite = nextFav,
                lastOpenedAt = existing?.lastOpenedAt ?: System.currentTimeMillis(),
                openCount = existing?.openCount ?: 0,
                sourceType = sourceType
            )
        )
        return nextFav
    }

    suspend fun saveExtension(ext: ReaderExtensionEntity) = dao.upsertExtension(ext)
    suspend fun setExtensionEnabled(id: String, enabled: Boolean) = dao.setExtensionEnabled(id, enabled)
    suspend fun deleteExtension(id: String) = dao.deleteExtension(id)

    suspend fun recordEdit(filePath: String, fileName: String, summary: String, previous: String, updated: String) {
        dao.insertEditHistory(
            ProjectEditHistoryEntity(
                filePath = filePath,
                fileName = fileName,
                summary = summary,
                previousContent = previous.take(64_000),
                newContent = updated.take(64_000)
            )
        )
    }

    fun observeHistoryForFile(path: String): Flow<List<ProjectEditHistoryEntity>> =
        dao.observeHistoryForFile(path)

    suspend fun recordBuild(entry: BuildHistoryEntity) = dao.insertBuildHistory(entry)

    suspend fun saveAndActivateTheme(theme: UiThemeConfigEntity) {
        dao.upsertTheme(theme.copy(isActive = true))
        dao.setActiveTheme(theme.id)
        val current = getSettingsOnce()
        dao.upsertSettings(current.copy(activeThemeId = theme.id))
    }

    suspend fun saveAiModel(model: AiModelConfigEntity) = dao.upsertAiModel(model)
    suspend fun deleteAiModel(id: String) = dao.deleteAiModel(id)

    suspend fun ensureSeeded(
        actualDensityDpi: Int,
        actualWidthPx: Int,
        actualHeightPx: Int,
        actualSmallestWidthDp: Int
    ) = withContext(Dispatchers.IO) {
        if (dao.getBackupOnce() == null) {
            dao.upsertBackup(
                DisplayBackupEntity(
                    id = 1,
                    originalDensityDpi = actualDensityDpi,
                    originalWidthPx = actualWidthPx,
                    originalHeightPx = actualHeightPx,
                    originalSmallestWidthDp = actualSmallestWidthDp,
                    lastKnownGoodDensityDpi = actualDensityDpi,
                    lastKnownGoodWidthPx = actualWidthPx,
                    lastKnownGoodHeightPx = actualHeightPx,
                    lastAppliedProfileName = "Original Default",
                    lastAppliedSummary = "Captured ${actualDensityDpi} DPI (${actualWidthPx}x${actualHeightPx}, sw${actualSmallestWidthDp}dp)"
                )
            )
        }
        if (dao.countProfiles() == 0) {
            val defaultId = dao.upsertProfile(
                DpiProfileEntity(
                    name = "Device Default (Original)",
                    densityDpi = actualDensityDpi,
                    widthPx = actualWidthPx,
                    heightPx = actualHeightPx,
                    applyResolution = false,
                    notes = "Baseline system density captured from this device. Safe fallback for Normal Mode.",
                    isDefault = true
                )
            )
            dao.upsertProfile(
                DpiProfileEntity(
                    name = "Competitive FPS (480)",
                    densityDpi = 480,
                    widthPx = actualWidthPx,
                    heightPx = actualHeightPx,
                    notes = "Compact HUD & crisper layout scaling (typical Realme 8 5G / 1080p gaming preset)."
                )
            )
            dao.upsertProfile(
                DpiProfileEntity(
                    name = "Pro Sensitivity (540)",
                    densityDpi = 540,
                    widthPx = actualWidthPx,
                    heightPx = actualHeightPx,
                    notes = "High smallest-width scaling for wider field layout in supported games. Test in Preview Studio first."
                )
            )
            dao.upsertProfile(
                DpiProfileEntity(
                    name = "Balanced Crisp (440)",
                    densityDpi = 440,
                    widthPx = actualWidthPx,
                    heightPx = actualHeightPx,
                    notes = "Slightly tighter UI density suitable for everyday multitasking and light gaming."
                )
            )
            dao.upsertProfile(
                DpiProfileEntity(
                    name = "Comfort Read (380)",
                    densityDpi = 380,
                    widthPx = actualWidthPx,
                    heightPx = actualHeightPx,
                    notes = "Larger text and icons for reading documents inside File Reader."
                )
            )
            if (dao.getSettingsOnce() == null) {
                dao.upsertSettings(
                    AppSettingsEntity(
                        id = 1,
                        screenOffRestoreEnabled = true,
                        screenOffDelaySeconds = 10,
                        cancelOnScreenOn = true,
                        floatingControllerEnabled = false,
                        activeProfileId = defaultId,
                        activeThemeId = "sonic_cyan_amoled"
                    )
                )
            }
        } else if (dao.getSettingsOnce() == null) {
            dao.upsertSettings(AppSettingsEntity())
        }

        // Seed built-in UI themes (customizable live in Developer Studio!)
        if (dao.getThemeById("sonic_cyan_amoled") == null) {
            dao.upsertTheme(
                UiThemeConfigEntity(
                    id = "sonic_cyan_amoled",
                    name = "Sonic Cyan AMOLED",
                    accentHex = "#00E5FF",
                    secondaryAccentHex = "#00E676",
                    cornerRadiusDp = 16,
                    cardGlassAlpha = 0.78f,
                    spacingScale = 1.0f,
                    buttonStyle = "GRADIENT",
                    isActive = true
                )
            )
            dao.upsertTheme(
                UiThemeConfigEntity(
                    id = "emerald_tactical",
                    name = "Emerald Tactical",
                    accentHex = "#00E676",
                    secondaryAccentHex = "#00E5FF",
                    cornerRadiusDp = 12,
                    cardGlassAlpha = 0.85f,
                    spacingScale = 0.96f,
                    buttonStyle = "SOLID",
                    isActive = false
                )
            )
            dao.upsertTheme(
                UiThemeConfigEntity(
                    id = "amber_telemetry",
                    name = "Amber Telemetry",
                    accentHex = "#FFB300",
                    secondaryAccentHex = "#00E5FF",
                    cornerRadiusDp = 10,
                    cardGlassAlpha = 0.82f,
                    spacingScale = 1.0f,
                    buttonStyle = "OUTLINED",
                    isActive = false
                )
            )
            dao.upsertTheme(
                UiThemeConfigEntity(
                    id = "violet_pulse",
                    name = "Prism Indigo",
                    accentHex = "#7C4DFF",
                    secondaryAccentHex = "#00E5FF",
                    cornerRadiusDp = 20,
                    cardGlassAlpha = 0.74f,
                    spacingScale = 1.04f,
                    buttonStyle = "GRADIENT",
                    isActive = false
                )
            )
        }

        // Seed declarative local AI model catalog (honest status: NOT_INSTALLED unless user imports a real .gguf)
        val existingModels = listOf(
            AiModelConfigEntity(
                id = "deterministic_core",
                name = "Sonic Deterministic Parser v1",
                quantization = "Built-in Kotlin",
                sizeMb = 0,
                minRamGb = 0.1f,
                contextTokens = 16384,
                status = "ACTIVE",
                description = "Zero-download offline engine: magic-byte detection, ELF .so header/section parser, JSON/XML/CSV/Code analyzer, safe diff modifier."
            ),
            AiModelConfigEntity(
                id = "qwen2_5_0_5b_q4",
                name = "Qwen2.5-0.5B-Instruct (Optional GGUF)",
                quantization = "Q4_K_M",
                sizeMb = 398,
                minRamGb = 2.0f,
                contextTokens = 2048,
                status = "NOT_INSTALLED",
                description = "Compact 4GB-RAM friendly model metadata profile. Import a local .gguf file to store it; neural inference requires a llama.cpp runtime build."
            ),
            AiModelConfigEntity(
                id = "gemma_2_2b_q4",
                name = "Gemma-2-2B-it (Optional GGUF)",
                quantization = "Q4_K_M",
                sizeMb = 1520,
                minRamGb = 4.0f,
                contextTokens = 2048,
                status = "NOT_INSTALLED",
                description = "High RAM footprint warning on 4 GB devices (Realme 8 5G). Use deterministic parser or 0.5B models for stability."
            )
        )
        existingModels.forEach { seed ->
            dao.upsertAiModel(seed)
        }

        // Seed starter workspace directory & sample files
        seedWorkspaceIfNeeded()
    }

    fun workspaceDir(): File = File(context.filesDir, "sonic_workspace").apply { mkdirs() }
    fun backupsDir(): File = File(context.filesDir, "backups").apply { mkdirs() }
    fun updatesDir(): File = File(context.filesDir, "apk_updates").apply { mkdirs() }
    fun extensionsDir(): File = File(context.filesDir, "reader_extensions").apply { mkdirs() }

    private fun seedWorkspaceIfNeeded() {
        val root = workspaceDir()
        val marker = File(root, ".sonic_seeded_v1")
        if (marker.exists()) return

        File(root, "README.md").writeText(
            """
            # Sonic DPI Local Workspace

            Welcome to **SONIC AI DPI MANAGER** — your local-first, offline-ready Android utility workspace.

            ## Features Active Out-of-the-Box
            - **Real Display Metrics**: Density DPI, smallest width (`sw`dp), resolution, refresh rate.
            - **Shizuku DPI Engine**: Runs `wm density` / `wm size` safely when authorized; provides exact ADB fallback commands otherwise.
            - **Universal File Reader**: Code highlighting, Markdown, CSV tables, native PDF rendering, sampled images, audio/video playback, ZIP/TAR/GZIP/Office/APK/DEX inspection.
            - **Declarative Reader Extensions**: Add new file format support with zero APK rebuilds.
            - **Sonic Offline AI**: Magic-byte sniffing, ELF `.so` binary inspection, deterministic explanations, and safe before/after value editing.

            > Note: This editable workspace lives inside app-private storage (`filesDir/sonic_workspace/`). Use Project Explorer → Open Project Folder (SAF) to inspect any external Android source directory.
            """.trimIndent()
        )

        val configs = File(root, "configs").apply { mkdirs() }
        File(configs, "dpi_tuning.json").writeText(
            """
            {
              "device": "Realme 8 5G (RMX3241)",
              "androidVersion": 13,
              "defaultDpi": 409,
              "gamingDpi": 480,
              "screenOffRestoreSeconds": 10,
              "cancelOnScreenOn": true,
              "resolutionOverride": false,
              "refreshRateTarget": 90,
              "maxOverlayAlpha": 0.88
            }
            """.trimIndent()
        )
        File(configs, "engine.ini").writeText(
            """
            [display]
            mode = normal
            safe_min_dpi = 240
            safe_max_dpi = 640
            polling_interval_ms = 0

            [recovery]
            backup_original = true
            reboot_check = true
            delay_seconds = 10
            """.trimIndent()
        )

        val docs = File(root, "docs").apply { mkdirs() }
        File(docs, "dpi_benchmarks.csv").writeText(
            """
            Profile,DensityDPI,SmallestWidthDP,GameType,RecommendedFor,Notes
            Original Default,409,422,General,Everyday UI,Captured baseline
            Balanced Crisp,440,392,MOBA,Multitasking,Low battery overhead
            Competitive FPS,480,360,FPS,Realme 8 5G,Compact HUD layout
            Pro Sensitivity,540,320,Arena,High DPI test,Preview before applying
            Comfort Read,380,454,Reader,Long documents,Larger text scale
            """.trimIndent()
        )

        val samples = File(root, "samples").apply { mkdirs() }
        File(samples, "DpiHelper.kt").writeText(
            """
            package com.example.sample

            /**
             * Sample Kotlin helper demonstrating safe DPI clamping and command generation.
             * Editing this file inside Developer Studio updates your local workspace copy.
             */
            object DpiHelper {
                const val SAFE_MIN_DPI = 240
                const val SAFE_MAX_DPI = 640
                const val DEFAULT_RESTORE_DELAY_SEC = 10

                fun clampDensity(targetDpi: Int): Int =
                    targetDpi.coerceIn(SAFE_MIN_DPI, SAFE_MAX_DPI)

                fun buildWmDensityCommand(targetDpi: Int): String =
                    "wm density ${'$'}{clampDensity(targetDpi)}"

                fun buildResetCommand(): String = "wm density reset"
            }
            """.trimIndent()
        )
        File(samples, "sample_layout.xml").writeText(
            """
            <?xml version="1.0" encoding="utf-8"?>
            <LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:orientation="vertical"
                android:padding="16dp">

                <TextView
                    android:id="@+id/title_dpi"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:text="Current Display Density: 409 DPI" />

                <Button
                    android:id="@+id/btn_apply_gaming"
                    android:layout_width="match_parent"
                    android:layout_height="48dp"
                    android:text="Apply Gaming DPI" />
            </LinearLayout>
            """.trimIndent()
        )
        File(samples, "glsl_reader_ext.sonicext.json").writeText(
            """
            {
              "id": "ext.glsl.shader",
              "name": "GLSL / Shader Highlighter",
              "version": "1.0.0",
              "description": "Adds syntax highlighting for OpenGL/Vulkan shader files without rebuilding the APK.",
              "extensions": ["glsl", "vert", "frag", "shader"],
              "mimeTypes": ["text/plain"],
              "engineType": "TEXT_CODE",
              "syntaxKeywords": ["vec2", "vec3", "vec4", "mat4", "uniform", "varying", "in", "out", "void", "float", "int", "return", "if", "else", "for", "gl_Position", "gl_FragColor"],
              "commentPrefix": "//",
              "maxFileSizeKb": 1024,
              "compatibility": "Sonic DPI >= 1.0",
              "permissions": ["READ_ONLY"]
            }
            """.trimIndent()
        )

        // Small synthetic ELF64 header sample so users can immediately test the ELF Binary Inspector!
        val elfSample = ByteArray(128)
        elfSample[0] = 0x7F; elfSample[1] = 'E'.code.toByte(); elfSample[2] = 'L'.code.toByte(); elfSample[3] = 'F'.code.toByte()
        elfSample[4] = 2 // ELFCLASS64
        elfSample[5] = 1 // Little endian
        elfSample[6] = 1 // EV_CURRENT
        elfSample[16] = 3 // ET_DYN (.so)
        elfSample[18] = 0xB7.toByte() // EM_AARCH64 (ARM64)
        val asciiMsg = "SONIC_DEMO_RODATA:dpi_scale=100;mode=safe".toByteArray(Charsets.US_ASCII)
        System.arraycopy(asciiMsg, 0, elfSample, 64, asciiMsg.size.coerceAtMost(64))
        File(samples, "demo_header.so").writeBytes(elfSample)

        marker.writeText("seeded")
    }

    suspend fun exportFullBackupJson(): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        root.put("format", "sonic_dpi_backup_v1")
        root.put("exportedAt", System.currentTimeMillis())

        getBackupOnce()?.let { b ->
            root.put("displayBackup", JSONObject().apply {
                put("originalDensityDpi", b.originalDensityDpi)
                put("originalWidthPx", b.originalWidthPx)
                put("originalHeightPx", b.originalHeightPx)
                put("originalSmallestWidthDp", b.originalSmallestWidthDp)
                put("lastKnownGoodDensityDpi", b.lastKnownGoodDensityDpi)
                put("lastKnownGoodWidthPx", b.lastKnownGoodWidthPx)
                put("lastKnownGoodHeightPx", b.lastKnownGoodHeightPx)
            })
        }

        val profilesArr = JSONArray()
        getProfilesOnce().forEach { p ->
            profilesArr.put(JSONObject().apply {
                put("name", p.name)
                put("densityDpi", p.densityDpi)
                put("widthPx", p.widthPx)
                put("heightPx", p.heightPx)
                put("applyResolution", p.applyResolution)
                put("targetGamePackage", p.targetGamePackage)
                put("targetGameLabel", p.targetGameLabel)
                put("notes", p.notes)
                put("isDefault", p.isDefault)
            })
        }
        root.put("profiles", profilesArr)

        val settingsObj = getSettingsOnce()
        root.put("settings", JSONObject().apply {
            put("screenOffRestoreEnabled", settingsObj.screenOffRestoreEnabled)
            put("screenOffDelaySeconds", settingsObj.screenOffDelaySeconds)
            put("cancelOnScreenOn", settingsObj.cancelOnScreenOn)
            put("gameExitRestoreEnabled", settingsObj.gameExitRestoreEnabled)
            put("floatingAlpha", settingsObj.floatingAlpha.toDouble())
            put("floatingSizeDp", settingsObj.floatingSizeDp)
            put("floatingHideInGaming", settingsObj.floatingHideInGaming)
            put("rebootRecoveryEnabled", settingsObj.rebootRecoveryEnabled)
            put("activeThemeId", settingsObj.activeThemeId)
        })

        val extsArr = JSONArray()
        getEnabledExtensionsOnce().forEach { ext ->
            extsArr.put(JSONObject(ext.manifestRawJson.ifBlank { "{}" }).apply {
                put("id", ext.id)
                put("name", ext.name)
                put("version", ext.version)
                put("description", ext.description)
                put("engineType", ext.engineType)
                put("extensions", JSONArray(ext.supportedExtensionsCsv.split(",").filter { it.isNotBlank() }))
            })
        }
        root.put("extensions", extsArr)

        root.toString(2)
    }

    suspend fun importFullBackupJson(json: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject(json)
            var count = 0
            val profilesArr = root.optJSONArray("profiles")
            if (profilesArr != null) {
                for (i in 0 until profilesArr.length()) {
                    val o = profilesArr.getJSONObject(i)
                    dao.upsertProfile(
                        DpiProfileEntity(
                            name = o.optString("name", "Imported Profile ${i + 1}"),
                            densityDpi = o.optInt("densityDpi", 420).coerceIn(160, 720),
                            widthPx = o.optInt("widthPx", 1080),
                            heightPx = o.optInt("heightPx", 2400),
                            applyResolution = o.optBoolean("applyResolution", false),
                            targetGamePackage = o.optString("targetGamePackage", ""),
                            targetGameLabel = o.optString("targetGameLabel", ""),
                            notes = o.optString("notes", ""),
                            isDefault = false
                        )
                    )
                    count++
                }
            }
            root.optJSONObject("settings")?.let { s ->
                val cur = getSettingsOnce()
                dao.upsertSettings(
                    cur.copy(
                        screenOffRestoreEnabled = s.optBoolean("screenOffRestoreEnabled", cur.screenOffRestoreEnabled),
                        screenOffDelaySeconds = s.optInt("screenOffDelaySeconds", cur.screenOffDelaySeconds).coerceIn(3, 300),
                        cancelOnScreenOn = s.optBoolean("cancelOnScreenOn", cur.cancelOnScreenOn),
                        gameExitRestoreEnabled = s.optBoolean("gameExitRestoreEnabled", cur.gameExitRestoreEnabled),
                        floatingAlpha = s.optDouble("floatingAlpha", cur.floatingAlpha.toDouble()).toFloat().coerceIn(0.3f, 1.0f),
                        floatingSizeDp = s.optInt("floatingSizeDp", cur.floatingSizeDp).coerceIn(40, 72),
                        floatingHideInGaming = s.optBoolean("floatingHideInGaming", cur.floatingHideInGaming),
                        rebootRecoveryEnabled = s.optBoolean("rebootRecoveryEnabled", cur.rebootRecoveryEnabled)
                    )
                )
            }
            count
        }
    }

    suspend fun recordDiagnostic(
        module: String,
        description: String,
        technicalDetails: String = "",
        troubleshooting: String = ""
    ) = withContext(Dispatchers.IO) {
        dao.insertDiagnosticLog(
            DiagnosticLogEntity(
                module = module,
                description = description.take(400),
                technicalDetails = technicalDetails.take(1000),
                troubleshooting = troubleshooting.take(500)
            )
        )
    }

    suspend fun clearDiagnosticLogs() = withContext(Dispatchers.IO) {
        dao.clearDiagnosticLogs()
    }

    suspend fun exportDiagnosticsReportText(): String = withContext(Dispatchers.IO) {
        val logs = dao.getDiagnosticLogsOnce()
        buildString {
            appendLine("=== SONIC DPI DIAGNOSTIC REPORT ===")
            appendLine("Entries: ${logs.size}")
            appendLine("Privacy: No private file contents, passwords, or signing keys included.")
            appendLine()
            logs.forEach { log ->
                appendLine("[${com.example.reader.FileFormatEngine.formatDate(log.timestamp)}] ${log.module}")
                appendLine("  Error: ${log.description}")
                if (log.technicalDetails.isNotBlank()) appendLine("  Details: ${log.technicalDetails}")
                if (log.troubleshooting.isNotBlank()) appendLine("  Tip: ${log.troubleshooting}")
                appendLine()
            }
        }
    }

    suspend fun createBackupSnapshot(label: String): Result<BackupSnapshotEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val json = exportFullBackupJson()
            val obj = JSONObject(json)
            val themesArr = JSONArray()
            dao.getThemeById("custom_user_theme")?.let { t ->
                themesArr.put(JSONObject().apply {
                    put("id", t.id)
                    put("name", t.name)
                    put("accentHex", t.accentHex)
                    put("secondaryAccentHex", t.secondaryAccentHex)
                    put("cornerRadiusDp", t.cornerRadiusDp)
                    put("cardGlassAlpha", t.cardGlassAlpha.toDouble())
                    put("buttonStyle", t.buttonStyle)
                })
            }
            obj.put("themes", themesArr)
            val finalStr = obj.toString(2)
            val file = File(backupsDir(), "snapshot_${System.currentTimeMillis()}.json")
            file.writeText(finalStr)
            val profilesCount = obj.optJSONArray("profiles")?.length() ?: 0
            val cats = mutableListOf<String>()
            if (profilesCount > 0) cats.add("PROFILES")
            if (obj.has("displayBackup")) cats.add("BASELINE")
            if (obj.has("settings")) cats.add("SETTINGS")
            if (themesArr.length() > 0) cats.add("THEMES")
            if ((obj.optJSONArray("extensions")?.length() ?: 0) > 0) cats.add("EXTENSIONS")
            val entity = BackupSnapshotEntity(
                label = label.trim().ifBlank { "Manual Backup" },
                filePath = file.absolutePath,
                sizeBytes = file.length(),
                categoriesCsv = cats.joinToString(",").ifBlank { "SETTINGS" },
                profileCount = profilesCount
            )
            val id = dao.insertBackupSnapshot(entity)
            entity.copy(id = id)
        }
    }

    suspend fun deleteBackupSnapshot(snapshot: BackupSnapshotEntity) = withContext(Dispatchers.IO) {
        runCatching { File(snapshot.filePath).delete() }
        dao.deleteBackupSnapshot(snapshot)
    }

    suspend fun restoreSelectiveFromJson(json: String, categories: Set<String>): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject(json)
            val restored = mutableListOf<String>()
            if ("PROFILES" in categories) {
                val arr = root.optJSONArray("profiles")
                if (arr != null) {
                    var n = 0
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        dao.upsertProfile(
                            DpiProfileEntity(
                                name = o.optString("name", "Restored ${i + 1}"),
                                densityDpi = o.optInt("densityDpi", 420).coerceIn(160, 720),
                                widthPx = o.optInt("widthPx", 1080),
                                heightPx = o.optInt("heightPx", 2400),
                                applyResolution = o.optBoolean("applyResolution", false),
                                targetGamePackage = o.optString("targetGamePackage", ""),
                                targetGameLabel = o.optString("targetGameLabel", ""),
                                notes = o.optString("notes", ""),
                                isDefault = false
                            )
                        )
                        n++
                    }
                    restored.add("$n profile(s)")
                }
            }
            if ("BASELINE" in categories) {
                root.optJSONObject("displayBackup")?.let { b ->
                    val existing = dao.getBackupOnce()
                    dao.upsertBackup(
                        DisplayBackupEntity(
                            id = 1,
                            originalDensityDpi = b.optInt("originalDensityDpi", existing?.originalDensityDpi ?: 409),
                            originalWidthPx = b.optInt("originalWidthPx", existing?.originalWidthPx ?: 1080),
                            originalHeightPx = b.optInt("originalHeightPx", existing?.originalHeightPx ?: 2400),
                            originalSmallestWidthDp = b.optInt("originalSmallestWidthDp", existing?.originalSmallestWidthDp ?: 420),
                            lastKnownGoodDensityDpi = b.optInt("lastKnownGoodDensityDpi", existing?.lastKnownGoodDensityDpi ?: 409),
                            lastKnownGoodWidthPx = b.optInt("lastKnownGoodWidthPx", existing?.lastKnownGoodWidthPx ?: 1080),
                            lastKnownGoodHeightPx = b.optInt("lastKnownGoodHeightPx", existing?.lastKnownGoodHeightPx ?: 2400),
                            lastAppliedProfileName = "Restored Baseline",
                            lastAppliedSummary = "Baseline restored from backup snapshot"
                        )
                    )
                    restored.add("baseline")
                }
            }
            if ("SETTINGS" in categories) {
                root.optJSONObject("settings")?.let { s ->
                    val cur = getSettingsOnce()
                    dao.upsertSettings(
                        cur.copy(
                            screenOffRestoreEnabled = s.optBoolean("screenOffRestoreEnabled", cur.screenOffRestoreEnabled),
                            screenOffDelaySeconds = s.optInt("screenOffDelaySeconds", cur.screenOffDelaySeconds).coerceIn(3, 300),
                            cancelOnScreenOn = s.optBoolean("cancelOnScreenOn", cur.cancelOnScreenOn),
                            gameExitRestoreEnabled = s.optBoolean("gameExitRestoreEnabled", cur.gameExitRestoreEnabled),
                            floatingAlpha = s.optDouble("floatingAlpha", cur.floatingAlpha.toDouble()).toFloat().coerceIn(0.3f, 1.0f),
                            floatingSizeDp = s.optInt("floatingSizeDp", cur.floatingSizeDp).coerceIn(40, 72),
                            floatingHideInGaming = s.optBoolean("floatingHideInGaming", cur.floatingHideInGaming),
                            rebootRecoveryEnabled = s.optBoolean("rebootRecoveryEnabled", cur.rebootRecoveryEnabled)
                        )
                    )
                    restored.add("settings")
                }
            }
            if ("THEMES" in categories) {
                val tArr = root.optJSONArray("themes")
                if (tArr != null && tArr.length() > 0) {
                    val o = tArr.getJSONObject(0)
                    val theme = UiThemeConfigEntity(
                        id = o.optString("id", "custom_user_theme"),
                        name = o.optString("name", "Restored Theme"),
                        accentHex = o.optString("accentHex", "#00E5FF"),
                        secondaryAccentHex = o.optString("secondaryAccentHex", "#00E676"),
                        cornerRadiusDp = o.optInt("cornerRadiusDp", 16),
                        cardGlassAlpha = o.optDouble("cardGlassAlpha", 0.78).toFloat(),
                        buttonStyle = o.optString("buttonStyle", "GRADIENT"),
                        isActive = true
                    )
                    saveAndActivateTheme(theme)
                    restored.add("theme")
                }
            }
            if ("EXTENSIONS" in categories) {
                val eArr = root.optJSONArray("extensions")
                if (eArr != null) {
                    var n = 0
                    for (i in 0 until eArr.length()) {
                        val raw = eArr.getJSONObject(i).toString()
                        val v = com.example.extensions.ExtensionManager.parseAndValidateManifest(raw)
                        if (v.valid && v.extension != null) {
                            dao.upsertExtension(v.extension)
                            n++
                        }
                    }
                    if (n > 0) restored.add("$n extension(s)")
                }
            }
            if (restored.isEmpty()) "No matching categories found in backup."
            else "Restored: ${restored.joinToString(", ")}"
        }
    }

    suspend fun setSetupStepCompleted(stepId: String, completed: Boolean) = withContext(Dispatchers.IO) {
        dao.upsertSetupStep(SetupStepEntity(stepId = stepId, completed = completed))
    }

    suspend fun clearCacheOnly(): Long = withContext(Dispatchers.IO) {
        val freed = directorySizeBytes(context.cacheDir)
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        freed
    }

    fun getStorageBreakdown(): StorageBreakdown {
        return StorageBreakdown(
            workspaceBytes = directorySizeBytes(workspaceDir()),
            backupsBytes = directorySizeBytes(backupsDir()),
            extensionsBytes = directorySizeBytes(extensionsDir()),
            updatesBytes = directorySizeBytes(updatesDir()),
            cacheBytes = directorySizeBytes(context.cacheDir)
        )
    }

    private fun directorySizeBytes(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { directorySizeBytes(it) } ?: 0L
    }
}

data class StorageBreakdown(
    val workspaceBytes: Long,
    val backupsBytes: Long,
    val extensionsBytes: Long,
    val updatesBytes: Long,
    val cacheBytes: Long
) {
    val totalBytes: Long get() = workspaceBytes + backupsBytes + extensionsBytes + updatesBytes + cacheBytes
}
