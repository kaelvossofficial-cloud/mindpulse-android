package com.mindpulse.app.widget

import android.content.Context
import com.mindpulse.app.data.local.DailyLogEntity
import com.mindpulse.app.domain.engine.MetricsCalculator
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.NeuroState
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.LocalDate
import kotlinx.coroutines.flow.first

data class WidgetStateSnapshot(
    val todayCount: Int,
    val dailyLimit: Int,
    val streakDays: Int,
    val neuroState: NeuroState,
    val userName: String,
    val rivalName: String,
    val rivalCount: Int
) {
    val progressFraction: Float
        get() = if (dailyLimit <= 0) 1f else (todayCount.toFloat() / dailyLimit.toFloat()).coerceIn(0f, 1f)

    val isWinningBattle: Boolean
        get() = todayCount <= rivalCount
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun preferencesStore(): com.mindpulse.app.data.preferences.UserPreferencesStore
    fun scrollLogDao(): com.mindpulse.app.data.local.ScrollLogDao
    fun friendDao(): com.mindpulse.app.data.local.FriendDao
    fun seeder(): com.mindpulse.app.data.local.DatabaseSeeder
}

object WidgetStateLoader {
    suspend fun load(context: Context): WidgetStateSnapshot {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java
        )
        entryPoint.seeder().seedIfNeeded()

        val prefs = entryPoint.preferencesStore().getSnapshot()
        val todayKey = LocalDate.now().toString()
        val todayLog = entryPoint.scrollLogDao().getDay(todayKey)
            ?: DailyLogEntity(dateKey = todayKey, dailyLimitSnapshot = prefs.dailyLimit)
        val todaySummary = todayLog.toDomain(overrideLimit = prefs.dailyLimit)

        val recentLogs = entryPoint.scrollLogDao().getRecentDays(30)
            .map { it.toDomain() }
        val streak = MetricsCalculator.computeStreakDays(
            pastSummariesDescending = recentLogs,
            todaySummary = todaySummary
        )

        val primaryRival = entryPoint.friendDao().getPrimaryRival()
            ?: entryPoint.friendDao().getFriends().firstOrNull()

        return WidgetStateSnapshot(
            todayCount = todaySummary.totalCount,
            dailyLimit = prefs.dailyLimit,
            streakDays = streak,
            neuroState = todaySummary.neuroState,
            userName = prefs.displayName,
            rivalName = primaryRival?.displayName ?: "Hamza",
            rivalCount = primaryRival?.dailyCount ?: 31
        )
    }
}
