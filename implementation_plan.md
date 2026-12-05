# MindPulse Android — Architecture & Implementation Plan

## 1. Overview
**MindPulse** is a native Android digital wellbeing application built with 100% Kotlin, Jetpack Compose (Material 3), Clean Architecture + MVVM, Hilt Dependency Injection, Room + DataStore persistence, an `AccessibilityService` real-time short-form video scroll engine (`ScrollMonitorService`), a draggable `WindowManager` counter HUD + limit blocker (`FloatingOverlayManager` & `BlockOverlayActivity`), and Jetpack Glance home-screen widgets.

Target SDK profile:
- `applicationId`: `com.mindpulse.app`
- `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`
- `versionCode = 1`, `versionName = "1.0.0"`

---

## 2. Full Project File Tree

```text
mindpulse-android/
├── .github/
│   └── workflows/
│       └── build-release.yml
├── .gitignore
├── DESIGN.md
├── README.md
├── build.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
├── implementation_plan.md
├── settings.gradle.kts
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
│       ├── gradle-wrapper.jar
│       └── gradle-wrapper.properties
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── res/
        │   │   ├── drawable/
        │   │   │   ├── ic_launcher_background.xml
        │   │   │   ├── ic_launcher_foreground.xml
        │   │   │   └── ic_stat_mindpulse.xml
        │   │   ├── mipmap-anydpi-v26/
        │   │   │   ├── ic_launcher.xml
        │   │   │   └── ic_launcher_round.xml
        │   │   ├── values/
        │   │   │   ├── colors.xml
        │   │   │   ├── strings.xml
        │   │   │   └── themes.xml
        │   │   └── xml/
        │   │       ├── backup_rules.xml
        │   │       ├── battle_widget_info.xml
        │   │       ├── brain_state_widget_info.xml
        │   │       ├── data_extraction_rules.xml
        │   │       └── scroll_monitor_service_config.xml
        │   └── java/com/mindpulse/app/
        │       ├── MainActivity.kt
        │       ├── MindPulseApplication.kt
        │       ├── data/
        │       │   ├── local/
        │       │   │   ├── DailyLogEntity.kt
        │       │   │   ├── DatabaseSeeder.kt
        │       │   │   ├── DetoxWindowDao.kt
        │       │   │   ├── DetoxWindowEntity.kt
        │       │   │   ├── FriendDao.kt
        │       │   │   ├── FriendEntity.kt
        │       │   │   ├── MindPulseDatabase.kt
        │       │   │   ├── ScrollEventEntity.kt
        │       │   │   └── ScrollLogDao.kt
        │       │   ├── preferences/
        │       │   │   └── UserPreferencesStore.kt
        │       │   └── repository/
        │       │       ├── MindPulseRepository.kt
        │       │       └── MindPulseRepositoryImpl.kt
        │       ├── di/
        │       │   └── AppModule.kt
        │       ├── domain/
        │       │   ├── engine/
        │       │   │   ├── MetricsCalculator.kt
        │       │   │   └── ScrollDetectionEngine.kt
        │       │   └── model/
        │       │       ├── AvatarId.kt
        │       │       ├── DailySummary.kt
        │       │       ├── DetoxWindow.kt
        │       │       ├── FriendRival.kt
        │       │       ├── NeuroState.kt
        │       │       ├── ScrollDecision.kt
        │       │       ├── SupportedPlatform.kt
        │       │       └── UserPreferences.kt
        │       ├── service/
        │       │   ├── BlockOverlayActivity.kt
        │       │   ├── FloatingOverlayManager.kt
        │       │   ├── PermissionStatusChecker.kt
        │       │   └── ScrollMonitorService.kt
        │       ├── ui/
        │       │   ├── components/
        │       │   │   ├── AvatarBadge.kt
        │       │   │   ├── CircularProgressRing.kt
        │       │   │   ├── MindPulseCard.kt
        │       │   │   ├── NeuroCoreMascot.kt
        │       │   │   └── StatusPill.kt
        │       │   ├── navigation/
        │       │   │   └── MindPulseNavHost.kt
        │       │   ├── screens/
        │       │   │   ├── battles/
        │       │   │   │   ├── BattlesScreen.kt
        │       │   │   │   └── BattlesViewModel.kt
        │       │   │   ├── blocker/
        │       │   │   │   └── BlockOverlayScreen.kt
        │       │   │   ├── dashboard/
        │       │   │   │   ├── DashboardScreen.kt
        │       │   │   │   └── DashboardViewModel.kt
        │       │   │   ├── insights/
        │       │   │   │   ├── InsightsScreen.kt
        │       │   │   │   └── InsightsViewModel.kt
        │       │   │   ├── limits/
        │       │   │   │   ├── LimitsScreen.kt
        │       │   │   │   └── LimitsViewModel.kt
        │       │   │   ├── onboarding/
        │       │   │   │   ├── OnboardingScreen.kt
        │       │   │   │   └── OnboardingViewModel.kt
        │       │   │   ├── permissions/
        │       │   │   │   ├── PermissionsScreen.kt
        │       │   │   │   └── PermissionsViewModel.kt
        │       │   │   └── settings/
        │       │   │       ├── SettingsScreen.kt
        │       │   │       └── SettingsViewModel.kt
        │       │   └── theme/
        │       │       ├── Color.kt
        │       │       ├── Shape.kt
        │       │       ├── Theme.kt
        │       │       └── Type.kt
        │       └── widget/
        │           ├── BrainStateWidget.kt
        │           ├── NeuroCoreBitmapRenderer.kt
        │           ├── ScrollBattleWidget.kt
        │           ├── WidgetStateSnapshot.kt
        │           └── WidgetUpdater.kt
        └── test/java/com/mindpulse/app/
            ├── MetricsCalculatorTest.kt
            ├── NeuroStateTest.kt
            └── ScrollDetectionEngineTest.kt
```

