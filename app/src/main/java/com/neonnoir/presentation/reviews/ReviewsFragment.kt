package com.neonnoir.presentation.reviews

import com.neonnoir.presentation.common.motion.countTo
import com.neonnoir.presentation.common.motion.stagger
import com.neonnoir.presentation.common.motion.prepareTransitions
import com.neonnoir.presentation.common.motion.enterAsChild
import com.neonnoir.presentation.common.views.follow
import com.neonnoir.presentation.common.views.setup
import com.neonnoir.presentation.common.views.hide
import com.neonnoir.presentation.common.views.show
import com.neonnoir.presentation.common.ambient.PosterLight
import com.neonnoir.presentation.common.fitSystemBars
import com.neonnoir.util.stopShimmer
import com.neonnoir.util.startShimmer
import androidx.core.view.isVisible
import java.util.Locale
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import androidx.recyclerview.widget.LinearLayoutManager
import com.neonnoir.R
import com.neonnoir.databinding.FragmentReviewsBinding
import com.neonnoir.presentation.common.adapters.ReviewAdapter
import com.neonnoir.util.loadPoster
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ReviewsFragment : Fragment() {

    private var _binding: FragmentReviewsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ReviewsViewModel by viewModels()
    private val args: ReviewsFragmentArgs by navArgs()

    private lateinit var reviewAdapter: ReviewAdapter

    // Slides in over the film it belongs to
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enterAsChild()
    }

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
        binding.nestedScroll.fitSystemBars(bottom = true)
        binding.content.fitSystemBars(top = true)
        binding.bar.setup(args.title) { findNavController().popBackStack() }
        binding.bar.follow(binding.nestedScroll, startDp = 60, endDp = 130)
        setupRecyclerView()
        setupClickListeners()
        populateMovieHeader()
        observeViewModel()
        viewModel.load(args.imdbId, buildMovieStub())
        prepareTransitions(view)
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
        binding.btnWriteReview.setOnClickListener { writeReview() }
    }

    // Opens the writing sheet
    private fun writeReview() {
        if (childFragmentManager.findFragmentByTag(WriteReviewBottomSheetFragment.TAG) != null) return
        WriteReviewBottomSheetFragment().show(childFragmentManager, WriteReviewBottomSheetFragment.TAG)
    }

    private fun populateMovieHeader() {
        binding.ivMoviePoster.loadPoster(args.poster)
        PosterLight.cached(args.poster)?.let { binding.ambient.light = it }
        PosterLight.find(requireContext(), args.poster) { color -> _binding?.ambient?.lightTo(color) }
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
            val waiting = loading && viewModel.reviews.value.isNullOrEmpty()
            binding.pbReviews.isVisible = waiting
            if (waiting) binding.pbReviews.startShimmer() else binding.pbReviews.stopShimmer()
            showEmptyState()
        }

        // Push updated helpedIds into the adapter whenever they change
        viewModel.helpedIds.observe(viewLifecycleOwner) { ids ->
            reviewAdapter.helpedIds = ids
        }

        viewModel.reviews.observe(viewLifecycleOwner) { reviews ->
            val first = reviewAdapter.itemCount == 0 && reviews.isNotEmpty()
            reviewAdapter.submitList(reviews)
            if (first) binding.rvReviews.stagger()

            showEmptyState()

            val avg = viewModel.averageRating
            if (avg > 0f) binding.tvAvgRating.countTo(avg) { String.format(Locale.US, "%.1f", it) }
            else binding.tvAvgRating.text = "–"
            binding.starsAvg.rating = avg
            binding.tvReviewCount.text = "${reviews.size} review${if (reviews.size == 1) "" else "s"}"

            val dist = viewModel.ratingDistribution
            listOf(binding.bar5, binding.bar4, binding.bar3, binding.bar2, binding.bar1).forEachIndexed { i, row ->
                val share = dist[5 - i] ?: 0
                row.tvStar.text = (5 - i).toString()
                row.meter.setFraction(share / 100f, delay = i * 60L)
                row.tvShare.text = "$share%"
            }
        }
    }

    // Invites a first review once loading has finished and there are none
    private fun showEmptyState() {
        val empty = viewModel.isLoading.value == false && viewModel.reviews.value.isNullOrEmpty()
        if (empty) binding.layoutState.show(R.drawable.ic_notes, "No reviews yet", "Be the first to say what you thought.")
        else binding.layoutState.hide()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
