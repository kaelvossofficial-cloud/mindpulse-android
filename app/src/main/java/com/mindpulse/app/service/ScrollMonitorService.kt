package com.mindpulse.app.service

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.mindpulse.app.data.repository.MindPulseRepository
import com.mindpulse.app.domain.engine.EngagementEngine
import com.mindpulse.app.domain.engine.MetricsCalculator
import com.mindpulse.app.domain.engine.ScrollDetectionEngine
import com.mindpulse.app.domain.engine.SnapshotEventType
import com.mindpulse.app.domain.engine.SurfaceSnapshot
import com.mindpulse.app.domain.model.BlockReason
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.DetoxWindow
import com.mindpulse.app.domain.model.FriendRival
import com.mindpulse.app.domain.model.NeuroState
import com.mindpulse.app.domain.model.ScrollDecision
import com.mindpulse.app.domain.model.SupportedPlatform
import com.mindpulse.app.domain.model.UserPreferences
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.LocalDate
import java.time.LocalTime
import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ScrollServiceEntryPoint {
    fun repository(): MindPulseRepository
    fun overlayManager(): FloatingOverlayManager
    fun diagnosticsBus(): EngineDiagnosticsBus
}

class ScrollMonitorService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val detectionEngine = ScrollDetectionEngine()

    private lateinit var repository: MindPulseRepository
    private lateinit var overlayManager: FloatingOverlayManager
    private lateinit var diagnosticsBus: EngineDiagnosticsBus

    @Volatile
    private var latestPreferences: UserPreferences = UserPreferences()

    @Volatile
    private var latestSummary: DailySummary = DailySummary.empty("today", 40)

    @Volatile
    private var latestDetoxWindows: List<DetoxWindow> = emptyList()

    @Volatile
    private var latestFriends: List<FriendRival> = emptyList()

    @Volatile
    private var latestStreakDays: Int = 1

    @Volatile
    private var latestTodayLateNightCount: Int = 0

    @Volatile
    private var latestSessionsToday: Int = 0

    private val optimisticCount = AtomicInteger(0)
    private var lastSyncedDateKey: String = ""
    private var lastBlockLaunchMs: Long = 0L
    private var watchdogJob: Job? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            ScrollServiceEntryPoint::class.java
        )
        repository = entryPoint.repository()
        overlayManager = entryPoint.overlayManager()
        diagnosticsBus = entryPoint.diagnosticsBus()
        diagnosticsBus.setConnected(true)

        serviceScope.launch {
            repository.userPreferences.collectLatest { prefs ->
                latestPreferences = prefs
                if (!prefs.isPillVisibleAt(System.currentTimeMillis())) {
                    overlayManager.hideLivePillOnly()
                    stopForegroundWatchdog()
                }
            }
        }
        serviceScope.launch {
            repository.todaySummary.collectLatest { summary ->
                latestSummary = summary
                if (summary.dateKey != lastSyncedDateKey) {
                    lastSyncedDateKey = summary.dateKey
                    optimisticCount.set(summary.totalCount)
                } else {
                    optimisticCount.updateAndGet { current ->
                        if (summary.totalCount == 0 && current > 0) 0 else maxOf(current, summary.totalCount)
                    }
                }
            }
        }
        serviceScope.launch {
            repository.detoxWindows.collectLatest { windows ->
                latestDetoxWindows = windows
            }
        }
        serviceScope.launch {
            repository.friends.collectLatest { friends ->
                latestFriends = friends
            }
        }
        serviceScope.launch {
            repository.streakDays.collectLatest { streak ->
                latestStreakDays = streak
            }
        }
        serviceScope.launch {
            repository.todayEvents.collectLatest { events ->
                latestTodayLateNightCount = events.count { it.hourOfDay >= 22 || it.hourOfDay < 6 }
            }
        }
        serviceScope.launch {
            repository.completedFocusSessions.collectLatest { sessions ->
                val todayKey = LocalDate.now().toString()
                latestSessionsToday = sessions.count { it.dateKey == todayKey }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !::repository.isInitialized) return

        val eventPkg = event.packageName?.toString() ?: return

        if (eventPkg == applicationContext.packageName) {
            if (overlayManager.isPopupVisible()) {
                return
            }
            val clsName = event.className?.toString().orEmpty()
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && clsName.contains("Activity")) {
                overlayManager.hideLivePillOnly()
                stopForegroundWatchdog()
                detectionEngine.onLeftPlatform()
            }
            return
        }

        val activeRootNode = runCatching { rootInActiveWindow }.getOrNull()
        val activeRootPkg = activeRootNode?.packageName?.toString()

        if (eventPkg in IGNORED_SYSTEM_PACKAGES) {
            if (activeRootPkg != null &&
                activeRootPkg !in IGNORED_SYSTEM_PACKAGES &&
                activeRootPkg != applicationContext.packageName &&
                SupportedPlatform.fromPackageName(activeRootPkg) == null &&
                !overlayManager.isPopupVisible()
            ) {
                overlayManager.dismissLiveOverlays()
                stopForegroundWatchdog()
                detectionEngine.onLeftPlatform()
            }
            return
        }

        val effectivePkg = if (activeRootPkg != null && activeRootPkg !in IGNORED_SYSTEM_PACKAGES) {
            activeRootPkg
        } else {
            eventPkg
        }

        if (effectivePkg == applicationContext.packageName) {
            return
        }

        val platform = SupportedPlatform.fromPackageName(effectivePkg)
        if (platform == null) {
            if (!overlayManager.isPopupVisible()) {
                overlayManager.dismissLiveOverlays()
                stopForegroundWatchdog()
                detectionEngine.onLeftPlatform()
                diagnosticsBus.recordEvent(
                    packageName = effectivePkg,
                    platformLabel = "Other App",
                    inShortFormFeed = false,
                    decisionSummary = "Outside target apps",
                    incremented = false
                )
            }
            return
        }

        // Ignore stale events from a backgrounded supported app while another window owns the foreground
        if (activeRootPkg != null && activeRootPkg != eventPkg) {
            return
        }

        val snapshot = captureSurfaceSnapshot(event, effectivePkg, activeRootNode)
        val nowMs = System.currentTimeMillis()
        val todayDateKey = LocalDate.now().toString()
        val nowTime = LocalTime.now()
        val minuteOfDay = nowTime.hour * 60 + nowTime.minute
        val activeDetox = latestDetoxWindows.firstOrNull { it.isActiveAt(minuteOfDay) }

        val currentLiveCount = optimisticCount.get()
        val decision = detectionEngine.processEvent(
            snapshot = snapshot,
            nowMs = nowMs,
            preferences = latestPreferences,
            todayTotalCount = currentLiveCount,
            activeDetoxWindow = activeDetox,
            todayDateKey = todayDateKey
        )

        when (decision) {
            is ScrollDecision.Ignore -> {
                if (!overlayManager.isPopupVisible()) {
                    if (snapshot.eventType == SnapshotEventType.WINDOW_STATE) {
                        overlayManager.hideLivePillOnly()
                        stopForegroundWatchdog()
                    } else {
                        overlayManager.scheduleHideLivePill(350L)
                    }
                }
                diagnosticsBus.recordEvent(
                    packageName = effectivePkg,
                    platformLabel = platform.displayName,
                    inShortFormFeed = false,
                    decisionSummary = "Non-feed screen (${platform.shortName})",
                    incremented = false
                )
            }

            is ScrollDecision.Allow -> {
                val updatedCount = if (decision.incremented) {
                    optimisticCount.incrementAndGet()
                } else {
                    currentLiveCount
                }
                if (decision.incremented) {
                    serviceScope.launch {
                        repository.recordReelScroll(decision.platform, 1)
                    }
                }
                val pillVisible = latestPreferences.isPillVisibleAt(nowMs)
                if (pillVisible) {
                    overlayManager.showOrUpdateLivePill(buildHudData(updatedCount, decision.platform, nowMs))
                    startForegroundWatchdog()
                    if (decision.incremented && latestPreferences.pillRemindersEnabled) {
                        val rival = latestFriends.firstOrNull { it.isPrimaryRival } ?: latestFriends.firstOrNull()
                        EngagementEngine.pickPillReminder(
                            newCount = updatedCount,
                            dailyLimit = latestPreferences.dailyLimit,
                            hourOfDay = nowTime.hour,
                            primaryRivalName = rival?.displayName,
                            primaryRivalCount = rival?.dailyCount
                        )?.let { reminder ->
                            overlayManager.showPillReminder(reminder.headline, reminder.isUrgent)
                        }
                    }
                } else {
                    overlayManager.hideLivePillOnly()
                    stopForegroundWatchdog()
                }
                diagnosticsBus.recordEvent(
                    packageName = effectivePkg,
                    platformLabel = decision.platform.feedFeatureName,
                    inShortFormFeed = true,
                    decisionSummary = if (decision.incremented) "Counted +1 (#$updatedCount)" else "Watching feed",
                    incremented = decision.incremented
                )
            }

            is ScrollDecision.SpeedBump -> {
                val updatedCount = optimisticCount.incrementAndGet()
                serviceScope.launch {
                    repository.recordReelScroll(decision.platform, 1)
                }
                if (latestPreferences.isPillVisibleAt(nowMs)) {
                    overlayManager.showOrUpdateLivePill(buildHudData(updatedCount, decision.platform, nowMs))
                    startForegroundWatchdog()
                } else {
                    overlayManager.hideLivePillOnly()
                    stopForegroundWatchdog()
                }
                overlayManager.showSpeedBumpBanner(decision.consecutiveReels)
                diagnosticsBus.recordEvent(
                    packageName = effectivePkg,
                    platformLabel = decision.platform.feedFeatureName,
                    inShortFormFeed = true,
                    decisionSummary = "Speed bump (${decision.consecutiveReels} consecutive)",
                    incremented = true
                )
            }

            is ScrollDecision.Block -> {
                overlayManager.dismissLiveOverlays()
                stopForegroundWatchdog()
                diagnosticsBus.recordEvent(
                    packageName = effectivePkg,
                    platformLabel = decision.platform.feedFeatureName,
                    inShortFormFeed = true,
                    decisionSummary = "Blocked (${decision.reason.name})",
                    incremented = false
                )
                if (nowMs - lastBlockLaunchMs >= BLOCK_LAUNCH_COOLDOWN_MS) {
                    lastBlockLaunchMs = nowMs
                    triggerFeedBlock(decision.platform, decision.reason)
                }
            }
        }
    }

    override fun onInterrupt() {
        stopForegroundWatchdog()
        if (::diagnosticsBus.isInitialized) {
            diagnosticsBus.setConnected(false)
        }
        if (::overlayManager.isInitialized) {
            overlayManager.dismissAll()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopForegroundWatchdog()
        if (::diagnosticsBus.isInitialized) {
            diagnosticsBus.setConnected(false)
        }
        if (::overlayManager.isInitialized) {
            overlayManager.dismissAll()
        }
        serviceScope.cancel()
    }

    private fun startForegroundWatchdog() {
        if (watchdogJob?.isActive == true) return
        watchdogJob = serviceScope.launch {
            while (overlayManager.isLivePillVisible()) {
                delay(FOREGROUND_WATCHDOG_MS)
                if (!overlayManager.isLivePillVisible()) break
                if (overlayManager.isPopupVisible()) continue

                val rootPkg = runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
                if (rootPkg != null &&
                    rootPkg !in IGNORED_SYSTEM_PACKAGES &&
                    rootPkg != applicationContext.packageName &&
                    SupportedPlatform.fromPackageName(rootPkg) == null
                ) {
                    overlayManager.dismissLiveOverlays()
                    detectionEngine.onLeftPlatform()
                    break
                }
            }
        }
    }

    private fun stopForegroundWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = null
    }

    private fun buildHudData(count: Int, platform: SupportedPlatform, nowMs: Long): PillHudData {
        val prefs = latestPreferences
        val base = latestSummary
        val delta = (count - base.totalCount).coerceAtLeast(0)
        val liveSummary = if (delta > 0) {
            when (platform) {
                SupportedPlatform.INSTAGRAM -> base.copy(instagramCount = base.instagramCount + delta)
                SupportedPlatform.YOUTUBE -> base.copy(youtubeCount = base.youtubeCount + delta)
                SupportedPlatform.FACEBOOK -> base.copy(facebookCount = base.facebookCount + delta)
                SupportedPlatform.SNAPCHAT -> base.copy(snapchatCount = base.snapchatCount + delta)
            }
        } else {
            base
        }.copy(dailyLimit = prefs.dailyLimit)

        val focusScore = MetricsCalculator.computeFocusScore(
            todayCount = count,
            dailyLimit = prefs.dailyLimit,
            completedFocusSessionsToday = latestSessionsToday,
            lateNightCount = latestTodayLateNightCount
        )

        return PillHudData(
            todayCount = count,
            dailyLimit = prefs.dailyLimit,
            neuroState = NeuroState.fromProgress(count, prefs.dailyLimit),
            displayName = prefs.displayName,
            userAvatarId = prefs.avatarId,
            inviteCode = prefs.inviteCode,
            friends = latestFriends,
            platformLabel = platform.feedFeatureName,
            todaySummary = liveSummary,
            streakDays = latestStreakDays,
            focusScore = focusScore,
            tomorrowLocked = prefs.tomorrowLockDateKey == LocalDate.now().plusDays(1).toString(),
            freezeActive = nowMs < prefs.freezeUntilMs
        )
    }

    private fun triggerFeedBlock(platform: SupportedPlatform, reason: BlockReason) {
        performGlobalAction(GLOBAL_ACTION_BACK)
        val intent = BlockOverlayActivity.createIntent(
            context = this,
            platformName = platform.feedFeatureName,
            reason = reason,
            todayCount = optimisticCount.get().coerceAtLeast(latestSummary.totalCount),
            dailyLimit = latestPreferences.dailyLimit,
            strictMode = latestPreferences.strictModeEnabled
        )
        startActivity(intent)
    }

    private fun captureSurfaceSnapshot(
        event: AccessibilityEvent,
        packageName: String,
        activeRootNode: AccessibilityNodeInfo?
    ): SurfaceSnapshot {
        val metrics = resources.displayMetrics
        val screenWidth = metrics.widthPixels.coerceAtLeast(720)
        val screenHeight = metrics.heightPixels.coerceAtLeast(1280)

        val viewIds = ArrayList<String>(72)
        val hints = ArrayList<String>(48)
        val clipIdentityCandidates = LinkedHashSet<String>()

        val deltaX = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) event.scrollDeltaX else 0
        val deltaY = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) event.scrollDeltaY else 0
        val eventClass = event.className?.toString().orEmpty()
        val sourceNode = runCatching { event.source }.getOrNull()

        val isFeedScrollSource = if (event.eventType != AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            false
        } else if (isNonFeedScrollWidget(eventClass)) {
            false
        } else if (abs(deltaX) > abs(deltaY) && abs(deltaX) > ScrollDetectionEngine.MAX_HORIZONTAL_NOISE_PX) {
            false
        } else if (sourceNode != null) {
            val sourceClass = sourceNode.className?.toString().orEmpty()
            if (isNonFeedScrollWidget(sourceClass)) {
                false
            } else {
                val sourceBounds = Rect()
                sourceNode.getBoundsInScreen(sourceBounds)
                sourceBounds.height() >= (screenHeight * 0.50f) &&
                    sourceBounds.width() >= (screenWidth * 0.70f)
            }
        } else {
            eventClass.contains("ViewPager", ignoreCase = true) ||
                eventClass.contains("RecyclerView", ignoreCase = true)
        }

        var ancestor = sourceNode
        var depth = 0
        while (ancestor != null && depth < 4) {
            ancestor.viewIdResourceName?.let { id ->
                if (id.isNotBlank() && viewIds.size < MAX_VIEW_IDS) viewIds += id
            }
            ancestor = runCatching { ancestor.parent }.getOrNull()
            depth++
        }

        event.text.forEach { cs ->
            val t = cs?.toString()?.trim()
            if (!t.isNullOrEmpty() && t.length <= 64 && hints.size < MAX_HINTS) {
                hints += t
            }
        }
        event.contentDescription?.toString()?.trim()?.let { desc ->
            if (desc.isNotEmpty() && desc.length <= 64 && hints.size < MAX_HINTS) {
                hints += desc
            }
        }

        var hasFullScreenVerticalFeed = false
        var selectedTabLabel = ""

        val rootNode = activeRootNode ?: sourceNode
        if (rootNode != null) {
            val queue = ArrayDeque<AccessibilityNodeInfo>()
            queue.add(rootNode)
            var visited = 0
            val nodeBounds = Rect()

            while (queue.isNotEmpty() && visited < MAX_INSPECTED_NODES) {
                val node = queue.removeFirst()
                visited++

                val id = node.viewIdResourceName?.trim().orEmpty()
                if (id.isNotEmpty() && viewIds.size < MAX_VIEW_IDS) {
                    viewIds += id
                }

                val cls = node.className?.toString().orEmpty()
                node.getBoundsInScreen(nodeBounds)

                if (!hasFullScreenVerticalFeed &&
                    !cls.contains("HorizontalScrollView", ignoreCase = true) &&
                    (node.isScrollable ||
                        cls.contains("ViewPager", ignoreCase = true) ||
                        cls.contains("RecyclerView", ignoreCase = true)) &&
                    nodeBounds.height() >= (screenHeight * 0.52f) &&
                    nodeBounds.width() >= (screenWidth * 0.72f)
                ) {
                    hasFullScreenVerticalFeed = true
                }

                val txt = node.text?.toString()?.trim().orEmpty()
                val desc = node.contentDescription?.toString()?.trim().orEmpty()

                if (selectedTabLabel.isEmpty() && node.isSelected) {
                    val idLower = id.lowercase()
                    val isNavArea = nodeBounds.top >= (screenHeight * 0.78f) ||
                        cls.contains("Tab", ignoreCase = true) ||
                        idLower.contains("tab") ||
                        idLower.contains("pivot") ||
                        idLower.contains("navigation")
                    if (isNavArea) {
                        val candidateTab = when {
                            desc.length in 2..24 -> desc
                            txt.length in 2..24 -> txt
                            else -> ""
                        }
                        if (candidateTab.isNotEmpty()) {
                            selectedTabLabel = candidateTab.lowercase()
                        }
                    }
                }

                if (txt.isNotEmpty() && txt.length <= 64 && hints.size < MAX_HINTS) {
                    hints += txt
                }
                if (desc.isNotEmpty() && desc.length <= 64 && hints.size < MAX_HINTS) {
                    hints += desc
                }

                if (nodeBounds.top > (screenHeight * 0.08f) && nodeBounds.bottom < (screenHeight * 0.90f)) {
                    extractClipCandidate(txt)?.let { clipIdentityCandidates.add(it) }
                    extractClipCandidate(desc)?.let { clipIdentityCandidates.add(it) }
                }

                val childCount = node.childCount.coerceAtMost(MAX_CHILDREN_PER_NODE)
                for (i in 0 until childCount) {
                    val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
                    if (child.isVisibleToUser) {
                        queue.addLast(child)
                    }
                }
            }
        }

        val handlesFirst = clipIdentityCandidates.filter { it.startsWith("@") }
        val nonHandles = clipIdentityCandidates.filterNot { it.startsWith("@") }
        val clipIdentity = (handlesFirst + nonHandles).take(3).joinToString("|")

        val eventType = when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> SnapshotEventType.SCROLLED
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> SnapshotEventType.CONTENT_CHANGED
            else -> SnapshotEventType.WINDOW_STATE
        }

        return SurfaceSnapshot(
            packageName = packageName,
            className = eventClass,
            viewIds = viewIds,
            contentHints = hints,
            selectedTabLabel = selectedTabLabel,
            hasFullScreenVerticalFeed = hasFullScreenVerticalFeed,
            isFeedScrollSource = isFeedScrollSource,
            screenHeightPx = screenHeight,
            fromIndex = event.fromIndex,
            toIndex = event.toIndex,
            itemCount = event.itemCount,
            scrollDeltaX = deltaX,
            scrollDeltaY = deltaY,
            scrollY = event.scrollY,
            clipIdentity = clipIdentity,
            eventType = eventType
        )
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

    private fun extractClipCandidate(raw: String): String? {
        if (raw.length !in 3..64) return null
        if (STAT_OR_TIME_REGEX.matches(raw)) return null
        val lower = raw.lowercase()
        if (lower in STATIC_CHROME_LABELS) return null
        return raw
    }

    companion object {
        private const val MAX_INSPECTED_NODES = 160
        private const val MAX_CHILDREN_PER_NODE = 12
        private const val MAX_VIEW_IDS = 72
        private const val MAX_HINTS = 48
        private const val BLOCK_LAUNCH_COOLDOWN_MS = 2500L
        private const val FOREGROUND_WATCHDOG_MS = 1200L

        private val STAT_OR_TIME_REGEX = Regex("^[\\d.,\\s:/kKmMbB+%]+$")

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
            "send"
        )

        private val IGNORED_SYSTEM_PACKAGES = setOf(
            "com.android.systemui",
            "com.google.android.inputmethod.latin",
            "com.samsung.android.honeyboard",
            "com.touchtype.swiftkey",
            "android"
        )
    }
}