---

## 3. Room Database Schema (`MindPulseDatabase`, v1)

1. **`daily_logs`** (`DailyLogEntity`)
   - `dateKey: String` (`@PrimaryKey`, ISO `YYYY-MM-DD`)
   - `instagramCount: Int`
   - `youtubeCount: Int`
   - `facebookCount: Int`
   - `snapchatCount: Int`
   - `dailyLimitSnapshot: Int`
   - `updatedAtMs: Long`
   - Computed property `totalCount = instagramCount + youtubeCount + facebookCount + snapchatCount`.

2. **`scroll_events`** (`ScrollEventEntity`)
   - `id: Long` (`@PrimaryKey(autoGenerate = true)`)
   - `dateKey: String` (indexed)
   - `platformName: String`
   - `timestampMs: Long`
   - `hourOfDay: Int` (`0..23`)

3. **`friends`** (`FriendEntity`)
   - `id: String` (`@PrimaryKey`)
   - `displayName: String`
   - `avatarName: String`
   - `dailyCount: Int`
   - `dailyLimit: Int`
   - `streakDays: Int`
   - `inviteCode: String`
   - `isPrimaryRival: Boolean`
   - `updatedAtMs: Long`

4. **`detox_windows`** (`DetoxWindowEntity`)
   - `id: String` (`@PrimaryKey`)
   - `title: String`
   - `startMinutes: Int` (`0..1439`)
   - `endMinutes: Int` (`0..1439`, supports overnight ranges when `startMinutes > endMinutes`)
   - `enabled: Boolean`

### DataStore Preferences (`UserPreferencesStore`)
- `onboardingCompleted: Boolean`
- `displayName: String` (default `"Alex"`)
- `avatarId: AvatarId` (default `PRISM`)
- `dailyLimit: Int` (default `40`)
- `hardStopEnabled: Boolean` (default `true`)
- `strictModeEnabled: Boolean` (default `false`)
- `speedBumpInterval: Int` (default `15`, options `0 / 10 / 15 / 20`)
- `floatingPillEnabled: Boolean` (default `true`)
- `themeMode: ThemePreference` (`LIGHT` Neo-Swiss default, `DARK` Slate, `SYSTEM`)
- `freezeUntilMs: Long` (default `0L`)
- `temporaryBypassUntilMs: Long` (default `0L`)
- `inviteCode: String` (deterministic `MIND-XXXX` generated once)
- Per-platform tracking & blocking toggles (`trackInstagram`, `blockInstagram`, `trackYoutube`, `blockYoutube`, `trackFacebook`, `blockFacebook`, `trackSnapchat`, `blockSnapchat`)

---

## 4. Accessibility Scroll-Detection State Machine

`ScrollDetectionEngine` is pure Kotlin, isolated from Android framework APIs for deterministic unit testing, while `ScrollMonitorService` supplies bounded `SurfaceSnapshot` captures (`max 40` BFS nodes from `rootInActiveWindow`).

