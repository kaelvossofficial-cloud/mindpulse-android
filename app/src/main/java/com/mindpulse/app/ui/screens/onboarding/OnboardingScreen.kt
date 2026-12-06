package com.mindpulse.app.ui.screens.onboarding

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mindpulse.app.domain.engine.MetricsCalculator
import com.mindpulse.app.domain.model.AvatarId
import com.mindpulse.app.domain.model.NeuroState
import com.mindpulse.app.ui.components.AvatarBadge
import com.mindpulse.app.ui.components.MindPulseCard
import com.mindpulse.app.ui.components.NeuroCoreMascot
import com.mindpulse.app.ui.components.StatusPill
import com.mindpulse.app.ui.theme.MindPulseTheme
import com.mindpulse.app.ui.theme.tabular
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = MindPulseTheme.colors
    val haptics = LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        // Step Header & Progress Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state.stepIndex > 0) {
                IconButton(
                    onClick = { viewModel.previousStep() },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.inkPrimary
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(48.dp))
            }

            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                repeat(3) { idx ->
                    Box(
                        modifier = Modifier
                            .width(if (idx == state.stepIndex) 32.dp else 14.dp)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(
                                if (idx <= state.stepIndex) colors.cobalt else colors.border
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.size(48.dp))
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(modifier = Modifier.weight(1f)) {
            AnimatedContent(targetState = state.stepIndex, label = "onboardingStep") { step ->
                when (step) {
                    0 -> StepHookContent(
                        onContinue = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.nextStep()
                        }
                    )
                    1 -> StepCapCalibrationContent(
                        dailyLimit = state.dailyLimit,
                        onLimitChanged = { newLimit ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setDailyLimit(newLimit)
                        },
                        onContinue = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.nextStep()
                        }
                    )
                    else -> StepProfileContent(
                        displayName = state.displayName,
                        selectedAvatar = state.selectedAvatar,
                        isSaving = state.isSaving,
                        onNameChange = viewModel::setDisplayName,
                        onSelectAvatar = { avatar ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.selectAvatar(avatar)
                        },
                        onComplete = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.completeOnboarding(onFinished)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StepHookContent(onContinue: () -> Unit) {
    val colors = MindPulseTheme.colors
    var cycleIdx by remember { mutableIntStateOf(0) }
    val allStates = NeuroState.entries

    LaunchedEffect(Unit) {
        while (true) {
            delay(1750L)
            cycleIdx = (cycleIdx + 1) % allStates.size
        }
    }

    val previewState = allStates[cycleIdx]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            StatusPill(
                text = "MINDPULSE • FOCUS WELLBEING",
                accentColor = colors.cobalt,
                containerColor = colors.cobaltSoft
            )

            Spacer(modifier = Modifier.height(20.dp))

            MindPulseCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(24.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    NeuroCoreMascot(
                        state = previewState,
                        size = 172.dp
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    StatusPill(
                        text = previewState.title,
                        accentColor = colors.colorFor(previewState),
                        containerColor = colors.softColorFor(previewState)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = previewState.summaryHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Every Reel Costs Focus.\nSee the Real Number.",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.inkPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Track Instagram Reels, YouTube Shorts, Facebook Reels, and Snapchat Spotlight in real time — and keep DMs fully usable.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.inkSecondary,
                textAlign = TextAlign.Center
            )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.cobalt,
                    contentColor = colors.card
                )
            ) {
                Text(
                    text = "Calibrate My Limit",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepCapCalibrationContent(
    dailyLimit: Int,
    onLimitChanged: (Int) -> Unit,
    onContinue: () -> Unit
) {
    val colors = MindPulseTheme.colors
    val presets = listOf(20, 30, 40, 50, 75, 100)
    val hoursSaved = MetricsCalculator.estimateMonthlyHoursSaved(dailyLimit)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "Set Your Daily Cap",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Choose how many short-form videos trigger your NeuroCore limit shield.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.inkSecondary
            )

            Spacer(modifier = Modifier.height(20.dp))

            MindPulseCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = "DAILY CAP",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary
                        )
                        Text(
                            text = "$dailyLimit reels/day",
                            style = MaterialTheme.typography.displaySmall.tabular(),
                            color = colors.inkPrimary
                        )
                    }
                    StatusPill(
                        text = if (dailyLimit == 40) "Recommended" else "Custom",
                        accentColor = colors.cobalt,
                        containerColor = colors.cobaltSoft,
                        leadingDot = false
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Slider(
                    value = dailyLimit.toFloat(),
                    onValueChange = { raw ->
                        val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(20, 100)
                        if (snapped != dailyLimit) {
                            onLimitChanged(snapped)
                        }
                    },
                    valueRange = 20f..100f,
                    steps = 15,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.cobalt,
                        activeTrackColor = colors.cobalt,
                        inactiveTrackColor = colors.subtleSurface
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { preset ->
                        val selected = dailyLimit == preset
                        FilterChip(
                            selected = selected,
                            onClick = { onLimitChanged(preset) },
                            label = {
                                Text(
                                    text = "$preset",
                                    style = MaterialTheme.typography.labelMedium.tabular()
                                )
                            },
                            modifier = Modifier.height(48.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.cobaltSoft,
                                selectedLabelColor = colors.cobalt
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            MindPulseCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = colors.freshSoft,
                borderColor = colors.fresh.copy(alpha = 0.25f)
            ) {
                Text(
                    text = "ESTIMATED FOCUS RECLAIMED",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.fresh
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${hoursSaved} hours / month",
                    style = MaterialTheme.typography.headlineSmall.tabular(),
                    color = colors.inkPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Calculated against an 85 reels/day baseline at ~45 seconds per clip.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.cobalt,
                    contentColor = colors.card
                )
            ) {
                Text(
                    text = "Pick Avatar & Name",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null
                )
            }
        }
    }
}

@Composable
private fun StepProfileContent(
    displayName: String,
    selectedAvatar: AvatarId,
    isSaving: Boolean,
    onNameChange: (String) -> Unit,
    onSelectAvatar: (AvatarId) -> Unit,
    onComplete: () -> Unit
) {
    val colors = MindPulseTheme.colors
    val avatars = AvatarId.entries

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "Your Battle Identity",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Choose a display name and geometric emblem for Scroll Battles.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.inkSecondary
            )

            Spacer(modifier = Modifier.height(20.dp))

            MindPulseCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AvatarBadge(
                        avatarId = selectedAvatar,
                        size = 60.dp,
                        selected = true
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { if (it.length <= 20) onNameChange(it) },
                            label = { Text("Display Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "SELECT AVATAR",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    avatars.chunked(4).forEach { rowAvatars ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowAvatars.forEach { avatar ->
                                val isSelected = avatar == selectedAvatar
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onSelectAvatar(avatar) },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isSelected) colors.cobaltSoft else colors.subtleSurface,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) colors.cobalt else colors.border
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        AvatarBadge(
                                            avatarId = avatar,
                                            size = 46.dp,
                                            selected = isSelected,
                                            animated = true
                                        )
                                        Spacer(modifier = Modifier.height(5.dp))
                                        Text(
                                            text = avatar.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) colors.cobalt else colors.inkPrimary,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                        )
                                        Text(
                                            text = avatar.tagline,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.inkSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onComplete,
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.cobalt,
                    contentColor = colors.card
                )
            ) {
                Text(
                    text = "Continue to Setup Wizard",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
