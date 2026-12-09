package com.mindpulse.app.ui.screens.limits

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mindpulse.app.R
import com.mindpulse.app.domain.model.DetectionSensitivity
import com.mindpulse.app.domain.model.DetoxWindow
import com.mindpulse.app.domain.model.SupportedPlatform
import com.mindpulse.app.ui.components.MindPulseCard
import com.mindpulse.app.ui.components.StatusPill
import com.mindpulse.app.ui.theme.MindPulseTheme
import com.mindpulse.app.ui.theme.tabular
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LimitsScreen(
    viewModel: LimitsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = state.preferences
    val colors = MindPulseTheme.colors
    val haptics = LocalHapticFeedback.current
    var showAddWindowDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.badge_blocker_shield),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(34.dp)
            )
            Column {
                Text(
                    text = "Blocks & Limits",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.inkPrimary
                )
                Text(
                    text = "Guardrails & detection precision",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }
        }

        // Daily Reel Cap & Enforcement Card
        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "DAILY REEL CAP",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary
                    )
                    Text(
                        text = "${prefs.dailyLimit} reels / day",
                        style = MaterialTheme.typography.headlineSmall.tabular(),
                        color = colors.inkPrimary
                    )
                }
                StatusPill(
                    text = if (prefs.hardStopEnabled) "Hard Stop On" else "Counter Only",
                    accentColor = if (prefs.hardStopEnabled) colors.cobalt else colors.inkSecondary,
                    containerColor = if (prefs.hardStopEnabled) colors.cobaltSoft else colors.subtleSurface
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Slider(
                value = prefs.dailyLimit.toFloat(),
                onValueChange = { raw ->
                    val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(10, 150)
                    if (snapped != prefs.dailyLimit) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.setDailyLimit(snapped)
                    }
                },
                valueRange = 10f..150f,
                steps = 27,
                colors = SliderDefaults.colors(
                    thumbColor = colors.cobalt,
                    activeTrackColor = colors.cobalt,
                    inactiveTrackColor = colors.subtleSurface
                )
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = colors.border)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hard Stop Mode",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "Automatically exits Reels/Shorts & shows Focus Shield after hitting the cap.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = prefs.hardStopEnabled,
                    onCheckedChange = viewModel::setHardStopEnabled
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Strict Lock (No Bypass)",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "Disables the 5-minute emergency bypass phrase on the Shield screen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = prefs.strictModeEnabled,
                    onCheckedChange = viewModel::setStrictModeEnabled
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Lock Reels From Tomorrow",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "Pre-commit to zero Reels & Shorts for the entire day tomorrow.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = state.tomorrowLocked,
                    onCheckedChange = viewModel::setTomorrowLock
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = colors.border)

            Text(
                text = "Mindful Speed Bumps",
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkPrimary
            )
            Text(
                text = "Pause for a 5-second breathing prompt every N consecutive reels.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))

            val speedOptions = listOf(0 to "Off", 10 to "Every 10", 15 to "Every 15", 20 to "Every 20")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                speedOptions.forEach { (value, label) ->
                    val selected = prefs.speedBumpInterval == value
                    FilterChip(
                        selected = selected,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setSpeedBumpInterval(value)
                        },
                        label = { Text(label) },
                        modifier = Modifier.height(48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.cobaltSoft,
                            selectedLabelColor = colors.cobalt
                        )
                    )
                }
            }
        }

        // Scroll Detection Precision Card
        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "SCROLL DETECTION PRECISION",
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = prefs.detectionSensitivity.description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetectionSensitivity.entries.forEach { sensitivity ->
                    val selected = prefs.detectionSensitivity == sensitivity
                    FilterChip(
                        selected = selected,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setDetectionSensitivity(sensitivity)
                        },
                        label = { Text(sensitivity.label) },
                        modifier = Modifier.height(48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.cobaltSoft,
                            selectedLabelColor = colors.cobalt
                        )
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = colors.border)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Count First Reel on Open",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "Counts clip #1 immediately when entering Reels or Shorts after 15s away.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = prefs.countFirstReelOnOpen,
                    onCheckedChange = viewModel::setCountFirstReelOnOpen
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Floating Pill Reminder Bubbles",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "Show brief animated nudges under the pill at milestones and limit warnings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = prefs.pillRemindersEnabled,
                    onCheckedChange = viewModel::setPillRemindersEnabled
                )
            }
        }

        // Per-App Control Toggles
        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "PER-APP CONTROLS",
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))

            SupportedPlatform.entries.forEachIndexed { idx, platform ->
                val tracked = prefs.isTrackingEnabled(platform)
                val blocked = prefs.isBlockingEnabled(platform)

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
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(platform.accentColor)
                        )
                        Column {
                            Text(
                                text = platform.feedFeatureName,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = "DMs & search remain usable",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Track",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkSecondary
                            )
                            Switch(
                                checked = tracked,
                                onCheckedChange = { viewModel.setPlatformTracking(platform, it) }
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Block",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkSecondary
                            )
                            Switch(
                                checked = blocked,
                                onCheckedChange = { viewModel.setPlatformBlocking(platform, it) }
                            )
                        }
                    }
                }

                if (idx < SupportedPlatform.entries.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = colors.border)
                }
            }
        }

        // Scheduled Detox Windows
        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SCHEDULED DETOX WINDOWS",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary
                    )
                    Text(
                        text = "Auto-sets reel cap to 0 during active hours",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
                OutlinedButton(
                    onClick = { showAddWindowDialog = true },
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            state.detoxWindows.forEachIndexed { idx, window ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = window.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = window.formattedRange(),
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = colors.inkSecondary
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!window.id.startsWith("detox_deep") && !window.id.startsWith("detox_sleep")) {
                            IconButton(
                                onClick = { viewModel.deleteDetoxWindow(window.id) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete schedule",
                                    tint = colors.inkSecondary
                                )
                            }
                        }
                        Switch(
                            checked = window.enabled,
                            onCheckedChange = { viewModel.toggleDetoxWindow(window.id, it) }
                        )
                    }
                }
                if (idx < state.detoxWindows.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = colors.border)
                }
            }
        }
    }

    if (showAddWindowDialog) {
        AddDetoxWindowDialog(
            onDismiss = { showAddWindowDialog = false },
            onSave = { title, startMin, endMin ->
                viewModel.addDetoxWindow(title, startMin, endMin)
                showAddWindowDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddDetoxWindowDialog(
    onDismiss: () -> Unit,
    onSave: (String, Int, Int) -> Unit
) {
    var title by remember { mutableStateOf("Morning Focus") }
    var startHour by remember { mutableIntStateOf(9) }
    var endHour by remember { mutableIntStateOf(12) }

    val startOptions = listOf(6, 9, 13, 16, 20, 22)
    val endOptions = listOf(8, 12, 17, 20, 23, 7)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Detox Window") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 24) title = it },
                    label = { Text("Window Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Start Time (${DetoxWindow.formatMinutes(startHour * 60)})",
                    style = MaterialTheme.typography.labelMedium
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    startOptions.forEach { h ->
                        FilterChip(
                            selected = startHour == h,
                            onClick = { startHour = h },
                            label = { Text(DetoxWindow.formatMinutes(h * 60)) }
                        )
                    }
                }
                Text(
                    text = "End Time (${DetoxWindow.formatMinutes(endHour * 60)})",
                    style = MaterialTheme.typography.labelMedium
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    endOptions.forEach { h ->
                        FilterChip(
                            selected = endHour == h,
                            onClick = { endHour = h },
                            label = { Text(DetoxWindow.formatMinutes(h * 60)) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(title, startHour * 60, endHour * 60) }) {
                Text("Save Window")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
