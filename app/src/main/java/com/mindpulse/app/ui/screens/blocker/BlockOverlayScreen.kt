package com.mindpulse.app.ui.screens.blocker

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mindpulse.app.R
import com.mindpulse.app.domain.model.BlockReason
import com.mindpulse.app.domain.model.NeuroState
import com.mindpulse.app.ui.components.MindPulseCard
import com.mindpulse.app.ui.components.MindPulseScreenBackdrop
import com.mindpulse.app.ui.components.NeuroCoreMascot
import com.mindpulse.app.ui.components.StatusPill
import com.mindpulse.app.ui.components.TactileKeycapButton
import com.mindpulse.app.ui.theme.MindPulseTheme
import com.mindpulse.app.ui.theme.tabular
import kotlinx.coroutines.delay

private const val REQUIRED_BYPASS_PHRASE =
    "I choose to pause my goals for five minutes of short videos"

@Composable
fun BlockOverlayScreen(
    platformName: String,
    reason: BlockReason,
    todayCount: Int,
    dailyLimit: Int,
    strictMode: Boolean,
    onExitToHome: () -> Unit,
    onGrantEmergencyBypass: () -> Unit
) {
    val colors = MindPulseTheme.colors
    val haptics = LocalHapticFeedback.current
    var breathGateSeconds by remember { mutableIntStateOf(4) }
    var showBypassGate by remember { mutableStateOf(false) }
    var cooldownSeconds by remember { mutableIntStateOf(10) }
    var typedPhrase by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        while (breathGateSeconds > 0) {
            delay(1000L)
            breathGateSeconds -= 1
        }
    }

    LaunchedEffect(showBypassGate) {
        if (showBypassGate) {
            cooldownSeconds = 10
            while (cooldownSeconds > 0) {
                delay(1000L)
                cooldownSeconds -= 1
            }
        }
    }

    val phraseMatches = typedPhrase.trim().equals(REQUIRED_BYPASS_PHRASE, ignoreCase = false)
    val canUnlockBypass = cooldownSeconds == 0 && phraseMatches

    MindPulseScreenBackdrop(
        backgroundRes = if (colors.isDark) R.drawable.bg_dashboard_dark else R.drawable.bg_blocker_shield,
        scrimAlpha = if (colors.isDark) 0f else 0.76f
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.badge_blocker_shield),
                        contentDescription = "MindPulse shield badge",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(34.dp)
                    )
                    StatusPill(
                        text = "$platformName Paused",
                        accentColor = colors.fried,
                        containerColor = colors.friedSoft
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                NeuroCoreMascot(
                    state = NeuroState.FRIED,
                    size = 152.dp
                )

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "$todayCount / $dailyLimit REELS",
                    style = MaterialTheme.typography.displaySmall.tabular(),
                    color = colors.fried
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = reason.headline,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.inkPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = reason.subtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.inkSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                MindPulseCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Close the feed. Protect your focus.",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Direct messages, search, and other parts of $platformName stay open — only infinite short-form reels are paused.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                TactileKeycapButton(
                    text = "Back to Real Life",
                    defaultBg = R.drawable.btn_cobalt_default,
                    pressedBg = R.drawable.btn_cobalt_pressed,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onExitToHome()
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (strictMode) {
                    MindPulseCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = colors.friedSoft.copy(alpha = 0.94f)
                    ) {
                        Text(
                            text = "Hard Stop Strict Mode Enabled",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.fried
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Emergency bypass is disabled while Strict Mode is active. Resume tomorrow or finish your detox window.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary
                        )
                    }
                } else {
                    if (breathGateSeconds > 0) {
                        Text(
                            text = "Breathe for ${breathGateSeconds}s before requesting bypass…",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = colors.inkSecondary,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }

                    AnimatedVisibility(
                        visible = breathGateSeconds == 0,
                        enter = fadeIn()
                    ) {
                        TextButton(
                            onClick = { showBypassGate = !showBypassGate },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(
                                text = if (showBypassGate) "Hide Emergency Bypass" else "Need 5-Min Emergency Bypass?",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.inkSecondary
                            )
                        }
                    }

                    AnimatedVisibility(visible = breathGateSeconds == 0 && showBypassGate) {
                        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Mindful Friction Check",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.inkPrimary
                                )
                                Text(
                                    text = if (cooldownSeconds > 0) "${cooldownSeconds}s wait" else "Timer ready",
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    fontWeight = FontWeight.Bold,
                                    color = if (cooldownSeconds > 0) colors.strained else colors.fresh
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = "Type the exact 12-word phrase below to unlock a 5-minute bypass:",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = "\"$REQUIRED_BYPASS_PHRASE\"",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.inkPrimary
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedTextField(
                                value = typedPhrase,
                                onValueChange = { typedPhrase = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("Enter the 12-word phrase exactly") },
                                singleLine = false
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onGrantEmergencyBypass()
                                },
                                enabled = canUnlockBypass,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (canUnlockBypass) colors.fried else colors.border
                                )
                            ) {
                                Text(
                                    text = if (cooldownSeconds > 0) {
                                        "Wait ${cooldownSeconds}s..."
                                    } else {
                                        "Unlock 5-Minute Bypass"
                                    },
                                    color = if (canUnlockBypass) colors.fried else colors.inkSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
