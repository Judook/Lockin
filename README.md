# LockIn

A minimalist, matte-dark Android study-lock and distraction blocker — **fully vibe coded** from scratch as a personal project.

> **Note:** This entire project is **100% vibe coded** (built iteratively through AI-assisted coding on a tablet, with zero third-party libraries and pure Android SDK APIs).

## Features

- **Scheduled Focus Windows & Instant Focus** — Separate School Day and Holiday timetables (editable during break times only), customizable Extra Breaks, Vacation Mode, and 1-tap Instant Focus.
- **App Blocker & Allowlist Mode** — Blocks distracting apps across full-screen and split-screen, with optional Allowlist Mode and Exception Apps (10-minute grace timer).
- **Website & WebView Blocker** — Blocks domains and all nested subdomains across standalone browsers (Chrome, Opera, Firefox, Brave, etc.) and in-app WebViews / Custom Tabs, with per-site *Study Only* or *Always Blocked* modes.
- **Daily App & Website Timers** — Set per-app and per-website daily minute limits that lock automatically once reached and reset at midnight.
- **Automatic Discipline Score & 12-Month Calendar** — Calculates a daily 0–100 score from study app time, early re-locks, emergency bypasses, quick breaks, and blocked distractions, visualized on a compact 7-day strip and a 12-month GitHub-style calendar.
- **Home Screen Widgets** — Matte-dark **Discipline Score + 7-Day Strip** widget and a compact **Exam Countdown** widget.
- **Notification Batching & Deep-Link Digest** — Holds blocked-app notifications during study sessions and delivers them at break time with direct deep-links back to the exact chat or screen.
- **Anti-Tamper & Post-Setup Permission Gate** — Prevents force-stopping or uninstalling during study sessions and locks the app behind a permission gate if required permissions are later revoked.
- **In-App Auto-Updater** — Automatically checks GitHub Releases on app open, downloads signed updates with a live progress bar, and installs in-place.
- **Portable `.json` Backup & Restore** — Exports and restores schedules, timers, apps, websites, theme, typography, and 12-month discipline history.

## Download & Install

1. Go to [**Releases**](https://github.com/Judook/Lockin/releases) and download the latest `.apk`.
2. Install it on your Android device (Android 8.0+ / API 26+).
3. Grant the required permissions inside **Settings → Permissions** (for Android 13+ Restricted Settings on Accessibility: tap LockIn in Accessibility once, then long-press the LockIn app icon → **App info** → **⋮** → **Allow restricted settings**, then turn Accessibility ON).
4. Future updates install directly from inside the app via **Settings → Check for Updates** (or the automatic startup prompt).

## Tech Stack & Build

- **Language:** Kotlin (pure Android SDK, zero third-party Gradle dependencies)
- **Toolchain:** JDK 17, Android SDK 34 (`minSdk 26`, `targetSdk 33`), Gradle 8.7
- **CI/CD:** GitHub Actions automatically builds, signs, increments `versionCode`, and publishes a release APK to GitHub Releases on every push to `main`.
