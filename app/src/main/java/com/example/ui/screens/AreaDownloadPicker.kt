package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.DownloadedMapZone
import com.example.data.MapVisualStyle
import com.example.data.PipUiState
import com.example.system.MapCacheLayer
import com.example.system.OfflineMapHelper
import com.example.ui.components.PipPanelBox
import com.example.ui.components.PipProgressBar
import com.example.ui.theme.LocalPipPalette
import java.util.Locale

private data class QuickZonePreset(
    val label: String,
    val lat: Double,
    val lon: Double,
    val zoom: Float,
)

private val QUICK_ZONE_PRESETS = listOf(
    QuickZonePreset("CIUDAD BOLÍVAR", 8.1222, -63.5497, 12.5f),
    QuickZonePreset("EL PAO", 8.0333, -62.6667, 13.0f),
    QuickZonePreset("SAN FÉLIX / PTO. ORDAZ", 8.3340, -62.6850, 12.2f),
    QuickZonePreset("ESTADO BOLÍVAR", 6.9500, -63.3500, 7.6f),
    QuickZonePreset("CARACAS", 10.4806, -66.9036, 12.0f),
)

@Composable
fun AreaDownloadPickerSection(
    state: PipUiState,
    initialCenterLat: Double,
    initialCenterLon: Double,
    initialZoom: Float,
    userLat: Double,
    userLon: Double,
    onClosePicker: () -> Unit,
    onDownloadArea: (
        zoneName: String,
        layer: MapCacheLayer,
        north: Double,
        south: Double,
        east: Double,
        west: Double,
        centerLat: Double,
        centerLon: Double,
        focusZoom: Float,
    ) -> Unit,
    onCancelDownload: () -> Unit,
    onGoToZone: (DownloadedMapZone) -> Unit,
    onDeleteZone: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onClosePicker() }

    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val density = LocalDensity.current
    val baseTilePx = with(density) { 224.dp.toPx() }

    var pickerLat by remember { mutableStateOf(initialCenterLat) }
    var pickerLon by remember { mutableStateOf(initialCenterLon) }
    var pickerZoom by remember { mutableFloatStateOf(initialZoom.coerceIn(5f, 17.5f)) }
    var selectedLayer by remember {
        mutableStateOf(
            if (state.mapStyle == MapVisualStyle.SATELLITE) MapCacheLayer.SATELLITE else MapCacheLayer.STREETS,
        )
    }
    var zoneNameInput by remember { mutableStateOf("Bolívar - Zona") }
    var mapBoxSize by remember { mutableStateOf(IntSize.Zero) }

    // Central rectangular selection box is 78% width x 70% height of the map box
    val rectBounds = remember(pickerLat, pickerLon, pickerZoom, mapBoxSize) {
        val w = (mapBoxSize.width * 0.78f).coerceAtLeast(180f)
        val h = (mapBoxSize.height * 0.70f).coerceAtLeast(160f)
        computeRectGeoBounds(
            centerLat = pickerLat,
            centerLon = pickerLon,
            zoomFloat = pickerZoom,
            rectWidthPx = w,
            rectHeightPx = h,
            baseTilePx = baseTilePx,
        )
    }

    val estimate = remember(rectBounds, selectedLayer) {
        OfflineMapHelper.estimateAreaDownload(
            north = rectBounds.north,
            south = rectBounds.south,
            east = rectBounds.east,
            west = rectBounds.west,
            layer = selectedLayer,
        )
    }

    val previewStyle = if (selectedLayer == MapCacheLayer.SATELLITE) {
        MapVisualStyle.SATELLITE
    } else {
        MapVisualStyle.REAL_STREETS
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Header bar
        PipPanelBox(highlighted = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SELECTOR DE ÁREA OFFLINE",
                        style = MaterialTheme.typography.titleSmall,
                        color = primary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Arrastra y haz zoom para encuadrar la zona dentro del recuadro",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.bright,
                    )
                }
                IconButton(
                    onClick = onClosePicker,
                    modifier = Modifier.testTag("btn_close_area_picker"),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Cerrar selector de área", tint = primary)
                }
            }
        }

        // Quick-access chips for Venezuela zones
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(QUICK_ZONE_PRESETS, key = { it.label }) { preset ->
                Surface(
                    onClick = {
                        pickerLat = preset.lat
                        pickerLon = preset.lon
                        pickerZoom = preset.zoom
                        zoneNameInput = preset.label
                    },
                    color = palette.soft,
                    contentColor = primary,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, primary),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("chip_preset_${preset.label}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Navigable map underneath + fixed center Phosphor Green selection rectangle
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.5.dp, primary, RoundedCornerShape(12.dp))
                .onSizeChanged { mapBoxSize = it }
                .testTag("area_picker_map_box"),
        ) {
            UnifiedSlippyMapViewport(
                centerLat = pickerLat,
                centerLon = pickerLon,
                zoomFloat = pickerZoom,
                userLat = userLat,
                userLon = userLon,
                mapStyle = previewStyle,
                greenFilterOn = false,
                isOnline = state.isOnline,
                cachedTileTick = state.cachedOfflineTileCount,
                onUserExplore = { nLat, nLon, nZoom ->
                    pickerLat = nLat
                    pickerLon = nLon
                    pickerZoom = nZoom.coerceIn(5f, 17.5f)
                },
            )

            // Dark outer mask + crisp #26FF6B center selection box
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
            ) {
                val rw = size.width * 0.78f
                val rh = size.height * 0.70f
                val left = (size.width - rw) / 2f
                val top = (size.height - rh) / 2f

                drawRect(color = Color.Black.copy(alpha = 0.46f))
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = Offset(left, top),
                    size = Size(rw, rh),
                    cornerRadius = CornerRadius(8.dp.toPx()),
                    blendMode = BlendMode.Clear,
                )
                drawRoundRect(
                    color = Color(0xFF26FF6B).copy(alpha = 0.08f),
                    topLeft = Offset(left, top),
                    size = Size(rw, rh),
                    cornerRadius = CornerRadius(8.dp.toPx()),
                )
                drawRoundRect(
                    color = Color(0xFF26FF6B),
                    topLeft = Offset(left, top),
                    size = Size(rw, rh),
                    cornerRadius = CornerRadius(8.dp.toPx()),
                    style = Stroke(width = 2.5.dp.toPx()),
                )
            }

            // Zoom +/- controls on right corner of picker
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    onClick = { pickerZoom = (pickerZoom + 1f).coerceIn(5f, 17.5f) },
                    color = Color.Black.copy(alpha = 0.85f),
                    contentColor = primary,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, primary),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Add, contentDescription = "Acercar área")
                    }
                }
                Surface(
                    onClick = { pickerZoom = (pickerZoom - 1f).coerceIn(5f, 17.5f) },
                    color = Color.Black.copy(alpha = 0.85f),
                    contentColor = primary,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, primary),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Remove, contentDescription = "Alejar área")
                    }
                }
            }

            Surface(
                color = Color.Black.copy(alpha = 0.82f),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, primary),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
            ) {
                Text(
                    text = String.format(
                        Locale.US,
                        "Z%.1f · N %.3f S %.3f",
                        pickerZoom,
                        rectBounds.north,
                        rectBounds.south,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = primary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                )
            }
        }

        // Layer choice (CALLES / SATELITAL) + Zone name + Live MB Estimate (<= 100 MB cap)
        PipPanelBox(highlighted = estimate.exceeds100Mb || state.isCachingOfflineMap) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(MapCacheLayer.STREETS to "CALLES", MapCacheLayer.SATELLITE to "SATELITAL").forEach { (layer, title) ->
                    val active = selectedLayer == layer
                    Surface(
                        onClick = { selectedLayer = layer },
                        color = if (active) primary else palette.soft,
                        contentColor = if (active) Color.Black else primary,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.5.dp, if (active) primary else MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_area_layer_${layer.dirName}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = if (layer == MapCacheLayer.SATELLITE) Icons.Filled.SatelliteAlt else Icons.Filled.Map,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = zoneNameInput,
                onValueChange = { zoneNameInput = it },
                label = { Text("Nombre de la zona (ej. Bolívar - Casa)", style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = primary),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    cursorColor = primary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_area_zone_name"),
            )

            Spacer(Modifier.height(8.dp))

            val estColor = if (estimate.exceeds100Mb) Color(0xFFFF6B6B) else palette.bright
            Text(
                text = String.format(
                    Locale.US,
                    "La descarga ocupará aprox. %.1f MB (máx. 100 MB) · %d tiles (Z%d-Z%d)",
                    estimate.estimatedMb,
                    estimate.tileCount,
                    estimate.minZoom,
                    estimate.maxZoom,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = estColor,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("text_area_size_estimate"),
            )

            if (estimate.exceeds100Mb) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Acerca el zoom para bajar a ≤ 100 MB",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFF6B6B),
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.testTag("text_area_limit_warning"),
                )
            }

            Spacer(Modifier.height(8.dp))

            if (state.isCachingOfflineMap && state.offlineMapCacheTotal > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${state.offlineMapCacheDone} / ${state.offlineMapCacheTotal} tiles",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.bright,
                        fontWeight = FontWeight.Bold,
                    )
                    Surface(
                        onClick = onCancelDownload,
                        color = palette.soft,
                        contentColor = primary,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, primary),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text(
                            text = "DETENER",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                PipProgressBar(progress = state.offlineMapCacheDone.toFloat() / state.offlineMapCacheTotal)
            } else {
                Button(
                    onClick = {
                        onDownloadArea(
                            zoneNameInput,
                            selectedLayer,
                            rectBounds.north,
                            rectBounds.south,
                            rectBounds.east,
                            rectBounds.west,
                            pickerLat,
                            pickerLon,
                            pickerZoom,
                        )
                    },
                    enabled = !estimate.exceeds100Mb && estimate.tileCount > 0 && !state.isCachingOfflineMap,
                    colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("btn_confirm_area_download"),
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "DESCARGAR",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }

        // Downloaded Zones Management Card
        DownloadedZonesCard(
            zones = state.downloadedZones,
            onGoToZone = onGoToZone,
            onDeleteZone = onDeleteZone,
        )
    }
}

