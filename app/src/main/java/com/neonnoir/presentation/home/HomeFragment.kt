package com.neonnoir.presentation.home

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.FragmentNavigatorExtras
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipDrawable
import com.google.firebase.auth.FirebaseAuth
import com.neonnoir.MainActivity
import com.neonnoir.R
import com.neonnoir.databinding.FragmentHomeBinding
import com.neonnoir.databinding.ViewSectionHeaderBinding
import com.neonnoir.domain.home.HomeShelves
import com.neonnoir.domain.home.ShelfItem
import com.neonnoir.presentation.common.adapters.GenreTileAdapter
import com.neonnoir.presentation.common.adapters.HeroPagerAdapter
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

    private lateinit var heroAdapter: HeroPagerAdapter
    private lateinit var moodAdapter: ShelfAdapter
    private lateinit var watchlistAdapter: ShelfAdapter
    private lateinit var historyAdapter: ShelfAdapter
    private lateinit var shortAdapter: ShelfAdapter
    private lateinit var topAdapter: ShelfAdapter
    private lateinit var genreAdapter: GenreTileAdapter

    private val heroSnapHelper = PagerSnapHelper()
    private val revealed = mutableSetOf<Int>()
    private var heroTouched = false
    private val motionOn get() = ValueAnimator.areAnimatorsEnabled()

    private val autoAdvance = object : Runnable {
        // Moves the billboard to the next film every few seconds unless the user is touching it
        override fun run() {
            val b = _binding ?: return
            val count = heroAdapter.itemCount
            if (count > 1 && !heroTouched) {
                val lm = b.rvHero.layoutManager as LinearLayoutManager
                val current = heroSnapHelper.findSnapView(lm)?.let { lm.getPosition(it) } ?: 0
                b.rvHero.smoothScrollToPosition((current + 1) % count)
            }
            b.rvHero.postDelayed(this, HERO_INTERVAL_MS)
        }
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
        setupHero()
        setupShelves()
        setupMoodChips()
        setupRefresh()
        setupClickListeners()
        observeViewModel()
        collectEvents()
        binding.pbHero.startShimmer()
        binding.pbMood.startShimmer()
        binding.pbGenres.startShimmer()
        binding.nestedScroll.bindBottomNavScroll(requireActivity() as MainActivity) { y ->
            binding.toolbarBackdrop.alpha = (y / dp(220).toFloat()).coerceIn(0f, 1f)
        }
        binding.root.alpha = 0f
        binding.root.animate().alpha(1f).setDuration(280).setInterpolator(DecelerateInterpolator()).start()
    }

    // Titles, subtitles and "See all" targets for every shelf
    private fun setupHeaders() {
        header(binding.headerWatchlist, "Your watchlist", "Saved on this phone") { findNavController().navigate(R.id.nav_library) }
        header(binding.headerHistory, "Recently viewed", "Pick up where you left off") { findNavController().navigate(R.id.nav_library) }
        header(binding.headerShort, "Under 2 hours tonight", "Strictly less than 120 minutes") {
            openDiscover(HomeShelves.UNDER_TWO_HOURS_QUERY)
        }
        header(binding.headerTop, "Top 10 in Neon Noir", "By IMDb rating, from the curated catalog") {
            findNavController().navigate(
                HomeFragmentDirections.actionHomeToSearch(keyword = "", section = com.neonnoir.presentation.search.SearchFragment.SECTION_TOP)
            )
        }
        header(binding.headerGenres, "Browse genres", "Jump into a genre search") { findNavController().navigate(R.id.nav_search) }
        header(binding.headerMood, "", "Ranked by mood from 49 curated titles") {
            viewModel.selectedMood.value?.let { openDiscover(it.query) }
        }
    }

    // Fills one section header and its "See all" action
    private fun header(h: ViewSectionHeaderBinding, title: String, subtitle: String, onSeeAll: () -> Unit) {
        h.tvSectionTitle.text = title
        h.tvSectionSubtitle.text = subtitle
        h.tvSectionSubtitle.show()
        h.tvViewAll.text = "SEE ALL →"
        h.tvViewAll.show()
        h.tvViewAll.setOnClickListener { onSeeAll() }
    }

    // Billboard carousel: snap paging, dots, slow zoom on the current film, auto-advance
    @SuppressLint("ClickableViewAccessibility")
    private fun setupHero() {
        heroAdapter = HeroPagerAdapter(
            onClick = { movie -> navigateToDetail(movie.imdbId) },
            onWatchlist = { movie -> viewModel.toggleWatchlist(ShelfItem(movie.imdbId, movie.title, movie.poster, "", movie.imdbRating)) }
        )
        binding.rvHero.apply {
            adapter = heroAdapter
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            setHasFixedSize(true)
        }
        heroSnapHelper.attachToRecyclerView(binding.rvHero)
        binding.rvHero.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            // Keeps the active dot in step while swiping
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                currentHeroPosition()?.let { setActiveDot(it) }
            }

            // Starts the slow zoom on the film that just settled
            override fun onScrollStateChanged(rv: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) kenBurns()
            }
        })
        binding.rvHero.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> heroTouched = true
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> heroTouched = false
            }
            false
        }
    }

    // Returns the adapter position of the billboard page in view
    private fun currentHeroPosition(): Int? {
        val lm = binding.rvHero.layoutManager as? LinearLayoutManager ?: return null
        return heroSnapHelper.findSnapView(lm)?.let { lm.getPosition(it) }
    }

    // Zooms the current billboard image slowly and resets the others (skipped when animations are off)
    private fun kenBurns() {
        if (!motionOn) return
        val lm = binding.rvHero.layoutManager as? LinearLayoutManager ?: return
        val current = heroSnapHelper.findSnapView(lm)
        for (i in 0 until binding.rvHero.childCount) {
            val page = binding.rvHero.getChildAt(i)
            val image = page.findViewById<ImageView>(R.id.iv_hero_backdrop) ?: continue
            image.animate().cancel()
            if (page == current) {
                image.scaleX = 1f
                image.scaleY = 1f
                image.animate().scaleX(1.08f).scaleY(1.08f).setDuration(HERO_INTERVAL_MS + 500)
                    .setInterpolator(LinearInterpolator()).start()
            } else {
                image.scaleX = 1f
                image.scaleY = 1f
            }
        }
    }

    // Creates the poster shelves; every poster opens on tap and shows quick actions on long-press
    private fun setupShelves() {
        val open: (ShelfItem, View) -> Unit = { item, poster -> navigateToDetail(item.imdbId, poster) }
        val quick: (ShelfItem) -> Unit = { item -> showQuickActions(item) }
        moodAdapter = ShelfAdapter(onClick = open, onLongClick = quick)
        watchlistAdapter = ShelfAdapter(onClick = open, onLongClick = quick)
        historyAdapter = ShelfAdapter(onClick = open, onLongClick = quick)
        shortAdapter = ShelfAdapter(onClick = open, onLongClick = quick)
        topAdapter = ShelfAdapter(ranked = true, onClick = open, onLongClick = quick)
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
            val chip = requireContext().noirChip(mood.label, MoodIcons.forMood(mood.id), mood.id == selectedId) {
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
                    heroAdapter.submitList(resource.data) { binding.rvHero.post { kenBurns() } }
                    buildHeroIndicator(resource.data.size)
                }
                is Resource.Error -> {
                    binding.swipeRefresh.isRefreshing = false
                    binding.pbHero.stopShimmer()
                    binding.tvError.text = "Check your connection. Mood shelves still work offline."
                    reveal(binding.layoutError)
                }
            }
        }
        viewModel.selectedMood.observe(viewLifecycleOwner) { mood ->
            binding.headerMood.tvSectionTitle.text = mood.label
            binding.headerMood.tvSectionTitle.setStartIcon(MoodIcons.forMood(mood.id), R.color.primary, sizeDp = 22, paddingDp = 10)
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
                    binding.pbMood.stopShimmer()
                    binding.pbMood.hide()
                    moodAdapter.submitList(resource.data.items) { binding.rvMood.scrollToPosition(0) }
                    reveal(binding.rvMood)
                }
                is Resource.Error -> {
                    binding.pbMood.stopShimmer()
                    binding.pbMood.hide()
                    showMessage(resource.message)
                }
            }
        }
        viewModel.watchlist.observe(viewLifecycleOwner) { items ->
            watchlistAdapter.submitList(items)
            binding.headerWatchlist.tvSectionSubtitle.text = "${items.size} saved on this phone"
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
                binding.pbGenres.stopShimmer()
                binding.pbGenres.hide()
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
        binding.ivAvatar.setOnClickListener { findNavController().navigate(R.id.nav_profile) }
        binding.btnSurprise.setStartIcon(R.drawable.ic_dice, R.color.on_surface, sizeDp = 16)
        binding.btnSurprise.setOnClickListener { viewModel.surpriseMe() }
        binding.btnRetry.setOnClickListener {
            binding.layoutError.hide()
            binding.pbHero.show()
            binding.pbHero.startShimmer()
            viewModel.refresh()
        }
    }

    // Fades and lifts a section in the first time it gets content
    private fun reveal(view: View) {
        if (view.visibility == View.VISIBLE && view.id in revealed) return
        view.show()
        if (!motionOn || !revealed.add(view.id)) return
        view.alpha = 0f
        view.translationY = dp(18).toFloat()
        view.animate().alpha(1f).translationY(0f).setDuration(360).setInterpolator(DecelerateInterpolator()).start()
    }

    // Creates one dot per billboard page
    private fun buildHeroIndicator(count: Int) {
        val container = binding.heroIndicator
        if (container.childCount == count) return
        container.removeAllViews()
        repeat(count) {
            val dot = View(requireContext())
            dot.background = ContextCompat.getDrawable(requireContext(), R.drawable.shape_dot)
            dot.layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginStart = dp(3); marginEnd = dp(3) }
            container.addView(dot)
        }
        setActiveDot(0)
    }

    // Highlights the active dot (crimson, widened) and dims the rest
    private fun setActiveDot(active: Int) {
        val container = binding.heroIndicator
        val on = ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.primary))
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
        findNavController().navigate(HomeFragmentDirections.actionHomeToDiscover(query))
    }

    // Navigates to the detail screen, with a shared poster transition when a view is given
    private fun navigateToDetail(imdbId: String, sharedView: View? = null) {
        val action = HomeFragmentDirections.actionHomeToDetail(imdbId)
        if (sharedView != null) {
            findNavController().navigate(action, FragmentNavigatorExtras(sharedView to "poster_$imdbId"))
        } else {
            findNavController().navigate(action)
        }
    }

    // Navigates to Search, optionally pre-filled with a genre keyword
    private fun navigateToSearch(keyword: String) {
        findNavController().navigate(HomeFragmentDirections.actionHomeToSearch(keyword))
    }

    // Refreshes the avatar and starts the billboard's auto-advance
    override fun onResume() {
        super.onResume()
        binding.ivAvatar.loadCurrentUserAvatar()
        binding.rvHero.removeCallbacks(autoAdvance)
        if (motionOn) binding.rvHero.postDelayed(autoAdvance, HERO_INTERVAL_MS)
    }

    // Stops the auto-advance while the screen is hidden
    override fun onPause() {
        super.onPause()
        binding.rvHero.removeCallbacks(autoAdvance)
    }

    // Cleans up ViewBinding reference to prevent memory leaks
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val HERO_INTERVAL_MS = 6000L
    }
}
