package com.example.ai

import com.example.reader.FileFormatEngine
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

data class DetectedFileFormat(
    val detectedType: String,
    val mimeType: String,
    val magicHex: String,
    val encoding: String,
    val isBinary: Boolean,
    val extensionMatchesContent: Boolean
)

data class ElfHeaderInfo(
    val isElf: Boolean,
    val bits: String,
    val endianness: String,
    val fileType: String,
    val machineArch: String,
    val entryPointHex: String,
    val programHeaderOffset: Long,
    val sectionHeaderOffset: Long,
    val programHeaderCount: Int,
    val sectionHeaderCount: Int
)

data class FoundOccurrence(
    val id: Int,
    val lineOrOffset: String,
    val byteOffset: Int,
    val lineNumber: Int,
    val matchedText: String,
    val valueType: String,
    val contextSnippet: String,
    val selected: Boolean = true
)

data class DiffLine(
    val lineNumber: Int,
    val before: String?,
    val after: String?,
    val kind: String // "SAME" | "REMOVED" | "ADDED"
)

data class FileIntelligenceReport(
    val fileName: String,
    val fileSizeBytes: Long,
    val detected: DetectedFileFormat,
    val elfInfo: ElfHeaderInfo? = null,
    val beginnerSummary: String,
    val technicalSummary: String,
    val overview: String,
    val purpose: String,
    val keyVariablesAndSettings: List<Pair<String, String>>,
    val notableNumbers: List<String>,
    val printableStrings: List<Pair<Int, String>>,
    val unknownStructures: List<String>,
    val modificationPoints: List<String>,
    val risks: List<String>,
    val readableConversion: String,
    val isTextEditable: Boolean
)

data class AiModificationProposal(
    val query: String,
    val oldValue: String,
    val newValue: String,
    val matches: List<FoundOccurrence>,
    val explanation: String,
    val warning: String
)

object SonicOfflineAiEngine {

