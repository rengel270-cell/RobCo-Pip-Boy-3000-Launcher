package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.ActiveStatusNotification
import com.example.InterceptedNotification
import com.example.R
import com.example.data.GalleryItem
import com.example.data.MainTab
import com.example.data.PipUiState
import com.example.system.TerminalNetworkType
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.LocalPipPalette

@Composable
fun PipTerminalStatusBar(
    timeCompact: String,
    activeNotifications: List<ActiveStatusNotification>,
    totalNotificationCount: Int,
    isNotificationAccessEnabled: Boolean,
    isBluetoothEnabled: Boolean,
    networkType: TerminalNetworkType,
    batteryPct: Int,
    isCharging: Boolean,
    onClickNotification: (ActiveStatusNotification) -> Unit,
    onClickNotificationZone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val maxVisibleIcons = 5
    val visibleIcons = remember(activeNotifications) {
        activeNotifications.take(maxVisibleIcons)
    }
    val effectiveTotal = totalNotificationCount.coerceAtLeast(activeNotifications.size)
    val overflowCount = (effectiveTotal - visibleIcons.size).coerceAtLeast(0)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(AmoledBlack)
            .testTag("pip_terminal_status_bar"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // LEFT: Compact clock + active notification monochrome phosphor icons
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = timeCompact,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = primary,
                    maxLines = 1,
                    modifier = Modifier.testTag("status_bar_clock"),
                )

                Text(
                    text = "|",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.outline,
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .widthIn(min = 48.dp)
                        .clickable { onClickNotificationZone() }
                        .testTag("status_bar_notifications_zone"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (visibleIcons.isEmpty()) {
                        if (!isNotificationAccessEnabled) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsOff,
                                contentDescription = "Acceso a avisos desactivado",
                                tint = palette.mid,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    } else {
                        visibleIcons.forEach { notif ->
                            val imgBitmap = remember(notif.key, notif.iconBitmap) {
                                notif.iconBitmap?.asImageBitmap()
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .clickable { onClickNotification(notif) }
                                    .padding(horizontal = 2.dp)
                                    .testTag("status_bar_notif_icon_${notif.appPackage}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (imgBitmap != null) {
                                    Image(
                                        bitmap = imgBitmap,
                                        contentDescription = notif.title,
                                        colorFilter = ColorFilter.tint(primary),
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(14.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = fallbackIconForPackage(notif.appPackage),
                                        contentDescription = notif.title,
                                        tint = primary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }

                        if (overflowCount > 0) {
                            Text(
                                text = "+$overflowCount",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = primary,
                                maxLines = 1,
                                modifier = Modifier.testTag("status_bar_notif_overflow"),
                            )
                        }
                    }
                }
            }

            // RIGHT: Bluetooth (if on) + Wi-Fi / Mobile (4G/5G) + Segmented Battery + %
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.padding(start = 6.dp),
            ) {
                if (isBluetoothEnabled) {
                    Icon(
                        imageVector = Icons.Filled.Bluetooth,
                        contentDescription = "Bluetooth encendido",
                        tint = primary,
                        modifier = Modifier
                            .size(13.dp)
                            .testTag("status_bar_bluetooth"),
                    )
                }

                when (networkType) {
                    TerminalNetworkType.WIFI -> {
                        Icon(
                            imageVector = Icons.Filled.Wifi,
                            contentDescription = "Wi-Fi activo",
                            tint = primary,
                            modifier = Modifier
                                .size(13.dp)
                                .testTag("status_bar_wifi"),
                        )
                    }
                    TerminalNetworkType.MOBILE_5G,
                    TerminalNetworkType.MOBILE_4G,
                    TerminalNetworkType.MOBILE_3G -> {
                        val badge = when (networkType) {
                            TerminalNetworkType.MOBILE_5G -> "5G"
                            TerminalNetworkType.MOBILE_3G -> "3G"
                            else -> "4G"
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(1.dp),
                            modifier = Modifier.testTag("status_bar_mobile_data"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SignalCellularAlt,
                                contentDescription = "Datos móviles $badge",
                                tint = primary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = badge,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = primary,
                                maxLines = 1,
                            )
                        }
                    }
                    TerminalNetworkType.ETHERNET -> {
                        Text(
                            text = "ETH",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primary,
                            maxLines = 1,
                        )
                    }
                    TerminalNetworkType.NONE -> {
                        Icon(
                            imageVector = Icons.Filled.WifiOff,
                            contentDescription = "Sin conexión de red",
                            tint = palette.mid,
                            modifier = Modifier
                                .size(13.dp)
                                .testTag("status_bar_offline"),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.testTag("status_bar_battery"),
                ) {
                    SegmentedTerminalBattery(
                        batteryPct = batteryPct,
                        primary = primary,
                        dim = primary.copy(alpha = 0.22f),
                    )
                    if (isCharging) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = "Cargando batería",
                            tint = primary,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                    Text(
                        text = "${batteryPct.coerceIn(0, 100)}%",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = primary,
                        maxLines = 1,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(primary.copy(alpha = 0.78f)),
        )
    }
}

@Composable
private fun SegmentedTerminalBattery(
    batteryPct: Int,
    primary: Color,
    dim: Color,
) {
    val pct = batteryPct.coerceIn(0, 100)
    val totalSegments = 5
    val litSegments = when {
        pct <= 0 -> 0
        pct <= 15 -> 1
        else -> ((pct + 19) / 20).coerceIn(1, totalSegments)
    }

    Canvas(
        modifier = Modifier.size(width = 24.dp, height = 11.dp),
    ) {
        val nubW = 2.dp.toPx()
        val bodyW = size.width - nubW - 1.dp.toPx()
        val bodyH = size.height

        drawRect(
            color = primary,
            topLeft = Offset.Zero,
            size = Size(bodyW, bodyH),
            style = Stroke(width = 1.dp.toPx()),
        )

        val nubH = bodyH * 0.48f
        drawRect(
            color = primary,
            topLeft = Offset(bodyW + 0.5.dp.toPx(), (bodyH - nubH) / 2f),
            size = Size(nubW, nubH),
        )

        val pad = 2.dp.toPx()
        val gap = 1.dp.toPx()
        val innerW = (bodyW - pad * 2f - gap * (totalSegments - 1)).coerceAtLeast(1f)
        val segW = innerW / totalSegments
        val segH = (bodyH - pad * 2f).coerceAtLeast(1f)

        for (i in 0 until totalSegments) {
            val left = pad + i * (segW + gap)
            drawRect(
                color = if (i < litSegments) primary else dim,
                topLeft = Offset(left, pad),
                size = Size(segW, segH),
            )
        }
    }
}

private fun fallbackIconForPackage(pkg: String): ImageVector {
    val p = pkg.lowercase()
    return when {
        p.contains("whatsapp") || p.contains("telegram") || p.contains("messaging") || p.contains("mms") || p.contains("sms") ->
            Icons.AutoMirrored.Filled.Message
        p.contains("gmail") || p.contains("mail") || p.contains("outlook") ->
            Icons.Filled.Email
        p.contains("dialer") || p.contains("telecom") || p.contains("phone") ->
            Icons.Filled.Phone
        p.contains("music") || p.contains("spotify") || p.contains("youtube") ->
            Icons.Filled.MusicNote
        else -> Icons.Filled.Notifications
    }
}

@Composable
fun PipHeaderBar(
    batteryTempC: Float,
    batteryPct: Int,
    notificationCount: Int,
    isTorchOn: Boolean,
    isNightMode: Boolean,
    isOptimizing: Boolean = false,
    onToggleTorch: () -> Unit,
    onToggleNightMode: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOptimizePhone: () -> Unit = {},
    weatherTempC: Float? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val dim = MaterialTheme.colorScheme.outline
    val displayTemp = (weatherTempC ?: batteryTempC).toInt()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(primary),
            )
            Text(
                text = stringResource(R.string.header_brand),
                style = MaterialTheme.typography.labelSmall,
                color = primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "${displayTemp}°C·$batteryPct%",
                style = MaterialTheme.typography.labelSmall,
                color = palette.bright,
                maxLines = 1,
            )

            Surface(
                onClick = onOpenNotifications,
                color = if (notificationCount > 0) palette.soft else Color.Transparent,
                contentColor = primary,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, if (notificationCount > 0) primary else dim),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("btn_header_notifications"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Notifications,
                        contentDescription = "Centro de notificaciones",
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "$notificationCount",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }

            Surface(
                onClick = onOptimizePhone,
                color = if (isOptimizing) primary else palette.soft,
                contentColor = if (isOptimizing) Color.Black else primary,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, if (isOptimizing) primary else dim),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("btn_header_optimize"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.CleaningServices,
                        contentDescription = "Optimizar teléfono",
                        modifier = Modifier.size(13.dp),
                    )
                }
            }

            Surface(
                onClick = onToggleNightMode,
                color = if (isNightMode) primary else palette.soft,
                contentColor = if (isNightMode) Color.Black else primary,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, if (isNightMode) primary else dim),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("btn_header_night_mode"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DarkMode,
                        contentDescription = "Modo nocturno AMOLED",
                        modifier = Modifier.size(13.dp),
                    )
                }
            }

            Surface(
                onClick = onToggleTorch,
                color = if (isTorchOn) primary else palette.soft,
                contentColor = if (isTorchOn) Color.Black else primary,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, if (isTorchOn) primary else dim),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("btn_header_torch"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = "Linterna rápida",
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = stringResource(R.string.btn_quick_flash),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }
}

@Composable
fun PipMainNavTabs(
    activeTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val dim = MaterialTheme.colorScheme.outline

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        MainTab.entries.forEach { tab ->
            val selected = tab == activeTab
            val textColor by animateColorAsState(
                targetValue = if (selected) primary else palette.mid,
                animationSpec = tween(180),
                label = "tab_color",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                    .background(if (selected) palette.soft else Color.Transparent)
                    .clickable { onSelectTab(tab) }
                    .testTag("tab_${tab.name.lowercase()}"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = tab.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = textColor,
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(if (selected) 2.5.dp else 1.dp)
                        .background(if (selected) primary else dim),
                )
            }
        }
    }
}

