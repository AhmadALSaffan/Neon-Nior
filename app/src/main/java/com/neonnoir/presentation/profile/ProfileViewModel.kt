package com.neonnoir.presentation.profile

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.neonnoir.Data.auth.SecondFactorChallenge
import com.neonnoir.Data.auth.AccountRepository
import com.neonnoir.Data.auth.GoogleSignIn
import com.neonnoir.Data.auth.SecondFactorRequired
import com.neonnoir.Data.auth.TwoFactorState
import com.neonnoir.Data.discovery.DiscoveryRepository
import com.neonnoir.Data.repository.AuthRepository
import com.neonnoir.Data.repository.MovieRepository
import com.neonnoir.Data.repository.ReviewRepository
import com.neonnoir.Data.search.RecentSearchesStore
import com.neonnoir.domain.model.UserReview
import com.neonnoir.domain.profile.Taste
import com.neonnoir.domain.profile.TasteProfile
import com.neonnoir.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUser(
    val name: String,
    val email: String,
    val createdAt: Long?,
    val twoFactorOn: Boolean
)

data class ProfileStats(val saved: Int, val viewed: Int, val toWatchMinutes: Int)

sealed interface ProfileEvent {
    data class Message(val text: String) : ProfileEvent
    data class SecondFactor(val challenge: SecondFactorChallenge) : ProfileEvent
    data object AccountDeleted : ProfileEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val account: AccountRepository,
    private val reviews: ReviewRepository,
    private val movies: MovieRepository,
    private val discovery: DiscoveryRepository,
    private val recentSearches: RecentSearchesStore
) : ViewModel() {

    private val uid = MutableStateFlow(FirebaseAuth.getInstance().currentUser?.uid)

    private val _user = MutableLiveData<ProfileUser?>()
    val user: LiveData<ProfileUser?> = _user

    private val _busy = MutableLiveData(false)
    val busy: LiveData<Boolean> = _busy

    val stats: LiveData<ProfileStats> = movies.getWatchlist().combine(movies.getHistory()) { saved, viewed ->
        ProfileStats(saved.size, viewed.size, saved.sumOf { it.runtimeMinutes ?: 0 })
    }.asLiveData()

    private val catalog = flow {
        emit((discovery.catalog() as? Resource.Success)?.data?.movies?.associateBy { it.imdbId }.orEmpty())
    }

    val taste: LiveData<TasteProfile> = combine(movies.getWatchlist(), movies.getHistory(), catalog) { saved, viewed, catalog ->
            Taste.build(
                savedIds = saved.map { it.imdbId },
                viewedIds = viewed.map { it.imdbId },
                catalog = catalog,
                knownGenres = saved.associate { it.imdbId to it.genre }
            )
        }.asLiveData()

    val reviewCount: LiveData<Int> = uid.flatMapLatest { id -> if (id == null) flowOf(0) else reviews.getUserReviewCount(id) }.asLiveData()

    val userReviews: LiveData<List<UserReview>> = uid.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else reviews.getUserReviews(id)
    }.asLiveData()

    private val _events = Channel<ProfileEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    // Reloads who is signed in and whether 2FA is on (call on resume, after sign-in or edits)
    fun refreshUser() {
        val current = FirebaseAuth.getInstance().currentUser
        uid.value = current?.uid
        val base = current?.let {
            ProfileUser(
                name = it.displayName?.takeIf { n -> n.isNotBlank() } ?: it.email?.substringBefore("@") ?: "You",
                email = it.email.orEmpty(),
                createdAt = it.metadata?.creationTimestamp,
                twoFactorOn = _user.value?.twoFactorOn ?: false
            )
        }
        _user.value = base
        if (base == null) return
        viewModelScope.launch {
            val on = account.twoFactorState() is TwoFactorState.On
            if (_user.value?.email == base.email) _user.value = _user.value?.copy(twoFactorOn = on)
        }
    }

    // Signs in from the guest card with Google; pauses for the authenticator code when 2FA is on
    fun signInWithGoogle(token: Result<String>) {
        viewModelScope.launch {
            _busy.value = true
            val result = token.fold(onSuccess = { auth.signInWithGoogle(it) }, onFailure = { Result.failure(it) })
            _busy.value = false
            result.onSuccess { refreshUser() }.onFailure { e ->
                if (e is SecondFactorRequired) _events.send(ProfileEvent.SecondFactor(e.challenge))
                else GoogleSignIn.messageFor(e)?.let { _events.send(ProfileEvent.Message(it)) }
            }
        }
    }

    // Deletes one of the user's reviews
    fun deleteReview(review: UserReview) {
        val id = uid.value ?: return
        viewModelScope.launch { reviews.deleteReview(review.imdbId, review.reviewId, id) }
    }

    // Signs out and shows the guest version of the page
    fun signOut() {
        viewModelScope.launch {
            auth.signOut()
            refreshUser()
            _events.send(ProfileEvent.Message("Signed out. Your watchlist stays on this phone."))
        }
    }

    // Clears viewing history and recent searches on this phone
    fun clearHistoryAndSearches() {
        viewModelScope.launch {
            movies.clearHistory()
            recentSearches.clear()
            _events.send(ProfileEvent.Message("History and recent searches cleared."))
        }
    }

    // Deletes reviews, profile and the Firebase account (identity was just confirmed by the screen)
    fun deleteAccount() {
        viewModelScope.launch {
            _busy.value = true
            val result = account.deleteAccount()
            _busy.value = false
            result.onSuccess {
                auth.signOut()
                refreshUser()
                _events.send(ProfileEvent.AccountDeleted)
            }.onFailure { _events.send(ProfileEvent.Message(AccountRepository.messageFor(it))) }
        }
    }
}
