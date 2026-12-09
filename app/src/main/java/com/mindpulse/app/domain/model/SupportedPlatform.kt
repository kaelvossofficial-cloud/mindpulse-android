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
    val tabKeyword: String,
    val accentColor: Color,
    val positiveTokens: Set<String>,
    val excludedTokens: Set<String>
) {
    INSTAGRAM(
        packageName = "com.instagram.android",
        displayName = "Instagram",
        shortName = "IG",
        feedFeatureName = "Instagram Reels",
        tabKeyword = "reels",
        accentColor = InstagramAccent,
        positiveTokens = setOf(
            "clips_viewer_view_pager",
            "clips_video_container",
            "clips_ufi_component",
            "reel_viewer_root",
            "clips_viewer_root",
            "clips_item_overlay",
            "clips_viewer",
            "clips_ufi",
            "clips_media",
            "clips_swipe",
            "clips_author",
            "clips_caption",
            "clips_audio",
            "clips_overlay",
            "clips_like",
            "clips_single_media",
            "clips_player"
        ),
        excludedTokens = setOf(
            "direct_inbox",
            "direct_thread",
            "row_thread_composer",
            "direct_message_composer",
            "search_edit_text",
            "story_viewer"
        )
    ),
    YOUTUBE(
        packageName = "com.google.android.youtube",
        displayName = "YouTube",
        shortName = "YT",
        feedFeatureName = "YouTube Shorts",
        tabKeyword = "shorts",
        accentColor = YouTubeAccent,
        positiveTokens = setOf(
            "reel_recycler",
            "reel_watch_player",
            "shorts_player",
            "reel_player_page_container",
            "reel_watch",
            "reel_player_overlay",
            "reel_player_view",
            "reel_progress_bar",
            "reel_dyn_like",
            "reel_dyn_comment",
            "reel_dyn_share",
            "reel_dyn_remix",
            "reel_channel_bar",
            "reel_item_container",
            "reel_metapanel",
            "reel_vod_timestamps",
            "shorts_video_player",
            "shorts_container",
            "shorts_feed"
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
        tabKeyword = "reels",
        accentColor = FacebookAccent,
        positiveTokens = setOf(
            "reels_viewer",
            "fb_shorts_viewer",
            "fb_shorts_player",
            "fb_shorts_video",
            "fb_shorts",
            "reels_player",
            "reels_ufi",
            "reels_overlay",
            "short_form_video_viewer",
            "inspiration_reels",
            "video_reels"
        ),
        excludedTokens = setOf(
            "messenger_inbox",
            "search_box",
            "story_viewer"
        )
    ),
    SNAPCHAT(
        packageName = "com.snapchat.android",
        displayName = "Snapchat",
        shortName = "Snap",
        feedFeatureName = "Snapchat Spotlight",
        tabKeyword = "spotlight",
        accentColor = SnapchatAccent,
        positiveTokens = setOf(
            "spotlight_player",
            "spotlight_feed",
            "spotlight_action_bar",
            "discover_feed_spotlight",
            "spotlight_opera"
        ),
        excludedTokens = setOf(
            "chat_input_text_field",
            "snap_map",
            "camera_capture_button",
            "search_bar"
        )
    );

    companion object {
        fun fromPackageName(pkg: String?): SupportedPlatform? = when (pkg) {
            "com.instagram.lite" -> INSTAGRAM
            "com.facebook.lite" -> FACEBOOK
            else -> entries.firstOrNull { it.packageName == pkg }
        }
    }
}
