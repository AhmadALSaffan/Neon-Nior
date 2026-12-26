package com.neonnoir.presentation.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.neonnoir.presentation.common.fitSystemBars
import com.neonnoir.presentation.common.views.setBacking
import com.neonnoir.presentation.common.motion.enterAsTab
import com.neonnoir.presentation.common.motion.leaveForChild
import com.neonnoir.presentation.common.motion.leaveForTab
import com.neonnoir.presentation.common.motion.openFilm
import com.neonnoir.presentation.common.motion.pop
import com.neonnoir.presentation.common.motion.prepareTransitions
import com.neonnoir.presentation.common.motion.riseIn
import com.neonnoir.presentation.common.motion.roll
import com.neonnoir.presentation.common.motion.stagger
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.Chip
import com.google.firebase.auth.FirebaseAuth
import com.neonnoir.MainActivity
import com.neonnoir.R
import com.neonnoir.databinding.FragmentHomeBinding
import com.neonnoir.databinding.ViewSectionHeaderBinding
import com.neonnoir.domain.home.HomeShelves
import com.neonnoir.domain.home.ShelfItem
import com.neonnoir.presentation.common.adapters.GenreTileAdapter
import com.neonnoir.presentation.common.adapters.ShelfAdapter
import com.neonnoir.presentation.common.MoodIcons
import com.neonnoir.presentation.common.QuickActionTarget
import com.neonnoir.presentation.common.noirChip
import com.neonnoir.presentation.common.setStartIcon
import com.neonnoir.presentation.common.bindBottomNavScroll
import com.neonnoir.presentation.common.noirSnackbar
import com.neonnoir.presentation.common.showQuickActions
import com.neonnoir.presentation.common.showWatchlistChange
import com.neonnoir.util.Resource
import com.neonnoir.util.hide
import com.neonnoir.util.loadCurrentUserAvatar
import com.neonnoir.util.show
import com.neonnoir.util.startShimmer
import com.neonnoir.util.stopShimmer
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.util.Calendar

@AndroidEntryPoint
class HomeFragment : Fragment(R.layout.fragment_home) {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val viewModel: HomeViewModel by viewModels()

    private var featured: FeaturedShelf? = null
    private lateinit var moodAdapter: ShelfAdapter
    private lateinit var watchlistAdapter: ShelfAdapter
    private lateinit var historyAdapter: ShelfAdapter
    private lateinit var shortAdapter: ShelfAdapter
    private lateinit var topAdapter: ShelfAdapter
    private lateinit var genreAdapter: GenreTileAdapter

    private val revealed = mutableSetOf<Int>()
    private var shownMood: String? = null

