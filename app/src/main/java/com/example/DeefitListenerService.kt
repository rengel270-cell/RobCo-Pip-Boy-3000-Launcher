package com.example

import android.app.Notification
import android.graphics.Bitmap
import android.graphics.Canvas
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class InterceptedNotification(
    val id: String,
    val appPackage: String,
    val title: String,
    val text: String,
    val time: String,
    val isDeefitSource: Boolean,
)

data class ActiveStatusNotification(
    val key: String,
    val appPackage: String,
    val title: String,
    val iconBitmap: Bitmap? = null,
    val postTimeMs: Long = 0L,
    val isDeefitSource: Boolean = false,
)

data class PipBoyWatchData(
    val connected: Boolean = false,
    val lastSyncText: String = "ESPERANDO DEEFIT PRO...",
    val lastMessage: String = "ESPERANDO DEEFIT PRO...",
    val stepsWatch: String = "--",
    val kcalWatch: String = "--",
    val bpmWatch: String = "--",
    val spo2Watch: String = "--",
    val batteryWatch: String = "--",
    val sleepWatch: String = "--",
    val notificationCount: Int = 0,
    val stepsText: String = "--",
    val heartRateText: String = "--",
    val watchBatteryText: String = "--",
    val lastSyncTime: String? = null,
    val lastSourcePackage: String? = null,
    val syncedBpm: Int? = null,
    val syncedSpo2: Int? = null,
    val syncedSteps: Int? = null,
    val syncedKcal: Int? = null,
    val syncedDistanceKm: Float? = null,
    val syncedWatchBatteryPct: Int? = null,
    val syncedSystolic: Int? = null,
    val syncedDiastolic: Int? = null,
    val recentNotifications: List<InterceptedNotification> = emptyList(),
    val activeStatusNotifications: List<ActiveStatusNotification> = emptyList(),
    val activeStatusNotificationCount: Int = 0,
)

object WatchBridge {
    private val _state = MutableStateFlow(PipBoyWatchData())
    val state: StateFlow<PipBoyWatchData> = _state.asStateFlow()

    fun update(block: (PipBoyWatchData) -> PipBoyWatchData) {
        _state.update(block)
    }

    fun setConnected(connected: Boolean, activeCount: Int = _state.value.notificationCount) {
        _state.update { it.copy(connected = connected, notificationCount = activeCount) }
    }

    fun updateNotificationCount(activeCount: Int) {
        _state.update { it.copy(notificationCount = activeCount) }
    }

    fun updateActiveStatusNotifications(
        items: List<ActiveStatusNotification>,
        totalCount: Int,
        connected: Boolean = true,
    ) {
        _state.update {
            it.copy(
                connected = connected,
                notificationCount = totalCount,
                activeStatusNotifications = items,
                activeStatusNotificationCount = totalCount,
            )
        }
    }

    fun clearNotifications() {
        _state.update {
            it.copy(
                notificationCount = 0,
                recentNotifications = emptyList(),
                lastMessage = "AVISOS LIMPIADOS",
                lastSyncText = "AVISOS LIMPIADOS",
            )
        }
    }

    fun removeNotification(id: String) {
        _state.update { prev ->
            val filtered = prev.recentNotifications.filterNot { it.id == id }
            prev.copy(
                recentNotifications = filtered,
                notificationCount = filtered.size.coerceAtMost(prev.notificationCount).coerceAtLeast(filtered.size),
            )
        }
    }

