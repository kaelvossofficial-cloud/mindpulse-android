package com.mindpulse.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.mindpulse.app.domain.model.FocusSession

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateKey: String,
    val durationMinutes: Int,
    val completedAtMs: Long
) {
    fun toDomain(): FocusSession = FocusSession(
        id = id,
        dateKey = dateKey,
        durationMinutes = durationMinutes,
        completedAtMs = completedAtMs
    )
}
