package com.example.system

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import com.example.data.RadioStation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class PipRadioEngine(private val scope: CoroutineScope) {

    private var playJob: Job? = null
    private var audioTrack: AudioTrack? = null
    private var mediaPlayer: MediaPlayer? = null

    @Volatile
    private var currentStation: RadioStation? = null

    @Volatile
    private var volume: Float = 0.65f

    fun setVolume(value: Float) {
        volume = value.coerceIn(0f, 1f)
        runCatching { audioTrack?.setVolume(volume) }
        runCatching { mediaPlayer?.setVolume(volume, volume) }
    }

    fun start(station: RadioStation, initialVolume: Float) {
        stopLocalMedia()
        currentStation = station
        volume = initialVolume.coerceIn(0f, 1f)
        if (playJob?.isActive == true) {
            setVolume(volume)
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
            track.setVolume(volume)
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

    fun playLocalAudio(
        context: Context,
        uriString: String,
        initialVolume: Float,
        onPreparedDuration: (Long) -> Unit = {},
        onCompletion: () -> Unit,
    ): Boolean {
        stopSynth()
        stopLocalMedia()
        volume = initialVolume.coerceIn(0f, 1f)
        return runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                setDataSource(context, Uri.parse(uriString))
                setVolume(volume, volume)
                setOnCompletionListener { onCompletion() }
                prepare()
                onPreparedDuration(duration.toLong().coerceAtLeast(0L))
                start()
            }
            mediaPlayer = player
            true
        }.getOrDefault(false)
    }

    fun pauseLocalAudio() {
        runCatching {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        }
    }

    fun resumeLocalAudio(): Boolean {
        return runCatching {
            val mp = mediaPlayer ?: return@runCatching false
            if (!mp.isPlaying) {
                mp.start()
            }
            true
        }.getOrDefault(false)
    }

    fun seekTo(positionMs: Long) {
        runCatching {
            val mp = mediaPlayer ?: return@runCatching
            val dur = mp.duration.coerceAtLeast(0)
            mp.seekTo(positionMs.toInt().coerceIn(0, dur))
        }
    }

    fun getCurrentPositionMs(): Long {
        return runCatching { mediaPlayer?.currentPosition?.toLong()?.coerceAtLeast(0L) ?: 0L }.getOrDefault(0L)
    }

    fun getDurationMs(): Long {
        return runCatching { mediaPlayer?.duration?.toLong()?.coerceAtLeast(0L) ?: 0L }.getOrDefault(0L)
    }

    fun switchStation(station: RadioStation) {
        currentStation = station
    }

    private fun stopSynth() {
        playJob?.cancel()
        playJob = null
    }

    private fun stopLocalMedia() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    fun stop() {
        stopSynth()
        stopLocalMedia()
    }
}
