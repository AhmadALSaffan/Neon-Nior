package com.neonnoir.presentation.common.views

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.LinearGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import androidx.dynamicanimation.animation.FloatValueHolder
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import com.neonnoir.R
import com.neonnoir.presentation.common.motion.Motion
import com.neonnoir.presentation.common.motion.pop
import kotlin.math.abs

// The tab dock: a short neon tube along its top edge lights the current tab and stretches as it travels.
// Tap a tab, or press and slide across them.
class NavDock @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : LinearLayout(context, attrs) {

    data class Tab(@DrawableRes val icon: Int, val label: String)

    private val density = resources.displayMetrics.density
    private val neon = ContextCompat.getColor(context, R.color.primary)
    private val active = ContextCompat.getColor(context, R.color.on_surface)
    private val idle = ContextCompat.getColor(context, R.color.secondary_fixed_dim)
    private val tube = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = neon }
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ColorUtils.setAlphaComponent(neon, 0x38) }
    private val beam = Paint(Paint.ANTI_ALIAS_FLAG)
    private val beamPath = Path()
    private val slop = ViewConfiguration.get(context).scaledTouchSlop

    // The tube's two ends follow the same target at different speeds, which is what stretches it
    private var left = 0f
    private var right = 0f
    private val leftSpring = end(520f) { left = it }
    private val rightSpring = end(520f) { right = it }

    private var selected = 0
    private var hovered = 0
    private var placed = false
    private var downX = 0f
    private var sliding = false
    private var shown = true

    var onSelect: ((Int) -> Unit)? = null

    init {
        orientation = HORIZONTAL
        setWillNotDraw(false)
        setBackgroundResource(R.drawable.bg_nav_island)
        clipToOutline = true
    }

    private fun end(stiffness: Float, set: (Float) -> Unit) = SpringAnimation(FloatValueHolder()).apply {
        spring = SpringForce().setDampingRatio(0.86f).setStiffness(stiffness)
        minimumVisibleChange = 0.5f
        addUpdateListener { _, value, _ -> set(value); invalidate() }
    }

    // Builds the tabs
    fun setTabs(tabs: List<Tab>) {
        removeAllViews()
        tabs.forEachIndexed { i, tab ->
            val item = LayoutInflater.from(context).inflate(R.layout.item_nav_tab, this, false)
            item.findViewById<ImageView>(R.id.iv_icon).setImageResource(tab.icon)
            item.findViewById<TextView>(R.id.tv_label).text = tab.label
            item.contentDescription = tab.label
            item.setOnClickListener { onSelect?.invoke(i) }
            addView(item, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        }
        paint(selected)
    }

    // Lights a tab
    fun select(index: Int) {
        val changed = index != selected
        selected = index
        paint(index)
        moveTube(index, animate = placed)
        if (changed && placed) getChildAt(index)?.findViewById<ImageView>(R.id.iv_icon)?.pop(0.8f)
    }

    // Colours the lit tab's icon and label
    private fun paint(index: Int) {
        hovered = index
        for (i in 0 until childCount) {
            val item = getChildAt(i)
            item.isSelected = i == index
            val color = if (i == index) active else idle
            item.findViewById<ImageView>(R.id.iv_icon).setColorFilter(color)
            item.findViewById<TextView>(R.id.tv_label).setTextColor(color)
        }
    }

    // Sends the tube to a tab: the end facing the way it travels leads
    private fun moveTube(index: Int, animate: Boolean) {
        if (width == 0 || childCount == 0) return
        val cell = (width - paddingLeft - paddingRight) / childCount.toFloat()
        val slot = if (layoutDirection == LAYOUT_DIRECTION_RTL) childCount - 1 - index else index
        val center = paddingLeft + cell * (slot + 0.5f)
        val half = 14 * density
        if (!animate || !Motion.on) {
            leftSpring.cancel(); rightSpring.cancel()
            left = center - half; right = center + half
            placed = true
            invalidate()
            return
        }
        val goingRight = center - half > left
        leftSpring.spring.stiffness = if (goingRight) 260f else 620f
        rightSpring.spring.stiffness = if (goingRight) 620f else 260f
        leftSpring.setStartValue(left); leftSpring.animateToFinalPosition(center - half)
        rightSpring.setStartValue(right); rightSpring.animateToFinalPosition(center + half)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        if (changed) moveTube(selected, animate = false)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        beam.shader = LinearGradient(0f, 0f, 0f, h * 0.92f, ColorUtils.setAlphaComponent(neon, 0x40), ColorUtils.setAlphaComponent(neon, 0), Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val spread = 16 * density
        beamPath.rewind()
        beamPath.moveTo(left, 0f)
        beamPath.lineTo(right, 0f)
        beamPath.lineTo(right + spread, height.toFloat())
        beamPath.lineTo(left - spread, height.toFloat())
        beamPath.close()
        canvas.drawPath(beamPath, beam)
        canvas.drawRoundRect(left - 3 * density, -3 * density, right + 3 * density, 6 * density, 5 * density, 5 * density, halo)
        canvas.drawRoundRect(left, 0f, right, 3 * density, 1.5f * density, 1.5f * density, tube)
    }

    // Takes over the touch once the finger starts sliding sideways
    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = event.x; sliding = false }
            MotionEvent.ACTION_MOVE -> if (abs(event.x - downX) > slop) sliding = true
        }
        return sliding
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (childCount == 0) return false
        val slot = (event.x / (width / childCount.toFloat())).toInt().coerceIn(0, childCount - 1)
        val index = if (layoutDirection == LAYOUT_DIRECTION_RTL) childCount - 1 - slot else slot
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> if (index != hovered) {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                paint(index)
                moveTube(index, animate = true)
            }
            MotionEvent.ACTION_UP -> { sliding = false; if (index == selected) select(index) else onSelect?.invoke(index) }
            MotionEvent.ACTION_CANCEL -> { sliding = false; select(selected) }
        }
        return true
    }

    // Slides away while reading down a page and returns on the way back up
    fun reveal(show: Boolean) {
        if (shown == show) return
        shown = show
        val distance = height + (layoutParams as MarginLayoutParams).bottomMargin.toFloat()
        animate().cancel()
        animate().translationY(if (show) 0f else distance).setDuration(if (show) 340 else Motion.STANDARD)
            .setInterpolator(if (show) Motion.EaseOut else Motion.EaseInOut).start()
    }

    // Shows the dock on tab screens and tucks it away on deeper ones
    fun present(visible: Boolean) {
        if (visible) {
            animate().cancel()
            if (!isVisible) { isVisible = true; shown = false; translationY = if (height > 0) height * 1.6f else 0f }
            shown = false
            reveal(true)
        } else if (isVisible) {
            shown = false
            animate().cancel()
            if (height == 0 || !Motion.on) { isVisible = false; return }
            animate().translationY(height * 1.8f).setDuration(Motion.STANDARD).setInterpolator(Motion.EaseInOut)
                .withEndAction { isVisible = false }.start()
        }
    }
}
