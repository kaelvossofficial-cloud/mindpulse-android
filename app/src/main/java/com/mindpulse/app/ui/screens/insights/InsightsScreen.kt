package com.mindpulse.app.ui.screens.insights

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mindpulse.app.domain.engine.HourlyBucket
import com.mindpulse.app.domain.engine.MetricsCalculator
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.NeuroState
import com.mindpulse.app.domain.model.SupportedPlatform
import com.mindpulse.app.service.ReceiptShareHelper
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
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Insights & Reports",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.inkPrimary
            )
            OutlinedButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    ReceiptShareHelper.shareReceiptPng(context, state.todaySummary)
                },
                modifier = Modifier.height(42.dp),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share Bill", style = MaterialTheme.typography.labelMedium)
            }
        }

        // 4-Tab Segmented Timeframe Selector: Today | 7D | 28D | So Far
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = colors.card,
            border = BorderStroke(1.dp, colors.border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AnalyticsRange.entries.forEach { range ->
                    val selected = state.selectedRange == range
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) colors.cobalt else colors.card)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.selectRange(range)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = range.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) colors.card else colors.inkSecondary
                        )
                    }
                }
            }
        }

        // Top Summary Metrics Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SummaryTile(
                label = "TOTAL REELS",
                value = "${state.totalReels}",
                modifier = Modifier.weight(1f)
            )
            SummaryTile(
                label = "EST. TIME",
                value = state.watchTimeFormatted,
                modifier = Modifier.weight(1f)
            )
            SummaryTile(
                label = if (state.selectedRange == AnalyticsRange.TODAY) "CAP LEFT" else "AVG / DAY",
                value = if (state.selectedRange == AnalyticsRange.TODAY) {
                    "${state.todaySummary.remainingReels}"
                } else {
                    "${state.averagePerActiveDay}"
                },
                modifier = Modifier.weight(1f)
            )
        }

        // Range-Adaptive Real Working Graphs
        AnimatedContent(
            targetState = state.selectedRange,
            label = "insightsRangeContent"
        ) { range ->
            when (range) {
                AnalyticsRange.TODAY -> TodayHourlyGraphSection(state)
                AnalyticsRange.WEEKLY -> SevenDayGraphSection(state)
                AnalyticsRange.MONTH_28 -> TwentyEightDaySection(state)
                AnalyticsRange.ALL_TIME -> SoFarLifetimeSection(state)
            }
        }

        // Real Hourly Activity Report Card (applies to selected range)
        HourlyReportCard(state)

        // Platform Breakdown Card for selected range
        PlatformBreakdownCard(
            platformCounts = state.platformCounts,
            totalReels = state.totalReels
        )
    }
}

@Composable
private fun SummaryTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = MindPulseTheme.colors
    MindPulseCard(
        modifier = modifier,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkSecondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.tabular(),
            fontWeight = FontWeight.Bold,
            color = colors.inkPrimary
        )
    }
}

