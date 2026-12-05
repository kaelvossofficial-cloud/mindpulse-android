package com.mindpulse.app.domain.model

import androidx.compose.ui.graphics.Color
import com.mindpulse.app.ui.theme.FacebookAccent
import com.mindpulse.app.ui.theme.InstagramAccent
import com.mindpulse.app.ui.theme.SnapchatAccent
import com.mindpulse.app.ui.theme.YouTubeAccent

enum class SupportedPlatform(
    val packageName: String,
    val displayName: String,
    val shortName: String,
    val feedFeatureName: String,
    val accentColor: Color,
    val positiveTokens: Set<String>,
    val excludedTokens: Set<String>
) {
    INSTAGRAM(
        packageName = "com.instagram.android",
        displayName = "Instagram",
        shortName = "IG",
        feedFeatureName = "Instagram Reels",
        accentColor = InstagramAccent,
        positiveTokens = setOf(
            "clips_viewer",
            "clips_video_container",
            "clips_ufi",
            "reel_viewer",
            "reels_tray",
            "clips_media",
            "clips_swipe",
            "reels"
        ),
        excludedTokens = setOf(
            "direct_inbox",
            "direct_thread",
            "row_thread_composer",
            "search_edit_text",
            "profile_tab",
            "story_viewer",
            "comment_composer"
        )
    ),
    YOUTUBE(
        packageName = "com.google.android.youtube",
        displayName = "YouTube",
        shortName = "YT",
        feedFeatureName = "YouTube Shorts",
        accentColor = YouTubeAccent,
        positiveTokens = setOf(
            "reel_watch",
            "reel_recycler",
            "reel_player_page_container",
            "shorts_player",
            "reel_player_overlay",
            "shorts_pivot",
            "shorts"
        ),
        excludedTokens = setOf(
            "search_edit_text",
            "watch_while_time_bar",
            "comments_entry_point",
            "library_tab",
            "chat_message",
            "subscriptions_tab"
        )
    ),
    FACEBOOK(
        packageName = "com.facebook.katana",
        displayName = "Facebook",
        shortName = "FB",
        feedFeatureName = "Facebook Reels",
        accentColor = FacebookAccent,
        positiveTokens = setOf(
            "reels_viewer",
            "fb_shorts",
            "reels_feed",
            "video_home_reels",
            "short_form_video"
        ),
        excludedTokens = setOf(
            "messenger",
            "composer",
            "search_box",
            "notifications_tab",
            "comment_input"
        )
    ),
    SNAPCHAT(
        packageName = "com.snapchat.android",
        displayName = "Snapchat",
        shortName = "Snap",
        feedFeatureName = "Snapchat Spotlight",
        accentColor = SnapchatAccent,
        positiveTokens = setOf(
            "spotlight",
            "opera_page_view",
            "discover_feed_spotlight",
            "spotlight_player",
            "spotlight_feed"
        ),
        excludedTokens = setOf(
            "chat_input",
            "friends_feed",
            "snap_map",
            "camera_preview",
            "search_bar"
        )
    );

    companion object {
        fun fromPackageName(pkg: String?): SupportedPlatform? =
            entries.firstOrNull { it.packageName == pkg }
    }
}
