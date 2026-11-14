package com.neonnoir.presentation.auth.signin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neonnoir.Data.auth.AuthErrors
import com.neonnoir.Data.auth.GoogleSignIn
import com.neonnoir.Data.auth.SecondFactorRequired
import com.neonnoir.Data.auth.SecondFactorChallenge
import com.neonnoir.Data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SignInViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<SignInUiState>(SignInUiState.Idle)
    val uiState: StateFlow<SignInUiState> = _uiState

    // Attempts Firebase email/password sign in and emits state
    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _uiState.value = SignInUiState.Error("Please fill in all fields")
            return
        }
        viewModelScope.launch {
            _uiState.value = SignInUiState.Loading
            authRepository.signInWithEmail(email, password)
                .onSuccess { _uiState.value = SignInUiState.Success }
                .onFailure { _uiState.value = (it as? SecondFactorRequired)?.let { e -> SignInUiState.SecondFactor(e.challenge) }
                    ?: SignInUiState.Error(AuthErrors.message(it, "Sign in failed. Try again.")) }
        }
    }

    // Marks Google sign-in as running while the account sheet is open
    fun googleStarted() {
        _uiState.value = SignInUiState.GoogleLoading
    }

    // Signs in to Firebase with the Google token; a closed sheet just returns to idle
    fun signInWithGoogle(token: Result<String>) {
        viewModelScope.launch {
            val result = token.fold(onSuccess = { authRepository.signInWithGoogle(it) }, onFailure = { Result.failure(it) })
            _uiState.value = result.fold(
                onSuccess = { SignInUiState.Success },
                onFailure = { e ->
                    (e as? SecondFactorRequired)?.let { SignInUiState.SecondFactor(it.challenge) }
                        ?: GoogleSignIn.messageFor(e)?.let { SignInUiState.Error(it) } ?: SignInUiState.Idle
                }
            )
        }
    }
}

sealed class SignInUiState {
    object Idle : SignInUiState()
    object Loading : SignInUiState()
    object GoogleLoading : SignInUiState()
    data class SecondFactor(val challenge: SecondFactorChallenge) : SignInUiState()
    object Success : SignInUiState()
    data class Error(val message: String) : SignInUiState()
}