@Composable
private fun TodayHourlyGraphSection(state: InsightsUiState) {
    val colors = MindPulseTheme.colors
    var selectedHour by remember { mutableIntStateOf(state.currentHourOfDay.coerceIn(0, 23)) }
    val buckets = state.hourlyBuckets
    val maxHourCount = (buckets.maxOfOrNull { it.total } ?: 0).coerceAtLeast(4)
    val selectedBucket = buckets.getOrNull(selectedHour)

    MindPulseCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "TODAY • HOURLY TIMELINE",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkSecondary
                )
                Text(
                    text = "${state.todaySummary.totalCount} / ${state.dailyLimit} reels today",
                    style = MaterialTheme.typography.titleLarge.tabular(),
                    color = colors.inkPrimary
                )
            }
            StatusPill(
                text = state.todaySummary.neuroState.badgeLabel,
                accentColor = colors.colorFor(state.todaySummary.neuroState),
                containerColor = colors.softColorFor(state.todaySummary.neuroState)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 24-Hour Interactive Bar Chart
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val slotW = size.width / 24f
                val barW = (slotW * 0.62f).coerceAtLeast(3.dp.toPx())
                buckets.forEachIndexed { idx, bucket ->
                    val ratio = if (bucket.total == 0) 0.03f else (bucket.total.toFloat() / maxHourCount.toFloat()).coerceIn(0.08f, 1f)
                    val barH = size.height * ratio
                    val left = idx * slotW + (slotW - barW) / 2f
                    val top = size.height - barH
                    val color = when {
                        bucket.total == 0 -> colors.subtleSurface
                        idx == selectedHour -> colors.cobalt
                        idx == state.currentHourOfDay -> colors.fresh
                        else -> colors.cobalt.copy(alpha = 0.60f)
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(left, top),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Tappable 24-slot selector row with key axis labels
        Row(modifier = Modifier.fillMaxWidth()) {
            buckets.forEachIndexed { idx, _ ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(26.dp)
                        .clickable { selectedHour = idx },
                    contentAlignment = Alignment.Center
                ) {
                    if (idx % 6 == 0 || idx == 23) {
                        Text(
                            text = MetricsCalculator.formatShortHour(idx),
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = if (idx == selectedHour) colors.cobalt else colors.inkSecondary
                        )
                    }
                }
            }
        }

        if (selectedBucket != null) {
            Spacer(modifier = Modifier.height(10.dp))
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
                    text = MetricsCalculator.formatHour(selectedBucket.hour),
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = colors.inkPrimary
                )
                Text(
                    text = if (selectedBucket.total == 0) {
                        "0 reels"
                    } else {
                        "${selectedBucket.total} reels (IG ${selectedBucket.instagram} · YT ${selectedBucket.youtube})"
                    },
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = colors.inkSecondary
                )
            }
        }
    }
}

@Composable
private fun SevenDayGraphSection(state: InsightsUiState) {
    val colors = MindPulseTheme.colors
    val days = state.sevenDayLogs
    var selectedIdx by remember(days.size) {
        mutableIntStateOf((days.size - 1).coerceAtLeast(0))
    }
    val selectedDay = days.getOrNull(selectedIdx)
    val maxVal = maxOf(state.dailyLimit + 10, days.maxOfOrNull { it.totalCount } ?: 20, 20)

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
                    text = "${state.daysUnderLimit} / 7 days under cap",
                    style = MaterialTheme.typography.titleLarge.tabular(),
                    color = colors.inkPrimary
                )
            }
            StatusPill(
                text = "Goal ${state.dailyLimit}/d",
                accentColor = colors.cobalt,
                containerColor = colors.cobaltSoft,
                leadingDot = false
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(164.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val goalY = size.height * (1f - (state.dailyLimit.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f))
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
                    val ratio = if (summary.totalCount == 0) 0.03f else (summary.totalCount.toFloat() / maxVal.toFloat()).coerceIn(0.06f, 1f)
                    val barHeight = size.height * ratio
                    val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                    val top = size.height - barHeight
                    val barColor = if (summary.totalCount == 0) {
                        colors.subtleSurface
                    } else {
                        colors.colorFor(summary.neuroState).copy(alpha = if (idx == selectedIdx) 1f else 0.78f)
                    }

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
                val isSelected = idx == selectedIdx
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { selectedIdx = idx }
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

        if (selectedDay != null) {
            Spacer(modifier = Modifier.height(10.dp))
            DayInspectorStrip(summary = selectedDay)
        }
    }
}

