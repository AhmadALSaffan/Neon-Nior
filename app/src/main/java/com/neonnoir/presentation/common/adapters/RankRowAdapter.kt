package com.neonnoir.presentation.common.adapters

import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.neonnoir.databinding.ItemRankRowBinding
import com.neonnoir.domain.home.ShelfItem
import com.neonnoir.util.loadPoster
import java.util.Locale

class RankRowAdapter(
    private val onClick: (ShelfItem, View) -> Unit,
    private val onLongClick: (ShelfItem) -> Unit
) : ListAdapter<ShelfItem, RankRowAdapter.ViewHolder>(DiffCallback()) {

    // Inflates one ranked row
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemRankRowBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    // Binds the ranked film at this position
    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    inner class ViewHolder(private val binding: ItemRankRowBinding) : RecyclerView.ViewHolder(binding.root) {

        // Shows the hollow rank number, poster, title, meta and rating
        fun bind(item: ShelfItem) {
            binding.tvRank.text = item.rank?.toString().orEmpty()
            binding.cardPoster.transitionName = "row_${item.imdbId}"
            binding.ivPoster.loadPoster(item.poster)
            binding.tvTitle.text = item.title
            binding.tvMeta.text = item.meta
            binding.tvRating.text = String.format(Locale.US, "%.1f", item.rating)
            binding.root.contentDescription = "Number ${item.rank}, ${item.title}"
            binding.root.setOnClickListener { onClick(item, binding.cardPoster) }
            binding.root.setOnLongClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                onLongClick(item)
                true
            }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<ShelfItem>() {

        // Treats rows with the same IMDb ID as the same film
        override fun areItemsTheSame(oldItem: ShelfItem, newItem: ShelfItem) = oldItem.imdbId == newItem.imdbId

        // Rebinds when anything shown changed
        override fun areContentsTheSame(oldItem: ShelfItem, newItem: ShelfItem) = oldItem == newItem
    }
}
