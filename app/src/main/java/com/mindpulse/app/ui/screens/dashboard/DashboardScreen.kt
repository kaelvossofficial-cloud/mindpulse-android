package com.mindpulse.app.ui.screens.dashboard

import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Verified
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mindpulse.app.domain.engine.MetricsCalculator
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.NeuroState
import com.mindpulse.app.domain.model.SupportedPlatform
import com.mindpulse.app.ui.components.AvatarBadge
import com.mindpulse.app.ui.components.CircularProgressRing
import com.mindpulse.app.ui.components.MindPulseCard
import com.mindpulse.app.ui.components.NeuroCoreMascot
import com.mindpulse.app.ui.components.StatusPill
import com.mindpulse.app.ui.components.StreakFlameBadge
import com.mindpulse.app.ui.theme.MindPulseTheme
import com.mindpulse.app.ui.theme.tabular
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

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
    var showReceiptDialog by remember { mutableStateOf(false) }
    var showBreathingDialog by remember { mutableStateOf(false) }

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

        // Active Tomorrow Lock Banner
        if (state.tomorrowLocked) {
            MindPulseCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = colors.cobaltSoft,
                borderColor = colors.cobalt.copy(alpha = 0.35f),
                onClick = {
                    viewModel.toggleTomorrowLock()
                    Toast.makeText(context, "Tomorrow lock canceled", Toast.LENGTH_SHORT).show()
                }
            ) {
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
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = colors.cobalt,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Tomorrow Lock Active",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = "Reels & Shorts stay locked tomorrow • Tap to cancel",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )
                        }
                    }
                    StatusPill(
                        text = "Committed",
                        accentColor = colors.cobalt,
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
                                    else -> "Tap for Metrics & Bill • Hold to hide"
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
                                            "Floating pill active (12s) — tap for Metrics & Bill, hold to hide",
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

        // 2x2 Tactile Quick Action Grid: Focus Timer, Freeze 30m, Today's Bill, 60s Reset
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MindPulseCard(
                modifier = Modifier.weight(1f),
                containerColor = colors.card,
                borderColor = colors.border,
                contentPadding = PaddingValues(14.dp),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showReceiptDialog = true
                }
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                    contentDescription = null,
                    tint = colors.strained
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Today's Bill",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = state.annualPaceHeadline,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            MindPulseCard(
                modifier = Modifier.weight(1f),
                containerColor = colors.card,
                borderColor = colors.border,
                contentPadding = PaddingValues(14.dp),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showBreathingDialog = true
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.SelfImprovement,
                    contentDescription = null,
                    tint = colors.fresh
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "60s Reset",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Urge breathing • +20 XP",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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

        // Focus Rank, Daily Quests & Milestone Badges Card
        EngagementHubCard(state = state)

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
                        Text("Pin", style = MaterialTheme.typography.labelLarge)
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

    if (showReceiptDialog) {
        TodayBillDialog(
            summary = state.todaySummary,
            tomorrowLocked = state.tomorrowLocked,
            onToggleTomorrowLock = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.toggleTomorrowLock()
                Toast.makeText(
                    context,
                    if (state.tomorrowLocked) "Tomorrow lock canceled" else "Reels locked for tomorrow",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onShareBill = {
                showReceiptDialog = false
                viewModel.shareTodayReceipt()
            },
            onDismiss = { showReceiptDialog = false }
        )
    }

    if (showBreathingDialog) {
        BreathingResetDialog(
            onCompleted = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.completeUrgeReset()
            },
            onDismiss = { showBreathingDialog = false }
        )
    }
}

