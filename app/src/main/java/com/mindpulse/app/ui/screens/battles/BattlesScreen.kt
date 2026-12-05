package com.mindpulse.app.ui.screens.battles

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mindpulse.app.domain.model.AvatarId
import com.mindpulse.app.ui.components.AvatarBadge
import com.mindpulse.app.ui.components.MindPulseCard
import com.mindpulse.app.ui.components.StatusPill
import com.mindpulse.app.ui.theme.MindPulseTheme
import com.mindpulse.app.ui.theme.tabular
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BattlesScreen(
    viewModel: BattlesViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = MindPulseTheme.colors
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var showChallengeSheet by remember { mutableStateOf(false) }

    val rival = state.primaryRival
    val userCount = state.userTodayCount
    val rivalCount = rival?.dailyCount ?: 31
    val isWinning = userCount <= rivalCount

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
            Column {
                Text(
                    text = "Scroll Battles",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.inkPrimary
                )
                Text(
                    text = "Lower reel count wins the day",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }
            Button(
                onClick = { showChallengeSheet = true },
                modifier = Modifier.height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.cobalt,
                    contentColor = colors.card
                ),
                contentPadding = PaddingValues(horizontal = 14.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Challenge", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Active 1v1 Battle Arena Card
        MindPulseCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = if (isWinning) "You're Winning • Lower count wins" else "Trailing • Pause Reels",
                    accentColor = if (isWinning) colors.fresh else colors.fried,
                    containerColor = if (isWinning) colors.freshSoft else colors.friedSoft
                )
                Text(
                    text = state.midnightCountdown,
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = colors.inkSecondary
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Side-by-Side Comparison
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AvatarBadge(
                        avatarId = state.preferences.avatarId,
                        size = 54.dp,
                        selected = isWinning
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "YOU",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary
                    )
                    Text(
                        text = "$userCount reels",
                        style = MaterialTheme.typography.titleLarge.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.subtleSurface)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "VS",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkSecondary
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AvatarBadge(
                        avatarId = rival?.avatarId ?: AvatarId.HEX,
                        size = 54.dp,
                        selected = !isWinning
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = (rival?.displayName ?: "Hamza").uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary
                    )
                    Text(
                        text = "$rivalCount reels",
                        style = MaterialTheme.typography.titleLarge.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Animated Tug-of-War Bar (Higher green share = You are lower/winning)
            val totalCombined = (userCount + rivalCount).coerceAtLeast(1)
            val userShare = if (userCount == rivalCount) {
                0.5f
            } else {
                // Lower count claims larger winning portion of the arena bar
                (rivalCount.toFloat() / totalCombined.toFloat()).coerceIn(0.15f, 0.85f)
            }
            val animatedShare by animateFloatAsState(
                targetValue = userShare,
                animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
                label = "tugOfWar"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(CircleShape)
                    .background(colors.fried.copy(alpha = 0.28f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedShare)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(if (isWinning) colors.fresh else colors.strained)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Reset at Midnight",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
                if (rival != null) {
                    Text(
                        text = "Tap any friend below to switch rival",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.cobalt
                    )
                }
            }
        }

        // Leaderboard Section
        Text(
            text = "FRIENDS LEADERBOARD",
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkSecondary
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            state.leaderboard.forEachIndexed { index, entry ->
                val rank = index + 1
                val neuro = entry.neuroState
                val stateColor = colors.colorFor(neuro)
                val stateSoft = colors.softColorFor(neuro)

                MindPulseCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = when {
                        entry.isCurrentUser -> colors.cobaltSoft
                        entry.isPrimaryRival -> colors.card
                        else -> colors.card
                    },
                    borderColor = when {
                        entry.isCurrentUser -> colors.cobalt.copy(alpha = 0.45f)
                        entry.isPrimaryRival -> colors.strained.copy(alpha = 0.55f)
                        else -> colors.border
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    onClick = if (!entry.isCurrentUser) {
                        {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.selectRival(entry.id)
                            Toast.makeText(
                                context,
                                "Now battling ${entry.displayName} 1v1",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    } else null
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "#$rank",
                            style = MaterialTheme.typography.titleMedium.tabular(),
                            fontWeight = FontWeight.Bold,
                            color = if (rank == 1) colors.fresh else colors.inkSecondary,
                            modifier = Modifier.width(32.dp)
                        )

                        AvatarBadge(
                            avatarId = entry.avatarId,
                            size = 40.dp,
                            selected = entry.isCurrentUser || entry.isPrimaryRival
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = entry.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.inkPrimary
                                )
                                if (entry.isPrimaryRival) {
                                    Text(
                                        text = "RIVAL",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.strained,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                text = "\uD83D\uDD25 ${entry.streakDays}d streak",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = colors.inkSecondary
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${entry.dailyCount} reels",
                                style = MaterialTheme.typography.titleMedium.tabular(),
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            StatusPill(
                                text = neuro.badgeLabel,
                                accentColor = stateColor,
                                containerColor = stateSoft,
                                leadingDot = false
                            )
                        }
                    }
                }
            }
        }
    }

    if (showChallengeSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var rivalName by remember { mutableStateOf("") }
        var selectedAvatar by remember { mutableStateOf(AvatarId.WAVE) }
        var startingReels by remember { mutableIntStateOf(28) }

        ModalBottomSheet(
            onDismissRequest = { showChallengeSheet = false },
            sheetState = sheetState,
            containerColor = colors.card
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Challenge a Friend",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.inkPrimary
                )

                // Shareable Invite Code Card
                MindPulseCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = colors.subtleSurface
                ) {
                    Text(
                        text = "YOUR INVITE CODE",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.preferences.inviteCode,
                            style = MaterialTheme.typography.headlineSmall.tabular(),
                            fontWeight = FontWeight.Bold,
                            color = colors.cobalt
                        )
                        Row {
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(
                                        ClipData.newPlainText("MindPulse Invite", state.preferences.inviteCode)
                                    )
                                    Toast.makeText(context, "Invite code copied", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy invite code")
                            }
                            IconButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Battle me on MindPulse! Use invite code ${state.preferences.inviteCode} — lowest daily reel count wins."
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Battle Invite"))
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share invite")
                            }
                        }
                    }
                }

                // Add Local / Simulated Rival Form
                Text(
                    text = "OR ADD A LOCAL BATTLE RIVAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkSecondary
                )

                OutlinedTextField(
                    value = rivalName,
                    onValueChange = { if (it.length <= 18) rivalName = it },
                    label = { Text("Friend's Name") },
                    placeholder = { Text("e.g. Tariq") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AvatarId.entries.take(6).forEach { avatar ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedAvatar = avatar },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selectedAvatar == avatar) colors.cobaltSoft else colors.subtleSurface,
                            border = BorderStroke(
                                1.dp,
                                if (selectedAvatar == avatar) colors.cobalt else colors.border
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                AvatarBadge(
                                    avatarId = avatar,
                                    size = 34.dp,
                                    selected = selectedAvatar == avatar
                                )
                            }
                        }
                    }
                }

                Column {
                    Text(
                        text = "Rival's Today Count: $startingReels reels",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = colors.inkPrimary
                    )
                    Slider(
                        value = startingReels.toFloat(),
                        onValueChange = { startingReels = it.roundToInt().coerceIn(5, 90) },
                        valueRange = 5f..90f,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.cobalt,
                            activeTrackColor = colors.cobalt
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (rival != null) {
                        OutlinedButton(
                            onClick = {
                                viewModel.simulateRivalScrolls(rival.id)
                                showChallengeSheet = false
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("+3 to ${rival.displayName}")
                        }
                    }
                    Button(
                        onClick = {
                            val nameToAdd = rivalName.trim().ifBlank { "Tariq" }
                            viewModel.addLocalRival(nameToAdd, selectedAvatar, startingReels)
                            showChallengeSheet = false
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.cobalt,
                            contentColor = colors.card
                        )
                    ) {
                        Text("Start 1v1 Battle")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
