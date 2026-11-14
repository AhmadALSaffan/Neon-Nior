package com.neonnoir.presentation.common

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView
import com.neonnoir.R

class OutlinedTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.textViewStyle
) : AppCompatTextView(context, attrs, defStyleAttr) {

    private val strokeWidthPx = 2.5f * resources.displayMetrics.density

    init {
        setTextColor(context.getColor(R.color.outline))
    }

    // Draws the text as a hollow outline, like the big rank numbers on streaming apps
    override fun onDraw(canvas: Canvas) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = strokeWidthPx
        paint.strokeJoin = Paint.Join.ROUND
        super.onDraw(canvas)
    }
}
