package com.mindpulse.app.ui.screens.dashboard

import android.widget.Toast
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mindpulse.app.domain.model.SupportedPlatform
import com.mindpulse.app.ui.components.AvatarBadge
import com.mindpulse.app.ui.components.CircularProgressRing
import com.mindpulse.app.ui.components.MindPulseCard
import com.mindpulse.app.ui.components.NeuroCoreMascot
import com.mindpulse.app.ui.components.StatusPill
import com.mindpulse.app.ui.components.StreakFlameBadge
import com.mindpulse.app.ui.theme.MindPulseTheme
import com.mindpulse.app.ui.theme.tabular
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    onOpenSettings: () -> Unit,
    onOpenPermissions: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = MindPulseTheme.colors
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var showFocusDialog by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermissions()
    }

    val summary = state.todaySummary
    val neuroState = summary.neuroState
    val stateColor = colors.colorFor(neuroState)
    val stateSoft = colors.softColorFor(neuroState)
    val engineReady = state.permissions.accessibilityEnabled

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Bar: Animated Cute Avatar + Greeting + Live Engine Status + Streak + Settings
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                AvatarBadge(
                    avatarId = state.preferences.avatarId,
                    size = 48.dp,
                    animated = true
                )
                Column {
                    Text(
                        text = state.greeting,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = state.preferences.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.inkPrimary
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (engineReady) colors.fresh else colors.strained)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StreakFlameBadge(streakDays = state.streakDays)
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = colors.inkPrimary
                    )
                }
            }
        }

        // Sensor warning banner if Accessibility or Overlay isn't active yet
        if (!state.permissions.allCoreGranted) {
            MindPulseCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = colors.strainedSoft,
                borderColor = colors.strained.copy(alpha = 0.35f),
                onClick = onOpenPermissions
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (!state.permissions.accessibilityEnabled) {
                                "Scroll Engine Needs Setup"
                            } else {
                                "Floating Pill Permission Needed"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = "Tap to complete Accessibility & Overlay setup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary
                        )
                    }
                    StatusPill(
                        text = "Setup",
                        accentColor = colors.strained,
                        containerColor = colors.card,
                        leadingDot = false
                    )
                }
            }
        }

        // Hero Ring & NeuroCore Mascot Card
        MindPulseCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressRing(
                    progress = summary.progressFraction,
                    neuroState = neuroState,
                    ringSize = 216.dp,
                    strokeWidth = 14.dp
                ) {
                    NeuroCoreMascot(
                        state = neuroState,
                        size = 152.dp,
                        interactive = true
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                val animatedCount by animateIntAsState(
                    targetValue = summary.totalCount,
                    animationSpec = tween(durationMillis = 320),
                    label = "animatedHeroCount"
                )
                val animatedScore by animateIntAsState(
                    targetValue = state.focusScore,
                    animationSpec = tween(durationMillis = 380),
                    label = "animatedFocusScore"
                )

                Text(
                    text = "$animatedCount / ${summary.dailyLimit} REELS",
                    style = MaterialTheme.typography.displaySmall.tabular(),
                    color = colors.inkPrimary
                )

                Spacer(modifier = Modifier.height(8.dp))

                val statusLabel = if (summary.remainingReels > 0) {
                    "${neuroState.title} • ${summary.remainingReels} Reels Left"
                } else {
                    "${neuroState.title} • Daily Limit Reached"
                }
                StatusPill(
                    text = statusLabel,
                    accentColor = stateColor,
                    containerColor = stateSoft
                )

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = colors.border)
                Spacer(modifier = Modifier.height(12.dp))

                // 3-Column Live Metrics Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MetricColumn(
                        label = "WATCH TIME",
                        value = state.todayWatchTimeFormatted,
                        valueColor = colors.inkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricColumn(
                        label = "FOCUS SCORE",
                        value = "$animatedScore",
                        valueColor = when {
                            state.focusScore >= 75 -> colors.fresh
                            state.focusScore >= 45 -> colors.strained
                            else -> colors.fried
                        },
                        modifier = Modifier.weight(1f)
                    )
                    MetricColumn(
                        label = "SESSIONS",
                        value = "${state.completedSessionsToday}",
                        valueColor = colors.cobalt,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Floating Counter Pill Quick Toggle + Snooze Status + Interactive Test Pill Action
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.subtleSurface)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isPillSnoozed = state.preferences.floatingPillEnabled && state.pillHiddenRemainingSeconds > 0L
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Live Floating Counter Pill",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = when {
                                    !state.permissions.overlayEnabled -> "Overlay permission required in Setup"
                                    isPillSnoozed -> "Hidden for ${formatHoursMinutes(state.pillHiddenRemainingSeconds)} • Still counting"
                                    else -> "Tap for competition • Hold to hide 1h / 24h"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isPillSnoozed) colors.strained else colors.inkSecondary
                            )
                        }
                        Switch(
                            checked = state.preferences.floatingPillEnabled,
                            onCheckedChange = { checked ->
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (checked && !state.permissions.overlayEnabled) {
                                    onOpenPermissions()
                                } else {
                                    viewModel.toggleFloatingPill(checked)
                                }
                            }
                        )
                    }

                    if (state.preferences.floatingPillEnabled) {
                        if (isPillSnoozed) {
                            Button(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.resumeFloatingPill()
                                    Toast.makeText(
                                        context,
                                        "Floating pill resumed for Reels & Shorts",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.cobalt,
                                    contentColor = colors.card
                                )
                            ) {
                                Text(
                                    text = "Show Pill Now",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    if (!viewModel.previewFloatingPill()) {
                                        onOpenPermissions()
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "Floating pill active (12s) — tap for competition, hold to hide",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "Test Floating Pill HUD",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.cobalt
                                )
                            }
                        }
                    }
                }
            }
        }

        // Deep Focus Timer + Instant Freeze Action Row
        val focusActive = state.focusRemainingSeconds > 0L
        val freezeActive = state.freezeRemainingSeconds > 0L

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MindPulseCard(
                modifier = Modifier.weight(1f),
                containerColor = if (focusActive) colors.freshSoft else colors.card,
                borderColor = if (focusActive) colors.fresh.copy(alpha = 0.4f) else colors.border,
                contentPadding = PaddingValues(14.dp),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (focusActive) {
                        viewModel.cancelFocusTimer()
                        Toast.makeText(context, "Focus session ended", Toast.LENGTH_SHORT).show()
                    } else {
                        showFocusDialog = true
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = colors.fresh
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (focusActive) "Focus Active" else "Focus Timer",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (focusActive) {
                        val m = state.focusRemainingSeconds / 60
                        val s = state.focusRemainingSeconds % 60
                        String.format(Locale.US, "%02d:%02d • Tap stop", m, s)
                    } else {
                        "25m deep lock"
                    },
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = if (focusActive) colors.fresh else colors.inkSecondary
                )
            }

            MindPulseCard(
                modifier = Modifier.weight(1f),
                containerColor = if (freezeActive) colors.cobaltSoft else colors.card,
                borderColor = if (freezeActive) colors.cobalt.copy(alpha = 0.4f) else colors.border,
                contentPadding = PaddingValues(14.dp),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.toggleFreeze()
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.AcUnit,
                    contentDescription = null,
                    tint = colors.cobalt
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (freezeActive) "Frozen" else "Freeze 30m",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (freezeActive) {
                        val m = state.freezeRemainingSeconds / 60
                        val s = state.freezeRemainingSeconds % 60
                        String.format(Locale.US, "%02d:%02d • Tap end", m, s)
                    } else {
                        "Instant shield"
                    },
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = if (freezeActive) colors.cobalt else colors.inkSecondary
                )
            }
        }

        // App Breakdown Strip (4 Platforms)
        Text(
            text = "TODAY BY PLATFORM",
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkSecondary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val totalToday = summary.totalCount.coerceAtLeast(1)
            SupportedPlatform.entries.forEach { platform ->
                val count = summary.countFor(platform)
                val tracked = state.preferences.isTrackingEnabled(platform)
                val share = (count.toFloat() / totalToday.toFloat()).coerceIn(0f, 1f)
                MindPulseCard(
                    modifier = Modifier.weight(1f),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (tracked) platform.accentColor else colors.border)
                        )
                        Text(
                            text = platform.shortName,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "$count",
                        style = MaterialTheme.typography.headlineSmall.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(colors.subtleSurface)
                    ) {
                        if (count > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(share.coerceAtLeast(0.12f))
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(platform.accentColor)
                            )
                        }
                    }
                }
            }
        }

        // Home Widget Quick Pin Card
        if (viewModel.isWidgetPinSupported()) {
            MindPulseCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Widgets,
                            contentDescription = null,
                            tint = colors.cobalt
                        )
                        Column {
                            Text(
                                text = "Pin Brain State Widget",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = "Keep your NeuroCore state live on your Home Screen.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = {
                            val requested = viewModel.pinBrainStateWidget()
                            val msg = if (requested) "Widget pin prompt sent" else "Add via Android Widget picker"
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Pin 2x2")
                    }
                }
            }
        }
    }

    if (showFocusDialog) {
        var selectedDuration by remember { mutableIntStateOf(25) }
        val options = listOf(15, 25, 45, 60)

        AlertDialog(
            onDismissRequest = { showFocusDialog = false },
            title = { Text("Start Deep Focus Timer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Reels and Shorts are locked while the timer runs. Completing sessions boosts your daily Focus Score.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        options.forEach { mins ->
                            FilterChip(
                                selected = selectedDuration == mins,
                                onClick = { selectedDuration = mins },
                                label = { Text("${mins}m") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.freshSoft,
                                    selectedLabelColor = colors.fresh
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.startFocusTimer(selectedDuration)
                        showFocusDialog = false
                        Toast.makeText(context, "${selectedDuration}m Focus Timer started", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.fresh,
                        contentColor = colors.card
                    )
                ) {
                    Text("Start Session")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFocusDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun MetricColumn(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val colors = MindPulseTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.tabular(),
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkSecondary
        )
    }
}

private fun formatHoursMinutes(seconds: Long): String {
    val totalMinutes = ((seconds + 59L) / 60L).coerceAtLeast(1L)
    val hours = totalMinutes / 60L
    val mins = totalMinutes % 60L
    return when {
        hours > 0 && mins > 0 -> "${hours}h ${mins}m"
        hours > 0 -> "${hours}h"
        else -> "${mins}m"
    }
}
