package com.example.ui.screens

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WbIncandescent
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.GalleryItem
import com.example.data.InvSubTab
import com.example.data.LocalFileEntry
import com.example.data.PipUiState
import com.example.ui.components.PipPanelBox
import com.example.ui.components.PipSubTabRow
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.LocalPipPalette
import java.util.Locale

@Composable
fun InvScreen(
    state: PipUiState,
    onSelectSubTab: (InvSubTab) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleOnlyPinned: () -> Unit,
    onRefreshApps: () -> Unit,
    onTogglePinApp: (String) -> Unit,
    onLaunchApp: (String, String) -> Unit,
    onOpenGalleryItem: (GalleryItem) -> Unit,
    onRefreshGalleryPhotos: () -> Unit,
    onOpenSystemGallery: () -> Unit,
    onAddPickedPhoto: (String) -> Unit,
    onAddLocalFiles: (List<Uri>) -> Unit,
    onOpenLocalFile: (LocalFileEntry) -> Unit,
    onToggleTorch: () -> Unit,
    onActivateScreenTorch: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onOpenDisplaySettings: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onMediaVolumeChange: (Float) -> Unit,
    onToggleStopwatch: () -> Unit,
    onResetStopwatch: () -> Unit,
    onOpenDialer: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHomeLauncherSettings: () -> Unit,
    onToggleNightMode: () -> Unit,
    onToggleAmoledSleepGuard: () -> Unit,
    onPermissionsUpdated: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        uri?.let { onAddPickedPhoto(it.toString()) }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) onAddLocalFiles(uris)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        PipSubTabRow(
            items = InvSubTab.entries,
            selectedItem = state.invSubTab,
            labelProvider = { it.label },
            onSelect = onSelectSubTab,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (state.invSubTab) {
                InvSubTab.APPS -> InvAppsContent(
                    state = state,
                    onSearchQueryChange = onSearchQueryChange,
                    onToggleOnlyPinned = onToggleOnlyPinned,
                    onRefreshApps = onRefreshApps,
                    onTogglePinApp = onTogglePinApp,
                    onLaunchApp = onLaunchApp,
                )
                InvSubTab.GALERIA -> InvGalleryAndFilesContent(
                    state = state,
                    onOpenItem = onOpenGalleryItem,
                    onRefreshPhotos = onRefreshGalleryPhotos,
                    onOpenSystemGallery = onOpenSystemGallery,
                    onPickPhoto = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    onPickFiles = {
                        filePickerLauncher.launch(arrayOf("*/*"))
                    },
                    onOpenLocalFile = onOpenLocalFile,
                    onPermissionsUpdated = onPermissionsUpdated,
                )
                InvSubTab.EQUIPO -> InvGearContent(
                    state = state,
                    onToggleTorch = onToggleTorch,
                    onActivateScreenTorch = onActivateScreenTorch,
                    onOpenWifiSettings = onOpenWifiSettings,
                    onOpenBluetoothSettings = onOpenBluetoothSettings,
                    onOpenDisplaySettings = onOpenDisplaySettings,
                    onBrightnessChange = onBrightnessChange,
                    onMediaVolumeChange = onMediaVolumeChange,
                    onToggleStopwatch = onToggleStopwatch,
                    onResetStopwatch = onResetStopwatch,
                    onOpenDialer = onOpenDialer,
                    onOpenSettings = onOpenSettings,
                    onOpenHomeLauncherSettings = onOpenHomeLauncherSettings,
                    onToggleNightMode = onToggleNightMode,
                    onToggleAmoledSleepGuard = onToggleAmoledSleepGuard,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun InvAppsContent(
    state: PipUiState,
    onSearchQueryChange: (String) -> Unit,
    onToggleOnlyPinned: () -> Unit,
    onRefreshApps: () -> Unit,
    onTogglePinApp: (String) -> Unit,
    onLaunchApp: (String, String) -> Unit,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        OutlinedTextField(
            value = state.appSearchQuery,
            onValueChange = onSearchQueryChange,
            singleLine = true,
            placeholder = {
                Text("BUSCAR PROGRAMA (${state.installedApps.size})...", style = MaterialTheme.typography.labelMedium, color = palette.mid)
            },
            leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = null, tint = primary, modifier = Modifier.size(18.dp))
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedTextColor = primary,
                unfocusedTextColor = primary,
                cursorColor = primary,
            ),
            modifier = Modifier
                .weight(1f)
                .testTag("input_app_search"),
        )
        IconButton(
            onClick = onRefreshApps,
            modifier = Modifier.testTag("btn_refresh_apps"),
        ) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = "Actualizar lista de aplicaciones",
                tint = primary,
                modifier = Modifier.size(20.dp),
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onToggleOnlyPinned,
            color = if (state.onlyPinnedApps) primary else palette.soft,
            contentColor = if (state.onlyPinnedApps) Color.Black else primary,
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, primary),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("btn_filter_pinned"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(14.dp))
                Text(
                    text = if (state.onlyPinnedApps) "FILTRO: SOLO FIJADAS" else "FILTRO: TODAS LAS APPS",
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        Text(
            text = "${state.installedApps.count { it.isPinned }} FIJADAS",
            style = MaterialTheme.typography.labelSmall,
            color = palette.mid,
        )
    }

    val filtered = remember(state.installedApps, state.appSearchQuery, state.onlyPinnedApps) {
        val q = state.appSearchQuery.trim().lowercase()
        state.installedApps.filter { app ->
            val matchesPinned = !state.onlyPinnedApps || app.isPinned
            val matchesQuery = q.isEmpty() ||
                app.label.lowercase().contains(q) ||
                app.packageName.lowercase().contains(q)
            matchesPinned && matchesQuery
        }
    }

    if (filtered.isEmpty()) {
        PipPanelBox {
            Text(
                text = if (state.onlyPinnedApps) {
                    "NO HAY APPS FIJADAS. TOCA EL PIN EN CUALQUIER APP PARA ANCLARLA."
                } else {
                    "NO SE ENCONTRARON APLICACIONES COINCIDENTES."
                },
                style = MaterialTheme.typography.labelMedium,
                color = palette.mid,
            )
        }
    } else {
        filtered.forEach { app ->
            PipPanelBox(highlighted = app.isPinned) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onLaunchApp(app.packageName, app.label) }
                            .padding(vertical = 4.dp),
                    ) {
                        Text(
                            text = (if (app.isPinned) "★ " else "> ") + app.label.uppercase(),
                            style = MaterialTheme.typography.titleSmall,
                            color = primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = app.packageName,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.mid,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onTogglePinApp(app.packageName) },
                            modifier = Modifier.testTag("btn_pin_${app.packageName}"),
                        ) {
                            Icon(
                                imageVector = if (app.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                contentDescription = if (app.isPinned) "Desanclar ${app.label}" else "Anclar ${app.label}",
                                tint = primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = { onLaunchApp(app.packageName, app.label) },
                            modifier = Modifier.testTag("btn_launch_${app.packageName}"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Abrir ${app.label}",
                                tint = primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InvGalleryAndFilesContent(
    state: PipUiState,
    onOpenItem: (GalleryItem) -> Unit,
    onRefreshPhotos: () -> Unit,
    onOpenSystemGallery: () -> Unit,
    onPickPhoto: () -> Unit,
    onPickFiles: () -> Unit,
    onOpenLocalFile: (LocalFileEntry) -> Unit,
    onPermissionsUpdated: () -> Unit,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary

    val imagesPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        onPermissionsUpdated()
    }

    val requestImagesPermission = {
        val perms = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
            )
            else -> arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
            )
        }
        imagesPermissionLauncher.launch(perms)
    }

    if (!state.hasMediaImagesPermission) {
        PipPanelBox(highlighted = true) {
            Text("GALERÍA REAL DEL DISPOSITIVO", style = MaterialTheme.typography.titleSmall, color = primary)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Concede acceso a las imágenes para mostrar tus fotos reales aquí en formato Pip-Boy o usa el Photo Picker.",
                style = MaterialTheme.typography.labelSmall,
                color = palette.mid,
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = requestImagesPermission,
                colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_grant_gallery_permission"),
            ) {
                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("VER FOTOS DEL TELÉFONO", style = MaterialTheme.typography.labelSmall)
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Button(
            onClick = onPickPhoto,
            colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("btn_import_photo"),
        ) {
            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("FOTOS (PICKER)", style = MaterialTheme.typography.labelSmall)
        }

        OutlinedButton(
            onClick = onPickFiles,
            border = BorderStroke(1.dp, primary),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("btn_open_saf_files"),
        ) {
            Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("ARCHIVOS SAF", style = MaterialTheme.typography.labelSmall)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = onOpenSystemGallery,
            border = BorderStroke(1.dp, primary),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("btn_open_system_gallery"),
        ) {
            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("ABRIR GALERÍA DEL SISTEMA", style = MaterialTheme.typography.labelSmall)
        }

        Surface(
            onClick = {
                if (state.hasMediaImagesPermission) onRefreshPhotos() else requestImagesPermission()
            },
            color = palette.soft,
            contentColor = primary,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .size(48.dp)
                .testTag("btn_refresh_device_gallery"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Refresh, contentDescription = "Actualizar fotos", modifier = Modifier.size(20.dp))
            }
        }
    }

    if (state.localFiles.isNotEmpty()) {
        PipPanelBox(highlighted = true) {
            Text("EXPLORADOR DE ARCHIVOS LOCALES (${state.localFiles.size})", style = MaterialTheme.typography.titleSmall, color = primary)
            Spacer(Modifier.height(6.dp))
            state.localFiles.forEach { file ->
                Surface(
                    onClick = { onOpenLocalFile(file) },
                    color = Color.Black,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = file.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${file.mimeType} · ${file.sizeLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.mid,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text("[ABRIR]", style = MaterialTheme.typography.labelSmall, color = palette.bright)
                    }
                }
            }
        }
    }

    val crtTint = remember(primary) {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    0.299f * primary.red, 0.587f * primary.red, 0.114f * primary.red, 0f, 0f,
                    0.299f * primary.green, 0.587f * primary.green, 0.114f * primary.green, 0f, 0f,
                    0.299f * primary.blue, 0.587f * primary.blue, 0.114f * primary.blue, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            ),
        )
    }

    if (state.devicePhotos.isNotEmpty()) {
        Text(
            text = "FOTOS DEL TELÉFONO (${state.devicePhotos.size})",
            style = MaterialTheme.typography.titleSmall,
            color = primary,
        )
        // Safe non-nested 3-column grid using chunked rows inside verticalScroll
        val rows = remember(state.devicePhotos) { state.devicePhotos.chunked(3) }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    rowItems.forEach { item ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(AmoledBlack)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                                .clickable { onOpenItem(item) }
                                .testTag("device_photo_${item.id}"),
                        ) {
                            AsyncImage(
                                model = item.contentUri,
                                contentDescription = item.title,
                                colorFilter = if (state.galleryCrtFilterOn) crtTint else null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    repeat(3 - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    } else if (state.hasMediaImagesPermission) {
        PipPanelBox {
            Text(
                text = "NO SE ENCONTRARON FOTOS EN MEDIASTORE. PUEDES IMPORTAR CON PHOTO PICKER O ABRIR LA GALERÍA DEL SISTEMA.",
                style = MaterialTheme.typography.labelSmall,
                color = palette.mid,
            )
        }
    }

    Text(
        text = "ARCHIVOS HOLOGRÁFICOS ROBCO",
        style = MaterialTheme.typography.titleSmall,
        color = primary,
    )

    state.galleryItems.forEach { item ->
        val previewPainter = if (LocalInspectionMode.current && item.drawableRes != null) {
            painterResource(item.drawableRes)
        } else {
            null
        }
        Surface(
            onClick = { onOpenItem(item) },
            color = AmoledBlack,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("gallery_card_${item.id}"),
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp)),
                ) {
                    AsyncImage(
                        model = item.contentUri ?: item.drawableRes,
                        contentDescription = item.title,
                        placeholder = previewPainter,
                        error = previewPainter,
                        colorFilter = crtTint,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "[VER]",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.bright,
                    )
                }
            }
        }
    }
}

