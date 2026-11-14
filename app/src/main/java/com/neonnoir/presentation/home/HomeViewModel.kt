package com.neonnoir.presentation.home

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.neonnoir.Data.discovery.DiscoveryRepository
import com.neonnoir.Data.repository.MovieRepository
import com.neonnoir.constants.Editorial
import com.neonnoir.domain.discovery.CatalogMovie
import com.neonnoir.domain.discovery.DiscoveryResult
import com.neonnoir.domain.home.HomeShelves
import com.neonnoir.domain.home.HomeShelves.toShelfItem
import com.neonnoir.domain.home.MoodPreset
import com.neonnoir.domain.home.ShelfItem
import com.neonnoir.domain.model.Movie
import com.neonnoir.domain.usecase.GetMovieByIdUseCase
import com.neonnoir.domain.usecase.GetTrendingUseCase
import com.neonnoir.domain.usecase.ToggleWatchlistUseCase
import com.neonnoir.domain.usecase.WatchlistChange
import com.neonnoir.presentation.common.adapters.GenreItem
import com.neonnoir.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MoodShelf(
    val mood: MoodPreset,
    val items: List<ShelfItem>,
    val strong: List<CatalogMovie>,
    val all: List<CatalogMovie>
)

sealed interface HomeEvent {
    data class OpenDetail(val imdbId: String) : HomeEvent
    data class WatchlistChanged(val change: WatchlistChange) : HomeEvent
    data class Message(val text: String) : HomeEvent
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val getMovieByIdUseCase: GetMovieByIdUseCase,
    private val getTrendingUseCase: GetTrendingUseCase,
    private val movies: MovieRepository,
    private val discovery: DiscoveryRepository,
    private val watchlistToggle: ToggleWatchlistUseCase,
    @ApplicationContext context: Context
) : ViewModel() {

    private val prefs = context.getSharedPreferences("home_prefs", Context.MODE_PRIVATE)

    private val _featured = MutableLiveData<Resource<List<Movie>>>()
    val featured: LiveData<Resource<List<Movie>>> = _featured

    private val _genreItems = MutableLiveData<List<GenreItem>>()
    val genreItems: LiveData<List<GenreItem>> = _genreItems

    private val _selectedMood = MutableLiveData(HomeShelves.mood(prefs.getString(KEY_MOOD, null)))
    val selectedMood: LiveData<MoodPreset> = _selectedMood

    private val _moodShelf = MutableLiveData<Resource<MoodShelf>>()
    val moodShelf: LiveData<Resource<MoodShelf>> = _moodShelf

    private val _shortShelf = MutableLiveData<List<ShelfItem>>()
    val shortShelf: LiveData<List<ShelfItem>> = _shortShelf

    private val _topShelf = MutableLiveData<List<ShelfItem>>()
    val topShelf: LiveData<List<ShelfItem>> = _topShelf

    val watchlist: LiveData<List<ShelfItem>> = movies.getWatchlist().map { list ->
        list.map { ShelfItem(it.imdbId, it.title, it.poster, listOf(it.year, it.genre.substringBefore(",")).filter(String::isNotBlank).joinToString(" • "), it.rating) }
    }.asLiveData()

    val history: LiveData<List<ShelfItem>> = movies.getHistory().map { list ->
        list.take(10).map { ShelfItem(it.imdbId, it.title, it.poster, "Viewed recently", 0f) }
    }.asLiveData()

    private val _events = Channel<HomeEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var moodJob: Job? = null

    // Loads the billboard from OMDb and every catalog shelf on first creation
    init {
        loadFeatured()
        loadCatalogShelves()
    }

    // Reloads the network billboard and the catalog shelves (pull to refresh, Try again)
    fun refresh() {
        loadFeatured()
        loadCatalogShelves()
    }

    // Selects a mood chip, remembers it, and re-ranks its shelf on the device
    fun selectMood(mood: MoodPreset) {
        if (_selectedMood.value?.id == mood.id && _moodShelf.value is Resource.Success) return
        _selectedMood.value = mood
        prefs.edit().putString(KEY_MOOD, mood.id).apply()
        loadMoodShelf(mood)
    }

    // Opens a random strong match for the selected mood
    fun surpriseMe() {
        val shelf = (_moodShelf.value as? Resource.Success)?.data ?: return
        val pick = HomeShelves.surprise(shelf.strong, shelf.all) ?: return
        viewModelScope.launch { _events.send(HomeEvent.OpenDetail(pick.imdbId)) }
    }

    // Reports whether a film is already in the watchlist, for the quick-actions sheet
    suspend fun isInWatchlist(imdbId: String): Boolean = watchlistToggle.isSaved(imdbId)

    // Adds or removes a film from the watchlist and announces it so the screen can offer Undo
    fun toggleWatchlist(item: ShelfItem) {
        viewModelScope.launch {
            val change = watchlistToggle(item.imdbId, item.title)
            _events.send(change?.let { HomeEvent.WatchlistChanged(it) } ?: HomeEvent.Message("Couldn't save ${item.title}. Check your connection."))
        }
    }

    // Reverses the last watchlist change from the Undo action
    fun undoWatchlist(change: WatchlistChange) {
        viewModelScope.launch { watchlistToggle.undo(change) }
    }

    // Fetches the featured film and trending row for the billboard and genre covers
    private fun loadFeatured() {
        viewModelScope.launch {
            _featured.value = Resource.Loading
            val heroDeferred = async { getMovieByIdUseCase(Editorial.FEATURED_HERO_ID) }
            val trendingDeferred = async { getTrendingUseCase(Editorial.TRENDING_IDS) }
            val coversDeferred = async { getTrendingUseCase(Editorial.GENRE_COVER_IDS) }
            val hero = heroDeferred.await()
            val trending = trendingDeferred.await()
            val heroMovie = (hero as? Resource.Success)?.data
            val featured = buildList {
                heroMovie?.let { add(it) }
                addAll(trending.filter { it.imdbId != heroMovie?.imdbId })
            }.take(6)
            _featured.value = if (featured.isEmpty()) {
                Resource.Error((hero as? Resource.Error)?.message ?: "No connection")
            } else {
                Resource.Success(featured)
            }
            buildGenreItems(coversDeferred.await())
        }
    }

    // Builds the Top 10, "under 2 hours" and mood shelves from the bundled catalog (works offline)
    private fun loadCatalogShelves() {
        viewModelScope.launch {
            when (val result = discovery.catalog()) {
                is Resource.Success -> {
                    _topShelf.value = HomeShelves.topRated(result.data.movies)
                    _shortShelf.value = HomeShelves.underTwoHours(result.data.movies)
                }
                is Resource.Error -> _events.send(HomeEvent.Message(result.message))
                is Resource.Loading -> Unit
            }
            _selectedMood.value?.let { loadMoodShelf(it) }
        }
    }

    // Ranks the catalog for a mood and keeps strong matches for Surprise me
    private fun loadMoodShelf(mood: MoodPreset) {
        moodJob?.cancel()
        moodJob = viewModelScope.launch {
            _moodShelf.value = Resource.Loading
            _moodShelf.value = when (val result = discovery.discover(mood.query)) {
                is Resource.Success -> Resource.Success(result.data.toShelf(mood))
                is Resource.Error -> Resource.Error(result.message)
                is Resource.Loading -> Resource.Loading
            }
        }
    }

    // Converts a discovery result into shelf cards plus the strong/all lists for Surprise me
    private fun DiscoveryResult.toShelf(mood: MoodPreset): MoodShelf = MoodShelf(
        mood = mood,
        items = results.map { it.movie.toShelfItem() },
        strong = results.filter { it.score.isStrong }.map { it.movie },
        all = results.map { it.movie }
    )

    // Builds genre tiles from the curated cover film for each genre (same order as GENRE_SEARCHES)
    private fun buildGenreItems(covers: List<Movie>) {
        _genreItems.value = Editorial.GENRE_SEARCHES.entries.mapIndexed { index, (label, keyword) ->
            GenreItem(label = label, keyword = keyword, coverUrl = covers.getOrNull(index)?.poster ?: "")
        }
    }

    private companion object {
        const val KEY_MOOD = "selected_mood"
    }
}
