package com.mindpulse.app.ui.screens.settings

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Security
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mindpulse.app.BuildConfig
import com.mindpulse.app.R
import com.mindpulse.app.domain.model.AvatarId
import com.mindpulse.app.domain.model.ThemePreference
import com.mindpulse.app.ui.components.AvatarBadge
import com.mindpulse.app.ui.components.MindPulseCard
import com.mindpulse.app.ui.components.MindPulseScreenBackdrop
import com.mindpulse.app.ui.components.NeuroCoreMascot
import com.mindpulse.app.ui.components.StatusPill
import com.mindpulse.app.ui.components.StreakFlameBadge
import com.mindpulse.app.ui.theme.MindPulseTheme
import com.mindpulse.app.ui.theme.tabular

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenPermissions: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = state.preferences
    val colors = MindPulseTheme.colors
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    var editableName by remember(prefs.displayName) { mutableStateOf(prefs.displayName) }
    var showClearDataDialog by remember { mutableStateOf(false) }

    MindPulseScreenBackdrop(
        backgroundRes = if (colors.isDark) R.drawable.bg_dashboard_dark else R.drawable.bg_dashboard_light
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.inkPrimary
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.inkPrimary
            )
        }

        // Profile & Cute Animated Avatar Card
        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "PROFILE & COMPANION AVATAR",
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AvatarBadge(
                    avatarId = prefs.avatarId,
                    size = 54.dp,
                    selected = true,
                    animated = true
                )
                OutlinedTextField(
                    value = editableName,
                    onValueChange = { if (it.length <= 20) editableName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        viewModel.updateProfile(editableName, prefs.avatarId)
                        Toast.makeText(context, "Profile updated", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.cobalt,
                        contentColor = colors.card
                    )
                ) {
                    Text("Save")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AvatarId.entries.chunked(4).forEach { rowAvatars ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowAvatars.forEach { avatar ->
                            AvatarPickChip(
                                avatar = avatar,
                                selected = avatar == prefs.avatarId,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.updateProfile(editableName, avatar)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Upgraded Home Screen Widgets Live Preview & Pin Card
        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
            val summary = state.todaySummary
            val neuro = summary.neuroState
            val stateColor = colors.colorFor(neuro)
            val rival = state.primaryRival
            val hasRival = rival != null
            val isWinning = rival == null || summary.totalCount <= rival.dailyCount

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Widgets, contentDescription = null, tint = colors.cobalt)
                Text(
                    text = "HOME SCREEN WIDGETS",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkSecondary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Live preview of your upgraded Glance widgets with your companion avatar:",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))

            // 2x2 Brain State Preview
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = colors.canvas,
                border = BorderStroke(1.dp, colors.border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StreakFlameBadge(streakDays = state.streakDays)
                            StatusPill(
                                text = "${state.focusScore}pt",
                                accentColor = colors.cobalt,
                                containerColor = colors.cobaltSoft,
                                leadingDot = false
                            )
                        }
                        Text(
                            text = "2x2 STATE",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NeuroCoreMascot(state = neuro, size = 48.dp, interactive = false)
                        Column {
                            Text(
                                text = "${summary.totalCount}/${prefs.dailyLimit}",
                                style = MaterialTheme.typography.titleLarge.tabular(),
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                AvatarBadge(avatarId = prefs.avatarId, size = 18.dp, animated = true)
                                Text(
                                    text = "${prefs.displayName} • ${state.watchTimeFormatted}",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = colors.inkSecondary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 4x2 Scroll Battle Preview
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = colors.canvas,
                border = BorderStroke(1.dp, colors.border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "4x2 SCROLL BATTLE • ${state.focusScore}pt",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = colors.inkSecondary
                        )
                        StatusPill(
                            text = when {
                                !hasRival -> "Challenge"
                                isWinning -> "Winning"
                                else -> "Trailing"
                            },
                            accentColor = when {
                                !hasRival -> colors.cobalt
                                isWinning -> colors.fresh
                                else -> colors.fried
                            },
                            containerColor = when {
                                !hasRival -> colors.cobaltSoft
                                isWinning -> colors.freshSoft
                                else -> colors.friedSoft
                            },
                            leadingDot = false
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(colors.subtleSurface)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(summary.progressFraction.coerceIn(0.05f, 1f))
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(stateColor)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AvatarBadge(avatarId = prefs.avatarId, size = 22.dp, animated = true)
                        if (rival != null) {
                            Text(
                                text = "You ${summary.totalCount} vs",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                fontWeight = FontWeight.SemiBold,
                                color = colors.inkPrimary
                            )
                            AvatarBadge(avatarId = rival.avatarId, size = 22.dp, animated = true)
                            Text(
                                text = "${rival.displayName} ${rival.dailyCount}",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                fontWeight = FontWeight.SemiBold,
                                color = colors.inkPrimary
                            )
                        } else {
                            Text(
                                text = "${state.watchTimeFormatted} watched • Tap to add rival",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                fontWeight = FontWeight.SemiBold,
                                color = colors.inkPrimary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val ok = viewModel.pinBrainStateWidget()
                        Toast.makeText(
                            context,
                            if (ok) "Pinning 2x2 Brain State Widget" else "Add MindPulse 2x2 from system widget picker",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Pin 2x2 State")
                }
                OutlinedButton(
                    onClick = {
                        val ok = viewModel.pinScrollBattleWidget()
                        Toast.makeText(
                            context,
                            if (ok) "Pinning 4x2 Scroll Battle Widget" else "Add MindPulse 4x2 from system widget picker",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Pin 4x2 Battle")
                }
            }
        }

        // Theme & Permissions Card
        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "APPEARANCE",
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemePreference.entries.forEach { mode ->
                    FilterChip(
                        selected = prefs.themePreference == mode,
                        onClick = { viewModel.setThemePreference(mode) },
                        label = { Text(mode.label) },
                        modifier = Modifier.height(48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.cobaltSoft,
                            selectedLabelColor = colors.cobalt
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedButton(
                onClick = onOpenPermissions,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open Permission Setup Wizard")
            }
        }

        // Engine Diagnostics, Testing & Data Export Card
        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.BugReport, contentDescription = null, tint = colors.cobalt)
                    Text(
                        text = "ENGINE DIAGNOSTICS & TOOLS",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary
                    )
                }
                StatusPill(
                    text = if (state.accessibilityGranted) "Sensor Active" else "Sensor Off",
                    accentColor = if (state.accessibilityGranted) colors.fresh else colors.strained,
                    containerColor = if (state.accessibilityGranted) colors.freshSoft else colors.strainedSoft
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Last surface: ${state.diagnostics.lastPlatformLabel} • ${state.diagnostics.lastDecisionSummary}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
            Text(
                text = "Live count: ${state.todaySummary.totalCount} / ${prefs.dailyLimit} reels • Session captured: ${state.diagnostics.sessionReelsCount}",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = colors.inkSecondary
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (!viewModel.testFloatingPill()) {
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
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Test Pill (12s)")
                }
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.simulatePlusFiveReels()
                        Toast.makeText(context, "+5 simulated reels recorded", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.cobalt,
                        contentColor = colors.card
                    )
                ) {
                    Text("Simulate +5")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.previewBlockOverlay() },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Preview Block")
                }
                OutlinedButton(
                    onClick = {
                        viewModel.resetTodayCount()
                        Toast.makeText(context, "Today's count reset to 0", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Reset Today")
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = colors.border)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        viewModel.exportCsvReport { csv ->
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_SUBJECT, "MindPulse Usage Report")
                                putExtra(Intent.EXTRA_TEXT, csv)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Export CSV Report"))
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export CSV")
                }
                OutlinedButton(
                    onClick = { showClearDataDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.fried.copy(alpha = 0.45f))
                ) {
                    Icon(
                        Icons.Rounded.DeleteForever,
                        contentDescription = null,
                        tint = colors.fried,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Clear Data", color = colors.fried)
                }
            }
        }

        Text(
            text = "MindPulse v${BuildConfig.VERSION_NAME} • 100% On-Device",
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }

    if (showClearDataDialog) {
        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            title = { Text("Clear All History?") },
            text = {
                Text("This permanently deletes all scroll logs, hourly timestamps, focus session records, and friend battles from this device.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllHistory()
                        showClearDataDialog = false
                        Toast.makeText(context, "All local history cleared", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.fried,
                        contentColor = colors.card
                    )
                ) {
                    Text("Clear Everything")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
    }
}

@Composable
private fun AvatarPickChip(
    avatar: AvatarId,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MindPulseTheme.colors
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) colors.cobaltSoft else colors.subtleSurface,
        border = BorderStroke(1.dp, if (selected) colors.cobalt else colors.border)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AvatarBadge(avatarId = avatar, size = 38.dp, selected = selected, animated = true)
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = avatar.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) colors.cobalt else colors.inkSecondary
            )
        }
    }
}
