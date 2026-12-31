package com.example.ui.screens

import android.annotation.SuppressLint
import android.os.Handler
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.MapPoi
import com.example.data.MapVisualStyle
import com.example.data.MapWaypoint
import com.example.data.RoutePoint
import com.example.system.OfflineMapHelper
import com.example.ui.theme.LocalPipPalette
import java.io.ByteArrayInputStream
import java.io.FileInputStream
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

private const val MOBILE_CHROME_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 15; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

private class PipMapJsBridge(
    private val mainHandler: Handler,
    private val onLongPressLatLon: (Double, Double) -> Unit,
    private val onViewport: (Double, Double, Double, Double, Int) -> Unit,
    private val onNavigatePoi: (Double, Double, String) -> Unit,
) {
    @JavascriptInterface
    fun onMapLongPress(lat: Double, lon: Double) {
        mainHandler.post { onLongPressLatLon(lat, lon) }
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

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun GoogleMapsWebViewport(
    userLat: Double,
    userLon: Double,
    hasRealGpsFix: Boolean,
    greenFilterOn: Boolean,
    hueDeg: Int,
    nightMode: Boolean,
    amoledSleepGuardEnabled: Boolean,
    recenterTick: Int,
    onOpenNativeGmaps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary

    var gmapsWebView by remember { mutableStateOf<WebView?>(null) }
    var pageReadyTick by remember { mutableIntStateOf(0) }
    var lastLoadedGpsFix by remember { mutableStateOf(hasRealGpsFix) }
    var lastRecenterTick by remember { mutableIntStateOf(recenterTick) }
    // 0 = full Google Maps Web (hardware), 1 = lightweight 2D embed (software layer), 2 = native fallback card
    var renderAttempt by remember { mutableIntStateOf(0) }

    val primaryUrl = remember(userLat, userLon) {
        String.format(Locale.US, "https://www.google.com/maps/@%.6f,%.6f,16z", userLat, userLon)
    }
    val software2dUrl = remember(userLat, userLon) {
        String.format(Locale.US, "https://maps.google.com/maps?q=%.6f,%.6f&z=16&t=m&hl=es&output=embed", userLat, userLon)
    }
    val activeUrl = if (renderAttempt == 0) primaryUrl else software2dUrl

    LaunchedEffect(recenterTick, hasRealGpsFix, renderAttempt) {
        if (renderAttempt >= 2) return@LaunchedEffect
        val wv = gmapsWebView ?: return@LaunchedEffect
        val shouldReload = recenterTick != lastRecenterTick || (!lastLoadedGpsFix && hasRealGpsFix)
        if (shouldReload) {
            lastRecenterTick = recenterTick
            lastLoadedGpsFix = hasRealGpsFix
            runCatching { wv.loadUrl(activeUrl) }
        }
    }

    LaunchedEffect(greenFilterOn, hueDeg, nightMode, pageReadyTick, renderAttempt) {
        if (renderAttempt >= 2) return@LaunchedEffect
        val wv = gmapsWebView ?: return@LaunchedEffect
        runCatching {
            wv.evaluateJavascript(buildGmapsCssFilterJs(greenFilterOn, hueDeg, nightMode), null)
        }
    }

    if (renderAttempt >= 2) {
        Surface(
            color = Color.Black,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, primary),
            modifier = modifier.fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "VISTA WEB DETENIDA POR EL MOTOR GRÁFICO",
                    style = MaterialTheme.typography.titleSmall,
                    color = primary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "El renderizador Chromium WebView falló en este entorno gráfico. Puedes reintentar o abrir la app nativa de Google Maps.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.bright,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { renderAttempt = 1 },
                        border = BorderStroke(1.dp, primary),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("REINTENTAR", style = MaterialTheme.typography.labelSmall)
                    }
                    Button(
                        onClick = onOpenNativeGmaps,
                        colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                        modifier = Modifier
                            .weight(1.2f)
                            .height(48.dp),
                    ) {
                        Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ABRIR GMAPS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        return
    }

    key(renderAttempt) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    keepScreenOn = !amoledSleepGuardEnabled
                    if (renderAttempt >= 1) {
                        setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                    }
                    setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, false)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    @Suppress("DEPRECATION")
                    settings.setGeolocationEnabled(true)
                    settings.loadsImagesAutomatically = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.builtInZoomControls = false
                    settings.displayZoomControls = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    settings.userAgentString = MOBILE_CHROME_USER_AGENT
                    settings.cacheMode = WebSettings.LOAD_DEFAULT

                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                    setOnTouchListener { v, event ->
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_POINTER_DOWN ->
                                v.parent?.requestDisallowInterceptTouchEvent(true)
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                                v.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                        false
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onGeolocationPermissionsShowPrompt(
                            origin: String?,
                            callback: GeolocationPermissions.Callback?,
                        ) {
                            callback?.invoke(origin, true, false)
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            val scheme = request?.url?.scheme?.lowercase(Locale.ROOT) ?: return false
                            return scheme != "http" && scheme != "https"
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            pageReadyTick++
                            runCatching {
                                view?.evaluateJavascript(buildGmapsCssFilterJs(greenFilterOn, hueDeg, nightMode), null)
                            }
                        }

                        override fun onRenderProcessGone(
                            view: WebView?,
                            detail: RenderProcessGoneDetail?,
                        ): Boolean {
                            gmapsWebView = null
                            destroyWebViewSafely(view)
                            renderAttempt = (renderAttempt + 1).coerceAtMost(2)
                            return true
                        }
                    }

                    loadUrl(activeUrl)
                    gmapsWebView = this
                }
            },
            update = { webView ->
                gmapsWebView = webView
                webView.keepScreenOn = !amoledSleepGuardEnabled
            },
            onRelease = { webView ->
                gmapsWebView = null
                destroyWebViewSafely(webView)
            },
            modifier = modifier.fillMaxSize(),
        )
    }
}

