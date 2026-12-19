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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.overlay.FloatingEdgeService
import com.example.shortcuts.DpiNotificationManager
import com.example.ui.MainViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SonicActionButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.SonicAmber
import com.example.ui.theme.SonicCrimson
import com.example.ui.theme.SonicEmerald
import com.example.ui.theme.TextSecondary

@Composable
fun ShortcutsScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.updateSettings { it.copy(notificationControlsEnabled = true) }
            viewModel.notifyMessage("Notification controls enabled")
        } else {
            viewModel.notifyMessage("Notification permission denied")
        }
    }

    val canOverlay = FloatingEdgeService.canDrawOverlays(context)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Floating Edge Controller (default OFF!)
        item {
            GlassCard(borderColor = if (settings.floatingControllerEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else androidx.compose.ui.graphics.Color(0x1EFFFFFF)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.BubbleChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Floating Edge Controller", style = MaterialTheme.typography.titleMedium)
                            Text("Lightweight handle • zero blur • no polling", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                    Switch(
                        checked = settings.floatingControllerEnabled,
                        onCheckedChange = { enable ->
                            if (enable && !FloatingEdgeService.canDrawOverlays(context)) {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { context.startActivity(intent) }
                                viewModel.notifyMessage("Grant overlay permission then toggle ON again.")
                            } else {
                                viewModel.toggleFloatingController(enable)
                            }
                        }
                    )
                }
                Spacer(Modifier.height(6.dp))
                StatusPill(
                    text = if (canOverlay) "OVERLAY PERMISSION OK" else "NEEDS OVERLAY PERMISSION",
                    color = if (canOverlay) SonicEmerald else SonicAmber
                )
                Spacer(Modifier.height(10.dp))
                Text("Transparency: ${(settings.floatingAlpha * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Slider(
                    value = settings.floatingAlpha,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(floatingAlpha = v) } },
                    valueRange = 0.35f..1.0f
                )
                Text("Handle Size: ${settings.floatingSizeDp} dp", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Slider(
                    value = settings.floatingSizeDp.toFloat(),
                    onValueChange = { v -> viewModel.updateSettings { it.copy(floatingSizeDp = v.toInt()) } },
                    valueRange = 40f..64f
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Hide handle during gaming", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = settings.floatingHideInGaming,
                        onCheckedChange = { v -> viewModel.updateSettings { it.copy(floatingHideInGaming = v) } }
                    )
                }
            }
        }

        // Notification Controls
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Notifications, contentDescription = null, tint = SonicEmerald)
                        Column {
                            Text("Notification Controls", style = MaterialTheme.typography.titleMedium)
                            Text("Shows live DPI with Gaming / Normal / Reset buttons", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                    Switch(
                        checked = settings.notificationControlsEnabled,
                        onCheckedChange = { enable ->
                            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !DpiNotificationManager.hasNotificationPermission(context)
                            ) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.updateSettings { it.copy(notificationControlsEnabled = enable) }
                            }
                        }
                    )
                }
            }
        }

        // Android Quick Settings Tiles
        item {
            GlassCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ViewQuilt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Android Quick Settings Tiles", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Two native TileServices are registered: 'Gaming DPI' and 'Normal DPI'. Pull down the Quick Settings shade → Edit → drag them into your active tiles.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill("Gaming DPI Tile", MaterialTheme.colorScheme.primary)
                    StatusPill("Normal DPI Tile", SonicEmerald)
                }
            }
        }

        // Home Screen Pinned Shortcuts
        item {
            SectionHeader("Home Screen Shortcuts", "Pin 1-tap controls directly onto your launcher")
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SonicActionButton(
                        text = "Gaming Mode",
                        icon = Icons.Rounded.Gamepad,
                        onClick = { viewModel.pinShortcut("gaming") },
                        modifier = Modifier.weight(1f)
                    )
                    SonicActionButton(
                        text = "Normal Mode",
                        icon = Icons.Rounded.DisplaySettings,
                        onClick = { viewModel.pinShortcut("normal") },
                        color = SonicEmerald,
                        outlined = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                SonicActionButton(
                    text = "Pin Emergency Reset Shortcut",
                    icon = Icons.Rounded.RestartAlt,
                    onClick = { viewModel.pinShortcut("emergency") },
                    color = SonicCrimson,
                    outlined = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Per-profile shortcut pinning
        item {
            SectionHeader("Custom Profile Shortcuts", "Pin any DPI preset to your home screen")
        }
        items(profiles.take(8), key = { it.id }) { prof ->
            GlassCard(padding = PaddingValues(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(prof.name, style = MaterialTheme.typography.bodyLarge)
                        Text("${prof.densityDpi} DPI", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    SonicActionButton(
                        text = "Pin",
                        icon = Icons.Rounded.AddToHomeScreen,
                        onClick = { viewModel.pinShortcut("profile", prof) },
                        outlined = true
                    )
                }
            }
        }
    }
}
