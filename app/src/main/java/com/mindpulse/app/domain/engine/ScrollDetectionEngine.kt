package com.mindpulse.app.domain.engine

import com.mindpulse.app.domain.model.BlockReason
import com.mindpulse.app.domain.model.DetoxWindow
import com.mindpulse.app.domain.model.ScrollDecision
import com.mindpulse.app.domain.model.SupportedPlatform
import com.mindpulse.app.domain.model.UserPreferences

data class SurfaceSnapshot(
    val packageName: String,
    val className: String = "",
    val viewIds: List<String> = emptyList(),
    val contentHints: List<String> = emptyList(),
    val scrollSignature: Int = 0,
    val isScrollEvent: Boolean = false
)

class ScrollDetectionEngine(
    private val debounceIntervalMs: Long = DEFAULT_DEBOUNCE_MS,
    private val signatureCooldownMs: Long = DEFAULT_SIGNATURE_COOLDOWN_MS,
    private val sessionGapResetMs: Long = DEFAULT_SESSION_GAP_MS
) {
    private val lastCountTimestampByPlatform = mutableMapOf<SupportedPlatform, Long>()
    private val lastSignatureByPlatform = mutableMapOf<SupportedPlatform, Pair<Int, Long>>()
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

        val hasExcludedToken = combinedTokens.any { token ->
            platform.excludedTokens.any { excluded -> token.contains(excluded) }
        }
        if (hasExcludedToken) return false

        val hasPositiveToken = combinedTokens.any { token ->
            platform.positiveTokens.any { positive -> token.contains(positive) }
        }
        if (hasPositiveToken) return true

        // Instagram / Spotlight sometimes render ViewPager2 inside a reels container without explicit viewId on root
        return platform == SupportedPlatform.INSTAGRAM &&
            combinedTokens.any { it.contains("viewpager2") } &&
            combinedTokens.any { it.contains("clips") || it.contains("reel") }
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

        // Policy priority: Freeze > Detox Window > Daily Cap Hard Stop
        if (blockingEnabled) {
            if (nowMs < preferences.freezeUntilMs) {
                return ScrollDecision.Block(platform, BlockReason.FREEZE_ACTIVE)
            }
            if (activeDetoxWindow != null) {
                return ScrollDecision.Block(platform, BlockReason.DETOX_WINDOW)
            }
            if (preferences.hardStopEnabled && todayTotalCount >= preferences.dailyLimit) {
                return ScrollDecision.Block(platform, BlockReason.DAILY_CAP)
            }
        }

        if (!snapshot.isScrollEvent || !preferences.isTrackingEnabled(platform)) {
            return ScrollDecision.Allow(platform = platform, incremented = false)
        }

        val lastCountAt = lastCountTimestampByPlatform[platform] ?: 0L
        if (lastCountAt > 0L && (nowMs - lastCountAt) < debounceIntervalMs) {
            return ScrollDecision.Allow(platform = platform, incremented = false)
        }

        if (snapshot.scrollSignature != 0) {
            val prevSig = lastSignatureByPlatform[platform]
            if (prevSig != null && prevSig.first == snapshot.scrollSignature && (nowMs - prevSig.second) < signatureCooldownMs) {
                return ScrollDecision.Allow(platform = platform, incremented = false)
            }
            lastSignatureByPlatform[platform] = snapshot.scrollSignature to nowMs
        }

        lastCountTimestampByPlatform[platform] = nowMs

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

    fun resetSessionCounters() {
        lastCountTimestampByPlatform.clear()
        lastSignatureByPlatform.clear()
        lastActivePlatform = null
        lastConsecutiveTimestampMs = 0L
        consecutiveReelsCount = 0
    }

    companion object {
        const val DEFAULT_DEBOUNCE_MS = 1200L
        const val DEFAULT_SIGNATURE_COOLDOWN_MS = 4000L
        const val DEFAULT_SESSION_GAP_MS = 180_000L
    }
}
