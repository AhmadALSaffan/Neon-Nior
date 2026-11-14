package com.neonnoir.Data.repository

import com.google.firebase.auth.FirebaseAuth
import com.neonnoir.Data.auth.AccountRepository
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.neonnoir.Data.model.UserModel
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val userRepository: UserRepository,
    private val account: AccountRepository
) : AuthRepository {

    // Creates Firebase account → sets display name → saves to Realtime DB
    override suspend fun signUpWithEmail(
        name: String,
        email: String,
        password: String
    ): Result<Unit> = try {
        // 1. Create Firebase Auth account
        val result = firebaseAuth
            .createUserWithEmailAndPassword(email, password).await()

        result.user?.let { fbUser ->
            // 2. Set display name on Firebase Auth profile
            val profileUpdate = UserProfileChangeRequest.Builder()
                .setDisplayName(name)
                .build()
            fbUser.updateProfile(profileUpdate).await()

            // 3. Save user data to Firebase Realtime Database
            userRepository.saveUser(
                UserModel(
                    uid         = fbUser.uid,
                    displayName = name,
                    email       = email,
                    photoUrl    = "",
                    createdAt   = System.currentTimeMillis(),
                    lastLoginAt = System.currentTimeMillis()
                )
            )
        }
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    // Signs in → updates lastLoginAt in Realtime DB → asks for the authenticator code when 2FA is on
    override suspend fun signInWithEmail(
        email: String,
        password: String
    ): Result<Unit> = try {
        val result = firebaseAuth
            .signInWithEmailAndPassword(email, password).await()

        result.user?.let { fbUser ->
            userRepository.updateLastLogin(fbUser.uid)
        }
        account.requireSecondFactorIfOn()
    } catch (e: Exception) {
        Result.failure(e)
    }

    // Signs in to Firebase with a Google ID token; first-time users get a profile in Realtime DB; 2FA code when on
    override suspend fun signInWithGoogle(idToken: String): Result<Unit> = try {
        val result = firebaseAuth
            .signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
        result.user?.let { fbUser ->
            if (result.additionalUserInfo?.isNewUser == true) {
                val now = System.currentTimeMillis()
                userRepository.saveUser(
                    UserModel(
                        uid         = fbUser.uid,
                        displayName = fbUser.displayName.orEmpty(),
                        email       = fbUser.email.orEmpty(),
                        photoUrl    = fbUser.photoUrl?.toString().orEmpty(),
                        createdAt   = now,
                        lastLoginAt = now
                    )
                )
            } else {
                userRepository.updateLastLogin(fbUser.uid)
            }
        }
        account.requireSecondFactorIfOn()
    } catch (e: Exception) {
        Result.failure(e)
    }

    // Signs out from Firebase Auth
    override suspend fun signOut() {
        firebaseAuth.signOut()
    }

    override fun isLoggedIn(): Boolean = firebaseAuth.currentUser != null
}