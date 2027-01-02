package com.lockin.app

/**
 * Built-in release history for LockIn (newest first).
 * Shown inside Settings -> Changelog and automatically updated with each release.
 */
object Changelog {
    data class Release(
        val version: String,
        val headline: String,
        val notes: List<String>
    )

    const val LATEST_VERSION = "v1.6.2.2"

    val releases = listOf(
        Release(
            version = "v1.6.2.2",
            headline = "Fixed Stuck Score Tracking & General Bug Fixes",
            notes = listOf(
                "Fixed foreground app tracking getting stuck on empty/overlay windows after service reconnects, popups, or tablet split-screen by syncing the live visible app on every 1.5s accessibility sweep and content event.",
                "Fixed early-started sessions continuing to track foreground apps during Quick Breaks or Emergency Bypasses.",
                "Synchronized pending study/distraction minute counters across background and UI threads, and reset the Extra Break banner cache when leaving Focus Mode."
            )
        ),
        Release(
            version = "v1.6.2.1",
            headline = "Build Fix for Changelog Quote Escaping",
            notes = listOf(
                "Fixed an unescaped quote in Changelog.kt that caused Kotlin compilation to fail in v1.6.2."
            )
        ),
        Release(
            version = "v1.6.2",
            headline = "Distraction-Free Single-Screen Focus Mode",
            notes = listOf(
                "During active study sessions, LockIn now locks to one ultra-clean screen showing only the LockIn header, Focus Active status & end time, Emergency Bypass and 2-Minute Quick Break buttons, and a minimal Today's Stats card (7-day strip, points today, and score curve).",
                "Settings, Controls, Event Log, and all other pages are completely hidden and inaccessible while a study session is active, automatically returning to the full interface during break times.",
                "Moved the 2-Minute Quick Break button directly onto the active focus screen and removed Quick Break from Settings."
            )
        ),
        Release(
            version = "v1.6.1.2",
            headline = "Penalty for Incorrect Bypass & Quick-Break Answers",
            notes = listOf(
                "Answering any confirmation question incorrectly during an Emergency Bypass (30m/12h) or Quick 2-Minute Break now deducts -7 discipline points and logs the deduction.",
                "Explicitly tapping \"Stay Locked In\" remains completely penalty-free."
            )
        ),
        Release(
            version = "v1.6.1.1",
            headline = "Tighter Distraction Point-Loss Ramp",
            notes = listOf(
                "Tightened the unapproved distracting-app penalty ramp so loss velocity increases sooner and steeper over the day: 0–10m (0.50 pts/min), 10–25m (0.60), 25–35m (0.70), 35–50m (0.80), and 50m+ (0.90 pts/min, uncapped)."
            )
        ),
        Release(
            version = "v1.6.1",
            headline = "Very Slowly Accelerating Distraction Point Loss",
            notes = listOf(
                "Unapproved distracting-app point loss now speeds up very slowly over the day (0.50 pts/min for 0–20m, 0.55 for 20–50m, 0.60 for 50–80m, 0.65 for 80–120m, and 0.70 pts/min beyond — still uncapped).",
                "Short slips feel unchanged at -1 pt per 2 min, while extended distraction gradually costs points slightly faster."
            )
        ),
        Release(
            version = "v1.6",
            headline = "Nested List Settings & Interactive Chat-Bubble Tutorial",
            notes = listOf(
                "Redesigned Settings into a clean, minimal nested list view: main Settings shows category rows (Appearance, Focus & Blocking, Notifications & Timers, Quick Break, Backup & Restore, Permissions, and Miscellaneous) with Check for Updates and Changelog at the bottom.",
                "Tapping any Settings category opens a dedicated nested sub-page with clean list rows instead of button grids.",
                "Added a minimal, human-written chat-bubble walkthrough on first launch (with an upfront Show me around / Skip prompt) that steps through LockIn's screens and settings, plus a View Tutorial option inside Miscellaneous."
            )
        ),
        Release(
            version = "v1.5.7.3",
            headline = "Gradually Slowing Study Point Gain Over the Day",
            notes = listOf(
                "Approved study-app point gain now slows gently as you earn more points in a day (5m/pt for pts 1–10, 6m/pt for 11–20, 8m/pt for 21–30, 10m/pt for 31–40, and 12m/pt beyond — still uncapped).",
                "Clean days still reach 100 normally in ~1h 50m of focused study, while recovering from point losses takes progressively more study time."
            )
        ),
        Release(
            version = "v1.5.7.2",
            headline = "Uncapped Asymmetric Study & Distraction Scoring",
            notes = listOf(
                "Removed the daily caps on both approved study-app gains and unapproved-app deductions (final Discipline Score still stays within 0–100).",
                "Rebalanced rates so focused study builds steadily at +1 pt per 5 minutes while unapproved distracting apps deduct noticeably faster at -1 pt per 2 minutes."
            )
        ),
        Release(
            version = "v1.5.7.1",
            headline = "Stricter Unapproved App Penalty Cap",
            notes = listOf(
                "Doubled the daily Discipline Score deduction cap for unapproved app time during active focus sessions from -15 to -30 pts/day (same -1 pt per 3 min rate, up to 90 minutes)."
            )
        ),
        Release(
            version = "v1.5.7",
            headline = "App-Wide Hue Shift Synchronization Fix",
            notes = listOf(
                "Replaced the manual button list with automatic tree-wide accent syncing (UiTheme.applyAccentTree) so every primary button, toggle pill, checkbox, accent label, and score curve across all pages stays 100% uniform during Hue Shift.",
                "Synced Hue Shift immediately on app resume (no stale colors when reopening LockIn) and updated home widgets and notifications to use the live shifted accent color."
            )
        ),
        Release(
            version = "v1.5.6.6",
            headline = "Anti-Exploit Instant Focus Boost & Shared Extra-Effort Cap",
            notes = listOf(
                "Instant Focus outside scheduled sessions now grants extra-study credit (+1 pt per 6 min, max +8 pts/day) only while actively using an approved study app with the screen on (zero AFK farming).",
                "Combined saved breaks (End Break Early at +1 pt per 4 min, 30m max/gap) and Instant Focus extra study into a single shared +15 pts/day extra-effort cap so both stay balanced without stacking."
            )
        ),
        Release(
            version = "v1.5.6.5",
            headline = "Extra Points for Instant Focus Study Outside Scheduled Sessions",
            notes = listOf(
                "Counted active Instant Focus time spent outside scheduled study sessions toward your Discipline Score (+1 pt per 5 min, capped at +15 pts/day) and displayed it in Today's Stats.",
                "Included extra Instant Focus sessions on the Home study-session-only score curve (and pruned old daily interval data automatically)."
            )
        ),
        Release(
            version = "v1.5.6.4",
            headline = "Slightly Relaxed Study & Break-Skip Score Caps",
            notes = listOf(
                "Raised the daily approved study-app bonus cap slightly from +20 to +26 pts (same +1 pt per 4 min rate).",
                "Raised the daily saved-break points cap slightly from +12 to +15 pts while keeping the 30-minute maximum per break unchanged."
            )
        ),
        Release(
            version = "v1.5.6.3",
            headline = "Cleaner Study-Session-Only Score Graph",
            notes = listOf(
                "Updated the Home Discipline Score curve to plot only active study-session time: starts with today's first study session, pauses during breaks, and resumes seamlessly on the next session.",
                "Removed overlapping intermediate dots and merged sub-2.5dp segments so the curve renders as a clean, uniform, smooth line with a single live end dot."
            )
        ),
        Release(
            version = "v1.5.6.2",
            headline = "Full-Day Midnight-to-Now Minute-Precise Score Curve",
            notes = listOf(
                "Anchored the Home Discipline Score graph at 12:00 AM (base score 80) on the left and the live current time on the right so the full day's trajectory stays in proportion as time passes.",
                "Added minute-wise hold points before each score change so steady periods stay flat and point gains/drops curve smoothly at their exact minute instead of stretching into a straight slope."
            )
        ),
        Release(
            version = "v1.5.6.1",
            headline = "Automatic Daily Graph Cleanup",
            notes = listOf(
                "Automatically removes previous days' score-curve graph data once a new day begins so old timeline points never accumulate in storage (your 12-month daily score history is unaffected)."
            )
        ),
        Release(
            version = "v1.5.6",
            headline = "Daily Score Curve, Score Change Logs & Quieter Early Starts",
            notes = listOf(
                "Suppressed the duplicate \"Study Session Started\" notification (and 5-minute warning) when you already started that session early.",
                "Added a minimal, theme-matched daily Discipline Score smooth curve right on the Home screen tracking every score change throughout the day.",
                "Event Log now records every Discipline Score increase and decrease along with its reason."
            )
        ),
        Release(
            version = "v1.5.5",
            headline = "On-Demand Bypass Length Picker & Scaled Penalties",
            notes = listOf(
                "Removed the predefined 30m/12h bypass toggle from Settings; Emergency Bypass now asks whether you want 30 minutes or 12 hours when you start a bypass.",
                "Scaled Discipline Score deductions to the chosen bypass length (-18 pts for 30 minutes, -45 pts for 12 hours) with proportional early re-lock recovery (up to +6 pts or +15 pts)."
            )
        ),
        Release(
            version = "v1.5.4.2",
            headline = "Accurate Time-Based Break Skip Scoring",
            notes = listOf(
                "Tracked saved break time to the exact second across normal breaks, extra breaks, and exception grace timers so partial minutes accumulate instead of dropping to zero.",
                "Used half-up rounding for break-skip points and quick-break/bypass early-end recovery while keeping all existing anti-farm caps unchanged.",
                "Fixed grace-timer early-lock deduplication when a session window key was empty, and synced unused extra-break credit whenever Home stats refresh."
            )
        ),
        Release(
            version = "v1.5.4.1.1",
            headline = "Daily Background Update Check & Download Notification",
            notes = listOf(
                "Added a daily background update check (10:00 AM via AlarmManager, rescheduled automatically on reboot and app updates).",
                "When a newer GitHub Release is found, LockIn sends a notification with a \"Download Update\" button that opens LockIn and starts the in-app download and install right away."
            )
        ),
        Release(
            version = "v1.5.4",
            headline = "Automatic Update Check Every Time LockIn Opens",
            notes = listOf(
                "Fixed the background update checker so it runs reliably whenever LockIn is opened normally (including when Android keeps the app process alive in the background).",
                "Added smart duplicate-dialog suppression if you tap Later on the current release, resetting cleanly on a fresh launch or when a newer release is published."
            )
        ),
        Release(
            version = "v1.5.3.1",
            headline = "Fairer Anti-Farm Discipline Scoring & Early Session Start",
            notes = listOf(
                "Added \"End Break Early\" on the Home screen during normal break gaps between study sessions so you can start the next scheduled session immediately and earn fair, capped discipline credit.",
                "Rebalanced Discipline Score to be completely fair and anti-farm: early-ended Extra Breaks, Grace Timers, and Normal Breaks award time-proportional credit (+1 pt per 4 min saved, capped at 30m per gap and +12 pts/day).",
                "Unused Extra Breaks now automatically award a passive bonus once their window closes, removing any incentive to start and immediately cancel a break.",
                "Ending a Quick Break or Emergency Bypass early only recovers a capped fraction of its penalty (always net negative, impossible to farm), while a focused student with 80m+ approved study time reaches 100 smoothly."
            )
        ),
        Release(
            version = "v1.5.2",
            headline = "12 New Typography Options (32 Total Fonts)",
            notes = listOf(
                "Added 5 new Serif fonts: Playfair Display, Lora, EB Garamond, Merriweather, and Fraunces.",
                "Added 5 new Sans-Serif fonts: DM Sans, Plus Jakarta Sans, Space Grotesk, Montserrat, and Quicksand.",
                "Added 2 new Monospace fonts: Roboto Mono and Courier Prime."
            )
        ),
        Release(
            version = "v1.5.1",
            headline = "In-App GitHub Releases Auto-Updater",
            notes = listOf(
                "Added a background update checker on app open that checks Judook/Lockin GitHub Releases and prompts with an Update Now / Later dialog whenever a newer build is available.",
                "Added in-app APK downloading with a live progress bar and direct Android installer handoff for seamless in-place updates.",
                "Added a Check for Updates button in Settings (highlights as Update Available if you chose Later) so you can update anytime."
            )
        ),
        Release(
            version = "v1.5",
            headline = "Daily App & Website Timers, Home Screen Widgets & Clearer Accessibility Setup",
            notes = listOf(
                "Added Daily App Timers and Website Timers inside Settings (editable during break times only): set per-app or per-website daily minute limits that automatically block once reached and reset at midnight (paused during Vacation Mode).",
                "Added a matte-dark Discipline Score home screen widget displaying today's score in the exact score-gradient color with the compact 7-day circle strip directly below.",
                "Added a compact Exam Countdown home screen widget showing only the days-left number and exam name beneath it.",
                "Cleaned up the Permissions setup and Permission Gate: removed the non-working in-app App Info button and added clear inline instructions explaining how to tap LockIn in Accessibility first, then long-press the LockIn app icon -> App info -> 3 dots -> Allow restricted settings.",
                "Included App Timers and Website Timers in .json Backup & Restore (v9, strictly backwards compatible with all earlier backups)."
            )
        ),
        Release(
            version = "v1.4.3",
            headline = "Post-Setup Permission Enforcement Gate",
            notes = listOf(
                "First-time permission setup works as before; once all required permissions have been granted at least once, revoking or turning off any permission later holds a full-screen Permission Gate over LockIn until every missing permission is fixed.",
                "Included permission-setup completion state in .json Backup & Restore (v8, strictly backwards compatible with all earlier backups)."
            )
        ),
        Release(
            version = "v1.4.2",
            headline = "Ultra-Compact Glitch-Free 12-Month Discipline Calendar",
            notes = listOf(
                "Fixed Discipline Calendar blinking and missed dot taps by guarding renders with a data signature instead of rebuilding on every 1-second tick.",
                "Redesigned the 12-Month Discipline Calendar into an ultra-compact GitHub-style 2-column circle grid with crisp month divisions and reliable tap-to-inspect day highlights."
            )
        ),
        Release(
            version = "v1.4.1.1",
            headline = "Settings Scroll Position Preserved",
            notes = listOf(
                "Preserved Settings page scroll position when opening a sub-page (such as Changelog) and returning back to Settings."
            )
        ),
        Release(
            version = "v1.4",
            headline = "Automatic Discipline Score, 12-Month Calendar, Grace Timer Toggle & Deep-Link / Opera Fixes",
            notes = listOf(
                "Removed manual Study Discipline / At Desk check-ins and missions; Discipline Score (0–100) is now calculated automatically from approved study app time, early locks (re-locking early instead of waiting out bypasses, breaks, or grace timers), emergency bypasses, quick breaks, and distractions blocked (mild impact).",
                "Added a dedicated 12-Month Discipline Calendar page accessible via a clean button beneath Today's Stats, displaying clean monthly dot grids colored smoothly from pure Green (perfect) to Red (very bad) with tap-to-inspect daily breakdowns.",
                "Upgraded the compact 7-day strip on Home to use the same Green-to-Red Discipline Score colors.",
                "Added a break-time-only Grace Timer (ON/OFF) toggle in Settings to disable the 10-minute exception grace period when desired.",
                "Fixed Notification Digest deep-linking so tapping a batched notification opens the exact chat/topic/screen via its original PendingIntent (with Android 14+ background-start allowance and conversation shortcut fallback) instead of only opening the app.",
                "Fixed Opera (and browser) search bar autocomplete recommendations false-triggering website blocks on suggested YouTube links while keeping full YouTube & WebView blocking intact.",
                "Included Grace Timer setting and 12-month Discipline Calendar history in .json Backup & Restore (v7, strictly backwards compatible with all earlier backups)."
            )
        ),
        Release(
            version = "v1.3.5",
            headline = "Reliable WebView & In-App Browser Website Blocking",
            notes = listOf(
                "Enabled Android Accessibility view ID reporting (flagReportViewIds) so in-app browser and Chrome Custom Tab URL bars are now reliably detected.",
                "Upgraded FocusAccessibilityService to a deeper single-pass WebView scanner that inspects Chromium WebView extras (chromeRole, targetUrl, and url), window-relative headers (catching half-screen bottom sheets and split-screen browsers), and URL-bar-less embedded WebViews via dominant link-host and page-title confirmation.",
                "Added clean automatic WebView back-navigation when blocking an embedded webpage so returning to the host app does not loop."
            )
        ),
        Release(
            version = "v1.3.4",
            headline = "Separate Allowlist Mode, Custom Exam Countdown, 7-Day Strip & 5-Min Warning",
            notes = listOf(
                "Added a separate Allowlist Mode toggle inside Blocked Apps (editable during break times only): when turned on, a dedicated Allowlist appears and only checked apps (plus system essentials) can open during focus sessions.",
                "Added a customizable live Exam Countdown in Settings (custom exam name, target date, and optional motivational line) shown directly on the \"You are distracted!\" block card.",
                "Added a compact, zero-bloat 7-day consistency dot strip and clean-day streak inside Today's Stats on the Home screen.",
                "Added a 5-minute Pre-Session Warning notification before scheduled study windows begin (toggleable in Settings).",
                "Included Allowlist Mode, Allowlist Apps, Exam Countdown, Pre-Session Warning, and Consistency History in .json Backup & Restore (v6, strictly backwards compatible with all earlier backups)."
            )
        ),
        Release(
            version = "v1.3.3",
            headline = "Full Subdomain Blocking Across Origin & WebView Browsers",
            notes = listOf(
                "Upgraded Website Blocker so blocking any domain or subdomain (e.g. youtube.com or music.youtube.com) automatically blocks every nested subdomain under it (m., music., studio., shorts., etc.).",
                "Switched browser & WebView scanning to breadth-first inspection with top-toolbar/origin detection and multi-token URL extraction, catching subdomains reliably in both standalone (origin) browsers and Chrome WebView / Custom Tab in-app browsers.",
                "Preserved exact subdomain rules in website normalization (no longer stripping non-www subdomains) with full backwards compatibility for all earlier .json backups."
            )
        ),
        Release(
            version = "v1.3.2",
            headline = "Quick 2-Minute Breaks & Exception Apps (10-Min Grace Timer)",
            notes = listOf(
                "Added Quick 2-Minute Break inside Settings (1 per hour during active focus sessions), guarded by 2 strongly demotivating confirmation questions on exam prep and necessity.",
                "Added Exception Apps (10m Grace) inside Blocked Apps: when a scheduled study session begins, all other blocked apps lock immediately while exception apps get a 10-minute grace timer to finish an online game or match.",
                "Added a live 10-minute countdown notification with a \"Lock Out Now\" action button (plus an in-app lockout button on the Home card); hitting 0 locks out all exception apps instantly.",
                "Included Exception Apps (graceApps) in .json Backup & Restore (v5, strictly backwards compatible with all earlier backups)."
            )
        ),
        Release(
            version = "v1.3.1",
            headline = "Hardened Study Controls, WebView Blocking & Always-Blocked Sites",
            notes = listOf(
                "Locked Auto-redirect, Study App, Batch Notifications, and Approved Study Apps buttons during active study sessions (editable during break times only).",
                "Added a minimalist copy-icon button at the top right of the Changelog page to copy the full changelog to clipboard.",
                "Strengthened anti-tamper guard: backs out of Settings App Info/Uninstall and terminates the Settings background process when triggered.",
                "Extended website blocking to also catch embedded in-app browsers using Android WebView and Custom Tabs.",
                "Added a per-website Study Only / Always toggle in Blocked Websites so selected sites remain blocked even during break time.",
                "Included Always-Blocked Websites in .json Backup & Restore (v4, strictly backwards compatible with all earlier backups)."
            )
        ),
        Release(
            version = "v1.3",
            headline = "Website Blocker, Extra Breaks, Deep-Links & Anti-Tamper Fixes",
            notes = listOf(
                "Hue Shift now starts cleanly from the exact currently selected color (0° offset) instead of jumping to a random phase.",
                "Added Website Blocker across all installed Android browsers during active study sessions (supports domains and paths, saved in .json backup).",
                "Notification Digest taps now deep-link directly to the exact chat/topic/screen via the original notification PendingIntent (with clean app-launch fallback).",
                "Added a break-time-only Settings toggle to extend weekly Emergency Bypasses from 30 minutes to 12 hours.",
                "Added customizable Extra Breaks in Timetable: set a time window and exact break duration usable once per day whenever you choose inside that window.",
                "Upgraded intro splash (mechanical shackle recoil, keyhole gleam, zero extra text) and \"You are distracted!\" block card animations, plus a global Disable All Animations toggle in Settings.",
                "Auto-hidden the Permissions section in Settings once all required permissions are granted (reappears automatically if any permission is revoked).",
                "Fixed Split-Screen uninstall/force-stop bypass by inspecting all interactive windows and locking LockIn out of split-screen mode.",
                "Fixed device clock tampering by verifying internet time at timetable session boundaries and time-change broadcasts.",
                "All break times—including Emergency Bypass, Extra Breaks, Vacation Mode, and scheduled breaks—now lift all restrictions completely."
            )
        ),
        Release(
            version = "v1.2.1",
            headline = "Day Mode Lock",
            notes = listOf(
                "Locked both School Day and Holiday buttons for the entire day once selected (in-app or via the morning notification)."
            )
        ),
        Release(
            version = "v1.2",
            headline = "Polish, Hue Shift, 20 Fonts & Digest Controls",
            notes = listOf(
                "Vacation guard on morning prompt: never asks School Day / Holiday during vacation days.",
                "Added Random Preset button and ultra-slow Gradual Hue Shift toggle inside Accent Theme.",
                "Changed \"Go study, you distracted!\" from a status-bar notification to a bottom-screen pill alert.",
                "Notification Digest now auto-removes an item when tapped to open its app, plus a minus (−) icon to dismiss individual items.",
                "Hidden held-notification counts during active study sessions; counts appear only at break time.",
                "Upgraded intro splash and \"You are distracted!\" block card animations with a live 5s drain bar.",
                "Added 13 classic web & editorial fonts (Inter, Inter Display, Calibri, Arial, Cambria, Bookman, Noto Display, DejaVu, Mono — 20 total).",
                "Preserved main screen scroll position when returning from dedicated sub-pages.",
                "Replaced Back and Settings text buttons with clean minimalist vector icon buttons.",
                "Disabled Instant Focus while a normal scheduled focus session is already active.",
                "Removed Pause, Resume, and End Tracking buttons from Study Discipline.",
                "Hardened .json Backup & Restore for strict backwards compatibility across versions.",
                "Added this in-app Changelog viewer at the bottom of Settings."
            )
        ),
        Release(
            version = "v1.1",
            headline = "Quiet Study Windows",
            notes = listOf(
                "Removed 5-minute check-in reminders, \"HEY! YOU ARE IN STUDY HALL.\" nudges, and 5m/10m/20m idle reminders."
            )
        ),
        Release(
            version = "v1.0",
            headline = "Notification Batching & Digest",
            notes = listOf(
                "Added FocusNotificationListener to intercept blocked-app notifications during study sessions.",
                "Delivered all held notifications together in a single break-time summary and dedicated Digest screen."
            )
        ),
        Release(
            version = "v0.9",
            headline = "Splash Fix, Non-Silent Alerts & 5s Redirect",
            notes = listOf(
                "Fixed splash \"LockIn\" wordmark clipping across fonts.",
                "Upgraded notification channels to non-silent high importance with sound and vibration.",
                "Shortened block card auto-redirect countdown from 10s to 5s.",
                "Added inline School Day / Holiday action buttons directly on the morning notification."
            )
        ),
        Release(
            version = "v0.8",
            headline = "Instant Focus, JSON Backup & Block Card Animation",
            notes = listOf(
                "Added Instant Focus (start + 1-click cancel) on the main screen; scheduled windows stay locked.",
                "Added full .json Backup & Restore inside Settings.",
                "Added animated \"You are distracted!\" headline on the block card."
            )
        ),
        Release(
            version = "v0.7",
            headline = "Multi-Screen Redesign, Event Log & Sans-Serif Fonts",
            notes = listOf(
                "Fixed repeated homescreen kicks by removing GLOBAL_ACTION_HOME and ignoring SystemUI.",
                "Fixed unresponsive Study Discipline buttons outside active windows.",
                "Moved Timetable, Blocked Apps, Discipline, Vacation, Event Log, and Settings into dedicated pages.",
                "Added persistent 100-entry Event Log, sans-serif fonts, and 16 matte theme presets."
            )
        ),
        Release(
            version = "v0.6",
            headline = "Quick Settings Tile, Vacation Mode & Full-Screen Block Card",
            notes = listOf(
                "Added Android Quick Settings tile showing live lock status.",
                "Added break-time-only Vacation Mode date range.",
                "Added search and All / Blocked / Unblocked filters for apps.",
                "Added calm full-screen BlockActivity with study-app auto-redirect."
            )
        ),
        Release(
            version = "v0.5",
            headline = "Clean Notifications & Dynamic Accent Theme",
            notes = listOf(
                "Removed persistent always-on foreground control notification.",
                "Added custom monochrome lock notification icon and Break Time alerts.",
                "Added in-app Accent Theme picker with presets and custom Hue/Saturation/Brightness sliders."
            )
        ),
        Release(
            version = "v0.4",
            headline = "Matte Dark Serif UI, Adjustable Timetables & 5-MCQ Bypass",
            notes = listOf(
                "Added minimalist geometric lock launcher icon and 2-second opening animation.",
                "Redesigned UI with matte dark cards, rounded pill buttons, and bundled serif fonts.",
                "Made School Day and Holiday timetables editable during break times only.",
                "Built zero-wait 5-question MCQ Emergency Bypass (5 per week, 30-minute unlock)."
            )
        ),
        Release(
            version = "v0.3",
            headline = "LockIn Rebrand & Baseline",
            notes = listOf(
                "Renamed project and package ID from Nexora Focus Lock to LockIn (com.lockin.app).",
                "Core Accessibility app blocker, daily schedule engine, and discipline stats."
            )
        )
    )

    fun formatAllAsText(): String {
        val sb = StringBuilder()
        sb.append("LockIn Changelog (up to ").append(LATEST_VERSION).append(")\n\n")
        for (rel in releases) {
            sb.append(rel.version).append(" — ").append(rel.headline).append('\n')
            for (note in rel.notes) {
                sb.append("• ").append(note).append('\n')
            }
            sb.append('\n')
        }
        return sb.toString().trimEnd()
    }
}
