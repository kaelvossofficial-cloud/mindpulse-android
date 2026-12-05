package com.mindpulse.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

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
)
