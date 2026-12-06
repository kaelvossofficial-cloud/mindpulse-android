package com.mindpulse.app.ui.screens.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mindpulse.app.data.repository.MindPulseRepository
import com.mindpulse.app.domain.model.AvatarId
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OnboardingUiState(
    val stepIndex: Int = 0,
    val dailyLimit: Int = 40,
    val displayName: String = "Alex",
    val selectedAvatar: AvatarId = AvatarId.MOCHI,
    val isSaving: Boolean = false
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val repository: MindPulseRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun nextStep() {
        _uiState.update { it.copy(stepIndex = (it.stepIndex + 1).coerceAtMost(2)) }
    }

    fun previousStep() {
        _uiState.update { it.copy(stepIndex = (it.stepIndex - 1).coerceAtLeast(0)) }
    }

    fun setDailyLimit(limit: Int) {
        _uiState.update { it.copy(dailyLimit = limit.coerceIn(20, 100)) }
    }

    fun setDisplayName(name: String) {
        _uiState.update { it.copy(displayName = name) }
    }

    fun selectAvatar(avatarId: AvatarId) {
        _uiState.update { it.copy(selectedAvatar = avatarId) }
    }

    fun completeOnboarding(onCompleted: () -> Unit) {
        val current = _uiState.value
        if (current.isSaving) return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            repository.completeOnboarding(
                displayName = current.displayName,
                avatarId = current.selectedAvatar,
                dailyLimit = current.dailyLimit
            )
            onCompleted()
        }
    }
}
