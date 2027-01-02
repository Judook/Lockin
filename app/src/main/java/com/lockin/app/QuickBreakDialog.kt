package com.lockin.app

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Quick 2-Minute Break (1 per hour, launched from Settings):
 * - Asks 2 strongly demotivating confirmation questions (Exam Prep & Necessity)
 * - Choosing any cancel/reconsider option dismisses immediately without using the hourly allowance
 * - Passing both pauses all restrictions for 2 minutes
 */
object QuickBreakDialog {
    private data class PromptQuestion(
        val tagLabel: String,
        val prompt: String,
        val proceedOption: String,
        val reconsiderOptions: List<String>
    )

    private val questions = listOf(
        PromptQuestion(
            tagLabel = "Exam Prep Reality Check",
            prompt = "Think about your upcoming exams right now. Every 2-minute distraction shatters deep focus and costs 15–20 minutes to rebuild. Are you genuinely willing to throw away your exam preparation momentum right now?",
            proceedOption = "Yes, I still insist on breaking my exam focus for 2 minutes",
            reconsiderOptions = listOf(
                "No — my exam rank and score matter far more than this",
                "You're right — I'll stay locked in and finish this study block",
                "No — my future self will regret giving in to distraction"
            )
        ),
        PromptQuestion(
            tagLabel = "Necessity Check",
            prompt = "Be completely honest with yourself: is this 2-minute break an actual, unavoidable necessity — or is your brain just hunting for an easy escape from difficult study material?",
            proceedOption = "It is strictly necessary and genuinely cannot wait until break time",
            reconsiderOptions = listOf(
                "Honestly, it can wait until my scheduled break",
                "I'm just avoiding tough problems right now — keep me locked in",
                "Not truly necessary — I'll push through and keep studying"
            )
        )
    )

    fun launch(activity: Activity, onActivated: () -> Unit) {
        if (!Prefs.inSession(activity)) {
            Toast.makeText(activity, "Quick 2-minute breaks are only needed during active focus sessions.", Toast.LENGTH_SHORT).show()
            return
        }
        if (!Prefs.canUseQuickBreak(activity)) {
            val mins = Prefs.quickBreakCooldownMinutes(activity)
            Toast.makeText(
                activity,
                "Hourly quick break already used. Available again in ${mins}m.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(true)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val card = UiTheme.card(activity, bg = UiTheme.SURFACE, stroke = UiTheme.STROKE).apply {
            setPadding(
                UiTheme.dp(activity, 22),
                UiTheme.dp(activity, 22),
                UiTheme.dp(activity, 22),
                UiTheme.dp(activity, 20)
            )
        }

        val progressText = UiTheme.bodyText(activity, "", secondary = true, sizeSp = 13f)
        val questionText = TextView(activity).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18.5f)
            setTextColor(UiTheme.TEXT_PRIMARY)
            tag = "bold"
            typeface = UiTheme.typeface(activity, true)
            setLineSpacing(UiTheme.dp(activity, 3).toFloat(), 1.08f)
            setPadding(0, UiTheme.dp(activity, 8), 0, UiTheme.dp(activity, 14))
        }
        val optionsBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
        }

        val cancelBtn = UiTheme.pillButton(activity, "Stay Locked In", UiTheme.PillStyle.PRIMARY, compact = true) {
            dialog.dismiss()
        }

        card.addView(progressText)
        card.addView(questionText)
        card.addView(optionsBox)
        card.addView(cancelBtn, UiTheme.fullWidthLp(activity, topMarginDp = 16))

        val wrapper = ScrollView(activity).apply {
            addView(card)
            setPadding(
                UiTheme.dp(activity, 18),
                UiTheme.dp(activity, 18),
                UiTheme.dp(activity, 18),
                UiTheme.dp(activity, 18)
            )
        }
        dialog.setContentView(wrapper)
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

        var idx = 0

        fun renderQuestion() {
            val q = questions[idx]
            progressText.text = "Quick 2-Min Break  •  Question ${idx + 1} of ${questions.size}  •  ${q.tagLabel}"
            questionText.text = q.prompt

            optionsBox.removeAllViews()
            val allOptions = (listOf(q.proceedOption to true) + q.reconsiderOptions.map { it to false }).shuffled()

            for ((text, isProceed) in allOptions) {
                val btn = UiTheme.pillButton(activity, text, UiTheme.PillStyle.SECONDARY, compact = false) {
                    if (!isProceed) {
                        dialog.dismiss()
                        Discipline.recordWrongMcq(activity, "quick break")
                        Toast.makeText(
                            activity,
                            "Wrong answer (-7 discipline pts) — quick break cancelled. Stay focused.",
                            Toast.LENGTH_LONG
                        ).show()
                    } else if (idx + 1 < questions.size) {
                        idx++
                        if (Prefs.animationsEnabled(activity)) {
                            card.animate().alpha(0f).setDuration(100L).withEndAction {
                                renderQuestion()
                                card.translationY = UiTheme.dp(activity, 8).toFloat()
                                card.animate()
                                    .alpha(1f)
                                    .translationY(0f)
                                    .setDuration(180L)
                                    .setInterpolator(UiTheme.easeOutExpo())
                                    .start()
                            }.start()
                        } else {
                            renderQuestion()
                        }
                    } else {
                        dialog.dismiss()
                        if (Prefs.activateQuickBreak(activity)) {
                            NotificationBatcher.tickTransition(activity)
                            EventLog.add(activity, "Quick 2-minute break activated")
                            LockInTileService.requestUpdate(activity)
                            Toast.makeText(
                                activity,
                                "2-minute quick break active. Restrictions resume automatically in 2 minutes.",
                                Toast.LENGTH_LONG
                            ).show()
                            onActivated()
                        }
                    }
                }.apply {
                    gravity = Gravity.START or Gravity.CENTER_VERTICAL
                    textAlignment = TextView.TEXT_ALIGNMENT_VIEW_START
                    setPadding(
                        UiTheme.dp(activity, 18),
                        UiTheme.dp(activity, 13),
                        UiTheme.dp(activity, 18),
                        UiTheme.dp(activity, 13)
                    )
                }
                optionsBox.addView(btn, UiTheme.fullWidthLp(activity, topMarginDp = 10))
            }
        }

        renderQuestion()
        dialog.show()
    }
}
