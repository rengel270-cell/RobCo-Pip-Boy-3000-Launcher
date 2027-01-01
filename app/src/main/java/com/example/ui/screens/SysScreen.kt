package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PipUiState
import com.example.ui.components.PipPanelBox
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.LocalPipPalette
import com.example.ui.theme.PhosphorPreset

@Composable
fun SysScreen(
    state: PipUiState,
    onSelectPreset: (PhosphorPreset) -> Unit,
    onScanlineChange: (Float) -> Unit,
    onGlowChange: (Float) -> Unit,
    onFontScaleChange: (Float) -> Unit,
    onToggle24H: () -> Unit,
    onToggleMetricUnits: () -> Unit,
    onToggleFlicker: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleNightMode: () -> Unit,
    onToggleAmoledSleepGuard: () -> Unit,
    onToggleFullscreenImmersive: () -> Unit,
    onToggleAutoOptimize: () -> Unit,
    onWeightChange: (Float) -> Unit,
    onHeightChange: (Float) -> Unit,
    onRunOptimize: () -> Unit,
    onOpenHomeLauncherSettings: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onFactoryReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val s = state.settings

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Phone Optimization Module (Manual + Automatic)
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
                    Icon(Icons.Filled.CleaningServices, contentDescription = null, tint = primary, modifier = Modifier.size(18.dp))
                    Text("OPTIMIZACIÓN DEL TELÉFONO", style = MaterialTheme.typography.titleSmall, color = primary)
                }
                state.lastOptimizationTime?.let {
                    Text("ÚLT: $it", style = MaterialTheme.typography.labelSmall, color = palette.bright)
                }
            }
            Spacer(Modifier.height(8.dp))

            Button(
                onClick = onRunOptimize,
                enabled = !state.isOptimizing,
                colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_sys_optimize"),
            ) {
                Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (state.isOptimizing) "OPTIMIZANDO MEMORIA Y CACHÉ..." else "[ ⚡ OPTIMIZAR ]",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            if (state.optimizationScanLines.isNotEmpty() || state.optimizationResultLabel != null) {
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                        .background(AmoledBlack, RoundedCornerShape(6.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    state.optimizationScanLines.forEach { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.bright,
                        )
                    }
                    if (state.optimizationScanLines.isEmpty()) {
                        state.optimizationResultLabel?.let { res ->
                            Text(
                                text = "> $res",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.bright,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            ToggleRow(
                label = "OPTIMIZACIÓN AUTOMÁTICA (PANTALLA OFF / <20% BAT)",
                checked = s.autoOptimizeEnabled,
                onCheckedChange = onToggleAutoOptimize,
                tag = "switch_auto_optimize",
            )
            if (state.lowPowerFxDisabled) {
                Text(
                    text = "MODO ULTRA-AHORRO ACTIVO: Animaciones CRT/Radar pausadas por batería o ahorro de energía.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mid,
                )
            }
        }

        PipPanelBox(highlighted = true) {
            Text("PALETA DE FÓSFORO AMOLED", style = MaterialTheme.typography.titleSmall, color = primary)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PhosphorPreset.entries.forEach { preset ->
                    val selected = preset == s.preset
                    Surface(
                        onClick = { onSelectPreset(preset) },
                        color = if (selected) preset.soft else AmoledBlack,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (selected) preset.primary else MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("preset_${preset.id.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(preset.primary)
                                        .border(1.dp, Color.Black, CircleShape),
                                )
                                Text(
                                    text = preset.label.uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = preset.primary,
                                )
                            }
                            Text(
                                text = if (selected) "[ACTIVO]" else preset.hexLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = preset.bright,
                            )
                        }
                    }
                }
            }
        }

        PipPanelBox {
            Text("CALIBRACIÓN VISUAL CRT", style = MaterialTheme.typography.titleSmall, color = primary)
            Spacer(Modifier.height(8.dp))

            SliderRow(
                label = "LÍNEAS SCANLINE",
                valueText = "${(s.scanlineOpacity * 100).toInt()}%",
                value = s.scanlineOpacity,
                range = 0f..1f,
                onValueChange = onScanlineChange,
                tag = "slider_scanlines",
            )
            SliderRow(
                label = "BRILLO DE FÓSFORO",
                valueText = "${(s.glowStrength * 100).toInt()}%",
                value = s.glowStrength,
                range = 0f..1.5f,
                onValueChange = onGlowChange,
                tag = "slider_glow",
            )
            SliderRow(
                label = "ESCALA DE FUENTE",
                valueText = "${"%.2f".format(s.fontScale)}x",
                value = s.fontScale,
                range = 0.85f..1.25f,
                onValueChange = onFontScaleChange,
                tag = "slider_font_scale",
            )
        }

        PipPanelBox {
            Text("PREFERENCIAS DE TERMINAL", style = MaterialTheme.typography.titleSmall, color = primary)
            Spacer(Modifier.height(6.dp))
            ToggleRow(
                label = "PANTALLA COMPLETA (OCULTAR BARRA SUPERIOR)",
                checked = s.fullscreenImmersiveEnabled,
                onCheckedChange = onToggleFullscreenImmersive,
                tag = "switch_fullscreen_immersive",
            )
            ToggleRow("MODO NOCTURNO (ATENUAR VERDE)", s.nightModeEnabled, onToggleNightMode, "switch_night_mode")
            ToggleRow("EVITAR PANTALLA ENCENDIDA", s.amoledSleepGuardEnabled, onToggleAmoledSleepGuard, "switch_amoled_sleep")
            ToggleRow("RELOJ FORMATO 24H", s.use24HourClock, onToggle24H, "switch_24h")
            ToggleRow(
                label = if (s.useMetricUnits) "UNIDADES: MÉTRICAS (KM)" else "UNIDADES: IMPERIALES (MI)",
                checked = s.useMetricUnits,
                onCheckedChange = onToggleMetricUnits,
                tag = "switch_metric_units",
            )
            ToggleRow("PARPADEO CRT (FLICKER)", s.crtFlickerEnabled, onToggleFlicker, "switch_flicker")
            ToggleRow("VIBRACIÓN HÁPTICA", s.hapticsEnabled, onToggleHaptics, "switch_haptics")
        }

        PipPanelBox {
            Text("CALIBRACIÓN CORPORAL (KCAL Y ZANCADA)", style = MaterialTheme.typography.titleSmall, color = primary)
            Spacer(Modifier.height(8.dp))
            SliderRow(
                label = "PESO CORPORAL",
                valueText = "${s.userWeightKg.toInt()} kg",
                value = s.userWeightKg,
                range = 35f..160f,
                onValueChange = onWeightChange,
                tag = "slider_user_weight",
            )
            SliderRow(
                label = "ESTATURA",
                valueText = "${s.userHeightCm.toInt()} cm",
                value = s.userHeightCm,
                range = 130f..215f,
                onValueChange = onHeightChange,
                tag = "slider_user_height",
            )
        }

        PipPanelBox {
            Text("INTEGRACIÓN ANDROID & NOTIFICACIONES", style = MaterialTheme.typography.titleSmall, color = primary)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onOpenHomeLauncherSettings,
                border = BorderStroke(1.dp, primary),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_set_home_launcher"),
            ) {
                Text("ESTABLECER COMO LAUNCHER DE INICIO", style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = onOpenNotificationAccess,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_sys_notif_access"),
            ) {
                Text(
                    text = if (state.isNotificationAccessEnabled) "ACCESO A NOTIFICACIONES: ACTIVO" else "ACTIVAR ACCESO A NOTIFICACIONES",
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }

        OutlinedButton(
            onClick = onFactoryReset,
            border = BorderStroke(1.dp, primary),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("btn_factory_reset"),
        ) {
            Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("RESTAURAR FÁBRICA ROBCO", style = MaterialTheme.typography.labelMedium)
        }

        Text(
            text = "ROBCO INDUSTRIES UNIFIED OPERATING SYSTEM // PIP-OS v3.00",
            style = MaterialTheme.typography.labelSmall,
            color = palette.mid,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    tag: String,
) {
    val primary = MaterialTheme.colorScheme.primary
    val palette = LocalPipPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.bright)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = primary)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = primary,
                activeTrackColor = primary,
                inactiveTrackColor = MaterialTheme.colorScheme.outline,
            ),
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: () -> Unit,
    tag: String,
) {
    val primary = MaterialTheme.colorScheme.primary
    val palette = LocalPipPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.bright,
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
        )
        Switch(
            checked = checked,
            onCheckedChange = { onCheckedChange() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = primary,
                uncheckedThumbColor = primary,
                uncheckedTrackColor = Color.Black,
                uncheckedBorderColor = primary,
            ),
            modifier = Modifier.testTag(tag),
        )
    }
}
