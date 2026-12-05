package com.mindpulse.app.data.repository

import android.content.Context
import com.mindpulse.app.data.local.DailyLogEntity
import com.mindpulse.app.data.local.DatabaseSeeder
import com.mindpulse.app.data.local.DetoxWindowDao
import com.mindpulse.app.data.local.DetoxWindowEntity
import com.mindpulse.app.data.local.FriendDao
import com.mindpulse.app.data.local.FriendEntity
import com.mindpulse.app.data.local.ScrollEventEntity
import com.mindpulse.app.data.local.ScrollLogDao
import com.mindpulse.app.data.preferences.UserPreferencesStore
import com.mindpulse.app.domain.engine.MetricsCalculator
import com.mindpulse.app.domain.model.AvatarId
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.DetoxWindow
import com.mindpulse.app.domain.model.FriendRival
import com.mindpulse.app.domain.model.SupportedPlatform
import com.mindpulse.app.domain.model.ThemePreference
import com.mindpulse.app.domain.model.UserPreferences
import com.mindpulse.app.widget.WidgetUpdater
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class MindPulseRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scrollLogDao: ScrollLogDao,
    private val friendDao: FriendDao,
    private val detoxWindowDao: DetoxWindowDao,
    private val preferencesStore: UserPreferencesStore,
    private val seeder: DatabaseSeeder
) : MindPulseRepository {

    private val writeMutex = Mutex()

    override val userPreferences: Flow<UserPreferences> = preferencesStore.preferencesFlow

    override val todaySummary: Flow<DailySummary>
        get() {
            val todayKey = LocalDate.now().toString()
            return combine(
                scrollLogDao.observeDay(todayKey),
                preferencesStore.preferencesFlow
            ) { entity, prefs ->
                entity?.toDomain(overrideLimit = prefs.dailyLimit)
                    ?: DailySummary.empty(todayKey, prefs.dailyLimit)
            }
        }

    override val recentSevenDays: Flow<List<DailySummary>>
        get() = combine(
            scrollLogDao.observeRecentDays(7),
            preferencesStore.preferencesFlow
        ) { entities, prefs ->
            val today = LocalDate.now()
            val byKey = entities.associateBy { it.dateKey }
            (6 downTo 0).map { offset ->
                val dateKey = today.minusDays(offset.toLong()).toString()
                val entity = byKey[dateKey]
                if (offset == 0) {
                    entity?.toDomain(overrideLimit = prefs.dailyLimit)
                        ?: DailySummary.empty(dateKey, prefs.dailyLimit)
                } else {
                    entity?.toDomain() ?: DailySummary.empty(dateKey, prefs.dailyLimit)
                }
            }
        }

    override val streakDays: Flow<Int>
        get() = combine(
            scrollLogDao.observeRecentDays(30),
            todaySummary
        ) { pastLogs, today ->
            MetricsCalculator.computeStreakDays(
                pastSummariesDescending = pastLogs.map { it.toDomain() },
                todaySummary = today
            )
        }

    override val peakDoomscrollHour: Flow<String>
        get() {
            val sinceKey = LocalDate.now().minusDays(6).toString()
            return scrollLogDao.observeEventHoursSince(sinceKey).map { hours ->
                MetricsCalculator.computePeakHourWindow(hours)
            }
        }

    override val friends: Flow<List<FriendRival>> =
        friendDao.observeFriends().map { list -> list.map { it.toDomain() } }

    override val primaryRival: Flow<FriendRival?> =
        friendDao.observePrimaryRival().map { it?.toDomain() }

    override val detoxWindows: Flow<List<DetoxWindow>> =
        detoxWindowDao.observeWindows().map { list -> list.map { it.toDomain() } }

    override suspend fun initialize() {
        preferencesStore.ensureInviteCodeInitialized()
        seeder.seedIfNeeded()
        WidgetUpdater.refreshAll(context)
    }

    override suspend fun completeOnboarding(displayName: String, avatarId: AvatarId, dailyLimit: Int) {
        preferencesStore.completeOnboarding(displayName, avatarId, dailyLimit)
        ensureTodayRowExists(dailyLimit)
        WidgetUpdater.refreshAll(context)
    }

    override suspend fun updateProfile(displayName: String, avatarId: AvatarId) {
        preferencesStore.updateProfile(displayName, avatarId)
        WidgetUpdater.refreshAll(context)
    }

    override suspend fun setDailyLimit(limit: Int) {
        val clamped = limit.coerceIn(10, 150)
        preferencesStore.setDailyLimit(clamped)
        writeMutex.withLock {
            val todayKey = LocalDate.now().toString()
            val current = scrollLogDao.getDay(todayKey)
                ?: DailyLogEntity(dateKey = todayKey, dailyLimitSnapshot = clamped)
            scrollLogDao.upsertDay(
                current.copy(
                    dailyLimitSnapshot = clamped,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
        WidgetUpdater.refreshAll(context)
    }

    override suspend fun setHardStopEnabled(enabled: Boolean) {
        preferencesStore.setHardStopEnabled(enabled)
    }

    override suspend fun setStrictModeEnabled(enabled: Boolean) {
        preferencesStore.setStrictModeEnabled(enabled)
    }

    override suspend fun setSpeedBumpInterval(interval: Int) {
        preferencesStore.setSpeedBumpInterval(interval)
    }

    override suspend fun setFloatingPillEnabled(enabled: Boolean) {
        preferencesStore.setFloatingPillEnabled(enabled)
    }

    override suspend fun setThemePreference(theme: ThemePreference) {
        preferencesStore.setThemePreference(theme)
    }

    override suspend fun setPlatformTracking(platform: SupportedPlatform, enabled: Boolean) {
        preferencesStore.setPlatformTracking(platform, enabled)
    }

    override suspend fun setPlatformBlocking(platform: SupportedPlatform, enabled: Boolean) {
        preferencesStore.setPlatformBlocking(platform, enabled)
    }

    override suspend fun recordReelScroll(platform: SupportedPlatform, count: Int) {
        if (count <= 0) return
        val now = System.currentTimeMillis()
        val todayKey = LocalDate.now().toString()
        val hour = LocalTime.now().hour
        val prefs = preferencesStore.getSnapshot()

        writeMutex.withLock {
            val existing = scrollLogDao.getDay(todayKey)
                ?: DailyLogEntity(dateKey = todayKey, dailyLimitSnapshot = prefs.dailyLimit)
            val updated = when (platform) {
                SupportedPlatform.INSTAGRAM -> existing.copy(instagramCount = existing.instagramCount + count)
                SupportedPlatform.YOUTUBE -> existing.copy(youtubeCount = existing.youtubeCount + count)
                SupportedPlatform.FACEBOOK -> existing.copy(facebookCount = existing.facebookCount + count)
                SupportedPlatform.SNAPCHAT -> existing.copy(snapchatCount = existing.snapchatCount + count)
            }.copy(
                dailyLimitSnapshot = prefs.dailyLimit,
                updatedAtMs = now
            )
            scrollLogDao.upsertDay(updated)

            val events = List(count) {
                ScrollEventEntity(
                    dateKey = todayKey,
                    platformName = platform.name,
                    timestampMs = now,
                    hourOfDay = hour
                )
            }
            scrollLogDao.insertEvents(events)
        }
        WidgetUpdater.refreshAll(context)
    }

    override suspend fun simulateDebugReels(count: Int) {
        if (count <= 0) return
        val distribution = listOf(
            SupportedPlatform.INSTAGRAM,
            SupportedPlatform.YOUTUBE,
            SupportedPlatform.INSTAGRAM,
            SupportedPlatform.FACEBOOK,
            SupportedPlatform.SNAPCHAT
        )
        val todayKey = LocalDate.now().toString()
        val now = System.currentTimeMillis()
        val hour = LocalTime.now().hour
        val prefs = preferencesStore.getSnapshot()

        writeMutex.withLock {
            var ig = 0
            var yt = 0
            var fb = 0
            var snap = 0
            val events = mutableListOf<ScrollEventEntity>()
            repeat(count) { idx ->
                val platform = distribution[idx % distribution.size]
                when (platform) {
                    SupportedPlatform.INSTAGRAM -> ig++
                    SupportedPlatform.YOUTUBE -> yt++
                    SupportedPlatform.FACEBOOK -> fb++
                    SupportedPlatform.SNAPCHAT -> snap++
                }
                events += ScrollEventEntity(
                    dateKey = todayKey,
                    platformName = platform.name,
                    timestampMs = now + idx,
                    hourOfDay = hour
                )
            }

            val existing = scrollLogDao.getDay(todayKey)
                ?: DailyLogEntity(dateKey = todayKey, dailyLimitSnapshot = prefs.dailyLimit)
            scrollLogDao.upsertDay(
                existing.copy(
                    instagramCount = existing.instagramCount + ig,
                    youtubeCount = existing.youtubeCount + yt,
                    facebookCount = existing.facebookCount + fb,
                    snapchatCount = existing.snapchatCount + snap,
                    dailyLimitSnapshot = prefs.dailyLimit,
                    updatedAtMs = now
                )
            )
            scrollLogDao.insertEvents(events)
        }
        WidgetUpdater.refreshAll(context)
    }

    override suspend fun resetTodayCount() {
        val todayKey = LocalDate.now().toString()
        val prefs = preferencesStore.getSnapshot()
        writeMutex.withLock {
            scrollLogDao.upsertDay(
                DailyLogEntity(
                    dateKey = todayKey,
                    instagramCount = 0,
                    youtubeCount = 0,
                    facebookCount = 0,
                    snapchatCount = 0,
                    dailyLimitSnapshot = prefs.dailyLimit,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            scrollLogDao.deleteEventsForDay(todayKey)
        }
        WidgetUpdater.refreshAll(context)
    }

    override suspend fun startInstantFreeze(durationMinutes: Int) {
        val until = System.currentTimeMillis() + durationMinutes * 60_000L
        preferencesStore.setFreezeUntilMs(until)
    }

    override suspend fun cancelInstantFreeze() {
        preferencesStore.setFreezeUntilMs(0L)
    }

    override suspend fun grantTemporaryBypass(durationMinutes: Int) {
        val until = System.currentTimeMillis() + durationMinutes * 60_000L
        preferencesStore.setTemporaryBypassUntilMs(until)
    }

    override suspend fun toggleDetoxWindow(id: String, enabled: Boolean) {
        detoxWindowDao.setEnabled(id, enabled)
    }

    override suspend fun addDetoxWindow(title: String, startMinutes: Int, endMinutes: Int) {
        val cleanTitle = title.trim().ifBlank { "Focus Block" }
        detoxWindowDao.upsertWindow(
            DetoxWindowEntity(
                id = "detox_${UUID.randomUUID()}",
                title = cleanTitle,
                startMinutes = startMinutes.coerceIn(0, 1439),
                endMinutes = endMinutes.coerceIn(0, 1439),
                enabled = true
            )
        )
    }

    override suspend fun deleteDetoxWindow(id: String) {
        detoxWindowDao.deleteWindow(id)
    }

    override suspend fun addLocalFriend(
        displayName: String,
        avatarId: AvatarId,
        initialCount: Int,
        streakDays: Int
    ) {
        val cleanName = displayName.trim().ifBlank { "Rival" }
        val newId = "friend_${UUID.randomUUID()}"
        val codeNum = (1000 + kotlin.math.abs(newId.hashCode() % 9000))
        friendDao.upsertFriend(
            FriendEntity(
                id = newId,
                displayName = cleanName,
                avatarName = avatarId.name,
                dailyCount = initialCount.coerceAtLeast(0),
                dailyLimit = 40,
                streakDays = streakDays.coerceAtLeast(0),
                inviteCode = "MIND-$codeNum",
                isPrimaryRival = false,
                updatedAtMs = System.currentTimeMillis()
            )
        )
        friendDao.setPrimaryRival(newId)
        WidgetUpdater.refreshAll(context)
    }

    override suspend fun selectPrimaryRival(friendId: String) {
        friendDao.setPrimaryRival(friendId)
        WidgetUpdater.refreshAll(context)
    }

    override suspend fun simulateRivalScrolls(friendId: String, delta: Int) {
        friendDao.incrementFriendCount(friendId, delta, System.currentTimeMillis())
        WidgetUpdater.refreshAll(context)
    }

    private suspend fun ensureTodayRowExists(dailyLimit: Int) {
        val todayKey = LocalDate.now().toString()
        if (scrollLogDao.getDay(todayKey) == null) {
            scrollLogDao.upsertDay(
                DailyLogEntity(
                    dateKey = todayKey,
                    dailyLimitSnapshot = dailyLimit,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
    }
}
