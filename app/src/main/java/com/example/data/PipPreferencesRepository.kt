package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.PhosphorPreset
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.pipDataStore: DataStore<Preferences> by preferencesDataStore(name = "pipboy_os_prefs")

data class PersistedSnapshot(
    val settings: PipSettings,
    val pinnedPackages: Set<String>,
    val mapPrimaryMode: MapPrimaryMode,
    val mapStyle: MapVisualStyle,
    val mapGreenFilterEnabled: Boolean,
    val googleMapsGreenFilterEnabled: Boolean,
    val mapZoom: Float,
    val mapWebZoom: Int,
    val preferWebMap: Boolean,
    val selectedMusicFolders: Set<String>,
    val hiddenMusicFolders: Set<String>,
    val savedSafFolderUris: Set<String>,
    val musicSortOrder: MusicSortOrder,
    val quests: List<QuestItem>,
    val notes: List<HoloNote>,
    val waypoints: List<MapWaypoint>,
    val downloadedZones: List<DownloadedMapZone>,
    val specialValues: Map<String, Int>,
    val activePerkIds: Set<String>,
)

class PipPreferencesRepository(private val context: Context) {

    private val displayPrefs = context.getSharedPreferences(DISPLAY_PREFS_NAME, Context.MODE_PRIVATE)
    private val healthPrefs = context.getSharedPreferences(HEALTH_PREFS_NAME, Context.MODE_PRIVATE)

    fun readFullscreenImmersiveSync(): Boolean =
        displayPrefs.getBoolean(KEY_FULLSCREEN_HIDE_STATUS_BAR, true)

    fun saveFullscreenImmersiveSync(enabled: Boolean) {
        displayPrefs.edit().putBoolean(KEY_FULLSCREEN_HIDE_STATUS_BAR, enabled).apply()
    }

    data class DailyStepRecord(
        val steps: Int,
        val dateYyyyMmDd: String,
        val lastHwCounterTotal: Float,
    )

    data class SavedPpgRecord(
        val bpm: Int?,
        val spo2: Int?,
        val timeText: String?,
    )

    fun readDailyStepsSync(todayYyyyMmDd: String): DailyStepRecord {
        val savedDate = healthPrefs.getString(KEY_STEPS_DATE, "") ?: ""
        val savedHw = healthPrefs.getFloat(KEY_HW_STEP_TOTAL, -1f)
        return if (savedDate == todayYyyyMmDd) {
            DailyStepRecord(
                steps = healthPrefs.getInt(KEY_DAILY_STEPS, 0).coerceAtLeast(0),
                dateYyyyMmDd = savedDate,
                lastHwCounterTotal = savedHw,
            )
        } else {
            // Midnight / new day rollover: reset daily steps to 0 while preserving hardware baseline
            healthPrefs.edit()
                .putInt(KEY_DAILY_STEPS, 0)
                .putString(KEY_STEPS_DATE, todayYyyyMmDd)
                .apply()
            DailyStepRecord(
                steps = 0,
                dateYyyyMmDd = todayYyyyMmDd,
                lastHwCounterTotal = savedHw,
            )
        }
    }

    fun saveDailyStepsSync(steps: Int, dateYyyyMmDd: String, lastHwCounterTotal: Float? = null) {
        val editor = healthPrefs.edit()
            .putInt(KEY_DAILY_STEPS, steps.coerceAtLeast(0))
            .putString(KEY_STEPS_DATE, dateYyyyMmDd)
        if (lastHwCounterTotal != null) {
            editor.putFloat(KEY_HW_STEP_TOTAL, lastHwCounterTotal)
        }
        editor.apply()
    }

    fun readSavedPpgSync(): SavedPpgRecord {
        val bpm = healthPrefs.getInt(KEY_LAST_PPG_BPM, -1).takeIf { it in 35..220 }
        val spo2 = healthPrefs.getInt(KEY_LAST_PPG_SPO2, -1).takeIf { it in 70..100 }
        val time = healthPrefs.getString(KEY_LAST_PPG_TIME, null)
        return SavedPpgRecord(bpm = bpm, spo2 = spo2, timeText = time)
    }

