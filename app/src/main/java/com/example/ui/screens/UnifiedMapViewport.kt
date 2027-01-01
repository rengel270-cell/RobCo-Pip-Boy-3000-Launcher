package com.example.ui.screens

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Church
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Icecream
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPostOffice
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Toll
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MapPoi
import com.example.data.MapVisualStyle
import com.example.data.MapWaypoint
import com.example.data.PoiCategory
import com.example.data.RoutePoint
import com.example.system.MapCacheLayer
import com.example.system.OfflineMapHelper
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.LocalPipPalette
import java.util.Collections
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.tan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

data class GeoBounds(
    val north: Double,
    val south: Double,
    val east: Double,
    val west: Double,
)

private enum class PoiGlyphKind {
    MEDICAL_CROSS,
    PILL,
    SHIELD,
    FLAME,
    FUEL_PUMP,
    WRENCH,
    TOLL_BOOTH,
    BUS,
    SHOPPING_CART,
    SHOPPING_BAG,
    BANK_BILL,
    HAMMER,
    POST_OFFICE,
    CUTLERY,
    COFFEE_CUP,
    BAKERY,
    ICE_CREAM,
    BED,
    PARK_TREE,
    TOURISM_STAR,
    RADIO_ANTENNA,
    WIFI_HOTSPOT,
    WATER_WAVE,
    HOUSE,
    CHURCH,
    GRAVESTONE,
    SCHOOL,
}

private fun resolvePoiGlyph(poi: MapPoi): PoiGlyphKind {
    val sub = poi.subtype.lowercase(Locale.ROOT)
    return when {
        sub.contains("hospital") || sub.contains("clínica") || sub.contains("clinica") -> PoiGlyphKind.MEDICAL_CROSS
        sub.contains("farmacia") -> PoiGlyphKind.PILL
        sub.contains("policía") || sub.contains("policia") -> PoiGlyphKind.SHIELD
        sub.contains("bombero") -> PoiGlyphKind.FLAME

        sub.contains("servicio") || sub.contains("gasolin") -> PoiGlyphKind.FUEL_PUMP
        sub.contains("taller") || sub.contains("repuesto") || sub.contains("moto") || sub.contains("cauchera") || sub.contains("llanta") -> PoiGlyphKind.WRENCH
        sub.contains("bus") || sub.contains("terminal") || sub.contains("parada") -> PoiGlyphKind.BUS
        sub.contains("peaje") || sub.contains("redoma") || sub.contains("distribuidor") -> PoiGlyphKind.TOLL_BOOTH

        sub.contains("supermercado") || sub.contains("abasto") -> PoiGlyphKind.SHOPPING_CART
        sub.contains("comercial") || sub.contains("tienda") -> PoiGlyphKind.SHOPPING_BAG
        sub.contains("banco") || sub.contains("cajero") -> PoiGlyphKind.BANK_BILL
        sub.contains("ferreter") -> PoiGlyphKind.HAMMER
        sub.contains("correo") || sub.contains("encomienda") -> PoiGlyphKind.POST_OFFICE

        sub.contains("restaurante") || sub.contains("rápida") || sub.contains("rapida") -> PoiGlyphKind.CUTLERY
        sub.contains("cafeter") || sub.contains("café") || sub.contains("cafe") -> PoiGlyphKind.COFFEE_CUP
        sub.contains("panader") || sub.contains("pasteler") || sub.contains("confiter") || sub.contains("dulcer") -> PoiGlyphKind.BAKERY
        sub.contains("helader") -> PoiGlyphKind.ICE_CREAM

        sub.contains("hotel") || sub.contains("motel") || sub.contains("posada") -> PoiGlyphKind.BED
        sub.contains("parque") -> PoiGlyphKind.PARK_TREE
        sub.contains("turíst") || sub.contains("turist") || sub.contains("mirador") || sub.contains("plaza") -> PoiGlyphKind.TOURISM_STAR

        sub.contains("wi-fi") || sub.contains("wlan") || sub.contains("internet") -> PoiGlyphKind.WIFI_HOTSPOT
        sub.contains("emisora") || sub.contains("radio") || sub.contains("antena") || sub.contains("torre") || sub.contains("transmisor") || sub.contains("repetidora") -> PoiGlyphKind.RADIO_ANTENNA

        sub.contains("río") || sub.contains("rio") || sub.contains("agua") -> PoiGlyphKind.WATER_WAVE
        sub.contains("barrio") || sub.contains("urbaniz") || sub.contains("sector") -> PoiGlyphKind.HOUSE
        sub.contains("iglesia") || sub.contains("templo") -> PoiGlyphKind.CHURCH
        sub.contains("cementerio") -> PoiGlyphKind.GRAVESTONE
        sub.contains("escuela") || sub.contains("colegio") || sub.contains("universidad") -> PoiGlyphKind.SCHOOL

        else -> when (poi.category) {
            PoiCategory.SEGURIDAD -> PoiGlyphKind.MEDICAL_CROSS
            PoiCategory.COMBUSTIBLE_VIAS -> PoiGlyphKind.FUEL_PUMP
            PoiCategory.COMERCIOS -> PoiGlyphKind.SHOPPING_BAG
            PoiCategory.COMIDA_BEBIDA -> PoiGlyphKind.CUTLERY
            PoiCategory.ALOJAMIENTO_TURISMO -> PoiGlyphKind.TOURISM_STAR
            PoiCategory.RADIO_SENAL -> PoiGlyphKind.RADIO_ANTENNA
            PoiCategory.GEOGRAFIA_OTROS -> PoiGlyphKind.HOUSE
        }
    }
}

