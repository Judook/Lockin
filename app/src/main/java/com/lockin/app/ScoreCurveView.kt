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
import java.util.Date
import java.util.Locale

/**
 * Minimal, theme-matched daily Discipline Score curve view for the Home screen.
 * Uses monotone cubic Hermite interpolation so curves stay smooth without overshooting 0..100.
 */
class ScoreCurveView(context: Context) : View(context) {
    private var points: List<Discipline.ScorePoint> = emptyList()
    private var lastAccent: Int = 0
    private var lastFontKey: String = ""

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
        color = Color.argb(95, 42, 42, 46)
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
        if (points == newPoints && lastAccent == accent && lastFontKey == fontKey) return
        points = newPoints
        lastAccent = accent
        lastFontKey = fontKey
        invalidate()
    }

    private fun formatTime(ms: Long): String =
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(ms))

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val tf = UiTheme.typeface(context, false)
        val accent = UiTheme.accent(context)

        borderPaint.strokeWidth = dpF(1f)
        gridPaint.strokeWidth = dpF(0.8f)
        linePaint.strokeWidth = dpF(2.2f)
        linePaint.color = accent
        dotPaint.color = accent
        dotRingPaint.strokeWidth = dpF(1.8f)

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

        if (points.isEmpty()) {
            val fm = emptyPaint.fontMetrics
            val cy = h / 2f - (fm.ascent + fm.descent) / 2f
            canvas.drawText("Score curve starts with today's first activity", w / 2f, cy, emptyPaint)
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

        // Map timestamps onto X-axis
        val n = points.size
        val xs = FloatArray(n)
        val ys = FloatArray(n)
        if (n == 1) {
            xs[0] = padLeft + plotW
            ys[0] = yFor(points[0].score)
            // Flat reference line from start to current dot
            canvas.drawLine(padLeft, ys[0], xs[0], ys[0], linePaint)
            canvas.drawCircle(xs[0], ys[0], dpF(4f), dotPaint)
            canvas.drawCircle(xs[0], ys[0], dpF(4f), dotRingPaint)
            timePaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(formatTime(points[0].timeMs), w - padRight, h - dpF(7f), timePaint)
            return
        }

        val tMin = points.first().timeMs
        val tMax = points.last().timeMs
        val span = (tMax - tMin).coerceAtLeast(0L)
        for (i in 0 until n) {
            val frac = if (span >= 1000L) {
                ((points[i].timeMs - tMin).toFloat() / span.toFloat()).coerceIn(0f, 1f)
            } else {
                i.toFloat() / (n - 1).toFloat()
            }
            xs[i] = padLeft + frac * plotW
            ys[i] = yFor(points[i].score)
        }

        // Compute monotone cubic Hermite tangents (Fritsch-Carlson) for smooth, overshoot-free curve
        val m = FloatArray(n)
        val sec = FloatArray(n - 1)
        val dx = FloatArray(n - 1)
        for (i in 0 until n - 1) {
            dx[i] = (xs[i + 1] - xs[i]).coerceAtLeast(0.001f)
            sec[i] = (ys[i + 1] - ys[i]) / dx[i]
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
        val topFill = Color.argb(52, Color.red(accent), Color.green(accent), Color.blue(accent))
        val botFill = Color.argb(0, Color.red(accent), Color.green(accent), Color.blue(accent))
        fillPaint.shader = LinearGradient(0f, padTop, 0f, padTop + plotH, topFill, botFill, Shader.TileMode.CLAMP)
        canvas.drawPath(fillPath, fillPaint)

        // Draw smooth curve
        canvas.drawPath(curvePath, linePaint)

        // Minimal point markers (avoid clutter if many points)
        if (n <= 24) {
            val smallR = dpF(2.4f)
            for (i in 0 until n - 1) {
                canvas.drawCircle(xs[i], ys[i], smallR, dotPaint)
            }
        }
        // Highlight latest point
        canvas.drawCircle(xs[n - 1], ys[n - 1], dpF(4f), dotPaint)
        canvas.drawCircle(xs[n - 1], ys[n - 1], dpF(4f), dotRingPaint)

        // Minimal bottom time labels
        val baseY = h - dpF(7f)
        timePaint.textAlign = Paint.Align.LEFT
        canvas.drawText(formatTime(tMin), padLeft, baseY, timePaint)
        timePaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(formatTime(tMax), w - padRight, baseY, timePaint)
        if (span >= 20L * 60_000L) {
            timePaint.textAlign = Paint.Align.CENTER
            canvas.drawText(formatTime((tMin + tMax) / 2L), padLeft + plotW / 2f, baseY, timePaint)
        }
    }
}