```text
AccessibilityEvent (TYPE_VIEW_SCROLLED / TYPE_WINDOW_STATE_CHANGED / TYPE_WINDOW_CONTENT_CHANGED)
  │
  ├─► Package not in {Instagram, YouTube, Facebook, Snapchat} ──► Ignore & hide pill
  │
  ├─► Surface Inspection (`isShortFormSurface`)
  │     ├─ Reject if non-feed exclusion tokens present (DM, inbox, chat, search, profile, comments, camera)
  │     ├─ Accept if short-form feed tokens match:
  │     │    • IG: clips_viewer, reels_tray, reel_viewer, clips_video_container, ViewPager2
  │     │    • YT: reel_watch, shorts, reel_recycler, reel_player_page_container
  │     │    • FB: reels_viewer, fb_shorts, reels_feed, video_home_reels
  │     │    • Snap: spotlight, opera_page_view, discover_feed_spotlight
  │     └─ If NOT short-form surface ──► Hide floating pill, leave DMs/Search untouched
  │
  ├─► Block Policy Check (only when platform blocking enabled & bypass expired)
  │     1. Freeze active (`nowMs < freezeUntilMs`) ──► Block(FREEZE)
  │     2. Detox window active (`activeDetoxWindow != null`) ──► Block(DETOX_WINDOW)
  │     3. Cap reached (`hardStopEnabled && todayCount >= dailyLimit`) ──► Block(DAILY_CAP)
  │        ──► Service executes `performGlobalAction(GLOBAL_ACTION_BACK)` + opens `BlockOverlayActivity`
  │
  └─► Scroll Counting (only on `TYPE_VIEW_SCROLLED` when platform tracking enabled)
        ├─ Debounce check: `< 1200ms` since last counted scroll on same platform ──► Ignore
        ├─ Signature dedup: identical `scrollSignature` within `4000ms` ──► Ignore
        ├─ Increment `todayCount` + `platformCount` in Room & refresh Glance widgets
        ├─ Update draggable `FloatingOverlayManager` HUD pill
        └─ Consecutive session counter check: if `consecutiveReels % speedBumpInterval == 0`
              ──► Emit `ScrollDecision.SpeedBump` (5s mindful breathing banner)
```

---

## 5. Glance Widget Update Pipeline

1. Every mutation to scroll logs, daily cap, freeze state, or friend battle scores in `MindPulseRepositoryImpl` invokes `WidgetUpdater.refreshAll()`.
2. `WidgetUpdater` triggers `BrainStateWidget().updateAll(context)` and `ScrollBattleWidget().updateAll(context)`.
3. Inside `provideGlance()`, each widget queries `WidgetStateSnapshotLoader` (reading Room DAOs + `UserPreferencesStore` directly) and renders:
   - **`BrainStateWidget` (2x2 Compact):** `NeuroCoreBitmapRenderer` raster bitmap for current `NeuroState`, bold `count / limit`, streak flame badge, tap-to-open Dashboard (`MainActivity` w/ `EXTRA_START_TAB = "dashboard"`), and 1-tap `RefreshWidgetsAction`.
   - **`ScrollBattleWidget` (4x2 Wide):** Mini NeuroCore badge, status label, visual progress bar, live 1v1 score vs primary rival (`You X vs Rival Y`), tap-to-open Battles (`EXTRA_START_TAB = "battles"`), and 1-tap refresh.
4. From inside **Home** and **Settings**, users can invoke `WidgetUpdater.pinBrainStateWidget()` or `WidgetUpdater.pinScrollBattleWidget()` using `AppWidgetManager.requestPinAppWidget()`.

---

## 6. Screen Navigation Graph

```text
MainActivity (Edge-to-Edge)
  ├─► Start Destination decided from `UserPreferences.onboardingCompleted`:
  │     ├─ false ─► "onboarding" (3-step Flow: 1A Hook -> 1B Cap Slider -> 1C Avatar & Name)
  │     │              └─► "permissions" (Pre-permission Rationale Wizard) ─► "main"
  │     └─ true  ─► "main" (4-Tab Navigation Bar + Settings Route)
  │
  ├─► "main" Scaffold Bottom Tabs:
  │     ├─ Tab 0: "dashboard" (Home Dashboard: Hero Ring, NeuroCore, Pill Toggle, 4-App Strip, Freeze 30m)
  │     ├─ Tab 1: "limits"    (Blocks & Limits: Cap Slider, Hard Stop, Speed Bumps, App Toggles, Detox Windows)
  │     ├─ Tab 2: "battles"   (Scroll Battles: 1v1 Arena, Tug-of-War, Seeded Leaderboard, Challenge Sheet)
  │     └─ Tab 3: "insights"  (Insights: 7-Day Bar Chart, Time & Dopamine Reclaimed, Peak Hour)
  │
  ├─► "settings" (Top bar gear icon from Dashboard)
  │     ├─ Profile & 8-Avatar Picker
  │     ├─ Permission Setup Wizard shortcut ("permissions")
  │     ├─ Home Widgets Preview & 1-Tap Pin (2x2 & 4x2)
  │     ├─ Theme Selector (Neo-Swiss Light / Dark Slate / System)
  │     └─ Developer Tools ("Simulate +5 Reels", "Preview Block Screen", "Reset Today's Count")
  │
  └─► Separate Activity: BlockOverlayActivity (Screen 8)
        ├─ Triggered by ScrollMonitorService or Developer Tools preview
        └─ Shows Fried NeuroCore, reason, "Exit to Home", and friction-gated 12-word bypass
```