    fun detectFormat(bytes: ByteArray, fileName: String): DetectedFileFormat {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val magicHex = bytes.take(12).joinToString(" ") { String.format(Locale.US, "%02X", it.toInt() and 0xFF) }

        fun startsWith(vararg pattern: Int): Boolean {
            if (bytes.size < pattern.size) return false
            return pattern.indices.all { (bytes[it].toInt() and 0xFF) == pattern[it] }
        }

        val (type, mime, binary) = when {
            startsWith(0x7F, 0x45, 0x4C, 0x46) -> Triple("ELF Binary / Shared Library (.so)", "application/x-elf", true)
            startsWith(0x64, 0x65, 0x78, 0x0A) -> Triple("Dalvik Executable (.dex)", "application/x-dex", true)
            startsWith(0x25, 0x50, 0x44, 0x46) -> Triple("PDF Document", "application/pdf", true)
            startsWith(0x50, 0x4B, 0x03, 0x04) -> {
                val label = when (ext) {
                    "apk" -> "Android APK (ZIP Container)"
                    "aab" -> "Android App Bundle (ZIP Container)"
                    "aar" -> "Android Library AAR (ZIP Container)"
                    "jar" -> "Java Archive JAR (ZIP Container)"
                    "docx" -> "Word DOCX (OOXML ZIP)"
                    "xlsx" -> "Excel XLSX (OOXML ZIP)"
                    "pptx" -> "PowerPoint PPTX (OOXML ZIP)"
                    else -> "ZIP Archive Container"
                }
                Triple(label, "application/zip", true)
            }
            startsWith(0x89, 0x50, 0x4E, 0x47) -> Triple("PNG Image", "image/png", true)
            startsWith(0xFF, 0xD8, 0xFF) -> Triple("JPEG Image", "image/jpeg", true)
            startsWith(0x47, 0x49, 0x46, 0x38) -> Triple("GIF Image", "image/gif", true)
            startsWith(0x42, 0x4D) -> Triple("BMP Image", "image/bmp", true)
            startsWith(0x1F, 0x8B) -> Triple("GZIP Archive", "application/gzip", true)
            bytes.size >= 16 && String(bytes, 0, 15, Charsets.US_ASCII) == "SQLite format 3" ->
                Triple("SQLite 3 Database", "application/vnd.sqlite3", true)
            else -> {
                val sampleLen = minOf(bytes.size, 2048)
                var controlBytes = 0
                for (i in 0 until sampleLen) {
                    val c = bytes[i].toInt() and 0xFF
                    if (c == 0 || (c < 32 && c != 9 && c != 10 && c != 13)) controlBytes++
                }
                val isBin = sampleLen > 0 && (controlBytes.toFloat() / sampleLen) > 0.05f
                if (isBin) {
                    Triple("Unknown / Generic Binary Data", "application/octet-stream", true)
                } else {
                    val textHead = String(bytes, 0, sampleLen, Charsets.UTF_8).trimStart()
                    when {
                        textHead.startsWith("{") || textHead.startsWith("[") -> Triple("JSON Structured Data", "application/json", false)
                        textHead.startsWith("<?xml") || textHead.startsWith("<") -> Triple("XML / HTML Markup", "application/xml", false)
                        ext == "kt" || ext == "kts" -> Triple("Kotlin Source Code", "text/x-kotlin", false)
                        ext == "java" -> Triple("Java Source Code", "text/x-java", false)
                        ext == "csv" -> Triple("CSV Spreadsheet Data", "text/csv", false)
                        ext == "md" || ext == "markdown" -> Triple("Markdown Document", "text/markdown", false)
                        ext == "ini" || ext == "properties" || ext == "conf" -> Triple("Key-Value Configuration", "text/plain", false)
                        ext == "yaml" || ext == "yml" -> Triple("YAML Configuration", "text/yaml", false)
                        else -> Triple("Plain Text / Source File", "text/plain", false)
                    }
                }
            }
        }

        val encoding = if (binary) {
            "Binary (Raw Bytes)"
        } else {
            if (startsWith(0xEF, 0xBB, 0xBF)) "UTF-8 (BOM)"
            else if (startsWith(0xFF, 0xFE)) "UTF-16 LE"
            else if (startsWith(0xFE, 0xFF)) "UTF-16 BE"
            else "UTF-8 / ASCII"
        }

        val extMatches = when {
            type.contains("ELF") -> ext == "so" || ext == "elf"
            type.contains("PNG") -> ext == "png"
            type.contains("JPEG") -> ext == "jpg" || ext == "jpeg"
            type.contains("PDF") -> ext == "pdf"
            type.contains("JSON") -> ext == "json"
            type.contains("DEX") -> ext == "dex"
            type.contains("APK") -> ext == "apk"
            else -> true
        }

        return DetectedFileFormat(type, mime, magicHex.ifBlank { "(empty)" }, encoding, binary, extMatches)
    }

