package com.example.system

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.example.PipNotificationService

object NotificationAccessHelper {
    fun isEnabled(context: Context): Boolean {
        val flat = runCatching {
            Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners",
            )
        }.getOrNull()
        val expected = ComponentName(context, PipNotificationService::class.java).flattenToString()
        val matchedSecure = flat
            ?.split(":")
            ?.any { it.equals(expected, ignoreCase = true) || it.contains(context.packageName, ignoreCase = true) }
            ?: false

        if (matchedSecure) return true

        return runCatching {
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
        }.getOrDefault(false)
    }

    fun openSettingsIntent(context: Context): Boolean {
        return runCatching {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