@Composable
private fun EngagementHubCard(state: DashboardUiState) {
    val colors = MindPulseTheme.colors
    val rank = state.focusRank
    val completedQuests = state.dailyQuests.count { it.completed }
    val unlockedBadges = state.badges.count { it.unlocked }

    MindPulseCard(modifier = Modifier.fillMaxWidth()) {
        // Focus Rank & XP Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = colors.cobalt,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Lv.${rank.level} • ${rank.title}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary
                )
            }
            StatusPill(
                text = "${rank.xp} XP",
                accentColor = colors.cobalt,
                containerColor = colors.cobaltSoft,
                leadingDot = false
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(colors.subtleSurface)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(rank.progressFraction.coerceIn(0.04f, 1f))
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(colors.cobalt)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = if (rank.level >= 5) {
                "Max Rank Achieved • ${rank.xp} Total XP"
            } else {
                "${rank.xp} / ${rank.nextLevelXp} XP to next rank"
            },
            style = MaterialTheme.typography.labelSmall.tabular(),
            color = colors.inkSecondary
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = colors.border)

        // Daily Quests
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "DAILY QUESTS",
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkSecondary
            )
            StatusPill(
                text = "$completedQuests / ${state.dailyQuests.size} Done",
                accentColor = colors.fresh,
                containerColor = colors.freshSoft,
                leadingDot = false
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.dailyQuests.forEach { quest ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.subtleSurface)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (quest.completed) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Completed",
                            tint = colors.fresh,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .border(2.dp, colors.border, CircleShape)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = quest.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = quest.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary
                        )
                    }

                    StatusPill(
                        text = quest.progressText,
                        accentColor = if (quest.completed) colors.fresh else colors.inkSecondary,
                        containerColor = colors.card,
                        leadingDot = false
                    )
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = colors.border)

        // Milestone Badges
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "MILESTONE BADGES",
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkSecondary
            )
            Text(
                text = "$unlockedBadges / ${state.badges.size} Unlocked",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = colors.cobalt
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.badges.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { badge ->
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            color = if (badge.unlocked) colors.freshSoft else colors.subtleSurface,
                            border = BorderStroke(
                                1.dp,
                                if (badge.unlocked) colors.fresh.copy(alpha = 0.45f) else colors.border
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (badge.unlocked) Icons.Rounded.Verified else Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = if (badge.unlocked) colors.fresh else colors.inkSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = badge.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = badge.criteria,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayBillDialog(
    summary: DailySummary,
    tomorrowLocked: Boolean,
    onToggleTomorrowLock: () -> Unit,
    onShareBill: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MindPulseTheme.colors
    val inkColor = Color(0xFF111827)
    val mutedColor = Color(0xFF6B7280)
    val paperColor = Color(0xFFFAF7F0)
    val stateColor = colors.colorFor(summary.neuroState)

    val formattedDate = remember(summary.dateKey) {
        runCatching {
            LocalDate.parse(summary.dateKey).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.US))
        }.getOrDefault("Today")
    }

    val platformsToShow = remember(summary) {
        val all = listOf(
            SupportedPlatform.YOUTUBE,
            SupportedPlatform.INSTAGRAM,
            SupportedPlatform.FACEBOOK,
            SupportedPlatform.SNAPCHAT
        )
        val nonZero = all.filter { summary.countFor(it) > 0 }
        if (nonZero.isNotEmpty()) nonZero else listOf(
            SupportedPlatform.YOUTUBE,
            SupportedPlatform.INSTAGRAM,
            SupportedPlatform.FACEBOOK
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopEnd
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC1E1F24))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Thermal Serrated Paper Card
            Box(modifier = Modifier.fillMaxWidth()) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val w = size.width
                    val h = size.height
                    val toothH = 10.dp.toPx()
                    val teeth = 22
                    val toothW = w / teeth
                    val path = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(w, 0f)
                        lineTo(w, h - toothH)
                        for (i in teeth - 1 downTo 0) {
                            lineTo((i + 0.5f) * toothW, h)
                            lineTo(i * toothW, h - toothH)
                        }
                        close()
                    }
                    drawPath(path = path, color = paperColor)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 30.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "MINDPULSE",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        color = inkColor
                    )
                    Text(
                        text = "$formattedDate • Today's bill",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Serif,
                        color = mutedColor
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    ReceiptDashedLine()
                    Spacer(modifier = Modifier.height(10.dp))

                    platformsToShow.forEach { platform ->
                        val cnt = summary.countFor(platform)
                        val timeStr = if (cnt == 0) {
                            "0m"
                        } else {
                            MetricsCalculator.formatSecondsDuration(MetricsCalculator.estimateWatchTimeSeconds(cnt))
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column {
                                Text(
                                    text = platform.displayName,
                                    fontSize = 15.sp,
                                    fontFamily = FontFamily.Serif,
                                    color = inkColor
                                )
                                Text(
                                    text = "$cnt ${if (cnt == 1) "reel" else "reels"}",
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Serif,
                                    color = mutedColor
                                )
                            }
                            Text(
                                text = timeStr,
                                fontSize = 15.sp,
                                fontFamily = FontFamily.Serif,
                                style = MaterialTheme.typography.bodyLarge.tabular(),
                                color = inkColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(thickness = 2.dp, color = inkColor)
                    Spacer(modifier = Modifier.height(10.dp))

                    val totalTime = if (summary.totalCount == 0) {
                        "0m"
                    } else {
                        MetricsCalculator.formatSecondsDuration(
                            MetricsCalculator.estimateWatchTimeSeconds(summary.totalCount)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TOTAL",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            color = inkColor
                        )
                        Text(
                            text = totalTime,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            style = MaterialTheme.typography.titleLarge.tabular(),
                            color = stateColor
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    ReceiptDashedLine()
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = MetricsCalculator.formatAnnualPaceHeadline(summary.totalCount),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        color = inkColor,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    ReceiptDashedLine()
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "NO REFUNDS.",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.5.sp,
                            color = mutedColor
                        )
                        Box(
                            modifier = Modifier
                                .rotate(-8.5f)
                                .border(2.dp, stateColor, RoundedCornerShape(6.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = MetricsCalculator.receiptStampLabel(summary.neuroState, summary.totalCount),
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = stateColor,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onToggleTomorrowLock,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(25.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (tomorrowLocked) Color(0xFFA7F3D0) else Color(0xFFFCD39D),
                    contentColor = Color(0xFF1A140B)
                )
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (tomorrowLocked) "Locked from tomorrow • Tap to cancel" else "Lock reels from tomorrow",
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = onShareBill,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(25.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF252522),
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Share my bill", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(6.dp))
            TextButton(onClick = onDismiss) {
                Text("Close", color = Color.White)
            }
        }
    }
}

@Composable
private fun ReceiptDashedLine() {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.dp)
    ) {
        drawLine(
            color = Color(0xFFD1CDC4),
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 3f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
        )
    }
}

@Composable
private fun BreathingResetDialog(
    onCompleted: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MindPulseTheme.colors
    val haptics = LocalHapticFeedback.current
    var remainingSeconds by remember { mutableIntStateOf(60) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var rewardGranted by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds -= 1
            elapsedSeconds += 1
        }
        if (!rewardGranted) {
            rewardGranted = true
            onCompleted()
        }
    }

    val cycleSecond = elapsedSeconds % 12
    val phaseLabel = when (cycleSecond) {
        in 0..3 -> "Inhale slowly"
        in 4..7 -> "Hold steady"
        else -> "Exhale & let go"
    }
    LaunchedEffect(phaseLabel) {
        if (remainingSeconds in 1..59) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val targetScale = when (cycleSecond) {
        in 0..3 -> 1.14f
        in 4..7 -> 1.14f
        else -> 0.84f
    }
    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
        label = "breathHaloScale"
    )

    Dialog(onDismissRequest = onDismiss) {
        MindPulseCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp,
            contentPadding = PaddingValues(22.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                StatusPill(
                    text = if (remainingSeconds == 0) "+20 XP • Calm Restored" else "60s Urge Reset",
                    accentColor = colors.fresh,
                    containerColor = colors.freshSoft
                )

                Spacer(modifier = Modifier.height(22.dp))

                Box(
                    modifier = Modifier.size(168.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(144.dp)
                            .scale(animatedScale)
                            .clip(CircleShape)
                            .background(colors.freshSoft)
                    )
                    NeuroCoreMascot(
                        state = NeuroState.FRESH,
                        size = 112.dp,
                        interactive = true
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = if (remainingSeconds == 0) "Urge Cleared" else phaseLabel,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = if (remainingSeconds == 0) {
                        "Great discipline — closing a crave loop strengthens focus."
                    } else {
                        String.format(Locale.US, "00:%02d remaining", remainingSeconds)
                    },
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = colors.inkSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (remainingSeconds == 0) colors.fresh else colors.cobalt,
                        contentColor = colors.card
                    )
                ) {
                    Text(if (remainingSeconds == 0) "Done" else "End Early")
                }
            }
        }
    }
}

@Composable
private fun MetricColumn(
    label: String,
    value: String,
    valueColor: Color,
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
