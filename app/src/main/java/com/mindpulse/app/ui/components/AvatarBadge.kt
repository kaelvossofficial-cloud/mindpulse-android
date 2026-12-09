package com.mindpulse.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mindpulse.app.domain.model.AvatarId
import com.mindpulse.app.ui.theme.MindPulseTheme

@Composable
fun AvatarBadge(
    avatarId: AvatarId,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    selected: Boolean = false,
    animated: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val density = LocalDensity.current
    val borderColor = if (selected) {
        MindPulseTheme.colors.cobalt
    } else {
        avatarId.primaryColor.copy(alpha = 0.35f)
    }
    val borderWidth = if (selected) 2.5.dp else 1.dp

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.91f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "avatarPress"
    )

    val bobOffsetDp = if (animated) {
        val transition = rememberInfiniteTransition(label = "avatarBob_${avatarId.name}")
        transition.animateFloat(
            initialValue = -2.2f,
            targetValue = 2.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 2200 + (avatarId.ordinal * 180),
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bobDp"
        ).value
    } else {
        0f
    }

    val bobPx = with(density) { bobOffsetDp.dp.toPx() }

    val boxMod = modifier
        .size(size)
        .graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        }
        .clip(CircleShape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    avatarId.containerColor,
                    avatarId.secondaryColor.copy(alpha = 0.24f)
                )
            )
        )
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
        Image(
            painter = painterResource(avatarId.toDrawableRes()),
            contentDescription = avatarId.displayName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(size * 0.08f)
                .graphicsLayer {
                    translationY = bobPx
                }
        )
    }
}
