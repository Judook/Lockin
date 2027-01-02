# LockIn

A minimal, matte-dark Android study-lock and distraction blocker I built for myself to actually stay off distracting apps and websites while studying.

> **100% vibe coded:** Built iteratively on an Android tablet using AI-assisted coding, written in pure Kotlin with zero third-party libraries (standard Android SDK only).

---

## Focus Mode

As soon as a study session begins, LockIn strips itself down to a single distraction-free screen:

- **LockIn header** and live **Focus Active** end time
- **Emergency Bypass** and **2-Minute Quick Break** buttons
- **Today's Stats** (7-day strip, points today, and live score curve only)

Settings, controls, event logs, and every other page stay completely hidden and inaccessible until break time, when the full app automatically comes back.

## Features

### Schedules & Focus Control
- **School Day & Holiday Timetables** — Separate schedules editable only during break times, plus one-time **Extra Breaks** inside custom windows.
- **Instant Focus & Early Starts** — Start an unscheduled study session anytime, or end a normal break early to jump straight into your next session.
- **Vacation Mode** — Pause all blocking cleanly between two dates.
- **5-Min Pre-Session Warning & Auto-Redirect** — Optional heads-up before a session starts, and automatic 5-second redirect to your default study app from the block screen.

### App, Website & Timer Blocking
- **App Blocker & Allowlist Mode** — Blocks distracting apps in full-screen and tablet split-screen. Switch to Allowlist Mode to block everything except a few chosen apps, or give exception apps a **10-minute grace timer** at session start.
- **Website & WebView Blocker** — Blocks domains and all nested subdomains across standalone browsers (Chrome, Opera, Firefox, Brave, etc.) and in-app WebViews / Custom Tabs, with per-site *Study Only* or *Always Blocked* toggles.
- **Daily App & Website Timers** — Set daily minute limits per app or site that lock until midnight once used up.

### Discipline Score & Breaks
- **Dynamic Daily Score (0–100)** — Every day starts at 80. Using approved study apps builds points steadily (slowing down gently as you earn more in a day), while distracting apps drop points faster (ramping up tighter as distraction time adds up).
- **Extra Credit** — Ending breaks early and actively studying in approved apps during Instant Focus earn bonus points.
- **Live Score Curve & 12-Month Calendar** — A clean study-session-only curve right on Home (pauses during breaks), paired with a 7-day consistency strip and a 12-month calendar.
- **Emergency Bypass & 2-Minute Quick Break** — 5 weekly bypasses (choose **30 minutes** or **12 hours** on demand) and one **2-minute quick break** per hour right on the focus screen. Both ask quick confirmation questions first — tapping **Stay Locked In** is free, while answering a question wrong deducts 7 points.

### Notifications, UI & Extras
- **Notification Batching & Digest** — Holds non-essential alerts during study sessions and delivers them at break time with direct links back to the original chat or app.
- **Nested List Settings & First-Time Tour** — Clean category-based settings (*Appearance*, *Focus & Blocking*, *Notifications & Timers*, *Backup & Restore*, *Permissions*, and *Miscellaneous*), plus an optional minimal chat-bubble walkthrough on first launch (replayable anytime under *Miscellaneous*).
- **Themes, Hue Shift & 32 Fonts** — Matte accent presets, custom color picker, gradual Hue Shift synced across the whole app (including widgets and notifications), and 32 bundled fonts.
- **Home Screen Widgets** — Matte-dark **Discipline Score + 7-Day Strip** widget and a compact **Exam Countdown** widget.
- **Anti-Tamper, Permission Gate & Backup** — Blocks force-stop/uninstall attempts during sessions, locks behind a permission screen if required permissions get revoked, exports/restores everything as `.json`, and installs signed updates in-app from GitHub Releases.

## Download & Install

1. Go to [**Releases**](https://github.com/Judook/Lockin/releases) and download the latest `.apk`.
2. Install it on Android 8.0+ (API 26+).
3. Grant the required permissions in **Settings → Permissions**.
   - **Android 13+ Accessibility note:** Tap LockIn in Accessibility once, then go to your home screen, long-press the LockIn app icon → **App info** → **⋮** → **Allow restricted settings**, and go back to turn Accessibility ON.
4. Future updates install directly from **Settings → Check for Updates** (or the startup update prompt).

## Tech Stack & Build

- **Language:** Kotlin (pure Android SDK, zero third-party Gradle dependencies)
- **Toolchain:** JDK 17, Android SDK 34 (`minSdk 26`, `targetSdk 33`), Gradle 8.7
- **CI/CD:** GitHub Actions automatically builds, signs, bumps `versionCode`, and publishes a release APK to GitHub Releases on every push to `main`.