private fun vectorForGlyph(kind: PoiGlyphKind): ImageVector = when (kind) {
    PoiGlyphKind.MEDICAL_CROSS -> Icons.Filled.LocalHospital
    PoiGlyphKind.PILL -> Icons.Filled.Medication
    PoiGlyphKind.SHIELD -> Icons.Filled.Shield
    PoiGlyphKind.FLAME -> Icons.Filled.LocalFireDepartment
    PoiGlyphKind.FUEL_PUMP -> Icons.Filled.LocalGasStation
    PoiGlyphKind.WRENCH -> Icons.Filled.Build
    PoiGlyphKind.TOLL_BOOTH -> Icons.Filled.Toll
    PoiGlyphKind.BUS -> Icons.Filled.DirectionsBus
    PoiGlyphKind.SHOPPING_CART -> Icons.Filled.ShoppingCart
    PoiGlyphKind.SHOPPING_BAG -> Icons.Filled.ShoppingBag
    PoiGlyphKind.BANK_BILL -> Icons.Filled.AccountBalance
    PoiGlyphKind.HAMMER -> Icons.Filled.Handyman
    PoiGlyphKind.POST_OFFICE -> Icons.Filled.LocalPostOffice
    PoiGlyphKind.CUTLERY -> Icons.Filled.Restaurant
    PoiGlyphKind.COFFEE_CUP -> Icons.Filled.LocalCafe
    PoiGlyphKind.BAKERY -> Icons.Filled.BakeryDining
    PoiGlyphKind.ICE_CREAM -> Icons.Filled.Icecream
    PoiGlyphKind.BED -> Icons.Filled.Hotel
    PoiGlyphKind.PARK_TREE -> Icons.Filled.Park
    PoiGlyphKind.TOURISM_STAR -> Icons.Filled.Star
    PoiGlyphKind.RADIO_ANTENNA -> Icons.Filled.SettingsInputAntenna
    PoiGlyphKind.WIFI_HOTSPOT -> Icons.Filled.Wifi
    PoiGlyphKind.WATER_WAVE -> Icons.Filled.Waves
    PoiGlyphKind.HOUSE -> Icons.Filled.Home
    PoiGlyphKind.CHURCH -> Icons.Filled.Church
    PoiGlyphKind.GRAVESTONE -> Icons.Filled.Park // Custom Canvas silhouette drawn for GRAVESTONE
    PoiGlyphKind.SCHOOL -> Icons.Filled.School
}

private data class ClusterDrawItem(
    val centerPx: Offset,
    val lat: Double,
    val lon: Double,
    val count: Int,
    val color: Color,
)

private data class SinglePoiDrawItem(
    val centerPx: Offset,
    val poi: MapPoi,
    val color: Color,
    val glyph: PoiGlyphKind,
)

internal fun lonToTileXDouble(lon: Double, zoomInt: Int): Double {
    val n = 2.0.pow(zoomInt)
    return (lon + 180.0) / 360.0 * n
}

