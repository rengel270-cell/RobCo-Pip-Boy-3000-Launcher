package com.example.ui.screens

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.LocalAudioTrack
import com.example.data.MusicFolder
import com.example.data.MusicSortOrder
import com.example.data.PipUiState
import com.example.data.RadioStation
import com.example.ui.components.PipPanelBox
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.LocalPipPalette
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RadioScreen(
    state: PipUiState,
    onSelectStation: (RadioStation) -> Unit,
    onScanDeviceMusic: () -> Unit,
    onAddSafFolder: (Uri) -> Unit,
    onAddLocalTracks: (List<Uri>) -> Unit,
    onToggleFolder: (String) -> Unit,
    onSelectAllFolders: () -> Unit,
    onOpenFolderManager: () -> Unit,
    onCloseFolderManager: () -> Unit,
    onToggleHiddenFolder: (String) -> Unit,
    onShowAllFolders: () -> Unit,
    onHideAllFolders: () -> Unit,
    onSelectSortOrder: (MusicSortOrder) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onPlayLocalTrack: (LocalAudioTrack) -> Unit,
    onPreviousTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onSeekAudio: (Long) -> Unit,
    onTogglePlayback: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleManualCrossfade: () -> Unit,
    onToggleExponentialCrossfade: () -> Unit,
    onCrossfadeDurationChange: (Float) -> Unit,
    onPermissionsUpdated: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPipPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val activeStation = state.stations.firstOrNull { it.id == state.activeStationId } ?: state.stations.first()
    val activeTrack = state.localTracks.firstOrNull { it.id == state.activeLocalTrackId }

    val visibleFolders = remember(state.musicFolders, state.hiddenMusicFolders) {
        state.musicFolders.filter { it.path !in state.hiddenMusicFolders }
    }

    val totalNonHiddenCount = remember(state.localTracks, state.hiddenMusicFolders) {
        state.localTracks.count { it.folderPath !in state.hiddenMusicFolders }
    }

    val sortedQueueTracks = remember(
        state.localTracks,
        state.hiddenMusicFolders,
        state.selectedMusicFolders,
        state.musicSortOrder,
    ) {
        val base = state.localTracks.filter { track ->
            track.folderPath !in state.hiddenMusicFolders &&
                (state.selectedMusicFolders.isEmpty() || track.folderPath in state.selectedMusicFolders)
        }
        when (state.musicSortOrder) {
            MusicSortOrder.NEWEST -> base.sortedWith(
                compareByDescending<LocalAudioTrack> { it.dateModifiedMs }
                    .thenBy { it.title.lowercase(Locale.ROOT) },
            )
            MusicSortOrder.OLDEST -> base.sortedWith(
                compareBy<LocalAudioTrack> { it.dateModifiedMs }
                    .thenBy { it.title.lowercase(Locale.ROOT) },
            )
            MusicSortOrder.TITLE_AZ -> base.sortedBy {
                it.title.lowercase(Locale.ROOT)
            }
        }
    }

    val displayedTracks = remember(sortedQueueTracks, state.musicSearchQuery) {
        val q = state.musicSearchQuery.trim()
        if (q.isEmpty()) {
            sortedQueueTracks
        } else {
            sortedQueueTracks.filter { track ->
                track.title.contains(q, ignoreCase = true) ||
                    track.artist.contains(q, ignoreCase = true) ||
                    track.folderName.contains(q, ignoreCase = true)
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onPermissionsUpdated()
        if (granted) onScanDeviceMusic()
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        treeUri?.let(onAddSafFolder)
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) onAddLocalTracks(uris)
    }

    val phase: Float = if (state.areAnimationsActive && state.isRadioPlaying) {
        val waveTransition = rememberInfiniteTransition(label = "radio_wave")
        waveTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "radio_phase",
        ).value
    } else {
        0f
    }

    var isDraggingSeek by remember(state.activeLocalTrackId) { mutableStateOf(false) }
    var dragSeekMs by remember(state.activeLocalTrackId) { mutableLongStateOf(0L) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 12.dp),
    ) {
        // 1. Player Console + Oscilloscope + Smooth Seek + Transport
        item(key = "player_console") {
            PipPanelBox(highlighted = state.isRadioPlaying) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = if (state.isLocalAudioMode) Icons.Filled.MusicNote else Icons.Filled.Radio,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (state.isLocalAudioMode && activeTrack != null) {
                                activeTrack.title.uppercase()
                            } else {
                                activeStation.name.uppercase()
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (state.isLocalAudioMode && activeTrack != null) {
                            "${activeTrack.extension} · ${activeTrack.sizeLabel}"
                        } else {
                            activeStation.freq
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.bright,
                    )
                }

                if (state.isLocalAudioMode && activeTrack != null) {
                    val deckLabel = if (state.isCrossfading && state.incomingDeckLabel != null) {
                        "${state.incomingDeckLabel} → ${state.activeDeckLabel} (CROSSFADE)"
                    } else {
                        state.activeDeckLabel
                    }
                    Text(
                        text = "$deckLabel · ${activeTrack.artist} · ${activeTrack.folderName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mid,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Oscilloscope + Phosphor Equalizer Bars
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp)),
                ) {
                    val eqCount = 16
                    val barSpacing = 4.dp.toPx()
                    val barWidth = ((size.width - barSpacing * (eqCount + 1)) / eqCount).coerceAtLeast(4f)
                    for (i in 0 until eqCount) {
                        val norm = if (state.isRadioPlaying) {
                            (0.22f + 0.76f * abs(sin(phase * 1.4f + i * 0.65f))).coerceIn(0.12f, 1f) *
                                (0.35f + 0.65f * state.radioVolume)
                        } else {
                            0.08f
                        }
                        val bh = size.height * 0.8f * norm
                        val bx = barSpacing + i * (barWidth + barSpacing)
                        drawRoundRect(
                            color = primary.copy(alpha = 0.34f),
                            topLeft = Offset(bx, size.height - bh),
                            size = Size(barWidth, bh),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                        )
                    }

                    val midY = size.height / 2f
                    drawLine(primary.copy(alpha = 0.25f), Offset(0f, midY), Offset(size.width, midY), 1f)

                    val path = Path()
                    val samples = 110
                    val activeAmp = if (state.isRadioPlaying) (size.height * 0.34f * (0.4f + 0.6f * state.radioVolume)) else 2.dp.toPx()
                    val freqMultiplier = 2.5f + activeStation.mode * 1.15f
                    for (i in 0..samples) {
                        val xn = i.toFloat() / samples
                        val env = sin(xn * Math.PI).toFloat()
                        val carrier = sin(xn * freqMultiplier * 2f * Math.PI.toFloat() + phase)
                        val harmonic = 0.45f * sin(xn * (freqMultiplier * 2.2f) * 2f * Math.PI.toFloat() - phase * 1.7f)
                        val y = midY + (carrier + harmonic) * 0.7f * activeAmp * env
                        val x = xn * size.width
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, color = primary, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                }

                // Interactive Seek Progress Bar with 210ms micro-crossfade on seek
                if (state.isLocalAudioMode && activeTrack != null) {
                    Spacer(Modifier.height(6.dp))
                    val durMs = state.audioDurationMs.coerceAtLeast(1L)
                    val shownPosMs = if (isDraggingSeek) {
                        dragSeekMs.coerceIn(0L, durMs)
                    } else {
                        state.audioPositionMs.coerceIn(0L, durMs)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(formatAudioTime(shownPosMs), style = MaterialTheme.typography.labelSmall, color = primary)
                        Text(formatAudioTime(state.audioDurationMs), style = MaterialTheme.typography.labelSmall, color = palette.mid)
                    }
                    Slider(
                        value = shownPosMs.toFloat(),
                        onValueChange = {
                            isDraggingSeek = true
                            dragSeekMs = it.toLong()
                        },
                        onValueChangeFinished = {
                            val target = dragSeekMs
                            isDraggingSeek = false
                            onSeekAudio(target)
                        },
                        valueRange = 0f..durMs.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = primary,
                            activeTrackColor = primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("slider_audio_progress"),
                    )
                } else {
                    Spacer(Modifier.height(10.dp))
                }

                // Transport controls: Previous | Play/Pause | Next
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = onPreviousTrack,
                        color = palette.soft,
                        contentColor = primary,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_audio_prev"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.SkipPrevious, contentDescription = "Pista anterior", modifier = Modifier.size(22.dp))
                        }
                    }

                    Button(
                        onClick = onTogglePlayback,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primary,
                            contentColor = Color.Black,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_radio_play_pause"),
                    ) {
                        Icon(
                            imageVector = if (state.isRadioPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (state.isRadioPlaying) "PAUSAR" else "REPRODUCIR",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    Surface(
                        onClick = onNextTrack,
                        color = palette.soft,
                        contentColor = primary,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_audio_next"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.SkipNext, contentDescription = "Siguiente pista", modifier = Modifier.size(22.dp))
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Volumen", tint = primary, modifier = Modifier.size(18.dp))
                    Slider(
                        value = state.radioVolume,
                        onValueChange = onVolumeChange,
                        colors = SliderDefaults.colors(
                            thumbColor = primary,
                            activeTrackColor = primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("slider_radio_volume"),
                    )
                    Text("${(state.radioVolume * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = primary)
                }
            }
        }

        // 2. DJ Dual-Deck Crossfade Console & Curve Visualizer
        item(key = "dj_crossfade") {
            PipPanelBox(highlighted = state.isCrossfading) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "FUNDIDOR DJ · DECK A / B",
                            style = MaterialTheme.typography.titleSmall,
                            color = primary,
                        )
                    }
                    Text(
                        text = when {
                            state.isCrossfading -> "MEZCLA ${(state.crossfadeProgress * 100).toInt()}%"
                            state.preloadedNextTrackTitle != null -> "PRECARGA OK"
                            else -> state.activeDeckLabel
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.isCrossfading) palette.bright else palette.mid,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Spacer(Modifier.height(8.dp))

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                        .testTag("canvas_crossfade_curves"),
                ) {
                    val padX = 10.dp.toPx()
                    val padY = 10.dp.toPx()
                    val w = (size.width - padX * 2f).coerceAtLeast(1f)
                    val h = (size.height - padY * 2f).coerceAtLeast(1f)

                    drawRect(color = AmoledBlack)

                    val gridColor = primary.copy(alpha = 0.22f)
                    drawLine(gridColor, Offset(padX, padY + h * 0.5f), Offset(padX + w, padY + h * 0.5f), 1f)
                    drawLine(gridColor, Offset(padX + w * 0.5f, padY), Offset(padX + w * 0.5f, padY + h), 1f)

                    val outPath = Path()
                    val inPath = Path()
                    val steps = 64
                    val isExp = state.settings.exponentialCrossfade

                    for (i in 0..steps) {
                        val t = i.toFloat() / steps
                        val outGain = if (isExp) cos(t * PI * 0.5).toFloat() else (1f - t)
                        val inGain = if (isExp) sin(t * PI * 0.5).toFloat() else t
                        val x = padX + t * w
                        val yOut = padY + (1f - outGain) * h
                        val yIn = padY + (1f - inGain) * h
                        if (i == 0) {
                            outPath.moveTo(x, yOut)
                            inPath.moveTo(x, yIn)
                        } else {
                            outPath.lineTo(x, yOut)
                            inPath.lineTo(x, yIn)
                        }
                    }

                    drawPath(
                        path = outPath,
                        color = primary.copy(alpha = if (state.isCrossfading) 0.75f else 0.50f),
                        style = Stroke(
                            width = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f),
                        ),
                    )
                    drawPath(
                        path = inPath,
                        color = primary,
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
                    )

                    if (state.isCrossfading) {
                        val prog = state.crossfadeProgress.coerceIn(0f, 1f)
                        val cursorX = padX + prog * w
                        val outY = padY + (1f - state.outgoingDeckGain.coerceIn(0f, 1f)) * h
                        val inY = padY + (1f - state.incomingDeckGain.coerceIn(0f, 1f)) * h

                        drawRect(
                            color = primary.copy(alpha = 0.08f),
                            topLeft = Offset(padX, padY),
                            size = Size((cursorX - padX).coerceAtLeast(0f), h),
                        )
                        drawLine(
                            color = palette.bright,
                            start = Offset(cursorX, padY),
                            end = Offset(cursorX, padY + h),
                            strokeWidth = 1.8.dp.toPx(),
                        )
                        drawCircle(color = palette.bright, radius = 5.dp.toPx(), center = Offset(cursorX, outY))
                        drawCircle(color = primary, radius = 6.dp.toPx(), center = Offset(cursorX, inY))
                        drawCircle(color = AmoledBlack, radius = 2.5.dp.toPx(), center = Offset(cursorX, inY))
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val outPct = if (state.isCrossfading) (state.outgoingDeckGain * 100).toInt() else 100
                    val inPct = if (state.isCrossfading) (state.incomingDeckGain * 100).toInt() else 0
                    Text("SALIENTE ↘ $outPct%", style = MaterialTheme.typography.labelSmall, color = palette.mid)
                    Text(if (state.settings.exponentialCrossfade) "COS/SIN" else "LINEAL", style = MaterialTheme.typography.labelSmall, color = palette.bright)
                    Text("ENTRANTE ↗ $inPct%", style = MaterialTheme.typography.labelSmall, color = primary)
                }

                state.preloadedNextTrackTitle?.let { preloadedTitle ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "SIGUIENTE EN DECK LIBRE: ${preloadedTitle.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.bright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("DURACIÓN DE MEZCLA", style = MaterialTheme.typography.labelSmall, color = primary)
                    Text(
                        text = String.format(Locale.US, "%.1fs", state.settings.crossfadeDurationSec),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.bright,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Slider(
                    value = state.settings.crossfadeDurationSec,
                    onValueChange = onCrossfadeDurationChange,
                    valueRange = 0.5f..10.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = primary,
                        activeTrackColor = primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.outline,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("slider_crossfade_duration"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val presets = listOf(
                        Triple("CORTA (2s)", 2.0f, "chip_crossfade_short"),
                        Triple("MEDIA (5s)", 5.0f, "chip_crossfade_medium"),
                        Triple("LARGA (10s)", 10.0f, "chip_crossfade_long"),
                    )
                    presets.forEach { (label, secs, tag) ->
                        val selected = abs(state.settings.crossfadeDurationSec - secs) < 0.15f
                        Surface(
                            onClick = { onCrossfadeDurationChange(secs) },
                            color = if (selected) primary else AmoledBlack,
                            contentColor = if (selected) Color.Black else primary,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (selected) primary else MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag(tag),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                CrossfadeToggleRow(
                    label = "MEZCLA EN CAMBIO MANUAL: ${if (state.settings.crossfadeOnManualChange) "ON" else "OFF"}",
                    checked = state.settings.crossfadeOnManualChange,
                    onToggle = onToggleManualCrossfade,
                    testTag = "switch_manual_crossfade",
                )
                CrossfadeToggleRow(
                    label = "VOLUMEN EXPONENCIAL: ${if (state.settings.exponentialCrossfade) "ON" else "OFF"}",
                    checked = state.settings.exponentialCrossfade,
                    onToggle = onToggleExponentialCrossfade,
                    testTag = "switch_exponential_crossfade",
                )
            }
        }

        // 3. Music Library, Unlimited Background Scan, Folder Manager, Sort & Search
        item(key = "library_controls") {
            PipPanelBox {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("BIBLIOTECA Y CARPETAS", style = MaterialTheme.typography.titleSmall, color = primary)
                    Text(
                        text = "$totalNonHiddenCount / ${state.localTracks.size} PISTAS",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.bright,
                    )
                }
                Spacer(Modifier.height(6.dp))

                if (state.isScanningMusic) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(AmoledBlack, RoundedCornerShape(6.dp))
                            .border(1.dp, primary, RoundedCornerShape(6.dp))
                            .padding(8.dp),
                    ) {
                        Text(
                            text = state.musicScanStatusLabel.ifBlank {
                                "ESCANEANDO SECTOR... ${state.musicScanProgressCount} PISTAS ENCONTRADAS"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.bright,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            color = primary,
                            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .testTag("progress_music_scan"),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }

                if (!state.hasMediaAudioPermission) {
                    Button(
                        onClick = {
                            val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                Manifest.permission.READ_MEDIA_AUDIO
                            } else {
                                Manifest.permission.READ_EXTERNAL_STORAGE
                            }
                            audioPermissionLauncher.launch(perm)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("btn_grant_audio_permission"),
                    ) {
                        Icon(Icons.Filled.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "LEER CARPETAS DE MÚSICA DEL TELÉFONO",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                }

                // Action Row: ESCANEAR | CARPETA | PISTAS (adjusted horizontal padding + maxLines = 1 so text never wraps)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            if (state.hasMediaAudioPermission) {
                                onScanDeviceMusic()
                            } else {
                                val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    Manifest.permission.READ_MEDIA_AUDIO
                                } else {
                                    Manifest.permission.READ_EXTERNAL_STORAGE
                                }
                                audioPermissionLauncher.launch(perm)
                            }
                        },
                        enabled = !state.isScanningMusic,
                        border = BorderStroke(1.dp, primary),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1.15f)
                            .height(48.dp)
                            .testTag("btn_scan_device_music"),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "ESCANEAR",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                        )
                    }

                    OutlinedButton(
                        onClick = { folderPickerLauncher.launch(null) },
                        border = BorderStroke(1.dp, primary),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_pick_music_folder"),
                    ) {
                        Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "CARPETA",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                        )
                    }

                    OutlinedButton(
                        onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(0.95f)
                            .height(48.dp)
                            .testTag("btn_pick_local_audio"),
                    ) {
                        Icon(Icons.Filled.AudioFile, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "PISTAS",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                        )
                    }
                }

                if (state.musicFolders.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = onOpenFolderManager,
                        border = BorderStroke(1.dp, primary),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("btn_manage_folders"),
                    ) {
                        Icon(Icons.Filled.FolderCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        val hiddenCount = state.musicFolders.count { it.path in state.hiddenMusicFolders }
                        Text(
                            text = if (hiddenCount > 0) {
                                "GESTIONAR CARPETAS (${visibleFolders.size}/${state.musicFolders.size} · $hiddenCount OCULTAS)"
                            } else {
                                "GESTIONAR CARPETAS (${state.musicFolders.size})"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (visibleFolders.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("CARPETAS VISIBLES EN COLA:", style = MaterialTheme.typography.labelSmall, color = palette.mid)
                    Spacer(Modifier.height(4.dp))
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                    ) {
                        item(key = "all_folders") {
                            val allSelected = state.selectedMusicFolders.isEmpty()
                            Surface(
                                onClick = onSelectAllFolders,
                                color = if (allSelected) primary else palette.soft,
                                contentColor = if (allSelected) Color.Black else primary,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, primary),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("chip_folder_all"),
                            ) {
                                Text(
                                    text = "TODAS ($totalNonHiddenCount)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                )
                            }
                        }
                        items(visibleFolders, key = { it.path }) { folder ->
                            val selected = folder.path in state.selectedMusicFolders
                            Surface(
                                onClick = { onToggleFolder(folder.path) },
                                color = if (selected) primary else palette.soft,
                                contentColor = if (selected) Color.Black else primary,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, if (selected) primary else MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("chip_folder_${folder.name.lowercase()}"),
                            ) {
                                Text(
                                    text = "${folder.name} (${folder.trackCount})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }

                // Quick Sort Selector + Compact Search Bar
                if (state.localTracks.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("ORDENAR COLA Y REPRODUCCIÓN:", style = MaterialTheme.typography.labelSmall, color = palette.mid)
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MusicSortOrder.entries.forEach { order ->
                            val selected = state.musicSortOrder == order
                            Surface(
                                onClick = { onSelectSortOrder(order) },
                                color = if (selected) primary else AmoledBlack,
                                contentColor = if (selected) Color.Black else primary,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, if (selected) primary else MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("chip_sort_${order.name.lowercase()}"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = order.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = state.musicSearchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = "BUSCAR POR TÍTULO O ARTISTA...",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.mid,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = "Buscar música", tint = primary, modifier = Modifier.size(18.dp))
                        },
                        trailingIcon = {
                            if (state.musicSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Limpiar búsqueda", tint = primary, modifier = Modifier.size(18.dp))
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedTextColor = primary,
                            unfocusedTextColor = primary,
                            cursorColor = primary,
                            focusedContainerColor = AmoledBlack,
                            unfocusedContainerColor = AmoledBlack,
                        ),
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_music_search"),
                    )
                }
            }
        }

        // 4. Virtualized Queue List (LazyColumn items keyed by uriString for 800+ songs at smooth 60/120 FPS)
        if (displayedTracks.isNotEmpty()) {
            item(key = "queue_header") {
                Text(
                    text = "PISTAS EN COLA (${displayedTracks.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = primary,
                )
            }
            items(
                items = displayedTracks,
                key = { it.uriString },
            ) { track ->
                val selected = state.isLocalAudioMode && track.id == state.activeLocalTrackId
                Surface(
                    onClick = { onPlayLocalTrack(track) },
                    color = if (selected) palette.soft else AmoledBlack,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (selected) primary else MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = (if (selected) "▶ " else "♪ ") + track.title.uppercase(),
                                style = MaterialTheme.typography.titleSmall,
                                color = primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${track.artist} · ${track.folderName} · ${track.extension}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.mid,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (track.durationMs > 0L) formatAudioTime(track.durationMs) else track.sizeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.bright,
                        )
                    }
                }
            }
        } else if (state.localTracks.isNotEmpty()) {
            item(key = "empty_filter_notice") {
                PipPanelBox {
                    Text(
                        text = if (state.musicSearchQuery.isNotBlank()) {
                            "SIN COINCIDENCIAS PARA \"${state.musicSearchQuery.uppercase()}\""
                        } else {
                            "CARPETAS FILTRADAS: ACTIVA UNA CARPETA EN \"GESTIONAR CARPETAS\"."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mid,
                    )
                }
            }
        }

        // 5. Synthesized Fallout Stations
        item(key = "stations_header") {
            Text("ESTACIONES SINTETIZADAS", style = MaterialTheme.typography.titleSmall, color = primary)
        }
        items(
            items = state.stations,
            key = { it.id },
        ) { station ->
            val selected = !state.isLocalAudioMode && station.id == state.activeStationId
            Surface(
                onClick = { onSelectStation(station) },
                color = if (selected) palette.soft else AmoledBlack,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (selected) primary else MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("radio_station_${station.id}"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = (if (selected) "▶ " else "") + station.name.uppercase(),
                            style = MaterialTheme.typography.titleSmall,
                            color = primary,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        )
                        Text(
                            text = station.genre,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.mid,
                        )
                    }
                    Text(
                        text = station.freq,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.bright,
                    )
                }
            }
        }
    }

    if (state.isFolderManagerOpen) {
        PipFolderManagerDialog(
            folders = state.musicFolders,
            hiddenFolders = state.hiddenMusicFolders,
            totalVisibleCount = totalNonHiddenCount,
            onToggleFolderVisibility = onToggleHiddenFolder,
            onShowAll = onShowAllFolders,
            onHideAll = onHideAllFolders,
            onDismiss = onCloseFolderManager,
        )
    }
}

@Composable
private fun PipFolderManagerDialog(
    folders: List<MusicFolder>,
    hiddenFolders: Set<String>,
    totalVisibleCount: Int,
    onToggleFolderVisibility: (String) -> Unit,
    onShowAll: () -> Unit,
    onHideAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    val palette = LocalPipPalette.current

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = AmoledBlack,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.5.dp, primary),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dialog_folder_manager"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "GESTIONAR CARPETAS DE MÚSICA",
                        style = MaterialTheme.typography.titleSmall,
                        color = primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "$totalVisibleCount PISTAS",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.bright,
                    )
                }
                Text(
                    text = "Marca solo las carpetas que quieres ver y reproducir (oculta WhatsApp, tonos o grabaciones).",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mid,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onShowAll,
                        border = BorderStroke(1.dp, primary),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = primary),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_folders_show_all"),
                    ) {
                        Text("TODAS ON", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = onHideAll,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.mid),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_folders_hide_all"),
                    ) {
                        Text("OCULTAR TODAS", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                        .padding(vertical = 4.dp),
                ) {
                    items(folders, key = { it.path }) { folder ->
                        val visible = folder.path !in hiddenFolders
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { onToggleFolderVisibility(folder.path) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = visible,
                                onCheckedChange = { onToggleFolderVisibility(folder.path) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = primary,
                                    uncheckedColor = MaterialTheme.colorScheme.outline,
                                    checkmarkColor = Color.Black,
                                ),
                            )
                            Spacer(Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (visible) primary else palette.mid,
                                    fontWeight = if (visible) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = folder.path,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.mid.copy(alpha = 0.7f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "(${folder.trackCount})",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (visible) palette.bright else palette.mid,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.Black),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("btn_folders_done"),
                ) {
                    Text("LISTO", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun formatAudioTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

@Composable
private fun CrossfadeToggleRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    testTag: String,
) {
    val primary = MaterialTheme.colorScheme.primary
    val palette = LocalPipPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (checked) primary else palette.mid,
            fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = primary,
                uncheckedThumbColor = primary,
                uncheckedTrackColor = AmoledBlack,
                uncheckedBorderColor = MaterialTheme.colorScheme.outline,
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}
