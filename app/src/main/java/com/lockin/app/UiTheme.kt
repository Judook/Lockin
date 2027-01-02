package com.lockin.app

import android.animation.LayoutTransition
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.animation.PathInterpolator
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import kotlin.random.Random

/**
 * Minimalistic matte-dark design system with 32 classic web & editorial fonts,
 * dynamic accent color theming (16 presets, Random Preset, custom HSV picker,
 * and ultra-slow Gradual Hue Shift anchored at the selected color), rounded pill & icon buttons,
 * and silky cubic-bezier animations (with global Animations ON/OFF toggle).
 */
object UiTheme {
    const val BG = 0xFF0E0E0E.toInt()
    const val SURFACE = 0xFF171717.toInt()
    const val SURFACE_ALT = 0xFF1E1E1E.toInt()
    const val STROKE = 0xFF2B2B2B.toInt()
    const val STROKE_SOFT = 0xFF242424.toInt()

    const val TEXT_PRIMARY = 0xFFEDEAE4.toInt()
    const val TEXT_SECONDARY = 0xFFA39E95.toInt()
    const val TEXT_TERTIARY = 0xFF6E6A63.toInt()

    const val BTN_SECONDARY_BG = 0xFF212121.toInt()
    const val BTN_SECONDARY_STROKE = 0xFF343434.toInt()
    const val BTN_SECONDARY_FG = 0xFFEDEAE4.toInt()

    const val BTN_DISABLED_BG = 0xFF181818.toInt()
    const val BTN_DISABLED_FG = 0xFF55524C.toInt()

    const val BTN_DANGER_BG = 0xFF281A1A.toInt()
    const val BTN_DANGER_STROKE = 0xFF472C2C.toInt()
    const val BTN_DANGER_FG = 0xFFE6C8C8.toInt()

    const val STATUS_WARN = 0xFFC7A876.toInt()

    data class AccentPreset(val name: String, val color: Int)

    val accentPresets = listOf(
        AccentPreset("Sage Green", 0xFF7FA37C.toInt()),
        AccentPreset("Forest", 0xFF4E7A5B.toInt()),
        AccentPreset("Olive Moss", 0xFF8A9462.toInt()),
        AccentPreset("Pine Teal", 0xFF568783.toInt()),
        AccentPreset("Warm Ivory", 0xFFE6E1D8.toInt()),
        AccentPreset("Sandstone", 0xFFC8B89D.toInt()),
        AccentPreset("Amber Ochre", 0xFFC4A26E.toInt()),
        AccentPreset("Copper Clay", 0xFFB97B56.toInt()),
        AccentPreset("Terracotta", 0xFFB87868.toInt()),
        AccentPreset("Dusty Rose", 0xFFB07E87.toInt()),
        AccentPreset("Burgundy", 0xFF8C4E56.toInt()),
        AccentPreset("Muted Plum", 0xFF9C7D99.toInt()),
        AccentPreset("Lavender Ash", 0xFF8E84A8.toInt()),
        AccentPreset("Slate Blue", 0xFF7794B0.toInt()),
        AccentPreset("Nordic Blue", 0xFF597594.toInt()),
        AccentPreset("Steel", 0xFF8E959B.toInt())
    )

    data class FontChoice(
        val key: String,
        val label: String,
        val regularAsset: String,
        val boldAsset: String,
        val category: String
    )