    fun parseElfHeader(bytes: ByteArray): ElfHeaderInfo? {
        if (bytes.size < 52) return null
        if (bytes[0] != 0x7F.toByte() || bytes[1] != 'E'.code.toByte() || bytes[2] != 'L'.code.toByte() || bytes[3] != 'F'.code.toByte()) {
            return null
        }
        val elfClass = bytes[4].toInt() and 0xFF
        val bits = when (elfClass) {
            1 -> "ELF32 (32-bit)"
            2 -> "ELF64 (64-bit)"
            else -> "Unknown ($elfClass)"
        }
        val dataEnc = bytes[5].toInt() and 0xFF
        val endian = if (dataEnc == 1) ByteOrder.LITTLE_ENDIAN else ByteOrder.BIG_ENDIAN
        val endianLabel = if (dataEnc == 1) "Little Endian" else "Big Endian"

        val bb = ByteBuffer.wrap(bytes).order(endian)
        val eType = bb.getShort(16).toInt() and 0xFFFF
        val typeLabel = when (eType) {
            1 -> "ET_REL (Relocatable)"
            2 -> "ET_EXEC (Executable)"
            3 -> "ET_DYN (Shared Library .so)"
            4 -> "ET_CORE (Core Dump)"
            else -> "Type 0x${eType.toString(16)}"
        }
        val machine = bb.getShort(18).toInt() and 0xFFFF
        val machineLabel = when (machine) {
            3 -> "x86 (32-bit)"
            40 -> "ARM (armeabi-v7a)"
            62 -> "x86_64"
            183 -> "ARM64 (aarch64)"
            243 -> "RISC-V"
            else -> "Arch 0x${machine.toString(16)}"
        }

        val entry: Long
        val phOff: Long
        val shOff: Long
        val phNum: Int
        val shNum: Int
        if (elfClass == 2 && bytes.size >= 64) {
            entry = bb.getLong(24)
            phOff = bb.getLong(32)
            shOff = bb.getLong(40)
            phNum = bb.getShort(56).toInt() and 0xFFFF
            shNum = bb.getShort(60).toInt() and 0xFFFF
        } else {
            entry = (bb.getInt(24).toLong() and 0xFFFFFFFFL)
            phOff = (bb.getInt(28).toLong() and 0xFFFFFFFFL)
            shOff = (bb.getInt(32).toLong() and 0xFFFFFFFFL)
            phNum = bb.getShort(44).toInt() and 0xFFFF
            shNum = bb.getShort(46).toInt() and 0xFFFF
        }

        return ElfHeaderInfo(
            isElf = true,
            bits = bits,
            endianness = endianLabel,
            fileType = typeLabel,
            machineArch = machineLabel,
            entryPointHex = "0x${entry.toString(16).uppercase()}",
            programHeaderOffset = phOff,
            sectionHeaderOffset = shOff,
            programHeaderCount = phNum,
            sectionHeaderCount = shNum
        )
    }

