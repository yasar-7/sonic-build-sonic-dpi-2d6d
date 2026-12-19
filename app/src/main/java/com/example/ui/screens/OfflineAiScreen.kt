package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiModificationProposal
import com.example.ai.DiffLine
import com.example.ai.SonicOfflineAiEngine
import com.example.reader.FileFormatEngine
import com.example.ui.MainViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.SonicActionButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.SonicAmber
import com.example.ui.theme.SonicCrimson
import com.example.ui.theme.SonicEmerald
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class AiChatBubble(val fromUser: Boolean, val text: String)

@Composable
fun OfflineAiScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val report by viewModel.aiFileReport.collectAsStateWithLifecycle()
    val rawText by viewModel.aiRawText.collectAsStateWithLifecycle()
    val models by viewModel.aiModels.collectAsStateWithLifecycle()

    var techView by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf("Chat") } // Chat | Readable | Models
    var queryInput by remember { mutableStateOf("") }
    var activeProposal by remember { mutableStateOf<AiModificationProposal?>(null) }
    var selectedMatchIds by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var diffPreview by remember { mutableStateOf<Pair<String, List<DiffLine>>?>(null) }
    var showExportMenu by remember { mutableStateOf(false) }

    val messages = remember {
        mutableStateListOf(
            AiChatBubble(
                fromUser = false,
                text = "Import any file (JSON, Kotlin, XML, CSV, ELF .so, APK, DEX, unknown binary). I use deterministic magic-byte parsing & local analysis completely offline — never fabricating decoded values."
            )
        )
    }

    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val (name, _) = FileFormatEngine.resolveDisplayNameAndSize(context, uri)
                val (bytes, _) = context.contentResolver.openInputStream(uri)?.use {
                    FileFormatEngine.readBytesCapped(it, 512 * 1024)
                } ?: (ByteArray(0) to false)
                withContext(Dispatchers.Main) {
                    viewModel.openFileInAi(name, bytes)
                    messages.add(AiChatBubble(false, "Analyzed '$name' (${FileFormatEngine.formatBytes(bytes.size.toLong())}). Ask me what it does, find values, or request changes."))
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Action Bar
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SonicActionButton(
                    text = "Import File",
                    icon = Icons.Rounded.FolderOpen,
                    onClick = { pickFile.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f)
                )
                SonicActionButton(
                    text = "Export",
                    icon = Icons.Rounded.Download,
                    onClick = { if (report != null) showExportMenu = true else viewModel.notifyMessage("Analyze a file first.") },
                    outlined = true,
                    color = SonicEmerald
                )
            }
        }

        // Mode Tabs
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("Chat", "Readable", "Models")) { t ->
                    FilterChip(selected = activeTab == t, onClick = { activeTab = t }, label = { Text(t) })
                }
            }
        }

        // Loaded File Overview
        if (report != null) {
            val r = report!!
            item {
                GlassCard(borderColor = if (r.detected.isBinary) SonicAmber.copy(alpha = 0.45f) else SonicEmerald.copy(alpha = 0.45f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(r.fileName, style = MaterialTheme.typography.titleMedium)
                            Text(r.detected.detectedType, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            Text("Magic: ${r.detected.magicHex}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont), color = TextSecondary)
                        }
                        StatusPill(
                            text = if (r.detected.isBinary) "BINARY" else "TEXT",
                            color = if (r.detected.isBinary) SonicAmber else SonicEmerald
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !techView, onClick = { techView = false }, label = { Text("Beginner View") })
                        FilterChip(selected = techView, onClick = { techView = true }, label = { Text("Technical View") })
                    }
                    Text(
                        if (techView) r.technicalSummary else r.beginnerSummary,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = if (techView) JetBrainsMonoFont else MaterialTheme.typography.bodySmall.fontFamily),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (!r.detected.extensionMatchesContent) {
                        Spacer(Modifier.height(6.dp))
                        StatusPill("EXTENSION MISMATCH — USING MAGIC BYTES", SonicCrimson)
                    }
                }
            }
        }

        when (activeTab) {
            "Chat" -> {
                // Quick prompt suggestions
                if (report != null) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(
                                listOf(
                                    "What does this file do?",
                                    "Find all values equal to 480",
                                    "Change 100 to 200",
                                    "Explain unknown binary sections"
                                )
                            ) { prompt ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        val (reply, prop) = SonicOfflineAiEngine.answerNaturalLanguageQuery(prompt, report!!, rawText)
                                        messages.add(AiChatBubble(true, prompt))
                                        messages.add(AiChatBubble(false, reply))
                                        activeProposal = prop
                                        selectedMatchIds = prop?.matches?.map { it.id }?.toSet() ?: emptySet()
                                    },
                                    label = { Text(prompt, maxLines = 1) }
                                )
                            }
                        }
                    }
                }

                // Modification Proposal Card (safe interactive selection!)
                activeProposal?.let { prop ->
                    item {
                        GlassCard(borderColor = SonicAmber.copy(alpha = 0.6f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CompareArrows, contentDescription = null, tint = SonicAmber)
                                Text("Confirm Modification: '${prop.oldValue}' → '${prop.newValue}'", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(prop.explanation, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Spacer(Modifier.height(6.dp))
                            prop.matches.take(10).forEach { m ->
                                val checked = m.id in selectedMatchIds
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = {
                                            selectedMatchIds = if (it) selectedMatchIds + m.id else selectedMatchIds - m.id
                                        }
                                    )
                                    Column {
                                        Text("${m.lineOrOffset} (${m.valueType})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        Text(m.contextSnippet, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SonicActionButton(
                                    text = "Preview Diff",
                                    icon = Icons.Rounded.CompareArrows,
                                    onClick = {
                                        val orig = rawText ?: return@SonicActionButton
                                        val updated = SonicOfflineAiEngine.applySelectedReplacements(
                                            orig, prop.oldValue, prop.newValue, selectedMatchIds, prop.matches
                                        )
                                        diffPreview = updated to SonicOfflineAiEngine.computeDiff(orig, updated)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { activeProposal = null }) { Text("Cancel") }
                            }
                        }
                    }
                }

                // Diff Preview Card (Before & After Comparison)
                diffPreview?.let { (newContent, diffLines) ->
                    item {
                        GlassCard(borderColor = SonicEmerald.copy(alpha = 0.6f)) {
                            Text("Before & After Comparison", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            diffLines.filter { it.kind != "SAME" }.take(24).forEach { d ->
                                val bg = if (d.kind == "REMOVED") SonicCrimson.copy(alpha = 0.16f) else SonicEmerald.copy(alpha = 0.16f)
                                val fg = if (d.kind == "REMOVED") SonicCrimson else SonicEmerald
                                val prefix = if (d.kind == "REMOVED") "- " else "+ "
                                Text(
                                    "L${d.lineNumber} $prefix${d.before ?: d.after}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                                    color = fg,
                                    modifier = Modifier.fillMaxWidth().background(bg).padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SonicActionButton(
                                    text = "Save New Copy",
                                    icon = Icons.Rounded.CheckCircle,
                                    onClick = {
                                        val base = report?.fileName ?: "modified.txt"
                                        val outFile = File(viewModel.repo.workspaceDir(), "ai_mod_$base")
                                        outFile.writeText(newContent)
                                        viewModel.updateAiText(newContent, outFile.name)
                                        diffPreview = null
                                        activeProposal = null
                                        viewModel.notifyMessage("Saved new file '${outFile.name}' (original preserved!)")
                                    },
                                    color = SonicEmerald,
                                    modifier = Modifier.weight(1f)
                                )
                                SonicActionButton(
                                    text = "Reject",
                                    icon = Icons.Rounded.Restore,
                                    onClick = { diffPreview = null },
                                    color = SonicCrimson,
                                    outlined = true
                                )
                            }
                        }
                    }
                }

                // Conversation Bubbles
                items(messages) { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth(0.9f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (msg.fromUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                    else Color(0xFF0E1420)
                                )
                                .border(
                                    BorderStroke(1.dp, if (msg.fromUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else Color(0x1EFFFFFF)),
                                    RoundedCornerShape(14.dp)
                                )
                                .padding(12.dp)
                        ) {
                            Text(
                                if (msg.fromUser) "You" else "Sonic Offline Parser",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (msg.fromUser) MaterialTheme.colorScheme.primary else SonicEmerald
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(msg.text, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                // Input row
                item {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = queryInput,
                            onValueChange = { queryInput = it },
                            placeholder = { Text("Ask or say: Change 100 to 200") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            val q = queryInput.trim()
                            if (q.isNotBlank()) {
                                messages.add(AiChatBubble(true, q))
                                val r = report
                                if (r == null) {
                                    messages.add(AiChatBubble(false, "Import a file first so I can parse its actual contents."))
                                } else {
                                    val (reply, prop) = SonicOfflineAiEngine.answerNaturalLanguageQuery(q, r, rawText)
                                    messages.add(AiChatBubble(false, reply))
                                    if (prop != null) {
                                        activeProposal = prop
                                        selectedMatchIds = prop.matches.map { it.id }.toSet()
                                    }
                                }
                                queryInput = ""
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            "Readable" -> {
                item {
                    if (report == null) {
                        InfoBanner("Import any file or tap the Sparkle icon inside File Reader to convert it to a human-readable structured view.", icon = Icons.Rounded.AutoAwesome)
                    } else {
                        val r = report!!
                        GlassCard {
                            Text("CONVERT TO HUMAN-READABLE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(6.dp))
                            Text(r.readableConversion, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont))
                        }
                        Spacer(Modifier.height(8.dp))
                        if (r.unknownStructures.isNotEmpty()) {
                            GlassCard(borderColor = SonicAmber.copy(alpha = 0.45f)) {
                                Text("Unknown / Undecodable Sections", style = MaterialTheme.typography.titleMedium, color = SonicAmber)
                                r.unknownStructures.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = TextSecondary) }
                            }
                        }
                    }
                }
            }

            "Models" -> {
                item {
                    InfoBanner(
                        "Honest 4 GB RAM Notice: Sonic runs the deterministic parser immediately with zero extra RAM. Optional quantized neural models (.gguf) require a llama.cpp native runtime build — no fake models are simulated.",
                        icon = Icons.Rounded.Security,
                        accent = SonicAmber
                    )
                }
                items(models, key = { it.id }) { m ->
                    GlassCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Memory, contentDescription = null, tint = if (m.status == "ACTIVE") SonicEmerald else TextSecondary)
                                Column {
                                    Text(m.name, style = MaterialTheme.typography.titleMedium)
                                    Text("${m.quantization} • ${m.sizeMb} MB • Min ${m.minRamGb} GB RAM • ctx ${m.contextTokens}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }
                            StatusPill(m.status, if (m.status == "ACTIVE") SonicEmerald else SonicAmber)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(m.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }
    }

    if (showExportMenu && report != null) {
        AlertDialog(
            onDismissRequest = { showExportMenu = false },
            title = { Text("Export Report (Saved to Workspace)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("TXT", "MARKDOWN", "JSON", "CSV", "HTML").forEach { fmt ->
                        TextButton(onClick = {
                            val ext = when (fmt) { "MARKDOWN" -> "md"; "JSON" -> "json"; "CSV" -> "csv"; "HTML" -> "html"; else -> "txt" }
                            val content = SonicOfflineAiEngine.exportReport(report!!, fmt, rawText)
                            val out = File(viewModel.repo.workspaceDir(), "report_${report!!.fileName}.$ext")
                            out.writeText(content)
                            showExportMenu = false
                            viewModel.notifyMessage("Exported ${out.name} to Workspace")
                        }) {
                            Text("Export as $fmt", modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showExportMenu = false }) { Text("Close") } }
        )
    }
}
