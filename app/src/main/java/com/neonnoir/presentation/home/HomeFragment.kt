package com.neonnoir.presentation.home

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.FragmentNavigatorExtras
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.neonnoir.MainActivity
import com.neonnoir.R
import com.neonnoir.presentation.common.bindBottomNavScroll
import com.neonnoir.presentation.home.HomeFragmentDirections
import com.neonnoir.databinding.FragmentHomeBinding
import com.neonnoir.domain.model.Movie
import com.neonnoir.presentation.common.adapters.GenreTileAdapter
import com.neonnoir.presentation.common.adapters.HeroPagerAdapter
import com.neonnoir.presentation.common.adapters.MovieCardAdapter
import com.neonnoir.presentation.home.HomeViewModel
import com.neonnoir.util.Resource
import com.neonnoir.util.hide
import com.neonnoir.util.loadCurrentUserAvatar
import com.neonnoir.util.show
import com.neonnoir.util.startShimmer
import com.neonnoir.util.stopShimmer
import dagger.hilt.android.AndroidEntryPoint
import java.util.Calendar

@AndroidEntryPoint
class HomeFragment : Fragment(R.layout.fragment_home) {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val viewModel: HomeViewModel by viewModels()

    private lateinit var trendingAdapter: MovieCardAdapter
    private lateinit var recentAdapter: MovieCardAdapter
    private lateinit var genreAdapter: GenreTileAdapter
    private lateinit var heroAdapter: HeroPagerAdapter
    private val heroSnapHelper = PagerSnapHelper()

