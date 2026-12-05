# MindPulse Android

[![Android Release CI](https://github.com/kaelvossofficial-cloud/mindpulse-android/actions/workflows/build-release.yml/badge.svg)](https://github.com/kaelvossofficial-cloud/mindpulse-android/actions/workflows/build-release.yml)

**MindPulse** is a native Android digital wellbeing application that tracks short-form video scrolls in real time, protects focus with automated feed blocking, brings live home-screen Glance widgets, and turns limiting mindless scrolling into friendly 1v1 **Scroll Battles**.

---

## Key Features
- **Real-Time Short-Form Scroll Counter (`AccessibilityService`)**
  - Detects vertical short-form video feeds inside **Instagram Reels**, **YouTube Shorts**, **Facebook Reels**, and **Snapchat Spotlight** while ignoring DMs, search, comments, and regular feeds.
  - Debounced (`1200ms`) + view-signature deduplicated so each reel/short increments once cleanly.
- **NeuroCore Dynamic Mascot (4 Real-Time States)**
  - Custom Jetpack Compose `Canvas` mascot adapting across **Fresh** (`0–39%`), **Strained** (`40–74%`), **Cracking** (`75–99%`), and **Fried** (`100%+`).
- **Live Floating Counter Pill & Shield Overlay**
  - Draggable HUD pill floating unobtrusively over Reels/Shorts, 5-second **Mindful Speed Bumps**, **30-Minute Instant Freeze**, **Scheduled Detox Windows**, and friction-gated **Scroll Shield Overlay**.
- **Scroll Battles & Friends Leaderboard**
  - Head-to-head 1v1 Battle Arena (*lower reel count wins*), tug-of-war progress bar, midnight countdown, pre-seeded demo leaderboard, and shareable `MIND-XXXX` challenge invite sheet.
- **Jetpack Glance Home Screen Widgets (2x2 & 4x2)**
  - Compact **Brain State** widget (`2x2`) and wide **Scroll Battle & Progress** widget (`4x2`) with 1-tap `requestPinAppWidget` support from inside the app.

---

## Tech Stack & Architecture
- **Language / UI:** 100% Kotlin, Jetpack Compose, Material 3, Navigation Compose
- **Architecture:** MVVM + Clean Architecture, Hilt DI, Kotlin Coroutines & Flow
- **Persistence:** Room (`MindPulseDatabase`) + Jetpack DataStore Preferences
- **Widgets:** Jetpack Glance (`androidx.glance:glance-appwidget`)
- **SDK Targets:** `compileSdk 35`, `minSdk 26`, `targetSdk 35`

---

## Install APK from GitHub Releases
1. Open the **[Releases](https://github.com/kaelvossofficial-cloud/mindpulse-android/releases)** page (or tap **Releases** inside the GitHub mobile app).
2. Download **`MindPulse-v1.0.0.apk`** from the latest release assets.
3. Install the signed APK on Android 8.0+ (`minSdk 26`), complete the 3-step onboarding & Permission Setup Wizard, or test immediately via **Settings → Developer Tools → Simulate +5 Reels (Debug Test)**.

---

## Building Locally
```bash
./gradlew testDebugUnitTest assembleRelease
```
Signed release APKs are output to `app/build/outputs/apk/release/app-release.apk`.
