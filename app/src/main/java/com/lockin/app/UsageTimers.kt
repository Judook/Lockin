package com.lockin.app

import android.content.Context
import org.json.JSONObject

/**
 * Daily App Timers & Website Timers.
 * Tracks foreground usage per configured app/website each day (resets automatically at midnight via TimeGuard).
 * Once a daily limit is reached, the app or website is blocked for the rest of the day (paused during Vacation Mode).
 */
object UsageTimers {
    private const val PREF = "lockin_usage_timers"
    private const val KEY_APP_LIMITS = "app_limits_json"
    private const val KEY_WEB_LIMITS = "web_limits_json"
    private const val KEY_USAGE_DAY = "usage_ymd"
    private const val KEY_APP_USED_SEC = "app_used_sec_json"
    private const val KEY_WEB_USED_SEC = "web_used_sec_json"

    private val pendingAppMs = HashMap<String, Long>()
    private val pendingWebMs = HashMap<String, Long>()

    private fun sp(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    @Synchronized
    private fun ensureToday(c: Context) {
        val today = Prefs.todayYmd(c)
        val p = sp(c)
        if (p.getInt(KEY_USAGE_DAY, 0) != today) {
            pendingAppMs.clear()
            pendingWebMs.clear()
            p.edit()
                .putInt(KEY_USAGE_DAY, today)
                .remove(KEY_APP_USED_SEC)
                .remove(KEY_WEB_USED_SEC)
                .apply()
        }
    }

    private fun loadIntMap(c: Context, key: String): MutableMap<String, Int> {
        val raw = sp(c).getString(key, "") ?: ""
        val out = LinkedHashMap<String, Int>()
        if (raw.isBlank()) return out
        try {
            val o = JSONObject(raw)
            val it = o.keys()
            while (it.hasNext()) {
                val k = it.next()
                val v = o.optInt(k, 0)
                if (k.isNotBlank() && v > 0) out[k] = v
            }
        } catch (_: Exception) { }
        return out
    }

    private fun saveIntMap(c: Context, key: String, map: Map<String, Int>) {
        val o = JSONObject()
        for ((k, v) in map) {
            if (k.isNotBlank() && v > 0) o.put(k, v)
        }
        sp(c).edit().putString(key, o.toString()).apply()
    }

    // --- App Timers (limit in minutes) ---

    @Synchronized
    fun appTimers(c: Context): Map<String, Int> = loadIntMap(c, KEY_APP_LIMITS)

    @Synchronized
    fun setAppTimer(c: Context, pkg: String, limitMin: Int) {
        if (pkg.isBlank()) return
        val map = loadIntMap(c, KEY_APP_LIMITS)
        val clamped = limitMin.coerceIn(1, 720)
        map[pkg] = clamped
        saveIntMap(c, KEY_APP_LIMITS, map)
    }

    @Synchronized
    fun removeAppTimer(c: Context, pkg: String) {
        val map = loadIntMap(c, KEY_APP_LIMITS)
        map.remove(pkg)
        saveIntMap(c, KEY_APP_LIMITS, map)
    }

    @Synchronized
    fun replaceAllAppTimers(c: Context, map: Map<String, Int>) {
        val cleaned = LinkedHashMap<String, Int>()
        for ((k, v) in map) {
            if (k.isNotBlank() && v in 1..720) cleaned[k] = v
        }
        saveIntMap(c, KEY_APP_LIMITS, cleaned)
    }

    // --- Website Timers (limit in minutes) ---

    @Synchronized
    fun websiteTimers(c: Context): Map<String, Int> = loadIntMap(c, KEY_WEB_LIMITS)

    @Synchronized
    fun setWebsiteTimer(c: Context, rawSite: String, limitMin: Int): String? {
        val norm = Prefs.normalizeWebsite(rawSite)
        if (!norm.contains(".") || norm.contains(" ")) return null
        val map = loadIntMap(c, KEY_WEB_LIMITS)
        map[norm] = limitMin.coerceIn(1, 720)
        saveIntMap(c, KEY_WEB_LIMITS, map)
        return norm
    }

    @Synchronized
    fun removeWebsiteTimer(c: Context, rawSite: String) {
        val norm = Prefs.normalizeWebsite(rawSite)
        val map = loadIntMap(c, KEY_WEB_LIMITS)
        map.remove(norm)
        map.remove(rawSite)
        saveIntMap(c, KEY_WEB_LIMITS, map)
    }

    @Synchronized
    fun replaceAllWebsiteTimers(c: Context, map: Map<String, Int>) {
        val cleaned = LinkedHashMap<String, Int>()
        for ((k, v) in map) {
            val norm = Prefs.normalizeWebsite(k)
            if (norm.contains(".") && !norm.contains(" ") && v in 1..720) {
                cleaned[norm] = v
            }
        }
        saveIntMap(c, KEY_WEB_LIMITS, cleaned)
    }

    // --- Usage Accumulation ---

    @Synchronized
    fun addAppUsageMs(c: Context, pkg: String, dtMs: Long) {
        if (dtMs <= 0L || pkg.isBlank()) return
        ensureToday(c)
        val limits = loadIntMap(c, KEY_APP_LIMITS)
        if (pkg !in limits) return
        val acc = (pendingAppMs[pkg] ?: 0L) + dtMs
        val wholeSec = (acc / 1000L).toInt()
        if (wholeSec >= 1) {
            pendingAppMs[pkg] = acc - wholeSec * 1000L
            val used = loadIntMap(c, KEY_APP_USED_SEC)
            used[pkg] = (used[pkg] ?: 0) + wholeSec
            saveIntMap(c, KEY_APP_USED_SEC, used)
        } else {
            pendingAppMs[pkg] = acc
        }
    }

    @Synchronized
    fun addWebsiteUsageMs(c: Context, rule: String, dtMs: Long) {
        if (dtMs <= 0L || rule.isBlank()) return
        ensureToday(c)
        val norm = Prefs.normalizeWebsite(rule)
        val limits = loadIntMap(c, KEY_WEB_LIMITS)
        if (norm !in limits) return
        val acc = (pendingWebMs[norm] ?: 0L) + dtMs
        val wholeSec = (acc / 1000L).toInt()
        if (wholeSec >= 1) {
            pendingWebMs[norm] = acc - wholeSec * 1000L
            val used = loadIntMap(c, KEY_WEB_USED_SEC)
            used[norm] = (used[norm] ?: 0) + wholeSec
            saveIntMap(c, KEY_WEB_USED_SEC, used)
        } else {
            pendingWebMs[norm] = acc
        }
    }

    @Synchronized
    fun appUsedSeconds(c: Context, pkg: String): Int {
        ensureToday(c)
        val base = loadIntMap(c, KEY_APP_USED_SEC)[pkg] ?: 0
        val extra = ((pendingAppMs[pkg] ?: 0L) / 1000L).toInt()
        return base + extra
    }

    @Synchronized
    fun websiteUsedSeconds(c: Context, rule: String): Int {
        ensureToday(c)
        val norm = Prefs.normalizeWebsite(rule)
        val base = loadIntMap(c, KEY_WEB_USED_SEC)[norm] ?: 0
        val extra = ((pendingWebMs[norm] ?: 0L) / 1000L).toInt()
        return base + extra
    }

    fun formatUsed(sec: Int): String {
        val m = sec / 60
        val s = sec % 60
        return when {
            m >= 60 -> "${m / 60}h ${m % 60}m"
            m > 0 -> "${m}m"
            s > 0 -> "${s}s"
            else -> "0m"
        }
    }

    // --- Enforcement Checks ---

    @Synchronized
    fun isAppLimitExceeded(c: Context, pkg: String): Boolean {
        if (Prefs.isVacationActive(c)) return false
        ensureToday(c)
        val limitMin = loadIntMap(c, KEY_APP_LIMITS)[pkg] ?: return false
        return appUsedSeconds(c, pkg) >= limitMin * 60
    }

    @Synchronized
    fun allTimedWebsites(c: Context): Set<String> = loadIntMap(c, KEY_WEB_LIMITS).keys.toSet()

    @Synchronized
    fun exceededWebsites(c: Context): Set<String> {
        if (Prefs.isVacationActive(c)) return emptySet()
        ensureToday(c)
        val limits = loadIntMap(c, KEY_WEB_LIMITS)
        if (limits.isEmpty()) return emptySet()
        val used = loadIntMap(c, KEY_WEB_USED_SEC)
        val out = HashSet<String>()
        for ((site, limitMin) in limits) {
            val u = (used[site] ?: 0) + ((pendingWebMs[site] ?: 0L) / 1000L).toInt()
            if (u >= limitMin * 60) out.add(site)
        }
        return out
    }

    @Synchronized
    fun hasAnyTimers(c: Context): Boolean =
        loadIntMap(c, KEY_APP_LIMITS).isNotEmpty() || loadIntMap(c, KEY_WEB_LIMITS).isNotEmpty()

    // --- JSON Backup Helpers ---

    fun exportAppTimersJson(c: Context): JSONObject {
        val o = JSONObject()
        for ((k, v) in appTimers(c)) o.put(k, v)
        return o
    }

    fun exportWebsiteTimersJson(c: Context): JSONObject {
        val o = JSONObject()
        for ((k, v) in websiteTimers(c)) o.put(k, v)
        return o
    }

    fun importAppTimersJson(c: Context, o: JSONObject) {
        val map = LinkedHashMap<String, Int>()
        val it = o.keys()
        while (it.hasNext()) {
            val k = it.next()
            val v = o.optInt(k, 0)
            if (k.isNotBlank() && v in 1..720) map[k] = v
        }
        replaceAllAppTimers(c, map)
    }

    fun importWebsiteTimersJson(c: Context, o: JSONObject) {
        val map = LinkedHashMap<String, Int>()
        val it = o.keys()
        while (it.hasNext()) {
            val k = it.next()
            val v = o.optInt(k, 0)
            if (k.isNotBlank() && v in 1..720) map[k] = v
        }
        replaceAllWebsiteTimers(c, map)
    }
}
