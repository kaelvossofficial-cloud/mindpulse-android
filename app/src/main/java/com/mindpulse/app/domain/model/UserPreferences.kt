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

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val displayName: String = "Alex",
    val avatarId: AvatarId = AvatarId.PRISM,
    val dailyLimit: Int = 40,
    val hardStopEnabled: Boolean = true,
    val strictModeEnabled: Boolean = false,
    val speedBumpInterval: Int = 15,
    val floatingPillEnabled: Boolean = true,
    val themePreference: ThemePreference = ThemePreference.LIGHT,
    val freezeUntilMs: Long = 0L,
    val temporaryBypassUntilMs: Long = 0L,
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
