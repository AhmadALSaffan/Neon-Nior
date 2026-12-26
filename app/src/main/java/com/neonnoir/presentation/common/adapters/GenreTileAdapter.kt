package com.neonnoir.presentation.common.adapters

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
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

        // Shows the cover under a genre-tinted fade, its icon and title
        fun bind(item: GenreItem) {
            val style = styleFor(item)
            binding.tvGenreLabel.text = style.title
            binding.ivGenreIcon.setImageResource(style.icon)
            binding.ivGenreBg.loadPoster(item.coverUrl)
            val shade = ColorUtils.blendARGB(style.accent, ContextCompat.getColor(binding.root.context, R.color.surface), 0.72f)
            binding.vTint.background = GradientDrawable(
                GradientDrawable.Orientation.BOTTOM_TOP,
                intArrayOf(ColorUtils.setAlphaComponent(shade, 0xF5), ColorUtils.setAlphaComponent(shade, 0xB0), ColorUtils.setAlphaComponent(shade, 0x40))
            )
            binding.ivGenreIcon.setColorFilter(style.accent)
            binding.root.contentDescription = "${style.title} genre"
            binding.root.setOnClickListener { onGenreClick(item.keyword) }
        }
    }

    // Picks the title, light and icon for a genre keyword
    private fun styleFor(item: GenreItem): GenreStyle = when (item.keyword.lowercase()) {
        "sci-fi" -> GenreStyle("Sci-Fi", 0xFF8FC7EA.toInt(), R.drawable.ic_genre_rocket)
        "horror" -> GenreStyle("Horror", 0xFF72BFAA.toInt(), R.drawable.ic_genre_ghost)
        "drama" -> GenreStyle("Drama", 0xFFE8CF72.toInt(), R.drawable.ic_mood_mask)
        "action" -> GenreStyle("Action", 0xFFFF8A5C.toInt(), R.drawable.ic_genre_flame)
        "thriller" -> GenreStyle("Thriller", 0xFFAE98F2.toInt(), R.drawable.ic_genre_knife)
        "noir" -> GenreStyle("Neo-noir", 0xFFF266AC.toInt(), R.drawable.ic_mood_city)
        else -> GenreStyle(item.label.lowercase().replaceFirstChar { it.uppercase() }, 0xFFFF6B3D.toInt(), R.drawable.ic_film)
    }

    class DiffCallback : DiffUtil.ItemCallback<GenreItem>() {

        // Treats tiles with the same keyword as the same genre
        override fun areItemsTheSame(oldItem: GenreItem, newItem: GenreItem): Boolean = oldItem.keyword == newItem.keyword

        // Rebinds when the label or cover changed
        override fun areContentsTheSame(oldItem: GenreItem, newItem: GenreItem): Boolean = oldItem == newItem
    }
}
