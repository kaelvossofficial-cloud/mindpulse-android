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
            "clips_video",
            "clips_ufi",
            "clips_media",
            "clips_swipe",
            "clips_author",
            "clips_caption",
            "clips_audio",
            "clips_overlay",
            "clips_like",
            "clips_tab",
            "reel_viewer",
            "reels_tray",
            "reels"
        ),
        excludedTokens = setOf(
            "direct_inbox",
            "direct_thread",
            "row_thread_composer",
            "direct_message_composer",
            "search_edit_text",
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
            "reel_player_overlay",
            "reel_progress_bar",
            "reel_dyn_like",
            "reel_dyn_comment",
            "reel_dyn_share",
            "reel_channel_bar",
            "reel_item_container",
            "shorts_player",
            "shorts_pivot",
            "shorts_video",
            "shorts"
        ),
        excludedTokens = setOf(
            "search_edit_text",
            "watch_while_time_bar",
            "live_chat_text_message"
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
            "short_form_video",
            "reels_player",
            "reels_ufi",
            "reels_overlay"
        ),
        excludedTokens = setOf(
            "messenger_inbox",
            "search_box",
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
            "spotlight_feed",
            "spotlight_action_bar"
        ),
        excludedTokens = setOf(
            "chat_input_text_field",
            "snap_map",
            "camera_capture_button",
            "search_bar"
        )
    );

    companion object {
        fun fromPackageName(pkg: String?): SupportedPlatform? =
            entries.firstOrNull { it.packageName == pkg }
    }
}
