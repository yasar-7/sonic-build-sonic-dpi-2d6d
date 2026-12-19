package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DpiProfileEntity
import com.example.dpi.DisplayMetricsReader
import com.example.dpi.ShizukuDpiEngine
import com.example.ui.MainViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SonicActionButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.SonicAmber
import com.example.ui.theme.SonicCrimson
import com.example.ui.theme.SonicEmerald
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun DpiManagerScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val live by viewModel.liveDisplay.collectAsStateWithLifecycle()
    val backup by viewModel.backup.collectAsStateWithLifecycle()
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val apps by viewModel.installedApps.collectAsStateWithLifecycle()

    var previewDpi by remember(live.densityDpi) { mutableFloatStateOf(480f) }
    var editingProfile by remember { mutableStateOf<DpiProfileEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val exportProfilesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = viewModel.repo.exportFullBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                viewModel.notifyMessage("Exported DPI profiles & settings backup")
            }
        }
    }

    val importProfilesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                val res = viewModel.repo.importFullBackupJson(raw)
                res.onSuccess { viewModel.notifyMessage("Imported $it profile(s)") }
                    .onFailure { viewModel.notifyMessage("Import failed: ${it.message}") }
            }
        }
    }

    val baselineDpi = backup?.originalDensityDpi ?: live.densityDpi
    val previewSw = DisplayMetricsReader.calculateSmallestWidth(live.widthPx, live.heightPx, previewDpi.toInt())
    val scaleRatio = (baselineDpi.toFloat() / previewDpi).coerceIn(0.6f, 1.5f)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Safe DPI Preview Studio
        item {
            GlassCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Preview, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Safe DPI Preview Studio", style = MaterialTheme.typography.titleMedium)
                    }
                    StatusPill("NO APPLY YET", SonicEmerald)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Compare current (${live.densityDpi} DPI) vs preview (${previewDpi.toInt()} DPI • sw${previewSw}dp). Nothing changes until you tap Apply.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Slider(
                    value = previewDpi,
                    onValueChange = { previewDpi = it },
                    valueRange = 280f..640f,
                    steps = 35
                )

                // Live visual scaling preview box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF05080F))
                        .border(BorderStroke(1.dp, Color(0x22FFFFFF)), RoundedCornerShape(12.dp))
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy((10 * scaleRatio).dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size((36 * scaleRatio).dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Apps,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size((20 * scaleRatio).dp)
                                )
                            }
                            Column {
                                Text(
                                    "Sample UI Title",
                                    fontSize = (14f * scaleRatio).sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    "Layout scale: ${"%.0f".format(scaleRatio * 100)}%",
                                    fontSize = (11f * scaleRatio).sp,
                                    color = TextSecondary
                                )
                            }
                        }
                        Text(
                            "${previewDpi.toInt()}",
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFont),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SonicActionButton(
                        text = "Apply ${previewDpi.toInt()} DPI",
                        icon = Icons.Rounded.PlayArrow,
                        onClick = {
                            viewModel.applyGamingMode(
                                DpiProfileEntity(
                                    name = "Preview (${previewDpi.toInt()} DPI)",
                                    densityDpi = previewDpi.toInt(),
                                    widthPx = live.widthPx,
                                    heightPx = live.heightPx
                                )
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SonicActionButton(
                        text = "ADB Cmd",
                        icon = Icons.Rounded.ContentCopy,
                        onClick = {
                            val cmd = "adb shell ${ShizukuDpiEngine.buildDensityCommand(previewDpi.toInt())}"
                            viewModel.copyToClipboard("ADB Command", cmd)
                        },
                        outlined = true,
                        color = SonicAmber
                    )
                }
            }
        }

        // Actions Header
        item {
            SectionHeader(
                title = "DPI Profiles (${profiles.size})",
                subtitle = "Unlimited local profiles • export/import JSON",
                trailing = {
                    Row {
                        IconButton(onClick = { importProfilesLauncher.launch(arrayOf("application/json", "*/*")) }) {
                            Icon(Icons.Rounded.Download, contentDescription = "Import Profiles", tint = TextSecondary)
                        }
                        IconButton(onClick = { exportProfilesLauncher.launch("sonic_dpi_profiles.json") }) {
                            Icon(Icons.Rounded.Upload, contentDescription = "Export Profiles", tint = TextSecondary)
                        }
                        IconButton(onClick = { showCreateDialog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = "New Profile", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            )
        }

        // Profile List
        items(profiles, key = { it.id }) { profile ->
            val isSelected = settings.activeProfileId == profile.id
            val sw = DisplayMetricsReader.calculateSmallestWidth(profile.widthPx, profile.heightPx, profile.densityDpi)
            GlassCard(
                borderColor = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else Color(0x1EFFFFFF)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(profile.name, style = MaterialTheme.typography.titleMedium)
                            if (profile.isDefault) StatusPill("BASELINE", SonicEmerald)
                            if (isSelected && !profile.isDefault) StatusPill("ACTIVE", MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${profile.densityDpi} DPI • sw${sw}dp • ${profile.widthPx}×${profile.heightPx}" +
                                if (profile.applyResolution) " (Res override ON)" else "",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (profile.targetGameLabel.isNotBlank()) {
                            Text("Game: ${profile.targetGameLabel}", style = MaterialTheme.typography.bodySmall, color = SonicAmber)
                        }
                        if (profile.notes.isNotBlank()) {
                            Text(profile.notes, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = { editingProfile = profile }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit profile", tint = TextSecondary, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = {
                            viewModel.saveProfile(
                                profile.copy(
                                    id = 0,
                                    name = "${profile.name} Copy",
                                    isDefault = false,
                                    createdAt = System.currentTimeMillis()
                                )
                            )
                        }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate profile", tint = TextSecondary, modifier = Modifier.size(20.dp))
                        }
                        if (!profile.isDefault) {
                            IconButton(onClick = { viewModel.deleteProfile(profile) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete profile", tint = SonicCrimson, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                    SonicActionButton(
                        text = "Apply",
                        icon = Icons.Rounded.PlayArrow,
                        onClick = { viewModel.applyGamingMode(profile, launchGame = false) },
                        color = if (profile.isDefault) SonicEmerald else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Recovery Card
        item {
            GlassCard(borderColor = SonicAmber.copy(alpha = 0.35f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = SonicAmber)
                    Text("Automatic Recovery & Baseline", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Original backup: ${backup?.originalDensityDpi ?: live.densityDpi} DPI (${backup?.originalWidthPx ?: live.widthPx}×${backup?.originalHeightPx ?: live.heightPx}). Last-known-good: ${backup?.lastKnownGoodDensityDpi ?: live.densityDpi} DPI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SonicActionButton(
                        text = "Emergency Reset",
                        icon = Icons.Rounded.RestartAlt,
                        onClick = { viewModel.emergencyReset() },
                        color = SonicCrimson,
                        outlined = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { viewModel.captureCurrentAsOriginalBaseline() }) {
                        Text("Recapture Baseline", color = SonicAmber)
                    }
                }
            }
        }
    }

    if (showCreateDialog || editingProfile != null) {
        ProfileEditorDialog(
            initial = editingProfile ?: DpiProfileEntity(
                name = "",
                densityDpi = 480,
                widthPx = live.widthPx,
                heightPx = live.heightPx
            ),
            availableGames = apps.map { it.packageName to it.label },
            onDismiss = {
                showCreateDialog = false
                editingProfile = null
            },
            onSave = { saved ->
                viewModel.saveProfile(saved)
                showCreateDialog = false
                editingProfile = null
            }
        )
    }
}

@Composable
private fun ProfileEditorDialog(
    initial: DpiProfileEntity,
    availableGames: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onSave: (DpiProfileEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var dpiText by remember { mutableStateOf(initial.densityDpi.toString()) }
    var notes by remember { mutableStateOf(initial.notes) }
    var applyRes by remember { mutableStateOf(initial.applyResolution) }
    var widthText by remember { mutableStateOf(initial.widthPx.toString()) }
    var heightText by remember { mutableStateOf(initial.heightPx.toString()) }
    var gamePkg by remember { mutableStateOf(initial.targetGamePackage) }
    var gameLabel by remember { mutableStateOf(initial.targetGameLabel) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "New DPI Profile" else "Edit Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Profile Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dpiText,
                    onValueChange = { dpiText = it.filter(Char::isDigit) },
                    label = { Text("Density DPI (200–720)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = applyRes, onCheckedChange = { applyRes = it })
                    Text("Modify resolution (advanced)", style = MaterialTheme.typography.bodySmall)
                }
                if (applyRes) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = widthText,
                            onValueChange = { widthText = it.filter(Char::isDigit) },
                            label = { Text("Width") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = heightText,
                            onValueChange = { heightText = it.filter(Char::isDigit) },
                            label = { Text("Height") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (availableGames.isNotEmpty()) {
                    Text("Assign game (optional): ${gameLabel.ifBlank { "None" }}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        availableGames.take(3).forEach { (pkg, label) ->
                            TextButton(onClick = { gamePkg = pkg; gameLabel = label }) {
                                Text(label.take(10), fontSize = 11.sp)
                            }
                        }
                        if (gamePkg.isNotBlank()) {
                            TextButton(onClick = { gamePkg = ""; gameLabel = "" }) {
                                Text("Clear", fontSize = 11.sp, color = SonicCrimson)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val dpi = (dpiText.toIntOrNull() ?: 480).coerceIn(200, 720)
                onSave(
                    initial.copy(
                        name = name.trim().ifBlank { "Profile $dpi" },
                        densityDpi = dpi,
                        widthPx = widthText.toIntOrNull() ?: initial.widthPx,
                        heightPx = heightText.toIntOrNull() ?: initial.heightPx,
                        applyResolution = applyRes,
                        targetGamePackage = gamePkg,
                        targetGameLabel = gameLabel,
                        notes = notes.trim()
                    )
                )
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
