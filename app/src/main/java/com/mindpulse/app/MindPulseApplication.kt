package com.mindpulse.app

import android.app.Application
import com.mindpulse.app.data.repository.MindPulseRepository
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp
class MindPulseApplication : Application() {

    @Inject
    lateinit var repository: MindPulseRepository

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            repository.initialize()
        }
    }
}
