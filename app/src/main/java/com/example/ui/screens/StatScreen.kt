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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TwoWheeler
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
import androidx.compose.runtime.remember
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
import java.util.Locale
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
fun StatScreen(
    state: PipUiState,
    onSelectSubTab: (StatSubTab) -> Unit,
    onCycleVaultBoy: () -> Unit,
    onSelectMood: (VaultMood) -> Unit,
    onToggleAutoMood: () -> Unit,
    onOpenPpgScanner: () -> Unit,
    onAdjustSpecial: (String, Int) -> Unit,
    onTogglePerk: (String) -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onRunOptimize: () -> Unit,
    onLaunchApp: (String, String) -> Unit,
    onUnpinApp: (String) -> Unit,
    onManagePinnedApps: () -> Unit,
    onOpenNotificationCenter: () -> Unit,
    onOpenNotificationSource: (String, String) -> Unit,
    onDismissNotification: (String) -> Unit,
    onClearNotifications: () -> Unit,
    onTogglePhonePedometer: () -> Unit,
    onResetPhoneSteps: () -> Unit,
    onOpenMotoMode: () -> Unit,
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
                    onLaunchApp = onLaunchApp,
                    onUnpinApp = onUnpinApp,
                    onManagePinnedApps = onManagePinnedApps,
                    onOpenNotificationCenter = onOpenNotificationCenter,
                    onOpenNotificationSource = onOpenNotificationSource,
                    onDismissNotification = onDismissNotification,
                    onClearNotifications = onClearNotifications,
                    onOpenNotificationAccess = onOpenNotificationAccess,
                    onRunOptimize = onRunOptimize,
                    onTogglePhonePedometer = onTogglePhonePedometer,
                    onResetPhoneSteps = onResetPhoneSteps,
                    onOpenMotoMode = onOpenMotoMode,
                    onPermissionsUpdated = onPermissionsUpdated,
                )
                StatSubTab.VITALS -> StatVitalsContent(
                    state = state,
                    onOpenPpgScanner = onOpenPpgScanner,
                    onOpenNotificationAccess = onOpenNotificationAccess,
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
    onLaunchApp: (String, String) -> Unit,
    onUnpinApp: (String) -> Unit,
    onManagePinnedApps: () -> Unit,
    onOpenNotificationCenter: () -> Unit,
    onOpenNotificationSource: (String, String) -> Unit,
    onDismissNotification: (String) -> Unit,
    onClearNotifications: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onRunOptimize: () -> Unit,
    onTogglePhonePedometer: () -> Unit,
    onResetPhoneSteps: () -> Unit,
    onOpenMotoMode: () -> Unit,
    onPermissionsUpdated: () -> Unit,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val t = state.telemetry
    val pinnedApps = remember(state.installedApps) { state.installedApps.filter { it.isPinned } }
    val activityPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onPermissionsUpdated()
        if (granted && !state.settings.phonePedometerEnabled) {
            onTogglePhonePedometer()
        }
    }

    // Full live date & climatology bar
    PipPanelBox {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = state.fullDateText,
                style = MaterialTheme.typography.labelMedium,
                color = primary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .testTag("text_full_date"),
            )
            Spacer(Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Thermostat,
                    contentDescription = "Clima",
                    tint = palette.bright,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = (t.weatherTempC?.let { "${it.toInt()}°C" } ?: "--°C") + " · ${t.weatherStatus}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.bright,
                    maxLines = 1,
                )
            }
        }
    }

    // Main 3-column Pip-Boy hero row (Biometrics | Vault Boy | Stacked Watch Clock)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Left Real Telemetry: Heartrate, SpO2, Climate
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
                        text = t.bpm?.toString() ?: "--",
                        style = MaterialTheme.typography.headlineMedium,
                        color = primary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "BPM",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mid,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
                PipProgressBar(progress = ((t.bpm ?: 40) - 40) / 100f)
                Text(
                    text = "HEARTRATE",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mid,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = t.spo2?.let { "$it%" } ?: "--%",
                        style = MaterialTheme.typography.headlineMedium,
                        color = primary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "O2",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mid,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
                PipProgressBar(progress = (t.spo2 ?: 0) / 100f)
                Text(
                    text = "OXÍGENO SpO2",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mid,
                )
            }

            Column {
                Text(
                    text = t.weatherTempC?.let { String.format(Locale.US, "%.1f°C", it) } ?: "--°C",
                    style = MaterialTheme.typography.titleMedium,
                    color = primary,
                )
                Text(
                    text = "CLIMA · ${t.weatherStatus}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mid,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
                midColor = palette.mid,
                glowStrength = palette.glowStrength,
                onClick = onCycleVaultBoy,
                animationsActive = state.areAnimationsActive,
            )
            Surface(
                onClick = onCycleVaultBoy,
                color = palette.soft,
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
                            color = palette.mid,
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
                            color = palette.bright,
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
                text = state.dateText,
                style = MaterialTheme.typography.labelSmall,
                color = palette.mid,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }

    // 1. Pinned / Favorite Apps Quick Launch Bar on Home Screen
    PipPanelBox(highlighted = pinnedApps.isNotEmpty()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(Icons.Filled.PushPin, contentDescription = null, tint = primary, modifier = Modifier.size(15.dp))
                Text(
                    text = "APPS FIJADAS (${pinnedApps.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = primary,
                    fontWeight = FontWeight.Bold,
                )
            }
            Surface(
                onClick = onManagePinnedApps,
                color = palette.soft,
                contentColor = primary,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("btn_manage_pinned_apps"),
            ) {
                Text(
                    text = "+ FIJAR APPS",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        if (pinnedApps.isEmpty()) {
            Surface(
                onClick = onManagePinnedApps,
                color = Color.Black,
                contentColor = palette.mid,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_empty_pinned_apps"),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                    Text(
                        text = "TOCA PARA FIJAR TUS APPS FAVORITAS EN INICIO",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(pinnedApps, key = { it.packageName }) { app ->
                    Surface(
                        onClick = { onLaunchApp(app.packageName, app.label) },
                        color = palette.soft,
                        contentColor = primary,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, primary),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("home_pinned_${app.packageName}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "★ ${app.label.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                            IconButton(
                                onClick = { onUnpinApp(app.packageName) },
                                modifier = Modifier.testTag("home_unpin_${app.packageName}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Quitar ${app.label} de inicio",
                                    tint = palette.mid,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 2. Quick Compact Notification Center (Phone)
    PipPanelBox(highlighted = state.notifications.isNotEmpty()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Filled.Notifications, contentDescription = null, tint = primary, modifier = Modifier.size(15.dp))
                Text(
                    text = "AVISOS RÁPIDOS (${state.notifications.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = primary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (state.notifications.isNotEmpty()) {
                    Surface(
                        onClick = onClearNotifications,
                        color = palette.soft,
                        contentColor = primary,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_home_clear_notifs"),
                    ) {
                        Text(
                            text = "LIMPIAR",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                }
                Surface(
                    onClick = onOpenNotificationCenter,
                    color = palette.soft,
                    contentColor = primary,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, primary),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_home_open_notif_center"),
                ) {
                    Text(
                        text = "VER TODO",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        if (state.notifications.isEmpty()) {
            if (!state.isNotificationAccessEnabled) {
                Surface(
                    onClick = onOpenNotificationAccess,
                    color = Color.Black,
                    contentColor = primary,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("btn_home_enable_notif_bridge"),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                        Text(
                            text = "ACTIVAR LECTURA DE NOTIFICACIONES",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                Text(
                    text = "SIN NOTIFICACIONES RECIENTES DEL TELÉFONO.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mid,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                state.notifications.take(3).forEach { notif ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                            .padding(start = 8.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = notif.title.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${notif.time} · ${notif.text}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.bright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onOpenNotificationSource(notif.appPackage, notif.title) },
                                modifier = Modifier.testTag("btn_home_notif_open_${notif.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = "Abrir app origen",
                                    tint = primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            IconButton(
                                onClick = { onDismissNotification(notif.id) },
                                modifier = Modifier.testTag("btn_home_notif_dismiss_${notif.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Descartar aviso",
                                    tint = palette.mid,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 24-Mood Selector Bar (AUTO sync + 24 manual Vault Boy states)
    val moodListState = rememberLazyListState()
    LaunchedEffect(state.vaultMood) {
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
                color = palette.bright,
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = state.vaultMood.description,
            style = MaterialTheme.typography.labelSmall,
            color = palette.mid,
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
                    color = if (state.isAutoMoodEnabled) primary else palette.soft,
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
                        selected -> palette.mid.copy(alpha = 0.35f)
                        else -> palette.soft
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

    // 100% Phone Telemetry Card: Steps, Calories, Distance, Active Time & Battery + Quick Optimize
    val distKm = t.calculatedDistanceKm(state.settings.userHeightCm)
    val distanceLabel = when {
        t.phoneSteps == 0 -> "0 m"
        state.settings.useMetricUnits -> if (distKm < 1.0f) {
            "${(distKm * 1000f).toInt()} m"
        } else {
            String.format(Locale.US, "%.2f km", distKm)
        }
        else -> String.format(Locale.US, "%.2f mi", distKm * 0.621371f)
    }
    val caloriesKcalText = "${t.calculatedCaloriesKcal(state.settings.userWeightKg)}"
    val activeMinText = "${t.estimatedActiveMinutes} min"

    PipPanelBox(highlighted = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                .padding(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Filled.DirectionsWalk, contentDescription = null, tint = primary, modifier = Modifier.size(15.dp))
                    Text("PASOS HOY (TELÉFONO)", style = MaterialTheme.typography.labelSmall, color = palette.mid)
                }
                Text(
                    text = "META: ${state.settings.stepGoal} · 00:00",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mid,
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${t.phoneSteps}",
                style = MaterialTheme.typography.headlineMedium,
                color = primary,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.testTag("text_phone_steps"),
            )
            Spacer(Modifier.height(3.dp))
            PipProgressBar(progress = t.phoneSteps.toFloat() / state.settings.stepGoal.coerceAtLeast(1))
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = {
                    val enabling = !state.settings.phonePedometerEnabled
                    if (enabling && !state.hasActivityRecognitionPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        activityPermLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                    }
                    onTogglePhonePedometer()
                },
                color = if (state.settings.phonePedometerEnabled) primary else palette.soft,
                contentColor = if (state.settings.phonePedometerEnabled) Color.Black else primary,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, primary),
                modifier = Modifier
                    .weight(1.35f)
                    .height(48.dp)
                    .testTag("btn_toggle_phone_pedometer"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Filled.DirectionsWalk, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (state.settings.phonePedometerEnabled) "PODÓMETRO: ON" else "PODÓMETRO: OFF",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Surface(
                onClick = onResetPhoneSteps,
                color = palette.soft,
                contentColor = primary,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_reset_phone_steps"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "CERO PASOS",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = primary, modifier = Modifier.size(15.dp))
                Column {
                    Text("KCAL", style = MaterialTheme.typography.labelSmall, color = palette.mid)
                    Text(
                        text = caloriesKcalText,
                        style = MaterialTheme.typography.titleSmall,
                        color = primary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("text_phone_kcal"),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(Icons.Filled.Route, contentDescription = null, tint = primary, modifier = Modifier.size(15.dp))
                Column {
                    Text("DISTANCIA", style = MaterialTheme.typography.labelSmall, color = palette.mid)
                    Text(
                        text = distanceLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = primary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("text_phone_distance"),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(Icons.Filled.Timer, contentDescription = null, tint = primary, modifier = Modifier.size(15.dp))
                Column {
                    Text("ACTIVO", style = MaterialTheme.typography.labelSmall, color = palette.mid)
                    Text(
                        text = activeMinText,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.bright,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("text_phone_active_min"),
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1.25f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Filled.BatteryChargingFull, contentDescription = null, tint = primary, modifier = Modifier.size(13.dp))
                    Text(
                        text = "BAT. TELÉFONO ${t.batteryPct}%" + if (t.isCharging) " ⚡" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = primary,
                    )
                }
                Spacer(Modifier.height(3.dp))
                PipProgressBar(progress = t.batteryPct / 100f)
            }

            Button(
                onClick = onRunOptimize,
                colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                modifier = Modifier
                    .weight(0.95f)
                    .height(48.dp)
                    .testTag("btn_stat_quick_optimize"),
            ) {
                Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (state.isOptimizing) "OPTIMIZ..." else "OPTIMIZAR",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }
        }

        state.optimizationResultLabel?.let { summary ->
            Spacer(Modifier.height(4.dp))
            Text(
                text = summary,
                style = MaterialTheme.typography.labelSmall,
                color = palette.bright,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    // Quick-Launch Moto Speedometer Mode from STAT Home
    PipPanelBox {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("MODO MOTO / VELOCÍMETRO", style = MaterialTheme.typography.labelSmall, color = primary, fontWeight = FontWeight.Bold)
                Text(
                    text = "VEL: ${t.speedKmh.roundToInt()} km/h · TACÓMETRO EN VIVO",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mid,
                )
            }
            Button(
                onClick = onOpenMotoMode,
                colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("btn_open_moto_from_stat"),
            ) {
                Icon(Icons.Filled.TwoWheeler, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text("MODO MOTO", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun StatVitalsContent(
    state: PipUiState,
    onOpenPpgScanner: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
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
        if (granted) onOpenPpgScanner()
    }

    val ecgOffset: Float = if (state.areAnimationsActive) {
        val ecgTransition = rememberInfiniteTransition(label = "ecg")
        val ecgDurationMs = (60_000 / (t.bpm ?: 72).coerceIn(45, 140)).coerceAtLeast(450)
        ecgTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = ecgDurationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "ecg_offset",
        ).value
    } else {
        0f
    }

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
                Text("MONITOR CARDÍACO PPG // CÁMARA", style = MaterialTheme.typography.titleSmall, color = primary)
            }
            Text("${t.bpm?.toString() ?: "--"} BPM", style = MaterialTheme.typography.titleSmall, color = palette.bright)
        }

        Spacer(Modifier.height(8.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp)),
        ) {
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

            val path = Path()
            val samples = 120
            val midY = size.height * 0.56f
            for (i in 0..samples) {
                val xNorm = i.toFloat() / samples
                val phase = ((xNorm - ecgOffset + 1f) % 1f)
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

        val spo2Label = t.spo2?.let { "$it%" } ?: "--%"
        val lastTime = t.lastPpgTimeText?.let { " · $it" } ?: ""
        Text(
            text = "ÚLTIMA LECTURA: ${t.bpm ?: "--"} BPM · SpO2 $spo2Label$lastTime · Estimación óptica de referencia",
            style = MaterialTheme.typography.labelSmall,
            color = palette.mid,
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                if (state.hasCameraPermission) {
                    onOpenPpgScanner()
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
            Text("MEDIR BPM / SpO2 (CÁMARA + FLASH)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
        }
    }

    PipPanelBox {
        Text("TELEMETRÍA DE SENSORES EN VIVO", style = MaterialTheme.typography.titleSmall, color = primary)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "ACELERÓMETRO: X=${"%.2f".format(t.accelX)}  Y=${"%.2f".format(t.accelY)}  Z=${"%.2f".format(t.accelZ)} m/s²",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.bright,
        )
        Text(
            text = "LUZ AMBIENTAL: ${"%.1f".format(t.lightLux)} lx · CLIMA: ${t.weatherTempC?.let { "${it.toInt()}°C" } ?: "--"} (${t.weatherStatus})",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.mid,
        )
        Text(
            text = "BATERÍA TELÉFONO: ${t.batteryPct}% · ${"%.1f".format(t.batteryTempC)}°C · ${t.batteryVoltageMv} mV (${if (t.isCharging) "CARGANDO" else "DESCARGA"})",
            style = MaterialTheme.typography.bodyMedium,
            color = primary,
        )
    }

    PipPanelBox(highlighted = state.isNotificationAccessEnabled) {
        Text("SENSORES NATIVOS & NOTIFICACIONES DEL TELÉFONO", style = MaterialTheme.typography.titleSmall, color = primary)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "PODÓMETRO DIARIO: ${t.phoneSteps} pasos · ${t.calculatedCaloriesKcal(state.settings.userWeightKg)} kcal · ${"%.2f".format(t.calculatedDistanceKm(state.settings.userHeightCm))} km\n" +
                if (state.isNotificationAccessEnabled) {
                    "BARRA SUPERIOR DE AVISOS: ACTIVA (${state.activeStatusNotificationCount} activas)"
                } else {
                    "BARRA SUPERIOR DE AVISOS: DESACTIVADA (Concede permiso para ver avisos del teléfono)"
                },
            style = MaterialTheme.typography.labelSmall,
            color = palette.bright,
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onOpenNotificationAccess,
            colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("btn_notification_access"),
        ) {
            Text(
                text = if (state.isNotificationAccessEnabled) "GESTIONAR ACCESO A NOTIFICACIONES" else "ACTIVAR LECTURA DE NOTIFICACIONES",
                style = MaterialTheme.typography.labelSmall,
            )
        }

        if (!state.hasActivityRecognitionPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { activityPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION) },
                colors = ButtonDefaults.buttonColors(containerColor = palette.soft, contentColor = primary),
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
                        color = palette.mid,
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
                        color = palette.mid,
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
