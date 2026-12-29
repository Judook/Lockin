package com.lockin.app

import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Process
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Holds notifications intercepted from blocked apps during active study sessions,
 * caches their original PendingIntents & conversation shortcutIds for exact deep-linking,
 * and delivers them all at once when the session ends and break time begins.
 */
object NotificationBatcher {
    private const val PREF = "lockin_notif_batch"
    private const val KEY_HELD = "held_json"
    private const val KEY_DELIVERED = "delivered_json"
    private const val KEY_WAS_IN_SESSION = "was_in_session"
    private const val MAX_ITEMS = 80
    const val BATCH_NOTIF_ID = 40

    private val pendingIntents = ConcurrentHashMap<String, PendingIntent>()
    private val pendingIntentsByKey = ConcurrentHashMap<String, PendingIntent>()

    data class HeldNotif(
        val id: String,
        val pkg: String,
        val appName: String,
        val title: String,
        val text: String,
        val timeMs: Long,
        val shortcutId: String = ""
    )

    private fun sp(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    private fun fallbackKey(pkg: String, title: String): String = "$pkg|${title.trim().lowercase()}"

    @Synchronized
    fun hold(
        c: Context,
        pkg: String,
        appName: String,
        title: String,
        text: String,
        timeMs: Long,
        contentIntent: PendingIntent? = null,
        shortcutId: String = ""
    ) {
        val list = heldList(c).toMutableList()
        val dup = list.firstOrNull {
            it.pkg == pkg && it.title == title && it.text == text && kotlin.math.abs(timeMs - it.timeMs) < 3000L
        }
        if (dup != null) {
            if (contentIntent != null) {
                pendingIntents[dup.id] = contentIntent
                pendingIntentsByKey[fallbackKey(pkg, title)] = contentIntent
            }
            return
        }

        val id = UUID.randomUUID().toString()
        if (contentIntent != null) {
            pendingIntents[id] = contentIntent
            pendingIntentsByKey[fallbackKey(pkg, title)] = contentIntent
        }
        list.add(0, HeldNotif(id, pkg, appName, title, text, timeMs, shortcutId))
        val trimmed = if (list.size > MAX_ITEMS) {
            val dropped = list.subList(MAX_ITEMS, list.size)
            for (d in dropped) pendingIntents.remove(d.id)
            list.subList(0, MAX_ITEMS)
        } else {
            list
        }
        sp(c).edit().putString(KEY_HELD, encode(trimmed)).apply()
    }

    /**
     * Atomically captures the notification's PendingIntent BEFORE removing it from the delivered list,
     * fires it with Android 14+ background-activity-start allowance, falls back to LauncherApps conversation
     * shortcutId deep-link if available, and finally falls back to the app's launcher Intent.
     */
    fun openAndRemove(c: Context, item: HeldNotif) {
        val pi = pendingIntents.remove(item.id)
            ?: pendingIntentsByKey[fallbackKey(item.pkg, item.title)]
        removeDeliveredItem(c, item)
        launchDeepLink(c, item, pi)
    }

    fun openNotification(c: Context, item: HeldNotif) {
        val pi = pendingIntents.remove(item.id)
            ?: pendingIntentsByKey[fallbackKey(item.pkg, item.title)]
        launchDeepLink(c, item, pi)
    }

    private fun launchDeepLink(c: Context, item: HeldNotif, pi: PendingIntent?) {
        // 1. Primary: Original notification PendingIntent (with Android 14+ BAL opt-in)
        if (pi != null) {
            try {
                if (Build.VERSION.SDK_INT >= 34) {
                    val opts = ActivityOptions.makeBasic()
                        .setPendingIntentBackgroundActivityStartMode(
                            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                        )
                        .toBundle()
                    pi.send(c, 0, null, null, null, null, opts)
                } else {
                    pi.send()
                }
                return
            } catch (_: Exception) {
                // PendingIntent canceled or expired — try conversation shortcut next
            }
        }

        // 2. Secondary: Android conversation shortcutId (survives process restart for WhatsApp/Telegram/etc.)
        if (item.shortcutId.isNotEmpty()) {
            try {
                val la = c.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
                if (la != null && la.hasShortcutHostPermission()) {
                    la.startShortcut(item.pkg, item.shortcutId, null, null, Process.myUserHandle())
                    return
                }
            } catch (_: Exception) { }
        }

        // 3. Final fallback: Launch the app directly
        val launch = c.packageManager.getLaunchIntentForPackage(item.pkg)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try { c.startActivity(launch) } catch (_: Exception) { }
        }
    }

    @Synchronized
    fun heldList(c: Context): List<HeldNotif> = decode(sp(c).getString(KEY_HELD, "") ?: "")

    @Synchronized
    fun heldCount(c: Context): Int = heldList(c).size

