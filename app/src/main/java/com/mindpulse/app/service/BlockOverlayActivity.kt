package com.mindpulse.app.service

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.mindpulse.app.data.repository.MindPulseRepository
import com.mindpulse.app.domain.model.BlockReason
import com.mindpulse.app.domain.model.UserPreferences
import com.mindpulse.app.ui.screens.blocker.BlockOverlayScreen
import com.mindpulse.app.ui.theme.MindPulseTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class BlockOverlayActivity : ComponentActivity() {

    @Inject
    lateinit var repository: MindPulseRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val platformName = intent.getStringExtra(EXTRA_PLATFORM_NAME) ?: "Short-Form Feed"
        val reasonName = intent.getStringExtra(EXTRA_BLOCK_REASON) ?: BlockReason.DAILY_CAP.name
        val reason = runCatching { BlockReason.valueOf(reasonName) }.getOrDefault(BlockReason.DAILY_CAP)
        val todayCount = intent.getIntExtra(EXTRA_TODAY_COUNT, 40)
        val dailyLimit = intent.getIntExtra(EXTRA_DAILY_LIMIT, 40)
        val strictMode = intent.getBooleanExtra(EXTRA_STRICT_MODE, false)

        setContent {
            val prefs by repository.userPreferences.collectAsStateWithLifecycle(initialValue = UserPreferences())
            MindPulseTheme(themePreference = prefs.themePreference) {
                BlockOverlayScreen(
                    platformName = platformName,
                    reason = reason,
                    todayCount = todayCount,
                    dailyLimit = dailyLimit,
                    strictMode = strictMode,
                    onExitToHome = {
                        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                            addCategory(Intent.CATEGORY_HOME)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        startActivity(homeIntent)
                        finish()
                    },
                    onGrantEmergencyBypass = {
                        lifecycleScope.launch {
                            repository.grantTemporaryBypass(durationMinutes = 5)
                            finish()
                        }
                    }
                )
            }
        }
    }

    companion object {
        private const val EXTRA_PLATFORM_NAME = "extra_platform_name"
        private const val EXTRA_BLOCK_REASON = "extra_block_reason"
        private const val EXTRA_TODAY_COUNT = "extra_today_count"
        private const val EXTRA_DAILY_LIMIT = "extra_daily_limit"
        private const val EXTRA_STRICT_MODE = "extra_strict_mode"

        fun createIntent(
            context: Context,
            platformName: String,
            reason: BlockReason,
            todayCount: Int,
            dailyLimit: Int,
            strictMode: Boolean
        ): Intent = Intent(context, BlockOverlayActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_PLATFORM_NAME, platformName)
            putExtra(EXTRA_BLOCK_REASON, reason.name)
            putExtra(EXTRA_TODAY_COUNT, todayCount)
            putExtra(EXTRA_DAILY_LIMIT, dailyLimit)
            putExtra(EXTRA_STRICT_MODE, strictMode)
        }
    }
}
