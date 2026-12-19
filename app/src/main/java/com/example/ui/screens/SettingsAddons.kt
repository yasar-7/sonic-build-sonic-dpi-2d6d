package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BackupSnapshotEntity
import com.example.data.DiagnosticLogEntity
import com.example.guidance.RegisteredSetting
import com.example.guidance.SonicRegistry
import com.example.reader.FileFormatEngine
import com.example.ui.MainViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.SonicActionButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SonicAmber
import com.example.ui.theme.SonicCrimson
import com.example.ui.theme.SonicEmerald
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun highlightQueryText(text: String, query: String, highlightColor: Color): AnnotatedString {
    val q = query.trim()
    if (q.isEmpty()) return AnnotatedString(text)
    val terms = q.split(Regex("\\s+")).filter { it.length >= 2 }
        .ifEmpty { listOf(q) }

    return buildAnnotatedString {
        append(text)
        terms.forEach { term ->
            Regex(Regex.escape(term), RegexOption.IGNORE_CASE).findAll(text).forEach { m ->
                addStyle(
                    SpanStyle(
                        color = AmoledBlack,
                        background = highlightColor,
                        fontWeight = FontWeight.Bold
                    ),
                    m.range.first,
                    m.range.last + 1
                )
            }
        }
    }
}

