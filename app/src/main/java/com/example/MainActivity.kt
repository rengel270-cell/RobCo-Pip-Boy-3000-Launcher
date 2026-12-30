package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.MainTab
import com.example.data.PipUiState
import com.example.ui.LauncherViewModel
import com.example.ui.components.CrtOverlay
import com.example.ui.components.PipGalleryModal
import com.example.ui.components.PipHeaderBar
import com.example.ui.components.PipMainNavTabs
import com.example.ui.components.PipScreenFlashlightOverlay
import com.example.ui.components.PipStatusBanner
import com.example.ui.screens.DataScreen
import com.example.ui.screens.InvScreen
import com.example.ui.screens.MapScreen
import com.example.ui.screens.RadioScreen
import com.example.ui.screens.StatScreen
import com.example.ui.screens.SysScreen
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.PipBoyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
        )
        setContent {
            val viewModel: LauncherViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(state.screenBrightness) {
                val lp = window.attributes
                lp.screenBrightness = state.screenBrightness
                window.attributes = lp
            }

            PipBoyTheme(
                preset = state.settings.preset,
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
}

@Composable
fun PipBoyLauncherApp(
    state: PipUiState,
    viewModel: LauncherViewModel,
) {
    BackHandler(enabled = state.selectedGalleryItem != null || state.isScreenTorchActive || state.activeTab != MainTab.STAT) {
        when {
            state.selectedGalleryItem != null -> viewModel.closeGalleryModal()
            state.isScreenTorchActive -> viewModel.dismissScreenTorch()
            state.activeTab != MainTab.STAT -> viewModel.selectMainTab(MainTab.STAT)
        }
    }

    val primary = MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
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
                    notificationCount = state.hudNotificationCount,
                    isTorchOn = state.isHardwareTorchOn || state.isScreenTorchActive,
                    onToggleTorch = viewModel::toggleTorch,
                )

                PipMainNavTabs(
                    activeTab = state.activeTab,
                    onSelectTab = viewModel::selectMainTab,
                )

                PipStatusBanner(
                    text = if (state.isDeefitBridgeEnabled && state.deefitLastMessage != "ESPERANDO DEEFIT PRO...") {
                        "WATCH // ${state.deefitLastMessage}"
                    } else {
                        state.statusBanner
                    },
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
                            onApplyStimpak = viewModel::applyStimpak,
                            onApplyRadAway = viewModel::applyRadAway,
                            onHydrate = viewModel::hydrateCharacter,
                            onStartPulseMeasure = viewModel::startPulseMeasurement,
                            onAdjustSpecial = viewModel::adjustSpecial,
                            onTogglePerk = viewModel::togglePerk,
                            onOpenDeefitBridge = viewModel::openNotificationListenerSettings,
                            onOpenDeefitApp = viewModel::openDeefitProApp,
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
                            onToggleMapStyle = viewModel::toggleMapStyle,
                            onAdjustZoom = viewModel::adjustMapZoom,
                            onPanMap = viewModel::panMap,
                            onRecenter = viewModel::recenterMap,
                            onAddWaypoint = viewModel::addWaypoint,
                            onPermissionsUpdated = viewModel::refreshPermissionFlags,
                        )
                        MainTab.RADIO -> RadioScreen(
                            state = state,
                            onSelectStation = viewModel::selectStation,
                            onAddLocalTracks = viewModel::addLocalAudioTracks,
                            onPlayLocalTrack = viewModel::playLocalTrack,
                            onTogglePlayback = viewModel::toggleRadioPlayback,
                            onVolumeChange = viewModel::updateRadioVolume,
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
                            onOpenHomeLauncherSettings = viewModel::openHomeLauncherSettings,
                            onOpenDeefitBridge = viewModel::openNotificationListenerSettings,
                            onFactoryReset = viewModel::factoryReset,
                        )
                    }
                }
            }

            CrtOverlay(
                scanlineOpacity = state.settings.scanlineOpacity,
                flickerEnabled = state.settings.crtFlickerEnabled,
                phosphorColor = primary,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    if (state.isScreenTorchActive) {
        PipScreenFlashlightOverlay(onDismiss = viewModel::dismissScreenTorch)
    }

    state.selectedGalleryItem?.let { item ->
        PipGalleryModal(
            item = item,
            crtFilterOn = state.galleryCrtFilterOn,
            onToggleCrtFilter = viewModel::toggleGalleryCrtFilter,
            onDismiss = viewModel::closeGalleryModal,
        )
    }
}
