package com.example.system

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.MapSearchResult
import com.example.data.MapVisualStyle
import com.example.data.RoutePoint
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class MapCacheLayer(
    val dirName: String,
    val mimeType: String,
    val ext: String,
    val label: String,
) {
    STREETS("streets", "image/png", "png", "CALLES (OSM)"),
    SATELLITE("satellite", "image/jpeg", "jpg", "SATELITAL (ESRI)"),
    TOPO("topo", "image/png", "png", "TOPOGRÁFICO"),
}

data class OsrmRouteResult(
    val points: List<RoutePoint>,
    val distanceKm: Float,
    val durationMin: Int,
)

object OfflineMapHelper {

    private val OSM_TILE_REGEX = Regex(""".*/(\d{1,2})/(\d+)/(\d+)\.png(?:\?.*)?$""")
    private val ESRI_TILE_REGEX = Regex(""".*/World_Imagery/MapServer/tile/(\d{1,2})/(\d+)/(\d+)(?:\?.*)?$""")
    private const val LEAFLET_CSS_URL = "https://unpkg.com/leaflet@1.9.4/dist/leaflet.css"
    private const val LEAFLET_JS_URL = "https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"

    // 1x1 transparent PNG returned when MODO OFFLINE requests an uncached tile (prevents network access & broken icons)
    val EMPTY_TILE_PNG: ByteArray = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
        0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
        0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
        0x08, 0x06, 0x00, 0x00, 0x00, 0x1F, 0x15, 0xC4.toByte(),
        0x89.toByte(), 0x00, 0x00, 0x00, 0x0A, 0x49, 0x44, 0x41,
        0x54, 0x78, 0x9C.toByte(), 0x63, 0x00, 0x01, 0x00, 0x00,
        0x05, 0x00, 0x01, 0x0D, 0x0A, 0x2D, 0xB4.toByte(), 0x00,
        0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44, 0xAE.toByte(),
        0x42, 0x60, 0x82.toByte(),
    )

    fun isMapTileUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.ROOT)
        return lower.contains("tile.openstreetmap.org") ||
            lower.contains("tile.opentopomap.org") ||
            (lower.contains("arcgisonline.com") && lower.contains("world_imagery"))
    }

    // Venezuela bounding box: lat 0.6..12.2, lon -73.4..-59.8
    private const val VE_MIN_LAT = 0.6
    private const val VE_MAX_LAT = 12.2
    private const val VE_MIN_LON = -73.4
    private const val VE_MAX_LON = -59.8

    fun layerForStyle(style: MapVisualStyle): MapCacheLayer = when (style) {
        MapVisualStyle.REAL_STREETS, MapVisualStyle.FALLOUT_3 -> MapCacheLayer.STREETS
        MapVisualStyle.SATELLITE -> MapCacheLayer.SATELLITE
        MapVisualStyle.FALLOUT_76 -> MapCacheLayer.TOPO
    }

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return (r * c).toFloat()
    }

    fun openGoogleMapsSearchOrNav(
        context: Context,
        lat: Double,
        lon: Double,
        queryLabel: String? = null,
    ) {
        val trimmed = queryLabel?.trim().orEmpty()
        val uri = if (trimmed.isNotEmpty() && !trimmed.startsWith("DESTINO (")) {
            val encoded = Uri.encode(trimmed)
            Uri.parse("geo:$lat,$lon?q=$lat,$lon($encoded)")
        } else {
            Uri.parse("google.navigation:q=$lat,$lon&mode=d")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val webUri = if (trimmed.isNotEmpty() && !trimmed.startsWith("DESTINO (")) {
                Uri.parse("https://www.google.com/maps/search/?api=1&query=$lat,$lon")
            } else {
                Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lon")
            }
            context.startActivity(Intent(Intent.ACTION_VIEW, webUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun openGoogleMapsRoute(context: Context, lat: Double, lon: Double) {
        openGoogleMapsSearchOrNav(context, lat, lon, null)
    }

    suspend fun searchPlacesNominatim(query: String): List<MapSearchResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        runCatching {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val url = URL("https://nominatim.openstreetmap.org/search?format=json&q=$encoded&countrycodes=ve&limit=6")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                setRequestProperty("User-Agent", "PipBoy3000Launcher/1.0 (Android)")
                setRequestProperty("Accept-Language", "es")
                connectTimeout = 6000
                readTimeout = 6000
            }
            try {
                if (conn.responseCode !in 200..299) return@withContext emptyList()
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val arr = JSONArray(body)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val name = obj.optString("display_name", "").ifBlank { trimmed }
                        val lat = obj.optString("lat").toDoubleOrNull() ?: continue
                        val lon = obj.optString("lon").toDoubleOrNull() ?: continue
                        val type = obj.optString("type", "LUGAR").uppercase(Locale.ROOT)
                        add(MapSearchResult(name = name, lat = lat, lon = lon, type = type))
                    }
                }
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(emptyList())
    }

    suspend fun fetchOsrmRoute(
        startLat: Double,
        startLon: Double,
        endLat: Double,
        endLon: Double,
    ): OsrmRouteResult? = withContext(Dispatchers.IO) {
        runCatching {
            val urlStr = String.format(
                Locale.US,
                "https://router.project-osrm.org/route/v1/driving/%.5f,%.5f;%.5f,%.5f?overview=full&geometries=geojson",
                startLon,
                startLat,
                endLon,
                endLat,
            )
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                setRequestProperty("User-Agent", "PipBoy3000Launcher/1.0")
                connectTimeout = 7000
                readTimeout = 7000
            }
            try {
                if (conn.responseCode !in 200..299) return@withContext null
                val root = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                val routes = root.optJSONArray("routes") ?: return@withContext null
                if (routes.length() == 0) return@withContext null
                val route = routes.getJSONObject(0)
                val distKm = (route.optDouble("distance", 0.0) / 1000.0).toFloat()
                val durationMin = (route.optDouble("duration", 0.0) / 60.0).toInt().coerceAtLeast(1)
                val coords = route.getJSONObject("geometry").getJSONArray("coordinates")
                val points = buildList {
                    for (i in 0 until coords.length()) {
                        val pt = coords.getJSONArray(i)
                        val lon = pt.getDouble(0)
                        val lat = pt.getDouble(1)
                        add(RoutePoint(lat = lat, lon = lon))
                    }
                }
                if (points.size < 2) return@withContext null
                OsrmRouteResult(
                    points = points,
                    distanceKm = distKm,
                    durationMin = durationMin,
                )
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    fun buildVenezuelaTileJobs(): List<Triple<Int, Int, Int>> {
        val jobs = mutableListOf<Triple<Int, Int, Int>>()
        for (z in 6..10) {
            val (xMin, yMin) = latLonToTile(VE_MAX_LAT, VE_MIN_LON, z)
            val (xMax, yMax) = latLonToTile(VE_MIN_LAT, VE_MAX_LON, z)
            val maxIdx = (1 shl z) - 1
            for (x in xMin.coerceIn(0, maxIdx)..xMax.coerceIn(0, maxIdx)) {
                for (y in yMin.coerceIn(0, maxIdx)..yMax.coerceIn(0, maxIdx)) {
                    jobs.add(Triple(z, x, y))
                }
            }
        }
        return jobs
    }

    fun buildDetailedZoneJobs(lat: Double, lon: Double): List<Triple<Int, Int, Int>> {
        val jobs = mutableListOf<Triple<Int, Int, Int>>()
        for (z in 11..16) {
            val radius = when {
                z <= 12 -> 1
                z <= 15 -> 2
                else -> 3
            }
            val (cx, cy) = latLonToTile(lat, lon, z)
            val maxIdx = (1 shl z) - 1
            for (dx in -radius..radius) {
                for (dy in -radius..radius) {
                    jobs.add(Triple(z, (cx + dx).coerceIn(0, maxIdx), (cy + dy).coerceIn(0, maxIdx)))
                }
            }
        }
        return jobs.distinct()
    }

    suspend fun ensureLeafletAssetsCached(context: Context) = withContext(Dispatchers.IO) {
        val dir = File(File(context.filesDir, "osm_tiles"), "leaflet_assets")
        val targets = listOf(
            LEAFLET_CSS_URL to File(dir, "leaflet.css"),
            LEAFLET_JS_URL to File(dir, "leaflet.js"),
        )
        targets.forEach { (urlStr, file) ->
            if (!file.exists() || file.length() == 0L) {
                runCatching {
                    file.parentFile?.mkdirs()
                    val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                        setRequestProperty("User-Agent", "PipBoy3000Launcher/1.0")
                        connectTimeout = 5000
                        readTimeout = 6000
                    }
                    try {
                        if (conn.responseCode == 200) {
                            conn.inputStream.use { input ->
                                file.outputStream().use { output -> input.copyTo(output) }
                            }
                        }
                    } finally {
                        conn.disconnect()
                    }
                }
            }
        }
    }

    fun findCachedLeafletAsset(context: Context, url: String): Pair<File, String>? {
        val lower = url.lowercase(Locale.ROOT)
        val dir = File(File(context.filesDir, "osm_tiles"), "leaflet_assets")
        return when {
            lower.contains("leaflet.css") -> {
                val f = File(dir, "leaflet.css")
                if (f.exists() && f.length() > 0L) f to "text/css" else null
            }
            lower.contains("leaflet.js") -> {
                val f = File(dir, "leaflet.js")
                if (f.exists() && f.length() > 0L) f to "application/javascript" else null
            }
            else -> null
        }
    }

    suspend fun cacheVenezuelaRegion(
        context: Context,
        onProgress: (Int, Int) -> Unit,
    ) {
        ensureLeafletAssetsCached(context)
        downloadTileJobs(
            context = context,
            layer = MapCacheLayer.STREETS,
            jobs = buildVenezuelaTileJobs(),
            onProgress = onProgress,
        )
    }

    suspend fun cacheDetailedZone(
        context: Context,
        lat: Double,
        lon: Double,
        layer: MapCacheLayer,
        onProgress: (Int, Int) -> Unit,
    ) {
        ensureLeafletAssetsCached(context)
        downloadTileJobs(
            context = context,
            layer = layer,
            jobs = buildDetailedZoneJobs(lat, lon),
            onProgress = onProgress,
        )
    }

    private fun buildTileDownloadUrl(layer: MapCacheLayer, z: Int, x: Int, y: Int): String = when (layer) {
        MapCacheLayer.STREETS -> "https://tile.openstreetmap.org/$z/$x/$y.png"
        // ArcGIS World Imagery uses {z}/{y}/{x} order!
        MapCacheLayer.SATELLITE -> "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$y/$x"
        MapCacheLayer.TOPO -> "https://a.tile.opentopomap.org/$z/$x/$y.png"
    }

    private suspend fun downloadTileJobs(
        context: Context,
        layer: MapCacheLayer,
        jobs: List<Triple<Int, Int, Int>>,
        onProgress: (Int, Int) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val layerDir = File(File(context.filesDir, "osm_tiles"), layer.dirName)
        val total = jobs.size
        jobs.forEachIndexed { index, (z, x, y) ->
            if (!coroutineContext.isActive) return@withContext
            val tileFile = File(layerDir, "$z/$x/$y.${layer.ext}")
            if (!tileFile.exists() || tileFile.length() == 0L) {
                try {
                    tileFile.parentFile?.mkdirs()
                    val url = URL(buildTileDownloadUrl(layer, z, x, y))
                    val conn = (url.openConnection() as HttpURLConnection).apply {
                        setRequestProperty("User-Agent", "PipBoy3000Launcher/1.0")
                        connectTimeout = 5000
                        readTimeout = 5000
                    }
                    if (conn.responseCode == 200) {
                        conn.inputStream.use { input ->
                            tileFile.outputStream().use { output -> input.copyTo(output) }
                        }
                    }
                    conn.disconnect()
                } catch (_: Exception) {
                }
            }
            if ((index + 1) % 4 == 0 || index + 1 == total) {
                withContext(Dispatchers.Main) {
                    onProgress(index + 1, total)
                }
            }
        }
    }

    fun findCachedTileWithMime(
        context: Context,
        url: String,
        allowFallbackToStreets: Boolean = true,
    ): Pair<File, String>? {
        val lower = url.lowercase(Locale.ROOT)
        val baseDir = File(context.filesDir, "osm_tiles")

        if (lower.contains("arcgisonline.com") && lower.contains("world_imagery")) {
            val match = ESRI_TILE_REGEX.find(url) ?: return null
            val z = match.groupValues[1]
            val y = match.groupValues[2]
            val x = match.groupValues[3]
            val file = File(baseDir, "${MapCacheLayer.SATELLITE.dirName}/$z/$x/$y.${MapCacheLayer.SATELLITE.ext}")
            return if (file.exists() && file.length() > 0L) file to MapCacheLayer.SATELLITE.mimeType else null
        }

        val targetLayer = when {
            lower.contains("tile.opentopomap.org") -> MapCacheLayer.TOPO
            lower.contains("tile.openstreetmap.org") -> MapCacheLayer.STREETS
            else -> return null
        }
        val match = OSM_TILE_REGEX.find(url) ?: return null
        val z = match.groupValues[1]
        val x = match.groupValues[2]
        val y = match.groupValues[3]
        val file = File(baseDir, "${targetLayer.dirName}/$z/$x/$y.${targetLayer.ext}")
        if (file.exists() && file.length() > 0L) return file to targetLayer.mimeType
        if (allowFallbackToStreets && targetLayer == MapCacheLayer.TOPO) {
            val streetsFallback = File(baseDir, "${MapCacheLayer.STREETS.dirName}/$z/$x/$y.${MapCacheLayer.STREETS.ext}")
            if (streetsFallback.exists() && streetsFallback.length() > 0L) {
                return streetsFallback to MapCacheLayer.STREETS.mimeType
            }
        }
        return null
    }

    fun getTileFile(
        context: Context,
        layer: MapCacheLayer,
        z: Int,
        x: Int,
        y: Int,
    ): File? {
        val baseDir = File(context.filesDir, "osm_tiles")
        val layerFile = File(baseDir, "${layer.dirName}/$z/$x/$y.${layer.ext}")
        if (layerFile.exists() && layerFile.length() > 0L) return layerFile
        if (layer == MapCacheLayer.TOPO) {
            val streetsFallback = File(baseDir, "${MapCacheLayer.STREETS.dirName}/$z/$x/$y.${MapCacheLayer.STREETS.ext}")
            if (streetsFallback.exists() && streetsFallback.length() > 0L) return streetsFallback
        }
        return null
    }

    fun getCacheStats(context: Context): Pair<Int, Long> {
        val cacheDir = File(context.filesDir, "osm_tiles")
        if (!cacheDir.exists()) return 0 to 0L
        var count = 0
        var bytes = 0L
        cacheDir.walkTopDown().forEach { f ->
            if (
                f.isFile &&
                (f.extension.equals("png", ignoreCase = true) || f.extension.equals("jpg", ignoreCase = true)) &&
                f.length() > 0L
            ) {
                count++
                bytes += f.length()
            }
        }
        return count to bytes
    }

    fun clearTileCache(context: Context): Boolean {
        val cacheDir = File(context.filesDir, "osm_tiles")
        return if (cacheDir.exists()) cacheDir.deleteRecursively() else true
    }

    fun latLonToTile(lat: Double, lon: Double, zoom: Int): Pair<Int, Int> {
        val clampedLat = lat.coerceIn(-85.0511, 85.0511)
        val n = 2.0.pow(zoom)
        val x = ((lon + 180.0) / 360.0 * n).toInt()
        val latRad = Math.toRadians(clampedLat)
        val y = ((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n).toInt()
        return Pair(x, y)
    }
}
