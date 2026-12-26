package com.neonnoir.presentation.common.motion

import android.animation.ValueAnimator
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import android.widget.TextView
import androidx.annotation.AnimRes
import androidx.core.view.animation.PathInterpolatorCompat
import androidx.core.view.children
import androidx.core.view.doOnAttach
import androidx.core.view.doOnDetach
import androidx.core.view.isVisible
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import androidx.recyclerview.widget.RecyclerView
import com.neonnoir.R

// The app's motion vocabulary: one set of curves, durations and moves shared by every screen
object Motion {

    // Leaves fast and settles softly; for anything arriving
    val EaseOut = PathInterpolatorCompat.create(0.23f, 1f, 0.32f, 1f)

    // Speeds up, then slows down; for things already on screen
    val EaseInOut = PathInterpolatorCompat.create(0.77f, 0f, 0.175f, 1f)

    const val QUICK = 160L
    const val STANDARD = 260L
    const val SCREEN = 380L
    const val STAGGER = 45L

    // False when the user turned animations off in system settings
    val on: Boolean get() = ValueAnimator.areAnimatorsEnabled()
}

// Fades and lifts this view into place
fun View.riseIn(delay: Long = 0, distanceDp: Int = 18) {
    animate().cancel()
    isVisible = true
    if (!Motion.on) { alpha = 1f; translationY = 0f; return }
    alpha = 0f
    translationY = distanceDp * resources.displayMetrics.density
    animate().alpha(1f).translationY(0f).setStartDelay(delay).setDuration(Motion.SCREEN)
        .setInterpolator(Motion.EaseOut).withEndAction(null).start()
}

// Lifts the visible children in one after another
fun ViewGroup.riseInChildren(startDelay: Long = 0, step: Long = Motion.STAGGER) {
    children.filter { it.isVisible }.forEachIndexed { i, child -> child.riseIn(startDelay + (i * step).coerceAtMost(360)) }
}

// Shows or hides with a short fade; safe to call again while it is still running
fun View.fadeTo(visible: Boolean, duration: Long = Motion.QUICK) {
    if (visible == isVisible && alpha == 1f) return
    animate().cancel()
    if (!Motion.on) { isVisible = visible; alpha = 1f; return }
    if (visible) {
        if (!isVisible) { alpha = 0f; isVisible = true }
        animate().alpha(1f).setStartDelay(0).setDuration(duration).setInterpolator(Motion.EaseOut).withEndAction(null).start()
    } else {
        animate().alpha(0f).setStartDelay(0).setDuration(duration).setInterpolator(Motion.EaseOut)
            .withEndAction { isVisible = false; alpha = 1f }.start()
    }
}

// Springs this view back to its own size from slightly larger or smaller, to mark a change
fun View.pop(from: Float = 0.82f) {
    if (!Motion.on) return
    listOf(DynamicAnimation.SCALE_X, DynamicAnimation.SCALE_Y).forEach { property ->
        SpringAnimation(this, property, 1f).apply {
            spring.dampingRatio = 0.48f
            spring.stiffness = SpringForce.STIFFNESS_MEDIUM
            setStartValue(from)
            start()
        }
    }
}

// Shakes sideways once to say "that didn't work"
fun View.shake() {
    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    if (!Motion.on) return
    SpringAnimation(this, DynamicAnimation.TRANSLATION_X, 0f).apply {
        spring.dampingRatio = 0.22f
        spring.stiffness = 1400f
        setStartVelocity(1700f * resources.displayMetrics.density / 2.6f)
        start()
    }
}

// Spins an icon a full turn, used by the dice
fun View.roll() {
    if (!Motion.on) return
    animate().cancel()
    rotation = 0f
    animate().rotation(360f).setStartDelay(0).setDuration(520).setInterpolator(Motion.EaseOut).withEndAction { rotation = 0f }.start()
}

// Counts a number up to its value; keeps the final text exactly as given
fun TextView.countTo(value: Float, format: (Float) -> String) {
    (getTag(R.id.tag_counter) as? ValueAnimator)?.cancel()
    val start = getTag(R.id.tag_counter_value) as? Float ?: 0f
    setTag(R.id.tag_counter_value, value)
    if (!Motion.on || start == value) { text = format(value); return }
    val animator = ValueAnimator.ofFloat(start, value).apply {
        duration = 700
        interpolator = Motion.EaseOut
        addUpdateListener { text = format(it.animatedValue as Float) }
    }
    setTag(R.id.tag_counter, animator)
    animator.start()
}

// Plays a staggered entrance on the rows currently in the list
fun RecyclerView.stagger(@AnimRes animation: Int = R.anim.stagger_rise) {
    if (!Motion.on) return
    layoutAnimation = AnimationUtils.loadLayoutAnimation(context, animation)
    scheduleLayoutAnimation()
}

// Fades a loading placeholder up and down while it is on screen
fun View.breathe() {
    if (!Motion.on || getTag(R.id.tag_counter) != null) return
    val animator = ValueAnimator.ofFloat(1f, 0.45f).apply {
        duration = 900
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.REVERSE
        addUpdateListener { alpha = it.animatedValue as Float }
    }
    setTag(R.id.tag_counter, animator)
    doOnAttach { animator.start(); it.doOnDetach { animator.cancel() } }
}

// Stops the loading pulse
fun View.stopBreathing() {
    (getTag(R.id.tag_counter) as? ValueAnimator)?.cancel()
    setTag(R.id.tag_counter, null)
    alpha = 1f
}
