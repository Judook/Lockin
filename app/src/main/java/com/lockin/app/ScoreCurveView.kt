package com.lockin.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Minimal, smooth, uniform daily Discipline Score curve for the Home screen.
 * Plots only active study-session time: starts when today's first study session starts,
 * pauses during breaks, and resumes on each subsequent session.
 */
class ScoreCurveView(context: Context) : View(context) {
    private var points: List<Discipline.ScorePoint> = emptyList()
    private var lastAccent: Int = 0
    private var lastFontKey: String = ""
    private var lastMinuteBucket: Long = -1L

    private val bgRect = RectF()
    private val curvePath = Path()
    private val fillPath = Path()

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = UiTheme.SURFACE_ALT
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = UiTheme.STROKE
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.argb(80, 42, 42, 46)
    }
    private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.argb(55, 160, 160, 168)
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = UiTheme.TEXT_SECONDARY
        textAlign = Paint.Align.LEFT
    }
    private val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = UiTheme.TEXT_SECONDARY
    }
    private val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = UiTheme.TEXT_SECONDARY
        textAlign = Paint.Align.CENTER
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val dotRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = UiTheme.SURFACE_ALT
    }

    private fun dpF(v: Float): Float = v * resources.displayMetrics.density
    private fun spF(v: Float): Float = v * resources.displayMetrics.scaledDensity

    fun setPoints(newPoints: List<Discipline.ScorePoint>) {
        val accent = UiTheme.accent(context)
        val fontKey = Prefs.fontKey(context)
        val minuteBucket = TimeGuard.nowMillis(context) / 60_000L
        if (points == newPoints && lastAccent == accent && lastFontKey == fontKey && lastMinuteBucket == minuteBucket) {
            return
        }
        points = newPoints
        lastAccent = accent
        lastFontKey = fontKey
        lastMinuteBucket = minuteBucket
        invalidate()
    }

    private fun formatTime(ms: Long): String =
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(ms))

    private fun formatDuration(ms: Long): String {
        val totalMin = (ms / 60_000L).toInt().coerceAtLeast(0)
        val h = totalMin / 60
        val m = totalMin % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    private fun midnightMillis(): Long {
        val cal = TimeGuard.calendarNow(context)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /** Returns today's elapsed study-session intervals (scheduled + extra Instant Focus) up to nowMs, merged cleanly. */
    private fun elapsedStudyIntervals(midnightMs: Long, nowMs: Long): List<Pair<Long, Long>> {
        val hol = Prefs.isHoliday(context)
        val wins = Schedule.windows(context, hol)
        val raw = ArrayList<Pair<Long, Long>>(wins.size + 4)
        for ((sMin, eMin) in wins) {
            val sMs = midnightMs + sMin * 60_000L
            val eMs = midnightMs + eMin * 60_000L
            if (sMs >= nowMs) break
            val clampedEnd = minOf(eMs, nowMs)
            if (clampedEnd > sMs) raw.add(sMs to clampedEnd)
        }
        for ((iStart, iEnd) in Discipline.todayInstantIntervals(context)) {
            val s = maxOf(midnightMs, iStart)
            val e = minOf(nowMs, iEnd)
            if (e > s) raw.add(s to e)
        }
        if (raw.isEmpty()) return emptyList()
        raw.sortBy { it.first }
        val merged = ArrayList<Pair<Long, Long>>(raw.size)
        for (seg in raw) {
            if (merged.isEmpty() || seg.first > merged.last().second) {
                merged.add(seg)
            } else {
                val prev = merged.last()
                merged[merged.lastIndex] = prev.first to maxOf(prev.second, seg.second)
            }
        }
        return merged
    }

    /** Maps a real wall-clock timestamp onto cumulative elapsed study milliseconds (skipping break gaps). */
    private fun toStudyElapsedMs(ts: Long, intervals: List<Pair<Long, Long>>): Long {
        var acc = 0L
        for ((s, e) in intervals) {
            when {
                ts <= s -> return acc
                ts < e -> return acc + (ts - s)
                else -> acc += (e - s)
            }
        }
        return acc
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val tf = UiTheme.typeface(context, false)
        val accent = UiTheme.accent(context)

        borderPaint.strokeWidth = dpF(1f)
        gridPaint.strokeWidth = dpF(0.8f)
        dividerPaint.strokeWidth = dpF(0.8f)
        linePaint.strokeWidth = dpF(2.0f)
        linePaint.color = accent
        dotPaint.color = accent
        dotRingPaint.strokeWidth = dpF(1.6f)

        labelPaint.typeface = tf
        labelPaint.textSize = spF(9.5f)
        timePaint.typeface = tf
        timePaint.textSize = spF(9.5f)
        emptyPaint.typeface = tf
        emptyPaint.textSize = spF(12f)

        val inset = dpF(0.5f)
        val radius = dpF(14f)
        bgRect.set(inset, inset, w - inset, h - inset)
        canvas.drawRoundRect(bgRect, radius, radius, bgPaint)
        canvas.drawRoundRect(bgRect, radius, radius, borderPaint)

        val midnightMs = midnightMillis()
        val nowMs = TimeGuard.nowMillis(context)
        val intervals = elapsedStudyIntervals(midnightMs, nowMs)
        val totalStudyMs = intervals.sumOf { it.second - it.first }

        if (intervals.isEmpty() || totalStudyMs <= 0L) {
            val fm = emptyPaint.fontMetrics
            val cy = h / 2f - (fm.ascent + fm.descent) / 2f
            canvas.drawText("Graph starts with today's first study session", w / 2f, cy, emptyPaint)
            return
        }

        val padLeft = dpF(32f)
        val padRight = dpF(14f)
        val padTop = dpF(14f)
        val padBottom = dpF(24f)
        val plotW = (w - padLeft - padRight).coerceAtLeast(1f)
        val plotH = (h - padTop - padBottom).coerceAtLeast(1f)

        fun yFor(score: Int): Float {
            val clamped = score.coerceIn(0, 100) / 100f
            return padTop + plotH * (1f - clamped)
        }

        // Subtle horizontal guide lines & minimal Y labels (100, 50, 0)
        val labelFm = labelPaint.fontMetrics
        val labelOffY = -(labelFm.ascent + labelFm.descent) / 2f
        for (v in intArrayOf(100, 50, 0)) {
            val y = yFor(v)
            canvas.drawLine(padLeft, y, w - padRight, y, gridPaint)
            canvas.drawText(v.toString(), dpF(10f), y + labelOffY, labelPaint)
        }

        // Very faint vertical hairlines where one study session ended and the next resumed
        if (intervals.size > 1) {
            var acc = 0L
            for (i in 0 until intervals.size - 1) {
                acc += intervals[i].second - intervals[i].first
                val sx = padLeft + (acc.toFloat() / totalStudyMs.toFloat()).coerceIn(0f, 1f) * plotW
                canvas.drawLine(sx, padTop, sx, padTop + plotH, dividerPaint)
            }
        }

        // Map recorded score changes onto compacted study-time [0..totalStudyMs]
        val sortedPts = points.sortedBy { it.timeMs }
        val rawNodes = ArrayList<Pair<Long, Int>>(sortedPts.size * 2 + 2)
        rawNodes.add(0L to 80)

        val holdWindowMs = maxOf(60_000L, totalStudyMs / 45L)
        for (pt in sortedPts) {
            val uMs = toStudyElapsedMs(pt.timeMs, intervals).coerceIn(0L, totalStudyMs)
            val sc = pt.score.coerceIn(0, 100)
            val prev = rawNodes.last()
            if (uMs <= prev.first) {
                rawNodes[rawNodes.lastIndex] = prev.first to sc
                continue
            }
            // Hold previous score flat up to a small smooth-transition lead before the change
            val holdMs = uMs - holdWindowMs
            if (sc != prev.second && holdMs > prev.first) {
                rawNodes.add(holdMs to prev.second)
            }
            rawNodes.add(uMs to sc)
        }
        val tail = rawNodes.last()
        if (totalStudyMs > tail.first) {
            rawNodes.add(totalStudyMs to tail.second)
        }

        // Convert to screen coordinates and merge points closer than 2.5dp so stroke stays uniform and clean
        val minGapPx = dpF(2.5f)
        val xsList = ArrayList<Float>(rawNodes.size)
        val ysList = ArrayList<Float>(rawNodes.size)
        for ((uMs, sc) in rawNodes) {
            val x = padLeft + (uMs.toFloat() / totalStudyMs.toFloat()).coerceIn(0f, 1f) * plotW
            val y = yFor(sc)
            if (xsList.isNotEmpty() && (x - xsList.last()) < minGapPx) {
                if (uMs == totalStudyMs) {
                    xsList[xsList.lastIndex] = x
                }
                ysList[ysList.lastIndex] = y
            } else {
                xsList.add(x)
                ysList.add(y)
            }
        }
        if (xsList.size == 1) {
            xsList.add(padLeft + plotW)
            ysList.add(ysList[0])
        }

        val n = xsList.size
        val xs = FloatArray(n) { xsList[it] }
        val ys = FloatArray(n) { ysList[it] }

        // Monotone cubic Hermite tangents (Fritsch-Carlson): smooth curves, zero overshoot, uniform stroke
        val m = FloatArray(n)
        val sec = FloatArray(n - 1)
        for (i in 0 until n - 1) {
            val dx = (xs[i + 1] - xs[i]).coerceAtLeast(0.5f)
            sec[i] = (ys[i + 1] - ys[i]) / dx
        }
        m[0] = sec[0]
        m[n - 1] = sec[n - 2]
        for (i in 1 until n - 1) {
            m[i] = if (sec[i - 1] * sec[i] <= 0f) 0f else (sec[i - 1] + sec[i]) * 0.5f
        }
        for (i in 0 until n - 1) {
            if (kotlin.math.abs(sec[i]) < 1e-6f) {
                m[i] = 0f
                m[i + 1] = 0f
            } else {
                val a = m[i] / sec[i]
                val b = m[i + 1] / sec[i]
                val hypot = kotlin.math.sqrt((a * a + b * b).toDouble()).toFloat()
                if (hypot > 3f) {
                    val scale = 3f / hypot
                    m[i] = scale * a * sec[i]
                    m[i + 1] = scale * b * sec[i]
                }
            }
        }

        curvePath.reset()
        curvePath.moveTo(xs[0], ys[0])
        for (i in 0 until n - 1) {
            val hSeg = xs[i + 1] - xs[i]
            val c1x = xs[i] + hSeg / 3f
            val c1y = (ys[i] + m[i] * hSeg / 3f).coerceIn(padTop, padTop + plotH)
            val c2x = xs[i + 1] - hSeg / 3f
            val c2y = (ys[i + 1] - m[i + 1] * hSeg / 3f).coerceIn(padTop, padTop + plotH)
            curvePath.cubicTo(c1x, c1y, c2x, c2y, xs[i + 1], ys[i + 1])
        }

        // Subtle vertical gradient fill beneath curve
        fillPath.reset()
        fillPath.addPath(curvePath)
        fillPath.lineTo(xs[n - 1], padTop + plotH)
        fillPath.lineTo(xs[0], padTop + plotH)
        fillPath.close()
        val topFill = Color.argb(46, Color.red(accent), Color.green(accent), Color.blue(accent))
        val botFill = Color.argb(0, Color.red(accent), Color.green(accent), Color.blue(accent))
        fillPaint.shader = LinearGradient(0f, padTop, 0f, padTop + plotH, topFill, botFill, Shader.TileMode.CLAMP)
        canvas.drawPath(fillPath, fillPaint)

        // Draw clean, uniform-width smooth curve (no blobby intermediate dots)
        canvas.drawPath(curvePath, linePaint)

        // Single crisp indicator dot at the current right end
        canvas.drawCircle(xs[n - 1], ys[n - 1], dpF(3.5f), dotPaint)
        canvas.drawCircle(xs[n - 1], ys[n - 1], dpF(3.5f), dotRingPaint)

        // Bottom axis labels: first session start (left), elapsed study time (center), latest session time (right)
        val baseY = h - dpF(7f)
        timePaint.textAlign = Paint.Align.LEFT
        canvas.drawText(formatTime(intervals.first().first), padLeft, baseY, timePaint)
        timePaint.textAlign = Paint.Align.CENTER
        canvas.drawText("${formatDuration(totalStudyMs)} studied", padLeft + plotW / 2f, baseY, timePaint)
        timePaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(formatTime(intervals.last().second), w - padRight, baseY, timePaint)
    }
}
