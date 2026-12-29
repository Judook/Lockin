package com.lockin.app

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.app.Activity
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * Calm matte-dark full-screen block card displayed immediately over a blocked app or website.
 * Displays optional customizable live Exam Countdown, crisp cubic-bezier "You are distracted!" motion,
 * and smooth 5-second draining bar (honors Disable All Animations setting).
 * Shows a bottom-screen pill alert ("Go study, you distracted!") on redirect. Never kicks to homescreen.
 */
class BlockActivity : Activity() {
    companion object {
        @Volatile var isVisible = false
    }

    private val h = Handler(Looper.getMainLooper())
    private var secondsLeft = 5
    private var countdownView: TextView? = null
    private var progressFill: View? = null
    private var progressAnim: ObjectAnimator? = null
    private var redirected = false

    private lateinit var cardView: LinearLayout
    private lateinit var pulseDot: View
    private lateinit var distractedTitle: TextView
    private lateinit var accentRule: View
    private lateinit var detailsGroup: LinearLayout

    private val countdownTick = object : Runnable {
        override fun run() {
            if (isFinishing || redirected) return
            if (secondsLeft <= 0) {
                redirected = true
                Toast.makeText(applicationContext, "Go study, you distracted!", Toast.LENGTH_LONG).show()
                EventLog.add(this@BlockActivity, "Auto-redirected to ${studyAppLabel()} after 5s")
                launchStudyApp()
                return
            }
            val appName = studyAppLabel()
            countdownView?.text = "Opening $appName in ${secondsLeft}s..."
            if (!Prefs.animationsEnabled(this@BlockActivity)) {
                progressFill?.scaleX = secondsLeft / 5f
            }
            secondsLeft--
            h.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = UiTheme.BG
        window.navigationBarColor = UiTheme.BG

        val blockedPkg = intent.getStringExtra("blocked_pkg")
        val blockedSite = intent.getStringExtra("blocked_site")
        val timerReason = intent.getStringExtra("timer_reason")
        val tamper = intent.getBooleanExtra("tamper", false)
        if (!blockedPkg.isNullOrEmpty()) {
            Blocker.kill(this, blockedPkg)
        }

        val frame = FrameLayout(this).apply {
            setBackgroundColor(UiTheme.BG)
            setPadding(
                UiTheme.dp(this@BlockActivity, 24), UiTheme.dp(this@BlockActivity, 24),
                UiTheme.dp(this@BlockActivity, 24), UiTheme.dp(this@BlockActivity, 24)
            )
        }

        cardView = UiTheme.card(this, bg = UiTheme.SURFACE, stroke = UiTheme.STROKE).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(
                UiTheme.dp(this@BlockActivity, 26),
                UiTheme.dp(this@BlockActivity, 30),
                UiTheme.dp(this@BlockActivity, 26),
                UiTheme.dp(this@BlockActivity, 28)
            )
        }

        val acc = UiTheme.accent(this)

        pulseDot = View(this).apply {
            background = GradientDrawable().apply {
                this.shape = GradientDrawable.OVAL
                setColor(acc)
            }
            val sz = UiTheme.dp(this@BlockActivity, 10)
            layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
                bottomMargin = UiTheme.dp(this@BlockActivity, 10)
            }
        }

        val inFocus = Prefs.inSession(this)
        val eyebrowText = when {
            !timerReason.isNullOrEmpty() -> "LOCKIN  •  DAILY TIMER"
            !inFocus && !blockedSite.isNullOrEmpty() -> "LOCKIN  •  ALWAYS BLOCKED"
            else -> "LOCKIN  •  STUDY SESSION"
        }
        val eyebrow = UiTheme.bodyText(
            this,
            eyebrowText,
            secondary = true,
            sizeSp = 12f
        ).apply {
            letterSpacing = 0.12f
            gravity = Gravity.CENTER
            setTextColor(acc)
        }

