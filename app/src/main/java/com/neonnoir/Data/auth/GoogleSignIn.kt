package com.neonnoir.Data.auth

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.neonnoir.BuildConfig
import javax.inject.Inject
import javax.inject.Singleton

enum class GoogleProblem { NotConfigured, Cancelled, NoAccount, Network, Other }

class GoogleSignInException(val problem: GoogleProblem, cause: Throwable? = null) : Exception(problem.name, cause)

@Singleton
class GoogleSignIn @Inject constructor() {

    // Shows the Google account sheet and returns an ID token for Firebase; needs an Activity context
    suspend fun requestIdToken(activityContext: Context): Result<String> {
        val clientId = webClientId(activityContext)
        if (clientId.isBlank()) return Result.failure(GoogleSignInException(GoogleProblem.NotConfigured))
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(clientId).build())
            .build()
        return try {
            val credential = CredentialManager.create(activityContext).getCredential(activityContext, request).credential
            if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                Result.success(GoogleIdTokenCredential.createFrom(credential.data).idToken)
            } else {
                Result.failure(GoogleSignInException(GoogleProblem.Other))
            }
        } catch (e: GetCredentialCancellationException) {
            Log.i(TAG, "Google sign-in cancelled")
            Result.failure(GoogleSignInException(GoogleProblem.Cancelled, e))
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google account available", e)
            Result.failure(GoogleSignInException(GoogleProblem.NoAccount, e))
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Google sign-in failed: ${e.type}", e)
            Result.failure(GoogleSignInException(GoogleProblem.Other, e))
        }
    }

    // Uses GOOGLE_WEB_CLIENT_ID when set, otherwise the web client ID generated from google-services.json
    private fun webClientId(context: Context): String {
        if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()) return BuildConfig.GOOGLE_WEB_CLIENT_ID
        val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        return if (id != 0) context.getString(id) else ""
    }

    companion object {

        private const val TAG = "GoogleSignIn"

        // Turns a sign-in failure into a short message, or null when the user simply closed the sheet
        fun messageFor(error: Throwable): String? = when ((error as? GoogleSignInException)?.problem) {
            GoogleProblem.Cancelled -> null
            GoogleProblem.NotConfigured -> "Google sign-in isn't set up in this build yet. Use email for now."
            GoogleProblem.NoAccount -> "No Google account on this phone. Add one in Settings, or use email."
            GoogleProblem.Network -> "You're offline. Check your connection and try again."
            GoogleProblem.Other -> "Google sign-in didn't work. Try again or use email."
            null -> AuthErrors.message(error, "Google sign-in didn't work. Try again or use email.")
        }
    }
}
