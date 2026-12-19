package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NavigateBefore
import androidx.compose.material.icons.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.example.data.ReaderExtensionEntity
import com.example.reader.AndroidPkgSummary
import com.example.reader.ArchiveEntryInfo
import com.example.reader.FileFormatEngine
import com.example.reader.OfficeDocSummary
import com.example.reader.ReaderKind
import com.example.ui.MainViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.SonicActionButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.SonicAmber
import com.example.ui.theme.SonicEmerald
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.InputStream

@Composable
fun UniversalFileViewer(
    target: OpenedFileTarget,
    installedExtensions: List<ReaderExtensionEntity>,
    viewModel: MainViewModel,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val kind = remember(target.extension, installedExtensions) {
        FileFormatEngine.resolveReaderKind(target.extension, installedExtensions)
    }

    var showInfo by remember { mutableStateOf(false) }
    var textData by remember { mutableStateOf("") }
    var rawBytes by remember { mutableStateOf<ByteArray?>(null) }
    var truncated by remember { mutableStateOf(false) }
    var editMode by remember { mutableStateOf(false) }
    var searchTerm by remember { mutableStateOf("") }
    var replaceTerm by remember { mutableStateOf("") }
    var showRawMd by remember { mutableStateOf(false) }

    var archiveEntries by remember { mutableStateOf<List<ArchiveEntryInfo>>(emptyList()) }
    var archiveError by remember { mutableStateOf<String?>(null) }
    var officeSummary by remember { mutableStateOf<OfficeDocSummary?>(null) }
    var androidSummary by remember { mutableStateOf<AndroidPkgSummary?>(null) }
    var loadedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var imageZoom by remember { mutableFloatStateOf(1f) }
    var imageRotation by remember { mutableFloatStateOf(0f) }

    fun openStream(): InputStream = when {
        target.localFile != null -> FileInputStream(target.localFile)
        target.safUri != null -> context.contentResolver.openInputStream(target.safUri)
            ?: error("Cannot open stream")
        else -> error("No file source")
    }

    LaunchedEffect(target) {
        withContext(Dispatchers.IO) {
            runCatching {
                when (kind) {
                    ReaderKind.CODE_TEXT, ReaderKind.MARKDOWN, ReaderKind.CSV_TABLE -> {
                        val (bytes, trunc) = openStream().use { FileFormatEngine.readBytesCapped(it, FileFormatEngine.MAX_TEXT_PREVIEW_BYTES) }
                        rawBytes = bytes
                        truncated = trunc
                        textData = String(bytes, Charsets.UTF_8)
                    }
                    ReaderKind.BINARY_HEX -> {
                        val (bytes, trunc) = openStream().use { FileFormatEngine.readBytesCapped(it, 16 * 1024) }
                        rawBytes = bytes
                        truncated = trunc
                    }
                    ReaderKind.IMAGE -> {
                        val (bytes, _) = openStream().use { FileFormatEngine.readBytesCapped(it, 8 * 1024 * 1024) }
                        rawBytes = bytes
                        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                        var sample = 1
                        while (opts.outWidth / sample > 1440 || opts.outHeight / sample > 1440) sample *= 2
                        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                        loadedBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                    }
                    ReaderKind.ARCHIVE -> {
                        val res = FileFormatEngine.inspectArchive({ openStream() }, target.extension)
                        res.onSuccess { archiveEntries = it }
                            .onFailure { archiveError = it.message }
                    }
                    ReaderKind.OFFICE_DOC -> {
                        officeSummary = FileFormatEngine.parseOfficeDocument({ openStream() }, target.extension).getOrNull()
                    }
                    ReaderKind.ANDROID_PKG -> {
                        androidSummary = FileFormatEngine.inspectAndroidPackage(context, target.localFile, { openStream() }, target.extension).getOrNull()
                    }
                    ReaderKind.PDF, ReaderKind.AUDIO, ReaderKind.VIDEO -> Unit
                }
            }.onFailure { err ->
                archiveError = err.message ?: "Unable to read file"
            }
        }
    }

    val matchingExt = remember(target.extension, installedExtensions) {
        installedExtensions.firstOrNull { p ->
            p.isEnabled && p.supportedExtensionsCsv.split(",").map { it.trim().lowercase() }.contains(target.extension.lowercase())
        }
    }
    val extraKeywords = remember(matchingExt) {
        matchingExt?.syntaxKeywordsCsv?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
    }

    Column(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // Unified Reader Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0A0E16))
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close reader")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(target.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${kind.name.replace('_', ' ')} • ${FileFormatEngine.formatBytes(target.sizeBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    if (matchingExt != null) StatusPill("PLUGIN", SonicEmerald)
                }
            }
            IconButton(onClick = {
                scope.launch(Dispatchers.IO) {
                    val bytes = rawBytes ?: runCatching { openStream().use { FileFormatEngine.readBytesCapped(it, 256 * 1024).first } }.getOrDefault(ByteArray(0))
                    withContext(Dispatchers.Main) { viewModel.openFileInAi(target.displayName, bytes) }
                }
            }) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = "Analyze with Offline AI", tint = SonicEmerald)
            }
            IconButton(onClick = { showInfo = true }) {
                Icon(Icons.Rounded.Info, contentDescription = "File Info", tint = TextSecondary)
            }
            IconButton(onClick = {
                val shareUri: Uri? = target.safUri ?: target.localFile?.let {
                    runCatching { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it) }.getOrNull()
                }
                if (shareUri != null) {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "*/*"
                        putExtra(Intent.EXTRA_STREAM, shareUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share ${target.displayName}")) }
                }
            }) {
                Icon(Icons.Rounded.Share, contentDescription = "Share File", tint = TextSecondary)
            }
        }
        HorizontalDivider(color = Color(0x1EFFFFFF))

        when (kind) {
            ReaderKind.CODE_TEXT, ReaderKind.MARKDOWN -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (kind == ReaderKind.MARKDOWN) {
                        FilterChip(selected = !showRawMd, onClick = { showRawMd = false }, label = { Text("Preview") })
                        FilterChip(selected = showRawMd, onClick = { showRawMd = true }, label = { Text("Source") })
                    }
                    if (target.localFile != null) {
                        FilterChip(selected = editMode, onClick = { editMode = !editMode }, label = { Text(if (editMode) "Editing" else "Edit") })
                    }
                    IconButton(onClick = { viewModel.copyToClipboard(target.displayName, textData) }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(18.dp))
                    }
                    if (editMode && target.localFile != null) {
                        IconButton(onClick = {
                            target.localFile.writeText(textData)
                            viewModel.notifyMessage("Saved '${target.displayName}'")
                            editMode = false
                        }) {
                            Icon(Icons.Rounded.Save, contentDescription = "Save", tint = SonicEmerald, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                if (editMode) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = searchTerm, onValueChange = { searchTerm = it }, label = { Text("Find") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = replaceTerm, onValueChange = { replaceTerm = it }, label = { Text("Replace") }, singleLine = true, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            if (searchTerm.isNotBlank()) textData = textData.replace(searchTerm, replaceTerm)
                        }) { Text("All") }
                    }
                    OutlinedTextField(
                        value = textData,
                        onValueChange = { textData = it },
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont, fontSize = 12.sp),
                        modifier = Modifier.fillMaxSize().padding(12.dp)
                    )
                } else if (kind == ReaderKind.MARKDOWN && !showRawMd) {
                    MarkdownPreview(textData)
                } else {
                    val highlighted = remember(textData, target.extension, extraKeywords) {
                        FileFormatEngine.highlightCode(textData, target.extension, extraKeywords)
                    }
                    val lines = remember(textData) { textData.lines() }
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        Text(
                            text = (1..lines.size).joinToString("\n") { it.toString().padStart(3) },
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont, lineHeight = 18.sp),
                            color = Color(0xFF475569)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = highlighted,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont, fontSize = 12.sp, lineHeight = 18.sp)
                        )
                    }
                }
            }

            ReaderKind.CSV_TABLE -> {
                val delim = if (target.extension.lowercase() == "tsv") '\t' else ','
                val rows = remember(textData, delim) { FileFormatEngine.parseCsv(textData, delim) }
                Column(modifier = Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).verticalScroll(rememberScrollState()).padding(12.dp)) {
                    rows.forEachIndexed { rIdx, row ->
                        Row(
                            modifier = Modifier
                                .background(if (rIdx == 0) Color(0xFF142235) else if (rIdx % 2 == 0) Color(0xFF070A10) else Color.Transparent)
                                .padding(vertical = 6.dp)
                        ) {
                            row.forEach { cell ->
                                Text(
                                    cell,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JetBrainsMonoFont,
                                        fontWeight = if (rIdx == 0) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (rIdx == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.width(140.dp).padding(horizontal = 8.dp),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        HorizontalDivider(color = Color(0x14FFFFFF))
                    }
                }
            }

            ReaderKind.PDF -> {
                PdfNativeViewer(context = context, target = target)
            }

            ReaderKind.IMAGE -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { imageZoom = (imageZoom - 0.25f).coerceAtLeast(0.5f) }) {
                            Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out")
                        }
                        Text("${(imageZoom * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                        IconButton(onClick = { imageZoom = (imageZoom + 0.25f).coerceAtMost(4f) }) {
                            Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in")
                        }
                        IconButton(onClick = { imageRotation = (imageRotation + 90f) % 360f }) {
                            Icon(Icons.Rounded.RotateRight, contentDescription = "Rotate 90°")
                        }
                    }
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        val bmp = loadedBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = target.displayName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize().graphicsLayer(
                                    scaleX = imageZoom,
                                    scaleY = imageZoom,
                                    rotationZ = imageRotation
                                )
                            )
                        } else {
                            Text("Preview unavailable for ${target.extension.uppercase()} (SVG/HEIC source may require text view).", color = TextSecondary)
                        }
                    }
                }
            }

            ReaderKind.AUDIO -> AudioPlayerView(target)
            ReaderKind.VIDEO -> VideoPlayerView(target)

            ReaderKind.ARCHIVE -> {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (archiveError != null) {
                        item {
                            GlassCard(borderColor = SonicAmber.copy(alpha = 0.4f)) {
                                Text(archiveError!!, color = SonicAmber, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    } else {
                        item {
                            SonicActionButton(
                                text = "Extract All Safely (64 MB limit)",
                                icon = Icons.Rounded.FolderZip,
                                onClick = {
                                    scope.launch {
                                        val dest = File(viewModel.repo.workspaceDir(), "extracted_${target.displayName.substringBeforeLast('.')}")
                                        val res = FileFormatEngine.extractZipSafely({ openStream() }, dest)
                                        res.onSuccess { viewModel.notifyMessage("Extracted $it file(s) to ${dest.name}") }
                                            .onFailure { viewModel.notifyMessage("Extraction stopped: ${it.message}") }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        items(archiveEntries) { entry ->
                            GlassCard(padding = PaddingValues(10.dp)) {
                                Text(entry.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (entry.isDirectory) "Directory" else "${FileFormatEngine.formatBytes(entry.sizeBytes.coerceAtLeast(0L))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            ReaderKind.OFFICE_DOC -> {
                val doc = officeSummary
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (doc != null) {
                        item {
                            GlassCard(borderColor = SonicEmerald.copy(alpha = 0.35f)) {
                                Text("${doc.formatLabel} Document", style = MaterialTheme.typography.titleMedium)
                                Text(doc.note, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                        if (doc.tableRows.isNotEmpty()) {
                            items(doc.tableRows.take(100)) { row ->
                                Text(row.joinToString("  |  "), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont))
                            }
                        } else {
                            items(doc.paragraphs) { p ->
                                Text(p, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }

            ReaderKind.ANDROID_PKG -> {
                val pkg = androidSummary
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (pkg != null) {
                        item {
                            GlassCard(borderColor = SonicAmber.copy(alpha = 0.45f)) {
                                Text("${pkg.formatLabel} Static Inspector", style = MaterialTheme.typography.titleMedium)
                                Text("Package: ${pkg.packageName}", style = MaterialTheme.typography.bodyMedium)
                                Text("Version: ${pkg.versionName} (${pkg.versionCode}) • SDK ${pkg.minSdk}→${pkg.targetSdk}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                Text("Entries: ${pkg.entryCount}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                Spacer(Modifier.height(4.dp))
                                Text(pkg.notes, style = MaterialTheme.typography.bodySmall, color = SonicAmber)
                            }
                        }
                        items(pkg.entriesPreview) { e ->
                            Text(e, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont), color = TextSecondary)
                        }
                    }
                }
            }

            ReaderKind.BINARY_HEX -> {
                val bytes = rawBytes ?: ByteArray(0)
                val hex = remember(bytes) { FileFormatEngine.formatHexDump(bytes, 0, 4096) }
                val strings = remember(bytes) { FileFormatEngine.extractPrintableStrings(bytes, 4, 80) }
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
                    StatusPill("SAFE READ-ONLY HEX VIEW", SonicAmber)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        hex,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont, lineHeight = 16.sp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Extracted ASCII Strings (${strings.size})", style = MaterialTheme.typography.titleMedium)
                    strings.forEach { (off, s) ->
                        Text("0x${off.toString(16).uppercase().padStart(6, '0')}  $s", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont), color = SonicEmerald)
                    }
                }
            }
        }
    }

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text("File Information") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Name: ${target.displayName}")
                    Text("Extension: .${target.extension.ifBlank { "(none)" }}")
                    Text("Viewer Engine: ${kind.name}")
                    Text("Size: ${FileFormatEngine.formatBytes(target.sizeBytes)}")
                    Text("Source: ${target.sourceType}")
                    if (truncated) Text("Note: Preview capped at 512 KB for 4 GB RAM safety.", color = SonicAmber)
                }
            },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun MarkdownPreview(md: String) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        md.lines().forEach { line ->
            when {
                line.startsWith("# ") -> Text(line.removePrefix("# "), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                line.startsWith("## ") -> Text(line.removePrefix("## "), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                line.startsWith("### ") -> Text(line.removePrefix("### "), style = MaterialTheme.typography.titleMedium, color = SonicEmerald)
                line.startsWith("> ") -> GlassCard(padding = PaddingValues(10.dp), borderColor = SonicAmber.copy(alpha = 0.4f)) {
                    Text(line.removePrefix("> "), style = MaterialTheme.typography.bodySmall, color = SonicAmber)
                }
                line.startsWith("- ") || line.startsWith("* ") -> Text("• ${line.drop(2)}", style = MaterialTheme.typography.bodyLarge)
                else -> Text(line.replace("**", "").replace("`", ""), style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
            }
        }
    }
}

@Composable
private fun PdfNativeViewer(context: android.content.Context, target: OpenedFileTarget) {
    var pageIndex by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(0) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val rendererHolder = remember(target) {
        runCatching {
            val fd = when {
                target.localFile != null -> ParcelFileDescriptor.open(target.localFile, ParcelFileDescriptor.MODE_READ_ONLY)
                target.safUri != null -> context.contentResolver.openFileDescriptor(target.safUri, "r")
                else -> null
            } ?: error("Cannot open PDF descriptor")
            fd to PdfRenderer(fd)
        }.onFailure { errorMsg = it.message }.getOrNull()
    }

    DisposableEffect(rendererHolder) {
        onDispose {
            runCatching { rendererHolder?.second?.close() }
            runCatching { rendererHolder?.first?.close() }
        }
    }

    LaunchedEffect(rendererHolder, pageIndex) {
        val renderer = rendererHolder?.second ?: return@LaunchedEffect
        pageCount = renderer.pageCount
        if (pageCount > 0) {
            val safeIdx = pageIndex.coerceIn(0, pageCount - 1)
            val page = renderer.openPage(safeIdx)
            val bmp = Bitmap.createBitmap(page.width.coerceAtMost(1200), page.height.coerceAtMost(1700), Bitmap.Config.ARGB_8888)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            page.close()
            pageBitmap = bmp
        }
    }

    Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(8.dp)) {
            IconButton(onClick = { if (pageIndex > 0) pageIndex-- }) {
                Icon(Icons.Rounded.NavigateBefore, contentDescription = "Previous page")
            }
            Text("Page ${if (pageCount > 0) pageIndex + 1 else 0} / $pageCount", style = MaterialTheme.typography.labelMedium)
            IconButton(onClick = { if (pageIndex < pageCount - 1) pageIndex++ }) {
                Icon(Icons.Rounded.NavigateNext, contentDescription = "Next page")
            }
        }
        if (errorMsg != null) {
            Text("PDF Error: $errorMsg", color = SonicAmber, modifier = Modifier.padding(16.dp))
        } else if (pageBitmap != null) {
            Image(
                bitmap = pageBitmap!!.asImageBitmap(),
                contentDescription = "PDF Page ${pageIndex + 1}",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().background(Color.White)
            )
        }
    }
}

@Composable
private fun AudioPlayerView(target: OpenedFileTarget) {
    val context = LocalContext.current
    var playing by remember { mutableStateOf(false) }
    var metaText by remember { mutableStateOf("Audio ready") }
    val player = remember(target) {
        runCatching {
            MediaPlayer().apply {
                val uri = target.safUri ?: Uri.fromFile(target.localFile)
                setDataSource(context, uri)
                prepare()
            }
        }.getOrNull()
    }
    LaunchedEffect(target) {
        runCatching {
            val mmr = MediaMetadataRetriever()
            val uri = target.safUri ?: Uri.fromFile(target.localFile)
            mmr.setDataSource(context, uri)
            val durMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val br = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE) ?: "?"
            metaText = "Duration: ${durMs / 1000}s • Bitrate: $br bps"
            mmr.release()
        }
    }
    DisposableEffect(player) {
        onDispose {
            runCatching { player?.stop(); player?.release() }
        }
    }
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        GlassCard {
            Text(target.displayName, style = MaterialTheme.typography.titleMedium)
            Text(metaText, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Spacer(Modifier.height(12.dp))
            SonicActionButton(
                text = if (playing) "Pause" else "Play Audio",
                icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                onClick = {
                    player?.let { mp ->
                        if (mp.isPlaying) { mp.pause(); playing = false } else { mp.start(); playing = true }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun VideoPlayerView(target: OpenedFileTarget) {
    val uri = target.safUri ?: target.localFile?.let { Uri.fromFile(it) }
    if (uri == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Video unavailable", color = TextSecondary) }
        return
    }
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setVideoURI(uri)
                    setOnPreparedListener { start() }
                }
            },
            onRelease = { vv -> runCatching { vv.stopPlayback() } },
            modifier = Modifier.fillMaxSize()
        )
    }
}
