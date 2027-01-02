package com.lockin.app

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.PowerManager
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/**
 * Automatic study-discipline & 12-month score engine.
 * Driven by tick() from FocusAccessibilityService / GuardService and backed by TimeGuard.
 *
 * Daily score (0..100) is computed automatically from real behavior:
 *  - Approved study app foreground time during focus windows (+)
 *  - Early locks (ending bypasses, extra/quick breaks, or grace timers early) (+)
 *  - Emergency bypasses used (heavy -)
 *  - Quick 2-minute breaks used (mild-moderate -)
 *  - Distractions blocked (mild -)
 *  - Unapproved app foreground time during focus windows (mild -)
 */
object Discipline {
    data class ScorePoint(val timeMs: Long, val score: Int)

    data class DayStats(
        val ymd: String,
        val approvedMin: Int,
        val unapprovedMin: Int,
        val bypasses: Int,
        val quickBreaks: Int,
        val earlyLocks: Int,
        val blocks: Int,
        val sessions: Int,
        val savedBreakMin: Int = 0,
        val penaltyRecovery: Int = 0,
        val savedBreakSec: Int = savedBreakMin * 60,
        val bypassPenaltyPts: Int = -1,
        val bypassMaxRecovery: Int = -1,
        val instantStudyMin: Int = 0,
        val wrongMcqCount: Int = 0
    ) {
        fun hasActivity(): Boolean =
            sessions > 0 || approvedMin > 0 || instantStudyMin > 0 || bypasses > 0 || quickBreaks > 0 || earlyLocks > 0 || savedBreakMin > 0 || savedBreakSec > 0 || blocks > 0 || wrongMcqCount > 0

        private fun approvedStudyPoints(min: Int): Int {
            if (min <= 0) return 0
            var rem = min
            var pts = 0
            val t1 = minOf(rem, 50)   // Pts 1..10:  5 min/pt
            pts += t1 / 5
            rem -= t1
            if (rem <= 0) return pts
            val t2 = minOf(rem, 60)   // Pts 11..20: 6 min/pt (110m reaches 80 -> 100 normally)
            pts += t2 / 6
            rem -= t2
            if (rem <= 0) return pts
            val t3 = minOf(rem, 80)   // Pts 21..30: 8 min/pt (slower recovery after losses)
            pts += t3 / 8
            rem -= t3
            if (rem <= 0) return pts
            val t4 = minOf(rem, 100)  // Pts 31..40: 10 min/pt
            pts += t4 / 10
            rem -= t4
            if (rem <= 0) return pts
            pts += rem / 12           // Pts 41+:    12 min/pt (uncapped)
            return pts
        }

        private fun unapprovedPenaltyPoints(min: Int): Int {
            if (min <= 0) return 0
            var rem = min
            var hundredths = 0
            val t1 = minOf(rem, 10)   // 0..10m:  0.50 pts/min (2.00 min/pt)
            hundredths += t1 * 50
            rem -= t1
            if (rem > 0) {
                val t2 = minOf(rem, 15) // 10..25m: 0.60 pts/min (~1.67 min/pt)
                hundredths += t2 * 60
                rem -= t2
            }
            if (rem > 0) {
                val t3 = minOf(rem, 10) // 25..35m: 0.70 pts/min (~1.43 min/pt)
                hundredths += t3 * 70
                rem -= t3
            }
            if (rem > 0) {
                val t4 = minOf(rem, 15) // 35..50m: 0.80 pts/min (1.25 min/pt)
                hundredths += t4 * 80
                rem -= t4
            }
            if (rem > 0) {
                hundredths += rem * 90  // 50m+:    0.90 pts/min (~1.11 min/pt, uncapped)
            }
            return hundredths / 100
        }

        fun score(): Int {
            var s = 80
            // Focused study time: uncapped with gentle diminishing speed over the day
            s += approvedStudyPoints(approvedMin)
            // Combined extra-effort pool (cap +15/day):
            //  - Saved breaks / End Break Early (+1 pt per 4 min, half-up rounded, 30m max per break)
            //  - Instant Focus with active approved app outside scheduled sessions (+1 pt per 6 min, max +8/day)
            val totalSavedSec = if (savedBreakSec > 0) savedBreakSec else savedBreakMin * 60
            val breakBonus = if (totalSavedSec > 0) minOf(15, (totalSavedSec + 120) / 240) else minOf(8, earlyLocks * 2)
            val instantBonus = minOf(8, instantStudyMin / 6)
            s += minOf(15, breakBonus + instantBonus)
            // Fair recovery for ending a bypass or quick break early (strictly capped below their penalties)
            val effectiveBypassPenalty = if (bypassPenaltyPts >= 0) bypassPenaltyPts else bypasses * 28
            val effectiveBypassMaxRec = if (bypassMaxRecovery >= 0) bypassMaxRecovery else bypasses * 10
            val maxRecovery = effectiveBypassMaxRec + quickBreaks * 2
            s += minOf(penaltyRecovery, maxRecovery)
            // Penalties for unfocused behavior
            s -= effectiveBypassPenalty
            s -= quickBreaks * 4
            s -= minOf(18, (blocks * 3) / 2)
            s -= wrongMcqCount * 7
            // Unapproved / distracting apps: starts at -1 pt per 2 min and speeds up very slowly over the day (uncapped)
            s -= unapprovedPenaltyPoints(unapprovedMin)
            return s.coerceIn(0, 100)
        }
    }

