package com.lockin.app

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/**
 * Full settings & data backup/restore as a single portable .json file.
 * Strictly backwards-compatible with all earlier LockIn backup versions (v1–v7+).
 */
object BackupManager {
    private const val CURRENT_BACKUP_VERSION = 9

    fun exportToJson(c: Context): String {
        val root = JSONObject()
        root.put("app", "LockIn")
        root.put("backupVersion", CURRENT_BACKUP_VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        root.put("fontKey", Prefs.fontKey(c))
        root.put("accentColor", Prefs.accentColor(c))
        root.put("hueShift", Prefs.hueShiftEnabled(c))
        root.put("animationsEnabled", Prefs.animationsEnabled(c))
        root.put("autoRedirect", Prefs.autoRedirectEnabled(c))
        root.put("notifBatching", Prefs.notifBatchingEnabled(c))
        root.put("extendedBypass12h", Prefs.extendedBypassEnabled(c))
        root.put("graceTimerEnabled", Prefs.graceTimerEnabled(c))
        root.put("permissionsEverCompleted", Prefs.permissionsEverCompleted(c))
        root.put("preSessionWarning", Prefs.preSessionWarningEnabled(c))
        root.put("allowlistMode", Prefs.allowlistModeEnabled(c))
        root.put("countdownEnabled", Prefs.countdownEnabled(c))
        root.put("countdownLabel", Prefs.countdownLabel(c))
        root.put("countdownYmd", Prefs.countdownYmd(c))
        root.put("countdownNote", Prefs.countdownNote(c))
        root.put("defaultStudyApp", Prefs.defaultStudyApp(c))
        root.put("vacationStart", Prefs.vacationStart(c))
        root.put("vacationEnd", Prefs.vacationEnd(c))

        root.put("schoolSchedule", encodeSchedule(Schedule.windows(c, false)))
        root.put("holidaySchedule", encodeSchedule(Schedule.windows(c, true)))
        root.put("extraBreaksSchool", encodeExtraBreaks(Schedule.extraBreaks(c, false)))
        root.put("extraBreaksHoliday", encodeExtraBreaks(Schedule.extraBreaks(c, true)))
        root.put("blockedApps", JSONArray(Prefs.blocked(c).sorted()))
        root.put("allowlistApps", JSONArray(Prefs.allowlistApps(c).sorted()))
        root.put("graceApps", JSONArray(Prefs.graceApps(c).sorted()))
        root.put("approvedApps", JSONArray(Prefs.approved(c).sorted()))
        root.put("blockedWebsites", JSONArray(Prefs.blockedWebsites(c).sorted()))
        root.put("alwaysBlockedWebsites", JSONArray(Prefs.alwaysBlockedWebsites(c).sorted()))
        root.put("cleanStudyDays", JSONArray(Prefs.cleanStudyDays(c).sorted()))
        root.put("bypassDays", JSONArray(Prefs.bypassDays(c).sorted()))
        root.put("dailyDiscipline", Discipline.exportDailyJson(c))
        root.put("appTimers", UsageTimers.exportAppTimersJson(c))
        root.put("websiteTimers", UsageTimers.exportWebsiteTimersJson(c))
        root.put("eventLog", JSONArray(EventLog.list(c)))

        return root.toString(2)
    }

    fun writeToUri(c: Context, uri: Uri): Boolean {
        return try {
            val json = exportToJson(c)
            c.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: return false
            EventLog.add(c, "Exported settings backup (.json)")
            true
        } catch (_: Exception) {
            false
        }
    }

    fun restoreFromUri(c: Context, uri: Uri): Boolean {
        return try {
            val raw = c.contentResolver.openInputStream(uri)?.use { inp ->
                inp.bufferedReader(Charsets.UTF_8).readText()
            } ?: return false

            val root = JSONObject(raw)
            // Backwards-compatible: every field is optional and validated independently
            try {
                if (root.has("fontKey")) {
                    val fk = root.optString("fontKey", "times")
                    val validKey = if (UiTheme.fonts.any { it.key == fk }) fk else "times"
                    Prefs.setFontKey(c, validKey)
                }
            } catch (_: Exception) { }

            try {
                if (root.has("accentColor")) {
                    Prefs.setAccentColor(c, root.optInt("accentColor", Prefs.DEFAULT_ACCENT))
                }
            } catch (_: Exception) { }

            try {
                if (root.has("hueShift")) {
                    val hs = root.optBoolean("hueShift", false)
                    Prefs.setHueShiftEnabled(c, hs)
                    if (hs) Prefs.setHueShiftStartMs(c, System.currentTimeMillis())
                }
            } catch (_: Exception) { }

            try {
                if (root.has("animationsEnabled")) {
                    Prefs.setAnimationsEnabled(c, root.optBoolean("animationsEnabled", true))
                }
            } catch (_: Exception) { }

            try {
                if (root.has("autoRedirect")) {
                    Prefs.setAutoRedirectEnabled(c, root.optBoolean("autoRedirect", true))
                }
            } catch (_: Exception) { }

            try {
                if (root.has("notifBatching")) {
                    Prefs.setNotifBatchingEnabled(c, root.optBoolean("notifBatching", true))
                }
            } catch (_: Exception) { }

            try {
                if (root.has("extendedBypass12h")) {
                    Prefs.setExtendedBypassEnabled(c, root.optBoolean("extendedBypass12h", false))
                }
            } catch (_: Exception) { }

            try {
                if (root.has("graceTimerEnabled")) {
                    Prefs.setGraceTimerEnabled(c, root.optBoolean("graceTimerEnabled", true))
                }
            } catch (_: Exception) { }

            try {
                if (root.has("permissionsEverCompleted")) {
                    Prefs.setPermissionsEverCompleted(c, root.optBoolean("permissionsEverCompleted", false))
                }
            } catch (_: Exception) { }

            try {
                if (root.has("preSessionWarning")) {
                    Prefs.setPreSessionWarningEnabled(c, root.optBoolean("preSessionWarning", true))
                }
            } catch (_: Exception) { }

            try {
                if (root.has("allowlistMode")) {
                    Prefs.setAllowlistModeEnabled(c, root.optBoolean("allowlistMode", false))
                }
            } catch (_: Exception) { }

            try {
                if (root.has("countdownEnabled") || root.has("countdownLabel") || root.has("countdownYmd") || root.has("countdownNote")) {
                    Prefs.setCountdown(
                        c,
                        enabled = root.optBoolean("countdownEnabled", false),
                        label = root.optString("countdownLabel", ""),
                        ymd = root.optInt("countdownYmd", 0),
                        note = root.optString("countdownNote", "")
                    )
                }
            } catch (_: Exception) { }

            try {
                if (root.has("defaultStudyApp")) {
                    Prefs.setDefaultStudyApp(c, root.optString("defaultStudyApp", ""))
                }
            } catch (_: Exception) { }

            try {
                if (root.has("vacationStart") || root.has("vacationEnd")) {
                    val vs = root.optInt("vacationStart", 0)
                    val ve = root.optInt("vacationEnd", 0)
                    if (vs > 0 && ve >= vs) Prefs.setVacation(c, vs, ve) else Prefs.clearVacation(c)
                }
            } catch (_: Exception) { }

            try {
                root.optJSONArray("schoolSchedule")?.let {
                    Schedule.saveWindows(c, false, decodeSchedule(it))
                }
            } catch (_: Exception) { }

            try {
                root.optJSONArray("holidaySchedule")?.let {
                    Schedule.saveWindows(c, true, decodeSchedule(it))
                }
            } catch (_: Exception) { }

            try {
                root.optJSONArray("extraBreaksSchool")?.let {
                    Schedule.saveExtraBreaks(c, false, decodeExtraBreaks(it))
                }
            } catch (_: Exception) { }

            try {
                root.optJSONArray("extraBreaksHoliday")?.let {
                    Schedule.saveExtraBreaks(c, true, decodeExtraBreaks(it))
                }
            } catch (_: Exception) { }

            try {
                root.optJSONArray("blockedApps")?.let {
                    Prefs.setBlocked(c, decodeStringSet(it))
                }
            } catch (_: Exception) { }

            try {
                root.optJSONArray("allowlistApps")?.let {
                    Prefs.setAllowlistApps(c, decodeStringSet(it))
                }
            } catch (_: Exception) { }

            try {
                root.optJSONArray("graceApps")?.let {
                    Prefs.setGraceApps(c, decodeStringSet(it))
                }
            } catch (_: Exception) { }

            try {
                root.optJSONArray("approvedApps")?.let {
                    Prefs.setApproved(c, decodeStringSet(it))
                }
            } catch (_: Exception) { }

            try {
                root.optJSONArray("blockedWebsites")?.let {
                    Prefs.setBlockedWebsites(c, decodeStringSet(it))
                }
            } catch (_: Exception) { }

            try {
                root.optJSONArray("alwaysBlockedWebsites")?.let {
                    Prefs.setAlwaysBlockedWebsites(c, decodeStringSet(it))
                }
            } catch (_: Exception) { }

            try {
                root.optJSONArray("cleanStudyDays")?.let {
                    Prefs.setCleanStudyDays(c, decodeStringSet(it))
                }
            } catch (_: Exception) { }

            try {
                root.optJSONArray("bypassDays")?.let {
                    Prefs.setBypassDays(c, decodeStringSet(it))
                }
            } catch (_: Exception) { }

            try {
                root.optJSONObject("dailyDiscipline")?.let {
                    Discipline.importDailyJson(c, it)
                }
            } catch (_: Exception) { }

            try {
                root.optJSONObject("appTimers")?.let {
                    UsageTimers.importAppTimersJson(c, it)
                }
            } catch (_: Exception) { }

            try {
                root.optJSONObject("websiteTimers")?.let {
                    UsageTimers.importWebsiteTimersJson(c, it)
                }
            } catch (_: Exception) { }

            try {
                root.optJSONArray("eventLog")?.let { arr ->
                    val entries = ArrayList<String>()
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i, "")
                        if (s.isNotBlank()) entries.add(s)
                    }
                    EventLog.replaceAll(c, entries)
                }
            } catch (_: Exception) { }

            LockInWidgets.updateAll(c)
            EventLog.add(c, "Restored settings from backup (.json)")
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun encodeSchedule(list: List<Pair<Int, Int>>): JSONArray {
        val arr = JSONArray()
        for ((s, e) in list) {
            arr.put(JSONObject().put("start", s).put("end", e))
        }
        return arr
    }

    private fun decodeSchedule(arr: JSONArray): List<Pair<Int, Int>> {
        val out = ArrayList<Pair<Int, Int>>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val s = o.optInt("start", -1)
            val e = o.optInt("end", -1)
            if (s in 0..1439 && e in 1..1440 && s < e) out.add(s to e)
        }
        return out
    }

    private fun encodeExtraBreaks(list: List<Schedule.ExtraBreak>): JSONArray {
        val arr = JSONArray()
        for (eb in list) {
            arr.put(
                JSONObject()
                    .put("windowStart", eb.windowStart)
                    .put("windowEnd", eb.windowEnd)
                    .put("durationMin", eb.durationMin)
            )
        }
        return arr
    }

    private fun decodeExtraBreaks(arr: JSONArray): List<Schedule.ExtraBreak> {
        val out = ArrayList<Schedule.ExtraBreak>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val s = o.optInt("windowStart", -1)
            val e = o.optInt("windowEnd", -1)
            val d = o.optInt("durationMin", -1)
            if (s in 0..1439 && e in 1..1440 && s < e && d in 1..180) {
                out.add(Schedule.ExtraBreak(s, e, d))
            }
        }
        return out
    }

    private fun decodeStringSet(arr: JSONArray): Set<String> {
        val out = HashSet<String>()
        for (i in 0 until arr.length()) {
            val s = arr.optString(i, "")
            if (s.isNotBlank()) out.add(s)
        }
        return out
    }
}