        distractedTitle = TextView(this).apply {
            text = when {
                tamper -> "Settings Locked"
                !timerReason.isNullOrEmpty() -> "Time's Up!"
                !inFocus && !blockedSite.isNullOrEmpty() -> "Website Blocked"
                else -> "You are distracted!"
            }
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 29f)
            setTextColor(UiTheme.TEXT_PRIMARY)
            tag = "bold"
            typeface = UiTheme.typeface(this@BlockActivity, true)
            gravity = Gravity.CENTER
            setPadding(
                UiTheme.dp(this@BlockActivity, 12),
                UiTheme.dp(this@BlockActivity, 10),
                UiTheme.dp(this@BlockActivity, 12),
                UiTheme.dp(this@BlockActivity, 10)
            )
        }

        accentRule = View(this).apply {
            setBackgroundColor(acc)
            layoutParams = LinearLayout.LayoutParams(UiTheme.dp(this@BlockActivity, 92), UiTheme.dp(this@BlockActivity, 2)).apply {
                bottomMargin = UiTheme.dp(this@BlockActivity, 14)
            }
        }

        detailsGroup = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        // Optional live customizable Exam Countdown pill
        val cdHeadline = Prefs.countdownHeadline(this)
        if (!cdHeadline.isNullOrEmpty()) {
            val cdBox = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                background = UiTheme.cardDrawable(this@BlockActivity, bg = UiTheme.SURFACE_ALT, stroke = UiTheme.STROKE_SOFT, radiusDp = 16)
                setPadding(
                    UiTheme.dp(this@BlockActivity, 16),
                    UiTheme.dp(this@BlockActivity, 10),
                    UiTheme.dp(this@BlockActivity, 16),
                    UiTheme.dp(this@BlockActivity, 10)
                )
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = UiTheme.dp(this@BlockActivity, 14)
                }
            }
            val cdTitle = TextView(this).apply {
                text = cdHeadline
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                setTextColor(acc)
                tag = "bold"
                typeface = UiTheme.typeface(this@BlockActivity, true)
                gravity = Gravity.CENTER
            }
            cdBox.addView(cdTitle)
            val cdNote = Prefs.countdownNote(this)
            if (cdNote.isNotEmpty()) {
                val noteTv = UiTheme.bodyText(this, cdNote, secondary = true, sizeSp = 13f).apply {
                    gravity = Gravity.CENTER
                    setPadding(0, UiTheme.dp(this@BlockActivity, 3), 0, 0)
                }
                cdBox.addView(noteTv)
            }
            detailsGroup.addView(cdBox)
        }

        val cur = Schedule.current(this, Prefs.isHoliday(this))
        val untilLine = when {
            !timerReason.isNullOrEmpty() ->
                "$timerReason — resets at midnight"
            !inFocus && !blockedSite.isNullOrEmpty() ->
                "$blockedSite is set to Always Blocked (including break times)"
            Prefs.isInstantSessionActive(this) ->
                "Instant Focus active  (${Prefs.instantRemainingMinutes(this)}m left)"
            Prefs.isEarlySessionActive(this) ->
                "Started early  •  Locked until ${Schedule.fmt(Prefs.earlySessionTargetMin(this))}"
            cur != null -> {
                val left = maxOf(0, cur.second - Schedule.minutesNow(this))
                "Locked until ${Schedule.fmt(cur.second)}  (${left / 60}h ${left % 60}m left)"
            }
            else -> "Study session active"
        }
        val subtitle = UiTheme.bodyText(this, untilLine, secondary = true, sizeSp = 15f).apply {
            gravity = Gravity.CENTER
        }

        val missionView = UiTheme.bodyText(
            this,
            if (!timerReason.isNullOrEmpty()) "Daily time limit reached. Step away and stay focused."
            else "Stay locked in — return to your study session.",
            secondary = false,
            sizeSp = 15.5f
        ).apply {
            gravity = Gravity.CENTER
            setPadding(0, UiTheme.dp(this@BlockActivity, 14), 0, UiTheme.dp(this@BlockActivity, 8))
        }

        detailsGroup.addView(subtitle)
        detailsGroup.addView(missionView)

        if (Prefs.autoRedirectEnabled(this) && inFocus) {
            countdownView = UiTheme.bodyText(this, "", secondary = true, sizeSp = 13.5f).apply {
                gravity = Gravity.CENTER
                setTextColor(acc)
                setPadding(0, UiTheme.dp(this@BlockActivity, 12), 0, UiTheme.dp(this@BlockActivity, 6))
            }
            detailsGroup.addView(countdownView)

            val track = FrameLayout(this).apply {
                background = GradientDrawable().apply {
                    this.shape = GradientDrawable.RECTANGLE
                    setColor(UiTheme.SURFACE_ALT)
                    cornerRadius = UiTheme.dp(this@BlockActivity, 99).toFloat()
                }
                layoutParams = LinearLayout.LayoutParams(
                    UiTheme.dp(this@BlockActivity, 180),
                    UiTheme.dp(this@BlockActivity, 4)
                )
            }
            progressFill = View(this).apply {
                background = GradientDrawable().apply {
                    this.shape = GradientDrawable.RECTANGLE
                    setColor(acc)
                    cornerRadius = UiTheme.dp(this@BlockActivity, 99).toFloat()
                }
                pivotX = 0f
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            track.addView(progressFill)
            detailsGroup.addView(track)
        }

        val studyBtn = UiTheme.pillButton(this, "Return to ${studyAppLabel()}", UiTheme.PillStyle.PRIMARY) {
            redirected = true
            h.removeCallbacks(countdownTick)
            progressAnim?.cancel()
            launchStudyApp()
        }
        val openLockInBtn = UiTheme.pillButton(this, "Open LockIn", UiTheme.PillStyle.SECONDARY) {
            redirected = true
            h.removeCallbacks(countdownTick)
            progressAnim?.cancel()
            openLockIn()
        }

        detailsGroup.addView(studyBtn, UiTheme.fullWidthLp(this, topMarginDp = 22))
        detailsGroup.addView(openLockInBtn, UiTheme.fullWidthLp(this, topMarginDp = 10))

        cardView.addView(pulseDot)
        cardView.addView(eyebrow)
        cardView.addView(distractedTitle)
        cardView.addView(accentRule)
        cardView.addView(detailsGroup)

        frame.addView(
            cardView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )
        setContentView(frame)

        playDistractedAnimation()
        if (inFocus) startRedirectTimer()
    }

    private fun startRedirectTimer() {
        if (!Prefs.autoRedirectEnabled(this)) return
        redirected = false
        secondsLeft = 5
        h.removeCallbacks(countdownTick)
        h.post(countdownTick)

        progressAnim?.cancel()
        progressFill?.let { fill ->
            fill.scaleX = 1f
            if (Prefs.animationsEnabled(this)) {
                progressAnim = ObjectAnimator.ofFloat(fill, View.SCALE_X, 1f, 0f).apply {
                    duration = 5000L
                    interpolator = LinearInterpolator()
                    start()
                }
            }
        }
    }

    private fun playDistractedAnimation() {
        if (!Prefs.animationsEnabled(this)) {
            cardView.alpha = 1f; cardView.scaleX = 1f; cardView.scaleY = 1f; cardView.translationY = 0f
            pulseDot.alpha = 1f; pulseDot.scaleX = 1f; pulseDot.scaleY = 1f
            distractedTitle.alpha = 1f; distractedTitle.scaleX = 1f; distractedTitle.scaleY = 1f
            distractedTitle.translationX = 0f; distractedTitle.translationY = 0f
            accentRule.alpha = 0.92f; accentRule.scaleX = 1f
            detailsGroup.alpha = 1f; detailsGroup.translationY = 0f
            return
        }

        val expoOut = PathInterpolator(0.22f, 1f, 0.36f, 1f)
        val springOut = PathInterpolator(0.34f, 1.48f, 0.64f, 1f)

        cardView.alpha = 0f
        cardView.scaleX = 0.93f
        cardView.scaleY = 0.93f
        cardView.translationY = UiTheme.dp(this, 24).toFloat()
        cardView.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .translationY(0f)
            .setDuration(260L)
            .setInterpolator(expoOut)
            .start()

        AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(pulseDot, View.SCALE_X, 0.5f, 1.3f, 1f),
                ObjectAnimator.ofFloat(pulseDot, View.SCALE_Y, 0.5f, 1.3f, 1f),
                ObjectAnimator.ofFloat(pulseDot, View.ALPHA, 0f, 1f)
            )
            duration = 420L
            interpolator = expoOut
            start()
        }

        distractedTitle.alpha = 0f
        distractedTitle.scaleX = 0.86f
        distractedTitle.scaleY = 0.86f
        distractedTitle.translationY = UiTheme.dp(this, 10).toFloat()

        val popIn = AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(distractedTitle, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(distractedTitle, View.SCALE_X, 0.86f, 1f),
                ObjectAnimator.ofFloat(distractedTitle, View.SCALE_Y, 0.86f, 1f),
                ObjectAnimator.ofFloat(distractedTitle, View.TRANSLATION_Y, UiTheme.dp(this@BlockActivity, 10).toFloat(), 0f)
            )
            duration = 280L
            interpolator = springOut
        }
        val d = UiTheme.dp(this, 7).toFloat()
        val dampedShake = ObjectAnimator.ofFloat(
            distractedTitle, View.TRANSLATION_X,
            0f, -d, d * 0.85f, -d * 0.45f, d * 0.25f, 0f
        ).apply {
            duration = 340L
            interpolator = expoOut
        }
        AnimatorSet().apply {
            playSequentially(popIn, dampedShake)
            startDelay = 70L
            start()
        }

        accentRule.scaleX = 0f
        accentRule.alpha = 0f
        accentRule.animate()
            .scaleX(1f)
            .alpha(0.92f)
            .setStartDelay(190L)
            .setDuration(320L)
            .setInterpolator(expoOut)
            .start()

        detailsGroup.alpha = 0f
        detailsGroup.translationY = UiTheme.dp(this, 12).toFloat()
        detailsGroup.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay(220L)
            .setDuration(300L)
            .setInterpolator(expoOut)
            .start()
    }

    override fun onResume() {
        super.onResume()
        isVisible = true
    }

    override fun onPause() {
        isVisible = false
        h.removeCallbacks(countdownTick)
        progressAnim?.cancel()
        super.onPause()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        val blockedPkg = intent?.getStringExtra("blocked_pkg")
        if (!blockedPkg.isNullOrEmpty()) Blocker.kill(this, blockedPkg)
        playDistractedAnimation()
        if (Prefs.inSession(this)) startRedirectTimer()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        redirected = true
        h.removeCallbacks(countdownTick)
        progressAnim?.cancel()
        openLockIn()
    }

    private fun studyAppLabel(): String {
        val pkg = Prefs.resolveStudyAppPkg(this) ?: return "Study App"
        return try {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        } catch (_: Exception) {
            "Study App"
        }
    }

    private fun launchStudyApp() {
        val pkg = Prefs.resolveStudyAppPkg(this)
        val launch = if (pkg != null) packageManager.getLaunchIntentForPackage(pkg) else null
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            try {
                startActivity(launch)
            } catch (_: Exception) {
                openLockIn()
            }
        } else {
            openLockIn()
        }
        finish()
        overridePendingTransition(0, 0)
    }

    private fun openLockIn() {
        try {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            )
        } catch (_: Exception) { }
        finish()
        overridePendingTransition(0, 0)
    }
}
