package com.neonnoir.presentation.common.ambient

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import com.bumptech.glide.Glide
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import com.neonnoir.R
import java.util.concurrent.ConcurrentHashMap

// Works out the light a poster would throw on the room: its liveliest colour, held to a calm brightness
object PosterLight {

    private val cache = ConcurrentHashMap<String, Int>()

    // Returns a colour already worked out for this poster, if any
    fun cached(url: String): Int? = cache[url]

    // Finds the poster's light from a thumbnail and hands it back on the main thread
    fun find(context: Context, url: String, onReady: (Int) -> Unit) {
        if (url.isBlank()) return
        cache[url]?.let { onReady(it); return }
        val app = context.applicationContext
        Glide.with(app).asBitmap().load(url).override(64, 96).disallowHardwareConfig().into(object : CustomTarget<Bitmap>() {
            // Reads the palette off the main thread, then normalises it
            override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                Palette.from(resource).maximumColorCount(12).generate { palette ->
                    val color = normalise(pick(palette) ?: ContextCompat.getColor(app, R.color.logo_shadow))
                    cache[url] = color
                    onReady(color)
                }
            }

            override fun onLoadCleared(placeholder: Drawable?) = Unit
        })
    }

    // Prefers a vivid swatch, then falls back to whatever covers most of the poster
    private fun pick(palette: Palette?): Int? = palette?.run {
        (vibrantSwatch ?: lightVibrantSwatch ?: darkVibrantSwatch ?: mutedSwatch ?: dominantSwatch)?.rgb
    }

    // Keeps every film's light in the same range so text over it stays readable
    private fun normalise(color: Int): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)
        hsl[1] = hsl[1].coerceIn(0f, 0.62f)
        hsl[2] = hsl[2].coerceIn(0.30f, 0.42f)
        return ColorUtils.HSLToColor(hsl)
    }
}
