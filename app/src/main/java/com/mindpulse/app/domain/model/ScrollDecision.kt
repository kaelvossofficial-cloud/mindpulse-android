package com.mindpulse.app.domain.model

enum class BlockReason(
    val headline: String,
    val subtitle: String
) {
    DAILY_CAP(
        headline = "Daily Reel Limit Reached",
        subtitle = "Close the feed. Protect your focus."
    ),
    FREEZE_ACTIVE(
        headline = "Focus Freeze Active",
        subtitle = "Reels and Shorts are locked during your freeze window."
    ),
    FOCUS_SESSION(
        headline = "Deep Focus Timer Active",
        subtitle = "Short-form feeds stay locked until your focus session ends."
    ),
    TOMORROW_LOCK(
        headline = "Tomorrow Lock Active",
        subtitle = "You committed to a reel-free day today."
    ),
    DETOX_WINDOW(
        headline = "Scheduled Detox Window",
        subtitle = "Short-form feeds pause automatically during this schedule."
    )
}

sealed interface ScrollDecision {
    data object Ignore : ScrollDecision
    data class Allow(val platform: SupportedPlatform, val incremented: Boolean) : ScrollDecision
    data class SpeedBump(val platform: SupportedPlatform, val consecutiveReels: Int) : ScrollDecision
    data class Block(val platform: SupportedPlatform, val reason: BlockReason) : ScrollDecision
}
