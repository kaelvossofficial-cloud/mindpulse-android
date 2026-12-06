package com.mindpulse.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mindpulse.app.domain.model.ScrollEvent
import com.mindpulse.app.domain.model.SupportedPlatform

@Entity(
    tableName = "scroll_events",
    indices = [Index(value = ["dateKey"])]
)
data class ScrollEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateKey: String,
    val platformName: String,
    val timestampMs: Long,
    val hourOfDay: Int
) {
    fun toDomain(): ScrollEvent = ScrollEvent(
        id = id,
        dateKey = dateKey,
        platform = runCatching { SupportedPlatform.valueOf(platformName) }
            .getOrDefault(SupportedPlatform.INSTAGRAM),
        timestampMs = timestampMs,
        hourOfDay = hourOfDay
    )
}
