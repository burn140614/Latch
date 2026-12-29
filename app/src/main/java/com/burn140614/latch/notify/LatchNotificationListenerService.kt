package com.burn140614.latch.notify

import android.app.Notification
import android.app.NotificationManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.burn140614.latch.core.EndReason
import com.burn140614.latch.core.InstalledApps
import com.burn140614.latch.core.SessionController

class LatchNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        connected = true
    }

    override fun onListenerDisconnected() {
        connected = false
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || !SessionController.isActive) return
        val session = SessionController.currentForNotifications() ?: return
        if (!session.options.autoDeactivate) return
        val pkg = sbn.packageName
        if (pkg == packageName) return
        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val category = notification.category
        val categoryHit = category == Notification.CATEGORY_CALL || category == Notification.CATEGORY_ALARM
        val appSelected = pkg in session.priorityApps
        if (!categoryHit && !appSelected) return

        // Ongoing service notifications are not fresh interruptions.
        if (!categoryHit && (notification.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0) return

        if (!categoryHit) {
            val channelId = notification.channelId
            if (!channelId.isNullOrBlank()) {
                val nm = getSystemService(NotificationManager::class.java)
                val channel = runCatching { nm?.getNotificationChannel(pkg, channelId) }.getOrNull()
                if (channel != null && channel.importance < NotificationManager.IMPORTANCE_DEFAULT) return
            }
        }

        val appLabel = InstalledApps.label(this, pkg)
        val title = notification.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val detail = when {
            category == Notification.CATEGORY_CALL -> "$appLabel: ${title.ifBlank { "incoming call" }}"
            category == Notification.CATEGORY_ALARM -> "$appLabel: ${title.ifBlank { "alarm" }}"
            else -> "$appLabel: ${title.ifBlank { "priority notification" }}"
        }
        SessionController.requestEnd(EndReason.NOTIFICATION, detail, auto = true)
    }

    companion object {
        @Volatile
        var connected: Boolean = false
            private set
    }
}
