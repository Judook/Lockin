package com.lockin.app

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Intercepts and holds notifications from blocked apps (or non-allowlisted apps in Allowlist Mode)
 * during active study sessions, preserving each notification's contentIntent and shortcutId for exact deep-linking.
 */
class FocusNotificationListener : NotificationListenerService() {
    companion object {
        @Volatile var connected = false
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        connected = true
        if (Prefs.inSession(this) && Prefs.notifBatchingEnabled(this)) {
            try {
                activeNotifications?.forEach { sbn ->
                    if (shouldIntercept(sbn)) {
                        intercept(sbn)
                    }
                }
            } catch (_: Exception) { }
        }
    }

    override fun onListenerDisconnected() {
        connected = false
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (!Prefs.notifBatchingEnabled(this)) return
        if (!Prefs.inSession(this)) return
        if (shouldIntercept(sbn)) {
            intercept(sbn)
        }
    }

    private fun shouldIntercept(sbn: StatusBarNotification): Boolean {
        val pkg = sbn.packageName ?: return false
        if (pkg == packageName) return false
        if (!Prefs.isAppBlockedNow(this, pkg)) return false
        if (sbn.isOngoing) return false
        val flags = sbn.notification?.flags ?: 0
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return false
        if ((flags and Notification.FLAG_FOREGROUND_SERVICE) != 0) return false
        return true
    }

    private fun intercept(sbn: StatusBarNotification) {
        try {
            val pkg = sbn.packageName ?: return
            val notif = sbn.notification
            val extras = notif?.extras
            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim() ?: ""
            val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim() ?: ""
            val normalText = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim() ?: ""
            val body = if (bigText.isNotEmpty()) bigText else normalText

            val appName = try {
                val ai = packageManager.getApplicationInfo(pkg, 0)
                packageManager.getApplicationLabel(ai).toString()
            } catch (_: Exception) {
                pkg
            }

            NotificationBatcher.hold(
                this,
                pkg = pkg,
                appName = appName,
                title = title,
                text = body,
                timeMs = if (sbn.postTime > 0L) sbn.postTime else System.currentTimeMillis(),
                contentIntent = notif?.contentIntent,
                shortcutId = notif?.shortcutId ?: ""
            )
            cancelNotification(sbn.key)
        } catch (_: Exception) { }
    }
}
