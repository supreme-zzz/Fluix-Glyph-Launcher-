package com.fluix.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object NotificationBadgeStore {
    private val _counts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val counts: StateFlow<Map<String, Int>> = _counts.asStateFlow()

    fun updateFromNotifications(notifications: Array<StatusBarNotification>?) {
        if (notifications == null) {
            _counts.value = emptyMap()
            return
        }
        val map = mutableMapOf<String, Int>()
        for (sbn in notifications) {
            if (sbn.isOngoing) continue
            val pkg = sbn.packageName ?: continue
            if (pkg == "android" || pkg == "com.android.systemui") continue
            map[pkg] = (map[pkg] ?: 0) + 1
        }
        _counts.value = map
    }

    fun isListenerEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val cn = ComponentName(context, FluixNotificationListener::class.java).flattenToString()
        return enabled.split(':').any { it.equals(cn, ignoreCase = true) }
    }

    fun openListenerSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }
}

class FluixNotificationListener : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        runCatching { NotificationBadgeStore.updateFromNotifications(activeNotifications) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        runCatching { NotificationBadgeStore.updateFromNotifications(activeNotifications) }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        runCatching { NotificationBadgeStore.updateFromNotifications(activeNotifications) }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        NotificationBadgeStore.updateFromNotifications(null)
    }
}