@Composable
private fun TwentyEightDaySection(state: InsightsUiState) {
    val colors = MindPulseTheme.colors
    val days = state.twentyEightDayLogs
    var selectedIdx by remember(days.size) {
        mutableIntStateOf((days.size - 1).coerceAtLeast(0))
    }
    val selectedDay = days.getOrNull(selectedIdx)
    val maxVal = maxOf(state.dailyLimit + 10, days.maxOfOrNull { it.totalCount } ?: 20, 20)

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // 28-Day Bar Chart
        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "28-DAY TREND",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary
                    )
                    Text(
                        text = "${state.daysUnderLimit} / 28 days under cap",
                        style = MaterialTheme.typography.titleLarge.tabular(),
                        color = colors.inkPrimary
                    )
                }
                StatusPill(
                    text = "Goal ${state.dailyLimit}/d",
                    accentColor = colors.cobalt,
                    containerColor = colors.cobaltSoft,
                    leadingDot = false
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val goalY = size.height * (1f - (state.dailyLimit.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f))
                    drawLine(
                        color = colors.cobalt.copy(alpha = 0.6f),
                        start = Offset(0f, goalY),
                        end = Offset(size.width, goalY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                    val slotW = size.width / days.size.coerceAtLeast(1)
                    val barW = (slotW * 0.62f).coerceAtLeast(3.dp.toPx())
                    days.forEachIndexed { idx, summary ->
                        val ratio = if (summary.totalCount == 0) 0.03f else (summary.totalCount.toFloat() / maxVal.toFloat()).coerceIn(0.06f, 1f)
                        val barH = size.height * ratio
                        val left = idx * slotW + (slotW - barW) / 2f
                        val top = size.height - barH
                        val barColor = if (summary.totalCount == 0) {
                            colors.subtleSurface
                        } else {
                            colors.colorFor(summary.neuroState).copy(alpha = if (idx == selectedIdx) 1f else 0.78f)
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, top),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                    }
                }
            }
        }

        // 28-Day Consistency Heatmap Calendar (4 rows x 7 cols)
        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "28-DAY CONSISTENCY HEATMAP",
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Tap any day tile to inspect exact count & platform split.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                days.chunked(7).forEachIndexed { rowIdx, week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        week.forEachIndexed { colIdx, summary ->
                            val absoluteIdx = rowIdx * 7 + colIdx
                            val isSelected = absoluteIdx == selectedIdx
                            val tileColor = if (summary.totalCount == 0) {
                                colors.subtleSurface
                            } else {
                                colors.colorFor(summary.neuroState)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(tileColor.copy(alpha = if (summary.totalCount == 0) 1f else 0.85f))
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) colors.inkPrimary else colors.border,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { selectedIdx = absoluteIdx },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = summary.dateKey.takeLast(2),
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = if (summary.totalCount == 0) colors.inkSecondary else colors.card
                                )
                            }
                        }
                    }
                }
            }

            if (selectedDay != null) {
                Spacer(modifier = Modifier.height(12.dp))
                DayInspectorStrip(summary = selectedDay)
            }
        }
    }
}

@Composable
private fun SoFarLifetimeSection(state: InsightsUiState) {
    val colors = MindPulseTheme.colors
    val allLogs = state.allTimeLogs
    val recentLogs = allLogs.takeLast(30)
    val maxVal = maxOf(state.dailyLimit + 10, recentLogs.maxOfOrNull { it.totalCount } ?: 20, 20)

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "ALL-TIME TREND (${allLogs.size} DAYS LOGGED)",
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${state.totalReels} reels tracked so far",
                style = MaterialTheme.typography.titleLarge.tabular(),
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(16.dp))

            if (recentLogs.isEmpty() || state.totalReels == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.subtleSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Your all-time graph populates as you scroll.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(144.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val goalY = size.height * (1f - (state.dailyLimit.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f))
                        drawLine(
                            color = colors.cobalt.copy(alpha = 0.6f),
                            start = Offset(0f, goalY),
                            end = Offset(size.width, goalY),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )
                        val slotW = size.width / recentLogs.size.coerceAtLeast(1)
                        val barW = (slotW * 0.62f).coerceAtLeast(4.dp.toPx())
                        recentLogs.forEachIndexed { idx, summary ->
                            val ratio = if (summary.totalCount == 0) 0.03f else (summary.totalCount.toFloat() / maxVal.toFloat()).coerceIn(0.06f, 1f)
                            val barH = size.height * ratio
                            val left = idx * slotW + (slotW - barW) / 2f
                            val top = size.height - barH
                            drawRoundRect(
                                color = if (summary.totalCount == 0) colors.subtleSurface else colors.colorFor(summary.neuroState),
                                topLeft = Offset(left, top),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                        }
                    }
                }
            }
        }

        // Lifetime Stats Grid
        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "LIFETIME MILESTONES",
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LifetimeStatBox("BEST STREAK", "${state.bestStreakDays}d", Modifier.weight(1f))
                LifetimeStatBox("FOCUS SESSIONS", "${state.completedFocusSessionsCount}", Modifier.weight(1f))
                LifetimeStatBox("DAYS TRACKED", "${state.trackedDaysCount}", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun LifetimeStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = MindPulseTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.subtleSurface)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.tabular(),
            fontWeight = FontWeight.Bold,
            color = colors.inkPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkSecondary
        )
    }
}

