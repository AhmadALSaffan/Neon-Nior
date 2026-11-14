package com.neonnoir.presentation.library

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.FragmentNavigatorExtras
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
import com.neonnoir.presentation.common.setStartIcon
import com.neonnoir.util.loadCurrentUserAvatar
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

    // Inflates ViewBinding and returns the root view
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentLibraryBinding.inflate(inflater, container, false)
        return binding.root
    }

    // Builds tabs, lists, swipe-to-remove and observers
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupLists()
        setupActions()
        observeViewModel()
        collectEvents()
        val host = requireActivity() as MainActivity
        binding.scrollWatchlist.bindBottomNavScroll(host)
        binding.scrollHistory.bindBottomNavScroll(host)
    }

    // Creates both lists and lets rows be swiped away
    private fun setupLists() {
        val open: (LibraryRow, View) -> Unit = { row, poster -> navigateToDetail(row.imdbId, poster) }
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

    // Tabs, Pick one for tonight, Clear all and the avatar
    private fun setupActions() {
        binding.tabWatchlist.setOnClickListener { viewModel.setTab(LibraryTab.WATCHLIST) }
        binding.tabHistory.setOnClickListener { viewModel.setTab(LibraryTab.HISTORY) }
        binding.tvPick.setStartIcon(R.drawable.ic_dice, R.color.on_primary, sizeDp = 20, paddingDp = 10)
        binding.btnPick.setOnClickListener { viewModel.pickForTonight() }
        binding.tvSwipeHint.setStartIcon(R.drawable.ic_trash, R.color.secondary_fixed_dim, sizeDp = 14, paddingDp = 6)
        binding.btnClearHistory.setOnClickListener { confirmClearHistory() }
        binding.ivAvatar.setOnClickListener { findNavController().navigate(R.id.nav_profile) }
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
            binding.tvStatCount.text = s.count.toString()
            binding.tvStatCountLabel.text = if (s.count == 1) "film" else "films"
            binding.tvStatTime.text = if (s.totalMinutes > 0) Library.formatTotal(s.totalMinutes) else "—"
            binding.tvStatTimeLabel.text = if (s.unknownRuntimes > 0 && s.totalMinutes > 0) "to watch, +${s.unknownRuntimes} unknown" else "to watch"
            binding.tvStatRating.text = s.averageRating?.let { String.format(Locale.US, "%.1f", it) } ?: "—"
            renderSortChips(view.sort)
            render()
        }
        viewModel.history.observe(viewLifecycleOwner) { list ->
            val now = System.currentTimeMillis()
            val dateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM)
            historyAdapter.submitList(list.map { h ->
                LibraryRow(h.imdbId, h.title, h.poster, Library.viewedLabel(h.watchedAt, now) { dateFormat.format(Date(it)) }, 0f)
            })
            binding.tvHistoryCount.text = "${list.size} ${if (list.size == 1) "film" else "films"} · swipe left to remove"
            render()
        }
    }

    // Shows the right panel for the tab, or an empty state with a way forward
    private fun render() {
        val b = _binding ?: return
        val onWatchlist = viewModel.tab.value == LibraryTab.WATCHLIST
        b.tabWatchlist.setBackgroundResource(if (onWatchlist) R.drawable.bg_button_primary else 0)
        b.tabHistory.setBackgroundResource(if (onWatchlist) 0 else R.drawable.bg_button_primary)
        b.tvTabWatchlist.setTextColor(color(if (onWatchlist) R.color.on_primary else R.color.on_surface_variant))
        b.tvTabHistory.setTextColor(color(if (onWatchlist) R.color.on_surface_variant else R.color.on_primary))
        val watchCount = viewModel.watchlist.value?.items?.size
        val historyCount = viewModel.history.value?.size
        b.tvTabWatchlist.text = if (watchCount != null && watchCount > 0) "Watchlist · $watchCount" else "Watchlist"

        val empty = if (onWatchlist) watchCount == 0 else historyCount == 0
        b.scrollWatchlist.visibility = if (onWatchlist && !empty) View.VISIBLE else View.GONE
        b.scrollHistory.visibility = if (!onWatchlist && !empty) View.VISIBLE else View.GONE
        b.layoutEmpty.visibility = if (empty) View.VISIBLE else View.GONE
        if (empty) {
            if (onWatchlist) {
                b.ivEmptyIcon.setImageResource(R.drawable.ic_bookmark_outline)
                b.tvEmptyTitle.text = "Your watchlist is empty"
                b.tvEmptyBody.text = "Save films from Home, Search or any detail page. Hold a poster to save it fast."
                b.btnEmptyAction.text = "Find something to watch"
                b.btnEmptyAction.setOnClickListener { findNavController().navigate(R.id.nav_home) }
            } else {
                b.ivEmptyIcon.setImageResource(R.drawable.ic_history)
                b.tvEmptyTitle.text = "Nothing viewed yet"
                b.tvEmptyBody.text = "Films you open will show up here, newest first."
                b.btnEmptyAction.text = "Browse by mood"
                b.btnEmptyAction.setOnClickListener { findNavController().navigate(R.id.nav_search) }
            }
        }
    }

    // One chip per sort order; the chosen order is remembered
    private fun renderSortChips(selected: WatchlistSort) {
        val group = binding.chipSort
        group.removeAllViews()
        WatchlistSort.entries.forEach { sort ->
            group.addView(requireContext().noirChip(sort.label, null, sort == selected) { viewModel.setSort(sort) })
        }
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
        AlertDialog.Builder(requireContext())
            .setTitle("Clear viewing history?")
            .setMessage("This removes every film from Recently viewed. Your watchlist stays as it is.")
            .setPositiveButton("Clear") { _, _ -> viewModel.clearHistory() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // Resolves a colour resource
    private fun color(res: Int): Int = ContextCompat.getColor(requireContext(), res)

    // Opens the existing detail screen, with a shared poster transition when a view is given
    private fun navigateToDetail(imdbId: String, sharedView: View? = null) {
        val action = LibraryFragmentDirections.actionLibraryToDetail(imdbId)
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
}
