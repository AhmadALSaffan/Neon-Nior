package com.neonnoir.presentation.library

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.neonnoir.Data.discovery.DiscoveryRepository
import com.neonnoir.Data.local.entity.HistoryEntity
import com.neonnoir.Data.local.entity.WatchlistEntity
import com.neonnoir.Data.repository.MovieRepository
import com.neonnoir.domain.library.Library
import com.neonnoir.domain.library.LibraryItem
import com.neonnoir.domain.library.WatchlistSort
import com.neonnoir.domain.library.WatchlistStats
import com.neonnoir.domain.search.TitleSearch
import com.neonnoir.domain.usecase.GetMovieByIdUseCase
import com.neonnoir.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LibraryTab { WATCHLIST, HISTORY }

data class WatchlistView(val items: List<LibraryItem>, val stats: WatchlistStats, val sort: WatchlistSort)

sealed interface LibraryEvent {
    data class OpenDetail(val imdbId: String) : LibraryEvent
    data class Removed(val entry: WatchlistEntity) : LibraryEvent
    data class HistoryRemoved(val entry: HistoryEntity) : LibraryEvent
}

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val movies: MovieRepository,
    private val discovery: DiscoveryRepository,
    private val getMovieById: GetMovieByIdUseCase,
    @ApplicationContext context: Context
) : ViewModel() {

    private val prefs = context.getSharedPreferences("library_prefs", Context.MODE_PRIVATE)

    private val _tab = MutableStateFlow(LibraryTab.WATCHLIST)
    val tab: StateFlow<LibraryTab> = _tab.asStateFlow()

    private val sort = MutableStateFlow(
        WatchlistSort.entries.firstOrNull { it.name == prefs.getString(KEY_SORT, null) } ?: WatchlistSort.RECENT
    )

    private var entries: Map<String, WatchlistEntity> = emptyMap()
    private val backfilled = mutableSetOf<String>()

    val watchlist: LiveData<WatchlistView> = movies.getWatchlist()
        .onEach { list ->
            entries = list.associateBy { it.imdbId }
            backfillRuntimes(list)
        }
        .map { list -> list.map { it.toItem() } }
        .combine(sort) { items, s -> WatchlistView(Library.sort(items, s), Library.stats(items), s) }
        .asLiveData()

    val history: LiveData<List<HistoryEntity>> = movies.getHistory().asLiveData()

    private val _events = Channel<LibraryEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    // Switches between the watchlist and recently viewed
    fun setTab(tab: LibraryTab) { _tab.value = tab }

    // Changes and remembers the watchlist order
    fun setSort(value: WatchlistSort) {
        sort.value = value
        prefs.edit().putString(KEY_SORT, value.name).apply()
    }

    // Opens a random saved film for tonight, preferring ones under two hours
    fun pickForTonight() {
        val items = watchlist.value?.items.orEmpty()
        val pick = Library.pickForTonight(items) ?: return
        viewModelScope.launch { _events.send(LibraryEvent.OpenDetail(pick.imdbId)) }
    }

    // Removes a film from the watchlist (swipe) and keeps the row so Undo can restore it exactly
    fun remove(imdbId: String) {
        val entry = entries[imdbId] ?: return
        viewModelScope.launch {
            movies.removeFromWatchlist(imdbId)
            _events.send(LibraryEvent.Removed(entry))
        }
    }

    // Puts a removed watchlist row back
    fun undoRemove(entry: WatchlistEntity) {
        viewModelScope.launch { movies.restoreWatchlistEntry(entry) }
    }

    // Removes one film from viewing history (swipe)
    fun removeFromHistory(entry: HistoryEntity) {
        viewModelScope.launch {
            movies.removeFromHistory(entry.imdbId)
            _events.send(LibraryEvent.HistoryRemoved(entry))
        }
    }

    // Puts a removed history row back
    fun undoHistory(entry: HistoryEntity) {
        viewModelScope.launch { movies.recordViewEntry(entry) }
    }

    // Clears all viewing history
    fun clearHistory() {
        viewModelScope.launch { movies.clearHistory() }
    }

    // Fills in missing runtimes for films saved before runtimes were stored: catalog first, then OMDb's cache
    private fun backfillRuntimes(list: List<WatchlistEntity>) {
        val missing = list.filter { it.runtimeMinutes == null && backfilled.add(it.imdbId) }
        if (missing.isEmpty()) return
        viewModelScope.launch {
            val catalog = (discovery.catalog() as? Resource.Success)?.data?.movies?.associateBy { it.imdbId }.orEmpty()
            for (entry in missing) {
                val minutes = catalog[entry.imdbId]?.runtimeMinutes
                    ?: TitleSearch.runtimeMinutes((getMovieById(entry.imdbId) as? Resource.Success)?.data?.runtime)
                if (minutes != null) movies.setWatchlistRuntime(entry.imdbId, minutes)
            }
        }
    }

    // Maps a stored watchlist row to what the list shows
    private fun WatchlistEntity.toItem() = LibraryItem(
        imdbId = imdbId,
        title = title,
        year = year,
        poster = poster,
        genre = genre.substringBefore(",").trim(),
        rating = rating,
        runtimeMinutes = runtimeMinutes,
        addedAt = addedAt
    )

    private companion object {
        const val KEY_SORT = "watchlist_sort"
    }
}
