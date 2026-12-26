package com.neonnoir.presentation.common.adapters

import androidx.core.content.ContextCompat
import com.neonnoir.R
import android.view.View
import com.neonnoir.domain.discovery.CatalogMovie
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.neonnoir.databinding.ItemDiscoveryResultBinding
import com.neonnoir.domain.discovery.QueryLanguage
import com.neonnoir.domain.discovery.RankedMovie
import com.neonnoir.domain.discovery.RuntimeFormat
import com.neonnoir.util.loadPoster

class DiscoveryResultAdapter(
    private val onItemClick: (CatalogMovie, View) -> Unit
) : ListAdapter<RankedMovie, DiscoveryResultAdapter.ViewHolder>(DiffCallback()) {

    // Inflates one result card
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemDiscoveryResultBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    // Binds the ranked record at this position
    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position), position + 1)
    }

    inner class ViewHolder(
        private val binding: ItemDiscoveryResultBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        // Renders poster, title and runtime straight from the retrieved record, plus its reason
        fun bind(item: RankedMovie, rank: Int) {
            val movie = item.movie
            val arabic = item.explanation.language == QueryLanguage.ARABIC
            binding.cardPoster.transitionName = "mood_${movie.imdbId}"
            binding.ivPoster.loadPoster(movie.poster)
            binding.tvRank.text = "$rank"
            binding.tvTitle.text = movie.title
            val runtime = movie.runtimeMinutes?.let { RuntimeFormat.short(it) } ?: "runtime unknown"
            binding.tvMeta.text = listOf(movie.year, runtime).filter { it.isNotBlank() }.joinToString(" · ")
            binding.tvStrength.text = when {
                item.score.matches.isEmpty() -> if (arabic) "ضمن حدودك" else "Fits your limits"
                item.score.isStrong -> if (arabic) "تطابق قوي" else "Strong match"
                else -> if (arabic) "تطابق جزئي" else "Partial match"
            }
            val strong = item.score.isStrong && item.score.matches.isNotEmpty()
            binding.tvStrength.setBackgroundResource(if (strong) R.drawable.bg_badge_strong else R.drawable.bg_badge_dark)
            binding.tvStrength.setTextColor(ContextCompat.getColor(binding.root.context, if (strong) R.color.primary else R.color.on_surface_variant))
            binding.tvReason.text = item.explanation.text
            binding.root.contentDescription = "${movie.title}, $runtime"
            binding.root.setOnClickListener { onItemClick(movie, binding.cardPoster) }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<RankedMovie>() {

        // Treats two rows as the same item when they share an IMDb ID
        override fun areItemsTheSame(oldItem: RankedMovie, newItem: RankedMovie): Boolean =
            oldItem.movie.imdbId == newItem.movie.imdbId

        // Compares the whole ranked row, including its explanation
        override fun areContentsTheSame(oldItem: RankedMovie, newItem: RankedMovie): Boolean =
            oldItem == newItem
    }
}
