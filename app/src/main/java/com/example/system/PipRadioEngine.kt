package com.example.system

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import android.os.SystemClock
import com.example.data.RadioStation
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class DeckSlot(val label: String) {
    A("DECK A"),
    B("DECK B"),
}

data class CrossfadeEngineStatus(
    val activeDeckLabel: String = DeckSlot.A.label,
    val incomingDeckLabel: String? = null,
    val isCrossfading: Boolean = false,
    val progress: Float = 0f,
    val outgoingGain: Float = 1f,
    val incomingGain: Float = 0f,
    val preloadedTrackId: String? = null,
)

class PipRadioEngine(private val scope: CoroutineScope) {

    private class DeckUnit(val slot: DeckSlot) {
        var player: MediaPlayer? = null
        var trackId: String? = null
        var uriString: String? = null
        var durationMs: Long = 0L
        var prepared: Boolean = false
        var gain: Float = 0f
        var completionNotified: Boolean = false
    }

    private var playJob: Job? = null
    private var audioTrack: AudioTrack? = null

    private val deckA = DeckUnit(DeckSlot.A)
    private val deckB = DeckUnit(DeckSlot.B)
    private var activeSlot: DeckSlot = DeckSlot.A

    private var transitionJob: Job? = null
    private var microFadeJob: Job? = null
    private var seekFadeJob: Job? = null
    private var preloadJob: Job? = null
    private val transitionSeq = AtomicLong(0L)
    private val preloadSeq = AtomicLong(0L)
    private val seekSeq = AtomicLong(0L)

    @Volatile
    private var currentStation: RadioStation? = null

    @Volatile
    private var masterVolume: Float = 0.65f

    private val _mixStatus = MutableStateFlow(CrossfadeEngineStatus())
    val mixStatus: StateFlow<CrossfadeEngineStatus> = _mixStatus.asStateFlow()

    private fun activeDeck(): DeckUnit = if (activeSlot == DeckSlot.A) deckA else deckB
    private fun standbyDeck(): DeckUnit = if (activeSlot == DeckSlot.A) deckB else deckA

    fun setVolume(value: Float) {
        masterVolume = value.coerceIn(0f, 1f)
        runCatching { audioTrack?.setVolume(masterVolume) }
        applyDeckVolumes()
    }

    private fun applyDeckVolumes() {
        applySingleDeckVolume(deckA)
        applySingleDeckVolume(deckB)
    }

    private fun applySingleDeckVolume(deck: DeckUnit) {
        val v = (masterVolume * deck.gain).coerceIn(0f, 1f)
        runCatching { deck.player?.setVolume(v, v) }
    }

