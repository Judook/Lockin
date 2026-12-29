package com.lockin.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager

object Notifier {
    const val ASK_ID = 10
    const val BREAK_ID = 24
    const val DISTRACT_ID = 25
    const val GRACE_ID = 26
    const val PRE_SESSION_ID = 27
    const val UPDATE_ID = 28

    const val CH_ASK = "ask_v2"
    const val CH_SESSION = "session_v2"
    const val CH_NUDGE = "nudge_v2"
    const val CH_GUARD = "guard"
    const val CH_UPDATES = "updates_v1"

    fun channels(c: Context) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        nm.createNotificationChannel(
            NotificationChannel(CH_ASK, "Daily morning schedule check", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Morning prompt with School Day and Holiday buttons."
                setSound(soundUri, audioAttrs)
                enableVibration(true)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_SESSION, "Study & break alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Alerts when a study window starts, approaches, grace timer runs, or break time begins."
                setSound(soundUri, audioAttrs)
                enableVibration(true)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_NUDGE, "Study discipline alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Distraction alerts and study check-ins."
                setSound(soundUri, audioAttrs)
                enableVibration(true)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_GUARD, "Backup monitor (Accessibility off)", NotificationManager.IMPORTANCE_MIN).apply {
                setShowBadge(false)
                description = "Used only when Accessibility service is disabled."
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_UPDATES, "App updates", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Daily notification when a newer LockIn release is available on GitHub."
                setSound(soundUri, audioAttrs)
                enableVibration(true)
            }
        )
        // Clean up legacy silent/old channels
        for (old in listOf("control", "ask", "session", "nudge")) {
            try { nm.deleteNotificationChannel(old) } catch (_: Exception) { }
        }
    }

    private fun openAppIntent(c: Context, reqCode: Int): PendingIntent =
        PendingIntent.getActivity(
            c, reqCode, Intent(c, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun answer(c: Context, holiday: Boolean): PendingIntent {
        val i = Intent(c, AnswerReceiver::class.java).putExtra("holiday", holiday)
        return PendingIntent.getBroadcast(
            c, if (holiday) 11 else 12, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Daily morning prompt with School Day & Holiday action buttons directly on the notification. */
    fun askToday(c: Context) {
        if (Prefs.isVacationActive(c) || Prefs.isAnswered(c)) return
        channels(c)
        val body = "Tap School Day or Holiday below to apply today's study timetable."
        val schoolAction = Notification.Action.Builder(null, "School Day", answer(c, false)).build()
        val holidayAction = Notification.Action.Builder(null, "Holiday", answer(c, true)).build()
        val n = Notification.Builder(c, CH_ASK)
            .setSmallIcon(R.drawable.ic_notif_lock)
            .setColor(Prefs.accentColor(c))
            .setContentTitle("Good morning — School day or Holiday?")
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(openAppIntent(c, 13))
            .setAutoCancel(true)
            .addAction(schoolAction)
            .addAction(holidayAction)
            .build()
        (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(ASK_ID, n)
    }

    /** Quiet 5-minute heads-up before the next scheduled study window begins. */
    fun notifyPreSessionWarning(c: Context, startMin: Int, minsUntil: Int) {
        if (Prefs.isVacationActive(c)) return
        channels(c)
        val minWord = if (minsUntil == 1) "1 minute" else "$minsUntil minutes"
        val body = "Next study window begins at ${Schedule.fmt(startMin)}. Wrap up what you're doing."
        val n = Notification.Builder(c, CH_SESSION)
            .setSmallIcon(R.drawable.ic_notif_lock)
            .setColor(Prefs.accentColor(c))
            .setContentTitle("Study Session in $minWord")
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(openAppIntent(c, 17))
            .setAutoCancel(true)
            .setTimeoutAfter(maxOf(60_000L, minsUntil.toLong() * 60_000L))
            .build()
        (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(PRE_SESSION_ID, n)
    }

    fun cancelPreSessionWarning(c: Context) {
        (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(PRE_SESSION_ID)
    }

    /** Live 10-minute countdown notification for exception apps with a Lock Out Now action button. */
    fun notifyGraceTimer(c: Context, untilMs: Long) {
        channels(c)
        val remainingMs = maxOf(1000L, untilMs - TimeGuard.nowMillis(c))
        val wallUntilMs = System.currentTimeMillis() + remainingMs
        val lockPi = PendingIntent.getBroadcast(
            c, 2601, Intent(c, GraceLockReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val lockAction = Notification.Action.Builder(null, "Lock Out Now", lockPi).build()
        val body = "Finish your game or task. Exception apps will be locked out automatically when the timer ends."
        val n = Notification.Builder(c, CH_SESSION)
            .setSmallIcon(R.drawable.ic_notif_lock)
            .setColor(Prefs.accentColor(c))
            .setContentTitle("Exception Apps — 10-Min Grace Timer")
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(openAppIntent(c, 16))
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setWhen(wallUntilMs)
            .setTimeoutAfter(remainingMs)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(lockAction)
            .build()
        (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(GRACE_ID, n)
    }

    fun cancelGraceTimer(c: Context) {
        (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(GRACE_ID)
    }

    fun notifyBreakStarted(c: Context) {
        if (Prefs.isVacationActive(c)) return
        channels(c)
        val nx = Schedule.next(c, Prefs.isHoliday(c))
        val body = if (nx != null) {
            "Study window complete. Take a proper break — next session starts at ${Schedule.fmt(nx.first)}."
        } else {
            "Study window complete. All scheduled sessions for today are done."
        }
        val n = Notification.Builder(c, CH_SESSION)
            .setSmallIcon(R.drawable.ic_notif_lock)
            .setColor(Prefs.accentColor(c))
            .setContentTitle("Break Time")
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(openAppIntent(c, 14))
            .setAutoCancel(true)
            .setTimeoutAfter(900000L)
            .build()
        (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(BREAK_ID, n)
    }

    fun notifyDistracted(c: Context) {
        channels(c)
        val n = Notification.Builder(c, CH_NUDGE)
            .setSmallIcon(R.drawable.ic_notif_lock)
            .setColor(Prefs.accentColor(c))
            .setContentTitle("LockIn")
            .setContentText("Go study, you distracted!")
            .setContentIntent(openAppIntent(c, 15))
            .setAutoCancel(true)
            .setTimeoutAfter(300000L)
            .build()
        (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(DISTRACT_ID, n)
    }

    /** Sends a notification with a "Download Update" action button when a newer GitHub Release is found. */
    fun notifyUpdateAvailable(c: Context, info: AppUpdater.ReleaseInfo) {
        channels(c)
        val dlIntent = Intent(c, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra("trigger_update_download", true)
        }
        val dlPi = PendingIntent.getActivity(
            c, 2801, dlIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val dlAction = Notification.Action.Builder(null, "Download Update", dlPi).build()
        val body = "${info.releaseName} is ready to download and install in-place."
        val n = Notification.Builder(c, CH_UPDATES)
            .setSmallIcon(R.drawable.ic_notif_lock)
            .setColor(Prefs.accentColor(c))
            .setContentTitle("Update Available — ${info.tagName}")
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(dlPi)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .addAction(dlAction)
            .build()
        (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(UPDATE_ID, n)
    }

    fun cancelUpdateAvailable(c: Context) {
        (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(UPDATE_ID)
    }
}
