package com.example

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.MainTab
import com.example.data.PipUiState
import com.example.data.StatSubTab
import com.example.ui.LauncherViewModel
import com.example.ui.components.CrtOverlay
import com.example.ui.components.MotoSpeedometerOverlay
import com.example.ui.components.PipGalleryModal
import com.example.ui.components.PipHeaderBar
import com.example.ui.components.PipMainNavTabs
import com.example.ui.components.PipNotificationCenterDialog
import com.example.ui.components.PipPpgScannerDialog
import com.example.ui.components.PipScreenFlashlightOverlay
import com.example.ui.components.PipStatusBanner
import com.example.ui.components.PipTerminalStatusBar
import com.example.ui.screens.DataScreen
import com.example.ui.screens.InvScreen
import com.example.ui.screens.MapScreen
import com.example.ui.screens.RadioScreen
import com.example.ui.screens.StatScreen
import com.example.ui.screens.SysScreen
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.PipBoyTheme

class MainActivity : ComponentActivity() {

    private val launcherViewModel: LauncherViewModel by lazy {
        ViewModelProvider(this)[LauncherViewModel::class.java]
    }

    private val systemEventReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> launcherViewModel.onScreenOff()
                Intent.ACTION_SCREEN_ON -> launcherViewModel.onScreenOn()
                Intent.ACTION_TIME_TICK,
                Intent.ACTION_BATTERY_LOW -> launcherViewModel.onTimeTick()
            }
        }
    }

    private val lifecycleObserver = LifecycleEventObserver { _, event ->
        when (event) {
            Lifecycle.Event.ON_START -> launcherViewModel.onAppForeground()
            Lifecycle.Event.ON_STOP -> launcherViewModel.onAppBackground()
            else -> Unit
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
        )
        applyImmersiveMode(launcherViewModel.isFullscreenImmersiveEnabled())
        lifecycle.addObserver(lifecycleObserver)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_BATTERY_LOW)
        }
        ContextCompat.registerReceiver(
            this,
            systemEventReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        setContent {
            val viewModel = launcherViewModel
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(state.settings.fullscreenImmersiveEnabled) {
                applyImmersiveMode(state.settings.fullscreenImmersiveEnabled)
            }

            LaunchedEffect(
                state.settings.amoledSleepGuardEnabled,
                state.isScreenTorchActive,
                state.isMotoModeActive,
            ) {
                if (state.isMotoModeActive || state.isScreenTorchActive) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            LaunchedEffect(state.screenBrightness, state.settings.nightModeEnabled, state.isScreenTorchActive) {
                val lp = window.attributes
                lp.screenBrightness = when {
                    state.isScreenTorchActive -> 1.0f
                    state.screenBrightness >= 0f -> state.screenBrightness
                    state.settings.nightModeEnabled -> 0.16f
                    else -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
                window.attributes = lp
            }

            PipBoyTheme(
                preset = state.settings.preset,
                nightMode = state.settings.nightModeEnabled,
                glowStrength = state.settings.glowStrength,
                scanlineOpacity = state.settings.scanlineOpacity,
                fontScale = state.settings.fontScale,
            ) {
                PipBoyLauncherApp(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Pressing HOME in singleTask mode returns to dashboard cleanly without restarting music or map
        launcherViewModel.onHomeButtonPressed()
    }

    override fun onResume() {
        super.onResume()
        launcherViewModel.refreshPermissionFlags()
        applyImmersiveMode(launcherViewModel.isFullscreenImmersiveEnabled())
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveMode(launcherViewModel.isFullscreenImmersiveEnabled())
        }
    }

    override fun onDestroy() {
        lifecycle.removeObserver(lifecycleObserver)
        runCatching { unregisterReceiver(systemEventReceiver) }
        super.onDestroy()
    }

    private fun applyImmersiveMode(fullscreenEnabled: Boolean) {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.decorView.setBackgroundColor(android.graphics.Color.BLACK)

        val lp = window.attributes
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            window.attributes = lp
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = lp
        }

        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false

        if (fullscreenEnabled) {
            controller.hide(WindowInsetsCompat.Type.statusBars())
        } else {
            controller.show(WindowInsetsCompat.Type.statusBars())
        }
    }
}

@Composable
fun PipBoyLauncherApp(
    state: PipUiState,
    viewModel: LauncherViewModel,
) {
    val ppgCameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.refreshPermissionFlags()
        if (granted) viewModel.startPulseMeasurement()
    }

    // Launcher root BackHandler stays enabled so Back never kills/restarts the activity or interrupts Radio/Map
    BackHandler(enabled = true) {
        when {
            state.isPpgScannerOpen -> viewModel.cancelPpgMeasurement(closeModal = true)
            state.isFolderManagerOpen -> viewModel.closeFolderManager()
            state.isMotoModeActive -> viewModel.closeMotoMode()
            state.isNotificationCenterOpen -> viewModel.closeNotificationCenter()
            state.selectedGalleryItem != null -> viewModel.closeGalleryModal()
            state.isScreenTorchActive -> viewModel.dismissScreenTorch()
            state.activeTab != MainTab.STAT -> viewModel.selectMainTab(MainTab.STAT)
            state.statSubTab != StatSubTab.STATUS -> viewModel.selectStatSubTab(StatSubTab.STATUS)
        }
    }

    val primary = MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PipTerminalStatusBar(
                timeCompact = "${state.hoursText}:${state.minutesText}",
                activeNotifications = state.activeStatusNotifications,
                totalNotificationCount = state.activeStatusNotificationCount,
                isNotificationAccessEnabled = state.isNotificationAccessEnabled,
                isBluetoothEnabled = state.isBluetoothEnabled,
                networkType = state.terminalNetworkType,
                batteryPct = state.telemetry.batteryPct,
                isCharging = state.telemetry.isCharging,
                onClickNotification = viewModel::openStatusNotification,
                onClickNotificationZone = viewModel::openDataNotificationsTab,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(AmoledBlack)
                    .border(2.5.dp, primary, RoundedCornerShape(28.dp)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PipHeaderBar(
                        batteryTempC = state.telemetry.batteryTempC,
                        batteryPct = state.telemetry.batteryPct,
                        notificationCount = state.notifications.size.coerceAtLeast(state.hudNotificationCount),
                        isTorchOn = state.isHardwareTorchOn || state.isScreenTorchActive,
                        isNightMode = state.settings.nightModeEnabled,
                        isOptimizing = state.isOptimizing,
                        onToggleTorch = viewModel::toggleTorch,
                        onToggleNightMode = viewModel::toggleNightMode,
                        onOpenNotifications = viewModel::openNotificationCenter,
                        onOptimizePhone = { viewModel.runPhoneOptimization() },
                        weatherTempC = state.telemetry.weatherTempC,
                    )

                PipMainNavTabs(
                    activeTab = state.activeTab,
                    onSelectTab = viewModel::selectMainTab,
                )

                PipStatusBanner(
                    text = state.statusBanner,
                )

                AnimatedContent(
                    targetState = state.activeTab,
                    transitionSpec = {
                        (fadeIn(tween(200)) + slideInVertically(tween(200)) { 10 }) togetherWith
                            fadeOut(tween(120))
                    },
                    label = "tab_transition",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) { tab ->
                    when (tab) {
                        MainTab.STAT -> StatScreen(
                            state = state,
                            onSelectSubTab = viewModel::selectStatSubTab,
                            onCycleVaultBoy = viewModel::cycleVaultMood,
                            onSelectMood = viewModel::selectVaultMood,
                            onToggleAutoMood = viewModel::toggleAutoMood,
                            onOpenPpgScanner = viewModel::openPpgScannerModal,
                            onAdjustSpecial = viewModel::adjustSpecial,
                            onTogglePerk = viewModel::togglePerk,
                            onOpenNotificationAccess = viewModel::openNotificationListenerSettings,
                            onRunOptimize = { viewModel.runPhoneOptimization() },
                            onLaunchApp = viewModel::launchApp,
                            onUnpinApp = viewModel::togglePinApp,
                            onManagePinnedApps = viewModel::navigateToAppDrawer,
                            onOpenNotificationCenter = viewModel::openNotificationCenter,
                            onOpenNotificationSource = viewModel::openNotificationSourceApp,
                            onDismissNotification = viewModel::dismissNotification,
                            onClearNotifications = viewModel::clearAllNotifications,
                            onTogglePhonePedometer = viewModel::togglePhonePedometer,
                            onResetPhoneSteps = viewModel::resetPhoneSteps,
                            onOpenMotoMode = viewModel::openMotoMode,
                            onPermissionsUpdated = viewModel::refreshPermissionFlags,
                        )
                        MainTab.INV -> InvScreen(
                            state = state,
                            onSelectSubTab = viewModel::selectInvSubTab,
                            onSearchQueryChange = viewModel::updateAppSearchQuery,
                            onToggleOnlyPinned = viewModel::toggleOnlyPinnedApps,
                            onRefreshApps = viewModel::refreshInstalledApps,
                            onTogglePinApp = viewModel::togglePinApp,
                            onLaunchApp = viewModel::launchApp,
                            onOpenGalleryItem = viewModel::openGalleryItem,
                            onRefreshGalleryPhotos = viewModel::refreshDeviceGalleryPhotos,
                            onOpenSystemGallery = viewModel::openSystemGallery,
                            onAddPickedPhoto = viewModel::addPickedPhoto,
                            onAddLocalFiles = viewModel::addLocalFiles,
                            onOpenLocalFile = viewModel::openLocalFile,
                            onToggleTorch = viewModel::toggleTorch,
                            onActivateScreenTorch = viewModel::activateScreenTorch,
                            onOpenWifiSettings = viewModel::openWifiSettings,
                            onOpenBluetoothSettings = viewModel::openBluetoothSettings,
                            onOpenDisplaySettings = viewModel::openDisplaySettings,
                            onBrightnessChange = viewModel::updateScreenBrightness,
                            onMediaVolumeChange = viewModel::updateMediaVolume,
                            onToggleStopwatch = viewModel::toggleStopwatch,
                            onResetStopwatch = viewModel::resetStopwatch,
                            onOpenDialer = viewModel::openDialer,
                            onOpenSettings = viewModel::openSettings,
                            onOpenHomeLauncherSettings = viewModel::openHomeLauncherSettings,
                            onToggleNightMode = viewModel::toggleNightMode,
                            onToggleAmoledSleepGuard = viewModel::toggleAmoledSleepGuard,
                            onPermissionsUpdated = viewModel::refreshPermissionFlags,
                        )
                        MainTab.DATA -> DataScreen(
                            state = state,
                            onSelectSubTab = viewModel::selectDataSubTab,
                            onToggleQuest = viewModel::toggleQuest,
                            onAddQuest = viewModel::addQuest,
                            onDeleteQuest = viewModel::deleteQuest,
                            onAddNote = viewModel::addNote,
                            onDeleteNote = viewModel::deleteNote,
                        )
                        MainTab.MAP -> MapScreen(
                            state = state,
                            onSelectSubTab = viewModel::selectMapSubTab,
                            onSelectMapPrimaryMode = viewModel::selectMapPrimaryMode,
                            onToggleGoogleMapsGreenFilter = viewModel::toggleGoogleMapsGreenFilter,
                            onSelectMapStyle = viewModel::selectMapStyle,
                            onToggleGreenFilter = viewModel::toggleMapGreenFilter,
                            onUserExploreMap = viewModel::onUserExploreMap,
                            onAdjustWebZoom = viewModel::adjustWebMapZoom,
                            onFitVenezuelaBounds = viewModel::fitVenezuelaBounds,
                            onRecenter = viewModel::recenterMap,
                            onSearchQueryChange = viewModel::updateMapSearchQuery,
                            onSearchPlaces = viewModel::searchMapPlaces,
                            onSelectSearchResult = viewModel::selectSearchResult,
                            onSetDestination = viewModel::setMapDestination,
                            onSaveDestinationAsWaypoint = viewModel::saveDestinationAsWaypoint,
                            onDeleteWaypoint = viewModel::deleteWaypoint,
                            onTraceOsrmRoute = viewModel::traceOsrmRoute,
                            onClearMapRoute = viewModel::clearMapRoute,
                            onViewportChanged = viewModel::onMapViewportChanged,
                            onExplorePois = { viewModel.exploreVisiblePois(forceRefresh = true) },
                            onTogglePoiCategory = viewModel::togglePoiCategory,
                            onSelectAllPoiCategories = viewModel::selectAllPoiCategories,
                            onNavigateToPoi = viewModel::navigateToPoi,
                            onOpenGoogleMapsRoute = viewModel::openGoogleMapsRoute,
                            onOpenAreaPicker = viewModel::openAreaPicker,
                            onCloseAreaPicker = viewModel::closeAreaPicker,
                            onDownloadAreaZone = viewModel::downloadAreaZone,
                            onGoToDownloadedZone = viewModel::goToDownloadedZone,
                            onDeleteDownloadedZone = viewModel::deleteDownloadedZone,
                            onCacheVenezuelaRegion = viewModel::cacheVenezuelaRegion,
                            onCancelOfflineCache = viewModel::cancelOfflineMapCache,
                            onClearOfflineCache = viewModel::clearOfflineMapCache,
                            onTileSavedRefresh = viewModel::refreshOfflineMapTileCount,
                            onOpenMotoMode = viewModel::openMotoMode,
                            onPermissionsUpdated = viewModel::refreshPermissionFlags,
                        )
                        MainTab.RADIO -> RadioScreen(
                            state = state,
                            onSelectStation = viewModel::selectStation,
                            onScanDeviceMusic = viewModel::scanDeviceMusic,
                            onAddSafFolder = viewModel::addSafAudioFolder,
                            onAddLocalTracks = viewModel::addLocalAudioTracks,
                            onToggleFolder = viewModel::toggleMusicFolder,
                            onSelectAllFolders = viewModel::selectAllMusicFolders,
                            onOpenFolderManager = viewModel::openFolderManager,
                            onCloseFolderManager = viewModel::closeFolderManager,
                            onToggleHiddenFolder = viewModel::toggleHiddenMusicFolder,
                            onShowAllFolders = viewModel::showAllMusicFolders,
                            onHideAllFolders = viewModel::hideAllMusicFolders,
                            onSelectSortOrder = viewModel::setMusicSortOrder,
                            onSearchQueryChange = viewModel::updateMusicSearchQuery,
                            onPlayLocalTrack = { track -> viewModel.playLocalTrack(track) },
                            onPreviousTrack = viewModel::playPreviousTrack,
                            onNextTrack = { viewModel.playNextTrack(autoAdvance = false) },
                            onSeekAudio = viewModel::seekAudioTo,
                            onTogglePlayback = viewModel::toggleRadioPlayback,
                            onVolumeChange = viewModel::updateRadioVolume,
                            onToggleManualCrossfade = viewModel::toggleCrossfadeOnManualChange,
                            onToggleExponentialCrossfade = viewModel::toggleExponentialCrossfade,
                            onCrossfadeDurationChange = viewModel::updateCrossfadeDurationSec,
                            onPermissionsUpdated = viewModel::refreshPermissionFlags,
                        )
                        MainTab.SYS -> SysScreen(
                            state = state,
                            onSelectPreset = viewModel::selectColorPreset,
                            onScanlineChange = viewModel::updateScanlineOpacity,
                            onGlowChange = viewModel::updateGlowStrength,
                            onFontScaleChange = viewModel::updateFontScale,
                            onToggle24H = viewModel::toggle24HourClock,
                            onToggleMetricUnits = viewModel::toggleMetricUnits,
                            onToggleFlicker = viewModel::toggleCrtFlicker,
                            onToggleHaptics = viewModel::toggleHaptics,
                            onToggleNightMode = viewModel::toggleNightMode,
                            onToggleAmoledSleepGuard = viewModel::toggleAmoledSleepGuard,
                            onToggleFullscreenImmersive = viewModel::toggleFullscreenImmersive,
                            onToggleAutoOptimize = viewModel::toggleAutoOptimize,
                            onWeightChange = viewModel::updateUserWeightKg,
                            onHeightChange = viewModel::updateUserHeightCm,
                            onRunOptimize = { viewModel.runPhoneOptimization() },
                            onOpenHomeLauncherSettings = viewModel::openHomeLauncherSettings,
                            onOpenNotificationAccess = viewModel::openNotificationListenerSettings,
                            onFactoryReset = viewModel::factoryReset,
                        )
                    }
                }
            }

            CrtOverlay(
                scanlineOpacity = state.settings.scanlineOpacity,
                flickerEnabled = state.settings.crtFlickerEnabled && !state.settings.nightModeEnabled,
                phosphorColor = primary,
                animationsActive = state.areAnimationsActive,
                modifier = Modifier.fillMaxSize(),
            )
            }
        }
    }

    if (state.isMotoModeActive) {
        MotoSpeedometerOverlay(
            state = state,
            onToggleTrip = viewModel::toggleMotoTrip,
            onResetTrip = viewModel::resetMotoTrip,
            onExitMotoMode = viewModel::closeMotoMode,
            onPermissionsUpdated = viewModel::refreshPermissionFlags,
        )
    }

    if (state.isScreenTorchActive) {
        PipScreenFlashlightOverlay(onDismiss = viewModel::dismissScreenTorch)
    }

    if (state.isPpgScannerOpen) {
        PipPpgScannerDialog(
            state = state,
            onStartMeasure = viewModel::startPulseMeasurement,
            onRequestCameraPermission = {
                ppgCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            },
            onCancelAndClose = {
                viewModel.cancelPpgMeasurement(closeModal = true)
            },
        )
    }

    if (state.isNotificationCenterOpen) {
        PipNotificationCenterDialog(
            notifications = state.notifications,
            isNotificationAccessEnabled = state.isNotificationAccessEnabled,
            onOpenSourceApp = viewModel::openNotificationSourceApp,
            onDismissNotification = viewModel::dismissNotification,
            onClearAll = viewModel::clearAllNotifications,
            onOpenBridgeSettings = viewModel::openNotificationListenerSettings,
            onDismiss = viewModel::closeNotificationCenter,
        )
    }

    state.selectedGalleryItem?.let { item ->
        PipGalleryModal(
            item = item,
            crtFilterOn = state.galleryCrtFilterOn,
            onToggleCrtFilter = viewModel::toggleGalleryCrtFilter,
            onOpenExternal = { viewModel.openGalleryItemExternally(item) },
            onDismiss = viewModel::closeGalleryModal,
        )
    }
}
