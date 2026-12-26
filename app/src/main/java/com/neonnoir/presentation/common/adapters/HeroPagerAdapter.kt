package com.neonnoir.presentation.common.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.neonnoir.databinding.ViewHeroSectionBinding
import com.neonnoir.domain.model.Movie
import com.neonnoir.util.loadBackdrop

// The featured shelf: one large poster per film; the title and buttons live in the screen below it
class HeroPagerAdapter(
    private val onClick: (Movie, View) -> Unit
) : ListAdapter<Movie, HeroPagerAdapter.ViewHolder>(DiffCallback()) {

    // Inflates one poster
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ViewHeroSectionBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    // Binds the film at this position
    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    // Returns the film shown at a position
    fun filmAt(position: Int): Movie? = currentList.getOrNull(position)

    inner class ViewHolder(private val binding: ViewHeroSectionBinding) : RecyclerView.ViewHolder(binding.root) {

        // Shows the poster and opens the film from it
        fun bind(movie: Movie) {
            binding.cardPoster.transitionName = "hero_${movie.imdbId}"
            binding.cardPoster.contentDescription = movie.title
            binding.ivHeroBackdrop.loadBackdrop(movie.poster)
            binding.cardPoster.setOnClickListener { onClick(movie, binding.cardPoster) }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<Movie>() {

        // Treats pages with the same IMDb ID as the same film
        override fun areItemsTheSame(oldItem: Movie, newItem: Movie): Boolean = oldItem.imdbId == newItem.imdbId

        // Rebinds when anything about the film changed
        override fun areContentsTheSame(oldItem: Movie, newItem: Movie): Boolean = oldItem == newItem
    }
}
