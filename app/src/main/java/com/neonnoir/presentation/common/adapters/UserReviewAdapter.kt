package com.neonnoir.presentation.common.adapters

import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.neonnoir.databinding.ItemUserReviewBinding
import com.neonnoir.domain.model.UserReview
import com.neonnoir.util.loadPoster

class UserReviewAdapter(
    private val onDeleteClick: (UserReview) -> Unit
) : ListAdapter<UserReview, UserReviewAdapter.ViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemUserReviewBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(private val binding: ItemUserReviewBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: UserReview) {
            binding.tvMovieTitle.text = item.movieTitle
            binding.tvReviewText.text = item.text
            binding.tvDate.text = DateUtils.getRelativeTimeSpanString(
                item.timestamp, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS
            ).toString()

            if (item.moviePoster.isNotBlank()) {
                binding.ivMoviePoster.loadPoster(item.moviePoster)
            }

            val stars = listOf(binding.star1, binding.star2, binding.star3, binding.star4, binding.star5)
            stars.forEachIndexed { index, iv ->
                val n = index + 1
                iv.alpha = when {
                    item.rating >= n        -> 1f
                    item.rating >= n - 0.5f -> 0.5f
                    else                    -> 0.25f
                }
            }

            binding.btnDelete.setOnClickListener { onDeleteClick(item) }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<UserReview>() {
        override fun areItemsTheSame(oldItem: UserReview, newItem: UserReview) =
            oldItem.reviewId == newItem.reviewId
        override fun areContentsTheSame(oldItem: UserReview, newItem: UserReview) =
            oldItem == newItem
    }
}
