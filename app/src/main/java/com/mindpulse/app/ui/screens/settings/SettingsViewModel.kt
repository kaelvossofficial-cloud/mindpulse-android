package com.mindpulse.app.ui.screens.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mindpulse.app.data.repository.MindPulseRepository
import com.mindpulse.app.domain.engine.MetricsCalculator
import com.mindpulse.app.domain.model.AvatarId
import com.mindpulse.app.domain.model.BlockReason
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.FocusSession
import com.mindpulse.app.domain.model.FriendRival
import com.mindpulse.app.domain.model.ScrollEvent
import com.mindpulse.app.domain.model.ThemePreference
import com.mindpulse.app.domain.model.UserPreferences
import com.mindpulse.app.service.BlockOverlayActivity
import com.mindpulse.app.service.EngineDiagnostics
import com.mindpulse.app.service.EngineDiagnosticsBus
import com.mindpulse.app.service.FloatingOverlayManager
import com.mindpulse.app.service.PermissionStatusChecker
import com.mindpulse.app.service.PillHudData
import com.mindpulse.app.widget.WidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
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
    val focusScore: Int = 100,
    val watchTimeFormatted: String = "0s",
    val friends: List<FriendRival> = emptyList(),
    val primaryRival: FriendRival? = null,
    val diagnostics: EngineDiagnostics = EngineDiagnostics(),
    val accessibilityGranted: Boolean = false,
    val overlayGranted: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: MindPulseRepository,
    private val overlayManager: FloatingOverlayManager,
    diagnosticsBus: EngineDiagnosticsBus
) : ViewModel() {

    private data class SettingsDataBundle(
        val prefs: UserPreferences,
        val summary: DailySummary,
        val streak: Int,
        val friends: List<FriendRival>,
        val events: List<ScrollEvent>,
        val sessions: List<FocusSession>
    )

    private val dataBundleFlow = combine(
        repository.userPreferences,
        repository.todaySummary,
        repository.streakDays,
        repository.friends,
        combine(repository.todayEvents, repository.completedFocusSessions) { e, s -> e to s }
    ) { prefs, summary, streak, friends, eventsAndSessions ->
        SettingsDataBundle(
            prefs = prefs,
            summary = summary,
            streak = streak,
            friends = friends,
            events = eventsAndSessions.first,
            sessions = eventsAndSessions.second
        )
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        dataBundleFlow,
        diagnosticsBus.diagnostics
    ) { bundle, diag ->
        val todayKey = LocalDate.now().toString()
        val sessionsToday = bundle.sessions.count { it.dateKey == todayKey }
        val lateNightCount = bundle.events.count { it.hourOfDay >= 22 || it.hourOfDay < 6 }
        val focusScore = MetricsCalculator.computeFocusScore(
            todayCount = bundle.summary.totalCount,
            dailyLimit = bundle.prefs.dailyLimit,
            completedFocusSessionsToday = sessionsToday,
            lateNightCount = lateNightCount
        )
        val watchTime = MetricsCalculator.formatSecondsDuration(
            MetricsCalculator.estimateWatchTimeSeconds(bundle.summary.totalCount)
        )
        val perms = PermissionStatusChecker.inspect(context)
        val primary = bundle.friends.firstOrNull { it.isPrimaryRival } ?: bundle.friends.firstOrNull()

        SettingsUiState(
            preferences = bundle.prefs,
            todaySummary = bundle.summary,
            streakDays = bundle.streak,
            focusScore = focusScore,
            watchTimeFormatted = watchTime,
            friends = bundle.friends,
            primaryRival = primary,
            diagnostics = diag,
            accessibilityGranted = perms.accessibilityEnabled,
            overlayGranted = perms.overlayEnabled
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

    fun testFloatingPill(): Boolean {
        val perms = PermissionStatusChecker.inspect(context)
        if (!perms.overlayEnabled) return false
        val current = uiState.value
        val prefs = current.preferences
        overlayManager.showTestPill(
            data = PillHudData(
                todayCount = current.todaySummary.totalCount,
                dailyLimit = prefs.dailyLimit,
                neuroState = current.todaySummary.neuroState,
                displayName = prefs.displayName,
                userAvatarId = prefs.avatarId,
                inviteCode = prefs.inviteCode,
                friends = current.friends,
                platformLabel = "Preview Mode",
                todaySummary = current.todaySummary,
                streakDays = current.streakDays,
                focusScore = current.focusScore,
                tomorrowLocked = prefs.tomorrowLockDateKey == LocalDate.now().plusDays(1).toString(),
                freezeActive = System.currentTimeMillis() < prefs.freezeUntilMs
            ),
            durationMs = 12_000L
        )
        return true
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

    fun clearAllHistory() {
        viewModelScope.launch { repository.clearAllHistory() }
    }

    fun exportCsvReport(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val csv = repository.exportCsvReport()
            onReady(csv)
        }
    }

    fun isWidgetPinSupported(): Boolean = WidgetUpdater.isPinSupported(context)

    fun pinBrainStateWidget(): Boolean = WidgetUpdater.pinBrainStateWidget(context)

    fun pinScrollBattleWidget(): Boolean = WidgetUpdater.pinScrollBattleWidget(context)
}
