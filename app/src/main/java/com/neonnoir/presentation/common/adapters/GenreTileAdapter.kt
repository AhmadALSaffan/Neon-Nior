package com.neonnoir.presentation.common.adapters

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.core.graphics.ColorUtils
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.neonnoir.R
import com.neonnoir.databinding.ItemGenreTileBinding
import com.neonnoir.util.loadPoster

data class GenreItem(
    val label: String,
    val keyword: String,
    val coverUrl: String = ""
)

class GenreTileAdapter(
    private val itemWidthPx: Int? = null,
    private val onGenreClick: (String) -> Unit
) : ListAdapter<GenreItem, GenreTileAdapter.ViewHolder>(DiffCallback()) {

    private data class GenreStyle(val title: String, val accent: Int, @DrawableRes val icon: Int)

    // Inflates a tile; in a horizontal row each tile gets a fixed width
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemGenreTileBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        itemWidthPx?.let { w -> binding.root.layoutParams = binding.root.layoutParams.apply { width = w } }
        return ViewHolder(binding)
    }

    // Binds the genre at this position
    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    inner class ViewHolder(private val binding: ItemGenreTileBinding) : RecyclerView.ViewHolder(binding.root) {

        // Shows the full-colour cover, the genre-tinted fade, its icon badge and title
        fun bind(item: GenreItem) {
            val style = styleFor(item)
            binding.tvGenreLabel.text = style.title
            binding.ivGenreIcon.setImageResource(style.icon)
            binding.ivGenreBg.loadPoster(item.coverUrl)
            binding.vTint.background = GradientDrawable(
                GradientDrawable.Orientation.BOTTOM_TOP,
                intArrayOf(
                    ColorUtils.setAlphaComponent(blend(style.accent, Color.BLACK, 0.55f), 0xF2),
                    ColorUtils.setAlphaComponent(blend(style.accent, Color.BLACK, 0.4f), 0x80),
                    Color.TRANSPARENT
                )
            )
            binding.badge.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(ColorUtils.setAlphaComponent(style.accent, 0xB3))
            }
            binding.root.contentDescription = "${style.title} genre"
            binding.root.setOnClickListener { onGenreClick(item.keyword) }
        }
    }

    // Picks the title, accent colour and icon for a genre keyword
    private fun styleFor(item: GenreItem): GenreStyle = when (item.keyword.lowercase()) {
        "sci-fi" -> GenreStyle("Sci-Fi", 0xFF3FA9F5.toInt(), R.drawable.ic_genre_rocket)
        "horror" -> GenreStyle("Horror", 0xFFD6263A.toInt(), R.drawable.ic_genre_ghost)
        "drama" -> GenreStyle("Drama", 0xFFE0A93B.toInt(), R.drawable.ic_mood_mask)
        "action" -> GenreStyle("Action", 0xFFFF6B2C.toInt(), R.drawable.ic_genre_flame)
        "thriller" -> GenreStyle("Thriller", 0xFF8E6CFF.toInt(), R.drawable.ic_genre_knife)
        "noir" -> GenreStyle("Neo-noir", 0xFFE83E8C.toInt(), R.drawable.ic_mood_city)
        else -> GenreStyle(item.label.lowercase().replaceFirstChar { it.uppercase() }, 0xFFD6263A.toInt(), R.drawable.ic_film)
    }

    // Mixes two colours, used to darken each accent for the fade
    private fun blend(a: Int, b: Int, ratio: Float): Int = ColorUtils.blendARGB(a, b, ratio)

    class DiffCallback : DiffUtil.ItemCallback<GenreItem>() {

        // Treats tiles with the same keyword as the same genre
        override fun areItemsTheSame(oldItem: GenreItem, newItem: GenreItem): Boolean = oldItem.keyword == newItem.keyword

        // Rebinds when the label or cover changed
        override fun areContentsTheSame(oldItem: GenreItem, newItem: GenreItem): Boolean = oldItem == newItem
    }
}
