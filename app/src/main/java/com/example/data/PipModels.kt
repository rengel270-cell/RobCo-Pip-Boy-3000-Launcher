package com.example.data

import androidx.annotation.DrawableRes
import com.example.ActiveStatusNotification
import com.example.InterceptedNotification
import com.example.R
import com.example.system.TerminalNetworkType
import com.example.ui.theme.PhosphorPreset

enum class MainTab(val title: String) {
    STAT("STAT"),
    INV("INV"),
    DATA("DATA"),
    MAP("MAP"),
    RADIO("RADIO"),
    SYS("SYS"),
}

enum class StatSubTab(val label: String) {
    STATUS("STATUS"),
    VITALS("VITALS"),
    SPECIAL("SPECIAL"),
    PERKS("PERKS"),
}

enum class InvSubTab(val label: String) {
    APPS("APPS"),
    GALERIA("GALERÍA"),
    EQUIPO("EQUIPO"),
}

enum class DataSubTab(val label: String) {
    MISIONES("MISIONES"),
    NOTAS("NOTAS"),
    REGISTRO("REGISTRO"),
}

enum class MapSubTab(val label: String) {
    LOCAL("LOCAL"),
    MUNDIAL("MUNDIAL"),
    BRUJULA("BRÚJULA"),
}

enum class VaultMood(
    val label: String,
    val shortLabel: String,
    @DrawableRes val drawableRes: Int,
    val description: String,
) {
    NORMAL("NORMAL", "NORMAL", R.drawable.vb_normal, "Estado estándar en equilibrio."),
    FELIZ_THUMBS_UP("FELIZ / THUMBS UP", "FELIZ", R.drawable.vb_feliz, "Pulgar arriba, energía y ánimo óptimo."),
    CANSADO("CANSADO", "CANSADO", R.drawable.vb_cansado, "Batería baja o fatiga detectada."),
    ALERTA("ALERTA", "ALERTA", R.drawable.vb_alerta, "Alerta de radiación o aviso urgente."),
    EXPLORADOR("EXPLORADOR", "EXPLORA", R.drawable.vb_explorador, "Explorando sector y apps instaladas."),
    RADIO_MUSICA("RADIO / MÚSICA", "RADIO", R.drawable.vb_radio, "Sintonizando estación o audio local."),
    CARDIO_CORRER("CARDIO / CORRER", "CARDIO", R.drawable.vb_cardio, "Ritmo cardíaco activo o paso rápido."),
    CARGANDO("CARGANDO", "CARGA", R.drawable.vb_cargando, "Núcleo en carga eléctrica activa."),
    HERIDO_CRITICO("HERIDO / CRÍTICO", "CRÍTICO", R.drawable.vb_herido, "Salud crítica o exceso de RADs."),
    COMBATE("COMBATE", "COMBATE", R.drawable.vb_combate, "Modo combate y alerta táctica."),
    PENSATIVO("PENSATIVO", "PIENSA", R.drawable.vb_pensativo, "Revisando mapa, notas y bitácora."),
    VICTORIA("VICTORIA", "VICTORIA", R.drawable.vb_victoria, "Meta diaria de pasos o misión cumplida."),
    SIGILO("SIGILO", "SIGILO", R.drawable.vb_sigilo, "Luz ambiental baja, modo sigilo AMOLED."),
    CIENTIFICO("CIENTÍFICO", "CIENCIA", R.drawable.vb_cientifico, "Analizando telemetría y sensores."),
    CURACION_STIMPAK("CURACIÓN / STIMPAK", "STIMPAK", R.drawable.vb_stimpak, "Stimpak o RadAway recién aplicado."),
    REPARACION("REPARACIÓN", "REPARA", R.drawable.vb_reparacion, "Calibración del sistema y ajustes."),
    FORTUNA_CHAPAS("FORTUNA / CHAPAS", "FORTUNA", R.drawable.vb_fortuna, "Suerte alta y recursos favorables."),
    TACTICO_BRUJULA("TÁCTICO / BRÚJULA", "TÁCTICO", R.drawable.vb_tactico, "Navegación GPS, radar y brújula."),
    DORMIR_REPOSO("DORMIR / REPOSO", "REPOSO", R.drawable.vb_dormir, "Modo reposo nocturno y calma."),
    CARISMA_TRATO("CARISMA / TRATO", "CARISMA", R.drawable.vb_carisma, "Comunicación activa o notificación entrante."),
    FESTEJO_NUKA("FESTEJO / NUKA", "NUKA", R.drawable.vb_festejo, "Hidratación o celebración de hito."),
    MEDICO("MÉDICO", "MÉDICO", R.drawable.vb_medico, "Monitorización vital ECG y cámara PPG."),
    FUERZA("FUERZA", "FUERZA", R.drawable.vb_fuerza, "Máxima vitalidad y potencia física."),
    SARCASMO_SHOCK("SARCASMO / SHOCK", "SHOCK", R.drawable.vb_sarcasmo, "Lectura inesperada o estado atónito."),
}

