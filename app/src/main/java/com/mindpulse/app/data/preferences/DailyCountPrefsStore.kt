package com.mindpulse.app.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.SupportedPlatform
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Synchronous SharedPreferences-backed daily scroll counter keyed by yyyy-MM-dd.
 * Ensures AccessibilityService restarts on OEM skins (ColorOS/Realme UI) never
 * momentarily reset today's count to 0 before Room flows emit.
 */
@Singleton
class DailyCountPrefsStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun getTotalCount(dateKey: String = LocalDate.now().toString()): Int {
        return prefs.getInt(totalKey(dateKey), 0).coerceAtLeast(0)
    }

    @Synchronized
    fun getPlatformCount(platform: SupportedPlatform, dateKey: String = LocalDate.now().toString()): Int {
        return prefs.getInt(platformKey(dateKey, platform), 0).coerceAtLeast(0)
    }

    @Synchronized
    fun increment(platform: SupportedPlatform, delta: Int = 1, dateKey: String = LocalDate.now().toString()): Int {
        if (delta <= 0) return getTotalCount(dateKey)
        val newTotal = getTotalCount(dateKey) + delta
        val newPlatform = getPlatformCount(platform, dateKey) + delta
        prefs.edit()
            .putInt(totalKey(dateKey), newTotal)
            .putInt(platformKey(dateKey, platform), newPlatform)
            .apply()
        return newTotal
    }

    @Synchronized
    fun syncFromSummary(summary: DailySummary) {
        val currentTotal = getTotalCount(summary.dateKey)
        if (summary.totalCount == currentTotal &&
            summary.instagramCount == getPlatformCount(SupportedPlatform.INSTAGRAM, summary.dateKey) &&
            summary.youtubeCount == getPlatformCount(SupportedPlatform.YOUTUBE, summary.dateKey) &&
            summary.facebookCount == getPlatformCount(SupportedPlatform.FACEBOOK, summary.dateKey) &&
            summary.snapchatCount == getPlatformCount(SupportedPlatform.SNAPCHAT, summary.dateKey)
        ) {
            return
        }
        prefs.edit()
            .putInt(totalKey(summary.dateKey), summary.totalCount.coerceAtLeast(0))
            .putInt(platformKey(summary.dateKey, SupportedPlatform.INSTAGRAM), summary.instagramCount.coerceAtLeast(0))
            .putInt(platformKey(summary.dateKey, SupportedPlatform.YOUTUBE), summary.youtubeCount.coerceAtLeast(0))
            .putInt(platformKey(summary.dateKey, SupportedPlatform.FACEBOOK), summary.facebookCount.coerceAtLeast(0))
            .putInt(platformKey(summary.dateKey, SupportedPlatform.SNAPCHAT), summary.snapchatCount.coerceAtLeast(0))
            .apply()
    }

    @Synchronized
    fun resetDate(dateKey: String = LocalDate.now().toString()) {
        val editor = prefs.edit().putInt(totalKey(dateKey), 0)
        SupportedPlatform.entries.forEach { platform ->
            editor.putInt(platformKey(dateKey, platform), 0)
        }
        editor.apply()
    }

    @Synchronized
    fun clearAll() {
        prefs.edit().clear().apply()
    }

    private fun totalKey(dateKey: String): String = "count_$dateKey"

    private fun platformKey(dateKey: String, platform: SupportedPlatform): String =
        "count_${dateKey}_${platform.name}"

    companion object {
        private const val PREFS_NAME = "mindpulse_daily_counts"
    }
}
