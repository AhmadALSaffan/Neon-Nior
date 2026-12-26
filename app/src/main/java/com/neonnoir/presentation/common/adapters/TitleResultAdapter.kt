package com.neonnoir.presentation.common.adapters

import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.neonnoir.R
import com.neonnoir.databinding.ItemTitleResultBinding
import com.neonnoir.domain.discovery.RuntimeFormat
import com.neonnoir.domain.search.TitleResult
import com.neonnoir.domain.search.TitleSearch
import com.neonnoir.util.loadPoster
import java.util.Locale

class TitleResultAdapter(
    private val onClick: (TitleResult, View) -> Unit,
    private val onLongClick: (TitleResult) -> Unit
) : ListAdapter<TitleResult, TitleResultAdapter.ViewHolder>(DiffCallback()) {

    private var query: String = ""

    // Sets the typed text to highlight in titles
    fun setQuery(text: String) {
        if (text == query) return
        query = text
        notifyItemRangeChanged(0, itemCount)
    }

    // Inflates one result row
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemTitleResultBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    // Binds the result at this position
    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    inner class ViewHolder(private val binding: ItemTitleResultBinding) : RecyclerView.ViewHolder(binding.root) {

        // Shows poster, highlighted title, year · type · runtime · genre and rating
        fun bind(item: TitleResult) {
            binding.cardPoster.transitionName = "row_${item.imdbId}"
            binding.ivPoster.loadPoster(item.poster)
            binding.tvTitle.text = highlighted(item.title)
            binding.tvMeta.text = listOfNotNull(
                item.year.takeIf { it.isNotBlank() },
                item.type.replaceFirstChar { it.uppercase() }.takeIf { it.isNotBlank() },
                item.runtimeMinutes?.let { RuntimeFormat.short(it) },
                item.genre.takeIf { it.isNotBlank() }
            ).joinToString(" · ")
            binding.layoutRating.visibility = if (item.rating > 0f) View.VISIBLE else View.GONE
            binding.tvRating.text = String.format(Locale.US, "%.1f", item.rating)
            binding.root.setOnClickListener { onClick(item, binding.cardPoster) }
            binding.root.setOnLongClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                onLongClick(item)
                true
            }
        }

        // Colours and bolds the parts of the title that match the search text
        private fun highlighted(title: String): CharSequence {
            val ranges = TitleSearch.matchRanges(title, query)
            if (ranges.isEmpty()) return title
            val color = ContextCompat.getColor(binding.root.context, R.color.primary)
            return SpannableString(title).apply {
                ranges.forEach { r ->
                    setSpan(ForegroundColorSpan(color), r.first, r.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    setSpan(StyleSpan(Typeface.BOLD), r.first, r.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<TitleResult>() {

        // Treats rows with the same IMDb ID as the same title
        override fun areItemsTheSame(oldItem: TitleResult, newItem: TitleResult) = oldItem.imdbId == newItem.imdbId

        // Rebinds when anything shown changed
        override fun areContentsTheSame(oldItem: TitleResult, newItem: TitleResult) = oldItem == newItem
    }
}
