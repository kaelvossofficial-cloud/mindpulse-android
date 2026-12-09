package com.mindpulse.app.ui.screens.dashboard

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mindpulse.app.R
import com.mindpulse.app.domain.engine.MetricsCalculator
import com.mindpulse.app.domain.model.DailySummary
import com.mindpulse.app.domain.model.SupportedPlatform
import com.mindpulse.app.ui.components.MindPulseCard
import com.mindpulse.app.ui.components.StatusPill
import com.mindpulse.app.ui.components.TactileKeycapButton
import com.mindpulse.app.ui.theme.MindPulseTheme
import com.mindpulse.app.ui.theme.tabular
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
internal fun TodayBillDialog(
    summary: DailySummary,
    tomorrowLocked: Boolean,
    onToggleTomorrowLock: () -> Unit,
    onShareBill: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MindPulseTheme.colors
    val haptics = LocalHapticFeedback.current
    val inkColor = Color(0xFF111827)
    val mutedColor = Color(0xFF6B7280)
    val paperColor = Color(0xFFFAF7F0)
    val stateColor = colors.colorFor(summary.neuroState)

    var printed by remember { mutableStateOf(false) }
    var stamped by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        printed = true
        delay(140L)
        stamped = true
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    val receiptTranslationY by animateFloatAsState(
        targetValue = if (printed) 0f else -460f,
        animationSpec = tween(
            durationMillis = 480,
            easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
        ),
        label = "thermalPrintSlide"
    )
    val receiptAlpha by animateFloatAsState(
        targetValue = if (printed) 1f else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "thermalPrintAlpha"
    )
    val stampScale by animateFloatAsState(
        targetValue = if (stamped) 1f else 1.55f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "stampSlamScale"
    )
    val stampAlpha by animateFloatAsState(
        targetValue = if (stamped) 1f else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "stampSlamAlpha"
    )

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

            // Thermal Serrated Paper Card with downward print-out reveal
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationY = receiptTranslationY
                        alpha = receiptAlpha
                    }
            ) {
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
                                .graphicsLayer {
                                    scaleX = stampScale
                                    scaleY = stampScale
                                    rotationZ = -8.5f
                                    alpha = stampAlpha
                                }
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

            TactileKeycapButton(
                text = if (tomorrowLocked) "Locked from tomorrow • Tap to cancel" else "Lock reels from tomorrow",
                defaultBg = R.drawable.btn_gold_receipt,
                pressedBg = R.drawable.btn_gold_receipt,
                textColor = Color(0xFF111827),
                height = 54.dp,
                onClick = onToggleTomorrowLock
            )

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
internal fun BreathingResetDialog(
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
        in 0..3 -> 1.18f
        in 4..7 -> 1.18f
        else -> 0.84f
    }
    val innerHaloScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
        label = "breathInnerHalo"
    )
    val outerHaloScale by animateFloatAsState(
        targetValue = targetScale * 1.09f,
        animationSpec = tween(durationMillis = 4000, easing = FastOutSlowInEasing),
        label = "breathOuterHalo"
    )
    val badgeScale by animateFloatAsState(
        targetValue = if (cycleSecond in 0..7) 1.05f else 0.96f,
        animationSpec = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
        label = "zenBadgePulse"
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

                Spacer(modifier = Modifier.height(20.dp))

                Box(
                    modifier = Modifier.size(182.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(162.dp)
                            .graphicsLayer {
                                scaleX = outerHaloScale
                                scaleY = outerHaloScale
                            }
                            .clip(CircleShape)
                            .background(colors.fresh.copy(alpha = 0.10f))
                    )
                    Box(
                        modifier = Modifier
                            .size(138.dp)
                            .graphicsLayer {
                                scaleX = innerHaloScale
                                scaleY = innerHaloScale
                            }
                            .clip(CircleShape)
                            .background(colors.freshSoft)
                    )
                    Image(
                        painter = painterResource(id = R.drawable.badge_zen_breath),
                        contentDescription = "MindPulse breathing guide",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(106.dp)
                            .graphicsLayer {
                                scaleX = badgeScale
                                scaleY = badgeScale
                            }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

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

                TactileKeycapButton(
                    text = if (remainingSeconds == 0) "Done • Claim +20 XP" else "End Early",
                    defaultBg = R.drawable.btn_cobalt_default,
                    pressedBg = R.drawable.btn_cobalt_pressed,
                    height = 50.dp,
                    onClick = onDismiss
                )
            }
        }
    }
}
