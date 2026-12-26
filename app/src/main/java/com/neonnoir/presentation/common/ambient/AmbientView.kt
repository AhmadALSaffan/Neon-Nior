package com.neonnoir.presentation.common.ambient

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.neonnoir.R
import com.neonnoir.presentation.common.motion.Motion

// Light spilling from the film on screen: a soft pool of its colour that melts into the page
class AmbientView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private val page = ContextCompat.getColor(context, R.color.surface)
    private val pool = Paint(Paint.DITHER_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val melt = Paint(Paint.DITHER_FLAG)
    private var animator: ValueAnimator? = null

    var light: Int = ContextCompat.getColor(context, R.color.logo_shadow)
        set(value) {
            if (field == value) return
            field = value
            rebuild()
            invalidate()
        }

    // Changes the light gradually
    fun lightTo(color: Int, duration: Long = 700) {
        animator?.cancel()
        if (!Motion.on || !isLaidOut) { light = color; return }
        animator = ValueAnimator.ofObject(ArgbEvaluator(), light, color).apply {
            this.duration = duration
            interpolator = Motion.EaseOut
            addUpdateListener { light = it.animatedValue as Int }
            start()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        melt.shader = LinearGradient(0f, h * 0.45f, 0f, h.toFloat(), ColorUtils.setAlphaComponent(page, 0), page, Shader.TileMode.CLAMP)
        rebuild()
    }

    // Rebuilds the pool of light for the current colour
    private fun rebuild() {
        if (width == 0 || height == 0) return
        pool.shader = RadialGradient(
            width * 0.5f, height * 0.36f, maxOf(width, height) * 0.78f,
            intArrayOf(ColorUtils.setAlphaComponent(light, 0xD0), ColorUtils.setAlphaComponent(light, 0x5C), ColorUtils.setAlphaComponent(light, 0)),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawPaint(pool)
        canvas.drawRect(0f, height * 0.45f, width.toFloat(), height.toFloat(), melt)
    }

    override fun hasOverlappingRendering() = false

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }
}
