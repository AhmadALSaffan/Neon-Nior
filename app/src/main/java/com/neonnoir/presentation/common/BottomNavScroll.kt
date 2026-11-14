package com.neonnoir.presentation.common

import androidx.core.widget.NestedScrollView
import androidx.recyclerview.widget.RecyclerView
import com.neonnoir.MainActivity

/**
 * Drives the floating navigation island's reveal/hide animation from a scroll
 * container: scrolling down dismisses it, scrolling up (or reaching the top)
 * brings it back. A small threshold avoids jitter on tiny scroll deltas.
 */
private const val SCROLL_THRESHOLD = 10

/** Hooks a [NestedScrollView] up to the host activity's nav island. */
fun NestedScrollView.bindBottomNavScroll(activity: MainActivity, onScroll: ((Int) -> Unit)? = null) {
    setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
        onScroll?.invoke(scrollY)
        val dy = scrollY - oldScrollY
        when {
            scrollY <= 0          -> activity.showBottomNav()
            dy > SCROLL_THRESHOLD  -> activity.hideBottomNav()
            dy < -SCROLL_THRESHOLD -> activity.showBottomNav()
        }
    }
}

/** Hooks a [RecyclerView] up to the host activity's nav island. */
fun RecyclerView.bindBottomNavScroll(activity: MainActivity) {
    addOnScrollListener(object : RecyclerView.OnScrollListener() {
        override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
            when {
                !rv.canScrollVertically(-1) -> activity.showBottomNav()
                dy > SCROLL_THRESHOLD       -> activity.hideBottomNav()
                dy < -SCROLL_THRESHOLD      -> activity.showBottomNav()
            }
        }
    })
}
