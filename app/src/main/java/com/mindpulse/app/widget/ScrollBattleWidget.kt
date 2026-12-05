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
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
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

class ScrollBattleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ScrollBattleWidget()
}

class ScrollBattleWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetStateLoader.load(context)
        val mascotBitmap = NeuroCoreBitmapRenderer.render(snapshot.neuroState, sizePx = 132)

        val openBattlesIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_START_TAB, "battles")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        provideContent {
            ScrollBattleWidgetContent(
                snapshot = snapshot,
                mascotBitmap = mascotBitmap,
                openBattlesIntent = openBattlesIntent
            )
        }
    }
}

@Composable
private fun ScrollBattleWidgetContent(
    snapshot: WidgetStateSnapshot,
    mascotBitmap: android.graphics.Bitmap,
    openBattlesIntent: Intent
) {
    val accent = stateAccentColor(snapshot.neuroState)
    val inkPrimary = Color(0xFF111827)
    val inkMuted = Color(0xFF6B7280)
    val filledSegments = (snapshot.progressFraction * 10).toInt().coerceIn(0, 10)
    val battleLeadColor = if (snapshot.isWinningBattle) Color(0xFF10B981) else Color(0xFFEF4444)
    val battleLeadText = if (snapshot.isWinningBattle) "WINNING" else "TRAILING"

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(Color(0xFFFFFFFF))
            .cornerRadius(22.dp)
            .clickable(actionStartActivity(openBattlesIntent))
            .padding(14.dp)
    ) {
        Column(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(mascotBitmap),
                    contentDescription = snapshot.neuroState.title,
                    modifier = GlanceModifier.size(44.dp)
                )
                Spacer(modifier = GlanceModifier.width(10.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = "${snapshot.todayCount} / ${snapshot.dailyLimit} reels",
                        style = TextStyle(
                            color = ColorProvider(inkPrimary),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "${snapshot.neuroState.title} • \uD83D\uDD25 ${snapshot.streakDays}d streak",
                        style = TextStyle(
                            color = ColorProvider(accent),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
                Box(
                    modifier = GlanceModifier
                        .background(Color(0xFFF1F5F9))
                        .cornerRadius(12.dp)
                        .clickable(actionRunCallback<RefreshWidgetsAction>())
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "↻",
                        style = TextStyle(
                            color = ColorProvider(inkMuted),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(10.dp))

            // 10-segment Neo-Swiss progress bar
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 0 until 10) {
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .height(7.dp)
                            .cornerRadius(4.dp)
                            .background(if (i < filledSegments) accent else Color(0xFFE5E7EB))
                    ) {}
                    if (i < 9) Spacer(modifier = GlanceModifier.width(3.dp))
                }
            }

            Spacer(modifier = GlanceModifier.height(10.dp))

            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(Color(0xFFF8F9FA))
                    .cornerRadius(12.dp)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "You ${snapshot.todayCount} vs ${snapshot.rivalName} ${snapshot.rivalCount}",
                    style = TextStyle(
                        color = ColorProvider(inkPrimary),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(
                    text = battleLeadText,
                    style = TextStyle(
                        color = ColorProvider(battleLeadColor),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}
