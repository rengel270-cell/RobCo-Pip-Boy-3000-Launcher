package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.VaultMood
import com.example.ui.theme.PhosphorPreset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CrtOverlay(
    scanlineOpacity: Float,
    flickerEnabled: Boolean,
    phosphorColor: Color,
    modifier: Modifier = Modifier,
    animationsActive: Boolean = true,
) {
    val sweepProgress: Float
    val flickerAlpha: Float
    if (animationsActive) {
        val transition = rememberInfiniteTransition(label = "crt_overlay")
        sweepProgress = transition.animateFloat(
            initialValue = -0.15f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "crt_sweep",
        ).value
        flickerAlpha = transition.animateFloat(
            initialValue = 0f,
            targetValue = if (flickerEnabled) 0.045f else 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "crt_flicker",
        ).value
    } else {
        sweepProgress = -1f
        flickerAlpha = 0f
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        if (scanlineOpacity > 0.01f) {
            val stepPx = 4.dp.toPx().coerceAtLeast(3f)
            val lineAlpha = (scanlineOpacity * 0.45f).coerceIn(0f, 0.7f)
            var y = 0f
            while (y < size.height) {
                drawLine(
                    color = Color.Black.copy(alpha = lineAlpha),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = stepPx * 0.45f,
                )
                y += stepPx
            }
        }

        if (sweepProgress in 0f..1f) {
            val sweepHeight = size.height * 0.09f
            val sweepY = sweepProgress * size.height
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        phosphorColor.copy(alpha = 0.09f),
                        Color.Transparent,
                    ),
                    startY = sweepY - sweepHeight / 2f,
                    endY = sweepY + sweepHeight / 2f,
                ),
                topLeft = Offset(0f, sweepY - sweepHeight / 2f),
                size = Size(size.width, sweepHeight),
            )
        }

        if (flickerEnabled && flickerAlpha > 0f) {
            drawRect(color = Color.Black.copy(alpha = flickerAlpha))
        }
    }
}