    fun analyzeFile(fileName: String, bytes: ByteArray): FileIntelligenceReport {
        val detected = detectFormat(bytes, fileName)
        val elf = if (detected.detectedType.startsWith("ELF")) parseElfHeader(bytes) else null
        val printable = FileFormatEngine.extractPrintableStrings(bytes, minLen = 4, maxCount = 100)

        val variables = mutableListOf<Pair<String, String>>()
        val numbers = mutableListOf<String>()
        val unknown = mutableListOf<String>()
        val modPoints = mutableListOf<String>()
        val risks = mutableListOf<String>()
        val readableBuilder = StringBuilder()

        if (!detected.isBinary) {
            val text = String(bytes, Charsets.UTF_8)
            val lines = text.lines()

            // Extract key/value pairs & variable declarations deterministically
            val jsonExtracted = extractJsonKeyValues(text)
            if (jsonExtracted.isNotEmpty()) {
                variables.addAll(jsonExtracted.take(30))
                readableBuilder.appendLine("Structured JSON Keys (${jsonExtracted.size} found):")
                jsonExtracted.take(40).forEach { (k, v) -> readableBuilder.appendLine("  • $k = $v") }
            } else {
                Regex("(?m)^\\s*(?:const\\s+val|val|var|let|const|int|float|double)?\\s*([A-Za-z_][A-Za-z0-9_.-]{1,32})\\s*[:=]\\s*([^;\\n]{1,64})").findAll(text)
                    .take(30)
                    .forEach { m ->
                        val k = m.groupValues[1].trim()
                        val v = m.groupValues[2].trim()
                        if (k.lowercase() !in setOf("if", "for", "while", "http", "https")) {
                            variables.add(k to v)
                        }
                    }
                if (variables.isNotEmpty()) {
                    readableBuilder.appendLine("Detected Variables & Settings (${variables.size}):")
                    variables.forEach { (k, v) -> readableBuilder.appendLine("  • $k → $v") }
                } else {
                    readableBuilder.appendLine("Plain text (${lines.size} lines):")
                    readableBuilder.appendLine(text.take(2000))
                }
            }

            numbers.addAll(
                Regex("\\b\\d+(?:\\.\\d+)?\\b").findAll(text).map { it.value }.distinct().take(24)
            )
            modPoints.add("Text/config values can be safely searched and modified with Before/After Diff.")
            if (detected.detectedType.contains("JSON")) {
                modPoints.add("JSON structure is validated before saving a new copy.")
            }
            if (detected.detectedType.contains("Kotlin") || detected.detectedType.contains("Java")) {
                risks.add("Source code changes require recompiling/rebuilding the app APK to take effect.")
            }
            risks.add("Original file is preserved — modifications save to a new copy by default.")

            val purpose = when {
                fileName.lowercase().contains("dpi") -> "Appears to store display density / scaling settings or DPI utility logic."
                detected.detectedType.contains("JSON") -> "Stores structured configuration or data exchange objects."
                detected.detectedType.contains("XML") -> "Defines structured markup, layout, or manifest configuration."
                detected.detectedType.contains("Kotlin") || detected.detectedType.contains("Java") -> "Contains application source code logic (${lines.size} lines)."
                detected.detectedType.contains("CSV") -> "Holds tabular rows and columns suitable for spreadsheet analysis."
                else -> "Human-readable text document (${lines.size} lines, ${FileFormatEngine.formatBytes(bytes.size.toLong())})."
            }

            val beginner = buildString {
                appendLine("This file is a ${detected.detectedType} (${FileFormatEngine.formatBytes(bytes.size.toLong())}).")
                appendLine(purpose)
                if (variables.isNotEmpty()) {
                    appendLine("I found ${variables.size} setting(s)/variable(s) such as ${variables.take(4).joinToString { "${it.first}=${it.second}" }}.")
                }
                if (numbers.isNotEmpty()) {
                    appendLine("Notable numbers inside: ${numbers.take(8).joinToString(", ")}.")
                }
                appendLine("You can ask me to find or change specific values and I'll show a safe Before-and-After comparison first.")
            }

            val tech = buildString {
                appendLine("Format: ${detected.detectedType} | MIME: ${detected.mimeType}")
                appendLine("Encoding: ${detected.encoding} | Magic: ${detected.magicHex}")
                appendLine("Extension matches content: ${if (detected.extensionMatchesContent) "YES" else "MISMATCH (trust magic bytes)"}")
                appendLine("Lines: ${lines.size} | Chars: ${text.length} | Keys/Vars: ${variables.size}")
                appendLine("Engine: Sonic Deterministic Parser v1 (offline, zero model RAM overhead)")
            }

            return FileIntelligenceReport(
                fileName = fileName,
                fileSizeBytes = bytes.size.toLong(),
                detected = detected,
                elfInfo = null,
                beginnerSummary = beginner.trim(),
                technicalSummary = tech.trim(),
                overview = "${detected.detectedType} • ${lines.size} lines • ${FileFormatEngine.formatBytes(bytes.size.toLong())}",
                purpose = purpose,
                keyVariablesAndSettings = variables,
                notableNumbers = numbers,
                printableStrings = printable.take(30),
                unknownStructures = unknown,
                modificationPoints = modPoints,
                risks = risks,
                readableConversion = readableBuilder.toString().trim(),
                isTextEditable = true
            )
        }

        // Binary Analysis (honest & never fabricated!)
        if (elf != null) {
            variables.add("Architecture" to elf.machineArch)
            variables.add("Binary Class" to elf.bits)
            variables.add("Endianness" to elf.endianness)
            variables.add("Object Type" to elf.fileType)
            variables.add("Entry Point" to elf.entryPointHex)
            variables.add("Program Headers" to "${elf.programHeaderCount} @ 0x${elf.programHeaderOffset.toString(16)}")
            variables.add("Section Headers" to "${elf.sectionHeaderCount} @ 0x${elf.sectionHeaderOffset.toString(16)}")
            readableBuilder.appendLine("ELF Header Interpretation:")
            variables.forEach { (k, v) -> readableBuilder.appendLine("  • $k: $v") }
        }
        readableBuilder.appendLine("\nExtracted Printable ASCII Strings (${printable.size}):")
        printable.take(40).forEach { (off, s) ->
            readableBuilder.appendLine(String.format(Locale.US, "  0x%06X  %s", off, s))
        }
        readableBuilder.appendLine("\nHex Preview (first 256 bytes):")
        readableBuilder.append(FileFormatEngine.formatHexDump(bytes, 0, 256))

        unknown.add("Compressed, encrypted, or compiled machine-code sections cannot be faithfully reconstructed into original source code.")
        if (elf != null) {
            unknown.add("Full ARM64/x86 instruction disassembly and symbol relocation edits require external toolchain rebuild (NDK/llvm-objdump).")
        }
        modPoints.add("Read-only inspection and hex/string export are safe.")
        modPoints.add("Fixed-offset binary patching is intentionally restricted to prevent corrupting executable code.")
        risks.add("Modifying raw bytes inside .so, .dex, or .apk files can break signatures, checksums, or crash host applications.")
        risks.add("Sonic never executes imported binaries or automatically installs APKs.")

        val purpose = when {
            elf != null -> "Compiled native shared library/binary (${elf.machineArch}, ${elf.bits})."
            detected.detectedType.contains("DEX") -> "Compiled Android Dalvik/ART bytecode."
            detected.detectedType.contains("APK") -> "Packaged Android application archive."
            detected.detectedType.contains("PDF") -> "Binary portable document format — open in File Reader PDF viewer to render pages."
            else -> "Binary container/data file. Only headers, magic bytes, and printable ASCII strings can be deterministically decoded."
        }

        val beginner = buildString {
            appendLine("This is a binary file (${detected.detectedType}), NOT plain text.")
            appendLine(purpose)
            if (elf != null) {
                appendLine("I decoded its ELF header: ${elf.machineArch}, ${elf.bits}, ${elf.fileType}.")
            }
            appendLine("I extracted ${printable.size} readable text string(s) from inside the binary bytes.")
            appendLine("Honest note: Compiled/encrypted sections cannot be fully decoded into source code offline.")
        }

        val tech = buildString {
            appendLine("Format (magic-byte detected): ${detected.detectedType}")
            appendLine("MIME: ${detected.mimeType} | Magic: ${detected.magicHex}")
            appendLine("Extension matches content: ${if (detected.extensionMatchesContent) "YES" else "MISMATCH"}")
            if (elf != null) {
                appendLine("ELF: ${elf.bits}, ${elf.endianness}, ${elf.machineArch}, Entry=${elf.entryPointHex}, PH=${elf.programHeaderCount}, SH=${elf.sectionHeaderCount}")
            }
            appendLine("Printable strings extracted: ${printable.size} | Total buffer: ${bytes.size} bytes")
        }

        return FileIntelligenceReport(
            fileName = fileName,
            fileSizeBytes = bytes.size.toLong(),
            detected = detected,
            elfInfo = elf,
            beginnerSummary = beginner.trim(),
            technicalSummary = tech.trim(),
            overview = "${detected.detectedType} • ${FileFormatEngine.formatBytes(bytes.size.toLong())}",
            purpose = purpose,
            keyVariablesAndSettings = variables,
            notableNumbers = emptyList(),
            printableStrings = printable,
            unknownStructures = unknown,
            modificationPoints = modPoints,
            risks = risks,
            readableConversion = readableBuilder.toString().trim(),
            isTextEditable = false
        )
    }