@Composable
fun DownloadedZonesCard(
    zones: List<DownloadedMapZone>,
    onGoToZone: (DownloadedMapZone) -> Unit,
    onDeleteZone: (String) -> Unit,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary

    PipPanelBox {
        Text(
            text = "ZONAS DESCARGADAS (${zones.size})",
            style = MaterialTheme.typography.titleSmall,
            color = primary,
        )
        Spacer(Modifier.height(6.dp))
        if (zones.isEmpty()) {
            Text(
                text = "Aún no hay zonas guardadas. Usa DESCARGAR ÁREA para guardar ciudades o rutas.",
                style = MaterialTheme.typography.labelSmall,
                color = palette.mid,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                zones.forEach { zone ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = zone.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.bright,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%s · Z%d-Z%d · %.1f MB (%d tiles)",
                                    if (zone.layerDir == "satellite") "SATELITAL" else "CALLES",
                                    zone.minZoom,
                                    zone.maxZoom,
                                    zone.estimatedMb,
                                    zone.tileCount,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.mid,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        OutlinedButton(
                            onClick = { onGoToZone(zone) },
                            border = BorderStroke(1.dp, primary),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("IR A ZONA", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                        IconButton(onClick = { onDeleteZone(zone.id) }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Borrar zona ${zone.name}",
                                tint = palette.mid,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
