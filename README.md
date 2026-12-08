# MindPulse Android

[![Android Release CI](https://github.com/kaelvossofficial-cloud/mindpulse-android/actions/workflows/build-release.yml/badge.svg)](https://github.com/kaelvossofficial-cloud/mindpulse-android/actions/workflows/build-release.yml)

**MindPulse (`v1.3.0`)** is a native Android digital wellbeing application that tracks short-form video scrolls in real time with zero fake demo data, protects focus with automated feed blocking, **Lock Reels From Tomorrow** pre-commitments, a **60s Breathing Urge Reset**, **Focus Rank XP & Daily Quests**, an animated **NeuroCore Floating Counter Orb** with a 3-tab overlay hub (**Metrics | Receipt | Battles**) + floating micro-reminder bubbles, cute animated companion avatars across the app and Jetpack Glance widgets, and real-time `Today`, `7D`, `28D`, `So Far`, and `Hourly` analytics.

---

## What's New in `v1.3.0`
- **3-Tab Floating Pill Hub (`Metrics | Receipt | Battles`):** Tap the NeuroCore orb over Reels/Shorts/Spotlight to inspect your **2×2 Live Metrics Matrix** (`Watch Time`, `Focus Score`, `Yearly Pace`, `Streak` + 4-platform live strip + instant `Freeze 30m`), your serrated thermal **Scroll Receipt ("Today's Bill")**, or live **1v1 Scroll Battles** — or long-press anytime to hide the pill for `1 hr` or `24 hr`.
- **Orb Animations & Micro-Reminder Thought Bubbles:** Gentle idle breathing orb pulse, fatigue shiver above 75%, squish-bounce increment pop, and brief animated dark speech bubbles under the pill at milestones (every 5 reels, 40%/75%/90%/100% thresholds, rival overtakes, and late-night scrolling).
- **Viral Thermal Scroll Receipt (`Share my bill` PNG):** View Today's serrated paper receipt in-app or right inside the floating pill hub, project your annual time cost (*"That's X days a year."*), earn dynamic rubber stamps (`SHARP MIND`, `SCROLL TAX`, `CERTIFIED SCROLLROT`), commit to **Lock reels from tomorrow**, and export a high-DPI PNG image via `FileProvider`.
- **Engaging Focus Hooks:** **Focus Rank (`Lv.1–Lv.5` XP)**, **4 Real Daily Quests**, **6 Unlockable Milestone Badges**, and a **60-Second Guided Breathing Urge Reset** (`Inhale 4s • Hold 4s • Exhale 4s` with haptic cues).

---

## Key Features
- **Real-Time Short-Form Scroll Counter (`AccessibilityService`)** for **Instagram Reels**, **YouTube Shorts**, **Facebook Reels**, and **Snapchat Spotlight** (DMs, inbox, home feeds, and search stay untouched).
- **NeuroCore Dynamic Mascot (4 States):** **Fresh** (`0–39%`), **Strained** (`40–74%`), **Cracking** (`75–99%`), and **Fried** (`100%+`) rendered in-app, inside the floating orb pill, and on Glance widgets.
- **Cute Animated Avatars & Battles:** 8 expressive Canvas character companions (**Mochi**, **Pip**, **Boba**, **Kibo**, **Lumi**, **Nova**, **Zuzu**, **Sora**) with zero fake seeded rivals and invite sharing.
- **Blocks, Focus Timer, Tomorrow Lock & Detox Windows:** 30m Instant Freeze, `15/25/45/60m` Deep Focus Timer, Lock Reels From Tomorrow, 5s Speed Bumps, scheduled Detox Windows, and friction-gated Scroll Shield overlay.
- **Real Working Analytics Suite:** `Today` (24h timeline), `7D` (goal trend), `28D` (trend + 4×7 heatmap calendar), `So Far` (cumulative + lifetime milestones), `Hourly Activity Report`, **Focus Score (0–100)**, **Share Bill PNG**, and **CSV Export**.
- **Glance Home Screen Widgets (2x2 & 4x2):** Live **Brain State** (`2x2`) and **Scroll Battle** (`4x2`) widgets featuring NeuroCore + companion avatar bitmaps and 1-tap pinning.

---

## Tech Stack & Architecture
- **Language / UI:** 100% Kotlin, Jetpack Compose, Material 3, Navigation Compose
- **Architecture:** MVVM + Clean Architecture, Hilt DI, Kotlin Coroutines & Flow
- **Persistence:** Room (`MindPulseDatabase` v2 with `MIGRATION_1_2`) + Jetpack DataStore Preferences + `FileProvider` receipt PNG cache
- **Widgets:** Jetpack Glance (`androidx.glance:glance-appwidget`)
- **SDK Targets:** `compileSdk 35`, `minSdk 26`, `targetSdk 35`

---

## Install APK from GitHub Releases
1. Open the **[Releases](https://github.com/kaelvossofficial-cloud/mindpulse-android/releases)** page (or tap **Releases** inside the GitHub mobile app).
2. Download **`MindPulse-v1.3.0.apk`** from the latest release assets (if upgrading between CI-signed releases, uninstall the previous release first if Android Package Installer reports a signing key mismatch).
3. Grant Accessibility + Overlay access in the Setup Wizard, or test immediately via **Home → Test Floating Pill HUD** or **Settings → Engine Diagnostics & Tools → Test Pill (12s)**.

---

## Building Locally
```bash
./gradlew testDebugUnitTest assembleRelease
```
Signed release APKs are output to `app/build/outputs/apk/release/app-release.apk`.