    private fun extractJsonKeyValues(text: String): List<Pair<String, String>> {
        val list = mutableListOf<Pair<String, String>>()
        val trimmed = text.trim()
        if (!trimmed.startsWith("{")) return emptyList()
        runCatching {
            val obj = JSONObject(trimmed)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.opt(k)
                list.add(k to v.toString().take(80))
            }
        }
        return list
    }

    fun findValueOccurrences(content: String, queryValue: String): List<FoundOccurrence> {
        if (queryValue.isBlank()) return emptyList()
        val lines = content.lines()
        val matches = mutableListOf<FoundOccurrence>()
        val escaped = Regex.escape(queryValue)
        val regex = Regex(escaped, RegexOption.IGNORE_CASE)
        var byteAcc = 0
        var id = 1
        lines.forEachIndexed { lineIdx, line ->
            regex.findAll(line).forEach { m ->
                val vType = when {
                    m.value.toIntOrNull() != null -> "Integer"
                    m.value.toFloatOrNull() != null -> "Float"
                    m.value.equals("true", true) || m.value.equals("false", true) -> "Boolean"
                    else -> "String / Token"
                }
                matches.add(
                    FoundOccurrence(
                        id = id++,
                        lineOrOffset = "Line ${lineIdx + 1}:${m.range.first + 1}",
                        byteOffset = byteAcc + m.range.first,
                        lineNumber = lineIdx + 1,
                        matchedText = m.value,
                        valueType = vType,
                        contextSnippet = line.trim().take(100)
                    )
                )
            }
            byteAcc += line.toByteArray(Charsets.UTF_8).size + 1
        }
        return matches.take(80)
    }

    fun answerNaturalLanguageQuery(
        question: String,
        report: FileIntelligenceReport,
        textContent: String?
    ): Pair<String, AiModificationProposal?> {
        val q = question.trim()
        val ql = q.lowercase()

        // Pattern: "change [something] [from] X to Y" or "replace X with Y"
        val changeRegex = Regex("(?:change|replace|set|update)(?:\\s+(?:value|setting|all|the|occurrences?))?\\s+(?:[a-zA-Z0-9_.-]+\\s+)?(?:from\\s+)?[\"']?([^\"'\\s]+)[\"']?\\s+(?:to|with)\\s+[\"']?([^\"'\\s]+)[\"']?", RegexOption.IGNORE_CASE)
        changeRegex.find(q)?.let { m ->
            val oldVal = m.groupValues[1]
            val newVal = m.groupValues[2]
            if (!report.isTextEditable || textContent == null) {
                return "Cannot safely modify '$oldVal' → '$newVal' inside a binary file (${report.detected.detectedType}). Blindly replacing bytes can corrupt executable sections or checksums. Rebuild from source instead." to null
            }
            val found = findValueOccurrences(textContent, oldVal)
            if (found.isEmpty()) {
                return "I searched the actual file contents and found 0 occurrences of '$oldVal'. Nothing was changed." to null
            }
            val proposal = AiModificationProposal(
                query = q,
                oldValue = oldVal,
                newValue = newVal,
                matches = found,
                explanation = "Found ${found.size} occurrence(s) of '$oldVal'. Review each line below, select which to update, and confirm to inspect the Before/After diff.",
                warning = "Always verify JSON/XML/code syntax after replacing values. Original file will NOT be overwritten."
            )
            return "Found ${found.size} occurrence(s) of '$oldVal'. I prepared a safe modification proposal — review and confirm below before applying." to proposal
        }

        // Pattern: "find all values equal to X" / "find X"
        val findRegex = Regex("find\\s+(?:all\\s+)?(?:values?\\s+)?(?:equal\\s+to\\s+)?[\"']?([^\"'\\n]+)[\"']?", RegexOption.IGNORE_CASE)
        findRegex.find(q)?.let { m ->
            val target = m.groupValues[1].trim()
            if (!report.isTextEditable || textContent == null) {
                val hits = report.printableStrings.filter { it.second.contains(target, ignoreCase = true) }
                if (hits.isEmpty()) return "No printable strings matching '$target' found in the binary buffer." to null
                return buildString {
                    appendLine("Found ${hits.size} printable string hit(s) for '$target':")
                    hits.take(15).forEach { (off, s) -> appendLine("• 0x${off.toString(16).uppercase()}: $s") }
                }.trim() to null
            }
            val found = findValueOccurrences(textContent, target)
            if (found.isEmpty()) return "0 occurrences of '$target' found in ${report.fileName}." to null
            return buildString {
                appendLine("Found ${found.size} occurrence(s) of '$target':")
                found.take(15).forEach { o ->
                    appendLine("• ${o.lineOrOffset} (${o.valueType}): ${o.contextSnippet}")
                }
            }.trim() to null
        }

        return when {
            ql.contains("binary") || ql.contains("decode") || ql.contains("unknown") -> {
                val msg = buildString {
                    appendLine("Format detected via magic bytes: ${report.detected.detectedType} (${report.detected.magicHex}).")
                    if (report.unknownStructures.isNotEmpty()) {
                        appendLine("What cannot be fully decoded:")
                        report.unknownStructures.forEach { appendLine("• $it") }
                    } else {
                        appendLine("This file is fully readable UTF-8 text — no opaque binary sections detected.")
                    }
                    if (report.elfInfo != null) {
                        appendLine("Decoded ELF header: ${report.elfInfo.bits}, ${report.elfInfo.machineArch}, ${report.elfInfo.fileType}, entry ${report.elfInfo.entryPointHex}.")
                    }
                }.trim()
                msg to null
            }
            ql.contains("what does") || ql.contains("explain") || ql.contains("summary") || ql.contains("purpose") -> {
                report.beginnerSummary to null
            }
            ql.contains("technical") || ql.contains("header") || ql.contains("magic") -> {
                report.technicalSummary to null
            }
            ql.contains("number") || ql.contains("value") || ql.contains("setting") -> {
                val msg = buildString {
                    if (report.keyVariablesAndSettings.isNotEmpty()) {
                        appendLine("Identified settings/keys:")
                        report.keyVariablesAndSettings.take(15).forEach { (k, v) -> appendLine("• $k = $v") }
                    }
                    if (report.notableNumbers.isNotEmpty()) {
                        appendLine("Notable numbers: ${report.notableNumbers.take(15).joinToString(", ")}")
                    }
                    if (isEmpty()) appendLine("No explicit key-value settings extracted.")
                }.trim()
                msg to null
            }
            ql.contains("risk") || ql.contains("safe") -> {
                buildString {
                    appendLine("Safety Assessment:")
                    report.risks.forEach { appendLine("• $it") }
                }.trim() to null
            }
            else -> {
                buildString {
                    appendLine("Analysis from Sonic Deterministic Parser (offline, no neural LLM loaded):")
                    appendLine("• File: ${report.fileName} (${report.detected.detectedType})")
                    appendLine("• Purpose: ${report.purpose}")
                    appendLine("\nTry asking:")
                    appendLine("  \"What does this file do?\"")
                    appendLine("  \"Find all values equal to 480\"")
                    appendLine("  \"Change 100 to 200\"")
                    appendLine("  \"Explain which parts of this binary cannot be decoded\"")
                }.trim() to null
            }
        }
    }

    fun applySelectedReplacements(
        original: String,
        oldValue: String,
        newValue: String,
        selectedIds: Set<Int>,
        allMatches: List<FoundOccurrence>
    ): String {
        val selectedOffsets = allMatches.filter { it.id in selectedIds }.map { it.lineNumber to it.matchedText }.groupBy { it.first }
        if (selectedOffsets.isEmpty()) return original

        val lines = original.lines().toMutableList()
        selectedOffsets.forEach { (lineNum, _) ->
            val idx = lineNum - 1
            if (idx in lines.indices) {
                lines[idx] = lines[idx].replace(oldValue, newValue, ignoreCase = true)
            }
        }
        return lines.joinToString("\n")
    }

    fun computeDiff(original: String, modified: String): List<DiffLine> {
        val a = original.lines()
        val b = modified.lines()
        val maxLen = maxOf(a.size, b.size)
        val result = mutableListOf<DiffLine>()
        for (i in 0 until maxLen) {
            val la = a.getOrNull(i)
            val lb = b.getOrNull(i)
            if (la == lb) {
                if (la != null) result.add(DiffLine(i + 1, la, lb, "SAME"))
            } else {
                if (la != null) result.add(DiffLine(i + 1, la, null, "REMOVED"))
                if (lb != null) result.add(DiffLine(i + 1, null, lb, "ADDED"))
            }
        }
        return result
    }

    fun exportReport(report: FileIntelligenceReport, format: String, modifiedContent: String? = null): String {
        return when (format.uppercase()) {
            "MARKDOWN", "MD" -> buildString {
                appendLine("# Sonic Offline AI Report: ${report.fileName}")
                appendLine("- **Detected Format**: ${report.detected.detectedType}")
                appendLine("- **MIME Type**: `${report.detected.mimeType}`")
                appendLine("- **Magic Bytes**: `${report.detected.magicHex}`")
                appendLine("- **Size**: ${FileFormatEngine.formatBytes(report.fileSizeBytes)}")
                appendLine("\n## Beginner Explanation\n${report.beginnerSummary}")
                appendLine("\n## Technical Explanation\n```\n${report.technicalSummary}\n```")
                appendLine("\n## Readable Conversion\n```\n${report.readableConversion}\n```")
                if (report.risks.isNotEmpty()) {
                    appendLine("\n## Safety Notes")
                    report.risks.forEach { appendLine("- $it") }
                }
                appendLine("\n> *Generated locally by Sonic Deterministic Parser v1 — labeled as an analysis report.*")
            }
            "JSON" -> JSONObject().apply {
                put("fileName", report.fileName)
                put("fileSizeBytes", report.fileSizeBytes)
                put("detectedType", report.detected.detectedType)
                put("mimeType", report.detected.mimeType)
                put("magicHex", report.detected.magicHex)
                put("isBinary", report.detected.isBinary)
                put("purpose", report.purpose)
                put("beginnerSummary", report.beginnerSummary)
                put("technicalSummary", report.technicalSummary)
                put("variables", JSONArray().apply {
                    report.keyVariablesAndSettings.forEach { (k, v) ->
                        put(JSONObject().put("key", k).put("value", v))
                    }
                })
                put("risks", JSONArray(report.risks))
                put("note", "Analysis report produced offline; not a reconstructed binary.")
            }.toString(2)
            "HTML" -> buildString {
                appendLine("<!DOCTYPE html><html><head><meta charset='utf-8'><title>${escapeHtml(report.fileName)}</title>")
                appendLine("<style>body{background:#05080f;color:#e2e8f0;font-family:sans-serif;padding:24px;}pre{background:#0f172a;padding:12px;border-radius:8px;overflow:auto;}</style></head><body>")
                appendLine("<h1>Sonic Offline AI Report: ${escapeHtml(report.fileName)}</h1>")
                appendLine("<p><b>Format:</b> ${escapeHtml(report.detected.detectedType)} | <b>Magic:</b> <code>${escapeHtml(report.detected.magicHex)}</code></p>")
                appendLine("<h2>Summary</h2><pre>${escapeHtml(report.beginnerSummary)}</pre>")
                appendLine("<h2>Readable Content</h2><pre>${escapeHtml(report.readableConversion)}</pre>")
                appendLine("</body></html>")
            }
            "CSV" -> buildString {
                appendLine("Key,Value")
                report.keyVariablesAndSettings.forEach { (k, v) ->
                    appendLine("\"${k.replace("\"", "\"\"")}\",\"${v.replace("\"", "\"\"")}\"")
                }
            }
            "ORIGINAL" -> modifiedContent ?: report.readableConversion
            else -> buildString {
                appendLine("=== SONIC OFFLINE AI REPORT: ${report.fileName} ===")
                appendLine(report.technicalSummary)
                appendLine("\n--- EXPLANATION ---\n${report.beginnerSummary}")
                appendLine("\n--- READABLE VIEW ---\n${report.readableConversion}")
            }
        }
    }

    private fun escapeHtml(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}
