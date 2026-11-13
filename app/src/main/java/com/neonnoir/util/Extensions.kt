package com.neonnoir.util

import android.view.View
import android.view.animation.AnimationUtils
import android.widget.ImageView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.google.firebase.auth.FirebaseAuth
import com.neonnoir.R

// Loads a portrait poster URL with crossfade and dark placeholder
fun ImageView.loadPoster(url: String) {
    Glide.with(this)
        .load(url.ifBlank { null })
        .placeholder(R.drawable.placeholder_poster)
        .error(R.drawable.placeholder_poster)
        .centerCrop()
        .transition(DrawableTransitionOptions.withCrossFade(200))
        .into(this)
}

// Loads a wide backdrop / hero poster at FULL resolution with a slower fade-in.
// OMDb returns posters capped at ~300px via the Amazon "._V1_SX300.jpg" size
// transform — stripping it yields the original high-res artwork.
fun ImageView.loadBackdrop(url: String) {
    Glide.with(this)
        .load(url.toFullResPoster().ifBlank { null })
        .placeholder(R.drawable.placeholder_backdrop)
        .error(R.drawable.placeholder_backdrop)
        .centerCrop()
        .transition(DrawableTransitionOptions.withCrossFade(350))
        .into(this)
}

// Removes the Amazon image size transform so the poster loads at native resolution.
fun String.toFullResPoster(): String =
    if (isBlank()) this
    else replace(Regex("\\._V1_.*\\.jpg$", RegexOption.IGNORE_CASE), ".jpg")

// Loads a full-resolution poster scaled to fit (no cropping) — for the full-screen viewer.
fun ImageView.loadFullPoster(url: String) {
    Glide.with(this)
        .load(url.toFullResPoster().ifBlank { null })
        .placeholder(R.drawable.placeholder_poster)
        .error(R.drawable.placeholder_poster)
        .fitCenter()
        .transition(DrawableTransitionOptions.withCrossFade(200))
        .into(this)
}

// Sets visibility to VISIBLE
fun View.show() { visibility = View.VISIBLE }

// Sets visibility to GONE
fun View.hide() { visibility = View.GONE }

/** Starts a gentle looping shimmer pulse — used on skeleton loaders. */
fun View.startShimmer() {
    if (animation == null) {
        startAnimation(AnimationUtils.loadAnimation(context, R.anim.skeleton_pulse))
    }
}

/** Stops the shimmer pulse and resets alpha. */
fun View.stopShimmer() {
    clearAnimation()
    alpha = 1f
}

// Makes this view visible and hides the other view
fun View.showWhileHiding(other: View) {
    visibility = View.VISIBLE
    other.visibility = View.GONE
}

// Hides this view and makes the other view visible
fun View.hideWhileShowing(other: View) {
    visibility = View.GONE
    other.visibility = View.VISIBLE
}

// Converts a dp value to pixels using this view's display metrics
fun View.dpToPx(dp: Int): Int =
    (dp * resources.displayMetrics.density).toInt()

/**
 * Loads the currently signed-in Firebase user's avatar photo into this ImageView.
 * Uses circleCrop so it works for both small toolbar avatars and large profile avatars.
 * Falls back to [R.drawable.ic_person] if no photo is set.
 * Call in onResume() so the image always refreshes after an edit.
 */
fun ImageView.loadCurrentUserAvatar() {
    val photoUrl = FirebaseAuth.getInstance().currentUser?.photoUrl?.toString()
    Glide.with(this)
        .load(photoUrl.takeIf { !it.isNullOrBlank() })
        .placeholder(R.drawable.ic_person)
        .error(R.drawable.ic_person)
        .circleCrop()
        .transition(DrawableTransitionOptions.withCrossFade(200))
        .into(this)
}