package com.neonnoir.presentation.auth.signin

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.neonnoir.Data.auth.AccountRepository
import com.neonnoir.Data.auth.GoogleSignIn
import com.neonnoir.presentation.common.promptSecondFactor
import com.neonnoir.R
import com.neonnoir.databinding.FragmentSignInBinding
import com.neonnoir.util.bindPasswordToggle
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SignInFragment : Fragment(R.layout.fragment_sign_in) {

    private var _binding: FragmentSignInBinding? = null
    private val binding get() = _binding!!
    private val viewModel: SignInViewModel by viewModels()

    @Inject lateinit var googleSignIn: GoogleSignIn
    @Inject lateinit var account: AccountRepository

    // Inflates ViewBinding and returns the root view
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSignInBinding.inflate(inflater, container, false)
        return binding.root
    }

    // Sets up click listeners and starts observing UI state
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupClickListeners()
        observeUiState()
    }

    // Wires all button and link click actions
    private fun setupClickListeners() {
        binding.btnBack.visibility = if (findNavController().previousBackStackEntry != null) View.VISIBLE else View.GONE
        binding.btnBack.setOnClickListener { findNavController().popBackStack() }
        binding.btnTogglePassword.bindPasswordToggle(binding.etPassword)
        binding.btnGoogle.setOnClickListener {
            viewModel.googleStarted()
            viewLifecycleOwner.lifecycleScope.launch {
                viewModel.signInWithGoogle(googleSignIn.requestIdToken(requireActivity()))
            }
        }
        binding.btnSignIn.setOnClickListener {
            val email = binding.etEmail.text.toString().trim()
            val password = binding.etPassword.text.toString().trim()
            viewModel.signIn(email, password)
        }
        binding.tvSignUpLink.setOnClickListener {
            findNavController().navigate(R.id.action_signIn_to_signUp)
        }
        binding.tvForgot.setOnClickListener {
            findNavController().navigate(R.id.action_signIn_to_forgot)
        }
    }

    // Observes ViewModel state and updates UI accordingly
    private fun observeUiState() {
        viewLifecycleOwner.lifecycleScope.launchWhenStarted {
            viewModel.uiState.collectLatest { state ->
                when (state) {
                    is SignInUiState.Loading -> showLoading(true)
                    is SignInUiState.GoogleLoading -> showGoogleLoading(true)
                    is SignInUiState.SecondFactor -> {
                        showLoading(false)
                        showGoogleLoading(false)
                        promptSecondFactor(account, state.challenge) { switchToMainGraph() }
                    }
                    is SignInUiState.Success -> switchToMainGraph()
                    is SignInUiState.Error   -> {
                        showLoading(false)
                        showGoogleLoading(false)
                        Snackbar.make(binding.root, state.message, Snackbar.LENGTH_LONG).show()
                    }
                    is SignInUiState.Idle -> {
                        showLoading(false)
                        showGoogleLoading(false)
                    }
                }
            }
        }
    }

    // Shows or hides the loading state on the sign in button
    private fun showLoading(isLoading: Boolean) {
        binding.btnSignIn.isEnabled = !isLoading
        binding.btnSignIn.text = if (isLoading) "Signing in…" else "Sign in"
    }

    // Swaps the Google mark for a spinner and blocks double taps while Google sign-in runs
    private fun showGoogleLoading(isLoading: Boolean) {
        binding.btnGoogle.isEnabled = !isLoading
        binding.btnSignIn.isEnabled = !isLoading
        binding.ivGoogle.visibility = if (isLoading) View.GONE else View.VISIBLE
        binding.pbGoogle.visibility = if (isLoading) View.VISIBLE else View.GONE
        binding.tvGoogle.text = if (isLoading) "Signing in…" else "Continue with Google"
    }

    // Replaces nav graph with nav_main to enter the main app
    private fun switchToMainGraph() {
        val navController = findNavController()
        val graph = navController.navInflater.inflate(R.navigation.nav_main)
        navController.graph = graph
    }

    // Clears ViewBinding to prevent memory leaks
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}