    fun savePpgResultSync(bpm: Int, spo2: Int, timeText: String) {
        healthPrefs.edit()
            .putInt(KEY_LAST_PPG_BPM, bpm)
            .putInt(KEY_LAST_PPG_SPO2, spo2)
            .putString(KEY_LAST_PPG_TIME, timeText)
            .apply()
    }

    private companion object {
        const val DISPLAY_PREFS_NAME = "pipboy_display_prefs"
        const val KEY_FULLSCREEN_HIDE_STATUS_BAR = "fullscreen_hide_status_bar"
        const val HEALTH_PREFS_NAME = "pipboy_health_prefs"
        const val KEY_DAILY_STEPS = "daily_phone_steps"
        const val KEY_STEPS_DATE = "daily_steps_date"
        const val KEY_HW_STEP_TOTAL = "hw_step_counter_total"
        const val KEY_LAST_PPG_BPM = "last_ppg_bpm"
        const val KEY_LAST_PPG_SPO2 = "last_ppg_spo2"
        const val KEY_LAST_PPG_TIME = "last_ppg_time"
        const val MUSIC_CACHE_FILENAME = "pip_music_library_cache.json"
    }

    private object Keys {
        val PRESET = stringPreferencesKey("preset_id")
        val SCANLINE_OPACITY = floatPreferencesKey("scanline_opacity")
        val GLOW_STRENGTH = floatPreferencesKey("glow_strength")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val USE_24H = booleanPreferencesKey("use_24h")
        val USE_METRIC = booleanPreferencesKey("use_metric")
        val CRT_FLICKER = booleanPreferencesKey("crt_flicker")
        val HAPTICS = booleanPreferencesKey("haptics")
        val NIGHT_MODE = booleanPreferencesKey("night_mode")
        val AMOLED_SLEEP_GUARD = booleanPreferencesKey("amoled_sleep_guard")
        val PHONE_PEDOMETER = booleanPreferencesKey("phone_pedometer_enabled")
        val AUTO_OPTIMIZE = booleanPreferencesKey("auto_optimize_enabled")
        val STEP_GOAL = intPreferencesKey("step_goal")
        val USER_WEIGHT_KG = floatPreferencesKey("user_weight_kg")
        val USER_HEIGHT_CM = floatPreferencesKey("user_height_cm")
        val PINNED_PACKAGES = stringSetPreferencesKey("pinned_packages")
        val MAP_PRIMARY_MODE = stringPreferencesKey("map_primary_mode")
        val MAP_STYLE = stringPreferencesKey("map_style")
        val MAP_GREEN_FILTER = booleanPreferencesKey("map_green_filter")
        val GMAPS_GREEN_FILTER = booleanPreferencesKey("gmaps_green_filter")
        val MAP_ZOOM = floatPreferencesKey("map_zoom")
        val MAP_WEB_ZOOM = intPreferencesKey("map_web_zoom")
        val PREFER_WEB_MAP = booleanPreferencesKey("prefer_web_map")
        val SELECTED_MUSIC_FOLDERS = stringSetPreferencesKey("selected_music_folders")
        val HIDDEN_MUSIC_FOLDERS = stringSetPreferencesKey("hidden_music_folders")
        val SAVED_SAF_FOLDER_URIS = stringSetPreferencesKey("saved_saf_folder_uris")
        val MUSIC_SORT_ORDER = stringPreferencesKey("music_sort_order")
        val QUESTS_JSON = stringPreferencesKey("quests_json")
        val NOTES_JSON = stringPreferencesKey("notes_json")
        val WAYPOINTS_JSON = stringPreferencesKey("waypoints_json")
        val DOWNLOADED_ZONES_JSON = stringPreferencesKey("downloaded_zones_json")
        val SPECIAL_JSON = stringPreferencesKey("special_json")
        val ACTIVE_PERKS = stringSetPreferencesKey("active_perks")
        val CROSSFADE_DURATION_SEC = floatPreferencesKey("crossfade_duration_sec")
        val CROSSFADE_MANUAL_CHANGE = booleanPreferencesKey("crossfade_manual_change")
        val CROSSFADE_EXPONENTIAL = booleanPreferencesKey("crossfade_exponential")
    }