    @Synchronized
    fun deliveredList(c: Context): List<HeldNotif> = decode(sp(c).getString(KEY_DELIVERED, "") ?: "")

    @Synchronized
    fun removeDeliveredItem(c: Context, target: HeldNotif) {
        pendingIntents.remove(target.id)
        val list = deliveredList(c).toMutableList()
        val idx = list.indexOfFirst {
            it.id == target.id ||
                (it.pkg == target.pkg && it.timeMs == target.timeMs && it.title == target.title && it.text == target.text)
        }
        if (idx >= 0) {
            list.removeAt(idx)
            sp(c).edit().putString(KEY_DELIVERED, encode(list)).apply()
        }
    }

    @Synchronized
    fun clearDelivered(c: Context) {
        val delivered = deliveredList(c)
        for (d in delivered) pendingIntents.remove(d.id)
        pendingIntentsByKey.clear()
        sp(c).edit().remove(KEY_DELIVERED).apply()
    }

    /**
     * Tracks session state transitions and delivers all held notifications
     * the instant an active study session (scheduled or instant) ends or a break begins.
     */
    @Synchronized
    fun tickTransition(c: Context) {
        val nowInSession = Prefs.inSession(c)
        val wasInSession = sp(c).getBoolean(KEY_WAS_IN_SESSION, false)
        if (wasInSession != nowInSession) {
            sp(c).edit().putBoolean(KEY_WAS_IN_SESSION, nowInSession).apply()
        }
        if (wasInSession && !nowInSession) {
            deliverBatch(c)
        }
    }

    @Synchronized
    fun deliverBatch(c: Context) {
        val held = heldList(c)
        if (held.isEmpty()) return

        val existingDelivered = deliveredList(c)
        val combined = (held + existingDelivered).take(MAX_ITEMS)
        sp(c).edit()
            .putString(KEY_DELIVERED, encode(combined))
            .remove(KEY_HELD)
            .apply()

        EventLog.add(c, "Delivered ${held.size} batched notification(s) at break")

        Notifier.channels(c)
        val openDigest = PendingIntent.getActivity(
            c, 4040,
            Intent(c, MainActivity::class.java).apply {
                putExtra("open_digest", true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val count = held.size
        val distinctApps = held.map { it.appName }.distinct()
        val summaryLine = if (distinctApps.size <= 3) {
            "From " + distinctApps.joinToString(", ")
        } else {
            "From ${distinctApps.take(3).joinToString(", ")} +${distinctApps.size - 3} more"
        }

        val inbox = Notification.InboxStyle()
            .setBigContentTitle("$count held notification${if (count == 1) "" else "s"} from study session")
            .setSummaryText("Tap to view all in LockIn")

        val tf = SimpleDateFormat("h:mm a", Locale.getDefault())
        for (item in held.take(7)) {
            val content = when {
                item.title.isNotEmpty() && item.text.isNotEmpty() -> "${item.title}: ${item.text}"
                item.title.isNotEmpty() -> item.title
                item.text.isNotEmpty() -> item.text
                else -> "New notification"
            }
            inbox.addLine("${item.appName} (${tf.format(Date(item.timeMs))}) — $content")
        }
        if (count > 7) {
            inbox.addLine("+ ${count - 7} more — tap to view all")
        }

        val n = Notification.Builder(c, Notifier.CH_SESSION)
            .setSmallIcon(R.drawable.ic_notif_lock)
            .setColor(Prefs.accentColor(c))
            .setContentTitle("Break Time — $count held notification${if (count == 1) "" else "s"}")
            .setContentText(summaryLine)
            .setStyle(inbox)
            .setContentIntent(openDigest)
            .setAutoCancel(true)
            .build()

        (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(BATCH_NOTIF_ID, n)
    }

    private fun encode(list: List<HeldNotif>): String {
        val arr = JSONArray()
        for (n in list) {
            arr.put(
                JSONObject()
                    .put("id", n.id)
                    .put("pkg", n.pkg)
                    .put("app", n.appName)
                    .put("title", n.title)
                    .put("text", n.text)
                    .put("ts", n.timeMs)
                    .put("sc", n.shortcutId)
            )
        }
        return arr.toString()
    }

    private fun decode(raw: String): List<HeldNotif> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<HeldNotif>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val pkg = o.optString("pkg", "")
                val title = o.optString("title", "")
                val ts = o.optLong("ts", 0L)
                val id = o.optString("id", "").ifEmpty { "${pkg}_${ts}_${title.hashCode()}" }
                out.add(
                    HeldNotif(
                        id = id,
                        pkg = pkg,
                        appName = o.optString("app", "App"),
                        title = title,
                        text = o.optString("text", ""),
                        timeMs = ts,
                        shortcutId = o.optString("sc", "")
                    )
                )
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }
}
