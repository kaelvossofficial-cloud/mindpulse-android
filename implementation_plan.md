# MindPulse Android — Architecture & Implementation Plan (`v1.1.0`)

## 1. Overview
**MindPulse** is a native Android digital wellbeing application built with 100% Kotlin, Jetpack Compose (Material 3), Clean Architecture + MVVM, Hilt Dependency Injection, Room (`v2`) + DataStore persistence, a multi-signal `AccessibilityService` scroll engine (`ScrollMonitorService`), an edge-snapping `WindowManager` counter pill & limit blocker (`FloatingOverlayManager` & `BlockOverlayActivity`), and Jetpack Glance home-screen widgets featuring custom bitmaps for both NeuroCore and cute companion avatars.

Target SDK profile:
- `applicationId`: `com.mindpulse.app`
- `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`
- `versionCode = 2`, `versionName = "1.1.0"`

---

## 2. Persistence & Zero-Demo-Data Model (`MindPulseDatabase` v2)

1. **`daily_logs` (`DailyLogEntity`)**: `dateKey` (`PK`), `instagramCount`, `youtubeCount`, `facebookCount`, `snapchatCount`, `dailyLimitSnapshot`, `updatedAtMs`.
2. **`scroll_events` (`ScrollEventEntity`)**: `id`, `dateKey` (indexed), `platformName`, `timestampMs`, `hourOfDay` (`0..23`).
3. **`friends` (`FriendEntity`)**: `id` (`PK`), `displayName`, `avatarName`, `dailyCount`, `dailyLimit`, `streakDays`, `inviteCode`, `isPrimaryRival`, `updatedAtMs`.
4. **`detox_windows` (`DetoxWindowEntity`)**: `id` (`PK`), `title`, `startMinutes`, `endMinutes`, `enabled`.
5. **`focus_sessions` (`FocusSessionEntity`)**: `id` (`PK`), `dateKey`, `durationMinutes`, `completedAtMs`.

- **Zero Demo Data:** `DatabaseSeeder` creates ZERO demo friends and ZERO fake past-day logs. Only two disabled Detox Window presets (`Deep Study`, `Sleep Guard`) and an empty today row (`0` reels) are ensured. `MIGRATION_1_2` creates `focus_sessions` and cleans any legacy `v1.0.0` seeded demo rows on upgrade.
- **Midnight Rollover:** `MindPulseRepositoryImpl` uses a `currentDateKeyFlow` (`30s` tick + `distinctUntilChanged()`) with `flatMapLatest` so `todaySummary`, `todayEvents`, `recentSevenDays`, and `recentTwentyEightDays` roll over seamlessly at midnight.

---

## 3. Multi-Signal Scroll Detection Engine v2 & Unbreakable Floating Pill

- **`ScrollMonitorService`:**
  - Ignores `com.android.systemui`, IME keyboards, and `com.mindpulse.app` so notifications/overlays never tear down the pill.
  - Scans both `event.source` (+ 4 ancestors) and `rootInActiveWindow` BFS (`120` nodes) and maintains an optimistic `AtomicInteger` count so rapid swipes never stutter backward.
  - Updates `EngineDiagnosticsBus` for live telemetry in Settings.
  - Schedules a `1.4s–1.8s` grace hide inside target apps (`scheduleHidePill`) and hides immediately when switching to another app (`TYPE_WINDOW_STATE_CHANGED`).
- **`ScrollDetectionEngine`:**
  - Multi-signal counting: (1) Adapter index transition (`fromIndex`/`toIndex`, `450ms` guard), (2) Vertical scroll delta (`>= 120px`, sensitivity debounce), (3) Visible content fingerprint change, (4) `ViewPager`/`RecyclerView` scroll fallback, and (5) Optional first-reel-on-open (`>= 15s` away).
  - Persistent bottom nav tabs (`profile_tab`, `subscriptions_tab`, `library_tab`, `notifications_tab`) and Shorts action buttons (`comments_entry_point`) are NOT excluded; true full-screen DMs/chat/search remain excluded.
  - Block priority: `Freeze > Focus Session > Detox Window > Daily Cap Hard Stop`.
- **`FloatingOverlayManager`:**
  - Persists dragged `(x, y)` coordinates across hide/show cycles, snaps smoothly to nearest horizontal screen edge on release (`ValueAnimator`), maintains `104dp` minimum width with single-line `tnum` readout, renders an embedded state-colored bottom progress bar, and animates a crisp scale pop (`1.12x`) on each reel increment.

---

## 4. Real Multi-Range Analytics & Glance Widgets

- **`InsightsScreen` / `InsightsViewModel`:**
  - `Today`: 24-hour interactive bar chart + per-hour breakdown.
  - `7D`: 7-day trend chart with dashed daily goal line + day inspector.
  - `28D`: 28-day bar chart + 4×7 consistency heatmap calendar grid.
  - `So Far`: All-time cumulative trend + lifetime milestones (`Best Streak`, `Focus Sessions`, `Days Tracked`).
  - `Hourly Activity Report`: 4 time-of-day blocks (`Morning`, `Afternoon`, `Evening`, `Night`), real peak hour (`"No scrolls yet"` when empty), and platform share bars.
- **Glance Widgets (`BrainStateWidget` 2x2 & `ScrollBattleWidget` 4x2):**
  - Rendered with `NeuroCoreBitmapRenderer` + `AvatarBitmapRenderer` (8 cute character bitmaps), Focus Score, watch time, segmented progress bars, and zero-demo-rival fallback state.
