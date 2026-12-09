package com.mindpulse.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindpulse.app.R
import com.mindpulse.app.domain.model.AvatarId
import com.mindpulse.app.domain.model.NeuroState
import com.mindpulse.app.ui.theme.MindPulseTheme
import com.mindpulse.app.ui.theme.tabular

@DrawableRes
fun NeuroState.toDrawableRes(): Int = when (this) {
    NeuroState.FRESH -> R.drawable.neurocore_fresh
    NeuroState.STRAINED -> R.drawable.neurocore_strained
    NeuroState.CRACKING -> R.drawable.neurocore_cracking
    NeuroState.FRIED -> R.drawable.neurocore_fried
}

@DrawableRes
fun AvatarId.toDrawableRes(): Int = when (this) {
    AvatarId.MOCHI -> R.drawable.avatar_mochi
    AvatarId.PIP -> R.drawable.avatar_pip
    AvatarId.BOBA -> R.drawable.avatar_boba
    AvatarId.KIBO -> R.drawable.avatar_kibo
    AvatarId.LUMI -> R.drawable.avatar_lumi
    AvatarId.NOVA -> R.drawable.avatar_nova
    AvatarId.ZUZU -> R.drawable.avatar_zuzu
    AvatarId.SORA -> R.drawable.avatar_sora
}

@Composable
fun MindPulseScreenBackdrop(
    @DrawableRes backgroundRes: Int,
    modifier: Modifier = Modifier,
    scrimAlpha: Float = 0f,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = MindPulseTheme.colors
    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(backgroundRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (scrimAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.canvas.copy(alpha = scrimAlpha))
            )
        }
        content()
    }
}

@Composable
fun TactileKeycapButton(
    text: String,
    @DrawableRes defaultBg: Int = R.drawable.btn_cobalt_default,
    @DrawableRes pressedBg: Int = defaultBg,
    textColor: Color = Color.White,
    enabled: Boolean = true,
    height: Dp = 56.dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "keycapScale"
    )
    val pressOffsetY by animateDpAsState(
        targetValue = if (isPressed && enabled) 2.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "keycapOffset"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.55f
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(if (isPressed && enabled) pressedBg else defaultBg),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize()
        )
        Text(
            text = text,
            color = textColor,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(horizontal = 18.dp)
                .offset(y = pressOffsetY)
        )
    }
}

@Composable
fun AnimatedSlotCounter(
    count: Int,
    suffix: String = "",
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = count,
        transitionSpec = {
            val dir = if (targetState >= initialState) 1 else -1
            (slideInVertically(tween(220)) { it * dir / 2 } + fadeIn(tween(180))) togetherWith
                (slideOutVertically(tween(180)) { -it * dir / 2 } + fadeOut(tween(140)))
        },
        modifier = modifier,
        label = "slotCounter"
    ) { animatedValue ->
        Text(
            text = if (suffix.isEmpty()) "$animatedValue" else "$animatedValue$suffix",
            style = style.tabular(),
            color = color,
            maxLines = 1
        )
    }
}
