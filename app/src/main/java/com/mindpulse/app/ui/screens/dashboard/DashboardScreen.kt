package com.mindpulse.app.ui.screens.dashboard

import android.widget.Toast
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mindpulse.app.R
import com.mindpulse.app.domain.model.SupportedPlatform
import com.mindpulse.app.ui.components.AnimatedSlotCounter
import com.mindpulse.app.ui.components.AvatarBadge
import com.mindpulse.app.ui.components.CircularProgressRing
import com.mindpulse.app.ui.components.MindPulseCard
import com.mindpulse.app.ui.components.NeuroCoreMascot
import com.mindpulse.app.ui.components.StatusPill
import com.mindpulse.app.ui.components.StreakFlameBadge
import com.mindpulse.app.ui.components.TactileKeycapButton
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
    val focusActive = state.focusRemainingSeconds > 0L
    val freezeActive = state.freezeRemainingSeconds > 0L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Bar: Animated Companion Avatar + Greeting + Engine Dot + Streak Flame + Settings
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

        // Sensor warning banner if Accessibility isn't active yet
        if (!state.permissions.allCoreGranted) {
            MindPulseCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = colors.strainedSoft.copy(alpha = 0.94f),
                borderColor = colors.strained.copy(alpha = 0.4f),
                onClick = onOpenPermissions
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Scroll Engine Needs Setup",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = "Tap to enable MindPulse Accessibility & Floating Counter.",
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
                containerColor = colors.cobaltSoft.copy(alpha = 0.94f),
                borderColor = colors.cobalt.copy(alpha = 0.38f),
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

        // Hero Anchor Card: Frosted NeuroCore Mascot, Mechanical Slot Counter & Primary Freeze Keycap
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

                AnimatedSlotCounter(
                    count = summary.totalCount,
                    suffix = " / ${summary.dailyLimit} REELS",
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

                Spacer(modifier = Modifier.height(18.dp))

                val freezeMins = state.freezeRemainingSeconds / 60L
                val freezeSecs = state.freezeRemainingSeconds % 60L
                TactileKeycapButton(
                    text = if (freezeActive) {
                        String.format(Locale.US, "Frozen • %02d:%02d • End", freezeMins, freezeSecs)
                    } else {
                        "Freeze Reels Now (30m)"
                    },
                    defaultBg = if (freezeActive) R.drawable.btn_crimson_lock else R.drawable.btn_cobalt_default,
                    pressedBg = if (freezeActive) R.drawable.btn_crimson_lock else R.drawable.btn_cobalt_pressed,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.toggleFreeze()
                    }
                )
            }
        }

        // Section 1: Today's Telemetry & Platforms (3-column metrics + 4-platform strip + Bill/Reset row)
        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "TODAY'S TELEMETRY & PLATFORMS",
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkSecondary
            )

            Spacer(modifier = Modifier.height(12.dp))

            val animatedScore by animateIntAsState(
                targetValue = state.focusScore,
                animationSpec = tween(durationMillis = 380),
                label = "animatedFocusScore"
            )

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

            HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = colors.border)

            val totalToday = summary.totalCount.coerceAtLeast(1)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SupportedPlatform.entries.forEach { platform ->
                    val count = summary.countFor(platform)
                    val tracked = state.preferences.isTrackingEnabled(platform)
                    val share = (count.toFloat() / totalToday.toFloat()).coerceIn(0f, 1f)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.subtleSurface)
                            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (tracked) platform.accentColor else colors.border)
                            )
                            Text(
                                text = platform.shortName,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.inkSecondary
                            )
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = "$count",
                            style = MaterialTheme.typography.titleLarge.tabular(),
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(colors.card)
                        ) {
                            if (count > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(share.coerceAtLeast(0.14f))
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(platform.accentColor)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = colors.border)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.subtleSurface)
                        .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showReceiptDialog = true
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                        contentDescription = null,
                        tint = colors.strained,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Today's Bill",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = state.annualPaceHeadline,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.subtleSurface)
                        .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showBreathingDialog = true
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SelfImprovement,
                        contentDescription = null,
                        tint = colors.fresh,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "60s Reset",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = "Urge breath • +20 XP",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Section 2: Pill, Focus Timer & Widget Controls
        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "PILL, FOCUS TIMER & WIDGET CONTROLS",
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkSecondary
            )

            Spacer(modifier = Modifier.height(10.dp))

            val isPillSnoozed = state.preferences.floatingPillEnabled && state.pillHiddenRemainingSeconds > 0L
            val pillReady = state.permissions.accessibilityEnabled || state.permissions.overlayEnabled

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
                            !pillReady -> "Enable Scroll Counter in Setup"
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
                        if (checked && !pillReady) {
                            onOpenPermissions()
                        } else {
                            viewModel.toggleFloatingPill(checked)
                        }
                    }
                )
            }

            if (state.preferences.floatingPillEnabled) {
                Spacer(modifier = Modifier.height(10.dp))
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

            HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = colors.border)

            // Deep Focus Timer Row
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
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = colors.fresh
                    )
                    Column {
                        Text(
                            text = if (focusActive) "Focus Timer Active" else "Deep Focus Timer",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = if (focusActive) {
                                val m = state.focusRemainingSeconds / 60
                                val s = state.focusRemainingSeconds % 60
                                String.format(Locale.US, "%02d:%02d remaining • Reels locked", m, s)
                            } else {
                                "25m deep lock • Boosts daily Focus Score"
                            },
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = if (focusActive) colors.fresh else colors.inkSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (focusActive) {
                            viewModel.cancelFocusTimer()
                            Toast.makeText(context, "Focus session ended", Toast.LENGTH_SHORT).show()
                        } else {
                            showFocusDialog = true
                        }
                    },
                    modifier = Modifier.height(42.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (focusActive) "Stop" else "Start",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (focusActive) colors.fried else colors.fresh
                    )
                }
            }

            if (viewModel.isWidgetPinSupported()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = colors.border)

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
                        modifier = Modifier.height(42.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Pin", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Section 3: Focus Rank, Daily Quests & Milestone Badges
        EngagementHubCard(state = state)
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
                Image(
                    painter = painterResource(id = R.drawable.badge_battle_trophy),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(26.dp)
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
