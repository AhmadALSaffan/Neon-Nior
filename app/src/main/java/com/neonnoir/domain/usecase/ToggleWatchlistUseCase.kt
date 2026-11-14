package com.neonnoir.domain.usecase

import com.neonnoir.Data.discovery.DiscoveryRepository
import com.neonnoir.Data.repository.MovieRepository
import com.neonnoir.domain.home.HomeShelves.toMovie
import com.neonnoir.domain.model.Movie
import com.neonnoir.util.Resource
import javax.inject.Inject

data class WatchlistChange(val imdbId: String, val title: String, val added: Boolean)

class ToggleWatchlistUseCase @Inject constructor(
    private val movies: MovieRepository,
    private val discovery: DiscoveryRepository,
    private val getMovieById: GetMovieByIdUseCase
) {

    // Reports whether a film is in the watchlist
    suspend fun isSaved(imdbId: String): Boolean = movies.isInWatchlist(imdbId)

    // Adds or removes a film; returns what changed, or null when the film couldn't be loaded to save it
    suspend operator fun invoke(imdbId: String, title: String): WatchlistChange? {
        if (movies.isInWatchlist(imdbId)) {
            movies.removeFromWatchlist(imdbId)
            return WatchlistChange(imdbId, title, added = false)
        }
        val movie = movieFor(imdbId) ?: return null
        movies.addToWatchlist(movie)
        return WatchlistChange(imdbId, title, added = true)
    }

    // Reverses a change from the Undo action
    suspend fun undo(change: WatchlistChange) {
        if (change.added) movies.removeFromWatchlist(change.imdbId)
        else movieFor(change.imdbId)?.let { movies.addToWatchlist(it) }
    }

    // Builds the Movie the watchlist stores: from the bundled catalog when possible, else OMDb's cache
    private suspend fun movieFor(imdbId: String): Movie? {
        val fromCatalog = (discovery.catalog() as? Resource.Success)?.data?.movies?.firstOrNull { it.imdbId == imdbId }
        return fromCatalog?.toMovie() ?: (getMovieById(imdbId) as? Resource.Success)?.data
    }
}
