package com.neonnoir.presentation.search

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neonnoir.Data.discovery.DiscoveryRepository
import com.neonnoir.Data.search.RecentSearchesStore
import com.neonnoir.constants.Editorial
import com.neonnoir.domain.discovery.DiscoveryResult
import com.neonnoir.domain.home.HomeShelves
import com.neonnoir.domain.home.ShelfItem
import com.neonnoir.domain.model.SearchResult
import com.neonnoir.domain.search.DecadeFilter
import com.neonnoir.domain.search.SearchFilters
import com.neonnoir.domain.search.SearchMode
import com.neonnoir.domain.search.TitleResult
import com.neonnoir.domain.search.TitleSearch
import com.neonnoir.domain.search.TypeFilter
import com.neonnoir.domain.usecase.DiscoverMoviesUseCase
import com.neonnoir.domain.usecase.GetMovieByIdUseCase
import com.neonnoir.domain.usecase.GetTrendingUseCase
import com.neonnoir.domain.usecase.SearchMoviesUseCase
import com.neonnoir.domain.usecase.ToggleWatchlistUseCase
import com.neonnoir.domain.usecase.WatchlistChange
import com.neonnoir.presentation.common.adapters.GenreItem
import com.neonnoir.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject


sealed class SearchUiState {
    object Idle : SearchUiState()
    object Loading : SearchUiState()
    data class Titles(val query: String, val items: List<TitleResult>, val totalBeforeFilters: Int, val looksLikeMood: Boolean) : SearchUiState()
    data class Mood(val result: DiscoveryResult) : SearchUiState()
    data class Empty(val query: String, val mode: SearchMode, val reason: EmptyReason, val looksLikeMood: Boolean) : SearchUiState()
    data class Offline(val message: String) : SearchUiState()
}

enum class EmptyReason { NO_MATCH, TOO_MANY, FILTERED_OUT }

sealed interface SearchEvent {
    data class WatchlistChanged(val change: WatchlistChange) : SearchEvent
    data class Message(val text: String) : SearchEvent
}

private data class SearchRequest(val query: String, val mode: SearchMode, val filters: SearchFilters, val attempt: Int)

