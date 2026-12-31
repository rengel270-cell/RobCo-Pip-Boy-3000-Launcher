package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SouthAmerica
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.MapSearchResult
import com.example.data.MapSubTab
import com.example.data.MapVisualStyle
import com.example.data.PipUiState
import com.example.data.PoiCategory
import com.example.system.OfflineMapHelper
import com.example.ui.components.PipPanelBox
import com.example.ui.components.PipProgressBar
import com.example.ui.components.PipSubTabRow
import com.example.ui.theme.LocalPipPalette
import com.example.ui.theme.PhosphorPreset
import java.io.FileInputStream
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.tan
import org.json.JSONArray
import org.json.JSONObject

private const val DEFAULT_LAT = 8.1222
private const val DEFAULT_LON = -63.5497

private class PipMapJsBridge(
    private val mainHandler: Handler,
    private val onTapLatLon: (Double, Double) -> Unit,
    private val onViewport: (Double, Double, Double, Double, Int) -> Unit,
    private val onNavigatePoi: (Double, Double, String) -> Unit,
) {
    @JavascriptInterface
    fun onMapTap(lat: Double, lon: Double) {
        mainHandler.post { onTapLatLon(lat, lon) }
    }

    @JavascriptInterface
    fun onViewportChanged(south: Double, west: Double, north: Double, east: Double, zoom: Int) {
        mainHandler.post { onViewport(south, west, north, east, zoom) }
    }

    @JavascriptInterface
    fun onNavigateToPoi(lat: Double, lon: Double, name: String) {
        mainHandler.post { onNavigatePoi(lat, lon, name) }
    }
}

