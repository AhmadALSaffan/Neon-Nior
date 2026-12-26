package com.neonnoir.presentation.common

import android.app.Dialog
import android.os.Build
import android.view.View
import android.view.WindowManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import androidx.core.view.updatePadding
import com.neonnoir.R

// Adds the status bar and/or navigation bar (or keyboard) space to this view's own padding, plus the tab dock when it floats above
fun View.fitSystemBars(top: Boolean = false, bottom: Boolean = false, dock: Boolean = false) {
    val startTop = paddingTop
    val startBottom = paddingBottom
    val dockSpace = if (dock) resources.getDimensionPixelSize(R.dimen.bottom_nav_height) + resources.getDimensionPixelSize(R.dimen.spacing_6) else 0
    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
        view.updatePadding(
            top = if (top) startTop + bars.top else startTop,
            bottom = if (bottom || dock) startBottom + bars.bottom + dockSpace else startBottom
        )
        insets
    }
    doOnAttach { ViewCompat.requestApplyInsets(it) }
}


// Lets a bottom sheet reach the screen's edge, with its content kept above the gesture bar and the keyboard
fun Dialog.fitSheet(content: View) {
    window?.let { window ->
        @Suppress("DEPRECATION")
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) window.attributes = window.attributes.apply { fitInsetsTypes = 0 }
    }
    content.fitSystemBars(bottom = true)
}
