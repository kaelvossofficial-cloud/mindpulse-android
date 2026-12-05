package com.mindpulse.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.mindpulse.app.domain.model.DailySummary

@Entity(tableName = "daily_logs")
data class DailyLogEntity(
    @PrimaryKey val dateKey: String,
    val instagramCount: Int = 0,
    val youtubeCount: Int = 0,
    val facebookCount: Int = 0,
    val snapchatCount: Int = 0,
    val dailyLimitSnapshot: Int = 40,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun toDomain(overrideLimit: Int? = null): DailySummary = DailySummary(
        dateKey = dateKey,
        instagramCount = instagramCount,
        youtubeCount = youtubeCount,
        facebookCount = facebookCount,
        snapchatCount = snapchatCount,
        dailyLimit = overrideLimit ?: dailyLimitSnapshot
    )
}