@Composable
private fun DayInspectorStrip(summary: DailySummary) {
    val colors = MindPulseTheme.colors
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
            text = formatShortDate(summary.dateKey),
            style = MaterialTheme.typography.labelLarge,
            color = colors.inkPrimary
        )
        Text(
            text = "${summary.totalCount} / ${summary.dailyLimit} (${summary.neuroState.badgeLabel})",
            style = MaterialTheme.typography.bodySmall.tabular(),
            fontWeight = FontWeight.SemiBold,
            color = colors.colorFor(summary.neuroState)
        )
    }
}

@Composable
private fun HourlyReportCard(state: InsightsUiState) {
    val colors = MindPulseTheme.colors
    val tod = state.timeOfDay

    MindPulseCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "HOURLY ACTIVITY REPORT",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Peak: ${state.peakHourWindow}",
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    color = colors.inkPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 4 Time-of-day blocks
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TimeBlockPill("Morning", tod.morning, Modifier.weight(1f))
            TimeBlockPill("Afternoon", tod.afternoon, Modifier.weight(1f))
            TimeBlockPill("Evening", tod.evening, Modifier.weight(1f))
            TimeBlockPill("Night", tod.lateNight, Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = colors.border)
        Spacer(modifier = Modifier.height(10.dp))

        if (state.activeHourlyBuckets.isEmpty()) {
            Text(
                text = "No scroll timestamps logged for this period yet.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.activeHourlyBuckets.sortedByDescending { it.total }.take(6).forEach { bucket ->
                    HourlyBucketRow(bucket)
                }
            }
        }
    }
}

@Composable
private fun TimeBlockPill(label: String, count: Int, modifier: Modifier = Modifier) {
    val colors = MindPulseTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.subtleSurface)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "$count",
            style = MaterialTheme.typography.titleSmall.tabular(),
            fontWeight = FontWeight.Bold,
            color = colors.inkPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkSecondary
        )
    }
}

@Composable
private fun HourlyBucketRow(bucket: HourlyBucket) {
    val colors = MindPulseTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${MetricsCalculator.formatHour(bucket.hour)} – ${MetricsCalculator.formatHour((bucket.hour + 1) % 24)}",
            style = MaterialTheme.typography.bodySmall.tabular(),
            color = colors.inkPrimary
        )
        Text(
            text = "${bucket.total} reels (IG ${bucket.instagram} · YT ${bucket.youtube} · FB ${bucket.facebook} · S ${bucket.snapchat})",
            style = MaterialTheme.typography.labelSmall.tabular(),
            color = colors.inkSecondary
        )
    }
}

@Composable
private fun PlatformBreakdownCard(
    platformCounts: Map<SupportedPlatform, Int>,
    totalReels: Int
) {
    val colors = MindPulseTheme.colors
    val safeTotal = totalReels.coerceAtLeast(1)

    MindPulseCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "PLATFORM BREAKDOWN",
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkSecondary
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (totalReels == 0) {
            Text(
                text = "No reels counted yet in this timeframe.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
        } else {
            SupportedPlatform.entries.forEach { platform ->
                val count = platformCounts[platform] ?: 0
                val fraction = (count.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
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
                        if (count > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction.coerceAtLeast(0.05f))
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