    private const val PREF_NAME = "disc"
    private const val KEY_DAILY_JSON = "daily_discipline_v1"
    private const val MAX_STORED_DAYS = 370

    @Volatile private var fg = ""
    private var lastTick = 0L
    private var safeCache: Set<String>? = null
    private var pendingApMs = 0L
    private var pendingUnMs = 0L
    private var pendingInstantMs = 0L
    private var lastFlushMs = 0L
    private var lastPrunedTimelineYmd = ""

    private fun d(c: Context) = c.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    private fun nm(c: Context) = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun todayYmdStr(c: Context): String = Prefs.todayYmd(c).toString()

    private fun dayKey(c: Context): String {
        val k = TimeGuard.calendarNow(c)
        return "${k.get(Calendar.YEAR)}-${k.get(Calendar.DAY_OF_YEAR)}"
    }

    fun setFg(pkg: String) {
        if (pkg.contains("inputmethod") || pkg.contains("keyboard") || pkg == "com.android.systemui") return
        fg = pkg
    }

    // --- Persistent 12-Month Daily Records ---

    @Synchronized
    private fun loadRawMap(c: Context): JSONObject {
        val raw = d(c).getString(KEY_DAILY_JSON, "") ?: ""
        if (raw.isBlank()) return JSONObject()
        return try {
            JSONObject(raw)
        } catch (_: Exception) {
            JSONObject()
        }
    }

    @Synchronized
    private fun saveRawMap(c: Context, root: JSONObject) {
        val keys = ArrayList<String>()
        val it = root.keys()
        while (it.hasNext()) {
            val k = it.next()
            if (k.length == 8 && k.all { ch -> ch.isDigit() }) keys.add(k)
        }
        keys.sort()
        val keep = if (keys.size > MAX_STORED_DAYS) keys.takeLast(MAX_STORED_DAYS) else keys
        val out = JSONObject()
        for (k in keep) {
            root.optJSONObject(k)?.let { out.put(k, it) }
        }
        d(c).edit().putString(KEY_DAILY_JSON, out.toString()).apply()
    }

    private fun statsFromJson(ymd: String, o: JSONObject): DayStats {
        val bm = o.optInt("bm", 0)
        val bs = if (o.has("bs")) o.optInt("bs", 0) else bm * 60
        return DayStats(
            ymd = ymd,
            approvedMin = o.optInt("ap", 0),
            unapprovedMin = o.optInt("un", 0),
            bypasses = o.optInt("bp", 0),
            quickBreaks = o.optInt("qb", 0),
            earlyLocks = o.optInt("el", 0),
            blocks = o.optInt("bl", 0),
            sessions = o.optInt("ws", 0),
            savedBreakMin = bm,
            penaltyRecovery = o.optInt("br", 0),
            savedBreakSec = bs,
            bypassPenaltyPts = if (o.has("bpp")) o.optInt("bpp", 0) else -1,
            bypassMaxRecovery = if (o.has("brm")) o.optInt("brm", 0) else -1,
            instantStudyMin = o.optInt("im", 0),
            wrongMcqCount = o.optInt("wm", 0)
        )
    }

    @Synchronized
    private fun loadTimelineArray(c: Context, ymd: String): JSONArray {
        val raw = d(c).getString("score_timeline_$ymd", "") ?: ""
        if (raw.isBlank()) return JSONArray()
        return try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
    }

    @Synchronized
    private fun pruneOldScoreTimelines(c: Context, todayYmd: String) {
        if (lastPrunedTimelineYmd == todayYmd) return
        val keepTimeline = "score_timeline_$todayYmd"
        val keepInstant = "instant_intervals_$todayYmd"
        val prefs = d(c)
        val stale = prefs.all.keys.filter {
            (it.startsWith("score_timeline_") && it != keepTimeline) ||
                (it.startsWith("instant_intervals_") && it != keepInstant)
        }
        if (stale.isNotEmpty()) {
            val ed = prefs.edit()
            for (k in stale) ed.remove(k)
            ed.apply()
        }
        lastPrunedTimelineYmd = todayYmd
    }

