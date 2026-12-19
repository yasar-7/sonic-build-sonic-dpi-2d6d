package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.extensions.ExtensionManager
import com.example.extensions.ExtensionValidationResult
import com.example.ui.MainViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.SonicActionButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.SonicAmber
import com.example.ui.theme.SonicCrimson
import com.example.ui.theme.SonicEmerald
import com.example.ui.theme.TextSecondary

@Composable
fun ExtensionsScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val installed by viewModel.extensions.collectAsStateWithLifecycle()
    var pendingManifest by remember { mutableStateOf<ExtensionValidationResult?>(null) }

    val importManifest = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
            }.getOrDefault("")
            pendingManifest = ExtensionManager.parseAndValidateManifest(raw)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            InfoBanner(
                text = "Safe declarative extension architecture: plugins map new file extensions to built-in rendering engines immediately with NO APK rebuild. Arbitrary JAR, DEX, APK, or native code execution is strictly blocked.",
                icon = Icons.Rounded.Security,
                accent = SonicEmerald
            )
        }

        item {
            SonicActionButton(
                text = "Import Extension Manifest (.json / .sonicext)",
                icon = Icons.Rounded.FolderOpen,
                onClick = { importManifest.launch(arrayOf("application/json", "*/*")) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            SectionHeader("Installed Extensions (${installed.size})", "Active immediately inside Universal File Reader")
        }

        if (installed.isEmpty()) {
            item {
                GlassCard {
                    Text("No custom reader extensions installed yet. Tap any built-in pack below to register extra formats immediately.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }

        items(installed, key = { it.id }) { ext ->
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Extension, contentDescription = null, tint = if (ext.isEnabled) MaterialTheme.colorScheme.primary else TextSecondary)
                        Column {
                            Text("${ext.name} v${ext.version}", style = MaterialTheme.typography.titleMedium)
                            Text("Formats: .${ext.supportedExtensionsCsv.replace(",", ", .")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Switch(
                        checked = ext.isEnabled,
                        onCheckedChange = { viewModel.setExtensionEnabled(ext.id, it) }
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(ext.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(ext.engineType, SonicEmerald)
                        StatusPill(ext.permissionsCsv, SonicAmber)
                    }
                    IconButton(onClick = { viewModel.deleteExtension(ext.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Remove extension", tint = SonicCrimson, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        item {
            SectionHeader("Built-in Declarative Format Packs", "Zero-download local extensions (no rebuild needed)")
        }

        val installedIds = installed.map { it.id }.toSet()
        items(ExtensionManager.builtInCatalog, key = { "cat_${it.id}" }) { pack ->
            val alreadyInstalled = pack.id in installedIds
            GlassCard(padding = PaddingValues(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pack.name, style = MaterialTheme.typography.titleMedium)
                        Text(".${pack.supportedExtensionsCsv.replace(",", ", .")} → ${pack.engineType}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(pack.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    if (alreadyInstalled) {
                        StatusPill("INSTALLED", SonicEmerald)
                    } else {
                        SonicActionButton(
                            text = "Install",
                            icon = Icons.Rounded.Add,
                            onClick = { viewModel.installBuiltInExtension(pack) },
                            outlined = true
                        )
                    }
                }
            }
        }
    }

    pendingManifest?.let { res ->
        AlertDialog(
            onDismissRequest = { pendingManifest = null },
            title = { Text(if (res.valid) "Install '${res.extension?.name}'?" else "Extension Rejected") },
            text = {
                if (res.valid && res.extension != null) {
                    val e = res.extension
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("ID: ${e.id}")
                        Text("Version: ${e.version}")
                        Text("Extensions: ${e.supportedExtensionsCsv}")
                        Text("Engine: ${e.engineType}")
                        Text("Permissions: ${e.permissionsCsv} (Safe read-only)")
                        Text("No dynamic code or network access allowed.", color = SonicEmerald)
                    }
                } else {
                    Text(res.error ?: "Malformed package", color = SonicCrimson)
                }
            },
            confirmButton = {
                if (res.valid && res.extension != null) {
                    TextButton(onClick = {
                        viewModel.installExtensionFromJson(res.extension.manifestRawJson)
                        pendingManifest = null
                    }) { Text("Confirm Install") }
                } else {
                    TextButton(onClick = { pendingManifest = null }) { Text("Close") }
                }
            },
            dismissButton = {
                if (res.valid) TextButton(onClick = { pendingManifest = null }) { Text("Cancel") }
            }
        )
    }
}
