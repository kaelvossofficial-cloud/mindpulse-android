package com.mindpulse.app.ui.screens.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mindpulse.app.data.repository.MindPulseRepository
import com.mindpulse.app.domain.model.AvatarId
import com.mindpulse.app.domain.model.BlockReason
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.FriendRival
import com.mindpulse.app.domain.model.ThemePreference
import com.mindpulse.app.domain.model.UserPreferences
import com.mindpulse.app.service.BlockOverlayActivity
import com.mindpulse.app.widget.WidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val todaySummary: DailySummary = DailySummary.empty("today", 40),
    val streakDays: Int = 1,
    val primaryRival: FriendRival? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: MindPulseRepository
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        repository.userPreferences,
        repository.todaySummary,
        repository.streakDays,
        repository.primaryRival
    ) { prefs, summary, streak, rival ->
        SettingsUiState(
            preferences = prefs,
            todaySummary = summary,
            streakDays = streak,
            primaryRival = rival
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState()
    )

    fun updateProfile(displayName: String, avatarId: AvatarId) {
        viewModelScope.launch { repository.updateProfile(displayName, avatarId) }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch { repository.setThemePreference(theme) }
    }

    fun simulatePlusFiveReels() {
        viewModelScope.launch {
            repository.simulateDebugReels(count = 5)
            val current = uiState.value
            val projected = current.todaySummary.totalCount + 5
            if (current.preferences.hardStopEnabled && projected >= current.preferences.dailyLimit) {
                val intent = BlockOverlayActivity.createIntent(
                    context = context,
                    platformName = "Instagram Reels",
                    reason = BlockReason.DAILY_CAP,
                    todayCount = projected,
                    dailyLimit = current.preferences.dailyLimit,
                    strictMode = current.preferences.strictModeEnabled
                )
                context.startActivity(intent)
            }
        }
    }

    fun previewBlockOverlay() {
        val current = uiState.value
        val intent = BlockOverlayActivity.createIntent(
            context = context,
            platformName = "Instagram Reels",
            reason = BlockReason.DAILY_CAP,
            todayCount = current.todaySummary.totalCount.coerceAtLeast(current.preferences.dailyLimit),
            dailyLimit = current.preferences.dailyLimit,
            strictMode = current.preferences.strictModeEnabled
        )
        context.startActivity(intent)
    }

    fun resetTodayCount() {
        viewModelScope.launch { repository.resetTodayCount() }
    }

    fun isWidgetPinSupported(): Boolean = WidgetUpdater.isPinSupported(context)

    fun pinBrainStateWidget(): Boolean = WidgetUpdater.pinBrainStateWidget(context)

    fun pinScrollBattleWidget(): Boolean = WidgetUpdater.pinScrollBattleWidget(context)
}
