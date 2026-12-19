package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.dpi.ShizukuDpiEngine
import com.example.dpi.ShizukuStatus
import com.example.gaming.GameAutomationHelper
import com.example.guidance.RegisteredSetting
import com.example.guidance.SonicRegistry
import com.example.overlay.FloatingEdgeService
import com.example.reader.FileFormatEngine
import com.example.shortcuts.DpiNotificationManager
import com.example.ui.MainViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.SonicActionButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.SonicAmber
import com.example.ui.theme.SonicEmerald
import com.example.ui.theme.TextSecondary
import com.example.update.ApkUpdateManager
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(viewModel: MainViewModel, onConnectShizuku: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val shizuku by viewModel.shizukuStatus.collectAsStateWithLifecycle()
    val storage by viewModel.storageBreakdown.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnosticLogs.collectAsStateWithLifecycle()
    val snapshots by viewModel.backupSnapshots.collectAsStateWithLifecycle()

    // Part 19 Add-on state (strictly local, zero alteration to existing design system)
    var searchQuery by remember { mutableStateOf("") }
    var helpTarget by remember { mutableStateOf<RegisteredSetting?>(null) }
    var showDirectory by remember { mutableStateOf(false) }
    var showSetupGuide by remember { mutableStateOf(false) }
    var showDiagnostics by remember { mutableStateOf(false) }
    var showBackupCentre by remember { mutableStateOf(false) }
    var permRefreshTick by remember { mutableIntStateOf(0) }

    // Recheck real permission states automatically upon returning from Android Settings
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshSystemState()
        permRefreshTick++
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permRefreshTick++
        if (!granted) {
            viewModel.logDiagnostic(
                module = "Permission Centre",
                description = "POST_NOTIFICATIONS denied by user",
                tip = "Optional — enable only if you want Notification Controls on Android 13+."
            )
        }
        viewModel.notifyMessage(if (granted) "Notification permission granted" else "Notification permission denied")
    }

    val exportBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                val json = viewModel.repo.exportFullBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                viewModel.notifyMessage("Full backup exported")
            }
        }
    }

    val importBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                viewModel.repo.importFullBackupJson(raw)
                    .onSuccess { viewModel.notifyMessage("Restored $it profile(s) from backup") }
                    .onFailure {
                        viewModel.logDiagnostic("Backup Centre", "Import failed", it.message ?: "", "Ensure file is a valid Sonic JSON backup.")
                        viewModel.notifyMessage("Restore failed: ${it.message}")
                    }
            }
        }
    }

    val hasUsage = remember(permRefreshTick) { GameAutomationHelper.hasUsageAccess(context) }
    val hasOverlay = remember(permRefreshTick) { FloatingEdgeService.canDrawOverlays(context) }
    val hasNotif = remember(permRefreshTick) { DpiNotificationManager.hasNotificationPermission(context) }
    val hasInstall = remember(permRefreshTick) { ApkUpdateManager.canRequestPackageInstalls(context) }
    val hasSafProject = settings.selectedSafProjectUri.isNotBlank()

    val searchResults = remember(searchQuery) { SonicRegistry.searchSettings(searchQuery) }
    val helpById = remember { SonicRegistry.registeredSettings.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // --- A. Global Settings Search (Top of Settings) ---
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                placeholder = { Text("Search settings (Shizuku, Floating, Screen off, Font…)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (searchQuery.isNotBlank()) {
            if (searchResults.isEmpty()) {
                item {
                    GlassCard(borderColor = SonicAmber.copy(alpha = 0.4f)) {
                        Text(
                            "No registered settings matched \"$searchQuery\". Try: Shizuku, Floating, Screen off, Delay, Font, Backup, or Diagnostics.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SonicAmber
                        )
                    }
                }
            } else {
                item {
                    Text("Matching Settings (${searchResults.size})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                items(searchResults, key = { "sr_${it.id}" }) { item ->
                    GlassCard(
                        padding = PaddingValues(12.dp),
                        onClick = {
                            if (item.destination != com.example.ui.SonicDestination.SETTINGS) {
                                viewModel.navigate(item.destination)
                            } else {
                                helpTarget = item
                            }
                        }
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    highlightQueryText(item.name, searchQuery, MaterialTheme.colorScheme.primary),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    "${item.parentCategory} → ${item.section}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    highlightQueryText(item.shortSummary, searchQuery, MaterialTheme.colorScheme.primary),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            IconButton(onClick = { helpTarget = item }) {
                                Icon(Icons.Rounded.HelpOutline, contentDescription = "Contextual help", tint = TextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // --- B/C/G/H/I. Smart Guidance, Feature Directory, Setup, Diagnostics & Backup Shortcuts ---
        item {
            GlassCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)) {
                Text("Smart Guidance & Tools", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SonicActionButton(
                        text = "Feature Directory",
                        icon = Icons.Rounded.Explore,
                        onClick = { showDirectory = true },
                        modifier = Modifier.weight(1f)
                    )
                    SonicActionButton(
                        text = "Setup Guide",
                        icon = Icons.Rounded.VerifiedUser,
                        onClick = { showSetupGuide = true },
                        outlined = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SonicActionButton(
                        text = "Diagnostics (${diagnostics.size})",
                        icon = Icons.Rounded.BugReport,
                        onClick = { showDiagnostics = true },
                        color = if (diagnostics.isEmpty()) SonicEmerald else SonicAmber,
                        outlined = true,
                        modifier = Modifier.weight(1f)
                    )
                    SonicActionButton(
                        text = "Backup (${snapshots.size})",
                        icon = Icons.Rounded.Backup,
                        onClick = { showBackupCentre = true },
                        outlined = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // --- Existing Permission Centre + Health Check Badges ---
        item { SectionHeader("Permission Centre", "Health check refreshes automatically on return") }

        item {
            PermissionRow(
                title = "Shizuku Authorization",
                description = "Primary no-root engine for wm density / wm size commands.",
                granted = shizuku == ShizukuStatus.AUTHORIZED_READY,
                badge = when (shizuku) {
                    ShizukuStatus.AUTHORIZED_READY -> "GRANTED"
                    ShizukuStatus.INSTALLED_NEEDS_BINDING -> "NEEDS ATTENTION"
                    ShizukuStatus.NOT_INSTALLED -> "NOT GRANTED"
                },
                onHelp = { helpTarget = helpById["shizuku_auth"] },
                onAction = {
                    onConnectShizuku()
                }
            )
        }
        item {
            PermissionRow(
                title = "Usage Access",
                description = "Optional low-overhead game-exit detection via UsageStatsManager.",
                granted = hasUsage,
                badge = if (hasUsage) "GRANTED" else if (settings.gameExitRestoreEnabled) "NEEDS ATTENTION" else "NOT REQUIRED",
                onHelp = { helpTarget = helpById["usage_access"] },
                onAction = { GameAutomationHelper.openUsageAccessSettings(context) }
            )
        }
        item {
            PermissionRow(
                title = "Display Over Other Apps",
                description = "Required ONLY if you enable the optional Floating Edge Controller (default OFF).",
                granted = hasOverlay,
                badge = if (hasOverlay) "GRANTED" else if (settings.floatingControllerEnabled) "NEEDS ATTENTION" else "NOT REQUIRED",
                onHelp = { helpTarget = helpById["floating_enable"] },
                onAction = {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
            )
        }
        item {
            val notifBadge = when {
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> "NOT REQUIRED"
                hasNotif -> "GRANTED"
                settings.notificationControlsEnabled -> "NEEDS ATTENTION"
                else -> "NOT GRANTED"
            }
            PermissionRow(
                title = "Notifications (Android 13+)",
                description = "Optional notification bar Gaming / Normal / Reset controls.",
                granted = hasNotif || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU,
                badge = notifBadge,
                onHelp = { helpTarget = helpById["notification_controls"] },
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            )
        }
        item {
            PermissionRow(
                title = "Install Unknown Apps",
                description = "Used only when confirming a signature-verified APK in Update Studio.",
                granted = hasInstall,
                badge = if (hasInstall) "GRANTED" else "NOT GRANTED",
                onHelp = { helpTarget = helpById["install_unknown_apps"] },
                onAction = { ApkUpdateManager.openInstallUnknownAppsSettings(context) }
            )
        }
        item {
            PermissionRow(
                title = "Storage Access Framework (SAF)",
                description = "Zero broad storage permissions — link folders on demand inside Project Explorer or File Reader.",
                granted = hasSafProject,
                badge = if (hasSafProject) "GRANTED" else "NOT REQUIRED",
                onAction = { viewModel.navigate(com.example.ui.SonicDestination.PROJECT_EXPLORER) }
            )
        }

        // Reboot Recovery Toggle (existing card preserved)
        item {
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Reboot Recovery Check", style = MaterialTheme.typography.titleMedium)
                            Text("Restores normal DPI after reboot if Gaming Mode stayed active", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                    IconButton(onClick = { helpTarget = helpById["reboot_recovery"] }) {
                        Icon(Icons.Rounded.HelpOutline, contentDescription = "Help for Reboot Recovery", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                    Switch(
                        checked = settings.rebootRecoveryEnabled,
                        onCheckedChange = { v -> viewModel.updateSettings { it.copy(rebootRecoveryEnabled = v) } }
                    )
                }
            }
        }

        // Transparency Card: Permissions NOT Requested
        item {
            InfoBanner(
                text = "Not Requested: Root (su), Device Admin, INTERNET, QUERY_ALL_PACKAGES, MANAGE_EXTERNAL_STORAGE, or Accessibility Services. Files use Storage Access Framework (SAF) only.",
                icon = Icons.Rounded.Security,
                accent = SonicEmerald
            )
        }

        // Data Backup & Cache Storage (existing card preserved + Backup Centre button)
        item { SectionHeader("Data Management & Storage", "Local-first Room DB • cache clean never deletes workspace") }
        item {
            GlassCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Total App Files: ${FileFormatEngine.formatBytes(storage.totalBytes)}", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
                Text("Workspace: ${FileFormatEngine.formatBytes(storage.workspaceBytes)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text("Backups: ${FileFormatEngine.formatBytes(storage.backupsBytes)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text("Extensions: ${FileFormatEngine.formatBytes(storage.extensionsBytes)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text("Update APKs: ${FileFormatEngine.formatBytes(storage.updatesBytes)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text("Temporary Cache: ${FileFormatEngine.formatBytes(storage.cacheBytes)}", style = MaterialTheme.typography.bodySmall, color = SonicAmber)
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SonicActionButton(
                        text = "Export Backup",
                        icon = Icons.Rounded.Upload,
                        onClick = { exportBackup.launch("sonic_dpi_full_backup.json") },
                        modifier = Modifier.weight(1f)
                    )
                    SonicActionButton(
                        text = "Restore",
                        icon = Icons.Rounded.Download,
                        onClick = { importBackup.launch(arrayOf("application/json", "*/*")) },
                        outlined = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                SonicActionButton(
                    text = "Clear Cache Only",
                    icon = Icons.Rounded.CleaningServices,
                    onClick = { viewModel.clearCacheSafe() },
                    color = SonicAmber,
                    outlined = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = { showBackupCentre = true }, modifier = Modifier.align(Alignment.End)) {
                    Text("Open Backup Centre")
                }
            }
        }

        // Honest Known Limitations (existing card preserved)
        item {
            GlassCard(borderColor = SonicAmber.copy(alpha = 0.35f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = SonicAmber)
                    Text("Honest Architecture & Limitations", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "• No root: wm density/size require Shizuku authorization or manual ADB shell.\n" +
                        "• System-wide DPI: Android does not offer true isolated per-app density via shell commands.\n" +
                        "• 7Z archives & legacy binary DOC/XLS/PPT rely on best-effort string extraction or external tools.\n" +
                        "• Full Gradle APK compilation is run on PC/CI, not inside a 4 GB RAM phone.\n" +
                        "• Offline AI runs deterministic parsers immediately; quantized GGUF neural chat requires a native llama.cpp runtime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }

    // Add-on Dialogs
    helpTarget?.let { target ->
        ContextualHelpDialog(
            setting = target,
            onDismiss = { helpTarget = null },
            onNavigate = { viewModel.navigate(target.destination) }
        )
    }
    if (showDirectory) {
        FeatureDirectoryDialog(viewModel = viewModel, onDismiss = { showDirectory = false })
    }
    if (showSetupGuide) {
        FirstTimeSetupDialog(viewModel = viewModel, onDismiss = { showSetupGuide = false })
    }
    if (showDiagnostics) {
        DiagnosticsDialog(viewModel = viewModel, onDismiss = { showDiagnostics = false })
    }
    if (showBackupCentre) {
        BackupCentreDialog(viewModel = viewModel, onDismiss = { showBackupCentre = false })
    }
}

@Composable
private fun PermissionRow(
    title: String,
    description: String,
    granted: Boolean,
    badge: String = if (granted) "GRANTED" else "OFF / NEEDED",
    onHelp: (() -> Unit)? = null,
    onAction: () -> Unit
) {
    GlassCard(padding = PaddingValues(12.dp), onClick = onAction) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            if (onHelp != null) {
                IconButton(onClick = onHelp) {
                    Icon(Icons.Rounded.HelpOutline, contentDescription = "Help for $title", tint = TextSecondary, modifier = Modifier.size(18.dp))
                }
            }
            StatusPill(
                badge,
                when (badge) {
                    "GRANTED" -> SonicEmerald
                    "NOT REQUIRED" -> MaterialTheme.colorScheme.primary
                    else -> SonicAmber
                }
            )
        }
    }
}
