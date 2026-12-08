package com.mindpulse.app.domain.engine

import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.ScrollEvent
import kotlin.math.roundToInt

data class FocusRank(
    val level: Int,
    val title: String,
    val xp: Int,
    val nextLevelXp: Int,
    val progressFraction: Float
)

data class DailyQuest(
    val id: String,
    val title: String,
    val subtitle: String,
    val progressText: String,
    val progressFraction: Float,
    val completed: Boolean
)

data class MilestoneBadge(
    val id: String,
    val title: String,
    val criteria: String,
    val unlocked: Boolean
)

data class PillReminderMessage(
    val headline: String,
    val isUrgent: Boolean
)

object EngagementEngine {

    fun computeFocusRank(
        allSummaries: List<DailySummary>,
        completedFocusSessionsCount: Int,
        streakDays: Int,
        urgeResetsCompleted: Int
    ): FocusRank {
        val underLimitTrackedDays = allSummaries.count { it.totalCount > 0 && it.totalCount <= it.dailyLimit }
        val xp = (underLimitTrackedDays * 35) +
            (completedFocusSessionsCount.coerceAtLeast(0) * 25) +
            ((streakDays - 1).coerceAtLeast(0) * 15) +
            (urgeResetsCompleted.coerceAtLeast(0) * 20)

        return when {
            xp < 100 -> FocusRank(
                level = 1,
                title = "Attention Rookie",
                xp = xp,
                nextLevelXp = 100,
                progressFraction = (xp / 100f).coerceIn(0f, 1f)
            )
            xp < 250 -> FocusRank(
                level = 2,
                title = "Focus Scout",
                xp = xp,
                nextLevelXp = 250,
                progressFraction = ((xp - 100) / 150f).coerceIn(0f, 1f)
            )
            xp < 500 -> FocusRank(
                level = 3,
                title = "Clarity Seeker",
                xp = xp,
                nextLevelXp = 500,
                progressFraction = ((xp - 250) / 250f).coerceIn(0f, 1f)
            )
            xp < 900 -> FocusRank(
                level = 4,
                title = "Dopamine Guardian",
                xp = xp,
                nextLevelXp = 900,
                progressFraction = ((xp - 500) / 400f).coerceIn(0f, 1f)
            )
            else -> FocusRank(
                level = 5,
                title = "Zen Architect",
                xp = xp,
                nextLevelXp = 900,
                progressFraction = 1f
            )
        }
    }

    fun computeDailyQuests(
        todaySummary: DailySummary,
        todayEvents: List<ScrollEvent>,
        sessionsToday: Int,
        currentHour: Int
    ): List<DailyQuest> {
        val morningCount = todayEvents.count { it.hourOfDay in 5..11 }
        val lateNightCount = todayEvents.count { it.hourOfDay >= 22 || it.hourOfDay < 5 }
        val underCap = todaySummary.totalCount <= todaySummary.dailyLimit

        return listOf(
            DailyQuest(
                id = "stay_under_cap",
                title = "Stay Under Daily Cap",
                subtitle = "Keep today <= ${todaySummary.dailyLimit} reels",
                progressText = if (underCap) "${todaySummary.remainingReels} left" else "Over cap",
                progressFraction = todaySummary.progressFraction.coerceIn(0f, 1f),
                completed = underCap
            ),
            DailyQuest(
                id = "focus_session",
                title = "Complete 1 Focus Session",
                subtitle = "Finish any Deep Focus timer today",
                progressText = "$sessionsToday / 1",
                progressFraction = if (sessionsToday >= 1) 1f else 0f,
                completed = sessionsToday >= 1
            ),
            DailyQuest(
                id = "quiet_morning",
                title = "Calm Morning (< 5 reels before 12p)",
                subtitle = "Protect your first hours of deep work",
                progressText = "$morningCount / 5",
                progressFraction = (morningCount / 5f).coerceIn(0f, 1f),
                completed = morningCount < 5 && currentHour >= 12
            ),
            DailyQuest(
                id = "night_shield",
                title = "Zero Late-Night Reels (10p+)",
                subtitle = "Protect sleep hygiene after 10:00 PM",
                progressText = if (lateNightCount == 0) "Clean" else "$lateNightCount late",
                progressFraction = if (lateNightCount == 0) 1f else 0f,
                completed = lateNightCount == 0
            )
        )
    }

