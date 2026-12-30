package com.lockin.app

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

class QuestionReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        TimeGuard.syncAsync(c)
        Alarms.scheduleQuestion(c)
        Alarms.scheduleDailyUpdateCheck(c)
        if (Prefs.isVacationActive(c)) {
            (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(Notifier.ASK_ID)
            return
        }
        Notifier.askToday(c)
        GuardService.start(c)
    }
}

class AnswerReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val hol = i.getBooleanExtra("holiday", false)
        if (Prefs.setDay(c, hol)) {
            EventLog.add(c, if (hol) "Morning check: Holiday" else "Morning check: School Day")
            Toast.makeText(c, if (hol) "Today set to Holiday" else "Today set to School Day", Toast.LENGTH_SHORT).show()
        }
        (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(Notifier.ASK_ID)
        LockInTileService.requestUpdate(c)
        GuardService.start(c)
    }
}

class GraceLockReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (Prefs.isGraceActive(c)) {
            val savedSec = Prefs.graceRemainingSeconds(c)
            Discipline.recordGraceEndedEarlySeconds(c, savedSec)
        }
        Prefs.endGraceTimer(c)
        Notifier.cancelGraceTimer(c)
        EventLog.add(c, "Locked out exception apps early")
        LockInTileService.requestUpdate(c)
        FocusAccessibilityService.enforceNow()
        Toast.makeText(c, "All exception apps locked out.", Toast.LENGTH_SHORT).show()
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        TimeGuard.syncAsync(c, force = true)
        Alarms.scheduleQuestion(c)
        if (i.action == Intent.ACTION_BOOT_COMPLETED || i.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            GuardService.start(c)
            val n = Schedule.minutesNow(c)
            if (!Prefs.isAnswered(c) && !Prefs.isVacationActive(c) && n >= 285 && n < 1365) {
                Notifier.askToday(c)
            }
        }
    }
}

class UpdateCheckReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Alarms.scheduleDailyUpdateCheck(c)
        val pending = goAsync()
        AppUpdater.checkForUpdate(c.applicationContext, manual = false, force = true) { update, _ ->
            try {
                if (update != null) {
                    Notifier.notifyUpdateAvailable(c.applicationContext, update)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
