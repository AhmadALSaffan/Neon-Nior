package com.neonnoir.presentation.common.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.widget.TextViewCompat
import androidx.dynamicanimation.animation.FloatValueHolder
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import com.neonnoir.R
import com.neonnoir.presentation.common.motion.Motion
import com.neonnoir.presentation.common.setStartIcon

// A switch whose thumb slides on a spring to the chosen side
class SegmentedTabs @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : LinearLayout(context, attrs) {

    private val density = resources.displayMetrics.density
    private val thumb = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.on_surface) }
    private val on = ContextCompat.getColor(context, R.color.surface)
    private val off = ContextCompat.getColor(context, R.color.on_surface_variant)
    private var position = 0f
    private var selected = -1
    private var onSelect: ((Int) -> Unit)? = null

    private val spring = SpringAnimation(FloatValueHolder()).apply {
        spring = SpringForce().setDampingRatio(0.82f).setStiffness(520f)
        minimumVisibleChange = 0.002f
        addUpdateListener { _, value, _ -> position = value; invalidate() }
    }

    init {
        orientation = HORIZONTAL
        setWillNotDraw(false)
        setBackgroundResource(R.drawable.bg_search_bar)
        val pad = (4 * density).toInt()
        setPadding(pad, pad, pad, pad)
    }

    // Creates one segment per label
    fun setItems(vararg labels: String, onSelect: (Int) -> Unit) {
        this.onSelect = onSelect
        removeAllViews()
        labels.forEachIndexed { i, label ->
            addView(TextView(context).apply {
                text = label
                gravity = Gravity.CENTER
                TextViewCompat.setTextAppearance(this, R.style.TextAppearance_NeonNoir_LabelMedium)
                setTextColor(off)
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    if (i != selected) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onSelect(i)
                }
            }, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        }
    }

    // Changes one segment's text
    fun setLabel(index: Int, label: String) {
        (getChildAt(index) as? TextView)?.let { if (it.text.toString() != label) it.text = label }
    }

    // Puts an icon before one segment's text; its colour follows the selection
    fun setIcon(index: Int, @DrawableRes icon: Int) {
        val view = getChildAt(index) as? TextView ?: return
        view.setStartIcon(icon, R.color.on_surface_variant, sizeDp = 16, paddingDp = 6)
        // Centres icon and text together
        view.gravity = Gravity.CENTER_VERTICAL or Gravity.START
        view.addOnLayoutChangeListener { _, l, _, r, _, _, _, _, _ ->
            val content = view.paint.measureText(view.text.toString()) + 22 * density
            val side = (((r - l) - content) / 2f).toInt().coerceAtLeast(0)
            if (view.paddingStart != side) view.post { view.setPaddingRelative(side, 0, 0, 0) }
        }
    }

    // Moves the thumb; the first call places it without moving
    fun select(index: Int) {
        if (index == selected) return
        val first = selected < 0
        selected = index
        if (first || !Motion.on) { spring.cancel(); position = index.toFloat(); invalidate() }
        else { spring.setStartValue(position); spring.animateToFinalPosition(index.toFloat()) }
        for (i in 0 until childCount) (getChildAt(i) as TextView).let {
            it.isSelected = i == index
            it.setTextColor(if (i == index) on else off)
            TextViewCompat.setCompoundDrawableTintList(it, android.content.res.ColorStateList.valueOf(if (i == index) on else off))
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (childCount == 0) return
        val cell = (width - paddingLeft - paddingRight) / childCount.toFloat()
        val slot = if (layoutDirection == LAYOUT_DIRECTION_RTL) childCount - 1 - position else position
        val left = paddingLeft + slot * cell
        canvas.drawRoundRect(left, paddingTop.toFloat(), left + cell, (height - paddingBottom).toFloat(), 12 * density, 12 * density, thumb)
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = "android.widget.TabWidget"
    }
}