enum class MapPrimaryMode(val label: String, val shortLabel: String) {
    OFFLINE_LOCAL("MODO OFFLINE (PAÍS / LOCAL)", "MODO OFFLINE"),
    WEB_GOOGLE_MAPS("MODO WEB (GOOGLE MAPS)", "MODO WEB (GMAPS)"),
}

enum class MapVisualStyle(val label: String, val defaultGreenFilter: Boolean) {
    FALLOUT_76("FALLOUT 76", true),
    FALLOUT_3("FALLOUT 3", true),
    REAL_STREETS("REAL (CALLES)", false),
    SATELLITE("SATELITAL", false),
}

enum class PoiCategory(
    val id: String,
    val label: String,
    val shortLabel: String,
    val colorHex: String,
    val badgeSymbol: String,
) {
    SEGURIDAD("seguridad", "Seguridad y Emergencias", "EMERG.", "#FF5252", "+"),
    COMBUSTIBLE_VIAS("combustible", "Combustible y Vías", "VÍAS/GAS", "#FFB300", "G"),
    COMERCIOS("comercios", "Comercios y Servicios", "COMERCIO", "#38BDF8", "$"),
    COMIDA_BEBIDA("comida", "Comida y Bebida", "COMIDA", "#F472B6", "C"),
    ALOJAMIENTO_TURISMO("turismo", "Alojamiento y Turismo", "TURISMO", "#A78BFA", "H"),
    RADIO_SENAL("radio", "Radio, Antenas y Señal", "RADIO", "#26FF6B", "R"),
    GEOGRAFIA_OTROS("geografia", "Geografía, Educación y Otros", "GEOGRAF.", "#34D399", "G"),
}

data class MapPoi(
    val id: String,
    val name: String,
    val category: PoiCategory,
    val subtype: String,
    val lat: Double,
    val lon: Double,
)

data class SpecialAttr(
    val code: String,
    val name: String,
    val description: String,
    val value: Int,
)

data class PerkItem(
    val id: String,
    val name: String,
    val rank: Int,
    val maxRank: Int,
    val summary: String,
    val active: Boolean,
)

data class LauncherAppInfo(
    val packageName: String,
    val label: String,
    val isPinned: Boolean = false,
)

data class GalleryItem(
    val id: String,
    val title: String,
    val meta: String,
    @DrawableRes val drawableRes: Int? = null,
    val contentUri: String? = null,
)

data class LocalFileEntry(
    val id: String,
    val name: String,
    val mimeType: String,
    val sizeLabel: String,
    val uriString: String,
)

data class LocalAudioTrack(
    val id: String,
    val title: String,
    val artist: String = "ARCHIVO LOCAL",
    val folderName: String = "LOCAL",
    val folderPath: String = "LOCAL",
    val durationMs: Long = 0L,
    val extension: String = "AUDIO",
    val sizeLabel: String,
    val uriString: String,
    val dateModifiedMs: Long = 0L,
)

