package com.mindpulse.app

import com.mindpulse.app.domain.engine.MetricsCalculator
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.DetoxWindow
import com.mindpulse.app.domain.model.NeuroState
import com.mindpulse.app.domain.model.ScrollEvent
import com.mindpulse.app.domain.model.SupportedPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MetricsCalculatorTest {

    @Test
    fun `monthly hours saved uses 45s per reel against 85 baseline`() {
        assertEquals(16.9, MetricsCalculator.estimateMonthlyHoursSaved(40), 0.01)
        assertEquals(0.0, MetricsCalculator.estimateMonthlyHoursSaved(100), 0.01)
    }

    @Test
    fun `overnight detox window correctly matches late night and early morning`() {
        val sleepGuard = DetoxWindow(
            id = "sleep",
            title = "Sleep Guard",
            startMinutes = 22 * 60 + 30,
            endMinutes = 7 * 60,
            enabled = true
        )
        assertTrue(sleepGuard.isActiveAt(23 * 60))
        assertTrue(sleepGuard.isActiveAt(2 * 60 + 15))
        assertFalse(sleepGuard.isActiveAt(7 * 60))
        assertFalse(sleepGuard.isActiveAt(14 * 60))
    }

    @Test
    fun `streak and best streak count consecutive days under limit`() {
        val today = DailySummary("2026-12-05", 10, 5, 2, 1, 40)
        val past = listOf(
            DailySummary("2026-12-04", 12, 8, 2, 2, 40),
            DailySummary("2026-12-03", 20, 10, 5, 5, 40),
            DailySummary("2026-12-02", 30, 15, 5, 5, 40),
            DailySummary("2026-12-01", 5, 5, 0, 0, 40)
        )
        assertEquals(3, MetricsCalculator.computeStreakDays(past, today))
        assertEquals(3, MetricsCalculator.computeBestStreakDays((past + today).sortedBy { it.dateKey }))
    }

    @Test
    fun `empty peak hour returns zero-data message and non-empty computes mode hour`() {
        assertEquals("No scrolls yet", MetricsCalculator.computePeakHourWindow(emptyList()))
        val peak = MetricsCalculator.computePeakHourWindow(listOf(13, 22, 22, 22, 19, 23))
        assertEquals("10:00 PM – 11:00 PM", peak)
    }

    @Test
    fun `hourly buckets and time of day aggregate real events cleanly`() {
        val events = listOf(
            ScrollEvent(1, "2026-12-05", SupportedPlatform.INSTAGRAM, 1000L, 9),
            ScrollEvent(2, "2026-12-05", SupportedPlatform.YOUTUBE, 2000L, 14),
            ScrollEvent(3, "2026-12-05", SupportedPlatform.INSTAGRAM, 3000L, 14),
            ScrollEvent(4, "2026-12-05", SupportedPlatform.SNAPCHAT, 4000L, 23)
        )
        val buckets = MetricsCalculator.buildHourlyBuckets(events)
        assertEquals(24, buckets.size)
        assertEquals(2, buckets[14].total)
        assertEquals(1, buckets[14].instagram)
        assertEquals(1, buckets[14].youtube)

        val tod = MetricsCalculator.computeTimeOfDayBreakdown(events)
        assertEquals(1, tod.morning)
        assertEquals(2, tod.afternoon)
        assertEquals(0, tod.evening)
        assertEquals(1, tod.lateNight)
    }

    @Test
    fun `focus score and csv report produce expected values`() {
        val highScore = MetricsCalculator.computeFocusScore(
            todayCount = 0,
            dailyLimit = 40,
            completedFocusSessionsToday = 1,
            lateNightCount = 0
        )
        assertEquals(100, highScore)

        val lowScore = MetricsCalculator.computeFocusScore(
            todayCount = 50,
            dailyLimit = 40,
            completedFocusSessionsToday = 0,
            lateNightCount = 10
        )
        assertTrue(lowScore in 0..30)

        val csv = MetricsCalculator.buildCsvReport(
            listOf(DailySummary("2026-12-05", 4, 2, 1, 1, 40))
        )
        assertTrue(csv.contains("Date,Total Reels,Daily Limit"))
        assertTrue(csv.contains("2026-12-05,8,40,4,2,1,1,6"))
    }

    @Test
    fun `annual pace projections and thermal receipt stamps format cleanly`() {
        assertEquals(0.0, MetricsCalculator.estimateAnnualDaysAtPace(0), 0.001)
        assertEquals("Clean slate today.", MetricsCalculator.formatAnnualPaceHeadline(0))
        assertEquals("0d / yr", MetricsCalculator.formatCompactAnnualPace(0))

        // 2 reels * 45s * 365 / 3600 = 9.125 hours -> 9 hours a year
        assertEquals("That's 9 hours a year.", MetricsCalculator.formatAnnualPaceHeadline(2))
        assertEquals("9h / yr", MetricsCalculator.formatCompactAnnualPace(2))

        // 24 reels * 45s * 365 / 86400 = 4.5625 days -> 5 days a year
        assertTrue(MetricsCalculator.estimateAnnualDaysAtPace(24) > 4.5)
        assertEquals("That's 5 days a year.", MetricsCalculator.formatAnnualPaceHeadline(24))
        assertEquals("5d / yr", MetricsCalculator.formatCompactAnnualPace(24))

        assertTrue(MetricsCalculator.receiptStampLabel(NeuroState.FRESH, 0).contains("CLEAN MIND"))
        assertTrue(MetricsCalculator.receiptStampLabel(NeuroState.FRESH, 10).contains("SHARP MIND"))
        assertTrue(MetricsCalculator.receiptStampLabel(NeuroState.STRAINED, 20).contains("SCROLL TAX"))
        assertTrue(MetricsCalculator.receiptStampLabel(NeuroState.CRACKING, 35).contains("DOOMSCROLL"))
        assertTrue(MetricsCalculator.receiptStampLabel(NeuroState.FRIED, 50).contains("CERTIFIED"))
    }
}
