package com.mindpulse.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        DailyLogEntity::class,
        ScrollEventEntity::class,
        FriendEntity::class,
        DetoxWindowEntity::class,
        FocusSessionEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class MindPulseDatabase : RoomDatabase() {
    abstract fun scrollLogDao(): ScrollLogDao
    abstract fun friendDao(): FriendDao
    abstract fun detoxWindowDao(): DetoxWindowDao
    abstract fun focusSessionDao(): FocusSessionDao
}
