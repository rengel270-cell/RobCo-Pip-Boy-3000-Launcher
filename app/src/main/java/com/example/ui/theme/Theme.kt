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
import androidx.compose.ui.unit.dp

@Immutable
data class PipPalette(
    val preset: PhosphorPreset = PhosphorPreset.GREEN,
    val primary: Color = preset.primary,
    val bright: Color = preset.bright,
    val mid: Color = preset.mid,
    val dim: Color = preset.dim,
    val soft: Color = preset.soft,
    val isNightMode: Boolean = false,
    val glowStrength: Float = 1f,
    val scanlineOpacity: Float = 0.38f,
    val fontScale: Float = 1f,
)

val LocalPipPalette = staticCompositionLocalOf { PipPalette() }

private val PipShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private fun Color.dimForAmoledNight(factor: Float = 0.44f): Color {
    return Color(
        red = red * factor,
        green = green * factor,
        blue = blue * factor,
        alpha = alpha,
    )
}

@Composable
fun PipBoyTheme(
    preset: PhosphorPreset = PhosphorPreset.GREEN,
    nightMode: Boolean = false,
    glowStrength: Float = 1f,
    scanlineOpacity: Float = 0.38f,
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val effPrimary = if (nightMode) preset.primary.dimForAmoledNight(0.46f) else preset.primary
    val effBright = if (nightMode) preset.bright.dimForAmoledNight(0.46f) else preset.bright
    val effMid = if (nightMode) preset.mid.dimForAmoledNight(0.55f) else preset.mid
    val effDim = if (nightMode) preset.dim.dimForAmoledNight(0.60f) else preset.dim
    val effSoft = if (nightMode) preset.soft.dimForAmoledNight(0.55f) else preset.soft
    val effGlow = if (nightMode) (glowStrength * 0.35f).coerceAtMost(0.4f) else glowStrength

    val colorScheme = darkColorScheme(
        primary = effPrimary,
        onPrimary = AmoledBlack,
        primaryContainer = effSoft,
        onPrimaryContainer = effBright,
        secondary = effMid,
        onSecondary = AmoledBlack,
        secondaryContainer = effSoft,
        onSecondaryContainer = effPrimary,
        tertiary = effBright,
        onTertiary = AmoledBlack,
        background = AmoledBlack,
        onBackground = effPrimary,
        surface = AmoledBlack,
        onSurface = effPrimary,
        surfaceVariant = AmoledSurface,
        onSurfaceVariant = effMid,
        outline = effDim,
        outlineVariant = effSoft,
    )

    val palette = PipPalette(
        preset = preset,
        primary = effPrimary,
        bright = effBright,
        mid = effMid,
        dim = effDim,
        soft = effSoft,
        isNightMode = nightMode,
        glowStrength = effGlow,
        scanlineOpacity = scanlineOpacity,
        fontScale = fontScale,
    )

    CompositionLocalProvider(LocalPipPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildPipTypography(fontScale),
            shapes = PipShapes,
            content = content,
        )
    }
}

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit,
) {
    PipBoyTheme(content = content)
}
