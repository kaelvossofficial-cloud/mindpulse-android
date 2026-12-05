package com.mindpulse.app.data.local

import com.mindpulse.app.domain.model.AvatarId
import com.mindpulse.app.domain.model.SupportedPlatform
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class DatabaseSeeder @Inject constructor(
    private val scrollLogDao: ScrollLogDao,
    private val friendDao: FriendDao,
    private val detoxWindowDao: DetoxWindowDao
) {
    private val mutex = Mutex()

    suspend fun seedIfNeeded() = mutex.withLock {
        seedFriendsIfEmpty()
        seedDetoxWindowsIfEmpty()
        seedHistoryLogsIfEmpty()
    }

    private suspend fun seedFriendsIfEmpty() {
        if (friendDao.countFriends() > 0) return
        val now = System.currentTimeMillis()
        val seededFriends = listOf(
            FriendEntity(
                id = "friend_zayd",
                displayName = "Zayd",
                avatarName = AvatarId.ORBIT.name,
                dailyCount = 12,
                dailyLimit = 40,
                streakDays = 11,
                inviteCode = "MIND-2041",
                isPrimaryRival = false,
                updatedAtMs = now
            ),
            FriendEntity(
                id = "friend_amina",
                displayName = "Amina",
                avatarName = AvatarId.LOTUS.name,
                dailyCount = 19,
                dailyLimit = 40,
                streakDays = 7,
                inviteCode = "MIND-3318",
                isPrimaryRival = false,
                updatedAtMs = now
            ),
            FriendEntity(
                id = "friend_hamza",
                displayName = "Hamza",
                avatarName = AvatarId.HEX.name,
                dailyCount = 31,
                dailyLimit = 40,
                streakDays = 4,
                inviteCode = "MIND-5120",
                isPrimaryRival = true,
                updatedAtMs = now
            ),
            FriendEntity(
                id = "friend_sara",
                displayName = "Sara",
                avatarName = AvatarId.SPARK.name,
                dailyCount = 43,
                dailyLimit = 40,
                streakDays = 2,
                inviteCode = "MIND-6704",
                isPrimaryRival = false,
                updatedAtMs = now
            ),
            FriendEntity(
                id = "friend_rohan",
                displayName = "Rohan",
                avatarName = AvatarId.PULSE.name,
                dailyCount = 68,
                dailyLimit = 40,
                streakDays = 0,
                inviteCode = "MIND-9185",
                isPrimaryRival = false,
                updatedAtMs = now
            )
        )
        friendDao.insertFriends(seededFriends)
    }

    private suspend fun seedDetoxWindowsIfEmpty() {
        if (detoxWindowDao.countWindows() > 0) return
        val windows = listOf(
            DetoxWindowEntity(
                id = "detox_deep_study",
                title = "Deep Study",
                startMinutes = 16 * 60, // 4:00 PM
                endMinutes = 20 * 60,   // 8:00 PM
                enabled = false
            ),
            DetoxWindowEntity(
                id = "detox_sleep_guard",
                title = "Sleep Guard",
                startMinutes = 22 * 60 + 30, // 10:30 PM
                endMinutes = 7 * 60,         // 7:00 AM
                enabled = true
            )
        )
        detoxWindowDao.insertWindows(windows)
    }

    private suspend fun seedHistoryLogsIfEmpty() {
        if (scrollLogDao.countDays() > 0) return
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()
        // 6 prior days of realistic varied usage + today starting cleanly at 0
        val templateCounts = listOf(
            Triple(6, listOf(22, 14, 7, 5), 40),
            Triple(5, listOf(16, 11, 5, 4), 40),
            Triple(4, listOf(14, 9, 3, 2), 40),
            Triple(3, listOf(18, 12, 4, 4), 40),
            Triple(2, listOf(11, 8, 2, 1), 40),
            Triple(1, listOf(12, 7, 3, 2), 40)
        )

        val logs = mutableListOf<DailyLogEntity>()
        val events = mutableListOf<ScrollEventEntity>()

        for ((daysAgo, breakdown, limit) in templateCounts) {
            val date = today.minusDays(daysAgo.toLong())
            val dateKey = date.toString()
            val timestamp = date.atTime(22, 15).atZone(zone).toInstant().toEpochMilli()
            logs += DailyLogEntity(
                dateKey = dateKey,
                instagramCount = breakdown[0],
                youtubeCount = breakdown[1],
                facebookCount = breakdown[2],
                snapchatCount = breakdown[3],
                dailyLimitSnapshot = limit,
                updatedAtMs = timestamp
            )
            // Seed sample hourly timestamps concentrating around 10 PM - 11 PM for realistic peak-hour insights
            val sampleHours = listOf(13, 18, 21, 22, 22, 22, 22, 23)
            sampleHours.forEachIndexed { idx, hour ->
                events += ScrollEventEntity(
                    dateKey = dateKey,
                    platformName = SupportedPlatform.entries[idx % SupportedPlatform.entries.size].name,
                    timestampMs = date.atTime(hour, (idx * 7) % 60).atZone(zone).toInstant().toEpochMilli(),
                    hourOfDay = hour
                )
            }
        }

        // Today row starts at 0 so the user sees immediate clean state + increments live
        logs += DailyLogEntity(
            dateKey = today.toString(),
            instagramCount = 0,
            youtubeCount = 0,
            facebookCount = 0,
            snapchatCount = 0,
            dailyLimitSnapshot = 40,
            updatedAtMs = System.currentTimeMillis()
        )

        scrollLogDao.insertDays(logs)
        scrollLogDao.insertEvents(events)
    }
}
