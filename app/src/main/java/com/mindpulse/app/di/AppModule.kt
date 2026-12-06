package com.mindpulse.app.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.mindpulse.app.data.local.DetoxWindowDao
import com.mindpulse.app.data.local.FocusSessionDao
import com.mindpulse.app.data.local.FriendDao
import com.mindpulse.app.data.local.MindPulseDatabase
import com.mindpulse.app.data.local.ScrollLogDao
import com.mindpulse.app.data.repository.MindPulseRepository
import com.mindpulse.app.data.repository.MindPulseRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.LocalDate
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `focus_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dateKey` TEXT NOT NULL, `durationMinutes` INTEGER NOT NULL, `completedAtMs` INTEGER NOT NULL)"
            )
            // Clean out any v1.0.0 pre-seeded demo friends or demo historical rows
            db.execSQL(
                "DELETE FROM friends WHERE id IN ('friend_zayd','friend_amina','friend_hamza','friend_sara','friend_rohan')"
            )
            val todayKey = LocalDate.now().toString()
            db.execSQL("DELETE FROM daily_logs WHERE dateKey < ?", arrayOf(todayKey))
            db.execSQL("DELETE FROM scroll_events WHERE dateKey < ?", arrayOf(todayKey))
        }
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): MindPulseDatabase =
        Room.databaseBuilder(
            context,
            MindPulseDatabase::class.java,
            "mindpulse.db"
        )
            .addMigrations(MIGRATION_1_2)
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideScrollLogDao(db: MindPulseDatabase): ScrollLogDao = db.scrollLogDao()

    @Provides
    fun provideFriendDao(db: MindPulseDatabase): FriendDao = db.friendDao()

    @Provides
    fun provideDetoxWindowDao(db: MindPulseDatabase): DetoxWindowDao = db.detoxWindowDao()

    @Provides
    fun provideFocusSessionDao(db: MindPulseDatabase): FocusSessionDao = db.focusSessionDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindMindPulseRepository(impl: MindPulseRepositoryImpl): MindPulseRepository
}
