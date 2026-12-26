package com.neonnoir.presentation.library

import com.neonnoir.presentation.common.motion.countTo
import com.neonnoir.presentation.common.motion.roll
import com.neonnoir.presentation.common.motion.stagger
import com.neonnoir.presentation.common.motion.prepareTransitions
import com.neonnoir.presentation.common.motion.openFilm
import com.neonnoir.presentation.common.motion.leaveForTab
import com.neonnoir.presentation.common.motion.enterAsTab
import com.neonnoir.presentation.common.views.hide
import com.neonnoir.presentation.common.views.show
import com.neonnoir.presentation.common.fitSystemBars
import androidx.core.view.isVisible
import androidx.core.view.children
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.neonnoir.MainActivity
import com.neonnoir.R
import com.neonnoir.databinding.FragmentLibraryBinding
import com.neonnoir.domain.discovery.RuntimeFormat
import com.neonnoir.domain.library.Library
import com.neonnoir.domain.library.WatchlistSort
import com.neonnoir.presentation.common.adapters.LibraryRow
import com.neonnoir.presentation.common.adapters.LibraryRowAdapter
import com.neonnoir.presentation.common.attachSwipeToRemove
import com.neonnoir.presentation.common.bindBottomNavScroll
import com.neonnoir.presentation.common.noirChip
import com.neonnoir.presentation.common.noirSnackbar
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@AndroidEntryPoint
class LibraryFragment : Fragment(R.layout.fragment_library) {

    private var _binding: FragmentLibraryBinding? = null
    private val binding get() = _binding!!

    private val viewModel: LibraryViewModel by viewModels()

    private lateinit var watchlistAdapter: LibraryRowAdapter
    private lateinit var historyAdapter: LibraryRowAdapter
    private var enteredOnce = false
    private var shownTab: LibraryTab? = null

