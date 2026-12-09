package com.mindpulse.app.service

import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.mindpulse.app.domain.engine.DetectedSurface
import com.mindpulse.app.domain.engine.ScrollDetectionEngine
import com.mindpulse.app.domain.engine.ShortFormClassifier
import com.mindpulse.app.domain.engine.SnapshotEventType
import com.mindpulse.app.domain.engine.SurfaceSnapshot
import com.mindpulse.app.domain.model.SupportedPlatform
import java.util.ArrayDeque
import kotlin.math.abs

/**
 * Multi-signal AccessibilityNodeInfo surface detector for Reels & Shorts (Engine v4).
 * Safely traverses visible nodes with bounded depth, geometric Right-Edge Action Rail
 * detection for Meta Litho / obfuscated trees, leaf-to-root ancestor climbing, and full
 * AccessibilityNodeInfo recycling on API < 34.
 */
object ShortFormDetector {

    private const val MAX_INSPECTED_NODES = 420
    private const val MAX_CHILDREN_PER_NODE = 28
    private const val MAX_VIEW_IDS = 180
    private const val MAX_HINTS = 140

    private val STAT_OR_TIME_REGEX = Regex("^[\\d.,\\s:/kKmMbB+%]+$")
    private val VOLATILE_STATS_REGEX = Regex(
        "\\b\\d+[.,]?\\d*\\s*[kKmMbB]?\\s*(likes?|comments?|views?|shares?|reactions?)\\b",
        RegexOption.IGNORE_CASE
    )
    private val VOLATILE_TIME_REGEX = Regex("\\b\\d{1,2}:\\d{2}\\b")

    private val STATIC_CHROME_LABELS = setOf(
        "like",
        "dislike",
        "comment",
        "comments",
        "share",
        "remix",
        "save",
        "subscribe",
        "subscribed",
        "follow",
        "following",
        "shorts",
        "reels",
        "spotlight",
        "play",
        "pause",
        "mute",
        "unmute",
        "more",
        "more options",
        "search",
        "camera",
        "home",
        "subscriptions",
        "you",
        "profile",
        "lens",
        "original audio",
        "create",
        "send",
        "sponsored",
        "ad"
    )

    private val EXPANDED_SHEET_IDS = listOf(
        "comment_list",
        "comments_list",
        "comments_sheet",
        "engagement_panel_content",
        "share_sheet",
        "sharesheet",
        "design_bottom_sheet"
    )

    private val COMMENT_INPUT_IDS = listOf(
        "comment_composer",
        "comment_input",
        "comment_box",
        "row_comment"
    )

    private val HOME_TAB_IDS = listOf(
        "feed_tab",
        "home_tab",
        "tab_home",
        "explore_tab",
        "search_tab",
        "profile_tab",
        "news_tab"
    )

    private val HOME_LIKE_TAB_PREFIXES = listOf(
        "home",
        "feed",
        "explore",
        "search",
        "subscriptions",
        "subs",
        "profile",
        "you",
        "friends",
        "marketplace",
        "notifications"
    )

    private val RIGHT_RAIL_KEYWORDS = listOf(
        "like",
        "react",
        "dislike",
        "comment",
        "share",
        "send",
        "remix",
        "audio",
        "music",
        "save",
        "more",
        "clips_ufi",
        "reel_dyn"
    )

    private val FINGERPRINT_AUTHOR_IDS = listOf("author", "username", "channel", "creator", "handle", "user_name")
    private val FINGERPRINT_CAPTION_IDS = listOf("caption", "description", "video_title", "reel_title", "title")
    private val FINGERPRINT_AUDIO_IDS = listOf("audio", "music", "sound", "song")

    fun detectSurface(platform: SupportedPlatform, snapshot: SurfaceSnapshot): DetectedSurface =
        ShortFormClassifier.detectSurface(platform, snapshot)

