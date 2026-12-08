package com.mindpulse.app.domain.engine

import com.mindpulse.app.domain.model.BlockReason
import com.mindpulse.app.domain.model.DetoxWindow
import com.mindpulse.app.domain.model.ScrollDecision
import com.mindpulse.app.domain.model.SupportedPlatform
import com.mindpulse.app.domain.model.UserPreferences
import kotlin.math.abs

enum class SnapshotEventType {
    WINDOW_STATE,
    SCROLLED,
    CONTENT_CHANGED
}

data class SurfaceSnapshot(
    val packageName: String,
    val className: String = "",
    val viewIds: List<String> = emptyList(),
    val contentHints: List<String> = emptyList(),
    val selectedTabLabel: String = "",
    val hasFullScreenVerticalFeed: Boolean = false,
    val isFeedScrollSource: Boolean = false,
    val screenHeightPx: Int = 2200,
    val fromIndex: Int = -1,
    val toIndex: Int = -1,
    val itemCount: Int = -1,
    val scrollDeltaX: Int = 0,
    val scrollDeltaY: Int = 0,
    val scrollY: Int = -1,
    val clipIdentity: String = "",
    val eventType: SnapshotEventType = SnapshotEventType.WINDOW_STATE
) {
    val isScrollEvent: Boolean
        get() = eventType == SnapshotEventType.SCROLLED
}

