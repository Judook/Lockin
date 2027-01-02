package com.lockin.app

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Minimal chat-bubble walkthrough for first-time users (and replayable from
 * Settings -> Miscellaneous -> View Tutorial).
 */
class TutorialOverlay(
    context: Context,
    private val onNavigatePage: (String) -> Unit,
    private val onFinish: () -> Unit
) : FrameLayout(context) {

    data class Step(
        val pageKey: String,
        val title: String,
        val message: String
    )

    private val steps = listOf(
        Step(
            pageKey = "HOME",
            title = "Home screen",
            message = "This is where you see if you're locked in or on a break. During breaks, tap End Break Early to start your next session right away and pick up extra score points. Need a quick session outside your schedule? Hit Instant Focus."
        ),
        Step(
            pageKey = "HOME",
            title = "Your daily score",
            message = "Every day starts at 80. Using your approved study apps steadily pushes it toward 100, while distracting apps drop it faster. The little curve only moves during active study sessions — breaks pause it."
        ),
        Step(
            pageKey = "TIMETABLE",
            title = "Timetable & extra breaks",
            message = "Set separate study windows for School Days and Holidays. You can also add one-time Extra Breaks inside a time window for days you need a breather. Everything here locks while a session is running."
        ),
        Step(
            pageKey = "APPS",
            title = "Apps to block",
            message = "Tick the apps that pull you off track. Or turn on Allowlist Mode if you'd rather block everything except a few apps. You can also give exception apps a 10-minute grace window at the start of a session."
        ),
        Step(
            pageKey = "WEBSITES",
            title = "Websites",
            message = "Add any domain here and LockIn blocks it — along with its subdomains — across browsers. Flip on \"Always\" for a site if you want it blocked even during breaks."
        ),
        Step(
            pageKey = "CALENDAR",
            title = "History & vacation",
            message = "Your daily scores and 7-day consistency streak build up here over the year. Taking real days off? Open Vacation from Home to pause all blocking between two dates."
        ),
        Step(
            pageKey = "DIGEST",
            title = "Notification digest",
            message = "With notification batching on, non-essential alerts stay quiet during study sessions and drop in here all at once when your break starts."
        ),
        Step(
            pageKey = "SETTINGS",
            title = "Settings",
            message = "Everything else lives in clean categories here. Most blocking options lock once a session starts so you can't talk yourself out of it halfway through."
        ),
        Step(
            pageKey = "SETTINGS_FOCUS",
            title = "Fine-tuning LockIn",
            message = "Pick your accent color (or Hue Shift) and font in Appearance. Here in Focus & Blocking, set your 5-second auto-redirect study app and approved apps. Under Notifications & Timers, you'll find daily app/site timers, the 5-min warning, and your block-screen exam countdown."
        ),
        Step(
            pageKey = "SETTINGS_MISC",
            title = "One last thing",
            message = "During a study session, LockIn switches to a stripped-down focus screen with only your timer, Emergency Bypass, 2-Minute Quick Break, and today's score graph. Backup & Restore saves everything to a .json file, and this tour is always right here under Miscellaneous."
        )
    )

    private var index = 0
    private val bubble: LinearLayout
    private val dotView: View
    private val stepBadge: TextView
    private val titleView: TextView
    private val msgView: TextView
    private val backBtn: Button
    private val nextBtn: Button

    init {
        setBackgroundColor(0x7A000000)
        isClickable = true
        isFocusable = true

        val dp = { v: Int -> UiTheme.dp(context, v) }

        bubble = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(16))
            elevation = dp(10).toFloat()
        }

        // Top row: tiny accent dot + title + step counter
        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        dotView = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(8), dp(8)).apply {
                rightMargin = dp(9)
            }
        }

        titleView = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTextColor(UiTheme.TEXT_PRIMARY)
            tag = "bold"
            typeface = UiTheme.typeface(context, true)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        stepBadge = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(UiTheme.TEXT_TERTIARY)
            typeface = UiTheme.typeface(context, false)
        }

        topRow.addView(dotView)
        topRow.addView(titleView)
        topRow.addView(stepBadge)
        bubble.addView(topRow)

        msgView = UiTheme.bodyText(context, "", secondary = false, sizeSp = 14.2f).apply {
            setTextColor(0xFFD8D4CD.toInt())
            setPadding(0, dp(10), 0, dp(16))
            setLineSpacing(dp(3).toFloat(), 1.08f)
        }
        bubble.addView(msgView)

        // Bottom controls: subtle Skip on left, Back + Next on right
        val controls = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val skipView = TextView(context).apply {
            text = "Skip"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(UiTheme.TEXT_TERTIARY)
            typeface = UiTheme.typeface(context, false)
            setPadding(dp(4), dp(8), dp(12), dp(8))
            setOnClickListener { close() }
        }
        val spacer = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        }

        backBtn = UiTheme.pillButton(context, "Back", UiTheme.PillStyle.SECONDARY, compact = true) {
            if (index > 0) {
                index--
                renderStep(animate = true)
            }
        }
        nextBtn = UiTheme.pillButton(context, "Next", UiTheme.PillStyle.PRIMARY, compact = true) {
            if (index < steps.lastIndex) {
                index++
                renderStep(animate = true)
            } else {
                close()
            }
        }

        controls.addView(skipView)
        controls.addView(spacer)
        controls.addView(backBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { rightMargin = dp(8) })
        controls.addView(nextBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        bubble.addView(controls)

        val lp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.BOTTOM
            leftMargin = dp(16)
            rightMargin = dp(16)
            bottomMargin = dp(20)
        }
        addView(bubble, lp)

        syncAccent()
        renderStep(animate = false)
    }

    fun syncAccent() {
        val acc = UiTheme.accent(context)
        val dp = { v: Int -> UiTheme.dp(context, v) }
        val r = dp(22).toFloat()
        val tail = dp(6).toFloat()
        val borderTint = Color.argb(
            90,
            Color.red(acc),
            Color.green(acc),
            Color.blue(acc)
        )
        bubble.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(0xFF191919.toInt())
            // Chat-bubble silhouette: rounded corners with a softer tail corner at bottom-left
            cornerRadii = floatArrayOf(r, r, r, r, r, r, tail, tail)
            setStroke(dp(1), borderTint)
        }
        dotView.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(acc)
        }
        UiTheme.stylePill(context, nextBtn, UiTheme.PillStyle.PRIMARY)
    }

    fun handleBack(): Boolean {
        if (index > 0) {
            index--
            renderStep(animate = true)
        } else {
            close()
        }
        return true
    }

    private fun renderStep(animate: Boolean) {
        val step = steps[index]
        onNavigatePage(step.pageKey)
        titleView.text = step.title
        msgView.text = step.message
        stepBadge.text = "${index + 1} / ${steps.size}"
        backBtn.visibility = if (index == 0) View.GONE else View.VISIBLE
        nextBtn.text = if (index == steps.lastIndex) "Got it" else "Next"

        if (animate && Prefs.animationsEnabled(context)) {
            bubble.alpha = 0.72f
            bubble.translationY = UiTheme.dp(context, 8).toFloat()
            bubble.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(170L)
                .setInterpolator(UiTheme.easeOutExpo())
                .start()
        } else {
            bubble.alpha = 1f
            bubble.translationY = 0f
        }
    }

    private fun close() {
        onFinish()
    }

    companion object {
        /** Minimal first-run prompt asking if the user wants the quick walkthrough. */
        fun showFirstRunPrompt(
            context: Context,
            onStart: () -> Unit,
            onSkip: () -> Unit
        ) {
            val dialog = Dialog(context)
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
            dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            dialog.setCancelable(true)
            dialog.setOnCancelListener { onSkip() }

            val dp = { v: Int -> UiTheme.dp(context, v) }
            val r = dp(22).toFloat()
            val tail = dp(6).toFloat()
            val acc = UiTheme.accent(context)
            val borderTint = Color.argb(85, Color.red(acc), Color.green(acc), Color.blue(acc))

            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    setColor(UiTheme.SURFACE)
                    cornerRadii = floatArrayOf(r, r, r, r, r, r, tail, tail)
                    setStroke(dp(1), borderTint)
                }
                setPadding(dp(22), dp(20), dp(22), dp(20))
            }

            val headerRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val dot = View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(acc)
                }
                layoutParams = LinearLayout.LayoutParams(dp(8), dp(8)).apply {
                    rightMargin = dp(9)
                }
            }
            val title = TextView(context).apply {
                text = "First time here?"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                setTextColor(UiTheme.TEXT_PRIMARY)
                tag = "bold"
                typeface = UiTheme.typeface(context, true)
            }
            headerRow.addView(dot)
            headerRow.addView(title)
            card.addView(headerRow)

            card.addView(
                UiTheme.bodyText(
                    context,
                    "Want a quick walkthrough of how LockIn works? Takes under a minute, and you can skip anytime.",
                    secondary = true,
                    sizeSp = 14f
                ).apply {
                    setPadding(0, dp(10), 0, dp(16))
                }
            )

            val skipBtn = UiTheme.pillButton(context, "Skip", UiTheme.PillStyle.SECONDARY, compact = true) {
                dialog.dismiss()
                onSkip()
            }
            val startBtn = UiTheme.pillButton(context, "Show me around", UiTheme.PillStyle.PRIMARY, compact = true) {
                dialog.dismiss()
                onStart()
            }
            card.addView(UiTheme.buttonRow(context, skipBtn, startBtn, topMarginDp = 2))

            val wrap = FrameLayout(context).apply {
                setPadding(dp(22), dp(22), dp(22), dp(22))
                addView(card)
            }
            dialog.setContentView(wrap)
            dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            dialog.show()
        }
    }
}