enum class MusicSortOrder(val label: String) {
    NEWEST("MÁS NUEVAS"),
    OLDEST("MÁS VIEJAS"),
    TITLE_AZ("A–Z"),
}

data class MusicFolder(
    val path: String,
    val name: String,
    val trackCount: Int,
)

data class QuestItem(
    val id: String,
    val title: String,
    val detail: String,
    val completed: Boolean = false,
)

data class HoloNote(
    val id: String,
    val title: String,
    val body: String,
    val timestamp: String,
)

data class LogEntry(
    val time: String,
    val message: String,
)

data class MapWaypoint(
    val id: String,
    val name: String,
    val xNorm: Float,
    val yNorm: Float,
    val type: String,
    val lat: Double? = null,
    val lon: Double? = null,
)

data class MapSearchResult(
    val name: String,
    val lat: Double,
    val lon: Double,
    val type: String,
)

data class RoutePoint(
    val lat: Double,
    val lon: Double,
)

data class DownloadedMapZone(
    val id: String,
    val name: String,
    val layerDir: String,
    val north: Double,
    val south: Double,
    val east: Double,
    val west: Double,
    val centerLat: Double,
    val centerLon: Double,
    val focusZoom: Float,
    val minZoom: Int,
    val maxZoom: Int,
    val tileCount: Int,
    val estimatedMb: Float,
    val createdAtMs: Long,
)

data class RadioStation(
    val id: String,
    val name: String,
    val freq: String,
    val genre: String,
    val baseHz: Float,
    val mode: Int,
)

data class PipSettings(
    val preset: PhosphorPreset = PhosphorPreset.GREEN,
    val scanlineOpacity: Float = 0.38f,
    val glowStrength: Float = 1.0f,
    val fontScale: Float = 1.0f,
    val use24HourClock: Boolean = true,
    val useMetricUnits: Boolean = true,
    val crtFlickerEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val nightModeEnabled: Boolean = false,
    val amoledSleepGuardEnabled: Boolean = true,
    val fullscreenImmersiveEnabled: Boolean = true,
    val phonePedometerEnabled: Boolean = true,
    val autoOptimizeEnabled: Boolean = true,
    val stepGoal: Int = 8000,
    val userWeightKg: Float = 70f,
    val userHeightCm: Float = 170f,
    val crossfadeDurationSec: Float = 2.5f,
    val crossfadeOnManualChange: Boolean = true,
    val exponentialCrossfade: Boolean = true,
)

data class TelemetryState(
    val bpm: Int? = null,
    val spo2: Int? = null,
    val lastPpgTimeText: String? = null,
    val phoneSteps: Int = 0,
    val batteryPct: Int = 85,
    val batteryTempC: Float = 31.4f,
    val batteryVoltageMv: Int = 4120,
    val isCharging: Boolean = false,
    val weatherTempC: Float? = null,
    val weatherStatus: String = "TEMPLADO",
    val weatherSource: String = "LOCAL",
    val accelX: Float = 0f,
    val accelY: Float = 0f,
    val accelZ: Float = 9.81f,
    val lightLux: Float = 120f,
    val compassAzimuthDeg: Float = 0f,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val gpsAccuracyM: Float? = null,
    val speedKmh: Float = 0f,
) {
    fun calculatedCaloriesKcal(weightKg: Float): Int =
        (phoneSteps * 0.04 * (weightKg.coerceIn(35f, 160f) / 70.0)).toInt()

    fun calculatedDistanceKm(heightCm: Float): Float =
        (phoneSteps * 0.00078 * (heightCm.coerceIn(130f, 215f) / 170.0)).toFloat()

    val estimatedActiveMinutes: Int
        get() = (phoneSteps / 100f).toInt()
}

