package com.example.system

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.ContentUris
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
import android.os.Environment
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.telephony.TelephonyManager
import android.view.Display
import android.view.Surface
import androidx.core.content.ContextCompat
import com.example.data.GalleryItem
import com.example.data.LauncherAppInfo
import com.example.data.LocalAudioTrack
import com.example.data.LocalFileEntry
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class TerminalNetworkType {
    NONE,
    WIFI,
    MOBILE_5G,
    MOBILE_4G,
    MOBILE_3G,
    ETHERNET,
}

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

    @SuppressLint("MissingPermission")
    fun isBluetoothEnabled(): Boolean {
        val adapterEnabled = runCatching {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            bm?.adapter?.isEnabled
        }.getOrNull()
        if (adapterEnabled != null) return adapterEnabled
        return runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BLUETOOTH_ON, 0) != 0
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun getTerminalNetworkType(): TerminalNetworkType {
        val cm = connectivityManager ?: return TerminalNetworkType.NONE
        val network = cm.activeNetwork ?: return TerminalNetworkType.NONE
        val caps = cm.getNetworkCapabilities(network) ?: return TerminalNetworkType.NONE
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
            return TerminalNetworkType.NONE
        }
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> TerminalNetworkType.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> TerminalNetworkType.ETHERNET
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                val hasPhonePerm = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_PHONE_STATE,
                ) == PackageManager.PERMISSION_GRANTED
                val netType = if (hasPhonePerm && tm != null) {
                    runCatching { tm.dataNetworkType }.getOrDefault(TelephonyManager.NETWORK_TYPE_UNKNOWN)
                } else {
                    TelephonyManager.NETWORK_TYPE_UNKNOWN
                }
                when (netType) {
                    TelephonyManager.NETWORK_TYPE_NR -> TerminalNetworkType.MOBILE_5G
                    TelephonyManager.NETWORK_TYPE_LTE -> TerminalNetworkType.MOBILE_4G
                    TelephonyManager.NETWORK_TYPE_UMTS,
                    TelephonyManager.NETWORK_TYPE_HSDPA,
                    TelephonyManager.NETWORK_TYPE_HSUPA,
                    TelephonyManager.NETWORK_TYPE_HSPA,
                    TelephonyManager.NETWORK_TYPE_HSPAP -> TerminalNetworkType.MOBILE_3G
                    else -> TerminalNetworkType.MOBILE_4G
                }
            }
            else -> TerminalNetworkType.NONE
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
        val ext = entry.name.substringAfterLast('.', "AUDIO").uppercase(Locale.ROOT)
        return LocalAudioTrack(
            id = "trk_${uri.toString().hashCode()}",
            title = entry.name.substringBeforeLast('.').ifBlank { entry.name },
            artist = "ARCHIVO SAF",
            folderName = "SELECCIÓN SAF",
            folderPath = "SAF://SELECCIÓN",
            durationMs = 0L,
            extension = ext,
            sizeLabel = entry.sizeLabel,
            uriString = uri.toString(),
            dateModifiedMs = System.currentTimeMillis(),
        )
    }

    fun hasMediaImagesPermission(): Boolean {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) ==
                    PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) ==
                    PackageManager.PERMISSION_GRANTED
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) ==
                    PackageManager.PERMISSION_GRANTED
            }
            else -> {
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) ==
                    PackageManager.PERMISSION_GRANTED
            }
        }
    }

    fun hasMediaAudioPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    fun queryDeviceGalleryPhotos(limit: Int = 90): List<GalleryItem> {
        if (!hasMediaImagesPermission()) return emptyList()
        val result = mutableListOf<GalleryItem>()
        val dateFmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
        )
        val sortOrder = "${MediaStore.Images.Media.DATE_MODIFIED} DESC, ${MediaStore.Images.Media.DATE_ADDED} DESC"
        runCatching {
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
                val modCol = cursor.getColumnIndex(MediaStore.Images.Media.DATE_MODIFIED)
                val addCol = cursor.getColumnIndex(MediaStore.Images.Media.DATE_ADDED)
                val bucketCol = cursor.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
                val wCol = cursor.getColumnIndex(MediaStore.Images.Media.WIDTH)
                val hCol = cursor.getColumnIndex(MediaStore.Images.Media.HEIGHT)

                while (cursor.moveToNext() && result.size < limit) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        id,
                    )
                    val title = if (nameCol >= 0) cursor.getString(nameCol) ?: "IMG_$id" else "IMG_$id"
                    val epochSec = when {
                        modCol >= 0 && cursor.getLong(modCol) > 0L -> cursor.getLong(modCol)
                        addCol >= 0 -> cursor.getLong(addCol)
                        else -> 0L
                    }
                    val dateLabel = if (epochSec > 0L) dateFmt.format(Date(epochSec * 1000L)) else "RECIENTE"
                    val album = if (bucketCol >= 0) cursor.getString(bucketCol) ?: "GALERÍA" else "GALERÍA"
                    val w = if (wCol >= 0) cursor.getInt(wCol) else 0
                    val h = if (hCol >= 0) cursor.getInt(hCol) else 0
                    val dimLabel = if (w > 0 && h > 0) "${w}x${h} · " else ""
                    result += GalleryItem(
                        id = "ms_img_$id",
                        title = title.substringBeforeLast('.').ifBlank { title }.uppercase(Locale.ROOT),
                        meta = "$album // $dimLabel$dateLabel",
                        contentUri = contentUri.toString(),
                    )
                }
            }
        }
        return result
    }

    private val allowedAudioExts = setOf("mp3", "m4a", "wav", "ogg", "flac", "aac", "opus")

    fun queryDeviceAudioTracks(onProgress: (Int) -> Unit = {}): List<LocalAudioTrack> {
        if (!hasMediaAudioPermission()) return emptyList()
        val result = mutableListOf<LocalAudioTrack>()
        val seenKeys = HashSet<String>()
        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.DATE_ADDED,
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
                add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }
        }.toTypedArray()

        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC, ${MediaStore.Audio.Media.DATE_MODIFIED} DESC"
        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val nameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val durCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val modCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
                val addCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    -1
                }
                val bucketCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
                } else {
                    -1
                }
                @Suppress("DEPRECATION")
                val dataCol = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val displayName = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
                    val ext = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty().lowercase(Locale.ROOT) else ""
                    if (ext !in allowedAudioExts && !mime.startsWith("audio/")) continue

                    val sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
                    if (sizeBytes in 1L..2048L) continue // skip tiny corrupt stubs (< 2 KB)

                    val rawTitle = if (titleCol >= 0) cursor.getString(titleCol).orEmpty() else ""
                    val cleanTitle = rawTitle.ifBlank { displayName.substringBeforeLast('.') }.ifBlank { "PISTA_$id" }
                    val artist = (if (artistCol >= 0) cursor.getString(artistCol) else null)
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "DESCONOCIDO"
                    val durMs = if (durCol >= 0) cursor.getLong(durCol).coerceAtLeast(0L) else 0L

                    val relPath = if (relPathCol >= 0) cursor.getString(relPathCol).orEmpty().trim('/') else ""
                    val bucket = if (bucketCol >= 0) cursor.getString(bucketCol).orEmpty() else ""
                    val legacyParent = if (dataCol >= 0) {
                        cursor.getString(dataCol).orEmpty().substringBeforeLast('/', "")
                    } else {
                        ""
                    }
                    val folderPath = when {
                        relPath.isNotBlank() -> relPath
                        legacyParent.isNotBlank() -> legacyParent
                        bucket.isNotBlank() -> bucket
                        else -> "RAÍZ"
                    }
                    val folderName = bucket.ifBlank {
                        folderPath.substringAfterLast('/').ifBlank { "MÚSICA" }
                    }
                    val modSec = if (modCol >= 0) cursor.getLong(modCol).coerceAtLeast(0L) else 0L
                    val addSec = if (addCol >= 0) cursor.getLong(addCol).coerceAtLeast(0L) else 0L
                    val dateMs = when {
                        modSec > 0L -> modSec * 1000L
                        addSec > 0L -> addSec * 1000L
                        else -> 0L
                    }

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id,
                    )
                    if (displayName.isNotBlank()) {
                        seenKeys.add("${folderPath.lowercase(Locale.ROOT)}/${displayName.lowercase(Locale.ROOT)}")
                    }

                    result += LocalAudioTrack(
                        id = "ms_aud_$id",
                        title = cleanTitle,
                        artist = artist,
                        folderName = folderName.uppercase(Locale.ROOT),
                        folderPath = folderPath,
                        durationMs = durMs,
                        extension = ext.ifBlank { "MP3" }.uppercase(Locale.ROOT),
                        sizeLabel = formatSize(sizeBytes),
                        uriString = contentUri.toString(),
                        dateModifiedMs = dateMs,
                    )
                    if (result.size % 30 == 0) {
                        onProgress(result.size)
                    }
                }
            }
        }

        // Also perform recursive File fallback in readable public storage directories for unindexed tracks
        @Suppress("DEPRECATION")
        val fallbackRoots = listOfNotNull(
            runCatching { Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC) }.getOrNull(),
            runCatching { Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS) }.getOrNull(),
        ).distinctBy { it.absolutePath }

        fallbackRoots.forEach { root ->
            scanFileDirectoryRecursively(root, seenKeys, result, onProgress)
        }
        onProgress(result.size)
        return result
    }

    private fun scanFileDirectoryRecursively(
        rootDir: File,
        seenKeys: MutableSet<String>,
        out: MutableList<LocalAudioTrack>,
        onProgress: (Int) -> Unit,
    ) {
        if (!rootDir.exists() || !rootDir.isDirectory || !rootDir.canRead()) return
        val stack = ArrayDeque<File>()
        stack.addLast(rootDir)
        while (stack.isNotEmpty()) {
            val dir = stack.removeLast()
            val children = runCatching { dir.listFiles() }.getOrNull() ?: continue
            for (child in children) {
                if (child.name.startsWith(".")) continue
                if (child.isDirectory) {
                    if (child.canRead()) stack.addLast(child)
                } else if (child.isFile && child.canRead()) {
                    val ext = child.extension.lowercase(Locale.ROOT)
                    if (ext !in allowedAudioExts) continue
                    val sizeBytes = child.length().coerceAtLeast(0L)
                    if (sizeBytes in 1L..2048L) continue
                    val folderName = dir.name.ifBlank { "MÚSICA" }
                    val folderPath = dir.absolutePath
                    val dedupRel = "${folderName.lowercase(Locale.ROOT)}/${child.name.lowercase(Locale.ROOT)}"
                    if (seenKeys.any { it.endsWith("/$dedupRel") || it == dedupRel }) continue
                    val fileUri = Uri.fromFile(child).toString()
                    if (!seenKeys.add(fileUri)) continue
                    out += LocalAudioTrack(
                        id = "file_aud_${fileUri.hashCode()}",
                        title = child.nameWithoutExtension.ifBlank { child.name },
                        artist = "ARCHIVO LOCAL",
                        folderName = folderName.uppercase(Locale.ROOT),
                        folderPath = folderPath,
                        durationMs = 0L,
                        extension = ext.uppercase(Locale.ROOT),
                        sizeLabel = formatSize(sizeBytes),
                        uriString = fileUri,
                        dateModifiedMs = child.lastModified().coerceAtLeast(0L),
                    )
                    if (out.size % 30 == 0) {
                        onProgress(out.size)
                    }
                }
            }
        }
    }

    fun querySafAudioFolder(
        treeUri: Uri,
        onProgress: (Int) -> Unit = {},
    ): Pair<String, List<LocalAudioTrack>> {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        val tracks = mutableListOf<LocalAudioTrack>()
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootDisplayName = rootDocId.substringAfterLast(':').substringAfterLast('/').ifBlank { "CARPETA SAF" }
        val rootFolderKey = "SAF/$rootDisplayName"

        val queue = ArrayDeque<Triple<String, String, String>>() // docId, folderPath, folderDisplayName
        queue.addLast(Triple(rootDocId, rootFolderKey, rootDisplayName))
        val visitedDocs = HashSet<String>()

        while (queue.isNotEmpty()) {
            val (currentDocId, currentFolderPath, currentFolderDisplay) = queue.removeFirst()
            if (!visitedDocs.add(currentDocId)) continue
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, currentDocId)
            runCatching {
                context.contentResolver.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                        DocumentsContract.Document.COLUMN_SIZE,
                        DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                    ),
                    null,
                    null,
                    null,
                )?.use { c ->
                    val idCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val modCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                    while (c.moveToNext()) {
                        val docId = if (idCol >= 0) c.getString(idCol).orEmpty() else continue
                        val name = if (nameCol >= 0) c.getString(nameCol).orEmpty() else continue
                        if (name.startsWith(".")) continue
                        val mime = if (mimeCol >= 0) c.getString(mimeCol).orEmpty().lowercase(Locale.ROOT) else ""
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR.lowercase(Locale.ROOT)) {
                            queue.addLast(Triple(docId, "$currentFolderPath/$name", name))
                            continue
                        }
                        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        if (ext !in allowedAudioExts && !mime.startsWith("audio/")) continue
                        val sizeBytes = if (sizeCol >= 0) c.getLong(sizeCol).coerceAtLeast(0L) else 0L
                        val modMs = if (modCol >= 0) c.getLong(modCol).coerceAtLeast(0L) else 0L
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        tracks += LocalAudioTrack(
                            id = "saf_${docUri.toString().hashCode()}",
                            title = name.substringBeforeLast('.').ifBlank { name },
                            artist = "CARPETA SAF",
                            folderName = currentFolderDisplay.uppercase(Locale.ROOT),
                            folderPath = currentFolderPath,
                            durationMs = 0L,
                            extension = ext.ifBlank { "AUDIO" }.uppercase(Locale.ROOT),
                            sizeLabel = formatSize(sizeBytes),
                            uriString = docUri.toString(),
                            dateModifiedMs = modMs,
                        )
                        if (tracks.size % 25 == 0) {
                            onProgress(tracks.size)
                        }
                    }
                }
            }
        }
        onProgress(tracks.size)
        return rootFolderKey to tracks
    }

    fun openSystemGalleryApp(): Boolean {
        val photosIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_GALLERY)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(photosIntent); true }.getOrDefault(false)) {
            return true
        }
        val viewImagesIntent = Intent(Intent.ACTION_VIEW).apply {
            type = "image/*"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(viewImagesIntent); true }.getOrDefault(false)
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

    fun hasHardwareStepCounter(): Boolean {
        return sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null
    }

    fun startSensors(
        stepCounterEnabled: Boolean = true,
        needAccelerometer: Boolean = true,
        needLight: Boolean = true,
        needCompass: Boolean = false,
        onAccelerometer: (Float, Float, Float, Boolean) -> Unit,
        onHardwareStepTotal: (Float) -> Unit,
        onLightLux: (Float) -> Unit,
        onCompassAzimuth: (Float) -> Unit,
    ) {
        val sm = sensorManager ?: return
        stopSensors()

        val stepCounterSensor = if (stepCounterEnabled && hasActivityRecognitionPermission()) {
            sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        } else {
            null
        }
        val hasHwStepSensor = stepCounterSensor != null
        val shouldRegisterAccel = needAccelerometer || (stepCounterEnabled && !hasHwStepSensor)
        val accelSensor = if (shouldRegisterAccel) sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) else null
        val lightSensor = if (needLight) sm.getDefaultSensor(Sensor.TYPE_LIGHT) else null
        val rotationSensor = if (needCompass) sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) else null

        if (accelSensor == null && stepCounterSensor == null && lightSensor == null && rotationSensor == null) {
            return
        }

        val rotationMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientation = FloatArray(3)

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
                        val stepped = stepCounterEnabled && !hasHwStepSensor && delta > 2.3f && (now - lastStepTimestampMs) > 320L
                        if (stepped) {
                            lastStepTimestampMs = now
                        }
                        onAccelerometer(x, y, z, stepped)
                    }

                    Sensor.TYPE_STEP_COUNTER -> {
                        if (!stepCounterEnabled) return
                        onHardwareStepTotal(event.values[0])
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
    fun startLocationUpdates(
        highAccuracyMoto: Boolean = false,
        onLocation: (Location) -> Unit,
    ) {
        if (!hasLocationPermission()) return
        val lm = locationManager ?: return
        stopLocationUpdates()

        val lastGps = runCatching { lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()
        val lastNet = runCatching { lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }.getOrNull()
        (lastGps ?: lastNet)?.let(onLocation)

        val listener = LocationListener { location -> onLocation(location) }
        locationListener = listener

        val gpsMinTime = if (highAccuracyMoto) 1000L else 3500L
        val gpsMinDist = if (highAccuracyMoto) 1f else 5f
        val netMinTime = if (highAccuracyMoto) 2500L else 8000L
        val netMinDist = if (highAccuracyMoto) 3f else 12f

        if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            runCatching {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, gpsMinTime, gpsMinDist, listener)
            }
        }
        if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            runCatching {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, netMinTime, netMinDist, listener)
            }
        }
    }

    fun stopLocationUpdates() {
        val lm = locationManager ?: return
        locationListener?.let { runCatching { lm.removeUpdates(it) } }
        locationListener = null
    }
}
