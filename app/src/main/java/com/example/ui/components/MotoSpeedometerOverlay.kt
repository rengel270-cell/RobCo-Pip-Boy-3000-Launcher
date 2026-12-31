package com.example.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PipUiState
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.LocalPipPalette
import com.example.ui.theme.OswaldFamily
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun MotoSpeedometerOverlay(
    state: PipUiState,
    onToggleTrip: () -> Unit,
    onResetTrip: () -> Unit,
    onExitMotoMode: () -> Unit,
    onPermissionsUpdated: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val t = state.telemetry
    val useMetric = state.settings.useMetricUnits

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        onPermissionsUpdated()
    }

    val unitFactor = if (useMetric) 1f else 0.621371f
    val speedUnit = if (useMetric) "km/h" else "mph"
    val distUnit = if (useMetric) "km" else "mi"

    val currentSpeedDisplay = (t.speedKmh * unitFactor).coerceAtLeast(0f)
    val maxSpeedDisplay = (state.motoMaxSpeedKmh * unitFactor).coerceAtLeast(0f)
    val avgSpeedDisplay = (state.motoAvgSpeedKmh * unitFactor).coerceAtLeast(0f)
    val distanceDisplay = (state.motoDistanceKm * unitFactor).coerceAtLeast(0f)

    val maxGaugeSpeed = if (useMetric) 180f else 120f
    val animatedSpeed by animateFloatAsState(
        targetValue = currentSpeedDisplay.coerceIn(0f, maxGaugeSpeed),
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "moto_speed_anim",
    )

    val totalSec = (state.motoElapsedMs / 1000L).coerceAtLeast(0L)
    val hh = totalSec / 3600L
    val mm = (totalSec % 3600L) / 60L
    val ss = totalSec % 60L
    val elapsedFormatted = String.format(Locale.US, "%02d:%02d:%02d", hh, mm, ss)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp))
                .background(AmoledBlack)
                .border(2.5.dp, primary, RoundedCornerShape(24.dp)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Header with status & explicit exit button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.TwoWheeler,
                            contentDescription = "Modo Moto",
                            tint = primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Column {
                            Text(
                                text = "MODO MOTO // TACÓMETRO",
                                style = MaterialTheme.typography.titleSmall,
                                color = primary,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "PANTALLA SIEMPRE ENCENDIDA · ${state.hoursText}:${state.minutesText} · BAT ${t.batteryPct}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.bright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    Surface(
                        onClick = onExitMotoMode,
                        color = palette.soft,
                        contentColor = primary,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.5.dp, primary),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_exit_moto_mode"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Salir de Modo Moto", modifier = Modifier.size(16.dp))
                            Text("SALIR", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (!state.hasLocationPermission) {
                    Surface(
                        onClick = {
                            locationLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        },
                        color = palette.soft,
                        contentColor = primary,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.5.dp, primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("btn_moto_grant_gps"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(Icons.Filled.GpsFixed, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "ACTIVAR PERMISO GPS PARA VELOCÍMETRO",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // Giant Tachometer + Speedometer Gauge
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(255.dp)
                        .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        .background(Color.Black, RoundedCornerShape(16.dp))
                        .padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(230.dp)
                            .testTag("canvas_moto_tachometer"),
                    ) {
                        val strokeW = 14.dp.toPx()
                        val r = size.minDimension / 2f - strokeW
                        val topLeft = Offset(center.x - r, center.y - r)
                        val arcSize = Size(r * 2f, r * 2f)
                        val startAngle = 150f
                        val totalSweep = 240f

                        // Background track
                        drawArc(
                            color = primary.copy(alpha = 0.16f),
                            startAngle = startAngle,
                            sweepAngle = totalSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round),
                        )

                        // Active speed arc
                        val activeSweep = (animatedSpeed / maxGaugeSpeed).coerceIn(0f, 1f) * totalSweep
                        if (activeSweep > 0.5f) {
                            drawArc(
                                brush = Brush.sweepGradient(
                                    0.0f to palette.mid,
                                    0.6f to primary,
                                    1.0f to palette.bright,
                                    center = center,
                                ),
                                startAngle = startAngle,
                                sweepAngle = activeSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round),
                            )
                        }

                        // Peak max speed marker
                        if (maxSpeedDisplay > 1f) {
                            val peakRatio = (maxSpeedDisplay / maxGaugeSpeed).coerceIn(0f, 1f)
                            val peakAngleRad = Math.toRadians((startAngle + peakRatio * totalSweep).toDouble())
                            val pStart = Offset(
                                center.x + ((r - 12.dp.toPx()) * cos(peakAngleRad)).toFloat(),
                                center.y + ((r - 12.dp.toPx()) * sin(peakAngleRad)).toFloat(),
                            )
                            val pEnd = Offset(
                                center.x + ((r + 10.dp.toPx()) * cos(peakAngleRad)).toFloat(),
                                center.y + ((r + 10.dp.toPx()) * sin(peakAngleRad)).toFloat(),
                            )
                            drawLine(
                                color = palette.bright,
                                start = pStart,
                                end = pEnd,
                                strokeWidth = 3.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }

                        // Tachometer tick marks
                        val segments = 18
                        for (i in 0..segments) {
                            val ratio = i.toFloat() / segments
                            val deg = startAngle + ratio * totalSweep
                            val rad = Math.toRadians(deg.toDouble())
                            val isMajor = i % 3 == 0
                            val innerR = if (isMajor) r - 24.dp.toPx() else r - 17.dp.toPx()
                            val outerR = r - 10.dp.toPx()
                            drawLine(
                                color = if (ratio <= animatedSpeed / maxGaugeSpeed) palette.bright else primary.copy(alpha = 0.45f),
                                start = Offset(center.x + (innerR * cos(rad)).toFloat(), center.y + (innerR * sin(rad)).toFloat()),
                                end = Offset(center.x + (outerR * cos(rad)).toFloat(), center.y + (outerR * sin(rad)).toFloat()),
                                strokeWidth = if (isMajor) 2.5.dp.toPx() else 1.3.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }

                        // Live Needle
                        val needleAngleRad = Math.toRadians((startAngle + activeSweep).toDouble())
                        val needleStart = Offset(
                            center.x - (14.dp.toPx() * cos(needleAngleRad)).toFloat(),
                            center.y - (14.dp.toPx() * sin(needleAngleRad)).toFloat(),
                        )
                        val needleEnd = Offset(
                            center.x + ((r - 28.dp.toPx()) * cos(needleAngleRad)).toFloat(),
                            center.y + ((r - 28.dp.toPx()) * sin(needleAngleRad)).toFloat(),
                        )
                        drawLine(
                            color = palette.bright,
                            start = needleStart,
                            end = needleEnd,
                            strokeWidth = 3.5.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        drawCircle(
                            color = primary.copy(alpha = 0.35f),
                            radius = 12.dp.toPx(),
                            center = center,
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = 28.dp),
                    ) {
                        Text(
                            text = "${currentSpeedDisplay.roundToInt()}",
                            fontFamily = OswaldFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 64.sp,
                            lineHeight = 64.sp,
                            color = primary,
                            modifier = Modifier.testTag("text_moto_current_speed"),
                        )
                        Text(
                            text = speedUnit.uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.bright,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (state.motoTripRunning) "● RUTA EN CURSO" else "❚❚ RUTA EN PAUSA",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.motoTripRunning) palette.bright else palette.mid,
                        )
                    }
                }

                // 2x2 Trip Computer Metrics
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MotoMetricBox(
                        label = "TIEMPO DE RUTA",
                        value = elapsedFormatted,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("text_moto_elapsed"),
                    )
                    MotoMetricBox(
                        label = "DISTANCIA",
                        value = String.format(Locale.US, "%.2f %s", distanceDisplay, distUnit),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("text_moto_distance"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MotoMetricBox(
                        label = "VEL. PROMEDIO",
                        value = String.format(Locale.US, "%.1f %s", avgSpeedDisplay, speedUnit),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("text_moto_avg_speed"),
                    )
                    MotoMetricBox(
                        label = "VEL. MÁXIMA",
                        value = String.format(Locale.US, "%.1f %s", maxSpeedDisplay, speedUnit),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("text_moto_max_speed"),
                    )
                }

                // GPS Telemetry strip
                PipPanelBox {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Filled.Speed, contentDescription = null, tint = primary, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (t.latitude != null && t.longitude != null) {
                                    "GPS ±${t.gpsAccuracyM?.toInt() ?: 0}m · RUMBO ${t.compassAzimuthDeg.toInt()}°"
                                } else {
                                    "ESPERANDO SEÑAL GPS SATELITAL..."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.bright,
                            )
                        }
                        t.bpm?.let { bpm ->
                            Text(
                                text = "$bpm BPM",
                                style = MaterialTheme.typography.labelSmall,
                                color = primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // Controls: Iniciar / Pausar + Reiniciar + Salir Modo Moto
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onToggleTrip,
                        colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(52.dp)
                            .testTag("btn_moto_toggle_trip"),
                    ) {
                        Icon(
                            imageVector = if (state.motoTripRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (state.motoTripRunning) "PAUSAR" else "INICIAR",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }

                    OutlinedButton(
                        onClick = onResetTrip,
                        border = BorderStroke(1.5.dp, primary),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("btn_moto_reset_trip"),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "REINICIAR",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                OutlinedButton(
                    onClick = onExitMotoMode,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.bright),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("btn_moto_exit_bottom"),
                ) {
                    Text(
                        text = "SALIR MODO MOTO (RESTAURAR APAGADO NORMAL)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun MotoMetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier
            .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
            .background(palette.soft.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.mid,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            fontFamily = OswaldFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            color = primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
