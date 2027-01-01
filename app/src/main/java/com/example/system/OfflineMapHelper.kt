package com.example.system

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.DownloadedMapZone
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
import kotlin.math.max
import kotlin.math.min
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
    val approxKbPerTile: Double,
) {
    STREETS("streets", "image/png", "png", "CALLES (OSM)", 18.0),
    SATELLITE("satellite", "image/png", "png", "SATELITAL (ESRI)", 25.0),
    TOPO("topo", "image/png", "png", "TOPOGRÁFICO", 20.0),
}

data class OsrmRouteResult(
    val points: List<RoutePoint>,
    val distanceKm: Float,
    val durationMin: Int,
)

data class FallbackTileHit(
    val file: File,
    val sourceZoom: Int,
    val parentX: Int,
    val parentY: Int,
)

data class AreaDownloadEstimate(
    val minZoom: Int,
    val maxZoom: Int,
    val tileCount: Int,
    val estimatedMb: Double,
    val exceeds100Mb: Boolean,
)

object OfflineMapHelper {

    private const val VE_MIN_LAT = 0.6
    private const val VE_MAX_LAT = 12.2
    private const val VE_MIN_LON = -73.4
    private const val VE_MAX_LON = -59.8

    fun layerForStyle(style: MapVisualStyle): MapCacheLayer = when (style) {
        MapVisualStyle.REAL_STREETS, MapVisualStyle.FALLOUT_3 -> MapCacheLayer.STREETS
        MapVisualStyle.SATELLITE -> MapCacheLayer.SATELLITE
        MapVisualStyle.FALLOUT_76 -> MapCacheLayer.TOPO
    }

    fun layerByDir(dirName: String): MapCacheLayer =
        MapCacheLayer.entries.firstOrNull { it.dirName == dirName } ?: MapCacheLayer.STREETS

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

    fun countTilesForBounds(
        north: Double,
        south: Double,
        east: Double,
        west: Double,
        minZoom: Int,
        maxZoom: Int,
    ): Int {
        val nLat = max(north, south).coerceIn(-85.0511, 85.0511)
        val sLat = min(north, south).coerceIn(-85.0511, 85.0511)
        val wLon = min(west, east).coerceIn(-180.0, 180.0)
        val eLon = max(west, east).coerceIn(-180.0, 180.0)
        var total = 0
        for (z in minZoom..maxZoom) {
            val (x1, y1) = latLonToTile(nLat, wLon, z)
            val (x2, y2) = latLonToTile(sLat, eLon, z)
            val maxIdx = (1 shl z) - 1
            val xMin = min(x1, x2).coerceIn(0, maxIdx)
            val xMax = max(x1, x2).coerceIn(0, maxIdx)
            val yMin = min(y1, y2).coerceIn(0, maxIdx)
            val yMax = max(y1, y2).coerceIn(0, maxIdx)
            val cols = (xMax - xMin + 1).coerceAtLeast(1)
            val rows = (yMax - yMin + 1).coerceAtLeast(1)
            val levelCount = cols.toLong() * rows.toLong()
            total = (total + levelCount).coerceAtMost(250_000L).toInt()
        }
        return total
    }

    fun estimateAreaDownload(
        north: Double,
        south: Double,
        east: Double,
        west: Double,
        layer: MapCacheLayer,
    ): AreaDownloadEstimate {
        val minZoom = 9
        val count9To15 = countTilesForBounds(north, south, east, west, minZoom, 15)
        val count16 = if (count9To15 <= 700) {
            countTilesForBounds(north, south, east, west, 16, 16)
        } else {
            0
        }
        val useZ16 = count16 > 0 && ((count9To15 + count16) * layer.approxKbPerTile / 1024.0) <= 95.0
        val maxZoom = if (useZ16) 16 else 15
        val finalCount = if (useZ16) count9To15 + count16 else count9To15
        val estimatedMb = (finalCount * layer.approxKbPerTile) / 1024.0
        return AreaDownloadEstimate(
            minZoom = minZoom,
            maxZoom = maxZoom,
            tileCount = finalCount,
            estimatedMb = estimatedMb,
            exceeds100Mb = estimatedMb > 100.0,
        )
    }

