package com.neonnoir.presentation.common.views

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.neonnoir.R
import com.neonnoir.presentation.common.motion.Motion
import java.util.Locale

// An IMDb score as a ring that fills while the number counts up
class ScoreDial @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val track = stroke(ContextCompat.getColor(context, R.color.glass_strong))
    private val arc = stroke(ContextCompat.getColor(context, R.color.primary))
    private val number = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.on_surface)
        typeface = ResourcesCompat.getFont(context, R.font.sofia_cond_bold)
        textAlign = Paint.Align.CENTER
    }
    private var shown = 0f
    private var animator: ValueAnimator? = null

    private fun stroke(c: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4 * density
        strokeCap = Paint.Cap.ROUND
        color = c
    }

    // Fills to a score out of ten; zero means there is no score
    fun setScore(score: Float) {
        contentDescription = if (score > 0f) String.format(Locale.US, "%.1f out of 10", score) else "No rating"
        animator?.cancel()
        if (!Motion.on || score <= 0f) { shown = score; invalidate(); return }
        animator = ValueAnimator.ofFloat(0f, score).apply {
            startDelay = 180
            duration = 900
            interpolator = Motion.EaseOut
            addUpdateListener { shown = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val inset = track.strokeWidth / 2 + density
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawArc(inset, inset, w - inset, h - inset, 135f, 270f, false, track)
        if (shown > 0f) canvas.drawArc(inset, inset, w - inset, h - inset, 135f, 27f * shown, false, arc)
        number.textSize = h * 0.42f
        val text = if (shown > 0f) String.format(Locale.US, "%.1f", shown) else "–"
        canvas.drawText(text, w / 2, h / 2 - (number.ascent() + number.descent()) / 2, number)
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }
}

// A thin bar that grows to a share of its width
class MeterView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.glass_strong) }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.primary) }
    private var shown = 0f
    private var target = 0f
    private var animator: ValueAnimator? = null

    var barColor: Int
        get() = fill.color
        set(value) { fill.color = value; invalidate() }

    // Grows or shrinks to a fraction from 0 to 1
    fun setFraction(fraction: Float, delay: Long = 0) {
        if (fraction == target) return
        target = fraction
        animator?.cancel()
        if (!Motion.on) { shown = fraction; invalidate(); return }
        animator = ValueAnimator.ofFloat(shown, fraction).apply {
            startDelay = delay
            duration = 720
            interpolator = Motion.EaseOut
            addUpdateListener { shown = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()
        val w = width.toFloat()
        canvas.drawRoundRect(0f, 0f, w, h, h / 2, h / 2, track)
        if (shown <= 0f) return
        val length = (w * shown).coerceAtLeast(h)
        val start = if (layoutDirection == LAYOUT_DIRECTION_RTL) w - length else 0f
        canvas.drawRoundRect(start, 0f, start + length, h, h / 2, h / 2, fill)
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }
}

// Page dots: the lit one stretches and hands over as you drag
class PagerDots @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val on = ContextCompat.getColor(context, R.color.on_surface)
    private val off = ContextCompat.getColor(context, R.color.glass_strong)

    var count = 0
        set(value) { if (field != value) { field = value; requestLayout(); invalidate() } }

    // Position in pages, with fractions while dragging
    var position = 0f
        set(value) { if (field != value) { field = value; invalidate() } }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = if (count == 0) 0f else count * 6 + (count - 1) * 6 + 14f
        setMeasuredDimension((w * density).toInt(), (6 * density).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        var x = 0f
        val h = height.toFloat()
        for (i in 0 until count) {
            val lit = (1f - kotlin.math.abs(position - i)).coerceIn(0f, 1f)
            val w = (6 + 14 * lit) * density
            dot.color = androidx.core.graphics.ColorUtils.blendARGB(off, on, lit)
            canvas.drawRoundRect(x, 0f, x + w, h, h / 2, h / 2, dot)
            x += w + 6 * density
        }
    }
}
