package com.example.reader

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Xml
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.example.data.ReaderExtensionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

enum class ReaderKind {
    CODE_TEXT,
    MARKDOWN,
    CSV_TABLE,
    PDF,
    IMAGE,
    AUDIO,
    VIDEO,
    ARCHIVE,
    OFFICE_DOC,
    ANDROID_PKG,
    BINARY_HEX
}

data class ArchiveEntryInfo(
    val name: String,
    val sizeBytes: Long,
    val compressedBytes: Long,
    val isDirectory: Boolean
)

data class AndroidPkgSummary(
    val formatLabel: String,
    val packageName: String,
    val versionName: String,
    val versionCode: String,
    val minSdk: String,
    val targetSdk: String,
    val entryCount: Int,
    val entriesPreview: List<String>,
    val dexInfo: String = "",
    val notes: String = ""
)

data class OfficeDocSummary(
    val formatLabel: String,
    val paragraphs: List<String>,
    val tableRows: List<List<String>> = emptyList(),
    val slideCount: Int = 0,
    val note: String = ""
)

object FileFormatEngine {
    const val MAX_TEXT_PREVIEW_BYTES = 512 * 1024 // 512 KB cap for 4GB RAM safety
    const val MAX_EXTRACT_TOTAL_BYTES = 64L * 1024L * 1024L // 64 MB zip-bomb safety limit
    const val MAX_EXTRACT_ENTRIES = 1500

