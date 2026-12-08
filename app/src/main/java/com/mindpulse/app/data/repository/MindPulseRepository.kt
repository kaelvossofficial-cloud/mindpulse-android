package com.mindpulse.app.data.repository

import com.mindpulse.app.domain.model.AvatarId
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.DetectionSensitivity
import com.mindpulse.app.domain.model.DetoxWindow
import com.mindpulse.app.domain.model.FocusSession
import com.mindpulse.app.domain.model.FriendRival
import com.mindpulse.app.domain.model.ScrollEvent
import com.mindpulse.app.domain.model.SupportedPlatform
import com.mindpulse.app.domain.model.ThemePreference
import com.mindpulse.app.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow

interface MindPulseRepository {
    val userPreferences: Flow<UserPreferences>
    val todaySummary: Flow<DailySummary>
    val recentSevenDays: Flow<List<DailySummary>>
    val recentTwentyEightDays: Flow<List<DailySummary>>
    val allTimeSummaries: Flow<List<DailySummary>>

    val todayEvents: Flow<List<ScrollEvent>>
    val recentSevenDayEvents: Flow<List<ScrollEvent>>
    val recentTwentyEightDayEvents: Flow<List<ScrollEvent>>
    val allTimeEvents: Flow<List<ScrollEvent>>

    val streakDays: Flow<Int>
    val peakDoomscrollHour: Flow<String>
    val friends: Flow<List<FriendRival>>
    val primaryRival: Flow<FriendRival?>
    val detoxWindows: Flow<List<DetoxWindow>>
    val completedFocusSessions: Flow<List<FocusSession>>

    suspend fun initialize()
    suspend fun completeOnboarding(displayName: String, avatarId: AvatarId, dailyLimit: Int)
    suspend fun updateProfile(displayName: String, avatarId: AvatarId)
    suspend fun setDailyLimit(limit: Int)
    suspend fun setHardStopEnabled(enabled: Boolean)
    suspend fun setStrictModeEnabled(enabled: Boolean)
    suspend fun setSpeedBumpInterval(interval: Int)
    suspend fun setFloatingPillEnabled(enabled: Boolean)
    suspend fun setPillRemindersEnabled(enabled: Boolean)
    suspend fun snoozeFloatingPill(durationHours: Int)
    suspend fun resumeFloatingPill()
    suspend fun scheduleTomorrowLock()
    suspend fun clearTomorrowLock()
    suspend fun recordUrgeResetCompleted()
    suspend fun setThemePreference(theme: ThemePreference)
    suspend fun setDetectionSensitivity(sensitivity: DetectionSensitivity)
    suspend fun setCountFirstReelOnOpen(enabled: Boolean)
    suspend fun setPlatformTracking(platform: SupportedPlatform, enabled: Boolean)
    suspend fun setPlatformBlocking(platform: SupportedPlatform, enabled: Boolean)

    suspend fun recordReelScroll(platform: SupportedPlatform, count: Int = 1)
    suspend fun simulateDebugReels(count: Int = 5)
    suspend fun resetTodayCount()
    suspend fun clearAllHistory()
    suspend fun exportCsvReport(): String

    suspend fun startInstantFreeze(durationMinutes: Int = 30)
    suspend fun cancelInstantFreeze()
    suspend fun startFocusSession(durationMinutes: Int)
    suspend fun completeOrCancelFocusSession(completed: Boolean)
    suspend fun grantTemporaryBypass(durationMinutes: Int = 5)

    suspend fun toggleDetoxWindow(id: String, enabled: Boolean)
    suspend fun addDetoxWindow(title: String, startMinutes: Int, endMinutes: Int)
    suspend fun deleteDetoxWindow(id: String)

    suspend fun addLocalFriend(displayName: String, avatarId: AvatarId, initialCount: Int, streakDays: Int)
    suspend fun selectPrimaryRival(friendId: String)
    suspend fun simulateRivalScrolls(friendId: String, delta: Int = 3)
    suspend fun deleteFriend(friendId: String)
}
