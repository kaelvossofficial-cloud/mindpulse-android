package com.mindpulse.app.domain.model

data class DailySummary(
    val dateKey: String,
    val instagramCount: Int,
    val youtubeCount: Int,
    val facebookCount: Int,
    val snapchatCount: Int,
    val dailyLimit: Int
) {
    val totalCount: Int
        get() = instagramCount + youtubeCount + facebookCount + snapchatCount

    val remainingReels: Int
        get() = (dailyLimit - totalCount).coerceAtLeast(0)

    val neuroState: NeuroState
        get() = NeuroState.fromProgress(totalCount, dailyLimit)

    val progressFraction: Float
        get() = if (dailyLimit <= 0) {
            if (totalCount > 0) 1f else 0f
        } else {
            (totalCount.toFloat() / dailyLimit.toFloat()).coerceIn(0f, 1.5f)
        }

    fun countFor(platform: SupportedPlatform): Int = when (platform) {
        SupportedPlatform.INSTAGRAM -> instagramCount
        SupportedPlatform.YOUTUBE -> youtubeCount
        SupportedPlatform.FACEBOOK -> facebookCount
        SupportedPlatform.SNAPCHAT -> snapchatCount
    }

    companion object {
        fun empty(dateKey: String, dailyLimit: Int = 40): DailySummary = DailySummary(
            dateKey = dateKey,
            instagramCount = 0,
            youtubeCount = 0,
            facebookCount = 0,
            snapchatCount = 0,
            dailyLimit = dailyLimit
        )
    }
}
