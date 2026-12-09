package com.mindpulse.app.domain.engine

import com.mindpulse.app.domain.model.SupportedPlatform

enum class DetectedSurface {
    REELS,
    SHORTS,
    NONE
}

enum class IncrementReason {
    INDEX_CHANGE,
    FINGERPRINT_CHANGE,
    NONE
}

/**
 * Pure JVM-testable multi-signal classifier for short-form video surfaces
 * (Instagram Reels, YouTube Shorts, Facebook Reels, Snapchat Spotlight).
 */
object ShortFormClassifier {

    private val NON_FEED_TABS = setOf(
        "home",
        "feed",
        "feed_tab",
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

    private val IG_FALLBACK_ACTIONS = listOf("like", "comment", "share", "send", "audio", "remix", "reel by")
    private val YT_FALLBACK_ACTIONS = listOf("like", "dislike", "comment", "remix", "shorts")
    private val FB_FALLBACK_ACTIONS = listOf("like", "reaction", "comment", "share")
    private val FB_REELS_CONTEXT = listOf("reels", "reel by", "original audio", "audio", "follow")
    private val SNAP_FALLBACK_ACTIONS = listOf("spotlight", "subscribe", "favorite", "remix")

    fun detectSurface(platform: SupportedPlatform, snapshot: SurfaceSnapshot): DetectedSurface {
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

        if (structuralTokens.isEmpty() && lowerHints.isEmpty() && selectedTab.isEmpty() && !snapshot.hasRightRailActionStack) {
            return DetectedSurface.NONE
        }

        val hasPositiveViewId = lowerViewIds.any { id ->
            platform.positiveTokens.any { positive -> id.contains(positive) }
        }

        // Strict structural exclusions (DMs/search/story). Allow IG "direct_thread" when a positive Clips player ID is also on screen.
        val excludedHit = structuralTokens.any { token ->
            platform.excludedTokens.any { excluded ->
                if (platform == SupportedPlatform.INSTAGRAM && excluded == "direct_thread" && hasPositiveViewId) {
                    false
                } else {
                    token.contains(excluded)
                }
            }
        }
        if (excludedHit) {
            return DetectedSurface.NONE
        }

        if (platform == SupportedPlatform.FACEBOOK &&
            lowerHints.any {
                it.contains("what's on your mind") ||
                    it.contains("whats on your mind") ||
                    it.contains("create post")
            }
        ) {
            return DetectedSurface.NONE
        }

        if (!hasPositiveViewId &&
            lowerHints.any {
                it == "your story" ||
                    it.startsWith("send message") ||
                    it.startsWith("reply to ")
            }
        ) {
            return DetectedSurface.NONE
        }

        if (hasPositiveViewId) {
            return surfaceForPlatform(platform)
        }

        if (snapshot.isHomeFeedTabSelected) {
            return DetectedSurface.NONE
        }

        if (selectedTab.isNotEmpty() &&
            NON_FEED_TABS.any { tab -> selectedTab == tab || selectedTab.contains(tab) } &&
            !selectedTab.contains(platform.tabKeyword)
        ) {
            return DetectedSurface.NONE
        }

        if (selectedTab.contains(platform.tabKeyword) &&
            (snapshot.hasFullScreenVerticalFeed || snapshot.hasRightRailActionStack)
        ) {
            return surfaceForPlatform(platform)
        }

        // Meta Litho / obfuscated view-tree unlock: 3+ vertically stacked right-edge UFI controls while not on Home/Stories/NewsFeed
        if (snapshot.hasRightRailActionStack) {
            return surfaceForPlatform(platform)
        }

        if (!snapshot.hasFullScreenVerticalFeed) {
            return DetectedSurface.NONE
        }

        val matched = when (platform) {
            SupportedPlatform.INSTAGRAM -> {
                val actionHits = countDistinctKeywords(lowerHints, IG_FALLBACK_ACTIONS)
                actionHits >= 2 && (selectedTab.isEmpty() || selectedTab.contains("reels"))
            }

            SupportedPlatform.YOUTUBE -> {
                val actionHits = countDistinctKeywords(lowerHints, YT_FALLBACK_ACTIONS)
                val hasShortsSignal = lowerHints.any {
                    it.contains("shorts") || it.contains("remix") || it.contains("dislike")
                }
                actionHits >= 2 && hasShortsSignal
            }

            SupportedPlatform.FACEBOOK -> {
                val actionHits = countDistinctKeywords(lowerHints, FB_FALLBACK_ACTIONS)
                val hasContext = FB_REELS_CONTEXT.any { kw -> lowerHints.any { h -> h.contains(kw) } }
                actionHits >= 2 && hasContext
            }

            SupportedPlatform.SNAPCHAT -> {
                val hasSpotlightSignal = lowerViewIds.any { it.contains("opera_page_view") } ||
                    lowerHints.any { it.contains("spotlight") }
                hasSpotlightSignal && countDistinctKeywords(lowerHints, SNAP_FALLBACK_ACTIONS) >= 1
            }
        }

        return if (matched) surfaceForPlatform(platform) else DetectedSurface.NONE
    }

    fun surfaceForPlatform(platform: SupportedPlatform): DetectedSurface = when (platform) {
        SupportedPlatform.YOUTUBE -> DetectedSurface.SHORTS
        SupportedPlatform.INSTAGRAM,
        SupportedPlatform.FACEBOOK,
        SupportedPlatform.SNAPCHAT -> DetectedSurface.REELS
    }

    fun computeFingerprint(rawTokens: Collection<String>): String {
        val normalized = rawTokens
            .mapNotNull { token ->
                val cleaned = token.trim().replace(WHITESPACE_REGEX, " ")
                cleaned.takeIf { it.length >= 2 }
            }
            .distinctBy { it.lowercase() }
            .take(3)
        if (normalized.isEmpty()) return ""
        val joined = normalized.joinToString("|")
        return fnv1aHex(joined)
    }

    private fun countDistinctKeywords(hints: List<String>, keywords: List<String>): Int =
        keywords.count { keyword -> hints.any { hint -> hint == keyword || hint.contains(keyword) } }

    private fun fnv1aHex(input: String): String {
        var hash = -3750763034362895579L // 0xcbf29ce484222325UL
        val prime = 1099511628211L
        for (ch in input) {
            hash = hash xor ch.code.toLong()
            hash *= prime
        }
        return hash.toULong().toString(16).padStart(16, '0')
    }

    private val WHITESPACE_REGEX = Regex("\\s+")
}
