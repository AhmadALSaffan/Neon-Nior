package com.neonnoir.presentation.auth.forgot

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neonnoir.Data.auth.AccountRepository
import com.neonnoir.Data.auth.AuthErrors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ForgotUiState {
    data object Idle : ForgotUiState
    data object Sending : ForgotUiState
    data class Sent(val email: String) : ForgotUiState
    data class Error(val message: String) : ForgotUiState
}

@HiltViewModel
class ForgotPasswordViewModel @Inject constructor(
    private val account: AccountRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<ForgotUiState>(ForgotUiState.Idle)
    val uiState: StateFlow<ForgotUiState> = _uiState

    // Asks Firebase to email a reset link
    fun send(email: String) {
        if (email.isBlank()) {
            _uiState.value = ForgotUiState.Error("Enter your email first.")
            return
        }
        viewModelScope.launch {
            _uiState.value = ForgotUiState.Sending
            _uiState.value = account.sendPasswordReset(email).fold(
                onSuccess = { ForgotUiState.Sent(email) },
                onFailure = { ForgotUiState.Error(AuthErrors.message(it, "Couldn't send the link. Try again.")) }
            )
        }
    }
}
