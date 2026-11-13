package com.neonnoir.presentation.reviews

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.neonnoir.Data.repository.ReviewRepository
import com.neonnoir.domain.model.Movie
import com.neonnoir.domain.model.Review
import com.neonnoir.util.HelpfulStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ReviewsViewModel @Inject constructor(
    private val reviewRepository: ReviewRepository,
    private val helpfulStore: HelpfulStore
) : ViewModel() {

    private var currentImdbId: String = ""
    private var currentMovie: Movie? = null

    private val _reviews = MutableLiveData<List<Review>>(emptyList())
    val reviews: LiveData<List<Review>> = _reviews

    private val _isLoading = MutableLiveData<Boolean>(true)
    val isLoading: LiveData<Boolean> = _isLoading

    private val _submitState = MutableLiveData<SubmitState>(SubmitState.Idle)
    val submitState: LiveData<SubmitState> = _submitState

    // Set of reviewIds the current user has already marked helpful this session + persisted
    private val _helpedIds = MutableLiveData<Set<String>>(emptySet())
    val helpedIds: LiveData<Set<String>> = _helpedIds

    val averageRating: Float
        get() {
            val list = _reviews.value ?: return 0f
            return if (list.isEmpty()) 0f else list.map { it.rating }.average().toFloat()
        }

    val ratingDistribution: Map<Int, Int>
        get() {
            val list = _reviews.value ?: return emptyMap()
            if (list.isEmpty()) return (1..5).associateWith { 0 }
            val total = list.size
            return (1..5).associateWith { star ->
                val count = list.count { r ->
                    r.rating >= (star - 0.5f) && r.rating < (star + 0.5f)
                }
                (count * 100 / total)
            }
        }

    fun load(imdbId: String, movie: Movie?) {
        currentImdbId = imdbId
        currentMovie = movie
        // Restore persisted helped IDs for this movie
        _helpedIds.value = helpfulStore.getHelpedKeys()
            .filter { it.startsWith("$imdbId::") }
            .map { it.removePrefix("$imdbId::") }
            .toSet()

        viewModelScope.launch {
            reviewRepository.getReviews(imdbId).collect { list ->
                _reviews.value = list
                _isLoading.value = false
            }
        }
    }

    fun submitReview(rating: Float, text: String) {
        val movie = currentMovie ?: return
        val user = FirebaseAuth.getInstance().currentUser ?: return
        _submitState.value = SubmitState.Loading
        viewModelScope.launch {
            try {
                val review = Review(
                    userId = user.uid,
                    userName = user.displayName ?: user.email?.substringBefore("@") ?: "User",
                    userAvatar = user.photoUrl?.toString() ?: "",
                    rating = rating,
                    text = text,
                    timestamp = System.currentTimeMillis(),
                    helpfulCount = 0
                )
                reviewRepository.addReview(currentImdbId, movie, review)
                _submitState.value = SubmitState.Success
            } catch (e: Exception) {
                _submitState.value = SubmitState.Error(e.message ?: "Failed to submit review")
            }
        }
    }

    /**
     * Marks a review as helpful — persists so the button stays locked across sessions.
     * Returns false if the user has already helped this review (no-op).
     */
    fun markHelpful(reviewId: String, currentCount: Int): Boolean {
        if (helpfulStore.hasHelped(currentImdbId, reviewId)) return false
        helpfulStore.markHelped(currentImdbId, reviewId)
        val updated = (_helpedIds.value ?: emptySet()) + reviewId
        _helpedIds.value = updated
        viewModelScope.launch {
            reviewRepository.markHelpful(currentImdbId, reviewId, currentCount)
        }
        return true
    }

    fun resetSubmitState() {
        _submitState.value = SubmitState.Idle
    }
}

sealed class SubmitState {
    object Idle : SubmitState()
    object Loading : SubmitState()
    object Success : SubmitState()
    data class Error(val message: String) : SubmitState()
}
