package com.neonnoir.presentation.reviews

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import androidx.recyclerview.widget.LinearLayoutManager
import com.neonnoir.R
import com.neonnoir.databinding.FragmentReviewsBinding
import com.neonnoir.presentation.common.adapters.ReviewAdapter
import com.neonnoir.util.hide
import com.neonnoir.util.loadPoster
import com.neonnoir.util.show
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ReviewsFragment : Fragment() {

    private var _binding: FragmentReviewsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ReviewsViewModel by viewModels()
    private val args: ReviewsFragmentArgs by navArgs()

    private lateinit var reviewAdapter: ReviewAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentReviewsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        animatePageEntrance()
        setupRecyclerView()
        setupClickListeners()
        populateMovieHeader()
        observeViewModel()
        viewModel.load(args.imdbId, buildMovieStub())
    }

    // Staggered fade+scale entrance for the top sections
    private fun animatePageEntrance() {
        val fadeScale = AnimationUtils.loadAnimation(requireContext(), R.anim.fade_scale_in)
        val slideUp   = AnimationUtils.loadAnimation(requireContext(), R.anim.item_slide_in_up)
        slideUp.startOffset = 80

        binding.nestedScroll.alpha = 0f
        binding.nestedScroll.animate().alpha(1f).setDuration(260).setStartDelay(60).start()
    }

    private fun setupRecyclerView() {
        reviewAdapter = ReviewAdapter { review ->
            viewModel.markHelpful(review.id, review.helpfulCount)
        }
        binding.rvReviews.apply {
            adapter = reviewAdapter
            layoutManager = LinearLayoutManager(requireContext())
            isNestedScrollingEnabled = false
        }
    }

    private fun setupClickListeners() {
        binding.btnBack.setOnClickListener { findNavController().popBackStack() }
        binding.btnWriteReview.setOnClickListener {
            WriteReviewBottomSheetFragment()
                .show(childFragmentManager, WriteReviewBottomSheetFragment.TAG)
        }
    }

    private fun populateMovieHeader() {
        if (args.poster.isNotBlank()) binding.ivMoviePoster.loadPoster(args.poster)
        binding.tvMovieTitle.text = args.title
        binding.tvMovieSubtitle.text = buildString {
            if (args.director.isNotBlank()) append(args.director)
            if (args.director.isNotBlank() && args.year.isNotBlank()) append(" · ")
            if (args.year.isNotBlank()) append(args.year)
        }
    }

    private fun buildMovieStub() = com.neonnoir.domain.model.Movie(
        imdbId   = args.imdbId,
        title    = args.title,
        year     = args.year,
        rated    = "",
        runtime  = "",
        genres   = emptyList(),
        director = args.director,
        actors   = emptyList(),
        plot     = "",
        poster   = args.poster,
        imdbRating = 0f,
        type     = ""
    )

    private fun observeViewModel() {
        viewModel.isLoading.observe(viewLifecycleOwner) { loading ->
            if (loading) binding.progressBar.show() else binding.progressBar.hide()
        }

        // Push updated helpedIds into the adapter whenever they change
        viewModel.helpedIds.observe(viewLifecycleOwner) { ids ->
            reviewAdapter.helpedIds = ids
        }

        viewModel.reviews.observe(viewLifecycleOwner) { reviews ->
            reviewAdapter.submitList(reviews)

            val isEmpty = reviews.isEmpty() && viewModel.isLoading.value == false
            if (isEmpty) {
                binding.tvEmpty.show()
                binding.rvReviews.hide()
            } else {
                binding.tvEmpty.hide()
                binding.rvReviews.show()
            }

            val avg = viewModel.averageRating
            binding.tvAvgRating.text = if (avg > 0f) String.format("%.1f", avg) else "—"
            binding.tvReviewCount.text = "${reviews.size} review${if (reviews.size == 1) "" else "s"}"
            updateAvgStars(avg)

            val dist = viewModel.ratingDistribution
            binding.bar5.progress = dist[5] ?: 0
            binding.pct5.text     = "${dist[5] ?: 0}%"
            binding.bar4.progress = dist[4] ?: 0
            binding.pct4.text     = "${dist[4] ?: 0}%"
            binding.bar3.progress = dist[3] ?: 0
            binding.pct3.text     = "${dist[3] ?: 0}%"
            binding.bar2.progress = dist[2] ?: 0
            binding.pct2.text     = "${dist[2] ?: 0}%"
            binding.bar1.progress = dist[1] ?: 0
            binding.pct1.text     = "${dist[1] ?: 0}%"
        }
    }

    private fun updateAvgStars(avg: Float) {
        listOf(binding.avgStar1, binding.avgStar2, binding.avgStar3,
               binding.avgStar4, binding.avgStar5)
            .forEachIndexed { index, iv ->
                val n = index + 1
                iv.alpha = when {
                    avg >= n        -> 1f
                    avg >= n - 0.5f -> 0.6f
                    else            -> 0.2f
                }
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
