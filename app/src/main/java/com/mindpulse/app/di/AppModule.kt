package com.mindpulse.app.di

import android.content.Context
import androidx.room.Room
import com.mindpulse.app.data.local.DetoxWindowDao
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
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): MindPulseDatabase =
        Room.databaseBuilder(
            context,
            MindPulseDatabase::class.java,
            "mindpulse.db"
        ).fallbackToDestructiveMigration().build()

    @Provides
    fun provideScrollLogDao(db: MindPulseDatabase): ScrollLogDao = db.scrollLogDao()

    @Provides
    fun provideFriendDao(db: MindPulseDatabase): FriendDao = db.friendDao()

    @Provides
    fun provideDetoxWindowDao(db: MindPulseDatabase): DetoxWindowDao = db.detoxWindowDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindMindPulseRepository(impl: MindPulseRepositoryImpl): MindPulseRepository
}