class ScrollDetectionEngine(
    private val entryCooldownResetMs: Long = DEFAULT_ENTRY_RESET_MS,
    private val postScrollContentWindowMs: Long = DEFAULT_POST_SCROLL_CONTENT_WINDOW_MS,
    private val sessionGapResetMs: Long = DEFAULT_SESSION_GAP_MS
) {
    private val inActiveFeedByPlatform = mutableMapOf<SupportedPlatform, Boolean>()
    private val lastSurfaceSeenAtByPlatform = mutableMapOf<SupportedPlatform, Long>()
    private val lastCountTimestampByPlatform = mutableMapOf<SupportedPlatform, Long>()

    private val lastSettledIndexByPlatform = mutableMapOf<SupportedPlatform, Int>()
    private val previousSettledIndexByPlatform = mutableMapOf<SupportedPlatform, Pair<Int, Long>>()
    private val lastWindowPairByPlatform = mutableMapOf<SupportedPlatform, Pair<Int, Int>>()

    private val accumulatedDeltaYByPlatform = mutableMapOf<SupportedPlatform, Int>()
    private val lastDeltaEventAtByPlatform = mutableMapOf<SupportedPlatform, Long>()
    private val lastScrollYByPlatform = mutableMapOf<SupportedPlatform, Int>()

    private val lastFeedScrollAtByPlatform = mutableMapOf<SupportedPlatform, Long>()
    private val countedCurrentScrollByPlatform = mutableMapOf<SupportedPlatform, Boolean>()
    private val lastClipIdentityByPlatform = mutableMapOf<SupportedPlatform, String>()

    private var lastActivePlatform: SupportedPlatform? = null
    private var lastConsecutiveTimestampMs: Long = 0L
    private var consecutiveReelsCount: Int = 0

    fun isShortFormSurface(platform: SupportedPlatform, snapshot: SurfaceSnapshot): Boolean {
        val lowerViewIds = snapshot.viewIds.mapNotNull {
            it.trim().lowercase().takeIf { s -> s.isNotEmpty() }
        }
        val lowerClass = snapshot.className.trim().lowercase()
        val structuralTokens = buildList {
            if (lowerClass.isNotEmpty()) add(lowerClass)
            addAll(lowerViewIds)
        }
        val lowerHints = snapshot.contentHints.mapNotNull {
            it.trim().lowercase().takeIf { s -> s.isNotEmpty() }
        }
        val selectedTab = snapshot.selectedTabLabel.trim().lowercase()

        if (structuralTokens.isEmpty() && lowerHints.isEmpty() && selectedTab.isEmpty()) {
            return false
        }

        // Reject known non-feed screens structurally (DMs, search boxes, camera, comments)
        if (structuralTokens.any { token -> platform.excludedTokens.any { excluded -> token.contains(excluded) } }) {
            return false
        }

        if (platform == SupportedPlatform.FACEBOOK &&
            lowerHints.any {
                it.contains("what's on your mind") ||
                    it.contains("whats on your mind") ||
                    it.contains("create post")
            }
        ) {
            return false
        }

        // Path 1: Strict fullscreen player/viewer view IDs (NEVER match contentHints here)
        if (lowerViewIds.any { id -> platform.positiveTokens.any { positive -> id.contains(positive) } }) {
            return true
        }

        // Path 2: Structural Fullscreen Fallback for obfuscated / Litho layouts
        if (!snapshot.hasFullScreenVerticalFeed) {
            return false
        }

        if (selectedTab.isNotEmpty()) {
            if (NON_FEED_TABS.any { tab -> selectedTab == tab || selectedTab.contains(tab) }) {
                return false
            }
            if (selectedTab.contains(platform.tabKeyword)) {
                return true
            }
            return false
        }

        // Fullscreen player often hides the bottom navigation bar (selectedTab is blank)
        return when (platform) {
            SupportedPlatform.YOUTUBE -> {
                lowerHints.any { it.contains("shorts") } &&
                    countDistinctKeywords(lowerHints, listOf("remix", "subscribe", "dislike", "like", "comment")) >= 2 &&
                    lowerHints.none { it == "home" || it == "subscriptions" }
            }
            SupportedPlatform.INSTAGRAM -> {
                lowerHints.any { it.contains("reels") } &&
                    lowerHints.any { it.contains("audio") || it.contains("original audio") } &&
                    countDistinctKeywords(lowerHints, listOf("like", "comment", "share", "follow")) >= 2
            }
            SupportedPlatform.FACEBOOK -> {
                lowerHints.any { it.contains("reels") || it.contains("create reel") || it.contains("original audio") } &&
                    countDistinctKeywords(lowerHints, listOf("like", "comment", "share", "follow")) >= 2
            }
            SupportedPlatform.SNAPCHAT -> {
                (lowerViewIds.any { it.contains("opera_page_view") } || lowerHints.any { it.contains("spotlight") }) &&
                    countDistinctKeywords(lowerHints, listOf("spotlight", "subscribe", "favorite", "remix")) >= 1
            }
        }
    }

    fun onLeftPlatform(platform: SupportedPlatform? = null) {
        val targets = if (platform != null) listOf(platform) else SupportedPlatform.entries
        targets.forEach { target ->
            inActiveFeedByPlatform[target] = false
            lastSettledIndexByPlatform.remove(target)
            previousSettledIndexByPlatform.remove(target)
            lastWindowPairByPlatform.remove(target)
            accumulatedDeltaYByPlatform.remove(target)
            lastDeltaEventAtByPlatform.remove(target)
            lastFeedScrollAtByPlatform.remove(target)
            countedCurrentScrollByPlatform.remove(target)
            lastClipIdentityByPlatform.remove(target)
            lastScrollYByPlatform.remove(target)
        }
    }

    fun processEvent(
        snapshot: SurfaceSnapshot,
        nowMs: Long,
        preferences: UserPreferences,
        todayTotalCount: Int,
        activeDetoxWindow: DetoxWindow?,
        todayDateKey: String = ""
    ): ScrollDecision {
        val platform = SupportedPlatform.fromPackageName(snapshot.packageName)
            ?: return ScrollDecision.Ignore

        if (!isShortFormSurface(platform, snapshot)) {
            inActiveFeedByPlatform[platform] = false
            accumulatedDeltaYByPlatform.remove(platform)
            lastFeedScrollAtByPlatform.remove(platform)
            return ScrollDecision.Ignore
        }

        val bypassActive = nowMs < preferences.temporaryBypassUntilMs
        val blockingEnabled = preferences.isBlockingEnabled(platform) && !bypassActive

        // Policy priority: Freeze > Focus Session > Tomorrow Lock > Detox Window > Daily Cap Hard Stop
        if (blockingEnabled) {
            if (nowMs < preferences.freezeUntilMs) {
                return ScrollDecision.Block(platform, BlockReason.FREEZE_ACTIVE)
            }
            if (nowMs < preferences.activeFocusUntilMs) {
                return ScrollDecision.Block(platform, BlockReason.FOCUS_SESSION)
            }
            if (todayDateKey.isNotBlank() && preferences.isDateLocked(todayDateKey)) {
                return ScrollDecision.Block(platform, BlockReason.TOMORROW_LOCK)
            }
            if (activeDetoxWindow != null) {
                return ScrollDecision.Block(platform, BlockReason.DETOX_WINDOW)
            }
            if (preferences.hardStopEnabled && todayTotalCount >= preferences.dailyLimit) {
                return ScrollDecision.Block(platform, BlockReason.DAILY_CAP)
            }
        }

        val wasInFeed = inActiveFeedByPlatform[platform] == true
        val lastSurfaceSeen = lastSurfaceSeenAtByPlatform[platform] ?: 0L
        val isFreshSurfaceEntry = !wasInFeed && (lastSurfaceSeen == 0L || (nowMs - lastSurfaceSeen) > entryCooldownResetMs)
        inActiveFeedByPlatform[platform] = true
        lastSurfaceSeenAtByPlatform[platform] = nowMs

        if (!preferences.isTrackingEnabled(platform)) {
            return ScrollDecision.Allow(platform = platform, incremented = false)
        }

        val debounceMs = preferences.detectionSensitivity.debounceMs
        val lastCountAt = lastCountTimestampByPlatform[platform] ?: 0L
        val elapsedSinceLastCount = if (lastCountAt == 0L) Long.MAX_VALUE else (nowMs - lastCountAt)

        var shouldIncrement = false

        // Branch 1: Fresh surface entry clip #1 after >=15s away
        if (isFreshSurfaceEntry &&
            preferences.countFirstReelOnOpen &&
            (lastCountAt == 0L || elapsedSinceLastCount >= debounceMs)
        ) {
            shouldIncrement = true
        } else {
            when (snapshot.eventType) {
                SnapshotEventType.WINDOW_STATE -> {
                    // Establish baseline quietly without incrementing
                    captureBaselineIfMissing(platform, snapshot)
                }

                SnapshotEventType.SCROLLED -> {
                    shouldIncrement = evaluateFeedScroll(
                        platform = platform,
                        snapshot = snapshot,
                        nowMs = nowMs,
                        lastCountAt = lastCountAt,
                        elapsedSinceLastCount = elapsedSinceLastCount,
                        debounceMs = debounceMs,
                        countFirstReelOnOpen = preferences.countFirstReelOnOpen
                    )
                }

                SnapshotEventType.CONTENT_CHANGED -> {
                    captureBaselineIfMissing(platform, snapshot)
                    shouldIncrement = evaluatePostScrollContentChange(
                        platform = platform,
                        snapshot = snapshot,
                        nowMs = nowMs,
                        lastCountAt = lastCountAt,
                        elapsedSinceLastCount = elapsedSinceLastCount,
                        debounceMs = debounceMs
                    )
                }
            }
        }

        if (!shouldIncrement) {
            return ScrollDecision.Allow(platform = platform, incremented = false)
        }

        lastCountTimestampByPlatform[platform] = nowMs
        recordBaselineSignals(platform, snapshot, nowMs)

        if (lastActivePlatform != platform || (nowMs - lastConsecutiveTimestampMs) > sessionGapResetMs) {
            consecutiveReelsCount = 1
        } else {
            consecutiveReelsCount += 1
        }
        lastActivePlatform = platform
        lastConsecutiveTimestampMs = nowMs

        val newTotal = todayTotalCount + 1
        if (blockingEnabled && preferences.hardStopEnabled && newTotal >= preferences.dailyLimit) {
            return ScrollDecision.Block(platform, BlockReason.DAILY_CAP)
        }

        val speedBumpEvery = preferences.speedBumpInterval
        if (speedBumpEvery > 0 && consecutiveReelsCount > 0 && consecutiveReelsCount % speedBumpEvery == 0) {
            return ScrollDecision.SpeedBump(platform = platform, consecutiveReels = consecutiveReelsCount)
        }

        return ScrollDecision.Allow(platform = platform, incremented = true)
    }

    private fun evaluateFeedScroll(
        platform: SupportedPlatform,
        snapshot: SurfaceSnapshot,
        nowMs: Long,
        lastCountAt: Long,
        elapsedSinceLastCount: Long,
        debounceMs: Long,
        countFirstReelOnOpen: Boolean
    ): Boolean {
        if (!snapshot.isFeedScrollSource) {
            return false
        }
        if (abs(snapshot.scrollDeltaX) > abs(snapshot.scrollDeltaY) && abs(snapshot.scrollDeltaX) > MAX_HORIZONTAL_NOISE_PX) {
            return false
        }

        val prevFeedScrollAt = lastFeedScrollAtByPlatform[platform] ?: 0L
        if (prevFeedScrollAt == 0L || (nowMs - prevFeedScrollAt) > SCROLL_GESTURE_GAP_MS) {
            countedCurrentScrollByPlatform[platform] = false
        }
        lastFeedScrollAtByPlatform[platform] = nowMs

        // Proof B: Adapter indices present
        if (snapshot.fromIndex >= 0 && snapshot.toIndex >= 0) {
            return evaluateAdapterIndices(
                platform = platform,
                snapshot = snapshot,
                nowMs = nowMs,
                lastCountAt = lastCountAt,
                elapsedSinceLastCount = elapsedSinceLastCount,
                debounceMs = debounceMs,
                countFirstReelOnOpen = countFirstReelOnOpen
            )
        }

        // Proof C: Full-page vertical scroll accumulator (ONLY when indices unavailable)
        val stepDelta = computeVerticalStepDelta(platform, snapshot)
        if (snapshot.scrollY >= 0) {
            lastScrollYByPlatform[platform] = snapshot.scrollY
        }

        if (stepDelta > 0) {
            val lastDeltaAt = lastDeltaEventAtByPlatform[platform] ?: 0L
            val prevAccumulated = if (lastDeltaAt > 0L && (nowMs - lastDeltaAt) <= DELTA_ACCUMULATION_WINDOW_MS) {
                accumulatedDeltaYByPlatform[platform] ?: 0
            } else {
                0
            }
            val newAccumulated = prevAccumulated + stepDelta
            accumulatedDeltaYByPlatform[platform] = newAccumulated
            lastDeltaEventAtByPlatform[platform] = nowMs

            val pageThreshold = maxOf(
                MIN_PAGE_SWIPE_PX,
                (snapshot.screenHeightPx * PAGE_HEIGHT_THRESHOLD_FRACTION).toInt()
            )
            if (newAccumulated >= pageThreshold && (lastCountAt == 0L || elapsedSinceLastCount >= debounceMs)) {
                accumulatedDeltaYByPlatform[platform] = 0
                countedCurrentScrollByPlatform[platform] = true
                return true
            }
            return false
        }

        // Proof D on SCROLLED: ONLY when indices unavailable AND stepDelta == 0
        if (snapshot.clipIdentity.isNotBlank()) {
            val lastClip = lastClipIdentityByPlatform[platform]
            if (lastClip == null) {
                lastClipIdentityByPlatform[platform] = snapshot.clipIdentity
                return false
            }
            if (lastClip != snapshot.clipIdentity && (lastCountAt == 0L || elapsedSinceLastCount >= debounceMs)) {
                lastClipIdentityByPlatform[platform] = snapshot.clipIdentity
                countedCurrentScrollByPlatform[platform] = true
                return true
            }
        }

        return false
    }

    private fun evaluateAdapterIndices(
        platform: SupportedPlatform,
        snapshot: SurfaceSnapshot,
        nowMs: Long,
        lastCountAt: Long,
        elapsedSinceLastCount: Long,
        debounceMs: Long,
        countFirstReelOnOpen: Boolean
    ): Boolean {
        val fromIdx = snapshot.fromIndex
        val toIdx = snapshot.toIndex
        val indexGuardMs = minOf(MIN_INDEX_GUARD_MS, debounceMs)

        // Subcase B1: Settled page (fromIndex == toIndex)
        if (fromIdx == toIdx) {
            val settled = fromIdx
            lastWindowPairByPlatform[platform] = settled to settled
            val lastSettled = lastSettledIndexByPlatform[platform]

            if (lastSettled == null) {
                lastSettledIndexByPlatform[platform] = settled
                val shouldCountInitial = lastCountAt == 0L && !countFirstReelOnOpen
                if (shouldCountInitial) {
                    countedCurrentScrollByPlatform[platform] = true
                }
                return shouldCountInitial
            }

            if (settled == lastSettled) {
                return false
            }

            val prevSettled = previousSettledIndexByPlatform[platform]
            if (prevSettled != null && prevSettled.first == settled && (nowMs - prevSettled.second) <= BOUNCE_BACK_WINDOW_MS) {
                lastSettledIndexByPlatform[platform] = settled
                return false
            }

            if (lastCountAt == 0L || elapsedSinceLastCount >= indexGuardMs) {
                previousSettledIndexByPlatform[platform] = lastSettled to nowMs
                lastSettledIndexByPlatform[platform] = settled
                countedCurrentScrollByPlatform[platform] = true
                return true
            }
            return false
        }

        // Subcase B2: Mid-swipe / multi-item viewport (fromIndex != toIndex)
        val lastSettled = lastSettledIndexByPlatform[platform]
        val prevWindow = lastWindowPairByPlatform[platform]
        if (lastSettled != null && (fromIdx == lastSettled || toIdx == lastSettled)) {
            // Still transitioning away from or back toward settled page -> wait for final settle (k, k)
            return false
        }

        if (prevWindow == null) {
            lastWindowPairByPlatform[platform] = fromIdx to toIdx
            return false
        }

        if (fromIdx != prevWindow.first &&
            toIdx != prevWindow.second &&
            (lastCountAt == 0L || elapsedSinceLastCount >= debounceMs)
        ) {
            lastWindowPairByPlatform[platform] = fromIdx to toIdx
            countedCurrentScrollByPlatform[platform] = true
            return true
        }

        return false
    }

    private fun evaluatePostScrollContentChange(
        platform: SupportedPlatform,
        snapshot: SurfaceSnapshot,
        nowMs: Long,
        lastCountAt: Long,
        elapsedSinceLastCount: Long,
        debounceMs: Long
    ): Boolean {
        val recentScrollAt = lastFeedScrollAtByPlatform[platform] ?: 0L
        if (recentScrollAt <= 0L || (nowMs - recentScrollAt) > postScrollContentWindowMs) {
            return false
        }
        if (countedCurrentScrollByPlatform[platform] == true) {
            return false
        }
        if (lastSettledIndexByPlatform[platform] != null) {
            return false
        }
        if (snapshot.clipIdentity.isBlank()) {
            return false
        }
        val lastClip = lastClipIdentityByPlatform[platform] ?: return false
        if (snapshot.clipIdentity == lastClip) {
            return false
        }
        if (lastCountAt == 0L || elapsedSinceLastCount >= debounceMs) {
            countedCurrentScrollByPlatform[platform] = true
            return true
        }
        return false
    }

    private fun computeVerticalStepDelta(platform: SupportedPlatform, snapshot: SurfaceSnapshot): Int {
        val rawDeltaY = abs(snapshot.scrollDeltaY)
        if (rawDeltaY > 0) return rawDeltaY
        if (snapshot.scrollY >= 0) {
            val prevY = lastScrollYByPlatform[platform]
            if (prevY != null) {
                return abs(snapshot.scrollY - prevY)
            }
        }
        return 0
    }

    private fun captureBaselineIfMissing(platform: SupportedPlatform, snapshot: SurfaceSnapshot) {
        if (lastSettledIndexByPlatform[platform] == null && snapshot.fromIndex >= 0 && snapshot.fromIndex == snapshot.toIndex) {
            lastSettledIndexByPlatform[platform] = snapshot.fromIndex
            lastWindowPairByPlatform[platform] = snapshot.fromIndex to snapshot.toIndex
        }
        if (lastScrollYByPlatform[platform] == null && snapshot.scrollY >= 0) {
            lastScrollYByPlatform[platform] = snapshot.scrollY
        }
        if (lastClipIdentityByPlatform[platform] == null && snapshot.clipIdentity.isNotBlank()) {
            lastClipIdentityByPlatform[platform] = snapshot.clipIdentity
        }
    }

    private fun recordBaselineSignals(
        platform: SupportedPlatform,
        snapshot: SurfaceSnapshot,
        nowMs: Long
    ) {
        if (snapshot.fromIndex >= 0 && snapshot.toIndex >= 0) {
            if (snapshot.fromIndex == snapshot.toIndex) {
                lastSettledIndexByPlatform[platform] = snapshot.fromIndex
            }
            lastWindowPairByPlatform[platform] = snapshot.fromIndex to snapshot.toIndex
        }
        if (snapshot.scrollY >= 0) {
            lastScrollYByPlatform[platform] = snapshot.scrollY
        }
        if (snapshot.clipIdentity.isNotBlank()) {
            lastClipIdentityByPlatform[platform] = snapshot.clipIdentity
        }
        lastSurfaceSeenAtByPlatform[platform] = nowMs
    }

    private fun countDistinctKeywords(hints: List<String>, keywords: List<String>): Int =
        keywords.count { keyword -> hints.any { hint -> hint.contains(keyword) } }

    fun resetSessionCounters() {
        inActiveFeedByPlatform.clear()
        lastSurfaceSeenAtByPlatform.clear()
        lastCountTimestampByPlatform.clear()
        lastSettledIndexByPlatform.clear()
        previousSettledIndexByPlatform.clear()
        lastWindowPairByPlatform.clear()
        accumulatedDeltaYByPlatform.clear()
        lastDeltaEventAtByPlatform.clear()
        lastScrollYByPlatform.clear()
        lastFeedScrollAtByPlatform.clear()
        countedCurrentScrollByPlatform.clear()
        lastClipIdentityByPlatform.clear()
        lastActivePlatform = null
        lastConsecutiveTimestampMs = 0L
        consecutiveReelsCount = 0
    }

    companion object {
        const val MIN_INDEX_GUARD_MS = 450L
        const val MIN_PAGE_SWIPE_PX = 380
        const val PAGE_HEIGHT_THRESHOLD_FRACTION = 0.35f
        const val BOUNCE_BACK_WINDOW_MS = 3_000L
        const val DELTA_ACCUMULATION_WINDOW_MS = 450L
        const val SCROLL_GESTURE_GAP_MS = 350L
        const val MAX_HORIZONTAL_NOISE_PX = 20
        const val DEFAULT_ENTRY_RESET_MS = 15_000L
        const val DEFAULT_POST_SCROLL_CONTENT_WINDOW_MS = 1_200L
        const val DEFAULT_SESSION_GAP_MS = 180_000L

        private val NON_FEED_TABS = setOf(
            "home",
            "subs",
            "subscriptions",
            "you",
            "library",
            "explore",
            "search",
            "profile",
            "friends",
            "marketplace",
            "notifications",
            "menu",
            "chat",
            "map",
            "stories",
            "watch"
        )
    }
}
