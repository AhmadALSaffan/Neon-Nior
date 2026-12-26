package com.neonnoir.Data.auth

import android.content.Context
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.database.FirebaseDatabase
import com.neonnoir.domain.auth.Totp
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

data class SecondFactorChallenge(val uid: String)

class SecondFactorRequired(val challenge: SecondFactorChallenge) : Exception("A code from your authenticator app is needed")

class ReauthRequired : Exception("Please sign in again to continue")

class WrongCode : Exception("That code didn't match")

sealed interface TwoFactorState {
    data object SignedOut : TwoFactorState
    data object Off : TwoFactorState
    data class On(val since: Long?) : TwoFactorState
}

data class TotpSetup(val secret: String, val qrUrl: String) {
    val key: String get() = secret
}

// Authenticator-app two-step verification done by the app (RFC 6238), so it needs no paid Firebase plan.
// The secret lives in Realtime Database at twoFactor/{uid}; database rules must limit it to its owner.
@Singleton
class AccountRepository @Inject constructor(
    private val auth: FirebaseAuth,
    @ApplicationContext context: Context
) {

    private val db get() = FirebaseDatabase.getInstance().reference
    private val prefs = context.getSharedPreferences("two_factor", Context.MODE_PRIVATE)

    // Reports whether two-step verification is on for the signed-in user
    suspend fun twoFactorState(): TwoFactorState {
        val user = auth.currentUser ?: return TwoFactorState.SignedOut
        val node = runCatching { db.child(NODE).child(user.uid).get().await() }.getOrNull()
            ?: return TwoFactorState.Off
        if (node.child("secret").getValue(String::class.java).isNullOrBlank()) return TwoFactorState.Off
        return TwoFactorState.On(node.child("enabledAt").getValue(Long::class.java))
    }

    // Lists how the signed-in user can prove who they are: "google.com" and/or "password"
    fun providers(): Set<String> = auth.currentUser?.providerData?.map { it.providerId }?.toSet().orEmpty()

    // Called right after a password or Google sign-in: if 2FA is on, holds the sign-in open until the code is entered
    suspend fun requireSecondFactorIfOn(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return when (twoFactorState()) {
            is TwoFactorState.On -> {
                prefs.edit().putString(KEY_PENDING, uid).apply()
                Result.failure(SecondFactorRequired(SecondFactorChallenge(uid)))
            }
            else -> Result.success(Unit)
        }
    }

    // After re-authenticating, returns a challenge when 2FA is on (no sign-out if it's cancelled)
    suspend fun challengeIfOn(): SecondFactorChallenge? =
        auth.currentUser?.uid?.takeIf { twoFactorState() is TwoFactorState.On }?.let { SecondFactorChallenge(it) }

    // Checks the authenticator code for a challenge and completes the held sign-in
    suspend fun resolveSecondFactor(challenge: SecondFactorChallenge, code: String): Result<Unit> = runAuth {
        verifyCode(challenge.uid, code)
        prefs.edit().remove(KEY_PENDING).apply()
    }

    // Cancels a sign-in that stopped at the code step, so it can't be used without the code
    fun abandonSecondFactor() {
        if (prefs.getString(KEY_PENDING, null) != null) auth.signOut()
        prefs.edit().remove(KEY_PENDING).apply()
    }

    // On app start: a sign-in left at the code step (app closed mid-way) is signed out
    fun dropUnfinishedSignIn() {
        if (prefs.getString(KEY_PENDING, null) == null) return
        auth.signOut()
        prefs.edit().remove(KEY_PENDING).apply()
    }

    // Creates a new authenticator secret and its QR link (nothing is saved until the first code checks out)
    fun startTotpSetup(): Result<TotpSetup> = runCatching {
        val user = auth.currentUser ?: throw ReauthRequired()
        val secret = Totp.newSecret()
        TotpSetup(secret, Totp.uri(secret, user.email ?: user.uid, ISSUER))
    }

    // Confirms the first code from the authenticator app, then saves the secret and turns 2FA on
    suspend fun finishTotpSetup(setup: TotpSetup, code: String): Result<Unit> = runAuth {
        val uid = auth.currentUser?.uid ?: throw ReauthRequired()
        val step = Totp.matchStep(setup.secret, code, System.currentTimeMillis()) ?: throw WrongCode()
        db.child(NODE).child(uid).setValue(
            mapOf("secret" to setup.secret, "enabledAt" to System.currentTimeMillis(), "lastStep" to step)
        ).await()
    }

    // Turns 2FA off after checking a current code
    suspend fun disableTotp(code: String): Result<Unit> = runAuth {
        val uid = auth.currentUser?.uid ?: throw ReauthRequired()
        verifyCode(uid, code)
        db.child(NODE).child(uid).removeValue().await()
    }

    // Confirms it's really the user, with their password
    suspend fun reauthenticateWithPassword(password: String): Result<Unit> = runAuth {
        val user = auth.currentUser!!
        user.reauthenticate(EmailAuthProvider.getCredential(user.email.orEmpty(), password)).await()
    }

    // Confirms it's really the user, with a fresh Google token
    suspend fun reauthenticateWithGoogle(idToken: String): Result<Unit> = runAuth {
        auth.currentUser!!.reauthenticate(GoogleAuthProvider.getCredential(idToken, null)).await()
    }

    // Emails a link for choosing a new password
    suspend fun sendPasswordReset(email: String): Result<Unit> = runAuth {
        auth.sendPasswordResetEmail(email).await()
        Unit
    }

    // Deletes the user's reviews, 2FA secret and profile record, then the Firebase account itself (needs a recent sign-in)
    suspend fun deleteAccount(): Result<Unit> = runAuth {
        val user = auth.currentUser!!
        val uid = user.uid
        val mine = db.child("userReviews").child(uid).get().await()
        for (entry in mine.children) {
            val reviewId = entry.key ?: continue
            val imdbId = entry.getValue(String::class.java) ?: continue
            db.child("reviews").child(imdbId).child("reviews").child(reviewId).removeValue().await()
        }
        db.child("userReviews").child(uid).removeValue().await()
        db.child(NODE).child(uid).removeValue().await()
        db.child("users").child(uid).removeValue().await()
        user.delete().await()
    }

    // Checks a code against the stored secret and refuses a code that was already used
    private suspend fun verifyCode(uid: String, code: String) {
        val node = db.child(NODE).child(uid).get().await()
        val secret = node.child("secret").getValue(String::class.java) ?: throw WrongCode()
        val lastStep = node.child("lastStep").getValue(Long::class.java) ?: Long.MIN_VALUE
        val step = Totp.matchStep(secret, code, System.currentTimeMillis()) ?: throw WrongCode()
        if (step <= lastStep) throw WrongCode()
        db.child(NODE).child(uid).child("lastStep").setValue(step).await()
    }

    // Runs a Firebase call and turns its failures into ones the screens understand
    private suspend fun <T> runAuth(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: FirebaseAuthRecentLoginRequiredException) {
        Result.failure(ReauthRequired())
    } catch (e: Exception) {
        Result.failure(e)
    }

    companion object {
        const val ISSUER = "Neon Noir"
        private const val NODE = "twoFactor"
        private const val KEY_PENDING = "pending_uid"

        // Turns account and 2FA failures into a short message a person can act on
        fun messageFor(error: Throwable): String {
            val code = (error as? FirebaseAuthException)?.errorCode.orEmpty()
            return when {
                error is WrongCode -> "That code didn't match. Use the current 6-digit code from your authenticator app."
                error is ReauthRequired -> "Please sign in again to continue."
                error is FirebaseNetworkException -> "You're offline. Check your connection and try again."
                code == "ERROR_WRONG_PASSWORD" || code == "ERROR_INVALID_CREDENTIAL" -> "That password isn't right."
                error.message.orEmpty().contains("Permission denied", true) ->
                    "The database refused this. Check the Realtime Database rules for twoFactor/{uid}."
                else -> AuthErrors.message(error, "Something went wrong. Try again.")
            }
        }
    }
}