    val snapshotFlow: Flow<PersistedSnapshot> = context.pipDataStore.data.map { prefs ->
        val settings = PipSettings(
            preset = PhosphorPreset.fromId(prefs[Keys.PRESET] ?: PhosphorPreset.GREEN.id),
            scanlineOpacity = prefs[Keys.SCANLINE_OPACITY] ?: 0.38f,
            glowStrength = prefs[Keys.GLOW_STRENGTH] ?: 1.0f,
            fontScale = prefs[Keys.FONT_SCALE] ?: 1.0f,
            use24HourClock = prefs[Keys.USE_24H] ?: true,
            useMetricUnits = prefs[Keys.USE_METRIC] ?: true,
            crtFlickerEnabled = prefs[Keys.CRT_FLICKER] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            nightModeEnabled = prefs[Keys.NIGHT_MODE] ?: false,
            amoledSleepGuardEnabled = prefs[Keys.AMOLED_SLEEP_GUARD] ?: true,
            fullscreenImmersiveEnabled = readFullscreenImmersiveSync(),
            phonePedometerEnabled = prefs[Keys.PHONE_PEDOMETER] ?: true,
            autoOptimizeEnabled = prefs[Keys.AUTO_OPTIMIZE] ?: true,
            stepGoal = prefs[Keys.STEP_GOAL] ?: 8000,
            userWeightKg = (prefs[Keys.USER_WEIGHT_KG] ?: 70f).coerceIn(35f, 160f),
            userHeightCm = (prefs[Keys.USER_HEIGHT_CM] ?: 170f).coerceIn(130f, 215f),
            crossfadeDurationSec = (prefs[Keys.CROSSFADE_DURATION_SEC] ?: 2.5f).coerceIn(0.5f, 10.0f),
            crossfadeOnManualChange = prefs[Keys.CROSSFADE_MANUAL_CHANGE] ?: true,
            exponentialCrossfade = prefs[Keys.CROSSFADE_EXPONENTIAL] ?: true,
        )

        val mapPrimaryModeName = prefs[Keys.MAP_PRIMARY_MODE] ?: MapPrimaryMode.OFFLINE_LOCAL.name
        val resolvedPrimaryMode = runCatching { MapPrimaryMode.valueOf(mapPrimaryModeName) }
            .getOrDefault(MapPrimaryMode.OFFLINE_LOCAL)

        val mapStyleName = prefs[Keys.MAP_STYLE] ?: MapVisualStyle.FALLOUT_3.name
        val resolvedMapStyle = runCatching { MapVisualStyle.valueOf(mapStyleName) }
            .getOrDefault(MapVisualStyle.FALLOUT_3)

        val mapGreenFilter = prefs[Keys.MAP_GREEN_FILTER] ?: resolvedMapStyle.defaultGreenFilter
        val gmapsGreenFilter = prefs[Keys.GMAPS_GREEN_FILTER] ?: false

        val sortOrderName = prefs[Keys.MUSIC_SORT_ORDER] ?: MusicSortOrder.NEWEST.name
        val resolvedSortOrder = runCatching { MusicSortOrder.valueOf(sortOrderName) }
            .getOrDefault(MusicSortOrder.NEWEST)

        PersistedSnapshot(
            settings = settings,
            pinnedPackages = prefs[Keys.PINNED_PACKAGES] ?: emptySet(),
            mapPrimaryMode = resolvedPrimaryMode,
            mapStyle = resolvedMapStyle,
            mapGreenFilterEnabled = mapGreenFilter,
            googleMapsGreenFilterEnabled = gmapsGreenFilter,
            mapZoom = (prefs[Keys.MAP_ZOOM] ?: 1.0f).coerceIn(0.5f, 2.6f),
            mapWebZoom = (prefs[Keys.MAP_WEB_ZOOM] ?: 14).coerceIn(5, 20),
            preferWebMap = prefs[Keys.PREFER_WEB_MAP] ?: true,
            selectedMusicFolders = prefs[Keys.SELECTED_MUSIC_FOLDERS] ?: emptySet(),
            hiddenMusicFolders = prefs[Keys.HIDDEN_MUSIC_FOLDERS] ?: emptySet(),
            savedSafFolderUris = prefs[Keys.SAVED_SAF_FOLDER_URIS] ?: emptySet(),
            musicSortOrder = resolvedSortOrder,
            quests = decodeQuests(prefs[Keys.QUESTS_JSON]),
            notes = decodeNotes(prefs[Keys.NOTES_JSON]),
            waypoints = decodeWaypoints(prefs[Keys.WAYPOINTS_JSON]),
            downloadedZones = decodeDownloadedZones(prefs[Keys.DOWNLOADED_ZONES_JSON]),
            specialValues = decodeSpecial(prefs[Keys.SPECIAL_JSON]),
            activePerkIds = prefs[Keys.ACTIVE_PERKS] ?: defaultPerks().filter { it.active }.map { it.id }.toSet(),
        )
    }

