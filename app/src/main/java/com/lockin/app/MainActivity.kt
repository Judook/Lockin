package com.lockin.app

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.AlertDialog
import android.app.AppOpsManager
import android.app.DatePickerDialog
import android.app.Dialog
import android.app.NotificationManager
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    companion object {
        private const val REQ_EXPORT_BACKUP = 9001
        private const val REQ_RESTORE_BACKUP = 9002
    }

    private enum class Page { HOME, TIMETABLE, APPS, WEBSITES, CALENDAR, VACATION, LOG, DIGEST, SETTINGS, TIMERS, CHANGELOG }
    private enum class AppFilter { ALL, BLOCKED, UNBLOCKED }
    private enum class AllowFilter { ALL, ALLOWED, BLOCKED }

    private var currentPage = Page.HOME
    private var savedHomeScrollY = 0
    private var savedSettingsScrollY = 0
    private var hueTickCounter = 0

    private lateinit var outerFrame: FrameLayout
    private lateinit var pageHost: FrameLayout
    private val pageViews = HashMap<Page, ScrollView>()

    // Home widgets
    private lateinit var settingsIconBtn: ImageButton
    private lateinit var statusBadge: TextView
    private lateinit var statusDetail: TextView
    private lateinit var protectionText: TextView
    private lateinit var bypassBtn: Button
    private lateinit var relockBtn: Button
    private lateinit var endExtraBreakBtn: Button
    private lateinit var endQuickBreakBtn: Button
    private lateinit var lockGraceNowBtn: Button
    private lateinit var endNormalBreakBtn: Button
    private lateinit var extraBreakActionsBox: LinearLayout
    private var lastExtraBreakSig = ""
    private lateinit var startInstantBtn: Button
    private lateinit var cancelInstantBtn: Button
    private lateinit var dayText: TextView
    private lateinit var btnHoliday: Button
    private lateinit var btnSchool: Button
    private lateinit var consistencyRow: LinearLayout
    private var lastConsistencySig = ""
    private lateinit var homeStatsText: TextView
    private lateinit var navDigestBtn: Button
    private lateinit var homeLogPreview: TextView
    private val homeCards = ArrayList<View>()

    // Timetable + Extra Breaks page widgets
    private lateinit var tabSchoolBtn: Button
    private lateinit var tabHolidayBtn: Button
    private lateinit var timetableLockNote: TextView
    private lateinit var timetableList: LinearLayout
    private lateinit var addSlotBtn: Button
    private lateinit var extraBreaksList: LinearLayout
    private lateinit var addExtraBreakBtn: Button
    private var editingHolidaySchedule = false
    private var lastScheduleEditable: Boolean? = null

    // Apps page widgets
    private lateinit var appSearchEdit: EditText
    private lateinit var filterAllBtn: Button
    private lateinit var filterBlockedBtn: Button
    private lateinit var filterUnblockedBtn: Button
    private lateinit var appsLockNote: TextView
    private lateinit var appsListContainer: LinearLayout
    private var currentAppFilter = AppFilter.ALL
    private var allInstalledApps: List<Pair<String, String>> = emptyList()
    private val boxes = ArrayList<CheckBox>()
    private lateinit var allowlistModeBtn: Button
    private lateinit var blockedAppsSection: LinearLayout
    private lateinit var allowlistSection: LinearLayout
    private lateinit var allowSearchEdit: EditText
    private lateinit var allowFilterAllBtn: Button
    private lateinit var allowFilterAllowedBtn: Button
    private lateinit var allowFilterBlockedBtn: Button
    private lateinit var allowlistContainer: LinearLayout
    private var currentAllowFilter = AllowFilter.ALL
    private val allowBoxes = ArrayList<CheckBox>()
    private var lastAppsEditable: Boolean? = null

    // Blocked Websites page widgets
    private lateinit var websiteLockNote: TextView
    private lateinit var websiteInput: EditText
    private lateinit var addWebsiteBtn: Button
    private lateinit var websitesListContainer: LinearLayout
    private var lastWebsitesEditable: Boolean? = null

    // 12-Month Discipline Calendar page widgets
    private lateinit var calendarSummaryText: TextView
    private lateinit var calendarDetailText: TextView
    private lateinit var calendarMonthsContainer: LinearLayout
    private var lastCalendarSig = ""
    private var selectedCalendarYmd = ""
    private val calendarDotViews = HashMap<String, Pair<View, Int?>>()

    // Vacation page widgets
    private lateinit var vacationStatusText: TextView
    private lateinit var vacationLockNote: TextView
    private lateinit var btnSetVacation: Button
    private lateinit var btnClearVacation: Button

    // Event Log & Digest widgets
    private lateinit var fullLogContainer: LinearLayout
    private lateinit var digestStatusText: TextView
    private lateinit var digestListContainer: LinearLayout

    // Settings widgets
    private lateinit var themeSettingBtn: Button
    private lateinit var fontSettingBtn: Button
    private lateinit var animationsBtn: Button
    private lateinit var autoRedirectBtn: Button
    private lateinit var defaultStudyAppBtn: Button
    private lateinit var batchNotifBtn: Button
    private lateinit var approvedBtn: Button
    private lateinit var extendedBypassBtn: Button
    private lateinit var graceTimerBtn: Button
    private lateinit var examCountdownBtn: Button
    private lateinit var preSessionWarnBtn: Button
    private lateinit var timersSettingBtn: Button
    private lateinit var quickBreakStatusText: TextView

    // App & Website Timers page widgets
    private lateinit var timersLockNote: TextView
    private lateinit var addAppTimerBtn: Button
    private lateinit var appTimersContainer: LinearLayout
    private lateinit var websiteTimerInput: EditText
    private lateinit var websiteTimerMinInput: EditText
    private lateinit var addWebsiteTimerBtn: Button
    private lateinit var websiteTimersContainer: LinearLayout
    private var lastTimersSig = ""
    private lateinit var quickBreakBtn: Button
    private lateinit var exportBackupBtn: Button
    private lateinit var restoreBackupBtn: Button
    private lateinit var checkUpdatesBtn: Button
    private data class PermItem(
        val settingsBtn: Button,
        val label: String,
        val ok: () -> Boolean,
        val intent: Intent
    )

    private lateinit var permCard: LinearLayout
    private lateinit var permA11yHintBox: LinearLayout
    private lateinit var permGateOverlay: FrameLayout
    private lateinit var permGateList: LinearLayout
    private var lastPermGateSig = ""
    private val perms = ArrayList<PermItem>()

    private val h = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            refresh()
            if (Prefs.hueShiftEnabled(this@MainActivity)) {
                hueTickCounter++
                if (hueTickCounter % 5 == 0) {
                    applyAccentColorsSilently()
                }
            }
            h.postDelayed(this, 1000)
        }
    }

    private fun dp(v: Int) = UiTheme.dp(this, v)

    private fun usageOk(): Boolean {
        val a = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        return a.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName) == AppOpsManager.MODE_ALLOWED
    }
    private fun overlayOk() = Settings.canDrawOverlays(this)
    private fun notifOk() = (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).areNotificationsEnabled()
    private fun batteryOk() = (getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(packageName)
    private fun alarmOk() = Build.VERSION.SDK_INT < 31 || (getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()
    private fun accessOk(): Boolean {
        val v = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return v.contains("$packageName/")
    }
    private fun notifListenerOk(): Boolean {
        val v = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        return v.contains("$packageName/")
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Notifier.channels(this)
        TimeGuard.syncAsync(this)
        window.statusBarColor = UiTheme.BG
        window.navigationBarColor = UiTheme.BG

        loadInstalledApps()

        outerFrame = FrameLayout(this).apply { setBackgroundColor(UiTheme.BG) }
        pageHost = FrameLayout(this)
        outerFrame.addView(pageHost, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        buildHomePage()
        buildTimetablePage()
        buildAppsPage()
        buildWebsitesPage()
        buildCalendarPage()
        buildVacationPage()
        buildLogPage()
        buildDigestPage()
        buildSettingsPage()
        buildTimersPage()
        buildChangelogPage()
        buildPermissionGateOverlay()

        val startPage = if (intent.getBooleanExtra("open_digest", false)) Page.DIGEST else Page.HOME
        showPage(startPage, animate = false)
        setContentView(outerFrame)

        Alarms.scheduleQuestion(this)
        Alarms.scheduleDailyUpdateCheck(this)
        if (!Prefs.isAnswered(this) && !Prefs.isVacationActive(this) && Schedule.minutesNow(this) >= 285 && notifOk()) {
            val sp = getSharedPreferences("focus", Context.MODE_PRIVATE)
            val ymd = Prefs.todayYmd(this)
            if (sp.getInt("asked_ymd", 0) != ymd) {
                sp.edit().putInt("asked_ymd", ymd).apply()
                Notifier.askToday(this)
            }
        }
        LockInTileService.requestUpdate(this)
        if (Build.VERSION.SDK_INT >= 33 && !notifOk()) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        AppUpdater.resetDismissedOnFreshLaunch()
        if (intent?.getBooleanExtra("trigger_update_download", false) == true) {
            handleUpdateDownloadIntent(intent)
        }

        if (b == null && Prefs.animationsEnabled(this)) {
            for (c in homeCards) {
                c.alpha = 0f
                c.translationY = dp(14).toFloat()
            }
            val splash = LockSplashOverlay(this) {
                outerFrame.removeViewAt(outerFrame.childCount - 1)
                animateHomeIn()
            }
            outerFrame.addView(
                splash,
                FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            )
            splash.play()
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent?.getBooleanExtra("open_digest", false) == true) {
            showPage(Page.DIGEST, animate = true)
        }
    }

    // --- Page Container & Scroll-Preserving Navigation ---

    private fun makePageRoot(page: Page): LinearLayout {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(36))
            layoutTransition = UiTheme.smoothLayoutTransition(this@MainActivity)
        }
        val sv = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_ALWAYS
            visibility = View.GONE
            addView(content)
        }
        pageViews[page] = sv
        pageHost.addView(sv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        return content
    }

    private fun addSubPageHeader(
        container: LinearLayout,
        titleText: String,
        backTarget: Page = Page.HOME,
        rightAction: View? = null
    ) {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(18))
        }
        val backBtn = UiTheme.iconButton(this, R.drawable.ic_back_arrow, "Back") {
            showPage(backTarget, animate = true)
        }
        val title = TextView(this).apply {
            text = titleText
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 23f)
            setTextColor(UiTheme.TEXT_PRIMARY)
            tag = "bold"
            typeface = UiTheme.typeface(this@MainActivity, true)
            setPadding(dp(14), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        bar.addView(backBtn)
        bar.addView(title)
        if (rightAction != null) bar.addView(rightAction)
        container.addView(bar)
    }

    private fun showPage(target: Page, animate: Boolean = true) {
        val prev = currentPage
        if (prev == Page.HOME && target != Page.HOME) {
            savedHomeScrollY = pageViews[Page.HOME]?.scrollY ?: savedHomeScrollY
        }
        if (prev == Page.SETTINGS && target != Page.SETTINGS) {
            savedSettingsScrollY = pageViews[Page.SETTINGS]?.scrollY ?: savedSettingsScrollY
        }
        currentPage = target

        if (target == Page.APPS) {
            updateAllowlistUiVisibility()
            renderFilteredApps()
            renderAllowlistApps()
        }
        if (target == Page.WEBSITES) renderBlockedWebsites()
        if (target == Page.TIMETABLE) rebuildTimetableList()
        if (target == Page.LOG) renderFullLog()
        if (target == Page.DIGEST) renderDigest()
        if (target == Page.CALENDAR) renderCalendarPage()
        if (target == Page.TIMERS) {
            lastTimersSig = ""
            renderTimersPage()
        }
        refresh()

        val shouldAnim = animate && prev != target && Prefs.animationsEnabled(this)
        for ((p, sv) in pageViews) {
            if (p == target) {
                sv.visibility = View.VISIBLE
                if (target == Page.HOME) {
                    val y = savedHomeScrollY
                    sv.post { sv.scrollTo(0, y) }
                } else if (target == Page.SETTINGS) {
                    val y = if (prev == Page.HOME) 0 else savedSettingsScrollY
                    sv.post { sv.scrollTo(0, y) }
                } else {
                    sv.scrollTo(0, 0)
                }
                if (shouldAnim) {
                    val slideFrom = if (target == Page.HOME || ((prev == Page.CHANGELOG || prev == Page.TIMERS) && target == Page.SETTINGS)) {
                        -dp(18).toFloat()
                    } else {
                        dp(18).toFloat()
                    }
                    sv.alpha = 0f
                    sv.translationX = slideFrom
                    sv.animate()
                        .alpha(1f)
                        .translationX(0f)
                        .setDuration(200L)
                        .setInterpolator(UiTheme.easeOutExpo())
                        .start()
                } else {
                    sv.alpha = 1f
                    sv.translationX = 0f
                }
            } else {
                sv.visibility = View.GONE
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (::permGateOverlay.isInitialized && permGateOverlay.visibility == View.VISIBLE) {
            super.onBackPressed()
            return
        }
        when (currentPage) {
            Page.CHANGELOG, Page.TIMERS -> showPage(Page.SETTINGS, animate = true)
            Page.HOME -> super.onBackPressed()
            else -> showPage(Page.HOME, animate = true)
        }
    }

    // --- Page 1: Clean Main Home Screen ---

    private fun buildHomePage() {
        val root = makePageRoot(Page.HOME)

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), dp(18))
        }
        val titleStack = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val title = TextView(this).apply {
            text = "LockIn"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
            setTextColor(UiTheme.TEXT_PRIMARY)
            tag = "bold"
            typeface = UiTheme.typeface(this@MainActivity, true)
            letterSpacing = 0.02f
        }
        val subtitle = UiTheme.bodyText(this, "Minimal study focus guard", secondary = true, sizeSp = 13.5f)
        titleStack.addView(title)
        titleStack.addView(subtitle)

        settingsIconBtn = UiTheme.iconButton(this, R.drawable.ic_settings, "Settings") {
            showPage(Page.SETTINGS)
        }
        header.addView(titleStack)
        header.addView(settingsIconBtn)
        root.addView(header)

        // Card 1: Status + Extra Break + Bypass + Instant Focus + Holiday/School Day
        val statusCard = UiTheme.card(this)
        statusBadge = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f)
            setTextColor(UiTheme.TEXT_PRIMARY)
            tag = "bold"
            typeface = UiTheme.typeface(this@MainActivity, true)
            setPadding(0, 0, 0, dp(6))
        }
        statusDetail = UiTheme.bodyText(this, "", secondary = false, sizeSp = 14.5f)
        protectionText = UiTheme.bodyText(this, "", secondary = true, sizeSp = 13f).apply {
            setPadding(0, dp(10), 0, dp(4))
        }
        statusCard.addView(statusBadge)
        statusCard.addView(statusDetail)
        statusCard.addView(protectionText)

        bypassBtn = UiTheme.pillButton(this, "Emergency Bypass", UiTheme.PillStyle.DANGER) {
            EmergencyBypass.launch(this) {
                LockInTileService.requestUpdate(this)
                refresh()
            }
        }
        relockBtn = UiTheme.pillButton(this, "Re-lock Now", UiTheme.PillStyle.PRIMARY) {
            if (Prefs.isBypassActive(this)) {
                val savedMin = Prefs.bypassRemainingMinutes(this)
                val totalMin = if (Prefs.extendedBypassEnabled(this)) 720 else 30
                Discipline.recordBypassEndedEarly(this, savedMin, totalMin)
            }
            Prefs.cancelBypass(this)
            EventLog.add(this, "Re-locked early")
            LockInTileService.requestUpdate(this)
            Toast.makeText(this, "LockIn re-engaged.", Toast.LENGTH_SHORT).show()
            refresh()
        }
        endExtraBreakBtn = UiTheme.pillButton(this, "End Extra Break Early", UiTheme.PillStyle.PRIMARY) {
            if (Prefs.isExtraBreakActive(this)) {
                val savedMin = Prefs.extraBreakRemainingMinutes(this)
                Discipline.recordExtraBreakEndedEarly(this, savedMin)
            }
            Prefs.cancelExtraBreak(this)
            EventLog.add(this, "Ended extra break early")
            LockInTileService.requestUpdate(this)
            Toast.makeText(this, "Extra break ended.", Toast.LENGTH_SHORT).show()
            refresh()
        }
        endQuickBreakBtn = UiTheme.pillButton(this, "End Quick Break Early", UiTheme.PillStyle.PRIMARY) {
            if (Prefs.isQuickBreakActive(this)) {
                val savedSec = Prefs.quickBreakRemainingSeconds(this)
                Discipline.recordQuickBreakEndedEarly(this, savedSec)
            }
            Prefs.cancelQuickBreak(this)
            EventLog.add(this, "Ended quick 2-minute break early")
            LockInTileService.requestUpdate(this)
            Toast.makeText(this, "Quick break ended.", Toast.LENGTH_SHORT).show()
            refresh()
        }
        lockGraceNowBtn = UiTheme.pillButton(this, "Lock Exception Apps Now", UiTheme.PillStyle.DANGER, compact = true) {
            if (Prefs.isGraceActive(this)) {
                val savedMin = Prefs.graceRemainingSeconds(this) / 60
                Discipline.recordGraceEndedEarly(this, savedMin)
            }
            Prefs.endGraceTimer(this)
            Notifier.cancelGraceTimer(this)
            EventLog.add(this, "Locked out exception apps early")
            LockInTileService.requestUpdate(this)
            FocusAccessibilityService.enforceNow()
            Toast.makeText(this, "All exception apps locked out.", Toast.LENGTH_SHORT).show()
            refresh()
        }
        endNormalBreakBtn = UiTheme.pillButton(this, "End Break & Start Session Early", UiTheme.PillStyle.PRIMARY) {
            val holNow = Prefs.isHoliday(this)
            val nx = Schedule.next(this, holNow)
            if (nx == null || Prefs.inSession(this) || Prefs.isVacationActive(this)) {
                Toast.makeText(this, "No upcoming session to start early.", Toast.LENGTH_SHORT).show()
                return@pillButton
            }
            val savedMin = maxOf(0, nx.first - Schedule.minutesNow(this))
            if (savedMin <= 0) {
                refresh()
                return@pillButton
            }
            val cappedMin = minOf(savedMin, 30)
            AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Start Session Early?")
                .setMessage(
                    "LockIn will start immediately and stay locked through your next session until ${Schedule.fmt(nx.second)} (cannot be cancelled).\n\n" +
                        "Studying ${savedMin}m early earns fair discipline credit for ${cappedMin}m saved."
                )
                .setPositiveButton("Start Now") { _, _ ->
                    val actual = Prefs.startEarlySession(this, nx.first, nx.second)
                    if (actual > 0) {
                        Notifier.cancelPreSessionWarning(this)
                        EventLog.add(this, "Ended break ${actual}m early — started session until ${Schedule.fmt(nx.second)}")
                        LockInTileService.requestUpdate(this)
                        FocusAccessibilityService.enforceNow()
                        Toast.makeText(this, "Session started early!", Toast.LENGTH_SHORT).show()
                        refresh()
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
        extraBreakActionsBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        statusCard.addView(bypassBtn, UiTheme.fullWidthLp(this, topMarginDp = 14))
        statusCard.addView(relockBtn, UiTheme.fullWidthLp(this, topMarginDp = 10))
        statusCard.addView(endExtraBreakBtn, UiTheme.fullWidthLp(this, topMarginDp = 10))
        statusCard.addView(endQuickBreakBtn, UiTheme.fullWidthLp(this, topMarginDp = 10))
        statusCard.addView(lockGraceNowBtn, UiTheme.fullWidthLp(this, topMarginDp = 10))
        statusCard.addView(endNormalBreakBtn, UiTheme.fullWidthLp(this, topMarginDp = 10))
        statusCard.addView(extraBreakActionsBox, UiTheme.fullWidthLp(this, topMarginDp = 6))

        startInstantBtn = UiTheme.pillButton(this, "Instant Focus", UiTheme.PillStyle.PRIMARY, compact = true) {
            if (Prefs.inSession(this)) {
                Toast.makeText(this, "Already in a focus session.", Toast.LENGTH_SHORT).show()
            } else {
                showInstantFocusPicker()
            }
        }
        cancelInstantBtn = UiTheme.pillButton(this, "Cancel Instant", UiTheme.PillStyle.DANGER, compact = true) {
            if (Prefs.isInstantSessionActive(this)) {
                Prefs.cancelInstantSession(this)
                NotificationBatcher.tickTransition(this)
                EventLog.add(this, "Instant focus session cancelled")
                LockInTileService.requestUpdate(this)
                Toast.makeText(this, "Instant focus cancelled.", Toast.LENGTH_SHORT).show()
                refresh()
            } else {
                Toast.makeText(this, "Only sessions started via Instant Focus can be cancelled.", Toast.LENGTH_SHORT).show()
            }
        }
        statusCard.addView(UiTheme.buttonRow(this, startInstantBtn, cancelInstantBtn, topMarginDp = 14))

        dayText = UiTheme.bodyText(this, "", secondary = true, sizeSp = 13.5f).apply {
            setPadding(0, dp(16), 0, dp(4))
        }
        statusCard.addView(dayText)

        btnHoliday = UiTheme.pillButton(this, "Holiday", UiTheme.PillStyle.SECONDARY) {
            if (Prefs.setDay(this, true)) {
                EventLog.add(this, "Day mode set to Holiday")
                LockInTileService.requestUpdate(this)
                refresh()
            }
        }
        btnSchool = UiTheme.pillButton(this, "School Day", UiTheme.PillStyle.SECONDARY) {
            if (Prefs.setDay(this, false)) {
                EventLog.add(this, "Day mode set to School Day")
                LockInTileService.requestUpdate(this)
                refresh()
            }
        }
        statusCard.addView(UiTheme.buttonRow(this, btnHoliday, btnSchool, topMarginDp = 10))
        addHomeCard(root, statusCard)

        // Card 2: Today's Stats (+ compact 7-day consistency strip)
        val statsCard = UiTheme.card(this)
        statsCard.addView(UiTheme.sectionTitle(this, "Today's Stats"))
        consistencyRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(2), 0, dp(12))
        }
        statsCard.addView(consistencyRow)
        homeStatsText = UiTheme.bodyText(this, "", secondary = true, sizeSp = 13.5f)
        statsCard.addView(homeStatsText)
        val navCalendar = UiTheme.pillButton(this, "12-Month Discipline Calendar", UiTheme.PillStyle.SECONDARY, compact = true) {
            showPage(Page.CALENDAR)
        }
        statsCard.addView(navCalendar, UiTheme.fullWidthLp(this, topMarginDp = 12))
        addHomeCard(root, statsCard)

        // Card 3: Dedicated Areas (Navigation Buttons)
        val navCard = UiTheme.card(this)
        navCard.addView(UiTheme.sectionTitle(this, "Controls"))
        val navTimetable = UiTheme.pillButton(this, "Timetable", UiTheme.PillStyle.SECONDARY) {
            showPage(Page.TIMETABLE)
        }
        val navApps = UiTheme.pillButton(this, "Blocked Apps", UiTheme.PillStyle.SECONDARY) {
            showPage(Page.APPS)
        }
        val navWebsites = UiTheme.pillButton(this, "Websites", UiTheme.PillStyle.SECONDARY) {
            showPage(Page.WEBSITES)
        }
        val navVac = UiTheme.pillButton(this, "Vacation Mode", UiTheme.PillStyle.SECONDARY) {
            showPage(Page.VACATION)
        }
        navDigestBtn = UiTheme.pillButton(this, "Notification Digest", UiTheme.PillStyle.SECONDARY) {
            showPage(Page.DIGEST)
        }
        navCard.addView(UiTheme.buttonRow(this, navTimetable, navApps, topMarginDp = 6))
        navCard.addView(UiTheme.buttonRow(this, navWebsites, navVac, topMarginDp = 10))
        navCard.addView(navDigestBtn, UiTheme.fullWidthLp(this, topMarginDp = 10))
        addHomeCard(root, navCard)

        // Card 4: Recent Event Log Preview
        val logCard = UiTheme.card(this)
        val logHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        val logTitle = UiTheme.sectionTitle(this, "Event Log").apply {
            setPadding(0, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val fullLogBtn = UiTheme.pillButton(this, "Full Log", UiTheme.PillStyle.SECONDARY, compact = true) {
            showPage(Page.LOG)
        }
        logHeader.addView(logTitle)
        logHeader.addView(fullLogBtn)
        logCard.addView(logHeader)

        homeLogPreview = UiTheme.bodyText(this, "No events logged yet.", secondary = true, sizeSp = 13.5f)
        logCard.addView(homeLogPreview)
        addHomeCard(root, logCard)
    }

    private fun addHomeCard(root: LinearLayout, v: View) {
        homeCards.add(v)
        root.addView(v)
    }

    private fun animateHomeIn() {
        val expoOut = UiTheme.easeOutExpo()
        homeCards.forEachIndexed { idx, view ->
            view.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(idx * 50L)
                .setDuration(260L)
                .setInterpolator(expoOut)
                .start()
        }
    }

    // --- Page 2: Dedicated Timetable & Extra Breaks Screen ---

    private fun buildTimetablePage() {
        val root = makePageRoot(Page.TIMETABLE)
        addSubPageHeader(root, "Study Timetable")

        val card = UiTheme.card(this)
        timetableLockNote = UiTheme.bodyText(this, "", secondary = true, sizeSp = 13.5f)
        card.addView(timetableLockNote)

        tabSchoolBtn = UiTheme.pillButton(this, "School Day", UiTheme.PillStyle.PRIMARY, compact = true) {
            editingHolidaySchedule = false
            updateTimetableTabs()
            rebuildTimetableList()
        }
        tabHolidayBtn = UiTheme.pillButton(this, "Holiday", UiTheme.PillStyle.SECONDARY, compact = true) {
            editingHolidaySchedule = true
            updateTimetableTabs()
            rebuildTimetableList()
        }
        card.addView(UiTheme.buttonRow(this, tabSchoolBtn, tabHolidayBtn, topMarginDp = 12))

        timetableList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutTransition = UiTheme.smoothLayoutTransition(this@MainActivity)
            setPadding(0, dp(10), 0, dp(4))
        }
        card.addView(timetableList)

        addSlotBtn = UiTheme.pillButton(this, "+ Add Study Window", UiTheme.PillStyle.PRIMARY) {
            if (Prefs.inSession(this)) {
                Toast.makeText(this, "Timetable can only be adjusted during break times.", Toast.LENGTH_SHORT).show()
            } else {
                pickSlotTime(null)
            }
        }
        card.addView(addSlotBtn, UiTheme.fullWidthLp(this, topMarginDp = 12))
        root.addView(card)

        // Extra Breaks card (shares School Day / Holiday tab)
        val extraCard = UiTheme.card(this)
        extraCard.addView(UiTheme.sectionTitle(this, "Extra Breaks"))
        extraCard.addView(UiTheme.bodyText(
            this,
            "Add an optional one-time break usable anywhere inside its time window. All restrictions pause for the exact duration you choose.",
            secondary = true,
            sizeSp = 13.5f
        ))

        extraBreaksList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutTransition = UiTheme.smoothLayoutTransition(this@MainActivity)
            setPadding(0, dp(10), 0, dp(4))
        }
        extraCard.addView(extraBreaksList)

        addExtraBreakBtn = UiTheme.pillButton(this, "+ Add Extra Break", UiTheme.PillStyle.PRIMARY) {
            if (Prefs.inSession(this)) {
                Toast.makeText(this, "Extra breaks can only be edited during break times.", Toast.LENGTH_SHORT).show()
            } else {
                pickExtraBreak()
            }
        }
        extraCard.addView(addExtraBreakBtn, UiTheme.fullWidthLp(this, topMarginDp = 12))
        root.addView(extraCard)

        editingHolidaySchedule = Prefs.isHoliday(this)
        updateTimetableTabs()
        rebuildTimetableList()
    }

    // --- Page 3: Dedicated Blocked & Unblocked Apps Screen ---

    private fun buildAppsPage() {
        val root = makePageRoot(Page.APPS)
        addSubPageHeader(root, "Blocked Apps")

        val card = UiTheme.card(this)
        appsLockNote = UiTheme.bodyText(this, "", secondary = true, sizeSp = 13.5f).apply {
            setPadding(0, 0, 0, dp(10))
        }
        card.addView(appsLockNote)

        allowlistModeBtn = UiTheme.pillButton(this, "", UiTheme.PillStyle.SECONDARY, compact = true) {
            if (Prefs.inSession(this)) {
                Toast.makeText(this, "Allowlist Mode can only be changed during break times.", Toast.LENGTH_SHORT).show()
                return@pillButton
            }
            val next = !Prefs.allowlistModeEnabled(this)
            Prefs.setAllowlistModeEnabled(this, next)
            EventLog.add(this, if (next) "Enabled Allowlist Mode" else "Disabled Allowlist Mode")
            updateAllowlistUiVisibility()
            renderFilteredApps()
            renderAllowlistApps()
            refresh()
        }
        card.addView(allowlistModeBtn, UiTheme.fullWidthLp(this, topMarginDp = 0))

        // Standard Blocklist section (shown when Allowlist Mode is OFF)
        blockedAppsSection = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, 0)
        }

        appSearchEdit = UiTheme.styledInput(this, "Search apps...")
        appSearchEdit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderFilteredApps()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        blockedAppsSection.addView(appSearchEdit, UiTheme.fullWidthLp(this, topMarginDp = 0))

        filterAllBtn = UiTheme.pillButton(this, "All", UiTheme.PillStyle.PRIMARY, compact = true) {
            currentAppFilter = AppFilter.ALL
            updateAppFilterButtons()
            renderFilteredApps()
        }
        filterBlockedBtn = UiTheme.pillButton(this, "Blocked", UiTheme.PillStyle.SECONDARY, compact = true) {
            currentAppFilter = AppFilter.BLOCKED
            updateAppFilterButtons()
            renderFilteredApps()
        }
        filterUnblockedBtn = UiTheme.pillButton(this, "Unblocked", UiTheme.PillStyle.SECONDARY, compact = true) {
            currentAppFilter = AppFilter.UNBLOCKED
            updateAppFilterButtons()
            renderFilteredApps()
        }
        blockedAppsSection.addView(UiTheme.buttonRow(this, filterAllBtn, filterBlockedBtn, filterUnblockedBtn, topMarginDp = 12))

        appsListContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(10), 0, 0)
        }
        blockedAppsSection.addView(appsListContainer)
        card.addView(blockedAppsSection)

        // Separate Allowlist section (ONLY appears when Allowlist Mode toggle is ON)
        allowlistSection = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, 0)
            visibility = View.GONE
        }
        allowlistSection.addView(UiTheme.bodyText(
            this,
            "Only checked apps below (plus system essentials) can open during focus sessions. All other apps are blocked.",
            secondary = true,
            sizeSp = 13f
        ).apply { setPadding(0, 0, 0, dp(10)) })

        allowSearchEdit = UiTheme.styledInput(this, "Search allowlist apps...")
        allowSearchEdit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderAllowlistApps()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        allowlistSection.addView(allowSearchEdit, UiTheme.fullWidthLp(this, topMarginDp = 0))

        allowFilterAllBtn = UiTheme.pillButton(this, "All", UiTheme.PillStyle.PRIMARY, compact = true) {
            currentAllowFilter = AllowFilter.ALL
            updateAllowFilterButtons()
            renderAllowlistApps()
        }
        allowFilterAllowedBtn = UiTheme.pillButton(this, "Allowed", UiTheme.PillStyle.SECONDARY, compact = true) {
            currentAllowFilter = AllowFilter.ALLOWED
            updateAllowFilterButtons()
            renderAllowlistApps()
        }
        allowFilterBlockedBtn = UiTheme.pillButton(this, "Blocked", UiTheme.PillStyle.SECONDARY, compact = true) {
            currentAllowFilter = AllowFilter.BLOCKED
            updateAllowFilterButtons()
            renderAllowlistApps()
        }
        allowlistSection.addView(UiTheme.buttonRow(this, allowFilterAllBtn, allowFilterAllowedBtn, allowFilterBlockedBtn, topMarginDp = 12))

        allowlistContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(10), 0, 0)
        }
        allowlistSection.addView(allowlistContainer)
        card.addView(allowlistSection)

        root.addView(card)
        updateAppFilterButtons()
        updateAllowFilterButtons()
        updateAllowlistUiVisibility()
    }

    // --- Page 3B: Dedicated Blocked Websites Screen (All Browsers) ---

    private fun buildWebsitesPage() {
        val root = makePageRoot(Page.WEBSITES)
        addSubPageHeader(root, "Blocked Websites")

        val card = UiTheme.card(this)
        websiteLockNote = UiTheme.bodyText(this, "", secondary = true, sizeSp = 13.5f).apply {
            setPadding(0, 0, 0, dp(10))
        }
        card.addView(websiteLockNote)

        websiteInput = UiTheme.styledInput(this, "e.g. youtube.com or reddit.com/r/memes")
        card.addView(websiteInput, UiTheme.fullWidthLp(this, topMarginDp = 2))

        addWebsiteBtn = UiTheme.pillButton(this, "+ Block Website", UiTheme.PillStyle.PRIMARY) {
            if (Prefs.inSession(this)) {
                Toast.makeText(this, "Blocked websites can only be edited during break times.", Toast.LENGTH_SHORT).show()
                return@pillButton
            }
            val cleaned = Prefs.normalizeWebsite(websiteInput.text.toString())
            if (!cleaned.contains(".") || cleaned.contains(" ") || cleaned.length < 4) {
                Toast.makeText(this, "Enter a valid domain (e.g. youtube.com).", Toast.LENGTH_SHORT).show()
                return@pillButton
            }
            val set = Prefs.blockedWebsites(this)
            set.add(cleaned)
            Prefs.setBlockedWebsites(this, set)
            websiteInput.setText("")
            EventLog.add(this, "Added blocked website: $cleaned")
            renderBlockedWebsites()
        }
        card.addView(addWebsiteBtn, UiTheme.fullWidthLp(this, topMarginDp = 10))

        // Quick-add chips for common distracting sites
        val quickLabel = UiTheme.bodyText(this, "Quick Add", secondary = true, sizeSp = 12.5f).apply {
            setPadding(0, dp(14), 0, dp(2))
        }
        card.addView(quickLabel)
        val quickSites = listOf("youtube.com", "instagram.com", "reddit.com", "x.com")
        for (pair in quickSites.chunked(2)) {
            val btns = pair.map { site ->
                UiTheme.pillButton(this, "+ $site", UiTheme.PillStyle.SECONDARY, compact = true) {
                    if (Prefs.inSession(this)) {
                        Toast.makeText(this, "Editable during break times only.", Toast.LENGTH_SHORT).show()
                    } else {
                        val set = Prefs.blockedWebsites(this)
                        if (set.add(site)) {
                            Prefs.setBlockedWebsites(this, set)
                            EventLog.add(this, "Added blocked website: $site")
                            renderBlockedWebsites()
                        } else {
                            Toast.makeText(this, "$site is already blocked.", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            card.addView(UiTheme.buttonRow(this, btns[0], btns[1], topMarginDp = 8))
        }

        websitesListContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutTransition = UiTheme.smoothLayoutTransition(this@MainActivity)
            setPadding(0, dp(14), 0, 0)
        }
        card.addView(websitesListContainer)
        root.addView(card)
    }

    private fun renderBlockedWebsites() {
        val editable = !Prefs.inSession(this)
        lastWebsitesEditable = editable
        websiteInput.isEnabled = editable
        addWebsiteBtn.isEnabled = editable

        websitesListContainer.removeAllViews()
        val sites = Prefs.blockedWebsites(this).sorted()
        val alwaysSet = Prefs.alwaysBlockedWebsites(this)
        if (sites.isEmpty()) {
            websitesListContainer.addView(
                UiTheme.bodyText(this, "No websites blocked yet. Works across Chrome, Brave, Firefox, Edge, Samsung Internet, and in-app WebViews.", secondary = true, sizeSp = 13.5f)
            )
            return
        }

        for (site in sites) {
            val isAlways = site in alwaysSet
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = UiTheme.cardDrawable(this@MainActivity, bg = UiTheme.SURFACE_ALT, stroke = UiTheme.STROKE_SOFT, radiusDp = 16)
                setPadding(dp(14), dp(11), dp(12), dp(11))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
            }
            val label = UiTheme.bodyText(
                this,
                if (isAlways) "$site  •  Always (incl. breaks)" else "$site  •  Study only",
                secondary = false,
                sizeSp = 14f
            )
            val modeBtn = UiTheme.pillButton(
                this,
                if (isAlways) "Always: ON" else "Always: OFF",
                if (isAlways) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY,
                compact = true
            ) {
                if (Prefs.inSession(this)) {
                    Toast.makeText(this, "Editable during break times only.", Toast.LENGTH_SHORT).show()
                    return@pillButton
                }
                val nextAlways = Prefs.alwaysBlockedWebsites(this)
                if (isAlways) nextAlways.remove(site) else nextAlways.add(site)
                Prefs.setAlwaysBlockedWebsites(this, nextAlways)
                EventLog.add(this, if (!isAlways) "Set $site to Always Blocked (even on break)" else "Set $site to Study Only")
                renderBlockedWebsites()
            }.apply { isEnabled = editable }

            val remBtn = UiTheme.pillButton(this, "Remove", UiTheme.PillStyle.DANGER, compact = true) {
                if (Prefs.inSession(this)) {
                    Toast.makeText(this, "Editable during break times only.", Toast.LENGTH_SHORT).show()
                    return@pillButton
                }
                val set = Prefs.blockedWebsites(this)
                set.remove(site)
                Prefs.setBlockedWebsites(this, set)
                EventLog.add(this, "Removed blocked website: $site")
                renderBlockedWebsites()
            }.apply { isEnabled = editable }

            row.addView(label)
            row.addView(UiTheme.buttonRow(this, modeBtn, remBtn, topMarginDp = 8))
            websitesListContainer.addView(row)
        }
    }

    // --- Page 4: Dedicated 12-Month Discipline Calendar Screen (Compact GitHub-Style Circles) ---

    private fun buildCalendarPage() {
        val root = makePageRoot(Page.CALENDAR)
        root.layoutTransition = null
        addSubPageHeader(root, "Discipline Calendar")

        val overviewCard = UiTheme.card(this).apply {
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        calendarSummaryText = UiTheme.bodyText(this, "", secondary = false, sizeSp = 13.5f)
        overviewCard.addView(calendarSummaryText)

        // Compact 5-step Red -> Green legend
        val legendRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(6))
        }
        legendRow.addView(UiTheme.bodyText(this, "Bad", secondary = true, sizeSp = 11f).apply {
            setPadding(0, 0, dp(7), 0)
        })
        val legendScores = intArrayOf(15, 38, 60, 80, 98)
        val legDotSz = dp(9)
        for (sc in legendScores) {
            val d = View(this).apply {
                background = GradientDrawable().apply {
                    this.shape = GradientDrawable.OVAL
                    setColor(Discipline.scoreColor(sc))
                }
                layoutParams = LinearLayout.LayoutParams(legDotSz, legDotSz).apply {
                    rightMargin = dp(5)
                }
            }
            legendRow.addView(d)
        }
        legendRow.addView(UiTheme.bodyText(this, "Perfect", secondary = true, sizeSp = 11f).apply {
            setPadding(dp(2), 0, 0, 0)
        })
        overviewCard.addView(legendRow)

        calendarDetailText = UiTheme.bodyText(
            this,
            "Tap any day circle to inspect its score breakdown.",
            secondary = true,
            sizeSp = 12.5f
        )
        overviewCard.addView(calendarDetailText)
        root.addView(overviewCard)

        val gridCard = UiTheme.card(this).apply {
            layoutTransition = null
            setPadding(dp(14), dp(14), dp(14), dp(12))
        }
        calendarMonthsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutTransition = null
        }
        gridCard.addView(calendarMonthsContainer)
        root.addView(gridCard)
    }

    private fun styleCalendarDot(dot: View, score: Int?, isToday: Boolean, isSelected: Boolean, acc: Int) {
        dot.background = GradientDrawable().apply {
            this.shape = GradientDrawable.OVAL
            setColor(Discipline.scoreColor(score))
            when {
                isSelected -> setStroke(dp(2), UiTheme.TEXT_PRIMARY)
                isToday -> setStroke(dp(1), if (score == null) acc else UiTheme.TEXT_PRIMARY)
                score == null -> setStroke(dp(1), UiTheme.STROKE)
            }
        }
    }

    private fun renderCalendarPage() {
        val allStats = Discipline.allDayStats(this).toMutableMap()
        val todayStat = Discipline.todayStats(this)
        if (todayStat.hasActivity()) allStats[todayStat.ymd] = todayStat

        val todayYmdInt = Prefs.todayYmd(this)
        val todayYmdStr = todayYmdInt.toString()
        val acc = UiTheme.accent(this)

        // Signature guard: never rebuild views unless actual data/day/accent changed (eliminates blinking & dropped taps)
        val sigBuilder = StringBuilder(256)
        sigBuilder.append(todayYmdStr).append('|').append(acc).append('|')
        for (k in allStats.keys.sorted()) {
            val ds = allStats[k] ?: continue
            sigBuilder.append(k).append(':').append(ds.score())
                .append(',').append(ds.approvedMin)
                .append(',').append(ds.earlyLocks)
                .append(',').append(ds.bypasses)
                .append(',').append(ds.blocks).append(';')
        }
        val sig = sigBuilder.toString()
        if (sig == lastCalendarSig) return
        lastCalendarSig = sig

        val nowCal = TimeGuard.calendarNow(this)
        val cutoffCal = TimeGuard.calendarNow(this).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -11)
        }
        val cutoffYmd = cutoffCal.get(Calendar.YEAR) * 10000 + (cutoffCal.get(Calendar.MONTH) + 1) * 100 + 1

        var trackedCount = 0
        var totalScore = 0
        for ((ymd, ds) in allStats) {
            val ymdInt = ymd.toIntOrNull() ?: continue
            if (ymdInt >= cutoffYmd) {
                trackedCount++
                totalScore += ds.score()
            }
        }
        calendarSummaryText.text = if (trackedCount > 0) {
            val avg = totalScore / trackedCount
            "12-Month Avg: $avg/100 (${Discipline.scoreBandLabel(avg)})  •  $trackedCount active day${if (trackedCount == 1) "" else "s"}"
        } else {
            "Last 12 months  •  No completed sessions recorded yet"
        }

        calendarMonthsContainer.removeAllViews()
        calendarDotViews.clear()

        val monthFmt = SimpleDateFormat("MMM ''yy", Locale.getDefault())
        val dayFmt = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        val wkLetters = arrayOf("M", "T", "W", "T", "F", "S", "S")
        val cellDotSz = dp(9)

        // Build 6 compact rows x 2 months side by side (12 months total, clean month divisions)
        for (rowIdx in 0 until 6) {
            val pairRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (rowIdx > 0) topMargin = dp(12)
                }
            }

            for (colIdx in 0 until 2) {
                val mOffset = rowIdx * 2 + colIdx
                val mCal = (nowCal.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, -mOffset)
                }
                val year = mCal.get(Calendar.YEAR)
                val monthIdx = mCal.get(Calendar.MONTH)
                val daysInMonth = mCal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val firstDow = (mCal.get(Calendar.DAY_OF_WEEK) + 5) % 7

                var mScoreSum = 0
                var mCount = 0
                for (day in 1..daysInMonth) {
                    val ymd = String.format(Locale.US, "%04d%02d%02d", year, monthIdx + 1, day)
                    val ds = allStats[ymd]
                    if (ds != null) {
                        mScoreSum += ds.score()
                        mCount++
                    }
                }

                val mBlock = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = UiTheme.cardDrawable(this@MainActivity, bg = UiTheme.SURFACE_ALT, stroke = UiTheme.STROKE_SOFT, radiusDp = 12)
                    setPadding(dp(8), dp(8), dp(8), dp(7))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (colIdx == 0) rightMargin = dp(6) else leftMargin = dp(6)
                    }
                }

                val headerRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(2), 0, dp(2), dp(4))
                }
                val titleTv = TextView(this).apply {
                    text = monthFmt.format(mCal.time)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    setTextColor(UiTheme.TEXT_PRIMARY)
                    tag = "bold"
                    typeface = UiTheme.typeface(this@MainActivity, true)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                val avgTv = TextView(this).apply {
                    if (mCount > 0) {
                        val mAvg = mScoreSum / mCount
                        text = "$mAvg"
                        setTextColor(Discipline.scoreColor(mAvg))
                    } else {
                        text = "—"
                        setTextColor(UiTheme.TEXT_SECONDARY)
                    }
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    tag = "bold"
                    typeface = UiTheme.typeface(this@MainActivity, true)
                }
                headerRow.addView(titleTv)
                headerRow.addView(avgTv)
                mBlock.addView(headerRow)

                val wkRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(0, 0, 0, dp(2))
                }
                for (wl in wkLetters) {
                    val tv = TextView(this).apply {
                        text = wl
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f)
                        setTextColor(UiTheme.TEXT_SECONDARY)
                        typeface = UiTheme.typeface(this@MainActivity, false)
                        gravity = Gravity.CENTER
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    wkRow.addView(tv)
                }
                mBlock.addView(wkRow)

                var dayNum = 1
                val totalCells = firstDow + daysInMonth
                val rowsNeeded = (totalCells + 6) / 7
                for (r in 0 until rowsNeeded) {
                    val weekRow = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }
                    for (c in 0 until 7) {
                        val cellIndex = r * 7 + c
                        val cell = FrameLayout(this).apply {
                            layoutParams = LinearLayout.LayoutParams(0, dp(18), 1f)
                        }
                        if (cellIndex >= firstDow && dayNum <= daysInMonth) {
                            val dVal = dayNum
                            dayNum++
                            val ymdInt = year * 10000 + (monthIdx + 1) * 100 + dVal
                            val ymd = String.format(Locale.US, "%04d%02d%02d", year, monthIdx + 1, dVal)
                            val ds = allStats[ymd]
                            val sc = ds?.score()
                            val isToday = ymd == todayYmdStr
                            val isFuture = ymdInt > todayYmdInt

                            val dot = View(this).apply {
                                alpha = if (isFuture) 0.30f else 1f
                                layoutParams = FrameLayout.LayoutParams(cellDotSz, cellDotSz, Gravity.CENTER)
                            }
                            styleCalendarDot(dot, sc, isToday, ymd == selectedCalendarYmd, acc)
                            cell.addView(dot)
                            calendarDotViews[ymd] = dot to sc

                            if (!isFuture) {
                                cell.isClickable = true
                                cell.setOnClickListener {
                                    val prevYmd = selectedCalendarYmd
                                    selectedCalendarYmd = ymd
                                    if (prevYmd.isNotEmpty() && prevYmd != ymd) {
                                        calendarDotViews[prevYmd]?.let { (pv, psc) ->
                                            styleCalendarDot(pv, psc, prevYmd == todayYmdStr, false, acc)
                                        }
                                    }
                                    styleCalendarDot(dot, sc, isToday, true, acc)

                                    val dCal = Calendar.getInstance().apply { set(year, monthIdx, dVal) }
                                    val dLabel = dayFmt.format(dCal.time)
                                    if (ds != null) {
                                        val dScore = ds.score()
                                        calendarDetailText.text =
                                            "$dLabel  •  Score $dScore/100 (${Discipline.scoreBandLabel(dScore)})\n" +
                                            "Approved: ${ds.approvedMin}m  •  Early locks: ${ds.earlyLocks}  •  Bypasses: ${ds.bypasses}  •  Blocked: ${ds.blocks}"
                                    } else {
                                        calendarDetailText.text = "$dLabel  •  No study sessions recorded"
                                    }
                                }
                            }
                        }
                        weekRow.addView(cell)
                    }
                    mBlock.addView(weekRow)
                }
                pairRow.addView(mBlock)
            }
            calendarMonthsContainer.addView(pairRow)
        }
    }

    // --- Page 5: Dedicated Vacation Mode Screen ---

    private fun buildVacationPage() {
        val root = makePageRoot(Page.VACATION)
        addSubPageHeader(root, "Vacation Mode")

        val card = UiTheme.card(this)
        card.addView(UiTheme.bodyText(
            this,
            "Schedule a vacation from a start date through the last day. Nothing is blocked and no morning prompts appear during vacation days.",
            secondary = true,
            sizeSp = 14f
        ).apply { setPadding(0, 0, 0, dp(14)) })

        vacationStatusText = UiTheme.bodyText(this, "", secondary = false, sizeSp = 15.5f)
        vacationLockNote = UiTheme.bodyText(this, "", secondary = true, sizeSp = 13f).apply {
            setPadding(0, dp(6), 0, dp(6))
        }
        card.addView(vacationStatusText)
        card.addView(vacationLockNote)

        btnSetVacation = UiTheme.pillButton(this, "Set Vacation Dates", UiTheme.PillStyle.PRIMARY) {
            pickVacationDates()
        }
        btnClearVacation = UiTheme.pillButton(this, "Clear", UiTheme.PillStyle.SECONDARY) {
            if (Prefs.inSession(this)) {
                Toast.makeText(this, "Vacation dates can only be changed during break times.", Toast.LENGTH_SHORT).show()
            } else {
                Prefs.clearVacation(this)
                EventLog.add(this, "Vacation cleared")
                LockInTileService.requestUpdate(this)
                Toast.makeText(this, "Vacation cleared.", Toast.LENGTH_SHORT).show()
                refresh()
            }
        }
        card.addView(UiTheme.buttonRow(this, btnSetVacation, btnClearVacation, topMarginDp = 14))
        root.addView(card)
    }

    // --- Page 6: Dedicated Event Log Screen ---

    private fun buildLogPage() {
        val root = makePageRoot(Page.LOG)
        addSubPageHeader(root, "Event Log")

        val card = UiTheme.card(this)
        val clearBtn = UiTheme.pillButton(this, "Clear Log", UiTheme.PillStyle.DANGER, compact = true) {
            EventLog.clear(this)
            renderFullLog()
            refresh()
            Toast.makeText(this, "Event log cleared.", Toast.LENGTH_SHORT).show()
        }
        card.addView(clearBtn, UiTheme.fullWidthLp(this, topMarginDp = 0))

        fullLogContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(14), 0, 0)
        }
        card.addView(fullLogContainer)
        root.addView(card)
    }

    private fun renderFullLog() {
        fullLogContainer.removeAllViews()
        val entries = EventLog.list(this)
        if (entries.isEmpty()) {
            fullLogContainer.addView(UiTheme.bodyText(this, "No events recorded yet.", secondary = true, sizeSp = 14f))
            return
        }
        for (item in entries) {
            val tv = UiTheme.bodyText(this, item, secondary = false, sizeSp = 13.5f).apply {
                background = UiTheme.cardDrawable(this@MainActivity, bg = UiTheme.SURFACE_ALT, stroke = UiTheme.STROKE_SOFT, radiusDp = 14)
                setPadding(dp(14), dp(10), dp(14), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
            }
            fullLogContainer.addView(tv)
        }
    }

    // --- Page 7: Dedicated Notification Digest Screen ---

    private fun buildDigestPage() {
        val root = makePageRoot(Page.DIGEST)
        addSubPageHeader(root, "Notification Digest")

        val card = UiTheme.card(this)
        digestStatusText = UiTheme.bodyText(this, "", secondary = true, sizeSp = 13.5f).apply {
            setPadding(0, 0, 0, dp(10))
        }
        card.addView(digestStatusText)

        val clearBtn = UiTheme.pillButton(this, "Clear Delivered Digest", UiTheme.PillStyle.DANGER, compact = true) {
            NotificationBatcher.clearDelivered(this)
            renderDigest()
            refresh()
            Toast.makeText(this, "Notification digest cleared.", Toast.LENGTH_SHORT).show()
        }
        card.addView(clearBtn, UiTheme.fullWidthLp(this, topMarginDp = 2))

        digestListContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutTransition = UiTheme.smoothLayoutTransition(this@MainActivity)
            setPadding(0, dp(14), 0, 0)
        }
        card.addView(digestListContainer)
        root.addView(card)
    }

    private fun renderDigest() {
        val inFocus = Prefs.inSession(this)
        val delivered = NotificationBatcher.deliveredList(this)

        digestStatusText.text = when {
            inFocus ->
                "Focus session active — incoming notifications from blocked apps are held quietly and will appear here at break."
            !notifListenerOk() ->
                "Enable Notification access in Settings to batch notifications from blocked apps."
            else ->
                "Tap a notification to jump straight to it and clear it, or tap − to dismiss."
        }

        digestListContainer.removeAllViews()
        if (delivered.isEmpty()) {
            digestListContainer.addView(
                UiTheme.bodyText(this, "No delivered notifications.", secondary = true, sizeSp = 14f)
            )
            return
        }

        val tf = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
        for (item in delivered) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = UiTheme.cardDrawable(this@MainActivity, bg = UiTheme.SURFACE_ALT, stroke = UiTheme.STROKE_SOFT, radiusDp = 16)
                setPadding(dp(14), dp(12), dp(10), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
            }

            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    if (Prefs.inSession(this@MainActivity) && Prefs.isAppBlockedNow(this@MainActivity, item.pkg)) {
                        Toast.makeText(this@MainActivity, "App is locked during focus session.", Toast.LENGTH_SHORT).show()
                    } else {
                        NotificationBatcher.openAndRemove(this@MainActivity, item)
                        renderDigest()
                        refresh()
                    }
                }
            }

            val head = UiTheme.bodyText(this, "${item.appName}  •  ${tf.format(Date(item.timeMs))}", secondary = true, sizeSp = 12.5f).apply {
                setTextColor(UiTheme.accent(this@MainActivity))
            }
            val content = when {
                item.title.isNotEmpty() && item.text.isNotEmpty() -> "${item.title}\n${item.text}"
                item.title.isNotEmpty() -> item.title
                item.text.isNotEmpty() -> item.text
                else -> "Notification"
            }
            val body = UiTheme.bodyText(this, content, secondary = false, sizeSp = 14f).apply {
                setPadding(0, dp(4), 0, 0)
            }
            textCol.addView(head)
            textCol.addView(body)

            val minusBtn = UiTheme.pillButton(this, "−", UiTheme.PillStyle.SECONDARY, compact = true) {
                NotificationBatcher.removeDeliveredItem(this, item)
                renderDigest()
                refresh()
            }.apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                minimumHeight = dp(34)
                val pH = dp(12)
                val pV = dp(4)
                setPadding(pH, pV, pH, pV)
            }

            row.addView(textCol)
            row.addView(minusBtn, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = dp(10) })
            digestListContainer.addView(row)
        }
    }

    // --- Page 8: Dedicated Settings Screen ---

    private fun buildSettingsPage() {
        val root = makePageRoot(Page.SETTINGS)
        addSubPageHeader(root, "Settings")

        // Appearance & Animations card
        val appCard = UiTheme.card(this)
        appCard.addView(UiTheme.sectionTitle(this, "Appearance"))
        themeSettingBtn = UiTheme.pillButton(this, "Accent Theme", UiTheme.PillStyle.PRIMARY) {
            UiTheme.showThemePicker(this) { reapplyTheme() }
        }
        fontSettingBtn = UiTheme.pillButton(this, "Typography", UiTheme.PillStyle.SECONDARY) {
            showFontPicker()
        }
        appCard.addView(UiTheme.buttonRow(this, themeSettingBtn, fontSettingBtn, topMarginDp = 6))

        animationsBtn = UiTheme.pillButton(this, "", UiTheme.PillStyle.SECONDARY, compact = true) {
            val next = !Prefs.animationsEnabled(this)
            Prefs.setAnimationsEnabled(this, next)
            UiTheme.applyAnimationsTree(this, pageHost)
            EventLog.add(this, if (next) "Enabled app animations" else "Disabled all app animations")
            updateRedirectButtons()
        }
        appCard.addView(animationsBtn, UiTheme.fullWidthLp(this, topMarginDp = 10))
        root.addView(appCard)

        // Block Screen, Notifications & Bypass card
        val blockCard = UiTheme.card(this)
        blockCard.addView(UiTheme.sectionTitle(this, "Block Screen & Bypass"))
        blockCard.addView(UiTheme.bodyText(
            this,
            "After 5 seconds on the block screen, LockIn can automatically open your chosen study app. Weekly bypass duration can be changed during break times only.",
            secondary = true,
            sizeSp = 13.5f
        ).apply { setPadding(0, 0, 0, dp(10)) })

        autoRedirectBtn = UiTheme.pillButton(this, "", UiTheme.PillStyle.SECONDARY, compact = true) {
            if (Prefs.inSession(this)) {
                Toast.makeText(this, "Locked during active study sessions.", Toast.LENGTH_SHORT).show()
                return@pillButton
            }
            val next = !Prefs.autoRedirectEnabled(this)
            Prefs.setAutoRedirectEnabled(this, next)
            EventLog.add(this, if (next) "Enabled 5s study auto-redirect" else "Disabled 5s study auto-redirect")
            updateRedirectButtons()
        }
        defaultStudyAppBtn = UiTheme.pillButton(this, "", UiTheme.PillStyle.SECONDARY, compact = true) {
            if (Prefs.inSession(this)) {
                Toast.makeText(this, "Locked during active study sessions.", Toast.LENGTH_SHORT).show()
                return@pillButton
            }
            pickDefaultStudyApp()
        }
        blockCard.addView(UiTheme.buttonRow(this, autoRedirectBtn, defaultStudyAppBtn, topMarginDp = 6))

        batchNotifBtn = UiTheme.pillButton(this, "", UiTheme.PillStyle.SECONDARY, compact = true) {
            if (Prefs.inSession(this)) {
                Toast.makeText(this, "Locked during active study sessions.", Toast.LENGTH_SHORT).show()
                return@pillButton
            }
            val next = !Prefs.notifBatchingEnabled(this)
            Prefs.setNotifBatchingEnabled(this, next)
            EventLog.add(this, if (next) "Enabled notification batching" else "Disabled notification batching")
            updateRedirectButtons()
        }
        approvedBtn = UiTheme.pillButton(this, "Approved Study Apps", UiTheme.PillStyle.SECONDARY, compact = true) {
            if (Prefs.inSession(this)) {
                Toast.makeText(this, "Locked during active study sessions.", Toast.LENGTH_SHORT).show()
                return@pillButton
            }
            editApproved()
        }
        blockCard.addView(UiTheme.buttonRow(this, batchNotifBtn, approvedBtn, topMarginDp = 12))

        extendedBypassBtn = UiTheme.pillButton(this, "", UiTheme.PillStyle.SECONDARY, compact = true) {
            if (Prefs.inSession(this)) {
                Toast.makeText(this, "Bypass duration can only be changed during break times.", Toast.LENGTH_SHORT).show()
                return@pillButton
            }
            val next = !Prefs.extendedBypassEnabled(this)
            Prefs.setExtendedBypassEnabled(this, next)
            EventLog.add(this, if (next) "Weekly bypass set to 12 hours" else "Weekly bypass set to 30 minutes")
            updateRedirectButtons()
        }
        graceTimerBtn = UiTheme.pillButton(this, "", UiTheme.PillStyle.SECONDARY, compact = true) {
            if (Prefs.inSession(this)) {
                Toast.makeText(this, "Grace timer can only be changed during break times.", Toast.LENGTH_SHORT).show()
                return@pillButton
            }
            val next = !Prefs.graceTimerEnabled(this)
            Prefs.setGraceTimerEnabled(this, next)
            if (!next) Notifier.cancelGraceTimer(this)
            EventLog.add(this, if (next) "Enabled 10-min grace timer" else "Disabled 10-min grace timer")
            updateRedirectButtons()
        }
        blockCard.addView(UiTheme.buttonRow(this, extendedBypassBtn, graceTimerBtn, topMarginDp = 12))

        examCountdownBtn = UiTheme.pillButton(this, "", UiTheme.PillStyle.SECONDARY, compact = true) {
            showCountdownEditor()
        }
        preSessionWarnBtn = UiTheme.pillButton(this, "", UiTheme.PillStyle.SECONDARY, compact = true) {
            val next = !Prefs.preSessionWarningEnabled(this)
            Prefs.setPreSessionWarningEnabled(this, next)
            if (!next) Notifier.cancelPreSessionWarning(this)
            EventLog.add(this, if (next) "Enabled 5-min pre-session warning" else "Disabled 5-min pre-session warning")
            updateRedirectButtons()
        }
        blockCard.addView(UiTheme.buttonRow(this, examCountdownBtn, preSessionWarnBtn, topMarginDp = 12))

        timersSettingBtn = UiTheme.pillButton(this, "App & Website Timers", UiTheme.PillStyle.SECONDARY, compact = true) {
            showPage(Page.TIMERS)
        }
        blockCard.addView(timersSettingBtn, UiTheme.fullWidthLp(this, topMarginDp = 12))
        updateRedirectButtons()
        root.addView(blockCard)

        // Quick 2-Minute Break card (1 per hour during active focus sessions)
        val quickCard = UiTheme.card(this)
        quickCard.addView(UiTheme.sectionTitle(this, "Quick 2-Minute Break"))
        quickBreakStatusText = UiTheme.bodyText(this, "", secondary = true, sizeSp = 13.5f).apply {
            setPadding(0, 0, 0, dp(10))
        }
        quickCard.addView(quickBreakStatusText)
        quickBreakBtn = UiTheme.pillButton(this, "Take 2-Minute Break", UiTheme.PillStyle.DANGER) {
            QuickBreakDialog.launch(this) {
                LockInTileService.requestUpdate(this)
                refresh()
            }
        }
        quickCard.addView(quickBreakBtn, UiTheme.fullWidthLp(this, topMarginDp = 4))
        root.addView(quickCard)

        // Backup & Restore (.json) card
        val backupCard = UiTheme.card(this)
        backupCard.addView(UiTheme.sectionTitle(this, "Backup & Restore"))
        backupCard.addView(UiTheme.bodyText(
            this,
            "Export or restore your timetables, extra breaks, blocked & exception apps, websites, theme, font, vacation, and event log as a .json file (backwards compatible with all earlier backups).",
            secondary = true,
            sizeSp = 13.5f
        ).apply { setPadding(0, 0, 0, dp(10)) })

        exportBackupBtn = UiTheme.pillButton(this, "Export (.json)", UiTheme.PillStyle.PRIMARY) {
            val i = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/json"
                putExtra(Intent.EXTRA_TITLE, "lockin-backup.json")
            }
            try {
                startActivityForResult(i, REQ_EXPORT_BACKUP)
            } catch (_: Exception) {
                Toast.makeText(this, "Unable to open file saver.", Toast.LENGTH_SHORT).show()
            }
        }
        restoreBackupBtn = UiTheme.pillButton(this, "Restore (.json)", UiTheme.PillStyle.SECONDARY) {
            if (Prefs.inSession(this)) {
                Toast.makeText(this, "Restore is locked during active study sessions.", Toast.LENGTH_SHORT).show()
                return@pillButton
            }
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            try {
                startActivityForResult(i, REQ_RESTORE_BACKUP)
            } catch (_: Exception) {
                Toast.makeText(this, "Unable to open file picker.", Toast.LENGTH_SHORT).show()
            }
        }
        backupCard.addView(UiTheme.buttonRow(this, exportBackupBtn, restoreBackupBtn, topMarginDp = 4))
        root.addView(backupCard)

        // Permissions card (automatically hidden once all permissions are granted & satisfied)
        permCard = UiTheme.card(this)
        permCard.addView(UiTheme.sectionTitle(this, "Permissions"))
        perm(permCard, "Accessibility > LockIn > ON (required)", { accessOk() },
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        permA11yHintBox = buildA11yRestrictedHintBox()
        permCard.addView(permA11yHintBox, UiTheme.fullWidthLp(this, topMarginDp = 10))
        perm(permCard, "Display over other apps (recommended)", { overlayOk() },
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        perm(permCard, "Usage access (backup mode)", { usageOk() }, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        perm(permCard, "Notifications (required)", { notifOk() },
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
        perm(permCard, "Notification access (for notification batching)", { notifListenerOk() },
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        perm(permCard, "Battery: Unrestricted (recommended)", { batteryOk() },
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        perm(permCard, "Exact alarms (recommended)", { alarmOk() },
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
        root.addView(permCard)

        // Updates & Changelog row at the bottom of Settings
        checkUpdatesBtn = UiTheme.pillButton(
            this,
            "Check for Updates",
            UiTheme.PillStyle.SECONDARY,
            compact = true
        ) {
            val cached = AppUpdater.latestAvailable
            if (cached != null) {
                AppUpdater.showUpdateDialog(this, cached) { updateCheckButtonUi() }
                return@pillButton
            }
            checkUpdatesBtn.isEnabled = false
            checkUpdatesBtn.text = "Checking…"
            AppUpdater.checkForUpdate(this, manual = true) { update, err ->
                checkUpdatesBtn.isEnabled = true
                updateCheckButtonUi()
                when {
                    update != null -> AppUpdater.showUpdateDialog(this, update) { updateCheckButtonUi() }
                    err != null -> Toast.makeText(this, err, Toast.LENGTH_SHORT).show()
                    else -> Toast.makeText(this, "LockIn is up to date (${AppUpdater.currentVersionName(this)})", Toast.LENGTH_SHORT).show()
                }
            }
        }
        val changelogBtn = UiTheme.pillButton(
            this,
            "Changelog  •  ${Changelog.LATEST_VERSION}",
            UiTheme.PillStyle.SECONDARY,
            compact = true
        ) {
            showPage(Page.CHANGELOG)
        }
        root.addView(UiTheme.buttonRow(this, checkUpdatesBtn, changelogBtn, topMarginDp = 4))
        updateCheckButtonUi()
    }

    // --- Page 9: Daily App & Website Timers Screen ---

    private fun buildA11yRestrictedHintBox(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = UiTheme.cardDrawable(this@MainActivity, bg = UiTheme.SURFACE_ALT, stroke = UiTheme.STROKE_SOFT, radiusDp = 14)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            addView(
                UiTheme.bodyText(
                    this@MainActivity,
                    "If Accessibility shows \"Restricted setting\":",
                    secondary = false,
                    sizeSp = 12.5f
                ).apply {
                    tag = "bold"
                    typeface = UiTheme.typeface(this@MainActivity, true)
                    setTextColor(UiTheme.STATUS_WARN)
                    setPadding(0, 0, 0, dp(4))
                }
            )
            addView(
                UiTheme.bodyText(
                    this@MainActivity,
                    "1. Tap Accessibility above and tap LockIn once (Android will show Restricted setting).\n" +
                        "2. Go to your home screen, press and hold the LockIn app icon, then tap App info (opening App info from inside the app won't show the 3 dots).\n" +
                        "3. Tap the 3 dots (⋮) at the top right -> Allow restricted settings.\n" +
                        "4. Return to Accessibility -> LockIn -> turn ON.",
                    secondary = true,
                    sizeSp = 12f
                )
            )
        }
    }

    private fun buildTimersPage() {
        val root = makePageRoot(Page.TIMERS)
        addSubPageHeader(root, "App & Website Timers", backTarget = Page.SETTINGS)

        timersLockNote = UiTheme.bodyText(this, "", secondary = true, sizeSp = 13f).apply {
            setPadding(dp(4), 0, dp(4), dp(12))
        }
        root.addView(timersLockNote)

        // Card 1: Daily App Timers
        val appCard = UiTheme.card(this)
        appCard.addView(UiTheme.sectionTitle(this, "App Timers"))
        appCard.addView(
            UiTheme.bodyText(
                this,
                "Set a daily time limit per app. Once used up, the app stays blocked until midnight (paused during Vacation Mode).",
                secondary = true,
                sizeSp = 13f
            ).apply { setPadding(0, 0, 0, dp(10)) }
        )
        addAppTimerBtn = UiTheme.pillButton(this, "+ Add App Timer", UiTheme.PillStyle.PRIMARY, compact = true) {
            if (Prefs.inSession(this)) {
                Toast.makeText(this, "Timers can only be edited during break times.", Toast.LENGTH_SHORT).show()
                return@pillButton
            }
            showAddAppTimerPicker()
        }
        appCard.addView(addAppTimerBtn, UiTheme.fullWidthLp(this, topMarginDp = 2))
        appTimersContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutTransition = null
            setPadding(0, dp(10), 0, 0)
        }
        appCard.addView(appTimersContainer)
        root.addView(appCard)

        // Card 2: Daily Website Timers
        val webCard = UiTheme.card(this)
        webCard.addView(UiTheme.sectionTitle(this, "Website Timers"))
        webCard.addView(
            UiTheme.bodyText(
                this,
                "Limit daily time on any website or subdomain across browsers and in-app WebViews.",
                secondary = true,
                sizeSp = 13f
            ).apply { setPadding(0, 0, 0, dp(10)) }
        )
        websiteTimerInput = UiTheme.styledInput(this, "e.g. youtube.com or reddit.com")
        val addWebRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        websiteTimerMinInput = UiTheme.styledInput(this, "Min (e.g. 30)").apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText("30")
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(8)
            }
        }
        addWebsiteTimerBtn = UiTheme.pillButton(this, "Add", UiTheme.PillStyle.PRIMARY, compact = true) {
            if (Prefs.inSession(this)) {
                Toast.makeText(this, "Timers can only be edited during break times.", Toast.LENGTH_SHORT).show()
                return@pillButton
            }
            val rawSite = websiteTimerInput.text.toString().trim()
            val mins = websiteTimerMinInput.text.toString().trim().toIntOrNull() ?: 0
            if (rawSite.isEmpty() || mins !in 1..720) {
                Toast.makeText(this, "Enter a valid domain and 1–720 minutes.", Toast.LENGTH_SHORT).show()
                return@pillButton
            }
            val saved = UsageTimers.setWebsiteTimer(this, rawSite, mins)
            if (saved == null) {
                Toast.makeText(this, "Enter a valid domain like youtube.com", Toast.LENGTH_SHORT).show()
                return@pillButton
            }
            websiteTimerInput.setText("")
            EventLog.add(this, "Set daily website timer: $saved (${mins}m/day)")
            lastTimersSig = ""
            renderTimersPage()
            updateRedirectButtons()
        }
        addWebRow.addView(websiteTimerMinInput)
        addWebRow.addView(addWebsiteTimerBtn)

        webCard.addView(websiteTimerInput, UiTheme.fullWidthLp(this, topMarginDp = 2))
        webCard.addView(addWebRow, UiTheme.fullWidthLp(this, topMarginDp = 2))

        websiteTimersContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutTransition = null
            setPadding(0, dp(10), 0, 0)
        }
        webCard.addView(websiteTimersContainer)
        root.addView(webCard)
    }

    private fun renderTimersPage() {
        val editable = !Prefs.inSession(this)
        val appMap = UsageTimers.appTimers(this)
        val webMap = UsageTimers.websiteTimers(this)

        val sigBuilder = StringBuilder()
        sigBuilder.append(editable).append('|')
        for ((pkg, lim) in appMap) {
            sigBuilder.append(pkg).append(':').append(lim).append(':').append(UsageTimers.appUsedSeconds(this, pkg) / 15).append(',')
        }
        sigBuilder.append('|')
        for ((site, lim) in webMap) {
            sigBuilder.append(site).append(':').append(lim).append(':').append(UsageTimers.websiteUsedSeconds(this, site) / 15).append(',')
        }
        val sig = sigBuilder.toString()
        if (sig == lastTimersSig) return
        lastTimersSig = sig

        timersLockNote.text = if (editable) {
            "Break time — daily limits reset automatically at midnight."
        } else {
            "Locked during study hours — timers can be edited during break times."
        }
        addAppTimerBtn.isEnabled = editable
        addAppTimerBtn.alpha = if (editable) 1f else 0.45f
        websiteTimerInput.isEnabled = editable
        websiteTimerMinInput.isEnabled = editable
        addWebsiteTimerBtn.isEnabled = editable
        addWebsiteTimerBtn.alpha = if (editable) 1f else 0.45f

        // Render App Timers list
        appTimersContainer.removeAllViews()
        if (appMap.isEmpty()) {
            appTimersContainer.addView(
                UiTheme.bodyText(this, "No app timers set yet.", secondary = true, sizeSp = 13f).apply {
                    setPadding(dp(4), dp(4), dp(4), dp(4))
                }
            )
        } else {
            val sortedApps = appMap.entries.sortedBy { (pkg, _) ->
                allInstalledApps.firstOrNull { it.first == pkg }?.second?.lowercase() ?: pkg.lowercase()
            }
            for ((pkg, limitMin) in sortedApps) {
                val appName = allInstalledApps.firstOrNull { it.first == pkg }?.second ?: pkg
                val usedSec = UsageTimers.appUsedSeconds(this, pkg)
                val exceeded = usedSec >= limitMin * 60
                val row = buildTimerRow(
                    title = appName,
                    subtitle = "${UsageTimers.formatUsed(usedSec)} / ${limitMin}m today" + if (exceeded) "  •  Locked" else "",
                    exceeded = exceeded,
                    editable = editable,
                    onEdit = {
                        showMinutesLimitDialog(appName, limitMin) { newMin ->
                            UsageTimers.setAppTimer(this, pkg, newMin)
                            EventLog.add(this, "Updated app timer: $appName (${newMin}m/day)")
                            lastTimersSig = ""
                            renderTimersPage()
                            updateRedirectButtons()
                        }
                    },
                    onRemove = {
                        UsageTimers.removeAppTimer(this, pkg)
                        EventLog.add(this, "Removed app timer: $appName")
                        lastTimersSig = ""
                        renderTimersPage()
                        updateRedirectButtons()
                    }
                )
                appTimersContainer.addView(row, UiTheme.fullWidthLp(this, topMarginDp = 8))
            }
        }

        // Render Website Timers list
        websiteTimersContainer.removeAllViews()
        if (webMap.isEmpty()) {
            websiteTimersContainer.addView(
                UiTheme.bodyText(this, "No website timers set yet.", secondary = true, sizeSp = 13f).apply {
                    setPadding(dp(4), dp(4), dp(4), dp(4))
                }
            )
        } else {
            for ((site, limitMin) in webMap.entries.sortedBy { it.key }) {
                val usedSec = UsageTimers.websiteUsedSeconds(this, site)
                val exceeded = usedSec >= limitMin * 60
                val row = buildTimerRow(
                    title = site,
                    subtitle = "${UsageTimers.formatUsed(usedSec)} / ${limitMin}m today" + if (exceeded) "  •  Locked" else "",
                    exceeded = exceeded,
                    editable = editable,
                    onEdit = {
                        showMinutesLimitDialog(site, limitMin) { newMin ->
                            UsageTimers.setWebsiteTimer(this, site, newMin)
                            EventLog.add(this, "Updated website timer: $site (${newMin}m/day)")
                            lastTimersSig = ""
                            renderTimersPage()
                            updateRedirectButtons()
                        }
                    },
                    onRemove = {
                        UsageTimers.removeWebsiteTimer(this, site)
                        EventLog.add(this, "Removed website timer: $site")
                        lastTimersSig = ""
                        renderTimersPage()
                        updateRedirectButtons()
                    }
                )
                websiteTimersContainer.addView(row, UiTheme.fullWidthLp(this, topMarginDp = 8))
            }
        }
    }

    private fun buildTimerRow(
        title: String,
        subtitle: String,
        exceeded: Boolean,
        editable: Boolean,
        onEdit: () -> Unit,
        onRemove: () -> Unit
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = UiTheme.cardDrawable(this@MainActivity, bg = UiTheme.SURFACE_ALT, stroke = UiTheme.STROKE_SOFT, radiusDp = 14)
            setPadding(dp(14), dp(10), dp(10), dp(10))
        }
        val textStack = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(8)
            }
        }
        textStack.addView(UiTheme.bodyText(this, title, secondary = false, sizeSp = 14f).apply {
            tag = "bold"
            typeface = UiTheme.typeface(this@MainActivity, true)
        })
        textStack.addView(UiTheme.bodyText(this, subtitle, secondary = true, sizeSp = 12f).apply {
            if (exceeded) setTextColor(UiTheme.STATUS_WARN)
        })
        row.addView(textStack)

        val editBtn = UiTheme.pillButton(this, "Edit", UiTheme.PillStyle.SECONDARY, compact = true) {
            if (editable) onEdit() else Toast.makeText(this, "Locked during study hours.", Toast.LENGTH_SHORT).show()
        }.apply {
            isEnabled = editable
            alpha = if (editable) 1f else 0.45f
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                rightMargin = dp(6)
            }
        }
        val delBtn = UiTheme.pillButton(this, "−", UiTheme.PillStyle.DANGER, compact = true) {
            if (editable) onRemove() else Toast.makeText(this, "Locked during study hours.", Toast.LENGTH_SHORT).show()
        }.apply {
            isEnabled = editable
            alpha = if (editable) 1f else 0.45f
        }
        row.addView(editBtn)
        row.addView(delBtn)
        return row
    }

    private fun showAddAppTimerPicker() {
        val safe = Prefs.safePkgs(this)
        val candidates = allInstalledApps.filter { (pkg, _) -> pkg != packageName && pkg !in safe }
        if (candidates.isEmpty()) {
            Toast.makeText(this, "No apps available.", Toast.LENGTH_SHORT).show()
            return
        }
        val names = candidates.map { it.second }.toTypedArray()
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Choose App")
            .setItems(names) { _, which ->
                val (pkg, appName) = candidates[which]
                val existing = UsageTimers.appTimers(this)[pkg] ?: 30
                showMinutesLimitDialog(appName, existing) { mins ->
                    UsageTimers.setAppTimer(this, pkg, mins)
                    EventLog.add(this, "Set daily app timer: $appName (${mins}m/day)")
                    lastTimersSig = ""
                    renderTimersPage()
                    updateRedirectButtons()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showMinutesLimitDialog(targetName: String, initialMin: Int, onSave: (Int) -> Unit) {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val card = UiTheme.card(this, bg = UiTheme.SURFACE, stroke = UiTheme.STROKE).apply {
            setPadding(dp(22), dp(20), dp(22), dp(20))
        }
        card.addView(UiTheme.sectionTitle(this, targetName))
        card.addView(
            UiTheme.bodyText(
                this,
                "Daily limit in minutes (1–720). Resets at midnight.",
                secondary = true,
                sizeSp = 13f
            ).apply { setPadding(0, 0, 0, dp(10)) }
        )

        val input = UiTheme.styledInput(this, "Minutes per day").apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(initialMin.toString())
            setSelection(text.length)
        }
        card.addView(input, UiTheme.fullWidthLp(this, topMarginDp = 2))

        val presets = listOf(15, 30, 45, 60, 90, 120)
        for (pair in presets.chunked(3)) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            for ((idx, m) in pair.withIndex()) {
                val b = UiTheme.pillButton(this, "${m}m", UiTheme.PillStyle.SECONDARY, compact = true) {
                    input.setText(m.toString())
                    input.setSelection(input.text.length)
                }
                row.addView(
                    b,
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (idx > 0) leftMargin = dp(8)
                    }
                )
            }
            card.addView(row, UiTheme.fullWidthLp(this, topMarginDp = 8))
        }

        val cancelBtn = UiTheme.pillButton(this, "Cancel", UiTheme.PillStyle.SECONDARY) { dialog.dismiss() }
        val saveBtn = UiTheme.pillButton(this, "Save", UiTheme.PillStyle.PRIMARY) {
            val mins = input.text.toString().trim().toIntOrNull()
            if (mins == null || mins !in 1..720) {
                Toast.makeText(this, "Enter a number between 1 and 720.", Toast.LENGTH_SHORT).show()
                return@pillButton
            }
            onSave(mins)
            dialog.dismiss()
        }
        card.addView(UiTheme.buttonRow(this, cancelBtn, saveBtn, topMarginDp = 16))

        val wrap = FrameLayout(this).apply {
            setPadding(dp(20), dp(20), dp(20), dp(20))
            addView(card)
        }
        dialog.setContentView(wrap)
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        dialog.show()
    }

    // --- Page 10: Built-in Changelog Screen ---

    private fun buildChangelogPage() {
        val root = makePageRoot(Page.CHANGELOG)
        val copyBtn = UiTheme.iconButton(this, R.drawable.ic_copy, "Copy changelog") {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("LockIn Changelog", Changelog.formatAllAsText()))
            Toast.makeText(this, "Changelog copied", Toast.LENGTH_SHORT).show()
        }
        addSubPageHeader(root, "Changelog", backTarget = Page.SETTINGS, rightAction = copyBtn)

        for (rel in Changelog.releases) {
            val card = UiTheme.card(this)
            val head = UiTheme.sectionTitle(this, "${rel.version}  —  ${rel.headline}").apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f)
                setPadding(0, 0, 0, dp(6))
            }
            card.addView(head)
            for (note in rel.notes) {
                card.addView(
                    UiTheme.bodyText(this, "•  $note", secondary = true, sizeSp = 13.5f).apply {
                        setPadding(0, dp(3), 0, dp(3))
                    }
                )
            }
            root.addView(card)
        }
    }

    // --- Shared Helpers ---

    private fun loadInstalledApps() {
        val pm = packageManager
        val safe = Prefs.safePkgs(this)
        allInstalledApps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { Pair(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .filter { it.first !in safe }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
        Prefs.seed(this, allInstalledApps.map { it.first }.toSet())
        Prefs.seedApproved(this, allInstalledApps)
    }

    private fun applyAccentColorsSilently() {
        UiTheme.stylePill(this, themeSettingBtn, UiTheme.PillStyle.PRIMARY)
        UiTheme.stylePill(this, relockBtn, UiTheme.PillStyle.PRIMARY)
        UiTheme.stylePill(this, endExtraBreakBtn, UiTheme.PillStyle.PRIMARY)
        UiTheme.stylePill(this, endQuickBreakBtn, UiTheme.PillStyle.PRIMARY)
        UiTheme.stylePill(this, startInstantBtn, UiTheme.PillStyle.PRIMARY)
        UiTheme.stylePill(this, exportBackupBtn, UiTheme.PillStyle.PRIMARY)
        UiTheme.stylePill(this, btnSetVacation, UiTheme.PillStyle.PRIMARY)
        UiTheme.stylePill(this, addSlotBtn, UiTheme.PillStyle.PRIMARY)
        UiTheme.stylePill(this, addExtraBreakBtn, UiTheme.PillStyle.PRIMARY)
        UiTheme.stylePill(this, addWebsiteBtn, UiTheme.PillStyle.PRIMARY)
        updateTimetableTabs()
        updateAppFilterButtons()
        updateAllowFilterButtons()
        updateAllowlistUiVisibility()
        updateRedirectButtons()
        lastConsistencySig = ""
        lastCalendarSig = ""
        for (cb in boxes) UiTheme.styleCheckBox(this, cb)
        for (cb in allowBoxes) UiTheme.styleCheckBox(this, cb)
    }

    private fun reapplyTheme() {
        LockInWidgets.updateAll(this)
        if (!Prefs.animationsEnabled(this)) {
            applyAccentColorsSilently()
            refresh()
            return
        }
        pageHost.animate().alpha(0.45f).setDuration(100L).withEndAction {
            applyAccentColorsSilently()
            refresh()
            pageHost.animate().alpha(1f).setDuration(170L).start()
        }.start()
    }

    private fun showInstantFocusPicker() {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val card = UiTheme.card(this, bg = UiTheme.SURFACE, stroke = UiTheme.STROKE).apply {
            setPadding(dp(22), dp(20), dp(22), dp(20))
        }
        card.addView(UiTheme.sectionTitle(this, "Instant Focus Session"))
        card.addView(UiTheme.bodyText(
            this,
            "Choose a duration. Instant sessions can be cancelled anytime with one click on the main screen.",
            secondary = true,
            sizeSp = 13.5f
        ))

        val durations = listOf(15, 30, 45, 60, 90, 120)
        for (pair in durations.chunked(2)) {
            val btns = pair.map { mins ->
                UiTheme.pillButton(this, "$mins min", UiTheme.PillStyle.SECONDARY) {
                    Prefs.startInstantSession(this, mins)
                    EventLog.add(this, "Started Instant Focus ($mins min)")
                    LockInTileService.requestUpdate(this)
                    dialog.dismiss()
                    Toast.makeText(this, "Instant Focus started for $mins min.", Toast.LENGTH_SHORT).show()
                    refresh()
                }
            }
            card.addView(UiTheme.buttonRow(this, btns[0], btns[1], topMarginDp = 10))
        }

        val cancelBtn = UiTheme.pillButton(this, "Close", UiTheme.PillStyle.SECONDARY, compact = true) {
            dialog.dismiss()
        }
        card.addView(cancelBtn, UiTheme.fullWidthLp(this, topMarginDp = 14))

        val wrap = FrameLayout(this).apply {
            setPadding(dp(20), dp(20), dp(20), dp(20))
            addView(card)
        }
        dialog.setContentView(wrap)
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        dialog.show()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        when (requestCode) {
            REQ_EXPORT_BACKUP -> {
                val ok = BackupManager.writeToUri(this, uri)
                Toast.makeText(
                    this,
                    if (ok) "Backup exported successfully." else "Failed to export backup.",
                    Toast.LENGTH_LONG
                ).show()
                refresh()
            }
            REQ_RESTORE_BACKUP -> {
                val ok = BackupManager.restoreFromUri(this, uri)
                if (ok) {
                    UiTheme.applyFontTree(this, pageHost)
                    UiTheme.applyAnimationsTree(this, pageHost)
                    reapplyTheme()
                    rebuildTimetableList()
                    updateAllowlistUiVisibility()
                    renderFilteredApps()
                    renderAllowlistApps()
                    renderBlockedWebsites()
                    renderFullLog()
                    lastConsistencySig = "" 
                    LockInTileService.requestUpdate(this)
                    Toast.makeText(this, "Backup restored successfully.", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(this, "Invalid or unreadable backup file.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun showFontPicker() {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val card = UiTheme.card(this, bg = UiTheme.SURFACE, stroke = UiTheme.STROKE).apply {
            setPadding(dp(22), dp(20), dp(22), dp(20))
        }
        card.addView(UiTheme.sectionTitle(this, "Typography"))
        card.addView(UiTheme.bodyText(this, "20 classic web & editorial typefaces.", secondary = true, sizeSp = 13.5f))

        val current = Prefs.fontKey(this)
        for (cat in listOf("Serif", "Sans-Serif", "Monospace")) {
            val catFonts = UiTheme.fonts.filter { it.category == cat }
            if (catFonts.isEmpty()) continue
            card.addView(UiTheme.bodyText(this, cat, secondary = true, sizeSp = 12.5f).apply {
                setPadding(0, dp(14), 0, dp(2))
            })
            for (f in catFonts) {
                val isSel = f.key == current
                val btn = UiTheme.pillButton(
                    this,
                    if (isSel) "${f.label}  •  Active" else f.label,
                    if (isSel) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY,
                    compact = true
                ) {
                    Prefs.setFontKey(this, f.key)
                    dialog.dismiss()
                    if (Prefs.animationsEnabled(this)) {
                        pageHost.animate().alpha(0.35f).setDuration(100L).withEndAction {
                            UiTheme.applyFontTree(this, pageHost)
                            pageHost.animate().alpha(1f).setDuration(170L).start()
                        }.start()
                    } else {
                        UiTheme.applyFontTree(this, pageHost)
                    }
                }
                btn.typeface = if (f.boldAsset.isEmpty()) {
                    Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                } else {
                    try { Typeface.createFromAsset(assets, f.boldAsset) } catch (_: Exception) { Typeface.SERIF }
                }
                card.addView(btn, UiTheme.fullWidthLp(this, topMarginDp = 8))
            }
        }

        val sv = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            setPadding(dp(18), dp(18), dp(18), dp(18))
            addView(card)
        }
        dialog.setContentView(sv)
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        dialog.show()
    }

    private fun pickVacationDates() {
        if (Prefs.inSession(this)) {
            Toast.makeText(this, "Vacation dates can only be set during break times.", Toast.LENGTH_SHORT).show()
            return
        }
        val cal = TimeGuard.calendarNow(this)
        val startPicker = DatePickerDialog(this, { _, sy, sm, sd ->
            val startYmd = sy * 10000 + (sm + 1) * 100 + sd
            val endPicker = DatePickerDialog(this, { _, ey, em, ed ->
                val endYmd = ey * 10000 + (em + 1) * 100 + ed
                if (endYmd < startYmd) {
                    Toast.makeText(this, "End date must be on or after start date.", Toast.LENGTH_SHORT).show()
                    return@DatePickerDialog
                }
                Prefs.setVacation(this, startYmd, endYmd)
                if (Prefs.isVacationActive(this)) {
                    (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(Notifier.ASK_ID)
                }
                EventLog.add(this, "Vacation set: ${Prefs.fmtYmd(startYmd)} – ${Prefs.fmtYmd(endYmd)}")
                LockInTileService.requestUpdate(this)
                Toast.makeText(
                    this,
                    "Vacation set: ${Prefs.fmtYmd(startYmd)} – ${Prefs.fmtYmd(endYmd)}",
                    Toast.LENGTH_LONG
                ).show()
                refresh()
            }, sy, sm, sd)
            val minEnd = Calendar.getInstance().apply { set(sy, sm, sd, 0, 0, 0) }
            endPicker.datePicker.minDate = minEnd.timeInMillis
            endPicker.setTitle("Vacation End Date (Last Day)")
            endPicker.show()
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
        startPicker.datePicker.minDate = TimeGuard.nowMillis(this) - 86400000L
        startPicker.setTitle("Vacation Start Date")
        startPicker.show()
    }

    private fun updateRedirectButtons() {
        val animOn = Prefs.animationsEnabled(this)
        animationsBtn.text = if (animOn) "Animations: ON" else "Animations: OFF"
        UiTheme.stylePill(this, animationsBtn, if (animOn) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY)

        val on = Prefs.autoRedirectEnabled(this)
        autoRedirectBtn.text = if (on) "Auto-redirect: ON" else "Auto-redirect: OFF"
        UiTheme.stylePill(this, autoRedirectBtn, if (on) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY)

        val pkg = Prefs.resolveStudyAppPkg(this)
        val label = if (pkg != null) {
            allInstalledApps.firstOrNull { it.first == pkg }?.second ?: "Study App"
        } else {
            "Not set"
        }
        defaultStudyAppBtn.text = "Study App: $label"

        val batchOn = Prefs.notifBatchingEnabled(this)
        batchNotifBtn.text = if (batchOn) "Batch Notifs: ON" else "Batch Notifs: OFF"
        UiTheme.stylePill(this, batchNotifBtn, if (batchOn) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY)

        val ext12h = Prefs.extendedBypassEnabled(this)
        extendedBypassBtn.text = if (ext12h) "Bypass: 12 Hours" else "Bypass: 30 Min"
        UiTheme.stylePill(this, extendedBypassBtn, if (ext12h) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY)

        val graceOn = Prefs.graceTimerEnabled(this)
        graceTimerBtn.text = if (graceOn) "Grace Timer: ON" else "Grace Timer: OFF"
        UiTheme.stylePill(this, graceTimerBtn, if (graceOn) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY)

        val cdOn = Prefs.countdownEnabled(this) && Prefs.countdownYmd(this) > 0
        val cdDays = Prefs.countdownDaysLeft(this)
        examCountdownBtn.text = if (cdOn && cdDays != null) {
            "Countdown: ${maxOf(0, cdDays)}d"
        } else {
            "Countdown: OFF"
        }
        UiTheme.stylePill(this, examCountdownBtn, if (cdOn) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY)

        val warnOn = Prefs.preSessionWarningEnabled(this)
        preSessionWarnBtn.text = if (warnOn) "5m Warning: ON" else "5m Warning: OFF"
        UiTheme.stylePill(this, preSessionWarnBtn, if (warnOn) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY)

        if (::timersSettingBtn.isInitialized) {
            val timerCount = UsageTimers.appTimers(this).size + UsageTimers.websiteTimers(this).size
            timersSettingBtn.text = if (timerCount > 0) "App & Website Timers ($timerCount)" else "App & Website Timers"
            UiTheme.stylePill(this, timersSettingBtn, if (timerCount > 0) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY)
        }
    }

    private fun showCountdownEditor() {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val card = UiTheme.card(this, bg = UiTheme.SURFACE, stroke = UiTheme.STROKE).apply {
            setPadding(dp(22), dp(20), dp(22), dp(20))
        }
        card.addView(UiTheme.sectionTitle(this, "Block Screen Countdown"))
        card.addView(UiTheme.bodyText(
            this,
            "Customize a live day countdown displayed on the \"You are distracted!\" block card.",
            secondary = true,
            sizeSp = 13.5f
        ))

        var enabled = Prefs.countdownEnabled(this)
        var selectedYmd = Prefs.countdownYmd(this)

        val toggleBtn = UiTheme.pillButton(
            this,
            if (enabled) "Countdown: ON" else "Countdown: OFF",
            if (enabled) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY,
            compact = true
        ) {}
        toggleBtn.setOnClickListener {
            enabled = !enabled
            toggleBtn.text = if (enabled) "Countdown: ON" else "Countdown: OFF"
            UiTheme.stylePill(this, toggleBtn, if (enabled) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY)
        }
        card.addView(toggleBtn, UiTheme.fullWidthLp(this, topMarginDp = 12))

        val labelInput = UiTheme.styledInput(this, "Exam / Goal name (e.g. JEE Main)").apply {
            setText(Prefs.countdownLabel(this@MainActivity))
        }
        card.addView(labelInput, UiTheme.fullWidthLp(this, topMarginDp = 10))

        val dateBtn = UiTheme.pillButton(
            this,
            if (selectedYmd > 0) "Target Date: ${Prefs.fmtYmd(selectedYmd)}" else "Pick Target Date",
            UiTheme.PillStyle.SECONDARY,
            compact = true
        ) {}
        dateBtn.setOnClickListener {
            val cal = TimeGuard.calendarNow(this)
            val initY = if (selectedYmd > 0) selectedYmd / 10000 else cal.get(Calendar.YEAR)
            val initM = if (selectedYmd > 0) ((selectedYmd % 10000) / 100) - 1 else cal.get(Calendar.MONTH)
            val initD = if (selectedYmd > 0) selectedYmd % 100 else cal.get(Calendar.DAY_OF_MONTH)
            DatePickerDialog(this, { _, y, m, d ->
                selectedYmd = y * 10000 + (m + 1) * 100 + d
                dateBtn.text = "Target Date: ${Prefs.fmtYmd(selectedYmd)}"
                if (!enabled) {
                    enabled = true
                    toggleBtn.text = "Countdown: ON"
                    UiTheme.stylePill(this, toggleBtn, UiTheme.PillStyle.PRIMARY)
                }
            }, initY, initM, initD).apply {
                setTitle("Select Target Date")
                show()
            }
        }
        card.addView(dateBtn, UiTheme.fullWidthLp(this, topMarginDp = 10))

        val noteInput = UiTheme.styledInput(this, "Optional note (e.g. Every hour counts)").apply {
            setText(Prefs.countdownNote(this@MainActivity))
        }
        card.addView(noteInput, UiTheme.fullWidthLp(this, topMarginDp = 10))

        val cancelBtn = UiTheme.pillButton(this, "Cancel", UiTheme.PillStyle.SECONDARY) { dialog.dismiss() }
        val saveBtn = UiTheme.pillButton(this, "Save", UiTheme.PillStyle.PRIMARY) {
            if (enabled && selectedYmd <= 0) {
                Toast.makeText(this, "Pick a target date first.", Toast.LENGTH_SHORT).show()
                return@pillButton
            }
            Prefs.setCountdown(this, enabled, labelInput.text.toString(), selectedYmd, noteInput.text.toString())
            EventLog.add(this, if (enabled) "Updated countdown: ${Prefs.countdownLabel(this).ifEmpty { Prefs.fmtYmd(selectedYmd) }}" else "Disabled block screen countdown")
            LockInWidgets.updateAll(this)
            updateRedirectButtons()
            dialog.dismiss()
        }
        card.addView(UiTheme.buttonRow(this, cancelBtn, saveBtn, topMarginDp = 16))

        val wrap = ScrollView(this).apply {
            setPadding(dp(18), dp(18), dp(18), dp(18))
            addView(card)
        }
        dialog.setContentView(wrap)
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        dialog.show()
    }

    private fun pickDefaultStudyApp() {
        if (allInstalledApps.isEmpty()) {
            Toast.makeText(this, "No launchable apps found.", Toast.LENGTH_SHORT).show()
            return
        }
        val names = allInstalledApps.map { it.second }.toTypedArray()
        val curPkg = Prefs.resolveStudyAppPkg(this)
        val checkedIdx = allInstalledApps.indexOfFirst { it.first == curPkg }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Default Study App (5s Redirect)")
            .setSingleChoiceItems(names, checkedIdx) { dialog, which ->
                Prefs.setDefaultStudyApp(this, allInstalledApps[which].first)
                EventLog.add(this, "Default study app set to ${allInstalledApps[which].second}")
                updateRedirectButtons()
                dialog.dismiss()
                Toast.makeText(this, "Redirect app set to ${allInstalledApps[which].second}", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun updateTimetableTabs() {
        UiTheme.stylePill(this, tabSchoolBtn, if (!editingHolidaySchedule) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY)
        UiTheme.stylePill(this, tabHolidayBtn, if (editingHolidaySchedule) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY)
    }

    private fun rebuildTimetableList() {
        val editable = !Prefs.inSession(this)
        lastScheduleEditable = editable
        timetableList.removeAllViews()

        val slots = Schedule.windows(this, editingHolidaySchedule)
        if (slots.isEmpty()) {
            timetableList.addView(
                UiTheme.bodyText(this, "No study windows scheduled for this day type.", secondary = true, sizeSp = 14f).apply {
                    setPadding(0, dp(8), 0, dp(8))
                }
            )
        } else {
            for ((index, slot) in slots.withIndex()) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = UiTheme.cardDrawable(this@MainActivity, bg = UiTheme.SURFACE_ALT, stroke = UiTheme.STROKE_SOFT, radiusDp = 16)
                    setPadding(dp(14), dp(10), dp(12), dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(8) }
                }
                val label = UiTheme.bodyText(
                    this,
                    "${Schedule.fmt(slot.first)} – ${Schedule.fmt(slot.second)}",
                    secondary = false,
                    sizeSp = 14.5f
                ).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                val editBtn = UiTheme.pillButton(this, "Edit", UiTheme.PillStyle.SECONDARY, compact = true) {
                    pickSlotTime(index)
                }.apply { isEnabled = editable }
                val delBtn = UiTheme.pillButton(this, "Remove", UiTheme.PillStyle.DANGER, compact = true) {
                    val updated = Schedule.windows(this, editingHolidaySchedule).toMutableList()
                    if (index in updated.indices) {
                        val rem = updated.removeAt(index)
                        Schedule.saveWindows(this, editingHolidaySchedule, updated)
                        EventLog.add(this, "Removed window ${Schedule.fmt(rem.first)}–${Schedule.fmt(rem.second)}")
                        LockInTileService.requestUpdate(this)
                        rebuildTimetableList()
                        refresh()
                    }
                }.apply { isEnabled = editable }

                row.addView(label)
                row.addView(editBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(8) })
                row.addView(delBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(8) })
                timetableList.addView(row)
            }
        }
        addSlotBtn.isEnabled = editable

        // Rebuild Extra Breaks list for the selected day type
        extraBreaksList.removeAllViews()
        val extras = Schedule.extraBreaks(this, editingHolidaySchedule)
        if (extras.isEmpty()) {
            extraBreaksList.addView(
                UiTheme.bodyText(this, "No extra breaks configured for this day type.", secondary = true, sizeSp = 13.5f).apply {
                    setPadding(0, dp(6), 0, dp(6))
                }
            )
        } else {
            for ((idx, eb) in extras.withIndex()) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = UiTheme.cardDrawable(this@MainActivity, bg = UiTheme.SURFACE_ALT, stroke = UiTheme.STROKE_SOFT, radiusDp = 16)
                    setPadding(dp(14), dp(10), dp(12), dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(8) }
                }
                val label = UiTheme.bodyText(
                    this,
                    "${Schedule.fmt(eb.windowStart)} – ${Schedule.fmt(eb.windowEnd)}\n${eb.durationMin} min break (1x/day)",
                    secondary = false,
                    sizeSp = 14f
                ).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                val delBtn = UiTheme.pillButton(this, "Remove", UiTheme.PillStyle.DANGER, compact = true) {
                    val updated = Schedule.extraBreaks(this, editingHolidaySchedule).toMutableList()
                    if (idx in updated.indices) {
                        val rem = updated.removeAt(idx)
                        Schedule.saveExtraBreaks(this, editingHolidaySchedule, updated)
                        EventLog.add(this, "Removed extra break (${rem.durationMin}m in ${Schedule.fmt(rem.windowStart)}–${Schedule.fmt(rem.windowEnd)})")
                        rebuildTimetableList()
                        refresh()
                    }
                }.apply { isEnabled = editable }

                row.addView(label)
                row.addView(delBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(8) })
                extraBreaksList.addView(row)
            }
        }
        addExtraBreakBtn.isEnabled = editable
    }

    private fun pickExtraBreak() {
        if (Prefs.inSession(this)) {
            Toast.makeText(this, "Extra breaks are locked during active study sessions.", Toast.LENGTH_SHORT).show()
            return
        }
        TimePickerDialog(this, { _, sh, sm ->
            val startMin = sh * 60 + sm
            val defaultEnd = minOf(23 * 60 + 55, startMin + 180)
            TimePickerDialog(this, { _, eh, em ->
                val endMin = eh * 60 + em
                if (endMin <= startMin) {
                    Toast.makeText(this, "Window end time must be after start time.", Toast.LENGTH_SHORT).show()
                    return@TimePickerDialog
                }
                showExtraBreakDurationPicker(startMin, endMin)
            }, defaultEnd / 60, defaultEnd % 60, false).apply {
                setTitle("Extra Break Window — End Time")
                show()
            }
        }, 10, 0, false).apply {
            setTitle("Extra Break Window — Start Time")
            show()
        }
    }

    private fun showExtraBreakDurationPicker(windowStart: Int, windowEnd: Int) {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val card = UiTheme.card(this, bg = UiTheme.SURFACE, stroke = UiTheme.STROKE).apply {
            setPadding(dp(22), dp(20), dp(22), dp(20))
        }
        card.addView(UiTheme.sectionTitle(this, "Break Duration"))
        card.addView(UiTheme.bodyText(
            this,
            "Window: ${Schedule.fmt(windowStart)} – ${Schedule.fmt(windowEnd)}\nChoose how long this one-time break should last.",
            secondary = true,
            sizeSp = 13.5f
        ))

        val customInput = UiTheme.styledInput(this, "Duration in minutes (e.g. 10)").apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText("10")
        }
        card.addView(customInput, UiTheme.fullWidthLp(this, topMarginDp = 12))

        fun saveBreak(mins: Int) {
            if (mins !in 1..180) {
                Toast.makeText(this, "Enter a duration between 1 and 180 minutes.", Toast.LENGTH_SHORT).show()
                return
            }
            val list = Schedule.extraBreaks(this, editingHolidaySchedule).toMutableList()
            list.add(Schedule.ExtraBreak(windowStart, windowEnd, mins))
            Schedule.saveExtraBreaks(this, editingHolidaySchedule, list)
            EventLog.add(this, "Added ${mins}m extra break (${Schedule.fmt(windowStart)}–${Schedule.fmt(windowEnd)})")
            dialog.dismiss()
            rebuildTimetableList()
            refresh()
        }

        val presets = listOf(5, 10, 15, 20, 30, 45)
        for (pair in presets.chunked(3)) {
            val btns = pair.map { mins ->
                UiTheme.pillButton(this, "${mins}m", UiTheme.PillStyle.SECONDARY, compact = true) {
                    customInput.setText(mins.toString())
                }
            }
            card.addView(UiTheme.buttonRow(this, btns[0], btns[1], btns[2], topMarginDp = 8))
        }

        val cancelBtn = UiTheme.pillButton(this, "Cancel", UiTheme.PillStyle.SECONDARY) { dialog.dismiss() }
        val saveBtn = UiTheme.pillButton(this, "Add Break", UiTheme.PillStyle.PRIMARY) {
            val mins = customInput.text.toString().trim().toIntOrNull() ?: 0
            saveBreak(mins)
        }
        card.addView(UiTheme.buttonRow(this, cancelBtn, saveBtn, topMarginDp = 16))

        val wrap = FrameLayout(this).apply {
            setPadding(dp(20), dp(20), dp(20), dp(20))
            addView(card)
        }
        dialog.setContentView(wrap)
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        dialog.show()
    }

    private fun pickSlotTime(editIndex: Int?) {
        if (Prefs.inSession(this)) {
            Toast.makeText(this, "Timetable is locked during study windows.", Toast.LENGTH_SHORT).show()
            return
        }
        val slots = Schedule.windows(this, editingHolidaySchedule).toMutableList()
        val existing = if (editIndex != null && editIndex in slots.indices) slots[editIndex] else (18 * 60 to 19 * 60)

        TimePickerDialog(this, { _, sh, sm ->
            val startMin = sh * 60 + sm
            val defaultEnd = if (existing.second > startMin) existing.second else minOf(23 * 60 + 55, startMin + 60)
            TimePickerDialog(this, { _, eh, em ->
                val endMin = eh * 60 + em
                if (endMin <= startMin) {
                    Toast.makeText(this, "End time must be after start time.", Toast.LENGTH_SHORT).show()
                    return@TimePickerDialog
                }
                if (editIndex != null && editIndex in slots.indices) {
                    slots[editIndex] = startMin to endMin
                    EventLog.add(this, "Edited window to ${Schedule.fmt(startMin)}–${Schedule.fmt(endMin)}")
                } else {
                    slots.add(startMin to endMin)
                    EventLog.add(this, "Added window ${Schedule.fmt(startMin)}–${Schedule.fmt(endMin)}")
                }
                Schedule.saveWindows(this, editingHolidaySchedule, slots)
                LockInTileService.requestUpdate(this)
                rebuildTimetableList()
                refresh()
            }, defaultEnd / 60, defaultEnd % 60, false).apply {
                setTitle("Select End Time")
                show()
            }
        }, existing.first / 60, existing.first % 60, false).apply {
            setTitle("Select Start Time")
            show()
        }
    }

    private fun perm(container: LinearLayout, label: String, ok: () -> Boolean, i: Intent) {
        val b = UiTheme.pillButton(this, label, UiTheme.PillStyle.SECONDARY, compact = true) {
            try {
                startActivity(i)
            } catch (_: Exception) {
                Toast.makeText(this, "Open this setting manually from Android Settings", Toast.LENGTH_LONG).show()
            }
        }.apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            textAlignment = TextView.TEXT_ALIGNMENT_VIEW_START
        }
        perms.add(PermItem(b, label, ok, i))
        container.addView(b, UiTheme.fullWidthLp(this, topMarginDp = 10))
    }

    private fun buildPermissionGateOverlay() {
        permGateOverlay = FrameLayout(this).apply {
            setBackgroundColor(UiTheme.BG)
            visibility = View.GONE
            isClickable = true
            isFocusable = true
        }

        val sv = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            isFillViewport = true
        }
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(32), dp(20), dp(32))
        }
        val card = UiTheme.card(this, bg = UiTheme.SURFACE, stroke = UiTheme.STROKE).apply {
            setPadding(dp(22), dp(24), dp(22), dp(22))
        }
        val eyebrow = UiTheme.bodyText(this, "LOCKIN  •  PERMISSIONS REQUIRED", secondary = true, sizeSp = 11.5f).apply {
            letterSpacing = 0.10f
            setTextColor(UiTheme.accent(this@MainActivity))
        }
        val title = TextView(this).apply {
            text = "Fix Missing Permissions"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 23f)
            setTextColor(UiTheme.TEXT_PRIMARY)
            tag = "bold"
            typeface = UiTheme.typeface(this@MainActivity, true)
            setPadding(0, dp(6), 0, dp(8))
        }
        val desc = UiTheme.bodyText(
            this,
            "One or more required permissions were turned off. Fix every item below to re-enter LockIn.",
            secondary = true,
            sizeSp = 13.5f
        ).apply {
            setPadding(0, 0, 0, dp(10))
        }
        permGateList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutTransition = null
        }
        val foot = UiTheme.bodyText(
            this,
            "LockIn unlocks automatically as soon as all permissions are restored.",
            secondary = true,
            sizeSp = 12f
        ).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, 0)
        }

        card.addView(eyebrow)
        card.addView(title)
        card.addView(desc)
        card.addView(permGateList)
        card.addView(foot)
        wrap.addView(card)
        sv.addView(wrap)
        permGateOverlay.addView(
            sv,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        outerFrame.addView(
            permGateOverlay,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
    }

    private fun updatePermissionGate(active: Boolean, missingItems: List<PermItem>) {
        if (!::permGateOverlay.isInitialized) return
        if (!active) {
            if (permGateOverlay.visibility != View.GONE) {
                permGateOverlay.visibility = View.GONE
                lastPermGateSig = ""
            }
            return
        }

        permGateOverlay.visibility = View.VISIBLE
        val sig = missingItems.joinToString("|") { it.label }
        if (sig == lastPermGateSig) return
        lastPermGateSig = sig

        permGateList.removeAllViews()
        for (item in missingItems) {
            val btn = UiTheme.pillButton(
                this,
                "FIX  •  ${item.label}",
                UiTheme.PillStyle.DANGER,
                compact = true
            ) {
                try {
                    startActivity(item.intent)
                } catch (_: Exception) {
                    Toast.makeText(this, "Open this setting manually from Android Settings", Toast.LENGTH_LONG).show()
                }
            }.apply {
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                textAlignment = TextView.TEXT_ALIGNMENT_VIEW_START
            }
            permGateList.addView(btn, UiTheme.fullWidthLp(this, topMarginDp = 10))
            if (item.label.startsWith("Accessibility")) {
                permGateList.addView(buildA11yRestrictedHintBox(), UiTheme.fullWidthLp(this, topMarginDp = 8))
            }
        }
    }

    private fun updateAppFilterButtons() {
        UiTheme.stylePill(this, filterAllBtn, if (currentAppFilter == AppFilter.ALL) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY)
        UiTheme.stylePill(this, filterBlockedBtn, if (currentAppFilter == AppFilter.BLOCKED) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY)
        UiTheme.stylePill(this, filterUnblockedBtn, if (currentAppFilter == AppFilter.UNBLOCKED) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY)
    }

    private fun updateAllowFilterButtons() {
        UiTheme.stylePill(this, allowFilterAllBtn, if (currentAllowFilter == AllowFilter.ALL) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY)
        UiTheme.stylePill(this, allowFilterAllowedBtn, if (currentAllowFilter == AllowFilter.ALLOWED) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY)
        UiTheme.stylePill(this, allowFilterBlockedBtn, if (currentAllowFilter == AllowFilter.BLOCKED) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY)
    }

    private fun updateAllowlistUiVisibility() {
        val on = Prefs.allowlistModeEnabled(this)
        allowlistModeBtn.text = if (on) "Allowlist Mode: ON" else "Allowlist Mode: OFF"
        UiTheme.stylePill(this, allowlistModeBtn, if (on) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY)
        blockedAppsSection.visibility = if (on) View.GONE else View.VISIBLE
        allowlistSection.visibility = if (on) View.VISIBLE else View.GONE
    }

    private fun renderAllowlistApps() {
        val query = allowSearchEdit.text.toString().trim().lowercase()
        val allowSet = Prefs.allowlistApps(this)
        val graceSet = Prefs.graceApps(this)
        val canEdit = !Prefs.inSession(this)

        allowlistContainer.removeAllViews()
        allowBoxes.clear()

        val filtered = allInstalledApps.filter { (pkg, name) ->
            val matchesQuery = query.isEmpty() || name.lowercase().contains(query)
            val isAllowed = pkg in allowSet
            val matchesFilter = when (currentAllowFilter) {
                AllowFilter.ALL -> true
                AllowFilter.ALLOWED -> isAllowed
                AllowFilter.BLOCKED -> !isAllowed
            }
            matchesQuery && matchesFilter
        }

        if (filtered.isEmpty()) {
            allowlistContainer.addView(
                UiTheme.bodyText(this, "No matching apps.", secondary = true, sizeSp = 14f).apply {
                    setPadding(dp(4), dp(8), dp(4), dp(8))
                }
            )
            return
        }

        for ((pkg, name) in filtered) {
            val isAllowed = pkg in allowSet
            val isGrace = pkg in graceSet

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(2), 0, dp(2))
            }

            val cb = UiTheme.styledCheckBox(this, name, isAllowed).apply {
                isEnabled = canEdit
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            cb.setOnCheckedChangeListener { _, on ->
                val s = Prefs.allowlistApps(this)
                if (on) s.add(pkg) else s.remove(pkg)
                Prefs.setAllowlistApps(this, s)
                renderAllowlistApps()
            }
            allowBoxes.add(cb)
            row.addView(cb)

            if (!isAllowed) {
                val graceBtn = UiTheme.pillButton(
                    this,
                    if (isGrace) "10m Grace: ON" else "10m Grace: OFF",
                    if (isGrace) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY,
                    compact = true
                ) {
                    if (Prefs.inSession(this)) {
                        Toast.makeText(this, "Editable during break times only.", Toast.LENGTH_SHORT).show()
                        return@pillButton
                    }
                    val nextGrace = Prefs.graceApps(this)
                    if (isGrace) nextGrace.remove(pkg) else nextGrace.add(pkg)
                    Prefs.setGraceApps(this, nextGrace)
                    EventLog.add(this, if (!isGrace) "Enabled 10m grace exception for $name" else "Disabled 10m grace exception for $name")
                    renderAllowlistApps()
                }.apply {
                    isEnabled = canEdit
                }
                row.addView(
                    graceBtn,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { leftMargin = dp(8) }
                )
            }

            allowlistContainer.addView(row)
        }
    }

    private fun renderConsistencyStrip() {
        val days = Discipline.last7DaysScores(this)
        val streak = Prefs.cleanStreakDays(this)
        val todayStat = Discipline.todayStats(this)
        val todayScore = if (todayStat.hasActivity()) todayStat.score() else null
        val sig = days.joinToString(",") { "${it.first}:${it.second ?: -1}" } + "|$streak|${todayScore ?: -1}"
        if (sig == lastConsistencySig) return
        lastConsistencySig = sig

        consistencyRow.removeAllViews()
        val dotSz = dp(9)
        for ((letter, score) in days) {
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { rightMargin = dp(10) }
            }
            val dot = View(this).apply {
                background = GradientDrawable().apply {
                    this.shape = GradientDrawable.OVAL
                    setColor(Discipline.scoreColor(score))
                    if (score == null) {
                        setStroke(dp(1), UiTheme.STROKE)
                    }
                }
                layoutParams = LinearLayout.LayoutParams(dotSz, dotSz)
            }
            val lbl = TextView(this).apply {
                text = letter
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                setTextColor(UiTheme.TEXT_SECONDARY)
                typeface = UiTheme.typeface(this@MainActivity, false)
                gravity = Gravity.CENTER
                setPadding(0, dp(3), 0, 0)
            }
            col.addView(dot)
            col.addView(lbl)
            consistencyRow.addView(col)
        }

        val spacer = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        }
        consistencyRow.addView(spacer)

        val streakTv = TextView(this).apply {
            text = when {
                todayScore != null -> "$todayScore/100 today"
                streak > 0 -> "${streak}d streak"
                else -> "7-day discipline"
            }
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(if (todayScore != null) Discipline.scoreColor(todayScore) else UiTheme.TEXT_SECONDARY)
            tag = if (todayScore != null || streak > 0) "bold" else ""
            typeface = UiTheme.typeface(this@MainActivity, todayScore != null || streak > 0)
        }
        consistencyRow.addView(streakTv)
    }

    private fun renderFilteredApps() {
        val query = appSearchEdit.text.toString().trim().lowercase()
        val blockedSet = Prefs.blocked(this)
        val graceSet = Prefs.graceApps(this)
        val canEdit = !Prefs.inSession(this)
        lastAppsEditable = canEdit

        appsListContainer.removeAllViews()
        boxes.clear()

        val filtered = allInstalledApps.filter { (pkg, name) ->
            val matchesQuery = query.isEmpty() || name.lowercase().contains(query)
            val isBlocked = pkg in blockedSet
            val matchesFilter = when (currentAppFilter) {
                AppFilter.ALL -> true
                AppFilter.BLOCKED -> isBlocked
                AppFilter.UNBLOCKED -> !isBlocked
            }
            matchesQuery && matchesFilter
        }

        if (filtered.isEmpty()) {
            appsListContainer.addView(
                UiTheme.bodyText(this, "No matching apps.", secondary = true, sizeSp = 14f).apply {
                    setPadding(dp(4), dp(8), dp(4), dp(8))
                }
            )
            return
        }

        for ((pkg, name) in filtered) {
            val isBlocked = pkg in blockedSet
            val isGrace = pkg in graceSet

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(2), 0, dp(2))
            }

            val cb = UiTheme.styledCheckBox(this, name, isBlocked).apply {
                isEnabled = canEdit
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            cb.setOnCheckedChangeListener { _, on ->
                val s = Prefs.blocked(this)
                if (on) s.add(pkg) else s.remove(pkg)
                Prefs.setBlocked(this, s)
                renderFilteredApps()
            }
            boxes.add(cb)
            row.addView(cb)

            if (isBlocked) {
                val graceBtn = UiTheme.pillButton(
                    this,
                    if (isGrace) "10m Grace: ON" else "10m Grace: OFF",
                    if (isGrace) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY,
                    compact = true
                ) {
                    if (Prefs.inSession(this)) {
                        Toast.makeText(this, "Editable during break times only.", Toast.LENGTH_SHORT).show()
                        return@pillButton
                    }
                    val nextGrace = Prefs.graceApps(this)
                    if (isGrace) nextGrace.remove(pkg) else nextGrace.add(pkg)
                    Prefs.setGraceApps(this, nextGrace)
                    EventLog.add(this, if (!isGrace) "Enabled 10m grace exception for $name" else "Disabled 10m grace exception for $name")
                    renderFilteredApps()
                }.apply {
                    isEnabled = canEdit
                }
                row.addView(
                    graceBtn,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { leftMargin = dp(8) }
                )
            }

            appsListContainer.addView(row)
        }
    }

    private fun editApproved() {
        val sel = Prefs.approved(this)
        val checked = BooleanArray(allInstalledApps.size) { allInstalledApps[it].first in sel }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Approved Study Apps")
            .setMultiChoiceItems(allInstalledApps.map { it.second }.toTypedArray(), checked) { _, i, on -> checked[i] = on }
            .setPositiveButton("Save") { _, _ ->
                Prefs.setApproved(this, allInstalledApps.indices.filter { checked[it] }.map { allInstalledApps[it].first }.toSet())
                updateRedirectButtons()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun refresh() {
        NotificationBatcher.tickTransition(this)
        val vacation = Prefs.isVacationActive(this)
        val hol = Prefs.isHoliday(this)
        val cur = if (vacation) null else Schedule.current(this, hol)
        val n = Schedule.minutesNow(this)
        val bypassActive = Prefs.isBypassActive(this)
        val bypassLeft = Prefs.bypassesRemainingThisWeek(this)
        val extraBreakActive = Prefs.isExtraBreakActive(this)
        val quickBreakActive = Prefs.isQuickBreakActive(this)
        val graceActive = Prefs.isGraceActive(this) && Prefs.graceApps(this).isNotEmpty()
        val instantActive = Prefs.isInstantSessionActive(this)
        val earlySessionActive = Prefs.isEarlySessionActive(this)
        val inActiveFocus = Prefs.inSession(this)

        // All break times (normal break, Vacation, Emergency Bypass, Extra Break, Quick 2-Min Break) lift all restrictions
        val editableNow = !inActiveFocus

        // Grey out Instant Focus if already on normal focus mode OR instant focus
        startInstantBtn.isEnabled = !instantActive && !inActiveFocus
        cancelInstantBtn.isEnabled = instantActive
        restoreBackupBtn.isEnabled = editableNow
        extendedBypassBtn.isEnabled = editableNow
        graceTimerBtn.isEnabled = editableNow
        autoRedirectBtn.isEnabled = editableNow
        defaultStudyAppBtn.isEnabled = editableNow
        batchNotifBtn.isEnabled = editableNow
        approvedBtn.isEnabled = editableNow
        allowlistModeBtn.isEnabled = editableNow

        when {
            quickBreakActive -> {
                statusBadge.text = "Quick Break Active"
                statusBadge.setTextColor(UiTheme.STATUS_WARN)
                statusDetail.text = "All restrictions paused for ${Prefs.quickBreakRemainingLabel(this)}.\n" +
                    "Distractions blocked today: ${Prefs.blocksToday(this)}"
                bypassBtn.visibility = View.GONE
                relockBtn.visibility = View.GONE
                endExtraBreakBtn.visibility = View.GONE
                endQuickBreakBtn.visibility = View.VISIBLE
                lockGraceNowBtn.visibility = View.GONE
                endNormalBreakBtn.visibility = View.GONE
            }
            instantActive -> {
                statusBadge.text = "Instant Focus Active"
                statusBadge.setTextColor(UiTheme.accent(this))
                statusDetail.text = "${Prefs.instantRemainingMinutes(this)}m remaining  •  Tap Cancel Instant anytime to end.\n" +
                    "Distractions blocked today: ${Prefs.blocksToday(this)}"
                bypassBtn.visibility = View.GONE
                relockBtn.visibility = View.GONE
                endExtraBreakBtn.visibility = View.GONE
                endQuickBreakBtn.visibility = View.GONE
                lockGraceNowBtn.visibility = View.GONE
                endNormalBreakBtn.visibility = View.GONE
            }
            vacation -> {
                statusBadge.text = "Vacation Mode"
                statusBadge.setTextColor(UiTheme.accent(this))
                statusDetail.text = "All restrictions paused until ${Prefs.fmtYmd(Prefs.vacationEnd(this))}.\nEnjoy your time off."
                bypassBtn.visibility = View.GONE
                relockBtn.visibility = View.GONE
                endExtraBreakBtn.visibility = View.GONE
                endQuickBreakBtn.visibility = View.GONE
                lockGraceNowBtn.visibility = View.GONE
                endNormalBreakBtn.visibility = View.GONE
            }
            bypassActive -> {
                statusBadge.text = "Emergency Bypass Active"
                statusBadge.setTextColor(UiTheme.STATUS_WARN)
                statusDetail.text = "All restrictions removed for ${Prefs.bypassRemainingLabel(this)}.\n" +
                    "Tap Re-lock Now when finished.\n" +
                    "Distractions blocked today: ${Prefs.blocksToday(this)}"
                bypassBtn.visibility = View.GONE
                relockBtn.visibility = View.VISIBLE
                endExtraBreakBtn.visibility = View.GONE
                endQuickBreakBtn.visibility = View.GONE
                lockGraceNowBtn.visibility = View.GONE
                endNormalBreakBtn.visibility = View.GONE
            }
            extraBreakActive -> {
                statusBadge.text = "Extra Break Active"
                statusBadge.setTextColor(UiTheme.accent(this))
                statusDetail.text = "All restrictions paused for ${Prefs.extraBreakRemainingMinutes(this)}m.\n" +
                    "Distractions blocked today: ${Prefs.blocksToday(this)}"
                bypassBtn.visibility = View.GONE
                relockBtn.visibility = View.GONE
                endExtraBreakBtn.visibility = View.VISIBLE
                endQuickBreakBtn.visibility = View.GONE
                lockGraceNowBtn.visibility = View.GONE
                endNormalBreakBtn.visibility = View.GONE
            }
            earlySessionActive && cur == null -> {
                val targetEnd = Prefs.earlySessionTargetMin(this)
                val left = maxOf(0, targetEnd - n)
                statusBadge.text = "Focus Active (Started Early)"
                statusBadge.setTextColor(UiTheme.accent(this))
                statusDetail.text = "Locked until ${Schedule.fmt(targetEnd)} (${left / 60}h ${left % 60}m left)\n" +
                    "Apps, websites, timetable, vacation, and day mode are locked.\n" +
                    "Distractions blocked today: ${Prefs.blocksToday(this)}"
                bypassBtn.visibility = View.VISIBLE
                bypassBtn.text = "Emergency Bypass ($bypassLeft/${Prefs.MAX_WEEKLY_BYPASSES} left this week)"
                bypassBtn.isEnabled = bypassLeft > 0
                relockBtn.visibility = View.GONE
                endExtraBreakBtn.visibility = View.GONE
                endQuickBreakBtn.visibility = View.GONE
                lockGraceNowBtn.visibility = View.GONE
                endNormalBreakBtn.visibility = View.GONE
            }
            cur != null -> {
                val left = maxOf(0, cur.second - n)
                val graceLine = if (graceActive) "\nException apps grace timer: ${Prefs.graceRemainingLabel(this)} left" else ""
                statusBadge.text = "Focus Active"
                statusBadge.setTextColor(UiTheme.accent(this))
                statusDetail.text = "Until ${Schedule.fmt(cur.second)} (${left / 60}h ${left % 60}m left)\n" +
                    "Apps, websites, timetable, vacation, and day mode are locked.\n" +
                    "Distractions blocked today: ${Prefs.blocksToday(this)}$graceLine"
                bypassBtn.visibility = View.VISIBLE
                bypassBtn.text = "Emergency Bypass ($bypassLeft/${Prefs.MAX_WEEKLY_BYPASSES} left this week)"
                bypassBtn.isEnabled = bypassLeft > 0
                relockBtn.visibility = View.GONE
                endExtraBreakBtn.visibility = View.GONE
                endQuickBreakBtn.visibility = View.GONE
                lockGraceNowBtn.visibility = if (graceActive) View.VISIBLE else View.GONE
                endNormalBreakBtn.visibility = View.GONE
            }
            else -> {
                val nx = Schedule.next(this, hol)
                statusBadge.text = "Break Time"
                statusBadge.setTextColor(UiTheme.accent(this))
                statusDetail.text = (if (nx != null) "Next session at ${Schedule.fmt(nx.first)}" else "No more sessions today") +
                    "\nDistractions blocked today: ${Prefs.blocksToday(this)}"
                bypassBtn.visibility = View.GONE
                relockBtn.visibility = View.GONE
                endExtraBreakBtn.visibility = View.GONE
                endQuickBreakBtn.visibility = View.GONE
                lockGraceNowBtn.visibility = View.GONE
                if (nx != null) {
                    val gapMin = maxOf(0, nx.first - n)
                    endNormalBreakBtn.visibility = if (gapMin > 0) View.VISIBLE else View.GONE
                    endNormalBreakBtn.text = "End Break Early  •  Start ${Schedule.fmt(nx.first)} Session Now"
                } else {
                    endNormalBreakBtn.visibility = View.GONE
                }
            }
        }

        // Settings -> Quick 2-Minute Break status
        quickBreakStatusText.text = when {
            quickBreakActive -> "Quick break active — ${Prefs.quickBreakRemainingLabel(this)} remaining."
            !inActiveFocus -> "1 quick 2-minute break per hour, available during active focus sessions."
            Prefs.canUseQuickBreak(this) -> "1 quick 2-minute break available this hour. Requires answering 2 confirmation questions."
            else -> "Hourly quick break used. Available again in ${Prefs.quickBreakCooldownMinutes(this)}m."
        }
        quickBreakBtn.isEnabled = inActiveFocus && Prefs.canUseQuickBreak(this)

        // Available one-time Extra Breaks whose window includes right now
        val availableExtras = if (!vacation && !bypassActive && !extraBreakActive && !quickBreakActive && !instantActive) {
            Schedule.activeWindowExtraBreaks(this, hol).filter { !Prefs.isExtraBreakUsedToday(this, it.key()) }
        } else {
            emptyList()
        }
        val sig = availableExtras.joinToString("|") { it.key() }
        if (sig != lastExtraBreakSig) {
            lastExtraBreakSig = sig
            extraBreakActionsBox.removeAllViews()
            if (availableExtras.isEmpty()) {
                extraBreakActionsBox.visibility = View.GONE
            } else {
                extraBreakActionsBox.visibility = View.VISIBLE
                for (eb in availableExtras) {
                    val btn = UiTheme.pillButton(
                        this,
                        "Take ${eb.durationMin}m Extra Break (${Schedule.fmt(eb.windowStart)}–${Schedule.fmt(eb.windowEnd)})",
                        UiTheme.PillStyle.PRIMARY,
                        compact = true
                    ) {
                        if (Prefs.activateExtraBreak(this, eb)) {
                            NotificationBatcher.tickTransition(this)
                            EventLog.add(this, "Started ${eb.durationMin}m extra break")
                            LockInTileService.requestUpdate(this)
                            Toast.makeText(this, "Extra break started for ${eb.durationMin} minutes.", Toast.LENGTH_SHORT).show()
                            refresh()
                        }
                    }
                    extraBreakActionsBox.addView(btn, UiTheme.fullWidthLp(this, topMarginDp = 8))
                }
            }
        }

        val strong = FocusAccessibilityService.connected
        val basic = usageOk() && overlayOk() && GuardService.running
        val clockNote = if (TimeGuard.isClockTampered(this)) "  •  Verified time active" else ""
        protectionText.text = when {
            strong && notifOk() -> "Protection: Strong (Accessibility active)$clockNote"
            strong -> "Protection: Strong (turn on Notifications in Settings)$clockNote"
            basic -> "Protection: Basic backup (enable Accessibility in Settings)$clockNote"
            else -> "Protection: Not ready — open Settings to enable Accessibility"
        }

        dayText.text = "Today: " + when {
            vacation -> "Vacation (blocking paused)"
            !Prefs.isAnswered(this) -> "Not set yet (using School Day)"
            hol -> "Holiday"
            else -> "School Day"
        }
        val dayLocked = vacation || Prefs.isAnswered(this) || inActiveFocus
        btnHoliday.isEnabled = !dayLocked
        btnSchool.isEnabled = !dayLocked
        UiTheme.stylePill(this, btnHoliday, if (Prefs.isAnswered(this) && hol) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY)
        UiTheme.stylePill(this, btnSchool, if (Prefs.isAnswered(this) && !hol) UiTheme.PillStyle.PRIMARY else UiTheme.PillStyle.SECONDARY)

        // Home Stats + Compact 7-Day Consistency Strip + Recent Event Log Preview
        renderConsistencyStrip()
        homeStatsText.text = Discipline.summary(this)
        val recent = EventLog.list(this).take(5)
        homeLogPreview.text = if (recent.isEmpty()) "No events logged yet." else recent.joinToString("\n")

        // Hide held count during focus; only show delivered count at break
        val delivCnt = NotificationBatcher.deliveredList(this).size
        navDigestBtn.text = if (!inActiveFocus && delivCnt > 0) {
            "Digest ($delivCnt)"
        } else {
            "Digest"
        }

        if (currentPage == Page.CALENDAR) {
            renderCalendarPage()
        }

        // Vacation page state
        val vs = Prefs.vacationStart(this)
        val ve = Prefs.vacationEnd(this)
        vacationStatusText.text = when {
            vacation -> "Active: ${Prefs.fmtYmd(vs)} – ${Prefs.fmtYmd(ve)} (nothing blocked)"
            Prefs.hasUpcomingOrActiveVacation(this) -> "Scheduled: ${Prefs.fmtYmd(vs)} – ${Prefs.fmtYmd(ve)}"
            else -> "No vacation scheduled"
        }
        vacationLockNote.text = if (editableNow) {
            "Break time — you can set or clear vacation dates."
        } else {
            "Locked during study hours — editable during break times."
        }
        btnSetVacation.isEnabled = editableNow
        btnClearVacation.isEnabled = editableNow && Prefs.hasUpcomingOrActiveVacation(this)

        timetableLockNote.text = if (editableNow) {
            "Break time — you can add, edit, or remove study windows and extra breaks."
        } else {
            "Locked during study hours — editable during break times."
        }
        appsLockNote.text = if (editableNow) {
            if (Prefs.allowlistModeEnabled(this)) {
                "Break time — Allowlist Mode is ON. Only checked apps can open during study."
            } else {
                "Break time — check apps to block, or turn on Allowlist Mode below."
            }
        } else {
            "Locked during study hours — editable during break times."
        }
        websiteLockNote.text = if (editableNow) {
            "Break time — blocking a domain or subdomain blocks all subdomains under it across all browsers & Chrome WebViews. Toggle Always: ON to block even during breaks."
        } else {
            "Locked during study hours — editable during break times."
        }
        if (lastScheduleEditable != editableNow) {
            rebuildTimetableList()
        }
        if (lastWebsitesEditable != editableNow) {
            renderBlockedWebsites()
        }
        if (lastAppsEditable != editableNow) {
            renderFilteredApps()
            renderAllowlistApps()
        }
        for (cb in boxes) cb.isEnabled = editableNow
        for (cb in allowBoxes) cb.isEnabled = editableNow

        // Auto-hide Permissions card once all permissions are granted & satisfied;
        // once all permissions have been completed once, lock the app behind the Permission Gate if any are later revoked.
        var allPermsOk = true
        val missingPerms = ArrayList<PermItem>()
        for (item in perms) {
            val isOk = item.ok()
            if (!isOk) {
                allPermsOk = false
                missingPerms.add(item)
            }
            item.settingsBtn.text = (if (isOk) "OK  •  " else "FIX  •  ") + item.label
        }
        permCard.visibility = if (allPermsOk) View.GONE else View.VISIBLE
        if (::permA11yHintBox.isInitialized) {
            permA11yHintBox.visibility = if (accessOk()) View.GONE else View.VISIBLE
        }
        if (currentPage == Page.TIMERS) renderTimersPage()

        if (allPermsOk && !Prefs.permissionsEverCompleted(this)) {
            Prefs.setPermissionsEverCompleted(this, true)
            EventLog.add(this, "All required permissions granted — permission lock armed")
        }
        val gateActive = Prefs.permissionsEverCompleted(this) && !allPermsOk
        updatePermissionGate(gateActive, missingPerms)
    }

    private fun updateCheckButtonUi() {
        if (!::checkUpdatesBtn.isInitialized) return
        val avail = AppUpdater.latestAvailable
        if (avail != null) {
            checkUpdatesBtn.text = "Update (${avail.tagName})"
            UiTheme.stylePill(this, checkUpdatesBtn, UiTheme.PillStyle.PRIMARY)
        } else {
            checkUpdatesBtn.text = "Check for Updates"
            UiTheme.stylePill(this, checkUpdatesBtn, UiTheme.PillStyle.SECONDARY)
        }
    }

    override fun onResume() {
        super.onResume()
        TimeGuard.syncAsync(this)
        GuardService.start(this)
        LockInTileService.requestUpdate(this)
        LockInWidgets.updateAll(this)
        AppUpdater.resumePendingInstallIfReady(this)
        updateCheckButtonUi()
        AppUpdater.checkForUpdate(this, manual = false) { update, _ ->
            updateCheckButtonUi()
            val gateOpen = ::permGateOverlay.isInitialized && permGateOverlay.visibility == View.VISIBLE
            if (update != null && !gateOpen && AppUpdater.shouldAutoPrompt(update)) {
                AppUpdater.showUpdateDialog(this, update) {
                    updateCheckButtonUi()
                }
            }
        }
        h.post(tick)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent?.getBooleanExtra("trigger_update_download", false) == true) {
            setIntent(intent)
            handleUpdateDownloadIntent(intent)
        }
    }

    private fun handleUpdateDownloadIntent(i: Intent) {
        i.removeExtra("trigger_update_download")
        Notifier.cancelUpdateAvailable(this)
        val cached = AppUpdater.latestAvailable
        if (cached != null) {
            AppUpdater.startDownloadAndInstall(this, cached)
            return
        }
        AppUpdater.checkForUpdate(this, manual = true) { update, err ->
            updateCheckButtonUi()
            when {
                update != null -> AppUpdater.startDownloadAndInstall(this, update)
                err != null -> Toast.makeText(this, err, Toast.LENGTH_SHORT).show()
                else -> Toast.makeText(this, "LockIn is already up to date.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onPause() {
        h.removeCallbacks(tick)
        super.onPause()
    }
}