    fun buildTileJobsForBounds(
        north: Double,
        south: Double,
        east: Double,
        west: Double,
        minZoom: Int,
        maxZoom: Int,
        hardCap: Int = 7000,
    ): List<Triple<Int, Int, Int>> {
        val nLat = max(north, south).coerceIn(-85.0511, 85.0511)
        val sLat = min(north, south).coerceIn(-85.0511, 85.0511)
        val wLon = min(west, east).coerceIn(-180.0, 180.0)
        val eLon = max(west, east).coerceIn(-180.0, 180.0)
        val jobs = ArrayList<Triple<Int, Int, Int>>()
        for (z in minZoom..maxZoom) {
            val (x1, y1) = latLonToTile(nLat, wLon, z)
            val (x2, y2) = latLonToTile(sLat, eLon, z)
            val maxIdx = (1 shl z) - 1
            val xMin = min(x1, x2).coerceIn(0, maxIdx)
            val xMax = max(x1, x2).coerceIn(0, maxIdx)
            val yMin = min(y1, y2).coerceIn(0, maxIdx)
            val yMax = max(y1, y2).coerceIn(0, maxIdx)
            for (x in xMin..xMax) {
                for (y in yMin..yMax) {
                    jobs.add(Triple(z, x, y))
                    if (jobs.size >= hardCap) return jobs
                }
            }
        }
        return jobs
    }

    fun buildVenezuelaTileJobs(): List<Triple<Int, Int, Int>> =
        buildTileJobsForBounds(VE_MAX_LAT, VE_MIN_LAT, VE_MAX_LON, VE_MIN_LON, 6, 10, hardCap = 5000)

    suspend fun cacheVenezuelaRegion(
        context: Context,
        onProgress: (Int, Int) -> Unit,
    ) {
        downloadTileJobs(
            context = context,
            layer = MapCacheLayer.STREETS,
            jobs = buildVenezuelaTileJobs(),
            onProgress = onProgress,
        )
    }

    suspend fun cacheAreaBounds(
        context: Context,
        layer: MapCacheLayer,
        north: Double,
        south: Double,
        east: Double,
        west: Double,
        minZoom: Int,
        maxZoom: Int,
        onProgress: (Int, Int) -> Unit,
    ) {
        val jobs = buildTileJobsForBounds(north, south, east, west, minZoom, maxZoom)
        downloadTileJobs(
            context = context,
            layer = layer,
            jobs = jobs,
            onProgress = onProgress,
        )
    }