    suspend fun saveSettings(settings: PipSettings) {
        saveFullscreenImmersiveSync(settings.fullscreenImmersiveEnabled)
        context.pipDataStore.edit { prefs ->
            prefs[Keys.PRESET] = settings.preset.id
            prefs[Keys.SCANLINE_OPACITY] = settings.scanlineOpacity
            prefs[Keys.GLOW_STRENGTH] = settings.glowStrength
            prefs[Keys.FONT_SCALE] = settings.fontScale
            prefs[Keys.USE_24H] = settings.use24HourClock
            prefs[Keys.USE_METRIC] = settings.useMetricUnits
            prefs[Keys.CRT_FLICKER] = settings.crtFlickerEnabled
            prefs[Keys.HAPTICS] = settings.hapticsEnabled
            prefs[Keys.NIGHT_MODE] = settings.nightModeEnabled
            prefs[Keys.AMOLED_SLEEP_GUARD] = settings.amoledSleepGuardEnabled
            prefs[Keys.PHONE_PEDOMETER] = settings.phonePedometerEnabled
            prefs[Keys.AUTO_OPTIMIZE] = settings.autoOptimizeEnabled
            prefs[Keys.STEP_GOAL] = settings.stepGoal
            prefs[Keys.USER_WEIGHT_KG] = settings.userWeightKg
            prefs[Keys.USER_HEIGHT_CM] = settings.userHeightCm
            prefs[Keys.CROSSFADE_DURATION_SEC] = settings.crossfadeDurationSec
            prefs[Keys.CROSSFADE_MANUAL_CHANGE] = settings.crossfadeOnManualChange
            prefs[Keys.CROSSFADE_EXPONENTIAL] = settings.exponentialCrossfade
        }
    }

    suspend fun savePinnedPackages(packages: Set<String>) {
        context.pipDataStore.edit { it[Keys.PINNED_PACKAGES] = packages }
    }

    suspend fun saveMapPreferences(
        primaryMode: MapPrimaryMode,
        style: MapVisualStyle,
        greenFilterEnabled: Boolean,
        googleMapsGreenFilterEnabled: Boolean,
        mapZoom: Float,
        mapWebZoom: Int,
        preferWebMap: Boolean,
    ) {
        context.pipDataStore.edit { prefs ->
            prefs[Keys.MAP_PRIMARY_MODE] = primaryMode.name
            prefs[Keys.MAP_STYLE] = style.name
            prefs[Keys.MAP_GREEN_FILTER] = greenFilterEnabled
            prefs[Keys.GMAPS_GREEN_FILTER] = googleMapsGreenFilterEnabled
            prefs[Keys.MAP_ZOOM] = mapZoom
            prefs[Keys.MAP_WEB_ZOOM] = mapWebZoom
            prefs[Keys.PREFER_WEB_MAP] = preferWebMap
        }
    }

