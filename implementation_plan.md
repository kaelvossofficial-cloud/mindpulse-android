# MindPulse Android — Architecture & Implementation Plan (`v1.2.0`)

## 1. Overview
**MindPulse** is a native Android digital wellbeing application built with 100% Kotlin, Jetpack Compose (Material 3), Clean Architecture + MVVM, Hilt Dependency Injection, Room (`v2`) + DataStore persistence, an `AccessibilityService` scroll detection engine (`ScrollMonitorService`), an interactive `WindowManager` NeuroCore counter pill (`FloatingOverlayManager` & `BlockOverlayActivity`), and Jetpack Glance home-screen widgets featuring custom bitmaps for both NeuroCore and cute companion avatars.

Target SDK profile:
- `applicationId`: `com.mindpulse.app`
- `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`
- `versionCode = 3`, `versionName = "1.2.0"`

---

## 2. Persistence & Zero-Demo-Data Model (`MindPulseDatabase` v2)

1. **`daily_logs` (`DailyLogEntity`)**: `dateKey` (`PK`), `instagramCount`, `youtubeCount`, `facebookCount`, `snapchatCount`, `dailyLimitSnapshot`, `updatedAtMs`.
2. **`scroll_events` (`ScrollEventEntity`)**: `id`, `dateKey` (indexed), `platformName`, `timestampMs`, `hourOfDay` (`0..23`).
3. **`friends` (`FriendEntity`)**: `id` (`PK`), `displayName`, `avatarName`, `dailyCount`, `dailyLimit`, `streakDays`, `inviteCode`, `isPrimaryRival`, `updatedAtMs`.
4. **`detox_windows` (`DetoxWindowEntity`)**: `id` (`PK`), `title`, `startMinutes`, `endMinutes`, `enabled`.
5. **`focus_sessions` (`FocusSessionEntity`)**: `id` (`PK`), `dateKey`, `durationMinutes`, `completedAtMs`.
6. **DataStore Preferences (`UserPreferencesStore`)**: `daily_limit`, `hard_stop_enabled`, `strict_mode_enabled`, `speed_bump_interval`, `floating_pill_enabled`, **`pill_hidden_until_ms` (`1h`/`24h` pill snooze timestamp)**, `detection_sensitivity`, `count_first_reel_on_open`, `invite_code`, per-app tracking & blocking flags, and Focus/Freeze timers.

- **Zero Demo Data:** `DatabaseSeeder` creates ZERO demo friends and ZERO fake past-day logs. Only two disabled Detox Window presets (`Deep Study`, `Sleep Guard`) and an empty today row (`0` reels) are ensured.
- **Midnight Rollover:** `MindPulseRepositoryImpl` uses `currentDateKeyFlow` (`30s` tick + `distinctUntilChanged()`) with `flatMapLatest` so metrics roll over seamlessly at midnight.

---

## 3. Scroll Detection Engine v3 & Foreground Isolation

- **`SupportedPlatform`:**
  - `positiveTokens` strictly restricted to fullscreen player/viewer view IDs (`clips_viewer`, `clips_video_container`, `reel_watch`, `reel_recycler`, `reel_player_page_container`, `reels_viewer`, `fb_shorts_viewer`, `spotlight_player`, `spotlight_opera`), explicitly excluding generic home-screen shelf/tab tokens (`"shorts"`, `"shorts_pivot"`, `"reels"`, `"reels_tray"`, `"clips_tab"`).
  - Structural fallback for obfuscated/Litho UI trees strictly requires `hasFullScreenVerticalFeed = true`, non-home `selectedTabLabel`, and multi-action fullscreen player chrome cues.
- **`ScrollMonitorService`:**
  - Verifies `rootInActiveWindow?.packageName` matches `event.packageName` and a `SupportedPlatform`; immediately dismisses live pill overlays (`dismissLiveOverlays()`) and calls `detectionEngine.onLeftPlatform()` on ANY non-target package transition (launcher, Settings, home feeds).
  - Runs a lightweight 1.2s foreground watchdog coroutine while the live pill is visible to guarantee the pill never lingers on the Android Home Screen after gesture/launcher transitions.
  - Bounds-checks scroll event sources (`isVisibleToUser` BFS traversal + `getBoundsInScreen` height `>= 50%`, width `>= 70%`) to reject `SeekBar`, marquee `TextView`, comments, and horizontal carousels.
- **`ScrollDetectionEngine` v3:**
  - Removes blind container fallback (`allowContentFallback`) that previously caused runaway counting while watching a single reel.
  - Verifies genuine reel transitions via:
    1. **Fresh Entry Clip #1** (`>= 15s` away, optional).
    2. **Settled Adapter Indices** (`fromIndex == toIndex` transition with bounce-back guard + no double-count on mid-swipe `(0,1)` frames).
    3. **Accumulated Full-Page Vertical Delta** (`max(380px, 35% screenHeight)` within `450ms`).
    4. **Post-Scroll Clip Identity Transition** (strictly gated inside post-scroll window when indices & deltas are absent and current scroll hasn't already counted).
  - Stationary `CONTENT_CHANGED`, timer ticks, and repeated index settle echoes are never counted.
  - Block priority: `Freeze > Focus Session > Detox Window > Daily Cap Hard Stop`.

---

## 4. Zero-Leak Floating Pill Orb & Interactive Controls (`FloatingOverlayManager`)

- **Zero-Leak WindowManager View Tracking:** Maintains `trackedPillViews`, `trackedPopupViews`, and `trackedBannerViews` `LinkedHashSet<View>` collections on the main thread and always removes views unconditionally via `removeViewImmediate()`, preventing orphan view leaks during async `ViewRootImpl` attachment.
- **Compact NeuroCore Orb + Count Badge:** `62dp × 72dp` free-draggable overlay featuring a dark frosted NeuroCore mascot orb (`42dp` dynamic fatigue artwork) topped over an overlapping warm-alabaster tabular count pill, popping smoothly on increment.
- **Tap Pill → Live Competition & Controls Modal:**
  - Dark obsidian card displaying `"MindPulse"`, live neuro state/count chip, ranked leaderboard (`You` + real Room friends sorted lowest-first; clean `Invite` CTA rows when fewer than 3 friends exist), quick `Hide reel counter for: [1 hr] [24 hr]` snooze buttons, and `Open MindPulse` / `Open Battles` actions. Back key & scrim tap dismiss cleanly.
- **Long-Press Pill → Focused Hide Sheet (`1 hr` / `24 hr`):**
  - Dark bottom sheet allowing one-tap `1 hr` or `24 hr` counter hiding while reel counting continues silently in the background (`UserPreferences.isPillVisibleAt(nowMs)`), plus instant resume from the Dashboard (`"Show Pill Now"`).

---

## 5. Multi-Range Analytics & Glance Widgets

- **`InsightsScreen` / `InsightsViewModel`:** `Today` (24h), `7D`, `28D` + heatmap, `So Far` cumulative + milestones, and `Hourly Activity Report` built strictly from real local data.
- **Glance Widgets (`BrainStateWidget` 2x2 & `ScrollBattleWidget` 4x2):** Rendered with `NeuroCoreBitmapRenderer` + `AvatarBitmapRenderer` (8 cute character bitmaps), Focus Score, watch time, and segmented progress bars.
