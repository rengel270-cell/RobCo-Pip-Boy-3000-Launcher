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
)

data class ActiveStatusNotification(
    val key: String,
    val appPackage: String,
    val title: String,
    val iconBitmap: Bitmap? = null,
    val postTimeMs: Long = 0L,
)

data class PipNotificationState(
    val connected: Boolean = false,
    val notificationCount: Int = 0,
    val lastNotificationTime: String? = null,
    val recentNotifications: List<InterceptedNotification> = emptyList(),
    val activeStatusNotifications: List<ActiveStatusNotification> = emptyList(),
    val activeStatusNotificationCount: Int = 0,
)

object PipNotificationBridge {
    private val _state = MutableStateFlow(PipNotificationState())
    val state: StateFlow<PipNotificationState> = _state.asStateFlow()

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
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val item = InterceptedNotification(
            id = "${System.currentTimeMillis()}_${packageName.hashCode()}",
            appPackage = packageName,
            title = title.ifBlank { packageName },
            text = text.ifBlank { "(Sin contenido)" },
            time = time,
        )

        _state.update { prev ->
            prev.copy(
                connected = true,
                notificationCount = activeCount,
                lastNotificationTime = time,
                recentNotifications = (listOf(item) + prev.recentNotifications).take(20),
            )
        }
    }
}

class PipNotificationService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        val active = syncActiveStatusNotifications()
        active.take(10).forEach { sbn ->
            processStatusBarNotification(sbn, active.size)
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        PipNotificationBridge.updateActiveStatusNotifications(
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
            ActiveStatusNotification(
                key = sbn.key ?: "${pkg}_${sbn.id}_${sbn.postTime}",
                appPackage = pkg,
                title = title.ifBlank { pkg },
                iconBitmap = extractSmallIconBitmap(sbn),
                postTimeMs = sbn.postTime,
            )
        }
        PipNotificationBridge.updateActiveStatusNotifications(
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
            PipNotificationBridge.updateNotificationCount(activeCount)
            return
        }
        PipNotificationBridge.ingestNotification(
            packageName = sbn.packageName.orEmpty(),
            title = title,
            text = text,
            activeCount = activeCount,
        )
    }
}
