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
import com.mindpulse.app.domain.model.NeuroState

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
        val mascotBitmap = NeuroCoreBitmapRenderer.render(snapshot.neuroState, sizePx = 156)

        val openDashboardIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_START_TAB, "dashboard")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        provideContent {
            BrainStateWidgetContent(
                snapshot = snapshot,
                mascotBitmap = mascotBitmap,
                openDashboardIntent = openDashboardIntent
            )
        }
    }
}

@Composable
private fun BrainStateWidgetContent(
    snapshot: WidgetStateSnapshot,
    mascotBitmap: android.graphics.Bitmap,
    openDashboardIntent: Intent
) {
    val accent = stateAccentColor(snapshot.neuroState)
    val inkPrimary = Color(0xFF111827)
    val inkMuted = Color(0xFF6B7280)

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(Color(0xFFF8F9FA))
            .cornerRadius(22.dp)
            .clickable(actionStartActivity(openDashboardIntent))
            .padding(12.dp)
    ) {
        Column(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = GlanceModifier
                        .background(Color(0xFFFFFBEB))
                        .cornerRadius(12.dp)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "\uD83D\uDD25 ${snapshot.streakDays}d",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFFB45309)),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.defaultWeight())
                Box(
                    modifier = GlanceModifier
                        .background(Color(0xFFFFFFFF))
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

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(mascotBitmap),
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
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(6.dp))

            Text(
                text = "MINDPULSE • REELS TODAY",
                style = TextStyle(
                    color = ColorProvider(inkMuted),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
            )
        }
    }
}

internal fun stateAccentColor(state: NeuroState): Color = when (state) {
    NeuroState.FRESH -> Color(0xFF10B981)
    NeuroState.STRAINED -> Color(0xFFF59E0B)
    NeuroState.CRACKING -> Color(0xFFF97316)
    NeuroState.FRIED -> Color(0xFFEF4444)
}
