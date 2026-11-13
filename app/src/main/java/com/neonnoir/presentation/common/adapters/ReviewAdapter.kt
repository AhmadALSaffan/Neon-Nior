package com.neonnoir.presentation.common.adapters

import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.neonnoir.R
import com.neonnoir.databinding.ItemReviewBinding
import com.neonnoir.domain.model.Review
import com.neonnoir.util.loadPoster

class ReviewAdapter(
    private val onHelpfulClick: (Review) -> Unit
) : ListAdapter<Review, ReviewAdapter.ViewHolder>(DiffCallback()) {

    // IDs of reviews the user has already marked helpful — drives button locked state
    var helpedIds: Set<String> = emptySet()
        set(value) {
            field = value
            notifyDataSetChanged()
        }

    // Track the last position that received an entrance animation to avoid replaying on scroll
    private var lastAnimatedPosition = -1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemReviewBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position), helpedIds.contains(getItem(position).id))
        animateIfNew(holder.itemView, position)
    }

    // Plays a staggered slide-up entrance only the first time an item appears
    private fun animateIfNew(view: android.view.View, position: Int) {
        if (position > lastAnimatedPosition) {
            val anim = AnimationUtils.loadAnimation(view.context, R.anim.item_slide_in_up)
            anim.startOffset = ((position % 6) * 70L).coerceAtMost(350L)
            view.startAnimation(anim)
            lastAnimatedPosition = position
        }
    }

    // Reset so new data sets re-animate from position 0
    override fun submitList(list: List<Review>?) {
        lastAnimatedPosition = -1
        super.submitList(list)
    }

    inner class ViewHolder(private val binding: ItemReviewBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(review: Review, alreadyHelped: Boolean) {
            binding.tvUserName.text = review.userName
            binding.tvReviewText.text = review.text
            binding.tvDate.text = DateUtils.getRelativeTimeSpanString(
                review.timestamp, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS
            ).toString()

            if (review.userAvatar.isNotBlank()) {
                binding.ivAvatar.loadPoster(review.userAvatar)
            }

            // Star alphas: full for filled stars, dim for empty
            val stars = listOf(binding.star1, binding.star2, binding.star3, binding.star4, binding.star5)
            stars.forEachIndexed { index, imageView ->
                val starNum = index + 1
                imageView.alpha = when {
                    review.rating >= starNum -> 1f
                    review.rating >= starNum - 0.5f -> 0.5f
                    else -> 0.25f
                }
            }

            // Helpful button — locked and dimmed if user already voted
            binding.btnHelpful.text = "Helpful (${review.helpfulCount})"
            binding.btnHelpful.isEnabled = !alreadyHelped
            binding.btnHelpful.alpha = if (alreadyHelped) 0.45f else 1f

            binding.btnHelpful.setOnClickListener {
                if (!alreadyHelped) {
                    onHelpfulClick(review)
                    // Instant visual feedback — lock this item's button without waiting for LiveData
                    binding.btnHelpful.isEnabled = false
                    binding.btnHelpful.alpha = 0.45f
                    binding.btnHelpful.text = "Helpful (${review.helpfulCount + 1})"
                }
            }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<Review>() {
        override fun areItemsTheSame(oldItem: Review, newItem: Review) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Review, newItem: Review) = oldItem == newItem
    }
}
