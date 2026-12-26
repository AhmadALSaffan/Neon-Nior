package com.neonnoir.presentation.auth.signup

import com.neonnoir.util.EmailOtpSender
import com.neonnoir.presentation.common.motion.shake
import com.neonnoir.presentation.common.motion.riseIn
import com.neonnoir.presentation.common.motion.prepareTransitions
import com.neonnoir.presentation.common.motion.enterAsChild
import com.neonnoir.presentation.common.fitSystemBars
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.neonnoir.R
import com.neonnoir.Data.auth.AccountRepository
import com.neonnoir.Data.auth.GoogleSignIn
import com.neonnoir.presentation.common.promptSecondFactor
import com.neonnoir.databinding.FragmentSignUpBinding
import com.neonnoir.util.bindPasswordToggle
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SignUpFragment : Fragment(R.layout.fragment_sign_up) {

    private var _binding: FragmentSignUpBinding? = null
    private val binding get() = _binding!!
    private val viewModel: SignUpViewModel by viewModels()

    @Inject lateinit var googleSignIn: GoogleSignIn
    @Inject lateinit var account: AccountRepository

    // Slides in over the screen it was opened from
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enterAsChild()
    }

    // Inflates ViewBinding and returns the root view
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSignUpBinding.inflate(inflater, container, false)
        return binding.root
    }

    // Sets up click listeners and starts observing UI state
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.rootAuth.fitSystemBars(top = true, bottom = true)
        setupClickListeners()
        observeUiState()
        prepareTransitions(view)
    }

    // Wires all button click actions
    private fun setupClickListeners() {
        binding.tvTerms.setOnClickListener { binding.cbTerms.toggle() }
        binding.google.tvGoogle.text = "Sign up with Google"
        binding.btnBack.visibility = if (findNavController().previousBackStackEntry != null) View.VISIBLE else View.GONE
        binding.btnBack.setOnClickListener { findNavController().popBackStack() }
        binding.btnTogglePassword.bindPasswordToggle(binding.etPassword, binding.etConfirm)
        binding.google.btnGoogle.setOnClickListener {
            viewModel.googleStarted()
            viewLifecycleOwner.lifecycleScope.launch {
                viewModel.signUpWithGoogle(googleSignIn.requestIdToken(requireActivity()))
            }
        }
        binding.btnSignUp.setOnClickListener {
            viewModel.signUp(
                name          = binding.etFullName.text.toString().trim(),
                email         = binding.etEmail.text.toString().trim(),
                password      = binding.etPassword.text.toString().trim(),
                confirm       = binding.etConfirm.text.toString().trim(),
                termsAccepted = binding.cbTerms.isChecked
            )
        }
        binding.btnSignIn.setOnClickListener {
            findNavController().navigate(R.id.action_signUp_to_signIn)
        }
    }

    // Observes ViewModel state and updates UI accordingly
    private fun observeUiState() {
        viewLifecycleOwner.lifecycleScope.launchWhenStarted {
            viewModel.uiState.collectLatest { state ->
                when (state) {
                    is SignUpUiState.Loading -> showLoading(true)
                    is SignUpUiState.GoogleLoading -> showGoogleLoading(true)
                    is SignUpUiState.GoogleSuccess -> switchToMainGraph()
                    is SignUpUiState.SecondFactor -> {
                        showGoogleLoading(false)
                        promptSecondFactor(account, state.challenge) { switchToMainGraph() }
                    }
                    is SignUpUiState.Success -> {
                        showLoading(false)
                        val email = binding.etEmail.text.toString().trim()
                        if (EmailOtpSender.isConfigured) navigateToOtp(email) else switchToMainGraph()
                    }
                    is SignUpUiState.Error -> {
                        showLoading(false)
                        showGoogleLoading(false)
                        binding.tvError.text = state.message
                        binding.tvError.riseIn(distanceDp = 6)
                        binding.btnSignUp.shake()
                    }
                    is SignUpUiState.Idle -> {
                        showLoading(false)
                        showGoogleLoading(false)
                    }
                }
            }
        }
    }

    // Navigates to OTP screen passing the registered email as argument
    private fun navigateToOtp(email: String) {
        val action = SignUpFragmentDirections.actionSignUpToOtp(email)
        findNavController().navigate(action)
    }

    // Shows or hides loading state on the sign up button
    private fun showLoading(isLoading: Boolean) {
        binding.btnSignUp.isEnabled = !isLoading
        binding.btnSignUp.text = if (isLoading) "Creating account…" else "Create account"
        binding.tvError.visibility = View.GONE
    }

    // Swaps the Google mark for a spinner and blocks double taps while Google sign-up runs
    private fun showGoogleLoading(isLoading: Boolean) {
        binding.google.btnGoogle.isEnabled = !isLoading
        binding.btnSignUp.isEnabled = !isLoading
        binding.google.ivGoogle.visibility = if (isLoading) View.GONE else View.VISIBLE
        binding.google.pbGoogle.visibility = if (isLoading) View.VISIBLE else View.GONE
        binding.google.tvGoogle.text = if (isLoading) "Signing in…" else "Sign up with Google"
    }

    // Replaces the nav graph with nav_main to enter the app after Google sign-up
    private fun switchToMainGraph() {
        val navController = findNavController()
        navController.graph = navController.navInflater.inflate(R.navigation.nav_main)
    }

    // Clears ViewBinding to prevent memory leaks
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}