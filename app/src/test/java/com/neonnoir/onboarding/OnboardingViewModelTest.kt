package com.neonnoir.onboarding

import com.neonnoir.Data.auth.GoogleProblem
import com.neonnoir.Data.auth.GoogleSignInException
import com.neonnoir.Data.onboarding.OnboardingRepository
import com.neonnoir.Data.repository.AuthRepository
import com.neonnoir.presentation.onboarding.OnboardingEffect
import com.neonnoir.presentation.onboarding.OnboardingEvent
import com.neonnoir.presentation.onboarding.OnboardingViewModel
import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {

    private class FakeRepo : OnboardingRepository {
        var done = false

        // Reports the in-memory flag
        override fun isDone() = done

        // Sets the in-memory flag
        override fun markDone() { done = true }
    }

    private class FakeAuth(private val googleResult: Result<Unit> = Result.success(Unit)) : AuthRepository {
        var googleToken: String? = null

        // Not used by the onboarding
        override suspend fun signInWithEmail(email: String, password: String) = Result.success(Unit)

        // Not used by the onboarding
        override suspend fun signUpWithEmail(name: String, email: String, password: String) = Result.success(Unit)

        // Records the token and returns the scripted result
        override suspend fun signInWithGoogle(idToken: String): Result<Unit> { googleToken = idToken; return googleResult }

        // Not used by the onboarding
        override suspend fun signOut() = Unit

        // Not used by the onboarding
        override fun isLoggedIn() = googleToken != null
    }

    // Routes viewModelScope to a test dispatcher
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    // Restores the main dispatcher
    @After
    fun tearDown() = Dispatchers.resetMain()

    // Steps forward and back within the three pages
    @Test
    fun pagingStaysInRange() {
        val vm = OnboardingViewModel(FakeRepo(), FakeAuth())
        vm.onEvent(OnboardingEvent.Back)
        assertEquals(0, vm.uiState.value.currentPage)
        repeat(5) { vm.onEvent(OnboardingEvent.Next) }
        assertEquals(2, vm.uiState.value.currentPage)
        assertTrue(vm.uiState.value.isLastPage)
        vm.onEvent(OnboardingEvent.Back)
        assertEquals(1, vm.uiState.value.currentPage)
    }

    // Lands on the last page, where the user still chooses how to continue
    @Test
    fun skipGoesToLastPageWithoutFinishing() {
        val repo = FakeRepo()
        val vm = OnboardingViewModel(repo, FakeAuth())
        vm.onEvent(OnboardingEvent.Skip)
        assertTrue(vm.uiState.value.isLastPage)
        assertFalse(repo.done)
    }

    // Marks the onboarding done and leaves for sign up
    @Test
    fun createAccountFinishesAndNavigates() = runTest {
        val repo = FakeRepo()
        val vm = OnboardingViewModel(repo, FakeAuth())
        vm.onEvent(OnboardingEvent.CreateAccount)
        assertEquals(OnboardingEffect.NavigateToSignUp, vm.effects.first())
        assertTrue(repo.done)
    }

    // Marks the onboarding done and leaves for sign in
    @Test
    fun signInFinishesAndNavigates() = runTest {
        val repo = FakeRepo()
        val vm = OnboardingViewModel(repo, FakeAuth())
        vm.onEvent(OnboardingEvent.SignIn)
        assertEquals(OnboardingEffect.NavigateToSignIn, vm.effects.first())
        assertTrue(repo.done)
    }

    // Marks the onboarding done and keeps the guest path to Home
    @Test
    fun browseAsGuestFinishesAndGoesHome() = runTest {
        val repo = FakeRepo()
        val vm = OnboardingViewModel(repo, FakeAuth())
        vm.onEvent(OnboardingEvent.BrowseAsGuest)
        assertEquals(OnboardingEffect.NavigateHome, vm.effects.first())
        assertTrue(repo.done)
    }

    // Opens the Google sheet first, then signs in with its token and goes Home
    @Test
    fun googleIsTheMainPathAndGoesHome() = runTest {
        val repo = FakeRepo()
        val auth = FakeAuth()
        val vm = OnboardingViewModel(repo, auth)
        vm.onEvent(OnboardingEvent.ContinueWithGoogle)
        assertTrue(vm.uiState.value.googleInFlight)
        assertEquals(OnboardingEffect.LaunchGoogleSignIn, vm.effects.first())
        vm.onEvent(OnboardingEvent.GoogleTokenReceived(Result.success("token-123")))
        assertEquals(OnboardingEffect.NavigateHome, vm.effects.first())
        assertEquals("token-123", auth.googleToken)
        assertTrue(repo.done)
        assertFalse(vm.uiState.value.googleInFlight)
    }

    // Stays on the page silently when the user closes the Google sheet
    @Test
    fun cancelledGoogleStaysQuiet() = runTest {
        val repo = FakeRepo()
        val vm = OnboardingViewModel(repo, FakeAuth())
        vm.onEvent(OnboardingEvent.ContinueWithGoogle)
        vm.effects.first()
        vm.onEvent(OnboardingEvent.GoogleTokenReceived(Result.failure(GoogleSignInException(GoogleProblem.Cancelled))))
        assertFalse(vm.uiState.value.googleInFlight)
        assertFalse(repo.done)
        vm.onEvent(OnboardingEvent.SignIn)
        assertEquals(OnboardingEffect.NavigateToSignIn, vm.effects.first())
    }

    // Explains that Google is not configured instead of failing silently
    @Test
    fun unconfiguredGoogleShowsAMessage() = runTest {
        val vm = OnboardingViewModel(FakeRepo(), FakeAuth())
        vm.onEvent(OnboardingEvent.GoogleTokenReceived(Result.failure(GoogleSignInException(GoogleProblem.NotConfigured))))
        val effect = vm.effects.first()
        assertTrue(effect is OnboardingEffect.ShowMessage && effect.text.contains("isn't set up"))
    }

    // Replayed from Profile, the last page closes instead of offering sign-in
    @Test
    fun replayClosesOnDone() = runTest {
        val repo = FakeRepo()
        val vm = OnboardingViewModel(repo, FakeAuth(), SavedStateHandle(mapOf("replay" to true)))
        assertTrue(vm.uiState.value.replay)
        vm.onEvent(OnboardingEvent.Done)
        assertEquals(OnboardingEffect.Close, vm.effects.first())
        assertFalse(repo.done)
    }
}
