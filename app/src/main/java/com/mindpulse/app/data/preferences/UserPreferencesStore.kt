package com.mindpulse.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mindpulse.app.domain.model.AvatarId
import com.mindpulse.app.domain.model.DetectionSensitivity
import com.mindpulse.app.domain.model.SupportedPlatform
import com.mindpulse.app.domain.model.ThemePreference
import com.mindpulse.app.domain.model.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlin.math.abs

private val Context.mindPulseDataStore: DataStore<Preferences> by preferencesDataStore(name = "mindpulse_prefs")

@Singleton
class UserPreferencesStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val AVATAR_ID = stringPreferencesKey("avatar_id")
        val DAILY_LIMIT = intPreferencesKey("daily_limit")
        val HARD_STOP_ENABLED = booleanPreferencesKey("hard_stop_enabled")
        val STRICT_MODE_ENABLED = booleanPreferencesKey("strict_mode_enabled")
        val SPEED_BUMP_INTERVAL = intPreferencesKey("speed_bump_interval")
        val FLOATING_PILL_ENABLED = booleanPreferencesKey("floating_pill_enabled")
        val PILL_HIDDEN_UNTIL_MS = longPreferencesKey("pill_hidden_until_ms")
        val PILL_REMINDERS_ENABLED = booleanPreferencesKey("pill_reminders_enabled")
        val TOMORROW_LOCK_DATE_KEY = stringPreferencesKey("tomorrow_lock_date_key")
        val URGE_RESETS_COMPLETED = intPreferencesKey("urge_resets_completed")
        val THEME_PREFERENCE = stringPreferencesKey("theme_preference")
        val FREEZE_UNTIL_MS = longPreferencesKey("freeze_until_ms")
        val TEMPORARY_BYPASS_UNTIL_MS = longPreferencesKey("temporary_bypass_until_ms")
        val ACTIVE_FOCUS_UNTIL_MS = longPreferencesKey("active_focus_until_ms")
        val ACTIVE_FOCUS_DURATION_MINS = intPreferencesKey("active_focus_duration_mins")
        val DETECTION_SENSITIVITY = stringPreferencesKey("detection_sensitivity")
        val COUNT_FIRST_REEL_ON_OPEN = booleanPreferencesKey("count_first_reel_on_open")
        val INVITE_CODE = stringPreferencesKey("invite_code")

        val TRACK_INSTAGRAM = booleanPreferencesKey("track_instagram")
        val BLOCK_INSTAGRAM = booleanPreferencesKey("block_instagram")
        val TRACK_YOUTUBE = booleanPreferencesKey("track_youtube")
        val BLOCK_YOUTUBE = booleanPreferencesKey("block_youtube")
        val TRACK_FACEBOOK = booleanPreferencesKey("track_facebook")
        val BLOCK_FACEBOOK = booleanPreferencesKey("block_facebook")
        val TRACK_SNAPCHAT = booleanPreferencesKey("track_snapchat")
        val BLOCK_SNAPCHAT = booleanPreferencesKey("block_snapchat")
    }

    val preferencesFlow: Flow<UserPreferences> = context.mindPulseDataStore.data.map { prefs ->
        mapPreferences(prefs)
    }

    suspend fun getSnapshot(): UserPreferences {
        val prefs = context.mindPulseDataStore.data.first()
        return mapPreferences(prefs)
    }

    suspend fun ensureInviteCodeInitialized() {
        context.mindPulseDataStore.edit { prefs ->
            if (prefs[Keys.INVITE_CODE].isNullOrBlank()) {
                val codeDigits = (1000 + abs(System.currentTimeMillis().toInt() % 9000))
                prefs[Keys.INVITE_CODE] = "MIND-$codeDigits"
            }
        }
    }

    suspend fun completeOnboarding(displayName: String, avatarId: AvatarId, dailyLimit: Int) {
        context.mindPulseDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_NAME] = displayName.trim().ifBlank { "Alex" }
            prefs[Keys.AVATAR_ID] = avatarId.name
            prefs[Keys.DAILY_LIMIT] = dailyLimit.coerceIn(10, 150)
            prefs[Keys.ONBOARDING_COMPLETED] = true
        }
    }

    suspend fun updateProfile(displayName: String, avatarId: AvatarId) {
        context.mindPulseDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_NAME] = displayName.trim().ifBlank { "Alex" }
            prefs[Keys.AVATAR_ID] = avatarId.name
        }
    }

    suspend fun setDailyLimit(limit: Int) {
        context.mindPulseDataStore.edit { prefs ->
            prefs[Keys.DAILY_LIMIT] = limit.coerceIn(10, 150)
        }
    }

    suspend fun setHardStopEnabled(enabled: Boolean) {
        context.mindPulseDataStore.edit { prefs ->
            prefs[Keys.HARD_STOP_ENABLED] = enabled
        }
    }

    suspend fun setStrictModeEnabled(enabled: Boolean) {
        context.mindPulseDataStore.edit { prefs ->
            prefs[Keys.STRICT_MODE_ENABLED] = enabled
        }
    }

    suspend fun setSpeedBumpInterval(interval: Int) {
        context.mindPulseDataStore.edit { prefs ->
            prefs[Keys.SPEED_BUMP_INTERVAL] = interval
        }
    }

    suspend fun setFloatingPillEnabled(enabled: Boolean) {
        context.mindPulseDataStore.edit { prefs ->
            prefs[Keys.FLOATING_PILL_ENABLED] = enabled
            if (enabled) {
                prefs[Keys.PILL_HIDDEN_UNTIL_MS] = 0L
            }
        }
    }

    suspend fun setPillHiddenUntilMs(timestampMs: Long) {
        context.mindPulseDataStore.edit { prefs ->
            prefs[Keys.PILL_HIDDEN_UNTIL_MS] = timestampMs
        }
    }

    suspend fun setPillRemindersEnabled(enabled: Boolean) {
        context.mindPulseDataStore.edit { prefs ->
            prefs[Keys.PILL_REMINDERS_ENABLED] = enabled
        }
    }

    suspend fun setTomorrowLockDateKey(dateKey: String) {
        context.mindPulseDataStore.edit { prefs ->
            prefs[Keys.TOMORROW_LOCK_DATE_KEY] = dateKey
        }
    }

    suspend fun incrementUrgeResetsCompleted() {
        context.mindPulseDataStore.edit { prefs ->
            val current = prefs[Keys.URGE_RESETS_COMPLETED] ?: 0
            prefs[Keys.URGE_RESETS_COMPLETED] = current + 1
        }
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.mindPulseDataStore.edit { prefs ->
            prefs[Keys.THEME_PREFERENCE] = theme.name
        }
    }

    suspend fun setFreezeUntilMs(timestampMs: Long) {
        context.mindPulseDataStore.edit { prefs ->
            prefs[Keys.FREEZE_UNTIL_MS] = timestampMs
        }
    }

    suspend fun setTemporaryBypassUntilMs(timestampMs: Long) {
        context.mindPulseDataStore.edit { prefs ->
            prefs[Keys.TEMPORARY_BYPASS_UNTIL_MS] = timestampMs
        }
    }

    suspend fun setActiveFocusSession(untilMs: Long, durationMinutes: Int) {
        context.mindPulseDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_FOCUS_UNTIL_MS] = untilMs
            prefs[Keys.ACTIVE_FOCUS_DURATION_MINS] = durationMinutes
        }
    }

    suspend fun setDetectionSensitivity(sensitivity: DetectionSensitivity) {
        context.mindPulseDataStore.edit { prefs ->
            prefs[Keys.DETECTION_SENSITIVITY] = sensitivity.name
        }
    }

    suspend fun setCountFirstReelOnOpen(enabled: Boolean) {
        context.mindPulseDataStore.edit { prefs ->
            prefs[Keys.COUNT_FIRST_REEL_ON_OPEN] = enabled
        }
    }

    suspend fun setPlatformTracking(platform: SupportedPlatform, enabled: Boolean) {
        context.mindPulseDataStore.edit { prefs ->
            val key = when (platform) {
                SupportedPlatform.INSTAGRAM -> Keys.TRACK_INSTAGRAM
                SupportedPlatform.YOUTUBE -> Keys.TRACK_YOUTUBE
                SupportedPlatform.FACEBOOK -> Keys.TRACK_FACEBOOK
                SupportedPlatform.SNAPCHAT -> Keys.TRACK_SNAPCHAT
            }
            prefs[key] = enabled
        }
    }

    suspend fun setPlatformBlocking(platform: SupportedPlatform, enabled: Boolean) {
        context.mindPulseDataStore.edit { prefs ->
            val key = when (platform) {
                SupportedPlatform.INSTAGRAM -> Keys.BLOCK_INSTAGRAM
                SupportedPlatform.YOUTUBE -> Keys.BLOCK_YOUTUBE
                SupportedPlatform.FACEBOOK -> Keys.BLOCK_FACEBOOK
                SupportedPlatform.SNAPCHAT -> Keys.BLOCK_SNAPCHAT
            }
            prefs[key] = enabled
        }
    }

    private fun mapPreferences(prefs: Preferences): UserPreferences = UserPreferences(
        onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
        displayName = prefs[Keys.DISPLAY_NAME] ?: "Alex",
        avatarId = AvatarId.fromName(prefs[Keys.AVATAR_ID]),
        dailyLimit = prefs[Keys.DAILY_LIMIT] ?: 40,
        hardStopEnabled = prefs[Keys.HARD_STOP_ENABLED] ?: true,
        strictModeEnabled = prefs[Keys.STRICT_MODE_ENABLED] ?: false,
        speedBumpInterval = prefs[Keys.SPEED_BUMP_INTERVAL] ?: 15,
        floatingPillEnabled = prefs[Keys.FLOATING_PILL_ENABLED] ?: true,
        pillHiddenUntilMs = prefs[Keys.PILL_HIDDEN_UNTIL_MS] ?: 0L,
        pillRemindersEnabled = prefs[Keys.PILL_REMINDERS_ENABLED] ?: true,
        tomorrowLockDateKey = prefs[Keys.TOMORROW_LOCK_DATE_KEY] ?: "",
        urgeResetsCompleted = prefs[Keys.URGE_RESETS_COMPLETED] ?: 0,
        themePreference = ThemePreference.fromName(prefs[Keys.THEME_PREFERENCE]),
        freezeUntilMs = prefs[Keys.FREEZE_UNTIL_MS] ?: 0L,
        temporaryBypassUntilMs = prefs[Keys.TEMPORARY_BYPASS_UNTIL_MS] ?: 0L,
        activeFocusUntilMs = prefs[Keys.ACTIVE_FOCUS_UNTIL_MS] ?: 0L,
        activeFocusDurationMinutes = prefs[Keys.ACTIVE_FOCUS_DURATION_MINS] ?: 0,
        detectionSensitivity = DetectionSensitivity.fromName(prefs[Keys.DETECTION_SENSITIVITY]),
        countFirstReelOnOpen = prefs[Keys.COUNT_FIRST_REEL_ON_OPEN] ?: true,
        inviteCode = prefs[Keys.INVITE_CODE] ?: "MIND-8492",
        trackInstagram = prefs[Keys.TRACK_INSTAGRAM] ?: true,
        blockInstagram = prefs[Keys.BLOCK_INSTAGRAM] ?: true,
        trackYoutube = prefs[Keys.TRACK_YOUTUBE] ?: true,
        blockYoutube = prefs[Keys.BLOCK_YOUTUBE] ?: true,
        trackFacebook = prefs[Keys.TRACK_FACEBOOK] ?: true,
        blockFacebook = prefs[Keys.BLOCK_FACEBOOK] ?: true,
        trackSnapchat = prefs[Keys.TRACK_SNAPCHAT] ?: true,
        blockSnapchat = prefs[Keys.BLOCK_SNAPCHAT] ?: true
    )
}
