package com.example.ui.theme

import androidx.compose.ui.graphics.Color

val AmoledBlack = Color(0xFF000000)
val ObsidianSurface = Color(0xFF0A0E16)
val ObsidianElevated = Color(0xFF121824)
val ObsidianBorder = Color(0x1FFFFFFF)
val SonicCyan = Color(0xFF00E5FF)
val SonicEmerald = Color(0xFF00E676)
val SonicAmber = Color(0xFFFFB300)
val SonicCrimson = Color(0xFFFF3D57)
val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF94A3B8)
val TextMuted = Color(0xFF64748B)

fun parseHexColor(hex: String, fallback: Color = SonicCyan): Color {
    return runCatching {
        val cleaned = hex.trim().removePrefix("#")
        val value = cleaned.toLong(16)
        when (cleaned.length) {
            6 -> Color(0xFF000000L or value)
            8 -> Color(value)
            else -> fallback
        }
    }.getOrDefault(fallback)
}