    fun start(station: RadioStation, initialVolume: Float) {
        stopLocalMedia()
        currentStation = station
        masterVolume = initialVolume.coerceIn(0f, 1f)
        if (playJob?.isActive == true) {
            setVolume(masterVolume)
            return
        }

        playJob = scope.launch(Dispatchers.Default) {
            val sampleRate = 22050
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(2048)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            audioTrack = track
            track.setVolume(masterVolume)
            track.play()

            val buffer = ShortArray(1024)
            var sampleIndex = 0L
            val arpeggioNotes = floatArrayOf(1f, 1.25f, 1.5f, 1.875f, 1.5f, 1.25f)
            val desertNotes = floatArrayOf(1f, 1.189f, 1.498f, 1.335f)
            val vaultNotes = floatArrayOf(1f, 1.122f, 1.335f, 1.498f, 1.682f)

            try {
                while (isActive) {
                    val st = currentStation ?: station
                    for (i in buffer.indices) {
                        val t = sampleIndex.toDouble() / sampleRate.toDouble()
                        val crackle = (Random.nextDouble() * 2.0 - 1.0) * 0.035

                        val wave = when (st.mode) {
                            0 -> {
                                val step = ((t * 3.2).toInt()) % arpeggioNotes.size
                                val freq = st.baseHz * arpeggioNotes[step]
                                val env = 1.0 - ((t * 3.2) % 1.0) * 0.55
                                val lead = sin(2.0 * PI * freq * t) * 0.28 * env
                                val sub = sin(2.0 * PI * (st.baseHz * 0.5) * t) * 0.14
                                lead + sub + crackle
                            }
                            1 -> {
                                val step = ((t * 1.1).toInt()) % desertNotes.size
                                val freq = st.baseHz * desertNotes[step]
                                val trem = 0.65 + 0.35 * sin(2.0 * PI * 4.5 * t)
                                val pad = sin(2.0 * PI * freq * t) * 0.24 * trem +
                                    sin(2.0 * PI * (freq * 1.5) * t) * 0.12
                                pad + crackle * 1.3
                            }
                            2 -> {
                                val step = ((t * 2.0).toInt()) % vaultNotes.size
                                val freq = st.baseHz * vaultNotes[step]
                                val env = 1.0 - ((t * 2.0) % 1.0) * 0.4
                                sin(2.0 * PI * freq * t) * 0.26 * env +
                                    sin(2.0 * PI * (freq * 2.0) * t) * 0.06 * env +
                                    crackle * 0.6
                            }
                            3 -> {
                                val beat = (t * 2.5) % 4.0
                                val gate = if (beat < 0.22 || (beat in 0.45..0.95) || (beat in 1.2..1.42)) 1.0 else 0.0
                                val ping = sin(2.0 * PI * st.baseHz * t) * 0.28 * gate
                                val hum = sin(2.0 * PI * 60.0 * t) * 0.06
                                ping + hum + crackle * 0.9
                            }
                            else -> {
                                val carrier = sin(2.0 * PI * st.baseHz * t) * 0.16 +
                                    sin(2.0 * PI * (st.baseHz * 1.015) * t) * 0.12
                                val geiger = if (Random.nextInt(900) == 0) 0.55 else 0.0
                                carrier + crackle * 2.2 + geiger
                            }
                        }

                        val clamped = (wave * Short.MAX_VALUE * 0.7).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        buffer[i] = clamped.toShort()
                        sampleIndex++
                    }
                    track.write(buffer, 0, buffer.size)
                }
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
                if (audioTrack === track) {
                    audioTrack = null
                }
            }
        }
    }

    fun hasPreloadedTrack(trackId: String): Boolean {
        val sb = standbyDeck()
        return sb.trackId == trackId && sb.prepared && sb.player != null
    }

    fun isDeckPlaying(): Boolean {
        val p = activeDeck().player ?: return false
        return runCatching { p.isPlaying }.getOrDefault(false)
    }

    fun preloadNextTrack(
        context: Context,
        trackId: String,
        uriString: String,
        onPrepared: (Long) -> Unit = {},
    ) {
        if (transitionJob?.isActive == true) return
        val sb = standbyDeck()
        if (sb.trackId == trackId && sb.prepared && sb.player != null) return

        preloadJob?.cancel()
        val myPreloadSeq = preloadSeq.incrementAndGet()

        preloadJob = scope.launch {
            val created = prepareMediaPlayerAsync(context, uriString)
            if (created == null || preloadSeq.get() != myPreloadSeq || transitionJob?.isActive == true) {
                runCatching { created?.release() }
                return@launch
            }
            val currentSb = standbyDeck()
            if (currentSb.slot == activeSlot) {
                runCatching { created.release() }
                return@launch
            }
            releaseDeck(currentSb)
            val dur = runCatching { created.duration.toLong().coerceAtLeast(0L) }.getOrDefault(0L)
            currentSb.player = created
            currentSb.trackId = trackId
            currentSb.uriString = uriString
            currentSb.durationMs = dur
            currentSb.prepared = true
            currentSb.gain = 0f
            currentSb.completionNotified = false
            applySingleDeckVolume(currentSb)
            emitMixStatus(preloadedId = trackId)
            onPrepared(dur)
        }
    }

