package com.example.system

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.display.DisplayManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.Display
import android.view.Surface
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.data.LauncherAppInfo
import com.example.data.LocalAudioTrack
import com.example.data.LocalFileEntry
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class BatterySnapshot(
    val percentage: Int,
    val tempC: Float,
    val voltageMv: Int,
    val isCharging: Boolean,
)

class DeviceHardwareController(private val context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val displayManager = context.getSystemService(DisplayManager::class.java)
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private var sensorListener: SensorEventListener? = null
    private var locationListener: LocationListener? = null

    private var lastStepTimestampMs = 0L
    private var accelBaseline = 9.81f
    private var initialHardwareStepCount: Float? = null

    fun readBattery(): BatterySnapshot {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else 85
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 310) ?: 310
        val voltage = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 4100) ?: 4100
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return BatterySnapshot(
            percentage = pct.coerceIn(0, 100),
            tempC = tempTenths / 10f,
            voltageMv = voltage,
            isCharging = charging,
        )
    }

    fun isNetworkOnline(): Boolean {
        val cm = connectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun getWifiStatusLabel(): String {
        val cm = connectivityManager ?: return "OFF"
        val network = cm.activeNetwork ?: return "OFF"
        val caps = cm.getNetworkCapabilities(network) ?: return "OFF"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WI-FI OK"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "DATOS"
            else -> "RED OK"
        }
    }

    fun getMediaVolumeNormalized(): Float {
        val am = audioManager ?: return 0.6f
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        return (cur.toFloat() / max.toFloat()).coerceIn(0f, 1f)
    }

    fun setMediaVolumeNormalized(value: Float) {
        val am = audioManager ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = (value.coerceIn(0f, 1f) * max).roundToInt().coerceIn(0, max)
        runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
    }

    fun setHardwareTorch(enable: Boolean): Boolean {
        val cm = cameraManager ?: return false
        return runCatching {
            val torchCameraId = cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (torchCameraId != null) {
                cm.setTorchMode(torchCameraId, enable)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    fun triggerHapticTick(enabled: Boolean) {
        if (!enabled) return
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(18L)
            }
        }
    }

    fun queryInstalledApps(pinnedPackages: Set<String>): List<LauncherAppInfo> {
        return AppDrawerHelper.getInstalledApps(context)
            .map { item ->
                LauncherAppInfo(
                    packageName = item.packageName,
                    label = item.label,
                    isPinned = pinnedPackages.contains(item.packageName),
                )
            }
            .sortedWith(
                compareByDescending<LauncherAppInfo> { it.isPinned }
                    .thenBy { it.label.lowercase() },
            )
    }

    fun launchApp(packageName: String): Boolean {
        return AppDrawerHelper.launchApp(context, packageName)
    }

    fun openDeefitProApp(): String? {
        val apps = AppDrawerHelper.getInstalledApps(context)
        val match = apps.firstOrNull {
            val pkg = it.packageName.lowercase(Locale.ROOT)
            val lbl = it.label.lowercase(Locale.ROOT)
            pkg.contains("deefit") || lbl.contains("deefit") || pkg.contains("qifit") || lbl.contains("qifit")
        }
        return if (match != null && AppDrawerHelper.launchApp(context, match.packageName)) {
            match.label
        } else {
            null
        }
    }

    fun openSystemAction(action: String): Boolean {
        return runCatching {
            val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openWifiSettings(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (openSystemAction(Settings.Panel.ACTION_WIFI)) return true
        }
        return openSystemAction(Settings.ACTION_WIFI_SETTINGS)
    }

    fun openBluetoothSettings(): Boolean = openSystemAction(Settings.ACTION_BLUETOOTH_SETTINGS)

    fun openDisplaySettings(): Boolean = openSystemAction(Settings.ACTION_DISPLAY_SETTINGS)

    fun openHomeLauncherSettings(): Boolean = openSystemAction(Settings.ACTION_HOME_SETTINGS)

    fun openNotificationListenerSettings(): Boolean = NotificationAccessHelper.openSettingsIntent(context)

    fun queryLocalFileEntry(uri: Uri): LocalFileEntry {
        val cr = context.contentResolver
        val mime = cr.getType(uri) ?: "application/octet-stream"
        var name = uri.lastPathSegment ?: "archivo_local"
        var sizeBytes = 0L
        runCatching {
            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) name = c.getString(nameIdx) ?: name
                    if (sizeIdx >= 0) sizeBytes = c.getLong(sizeIdx)
                }
            }
        }
        return LocalFileEntry(
            id = "file_${uri.toString().hashCode()}_${System.currentTimeMillis()}",
            name = name,
            mimeType = mime,
            sizeLabel = formatSize(sizeBytes),
            uriString = uri.toString(),
        )
    }

    fun queryLocalAudioTrack(uri: Uri): LocalAudioTrack {
        val entry = queryLocalFileEntry(uri)
        return LocalAudioTrack(
            id = "trk_${uri.toString().hashCode()}",
            title = entry.name.substringBeforeLast('.').ifBlank { entry.name },
            sizeLabel = entry.sizeLabel,
            uriString = uri.toString(),
        )
    }

    fun openUriExternally(uriString: String, mimeType: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(uriString), mimeType)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun formatSize(bytes: Long): String {
        return when {
            bytes <= 0L -> "-- KB"
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
            else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        }
    }

    fun isNotificationListenerEnabled(): Boolean = NotificationAccessHelper.isEnabled(context)

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun hasActivityRecognitionPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun startSensors(
        onAccelerometer: (Float, Float, Float, Boolean) -> Unit,
        onHardwareStepDelta: (Int) -> Unit,
        onLightLux: (Float) -> Unit,
        onCompassAzimuth: (Float) -> Unit,
    ) {
        val sm = sensorManager ?: return
        stopSensors()

        val accelSensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val stepCounterSensor = if (hasActivityRecognitionPermission()) {
            sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        } else {
            null
        }
        val lightSensor = sm.getDefaultSensor(Sensor.TYPE_LIGHT)
        val rotationSensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

        val rotationMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        val hasHwStepSensor = stepCounterSensor != null

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> {
                        val x = event.values[0]
                        val y = event.values[1]
                        val z = event.values[2]
                        val magnitude = sqrt(x * x + y * y + z * z)
                        accelBaseline = accelBaseline * 0.9f + magnitude * 0.1f
                        val delta = magnitude - accelBaseline
                        val now = System.currentTimeMillis()
                        val stepped = !hasHwStepSensor && delta > 2.3f && (now - lastStepTimestampMs) > 320L
                        if (stepped) {
                            lastStepTimestampMs = now
                        }
                        onAccelerometer(x, y, z, stepped)
                    }

                    Sensor.TYPE_STEP_COUNTER -> {
                        val rawTotal = event.values[0]
                        val base = initialHardwareStepCount
                        if (base == null) {
                            initialHardwareStepCount = rawTotal
                        } else {
                            val delta = (rawTotal - base).toInt().coerceAtLeast(0)
                            if (delta > 0) {
                                initialHardwareStepCount = rawTotal
                                onHardwareStepDelta(delta)
                            }
                        }
                    }

                    Sensor.TYPE_LIGHT -> onLightLux(event.values[0])

                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        val displayRotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
                            ?: Surface.ROTATION_0
                        val (axisX, axisY) = when (displayRotation) {
                            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                            else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                        }
                        SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remappedMatrix)
                        SensorManager.getOrientation(remappedMatrix, orientation)
                        val azimuthDeg = ((Math.toDegrees(orientation[0].toDouble()).toFloat()) + 360f) % 360f
                        onCompassAzimuth(azimuthDeg)
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorListener = listener
        accelSensor?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        stepCounterSensor?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL) }
        lightSensor?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL) }
        rotationSensor?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
    }

    fun stopSensors() {
        val sm = sensorManager ?: return
        sensorListener?.let { sm.unregisterListener(it) }
        sensorListener = null
    }

    @SuppressLint("MissingPermission")
    fun startLocationUpdates(onLocation: (Location) -> Unit) {
        if (!hasLocationPermission()) return
        val lm = locationManager ?: return
        stopLocationUpdates()

        val lastGps = runCatching { lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()
        val lastNet = runCatching { lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }.getOrNull()
        (lastGps ?: lastNet)?.let(onLocation)

        val listener = LocationListener { location -> onLocation(location) }
        locationListener = listener

        if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            runCatching {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 4000L, 5f, listener)
            }
        }
        if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            runCatching {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 6000L, 10f, listener)
            }
        }
    }

    fun stopLocationUpdates() {
        val lm = locationManager ?: return
        locationListener?.let { runCatching { lm.removeUpdates(it) } }
        locationListener = null
    }
}
