# MindPulse Android — Architecture & Implementation Plan (`v1.3.0`)

## 1. Overview
**MindPulse** is a native Android digital wellbeing application built with 100% Kotlin, Jetpack Compose (Material 3), Clean Architecture + MVVM, Hilt Dependency Injection, Room (`v2`) + DataStore persistence, an `AccessibilityService` scroll detection engine (`ScrollMonitorService`), an animated 3-tab `WindowManager` NeuroCore counter pill (`FloatingOverlayManager` & `BlockOverlayActivity`), `FileProvider` thermal scroll-bill PNG export (`ReceiptBitmapRenderer`), real engagement loops (`EngagementEngine`), and Jetpack Glance home-screen widgets.

Target SDK profile:
- `applicationId`: `com.mindpulse.app`
- `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`
- `versionCode = 4`, `versionName = "1.3.0"`

---

## 2. Persistence & Zero-Demo-Data Model (`MindPulseDatabase` v2)

1. **`daily_logs` (`DailyLogEntity`)**: `dateKey` (`PK`), `instagramCount`, `youtubeCount`, `facebookCount`, `snapchatCount`, `dailyLimitSnapshot`, `updatedAtMs`.
2. **`scroll_events` (`ScrollEventEntity`)**: `id`, `dateKey` (indexed), `platformName`, `timestampMs`, `hourOfDay` (`0..23`).
3. **`friends` (`FriendEntity`)**: `id` (`PK`), `displayName`, `avatarName`, `dailyCount`, `dailyLimit`, `streakDays`, `inviteCode`, `isPrimaryRival`, `updatedAtMs`.
4. **`detox_windows` (`DetoxWindowEntity`)**: `id` (`PK`), `title`, `startMinutes`, `endMinutes`, `enabled`.
5. **`focus_sessions` (`FocusSessionEntity`)**: `id` (`PK`), `dateKey`, `durationMinutes`, `completedAtMs`.
6. **DataStore Preferences (`UserPreferencesStore`)**: `daily_limit`, `hard_stop_enabled`, `strict_mode_enabled`, `speed_bump_interval`, `floating_pill_enabled`, `pill_hidden_until_ms` (`1h`/`24h` snooze), `pill_reminders_enabled`, `tomorrow_lock_date_key` (`YYYY-MM-DD` pre-commitment lock), `urge_resets_completed`, `detection_sensitivity`, `count_first_reel_on_open`, `invite_code`, per-app tracking & blocking flags, and Focus/Freeze timers.

- **Zero Demo Data:** `DatabaseSeeder` creates ZERO demo friends and ZERO fake past-day logs. Fresh installs begin at `0` reels and `Lv.1 Attention Rookie (0 XP)`.
- **Midnight Rollover:** `MindPulseRepositoryImpl` uses a 30s `currentDateKeyFlow` + `flatMapLatest` so metrics roll over automatically at midnight.

---

## 3. Scroll Detection Engine v3 & Tomorrow Lock (`BlockReason.TOMORROW_LOCK`)

- **`ScrollMonitorService`:** Verifies `rootInActiveWindow?.packageName` matches `event.packageName` and a `SupportedPlatform`; runs a 1.2s foreground watchdog while the live orb is visible; enforces policy priority **`Freeze > Focus Session > Tomorrow Lock > Detox Window > Daily Cap`**.
- **`ScrollDetectionEngine` v3:** Strict fullscreen player/viewer gate rejecting home feeds and non-feed tabs, full-screen vertical pager bounds checks, settled adapter transition tracking, accumulated full-page vertical delta fallback, and `BlockReason.TOMORROW_LOCK`.

---

## 4. Animated Floating Pill, Micro-Reminder Thought Bubbles & 3-Tab Hub (`FloatingOverlayManager`)

- **Zero-Leak Tracking:** Tracks pill, popup hub, speed-bump banners, and reminder speech bubbles inside separate `LinkedHashSet<View>` collections and cancels `idlePulseAnimator` cleanly on detach.
- **Animations & Micro-Reminders:**
  - Continuous gentle idle breathing (`1.0f -> 1.045f`, plus subtle fatigue shiver when `CRACKING`/`FRIED`) and squish-bounce increment pop.
  - Animated obsidian thought bubbles (`EngagementEngine.pickPillReminder`) slide in below the pill on milestones (every 5 reels, 40%/75%/90%/100% thresholds, rival overtakes, and late-night scrolling) and open the **Receipt** tab when tapped.
- **Tap Pill -> 3-Tab Interactive Hub (`Metrics | Receipt | Battles`):**
  - **`Metrics`:** Live 2×2 Metrics Matrix (`Watch Time`, `Focus Score`, `Yearly Pace`, `Streak`), 4-platform breakdown strip, 1-tap `Freeze 30m`, quick `Hide: [1 hr] [24 hr]`, and `Open MindPulse` / `Open Insights`.
  - **`Receipt`:** Serrated thermal cream paper bill (`SerratedReceiptLayout`) with dashed rules, per-platform reel counts & watch times, `TOTAL`, annual time cost projection (`"That's X days a year."`), `"NO REFUNDS."`, tilted dynamic rubber stamp (`SHARP MIND`, `SCROLL TAX`, `DOOMSCROLL ALERT`, `CERTIFIED SCROLLROT`), **`Lock reels from tomorrow`**, and **`Share my bill`** PNG export via `FileProvider`.
  - **`Battles`:** Real ranked 1v1 leaderboard (`You` + Room friends + clean Invite CTAs).
- **Long-Press Pill:** Opens the focused dark bottom sheet to snooze the floating pill for `1 hr` or `24 hr`.

---

## 5. Engaging In-App Hooks (`EngagementEngine`, `DashboardScreen`, `InsightsScreen`, `LimitsScreen`)

- **`DashboardScreen` 2×2 Tactile Quick Grid:** `Focus Timer`, `Freeze 30m`, `Today's Bill` (in-app thermal receipt modal + PNG share), and `60s Reset` (animated 4s Inhale / 4s Hold / 4s Exhale urge-breathing dialog granting `+20 XP`).
- **Focus Rank, Daily Quests & Milestone Badges:** Real progression (`Lv.1–Lv.5`), 4 daily quests, and 6 unlockable milestone badges driven solely by real local records.
- **`LimitsScreen` & `InsightsScreen`:** Toggles for **Lock Reels From Tomorrow** and **Floating Pill Reminder Bubbles**, plus one-tap **Share Bill** PNG export on Insights.
