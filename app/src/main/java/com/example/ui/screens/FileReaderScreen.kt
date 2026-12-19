package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reader.FileFormatEngine
import com.example.ui.MainViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SonicActionButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.SonicAmber
import com.example.ui.theme.SonicCrimson
import com.example.ui.theme.SonicEmerald
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class OpenedFileTarget(
    val displayName: String,
    val extension: String,
    val sizeBytes: Long,
    val localFile: File? = null,
    val safUri: Uri? = null,
    val sourceType: String = "WORKSPACE"
)

@Composable
fun FileReaderScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val installedExtensions by viewModel.extensions.collectAsStateWithLifecycle()
    val records by viewModel.fileRecords.collectAsStateWithLifecycle()

    val workspaceRoot = remember { viewModel.repo.workspaceDir() }
    var currentDir by remember { mutableStateOf(workspaceRoot) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("All") }
    var sortMode by remember { mutableStateOf("Name") }
    var openedTarget by remember { mutableStateOf<OpenedFileTarget?>(null) }

    var showNewFileDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var renamingFile by remember { mutableStateOf<File?>(null) }
    var deletingFile by remember { mutableStateOf<File?>(null) }

    val openSafFile = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val (name, size) = FileFormatEngine.resolveDisplayNameAndSize(context, uri)
            val ext = name.substringAfterLast('.', "")
            val target = OpenedFileTarget(
                displayName = name,
                extension = ext,
                sizeBytes = size.coerceAtLeast(0L),
                safUri = uri,
                sourceType = "SAF"
            )
            openedTarget = target
            scope.launch {
                viewModel.repo.recordFileOpen(uri.toString(), name, ext, context.contentResolver.getType(uri) ?: "application/octet-stream", size.coerceAtLeast(0L), "SAF")
            }
        }
    }

    val importToWorkspace = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val (name, _) = FileFormatEngine.resolveDisplayNameAndSize(context, uri)
                val dest = File(currentDir, name)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { inp ->
                        dest.outputStream().use { out -> inp.copyTo(out) }
                    }
                }
                refreshKey++
                viewModel.notifyMessage("Imported '$name' into workspace")
            }
        }
    }

    if (openedTarget != null) {
        BackHandler { openedTarget = null }
        UniversalFileViewer(
            target = openedTarget!!,
            installedExtensions = installedExtensions,
            viewModel = viewModel,
            onClose = {
                openedTarget = null
                refreshKey++
            }
        )
        return
    }

    if (currentDir.canonicalPath != workspaceRoot.canonicalPath) {
        BackHandler {
            currentDir = currentDir.parentFile ?: workspaceRoot
        }
    }

    val rawChildren = remember(currentDir, refreshKey) {
        currentDir.listFiles()?.filter { !it.name.startsWith(".sonic_") } ?: emptyList()
    }
    val favPaths = remember(records) { records.filter { it.isFavorite }.map { it.uriOrPath }.toSet() }

    val filtered = remember(rawChildren, searchQuery, categoryFilter, sortMode) {
        rawChildren.filter { f ->
            val matchQuery = searchQuery.isBlank() || f.name.contains(searchQuery, true)
            val matchCat = when (categoryFilter) {
                "All" -> true
                "Favs" -> f.absolutePath in favPaths
                else -> f.isDirectory || FileFormatEngine.getCategory(f.extension) == categoryFilter
            }
            matchQuery && matchCat
        }.sortedWith(
            when (sortMode) {
                "Size" -> compareByDescending<File> { it.isDirectory }.thenByDescending { it.length() }
                "Date" -> compareByDescending<File> { it.isDirectory }.thenByDescending { it.lastModified() }
                "Type" -> compareByDescending<File> { it.isDirectory }.thenBy { it.extension.lowercase() }
                else -> compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SonicActionButton(
                    text = "Open Device File",
                    icon = Icons.Rounded.FolderOpen,
                    onClick = { openSafFile.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f)
                )
                SonicActionButton(
                    text = "Import",
                    icon = Icons.Rounded.Add,
                    onClick = { importToWorkspace.launch(arrayOf("*/*")) },
                    outlined = true
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search files or extensions…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("All", "Code", "Docs", "Media", "Archives", "Android", "Favs")) { cat ->
                    FilterChip(
                        selected = categoryFilter == cat,
                        onClick = { categoryFilter = cat },
                        label = { Text(cat) }
                    )
                }
            }
        }

        item {
            SectionHeader(
                title = if (currentDir == workspaceRoot) "Workspace /" else "… / ${currentDir.name}",
                subtitle = "${filtered.size} items • Sort: $sortMode • ${installedExtensions.count { it.isEnabled }} plugin(s)",
                trailing = {
                    Row {
                        IconButton(onClick = {
                            sortMode = when (sortMode) {
                                "Name" -> "Size"
                                "Size" -> "Date"
                                "Date" -> "Type"
                                else -> "Name"
                            }
                        }) {
                            Text(sortMode.take(2), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { showNewFolderDialog = true }) {
                            Icon(Icons.Rounded.CreateNewFolder, contentDescription = "New Folder", tint = TextSecondary)
                        }
                        IconButton(onClick = { showNewFileDialog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = "New File", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            )
        }

        if (currentDir.canonicalPath != workspaceRoot.canonicalPath) {
            item {
                GlassCard(padding = PaddingValues(12.dp), onClick = { currentDir = currentDir.parentFile ?: workspaceRoot }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = SonicAmber)
                        Text(".. (Parent Folder)", style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }

        items(filtered, key = { it.absolutePath }) { file ->
            val isFav = file.absolutePath in favPaths
            val ext = file.extension.lowercase()
            GlassCard(
                padding = PaddingValues(12.dp),
                onClick = {
                    if (file.isDirectory) {
                        currentDir = file
                    } else {
                        openedTarget = OpenedFileTarget(
                            displayName = file.name,
                            extension = ext,
                            sizeBytes = file.length(),
                            localFile = file,
                            sourceType = "WORKSPACE"
                        )
                        scope.launch {
                            viewModel.repo.recordFileOpen(file.absolutePath, file.name, ext, "*/*", file.length(), "WORKSPACE")
                        }
                    }
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            if (file.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                            contentDescription = null,
                            tint = if (file.isDirectory) SonicAmber else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(file.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (file.isDirectory) "Folder • ${file.listFiles()?.size ?: 0} items"
                                else "${ext.uppercase().ifBlank { "FILE" }} • ${FileFormatEngine.formatBytes(file.length())} • ${FileFormatEngine.formatDate(file.lastModified())}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row {
                        if (!file.isDirectory) {
                            IconButton(onClick = {
                                scope.launch {
                                    viewModel.repo.toggleFavorite(file.absolutePath, file.name, ext, "*/*", file.length(), "WORKSPACE")
                                }
                            }) {
                                Icon(
                                    if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = "Favorite",
                                    tint = if (isFav) SonicAmber else TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(onClick = {
                                scope.launch(Dispatchers.IO) {
                                    val (bytes, _) = file.inputStream().use { FileFormatEngine.readBytesCapped(it, 256 * 1024) }
                                    withContext(Dispatchers.Main) { viewModel.openFileInAi(file.name, bytes) }
                                }
                            }) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = "Analyze with Offline AI", tint = SonicEmerald, modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(onClick = { renamingFile = file }) {
                            Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = "Rename", tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { deletingFile = file }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = SonicCrimson, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Recents section
        if (records.isNotEmpty() && currentDir == workspaceRoot && searchQuery.isBlank()) {
            item {
                Spacer(Modifier.height(4.dp))
                SectionHeader("Recent Files", "Tap to reopen directly")
            }
            items(records.take(5), key = { "rec_${it.uriOrPath}" }) { rec ->
                GlassCard(
                    padding = PaddingValues(10.dp),
                    onClick = {
                        if (rec.sourceType == "SAF") {
                            openedTarget = OpenedFileTarget(rec.displayName, rec.extension, rec.sizeBytes, safUri = Uri.parse(rec.uriOrPath), sourceType = "SAF")
                        } else {
                            val f = File(rec.uriOrPath)
                            if (f.exists()) openedTarget = OpenedFileTarget(f.name, f.extension, f.length(), localFile = f)
                        }
                    }
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(rec.displayName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        StatusPill(rec.sourceType, if (rec.sourceType == "SAF") SonicAmber else MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }

    if (showNewFileDialog) {
        SimpleNameDialog(
            title = "Create File",
            hint = "notes.md",
            onDismiss = { showNewFileDialog = false },
            onConfirm = { name ->
                val target = File(currentDir, name.trim())
                if (target.name.isNotBlank() && !target.exists()) {
                    target.writeText("")
                    refreshKey++
                }
                showNewFileDialog = false
            }
        )
    }

    if (showNewFolderDialog) {
        SimpleNameDialog(
            title = "Create Folder",
            hint = "my_folder",
            onDismiss = { showNewFolderDialog = false },
            onConfirm = { name ->
                val target = File(currentDir, name.trim())
                if (target.name.isNotBlank()) {
                    target.mkdirs()
                    refreshKey++
                }
                showNewFolderDialog = false
            }
        )
    }

    renamingFile?.let { file ->
        SimpleNameDialog(
            title = "Rename '${file.name}'",
            hint = file.name,
            initial = file.name,
            onDismiss = { renamingFile = null },
            onConfirm = { newName ->
                if (newName.isNotBlank()) {
                    file.renameTo(File(file.parentFile, newName.trim()))
                    refreshKey++
                }
                renamingFile = null
            }
        )
    }

    deletingFile?.let { file ->
        AlertDialog(
            onDismissRequest = { deletingFile = null },
            title = { Text("Delete '${file.name}'?") },
            text = { Text("This will permanently remove the selected item from your local workspace.") },
            confirmButton = {
                TextButton(onClick = {
                    file.deleteRecursively()
                    refreshKey++
                    deletingFile = null
                }) { Text("Delete", color = SonicCrimson) }
            },
            dismissButton = {
                TextButton(onClick = { deletingFile = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SimpleNameDialog(
    title: String,
    hint: String,
    initial: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(value = text, onValueChange = { text = it }, placeholder = { Text(hint) }, singleLine = true)
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }) { Text("OK") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