data class PipUiState(
    val activeTab: MainTab = MainTab.STAT,
    val statSubTab: StatSubTab = StatSubTab.STATUS,
    val invSubTab: InvSubTab = InvSubTab.APPS,
    val dataSubTab: DataSubTab = DataSubTab.MISIONES,
    val mapSubTab: MapSubTab = MapSubTab.LOCAL,
    val vaultMood: VaultMood = VaultMood.NORMAL,
    val isAutoMoodEnabled: Boolean = true,
    val lastNotificationAlertTimestampMs: Long = 0L,
    val lastTreatmentTimestampMs: Long = 0L,
    val lastHydrateTimestampMs: Long = 0L,
    val hoursText: String = "12",
    val minutesText: String = "22",
    val secondsText: String = "00",
    val amPmText: String = "24H",
    val dateText: String = "30.12.2026",
    val fullDateText: String = "MIÉRCOLES, 30 DIC 2026",
    val statusBanner: String = "SYS // Launcher Pip-Boy 3000 AMOLED listo.",
    val isHardwareTorchOn: Boolean = false,
    val isScreenTorchActive: Boolean = false,
    val isPpgScannerOpen: Boolean = false,
    val isPpgMeasuring: Boolean = false,
    val ppgProgress: Float = 0f,
    val ppgRemainingSec: Int = 16,
    val ppgFingerDetected: Boolean = false,
    val ppgSignalQuality: Float = 0f,
    val ppgWaveHistory: List<Float> = emptyList(),
    val ppgStatusMessage: String = "Coloca la yema del dedo cubriendo cámara trasera y flash",
    val ppgErrorMessage: String? = null,
    val ppgSourceLabel: String = "ÓPTICO PPG",
    val areAnimationsActive: Boolean = true,
    val lowPowerFxDisabled: Boolean = false,
    val isOptimizing: Boolean = false,
    val optimizationScanLines: List<String> = emptyList(),
    val optimizationResultLabel: String? = null,
    val lastOptimizationTime: String? = null,
    val settings: PipSettings = PipSettings(),
    val telemetry: TelemetryState = TelemetryState(),
    val specialAttrs: List<SpecialAttr> = defaultSpecialAttrs(),
    val perks: List<PerkItem> = defaultPerks(),
    val installedApps: List<LauncherAppInfo> = emptyList(),
    val appSearchQuery: String = "",
    val onlyPinnedApps: Boolean = false,
    val wifiStatusLabel: String = "WI-FI",
    val isOnline: Boolean = true,
    val isBluetoothEnabled: Boolean = false,
    val terminalNetworkType: TerminalNetworkType = TerminalNetworkType.NONE,
    val screenBrightness: Float = -1f,
    val mediaVolume: Float = 0.65f,
    val galleryItems: List<GalleryItem> = defaultGalleryItems(),
    val devicePhotos: List<GalleryItem> = emptyList(),
    val hasMediaImagesPermission: Boolean = false,
    val hasMediaAudioPermission: Boolean = false,
    val localFiles: List<LocalFileEntry> = emptyList(),
    val selectedGalleryItem: GalleryItem? = null,
    val galleryCrtFilterOn: Boolean = true,
    val quests: List<QuestItem> = defaultQuests(),
    val notes: List<HoloNote> = defaultNotes(),
    val logs: List<LogEntry> = emptyList(),
    val mapPrimaryMode: MapPrimaryMode = MapPrimaryMode.OFFLINE_LOCAL,
    val mapStyle: MapVisualStyle = MapVisualStyle.FALLOUT_3,
    val mapGreenFilterEnabled: Boolean = true,
    val googleMapsGreenFilterEnabled: Boolean = false,
    val followGps: Boolean = true,
    val mapZoom: Float = 1.0f,
    val mapFloatZoom: Float = 14.5f,
    val mapWebZoom: Int = 14,
    val preferWebMap: Boolean = true,
    val mapPanX: Float = 0f,
    val mapPanY: Float = 0f,
    val mapFocusLat: Double? = null,
    val mapFocusLon: Double? = null,
    val isAreaPickerOpen: Boolean = false,
    val downloadedZones: List<DownloadedMapZone> = emptyList(),
    val mapSearchQuery: String = "",
    val isSearchingPlaces: Boolean = false,
    val mapSearchResults: List<MapSearchResult> = emptyList(),
    val mapDestinationLat: Double? = null,
    val mapDestinationLon: Double? = null,
    val mapDestinationName: String? = null,
    val isRoutingOsrm: Boolean = false,
    val routePoints: List<RoutePoint> = emptyList(),
    val routeDistanceKm: Float? = null,
    val routeDurationMin: Int? = null,
    val mapPois: List<MapPoi> = emptyList(),
    val selectedPoiCategories: Set<PoiCategory> = PoiCategory.entries.toSet(),
    val isFetchingPois: Boolean = false,
    val poiStatusLabel: String = "ACERCA ZOOM ≥ 13 O EXPLORA ZONA",
    val isCachingOfflineMap: Boolean = false,
    val offlineMapCacheLabel: String = "",
    val offlineMapCacheDone: Int = 0,
    val offlineMapCacheTotal: Int = 0,
    val cachedOfflineTileCount: Int = 0,
    val cachedOfflineBytes: Long = 0L,
    val isMotoModeActive: Boolean = false,
    val motoTripRunning: Boolean = false,
    val motoElapsedMs: Long = 0L,
    val motoDistanceKm: Float = 0f,
    val motoMaxSpeedKmh: Float = 0f,
    val motoAvgSpeedKmh: Float = 0f,
    val waypoints: List<MapWaypoint> = defaultWaypoints(),
    val hasLocationPermission: Boolean = false,
    val hasCameraPermission: Boolean = false,
    val hasActivityRecognitionPermission: Boolean = false,
    val isNotificationAccessEnabled: Boolean = false,
    val hudNotificationCount: Int = 0,
    val isNotificationCenterOpen: Boolean = false,
    val notifications: List<InterceptedNotification> = emptyList(),
    val activeStatusNotifications: List<ActiveStatusNotification> = emptyList(),
    val activeStatusNotificationCount: Int = 0,
    val stations: List<RadioStation> = defaultStations(),
    val activeStationId: String = "galaxia",
    val localTracks: List<LocalAudioTrack> = emptyList(),
    val musicFolders: List<MusicFolder> = emptyList(),
    val selectedMusicFolders: Set<String> = emptySet(),
    val hiddenMusicFolders: Set<String> = emptySet(),
    val savedSafFolderUris: Set<String> = emptySet(),
    val musicSortOrder: MusicSortOrder = MusicSortOrder.NEWEST,
    val musicSearchQuery: String = "",
    val isFolderManagerOpen: Boolean = false,
    val isScanningMusic: Boolean = false,
    val musicScanProgressCount: Int = 0,
    val musicScanStatusLabel: String = "",
    val activeLocalTrackId: String? = null,
    val isLocalAudioMode: Boolean = false,
    val isRadioPlaying: Boolean = false,
    val audioPositionMs: Long = 0L,
    val audioDurationMs: Long = 0L,
    val radioVolume: Float = 0.65f,
    val activeDeckLabel: String = "DECK A",
    val incomingDeckLabel: String? = null,
    val isCrossfading: Boolean = false,
    val crossfadeProgress: Float = 0f,
    val outgoingDeckGain: Float = 1f,
    val incomingDeckGain: Float = 0f,
    val preloadedNextTrackTitle: String? = null,
    val stopwatchRunning: Boolean = false,
    val stopwatchMillis: Long = 0L,
)

