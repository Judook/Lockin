package com.lockin.app

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.sin

/**
 * High-craft 1.9-second opening animation (no extra text, not lengthened):
 * - Padlock rises smoothly with exponential ease-out
 * - Shackle drops with crisp mechanical spring & triggers subtle body recoil on impact
 * - Keyhole gleams with accent color as twin matte rings radiate cleanly from lock center
 * - "LockIn" rises with subtle letter-spacing settle alongside a center-out accent hairline
 * - Seamless dissolve into the dashboard
 */
class LockSplashOverlay(context: Context, private val onFinished: () -> Unit) : FrameLayout(context) {
    private val lockCanvas = AnimatedLockView(context)
    private val titleView: TextView
    private val dividerView: View

    init {
        setBackgroundColor(UiTheme.BG)
        isClickable = true
        isFocusable = true

        val stack = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            clipChildren = false
            clipToPadding = false
        }

        val lockSize = UiTheme.dp(context, 122)
        stack.addView(lockCanvas, LinearLayout.LayoutParams(lockSize, lockSize))

        titleView = TextView(context).apply {
            text = "LockIn"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 33f)
            setTextColor(UiTheme.TEXT_PRIMARY)
            tag = "bold"
            typeface = UiTheme.typeface(context, true)
            gravity = Gravity.CENTER
            letterSpacing = 0.09f
            alpha = 0f
            scaleX = 0.94f
            scaleY = 0.94f
            translationY = UiTheme.dp(context, 14).toFloat()
            setPadding(UiTheme.dp(context, 24), UiTheme.dp(context, 10), UiTheme.dp(context, 24), UiTheme.dp(context, 10))
        }
        stack.addView(
            titleView,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )

        dividerView = View(context).apply {
            setBackgroundColor(UiTheme.accent(context))
            scaleX = 0f
            alpha = 0f
        }
        stack.addView(dividerView, LinearLayout.LayoutParams(UiTheme.dp(context, 84), UiTheme.dp(context, 2)))

        addView(
            stack,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        )
    }

    fun play() {
        val expoOut = PathInterpolator(0.22f, 1f, 0.36f, 1f)
        val snapSpring = PathInterpolator(0.34f, 1.56f, 0.64f, 1f)

        // Phase 1: Padlock rises & fades in crisply (0 -> 420ms)
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 420L
            interpolator = expoOut
            addUpdateListener {
                val p = it.animatedValue as Float
                lockCanvas.fade = p
                lockCanvas.bodyScale = 0.84f + 0.16f * p
                lockCanvas.enterOffset = (1f - p) * 0.08f
                lockCanvas.invalidate()
            }
            start()
        }

        // Phase 2: Shackle drops and snaps mechanically into the body (170 -> 700ms)
        ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = 170L
            duration = 530L
            interpolator = snapSpring
            addUpdateListener {
                lockCanvas.lockProgress = it.animatedValue as Float
                lockCanvas.invalidate()
            }
            start()
        }

        // Phase 3: Mechanical recoil + keyhole accent gleam right on shackle impact (520 -> 860ms)
        ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = 520L
            duration = 340L
            interpolator = expoOut
            addUpdateListener {
                val p = it.animatedValue as Float
                lockCanvas.recoil = sin(p * Math.PI).toFloat() * (1f - p * 0.45f)
                lockCanvas.gleam = p
                lockCanvas.invalidate()
            }
            start()
        }

        // Phase 4: Dual concentric matte accent rings radiating from lock center
        ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = 530L
            duration = 720L
            interpolator = expoOut
            addUpdateListener {
                lockCanvas.ring1 = it.animatedValue as Float
                lockCanvas.invalidate()
            }
            start()
        }
        ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = 680L
            duration = 680L
            interpolator = expoOut
            addUpdateListener {
                lockCanvas.ring2 = it.animatedValue as Float
                lockCanvas.invalidate()
            }
            start()
        }

        // Phase 5: Wordmark rises with letter-spacing settle + center-out accent hairline
        titleView.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .translationY(0f)
            .setStartDelay(540L)
            .setDuration(520L)
            .setInterpolator(expoOut)
            .start()

        ValueAnimator.ofFloat(0.09f, 0.01f).apply {
            startDelay = 540L
            duration = 560L
            interpolator = expoOut
            addUpdateListener {
                titleView.letterSpacing = it.animatedValue as Float
            }
            start()
        }

        dividerView.animate()
            .alpha(0.92f)
            .scaleX(1f)
            .setStartDelay(720L)
            .setDuration(420L)
            .setInterpolator(expoOut)
            .start()

        // Phase 6: Seamless upward dissolve out (total ~1.92s)
        animate()
            .alpha(0f)
            .translationY(-UiTheme.dp(context, 12).toFloat())
            .setStartDelay(1560L)
            .setDuration(360L)
            .setInterpolator(expoOut)
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    onFinished()
                }
            })
            .start()
    }

    private class AnimatedLockView(context: Context) : View(context) {
        var fade = 0f
        var bodyScale = 0.84f
        var enterOffset = 0.08f
        var lockProgress = 0f
        var recoil = 0f
        var gleam = 0f
        var ring1 = 0f
        var ring2 = 0f

        private val accColor = UiTheme.accent(context)

        private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = UiTheme.TEXT_PRIMARY
            style = Paint.Style.FILL
        }
        private val shacklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = UiTheme.TEXT_PRIMARY
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        private val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = UiTheme.BG
            style = Paint.Style.FILL
        }
        private val gleamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accColor
            style = Paint.Style.FILL
        }
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accColor
            style = Paint.Style.STROKE
        }
        private val bodyRect = RectF()
        private val shackleRect = RectF()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val cx = w / 2f
            val cy = h / 2f
            val alphaInt = (fade * 255f).toInt().coerceIn(0, 255)

            // Twin concentric rings centered on padlock body
            val ringCy = cy + h * 0.08f
            if (ring1 > 0f && ring1 < 1f) {
                ringPaint.strokeWidth = w * (0.020f * (1f - ring1 * 0.45f))
                ringPaint.alpha = ((1f - ring1) * 155f).toInt().coerceIn(0, 255)
                canvas.drawCircle(cx, ringCy, w * (0.24f + ring1 * 0.25f), ringPaint)
            }
            if (ring2 > 0f && ring2 < 1f) {
                ringPaint.strokeWidth = w * (0.012f * (1f - ring2 * 0.35f))
                ringPaint.alpha = ((1f - ring2) * 95f).toInt().coerceIn(0, 255)
                canvas.drawCircle(cx, ringCy, w * (0.22f + ring2 * 0.27f), ringPaint)
            }

            canvas.save()
            val recoilY = recoil * h * 0.026f
            val sx = bodyScale * (1f + recoil * 0.032f)
            val sy = bodyScale * (1f - recoil * 0.038f)
            canvas.translate(0f, enterOffset * h + recoilY)
            canvas.scale(sx, sy, cx, cy)

            val shackleLift = (1f - lockProgress.coerceIn(0f, 1.05f)) * (h * 0.14f)
            val shackleW = w * 0.27f
            val shackleTop = h * 0.24f - shackleLift
            val shackleBottom = h * 0.48f - shackleLift

            shacklePaint.strokeWidth = w * 0.052f
            shacklePaint.alpha = alphaInt
            shackleRect.set(cx - shackleW / 2f, shackleTop, cx + shackleW / 2f, shackleTop + shackleW)
            canvas.drawArc(shackleRect, 180f, 180f, false, shacklePaint)
            canvas.drawLine(cx - shackleW / 2f, shackleTop + shackleW / 2f, cx - shackleW / 2f, shackleBottom, shacklePaint)
            canvas.drawLine(cx + shackleW / 2f, shackleTop + shackleW / 2f, cx + shackleW / 2f, shackleBottom, shacklePaint)

            bodyPaint.alpha = alphaInt
            val bodyW = w * 0.45f
            val bodyH = h * 0.31f
            val bodyTop = h * 0.44f
            bodyRect.set(cx - bodyW / 2f, bodyTop, cx + bodyW / 2f, bodyTop + bodyH)
            val corner = w * 0.072f
            canvas.drawRoundRect(bodyRect, corner, corner, bodyPaint)

            holePaint.alpha = alphaInt
            val khY = bodyTop + bodyH * 0.42f
            canvas.drawCircle(cx, khY, w * 0.036f, holePaint)
            canvas.drawRect(cx - w * 0.017f, khY, cx + w * 0.017f, bodyTop + bodyH * 0.74f, holePaint)

            // Subtle accent gleam inside keyhole right after locking
            if (gleam > 0f) {
                gleamPaint.alpha = (gleam * alphaInt * 0.85f).toInt().coerceIn(0, 255)
                canvas.drawCircle(cx, khY, w * 0.018f * gleam, gleamPaint)
            }

            canvas.restore()
        }
    }
}