    fun playLocalAudio(
        context: Context,
        trackId: String,
        uriString: String,
        initialVolume: Float,
        crossfadeDurationMs: Long,
        enableCrossfade: Boolean,
        exponentialCurve: Boolean,
        onPreparedDuration: (Long) -> Unit = {},
        onMixResult: (Boolean) -> Unit = {},
        onNaturalCompletion: () -> Unit,
    ) {
        stopSynth()
        masterVolume = initialVolume.coerceIn(0f, 1f)
        val seq = transitionSeq.incrementAndGet()
        preloadSeq.incrementAndGet()
        seekSeq.incrementAndGet()
        preloadJob?.cancel()
        seekFadeJob?.cancel()
        microFadeJob?.cancel()
        transitionJob?.cancel()

        transitionJob = scope.launch {
            // Check existing audible decks for crossfade or rapid-skip continuity
            val aPlaying = isUnitPlaying(deckA)
            val bPlaying = isUnitPlaying(deckB)

            val canCrossfade = enableCrossfade && crossfadeDurationMs >= 250L && (aPlaying || bPlaying)

            if (canCrossfade) {
                // Rapid-skip protection: keep whichever playing deck currently has stronger presence
                val outgoing: DeckUnit
                val incoming: DeckUnit
                when {
                    aPlaying && bPlaying -> {
                        if (deckA.gain >= deckB.gain) {
                            outgoing = deckA
                            incoming = deckB
                        } else {
                            outgoing = deckB
                            incoming = deckA
                        }
                    }
                    aPlaying -> {
                        outgoing = deckA
                        incoming = deckB
                    }
                    else -> {
                        outgoing = deckB
                        incoming = deckA
                    }
                }
                activeSlot = outgoing.slot

                val reusedPreload = incoming.trackId == trackId && incoming.prepared && incoming.player != null
                val incomingPlayer: MediaPlayer = if (reusedPreload) {
                    incoming.player!!
                } else {
                    releaseDeck(incoming)
                    val newlyPrepared = prepareMediaPlayerAsync(context, uriString)
                    if (newlyPrepared == null || transitionSeq.get() != seq) {
                        runCatching { newlyPrepared?.release() }
                        if (transitionSeq.get() == seq) onMixResult(false)
                        return@launch
                    }
                    newlyPrepared
                }

                if (transitionSeq.get() != seq) {
                    if (!reusedPreload) runCatching { incomingPlayer.release() }
                    return@launch
                }

                val dur = runCatching { incomingPlayer.duration.toLong().coerceAtLeast(0L) }.getOrDefault(0L)
                incoming.player = incomingPlayer
                incoming.trackId = trackId
                incoming.uriString = uriString
                incoming.durationMs = dur
                incoming.prepared = true
                incoming.gain = 0f
                incoming.completionNotified = false
                applySingleDeckVolume(incoming)

                attachDeckCompletionListener(incoming) {
                    if (activeSlot == incoming.slot && !incoming.completionNotified) {
                        incoming.completionNotified = true
                        onNaturalCompletion()
                    }
                }
                attachDeckCompletionListener(outgoing) {
                    // Outgoing finished naturally before crossfade ended; silence & release cleanly
                    if (activeSlot != outgoing.slot) {
                        releaseDeck(outgoing)
                    }
                }

                val startSuccess = runCatching {
                    incomingPlayer.start()
                    true
                }.getOrDefault(false)

                if (!startSuccess) {
                    releaseDeck(incoming)
                    onMixResult(false)
                    return@launch
                }

                // Incoming deck becomes the foreground active deck immediately for UI/seek/progress
                activeSlot = incoming.slot
                onPreparedDuration(dur)
                onMixResult(true)

                val startOutgoingGain = outgoing.gain.coerceIn(0.05f, 1f)
                val safeFadeMs = crossfadeDurationMs.coerceIn(300L, 10_000L)
                val startElapsed = SystemClock.elapsedRealtime()

                try {
                    while (isActive && transitionSeq.get() == seq) {
                        val elapsed = SystemClock.elapsedRealtime() - startElapsed
                        val t = (elapsed.toFloat() / safeFadeMs.toFloat()).coerceIn(0f, 1f)

                        val (rawOut, rawIn) = computeCrossfadeGains(t, exponentialCurve)
                        val scaledOut = (rawOut * startOutgoingGain).coerceIn(0f, 1f)

                        outgoing.gain = scaledOut
                        incoming.gain = rawIn
                        applyDeckVolumes()

                        _mixStatus.value = CrossfadeEngineStatus(
                            activeDeckLabel = incoming.slot.label,
                            incomingDeckLabel = outgoing.slot.label,
                            isCrossfading = t < 1f,
                            progress = t,
                            outgoingGain = scaledOut,
                            incomingGain = rawIn,
                            preloadedTrackId = null,
                        )

                        if (t >= 1f) break
                        delay(25L) // 40 FPS precision only during active crossfade
                    }
                } finally {
                    if (transitionSeq.get() == seq) {
                        incoming.gain = 1f
                        outgoing.gain = 0f
                        applySingleDeckVolume(incoming)
                        // Free CPU/decoder/memory of finished outgoing deck immediately
                        releaseDeck(outgoing)
                        _mixStatus.value = CrossfadeEngineStatus(
                            activeDeckLabel = incoming.slot.label,
                            incomingDeckLabel = null,
                            isCrossfading = false,
                            progress = 0f,
                            outgoingGain = 1f,
                            incomingGain = 0f,
                            preloadedTrackId = null,
                        )
                    }
                }
            } else {
                // Direct start (no active track playing or manual crossfade disabled)
                val targetDeck = if (standbyDeck().trackId == trackId && standbyDeck().prepared && standbyDeck().player != null) {
                    val sb = standbyDeck()
                    releaseDeck(activeDeck())
                    activeSlot = sb.slot
                    sb
                } else {
                    releaseDeck(deckA)
                    releaseDeck(deckB)
                    activeSlot = DeckSlot.A
                    deckA
                }

                val player: MediaPlayer = if (targetDeck.prepared && targetDeck.player != null) {
                    targetDeck.player!!
                } else {
                    val newlyPrepared = prepareMediaPlayerAsync(context, uriString)
                    if (newlyPrepared == null || transitionSeq.get() != seq) {
                        runCatching { newlyPrepared?.release() }
                        if (transitionSeq.get() == seq) onMixResult(false)
                        return@launch
                    }
                    newlyPrepared
                }

                if (transitionSeq.get() != seq) {
                    runCatching { player.release() }
                    return@launch
                }

                val dur = runCatching { player.duration.toLong().coerceAtLeast(0L) }.getOrDefault(0L)
                targetDeck.player = player
                targetDeck.trackId = trackId
                targetDeck.uriString = uriString
                targetDeck.durationMs = dur
                targetDeck.prepared = true
                targetDeck.gain = 0f
                targetDeck.completionNotified = false
                applySingleDeckVolume(targetDeck)

                attachDeckCompletionListener(targetDeck) {
                    if (activeSlot == targetDeck.slot && !targetDeck.completionNotified) {
                        targetDeck.completionNotified = true
                        onNaturalCompletion()
                    }
                }

                val started = runCatching {
                    player.start()
                    true
                }.getOrDefault(false)

                if (!started) {
                    releaseDeck(targetDeck)
                    onMixResult(false)
                    return@launch
                }

                onPreparedDuration(dur)
                onMixResult(true)

                // Micro-fade in (240ms) to avoid abrupt click on start
                runMicroFade(
                    fromGain = 0f,
                    toGain = 1f,
                    durationMs = 240L,
                    deck = targetDeck,
                    seq = seq,
                )
                emitMixStatus()
            }
        }
    }

