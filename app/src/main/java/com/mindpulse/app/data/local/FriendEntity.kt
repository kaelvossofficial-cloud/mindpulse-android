package com.mindpulse.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.mindpulse.app.domain.model.AvatarId
import com.mindpulse.app.domain.model.FriendRival

@Entity(tableName = "friends")
data class FriendEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val avatarName: String,
    val dailyCount: Int,
    val dailyLimit: Int,
    val streakDays: Int,
    val inviteCode: String,
    val isPrimaryRival: Boolean,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun toDomain(): FriendRival = FriendRival(
        id = id,
        displayName = displayName,
        avatarId = AvatarId.fromName(avatarName),
        dailyCount = dailyCount,
        dailyLimit = dailyLimit,
        streakDays = streakDays,
        inviteCode = inviteCode,
        isPrimaryRival = isPrimaryRival
    )
}
