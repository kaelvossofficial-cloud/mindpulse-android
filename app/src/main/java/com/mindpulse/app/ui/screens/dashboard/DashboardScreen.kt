package com.mindpulse.app.ui.screens.dashboard

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermissions()
    }

    val summary = state.todaySummary
    val neuroState = summary.neuroState
    val stateColor = colors.colorFor(neuroState)
    val stateSoft = colors.softColorFor(neuroState)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Bar: Avatar + Greeting on left; Streak + Settings on right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AvatarBadge(
                    avatarId = state.preferences.avatarId,
                    size = 44.dp
                )
                Column {
                    Text(
                        text = state.greeting,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                    Text(
                        text = state.preferences.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.inkPrimary
                    )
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
        if (!state.permissions.accessibilityEnabled) {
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
                            text = "Scroll Counter Inactive",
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
            contentPadding = PaddingValues(22.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressRing(
                    progress = summary.progressFraction,
                    neuroState = neuroState,
                    ringSize = 220.dp,
                    strokeWidth = 14.dp
                ) {
                    NeuroCoreMascot(
                        state = neuroState,
                        size = 152.dp
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "${summary.totalCount} / ${summary.dailyLimit} REELS",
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

                // Floating Counter Pill Quick Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.subtleSurface)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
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
                            text = if (state.permissions.overlayEnabled) {
                                "Shows draggable HUD over Reels & Shorts"
                            } else {
                                "Overlay permission required in Setup"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary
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
            }
        }

        // App Breakdown Strip (4 Platforms)
        Text(
            text = "PLATFORM BREAKDOWN",
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkSecondary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SupportedPlatform.entries.forEach { platform ->
                val count = summary.countFor(platform)
                val tracked = state.preferences.isTrackingEnabled(platform)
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
                    Text(
                        text = if (tracked) "Tracked" else "Paused",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (tracked) colors.fresh else colors.inkSecondary
                    )
                }
            }
        }

        // Quick Focus / Instant Freeze Card
        val freezeActive = state.freezeRemainingSeconds > 0L
        MindPulseCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = if (freezeActive) colors.cobaltSoft else colors.card,
            borderColor = if (freezeActive) colors.cobalt.copy(alpha = 0.35f) else colors.border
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
                        imageVector = Icons.Rounded.AcUnit,
                        contentDescription = null,
                        tint = colors.cobalt
                    )
                    Column {
                        Text(
                            text = if (freezeActive) "Reels Frozen" else "Instant Focus Freeze",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.inkPrimary
                        )
                        val subtitle = if (freezeActive) {
                            val mins = state.freezeRemainingSeconds / 60
                            val secs = state.freezeRemainingSeconds % 60
                            String.format(Locale.US, "%02d:%02d remaining • Short-form feeds locked", mins, secs)
                        } else {
                            "Lock all Reels & Shorts immediately for 30 minutes"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = colors.inkSecondary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            if (freezeActive) {
                OutlinedButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.toggleFreeze()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "End Freeze Early",
                        color = colors.cobalt
                    )
                }
            } else {
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.toggleFreeze()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.inkPrimary,
                        contentColor = colors.card
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AcUnit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Freeze Reels Now (30m)",
                        style = MaterialTheme.typography.labelLarge
                    )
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
}
