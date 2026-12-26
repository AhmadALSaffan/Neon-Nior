package com.neonnoir.presentation.common.views

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.neonnoir.R
import java.util.Locale

// Five stars filled to a rating, including part stars
class StarsView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private val star = ContextCompat.getDrawable(context, R.drawable.ic_star)!!.mutate()
    private val on = ContextCompat.getColor(context, R.color.primary)
    private val off = ContextCompat.getColor(context, R.color.surface_bright)
    private val gap = 3 * resources.displayMetrics.density

    var rating = 0f
        set(value) {
            field = value
            contentDescription = String.format(Locale.US, "%.1f out of 5 stars", value)
            invalidate()
        }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val h = MeasureSpec.getSize(heightSpec)
        setMeasuredDimension((h * 5 + gap * 4).toInt(), h)
    }

    override fun onDraw(canvas: Canvas) {
        star.setBounds(0, 0, height, height)
        for (i in 0 until 5) {
            canvas.save()
            canvas.translate(i * (height + gap), 0f)
            star.setTint(off)
            star.draw(canvas)
            val part = (rating - i).coerceIn(0f, 1f)
            if (part > 0f) {
                canvas.clipRect(0f, 0f, height * part, height.toFloat())
                star.setTint(on)
                star.draw(canvas)
            }
            canvas.restore()
        }
    }
}
