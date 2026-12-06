package com.mindpulse.app.domain.model

data class ScrollEvent(
    val id: Long,
    val dateKey: String,
    val platform: SupportedPlatform,
    val timestampMs: Long,
    val hourOfDay: Int
)
