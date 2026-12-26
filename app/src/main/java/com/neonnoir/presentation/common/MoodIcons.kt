package com.neonnoir.presentation.common

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import com.neonnoir.R

object MoodIcons {

    // Returns the outline icon drawn for a mood chip and its shelf title
    @DrawableRes
    fun forMood(id: String): Int = when (id) {
        "wintry" -> R.drawable.ic_mood_snow
        "neon" -> R.drawable.ic_mood_city
        "bittersweet" -> R.drawable.ic_mood_heart
        "mind" -> R.drawable.ic_mood_spiral
        "slowburn" -> R.drawable.ic_mood_flashlight
        "dark" -> R.drawable.ic_mood_mask
        "dread" -> R.drawable.ic_mood_eye
        "epic" -> R.drawable.ic_mood_swords
        else -> R.drawable.ic_sparkles
    }

    // Returns the light that belongs to a mood, used on its chip icon and shelf title
    @ColorRes
    fun colorOf(id: String): Int = when (id) {
        "wintry" -> R.color.mood_wintry
        "neon" -> R.color.mood_neon
        "bittersweet" -> R.color.mood_bittersweet
        "mind" -> R.color.mood_mind
        "slowburn" -> R.color.mood_slowburn
        "dark" -> R.color.mood_dark
        "dread" -> R.color.mood_dread
        "epic" -> R.color.mood_epic
        else -> R.color.primary
    }
}
