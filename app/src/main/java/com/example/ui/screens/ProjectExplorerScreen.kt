package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reader.FileFormatEngine
import com.example.ui.MainViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.SonicActionButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.SonicAmber
import com.example.ui.theme.SonicEmerald
import com.example.ui.theme.TextSecondary
import java.io.File

@Composable
fun ProjectExplorerScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val history by viewModel.editHistory.collectAsStateWithLifecycle()

    val rootDir = remember { viewModel.repo.workspaceDir() }
    var search by remember { mutableStateOf("") }

    val treeFiles = remember(rootDir, history.size) {
        rootDir.walkTopDown()
            .filter { it.isFile && !it.name.startsWith(".sonic_") }
            .sortedBy { it.relativeTo(rootDir).path.lowercase() }
            .toList()
    }

    val pickProjectTree = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            viewModel.updateSettings { it.copy(selectedSafProjectUri = uri.toString()) }
            viewModel.notifyMessage("Linked Android project folder via SAF")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            InfoBanner(
                text = "Clear separation: below is your real editable local workspace (filesDir/sonic_workspace/). Installed APK compiled resources are read-only and never falsely shown as editable source.",
                icon = Icons.Rounded.Info,
                accent = SonicAmber
            )
        }

        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("External Source Project (SAF)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (settings.selectedSafProjectUri.isBlank()) "No external folder linked yet"
                            else "Linked: ${settings.selectedSafProjectUri.substringAfterLast("%2F").take(42)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    SonicActionButton(
                        text = "Pick Folder",
                        icon = Icons.Rounded.FolderOpen,
                        onClick = { pickProjectTree.launch(null) },
                        outlined = true
                    )
                }
            }
        }

        item {
            SectionHeader(
                title = "Actual Workspace Tree (${treeFiles.size} files)",
                subtitle = "Tap any file to edit directly in Developer Studio"
            )
        }

        items(treeFiles.filter { search.isBlank() || it.name.contains(search, true) }, key = { it.absolutePath }) { f ->
            val relPath = f.relativeTo(rootDir).path
            GlassCard(
                padding = PaddingValues(12.dp),
                onClick = { viewModel.openFileInStudio(f.absolutePath) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            if (f.extension.lowercase() in setOf("kt", "java", "xml", "json", "gradle")) Icons.Rounded.Code else Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                        Column {
                            Text(relPath, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFont), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${FileFormatEngine.formatBytes(f.length())} • ${FileFormatEngine.formatDate(f.lastModified())}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                    StatusPill(f.extension.uppercase().ifBlank { "FILE" }, SonicEmerald)
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                SectionHeader("Modification History", "Recent saves recorded by Developer Studio")
            }
            items(history.take(8), key = { it.id }) { h ->
                GlassCard(padding = PaddingValues(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = SonicAmber, modifier = Modifier.size(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${h.fileName} — ${h.summary}", style = MaterialTheme.typography.bodySmall)
                            Text(FileFormatEngine.formatDate(h.timestamp), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}