    // 32 classic web & editorial fonts (9 Serif, 10 Sans-Serif, 1 Monospace)
    val fonts = listOf(
        // Serif
        FontChoice("times", "Times (Nimbus Roman)", "fonts/nimbus_roman_regular.otf", "fonts/nimbus_roman_bold.otf", "Serif"),
        FontChoice("palatino", "Palatino", "fonts/palatino_regular.otf", "fonts/palatino_bold.otf", "Serif"),
        FontChoice("century", "Century Schoolbook", "fonts/century_regular.otf", "fonts/century_bold.otf", "Serif"),
        FontChoice("noto", "Noto Serif", "fonts/noto_serif_regular.ttf", "fonts/noto_serif_bold.ttf", "Serif"),
        FontChoice("caladea", "Cambria (Caladea)", "fonts/caladea_regular.ttf", "fonts/caladea_bold.ttf", "Serif"),
        FontChoice("bookman", "Bookman", "fonts/bookman_regular.otf", "fonts/bookman_bold.otf", "Serif"),
        FontChoice("liberationserif", "Liberation Serif", "fonts/liberation_serif_regular.ttf", "fonts/liberation_serif_bold.ttf", "Serif"),
        FontChoice("notoserifdisplay", "Noto Serif Display", "fonts/noto_serif_display_regular.ttf", "fonts/noto_serif_display_bold.ttf", "Serif"),
        FontChoice("dejavuserif", "DejaVu Serif", "fonts/dejavu_serif_regular.ttf", "fonts/dejavu_serif_bold.ttf", "Serif"),
        FontChoice("playfair", "Playfair Display", "fonts/playfair_regular.ttf", "fonts/playfair_bold.ttf", "Serif"),
        FontChoice("lora", "Lora", "fonts/lora_regular.ttf", "fonts/lora_bold.ttf", "Serif"),
        FontChoice("ebgaramond", "EB Garamond", "fonts/eb_garamond_regular.ttf", "fonts/eb_garamond_bold.ttf", "Serif"),
        FontChoice("merriweather", "Merriweather", "fonts/merriweather_regular.ttf", "fonts/merriweather_bold.ttf", "Serif"),
        FontChoice("fraunces", "Fraunces", "fonts/fraunces_regular.ttf", "fonts/fraunces_bold.ttf", "Serif"),
        // Sans-Serif
        FontChoice("inter", "Inter", "fonts/inter_regular.otf", "fonts/inter_bold.otf", "Sans-Serif"),
        FontChoice("interdisplay", "Inter Display", "fonts/inter_display_regular.otf", "fonts/inter_display_bold.otf", "Sans-Serif"),
        FontChoice("helvetica", "Helvetica (Nimbus Sans)", "fonts/nimbus_sans_regular.otf", "fonts/nimbus_sans_bold.otf", "Sans-Serif"),
        FontChoice("carlito", "Calibri (Carlito)", "fonts/carlito_regular.ttf", "fonts/carlito_bold.ttf", "Sans-Serif"),
        FontChoice("liberationsans", "Arial (Liberation Sans)", "fonts/liberation_sans_regular.ttf", "fonts/liberation_sans_bold.ttf", "Sans-Serif"),
        FontChoice("notosans", "Noto Sans", "fonts/noto_sans_regular.ttf", "fonts/noto_sans_bold.ttf", "Sans-Serif"),
        FontChoice("notosansdisplay", "Noto Sans Display", "fonts/noto_sans_display_regular.ttf", "fonts/noto_sans_display_bold.ttf", "Sans-Serif"),
        FontChoice("dejavusans", "DejaVu Sans", "fonts/dejavu_sans_regular.ttf", "fonts/dejavu_sans_bold.ttf", "Sans-Serif"),
        FontChoice("nimbusnarrow", "Helvetica Condensed", "fonts/nimbus_narrow_regular.otf", "fonts/nimbus_narrow_bold.otf", "Sans-Serif"),
        FontChoice("dmsans", "DM Sans", "fonts/dm_sans_regular.ttf", "fonts/dm_sans_bold.ttf", "Sans-Serif"),
        FontChoice("plusjakarta", "Plus Jakarta Sans", "fonts/plus_jakarta_regular.ttf", "fonts/plus_jakarta_bold.ttf", "Sans-Serif"),
        FontChoice("spacegrotesk", "Space Grotesk", "fonts/space_grotesk_regular.ttf", "fonts/space_grotesk_bold.ttf", "Sans-Serif"),
        FontChoice("montserrat", "Montserrat", "fonts/montserrat_regular.ttf", "fonts/montserrat_bold.ttf", "Sans-Serif"),
        FontChoice("quicksand", "Quicksand", "fonts/quicksand_regular.ttf", "fonts/quicksand_bold.ttf", "Sans-Serif"),
        FontChoice("systemsans", "System Sans (Roboto)", "", "", "Sans-Serif"),
        // Monospace
        FontChoice("notomono", "Noto Sans Mono", "fonts/noto_mono_regular.ttf", "fonts/noto_mono_bold.ttf", "Monospace"),
        FontChoice("robotomono", "Roboto Mono", "fonts/roboto_mono_regular.ttf", "fonts/roboto_mono_bold.ttf", "Monospace"),
        FontChoice("courierprime", "Courier Prime", "fonts/courier_prime_regular.ttf", "fonts/courier_prime_bold.ttf", "Monospace")
    )

