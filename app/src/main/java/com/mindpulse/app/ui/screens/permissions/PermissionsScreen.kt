package com.mindpulse.app.ui.screens.permissions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mindpulse.app.R
import com.mindpulse.app.service.PermissionStatusChecker
import com.mindpulse.app.ui.components.MindPulseCard
import com.mindpulse.app.ui.components.MindPulseScreenBackdrop
import com.mindpulse.app.ui.components.StatusPill
import com.mindpulse.app.ui.components.TactileKeycapButton
import com.mindpulse.app.ui.theme.MindPulseTheme

@Composable
fun PermissionsScreen(
    onContinue: () -> Unit,
    isFromSettings: Boolean = false,
    viewModel: PermissionsViewModel = hiltViewModel()
) {
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = MindPulseTheme.colors
    var showGuide by remember { mutableStateOf(true) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refresh()
    }

    MindPulseScreenBackdrop(
        backgroundRes = if (colors.isDark) R.drawable.bg_dashboard_dark else R.drawable.bg_dashboard_light
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.badge_blocker_shield),
                    contentDescription = "MindPulse shield",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(38.dp)
                )
                Text(
                    text = "Sensor & Shield Setup",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.inkPrimary
                )
            }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Grant access below so MindPulse can count vertical reel swipes and enforce your daily limits.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.inkSecondary
        )

        Spacer(modifier = Modifier.height(14.dp))

        // On-Device Privacy Badge
        MindPulseCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = colors.freshSoft,
            borderColor = colors.fresh.copy(alpha = 0.25f)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = colors.fresh
                )
                Text(
                    text = "100% On-Device. Zero messages or video content ever read.",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 1. Accessibility Service Card
        PermissionSetupCard(
            icon = Icons.Rounded.AccessibilityNew,
            title = "Scroll Counter Engine",
            description = "Detects Reels & Shorts containers on Instagram, YouTube, Facebook, and Snapchat while ignoring DMs and search.",
            isGranted = permissions.accessibilityEnabled,
            requiredLabel = if (permissions.accessibilityEnabled) "Active" else "Required",
            buttonText = if (permissions.accessibilityEnabled) "Accessibility Settings" else "Enable Scroll Counter",
            onActionClick = {
                runCatching { context.startActivity(PermissionStatusChecker.accessibilitySettingsIntent()) }
            },
            extraContent = {
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(
                    onClick = { showGuide = !showGuide },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(
                        text = if (showGuide) "Hide Quick Guide" else "How to Enable in Settings",
                        color = colors.cobalt
                    )
                }
                AnimatedVisibility(visible = showGuide) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.subtleSurface, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "1. Tap 'Enable Scroll Counter' above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = "2. Open 'Installed apps' or 'Downloaded services'.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = "3. Select 'MindPulse Scroll Counter' and toggle it On.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkPrimary
                        )
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        // 2. Display Over Apps Card
        PermissionSetupCard(
            icon = Icons.Rounded.Layers,
            title = "Display Over Apps Shield",
            description = "Fallback overlay shield for full-screen focus blocks and preview sheets on OEM devices (Realme UI / MIUI).",
            isGranted = permissions.overlayEnabled,
            requiredLabel = if (permissions.overlayEnabled) "Active" else "Recommended",
            buttonText = if (permissions.overlayEnabled) "Overlay Settings" else "Enable Shield Overlay",
            onActionClick = {
                runCatching { context.startActivity(PermissionStatusChecker.overlaySettingsIntent(context)) }
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        // 3. Battery Optimization Exemption Card
        PermissionSetupCard(
            icon = Icons.Rounded.BatterySaver,
            title = "Background Reliability",
            description = "Optional exemption so Xiaomi, Realme, Samsung, or Pixel battery savers do not stop the counter mid-session.",
            isGranted = permissions.batteryOptimizationIgnored,
            requiredLabel = if (permissions.batteryOptimizationIgnored) "Active" else "Optional",
            buttonText = if (permissions.batteryOptimizationIgnored) "Unrestricted Enabled" else "Allow Background Run",
            onActionClick = {
                runCatching { context.startActivity(PermissionStatusChecker.batteryOptimizationIntent(context)) }
            }
        )

        Spacer(modifier = Modifier.height(24.dp))

        TactileKeycapButton(
            text = when {
                isFromSettings -> "Done"
                permissions.allCoreGranted -> "Enter MindPulse Dashboard"
                else -> "Continue to Dashboard"
            },
            defaultBg = R.drawable.btn_cobalt_default,
            pressedBg = R.drawable.btn_cobalt_pressed,
            onClick = onContinue
        )
        Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PermissionSetupCard(
    icon: ImageVector,
    title: String,
    description: String,
    isGranted: Boolean,
    requiredLabel: String,
    buttonText: String,
    onActionClick: () -> Unit,
    extraContent: (@Composable () -> Unit)? = null
) {
    val colors = MindPulseTheme.colors
    val accent = when {
        isGranted -> colors.fresh
        requiredLabel == "Optional" -> colors.inkSecondary
        else -> colors.strained
    }
    val softContainer = when {
        isGranted -> colors.freshSoft
        requiredLabel == "Optional" -> colors.subtleSurface
        else -> colors.strainedSoft
    }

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
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.cobalt
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkPrimary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(
                text = requiredLabel,
                accentColor = accent,
                containerColor = softContainer
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkSecondary
        )

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedButton(
            onClick = onActionClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(
                text = buttonText,
                style = MaterialTheme.typography.labelLarge,
                color = if (isGranted) colors.inkPrimary else colors.cobalt
            )
        }

        extraContent?.invoke()
    }
}
