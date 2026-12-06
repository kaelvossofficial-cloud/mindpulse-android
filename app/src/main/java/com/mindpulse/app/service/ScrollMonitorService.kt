package com.mindpulse.app.service

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.mindpulse.app.data.repository.MindPulseRepository
import com.mindpulse.app.domain.engine.ScrollDetectionEngine
import com.mindpulse.app.domain.engine.SnapshotEventType
import com.mindpulse.app.domain.engine.SurfaceSnapshot
import com.mindpulse.app.domain.model.BlockReason
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.DetoxWindow
import com.mindpulse.app.domain.model.NeuroState
import com.mindpulse.app.domain.model.ScrollDecision
import com.mindpulse.app.domain.model.SupportedPlatform
import com.mindpulse.app.domain.model.UserPreferences
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.LocalTime
import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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

    private val optimisticCount = AtomicInteger(0)
    private var lastSyncedDateKey: String = ""
    private var lastBlockLaunchMs: Long = 0L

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
                if (!prefs.floatingPillEnabled) {
                    overlayManager.hidePillImmediately()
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
                        // Keep higher optimistic value during rapid swipes, but accept resets to 0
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
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !::repository.isInitialized) return

        val packageName = event.packageName?.toString() ?: return

        // Never destroy the floating pill when SystemUI notifications, keyboard, or MindPulse itself emit window events
        if (packageName in IGNORED_SYSTEM_PACKAGES || packageName == applicationContext.packageName) {
            return
        }

        val platform = SupportedPlatform.fromPackageName(packageName)
        if (platform == null) {
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                overlayManager.hidePillImmediately()
                diagnosticsBus.recordEvent(
                    packageName = packageName,
                    platformLabel = "Other App",
                    inShortFormFeed = false,
                    decisionSummary = "Outside target apps",
                    incremented = false
                )
            }
            return
        }

        val snapshot = captureSurfaceSnapshot(event, packageName)
        val nowMs = System.currentTimeMillis()
        val nowTime = LocalTime.now()
        val minuteOfDay = nowTime.hour * 60 + nowTime.minute
        val activeDetox = latestDetoxWindows.firstOrNull { it.isActiveAt(minuteOfDay) }

        val currentLiveCount = optimisticCount.get()
        val decision = detectionEngine.processEvent(
            snapshot = snapshot,
            nowMs = nowMs,
            preferences = latestPreferences,
            todayTotalCount = currentLiveCount,
            activeDetoxWindow = activeDetox
        )

        when (decision) {
            is ScrollDecision.Ignore -> {
                // Use grace hysteresis inside supported apps so transient overlays don't flicker the pill
                if (snapshot.eventType == SnapshotEventType.WINDOW_STATE) {
                    overlayManager.scheduleHidePill(1400L)
                } else {
                    overlayManager.scheduleHidePill(1800L)
                }
                diagnosticsBus.recordEvent(
                    packageName = packageName,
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
                if (latestPreferences.floatingPillEnabled) {
                    val state = NeuroState.fromProgress(updatedCount, latestPreferences.dailyLimit)
                    overlayManager.showOrUpdatePill(updatedCount, latestPreferences.dailyLimit, state)
                }
                diagnosticsBus.recordEvent(
                    packageName = packageName,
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
                if (latestPreferences.floatingPillEnabled) {
                    val state = NeuroState.fromProgress(updatedCount, latestPreferences.dailyLimit)
                    overlayManager.showOrUpdatePill(updatedCount, latestPreferences.dailyLimit, state)
                }
                overlayManager.showSpeedBumpBanner(decision.consecutiveReels)
                diagnosticsBus.recordEvent(
                    packageName = packageName,
                    platformLabel = decision.platform.feedFeatureName,
                    inShortFormFeed = true,
                    decisionSummary = "Speed bump (${decision.consecutiveReels} consecutive)",
                    incremented = true
                )
            }
            is ScrollDecision.Block -> {
                overlayManager.hidePillImmediately()
                diagnosticsBus.recordEvent(
                    packageName = packageName,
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
        if (::diagnosticsBus.isInitialized) {
            diagnosticsBus.setConnected(false)
        }
        if (::overlayManager.isInitialized) {
            overlayManager.dismissAll()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::diagnosticsBus.isInitialized) {
            diagnosticsBus.setConnected(false)
        }
        if (::overlayManager.isInitialized) {
            overlayManager.dismissAll()
        }
        serviceScope.cancel()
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

    private fun captureSurfaceSnapshot(event: AccessibilityEvent, packageName: String): SurfaceSnapshot {
        val viewIds = ArrayList<String>(48)
        val hints = ArrayList<String>(32)
        val fingerprintParts = ArrayList<String>(8)

        event.text.forEach { cs ->
            val t = cs?.toString()?.trim()
            if (!t.isNullOrEmpty() && t.length <= 64) {
                hints += t
                if (isStableFingerprintText(t)) fingerprintParts += t
            }
        }
        event.contentDescription?.toString()?.trim()?.let { desc ->
            if (desc.isNotEmpty() && desc.length <= 64) {
                hints += desc
                if (isStableFingerprintText(desc)) fingerprintParts += desc
            }
        }

        // 1. Inspect source node + up to 4 ancestors so nested recycler/pager views retain container IDs
        val sourceNode = runCatching { event.source }.getOrNull()
        var ancestor = sourceNode
        var depth = 0
        while (ancestor != null && depth < 4) {
            ancestor.viewIdResourceName?.let { if (it.isNotBlank()) viewIds += it }
            ancestor.className?.toString()?.let { if (it.isNotBlank()) hints += it }
            ancestor = runCatching { ancestor.parent }.getOrNull()
            depth++
        }

        // 2. Always inspect rootInActiveWindow BFS up to MAX_INSPECTED_NODES so window-level feed containers are never missed
        val rootNode = runCatching { rootInActiveWindow }.getOrNull()
        collectTreeHints(
            startNode = rootNode ?: sourceNode,
            viewIds = viewIds,
            hints = hints,
            fingerprintParts = fingerprintParts,
            maxNodes = MAX_INSPECTED_NODES
        )

        val deltaY = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) event.scrollDeltaY else 0
        val eventType = when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> SnapshotEventType.SCROLLED
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> SnapshotEventType.CONTENT_CHANGED
            else -> SnapshotEventType.WINDOW_STATE
        }
        val fingerprint = fingerprintParts.take(6).joinToString("|").hashCode()
        val scrollSig = computeScrollSignature(event, viewIds, fingerprint)

        return SurfaceSnapshot(
            packageName = packageName,
            className = event.className?.toString().orEmpty(),
            viewIds = viewIds,
            contentHints = hints,
            fromIndex = event.fromIndex,
            toIndex = event.toIndex,
            itemCount = event.itemCount,
            scrollDeltaY = deltaY,
            scrollY = event.scrollY,
            contentFingerprint = fingerprint,
            scrollSignature = scrollSig,
            eventType = eventType
        )
    }

    private fun collectTreeHints(
        startNode: AccessibilityNodeInfo?,
        viewIds: MutableList<String>,
        hints: MutableList<String>,
        fingerprintParts: MutableList<String>,
        maxNodes: Int
    ) {
        if (startNode == null) return
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(startNode)
        var visited = 0

        while (queue.isNotEmpty() && visited < maxNodes) {
            val node = queue.removeFirst()
            visited++
            node.viewIdResourceName?.let { id ->
                if (id.isNotBlank() && viewIds.size < 64) viewIds += id
            }
            node.className?.toString()?.let { cls ->
                if ((cls.contains("ViewPager") || cls.contains("RecyclerView")) && hints.size < 40) {
                    hints += cls
                }
            }
            node.text?.toString()?.trim()?.let { txt ->
                if (txt.isNotEmpty() && txt.length <= 64) {
                    if (hints.size < 40) hints += txt
                    if (fingerprintParts.size < 8 && isStableFingerprintText(txt)) {
                        fingerprintParts += txt
                    }
                }
            }
            node.contentDescription?.toString()?.trim()?.let { desc ->
                if (desc.isNotEmpty() && desc.length <= 64) {
                    if (hints.size < 40) hints += desc
                    if (fingerprintParts.size < 8 && isStableFingerprintText(desc)) {
                        fingerprintParts += desc
                    }
                }
            }
            val childCount = node.childCount.coerceAtMost(10)
            for (i in 0 until childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
    }

    private fun isStableFingerprintText(text: String): Boolean {
        if (text.length < 3) return false
        // Skip dynamic video timecodes like 0:12 / 1:05 or pure numbers
        if (text.all { it.isDigit() || it == ':' || it == '/' || it == ' ' }) return false
        return true
    }

    private fun computeScrollSignature(
        event: AccessibilityEvent,
        viewIds: List<String>,
        fingerprint: Int
    ): Int {
        var result = event.fromIndex
        result = 31 * result + event.toIndex
        result = 31 * result + event.itemCount
        result = 31 * result + event.scrollY
        result = 31 * result + fingerprint
        result = 31 * result + (viewIds.firstOrNull()?.hashCode() ?: 0)
        return result
    }

    companion object {
        private const val MAX_INSPECTED_NODES = 120
        private const val BLOCK_LAUNCH_COOLDOWN_MS = 2500L
        private val IGNORED_SYSTEM_PACKAGES = setOf(
            "com.android.systemui",
            "com.google.android.inputmethod.latin",
            "com.samsung.android.honeyboard",
            "android"
        )
    }
}
