package com.neonnoir.presentation.common.adapters

import com.neonnoir.presentation.common.motion.pop
import androidx.core.content.ContextCompat
import com.bumptech.glide.Glide
import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.neonnoir.R
import com.neonnoir.databinding.ItemReviewBinding
import com.neonnoir.domain.model.Review

class ReviewAdapter(
    private val onHelpfulClick: (Review) -> Unit
) : ListAdapter<Review, ReviewAdapter.ViewHolder>(DiffCallback()) {

    // IDs of reviews the user has already marked helpful — drives button locked state
    var helpedIds: Set<String> = emptySet()
        set(value) {
            field = value
            notifyDataSetChanged()
        }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemReviewBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position), helpedIds.contains(getItem(position).id))
    }

    inner class ViewHolder(private val binding: ItemReviewBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(review: Review, alreadyHelped: Boolean) {
            binding.tvUserName.text = review.userName
            binding.tvReviewText.text = review.text
            binding.tvDate.text = DateUtils.getRelativeTimeSpanString(
                review.timestamp, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS
            ).toString()

            Glide.with(binding.ivAvatar).load(review.userAvatar.ifBlank { null })
                .placeholder(R.drawable.avatar_empty).error(R.drawable.avatar_empty).centerCrop().into(binding.ivAvatar)

            binding.stars.rating = review.rating

            // Each person can mark a review helpful once; the thumb lights up when they have
            renderHelpful(review.helpfulCount, alreadyHelped)
            binding.btnHelpful.setOnClickListener {
                if (!alreadyHelped) {
                    onHelpfulClick(review)
                    renderHelpful(review.helpfulCount + 1, true)
                    binding.ivHelpful.pop(0.5f)
                }
            }
        }

        // Shows the helpful count and whether this user added to it
        private fun renderHelpful(count: Int, mine: Boolean) {
            binding.tvHelpfulCount.text = if (count > 0) "Helpful · $count" else "Helpful"
            binding.btnHelpful.isEnabled = !mine
            binding.ivHelpful.setColorFilter(ContextCompat.getColor(binding.root.context, if (mine) R.color.primary else R.color.on_surface))
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<Review>() {
        override fun areItemsTheSame(oldItem: Review, newItem: Review) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Review, newItem: Review) = oldItem == newItem
    }
}
