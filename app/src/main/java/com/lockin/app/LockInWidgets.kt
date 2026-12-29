package com.lockin.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View
import android.widget.RemoteViews

/**
 * Widget 1: Clean matte-dark Today's Discipline Score (colored with today's score gradient)
 * with the compact 7-day circle strip directly below.
 */
class DisciplineWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, mgr: AppWidgetManager, ids: IntArray) {
        for (id in ids) {
            LockInWidgets.updateDisciplineWidget(c, mgr, id)
        }
    }
}

/**
 * Widget 2: Compact Exam Countdown showing only the big days-left number and exam name beneath.
 */
class CountdownWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, mgr: AppWidgetManager, ids: IntArray) {
        for (id in ids) {
            LockInWidgets.updateCountdownWidget(c, mgr, id)
        }
    }
}

object LockInWidgets {
    fun updateAll(c: Context) {
        try {
            val mgr = AppWidgetManager.getInstance(c)
            val discIds = mgr.getAppWidgetIds(ComponentName(c, DisciplineWidgetProvider::class.java))
            for (id in discIds) updateDisciplineWidget(c, mgr, id)

            val cdIds = mgr.getAppWidgetIds(ComponentName(c, CountdownWidgetProvider::class.java))
            for (id in cdIds) updateCountdownWidget(c, mgr, id)
        } catch (_: Exception) { }
    }

    private fun openAppPi(c: Context, reqCode: Int): PendingIntent {
        val intent = Intent(c, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(
            c, reqCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun updateDisciplineWidget(c: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val rv = RemoteViews(c.packageName, R.layout.widget_discipline)
        val todayStat = Discipline.todayStats(c)
        val hasToday = todayStat.hasActivity()
        val score = if (hasToday) todayStat.score() else null
        val scoreColor = if (score != null) Discipline.scoreColor(score) else UiTheme.TEXT_SECONDARY

        rv.setTextViewText(R.id.widget_score_val, if (score != null) "$score" else "—")
        rv.setTextColor(R.id.widget_score_val, scoreColor)
        rv.setViewVisibility(R.id.widget_score_den, if (score != null) View.VISIBLE else View.GONE)

        val stripBmp = render7DayStripBitmap(c)
        rv.setImageViewBitmap(R.id.widget_strip_img, stripBmp)
        rv.setOnClickPendingIntent(R.id.widget_discipline_root, openAppPi(c, 9201))

        mgr.updateAppWidget(appWidgetId, rv)
    }

    fun updateCountdownWidget(c: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val rv = RemoteViews(c.packageName, R.layout.widget_countdown)
        val daysLeft = Prefs.countdownDaysLeft(c)
        val label = Prefs.countdownLabel(c).ifEmpty { "Exam" }
        val acc = Prefs.accentColor(c)

        if (daysLeft != null) {
            rv.setTextViewText(R.id.widget_cd_days, "${maxOf(0, daysLeft)}")
            rv.setTextColor(R.id.widget_cd_days, acc)
            rv.setTextViewText(R.id.widget_cd_name, label)
        } else {
            rv.setTextViewText(R.id.widget_cd_days, "—")
            rv.setTextColor(R.id.widget_cd_days, UiTheme.TEXT_SECONDARY)
            rv.setTextViewText(R.id.widget_cd_name, "Set Exam")
        }
        rv.setOnClickPendingIntent(R.id.widget_countdown_root, openAppPi(c, 9202))

        mgr.updateAppWidget(appWidgetId, rv)
    }

    private fun render7DayStripBitmap(c: Context): Bitmap {
        val days = Discipline.last7DaysScores(c)
        val d = c.resources.displayMetrics.density.coerceAtLeast(2f)
        val w = (210f * d).toInt()
        val h = (34f * d).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.1f * d
            color = UiTheme.STROKE
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = UiTheme.TEXT_SECONDARY
            textSize = 9.5f * d
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val count = days.size.coerceAtLeast(1)
        val stepX = w.toFloat() / count
        val radius = 5.4f * d
        val dotY = 9.5f * d
        val labelY = 28.5f * d

        for (i in 0 until count) {
            val (letter, sc) = days[i]
            val cx = stepX * i + stepX * 0.5f
            fillPaint.color = Discipline.scoreColor(sc)
            canvas.drawCircle(cx, dotY, radius, fillPaint)
            if (sc == null) {
                canvas.drawCircle(cx, dotY, radius, strokePaint)
            }
            canvas.drawText(letter, cx, labelY, textPaint)
        }
        return bmp
    }
}
