package com.neonnoir.presentation.common.adapters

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
    private val onItemClick: (String) -> Unit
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

        // Renders poster, title, runtime and IMDb ID straight from the retrieved record, plus its reason
        fun bind(item: RankedMovie, rank: Int) {
            val movie = item.movie
            val arabic = item.explanation.language == QueryLanguage.ARABIC
            binding.ivPoster.loadPoster(movie.poster)
            binding.tvRank.text = "#$rank"
            binding.tvTitle.text = movie.title
            val runtime = movie.runtimeMinutes?.let { RuntimeFormat.short(it) } ?: "runtime unknown"
            binding.tvMeta.text = listOf(movie.year, runtime, movie.imdbId).filter { it.isNotBlank() }.joinToString(" · ")
            binding.tvStrength.text = when {
                item.score.matches.isEmpty() -> if (arabic) "ضمن حدودك" else "FITS YOUR LIMITS"
                item.score.isStrong -> if (arabic) "تطابق قوي" else "STRONG MATCH"
                else -> if (arabic) "تطابق جزئي" else "PARTIAL MATCH"
            }
            binding.tvReason.text = item.explanation.text
            binding.root.contentDescription = "${movie.title}, $runtime"
            binding.root.setOnClickListener { onItemClick(movie.imdbId) }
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
