package com.neonnoir.presentation.common.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.neonnoir.databinding.ViewHeroSectionBinding
import com.neonnoir.domain.model.Movie
import com.neonnoir.util.loadBackdrop

/**
 * Featured billboard carousel. Each page is the hero layout bound to one movie;
 * pages are snap-scrolled horizontally and fill the carousel viewport.
 */
class HeroPagerAdapter(
    private val onClick: (Movie) -> Unit,
    private val onWatchlist: (Movie) -> Unit = onClick
) : ListAdapter<Movie, HeroPagerAdapter.ViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ViewHeroSectionBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        binding.root.layoutParams = RecyclerView.LayoutParams(
            RecyclerView.LayoutParams.MATCH_PARENT,
            RecyclerView.LayoutParams.MATCH_PARENT
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    inner class ViewHolder(
        private val binding: ViewHeroSectionBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(movie: Movie) {
            binding.ivHeroBackdrop.loadBackdrop(movie.poster)
            binding.tvHeroTitle.text = movie.title
            binding.tvHeroPlot.text  = movie.plot
            binding.tvHeroMeta.text  = buildMeta(movie)
            binding.btnHeroWatchNow.setOnClickListener { onClick(movie) }
            binding.btnHeroWatchlist.setOnClickListener { onWatchlist(movie) }
            binding.root.setOnClickListener { onClick(movie) }
        }

        private fun buildMeta(movie: Movie): String =
            listOf(movie.genres.firstOrNull() ?: "", movie.runtime, movie.year)
                .filter { it.isNotBlank() && it != "N/A" }
                .joinToString(" • ")
    }

    class DiffCallback : DiffUtil.ItemCallback<Movie>() {
        override fun areItemsTheSame(oldItem: Movie, newItem: Movie): Boolean =
            oldItem.imdbId == newItem.imdbId

        override fun areContentsTheSame(oldItem: Movie, newItem: Movie): Boolean =
            oldItem == newItem
    }
}
