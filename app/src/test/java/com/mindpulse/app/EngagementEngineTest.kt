package com.mindpulse.app

import com.mindpulse.app.domain.engine.EngagementEngine
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.ScrollEvent
import com.mindpulse.app.domain.model.SupportedPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EngagementEngineTest {

    @Test
    fun `focus rank starts at lv1 0 xp with zero data and scales across tiers`() {
        val freshRank = EngagementEngine.computeFocusRank(
            allSummaries = listOf(DailySummary.empty("2026-12-08", 40)),
            completedFocusSessionsCount = 0,
            streakDays = 1,
            urgeResetsCompleted = 0
        )
        assertEquals(1, freshRank.level)
        assertEquals("Attention Rookie", freshRank.title)
        assertEquals(0, freshRank.xp)
        assertEquals(100, freshRank.nextLevelXp)

        val higherRank = EngagementEngine.computeFocusRank(
            allSummaries = List(6) { i -> DailySummary("2026-12-0${i + 1}", 10, 5, 0, 0, 40) },
            completedFocusSessionsCount = 6,
            streakDays = 6,
            urgeResetsCompleted = 3
        )
        // 6*35 + 6*25 + 5*15 + 3*20 = 210 + 150 + 75 + 60 = 495 XP -> Lv.3 Clarity Seeker
        assertEquals(3, higherRank.level)
        assertEquals("Clarity Seeker", higherRank.title)
        assertEquals(495, higherRank.xp)
    }

    @Test
    fun `daily quests reflect real scroll events and completed focus sessions`() {
        val summary = DailySummary(
            dateKey = "2026-12-08",
            instagramCount = 3,
            youtubeCount = 4,
            facebookCount = 0,
            snapchatCount = 0,
            dailyLimit = 40
        )
        val events = listOf(
            ScrollEvent(1, "2026-12-08", SupportedPlatform.YOUTUBE, 1000L, 9),
            ScrollEvent(2, "2026-12-08", SupportedPlatform.INSTAGRAM, 2000L, 10),
            ScrollEvent(3, "2026-12-08", SupportedPlatform.YOUTUBE, 3000L, 22)
        )
        val quests = EngagementEngine.computeDailyQuests(
            todaySummary = summary,
            todayEvents = events,
            sessionsToday = 1,
            currentHour = 23
        )
        assertEquals(4, quests.size)
        assertTrue(quests.first { it.id == "stay_under_cap" }.completed)
        assertTrue(quests.first { it.id == "focus_session" }.completed)
        assertTrue(quests.first { it.id == "quiet_morning" }.completed)
        assertFalse(quests.first { it.id == "night_shield" }.completed)
    }

    @Test
    fun `milestone badges unlock cleanly from genuine achievements`() {
        val locked = EngagementEngine.computeMilestoneBadges(
            allSummaries = emptyList(),
            bestStreakDays = 1,
            totalFocusSessions = 0,
            friendsCount = 0,
            hasCommitmentRule = false,
            urgeResetsCompleted = 0
        )
        assertTrue(locked.none { it.unlocked })

        val unlocked = EngagementEngine.computeMilestoneBadges(
            allSummaries = emptyList(),
            bestStreakDays = 7,
            totalFocusSessions = 1,
            friendsCount = 1,
            hasCommitmentRule = true,
            urgeResetsCompleted = 1
        )
        assertTrue(unlocked.all { it.unlocked })
    }

    @Test
    fun `pill reminder triggers on milestones thresholds rival overtake and late night only`() {
        assertNull(EngagementEngine.pickPillReminder(3, 40, 14, null, null))

        val fifth = EngagementEngine.pickPillReminder(5, 40, 14, null, null)
        assertNotNull(fifth)
        assertFalse(fifth!!.isUrgent)
        assertTrue(fifth.headline.contains("5 reels"))

        val fortyPct = EngagementEngine.pickPillReminder(16, 40, 14, null, null)
        assertNotNull(fortyPct)
        assertTrue(fortyPct!!.headline.contains("Getting foggy"))

        val seventyFivePct = EngagementEngine.pickPillReminder(30, 40, 14, null, null)
        assertNotNull(seventyFivePct)
        assertTrue(seventyFivePct!!.isUrgent)
        assertTrue(seventyFivePct.headline.contains("75%"))

        val ninetyPct = EngagementEngine.pickPillReminder(36, 40, 14, null, null)
        assertNotNull(ninetyPct)
        assertTrue(ninetyPct!!.isUrgent)
        assertTrue(ninetyPct.headline.contains("4 left"))

        val capped = EngagementEngine.pickPillReminder(40, 40, 14, null, null)
        assertNotNull(capped)
        assertTrue(capped!!.isUrgent)
        assertTrue(capped.headline.contains("Limit reached"))

        val overtaken = EngagementEngine.pickPillReminder(12, 40, 14, "Zayd", 11)
        assertNotNull(overtaken)
        assertTrue(overtaken!!.isUrgent)
        assertTrue(overtaken.headline.contains("Zayd is beating you"))

        val lateNight = EngagementEngine.pickPillReminder(10, 40, 23, null, null)
        assertNotNull(lateNight)
        assertTrue(lateNight!!.headline.contains("Late-night"))
    }
}
