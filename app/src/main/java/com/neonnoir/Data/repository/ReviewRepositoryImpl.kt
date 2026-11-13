package com.neonnoir.Data.repository

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.neonnoir.domain.model.Movie
import com.neonnoir.domain.model.Review
import com.neonnoir.domain.model.UserReview
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReviewRepositoryImpl @Inject constructor() : ReviewRepository {

    private val db = FirebaseDatabase.getInstance().reference

    override fun getReviews(imdbId: String): Flow<List<Review>> = callbackFlow {
        val ref = db.child("reviews").child(imdbId).child("reviews")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { child ->
                    val id = child.key ?: return@mapNotNull null
                    Review(
                        id = id,
                        userId = child.child("userId").getValue(String::class.java) ?: "",
                        userName = child.child("userName").getValue(String::class.java) ?: "Anonymous",
                        userAvatar = child.child("userAvatar").getValue(String::class.java) ?: "",
                        rating = child.child("rating").getValue(Float::class.java) ?: 0f,
                        text = child.child("text").getValue(String::class.java) ?: "",
                        timestamp = child.child("timestamp").getValue(Long::class.java) ?: 0L,
                        helpfulCount = child.child("helpfulCount").getValue(Int::class.java) ?: 0
                    )
                }.sortedByDescending { it.timestamp }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override fun getUserReviewCount(userId: String): Flow<Int> = callbackFlow {
        val ref = db.child("userReviews").child(userId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot.childrenCount.toInt())
            }
            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override suspend fun addReview(imdbId: String, movie: Movie, review: Review) {
        // Save movie info
        val movieInfoRef = db.child("reviews").child(imdbId).child("movieInfo")
        movieInfoRef.child("title").setValue(movie.title).await()
        movieInfoRef.child("poster").setValue(movie.poster).await()
        movieInfoRef.child("year").setValue(movie.year).await()
        movieInfoRef.child("director").setValue(movie.director).await()

        // Save review and track it under the user's review index
        val reviewRef = db.child("reviews").child(imdbId).child("reviews").push()
        val reviewKey = reviewRef.key ?: return
        val data = mapOf(
            "userId" to review.userId,
            "userName" to review.userName,
            "userAvatar" to review.userAvatar,
            "rating" to review.rating,
            "text" to review.text,
            "timestamp" to review.timestamp,
            "helpfulCount" to review.helpfulCount
        )
        reviewRef.setValue(data).await()

        // Maintain user review index for profile count
        db.child("userReviews").child(review.userId).child(reviewKey).setValue(imdbId).await()
    }

    override fun getUserReviews(userId: String): Flow<List<UserReview>> = callbackFlow {
        val ref = db.child("userReviews").child(userId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val entries = snapshot.children.mapNotNull { child ->
                    val reviewId = child.key ?: return@mapNotNull null
                    val imdbId   = child.getValue(String::class.java) ?: return@mapNotNull null
                    reviewId to imdbId
                }
                launch {
                    val reviews = entries.map { (reviewId, imdbId) ->
                        async { fetchUserReview(reviewId, imdbId) }
                    }.mapNotNull { it.await() }
                        .sortedByDescending { it.timestamp }
                    trySend(reviews)
                }
            }
            override fun onCancelled(error: DatabaseError) { close(error.toException()) }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    private suspend fun fetchUserReview(reviewId: String, imdbId: String): UserReview? {
        return try {
            val reviewSnap = db.child("reviews").child(imdbId).child("reviews").child(reviewId).get().await()
            val movieSnap  = db.child("reviews").child(imdbId).child("movieInfo").get().await()
            UserReview(
                reviewId    = reviewId,
                imdbId      = imdbId,
                movieTitle  = movieSnap.child("title").getValue(String::class.java) ?: "Unknown",
                moviePoster = movieSnap.child("poster").getValue(String::class.java) ?: "",
                rating      = reviewSnap.child("rating").getValue(Float::class.java) ?: 0f,
                text        = reviewSnap.child("text").getValue(String::class.java) ?: "",
                timestamp   = reviewSnap.child("timestamp").getValue(Long::class.java) ?: 0L
            )
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun deleteReview(imdbId: String, reviewId: String, userId: String) {
        db.child("reviews").child(imdbId).child("reviews").child(reviewId).removeValue().await()
        db.child("userReviews").child(userId).child(reviewId).removeValue().await()
    }

    override suspend fun markHelpful(imdbId: String, reviewId: String, currentCount: Int) {
        db.child("reviews").child(imdbId).child("reviews")
            .child(reviewId).child("helpfulCount").setValue(currentCount + 1).await()
    }
}
