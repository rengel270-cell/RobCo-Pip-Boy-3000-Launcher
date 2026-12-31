package com.example.ui.screens

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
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
import com.example.ui.theme.LocalPipPalette
import java.util.Locale

private const val MOBILE_CHROME_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 15; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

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
    reloadTick: Int,
    forceEmbedMode: Boolean,
    onStatusChanged: (String) -> Unit,
    onOpenNativeGmaps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary

    var gmapsWebView by remember { mutableStateOf<WebView?>(null) }
    var pageReadyTick by remember { mutableIntStateOf(0) }
    var lastLoadedGpsFix by remember { mutableStateOf(hasRealGpsFix) }
    var lastRecenterTick by remember { mutableIntStateOf(recenterTick) }
    var lastReloadTick by remember { mutableIntStateOf(reloadTick) }
    var lastEmbedMode by remember { mutableStateOf(forceEmbedMode) }
    // 0 = direct www.google.com/maps/@lat,lng,16z, 1 = 2D embed fallback, 2 = native fallback card
    var renderAttempt by remember { mutableIntStateOf(if (forceEmbedMode) 1 else 0) }

    val primaryUrl = remember(userLat, userLon) {
        String.format(Locale.US, "https://www.google.com/maps/@%.6f,%.6f,16z", userLat, userLon)
    }
    val embedUrl = remember(userLat, userLon) {
        String.format(Locale.US, "https://maps.google.com/maps?q=%.6f,%.6f&z=16&t=m&hl=es&output=embed", userLat, userLon)
    }
    val activeUrl = if (forceEmbedMode || renderAttempt >= 1) embedUrl else primaryUrl

    LaunchedEffect(forceEmbedMode) {
        if (forceEmbedMode != lastEmbedMode) {
            lastEmbedMode = forceEmbedMode
            renderAttempt = if (forceEmbedMode) 1 else 0
            onStatusChanged("CARGANDO GOOGLE MAPS...")
            gmapsWebView?.let { wv -> runCatching { wv.loadUrl(activeUrl) } }
        }
    }

    LaunchedEffect(recenterTick, reloadTick, hasRealGpsFix, renderAttempt) {
        if (renderAttempt >= 2) return@LaunchedEffect
        val wv = gmapsWebView ?: return@LaunchedEffect
        val shouldReload =
            recenterTick != lastRecenterTick ||
                reloadTick != lastReloadTick ||
                (!lastLoadedGpsFix && hasRealGpsFix)
        if (shouldReload) {
            lastRecenterTick = recenterTick
            lastReloadTick = reloadTick
            lastLoadedGpsFix = hasRealGpsFix
            onStatusChanged("CARGANDO GOOGLE MAPS...")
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
                    text = "ERROR DE CARGA EN WEBVIEW",
                    style = MaterialTheme.typography.titleSmall,
                    color = primary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "No se pudo iniciar la vista web interactiva de Google Maps. Reintenta en modo Embed o abre la app nativa.",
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
                        onClick = {
                            renderAttempt = 1
                            onStatusChanged("CARGANDO GOOGLE MAPS...")
                        },
                        border = BorderStroke(1.dp, primary),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("RECARGAR WEB", style = MaterialTheme.typography.labelSmall)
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
                        Text("ABRIR APP GMAPS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        return
    }

    key(renderAttempt) {
        AndroidView(
            factory = { ctx ->
                onStatusChanged("CARGANDO GOOGLE MAPS...")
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
                    settings.databaseEnabled = true
                    @Suppress("DEPRECATION")
                    settings.setGeolocationEnabled(true)
                    settings.loadsImagesAutomatically = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.builtInZoomControls = false
                    settings.displayZoomControls = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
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
                            val url = request?.url ?: return false
                            val scheme = url.scheme?.lowercase(Locale.ROOT) ?: return true
                            if (scheme != "http" && scheme != "https") {
                                // Block automatic intent:// or geo: hijacks inside preview
                                return true
                            }
                            val host = url.host?.lowercase(Locale.ROOT).orEmpty()
                            // Allow navigation within *.google.com/maps and supporting Google domains
                            val isGoogleAllowed = host.contains("google.com") ||
                                host.contains("gstatic.com") ||
                                host.contains("googleusercontent.com")
                            return !isGoogleAllowed
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            pageReadyTick++
                            onStatusChanged(
                                if (renderAttempt >= 1 || forceEmbedMode) {
                                    "GOOGLE MAPS EMBED LISTO"
                                } else {
                                    "GOOGLE MAPS LISTO"
                                },
                            )
                            runCatching {
                                view?.evaluateJavascript(buildGmapsCssFilterJs(greenFilterOn, hueDeg, nightMode), null)
                            }
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?,
                        ) {
                            if (request?.isForMainFrame == true) {
                                onStatusChanged("ERROR DE CARGA")
                                if (renderAttempt == 0) {
                                    renderAttempt = 1
                                    view?.loadUrl(embedUrl)
                                }
                            }
                        }

                        override fun onRenderProcessGone(
                            view: WebView?,
                            detail: RenderProcessGoneDetail?,
                        ): Boolean {
                            gmapsWebView = null
                            destroyWebViewSafely(view)
                            onStatusChanged("ERROR DE CARGA")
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

private fun destroyWebViewSafely(view: WebView?) {
    if (view == null) return
    runCatching {
        view.stopLoading()
        (view.parent as? ViewGroup)?.removeView(view)
        view.removeAllViews()
        view.destroy()
    }
}
