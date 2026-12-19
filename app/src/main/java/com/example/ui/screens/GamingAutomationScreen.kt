package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gaming.GameAutomationHelper
import com.example.ui.MainViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.SonicActionButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.SonicAmber
import com.example.ui.theme.SonicEmerald
import com.example.ui.theme.TextSecondary

@Composable
fun GamingAutomationScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val apps by viewModel.installedApps.collectAsStateWithLifecycle()
    val countdown by viewModel.screenMonitor.remainingSeconds.collectAsStateWithLifecycle()
    val monitorStatus by viewModel.screenMonitor.statusText.collectAsStateWithLifecycle()

    val hasUsage = remember { GameAutomationHelper.hasUsageAccess(context) }
    var customDelayText by remember(settings.screenOffDelaySeconds) {
        mutableStateOf(settings.screenOffDelaySeconds.toString())
    }
    var appFilter by remember { mutableStateOf("") }

    val selectedProfile = profiles.find { it.id == settings.activeProfileId } ?: profiles.firstOrNull { !it.isDefault }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Screen-Off Restoration (ON, 10s default!)
        item {
            GlassCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Screen-Off Restoration", style = MaterialTheme.typography.titleMedium)
                            Text("Default ON • ${settings.screenOffDelaySeconds}s delay", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                    Switch(
                        checked = settings.screenOffRestoreEnabled,
                        onCheckedChange = { v -> viewModel.updateSettings { it.copy(screenOffRestoreEnabled = v) } }
                    )
                }

                Spacer(Modifier.height(8.dp))
                Text("Countdown presets:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(5, 10, 15, 30)) { sec ->
                        FilterChip(
                            selected = settings.screenOffDelaySeconds == sec,
                            onClick = { viewModel.updateSettings { it.copy(screenOffDelaySeconds = sec) } },
                            label = { Text("${sec}s") }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customDelayText,
                        onValueChange = { customDelayText = it.filter(Char::isDigit) },
                        label = { Text("Custom seconds (3–300)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    SonicActionButton(
                        text = "Set",
                        icon = Icons.Rounded.Timer,
                        onClick = {
                            val sec = (customDelayText.toIntOrNull() ?: 10).coerceIn(3, 300)
                            viewModel.updateSettings { it.copy(screenOffDelaySeconds = sec) }
                            viewModel.notifyMessage("Screen-off delay set to ${sec}s")
                        },
                        outlined = true
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Cancel if screen turns on", style = MaterialTheme.typography.bodyLarge)
                        Text("Cancels countdown when unlocking before timer finishes", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Switch(
                        checked = settings.cancelOnScreenOn,
                        onCheckedChange = { v -> viewModel.updateSettings { it.copy(cancelOnScreenOn = v) } }
                    )
                }
                Spacer(Modifier.height(6.dp))
                StatusPill(
                    text = if (countdown != null) "COUNTDOWN: ${countdown}s" else monitorStatus,
                    color = if (countdown != null) SonicAmber else SonicEmerald
                )
            }
        }

        // Honest note on screen-off
        item {
            InfoBanner(
                text = "Screen turning off does NOT guarantee the game has closed — it only indicates the display went to sleep. Keep Cancel on Screen-On enabled to avoid interrupting quick pauses.",
                icon = Icons.Rounded.Info,
                accent = SonicAmber
            )
        }

        // Game-Exit Automation via Usage Access
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, tint = if (hasUsage) SonicEmerald else SonicAmber)
                        Column {
                            Text("Game-Exit Restoration", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (hasUsage) "Usage Access granted (low-overhead events)" else "Requires Usage Access permission",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Switch(
                        checked = settings.gameExitRestoreEnabled,
                        onCheckedChange = { v ->
                            if (v && !GameAutomationHelper.hasUsageAccess(context)) {
                                GameAutomationHelper.openUsageAccessSettings(context)
                                viewModel.notifyMessage("Enable Usage Access for Sonic DPI, then return.")
                            } else {
                                viewModel.updateSettings { it.copy(gameExitRestoreEnabled = v) }
                            }
                        }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SonicActionButton(
                        text = "Manual Restore",
                        icon = Icons.Rounded.Restore,
                        onClick = { viewModel.restoreNormalMode(reason = "Manual Gaming Restore") },
                        color = SonicEmerald,
                        outlined = true,
                        modifier = Modifier.weight(1f)
                    )
                    if (!hasUsage) {
                        SonicActionButton(
                            text = "Grant Usage",
                            icon = Icons.Rounded.Visibility,
                            onClick = { GameAutomationHelper.openUsageAccessSettings(context) },
                            color = SonicAmber,
                            outlined = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Launch Gaming Session Card
        item {
            SectionHeader("Selected Game & Profile", "One-tap apply DPI → verify → launch")
            GlassCard {
                Text(
                    "Game: ${settings.selectedGameLabel.ifBlank { "None selected" }}",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    "Profile: ${selectedProfile?.name ?: "Default"} (${selectedProfile?.densityDpi ?: 480} DPI)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(10.dp))
                SonicActionButton(
                    text = "Apply DPI & Launch Game",
                    icon = Icons.Rounded.Launch,
                    onClick = { viewModel.applyGamingMode(selectedProfile, launchGame = true) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Installed Launchable Apps Picker
        item {
            OutlinedTextField(
                value = appFilter,
                onValueChange = { appFilter = it },
                label = { Text("Filter installed games / apps") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        val filtered = apps.filter {
            appFilter.isBlank() || it.label.contains(appFilter, true) || it.packageName.contains(appFilter, true)
        }
        items(filtered.take(25), key = { it.packageName }) { app ->
            val picked = settings.selectedGamePackage == app.packageName
            GlassCard(
                padding = PaddingValues(12.dp),
                borderColor = if (picked) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else androidx.compose.ui.graphics.Color(0x1EFFFFFF),
                onClick = {
                    viewModel.updateSettings {
                        it.copy(selectedGamePackage = app.packageName, selectedGameLabel = app.label)
                    }
                    viewModel.notifyMessage("Selected ${app.label}")
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Gamepad, contentDescription = null, tint = if (picked) MaterialTheme.colorScheme.primary else TextSecondary, modifier = Modifier.size(20.dp))
                        Column {
                            Text(app.label, style = MaterialTheme.typography.bodyLarge)
                            Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                    if (picked) StatusPill("TARGET", MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
