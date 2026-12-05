package com.mindpulse.app.domain.model

import java.util.Locale

data class DetoxWindow(
    val id: String,
    val title: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val enabled: Boolean
) {
    fun isActiveAt(minuteOfDay: Int): Boolean {
        if (!enabled) return false
        val normalized = ((minuteOfDay % 1440) + 1440) % 1440
        return if (startMinutes <= endMinutes) {
            normalized in startMinutes until endMinutes
        } else {
            // Overnight range, e.g. 22:30 (1350) -> 07:00 (420)
            normalized >= startMinutes || normalized < endMinutes
        }
    }

    fun formattedRange(): String = "${formatMinutes(startMinutes)} – ${formatMinutes(endMinutes)}"

    companion object {
        fun formatMinutes(totalMinutes: Int): String {
            val m = ((totalMinutes % 1440) + 1440) % 1440
            val hour24 = m / 60
            val min = m % 60
            val period = if (hour24 < 12) "AM" else "PM"
            val hour12 = when {
                hour24 == 0 -> 12
                hour24 > 12 -> hour24 - 12
                else -> hour24
            }
            return String.format(Locale.US, "%d:%02d %s", hour12, min, period)
        }
    }
}