fun defaultSpecialAttrs(): List<SpecialAttr> = listOf(
    SpecialAttr("S", "Fuerza", "Capacidad de carga, potencia física y resistencia al retroceso.", 6),
    SpecialAttr("P", "Percepción", "Precisión de radar, detección de amenazas y puntería V.A.T.S.", 8),
    SpecialAttr("E", "Resistencia", "Salud máxima, tolerancia a radiación y ritmo cardíaco estable.", 7),
    SpecialAttr("C", "Carisma", "Liderazgo en asentamientos y persuasión táctica.", 5),
    SpecialAttr("I", "Inteligencia", "Hackeo de terminales RobCo, ciencia y eficiencia de Stimpaks.", 9),
    SpecialAttr("A", "Agilidad", "Puntos de acción (AP) y velocidad de recarga.", 7),
    SpecialAttr("L", "Suerte", "Probabilidad crítica y hallazgo de suministros raros.", 6),
)

fun defaultPerks(): List<PerkItem> = listOf(
    PerkItem("night_person", "Persona Nocturna", 2, 2, "+2 PER/INT entre 18:00 y 06:00 en pantallas AMOLED.", true),
    PerkItem("lead_belly", "Estómago de Plomo", 1, 3, "Reduce radiación absorbida al hidratarse.", true),
    PerkItem("hacker", "Experto RobCo", 3, 3, "Acceso rápido a subrutinas de diagnóstico y apps.", true),
    PerkItem("action_boy", "Chico en Acción", 2, 3, "Regeneración de energía y conteo de pasos optimizado.", false),
    PerkItem("solar_powered", "Energía Solar", 1, 2, "Compensación automática de brillo bajo luz intensa.", false),
)

