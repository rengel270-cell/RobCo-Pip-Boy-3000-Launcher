package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

@Immutable
data class PipPalette(
    val preset: PhosphorPreset = PhosphorPreset.GREEN,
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

@Composable
fun PipBoyTheme(
    preset: PhosphorPreset = PhosphorPreset.GREEN,
    glowStrength: Float = 1f,
    scanlineOpacity: Float = 0.38f,
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val colorScheme = darkColorScheme(
        primary = preset.primary,
        onPrimary = AmoledBlack,
        primaryContainer = preset.soft,
        onPrimaryContainer = preset.bright,
        secondary = preset.mid,
        onSecondary = AmoledBlack,
        secondaryContainer = preset.soft,
        onSecondaryContainer = preset.primary,
        tertiary = preset.bright,
        onTertiary = AmoledBlack,
        background = AmoledBlack,
        onBackground = preset.primary,
        surface = AmoledBlack,
        onSurface = preset.primary,
        surfaceVariant = AmoledSurface,
        onSurfaceVariant = preset.mid,
        outline = preset.dim,
        outlineVariant = preset.soft,
    )

    val palette = PipPalette(
        preset = preset,
        glowStrength = glowStrength,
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
