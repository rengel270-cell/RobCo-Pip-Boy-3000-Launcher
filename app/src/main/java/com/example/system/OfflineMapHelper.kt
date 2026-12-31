package com.example.system

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.MapSearchResult
import com.example.data.RoutePoint
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class OsrmRouteResult(
    val points: List<RoutePoint>,
    val distanceKm: Float,
    val durationMin: Int,
)

object OfflineMapHelper {

    private val TILE_URL_REGEX = Regex(""".*/(\d{1,2})/(\d+)/(\d+)\.png(?:\?.*)?$""")

    // Venezuela bounding box: lat 0.6..12.2, lon -73.4..-59.8
    private const val VE_MIN_LAT = 0.6
    private const val VE_MAX_LAT = 12.2
    private const val VE_MIN_LON = -73.4
    private const val VE_MAX_LON = -59.8

    fun openGoogleMapsRoute(context: Context, lat: Double, lon: Double) {
        val uri = Uri.parse("google.navigation:q=$lat,$lon&mode=d")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val webUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lon")
            context.startActivity(Intent(Intent.ACTION_VIEW, webUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    suspend fun searchPlacesNominatim(query: String): List<MapSearchResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        runCatching {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val url = URL("https://nominatim.openstreetmap.org/search?format=jsonv2&limit=6&q=$encoded")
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
        for (z in 11..15) {
            val radius = if (z <= 12) 1 else 2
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

    suspend fun cacheVenezuelaRegion(
        context: Context,
        onProgress: (Int, Int) -> Unit,
    ) {
        downloadTileJobs(context, buildVenezuelaTileJobs(), onProgress)
    }

    suspend fun cacheDetailedZone(
        context: Context,
        lat: Double,
        lon: Double,
        onProgress: (Int, Int) -> Unit,
    ) {
        downloadTileJobs(context, buildDetailedZoneJobs(lat, lon), onProgress)
    }

    private suspend fun downloadTileJobs(
        context: Context,
        jobs: List<Triple<Int, Int, Int>>,
        onProgress: (Int, Int) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val cacheDir = File(context.filesDir, "osm_tiles")
        val total = jobs.size
        jobs.forEachIndexed { index, (z, x, y) ->
            if (!coroutineContext.isActive) return@withContext
            val tileFile = File(cacheDir, "$z/$x/$y.png")
            if (!tileFile.exists() || tileFile.length() == 0L) {
                try {
                    tileFile.parentFile?.mkdirs()
                    val url = URL("https://tile.openstreetmap.org/$z/$x/$y.png")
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

    fun findCachedTile(context: Context, url: String): File? {
        val lower = url.lowercase(Locale.ROOT)
        if (!lower.contains("tile.openstreetmap.org") && !lower.contains("tile.opentopomap.org")) {
            return null
        }
        val match = TILE_URL_REGEX.find(url) ?: return null
        val z = match.groupValues[1]
        val x = match.groupValues[2]
        val y = match.groupValues[3]
        val file = File(context.filesDir, "osm_tiles/$z/$x/$y.png")
        return if (file.exists() && file.length() > 0L) file else null
    }

    fun getTileFile(context: Context, z: Int, x: Int, y: Int): File? {
        val file = File(context.filesDir, "osm_tiles/$z/$x/$y.png")
        return if (file.exists() && file.length() > 0L) file else null
    }

    fun getCacheStats(context: Context): Pair<Int, Long> {
        val cacheDir = File(context.filesDir, "osm_tiles")
        if (!cacheDir.exists()) return 0 to 0L
        var count = 0
        var bytes = 0L
        cacheDir.walkTopDown().forEach { f ->
            if (f.isFile && f.extension.equals("png", ignoreCase = true) && f.length() > 0L) {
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
