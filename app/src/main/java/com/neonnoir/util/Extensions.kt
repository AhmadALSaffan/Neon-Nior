package com.neonnoir.util

import android.view.View
import android.widget.ImageView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.google.firebase.auth.FirebaseAuth
import com.neonnoir.R
import com.neonnoir.presentation.common.motion.breathe
import com.neonnoir.presentation.common.motion.stopBreathing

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

// Loads large artwork: shows the small poster at once (usually already cached), then sharpens.
// OMDb returns posters capped at ~300px via the Amazon "._V1_SX300.jpg" size transform.
fun ImageView.loadBackdrop(url: String) {
    Glide.with(this)
        .load(url.toLargePoster().ifBlank { null })
        .thumbnail(Glide.with(this).load(url.ifBlank { null }).centerCrop())
        .placeholder(R.drawable.placeholder_backdrop)
        .error(R.drawable.placeholder_backdrop)
        .centerCrop()
        .transition(DrawableTransitionOptions.withCrossFade(350))
        .into(this)
}

// Asks for a poster about as wide as a phone screen, which decodes far faster than the original
fun String.toLargePoster(): String =
    if (isBlank()) this
    else replace(Regex("\\._V1_.*\\.jpg$", RegexOption.IGNORE_CASE), "._V1_SX1000.jpg")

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

// Starts the loading pulse on a placeholder
fun View.startShimmer() = breathe()

// Stops the loading pulse
fun View.stopShimmer() = stopBreathing()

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
 * Falls back to [R.drawable.avatar_empty] if no photo is set.
 * Call in onResume() so the image always refreshes after an edit.
 */
fun ImageView.loadCurrentUserAvatar() {
    val photoUrl = FirebaseAuth.getInstance().currentUser?.photoUrl?.toString()
    Glide.with(this)
        .load(photoUrl.takeIf { !it.isNullOrBlank() })
        .placeholder(R.drawable.avatar_empty)
        .error(R.drawable.avatar_empty)
        .circleCrop()
        .transition(DrawableTransitionOptions.withCrossFade(200))
        .into(this)
}