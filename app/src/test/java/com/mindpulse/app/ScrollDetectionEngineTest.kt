package com.mindpulse.app

import com.mindpulse.app.domain.engine.ScrollDetectionEngine
import com.mindpulse.app.domain.engine.SurfaceSnapshot
import com.mindpulse.app.domain.model.BlockReason
import com.mindpulse.app.domain.model.DetoxWindow
import com.mindpulse.app.domain.model.ScrollDecision
import com.mindpulse.app.domain.model.SupportedPlatform
import com.mindpulse.app.domain.model.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollDetectionEngineTest {

    @Test
    fun `instagram reels view container increments once and rejects dm inbox`() {
        val engine = ScrollDetectionEngine()
        val prefs = UserPreferences(dailyLimit = 40)

        val dmSnapshot = SurfaceSnapshot(
            packageName = SupportedPlatform.INSTAGRAM.packageName,
            className = "androidx.recyclerview.widget.RecyclerView",
            viewIds = listOf("com.instagram.android:id/direct_inbox_list"),
            isScrollEvent = true
        )
        assertEquals(
            ScrollDecision.Ignore,
            engine.processEvent(dmSnapshot, 1_000L, prefs, 5, null)
        )

        val reelsSnapshot = SurfaceSnapshot(
            packageName = SupportedPlatform.INSTAGRAM.packageName,
            className = "androidx.viewpager2.widget.ViewPager2",
            viewIds = listOf("com.instagram.android:id/clips_viewer_view_pager"),
            scrollSignature = 101,
            isScrollEvent = true
        )
        val firstDecision = engine.processEvent(reelsSnapshot, 2_000L, prefs, 5, null)
        assertEquals(ScrollDecision.Allow(SupportedPlatform.INSTAGRAM, incremented = true), firstDecision)

        // Rapid scroll inside 1200ms debounce must not double count
        val debounced = engine.processEvent(
            reelsSnapshot.copy(scrollSignature = 102),
            nowMs = 2_500L,
            preferences = prefs,
            todayTotalCount = 6,
            activeDetoxWindow = null
        )
        assertEquals(ScrollDecision.Allow(SupportedPlatform.INSTAGRAM, incremented = false), debounced)

        // Same scroll signature inside 4000ms must not double count
        val deduped = engine.processEvent(
            reelsSnapshot,
            nowMs = 3_600L,
            preferences = prefs,
            todayTotalCount = 6,
            activeDetoxWindow = null
        )
        assertEquals(ScrollDecision.Allow(SupportedPlatform.INSTAGRAM, incremented = false), deduped)

        // New reel after 1200ms with new signature increments cleanly
        val secondReel = engine.processEvent(
            reelsSnapshot.copy(scrollSignature = 103),
            nowMs = 3_800L,
            preferences = prefs,
            todayTotalCount = 6,
            activeDetoxWindow = null
        )
        assertEquals(ScrollDecision.Allow(SupportedPlatform.INSTAGRAM, incremented = true), secondReel)
    }

    @Test
    fun `youtube facebook and snapchat short feeds are detected while regular views are ignored`() {
        val engine = ScrollDetectionEngine()
        val prefs = UserPreferences(dailyLimit = 40)

        val ytShorts = SurfaceSnapshot(
            packageName = SupportedPlatform.YOUTUBE.packageName,
            viewIds = listOf("com.google.android.youtube:id/reel_watch_fragment_root"),
            scrollSignature = 21,
            isScrollEvent = true
        )
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.YOUTUBE, incremented = true),
            engine.processEvent(ytShorts, 5_000L, prefs, 0, null)
        )

        val fbReels = SurfaceSnapshot(
            packageName = SupportedPlatform.FACEBOOK.packageName,
            viewIds = listOf("com.facebook.katana:id/reels_viewer_pager"),
            scrollSignature = 31,
            isScrollEvent = true
        )
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.FACEBOOK, incremented = true),
            engine.processEvent(fbReels, 7_000L, prefs, 1, null)
        )

        val snapSpotlight = SurfaceSnapshot(
            packageName = SupportedPlatform.SNAPCHAT.packageName,
            viewIds = listOf("com.snapchat.android:id/spotlight_player_container"),
            scrollSignature = 41,
            isScrollEvent = true
        )
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.SNAPCHAT, incremented = true),
            engine.processEvent(snapSpotlight, 9_000L, prefs, 2, null)
        )

        val snapChat = SurfaceSnapshot(
            packageName = SupportedPlatform.SNAPCHAT.packageName,
            viewIds = listOf("com.snapchat.android:id/chat_input_bar", "spotlight"),
            scrollSignature = 42,
            isScrollEvent = true
        )
        assertEquals(
            ScrollDecision.Ignore,
            engine.processEvent(snapChat, 11_000L, prefs, 3, null)
        )
    }

    @Test
    fun `block priority enforces freeze detox window and daily cap over allow`() {
        val engine = ScrollDetectionEngine()
        val reels = SurfaceSnapshot(
            packageName = SupportedPlatform.INSTAGRAM.packageName,
            viewIds = listOf("com.instagram.android:id/clips_viewer_view_pager"),
            scrollSignature = 77,
            isScrollEvent = true
        )

        val frozenPrefs = UserPreferences(dailyLimit = 40, freezeUntilMs = 10_000L)
        assertEquals(
            ScrollDecision.Block(SupportedPlatform.INSTAGRAM, BlockReason.FREEZE_ACTIVE),
            engine.processEvent(reels, 5_000L, frozenPrefs, 3, null)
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
        val engine = ScrollDetectionEngine(debounceIntervalMs = 100L)
        val prefs = UserPreferences(dailyLimit = 50, speedBumpInterval = 3)
        val ytShorts = SurfaceSnapshot(
            packageName = SupportedPlatform.YOUTUBE.packageName,
            viewIds = listOf("com.google.android.youtube:id/reel_watch_fragment_root"),
            isScrollEvent = true
        )

        val d1 = engine.processEvent(ytShorts.copy(scrollSignature = 1), 1_000L, prefs, 0, null)
        val d2 = engine.processEvent(ytShorts.copy(scrollSignature = 2), 2_000L, prefs, 1, null)
        val d3 = engine.processEvent(ytShorts.copy(scrollSignature = 3), 3_000L, prefs, 2, null)

        assertTrue(d1 is ScrollDecision.Allow)
        assertTrue(d2 is ScrollDecision.Allow)
        assertEquals(ScrollDecision.SpeedBump(SupportedPlatform.YOUTUBE, 3), d3)
    }
}
