package com.mindpulse.app.ui.components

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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mindpulse.app.domain.model.AvatarId
import com.mindpulse.app.ui.theme.MindPulseTheme
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AvatarBadge(
    avatarId: AvatarId,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    selected: Boolean = false,
    animated: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val borderColor = if (selected) {
        MindPulseTheme.colors.cobalt
    } else {
        avatarId.primaryColor.copy(alpha = 0.35f)
    }
    val borderWidth = if (selected) 2.5.dp else 1.dp

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "avatarPress"
    )

    val phaseOffset = (avatarId.ordinal * 320)
    val bobFactor: Float
    val blinkOpenness: Float
    val accentPulse: Float

    if (animated) {
        val transition = rememberInfiniteTransition(label = "avatar_${avatarId.name}")
        bobFactor = transition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 1900 + (avatarId.ordinal % 3) * 240,
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bob"
        ).value

        blinkOpenness = transition.animateFloat(
            initialValue = 1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = 3600 + phaseOffset
                    1f at 0
                    1f at 3100 + phaseOffset
                    0.12f at 3210 + phaseOffset
                    1f at 3340 + phaseOffset
                    1f at 3600 + phaseOffset
                },
                repeatMode = RepeatMode.Restart
            ),
            label = "blink"
        ).value

        accentPulse = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "accentPulse"
        ).value
    } else {
        bobFactor = 0f
        blinkOpenness = 1f
        accentPulse = 0.5f
    }

    val boxMod = modifier
        .size(size)
        .graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        }
        .clip(CircleShape)
        .border(borderWidth, borderColor, CircleShape)
        .let { m ->
            if (onClick != null) {
                m.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                )
            } else m
        }

    Box(modifier = boxMod, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f + bobFactor * (h * 0.032f)
            val r = this.size.minDimension * 0.30f

            // Soft layered Neo-Swiss backdrop gradient
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        avatarId.containerColor,
                        avatarId.secondaryColor.copy(alpha = 0.25f)
                    )
                )
            )

            // Subtle shimmering sparkle dot in corner
            val sparkleR = w * (0.025f + accentPulse * 0.015f)
            drawCircle(
                color = avatarId.primaryColor.copy(alpha = 0.22f + accentPulse * 0.28f),
                radius = sparkleR,
                center = Offset(w * 0.20f, h * 0.22f)
            )

            when (avatarId) {
                AvatarId.MOCHI -> drawMochi(cx, cy, r, bobFactor, blinkOpenness, accentPulse, avatarId)
                AvatarId.PIP -> drawPip(cx, cy, r, bobFactor, blinkOpenness, avatarId)
                AvatarId.BOBA -> drawBoba(cx, cy, r, blinkOpenness, accentPulse, avatarId)
                AvatarId.KIBO -> drawKibo(cx, cy, r, bobFactor, blinkOpenness, accentPulse, avatarId)
                AvatarId.LUMI -> drawLumi(cx, cy, r, blinkOpenness, accentPulse, avatarId)
                AvatarId.NOVA -> drawNova(cx, cy, r, bobFactor, blinkOpenness, accentPulse, avatarId)
                AvatarId.ZUZU -> drawZuzu(cx, cy, r, bobFactor, blinkOpenness, avatarId)
                AvatarId.SORA -> drawSora(cx, cy, r, blinkOpenness, accentPulse, avatarId)
            }
        }
    }
}

private fun DrawScope.drawMochi(
    cx: Float,
    cy: Float,
    r: Float,
    bob: Float,
    blink: Float,
    pulse: Float,
    avatar: AvatarId
) {
    val ink = Color(0xFF111827)
    // Plump cloud silhouette
    drawCircle(color = avatar.primaryColor, radius = r * 0.92f, center = Offset(cx, cy + r * 0.1f))
    drawCircle(color = avatar.primaryColor, radius = r * 0.62f, center = Offset(cx - r * 0.52f, cy + r * 0.18f))
    drawCircle(color = avatar.primaryColor, radius = r * 0.62f, center = Offset(cx + r * 0.52f, cy + r * 0.18f))
    // Floating sprout orb on top
    drawCircle(
        color = avatar.secondaryColor,
        radius = r * (0.24f + pulse * 0.04f),
        center = Offset(cx + bob * r * 0.08f, cy - r * 0.98f)
    )
    // Glossy highlight
    drawOval(
        color = Color.White.copy(alpha = 0.28f),
        topLeft = Offset(cx - r * 0.45f, cy - r * 0.56f),
        size = Size(r * 0.55f, r * 0.24f)
    )
    drawCuteFace(cx, cy + r * 0.12f, r * 0.85f, blink, ink, blushColor = Color(0xFFFCA5A5))
}

