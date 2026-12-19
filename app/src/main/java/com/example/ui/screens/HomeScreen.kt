package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.dpi.ShizukuStatus
import com.example.reader.FileFormatEngine
import com.example.ui.MainViewModel
import com.example.ui.SonicDestination
import com.example.ui.components.GlassCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.SonicActionButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.SonicAmber
import com.example.ui.theme.SonicCrimson
import com.example.ui.theme.SonicEmerald
import com.example.ui.theme.TextSecondary

@Composable
fun HomeScreen(viewModel: MainViewModel) {
    val live by viewModel.liveDisplay.collectAsStateWithLifecycle()
    val backup by viewModel.backup.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val shizuku by viewModel.shizukuStatus.collectAsStateWithLifecycle()
    val lastResult by viewModel.lastResult.collectAsStateWithLifecycle()
    val countdown by viewModel.screenMonitor.remainingSeconds.collectAsStateWithLifecycle()

    val activeProfile = profiles.find { it.id == settings.activeProfileId }
        ?: profiles.firstOrNull { !it.isDefault }
        ?: profiles.firstOrNull()
    val gamingActive = backup?.gamingModeActive == true

    val shizukuColor = when (shizuku) {
        ShizukuStatus.AUTHORIZED_READY -> SonicEmerald
        ShizukuStatus.INSTALLED_NEEDS_BINDING -> SonicAmber
        ShizukuStatus.NOT_INSTALLED -> SonicCrimson
    }
    val shizukuLabel = when (shizuku) {
        ShizukuStatus.AUTHORIZED_READY -> "Shizuku Ready"
        ShizukuStatus.INSTALLED_NEEDS_BINDING -> "Needs Auth"
        ShizukuStatus.NOT_INSTALLED -> "No Shizuku"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Telemetry Card
        item {
            val primary = MaterialTheme.colorScheme.primary
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                primary.copy(alpha = 0.14f),
                                ObsidianElevated.copy(alpha = 0.92f),
                                Color(0xFF06090F)
                            )
                        )
                    )
                    .border(BorderStroke(1.dp, primary.copy(alpha = 0.35f)), RoundedCornerShape(20.dp))
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${live.manufacturer} ${live.deviceModel}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "Android ${live.androidVersion} (API ${live.sdkInt}) • ${"%.0f".format(live.refreshRateHz)} Hz",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        IconButton(onClick = { viewModel.refreshSystemState() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh Display Metrics", tint = primary)
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = if (gamingActive) "GAMING ACTIVE" else "NORMAL MODE",
                            color = if (gamingActive) primary else SonicEmerald
                        )
                        StatusPill(text = shizukuLabel, color = shizukuColor)
                        if (countdown != null) {
                            StatusPill(text = "RESTORE ${countdown}s", color = SonicAmber)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SonicActionButton(
                            text = "GAMING MODE",
                            icon = Icons.Rounded.Gamepad,
                            onClick = { viewModel.applyGamingMode(activeProfile, launchGame = true) },
                            color = primary,
                            modifier = Modifier.weight(1f),
                            tag = "home_gaming_button"
                        )
                        SonicActionButton(
                            text = "NORMAL",
                            icon = Icons.Rounded.DisplaySettings,
                            onClick = { viewModel.restoreNormalMode() },
                            color = SonicEmerald,
                            outlined = true,
                            modifier = Modifier.weight(0.85f),
                            tag = "home_normal_button"
                        )
                    }
                }
            }
        }

        // Core Display Metrics 2x2 Grid
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "Current DPI",
                    value = "${live.densityDpi}",
                    subtext = "Scale ${"%.2f".format(live.scaledDensity)}x",
                    accent = MaterialTheme.colorScheme.primary,
                    icon = Icons.Rounded.Speed,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Smallest Width",
                    value = "sw${live.smallestWidthDp}dp",
                    subtext = "Baseline sw${backup?.originalSmallestWidthDp ?: live.smallestWidthDp}dp",
                    accent = SonicEmerald,
                    icon = Icons.Rounded.Tune,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "Resolution",
                    value = "${live.widthPx}×${live.heightPx}",
                    subtext = if (backup?.resolutionModified == true) "Modified" else "Native",
                    accent = Color(0xFF38BDF8),
                    icon = Icons.Rounded.DisplaySettings,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Original Backup",
                    value = "${backup?.originalDensityDpi ?: live.densityDpi} DPI",
                    subtext = "Safe Recovery Ready",
                    accent = SonicAmber,
                    icon = Icons.Rounded.Security,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Active Profile & Last Applied Status
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("SELECTED PROFILE", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            activeProfile?.name ?: "Device Default",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            "Target: ${activeProfile?.densityDpi ?: live.densityDpi} DPI" +
                                (if (!activeProfile?.targetGameLabel.isNullOrBlank()) " • ${activeProfile?.targetGameLabel}" else ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    SonicActionButton(
                        text = "RESET",
                        icon = Icons.Rounded.RestartAlt,
                        onClick = { viewModel.emergencyReset() },
                        color = SonicCrimson,
                        outlined = true,
                        tag = "home_emergency_reset"
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Last applied: ${backup?.lastAppliedProfileName ?: "Default"} • ${FileFormatEngine.formatDate(backup?.lastAppliedAt ?: 0L)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Text(
                    backup?.lastAppliedSummary ?: "Baseline ready.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (lastResult?.verified == true) SonicEmerald else SonicAmber
                )
                val fallback = lastResult?.adbFallbackCommand
                if (!fallback.isNullOrBlank() && lastResult?.verified == false) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF06090F))
                            .border(BorderStroke(1.dp, SonicAmber.copy(alpha = 0.35f)), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            fallback,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                            color = SonicAmber,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(onClick = { viewModel.copyToClipboard("ADB DPI Command", fallback) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy ADB command", tint = SonicAmber, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // System-wide honesty note
        item {
            InfoBanner(
                text = "Android wm density/size commands are system-wide (no-root Shizuku/ADB). Per-game profiles use automatic switching and screen-off restoration — resolution is never changed unless explicitly enabled.",
                icon = Icons.Rounded.Info,
                accent = MaterialTheme.colorScheme.primary
            )
        }

        // Quick Module Launcher Grid
        item {
            SectionHeader("All Sonic Modules", "Lightweight lazy-loaded workspace tools")
        }
        item {
            val tiles = listOf(
                Triple("DPI Studio", Icons.Rounded.Tune, SonicDestination.DPI_MANAGER),
                Triple("Gaming Auto", Icons.Rounded.Gamepad, SonicDestination.GAMING),
                Triple("Shortcuts", Icons.Rounded.Widgets, SonicDestination.SHORTCUTS),
                Triple("File Reader", Icons.Rounded.Description, SonicDestination.FILE_READER),
                Triple("Offline AI", Icons.Rounded.AutoAwesome, SonicDestination.OFFLINE_AI),
                Triple("Projects", Icons.Rounded.FolderOpen, SonicDestination.PROJECT_EXPLORER),
                Triple("Dev Studio", Icons.Rounded.Code, SonicDestination.DEV_STUDIO),
                Triple("Extensions", Icons.Rounded.Extension, SonicDestination.EXTENSIONS),
                Triple("Updates", Icons.Rounded.SystemUpdateAlt, SonicDestination.UPDATE_STUDIO),
                Triple("Permissions", Icons.Rounded.Settings, SonicDestination.SETTINGS)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tiles.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { (label, icon, dest) ->
                            ModuleShortcutTile(
                                label = label,
                                icon = icon,
                                onClick = { viewModel.navigate(dest) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        // Quick Settings & Overlay status footer
        item {
            GlassCard(padding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Build, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                        Column {
                            Text("Quick Settings & Recovery", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Overlay: ${if (settings.floatingControllerEnabled) "ON" else "OFF (default)"} • Screen-off: ${if (settings.screenOffRestoreEnabled) "${settings.screenOffDelaySeconds}s" else "OFF"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    StatusPill(
                        text = if (settings.floatingControllerEnabled) "LIVE" else "LOW RAM",
                        color = if (settings.floatingControllerEnabled) MaterialTheme.colorScheme.primary else SonicEmerald
                    )
                }
            }
        }
    }
}

@Composable
private fun ModuleShortcutTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        padding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
        onClick = onClick
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
            Text(
                label,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