    // Library is a tab, so it fades through to its neighbours
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enterAsTab()
    }

    // Inflates ViewBinding and returns the root view
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentLibraryBinding.inflate(inflater, container, false)
        return binding.root
    }

    // Builds tabs, lists, swipe-to-remove and observers
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.rootLibrary.fitSystemBars(top = true)
        binding.scrollWatchlist.fitSystemBars(dock = true)
        binding.scrollHistory.fitSystemBars(dock = true)
        shownTab = null
        setupLists()
        setupActions()
        observeViewModel()
        collectEvents()
        val host = requireActivity() as MainActivity
        binding.scrollWatchlist.bindBottomNavScroll(host)
        binding.scrollHistory.bindBottomNavScroll(host)
        prepareTransitions(view)
    }

    // Creates both lists and lets rows be swiped away
    private fun setupLists() {
        val open: (LibraryRow, View) -> Unit = { row, poster -> navigateToDetail(row.imdbId, row.poster, poster) }
        watchlistAdapter = LibraryRowAdapter(open)
        historyAdapter = LibraryRowAdapter(open)
        binding.rvWatchlist.layoutManager = LinearLayoutManager(requireContext())
        binding.rvWatchlist.adapter = watchlistAdapter
        binding.rvHistory.layoutManager = LinearLayoutManager(requireContext())
        binding.rvHistory.adapter = historyAdapter
        binding.rvWatchlist.attachSwipeToRemove { position ->
            watchlistAdapter.currentList.getOrNull(position)?.let { viewModel.remove(it.imdbId) }
        }
        binding.rvHistory.attachSwipeToRemove { position ->
            val row = historyAdapter.currentList.getOrNull(position) ?: return@attachSwipeToRemove
            viewModel.history.value?.firstOrNull { it.imdbId == row.imdbId }?.let { viewModel.removeFromHistory(it) }
        }
    }

    // Tabs, Pick one for tonight and Clear all
    private fun setupActions() {
        binding.tabsLibrary.setItems("Watchlist", "Recently viewed") { index ->
            viewModel.setTab(if (index == 0) LibraryTab.WATCHLIST else LibraryTab.HISTORY)
        }
        binding.btnPick.setOnClickListener {
            binding.ivPick.roll()
            viewModel.pickForTonight()
        }
        binding.btnClearHistory.setOnClickListener { confirmClearHistory() }
        WatchlistSort.entries.forEach { sort ->
            binding.chipSort.addView(requireContext().noirChip(sort.label, null, false) { viewModel.setSort(sort) }.apply {
                id = View.generateViewId()
                tag = sort
            })
        }
    }

    // Observes the tab, the watchlist (with stats and sort) and the viewing history
    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.tab.collect { render() }
            }
        }
        viewModel.watchlist.observe(viewLifecycleOwner) { view ->
            watchlistAdapter.submitList(view.items.map { item ->
                LibraryRow(
                    item.imdbId, item.title, item.poster,
                    listOfNotNull(item.year.takeIf { it.isNotBlank() }, item.genre.takeIf { it.isNotBlank() },
                        item.runtimeMinutes?.let { RuntimeFormat.short(it) }).joinToString(" · "),
                    item.rating
                )
            })
            val s = view.stats
            binding.tvStatCount.countTo(s.count.toFloat()) { it.toInt().toString() }
            binding.tvStatCountLabel.text = if (s.count == 1) "film" else "films"
            binding.tvStatTime.text = if (s.totalMinutes > 0) Library.formatTotal(s.totalMinutes) else "–"
            binding.tvStatTimeLabel.text = if (s.unknownRuntimes > 0 && s.totalMinutes > 0) "to watch, +${s.unknownRuntimes} unknown" else "to watch"
            s.averageRating.let { avg ->
                if (avg == null) binding.tvStatRating.text = "–"
                else binding.tvStatRating.countTo(avg.toFloat()) { String.format(Locale.US, "%.1f", it) }
            }
            binding.chipSort.children.filterIsInstance<Chip>().forEach { it.isChecked = it.tag == view.sort }
            render()
        }
        viewModel.history.observe(viewLifecycleOwner) { list ->
            val now = System.currentTimeMillis()
            val dateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM)
            historyAdapter.submitList(list.map { h ->
                LibraryRow(h.imdbId, h.title, h.poster, Library.viewedLabel(h.watchedAt, now) { dateFormat.format(Date(it)) }, 0f)
            })
            binding.tvHistoryCount.text = "${list.size} ${if (list.size == 1) "film" else "films"}"
            render()
        }
    }

    // Shows the right panel for the tab, or an empty state with a way forward
    private fun render() {
        val b = _binding ?: return
        val onWatchlist = viewModel.tab.value == LibraryTab.WATCHLIST
        val watchCount = viewModel.watchlist.value?.items?.size
        val historyCount = viewModel.history.value?.size
        b.tabsLibrary.setLabel(0, if (watchCount != null && watchCount > 0) "Watchlist · $watchCount" else "Watchlist")
        b.tabsLibrary.select(if (onWatchlist) 0 else 1)

        val empty = if (onWatchlist) watchCount == 0 else historyCount == 0
        b.scrollWatchlist.isVisible = onWatchlist && !empty
        b.scrollHistory.isVisible = !onWatchlist && !empty
        when {
            !empty -> b.layoutState.hide()
            onWatchlist -> b.layoutState.show(
                R.drawable.ic_bookmark_outline, "Your watchlist is empty",
                "Save films from Home, Search or any film page. Hold a poster to save it fast.",
                "Find something to watch", { openTab(R.id.nav_home) }
            )
            else -> b.layoutState.show(
                R.drawable.ic_history, "Nothing viewed yet",
                "Films you open will show up here, newest first.",
                "Browse by mood", { openTab(R.id.nav_search) }
            )
        }
        // Rows rise in when the user arrives on a tab, not on every data change
        val tab = viewModel.tab.value
        val ready = if (onWatchlist) watchCount != null else historyCount != null
        if (ready && shownTab != tab) {
            if (shownTab != null || !enteredOnce) (if (onWatchlist) b.rvWatchlist else b.rvHistory).stagger()
            enteredOnce = true
            shownTab = tab
            (activity as? MainActivity)?.showBottomNav()
        }
    }

    // Opens a sibling tab from an empty state
    private fun openTab(destination: Int) {
        leaveForTab()
        findNavController().navigate(destination)
    }

    // Opens a picked film, and offers Undo after removing from the watchlist or history
    private fun collectEvents() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        is LibraryEvent.OpenDetail -> navigateToDetail(event.imdbId)
                        is LibraryEvent.Removed -> undoBar("Removed ${event.entry.title} from your watchlist") { viewModel.undoRemove(event.entry) }
                        is LibraryEvent.HistoryRemoved -> undoBar("Removed ${event.entry.title} from history") { viewModel.undoHistory(event.entry) }
                    }
                }
            }
        }
    }

    // Shows a message with an Undo action above the nav island
    private fun undoBar(text: String, onUndo: () -> Unit) {
        noirSnackbar(binding.root, text)
            .setAction("Undo") { onUndo() }
            .setActionTextColor(color(R.color.primary))
            .show()
    }

    // Asks before wiping the whole history
    private fun confirmClearHistory() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Clear viewing history?")
            .setMessage("This removes every film from Recently viewed. Your watchlist stays as it is.")
            .setPositiveButton("Clear") { _, _ -> viewModel.clearHistory() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // Resolves a colour resource
    private fun color(res: Int): Int = ContextCompat.getColor(requireContext(), res)

    // Opens a film; when its poster was tapped, the poster grows into the page
    private fun navigateToDetail(imdbId: String, posterUrl: String = "", poster: View? = null) {
        openFilm(LibraryFragmentDirections.actionLibraryToDetail(imdbId, posterUrl), imdbId, poster)
    }

    // Cleans up ViewBinding reference to prevent memory leaks
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