private fun DrawScope.drawPip(
    cx: Float,
    cy: Float,
    r: Float,
    bob: Float,
    blink: Float,
    avatar: AvatarId
) {
    val ink = Color(0xFF111827)
    // Fox ears with gentle wiggle
    rotate(degrees = bob * 4f, pivot = Offset(cx, cy)) {
        val leftEar = Path().apply {
            moveTo(cx - r * 0.82f, cy - r * 0.2f)
            lineTo(cx - r * 0.92f, cy - r * 1.05f)
            lineTo(cx - r * 0.25f, cy - r * 0.68f)
            close()
        }
        val rightEar = Path().apply {
            moveTo(cx + r * 0.82f, cy - r * 0.2f)
            lineTo(cx + r * 0.92f, cy - r * 1.05f)
            lineTo(cx + r * 0.25f, cy - r * 0.68f)
            close()
        }
        drawPath(leftEar, color = avatar.primaryColor)
        drawPath(rightEar, color = avatar.primaryColor)

        // Swaying leaf sprout
        drawLine(
            color = Color(0xFF10B981),
            start = Offset(cx, cy - r * 0.72f),
            end = Offset(cx + bob * r * 0.12f, cy - r * 1.18f),
            strokeWidth = r * 0.11f,
            cap = StrokeCap.Round
        )
        drawOval(
            color = Color(0xFF34D399),
            topLeft = Offset(cx + bob * r * 0.12f, cy - r * 1.32f),
            size = Size(r * 0.44f, r * 0.26f)
        )
    }
    // Rounded fox head
    drawOval(
        color = avatar.primaryColor,
        topLeft = Offset(cx - r * 0.96f, cy - r * 0.72f),
        size = Size(r * 1.92f, r * 1.56f)
    )
    // Cream cheek snout
    drawOval(
        color = Color(0xFFFFF7ED),
        topLeft = Offset(cx - r * 0.62f, cy + r * 0.05f),
        size = Size(r * 1.24f, r * 0.68f)
    )
    drawCuteFace(cx, cy + r * 0.08f, r * 0.85f, blink, ink, blushColor = Color(0xFFFDA4AF))
}

private fun DrawScope.drawBoba(
    cx: Float,
    cy: Float,
    r: Float,
    blink: Float,
    pulse: Float,
    avatar: AvatarId
) {
    val ink = Color(0xFF111827)
    // Round bear ears
    drawCircle(color = avatar.primaryColor, radius = r * 0.38f, center = Offset(cx - r * 0.68f, cy - r * 0.64f))
    drawCircle(color = avatar.primaryColor, radius = r * 0.38f, center = Offset(cx + r * 0.68f, cy - r * 0.64f))
    drawCircle(color = avatar.secondaryColor, radius = r * 0.20f, center = Offset(cx - r * 0.68f, cy - r * 0.64f))
    drawCircle(color = avatar.secondaryColor, radius = r * 0.20f, center = Offset(cx + r * 0.68f, cy - r * 0.64f))

    // Bear head
    drawCircle(color = avatar.primaryColor, radius = r * 0.92f, center = Offset(cx, cy + r * 0.06f))
    // Cream muzzle
    drawOval(
        color = Color(0xFFFAF5FF),
        topLeft = Offset(cx - r * 0.42f, cy + r * 0.08f),
        size = Size(r * 0.84f, r * 0.56f)
    )
    drawCuteFace(cx, cy + r * 0.04f, r * 0.85f, blink, ink, blushColor = Color(0xFFF9A8D4))
    // Subtle pulse halo dot
    drawCircle(
        color = Color.White.copy(alpha = 0.5f + pulse * 0.3f),
        radius = r * 0.10f,
        center = Offset(cx - r * 0.36f, cy - r * 0.45f)
    )
}

