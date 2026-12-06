package com.mindpulse.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mindpulse.app.domain.model.NeuroState
import com.mindpulse.app.ui.theme.MindPulseTheme
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

@Composable
fun NeuroCoreMascot(
    state: NeuroState,
    modifier: Modifier = Modifier,
    size: Dp = 136.dp,
    interactive: Boolean = true
) {
    val colors = MindPulseTheme.colors
    val haptics = LocalHapticFeedback.current
    val infiniteTransition = rememberInfiniteTransition(label = "neuroCoreAnim")

    var poked by remember { mutableStateOf(false) }
    LaunchedEffect(poked) {
        if (poked) {
            delay(260L)
            poked = false
        }
    }

    val pokeScale by animateFloatAsState(
        targetValue = if (poked) 1.11f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pokeScale"
    )
    val pokeTilt by animateFloatAsState(
        targetValue = if (poked) -7f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pokeTilt"
    )

    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val drift by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    NeuroState.CRACKING -> 220
                    NeuroState.STRAINED -> 1600
                    else -> 2400
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "drift"
    )

    val blinkOpenness by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 3800
                1f at 0
                1f at 3350
                0.1f at 3450
                1f at 3580
                1f at 3800
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "blink"
    )

    val smokeCycle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "smoke"
    )

    val targetCoreColor = colors.colorFor(state)
    val coreColor by animateColorAsState(
        targetValue = targetCoreColor,
        animationSpec = tween(450),
        label = "coreColor"
    )
    val softGlowColor by animateColorAsState(
        targetValue = colors.softColorFor(state),
        animationSpec = tween(450),
        label = "softGlow"
    )
    val inkColor = colors.inkPrimary

    val mascotModifier = modifier
        .size(size)
        .graphicsLayer {
            scaleX = pokeScale
            scaleY = pokeScale
            rotationZ = pokeTilt
        }
        .let { base ->
            if (interactive) {
                base.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    poked = true
                }
            } else base
        }

    Canvas(modifier = mascotModifier) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val baseRadius = this.size.minDimension * 0.30f

        val jitterX = if (state == NeuroState.CRACKING) drift * (w * 0.015f) else 0f
        val tiltDegrees = when (state) {
            NeuroState.STRAINED -> drift * 4f
            NeuroState.CRACKING -> drift * 2.5f
            else -> 0f
        }
        val breathScale = when (state) {
            NeuroState.FRESH -> 1f + pulse * 0.06f
            NeuroState.STRAINED -> 1f + pulse * 0.03f
            NeuroState.CRACKING -> 1f + pulse * 0.02f
            NeuroState.FRIED -> 0.96f
        }

        // Soft aura behind orb
        drawCircle(
            color = softGlowColor,
            radius = baseRadius * (1.38f + pulse * 0.12f),
            center = Offset(cx, cy)
        )

        // Outer concentric neural energy ring
        drawCircle(
            color = coreColor.copy(alpha = if (state == NeuroState.FRIED) 0.38f else 0.72f),
            radius = baseRadius * 1.28f * breathScale,
            center = Offset(cx, cy),
            style = Stroke(width = w * 0.022f)
        )

        // Orbital neural nodes
        val nodeOrbitR = baseRadius * 1.28f * breathScale
        for (idx in 0 until 3) {
            val angleDeg = idx * 120f - 90f + (if (state == NeuroState.FRESH) pulse * 18f else drift * 8f)
            val rad = Math.toRadians(angleDeg.toDouble())
            val nx = cx + (nodeOrbitR * cos(rad)).toFloat()
            val ny = cy + (nodeOrbitR * sin(rad)).toFloat()
            drawCircle(
                color = coreColor,
                radius = w * 0.028f,
                center = Offset(nx, ny)
            )
        }

        // Animated sweat drop + static sparks for Strained
        if (state == NeuroState.STRAINED) {
            val dropY = cy - baseRadius * 0.5f + smokeCycle * baseRadius * 0.45f
            val dropAlpha = (1f - smokeCycle).coerceIn(0.2f, 0.9f)
            drawOval(
                color = Color(0xFF38BDF8).copy(alpha = dropAlpha),
                topLeft = Offset(cx + baseRadius * 0.85f, dropY),
                size = Size(w * 0.045f, w * 0.065f)
            )
            val sparkOffsets = listOf(
                Offset(cx - baseRadius * 1.32f, cy - baseRadius * 0.55f),
                Offset(cx + baseRadius * 1.34f, cy - baseRadius * 0.35f)
            )
            sparkOffsets.forEachIndexed { idx, pos ->
                val alpha = if (idx % 2 == 0) 0.4f + pulse * 0.5f else 0.9f - pulse * 0.5f
                drawLine(
                    color = coreColor.copy(alpha = alpha),
                    start = pos - Offset(w * 0.022f, 0f),
                    end = pos + Offset(w * 0.022f, 0f),
                    strokeWidth = w * 0.016f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = coreColor.copy(alpha = alpha),
                    start = pos - Offset(0f, w * 0.022f),
                    end = pos + Offset(0f, w * 0.022f),
                    strokeWidth = w * 0.016f,
                    cap = StrokeCap.Round
                )
            }
        }

        // Rising smoke wisps for Fried
        if (state == NeuroState.FRIED) {
            for (i in 0 until 2) {
                val offsetSign = if (i == 0) -1f else 1f
                val rise = smokeCycle * baseRadius * 0.72f
                val wispAlpha = (1f - smokeCycle).coerceIn(0f, 0.7f)
                val wispStart = Offset(
                    cx + offsetSign * baseRadius * 0.34f,
                    cy - baseRadius * 0.92f - rise * 0.45f
                )
                val wispPath = Path().apply {
                    moveTo(wispStart.x, wispStart.y)
                    cubicTo(
                        wispStart.x + offsetSign * w * 0.05f,
                        wispStart.y - baseRadius * 0.25f,
                        wispStart.x - offsetSign * w * 0.05f,
                        wispStart.y - baseRadius * 0.45f,
                        wispStart.x,
                        wispStart.y - baseRadius * 0.65f
                    )
                }
                drawPath(
                    path = wispPath,
                    color = colors.inkSecondary.copy(alpha = wispAlpha),
                    style = Stroke(width = w * 0.022f, cap = StrokeCap.Round)
                )
            }
        }

        // Core Prism Body rotated / shifted
        rotate(degrees = tiltDegrees, pivot = Offset(cx + jitterX, cy)) {
            val coreCenter = Offset(cx + jitterX, cy)
            val r = baseRadius * breathScale

            // Soft layered rounded hexagon crystal body
            val hexPath = Path()
            for (i in 0 until 6) {
                val a = Math.toRadians((i * 60 - 90).toDouble())
                val px = coreCenter.x + (r * cos(a)).toFloat()
                val py = coreCenter.y + (r * sin(a)).toFloat()
                if (i == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
            }
            hexPath.close()
            drawPath(
                path = hexPath,
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.85f),
                        coreColor
                    ),
                    center = Offset(coreCenter.x - r * 0.25f, coreCenter.y - r * 0.3f),
                    radius = r * 1.4f
                )
            )
            drawPath(
                path = hexPath,
                color = Color.White.copy(alpha = 0.25f),
                style = Stroke(width = w * 0.012f, join = StrokeJoin.Round)
            )

            // Glossy top crystal facet
            val topFacet = Path().apply {
                moveTo(coreCenter.x, coreCenter.y - r)
                lineTo(coreCenter.x + r * 0.866f, coreCenter.y - r * 0.5f)
                lineTo(coreCenter.x, coreCenter.y)
                lineTo(coreCenter.x - r * 0.866f, coreCenter.y - r * 0.5f)
                close()
            }
            drawPath(path = topFacet, color = Color.White.copy(alpha = 0.20f))

            // Hairline fractures for CRACKING & FRIED
            if (state == NeuroState.CRACKING || state == NeuroState.FRIED) {
                val crackStroke = Stroke(
                    width = w * 0.018f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
                val crackLeft = Path().apply {
                    moveTo(coreCenter.x - r * 0.35f, coreCenter.y - r * 0.72f)
                    lineTo(coreCenter.x - r * 0.12f, coreCenter.y - r * 0.36f)
                    lineTo(coreCenter.x - r * 0.28f, coreCenter.y - r * 0.14f)
                }
                drawPath(crackLeft, color = inkColor.copy(alpha = 0.8f), style = crackStroke)

                if (state == NeuroState.FRIED) {
                    val crackRight = Path().apply {
                        moveTo(coreCenter.x + r * 0.44f, coreCenter.y - r * 0.55f)
                        lineTo(coreCenter.x + r * 0.16f, coreCenter.y - r * 0.24f)
                        lineTo(coreCenter.x + r * 0.34f, coreCenter.y + r * 0.08f)
                    }
                    drawPath(crackRight, color = inkColor.copy(alpha = 0.85f), style = crackStroke)
                }
            }

            // Expressive eyes, cheeks & mouth
            val eyeY = coreCenter.y - r * 0.04f
            val eyeDx = r * 0.34f
            val eyeR = r * 0.13f
            val faceStroke = Stroke(width = w * 0.022f, cap = StrokeCap.Round, join = StrokeJoin.Round)

            when (state) {
                NeuroState.FRESH -> {
                    // Cute rosy cheeks
                    drawOval(
                        color = Color(0xFFFDA4AF).copy(alpha = 0.65f),
                        topLeft = Offset(coreCenter.x - eyeDx - eyeR * 1.4f, eyeY + eyeR * 1.15f),
                        size = Size(eyeR * 2.1f, eyeR * 1.15f)
                    )
                    drawOval(
                        color = Color(0xFFFDA4AF).copy(alpha = 0.65f),
                        topLeft = Offset(coreCenter.x + eyeDx - eyeR * 0.7f, eyeY + eyeR * 1.15f),
                        size = Size(eyeR * 2.1f, eyeR * 1.15f)
                    )
                    val eyeH = (eyeR * 2f) * blinkOpenness
                    drawOval(
                        color = inkColor,
                        topLeft = Offset(coreCenter.x - eyeDx - eyeR, eyeY - eyeH * 0.5f),
                        size = Size(eyeR * 2f, eyeH.coerceAtLeast(r * 0.05f))
                    )
                    drawOval(
                        color = inkColor,
                        topLeft = Offset(coreCenter.x + eyeDx - eyeR, eyeY - eyeH * 0.5f),
                        size = Size(eyeR * 2f, eyeH.coerceAtLeast(r * 0.05f))
                    )
                    if (blinkOpenness > 0.55f) {
                        drawCircle(
                            color = Color.White,
                            radius = eyeR * 0.36f,
                            center = Offset(coreCenter.x - eyeDx - eyeR * 0.25f, eyeY - eyeR * 0.25f)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = eyeR * 0.36f,
                            center = Offset(coreCenter.x + eyeDx - eyeR * 0.25f, eyeY - eyeR * 0.25f)
                        )
                    }
                    drawArc(
                        color = inkColor,
                        startAngle = 15f,
                        sweepAngle = 150f,
                        useCenter = false,
                        topLeft = Offset(coreCenter.x - r * 0.25f, coreCenter.y + r * 0.05f),
                        size = Size(r * 0.50f, r * 0.32f),
                        style = faceStroke
                    )
                }
                NeuroState.STRAINED -> {
                    drawLine(
                        color = inkColor,
                        start = Offset(coreCenter.x - eyeDx - eyeR, eyeY),
                        end = Offset(coreCenter.x - eyeDx + eyeR, eyeY),
                        strokeWidth = faceStroke.width,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = inkColor,
                        start = Offset(coreCenter.x + eyeDx - eyeR, eyeY),
                        end = Offset(coreCenter.x + eyeDx + eyeR, eyeY),
                        strokeWidth = faceStroke.width,
                        cap = StrokeCap.Round
                    )
                    drawArc(
                        color = inkColor,
                        startAngle = 0f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(coreCenter.x - eyeDx - eyeR * 0.85f, eyeY - eyeR * 0.3f),
                        size = Size(eyeR * 1.7f, eyeR * 1.1f),
                        style = Stroke(width = faceStroke.width * 0.75f, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = inkColor,
                        startAngle = 0f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(coreCenter.x + eyeDx - eyeR * 0.85f, eyeY - eyeR * 0.3f),
                        size = Size(eyeR * 1.7f, eyeR * 1.1f),
                        style = Stroke(width = faceStroke.width * 0.75f, cap = StrokeCap.Round)
                    )
                    drawLine(
                        color = inkColor,
                        start = Offset(coreCenter.x - r * 0.20f, coreCenter.y + r * 0.32f),
                        end = Offset(coreCenter.x + r * 0.20f, coreCenter.y + r * 0.32f),
                        strokeWidth = faceStroke.width,
                        cap = StrokeCap.Round
                    )
                }
                NeuroState.CRACKING -> {
                    drawCircle(
                        color = inkColor,
                        radius = eyeR * 1.2f,
                        center = Offset(coreCenter.x - eyeDx, eyeY),
                        style = Stroke(width = faceStroke.width * 0.85f)
                    )
                    drawCircle(
                        color = inkColor,
                        radius = eyeR * 0.45f,
                        center = Offset(coreCenter.x - eyeDx + drift * eyeR * 0.3f, eyeY)
                    )
                    drawCircle(
                        color = inkColor,
                        radius = eyeR * 0.8f,
                        center = Offset(coreCenter.x + eyeDx, eyeY)
                    )
                    val wavy = Path().apply {
                        moveTo(coreCenter.x - r * 0.25f, coreCenter.y + r * 0.32f)
                        quadraticTo(
                            coreCenter.x - r * 0.08f,
                            coreCenter.y + r * 0.22f,
                            coreCenter.x,
                            coreCenter.y + r * 0.32f
                        )
                        quadraticTo(
                            coreCenter.x + r * 0.08f,
                            coreCenter.y + r * 0.42f,
                            coreCenter.x + r * 0.25f,
                            coreCenter.y + r * 0.32f
                        )
                    }
                    drawPath(wavy, color = inkColor, style = faceStroke)
                }
                NeuroState.FRIED -> {
                    val xHalf = eyeR * 0.95f
                    listOf(-eyeDx, eyeDx).forEach { dx ->
                        drawLine(
                            color = inkColor,
                            start = Offset(coreCenter.x + dx - xHalf, eyeY - xHalf),
                            end = Offset(coreCenter.x + dx + xHalf, eyeY + xHalf),
                            strokeWidth = faceStroke.width,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = inkColor,
                            start = Offset(coreCenter.x + dx + xHalf, eyeY - xHalf),
                            end = Offset(coreCenter.x + dx - xHalf, eyeY + xHalf),
                            strokeWidth = faceStroke.width,
                            cap = StrokeCap.Round
                        )
                    }
                    drawArc(
                        color = inkColor,
                        startAngle = 200f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset(coreCenter.x - r * 0.24f, coreCenter.y + r * 0.24f),
                        size = Size(r * 0.48f, r * 0.30f),
                        style = faceStroke
                    )
                }
            }
        }
    }
}
