package com.mindpulse.app

import com.mindpulse.app.domain.engine.MetricsCalculator
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.DetoxWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MetricsCalculatorTest {

    @Test
    fun `monthly hours saved uses 45s per reel against 85 baseline`() {
        // 85 - 40 = 45 reels saved/day -> 45 * 45s * 30 / 3600 = 16.875 -> 16.9 hours
        assertEquals(16.9, MetricsCalculator.estimateMonthlyHoursSaved(40), 0.01)
        assertEquals(0.0, MetricsCalculator.estimateMonthlyHoursSaved(100), 0.01)
    }

    @Test
    fun `overnight detox window correctly matches late night and early morning`() {
        val sleepGuard = DetoxWindow(
            id = "sleep",
            title = "Sleep Guard",
            startMinutes = 22 * 60 + 30, // 10:30 PM
            endMinutes = 7 * 60,         // 7:00 AM
            enabled = true
        )
        assertTrue(sleepGuard.isActiveAt(23 * 60))      // 11:00 PM
        assertTrue(sleepGuard.isActiveAt(2 * 60 + 15))  // 2:15 AM
        assertFalse(sleepGuard.isActiveAt(7 * 60))      // 7:00 AM end boundary
        assertFalse(sleepGuard.isActiveAt(14 * 60))     // 2:00 PM
    }

    @Test
    fun `streak counts consecutive days under limit`() {
        val today = DailySummary("2026-12-05", 10, 5, 2, 1, 40)
        val past = listOf(
            DailySummary("2026-12-04", 12, 8, 2, 2, 40),
            DailySummary("2026-12-03", 20, 10, 5, 5, 40),
            DailySummary("2026-12-02", 30, 15, 5, 5, 40), // 55 > 40 breaks streak
            DailySummary("2026-12-01", 5, 5, 0, 0, 40)
        )
        assertEquals(3, MetricsCalculator.computeStreakDays(past, today))
    }

    @Test
    fun `peak hour window computes mode hour cleanly`() {
        val peak = MetricsCalculator.computePeakHourWindow(listOf(13, 22, 22, 22, 19, 23))
        assertEquals("10:00 PM – 11:00 PM", peak)
    }
}
