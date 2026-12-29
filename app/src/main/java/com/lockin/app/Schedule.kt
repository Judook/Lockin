package com.lockin.app

import android.content.Context
import java.util.Calendar
import kotlin.math.abs

/** Study-hall timetable and optional one-time Extra Breaks (minutes after midnight). */
object Schedule {
    data class ExtraBreak(
        val windowStart: Int,
        val windowEnd: Int,
        val durationMin: Int
    ) {
        fun key(): String = "$windowStart-$windowEnd-$durationMin"
    }

    private fun m(h: Int, mi: Int) = h * 60 + mi

    private val defaultSchool = listOf(
        m(5, 30) to m(7, 30),
        m(17, 30) to m(19, 30),
        m(20, 30) to m(21, 50),
        m(22, 0) to m(22, 45)
    )

    private val defaultHoliday = listOf(
        m(5, 30) to m(7, 30),
        m(8, 30) to m(10, 50),
        m(11, 0) to m(13, 0),
        m(14, 0) to m(16, 0),
        m(17, 30) to m(19, 30),
        m(20, 30) to m(21, 50),
        m(22, 0) to m(22, 45)
    )

    private fun sp(c: Context) = c.getSharedPreferences("focus", Context.MODE_PRIVATE)
    private fun key(isHoliday: Boolean) = if (isHoliday) "sched_holiday" else "sched_school"
    private fun extraKey(isHoliday: Boolean) = if (isHoliday) "extra_breaks_holiday" else "extra_breaks_school"

    fun minutesNow(c: Context): Int {
        val cal = TimeGuard.calendarNow(c)
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun minutesNow(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun windows(c: Context, isHoliday: Boolean): List<Pair<Int, Int>> {
        val raw = sp(c).getString(key(isHoliday), null)
        if (raw == null) return if (isHoliday) defaultHoliday else defaultSchool
        if (raw.isBlank()) return emptyList()
        return raw.split(",").mapNotNull { token ->
            val parts = token.trim().split("-")
            if (parts.size != 2) return@mapNotNull null
            val s = parts[0].toIntOrNull() ?: return@mapNotNull null
            val e = parts[1].toIntOrNull() ?: return@mapNotNull null
            if (s in 0..1439 && e in 1..1440 && s < e) s to e else null
        }.sortedBy { it.first }
    }

    fun saveWindows(c: Context, isHoliday: Boolean, list: List<Pair<Int, Int>>) {
        val cleaned = list
            .filter { it.first in 0..1439 && it.second in 1..1440 && it.first < it.second }
            .sortedBy { it.first }
        val encoded = cleaned.joinToString(",") { "${it.first}-${it.second}" }
        sp(c).edit().putString(key(isHoliday), encoded).apply()
    }

    // --- Extra Breaks (one-time break of exact duration usable inside a specified time window) ---

    fun extraBreaks(c: Context, isHoliday: Boolean): List<ExtraBreak> {
        val raw = sp(c).getString(extraKey(isHoliday), null) ?: return emptyList()
        if (raw.isBlank()) return emptyList()
        return raw.split(",").mapNotNull { token ->
            val parts = token.trim().split("-")
            if (parts.size != 3) return@mapNotNull null
            val s = parts[0].toIntOrNull() ?: return@mapNotNull null
            val e = parts[1].toIntOrNull() ?: return@mapNotNull null
            val d = parts[2].toIntOrNull() ?: return@mapNotNull null
            if (s in 0..1439 && e in 1..1440 && s < e && d in 1..180) ExtraBreak(s, e, d) else null
        }.sortedBy { it.windowStart }
    }

    fun saveExtraBreaks(c: Context, isHoliday: Boolean, list: List<ExtraBreak>) {
        val cleaned = list
            .filter { it.windowStart in 0..1439 && it.windowEnd in 1..1440 && it.windowStart < it.windowEnd && it.durationMin in 1..180 }
            .sortedBy { it.windowStart }
        val encoded = cleaned.joinToString(",") { "${it.windowStart}-${it.windowEnd}-${it.durationMin}" }
        sp(c).edit().putString(extraKey(isHoliday), encoded).apply()
    }

    fun activeWindowExtraBreaks(c: Context, isHoliday: Boolean): List<ExtraBreak> {
        val n = minutesNow(c)
        return extraBreaks(c, isHoliday).filter { n >= it.windowStart && n < it.windowEnd }
    }

    /** True when within 2 minutes of any scheduled session start or end boundary. */
    fun isNearBoundary(c: Context, isHoliday: Boolean): Boolean {
        val n = minutesNow(c)
        return windows(c, isHoliday).any { abs(n - it.first) <= 2 || abs(n - it.second) <= 2 }
    }

    fun current(c: Context, isHoliday: Boolean): Pair<Int, Int>? {
        val n = minutesNow(c)
        return windows(c, isHoliday).firstOrNull { n >= it.first && n < it.second }
    }

    fun next(c: Context, isHoliday: Boolean): Pair<Int, Int>? {
        val n = minutesNow(c)
        return windows(c, isHoliday).firstOrNull { it.first > n }
    }

    fun fmt(min: Int): String {
        val h = min / 60
        val h12 = if (h % 12 == 0) 12 else h % 12
        return String.format("%d:%02d %s", h12, min % 60, if (h >= 12) "PM" else "AM")
    }
}
