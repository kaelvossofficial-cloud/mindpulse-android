package com.mindpulse.app.domain.model

data class FriendRival(
    val id: String,
    val displayName: String,
    val avatarId: AvatarId,
    val dailyCount: Int,
    val dailyLimit: Int,
    val streakDays: Int,
    val inviteCode: String,
    val isPrimaryRival: Boolean
) {
    val neuroState: NeuroState
        get() = NeuroState.fromProgress(dailyCount, dailyLimit)
}