    fun buildTileDownloadUrl(layer: MapCacheLayer, z: Int, x: Int, y: Int): String = when (layer) {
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
            val tileFile = File(layerDir, "$z/$x/$y.png")
            if (!tileFile.exists() || tileFile.length() == 0L) {
                downloadTileToFile(buildTileDownloadUrl(layer, z, x, y), tileFile)
            }
            if ((index + 1) % 4 == 0 || index + 1 == total) {
                withContext(Dispatchers.Main) {
                    onProgress(index + 1, total)
                }
            }
        }
    }

    suspend fun fetchSingleTileToDisk(
        context: Context,
        layer: MapCacheLayer,
        z: Int,
        x: Int,
        y: Int,
    ): File? = withContext(Dispatchers.IO) {
        val maxIdx = (1 shl z) - 1
        if (x !in 0..maxIdx || y !in 0..maxIdx) return@withContext null
        val layerDir = File(File(context.filesDir, "osm_tiles"), layer.dirName)
        val tileFile = File(layerDir, "$z/$x/$y.png")
        if (tileFile.exists() && tileFile.length() > 0L) return@withContext tileFile
        val ok = downloadTileToFile(buildTileDownloadUrl(layer, z, x, y), tileFile)
        if (ok && tileFile.exists() && tileFile.length() > 0L) tileFile else null
    }

    private fun downloadTileToFile(urlStr: String, targetFile: File): Boolean {
        return try {
            targetFile.parentFile?.mkdirs()
            val tmpFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                setRequestProperty("User-Agent", "PipBoy3000Launcher/1.0 (Android)")
                connectTimeout = 5000
                readTimeout = 5000
            }
            try {
                if (conn.responseCode == 200) {
                    conn.inputStream.use { input ->
                        tmpFile.outputStream().use { output -> input.copyTo(output) }
                    }
                    if (tmpFile.length() > 0L) {
                        if (targetFile.exists()) targetFile.delete()
                        tmpFile.renameTo(targetFile)
                    } else {
                        tmpFile.delete()
                        false
                    }
                } else {
                    false
                }
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            false
        }
    }

    fun getExactTileFile(
        context: Context,
        layer: MapCacheLayer,
        z: Int,
        x: Int,
        y: Int,
    ): File? {
        val baseDir = File(context.filesDir, "osm_tiles")
        val pngFile = File(baseDir, "${layer.dirName}/$z/$x/$y.png")
        if (pngFile.exists() && pngFile.length() > 0L) return pngFile
        if (layer == MapCacheLayer.SATELLITE) {
            val legacyJpg = File(baseDir, "${layer.dirName}/$z/$x/$y.jpg")
            if (legacyJpg.exists() && legacyJpg.length() > 0L) return legacyJpg
        }
        return null
    }

    /**
     * Unified fallback lookup:
     * 1. Exact tile (z, x, y) in requested layer.
     * 2. If TOPO (Fallout 76) doesn't have exact tile, check STREETS at (z, x, y) or walk lower zooms.
     * 3. Walk downwards pz = (z - 1) downTo 5 to find parent tile containing (z, x, y) for clean upscaling.
     */
    fun findTileWithFallback(
        context: Context,
        layer: MapCacheLayer,
        z: Int,
        x: Int,
        y: Int,
    ): FallbackTileHit? {
        val maxIdx = (1 shl z) - 1
        if (x !in 0..maxIdx || y !in 0..maxIdx) return null

        val layersToTry = if (layer == MapCacheLayer.TOPO) {
            listOf(MapCacheLayer.TOPO, MapCacheLayer.STREETS)
        } else {
            listOf(layer)
        }

        for (pz in z downTo 5) {
            val dz = z - pz
            val px = x shr dz
            val py = y shr dz
            for (tryLayer in layersToTry) {
                val f = getExactTileFile(context, tryLayer, pz, px, py)
                if (f != null) {
                    return FallbackTileHit(
                        file = f,
                        sourceZoom = pz,
                        parentX = px,
                        parentY = py,
                    )
                }
            }
        }
        return null
    }

    fun deleteZoneTiles(
        context: Context,
        zone: DownloadedMapZone,
        remainingZones: List<DownloadedMapZone>,
    ) {
        val layer = layerByDir(zone.layerDir)
        val layerDir = File(File(context.filesDir, "osm_tiles"), layer.dirName)
        if (!layerDir.exists()) return
        val jobs = buildTileJobsForBounds(
            north = zone.north,
            south = zone.south,
            east = zone.east,
            west = zone.west,
            minZoom = zone.minZoom,
            maxZoom = zone.maxZoom,
        )
        val protectedTiles = HashSet<Triple<Int, Int, Int>>()
        remainingZones.filter { it.layerDir == zone.layerDir }.forEach { other ->
            protectedTiles.addAll(
                buildTileJobsForBounds(
                    north = other.north,
                    south = other.south,
                    east = other.east,
                    west = other.west,
                    minZoom = other.minZoom,
                    maxZoom = other.maxZoom,
                ),
            )
        }
        jobs.forEach { triple ->
            if (triple !in protectedTiles) {
                val (z, x, y) = triple
                File(layerDir, "$z/$x/$y.png").delete()
                File(layerDir, "$z/$x/$y.jpg").delete()
            }
        }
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

    /**
     * Cleans stray temporary browsed tiles at z >= 11 that do NOT belong to any saved offline zone,
     * while strictly keeping z <= 10 base country tiles and all downloadedZones intact.
     */
    fun cleanTemporaryUnpinnedTiles(
        context: Context,
        downloadedZones: List<DownloadedMapZone>,
    ): Long {
        val rootDir = File(context.filesDir, "osm_tiles")
        if (!rootDir.exists()) return 0L

        val protectedByLayer = HashMap<String, HashSet<Triple<Int, Int, Int>>>()
        downloadedZones.forEach { zone ->
            val set = protectedByLayer.getOrPut(zone.layerDir) { HashSet() }
            set.addAll(
                buildTileJobsForBounds(
                    north = zone.north,
                    south = zone.south,
                    east = zone.east,
                    west = zone.west,
                    minZoom = zone.minZoom,
                    maxZoom = zone.maxZoom,
                    hardCap = 12000,
                ),
            )
        }

        var freedBytes = 0L
        rootDir.listFiles()?.filter { it.isDirectory }?.forEach { layerDir ->
            val protectedSet = protectedByLayer[layerDir.name] ?: emptySet()
            layerDir.listFiles()?.filter { it.isDirectory }?.forEach { zDir ->
                val z = zDir.name.toIntOrNull() ?: return@forEach
                if (z <= 10) return@forEach // Keep country-level highway/base tiles
                zDir.listFiles()?.filter { it.isDirectory }?.forEach { xDir ->
                    val x = xDir.name.toIntOrNull() ?: return@forEach
                    xDir.listFiles()?.filter { it.isFile }?.forEach { tileFile ->
                        val y = tileFile.nameWithoutExtension.toIntOrNull() ?: return@forEach
                        val triple = Triple(z, x, y)
                        if (triple !in protectedSet) {
                            val len = tileFile.length()
                            if (tileFile.delete()) {
                                freedBytes += len
                            }
                        }
                    }
                    if (xDir.listFiles()?.isEmpty() == true) xDir.delete()
                }
                if (zDir.listFiles()?.isEmpty() == true) zDir.delete()
            }
        }
        return freedBytes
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
