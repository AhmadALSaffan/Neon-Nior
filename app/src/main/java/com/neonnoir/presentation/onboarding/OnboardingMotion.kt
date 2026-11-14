package com.neonnoir.presentation.onboarding

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp

// Returns milliseconds since the page became current; replays on return and jumps to the end when animations are off
@Composable
internal fun rememberTimeline(active: Boolean, durationMs: Int): Float {
    val staticFrame = LocalInspectionMode.current || !ValueAnimator.areAnimatorsEnabled()
    val time = remember { Animatable(if (staticFrame) durationMs.toFloat() else 0f) }
    LaunchedEffect(active, staticFrame) {
        if (staticFrame) {
            time.snapTo(durationMs.toFloat())
        } else if (active) {
            time.snapTo(0f)
            time.animateTo(durationMs.toFloat(), tween(durationMs, easing = LinearEasing))
        } else {
            time.snapTo(0f)
        }
    }
    return time.value
}

// Springs from 0 to 1 calmly once shown turns true, and back when the timeline restarts
@Composable
internal fun appear(shown: Boolean): Float {
    val value by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow),
        label = "appear"
    )
    return value
}

// Springs from 0 to 1 with a small overshoot, for badges and buttons
@Composable
internal fun pop(shown: Boolean): Float {
    val value by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
        label = "pop"
    )
    return value
}

// Fades and rises into place as progress goes from 0 to 1
@Composable
internal fun Modifier.rise(progress: Float): Modifier {
    val distance = with(LocalDensity.current) { 16.dp.toPx() }
    return graphicsLayer {
        alpha = progress.coerceIn(0f, 1f)
        translationY = (1f - progress) * distance
    }
}

// Blinks a typing caret about twice a second along the timeline
internal fun caretOn(time: Float): Boolean = (time / 450f).toInt() % 2 == 0

// Returns how many characters of the text are typed at this point in the timeline
internal fun typedCount(text: String, time: Float, startMs: Float, msPerChar: Float): Int =
    ((time - startMs) / msPerChar).toInt().coerceIn(0, text.length)
