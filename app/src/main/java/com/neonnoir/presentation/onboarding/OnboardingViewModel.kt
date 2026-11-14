package com.neonnoir.presentation.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neonnoir.Data.auth.GoogleSignIn
import com.neonnoir.Data.auth.SecondFactorRequired
import com.neonnoir.Data.auth.SecondFactorChallenge
import com.neonnoir.Data.onboarding.OnboardingRepository
import com.neonnoir.Data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingUiState(
    val currentPage: Int = 0,
    val pageCount: Int = PAGE_COUNT,
    val googleInFlight: Boolean = false,
    val replay: Boolean = false
) {
    val isLastPage: Boolean get() = currentPage == pageCount - 1

    companion object {
        const val PAGE_COUNT = 3
    }
}

sealed interface OnboardingEvent {
    data object Next : OnboardingEvent
    data object Back : OnboardingEvent
    data object Skip : OnboardingEvent
    data class PageSettled(val page: Int) : OnboardingEvent
    data object ContinueWithGoogle : OnboardingEvent
    data class GoogleTokenReceived(val result: Result<String>) : OnboardingEvent
    data object CreateAccount : OnboardingEvent
    data object SignIn : OnboardingEvent
    data object BrowseAsGuest : OnboardingEvent
    data object Done : OnboardingEvent
}

sealed interface OnboardingEffect {
    data object LaunchGoogleSignIn : OnboardingEffect
    data class ShowMessage(val text: String) : OnboardingEffect
    data class SecondFactor(val challenge: SecondFactorChallenge) : OnboardingEffect
    data object NavigateToSignUp : OnboardingEffect
    data object NavigateToSignIn : OnboardingEffect
    data object NavigateHome : OnboardingEffect
    data object Close : OnboardingEffect
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val repository: OnboardingRepository,
    private val auth: AuthRepository,
    savedStateHandle: SavedStateHandle = SavedStateHandle()
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState(replay = savedStateHandle.get<Boolean>("replay") ?: false))
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private val _effects = Channel<OnboardingEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    // Handles paging, Google sign-in (the main path) and the quieter ways out
    fun onEvent(event: OnboardingEvent) {
        when (event) {
            OnboardingEvent.Next -> goTo(_uiState.value.currentPage + 1)
            OnboardingEvent.Back -> goTo(_uiState.value.currentPage - 1)
            OnboardingEvent.Skip -> goTo(_uiState.value.pageCount - 1)
            is OnboardingEvent.PageSettled -> goTo(event.page)
            OnboardingEvent.ContinueWithGoogle -> startGoogle()
            is OnboardingEvent.GoogleTokenReceived -> finishGoogle(event.result)
            OnboardingEvent.CreateAccount -> finish(OnboardingEffect.NavigateToSignUp)
            OnboardingEvent.SignIn -> finish(OnboardingEffect.NavigateToSignIn)
            OnboardingEvent.BrowseAsGuest -> finish(OnboardingEffect.NavigateHome)
            OnboardingEvent.Done -> send(OnboardingEffect.Close)
        }
    }

    // Asks the screen to open the Google account sheet, once at a time
    private fun startGoogle() {
        if (_uiState.value.googleInFlight) return
        _uiState.update { it.copy(googleInFlight = true) }
        send(OnboardingEffect.LaunchGoogleSignIn)
    }

    // Signs in to Firebase with the Google token, then goes Home; failures become a short message
    private fun finishGoogle(token: Result<String>) {
        viewModelScope.launch {
            val signedIn = token.fold(onSuccess = { auth.signInWithGoogle(it) }, onFailure = { Result.failure(it) })
            _uiState.update { it.copy(googleInFlight = false) }
            signedIn
                .onSuccess {
                    repository.markDone()
                    _effects.send(OnboardingEffect.NavigateHome)
                }
                .onFailure { error ->
                    if (error is SecondFactorRequired) _effects.send(OnboardingEffect.SecondFactor(error.challenge))
                    else GoogleSignIn.messageFor(error)?.let { _effects.send(OnboardingEffect.ShowMessage(it)) }
                }
        }
    }

    // Finishes the onboarding after the authenticator code was accepted
    fun secondFactorPassed() = finish(OnboardingEffect.NavigateHome)

    // Marks the onboarding as seen, then leaves for sign up, sign in or Home
    private fun finish(effect: OnboardingEffect) {
        viewModelScope.launch {
            repository.markDone()
            _effects.send(effect)
        }
    }

    // Sends a one-off effect to the screen
    private fun send(effect: OnboardingEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }

    // Moves to a page, clamped to the valid range
    private fun goTo(page: Int) {
        _uiState.update { it.copy(currentPage = page.coerceIn(0, it.pageCount - 1)) }
    }
}
