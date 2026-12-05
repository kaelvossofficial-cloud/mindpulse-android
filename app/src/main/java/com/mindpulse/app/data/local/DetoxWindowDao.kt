package com.mindpulse.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DetoxWindowDao {
    @Query("SELECT * FROM detox_windows ORDER BY startMinutes ASC")
    fun observeWindows(): Flow<List<DetoxWindowEntity>>

    @Query("SELECT * FROM detox_windows ORDER BY startMinutes ASC")
    suspend fun getWindows(): List<DetoxWindowEntity>

    @Query("SELECT COUNT(*) FROM detox_windows")
    suspend fun countWindows(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWindow(window: DetoxWindowEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWindows(windows: List<DetoxWindowEntity>)

    @Query("UPDATE detox_windows SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("DELETE FROM detox_windows WHERE id = :id")
    suspend fun deleteWindow(id: String)
}