private fun buildGmapsCssFilterJs(
    greenFilterOn: Boolean,
    hueDeg: Int,
    nightMode: Boolean,
): String {
    val filterValue = if (!greenFilterOn) {
        if (nightMode) "brightness(0.82)" else "none"
    } else {
        val brightness = if (nightMode) "0.62" else "0.84"
        "grayscale(100%) invert(94%) sepia(100%) hue-rotate(${hueDeg}deg) saturate(460%) brightness($brightness) contrast(1.38)"
    }
    return "(function(){ if(document && document.documentElement){ document.documentElement.style.filter = '$filterValue'; } })();"
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun OfflineLeafletWebViewport(
    mainHandler: Handler,
    viewLat: Double,
    viewLon: Double,
    userLat: Double,
    userLon: Double,
    webZoomLevel: Int,
    mapStyle: MapVisualStyle,
    greenFilterOn: Boolean,
    hueDeg: Int,
    hexColor: String,
    nightMode: Boolean,
    amoledSleepGuardEnabled: Boolean,
    isOnline: Boolean,
    explicitRecenterTick: Int,
    fitVenezuelaTick: Int,
    zoomDeltaTick: Int,
    pendingZoomDelta: Int,
    poiZoomTick: Int,
    mapFocusLat: Double?,
    mapFocusLon: Double?,
    destLat: Double?,
    destLon: Double?,
    destName: String?,
    routePoints: List<RoutePoint>,
    waypoints: List<MapWaypoint>,
    filteredPois: List<MapPoi>,
    onLongPressLatLon: (Double, Double) -> Unit,
    onViewportChanged: (Double, Double, Double, Double, Int) -> Unit,
    onNavigateToPoi: (Double, Double, String) -> Unit,
    onLeafletUnavailable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isWebHtmlLoaded by remember { mutableStateOf(false) }
    var useSoftwareLayer by remember { mutableStateOf(false) }

    LaunchedEffect(mapFocusLat, mapFocusLon, explicitRecenterTick, isWebHtmlLoaded, useSoftwareLayer) {
        if (isWebHtmlLoaded) {
            runCatching {
                if (mapFocusLat != null && mapFocusLon != null) {
                    webViewRef?.evaluateJavascript(
                        "window.pipFlyTo && window.pipFlyTo($mapFocusLat, $mapFocusLon, $webZoomLevel);",
                        null,
                    )
                } else if (explicitRecenterTick > 0) {
                    webViewRef?.evaluateJavascript(
                        "window.pipFlyTo && window.pipFlyTo($userLat, $userLon, 15);",
                        null,
                    )
                }
            }
        }
    }

    LaunchedEffect(fitVenezuelaTick, isWebHtmlLoaded) {
        if (isWebHtmlLoaded && fitVenezuelaTick > 0) {
            runCatching {
                webViewRef?.evaluateJavascript("window.pipFitVenezuela && window.pipFitVenezuela();", null)
            }
        }
    }

    LaunchedEffect(zoomDeltaTick, isWebHtmlLoaded) {
        if (isWebHtmlLoaded && zoomDeltaTick > 0 && pendingZoomDelta != 0) {
            runCatching {
                webViewRef?.evaluateJavascript("window.pipZoomBy && window.pipZoomBy($pendingZoomDelta);", null)
            }
        }
    }

    LaunchedEffect(poiZoomTick, isWebHtmlLoaded) {
        if (isWebHtmlLoaded && poiZoomTick > 0) {
            runCatching {
                webViewRef?.evaluateJavascript("window.pipZoomToPoi && window.pipZoomToPoi();", null)
            }
        }
    }

    LaunchedEffect(userLat, userLon, isWebHtmlLoaded) {
        if (isWebHtmlLoaded) {
            runCatching {
                webViewRef?.evaluateJavascript(
                    "window.pipUpdateMarker && window.pipUpdateMarker($userLat, $userLon);",
                    null,
                )
            }
        }
    }

    LaunchedEffect(mapStyle, greenFilterOn, hueDeg, hexColor, nightMode, isWebHtmlLoaded) {
        if (isWebHtmlLoaded) {
            runCatching {
                webViewRef?.evaluateJavascript(
                    "window.pipApplyVisualStyle && window.pipApplyVisualStyle('${mapStyle.name}', $greenFilterOn, $hueDeg, '$hexColor', $nightMode);",
                    null,
                )
            }
        }
    }

    LaunchedEffect(destLat, destLon, destName, routePoints, isWebHtmlLoaded, hexColor) {
        if (isWebHtmlLoaded) {
            runCatching {
                if (destLat != null && destLon != null) {
                    val safeLabel = JSONObject.quote(destName ?: "DESTINO")
                    webViewRef?.evaluateJavascript(
                        "window.pipSetDestination && window.pipSetDestination($destLat, $destLon, $safeLabel);",
                        null,
                    )
                } else {
                    webViewRef?.evaluateJavascript("window.pipClearDestination && window.pipClearDestination();", null)
                }
                val arr = JSONArray().apply {
                    routePoints.forEach { pt ->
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
    }

    LaunchedEffect(waypoints, userLat, userLon, hexColor, isWebHtmlLoaded) {
        if (isWebHtmlLoaded) {
            runCatching {
                val arr = JSONArray().apply {
                    waypoints.forEach { wp ->
                        val wLat = wp.lat ?: (userLat - wp.yNorm * 0.012)
                        val wLon = wp.lon ?: (userLon + wp.xNorm * 0.012)
                        put(
                            JSONObject().apply {
                                put("id", wp.id)
                                put("name", wp.name)
                                put("type", wp.type)
                                put("lat", wLat)
                                put("lon", wLon)
                            },
                        )
                    }
                }
                webViewRef?.evaluateJavascript("window.pipSetWaypoints && window.pipSetWaypoints($arr, '$hexColor');", null)
            }
        }
    }

    LaunchedEffect(filteredPois, greenFilterOn, hexColor, userLat, userLon, isWebHtmlLoaded) {
        if (isWebHtmlLoaded) {
            runCatching {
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
    }

    val baseHtml = remember {
        buildLeafletHtml(
            initLat = viewLat,
            initLon = viewLon,
            initUserLat = userLat,
            initUserLon = userLon,
            initZoom = webZoomLevel,
            initStyle = mapStyle,
            initGreenFilter = greenFilterOn,
            initHueDeg = hueDeg,
            initHexColor = hexColor,
            initNightMode = nightMode,
        )
    }

    key(useSoftwareLayer) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    keepScreenOn = !amoledSleepGuardEnabled
                    if (useSoftwareLayer) {
                        setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                    }
                    setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, false)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.builtInZoomControls = false
                    settings.displayZoomControls = false
                    settings.cacheMode = WebSettings.LOAD_CACHE_ELSE_NETWORK

                    setOnTouchListener { v, event ->
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_POINTER_DOWN ->
                                v.parent?.requestDisallowInterceptTouchEvent(true)
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                                v.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                        false
                    }

                    addJavascriptInterface(
                        PipMapJsBridge(
                            mainHandler = mainHandler,
                            onLongPressLatLon = onLongPressLatLon,
                            onViewport = onViewportChanged,
                            onNavigatePoi = onNavigateToPoi,
                        ),
                        "PipAndroidBridge",
                    )

                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): WebResourceResponse? {
                            val reqUrl = request?.url?.toString() ?: return null
                            val corsHeaders = mapOf("Access-Control-Allow-Origin" to "*")

                            val leafletAsset = OfflineMapHelper.findCachedLeafletAsset(ctx, reqUrl)
                            if (leafletAsset != null) {
                                return runCatching {
                                    WebResourceResponse(
                                        leafletAsset.second,
                                        "UTF-8",
                                        200,
                                        "OK",
                                        corsHeaders,
                                        FileInputStream(leafletAsset.first),
                                    )
                                }.getOrNull()
                            }

                            if (OfflineMapHelper.isMapTileUrl(reqUrl)) {
                                val cached = OfflineMapHelper.findCachedTileWithMime(
                                    context = ctx,
                                    url = reqUrl,
                                    allowFallbackToStreets = true,
                                )
                                return if (cached != null) {
                                    runCatching {
                                        WebResourceResponse(
                                            cached.second,
                                            null,
                                            200,
                                            "OK",
                                            corsHeaders,
                                            FileInputStream(cached.first),
                                        )
                                    }.getOrNull()
                                } else {
                                    WebResourceResponse(
                                        "image/png",
                                        null,
                                        200,
                                        "OK",
                                        corsHeaders,
                                        ByteArrayInputStream(OfflineMapHelper.EMPTY_TILE_PNG),
                                    )
                                }
                            }
                            return null
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            runCatching {
                                view?.evaluateJavascript("(function(){ return typeof L !== 'undefined' ? '1' : '0'; })()") { res ->
                                    if (res != null && res.contains("1")) {
                                        isWebHtmlLoaded = true
                                    } else if (!isOnline) {
                                        onLeafletUnavailable()
                                    } else {
                                        isWebHtmlLoaded = true
                                    }
                                }
                            }
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?,
                        ) {
                            if (request?.isForMainFrame == true) {
                                onLeafletUnavailable()
                            }
                        }

                        override fun onRenderProcessGone(
                            view: WebView?,
                            detail: RenderProcessGoneDetail?,
                        ): Boolean {
                            isWebHtmlLoaded = false
                            webViewRef = null
                            destroyWebViewSafely(view)
                            if (!useSoftwareLayer) {
                                // Retry once with software layer to avoid DRM rendernode / GPU driver crash
                                useSoftwareLayer = true
                            } else {
                                // Fall back seamlessly to native Compose Canvas reading filesDir/osm_tiles/
                                onLeafletUnavailable()
                            }
                            return true
                        }
                    }

                    loadDataWithBaseURL("https://unpkg.com", baseHtml, "text/html", "UTF-8", null)
                    webViewRef = this
                }
            },
            update = { webView ->
                webViewRef = webView
                webView.keepScreenOn = !amoledSleepGuardEnabled
            },
            onRelease = { webView ->
                isWebHtmlLoaded = false
                webViewRef = null
                destroyWebViewSafely(webView)
            },
            modifier = modifier.fillMaxSize(),
        )
    }
}

