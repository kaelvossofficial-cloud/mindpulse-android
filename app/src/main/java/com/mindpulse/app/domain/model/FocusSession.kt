package com.mindpulse.app.domain.model

data class FocusSession(
    val id: Long,
    val dateKey: String,
    val durationMinutes: Int,
    val completedAtMs: Long
)
