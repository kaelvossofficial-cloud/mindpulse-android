package com.mindpulse.app.data.local

import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class DatabaseSeeder @Inject constructor(
    private val scrollLogDao: ScrollLogDao,
    private val detoxWindowDao: DetoxWindowDao
) {
    private val mutex = Mutex()

    suspend fun seedIfNeeded() = mutex.withLock {
        seedDetoxWindowPresetsIfEmpty()
        ensureTodayRowExists()
    }

    private suspend fun seedDetoxWindowPresetsIfEmpty() {
        if (detoxWindowDao.countWindows() > 0) return
        val presets = listOf(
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
                enabled = false
            )
        )
        detoxWindowDao.insertWindows(presets)
    }

    private suspend fun ensureTodayRowExists() {
        val todayKey = LocalDate.now().toString()
        if (scrollLogDao.getDay(todayKey) == null) {
            scrollLogDao.upsertDay(
                DailyLogEntity(
                    dateKey = todayKey,
                    instagramCount = 0,
                    youtubeCount = 0,
                    facebookCount = 0,
                    snapchatCount = 0,
                    dailyLimitSnapshot = 40,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
    }
}
