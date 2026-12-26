package com.neonnoir.presentation.common.views

import androidx.annotation.DrawableRes
import androidx.core.view.isVisible
import com.neonnoir.databinding.ViewStateBinding
import com.neonnoir.presentation.common.motion.riseInChildren

// Fills and reveals an empty, error or first-use state
fun ViewStateBinding.show(
    @DrawableRes icon: Int,
    title: CharSequence,
    body: CharSequence,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    secondary: String? = null,
    onSecondary: (() -> Unit)? = null
) {
    val fresh = !root.isVisible || tvStateTitle.text.toString() != title.toString()
    ivStateIcon.setImageResource(icon)
    tvStateTitle.text = title
    tvStateBody.text = body
    btnStateAction.isVisible = action != null
    btnStateAction.text = action
    btnStateAction.setOnClickListener { onAction?.invoke() }
    btnStateSecondary.isVisible = secondary != null
    btnStateSecondary.text = secondary
    btnStateSecondary.setOnClickListener { onSecondary?.invoke() }
    root.isVisible = true
    if (fresh) root.riseInChildren()
}

// Hides the state
fun ViewStateBinding.hide() { root.isVisible = false }
