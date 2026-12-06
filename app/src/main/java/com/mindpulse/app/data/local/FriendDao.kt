package com.mindpulse.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FriendDao {
    @Query("SELECT * FROM friends ORDER BY dailyCount ASC")
    fun observeFriends(): Flow<List<FriendEntity>>

    @Query("SELECT * FROM friends ORDER BY dailyCount ASC")
    suspend fun getFriends(): List<FriendEntity>

    @Query("SELECT * FROM friends WHERE isPrimaryRival = 1 LIMIT 1")
    fun observePrimaryRival(): Flow<FriendEntity?>

    @Query("SELECT * FROM friends WHERE isPrimaryRival = 1 LIMIT 1")
    suspend fun getPrimaryRival(): FriendEntity?

    @Query("SELECT COUNT(*) FROM friends")
    suspend fun countFriends(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFriend(friend: FriendEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFriends(friends: List<FriendEntity>)

    @Query("UPDATE friends SET isPrimaryRival = CASE WHEN id = :friendId THEN 1 ELSE 0 END")
    suspend fun setPrimaryRival(friendId: String)

    @Query("UPDATE friends SET dailyCount = dailyCount + :delta, updatedAtMs = :nowMs WHERE id = :friendId")
    suspend fun incrementFriendCount(friendId: String, delta: Int, nowMs: Long)

    @Query("DELETE FROM friends WHERE id = :friendId")
    suspend fun deleteFriend(friendId: String)

    @Query("DELETE FROM friends")
    suspend fun deleteAllFriends()
}
