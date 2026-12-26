package com.neonnoir.presentation.common

import android.animation.AnimatorInflater
import android.content.Context
import android.content.res.ColorStateList
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.widget.TextViewCompat
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipDrawable
import com.neonnoir.R

// Builds a choice chip in the app's style, with an optional outline icon tinted like its text
fun Context.noirChip(text: String, @DrawableRes icon: Int?, checked: Boolean, @ColorRes iconTint: Int? = null, onClick: () -> Unit): Chip = Chip(this).apply {
    setChipDrawable(ChipDrawable.createFromAttributes(this@noirChip, null, 0, R.style.Widget_NeonNoir_Chip_Choice))
    setTextAppearance(R.style.TextAppearance_NeonNoir_LabelMedium)
    val textColors = ContextCompat.getColorStateList(this@noirChip, R.color.chip_choice_text)
    setTextColor(textColors)
    this.text = text
    if (icon != null) {
        chipIcon = ContextCompat.getDrawable(this@noirChip, icon)
        chipIconTint = if (iconTint == null) textColors else ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(ContextCompat.getColor(this@noirChip, R.color.surface), ContextCompat.getColor(this@noirChip, iconTint))
        )
        chipIconSize = 16f * resources.displayMetrics.density
        iconStartPadding = 6f * resources.displayMetrics.density
        isChipIconVisible = true
    }
    isCheckable = true
    stateListAnimator = AnimatorInflater.loadStateListAnimator(this@noirChip, R.animator.press)
    isChecked = checked
    setOnClickListener { onClick() }
}

// Puts a tinted outline icon before a TextView's text
fun TextView.setStartIcon(@DrawableRes icon: Int, @ColorRes tint: Int, sizeDp: Int = 18, paddingDp: Int = 8) {
    val px = (sizeDp * resources.displayMetrics.density).toInt()
    val drawable = ContextCompat.getDrawable(context, icon)?.mutate()?.apply { setBounds(0, 0, px, px) }
    setCompoundDrawablesRelative(drawable, null, null, null)
    compoundDrawablePadding = (paddingDp * resources.displayMetrics.density).toInt()
    TextViewCompat.setCompoundDrawableTintList(this, ColorStateList.valueOf(ContextCompat.getColor(context, tint)))
}
