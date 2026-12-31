package com.example.system

import android.content.Context
import com.example.data.MapPoi
import com.example.data.PoiCategory
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object OverpassPoiHelper {

    private const val CACHE_FILENAME = "overpass_poi_cache.json"
    private const val MAX_CACHED_POIS = 2400
    private const val CELL_COOLDOWN_MS = 3 * 60_000L

    private val mutex = Mutex()
    private val inMemoryPois = LinkedHashMap<String, MapPoi>()
    private val queriedCells = HashMap<String, Long>()
    private var loadedDiskCache = false

    suspend fun loadCachedPois(context: Context): List<MapPoi> = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureLoadedLocked(context)
            inMemoryPois.values.toList()
        }
    }

    suspend fun fetchPoisForBounds(
        context: Context,
        south: Double,
        west: Double,
        north: Double,
        east: Double,
        forceRefresh: Boolean = false,
    ): List<MapPoi> = withContext(Dispatchers.IO) {
        val rawLatSpan = (north - south).coerceAtLeast(0.004)
        val rawLonSpan = (east - west).coerceAtLeast(0.004)
        val cLat = (south + north) / 2.0
        val cLon = (west + east) / 2.0

        // Guard query bbox size so zoomed-out clicks still return local POIs quickly without timing out Overpass
        val qSouth: Double
        val qNorth: Double
        val qWest: Double
        val qEast: Double
        if (rawLatSpan > 0.22 || rawLonSpan > 0.22) {
            qSouth = cLat - 0.06
            qNorth = cLat + 0.06
            qWest = cLon - 0.06
            qEast = cLon + 0.06
        } else {
            qSouth = south
            qNorth = north
            qWest = west
            qEast = east
        }

        val cellKey = String.format(
            Locale.US,
            "%.2f_%.2f",
            (cLat * 50.0).toInt() / 50.0,
            (cLon * 50.0).toInt() / 50.0,
        )
        val now = System.currentTimeMillis()

        mutex.withLock {
            ensureLoadedLocked(context)
            val lastTime = queriedCells[cellKey] ?: 0L
            if (!forceRefresh && (now - lastTime) < CELL_COOLDOWN_MS && inMemoryPois.isNotEmpty()) {
                return@withContext inMemoryPois.values.toList()
            }
        }

        val fetched = queryOverpassApi(qSouth, qWest, qNorth, qEast)
        mutex.withLock {
            ensureLoadedLocked(context)
            if (fetched != null) {
                queriedCells[cellKey] = System.currentTimeMillis()
                fetched.forEach { poi ->
                    inMemoryPois[poi.id] = poi
                }
                while (inMemoryPois.size > MAX_CACHED_POIS) {
                    val oldestKey = inMemoryPois.keys.firstOrNull() ?: break
                    inMemoryPois.remove(oldestKey)
                }
                saveToDiskLocked(context)
            }
            inMemoryPois.values.toList()
        }
    }

    private fun queryOverpassApi(
        south: Double,
        west: Double,
        north: Double,
        east: Double,
    ): List<MapPoi>? {
        val bbox = String.format(Locale.US, "%.5f,%.5f,%.5f,%.5f", south, west, north, east)
        val ql = """
            [out:json][timeout:18];
            (
              nwr["amenity"~"^(police|fire_station|hospital|clinic|pharmacy|fuel|bank|atm|restaurant|fast_food|cafe|ice_cream|place_of_worship|grave_yard|school|university|post_office|bus_station|studio|communications_tower|internet_cafe)$"]($bbox);
              nwr["shop"~"^(car_parts|motorcycle|car_repair|tyres|mall|supermarket|convenience|hardware|bakery|pastry|confectionery)$"]($bbox);
              nwr["tourism"~"^(hotel|motel|guest_house|attraction|viewpoint)$"]($bbox);
              nwr["place"~"^(square|neighbourhood|suburb|quarter)$"]($bbox);
              nwr["barrier"="toll_booth"]($bbox);
              nwr["junction"="roundabout"]($bbox);
              nwr["highway"~"^(motorway_junction|bus_stop)$"]($bbox);
              nwr["leisure"="park"]($bbox);
              nwr["waterway"="river"]($bbox);
              nwr["natural"="water"]($bbox);
              nwr["landuse"="cemetery"]($bbox);
              nwr["studio"="radio"]($bbox);
              nwr["telecom"="broadcasting"]($bbox);
              nwr["man_made"="tower"]["tower:type"="communication"]($bbox);
              nwr["man_made"="mast"]($bbox);
              nwr["internet_access"="wlan"]($bbox);
            );
            out center tags 420;
        """.trimIndent()

        val endpoints = listOf(
            "https://overpass-api.de/api/interpreter",
            "https://overpass.kumi.systems/api/interpreter",
        )

        for (endpoint in endpoints) {
            val res = runCatching {
                val url = URL(endpoint)
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    setRequestProperty("User-Agent", "PipBoy3000Launcher/1.0 (Android)")
                    setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                    connectTimeout = 9000
                    readTimeout = 14000
                }
                try {
                    val payload = "data=" + URLEncoder.encode(ql, "UTF-8")
                    conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                    if (conn.responseCode !in 200..299) return@runCatching null
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    parseOverpassResponse(body)
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
            if (res != null) return res
        }
        return null
    }

    private fun parseOverpassResponse(jsonBody: String): List<MapPoi> {
        val root = JSONObject(jsonBody)
        val elements = root.optJSONArray("elements") ?: return emptyList()
        val list = mutableListOf<MapPoi>()
        for (i in 0 until elements.length()) {
            val el = elements.optJSONObject(i) ?: continue
            val tags = el.optJSONObject("tags") ?: continue
            val center = el.optJSONObject("center")
            val lat = when {
                el.has("lat") -> el.optDouble("lat", Double.NaN)
                center != null -> center.optDouble("lat", Double.NaN)
                else -> Double.NaN
            }
            val lon = when {
                el.has("lon") -> el.optDouble("lon", Double.NaN)
                center != null -> center.optDouble("lon", Double.NaN)
                else -> Double.NaN
            }
            if (lat.isNaN() || lon.isNaN()) continue

            val (category, subtype) = classifyTags(tags) ?: continue
            val typeStr = el.optString("type", "n")
            val rawId = el.optLong("id", i.toLong())
            val rawName = tags.optString("name").trim()
                .ifEmpty { tags.optString("brand").trim() }
                .ifEmpty { tags.optString("operator").trim() }
                .ifEmpty { tags.optString("ref").trim() }
                .ifEmpty { subtype }

            list += MapPoi(
                id = "${typeStr}_$rawId",
                name = rawName,
                category = category,
                subtype = subtype,
                lat = lat,
                lon = lon,
            )
        }
        return list
    }

    private fun classifyTags(tags: JSONObject): Pair<PoiCategory, String>? {
        val amenity = tags.optString("amenity")
        val shop = tags.optString("shop")
        val tourism = tags.optString("tourism")
        val place = tags.optString("place")
        val barrier = tags.optString("barrier")
        val junction = tags.optString("junction")
        val highway = tags.optString("highway")
        val leisure = tags.optString("leisure")
        val waterway = tags.optString("waterway")
        val natural = tags.optString("natural")
        val landuse = tags.optString("landuse")
        val studio = tags.optString("studio")
        val telecom = tags.optString("telecom")
        val manMade = tags.optString("man_made")
        val towerType = tags.optString("tower:type")
        val internetAccess = tags.optString("internet_access")

        // 0. Radio, Antenas y Señal (explícitos primero)
        if (studio == "radio" || amenity == "studio") {
            return PoiCategory.RADIO_SENAL to "Emisora / Estudio Radio"
        }
        if (telecom == "broadcasting") {
            return PoiCategory.RADIO_SENAL to "Transmisor / Emisora"
        }
        if (amenity == "communications_tower") {
            return PoiCategory.RADIO_SENAL to "Torre de Comunicaciones"
        }
        if (manMade == "tower" && towerType == "communication") {
            return PoiCategory.RADIO_SENAL to "Antena / Torre Telecom"
        }
        if (manMade == "mast") {
            return PoiCategory.RADIO_SENAL to "Antena / Repetidora"
        }
        if (amenity == "internet_cafe") {
            return PoiCategory.RADIO_SENAL to "Centro Internet / Wi-Fi"
        }

        // 1. Seguridad y Emergencias
        when (amenity) {
            "police" -> return PoiCategory.SEGURIDAD to "Estación de Policía"
            "fire_station" -> return PoiCategory.SEGURIDAD to "Bomberos"
            "hospital" -> return PoiCategory.SEGURIDAD to "Hospital"
            "clinic" -> return PoiCategory.SEGURIDAD to "Clínica"
            "pharmacy" -> return PoiCategory.SEGURIDAD to "Farmacia"
        }

        // 2. Combustible, Vías y Transporte
        if (amenity == "fuel") return PoiCategory.COMBUSTIBLE_VIAS to "Estación de Servicio"
        if (amenity == "bus_station") return PoiCategory.COMBUSTIBLE_VIAS to "Terminal de Bus"
        if (highway == "bus_stop") return PoiCategory.COMBUSTIBLE_VIAS to "Parada de Bus"
        if (barrier == "toll_booth") return PoiCategory.COMBUSTIBLE_VIAS to "Peaje"
        if (junction == "roundabout") return PoiCategory.COMBUSTIBLE_VIAS to "Redoma / Rotonda"
        if (highway == "motorway_junction") return PoiCategory.COMBUSTIBLE_VIAS to "Distribuidor Vial"
        when (shop) {
            "car_parts" -> return PoiCategory.COMBUSTIBLE_VIAS to "Repuestos Automotrices"
            "motorcycle" -> return PoiCategory.COMBUSTIBLE_VIAS to "Motos / Repuestos"
            "car_repair" -> return PoiCategory.COMBUSTIBLE_VIAS to "Taller Mecánico"
            "tyres" -> return PoiCategory.COMBUSTIBLE_VIAS to "Cauchera / Llantas"
        }

        // 3. Comercios y Servicios
        when (shop) {
            "mall" -> return PoiCategory.COMERCIOS to "Centro Comercial"
            "supermarket" -> return PoiCategory.COMERCIOS to "Supermercado"
            "convenience" -> return PoiCategory.COMERCIOS to "Abasto / Tienda"
            "hardware" -> return PoiCategory.COMERCIOS to "Ferretería"
        }
        when (amenity) {
            "bank" -> return PoiCategory.COMERCIOS to "Banco"
            "atm" -> return PoiCategory.COMERCIOS to "Cajero Automático"
            "post_office" -> return PoiCategory.COMERCIOS to "Correo / Encomiendas"
        }

        // 4. Comida y Bebida
        when (amenity) {
            "restaurant" -> return PoiCategory.COMIDA_BEBIDA to "Restaurante"
            "fast_food" -> return PoiCategory.COMIDA_BEBIDA to "Comida Rápida"
            "cafe" -> return PoiCategory.COMIDA_BEBIDA to "Cafetería"
            "ice_cream" -> return PoiCategory.COMIDA_BEBIDA to "Heladería"
        }
        when (shop) {
            "bakery" -> return PoiCategory.COMIDA_BEBIDA to "Panadería"
            "pastry" -> return PoiCategory.COMIDA_BEBIDA to "Dulcería / Pastelería"
            "confectionery" -> return PoiCategory.COMIDA_BEBIDA to "Confitería / Dulcería"
        }

        // 5. Alojamiento y Turismo
        when (tourism) {
            "hotel" -> return PoiCategory.ALOJAMIENTO_TURISMO to "Hotel"
            "motel" -> return PoiCategory.ALOJAMIENTO_TURISMO to "Motel"
            "guest_house" -> return PoiCategory.ALOJAMIENTO_TURISMO to "Posada"
            "attraction" -> return PoiCategory.ALOJAMIENTO_TURISMO to "Sitio Turístico"
            "viewpoint" -> return PoiCategory.ALOJAMIENTO_TURISMO to "Mirador"
        }
        if (leisure == "park") return PoiCategory.ALOJAMIENTO_TURISMO to "Parque"
        if (place == "square") return PoiCategory.ALOJAMIENTO_TURISMO to "Plaza"

        // 6. Geografía, Educación, Sectores y Otros
        if (waterway == "river") return PoiCategory.GEOGRAFIA_OTROS to "Río"
        if (natural == "water") return PoiCategory.GEOGRAFIA_OTROS to "Cuerpo de Agua"
        when (place) {
            "neighbourhood" -> return PoiCategory.GEOGRAFIA_OTROS to "Barrio / Sector"
            "suburb" -> return PoiCategory.GEOGRAFIA_OTROS to "Urbanización / Suburbio"
            "quarter" -> return PoiCategory.GEOGRAFIA_OTROS to "Sector / Zona"
        }
        when (amenity) {
            "place_of_worship" -> return PoiCategory.GEOGRAFIA_OTROS to "Iglesia / Templo"
            "grave_yard" -> return PoiCategory.GEOGRAFIA_OTROS to "Cementerio"
            "school" -> return PoiCategory.GEOGRAFIA_OTROS to "Escuela / Colegio"
            "university" -> return PoiCategory.GEOGRAFIA_OTROS to "Universidad"
        }
        if (landuse == "cemetery") return PoiCategory.GEOGRAFIA_OTROS to "Cementerio"

        // 7. Fallback Wi-Fi público si el nodo no pertenece a otra categoría principal
        if (internetAccess == "wlan") return PoiCategory.RADIO_SENAL to "Punto Wi-Fi / WLAN"

        return null
    }

    private fun ensureLoadedLocked(context: Context) {
        if (loadedDiskCache) return
        loadedDiskCache = true
        val file = File(context.filesDir, CACHE_FILENAME)
        if (!file.exists()) return
        runCatching {
            val arr = JSONArray(file.readText())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val catName = o.optString("cat")
                val category = runCatching { PoiCategory.valueOf(catName) }.getOrNull() ?: continue
                val poi = MapPoi(
                    id = id,
                    name = o.optString("name"),
                    category = category,
                    subtype = o.optString("sub"),
                    lat = o.getDouble("lat"),
                    lon = o.getDouble("lon"),
                )
                inMemoryPois[id] = poi
            }
        }
    }

    private fun saveToDiskLocked(context: Context) {
        runCatching {
            val arr = JSONArray()
            inMemoryPois.values.forEach { p ->
                arr.put(
                    JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("cat", p.category.name)
                        put("sub", p.subtype)
                        put("lat", p.lat)
                        put("lon", p.lon)
                    },
                )
            }
            File(context.filesDir, CACHE_FILENAME).writeText(arr.toString())
        }
    }
}
