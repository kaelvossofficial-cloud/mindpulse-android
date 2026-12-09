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
    val isHomeFeedTabSelected: Boolean = false,
    val isObstructedBySheet: Boolean = false,
    val hasFullScreenVerticalFeed: Boolean = false,
    val hasRightRailActionStack: Boolean = false,
    val isEmptyFrame: Boolean = false,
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
    private val sessionGapResetMs: Long = DEFAULT_SESSION_GAP_MS
) {
    private val inActiveFeedByPlatform = mutableMapOf<SupportedPlatform, Boolean>()
    private val lastSurfaceSeenAtByPlatform = mutableMapOf<SupportedPlatform, Long>()
    private val lastCountTimestampByPlatform = mutableMapOf<SupportedPlatform, Long>()
    private val countedEntryByPlatform = mutableMapOf<SupportedPlatform, Boolean>()

    private val lastSettledIndexByPlatform = mutableMapOf<SupportedPlatform, Int>()
    private val previousSettledIndexByPlatform = mutableMapOf<SupportedPlatform, Pair<Int, Long>>()
    private val lastWindowPairByPlatform = mutableMapOf<SupportedPlatform, Pair<Int, Int>>()

    private val accumulatedDeltaYByPlatform = mutableMapOf<SupportedPlatform, Int>()
    private val lastDeltaEventAtByPlatform = mutableMapOf<SupportedPlatform, Long>()
    private val lastScrollYByPlatform = mutableMapOf<SupportedPlatform, Int>()

    private val lastClipIdentityByPlatform = mutableMapOf<SupportedPlatform, String>()
    private val recentFingerprintsByPlatform = mutableMapOf<SupportedPlatform, ArrayDeque<String>>()
    private val pendingFingerprintByPlatform = mutableMapOf<SupportedPlatform, Pair<String, Int>>()

    private var lastActivePlatform: SupportedPlatform? = null
    private var lastConsecutiveTimestampMs: Long = 0L
    private var consecutiveReelsCount: Int = 0

    var lastDetectedSurface: DetectedSurface = DetectedSurface.NONE
        private set

    var lastIncrementReason: IncrementReason = IncrementReason.NONE
        private set

    fun detectSurface(platform: SupportedPlatform, snapshot: SurfaceSnapshot): DetectedSurface =
        ShortFormClassifier.detectSurface(platform, snapshot)

    fun isShortFormSurface(platform: SupportedPlatform, snapshot: SurfaceSnapshot): Boolean =
        detectSurface(platform, snapshot) != DetectedSurface.NONE

    fun onLeftPlatform(platform: SupportedPlatform? = null) {
        val targets = if (platform != null) listOf(platform) else SupportedPlatform.entries
        targets.forEach { target ->
            inActiveFeedByPlatform[target] = false
            countedEntryByPlatform.remove(target)
            lastSettledIndexByPlatform.remove(target)
            previousSettledIndexByPlatform.remove(target)
            lastWindowPairByPlatform.remove(target)
            accumulatedDeltaYByPlatform.remove(target)
            lastDeltaEventAtByPlatform.remove(target)
            lastClipIdentityByPlatform.remove(target)
            recentFingerprintsByPlatform.remove(target)
            pendingFingerprintByPlatform.remove(target)
            lastScrollYByPlatform.remove(target)
        }
        if (platform == null || lastActivePlatform == platform) {
            lastDetectedSurface = DetectedSurface.NONE
            lastIncrementReason = IncrementReason.NONE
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
        lastIncrementReason = IncrementReason.NONE
        val platform = SupportedPlatform.fromPackageName(snapshot.packageName)
        if (platform == null) {
            lastDetectedSurface = DetectedSurface.NONE
            return ScrollDecision.Ignore
        }

        // Preserve active session across transient empty partial window-content frames
        if (snapshot.isEmptyFrame &&
            snapshot.eventType == SnapshotEventType.CONTENT_CHANGED &&
            inActiveFeedByPlatform[platform] == true
        ) {
            lastSurfaceSeenAtByPlatform[platform] = nowMs
            lastDetectedSurface = ShortFormClassifier.surfaceForPlatform(platform)
            return ScrollDecision.Allow(platform = platform, incremented = false)
        }

        // Pause counting immediately when a comment drawer, bottom sheet, or focused EditText is open
        if (snapshot.isObstructedBySheet) {
            return if (inActiveFeedByPlatform[platform] == true) {
                lastSurfaceSeenAtByPlatform[platform] = nowMs
                lastDetectedSurface = ShortFormClassifier.surfaceForPlatform(platform)
                ScrollDecision.Allow(platform = platform, incremented = false)
            } else {
                lastDetectedSurface = DetectedSurface.NONE
                ScrollDecision.Ignore
            }
        }

        val detected = detectSurface(platform, snapshot)
        if (detected == DetectedSurface.NONE) {
            inActiveFeedByPlatform[platform] = false
            accumulatedDeltaYByPlatform.remove(platform)
            pendingFingerprintByPlatform.remove(platform)
            lastDetectedSurface = DetectedSurface.NONE
            return ScrollDecision.Ignore
        }
        lastDetectedSurface = detected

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

        // Strict >= 1200ms anti-spam cooldown so a single swipe never double-counts
        val cooldownMs = maxOf(MIN_INCREMENT_COOLDOWN_MS, preferences.detectionSensitivity.debounceMs)
        val lastCountAt = lastCountTimestampByPlatform[platform] ?: 0L
        val elapsedSinceLastCount = if (lastCountAt == 0L) Long.MAX_VALUE else (nowMs - lastCountAt)

        var incrementReason = IncrementReason.NONE

        // Branch 1: Fresh surface entry clip #1 after >=15s away
        if (isFreshSurfaceEntry &&
            preferences.countFirstReelOnOpen &&
            (lastCountAt == 0L || elapsedSinceLastCount >= cooldownMs)
        ) {
            countedEntryByPlatform[platform] = true
            incrementReason = if (snapshot.fromIndex >= 0 && snapshot.toIndex >= 0) {
                IncrementReason.INDEX_CHANGE
            } else {
                IncrementReason.FINGERPRINT_CHANGE
            }
        } else {
            when (snapshot.eventType) {
                SnapshotEventType.WINDOW_STATE -> {
                    captureBaselineIfMissing(platform, snapshot)
                }

                SnapshotEventType.SCROLLED -> {
                    incrementReason = evaluateFeedScroll(
                        platform = platform,
                        snapshot = snapshot,
                        nowMs = nowMs,
                        lastCountAt = lastCountAt,
                        elapsedSinceLastCount = elapsedSinceLastCount,
                        cooldownMs = cooldownMs,
                        countFirstReelOnOpen = preferences.countFirstReelOnOpen
                    )
                }

                SnapshotEventType.CONTENT_CHANGED -> {
                    captureBaselineIfMissing(platform, snapshot)
                    incrementReason = evaluateContentFingerprintChange(
                        platform = platform,
                        snapshot = snapshot,
                        lastCountAt = lastCountAt,
                        elapsedSinceLastCount = elapsedSinceLastCount,
                        cooldownMs = cooldownMs
                    )
                }
            }
        }

        if (incrementReason == IncrementReason.NONE) {
            return ScrollDecision.Allow(platform = platform, incremented = false)
        }

        lastIncrementReason = incrementReason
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
        cooldownMs: Long,
        countFirstReelOnOpen: Boolean
    ): IncrementReason {
        if (!snapshot.isFeedScrollSource) {
            return IncrementReason.NONE
        }
        if (abs(snapshot.scrollDeltaX) > abs(snapshot.scrollDeltaY) && abs(snapshot.scrollDeltaX) > MAX_HORIZONTAL_NOISE_PX) {
            return IncrementReason.NONE
        }

        // Primary trigger: Pager / RecyclerView index change
        if (snapshot.fromIndex >= 0 && snapshot.toIndex >= 0) {
            val indexChanged = evaluateAdapterIndices(
                platform = platform,
                snapshot = snapshot,
                nowMs = nowMs,
                lastCountAt = lastCountAt,
                elapsedSinceLastCount = elapsedSinceLastCount,
                cooldownMs = cooldownMs,
                countFirstReelOnOpen = countFirstReelOnOpen
            )
            return if (indexChanged) IncrementReason.INDEX_CHANGE else IncrementReason.NONE
        }

        // Fallback when adapter indices are unavailable (-1): full-screen vertical scroll threshold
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
            if (newAccumulated >= pageThreshold && (lastCountAt == 0L || elapsedSinceLastCount >= cooldownMs)) {
                accumulatedDeltaYByPlatform[platform] = 0
                return IncrementReason.INDEX_CHANGE
            }
            return IncrementReason.NONE
        }

        // Content fingerprint fallback during pager scroll if both index and scroll delta are absent
        if (snapshot.clipIdentity.isNotBlank()) {
            val lastClip = lastClipIdentityByPlatform[platform]
            if (lastClip == null) {
                lastClipIdentityByPlatform[platform] = snapshot.clipIdentity
                pushRecentFingerprint(platform, snapshot.clipIdentity)
                return IncrementReason.NONE
            }
            if (lastClip != snapshot.clipIdentity && (lastCountAt == 0L || elapsedSinceLastCount >= cooldownMs)) {
                lastClipIdentityByPlatform[platform] = snapshot.clipIdentity
                pushRecentFingerprint(platform, snapshot.clipIdentity)
                pendingFingerprintByPlatform.remove(platform)
                return IncrementReason.FINGERPRINT_CHANGE
            }
        }

        return IncrementReason.NONE
    }

    private fun evaluateAdapterIndices(
        platform: SupportedPlatform,
        snapshot: SurfaceSnapshot,
        nowMs: Long,
        lastCountAt: Long,
        elapsedSinceLastCount: Long,
        cooldownMs: Long,
        countFirstReelOnOpen: Boolean
    ): Boolean {
        val fromIdx = snapshot.fromIndex
        val toIdx = snapshot.toIndex

        // Settled single page (fromIndex == toIndex)
        if (fromIdx == toIdx) {
            val settled = fromIdx
            lastWindowPairByPlatform[platform] = settled to settled
            val lastSettled = lastSettledIndexByPlatform[platform]

            if (lastSettled == null) {
                lastSettledIndexByPlatform[platform] = settled
                if (countedEntryByPlatform[platform] == true &&
                    settled > 0 &&
                    (lastCountAt == 0L || elapsedSinceLastCount >= cooldownMs)
                ) {
                    return true
                }
                return lastCountAt == 0L && !countFirstReelOnOpen
            }

            if (settled == lastSettled) {
                return false
            }

            val prevSettled = previousSettledIndexByPlatform[platform]
            if (prevSettled != null && prevSettled.first == settled && (nowMs - prevSettled.second) <= BOUNCE_BACK_WINDOW_MS) {
                lastSettledIndexByPlatform[platform] = settled
                return false
            }

            if (lastCountAt == 0L || elapsedSinceLastCount >= cooldownMs) {
                previousSettledIndexByPlatform[platform] = lastSettled to nowMs
                lastSettledIndexByPlatform[platform] = settled
                return true
            }
            return false
        }

        // Mid-swipe / multi-item viewport (fromIndex != toIndex)
        val lastSettled = lastSettledIndexByPlatform[platform]
        val prevWindow = lastWindowPairByPlatform[platform]
        if (lastSettled == null) {
            // Seed origin index on first transition (e.g. (0, 1) after entry lacked indices)
            lastSettledIndexByPlatform[platform] = fromIdx
            lastWindowPairByPlatform[platform] = fromIdx to toIdx
            return false
        }
        if (fromIdx == lastSettled || toIdx == lastSettled) {
            // Still transitioning away from or back toward settled page -> wait for final settle (k, k)
            return false
        }

        if (prevWindow == null) {
            lastWindowPairByPlatform[platform] = fromIdx to toIdx
            return false
        }

        if (fromIdx != prevWindow.first &&
            toIdx != prevWindow.second &&
            (lastCountAt == 0L || elapsedSinceLastCount >= cooldownMs)
        ) {
            lastWindowPairByPlatform[platform] = fromIdx to toIdx
            lastSettledIndexByPlatform[platform] = fromIdx
            return true
        }

        return false
    }

    /**
     * Secondary trigger for custom gesture pagers or Litho layouts that change the active clip
     * without emitting TYPE_VIEW_SCROLLED adapter indices. Requires 2 consistent observations
     * plus a strict 1200ms cooldown to avoid false increments on brief UI flickers.
     */
    private fun evaluateContentFingerprintChange(
        platform: SupportedPlatform,
        snapshot: SurfaceSnapshot,
        lastCountAt: Long,
        elapsedSinceLastCount: Long,
        cooldownMs: Long
    ): IncrementReason {
        if (snapshot.clipIdentity.isBlank()) {
            return IncrementReason.NONE
        }
        val lastClip = lastClipIdentityByPlatform[platform] ?: return IncrementReason.NONE
        val recent = recentFingerprintsByPlatform[platform]
        if (snapshot.clipIdentity == lastClip || (recent != null && recent.contains(snapshot.clipIdentity))) {
            pendingFingerprintByPlatform.remove(platform)
            return IncrementReason.NONE
        }

        val currentPending = pendingFingerprintByPlatform[platform]
        val observations = if (currentPending != null && currentPending.first == snapshot.clipIdentity) {
            currentPending.second + 1
        } else {
            1
        }
        pendingFingerprintByPlatform[platform] = snapshot.clipIdentity to observations

        if (observations >= REQUIRED_FINGERPRINT_OBSERVATIONS &&
            (lastCountAt == 0L || elapsedSinceLastCount >= cooldownMs)
        ) {
            pendingFingerprintByPlatform.remove(platform)
            lastClipIdentityByPlatform[platform] = snapshot.clipIdentity
            pushRecentFingerprint(platform, snapshot.clipIdentity)
            return IncrementReason.FINGERPRINT_CHANGE
        }
        return IncrementReason.NONE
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
            pushRecentFingerprint(platform, snapshot.clipIdentity)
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
            pushRecentFingerprint(platform, snapshot.clipIdentity)
        }
        pendingFingerprintByPlatform.remove(platform)
        lastSurfaceSeenAtByPlatform[platform] = nowMs
    }

    private fun pushRecentFingerprint(platform: SupportedPlatform, fingerprint: String) {
        if (fingerprint.isBlank()) return
        val deque = recentFingerprintsByPlatform.getOrPut(platform) { ArrayDeque(MAX_RECENT_FINGERPRINTS) }
        deque.remove(fingerprint)
        while (deque.size >= MAX_RECENT_FINGERPRINTS) {
            deque.removeFirst()
        }
        deque.addLast(fingerprint)
    }

    fun resetSessionCounters() {
        inActiveFeedByPlatform.clear()
        lastSurfaceSeenAtByPlatform.clear()
        lastCountTimestampByPlatform.clear()
        countedEntryByPlatform.clear()
        lastSettledIndexByPlatform.clear()
        previousSettledIndexByPlatform.clear()
        lastWindowPairByPlatform.clear()
        accumulatedDeltaYByPlatform.clear()
        lastDeltaEventAtByPlatform.clear()
        lastScrollYByPlatform.clear()
        lastClipIdentityByPlatform.clear()
        recentFingerprintsByPlatform.clear()
        pendingFingerprintByPlatform.clear()
        lastActivePlatform = null
        lastConsecutiveTimestampMs = 0L
        consecutiveReelsCount = 0
        lastDetectedSurface = DetectedSurface.NONE
        lastIncrementReason = IncrementReason.NONE
    }

    companion object {
        const val MIN_INCREMENT_COOLDOWN_MS = 1_200L
        const val MIN_PAGE_SWIPE_PX = 380
        const val PAGE_HEIGHT_THRESHOLD_FRACTION = 0.35f
        const val BOUNCE_BACK_WINDOW_MS = 3_000L
        const val DELTA_ACCUMULATION_WINDOW_MS = 450L
        const val MAX_HORIZONTAL_NOISE_PX = 20
        const val DEFAULT_ENTRY_RESET_MS = 15_000L
        const val DEFAULT_SESSION_GAP_MS = 180_000L
        const val REQUIRED_FINGERPRINT_OBSERVATIONS = 2
        const val MAX_RECENT_FINGERPRINTS = 3
    }
}
