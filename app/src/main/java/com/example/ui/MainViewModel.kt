package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SonicApp
import com.example.ai.FileIntelligenceReport
import com.example.ai.SonicOfflineAiEngine
import com.example.data.AiModelConfigEntity
import com.example.data.AppSettingsEntity
import com.example.data.BuildHistoryEntity
import com.example.data.DisplayBackupEntity
import com.example.data.DpiProfileEntity
import com.example.data.FileRecordEntity
import com.example.data.ProjectEditHistoryEntity
import com.example.data.ReaderExtensionEntity
import com.example.data.StorageBreakdown
import com.example.data.UiThemeConfigEntity
import com.example.dpi.DisplayMetricsReader
import com.example.dpi.DpiCommandResult
import com.example.dpi.LiveDisplayInfo
import com.example.dpi.ShizukuDpiEngine
import com.example.dpi.ShizukuStatus
import com.example.extensions.ExtensionManager
import com.example.gaming.GameAutomationHelper
import com.example.gaming.LaunchableApp
import com.example.gaming.ScreenStateMonitor
import com.example.overlay.FloatingEdgeService
import com.example.shortcuts.DpiNotificationManager
import com.example.shortcuts.ShortcutHelper
import com.example.update.ApkUpdateManager
import com.example.update.ApkVerificationResult
import com.example.update.BuildEnvironmentStatus
import com.example.update.InstalledAppIdentity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class SonicDestination(val title: String, val shortLabel: String) {
    HOME("SONIC AI DPI MANAGER", "Home"),
    DPI_MANAGER("DPI Manager", "DPI"),
    SHORTCUTS("Shortcuts & Overlay", "Shortcuts"),
    GAMING("Gaming Automation", "Gaming"),
    FILE_READER("File Reader", "Files"),
    OFFLINE_AI("Sonic Offline AI", "AI"),
    PROJECT_EXPLORER("Project Explorer", "Projects"),
    DEV_STUDIO("Developer Studio", "Studio"),
    EXTENSIONS("Reader Extensions", "Plugins"),
    UPDATE_STUDIO("Update Studio", "Updates"),
    SETTINGS("Settings & Permissions", "Settings")
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SonicApp
    val repo = app.repository

    val profiles: StateFlow<List<DpiProfileEntity>> =
        repo.profiles.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val backup: StateFlow<DisplayBackupEntity?> =
        repo.backup.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val settings: StateFlow<AppSettingsEntity> =
        repo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
            .let { flow ->
                val out = MutableStateFlow(AppSettingsEntity())
                viewModelScope.launch {
                    flow.collect { if (it != null) out.value = it }
                }
                out.asStateFlow()
            }

    val fileRecords: StateFlow<List<FileRecordEntity>> =
        repo.fileRecords.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val extensions: StateFlow<List<ReaderExtensionEntity>> =
        repo.extensions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val editHistory: StateFlow<List<ProjectEditHistoryEntity>> =
        repo.editHistory.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val buildHistory: StateFlow<List<BuildHistoryEntity>> =
        repo.buildHistory.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val themes: StateFlow<List<UiThemeConfigEntity>> =
        repo.themes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val aiModels: StateFlow<List<AiModelConfigEntity>> =
        repo.aiModels.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val diagnosticLogs: StateFlow<List<com.example.data.DiagnosticLogEntity>> =
        repo.diagnosticLogs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val backupSnapshots: StateFlow<List<com.example.data.BackupSnapshotEntity>> =
        repo.backupSnapshots.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val setupSteps: StateFlow<List<com.example.data.SetupStepEntity>> =
        repo.setupSteps.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _liveDisplay = MutableStateFlow(DisplayMetricsReader.readCurrent(application))
    val liveDisplay: StateFlow<LiveDisplayInfo> = _liveDisplay.asStateFlow()

    private val _shizukuStatus = MutableStateFlow(ShizukuDpiEngine.checkStatus(application))
    val shizukuStatus: StateFlow<ShizukuStatus> = _shizukuStatus.asStateFlow()

    private val _lastResult = MutableStateFlow<DpiCommandResult?>(null)
    val lastResult: StateFlow<DpiCommandResult?> = _lastResult.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _installedApps = MutableStateFlow<List<LaunchableApp>>(emptyList())
    val installedApps: StateFlow<List<LaunchableApp>> = _installedApps.asStateFlow()

    private val _storageBreakdown = MutableStateFlow(repo.getStorageBreakdown())
    val storageBreakdown: StateFlow<StorageBreakdown> = _storageBreakdown.asStateFlow()

    private val _appIdentity = MutableStateFlow(ApkUpdateManager.getInstalledIdentity(application))
    val appIdentity: StateFlow<InstalledAppIdentity> = _appIdentity.asStateFlow()

    private val _buildEnv = MutableStateFlow(ApkUpdateManager.checkBuildEnvironment(application))
    val buildEnv: StateFlow<BuildEnvironmentStatus> = _buildEnv.asStateFlow()

    private val _pendingApkVerification = MutableStateFlow<ApkVerificationResult?>(null)
    val pendingApkVerification: StateFlow<ApkVerificationResult?> = _pendingApkVerification.asStateFlow()

    private val _currentDestination = MutableStateFlow(SonicDestination.HOME)
    val currentDestination: StateFlow<SonicDestination> = _currentDestination.asStateFlow()

    // Shared handoff for opening a file in Developer Studio or Offline AI
    private val _studioFilePath = MutableStateFlow<String?>(null)
    val studioFilePath: StateFlow<String?> = _studioFilePath.asStateFlow()

    private val _aiFileReport = MutableStateFlow<FileIntelligenceReport?>(null)
    val aiFileReport: StateFlow<FileIntelligenceReport?> = _aiFileReport.asStateFlow()

    private val _aiRawText = MutableStateFlow<String?>(null)
    val aiRawText: StateFlow<String?> = _aiRawText.asStateFlow()

    private val _aiRawBytes = MutableStateFlow<ByteArray?>(null)
    val aiRawBytes: StateFlow<ByteArray?> = _aiRawBytes.asStateFlow()

    val screenMonitor = ScreenStateMonitor(application, viewModelScope) {
        val b = backup.value ?: return@ScreenStateMonitor
        restoreNormalMode(isAuto = true, reason = "Screen-off auto restore (${settings.value.screenOffDelaySeconds}s)")
    }

    init {
        viewModelScope.launch {
            val live = DisplayMetricsReader.readCurrent(application)
            _liveDisplay.value = live
            repo.ensureSeeded(live.densityDpi, live.widthPx, live.heightPx, live.smallestWidthDp)
            refreshSystemState()
            loadLaunchableApps()
            screenMonitor.register()
        }
        viewModelScope.launch {
            settings.collect { s ->
                screenMonitor.isEnabled = s.screenOffRestoreEnabled
                screenMonitor.delaySeconds = s.screenOffDelaySeconds
                screenMonitor.cancelOnScreenOn = s.cancelOnScreenOn
            }
        }
        viewModelScope.launch {
            backup.collect { b ->
                screenMonitor.isGamingActive = b?.gamingModeActive == true
            }
        }
    }

    override fun onCleared() {
        screenMonitor.unregister()
        super.onCleared()
    }

    fun navigate(dest: SonicDestination) {
        _currentDestination.value = dest
    }

    fun openFileInStudio(filePath: String) {
        _studioFilePath.value = filePath
        _currentDestination.value = SonicDestination.DEV_STUDIO
    }

    fun openFileInAi(fileName: String, bytes: ByteArray) {
        viewModelScope.launch(Dispatchers.Default) {
            val report = SonicOfflineAiEngine.analyzeFile(fileName, bytes)
            _aiRawBytes.value = bytes
            _aiRawText.value = if (report.isTextEditable) String(bytes, Charsets.UTF_8) else null
            _aiFileReport.value = report
            _currentDestination.value = SonicDestination.OFFLINE_AI
        }
    }

    fun updateAiText(newContent: String, fileName: String) {
        val bytes = newContent.toByteArray(Charsets.UTF_8)
        _aiRawBytes.value = bytes
        _aiRawText.value = newContent
        _aiFileReport.value = SonicOfflineAiEngine.analyzeFile(fileName, bytes)
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun notifyMessage(msg: String) {
        _toastMessage.value = msg
    }

    fun copyToClipboard(label: String, text: String) {
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        notifyMessage("Copied to clipboard")
    }

    fun refreshSystemState() {
        val ctx = getApplication<Application>()
        _liveDisplay.value = DisplayMetricsReader.readCurrent(ctx)
        _shizukuStatus.value = ShizukuDpiEngine.checkStatus(ctx)
        _storageBreakdown.value = repo.getStorageBreakdown()
        _buildEnv.value = ApkUpdateManager.checkBuildEnvironment(ctx)
    }

    fun loadLaunchableApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _installedApps.value = GameAutomationHelper.getLaunchableApps(getApplication())
        }
    }

    fun applyGamingMode(profile: DpiProfileEntity? = null, launchGame: Boolean = false) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val chosen = profile
                ?: profiles.value.find { it.id == settings.value.activeProfileId }
                ?: profiles.value.firstOrNull { !it.isDefault }
                ?: profiles.value.firstOrNull()
                ?: return@launch

            val res = ShizukuDpiEngine.applyDensity(
                ctx,
                chosen.densityDpi,
                chosen.applyResolution,
                chosen.widthPx,
                chosen.heightPx
            )
            _lastResult.value = res
            _liveDisplay.value = DisplayMetricsReader.readCurrent(ctx)
            _shizukuStatus.value = res.status
            if (!res.verified) {
                repo.recordDiagnostic(
                    module = "DPI Manager",
                    description = "Could not verify ${chosen.densityDpi} DPI",
                    technicalDetails = "Status=${res.status}; Cmd=${res.command}; Output=${res.rawOutput.ifBlank { res.message }}",
                    troubleshooting = "Start Shizuku via Wireless Debugging & grant Sonic DPI access, or run '${res.adbFallbackCommand}'."
                )
            }

            val curBackup = repo.getBackupOnce()
            if (curBackup != null) {
                repo.saveBackup(
                    curBackup.copy(
                        gamingModeActive = res.verified,
                        resolutionModified = res.verified && chosen.applyResolution,
                        lastKnownGoodDensityDpi = if (res.verified) res.afterDpi else curBackup.lastKnownGoodDensityDpi,
                        lastAppliedProfileId = chosen.id,
                        lastAppliedProfileName = chosen.name,
                        lastAppliedSummary = res.message,
                        lastAppliedAt = System.currentTimeMillis()
                    )
                )
            }
            repo.updateProfile(chosen.copy(lastUsedAt = System.currentTimeMillis()))
            repo.saveSettings(settings.value.copy(activeProfileId = chosen.id))

            if (settings.value.notificationControlsEnabled) {
                DpiNotificationManager.showControlNotification(ctx, res.afterDpi, res.verified)
            }

            if (launchGame) {
                val targetPkg = chosen.targetGamePackage.ifBlank { settings.value.selectedGamePackage }
                if (targetPkg.isNotBlank()) {
                    val launched = GameAutomationHelper.launchApp(ctx, targetPkg)
                    notifyMessage(if (launched) "Launched game. ${res.message}" else "Could not launch selected game.")
                } else {
                    notifyMessage(res.message)
                }
            } else {
                notifyMessage(res.message)
            }
        }
    }

    fun restoreNormalMode(isAuto: Boolean = false, reason: String = "Normal Mode restore") {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val curBackup = repo.getBackupOnce()
            val live = DisplayMetricsReader.readCurrent(ctx)
            val res = ShizukuDpiEngine.restoreDefault(
                ctx,
                curBackup?.originalDensityDpi ?: live.densityDpi,
                curBackup?.resolutionModified ?: false
            )
            _lastResult.value = res
            _liveDisplay.value = DisplayMetricsReader.readCurrent(ctx)
            _shizukuStatus.value = res.status
            if (!res.verified) {
                repo.recordDiagnostic(
                    module = "Recovery / Normal Mode",
                    description = "Restoration unverified ($reason)",
                    technicalDetails = "Status=${res.status}; Before=${res.beforeDpi}; After=${res.afterDpi}; Cmd=${res.command}",
                    troubleshooting = "Ensure Shizuku is running or run '${res.adbFallbackCommand}'."
                )
            }

            if (curBackup != null) {
                repo.saveBackup(
                    curBackup.copy(
                        gamingModeActive = false,
                        resolutionModified = false,
                        lastAppliedProfileName = "Original Default",
                        lastAppliedSummary = "$reason: ${res.message}",
                        lastAppliedAt = System.currentTimeMillis()
                    )
                )
            }
            if (settings.value.notificationControlsEnabled) {
                DpiNotificationManager.showControlNotification(ctx, res.afterDpi, false)
            }
            if (!isAuto) notifyMessage(res.message)
        }
    }

    fun emergencyReset() {
        screenMonitor.cancelCountdown("Emergency reset triggered")
        restoreNormalMode(reason = "Emergency Reset")
    }

    fun saveProfile(profile: DpiProfileEntity) {
        viewModelScope.launch {
            repo.saveProfile(profile)
            notifyMessage("Saved profile '${profile.name}'")
        }
    }

    fun deleteProfile(profile: DpiProfileEntity) {
        if (profile.isDefault) {
            notifyMessage("Cannot delete the original baseline profile.")
            return
        }
        viewModelScope.launch {
            repo.deleteProfile(profile)
            notifyMessage("Deleted '${profile.name}'")
        }
    }

    fun updateSettings(transform: (AppSettingsEntity) -> AppSettingsEntity) {
        viewModelScope.launch {
            val next = transform(repo.getSettingsOnce())
            repo.saveSettings(next)
            val ctx = getApplication<Application>()
            if (next.notificationControlsEnabled) {
                DpiNotificationManager.showControlNotification(
                    ctx,
                    _liveDisplay.value.densityDpi,
                    backup.value?.gamingModeActive == true
                )
            } else {
                DpiNotificationManager.dismissControls(ctx)
            }
        }
    }

    fun toggleFloatingController(enable: Boolean) {
        val ctx = getApplication<Application>()
        if (enable && !FloatingEdgeService.canDrawOverlays(ctx)) {
            notifyMessage("Grant 'Display over other apps' permission in Permission Centre first.")
            return
        }
        updateSettings { it.copy(floatingControllerEnabled = enable) }
        if (enable) {
            val s = settings.value
            FloatingEdgeService.start(ctx, s.floatingAlpha, s.floatingSizeDp)
            notifyMessage("Floating Edge Controller enabled")
        } else {
            FloatingEdgeService.stop(ctx)
            notifyMessage("Floating Edge Controller stopped & released")
        }
    }

    fun pinShortcut(kind: String, profile: DpiProfileEntity? = null) {
        val ctx = getApplication<Application>()
        val ok = when (kind) {
            "gaming" -> ShortcutHelper.pinActionShortcut(ctx, "sonic_gaming", "Gaming DPI", ShortcutHelper.ACTION_GAMING, isGamingIcon = true)
            "normal" -> ShortcutHelper.pinActionShortcut(ctx, "sonic_normal", "Normal DPI", ShortcutHelper.ACTION_NORMAL, isGamingIcon = false)
            "emergency" -> ShortcutHelper.pinActionShortcut(ctx, "sonic_reset", "DPI Reset", ShortcutHelper.ACTION_EMERGENCY, isGamingIcon = false)
            "profile" -> profile?.let {
                ShortcutHelper.pinActionShortcut(ctx, "sonic_prof_${it.id}", it.name, ShortcutHelper.ACTION_PROFILE, profileId = it.id)
            } ?: false
            else -> false
        }
        notifyMessage(if (ok) "Shortcut request sent to launcher" else "Launcher does not support pinned shortcuts.")
    }

    fun installExtensionFromJson(json: String) {
        viewModelScope.launch {
            val validated = ExtensionManager.parseAndValidateManifest(json)
            if (validated.valid && validated.extension != null) {
                repo.saveExtension(validated.extension)
                val outFile = File(repo.extensionsDir(), "${validated.extension.id}.json")
                withContext(Dispatchers.IO) { outFile.writeText(validated.extension.manifestRawJson) }
                notifyMessage("Installed '${validated.extension.name}' — ready in File Reader!")
            } else {
                val err = validated.error ?: "Invalid extension manifest"
                repo.recordDiagnostic(
                    module = "Reader Extensions",
                    description = "Extension validation rejected",
                    technicalDetails = err,
                    troubleshooting = "Ensure the manifest is valid JSON, uses a supported engineType, and requests READ_ONLY permissions only."
                )
                notifyMessage(err)
            }
        }
    }

    fun installBuiltInExtension(ext: ReaderExtensionEntity) {
        viewModelScope.launch {
            repo.saveExtension(ext.copy(installedAt = System.currentTimeMillis(), isEnabled = true))
            notifyMessage("Installed '${ext.name}' (no rebuild required)")
        }
    }

    fun setExtensionEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch {
            repo.setExtensionEnabled(id, enabled)
            notifyMessage(if (enabled) "Extension enabled" else "Extension disabled")
        }
    }

    fun deleteExtension(id: String) {
        viewModelScope.launch {
            repo.deleteExtension(id)
            File(repo.extensionsDir(), "$id.json").delete()
            notifyMessage("Extension removed")
        }
    }

    fun applyTheme(theme: UiThemeConfigEntity) {
        viewModelScope.launch {
            repo.saveAndActivateTheme(theme)
            notifyMessage("Theme '${theme.name}' applied live!")
        }
    }

    fun runWorkspacePreFlightAndBackup() {
        viewModelScope.launch {
            val checks = withContext(Dispatchers.IO) { ApkUpdateManager.validateProjectFiles(repo.workspaceDir()) }
            val backupRes = ApkUpdateManager.backupWorkspaceZip(repo.workspaceDir(), repo.backupsDir())
            val allOk = checks.all { it.second }
            val summary = buildString {
                checks.forEach { (label, ok) -> appendLine("${if (ok) "PASS" else "WARN"}: $label") }
                backupRes.onSuccess { appendLine("Backup created: ${it.name}") }
                    .onFailure { appendLine("Backup failed: ${it.message}") }
            }.trim()
            repo.recordBuild(
                BuildHistoryEntity(
                    buildType = "PRE_FLIGHT_BACKUP",
                    versionName = _appIdentity.value.versionName,
                    versionCode = _appIdentity.value.versionCode.toInt(),
                    applicationId = _appIdentity.value.applicationId,
                    status = if (allOk && backupRes.isSuccess) "VALIDATED" else "WARNINGS",
                    logSummary = summary,
                    artifactPath = backupRes.getOrNull()?.absolutePath ?: ""
                )
            )
            refreshSystemState()
            notifyMessage(if (backupRes.isSuccess) "Workspace validated & backed up" else "Pre-flight completed with warnings")
        }
    }

    fun verifyCandidateApk(uri: Uri, name: String) {
        viewModelScope.launch {
            val res = ApkUpdateManager.verifyCandidateApk(getApplication(), uri, name, repo.updatesDir())
            res.onSuccess { v ->
                _pendingApkVerification.value = v
                repo.recordBuild(
                    BuildHistoryEntity(
                        buildType = "APK_VERIFY",
                        versionName = v.versionName,
                        versionCode = v.versionCode.toInt(),
                        applicationId = v.packageName,
                        status = if (v.safeToInstallInPlace) "COMPATIBLE" else "BLOCKED",
                        logSummary = v.message,
                        artifactPath = v.localApkFile.absolutePath
                    )
                )
            }.onFailure { err ->
                repo.recordDiagnostic(
                    module = "Update Studio",
                    description = "APK inspection failed for $name",
                    technicalDetails = err.message ?: "Unknown error",
                    troubleshooting = "Ensure the selected file is a complete, readable Android .apk archive."
                )
                notifyMessage("APK inspection failed: ${err.message}")
            }
        }
    }

    fun clearPendingApk() {
        _pendingApkVerification.value = null
    }

    fun clearCacheSafe() {
        viewModelScope.launch {
            val freed = repo.clearCacheOnly()
            refreshSystemState()
            notifyMessage("Cleared ${com.example.reader.FileFormatEngine.formatBytes(freed)} cache (workspace untouched).")
        }
    }

    fun captureCurrentAsOriginalBaseline() {
        viewModelScope.launch {
            val live = DisplayMetricsReader.readCurrent(getApplication())
            repo.saveBackup(
                DisplayBackupEntity(
                    id = 1,
                    originalDensityDpi = live.densityDpi,
                    originalWidthPx = live.widthPx,
                    originalHeightPx = live.heightPx,
                    originalSmallestWidthDp = live.smallestWidthDp,
                    lastKnownGoodDensityDpi = live.densityDpi,
                    lastKnownGoodWidthPx = live.widthPx,
                    lastKnownGoodHeightPx = live.heightPx,
                    lastAppliedProfileName = "Recaptured Baseline",
                    lastAppliedSummary = "User updated baseline to ${live.densityDpi} DPI (${live.widthPx}x${live.heightPx})",
                    lastAppliedAt = System.currentTimeMillis()
                )
            )
            notifyMessage("Baseline updated to ${live.densityDpi} DPI")
        }
    }

    fun logDiagnostic(module: String, description: String, details: String = "", tip: String = "") {
        viewModelScope.launch {
            repo.recordDiagnostic(module, description, details, tip)
        }
    }

    fun clearDiagnostics() {
        viewModelScope.launch {
            repo.clearDiagnosticLogs()
            notifyMessage("Diagnostic error history cleared")
        }
    }

    fun createBackupSnapshot(label: String) {
        viewModelScope.launch {
            repo.createBackupSnapshot(label)
                .onSuccess { snap ->
                    refreshSystemState()
                    notifyMessage("Created backup '${snap.label}'")
                }
                .onFailure { err ->
                    repo.recordDiagnostic("Backup Centre", "Snapshot failed", err.message ?: "", "Check available local storage space.")
                    notifyMessage("Backup failed: ${err.message}")
                }
        }
    }

    fun deleteBackupSnapshot(snapshot: com.example.data.BackupSnapshotEntity) {
        viewModelScope.launch {
            repo.deleteBackupSnapshot(snapshot)
            refreshSystemState()
            notifyMessage("Deleted backup '${snapshot.label}'")
        }
    }

    fun restoreBackupCategories(json: String, categories: Set<String>) {
        viewModelScope.launch {
            repo.restoreSelectiveFromJson(json, categories)
                .onSuccess { summary ->
                    refreshSystemState()
                    notifyMessage(summary)
                }
                .onFailure { err ->
                    repo.recordDiagnostic("Backup Centre", "Restore failed", err.message ?: "", "Verify the JSON backup file is valid Sonic DPI format.")
                    notifyMessage("Restore failed: ${err.message}")
                }
        }
    }

    fun setSetupStepCompleted(stepId: String, completed: Boolean) {
        viewModelScope.launch {
            repo.setSetupStepCompleted(stepId, completed)
        }
    }
}
