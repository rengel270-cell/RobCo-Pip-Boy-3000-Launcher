package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.SouthAmerica
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DownloadedMapZone
import com.example.data.MapPrimaryMode
import com.example.data.MapSearchResult
import com.example.data.MapSubTab
import com.example.data.MapVisualStyle
import com.example.data.PipUiState
import com.example.data.PoiCategory
import com.example.system.MapCacheLayer
import com.example.system.OfflineMapHelper
import com.example.ui.components.PipPanelBox
import com.example.ui.components.PipProgressBar
import com.example.ui.components.PipSubTabRow
import com.example.ui.theme.LocalPipPalette
import com.example.ui.theme.PhosphorPreset
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val DEFAULT_LAT = 8.1222
private const val DEFAULT_LON = -63.5497

@Composable
fun MapScreen(
    state: PipUiState,
    onSelectSubTab: (MapSubTab) -> Unit,
    onSelectMapPrimaryMode: (MapPrimaryMode) -> Unit,
    onToggleGoogleMapsGreenFilter: () -> Unit,
    onSelectMapStyle: (MapVisualStyle) -> Unit,
    onToggleGreenFilter: () -> Unit,
    onUserExploreMap: (Double, Double, Float) -> Unit,
    onAdjustWebZoom: (Int) -> Unit,
    onFitVenezuelaBounds: () -> Unit,
    onRecenter: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchPlaces: () -> Unit,
    onSelectSearchResult: (MapSearchResult) -> Unit,
    onSetDestination: (Double, Double) -> Unit,
    onSaveDestinationAsWaypoint: () -> Unit,
    onDeleteWaypoint: (String) -> Unit,
    onTraceOsrmRoute: () -> Unit,
    onClearMapRoute: () -> Unit,
    onViewportChanged: (Double, Double, Double, Double, Int) -> Unit,
    onExplorePois: () -> Unit,
    onTogglePoiCategory: (PoiCategory) -> Unit,
    onSelectAllPoiCategories: () -> Unit,
    onNavigateToPoi: (Double, Double, String) -> Unit,
    onOpenGoogleMapsRoute: () -> Unit,
    onOpenAreaPicker: () -> Unit,
    onCloseAreaPicker: () -> Unit,
    onDownloadAreaZone: (String, MapCacheLayer, Double, Double, Double, Double, Double, Double, Float) -> Unit,
    onGoToDownloadedZone: (DownloadedMapZone) -> Unit,
    onDeleteDownloadedZone: (String) -> Unit,
    onCacheVenezuelaRegion: () -> Unit,
    onCancelOfflineCache: () -> Unit,
    onClearOfflineCache: () -> Unit,
    onTileSavedRefresh: () -> Unit,
    onOpenMotoMode: () -> Unit,
    onPermissionsUpdated: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        onPermissionsUpdated()
    }

    Column(modifier = modifier.fillMaxWidth()) {
        PipSubTabRow(
            items = MapSubTab.entries,
            selectedItem = state.mapSubTab,
            labelProvider = { it.label },
            onSelect = onSelectSubTab,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (state.mapSubTab) {
                MapSubTab.LOCAL -> LocalRadarMapContent(
                    state = state,
                    onSelectMapPrimaryMode = onSelectMapPrimaryMode,
                    onToggleGoogleMapsGreenFilter = onToggleGoogleMapsGreenFilter,
                    onSelectMapStyle = onSelectMapStyle,
                    onToggleGreenFilter = onToggleGreenFilter,
                    onUserExploreMap = onUserExploreMap,
                    onAdjustWebZoom = onAdjustWebZoom,
                    onFitVenezuelaBounds = onFitVenezuelaBounds,
                    onRecenter = onRecenter,
                    onSearchQueryChange = onSearchQueryChange,
                    onSearchPlaces = onSearchPlaces,
                    onSelectSearchResult = onSelectSearchResult,
                    onSetDestination = onSetDestination,
                    onSaveDestinationAsWaypoint = onSaveDestinationAsWaypoint,
                    onDeleteWaypoint = onDeleteWaypoint,
                    onTraceOsrmRoute = onTraceOsrmRoute,
                    onClearMapRoute = onClearMapRoute,
                    onViewportChanged = onViewportChanged,
                    onExplorePois = onExplorePois,
                    onTogglePoiCategory = onTogglePoiCategory,
                    onSelectAllPoiCategories = onSelectAllPoiCategories,
                    onNavigateToPoi = onNavigateToPoi,
                    onOpenGoogleMapsRoute = onOpenGoogleMapsRoute,
                    onOpenAreaPicker = onOpenAreaPicker,
                    onCloseAreaPicker = onCloseAreaPicker,
                    onDownloadAreaZone = onDownloadAreaZone,
                    onGoToDownloadedZone = onGoToDownloadedZone,
                    onDeleteDownloadedZone = onDeleteDownloadedZone,
                    onCacheVenezuelaRegion = onCacheVenezuelaRegion,
                    onCancelOfflineCache = onCancelOfflineCache,
                    onClearOfflineCache = onClearOfflineCache,
                    onTileSavedRefresh = onTileSavedRefresh,
                    onOpenMotoMode = onOpenMotoMode,
                    onRequestLocation = {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                    },
                )
                MapSubTab.MUNDIAL -> WorldSectorContent(state = state)
                MapSubTab.BRUJULA -> CompassContent(
                    azimuthDeg = state.telemetry.compassAzimuthDeg,
                    latitude = state.telemetry.latitude,
                    longitude = state.telemetry.longitude,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun LocalRadarMapContent(
    state: PipUiState,
    onSelectMapPrimaryMode: (MapPrimaryMode) -> Unit,
    onToggleGoogleMapsGreenFilter: () -> Unit,
    onSelectMapStyle: (MapVisualStyle) -> Unit,
    onToggleGreenFilter: () -> Unit,
    onUserExploreMap: (Double, Double, Float) -> Unit,
    onAdjustWebZoom: (Int) -> Unit,
    onFitVenezuelaBounds: () -> Unit,
    onRecenter: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchPlaces: () -> Unit,
    onSelectSearchResult: (MapSearchResult) -> Unit,
    onSetDestination: (Double, Double) -> Unit,
    onSaveDestinationAsWaypoint: () -> Unit,
    onDeleteWaypoint: (String) -> Unit,
    onTraceOsrmRoute: () -> Unit,
    onClearMapRoute: () -> Unit,
    onViewportChanged: (Double, Double, Double, Double, Int) -> Unit,
    onExplorePois: () -> Unit,
    onTogglePoiCategory: (PoiCategory) -> Unit,
    onSelectAllPoiCategories: () -> Unit,
    onNavigateToPoi: (Double, Double, String) -> Unit,
    onOpenGoogleMapsRoute: () -> Unit,
    onOpenAreaPicker: () -> Unit,
    onCloseAreaPicker: () -> Unit,
    onDownloadAreaZone: (String, MapCacheLayer, Double, Double, Double, Double, Double, Double, Float) -> Unit,
    onGoToDownloadedZone: (DownloadedMapZone) -> Unit,
    onDeleteDownloadedZone: (String) -> Unit,
    onCacheVenezuelaRegion: () -> Unit,
    onCancelOfflineCache: () -> Unit,
    onClearOfflineCache: () -> Unit,
    onTileSavedRefresh: () -> Unit,
    onOpenMotoMode: () -> Unit,
    onRequestLocation: () -> Unit,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val t = state.telemetry

    val userLat = t.latitude ?: DEFAULT_LAT
    val userLon = t.longitude ?: DEFAULT_LON
    val hueDeg = when (state.settings.preset) {
        PhosphorPreset.GREEN -> 85
        PhosphorPreset.AMBER -> 10
        PhosphorPreset.CYAN -> 150
        PhosphorPreset.CRIMSON -> 320
        PhosphorPreset.WHITE -> 0
    }

    // PRIMARY TOP SWITCH: 1. MODO OFFLINE (PAÍS / LOCAL)  |  2. MODO WEB (GOOGLE MAPS)
    PipPanelBox(highlighted = true) {
        Text(
            text = "MODO PRINCIPAL DE MAPA",
            style = MaterialTheme.typography.labelSmall,
            color = palette.mid,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MapPrimaryMode.entries.forEach { mode ->
                val selected = state.mapPrimaryMode == mode
                val icon = if (mode == MapPrimaryMode.OFFLINE_LOCAL) Icons.Filled.Map else Icons.Filled.Public
                val testTag = if (mode == MapPrimaryMode.OFFLINE_LOCAL) {
                    "btn_primary_mode_offline"
                } else {
                    "btn_primary_mode_gmaps"
                }
                Surface(
                    onClick = { onSelectMapPrimaryMode(mode) },
                    color = if (selected) primary else palette.soft,
                    contentColor = if (selected) Color.Black else primary,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, if (selected) primary else MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag(testTag),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (mode == MapPrimaryMode.OFFLINE_LOCAL) {
                                "MODO OFFLINE\n(PAÍS / LOCAL)"
                            } else {
                                "MODO WEB\n(GOOGLE MAPS)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                    }
                }
            }
        }
    }

    if (state.mapPrimaryMode == MapPrimaryMode.WEB_GOOGLE_MAPS) {
        GoogleMapsWebModeSection(
            state = state,
            userLat = userLat,
            userLon = userLon,
            hueDeg = hueDeg,
            onToggleGoogleMapsGreenFilter = onToggleGoogleMapsGreenFilter,
            onSwitchToOfflineMode = { onSelectMapPrimaryMode(MapPrimaryMode.OFFLINE_LOCAL) },
            onRecenter = onRecenter,
            onOpenGoogleMapsApp = onOpenGoogleMapsRoute,
            onOpenMotoMode = onOpenMotoMode,
            onRequestLocation = onRequestLocation,
        )
    } else if (state.isAreaPickerOpen) {
        val activeCenterLat = if (state.followGps) userLat else (state.mapFocusLat ?: userLat)
        val activeCenterLon = if (state.followGps) userLon else (state.mapFocusLon ?: userLon)
        AreaDownloadPickerSection(
            state = state,
            initialCenterLat = activeCenterLat,
            initialCenterLon = activeCenterLon,
            initialZoom = state.mapFloatZoom.coerceIn(7f, 15f),
            userLat = userLat,
            userLon = userLon,
            onClosePicker = onCloseAreaPicker,
            onDownloadArea = onDownloadAreaZone,
            onCancelDownload = onCancelOfflineCache,
            onGoToZone = onGoToDownloadedZone,
            onDeleteZone = onDeleteDownloadedZone,
        )
    } else {
        UnifiedOfflineMapSection(
            state = state,
            userLat = userLat,
            userLon = userLon,
            onSelectMapStyle = onSelectMapStyle,
            onToggleGreenFilter = onToggleGreenFilter,
            onUserExploreMap = onUserExploreMap,
            onAdjustWebZoom = onAdjustWebZoom,
            onFitVenezuelaBounds = onFitVenezuelaBounds,
            onRecenter = onRecenter,
            onSearchQueryChange = onSearchQueryChange,
            onSearchPlaces = onSearchPlaces,
            onSelectSearchResult = onSelectSearchResult,
            onSetDestination = onSetDestination,
            onSaveDestinationAsWaypoint = onSaveDestinationAsWaypoint,
            onDeleteWaypoint = onDeleteWaypoint,
            onTraceOsrmRoute = onTraceOsrmRoute,
            onClearMapRoute = onClearMapRoute,
            onViewportChanged = onViewportChanged,
            onExplorePois = onExplorePois,
            onTogglePoiCategory = onTogglePoiCategory,
            onSelectAllPoiCategories = onSelectAllPoiCategories,
            onNavigateToPoi = onNavigateToPoi,
            onOpenGoogleMapsRoute = onOpenGoogleMapsRoute,
            onOpenAreaPicker = onOpenAreaPicker,
            onGoToDownloadedZone = onGoToDownloadedZone,
            onDeleteDownloadedZone = onDeleteDownloadedZone,
            onCacheVenezuelaRegion = onCacheVenezuelaRegion,
            onCancelOfflineCache = onCancelOfflineCache,
            onClearOfflineCache = onClearOfflineCache,
            onTileSavedRefresh = onTileSavedRefresh,
            onOpenMotoMode = onOpenMotoMode,
            onRequestLocation = onRequestLocation,
        )
    }
}

@Composable
private fun GoogleMapsWebModeSection(
    state: PipUiState,
    userLat: Double,
    userLon: Double,
    hueDeg: Int,
    onToggleGoogleMapsGreenFilter: () -> Unit,
    onSwitchToOfflineMode: () -> Unit,
    onRecenter: () -> Unit,
    onOpenGoogleMapsApp: () -> Unit,
    onOpenMotoMode: () -> Unit,
    onRequestLocation: () -> Unit,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val t = state.telemetry

    var recenterTick by remember { mutableIntStateOf(0) }
    var reloadTick by remember { mutableIntStateOf(0) }
    var forceEmbedMode by remember { mutableStateOf(false) }
    var gmapsStatus by remember { mutableStateOf("CARGANDO GOOGLE MAPS...") }

    // Row 1: Verde toggle, Centrar, Recargar Web, Embed fallback
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onToggleGoogleMapsGreenFilter,
            color = if (state.googleMapsGreenFilterEnabled) primary else Color(0xFF102216),
            contentColor = if (state.googleMapsGreenFilterEnabled) Color.Black else Color(0xFF9DF7B8),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(
                1.5.dp,
                if (state.googleMapsGreenFilterEnabled) primary else MaterialTheme.colorScheme.outline,
            ),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("btn_gmaps_green_filter"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Filled.ColorLens, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (state.googleMapsGreenFilterEnabled) "VERDE: ON" else "VERDE: OFF",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }

        Surface(
            onClick = {
                recenterTick++
                onRecenter()
            },
            color = palette.soft,
            contentColor = primary,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, primary),
            modifier = Modifier
                .weight(0.95f)
                .height(48.dp)
                .testTag("btn_gmaps_recenter"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Filled.MyLocation, contentDescription = "Centrar en GPS", modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("CENTRAR", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }

        Surface(
            onClick = { reloadTick++ },
            color = palette.soft,
            contentColor = primary,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .weight(1.1f)
                .height(48.dp)
                .testTag("btn_gmaps_reload"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = "Recargar web", modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("RECARGAR WEB", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }

    // Row 2: Always-visible "ABRIR EN APP GMAPS" + Embed fallback toggle + Live status indicator
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = { forceEmbedMode = !forceEmbedMode },
            color = if (forceEmbedMode) primary else palette.soft,
            contentColor = if (forceEmbedMode) Color.Black else primary,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, primary),
            modifier = Modifier
                .weight(0.85f)
                .height(48.dp)
                .testTag("btn_gmaps_embed_toggle"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = if (forceEmbedMode) "WEB: EMBED" else "WEB: VIVO",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }

        Button(
            onClick = onOpenGoogleMapsApp,
            colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .weight(1.45f)
                .height(48.dp)
                .testTag("btn_open_gmaps_native"),
        ) {
            Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = "ABRIR EN APP GMAPS",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    if (!state.isOnline) {
        PipPanelBox(highlighted = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "SIN INTERNET — USA MODO OFFLINE (PAÍS / LOCAL)",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.bright,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onSwitchToOfflineMode,
                    colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("IR A OFFLINE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(380.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black)
            .border(1.5.dp, primary, RoundedCornerShape(12.dp))
            .testTag("gmaps_web_viewport"),
    ) {
        GoogleMapsWebViewport(
            userLat = userLat,
            userLon = userLon,
            hasRealGpsFix = t.latitude != null,
            greenFilterOn = state.googleMapsGreenFilterEnabled,
            hueDeg = hueDeg,
            nightMode = palette.isNightMode,
            amoledSleepGuardEnabled = state.settings.amoledSleepGuardEnabled,
            recenterTick = recenterTick,
            reloadTick = reloadTick,
            forceEmbedMode = forceEmbedMode,
            onStatusChanged = { gmapsStatus = it },
            onOpenNativeGmaps = onOpenGoogleMapsApp,
        )

        Surface(
            color = Color.Black.copy(alpha = 0.82f),
            shape = RoundedCornerShape(4.dp),
            border = BorderStroke(1.dp, if (gmapsStatus.contains("ERROR")) Color(0xFFFF6B6B) else primary),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
        ) {
            Text(
                text = gmapsStatus,
                style = MaterialTheme.typography.labelSmall,
                color = if (gmapsStatus.contains("ERROR")) Color(0xFFFF6B6B) else primary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            )
        }
    }

    MotoAndGpsStatusCards(
        state = state,
        userLat = userLat,
        userLon = userLon,
        modeTitle = "MODO WEB (GOOGLE MAPS)",
        onOpenMotoMode = onOpenMotoMode,
        onRequestLocation = onRequestLocation,
    )
}

@Composable
private fun UnifiedOfflineMapSection(
    state: PipUiState,
    userLat: Double,
    userLon: Double,
    onSelectMapStyle: (MapVisualStyle) -> Unit,
    onToggleGreenFilter: () -> Unit,
    onUserExploreMap: (Double, Double, Float) -> Unit,
    onAdjustWebZoom: (Int) -> Unit,
    onFitVenezuelaBounds: () -> Unit,
    onRecenter: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchPlaces: () -> Unit,
    onSelectSearchResult: (MapSearchResult) -> Unit,
    onSetDestination: (Double, Double) -> Unit,
    onSaveDestinationAsWaypoint: () -> Unit,
    onDeleteWaypoint: (String) -> Unit,
    onTraceOsrmRoute: () -> Unit,
    onClearMapRoute: () -> Unit,
    onViewportChanged: (Double, Double, Double, Double, Int) -> Unit,
    onExplorePois: () -> Unit,
    onTogglePoiCategory: (PoiCategory) -> Unit,
    onSelectAllPoiCategories: () -> Unit,
    onNavigateToPoi: (Double, Double, String) -> Unit,
    onOpenGoogleMapsRoute: () -> Unit,
    onOpenAreaPicker: () -> Unit,
    onGoToDownloadedZone: (DownloadedMapZone) -> Unit,
    onDeleteDownloadedZone: (String) -> Unit,
    onCacheVenezuelaRegion: () -> Unit,
    onCancelOfflineCache: () -> Unit,
    onClearOfflineCache: () -> Unit,
    onTileSavedRefresh: () -> Unit,
    onOpenMotoMode: () -> Unit,
    onRequestLocation: () -> Unit,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val greenFilterOn = state.mapGreenFilterEnabled
    val floatZoom = state.mapFloatZoom.coerceIn(5f, 19f)
    val zoomInt = floatZoom.roundToInt().coerceIn(5, 19)

    // Camera center: ONLY locked to GPS when followGps == true!
    val cameraLat = if (state.followGps) userLat else (state.mapFocusLat ?: userLat)
    val cameraLon = if (state.followGps) userLon else (state.mapFocusLon ?: userLon)

    // 1. Visual Styles (FALLOUT 76, FALLOUT 3, REAL (CALLES), SATELITAL) + Green Filter + Venezuela Bounds
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(MapVisualStyle.entries, key = { it.name }) { style ->
                val selected = state.mapStyle == style
                val icon = when (style) {
                    MapVisualStyle.FALLOUT_76 -> Icons.Filled.Terrain
                    MapVisualStyle.FALLOUT_3 -> Icons.Filled.Radar
                    MapVisualStyle.REAL_STREETS -> Icons.Filled.Map
                    MapVisualStyle.SATELLITE -> Icons.Filled.SatelliteAlt
                }
                Surface(
                    onClick = { onSelectMapStyle(style) },
                    color = if (selected) primary else palette.soft,
                    contentColor = if (selected) Color.Black else primary,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.5.dp, if (selected) primary else MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("btn_map_style_${style.name.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            text = style.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = onToggleGreenFilter,
                color = if (greenFilterOn) primary else Color(0xFF102216),
                contentColor = if (greenFilterOn) Color.Black else Color(0xFF9DF7B8),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.5.dp, if (greenFilterOn) primary else MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(1.1f)
                    .height(48.dp)
                    .testTag("btn_toggle_green_filter"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Filled.ColorLens, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (greenFilterOn) "FILTRO VERDE: ON" else "FILTRO VERDE: OFF",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Surface(
                onClick = onFitVenezuelaBounds,
                color = palette.soft,
                contentColor = primary,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, primary),
                modifier = Modifier
                    .weight(1.1f)
                    .height(48.dp)
                    .testTag("btn_map_fit_venezuela"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Filled.SouthAmerica, contentDescription = "Ver todo Venezuela", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "PAÍS / VENEZUELA",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    // 2. Follow-GPS status chip + Zoom (+/-) + "CENTRAR EN MÍ"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            color = if (state.followGps) primary.copy(alpha = 0.22f) else palette.soft,
            contentColor = primary,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, if (state.followGps) primary else MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .weight(0.95f)
                .height(48.dp),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                Text(
                    text = if (state.followGps) "GPS FIJO · Z$zoomInt" else "LIBRE · Z$zoomInt",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }

        Surface(
            onClick = { onAdjustWebZoom(-1) },
            color = palette.soft,
            contentColor = primary,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .size(48.dp)
                .testTag("btn_map_zoom_out"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Remove, contentDescription = "Alejar mapa", modifier = Modifier.size(20.dp))
            }
        }

        Surface(
            onClick = { onAdjustWebZoom(1) },
            color = palette.soft,
            contentColor = primary,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .size(48.dp)
                .testTag("btn_map_zoom_in"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Add, contentDescription = "Acercar mapa", modifier = Modifier.size(20.dp))
            }
        }

        Surface(
            onClick = onRecenter,
            color = if (state.followGps) primary else palette.soft,
            contentColor = if (state.followGps) Color.Black else primary,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, primary),
            modifier = Modifier
                .weight(1.25f)
                .height(48.dp)
                .testTag("btn_map_recenter"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Filled.MyLocation, contentDescription = "Centrar en mí", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "CENTRAR EN MÍ",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    val filteredPois = remember(state.mapPois, state.selectedPoiCategories) {
        state.mapPois.filter { it.category in state.selectedPoiCategories }
    }

    // 3. Unified Offline + Fallback + Online-Cache Map Viewport (NEVER black!)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(340.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.5.dp, primary, RoundedCornerShape(12.dp))
            .testTag("map_radar_canvas"),
    ) {
        UnifiedSlippyMapViewport(
            centerLat = cameraLat,
            centerLon = cameraLon,
            zoomFloat = floatZoom,
            userLat = userLat,
            userLon = userLon,
            mapStyle = state.mapStyle,
            greenFilterOn = greenFilterOn,
            isOnline = state.isOnline,
            cachedTileTick = state.cachedOfflineTileCount,
            destLat = state.mapDestinationLat,
            destLon = state.mapDestinationLon,
            routePoints = state.routePoints,
            waypoints = state.waypoints,
            filteredPois = filteredPois,
            onUserExplore = onUserExploreMap,
            onLongPressDestination = onSetDestination,
            onNavigateToPoi = onNavigateToPoi,
            onViewportBoundsChanged = onViewportChanged,
            onTileSaved = onTileSavedRefresh,
            animationsActive = state.areAnimationsActive,
        )

        Surface(
            color = Color.Black.copy(alpha = 0.78f),
            shape = RoundedCornerShape(4.dp),
            border = BorderStroke(1.dp, primary),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
        ) {
            Text(
                text = "${state.mapStyle.label} · Z$zoomInt · MANTÉN PULSADO PARA MARCAR",
                style = MaterialTheme.typography.labelSmall,
                color = primary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            )
        }
    }

    // 4. Compact Destination Card (appears when Long-Press or Search Result sets destination)
    val destLat = state.mapDestinationLat
    val destLon = state.mapDestinationLon
    if (destLat != null && destLon != null) {
        DestinationActionCard(
            state = state,
            userLat = userLat,
            userLon = userLon,
            destLat = destLat,
            destLon = destLon,
            onTraceOsrmRoute = onTraceOsrmRoute,
            onSaveDestinationAsWaypoint = onSaveDestinationAsWaypoint,
            onClearMapRoute = onClearMapRoute,
            onOpenGoogleMapsRoute = onOpenGoogleMapsRoute,
        )
    }

    // 5. Offline Area Selector ("DESCARGAR ÁREA") + Country Download + Cache Stats + ZONAS DESCARGADAS
    val cacheMb = state.cachedOfflineBytes / (1024.0 * 1024.0)
    PipPanelBox(highlighted = state.isCachingOfflineMap || state.cachedOfflineTileCount > 0) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("MAPAS OFFLINE (MÁX. 100 MB)", style = MaterialTheme.typography.titleSmall, color = primary)
            Text(
                text = String.format(Locale.US, "%.1f MB (%d TILES)", cacheMb, state.cachedOfflineTileCount),
                style = MaterialTheme.typography.labelSmall,
                color = palette.bright,
                modifier = Modifier.testTag("text_offline_cache_mb"),
            )
        }
        Spacer(Modifier.height(8.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Button(
                onClick = onOpenAreaPicker,
                colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_open_area_picker"),
            ) {
                Icon(Icons.Filled.CropFree, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "DESCARGAR ÁREA",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            OutlinedButton(
                onClick = onCacheVenezuelaRegion,
                enabled = !state.isCachingOfflineMap,
                border = BorderStroke(1.dp, primary),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_map_cache_venezuela"),
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "DESCARGAR PAÍS / VENEZUELA (ZOOM 6-10)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (state.isCachingOfflineMap && state.offlineMapCacheTotal > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${state.offlineMapCacheLabel}: ${state.offlineMapCacheDone}/${state.offlineMapCacheTotal}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.bright,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Surface(
                            onClick = onCancelOfflineCache,
                            color = palette.soft,
                            contentColor = primary,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, primary),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("btn_map_cancel_cache"),
                        ) {
                            Text(
                                text = "DETENER",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            )
                        }
                    }
                    PipProgressBar(progress = state.offlineMapCacheDone.toFloat() / state.offlineMapCacheTotal)
                }
            } else if (state.cachedOfflineTileCount > 0) {
                OutlinedButton(
                    onClick = onClearOfflineCache,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.mid),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("btn_map_clear_cache"),
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("BORRAR TODA LA CACHÉ", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }

    DownloadedZonesCard(
        zones = state.downloadedZones,
        onGoToZone = onGoToDownloadedZone,
        onDeleteZone = onDeleteDownloadedZone,
    )

    // 6. Saved Markers List (Marcadores Guardados)
    if (state.waypoints.isNotEmpty()) {
        PipPanelBox {
            Text(
                text = "MARCADORES GUARDADOS (${state.waypoints.size})",
                style = MaterialTheme.typography.titleSmall,
                color = primary,
            )
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                state.waypoints.take(6).forEach { wp ->
                    val wLat = wp.lat ?: (userLat - wp.yNorm * 0.012)
                    val wLon = wp.lon ?: (userLon + wp.xNorm * 0.012)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                            .clickable { onNavigateToPoi(wLat, wLon, wp.name) }
                            .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "◆ ${wp.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.bright,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${wp.type} · ${String.format(Locale.US, "%.4f, %.4f", wLat, wLon)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.mid,
                            )
                        }
                        IconButton(onClick = { onDeleteWaypoint(wp.id) }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Eliminar marcador ${wp.name}",
                                tint = palette.mid,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    // 7. Nominatim Place Search Bar (Venezuela)
    PipPanelBox {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = state.mapSearchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        "Buscar ciudad, sector o sitio...",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mid,
                    )
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearchPlaces() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    cursorColor = primary,
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("input_map_search"),
            )
            Button(
                onClick = onSearchPlaces,
                enabled = !state.isSearchingPlaces && state.mapSearchQuery.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                modifier = Modifier
                    .height(54.dp)
                    .testTag("btn_map_search"),
            ) {
                Icon(Icons.Filled.Search, contentDescription = "Buscar lugar", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (state.isSearchingPlaces) "..." else "BUSCAR",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        if (state.isSearchingPlaces) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "BUSCANDO EN OPENSTREETMAP (VENEZUELA)...",
                style = MaterialTheme.typography.labelSmall,
                color = palette.bright,
            )
        } else if (state.mapSearchResults.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                state.mapSearchResults.forEachIndexed { idx, res ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                            .clickable { onSelectSearchResult(res) }
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                            .testTag("map_search_result_$idx"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Filled.Place, contentDescription = null, tint = primary, modifier = Modifier.size(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = res.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.bright,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${res.type} · ${String.format(Locale.US, "%.4f, %.4f", res.lat, res.lon)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.mid,
                            )
                        }
                    }
                }
            }
        }
    }

    // 8. Overpass API POI Explorer + Category Filter Bar
    PipPanelBox(highlighted = state.isFetchingPois || filteredPois.isNotEmpty()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("PUNTOS DE INTERÉS (OVERPASS OSM)", style = MaterialTheme.typography.titleSmall, color = primary)
                Text(
                    text = "${state.poiStatusLabel} · FILTRADOS: ${filteredPois.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mid,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    if (floatZoom < 13f) {
                        onUserExploreMap(cameraLat, cameraLon, 14f)
                    } else {
                        onExplorePois()
                    }
                },
                enabled = !state.isFetchingPois,
                colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("btn_explore_pois"),
            ) {
                Icon(Icons.Filled.TravelExplore, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (state.isFetchingPois) "BUSCANDO..." else "EXPLORAR ZONA (POI)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        val allSelected = state.selectedPoiCategories.size == PoiCategory.entries.size
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item(key = "poi_filter_all") {
                Surface(
                    onClick = onSelectAllPoiCategories,
                    color = if (allSelected) primary else palette.soft,
                    contentColor = if (allSelected) Color.Black else primary,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (allSelected) primary else MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("chip_poi_all"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Filled.FilterAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text("TODAS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }

            items(PoiCategory.entries, key = { it.name }) { category ->
                val active = category in state.selectedPoiCategories
                val catColor = if (greenFilterOn) primary else parseHexColor(category.colorHex, primary)
                val catIcon = poiCategoryIcon(category)
                Surface(
                    onClick = { onTogglePoiCategory(category) },
                    color = if (active) catColor else Color.Black,
                    contentColor = if (active) Color.Black else catColor,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.5.dp, if (active) catColor else catColor.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("chip_poi_${category.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(catIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            text = category.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }

    MotoAndGpsStatusCards(
        state = state,
        userLat = userLat,
        userLon = userLon,
        modeTitle = "MODO OFFLINE (${state.mapStyle.label})",
        onOpenMotoMode = onOpenMotoMode,
        onRequestLocation = onRequestLocation,
    )
}

@Composable
private fun DestinationActionCard(
    state: PipUiState,
    userLat: Double,
    userLon: Double,
    destLat: Double,
    destLon: Double,
    onTraceOsrmRoute: () -> Unit,
    onSaveDestinationAsWaypoint: () -> Unit,
    onClearMapRoute: () -> Unit,
    onOpenGoogleMapsRoute: () -> Unit,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val straightDistKm = OfflineMapHelper.haversineKm(userLat, userLon, destLat, destLon)
    val distFromGpsLabel = if (straightDistKm < 1f) {
        "${(straightDistKm * 1000f).roundToInt()} m desde GPS"
    } else {
        String.format(Locale.US, "%.2f km desde GPS", straightDistKm)
    }

    PipPanelBox(highlighted = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.mapDestinationName ?: "DESTINO MARCADO",
                    style = MaterialTheme.typography.titleSmall,
                    color = primary,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${String.format(Locale.US, "%.5f, %.5f", destLat, destLon)} · $distFromGpsLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.bright,
                )
            }
            IconButton(
                onClick = onSaveDestinationAsWaypoint,
                modifier = Modifier.testTag("btn_save_destination_wp"),
            ) {
                Icon(
                    Icons.Filled.BookmarkAdd,
                    contentDescription = "Guardar marcador",
                    tint = primary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        if (state.routeDistanceKm != null && state.routeDurationMin != null) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, primary, RoundedCornerShape(6.dp))
                    .background(palette.soft.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = String.format(Locale.US, "RUTA OSRM: %.1f km", state.routeDistanceKm),
                    style = MaterialTheme.typography.titleSmall,
                    color = primary,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "TIEMPO EST.: ${state.routeDurationMin} min",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.bright,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Button(
                onClick = onTraceOsrmRoute,
                enabled = !state.isRoutingOsrm,
                colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_map_trace_osrm"),
            ) {
                Icon(Icons.Filled.AltRoute, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (state.isRoutingOsrm) "..." else "TRAZAR RUTA",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            OutlinedButton(
                onClick = onClearMapRoute,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.bright),
                modifier = Modifier
                    .weight(0.95f)
                    .height(48.dp)
                    .testTag("btn_map_clear_route"),
            ) {
                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("LIMPIAR", style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }

            OutlinedButton(
                onClick = onOpenGoogleMapsRoute,
                border = BorderStroke(1.dp, primary),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                modifier = Modifier
                    .weight(1.1f)
                    .height(48.dp)
                    .testTag("btn_map_google_route"),
            ) {
                Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("APP GMAPS", style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}

@Composable
private fun MotoAndGpsStatusCards(
    state: PipUiState,
    userLat: Double,
    userLon: Double,
    modeTitle: String,
    onOpenMotoMode: () -> Unit,
    onRequestLocation: () -> Unit,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val t = state.telemetry

    PipPanelBox(highlighted = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("MODO MOTO / VELOCÍMETRO", style = MaterialTheme.typography.titleSmall, color = primary)
                Text(
                    text = "VEL. EN VIVO: ${t.speedKmh.roundToInt()} km/h · PANTALLA SIEMPRE ACTIVA",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mid,
                )
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onOpenMotoMode,
                colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("btn_open_moto_from_map"),
            ) {
                Icon(Icons.Filled.TwoWheeler, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text("MODO MOTO", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }
    }

    PipPanelBox {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "GPS EN VIVO · $modeTitle",
                    style = MaterialTheme.typography.titleSmall,
                    color = primary,
                )
                Text(
                    text = "LAT: ${"%.5f".format(userLat)}  LON: ${"%.5f".format(userLon)}" +
                        (if (t.latitude == null) " (BASE)" else " (GPS ACTIVO)"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.bright,
                )
                Text(
                    text = if (t.gpsAccuracyM != null) {
                        "PRECISIÓN: ±${t.gpsAccuracyM.toInt()} m · VEL: ${t.speedKmh.roundToInt()} km/h"
                    } else {
                        "ACTIVA EL PERMISO GPS PARA UBICACIÓN Y VELOCIDAD EN VIVO"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mid,
                )
            }
            if (!state.hasLocationPermission) {
                Button(
                    onClick = onRequestLocation,
                    colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("btn_grant_location"),
                ) {
                    Icon(Icons.Filled.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ACTIVAR GPS", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

private fun poiCategoryIcon(category: PoiCategory): ImageVector = when (category) {
    PoiCategory.SEGURIDAD -> Icons.Filled.LocalHospital
    PoiCategory.COMBUSTIBLE_VIAS -> Icons.Filled.LocalGasStation
    PoiCategory.COMERCIOS -> Icons.Filled.Storefront
    PoiCategory.COMIDA_BEBIDA -> Icons.Filled.Restaurant
    PoiCategory.ALOJAMIENTO_TURISMO -> Icons.Filled.Hotel
    PoiCategory.RADIO_SENAL -> Icons.Filled.SettingsInputAntenna
    PoiCategory.GEOGRAFIA_OTROS -> Icons.Filled.Public
}

private fun parseHexColor(hex: String, fallback: Color): Color {
    return runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)
}

@Composable
private fun WorldSectorContent(state: PipUiState) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val sectors = listOf(
        "SECTOR 01: CIUDAD BOLÍVAR (8.12, -63.55)" to "BASE ACTIVA // SEÑAL NOMINAL",
        "SECTOR 02: CORREDOR MOJAVE" to "DESPEJADO // BALIZA 104.7",
        "SECTOR 03: SUBESTACIÓN ROBCO" to "ACTIVA // ENERGÍA 92%",
        "SECTOR 04: VALLE SUR" to "PRECAUCIÓN // POLVO ESTÁTICO",
    )

    PipPanelBox {
        Text("MAPA GLOBAL DE SECTORES", style = MaterialTheme.typography.titleSmall, color = primary)
        Spacer(Modifier.height(6.dp))
        sectors.forEach { (name, status) ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                    .padding(8.dp),
            ) {
                Text(name, style = MaterialTheme.typography.titleSmall, color = primary)
                Text(status, style = MaterialTheme.typography.labelSmall, color = palette.mid)
            }
        }
    }

    PipPanelBox {
        Text(
            text = "RUMBO ACTUAL: ${state.telemetry.compassAzimuthDeg.toInt()}° · MARCADORES: ${state.waypoints.size}",
            style = MaterialTheme.typography.labelSmall,
            color = palette.bright,
        )
    }
}

@Composable
private fun CompassContent(
    azimuthDeg: Float,
    latitude: Double?,
    longitude: Double?,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val cardinal = when (((azimuthDeg + 22.5f) % 360f / 45f).toInt()) {
        0 -> "N"
        1 -> "NE"
        2 -> "E"
        3 -> "SE"
        4 -> "S"
        5 -> "SO"
        6 -> "O"
        else -> "NO"
    }

    PipPanelBox(highlighted = true) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Filled.Explore, contentDescription = null, tint = primary, modifier = Modifier.size(18.dp))
            Text("BRÚJULA MAGNÉTICA EN VIVO", style = MaterialTheme.typography.titleSmall, color = primary)
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(190.dp)) {
                val r = size.minDimension / 2f - 8.dp.toPx()
                drawCircle(primary, radius = r, style = Stroke(width = 2.dp.toPx()))
                drawCircle(primary.copy(alpha = 0.25f), radius = r * 0.7f, style = Stroke(width = 1.dp.toPx()))

                rotate(degrees = -azimuthDeg, pivot = center) {
                    for (deg in 0 until 360 step 15) {
                        val rad = Math.toRadians(deg.toDouble() - 90.0)
                        val inner = if (deg % 45 == 0) r * 0.78f else r * 0.88f
                        val start = Offset(
                            center.x + (inner * cos(rad)).toFloat(),
                            center.y + (inner * sin(rad)).toFloat(),
                        )
                        val end = Offset(
                            center.x + (r * cos(rad)).toFloat(),
                            center.y + (r * sin(rad)).toFloat(),
                        )
                        drawLine(
                            color = if (deg == 0) palette.bright else primary,
                            start = start,
                            end = end,
                            strokeWidth = if (deg % 90 == 0) 3.dp.toPx() else 1.5.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                    val north = Path().apply {
                        moveTo(center.x, center.y - r * 0.72f)
                        lineTo(center.x - 8.dp.toPx(), center.y - r * 0.50f)
                        lineTo(center.x + 8.dp.toPx(), center.y - r * 0.50f)
                        close()
                    }
                    drawPath(north, color = palette.bright)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${azimuthDeg.toInt()}°",
                    style = MaterialTheme.typography.headlineMedium,
                    color = primary,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = cardinal,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.bright,
                )
            }
        }
        val lat = latitude ?: DEFAULT_LAT
        val lon = longitude ?: DEFAULT_LON
        Text(
            text = "COORD: ${"%.4f".format(lat)}, ${"%.4f".format(lon)}",
            style = MaterialTheme.typography.labelSmall,
            color = palette.mid,
        )
    }
}
