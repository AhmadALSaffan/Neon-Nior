package com.neonnoir.Data.auth

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException

object AuthErrors {

    // Turns a Firebase Auth failure into a short message a person can act on
    fun message(error: Throwable, fallback: String): String = when (error) {
        is FirebaseAuthWeakPasswordException -> "That password is too weak. Use at least 6 characters."
        is FirebaseAuthUserCollisionException -> "An account with this email already exists. Sign in instead, or continue with Google."
        is FirebaseAuthInvalidUserException -> "No account matches this email. Check it, or sign up."
        is FirebaseAuthInvalidCredentialsException ->
            if (error.errorCode == "ERROR_INVALID_EMAIL") "That email address doesn't look right."
            else "Wrong email or password. Try again, or reset your password."
        is FirebaseTooManyRequestsException -> "Too many attempts. Wait a minute and try again."
        is FirebaseNetworkException -> "You're offline. Check your connection and try again."
        else -> fallback
    }
}
