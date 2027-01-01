package com.example.ui

import android.app.Application
import android.content.Intent
import android.location.Location
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import coil.Coil
import com.example.ActiveStatusNotification
import com.example.PipNotificationBridge
import com.example.data.DataSubTab
import com.example.data.DownloadedMapZone
import com.example.data.GalleryItem
import com.example.data.HoloNote
import com.example.data.InvSubTab
import com.example.data.LocalAudioTrack
import com.example.data.LocalFileEntry
import com.example.data.LogEntry
import com.example.data.MainTab
import com.example.data.MapPrimaryMode
import com.example.data.MapSearchResult
import com.example.data.MapSubTab
import com.example.data.MapVisualStyle
import com.example.data.MapWaypoint
import com.example.data.MusicFolder
import com.example.data.MusicSortOrder
import com.example.data.PipPreferencesRepository
import com.example.data.PipSettings
import com.example.data.PipUiState
import com.example.data.PoiCategory
import com.example.data.QuestItem
import com.example.data.RadioStation
import com.example.data.RoutePoint
import com.example.data.StatSubTab
import com.example.data.TelemetryState
import com.example.data.VaultMood
import com.example.data.defaultPerks
import com.example.data.defaultSpecialAttrs
import com.example.system.DeviceHardwareController
import com.example.system.MapCacheLayer
import com.example.system.OfflineMapHelper
import com.example.system.OverpassPoiHelper
import com.example.system.PipRadioEngine
import com.example.system.PpgCameraScanner
import com.example.system.WeatherService
import com.example.ui.theme.PhosphorPreset
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = PipPreferencesRepository(application)
    private val hardware = DeviceHardwareController(application)
    private val ppgScanner = PpgCameraScanner(application)
    private val radioEngine = PipRadioEngine(viewModelScope)
    private val powerManager = application.getSystemService(PowerManager::class.java)

    private var currentStepsDate: String = todayStepDateKey()
    private var lastHwStepTotal: Float = -1f

    private val initialStepRecord = repo.readDailyStepsSync(currentStepsDate).also {
        lastHwStepTotal = it.lastHwCounterTotal
    }
    private val initialPpgRecord = repo.readSavedPpgSync()

    private val _uiState = MutableStateFlow(
        PipUiState(
            settings = PipSettings(fullscreenImmersiveEnabled = repo.readFullscreenImmersiveSync()),
            telemetry = TelemetryState(
                phoneSteps = initialStepRecord.steps,
                bpm = initialPpgRecord.bpm,
                spo2 = initialPpgRecord.spo2,
                lastPpgTimeText = initialPpgRecord.timeText,
            ),
            mediaVolume = hardware.getMediaVolumeNormalized(),
            wifiStatusLabel = hardware.getWifiStatusLabel(),
            isOnline = hardware.isNetworkOnline(),
            isBluetoothEnabled = hardware.isBluetoothEnabled(),
            terminalNetworkType = hardware.getTerminalNetworkType(),
        ),
    )
    val uiState: StateFlow<PipUiState> = _uiState.asStateFlow()

    fun isFullscreenImmersiveEnabled(): Boolean = _uiState.value.settings.fullscreenImmersiveEnabled

    private var pinnedPackages: Set<String> = emptySet()
    private var ppgJob: Job? = null
    private var stopwatchJob: Job? = null
    private var audioProgressJob: Job? = null
    private var weatherJob: Job? = null
    private var offlineCacheJob: Job? = null
    private var searchPlacesJob: Job? = null
    private var osrmRouteJob: Job? = null
    private var poiJob: Job? = null
    private var motoJob: Job? = null
    private var optimizeJob: Job? = null
    private var lastMotoLocation: Location? = null
    private var lastPedometerEnabled: Boolean? = null
    private var lastViewportBounds: DoubleArray? = null
    private var lastViewportCenterLat: Double? = null
    private var lastViewportCenterLon: Double? = null
    private var lastWeatherFetchMs: Long = 0L
    private var lastWeatherHadGps: Boolean = false
    private var hasRestoredPersistedMapsAndMusic: Boolean = false
    private var isAppForeground: Boolean = true
    private var isScreenInteractive: Boolean = true
    private var lastBatteryPctSeen: Int = 100
    private var lastAutoOptimizeMs: Long = 0L
    private var autoCrossfadeTriggeredForTrackId: String? = null
    private var musicScanJob: Job? = null
    private var lastSeekHoldUntilMs: Long = 0L

    init {
        observePersistedState()
        observeNotificationBridge()
        observeRadioMixStatus()
        loadCachedMusicLibrary()
        startClockAndTelemetryLoop()
        updateSensorRegistration()
        refreshPermissionFlags()
        refreshInstalledApps()
        refreshOfflineMapTileCount()
        loadCachedPoisFromDisk()
        fetchWeatherIfNeeded(force = true)
        appendLog("Núcleo ROBCO PIP-OS v3.00 autónomo inicializado.")
    }

    private fun todayStepDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun observePersistedState() {
        viewModelScope.launch {
            repo.snapshotFlow.collect { snap ->
                pinnedPackages = snap.pinnedPackages
                val updatedSpecial = defaultSpecialAttrs().map { attr ->
                    attr.copy(value = snap.specialValues[attr.code] ?: attr.value)
                }
                val updatedPerks = defaultPerks().map { perk ->
                    perk.copy(active = snap.activePerkIds.contains(perk.id))
                }
                val isFirstRestore = !hasRestoredPersistedMapsAndMusic
                hasRestoredPersistedMapsAndMusic = true
                val pedometerChanged = lastPedometerEnabled != null &&
                    lastPedometerEnabled != snap.settings.phonePedometerEnabled
                val initialDisablePedometer = lastPedometerEnabled == null && !snap.settings.phonePedometerEnabled
                lastPedometerEnabled = snap.settings.phonePedometerEnabled

                _uiState.update { state ->
                    state.copy(
                        settings = snap.settings,
                        quests = snap.quests,
                        notes = snap.notes,
                        waypoints = snap.waypoints,
                        downloadedZones = snap.downloadedZones,
                        specialAttrs = updatedSpecial,
                        perks = updatedPerks,
                        mapPrimaryMode = if (isFirstRestore) snap.mapPrimaryMode else state.mapPrimaryMode,
                        mapStyle = if (isFirstRestore) snap.mapStyle else state.mapStyle,
                        mapGreenFilterEnabled = if (isFirstRestore) snap.mapGreenFilterEnabled else state.mapGreenFilterEnabled,
                        googleMapsGreenFilterEnabled = if (isFirstRestore) snap.googleMapsGreenFilterEnabled else state.googleMapsGreenFilterEnabled,
                        mapZoom = if (isFirstRestore) snap.mapZoom else state.mapZoom,
                        mapWebZoom = if (isFirstRestore) snap.mapWebZoom else state.mapWebZoom,
                        mapFloatZoom = if (isFirstRestore) snap.mapWebZoom.toFloat().coerceIn(5f, 19f) else state.mapFloatZoom,
                        preferWebMap = if (isFirstRestore) snap.preferWebMap else state.preferWebMap,
                        selectedMusicFolders = if (isFirstRestore) snap.selectedMusicFolders else state.selectedMusicFolders,
                        hiddenMusicFolders = if (isFirstRestore) snap.hiddenMusicFolders else state.hiddenMusicFolders,
                        savedSafFolderUris = if (isFirstRestore) snap.savedSafFolderUris else state.savedSafFolderUris,
                        musicSortOrder = if (isFirstRestore) snap.musicSortOrder else state.musicSortOrder,
                    )
                }
                if (pedometerChanged || initialDisablePedometer) {
                    updateSensorRegistration()
                }
                if (isFirstRestore && snap.savedSafFolderUris.isNotEmpty() && !repo.hasMusicLibraryCacheSync()) {
                    restoreSavedSafFolders(snap.savedSafFolderUris)
                }
                refreshInstalledApps()
            }
        }
    }

    private fun loadCachedMusicLibrary() {
        viewModelScope.launch(Dispatchers.IO) {
            val cached = repo.readMusicLibraryCacheSync()
            if (cached.isEmpty()) return@launch
            withContext(Dispatchers.Main) {
                _uiState.update { state ->
                    val merged = (state.localTracks + cached).distinctBy { it.uriString }
                    state.copy(
                        localTracks = merged,
                        musicFolders = buildMusicFolders(merged),
                    )
                }
            }
        }
    }

    private fun restoreSavedSafFolders(uriStrings: Set<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = mutableListOf<LocalAudioTrack>()
            uriStrings.forEach { raw ->
                runCatching {
                    val (_, tracks) = hardware.querySafAudioFolder(Uri.parse(raw))
                    loaded += tracks
                }
            }
            if (loaded.isNotEmpty()) {
                withContext(Dispatchers.Main) {
                    var snapshotToSave: List<LocalAudioTrack> = emptyList()
                    _uiState.update { state ->
                        val merged = (loaded + state.localTracks).distinctBy { it.uriString }
                        snapshotToSave = merged
                        state.copy(
                            localTracks = merged,
                            musicFolders = buildMusicFolders(merged),
                        )
                    }
                    viewModelScope.launch(Dispatchers.IO) {
                        repo.saveMusicLibraryCacheSync(snapshotToSave)
                    }
                }
            }
        }
    }

    private fun observeNotificationBridge() {
        viewModelScope.launch {
            PipNotificationBridge.state.collect { bridge ->
                val nowMs = System.currentTimeMillis()
                _uiState.update { state ->
                    val isNewAlert = bridge.lastNotificationTime != null &&
                        bridge.recentNotifications.size > state.notifications.size
                    state.copy(
                        isNotificationAccessEnabled = bridge.connected || hardware.isNotificationListenerEnabled(),
                        hudNotificationCount = bridge.notificationCount,
                        notifications = bridge.recentNotifications,
                        activeStatusNotifications = bridge.activeStatusNotifications,
                        activeStatusNotificationCount = bridge.activeStatusNotificationCount,
                        lastNotificationAlertTimestampMs = if (isNewAlert) nowMs else state.lastNotificationAlertTimestampMs,
                    ).withSyncedAutoMood(nowMs)
                }
            }
        }
    }

    private fun observeRadioMixStatus() {
        viewModelScope.launch {
            radioEngine.mixStatus.collect { mix ->
                _uiState.update { state ->
                    val preloadedTitle = mix.preloadedTrackId?.let { id ->
                        state.localTracks.firstOrNull { it.id == id }?.title
                    }
                    state.copy(
                        activeDeckLabel = mix.activeDeckLabel,
                        incomingDeckLabel = mix.incomingDeckLabel,
                        isCrossfading = mix.isCrossfading,
                        crossfadeProgress = mix.progress,
                        outgoingDeckGain = mix.outgoingGain,
                        incomingDeckGain = mix.incomingGain,
                        preloadedNextTrackTitle = preloadedTitle,
                    )
                }
            }
        }
    }

    private fun startClockAndTelemetryLoop() {
        viewModelScope.launch {
            while (isActive) {
                refreshClockAndSystemStatusNow()
                val delayMs = if (isAppForeground && isScreenInteractive) 15_000L else 60_000L
                delay(delayMs)
            }
        }
    }

    fun onTimeTick() {
        refreshClockAndSystemStatusNow()
    }

    fun onAppForeground() {
        isAppForeground = true
        isScreenInteractive = true
        refreshClockAndSystemStatusNow()
        updateAnimationsAndPowerState()
        updateSensorRegistration()
        updateLocationRegistration()
    }

    fun onAppBackground() {
        isAppForeground = false
        cancelPpgMeasurement(closeModal = true, silent = true)
        hardware.stopSensors()
        if (!_uiState.value.motoTripRunning) {
            hardware.stopLocationUpdates()
        }
        updateAnimationsAndPowerState()
    }

    fun onScreenOff() {
        isScreenInteractive = false
        cancelPpgMeasurement(closeModal = true, silent = true)
        hardware.stopSensors()
        hardware.stopLocationUpdates()
        updateAnimationsAndPowerState()
        if (_uiState.value.settings.autoOptimizeEnabled) {
            maybeTriggerAutoOptimize("PANTALLA APAGADA")
        }
    }

    fun onScreenOn() {
        isScreenInteractive = true
        refreshClockAndSystemStatusNow()
        updateAnimationsAndPowerState()
        updateSensorRegistration()
        updateLocationRegistration()
    }

    private fun updateAnimationsAndPowerState() {
        val state = _uiState.value
        val systemPowerSave = powerManager?.isPowerSaveMode == true
        val lowBattery = state.telemetry.batteryPct < 20 && !state.telemetry.isCharging
        val lowPowerFx = systemPowerSave || lowBattery
        val animationsActive = isAppForeground && isScreenInteractive && !lowPowerFx
        _uiState.update {
            it.copy(
                lowPowerFxDisabled = lowPowerFx,
                areAnimationsActive = animationsActive,
            )
        }
    }

    private fun ensureTodayStepRollover() {
        val today = todayStepDateKey()
        if (today == currentStepsDate) return
        currentStepsDate = today
        repo.saveDailyStepsSync(0, today, lastHwStepTotal.takeIf { it >= 0f })
        _uiState.update { state ->
            state.copy(
                telemetry = state.telemetry.copy(phoneSteps = 0),
            ).withSyncedAutoMood()
        }
        appendLog("STAT // Reinicio diario automático de pasos (00:00).")
    }

    private fun refreshClockAndSystemStatusNow() {
        ensureTodayStepRollover()
        val esLocale = Locale("es", "ES")
        val now = Date()
        val use24 = _uiState.value.settings.use24HourClock
        val hourPattern = if (use24) "HH" else "hh"
        val hours = SimpleDateFormat(hourPattern, Locale.getDefault()).format(now)
        val minutes = SimpleDateFormat("mm", Locale.getDefault()).format(now)
        val seconds = SimpleDateFormat("ss", Locale.getDefault()).format(now)
        val amPm = if (use24) "24H" else SimpleDateFormat("a", Locale.US).format(now).uppercase()
        val dateStr = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(now)
        val fullDateStr = SimpleDateFormat("EEEE, dd MMMM yyyy", esLocale)
            .format(now)
            .uppercase(esLocale)

        val battery = hardware.readBattery()
        val listenerEnabled = hardware.isNotificationListenerEnabled()
        val wifiLabel = hardware.getWifiStatusLabel()
        val online = hardware.isNetworkOnline()
        val bluetoothEnabled = hardware.isBluetoothEnabled()
        val networkType = hardware.getTerminalNetworkType()

        val systemPowerSave = powerManager?.isPowerSaveMode == true
        val lowBattery = battery.percentage < 20 && !battery.isCharging
        val droppedBelow20 = lastBatteryPctSeen >= 20 && battery.percentage < 20 && !battery.isCharging
        lastBatteryPctSeen = battery.percentage

        val lowPowerFx = systemPowerSave || lowBattery
        val animationsActive = isAppForeground && isScreenInteractive && !lowPowerFx

        val nowMs = System.currentTimeMillis()
        _uiState.update { state ->
            val fallbackStatus = if (!online && state.telemetry.weatherTempC == null) {
                "SIN RED"
            } else {
                state.telemetry.weatherStatus
            }
            state.copy(
                hoursText = hours,
                minutesText = minutes,
                secondsText = seconds,
                amPmText = amPm,
                dateText = dateStr,
                fullDateText = fullDateStr,
                wifiStatusLabel = wifiLabel,
                isOnline = online,
                isBluetoothEnabled = bluetoothEnabled,
                terminalNetworkType = networkType,
                isNotificationAccessEnabled = listenerEnabled || PipNotificationBridge.state.value.connected,
                lowPowerFxDisabled = lowPowerFx,
                areAnimationsActive = animationsActive,
                telemetry = state.telemetry.copy(
                    batteryPct = battery.percentage,
                    batteryTempC = battery.tempC,
                    batteryVoltageMv = battery.voltageMv,
                    isCharging = battery.isCharging,
                    weatherStatus = fallbackStatus,
                ),
            ).withSyncedAutoMood(nowMs)
        }
        if (droppedBelow20 && _uiState.value.settings.autoOptimizeEnabled) {
            maybeTriggerAutoOptimize("BATERÍA < 20%")
        }
        if (isAppForeground && online && (nowMs - lastWeatherFetchMs >= 15 * 60_000L || _uiState.value.telemetry.weatherTempC == null)) {
            fetchWeatherIfNeeded()
        }
    }

    fun fetchWeatherIfNeeded(force: Boolean = false) {
        if (!hardware.isNetworkOnline()) return
        val nowMs = System.currentTimeMillis()
        val t = _uiState.value.telemetry
        val hasGps = t.latitude != null && t.longitude != null
        val gpsUpgrade = hasGps && !lastWeatherHadGps
        if (!force && !gpsUpgrade && (nowMs - lastWeatherFetchMs < 5 * 60_000L) && t.weatherTempC != null) {
            return
        }
        if (weatherJob?.isActive == true && !force) return

        val lat = t.latitude ?: 8.1222
        val lon = t.longitude ?: -63.5497
        weatherJob = viewModelScope.launch {
            val snap = WeatherService.fetchLiveWeather(lat, lon)
            if (snap != null) {
                lastWeatherFetchMs = System.currentTimeMillis()
                lastWeatherHadGps = hasGps
                _uiState.update { state ->
                    state.copy(
                        telemetry = state.telemetry.copy(
                            weatherTempC = snap.tempC,
                            weatherStatus = snap.status,
                            weatherSource = snap.source,
                        ),
                    )
                }
            }
        }
    }

    private fun updateSensorRegistration() {
        if (!isAppForeground || !isScreenInteractive) {
            hardware.stopSensors()
            return
        }
        val s = _uiState.value
        val pedometerEnabled = s.settings.phonePedometerEnabled
        val needCompass = s.activeTab == MainTab.MAP
        val needAccel = (s.activeTab == MainTab.STAT && s.statSubTab == StatSubTab.VITALS) ||
            (pedometerEnabled && !hardware.hasHardwareStepCounter())
        val needLight = s.isAutoMoodEnabled && s.activeTab != MainTab.MAP

        hardware.startSensors(
            stepCounterEnabled = pedometerEnabled,
            needAccelerometer = needAccel,
            needLight = needLight,
            needCompass = needCompass,
            onAccelerometer = { x, y, z, stepped ->
                if (stepped) ensureTodayStepRollover()
                _uiState.update { state ->
                    val newPhoneSteps = if (stepped) {
                        val next = state.telemetry.phoneSteps + 1
                        repo.saveDailyStepsSync(next, currentStepsDate, null)
                        next
                    } else {
                        state.telemetry.phoneSteps
                    }
                    state.copy(
                        telemetry = state.telemetry.copy(
                            accelX = x,
                            accelY = y,
                            accelZ = z,
                            phoneSteps = newPhoneSteps,
                        ),
                    ).let { updated ->
                        if (stepped) updated.withSyncedAutoMood() else updated
                    }
                }
            },
            onHardwareStepTotal = { rawTotal ->
                ensureTodayStepRollover()
                val prevBaseline = lastHwStepTotal
                if (prevBaseline < 0f || rawTotal < prevBaseline) {
                    // First calibration or device reboot: anchor baseline cleanly without losing daily steps
                    lastHwStepTotal = rawTotal
                    repo.saveDailyStepsSync(_uiState.value.telemetry.phoneSteps, currentStepsDate, rawTotal)
                } else {
                    val delta = (rawTotal - prevBaseline).toInt()
                    if (delta > 0) {
                        lastHwStepTotal = rawTotal
                        _uiState.update { state ->
                            val nextSteps = state.telemetry.phoneSteps + delta
                            repo.saveDailyStepsSync(nextSteps, currentStepsDate, rawTotal)
                            state.copy(
                                telemetry = state.telemetry.copy(phoneSteps = nextSteps),
                            ).withSyncedAutoMood()
                        }
                    }
                }
            },
            onLightLux = { lux ->
                _uiState.update { state ->
                    state.copy(telemetry = state.telemetry.copy(lightLux = lux)).withSyncedAutoMood()
                }
            },
            onCompassAzimuth = { azimuth ->
                _uiState.update { state ->
                    state.copy(telemetry = state.telemetry.copy(compassAzimuthDeg = azimuth))
                }
            },
        )
    }

    fun togglePhonePedometer() {
        haptic()
        val next = !_uiState.value.settings.phonePedometerEnabled
        setPhonePedometerEnabled(next)
    }

    fun setPhonePedometerEnabled(enabled: Boolean) {
        updateSettings(_uiState.value.settings.copy(phonePedometerEnabled = enabled))
        updateSensorRegistration()
        setStatus(
            if (enabled) {
                "STAT // Podómetro nativo del teléfono ACTIVADO."
            } else {
                "STAT // Podómetro nativo del teléfono DESACTIVADO."
            },
        )
    }

    fun resetPhoneSteps() {
        haptic()
        currentStepsDate = todayStepDateKey()
        repo.saveDailyStepsSync(0, currentStepsDate, lastHwStepTotal.takeIf { it >= 0f })
        _uiState.update { state ->
            state.copy(telemetry = state.telemetry.copy(phoneSteps = 0)).withSyncedAutoMood()
        }
        updateSensorRegistration()
        setStatus("STAT // Pasos diarios puestos a cero.")
    }

    private fun updateLocationRegistration() {
        val locGranted = hardware.hasLocationPermission()
        if (!locGranted || !isScreenInteractive || (!isAppForeground && !_uiState.value.motoTripRunning)) {
            hardware.stopLocationUpdates()
            return
        }
        val highAccMoto = _uiState.value.isMotoModeActive || _uiState.value.motoTripRunning
        hardware.startLocationUpdates(highAccuracyMoto = highAccMoto) { loc ->
            val firstFix = !lastWeatherHadGps
            val prevLoc = lastMotoLocation
            val rawSpeedKmh = if (loc.hasSpeed()) {
                loc.speed * 3.6f
            } else if (prevLoc != null && loc.time > prevLoc.time) {
                val dtSec = (loc.time - prevLoc.time) / 1000f
                val distM = prevLoc.distanceTo(loc)
                if (dtSec > 0.4f && distM >= 2f) (distM / dtSec) * 3.6f else 0f
            } else {
                0f
            }
            val cleanSpeedKmh = if (rawSpeedKmh < 0.8f) 0f else rawSpeedKmh

            _uiState.update { state ->
                var nextDistKm = state.motoDistanceKm
                var nextMaxSpeed = state.motoMaxSpeedKmh
                var nextAvgSpeed = state.motoAvgSpeedKmh

                if (state.isMotoModeActive && state.motoTripRunning) {
                    if (prevLoc != null && loc.accuracy <= 65f) {
                        val deltaM = prevLoc.distanceTo(loc)
                        if (deltaM in 1.5f..800f) {
                            nextDistKm += deltaM / 1000f
                        }
                    }
                    lastMotoLocation = loc
                    nextMaxSpeed = maxOf(nextMaxSpeed, cleanSpeedKmh)
                    if (state.motoElapsedMs > 2000L) {
                        nextAvgSpeed = nextDistKm / (state.motoElapsedMs / 3_600_000f)
                    }
                } else {
                    lastMotoLocation = loc
                }

                state.copy(
                    telemetry = state.telemetry.copy(
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        gpsAccuracyM = loc.accuracy,
                        speedKmh = cleanSpeedKmh,
                    ),
                    motoDistanceKm = nextDistKm,
                    motoMaxSpeedKmh = nextMaxSpeed,
                    motoAvgSpeedKmh = nextAvgSpeed,
                )
            }
            if (firstFix) {
                fetchWeatherIfNeeded(force = true)
            }
        }
    }

    fun refreshPermissionFlags() {
        val locGranted = hardware.hasLocationPermission()
        val camGranted = hardware.hasCameraPermission()
        val actGranted = hardware.hasActivityRecognitionPermission()
        val imgGranted = hardware.hasMediaImagesPermission()
        val audGranted = hardware.hasMediaAudioPermission()
        val listenerEnabled = hardware.isNotificationListenerEnabled()
        val prevActGranted = _uiState.value.hasActivityRecognitionPermission
        val prevImgGranted = _uiState.value.hasMediaImagesPermission
        val prevAudGranted = _uiState.value.hasMediaAudioPermission

        _uiState.update {
            it.copy(
                hasLocationPermission = locGranted,
                hasCameraPermission = camGranted,
                hasActivityRecognitionPermission = actGranted,
                hasMediaImagesPermission = imgGranted,
                hasMediaAudioPermission = audGranted,
                isNotificationAccessEnabled = listenerEnabled || PipNotificationBridge.state.value.connected,
            )
        }
        if (actGranted && !prevActGranted) {
            updateSensorRegistration()
            setStatus("STAT // Sensor físico de pasos activado.")
        }
        if (imgGranted && (!prevImgGranted || _uiState.value.devicePhotos.isEmpty())) {
            refreshDeviceGalleryPhotos()
        }
        if (audGranted && !prevAudGranted && !repo.hasMusicLibraryCacheSync() && _uiState.value.localTracks.isEmpty()) {
            scanDeviceMusic()
        }
        updateLocationRegistration()
    }

    fun refreshInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val apps = hardware.queryInstalledApps(pinnedPackages)
            withContext(Dispatchers.Main) {
                _uiState.update { it.copy(installedApps = apps) }
            }
        }
    }

    private fun haptic() {
        hardware.triggerHapticTick(_uiState.value.settings.hapticsEnabled)
    }

    private fun setStatus(msg: String) {
        _uiState.update { it.copy(statusBanner = msg) }
        appendLog(msg)
    }

    private fun appendLog(message: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        _uiState.update { state ->
            val updated = (listOf(LogEntry(time, message)) + state.logs).take(35)
            state.copy(logs = updated)
        }
    }

    private fun resolveAutoMood(
        state: PipUiState,
        nowMs: Long = System.currentTimeMillis(),
    ): VaultMood {
        val t = state.telemetry
        if (t.isCharging) return VaultMood.CARGANDO
        if (t.batteryPct <= 12 || (t.spo2 != null && t.spo2 in 1..90)) return VaultMood.HERIDO_CRITICO
        if (t.batteryPct <= 22) return VaultMood.CANSADO
        if (t.batteryTempC >= 42f || (t.bpm != null && t.bpm >= 145)) return VaultMood.ALERTA
        if (state.isPpgMeasuring) return VaultMood.MEDICO
        if (t.bpm != null && t.bpm >= 110) return VaultMood.CARDIO_CORRER
        if (state.lastNotificationAlertTimestampMs > 0L && (nowMs - state.lastNotificationAlertTimestampMs) in 0L until 18_000L) {
            return VaultMood.CARISMA_TRATO
        }
        if (state.activeTab == MainTab.RADIO || state.isRadioPlaying) return VaultMood.RADIO_MUSICA

        return when (state.activeTab) {
            MainTab.MAP -> if (state.mapSubTab == MapSubTab.BRUJULA) {
                VaultMood.TACTICO_BRUJULA
            } else {
                VaultMood.PENSATIVO
            }
            MainTab.DATA -> if (state.dataSubTab == DataSubTab.MISIONES) {
                VaultMood.PENSATIVO
            } else {
                VaultMood.CIENTIFICO
            }
            MainTab.INV -> if (state.invSubTab == InvSubTab.EQUIPO) {
                VaultMood.REPARACION
            } else {
                VaultMood.EXPLORADOR
            }
            MainTab.SYS -> if (t.lightLux < 10f) VaultMood.DORMIR_REPOSO else VaultMood.REPARACION
            MainTab.RADIO -> VaultMood.RADIO_MUSICA
            MainTab.STAT -> when {
                t.lightLux < 8f -> VaultMood.SIGILO
                state.statSubTab == StatSubTab.VITALS -> VaultMood.MEDICO
                state.statSubTab == StatSubTab.SPECIAL -> VaultMood.FUERZA
                state.statSubTab == StatSubTab.PERKS -> VaultMood.FORTUNA_CHAPAS
                t.phoneSteps >= state.settings.stepGoal -> VaultMood.VICTORIA
                t.batteryPct >= 60 && (t.bpm == null || t.bpm in 55..95) -> VaultMood.FELIZ_THUMBS_UP
                else -> VaultMood.NORMAL
            }
        }
    }

    private fun PipUiState.withSyncedAutoMood(nowMs: Long = System.currentTimeMillis()): PipUiState {
        return if (isAutoMoodEnabled) {
            copy(vaultMood = resolveAutoMood(this, nowMs))
        } else {
            this
        }
    }

    // Navigation
    fun selectMainTab(tab: MainTab) {
        haptic()
        if (tab != MainTab.STAT && _uiState.value.isPpgMeasuring) {
            cancelPpgMeasurement(closeModal = true, silent = true)
        }
        _uiState.update { it.copy(activeTab = tab).withSyncedAutoMood() }
        updateSensorRegistration()
        if (tab == MainTab.RADIO) {
            val state = _uiState.value
            val activeTrack = state.localTracks.firstOrNull { it.id == state.activeLocalTrackId }
            val visibleCount = getActiveMusicQueue(state).size
            when {
                state.isLocalAudioMode && state.isRadioPlaying && activeTrack != null ->
                    setStatus("RADIO // Sonando: ${activeTrack.title}")
                state.localTracks.isNotEmpty() ->
                    setStatus("RADIO // Biblioteca lista: $visibleCount pista(s) visibles (${state.localTracks.size} totales).")
                else ->
                    setStatus("SYS // Módulo ${tab.title} activo.")
            }
        } else {
            setStatus("SYS // Módulo ${tab.title} activo.")
        }
    }

    fun selectStatSubTab(sub: StatSubTab) {
        haptic()
        if (sub != StatSubTab.VITALS && _uiState.value.isPpgMeasuring) {
            cancelPpgMeasurement(closeModal = true, silent = true)
        }
        _uiState.update { it.copy(statSubTab = sub).withSyncedAutoMood() }
        updateSensorRegistration()
    }

    fun selectInvSubTab(sub: InvSubTab) {
        haptic()
        _uiState.update { it.copy(invSubTab = sub).withSyncedAutoMood() }
        if (sub == InvSubTab.GALERIA && hardware.hasMediaImagesPermission() && _uiState.value.devicePhotos.isEmpty()) {
            refreshDeviceGalleryPhotos()
        }
    }

    fun selectDataSubTab(sub: DataSubTab) {
        haptic()
        _uiState.update { it.copy(dataSubTab = sub).withSyncedAutoMood() }
    }

    fun selectMapSubTab(sub: MapSubTab) {
        haptic()
        _uiState.update { it.copy(mapSubTab = sub).withSyncedAutoMood() }
    }

    fun navigateToAppDrawer() {
        haptic()
        _uiState.update {
            it.copy(activeTab = MainTab.INV, invSubTab = InvSubTab.APPS).withSyncedAutoMood()
        }
        updateSensorRegistration()
        setStatus("INV // Cajón de apps abierto para fijar favoritas.")
    }

    fun onHomeButtonPressed() {
        cancelPpgMeasurement(closeModal = true, silent = true)
        _uiState.update {
            it.copy(
                isNotificationCenterOpen = false,
                selectedGalleryItem = null,
                isScreenTorchActive = false,
                isMotoModeActive = false,
                activeTab = MainTab.STAT,
                statSubTab = StatSubTab.STATUS,
            ).withSyncedAutoMood()
        }
        updateSensorRegistration()
    }

    // Moto Mode / Live Tachometer & Speedometer
    fun openMotoMode() {
        haptic()
        _uiState.update { it.copy(isMotoModeActive = true) }
        updateLocationRegistration()
        setStatus("MOTO // Modo moto y velocímetro GPS en vivo activo.")
    }

    fun closeMotoMode() {
        haptic()
        _uiState.update { it.copy(isMotoModeActive = false) }
        updateLocationRegistration()
        setStatus("MOTO // Modo moto cerrado; pantalla vuelve a ajuste normal.")
    }

    fun toggleMotoTrip() {
        haptic()
        if (_uiState.value.motoTripRunning) {
            motoJob?.cancel()
            lastMotoLocation = null
            _uiState.update { it.copy(motoTripRunning = false) }
            setStatus("MOTO // Ruta en pausa.")
        } else {
            lastMotoLocation = null
            _uiState.update { it.copy(motoTripRunning = true) }
            motoJob?.cancel()
            motoJob = viewModelScope.launch {
                var lastTick = System.currentTimeMillis()
                while (isActive) {
                    delay(250L)
                    val now = System.currentTimeMillis()
                    val delta = now - lastTick
                    lastTick = now
                    _uiState.update { state ->
                        if (!state.motoTripRunning) return@update state
                        val nextElapsed = state.motoElapsedMs + delta
                        val avg = if (nextElapsed > 2000L) {
                            state.motoDistanceKm / (nextElapsed / 3_600_000f)
                        } else {
                            0f
                        }
                        state.copy(
                            motoElapsedMs = nextElapsed,
                            motoAvgSpeedKmh = avg,
                        )
                    }
                }
            }
            setStatus("MOTO // Grabando ruta y telemetría.")
        }
    }

    fun resetMotoTrip() {
        haptic()
        motoJob?.cancel()
        lastMotoLocation = null
        _uiState.update {
            it.copy(
                motoTripRunning = false,
                motoElapsedMs = 0L,
                motoDistanceKm = 0f,
                motoMaxSpeedKmh = 0f,
                motoAvgSpeedKmh = 0f,
            )
        }
        setStatus("MOTO // Odómetro y cronómetro de ruta reiniciados.")
    }

    // Notification Center
    fun openNotificationCenter() {
        haptic()
        _uiState.update { it.copy(isNotificationCenterOpen = true) }
    }

    fun closeNotificationCenter() {
        haptic()
        _uiState.update { it.copy(isNotificationCenterOpen = false) }
    }

    fun clearAllNotifications() {
        haptic()
        PipNotificationBridge.clearNotifications()
        setStatus("TERMINAL // Notificaciones limpiadas.")
    }

    fun dismissNotification(id: String) {
        haptic()
        PipNotificationBridge.removeNotification(id)
    }

    fun openNotificationSourceApp(appPackage: String, title: String) {
        haptic()
        val ok = hardware.launchApp(appPackage)
        if (ok) {
            _uiState.update { it.copy(isNotificationCenterOpen = false) }
            setStatus("TERMINAL // Abriendo app origen: $title...")
        } else {
            setStatus("TERMINAL // No se pudo abrir $appPackage directamente.")
        }
    }

    fun openStatusNotification(notif: ActiveStatusNotification) {
        haptic()
        val launched = notif.appPackage.isNotBlank() && hardware.launchApp(notif.appPackage)
        if (launched) {
            setStatus("TERMINAL // Abriendo ${notif.title}...")
        } else {
            openDataNotificationsTab()
        }
    }

    fun openDataNotificationsTab() {
        haptic()
        _uiState.update {
            it.copy(
                activeTab = MainTab.DATA,
                dataSubTab = DataSubTab.REGISTRO,
            )
        }
        setStatus("DATA // Registro de avisos y eventos del terminal.")
    }

    // STAT & VaultMood actions
    fun cycleVaultMood() {
        haptic()
        val moods = VaultMood.entries
        val next = moods[(_uiState.value.vaultMood.ordinal + 1) % moods.size]
        _uiState.update {
            it.copy(
                vaultMood = next,
                isAutoMoodEnabled = false,
            )
        }
        setStatus("STAT // Ánimo manual: ${next.label}")
    }

    fun selectVaultMood(mood: VaultMood) {
        haptic()
        _uiState.update {
            it.copy(
                vaultMood = mood,
                isAutoMoodEnabled = false,
            )
        }
        setStatus("STAT // Ánimo: ${mood.label} · ${mood.description}")
    }

    fun toggleAutoMood() {
        haptic()
        val nextAuto = !_uiState.value.isAutoMoodEnabled
        _uiState.update { state ->
            val updated = state.copy(isAutoMoodEnabled = nextAuto)
            if (nextAuto) updated.withSyncedAutoMood() else updated
        }
        val activeMood = _uiState.value.vaultMood
        setStatus(
            if (nextAuto) {
                "STAT // Ánimo automático activado (${activeMood.label})."
            } else {
                "STAT // Selector manual de ánimo activado."
            },
        )
    }

    fun openPpgScannerModal() {
        haptic()
        _uiState.update {
            it.copy(
                isPpgScannerOpen = true,
                ppgErrorMessage = null,
                ppgProgress = 0f,
                ppgRemainingSec = 16,
                ppgFingerDetected = false,
                ppgSignalQuality = 0f,
                ppgWaveHistory = emptyList(),
                ppgStatusMessage = "Coloca la yema del dedo cubriendo cámara trasera y flash",
            )
        }
        if (hardware.hasCameraPermission()) {
            startPulseMeasurement()
        }
    }

    fun startPulseMeasurement() {
        if (_uiState.value.isPpgMeasuring) return
        if (!hardware.hasCameraPermission()) {
            _uiState.update {
                it.copy(
                    isPpgScannerOpen = true,
                    ppgErrorMessage = "Se requiere permiso de cámara para leer pulso óptico PPG.",
                )
            }
            return
        }
        haptic()
        ppgJob?.cancel()
        if (_uiState.value.isHardwareTorchOn) {
            hardware.setHardwareTorch(false)
            _uiState.update { it.copy(isHardwareTorchOn = false) }
        }
        _uiState.update {
            it.copy(
                isPpgScannerOpen = true,
                isPpgMeasuring = true,
                ppgProgress = 0f,
                ppgRemainingSec = 16,
                ppgFingerDetected = false,
                ppgSignalQuality = 0f,
                ppgWaveHistory = emptyList(),
                ppgErrorMessage = null,
                ppgStatusMessage = "Mantén el dedo cubriendo lente y flash (16s)...",
                ppgSourceLabel = "CÁMARA + FLASH PPG",
            ).withSyncedAutoMood()
        }
        setStatus("VITALS // Escáner PPG activo: coloca el dedo en cámara y flash (16s).")

        ppgJob = viewModelScope.launch {
            val result = ppgScanner.measurePulse(
                durationMs = 16_000L,
                onSample = { sample ->
                    _uiState.update { state ->
                        val nextWave = (state.ppgWaveHistory + sample.waveValue).takeLast(48)
                        val msg = if (sample.fingerDetected) {
                            "Señal roja detectada · No muevas el dedo (${sample.remainingSec}s)"
                        } else {
                            "Acerca la yema del dedo cubriendo lente y flash (${sample.remainingSec}s)"
                        }
                        state.copy(
                            ppgProgress = sample.progress,
                            ppgRemainingSec = sample.remainingSec,
                            ppgFingerDetected = sample.fingerDetected,
                            ppgSignalQuality = sample.signalQuality,
                            ppgWaveHistory = nextWave,
                            ppgStatusMessage = msg,
                        )
                    }
                },
            )
            // Ensure hardware torch off after camera release
            hardware.setHardwareTorch(false)
            if (result.opticalSignalDetected && result.bpm != null && result.spo2 != null) {
                val timeNow = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                repo.savePpgResultSync(result.bpm, result.spo2, timeNow)
                _uiState.update { state ->
                    state.copy(
                        isPpgMeasuring = false,
                        ppgProgress = 1f,
                        ppgRemainingSec = 0,
                        ppgSourceLabel = "ÓPTICO PPG ($timeNow)",
                        ppgStatusMessage = "Lectura completada: ${result.bpm} BPM · ${result.spo2}% SpO2",
                        ppgErrorMessage = null,
                        telemetry = state.telemetry.copy(
                            bpm = result.bpm,
                            spo2 = result.spo2,
                            lastPpgTimeText = timeNow,
                        ),
                    ).withSyncedAutoMood()
                }
                setStatus("VITALS // Óptico PPG: ${result.bpm} BPM · ${result.spo2}% SpO2.")
            } else {
                val err = result.errorReason ?: "No se pudo obtener lectura óptica válida."
                _uiState.update { state ->
                    state.copy(
                        isPpgMeasuring = false,
                        ppgProgress = 0f,
                        ppgErrorMessage = err,
                        ppgStatusMessage = err,
                    ).withSyncedAutoMood()
                }
                setStatus("VITALS // $err")
            }
        }
    }

    fun cancelPpgMeasurement(closeModal: Boolean = true, silent: Boolean = false) {
        ppgJob?.cancel()
        ppgJob = null
        hardware.setHardwareTorch(false)
        _uiState.update { state ->
            state.copy(
                isPpgMeasuring = false,
                isPpgScannerOpen = if (closeModal) false else state.isPpgScannerOpen,
                ppgProgress = 0f,
                ppgRemainingSec = 16,
            ).withSyncedAutoMood()
        }
        if (!silent) {
            setStatus("VITALS // Escáner óptico PPG detenido.")
        }
    }

    fun adjustSpecial(code: String, delta: Int) {
        haptic()
        val updated = _uiState.value.specialAttrs.map { attr ->
            if (attr.code == code) attr.copy(value = (attr.value + delta).coerceIn(1, 10)) else attr
        }
        _uiState.update { it.copy(specialAttrs = updated) }
        viewModelScope.launch {
            repo.saveSpecialValues(updated.associate { it.code to it.value })
        }
    }

    fun togglePerk(perkId: String) {
        haptic()
        val updated = _uiState.value.perks.map { perk ->
            if (perk.id == perkId) perk.copy(active = !perk.active) else perk
        }
        _uiState.update { it.copy(perks = updated) }
        viewModelScope.launch {
            repo.saveActivePerks(updated.filter { it.active }.map { it.id }.toSet())
        }
    }

    // Torch / Flashlight
    fun toggleTorch() {
        haptic()
        val current = _uiState.value
        if (current.isScreenTorchActive) {
            _uiState.update { it.copy(isScreenTorchActive = false, isHardwareTorchOn = false) }
            setStatus("FLASH // Linterna de pantalla apagada.")
            return
        }
        if (current.isHardwareTorchOn) {
            hardware.setHardwareTorch(false)
            _uiState.update { it.copy(isHardwareTorchOn = false) }
            setStatus("FLASH // Linterna LED apagada.")
        } else {
            val ledSuccess = hardware.setHardwareTorch(true)
            if (ledSuccess) {
                _uiState.update { it.copy(isHardwareTorchOn = true) }
                setStatus("FLASH // Linterna LED trasera encendida.")
            } else {
                _uiState.update { it.copy(isScreenTorchActive = true, isHardwareTorchOn = false) }
                setStatus("FLASH // Sin LED físico: linterna de pantalla activada.")
            }
        }
    }

    fun activateScreenTorch() {
        haptic()
        hardware.setHardwareTorch(false)
        _uiState.update { it.copy(isScreenTorchActive = true, isHardwareTorchOn = false) }
    }

    fun dismissScreenTorch() {
        haptic()
        _uiState.update { it.copy(isScreenTorchActive = false) }
    }

    // Quick System Settings Bar & App Drawer
    fun updateAppSearchQuery(query: String) {
        _uiState.update { it.copy(appSearchQuery = query) }
    }

    fun toggleOnlyPinnedApps() {
        haptic()
        _uiState.update { it.copy(onlyPinnedApps = !it.onlyPinnedApps) }
    }

    fun togglePinApp(packageName: String) {
        haptic()
        val next = pinnedPackages.toMutableSet().apply {
            if (contains(packageName)) remove(packageName) else add(packageName)
        }
        pinnedPackages = next
        viewModelScope.launch { repo.savePinnedPackages(next) }
        refreshInstalledApps()
    }

    fun launchApp(appPackage: String, appLabel: String) {
        haptic()
        val ok = hardware.launchApp(appPackage)
        setStatus(if (ok) "INV // Ejecutando $appLabel..." else "INV // No se pudo abrir $appLabel.")
    }

    fun openDialer() {
        haptic()
        hardware.openSystemAction(Intent.ACTION_DIAL)
    }

    fun openSettings() {
        haptic()
        hardware.openSystemAction(Settings.ACTION_SETTINGS)
    }

    fun openWifiSettings() {
        haptic()
        hardware.openWifiSettings()
        setStatus("SYS // Panel Wi-Fi abierto.")
    }

    fun openBluetoothSettings() {
        haptic()
        hardware.openBluetoothSettings()
        setStatus("SYS // Ajustes Bluetooth abiertos.")
    }

    fun openDisplaySettings() {
        haptic()
        hardware.openDisplaySettings()
    }

    fun updateScreenBrightness(value: Float) {
        val clamped = value.coerceIn(0.08f, 1.0f)
        _uiState.update { it.copy(screenBrightness = clamped) }
    }

    fun updateMediaVolume(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        hardware.setMediaVolumeNormalized(clamped)
        _uiState.update { it.copy(mediaVolume = clamped) }
    }

    fun openHomeLauncherSettings() {
        haptic()
        val ok = hardware.openHomeLauncherSettings()
        setStatus(if (ok) "SYS // Abriendo selector de Launcher..." else "SYS // Abre Ajustes > Apps predeterminadas.")
    }

    fun openNotificationListenerSettings() {
        haptic()
        val ok = hardware.openNotificationListenerSettings()
        setStatus(if (ok) "TERMINAL // Activa 'Pip-Boy Notificaciones' en acceso a avisos." else "TERMINAL // Ajustes no disponibles.")
    }

    // Gallery & Local SAF Files
    fun refreshDeviceGalleryPhotos() {
        viewModelScope.launch(Dispatchers.IO) {
            val granted = hardware.hasMediaImagesPermission()
            val photos = if (granted) hardware.queryDeviceGalleryPhotos() else emptyList()
            withContext(Dispatchers.Main) {
                _uiState.update { state ->
                    state.copy(
                        hasMediaImagesPermission = granted,
                        devicePhotos = photos,
                    )
                }
                if (granted) {
                    setStatus("INV // Galería sincronizada: ${photos.size} foto(s) del dispositivo.")
                }
            }
        }
    }

    fun openSystemGallery() {
        haptic()
        val ok = hardware.openSystemGalleryApp()
        setStatus(if (ok) "INV // Abriendo galería del sistema..." else "INV // No se encontró visor de galería.")
    }

    fun openGalleryItem(item: GalleryItem) {
        haptic()
        _uiState.update { it.copy(selectedGalleryItem = item) }
    }

    fun openGalleryItemExternally(item: GalleryItem) {
        val uri = item.contentUri ?: return
        haptic()
        val ok = hardware.openUriExternally(uri, "image/*")
        if (!ok) {
            setStatus("INV // No se pudo abrir en app externa.")
        }
    }

    fun closeGalleryModal() {
        haptic()
        _uiState.update { it.copy(selectedGalleryItem = null) }
    }

    fun toggleGalleryCrtFilter() {
        haptic()
        _uiState.update { it.copy(galleryCrtFilterOn = !it.galleryCrtFilterOn) }
    }

    fun addPickedPhoto(uriString: String) {
        haptic()
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val newItem = GalleryItem(
            id = "user_${System.currentTimeMillis()}",
            title = "CAPTURA PERSONAL // $time",
            meta = "ORIGEN: PHOTO PICKER // HOY",
            contentUri = uriString,
        )
        _uiState.update { state ->
            state.copy(
                devicePhotos = listOf(newItem) + state.devicePhotos,
                galleryItems = listOf(newItem) + state.galleryItems,
                selectedGalleryItem = newItem,
            )
        }
        setStatus("INV // Foto añadida desde Photo Picker.")
    }

    fun addLocalFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        haptic()
        val entries = uris.map { hardware.queryLocalFileEntry(it) }
        _uiState.update { state ->
            state.copy(localFiles = entries + state.localFiles)
        }
        setStatus("INV // ${entries.size} archivo(s) indexados vía SAF.")
    }

    fun openLocalFile(entry: LocalFileEntry) {
        haptic()
        if (entry.mimeType.startsWith("image/")) {
            val gItem = GalleryItem(
                id = entry.id,
                title = entry.name.uppercase(),
                meta = "${entry.mimeType} // ${entry.sizeLabel}",
                contentUri = entry.uriString,
            )
            _uiState.update { it.copy(selectedGalleryItem = gItem) }
        } else {
            val ok = hardware.openUriExternally(entry.uriString, entry.mimeType)
            setStatus(if (ok) "INV // Abriendo ${entry.name}..." else "INV // Sin visor para ${entry.mimeType}.")
        }
    }

    // Stopwatch in INV > EQUIPO
    fun toggleStopwatch() {
        haptic()
        if (_uiState.value.stopwatchRunning) {
            stopwatchJob?.cancel()
            _uiState.update { it.copy(stopwatchRunning = false) }
        } else {
            _uiState.update { it.copy(stopwatchRunning = true) }
            stopwatchJob = viewModelScope.launch {
                var last = System.currentTimeMillis()
                while (isActive) {
                    delay(100L)
                    val now = System.currentTimeMillis()
                    val delta = now - last
                    last = now
                    _uiState.update { it.copy(stopwatchMillis = it.stopwatchMillis + delta) }
                }
            }
        }
    }

    fun resetStopwatch() {
        haptic()
        stopwatchJob?.cancel()
        _uiState.update { it.copy(stopwatchRunning = false, stopwatchMillis = 0L) }
    }

    // DATA: Quests & Notes
    fun toggleQuest(questId: String) {
        haptic()
        val updated = _uiState.value.quests.map { q ->
            if (q.id == questId) q.copy(completed = !q.completed) else q
        }
        _uiState.update { it.copy(quests = updated) }
        viewModelScope.launch { repo.saveQuests(updated) }
    }

    fun addQuest(title: String, detail: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        haptic()
        val newQuest = QuestItem(
            id = "q_${System.currentTimeMillis()}",
            title = cleanTitle,
            detail = detail.trim().ifEmpty { "Objetivo registrado en terminal Pip-Boy." },
            completed = false,
        )
        val updated = listOf(newQuest) + _uiState.value.quests
        _uiState.update { it.copy(quests = updated) }
        viewModelScope.launch { repo.saveQuests(updated) }
        setStatus("DATA // Nueva misión añadida.")
    }

    fun deleteQuest(questId: String) {
        haptic()
        val updated = _uiState.value.quests.filterNot { it.id == questId }
        _uiState.update { it.copy(quests = updated) }
        viewModelScope.launch { repo.saveQuests(updated) }
    }

    fun addNote(title: String, body: String) {
        val cleanBody = body.trim()
        if (cleanBody.isEmpty()) return
        haptic()
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val note = HoloNote(
            id = "n_${System.currentTimeMillis()}",
            title = title.trim().ifEmpty { "HOLO-CINTA" }.uppercase(),
            body = cleanBody,
            timestamp = "HOY // $time",
        )
        val updated = listOf(note) + _uiState.value.notes
        _uiState.update { it.copy(notes = updated) }
        viewModelScope.launch { repo.saveNotes(updated) }
        setStatus("DATA // Holo-nota guardada.")
    }

    fun deleteNote(noteId: String) {
        haptic()
        val updated = _uiState.value.notes.filterNot { it.id == noteId }
        _uiState.update { it.copy(notes = updated) }
        viewModelScope.launch { repo.saveNotes(updated) }
    }

    // MAP controls (persisted in DataStore)
    fun selectMapPrimaryMode(mode: MapPrimaryMode) {
        haptic()
        _uiState.update { it.copy(mapPrimaryMode = mode) }
        persistMapPrefs()
        setStatus("MAP // ${mode.label} activo.")
    }

    fun toggleGoogleMapsGreenFilter() {
        haptic()
        val next = !_uiState.value.googleMapsGreenFilterEnabled
        _uiState.update { it.copy(googleMapsGreenFilterEnabled = next) }
        persistMapPrefs()
        setStatus(
            if (next) {
                "MAP // Filtro verde aplicado a Google Maps Web."
            } else {
                "MAP // Colores reales en Google Maps Web."
            },
        )
    }

    fun selectMapStyle(style: MapVisualStyle) {
        haptic()
        _uiState.update {
            it.copy(
                mapStyle = style,
                mapGreenFilterEnabled = style.defaultGreenFilter,
            )
        }
        persistMapPrefs()
        setStatus("MAP // Capa visual ${style.label} activada.")
    }

    fun cycleMapStyle() {
        val entries = MapVisualStyle.entries
        val next = entries[(_uiState.value.mapStyle.ordinal + 1) % entries.size]
        selectMapStyle(next)
    }

    fun toggleMapGreenFilter() {
        haptic()
        val next = !_uiState.value.mapGreenFilterEnabled
        _uiState.update { it.copy(mapGreenFilterEnabled = next) }
        persistMapPrefs()
        setStatus(
            if (next) {
                "MAP // Filtro verde fósforo activado."
            } else {
                "MAP // Colores reales activados (sin filtro verde)."
            },
        )
    }

    fun toggleMapStyle() {
        cycleMapStyle()
    }

    fun togglePreferWebMap() {
        haptic()
        _uiState.update { it.copy(preferWebMap = !it.preferWebMap) }
        persistMapPrefs()
    }

    fun onUserExploreMap(lat: Double, lon: Double, zoomFloat: Float) {
        val clampedFloat = zoomFloat.coerceIn(5f, 19f)
        val clampedInt = clampedFloat.roundToInt().coerceIn(5, 19)
        lastViewportCenterLat = lat
        lastViewportCenterLon = lon
        _uiState.update {
            it.copy(
                followGps = false,
                mapFocusLat = lat,
                mapFocusLon = lon,
                mapFloatZoom = clampedFloat,
                mapWebZoom = clampedInt,
            )
        }
    }

    fun adjustWebMapZoom(delta: Int) {
        haptic()
        _uiState.update { state ->
            val nextFloat = (state.mapFloatZoom + delta).coerceIn(5f, 19f)
            state.copy(
                followGps = false,
                mapFloatZoom = nextFloat,
                mapWebZoom = nextFloat.roundToInt().coerceIn(5, 19),
            )
        }
        persistMapPrefs()
    }

    fun adjustMapZoom(delta: Float) {
        haptic()
        _uiState.update { it.copy(mapZoom = (it.mapZoom + delta).coerceIn(0.5f, 2.6f)) }
        persistMapPrefs()
    }

    fun panMap(dx: Float, dy: Float) {
        _uiState.update {
            it.copy(
                followGps = false,
                mapPanX = (it.mapPanX + dx).coerceIn(-0.6f, 0.6f),
                mapPanY = (it.mapPanY + dy).coerceIn(-0.6f, 0.6f),
            )
        }
    }

    fun fitVenezuelaBounds() {
        haptic()
        lastViewportCenterLat = 6.42
        lastViewportCenterLon = -66.58
        _uiState.update {
            it.copy(
                followGps = false,
                mapFocusLat = 6.42,
                mapFocusLon = -66.58,
                mapFloatZoom = 6.0f,
                mapWebZoom = 6,
                mapPanX = 0f,
                mapPanY = 0f,
                mapZoom = 1f,
            )
        }
        persistMapPrefs()
        setStatus("MAP // Vista completa de Venezuela (exploración libre).")
    }

    fun recenterMap() {
        haptic()
        _uiState.update {
            it.copy(
                followGps = true,
                mapPanX = 0f,
                mapPanY = 0f,
                mapZoom = 1f,
                mapFloatZoom = 15.5f,
                mapWebZoom = 15,
                mapFocusLat = null,
                mapFocusLon = null,
            )
        }
        persistMapPrefs()
        if (hardware.hasLocationPermission()) {
            refreshPermissionFlags()
        }
        setStatus("MAP // Seguimiento GPS reactivado.")
    }

    private fun loadCachedPoisFromDisk() {
        viewModelScope.launch {
            val cached = OverpassPoiHelper.loadCachedPois(getApplication())
            if (cached.isNotEmpty()) {
                _uiState.update {
                    it.copy(
                        mapPois = cached,
                        poiStatusLabel = "${cached.size} POIs EN CACHÉ LOCAL",
                    )
                }
            }
        }
    }

    fun onMapViewportChanged(
        south: Double,
        west: Double,
        north: Double,
        east: Double,
        zoom: Int,
    ) {
        lastViewportBounds = doubleArrayOf(south, west, north, east)
        lastViewportCenterLat = (south + north) / 2.0
        lastViewportCenterLon = (west + east) / 2.0
        val clampedZoom = zoom.coerceIn(5, 20)
        _uiState.update { state ->
            val label = if (clampedZoom < 13 && !state.isFetchingPois) {
                "ZOOM $clampedZoom · ACERCA ≥ 13 O EXPLORA ZONA (${state.mapPois.size} CACHÉ)"
            } else {
                state.poiStatusLabel
            }
            state.copy(
                mapWebZoom = clampedZoom,
                poiStatusLabel = label,
            )
        }
        if (clampedZoom >= 13) {
            exploreVisiblePois(forceRefresh = false)
        }
    }

    fun exploreVisiblePois(forceRefresh: Boolean = true) {
        if (forceRefresh) haptic()
        val s = _uiState.value
        val bounds = lastViewportBounds
        val cLat = s.mapFocusLat ?: s.telemetry.latitude ?: 8.1222
        val cLon = s.mapFocusLon ?: s.telemetry.longitude ?: -63.5497
        val south = bounds?.get(0) ?: (cLat - 0.03)
        val west = bounds?.get(1) ?: (cLon - 0.03)
        val north = bounds?.get(2) ?: (cLat + 0.03)
        val east = bounds?.get(3) ?: (cLon + 0.03)

        poiJob?.cancel()
        _uiState.update {
            it.copy(
                isFetchingPois = true,
                poiStatusLabel = "BUSCANDO POIs EN OPENSTREETMAP...",
            )
        }
        poiJob = viewModelScope.launch {
            val pois = OverpassPoiHelper.fetchPoisForBounds(
                context = getApplication(),
                south = south,
                west = west,
                north = north,
                east = east,
                forceRefresh = forceRefresh,
            )
            _uiState.update { state ->
                state.copy(
                    mapPois = pois,
                    isFetchingPois = false,
                    poiStatusLabel = if (pois.isNotEmpty()) {
                        "${pois.size} POIs CARGADOS (CACHÉ ACTIVA)"
                    } else {
                        "SIN POIs EN ZONA ACTUAL"
                    },
                )
            }
            if (forceRefresh) {
                setStatus("MAP // Exploración POI completada (${pois.size} puntos en caché).")
            }
        }
    }

    fun togglePoiCategory(category: PoiCategory) {
        haptic()
        _uiState.update { state ->
            val next = state.selectedPoiCategories.toMutableSet().apply {
                if (contains(category)) remove(category) else add(category)
            }
            state.copy(selectedPoiCategories = next)
        }
    }

    fun selectAllPoiCategories() {
        haptic()
        _uiState.update { state ->
            val all = PoiCategory.entries.toSet()
            val next = if (state.selectedPoiCategories.size == all.size) emptySet() else all
            state.copy(selectedPoiCategories = next)
        }
    }

    fun navigateToPoi(lat: Double, lon: Double, name: String) {
        haptic()
        _uiState.update {
            it.copy(
                mapDestinationLat = lat,
                mapDestinationLon = lon,
                mapDestinationName = name,
                routePoints = emptyList(),
                routeDistanceKm = null,
                routeDurationMin = null,
            )
        }
        traceOsrmRoute()
    }

    private fun persistMapPrefs() {
        val s = _uiState.value
        viewModelScope.launch {
            repo.saveMapPreferences(
                primaryMode = s.mapPrimaryMode,
                style = s.mapStyle,
                greenFilterEnabled = s.mapGreenFilterEnabled,
                googleMapsGreenFilterEnabled = s.googleMapsGreenFilterEnabled,
                mapZoom = s.mapZoom,
                mapWebZoom = s.mapWebZoom,
                preferWebMap = s.preferWebMap,
            )
        }
    }

    fun updateMapSearchQuery(query: String) {
        _uiState.update { it.copy(mapSearchQuery = query) }
    }

    fun searchMapPlaces() {
        val q = _uiState.value.mapSearchQuery.trim()
        if (q.isEmpty()) return
        haptic()
        searchPlacesJob?.cancel()
        _uiState.update { it.copy(isSearchingPlaces = true, mapSearchResults = emptyList()) }
        searchPlacesJob = viewModelScope.launch {
            val results = OfflineMapHelper.searchPlacesNominatim(q)
            _uiState.update {
                it.copy(
                    isSearchingPlaces = false,
                    mapSearchResults = results,
                )
            }
            setStatus(
                if (results.isEmpty()) {
                    "MAP // Sin resultados en OpenStreetMap para '$q'."
                } else {
                    "MAP // ${results.size} lugares encontrados para '$q'."
                },
            )
        }
    }

    fun selectSearchResult(result: MapSearchResult) {
        haptic()
        val shortName = result.name.substringBefore(",").trim().ifEmpty { result.name }
        lastViewportCenterLat = result.lat
        lastViewportCenterLon = result.lon
        _uiState.update {
            it.copy(
                followGps = false,
                mapFocusLat = result.lat,
                mapFocusLon = result.lon,
                mapDestinationLat = result.lat,
                mapDestinationLon = result.lon,
                mapDestinationName = shortName,
                mapSearchResults = emptyList(),
                mapPanX = 0f,
                mapPanY = 0f,
                mapFloatZoom = 15.5f,
                mapWebZoom = 15,
                routePoints = emptyList(),
                routeDistanceKm = null,
                routeDurationMin = null,
            )
        }
        setStatus("MAP // Destino fijado: $shortName.")
    }

    fun setMapDestination(lat: Double, lon: Double, label: String? = null) {
        haptic()
        val cleanName = label ?: String.format(Locale.US, "DESTINO (%.4f, %.4f)", lat, lon)
        _uiState.update {
            it.copy(
                mapDestinationLat = lat,
                mapDestinationLon = lon,
                mapDestinationName = cleanName,
                routePoints = emptyList(),
                routeDistanceKm = null,
                routeDurationMin = null,
            )
        }
        setStatus("MAP // Destino marcado: $cleanName")
    }

    fun traceOsrmRoute() {
        val s = _uiState.value
        val destLat = s.mapDestinationLat
        val destLon = s.mapDestinationLon
        if (destLat == null || destLon == null) {
            setStatus("MAP // Toca un punto del mapa o busca un lugar primero.")
            return
        }
        haptic()
        val startLat = s.telemetry.latitude ?: 8.1222
        val startLon = s.telemetry.longitude ?: -63.5497
        osrmRouteJob?.cancel()
        _uiState.update { it.copy(isRoutingOsrm = true) }
        setStatus("MAP // Calculando ruta real OSRM...")
        osrmRouteJob = viewModelScope.launch {
            val result = OfflineMapHelper.fetchOsrmRoute(startLat, startLon, destLat, destLon)
            if (result != null) {
                _uiState.update {
                    it.copy(
                        isRoutingOsrm = false,
                        routePoints = result.points,
                        routeDistanceKm = result.distanceKm,
                        routeDurationMin = result.durationMin,
                    )
                }
                val msg = String.format(
                    Locale.US,
                    "MAP // Ruta OSRM: %.1f km · %d min aprox.",
                    result.distanceKm,
                    result.durationMin,
                )
                setStatus(msg)
            } else {
                _uiState.update { it.copy(isRoutingOsrm = false) }
                setStatus("MAP // No se pudo trazar ruta OSRM (verifica red o destino).")
            }
        }
    }

    fun clearMapRoute() {
        haptic()
        osrmRouteJob?.cancel()
        _uiState.update {
            it.copy(
                mapDestinationLat = null,
                mapDestinationLon = null,
                mapDestinationName = null,
                mapFocusLat = null,
                mapFocusLon = null,
                isRoutingOsrm = false,
                routePoints = emptyList(),
                routeDistanceKm = null,
                routeDurationMin = null,
            )
        }
        setStatus("MAP // Destino y ruta limpiados.")
    }

    fun openGoogleMapsRoute() {
        haptic()
        val s = _uiState.value
        val t = s.telemetry
        val targetWp = s.waypoints.lastOrNull { it.type == "CUSTOM" && it.lat != null && it.lon != null }
        val lat = s.mapDestinationLat ?: lastViewportCenterLat ?: targetWp?.lat ?: t.latitude ?: 8.1222
        val lon = s.mapDestinationLon ?: lastViewportCenterLon ?: targetWp?.lon ?: t.longitude ?: -63.5497
        val queryLabel = s.mapDestinationName ?: s.mapSearchQuery.trim().takeIf { it.isNotEmpty() }
        OfflineMapHelper.openGoogleMapsSearchOrNav(getApplication(), lat, lon, queryLabel)
        appendLog("Google Maps abierto en %.4f, %.4f".format(Locale.US, lat, lon))
        setStatus("MAP // Abriendo zona/destino en Google Maps...")
    }

    fun cacheVenezuelaRegion() {
        if (_uiState.value.isCachingOfflineMap) return
        haptic()
        val totalExpected = OfflineMapHelper.buildVenezuelaTileJobs().size
        _uiState.update {
            it.copy(
                isCachingOfflineMap = true,
                offlineMapCacheLabel = "VENEZUELA - RUTAS (Z6-Z10)",
                offlineMapCacheDone = 0,
                offlineMapCacheTotal = totalExpected,
            )
        }
        setStatus("MAP // Descargando carreteras de Venezuela (Zoom 6-10)...")
        offlineCacheJob?.cancel()
        offlineCacheJob = viewModelScope.launch {
            OfflineMapHelper.cacheVenezuelaRegion(getApplication()) { done, total ->
                _uiState.update {
                    it.copy(
                        offlineMapCacheDone = done,
                        offlineMapCacheTotal = total,
                    )
                }
            }
            val (count, bytes) = withContext(Dispatchers.IO) {
                OfflineMapHelper.getCacheStats(getApplication())
            }
            _uiState.update {
                it.copy(
                    isCachingOfflineMap = false,
                    offlineMapCacheLabel = "",
                    cachedOfflineTileCount = count,
                    cachedOfflineBytes = bytes,
                )
            }
            val mb = bytes / (1024.0 * 1024.0)
            appendLog(String.format(Locale.US, "Caché Venezuela lista: %d teselas (%.1f MB).", count, mb))
            setStatus(String.format(Locale.US, "MAP // Venezuela offline lista (%d teselas · %.1f MB).", count, mb))
        }
    }

    fun openAreaPicker() {
        haptic()
        _uiState.update { it.copy(isAreaPickerOpen = true) }
    }

    fun closeAreaPicker() {
        haptic()
        _uiState.update { it.copy(isAreaPickerOpen = false) }
    }

    fun downloadAreaZone(
        zoneName: String,
        layer: MapCacheLayer,
        north: Double,
        south: Double,
        east: Double,
        west: Double,
        centerLat: Double,
        centerLon: Double,
        focusZoom: Float,
    ) {
        if (_uiState.value.isCachingOfflineMap) return
        val estimate = OfflineMapHelper.estimateAreaDownload(north, south, east, west, layer)
        if (estimate.exceeds100Mb) {
            setStatus("MAP // El área supera los 100 MB. Acerca el zoom para descargar.")
            return
        }
        haptic()
        val cleanName = zoneName.trim().ifEmpty {
            String.format(Locale.US, "Zona %.2f, %.2f", centerLat, centerLon)
        }
        _uiState.update {
            it.copy(
                isCachingOfflineMap = true,
                offlineMapCacheLabel = "$cleanName (Z${estimate.minZoom}-Z${estimate.maxZoom} · ${layer.label})",
                offlineMapCacheDone = 0,
                offlineMapCacheTotal = estimate.tileCount,
            )
        }
        setStatus("MAP // Descargando '$cleanName' (${estimate.tileCount} teselas)...")
        offlineCacheJob?.cancel()
        offlineCacheJob = viewModelScope.launch {
            OfflineMapHelper.cacheAreaBounds(
                context = getApplication(),
                layer = layer,
                north = north,
                south = south,
                east = east,
                west = west,
                minZoom = estimate.minZoom,
                maxZoom = estimate.maxZoom,
            ) { done, total ->
                _uiState.update {
                    it.copy(
                        offlineMapCacheDone = done,
                        offlineMapCacheTotal = total,
                    )
                }
            }
            val (count, bytes) = withContext(Dispatchers.IO) {
                OfflineMapHelper.getCacheStats(getApplication())
            }
            val newZone = DownloadedMapZone(
                id = "zone_${System.currentTimeMillis()}",
                name = cleanName,
                layerDir = layer.dirName,
                north = north,
                south = south,
                east = east,
                west = west,
                centerLat = centerLat,
                centerLon = centerLon,
                focusZoom = focusZoom.coerceIn(9f, 16f),
                minZoom = estimate.minZoom,
                maxZoom = estimate.maxZoom,
                tileCount = estimate.tileCount,
                estimatedMb = estimate.estimatedMb.toFloat(),
                createdAtMs = System.currentTimeMillis(),
            )
            val updatedZones = listOf(newZone) + _uiState.value.downloadedZones
            repo.saveDownloadedZones(updatedZones)
            _uiState.update {
                it.copy(
                    isCachingOfflineMap = false,
                    offlineMapCacheLabel = "",
                    cachedOfflineTileCount = count,
                    cachedOfflineBytes = bytes,
                    downloadedZones = updatedZones,
                )
            }
            val totalMb = bytes / (1024.0 * 1024.0)
            appendLog(String.format(Locale.US, "Zona '%s' guardada (%d tiles · %.1f MB total).", cleanName, estimate.tileCount, totalMb))
            setStatus(String.format(Locale.US, "MAP // Zona '%s' lista offline (%.1f MB).", cleanName, estimate.estimatedMb))
        }
    }

    fun goToDownloadedZone(zone: DownloadedMapZone) {
        haptic()
        lastViewportCenterLat = zone.centerLat
        lastViewportCenterLon = zone.centerLon
        _uiState.update { state ->
            val nextStyle = when (zone.layerDir) {
                MapCacheLayer.SATELLITE.dirName -> MapVisualStyle.SATELLITE
                else -> if (state.mapStyle == MapVisualStyle.SATELLITE) MapVisualStyle.REAL_STREETS else state.mapStyle
            }
            state.copy(
                mapPrimaryMode = MapPrimaryMode.OFFLINE_LOCAL,
                isAreaPickerOpen = false,
                followGps = false,
                mapStyle = nextStyle,
                mapGreenFilterEnabled = nextStyle.defaultGreenFilter,
                mapFocusLat = zone.centerLat,
                mapFocusLon = zone.centerLon,
                mapFloatZoom = zone.focusZoom.coerceIn(5f, 19f),
                mapWebZoom = zone.focusZoom.roundToInt().coerceIn(5, 19),
            )
        }
        persistMapPrefs()
        setStatus("MAP // Centrado en zona '${zone.name}'.")
    }

    fun deleteDownloadedZone(zoneId: String) {
        haptic()
        val current = _uiState.value.downloadedZones
        val target = current.firstOrNull { it.id == zoneId } ?: return
        val remaining = current.filterNot { it.id == zoneId }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                OfflineMapHelper.deleteZoneTiles(getApplication(), target, remaining)
            }
            repo.saveDownloadedZones(remaining)
            val (count, bytes) = withContext(Dispatchers.IO) {
                OfflineMapHelper.getCacheStats(getApplication())
            }
            _uiState.update {
                it.copy(
                    downloadedZones = remaining,
                    cachedOfflineTileCount = count,
                    cachedOfflineBytes = bytes,
                )
            }
            setStatus("MAP // Zona '${target.name}' eliminada.")
        }
    }

    fun cacheDetailedMapZone() {
        if (_uiState.value.isCachingOfflineMap) return
        val s = _uiState.value
        val lat = lastViewportCenterLat ?: s.mapDestinationLat ?: s.mapFocusLat ?: s.telemetry.latitude ?: 8.1222
        val lon = lastViewportCenterLon ?: s.mapDestinationLon ?: s.mapFocusLon ?: s.telemetry.longitude ?: -63.5497
        val layer = OfflineMapHelper.layerForStyle(s.mapStyle)
        val delta = 0.04
        downloadAreaZone(
            zoneName = "Zona rápida",
            layer = layer,
            north = lat + delta,
            south = lat - delta,
            east = lon + delta,
            west = lon - delta,
            centerLat = lat,
            centerLon = lon,
            focusZoom = 14f,
        )
    }

    fun cancelOfflineMapCache() {
        haptic()
        offlineCacheJob?.cancel()
        viewModelScope.launch {
            val (count, bytes) = withContext(Dispatchers.IO) {
                OfflineMapHelper.getCacheStats(getApplication())
            }
            _uiState.update {
                it.copy(
                    isCachingOfflineMap = false,
                    offlineMapCacheLabel = "",
                    cachedOfflineTileCount = count,
                    cachedOfflineBytes = bytes,
                )
            }
            setStatus("MAP // Descarga offline detenida.")
        }
    }

    fun clearOfflineMapCache() {
        haptic()
        offlineCacheJob?.cancel()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                OfflineMapHelper.clearTileCache(getApplication())
            }
            repo.saveDownloadedZones(emptyList())
            _uiState.update {
                it.copy(
                    isCachingOfflineMap = false,
                    offlineMapCacheLabel = "",
                    offlineMapCacheDone = 0,
                    offlineMapCacheTotal = 0,
                    cachedOfflineTileCount = 0,
                    cachedOfflineBytes = 0L,
                    downloadedZones = emptyList(),
                )
            }
            setStatus("MAP // Caché offline eliminada (0 MB).")
        }
    }

    fun refreshOfflineMapTileCount() {
        viewModelScope.launch(Dispatchers.IO) {
            val (count, bytes) = OfflineMapHelper.getCacheStats(getApplication())
            _uiState.update {
                it.copy(
                    cachedOfflineTileCount = count,
                    cachedOfflineBytes = bytes,
                )
            }
        }
    }

    fun addWaypoint(xNorm: Float, yNorm: Float) {
        haptic()
        val s = _uiState.value
        val count = s.waypoints.size + 1
        val baseLat = s.telemetry.latitude ?: 8.1222
        val baseLon = s.telemetry.longitude ?: -63.5497
        val clX = xNorm.coerceIn(-0.9f, 0.9f)
        val clY = yNorm.coerceIn(-0.9f, 0.9f)
        val wpLat = baseLat - clY * 0.012
        val wpLon = baseLon + clX * 0.012
        val wp = MapWaypoint(
            id = "wp_${System.currentTimeMillis()}",
            name = "Baliza #$count",
            xNorm = clX,
            yNorm = clY,
            type = "CUSTOM",
            lat = wpLat,
            lon = wpLon,
        )
        val updated = s.waypoints + wp
        _uiState.update { it.copy(waypoints = updated) }
        viewModelScope.launch { repo.saveWaypoints(updated) }
        setStatus("MAP // Marcador '${wp.name}' fijado.")
    }

    fun saveDestinationAsWaypoint() {
        val s = _uiState.value
        val dLat = s.mapDestinationLat ?: return
        val dLon = s.mapDestinationLon ?: return
        haptic()
        val label = (s.mapDestinationName ?: "BALIZA ${s.waypoints.size + 1}").take(32)
        val alreadyExists = s.waypoints.any { wp ->
            wp.lat != null && wp.lon != null &&
                OfflineMapHelper.haversineKm(wp.lat, wp.lon, dLat, dLon) < 0.02f
        }
        if (alreadyExists) {
            setStatus("MAP // Ese marcador ya está guardado.")
            return
        }
        val wp = MapWaypoint(
            id = "wp_${System.currentTimeMillis()}",
            name = label,
            xNorm = 0f,
            yNorm = 0f,
            type = "GUARDADO",
            lat = dLat,
            lon = dLon,
        )
        val updated = listOf(wp) + s.waypoints
        _uiState.update { it.copy(waypoints = updated) }
        viewModelScope.launch { repo.saveWaypoints(updated) }
        setStatus("MAP // Marcador '$label' guardado en memoria local.")
    }

    fun deleteWaypoint(id: String) {
        haptic()
        val updated = _uiState.value.waypoints.filterNot { it.id == id }
        _uiState.update { it.copy(waypoints = updated) }
        viewModelScope.launch { repo.saveWaypoints(updated) }
        setStatus("MAP // Marcador eliminado.")
    }

    // RADIO & Local Music Folders controls
    private fun buildMusicFolders(tracks: List<LocalAudioTrack>): List<MusicFolder> {
        return tracks
            .groupBy { it.folderPath }
            .map { (path, group) ->
                MusicFolder(
                    path = path,
                    name = group.firstOrNull()?.folderName ?: path,
                    trackCount = group.size,
                )
            }
            .sortedWith(compareByDescending<MusicFolder> { it.trackCount }.thenBy { it.name })
    }

    private fun getActiveMusicQueue(state: PipUiState): List<LocalAudioTrack> {
        val visibleByFolder = state.localTracks.filter { track ->
            track.folderPath !in state.hiddenMusicFolders &&
                (state.selectedMusicFolders.isEmpty() || track.folderPath in state.selectedMusicFolders)
        }
        return when (state.musicSortOrder) {
            MusicSortOrder.NEWEST -> visibleByFolder.sortedWith(
                compareByDescending<LocalAudioTrack> { it.dateModifiedMs }
                    .thenBy { it.title.lowercase(Locale.ROOT) },
            )
            MusicSortOrder.OLDEST -> visibleByFolder.sortedWith(
                compareBy<LocalAudioTrack> { it.dateModifiedMs }
                    .thenBy { it.title.lowercase(Locale.ROOT) },
            )
            MusicSortOrder.TITLE_AZ -> visibleByFolder.sortedBy {
                it.title.lowercase(Locale.ROOT)
            }
        }
    }

    fun scanDeviceMusic() {
        musicScanJob?.cancel()
        musicScanJob = viewModelScope.launch(Dispatchers.IO) {
            val granted = hardware.hasMediaAudioPermission()
            val safUris = _uiState.value.savedSafFolderUris.toList()
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        hasMediaAudioPermission = granted,
                        isScanningMusic = true,
                        musicScanProgressCount = 0,
                        musicScanStatusLabel = "ESCANEANDO SECTOR... 0 PISTAS ENCONTRADAS",
                    )
                }
            }

            var lastUiProgressMs = 0L
            val deviceTracks = if (granted) {
                hardware.queryDeviceAudioTracks { count ->
                    val now = System.currentTimeMillis()
                    if (now - lastUiProgressMs >= 160L) {
                        lastUiProgressMs = now
                        _uiState.update {
                            it.copy(
                                musicScanProgressCount = count,
                                musicScanStatusLabel = "ESCANEANDO SECTOR... $count PISTAS ENCONTRADAS",
                            )
                        }
                    }
                }
            } else {
                emptyList()
            }

            val safTracks = mutableListOf<LocalAudioTrack>()
            safUris.forEach { rawUri ->
                runCatching {
                    val (_, found) = hardware.querySafAudioFolder(Uri.parse(rawUri)) { subCount ->
                        val total = deviceTracks.size + safTracks.size + subCount
                        _uiState.update {
                            it.copy(
                                musicScanProgressCount = total,
                                musicScanStatusLabel = "ESCANEANDO CARPETAS SAF... $total PISTAS ENCONTRADAS",
                            )
                        }
                    }
                    safTracks += found
                }
            }

            var finalTracksToCache: List<LocalAudioTrack> = emptyList()
            withContext(Dispatchers.Main) {
                _uiState.update { state ->
                    val customPicked = state.localTracks.filter { it.id.startsWith("trk_") }
                    val merged = (safTracks + deviceTracks + customPicked).distinctBy { it.uriString }
                    val folders = buildMusicFolders(merged)
                    finalTracksToCache = merged
                    state.copy(
                        hasMediaAudioPermission = granted,
                        localTracks = merged,
                        musicFolders = folders,
                        isScanningMusic = false,
                        musicScanProgressCount = merged.size,
                        musicScanStatusLabel = "",
                    )
                }
                val stateNow = _uiState.value
                val total = stateNow.localTracks.size
                val folderCount = stateNow.musicFolders.size
                val playingTrack = stateNow.localTracks.firstOrNull { it.id == stateNow.activeLocalTrackId }
                if (stateNow.isLocalAudioMode && stateNow.isRadioPlaying && playingTrack != null) {
                    setStatus("RADIO // Sonando: ${playingTrack.title} · $total pistas indexadas.")
                } else if (total > 0) {
                    setStatus("RADIO // Escaneo completo: $total pista(s) en $folderCount carpeta(s).")
                } else if (granted) {
                    setStatus("RADIO // No se encontraron archivos de audio compatibles.")
                }
            }
            if (finalTracksToCache.isNotEmpty()) {
                repo.saveMusicLibraryCacheSync(finalTracksToCache)
            }
        }
    }

    fun addSafAudioFolder(treeUri: Uri) {
        haptic()
        viewModelScope.launch(Dispatchers.IO) {
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        isScanningMusic = true,
                        musicScanProgressCount = 0,
                        musicScanStatusLabel = "INDEXANDO CARPETA... 0 PISTAS ENCONTRADAS",
                    )
                }
            }
            val (folderPath, folderTracks) = hardware.querySafAudioFolder(treeUri) { count ->
                _uiState.update {
                    it.copy(
                        musicScanProgressCount = count,
                        musicScanStatusLabel = "INDEXANDO CARPETA... $count PISTAS ENCONTRADAS",
                    )
                }
            }
            var mergedToCache: List<LocalAudioTrack> = emptyList()
            withContext(Dispatchers.Main) {
                if (folderTracks.isEmpty()) {
                    _uiState.update { it.copy(isScanningMusic = false, musicScanStatusLabel = "") }
                    val existingState = _uiState.value
                    val playingTrack = existingState.localTracks.firstOrNull { it.id == existingState.activeLocalTrackId }
                    when {
                        existingState.isLocalAudioMode && existingState.isRadioPlaying && playingTrack != null ->
                            setStatus("RADIO // Carpeta sin audios nuevos. Sonando: ${playingTrack.title}")
                        existingState.localTracks.isNotEmpty() ->
                            setStatus("RADIO // Carpeta vacía. Biblioteca activa: ${existingState.localTracks.size} pistas.")
                        else ->
                            setStatus("RADIO // Esa carpeta no contiene audios (.mp3/.m4a/.wav/.ogg/.flac/.aac/.opus).")
                    }
                    return@withContext
                }
                var trackToAutoPlay: LocalAudioTrack? = null
                val discoveredPaths = folderTracks.map { it.folderPath }.toSet()
                _uiState.update { state ->
                    val merged = (folderTracks + state.localTracks).distinctBy { it.uriString }
                    val folders = buildMusicFolders(merged)
                    mergedToCache = merged
                    if (!state.isRadioPlaying) {
                        trackToAutoPlay = folderTracks.firstOrNull()
                    }
                    state.copy(
                        localTracks = merged,
                        musicFolders = folders,
                        hiddenMusicFolders = state.hiddenMusicFolders - discoveredPaths,
                        selectedMusicFolders = state.selectedMusicFolders + discoveredPaths + folderPath,
                        savedSafFolderUris = state.savedSafFolderUris + treeUri.toString(),
                        isScanningMusic = false,
                        musicScanProgressCount = merged.size,
                        musicScanStatusLabel = "",
                    )
                }
                persistMusicPrefs()
                setStatus("RADIO // Carpeta agregada (${folderTracks.size} pistas indexadas).")
                trackToAutoPlay?.let { playLocalTrack(it) }
            }
            if (mergedToCache.isNotEmpty()) {
                repo.saveMusicLibraryCacheSync(mergedToCache)
            }
        }
    }

    fun toggleMusicFolder(folderPath: String) {
        haptic()
        _uiState.update { state ->
            val next = if (folderPath in state.selectedMusicFolders) {
                state.selectedMusicFolders - folderPath
            } else {
                state.selectedMusicFolders + folderPath
            }
            state.copy(selectedMusicFolders = next)
        }
        persistMusicPrefs()
    }

    fun selectAllMusicFolders() {
        haptic()
        _uiState.update { it.copy(selectedMusicFolders = emptySet()) }
        persistMusicPrefs()
        val visibleCount = getActiveMusicQueue(_uiState.value).size
        setStatus("RADIO // Cola activa: $visibleCount pistas visibles.")
    }

    fun openFolderManager() {
        haptic()
        _uiState.update { it.copy(isFolderManagerOpen = true) }
    }

    fun closeFolderManager() {
        _uiState.update { it.copy(isFolderManagerOpen = false) }
    }

    fun toggleHiddenMusicFolder(folderPath: String) {
        haptic()
        _uiState.update { state ->
            val isCurrentlyHidden = folderPath in state.hiddenMusicFolders
            val nextHidden = if (isCurrentlyHidden) {
                state.hiddenMusicFolders - folderPath
            } else {
                state.hiddenMusicFolders + folderPath
            }
            val nextSelected = if (isCurrentlyHidden) {
                state.selectedMusicFolders
            } else {
                state.selectedMusicFolders - folderPath
            }
            state.copy(
                hiddenMusicFolders = nextHidden,
                selectedMusicFolders = nextSelected,
            )
        }
        persistMusicPrefs()
    }

    fun showAllMusicFolders() {
        haptic()
        _uiState.update { it.copy(hiddenMusicFolders = emptySet()) }
        persistMusicPrefs()
        setStatus("RADIO // Todas las carpetas visibles (${_uiState.value.localTracks.size} pistas).")
    }

    fun hideAllMusicFolders() {
        haptic()
        _uiState.update { state ->
            state.copy(
                hiddenMusicFolders = state.musicFolders.map { it.path }.toSet(),
                selectedMusicFolders = emptySet(),
            )
        }
        persistMusicPrefs()
        setStatus("RADIO // Carpetas ocultas. Selecciona las que deseas mostrar.")
    }

    fun setMusicSortOrder(order: MusicSortOrder) {
        haptic()
        _uiState.update { it.copy(musicSortOrder = order) }
        persistMusicPrefs()
        setStatus("RADIO // Orden cambiado a: ${order.label}.")
    }

    fun updateMusicSearchQuery(query: String) {
        _uiState.update { it.copy(musicSearchQuery = query) }
    }

    private fun persistMusicPrefs() {
        val s = _uiState.value
        viewModelScope.launch {
            repo.saveMusicPreferences(
                selectedFolders = s.selectedMusicFolders,
                hiddenFolders = s.hiddenMusicFolders,
                safFolderUris = s.savedSafFolderUris,
                sortOrder = s.musicSortOrder,
            )
        }
    }

    fun selectStation(station: RadioStation) {
        haptic()
        audioProgressJob?.cancel()
        _uiState.update {
            it.copy(
                activeStationId = station.id,
                isLocalAudioMode = false,
                audioPositionMs = 0L,
                audioDurationMs = 0L,
            )
        }
        radioEngine.switchStation(station)
        if (!_uiState.value.isRadioPlaying || _uiState.value.isLocalAudioMode) {
            radioEngine.start(station, _uiState.value.radioVolume)
            _uiState.update { it.copy(isRadioPlaying = true).withSyncedAutoMood() }
        }
        setStatus("RADIO // Sintonizado: ${station.name} (${station.freq})")
    }

    fun addLocalAudioTracks(uris: List<Uri>) {
        if (uris.isEmpty()) return
        haptic()
        val tracks = uris.map { hardware.queryLocalAudioTrack(it) }
        val first = tracks.first()
        var mergedToCache: List<LocalAudioTrack> = emptyList()
        _uiState.update { state ->
            val merged = (tracks + state.localTracks).distinctBy { it.uriString }
            mergedToCache = merged
            state.copy(
                localTracks = merged,
                musicFolders = buildMusicFolders(merged),
                activeLocalTrackId = first.id,
                isLocalAudioMode = true,
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            repo.saveMusicLibraryCacheSync(mergedToCache)
        }
        playLocalTrack(first)
    }

    private fun startAudioProgressPolling() {
        audioProgressJob?.cancel()
        audioProgressJob = viewModelScope.launch {
            while (isActive) {
                val pos = radioEngine.getCurrentPositionMs()
                val engineDur = radioEngine.getDurationMs()
                var nextTrackToPreload: LocalAudioTrack? = null
                var nextTrackToCrossfade: LocalAudioTrack? = null
                val holdSeekPos = System.currentTimeMillis() < lastSeekHoldUntilMs

                _uiState.update { state ->
                    if (!state.isLocalAudioMode || !state.isRadioPlaying) return@update state
                    val dur = if (engineDur > 0L) engineDur else state.audioDurationMs
                    if (dur > 1800L && !state.isCrossfading && radioEngine.isDeckPlaying() && !holdSeekPos) {
                        val requestedFadeMs = (state.settings.crossfadeDurationSec * 1000f)
                            .roundToInt()
                            .toLong()
                            .coerceIn(500L, 10_000L)
                        val effectiveFadeMs = minOf(
                            requestedFadeMs,
                            (dur * 0.45f).toLong().coerceAtLeast(500L),
                        )
                        val remaining = (dur - pos).coerceAtLeast(0L)
                        val queue = getActiveMusicQueue(state)
                        if (queue.isNotEmpty()) {
                            val currentIdx = queue.indexOfFirst { it.id == state.activeLocalTrackId }
                            val candidate = if (currentIdx < 0) queue.first() else queue[(currentIdx + 1) % queue.size]
                            if (remaining <= effectiveFadeMs + 2800L &&
                                remaining > effectiveFadeMs + 200L &&
                                !radioEngine.hasPreloadedTrack(candidate.id)
                            ) {
                                nextTrackToPreload = candidate
                            }
                            if (remaining in 80L..effectiveFadeMs &&
                                autoCrossfadeTriggeredForTrackId != state.activeLocalTrackId
                            ) {
                                autoCrossfadeTriggeredForTrackId = state.activeLocalTrackId
                                nextTrackToCrossfade = candidate
                            }
                        }
                    }
                    state.copy(
                        audioPositionMs = if (holdSeekPos) state.audioPositionMs else pos,
                        audioDurationMs = dur,
                    )
                }

                nextTrackToPreload?.let { preloadTarget ->
                    radioEngine.preloadNextTrack(
                        context = getApplication(),
                        trackId = preloadTarget.id,
                        uriString = preloadTarget.uriString,
                    )
                }
                nextTrackToCrossfade?.let { nextTarget ->
                    playLocalTrack(nextTarget, isAutoCrossfade = true)
                }
                delay(250L)
            }
        }
    }

    fun playLocalTrack(track: LocalAudioTrack, isAutoCrossfade: Boolean = false) {
        if (!isAutoCrossfade) haptic()
        audioProgressJob?.cancel()
        autoCrossfadeTriggeredForTrackId = null

        val currentState = _uiState.value
        val shouldCrossfade = if (isAutoCrossfade) {
            true
        } else {
            currentState.settings.crossfadeOnManualChange &&
                currentState.isLocalAudioMode &&
                currentState.isRadioPlaying
        }
        val fadeMs = (currentState.settings.crossfadeDurationSec * 1000f)
            .roundToInt()
            .toLong()
            .coerceIn(500L, 10_000L)

        _uiState.update {
            it.copy(
                activeLocalTrackId = track.id,
                isLocalAudioMode = true,
                isRadioPlaying = true,
                audioPositionMs = 0L,
                audioDurationMs = track.durationMs,
            ).withSyncedAutoMood()
        }

        radioEngine.playLocalAudio(
            context = getApplication(),
            trackId = track.id,
            uriString = track.uriString,
            initialVolume = currentState.radioVolume,
            crossfadeDurationMs = fadeMs,
            enableCrossfade = shouldCrossfade,
            exponentialCurve = currentState.settings.exponentialCrossfade,
            onPreparedDuration = { dur ->
                _uiState.update {
                    if (it.activeLocalTrackId == track.id) {
                        it.copy(
                            audioDurationMs = if (dur > 0L) dur else track.durationMs,
                            audioPositionMs = 0L,
                        )
                    } else {
                        it
                    }
                }
            },
            onMixResult = { ok ->
                if (_uiState.value.activeLocalTrackId != track.id) return@playLocalAudio
                if (ok) {
                    startAudioProgressPolling()
                    setStatus(
                        if (shouldCrossfade) {
                            "RADIO // Mezcla DJ hacia ${track.title}"
                        } else {
                            "RADIO // Reproduciendo: ${track.title}"
                        },
                    )
                } else {
                    _uiState.update { it.copy(isRadioPlaying = false).withSyncedAutoMood() }
                    setStatus("RADIO // Error leyendo ${track.title}")
                }
            },
            onNaturalCompletion = {
                viewModelScope.launch(Dispatchers.Main) {
                    if (_uiState.value.activeLocalTrackId == track.id && !_uiState.value.isCrossfading) {
                        playNextTrack(autoAdvance = true)
                    }
                }
            },
        )
    }

    fun playNextTrack(autoAdvance: Boolean = false) {
        if (!autoAdvance) haptic()
        val state = _uiState.value
        val queue = getActiveMusicQueue(state)
        if (queue.isEmpty()) {
            _uiState.update { it.copy(isRadioPlaying = false).withSyncedAutoMood() }
            return
        }
        val currentIdx = queue.indexOfFirst { it.id == state.activeLocalTrackId }
        val nextTrack = if (currentIdx < 0) queue.first() else queue[(currentIdx + 1) % queue.size]
        playLocalTrack(nextTrack, isAutoCrossfade = autoAdvance)
    }

    fun playPreviousTrack() {
        haptic()
        val state = _uiState.value
        val queue = getActiveMusicQueue(state)
        if (queue.isEmpty()) return
        if (state.isLocalAudioMode && state.isRadioPlaying && state.audioPositionMs > 3000L && !state.settings.crossfadeOnManualChange) {
            seekAudioTo(0L)
            return
        }
        val currentIdx = queue.indexOfFirst { it.id == state.activeLocalTrackId }
        val prevTrack = if (currentIdx <= 0) queue.last() else queue[currentIdx - 1]
        playLocalTrack(prevTrack, isAutoCrossfade = false)
    }

    fun seekAudioTo(positionMs: Long) {
        val state = _uiState.value
        if (!state.isLocalAudioMode) return
        val clamped = positionMs.coerceIn(0L, state.audioDurationMs.coerceAtLeast(1L))
        val fadeMs = (state.settings.crossfadeDurationSec * 1000f).toLong().coerceIn(500L, 10_000L)
        if (state.audioDurationMs - clamped > fadeMs + 1200L) {
            autoCrossfadeTriggeredForTrackId = null
        }
        lastSeekHoldUntilMs = System.currentTimeMillis() + 300L
        radioEngine.seekToSmooth(clamped)
        _uiState.update { it.copy(audioPositionMs = clamped) }
    }

    fun toggleRadioPlayback() {
        haptic()
        val state = _uiState.value
        if (state.isRadioPlaying) {
            audioProgressJob?.cancel()
            _uiState.update { it.copy(isRadioPlaying = false).withSyncedAutoMood() }
            if (state.isLocalAudioMode) {
                radioEngine.pauseLocalAudioSmooth()
            } else {
                radioEngine.stop()
            }
            setStatus("RADIO // Reproducción pausada suavemente.")
            return
        }
        if (state.isLocalAudioMode) {
            if (radioEngine.resumeLocalAudioSmooth()) {
                _uiState.update { it.copy(isRadioPlaying = true).withSyncedAutoMood() }
                startAudioProgressPolling()
                setStatus("RADIO // Reproducción reanudada.")
                return
            }
            val queue = getActiveMusicQueue(state)
            val track = queue.firstOrNull { it.id == state.activeLocalTrackId } ?: queue.firstOrNull()
            if (track != null) {
                playLocalTrack(track)
                return
            }
        }
        val station = state.stations.firstOrNull { it.id == state.activeStationId } ?: state.stations.first()
        radioEngine.start(station, state.radioVolume)
        _uiState.update { it.copy(isRadioPlaying = true, isLocalAudioMode = false).withSyncedAutoMood() }
        setStatus("RADIO // Transmitiendo ${station.name}...")
    }

    fun updateRadioVolume(vol: Float) {
        val clamped = vol.coerceIn(0f, 1f)
        _uiState.update { it.copy(radioVolume = clamped) }
        radioEngine.setVolume(clamped)
    }

    fun toggleCrossfadeOnManualChange() {
        haptic()
        val next = !_uiState.value.settings.crossfadeOnManualChange
        updateSettings(_uiState.value.settings.copy(crossfadeOnManualChange = next))
        setStatus(
            if (next) "RADIO // Mezcla en cambio manual ACTIVADA." else "RADIO // Mezcla en cambio manual DESACTIVADA.",
        )
    }

    fun toggleExponentialCrossfade() {
        haptic()
        val next = !_uiState.value.settings.exponentialCrossfade
        updateSettings(_uiState.value.settings.copy(exponentialCrossfade = next))
        setStatus(
            if (next) "RADIO // Curva exponencial de igual potencia ACTIVADA." else "RADIO // Curva lineal ACTIVADA.",
        )
    }

    fun updateCrossfadeDurationSec(seconds: Float) {
        val rounded = ((seconds * 10f).roundToInt() / 10f).coerceIn(0.5f, 10.0f)
        updateSettings(_uiState.value.settings.copy(crossfadeDurationSec = rounded))
    }

    // SYS calibration
    fun selectColorPreset(preset: PhosphorPreset) {
        haptic()
        updateSettings(_uiState.value.settings.copy(preset = preset))
        setStatus("SYS // Fósforo calibrado a ${preset.label}.")
    }

    fun updateScanlineOpacity(opacity: Float) {
        updateSettings(_uiState.value.settings.copy(scanlineOpacity = opacity.coerceIn(0f, 1f)))
    }

    fun updateGlowStrength(glow: Float) {
        updateSettings(_uiState.value.settings.copy(glowStrength = glow.coerceIn(0f, 1.5f)))
    }

    fun updateFontScale(scale: Float) {
        updateSettings(_uiState.value.settings.copy(fontScale = scale.coerceIn(0.85f, 1.25f)))
    }

    fun toggle24HourClock() {
        haptic()
        updateSettings(_uiState.value.settings.copy(use24HourClock = !_uiState.value.settings.use24HourClock))
    }

    fun toggleMetricUnits() {
        haptic()
        val next = !_uiState.value.settings.useMetricUnits
        updateSettings(_uiState.value.settings.copy(useMetricUnits = next))
        setStatus(if (next) "SYS // Unidades métricas (km / kcal)." else "SYS // Unidades imperiales (mi / kcal).")
    }

    fun toggleCrtFlicker() {
        updateSettings(_uiState.value.settings.copy(crtFlickerEnabled = !_uiState.value.settings.crtFlickerEnabled))
    }

    fun toggleHaptics() {
        val next = !_uiState.value.settings.hapticsEnabled
        updateSettings(_uiState.value.settings.copy(hapticsEnabled = next))
        if (next) hardware.triggerHapticTick(true)
    }

    fun toggleNightMode() {
        haptic()
        val next = !_uiState.value.settings.nightModeEnabled
        updateSettings(_uiState.value.settings.copy(nightModeEnabled = next))
        setStatus(
            if (next) {
                "SYS // Modo nocturno AMOLED activado (verde atenuado)."
            } else {
                "SYS // Modo nocturno desactivado (brillo estándar)."
            },
        )
    }

    fun toggleAmoledSleepGuard() {
        haptic()
        val next = !_uiState.value.settings.amoledSleepGuardEnabled
        updateSettings(_uiState.value.settings.copy(amoledSleepGuardEnabled = next))
        setStatus(
            if (next) {
                "SYS // Ahorro AMOLED activo: la pantalla se apagará según el sistema."
            } else {
                "SYS // Guardia de apagado AMOLED desactivada."
            },
        )
    }

    fun toggleFullscreenImmersive() {
        haptic()
        val next = !_uiState.value.settings.fullscreenImmersiveEnabled
        repo.saveFullscreenImmersiveSync(next)
        updateSettings(_uiState.value.settings.copy(fullscreenImmersiveEnabled = next))
        setStatus(
            if (next) {
                "SYS // Pantalla completa inmersiva activada (barra superior oculta)."
            } else {
                "SYS // Barra de estado superior visible."
            },
        )
    }

    fun toggleAutoOptimize() {
        haptic()
        val next = !_uiState.value.settings.autoOptimizeEnabled
        updateSettings(_uiState.value.settings.copy(autoOptimizeEnabled = next))
        setStatus(
            if (next) {
                "SYS // Optimización automática ACTIVADA (pantalla apagada / batería <20%)."
            } else {
                "SYS // Optimización automática DESACTIVADA."
            },
        )
    }

    fun updateUserWeightKg(weightKg: Float) {
        val clean = weightKg.roundToInt().coerceIn(35, 160).toFloat()
        updateSettings(_uiState.value.settings.copy(userWeightKg = clean))
    }

    fun updateUserHeightCm(heightCm: Float) {
        val clean = heightCm.roundToInt().coerceIn(130, 215).toFloat()
        updateSettings(_uiState.value.settings.copy(userHeightCm = clean))
    }

    private fun maybeTriggerAutoOptimize(reason: String) {
        val now = System.currentTimeMillis()
        if ((now - lastAutoOptimizeMs) < 15 * 60_000L) return
        if (_uiState.value.isOptimizing || _uiState.value.isCachingOfflineMap || _uiState.value.isPpgMeasuring) return
        lastAutoOptimizeMs = now
        runPhoneOptimization(isAuto = true, triggerReason = reason)
    }

    fun runPhoneOptimization(
        isAuto: Boolean = false,
        triggerReason: String = "MANUAL",
    ) {
        if (_uiState.value.isOptimizing) return
        if (!isAuto) haptic()
        optimizeJob?.cancel()
        optimizeJob = viewModelScope.launch {
            val app = getApplication<Application>()
            val snapshotState = _uiState.value
            val beforeUsedBytes = Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() }

            if (!isAuto) {
                _uiState.update {
                    it.copy(
                        isOptimizing = true,
                        optimizationScanLines = listOf("> INICIANDO ESCANEO DE MEMORIA Y PROCESOS..."),
                    )
                }
                delay(150L)
            } else {
                _uiState.update { it.copy(isOptimizing = true) }
            }

            // Cancel stale background jobs without interrupting active music or map downloads
            if (snapshotState.activeTab != MainTab.MAP) {
                searchPlacesJob?.cancel()
                poiJob?.cancel()
            }

            val freedCacheBytes = withContext(Dispatchers.IO) {
                var cleared = 0L
                // 1. Coil memory + disk image cache
                runCatching {
                    val loader = Coil.imageLoader(app)
                    withContext(Dispatchers.Main) { loader.memoryCache?.clear() }
                    loader.diskCache?.let { dc ->
                        cleared += dc.size
                        dc.clear()
                    }
                }
                // 2. App temporary cacheDir (preserving filesDir, downloaded zones, preferences)
                runCatching {
                    cleared += deleteDirContentsKeepingRoot(app.cacheDir)
                }
                // 3. Stray non-zone map tiles >= z11 (keeps Venezuela z<=10 & all saved zones)
                runCatching {
                    cleared += OfflineMapHelper.cleanTemporaryUnpinnedTiles(app, snapshotState.downloadedZones)
                }
                cleared
            }

            if (!isAuto) {
                _uiState.update {
                    it.copy(
                        optimizationScanLines = it.optimizationScanLines +
                            "> LIMPIANDO CACHÉ TEMPORAL Y MEMORIA DE IMÁGENES...",
                    )
                }
                delay(180L)
            }

            // Request JVM GC and re-measure
            System.gc()
            delay(80L)
            val afterUsedBytes = Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() }
            val ramFreedMb = (((beforeUsedBytes - afterUsedBytes).coerceAtLeast(0L) + freedCacheBytes) / (1024L * 1024L))
                .coerceAtLeast(1L)
            val cacheKb = (freedCacheBytes / 1024L).coerceAtLeast(0L)

            val battery = hardware.readBattery()
            val systemPowerSave = powerManager?.isPowerSaveMode == true
            val lowPowerFx = systemPowerSave || (battery.percentage < 20 && !battery.isCharging)
            val timeNow = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

            val resultLine = "RAM LIBERADA: $ramFreedMb MB · CACHÉ LIMPIA ($cacheKb KB) · ESTADO: ÓPTIMO"
            val tileStats = withContext(Dispatchers.IO) { OfflineMapHelper.getCacheStats(app) }

            _uiState.update { state ->
                state.copy(
                    isOptimizing = false,
                    lowPowerFxDisabled = lowPowerFx,
                    areAnimationsActive = isAppForeground && isScreenInteractive && !lowPowerFx,
                    cachedOfflineTileCount = tileStats.first,
                    cachedOfflineBytes = tileStats.second,
                    logs = state.logs.take(25),
                    optimizationScanLines = if (isAuto) {
                        state.optimizationScanLines
                    } else {
                        listOf(
                            "> ESCANEO COMPLETADO ($timeNow)",
                            "> ZONAS OFFLINE Y APPS FIJADAS: PROTEGIDAS",
                            "> $resultLine",
                        )
                    },
                    optimizationResultLabel = resultLine,
                    lastOptimizationTime = timeNow,
                )
            }
            setStatus("OPT // [$triggerReason] $resultLine")
        }
    }

    private fun deleteDirContentsKeepingRoot(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var freed = 0L
        dir.listFiles()?.forEach { child ->
            freed += if (child.isDirectory) {
                val sub = deleteDirContentsKeepingRoot(child)
                child.delete()
                sub
            } else {
                val len = child.length()
                if (child.delete()) len else 0L
            }
        }
        return freed
    }

    fun factoryReset() {
        haptic()
        repo.saveFullscreenImmersiveSync(true)
        viewModelScope.launch {
            repo.resetDefaults()
            _uiState.update { it.copy(settings = PipSettings(), screenBrightness = -1f) }
            setStatus("SYS // Parámetros de fábrica ROBCO restaurados.")
        }
    }

    private fun updateSettings(newSettings: PipSettings) {
        _uiState.update { it.copy(settings = newSettings) }
        viewModelScope.launch { repo.saveSettings(newSettings) }
    }

    override fun onCleared() {
        super.onCleared()
        audioProgressJob?.cancel()
        musicScanJob?.cancel()
        weatherJob?.cancel()
        ppgJob?.cancel()
        stopwatchJob?.cancel()
        offlineCacheJob?.cancel()
        searchPlacesJob?.cancel()
        osrmRouteJob?.cancel()
        poiJob?.cancel()
        motoJob?.cancel()
        optimizeJob?.cancel()
        radioEngine.stop()
        hardware.stopSensors()
        hardware.stopLocationUpdates()
        hardware.setHardwareTorch(false)
    }
}
