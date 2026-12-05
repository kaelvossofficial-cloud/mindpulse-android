package com.mindpulse.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScrollLogDao {
    @Query("SELECT * FROM daily_logs WHERE dateKey = :dateKey LIMIT 1")
    fun observeDay(dateKey: String): Flow<DailyLogEntity?>

    @Query("SELECT * FROM daily_logs WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getDay(dateKey: String): DailyLogEntity?

    @Query("SELECT * FROM daily_logs ORDER BY dateKey DESC LIMIT :limit")
    fun observeRecentDays(limit: Int): Flow<List<DailyLogEntity>>

    @Query("SELECT * FROM daily_logs ORDER BY dateKey DESC LIMIT :limit")
    suspend fun getRecentDays(limit: Int): List<DailyLogEntity>

    @Query("SELECT COUNT(*) FROM daily_logs")
    suspend fun countDays(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDay(entity: DailyLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDays(entities: List<DailyLogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: ScrollEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<ScrollEventEntity>)

    @Query("SELECT hourOfDay FROM scroll_events WHERE dateKey >= :sinceDateKey")
    fun observeEventHoursSince(sinceDateKey: String): Flow<List<Int>>

    @Query("DELETE FROM scroll_events WHERE dateKey = :dateKey")
    suspend fun deleteEventsForDay(dateKey: String)
}
