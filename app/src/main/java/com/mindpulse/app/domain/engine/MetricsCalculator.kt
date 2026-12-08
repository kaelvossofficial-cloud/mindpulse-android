package com.mindpulse.app.domain.engine

import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.NeuroState
import com.mindpulse.app.domain.model.ScrollEvent
import com.mindpulse.app.domain.model.SupportedPlatform
import java.util.Locale
import kotlin.math.roundToInt

data class HourlyBucket(
    val hour: Int,
    val total: Int = 0,
    val instagram: Int = 0,
    val youtube: Int = 0,
    val facebook: Int = 0,
    val snapchat: Int = 0
)

data class TimeOfDayBreakdown(
    val morning: Int,   // 6 AM - 11:59 AM
    val afternoon: Int, // 12 PM - 5:59 PM
    val evening: Int,   // 6 PM - 9:59 PM
    val lateNight: Int  // 10 PM - 5:59 AM
) {
    val total: Int get() = morning + afternoon + evening + lateNight
}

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
        val activeDays = summaries.filter { it.totalCount > 0 }
        if (activeDays.isEmpty()) return 0
        val avoidedReels = activeDays.sumOf { summary ->
            (baselineReelsPerDay - summary.totalCount).coerceAtLeast(0)
        }
        return (avoidedReels * SECONDS_PER_REEL) / 60
    }

    fun estimateWatchTimeSeconds(reelCount: Int): Int =
        (reelCount.coerceAtLeast(0) * SECONDS_PER_REEL)

    fun formatSecondsDuration(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        if (safe < 60) return "${safe}s"
        return formatMinutesDuration(safe / 60)
    }

    fun computeStreakDays(
        pastSummariesDescending: List<DailySummary>,
        todaySummary: DailySummary
    ): Int {
        if (todaySummary.totalCount > todaySummary.dailyLimit) return 0
        var streak = 1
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

    fun computeBestStreakDays(allSummariesAscending: List<DailySummary>): Int {
        if (allSummariesAscending.isEmpty()) return 0
        var best = 0
        var current = 0
        for (summary in allSummariesAscending) {
            if (summary.totalCount <= summary.dailyLimit) {
                current += 1
                if (current > best) best = current
            } else {
                current = 0
            }
        }
        return best
    }

    fun computeFocusScore(
        todayCount: Int,
        dailyLimit: Int,
        completedFocusSessionsToday: Int,
        lateNightCount: Int
    ): Int {
        val ratio = if (dailyLimit <= 0) {
            if (todayCount > 0) 1.5f else 0f
        } else {
            todayCount.toFloat() / dailyLimit.toFloat()
        }
        val usagePenalty = (ratio * 55f).roundToInt().coerceIn(0, 85)
        val lateNightPenalty = (lateNightCount * 2).coerceAtMost(15)
        val sessionBonus = (completedFocusSessionsToday * 6).coerceAtMost(15)
        return (100 - usagePenalty - lateNightPenalty + sessionBonus).coerceIn(0, 100)
    }

    fun computePeakHourWindow(hoursOfDay: List<Int>): String {
        if (hoursOfDay.isEmpty()) return "No scrolls yet"
        val countsByHour = IntArray(24)
        for (hour in hoursOfDay) {
            if (hour in 0..23) {
                countsByHour[hour] += 1
            }
        }
        var peakHour = -1
        var maxCount = 0
        for (h in 0..23) {
            if (countsByHour[h] > maxCount) {
                maxCount = countsByHour[h]
                peakHour = h
            }
        }
        if (peakHour < 0 || maxCount <= 0) return "No scrolls yet"
        val nextHour = (peakHour + 1) % 24
        return "${formatHour(peakHour)} – ${formatHour(nextHour)}"
    }

    fun buildHourlyBuckets(events: List<ScrollEvent>): List<HourlyBucket> {
        val ig = IntArray(24)
        val yt = IntArray(24)
        val fb = IntArray(24)
        val snap = IntArray(24)

        for (event in events) {
            val h = event.hourOfDay
            if (h !in 0..23) continue
            when (event.platform) {
                SupportedPlatform.INSTAGRAM -> ig[h]++
                SupportedPlatform.YOUTUBE -> yt[h]++
                SupportedPlatform.FACEBOOK -> fb[h]++
                SupportedPlatform.SNAPCHAT -> snap[h]++
            }
        }

        return (0..23).map { hour ->
            HourlyBucket(
                hour = hour,
                total = ig[hour] + yt[hour] + fb[hour] + snap[hour],
                instagram = ig[hour],
                youtube = yt[hour],
                facebook = fb[hour],
                snapchat = snap[hour]
            )
        }
    }

    fun computeTimeOfDayBreakdown(events: List<ScrollEvent>): TimeOfDayBreakdown {
        var morning = 0
        var afternoon = 0
        var evening = 0
        var lateNight = 0
        for (event in events) {
            when (event.hourOfDay) {
                in 6..11 -> morning++
                in 12..17 -> afternoon++
                in 18..21 -> evening++
                in 22..23, in 0..5 -> lateNight++
            }
        }
        return TimeOfDayBreakdown(
            morning = morning,
            afternoon = afternoon,
            evening = evening,
            lateNight = lateNight
        )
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

    fun formatShortHour(hour24: Int): String {
        val normalized = ((hour24 % 24) + 24) % 24
        return when {
            normalized == 0 -> "12a"
            normalized < 12 -> "${normalized}a"
            normalized == 12 -> "12p"
            else -> "${normalized - 12}p"
        }
    }

    fun formatMinutesDuration(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val hours = safe / 60
        val mins = safe % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }

    fun estimateAnnualDaysAtPace(todayReelCount: Int): Double {
        val safeCount = todayReelCount.coerceAtLeast(0).toDouble()
        return (safeCount * SECONDS_PER_REEL * 365.0) / 86_400.0
    }

    fun formatAnnualPaceHeadline(todayReelCount: Int): String {
        val safeCount = todayReelCount.coerceAtLeast(0)
        if (safeCount <= 0) return "Clean slate today."
        val annualHours = (safeCount.toDouble() * SECONDS_PER_REEL * 365.0) / 3600.0
        if (annualHours < 24.0) {
            val roundedHours = annualHours.roundToInt().coerceAtLeast(1)
            return "That's $roundedHours ${if (roundedHours == 1) "hour" else "hours"} a year."
        }
        val roundedDays = (annualHours / 24.0).roundToInt().coerceAtLeast(1)
        return "That's $roundedDays ${if (roundedDays == 1) "day" else "days"} a year."
    }

    fun formatCompactAnnualPace(todayReelCount: Int): String {
        val safeCount = todayReelCount.coerceAtLeast(0)
        if (safeCount <= 0) return "0d / yr"
        val annualHours = (safeCount.toDouble() * SECONDS_PER_REEL * 365.0) / 3600.0
        if (annualHours < 24.0) {
            val roundedHours = annualHours.roundToInt().coerceAtLeast(1)
            return "${roundedHours}h / yr"
        }
        val roundedDays = (annualHours / 24.0).roundToInt().coerceAtLeast(1)
        return "${roundedDays}d / yr"
    }

    fun receiptStampLabel(state: NeuroState, totalReels: Int): String =
        if (totalReels <= 0) {
            "ZERO SCROLL\nCLEAN MIND"
        } else {
            when (state) {
                NeuroState.FRESH -> "SHARP MIND\nUNDER BUDGET"
                NeuroState.STRAINED -> "FOG WARNING\nSCROLL TAX"
                NeuroState.CRACKING -> "DOOMSCROLL\nALERT"
                NeuroState.FRIED -> "CERTIFIED\nSCROLLROT"
            }
        }

    fun buildCsvReport(allLogs: List<DailySummary>): String {
        val sb = StringBuilder()
        sb.appendLine("Date,Total Reels,Daily Limit,Instagram,YouTube,Facebook,Snapchat,Est Watch Minutes")
        for (day in allLogs.sortedBy { it.dateKey }) {
            val watchMins = estimateWatchTimeSeconds(day.totalCount) / 60
            sb.appendLine(
                "${day.dateKey},${day.totalCount},${day.dailyLimit},${day.instagramCount},${day.youtubeCount},${day.facebookCount},${day.snapchatCount},$watchMins"
            )
        }
        return sb.toString()
    }
}