@Composable
private fun InvGearContent(
    state: PipUiState,
    onToggleTorch: () -> Unit,
    onActivateScreenTorch: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onOpenDisplaySettings: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onMediaVolumeChange: (Float) -> Unit,
    onToggleStopwatch: () -> Unit,
    onResetStopwatch: () -> Unit,
    onOpenDialer: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHomeLauncherSettings: () -> Unit,
    onToggleNightMode: () -> Unit,
    onToggleAmoledSleepGuard: () -> Unit,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary

    PipPanelBox(highlighted = true) {
        Text("BARRA DE AJUSTES RÁPIDOS DEL SISTEMA", style = MaterialTheme.typography.titleSmall, color = primary)
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedButton(
                onClick = onOpenWifiSettings,
                border = BorderStroke(1.dp, primary),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_quick_wifi"),
            ) {
                Icon(Icons.Filled.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(state.wifiStatusLabel, style = MaterialTheme.typography.labelSmall)
            }

            OutlinedButton(
                onClick = onOpenBluetoothSettings,
                border = BorderStroke(1.dp, primary),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_quick_bluetooth"),
            ) {
                Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("BLUETOOTH", style = MaterialTheme.typography.labelSmall)
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Button(
                onClick = onToggleNightMode,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.settings.nightModeEnabled) primary else palette.soft,
                    contentColor = if (state.settings.nightModeEnabled) Color.Black else primary,
                ),
                border = BorderStroke(1.dp, primary),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_quick_night_mode"),
            ) {
                Icon(Icons.Filled.DarkMode, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (state.settings.nightModeEnabled) "NOCHE: ON" else "NOCHE: OFF",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                )
            }

            Button(
                onClick = onToggleAmoledSleepGuard,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.settings.amoledSleepGuardEnabled) primary else palette.soft,
                    contentColor = if (state.settings.amoledSleepGuardEnabled) Color.Black else primary,
                ),
                border = BorderStroke(1.dp, primary),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_quick_sleep_guard"),
            ) {
                Icon(Icons.Filled.BatterySaver, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (state.settings.amoledSleepGuardEnabled) "AHORRO: ON" else "SIEMPRE ON",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Filled.BrightnessHigh, contentDescription = "Brillo de pantalla", tint = primary, modifier = Modifier.size(18.dp))
            Slider(
                value = if (state.screenBrightness < 0f) 0.7f else state.screenBrightness,
                onValueChange = onBrightnessChange,
                valueRange = 0.08f..1.0f,
                colors = SliderDefaults.colors(
                    thumbColor = primary,
                    activeTrackColor = primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.outline,
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("slider_quick_brightness"),
            )
            IconButton(onClick = onOpenDisplaySettings) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Ajustes de pantalla", tint = primary, modifier = Modifier.size(16.dp))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Volumen multimedia", tint = primary, modifier = Modifier.size(18.dp))
            Slider(
                value = state.mediaVolume,
                onValueChange = onMediaVolumeChange,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = primary,
                    activeTrackColor = primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.outline,
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("slider_quick_volume"),
            )
            Text("${(state.mediaVolume * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = primary)
        }
    }

    PipPanelBox(highlighted = state.isHardwareTorchOn) {
        Text("MÓDULO LINTERNA TÁCTICA", style = MaterialTheme.typography.titleSmall, color = primary)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onToggleTorch,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.isHardwareTorchOn) primary else palette.soft,
                    contentColor = if (state.isHardwareTorchOn) Color.Black else primary,
                ),
                border = BorderStroke(1.dp, primary),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_gear_led_torch"),
            ) {
                Icon(Icons.Filled.FlashlightOn, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (state.isHardwareTorchOn) "LED: ON" else "LED: OFF", style = MaterialTheme.typography.labelSmall)
            }

            OutlinedButton(
                onClick = onActivateScreenTorch,
                border = BorderStroke(1.dp, primary),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_gear_screen_torch"),
            ) {
                Icon(Icons.Filled.WbIncandescent, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("PANTALLA", style = MaterialTheme.typography.labelSmall)
            }
        }
    }

    PipPanelBox {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Filled.Timer, contentDescription = null, tint = primary, modifier = Modifier.size(18.dp))
            Text("CRONÓMETRO DE PATRULLA", style = MaterialTheme.typography.titleSmall, color = primary)
        }
        Spacer(Modifier.height(6.dp))
        val totalTenths = state.stopwatchMillis / 100L
        val mins = (totalTenths / 600L)
        val secs = (totalTenths / 10L) % 60L
        val tenths = totalTenths % 10L
        Text(
            text = String.format(Locale.US, "%02d:%02d.%d", mins, secs, tenths),
            style = MaterialTheme.typography.displayLarge,
            color = primary,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onToggleStopwatch,
                colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_stopwatch_toggle"),
            ) {
                Text(if (state.stopwatchRunning) "PAUSAR" else "INICIAR", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onResetStopwatch,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_stopwatch_reset"),
            ) {
                Text("REINICIAR", style = MaterialTheme.typography.labelMedium)
            }
        }
    }

    PipPanelBox {
        Text("ACCESOS DIRECTOS & LAUNCHER", style = MaterialTheme.typography.titleSmall, color = primary)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = onOpenDialer,
                border = BorderStroke(1.dp, primary),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_open_dialer"),
            ) {
                Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("TELÉFONO", style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(
                onClick = onOpenSettings,
                border = BorderStroke(1.dp, primary),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_open_settings"),
            ) {
                Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("AJUSTES", style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(
                onClick = onOpenHomeLauncherSettings,
                border = BorderStroke(1.dp, primary),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_gear_home_launcher"),
            ) {
                Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("HOME", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
