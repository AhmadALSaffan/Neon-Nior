package com.neonnoir.Data.repository

import com.neonnoir.domain.model.Movie
import com.neonnoir.domain.model.Review
import com.neonnoir.domain.model.UserReview
import kotlinx.coroutines.flow.Flow

interface ReviewRepository {
    fun getReviews(imdbId: String): Flow<List<Review>>
    fun getUserReviewCount(userId: String): Flow<Int>
    fun getUserReviews(userId: String): Flow<List<UserReview>>
    suspend fun addReview(imdbId: String, movie: Movie, review: Review)
    suspend fun deleteReview(imdbId: String, reviewId: String, userId: String)
    suspend fun markHelpful(imdbId: String, reviewId: String, currentCount: Int)
}
