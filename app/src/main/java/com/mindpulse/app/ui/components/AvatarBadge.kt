package com.mindpulse.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
    selected: Boolean = false
) {
    val borderColor = if (selected) {
        MindPulseTheme.colors.cobalt
    } else {
        avatarId.primaryColor.copy(alpha = 0.3f)
    }
    val borderWidth = if (selected) 2.5.dp else 1.dp

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(borderWidth, borderColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            drawRect(color = avatarId.containerColor)
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val r = this.size.minDimension * 0.28f
            val stroke = Stroke(
                width = this.size.minDimension * 0.075f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )

            when (avatarId) {
                AvatarId.ORBIT -> {
                    drawCircle(color = avatarId.primaryColor, radius = r * 1.15f, style = stroke)
                    drawCircle(color = avatarId.primaryColor, radius = r * 0.42f)
                    drawCircle(
                        color = avatarId.primaryColor,
                        radius = r * 0.2f,
                        center = Offset(cx + r * 0.85f, cy - r * 0.78f)
                    )
                }
                AvatarId.PRISM -> {
                    val path = Path().apply {
                        moveTo(cx, cy - r * 1.15f)
                        lineTo(cx + r * 1.05f, cy + r * 0.9f)
                        lineTo(cx - r * 1.05f, cy + r * 0.9f)
                        close()
                    }
                    drawPath(path, color = avatarId.primaryColor)
                    drawLine(
                        color = Color.White.copy(alpha = 0.75f),
                        start = Offset(cx, cy - r * 1.15f),
                        end = Offset(cx, cy + r * 0.9f),
                        strokeWidth = stroke.width * 0.6f
                    )
                }
                AvatarId.HEX -> {
                    val path = Path()
                    for (i in 0 until 6) {
                        val a = Math.toRadians((i * 60 - 90).toDouble())
                        val px = cx + (r * 1.1f * cos(a)).toFloat()
                        val py = cy + (r * 1.1f * sin(a)).toFloat()
                        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    path.close()
                    drawPath(path, color = avatarId.primaryColor, style = stroke)
                    drawCircle(color = avatarId.primaryColor, radius = r * 0.36f)
                }
                AvatarId.WAVE -> {
                    val p1 = Path().apply {
                        moveTo(cx - r * 1.1f, cy - r * 0.2f)
                        cubicTo(cx - r * 0.4f, cy - r * 0.9f, cx + r * 0.4f, cy + r * 0.5f, cx + r * 1.1f, cy - r * 0.2f)
                    }
                    val p2 = Path().apply {
                        moveTo(cx - r * 1.1f, cy + r * 0.4f)
                        cubicTo(cx - r * 0.4f, cy - r * 0.3f, cx + r * 0.4f, cy + r * 1.1f, cx + r * 1.1f, cy + r * 0.4f)
                    }
                    drawPath(p1, color = avatarId.primaryColor, style = stroke)
                    drawPath(p2, color = avatarId.primaryColor.copy(alpha = 0.65f), style = stroke)
                }
                AvatarId.SPARK -> {
                    val p = Path().apply {
                        moveTo(cx, cy - r * 1.2f)
                        lineTo(cx + r * 0.32f, cy - r * 0.32f)
                        lineTo(cx + r * 1.2f, cy)
                        lineTo(cx + r * 0.32f, cy + r * 0.32f)
                        lineTo(cx, cy + r * 1.2f)
                        lineTo(cx - r * 0.32f, cy + r * 0.32f)
                        lineTo(cx - r * 1.2f, cy)
                        lineTo(cx - r * 0.32f, cy - r * 0.32f)
                        close()
                    }
                    drawPath(p, color = avatarId.primaryColor)
                }
                AvatarId.LOTUS -> {
                    drawOval(
                        color = avatarId.primaryColor.copy(alpha = 0.7f),
                        topLeft = Offset(cx - r * 1.15f, cy - r * 0.35f),
                        size = Size(r * 1.3f, r * 0.9f)
                    )
                    drawOval(
                        color = avatarId.primaryColor.copy(alpha = 0.7f),
                        topLeft = Offset(cx - r * 0.15f, cy - r * 0.35f),
                        size = Size(r * 1.3f, r * 0.9f)
                    )
                    drawOval(
                        color = avatarId.primaryColor,
                        topLeft = Offset(cx - r * 0.45f, cy - r * 1.05f),
                        size = Size(r * 0.9f, r * 1.6f)
                    )
                }
                AvatarId.PULSE -> {
                    val ecg = Path().apply {
                        moveTo(cx - r * 1.2f, cy)
                        lineTo(cx - r * 0.55f, cy)
                        lineTo(cx - r * 0.25f, cy - r * 0.95f)
                        lineTo(cx + r * 0.2f, cy + r * 0.85f)
                        lineTo(cx + r * 0.55f, cy - r * 0.25f)
                        lineTo(cx + r * 1.2f, cy)
                    }
                    drawPath(ecg, color = avatarId.primaryColor, style = stroke)
                }
                AvatarId.MONOLITH -> {
                    drawRect(
                        color = avatarId.primaryColor,
                        topLeft = Offset(cx - r * 0.95f, cy - r * 0.95f),
                        size = Size(r * 0.82f, r * 1.9f)
                    )
                    drawRect(
                        color = avatarId.primaryColor.copy(alpha = 0.55f),
                        topLeft = Offset(cx + r * 0.12f, cy - r * 0.45f),
                        size = Size(r * 0.82f, r * 1.4f)
                    )
                }
            }
        }
    }
}
