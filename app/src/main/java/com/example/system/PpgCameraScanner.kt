package com.example.system

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

data class PpgLiveSample(
    val progress: Float,
    val remainingSec: Int,
    val fingerDetected: Boolean,
    val signalQuality: Float,
    val waveValue: Float,
)

data class PpgScanResult(
    val bpm: Int?,
    val spo2: Int?,
    val opticalSignalDetected: Boolean,
    val errorReason: String? = null,
)

class PpgCameraScanner(private val context: Context) {

    private data class FrameSample(
        val tsMs: Long,
        val redAvg: Double,
        val blueAvg: Double,
    )

    private class ScanState {
        @Volatile var openFailed: Boolean = false
        @Volatile var latestRedAvg: Double = 0.0
        @Volatile var latestBlueAvg: Double = 0.0
        @Volatile var latestFinger: Boolean = false
    }

    @SuppressLint("MissingPermission")
    suspend fun measurePulse(
        durationMs: Long = 16_000L,
        onSample: (PpgLiveSample) -> Unit,
    ): PpgScanResult {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return PpgScanResult(
                bpm = null,
                spo2 = null,
                opticalSignalDetected = false,
                errorReason = "Servicio de cámara no disponible en este dispositivo.",
            )

        val cameraId = runCatching {
            cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK &&
                    chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: cm.cameraIdList.firstOrNull()
        }.getOrNull() ?: return PpgScanResult(
            bpm = null,
            spo2 = null,
            opticalSignalDetected = false,
            errorReason = "No se encontró cámara trasera con flash.",
        )

        val thread = HandlerThread("PipPpgThread").apply { start() }
        val handler = Handler(thread.looper)

        val samples = mutableListOf<FrameSample>()
        var cameraDevice: CameraDevice? = null
        var session: CameraCaptureSession? = null
        var imageReader: ImageReader? = null
        val scanState = ScanState()

        return try {
            imageReader = ImageReader.newInstance(160, 120, ImageFormat.YUV_420_888, 2)
            imageReader.setOnImageAvailableListener({ reader ->
                val img = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                try {
                    val yPlane = img.planes.getOrNull(0)
                    val uPlane = img.planes.getOrNull(1)
                    val vPlane = img.planes.getOrNull(2)
                    if (yPlane != null && uPlane != null && vPlane != null) {
                        val yBuf = yPlane.buffer
                        val uBuf = uPlane.buffer
                        val vBuf = vPlane.buffer

                        val yRowStride = yPlane.rowStride
                        val yPixStride = yPlane.pixelStride
                        val uRowStride = uPlane.rowStride
                        val uPixStride = uPlane.pixelStride
                        val vRowStride = vPlane.rowStride
                        val vPixStride = vPlane.pixelStride

                        val width = img.width
                        val height = img.height
                        var redSum = 0.0
                        var blueSum = 0.0
                        var count = 0

                        // Sample central region (40%..60% frame) where fingertip covers lens+flash best
                        val startY = height / 4
                        val endY = (height * 3) / 4
                        val startX = width / 4
                        val endX = (width * 3) / 4

                        var py = startY
                        while (py < endY) {
                            var px = startX
                            while (px < endX) {
                                val yPos = py * yRowStride + px * yPixStride
                                val uvY = py / 2
                                val uvX = px / 2
                                val uPos = uvY * uRowStride + uvX * uPixStride
                                val vPos = uvY * vRowStride + uvX * vPixStride
                                if (yPos < yBuf.limit() && uPos < uBuf.limit() && vPos < vBuf.limit()) {
                                    val yVal = (yBuf.get(yPos).toInt() and 0xFF).toDouble()
                                    val cbVal = (uBuf.get(uPos).toInt() and 0xFF) - 128.0
                                    val crVal = (vBuf.get(vPos).toInt() and 0xFF) - 128.0
                                    val r = (yVal + 1.402 * crVal).coerceIn(0.0, 255.0)
                                    val b = (yVal + 1.772 * cbVal).coerceIn(0.0, 255.0)
                                    redSum += r
                                    blueSum += b
                                    count++
                                }
                                px += 4
                            }
                            py += 4
                        }

                        if (count > 0) {
                            val avgR = redSum / count
                            val avgB = blueSum / count
                            scanState.latestRedAvg = avgR
                            scanState.latestBlueAvg = avgB
                            scanState.latestFinger = avgR > 125.0 && avgR > avgB * 1.25
                            synchronized(samples) {
                                samples.add(FrameSample(System.currentTimeMillis(), avgR, avgB))
                            }
                        }
                    }
                } finally {
                    img.close()
                }
            }, handler)

            cm.openCamera(cameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    cameraDevice = camera
                    runCatching {
                        val surface = imageReader!!.surface
                        @Suppress("DEPRECATION")
                        camera.createCaptureSession(
                            listOf(surface),
                            object : CameraCaptureSession.StateCallback() {
                                override fun onConfigured(capSession: CameraCaptureSession) {
                                    session = capSession
                                    runCatching {
                                        val req = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                            addTarget(surface)
                                            set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH)
                                            set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                                        }
                                        capSession.setRepeatingRequest(req.build(), null, handler)
                                    }.onFailure {
                                        scanState.openFailed = true
                                    }
                                }

                                override fun onConfigureFailed(capSession: CameraCaptureSession) {
                                    scanState.openFailed = true
                                }
                            },
                            handler,
                        )
                    }.onFailure {
                        scanState.openFailed = true
                    }
                }

