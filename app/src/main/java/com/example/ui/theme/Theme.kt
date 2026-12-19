package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class SonicVisualTokens(
    val accent: Color = SonicCyan,
    val secondaryAccent: Color = SonicEmerald,
    val cornerRadius: Dp = 16.dp,
    val glassAlpha: Float = 0.78f,
    val spacingScale: Float = 1.0f,
    val buttonStyle: String = "GRADIENT" // GRADIENT | SOLID | OUTLINED
)

val LocalSonicTokens = staticCompositionLocalOf { SonicVisualTokens() }

@Composable
fun SonicDpiTheme(
    tokens: SonicVisualTokens = SonicVisualTokens(),
    content: @Composable () -> Unit
) {
    val scheme = darkColorScheme(
        primary = tokens.accent,
        onPrimary = AmoledBlack,
        primaryContainer = tokens.accent.copy(alpha = 0.16f),
        onPrimaryContainer = tokens.accent,
        secondary = tokens.secondaryAccent,
        onSecondary = AmoledBlack,
        secondaryContainer = tokens.secondaryAccent.copy(alpha = 0.16f),
        onSecondaryContainer = tokens.secondaryAccent,
        tertiary = SonicAmber,
        onTertiary = AmoledBlack,
        error = SonicCrimson,
        onError = TextPrimary,
        errorContainer = SonicCrimson.copy(alpha = 0.16f),
        onErrorContainer = SonicCrimson,
        background = AmoledBlack,
        onBackground = TextPrimary,
        surface = ObsidianSurface,
        onSurface = TextPrimary,
        surfaceVariant = ObsidianElevated,
        onSurfaceVariant = TextSecondary,
        outline = ObsidianBorder,
        outlineVariant = Color(0x14FFFFFF)
    )

    val shapes = Shapes(
        small = RoundedCornerShape((tokens.cornerRadius.value * 0.55f).dp),
        medium = RoundedCornerShape(tokens.cornerRadius),
        large = RoundedCornerShape((tokens.cornerRadius.value * 1.25f).dp)
    )

    CompositionLocalProvider(LocalSonicTokens provides tokens) {
        MaterialTheme(
            colorScheme = scheme,
            typography = SonicTypography,
            shapes = shapes,
            content = content
        )
    }
}
