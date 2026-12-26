package com.neonnoir.presentation.auth.forgot

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.firebase.auth.FirebaseAuth
import com.neonnoir.R
import com.neonnoir.databinding.FragmentForgotPasswordBinding
import com.neonnoir.presentation.common.fitSystemBars
import com.neonnoir.presentation.common.motion.enterAsChild
import com.neonnoir.presentation.common.motion.prepareTransitions
import com.neonnoir.presentation.common.motion.shake
import com.neonnoir.presentation.common.views.show
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ForgotPasswordFragment : Fragment(R.layout.fragment_forgot_password) {

    private var _binding: FragmentForgotPasswordBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ForgotPasswordViewModel by viewModels()

    // Slides in over the screen it was opened from
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enterAsChild()
    }

    // Inflates ViewBinding and returns the root view
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentForgotPasswordBinding.inflate(inflater, container, false)
        return binding.root
    }

    // Wires the form; a signed-in user's email is filled in already
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.rootAuth.fitSystemBars(top = true, bottom = true)
        binding.btnBack.setOnClickListener { findNavController().popBackStack() }
        if (binding.etEmail.text.isNullOrEmpty()) binding.etEmail.setText(FirebaseAuth.getInstance().currentUser?.email)
        binding.btnSend.setOnClickListener { send() }
        binding.etEmail.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEND) { send(); true } else false
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.uiState.collect { render(it) } }
        }
        prepareTransitions(view)
    }

    private fun send() = viewModel.send(binding.etEmail.text?.toString().orEmpty().trim())

    // Shows the form, its progress or error, or the confirmation
    private fun render(state: ForgotUiState) {
        val sending = state is ForgotUiState.Sending
        binding.btnSend.isEnabled = !sending
        binding.btnSend.text = if (sending) "Sending…" else "Send reset link"
        val error = (state as? ForgotUiState.Error)?.message
        if (error != null && error != binding.tvError.text.toString()) binding.etEmail.shake()
        binding.tvError.text = error
        binding.tvError.isVisible = error != null
        binding.content.isVisible = state !is ForgotUiState.Sent
        if (state is ForgotUiState.Sent) {
            WindowCompat.getInsetsController(requireActivity().window, binding.root).hide(WindowInsetsCompat.Type.ime())
            binding.layoutSent.show(
                R.drawable.ic_email, "Check your email",
                "If ${state.email} has an account, a link to choose a new password is on its way.",
                "Done", { findNavController().popBackStack() }
            )
        }
    }

    // Cleans up ViewBinding reference to prevent memory leaks
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
