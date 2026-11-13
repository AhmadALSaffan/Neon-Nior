package com.neonnoir.domain.model

data class UserReview(
    val reviewId: String,
    val imdbId: String,
    val movieTitle: String,
    val moviePoster: String,
    val rating: Float,
    val text: String,
    val timestamp: Long
)
