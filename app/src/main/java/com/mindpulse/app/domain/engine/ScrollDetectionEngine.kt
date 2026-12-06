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
    val fromIndex: Int = -1,
    val toIndex: Int = -1,
    val itemCount: Int = -1,
    val scrollDeltaY: Int = 0,
    val scrollY: Int = -1,
    val contentFingerprint: Int = 0,
    val scrollSignature: Int = 0,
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
    private val lastCountTimestampByPlatform = mutableMapOf<SupportedPlatform, Long>()
    private val lastIndexPairByPlatform = mutableMapOf<SupportedPlatform, Pair<Int, Int>>()
    private val lastScrollYByPlatform = mutableMapOf<SupportedPlatform, Int>()
    private val lastFingerprintByPlatform = mutableMapOf<SupportedPlatform, Int>()
    private val lastScrollEventAtByPlatform = mutableMapOf<SupportedPlatform, Long>()
    private val lastSurfaceSeenAtByPlatform = mutableMapOf<SupportedPlatform, Long>()

    private var lastActivePlatform: SupportedPlatform? = null
    private var lastConsecutiveTimestampMs: Long = 0L
    private var consecutiveReelsCount: Int = 0

    fun isShortFormSurface(platform: SupportedPlatform, snapshot: SurfaceSnapshot): Boolean {
        val combinedTokens = buildList {
            if (snapshot.className.isNotBlank()) add(snapshot.className.lowercase())
            snapshot.viewIds.forEach { if (it.isNotBlank()) add(it.lowercase()) }
            snapshot.contentHints.forEach { if (it.isNotBlank()) add(it.lowercase()) }
        }
        if (combinedTokens.isEmpty()) return false

        val hasPositiveToken = combinedTokens.any { token ->
            platform.positiveTokens.any { positive -> token.contains(positive) }
        }
        val hasExcludedToken = combinedTokens.any { token ->
            platform.excludedTokens.any { excluded -> token.contains(excluded) }
        }

        // True full-screen DM/Search/Story exclusions override unless explicit clips/shorts viewer is primary
        if (hasExcludedToken) return false
        if (hasPositiveToken) return true

        // Fallback for dynamic ViewPager2 containers with explicit short-form class/content cues
        return combinedTokens.any { it.contains("viewpager") } &&
            combinedTokens.any { it.contains("clips") || it.contains("reel") || it.contains("short") || it.contains("spotlight") }
    }

    fun processEvent(
        snapshot: SurfaceSnapshot,
        nowMs: Long,
        preferences: UserPreferences,
        todayTotalCount: Int,
        activeDetoxWindow: DetoxWindow?
    ): ScrollDecision {
        val platform = SupportedPlatform.fromPackageName(snapshot.packageName)
            ?: return ScrollDecision.Ignore

        if (!isShortFormSurface(platform, snapshot)) {
            return ScrollDecision.Ignore
        }

        val bypassActive = nowMs < preferences.temporaryBypassUntilMs
        val blockingEnabled = preferences.isBlockingEnabled(platform) && !bypassActive

        // Policy priority: Freeze > Focus Session > Detox Window > Daily Cap Hard Stop
        if (blockingEnabled) {
            if (nowMs < preferences.freezeUntilMs) {
                return ScrollDecision.Block(platform, BlockReason.FREEZE_ACTIVE)
            }
            if (nowMs < preferences.activeFocusUntilMs) {
                return ScrollDecision.Block(platform, BlockReason.FOCUS_SESSION)
            }
            if (activeDetoxWindow != null) {
                return ScrollDecision.Block(platform, BlockReason.DETOX_WINDOW)
            }
            if (preferences.hardStopEnabled && todayTotalCount >= preferences.dailyLimit) {
                return ScrollDecision.Block(platform, BlockReason.DAILY_CAP)
            }
        }

        val lastSurfaceSeen = lastSurfaceSeenAtByPlatform[platform] ?: 0L
        val isFreshSurfaceEntry = lastSurfaceSeen == 0L || (nowMs - lastSurfaceSeen) > entryCooldownResetMs
        lastSurfaceSeenAtByPlatform[platform] = nowMs

        if (!preferences.isTrackingEnabled(platform)) {
            return ScrollDecision.Allow(platform = platform, incremented = false)
        }

        val debounceMs = preferences.detectionSensitivity.debounceMs
        val lastCountAt = lastCountTimestampByPlatform[platform] ?: 0L
        val elapsedSinceLastCount = nowMs - lastCountAt

        var shouldIncrement = false

        // Optional: count reel #1 when first entering Reels/Shorts after >=15s away
        if (isFreshSurfaceEntry && preferences.countFirstReelOnOpen && (lastCountAt == 0L || elapsedSinceLastCount >= debounceMs)) {
            shouldIncrement = true
            recordBaselineSignals(platform, snapshot, nowMs)
        } else if (snapshot.eventType == SnapshotEventType.SCROLLED) {
            lastScrollEventAtByPlatform[platform] = nowMs
            shouldIncrement = evaluateScrollSignals(
                platform = platform,
                snapshot = snapshot,
                nowMs = nowMs,
                elapsedSinceLastCount = elapsedSinceLastCount,
                debounceMs = debounceMs,
                allowContentFallback = true
            )
        } else if (snapshot.eventType == SnapshotEventType.CONTENT_CHANGED) {
            val recentScrollAt = lastScrollEventAtByPlatform[platform] ?: 0L
            val inPostScrollWindow = recentScrollAt > 0L && (nowMs - recentScrollAt) <= postScrollContentWindowMs
            if (inPostScrollWindow) {
                shouldIncrement = evaluateScrollSignals(
                    platform = platform,
                    snapshot = snapshot,
                    nowMs = nowMs,
                    elapsedSinceLastCount = elapsedSinceLastCount,
                    debounceMs = debounceMs,
                    allowContentFallback = false
                )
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

    private fun evaluateScrollSignals(
        platform: SupportedPlatform,
        snapshot: SurfaceSnapshot,
        nowMs: Long,
        elapsedSinceLastCount: Long,
        debounceMs: Long,
        allowContentFallback: Boolean
    ): Boolean {
        val hasLastCount = lastCountTimestampByPlatform.containsKey(platform)
        val indexGuardMs = minOf(MIN_INDEX_GUARD_MS, debounceMs)

        // Signal 1: Adapter index transition (most accurate on ViewPager2 / RecyclerView)
        if (snapshot.fromIndex >= 0 || snapshot.toIndex >= 0) {
            val prevPair = lastIndexPairByPlatform[platform]
            val currentPair = snapshot.fromIndex to snapshot.toIndex
            if (prevPair != null && prevPair != currentPair) {
                if (!hasLastCount || elapsedSinceLastCount >= indexGuardMs) {
                    return true
                }
            } else if (prevPair == null && (!hasLastCount || elapsedSinceLastCount >= debounceMs)) {
                return true
            }
        }

        // Enforce sensitivity debounce for delta/fingerprint signals
        if (hasLastCount && elapsedSinceLastCount < debounceMs) {
            return false
        }

        // Signal 2: Substantial vertical scroll distance
        if (abs(snapshot.scrollDeltaY) >= MIN_SCROLL_DELTA_PX) {
            return true
        }
        if (snapshot.scrollY >= 0) {
            val prevY = lastScrollYByPlatform[platform]
            if (prevY != null && abs(snapshot.scrollY - prevY) >= MIN_SCROLL_DELTA_PX) {
                return true
            }
        }

        // Signal 3: Visible clip metadata/author fingerprint changed
        if (snapshot.contentFingerprint != 0) {
            val prevFp = lastFingerprintByPlatform[platform]
            if (prevFp != null && prevFp != snapshot.contentFingerprint) {
                return true
            }
        }

        // Signal 4: Confirmed scroll event on short-form pager/recycler when platform hides indices & metadata
        if (allowContentFallback) {
            val isScrollableContainer = snapshot.className.contains("ViewPager", ignoreCase = true) ||
                snapshot.className.contains("RecyclerView", ignoreCase = true) ||
                snapshot.contentHints.any {
                    it.contains("ViewPager", ignoreCase = true) || it.contains("RecyclerView", ignoreCase = true)
                }
            if (isScrollableContainer || !hasLastCount) {
                return true
            }
        }

        return false
    }

    private fun recordBaselineSignals(
        platform: SupportedPlatform,
        snapshot: SurfaceSnapshot,
        nowMs: Long
    ) {
        if (snapshot.fromIndex >= 0 || snapshot.toIndex >= 0) {
            lastIndexPairByPlatform[platform] = snapshot.fromIndex to snapshot.toIndex
        }
        if (snapshot.scrollY >= 0) {
            lastScrollYByPlatform[platform] = snapshot.scrollY
        }
        if (snapshot.contentFingerprint != 0) {
            lastFingerprintByPlatform[platform] = snapshot.contentFingerprint
        }
        lastSurfaceSeenAtByPlatform[platform] = nowMs
    }

    fun resetSessionCounters() {
        lastCountTimestampByPlatform.clear()
        lastIndexPairByPlatform.clear()
        lastScrollYByPlatform.clear()
        lastFingerprintByPlatform.clear()
        lastScrollEventAtByPlatform.clear()
        lastSurfaceSeenAtByPlatform.clear()
        lastActivePlatform = null
        lastConsecutiveTimestampMs = 0L
        consecutiveReelsCount = 0
    }

    companion object {
        const val MIN_INDEX_GUARD_MS = 450L
        const val MIN_SCROLL_DELTA_PX = 120
        const val DEFAULT_ENTRY_RESET_MS = 15_000L
        const val DEFAULT_POST_SCROLL_CONTENT_WINDOW_MS = 900L
        const val DEFAULT_SESSION_GAP_MS = 180_000L
    }
}