    private val cache = HashMap<String, Typeface>()

    fun easeOutExpo(): PathInterpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)

    fun dp(c: Context, v: Int): Int = (v * c.resources.displayMetrics.density).toInt()

    /**
     * Returns current accent color. When Gradual Hue Shift is enabled,
     * starts at 0° offset from the exact selected color (anchored to hueShiftStartMs)
     * and smoothly rotates across 360° over 24 minutes (~1° every 4 seconds).
     */
    fun accent(c: Context): Int {
        val base = Prefs.accentColor(c)
        if (!Prefs.hueShiftEnabled(c)) return base
        var startMs = Prefs.hueShiftStartMs(c)
        val now = System.currentTimeMillis()
        if (startMs <= 0L || startMs > now) {
            startMs = now
            Prefs.setHueShiftStartMs(c, now)
        }
        val elapsed = now - startMs
        val cycleMs = 24L * 60L * 1000L // 24 minutes per full hue cycle
        val offsetDeg = ((elapsed % cycleMs).toFloat() / cycleMs.toFloat()) * 360f
        val hsv = FloatArray(3)
        Color.colorToHSV(base, hsv)
        hsv[0] = (hsv[0] + offsetDeg) % 360f
        // If base color was near-neutral (e.g. ivory/gray), gently ease saturation in over 60s
        // so at t=0 it begins at the exact chosen color without a sudden jump.
        if (hsv[1] < 0.25f) {
            val ramp = (elapsed.toFloat() / 60_000f).coerceIn(0f, 1f)
            hsv[1] = hsv[1] + (0.28f - hsv[1]) * ramp
        }
        return Color.HSVToColor(hsv)
    }

    fun accentInk(color: Int): Int {
        val r = Color.red(color) / 255.0
        val g = Color.green(color) / 255.0
        val b = Color.blue(color) / 255.0
        val lum = 0.299 * r + 0.587 * g + 0.114 * b
        return if (lum > 0.52) 0xFF111111.toInt() else 0xFFF5F3EE.toInt()
    }

    fun hexOf(color: Int): String = String.format("#%06X", 0xFFFFFF and color)

    fun currentFont(c: Context): FontChoice {
        val k = Prefs.fontKey(c)
        return fonts.firstOrNull { it.key == k } ?: fonts.first()
    }

    fun typeface(c: Context, bold: Boolean = false): Typeface {
        val f = currentFont(c)
        val path = if (bold) f.boldAsset else f.regularAsset
        if (path.isEmpty()) {
            return Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        return cache.getOrPut(path) {
            try {
                Typeface.createFromAsset(c.assets, path)
            } catch (_: Exception) {
                val base = when (f.category) {
                    "Sans-Serif" -> Typeface.SANS_SERIF
                    "Monospace" -> Typeface.MONOSPACE
                    else -> Typeface.SERIF
                }
                Typeface.create(base, if (bold) Typeface.BOLD else Typeface.NORMAL)
            }
        }
    }

    fun applyFontTree(c: Context, view: View) {
        if (view is TextView) {
            val isBold = view.tag == "bold" || (view.typeface?.isBold == true)
            view.typeface = typeface(c, isBold)
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) applyFontTree(c, view.getChildAt(i))
        }
    }

    fun markAccentText(c: Context, tv: TextView) {
        tv.setTag(R.id.tag_accent_text, true)
        tv.setTextColor(accent(c))
    }

    /** Recursively synchronizes every primary pill, checkbox, accent text, and score curve to the live accent color. */
    fun applyAccentTree(c: Context, view: View) {
        val acc = accent(c)
        when (view) {
            is Button -> {
                if (view.getTag(R.id.tag_pill_style) == PillStyle.PRIMARY) {
                    stylePill(c, view, PillStyle.PRIMARY)
                }
            }
            is CheckBox -> {
                styleCheckBox(c, view)
            }
            is ScoreCurveView -> {
                view.invalidate()
            }
            is TutorialOverlay -> {
                view.syncAccent()
            }
            is TextView -> {
                if (view.getTag(R.id.tag_accent_text) == true) {
                    view.setTextColor(acc)
                }
            }
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                applyAccentTree(c, view.getChildAt(i))
            }
        }
    }

    fun applyAnimationsTree(c: Context, view: View) {
        if (view is ViewGroup && view.layoutTransition != null || view is LinearLayout) {
            if (view is LinearLayout) {
                view.layoutTransition = smoothLayoutTransition(c)
            }
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) applyAnimationsTree(c, view.getChildAt(i))
        }
    }

    fun smoothLayoutTransition(c: Context): LayoutTransition? {
        if (!Prefs.animationsEnabled(c)) return null
        return LayoutTransition().apply {
            enableTransitionType(LayoutTransition.CHANGING)
            setDuration(220L)
            setInterpolator(LayoutTransition.CHANGING, easeOutExpo())
        }
    }


    data class SettingsRowViews(
        val root: LinearLayout,
        val titleView: TextView,
        val subtitleView: TextView,
        val valueView: TextView,
        val chevronView: TextView
    )

    /** Clean matte-dark grouped list container for nested Settings rows. */
    fun settingsGroup(c: Context): LinearLayout =
        LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            background = cardDrawable(c, SURFACE, STROKE_SOFT, 18)
            clipToOutline = true
            layoutTransition = smoothLayoutTransition(c)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(c, 16)
            }
        }

    fun settingsDivider(c: Context): View =
        View(c).apply {
            setBackgroundColor(STROKE_SOFT)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                maxOf(1, dp(c, 1))
            ).apply {
                leftMargin = dp(c, 18)
                rightMargin = dp(c, 18)
            }
        }

    /** Minimal list-view Settings row: title + optional subtitle on left, value + chevron on right. */
    fun settingsRow(
        c: Context,
        title: String,
        subtitle: String = "",
        valueText: String = "",
        showChevron: Boolean = true,
        valueAccent: Boolean = false,
        onClick: (() -> Unit)? = null
    ): SettingsRowViews {
        val row = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(c, 18), dp(c, 15), dp(c, 16), dp(c, 15))
            if (onClick != null) {
                val mask = ColorDrawable(Color.WHITE)
                background = RippleDrawable(ColorStateList.valueOf(0x18FFFFFF), null, mask)
                isClickable = true
                isFocusable = true
                setOnClickListener { onClick() }
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val left = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(c, 12)
            }
        }

        val titleView = TextView(c).apply {
            text = title
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.2f)
            setTextColor(TEXT_PRIMARY)
            tag = "bold"
            typeface = typeface(c, true)
        }

        val subtitleView = TextView(c).apply {
            text = subtitle
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.6f)
            setTextColor(TEXT_SECONDARY)
            typeface = typeface(c, false)
            setLineSpacing(dp(c, 2).toFloat(), 1.04f)
            setPadding(0, dp(c, 2), 0, 0)
            visibility = if (subtitle.isEmpty()) View.GONE else View.VISIBLE
        }

        left.addView(titleView)
        left.addView(subtitleView)

        val valueView = TextView(c).apply {
            text = valueText
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            tag = "bold"
            typeface = typeface(c, true)
            visibility = if (valueText.isEmpty()) View.GONE else View.VISIBLE
        }

        val chevronView = TextView(c).apply {
            text = "›"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            setTextColor(TEXT_TERTIARY)
            typeface = typeface(c, false)
            setPadding(dp(c, 8), 0, 0, dp(c, 2))
            visibility = if (showChevron) View.VISIBLE else View.GONE
        }

        row.addView(left)
        row.addView(valueView)
        row.addView(chevronView)

        val views = SettingsRowViews(row, titleView, subtitleView, valueView, chevronView)
        setSettingsRowValue(c, views, valueText, accent = valueAccent)
        return views
    }

    fun setSettingsRowValue(
        c: Context,
        row: SettingsRowViews,
        value: String,
        accent: Boolean = false,
        warn: Boolean = false
    ) {
        row.valueView.text = value
        row.valueView.visibility = if (value.isEmpty()) View.GONE else View.VISIBLE
        when {
            warn -> {
                row.valueView.setTag(R.id.tag_accent_text, false)
                row.valueView.setTextColor(STATUS_WARN)
            }
            accent -> {
                markAccentText(c, row.valueView)
            }
            else -> {
                row.valueView.setTag(R.id.tag_accent_text, false)
                row.valueView.setTextColor(TEXT_SECONDARY)
            }
        }
    }

    fun setSettingsRowSubtitle(row: SettingsRowViews, subtitle: String) {
        row.subtitleView.text = subtitle
        row.subtitleView.visibility = if (subtitle.isEmpty()) View.GONE else View.VISIBLE
    }

    fun setSettingsRowLocked(row: SettingsRowViews, locked: Boolean) {
        row.root.alpha = if (locked) 0.48f else 1f
    }

    fun cardDrawable(c: Context, bg: Int = SURFACE, stroke: Int = STROKE_SOFT, radiusDp: Int = 22): GradientDrawable =
        GradientDrawable().apply {
            this.shape = GradientDrawable.RECTANGLE
            setColor(bg)
            cornerRadius = dp(c, radiusDp).toFloat()
            setStroke(dp(c, 1), stroke)
        }

    fun card(c: Context, bg: Int = SURFACE, stroke: Int = STROKE_SOFT): LinearLayout =
        LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            background = cardDrawable(c, bg, stroke, 22)
            setPadding(dp(c, 20), dp(c, 18), dp(c, 20), dp(c, 18))
            layoutTransition = smoothLayoutTransition(c)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(c, 16)
            }
        }

    fun sectionTitle(c: Context, text: String): TextView = TextView(c).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
        setTextColor(TEXT_PRIMARY)
        tag = "bold"
        typeface = typeface(c, true)
        letterSpacing = 0.01f
        setPadding(0, 0, 0, dp(c, 10))
    }

    fun bodyText(c: Context, text: String = "", secondary: Boolean = false, sizeSp: Float = 14.5f): TextView =
        TextView(c).apply {
            this.text = text
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            setTextColor(if (secondary) TEXT_SECONDARY else TEXT_PRIMARY)
            typeface = typeface(c, false)
            setLineSpacing(dp(c, 3).toFloat(), 1.05f)
        }

    /** Clean circular matte icon button (used for Settings gear and Back arrow). */
    fun iconButton(c: Context, drawableRes: Int, contentDesc: String, onClick: () -> Unit): ImageButton =
        ImageButton(c).apply {
            setImageResource(drawableRes)
            contentDescription = contentDesc
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            val pad = dp(c, 10)
            setPadding(pad, pad, pad, pad)
            val bgShape = GradientDrawable().apply {
                this.shape = GradientDrawable.OVAL
                setColor(BTN_SECONDARY_BG)
                setStroke(dp(c, 1), BTN_SECONDARY_STROKE)
            }
            val mask = GradientDrawable().apply {
                this.shape = GradientDrawable.OVAL
                setColor(Color.WHITE)
            }
            background = RippleDrawable(ColorStateList.valueOf(0x26FFFFFF), bgShape, mask)
            val size = dp(c, 42)
            layoutParams = LinearLayout.LayoutParams(size, size)
            attachPressAnim(this)
            setOnClickListener { onClick() }
        }

    enum class PillStyle { PRIMARY, SECONDARY, DANGER }

    fun pillButton(
        c: Context,
        label: String,
        style: PillStyle = PillStyle.SECONDARY,
        compact: Boolean = false,
        onClick: (() -> Unit)? = null
    ): Button = Button(c).apply {
        text = label
        isAllCaps = false
        tag = "bold"
        typeface = typeface(c, true)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, if (compact) 13.5f else 14.5f)
        gravity = Gravity.CENTER
        minHeight = 0
        minimumHeight = dp(c, if (compact) 40 else 46)
        minWidth = 0
        minimumWidth = 0
        stateListAnimator = null
        elevation = 0f

        val padH = dp(c, if (compact) 16 else 22)
        val padV = dp(c, if (compact) 9 else 12)
        setPadding(padH, padV, padH, padV)

        stylePill(c, this, style)
        attachPressAnim(this)
        if (onClick != null) setOnClickListener { onClick() }
    }

    fun stylePill(c: Context, btn: Button, style: PillStyle) {
        btn.setTag(R.id.tag_pill_style, style)
        val acc = accent(c)
        val (bgColor, strokeColor, fgColor, rippleColor) = when (style) {
            PillStyle.PRIMARY -> Quad(acc, acc, accentInk(acc), 0x26000000)
            PillStyle.SECONDARY -> Quad(BTN_SECONDARY_BG, BTN_SECONDARY_STROKE, BTN_SECONDARY_FG, 0x26FFFFFF)
            PillStyle.DANGER -> Quad(BTN_DANGER_BG, BTN_DANGER_STROKE, BTN_DANGER_FG, 0x26FFFFFF)
        }

        val enabledShape = GradientDrawable().apply {
            this.shape = GradientDrawable.RECTANGLE
            setColor(bgColor)
            cornerRadius = dp(c, 999).toFloat()
            setStroke(dp(c, 1), strokeColor)
        }
        val disabledShape = GradientDrawable().apply {
            this.shape = GradientDrawable.RECTANGLE
            setColor(BTN_DISABLED_BG)
            cornerRadius = dp(c, 999).toFloat()
            setStroke(dp(c, 1), STROKE_SOFT)
        }

        val states = StateListDrawable().apply {
            addState(intArrayOf(-android.R.attr.state_enabled), disabledShape)
            addState(intArrayOf(), enabledShape)
        }
        val mask = GradientDrawable().apply {
            this.shape = GradientDrawable.RECTANGLE
            setColor(Color.WHITE)
            cornerRadius = dp(c, 999).toFloat()
        }
        btn.background = RippleDrawable(ColorStateList.valueOf(rippleColor), states, mask)
        btn.setTextColor(
            ColorStateList(
                arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
                intArrayOf(BTN_DISABLED_FG, fgColor)
            )
        )
    }

    private data class Quad(val a: Int, val b: Int, val c: Int, val d: Int)

    fun attachPressAnim(v: View) {
        v.setOnTouchListener { view, event ->
            if (!view.isEnabled || !Prefs.animationsEnabled(view.context)) return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    view.animate().scaleX(0.955f).scaleY(0.955f).setDuration(80L)
                        .setInterpolator(easeOutExpo()).start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    view.animate().scaleX(1f).scaleY(1f).setDuration(150L)
                        .setInterpolator(easeOutExpo()).start()
                }
            }
            false
        }
    }

    fun styledInput(c: Context, hintText: String): EditText = EditText(c).apply {
        hint = hintText
        setHintTextColor(TEXT_TERTIARY)
        setTextColor(TEXT_PRIMARY)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        typeface = typeface(c, false)
        background = GradientDrawable().apply {
            this.shape = GradientDrawable.RECTANGLE
            setColor(SURFACE_ALT)
            cornerRadius = dp(c, 18).toFloat()
            setStroke(dp(c, 1), STROKE)
        }
        setPadding(dp(c, 16), dp(c, 13), dp(c, 16), dp(c, 13))
    }

    fun styleCheckBox(c: Context, cb: CheckBox) {
        cb.buttonTintList = ColorStateList(
            arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(BTN_DISABLED_FG, accent(c), TEXT_TERTIARY)
        )
    }

    fun styledCheckBox(c: Context, label: String, checked: Boolean): CheckBox = CheckBox(c).apply {
        text = label
        isChecked = checked
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        setTextColor(TEXT_PRIMARY)
        typeface = typeface(c, false)
        styleCheckBox(c, this)
        setPadding(dp(c, 10), dp(c, 10), dp(c, 10), dp(c, 10))
    }

    fun buttonRow(c: Context, vararg buttons: View, topMarginDp: Int = 10): LinearLayout {
        val row = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(c, topMarginDp)
            }
        }
        val gap = dp(c, 10)
        for (i in buttons.indices) {
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (i > 0) leftMargin = gap
            }
            row.addView(buttons[i], lp)
        }
        return row
    }

    fun fullWidthLp(c: Context, topMarginDp: Int = 10): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(c, topMarginDp)
        }

    /**
     * In-app Accent Theme Switcher: 16 matte presets, Random Preset generator,
     * ultra-slow Gradual Hue Shift toggle (starting from the current selected color),
     * and custom HSV color picker.
     */
    fun showThemePicker(activity: Activity, onColorApplied: () -> Unit) {
        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val card = card(activity, bg = SURFACE, stroke = STROKE).apply {
            setPadding(dp(activity, 22), dp(activity, 20), dp(activity, 22), dp(activity, 20))
        }
        card.addView(sectionTitle(activity, "Accent Theme"))
        card.addView(bodyText(activity, "Pick a matte preset, roll a random one, or dial in any custom color.", secondary = true, sizeSp = 13.5f))

        val initialColor = Prefs.accentColor(activity)
        val wasHueShiftOn = Prefs.hueShiftEnabled(activity)
        val hsv = FloatArray(3)
        Color.colorToHSV(initialColor, hsv)
        var pickedColor = initialColor
        var hueShiftOn = wasHueShiftOn

        val previewPill = TextView(activity).apply {
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            tag = "bold"
            typeface = typeface(activity, true)
            setPadding(dp(activity, 18), dp(activity, 12), dp(activity, 18), dp(activity, 12))
        }

        fun updatePreview(color: Int) {
            pickedColor = color
            previewPill.text = "Preview  •  ${hexOf(color)}"
            previewPill.setTextColor(accentInk(color))
            previewPill.background = GradientDrawable().apply {
                this.shape = GradientDrawable.RECTANGLE
                setColor(color)
                cornerRadius = dp(activity, 999).toFloat()
            }
        }
        updatePreview(initialColor)
        card.addView(previewPill, fullWidthLp(activity, topMarginDp = 14))

        var hueBar: SeekBar? = null
        var satBar: SeekBar? = null
        var valBar: SeekBar? = null

        fun syncSlidersFromColor(color: Int) {
            val h = FloatArray(3)
            Color.colorToHSV(color, h)
            hueBar?.progress = h[0].toInt().coerceIn(0, 360)
            satBar?.progress = (h[1] * 100f).toInt().coerceIn(0, 100)
            valBar?.progress = (h[2] * 100f).toInt().coerceIn(18, 100)
        }

        // Random Preset + Gradual Hue Shift row
        val randomBtn = pillButton(activity, "Random Preset", PillStyle.SECONDARY, compact = true) {
            val candidates = accentPresets.filter { it.color != pickedColor }
            val chosen = candidates[Random.nextInt(candidates.size)]
            updatePreview(chosen.color)
            syncSlidersFromColor(chosen.color)
        }
        val hueShiftBtn = pillButton(
            activity,
            if (hueShiftOn) "Hue Shift: ON" else "Hue Shift: OFF",
            if (hueShiftOn) PillStyle.PRIMARY else PillStyle.SECONDARY,
            compact = true
        )
        hueShiftBtn.setOnClickListener {
            hueShiftOn = !hueShiftOn
            hueShiftBtn.text = if (hueShiftOn) "Hue Shift: ON" else "Hue Shift: OFF"
            stylePill(activity, hueShiftBtn, if (hueShiftOn) PillStyle.PRIMARY else PillStyle.SECONDARY)
        }
        card.addView(buttonRow(activity, randomBtn, hueShiftBtn, topMarginDp = 12))
        card.addView(bodyText(
            activity,
            "Hue Shift starts from your selected color and slowly drifts across the spectrum (24 min per cycle).",
            secondary = true,
            sizeSp = 12f
        ).apply { setPadding(dp(activity, 2), dp(activity, 6), dp(activity, 2), 0) })

        // Presets grid (2 columns)
        val presetsLabel = bodyText(activity, "Presets", secondary = true, sizeSp = 13f).apply {
            setPadding(0, dp(activity, 14), 0, dp(activity, 4))
        }
        card.addView(presetsLabel)

        for (pair in accentPresets.chunked(2)) {
            val btns = pair.map { preset ->
                Button(activity).apply {
                    text = preset.name
                    isAllCaps = false
                    tag = "bold"
                    typeface = typeface(activity, true)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    setTextColor(accentInk(preset.color))
                    minHeight = 0
                    minimumHeight = dp(activity, 40)
                    stateListAnimator = null
                    elevation = 0f
                    setPadding(dp(activity, 14), dp(activity, 9), dp(activity, 14), dp(activity, 9))
                    background = GradientDrawable().apply {
                        this.shape = GradientDrawable.RECTANGLE
                        setColor(preset.color)
                        cornerRadius = dp(activity, 999).toFloat()
                    }
                    attachPressAnim(this)
                    setOnClickListener {
                        updatePreview(preset.color)
                        syncSlidersFromColor(preset.color)
                    }
                }
            }
            if (btns.size == 2) {
                card.addView(buttonRow(activity, btns[0], btns[1], topMarginDp = 10))
            } else {
                card.addView(btns[0], fullWidthLp(activity, topMarginDp = 10))
            }
        }

        // Custom color picker (Hue / Saturation / Brightness)
        val customLabel = bodyText(activity, "Custom Color Picker", secondary = true, sizeSp = 13f).apply {
            setPadding(0, dp(activity, 18), 0, dp(activity, 6))
        }
        card.addView(customLabel)

        fun makeSlider(title: String, maxVal: Int, initVal: Int, onChange: () -> Unit): SeekBar {
            val rowTitle = bodyText(activity, title, secondary = true, sizeSp = 12.5f).apply {
                setPadding(0, dp(activity, 6), 0, dp(activity, 2))
            }
            card.addView(rowTitle)
            val sb = SeekBar(activity).apply {
                max = maxVal
                progress = initVal
                thumbTintList = ColorStateList.valueOf(TEXT_PRIMARY)
                progressTintList = ColorStateList.valueOf(TEXT_SECONDARY)
                progressBackgroundTintList = ColorStateList.valueOf(STROKE)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        if (fromUser) onChange()
                    }
                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                })
            }
            card.addView(sb, fullWidthLp(activity, topMarginDp = 2))
            return sb
        }

        fun updateFromSliders() {
            val h = (hueBar?.progress ?: 0).toFloat()
            val s = (satBar?.progress ?: 0) / 100f
            val v = maxOf(0.18f, (valBar?.progress ?: 50) / 100f)
            updatePreview(Color.HSVToColor(floatArrayOf(h, s, v)))
        }

        hueBar = makeSlider("Hue", 360, hsv[0].toInt().coerceIn(0, 360)) { updateFromSliders() }
        satBar = makeSlider("Saturation", 100, (hsv[1] * 100f).toInt().coerceIn(0, 100)) { updateFromSliders() }
        valBar = makeSlider("Brightness", 100, (hsv[2] * 100f).toInt().coerceIn(18, 100)) { updateFromSliders() }

        val cancelBtn = pillButton(activity, "Cancel", PillStyle.SECONDARY) { dialog.dismiss() }
        val applyBtn = pillButton(activity, "Apply", PillStyle.PRIMARY) {
            Prefs.setAccentColor(activity, pickedColor)
            Prefs.setHueShiftEnabled(activity, hueShiftOn)
            // Always anchor Hue Shift to start from the exact selected color at 0° offset
            if (hueShiftOn && (!wasHueShiftOn || pickedColor != initialColor)) {
                Prefs.setHueShiftStartMs(activity, System.currentTimeMillis())
            }
            dialog.dismiss()
            onColorApplied()
        }
        card.addView(buttonRow(activity, cancelBtn, applyBtn, topMarginDp = 18))

        val sv = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            setPadding(dp(activity, 18), dp(activity, 18), dp(activity, 18), dp(activity, 18))
            addView(card)
        }
        dialog.setContentView(sv)
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        dialog.show()
    }
}