@Composable
fun PipStatusBanner(
    text: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPipPalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(palette.soft)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("status_banner"),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = palette.bright,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun <T> PipSubTabRow(
    items: List<T>,
    selectedItem: T,
    labelProvider: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary

    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(vertical = 2.dp),
    ) {
        items(items) { item ->
            val selected = item == selectedItem
            Surface(
                onClick = { onSelect(item) },
                color = if (selected) palette.soft else Color.Transparent,
                contentColor = if (selected) primary else palette.mid,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, if (selected) primary else Color.Transparent),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("subtab_${labelProvider(item).lowercase()}"),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = labelProvider(item),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
fun PipPanelBox(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalPipPalette.current
    val border = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (highlighted) palette.soft else AmoledBlack)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .padding(10.dp),
        content = content,
    )
}

@Composable
fun PipProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    heightDp: Int = 8,
) {
    val primary = MaterialTheme.colorScheme.primary
    val dim = MaterialTheme.colorScheme.outline
    val clamped = progress.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .border(1.dp, dim, RoundedCornerShape(2.dp))
            .padding(1.5.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(clamped)
                .background(primary, RoundedCornerShape(1.dp)),
        )
    }
}

@Composable
fun PipNotificationCenterDialog(
    notifications: List<InterceptedNotification>,
    isNotificationAccessEnabled: Boolean,
    onOpenSourceApp: (String, String) -> Unit,
    onDismissNotification: (String) -> Unit,
    onClearAll: () -> Unit,
    onOpenBridgeSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.88f))
                .padding(14.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black)
                    .border(2.dp, primary, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.Notifications, contentDescription = null, tint = primary, modifier = Modifier.size(18.dp))
                        Text(
                            text = "NOTIFICACIONES (${notifications.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        onClick = onDismiss,
                        color = palette.soft,
                        contentColor = primary,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, primary),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_close_notif_center"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Cerrar", modifier = Modifier.size(15.dp))
                            Text("CERRAR", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedButton(
                        onClick = onClearAll,
                        enabled = notifications.isNotEmpty(),
                        border = BorderStroke(1.dp, if (notifications.isNotEmpty()) primary else MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_clear_all_notifications"),
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("LIMPIAR AVISOS", style = MaterialTheme.typography.labelSmall)
                    }

                    if (!isNotificationAccessEnabled) {
                        Button(
                            onClick = onOpenBridgeSettings,
                            colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("btn_notif_center_enable_bridge"),
                        ) {
                            Text("ACTIVAR ACCESO", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                if (notifications.isEmpty()) {
                    PipPanelBox {
                        Text(
                            text = if (isNotificationAccessEnabled) {
                                "SIN NOTIFICACIONES RECIENTES DEL TELÉFONO."
                            } else {
                                "ACTIVA EL ACCESO A NOTIFICACIONES PARA VER AVISOS DEL TELÉFONO."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.mid,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(notifications, key = { it.id }) { notif ->
                            PipPanelBox {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = notif.title.uppercase(),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${notif.time} · ${notif.text}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.bright,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { onOpenSourceApp(notif.appPackage, notif.title) },
                                            modifier = Modifier.testTag("btn_notif_open_${notif.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                contentDescription = "Abrir app origen",
                                                tint = primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDismissNotification(notif.id) },
                                            modifier = Modifier.testTag("btn_notif_dismiss_${notif.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Descartar aviso",
                                                tint = palette.mid,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PipScreenFlashlightOverlay(
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.torch_overlay_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.Black,
                    fontWeight = FontWeight.ExtraBold,
                )
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Black,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("btn_close_torch_overlay"),
                ) {
                    Text(
                        text = stringResource(R.string.torch_overlay_close),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}

@Composable
fun PipGalleryModal(
    item: GalleryItem,
    crtFilterOn: Boolean,
    onToggleCrtFilter: () -> Unit,
    onOpenExternal: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val previewPainter = if (LocalInspectionMode.current && item.drawableRes != null) {
        painterResource(item.drawableRes)
    } else {
        null
    }

    val crtColorFilter = if (crtFilterOn) {
        val r = primary.red
        val g = primary.green
        val b = primary.blue
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    0.299f * r, 0.587f * r, 0.114f * r, 0f, 0f,
                    0.299f * g, 0.587f * g, 0.114f * g, 0f, 0f,
                    0.299f * b, 0.587f * b, 0.114f * b, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            ),
        )
    } else {
        null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(10.dp)
                .border(2.dp, primary, RoundedCornerShape(14.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = item.meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mid,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = onDismiss,
                    color = palette.soft,
                    contentColor = primary,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, primary),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_close_gallery_modal"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Cerrar vista previa",
                            modifier = Modifier.size(16.dp),
                        )
                        Text("CERRAR", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = item.contentUri ?: item.drawableRes,
                    contentDescription = item.title,
                    placeholder = previewPainter,
                    error = previewPainter,
                    colorFilter = crtColorFilter,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (item.contentUri != null && onOpenExternal != null) {
                    Surface(
                        onClick = onOpenExternal,
                        color = palette.soft,
                        contentColor = primary,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("btn_open_photo_external"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Abrir en app externa",
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text("ABRIR EXTERNA", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Surface(
                    onClick = onToggleCrtFilter,
                    color = if (crtFilterOn) primary else palette.soft,
                    contentColor = if (crtFilterOn) Color.Black else primary,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, primary),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("btn_toggle_photo_filter"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FilterCenterFocus,
                            contentDescription = "Alternar filtro CRT",
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (crtFilterOn) "FILTRO CRT: ON" else "FILTRO CRT: OFF",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PipPpgScannerDialog(
    state: PipUiState,
    onStartMeasure: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    onCancelAndClose: () -> Unit,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val t = state.telemetry

    DisposableEffect(Unit) {
        onDispose {
            if (state.isPpgMeasuring) {
                onCancelAndClose()
            }
        }
    }

    Dialog(
        onDismissRequest = onCancelAndClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.92f))
                .padding(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(AmoledBlack)
                    .border(2.dp, primary, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "ESCÁNER ÓPTICO PPG // BPM & SpO2",
                            style = MaterialTheme.typography.titleSmall,
                            color = primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        onClick = onCancelAndClose,
                        color = palette.soft,
                        contentColor = primary,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, primary),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_ppg_dialog_close"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Cerrar escáner PPG", modifier = Modifier.size(15.dp))
                            Text("CERRAR", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                PipPanelBox(highlighted = state.ppgFingerDetected) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when {
                                state.isPpgMeasuring && state.ppgFingerDetected -> "● SEÑAL ÓPTICA DETECTADA"
                                state.isPpgMeasuring -> "◌ ESPERANDO DEDO EN LENTE + FLASH"
                                state.ppgErrorMessage != null -> "▲ LECTURA INTERRUMPIDA"
                                else -> "✓ LISTO PARA ESCANEAR"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.ppgFingerDetected) primary else palette.bright,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.weight(1f),
                        )
                        if (state.isPpgMeasuring) {
                            Text(
                                text = "${state.ppgRemainingSec}s",
                                style = MaterialTheme.typography.titleSmall,
                                color = primary,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = state.ppgStatusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mid,
                    )
                }

                // Live PPG Pulse Waveform Canvas
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(AmoledBlack)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                        .testTag("canvas_ppg_live_wave"),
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

                    val samples = state.ppgWaveHistory
                    if (samples.size >= 2) {
                        val path = Path()
                        val minV = samples.minOrNull() ?: 0f
                        val maxV = samples.maxOrNull() ?: 1f
                        val span = (maxV - minV).coerceAtLeast(0.08f)
                        val padY = size.height * 0.14f
                        val usableH = (size.height - padY * 2f).coerceAtLeast(10f)
                        samples.forEachIndexed { idx, v ->
                            val x = (idx.toFloat() / (samples.size - 1).coerceAtLeast(1)) * size.width
                            val norm = ((v - minV) / span).coerceIn(0f, 1f)
                            val y = size.height - padY - norm * usableH
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            color = primary,
                            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    } else {
                        val midY = size.height / 2f
                        drawLine(
                            color = primary.copy(alpha = 0.5f),
                            start = Offset(0f, midY),
                            end = Offset(size.width, midY),
                            strokeWidth = 1.6.dp.toPx(),
                        )
                    }
                }

                if (state.isPpgMeasuring) {
                    PipProgressBar(progress = state.ppgProgress, heightDp = 10)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                    ) {
                        Text("PULSO ESTIMADO", style = MaterialTheme.typography.labelSmall, color = palette.mid)
                        Text(
                            text = "${t.bpm?.toString() ?: "--"} BPM",
                            style = MaterialTheme.typography.titleLarge,
                            color = primary,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.testTag("text_ppg_modal_bpm"),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                    ) {
                        Text("SpO2 ESTIMADO", style = MaterialTheme.typography.labelSmall, color = palette.mid)
                        Text(
                            text = "${t.spo2?.let { "$it%" } ?: "--%"}",
                            style = MaterialTheme.typography.titleLarge,
                            color = primary,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.testTag("text_ppg_modal_spo2"),
                        )
                    }
                }

                Text(
                    text = "Estimación óptica de referencia · Mantén cubiertos lente trasera y flash sin presionar fuerte" +
                        (t.lastPpgTimeText?.let { " · Última: $it" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mid,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!state.hasCameraPermission) {
                        Button(
                            onClick = onRequestCameraPermission,
                            colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("btn_ppg_grant_camera"),
                        ) {
                            Icon(Icons.Filled.Sensors, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("PERMITIR CÁMARA", style = MaterialTheme.typography.labelSmall)
                        }
                    } else if (!state.isPpgMeasuring) {
                        Button(
                            onClick = onStartMeasure,
                            colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("btn_ppg_start_again"),
                        ) {
                            Icon(Icons.Filled.Sensors, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("MEDIR DE NUEVO", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    OutlinedButton(
                        onClick = onCancelAndClose,
                        border = BorderStroke(1.dp, primary),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_ppg_cancel_close"),
                    ) {
                        Text(
                            text = if (state.isPpgMeasuring) "CANCELAR Y APAGAR FLASH" else "CERRAR",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

