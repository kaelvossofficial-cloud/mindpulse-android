package com.mindpulse.app.ui.screens.battles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mindpulse.app.data.repository.MindPulseRepository
import com.mindpulse.app.domain.model.AvatarId
import com.mindpulse.app.domain.model.FriendRival
import com.mindpulse.app.domain.model.NeuroState
import com.mindpulse.app.domain.model.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Duration
import java.time.LocalDateTime
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LeaderboardEntry(
    val id: String,
    val displayName: String,
    val avatarId: AvatarId,
    val dailyCount: Int,
    val dailyLimit: Int,
    val streakDays: Int,
    val isCurrentUser: Boolean,
    val isPrimaryRival: Boolean
) {
    val neuroState: NeuroState
        get() = NeuroState.fromProgress(dailyCount, dailyLimit)
}

data class BattlesUiState(
    val preferences: UserPreferences = UserPreferences(),
    val userTodayCount: Int = 0,
    val userStreakDays: Int = 1,
    val primaryRival: FriendRival? = null,
    val leaderboard: List<LeaderboardEntry> = emptyList(),
    val midnightCountdown: String = "00h 00m 00s"
)

@HiltViewModel
class BattlesViewModel @Inject constructor(
    private val repository: MindPulseRepository
) : ViewModel() {

    private val countdownTicker = flow {
        while (true) {
            emit(formatMidnightCountdown())
            delay(1000L)
        }
    }

    val uiState: StateFlow<BattlesUiState> = combine(
        repository.userPreferences,
        repository.todaySummary,
        repository.streakDays,
        repository.friends,
        countdownTicker
    ) { prefs, summary, streak, friendsList, countdown ->
        val rival = friendsList.firstOrNull { it.isPrimaryRival } ?: friendsList.firstOrNull()
        val youEntry = LeaderboardEntry(
            id = "current_user",
            displayName = "${prefs.displayName} (You)",
            avatarId = prefs.avatarId,
            dailyCount = summary.totalCount,
            dailyLimit = prefs.dailyLimit,
            streakDays = streak,
            isCurrentUser = true,
            isPrimaryRival = false
        )
        val friendEntries = friendsList.map { friend ->
            LeaderboardEntry(
                id = friend.id,
                displayName = friend.displayName,
                avatarId = friend.avatarId,
                dailyCount = friend.dailyCount,
                dailyLimit = friend.dailyLimit,
                streakDays = friend.streakDays,
                isCurrentUser = false,
                isPrimaryRival = rival?.id == friend.id
            )
        }
        val combined = (friendEntries + youEntry).sortedWith(
            compareBy<LeaderboardEntry> { it.dailyCount }.thenByDescending { it.streakDays }
        )

        BattlesUiState(
            preferences = prefs,
            userTodayCount = summary.totalCount,
            userStreakDays = streak,
            primaryRival = rival,
            leaderboard = combined,
            midnightCountdown = countdown
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BattlesUiState()
    )

    fun selectRival(friendId: String) {
        viewModelScope.launch { repository.selectPrimaryRival(friendId) }
    }

    fun addLocalRival(name: String, avatarId: AvatarId, initialCount: Int) {
        viewModelScope.launch {
            repository.addLocalFriend(
                displayName = name,
                avatarId = avatarId,
                initialCount = initialCount,
                streakDays = 1
            )
        }
    }

    fun simulateRivalScrolls(friendId: String) {
        viewModelScope.launch { repository.simulateRivalScrolls(friendId, delta = 3) }
    }

    fun deleteFriend(friendId: String) {
        viewModelScope.launch { repository.deleteFriend(friendId) }
    }

    private fun formatMidnightCountdown(): String {
        val now = LocalDateTime.now()
        val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay()
        val diff = Duration.between(now, nextMidnight).coerceAtLeast(Duration.ZERO)
        val hours = diff.toHours()
        val minutes = (diff.toMinutes() % 60)
        val seconds = (diff.seconds % 60)
        return String.format(Locale.US, "%02dh %02dm %02ds", hours, minutes, seconds)
    }
}
