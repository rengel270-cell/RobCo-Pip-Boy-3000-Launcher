package com.example.system

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object OfflineMapHelper {

    private val TILE_URL_REGEX = Regex(""".*/(\d{1,2})/(\d+)/(\d+)\.png(?:\?.*)?$""")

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

    suspend fun cacheTilesAround(
        context: Context,
        lat: Double,
        lon: Double,
        zoomLevels: List<Int> = listOf(13, 14, 15),
        radiusTiles: Int = 2,
        onProgress: (Int, Int) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val cacheDir = File(context.filesDir, "osm_tiles")
        val jobs = mutableListOf<Triple<Int, Int, Int>>()
        for (z in zoomLevels) {
            val (cx, cy) = latLonToTile(lat, lon, z)
            val maxIndex = (1 shl z) - 1
            for (dx in -radiusTiles..radiusTiles) {
                for (dy in -radiusTiles..radiusTiles) {
                    val tx = (cx + dx).coerceIn(0, maxIndex)
                    val ty = (cy + dy).coerceIn(0, maxIndex)
                    jobs.add(Triple(z, tx, ty))
                }
            }
        }
        val uniqueJobs = jobs.distinct()
        uniqueJobs.forEachIndexed { index, (z, x, y) ->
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
            withContext(Dispatchers.Main) {
                onProgress(index + 1, uniqueJobs.size)
            }
        }
    }

    fun findCachedTile(context: Context, url: String): File? {
        val lower = url.lowercase()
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

    fun countCachedTiles(context: Context): Int {
        val cacheDir = File(context.filesDir, "osm_tiles")
        if (!cacheDir.exists()) return 0
        return cacheDir.walkTopDown().count { it.isFile && it.extension.equals("png", ignoreCase = true) && it.length() > 0L }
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
