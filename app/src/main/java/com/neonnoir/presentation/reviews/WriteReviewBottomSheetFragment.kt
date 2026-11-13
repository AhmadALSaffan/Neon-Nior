package com.neonnoir.presentation.reviews

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import androidx.core.content.ContextCompat
import androidx.fragment.app.viewModels
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.snackbar.Snackbar
import com.neonnoir.R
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
                selectedRating = (index + 1).toFloat()
                updateStarDisplay(starButtons, index + 1)
            }
        }
    }

    // Tints filled stars with primary color and unfilled stars with outline_variant
    private fun updateStarDisplay(stars: List<ImageButton>, filledCount: Int) {
        val primaryColor = ContextCompat.getColor(requireContext(), R.color.primary)
        val dimColor = ContextCompat.getColor(requireContext(), R.color.outline_variant)
        stars.forEachIndexed { index, button ->
            button.setColorFilter(if (index < filledCount) primaryColor else dimColor)
        }
    }

    // Validates input and delegates submission to the ViewModel
    private fun setupSubmitButton() {
        binding.btnSubmitReview.setOnClickListener {
            val text = binding.etReviewText.text.toString().trim()
            if (selectedRating == 0f) {
                Snackbar.make(binding.root, "Please select a rating", Snackbar.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (text.isBlank()) {
                Snackbar.make(binding.root, "Please write a review", Snackbar.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            viewModel.submitReview(selectedRating, text)
        }
    }

    // Observes submit state to close the sheet on success or show error
    private fun observeSubmitState() {
        viewModel.submitState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is SubmitState.Loading -> {
                    binding.btnSubmitReview.isEnabled = false
                    binding.btnSubmitReview.text = "Submitting..."
                }
                is SubmitState.Success -> {
                    viewModel.resetSubmitState()
                    dismiss()
                }
                is SubmitState.Error -> {
                    binding.btnSubmitReview.isEnabled = true
                    binding.btnSubmitReview.text = "SUBMIT REVIEW"
                    Snackbar.make(binding.root, state.message, Snackbar.LENGTH_LONG).show()
                    viewModel.resetSubmitState()
                }
                else -> {
                    binding.btnSubmitReview.isEnabled = true
                    binding.btnSubmitReview.text = "SUBMIT REVIEW"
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