    suspend fun saveMusicPreferences(
        selectedFolders: Set<String>,
        hiddenFolders: Set<String>,
        safFolderUris: Set<String>,
        sortOrder: MusicSortOrder,
    ) {
        context.pipDataStore.edit { prefs ->
            prefs[Keys.SELECTED_MUSIC_FOLDERS] = selectedFolders
            prefs[Keys.HIDDEN_MUSIC_FOLDERS] = hiddenFolders
            prefs[Keys.SAVED_SAF_FOLDER_URIS] = safFolderUris
            prefs[Keys.MUSIC_SORT_ORDER] = sortOrder.name
        }
    }

    fun saveMusicLibraryCacheSync(tracks: List<LocalAudioTrack>) {
        runCatching {
            val arr = JSONArray()
            tracks.forEach { t ->
                arr.put(
                    JSONObject().apply {
                        put("id", t.id)
                        put("title", t.title)
                        put("artist", t.artist)
                        put("folderName", t.folderName)
                        put("folderPath", t.folderPath)
                        put("durationMs", t.durationMs)
                        put("extension", t.extension)
                        put("sizeLabel", t.sizeLabel)
                        put("uriString", t.uriString)
                        put("dateModifiedMs", t.dateModifiedMs)
                    },
                )
            }
            File(context.filesDir, MUSIC_CACHE_FILENAME).writeText(arr.toString())
        }
    }

    fun hasMusicLibraryCacheSync(): Boolean =
        File(context.filesDir, MUSIC_CACHE_FILENAME).exists()