    @Synchronized
    fun recordInstantIntervalStart(c: Context, startMs: Long, endMs: Long) {
        val ymd = todayYmdStr(c)
        pruneOldScoreTimelines(c, ymd)
        val raw = d(c).getString("instant_intervals_$ymd", "") ?: ""
        val arr = try { if (raw.isBlank()) JSONArray() else JSONArray(raw) } catch (_: Exception) { JSONArray() }
        arr.put(JSONObject().put("s", startMs).put("e", endMs))
        d(c).edit().putString("instant_intervals_$ymd", arr.toString()).apply()
    }

    @Synchronized
    fun recordInstantIntervalEnd(c: Context, endMs: Long) {
        val ymd = todayYmdStr(c)
        val raw = d(c).getString("instant_intervals_$ymd", "") ?: ""
        if (raw.isBlank()) return
        val arr = try { JSONArray(raw) } catch (_: Exception) { return }
        if (arr.length() == 0) return
        val last = arr.optJSONObject(arr.length() - 1) ?: return
        val s = last.optLong("s", 0L)
        if (s > 0L && endMs < last.optLong("e", 0L)) {
            last.put("e", maxOf(s, endMs))
            d(c).edit().putString("instant_intervals_$ymd", arr.toString()).apply()
        }
    }

    @Synchronized
    fun todayInstantIntervals(c: Context): List<Pair<Long, Long>> {
        val ymd = todayYmdStr(c)
        pruneOldScoreTimelines(c, ymd)
        val raw = d(c).getString("instant_intervals_$ymd", "") ?: ""
        if (raw.isBlank()) return emptyList()
        val arr = try { JSONArray(raw) } catch (_: Exception) { return emptyList() }
        val out = ArrayList<Pair<Long, Long>>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val s = o.optLong("s", 0L)
            val e = o.optLong("e", 0L)
            if (s > 0L && e > s) out.add(s to e)
        }
        return out
    }

    @Synchronized
    private fun saveTimelineArray(c: Context, ymd: String, arr: JSONArray) {
        pruneOldScoreTimelines(c, ymd)
        val trimmed = if (arr.length() > 200) {
            val out = JSONArray()
            for (i in (arr.length() - 200) until arr.length()) {
                out.put(arr.get(i))
            }
            out
        } else arr
        d(c).edit().putString("score_timeline_$ymd", trimmed.toString()).apply()
    }

    @Synchronized
    private fun recordTimelinePoint(c: Context, ymd: String, nowMs: Long, score: Int) {
        val arr = loadTimelineArray(c, ymd)
        if (arr.length() == 0) {
            if (score != 80) {
                arr.put(JSONObject().put("t", nowMs).put("s", score))
                saveTimelineArray(c, ymd, arr)
            }
            return
        }
        val last = arr.optJSONObject(arr.length() - 1)
        val lastScore = last?.optInt("s", -1) ?: -1
        if (lastScore != score) {
            arr.put(JSONObject().put("t", nowMs).put("s", score))
            saveTimelineArray(c, ymd, arr)
        }
    }

    fun todayScoreTimeline(c: Context): List<ScorePoint> {
        val ds = todayStats(c)
        val ymd = todayYmdStr(c)
        pruneOldScoreTimelines(c, ymd)
        val arr = loadTimelineArray(c, ymd)
        val out = ArrayList<ScorePoint>(arr.length() + 1)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val t = o.optLong("t", 0L)
            val s = o.optInt("s", -1)
            if (t > 0L && s in 0..100) out.add(ScorePoint(t, s))
        }
        if (ds.hasActivity()) {
            val curScore = ds.score()
            if (out.isEmpty()) {
                if (curScore != 80) out.add(ScorePoint(TimeGuard.nowMillis(c), curScore))
            } else if (out.last().score != curScore) {
                out.add(ScorePoint(TimeGuard.nowMillis(c), curScore))
            }
        }
        return out
    }

    @Synchronized
    private fun updateToday(c: Context, reason: String = "", mutator: (JSONObject) -> Unit) {
        val ymd = todayYmdStr(c)
        val root = loadRawMap(c)
        val obj = root.optJSONObject(ymd) ?: JSONObject()
        val beforeStats = statsFromJson(ymd, obj)
        val hadActivity = beforeStats.hasActivity()
        val beforeScore = if (hadActivity) beforeStats.score() else 80
        mutator(obj)
        root.put(ymd, obj)
        saveRawMap(c, root)
        val afterStats = statsFromJson(ymd, obj)
        if (afterStats.hasActivity()) {
            val afterScore = afterStats.score()
            val nowMs = TimeGuard.nowMillis(c)
            if (afterScore != beforeScore) {
                recordTimelinePoint(c, ymd, nowMs, afterScore)
            }
            if (afterScore != beforeScore) {
                val delta = afterScore - beforeScore
                val sign = if (delta > 0) "+" else ""
                val why = if (reason.isNotEmpty()) " ($reason)" else ""
                EventLog.add(c, "Discipline score $sign$delta → $afterScore/100$why")
            }
        }
        LockInWidgets.updateAll(c)
    }

    fun recordBypass(c: Context, is12h: Boolean = false) {
        val penalty = if (is12h) 45 else 18
        val maxRec = if (is12h) 15 else 6
        val label = if (is12h) "12h bypass" else "30m bypass"
        updateToday(c, label) { o ->
            val prevBp = o.optInt("bp", 0)
            val prevPen = if (o.has("bpp")) o.optInt("bpp", 0) else prevBp * 28
            val prevMax = if (o.has("brm")) o.optInt("brm", 0) else prevBp * 10
            o.put("bp", prevBp + 1)
            o.put("bpp", prevPen + penalty)
            o.put("brm", prevMax + maxRec)
        }
    }

    fun recordQuickBreak(c: Context) {
        updateToday(c, "Quick break") { o -> o.put("qb", o.optInt("qb", 0) + 1) }
    }

    @Synchronized
    private fun claimOnceToday(c: Context, creditKey: String): Boolean {
        val prefKey = "credited_" + todayYmdStr(c)
        val existing = HashSet<String>(d(c).getStringSet(prefKey, emptySet()) ?: emptySet())
        if (creditKey in existing) return false
        existing.add(creditKey)
        d(c).edit().putStringSet(prefKey, existing).apply()
        return true
    }

    fun recordEarlyLock(c: Context) {
        updateToday(c, "Early lock") { o -> o.put("el", o.optInt("el", 0) + 1) }
    }

    private fun addSavedBreakSeconds(o: JSONObject, addSec: Int) {
        if (addSec <= 0) return
        val curSec = if (o.has("bs")) o.optInt("bs", 0) else o.optInt("bm", 0) * 60
        val nextSec = curSec + addSec
        o.put("bs", nextSec)
        o.put("bm", (nextSec + 30) / 60)
    }

    /** Ending an Extra Break early credits only the actual remaining seconds saved (capped at 30m, never more than skipping it). */
    fun recordExtraBreakEndedEarlySeconds(c: Context, savedSec: Int) {
        val sec = savedSec.coerceIn(0, 1800)
        if (sec <= 0) return
        updateToday(c, "Extra break ended early") { o ->
            o.put("el", o.optInt("el", 0) + 1)
            addSavedBreakSeconds(o, sec)
        }
    }

    /** Ending the 10-min exception grace timer early credits exact remaining seconds saved (once per session window). */
    fun recordGraceEndedEarlySeconds(c: Context, savedSec: Int) {
        val sec = savedSec.coerceIn(0, 600)
        if (sec <= 0) return
        val activeWin = d(c).getString("activeWin", "") ?: ""
        val curStart = Schedule.current(c, Prefs.isHoliday(c))?.first
        val graceBucket = Prefs.graceUntil(c) / 60_000L
        val suffix = when {
            activeWin.isNotEmpty() -> activeWin
            curStart != null -> "${dayKey(c)}_$curStart"
            graceBucket > 0L -> "${todayYmdStr(c)}_$graceBucket"
            else -> todayYmdStr(c)
        }
        if (!claimOnceToday(c, "grace_$suffix")) return
        updateToday(c, "Grace timer ended early") { o ->
            o.put("el", o.optInt("el", 0) + 1)
            addSavedBreakSeconds(o, sec)
        }
    }

    /** Ending a normal break gap early to start the next session immediately (capped at 30m per gap, once per gap). */
    fun recordNormalBreakEndedEarlySeconds(c: Context, gapKey: String, savedSec: Int) {
        val sec = savedSec.coerceIn(1, 1800)
        if (!claimOnceToday(c, "gap_$gapKey")) return
        updateToday(c, "Break ended early") { o ->
            o.put("el", o.optInt("el", 0) + 1)
            addSavedBreakSeconds(o, sec)
            o.put("ws", o.optInt("ws", 0) + 1)
        }
    }

    /** Ending an Emergency Bypass early recovers up to +6 pts (30m) or +15 pts (12h) proportionally (always net negative -> no farm). */
    fun recordBypassEndedEarlySeconds(c: Context, savedSec: Int, totalDurationSec: Int, is12h: Boolean = false) {
        if (savedSec <= 0 || totalDurationSec <= 0) return
        val maxRec = if (is12h) 15 else 6
        val clamped = savedSec.coerceIn(0, totalDurationSec)
        val rec = ((clamped.toLong() * maxRec.toLong() + totalDurationSec / 2L) / totalDurationSec.toLong()).toInt().coerceIn(0, maxRec)
        if (rec <= 0) return
        updateToday(c, "Re-locked early") { o ->
            o.put("el", o.optInt("el", 0) + 1)
            o.put("br", o.optInt("br", 0) + rec)
        }
    }

    /** Ending a Quick 2-Min Break early recovers up to +2 pts proportionally (quick break costs -4, so always net negative -> no farm). */
    fun recordQuickBreakEndedEarly(c: Context, savedSec: Int) {
        if (savedSec <= 0) return
        val clamped = savedSec.coerceIn(0, 120)
        val rec = ((clamped * 2 + 60) / 120).coerceIn(0, 2)
        if (rec <= 0) return
        updateToday(c, "Quick break ended early") { o ->
            o.put("el", o.optInt("el", 0) + 1)
            o.put("br", o.optInt("br", 0) + rec)
        }
    }

    /** Automatically awards a fair passive bonus when an Extra Break window passes unused (no need to start & cancel to earn points). */
    private fun checkUnusedExtraBreaks(c: Context, isHoliday: Boolean) {
        val nowMin = Schedule.minutesNow(c)
        val extras = Schedule.extraBreaks(c, isHoliday)
        for (eb in extras) {
            if (nowMin >= eb.windowEnd && !Prefs.isExtraBreakUsedToday(c, eb.key())) {
                val creditKey = "skip_eb_${eb.key()}"
                if (claimOnceToday(c, creditKey)) {
                    val sec = eb.durationMin.coerceIn(1, 30) * 60
                    updateToday(c, "Unused ${eb.durationMin}m extra break") { o ->
                        addSavedBreakSeconds(o, sec)
                    }
                    EventLog.add(c, "Skipped ${eb.durationMin}m extra break — discipline credit earned")
                }
            }
        }
    }

    fun recordBlock(c: Context) {
        updateToday(c, "Distraction blocked") { o -> o.put("bl", o.optInt("bl", 0) + 1) }
    }

    fun recordWrongMcq(c: Context, source: String) {
        updateToday(c, "Wrong $source answer") { o -> o.put("wm", o.optInt("wm", 0) + 1) }
        LockInWidgets.updateAll(c)
    }

    fun recordSessionTouch(c: Context) {
        updateToday(c) { o -> o.put("ws", o.optInt("ws", 0) + 1) }
    }

    @Synchronized
    private fun flushForegroundTime(c: Context, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastFlushMs < 30000L && pendingApMs < 60000L && pendingUnMs < 60000L && pendingInstantMs < 60000L) return
        val addAp = (pendingApMs / 60000L).toInt()
        val addUn = (pendingUnMs / 60000L).toInt()
        val addIm = (pendingInstantMs / 60000L).toInt()
        if (addAp > 0 || addUn > 0 || addIm > 0) {
            pendingApMs -= addAp * 60000L
            pendingUnMs -= addUn * 60000L
            pendingInstantMs -= addIm * 60000L
            val reason = when {
                addIm > 0 && addAp == 0 && addUn == 0 -> "Extra instant study"
                addIm > 0 && addAp > 0 && addUn == 0 -> "Extra study time"
                addAp > 0 && addUn == 0 -> "Study time"
                addUn > 0 && addAp == 0 -> "Unapproved app time"
                else -> "Foreground time"
            }
            updateToday(c, reason) { o ->
                if (addAp > 0) o.put("ap", o.optInt("ap", 0) + addAp)
                if (addUn > 0) o.put("un", o.optInt("un", 0) + addUn)
                if (addIm > 0) o.put("im", o.optInt("im", 0) + addIm)
            }
        }
        lastFlushMs = now
    }

    @Synchronized
    fun exportDailyJson(c: Context): JSONObject {
        flushForegroundTime(c, force = true)
        return loadRawMap(c)
    }

    @Synchronized
    fun importDailyJson(c: Context, incoming: JSONObject) {
        val clean = JSONObject()
        val it = incoming.keys()
        while (it.hasNext()) {
            val k = it.next()
            if (k.length != 8 || !k.all { ch -> ch.isDigit() }) continue
            val src = incoming.optJSONObject(k) ?: continue
            val dst = JSONObject()
                .put("ap", maxOf(0, src.optInt("ap", 0)))
                .put("un", maxOf(0, src.optInt("un", 0)))
                .put("bp", maxOf(0, src.optInt("bp", 0)))
                .put("qb", maxOf(0, src.optInt("qb", 0)))
                .put("el", maxOf(0, src.optInt("el", 0)))
                .put("bl", maxOf(0, src.optInt("bl", 0)))
                .put("ws", maxOf(0, src.optInt("ws", 0)))
                .put("bm", maxOf(0, src.optInt("bm", 0)))
                .put("bs", maxOf(0, if (src.has("bs")) src.optInt("bs", 0) else src.optInt("bm", 0) * 60))
                .put("br", maxOf(0, src.optInt("br", 0)))
            if (src.has("bpp")) dst.put("bpp", maxOf(0, src.optInt("bpp", 0)))
            if (src.has("brm")) dst.put("brm", maxOf(0, src.optInt("brm", 0)))
            if (src.has("im")) dst.put("im", maxOf(0, src.optInt("im", 0)))
            if (src.has("wm")) dst.put("wm", maxOf(0, src.optInt("wm", 0)))
            clean.put(k, dst)
        }
        saveRawMap(c, clean)
    }

    /** Returns full map of YMD -> DayStats across up to 12 months, merging legacy cleanStudyDays/bypassDays seamlessly. */
    fun allDayStats(c: Context): Map<String, DayStats> {
        val out = HashMap<String, DayStats>()
        val root = loadRawMap(c)
        val it = root.keys()
        while (it.hasNext()) {
            val k = it.next()
            val o = root.optJSONObject(k) ?: continue
            val ds = DayStats(
                ymd = k,
                approvedMin = o.optInt("ap", 0),
                unapprovedMin = o.optInt("un", 0),
                bypasses = o.optInt("bp", 0),
                quickBreaks = o.optInt("qb", 0),
                earlyLocks = o.optInt("el", 0),
                blocks = o.optInt("bl", 0),
                sessions = o.optInt("ws", 0),
                savedBreakMin = o.optInt("bm", 0),
                penaltyRecovery = o.optInt("br", 0),
                savedBreakSec = if (o.has("bs")) o.optInt("bs", 0) else o.optInt("bm", 0) * 60,
                bypassPenaltyPts = if (o.has("bpp")) o.optInt("bpp", 0) else -1,
                bypassMaxRecovery = if (o.has("brm")) o.optInt("brm", 0) else -1,
                instantStudyMin = o.optInt("im", 0),
                wrongMcqCount = o.optInt("wm", 0)
            )
            if (ds.hasActivity()) out[k] = ds
        }

        // Backwards compatibility: synthesize records for days present only in v1.3.4 clean/bypass sets
        val legacyClean = Prefs.cleanStudyDays(c)
        val legacyBypass = Prefs.bypassDays(c)
        for (ymd in legacyClean) {
            if (ymd !in out) {
                out[ymd] = DayStats(ymd, approvedMin = 45, unapprovedMin = 0, bypasses = 0, quickBreaks = 0, earlyLocks = 0, blocks = 0, sessions = 1)
            }
        }
        for (ymd in legacyBypass) {
            if (ymd !in out) {
                out[ymd] = DayStats(ymd, approvedMin = 0, unapprovedMin = 0, bypasses = 1, quickBreaks = 0, earlyLocks = 0, blocks = 0, sessions = 1)
            }
        }
        return out
    }

    fun todayStats(c: Context): DayStats {
        if (!Prefs.isVacationActive(c)) {
            checkUnusedExtraBreaks(c, Prefs.isHoliday(c))
        }
        flushForegroundTime(c, force = false)
        val ymd = todayYmdStr(c)
        val root = loadRawMap(c)
        val o = root.optJSONObject(ymd)
        val extraAp = (pendingApMs / 60000L).toInt()
        val extraUn = (pendingUnMs / 60000L).toInt()
        val extraIm = (pendingInstantMs / 60000L).toInt()
        val bm = o?.optInt("bm", 0) ?: 0
        val bs = if (o != null && o.has("bs")) o.optInt("bs", 0) else bm * 60
        return DayStats(
            ymd = ymd,
            approvedMin = (o?.optInt("ap", 0) ?: 0) + extraAp,
            unapprovedMin = (o?.optInt("un", 0) ?: 0) + extraUn,
            bypasses = o?.optInt("bp", 0) ?: 0,
            quickBreaks = o?.optInt("qb", 0) ?: 0,
            earlyLocks = o?.optInt("el", 0) ?: 0,
            blocks = maxOf(o?.optInt("bl", 0) ?: 0, Prefs.blocksToday(c)),
            sessions = o?.optInt("ws", 0) ?: 0,
            savedBreakMin = bm,
            penaltyRecovery = o?.optInt("br", 0) ?: 0,
            savedBreakSec = bs,
            bypassPenaltyPts = if (o != null && o.has("bpp")) o.optInt("bpp", 0) else -1,
            bypassMaxRecovery = if (o != null && o.has("brm")) o.optInt("brm", 0) else -1,
            instantStudyMin = (o?.optInt("im", 0) ?: 0) + extraIm,
            wrongMcqCount = o?.optInt("wm", 0) ?: 0
        )
    }

    /** Returns 7 (dayLetter, scoreOrNull) pairs ending today for the Home 7-day strip. */
    fun last7DaysScores(c: Context): List<Pair<String, Int?>> {
        val map = allDayStats(c)
        val todayStat = todayStats(c)
        val letters = arrayOf("S", "M", "T", "W", "T", "F", "S")
        val out = ArrayList<Pair<String, Int?>>(7)
        for (offset in 6 downTo 0) {
            val cal = TimeGuard.calendarNow(c)
            cal.add(Calendar.DAY_OF_YEAR, -offset)
            val ymd = (cal.get(Calendar.YEAR) * 10000 + (cal.get(Calendar.MONTH) + 1) * 100 + cal.get(Calendar.DAY_OF_MONTH)).toString()
            val dow = (cal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)
            val ds = if (offset == 0 && todayStat.hasActivity()) todayStat else map[ymd]
            out.add(letters[dow] to ds?.score())
        }
        return out
    }

    /**
     * Smooth matte color gradient from Red (0, very bad) -> Amber (50) -> Pure Green (100, perfect).
     * Returns muted dark surface color when score is null (no recorded data).
     */
    fun scoreColor(score: Int?): Int {
        if (score == null) return UiTheme.SURFACE_ALT
        val s = score.coerceIn(0, 100) / 100f
        // Smooth hue sweep: 2° (red) -> 42° (amber) -> 132° (pure green)
        val hue = if (s < 0.5f) {
            2f + (s / 0.5f) * 40f
        } else {
            42f + ((s - 0.5f) / 0.5f) * 90f
        }
        val sat = 0.66f
        val value = 0.80f + (s * 0.06f)
        return Color.HSVToColor(floatArrayOf(hue, sat, value))
    }

    fun scoreBandLabel(score: Int): String = when {
        score >= 90 -> "Pure Focus"
        score >= 75 -> "Strong"
        score >= 55 -> "Moderate"
        score >= 35 -> "Slipping"
        else -> "Off Track"
    }

    // --- Core Session & Foreground Tracking Tick ---

    fun tick(c: Context) {
        val now = TimeGuard.nowMillis(c)
        if (lastTick > 0L && now >= lastTick && now - lastTick < 900) return
        try { NotificationBatcher.tickTransition(c) } catch (_: Exception) { }

        if (Prefs.checkAndClearExpiredGrace(c)) {
            Notifier.cancelGraceTimer(c)
            EventLog.add(c, "10-min grace timer expired — all exception apps locked")
            LockInTileService.requestUpdate(c)
            FocusAccessibilityService.enforceNow()
        }

        val dt = if (lastTick == 0L || now < lastTick) 0L else minOf(now - lastTick, 5000L)
        lastTick = now

        val vac = Prefs.isVacationActive(c)
        if (!vac && dt > 0L) {
            val screenOn = try {
                (c.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive
            } catch (_: Exception) { true }
            val curFg = fg
            if (screenOn && curFg.isNotEmpty() && curFg != c.packageName) {
                try { UsageTimers.addAppUsageMs(c, curFg, dt) } catch (_: Exception) { }
            }
        }
        val hol = Prefs.isHoliday(c)
        if (!vac) checkUnusedExtraBreaks(c, hol)
        val cur = if (vac) null else Schedule.current(c, hol)
        val wid = if (cur != null) dayKey(c) + "_" + cur.first else ""
        val sp = d(c)
        val prev = sp.getString("activeWin", "") ?: ""
        if (prev != "" && prev != wid) closeWindow(c, prev)
        if (cur == null) {
            if (prev != "") sp.edit().putString("activeWin", "").apply()
            // Pre-session 5-minute heads-up warning (skip if user already started this session early)
            if (!vac && !Prefs.isEarlySessionActive(c) && Prefs.preSessionWarningEnabled(c)) {
                val nx = Schedule.next(c, hol)
                if (nx != null) {
                    val minsUntil = nx.first - Schedule.minutesNow(c)
                    if (minsUntil in 1..5) {
                        val warnKey = "${dayKey(c)}_${nx.first}"
                        if (sp.getString("lastWarnedWin", "") != warnKey) {
                            sp.edit().putString("lastWarnedWin", warnKey).apply()
                            Notifier.notifyPreSessionWarning(c, nx.first, minsUntil)
                            EventLog.add(c, "5-min warning: study starts at ${Schedule.fmt(nx.first)}")
                        }
                    }
                }
            }
            // Instant Focus outside scheduled sessions earns extra credit ONLY while actively using an approved study app (screen on)
            if (Prefs.isInstantSessionActive(c) && !Prefs.isQuickBreakActive(c)) {
                trackForegroundApp(c, dt, countInstantExtra = true)
            } else if (Prefs.isEarlySessionActive(c) && Prefs.inSession(c)) {
                trackForegroundApp(c, dt, countInstantExtra = false)
            } else {
                flushForegroundTime(c, force = false)
            }
            return
        }
        if (prev != wid) openWindow(c, wid)

        if (Prefs.inSession(c)) {
            trackForegroundApp(c, dt)
        }
    }

    @Synchronized
    private fun trackForegroundApp(c: Context, dt: Long, countInstantExtra: Boolean = false) {
        if (dt <= 0L) return
        val screenOn = (c.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive
        if (!screenOn) return
        val safe = safeCache ?: Prefs.safePkgs(c).also { safeCache = it }
        val pkg = fg
        if (pkg.isEmpty() || pkg in safe) return
        val studyPkg = Prefs.resolveStudyAppPkg(c)
        val isApproved = (pkg in Prefs.approved(c)) || (studyPkg != null && pkg == studyPkg)
        if (isApproved) {
            pendingApMs += dt
            if (countInstantExtra) pendingInstantMs += dt
        } else {
            pendingUnMs += dt
        }
        flushForegroundTime(c, force = false)
    }

    private fun openWindow(c: Context, wid: String) {
        TimeGuard.syncAsync(c, force = true)
        d(c).edit().putString("activeWin", wid).apply()
        nm(c).cancel(23)
        nm(c).cancel(Notifier.BREAK_ID)
        Notifier.cancelPreSessionWarning(c)
        val cur = Schedule.current(c, Prefs.isHoliday(c))
        val alreadyStartedEarly = cur != null && Prefs.consumeEarlyStartedWindow(c, cur.first)
        if (!alreadyStartedEarly) {
            recordSessionTouch(c)
            val untilStr = if (cur != null) "Until ${Schedule.fmt(cur.second)} — stay locked in." else "Stay locked in."
            EventLog.add(c, "Study session started" + if (cur != null) " (Until ${Schedule.fmt(cur.second)})" else "")
            postSessionNotification(c, 20, "Study Session Started", untilStr, 600000L)
        }

        if (Prefs.graceTimerEnabled(c) && Prefs.graceApps(c).isNotEmpty()) {
            val until = Prefs.startGraceTimer(c)
            Notifier.notifyGraceTimer(c, until)
            EventLog.add(c, "10-min grace timer started for exception apps")
        }
        LockInTileService.requestUpdate(c)
        LockInWidgets.updateAll(c)
    }

    private fun closeWindow(c: Context, wid: String) {
        TimeGuard.syncAsync(c, force = true)
        flushForegroundTime(c, force = true)
        for (id in listOf(20, 21, 22, 23, 30)) nm(c).cancel(id)
        Prefs.endGraceTimer(c)
        Notifier.cancelGraceTimer(c)
        val dk = dayKey(c)
        if (wid.startsWith(dk + "_")) {
            Prefs.markStudyDayCompleted(c)
            EventLog.add(c, "Study session ended — Break time")
            Notifier.notifyBreakStarted(c)
        }
        LockInTileService.requestUpdate(c)
        LockInWidgets.updateAll(c)
    }

    fun summary(c: Context): String {
        val hol = Prefs.isHoliday(c)
        var sched = 0
        for (w in Schedule.windows(c, hol)) sched += w.second - w.first
        val ds = todayStats(c)
        val scoreLine = if (ds.hasActivity()) {
            val sc = ds.score()
            "Discipline score: $sc/100 (${scoreBandLabel(sc)})"
        } else {
            "Discipline score: — (starts with first session)"
        }
        val instantPart = if (ds.instantStudyMin > 0) "  •  Extra instant: ${ds.instantStudyMin}m" else ""
        return "$scoreLine\n" +
            "Scheduled: ${sched / 60}h ${sched % 60}m  •  Approved apps: ${ds.approvedMin}m$instantPart\n" +
            "Saved breaks: ${ds.savedBreakMin}m  •  Bypasses: ${ds.bypasses}  •  Blocked: ${ds.blocks}"
    }

    private fun postSessionNotification(c: Context, id: Int, title: String, text: String, timeout: Long) {
        Notifier.channels(c)
        val openPi = PendingIntent.getActivity(
            c, 7000 + id, Intent(c, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val b = Notification.Builder(c, Notifier.CH_SESSION)
            .setSmallIcon(R.drawable.ic_notif_lock)
            .setColor(UiTheme.accent(c))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(openPi)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
        if (timeout > 0L) b.setTimeoutAfter(timeout)
        nm(c).notify(id, b.build())
    }
}
