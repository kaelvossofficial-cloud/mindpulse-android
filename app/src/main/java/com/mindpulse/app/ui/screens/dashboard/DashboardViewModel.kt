package com.mindpulse.app.ui.screens.dashboard

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mindpulse.app.data.repository.MindPulseRepository
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.UserPreferences
import com.mindpulse.app.service.FloatingOverlayManager
import com.mindpulse.app.service.PermissionSnapshot
import com.mindpulse.app.service.PermissionStatusChecker
import com.mindpulse.app.widget.WidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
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
    val permissions: PermissionSnapshot = PermissionSnapshot(),
    val freezeRemainingSeconds: Long = 0L,
    val greeting: String = "Good day"
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: MindPulseRepository,
    private val overlayManager: FloatingOverlayManager
) : ViewModel() {

    private val permissionFlow = MutableStateFlow(PermissionStatusChecker.inspect(context))

    private val tickerFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1000L)
        }
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        repository.userPreferences,
        repository.todaySummary,
        repository.streakDays,
        permissionFlow,
        tickerFlow
    ) { prefs, summary, streak, perms, nowMs ->
        val freezeLeft = ((prefs.freezeUntilMs - nowMs) / 1000L).coerceAtLeast(0L)
        DashboardUiState(
            preferences = prefs,
            todaySummary = summary,
            streakDays = streak,
            permissions = perms,
            freezeRemainingSeconds = freezeLeft,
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
                overlayManager.hidePill()
            } else if (permissionFlow.value.overlayEnabled) {
                val state = uiState.value
                overlayManager.showOrUpdatePill(
                    count = state.todaySummary.totalCount,
                    limit = state.preferences.dailyLimit,
                    state = state.todaySummary.neuroState
                )
            }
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

    fun pinBrainStateWidget(): Boolean = WidgetUpdater.pinBrainStateWidget(context)

    fun isWidgetPinSupported(): Boolean = WidgetUpdater.isPinSupported(context)

    private fun greetingForHour(hour: Int): String = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Late night focus"
    }
}
