package com.neonnoir.presentation.detail

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewGroupCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipDrawable
import com.neonnoir.R
import com.neonnoir.databinding.FragmentDetailBinding
import com.neonnoir.domain.model.Movie
import com.neonnoir.presentation.common.adapters.CastAdapter
import com.neonnoir.presentation.common.adapters.RelatedMoviesAdapter
import com.neonnoir.presentation.common.ambient.PosterLight
import com.neonnoir.presentation.common.fitSystemBars
import com.neonnoir.presentation.common.motion.Motion
import com.neonnoir.presentation.common.motion.enterFromPoster
import com.neonnoir.presentation.common.motion.leaveForChild
import com.neonnoir.presentation.common.motion.openFilm
import com.neonnoir.presentation.common.motion.pop
import com.neonnoir.presentation.common.motion.prepareTransitions
import com.neonnoir.presentation.common.motion.riseIn
import com.neonnoir.presentation.common.motion.riseInChildren
import com.neonnoir.presentation.common.views.follow
import com.neonnoir.presentation.common.views.hide
import com.neonnoir.presentation.common.views.setup
import com.neonnoir.presentation.common.views.show
import com.neonnoir.util.loadBackdrop
import com.neonnoir.util.loadFullPoster
import com.neonnoir.util.startShimmer
import com.neonnoir.util.stopShimmer
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class DetailFragment : Fragment(R.layout.fragment_detail) {

    private var _binding: FragmentDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: DetailViewModel by viewModels()
    private val args: DetailFragmentArgs by navArgs()

    private lateinit var castAdapter: CastAdapter
    private lateinit var relatedAdapter: RelatedMoviesAdapter

    // True once the page has played its entrance, so coming back to it is instant
    private var entered = false
    private var justToggled = false
    private var shownPoster: String? = null

    // Closes the full-screen poster viewer on system back when it's open
    private val posterBackCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = hidePosterViewer()
    }

    // The tapped poster grows into this page
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enterFromPoster()
    }

    // Inflates ViewBinding and returns root view
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    // Triggers data load, sets up adapters, observers, and click listeners
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.transitionName = "film_${args.imdbId}"
        ViewGroupCompat.setTransitionGroup(binding.root, true)
        binding.content.fitSystemBars(bottom = true)
        binding.bar.setup("") { findNavController().popBackStack() }
        binding.bar.follow(binding.nestedScroll, startDp = 340, endDp = 420) { y ->
            binding.ivBackdrop.translationY = y * 0.4f
        }
        shownPoster = null
        paintLight(PosterLight.cached(args.poster) ?: ContextCompat.getColor(requireContext(), R.color.logo_shadow))
        if (args.poster.isNotBlank()) showPoster(args.poster)
        setupRecyclerViews()
        setupClickListeners()
        observeViewModel()
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, posterBackCallback)
        if (viewModel.uiState.value !is DetailUiState.Success) viewModel.load(args.imdbId)
        prepareTransitions(view)
    }

    // Loads the artwork and lights the page with its colour
    private fun showPoster(url: String) {
        if (url == shownPoster) return
        shownPoster = url
        binding.ivBackdrop.loadBackdrop(url)
        PosterLight.find(requireContext(), url) { color -> if (_binding != null) paintLight(color) }
    }

    // Fades the poster into a dark tint of its own light, and that tint into the page
    private fun paintLight(light: Int) {
        val page = ContextCompat.getColor(requireContext(), R.color.surface)
        val tint = ColorUtils.blendARGB(light, page, 0.66f)
        binding.posterFade.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(ColorUtils.setAlphaComponent(tint, 0), ColorUtils.setAlphaComponent(tint, 0xC8), tint)
        )
        binding.pageTint.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(tint, page))
    }

    // Configures the cast and related rows
    private fun setupRecyclerViews() {
        castAdapter = CastAdapter()
        binding.rvCast.adapter = castAdapter
        binding.rvCast.layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)

        relatedAdapter = RelatedMoviesAdapter { item, poster ->
            openFilm(DetailFragmentDirections.actionDetailSelf(item.imdbId, item.poster), item.imdbId, poster)
        }
        binding.rvRelated.adapter = relatedAdapter
        binding.rvRelated.layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
    }

    // Observes uiState, watchlist state, and related movies from the ViewModel
    private fun observeViewModel() {
        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is DetailUiState.Loading -> showLoading()
                is DetailUiState.Success -> showContent(state.movie)
                is DetailUiState.Error -> showError(state.message)
            }
        }
        viewModel.isInWatchlist.observe(viewLifecycleOwner) { updateWatchlistButton(it) }
        viewModel.relatedMovies.observe(viewLifecycleOwner) { results ->
            relatedAdapter.submitList(results)
            if (results.isNotEmpty() && !binding.sectionRelated.isVisible) binding.sectionRelated.riseIn()
        }
    }

    // Returns the film once it has loaded
    private fun film(): Movie? = (viewModel.uiState.value as? DetailUiState.Success)?.movie

    // Attaches share, watchlist, reviews and poster actions
    private fun setupClickListeners() {
        binding.btnShare.setOnClickListener { film()?.let(::shareMovie) }
        binding.btnWatchlist.setOnClickListener {
            film()?.let { movie ->
                justToggled = true
                it.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                viewModel.toggleWatchlist(movie)
            }
        }
        binding.btnReviews.setOnClickListener {
            val movie = film()
            leaveForChild()
            findNavController().navigate(
                DetailFragmentDirections.actionDetailToReviews(
                    imdbId = args.imdbId,
                    title = movie?.title ?: "",
                    poster = movie?.poster ?: "",
                    director = movie?.director ?: "",
                    year = movie?.year ?: ""
                )
            )
        }
        binding.ivBackdrop.setOnClickListener { showPosterViewer() }
        binding.posterViewer.setOnClickListener { hidePosterViewer() }
    }

    // Opens the uncropped poster over the page
    private fun showPosterViewer() {
        val movie = film() ?: return
        binding.ivPosterFull.loadFullPoster(movie.poster)
        posterBackCallback.isEnabled = true
        binding.posterViewer.animate().cancel()
        binding.posterViewer.alpha = 0f
        binding.posterViewer.isVisible = true
        binding.posterViewer.animate().alpha(1f).setDuration(Motion.STANDARD).setInterpolator(Motion.EaseOut).withEndAction(null).start()
        binding.ivPosterFull.scaleX = 0.94f
        binding.ivPosterFull.scaleY = 0.94f
        binding.ivPosterFull.animate().scaleX(1f).scaleY(1f).setDuration(Motion.SCREEN).setInterpolator(Motion.EaseOut).start()
    }

    // Closes the poster viewer
    private fun hidePosterViewer() {
        posterBackCallback.isEnabled = false
        binding.ivPosterFull.animate().scaleX(0.96f).scaleY(0.96f).setDuration(Motion.QUICK).setInterpolator(Motion.EaseOut).start()
        binding.posterViewer.animate().alpha(0f).setDuration(Motion.QUICK).setInterpolator(Motion.EaseOut)
            .withEndAction { _binding?.posterViewer?.isVisible = false }.start()
    }

    // Shows placeholders under the poster while the film loads
    private fun showLoading() {
        binding.layoutError.hide()
        binding.sections.isVisible = false
        binding.rowMeta.isVisible = false
        binding.rowActions.isVisible = false
        binding.btnWatchlist.isVisible = false
        binding.pbDetail.isVisible = true
        binding.pbDetail.startShimmer()
    }

    // Fills the page, and lifts it in the first time
    private fun showContent(movie: Movie) {
        binding.pbDetail.stopShimmer()
        binding.pbDetail.isVisible = false
        binding.layoutError.hide()
        showPoster(movie.poster)
        binding.bar.tvBarTitle.text = movie.title
        binding.tvTitle.text = movie.title
        binding.tvFacts.text = listOf(movie.year, movie.runtime, movie.genres.firstOrNull().orEmpty())
            .filter { it.isNotBlank() && it != "N/A" }.joinToString("  ·  ")
        val rated = movie.rated.takeIf { it.isNotBlank() && it != "N/A" }
        binding.tvRated.text = rated
        binding.tvRated.isVisible = rated != null
        binding.tvStudio.text = rated ?: "Not rated"
        binding.tvPlot.text = movie.plot
        binding.tvDirector.text = movie.director
        binding.dialRating.setScore(movie.imdbRating)
        binding.tvRatingNote.text = if (movie.imdbRating > 0f) "Out of 10" else "No score yet"
        castAdapter.submitActors(movie.actors.joinToString(", "))
        binding.tvCastHeader.isVisible = castAdapter.itemCount > 0
        binding.rvCast.isVisible = castAdapter.itemCount > 0
        buildGenreChips(movie.genres)

        listOf(binding.rowMeta, binding.rowActions, binding.btnWatchlist, binding.sections).forEach { it.isVisible = true }
        if (!entered) {
            entered = true
            binding.content.riseInChildren(startDelay = 90)
        }
    }

    // Adds one quiet chip per genre
    private fun buildGenreChips(genres: List<String>) {
        binding.chipGroupGenres.removeAllViews()
        genres.forEach { genre ->
            binding.chipGroupGenres.addView(Chip(requireContext()).apply {
                setChipDrawable(ChipDrawable.createFromAttributes(requireContext(), null, 0, R.style.Widget_NeonNoir_Chip_Choice))
                setTextAppearance(R.style.TextAppearance_NeonNoir_LabelMedium)
                text = genre
                isCheckable = false
                isClickable = false
            })
        }
    }

    // Switches the main button between "add" (lit) and "saved" (quiet), with a small bounce on the bookmark
    private fun updateWatchlistButton(inList: Boolean) {
        val color = ContextCompat.getColor(requireContext(), if (inList) R.color.on_surface else R.color.on_primary)
        binding.btnWatchlist.setBackgroundResource(if (inList) R.drawable.bg_button_glass else R.drawable.bg_button_primary)
        binding.tvWatchlist.text = if (inList) "In your watchlist" else "Add to watchlist"
        binding.tvWatchlist.setTextColor(color)
        binding.ivWatchlist.setImageResource(if (inList) R.drawable.ic_bookmark else R.drawable.ic_bookmark_outline)
        binding.ivWatchlist.setColorFilter(if (inList) ContextCompat.getColor(requireContext(), R.color.primary) else color)
        if (justToggled) {
            justToggled = false
            binding.ivWatchlist.pop(if (inList) 0.4f else 0.8f)
        }
    }

    // Explains the failure in place, with a way to try again
    private fun showError(message: String) {
        binding.pbDetail.stopShimmer()
        binding.pbDetail.isVisible = false
        binding.layoutError.show(R.drawable.ic_wifi_off, "Couldn't open this film", message, "Try again", { viewModel.load(args.imdbId) })
    }

    // Launches a system share sheet with the movie title
    private fun shareMovie(movie: Movie) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "Check out ${movie.title} on Neon Noir!")
        }
        startActivity(Intent.createChooser(intent, "Share via"))
    }

    // Nulls out the binding reference to prevent memory leaks after view destruction
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
