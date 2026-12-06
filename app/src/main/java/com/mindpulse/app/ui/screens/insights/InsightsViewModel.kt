package com.mindpulse.app.ui.screens.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mindpulse.app.data.repository.MindPulseRepository
import com.mindpulse.app.domain.engine.HourlyBucket
import com.mindpulse.app.domain.engine.MetricsCalculator
import com.mindpulse.app.domain.engine.TimeOfDayBreakdown
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.FocusSession
import com.mindpulse.app.domain.model.ScrollEvent
import com.mindpulse.app.domain.model.SupportedPlatform
import com.mindpulse.app.domain.model.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class AnalyticsRange(val label: String) {
    TODAY("Today"),
    WEEKLY("7D"),
    MONTH_28("28D"),
    ALL_TIME("So Far")
}

data class InsightsUiState(
    val selectedRange: AnalyticsRange = AnalyticsRange.TODAY,
    val dailyLimit: Int = 40,
    val currentHourOfDay: Int = 12,
    val totalReels: Int = 0,
    val watchTimeFormatted: String = "0s",
    val averagePerActiveDay: Int = 0,
    val daysUnderLimit: Int = 0,
    val trackedDaysCount: Int = 0,
    val bestStreakDays: Int = 0,
    val completedFocusSessionsCount: Int = 0,
    val peakHourWindow: String = "No scrolls yet",
    val hourlyBuckets: List<HourlyBucket> = List(24) { HourlyBucket(it) },
    val activeHourlyBuckets: List<HourlyBucket> = emptyList(),
    val timeOfDay: TimeOfDayBreakdown = TimeOfDayBreakdown(0, 0, 0, 0),
    val todaySummary: DailySummary = DailySummary.empty("today", 40),
    val sevenDayLogs: List<DailySummary> = emptyList(),
    val twentyEightDayLogs: List<DailySummary> = emptyList(),
    val allTimeLogs: List<DailySummary> = emptyList(),
    val platformCounts: Map<SupportedPlatform, Int> = SupportedPlatform.entries.associateWith { 0 }
)

@HiltViewModel
class InsightsViewModel @Inject constructor(
    repository: MindPulseRepository
) : ViewModel() {

    private val selectedRangeFlow = MutableStateFlow(AnalyticsRange.TODAY)

    private data class LogsBundle(
        val prefs: UserPreferences,
        val today: DailySummary,
        val sevenDays: List<DailySummary>,
        val twentyEightDays: List<DailySummary>,
        val allTime: List<DailySummary>
    )

    private data class EventsBundle(
        val today: List<ScrollEvent>,
        val sevenDays: List<ScrollEvent>,
        val twentyEightDays: List<ScrollEvent>,
        val allTime: List<ScrollEvent>,
        val focusSessions: List<FocusSession>
    )

    private val logsFlow = combine(
        repository.userPreferences,
        repository.todaySummary,
        repository.recentSevenDays,
        repository.recentTwentyEightDays,
        repository.allTimeSummaries
    ) { prefs, today, d7, d28, all ->
        LogsBundle(prefs, today, d7, d28, all)
    }

    private val eventsFlow = combine(
        repository.todayEvents,
        repository.recentSevenDayEvents,
        repository.recentTwentyEightDayEvents,
        repository.allTimeEvents,
        repository.completedFocusSessions
    ) { e1, e7, e28, eAll, sessions ->
        EventsBundle(e1, e7, e28, eAll, sessions)
    }

    val uiState: StateFlow<InsightsUiState> = combine(
        selectedRangeFlow,
        logsFlow,
        eventsFlow
    ) { range, logs, events ->
        val activeSummaries = when (range) {
            AnalyticsRange.TODAY -> listOf(logs.today)
            AnalyticsRange.WEEKLY -> logs.sevenDays
            AnalyticsRange.MONTH_28 -> logs.twentyEightDays
            AnalyticsRange.ALL_TIME -> logs.allTime
        }
        val activeEvents = when (range) {
            AnalyticsRange.TODAY -> events.today
            AnalyticsRange.WEEKLY -> events.sevenDays
            AnalyticsRange.MONTH_28 -> events.twentyEightDays
            AnalyticsRange.ALL_TIME -> events.allTime
        }

        val totalReels = activeSummaries.sumOf { it.totalCount }
        val watchSeconds = MetricsCalculator.estimateWatchTimeSeconds(totalReels)
        val nonZeroDays = activeSummaries.filter { it.totalCount > 0 }
        val avgPerActive = if (nonZeroDays.isEmpty()) 0 else totalReels / nonZeroDays.size
        val underLimitDays = activeSummaries.count { it.totalCount <= it.dailyLimit }
        val bestStreak = MetricsCalculator.computeBestStreakDays(logs.allTime)
        val peakHour = MetricsCalculator.computePeakHourWindow(activeEvents.map { it.hourOfDay })
        val hourlyBuckets = MetricsCalculator.buildHourlyBuckets(activeEvents)
        val activeHours = hourlyBuckets.filter { it.total > 0 }
        val timeOfDay = MetricsCalculator.computeTimeOfDayBreakdown(activeEvents)
        val platformMap = SupportedPlatform.entries.associateWith { platform ->
            activeSummaries.sumOf { it.countFor(platform) }
        }

        InsightsUiState(
            selectedRange = range,
            dailyLimit = logs.prefs.dailyLimit,
            currentHourOfDay = LocalTime.now().hour,
            totalReels = totalReels,
            watchTimeFormatted = MetricsCalculator.formatSecondsDuration(watchSeconds),
            averagePerActiveDay = avgPerActive,
            daysUnderLimit = underLimitDays,
            trackedDaysCount = logs.allTime.size,
            bestStreakDays = bestStreak,
            completedFocusSessionsCount = events.focusSessions.size,
            peakHourWindow = peakHour,
            hourlyBuckets = hourlyBuckets,
            activeHourlyBuckets = activeHours,
            timeOfDay = timeOfDay,
            todaySummary = logs.today,
            sevenDayLogs = logs.sevenDays,
            twentyEightDayLogs = logs.twentyEightDays,
            allTimeLogs = logs.allTime,
            platformCounts = platformMap
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = InsightsUiState()
    )

    fun selectRange(range: AnalyticsRange) {
        selectedRangeFlow.value = range
    }
}
