package com.neonnoir.presentation.search

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.FragmentNavigatorExtras
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipDrawable
import com.neonnoir.MainActivity
import com.neonnoir.R
import com.neonnoir.databinding.FragmentSearchBinding
import com.neonnoir.databinding.ViewSectionHeaderBinding
import com.neonnoir.domain.discovery.DiscoveryResult
import com.neonnoir.domain.discovery.ExclusionReason
import com.neonnoir.domain.discovery.ExplanationBuilder
import com.neonnoir.domain.discovery.RuntimeFormat
import com.neonnoir.domain.home.HomeShelves
import com.neonnoir.domain.search.DecadeFilter
import com.neonnoir.domain.search.SearchFilters
import com.neonnoir.domain.search.SearchMode
import com.neonnoir.domain.search.TypeFilter
import com.neonnoir.presentation.common.MoodIcons
import com.neonnoir.presentation.common.QuickActionTarget
import com.neonnoir.presentation.common.noirChip
import com.neonnoir.presentation.common.setStartIcon
import com.neonnoir.presentation.common.adapters.DiscoveryResultAdapter
import com.neonnoir.presentation.common.adapters.GenreTileAdapter
import com.neonnoir.presentation.common.adapters.RankRowAdapter
import com.neonnoir.presentation.common.adapters.TitleResultAdapter
import com.neonnoir.presentation.common.bindBottomNavScroll
import com.neonnoir.presentation.common.noirSnackbar
import com.neonnoir.presentation.common.showQuickActions
import com.neonnoir.presentation.common.showWatchlistChange
import com.neonnoir.util.hide
import com.neonnoir.util.loadCurrentUserAvatar
import com.neonnoir.util.show
import com.neonnoir.util.startShimmer
import com.neonnoir.util.stopShimmer
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SearchFragment : Fragment(R.layout.fragment_search) {

    private var _binding: FragmentSearchBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SearchViewModel by viewModels()
    private val args: SearchFragmentArgs by navArgs()

    private lateinit var titleAdapter: TitleResultAdapter
    private lateinit var moodAdapter: DiscoveryResultAdapter
    private lateinit var topAdapter: RankRowAdapter
    private lateinit var genreAdapter: GenreTileAdapter
    private var pendingTopScroll = false

    // Inflates ViewBinding and returns the root view
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSearchBinding.inflate(inflater, container, false)
        return binding.root
    }

    // Builds the bar, toggle, chips, default content and result lists, then applies any arguments
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupHeaders()
        setupLists()
        setupSearchBar()
        setupModeToggle()
        setupMoodChips()
        setupStateActions()
        observeViewModel()
        collectEvents()
        binding.pbGenres.startShimmer()
        val host = requireActivity() as MainActivity
        binding.scrollDefault.bindBottomNavScroll(host)
        binding.scrollResults.bindBottomNavScroll(host)
        if (savedInstanceState == null) applyArguments()
    }

    // Pre-fills a genre keyword, or jumps to the Top 10 when opened from Home's "See all"
    private fun applyArguments() {
        if (args.keyword.isNotBlank()) {
            binding.etSearch.setText(args.keyword)
            binding.etSearch.setSelection(args.keyword.length)
        }
        if (args.section == SECTION_TOP) {
            pendingTopScroll = true
            scrollToTopTen()
        }
    }

    // Scrolls to the Top 10 once the sections above it have their final height
    private fun scrollToTopTen() {
        if (!pendingTopScroll) return
        binding.scrollDefault.post {
            val b = _binding ?: return@post
            b.scrollDefault.smoothScrollTo(0, b.headerTop.root.top)
            if (b.rvGenres.isShown && topAdapter.itemCount > 0) pendingTopScroll = false
        }
    }

    // Section titles for the default content
    private fun setupHeaders() {
        header(binding.headerMoods, "Try a mood", "Tap one to search the curated catalog by feel")
        header(binding.headerGenres, "Browse genres", "Jump into a genre search")
        header(binding.headerTop, "Top 10 in Neon Noir", "By IMDb rating, from the curated catalog")
    }

    // Fills one section header
    private fun header(h: ViewSectionHeaderBinding, title: String, subtitle: String) {
        h.tvSectionTitle.text = title
        h.tvSectionSubtitle.text = subtitle
        h.tvSectionSubtitle.show()
    }

    // Creates the result, Top 10 and genre lists
    private fun setupLists() {
        titleAdapter = TitleResultAdapter(
            onClick = { item, poster -> navigateToDetail(item.imdbId, poster) },
            onLongClick = { item ->
                quickActions(QuickActionTarget(item.imdbId, item.title, item.poster, listOf(item.year, item.type).joinToString(" · ")))
            }
        )
        moodAdapter = DiscoveryResultAdapter { imdbId -> navigateToDetail(imdbId) }
        binding.rvResults.layoutManager = LinearLayoutManager(requireContext())
        binding.rvResults.adapter = titleAdapter

        topAdapter = RankRowAdapter(
            onClick = { item, poster -> navigateToDetail(item.imdbId, poster) },
            onLongClick = { item -> quickActions(QuickActionTarget(item.imdbId, item.title, item.poster, item.meta)) }
        )
        binding.rvTop.layoutManager = LinearLayoutManager(requireContext())
        binding.rvTop.adapter = topAdapter

        genreAdapter = GenreTileAdapter { keyword ->
            viewModel.setMode(SearchMode.TITLES)
            binding.etSearch.setText(keyword)
            binding.etSearch.setSelection(keyword.length)
        }
        binding.rvGenres.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.rvGenres.adapter = genreAdapter
    }

    // Typing searches after a short pause; the clear button and Search key behave as expected
    private fun setupSearchBar() {
        binding.etSearch.doAfterTextChanged { text ->
            val q = text?.toString().orEmpty()
            binding.btnClear.visibility = if (q.isEmpty()) View.GONE else View.VISIBLE
            viewModel.setQuery(q)
        }
        binding.btnClear.setOnClickListener {
            binding.etSearch.setText("")
            binding.etSearch.requestFocus()
        }
        binding.etSearch.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                viewModel.saveRecentSearch(v.text?.toString().orEmpty())
                hideKeyboard()
                true
            } else false
        }
        binding.tvClearAll.setOnClickListener { viewModel.clearRecentSearches() }
    }

    // The Titles | By mood switch
    private fun setupModeToggle() {
        binding.tabTitles.setOnClickListener { viewModel.setMode(SearchMode.TITLES) }
        binding.tabMood.setOnClickListener { viewModel.setMode(SearchMode.MOOD) }
    }

    // Mood suggestions: tapping one switches to mood search and fills the bar
    private fun setupMoodChips() {
        binding.chipMoods.removeAllViews()
        HomeShelves.MOODS.forEach { mood ->
            binding.chipMoods.addView(chip(mood.label, checked = false, icon = MoodIcons.forMood(mood.id)) {
                viewModel.setMode(SearchMode.MOOD)
                binding.etSearch.setText(mood.query)
                binding.etSearch.setSelection(mood.query.length)
                viewModel.saveRecentSearch(mood.query)
            })
        }
    }

    // Wires the empty-state buttons
    private fun setupStateActions() {
        binding.cardMoodHint.setOnClickListener { viewModel.setMode(SearchMode.MOOD) }
        binding.btnStateSecondary.setOnClickListener { viewModel.clearFilters() }
    }

    // Builds one chip in the app's choice-chip style, optionally with an outline icon
    private fun chip(text: String, checked: Boolean, icon: Int? = null, onClick: () -> Unit): Chip =
        requireContext().noirChip(text, icon, checked, onClick)

    // Rebuilds the filter chips for the current mode; type chips only apply to title search
    private fun renderFilterChips(mode: SearchMode, filters: SearchFilters) {
        val group = binding.chipFilters
        group.removeAllViews()
        if (mode == SearchMode.TITLES) {
            TypeFilter.entries.forEach { type ->
                group.addView(chip(type.label, filters.type == type) { viewModel.setType(type) })
            }
        }
        DecadeFilter.entries.forEach { decade ->
            group.addView(chip(decade.label, filters.decade == decade) { viewModel.toggleDecade(decade) })
        }
        group.addView(chip("Under 2h", filters.underTwoHours, icon = R.drawable.ic_clock) { viewModel.toggleUnderTwoHours() })
    }

    // Styles the Titles | By mood switch and updates the bar's hint
    private fun renderMode(mode: SearchMode) {
        val onTitles = mode == SearchMode.TITLES
        binding.tabTitles.setBackgroundResource(if (onTitles) R.drawable.bg_button_primary else 0)
        binding.tabMood.setBackgroundResource(if (onTitles) 0 else R.drawable.bg_button_primary)
        binding.tvTabTitles.setTextColor(color(if (onTitles) R.color.on_primary else R.color.on_surface_variant))
        binding.tvTabMood.setTextColor(color(if (onTitles) R.color.on_surface_variant else R.color.on_primary))
        binding.tvTabMood.setStartIcon(R.drawable.ic_sparkles, if (onTitles) R.color.on_surface_variant else R.color.on_primary, sizeDp = 16)
        binding.etSearch.hint = if (onTitles) "A title, or a mood like “wintry mystery”" else "Describe a mood, in Arabic or English"
    }

    // Observes results, default content and chips
    private fun observeViewModel() {
        viewModel.uiState.observe(viewLifecycleOwner) { render(it) }
        viewModel.topTen.observe(viewLifecycleOwner) { topAdapter.submitList(it) { scrollToTopTen() } }
        viewModel.genreItems.observe(viewLifecycleOwner) { items ->
            if (items.isNotEmpty()) {
                binding.pbGenres.stopShimmer()
                binding.pbGenres.hide()
                binding.rvGenres.show()
                genreAdapter.submitList(items) { scrollToTopTen() }
            }
        }
        viewModel.recentSearches.observe(viewLifecycleOwner) { renderRecent(it) }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.mode.combine(viewModel.filters) { m, f -> m to f }.collect { (m, f) ->
                    renderMode(m)
                    renderFilterChips(m, f)
                }
            }
        }
    }

    // Shows exactly one panel for the current state and fills it
    private fun render(state: SearchUiState) {
        val idle = state is SearchUiState.Idle
        binding.scrollDefault.visibility = if (idle) View.VISIBLE else View.GONE
        binding.pbLoading.visibility = if (state is SearchUiState.Loading) View.VISIBLE else View.GONE
        binding.scrollResults.visibility = if (state is SearchUiState.Titles || state is SearchUiState.Mood) View.VISIBLE else View.GONE
        binding.layoutState.visibility = if (state is SearchUiState.Empty || state is SearchUiState.Offline) View.VISIBLE else View.GONE
        when (state) {
            is SearchUiState.Titles -> showTitles(state)
            is SearchUiState.Mood -> showMood(state.result)
            is SearchUiState.Empty -> showEmpty(state)
            is SearchUiState.Offline -> showOffline()
            else -> Unit
        }
    }

    // Fills the title results, with a nudge toward mood search when the text reads like a mood
    private fun showTitles(state: SearchUiState.Titles) {
        if (binding.rvResults.adapter !== titleAdapter) binding.rvResults.adapter = titleAdapter
        titleAdapter.setQuery(state.query)
        titleAdapter.submitList(state.items)
        val filtered = state.totalBeforeFilters - state.items.size
        binding.tvSummary.text = buildString {
            append(if (state.items.size == 1) "1 title" else "${state.items.size} titles")
            if (filtered > 0) append(" · $filtered hidden by filters")
            append(" · hold a poster to save")
        }
        binding.cardMoodHint.visibility = if (state.looksLikeMood) View.VISIBLE else View.GONE
        binding.layoutExcluded.hide()
        fadeIn(binding.scrollResults)
    }

    // Fills the mood results with the same summary and "left out" note as Discover
    private fun showMood(result: DiscoveryResult) {
        if (binding.rvResults.adapter !== moodAdapter) binding.rvResults.adapter = moodAdapter
        moodAdapter.submitList(result.results)
        val parts = mutableListOf("${result.results.size} of ${result.catalogSize} curated titles")
        result.query.runtime?.let { parts += ExplanationBuilder.limitText(it, false) }
        result.query.year?.let { parts += ExplanationBuilder.yearText(it, false) }
        parts += "ranked by mood"
        binding.tvSummary.text = parts.joinToString(" · ")
        binding.cardMoodHint.hide()
        if (result.excluded.isEmpty()) binding.layoutExcluded.hide() else {
            binding.tvExcluded.text = result.excluded.joinToString("\n") { ex ->
                val why = when (ex.reason) {
                    ExclusionReason.RUNTIME_OVER_LIMIT -> "${RuntimeFormat.short(ex.movie.runtimeMinutes ?: 0)}, outside ${ExplanationBuilder.limitText(result.query.runtime!!, false)}"
                    ExclusionReason.RUNTIME_UNKNOWN -> "runtime unknown"
                    ExclusionReason.YEAR_OUT_OF_RANGE -> "${ex.movie.releaseYear}, outside ${ExplanationBuilder.yearText(result.query.year!!, false)}"
                    ExclusionReason.YEAR_UNKNOWN -> "release year unknown"
                }
                "${ex.movie.title} · $why"
            }
            binding.layoutExcluded.show()
        }
        fadeIn(binding.scrollResults)
    }

    // Explains an empty result and offers the most useful next step
    private fun showEmpty(state: SearchUiState.Empty) {
        binding.ivStateIcon.setImageResource(if (state.mode == SearchMode.MOOD) R.drawable.ic_moon else R.drawable.ic_film)
        binding.btnStateSecondary.hide()
        val action: Pair<String, () -> Unit>? = when {
            state.mode == SearchMode.MOOD -> {
                binding.tvStateTitle.text = "Nothing in the catalog fits that mood"
                binding.tvStateBody.text = "Try words like wintry, mystery, neo-noir or melancholic, or loosen the limits."
                "Search titles instead" to { viewModel.setMode(SearchMode.TITLES) }
            }
            state.reason == EmptyReason.TOO_MANY -> {
                binding.tvStateTitle.text = "Keep typing…"
                binding.tvStateBody.text = "“${state.query}” matches too many titles. Add a word or two."
                null
            }
            state.reason == EmptyReason.FILTERED_OUT -> {
                binding.tvStateTitle.text = "No titles match these filters"
                binding.tvStateBody.text = "There are results for “${state.query}”, but the chips hide them."
                binding.btnStateSecondary.show()
                if (state.looksLikeMood) "Search it as a mood" to { viewModel.setMode(SearchMode.MOOD) } else null
            }
            else -> {
                binding.tvStateTitle.text = "No titles for “${state.query}”"
                binding.tvStateBody.text = if (state.looksLikeMood) "That sounds like a mood. Mood search ranks the curated catalog by feel."
                else "Check the spelling, or try fewer words."
                if (state.looksLikeMood) "Search it as a mood" to { viewModel.setMode(SearchMode.MOOD) } else null
            }
        }
        binding.btnStateAction.visibility = if (action == null) View.GONE else View.VISIBLE
        action?.let { (label, onClick) ->
            binding.btnStateAction.text = label
            binding.btnStateAction.setOnClickListener { onClick() }
        }
        fadeIn(binding.layoutState)
    }

    // Shows the offline card with Try again
    private fun showOffline() {
        binding.ivStateIcon.setImageResource(R.drawable.ic_wifi_off)
        binding.tvStateTitle.text = "You're offline"
        binding.tvStateBody.text = "Title search needs a connection. Mood search and the Top 10 still work offline."
        binding.btnStateSecondary.hide()
        binding.btnStateAction.show()
        binding.btnStateAction.text = "Try again"
        binding.btnStateAction.setOnClickListener { viewModel.retry() }
        fadeIn(binding.layoutState)
    }

    // Recent searches as tappable chips; the section hides when empty
    private fun renderRecent(searches: List<String>) {
        binding.sectionRecent.visibility = if (searches.isEmpty()) View.GONE else View.VISIBLE
        binding.llRecentChips.removeAllViews()
        val inflater = LayoutInflater.from(requireContext())
        searches.forEach { q ->
            val chip = inflater.inflate(R.layout.item_recent_chip, binding.llRecentChips, false) as TextView
            chip.text = q
            chip.setStartIcon(R.drawable.ic_history, R.color.on_surface_variant, sizeDp = 16)
            chip.textDirection = View.TEXT_DIRECTION_FIRST_STRONG
            chip.setOnClickListener {
                binding.etSearch.setText(q)
                binding.etSearch.setSelection(q.length)
            }
            binding.llRecentChips.addView(chip)
        }
    }

    // Reacts to watchlist changes (with Undo) and messages
    private fun collectEvents() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        is SearchEvent.WatchlistChanged ->
                            showWatchlistChange(binding.root, event.change) { viewModel.undoWatchlist(event.change) }
                        is SearchEvent.Message -> noirSnackbar(binding.root, event.text).show()
                    }
                }
            }
        }
    }

    // Shows the shared long-press sheet
    private fun quickActions(target: QuickActionTarget) {
        showQuickActions(
            target,
            isSaved = { viewModel.isInWatchlist(target.imdbId) },
            onToggle = { viewModel.toggleWatchlist(target.imdbId, target.title) },
            onOpen = { navigateToDetail(target.imdbId) }
        )
    }

    // Fades a panel in when its content changes
    private fun fadeIn(view: View) {
        view.alpha = 0.4f
        view.animate().alpha(1f).setDuration(180).setInterpolator(DecelerateInterpolator()).start()
    }

    // Resolves a colour resource
    private fun color(res: Int): Int = ContextCompat.getColor(requireContext(), res)

    // Hides the soft keyboard
    private fun hideKeyboard() {
        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(binding.etSearch.windowToken, 0)
        binding.etSearch.clearFocus()
    }

    // Opens the existing detail screen, with a shared poster transition when a view is given
    private fun navigateToDetail(imdbId: String, sharedView: View? = null) {
        hideKeyboard()
        val action = SearchFragmentDirections.actionSearchToDetail(imdbId)
        if (sharedView != null) findNavController().navigate(action, FragmentNavigatorExtras(sharedView to "poster_$imdbId"))
        else findNavController().navigate(action)
    }

    // Refreshes the avatar
    override fun onResume() {
        super.onResume()
        binding.ivAvatar.loadCurrentUserAvatar()
    }

    // Cleans up ViewBinding reference to prevent memory leaks
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val SECTION_TOP = "top10"
    }
}
