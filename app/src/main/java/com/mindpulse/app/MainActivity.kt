package com.mindpulse.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mindpulse.app.data.repository.MindPulseRepository
import com.mindpulse.app.domain.model.UserPreferences
import com.mindpulse.app.ui.navigation.MindPulseNavHost
import com.mindpulse.app.ui.theme.MindPulseTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var repository: MindPulseRepository

    private var requestedTabKey by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        requestedTabKey = intent?.getStringExtra(EXTRA_START_TAB)
        val initialPrefs = runBlocking { repository.userPreferences.first() }

        setContent {
            val prefs by repository.userPreferences.collectAsStateWithLifecycle(initialValue = initialPrefs)
            MindPulseTheme(themePreference = prefs.themePreference) {
                MindPulseNavHost(
                    onboardingCompleted = initialPrefs.onboardingCompleted,
                    initialTabKey = requestedTabKey
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedTabKey = intent.getStringExtra(EXTRA_START_TAB)
    }

    companion object {
        const val EXTRA_START_TAB = "extra_start_tab"
    }
}