@Composable
fun MapScreen(
    state: PipUiState,
    onSelectSubTab: (MapSubTab) -> Unit,
    onSelectMapStyle: (MapVisualStyle) -> Unit,
    onToggleGreenFilter: () -> Unit,
    onTogglePreferWebMap: () -> Unit,
    onAdjustWebZoom: (Int) -> Unit,
    onAdjustZoom: (Float) -> Unit,
    onPanMap: (Float, Float) -> Unit,
    onFitVenezuelaBounds: () -> Unit,
    onRecenter: () -> Unit,
    onAddWaypoint: (Float, Float) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchPlaces: () -> Unit,
    onSelectSearchResult: (MapSearchResult) -> Unit,
    onSetDestination: (Double, Double) -> Unit,
    onTraceOsrmRoute: () -> Unit,
    onClearMapRoute: () -> Unit,
    onViewportChanged: (Double, Double, Double, Double, Int) -> Unit,
    onExplorePois: () -> Unit,
    onTogglePoiCategory: (PoiCategory) -> Unit,
    onSelectAllPoiCategories: () -> Unit,
    onNavigateToPoi: (Double, Double, String) -> Unit,
    onOpenGoogleMapsRoute: () -> Unit,
    onCacheVenezuelaRegion: () -> Unit,
    onCacheDetailedZone: () -> Unit,
    onCancelOfflineCache: () -> Unit,
    onClearOfflineCache: () -> Unit,
    onOpenMotoMode: () -> Unit,
    onPermissionsUpdated: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        onPermissionsUpdated()
    }

    Column(modifier = modifier.fillMaxWidth()) {
        PipSubTabRow(
            items = MapSubTab.entries,
            selectedItem = state.mapSubTab,
            labelProvider = { it.label },
            onSelect = onSelectSubTab,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (state.mapSubTab) {
                MapSubTab.LOCAL -> LocalRadarMapContent(
                    state = state,
                    onSelectMapStyle = onSelectMapStyle,
                    onToggleGreenFilter = onToggleGreenFilter,
                    onTogglePreferWebMap = onTogglePreferWebMap,
                    onAdjustWebZoom = onAdjustWebZoom,
                    onAdjustZoom = onAdjustZoom,
                    onPanMap = onPanMap,
                    onFitVenezuelaBounds = onFitVenezuelaBounds,
                    onRecenter = onRecenter,
                    onAddWaypoint = onAddWaypoint,
                    onSearchQueryChange = onSearchQueryChange,
                    onSearchPlaces = onSearchPlaces,
                    onSelectSearchResult = onSelectSearchResult,
                    onSetDestination = onSetDestination,
                    onTraceOsrmRoute = onTraceOsrmRoute,
                    onClearMapRoute = onClearMapRoute,
                    onViewportChanged = onViewportChanged,
                    onExplorePois = onExplorePois,
                    onTogglePoiCategory = onTogglePoiCategory,
                    onSelectAllPoiCategories = onSelectAllPoiCategories,
                    onNavigateToPoi = onNavigateToPoi,
                    onOpenGoogleMapsRoute = onOpenGoogleMapsRoute,
                    onCacheVenezuelaRegion = onCacheVenezuelaRegion,
                    onCacheDetailedZone = onCacheDetailedZone,
                    onCancelOfflineCache = onCancelOfflineCache,
                    onClearOfflineCache = onClearOfflineCache,
                    onOpenMotoMode = onOpenMotoMode,
                    onRequestLocation = {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                    },
                )
                MapSubTab.MUNDIAL -> WorldSectorContent(state = state)
                MapSubTab.BRUJULA -> CompassContent(
                    azimuthDeg = state.telemetry.compassAzimuthDeg,
                    latitude = state.telemetry.latitude,
                    longitude = state.telemetry.longitude,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun LocalRadarMapContent(
    state: PipUiState,
    onSelectMapStyle: (MapVisualStyle) -> Unit,
    onToggleGreenFilter: () -> Unit,
    onTogglePreferWebMap: () -> Unit,
    onAdjustWebZoom: (Int) -> Unit,
    onAdjustZoom: (Float) -> Unit,
    onPanMap: (Float, Float) -> Unit,
    onFitVenezuelaBounds: () -> Unit,
    onRecenter: () -> Unit,
    onAddWaypoint: (Float, Float) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchPlaces: () -> Unit,
    onSelectSearchResult: (MapSearchResult) -> Unit,
    onSetDestination: (Double, Double) -> Unit,
    onTraceOsrmRoute: () -> Unit,
    onClearMapRoute: () -> Unit,
    onViewportChanged: (Double, Double, Double, Double, Int) -> Unit,
    onExplorePois: () -> Unit,
    onTogglePoiCategory: (PoiCategory) -> Unit,
    onSelectAllPoiCategories: () -> Unit,
    onNavigateToPoi: (Double, Double, String) -> Unit,
    onOpenGoogleMapsRoute: () -> Unit,
    onCacheVenezuelaRegion: () -> Unit,
    onCacheDetailedZone: () -> Unit,
    onCancelOfflineCache: () -> Unit,
    onClearOfflineCache: () -> Unit,
    onOpenMotoMode: () -> Unit,
    onRequestLocation: () -> Unit,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val t = state.telemetry
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var webMapFailed by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isWebHtmlLoaded by remember { mutableStateOf(false) }
    var explicitRecenterTick by remember { mutableIntStateOf(0) }

    val showWebLeaflet = state.preferWebMap && state.isOnline && !webMapFailed
    val isFallout76 = state.mapStyle == MapVisualStyle.FALLOUT_76
    val isFallout3 = state.mapStyle == MapVisualStyle.FALLOUT_3
    val greenFilterOn = state.mapGreenFilterEnabled
    val webZoomLevel = state.mapWebZoom

    val userLat = t.latitude ?: DEFAULT_LAT
    val userLon = t.longitude ?: DEFAULT_LON
    val viewLat = state.mapFocusLat ?: userLat
    val viewLon = state.mapFocusLon ?: userLon

    val hueDeg = when (state.settings.preset) {
        PhosphorPreset.GREEN -> 85
        PhosphorPreset.AMBER -> 10
        PhosphorPreset.CYAN -> 150
        PhosphorPreset.CRIMSON -> 320
        PhosphorPreset.WHITE -> 0
    }
    val hexColor = state.settings.preset.hexLabel

    val radarTransition = rememberInfiniteTransition(label = "radar")
    val sweepAngle by radarTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "radar_sweep",
    )

    // 1. Nominatim OpenStreetMap Place Search Bar
    PipPanelBox {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = state.mapSearchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        "Buscar ciudad, sector o sitio...",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mid,
                    )
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearchPlaces() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    cursorColor = primary,
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("input_map_search"),
            )
            Button(
                onClick = onSearchPlaces,
                enabled = !state.isSearchingPlaces && state.mapSearchQuery.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                modifier = Modifier
                    .height(54.dp)
                    .testTag("btn_map_search"),
            ) {
                Icon(Icons.Filled.Search, contentDescription = "Buscar lugar", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (state.isSearchingPlaces) "..." else "BUSCAR",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        if (state.isSearchingPlaces) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "CONSULTANDO OPENSTREETMAP NOMINATIM...",
                style = MaterialTheme.typography.labelSmall,
                color = palette.bright,
            )
        } else if (state.mapSearchResults.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                state.mapSearchResults.forEachIndexed { idx, res ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                            .clickable { onSelectSearchResult(res) }
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                            .testTag("map_search_result_$idx"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Filled.Place, contentDescription = null, tint = primary, modifier = Modifier.size(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = res.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.bright,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${res.type} · ${String.format(Locale.US, "%.4f, %.4f", res.lat, res.lon)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.mid,
                            )
                        }
                    }
                }
            }
        }
    }

    // 2. 4-Mode Map Layer Selector + Quick "FILTRO VERDE: ON / OFF" Toggle
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(MapVisualStyle.entries, key = { it.name }) { style ->
                val selected = state.mapStyle == style
                val icon = when (style) {
                    MapVisualStyle.REAL_STREETS -> Icons.Filled.Map
                    MapVisualStyle.SATELLITE -> Icons.Filled.SatelliteAlt
                    MapVisualStyle.FALLOUT_76 -> Icons.Filled.Terrain
                    MapVisualStyle.FALLOUT_3 -> Icons.Filled.Radar
                }
                Surface(
                    onClick = { onSelectMapStyle(style) },
                    color = if (selected) primary else palette.soft,
                    contentColor = if (selected) Color.Black else primary,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.5.dp, if (selected) primary else MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("btn_map_style_${style.name.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            text = style.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Quick Green Filter ON/OFF + PAÍS / VENEZUELA + Web/Offline Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = onToggleGreenFilter,
                color = if (greenFilterOn) primary else Color(0xFF102216),
                contentColor = if (greenFilterOn) Color.Black else Color(0xFF9DF7B8),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.5.dp, if (greenFilterOn) primary else MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(1.25f)
                    .height(48.dp)
                    .testTag("btn_toggle_green_filter"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Filled.ColorLens, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (greenFilterOn) "FILTRO VERDE: ON" else "FILTRO VERDE: OFF",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Surface(
                onClick = {
                    onFitVenezuelaBounds()
                    if (showWebLeaflet) {
                        webViewRef?.evaluateJavascript("window.pipFitVenezuela && window.pipFitVenezuela();", null)
                    }
                },
                color = palette.soft,
                contentColor = primary,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, primary),
                modifier = Modifier
                    .weight(1.1f)
                    .height(48.dp)
                    .testTag("btn_map_fit_venezuela"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Filled.SouthAmerica, contentDescription = "Ver todo Venezuela", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "PAÍS / VENEZUELA",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    // 3. Map Mode + Zoom (5..20) + GPS Recenter + Explore POIs Controls
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = {
                webMapFailed = false
                onTogglePreferWebMap()
            },
            border = BorderStroke(1.dp, primary),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("btn_toggle_map_mode"),
        ) {
            Icon(
                imageVector = if (showWebLeaflet) Icons.Filled.Public else Icons.Filled.Radar,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (showWebLeaflet) "WEB Z$webZoomLevel" else "OFFLINE",
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        }

        Surface(
            onClick = {
                if (showWebLeaflet) {
                    onAdjustWebZoom(-1)
                    webViewRef?.evaluateJavascript("window.pipZoomBy && window.pipZoomBy(-1);", null)
                } else {
                    onAdjustZoom(-0.25f)
                }
            },
            color = palette.soft,
            contentColor = primary,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .size(48.dp)
                .testTag("btn_map_zoom_out"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Remove, contentDescription = "Alejar mapa", modifier = Modifier.size(20.dp))
            }
        }

        Surface(
            onClick = {
                if (showWebLeaflet) {
                    onAdjustWebZoom(1)
                    webViewRef?.evaluateJavascript("window.pipZoomBy && window.pipZoomBy(1);", null)
                } else {
                    onAdjustZoom(0.25f)
                }
            },
            color = palette.soft,
            contentColor = primary,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .size(48.dp)
                .testTag("btn_map_zoom_in"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Add, contentDescription = "Acercar mapa", modifier = Modifier.size(20.dp))
            }
        }

        Surface(
            onClick = {
                explicitRecenterTick++
                onRecenter()
                if (showWebLeaflet) {
                    webViewRef?.evaluateJavascript("window.pipSetView && window.pipSetView($userLat, $userLon, 15);", null)
                }
            },
            color = palette.soft,
            contentColor = primary,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, primary),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(48.dp)
                .testTag("btn_map_recenter"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Filled.MyLocation, contentDescription = "Centrar GPS", modifier = Modifier.size(16.dp))
                Text("GPS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }
    }

    // 4. Live Leaflet Sync Effects (without disturbing user panning!)
    LaunchedEffect(state.mapFocusLat, state.mapFocusLon, explicitRecenterTick, showWebLeaflet, isWebHtmlLoaded) {
        if (showWebLeaflet && isWebHtmlLoaded) {
            val fLat = state.mapFocusLat
            val fLon = state.mapFocusLon
            if (fLat != null && fLon != null) {
                webViewRef?.evaluateJavascript(
                    "window.pipSetView && window.pipSetView($fLat, $fLon, ${state.mapWebZoom});",
                    null,
                )
            } else if (explicitRecenterTick > 0) {
                webViewRef?.evaluateJavascript(
                    "window.pipSetView && window.pipSetView($userLat, $userLon, 15);",
                    null,
                )
            }
        }
    }

    LaunchedEffect(userLat, userLon, showWebLeaflet, isWebHtmlLoaded) {
        if (showWebLeaflet && isWebHtmlLoaded) {
            webViewRef?.evaluateJavascript(
                "window.pipUpdateMarker && window.pipUpdateMarker($userLat, $userLon);",
                null,
            )
        }
    }

    LaunchedEffect(
        state.mapStyle,
        greenFilterOn,
        hueDeg,
        hexColor,
        palette.isNightMode,
        showWebLeaflet,
        isWebHtmlLoaded,
    ) {
        if (showWebLeaflet && isWebHtmlLoaded) {
            val styleCode = state.mapStyle.name
            webViewRef?.evaluateJavascript(
                "window.pipApplyVisualStyle && window.pipApplyVisualStyle('$styleCode', $greenFilterOn, $hueDeg, '$hexColor', ${palette.isNightMode});",
                null,
            )
        }
    }

    LaunchedEffect(
        state.mapDestinationLat,
        state.mapDestinationLon,
        state.mapDestinationName,
        state.routePoints,
        showWebLeaflet,
        isWebHtmlLoaded,
        hexColor,
    ) {
        if (showWebLeaflet && isWebHtmlLoaded) {
            val dLat = state.mapDestinationLat
            val dLon = state.mapDestinationLon
            if (dLat != null && dLon != null) {
                val safeLabel = JSONObject.quote(state.mapDestinationName ?: "DESTINO")
                webViewRef?.evaluateJavascript("window.pipSetDestination && window.pipSetDestination($dLat, $dLon, $safeLabel);", null)
            } else {
                webViewRef?.evaluateJavascript("window.pipClearDestination && window.pipClearDestination();", null)
            }
            val arr = JSONArray().apply {
                state.routePoints.forEach { pt ->
                    put(
                        JSONArray().apply {
                            put(pt.lat)
                            put(pt.lon)
                        },
                    )
                }
            }
            webViewRef?.evaluateJavascript("window.pipSetRoute && window.pipSetRoute($arr);", null)
        }
    }

    val filteredPois = remember(state.mapPois, state.selectedPoiCategories) {
        state.mapPois.filter { it.category in state.selectedPoiCategories }
    }

    LaunchedEffect(filteredPois, greenFilterOn, hexColor, userLat, userLon, showWebLeaflet, isWebHtmlLoaded) {
        if (showWebLeaflet && isWebHtmlLoaded) {
            val arr = JSONArray().apply {
                filteredPois.forEach { p ->
                    put(
                        JSONObject().apply {
                            put("id", p.id)
                            put("name", p.name)
                            put("catId", p.category.id)
                            put("catLabel", p.category.label)
                            put("sub", p.subtype)
                            put("sym", p.category.badgeSymbol)
                            put("col", p.category.colorHex)
                            put("lat", p.lat)
                            put("lon", p.lon)
                        },
                    )
                }
            }
            webViewRef?.evaluateJavascript(
                "window.pipSetPois && window.pipSetPois($arr, $greenFilterOn, '$hexColor', $userLat, $userLon);",
                null,
            )
        }
    }

    // 5. Interactive Map Viewport
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(310.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (greenFilterOn) Color.Black else Color(0xFF0E1411))
            .border(1.5.dp, primary, RoundedCornerShape(12.dp))
            .testTag("map_radar_canvas"),
    ) {
        if (showWebLeaflet) {
            val baseHtml = remember {
                buildLeafletHtml(
                    initLat = viewLat,
                    initLon = viewLon,
                    initUserLat = userLat,
                    initUserLon = userLon,
                    initZoom = webZoomLevel,
                    initStyle = state.mapStyle,
                    initGreenFilter = greenFilterOn,
                    initHueDeg = hueDeg,
                    initHexColor = hexColor,
                    initNightMode = palette.isNightMode,
                )
            }
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                        keepScreenOn = !state.settings.amoledSleepGuardEnabled
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.cacheMode = if (state.isOnline) {
                            WebSettings.LOAD_DEFAULT
                        } else {
                            WebSettings.LOAD_CACHE_ELSE_NETWORK
                        }
                        addJavascriptInterface(
                            PipMapJsBridge(
                                mainHandler = mainHandler,
                                onTapLatLon = { tapLat, tapLon -> onSetDestination(tapLat, tapLon) },
                                onViewport = { s, w, n, e, z -> onViewportChanged(s, w, n, e, z) },
                                onNavigatePoi = { pLat, pLon, pName -> onNavigateToPoi(pLat, pLon, pName) },
                            ),
                            "PipAndroidBridge",
                        )
                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): WebResourceResponse? {
                                val reqUrl = request?.url?.toString() ?: return null
                                val cachedFile = OfflineMapHelper.findCachedTile(ctx, reqUrl) ?: return null
                                return runCatching {
                                    WebResourceResponse("image/png", null, FileInputStream(cachedFile))
                                }.getOrNull()
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isWebHtmlLoaded = true
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?,
                            ) {
                                if (request?.isForMainFrame == true) {
                                    webMapFailed = true
                                }
                            }
                        }
                        loadDataWithBaseURL("https://unpkg.com", baseHtml, "text/html", "UTF-8", null)
                        webViewRef = this
                    }
                },
                update = { webView ->
                    webViewRef = webView
                    webView.keepScreenOn = !state.settings.amoledSleepGuardEnabled
                    webView.settings.cacheMode = if (state.isOnline) {
                        WebSettings.LOAD_DEFAULT
                    } else {
                        WebSettings.LOAD_CACHE_ELSE_NETWORK
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )

            // Tactical grid & radar reticle ONLY when green Fallout 3 style & green filter are ON
            if (isFallout3 && greenFilterOn) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val step = 36.dp.toPx()
                    var gx = cx % step
                    while (gx < size.width) {
                        drawLine(primary.copy(alpha = 0.13f), Offset(gx, 0f), Offset(gx, size.height), 1f)
                        gx += step
                    }
                    var gy = cy % step
                    while (gy < size.height) {
                        drawLine(primary.copy(alpha = 0.13f), Offset(0f, gy), Offset(size.width, gy), 1f)
                        gy += step
                    }
                    val radarR = size.minDimension * 0.36f
                    drawCircle(primary.copy(alpha = 0.28f), radius = radarR, center = Offset(cx, cy), style = Stroke(1.2.dp.toPx()))
                    drawCircle(primary.copy(alpha = 0.18f), radius = radarR * 0.5f, center = Offset(cx, cy), style = Stroke(1.dp.toPx()))
                    rotate(degrees = sweepAngle, pivot = Offset(cx, cy)) {
                        drawLine(primary.copy(alpha = 0.4f), Offset(cx, cy), Offset(cx + radarR, cy), 1.5.dp.toPx())
                    }
                }
            }

            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, primary),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
            ) {
                Text(
                    text = "${state.mapStyle.label} · Z$webZoomLevel · ${if (greenFilterOn) "FÓSFORO" else "COLOR REAL"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = primary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                )
            }
        } else {
            val ctx = LocalContext.current
            val preferredZoom = state.mapWebZoom.coerceIn(6, 15)
            val offlineSelection = remember(
                viewLat,
                viewLon,
                preferredZoom,
                state.cachedOfflineTileCount,
            ) {
                val candidateZooms = (listOf(preferredZoom, 14, 13, 12, 11, 10, 9, 8, 7, 6)).distinct()
                var chosenZoom = preferredZoom
                var foundTiles = emptyList<Triple<Int, Int, ImageBitmap>>()
                for (zTry in candidateZooms) {
                    val (cxTile, cyTile) = OfflineMapHelper.latLonToTile(viewLat, viewLon, zTry)
                    val list = mutableListOf<Triple<Int, Int, ImageBitmap>>()
                    for (dx in -2..2) {
                        for (dy in -2..2) {
                            val tx = cxTile + dx
                            val ty = cyTile + dy
                            val f = OfflineMapHelper.getTileFile(ctx, zTry, tx, ty)
                            if (f != null) {
                                val bmp = BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap()
                                if (bmp != null) {
                                    list += Triple(dx, dy, bmp)
                                }
                            }
                        }
                    }
                    if (list.isNotEmpty()) {
                        chosenZoom = zTry
                        foundTiles = list
                        break
                    }
                }
                Pair(chosenZoom, foundTiles)
            }
            val offlineZoom = offlineSelection.first
            val cachedTiles = offlineSelection.second

            val tileTintFilter = remember(primary, isFallout76, greenFilterOn) {
                if (!greenFilterOn) {
                    null
                } else {
                    val gain = if (isFallout76) 0.92f else 1.05f
                    val r = primary.red * gain
                    val g = primary.green * gain
                    val b = primary.blue * gain
                    ColorFilter.colorMatrix(
                        ColorMatrix(
                            floatArrayOf(
                                -0.25f * r, -0.50f * r, -0.15f * r, 0f, r * 235f,
                                -0.25f * g, -0.50f * g, -0.15f * g, 0f, g * 235f,
                                -0.25f * b, -0.50f * b, -0.15f * b, 0f, b * 235f,
                                0f, 0f, 0f, if (isFallout76) 0.72f else 0.62f, 0f,
                            ),
                        ),
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onPanMap(dragAmount.x / size.width, dragAmount.y / size.height)
                        }
                    }
                    .pointerInput(viewLat, viewLon, offlineZoom, state.mapZoom, state.mapPanX, state.mapPanY) {
                        detectTapGestures { offset ->
                            val cx = size.width / 2f + state.mapPanX * size.width * 0.5f
                            val cy = size.height / 2f + state.mapPanY * size.height * 0.5f
                            val tilePx = 180.dp.toPx() * state.mapZoom
                            val n = 2.0.pow(offlineZoom)
                            val latRad = Math.toRadians(viewLat.coerceIn(-85.0511, 85.0511))
                            val exactCenterX = (viewLon + 180.0) / 360.0 * n
                            val exactCenterY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
                            val tappedTileX = exactCenterX + (offset.x - cx) / tilePx
                            val tappedTileY = exactCenterY + (offset.y - cy) / tilePx
                            val tapLon = (tappedTileX / n) * 360.0 - 180.0
                            val nPi = PI - 2.0 * PI * (tappedTileY / n)
                            val tapLat = Math.toDegrees(atan(sinh(nPi)))

                            onSetDestination(tapLat, tapLon)
                            val normX = ((offset.x / size.width) - 0.5f) * 2f / state.mapZoom - state.mapPanX
                            val normY = ((offset.y / size.height) - 0.5f) * 2f / state.mapZoom - state.mapPanY
                            onAddWaypoint(normX, normY)
                        }
                    },
            ) {
                val cx = size.width / 2f + state.mapPanX * size.width * 0.5f
                val cy = size.height / 2f + state.mapPanY * size.height * 0.5f
                val radius = (size.minDimension * 0.45f) * state.mapZoom
                val tilePxFloat = 180.dp.toPx() * state.mapZoom
                val n = 2.0.pow(offlineZoom)
                val latRad = Math.toRadians(viewLat.coerceIn(-85.0511, 85.0511))
                val exactTileX = (viewLon + 180.0) / 360.0 * n
                val exactTileY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n

                fun latLonToCanvasOffset(pLat: Double, pLon: Double): Offset {
                    val pRad = Math.toRadians(pLat.coerceIn(-85.0511, 85.0511))
                    val ptx = (pLon + 180.0) / 360.0 * n
                    val pty = (1.0 - ln(tan(pRad) + 1.0 / cos(pRad)) / PI) / 2.0 * n
                    return Offset(
                        cx + ((ptx - exactTileX) * tilePxFloat).toFloat(),
                        cy + ((pty - exactTileY) * tilePxFloat).toFloat(),
                    )
                }

                if (cachedTiles.isNotEmpty()) {
                    val (baseTx, baseTy) = OfflineMapHelper.latLonToTile(viewLat, viewLon, offlineZoom)
                    val fracX = (exactTileX - baseTx).toFloat()
                    val fracY = (exactTileY - baseTy).toFloat()
                    val tilePx = tilePxFloat.roundToInt().coerceAtLeast(64)

                    cachedTiles.forEach { (dx, dy, bmp) ->
                        val left = (cx + (dx - fracX) * tilePx).roundToInt()
                        val top = (cy + (dy - fracY) * tilePx).roundToInt()
                        drawImage(
                            image = bmp,
                            dstOffset = IntOffset(left, top),
                            dstSize = IntSize(tilePx, tilePx),
                            colorFilter = tileTintFilter,
                        )
                    }
                }

                if (greenFilterOn || cachedTiles.isEmpty()) {
                    val gridStep = 28.dp.toPx() * state.mapZoom
                    var gx = cx % gridStep
                    while (gx < size.width) {
                        drawLine(primary.copy(alpha = 0.14f), Offset(gx, 0f), Offset(gx, size.height), 1f)
                        gx += gridStep
                    }
                    var gy = cy % gridStep
                    while (gy < size.height) {
                        drawLine(primary.copy(alpha = 0.14f), Offset(0f, gy), Offset(size.width, gy), 1f)
                        gy += gridStep
                    }
                    val ringCount = if (isFallout76) 5 else 3
                    for (ring in 1..ringCount) {
                        drawCircle(
                            color = primary.copy(alpha = if (isFallout76) 0.34f else 0.25f),
                            radius = radius * (ring / ringCount.toFloat()),
                            center = Offset(cx, cy),
                            style = Stroke(width = if (isFallout76 && ring % 2 == 0) 2.dp.toPx() else 1.2.dp.toPx()),
                        )
                    }
                }

                // Draw cached POIs clipped inside canvas margin
                val margin = 10.dp.toPx()
                filteredPois.take(150).forEach { poi ->
                    val pos = latLonToCanvasOffset(poi.lat, poi.lon)
                    if (pos.x in margin..(size.width - margin) && pos.y in margin..(size.height - margin)) {
                        val poiColor = if (greenFilterOn) primary else parseHexColor(poi.category.colorHex, primary)
                        drawCircle(color = Color.Black, radius = 5.5.dp.toPx(), center = pos)
                        drawCircle(color = poiColor, radius = 4.dp.toPx(), center = pos)
                    }
                }

                // Draw OSRM Real Route Polyline on Offline Map
                if (state.routePoints.size >= 2) {
                    val routePath = Path()
                    state.routePoints.forEachIndexed { idx, pt ->
                        val pos = latLonToCanvasOffset(pt.lat, pt.lon)
                        if (idx == 0) routePath.moveTo(pos.x, pos.y) else routePath.lineTo(pos.x, pos.y)
                    }
                    drawPath(
                        path = routePath,
                        color = palette.bright.copy(alpha = 0.35f),
                        style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    drawPath(
                        path = routePath,
                        color = primary,
                        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                if (greenFilterOn) {
                    rotate(degrees = sweepAngle, pivot = Offset(cx, cy)) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                0f to Color.Transparent,
                                0.75f to Color.Transparent,
                                1f to primary.copy(alpha = 0.32f),
                                center = Offset(cx, cy),
                            ),
                            startAngle = 0f,
                            sweepAngle = 55f,
                            useCenter = true,
                            topLeft = Offset(cx - radius, cy - radius),
                            size = Size(radius * 2f, radius * 2f),
                        )
                        drawLine(
                            color = primary.copy(alpha = 0.8f),
                            start = Offset(cx, cy),
                            end = Offset(cx + radius, cy),
                            strokeWidth = 2.dp.toPx(),
                        )
                    }
                }

                // Destination marker
                val dLat = state.mapDestinationLat
                val dLon = state.mapDestinationLon
                if (dLat != null && dLon != null) {
                    val destPos = latLonToCanvasOffset(dLat, dLon)
                    drawCircle(color = palette.bright, radius = 7.dp.toPx(), center = destPos)
                    drawCircle(
                        color = primary,
                        radius = 13.dp.toPx(),
                        center = destPos,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    drawLine(primary, Offset(destPos.x - 16.dp.toPx(), destPos.y), Offset(destPos.x + 16.dp.toPx(), destPos.y), 1.5.dp.toPx())
                    drawLine(primary, Offset(destPos.x, destPos.y - 16.dp.toPx()), Offset(destPos.x, destPos.y + 16.dp.toPx()), 1.5.dp.toPx())
                }

                // Live user marker
                val userPos = latLonToCanvasOffset(userLat, userLon)
                val playerPath = Path().apply {
                    moveTo(userPos.x, userPos.y - 8.dp.toPx())
                    lineTo(userPos.x + 6.dp.toPx(), userPos.y + 6.dp.toPx())
                    lineTo(userPos.x, userPos.y + 2.dp.toPx())
                    lineTo(userPos.x - 6.dp.toPx(), userPos.y + 6.dp.toPx())
                    close()
                }
                drawPath(playerPath, color = palette.bright)
            }

            Surface(
                color = Color.Black.copy(alpha = 0.8f),
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp),
            ) {
                Text(
                    text = if (cachedTiles.isNotEmpty()) {
                        "OSM OFFLINE Z$offlineZoom (${cachedTiles.size} TILES · ${filteredPois.size} POIs)"
                    } else {
                        "RADAR OFFLINE (${state.mapStyle.label}) · ${filteredPois.size} POIs CACHÉ"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.bright,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                )
            }
        }
    }

    // 6. Overpass POI Exploration & Multi-Select Category Filter Bar
    PipPanelBox(highlighted = state.isFetchingPois || filteredPois.isNotEmpty()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("PUNTOS DE INTERÉS (OVERPASS OSM)", style = MaterialTheme.typography.titleSmall, color = primary)
                Text(
                    text = "${state.poiStatusLabel} · VISIBLES: ${filteredPois.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mid,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onExplorePois,
                enabled = !state.isFetchingPois,
                colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("btn_explore_pois"),
            ) {
                Icon(Icons.Filled.TravelExplore, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (state.isFetchingPois) "BUSCANDO..." else "EXPLORAR ZONA (POI)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        val allSelected = state.selectedPoiCategories.size == PoiCategory.entries.size
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item(key = "poi_filter_all") {
                Surface(
                    onClick = onSelectAllPoiCategories,
                    color = if (allSelected) primary else palette.soft,
                    contentColor = if (allSelected) Color.Black else primary,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (allSelected) primary else MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("chip_poi_all"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Filled.FilterAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text(
                            text = "TODAS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            items(PoiCategory.entries, key = { it.name }) { category ->
                val active = category in state.selectedPoiCategories
                val catColor = if (greenFilterOn) primary else parseHexColor(category.colorHex, primary)
                val catIcon = poiCategoryIcon(category)
                Surface(
                    onClick = { onTogglePoiCategory(category) },
                    color = if (active) catColor else Color.Black,
                    contentColor = if (active) Color.Black else catColor,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.5.dp, if (active) catColor else catColor.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("chip_poi_${category.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(catIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            text = category.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }

    // 7. Destination + Real OSRM Route + Google Maps Panel
    PipPanelBox(highlighted = state.mapDestinationLat != null || state.routePoints.isNotEmpty()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("RUTA OSRM & DESTINO", style = MaterialTheme.typography.titleSmall, color = primary)
            if (state.mapDestinationLat != null) {
                Surface(
                    onClick = onClearMapRoute,
                    color = palette.soft,
                    contentColor = primary,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_map_clear_route"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text("LIMPIAR", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        Text(
            text = if (state.mapDestinationLat != null && state.mapDestinationLon != null) {
                "DESTINO: ${state.mapDestinationName ?: "MARCADO"} (${String.format(Locale.US, "%.4f, %.4f", state.mapDestinationLat, state.mapDestinationLon)})"
            } else {
                "Toca cualquier punto/POI del mapa o busca un lugar arriba para fijar tu DESTINO."
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (state.mapDestinationLat != null) palette.bright else palette.mid,
        )

        if (state.routeDistanceKm != null && state.routeDurationMin != null) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, primary, RoundedCornerShape(6.dp))
                    .background(palette.soft.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = String.format(Locale.US, "DISTANCIA: %.1f km", state.routeDistanceKm),
                    style = MaterialTheme.typography.titleSmall,
                    color = primary,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "TIEMPO EST.: ${state.routeDurationMin} min",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.bright,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Button(
                onClick = onTraceOsrmRoute,
                enabled = state.mapDestinationLat != null && !state.isRoutingOsrm,
                colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_map_trace_osrm"),
            ) {
                Icon(Icons.Filled.AltRoute, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (state.isRoutingOsrm) "TRAZANDO..." else "TRAZAR RUTA",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }

            OutlinedButton(
                onClick = onOpenGoogleMapsRoute,
                border = BorderStroke(1.dp, primary),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_map_google_route"),
            ) {
                Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "GOOGLE MAPS",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    // 8. Dual Offline Tile Downloader (Venezuela Country Z6-10 + Detailed Zone Z11-15) + Cache MB + Clear
    val cacheMb = state.cachedOfflineBytes / (1024.0 * 1024.0)
    PipPanelBox(highlighted = state.isCachingOfflineMap || state.cachedOfflineTileCount > 0) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("MAPA OFFLINE POR REGIÓN", style = MaterialTheme.typography.titleSmall, color = primary)
            Text(
                text = String.format(Locale.US, "%.1f MB (%d TILES)", cacheMb, state.cachedOfflineTileCount),
                style = MaterialTheme.typography.labelSmall,
                color = palette.bright,
                modifier = Modifier.testTag("text_offline_cache_mb"),
            )
        }
        Spacer(Modifier.height(6.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Button(
                onClick = onCacheVenezuelaRegion,
                enabled = !state.isCachingOfflineMap,
                colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_map_cache_venezuela"),
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "DESCARGAR PAÍS / REGIÓN (VENEZUELA - CARRETERAS)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            OutlinedButton(
                onClick = onCacheDetailedZone,
                enabled = !state.isCachingOfflineMap,
                border = BorderStroke(1.dp, primary),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_map_cache_detailed"),
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "DESCARGAR ZONA DETALLADA (ZOOM 11-15)",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (state.isCachingOfflineMap && state.offlineMapCacheTotal > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${state.offlineMapCacheLabel}: ${state.offlineMapCacheDone}/${state.offlineMapCacheTotal}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.bright,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Surface(
                            onClick = onCancelOfflineCache,
                            color = palette.soft,
                            contentColor = primary,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, primary),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("btn_map_cancel_cache"),
                        ) {
                            Text(
                                text = "DETENER",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            )
                        }
                    }
                    PipProgressBar(progress = state.offlineMapCacheDone.toFloat() / state.offlineMapCacheTotal)
                }
            } else if (state.cachedOfflineTileCount > 0) {
                OutlinedButton(
                    onClick = onClearOfflineCache,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.mid),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("btn_map_clear_cache"),
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("BORRAR CACHÉ", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }

    // 9. Moto Mode / Live Tachometer Quick Launch
    PipPanelBox(highlighted = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("MODO MOTO / VELOCÍMETRO", style = MaterialTheme.typography.titleSmall, color = primary)
                Text(
                    text = "VEL. EN VIVO: ${t.speedKmh.roundToInt()} km/h · PANTALLA SIEMPRE ACTIVA",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mid,
                )
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onOpenMotoMode,
                colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("btn_open_moto_from_map"),
            ) {
                Icon(Icons.Filled.TwoWheeler, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text("MODO MOTO", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }
    }

    // 10. Live GPS Coordinates Card
    PipPanelBox {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "COORDENADAS EN VIVO (${state.mapStyle.label})",
                    style = MaterialTheme.typography.titleSmall,
                    color = primary,
                )
                Text(
                    text = "LAT: ${"%.5f".format(userLat)}  LON: ${"%.5f".format(userLon)}" +
                        (if (t.latitude == null) " (BASE)" else " (GPS ACTIVO)"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.bright,
                )
                Text(
                    text = if (t.gpsAccuracyM != null) {
                        "PRECISIÓN: ±${t.gpsAccuracyM.toInt()} m · VEL: ${t.speedKmh.roundToInt()} km/h"
                    } else {
                        "ACTIVA EL PERMISO GPS PARA UBICACIÓN Y VELOCIDAD EN VIVO"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mid,
                )
            }
            if (!state.hasLocationPermission) {
                Button(
                    onClick = onRequestLocation,
                    colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("btn_grant_location"),
                ) {
                    Icon(Icons.Filled.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ACTIVAR GPS", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

private fun poiCategoryIcon(category: PoiCategory): ImageVector = when (category) {
    PoiCategory.SEGURIDAD -> Icons.Filled.LocalHospital
    PoiCategory.COMBUSTIBLE_VIAS -> Icons.Filled.LocalGasStation
    PoiCategory.COMERCIOS -> Icons.Filled.Storefront
    PoiCategory.COMIDA_BEBIDA -> Icons.Filled.Restaurant
    PoiCategory.ALOJAMIENTO_TURISMO -> Icons.Filled.Hotel
    PoiCategory.GEOGRAFIA_OTROS -> Icons.Filled.Public
}

private fun parseHexColor(hex: String, fallback: Color): Color {
    return runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)
}

private fun buildLeafletHtml(
    initLat: Double,
    initLon: Double,
    initUserLat: Double,
    initUserLon: Double,
    initZoom: Int,
    initStyle: MapVisualStyle,
    initGreenFilter: Boolean,
    initHueDeg: Int,
    initHexColor: String,
    initNightMode: Boolean,
): String {
    return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no"/>
          <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css"/>
          <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
          <style>
            html, body, #map { margin:0; padding:0; width:100%; height:100%; background:#000000; }
            .leaflet-control-attribution { display:none !important; }
            .leaflet-control-zoom { display:none !important; }
            .pip-poi-marker {
              display:flex; align-items:center; justify-content:center;
              border-radius:50%; color:#000000; font-weight:900; font-family:monospace;
              font-size:11px; border:2px solid #000000; box-shadow:0 0 6px rgba(0,0,0,0.85);
            }
            .pip-cluster-marker {
              display:flex; align-items:center; justify-content:center;
              border-radius:50%; background:#000000; font-weight:900; font-family:monospace;
              font-size:12px; box-shadow:0 0 8px rgba(38,255,107,0.55);
            }
            .leaflet-popup-content-wrapper, .leaflet-popup-tip {
              background:#07120A !important; color:#26FF6B !important;
              border:1.5px solid #26FF6B !important; border-radius:8px !important;
            }
            .leaflet-popup-close-button { color:#26FF6B !important; }
            .pip-pop-title { font-weight:800; font-size:13px; margin-bottom:2px; font-family:sans-serif; }
            .pip-pop-sub { font-size:11px; opacity:0.88; margin-bottom:6px; font-family:monospace; }
            .pip-pop-btn {
              background:#26FF6B; color:#000000; border:none; border-radius:6px;
              padding:6px 10px; font-weight:800; font-size:11px; width:100%; cursor:pointer;
            }
          </style>
        </head>
        <body>
          <div id="map"></div>
          <script>
            (function() {
              var map = L.map('map', {
                minZoom: 5,
                maxZoom: 20,
                zoomControl: false,
                attributionControl: false
              }).setView([$initLat, $initLon], $initZoom);

              var osmLayer = L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
                maxZoom: 20,
                maxNativeZoom: 19
              });
              var satLayer = L.tileLayer('https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}', {
                maxZoom: 20,
                maxNativeZoom: 19
              });
              var topoLayer = L.tileLayer('https://{s}.tile.opentopomap.org/{z}/{x}/{y}.png', {
                maxZoom: 20,
                maxNativeZoom: 17
              });
              topoLayer.on('tileerror', function() {
                if (currentStyle === 'FALLOUT_76' && !map.hasLayer(osmLayer)) {
                  osmLayer.addTo(map);
                }
              });

              var currentStyle = '${initStyle.name}';
              var activeBase = null;
              var zoneOuter = null;
              var zoneInner = null;
              var userMarker = L.circleMarker([$initUserLat, $initUserLon], {
                radius: 8, color: '$initHexColor', fillColor: '$initHexColor', fillOpacity: 0.92
              }).addTo(map).bindPopup('PIP-BOY GPS');

              var destMarker = null;
              var routeLine = null;
              var poiLayer = L.layerGroup().addTo(map);
              var cachedPois = [];
              var poiGreenOn = $initGreenFilter;
              var poiHexColor = '$initHexColor';
              var curUserLat = $initUserLat;
              var curUserLon = $initUserLon;

              function calcDistanceMeters(lat1, lon1, lat2, lon2) {
                var R = 6371000;
                var dLat = (lat2 - lat1) * Math.PI / 180;
                var dLon = (lon2 - lon1) * Math.PI / 180;
                var a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                        Math.cos(lat1 * Math.PI / 180) * Math.cos(lat2 * Math.PI / 180) *
                        Math.sin(dLon / 2) * Math.sin(dLon / 2);
                return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
              }

              function formatDist(meters) {
                if (meters < 1000) return Math.round(meters) + ' m';
                return (meters / 1000).toFixed(2) + ' km';
              }

              function escHtml(str) {
                return String(str || '').replace(/[&<>"']/g, function(m) {
                  return ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'})[m];
                });
              }

              window.pipNavPoi = function(pLat, pLon, encodedName) {
                if (typeof PipAndroidBridge !== 'undefined') {
                  PipAndroidBridge.onNavigateToPoi(pLat, pLon, decodeURIComponent(encodedName));
                }
              };

              function renderPois() {
                poiLayer.clearLayers();
                if (!cachedPois || cachedPois.length === 0) return;

                var bounds = map.getBounds().pad(-0.04);
                var visible = [];
                for (var i = 0; i < cachedPois.length; i++) {
                  var p = cachedPois[i];
                  if (bounds.contains([p.lat, p.lon])) {
                    visible.push(p);
                  }
                }
                if (visible.length === 0) return;

                var zoom = map.getZoom();
                if (zoom < 14) {
                  var cellPx = 54;
                  var buckets = {};
                  for (var j = 0; j < visible.length; j++) {
                    var item = visible[j];
                    var pt = map.latLngToContainerPoint([item.lat, item.lon]);
                    var key = Math.floor(pt.x / cellPx) + '_' + Math.floor(pt.y / cellPx);
                    if (!buckets[key]) buckets[key] = [];
                    buckets[key].push(item);
                  }
                  var keys = Object.keys(buckets);
                  for (var k = 0; k < keys.length; k++) {
                    var group = buckets[keys[k]];
                    if (group.length >= 2) {
                      var sLat = 0, sLon = 0;
                      for (var g = 0; g < group.length; g++) { sLat += group[g].lat; sLon += group[g].lon; }
                      var cLat = sLat / group.length;
                      var cLon = sLon / group.length;
                      var cCol = poiGreenOn ? poiHexColor : group[0].col;
                      var clIcon = L.divIcon({
                        className: '',
                        html: '<div class="pip-cluster-marker" style="width:30px;height:30px;border:2px solid ' + cCol + ';color:' + cCol + ';">' + group.length + '</div>',
                        iconSize: [30, 30],
                        iconAnchor: [15, 15]
                      });
                      (function(clLat, clLon) {
                        var cm = L.marker([clLat, clLon], { icon: clIcon });
                        cm.on('click', function() {
                          map.setView([clLat, clLon], Math.min(20, map.getZoom() + 2), { animate: true });
                        });
                        poiLayer.addLayer(cm);
                      })(cLat, cLon);
                    } else {
                      addSinglePoiMarker(group[0]);
                    }
                  }
                } else {
                  var center = map.getCenter();
                  if (visible.length > 220) {
                    visible.sort(function(a, b) {
                      var da = (a.lat - center.lat)*(a.lat - center.lat) + (a.lon - center.lng)*(a.lon - center.lng);
                      var db = (b.lat - center.lat)*(b.lat - center.lat) + (b.lon - center.lng)*(b.lon - center.lng);
                      return da - db;
                    });
                    visible = visible.slice(0, 220);
                  }
                  for (var v = 0; v < visible.length; v++) {
                    addSinglePoiMarker(visible[v]);
                  }
                }
              }

              function addSinglePoiMarker(p) {
                var col = poiGreenOn ? poiHexColor : p.col;
                var icon = L.divIcon({
                  className: '',
                  html: '<div class="pip-poi-marker" style="width:22px;height:22px;background:' + col + ';">' + escHtml(p.sym) + '</div>',
                  iconSize: [22, 22],
                  iconAnchor: [11, 11]
                });
                var distStr = formatDist(calcDistanceMeters(curUserLat, curUserLon, p.lat, p.lon));
                var encName = encodeURIComponent(p.name);
                var popHtml =
                  '<div class="pip-pop-title">' + escHtml(p.name) + '</div>' +
                  '<div class="pip-pop-sub">' + escHtml(p.sub) + ' · ' + distStr + '</div>' +
                  '<button class="pip-pop-btn" onclick="window.pipNavPoi(' + p.lat + ',' + p.lon + ',\'' + encName + '\')">IR / TRAZAR RUTA</button>';
                var m = L.marker([p.lat, p.lon], { icon: icon }).bindPopup(popHtml);
                poiLayer.addLayer(m);
              }

              window.pipApplyVisualStyle = function(styleId, greenFilterOn, hueDeg, hexColor, nightMode) {
                currentStyle = styleId;
                poiGreenOn = greenFilterOn;
                poiHexColor = hexColor;

                var targetBase = (styleId === 'SATELLITE') ? satLayer : (styleId === 'FALLOUT_76' ? topoLayer : osmLayer);
                if (activeBase !== targetBase) {
                  if (activeBase && map.hasLayer(activeBase)) map.removeLayer(activeBase);
                  if (map.hasLayer(osmLayer) && targetBase !== osmLayer) map.removeLayer(osmLayer);
                  targetBase.addTo(map);
                  activeBase = targetBase;
                }

                var pane = map.getPane('tilePane');
                if (pane) {
                  var bMult = nightMode ? 0.58 : 1.0;
                  if (!greenFilterOn) {
                    pane.style.filter = nightMode ? 'brightness(0.75)' : 'none';
                  } else if (styleId === 'FALLOUT_76') {
                    pane.style.filter = 'grayscale(68%) invert(90%) sepia(82%) hue-rotate(' + ((hueDeg - 18 + 360) % 360) + 'deg) saturate(195%) brightness(' + (0.84 * bMult).toFixed(2) + ') contrast(1.42)';
                  } else {
                    pane.style.filter = 'grayscale(100%) invert(100%) sepia(100%) hue-rotate(' + hueDeg + 'deg) saturate(580%) brightness(' + (0.74 * bMult).toFixed(2) + ') contrast(2.55)';
                  }
                }

                document.getElementById('map').style.background = greenFilterOn ? '#000000' : '#0E1411';

                if (zoneOuter) { map.removeLayer(zoneOuter); zoneOuter = null; }
                if (zoneInner) { map.removeLayer(zoneInner); zoneInner = null; }
                if (styleId === 'FALLOUT_76') {
                  zoneOuter = L.circle([curUserLat, curUserLon], {
                    radius: 1100, color: hexColor, weight: 1.5, dashArray: '6,6', fillColor: hexColor, fillOpacity: 0.06
                  }).addTo(map);
                  zoneInner = L.circle([curUserLat, curUserLon], {
                    radius: 420, color: hexColor, weight: 1.8, fillColor: hexColor, fillOpacity: 0.10
                  }).addTo(map);
                } else if (styleId === 'FALLOUT_3' && greenFilterOn) {
                  zoneOuter = L.circle([curUserLat, curUserLon], {
                    radius: 700, color: hexColor, weight: 1.2, dashArray: '4,6', fillOpacity: 0.0
                  }).addTo(map);
                }

                renderPois();
              };

              window.pipApplyVisualStyle('$initStyle', $initGreenFilter, $initHueDeg, '$initHexColor', $initNightMode);

              map.on('click', function(e) {
                if (typeof PipAndroidBridge !== 'undefined') {
                  PipAndroidBridge.onMapTap(e.latlng.lat, e.latlng.lng);
                }
              });

              var moveTimer = null;
              function notifyViewport() {
                renderPois();
                if (moveTimer) clearTimeout(moveTimer);
                moveTimer = setTimeout(function() {
                  if (typeof PipAndroidBridge !== 'undefined') {
                    var b = map.getBounds();
                    PipAndroidBridge.onViewportChanged(b.getSouth(), b.getWest(), b.getNorth(), b.getEast(), map.getZoom());
                  }
                }, 700);
              }
              map.on('moveend zoomend', notifyViewport);

              window.pipFitVenezuela = function() {
                map.fitBounds([[0.6, -73.4], [12.2, -59.8]], { padding: [12, 12], animate: true });
              };
              window.pipZoomBy = function(delta) {
                var nz = Math.max(5, Math.min(20, map.getZoom() + delta));
                map.setZoom(nz, { animate: true });
              };
              window.pipSetView = function(nLat, nLon, nZoom) {
                map.setView([nLat, nLon], nZoom || map.getZoom(), { animate: true });
              };
              window.pipUpdateMarker = function(uLat, uLon) {
                curUserLat = uLat;
                curUserLon = uLon;
                if (userMarker) userMarker.setLatLng([uLat, uLon]);
                if (zoneOuter) zoneOuter.setLatLng([uLat, uLon]);
                if (zoneInner) zoneInner.setLatLng([uLat, uLon]);
              };
              window.pipSetDestination = function(dLat, dLon, dLabel) {
                if (destMarker) {
                  destMarker.setLatLng([dLat, dLon]).setPopupContent(dLabel || 'DESTINO');
                } else {
                  destMarker = L.circleMarker([dLat, dLon], {
                    radius: 9, color: poiHexColor, weight: 2.5, fillColor: '#000000', fillOpacity: 0.85
                  }).addTo(map).bindPopup(dLabel || 'DESTINO');
                }
              };
              window.pipClearDestination = function() {
                if (destMarker) { map.removeLayer(destMarker); destMarker = null; }
                if (routeLine) { map.removeLayer(routeLine); routeLine = null; }
              };
              window.pipSetRoute = function(coords) {
                if (routeLine) { map.removeLayer(routeLine); routeLine = null; }
                if (coords && coords.length >= 2) {
                  routeLine = L.polyline(coords, {
                    color: poiHexColor,
                    weight: 4.5,
                    opacity: 0.95
                  }).addTo(map);
                  map.fitBounds(routeLine.getBounds(), { padding: [24, 24] });
                }
              };
              window.pipSetPois = function(pois, greenOn, hexCol, uLat, uLon) {
                cachedPois = pois || [];
                poiGreenOn = greenOn;
                poiHexColor = hexCol;
                curUserLat = uLat;
                curUserLon = uLon;
                renderPois();
              };
            })();
          </script>
        </body>
        </html>
    """.trimIndent()
}

@Composable
private fun WorldSectorContent(state: PipUiState) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val sectors = listOf(
        "SECTOR 01: CIUDAD BOLÍVAR (8.12, -63.55)" to "BASE ACTIVA // SEÑAL NOMINAL",
        "SECTOR 02: CORREDOR MOJAVE" to "DESPEJADO // BALIZA 104.7",
        "SECTOR 03: SUBESTACIÓN ROBCO" to "ACTIVA // ENERGÍA 92%",
        "SECTOR 04: VALLE SUR" to "PRECAUCIÓN // POLVO ESTÁTICO",
    )

    PipPanelBox {
        Text("MAPA GLOBAL DE SECTORES", style = MaterialTheme.typography.titleSmall, color = primary)
        Spacer(Modifier.height(6.dp))
        sectors.forEach { (name, status) ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                    .padding(8.dp),
            ) {
                Text(name, style = MaterialTheme.typography.titleSmall, color = primary)
                Text(status, style = MaterialTheme.typography.labelSmall, color = palette.mid)
            }
        }
    }

    PipPanelBox {
        Text(
            text = "RUMBO ACTUAL: ${state.telemetry.compassAzimuthDeg.toInt()}° · MARCADORES: ${state.waypoints.size}",
            style = MaterialTheme.typography.labelSmall,
            color = palette.bright,
        )
    }
}

@Composable
private fun CompassContent(
    azimuthDeg: Float,
    latitude: Double?,
    longitude: Double?,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val cardinal = when (((azimuthDeg + 22.5f) % 360f / 45f).toInt()) {
        0 -> "N"
        1 -> "NE"
        2 -> "E"
        3 -> "SE"
        4 -> "S"
        5 -> "SO"
        6 -> "O"
        else -> "NO"
    }

    PipPanelBox(highlighted = true) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Filled.Explore, contentDescription = null, tint = primary, modifier = Modifier.size(18.dp))
            Text("BRÚJULA MAGNÉTICA EN VIVO", style = MaterialTheme.typography.titleSmall, color = primary)
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(190.dp)) {
                val r = size.minDimension / 2f - 8.dp.toPx()
                drawCircle(primary, radius = r, style = Stroke(width = 2.dp.toPx()))
                drawCircle(primary.copy(alpha = 0.25f), radius = r * 0.7f, style = Stroke(width = 1.dp.toPx()))

                rotate(degrees = -azimuthDeg, pivot = center) {
                    for (deg in 0 until 360 step 15) {
                        val rad = Math.toRadians(deg.toDouble() - 90.0)
                        val inner = if (deg % 45 == 0) r * 0.78f else r * 0.88f
                        val start = Offset(
                            center.x + (inner * cos(rad)).toFloat(),
                            center.y + (inner * sin(rad)).toFloat(),
                        )
                        val end = Offset(
                            center.x + (r * cos(rad)).toFloat(),
                            center.y + (r * sin(rad)).toFloat(),
                        )
                        drawLine(
                            color = if (deg == 0) palette.bright else primary,
                            start = start,
                            end = end,
                            strokeWidth = if (deg % 90 == 0) 3.dp.toPx() else 1.5.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                    val north = Path().apply {
                        moveTo(center.x, center.y - r * 0.72f)
                        lineTo(center.x - 8.dp.toPx(), center.y - r * 0.50f)
                        lineTo(center.x + 8.dp.toPx(), center.y - r * 0.50f)
                        close()
                    }
                    drawPath(north, color = palette.bright)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${azimuthDeg.toInt()}°",
                    style = MaterialTheme.typography.headlineMedium,
                    color = primary,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = cardinal,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.bright,
                )
            }
        }
        val lat = latitude ?: DEFAULT_LAT
        val lon = longitude ?: DEFAULT_LON
        Text(
            text = "COORD: ${"%.4f".format(lat)}, ${"%.4f".format(lon)}",
            style = MaterialTheme.typography.labelSmall,
            color = palette.mid,
        )
    }
}