    fun computeMilestoneBadges(
        allSummaries: List<DailySummary>,
        bestStreakDays: Int,
        totalFocusSessions: Int,
        friendsCount: Int,
        hasCommitmentRule: Boolean,
        urgeResetsCompleted: Int
    ): List<MilestoneBadge> = listOf(
        MilestoneBadge(
            id = "first_focus",
            title = "First Focus",
            criteria = "Finish 1 focus timer",
            unlocked = totalFocusSessions >= 1
        ),
        MilestoneBadge(
            id = "streak_3",
            title = "3-Day Streak",
            criteria = "3 days under cap",
            unlocked = bestStreakDays >= 3
        ),
        MilestoneBadge(
            id = "streak_7",
            title = "7-Day Iron Will",
            criteria = "7 days under cap",
            unlocked = bestStreakDays >= 7
        ),
        MilestoneBadge(
            id = "calm_reset",
            title = "Calm Reset",
            criteria = "Finish 60s urge reset",
            unlocked = urgeResetsCompleted >= 1
        ),
        MilestoneBadge(
            id = "battle_ready",
            title = "Battle Ready",
            criteria = "Add 1 rival friend",
            unlocked = friendsCount >= 1
        ),
        MilestoneBadge(
            id = "future_self",
            title = "Future Self",
            criteria = "Lock tomorrow or detox rule",
            unlocked = hasCommitmentRule || allSummaries.any { it.totalCount > 0 && it.totalCount <= it.dailyLimit / 2 }
        )
    )

    fun pickPillReminder(
        newCount: Int,
        dailyLimit: Int,
        hourOfDay: Int,
        primaryRivalName: String?,
        primaryRivalCount: Int?
    ): PillReminderMessage? {
        if (newCount <= 0) return null

        if (dailyLimit > 0 && newCount == dailyLimit) {
            return PillReminderMessage(
                headline = "Limit reached • Time to step away",
                isUrgent = true
            )
        }

        if (dailyLimit >= 10 && newCount == (dailyLimit * 0.9f).roundToInt() && newCount < dailyLimit) {
            return PillReminderMessage(
                headline = "Only ${dailyLimit - newCount} left today!",
                isUrgent = true
            )
        }

        if (dailyLimit >= 8 && newCount == (dailyLimit * 0.75f).roundToInt()) {
            return PillReminderMessage(
                headline = "75% used • ${MetricsCalculator.formatAnnualPaceHeadline(newCount)}",
                isUrgent = true
            )
        }

        if (dailyLimit >= 10 && newCount == (dailyLimit * 0.40f).roundToInt()) {
            return PillReminderMessage(
                headline = "Getting foggy • ${dailyLimit - newCount} left",
                isUrgent = false
            )
        }

        if (primaryRivalName != null && primaryRivalCount != null && newCount == primaryRivalCount + 1) {
            return PillReminderMessage(
                headline = "$primaryRivalName is beating you now!",
                isUrgent = true
            )
        }

        if ((hourOfDay >= 23 || hourOfDay < 5) && newCount % 5 == 0) {
            return PillReminderMessage(
                headline = "Late-night scroll • Sleep wins",
                isUrgent = false
            )
        }

        if (newCount % 5 == 0) {
            val watchText = MetricsCalculator.formatSecondsDuration(
                MetricsCalculator.estimateWatchTimeSeconds(newCount)
            )
            return PillReminderMessage(
                headline = "$newCount reels • $watchText spent",
                isUrgent = false
            )
        }

        return null
    }
}
