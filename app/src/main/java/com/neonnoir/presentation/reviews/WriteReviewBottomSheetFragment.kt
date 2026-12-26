package com.neonnoir.presentation.reviews

import com.neonnoir.presentation.common.motion.shake
import com.neonnoir.presentation.common.motion.pop
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetBehavior
import androidx.core.view.isVisible
import android.view.HapticFeedbackConstants
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import androidx.core.content.ContextCompat
import androidx.fragment.app.viewModels
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.neonnoir.R
import com.neonnoir.presentation.common.fitSheet
import com.neonnoir.databinding.FragmentWriteReviewBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class WriteReviewBottomSheetFragment : BottomSheetDialogFragment() {

    // Apply the custom NeonNoir bottom sheet theme (rounded corners + slide-up animation)
    override fun getTheme(): Int = R.style.Theme_NeonNoir_BottomSheet  // maps to "Theme.NeonNoir.BottomSheet"

    private var _binding: FragmentWriteReviewBinding? = null
    private val binding get() = _binding!!

    // Use the parent fragment's (ReviewsFragment) ViewModel scope so state is shared
    private val viewModel: ReviewsViewModel by viewModels(
        ownerProducer = { requireParentFragment() }
    )

    private var selectedRating: Float = 0f

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentWriteReviewBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        dialog?.fitSheet(binding.root)
        (dialog as? BottomSheetDialog)?.behavior?.apply {
            state = BottomSheetBehavior.STATE_EXPANDED
            skipCollapsed = true
        }
        setupStarSelector()
        setupSubmitButton()
        observeSubmitState()
    }

    // Wires the 5 star ImageButtons so tapping star N fills stars 1-N and clears N+1 to 5
    private fun setupStarSelector() {
        val starButtons = listOf(
            binding.ibStar1,
            binding.ibStar2,
            binding.ibStar3,
            binding.ibStar4,
            binding.ibStar5
        )

        starButtons.forEachIndexed { index, button ->
            button.setOnClickListener {
                val before = selectedRating.toInt()
                selectedRating = (index + 1).toFloat()
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                updateStarDisplay(starButtons, index + 1)
                // Newly lit stars pop one after another
                starButtons.forEachIndexed { i, star -> if (i in before..index) star.postDelayed({ star.pop(0.6f) }, (i - before) * 35L) }
                binding.tvError.isVisible = false
            }
        }
    }

    // Tints filled stars with primary color and the rest dim
    private fun updateStarDisplay(stars: List<ImageButton>, filledCount: Int) {
        val primaryColor = ContextCompat.getColor(requireContext(), R.color.primary)
        val dimColor = ContextCompat.getColor(requireContext(), R.color.surface_bright)
        stars.forEachIndexed { index, button ->
            button.setColorFilter(if (index < filledCount) primaryColor else dimColor)
        }
    }

    // Validates input and delegates submission to the ViewModel
    private fun setupSubmitButton() {
        binding.btnSubmitReview.setOnClickListener {
            val text = binding.etReviewText.text.toString().trim()
            if (selectedRating == 0f) {
                fail("Choose how many stars it gets.")
                binding.rowStars.shake()
                return@setOnClickListener
            }
            if (text.isBlank()) {
                fail("Write a line or two first.")
                binding.etReviewText.shake()
                return@setOnClickListener
            }
            viewModel.submitReview(selectedRating, text)
        }
    }

    // Explains what's missing or went wrong, inside the sheet
    private fun fail(message: String) {
        binding.tvError.text = message
        binding.tvError.isVisible = true
    }

    // Observes submit state to close the sheet on success or show error
    private fun observeSubmitState() {
        viewModel.submitState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is SubmitState.Loading -> {
                    binding.btnSubmitReview.isEnabled = false
                    binding.btnSubmitReview.text = "Posting…"
                }
                is SubmitState.Success -> {
                    viewModel.resetSubmitState()
                    dismiss()
                }
                is SubmitState.Error -> {
                    binding.btnSubmitReview.isEnabled = true
                    binding.btnSubmitReview.text = "Post review"
                    fail(state.message)
                    viewModel.resetSubmitState()
                }
                else -> {
                    binding.btnSubmitReview.isEnabled = true
                    binding.btnSubmitReview.text = "Post review"
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "WriteReviewBottomSheet"
    }
}
