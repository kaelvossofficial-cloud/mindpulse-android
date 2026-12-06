package com.mindpulse.app

import com.mindpulse.app.domain.engine.ScrollDetectionEngine
import com.mindpulse.app.domain.engine.SnapshotEventType
import com.mindpulse.app.domain.engine.SurfaceSnapshot
import com.mindpulse.app.domain.model.BlockReason
import com.mindpulse.app.domain.model.DetectionSensitivity
import com.mindpulse.app.domain.model.DetoxWindow
import com.mindpulse.app.domain.model.ScrollDecision
import com.mindpulse.app.domain.model.SupportedPlatform
import com.mindpulse.app.domain.model.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollDetectionEngineTest {

    @Test
    fun `instagram reels view container counts while persistent nav tabs do not reject reels and true DMs are ignored`() {
        val engine = ScrollDetectionEngine()
        val prefs = UserPreferences(dailyLimit = 40, countFirstReelOnOpen = false)

        val dmSnapshot = SurfaceSnapshot(
            packageName = SupportedPlatform.INSTAGRAM.packageName,
            className = "androidx.recyclerview.widget.RecyclerView",
            viewIds = listOf("com.instagram.android:id/direct_inbox_list"),
            eventType = SnapshotEventType.SCROLLED
        )
        assertEquals(
            ScrollDecision.Ignore,
            engine.processEvent(dmSnapshot, 1_000L, prefs, 5, null)
        )

        // Persistent bottom nav tab ID alongside clips_viewer must NOT falsely exclude Reels
        val reelsWithNavTab = SurfaceSnapshot(
            packageName = SupportedPlatform.INSTAGRAM.packageName,
            className = "androidx.viewpager2.widget.ViewPager2",
            viewIds = listOf(
                "com.instagram.android:id/clips_viewer_view_pager",
                "com.instagram.android:id/profile_tab"
            ),
            fromIndex = 0,
            toIndex = 0,
            eventType = SnapshotEventType.SCROLLED
        )
        val firstDecision = engine.processEvent(reelsWithNavTab, 2_000L, prefs, 5, null)
        assertEquals(ScrollDecision.Allow(SupportedPlatform.INSTAGRAM, incremented = true), firstDecision)

        // Index transition counts even at 500ms (>= 450ms guard)
        val nextIndexReel = reelsWithNavTab.copy(fromIndex = 1, toIndex = 1)
        val secondDecision = engine.processEvent(nextIndexReel, 2_500L, prefs, 6, null)
        assertEquals(ScrollDecision.Allow(SupportedPlatform.INSTAGRAM, incremented = true), secondDecision)

        // Rapid duplicate inside 450ms is debounced
        val rapidSameIndex = engine.processEvent(
            nextIndexReel,
            nowMs = 2_700L,
            preferences = prefs,
            todayTotalCount = 7,
            activeDetoxWindow = null
        )
        assertEquals(ScrollDecision.Allow(SupportedPlatform.INSTAGRAM, incremented = false), rapidSameIndex)
    }

    @Test
    fun `youtube shorts persistent comments button does not block counting and deltaY fallback counts`() {
        val engine = ScrollDetectionEngine()
        val prefs = UserPreferences(
            dailyLimit = 40,
            detectionSensitivity = DetectionSensitivity.BALANCED,
            countFirstReelOnOpen = true
        )

        // First reel counted immediately on opening Shorts
        val ytShortsEntry = SurfaceSnapshot(
            packageName = SupportedPlatform.YOUTUBE.packageName,
            className = "androidx.recyclerview.widget.RecyclerView",
            viewIds = listOf(
                "com.google.android.youtube:id/reel_watch_fragment_root",
                "com.google.android.youtube:id/comments_entry_point",
                "com.google.android.youtube:id/subscriptions_tab"
            ),
            eventType = SnapshotEventType.WINDOW_STATE
        )
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.YOUTUBE, incremented = true),
            engine.processEvent(ytShortsEntry, 1_000L, prefs, 0, null)
        )

        // Vertical scroll delta > 120px after 750ms debounce counts even when indices are -1
        val ytSwipe = ytShortsEntry.copy(
            scrollDeltaY = 820,
            eventType = SnapshotEventType.SCROLLED
        )
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.YOUTUBE, incremented = true),
            engine.processEvent(ytSwipe, 1_900L, prefs, 1, null)
        )

        // Fingerprint change after debounce counts when indices & deltas are unavailable
        val ytFingerprintSwipe = ytShortsEntry.copy(
            scrollDeltaY = 0,
            contentFingerprint = 987654,
            eventType = SnapshotEventType.SCROLLED
        )
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.YOUTUBE, incremented = true),
            engine.processEvent(ytFingerprintSwipe, 2_800L, prefs, 2, null)
        )
    }

    @Test
    fun `sensitivity debounce controls relaxed vs strict cadence`() {
        val engine = ScrollDetectionEngine()
        val relaxedPrefs = UserPreferences(
            dailyLimit = 40,
            detectionSensitivity = DetectionSensitivity.RELAXED,
            countFirstReelOnOpen = false
        )
        val fbReels = SurfaceSnapshot(
            packageName = SupportedPlatform.FACEBOOK.packageName,
            className = "androidx.viewpager2.widget.ViewPager2",
            viewIds = listOf("com.facebook.katana:id/reels_viewer_pager"),
            scrollDeltaY = 500,
            eventType = SnapshotEventType.SCROLLED
        )

        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.FACEBOOK, incremented = true),
            engine.processEvent(fbReels, 1_000L, relaxedPrefs, 0, null)
        )
        // 900ms < 1200ms relaxed debounce -> not incremented
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.FACEBOOK, incremented = false),
            engine.processEvent(fbReels, 1_900L, relaxedPrefs, 1, null)
        )
        // Strict sensitivity (450ms) allows counting at 1900ms
        val strictPrefs = relaxedPrefs.copy(detectionSensitivity = DetectionSensitivity.STRICT)
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.FACEBOOK, incremented = true),
            engine.processEvent(fbReels, 1_950L, strictPrefs, 1, null)
        )
    }

    @Test
    fun `block priority enforces freeze focus session detox window and daily cap`() {
        val engine = ScrollDetectionEngine()
        val reels = SurfaceSnapshot(
            packageName = SupportedPlatform.INSTAGRAM.packageName,
            viewIds = listOf("com.instagram.android:id/clips_viewer_view_pager"),
            eventType = SnapshotEventType.SCROLLED
        )

        val frozenPrefs = UserPreferences(dailyLimit = 40, freezeUntilMs = 10_000L)
        assertEquals(
            ScrollDecision.Block(SupportedPlatform.INSTAGRAM, BlockReason.FREEZE_ACTIVE),
            engine.processEvent(reels, 5_000L, frozenPrefs, 3, null)
        )

        val focusPrefs = UserPreferences(dailyLimit = 40, activeFocusUntilMs = 10_000L)
        assertEquals(
            ScrollDecision.Block(SupportedPlatform.INSTAGRAM, BlockReason.FOCUS_SESSION),
            engine.processEvent(reels, 5_000L, focusPrefs, 3, null)
        )

        val detoxWindow = DetoxWindow("w1", "Sleep Guard", 22 * 60 + 30, 7 * 60, true)
        val normalPrefs = UserPreferences(dailyLimit = 40)
        assertEquals(
            ScrollDecision.Block(SupportedPlatform.INSTAGRAM, BlockReason.DETOX_WINDOW),
            engine.processEvent(reels, 5_000L, normalPrefs, 3, detoxWindow)
        )

        val cappedDecision = engine.processEvent(reels, 5_000L, normalPrefs, 40, null)
        assertEquals(
            ScrollDecision.Block(SupportedPlatform.INSTAGRAM, BlockReason.DAILY_CAP),
            cappedDecision
        )
    }

    @Test
    fun `speed bump triggers on every N consecutive reels`() {
        val engine = ScrollDetectionEngine()
        val prefs = UserPreferences(
            dailyLimit = 50,
            speedBumpInterval = 3,
            detectionSensitivity = DetectionSensitivity.STRICT,
            countFirstReelOnOpen = false
        )
        val snapSpotlight = SurfaceSnapshot(
            packageName = SupportedPlatform.SNAPCHAT.packageName,
            className = "androidx.viewpager2.widget.ViewPager2",
            viewIds = listOf("com.snapchat.android:id/spotlight_player_container"),
            eventType = SnapshotEventType.SCROLLED
        )

        val d1 = engine.processEvent(snapSpotlight.copy(fromIndex = 0), 1_000L, prefs, 0, null)
        val d2 = engine.processEvent(snapSpotlight.copy(fromIndex = 1), 2_000L, prefs, 1, null)
        val d3 = engine.processEvent(snapSpotlight.copy(fromIndex = 2), 3_000L, prefs, 2, null)

        assertTrue(d1 is ScrollDecision.Allow)
        assertTrue(d2 is ScrollDecision.Allow)
        assertEquals(ScrollDecision.SpeedBump(SupportedPlatform.SNAPCHAT, 3), d3)
    }
}