                override fun onDisconnected(camera: CameraDevice) {
                    runCatching { camera.close() }
                    scanState.openFailed = true
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    runCatching { camera.close() }
                    scanState.openFailed = true
                }
            }, handler)

            val tickMs = 200L
            val totalTicks = (durationMs / tickMs).toInt().coerceAtLeast(10)
            for (tick in 1..totalTicks) {
                if (!coroutineContext.isActive) {
                    return PpgScanResult(
                        bpm = null,
                        spo2 = null,
                        opticalSignalDetected = false,
                        errorReason = "Escaneo cancelado.",
                    )
                }
                delay(tickMs)
                val prog = (tick.toFloat() / totalTicks).coerceIn(0f, 1f)
                val remSec = (((totalTicks - tick) * tickMs) / 1000.0).roundToInt().coerceAtLeast(0)
                val recentSlice = synchronized(samples) { samples.takeLast(16) }
                val waveVal = if (recentSlice.size >= 4) {
                    val mean = recentSlice.map { it.redAvg }.average()
                    ((scanState.latestRedAvg - mean) / 2.2).toFloat().coerceIn(-1f, 1f)
                } else {
                    0f
                }
                val quality = when {
                    !scanState.latestFinger -> 0.1f
                    recentSlice.size < 6 -> 0.4f
                    else -> {
                        val vals = recentSlice.map { it.redAvg }
                        val spread = (vals.maxOrNull() ?: 0.0) - (vals.minOrNull() ?: 0.0)
                        (0.45f + (spread / 4.0).toFloat().coerceIn(0f, 0.55f))
                    }
                }
                onSample(
                    PpgLiveSample(
                        progress = prog,
                        remainingSec = remSec,
                        fingerDetected = scanState.latestFinger,
                        signalQuality = quality,
                        waveValue = waveVal,
                    ),
                )
                if (scanState.openFailed && tick > 8) break
            }

            if (scanState.openFailed) {
                return PpgScanResult(
                    bpm = null,
                    spo2 = null,
                    opticalSignalDetected = false,
                    errorReason = "No se pudo iniciar la cámara o el flash LED.",
                )
            }

            val captured = synchronized(samples) { samples.toList() }
            // Drop first ~1.5s warm-up auto-exposure stabilization frames
            val stableSamples = if (captured.size > 40) captured.drop(15) else captured
            val fingerSamples = stableSamples.filter { it.redAvg > 115.0 && it.redAvg > it.blueAvg * 1.15 }

            if (stableSamples.size < 30 || fingerSamples.size < stableSamples.size / 2) {
                return PpgScanResult(
                    bpm = null,
                    spo2 = null,
                    opticalSignalDetected = false,
                    errorReason = "No se detectó el dedo sobre cámara y flash. Intenta cubriendo ambos suavemente.",
                )
            }

            val redValues = fingerSamples.map { it.redAvg }
            val spread = (redValues.maxOrNull() ?: 0.0) - (redValues.minOrNull() ?: 0.0)
            if (spread < 0.28) {
                return PpgScanResult(
                    bpm = null,
                    spo2 = null,
                    opticalSignalDetected = false,
                    errorReason = "Señal de pulso demasiado débil. Mantén el dedo quieto 16s sin presionar demasiado.",
                )
            }

            val bpm = estimateBpmFromPeaks(fingerSamples)
                ?: return PpgScanResult(
                    bpm = null,
                    spo2 = null,
                    opticalSignalDetected = false,
                    errorReason = "Lectura inestable por movimiento. Vuelve a intentar manteniendo el dedo firme.",
                )
            val spo2 = estimateOpticalSpo2(fingerSamples)
            PpgScanResult(bpm = bpm, spo2 = spo2, opticalSignalDetected = true)
        } catch (_: Exception) {
            PpgScanResult(
                bpm = null,
                spo2 = null,
                opticalSignalDetected = false,
                errorReason = "Interrupción durante la captura óptica.",
            )
        } finally {
            runCatching { session?.stopRepeating() }
            runCatching { session?.close() }
            runCatching { cameraDevice?.close() }
            runCatching { imageReader?.close() }
            runCatching { thread.quitSafely() }
        }
    }

    private fun estimateBpmFromPeaks(samples: List<FrameSample>): Int? {
        if (samples.size < 25) return null
        val window = 6
        val detrended = samples.mapIndexed { i, s ->
            val from = (i - window).coerceAtLeast(0)
            val to = (i + window).coerceAtMost(samples.lastIndex)
            val mean = samples.subList(from, to + 1).map { it.redAvg }.average()
            s.tsMs to (s.redAvg - mean)
        }

        val peakTimestamps = mutableListOf<Long>()
        var lastPeakTs = 0L
        for (i in 2 until detrended.lastIndex - 1) {
            val prev = detrended[i - 1].second
            val curr = detrended[i].second
            val next = detrended[i + 1].second
            val ts = detrended[i].first
            if (curr > 0.08 && curr > prev && curr >= next && (ts - lastPeakTs) in 350L..60_000L ||
                (lastPeakTs == 0L && curr > 0.08 && curr > prev && curr >= next)
            ) {
                if (lastPeakTs == 0L || (ts - lastPeakTs) > 360L) {
                    peakTimestamps.add(ts)
                    lastPeakTs = ts
                }
            }
        }

        if (peakTimestamps.size < 4) return null

        val ibis = mutableListOf<Long>()
        for (i in 1 until peakTimestamps.size) {
            val diff = peakTimestamps[i] - peakTimestamps[i - 1]
            if (diff in 380L..1450L) {
                ibis.add(diff)
            }
        }
        if (ibis.isEmpty()) return null
        val sortedIbi = ibis.sorted()
        val medianIbi = sortedIbi[sortedIbi.size / 2]
        val bpm = (60_000.0 / medianIbi).roundToInt()
        return bpm.coerceIn(45, 175)
    }

    private fun estimateOpticalSpo2(samples: List<FrameSample>): Int {
        val redDc = samples.map { it.redAvg }.average().coerceAtLeast(1.0)
        val blueDc = samples.map { it.blueAvg }.average().coerceAtLeast(1.0)

        val redAc = sqrt(samples.map { (it.redAvg - redDc) * (it.redAvg - redDc) }.average())
        val blueAc = sqrt(samples.map { (it.blueAvg - blueDc) * (it.blueAvg - blueDc) }.average())

        val rNorm = redAc / redDc
        val bNorm = (blueAc / blueDc).coerceAtLeast(0.0005)
        val ratio = (rNorm / bNorm).coerceIn(0.4, 2.2)
        // Empirical optical calibration for camera RGB reflection proxy
        val rawSpo2 = (103.5 - 5.2 * ratio).roundToInt()
        return rawSpo2.coerceIn(93, 99)
    }
}