    fun pauseLocalAudioSmooth(onPaused: () -> Unit = {}) {
        val seq = transitionSeq.incrementAndGet()
        preloadSeq.incrementAndGet()
        seekSeq.incrementAndGet()
        preloadJob?.cancel()
        seekFadeJob?.cancel()
        transitionJob?.cancel()
        microFadeJob?.cancel()

        val primary = activeDeck()
        val secondary = standbyDeck()

        if (!isUnitPlaying(primary) && !isUnitPlaying(secondary)) {
            emitMixStatus()
            onPaused()
            return
        }

        microFadeJob = scope.launch {
            val startPrimary = primary.gain.coerceIn(0f, 1f)
            val startSecondary = secondary.gain.coerceIn(0f, 1f)
            val durationMs = 260L
            val startMs = SystemClock.elapsedRealtime()

            while (isActive && transitionSeq.get() == seq) {
                val t = ((SystemClock.elapsedRealtime() - startMs).toFloat() / durationMs).coerceIn(0f, 1f)
                val factor = cos(t * PI * 0.5).toFloat().coerceIn(0f, 1f)
                primary.gain = startPrimary * factor
                secondary.gain = startSecondary * factor
                applyDeckVolumes()
                if (t >= 1f) break
                delay(25L)
            }

            if (transitionSeq.get() == seq) {
                runCatching {
                    if (primary.player?.isPlaying == true) primary.player?.pause()
                }
                primary.gain = 1f
                if (secondary.player != null) {
                    // Clean up interrupted secondary deck so CPU/battery stay idle while paused
                    releaseDeck(secondary)
                }
                emitMixStatus()
                onPaused()
            }
        }
    }