    // Home is a tab, so it fades through to its neighbours
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enterAsTab()
    }

    // Inflates ViewBinding and returns the root view
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    // Builds every section, wires refresh and observers, and fades the screen in
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.tvBrand.text = greeting()
        setupHeaders()
        binding.content.fitSystemBars(top = true, dock = true)
        binding.toolbar.fitSystemBars(top = true)
        binding.toolbar.setBacking(0f)
        featured = FeaturedShelf(
            binding,
            onOpen = { movie, poster -> navigateToDetail(movie.imdbId, movie.poster, poster) },
            onSave = { movie ->
                binding.btnHeroWatchlist.pop()
                viewModel.toggleWatchlist(ShelfItem(movie.imdbId, movie.title, movie.poster, "", movie.imdbRating))
            }
        )
        setupShelves()
        setupMoodChips()
        setupRefresh()
        setupClickListeners()
        observeViewModel()
        collectEvents()
        binding.pbHero.startShimmer()
        binding.pbMood.root.startShimmer()
        binding.pbGenres.root.startShimmer()
        binding.nestedScroll.bindBottomNavScroll(requireActivity() as MainActivity) { y ->
            binding.toolbar.setBacking(y / dp(220).toFloat())
        }
        prepareTransitions(view)
    }

    // Titles, subtitles and "See all" targets for every shelf
    private fun setupHeaders() {
        header(binding.headerWatchlist, "Your watchlist") { openTab(R.id.nav_library) }
        header(binding.headerHistory, "Recently viewed") { openTab(R.id.nav_library) }
        header(binding.headerShort, "Under 2 hours tonight") {
            openDiscover(HomeShelves.UNDER_TWO_HOURS_QUERY)
        }
        header(binding.headerTop, "Top 10 in Neon Noir", "By IMDb rating") {
            leaveForTab()
            findNavController().navigate(
                HomeFragmentDirections.actionHomeToSearch(keyword = "", section = com.neonnoir.presentation.search.SearchFragment.SECTION_TOP)
            )
        }
        header(binding.headerGenres, "Browse genres") { openTab(R.id.nav_search) }
        header(binding.headerMood, "") {
            viewModel.selectedMood.value?.let { openDiscover(it.query) }
        }
    }

    // Fills one section header and its "See all" action
    private fun header(h: ViewSectionHeaderBinding, title: String, subtitle: String? = null, onSeeAll: () -> Unit) {
        h.tvSectionTitle.text = title
        h.tvSectionSubtitle.text = subtitle
        h.tvSectionSubtitle.isVisible = subtitle != null
        h.tvViewAll.show()
        h.tvViewAll.setOnClickListener { onSeeAll() }
    }

    // Opens a sibling tab from a shelf's "See all"
    private fun openTab(destination: Int) {
        leaveForTab()
        findNavController().navigate(destination)
    }

    // Creates the poster shelves; every poster opens on tap and shows quick actions on long-press
    private fun setupShelves() {
        val open: (ShelfItem, View) -> Unit = { item, poster -> navigateToDetail(item.imdbId, item.poster, poster) }
        val quick: (ShelfItem) -> Unit = { item -> showQuickActions(item) }
        moodAdapter = ShelfAdapter("mood", onClick = open, onLongClick = quick)
        watchlistAdapter = ShelfAdapter("watchlist", onClick = open, onLongClick = quick)
        historyAdapter = ShelfAdapter("history", onClick = open, onLongClick = quick)
        shortAdapter = ShelfAdapter("short", onClick = open, onLongClick = quick)
        topAdapter = ShelfAdapter("top", ranked = true, onClick = open, onLongClick = quick)
        listOf(
            binding.rvMood to moodAdapter,
            binding.rvWatchlist to watchlistAdapter,
            binding.rvHistory to historyAdapter,
            binding.rvShort to shortAdapter,
            binding.rvTop to topAdapter
        ).forEach { (rv, shelf) ->
            rv.adapter = shelf
            rv.layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        }
        genreAdapter = GenreTileAdapter(itemWidthPx = dp(160)) { keyword -> navigateToSearch(keyword) }
        binding.rvGenres.adapter = genreAdapter
        binding.rvGenres.layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
    }

    // One chip per mood; the remembered mood starts selected and drives the shelf below
    private fun setupMoodChips() {
        val group = binding.chipMoods
        group.removeAllViews()
        val selectedId = viewModel.selectedMood.value?.id
        HomeShelves.MOODS.forEach { mood ->
            val chip = requireContext().noirChip(mood.label, MoodIcons.forMood(mood.id), mood.id == selectedId, MoodIcons.colorOf(mood.id)) {
                viewModel.selectMood(mood)
            }.apply {
                id = View.generateViewId()
                tag = mood.id
            }
            group.addView(chip)
        }
    }

    // Scrolls the mood row so the selected chip is fully visible (e.g. a remembered mood at the end)
    private fun scrollChipIntoView(chip: Chip) {
        binding.scrollMoods.post {
            val b = _binding ?: return@post
            val left = chip.left - dp(16)
            val right = chip.right + dp(16) - b.scrollMoods.width
            when {
                left < b.scrollMoods.scrollX -> b.scrollMoods.smoothScrollTo(left.coerceAtLeast(0), 0)
                right > b.scrollMoods.scrollX -> b.scrollMoods.smoothScrollTo(right, 0)
            }
        }
    }

    // Pull to refresh reloads the billboard and every shelf
    private fun setupRefresh() {
        binding.swipeRefresh.setColorSchemeColors(ContextCompat.getColor(requireContext(), R.color.primary))
        binding.swipeRefresh.setProgressBackgroundColorSchemeColor(ContextCompat.getColor(requireContext(), R.color.surface_container_high))
        binding.swipeRefresh.setOnRefreshListener { viewModel.refresh() }
    }

    // Observes every section's data and state
    private fun observeViewModel() {
        viewModel.featured.observe(viewLifecycleOwner) { resource ->
            when (resource) {
                is Resource.Loading -> if (!binding.swipeRefresh.isRefreshing) binding.layoutError.hide()
                is Resource.Success -> {
                    binding.swipeRefresh.isRefreshing = false
                    binding.layoutError.hide()
                    binding.pbHero.stopShimmer()
                    binding.pbHero.hide()
                    showBillboard(true)
                    featured?.submit(resource.data)
                }
                is Resource.Error -> {
                    binding.swipeRefresh.isRefreshing = false
                    binding.pbHero.stopShimmer()
                    showBillboard(false)
                    binding.tvError.text = "Check your connection. Mood shelves still work offline."
                    reveal(binding.layoutError)
                }
            }
        }
        viewModel.selectedMood.observe(viewLifecycleOwner) { mood ->
            binding.headerMood.tvSectionTitle.text = mood.label
            binding.headerMood.tvSectionTitle.setStartIcon(MoodIcons.forMood(mood.id), MoodIcons.colorOf(mood.id), sizeDp = 22, paddingDp = 10)
            for (i in 0 until binding.chipMoods.childCount) {
                val chip = binding.chipMoods.getChildAt(i) as Chip
                chip.isChecked = chip.tag == mood.id
                if (chip.isChecked) scrollChipIntoView(chip)
            }
        }
        viewModel.moodShelf.observe(viewLifecycleOwner) { resource ->
            when (resource) {
                is Resource.Loading -> Unit
                is Resource.Success -> {
                    binding.pbMood.root.stopShimmer()
                    binding.pbMood.root.hide()
                    val changed = shownMood != null && shownMood != resource.data.mood.id
                    val first = shownMood == null
                    shownMood = resource.data.mood.id
                    moodAdapter.submitList(if (changed) null else resource.data.items)
                    if (changed) {
                        moodAdapter.submitList(resource.data.items)
                        binding.rvMood.scrollToPosition(0)
                    }
                    if (changed || first) binding.rvMood.stagger(R.anim.stagger_slide)
                    binding.rvMood.show()
                }
                is Resource.Error -> {
                    binding.pbMood.root.stopShimmer()
                    binding.pbMood.root.hide()
                    showMessage(resource.message)
                }
            }
        }
        viewModel.watchlist.observe(viewLifecycleOwner) { items ->
            watchlistAdapter.submitList(items)
            featured?.setSaved(items.map { it.imdbId }.toSet())
            if (items.isEmpty()) binding.sectionWatchlist.hide() else reveal(binding.sectionWatchlist)
        }
        viewModel.history.observe(viewLifecycleOwner) { items ->
            historyAdapter.submitList(items)
            if (items.isEmpty()) binding.sectionHistory.hide() else reveal(binding.sectionHistory)
        }
        viewModel.shortShelf.observe(viewLifecycleOwner) { items ->
            shortAdapter.submitList(items)
            reveal(binding.rvShort)
        }
        viewModel.topShelf.observe(viewLifecycleOwner) { items ->
            topAdapter.submitList(items)
            reveal(binding.rvTop)
        }
        viewModel.genreItems.observe(viewLifecycleOwner) { items ->
            if (items.isNotEmpty()) {
                binding.pbGenres.root.stopShimmer()
                binding.pbGenres.root.hide()
                genreAdapter.submitList(items)
                reveal(binding.rvGenres)
            }
        }
    }

    // Reacts to one-off events: open a surprise pick, offer Undo on watchlist changes, show messages
    private fun collectEvents() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        is HomeEvent.OpenDetail -> navigateToDetail(event.imdbId)
                        is HomeEvent.WatchlistChanged ->
                            showWatchlistChange(binding.root, event.change) { viewModel.undoWatchlist(event.change) }
                        is HomeEvent.Message -> showMessage(event.text)
                    }
                }
            }
        }
    }

    // Shows the shared long-press sheet for a poster
    private fun showQuickActions(item: ShelfItem) {
        showQuickActions(
            QuickActionTarget(item.imdbId, item.title, item.poster, item.meta),
            isSaved = { viewModel.isInWatchlist(item.imdbId) },
            onToggle = { viewModel.toggleWatchlist(item) },
            onOpen = { navigateToDetail(item.imdbId) }
        )
    }

    // Attaches toolbar, Surprise me and Try again actions
    private fun setupClickListeners() {
        binding.btnToolbarSearch.setOnClickListener { navigateToSearch("") }
        binding.btnAvatar.setOnClickListener { openTab(R.id.nav_profile) }
        binding.btnSurprise.setOnClickListener {
            binding.ivDice.roll()
            viewModel.surpriseMe()
        }
        binding.btnRetry.setOnClickListener {
            binding.layoutError.hide()
            showBillboard(true)
            binding.pbHero.show()
            binding.pbHero.startShimmer()
            viewModel.refresh()
        }
    }

    // Without a featured film its buttons would do nothing, so the whole billboard steps aside
    private fun showBillboard(visible: Boolean) {
        listOf(binding.heroFrame, binding.heroInfo, binding.heroActions, binding.heroIndicator).forEach { it.isVisible = visible }
    }

    // Fades and lifts a section in the first time it gets content
    private fun reveal(view: View) {
        if (view.visibility == View.VISIBLE && view.id in revealed) return
        view.show()
        if (revealed.add(view.id)) view.riseIn()
    }

    // Time-aware greeting using the signed-in user's first name when available
    private fun greeting(): String {
        val part = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
        val name = FirebaseAuth.getInstance().currentUser?.displayName?.takeIf { it.isNotBlank() }?.substringBefore(" ")
        return if (name != null) "$part, $name" else part
    }

    // Converts dp to pixels
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    // Shows a short message above the nav island
    private fun showMessage(message: String) {
        noirSnackbar(binding.root, message).show()
    }

    // Opens Discover by mood with a request already filled in and run
    private fun openDiscover(query: String) {
        leaveForChild()
        findNavController().navigate(HomeFragmentDirections.actionHomeToDiscover(query))
    }

    // Opens a film; when its poster was tapped, the poster grows into the page
    private fun navigateToDetail(imdbId: String, posterUrl: String = "", poster: View? = null) {
        openFilm(HomeFragmentDirections.actionHomeToDetail(imdbId, posterUrl), imdbId, poster)
    }

    // Navigates to Search, optionally pre-filled with a genre keyword
    private fun navigateToSearch(keyword: String) {
        leaveForTab()
        findNavController().navigate(HomeFragmentDirections.actionHomeToSearch(keyword))
    }

    // Refreshes the avatar and starts the billboard's auto-advance
    override fun onResume() {
        super.onResume()
        binding.ivAvatar.loadCurrentUserAvatar()
        featured?.start()
    }

    // Stops the auto-advance while the screen is hidden
    override fun onPause() {
        super.onPause()
        featured?.stop()
    }

    // Cleans up ViewBinding reference to prevent memory leaks
    override fun onDestroyView() {
        super.onDestroyView()
        featured = null
        _binding = null
    }
}
