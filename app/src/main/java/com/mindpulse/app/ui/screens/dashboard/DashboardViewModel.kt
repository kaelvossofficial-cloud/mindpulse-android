package com.mindpulse.app.ui.screens.dashboard

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mindpulse.app.data.repository.MindPulseRepository
import com.mindpulse.app.domain.engine.DailyQuest
import com.mindpulse.app.domain.engine.EngagementEngine
import com.mindpulse.app.domain.engine.FocusRank
import com.mindpulse.app.domain.engine.MetricsCalculator
import com.mindpulse.app.domain.engine.MilestoneBadge
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.DetoxWindow
import com.mindpulse.app.domain.model.FocusSession
import com.mindpulse.app.domain.model.FriendRival
import com.mindpulse.app.domain.model.ScrollEvent
import com.mindpulse.app.domain.model.UserPreferences
import com.mindpulse.app.service.EngineDiagnostics
import com.mindpulse.app.service.EngineDiagnosticsBus
import com.mindpulse.app.service.FloatingOverlayManager
import com.mindpulse.app.service.PermissionSnapshot
import com.mindpulse.app.service.PermissionStatusChecker
import com.mindpulse.app.service.PillHudData
import com.mindpulse.app.service.ReceiptShareHelper
import com.mindpulse.app.widget.WidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardUiState(
    val preferences: UserPreferences = UserPreferences(),
    val todaySummary: DailySummary = DailySummary.empty("today", 40),
    val friends: List<FriendRival> = emptyList(),
    val streakDays: Int = 1,
    val focusScore: Int = 100,
    val todayWatchTimeFormatted: String = "0m",
    val completedSessionsToday: Int = 0,
    val permissions: PermissionSnapshot = PermissionSnapshot(),
    val diagnostics: EngineDiagnostics = EngineDiagnostics(),
    val freezeRemainingSeconds: Long = 0L,
    val focusRemainingSeconds: Long = 0L,
    val pillHiddenRemainingSeconds: Long = 0L,
    val tomorrowLocked: Boolean = false,
    val annualPaceHeadline: String = "Clean slate today.",
    val focusRank: FocusRank = EngagementEngine.computeFocusRank(emptyList(), 0, 1, 0),
    val dailyQuests: List<DailyQuest> = emptyList(),
    val badges: List<MilestoneBadge> = emptyList(),
    val greeting: String = "Good day"
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: MindPulseRepository,
    private val overlayManager: FloatingOverlayManager,
    diagnosticsBus: EngineDiagnosticsBus
) : ViewModel() {

    private val permissionFlow = MutableStateFlow(PermissionStatusChecker.inspect(context))
    private var completingSession = false

    private val tickerFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1000L)
        }
    }

    private data class CoreDashboardInputs(
        val prefs: UserPreferences,
        val summary: DailySummary,
        val streak: Int,
        val todayEvents: List<ScrollEvent>,
        val sessions: List<FocusSession>,
        val friends: List<FriendRival>,
        val allTimeSummaries: List<DailySummary>,
        val detoxWindows: List<DetoxWindow>
    )

    private val coreInputsFlow = combine(
        repository.userPreferences,
        repository.todaySummary,
        repository.streakDays,
        combine(repository.todayEvents, repository.completedFocusSessions) { e, s -> e to s },
        combine(
            repository.friends,
            combine(repository.allTimeSummaries, repository.detoxWindows) { a, d -> a to d }
        ) { f, ad -> f to ad }
    ) { prefs, summary, streak, eventsAndSessions, friendsAndHistory ->
        CoreDashboardInputs(
            prefs = prefs,
            summary = summary,
            streak = streak,
            todayEvents = eventsAndSessions.first,
            sessions = eventsAndSessions.second,
            friends = friendsAndHistory.first,
            allTimeSummaries = friendsAndHistory.second.first,
            detoxWindows = friendsAndHistory.second.second
        )
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        coreInputsFlow,
        permissionFlow,
        diagnosticsBus.diagnostics,
        tickerFlow
    ) { core, perms, diag, nowMs ->
        val prefs = core.prefs
        val summary = core.summary

        val freezeLeft = ((prefs.freezeUntilMs - nowMs) / 1000L).coerceAtLeast(0L)
        val focusActive = prefs.activeFocusUntilMs > 0L
        val focusLeft = if (focusActive) ((prefs.activeFocusUntilMs - nowMs) / 1000L).coerceAtLeast(0L) else 0L
        val pillHiddenLeft = ((prefs.pillHiddenUntilMs - nowMs) / 1000L).coerceAtLeast(0L)

        if (focusActive && focusLeft == 0L && !completingSession) {
            completingSession = true
            viewModelScope.launch {
                repository.completeOrCancelFocusSession(completed = true)
                completingSession = false
            }
        }

        val nowDate = LocalDate.now()
        val todayKey = nowDate.toString()
        val tomorrowKey = nowDate.plusDays(1).toString()
        val nowHour = LocalTime.now().hour

        val sessionsToday = core.sessions.count { it.dateKey == todayKey }
        val lateNightToday = core.todayEvents.count { it.hourOfDay >= 22 || it.hourOfDay < 6 }
        val focusScore = MetricsCalculator.computeFocusScore(
            todayCount = summary.totalCount,
            dailyLimit = summary.dailyLimit,
            completedFocusSessionsToday = sessionsToday,
            lateNightCount = lateNightToday
        )
        val watchSeconds = MetricsCalculator.estimateWatchTimeSeconds(summary.totalCount)
        val bestStreak = MetricsCalculator.computeBestStreakDays(
            core.allTimeSummaries.sortedBy { it.dateKey }
        )
        val tomorrowLocked = prefs.tomorrowLockDateKey == tomorrowKey
        val hasRule = tomorrowLocked || core.detoxWindows.any { it.enabled }

        val focusRank = EngagementEngine.computeFocusRank(
            allSummaries = core.allTimeSummaries,
            completedFocusSessionsCount = core.sessions.size,
            streakDays = core.streak,
            urgeResetsCompleted = prefs.urgeResetsCompleted
        )
        val dailyQuests = EngagementEngine.computeDailyQuests(
            todaySummary = summary,
            todayEvents = core.todayEvents,
            sessionsToday = sessionsToday,
            currentHour = nowHour
        )
        val badges = EngagementEngine.computeMilestoneBadges(
            allSummaries = core.allTimeSummaries,
            bestStreakDays = bestStreak,
            totalFocusSessions = core.sessions.size,
            friendsCount = core.friends.size,
            hasCommitmentRule = hasRule,
            urgeResetsCompleted = prefs.urgeResetsCompleted
        )

        DashboardUiState(
            preferences = prefs,
            todaySummary = summary,
            friends = core.friends,
            streakDays = core.streak,
            focusScore = focusScore,
            todayWatchTimeFormatted = MetricsCalculator.formatSecondsDuration(watchSeconds),
            completedSessionsToday = sessionsToday,
            permissions = perms,
            diagnostics = diag,
            freezeRemainingSeconds = freezeLeft,
            focusRemainingSeconds = focusLeft,
            pillHiddenRemainingSeconds = pillHiddenLeft,
            tomorrowLocked = tomorrowLocked,
            annualPaceHeadline = MetricsCalculator.formatAnnualPaceHeadline(summary.totalCount),
            focusRank = focusRank,
            dailyQuests = dailyQuests,
            badges = badges,
            greeting = greetingForHour(nowHour)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState()
    )

    fun refreshPermissions() {
        permissionFlow.value = PermissionStatusChecker.inspect(context)
    }

    fun toggleFloatingPill(enabled: Boolean) {
        viewModelScope.launch {
            repository.setFloatingPillEnabled(enabled)
            if (!enabled) {
                overlayManager.hidePillImmediately()
            } else if (permissionFlow.value.overlayEnabled) {
                overlayManager.showTestPill(
                    data = buildHudData(),
                    durationMs = 12_000L
                )
            }
        }
    }

    fun previewFloatingPill(): Boolean {
        if (!permissionFlow.value.overlayEnabled) return false
        overlayManager.showTestPill(
            data = buildHudData(),
            durationMs = 12_000L
        )
        return true
    }

    fun resumeFloatingPill() {
        viewModelScope.launch {
            repository.resumeFloatingPill()
        }
    }

    fun toggleFreeze() {
        viewModelScope.launch {
            if (uiState.value.freezeRemainingSeconds > 0L) {
                repository.cancelInstantFreeze()
            } else {
                repository.startInstantFreeze(durationMinutes = 30)
            }
        }
    }

    fun toggleTomorrowLock() {
        viewModelScope.launch {
            if (uiState.value.tomorrowLocked) {
                repository.clearTomorrowLock()
            } else {
                repository.scheduleTomorrowLock()
            }
        }
    }

    fun completeUrgeReset() {
        viewModelScope.launch {
            repository.recordUrgeResetCompleted()
        }
    }

    fun shareTodayReceipt() {
        ReceiptShareHelper.shareReceiptPng(context, uiState.value.todaySummary)
    }

    fun startFocusTimer(minutes: Int) {
        viewModelScope.launch {
            repository.startFocusSession(minutes)
        }
    }

    fun cancelFocusTimer() {
        viewModelScope.launch {
            repository.completeOrCancelFocusSession(completed = false)
        }
    }

    fun pinBrainStateWidget(): Boolean = WidgetUpdater.pinBrainStateWidget(context)

    fun isWidgetPinSupported(): Boolean = WidgetUpdater.isPinSupported(context)

    private fun buildHudData(): PillHudData {
        val state = uiState.value
        val prefs = state.preferences
        return PillHudData(
            todayCount = state.todaySummary.totalCount,
            dailyLimit = prefs.dailyLimit,
            neuroState = state.todaySummary.neuroState,
            displayName = prefs.displayName,
            userAvatarId = prefs.avatarId,
            inviteCode = prefs.inviteCode,
            friends = state.friends,
            platformLabel = "Preview Mode",
            todaySummary = state.todaySummary,
            streakDays = state.streakDays,
            focusScore = state.focusScore,
            tomorrowLocked = state.tomorrowLocked,
            freezeActive = state.freezeRemainingSeconds > 0L
        )
    }

    private fun greetingForHour(hour: Int): String = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Late night focus"
    }
}
