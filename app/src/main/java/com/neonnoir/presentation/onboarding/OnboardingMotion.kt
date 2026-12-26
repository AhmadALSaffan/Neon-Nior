package com.neonnoir.presentation.onboarding

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp

// A page's clock. Read it through [past] or [value] so a scene redraws only when something it shows changes.
@Stable
internal class Timeline(private val time: State<Float>) {

    // True once the clock passes this moment
    @Composable
    fun past(ms: Float): Boolean = remember(ms) { derivedStateOf { time.value >= ms } }.value

    // Any value worked out from the clock, updated only when the result differs
    @Composable
    fun <T> value(calculate: (Float) -> T): T = remember { derivedStateOf { calculate(time.value) } }.value
}

// Runs a clock while the page is current; replays on return and jumps to the end when animations are off
@Composable
internal fun rememberTimeline(active: Boolean, durationMs: Int): Timeline {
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
    return remember { Timeline(time.asState()) }
}

// Springs from 0 to 1 calmly once shown turns true, and back when the timeline restarts
@Composable
internal fun appear(shown: Boolean): State<Float> = animateFloatAsState(
    targetValue = if (shown) 1f else 0f,
    animationSpec = spring(dampingRatio = 0.9f, stiffness = 260f),
    label = "appear"
)

// Springs from 0 to 1 with a small overshoot, for badges and buttons
@Composable
internal fun pop(shown: Boolean): State<Float> = animateFloatAsState(
    targetValue = if (shown) 1f else 0f,
    animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow),
    label = "pop"
)

// Fades and rises into place as progress goes from 0 to 1
@Composable
internal fun Modifier.rise(progress: State<Float>): Modifier {
    val distance = with(LocalDensity.current) { 20.dp.toPx() }
    return graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        translationY = (1f - progress.value) * distance
    }
}

// Blinks a typing caret about twice a second along the timeline
internal fun caretOn(time: Float): Boolean = (time / 450f).toInt() % 2 == 0

// Returns how many characters of the text are typed at this point in the timeline
internal fun typedCount(text: String, time: Float, startMs: Float, msPerChar: Float): Int =
    ((time - startMs) / msPerChar).toInt().coerceIn(0, text.length)
