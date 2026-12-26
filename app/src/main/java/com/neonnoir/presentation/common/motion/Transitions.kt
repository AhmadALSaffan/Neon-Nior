package com.neonnoir.presentation.common.motion

import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.ViewGroupCompat
import androidx.core.view.doOnPreDraw
import androidx.fragment.app.Fragment
import androidx.navigation.NavDirections
import androidx.navigation.fragment.FragmentNavigatorExtras
import androidx.navigation.fragment.findNavController
import com.google.android.material.transition.Hold
import com.google.android.material.transition.MaterialContainerTransform
import com.google.android.material.transition.MaterialFadeThrough
import com.google.android.material.transition.MaterialSharedAxis
import com.neonnoir.R
import java.util.concurrent.TimeUnit

/*
 * How screens hand over to each other:
 *  - tabs fade through, because they are siblings
 *  - deeper screens slide along X and return the same way
 *  - a poster grows into its film's page and shrinks back into the shelf
 */

private fun axis(forward: Boolean) = MaterialSharedAxis(MaterialSharedAxis.X, forward).apply {
    duration = Motion.SCREEN
    interpolator = Motion.EaseOut
}

private fun through() = MaterialFadeThrough().apply {
    duration = Motion.STANDARD
    interpolator = Motion.EaseOut
}

// For Home, Search, Library and Profile; call from onCreate
fun Fragment.enterAsTab() {
    enterTransition = through()
    exitTransition = through()
    reenterTransition = through()
    returnTransition = through()
}

// For screens opened from another one; call from onCreate
fun Fragment.enterAsChild() {
    enterTransition = axis(true)
    returnTransition = axis(false)
    exitTransition = axis(true)
    reenterTransition = axis(false)
}

// Lets a poster card become this whole screen; call from onCreate
fun Fragment.enterFromPoster() {
    enterAsChild()
    val page = ContextCompat.getColor(requireContext(), R.color.surface)
    fun transform(ms: Long) = MaterialContainerTransform().apply {
        drawingViewId = R.id.nav_host_fragment
        duration = ms
        interpolator = Motion.EaseOut
        scrimColor = Color.TRANSPARENT
        fitMode = MaterialContainerTransform.FIT_MODE_WIDTH
        setAllContainerColors(page)
    }
    sharedElementEnterTransition = transform(460)
    sharedElementReturnTransition = transform(340)
}

// Sets how this screen leaves just before a tab switch
fun Fragment.leaveForTab() {
    exitTransition = through()
    reenterTransition = through()
}

// Sets how this screen leaves just before opening a deeper one
fun Fragment.leaveForChild() {
    exitTransition = axis(true)
    reenterTransition = axis(false)
}

// Opens a film, growing out of its poster when one was tapped
fun Fragment.openFilm(action: NavDirections, imdbId: String, poster: View? = null) {
    val nav = findNavController()
    if (nav.currentDestination?.getAction(action.actionId) == null) return
    if (poster?.transitionName != null) {
        exitTransition = Hold().apply { duration = 460 }
        reenterTransition = Hold().apply { duration = 340 }
        nav.navigate(action, FragmentNavigatorExtras(poster to "film_$imdbId"))
    } else {
        leaveForChild()
        nav.navigate(action)
    }
}

// Treats the screen as one layer during transitions, and waits for its lists so a returning poster finds its place
fun Fragment.prepareTransitions(root: View) {
    (root as? ViewGroup)?.let { ViewGroupCompat.setTransitionGroup(it, true) }
    postponeEnterTransition(200, TimeUnit.MILLISECONDS)
    root.doOnPreDraw { startPostponedEnterTransition() }
}
