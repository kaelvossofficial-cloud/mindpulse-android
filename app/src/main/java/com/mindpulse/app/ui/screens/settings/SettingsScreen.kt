package com.mindpulse.app.ui.screens.settings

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.font.FontWeight
import com.mindpulse.app.BuildConfig
import com.mindpulse.app.domain.model.AvatarId
import com.mindpulse.app.domain.model.ThemePreference
import com.mindpulse.app.ui.components.AvatarBadge
import com.mindpulse.app.ui.components.MindPulseCard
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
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

        // Profile & Avatar Card
        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "PROFILE & AVATAR",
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
                    size = 52.dp,
                    selected = true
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AvatarId.entries.take(4).forEach { avatar ->
                    AvatarPickChip(
                        avatar = avatar,
                        selected = avatar == prefs.avatarId,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.updateProfile(editableName, avatar) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AvatarId.entries.drop(4).forEach { avatar ->
                    AvatarPickChip(
                        avatar = avatar,
                        selected = avatar == prefs.avatarId,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.updateProfile(editableName, avatar) }
                    )
                }
            }
        }

        // Home Screen Widgets Preview & Pin Card
        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
            val summary = state.todaySummary
            val neuro = summary.neuroState
            val stateColor = colors.colorFor(neuro)
            val stateSoft = colors.softColorFor(neuro)
            val rival = state.primaryRival
            val rivalName = rival?.displayName ?: "Hamza"
            val rivalCount = rival?.dailyCount ?: 31
            val isWinning = summary.totalCount <= rivalCount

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
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Live preview of your Glance home-screen widgets:",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))

            // 2x2 Brain State Preview
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = colors.canvas,
                border = BorderStroke(1.dp, colors.border)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NeuroCoreMascot(state = neuro, size = 46.dp)
                        Column {
                            Text(
                                text = "${summary.totalCount}/${prefs.dailyLimit}",
                                style = MaterialTheme.typography.titleMedium.tabular(),
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = "2x2 BRAIN STATE • ${neuro.badgeLabel.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = stateColor
                            )
                        }
                    }
                    StreakFlameBadge(streakDays = state.streakDays)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 4x2 Scroll Battle Preview
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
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
                            text = "4x2 SCROLL BATTLE",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary
                        )
                        StatusPill(
                            text = if (isWinning) "Winning" else "Trailing",
                            accentColor = if (isWinning) colors.fresh else colors.fried,
                            containerColor = if (isWinning) colors.freshSoft else colors.friedSoft,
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
                    Text(
                        text = "You ${summary.totalCount} vs $rivalName $rivalCount • ${neuro.title}",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        fontWeight = FontWeight.SemiBold,
                        color = colors.inkPrimary
                    )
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

        // Developer Tools Card
        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.BugReport, contentDescription = null, tint = colors.strained)
                Text(
                    text = "DEVELOPER TOOLS",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkSecondary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Current count: ${state.todaySummary.totalCount} / ${prefs.dailyLimit} reels. Test NeuroCore states, Glance widget refreshes, and the Scroll Block Shield immediately.",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = colors.inkSecondary
            )
            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.simulatePlusFiveReels()
                    Toast.makeText(context, "+5 simulated reels recorded", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.cobalt,
                    contentColor = colors.card
                )
            ) {
                Text("Simulate +5 Reels (Debug Test)")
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
                    Text("Reset Count")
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
        Box(
            modifier = Modifier.padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            AvatarBadge(avatarId = avatar, size = 36.dp, selected = selected)
        }
    }
}
