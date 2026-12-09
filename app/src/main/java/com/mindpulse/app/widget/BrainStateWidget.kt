package com.mindpulse.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.mindpulse.app.MainActivity
import com.mindpulse.app.R
import com.mindpulse.app.domain.model.NeuroState
import com.mindpulse.app.ui.components.toDrawableRes

class BrainStateWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BrainStateWidget()
}

class RefreshWidgetsAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        WidgetUpdater.refreshAll(context)
    }
}

class BrainStateWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetStateLoader.load(context)

        val openDashboardIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_START_TAB, "dashboard")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        provideContent {
            BrainStateWidgetContent(
                snapshot = snapshot,
                openDashboardIntent = openDashboardIntent
            )
        }
    }
}

@Composable
private fun BrainStateWidgetContent(
    snapshot: WidgetStateSnapshot,
    openDashboardIntent: Intent
) {
    val accent = stateAccentColor(snapshot.neuroState)
    val inkPrimary = Color(0xFF111827)
    val inkMuted = Color(0xFF6B7280)
    val filledSegments = (snapshot.progressFraction * 8).toInt().coerceIn(0, 8)

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(Color(0xFFFFFFFF))
            .cornerRadius(24.dp)
            .clickable(actionStartActivity(openDashboardIntent))
            .padding(12.dp)
    ) {
        Column(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            // Top bar: Streak + Score + Refresh
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier
                        .background(Color(0xFFFFFBEB))
                        .cornerRadius(12.dp)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.badge_streak_flame),
                        contentDescription = null,
                        modifier = GlanceModifier.size(12.dp)
                    )
                    Spacer(modifier = GlanceModifier.width(3.dp))
                    Text(
                        text = "${snapshot.streakDays}d",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFFB45309)),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.width(4.dp))
                Box(
                    modifier = GlanceModifier
                        .background(Color(0xFFEFF6FF))
                        .cornerRadius(12.dp)
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${snapshot.focusScore}pt",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF2563EB)),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.defaultWeight())
                Box(
                    modifier = GlanceModifier
                        .background(Color(0xFFF1F5F9))
                        .cornerRadius(12.dp)
                        .clickable(actionRunCallback<RefreshWidgetsAction>())
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "↻",
                        style = TextStyle(
                            color = ColorProvider(inkMuted),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(6.dp))

            // Center: Frosted-Crystal NeuroCore + Tabular Count
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(snapshot.neuroState.toDrawableRes()),
                    contentDescription = snapshot.neuroState.title,
                    modifier = GlanceModifier.size(54.dp)
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
                Column {
                    Text(
                        text = "${snapshot.todayCount}/${snapshot.dailyLimit}",
                        style = TextStyle(
                            color = ColorProvider(inkPrimary),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = snapshot.neuroState.badgeLabel.uppercase(),
                        style = TextStyle(
                            color = ColorProvider(accent),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(6.dp))

            // Crystal companion avatar + watch time
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(snapshot.userAvatarId.toDrawableRes()),
                    contentDescription = snapshot.userAvatarId.displayName,
                    modifier = GlanceModifier.size(18.dp)
                )
                Spacer(modifier = GlanceModifier.width(5.dp))
                Text(
                    text = "${snapshot.userName} • ${snapshot.watchTimeFormatted}",
                    style = TextStyle(
                        color = ColorProvider(inkMuted),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }

            Spacer(modifier = GlanceModifier.height(6.dp))

            // 8-segment live progress strip
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 0 until 8) {
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .height(5.dp)
                            .cornerRadius(3.dp)
                            .background(if (i < filledSegments) accent else Color(0xFFE5E7EB))
                    ) {}
                    if (i < 7) Spacer(modifier = GlanceModifier.width(2.dp))
                }
            }
        }
    }
}

internal fun stateAccentColor(state: NeuroState): Color = when (state) {
    NeuroState.FRESH -> Color(0xFF10B981)
    NeuroState.STRAINED -> Color(0xFFF59E0B)
    NeuroState.CRACKING -> Color(0xFFF97316)
    NeuroState.FRIED -> Color(0xFFEF4444)
}
