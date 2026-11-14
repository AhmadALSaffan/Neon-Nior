package com.neonnoir.presentation.common

import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.neonnoir.Data.auth.AccountRepository
import com.neonnoir.Data.auth.GoogleSignIn
import com.neonnoir.Data.auth.SecondFactorChallenge
import kotlinx.coroutines.launch

// Confirms it's really the signed-in user (password or Google, then the authenticator code if 2FA is on), then runs onConfirmed
fun Fragment.confirmIdentity(
    account: AccountRepository,
    googleSignIn: GoogleSignIn,
    reason: String,
    onConfirmed: () -> Unit
) {
    if ("password" in account.providers()) {
        var challenge: SecondFactorChallenge? = null
        showValuePrompt(
            title = "Confirm it's you",
            body = reason,
            actionLabel = "Continue",
            password = true,
            onSubmit = { password ->
                account.reauthenticateWithPassword(password).onSuccess { challenge = account.challengeIfOn() }
            },
            onSuccess = {
                val pending = challenge
                if (pending != null) promptSecondFactor(account, pending, signingIn = false, onSuccess = onConfirmed)
                else onConfirmed()
            }
        )
    } else {
        viewLifecycleOwner.lifecycleScope.launch {
            val token = googleSignIn.requestIdToken(requireActivity())
            val result = token.fold(onSuccess = { account.reauthenticateWithGoogle(it) }, onFailure = { Result.failure(it) })
            val error = result.exceptionOrNull()
            if (error != null) {
                GoogleSignIn.messageFor(error)?.let { noirSnackbar(requireView(), it).show() }
                return@launch
            }
            val pending = account.challengeIfOn()
            if (pending != null) promptSecondFactor(account, pending, signingIn = false, onSuccess = onConfirmed)
            else onConfirmed()
        }
    }
}
