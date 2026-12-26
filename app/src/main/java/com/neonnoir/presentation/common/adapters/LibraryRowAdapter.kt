package com.neonnoir.presentation.common.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.neonnoir.databinding.ItemLibraryRowBinding
import com.neonnoir.util.loadPoster
import java.util.Locale

data class LibraryRow(
    val imdbId: String,
    val title: String,
    val poster: String,
    val meta: String,
    val rating: Float
)

class LibraryRowAdapter(
    private val onClick: (LibraryRow, View) -> Unit
) : ListAdapter<LibraryRow, LibraryRowAdapter.ViewHolder>(DiffCallback()) {

    // Inflates one swipeable row
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemLibraryRowBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    // Binds the row at this position
    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    inner class ViewHolder(val binding: ItemLibraryRowBinding) : RecyclerView.ViewHolder(binding.root) {

        val foreground: View get() = binding.row
        val swipeBackground: View get() = binding.swipeBg

        // Shows poster, title, meta and rating, and resets any swipe offset left from recycling
        fun bind(item: LibraryRow) {
            binding.row.translationX = 0f
            binding.swipeBg.alpha = 0f
            binding.cardPoster.transitionName = "row_${item.imdbId}"
            binding.ivPoster.loadPoster(item.poster)
            binding.tvTitle.text = item.title
            binding.tvMeta.text = item.meta
            binding.layoutRating.visibility = if (item.rating > 0f) View.VISIBLE else View.GONE
            binding.tvRating.text = String.format(Locale.US, "%.1f", item.rating)
            binding.row.setOnClickListener { onClick(item, binding.cardPoster) }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<LibraryRow>() {

        // Treats rows with the same IMDb ID as the same film
        override fun areItemsTheSame(oldItem: LibraryRow, newItem: LibraryRow) = oldItem.imdbId == newItem.imdbId

        // Rebinds when anything shown changed
        override fun areContentsTheSame(oldItem: LibraryRow, newItem: LibraryRow) = oldItem == newItem
    }
}
