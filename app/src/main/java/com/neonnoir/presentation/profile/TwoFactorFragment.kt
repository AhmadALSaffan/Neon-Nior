package com.neonnoir.presentation.profile

import com.neonnoir.presentation.common.motion.shake
import com.neonnoir.presentation.common.motion.pop
import com.neonnoir.presentation.common.motion.riseIn
import com.neonnoir.presentation.common.motion.prepareTransitions
import com.neonnoir.presentation.common.motion.enterAsChild
import com.neonnoir.presentation.common.fitSystemBars
import androidx.core.view.isVisible
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.neonnoir.R
import com.neonnoir.databinding.FragmentTwoFactorBinding
import com.neonnoir.presentation.common.noirSnackbar
import com.neonnoir.presentation.common.showValuePrompt
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@AndroidEntryPoint
class TwoFactorFragment : Fragment(R.layout.fragment_two_factor) {

    private var _binding: FragmentTwoFactorBinding? = null
    private val binding get() = _binding!!

    private val viewModel: TwoFactorViewModel by viewModels()
    private var wasOn = false

    // Slides in over the screen it was opened from
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enterAsChild()
    }

    // Inflates ViewBinding and returns the root view
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentTwoFactorBinding.inflate(inflater, container, false)
        return binding.root
    }

    // Wires the buttons and renders each state
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.rootTwoFactor.fitSystemBars(top = true, bottom = true)
        prepareTransitions(view)
        binding.btnBack.setOnClickListener { findNavController().popBackStack() }
        binding.btnCancelSetup.setOnClickListener { viewModel.cancelSetup() }
        viewModel.ui.observe(viewLifecycleOwner) { render(it) }
        viewModel.busy.observe(viewLifecycleOwner) { busy ->
            binding.pbBusy.visibility = if (busy) View.VISIBLE else View.GONE
            binding.btnPrimary.isEnabled = !busy
        }
        viewModel.error.observe(viewLifecycleOwner) { message ->
            binding.tvError.text = message
            binding.tvError.visibility = if (message == null) View.GONE else View.VISIBLE
            if (message != null) binding.btnPrimary.shake()
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        is TwoFactorEvent.Message -> noirSnackbar(binding.root, event.text).show()
                    }
                }
            }
        }
    }

    // Shows the status card and the right action for the current state
    private fun render(state: TwoFactorUi) {
        val settingUp = state is TwoFactorUi.SettingUp
        if (settingUp && !binding.layoutSetup.isVisible) binding.layoutSetup.riseIn() else binding.layoutSetup.isVisible = settingUp
        binding.btnCancelSetup.isVisible = settingUp
        binding.btnPrimary.visibility = View.VISIBLE
        val on = state is TwoFactorUi.On
        if (on && !wasOn) binding.ivStatus.pop(0.6f)
        wasOn = on
        binding.ivStatus.setColorFilter(ContextCompat.getColor(requireContext(), if (on) R.color.success else R.color.on_surface_variant))
        when (state) {
            TwoFactorUi.Loading -> {
                status("Checking…", "")
                binding.btnPrimary.visibility = View.GONE
            }
            TwoFactorUi.SignedOut -> {
                status("Sign in first", "Two-step verification protects an account, so sign in to turn it on.")
                binding.btnPrimary.visibility = View.GONE
            }
            TwoFactorUi.Off -> {
                status("Off", "After your password or Google, also ask for a 6-digit code from an authenticator app like Google Authenticator, Microsoft Authenticator or Authy.")
                primary("Set up authenticator app") { viewModel.startSetup() }
            }
            is TwoFactorUi.SettingUp -> {
                status("Almost there", "Add Neon Noir to your authenticator app, then enter the code it shows.")
                binding.ivQr.setImageBitmap(qr(state.setup.qrUrl))
                binding.tvKey.text = state.setup.key.chunked(4).joinToString(" ")
                binding.tvKey.setOnClickListener { copyKey(state.setup.key) }
                binding.btnOpenApp.setOnClickListener {
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, state.setup.qrUrl.toUri())) }
                        .onFailure { noirSnackbar(binding.root, "No authenticator app found. Scan the code or type the key.").show() }
                }
                binding.etCode.text = null
                primary("Turn on") { viewModel.confirm(binding.etCode.text?.toString().orEmpty()) }
            }
            is TwoFactorUi.On -> {
                val since = state.since?.takeIf { it > 0 }?.let { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it)) }
                status("On", "Signing in asks for a code from your authenticator app" + (since?.let { ", since $it." } ?: "."))
                primary("Turn off") { askCodeToTurnOff() }
            }
        }
    }

    // Asks for a current code before turning two-step verification off
    private fun askCodeToTurnOff() {
        showValuePrompt(
            title = "Turn off two-step verification?",
            body = "Enter the current 6-digit code from your authenticator app to confirm.",
            actionLabel = "Turn off",
            password = false,
            onSubmit = { code -> viewModel.turnOff(code) },
            onSuccess = {}
        )
    }

    // Fills the status card
    private fun status(title: String, body: String) {
        binding.tvStatus.text = title
        binding.tvStatusBody.text = body
        binding.tvStatusBody.visibility = if (body.isEmpty()) View.GONE else View.VISIBLE
    }

    // Sets the main button's label and action
    private fun primary(label: String, action: () -> Unit) {
        binding.tvPrimary.text = label
        binding.btnPrimary.setOnClickListener { action() }
    }

    // Draws the otpauth link as a black-on-white QR code
    private fun qr(text: String): Bitmap {
        val size = 512
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
        val pixels = IntArray(size * size) { i -> if (matrix[i % size, i / size]) Color.BLACK else Color.WHITE }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    // Copies the setup key so it can be pasted into an authenticator app
    private fun copyKey(key: String) {
        val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Neon Noir setup key", key))
        noirSnackbar(binding.root, "Key copied").show()
    }

    // Cleans up ViewBinding reference to prevent memory leaks
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
