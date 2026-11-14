package com.neonnoir.presentation.common.adapters

import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.neonnoir.databinding.ItemMoviePortraitBinding
import com.neonnoir.databinding.ItemShelfRankedBinding
import com.neonnoir.domain.home.ShelfItem
import com.neonnoir.util.loadPoster
import java.util.Locale

class ShelfAdapter(
    private val ranked: Boolean = false,
    private val onClick: (ShelfItem, View) -> Unit,
    private val onLongClick: (ShelfItem) -> Unit
) : ListAdapter<ShelfItem, RecyclerView.ViewHolder>(DiffCallback()) {

    // Inflates a numbered Top 10 card or a regular poster card
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (ranked) RankedHolder(ItemShelfRankedBinding.inflate(inflater, parent, false))
        else PosterHolder(ItemMoviePortraitBinding.inflate(inflater, parent, false))
    }

    // Binds the card and its tap and long-press actions
    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val item = getItem(position)
        when (holder) {
            is RankedHolder -> holder.bind(item)
            is PosterHolder -> holder.bind(item)
        }
    }

    // Wires tap to open and long-press to the quick actions, with a haptic tick
    private fun View.bindActions(item: ShelfItem, shared: View) {
        setOnClickListener { onClick(item, shared) }
        setOnLongClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            onLongClick(item)
            true
        }
    }

    inner class PosterHolder(private val binding: ItemMoviePortraitBinding) : RecyclerView.ViewHolder(binding.root) {

        // Shows poster, title, rating and runtime/genre meta
        fun bind(item: ShelfItem) {
            binding.ivPoster.transitionName = "poster_${item.imdbId}"
            binding.ivPoster.loadPoster(item.poster)
            binding.tvTitle.text = item.title
            binding.tvMeta.text = item.meta
            binding.layoutRating.visibility = if (item.rating > 0f) View.VISIBLE else View.GONE
            binding.tvRating.text = String.format(Locale.US, "%.1f", item.rating)
            binding.root.bindActions(item, binding.ivPoster)
        }
    }

    inner class RankedHolder(private val binding: ItemShelfRankedBinding) : RecyclerView.ViewHolder(binding.root) {

        // Shows the poster with its big hollow rank number behind it
        fun bind(item: ShelfItem) {
            val rank = item.rank?.toString().orEmpty()
            binding.tvRank.text = rank
            val density = binding.root.resources.displayMetrics.density
            binding.root.layoutParams = binding.root.layoutParams.apply {
                width = ((if (rank.length > 1) TWO_DIGIT_WIDTH_DP else ONE_DIGIT_WIDTH_DP) * density).toInt()
            }
            binding.ivPoster.transitionName = "poster_${item.imdbId}"
            binding.ivPoster.loadPoster(item.poster)
            binding.root.contentDescription = "Number ${item.rank}, ${item.title}"
            binding.root.bindActions(item, binding.ivPoster)
        }
    }

    private companion object {
        const val ONE_DIGIT_WIDTH_DP = 164
        const val TWO_DIGIT_WIDTH_DP = 224
    }

    class DiffCallback : DiffUtil.ItemCallback<ShelfItem>() {

        // Treats two cards as the same film when the IMDb IDs match
        override fun areItemsTheSame(oldItem: ShelfItem, newItem: ShelfItem) = oldItem.imdbId == newItem.imdbId

        // Rebinds only when something shown on the card changed
        override fun areContentsTheSame(oldItem: ShelfItem, newItem: ShelfItem) = oldItem == newItem
    }
}
