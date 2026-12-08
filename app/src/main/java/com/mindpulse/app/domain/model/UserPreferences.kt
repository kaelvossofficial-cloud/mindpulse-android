package com.mindpulse.app.domain.model

enum class ThemePreference(val label: String) {
    LIGHT("Neo-Swiss Light"),
    DARK("Dark Slate"),
    SYSTEM("System Default");

    companion object {
        fun fromName(name: String?): ThemePreference =
            entries.firstOrNull { it.name == name } ?: LIGHT
    }
}

enum class DetectionSensitivity(
    val label: String,
    val description: String,
    val debounceMs: Long
) {
    STRICT(
        label = "Fast (450ms)",
        description = "Captures rapid consecutive swipes",
        debounceMs = 450L
    ),
    BALANCED(
        label = "Balanced (750ms)",
        description = "Reliable default for Reels & Shorts",
        debounceMs = 750L
    ),
    RELAXED(
        label = "Relaxed (1200ms)",
        description = "Filters fast flicks and previews",
        debounceMs = 1200L
    );

    companion object {
        fun fromName(name: String?): DetectionSensitivity =
            entries.firstOrNull { it.name == name } ?: BALANCED
    }
}

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val displayName: String = "Alex",
    val avatarId: AvatarId = AvatarId.MOCHI,
    val dailyLimit: Int = 40,
    val hardStopEnabled: Boolean = true,
    val strictModeEnabled: Boolean = false,
    val speedBumpInterval: Int = 15,
    val floatingPillEnabled: Boolean = true,
    val pillHiddenUntilMs: Long = 0L,
    val pillRemindersEnabled: Boolean = true,
    val tomorrowLockDateKey: String = "",
    val urgeResetsCompleted: Int = 0,
    val themePreference: ThemePreference = ThemePreference.LIGHT,
    val freezeUntilMs: Long = 0L,
    val temporaryBypassUntilMs: Long = 0L,
    val activeFocusUntilMs: Long = 0L,
    val activeFocusDurationMinutes: Int = 0,
    val detectionSensitivity: DetectionSensitivity = DetectionSensitivity.BALANCED,
    val countFirstReelOnOpen: Boolean = true,
    val inviteCode: String = "MIND-8492",
    val trackInstagram: Boolean = true,
    val blockInstagram: Boolean = true,
    val trackYoutube: Boolean = true,
    val blockYoutube: Boolean = true,
    val trackFacebook: Boolean = true,
    val blockFacebook: Boolean = true,
    val trackSnapchat: Boolean = true,
    val blockSnapchat: Boolean = true
) {
    fun isPillVisibleAt(nowMs: Long): Boolean = floatingPillEnabled && nowMs >= pillHiddenUntilMs

    fun isDateLocked(dateKey: String): Boolean =
        tomorrowLockDateKey.isNotBlank() && tomorrowLockDateKey == dateKey

    fun isTrackingEnabled(platform: SupportedPlatform): Boolean = when (platform) {
        SupportedPlatform.INSTAGRAM -> trackInstagram
        SupportedPlatform.YOUTUBE -> trackYoutube
        SupportedPlatform.FACEBOOK -> trackFacebook
        SupportedPlatform.SNAPCHAT -> trackSnapchat
    }

    fun isBlockingEnabled(platform: SupportedPlatform): Boolean = when (platform) {
        SupportedPlatform.INSTAGRAM -> blockInstagram
        SupportedPlatform.YOUTUBE -> blockYoutube
        SupportedPlatform.FACEBOOK -> blockFacebook
        SupportedPlatform.SNAPCHAT -> blockSnapchat
    }
}