private fun destroyWebViewSafely(view: WebView?) {
    if (view == null) return
    runCatching {
        view.stopLoading()
        (view.parent as? ViewGroup)?.removeView(view)
        view.removeAllViews()
        view.destroy()
    }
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
            html, body, #map { margin:0; padding:0; width:100%; height:100%; background:#000000; touch-action:none; }
            .leaflet-control-attribution { display:none !important; }
            .leaflet-control-zoom { display:none !important; }
            .pip-poi-marker {
              display:flex; align-items:center; justify-content:center;
              border-radius:50%; color:#000000; font-weight:900; font-family:monospace;
              font-size:11px; border:2px solid #000000; box-shadow:0 0 6px rgba(0,0,0,0.85);
            }
            .pip-wp-marker {
              display:flex; align-items:center; justify-content:center;
              border-radius:6px; background:#000000; font-weight:900; font-family:monospace;
              font-size:11px; box-shadow:0 0 6px rgba(0,0,0,0.9);
            }
            .pip-cluster-marker {
              display:flex; align-items:center; justify-content:center; padding:0 6px;
              border-radius:16px; background:#050B07; font-weight:900; font-family:monospace;
              font-size:11px; box-shadow:0 0 8px rgba(0,0,0,0.8);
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
              if (typeof L === 'undefined') return;
              var map = L.map('map', {
                minZoom: 5,
                maxZoom: 20,
                dragging: true,
                touchZoom: true,
                doubleClickZoom: true,
                scrollWheelZoom: true,
                boxZoom: false,
                zoomControl: false,
                attributionControl: false
              }).setView([$initLat, $initLon], $initZoom);

              var osmLayer = L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
                maxZoom: 20, maxNativeZoom: 19, keepBuffer: 4, updateWhenIdle: false
              });
              var satLayer = L.tileLayer('https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}', {
                maxZoom: 20, maxNativeZoom: 19, keepBuffer: 4, updateWhenIdle: false
              });
              var topoLayer = L.tileLayer('https://a.tile.opentopomap.org/{z}/{x}/{y}.png', {
                maxZoom: 20, maxNativeZoom: 17, keepBuffer: 4, updateWhenIdle: false
              });
              var allLayers = [osmLayer, satLayer, topoLayer];

              var poiGreenOn = $initGreenFilter;
              var poiHexColor = '$initHexColor';
              var curUserLat = $initUserLat;
              var curUserLon = $initUserLon;

              var zoneOuter = null;
              var zoneInner = null;
              var userHalo = L.circleMarker([$initUserLat, $initUserLon], {
                radius: 14, color: '#26FF6B', weight: 1.5, fillColor: '#26FF6B', fillOpacity: 0.18
              }).addTo(map);
              var userMarker = L.circleMarker([$initUserLat, $initUserLon], {
                radius: 7, color: '#FFFFFF', weight: 2, fillColor: '#38BDF8', fillOpacity: 1.0
              }).addTo(map).bindPopup('MI UBICACIÓN GPS');

              var destMarker = null;
              var routeLine = null;
              var waypointLayer = L.layerGroup().addTo(map);
              var poiLayer = L.layerGroup().addTo(map);
              var cachedPois = [];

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

              window.pipSetWaypoints = function(wps, hexCol) {
                waypointLayer.clearLayers();
                if (!wps || wps.length === 0) return;
                for (var i = 0; i < wps.length; i++) {
                  var w = wps[i];
                  var wIcon = L.divIcon({
                    className: '',
                    html: '<div class="pip-wp-marker" style="width:20px;height:20px;border:2px solid ' + hexCol + ';color:' + hexCol + ';">◆</div>',
                    iconSize: [20, 20],
                    iconAnchor: [10, 10]
                  });
                  var encName = encodeURIComponent(w.name);
                  var pop =
                    '<div class="pip-pop-title">' + escHtml(w.name) + '</div>' +
                    '<div class="pip-pop-sub">MARCADOR GUARDADO (' + escHtml(w.type) + ')</div>' +
                    '<button class="pip-pop-btn" onclick="window.pipNavPoi(' + w.lat + ',' + w.lon + ',\'' + encName + '\')">TRAZAR RUTA</button>';
                  L.marker([w.lat, w.lon], { icon: wIcon }).bindPopup(pop).addTo(waypointLayer);
                }
              };

              function renderPois() {
                poiLayer.clearLayers();
                if (!cachedPois || cachedPois.length === 0) return;

                var bounds = map.getBounds().pad(-0.04);
                var visible = [];
                for (var i = 0; i < cachedPois.length; i++) {
                  var p = cachedPois[i];
                  if (bounds.contains([p.lat, p.lon])) visible.push(p);
                }
                if (visible.length === 0) return;

                var zoom = map.getZoom();
                if (zoom < 14) {
                  var cellPx = 56;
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
                        html: '<div class="pip-cluster-marker" style="height:26px;min-width:34px;border:2px solid ' + cCol + ';color:' + cCol + ';">[+' + group.length + ']</div>',
                        iconSize: [38, 26],
                        iconAnchor: [19, 13]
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
                  for (var v = 0; v < visible.length; v++) addSinglePoiMarker(visible[v]);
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
                  '<button class="pip-pop-btn" onclick="window.pipNavPoi(' + p.lat + ',' + p.lon + ',\'' + encName + '\')">TRAZAR RUTA</button>';
                poiLayer.addLayer(L.marker([p.lat, p.lon], { icon: icon }).bindPopup(popHtml));
              }

              window.pipApplyVisualStyle = function(styleId, greenFilterOn, hueDeg, hexColor, nightMode) {
                poiGreenOn = greenFilterOn;
                poiHexColor = hexColor;
                for (var i = 0; i < allLayers.length; i++) {
                  if (map.hasLayer(allLayers[i])) map.removeLayer(allLayers[i]);
                }
                var targetBase = (styleId === 'SATELLITE') ? satLayer : (styleId === 'FALLOUT_76' ? topoLayer : osmLayer);
                targetBase.addTo(map);
                if (typeof targetBase.redraw === 'function') targetBase.redraw();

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
                userHalo.setStyle({ color: hexColor, fillColor: hexColor });
                userMarker.setStyle({ fillColor: greenFilterOn ? hexColor : '#38BDF8', color: greenFilterOn ? '#000000' : '#FFFFFF' });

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

              window.pipApplyVisualStyle('${initStyle.name}', $initGreenFilter, $initHueDeg, '$initHexColor', $initNightMode);

              function emitLongPress(latlng) {
                if (typeof PipAndroidBridge !== 'undefined') {
                  PipAndroidBridge.onMapLongPress(latlng.lat, latlng.lng);
                }
              }
              map.on('contextmenu', function(e) { emitLongPress(e.latlng); });

              var mapEl = document.getElementById('map');
              var holdTimer = null;
              var startX = 0, startY = 0;
              mapEl.addEventListener('touchstart', function(ev) {
                if (ev.touches.length !== 1) {
                  if (holdTimer) { clearTimeout(holdTimer); holdTimer = null; }
                  return;
                }
                startX = ev.touches[0].clientX;
                startY = ev.touches[0].clientY;
                var rect = mapEl.getBoundingClientRect();
                var pt = L.point(startX - rect.left, startY - rect.top);
                if (holdTimer) clearTimeout(holdTimer);
                holdTimer = setTimeout(function() {
                  holdTimer = null;
                  emitLongPress(map.containerPointToLatLng(pt));
                }, 580);
              }, { passive: true });
              mapEl.addEventListener('touchmove', function(ev) {
                if (!holdTimer) return;
                if (ev.touches.length !== 1) { clearTimeout(holdTimer); holdTimer = null; return; }
                var dx = Math.abs(ev.touches[0].clientX - startX);
                var dy = Math.abs(ev.touches[0].clientY - startY);
                if (dx > 10 || dy > 10) { clearTimeout(holdTimer); holdTimer = null; }
              }, { passive: true });
              mapEl.addEventListener('touchend', function() {
                if (holdTimer) { clearTimeout(holdTimer); holdTimer = null; }
              }, { passive: true });
              mapEl.addEventListener('touchcancel', function() {
                if (holdTimer) { clearTimeout(holdTimer); holdTimer = null; }
              }, { passive: true });

              var moveTimer = null;
              function notifyViewport() {
                renderPois();
                if (moveTimer) clearTimeout(moveTimer);
                moveTimer = setTimeout(function() {
                  if (typeof PipAndroidBridge !== 'undefined') {
                    var b = map.getBounds();
                    PipAndroidBridge.onViewportChanged(b.getSouth(), b.getWest(), b.getNorth(), b.getEast(), map.getZoom());
                  }
                }, 650);
              }
              map.on('moveend zoomend', notifyViewport);

              window.pipFitVenezuela = function() {
                map.fitBounds([[0.6, -73.4], [12.2, -59.8]], { padding: [12, 12], animate: true });
              };
              window.pipZoomToPoi = function() { map.setView(map.getCenter(), 14, { animate: true }); };
              window.pipZoomBy = function(delta) {
                var nz = Math.max(5, Math.min(20, map.getZoom() + delta));
                map.setZoom(nz, { animate: true });
              };
              window.pipFlyTo = function(nLat, nLon, nZoom) {
                map.flyTo([nLat, nLon], nZoom || map.getZoom(), { animate: true, duration: 0.65 });
              };
              window.pipUpdateMarker = function(uLat, uLon) {
                curUserLat = uLat;
                curUserLon = uLon;
                userHalo.setLatLng([uLat, uLon]);
                userMarker.setLatLng([uLat, uLon]);
                if (zoneOuter) zoneOuter.setLatLng([uLat, uLon]);
                if (zoneInner) zoneInner.setLatLng([uLat, uLon]);
              };
              window.pipSetDestination = function(dLat, dLon, dLabel) {
                if (destMarker) {
                  destMarker.setLatLng([dLat, dLon]).setPopupContent(dLabel || 'DESTINO');
                } else {
                  destMarker = L.circleMarker([dLat, dLon], {
                    radius: 9, color: poiHexColor, weight: 3, fillColor: '#000000', fillOpacity: 0.9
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
                  routeLine = L.polyline(coords, { color: poiHexColor, weight: 4.5, opacity: 0.95 }).addTo(map);
                  map.fitBounds(routeLine.getBounds(), { padding: [26, 26] });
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
