package com.mindpulse.app.ui.screens.dashboard

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mindpulse.app.data.repository.MindPulseRepository
import com.mindpulse.app.domain.engine.MetricsCalculator
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.FocusSession
import com.mindpulse.app.domain.model.ScrollEvent
import com.mindpulse.app.domain.model.UserPreferences
import com.mindpulse.app.service.EngineDiagnostics
import com.mindpulse.app.service.EngineDiagnosticsBus
import com.mindpulse.app.service.FloatingOverlayManager
import com.mindpulse.app.service.PermissionSnapshot
import com.mindpulse.app.service.PermissionStatusChecker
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
    val streakDays: Int = 1,
    val focusScore: Int = 100,
    val todayWatchTimeFormatted: String = "0m",
    val completedSessionsToday: Int = 0,
    val permissions: PermissionSnapshot = PermissionSnapshot(),
    val diagnostics: EngineDiagnostics = EngineDiagnostics(),
    val freezeRemainingSeconds: Long = 0L,
    val focusRemainingSeconds: Long = 0L,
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
        val sessions: List<FocusSession>
    )

    private val coreInputsFlow = combine(
        repository.userPreferences,
        repository.todaySummary,
        repository.streakDays,
        repository.todayEvents,
        repository.completedFocusSessions
    ) { prefs, summary, streak, todayEvents, sessions ->
        CoreDashboardInputs(prefs, summary, streak, todayEvents, sessions)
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

        if (focusActive && focusLeft == 0L && !completingSession) {
            completingSession = true
            viewModelScope.launch {
                repository.completeOrCancelFocusSession(completed = true)
                completingSession = false
            }
        }

        val todayKey = LocalDate.now().toString()
        val sessionsToday = core.sessions.count { it.dateKey == todayKey }
        val lateNightToday = core.todayEvents.count { it.hourOfDay >= 22 || it.hourOfDay < 6 }
        val focusScore = MetricsCalculator.computeFocusScore(
            todayCount = summary.totalCount,
            dailyLimit = summary.dailyLimit,
            completedFocusSessionsToday = sessionsToday,
            lateNightCount = lateNightToday
        )
        val watchSeconds = MetricsCalculator.estimateWatchTimeSeconds(summary.totalCount)

        DashboardUiState(
            preferences = prefs,
            todaySummary = summary,
            streakDays = core.streak,
            focusScore = focusScore,
            todayWatchTimeFormatted = MetricsCalculator.formatSecondsDuration(watchSeconds),
            completedSessionsToday = sessionsToday,
            permissions = perms,
            diagnostics = diag,
            freezeRemainingSeconds = freezeLeft,
            focusRemainingSeconds = focusLeft,
            greeting = greetingForHour(LocalTime.now().hour)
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
                val state = uiState.value
                overlayManager.showTestPill(
                    count = state.todaySummary.totalCount,
                    limit = state.preferences.dailyLimit,
                    state = state.todaySummary.neuroState,
                    durationMs = 8000L
                )
            }
        }
    }

    fun previewFloatingPill(): Boolean {
        if (!permissionFlow.value.overlayEnabled) return false
        val state = uiState.value
        overlayManager.showTestPill(
            count = state.todaySummary.totalCount,
            limit = state.preferences.dailyLimit,
            state = state.todaySummary.neuroState,
            durationMs = 10_000L
        )
        return true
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

    private fun greetingForHour(hour: Int): String = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Late night focus"
    }
}
