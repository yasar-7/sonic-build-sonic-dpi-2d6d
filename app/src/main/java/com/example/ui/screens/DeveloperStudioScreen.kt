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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.UiThemeConfigEntity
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
import com.example.ui.theme.parseHexColor
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

@Composable
fun DeveloperStudioScreen(viewModel: MainViewModel) {
    val scope = rememberCoroutineScope()
    val studioPath by viewModel.studioFilePath.collectAsStateWithLifecycle()
    val themes by viewModel.themes.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf("Source Editor") } // Source Editor | UI Designer
    val workspaceDir = remember { viewModel.repo.workspaceDir() }
    val editableFiles = remember(activeTab) {
        workspaceDir.walkTopDown().filter {
            it.isFile && it.extension.lowercase() in setOf("kt", "java", "xml", "json", "ini", "md", "csv", "txt", "gradle", "properties")
        }.toList().sortedBy { it.name }
    }

    var currentFile by remember { mutableStateOf<File?>(null) }
    var editorText by remember { mutableStateOf("") }
    var savedSnapshot by remember { mutableStateOf("") }
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var validationMsg by remember { mutableStateOf("Ready") }
    val undoStack = remember { mutableStateListOf<String>() }
    val redoStack = remember { mutableStateListOf<String>() }

    LaunchedEffect(studioPath, editableFiles) {
        val target = studioPath?.let { File(it) }?.takeIf { it.exists() }
            ?: editableFiles.firstOrNull { it.name == "DpiHelper.kt" }
            ?: editableFiles.firstOrNull()
        if (target != null && currentFile?.absolutePath != target.absolutePath) {
            val content = runCatching { target.readText() }.getOrDefault("")
            currentFile = target
            editorText = content
            savedSnapshot = content
            undoStack.clear()
            redoStack.clear()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = activeTab == "Source Editor",
                onClick = { activeTab = "Source Editor" },
                label = { Text("Source Editor") },
                leadingIcon = { Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            FilterChip(
                selected = activeTab == "UI Designer",
                onClick = { activeTab = "UI Designer" },
                label = { Text("UI Designer (Live)") },
                leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
        }

        if (activeTab == "Source Editor") {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(editableFiles, key = { it.absolutePath }) { f ->
                            FilterChip(
                                selected = currentFile?.absolutePath == f.absolutePath,
                                onClick = {
                                    val c = runCatching { f.readText() }.getOrDefault("")
                                    currentFile = f
                                    editorText = c
                                    savedSnapshot = c
                                    undoStack.clear()
                                    redoStack.clear()
                                },
                                label = { Text(f.name) }
                            )
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = if (editorText != savedSnapshot) "UNSAVED" else "SAVED",
                            color = if (editorText != savedSnapshot) SonicAmber else SonicEmerald
                        )
                        Row {
                            IconButton(onClick = {
                                if (undoStack.isNotEmpty()) {
                                    redoStack.add(editorText)
                                    editorText = undoStack.removeAt(undoStack.lastIndex)
                                }
                            }) { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo") }
                            IconButton(onClick = {
                                if (redoStack.isNotEmpty()) {
                                    undoStack.add(editorText)
                                    editorText = redoStack.removeAt(redoStack.lastIndex)
                                }
                            }) { Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo") }
                            IconButton(onClick = {
                                val f = currentFile
                                if (f != null && f.extension.equals("json", true)) {
                                    FileFormatEngine.prettyPrintJson(editorText).onSuccess {
                                        undoStack.add(editorText)
                                        editorText = it
                                        validationMsg = "Formatted valid JSON"
                                    }.onFailure { validationMsg = "JSON error: ${it.message}" }
                                } else {
                                    val braces = editorText.count { it == '{' } - editorText.count { it == '}' }
                                    validationMsg = if (braces == 0) "Brace check PASS" else "Brace mismatch ($braces)"
                                }
                            }) { Icon(Icons.Rounded.FormatAlignLeft, contentDescription = "Format / Check") }
                            IconButton(onClick = {
                                val f = currentFile ?: return@IconButton
                                val prev = savedSnapshot
                                f.writeText(editorText)
                                savedSnapshot = editorText
                                scope.launch {
                                    viewModel.repo.recordEdit(f.absolutePath, f.name, "Edited in Developer Studio", prev, editorText)
                                }
                                validationMsg = "Saved ${f.name} (${editorText.lines().size} lines)"
                                viewModel.notifyMessage("Saved ${f.name} + recorded edit history")
                            }) { Icon(Icons.Rounded.Save, contentDescription = "Save", tint = SonicEmerald) }
                        }
                    }
                    Text(validationMsg, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(value = findText, onValueChange = { findText = it }, label = { Text("Find") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = replaceText, onValueChange = { replaceText = it }, label = { Text("Replace") }, singleLine = true, modifier = Modifier.weight(1f))
                        SonicActionButton(
                            text = "All",
                            icon = Icons.Rounded.CheckCircle,
                            onClick = {
                                if (findText.isNotBlank()) {
                                    undoStack.add(editorText)
                                    editorText = editorText.replace(findText, replaceText)
                                }
                            },
                            outlined = true
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = editorText,
                        onValueChange = { next ->
                            if (undoStack.size > 40) undoStack.removeAt(0)
                            undoStack.add(editorText)
                            redoStack.clear()
                            editorText = next
                        },
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont, fontSize = 12.sp, lineHeight = 18.sp),
                        label = { Text(currentFile?.name ?: "Editor") },
                        modifier = Modifier.fillMaxWidth().height(360.dp)
                    )
                }
                item {
                    InfoBanner(
                        text = "Native Kotlin/Java/XML source changes cannot be applied by restarting the app — validate, back up, rebuild a signed APK in Android Studio/CI, and verify in Update Studio.",
                        icon = Icons.Rounded.Info,
                        accent = SonicAmber
                    )
                }
            }
        } else {
            // Live Data-Driven UI Designer (Applies instantly without rebuilding!)
            val activeTheme = themes.firstOrNull { it.isActive } ?: themes.firstOrNull()
            var selectedAccent by remember(activeTheme) { mutableStateOf(activeTheme?.accentHex ?: "#00E5FF") }
            var selectedSecondary by remember(activeTheme) { mutableStateOf(activeTheme?.secondaryAccentHex ?: "#00E676") }
            var radius by remember(activeTheme) { mutableFloatStateOf((activeTheme?.cornerRadiusDp ?: 16).toFloat()) }
            var glassAlpha by remember(activeTheme) { mutableFloatStateOf(activeTheme?.cardGlassAlpha ?: 0.78f) }
            var buttonStyle by remember(activeTheme) { mutableStateOf(activeTheme?.buttonStyle ?: "GRADIENT") }

            val accentOptions = listOf("#00E5FF", "#00E676", "#FFB300", "#7C4DFF", "#FF3D57", "#38BDF8")

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    InfoBanner(
                        text = "Data-driven UI tokens update the entire app instantly with NO APK rebuild required.",
                        icon = Icons.Rounded.Palette,
                        accent = SonicEmerald
                    )
                }

                // Live Preview Card
                item {
                    val previewColor = parseHexColor(selectedAccent)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(radius.toInt().dp))
                            .background(Color(0xFF0A0E16).copy(alpha = glassAlpha))
                            .border(BorderStroke(1.dp, previewColor.copy(alpha = 0.55f)), RoundedCornerShape(radius.toInt().dp))
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("LIVE COMPONENT PREVIEW", style = MaterialTheme.typography.labelSmall, color = previewColor)
                            Text("480 DPI • Competitive Mode", style = MaterialTheme.typography.titleLarge, color = Color.White)
                            Text("Radius: ${radius.toInt()}dp • Glass: ${(glassAlpha * 100).toInt()}% • Style: $buttonStyle", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape((radius * 0.75f).toInt().dp))
                                    .background(if (buttonStyle == "OUTLINED") previewColor.copy(alpha = 0.1f) else previewColor)
                                    .border(BorderStroke(1.dp, previewColor), RoundedCornerShape((radius * 0.75f).toInt().dp))
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "APPLY GAMING MODE",
                                    color = if (buttonStyle == "OUTLINED") previewColor else Color.Black,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }

                // Accent Picker
                item {
                    GlassCard {
                        Text("Primary Accent Color", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            accentOptions.forEach { hex ->
                                val col = parseHexColor(hex)
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(col)
                                        .border(
                                            BorderStroke(if (selectedAccent == hex) 3.dp else 1.dp, Color.White),
                                            CircleShape
                                        )
                                        .clickable { selectedAccent = hex }
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("Card Corner Radius: ${radius.toInt()} dp", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Slider(value = radius, onValueChange = { radius = it }, valueRange = 4f..28f)
                        Text("Liquid Glass Opacity: ${(glassAlpha * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Slider(value = glassAlpha, onValueChange = { glassAlpha = it }, valueRange = 0.45f..0.96f)
                        Spacer(Modifier.height(6.dp))
                        Text("Button Style", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("GRADIENT", "SOLID", "OUTLINED").forEach { st ->
                                FilterChip(selected = buttonStyle == st, onClick = { buttonStyle = st }, label = { Text(st) })
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        SonicActionButton(
                            text = "Apply Live Across App",
                            icon = Icons.Rounded.CheckCircle,
                            onClick = {
                                viewModel.applyTheme(
                                    UiThemeConfigEntity(
                                        id = "custom_user_theme",
                                        name = "Custom Studio Theme",
                                        accentHex = selectedAccent,
                                        secondaryAccentHex = selectedSecondary,
                                        cornerRadiusDp = radius.toInt(),
                                        cardGlassAlpha = glassAlpha,
                                        buttonStyle = buttonStyle,
                                        isActive = true
                                    )
                                )
                            },
                            color = parseHexColor(selectedAccent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Built-in Presets
                item { SectionHeader("Saved Theme Presets") }
                items(themes, key = { it.id }) { t ->
                    GlassCard(
                        padding = PaddingValues(12.dp),
                        borderColor = if (t.isActive) parseHexColor(t.accentHex) else Color(0x1EFFFFFF),
                        onClick = { viewModel.applyTheme(t) }
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(22.dp).clip(CircleShape).background(parseHexColor(t.accentHex)))
                                Column {
                                    Text(t.name, style = MaterialTheme.typography.titleMedium)
                                    Text("${t.cornerRadiusDp}dp • ${t.buttonStyle} • ${t.accentHex}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }
                            if (t.isActive) StatusPill("ACTIVE", parseHexColor(t.accentHex))
                        }
                    }
                }
            }
        }
    }
}
