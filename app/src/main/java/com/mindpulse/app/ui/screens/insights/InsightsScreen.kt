package com.mindpulse.app.ui.screens.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mindpulse.app.domain.engine.MetricsCalculator
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.SupportedPlatform
import com.mindpulse.app.ui.components.MindPulseCard
import com.mindpulse.app.ui.components.StatusPill
import com.mindpulse.app.ui.theme.MindPulseTheme
import com.mindpulse.app.ui.theme.tabular
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun InsightsScreen(
    viewModel: InsightsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = MindPulseTheme.colors
    val days = state.sevenDayLogs
    var selectedIdx by remember(days.size) {
        mutableIntStateOf((days.size - 1).coerceAtLeast(0))
    }

    val selectedDay = days.getOrNull(selectedIdx)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Insights & Analytics",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.inkPrimary
        )

        // 7-Day Bar Chart Card
        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "7-DAY SCROLL TREND",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary
                    )
                    Text(
                        text = "${state.weeklyTotalReels} total reels",
                        style = MaterialTheme.typography.titleLarge.tabular(),
                        color = colors.inkPrimary
                    )
                }
                StatusPill(
                    text = "Goal: ${state.preferences.dailyLimit}/d",
                    accentColor = colors.cobalt,
                    containerColor = colors.cobaltSoft,
                    leadingDot = false
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (days.isNotEmpty()) {
                SevenDayBarChart(
                    days = days,
                    goalLimit = state.preferences.dailyLimit,
                    selectedIndex = selectedIdx,
                    onSelectDay = { selectedIdx = it }
                )
            }

            if (selectedDay != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.subtleSurface)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatShortDate(selectedDay.dateKey),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "${selectedDay.totalCount} / ${selectedDay.dailyLimit} reels (${selectedDay.neuroState.badgeLabel})",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        fontWeight = FontWeight.SemiBold,
                        color = colors.colorFor(selectedDay.neuroState)
                    )
                }
            }
        }

        // Time & Dopamine Reclaimed Card
        MindPulseCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = colors.freshSoft,
            borderColor = colors.fresh.copy(alpha = 0.25f)
        ) {
            Text(
                text = "TIME & DOPAMINE RECLAIMED",
                style = MaterialTheme.typography.labelSmall,
                color = colors.fresh
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = MetricsCalculator.formatMinutesDuration(state.minutesReclaimedWeek) + " saved this week",
                style = MaterialTheme.typography.headlineSmall.tabular(),
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "On pace for ${state.monthlyProjectedHours} hours reclaimed per month (~45 sec/reel avoided vs. 85/day baseline).",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
        }

        // Peak Doomscroll Hour Card
        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PEAK DOOMSCROLL HOUR",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = state.peakHourWindow,
                        style = MaterialTheme.typography.titleLarge.tabular(),
                        color = colors.inkPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Schedule a Sleep Guard window around this hour for automatic protection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
            }
        }

        // 7-Day Platform Breakdown
        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "7-DAY PLATFORM SHARE",
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))

            val total = state.weeklyTotalReels.coerceAtLeast(1)
            SupportedPlatform.entries.forEach { platform ->
                val count = days.sumOf { it.countFor(platform) }
                val fraction = (count.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(platform.accentColor)
                            )
                            Text(
                                text = platform.feedFeatureName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkPrimary
                            )
                        }
                        Text(
                            text = "$count reels",
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = colors.inkPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(colors.subtleSurface)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(platform.accentColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SevenDayBarChart(
    days: List<DailySummary>,
    goalLimit: Int,
    selectedIndex: Int,
    onSelectDay: (Int) -> Unit
) {
    val colors = MindPulseTheme.colors
    val maxVal = maxOf(
        goalLimit + 10,
        days.maxOfOrNull { it.totalCount } ?: 40,
        20
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(164.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val goalY = size.height * (1f - (goalLimit.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f))
                drawLine(
                    color = colors.cobalt.copy(alpha = 0.65f),
                    start = Offset(0f, goalY),
                    end = Offset(size.width, goalY),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                )

                val slotWidth = size.width / days.size.coerceAtLeast(1)
                val barWidth = (slotWidth * 0.52f).coerceAtMost(28.dp.toPx())

                days.forEachIndexed { idx, summary ->
                    val ratio = (summary.totalCount.toFloat() / maxVal.toFloat()).coerceIn(0.04f, 1f)
                    val barHeight = size.height * ratio
                    val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                    val top = size.height - barHeight
                    val barColor = colors.colorFor(summary.neuroState).copy(
                        alpha = if (idx == selectedIndex) 1f else 0.78f
                    )

                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            days.forEachIndexed { idx, summary ->
                val isSelected = idx == selectedIndex
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectDay(idx) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = shortWeekday(summary.dateKey),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) colors.cobalt else colors.inkSecondary
                    )
                    Text(
                        text = "${summary.totalCount}",
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = if (isSelected) colors.inkPrimary else colors.inkSecondary
                    )
                }
            }
        }
    }
}

private fun shortWeekday(dateKey: String): String {
    return runCatching {
        val date = LocalDate.parse(dateKey)
        if (date == LocalDate.now()) "Today"
        else date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US)
    }.getOrDefault(dateKey.takeLast(2))
}

private fun formatShortDate(dateKey: String): String {
    return runCatching {
        val date = LocalDate.parse(dateKey)
        if (date == LocalDate.now()) "Today"
        else "${date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US)}, ${date.month.getDisplayName(TextStyle.SHORT, Locale.US)} ${date.dayOfMonth}"
    }.getOrDefault(dateKey)
}