    fun ingestNotification(
        packageName: String,
        title: String,
        text: String,
        activeCount: Int,
    ) {
        val combined = "$title $text".trim()
        val lowerPkg = packageName.lowercase(Locale.ROOT)
        val isWatchApp = lowerPkg.contains("deefit") ||
            lowerPkg.contains("qifit") ||
            lowerPkg.contains("watch") ||
            lowerPkg.contains("dafit") ||
            lowerPkg.contains("wear") ||
            lowerPkg.contains("health") ||
            lowerPkg.contains("fit") ||
            combined.contains("deefit", ignoreCase = true) ||
            combined.contains("qifit", ignoreCase = true)

        val stepsStr = extractPattern(combined, listOf("pasos", "steps"), """\d{1,6}""")
        val kcalStr = extractPattern(combined, listOf("kcal", "calor", "cal"), """\d{1,5}""")
        val bpmStr = extractPattern(combined, listOf("bpm", "lpm", "pulso", "ritmo", "heart"), """\d{2,3}""")
        val spo2Str = extractPattern(combined, listOf("spo2", "oxígeno", "oxigeno", "o2"), """\d{2,3}""")
        val batteryStr = if (isWatchApp) {
            extractPattern(combined, listOf("batería", "bateria", "battery", "bat", "nivel", "carga"), """\d{1,3}%?""")
                ?.let { raw -> if (raw.endsWith("%")) raw else "$raw%" }
        } else {
            null
        }
        val sleepStr = extractSleep(combined)

        val parsedSteps = stepsStr?.toIntOrNull()?.takeIf { it in 1..200_000 }
        val parsedKcal = kcalStr?.toIntOrNull()?.takeIf { it in 1..20_000 }
        val parsedBpm = bpmStr?.toIntOrNull()?.takeIf { it in 35..220 }
        val parsedSpo2 = spo2Str?.toIntOrNull()?.takeIf { it in 70..100 }
        val parsedWatchBattery = batteryStr?.removeSuffix("%")?.toIntOrNull()?.takeIf { it in 0..100 }

        val parsedDistKm = Regex("""(\d+(?:[.,]\d+)?)\s*(km|m\b)""", RegexOption.IGNORE_CASE)
            .find(combined)?.let { match ->
                val raw = match.groupValues[1].replace(',', '.').toFloatOrNull()
                val unit = match.groupValues[2].lowercase(Locale.ROOT)
                if (raw != null) if (unit == "km") raw else raw / 1000f else null
            }?.takeIf { it in 0.01f..300f }

        val bpMatch = Regex("""(\d{2,3})\s*/\s*(\d{2,3})\s*(?:mmhg)?""", RegexOption.IGNORE_CASE).find(combined)
        val parsedSys = bpMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it in 70..240 }
        val parsedDia = bpMatch?.groupValues?.getOrNull(2)?.toIntOrNull()?.takeIf { it in 40..150 }

        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val item = InterceptedNotification(
            id = "${System.currentTimeMillis()}_${packageName.hashCode()}",
            appPackage = packageName,
            title = title.ifBlank { packageName },
            text = text.ifBlank { "(Sin contenido)" },
            time = time,
            isDeefitSource = isWatchApp,
        )

        val formattedWatchMsg = combined.ifBlank { "SYNC ACTIVO" }

        _state.update { prev ->
            val nextStepsWatch = stepsStr ?: prev.stepsWatch
            val nextBpmWatch = bpmStr ?: prev.bpmWatch
            val nextBatteryWatch = batteryStr ?: prev.batteryWatch
            val nextSyncLabel = if (isWatchApp) formattedWatchMsg else prev.lastSyncText
            prev.copy(
                connected = prev.connected || isWatchApp,
                notificationCount = activeCount,
                lastSyncText = nextSyncLabel,
                lastMessage = if (isWatchApp) formattedWatchMsg else prev.lastMessage,
                stepsWatch = nextStepsWatch,
                kcalWatch = kcalStr ?: prev.kcalWatch,
                bpmWatch = nextBpmWatch,
                spo2Watch = spo2Str ?: prev.spo2Watch,
                batteryWatch = nextBatteryWatch,
                sleepWatch = sleepStr ?: prev.sleepWatch,
                stepsText = nextStepsWatch,
                heartRateText = nextBpmWatch,
                watchBatteryText = nextBatteryWatch,
                lastSyncTime = if (isWatchApp || parsedBpm != null || parsedSpo2 != null || parsedSteps != null || sleepStr != null) time else prev.lastSyncTime,
                lastSourcePackage = if (isWatchApp) packageName else prev.lastSourcePackage,
                syncedBpm = parsedBpm ?: prev.syncedBpm,
                syncedSpo2 = parsedSpo2 ?: prev.syncedSpo2,
                syncedSteps = parsedSteps ?: prev.syncedSteps,
                syncedKcal = parsedKcal ?: prev.syncedKcal,
                syncedDistanceKm = parsedDistKm ?: prev.syncedDistanceKm,
                syncedWatchBatteryPct = parsedWatchBattery ?: prev.syncedWatchBatteryPct,
                syncedSystolic = parsedSys ?: prev.syncedSystolic,
                syncedDiastolic = parsedDia ?: prev.syncedDiastolic,
                recentNotifications = (listOf(item) + prev.recentNotifications).take(20),
            )
        }
    }

    private fun extractPattern(source: String, keywords: List<String>, regex: String): String? {
        val lower = source.lowercase(Locale.ROOT)
        if (keywords.none { lower.contains(it) }) return null
        val kwPattern = keywords.joinToString("|") { Regex.escape(it) }
        val beforeKw = Regex("""($regex)\s*(?:$kwPattern)\b""", RegexOption.IGNORE_CASE).find(source)
        if (beforeKw != null) return beforeKw.groupValues[1]
        val afterKw = Regex("""(?:$kwPattern)\b\D{0,10}($regex)""", RegexOption.IGNORE_CASE).find(source)
        if (afterKw != null) return afterKw.groupValues[1]
        return Regex(regex).find(source)?.value
    }

    private fun extractSleep(source: String): String? {
        val lower = source.lowercase(Locale.ROOT)
        if (!lower.contains("sueño") && !lower.contains("sueno") && !lower.contains("sleep")) return null
        val hm = Regex("""(\d{1,2})\s*h\s*(\d{1,2})?\s*m?""").find(lower)
        return hm?.value?.trim()?.uppercase(Locale.ROOT)
            ?: Regex("""\d{1,2}(?:[.,]\d)?\s*(?:h|hrs|horas)""").find(lower)?.value?.trim()?.uppercase(Locale.ROOT)
    }
}

class DeefitListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        val active = syncActiveStatusNotifications()
        active.take(10).forEach { sbn ->
            processStatusBarNotification(sbn, active.size)
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        WatchBridge.updateActiveStatusNotifications(
            items = emptyList(),
            totalCount = 0,
            connected = false,
        )
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return
        val active = syncActiveStatusNotifications()
        if (sbn.packageName == packageName) return
        processStatusBarNotification(sbn, active.size)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        syncActiveStatusNotifications()
    }

    private fun syncActiveStatusNotifications(): List<StatusBarNotification> {
        val raw = runCatching { activeNotifications?.toList().orEmpty() }.getOrDefault(emptyList())
        val nonSelf = raw.filter { it.packageName != packageName }
        val packagesWithNonSummary = nonSelf
            .filter { (it.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0 }
            .mapTo(HashSet()) { it.packageName }

        val visible = nonSelf
            .filter { sbn ->
                val isSummary = (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
                !isSummary || !packagesWithNonSummary.contains(sbn.packageName)
            }
            .sortedByDescending { it.postTime }

        val statusItems = visible.take(12).map { sbn ->
            val pkg = sbn.packageName.orEmpty()
            val extras = sbn.notification?.extras
            val title = (extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
                ?: extras?.getString("android.title")).orEmpty().trim()
            val lowerPkg = pkg.lowercase(Locale.ROOT)
            val isDeefit = lowerPkg.contains("deefit") ||
                lowerPkg.contains("qifit") ||
                lowerPkg.contains("watch")
            ActiveStatusNotification(
                key = sbn.key ?: "${pkg}_${sbn.id}_${sbn.postTime}",
                appPackage = pkg,
                title = title.ifBlank { pkg },
                iconBitmap = extractSmallIconBitmap(sbn),
                postTimeMs = sbn.postTime,
                isDeefitSource = isDeefit,
            )
        }
        WatchBridge.updateActiveStatusNotifications(
            items = statusItems,
            totalCount = visible.size,
            connected = true,
        )
        return visible
    }

    private fun extractSmallIconBitmap(sbn: StatusBarNotification): Bitmap? {
        return runCatching {
            val drawable = sbn.notification?.smallIcon?.loadDrawable(this)
                ?: run {
                    @Suppress("DEPRECATION")
                    val resId = sbn.notification?.icon ?: 0
                    if (resId != 0 && !sbn.packageName.isNullOrBlank()) {
                        packageManager.getDrawable(sbn.packageName, resId, null)
                    } else {
                        null
                    }
                }
                ?: return null
            val sizePx = 36
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(canvas)
            bmp
        }.getOrNull()
    }

    private fun processStatusBarNotification(sbn: StatusBarNotification, activeCount: Int) {
        val extras = sbn.notification?.extras ?: return
        val title = (extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?: extras.getString("android.title")).orEmpty().trim()
        val text = (
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_TEXT)
            )?.toString().orEmpty().trim()

        if (title.isEmpty() && text.isEmpty()) {
            WatchBridge.updateNotificationCount(activeCount)
            return
        }
        WatchBridge.ingestNotification(
            packageName = sbn.packageName.orEmpty(),
            title = title,
            text = text,
            activeCount = activeCount,
        )
    }
}
