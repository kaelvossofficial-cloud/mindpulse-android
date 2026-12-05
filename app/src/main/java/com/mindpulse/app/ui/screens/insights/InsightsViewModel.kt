package com.mindpulse.app.ui.screens.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mindpulse.app.data.repository.MindPulseRepository
import com.mindpulse.app.domain.engine.MetricsCalculator
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class InsightsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val sevenDayLogs: List<DailySummary> = emptyList(),
    val minutesReclaimedWeek: Int = 0,
    val monthlyProjectedHours: Double = 0.0,
    val peakHourWindow: String = "10:00 PM – 11:00 PM",
    val weeklyTotalReels: Int = 0
)

@HiltViewModel
class InsightsViewModel @Inject constructor(
    repository: MindPulseRepository
) : ViewModel() {

    val uiState: StateFlow<InsightsUiState> = combine(
        repository.userPreferences,
        repository.recentSevenDays,
        repository.peakDoomscrollHour
    ) { prefs, days, peakHour ->
        val reclaimedMins = MetricsCalculator.estimateMinutesReclaimed(days)
        val monthlyHours = MetricsCalculator.estimateMonthlyHoursSaved(prefs.dailyLimit)
        InsightsUiState(
            preferences = prefs,
            sevenDayLogs = days,
            minutesReclaimedWeek = reclaimedMins,
            monthlyProjectedHours = monthlyHours,
            peakHourWindow = peakHour,
            weeklyTotalReels = days.sumOf { it.totalCount }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = InsightsUiState()
    )
}
