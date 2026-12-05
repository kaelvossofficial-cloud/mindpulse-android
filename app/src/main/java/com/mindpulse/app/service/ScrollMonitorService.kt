package com.mindpulse.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.mindpulse.app.data.repository.MindPulseRepository
import com.mindpulse.app.domain.engine.ScrollDetectionEngine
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
}

class ScrollMonitorService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val detectionEngine = ScrollDetectionEngine()

    private lateinit var repository: MindPulseRepository
    private lateinit var overlayManager: FloatingOverlayManager

    @Volatile
    private var latestPreferences: UserPreferences = UserPreferences()

    @Volatile
    private var latestSummary: DailySummary = DailySummary.empty("today", 40)

    @Volatile
    private var latestDetoxWindows: List<DetoxWindow> = emptyList()

    private var lastBlockLaunchMs: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            ScrollServiceEntryPoint::class.java
        )
        repository = entryPoint.repository()
        overlayManager = entryPoint.overlayManager()

        serviceScope.launch {
            repository.userPreferences.collectLatest { prefs ->
                latestPreferences = prefs
                if (!prefs.floatingPillEnabled) {
                    overlayManager.hidePill()
                }
            }
        }
        serviceScope.launch {
            repository.todaySummary.collectLatest { summary ->
                latestSummary = summary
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
        if (SupportedPlatform.fromPackageName(packageName) == null) {
            overlayManager.hidePill()
            return
        }

        val snapshot = captureSurfaceSnapshot(event, packageName)
        val nowMs = System.currentTimeMillis()
        val nowTime = LocalTime.now()
        val minuteOfDay = nowTime.hour * 60 + nowTime.minute
        val activeDetox = latestDetoxWindows.firstOrNull { it.isActiveAt(minuteOfDay) }

        val decision = detectionEngine.processEvent(
            snapshot = snapshot,
            nowMs = nowMs,
            preferences = latestPreferences,
            todayTotalCount = latestSummary.totalCount,
            activeDetoxWindow = activeDetox
        )

        when (decision) {
            is ScrollDecision.Ignore -> {
                overlayManager.hidePill()
            }
            is ScrollDecision.Allow -> {
                val projectedCount = if (decision.incremented) latestSummary.totalCount + 1 else latestSummary.totalCount
                if (decision.incremented) {
                    serviceScope.launch {
                        repository.recordReelScroll(decision.platform, 1)
                    }
                }
                if (latestPreferences.floatingPillEnabled) {
                    val state = NeuroState.fromProgress(projectedCount, latestPreferences.dailyLimit)
                    overlayManager.showOrUpdatePill(projectedCount, latestPreferences.dailyLimit, state)
                }
            }
            is ScrollDecision.SpeedBump -> {
                val projectedCount = latestSummary.totalCount + 1
                serviceScope.launch {
                    repository.recordReelScroll(decision.platform, 1)
                }
                if (latestPreferences.floatingPillEnabled) {
                    val state = NeuroState.fromProgress(projectedCount, latestPreferences.dailyLimit)
                    overlayManager.showOrUpdatePill(projectedCount, latestPreferences.dailyLimit, state)
                }
                overlayManager.showSpeedBumpBanner(decision.consecutiveReels)
            }
            is ScrollDecision.Block -> {
                overlayManager.hidePill()
                if (nowMs - lastBlockLaunchMs >= BLOCK_LAUNCH_COOLDOWN_MS) {
                    lastBlockLaunchMs = nowMs
                    triggerFeedBlock(decision.platform, decision.reason)
                }
            }
        }
    }

    override fun onInterrupt() {
        overlayManager.dismissAll()
    }

    override fun onDestroy() {
        super.onDestroy()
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
            todayCount = latestSummary.totalCount,
            dailyLimit = latestPreferences.dailyLimit,
            strictMode = latestPreferences.strictModeEnabled
        )
        startActivity(intent)
    }

    private fun captureSurfaceSnapshot(event: AccessibilityEvent, packageName: String): SurfaceSnapshot {
        val viewIds = ArrayList<String>(24)
        val hints = ArrayList<String>(16)

        event.text.forEach { cs ->
            val t = cs?.toString()?.trim()
            if (!t.isNullOrEmpty() && t.length <= 48) {
                hints += t
            }
        }
        event.contentDescription?.toString()?.trim()?.let { desc ->
            if (desc.isNotEmpty() && desc.length <= 48) hints += desc
        }

        val root = runCatching { rootInActiveWindow }.getOrNull()
        val source = runCatching { event.source }.getOrNull()
        collectTreeHints(source ?: root, viewIds, hints, maxNodes = MAX_INSPECTED_NODES)

        val scrollSig = computeScrollSignature(event, viewIds, hints)
        return SurfaceSnapshot(
            packageName = packageName,
            className = event.className?.toString().orEmpty(),
            viewIds = viewIds,
            contentHints = hints,
            scrollSignature = scrollSig,
            isScrollEvent = event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED
        )
    }

    private fun collectTreeHints(
        startNode: AccessibilityNodeInfo?,
        viewIds: MutableList<String>,
        hints: MutableList<String>,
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
                if (id.isNotBlank()) viewIds += id
            }
            node.className?.toString()?.let { cls ->
                if (cls.contains("ViewPager") || cls.contains("RecyclerView")) {
                    hints += cls
                }
            }
            node.contentDescription?.toString()?.trim()?.let { desc ->
                if (desc.isNotEmpty() && desc.length <= 48 && hints.size < 20) {
                    hints += desc
                }
            }
            val childCount = node.childCount.coerceAtMost(8)
            for (i in 0 until childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
    }

    private fun computeScrollSignature(
        event: AccessibilityEvent,
        viewIds: List<String>,
        hints: List<String>
    ): Int {
        var result = event.fromIndex
        result = 31 * result + event.toIndex
        result = 31 * result + event.itemCount
        result = 31 * result + event.scrollY
        result = 31 * result + (viewIds.firstOrNull()?.hashCode() ?: 0)
        result = 31 * result + (hints.firstOrNull()?.hashCode() ?: 0)
        return result
    }

    companion object {
        private const val MAX_INSPECTED_NODES = 40
        private const val BLOCK_LAUNCH_COOLDOWN_MS = 2500L
    }
}
