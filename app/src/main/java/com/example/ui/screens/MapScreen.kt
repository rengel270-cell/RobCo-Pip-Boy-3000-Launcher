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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Terrain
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
) {
    @JavascriptInterface
    fun onMapTap(lat: Double, lon: Double) {
        mainHandler.post { onTapLatLon(lat, lon) }
    }
}

@Composable
fun MapScreen(
    state: PipUiState,
    onSelectSubTab: (MapSubTab) -> Unit,
    onSelectMapStyle: (MapVisualStyle) -> Unit,
    onTogglePreferWebMap: () -> Unit,
    onAdjustWebZoom: (Int) -> Unit,
    onAdjustZoom: (Float) -> Unit,
    onPanMap: (Float, Float) -> Unit,
    onRecenter: () -> Unit,
    onAddWaypoint: (Float, Float) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchPlaces: () -> Unit,
    onSelectSearchResult: (MapSearchResult) -> Unit,
    onSetDestination: (Double, Double) -> Unit,
    onTraceOsrmRoute: () -> Unit,
    onClearMapRoute: () -> Unit,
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
                    onTogglePreferWebMap = onTogglePreferWebMap,
                    onAdjustWebZoom = onAdjustWebZoom,
                    onAdjustZoom = onAdjustZoom,
                    onPanMap = onPanMap,
                    onRecenter = onRecenter,
                    onAddWaypoint = onAddWaypoint,
                    onSearchQueryChange = onSearchQueryChange,
                    onSearchPlaces = onSearchPlaces,
                    onSelectSearchResult = onSelectSearchResult,
                    onSetDestination = onSetDestination,
                    onTraceOsrmRoute = onTraceOsrmRoute,
                    onClearMapRoute = onClearMapRoute,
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
    onTogglePreferWebMap: () -> Unit,
    onAdjustWebZoom: (Int) -> Unit,
    onAdjustZoom: (Float) -> Unit,
    onPanMap: (Float, Float) -> Unit,
    onRecenter: () -> Unit,
    onAddWaypoint: (Float, Float) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchPlaces: () -> Unit,
    onSelectSearchResult: (MapSearchResult) -> Unit,
    onSetDestination: (Double, Double) -> Unit,
    onTraceOsrmRoute: () -> Unit,
    onClearMapRoute: () -> Unit,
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
    var loadedStyleKey by remember { mutableStateOf("") }

    val showWebLeaflet = state.preferWebMap && state.isOnline && !webMapFailed
    val isFallout76 = state.mapStyle == MapVisualStyle.FALLOUT_76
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
    val styleKey = "${state.mapStyle.name}_${hueDeg}_${hexColor}_${palette.isNightMode}"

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

    // Nominatim OpenStreetMap Place Search Bar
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

    // Dual Map Mode Quick Selector ("FALLOUT 76" vs "FALLOUT 3")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = { onSelectMapStyle(MapVisualStyle.FALLOUT_76) },
            color = if (isFallout76) primary else palette.soft,
            contentColor = if (isFallout76) Color.Black else primary,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.5.dp, if (isFallout76) primary else MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("btn_map_style_fo76"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Filled.Terrain, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "FALLOUT 76",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isFallout76) FontWeight.ExtraBold else FontWeight.SemiBold,
                )
            }
        }

        Surface(
            onClick = { onSelectMapStyle(MapVisualStyle.FALLOUT_3) },
            color = if (!isFallout76) primary else palette.soft,
            contentColor = if (!isFallout76) Color.Black else primary,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.5.dp, if (!isFallout76) primary else MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("btn_map_style_fo3"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "FALLOUT 3",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (!isFallout76) FontWeight.ExtraBold else FontWeight.SemiBold,
                )
            }
        }
    }

    // Source toggle + Zoom & GPS Recenter controls (persisted in state)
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
                text = if (showWebLeaflet) "MAPA REAL" else "RADAR OFFLINE",
                style = MaterialTheme.typography.labelSmall,
            )
        }

        Surface(
            onClick = {
                if (showWebLeaflet) {
                    onAdjustWebZoom(-1)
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

    LaunchedEffect(viewLat, viewLon, webZoomLevel, showWebLeaflet, userLat, userLon) {
        if (showWebLeaflet) {
            webViewRef?.evaluateJavascript(
                "window.pipSetView && window.pipSetView($viewLat, $viewLon, $webZoomLevel); window.pipUpdateMarker && window.pipUpdateMarker($userLat, $userLon);",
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
        loadedStyleKey,
    ) {
        if (showWebLeaflet) {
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
                    put(JSONArray().apply {
                        put(pt.lat)
                        put(pt.lon)
                    })
                }
            }
            webViewRef?.evaluateJavascript("window.pipSetRoute && window.pipSetRoute(${arr});", null)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(280.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (isFallout76) Color(0xFF061009) else Color.Black)
            .border(1.5.dp, primary, RoundedCornerShape(12.dp))
            .testTag("map_radar_canvas"),
    ) {
        if (showWebLeaflet) {
            val leafletHtml = remember(styleKey) {
                buildLeafletHtml(
                    lat = viewLat,
                    lon = viewLon,
                    userLat = userLat,
                    userLon = userLon,
                    zoom = webZoomLevel,
                    hueDeg = hueDeg,
                    hexColor = hexColor,
                    isStyle76 = isFallout76,
                    nightMode = palette.isNightMode,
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
                            PipMapJsBridge(mainHandler) { tapLat, tapLon ->
                                onSetDestination(tapLat, tapLon)
                            },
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
                        loadedStyleKey = styleKey
                        loadDataWithBaseURL("https://unpkg.com", leafletHtml, "text/html", "UTF-8", null)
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
                    if (loadedStyleKey != styleKey) {
                        loadedStyleKey = styleKey
                        webView.loadDataWithBaseURL("https://unpkg.com", leafletHtml, "text/html", "UTF-8", null)
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )

            if (!isFallout76) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val step = 36.dp.toPx()
                    var gx = cx % step
                    while (gx < size.width) {
                        drawLine(primary.copy(alpha = 0.14f), Offset(gx, 0f), Offset(gx, size.height), 1f)
                        gx += step
                    }
                    var gy = cy % step
                    while (gy < size.height) {
                        drawLine(primary.copy(alpha = 0.14f), Offset(0f, gy), Offset(size.width, gy), 1f)
                        gy += step
                    }
                    val radarR = size.minDimension * 0.36f
                    drawCircle(primary.copy(alpha = 0.32f), radius = radarR, center = Offset(cx, cy), style = Stroke(1.2.dp.toPx()))
                    drawCircle(primary.copy(alpha = 0.2f), radius = radarR * 0.5f, center = Offset(cx, cy), style = Stroke(1.dp.toPx()))
                    rotate(degrees = sweepAngle, pivot = Offset(cx, cy)) {
                        drawLine(primary.copy(alpha = 0.45f), Offset(cx, cy), Offset(cx + radarR, cy), 1.5.dp.toPx())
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
                    text = (if (isFallout76) "FO76 · Z$webZoomLevel" else "FO3 · Z$webZoomLevel") + " · TOCA PARA DESTINO",
                    style = MaterialTheme.typography.labelSmall,
                    color = primary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                )
            }
        } else {
            val ctx = LocalContext.current
            val preferredZoom = state.mapWebZoom.coerceIn(6, 15)
            // Find the best zoom level with cached tiles around viewLat/viewLon (preferring detailed or Venezuela region zooms)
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

            val tileTintFilter = remember(primary, isFallout76) {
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
                        "OSM OFFLINE Z$offlineZoom (${cachedTiles.size} TILES) · TOCA PARA DESTINO"
                    } else {
                        "RADAR OFFLINE (${state.mapStyle.label}) · TOCA PARA MARCAR DESTINO"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.bright,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                )
            }
        }
    }

    // Destination + Real OSRM Route + Google Maps Panel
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
                "Toca cualquier punto del mapa o busca un lugar arriba para fijar tu DESTINO."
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

    // Dual Offline Tile Downloader (Venezuela Country Z6-10 + Detailed Zone Z11-15) + Cache MB + Clear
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

    // Moto Mode / Live Tachometer Quick Launch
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

    // Live GPS Coordinates Card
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

private fun buildLeafletHtml(
    lat: Double,
    lon: Double,
    userLat: Double,
    userLon: Double,
    zoom: Int,
    hueDeg: Int,
    hexColor: String,
    isStyle76: Boolean,
    nightMode: Boolean,
): String {
    val brightMult = if (nightMode) 0.55 else 1.0
    val filterCss = if (isStyle76) {
        "grayscale(68%) invert(90%) sepia(82%) hue-rotate(${(hueDeg - 18 + 360) % 360}deg) saturate(195%) brightness(${"%.2f".format(0.84 * brightMult)}) contrast(1.42)"
    } else {
        "grayscale(100%) invert(100%) sepia(100%) hue-rotate(${hueDeg}deg) saturate(580%) brightness(${"%.2f".format(0.74 * brightMult)}) contrast(2.55)"
    }
    val tileUrl = if (isStyle76) {
        "https://{s}.tile.opentopomap.org/{z}/{x}/{y}.png"
    } else {
        "https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
    }
    val fallbackUrl = "https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
    val extraLayers = if (isStyle76) {
        """
        var zoneOuter = L.circle([$userLat, $userLon], {
          radius: 1100, color: '$hexColor', weight: 1.5, dashArray: '6,6', fillColor: '$hexColor', fillOpacity: 0.06
        }).addTo(map);
        var zoneInner = L.circle([$userLat, $userLon], {
          radius: 420, color: '$hexColor', weight: 1.8, fillColor: '$hexColor', fillOpacity: 0.10
        }).addTo(map);
        """
    } else {
        """
        var zoneOuter = L.circle([$userLat, $userLon], {
          radius: 700, color: '$hexColor', weight: 1.2, dashArray: '4,6', fillOpacity: 0.0
        }).addTo(map);
        var zoneInner = null;
        """
    }

    return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no"/>
          <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css"/>
          <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
          <style>
            html, body, #map { margin:0; padding:0; width:100%; height:100%; background:${if (isStyle76) "#061009" else "#000000"}; }
            .leaflet-tile-pane { filter: $filterCss; }
            .leaflet-control-attribution { display:none !important; }
            .leaflet-control-zoom { display:none !important; }
          </style>
        </head>
        <body>
          <div id="map"></div>
          <script>
            try {
              var map = L.map('map', { zoomControl: false, attributionControl: false }).setView([$lat, $lon], $zoom);
              var mainTiles = L.tileLayer('$tileUrl', { maxZoom: 19 }).addTo(map);
              var fallbackAdded = false;
              mainTiles.on('tileerror', function() {
                if (!fallbackAdded && '$tileUrl' !== '$fallbackUrl') {
                  fallbackAdded = true;
                  L.tileLayer('$fallbackUrl', { maxZoom: 19 }).addTo(map);
                }
              });
              var userMarker = L.circleMarker([$userLat, $userLon], {
                radius: 8, color: '$hexColor', fillColor: '$hexColor', fillOpacity: 0.9
              }).addTo(map).bindPopup('PIP-BOY GPS');
              var destMarker = null;
              var routeLine = null;
              $extraLayers

              map.on('click', function(e) {
                if (typeof PipAndroidBridge !== 'undefined') {
                  PipAndroidBridge.onMapTap(e.latlng.lat, e.latlng.lng);
                }
              });

              window.pipSetView = function(nLat, nLon, nZoom) {
                if (typeof map !== 'undefined') {
                  map.setView([nLat, nLon], nZoom || map.getZoom(), { animate: true });
                }
              };
              window.pipUpdateMarker = function(uLat, uLon) {
                if (typeof userMarker !== 'undefined') { userMarker.setLatLng([uLat, uLon]); }
                if (typeof zoneOuter !== 'undefined' && zoneOuter) { zoneOuter.setLatLng([uLat, uLon]); }
                if (typeof zoneInner !== 'undefined' && zoneInner) { zoneInner.setLatLng([uLat, uLon]); }
              };
              window.pipSetDestination = function(dLat, dLon, dLabel) {
                if (typeof map === 'undefined') return;
                if (destMarker) {
                  destMarker.setLatLng([dLat, dLon]).setPopupContent(dLabel || 'DESTINO');
                } else {
                  destMarker = L.circleMarker([dLat, dLon], {
                    radius: 9, color: '$hexColor', weight: 2.5, fillColor: '#000000', fillOpacity: 0.85
                  }).addTo(map).bindPopup(dLabel || 'DESTINO');
                }
              };
              window.pipClearDestination = function() {
                if (destMarker && typeof map !== 'undefined') {
                  map.removeLayer(destMarker);
                  destMarker = null;
                }
                if (routeLine && typeof map !== 'undefined') {
                  map.removeLayer(routeLine);
                  routeLine = null;
                }
              };
              window.pipSetRoute = function(coords) {
                if (typeof map === 'undefined') return;
                if (routeLine) {
                  map.removeLayer(routeLine);
                  routeLine = null;
                }
                if (coords && coords.length >= 2) {
                  routeLine = L.polyline(coords, {
                    color: '$hexColor',
                    weight: 4.5,
                    opacity: 0.95
                  }).addTo(map);
                  map.fitBounds(routeLine.getBounds(), { padding: [24, 24] });
                }
              };
            } catch(e) { document.body.innerHTML = ''; }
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
