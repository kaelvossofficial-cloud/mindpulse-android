package com.mindpulse.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.mindpulse.app.data.preferences.DailyCountPrefsStore
import com.mindpulse.app.data.repository.MindPulseRepository
import com.mindpulse.app.domain.engine.DetectedSurface
import com.mindpulse.app.domain.engine.EngagementEngine
import com.mindpulse.app.domain.engine.IncrementReason
import com.mindpulse.app.domain.engine.MetricsCalculator
import com.mindpulse.app.domain.engine.ScrollDetectionEngine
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
import java.util.concurrent.atomic.AtomicInteger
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
    fun dailyCountPrefsStore(): DailyCountPrefsStore
}

class ScrollMonitorService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val detectionEngine = ScrollDetectionEngine()

    private lateinit var repository: MindPulseRepository
    private lateinit var overlayManager: FloatingOverlayManager
    private lateinit var diagnosticsBus: EngineDiagnosticsBus
    private lateinit var dailyCountPrefsStore: DailyCountPrefsStore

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

    private var pendingExitPlatform: SupportedPlatform? = null
    private var pendingExitPkg: String = ""
    private var exitDebounceScheduled: Boolean = false

    private var lastLoggedSignature: String = ""

    private val exitDebounceRunnable = Runnable {
        exitDebounceScheduled = false
        val exitedPlatform = pendingExitPlatform
        val exitedPkg = pendingExitPkg
        pendingExitPlatform = null
        stopForegroundWatchdog()
        detectionEngine.onLeftPlatform(exitedPlatform)
        if (exitedPkg.isNotEmpty()) {
            logDetectorState(exitedPkg, DetectedSurface.NONE, "HIDDEN", IncrementReason.NONE)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            ScrollServiceEntryPoint::class.java
        )
        repository = entryPoint.repository()
        overlayManager = entryPoint.overlayManager()
        diagnosticsBus = entryPoint.diagnosticsBus()
        dailyCountPrefsStore = entryPoint.dailyCountPrefsStore()

        val initialDateKey = LocalDate.now().toString()
        lastSyncedDateKey = initialDateKey
        optimisticCount.set(dailyCountPrefsStore.getTotalCount(initialDateKey))

        overlayManager.attachAccessibilityServiceContext(this)
        diagnosticsBus.setConnected(true)
        Log.d(TAG, "pkg=${packageName} surface=NONE overlay=HIDDEN reason=SERVICE_CONNECTED count=${optimisticCount.get()}")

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
                val persistedTotal = dailyCountPrefsStore.getTotalCount(summary.dateKey)
                val targetTotal = maxOf(summary.totalCount, persistedTotal)
                if (summary.dateKey != lastSyncedDateKey) {
                    lastSyncedDateKey = summary.dateKey
                    optimisticCount.set(targetTotal)
                } else {
                    optimisticCount.updateAndGet { current ->
                        if (summary.totalCount == 0 && persistedTotal == 0 && current > 0) {
                            0
                        } else {
                            maxOf(current, targetTotal)
                        }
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
                cancelExitDebounce()
                overlayManager.hideLivePillOnly()
                stopForegroundWatchdog()
                detectionEngine.onLeftPlatform()
                logDetectorState(eventPkg, DetectedSurface.NONE, "HIDDEN", IncrementReason.NONE)
            }
            return
        }

        val (activeRootNode, extraRootsToRecycle) = resolveActiveAppRoot(eventPkg)
        try {
            val activeRootPkg = activeRootNode?.packageName?.toString()

            if (eventPkg in IGNORED_SYSTEM_PACKAGES) {
                if (activeRootPkg != null &&
                    activeRootPkg !in IGNORED_SYSTEM_PACKAGES &&
                    activeRootPkg != applicationContext.packageName &&
                    SupportedPlatform.fromPackageName(activeRootPkg) == null &&
                    !overlayManager.isPopupVisible()
                ) {
                    cancelExitDebounce()
                    overlayManager.dismissLiveOverlays()
                    stopForegroundWatchdog()
                    detectionEngine.onLeftPlatform()
                    logDetectorState(activeRootPkg, DetectedSurface.NONE, "HIDDEN", IncrementReason.NONE)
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
                    cancelExitDebounce()
                    overlayManager.dismissLiveOverlays()
                    stopForegroundWatchdog()
                    detectionEngine.onLeftPlatform()
                    logDetectorState(effectivePkg, DetectedSurface.NONE, "HIDDEN", IncrementReason.NONE)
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

            val metrics = resources.displayMetrics
            val snapshotRoot = if (activeRootPkg == null || activeRootPkg == effectivePkg) {
                activeRootNode
            } else {
                null
            }
            val snapshot = ShortFormDetector.captureSnapshot(
                event = event,
                packageName = effectivePkg,
                activeRootNode = snapshotRoot,
                screenWidthPx = metrics.widthPixels,
                screenHeightPx = metrics.heightPixels
            )

            val nowMs = System.currentTimeMillis()
            val todayDateKey = LocalDate.now().toString()
            if (todayDateKey != lastSyncedDateKey) {
                lastSyncedDateKey = todayDateKey
                optimisticCount.set(dailyCountPrefsStore.getTotalCount(todayDateKey))
            }

            val nowTime = LocalTime.now()
            val minuteOfDay = nowTime.hour * 60 + nowTime.minute
            val activeDetox = latestDetoxWindows.firstOrNull { it.isActiveAt(minuteOfDay) }

            val currentLiveCount = maxOf(
                optimisticCount.get(),
                dailyCountPrefsStore.getTotalCount(todayDateKey)
            )
            optimisticCount.set(currentLiveCount)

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
                        // 400ms grace debounce so brief UI flickers don't blink the overlay
                        scheduleExitGraceDebounce(platform, effectivePkg)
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
                    cancelExitDebounce()
                    val updatedCount = if (decision.incremented) {
                        val persisted = dailyCountPrefsStore.increment(decision.platform, 1, todayDateKey)
                        optimisticCount.set(persisted)
                        serviceScope.launch {
                            repository.recordReelScroll(decision.platform, 1)
                        }
                        persisted
                    } else {
                        currentLiveCount
                    }

                    val pillVisible = latestPreferences.isPillVisibleAt(nowMs)
                    if (pillVisible) {
                        overlayManager.showOrUpdateLivePill(buildHudData(updatedCount, decision.platform, nowMs, todayDateKey))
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

                    val reason = if (decision.incremented) detectionEngine.lastIncrementReason else IncrementReason.NONE
                    logDetectorState(
                        pkg = effectivePkg,
                        surface = detectionEngine.lastDetectedSurface,
                        overlayState = if (pillVisible) "SHOWN" else "HIDDEN",
                        reason = reason,
                        forceLog = decision.incremented
                    )

                    diagnosticsBus.recordEvent(
                        packageName = effectivePkg,
                        platformLabel = decision.platform.feedFeatureName,
                        inShortFormFeed = true,
                        decisionSummary = when {
                            decision.incremented -> "Counted +1 (#$updatedCount via ${reason.name})"
                            snapshot.isObstructedBySheet -> "Paused (comments/sheet open)"
                            else -> "Watching feed"
                        },
                        incremented = decision.incremented
                    )
                }

                is ScrollDecision.SpeedBump -> {
                    cancelExitDebounce()
                    val updatedCount = dailyCountPrefsStore.increment(decision.platform, 1, todayDateKey)
                    optimisticCount.set(updatedCount)
                    serviceScope.launch {
                        repository.recordReelScroll(decision.platform, 1)
                    }
                    val pillVisible = latestPreferences.isPillVisibleAt(nowMs)
                    if (pillVisible) {
                        overlayManager.showOrUpdateLivePill(buildHudData(updatedCount, decision.platform, nowMs, todayDateKey))
                        startForegroundWatchdog()
                    } else {
                        overlayManager.hideLivePillOnly()
                        stopForegroundWatchdog()
                    }
                    overlayManager.showSpeedBumpBanner(decision.consecutiveReels)
                    logDetectorState(
                        pkg = effectivePkg,
                        surface = detectionEngine.lastDetectedSurface,
                        overlayState = if (pillVisible) "SHOWN" else "HIDDEN",
                        reason = detectionEngine.lastIncrementReason,
                        forceLog = true
                    )
                    diagnosticsBus.recordEvent(
                        packageName = effectivePkg,
                        platformLabel = decision.platform.feedFeatureName,
                        inShortFormFeed = true,
                        decisionSummary = "Speed bump (${decision.consecutiveReels} consecutive)",
                        incremented = true
                    )
                }

                is ScrollDecision.Block -> {
                    cancelExitDebounce()
                    overlayManager.dismissLiveOverlays()
                    stopForegroundWatchdog()
                    logDetectorState(
                        pkg = effectivePkg,
                        surface = detectionEngine.lastDetectedSurface,
                        overlayState = "HIDDEN",
                        reason = IncrementReason.NONE,
                        forceLog = true
                    )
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
        } finally {
            ShortFormDetector.safeRecycle(activeRootNode)
            for (extra in extraRootsToRecycle) {
                ShortFormDetector.safeRecycle(extra)
            }
        }
    }

    override fun onInterrupt() {
        cancelExitDebounce()
        stopForegroundWatchdog()
        if (::diagnosticsBus.isInitialized) {
            diagnosticsBus.setConnected(false)
        }
        if (::overlayManager.isInitialized) {
            overlayManager.dismissAll()
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (::overlayManager.isInitialized) {
            overlayManager.detachAccessibilityServiceContext(this)
        }
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        cancelExitDebounce()
        stopForegroundWatchdog()
        if (::diagnosticsBus.isInitialized) {
            diagnosticsBus.setConnected(false)
        }
        if (::overlayManager.isInitialized) {
            overlayManager.detachAccessibilityServiceContext(this)
        }
        serviceScope.cancel()
    }

    private fun scheduleExitGraceDebounce(platform: SupportedPlatform, pkg: String) {
        if (exitDebounceScheduled) return
        exitDebounceScheduled = true
        pendingExitPlatform = platform
        pendingExitPkg = pkg
        overlayManager.scheduleHideLivePill(EXIT_GRACE_DEBOUNCE_MS)
        mainHandler.removeCallbacks(exitDebounceRunnable)
        mainHandler.postDelayed(exitDebounceRunnable, EXIT_GRACE_DEBOUNCE_MS)
    }

    private fun cancelExitDebounce() {
        exitDebounceScheduled = false
        pendingExitPlatform = null
        mainHandler.removeCallbacks(exitDebounceRunnable)
    }

    private fun startForegroundWatchdog() {
        if (watchdogJob?.isActive == true) return
        watchdogJob = serviceScope.launch {
            while (overlayManager.isLivePillVisible()) {
                delay(FOREGROUND_WATCHDOG_MS)
                if (!overlayManager.isLivePillVisible()) break
                if (overlayManager.isPopupVisible()) continue

                val (rootNode, extraNodes) = resolveActiveAppRoot("")
                val rootPkg = try {
                    rootNode?.packageName?.toString()
                } finally {
                    ShortFormDetector.safeRecycle(rootNode)
                    for (extra in extraNodes) {
                        ShortFormDetector.safeRecycle(extra)
                    }
                }

                if (rootPkg != null &&
                    rootPkg !in IGNORED_SYSTEM_PACKAGES &&
                    rootPkg != applicationContext.packageName &&
                    SupportedPlatform.fromPackageName(rootPkg) == null
                ) {
                    mainHandler.post {
                        cancelExitDebounce()
                        overlayManager.dismissLiveOverlays()
                        detectionEngine.onLeftPlatform()
                        logDetectorState(rootPkg, DetectedSurface.NONE, "HIDDEN", IncrementReason.NONE)
                    }
                    break
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveActiveAppRoot(eventPkg: String): Pair<AccessibilityNodeInfo?, List<AccessibilityNodeInfo>> {
        val extras = ArrayList<AccessibilityNodeInfo>()
        val directRoot = runCatching { rootInActiveWindow }.getOrNull()
        val directPkg = directRoot?.packageName?.toString()
        if (directRoot != null &&
            directPkg != null &&
            directPkg !in IGNORED_SYSTEM_PACKAGES &&
            directPkg != applicationContext.packageName
        ) {
            return directRoot to extras
        }
        if (directRoot != null) {
            extras.add(directRoot)
        }

        val allWindows = runCatching { windows }.getOrNull().orEmpty()
        var preferredRoot: AccessibilityNodeInfo? = null
        var fallbackAppRoot: AccessibilityNodeInfo? = null

        val sortedWindows = allWindows.sortedByDescending { it.layer }
        for (window in sortedWindows) {
            try {
                if (window.type == AccessibilityWindowInfo.TYPE_APPLICATION) {
                    val wRoot = runCatching { window.root }.getOrNull() ?: continue
                    val pkg = wRoot.packageName?.toString()
                    if (pkg.isNullOrBlank() || pkg in IGNORED_SYSTEM_PACKAGES || pkg == applicationContext.packageName) {
                        extras.add(wRoot)
                        continue
                    }
                    val isPriority = pkg == eventPkg || SupportedPlatform.fromPackageName(pkg) != null
                    if (isPriority && preferredRoot == null) {
                        preferredRoot = wRoot
                    } else if (fallbackAppRoot == null) {
                        fallbackAppRoot = wRoot
                    } else {
                        extras.add(wRoot)
                    }
                }
            } finally {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    runCatching { window.recycle() }
                }
            }
        }

        val chosen = preferredRoot ?: fallbackAppRoot
        if (chosen === preferredRoot && fallbackAppRoot != null) {
            extras.add(fallbackAppRoot)
        }
        return chosen to extras
    }

    private fun stopForegroundWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = null
    }

    private fun logDetectorState(
        pkg: String,
        surface: DetectedSurface,
        overlayState: String,
        reason: IncrementReason,
        forceLog: Boolean = false
    ) {
        val signature = "$pkg|${surface.name}|$overlayState|${reason.name}"
        if (forceLog || signature != lastLoggedSignature) {
            lastLoggedSignature = signature
            Log.d(
                TAG,
                "pkg=$pkg surface=${surface.name} overlay=$overlayState reason=${reason.name} count=${optimisticCount.get()}"
            )
        }
    }

    private fun buildHudData(
        count: Int,
        platform: SupportedPlatform,
        nowMs: Long,
        todayDateKey: String
    ): PillHudData {
        val prefs = latestPreferences
        val base = latestSummary
        val igCount = maxOf(base.instagramCount, dailyCountPrefsStore.getPlatformCount(SupportedPlatform.INSTAGRAM, todayDateKey))
        val ytCount = maxOf(base.youtubeCount, dailyCountPrefsStore.getPlatformCount(SupportedPlatform.YOUTUBE, todayDateKey))
        val fbCount = maxOf(base.facebookCount, dailyCountPrefsStore.getPlatformCount(SupportedPlatform.FACEBOOK, todayDateKey))
        val snapCount = maxOf(base.snapchatCount, dailyCountPrefsStore.getPlatformCount(SupportedPlatform.SNAPCHAT, todayDateKey))
        val liveSummary = DailySummary(
            dateKey = todayDateKey,
            instagramCount = igCount,
            youtubeCount = ytCount,
            facebookCount = fbCount,
            snapchatCount = snapCount,
            dailyLimit = prefs.dailyLimit
        )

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

    companion object {
        private const val TAG = FloatingOverlayManager.DETECTOR_LOG_TAG
        private const val EXIT_GRACE_DEBOUNCE_MS = 400L
        private const val BLOCK_LAUNCH_COOLDOWN_MS = 2500L
        private const val FOREGROUND_WATCHDOG_MS = 1200L

        private val IGNORED_SYSTEM_PACKAGES = setOf(
            "com.android.systemui",
            "com.google.android.inputmethod.latin",
            "com.samsung.android.honeyboard",
            "com.touchtype.swiftkey",
            "android"
        )
    }
}
