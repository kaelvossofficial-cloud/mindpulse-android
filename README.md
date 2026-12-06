# MindPulse Android

[![Android Release CI](https://github.com/kaelvossofficial-cloud/mindpulse-android/actions/workflows/build-release.yml/badge.svg)](https://github.com/kaelvossofficial-cloud/mindpulse-android/actions/workflows/build-release.yml)

**MindPulse (`v1.1.0`)** is a native Android digital wellbeing application that tracks short-form video scrolls in real time with zero fake demo data, protects focus with automated feed blocking and Focus Timer sessions, renders cute animated companion avatars across the app and Jetpack Glance home-screen widgets, and delivers real-time `Today`, `7D`, `28D`, `So Far`, and `Hourly` analytics.

---

## What's New in `v1.1.0`
- **Zero Demo Data:** Fresh installs start cleanly from zero across analytics, peak hours, and Scroll Battles (no pre-seeded fake history or fake friends).
- **Multi-Signal Scroll Counter Engine v2:** Combines adapter index transitions, vertical scroll deltas, content fingerprint diffs, `ViewPager`/`RecyclerView` fallback, optional first-reel-on-open counting, and `Fast / Balanced / Relaxed` precision profiles — while fixing persistent bottom-tab false exclusions.
- **Unbreakable Floating Counter Pill:** Persists dragged position across apps, snaps smoothly to left/right screen edges, includes an embedded progress strip + count-increment pop animation, and eliminates mid-scroll flicker via grace hysteresis.
- **Cute Animated Avatars & Upgraded NeuroCore:** 8 expressive Canvas character companions (**Mochi**, **Pip**, **Boba**, **Kibo**, **Lumi**, **Nova**, **Zuzu**, **Sora**) with natural eye blinking, gentle bobbing, and interactive tap bounce — rendered both inside the app and on both Glance home-screen widgets.
- **Real Working Analytics Suite:** `Today` (24h timeline), `7D` (goal trend), `28D` (trend + 4×7 heatmap calendar), `So Far` (cumulative + lifetime milestones), `Hourly Activity Report` (time-of-day blocks + per-hour breakdown), plus **Focus Timer**, **Focus Score (0–100)**, and **CSV Export**.

---

## Key Features
- **Real-Time Short-Form Scroll Counter (`AccessibilityService`)** for **Instagram Reels**, **YouTube Shorts**, **Facebook Reels**, and **Snapchat Spotlight** (DMs, inbox, and search stay open).
- **NeuroCore Dynamic Mascot (4 States):** **Fresh** (`0–39%`), **Strained** (`40–74%`), **Cracking** (`75–99%`), and **Fried** (`100%+`) with interactive poke squish & blinking.
- **Blocks, Focus Timer & Detox Windows:** 30m Instant Freeze, `15/25/45/60m` Deep Focus Timer, 5s Speed Bumps, scheduled Detox Windows, and friction-gated Scroll Shield overlay.
- **Glance Home Screen Widgets (2x2 & 4x2):** Live **Brain State** (`2x2`) and **Scroll Battle** (`4x2`) widgets featuring NeuroCore + companion avatar bitmaps, Focus Score, segmented progress strip, and 1-tap `requestPinAppWidget` support.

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
2. Download **`MindPulse-v1.1.0.apk`** from the latest release assets (if upgrading from `v1.0.0`, uninstall `v1.0.0` first if Android Package Installer reports a signing key mismatch).
3. Grant Accessibility + Overlay access in the Setup Wizard, or test immediately via **Settings → Engine Diagnostics & Tools → Test Pill (10s) / Simulate +5**.

---

## Building Locally
```bash
./gradlew testDebugUnitTest assembleRelease
```
Signed release APKs are output to `app/build/outputs/apk/release/app-release.apk`.
