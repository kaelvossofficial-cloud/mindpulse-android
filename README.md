# MindPulse Android

[![Android Release CI](https://github.com/kaelvossofficial-cloud/mindpulse-android/actions/workflows/build-release.yml/badge.svg)](https://github.com/kaelvossofficial-cloud/mindpulse-android/actions/workflows/build-release.yml)

**MindPulse (`v1.2.0`)** is a native Android digital wellbeing application that tracks short-form video scrolls in real time with zero fake demo data, protects focus with automated feed blocking and Focus Timer sessions, displays an interactive NeuroCore Floating Counter Orb over Reels/Shorts/Spotlight, renders cute animated companion avatars across the app and Jetpack Glance home-screen widgets, and delivers real-time `Today`, `7D`, `28D`, `So Far`, and `Hourly` analytics.

---

## What's New in `v1.2.0`
- **Interactive NeuroCore Orb Pill:** Compact circular frosted mascot orb with overlapping live tabular count badge — **tap** for a live **1v1 Scroll Competition** leaderboard & quick actions, or **long-press** to hide the counter for **1 hr** or **24 hr** (while counting keeps running quietly in the background, with 1-tap resume on Home).
- **Zero Duplicate Pills & Android Home Isolation:** Rebuilt `FloatingOverlayManager` with explicit `WindowManager` view tracking (eliminating leaked orphan pills) plus foreground `rootInActiveWindow` verification and a watchdog so the counter never appears on the Android Home Screen or YouTube/Instagram/Facebook/Snapchat home feeds.
- **Scroll Detection Engine v3 (`No Overcounting`):** Removed blind container fallbacks and stationary `CONTENT_CHANGED` false triggers; now requires verified fullscreen vertical feed pager bounds, true settled adapter transitions (or accumulated full-page vertical swipes), and horizontal swipe rejection so watching a single clip never inflates the count.

---

## Key Features
- **Real-Time Short-Form Scroll Counter (`AccessibilityService`)** for **Instagram Reels**, **YouTube Shorts**, **Facebook Reels**, and **Snapchat Spotlight** (DMs, inbox, home feeds, and search stay untouched).
- **NeuroCore Dynamic Mascot (4 States):** **Fresh** (`0–39%`), **Strained** (`40–74%`), **Cracking** (`75–99%`), and **Fried** (`100%+`) rendered in-app, inside the floating orb pill, and on Glance widgets.
- **Cute Animated Avatars & Battles:** 8 expressive Canvas character companions (**Mochi**, **Pip**, **Boba**, **Kibo**, **Lumi**, **Nova**, **Zuzu**, **Sora**) with zero fake seeded rivals and invite sharing.
- **Blocks, Focus Timer & Detox Windows:** 30m Instant Freeze, `15/25/45/60m` Deep Focus Timer, 5s Speed Bumps, scheduled Detox Windows, and friction-gated Scroll Shield overlay.
- **Real Working Analytics Suite:** `Today` (24h timeline), `7D` (goal trend), `28D` (trend + 4×7 heatmap calendar), `So Far` (cumulative + lifetime milestones), `Hourly Activity Report`, **Focus Score (0–100)**, and **CSV Export**.
- **Glance Home Screen Widgets (2x2 & 4x2):** Live **Brain State** (`2x2`) and **Scroll Battle** (`4x2`) widgets featuring NeuroCore + companion avatar bitmaps and 1-tap pinning.

---

## Tech Stack & Architecture
- **Language / UI:** 100% Kotlin, Jetpack Compose, Material 3, Navigation Compose
- **Architecture:** MVVM + Clean Architecture, Hilt DI, Kotlin Coroutines & Flow
- **Persistence:** Room (`MindPulseDatabase` v2 with `MIGRATION_1_2`) + Jetpack DataStore Preferences
- **Widgets:** Jetpack Glance (`androidx.glance:glance-appwidget`)
- **SDK Targets:** `compileSdk 35`, `minSdk 26`, `targetSdk 35`

---

## Install APK from GitHub Releases
1. Open the **[Releases](https://github.com/kaelvossofficial-cloud/mindpulse-android/releases)** page (or tap **Releases** inside the GitHub mobile app).
2. Download **`MindPulse-v1.2.0.apk`** from the latest release assets (if upgrading between CI-signed releases, uninstall the previous release first if Android Package Installer reports a signing key mismatch).
3. Grant Accessibility + Overlay access in the Setup Wizard, or test immediately via **Home → Test Floating Pill HUD** or **Settings → Engine Diagnostics & Tools → Test Pill (12s)**.

---

## Building Locally
```bash
./gradlew testDebugUnitTest assembleRelease
```
Signed release APKs are output to `app/build/outputs/apk/release/app-release.apk`.
