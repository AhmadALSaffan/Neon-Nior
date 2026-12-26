package com.neonnoir.presentation.common

import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.neonnoir.presentation.common.motion.shake
import android.text.InputType
import android.view.View
import android.view.WindowManager
import androidx.annotation.DrawableRes
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.neonnoir.Data.auth.AccountRepository
import com.neonnoir.Data.auth.SecondFactorChallenge
import com.neonnoir.R
import com.neonnoir.databinding.SheetCodePromptBinding
import kotlinx.coroutines.launch

// Asks for one value (a 6-digit code or a password) in a bottom sheet and keeps it open until submit succeeds
fun Fragment.showValuePrompt(
    title: String,
    body: String,
    actionLabel: String,
    password: Boolean,
    @DrawableRes icon: Int = R.drawable.ic_lock,
    onSubmit: suspend (String) -> Result<Unit>,
    onCancel: (() -> Unit)? = null,
    onSuccess: () -> Unit
) {
    var succeeded = false
    val dialog = BottomSheetDialog(requireContext())
    val sheet = SheetCodePromptBinding.inflate(layoutInflater)
    sheet.ivIcon.setImageResource(icon)
    sheet.tvTitle.text = title
    sheet.tvBody.text = body
    sheet.btnSubmit.text = actionLabel
    sheet.etValue.hint = if (password) "Your password" else "123456"
    sheet.etValue.inputType = if (password) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
    else InputType.TYPE_CLASS_NUMBER
    if (!password) sheet.etValue.letterSpacing = 0.3f
    sheet.btnSubmit.setOnClickListener {
        val value = sheet.etValue.text?.toString().orEmpty()
        if (value.isBlank()) return@setOnClickListener
        sheet.tvError.visibility = View.GONE
        sheet.pbSubmit.visibility = View.VISIBLE
        sheet.btnSubmit.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch {
            val result = onSubmit(value)
            sheet.pbSubmit.visibility = View.GONE
            sheet.btnSubmit.isEnabled = true
            result.onSuccess {
                succeeded = true
                dialog.dismiss()
                onSuccess()
            }.onFailure { e ->
                sheet.tvError.text = AccountRepository.messageFor(e)
                sheet.tvError.visibility = View.VISIBLE
                sheet.etValue.shake()
            }
        }
    }
    dialog.setOnDismissListener { if (!succeeded) onCancel?.invoke() }
    dialog.setContentView(sheet.root)
    dialog.fitSheet(sheet.root)
    dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
    dialog.behavior.skipCollapsed = true
    dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    dialog.show()
    sheet.etValue.requestFocus()
}

// Asks for the authenticator code; when signingIn, closing the sheet cancels the sign-in
fun Fragment.promptSecondFactor(
    account: AccountRepository,
    challenge: SecondFactorChallenge,
    signingIn: Boolean = true,
    onSuccess: () -> Unit
) {
    showValuePrompt(
        title = "Enter your code",
        body = "Two-step verification is on. Open your authenticator app and type the 6-digit code for Neon Noir.",
        actionLabel = "Verify",
        password = false,
        onSubmit = { code -> account.resolveSecondFactor(challenge, code) },
        onCancel = if (signingIn) ({ account.abandonSecondFactor() }) else null,
        onSuccess = onSuccess
    )
}
