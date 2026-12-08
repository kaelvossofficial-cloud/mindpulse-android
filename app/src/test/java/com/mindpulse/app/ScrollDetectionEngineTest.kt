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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollDetectionEngineTest {

    @Test
    fun `home screens and non-feed tabs on youtube instagram facebook snapchat are strictly ignored`() {
        val engine = ScrollDetectionEngine()
        val prefs = UserPreferences(dailyLimit = 40, countFirstReelOnOpen = true)

        // YouTube Home with Shorts horizontal shelf & unselected Shorts bottom tab
        val ytHome = SurfaceSnapshot(
            packageName = SupportedPlatform.YOUTUBE.packageName,
            className = "androidx.recyclerview.widget.RecyclerView",
            viewIds = listOf(
                "com.google.android.youtube:id/results",
                "com.google.android.youtube:id/shorts_pivot"
            ),
            contentHints = listOf("Home", "Subscriptions", "Shorts", "Shorts", "Deploy a Website"),
            selectedTabLabel = "Home",
            hasFullScreenVerticalFeed = true,
            isFeedScrollSource = true,
            scrollDeltaY = 850,
            eventType = SnapshotEventType.SCROLLED
        )
        assertEquals(ScrollDecision.Ignore, engine.processEvent(ytHome, 1_000L, prefs, 0, null))

        // Instagram Home feed with Stories/Reels tray and unselected Reels tab
        val igHome = SurfaceSnapshot(
            packageName = SupportedPlatform.INSTAGRAM.packageName,
            className = "androidx.recyclerview.widget.RecyclerView",
            viewIds = listOf(
                "com.instagram.android:id/reels_tray",
                "com.instagram.android:id/clips_tab"
            ),
            contentHints = listOf("Home", "Search", "Reels", "Your Story"),
            selectedTabLabel = "Home",
            hasFullScreenVerticalFeed = true,
            isFeedScrollSource = true,
            scrollDeltaY = 900,
            eventType = SnapshotEventType.SCROLLED
        )
        assertEquals(ScrollDecision.Ignore, engine.processEvent(igHome, 2_000L, prefs, 0, null))

        // Facebook Home feed with What's on your mind and horizontal Reels strip
        val fbHome = SurfaceSnapshot(
            packageName = SupportedPlatform.FACEBOOK.packageName,
            className = "androidx.recyclerview.widget.RecyclerView",
            viewIds = listOf("com.facebook.katana:id/news_feed_recycler_view"),
            contentHints = listOf("What's on your mind?", "Reels", "Create story"),
            selectedTabLabel = "Home",
            hasFullScreenVerticalFeed = true,
            isFeedScrollSource = true,
            scrollDeltaY = 900,
            eventType = SnapshotEventType.SCROLLED
        )
        assertEquals(ScrollDecision.Ignore, engine.processEvent(fbHome, 3_000L, prefs, 0, null))

        // Snapchat Camera/Chat screen showing Spotlight tab label
        val snapChat = SurfaceSnapshot(
            packageName = SupportedPlatform.SNAPCHAT.packageName,
            className = "android.widget.FrameLayout",
            viewIds = listOf("com.snapchat.android:id/camera_capture_button"),
            contentHints = listOf("Chat", "Stories", "Spotlight"),
            selectedTabLabel = "Chat",
            hasFullScreenVerticalFeed = false,
            eventType = SnapshotEventType.WINDOW_STATE
        )
        assertEquals(ScrollDecision.Ignore, engine.processEvent(snapChat, 4_000L, prefs, 0, null))
    }

    @Test
    fun `regression stationary watching never overcounts from content changes seekbar or repeated echoes`() {
        val engine = ScrollDetectionEngine()
        val prefs = UserPreferences(
            dailyLimit = 40,
            detectionSensitivity = DetectionSensitivity.STRICT,
            countFirstReelOnOpen = true
        )

        val ytShorts = SurfaceSnapshot(
            packageName = SupportedPlatform.YOUTUBE.packageName,
            className = "androidx.recyclerview.widget.RecyclerView",
            viewIds = listOf(
                "com.google.android.youtube:id/reel_watch_fragment_root",
                "com.google.android.youtube:id/reel_recycler"
            ),
            contentHints = listOf("Shorts", "@creator_one", "Like", "Comment"),
            hasFullScreenVerticalFeed = true,
            isFeedScrollSource = true,
            fromIndex = 0,
            toIndex = 0,
            clipIdentity = "@creator_one|Morning routine",
            eventType = SnapshotEventType.WINDOW_STATE
        )

        // Entry counts clip #1
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.YOUTUBE, incremented = true),
            engine.processEvent(ytShorts, 1_000L, prefs, 0, null)
        )

        // Simulate 20 seconds of watching that ONE single clip:
        // 25 stationary CONTENT_CHANGED ticks, SeekBar/marquee SCROLLED, horizontal swipe, and settled (0,0) echoes
        var t = 1_500L
        repeat(25) {
            val contentTick = engine.processEvent(
                ytShorts.copy(isFeedScrollSource = false, eventType = SnapshotEventType.CONTENT_CHANGED),
                t,
                prefs,
                1,
                null
            )
            assertEquals(ScrollDecision.Allow(SupportedPlatform.YOUTUBE, incremented = false), contentTick)

            val seekBarOrMarquee = engine.processEvent(
                ytShorts.copy(
                    className = "android.widget.SeekBar",
                    isFeedScrollSource = false,
                    scrollDeltaY = 300,
                    eventType = SnapshotEventType.SCROLLED
                ),
                t + 200L,
                prefs,
                1,
                null
            )
            assertEquals(ScrollDecision.Allow(SupportedPlatform.YOUTUBE, incremented = false), seekBarOrMarquee)

            val horizontalCarousel = engine.processEvent(
                ytShorts.copy(
                    isFeedScrollSource = true,
                    scrollDeltaX = 650,
                    scrollDeltaY = 12,
                    fromIndex = -1,
                    toIndex = -1,
                    eventType = SnapshotEventType.SCROLLED
                ),
                t + 400L,
                prefs,
                1,
                null
            )
            assertEquals(ScrollDecision.Allow(SupportedPlatform.YOUTUBE, incremented = false), horizontalCarousel)

            val sameIndexEcho = engine.processEvent(
                ytShorts.copy(
                    isFeedScrollSource = true,
                    fromIndex = 0,
                    toIndex = 0,
                    eventType = SnapshotEventType.SCROLLED
                ),
                t + 600L,
                prefs,
                1,
                null
            )
            assertEquals(ScrollDecision.Allow(SupportedPlatform.YOUTUBE, incremented = false), sameIndexEcho)

            t += 800L
        }
    }

    @Test
    fun `single swipe sequence counts once and bounce back does not double count`() {
        val engine = ScrollDetectionEngine()
        val prefs = UserPreferences(
            dailyLimit = 40,
            detectionSensitivity = DetectionSensitivity.BALANCED,
            countFirstReelOnOpen = true
        )

        val igReels = SurfaceSnapshot(
            packageName = SupportedPlatform.INSTAGRAM.packageName,
            className = "androidx.viewpager2.widget.ViewPager2",
            viewIds = listOf("com.instagram.android:id/clips_viewer_view_pager"),
            hasFullScreenVerticalFeed = true,
            isFeedScrollSource = true,
            eventType = SnapshotEventType.WINDOW_STATE
        )

        // Open clip #1 -> +1 (total 1)
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.INSTAGRAM, incremented = true),
            engine.processEvent(igReels.copy(fromIndex = 0, toIndex = 0), 1_000L, prefs, 0, null)
        )

        // Single swipe: (0,0) -> (0,1) -> (0,1) -> (1,1) -> (1,1) must increment EXACTLY once
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.INSTAGRAM, incremented = false),
            engine.processEvent(igReels.copy(fromIndex = 0, toIndex = 1, eventType = SnapshotEventType.SCROLLED), 2_000L, prefs, 1, null)
        )
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.INSTAGRAM, incremented = false),
            engine.processEvent(igReels.copy(fromIndex = 0, toIndex = 1, eventType = SnapshotEventType.SCROLLED), 2_150L, prefs, 1, null)
        )
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.INSTAGRAM, incremented = true),
            engine.processEvent(igReels.copy(fromIndex = 1, toIndex = 1, eventType = SnapshotEventType.SCROLLED), 2_300L, prefs, 1, null)
        )
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.INSTAGRAM, incremented = false),
            engine.processEvent(igReels.copy(fromIndex = 1, toIndex = 1, eventType = SnapshotEventType.SCROLLED), 3_200L, prefs, 2, null)
        )

        // Partial drag to 2 and snap back to 1 (and bounce back to 0 within 3s) -> ZERO increment
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.INSTAGRAM, incremented = false),
            engine.processEvent(igReels.copy(fromIndex = 1, toIndex = 2, eventType = SnapshotEventType.SCROLLED), 4_000L, prefs, 2, null)
        )
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.INSTAGRAM, incremented = false),
            engine.processEvent(igReels.copy(fromIndex = 1, toIndex = 1, eventType = SnapshotEventType.SCROLLED), 4_200L, prefs, 2, null)
        )
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.INSTAGRAM, incremented = false),
            engine.processEvent(igReels.copy(fromIndex = 0, toIndex = 0, eventType = SnapshotEventType.SCROLLED), 4_800L, prefs, 2, null)
        )
    }

    @Test
    fun `obfuscated full screen delta accumulator ignores tiny twitch and enforces sensitivity debounce`() {
        val engine = ScrollDetectionEngine()
        val relaxedPrefs = UserPreferences(
            dailyLimit = 40,
            detectionSensitivity = DetectionSensitivity.RELAXED,
            countFirstReelOnOpen = false
        )

        val fbReels = SurfaceSnapshot(
            packageName = SupportedPlatform.FACEBOOK.packageName,
            className = "androidx.recyclerview.widget.RecyclerView",
            contentHints = listOf("Reels", "Like", "Comment", "Share", "Original audio"),
            hasFullScreenVerticalFeed = true,
            isFeedScrollSource = true,
            screenHeightPx = 2200,
            scrollDeltaY = 100,
            eventType = SnapshotEventType.SCROLLED
        )

        // Tiny 100px twitch must NOT count
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.FACEBOOK, incremented = false),
            engine.processEvent(fbReels, 1_000L, relaxedPrefs, 0, null)
        )

        // Full vertical swipe (>= 770px for 2200px height) counts +1
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.FACEBOOK, incremented = true),
            engine.processEvent(fbReels.copy(scrollDeltaY = 900), 1_600L, relaxedPrefs, 0, null)
        )

        // 900ms later (< 1200ms relaxed debounce) -> ignored
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.FACEBOOK, incremented = false),
            engine.processEvent(fbReels.copy(scrollDeltaY = 900), 2_500L, relaxedPrefs, 1, null)
        )

        // Strict sensitivity (450ms) counts after debounce
        val strictPrefs = relaxedPrefs.copy(detectionSensitivity = DetectionSensitivity.STRICT)
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.FACEBOOK, incremented = true),
            engine.processEvent(fbReels.copy(scrollDeltaY = 900), 2_600L, strictPrefs, 1, null)
        )
    }

    @Test
    fun `onLeftPlatform avoids rapid double count and resumes clip1 after entry cooldown`() {
        val engine = ScrollDetectionEngine(entryCooldownResetMs = 15_000L)
        val prefs = UserPreferences(dailyLimit = 40, countFirstReelOnOpen = true)

        val ytShorts = SurfaceSnapshot(
            packageName = SupportedPlatform.YOUTUBE.packageName,
            viewIds = listOf("com.google.android.youtube:id/reel_watch_fragment_root"),
            hasFullScreenVerticalFeed = true,
            eventType = SnapshotEventType.WINDOW_STATE
        )

        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.YOUTUBE, incremented = true),
            engine.processEvent(ytShorts, 1_000L, prefs, 0, null)
        )

        // Left quickly (e.g. switched apps for 4s) -> re-entry does NOT re-count clip #1
        engine.onLeftPlatform(SupportedPlatform.YOUTUBE)
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.YOUTUBE, incremented = false),
            engine.processEvent(ytShorts, 5_000L, prefs, 1, null)
        )

        // Left for > 15s -> fresh entry counts clip #1 again
        engine.onLeftPlatform(SupportedPlatform.YOUTUBE)
        assertEquals(
            ScrollDecision.Allow(SupportedPlatform.YOUTUBE, incremented = true),
            engine.processEvent(ytShorts, 25_000L, prefs, 1, null)
        )
    }

    @Test
    fun `block priority enforces freeze focus session detox window and daily cap`() {
        val engine = ScrollDetectionEngine()
        val reels = SurfaceSnapshot(
            packageName = SupportedPlatform.INSTAGRAM.packageName,
            viewIds = listOf("com.instagram.android:id/clips_viewer_view_pager"),
            hasFullScreenVerticalFeed = true,
            isFeedScrollSource = true,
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

        val lockedPrefs = UserPreferences(dailyLimit = 40, tomorrowLockDateKey = "2026-12-09")
        assertEquals(
            ScrollDecision.Block(SupportedPlatform.INSTAGRAM, BlockReason.TOMORROW_LOCK),
            engine.processEvent(reels, 5_000L, lockedPrefs, 3, null, todayDateKey = "2026-12-09")
        )
        assertTrue(
            engine.processEvent(reels, 5_000L, lockedPrefs, 3, null, todayDateKey = "2026-12-08") !is ScrollDecision.Block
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
    fun `speed bump cadence and pill snooze timer work accurately`() {
        val engine = ScrollDetectionEngine()
        val prefs = UserPreferences(
            dailyLimit = 50,
            speedBumpInterval = 3,
            detectionSensitivity = DetectionSensitivity.STRICT,
            countFirstReelOnOpen = false,
            floatingPillEnabled = true,
            pillHiddenUntilMs = 10_000L
        )
        assertFalse(prefs.isPillVisibleAt(5_000L))
        assertTrue(prefs.isPillVisibleAt(10_000L))
        assertFalse(prefs.copy(floatingPillEnabled = false).isPillVisibleAt(20_000L))

        val snapSpotlight = SurfaceSnapshot(
            packageName = SupportedPlatform.SNAPCHAT.packageName,
            className = "androidx.viewpager2.widget.ViewPager2",
            viewIds = listOf("com.snapchat.android:id/spotlight_player_container"),
            hasFullScreenVerticalFeed = true,
            isFeedScrollSource = true,
            eventType = SnapshotEventType.SCROLLED
        )

        val d1 = engine.processEvent(snapSpotlight.copy(fromIndex = 0, toIndex = 0), 1_000L, prefs, 0, null)
        val d2 = engine.processEvent(snapSpotlight.copy(fromIndex = 1, toIndex = 1), 2_000L, prefs, 1, null)
        val d3 = engine.processEvent(snapSpotlight.copy(fromIndex = 2, toIndex = 2), 3_000L, prefs, 2, null)

        assertEquals(ScrollDecision.Allow(SupportedPlatform.SNAPCHAT, incremented = true), d1)
        assertEquals(ScrollDecision.Allow(SupportedPlatform.SNAPCHAT, incremented = true), d2)
        assertEquals(ScrollDecision.SpeedBump(SupportedPlatform.SNAPCHAT, 3), d3)
    }
}