    private val codeExtensions = setOf(
        "kt", "kts", "java", "xml", "html", "htm", "css", "js", "jsx", "ts", "tsx",
        "json", "yaml", "yml", "toml", "ini", "properties", "gradle", "sql", "py",
        "c", "h", "cpp", "cc", "hpp", "cs", "php", "dart", "sh", "bash", "ps1",
        "diff", "patch", "gitignore", "env", "conf", "cfg", "txt", "log", "rtf"
    )
    private val imageExtensions = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "svg", "heic", "heif")
    private val audioExtensions = setOf("mp3", "wav", "aac", "flac", "ogg", "m4a")
    private val videoExtensions = setOf("mp4", "mkv", "webm", "3gp")
    private val archiveExtensions = setOf("zip", "tar", "gz", "gzip", "tgz", "7z")
    private val officeExtensions = setOf("docx", "xlsx", "pptx", "odt", "ods", "odp", "doc", "xls", "ppt")
    private val androidExtensions = setOf("apk", "aab", "aar", "jar", "dex")

    fun resolveReaderKind(
        extension: String,
        installedExtensions: List<ReaderExtensionEntity> = emptyList()
    ): ReaderKind {
        val ext = extension.lowercase().trimStart('.')
        // Check enabled declarative reader extensions first (no rebuild required!)
        installedExtensions.firstOrNull { plugin ->
            plugin.isEnabled && plugin.supportedExtensionsCsv
                .split(",")
                .map { it.trim().lowercase().trimStart('.') }
                .contains(ext)
        }?.let { plugin ->
            return when (plugin.engineType.uppercase()) {
                "MARKDOWN" -> ReaderKind.MARKDOWN
                "TABLE_CSV" -> ReaderKind.CSV_TABLE
                "BINARY_INSPECTOR" -> ReaderKind.BINARY_HEX
                "IMAGE" -> ReaderKind.IMAGE
                "ARCHIVE" -> ReaderKind.ARCHIVE
                else -> ReaderKind.CODE_TEXT
            }
        }

        return when {
            ext == "md" || ext == "markdown" -> ReaderKind.MARKDOWN
            ext == "csv" || ext == "tsv" -> ReaderKind.CSV_TABLE
            ext == "pdf" -> ReaderKind.PDF
            ext in imageExtensions -> ReaderKind.IMAGE
            ext in audioExtensions -> ReaderKind.AUDIO
            ext in videoExtensions -> ReaderKind.VIDEO
            ext in archiveExtensions -> ReaderKind.ARCHIVE
            ext in officeExtensions -> ReaderKind.OFFICE_DOC
            ext in androidExtensions -> ReaderKind.ANDROID_PKG
            ext in codeExtensions -> ReaderKind.CODE_TEXT
            else -> ReaderKind.BINARY_HEX
        }
    }

    fun getCategory(ext: String): String {
        val e = ext.lowercase().trimStart('.')
        return when {
            e in codeExtensions || e == "md" || e == "markdown" -> "Code"
            e == "pdf" || e in officeExtensions || e == "csv" || e == "tsv" -> "Docs"
            e in imageExtensions || e in audioExtensions || e in videoExtensions -> "Media"
            e in archiveExtensions -> "Archives"
            e in androidExtensions -> "Android"
            else -> "Other"
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.US, "%.2f MB", mb)
        return String.format(Locale.US, "%.2f GB", mb / 1024.0)
    }

    fun formatDate(millis: Long): String {
        if (millis <= 0L) return "Unknown"
        return SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date(millis))
    }

    fun readBytesCapped(stream: InputStream, maxBytes: Int): Pair<ByteArray, Boolean> {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        var truncated = false
        while (true) {
            val remaining = maxBytes - total
            if (remaining <= 0) {
                truncated = stream.read() != -1
                break
            }
            val read = stream.read(buf, 0, minOf(buf.size, remaining))
            if (read <= 0) break
            out.write(buf, 0, read)
            total += read
        }
        return out.toByteArray() to truncated
    }

    fun parseCsv(text: String, delimiter: Char = ','): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        text.lineSequence().take(500).forEach { line ->
            if (line.isBlank()) return@forEach
            val cells = mutableListOf<String>()
            val cur = StringBuilder()
            var inQuotes = false
            for (ch in line) {
                when {
                    ch == '"' -> inQuotes = !inQuotes
                    ch == delimiter && !inQuotes -> {
                        cells.add(cur.toString().trim())
                        cur.clear()
                    }
                    else -> cur.append(ch)
                }
            }
            cells.add(cur.toString().trim())
            rows.add(cells)
        }
        return rows
    }

    fun prettyPrintJson(raw: String): Result<String> = runCatching {
        val trimmed = raw.trim()
        if (trimmed.startsWith("{")) JSONObject(trimmed).toString(2)
        else if (trimmed.startsWith("[")) JSONArray(trimmed).toString(2)
        else error("Content is not a valid JSON object or array")
    }

    fun formatHexDump(bytes: ByteArray, offsetStart: Int = 0, maxBytes: Int = 4096): String {
        val sliceEnd = minOf(bytes.size, offsetStart + maxBytes)
        val sb = StringBuilder()
        var idx = offsetStart
        while (idx < sliceEnd) {
            sb.append(String.format(Locale.US, "%08X  ", idx))
            val lineEnd = minOf(idx + 16, sliceEnd)
            for (i in idx until idx + 16) {
                if (i < lineEnd) {
                    sb.append(String.format(Locale.US, "%02X ", bytes[i].toInt() and 0xFF))
                } else {
                    sb.append("   ")
                }
                if (i == idx + 7) sb.append(" ")
            }
            sb.append(" |")
            for (i in idx until lineEnd) {
                val c = bytes[i].toInt() and 0xFF
                sb.append(if (c in 32..126) c.toChar() else '.')
            }
            sb.append("|\n")
            idx += 16
        }
        if (bytes.size > sliceEnd) {
            sb.append("\n… (${bytes.size - sliceEnd} more bytes in buffer)")
        }
        return sb.toString()
    }

    fun extractPrintableStrings(bytes: ByteArray, minLen: Int = 4, maxCount: Int = 150): List<Pair<Int, String>> {
        val results = mutableListOf<Pair<Int, String>>()
        val cur = StringBuilder()
        var startOffset = 0
        for (i in bytes.indices) {
            val b = bytes[i].toInt() and 0xFF
            if (b in 32..126) {
                if (cur.isEmpty()) startOffset = i
                cur.append(b.toChar())
            } else {
                if (cur.length >= minLen) {
                    results.add(startOffset to cur.toString())
                    if (results.size >= maxCount) break
                }
                cur.clear()
            }
        }
        if (cur.length >= minLen && results.size < maxCount) {
            results.add(startOffset to cur.toString())
        }
        return results
    }

    suspend fun inspectArchive(inputProvider: () -> InputStream, extension: String): Result<List<ArchiveEntryInfo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val ext = extension.lowercase()
                val entries = mutableListOf<ArchiveEntryInfo>()
                when (ext) {
                    "gz", "gzip", "tgz" -> {
                        inputProvider().use { raw ->
                            GZIPInputStream(BufferedInputStream(raw)).use { gz ->
                                if (ext == "tgz") {
                                    entries.addAll(parseTarEntries(gz))
                                } else {
                                    entries.add(ArchiveEntryInfo("decompressed_stream.bin", -1L, -1L, false))
                                }
                            }
                        }
                    }
                    "tar" -> {
                        inputProvider().use { raw ->
                            entries.addAll(parseTarEntries(BufferedInputStream(raw)))
                        }
                    }
                    "7z" -> {
                        error("7Z compressed streams require an external native 7-Zip engine (not bundled to keep APK lightweight). Export or extract with a compatible archive utility.")
                    }
                    else -> {
                        inputProvider().use { raw ->
                            ZipInputStream(BufferedInputStream(raw)).use { zis ->
                                var count = 0
                                while (count < MAX_EXTRACT_ENTRIES) {
                                    val entry = zis.nextEntry ?: break
                                    entries.add(
                                        ArchiveEntryInfo(
                                            name = entry.name,
                                            sizeBytes = entry.size,
                                            compressedBytes = entry.compressedSize,
                                            isDirectory = entry.isDirectory
                                        )
                                    )
                                    zis.closeEntry()
                                    count++
                                }
                            }
                        }
                    }
                }
                entries
            }
        }

    private fun parseTarEntries(stream: InputStream): List<ArchiveEntryInfo> {
        val entries = mutableListOf<ArchiveEntryInfo>()
        val header = ByteArray(512)
        var count = 0
        while (count < MAX_EXTRACT_ENTRIES) {
            val read = readFully(stream, header)
            if (read < 512 || header.all { it == 0.toByte() }) break
            val name = String(header, 0, 100, Charsets.US_ASCII).trimEnd('\u0000', ' ')
            if (name.isBlank()) break
            val sizeOctal = String(header, 124, 12, Charsets.US_ASCII).trim('\u0000', ' ')
            val size = sizeOctal.toLongOrNull(8) ?: 0L
            val typeFlag = header[156].toInt().toChar()
            entries.add(ArchiveEntryInfo(name, size, size, typeFlag == '5'))
            val skipBlocks = ((size + 511) / 512) * 512
            var skipped = 0L
            while (skipped < skipBlocks) {
                val s = stream.skip(skipBlocks - skipped)
                if (s <= 0) break
                skipped += s
            }
            count++
        }
        return entries
    }

    private fun readFully(stream: InputStream, buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val n = stream.read(buffer, total, buffer.size - total)
            if (n <= 0) break
            total += n
        }
        return total
    }

    /**
     * Safe ZIP extractor preventing path traversal (Zip Slip) and enforcing total byte & entry limits.
     * Never executes extracted files.
     */
    suspend fun extractZipSafely(
        inputProvider: () -> InputStream,
        destDir: File,
        onlyEntryName: String? = null
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            destDir.mkdirs()
            val canonicalDest = destDir.canonicalPath + File.separator
            var totalBytes = 0L
            var extractedCount = 0
            val buf = ByteArray(8192)

            inputProvider().use { raw ->
                ZipInputStream(BufferedInputStream(raw)).use { zis ->
                    while (extractedCount < MAX_EXTRACT_ENTRIES) {
                        val entry = zis.nextEntry ?: break
                        if (onlyEntryName != null && entry.name != onlyEntryName) {
                            zis.closeEntry()
                            continue
                        }
                        val outFile = File(destDir, entry.name)
                        if (!outFile.canonicalPath.startsWith(canonicalDest)) {
                            error("Blocked unsafe path traversal entry: ${entry.name}")
                        }
                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { fos ->
                                while (true) {
                                    val r = zis.read(buf)
                                    if (r <= 0) break
                                    totalBytes += r
                                    if (totalBytes > MAX_EXTRACT_TOTAL_BYTES) {
                                        error("Extraction halted: exceeded 64 MB safety limit.")
                                    }
                                    fos.write(buf, 0, r)
                                }
                            }
                            extractedCount++
                        }
                        zis.closeEntry()
                    }
                }
            }
            extractedCount
        }
    }

    suspend fun previewZipTextEntry(
        inputProvider: () -> InputStream,
        entryName: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            inputProvider().use { raw ->
                ZipInputStream(BufferedInputStream(raw)).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        if (entry.name == entryName) {
                            val (bytes, truncated) = readBytesCapped(zis, MAX_TEXT_PREVIEW_BYTES)
                            val text = String(bytes, Charsets.UTF_8)
                            return@runCatching if (truncated) "$text\n\n[Preview truncated at 512 KB]" else text
                        }
                        zis.closeEntry()
                    }
                }
            }
            error("Entry not found in archive: $entryName")
        }
    }

    suspend fun parseOfficeDocument(
        inputProvider: () -> InputStream,
        extension: String
    ): Result<OfficeDocSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val ext = extension.lowercase()
            if (ext == "doc" || ext == "xls" || ext == "ppt") {
                val (bytes, _) = inputProvider().use { readBytesCapped(it, 256 * 1024) }
                val strings = extractPrintableStrings(bytes, minLen = 5, maxCount = 120).map { it.second }
                return@runCatching OfficeDocSummary(
                    formatLabel = "Legacy Binary ${ext.uppercase()}",
                    paragraphs = strings,
                    note = "Legacy binary OLE2 format — showing extracted readable strings only. Convert to ${ext.uppercase()}X for full structured parsing."
                )
            }

            val paragraphs = mutableListOf<String>()
            val sharedStrings = mutableListOf<String>()
            var sheetXml: String? = null
            var slideCount = 0

            inputProvider().use { raw ->
                ZipInputStream(BufferedInputStream(raw)).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        val name = entry.name.lowercase()
                        when {
                            ext == "docx" && name == "word/document.xml" -> {
                                val (b, _) = readBytesCapped(zis, MAX_TEXT_PREVIEW_BYTES)
                                paragraphs.addAll(extractXmlTextNodes(String(b, Charsets.UTF_8), "t", "p"))
                            }
                            ext == "xlsx" && name == "xl/sharedstrings.xml" -> {
                                val (b, _) = readBytesCapped(zis, MAX_TEXT_PREVIEW_BYTES)
                                sharedStrings.addAll(extractXmlTextNodes(String(b, Charsets.UTF_8), "t", "si"))
                            }
                            ext == "xlsx" && name == "xl/worksheets/sheet1.xml" -> {
                                val (b, _) = readBytesCapped(zis, MAX_TEXT_PREVIEW_BYTES)
                                sheetXml = String(b, Charsets.UTF_8)
                            }
                            ext == "pptx" && name.startsWith("ppt/slides/slide") && name.endsWith(".xml") -> {
                                slideCount++
                                val (b, _) = readBytesCapped(zis, MAX_TEXT_PREVIEW_BYTES)
                                val lines = extractXmlTextNodes(String(b, Charsets.UTF_8), "t", "p")
                                if (lines.isNotEmpty()) {
                                    paragraphs.add("— Slide $slideCount —")
                                    paragraphs.addAll(lines)
                                }
                            }
                            (ext == "odt" || ext == "ods" || ext == "odp") && name == "content.xml" -> {
                                val (b, _) = readBytesCapped(zis, MAX_TEXT_PREVIEW_BYTES)
                                paragraphs.addAll(extractXmlTextNodes(String(b, Charsets.UTF_8), "p", "p"))
                            }
                        }
                        zis.closeEntry()
                    }
                }
            }

            val rows = if (ext == "xlsx" && sheetXml != null) {
                parseXlsxRows(sheetXml!!, sharedStrings)
            } else {
                emptyList()
            }

            OfficeDocSummary(
                formatLabel = ext.uppercase(),
                paragraphs = paragraphs.take(400),
                tableRows = rows.take(200),
                slideCount = slideCount,
                note = "Parsed locally from OOXML/ODF archive without uploading data."
            )
        }
    }

    private fun extractXmlTextNodes(xml: String, textTag: String, blockTag: String): List<String> {
        val result = mutableListOf<String>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setInput(xml.reader())
            var event = parser.eventType
            val block = StringBuilder()
            var insideText = false
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        if (parser.name.substringAfter(':') == textTag) insideText = true
                    }
                    XmlPullParser.TEXT -> {
                        if (insideText) block.append(parser.text)
                    }
                    XmlPullParser.END_TAG -> {
                        val tag = parser.name.substringAfter(':')
                        if (tag == textTag) insideText = false
                        if (tag == blockTag && block.isNotBlank()) {
                            result.add(block.toString().trim())
                            block.clear()
                        }
                    }
                }
                event = parser.next()
            }
            if (block.isNotBlank()) result.add(block.toString().trim())
        }
        return result
    }

    private fun parseXlsxRows(xml: String, shared: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setInput(xml.reader())
            var event = parser.eventType
            var currentRow = mutableListOf<String>()
            var cellType = ""
            var insideValue = false
            val valBuf = StringBuilder()

            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name) {
                            "row" -> currentRow = mutableListOf()
                            "c" -> cellType = parser.getAttributeValue(null, "t") ?: ""
                            "v", "t" -> {
                                insideValue = true
                                valBuf.clear()
                            }
                        }
                    }
                    XmlPullParser.TEXT -> if (insideValue) valBuf.append(parser.text)
                    XmlPullParser.END_TAG -> {
                        when (parser.name) {
                            "v", "t" -> {
                                insideValue = false
                                val raw = valBuf.toString().trim()
                                val resolved = if (cellType == "s") {
                                    shared.getOrNull(raw.toIntOrNull() ?: -1) ?: raw
                                } else raw
                                currentRow.add(resolved)
                            }
                            "row" -> if (currentRow.isNotEmpty()) rows.add(currentRow)
                        }
                    }
                }
                event = parser.next()
            }
        }
        return rows
    }

    suspend fun inspectAndroidPackage(
        context: Context,
        localFile: File?,
        inputProvider: () -> InputStream,
        extension: String
    ): Result<AndroidPkgSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val ext = extension.lowercase()
            if (ext == "dex") {
                val (bytes, _) = inputProvider().use { readBytesCapped(it, 128) }
                val magic = if (bytes.size >= 8) String(bytes, 0, 8, Charsets.US_ASCII).replace("\n", "\\n") else "Invalid"
                val fileSizeHdr = if (bytes.size >= 36) ByteBuffer.wrap(bytes, 32, 4).order(ByteOrder.LITTLE_ENDIAN).int else 0
                val strIdsSize = if (bytes.size >= 60) ByteBuffer.wrap(bytes, 56, 4).order(ByteOrder.LITTLE_ENDIAN).int else 0
                val typeIdsSize = if (bytes.size >= 68) ByteBuffer.wrap(bytes, 64, 4).order(ByteOrder.LITTLE_ENDIAN).int else 0
                val methodIdsSize = if (bytes.size >= 92) ByteBuffer.wrap(bytes, 88, 4).order(ByteOrder.LITTLE_ENDIAN).int else 0
                return@runCatching AndroidPkgSummary(
                    formatLabel = "Dalvik Executable (.DEX)",
                    packageName = "N/A (Bytecode File)",
                    versionName = magic,
                    versionCode = "$fileSizeHdr bytes declared",
                    minSdk = "N/A",
                    targetSdk = "N/A",
                    entryCount = strIdsSize,
                    entriesPreview = listOf(
                        "Magic: $magic",
                        "String IDs: $strIdsSize",
                        "Type IDs: $typeIdsSize",
                        "Method IDs: $methodIdsSize"
                    ),
                    dexInfo = "Static header inspection only. DEX bytecode is NEVER executed.",
                    notes = "Use Sonic Offline AI to inspect printable strings and offsets."
                )
            }

            // Copy temporarily if inspecting APK metadata from SAF
            val tempApk = if (localFile == null && ext == "apk") {
                File(context.cacheDir, "inspect_${System.currentTimeMillis()}.apk").also { f ->
                    inputProvider().use { inp -> f.outputStream().use { out -> inp.copyTo(out) } }
                }
            } else null

            val apkFile = localFile ?: tempApk
            var pkgName = "Bundle / Archive"
            var verName = "N/A"
            var verCode = "N/A"
            var minSdk = "N/A"
            var targetSdk = "N/A"

            if (ext == "apk" && apkFile != null && apkFile.exists()) {
                val pm = context.packageManager
                @Suppress("DEPRECATION")
                val info = pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_META_DATA)
                if (info != null) {
                    pkgName = info.packageName
                    verName = info.versionName ?: "Unknown"
                    verCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode.toString() else {
                        @Suppress("DEPRECATION") info.versionCode.toString()
                    }
                    minSdk = info.applicationInfo?.minSdkVersion?.toString() ?: "?"
                    targetSdk = info.applicationInfo?.targetSdkVersion?.toString() ?: "?"
                }
            }

            val entries = mutableListOf<String>()
            var entryCount = 0
            val streamProvider: () -> InputStream = {
                if (apkFile != null && apkFile.exists()) FileInputStream(apkFile) else inputProvider()
            }
            streamProvider().use { s ->
                ZipInputStream(BufferedInputStream(s)).use { zis ->
                    while (true) {
                        val e = zis.nextEntry ?: break
                        entryCount++
                        if (entries.size < 80) entries.add(e.name)
                        zis.closeEntry()
                    }
                }
            }
            tempApk?.delete()

            val note = when (ext) {
                "aab" -> "Android App Bundle inspected statically. AAB files cannot be installed directly on devices."
                "apk" -> "Inspected statically without executing code or auto-installing."
                else -> "Archive inspected safely without dynamic class loading."
            }

            AndroidPkgSummary(
                formatLabel = ext.uppercase(),
                packageName = pkgName,
                versionName = verName,
                versionCode = verCode,
                minSdk = minSdk,
                targetSdk = targetSdk,
                entryCount = entryCount,
                entriesPreview = entries,
                notes = note
            )
        }
    }

    /**
     * Lightweight Compose syntax highlighter supporting Kotlin, Java, XML, HTML, JSON, Python, SQL, C/C++, Shell, INI, and custom extension keywords.
     */
    fun highlightCode(
        code: String,
        extension: String,
        extraKeywords: List<String> = emptyList()
    ): AnnotatedString {
        val ext = extension.lowercase()
        val kwColor = Color(0xFF00E5FF)
        val strColor = Color(0xFF00E676)
        val numColor = Color(0xFFFFB300)
        val cmtColor = Color(0xFF64748B)
        val tagColor = Color(0xFF7C9CFF)
        val keyColor = Color(0xFF38BDF8)

        val defaultKeywords = when (ext) {
            "kt", "kts", "gradle", "java", "dart", "cs" -> setOf(
                "package", "import", "class", "object", "interface", "fun", "val", "var",
                "return", "if", "else", "when", "for", "while", "try", "catch", "finally",
                "true", "false", "null", "override", "private", "public", "internal", "suspend",
                "data", "sealed", "enum", "const", "void", "static", "final", "new", "extends",
                "implements", "this", "super", "async", "await"
            )
            "py" -> setOf(
                "def", "class", "import", "from", "return", "if", "elif", "else", "for", "while",
                "try", "except", "finally", "with", "as", "True", "False", "None", "and", "or", "not", "in"
            )
            "js", "jsx", "ts", "tsx", "php" -> setOf(
                "function", "const", "let", "var", "return", "if", "else", "for", "while",
                "class", "import", "export", "from", "async", "await", "true", "false", "null", "new"
            )
            "sql" -> setOf(
                "SELECT", "FROM", "WHERE", "INSERT", "INTO", "VALUES", "UPDATE", "SET", "DELETE",
                "CREATE", "TABLE", "INDEX", "JOIN", "ON", "AND", "OR", "ORDER", "BY", "LIMIT",
                "select", "from", "where", "insert", "update", "delete", "create", "table"
            )
            "c", "h", "cpp", "cc", "hpp" -> setOf(
                "int", "long", "float", "double", "char", "void", "bool", "const", "struct",
                "class", "return", "if", "else", "for", "while", "switch", "case", "true", "false",
                "nullptr", "#include", "#define"
            )
            "sh", "bash", "ps1" -> setOf(
                "if", "then", "else", "fi", "for", "do", "done", "while", "case", "esac",
                "echo", "export", "return", "exit", "function"
            )
            else -> emptySet()
        } + extraKeywords.toSet()

        return buildAnnotatedString {
            append(code)
            if (code.length > 60_000) return@buildAnnotatedString // keep UI snappy on 4 GB RAM

            // Comments
            val commentPatterns = listOf(
                Regex("//[^\\n]*"),
                Regex("(?m)^\\s*#[^\\n]*"),
                Regex("<!--([\\s\\S]*?)-->")
            )
            commentPatterns.forEach { rx ->
                rx.findAll(code).forEach { m ->
                    addStyle(SpanStyle(color = cmtColor), m.range.first, m.range.last + 1)
                }
            }

            // Strings
            Regex("\"([^\"\\\\]|\\\\.)*\"|'([^'\\\\]|\\\\.)*'").findAll(code).forEach { m ->
                addStyle(SpanStyle(color = strColor), m.range.first, m.range.last + 1)
            }

            // Numbers
            Regex("\\b\\d+(\\.\\d+)?\\b").findAll(code).forEach { m ->
                addStyle(SpanStyle(color = numColor), m.range.first, m.range.last + 1)
            }

            // XML/HTML Tags
            if (ext == "xml" || ext == "html" || ext == "htm" || ext == "svg") {
                Regex("</?[A-Za-z0-9:._-]+").findAll(code).forEach { m ->
                    addStyle(SpanStyle(color = tagColor, fontWeight = FontWeight.Medium), m.range.first, m.range.last + 1)
                }
            }

            // JSON / YAML / INI Keys
            if (ext == "json" || ext == "yaml" || ext == "yml" || ext == "ini" || ext == "properties" || ext == "toml") {
                Regex("(?m)^\\s*([A-Za-z0-9_.-]+)\\s*[:=]").findAll(code).forEach { m ->
                    val g = m.groups[1]
                    if (g != null) {
                        addStyle(SpanStyle(color = keyColor, fontWeight = FontWeight.Medium), g.range.first, g.range.last + 1)
                    }
                }
            }

            // Keywords
            if (defaultKeywords.isNotEmpty()) {
                Regex("\\b[A-Za-z_#][A-Za-z0-9_]*\\b").findAll(code).forEach { m ->
                    if (m.value in defaultKeywords) {
                        addStyle(SpanStyle(color = kwColor, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
                    }
                }
            }
        }
    }

    fun resolveDisplayNameAndSize(context: Context, uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "document"
        var size = -1L
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) name = cursor.getString(nameIdx)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                }
            }
        }
        return name to size
    }
}