    fun readMusicLibraryCacheSync(): List<LocalAudioTrack> {
        val file = File(context.filesDir, MUSIC_CACHE_FILENAME)
        if (!file.exists()) return emptyList()
        return runCatching {
            val raw = file.readText()
            if (raw.isBlank()) return emptyList()
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        LocalAudioTrack(
                            id = o.getString("id"),
                            title = o.getString("title"),
                            artist = o.optString("artist", "ARCHIVO LOCAL"),
                            folderName = o.optString("folderName", "MÚSICA"),
                            folderPath = o.optString("folderPath", "RAÍZ"),
                            durationMs = o.optLong("durationMs", 0L),
                            extension = o.optString("extension", "MP3"),
                            sizeLabel = o.optString("sizeLabel", "-- KB"),
                            uriString = o.getString("uriString"),
                            dateModifiedMs = o.optLong("dateModifiedMs", 0L),
                        ),
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    suspend fun saveQuests(quests: List<QuestItem>) {
        val arr = JSONArray()
        quests.forEach { q ->
            arr.put(
                JSONObject().apply {
                    put("id", q.id)
                    put("title", q.title)
                    put("detail", q.detail)
                    put("completed", q.completed)
                },
            )
        }
        context.pipDataStore.edit { it[Keys.QUESTS_JSON] = arr.toString() }
    }

    suspend fun saveNotes(notes: List<HoloNote>) {
        val arr = JSONArray()
        notes.forEach { n ->
            arr.put(
                JSONObject().apply {
                    put("id", n.id)
                    put("title", n.title)
                    put("body", n.body)
                    put("timestamp", n.timestamp)
                },
            )
        }
        context.pipDataStore.edit { it[Keys.NOTES_JSON] = arr.toString() }
    }

    suspend fun saveWaypoints(waypoints: List<MapWaypoint>) {
        val arr = JSONArray()
        waypoints.forEach { w ->
            arr.put(
                JSONObject().apply {
                    put("id", w.id)
                    put("name", w.name)
                    put("x", w.xNorm.toDouble())
                    put("y", w.yNorm.toDouble())
                    put("type", w.type)
                    if (w.lat != null && w.lon != null) {
                        put("lat", w.lat)
                        put("lon", w.lon)
                    }
                },
            )
        }
        context.pipDataStore.edit { it[Keys.WAYPOINTS_JSON] = arr.toString() }
    }

    suspend fun saveDownloadedZones(zones: List<DownloadedMapZone>) {
        val arr = JSONArray()
        zones.forEach { z ->
            arr.put(
                JSONObject().apply {
                    put("id", z.id)
                    put("name", z.name)
                    put("layerDir", z.layerDir)
                    put("north", z.north)
                    put("south", z.south)
                    put("east", z.east)
                    put("west", z.west)
                    put("centerLat", z.centerLat)
                    put("centerLon", z.centerLon)
                    put("focusZoom", z.focusZoom.toDouble())
                    put("minZoom", z.minZoom)
                    put("maxZoom", z.maxZoom)
                    put("tileCount", z.tileCount)
                    put("estimatedMb", z.estimatedMb.toDouble())
                    put("createdAtMs", z.createdAtMs)
                },
            )
        }
        context.pipDataStore.edit { it[Keys.DOWNLOADED_ZONES_JSON] = arr.toString() }
    }

    suspend fun saveSpecialValues(values: Map<String, Int>) {
        val obj = JSONObject()
        values.forEach { (k, v) -> obj.put(k, v) }
        context.pipDataStore.edit { it[Keys.SPECIAL_JSON] = obj.toString() }
    }

    suspend fun saveActivePerks(perkIds: Set<String>) {
        context.pipDataStore.edit { it[Keys.ACTIVE_PERKS] = perkIds }
    }

    suspend fun resetDefaults() {
        saveFullscreenImmersiveSync(true)
        context.pipDataStore.edit { it.clear() }
    }

    private fun decodeQuests(raw: String?): List<QuestItem> {
        if (raw.isNullOrBlank()) return defaultQuests()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        QuestItem(
                            id = o.getString("id"),
                            title = o.getString("title"),
                            detail = o.optString("detail", ""),
                            completed = o.optBoolean("completed", false),
                        ),
                    )
                }
            }
        }.getOrElse { defaultQuests() }
    }

    private fun decodeNotes(raw: String?): List<HoloNote> {
        if (raw.isNullOrBlank()) return defaultNotes()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        HoloNote(
                            id = o.getString("id"),
                            title = o.getString("title"),
                            body = o.getString("body"),
                            timestamp = o.optString("timestamp", "HOY"),
                        ),
                    )
                }
            }
        }.getOrElse { defaultNotes() }
    }

    private fun decodeWaypoints(raw: String?): List<MapWaypoint> {
        if (raw.isNullOrBlank()) return defaultWaypoints()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        MapWaypoint(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            xNorm = o.getDouble("x").toFloat(),
                            yNorm = o.getDouble("y").toFloat(),
                            type = o.optString("type", "CUSTOM"),
                            lat = if (o.has("lat")) o.getDouble("lat") else null,
                            lon = if (o.has("lon")) o.getDouble("lon") else null,
                        ),
                    )
                }
            }
        }.getOrElse { defaultWaypoints() }
    }

    private fun decodeDownloadedZones(raw: String?): List<DownloadedMapZone> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        DownloadedMapZone(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            layerDir = o.optString("layerDir", "streets"),
                            north = o.getDouble("north"),
                            south = o.getDouble("south"),
                            east = o.getDouble("east"),
                            west = o.getDouble("west"),
                            centerLat = o.getDouble("centerLat"),
                            centerLon = o.getDouble("centerLon"),
                            focusZoom = o.optDouble("focusZoom", 13.0).toFloat(),
                            minZoom = o.optInt("minZoom", 9),
                            maxZoom = o.optInt("maxZoom", 15),
                            tileCount = o.optInt("tileCount", 0),
                            estimatedMb = o.optDouble("estimatedMb", 0.0).toFloat(),
                            createdAtMs = o.optLong("createdAtMs", 0L),
                        ),
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun decodeSpecial(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { k -> put(k, obj.getInt(k)) }
            }
        }.getOrElse { emptyMap() }
    }
}