internal fun latToTileYDouble(lat: Double, zoomInt: Int): Double {
    val clamped = lat.coerceIn(-85.0511, 85.0511)
    val n = 2.0.pow(zoomInt)
    val rad = Math.toRadians(clamped)
    return (1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0 * n
}

internal fun tileXToLon(tileX: Double, zoomInt: Int): Double {
    val n = 2.0.pow(zoomInt)
    return ((tileX / n) * 360.0 - 180.0).coerceIn(-180.0, 180.0)
}

internal fun tileYToLat(tileY: Double, zoomInt: Int): Double {
    val n = 2.0.pow(zoomInt)
    val nPi = PI - 2.0 * PI * (tileY / n)
    return Math.toDegrees(atan(sinh(nPi))).coerceIn(-85.0, 85.0)
}

internal fun computeRectGeoBounds(
    centerLat: Double,
    centerLon: Double,
    zoomFloat: Float,
    rectWidthPx: Float,
    rectHeightPx: Float,
    baseTilePx: Float,
): GeoBounds {
    val zInt = floor(zoomFloat).toInt().coerceIn(5, 19)
    val scale = 2.0.pow((zoomFloat - zInt).toDouble())
    val tilePx = (baseTilePx * scale).coerceAtLeast(32.0)
    val cxTile = lonToTileXDouble(centerLon, zInt)
    val cyTile = latToTileYDouble(centerLat, zInt)
    val halfTileW = (rectWidthPx / 2.0) / tilePx
    val halfTileH = (rectHeightPx / 2.0) / tilePx
    return GeoBounds(
        north = tileYToLat(cyTile - halfTileH, zInt),
        south = tileYToLat(cyTile + halfTileH, zInt),
        west = tileXToLon(cxTile - halfTileW, zInt),
        east = tileXToLon(cxTile + halfTileW, zInt),
    )
}

@Composable
fun UnifiedSlippyMapViewport(
    centerLat: Double,
    centerLon: Double,
    zoomFloat: Float,
    userLat: Double,
    userLon: Double,
    mapStyle: MapVisualStyle,
    greenFilterOn: Boolean,
    isOnline: Boolean,
    cachedTileTick: Int,
    destLat: Double? = null,
    destLon: Double? = null,
    routePoints: List<RoutePoint> = emptyList(),
    waypoints: List<MapWaypoint> = emptyList(),
    filteredPois: List<MapPoi> = emptyList(),
    onUserExplore: (Double, Double, Float) -> Unit,
    onLongPressDestination: ((Double, Double) -> Unit)? = null,
    onNavigateToPoi: ((Double, Double, String) -> Unit)? = null,
    onViewportBoundsChanged: ((Double, Double, Double, Double, Int) -> Unit)? = null,
    onTileSaved: (() -> Unit)? = null,
    animationsActive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val scope = rememberCoroutineScope()
    val textMeasurer = rememberTextMeasurer()

    val baseTilePx = with(density) { 224.dp.toPx() }
    val layer = OfflineMapHelper.layerForStyle(mapStyle)
    val isFallout76 = mapStyle == MapVisualStyle.FALLOUT_76
    val isFallout3 = mapStyle == MapVisualStyle.FALLOUT_3

    val latestOnUserExplore by rememberUpdatedState(onUserExplore)
    val latestOnLongPress by rememberUpdatedState(onLongPressDestination)

    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var selectedPoi by remember { mutableStateOf<MapPoi?>(null) }
    var tileRedrawTick by remember { mutableIntStateOf(0) }

    // Memory tile LRU cache keyed cleanly by "${layerDir}/$z/$x/$y" or fallback file path
    val bitmapCache = remember { LruCache<String, ImageBitmap>(180) }
    val inFlightKeys = remember { Collections.synchronizedSet(HashSet<String>()) }
    val failedKeys = remember { Collections.synchronizedSet(HashSet<String>()) }

    // Reset failed cache keys on style/layer/online changes to guarantee clean reload
    LaunchedEffect(layer, isOnline, cachedTileTick) {
        failedKeys.clear()
        tileRedrawTick++
    }

    // Notify parent of visible bounds when camera settles
    LaunchedEffect(centerLat, centerLon, zoomFloat, viewportSize) {
        if (viewportSize.width > 0 && viewportSize.height > 0) {
            val bounds = computeRectGeoBounds(
                centerLat = centerLat,
                centerLon = centerLon,
                zoomFloat = zoomFloat,
                rectWidthPx = viewportSize.width.toFloat(),
                rectHeightPx = viewportSize.height.toFloat(),
                baseTilePx = baseTilePx,
            )
            onViewportBoundsChanged?.invoke(
                bounds.south,
                bounds.west,
                bounds.north,
                bounds.east,
                zoomFloat.roundToInt().coerceIn(5, 19),
            )
        }
    }

    val sweepAngle: Float
    val poiPulse: Float
    if (animationsActive) {
        val radarTransition = rememberInfiniteTransition(label = "unified_radar")
        sweepAngle = radarTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "unified_radar_sweep",
        ).value
        poiPulse = radarTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "poi_pulse",
        ).value
    } else {
        sweepAngle = 0f
        poiPulse = 0f
    }

    val glyphPainters: Map<PoiGlyphKind, VectorPainter> = PoiGlyphKind.entries.associateWith { kind ->
        rememberVectorPainter(image = vectorForGlyph(kind))
    }

    val tileTintFilter = remember(primary, isFallout76, isFallout3, greenFilterOn) {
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
                        0f, 0f, 0f, if (isFallout76) 0.80f else 0.72f, 0f,
                    ),
                ),
            )
        }
    }

    // Track local gesture values smoothly so continuous pan/pinch never lags
    var localLat by remember { mutableStateOf(centerLat) }
    var localLon by remember { mutableStateOf(centerLon) }
    var localZoom by remember { mutableFloatStateOf(zoomFloat) }
    LaunchedEffect(centerLat, centerLon, zoomFloat) {
        localLat = centerLat
        localLon = centerLon
        localZoom = zoomFloat
    }

    val zInt = floor(localZoom).toInt().coerceIn(5, 19)
    val scale = 2.0.pow((localZoom - zInt).toDouble())
    val tilePxFloat = (baseTilePx * scale).toFloat().coerceAtLeast(48f)
    val exactCenterTileX = lonToTileXDouble(localLon, zInt)
    val exactCenterTileY = latToTileYDouble(localLat, zInt)

    // Precompute visible POI clusters or individual POIs cleanly for both drawing and tap hit-testing
    val clusterResult = remember(
        filteredPois,
        localLat,
        localLon,
        localZoom,
        viewportSize,
        greenFilterOn,
        primary,
    ) {
        if (viewportSize.width <= 0 || viewportSize.height <= 0 || filteredPois.isEmpty()) {
            Pair(emptyList<ClusterDrawItem>(), emptyList<SinglePoiDrawItem>())
        } else {
            val w = viewportSize.width.toFloat()
            val h = viewportSize.height.toFloat()
            val cx = w / 2f
            val cy = h / 2f
            val padPx = with(density) { 10.dp.toPx() }

            val visible = ArrayList<Pair<MapPoi, Offset>>()
            for (poi in filteredPois) {
                val ptx = lonToTileXDouble(poi.lon, zInt)
                val pty = latToTileYDouble(poi.lat, zInt)
                val sx = cx + ((ptx - exactCenterTileX) * tilePxFloat).toFloat()
                val sy = cy + ((pty - exactCenterTileY) * tilePxFloat).toFloat()
                if (sx in padPx..(w - padPx) && sy in padPx..(h - padPx)) {
                    visible.add(poi to Offset(sx, sy))
                }
            }

            if (localZoom < 14f) {
                val cellPx = with(density) { 54.dp.toPx() }
                val buckets = HashMap<Long, MutableList<Pair<MapPoi, Offset>>>()
                visible.forEach { entry ->
                    val gx = floor(entry.second.x / cellPx).toLong()
                    val gy = floor(entry.second.y / cellPx).toLong()
                    val key = (gx shl 32) xor (gy and 0xffffffffL)
                    buckets.getOrPut(key) { mutableListOf() }.add(entry)
                }
                val clusters = ArrayList<ClusterDrawItem>()
                val singles = ArrayList<SinglePoiDrawItem>()
                buckets.values.forEach { group ->
                    if (group.size >= 2) {
                        var sumX = 0f
                        var sumY = 0f
                        var sumLat = 0.0
                        var sumLon = 0.0
                        group.forEach { (p, pt) ->
                            sumX += pt.x
                            sumY += pt.y
                            sumLat += p.lat
                            sumLon += p.lon
                        }
                        val firstColor = if (greenFilterOn) {
                            primary
                        } else {
                            runCatching {
                                Color(android.graphics.Color.parseColor(group[0].first.category.colorHex))
                            }.getOrDefault(primary)
                        }
                        clusters.add(
                            ClusterDrawItem(
                                centerPx = Offset(sumX / group.size, sumY / group.size),
                                lat = sumLat / group.size,
                                lon = sumLon / group.size,
                                count = group.size,
                                color = firstColor,
                            ),
                        )
                    } else {
                        val (p, pt) = group[0]
                        val col = if (greenFilterOn) {
                            primary
                        } else {
                            runCatching {
                                Color(android.graphics.Color.parseColor(p.category.colorHex))
                            }.getOrDefault(primary)
                        }
                        singles.add(SinglePoiDrawItem(pt, p, col, resolvePoiGlyph(p)))
                    }
                }
                Pair(clusters, singles)
            } else {
                val capped = visible.take(140).map { (p, pt) ->
                    val col = if (greenFilterOn) {
                        primary
                    } else {
                        runCatching {
                            Color(android.graphics.Color.parseColor(p.category.colorHex))
                        }.getOrDefault(primary)
                    }
                    SinglePoiDrawItem(pt, p, col, resolvePoiGlyph(p))
                }
                Pair(emptyList(), capped)
            }
        }
    }
    val clusters = clusterResult.first
    val singlePois = clusterResult.second
    val latestClusters by rememberUpdatedState(clusters)
    val latestSinglePois by rememberUpdatedState(singlePois)

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(if (greenFilterOn) AmoledBlack else Color(0xFF141B17))
            .onSizeChanged { viewportSize = it },
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val curZoom = localZoom
                        val zoomDelta = if (zoom != 1f) (ln(zoom.toDouble()) / ln(2.0)).toFloat() else 0f
                        val nextZoom = (curZoom + zoomDelta).coerceIn(5f, 19f)
                        val curZInt = floor(curZoom).toInt().coerceIn(5, 19)
                        val curScale = 2.0.pow((curZoom - curZInt).toDouble())
                        val curTilePx = (baseTilePx * curScale).toFloat().coerceAtLeast(48f)

                        val curTileX = lonToTileXDouble(localLon, curZInt) - (pan.x / curTilePx)
                        val curTileY = latToTileYDouble(localLat, curZInt) - (pan.y / curTilePx)
                        val nextLon = tileXToLon(curTileX, curZInt)
                        val nextLat = tileYToLat(curTileY, curZInt)

                        localLat = nextLat
                        localLon = nextLon
                        localZoom = nextZoom
                        latestOnUserExplore(nextLat, nextLon, nextZoom)
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { tapOffset ->
                            val hitCluster = latestClusters.firstOrNull { cl ->
                                val dx = tapOffset.x - cl.centerPx.x
                                val dy = tapOffset.y - cl.centerPx.y
                                (dx * dx + dy * dy) <= (28.dp.toPx() * 28.dp.toPx())
                            }
                            if (hitCluster != null) {
                                val nextZoom = (localZoom + 2f).coerceIn(5f, 19f)
                                localLat = hitCluster.lat
                                localLon = hitCluster.lon
                                localZoom = nextZoom
                                latestOnUserExplore(hitCluster.lat, hitCluster.lon, nextZoom)
                                selectedPoi = null
                                return@detectTapGestures
                            }
                            val hitPoi = latestSinglePois.firstOrNull { sp ->
                                val dx = tapOffset.x - sp.centerPx.x
                                val dy = tapOffset.y - sp.centerPx.y
                                (dx * dx + dy * dy) <= (24.dp.toPx() * 24.dp.toPx())
                            }
                            selectedPoi = hitPoi?.poi
                        },
                        onLongPress = { offset ->
                            if (latestOnLongPress != null) {
                                val curZInt = floor(localZoom).toInt().coerceIn(5, 19)
                                val curScale = 2.0.pow((localZoom - curZInt).toDouble())
                                val curTilePx = (baseTilePx * curScale).toFloat().coerceAtLeast(48f)
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val tapTileX = lonToTileXDouble(localLon, curZInt) + (offset.x - cx) / curTilePx
                                val tapTileY = latToTileYDouble(localLat, curZInt) + (offset.y - cy) / curTilePx
                                val tapLon = tileXToLon(tapTileX, curZInt)
                                val tapLat = tileYToLat(tapTileY, curZInt)
                                latestOnLongPress?.invoke(tapLat, tapLon)
                            }
                        },
                    )
                },
        ) {
            // Read tick so Compose invalidates cleanly when background tiles arrive
            @Suppress("UNUSED_VARIABLE")
            val tickSnapshot = tileRedrawTick

            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f

            fun latLonToOffset(pLat: Double, pLon: Double): Offset {
                val ptx = lonToTileXDouble(pLon, zInt)
                val pty = latToTileYDouble(pLat, zInt)
                return Offset(
                    cx + ((ptx - exactCenterTileX) * tilePxFloat).toFloat(),
                    cy + ((pty - exactCenterTileY) * tilePxFloat).toFloat(),
                )
            }

            // 1. Subtle tactical background grid so screen is never featureless black
            val bgGridStep = 34.dp.toPx()
            var bgX = cx % bgGridStep
            while (bgX < w) {
                drawLine(primary.copy(alpha = 0.08f), Offset(bgX, 0f), Offset(bgX, h), 1f)
                bgX += bgGridStep
            }
            var bgY = cy % bgGridStep
            while (bgY < h) {
                drawLine(primary.copy(alpha = 0.08f), Offset(0f, bgY), Offset(w, bgY), 1f)
                bgY += bgGridStep
            }

            // 2. Render Slippy Tiles with Instant Parent-Zoom Fallback + Background Online Download
            val centerTileXInt = floor(exactCenterTileX).toInt()
            val centerTileYInt = floor(exactCenterTileY).toInt()
            val fracX = (exactCenterTileX - centerTileXInt).toFloat()
            val fracY = (exactCenterTileY - centerTileYInt).toFloat()
            val tilePxInt = tilePxFloat.roundToInt().coerceAtLeast(32)
            val colsHalf = ceil((w / 2f) / tilePxFloat).toInt() + 1
            val rowsHalf = ceil((h / 2f) / tilePxFloat).toInt() + 1
            val maxIdx = (1 shl zInt) - 1

            for (dx in -colsHalf..colsHalf) {
                for (dy in -rowsHalf..rowsHalf) {
                    val tx = centerTileXInt + dx
                    val ty = centerTileYInt + dy
                    if (tx !in 0..maxIdx || ty !in 0..maxIdx) continue

                    val left = (cx + (dx - fracX) * tilePxFloat).roundToInt()
                    val top = (cy + (dy - fracY) * tilePxFloat).roundToInt()
                    val exactKey = "${layer.dirName}/$zInt/$tx/$ty"
                    val cachedExact = bitmapCache.get(exactKey)

                    if (cachedExact != null) {
                        drawImage(
                            image = cachedExact,
                            dstOffset = IntOffset(left, top),
                            dstSize = IntSize(tilePxInt + 1, tilePxInt + 1),
                            colorFilter = tileTintFilter,
                        )
                    } else {
                        // Try exact disk or lower-zoom fallback tile synchronously
                        val hit = OfflineMapHelper.findTileWithFallback(ctx, layer, zInt, tx, ty)
                        val isExactDisk = hit != null && hit.sourceZoom == zInt && hit.file.parentFile?.parentFile?.parentFile?.name == layer.dirName

                        if (hit != null) {
                            val fileKey = "file:${hit.file.absolutePath}"
                            val bmp = bitmapCache.get(fileKey) ?: run {
                                BitmapFactory.decodeFile(hit.file.absolutePath)?.asImageBitmap()?.also { decoded ->
                                    bitmapCache.put(fileKey, decoded)
                                    if (isExactDisk) bitmapCache.put(exactKey, decoded)
                                }
                            }
                            if (bmp != null) {
                                if (hit.sourceZoom == zInt) {
                                    drawImage(
                                        image = bmp,
                                        dstOffset = IntOffset(left, top),
                                        dstSize = IntSize(tilePxInt + 1, tilePxInt + 1),
                                        colorFilter = tileTintFilter,
                                    )
                                } else {
                                    // Crop & upscale parent lower-zoom tile seamlessly
                                    val dz = zInt - hit.sourceZoom
                                    val subGrid = 1 shl dz
                                    val subX = (tx - (hit.parentX shl dz)).coerceIn(0, subGrid - 1)
                                    val subY = (ty - (hit.parentY shl dz)).coerceIn(0, subGrid - 1)
                                    val srcW = (bmp.width / subGrid.toFloat()).coerceAtLeast(1f)
                                    val srcH = (bmp.height / subGrid.toFloat()).coerceAtLeast(1f)
                                    drawImage(
                                        image = bmp,
                                        srcOffset = IntOffset((subX * srcW).toInt(), (subY * srcH).toInt()),
                                        srcSize = IntSize(ceil(srcW).toInt().coerceAtLeast(1), ceil(srcH).toInt().coerceAtLeast(1)),
                                        dstOffset = IntOffset(left, top),
                                        dstSize = IntSize(tilePxInt + 1, tilePxInt + 1),
                                        colorFilter = tileTintFilter,
                                    )
                                }
                            }
                        }

                        // If exact tile for current layer is missing & device is online, fetch into filesDir/osm_tiles/
                        if (!isExactDisk && isOnline && exactKey !in failedKeys && inFlightKeys.add(exactKey)) {
                            scope.launch(Dispatchers.IO) {
                                val fetched = OfflineMapHelper.fetchSingleTileToDisk(ctx, layer, zInt, tx, ty)
                                inFlightKeys.remove(exactKey)
                                if (fetched != null) {
                                    val decoded = BitmapFactory.decodeFile(fetched.absolutePath)?.asImageBitmap()
                                    if (decoded != null) {
                                        bitmapCache.put(exactKey, decoded)
                                        bitmapCache.put("file:${fetched.absolutePath}", decoded)
                                        tileRedrawTick++
                                        onTileSaved?.invoke()
                                    } else {
                                        failedKeys.add(exactKey)
                                    }
                                } else {
                                    failedKeys.add(exactKey)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Fallout-style tactical overlays (rings + sweep ONLY when green filter active in Fallout styles)
            if (greenFilterOn && (isFallout3 || isFallout76)) {
                val radius = size.minDimension * 0.42f
                val ringCount = if (isFallout76) 4 else 2
                for (ring in 1..ringCount) {
                    drawCircle(
                        color = primary.copy(alpha = if (isFallout76) 0.30f else 0.22f),
                        radius = radius * (ring / ringCount.toFloat()),
                        center = Offset(cx, cy),
                        style = Stroke(width = if (isFallout76 && ring % 2 == 0) 1.8.dp.toPx() else 1.1.dp.toPx()),
                    )
                }
                rotate(degrees = sweepAngle, pivot = Offset(cx, cy)) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            0f to Color.Transparent,
                            0.76f to Color.Transparent,
                            1f to primary.copy(alpha = 0.24f),
                            center = Offset(cx, cy),
                        ),
                        startAngle = 0f,
                        sweepAngle = 50f,
                        useCenter = true,
                        topLeft = Offset(cx - radius, cy - radius),
                        size = Size(radius * 2f, radius * 2f),
                    )
                }
            }

            // 4. OSRM Route Polyline
            if (routePoints.size >= 2) {
                val routePath = Path()
                routePoints.forEachIndexed { idx, pt ->
                    val pos = latLonToOffset(pt.lat, pt.lon)
                    if (idx == 0) routePath.moveTo(pos.x, pos.y) else routePath.lineTo(pos.x, pos.y)
                }
                drawPath(
                    path = routePath,
                    color = Color.Black.copy(alpha = 0.65f),
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawPath(
                    path = routePath,
                    color = primary,
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            // 5. Saved Markers (Viewport-culled)
            val wpMargin = 10.dp.toPx()
            waypoints.forEach { wp ->
                val wLat = wp.lat ?: (userLat - wp.yNorm * 0.012)
                val wLon = wp.lon ?: (userLon + wp.xNorm * 0.012)
                val wPos = latLonToOffset(wLat, wLon)
                if (wPos.x in wpMargin..(w - wpMargin) && wPos.y in wpMargin..(h - wpMargin)) {
                    val half = 6.5.dp.toPx()
                    val diamond = Path().apply {
                        moveTo(wPos.x, wPos.y - half)
                        lineTo(wPos.x + half, wPos.y)
                        lineTo(wPos.x, wPos.y + half)
                        lineTo(wPos.x - half, wPos.y)
                        close()
                    }
                    drawPath(diamond, color = Color.Black)
                    drawPath(diamond, color = palette.bright, style = Stroke(width = 2.dp.toPx()))
                }
            }

            // 6. Clustered & Single POIs with Real Category Icons + Subtle Pulse Animation
            singlePois.forEach { item ->
                val isSelected = selectedPoi?.id == item.poi.id
                val pulseScale = if (isSelected) 1f + 0.12f * sin(poiPulse * PI).toFloat() else 1f
                val badgeRadius = (if (isSelected) 13.dp else 11.5.dp).toPx() * pulseScale

                // Subtle radar pulse ring around active/selected POIs
                val haloExtra = if (isSelected) 10.dp.toPx() * poiPulse else 4.5.dp.toPx() * poiPulse
                val haloAlpha = if (isSelected) (1f - poiPulse) * 0.72f else (1f - poiPulse) * 0.28f
                drawCircle(
                    color = item.color.copy(alpha = haloAlpha),
                    radius = badgeRadius + haloExtra,
                    center = item.centerPx,
                    style = Stroke(width = if (isSelected) 2.dp.toPx() else 1.1.dp.toPx()),
                )

                // Compact circular dark terminal badge + colored/phosphor ring (~23-26dp)
                drawCircle(
                    color = AmoledBlack.copy(alpha = 0.92f),
                    radius = badgeRadius,
                    center = item.centerPx,
                )
                drawCircle(
                    color = item.color,
                    radius = badgeRadius,
                    center = item.centerPx,
                    style = Stroke(width = if (isSelected) 2.dp.toPx() else 1.4.dp.toPx()),
                )

                // Crisp vector/Canvas icon centered inside badge
                val iconSizePx = (if (isSelected) 14.dp else 12.5.dp).toPx() * pulseScale
                if (item.glyph == PoiGlyphKind.GRAVESTONE) {
                    drawGravestoneIcon(
                        center = item.centerPx,
                        sizePx = iconSizePx,
                        color = item.color,
                    )
                } else {
                    val painter = glyphPainters[item.glyph]
                    if (painter != null) {
                        translate(
                            left = item.centerPx.x - iconSizePx / 2f,
                            top = item.centerPx.y - iconSizePx / 2f,
                        ) {
                            with(painter) {
                                draw(
                                    size = Size(iconSizePx, iconSizePx),
                                    colorFilter = ColorFilter.tint(item.color),
                                )
                            }
                        }
                    }
                }
            }

            clusters.forEach { cl ->
                val pillW = 38.dp.toPx()
                val pillH = 22.dp.toPx()
                val topLeft = Offset(cl.centerPx.x - pillW / 2f, cl.centerPx.y - pillH / 2f)
                drawRoundRect(
                    color = cl.color.copy(alpha = (1f - poiPulse) * 0.24f),
                    topLeft = Offset(topLeft.x - 2.dp.toPx() * poiPulse, topLeft.y - 2.dp.toPx() * poiPulse),
                    size = Size(pillW + 4.dp.toPx() * poiPulse, pillH + 4.dp.toPx() * poiPulse),
                    cornerRadius = CornerRadius(14.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx()),
                )
                drawRoundRect(
                    color = AmoledBlack,
                    topLeft = topLeft,
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(12.dp.toPx()),
                )
                drawRoundRect(
                    color = cl.color,
                    topLeft = topLeft,
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(12.dp.toPx()),
                    style = Stroke(width = 1.6.dp.toPx()),
                )
                val label = "[+${cl.count}]"
                val measured = textMeasurer.measure(
                    text = label,
                    style = TextStyle(
                        color = cl.color,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                    ),
                )
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        cl.centerPx.x - measured.size.width / 2f,
                        cl.centerPx.y - measured.size.height / 2f,
                    ),
                )
            }

            // 7. Long-Press Destination Pin
            if (destLat != null && destLon != null) {
                val destPos = latLonToOffset(destLat, destLon)
                if (destPos.x in -30f..(w + 30f) && destPos.y in -30f..(h + 30f)) {
                    drawCircle(color = Color.Black, radius = 9.dp.toPx(), center = destPos)
                    drawCircle(color = palette.bright, radius = 6.5.dp.toPx(), center = destPos)
                    drawCircle(color = primary, radius = 13.dp.toPx(), center = destPos, style = Stroke(width = 2.dp.toPx()))
                    drawLine(primary, Offset(destPos.x - 16.dp.toPx(), destPos.y), Offset(destPos.x + 16.dp.toPx(), destPos.y), 1.5.dp.toPx())
                    drawLine(primary, Offset(destPos.x, destPos.y - 16.dp.toPx()), Offset(destPos.x, destPos.y + 16.dp.toPx()), 1.5.dp.toPx())
                }
            }

            // 8. Live GPS Dot (always reflects actual user GPS independently of camera pan)
            val userPos = latLonToOffset(userLat, userLon)
            if (userPos.x in -30f..(w + 30f) && userPos.y in -30f..(h + 30f)) {
                val gpsDotColor = if (greenFilterOn) palette.bright else Color(0xFF38BDF8)
                drawCircle(color = primary.copy(alpha = 0.36f), radius = 13.dp.toPx(), center = userPos)
                drawCircle(color = Color.White, radius = 7.5.dp.toPx(), center = userPos)
                drawCircle(color = gpsDotColor, radius = 5.5.dp.toPx(), center = userPos)
            }
        }

        // Selected POI compact popup overlay
        val activePoi = selectedPoi
        if (activePoi != null && onNavigateToPoi != null) {
            val distKm = OfflineMapHelper.haversineKm(userLat, userLon, activePoi.lat, activePoi.lon)
            val distLabel = if (distKm < 1f) {
                "${(distKm * 1000f).roundToInt()} m"
            } else {
                String.format(Locale.US, "%.2f km", distKm)
            }
            val poiIcon = vectorForGlyph(resolvePoiGlyph(activePoi))
            val poiAccent = if (greenFilterOn) {
                primary
            } else {
                runCatching { Color(android.graphics.Color.parseColor(activePoi.category.colorHex)) }.getOrDefault(primary)
            }
            Surface(
                color = AmoledBlack.copy(alpha = 0.95f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.5.dp, poiAccent),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(8.dp)
                    .fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Icon(
                        imageVector = poiIcon,
                        contentDescription = activePoi.subtype,
                        tint = poiAccent,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activePoi.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = poiAccent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${activePoi.subtype} · $distLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.bright,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = {
                            onNavigateToPoi(activePoi.lat, activePoi.lon, activePoi.name)
                            selectedPoi = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Filled.AltRoute, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("RUTA", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = { selectedPoi = null }) {
                        Icon(Icons.Filled.Close, contentDescription = "Cerrar POI", tint = palette.mid)
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawGravestoneIcon(
    center: Offset,
    sizePx: Float,
    color: Color,
) {
    val halfW = sizePx * 0.34f
    val topY = center.y - sizePx * 0.44f
    val baseY = center.y + sizePx * 0.36f
    val path = Path().apply {
        moveTo(center.x - halfW, baseY)
        lineTo(center.x - halfW, topY + halfW)
        cubicTo(
            center.x - halfW,
            topY,
            center.x + halfW,
            topY,
            center.x + halfW,
            topY + halfW,
        )
        lineTo(center.x + halfW, baseY)
        close()
    }
    drawPath(path = path, color = color)
    drawRect(
        color = color,
        topLeft = Offset(center.x - sizePx * 0.44f, baseY),
        size = Size(sizePx * 0.88f, sizePx * 0.12f),
    )
    val crossColor = AmoledBlack
    val cx = center.x
    val cy = center.y - sizePx * 0.04f
    drawLine(
        color = crossColor,
        start = Offset(cx, cy - sizePx * 0.17f),
        end = Offset(cx, cy + sizePx * 0.17f),
        strokeWidth = (sizePx * 0.11f).coerceAtLeast(1.3f),
    )
    drawLine(
        color = crossColor,
        start = Offset(cx - sizePx * 0.14f, cy - sizePx * 0.04f),
        end = Offset(cx + sizePx * 0.14f, cy - sizePx * 0.04f),
        strokeWidth = (sizePx * 0.11f).coerceAtLeast(1.3f),
    )
}
