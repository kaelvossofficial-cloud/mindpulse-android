package com.mindpulse.app.ui.screens.limits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mindpulse.app.data.repository.MindPulseRepository
import com.mindpulse.app.domain.model.DetectionSensitivity
import com.mindpulse.app.domain.model.DetoxWindow
import com.mindpulse.app.domain.model.SupportedPlatform
import com.mindpulse.app.domain.model.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LimitsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val detoxWindows: List<DetoxWindow> = emptyList(),
    val tomorrowLocked: Boolean = false
)

@HiltViewModel
class LimitsViewModel @Inject constructor(
    private val repository: MindPulseRepository
) : ViewModel() {

    val uiState: StateFlow<LimitsUiState> = combine(
        repository.userPreferences,
        repository.detoxWindows
    ) { prefs, windows ->
        val tomorrowKey = LocalDate.now().plusDays(1).toString()
        LimitsUiState(
            preferences = prefs,
            detoxWindows = windows,
            tomorrowLocked = prefs.tomorrowLockDateKey == tomorrowKey
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LimitsUiState()
    )

    fun setDailyLimit(limit: Int) {
        viewModelScope.launch { repository.setDailyLimit(limit) }
    }

    fun setHardStopEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setHardStopEnabled(enabled) }
    }

    fun setStrictModeEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setStrictModeEnabled(enabled) }
    }

    fun setTomorrowLock(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                repository.scheduleTomorrowLock()
            } else {
                repository.clearTomorrowLock()
            }
        }
    }

    fun setSpeedBumpInterval(interval: Int) {
        viewModelScope.launch { repository.setSpeedBumpInterval(interval) }
    }

    fun setDetectionSensitivity(sensitivity: DetectionSensitivity) {
        viewModelScope.launch { repository.setDetectionSensitivity(sensitivity) }
    }

    fun setCountFirstReelOnOpen(enabled: Boolean) {
        viewModelScope.launch { repository.setCountFirstReelOnOpen(enabled) }
    }

    fun setPillRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setPillRemindersEnabled(enabled) }
    }

    fun setPlatformTracking(platform: SupportedPlatform, enabled: Boolean) {
        viewModelScope.launch { repository.setPlatformTracking(platform, enabled) }
    }

    fun setPlatformBlocking(platform: SupportedPlatform, enabled: Boolean) {
        viewModelScope.launch { repository.setPlatformBlocking(platform, enabled) }
    }

    fun toggleDetoxWindow(id: String, enabled: Boolean) {
        viewModelScope.launch { repository.toggleDetoxWindow(id, enabled) }
    }

    fun addDetoxWindow(title: String, startMinutes: Int, endMinutes: Int) {
        viewModelScope.launch { repository.addDetoxWindow(title, startMinutes, endMinutes) }
    }

    fun deleteDetoxWindow(id: String) {
        viewModelScope.launch { repository.deleteDetoxWindow(id) }
    }
}
