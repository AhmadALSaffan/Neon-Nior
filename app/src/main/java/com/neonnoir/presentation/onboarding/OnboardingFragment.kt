package com.neonnoir.presentation.onboarding

import com.neonnoir.presentation.common.motion.leaveForChild
import com.neonnoir.presentation.common.motion.enterAsChild
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.core.net.toUri
import androidx.navigation.NavDeepLinkRequest
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.neonnoir.Data.auth.AccountRepository
import com.neonnoir.Data.auth.GoogleSignIn
import com.neonnoir.presentation.common.promptSecondFactor
import com.neonnoir.R
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class OnboardingFragment : Fragment() {

    private val viewModel: OnboardingViewModel by viewModels()

    @Inject lateinit var googleSignIn: GoogleSignIn
    @Inject lateinit var account: AccountRepository

    private val backToPreviousPage = object : OnBackPressedCallback(false) {
        // Steps back one page instead of leaving the onboarding
        override fun handleOnBackPressed() = viewModel.onEvent(OnboardingEvent.Back)
    }

    // Slides in when replayed from Profile, and out to the sign-in screens
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enterAsChild()
    }

    // Hosts the Compose onboarding inside the main navigation graph
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                NoirTheme {
                    val uiState by viewModel.uiState.collectAsState()
                    OnboardingScreen(uiState = uiState, onEvent = viewModel::onEvent)
                }
            }
        }

    // Wires back navigation between pages, the Google sheet, messages and the exits
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, backToPreviousPage)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { backToPreviousPage.isEnabled = it.currentPage > 0 } }
                launch {
                    viewModel.effects.collect { effect ->
                        when (effect) {
                            OnboardingEffect.LaunchGoogleSignIn -> launch {
                                viewModel.onEvent(OnboardingEvent.GoogleTokenReceived(googleSignIn.requestIdToken(requireActivity())))
                            }
                            is OnboardingEffect.ShowMessage -> Snackbar.make(view, effect.text, Snackbar.LENGTH_LONG).show()
                            is OnboardingEffect.SecondFactor -> promptSecondFactor(account, effect.challenge) { viewModel.secondFactorPassed() }
                            OnboardingEffect.NavigateToSignUp -> openAuthScreen(SIGN_UP_URI)
                            OnboardingEffect.NavigateToSignIn -> openAuthScreen(SIGN_IN_URI)
                            OnboardingEffect.NavigateHome -> findNavController().navigate(R.id.action_onboarding_to_home)
                            OnboardingEffect.Close -> findNavController().popBackStack()
                        }
                    }
                }
            }
        }
    }

    // Opens sign up or sign in, which live in the included auth graph, keeping the onboarding underneath for Back
    private fun openAuthScreen(uri: String) {
        leaveForChild()
        findNavController().navigate(NavDeepLinkRequest.Builder.fromUri(uri.toUri()).build())
    }

    private companion object {
        const val SIGN_IN_URI = "neonnoir://auth/sign-in"
        const val SIGN_UP_URI = "neonnoir://auth/sign-up"
    }
}