@Composable
fun VaultBoyCanvas(
    mood: VaultMood,
    phosphorColor: Color,
    midColor: Color,
    glowStrength: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    animationsActive: Boolean = true,
) {
    val fastPhase: Float
    val slowPhase: Float
    val pulseUnit: Float
    if (animationsActive) {
        val transition = rememberInfiniteTransition(label = "vault_boy_loop")
        fastPhase = transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 760, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "vb_fast_phase",
        ).value
        slowPhase = transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "vb_slow_phase",
        ).value
        pulseUnit = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "vb_pulse_unit",
        ).value
    } else {
        fastPhase = 0f
        slowPhase = 0f
        pulseUnit = 0f
    }

    val springSpec = spring<Float>(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
    val targetTiltBase by animateFloatAsState(
        targetValue = when (mood) {
            VaultMood.CARDIO_CORRER -> 3.2f
            VaultMood.SIGILO -> 2.4f
            VaultMood.CANSADO -> 2.0f
            VaultMood.PENSATIVO -> -1.5f
            else -> 0f
        },
        animationSpec = springSpec,
        label = "vb_tilt_base",
    )
    val targetScaleBoost by animateFloatAsState(
        targetValue = when (mood) {
            VaultMood.VICTORIA, VaultMood.FUERZA, VaultMood.FESTEJO_NUKA -> 1.04f
            VaultMood.SIGILO, VaultMood.CANSADO -> 0.96f
            else -> 1.0f
        },
        animationSpec = springSpec,
        label = "vb_scale_boost",
    )

    val sFast = sin(fastPhase.toDouble()).toFloat()
    val sSlow = sin(slowPhase.toDouble()).toFloat()

    val bobPx = when (mood) {
        VaultMood.CARDIO_CORRER -> -abs(sFast) * 6.5f
        VaultMood.VICTORIA, VaultMood.FESTEJO_NUKA, VaultMood.FELIZ_THUMBS_UP -> -abs(sFast) * 4.5f
        VaultMood.RADIO_MUSICA -> sFast * 3.5f
        VaultMood.CARGANDO -> -abs(sSlow) * 3.5f + sFast * 1.6f
        VaultMood.ALERTA, VaultMood.HERIDO_CRITICO, VaultMood.SARCASMO_SHOCK -> sFast * 2.2f
        VaultMood.DORMIR_REPOSO -> sSlow * 4.2f
        VaultMood.CANSADO -> sSlow * 3.2f
        VaultMood.COMBATE, VaultMood.FUERZA -> -abs(sFast) * 2.8f
        else -> sSlow * 2.4f
    }

    val swayDeg = targetTiltBase + when (mood) {
        VaultMood.RADIO_MUSICA -> sFast * 4.2f
        VaultMood.CARISMA_TRATO -> sSlow * 3.0f
        VaultMood.DORMIR_REPOSO -> sSlow * 2.2f
        VaultMood.CARDIO_CORRER -> sFast * 2.2f
        VaultMood.HERIDO_CRITICO, VaultMood.ALERTA -> sFast * 2.5f
        VaultMood.SARCASMO_SHOCK -> sSlow * 2.6f
        VaultMood.COMBATE -> sFast * 1.8f
        else -> sSlow * 1.1f
    }

    val breathAmp = when (mood) {
        VaultMood.CANSADO, VaultMood.DORMIR_REPOSO -> 0.024f
        VaultMood.FUERZA, VaultMood.CARGANDO -> 0.022f
        else -> 0.014f
    }
    val breathWave = if (mood == VaultMood.RADIO_MUSICA || mood == VaultMood.CARDIO_CORRER) sFast else sSlow
    val scaleY = targetScaleBoost * (1f + breathWave * breathAmp)
    val scaleX = targetScaleBoost * (1f - breathWave * (breathAmp * 0.65f))

    val spriteColorFilter = remember(phosphorColor) {
        buildPhosphorTintFilter(phosphorColor)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(134.dp, 152.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = "Vault Boy estado ${mood.label}, tocar para cambiar animación"
            }
            .testTag("vault_boy_canvas"),
    ) {
        // 1. Background phosphor aura & kinetic halo rings
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawMoodBackAura(
                mood = mood,
                phosphorColor = phosphorColor,
                midColor = midColor,
                glowStrength = glowStrength,
                slowPhase = slowPhase,
                fastPhase = fastPhase,
                pulseUnit = pulseUnit,
            )
        }

        // 2. Exact retro phosphor-green Vault Boy sprite with smooth crossfade + live kinematics
        AnimatedContent(
            targetState = mood,
            transitionSpec = {
                (fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.93f)) togetherWith
                    (fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 1.04f))
            },
            label = "vault_boy_sprite_transition",
            modifier = Modifier.fillMaxSize(),
        ) { targetMood ->
            Image(
                painter = painterResource(id = targetMood.drawableRes),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = spriteColorFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = bobPx
                        rotationZ = swayDeg
                        this.scaleX = scaleX
                        this.scaleY = scaleY
                    },
            )
        }

        // 3. Foreground real-time animated particles (sparks, Zzz, music notes, bubbles, glints)
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawMoodForegroundFx(
                mood = mood,
                phosphorColor = phosphorColor,
                midColor = midColor,
                glowStrength = glowStrength,
                slowPhase = slowPhase,
                fastPhase = fastPhase,
                pulseUnit = pulseUnit,
            )
        }
    }
}

