package com.mindpulse.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mindpulse.app.domain.model.NeuroState
import com.mindpulse.app.ui.theme.MindPulseTheme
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
    val density = LocalDensity.current
    val infiniteTransition = rememberInfiniteTransition(label = "neuroCoreAnim")

    var poked by remember { mutableStateOf(false) }
    LaunchedEffect(poked) {
        if (poked) {
            delay(260L)
            poked = false
        }
    }

    val pokeScaleX by animateFloatAsState(
        targetValue = if (poked) 1.09f else 1f,
        animationSpec = spring(
            dampingRatio = 0.45f,
            stiffness = 400f
        ),
        label = "pokeScaleX"
    )
    val pokeScaleY by animateFloatAsState(
        targetValue = if (poked) 0.91f else 1f,
        animationSpec = spring(
            dampingRatio = 0.45f,
            stiffness = 400f
        ),
        label = "pokeScaleY"
    )
    val pokeTilt by animateFloatAsState(
        targetValue = if (poked) -6f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pokeTilt"
    )

    val floatDurationMs = when (state) {
        NeuroState.FRESH -> 2600
        NeuroState.STRAINED -> 3200
        NeuroState.CRACKING -> 2400
        NeuroState.FRIED -> 3600
    }
    val floatAmpDp = when (state) {
        NeuroState.FRESH -> 4f
        NeuroState.STRAINED -> 3f
        NeuroState.CRACKING -> 2f
        NeuroState.FRIED -> 1.5f
    }

    val floatUnit by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = floatDurationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floatUnit"
    )

    val shiverOffsetDp by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 3500
                0f at 0
                0f at 2900
                -2.2f at 2960
                2.2f at 3020
                -1.8f at 3080
                1.4f at 3140
                0f at 3220
                0f at 3500
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "shiver"
    )

    val auraPulse by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "auraPulse"
    )

    val stateColor = colors.colorFor(state)
    val floatPx = with(density) { (floatUnit * floatAmpDp).dp.toPx() }
    val shiverPx = with(density) { shiverOffsetDp.dp.toPx() }

    val baseMod = modifier
        .size(size)
        .let { m ->
            if (interactive) {
                m.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    poked = true
                }
            } else m
        }

    Box(modifier = baseMod, contentAlignment = Alignment.Center) {
        // GPU-composited radial glow halo
        Box(
            modifier = Modifier
                .fillMaxSize(0.86f)
                .graphicsLayer {
                    val s = 0.94f + auraPulse * 0.12f
                    scaleX = s
                    scaleY = s
                    alpha = auraPulse
                }
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            stateColor.copy(alpha = 0.38f),
                            stateColor.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
        )

        AnimatedContent(
            targetState = state,
            transitionSpec = {
                (fadeIn(tween(260)) + scaleIn(
                    initialScale = 0.90f,
                    animationSpec = spring(dampingRatio = 0.7f)
                )) togetherWith (fadeOut(tween(180)) + scaleOut(targetScale = 1.05f))
            },
            label = "neuroAssetSwap"
        ) { targetState ->
            Image(
                painter = painterResource(targetState.toDrawableRes()),
                contentDescription = targetState.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = floatPx
                        translationX = if (targetState == NeuroState.CRACKING) shiverPx else 0f
                        rotationZ = pokeTilt + when (targetState) {
                            NeuroState.STRAINED -> floatUnit * 2.5f
                            NeuroState.CRACKING -> shiverOffsetDp * 0.6f
                            else -> 0f
                        }
                        scaleX = pokeScaleX
                        scaleY = pokeScaleY
                    }
            )
        }
    }
}