private fun DrawScope.drawKibo(
    cx: Float,
    cy: Float,
    r: Float,
    bob: Float,
    blink: Float,
    pulse: Float,
    avatar: AvatarId
) {
    // Antenna
    drawLine(
        color = avatar.primaryColor,
        start = Offset(cx, cy - r * 0.72f),
        end = Offset(cx + bob * r * 0.1f, cy - r * 1.15f),
        strokeWidth = r * 0.13f,
        cap = StrokeCap.Round
    )
    drawCircle(
        color = Color(0xFF10B981).copy(alpha = 0.7f + pulse * 0.3f),
        radius = r * 0.19f,
        center = Offset(cx + bob * r * 0.1f, cy - r * 1.20f)
    )
    // Rounded robot chassis
    drawRoundRect(
        color = avatar.primaryColor,
        topLeft = Offset(cx - r * 0.94f, cy - r * 0.72f),
        size = Size(r * 1.88f, r * 1.54f),
        cornerRadius = CornerRadius(r * 0.52f, r * 0.52f)
    )
    // Dark LED visor
    drawRoundRect(
        color = Color(0xFF0F172A),
        topLeft = Offset(cx - r * 0.72f, cy - r * 0.38f),
        size = Size(r * 1.44f, r * 0.86f),
        cornerRadius = CornerRadius(r * 0.32f, r * 0.32f)
    )
    // Glowing animated visor eyes
    val eyeColor = Color(0xFF60A5FA)
    val eyeH = (r * 0.24f) * blink
    drawOval(
        color = eyeColor,
        topLeft = Offset(cx - r * 0.45f, cy - eyeH * 0.5f),
        size = Size(r * 0.28f, eyeH.coerceAtLeast(r * 0.06f))
    )
    drawOval(
        color = eyeColor,
        topLeft = Offset(cx + r * 0.17f, cy - eyeH * 0.5f),
        size = Size(r * 0.28f, eyeH.coerceAtLeast(r * 0.06f))
    )
    // Mini LED smile
    drawArc(
        color = Color(0xFF34D399),
        startAngle = 20f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(cx - r * 0.22f, cy + r * 0.06f),
        size = Size(r * 0.44f, r * 0.24f),
        style = Stroke(width = r * 0.09f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawLumi(
    cx: Float,
    cy: Float,
    r: Float,
    blink: Float,
    pulse: Float,
    avatar: AvatarId
) {
    val ink = Color(0xFF111827)
    // Owl ear tufts
    val tufts = Path().apply {
        moveTo(cx - r * 0.85f, cy - r * 0.3f)
        lineTo(cx - r * 0.95f, cy - r * 0.96f)
        lineTo(cx - r * 0.28f, cy - r * 0.65f)
        moveTo(cx + r * 0.85f, cy - r * 0.3f)
        lineTo(cx + r * 0.95f, cy - r * 0.96f)
        lineTo(cx + r * 0.28f, cy - r * 0.65f)
    }
    drawPath(tufts, color = avatar.primaryColor)
    drawCircle(color = avatar.primaryColor, radius = r * 0.90f, center = Offset(cx, cy + r * 0.06f))
    // Eye rings
    drawCircle(color = Color.White, radius = r * 0.34f, center = Offset(cx - r * 0.34f, cy))
    drawCircle(color = Color.White, radius = r * 0.34f, center = Offset(cx + r * 0.34f, cy))
    // Forehead crystal diamond
    val gem = Path().apply {
        moveTo(cx, cy - r * 0.62f)
        lineTo(cx + r * 0.14f, cy - r * 0.44f)
        lineTo(cx, cy - r * 0.26f)
        lineTo(cx - r * 0.14f, cy - r * 0.44f)
        close()
    }
    drawPath(gem, color = avatar.secondaryColor.copy(alpha = 0.7f + pulse * 0.3f))
    // Pupils
    val pupilH = (r * 0.24f) * blink
    drawOval(
        color = ink,
        topLeft = Offset(cx - r * 0.44f, cy - pupilH * 0.5f),
        size = Size(r * 0.20f, pupilH.coerceAtLeast(r * 0.05f))
    )
    drawOval(
        color = ink,
        topLeft = Offset(cx + r * 0.24f, cy - pupilH * 0.5f),
        size = Size(r * 0.20f, pupilH.coerceAtLeast(r * 0.05f))
    )
    // Cute amber beak
    val beak = Path().apply {
        moveTo(cx - r * 0.12f, cy + r * 0.16f)
        lineTo(cx + r * 0.12f, cy + r * 0.16f)
        lineTo(cx, cy + r * 0.34f)
        close()
    }
    drawPath(beak, color = Color(0xFFF59E0B))
}

private fun DrawScope.drawNova(
    cx: Float,
    cy: Float,
    r: Float,
    bob: Float,
    blink: Float,
    pulse: Float,
    avatar: AvatarId
) {
    val ink = Color(0xFF111827)
    // Orbiting tilt ring
    rotate(degrees = -18f + bob * 5f, pivot = Offset(cx, cy)) {
        drawOval(
            color = avatar.primaryColor.copy(alpha = 0.45f),
            topLeft = Offset(cx - r * 1.25f, cy - r * 0.32f),
            size = Size(r * 2.50f, r * 0.64f),
            style = Stroke(width = r * 0.11f)
        )
    }
    // Star/sun rounded body
    drawCircle(color = avatar.primaryColor, radius = r * 0.88f, center = Offset(cx, cy))
    drawCircle(color = avatar.secondaryColor.copy(alpha = 0.45f), radius = r * 0.72f, center = Offset(cx - r * 0.08f, cy - r * 0.10f))
    // Twinkling side star
    val starCx = cx + r * 0.95f
    val starCy = cy - r * (0.72f + pulse * 0.12f)
    drawCircle(color = avatar.primaryColor, radius = r * (0.12f + pulse * 0.05f), center = Offset(starCx, starCy))
    drawCuteFace(cx, cy + r * 0.04f, r * 0.85f, blink, ink, blushColor = Color(0xFFFB7185))
}

private fun DrawScope.drawZuzu(
    cx: Float,
    cy: Float,
    r: Float,
    bob: Float,
    blink: Float,
    avatar: AvatarId
) {
    val ink = Color(0xFF111827)
    // Cat ears
    val leftEar = Path().apply {
        moveTo(cx - r * 0.80f, cy - r * 0.25f)
        lineTo(cx - r * 0.85f, cy - r * 1.02f)
        lineTo(cx - r * 0.20f, cy - r * 0.72f)
        close()
    }
    val rightEar = Path().apply {
        moveTo(cx + r * 0.80f, cy - r * 0.25f)
        lineTo(cx + r * 0.85f, cy - r * 1.02f)
        lineTo(cx + r * 0.20f, cy - r * 0.72f)
        close()
    }
    drawPath(leftEar, color = avatar.primaryColor)
    drawPath(rightEar, color = avatar.primaryColor)
    drawCircle(color = avatar.primaryColor, radius = r * 0.90f, center = Offset(cx, cy + r * 0.08f))
    // Wiggling whiskers
    val wShift = bob * r * 0.06f
    listOf(-1f, 1f).forEach { dir ->
        drawLine(
            color = ink.copy(alpha = 0.65f),
            start = Offset(cx + dir * r * 0.56f, cy + r * 0.10f),
            end = Offset(cx + dir * r * 1.08f, cy + r * 0.02f + wShift),
            strokeWidth = r * 0.07f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = ink.copy(alpha = 0.65f),
            start = Offset(cx + dir * r * 0.56f, cy + r * 0.26f),
            end = Offset(cx + dir * r * 1.06f, cy + r * 0.34f - wShift),
            strokeWidth = r * 0.07f,
            cap = StrokeCap.Round
        )
    }
    drawCuteFace(cx, cy + r * 0.06f, r * 0.82f, blink, ink, blushColor = Color(0xFFFED7AA), isCatMouth = true)
}

private fun DrawScope.drawSora(
    cx: Float,
    cy: Float,
    r: Float,
    blink: Float,
    pulse: Float,
    avatar: AvatarId
) {
    val ink = Color(0xFF111827)
    // Panda ears
    drawCircle(color = avatar.primaryColor, radius = r * 0.36f, center = Offset(cx - r * 0.68f, cy - r * 0.66f))
    drawCircle(color = avatar.primaryColor, radius = r * 0.36f, center = Offset(cx + r * 0.68f, cy - r * 0.66f))
    // Crisp white panda face
    drawCircle(color = Color.White, radius = r * 0.92f, center = Offset(cx, cy + r * 0.06f))
    drawCircle(color = avatar.primaryColor, radius = r * 0.92f, center = Offset(cx, cy + r * 0.06f), style = Stroke(width = r * 0.08f))
    // Panda eye patches
    drawOval(
        color = avatar.primaryColor,
        topLeft = Offset(cx - r * 0.60f, cy - r * 0.22f),
        size = Size(r * 0.44f, r * 0.46f)
    )
    drawOval(
        color = avatar.primaryColor,
        topLeft = Offset(cx + r * 0.16f, cy - r * 0.22f),
        size = Size(r * 0.44f, r * 0.46f)
    )
    // White twinkling eyes inside patches
    val eyeH = (r * 0.18f) * blink
    drawOval(
        color = Color.White,
        topLeft = Offset(cx - r * 0.46f, cy - eyeH * 0.5f),
        size = Size(r * 0.18f, eyeH.coerceAtLeast(r * 0.05f))
    )
    drawOval(
        color = Color.White,
        topLeft = Offset(cx + r * 0.28f, cy - eyeH * 0.5f),
        size = Size(r * 0.18f, eyeH.coerceAtLeast(r * 0.05f))
    )
    // Rosy cheeks + calm smile
    drawCircle(color = Color(0xFFFDA4AF).copy(alpha = 0.55f + pulse * 0.25f), radius = r * 0.14f, center = Offset(cx - r * 0.56f, cy + r * 0.32f))
    drawCircle(color = Color(0xFFFDA4AF).copy(alpha = 0.55f + pulse * 0.25f), radius = r * 0.14f, center = Offset(cx + r * 0.56f, cy + r * 0.32f))
    drawArc(
        color = ink,
        startAngle = 15f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(cx - r * 0.22f, cy + r * 0.20f),
        size = Size(r * 0.44f, r * 0.26f),
        style = Stroke(width = r * 0.09f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawCuteFace(
    cx: Float,
    cy: Float,
    r: Float,
    blinkOpenness: Float,
    ink: Color,
    blushColor: Color,
    isCatMouth: Boolean = false
) {
    val eyeDx = r * 0.36f
    val eyeY = cy - r * 0.08f
    val eyeR = r * 0.14f
    val eyeH = (eyeR * 2f) * blinkOpenness

    // Expressive blinking eyes with specular glint
    drawOval(
        color = ink,
        topLeft = Offset(cx - eyeDx - eyeR, eyeY - eyeH * 0.5f),
        size = Size(eyeR * 2f, eyeH.coerceAtLeast(r * 0.05f))
    )
    drawOval(
        color = ink,
        topLeft = Offset(cx + eyeDx - eyeR, eyeY - eyeH * 0.5f),
        size = Size(eyeR * 2f, eyeH.coerceAtLeast(r * 0.05f))
    )
    if (blinkOpenness > 0.55f) {
        drawCircle(
            color = Color.White,
            radius = eyeR * 0.38f,
            center = Offset(cx - eyeDx - eyeR * 0.25f, eyeY - eyeR * 0.25f)
        )
        drawCircle(
            color = Color.White,
            radius = eyeR * 0.38f,
            center = Offset(cx + eyeDx - eyeR * 0.25f, eyeY - eyeR * 0.25f)
        )
    }

    // Rosy cheeks
    drawOval(
        color = blushColor.copy(alpha = 0.65f),
        topLeft = Offset(cx - eyeDx - r * 0.22f, eyeY + r * 0.18f),
        size = Size(r * 0.26f, r * 0.15f)
    )
    drawOval(
        color = blushColor.copy(alpha = 0.65f),
        topLeft = Offset(cx + eyeDx - r * 0.04f, eyeY + r * 0.18f),
        size = Size(r * 0.26f, r * 0.15f)
    )

    // Mouth
    val mouthStroke = Stroke(width = r * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    if (isCatMouth) {
        val catMouth = Path().apply {
            moveTo(cx - r * 0.22f, cy + r * 0.18f)
            quadraticTo(cx - r * 0.11f, cy + r * 0.32f, cx, cy + r * 0.18f)
            quadraticTo(cx + r * 0.11f, cy + r * 0.32f, cx + r * 0.22f, cy + r * 0.18f)
        }
        drawPath(catMouth, color = ink, style = mouthStroke)
    } else {
        drawArc(
            color = ink,
            startAngle = 15f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(cx - r * 0.22f, cy + r * 0.06f),
            size = Size(r * 0.44f, r * 0.26f),
            style = mouthStroke
        )
    }
}