@Composable
fun ContextualHelpDialog(
    setting: RegisteredSetting,
    onDismiss: () -> Unit,
    onNavigate: () -> Unit
) {
    val h = setting.help
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(setting.name, style = MaterialTheme.typography.titleLarge)
                Text("${setting.parentCategory} → ${setting.section}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HelpRow("What it does", h.whatItDoes)
                HelpRow("Why it is needed", h.whyNeeded)
                HelpRow("When enabled", h.whenEnabled)
                HelpRow("When disabled", h.whenDisabled)
                HelpRow("Required permissions", h.requiredPermission)
                HelpRow("Possible risks", h.risks)
                HelpRow("How to restore previous state", h.howToRestore)
                StatusPill("Control: ${setting.exactControlName}", SonicEmerald)
            }
        },
        confirmButton = {
            TextButton(onClick = { onNavigate(); onDismiss() }) { Text("Go to Setting") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun HelpRow(label: String, body: String) {
    Column {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Text(body, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}

@Composable
fun FeatureDirectoryDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableStateOf("Smart Finder") } // Smart Finder | Directory | Buttons
    var query by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .heightIn(max = 680.dp)
                .background(ObsidianSurface, shape = MaterialTheme.shapes.large)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Feature Directory & Smart Finder", style = MaterialTheme.typography.titleLarge)
                    Text("Offline registry • 22 modules • exact button labels", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close directory")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Smart Finder", "Directory", "Buttons").forEach { tab ->
                    FilterChip(selected = activeTab == tab, onClick = { activeTab = tab }, label = { Text(tab) })
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                placeholder = {
                    Text(
                        when (activeTab) {
                            "Smart Finder" -> "e.g. How do I connect Shizuku?"
                            "Buttons" -> "Search exact button label…"
                            else -> "Filter 22 implemented modules…"
                        }
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            when (activeTab) {
                "Smart Finder" -> {
                    if (query.isBlank()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(
                                listOf(
                                    "Where is Gaming DPI?",
                                    "How do I connect Shizuku?",
                                    "Where can I restore normal DPI?",
                                    "How do I change the restoration delay?",
                                    "Where is the floating button?",
                                    "How do I open a .so file?",
                                    "How do I modify a source file?",
                                    "Where can I build an APK?",
                                    "How do I install reader extensions?"
                                )
                            ) { suggestion ->
                                FilterChip(selected = false, onClick = { query = suggestion }, label = { Text(suggestion, maxLines = 1) })
                            }
                        }
                    }
                    val answers = remember(query) { SonicRegistry.smartFindFeatures(query) }
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (answers.isEmpty()) {
                            item {
                                GlassCard {
                                    Text("No matching feature found for '$query'. Try keywords like Shizuku, Floating, Delay, .so, APK, or Extensions.", style = MaterialTheme.typography.bodySmall, color = SonicAmber)
                                }
                            }
                        }
                        items(answers.take(12), key = { it.feature.id }) { ans ->
                            val f = ans.feature
                            GlassCard(padding = PaddingValues(12.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(highlightQueryText(f.name, query, MaterialTheme.colorScheme.primary), style = MaterialTheme.typography.titleMedium)
                                        Text(ans.navPath, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    TextButton(onClick = {
                                        viewModel.navigate(f.destination)
                                        onDismiss()
                                    }) {
                                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open", modifier = Modifier.size(16.dp))
                                        Text(" Open")
                                    }
                                }
                                Text("Button/Control: ${f.buttonNames.joinToString(" • ")}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont), color = SonicEmerald)
                                Spacer(Modifier.height(4.dp))
                                f.steps.forEachIndexed { idx, step ->
                                    Text("${idx + 1}. $step", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                if (f.requiredPermissions.isNotEmpty() && f.requiredPermissions.first() != "None") {
                                    Spacer(Modifier.height(4.dp))
                                    Text("Permission: ${f.requiredPermissions.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = SonicAmber)
                                }
                            }
                        }
                    }
                }

                "Directory" -> {
                    val itemsList = remember(query) {
                        val q = query.trim().lowercase()
                        if (q.isEmpty()) SonicRegistry.featureDirectory
                        else SonicRegistry.featureDirectory.filter {
                            it.name.lowercase().contains(q) ||
                                it.explanation.lowercase().contains(q) ||
                                it.buttonNames.any { b -> b.lowercase().contains(q) } ||
                                it.parentSection.lowercase().contains(q)
                        }
                    }
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(itemsList, key = { it.id }) { f ->
                            GlassCard(padding = PaddingValues(12.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(highlightQueryText(f.name, query, MaterialTheme.colorScheme.primary), style = MaterialTheme.typography.titleMedium)
                                        Text("${f.parentSection} • ${f.location}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                    StatusPill(if (f.status.startsWith("Implemented")) "ACTIVE" else "PARTIAL", if (f.status.startsWith("Implemented")) SonicEmerald else SonicAmber)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(f.explanation, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                Spacer(Modifier.height(4.dp))
                                Text("Buttons: ${f.buttonNames.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text("Status: ${f.status}", style = MaterialTheme.typography.labelSmall, color = SonicAmber)
                                TextButton(onClick = { viewModel.navigate(f.destination); onDismiss() }) {
                                    Text("Open ${f.name}")
                                }
                            }
                        }
                    }
                }

                "Buttons" -> {
                    val filteredBtns = remember(query) {
                        val q = query.trim().lowercase()
                        if (q.isEmpty()) SonicRegistry.buttonReminders
                        else SonicRegistry.buttonReminders.filter {
                            it.buttonLabel.lowercase().contains(q) ||
                                it.moduleName.lowercase().contains(q) ||
                                it.actionDescription.lowercase().contains(q)
                        }
                    }
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filteredBtns, key = { "${it.moduleName}_${it.buttonLabel}" }) { b ->
                            GlassCard(padding = PaddingValues(12.dp), onClick = { viewModel.navigate(b.destination); onDismiss() }) {
                                Text(highlightQueryText(b.buttonLabel, query, MaterialTheme.colorScheme.primary), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                Text(b.navigationPath, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont), color = SonicEmerald)
                                Text(b.actionDescription, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FirstTimeSetupDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val completedRecords by viewModel.setupSteps.collectAsStateWithLifecycle()
    val completedIds = remember(completedRecords) { completedRecords.filter { it.completed }.map { it.stepId }.toSet() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 640.dp)
                .background(ObsidianSurface, shape = MaterialTheme.shapes.large)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("First-Time Setup Guide", style = MaterialTheme.typography.titleLarge)
                    Text("Optional • ${completedIds.size}/${SonicRegistry.setupGuideSteps.size} steps marked done", style = MaterialTheme.typography.labelSmall, color = SonicEmerald)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close setup guide") }
            }
            Text("You can skip or continue later anytime — all unrelated features remain accessible.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)

            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SonicRegistry.setupGuideSteps, key = { it.first }) { (stepId, label, dest) ->
                    val checked = stepId in completedIds
                    GlassCard(padding = PaddingValues(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { viewModel.setSetupStepCompleted(stepId, it) }
                            )
                            Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), color = if (checked) SonicEmerald else MaterialTheme.colorScheme.onBackground)
                            TextButton(onClick = { viewModel.navigate(dest); onDismiss() }) { Text("Open") }
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Skip / Continue Later") }
            }
        }
    }
}

@Composable
fun DiagnosticsDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val logs by viewModel.diagnosticLogs.collectAsStateWithLifecycle()
    var selectedLog by remember { mutableStateOf<DiagnosticLogEntity?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    val exportReport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            scope.launch {
                val report = viewModel.repo.exportDiagnosticsReportText()
                context.contentResolver.openOutputStream(uri)?.use { it.write(report.toByteArray()) }
                viewModel.notifyMessage("Exported diagnostic report")
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 650.dp)
                .background(ObsidianSurface, shape = MaterialTheme.shapes.large)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.BugReport, contentDescription = null, tint = SonicAmber)
                    Text("Diagnostics & Error History (${logs.size})", style = MaterialTheme.typography.titleMedium)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close diagnostics") }
            }
            InfoBanner("Local only. Zero automatic uploads, zero private file contents, passwords, or signing keys.", icon = Icons.Rounded.Info, accent = SonicEmerald)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SonicActionButton(
                    text = "Export Report",
                    icon = Icons.Rounded.Upload,
                    onClick = { exportReport.launch("sonic_diagnostics_report.txt") },
                    outlined = true,
                    modifier = Modifier.weight(1f)
                )
                SonicActionButton(
                    text = "Clear Log",
                    icon = Icons.Rounded.Delete,
                    onClick = { confirmClear = true },
                    color = SonicCrimson,
                    outlined = true
                )
            }

            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (logs.isEmpty()) {
                    item {
                        GlassCard {
                            Text("No recorded errors yet. Shizuku/DPI failures, extension rejections, APK blocks, and backup errors are logged here automatically.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
                items(logs, key = { it.id }) { log ->
                    GlassCard(padding = PaddingValues(12.dp), onClick = { selectedLog = log }) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(log.module, style = MaterialTheme.typography.labelSmall, color = SonicAmber)
                            Text(FileFormatEngine.formatDate(log.timestamp), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        Text(log.description, style = MaterialTheme.typography.bodyMedium)
                        if (log.troubleshooting.isNotBlank()) {
                            Text("Tip: ${log.troubleshooting}", style = MaterialTheme.typography.bodySmall, color = SonicEmerald, maxLines = 2)
                        }
                    }
                }
            }
        }
    }

    selectedLog?.let { log ->
        AlertDialog(
            onDismissRequest = { selectedLog = null },
            title = { Text("${log.module} Error") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(FileFormatEngine.formatDate(log.timestamp), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text(log.description, style = MaterialTheme.typography.bodyMedium)
                    if (log.technicalDetails.isNotBlank()) {
                        Text(log.technicalDetails, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont), color = SonicAmber)
                    }
                    if (log.troubleshooting.isNotBlank()) {
                        Text("Suggested step: ${log.troubleshooting}", style = MaterialTheme.typography.bodySmall, color = SonicEmerald)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedLog = null }) { Text("Close") } }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear Diagnostic History?") },
            text = { Text("This deletes all recorded error log entries locally.") },
            confirmButton = {
                TextButton(onClick = { viewModel.clearDiagnostics(); confirmClear = false }) {
                    Text("Clear", color = SonicCrimson)
                }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun BackupCentreDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snapshots by viewModel.backupSnapshots.collectAsStateWithLifecycle()
    var labelInput by remember { mutableStateOf("") }
    var restoreTargetJson by remember { mutableStateOf<Pair<String, String>?>(null) } // title to json
    var selectedCategories by remember { mutableStateOf(setOf("PROFILES", "BASELINE", "SETTINGS", "THEMES", "EXTENSIONS")) }
    var deletingSnapshot by remember { mutableStateOf<BackupSnapshotEntity?>(null) }

    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                val json = viewModel.repo.exportFullBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                viewModel.notifyMessage("Exported backup JSON")
            }
        }
    }

    val importJson = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                if (raw.isNotBlank()) restoreTargetJson = "Imported JSON File" to raw
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 660.dp)
                .background(ObsidianSurface, shape = MaterialTheme.shapes.large)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Backup & Restore Centre", style = MaterialTheme.typography.titleLarge)
                    Text("Selective category restore • workspace files preserved", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close backup centre") }
            }

            InfoBanner(
                "Backs up DPI profiles, baseline, settings, themes, and extension manifests. Private signing keys and inaccessible system data are NEVER backed up.",
                icon = Icons.Rounded.Info,
                accent = SonicAmber
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = labelInput,
                    onValueChange = { labelInput = it },
                    placeholder = { Text("Snapshot label (e.g. Pre-Update)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                SonicActionButton(
                    text = "Save",
                    icon = Icons.Rounded.Add,
                    onClick = {
                        viewModel.createBackupSnapshot(labelInput.ifBlank { "Backup ${snapshots.size + 1}" })
                        labelInput = ""
                    }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SonicActionButton(
                    text = "Export JSON",
                    icon = Icons.Rounded.Upload,
                    onClick = { exportJson.launch("sonic_dpi_backup.json") },
                    outlined = true,
                    modifier = Modifier.weight(1f)
                )
                SonicActionButton(
                    text = "Import JSON",
                    icon = Icons.Rounded.Download,
                    onClick = { importJson.launch(arrayOf("application/json", "*/*")) },
                    outlined = true,
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = Color(0x1EFFFFFF))

            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (snapshots.isEmpty()) {
                    item {
                        GlassCard {
                            Text("No local snapshots saved yet. Tap Save above to create one.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
                items(snapshots, key = { it.id }) { snap ->
                    GlassCard(padding = PaddingValues(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(snap.label, style = MaterialTheme.typography.titleMedium)
                                Text("${snap.profileCount} profiles • ${FileFormatEngine.formatBytes(snap.sizeBytes)} • ${FileFormatEngine.formatDate(snap.createdAt)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Text("Categories: ${snap.categoriesCsv}", style = MaterialTheme.typography.labelSmall, color = SonicEmerald)
                            }
                            Row {
                                IconButton(onClick = {
                                    val raw = runCatching { File(snap.filePath).readText() }.getOrDefault("")
                                    if (raw.isNotBlank()) restoreTargetJson = snap.label to raw
                                    else viewModel.notifyMessage("Snapshot file missing")
                                }) {
                                    Icon(Icons.Rounded.Restore, contentDescription = "Restore snapshot", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { deletingSnapshot = snap }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete snapshot", tint = SonicCrimson)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    restoreTargetJson?.let { (title, json) ->
        AlertDialog(
            onDismissRequest = { restoreTargetJson = null },
            title = { Text("Restore from '$title'?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Select categories to restore (existing data is only updated after confirmation):", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    listOf("PROFILES", "BASELINE", "SETTINGS", "THEMES", "EXTENSIONS").forEach { cat ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = cat in selectedCategories,
                                onCheckedChange = {
                                    selectedCategories = if (it) selectedCategories + cat else selectedCategories - cat
                                }
                            )
                            Text(cat, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.restoreBackupCategories(json, selectedCategories)
                    restoreTargetJson = null
                }) { Text("Confirm Restore") }
            },
            dismissButton = {
                TextButton(onClick = { restoreTargetJson = null }) { Text("Cancel") }
            }
        )
    }

    deletingSnapshot?.let { snap ->
        AlertDialog(
            onDismissRequest = { deletingSnapshot = null },
            title = { Text("Delete '${snap.label}'?") },
            text = { Text("Removes this local backup snapshot file permanently.") },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteBackupSnapshot(snap); deletingSnapshot = null }) {
                    Text("Delete", color = SonicCrimson)
                }
            },
            dismissButton = { TextButton(onClick = { deletingSnapshot = null }) { Text("Cancel") } }
        )
    }
}
