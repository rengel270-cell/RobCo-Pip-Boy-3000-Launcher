package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PerkItem
import com.example.data.PipUiState
import com.example.data.SpecialAttr
import com.example.data.StatSubTab
import com.example.data.VaultMood
import com.example.ui.components.PipPanelBox
import com.example.ui.components.PipProgressBar
import com.example.ui.components.PipSubTabRow
import com.example.ui.components.VaultBoyCanvas
import com.example.ui.theme.LocalPipPalette
import com.example.ui.theme.OswaldFamily
import kotlin.math.exp
import kotlin.math.pow

@Composable
fun StatScreen(
    state: PipUiState,
    onSelectSubTab: (StatSubTab) -> Unit,
    onCycleVaultBoy: () -> Unit,
    onSelectMood: (VaultMood) -> Unit,
    onToggleAutoMood: () -> Unit,
    onApplyStimpak: () -> Unit,
    onApplyRadAway: () -> Unit,
    onHydrate: () -> Unit,
    onStartPulseMeasure: (Boolean) -> Unit,
    onAdjustSpecial: (String, Int) -> Unit,
    onTogglePerk: (String) -> Unit,
    onOpenDeefitBridge: () -> Unit,
    onOpenDeefitApp: () -> Unit,
    onPermissionsUpdated: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        PipSubTabRow(
            items = StatSubTab.entries,
            selectedItem = state.statSubTab,
            labelProvider = { it.label },
            onSelect = onSelectSubTab,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (state.statSubTab) {
                StatSubTab.STATUS -> StatStatusContent(
                    state = state,
                    onCycleVaultBoy = onCycleVaultBoy,
                    onSelectMood = onSelectMood,
                    onToggleAutoMood = onToggleAutoMood,
                    onApplyStimpak = onApplyStimpak,
                    onApplyRadAway = onApplyRadAway,
                    onHydrate = onHydrate,
                )
                StatSubTab.VITALS -> StatVitalsContent(
                    state = state,
                    onStartPulseMeasure = onStartPulseMeasure,
                    onOpenDeefitBridge = onOpenDeefitBridge,
                    onOpenDeefitApp = onOpenDeefitApp,
                    onPermissionsUpdated = onPermissionsUpdated,
                )
                StatSubTab.SPECIAL -> StatSpecialContent(
                    attrs = state.specialAttrs,
                    onAdjust = onAdjustSpecial,
                )
                StatSubTab.PERKS -> StatPerksContent(
                    perks = state.perks,
                    onToggle = onTogglePerk,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun StatStatusContent(
    state: PipUiState,
    onCycleVaultBoy: () -> Unit,
    onSelectMood: (VaultMood) -> Unit,
    onToggleAutoMood: () -> Unit,
    onApplyStimpak: () -> Unit,
    onApplyRadAway: () -> Unit,
    onHydrate: () -> Unit,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val t = state.telemetry

    // Main 3-column Pip-Boy hero row (Biometrics | Vault Boy | Stacked Watch Clock)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Left Telemetry
        Column(
            modifier = Modifier.weight(1.05f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "${t.bpm}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = primary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "BPM",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.preset.mid,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
                PipProgressBar(progress = (t.bpm - 40) / 100f)
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "${t.spo2}%",
                        style = MaterialTheme.typography.headlineMedium,
                        color = primary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "SpO2",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.preset.mid,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
                PipProgressBar(progress = t.spo2 / 100f)
            }

            Column {
                Text(
                    text = "${t.systolic}/${t.diastolic}",
                    style = MaterialTheme.typography.titleMedium,
                    color = primary,
                )
                Text(
                    text = "PRESIÓN mmHg",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.preset.mid,
                )
            }
        }

        // Center Vault Boy
        Column(
            modifier = Modifier.weight(1.1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            VaultBoyCanvas(
                mood = state.vaultMood,
                phosphorColor = primary,
                midColor = palette.preset.mid,
                glowStrength = palette.glowStrength,
                onClick = onCycleVaultBoy,
            )
            Surface(
                onClick = onCycleVaultBoy,
                color = palette.preset.soft,
                contentColor = primary,
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("btn_vb_anim"),
            ) {
                Text(
                    text = (if (state.isAutoMoodEnabled) "AUTO: " else "MANUAL: ") + state.vaultMood.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Right Stacked Watch Clock (HORA vertical + HH / MM)
        Column(
            modifier = Modifier.weight(0.95f),
            horizontalAlignment = Alignment.End,
        ) {
            Row(
                modifier = Modifier
                    .border(2.dp, primary, RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    listOf("H", "O", "R", "A").forEach { letter ->
                        Text(
                            text = letter,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.preset.mid,
                            lineHeight = 11.sp,
                        )
                    }
                }
                Column(
                    modifier = Modifier.width(IntrinsicSize.Min),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = state.hoursText,
                        fontFamily = OswaldFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 42.sp,
                        lineHeight = 42.sp,
                        color = primary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(1.5.dp)
                                .border(1.dp, MaterialTheme.colorScheme.outline),
                        )
                        Text(
                            text = state.amPmText,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.preset.bright,
                            fontSize = 9.sp,
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(1.5.dp)
                                .border(1.dp, MaterialTheme.colorScheme.outline),
                        )
                    }
                    Text(
                        text = state.minutesText,
                        fontFamily = OswaldFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 42.sp,
                        lineHeight = 42.sp,
                        color = primary,
                    )
                }
            }
            Text(
                text = "${state.dateText} · :${state.secondsText}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.preset.mid,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }

    // 24-Mood Selector Bar (AUTO sync + 24 manual Vault Boy states)
    val moodListState = rememberLazyListState()
    LaunchedEffect(state.vaultMood) {
        // item 0 is AUTO chip; moods start at index 1
        moodListState.animateScrollToItem(index = (state.vaultMood.ordinal + 1).coerceAtLeast(0))
    }

    PipPanelBox {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "ÁNIMO VAULT-TEC (24) // ${state.vaultMood.label}",
                style = MaterialTheme.typography.labelSmall,
                color = primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (state.isAutoMoodEnabled) "SYNC VIVO" else "MANUAL",
                style = MaterialTheme.typography.labelSmall,
                color = palette.preset.bright,
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = state.vaultMood.description,
            style = MaterialTheme.typography.labelSmall,
            color = palette.preset.mid,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        LazyRow(
            state = moodListState,
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item(key = "auto_mood_chip") {
                Surface(
                    onClick = onToggleAutoMood,
                    color = if (state.isAutoMoodEnabled) primary else palette.preset.soft,
                    contentColor = if (state.isAutoMoodEnabled) Color.Black else primary,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, primary),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("chip_mood_auto"),
                ) {
                    Text(
                        text = if (state.isAutoMoodEnabled) "AUTO ✓" else "AUTO",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    )
                }
            }
            items(VaultMood.entries, key = { it.name }) { mood ->
                val selected = state.vaultMood == mood
                Surface(
                    onClick = { onSelectMood(mood) },
                    color = when {
                        selected && !state.isAutoMoodEnabled -> primary
                        selected -> palette.preset.mid.copy(alpha = 0.35f)
                        else -> palette.preset.soft
                    },
                    contentColor = if (selected && !state.isAutoMoodEnabled) Color.Black else primary,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) primary else MaterialTheme.colorScheme.outline,
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("chip_mood_${mood.name.lowercase()}"),
                ) {
                    Text(
                        text = mood.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        maxLines = 1,
                    )
                }
            }
        }
    }

    // Steps, Distance, Calories & Vitality Bars
    val distanceKm = t.steps * 0.00076
    val distanceLabel = if (state.settings.useMetricUnits) {
        "${"%.2f".format(distanceKm)} km"
    } else {
        "${"%.2f".format(distanceKm * 0.621371)} mi"
    }
    val caloriesKcal = (t.steps * 0.04).toInt()

    PipPanelBox {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "PASOS: ${t.steps} / ${state.settings.stepGoal}",
                style = MaterialTheme.typography.labelMedium,
                color = primary,
            )
            Text(
                text = "$distanceLabel · $caloriesKcal kcal",
                style = MaterialTheme.typography.labelSmall,
                color = palette.preset.bright,
            )
        }
        Spacer(Modifier.height(4.dp))
        PipProgressBar(progress = t.steps.toFloat() / state.settings.stepGoal.coerceAtLeast(1), heightDp = 10)

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("HP ${t.hp}/100", style = MaterialTheme.typography.labelSmall, color = primary)
                PipProgressBar(progress = t.hp / 100f)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("RAD ${t.rads}%", style = MaterialTheme.typography.labelSmall, color = palette.preset.mid)
                PipProgressBar(progress = t.rads / 100f)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("H2O ${t.hydration}%", style = MaterialTheme.typography.labelSmall, color = primary)
                PipProgressBar(progress = t.hydration / 100f)
            }
        }
    }

    // Quick Aid Actions
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            onClick = onApplyStimpak,
            color = palette.preset.soft,
            contentColor = primary,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, primary),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("btn_stimpak"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Filled.LocalHospital, contentDescription = "Stimpak", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("STIMPAK", style = MaterialTheme.typography.labelSmall)
            }
        }

        Surface(
            onClick = onApplyRadAway,
            color = palette.preset.soft,
            contentColor = primary,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("btn_radaway"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Filled.Shield, contentDescription = "RadAway", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("RADAWAY", style = MaterialTheme.typography.labelSmall)
            }
        }

        Surface(
            onClick = onHydrate,
            color = palette.preset.soft,
            contentColor = primary,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("btn_hydrate"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Filled.WaterDrop, contentDescription = "Hidratar", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("AGUA", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun StatVitalsContent(
    state: PipUiState,
    onStartPulseMeasure: (Boolean) -> Unit,
    onOpenDeefitBridge: () -> Unit,
    onOpenDeefitApp: () -> Unit,
    onPermissionsUpdated: () -> Unit,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val t = state.telemetry

    val activityPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        onPermissionsUpdated()
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onPermissionsUpdated()
        onStartPulseMeasure(granted)
    }

    val ecgTransition = rememberInfiniteTransition(label = "ecg")
    val ecgOffset by ecgTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (60_000 / t.bpm.coerceIn(45, 140)).coerceAtLeast(450), easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ecg_offset",
    )

    PipPanelBox(highlighted = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Filled.Favorite, contentDescription = "Monitor ECG", modifier = Modifier.size(18.dp))
                Text("MONITOR CARDÍACO ECG // PPG", style = MaterialTheme.typography.titleSmall, color = primary)
            }
            Text("${t.bpm} BPM", style = MaterialTheme.typography.titleSmall, color = palette.preset.bright)
        }

        Spacer(Modifier.height(8.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp)),
        ) {
            // Grid
            val cols = 8
            val rows = 4
            for (c in 1 until cols) {
                val x = size.width * c / cols
                drawLine(primary.copy(alpha = 0.14f), Offset(x, 0f), Offset(x, size.height), 1f)
            }
            for (r in 1 until rows) {
                val y = size.height * r / rows
                drawLine(primary.copy(alpha = 0.14f), Offset(0f, y), Offset(size.width, y), 1f)
            }

            // ECG QRS waveform
            val path = Path()
            val samples = 120
            val midY = size.height * 0.56f
            for (i in 0..samples) {
                val xNorm = i.toFloat() / samples
                val phase = ((xNorm - ecgOffset + 1f) % 1f)
                // Synthetic P-QRS-T complex
                val pWave = 0.10f * exp(-((phase - 0.15f) / 0.03f).pow(2))
                val qWave = -0.14f * exp(-((phase - 0.25f) / 0.012f).pow(2))
                val rWave = 0.72f * exp(-((phase - 0.28f) / 0.014f).pow(2))
                val sWave = -0.24f * exp(-((phase - 0.31f) / 0.014f).pow(2))
                val tWave = 0.18f * exp(-((phase - 0.48f) / 0.045f).pow(2))
                val amp = pWave + qWave + rWave + sWave + tWave
                val y = midY - amp * (size.height * 0.55f)
                val x = xNorm * size.width
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = primary, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
        }

        Spacer(Modifier.height(10.dp))

        if (state.isPpgMeasuring) {
            Text(
                text = "ESCANEANDO (${state.ppgSourceLabel})... ${(state.ppgProgress * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = palette.preset.bright,
            )
            Spacer(Modifier.height(4.dp))
            PipProgressBar(progress = state.ppgProgress, heightDp = 10)
        } else {
            Text(
                text = "ÚLTIMA FUENTE: ${state.ppgSourceLabel} · PRESIÓN EST.: ${t.systolic}/${t.diastolic} mmHg",
                style = MaterialTheme.typography.labelSmall,
                color = palette.preset.mid,
            )
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = {
                    if (state.hasCameraPermission) {
                        onStartPulseMeasure(true)
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_measure_pulse_camera"),
            ) {
                Icon(Icons.Filled.Sensors, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("ESCANEO ÓPTICO (CÁMARA + FLASH)", style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = { onStartPulseMeasure(false) },
                colors = ButtonDefaults.buttonColors(containerColor = palette.preset.soft, contentColor = primary),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_measure_pulse"),
            ) {
                Text("LECTURA RÁPIDA SENSORIAL", style = MaterialTheme.typography.labelSmall)
            }
        }
    }

    PipPanelBox {
        Text("TELEMETRÍA DE SENSORES EN VIVO", style = MaterialTheme.typography.titleSmall, color = primary)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "ACELERÓMETRO: X=${"%.2f".format(t.accelX)}  Y=${"%.2f".format(t.accelY)}  Z=${"%.2f".format(t.accelZ)} m/s²",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.preset.bright,
        )
        Text(
            text = "LUZ AMBIENTAL: ${"%.1f".format(t.lightLux)} lx",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.preset.mid,
        )
        Text(
            text = "BATERÍA: ${t.batteryPct}% · ${"%.1f".format(t.batteryTempC)}°C · ${t.batteryVoltageMv} mV (${if (t.isCharging) "CARGANDO" else "DESCARGA"})",
            style = MaterialTheme.typography.bodyMedium,
            color = primary,
        )
    }

    PipPanelBox(highlighted = state.isDeefitBridgeEnabled) {
        Text("PUENTE DEEFIT PRO / QIFIT & PODÓMETRO", style = MaterialTheme.typography.titleSmall, color = primary)
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (state.isDeefitBridgeEnabled) {
                "BRIDGE: ACTIVO · NOTIF: ${state.hudNotificationCount}" + (state.deefitLastSyncTime?.let { " · $it" } ?: "")
            } else {
                "BRIDGE: INACTIVO (Concede acceso a notificaciones para leer Deefit Pro / QiFit)"
            },
            style = MaterialTheme.typography.labelSmall,
            color = palette.preset.bright,
        )
        Text(
            text = "MSG: ${state.deefitLastMessage} · PASOS: ${state.watchStepsText} · BPM: ${state.watchHeartRateText}",
            style = MaterialTheme.typography.labelSmall,
            color = palette.preset.mid,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Button(
                onClick = onOpenDeefitBridge,
                colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_deefit_bridge"),
            ) {
                Text(
                    text = if (state.isDeefitBridgeEnabled) "ACCESO NOTIF." else "ACTIVAR PUENTE",
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            Button(
                onClick = onOpenDeefitApp,
                colors = ButtonDefaults.buttonColors(containerColor = palette.preset.soft, contentColor = primary),
                border = BorderStroke(1.dp, primary),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_open_deefit_app"),
            ) {
                Text("ABRIR DEEFIT PRO", style = MaterialTheme.typography.labelSmall)
            }
        }

        if (!state.hasActivityRecognitionPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { activityPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION) },
                colors = ButtonDefaults.buttonColors(containerColor = palette.preset.soft, contentColor = primary),
                border = BorderStroke(1.dp, primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_grant_activity"),
            ) {
                Text("ACTIVAR SENSOR FÍSICO DE PASOS", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun StatSpecialContent(
    attrs: List<SpecialAttr>,
    onAdjust: (String, Int) -> Unit,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary

    attrs.forEach { attr ->
        PipPanelBox {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "[${attr.code}] ${attr.name.uppercase()}",
                        style = MaterialTheme.typography.titleSmall,
                        color = primary,
                    )
                    Text(
                        text = attr.description,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.preset.mid,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onAdjust(attr.code, -1) },
                        modifier = Modifier.testTag("btn_special_minus_${attr.code}"),
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Reducir ${attr.name}", modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = "${attr.value}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = primary,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    IconButton(
                        onClick = { onAdjust(attr.code, 1) },
                        modifier = Modifier.testTag("btn_special_plus_${attr.code}"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Aumentar ${attr.name}", modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            PipProgressBar(progress = attr.value / 10f)
        }
    }
}

@Composable
private fun StatPerksContent(
    perks: List<PerkItem>,
    onToggle: (String) -> Unit,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary

    perks.forEach { perk ->
        PipPanelBox(highlighted = perk.active) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = perk.name.uppercase(),
                            style = MaterialTheme.typography.titleSmall,
                            color = primary,
                        )
                        Spacer(Modifier.width(6.dp))
                        repeat(perk.maxRank) { idx ->
                            Icon(
                                imageVector = if (idx < perk.rank) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = null,
                                tint = primary,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = perk.summary,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.preset.mid,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = perk.active,
                    onCheckedChange = { onToggle(perk.id) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = primary,
                        uncheckedThumbColor = primary,
                        uncheckedTrackColor = Color.Black,
                        uncheckedBorderColor = primary,
                    ),
                    modifier = Modifier.testTag("switch_perk_${perk.id}"),
                )
            }
        }
    }
}