@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchMovies: SearchMoviesUseCase,
    private val getMovieById: GetMovieByIdUseCase,
    private val getTrending: GetTrendingUseCase,
    private val discoverMovies: DiscoverMoviesUseCase,
    private val discovery: DiscoveryRepository,
    private val watchlistToggle: ToggleWatchlistUseCase,
    private val recentStore: RecentSearchesStore
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val _mode = MutableStateFlow(SearchMode.TITLES)
    val mode: StateFlow<SearchMode> = _mode.asStateFlow()
    private val _filters = MutableStateFlow(SearchFilters())
    val filters: StateFlow<SearchFilters> = _filters.asStateFlow()
    private val attempt = MutableStateFlow(0)

    private val _uiState = MutableLiveData<SearchUiState>(SearchUiState.Idle)
    val uiState: LiveData<SearchUiState> = _uiState

    private val _topTen = MutableLiveData<List<ShelfItem>>()
    val topTen: LiveData<List<ShelfItem>> = _topTen

    private val _genreItems = MutableLiveData<List<GenreItem>>()
    val genreItems: LiveData<List<GenreItem>> = _genreItems

    private val _recentSearches = MutableLiveData<List<String>>(emptyList())
    val recentSearches: LiveData<List<String>> = _recentSearches

    private val _events = Channel<SearchEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    // Starts the search pipeline and loads the default content
    init {
        observeRequests()
        loadTopTen()
        loadGenreCovers()
        collectRecentSearches()
    }

    // Updates the typed text; the pipeline waits for a pause in typing
    fun setQuery(text: String) { query.value = text }

    // Switches between title search and mood search
    fun setMode(mode: SearchMode) { _mode.value = mode }

    // Picks a type chip (All, Movies, Series)
    fun setType(type: TypeFilter) { _filters.value = _filters.value.copy(type = type) }

    // Toggles a decade chip; tapping the selected decade clears it
    fun toggleDecade(decade: DecadeFilter) {
        val current = _filters.value.decade
        _filters.value = _filters.value.copy(decade = if (current == decade) null else decade)
    }

    // Toggles the strict "under 2 hours" chip
    fun toggleUnderTwoHours() { _filters.value = _filters.value.copy(underTwoHours = !_filters.value.underTwoHours) }

    // Clears every filter chip
    fun clearFilters() { _filters.value = SearchFilters() }

    // Repeats the last search after a network failure
    fun retry() { attempt.value += 1 }

    // Debounces typing, then runs a title or mood search with the current chips
    private fun observeRequests() {
        viewModelScope.launch {
            combine(query, _mode, _filters, attempt) { q, m, f, a -> SearchRequest(q.trim(), m, f, a) }
                .debounce(350)
                .distinctUntilChanged()
                .collectLatest { request ->
                    if (request.query.isBlank()) {
                        _uiState.value = SearchUiState.Idle
                        return@collectLatest
                    }
                    _uiState.value = SearchUiState.Loading
                    _uiState.value = if (request.mode == SearchMode.MOOD) searchMood(request) else searchTitles(request)
                }
        }
    }

    // Searches OMDb by title, fills in runtime and rating from the cached detail lookups, then applies the chips
    private suspend fun searchTitles(request: SearchRequest): SearchUiState {
        val looksLikeMood = TitleSearch.looksLikeMood(request.query)
        return when (val result = searchMovies(request.query)) {
            is Resource.Success -> {
                val enriched = enrich(result.data)
                val filtered = TitleSearch.filter(enriched, request.filters)
                when {
                    enriched.isEmpty() -> SearchUiState.Empty(request.query, SearchMode.TITLES, EmptyReason.NO_MATCH, looksLikeMood)
                    filtered.isEmpty() -> SearchUiState.Empty(request.query, SearchMode.TITLES, EmptyReason.FILTERED_OUT, looksLikeMood)
                    else -> SearchUiState.Titles(request.query, filtered, enriched.size, looksLikeMood)
                }
            }
            is Resource.Error -> when {
                result.message.contains("not found", ignoreCase = true) ->
                    SearchUiState.Empty(request.query, SearchMode.TITLES, EmptyReason.NO_MATCH, looksLikeMood)
                result.message.contains("too many", ignoreCase = true) ->
                    SearchUiState.Empty(request.query, SearchMode.TITLES, EmptyReason.TOO_MANY, looksLikeMood)
                else -> SearchUiState.Offline(result.message)
            }
            is Resource.Loading -> SearchUiState.Loading
        }
    }

    // Looks up each result's details in parallel (served from the app's in-memory cache after the first time)
    private suspend fun enrich(items: List<SearchResult>): List<TitleResult> = kotlinx.coroutines.coroutineScope {
        items.map { item ->
            async {
                val movie = (getMovieById(item.imdbId) as? Resource.Success)?.data
                TitleResult(
                    imdbId = item.imdbId,
                    title = item.title,
                    year = item.year,
                    type = item.type,
                    poster = item.poster.ifBlank { movie?.poster.orEmpty() },
                    rating = movie?.imdbRating ?: 0f,
                    runtimeMinutes = TitleSearch.runtimeMinutes(movie?.runtime),
                    genre = movie?.genres?.firstOrNull().orEmpty()
                )
            }
        }.awaitAll()
    }

    // Ranks the curated catalog by mood, turning the chips into strict runtime/year limits
    private suspend fun searchMood(request: SearchRequest): SearchUiState =
        when (val result = discoverMovies(TitleSearch.moodQuery(request.query, request.filters))) {
            is Resource.Success ->
                if (result.data.isEmpty) SearchUiState.Empty(request.query, SearchMode.MOOD, EmptyReason.NO_MATCH, true)
                else SearchUiState.Mood(result.data)
            is Resource.Error -> SearchUiState.Offline(result.message)
            is Resource.Loading -> SearchUiState.Loading
        }

    // Reports whether a film is in the watchlist, for the long-press sheet
    suspend fun isInWatchlist(imdbId: String): Boolean = watchlistToggle.isSaved(imdbId)

    // Adds or removes a film and announces it so the screen can offer Undo
    fun toggleWatchlist(imdbId: String, title: String) {
        viewModelScope.launch {
            val change = watchlistToggle(imdbId, title)
            _events.send(change?.let { SearchEvent.WatchlistChanged(it) } ?: SearchEvent.Message("Couldn't save $title. Check your connection."))
        }
    }

    // Reverses a watchlist change from Undo
    fun undoWatchlist(change: WatchlistChange) {
        viewModelScope.launch { watchlistToggle.undo(change) }
    }

    // Builds the full Top 10 from the bundled catalog (works offline)
    private fun loadTopTen() {
        viewModelScope.launch {
            (discovery.catalog() as? Resource.Success)?.let { _topTen.value = HomeShelves.topRated(it.data.movies) }
        }
    }

    // Fetches each genre's curated cover by ID; served from the in-memory cache after the first fetch
    private fun loadGenreCovers() {
        viewModelScope.launch {
            val movies = getTrending(Editorial.GENRE_COVER_IDS)
            _genreItems.value = Editorial.GENRE_SEARCHES.entries.mapIndexed { index, (label, keyword) ->
                GenreItem(label = label, keyword = keyword, coverUrl = movies.getOrNull(index)?.poster ?: "")
            }
        }
    }

    // Streams recent searches for the chips
    private fun collectRecentSearches() {
        viewModelScope.launch { recentStore.recent.collect { _recentSearches.value = it } }
    }

    // Remembers a completed search for the Recent chips
    fun saveRecentSearch(text: String) {
        viewModelScope.launch { recentStore.save(text) }
    }

    // Clears all recent searches
    fun clearRecentSearches() {
        viewModelScope.launch { recentStore.clear() }
    }
}
