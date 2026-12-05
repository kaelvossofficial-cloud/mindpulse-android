package com.mindpulse.app.domain.model

enum class NeuroState(
    val title: String,
    val badgeLabel: String,
    val summaryHint: String
) {
    FRESH(
        title = "Brain Sharp",
        badgeLabel = "Sharp",
        summaryHint = "Focus reserves high"
    ),
    STRAINED(
        title = "Getting Foggy",
        badgeLabel = "Foggy",
        summaryHint = "Attention beginning to drift"
    ),
    CRACKING(
        title = "Overloaded",
        badgeLabel = "Overloaded",
        summaryHint = "Approaching daily limit"
    ),
    FRIED(
        title = "Brain Fried",
        badgeLabel = "Fried",
        summaryHint = "Daily limit reached"
    );

    companion object {
        fun fromProgress(count: Int, limit: Int): NeuroState {
            if (limit <= 0) {
                return if (count > 0) FRIED else FRESH
            }
            val ratio = count.toFloat() / limit.toFloat()
            return when {
                ratio >= 1.0f -> FRIED
                ratio >= 0.75f -> CRACKING
                ratio >= 0.40f -> STRAINED
                else -> FRESH
            }
        }
    }
}
