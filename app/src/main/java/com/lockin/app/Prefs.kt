package com.lockin.app

import android.content.Context
import android.content.Intent
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object Prefs {
    const val MAX_WEEKLY_BYPASSES = 5
    const val BYPASS_DURATION_MS = 30L * 60L * 1000L
    const val EXTENDED_BYPASS_DURATION_MS = 12L * 60L * 60L * 1000L // 12 hours
    const val QUICK_BREAK_DURATION_MS = 2L * 60L * 1000L // 2 minutes
    const val QUICK_BREAK_COOLDOWN_MS = 60L * 60L * 1000L // 1 per hour
    const val GRACE_DURATION_MS = 10L * 60L * 1000L // 10-minute grace timer for exception apps
    const val DEFAULT_ACCENT = 0xFF7FA37C.toInt() // Matte Sage Green

    private fun sp(c: Context) = c.getSharedPreferences("focus", Context.MODE_PRIVATE)

    private fun today(c: Context): String {
        val cal = TimeGuard.calendarNow(c)
        return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
    }

    fun todayYmd(c: Context): Int {
        val cal = TimeGuard.calendarNow(c)
        return cal.get(Calendar.YEAR) * 10000 + (cal.get(Calendar.MONTH) + 1) * 100 + cal.get(Calendar.DAY_OF_MONTH)
    }

    fun todayYmd(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) * 10000 + (cal.get(Calendar.MONTH) + 1) * 100 + cal.get(Calendar.DAY_OF_MONTH)
    }

    fun fmtYmd(ymd: Int): String {
        if (ymd <= 0) return ""
        val y = ymd / 10000
        val m = (ymd % 10000) / 100
        val d = ymd % 100
        val cal = Calendar.getInstance().apply { set(y, m - 1, d, 0, 0, 0) }
        return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(cal.time)
    }

    private fun weekKey(c: Context): String {
        val cal = TimeGuard.calendarNow(c).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
        }
        return "${cal.weekYear}-W${cal.get(Calendar.WEEK_OF_YEAR)}"
    }

    fun isAnswered(c: Context) = sp(c).getString("day", "") == today(c)
    fun isHoliday(c: Context) = isAnswered(c) && sp(c).getBoolean("holiday", false)

    // --- Vacation Mode (inclusive start..end date range in YYYYMMDD) ---

    fun vacationStart(c: Context): Int = sp(c).getInt("vac_start", 0)
    fun vacationEnd(c: Context): Int = sp(c).getInt("vac_end", 0)

    fun setVacation(c: Context, startYmd: Int, endYmd: Int) {
        sp(c).edit().putInt("vac_start", startYmd).putInt("vac_end", endYmd).apply()
    }

    fun clearVacation(c: Context) {
        sp(c).edit().putInt("vac_start", 0).putInt("vac_end", 0).apply()
    }

    fun isVacationActive(c: Context): Boolean {
        val s = vacationStart(c)
        val e = vacationEnd(c)
        if (s <= 0 || e < s) return false
        val t = todayYmd(c)
        return t in s..e
    }

    fun hasUpcomingOrActiveVacation(c: Context): Boolean {
        val s = vacationStart(c)
        val e = vacationEnd(c)
        if (s <= 0 || e < s) return false
        return todayYmd(c) <= e
    }

    // --- Instant Focus Session (can be cancelled with 1 click; scheduled sessions cannot) ---

    fun instantSessionUntil(c: Context): Long = sp(c).getLong("instant_until", 0L)

    fun isInstantSessionActive(c: Context): Boolean = TimeGuard.nowMillis(c) < instantSessionUntil(c)

    fun instantRemainingMinutes(c: Context): Int {
        val rem = instantSessionUntil(c) - TimeGuard.nowMillis(c)
        if (rem <= 0L) return 0
        return ((rem + 59999L) / 60000L).toInt()
    }

    fun startInstantSession(c: Context, minutes: Int) {
        val now = TimeGuard.nowMillis(c)
        val until = now + minutes.toLong() * 60000L
        sp(c).edit().putLong("instant_until", until).apply()
        Discipline.recordInstantIntervalStart(c, now, until)
        Discipline.recordSessionTouch(c)
    }

    fun cancelInstantSession(c: Context) {
        val now = TimeGuard.nowMillis(c)
        sp(c).edit().putLong("instant_until", 0L).apply()
        Discipline.recordInstantIntervalEnd(c, now)
    }

    // --- Extra Breaks (one-time per day within each Extra Break's configured time window) ---

    fun extraBreakUntil(c: Context): Long = sp(c).getLong("extra_break_until", 0L)

    fun isExtraBreakActive(c: Context): Boolean = TimeGuard.nowMillis(c) < extraBreakUntil(c)

    fun extraBreakRemainingSeconds(c: Context): Int {
        val rem = extraBreakUntil(c) - TimeGuard.nowMillis(c)
        if (rem <= 0L) return 0
        return (rem / 1000L).toInt()
    }

    fun extraBreakRemainingMinutes(c: Context): Int {
        val rem = extraBreakUntil(c) - TimeGuard.nowMillis(c)
        if (rem <= 0L) return 0
        return ((rem + 59999L) / 60000L).toInt()
    }

    fun isExtraBreakUsedToday(c: Context, breakKey: String): Boolean {
        val used = sp(c).getStringSet("eb_used_" + today(c), emptySet()) ?: emptySet()
        return breakKey in used
    }

    fun activateExtraBreak(c: Context, eb: Schedule.ExtraBreak): Boolean {
        val k = eb.key()
        if (isExtraBreakUsedToday(c, k)) return false
        val usedKey = "eb_used_" + today(c)
        val nextUsed = HashSet<String>(sp(c).getStringSet(usedKey, emptySet()) ?: emptySet())
        nextUsed.add(k)
        val until = TimeGuard.nowMillis(c) + eb.durationMin.toLong() * 60_000L
        sp(c).edit()
            .putStringSet(usedKey, nextUsed)
            .putLong("extra_break_until", until)
            .apply()
        return true
    }

    fun cancelExtraBreak(c: Context) {
        sp(c).edit().putLong("extra_break_until", 0L).apply()
    }

    // --- Quick 2-Minute Break (1 per hour via Settings, requires 2 confirmation questions) ---

    fun quickBreakUntil(c: Context): Long = sp(c).getLong("quick_break_until", 0L)

    fun quickBreakLastUsed(c: Context): Long = sp(c).getLong("quick_break_last_used", 0L)

    fun isQuickBreakActive(c: Context): Boolean = TimeGuard.nowMillis(c) < quickBreakUntil(c)

    fun quickBreakRemainingSeconds(c: Context): Int {
        val rem = quickBreakUntil(c) - TimeGuard.nowMillis(c)
        if (rem <= 0L) return 0
        return ((rem + 999L) / 1000L).toInt()
    }

    fun quickBreakRemainingLabel(c: Context): String {
        val sec = quickBreakRemainingSeconds(c)
        val m = sec / 60
        val s = sec % 60
        return if (m > 0) "${m}m ${s}s" else "${s}s"
    }

    fun canUseQuickBreak(c: Context): Boolean {
        if (isQuickBreakActive(c)) return false
        val now = TimeGuard.nowMillis(c)
        val last = quickBreakLastUsed(c)
        return last <= 0L || (now - last >= QUICK_BREAK_COOLDOWN_MS)
    }

    fun quickBreakCooldownMinutes(c: Context): Int {
        val last = quickBreakLastUsed(c)
        if (last <= 0L) return 0
        val rem = QUICK_BREAK_COOLDOWN_MS - (TimeGuard.nowMillis(c) - last)
        if (rem <= 0L) return 0
        return ((rem + 59999L) / 60000L).toInt()
    }

    fun activateQuickBreak(c: Context): Boolean {
        if (!canUseQuickBreak(c)) return false
        val now = TimeGuard.nowMillis(c)
        sp(c).edit()
            .putLong("quick_break_last_used", now)
            .putLong("quick_break_until", now + QUICK_BREAK_DURATION_MS)
            .apply()
        Discipline.recordQuickBreak(c)
        return true
    }

    fun cancelQuickBreak(c: Context) {
        sp(c).edit().putLong("quick_break_until", 0L).apply()
    }

    // --- Separate Allowlist Mode (only allowlisted apps + system essentials permitted during focus) ---

    fun allowlistModeEnabled(c: Context): Boolean = sp(c).getBoolean("allowlist_mode", false)

    fun setAllowlistModeEnabled(c: Context, enabled: Boolean) {
        sp(c).edit().putBoolean("allowlist_mode", enabled).apply()
    }

    fun allowlistApps(c: Context): MutableSet<String> =
        HashSet<String>(sp(c).getStringSet("allowlist_apps", emptySet()) ?: emptySet<String>())

    fun setAllowlistApps(c: Context, s: Set<String>) {
        sp(c).edit().putStringSet("allowlist_apps", HashSet<String>(s)).apply()
    }

    // --- Exception Apps (10-minute grace timer when a scheduled study window begins) ---

    fun graceApps(c: Context): MutableSet<String> =
        HashSet<String>(sp(c).getStringSet("grace_apps", emptySet()) ?: emptySet<String>())

    fun setGraceApps(c: Context, s: Set<String>) {
        sp(c).edit().putStringSet("grace_apps", HashSet<String>(s)).apply()
    }

    fun graceTimerEnabled(c: Context): Boolean = sp(c).getBoolean("grace_timer_enabled", true)

    fun setGraceTimerEnabled(c: Context, enabled: Boolean) {
        sp(c).edit().putBoolean("grace_timer_enabled", enabled).apply()
        if (!enabled) endGraceTimer(c)
    }

    fun graceUntil(c: Context): Long = sp(c).getLong("grace_until", 0L)

    fun isGraceActive(c: Context): Boolean = graceTimerEnabled(c) && TimeGuard.nowMillis(c) < graceUntil(c)

    fun graceRemainingSeconds(c: Context): Int {
        val rem = graceUntil(c) - TimeGuard.nowMillis(c)
        if (rem <= 0L) return 0
        return ((rem + 999L) / 1000L).toInt()
    }

    fun graceRemainingLabel(c: Context): String {
        val sec = graceRemainingSeconds(c)
        val m = sec / 60
        val s = sec % 60
        return if (m > 0) "${m}m ${s}s" else "${s}s"
    }

    fun startGraceTimer(c: Context): Long {
        val until = TimeGuard.nowMillis(c) + GRACE_DURATION_MS
        sp(c).edit().putLong("grace_until", until).apply()
        return until
    }

    fun endGraceTimer(c: Context) {
        sp(c).edit().putLong("grace_until", 0L).apply()
    }

    fun checkAndClearExpiredGrace(c: Context): Boolean {
        val until = graceUntil(c)
        if (until > 0L && TimeGuard.nowMillis(c) >= until) {
            endGraceTimer(c)
            return true
        }
        return false
    }

    /** True if the app should be actively blocked right now (honors Allowlist Mode + 10-min grace timer). */
    fun isAppBlockedNow(c: Context, pkg: String): Boolean {
        if (pkg in safePkgs(c)) return false
        val restricted = if (allowlistModeEnabled(c)) {
            pkg !in allowlistApps(c)
        } else {
            pkg in blocked(c)
        }
        if (!restricted) return false
        if (isGraceActive(c) && pkg in graceApps(c)) return false
        return true
    }

    // --- Customizable Exam Countdown (displayed live on BlockActivity) ---

    fun countdownEnabled(c: Context): Boolean = sp(c).getBoolean("countdown_enabled", false)
    fun countdownLabel(c: Context): String = sp(c).getString("countdown_label", "") ?: ""
    fun countdownYmd(c: Context): Int = sp(c).getInt("countdown_ymd", 0)
    fun countdownNote(c: Context): String = sp(c).getString("countdown_note", "") ?: ""

    fun setCountdown(c: Context, enabled: Boolean, label: String, ymd: Int, note: String) {
        sp(c).edit()
            .putBoolean("countdown_enabled", enabled)
            .putString("countdown_label", label.trim())
            .putInt("countdown_ymd", ymd)
            .putString("countdown_note", note.trim())
            .apply()
    }

    fun countdownDaysLeft(c: Context): Int? {
        val ymd = countdownYmd(c)
        if (ymd <= 0) return null
        val y = ymd / 10000
        val m = (ymd % 10000) / 100
        val d = ymd % 100
        val target = Calendar.getInstance().apply {
            set(y, m - 1, d, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = TimeGuard.calendarNow(c).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffMs = target.timeInMillis - now.timeInMillis
        return Math.round(diffMs.toDouble() / 86_400_000.0).toInt()
    }

    fun countdownHeadline(c: Context): String? {
        if (!countdownEnabled(c)) return null
        val days = countdownDaysLeft(c) ?: return null
        val label = countdownLabel(c)
        return when {
            days > 1 -> if (label.isNotEmpty()) "$days days left  •  $label" else "$days days left"
            days == 1 -> if (label.isNotEmpty()) "1 day left  •  $label" else "1 day left"
            days == 0 -> if (label.isNotEmpty()) "Today  •  $label" else "Target day is today"
            else -> if (label.isNotEmpty()) label else null
        }
    }

    // --- 7-Day Consistency Tracking (clean study days vs emergency bypass days) ---

    fun cleanStudyDays(c: Context): MutableSet<String> =
        HashSet<String>(sp(c).getStringSet("clean_study_days", emptySet()) ?: emptySet<String>())

    fun setCleanStudyDays(c: Context, days: Set<String>) {
        val trimmed = days.filter { it.length == 8 && it.all { ch -> ch.isDigit() } }.sorted().takeLast(90).toSet()
        sp(c).edit().putStringSet("clean_study_days", HashSet<String>(trimmed)).apply()
    }

    fun bypassDays(c: Context): MutableSet<String> =
        HashSet<String>(sp(c).getStringSet("bypass_days", emptySet()) ?: emptySet<String>())

    fun setBypassDays(c: Context, days: Set<String>) {
        val trimmed = days.filter { it.length == 8 && it.all { ch -> ch.isDigit() } }.sorted().takeLast(90).toSet()
        sp(c).edit().putStringSet("bypass_days", HashSet<String>(trimmed)).apply()
    }

    fun markStudyDayCompleted(c: Context) {
        val set = cleanStudyDays(c)
        set.add(todayYmd(c).toString())
        setCleanStudyDays(c, set)
    }

    fun markBypassDay(c: Context) {
        val set = bypassDays(c)
        set.add(todayYmd(c).toString())
        setBypassDays(c, set)
    }

    /** Returns 7 (dayLetter, state) pairs ending today: 2 = clean focus day, 1 = bypass used, 0 = none. */
    fun last7DaysConsistency(c: Context): List<Pair<String, Int>> {
        val clean = cleanStudyDays(c)
        val bypassed = bypassDays(c)
        val letters = arrayOf("S", "M", "T", "W", "T", "F", "S")
        val out = ArrayList<Pair<String, Int>>(7)
        for (offset in 6 downTo 0) {
            val cal = TimeGuard.calendarNow(c)
            cal.add(Calendar.DAY_OF_YEAR, -offset)
            val ymd = (cal.get(Calendar.YEAR) * 10000 + (cal.get(Calendar.MONTH) + 1) * 100 + cal.get(Calendar.DAY_OF_MONTH)).toString()
            val dow = cal.get(Calendar.DAY_OF_WEEK) - 1
            val letter = letters[dow.coerceIn(0, 6)]
            val state = when {
                ymd in bypassed -> 1
                ymd in clean -> 2
                else -> 0
            }
            out.add(letter to state)
        }
        return out
    }

    /** Consecutive clean focus days (study completed, zero emergency bypasses). */
    fun cleanStreakDays(c: Context): Int {
        val clean = cleanStudyDays(c)
        val bypassed = bypassDays(c)
        var streak = 0
        for (offset in 0..89) {
            val cal = TimeGuard.calendarNow(c)
            cal.add(Calendar.DAY_OF_YEAR, -offset)
            val ymd = (cal.get(Calendar.YEAR) * 10000 + (cal.get(Calendar.MONTH) + 1) * 100 + cal.get(Calendar.DAY_OF_MONTH)).toString()
            if (ymd in bypassed) break
            if (ymd in clean) {
                streak++
            } else if (offset == 0) {
                // Today hasn't completed a study window yet; check from yesterday
                continue
            } else {
                break
            }
        }
        return streak
    }

    // --- Pre-Session 5-Minute Warning ---

    fun preSessionWarningEnabled(c: Context): Boolean = sp(c).getBoolean("pre_session_warning", true)

    fun setPreSessionWarningEnabled(c: Context, enabled: Boolean) {
        sp(c).edit().putBoolean("pre_session_warning", enabled).apply()
    }

    // --- Early Session Start (ending a normal break gap early to start the next scheduled session immediately) ---

    fun earlySessionUntilMs(c: Context): Long = sp(c).getLong("early_session_until", 0L)

    fun earlySessionTargetMin(c: Context): Int = sp(c).getInt("early_session_target_min", 0)

    fun isEarlySessionActive(c: Context): Boolean =
        !isVacationActive(c) && TimeGuard.nowMillis(c) < earlySessionUntilMs(c)

    fun startEarlySession(c: Context, nextStartMin: Int, nextEndMin: Int): Int {
        val cal = TimeGuard.calendarNow(c).apply {
            set(Calendar.HOUR_OF_DAY, nextStartMin / 60)
            set(Calendar.MINUTE, nextStartMin % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMs = TimeGuard.nowMillis(c)
        val savedSec = ((cal.timeInMillis - nowMs) / 1000L).toInt().coerceAtLeast(0)
        if (savedSec <= 0) return 0
        val untilMs = maxOf(nowMs + 60_000L, cal.timeInMillis)
        sp(c).edit()
            .putLong("early_session_until", untilMs)
            .putInt("early_session_target_min", nextEndMin)
            .putString("early_started_win", "${todayYmd(c)}_${nextStartMin}")
            .apply()
        Discipline.recordNormalBreakEndedEarlySeconds(c, "${todayYmd(c)}_${nextStartMin}", savedSec)
        return ((savedSec + 30) / 60).coerceAtLeast(1)
    }

    fun consumeEarlyStartedWindow(c: Context, startMin: Int): Boolean {
        val expected = "${todayYmd(c)}_${startMin}"
        val stored = sp(c).getString("early_started_win", "") ?: ""
        if (stored == expected) {
            sp(c).edit().remove("early_started_win").apply()
            return true
        }
        return false
    }

    /** True when inside a scheduled timetable window or an early-started session (and not on vacation). */
    fun inScheduledSession(c: Context) =
        !isVacationActive(c) && (Schedule.current(c, isHoliday(c)) != null || isEarlySessionActive(c))

    /** True whenever locked by either a scheduled window or an active instant focus session (ignoring breaks/bypass). */
    fun inRawSession(c: Context) = inScheduledSession(c) || isInstantSessionActive(c)

    /**
     * True when blocking & restrictions should actively enforce.
     * False during ALL break times: normal breaks, Vacation Mode, Emergency Bypass, Extra Breaks, and Quick 2-Min Breaks.
     */
    fun inSession(c: Context) =
        !isQuickBreakActive(c) && (
            (inScheduledSession(c) && !isBypassActive(c) && !isExtraBreakActive(c)) ||
                isInstantSessionActive(c)
        )

    /** Once answered for today (School Day or Holiday), day mode is locked for the rest of the day. */
    fun setDay(c: Context, holiday: Boolean): Boolean {
        if (isAnswered(c)) return false
        sp(c).edit().putString("day", today(c)).putBoolean("holiday", holiday).apply()
        return true
    }

    // --- Emergency Bypass (5 per week, 30 min default or 12 hours when enabled in Settings) ---

    fun extendedBypassEnabled(c: Context): Boolean = sp(c).getBoolean("extended_bypass_12h", false)

    fun setExtendedBypassEnabled(c: Context, enabled: Boolean) {
        sp(c).edit().putBoolean("extended_bypass_12h", enabled).apply()
    }

    fun bypassesUsedThisWeek(c: Context): Int = sp(c).getInt("bypass_wk_" + weekKey(c), 0)

    fun bypassesRemainingThisWeek(c: Context): Int =
        maxOf(0, MAX_WEEKLY_BYPASSES - bypassesUsedThisWeek(c))

    fun bypassUntil(c: Context): Long = sp(c).getLong("bypass_until", 0L)

    fun isBypassActive(c: Context): Boolean = TimeGuard.nowMillis(c) < bypassUntil(c)

    fun bypassRemainingSeconds(c: Context): Int {
        val rem = bypassUntil(c) - TimeGuard.nowMillis(c)
        if (rem <= 0L) return 0
        return (rem / 1000L).toInt()
    }

    fun bypassRemainingMinutes(c: Context): Int {
        val rem = bypassUntil(c) - TimeGuard.nowMillis(c)
        if (rem <= 0L) return 0
        return ((rem + 59999L) / 60000L).toInt()
    }

    fun bypassRemainingLabel(c: Context): String {
        val m = bypassRemainingMinutes(c)
        return if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m"
    }

    fun isActiveBypass12h(c: Context): Boolean = sp(c).getBoolean("bypass_active_12h", false)

    fun activateBypass(c: Context, is12h: Boolean = false): Boolean {
        val used = bypassesUsedThisWeek(c)
        if (used >= MAX_WEEKLY_BYPASSES) return false
        val dur = if (is12h) EXTENDED_BYPASS_DURATION_MS else BYPASS_DURATION_MS
        val until = TimeGuard.nowMillis(c) + dur
        sp(c).edit()
            .putInt("bypass_wk_" + weekKey(c), used + 1)
            .putLong("bypass_until", until)
            .putBoolean("bypass_active_12h", is12h)
            .apply()
        markBypassDay(c)
        Discipline.recordBypass(c, is12h)
        return true
    }

    fun cancelBypass(c: Context) {
        sp(c).edit()
            .putLong("bypass_until", 0L)
            .putBoolean("bypass_active_12h", false)
            .apply()
    }

    // --- Block Screen, Notifications & Animations Settings ---

    fun notifBatchingEnabled(c: Context): Boolean = sp(c).getBoolean("notif_batching", true)

    fun setNotifBatchingEnabled(c: Context, enabled: Boolean) {
        sp(c).edit().putBoolean("notif_batching", enabled).apply()
    }

    fun autoRedirectEnabled(c: Context): Boolean = sp(c).getBoolean("auto_redirect", true)

    fun setAutoRedirectEnabled(c: Context, enabled: Boolean) {
        sp(c).edit().putBoolean("auto_redirect", enabled).apply()
    }

    fun animationsEnabled(c: Context): Boolean = sp(c).getBoolean("animations_enabled", true)

    fun setAnimationsEnabled(c: Context, enabled: Boolean) {
        sp(c).edit().putBoolean("animations_enabled", enabled).apply()
    }

    fun permissionsEverCompleted(c: Context): Boolean = sp(c).getBoolean("perms_ever_completed", false)
    fun tutorialPrompted(c: Context): Boolean = sp(c).getBoolean("tutorial_prompted", false)
    fun setTutorialPrompted(c: Context, done: Boolean) {
        sp(c).edit().putBoolean("tutorial_prompted", done).apply()
    }

    fun setPermissionsEverCompleted(c: Context, completed: Boolean) {
        sp(c).edit().putBoolean("perms_ever_completed", completed).apply()
    }

    fun defaultStudyApp(c: Context): String = sp(c).getString("default_study_app", "") ?: ""

    fun setDefaultStudyApp(c: Context, pkg: String) {
        sp(c).edit().putString("default_study_app", pkg).apply()
    }

    fun resolveStudyAppPkg(c: Context): String? {
        val configured = defaultStudyApp(c)
        if (configured.isNotEmpty() && c.packageManager.getLaunchIntentForPackage(configured) != null) {
            return configured
        }
        return approved(c).firstOrNull { c.packageManager.getLaunchIntentForPackage(it) != null }
    }

    // --- Appearance preferences (font + accent color + Hue Shift origin) ---

    fun fontKey(c: Context): String = sp(c).getString("font_key", "times") ?: "times"

    fun setFontKey(c: Context, key: String) {
        sp(c).edit().putString("font_key", key).apply()
    }

    fun accentColor(c: Context): Int = sp(c).getInt("accent_color", DEFAULT_ACCENT)

    fun setAccentColor(c: Context, color: Int) {
        sp(c).edit().putInt("accent_color", color).apply()
    }

    fun hueShiftEnabled(c: Context): Boolean = sp(c).getBoolean("hue_shift", false)

    fun setHueShiftEnabled(c: Context, enabled: Boolean) {
        sp(c).edit().putBoolean("hue_shift", enabled).apply()
    }

    fun hueShiftStartMs(c: Context): Long = sp(c).getLong("hue_shift_start_ms", 0L)

    fun setHueShiftStartMs(c: Context, ms: Long) {
        sp(c).edit().putLong("hue_shift_start_ms", ms).apply()
    }

    // --- Blocked Websites (across all browsers & Android WebView; optional Always-Block during breaks) ---

    fun normalizeWebsite(raw: String): String {
        var s = raw.trim().lowercase()
        if (s.startsWith("https://")) s = s.removePrefix("https://")
        if (s.startsWith("http://")) s = s.removePrefix("http://")
        if (s.startsWith("//")) s = s.removePrefix("//")
        if (s.startsWith("*.")) s = s.removePrefix("*.")
        s = s.substringBefore("?").substringBefore("#")
        val slash = s.indexOf('/')
        var host = if (slash >= 0) s.substring(0, slash) else s
        val path = if (slash >= 0) s.substring(slash + 1).trimEnd('/') else ""
        host = host.substringBefore(":").trim('.')
        if (host.startsWith("www.")) host = host.removePrefix("www.")
        host = host.trim('.')
        return if (path.isNotEmpty()) "$host/$path" else host
    }

    fun blockedWebsites(c: Context): MutableSet<String> =
        HashSet<String>(sp(c).getStringSet("blocked_websites", emptySet()) ?: emptySet<String>())

    fun setBlockedWebsites(c: Context, sites: Set<String>) {
        val cleaned = sites.map { normalizeWebsite(it) }.filter { it.contains(".") && !it.contains(" ") }.toSet()
        // Keep alwaysBlockedWebsites a clean subset of blockedWebsites
        val always = alwaysBlockedWebsites(c).filter { it in cleaned }.toSet()
        sp(c).edit()
            .putStringSet("blocked_websites", HashSet<String>(cleaned))
            .putStringSet("always_blocked_websites", HashSet<String>(always))
            .apply()
    }

    fun alwaysBlockedWebsites(c: Context): MutableSet<String> =
        HashSet<String>(sp(c).getStringSet("always_blocked_websites", emptySet()) ?: emptySet<String>())

    fun setAlwaysBlockedWebsites(c: Context, sites: Set<String>) {
        val cleaned = sites.map { normalizeWebsite(it) }.filter { it.contains(".") && !it.contains(" ") }.toSet()
        val all = blockedWebsites(c)
        all.addAll(cleaned)
        sp(c).edit()
            .putStringSet("blocked_websites", HashSet<String>(all))
            .putStringSet("always_blocked_websites", HashSet<String>(cleaned))
            .apply()
    }

    // --- Blocked & Approved Apps ---

    fun blocked(c: Context): MutableSet<String> =
        HashSet<String>(sp(c).getStringSet("blocked", emptySet()) ?: emptySet<String>())

    fun setBlocked(c: Context, s: Set<String>) {
        val ed = sp(c).edit().putStringSet("blocked", HashSet<String>(s))
        if (!allowlistModeEnabled(c)) {
            val grace = graceApps(c).filter { it in s }.toSet()
            ed.putStringSet("grace_apps", HashSet<String>(grace))
        }
        ed.apply()
    }

    fun addBlock(c: Context) {
        val k = "blk_" + today(c)
        sp(c).edit().putInt(k, sp(c).getInt(k, 0) + 1).apply()
        Discipline.recordBlock(c)
    }
    fun blocksToday(c: Context) = sp(c).getInt("blk_" + today(c), 0)

    /** First run only: pre-tick well-known distraction apps that are installed. */
    fun seed(c: Context, installed: Set<String>) {
        if (sp(c).getBoolean("seeded", false)) return
        val known = listOf(
            "com.google.android.youtube", "com.instagram.android", "com.facebook.katana",
            "com.facebook.lite", "com.snapchat.android", "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill", "com.twitter.android", "com.netflix.mediaclient",
            "com.reddit.frontpage", "in.startv.hotstar", "com.amazon.avod.thirdpartyclient",
            "com.discord"
        )
        val s = blocked(c)
        for (p in known) if (p in installed) s.add(p)
        setBlocked(c, s)
        sp(c).edit().putBoolean("seeded", true).apply()
    }

    fun approved(c: Context): MutableSet<String> =
        HashSet<String>(sp(c).getStringSet("approved", emptySet()) ?: emptySet<String>())
    fun setApproved(c: Context, s: Set<String>) {
        sp(c).edit().putStringSet("approved", HashSet<String>(s)).apply()
    }

    /** First run: tick Marks JEE & NEET Prep, NEXORA JEE, MyExams if installed (matched by app name). */
    fun seedApproved(c: Context, apps: List<Pair<String, String>>) {
        if (sp(c).getBoolean("apprSeeded", false)) return
        val s = approved(c)
        for (a in apps) {
            val l = a.second.lowercase()
            val n = l.replace(" ", "")
            if ((l.contains("marks") && (l.contains("jee") || l.contains("neet"))) || l.contains("nexora jee") || n.contains("myexams")) s.add(a.first)
        }
        setApproved(c, s)
        sp(c).edit().putBoolean("apprSeeded", true).apply()
    }

    /** Apps that can never be blocked (settings, launcher, dialer, installer, this app). */
    fun safePkgs(c: Context): Set<String> {
        val s = hashSetOf(
            c.packageName, "android", "com.android.settings", "com.android.systemui",
            "com.android.dialer", "com.google.android.dialer", "com.android.phone",
            "com.android.emergency", "com.android.packageinstaller",
            "com.google.android.packageinstaller", "com.android.permissioncontroller",
            "com.google.android.permissioncontroller"
        )
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        for (r in c.packageManager.queryIntentActivities(home, 0)) s.add(r.activityInfo.packageName)
        return s
    }
}
