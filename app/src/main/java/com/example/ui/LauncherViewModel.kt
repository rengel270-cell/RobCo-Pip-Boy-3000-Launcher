package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.WatchBridge
import com.example.data.DataSubTab
import com.example.data.GalleryItem
import com.example.data.HoloNote
import com.example.data.InvSubTab
import com.example.data.LocalAudioTrack
import com.example.data.LocalFileEntry
import com.example.data.LogEntry
import com.example.data.MainTab
import com.example.data.MapSubTab
import com.example.data.MapVisualStyle
import com.example.data.MapWaypoint
import com.example.data.PipPreferencesRepository
import com.example.data.PipSettings
import com.example.data.PipUiState
import com.example.data.QuestItem
import com.example.data.RadioStation
import com.example.data.StatSubTab
import com.example.data.VaultMood
import com.example.data.defaultPerks
import com.example.data.defaultSpecialAttrs
import com.example.system.DeviceHardwareController
import com.example.system.PipRadioEngine
import com.example.system.PpgCameraScanner
import com.example.ui.theme.PhosphorPreset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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

    private val _uiState = MutableStateFlow(
        PipUiState(
            mediaVolume = hardware.getMediaVolumeNormalized(),
            wifiStatusLabel = hardware.getWifiStatusLabel(),
            isOnline = hardware.isNetworkOnline(),
        ),
    )
    val uiState: StateFlow<PipUiState> = _uiState.asStateFlow()

    private var pinnedPackages: Set<String> = emptySet()
    private var ppgJob: Job? = null
    private var stopwatchJob: Job? = null

    init {
        observePersistedState()
        observeDeefitBridge()
        startClockAndTelemetryLoop()
        startHardwareSensors()
        refreshPermissionFlags()
        refreshInstalledApps()
        appendLog("Núcleo ROBCO PIP-OS v3.00 inicializado.")
    }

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
                _uiState.update { state ->
                    state.copy(
                        settings = snap.settings,
                        quests = snap.quests,
                        notes = snap.notes,
                        waypoints = snap.waypoints,
                        specialAttrs = updatedSpecial,
                        perks = updatedPerks,
                    )
                }
                refreshInstalledApps()
            }
        }
    }

    private fun observeDeefitBridge() {
        viewModelScope.launch {
            WatchBridge.state.collect { bridge ->
                val nowMs = System.currentTimeMillis()
                _uiState.update { state ->
                    val isNewSync = bridge.lastSyncTime != null &&
                        bridge.lastSyncTime != state.deefitLastSyncTime
                    state.copy(
                        isDeefitBridgeEnabled = bridge.connected || hardware.isNotificationListenerEnabled(),
                        deefitLastSyncTime = bridge.lastSyncTime,
                        deefitLastMessage = bridge.lastMessage,
                        hudNotificationCount = bridge.notificationCount,
                        watchStepsText = bridge.stepsText,
                        watchHeartRateText = bridge.heartRateText,
                        notifications = bridge.recentNotifications,
                        lastDeefitAlertTimestampMs = if (isNewSync) nowMs else state.lastDeefitAlertTimestampMs,
                        telemetry = state.telemetry.copy(
                            bpm = bridge.syncedBpm ?: state.telemetry.bpm,
                            spo2 = bridge.syncedSpo2 ?: state.telemetry.spo2,
                            steps = bridge.syncedSteps ?: state.telemetry.steps,
                            systolic = bridge.syncedSystolic ?: state.telemetry.systolic,
                            diastolic = bridge.syncedDiastolic ?: state.telemetry.diastolic,
                        ),
                    ).withSyncedAutoMood(nowMs)
                }
            }
        }
    }

    private fun startClockAndTelemetryLoop() {
        viewModelScope.launch {
            while (isActive) {
                val now = Date()
                val use24 = _uiState.value.settings.use24HourClock
                val hourPattern = if (use24) "HH" else "hh"
                val hours = SimpleDateFormat(hourPattern, Locale.getDefault()).format(now)
                val minutes = SimpleDateFormat("mm", Locale.getDefault()).format(now)
                val seconds = SimpleDateFormat("ss", Locale.getDefault()).format(now)
                val amPm = if (use24) "24H" else SimpleDateFormat("a", Locale.US).format(now).uppercase()
                val dateStr = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(now)
                val battery = hardware.readBattery()
                val listenerEnabled = hardware.isNotificationListenerEnabled()
                val wifiLabel = hardware.getWifiStatusLabel()
                val online = hardware.isNetworkOnline()

                val nowMs = System.currentTimeMillis()
                _uiState.update { state ->
                    state.copy(
                        hoursText = hours,
                        minutesText = minutes,
                        secondsText = seconds,
                        amPmText = amPm,
                        dateText = dateStr,
                        wifiStatusLabel = wifiLabel,
                        isOnline = online,
                        isDeefitBridgeEnabled = listenerEnabled || WatchBridge.state.value.connected,
                        telemetry = state.telemetry.copy(
                            batteryPct = battery.percentage,
                            batteryTempC = battery.tempC,
                            batteryVoltageMv = battery.voltageMv,
                            isCharging = battery.isCharging,
                        ),
                    ).withSyncedAutoMood(nowMs)
                }
                delay(1000L)
            }
        }
    }

    private fun startHardwareSensors() {
        hardware.startSensors(
            onAccelerometer = { x, y, z, stepped ->
                _uiState.update { state ->
                    val newSteps = if (stepped) state.telemetry.steps + 1 else state.telemetry.steps
                    state.copy(
                        telemetry = state.telemetry.copy(
                            accelX = x,
                            accelY = y,
                            accelZ = z,
                            steps = newSteps,
                        ),
                    ).let { updated ->
                        if (stepped) updated.withSyncedAutoMood() else updated
                    }
                }
            },
            onHardwareStepDelta = { delta ->
                _uiState.update { state ->
                    state.copy(
                        telemetry = state.telemetry.copy(
                            steps = state.telemetry.steps + delta,
                        ),
                    ).withSyncedAutoMood()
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

    fun refreshPermissionFlags() {
        val locGranted = hardware.hasLocationPermission()
        val camGranted = hardware.hasCameraPermission()
        val actGranted = hardware.hasActivityRecognitionPermission()
        val listenerEnabled = hardware.isNotificationListenerEnabled()
        val prevActGranted = _uiState.value.hasActivityRecognitionPermission

        _uiState.update {
            it.copy(
                hasLocationPermission = locGranted,
                hasCameraPermission = camGranted,
                hasActivityRecognitionPermission = actGranted,
                isDeefitBridgeEnabled = listenerEnabled || WatchBridge.state.value.connected,
            )
        }
        if (actGranted && !prevActGranted) {
            startHardwareSensors()
            setStatus("STAT // Sensor de pasos físico activado.")
        }
        if (locGranted) {
            hardware.startLocationUpdates { loc ->
                _uiState.update { state ->
                    state.copy(
                        telemetry = state.telemetry.copy(
                            latitude = loc.latitude,
                            longitude = loc.longitude,
                            gpsAccuracyM = loc.accuracy,
                        ),
                    )
                }
            }
        }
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
        if (t.hp <= 25 || t.rads >= 45) return VaultMood.HERIDO_CRITICO
        if (t.batteryPct <= 18) return VaultMood.CANSADO
        if (t.rads >= 22 || t.hp <= 45) return VaultMood.ALERTA
        if (state.lastTreatmentTimestampMs > 0L && (nowMs - state.lastTreatmentTimestampMs) in 0L until 12_000L) {
            return VaultMood.CURACION_STIMPAK
        }
        if (state.lastHydrateTimestampMs > 0L && (nowMs - state.lastHydrateTimestampMs) in 0L until 12_000L) {
            return VaultMood.FESTEJO_NUKA
        }
        if (state.isPpgMeasuring) return VaultMood.MEDICO
        if (t.bpm >= 110) return VaultMood.CARDIO_CORRER
        if (state.lastDeefitAlertTimestampMs > 0L && (nowMs - state.lastDeefitAlertTimestampMs) in 0L until 18_000L) {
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
                t.steps >= state.settings.stepGoal -> VaultMood.VICTORIA
                t.hp >= 95 && t.rads <= 5 -> VaultMood.FELIZ_THUMBS_UP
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
        _uiState.update { it.copy(activeTab = tab).withSyncedAutoMood() }
        setStatus("SYS // Módulo ${tab.title} activo.")
    }

    fun selectStatSubTab(sub: StatSubTab) {
        haptic()
        _uiState.update { it.copy(statSubTab = sub).withSyncedAutoMood() }
    }

    fun selectInvSubTab(sub: InvSubTab) {
        haptic()
        _uiState.update { it.copy(invSubTab = sub).withSyncedAutoMood() }
    }

    fun selectDataSubTab(sub: DataSubTab) {
        haptic()
        _uiState.update { it.copy(dataSubTab = sub).withSyncedAutoMood() }
    }

    fun selectMapSubTab(sub: MapSubTab) {
        haptic()
        _uiState.update { it.copy(mapSubTab = sub).withSyncedAutoMood() }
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

    fun applyStimpak() {
        haptic()
        val nowMs = System.currentTimeMillis()
        _uiState.update { state ->
            val nextHp = (state.telemetry.hp + 15).coerceAtMost(100)
            state.copy(
                lastTreatmentTimestampMs = nowMs,
                telemetry = state.telemetry.copy(hp = nextHp),
            ).withSyncedAutoMood(nowMs)
        }
        setStatus("STAT // Stimpak aplicado. Salud restaurada.")
    }

    fun applyRadAway() {
        haptic()
        val nowMs = System.currentTimeMillis()
        _uiState.update { state ->
            val nextRads = (state.telemetry.rads - 3).coerceAtLeast(0)
            state.copy(
                lastTreatmentTimestampMs = nowMs,
                telemetry = state.telemetry.copy(rads = nextRads),
            ).withSyncedAutoMood(nowMs)
        }
        setStatus("STAT // RadAway administrado. RADs reducidos.")
    }

    fun hydrateCharacter() {
        haptic()
        val nowMs = System.currentTimeMillis()
        _uiState.update { state ->
            val nextHyd = (state.telemetry.hydration + 14).coerceAtMost(100)
            val nextRads = (state.telemetry.rads + 1).coerceAtMost(99)
            state.copy(
                lastHydrateTimestampMs = nowMs,
                telemetry = state.telemetry.copy(hydration = nextHyd, rads = nextRads),
            ).withSyncedAutoMood(nowMs)
        }
        setStatus("STAT // Agua purificada consumida (+14% hidratación).")
    }

    fun startPulseMeasurement(useOpticalCamera: Boolean = false) {
        if (_uiState.value.isPpgMeasuring) return
        haptic()
        ppgJob?.cancel()
        ppgJob = viewModelScope.launch {
            val useCam = useOpticalCamera && hardware.hasCameraPermission()
            _uiState.update {
                it.copy(
                    isPpgMeasuring = true,
                    ppgProgress = 0f,
                    ppgSourceLabel = if (useCam) "CÁMARA + FLASH" else "SENSORIAL",
                ).withSyncedAutoMood()
            }
            setStatus(
                if (useCam) {
                    "VITALS // Coloca el dedo sobre cámara y flash..."
                } else {
                    "VITALS // Escaneando pulso biométrico..."
                },
            )

            if (useCam) {
                if (_uiState.value.isHardwareTorchOn) {
                    hardware.setHardwareTorch(false)
                    _uiState.update { it.copy(isHardwareTorchOn = false) }
                }
                val result = ppgScanner.measurePulse(
                    durationMs = 5000L,
                    onProgress = { prog ->
                        _uiState.update { it.copy(ppgProgress = prog) }
                    },
                )
                val source = if (result.opticalSignalDetected) "ÓPTICO PPG" else "SIMULACIÓN LIMPIA"
                _uiState.update { state ->
                    state.copy(
                        isPpgMeasuring = false,
                        ppgProgress = 1f,
                        ppgSourceLabel = source,
                        telemetry = state.telemetry.copy(
                            bpm = result.bpm,
                            spo2 = result.spo2,
                        ),
                    ).withSyncedAutoMood()
                }
                setStatus("VITALS // $source: ${result.bpm} BPM · ${result.spo2}% SpO2.")
            } else {
                for (step in 1..20) {
                    delay(140L)
                    _uiState.update { it.copy(ppgProgress = step / 20f) }
                }
                val motionFactor = (kotlin.math.abs(_uiState.value.telemetry.accelX) +
                    kotlin.math.abs(_uiState.value.telemetry.accelY)).toInt().coerceIn(0, 18)
                val measuredBpm = (66 + motionFactor + (System.currentTimeMillis() % 11).toInt()).coerceIn(60, 118)
                val measuredSpo2 = (97 + (System.currentTimeMillis() % 3).toInt()).coerceIn(96, 100)
                _uiState.update { state ->
                    state.copy(
                        isPpgMeasuring = false,
                        ppgProgress = 1f,
                        ppgSourceLabel = "SENSORIAL",
                        telemetry = state.telemetry.copy(
                            bpm = measuredBpm,
                            spo2 = measuredSpo2,
                        ),
                    ).withSyncedAutoMood()
                }
                setStatus("VITALS // Lectura completada: $measuredBpm BPM · $measuredSpo2% SpO2.")
            }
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

    fun openDeefitProApp() {
        haptic()
        val launched = hardware.openDeefitProApp()
        setStatus(
            if (launched != null) {
                "BRIDGE // Abriendo $launched..."
            } else {
                "BRIDGE // Deefit Pro / QiFit no detectado en el dispositivo."
            },
        )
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
        setStatus(if (ok) "BRIDGE // Activa 'Pip-Boy Deefit Bridge' en acceso a notificaciones." else "BRIDGE // Ajustes no disponibles.")
    }

    // Gallery & Local SAF Files
    fun openGalleryItem(item: GalleryItem) {
        haptic()
        _uiState.update { it.copy(selectedGalleryItem = item) }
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
                galleryItems = listOf(newItem) + state.galleryItems,
                selectedGalleryItem = newItem,
            )
        }
        setStatus("INV // Imagen importada sin permisos invasivos.")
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

    // MAP controls
    fun toggleMapStyle() {
        haptic()
        val next = if (_uiState.value.mapStyle == MapVisualStyle.PIPBOY) {
            MapVisualStyle.STYLE_76
        } else {
            MapVisualStyle.PIPBOY
        }
        _uiState.update { it.copy(mapStyle = next) }
        setStatus("MAP // ${next.label} activado.")
    }

    fun adjustMapZoom(delta: Float) {
        haptic()
        _uiState.update { it.copy(mapZoom = (it.mapZoom + delta).coerceIn(0.7f, 2.4f)) }
    }

    fun panMap(dx: Float, dy: Float) {
        _uiState.update {
            it.copy(
                mapPanX = (it.mapPanX + dx).coerceIn(-0.6f, 0.6f),
                mapPanY = (it.mapPanY + dy).coerceIn(-0.6f, 0.6f),
            )
        }
    }

    fun recenterMap() {
        haptic()
        _uiState.update { it.copy(mapPanX = 0f, mapPanY = 0f, mapZoom = 1f) }
        setStatus("MAP // Mapa recentrado en coordenadas objetivo.")
    }

    fun addWaypoint(xNorm: Float, yNorm: Float) {
        haptic()
        val count = _uiState.value.waypoints.size + 1
        val wp = MapWaypoint(
            id = "wp_${System.currentTimeMillis()}",
            name = "Baliza #$count",
            xNorm = xNorm.coerceIn(-0.9f, 0.9f),
            yNorm = yNorm.coerceIn(-0.9f, 0.9f),
            type = "CUSTOM",
        )
        val updated = _uiState.value.waypoints + wp
        _uiState.update { it.copy(waypoints = updated) }
        viewModelScope.launch { repo.saveWaypoints(updated) }
        setStatus("MAP // Marcador '${wp.name}' fijado.")
    }

    // RADIO & Local Audio controls
    fun selectStation(station: RadioStation) {
        haptic()
        _uiState.update { it.copy(activeStationId = station.id, isLocalAudioMode = false) }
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
        _uiState.update { state ->
            state.copy(
                localTracks = tracks + state.localTracks,
                activeLocalTrackId = first.id,
                isLocalAudioMode = true,
            )
        }
        playLocalTrack(first)
    }

    fun playLocalTrack(track: LocalAudioTrack) {
        haptic()
        val ok = radioEngine.playLocalAudio(
            context = getApplication(),
            uriString = track.uriString,
            initialVolume = _uiState.value.radioVolume,
            onCompletion = {
                _uiState.update { it.copy(isRadioPlaying = false).withSyncedAutoMood() }
            },
        )
        _uiState.update {
            it.copy(
                activeLocalTrackId = track.id,
                isLocalAudioMode = true,
                isRadioPlaying = ok,
            ).withSyncedAutoMood()
        }
        setStatus(if (ok) "RADIO // Reproduciendo pista local: ${track.title}" else "RADIO // Error leyendo ${track.title}")
    }

    fun toggleRadioPlayback() {
        haptic()
        val state = _uiState.value
        if (state.isRadioPlaying) {
            radioEngine.stop()
            _uiState.update { it.copy(isRadioPlaying = false).withSyncedAutoMood() }
            setStatus("RADIO // Reproducción pausada.")
            return
        }
        if (state.isLocalAudioMode) {
            val track = state.localTracks.firstOrNull { it.id == state.activeLocalTrackId }
                ?: state.localTracks.firstOrNull()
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

    fun factoryReset() {
        haptic()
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
        radioEngine.stop()
        hardware.stopSensors()
        hardware.stopLocationUpdates()
        hardware.setHardwareTorch(false)
    }
}