    fun resumeLocalAudioSmooth(): Boolean {
        val primary = activeDeck()
        val mp = primary.player ?: return false
        if (!primary.prepared) return false

        val seq = transitionSeq.incrementAndGet()
        transitionJob?.cancel()
        microFadeJob?.cancel()

        primary.gain = 0f
        applySingleDeckVolume(primary)
        val started = runCatching {
            if (!mp.isPlaying) mp.start()
            true
        }.getOrDefault(false)
        if (!started) return false

        microFadeJob = scope.launch {
            runMicroFade(
                fromGain = 0f,
                toGain = 1f,
                durationMs = 280L,
                deck = primary,
                seq = seq,
            )
            emitMixStatus()
        }
        return true
    }

    fun seekToSmooth(positionMs: Long) {
        val primary = activeDeck()
        val mp = primary.player ?: return
        val dur = runCatching { mp.duration.coerceAtLeast(0) }.getOrDefault(0)
        val clamped = positionMs.toInt().coerceIn(0, dur)

        if (!isUnitPlaying(primary) || transitionJob?.isActive == true) {
            runCatching { mp.seekTo(clamped) }
            return
        }

        val mySeekSeq = seekSeq.incrementAndGet()
        seekFadeJob?.cancel()
        seekFadeJob = scope.launch {
            val startGain = primary.gain.coerceIn(0.1f, 1f)
            val downMs = 95L
            val downStart = SystemClock.elapsedRealtime()
            while (isActive && seekSeq.get() == mySeekSeq) {
                val t = ((SystemClock.elapsedRealtime() - downStart).toFloat() / downMs).coerceIn(0f, 1f)
                primary.gain = (startGain * cos(t * PI * 0.5).toFloat()).coerceIn(0f, 1f)
                applySingleDeckVolume(primary)
                if (t >= 1f) break
                delay(20L)
            }
            if (seekSeq.get() != mySeekSeq) return@launch

            runCatching { mp.seekTo(clamped) }

            val upMs = 115L
            val upStart = SystemClock.elapsedRealtime()
            while (isActive && seekSeq.get() == mySeekSeq) {
                val t = ((SystemClock.elapsedRealtime() - upStart).toFloat() / upMs).coerceIn(0f, 1f)
                primary.gain = sin(t * PI * 0.5).toFloat().coerceIn(0f, 1f)
                applySingleDeckVolume(primary)
                if (t >= 1f) break
                delay(20L)
            }
            if (seekSeq.get() == mySeekSeq) {
                primary.gain = 1f
                applySingleDeckVolume(primary)
            }
        }
    }

    fun getCurrentPositionMs(): Long {
        val primary = activeDeck()
        return runCatching { primary.player?.currentPosition?.toLong()?.coerceAtLeast(0L) ?: 0L }.getOrDefault(0L)
    }

    fun getDurationMs(): Long {
        val primary = activeDeck()
        return runCatching { primary.player?.duration?.toLong()?.coerceAtLeast(0L) ?: 0L }.getOrDefault(0L)
    }