    fun captureSnapshot(
        event: AccessibilityEvent,
        packageName: String,
        activeRootNode: AccessibilityNodeInfo?,
        screenWidthPx: Int,
        screenHeightPx: Int
    ): SurfaceSnapshot {
        val screenWidth = screenWidthPx.coerceAtLeast(720)
        val screenHeight = screenHeightPx.coerceAtLeast(1280)

        val viewIds = ArrayList<String>(MAX_VIEW_IDS)
        val hints = ArrayList<String>(MAX_HINTS)
        val authorTokens = LinkedHashSet<String>()
        val captionTokens = LinkedHashSet<String>()
        val audioTokens = LinkedHashSet<String>()
        val fallbackContentTokens = LinkedHashSet<String>()

        val obtainedToRecycle = ArrayList<AccessibilityNodeInfo>(MAX_INSPECTED_NODES + 24)

        val deltaX = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) event.scrollDeltaX else 0
        val deltaY = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) event.scrollDeltaY else 0
        val eventClass = event.className?.toString().orEmpty()
        val sourceNode = runCatching { event.source }.getOrNull()?.also { obtainedToRecycle.add(it) }

        var isObstructedBySheet = eventClass.contains("EditText", ignoreCase = true)

        val isFeedScrollSource = if (event.eventType != AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            false
        } else if (isNonFeedScrollWidget(eventClass) || isCommentInputToken(eventClass)) {
            false
        } else if (abs(deltaX) > abs(deltaY) && abs(deltaX) > ScrollDetectionEngine.MAX_HORIZONTAL_NOISE_PX) {
            false
        } else if (sourceNode != null) {
            val sourceClass = sourceNode.className?.toString().orEmpty()
            val sourceId = sourceNode.viewIdResourceName?.trim().orEmpty()
            if (isNonFeedScrollWidget(sourceClass) || isCommentInputToken(sourceClass) || isCommentInputToken(sourceId)) {
                false
            } else {
                hasFeedSizedContainerOrAncestor(sourceNode, screenWidth, screenHeight, obtainedToRecycle)
            }
        } else {
            eventClass.contains("ViewPager", ignoreCase = true) ||
                eventClass.contains("RecyclerView", ignoreCase = true) ||
                eventClass.contains("LithoView", ignoreCase = true) ||
                eventClass.contains("ComponentHost", ignoreCase = true) ||
                (event.fromIndex >= 0 && event.toIndex >= 0 && event.itemCount >= 2) ||
                (abs(deltaY) >= (screenHeight * 0.04f).toInt() && abs(deltaY) > abs(deltaX) * 2)
        }

        // Climb ancestors from sourceNode up to 14 levels: gather viewIds AND find highest root if activeRootNode is null
        var highestAncestor: AccessibilityNodeInfo? = sourceNode
        var currentAncestor = runCatching { sourceNode?.parent }.getOrNull()
        var climbDepth = 0
        while (currentAncestor != null && climbDepth < 14) {
            obtainedToRecycle.add(currentAncestor)
            highestAncestor = currentAncestor
            if (climbDepth < 6) {
                currentAncestor.viewIdResourceName?.let { id ->
                    if (id.isNotBlank() && viewIds.size < MAX_VIEW_IDS) {
                        viewIds += id
                    }
                }
            }
            currentAncestor = runCatching { currentAncestor.parent }.getOrNull()
            climbDepth++
        }

        event.text.forEach { cs ->
            val t = cs?.toString()?.trim()
            if (!t.isNullOrEmpty() && t.length <= 280 && hints.size < MAX_HINTS) {
                hints += t.take(140)
            }
        }
        event.contentDescription?.toString()?.trim()?.let { desc ->
            if (desc.isNotEmpty() && desc.length <= 280 && hints.size < MAX_HINTS) {
                hints += desc.take(140)
            }
        }

        var hasFullScreenVerticalFeed = false
        var selectedTabLabel = ""
        var isHomeFeedTabSelected = false
        var hasCommentsSheetHeader = false
        var hasCommentInputHint = false

        val rightRailBuckets = HashSet<Int>()
        var minRailY = Int.MAX_VALUE
        var maxRailY = Int.MIN_VALUE
        val railBucketHeightPx = (screenHeight / 18).coerceAtLeast(40)

        val rootNode = activeRootNode ?: highestAncestor ?: sourceNode
        if (rootNode != null) {
            val queue = ArrayDeque<AccessibilityNodeInfo>()
            queue.add(rootNode)
            var visited = 0
            val nodeBounds = Rect()

            while (queue.isNotEmpty() && visited < MAX_INSPECTED_NODES) {
                val node = queue.removeFirst()
                visited++

                node.getBoundsInScreen(nodeBounds)
                // Always traverse root node (visited == 1) and children that intersect the viewport
                val isOnScreen = visited == 1 || (
                    nodeBounds.width() > 2 &&
                        nodeBounds.height() > 2 &&
                        nodeBounds.bottom > 0 &&
                        nodeBounds.top < screenHeight &&
                        nodeBounds.right > 0 &&
                        nodeBounds.left < screenWidth
                    )
                if (!isOnScreen) {
                    continue
                }

                val id = node.viewIdResourceName?.trim().orEmpty()
                val idLower = id.lowercase()
                if (id.isNotEmpty() && viewIds.size < MAX_VIEW_IDS) {
                    viewIds += id
                }

                val cls = node.className?.toString().orEmpty()
                val txt = node.text?.toString()?.trim().orEmpty()
                val desc = node.contentDescription?.toString()?.trim().orEmpty()
                val lowerTxt = txt.lowercase()
                val lowerDesc = desc.lowercase()

                // Precise Comment / Bottom-Sheet obstruction checks (ignores floating "direct_share" & collapsed sheet stubs)
                if (cls.contains("EditText", ignoreCase = true) && node.isFocused) {
                    isObstructedBySheet = true
                }
                if (isCommentInputToken(idLower) &&
                    nodeBounds.width() >= (screenWidth * 0.45f).toInt() &&
                    nodeBounds.height() >= 24
                ) {
                    isObstructedBySheet = true
                }
                if (EXPANDED_SHEET_IDS.any { idLower.contains(it) } &&
                    nodeBounds.height() >= (screenHeight * 0.28f).toInt() &&
                    nodeBounds.width() >= (screenWidth * 0.70f).toInt() &&
                    nodeBounds.bottom >= (screenHeight * 0.65f).toInt()
                ) {
                    isObstructedBySheet = true
                }

                if (lowerTxt == "comments" && nodeBounds.top < (screenHeight * 0.60f).toInt()) {
                    hasCommentsSheetHeader = true
                }
                if (lowerTxt.startsWith("add a comment") || lowerTxt.startsWith("write a comment")) {
                    hasCommentInputHint = true
                }

                if (!hasFullScreenVerticalFeed &&
                    !cls.contains("HorizontalScrollView", ignoreCase = true) &&
                    !isNonFeedScrollWidget(cls) &&
                    !EXPANDED_SHEET_IDS.any { idLower.contains(it) } &&
                    (node.isScrollable ||
                        cls.contains("ViewPager", ignoreCase = true) ||
                        cls.contains("RecyclerView", ignoreCase = true) ||
                        cls.contains("LithoView", ignoreCase = true) ||
                        cls.contains("ComponentHost", ignoreCase = true)) &&
                    nodeBounds.height() >= (screenHeight * 0.48f).toInt() &&
                    nodeBounds.width() >= (screenWidth * 0.70f).toInt()
                ) {
                    hasFullScreenVerticalFeed = true
                }

                // Bottom-bar / selected tab classification
                val inBottomNavBar = nodeBounds.top >= (screenHeight * 0.78f).toInt() ||
                    cls.contains("Tab", ignoreCase = true) ||
                    idLower.contains("tab") ||
                    idLower.contains("pivot") ||
                    idLower.contains("navigation")
                if (node.isSelected && inBottomNavBar) {
                    when {
                        idLower.contains("clips_tab") || idLower.contains("reels_tab") -> {
                            selectedTabLabel = "reels"
                        }
                        idLower.contains("shorts_pivot") || idLower.contains("shorts_tab") -> {
                            selectedTabLabel = "shorts"
                        }
                        HOME_TAB_IDS.any { idLower.contains(it) } -> {
                            isHomeFeedTabSelected = true
                        }
                    }
                    val candidateTab = when {
                        desc.length in 2..42 -> desc
                        txt.length in 2..42 -> txt
                        else -> ""
                    }
                    if (candidateTab.isNotEmpty()) {
                        val candidateLower = candidateTab.lowercase()
                        if (selectedTabLabel.isEmpty()) {
                            selectedTabLabel = candidateLower
                        }
                        val isHomeLike = HOME_LIKE_TAB_PREFIXES.any { prefix ->
                            candidateLower == prefix || candidateLower.startsWith("$prefix,") || candidateLower.startsWith("$prefix tab")
                        }
                        if (isHomeLike && !candidateLower.contains("reels") && !candidateLower.contains("shorts") && !candidateLower.contains("spotlight")) {
                            isHomeFeedTabSelected = true
                        }
                    }
                }

                // Geometric Right-Edge Vertical Action Rail detection (Facebook Litho & Instagram UFI)
                val inRightRail = nodeBounds.left >= (screenWidth * 0.68f).toInt() &&
                    nodeBounds.width() <= (screenWidth * 0.32f).toInt() &&
                    nodeBounds.top >= (screenHeight * 0.18f).toInt() &&
                    nodeBounds.bottom <= (screenHeight * 0.94f).toInt() &&
                    nodeBounds.height() in 16..(screenHeight * 0.24f).toInt()
                if (inRightRail) {
                    val hasRailSemantic = node.isClickable ||
                        RIGHT_RAIL_KEYWORDS.any { kw ->
                            idLower.contains(kw) || lowerTxt.contains(kw) || lowerDesc.contains(kw)
                        }
                    if (hasRailSemantic) {
                        val cy = nodeBounds.centerY()
                        rightRailBuckets.add(cy / railBucketHeightPx)
                        if (cy < minRailY) minRailY = cy
                        if (cy > maxRailY) maxRailY = cy
                    }
                }

                if (txt.isNotEmpty() && txt.length <= 280 && hints.size < MAX_HINTS) {
                    hints += txt.take(140)
                }
                if (desc.isNotEmpty() && desc.length <= 280 && hints.size < MAX_HINTS) {
                    hints += desc.take(140)
                }

                // Metadata fingerprint extraction up to 0.98 * screenHeight (excluding bottom tab nav controls)
                val isNavControl = nodeBounds.top >= (screenHeight * 0.88f).toInt() &&
                    (node.isSelected || idLower.contains("tab") || idLower.contains("pivot"))
                if (!isNavControl &&
                    nodeBounds.top >= (screenHeight * 0.06f).toInt() &&
                    nodeBounds.bottom <= (screenHeight * 0.98f).toInt()
                ) {
                    val candidateText = extractMetadataCandidate(txt)
                    val candidateDesc = extractMetadataCandidate(desc)
                    when {
                        FINGERPRINT_AUTHOR_IDS.any { idLower.contains(it) } -> {
                            candidateText?.let { authorTokens.add(it) }
                            candidateDesc?.let { authorTokens.add(it) }
                        }
                        FINGERPRINT_CAPTION_IDS.any { idLower.contains(it) } -> {
                            candidateText?.let { captionTokens.add(it) }
                            candidateDesc?.let { captionTokens.add(it) }
                        }
                        FINGERPRINT_AUDIO_IDS.any { idLower.contains(it) } -> {
                            candidateText?.let { audioTokens.add(it) }
                            candidateDesc?.let { audioTokens.add(it) }
                        }
                        else -> {
                            candidateText?.let {
                                if (it.startsWith("@")) authorTokens.add(it) else fallbackContentTokens.add(it)
                            }
                            candidateDesc?.let {
                                if (it.startsWith("@")) authorTokens.add(it) else fallbackContentTokens.add(it)
                            }
                        }
                    }
                }

                val childCount = node.childCount.coerceAtMost(MAX_CHILDREN_PER_NODE)
                for (i in 0 until childCount) {
                    val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
                    obtainedToRecycle.add(child)
                    if (child.isVisibleToUser || child.childCount > 0) {
                        queue.addLast(child)
                    }
                }
            }
        }

        if (hasCommentsSheetHeader && hasCommentInputHint) {
            isObstructedBySheet = true
        }

        val hasRightRailActionStack = rightRailBuckets.size >= 3 &&
            maxRailY > minRailY &&
            (maxRailY - minRailY) >= (screenHeight * 0.12f).toInt()

        // Prefer stable author + caption metadata; only use audio/fallback tokens when author & caption are absent
        val primaryMeta = authorTokens + captionTokens
        val orderedFingerprintInputs = when {
            primaryMeta.isNotEmpty() -> primaryMeta
            audioTokens.isNotEmpty() -> audioTokens
            else -> fallbackContentTokens
        }
        val fingerprint = ShortFormClassifier.computeFingerprint(orderedFingerprintInputs)

        val eventType = when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> SnapshotEventType.SCROLLED
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> SnapshotEventType.CONTENT_CHANGED
            else -> SnapshotEventType.WINDOW_STATE
        }

        val isEmptyFrame = rootNode == null &&
            viewIds.isEmpty() &&
            hints.isEmpty() &&
            !hasFullScreenVerticalFeed &&
            !hasRightRailActionStack

        try {
            return SurfaceSnapshot(
                packageName = packageName,
                className = eventClass,
                viewIds = viewIds,
                contentHints = hints,
                selectedTabLabel = selectedTabLabel,
                isHomeFeedTabSelected = isHomeFeedTabSelected,
                isObstructedBySheet = isObstructedBySheet,
                hasFullScreenVerticalFeed = hasFullScreenVerticalFeed,
                hasRightRailActionStack = hasRightRailActionStack,
                isEmptyFrame = isEmptyFrame,
                isFeedScrollSource = isFeedScrollSource,
                screenHeightPx = screenHeight,
                fromIndex = event.fromIndex,
                toIndex = event.toIndex,
                itemCount = event.itemCount,
                scrollDeltaX = deltaX,
                scrollDeltaY = deltaY,
                scrollY = event.scrollY,
                clipIdentity = fingerprint,
                eventType = eventType
            )
        } finally {
            for (node in obtainedToRecycle) {
                safeRecycle(node)
            }
        }
    }

    @Suppress("DEPRECATION")
    fun safeRecycle(node: AccessibilityNodeInfo?) {
        if (node == null) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching { node.recycle() }
        }
    }

    private fun hasFeedSizedContainerOrAncestor(
        sourceNode: AccessibilityNodeInfo,
        screenWidth: Int,
        screenHeight: Int,
        obtainedToRecycle: MutableList<AccessibilityNodeInfo>
    ): Boolean {
        val bounds = Rect()
        sourceNode.getBoundsInScreen(bounds)
        if (bounds.height() >= (screenHeight * 0.45f).toInt() && bounds.width() >= (screenWidth * 0.65f).toInt()) {
            return true
        }
        var ancestor = runCatching { sourceNode.parent }.getOrNull()
        var steps = 0
        while (ancestor != null && steps < 3) {
            obtainedToRecycle.add(ancestor)
            val ancClass = ancestor.className?.toString().orEmpty()
            val ancId = ancestor.viewIdResourceName?.trim().orEmpty()
            if (isNonFeedScrollWidget(ancClass) || isCommentInputToken(ancId)) {
                return false
            }
            ancestor.getBoundsInScreen(bounds)
            if (bounds.height() >= (screenHeight * 0.45f).toInt() && bounds.width() >= (screenWidth * 0.65f).toInt()) {
                return true
            }
            ancestor = runCatching { ancestor.parent }.getOrNull()
            steps++
        }
        return false
    }

    private fun isCommentInputToken(raw: String): Boolean {
        if (raw.isEmpty()) return false
        val lower = raw.lowercase()
        if (lower.contains("dyn_comment") || lower.contains("comment_button") || lower.contains("comments_button")) {
            return false
        }
        return COMMENT_INPUT_IDS.any { lower.contains(it) }
    }

    private fun isNonFeedScrollWidget(className: String): Boolean {
        if (className.isEmpty()) return false
        return className.contains("SeekBar", ignoreCase = true) ||
            className.contains("ProgressBar", ignoreCase = true) ||
            className.contains("TextView", ignoreCase = true) ||
            className.contains("EditText", ignoreCase = true) ||
            className.contains("HorizontalScrollView", ignoreCase = true) ||
            className.contains("WebView", ignoreCase = true) ||
            className.contains("TabLayout", ignoreCase = true)
    }

    private fun extractMetadataCandidate(raw: String): String? {
        if (raw.length !in 3..300) return null
        val cleaned = raw
            .replace(VOLATILE_STATS_REGEX, "")
            .replace(VOLATILE_TIME_REGEX, "")
            .trim()
            .take(48)
        if (cleaned.length < 3) return null
        if (STAT_OR_TIME_REGEX.matches(cleaned)) return null
        val lower = cleaned.lowercase()
        if (lower in STATIC_CHROME_LABELS) return null
        return cleaned
    }
}