private fun buildPhosphorTintFilter(targetColor: Color): ColorFilter? {
    val nativeGreen = PhosphorPreset.GREEN.primary
    val dr = abs(targetColor.red - nativeGreen.red)
    val dg = abs(targetColor.green - nativeGreen.green)
    val db = abs(targetColor.blue - nativeGreen.blue)
    if (dr < 0.04f && dg < 0.04f && db < 0.04f) {
        return null
    }
    // Map phosphor-green sprite luminance cleanly onto the active theme preset
    // while keeping #000000 AMOLED black untouched.
    val tr = targetColor.red * 1.16f
    val tg = targetColor.green * 1.16f
    val tb = targetColor.blue * 1.16f
    val matrix = ColorMatrix(
        floatArrayOf(
            0.22f * tr, 0.68f * tr, 0.10f * tr, 0f, 0f,
            0.22f * tg, 0.68f * tg, 0.10f * tg, 0f, 0f,
            0.22f * tb, 0.68f * tb, 0.10f * tb, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
    return ColorFilter.colorMatrix(matrix)
}

private fun DrawScope.drawMoodBackAura(
    mood: VaultMood,
    phosphorColor: Color,
    midColor: Color,
    glowStrength: Float,
    slowPhase: Float,
    fastPhase: Float,
    pulseUnit: Float,
) {
    val center = Offset(size.width * 0.5f, size.height * 0.52f)
    val baseRadius = size.minDimension * 0.48f
    val pulseFactor = 0.92f + 0.10f * sin(slowPhase.toDouble()).toFloat()

    val glowBaseAlpha = when (mood) {
        VaultMood.SIGILO, VaultMood.DORMIR_REPOSO -> 0.08f
        VaultMood.CARGANDO, VaultMood.VICTORIA, VaultMood.FESTEJO_NUKA -> 0.24f
        VaultMood.ALERTA, VaultMood.HERIDO_CRITICO -> 0.20f + 0.08f * abs(sin(fastPhase.toDouble()).toFloat())
        else -> 0.15f
    }

    if (glowStrength > 0.02f) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    phosphorColor.copy(alpha = (glowBaseAlpha * glowStrength).coerceIn(0f, 0.42f)),
                    midColor.copy(alpha = (0.06f * glowStrength).coerceIn(0f, 0.18f)),
                    Color.Transparent,
                ),
                center = center,
                radius = baseRadius * pulseFactor,
            ),
            radius = baseRadius * pulseFactor,
            center = center,
        )
    }

    when (mood) {
        VaultMood.VICTORIA, VaultMood.FORTUNA_CHAPAS, VaultMood.FUERZA -> {
            val rayCount = 12
            val innerR = size.minDimension * 0.24f
            val outerR = size.minDimension * 0.49f
            rotate(degrees = (slowPhase * 180f / PI).toFloat() * 0.25f, pivot = center) {
                for (i in 0 until rayCount) {
                    val angle = (2f * PI / rayCount * i).toFloat()
                    drawLine(
                        color = phosphorColor.copy(alpha = 0.18f),
                        start = Offset(center.x + cos(angle) * innerR, center.y + sin(angle) * innerR),
                        end = Offset(center.x + cos(angle) * outerR, center.y + sin(angle) * outerR),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
        VaultMood.TACTICO_BRUJULA, VaultMood.EXPLORADOR -> {
            val radarR = size.minDimension * 0.43f
            drawCircle(
                color = phosphorColor.copy(alpha = 0.16f),
                radius = radarR,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
            rotate(degrees = pulseUnit * 360f, pivot = center) {
                drawLine(
                    color = phosphorColor.copy(alpha = 0.28f),
                    start = center,
                    end = Offset(center.x, center.y - radarR),
                    strokeWidth = 1.4.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
        VaultMood.MEDICO, VaultMood.CURACION_STIMPAK, VaultMood.CARDIO_CORRER -> {
            val expandR = size.minDimension * (0.20f + 0.27f * pulseUnit)
            val ringAlpha = (1f - pulseUnit) * 0.34f
            drawCircle(
                color = phosphorColor.copy(alpha = ringAlpha),
                radius = expandR,
                center = center,
                style = Stroke(width = 1.6.dp.toPx()),
            )
        }
        VaultMood.CARGANDO -> {
            val expandR = size.minDimension * (0.24f + 0.24f * pulseUnit)
            drawCircle(
                color = phosphorColor.copy(alpha = (1f - pulseUnit) * 0.36f),
                radius = expandR,
                center = center,
                style = Stroke(width = 1.8.dp.toPx()),
            )
        }
        else -> Unit
    }
}

private fun DrawScope.drawMoodForegroundFx(
    mood: VaultMood,
    phosphorColor: Color,
    midColor: Color,
    glowStrength: Float,
    slowPhase: Float,
    fastPhase: Float,
    pulseUnit: Float,
) {
    val w = size.width
    val h = size.height

    when (mood) {
        VaultMood.CARGANDO -> {
            // Crackling phosphor sparks around the silhouette
            val jitter = sin(fastPhase.toDouble()).toFloat()
            val sparkPoints = listOf(
                Offset(w * 0.14f, h * (0.28f + 0.03f * jitter)),
                Offset(w * 0.86f, h * (0.30f - 0.03f * jitter)),
                Offset(w * 0.12f, h * (0.66f - 0.02f * jitter)),
                Offset(w * 0.88f, h * (0.64f + 0.02f * jitter)),
            )
            sparkPoints.forEachIndexed { idx, pt ->
                val alpha = 0.35f + 0.55f * abs(sin((fastPhase + idx * 1.1f).toDouble()).toFloat())
                val dir = if (idx % 2 == 0) -1f else 1f
                val path = Path().apply {
                    moveTo(pt.x, pt.y)
                    lineTo(pt.x + dir * 7.dp.toPx(), pt.y - 4.dp.toPx())
                    lineTo(pt.x + dir * 4.dp.toPx(), pt.y + 1.dp.toPx())
                    lineTo(pt.x + dir * 11.dp.toPx(), pt.y - 2.dp.toPx())
                }
                drawPath(
                    path = path,
                    color = phosphorColor.copy(alpha = alpha),
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }
        VaultMood.DORMIR_REPOSO -> {
            // Gently floating phosphor Z particle
            val drift = pulseUnit
            val zx = w * (0.69f + drift * 0.12f)
            val zy = h * (0.24f - drift * 0.14f)
            val zAlpha = (1f - drift) * 0.82f
            val s = 6.dp.toPx()
            val zPath = Path().apply {
                moveTo(zx - s, zy - s)
                lineTo(zx + s, zy - s)
                lineTo(zx - s, zy + s)
                lineTo(zx + s, zy + s)
            }
            drawPath(
                path = zPath,
                color = phosphorColor.copy(alpha = zAlpha),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        VaultMood.RADIO_MUSICA -> {
            // Animated stereo soundwave arcs + floating note pulse
            val wavePulse = 0.35f + 0.55f * abs(sin(fastPhase.toDouble()).toFloat())
            listOf(Offset(w * 0.18f, h * 0.24f), Offset(w * 0.82f, h * 0.24f)).forEachIndexed { idx, pt ->
                val side = if (idx == 0) -1f else 1f
                drawArc(
                    color = phosphorColor.copy(alpha = wavePulse),
                    startAngle = if (idx == 0) 135f else -45f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(pt.x - 10.dp.toPx(), pt.y - 10.dp.toPx()),
                    size = Size(20.dp.toPx(), 20.dp.toPx()),
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
                )
                drawCircle(
                    color = phosphorColor.copy(alpha = wavePulse),
                    radius = 2.4.dp.toPx(),
                    center = Offset(pt.x + side * 6.dp.toPx(), pt.y - 8.dp.toPx() * pulseUnit),
                )
            }
        }
        VaultMood.CIENTIFICO, VaultMood.FESTEJO_NUKA -> {
            // Rising vapor/fizz bubbles above the flask / Nuka bottle
            val originX = if (mood == VaultMood.CIENTIFICO) w * 0.24f else w * 0.22f
            for (i in 0..2) {
                val p = (pulseUnit + i * 0.33f) % 1f
                val bx = originX + sin((p * 6.28f + i).toDouble()).toFloat() * 5.dp.toPx()
                val by = h * (0.28f - p * 0.20f)
                drawCircle(
                    color = phosphorColor.copy(alpha = (1f - p) * 0.78f),
                    radius = (1.6f + (1f - p) * 1.4f).dp.toPx(),
                    center = Offset(bx, by),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
            }
        }
        VaultMood.ALERTA, VaultMood.HERIDO_CRITICO -> {
            // Pulsing warning ticks at top corners
            val blink = 0.28f + 0.65f * abs(sin(fastPhase.toDouble()).toFloat())
            val len = 8.dp.toPx()
            drawLine(
                color = phosphorColor.copy(alpha = blink),
                start = Offset(w * 0.14f, h * 0.14f),
                end = Offset(w * 0.14f + len, h * 0.18f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = phosphorColor.copy(alpha = blink),
                start = Offset(w * 0.86f, h * 0.14f),
                end = Offset(w * 0.86f - len, h * 0.18f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        VaultMood.CARDIO_CORRER -> {
            // Kinetic trailing speed lines behind runner
            val shift = pulseUnit * 10.dp.toPx()
            for (i in 0..2) {
                val y = h * (0.34f + i * 0.16f)
                val xStart = w * 0.06f + shift * (0.6f + i * 0.2f)
                drawLine(
                    color = midColor.copy(alpha = (1f - pulseUnit) * 0.65f),
                    start = Offset(xStart, y),
                    end = Offset(xStart + 14.dp.toPx(), y),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
        VaultMood.FELIZ_THUMBS_UP, VaultMood.FORTUNA_CHAPAS, VaultMood.CARISMA_TRATO, VaultMood.VICTORIA -> {
            // Subtle twinkling phosphor glint star
            val starAlpha = (0.25f + 0.65f * abs(sin(slowPhase.toDouble()).toFloat())) * glowStrength.coerceIn(0.4f, 1.2f)
            val sx = w * 0.82f
            val sy = h * 0.18f
            val r = 5.5.dp.toPx()
            drawLine(
                color = phosphorColor.copy(alpha = starAlpha.coerceIn(0f, 0.9f)),
                start = Offset(sx - r, sy),
                end = Offset(sx + r, sy),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = phosphorColor.copy(alpha = starAlpha.coerceIn(0f, 0.9f)),
                start = Offset(sx, sy - r),
                end = Offset(sx, sy + r),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        else -> Unit
    }
}