    fun switchStation(station: RadioStation) {
        currentStation = station
    }

    private suspend fun runMicroFade(
        fromGain: Float,
        toGain: Float,
        durationMs: Long,
        deck: DeckUnit,
        seq: Long,
    ) {
        val startMs = SystemClock.elapsedRealtime()
        while (scope.isActive && transitionSeq.get() == seq) {
            val t = ((SystemClock.elapsedRealtime() - startMs).toFloat() / durationMs).coerceIn(0f, 1f)
            val smooth = sin(t * PI * 0.5).toFloat()
            deck.gain = (fromGain + (toGain - fromGain) * smooth).coerceIn(0f, 1f)
            applySingleDeckVolume(deck)
            if (t >= 1f) break
            delay(25L)
        }
        if (transitionSeq.get() == seq) {
            deck.gain = toGain
            applySingleDeckVolume(deck)
        }
    }

    private fun computeCrossfadeGains(t: Float, exponentialCurve: Boolean): Pair<Float, Float> {
        val clamped = t.coerceIn(0f, 1f)
        return if (exponentialCurve) {
            // Equal-power cos/sin curve keeps perceived loudness constant through the center (cos^2 + sin^2 = 1)
            val angle = clamped * (PI * 0.5)
            cos(angle).toFloat().coerceIn(0f, 1f) to sin(angle).toFloat().coerceIn(0f, 1f)
        } else {
            (1f - clamped).coerceIn(0f, 1f) to clamped.coerceIn(0f, 1f)
        }
    }

    private suspend fun prepareMediaPlayerAsync(context: Context, uriString: String): MediaPlayer? =
        withContext(Dispatchers.IO) {
            ensureActive()
            var mp: MediaPlayer? = null
            val ok = runCatching {
                val player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    )
                    setDataSource(context, Uri.parse(uriString))
                    setVolume(0f, 0f)
                    prepare()
                }
                mp = player
                true
            }.getOrDefault(false)
            if (!ok) {
                runCatching { mp?.release() }
                return@withContext null
            }
            mp
        }

    private fun attachDeckCompletionListener(deck: DeckUnit, action: () -> Unit) {
        runCatching {
            deck.player?.setOnCompletionListener {
                action()
            }
        }
    }

    private fun isUnitPlaying(deck: DeckUnit): Boolean {
        val p = deck.player ?: return false
        return deck.prepared && runCatching { p.isPlaying }.getOrDefault(false)
    }

    private fun releaseDeck(deck: DeckUnit) {
        val p = deck.player
        deck.player = null
        deck.trackId = null
        deck.uriString = null
        deck.durationMs = 0L
        deck.prepared = false
        deck.gain = 0f
        deck.completionNotified = false
        if (p != null) {
            runCatching { p.setOnCompletionListener(null) }
            runCatching { if (p.isPlaying) p.stop() }
            runCatching { p.reset() }
            runCatching { p.release() }
        }
    }

    private fun emitMixStatus(preloadedId: String? = standbyDeck().takeIf { it.prepared }?.trackId) {
        _mixStatus.value = CrossfadeEngineStatus(
            activeDeckLabel = activeSlot.label,
            incomingDeckLabel = null,
            isCrossfading = false,
            progress = 0f,
            outgoingGain = 1f,
            incomingGain = 0f,
            preloadedTrackId = preloadedId,
        )
    }

    private fun stopSynth() {
        playJob?.cancel()
        playJob = null
    }

    private fun stopLocalMedia() {
        transitionSeq.incrementAndGet()
        preloadSeq.incrementAndGet()
        seekSeq.incrementAndGet()
        preloadJob?.cancel()
        seekFadeJob?.cancel()
        transitionJob?.cancel()
        microFadeJob?.cancel()
        releaseDeck(deckA)
        releaseDeck(deckB)
        activeSlot = DeckSlot.A
        _mixStatus.value = CrossfadeEngineStatus()
    }

    fun stop() {
        stopSynth()
        stopLocalMedia()
    }
}