fun defaultGalleryItems(): List<GalleryItem> = listOf(
    GalleryItem("vault", "SECTOR-01 // PUERTA REFUGIO", "RES: 1200x900 // ARCHIVO ROBCO", drawableRes = R.drawable.img_holo_vault),
    GalleryItem("wasteland", "TORRE REPETIDORA MOJAVE", "RES: 1200x900 // RECON AÉREO", drawableRes = R.drawable.img_holo_wasteland),
    GalleryItem("workshop", "TALLER SERVOARMADURA T-60", "RES: 1200x900 // DIAGNÓSTICO", drawableRes = R.drawable.img_holo_workshop),
)

fun defaultQuests(): List<QuestItem> = listOf(
    QuestItem("q1", "Calibrar núcleo AMOLED", "Ajustar filtros CRT y brillo de fósforo en SYS.", false),
    QuestItem("q2", "Sintonizar frecuencia Mojave", "Probar el oscilador de radio en el canal 104.7.", false),
    QuestItem("q3", "Meta diaria: 8,000 pasos", "Mantener registro biométrico activo durante patrulla.", false),
)

fun defaultNotes(): List<HoloNote> = listOf(
    HoloNote(
        id = "n1",
        title = "BITÁCORA DEL SUPERVISOR",
        body = "Todos los sistemas Pip-OS v3.00 operando dentro de parámetros nominales. Batería de fusión estable.",
        timestamp = "HOY // 08:15",
    ),
    HoloNote(
        id = "n2",
        title = "FRECUENCIAS DE EMERGENCIA",
        body = "Canal 104.7 MHz activo para boletines del desierto. Baliza RobCo en pulso cada 2 segundos.",
        timestamp = "HOY // 11:40",
    ),
)

fun defaultWaypoints(): List<MapWaypoint> = listOf(
    MapWaypoint("w1", "Refugio 101", -0.35f, -0.25f, "REFUGIO"),
    MapWaypoint("w2", "Puesto Suministros", 0.42f, -0.18f, "SUMINISTRO"),
    MapWaypoint("w3", "Antena RobCo", 0.18f, 0.46f, "SEÑAL"),
)

fun defaultStations(): List<RadioStation> = listOf(
    RadioStation("galaxia", "Radio Galaxia Libre", "98.4 MHz", "ARPEGIO RETRO", 220f, 0),
    RadioStation("mojave", "Radio Mojave", "104.7 MHz", "DRONE DESIERTO", 165f, 1),
    RadioStation("refugio", "Señal del Refugio 101", "88.1 MHz", "PULSO CLÁSICO", 261.63f, 2),
    RadioStation("baliza", "Baliza Emergencia RobCo", "121.5 MHz", "TELEMETRÍA MORSE", 520f, 3),
    RadioStation("crt", "Frecuencia Ambiental CRT", "60.0 Hz", "RUIDO CÓSMICO", 110f, 4),
)
