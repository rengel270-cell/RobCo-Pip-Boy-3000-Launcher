package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.GalleryItem
import com.example.data.MainTab
import com.example.ui.theme.LocalPipPalette

@Composable
fun PipHeaderBar(
    batteryTempC: Float,
    batteryPct: Int,
    notificationCount: Int,
    isTorchOn: Boolean,
    onToggleTorch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val dim = MaterialTheme.colorScheme.outline

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(primary),
            )
            Text(
                text = stringResource(R.string.header_brand),
                style = MaterialTheme.typography.labelMedium,
                color = primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "N:$notificationCount · ${batteryTempC.toInt()}°C · $batteryPct%",
                style = MaterialTheme.typography.labelSmall,
                color = palette.preset.bright,
            )
            Surface(
                onClick = onToggleTorch,
                color = if (isTorchOn) primary else palette.preset.soft,
                contentColor = if (isTorchOn) Color.Black else primary,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, if (isTorchOn) primary else dim),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("btn_header_torch"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = "Linterna rápida",
                        modifier = Modifier.size(14.dp),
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
                targetValue = if (selected) primary else palette.preset.mid,
                animationSpec = tween(180),
                label = "tab_color",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                    .background(if (selected) palette.preset.soft else Color.Transparent)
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
            .background(palette.preset.soft)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("status_banner"),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = palette.preset.bright,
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
                color = if (selected) palette.preset.soft else Color.Transparent,
                contentColor = if (selected) primary else palette.preset.mid,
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
            .background(if (highlighted) palette.preset.soft else Color(0xFF040704))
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
    onDismiss: () -> Unit,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val previewPainter = if (LocalInspectionMode.current && item.drawableRes != null) {
        painterResource(item.drawableRes)
    } else {
        null
    }

    // Tint color matrix matching the active phosphor preset when CRT filter is enabled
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black)
                    .border(2.dp, primary, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        onClick = onDismiss,
                        color = palette.preset.soft,
                        contentColor = primary,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, primary),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_close_gallery_modal"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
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
                        .height(280.dp)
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.preset.mid,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        onClick = onToggleCrtFilter,
                        color = if (crtFilterOn) primary else palette.preset.soft,
                        contentColor = if (crtFilterOn) Color.Black else primary,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, primary),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_toggle_photo_filter"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FilterCenterFocus,
                                contentDescription = "Alternar filtro CRT",
                                modifier = Modifier.size(16.dp),
                            )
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
}
