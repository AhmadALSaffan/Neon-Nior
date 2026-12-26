package com.neonnoir.presentation.common.views

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.widget.NestedScrollView
import com.neonnoir.R
import com.neonnoir.databinding.ViewPageBarBinding
import com.neonnoir.presentation.common.fitSystemBars

// Fades a top bar's own background, which is always exactly as tall as the bar
fun View.setBacking(shown: Float) {
    val full = Color.alpha(ContextCompat.getColor(context, R.color.toolbar_backing))
    (background as? ColorDrawable)?.mutate()?.alpha = (full * shown.coerceIn(0f, 1f)).toInt()
}

// Sets up a deeper screen's bar: back action, and a title that fades in between two scroll positions
fun ViewPageBarBinding.setup(title: CharSequence, onBack: () -> Unit) {
    root.fitSystemBars(top = true)
    tvBarTitle.text = title
    tvBarTitle.alpha = 0f
    root.setBacking(0f)
    btnBack.setOnClickListener { onBack() }
}

// Shows the bar's backing and title as the page scrolls past its own heading
fun ViewPageBarBinding.follow(scroll: NestedScrollView, startDp: Int = 24, endDp: Int = 72, onScroll: ((Int) -> Unit)? = null) {
    val density = root.resources.displayMetrics.density
    fun apply(y: Int) {
        val shown = ((y - startDp * density) / ((endDp - startDp) * density)).coerceIn(0f, 1f)
        root.setBacking(shown)
        tvBarTitle.alpha = shown
        onScroll?.invoke(y)
    }
    scroll.setOnScrollChangeListener { _, _, y, _, _ -> apply(y) }
    scroll.post { apply(scroll.scrollY) }
}
