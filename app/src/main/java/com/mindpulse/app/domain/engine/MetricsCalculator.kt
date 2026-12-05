package com.mindpulse.app.domain.engine

import com.mindpulse.app.domain.model.DailySummary
import java.util.Locale
import kotlin.math.roundToInt

object MetricsCalculator {
    const val SECONDS_PER_REEL = 45
    const val DEFAULT_BASELINE_REELS_PER_DAY = 85

    fun estimateMonthlyHoursSaved(
        dailyLimit: Int,
        baselineReelsPerDay: Int = DEFAULT_BASELINE_REELS_PER_DAY
    ): Double {
        val avoidedPerDay = (baselineReelsPerDay - dailyLimit).coerceAtLeast(0)
        val totalSeconds = avoidedPerDay.toDouble() * SECONDS_PER_REEL * 30.0
        val hours = totalSeconds / 3600.0
        return (hours * 10.0).roundToInt() / 10.0
    }

    fun estimateMinutesReclaimed(
        summaries: List<DailySummary>,
        baselineReelsPerDay: Int = DEFAULT_BASELINE_REELS_PER_DAY
    ): Int {
        if (summaries.isEmpty()) return 0
        val avoidedReels = summaries.sumOf { summary ->
            (baselineReelsPerDay - summary.totalCount).coerceAtLeast(0)
        }
        return (avoidedReels * SECONDS_PER_REEL) / 60
    }

    fun computeStreakDays(
        pastSummariesDescending: List<DailySummary>,
        todaySummary: DailySummary
    ): Int {
        var streak = 0
        if (todaySummary.totalCount <= todaySummary.dailyLimit) {
            streak += 1
        } else {
            return 0
        }
        for (summary in pastSummariesDescending) {
            if (summary.dateKey == todaySummary.dateKey) continue
            if (summary.totalCount <= summary.dailyLimit) {
                streak += 1
            } else {
                break
            }
        }
        return streak
    }

    fun computePeakHourWindow(hoursOfDay: List<Int>): String {
        if (hoursOfDay.isEmpty()) return "10:00 PM – 11:00 PM"
        val countsByHour = IntArray(24)
        for (hour in hoursOfDay) {
            if (hour in 0..23) {
                countsByHour[hour] += 1
            }
        }
        var peakHour = 22
        var maxCount = -1
        for (h in 0..23) {
            if (countsByHour[h] > maxCount) {
                maxCount = countsByHour[h]
                peakHour = h
            }
        }
        if (maxCount <= 0) return "10:00 PM – 11:00 PM"
        val nextHour = (peakHour + 1) % 24
        return "${formatHour(peakHour)} – ${formatHour(nextHour)}"
    }

    fun formatHour(hour24: Int): String {
        val normalized = ((hour24 % 24) + 24) % 24
        val period = if (normalized < 12) "AM" else "PM"
        val hour12 = when {
            normalized == 0 -> 12
            normalized > 12 -> normalized - 12
            else -> normalized
        }
        return String.format(Locale.US, "%d:00 %s", hour12, period)
    }

    fun formatMinutesDuration(totalMinutes: Int): String {
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }
}
