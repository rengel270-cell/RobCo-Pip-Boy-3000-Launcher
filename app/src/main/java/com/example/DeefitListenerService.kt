package com.example

import android.app.Notification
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

data class PipBoyWatchData(
    val connected: Boolean = false,
    val lastMessage: String = "ESPERANDO DEEFIT PRO...",
    val notificationCount: Int = 0,
    val stepsText: String = "--",
    val heartRateText: String = "--",
    val watchBatteryText: String = "--%",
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

    fun clearNotifications() {
        _state.update {
            it.copy(
                notificationCount = 0,
                recentNotifications = emptyList(),
                lastMessage = "AVISOS LIMPIADOS",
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
        val combined = "$title $text"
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

        val parsedBpm = extractNumber(combined, listOf("bpm", "lpm", "pulso", "ritmo", "heart"))
            ?.toIntOrNull()?.takeIf { it in 35..220 }
        val parsedSteps = extractNumber(combined, listOf("pasos", "steps"))
            ?.toIntOrNull()?.takeIf { it in 1..200_000 }
        val parsedKcal = Regex("""(\d{1,5})\s*(?:kcal|calor[ií]as|cal\b)""", RegexOption.IGNORE_CASE)
            .find(combined)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..20_000 }
        val parsedDistKm = Regex("""(\d+(?:[.,]\d+)?)\s*(km|m\b)""", RegexOption.IGNORE_CASE)
            .find(combined)?.let { match ->
                val raw = match.groupValues[1].replace(',', '.').toFloatOrNull()
                val unit = match.groupValues[2].lowercase(Locale.ROOT)
                if (raw != null) if (unit == "km") raw else raw / 1000f else null
            }?.takeIf { it in 0.01f..300f }
        val parsedWatchBattery = if (isWatchApp) {
            Regex("""(?:bat(?:er[ií]a|tery)?|nivel|carga|reloj|watch)\D{0,10}(\d{1,3})\s*%""", RegexOption.IGNORE_CASE)
                .find(combined)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it in 0..100 }
                ?: Regex("""(\d{1,3})\s*%""").find(combined)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    ?.takeIf { it in 0..100 && !combined.contains("spo2", ignoreCase = true) }
        } else {
            null
        }
        val spo2Match = Regex("""(?:spo2|ox[ií]geno|o2)\D{0,6}(\d{2,3})\s*%?""", RegexOption.IGNORE_CASE).find(combined)
            ?: Regex("""(\d{2,3})\s*%\s*(?:spo2|o2)""", RegexOption.IGNORE_CASE).find(combined)
        val bpMatch = Regex("""(\d{2,3})\s*/\s*(\d{2,3})\s*(?:mmhg)?""", RegexOption.IGNORE_CASE).find(combined)

        val parsedSpo2 = spo2Match?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it in 70..100 }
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

        val formattedWatchMsg = "$title: $text".trim(' ', ':').ifBlank { "SYNC ACTIVO" }

        _state.update { prev ->
            prev.copy(
                connected = prev.connected || isWatchApp,
                notificationCount = activeCount,
                lastMessage = if (isWatchApp) formattedWatchMsg else prev.lastMessage,
                stepsText = parsedSteps?.toString() ?: prev.stepsText,
                heartRateText = parsedBpm?.toString() ?: prev.heartRateText,
                watchBatteryText = parsedWatchBattery?.let { "$it%" } ?: prev.watchBatteryText,
                lastSyncTime = if (isWatchApp || parsedBpm != null || parsedSpo2 != null || parsedSteps != null) time else prev.lastSyncTime,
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

    private fun extractNumber(source: String, keywords: List<String>): String? {
        val lower = source.lowercase(Locale.ROOT)
        if (keywords.none { lower.contains(it) }) return null
        return Regex("""\d{2,6}""").find(source)?.value
    }
}

class DeefitListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        val active = runCatching { activeNotifications }.getOrNull()
        WatchBridge.setConnected(connected = true, activeCount = active?.size ?: 0)
        active?.take(10)?.forEach { sbn ->
            processStatusBarNotification(sbn, active.size)
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        WatchBridge.setConnected(connected = false, activeCount = 0)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return
        val count = runCatching { activeNotifications?.size ?: 0 }.getOrDefault(0)
        if (sbn.packageName == packageName) {
            WatchBridge.updateNotificationCount(count)
            return
        }
        processStatusBarNotification(sbn, count)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        val count = runCatching { activeNotifications?.size ?: 0 }.getOrDefault(0)
        WatchBridge.updateNotificationCount(count)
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
