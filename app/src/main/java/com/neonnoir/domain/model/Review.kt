package com.neonnoir.domain.model

data class Review(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userAvatar: String = "",
    val rating: Float = 0f,
    val text: String = "",
    val timestamp: Long = 0L,
    val helpfulCount: Int = 0
)