    // Inflates ViewBinding and returns the root view
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    // Sets up UI, adapters, observers, and click listeners after view creation
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.tvBrand.text = greeting()
        setupSectionHeaders()
        setupHeroPager()
        setupRecyclerViews()
        observeViewModel()
        setupClickListeners()
        // Kick off shimmer on the skeleton loaders
        binding.pbTrending.startShimmer()
        binding.pbGenres.startShimmer()
        binding.pbRecent.startShimmer()
        // Reveal/hide the floating nav island as the page scrolls
        binding.nestedScroll.bindBottomNavScroll(requireActivity() as MainActivity)
        // Subtle fade+scale entrance for the whole screen
        binding.root.alpha = 0f
        binding.root.animate().alpha(1f).setDuration(280)
            .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
    }

    // Configures section header texts, subtitles, and VIEW ALL visibility
    private fun setupSectionHeaders() {
        with(binding.headerTrending) {
            tvSectionTitle.text    = "Trending Now"
            tvSectionSubtitle.text = "Most watched in your region"
            tvSectionSubtitle.show()
            tvViewAll.show()
        }
        with(binding.headerGenres) {
            tvSectionTitle.text    = "Top Genres"
            tvSectionSubtitle.text = "Curation based on your mood"
            tvSectionSubtitle.show()
        }
        with(binding.headerRecent) {
            tvSectionTitle.text    = "Recently Added"
            tvSectionSubtitle.text = "New arrivals this week"
            tvSectionSubtitle.show()
            tvViewAll.show()
        }
    }

    // Initialises the three RecyclerViews with their adapters and layout managers
    private fun setupRecyclerViews() {
        trendingAdapter = MovieCardAdapter { imdbId, sharedView -> navigateToDetail(imdbId, sharedView) }
        binding.rvTrending.apply {
            adapter            = trendingAdapter
            layoutManager      = LinearLayoutManager(
                requireContext(), LinearLayoutManager.HORIZONTAL, false
            )
            setHasFixedSize(true)
        }

        recentAdapter = MovieCardAdapter { imdbId, sharedView -> navigateToDetail(imdbId, sharedView) }
        binding.rvRecent.apply {
            adapter            = recentAdapter
            layoutManager      = LinearLayoutManager(
                requireContext(), LinearLayoutManager.HORIZONTAL, false
            )
            setHasFixedSize(true)
        }

        genreAdapter = GenreTileAdapter(itemWidthPx = dp(160)) { keyword -> navigateToSearch(keyword) }
        binding.rvGenres.apply {
            adapter            = genreAdapter
            layoutManager      = LinearLayoutManager(
                requireContext(), LinearLayoutManager.HORIZONTAL, false
            )
            setHasFixedSize(true)
        }
    }

    // Configures the swipeable featured carousel + its page indicator
    private fun setupHeroPager() {
        heroAdapter = HeroPagerAdapter { movie -> navigateToDetail(movie.imdbId) }
        binding.rvHero.apply {
            adapter       = heroAdapter
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            setHasFixedSize(true)
        }
        heroSnapHelper.attachToRecyclerView(binding.rvHero)
        binding.rvHero.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                val lm = rv.layoutManager as? LinearLayoutManager ?: return
                val snap = heroSnapHelper.findSnapView(lm) ?: return
                setActiveDot(lm.getPosition(snap))
            }
        })
    }

    // Combines the featured movie + trending into the carousel and rebuilds the dots
    private fun updateFeatured() {
        val hero  = (viewModel.heroMovie.value as? Resource.Success)?.data
        val trend = (viewModel.trendingMovies.value as? Resource.Success)?.data ?: emptyList()
        val featured = buildList {
            hero?.let { add(it) }
            addAll(trend.filter { it.imdbId != hero?.imdbId })
        }.take(6)
        if (featured.isNotEmpty()) {
            heroAdapter.submitList(featured)
            buildHeroIndicator(featured.size)
        }
    }

    // Creates one dot per featured page
    private fun buildHeroIndicator(count: Int) {
        val container = binding.heroIndicator
        if (container.childCount == count) return
        container.removeAllViews()
        repeat(count) {
            val dot = View(requireContext())
            dot.background = ContextCompat.getDrawable(requireContext(), R.drawable.shape_dot)
            dot.layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply {
                marginStart = dp(3); marginEnd = dp(3)
            }
            container.addView(dot)
        }
        setActiveDot(0)
    }

    // Highlights the active dot (crimson, widened) and dims the rest
    private fun setActiveDot(active: Int) {
        val container = binding.heroIndicator
        val on  = ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.primary))
        val off = ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.outline_variant))
        for (i in 0 until container.childCount) {
            val dot = container.getChildAt(i)
            val lp = dot.layoutParams as LinearLayout.LayoutParams
            lp.width = if (i == active) dp(18) else dp(7)
            dot.layoutParams = lp
            dot.backgroundTintList = if (i == active) on else off
        }
    }

    // Time-aware greeting using the signed-in user's first name when available
    private fun greeting(): String {
        val part = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 0..11  -> "Good morning"
            in 12..16 -> "Good afternoon"
            else      -> "Good evening"
        }
        val name = FirebaseAuth.getInstance().currentUser?.displayName
            ?.takeIf { it.isNotBlank() }?.substringBefore(" ")
        return if (name != null) "$part, $name" else part
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    // Observes all LiveData from HomeViewModel and updates the UI accordingly
    private fun observeViewModel() {
        viewModel.heroMovie.observe(viewLifecycleOwner) { resource ->
            when (resource) {
                is Resource.Loading -> showLoading(true)
                is Resource.Success -> {
                    showLoading(false)
                    updateFeatured()
                }
                is Resource.Error -> {
                    showLoading(false)
                    showError(resource.message)
                }
            }
        }

        viewModel.trendingMovies.observe(viewLifecycleOwner) { resource ->
            when (resource) {
                is Resource.Loading -> {
                    binding.pbTrending.startShimmer()
                    binding.pbTrending.show()
                    binding.rvTrending.hide()
                }
                is Resource.Success -> {
                    binding.pbTrending.stopShimmer()
                    binding.pbTrending.hide()
                    binding.rvTrending.show()
                    trendingAdapter.submitList(resource.data)
                    updateFeatured()
                }
                is Resource.Error -> {
                    binding.pbTrending.stopShimmer()
                    binding.pbTrending.hide()
                    binding.rvTrending.show()
                }
            }
        }

        viewModel.recentMovies.observe(viewLifecycleOwner) { resource ->
            when (resource) {
                is Resource.Loading -> {
                    binding.pbRecent.startShimmer()
                    binding.pbRecent.show()
                    binding.rvRecent.hide()
                }
                is Resource.Success -> {
                    binding.pbRecent.stopShimmer()
                    binding.pbRecent.hide()
                    binding.rvRecent.show()
                    recentAdapter.submitList(resource.data)
                }
                is Resource.Error -> {
                    binding.pbRecent.stopShimmer()
                    binding.pbRecent.hide()
                    binding.rvRecent.show()
                }
            }
        }

        viewModel.genreItems.observe(viewLifecycleOwner) { items ->
            if (items.isNotEmpty()) {
                binding.pbGenres.stopShimmer()
                binding.pbGenres.hide()
                binding.rvGenres.show()
                genreAdapter.submitList(items)
            }
        }
    }

    // Attaches click listeners to toolbar icons and hero action buttons
    private fun setupClickListeners() {
        binding.btnToolbarSearch.setOnClickListener {
            val action = HomeFragmentDirections.actionHomeToSearch("")
            findNavController().navigate(action)
        }
        binding.btnMenu.setOnClickListener {
            // Drawer or bottom sheet — wire up once DrawerLayout is added
        }
        binding.ivAvatar.setOnClickListener {
            findNavController().navigate(R.id.nav_profile)
        }
        binding.headerTrending.tvViewAll.setOnClickListener {
            findNavController().navigate(R.id.nav_search)
        }
        binding.headerRecent.tvViewAll.setOnClickListener {
            findNavController().navigate(R.id.nav_search)
        }
    }

    // Shows or hides the full-screen loading overlay
    private fun showLoading(isLoading: Boolean) {
        binding.loadingOverlay.isVisible = isLoading
    }

    // Shows a Snackbar with the given error message
    private fun showError(message: String) {
        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
    }

    // Navigates to the detail screen, using a shared element transition if a view is provided
    private fun navigateToDetail(imdbId: String, sharedView: View? = null) {
        val action = HomeFragmentDirections.actionHomeToDetail(imdbId)
        if (sharedView != null) {
            val extras = FragmentNavigatorExtras(sharedView to "poster_$imdbId")
            findNavController().navigate(action, extras)
        } else {
            findNavController().navigate(action)
        }
    }

    // Navigates to the search screen with a pre-filled keyword for genre browsing
    private fun navigateToSearch(keyword: String) {
        val action = HomeFragmentDirections.actionHomeToSearch(keyword)
        findNavController().navigate(action)
    }

    // Reloads the avatar each time the fragment comes back to the foreground
    // so changes made in EditProfileFragment are reflected immediately
    override fun onResume() {
        super.onResume()
        binding.ivAvatar.loadCurrentUserAvatar()
    }

    // Nulls out the binding reference to prevent memory leaks after view destruction
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}