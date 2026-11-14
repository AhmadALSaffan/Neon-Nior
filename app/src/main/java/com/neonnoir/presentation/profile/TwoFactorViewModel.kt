package com.neonnoir.presentation.profile

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neonnoir.Data.auth.AccountRepository
import com.neonnoir.Data.auth.TotpSetup
import com.neonnoir.Data.auth.TwoFactorState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface TwoFactorUi {
    data object Loading : TwoFactorUi
    data object SignedOut : TwoFactorUi
    data object Off : TwoFactorUi
    data class SettingUp(val setup: TotpSetup) : TwoFactorUi
    data class On(val since: Long?) : TwoFactorUi
}

sealed interface TwoFactorEvent {
    data class Message(val text: String) : TwoFactorEvent
}

@HiltViewModel
class TwoFactorViewModel @Inject constructor(
    private val account: AccountRepository
) : ViewModel() {

    private val _ui = MutableLiveData<TwoFactorUi>(TwoFactorUi.Loading)
    val ui: LiveData<TwoFactorUi> = _ui

    private val _busy = MutableLiveData(false)
    val busy: LiveData<Boolean> = _busy

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private val _events = Channel<TwoFactorEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    // Reads the current state when the screen opens
    init { refresh() }

    // Re-reads whether two-step verification is on or off
    fun refresh() {
        viewModelScope.launch {
            _ui.value = when (val state = account.twoFactorState()) {
                TwoFactorState.SignedOut -> TwoFactorUi.SignedOut
                TwoFactorState.Off -> TwoFactorUi.Off
                is TwoFactorState.On -> TwoFactorUi.On(state.since)
            }
        }
    }

    // Creates the authenticator secret and shows the QR code
    fun startSetup() {
        _error.value = null
        account.startTotpSetup()
            .onSuccess { _ui.value = TwoFactorUi.SettingUp(it) }
            .onFailure { _error.value = AccountRepository.messageFor(it) }
    }

    // Checks the first code and turns two-step verification on
    fun confirm(code: String) {
        val setup = (_ui.value as? TwoFactorUi.SettingUp)?.setup ?: return
        if (code.filter { it.isDigit() }.length != 6) {
            _error.value = "Enter the 6-digit code from your authenticator app."
            return
        }
        work {
            account.finishTotpSetup(setup, code).onSuccess {
                _events.send(TwoFactorEvent.Message("Two-step verification is on."))
                refresh()
            }
        }
    }

    // Goes back from the QR step without turning anything on
    fun cancelSetup() {
        _error.value = null
        refresh()
    }

    // Turns two-step verification off after the screen collected a current code
    suspend fun turnOff(code: String): Result<Unit> = account.disableTotp(code).onSuccess {
        _events.send(TwoFactorEvent.Message("Two-step verification is off."))
        refresh()
    }

    // Runs one account call with a busy flag and shows its failure as a message
    private fun work(block: suspend () -> Result<*>) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val result = block()
            _busy.value = false
            result.exceptionOrNull()?.let { _error.value = AccountRepository.messageFor(it) }
        }
    }
}
