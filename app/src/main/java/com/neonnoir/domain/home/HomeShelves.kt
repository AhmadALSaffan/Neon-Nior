package com.neonnoir.domain.home

import com.neonnoir.domain.discovery.CatalogMovie
import com.neonnoir.domain.discovery.RuntimeFormat
import com.neonnoir.domain.model.Movie
import kotlin.random.Random

data class MoodPreset(val id: String, val label: String, val query: String)

data class ShelfItem(
    val imdbId: String,
    val title: String,
    val poster: String,
    val meta: String,
    val rating: Float,
    val rank: Int? = null
)

object HomeShelves {

    const val UNDER_TWO_HOURS_QUERY = "under 2 hours"
    private const val LIMIT_MINUTES = 120

    val MOODS = listOf(
        MoodPreset("wintry", "Wintry mystery", "a wintry mystery"),
        MoodPreset("neon", "Neon night", "neon night-city thriller"),
        MoodPreset("bittersweet", "Bittersweet love", "melancholic love story"),
        MoodPreset("mind", "Mind-bending", "mind-bending mystery"),
        MoodPreset("slowburn", "Slow-burn crime", "slow-burn crime investigation"),
        MoodPreset("dark", "Dark comedy", "dark comedy crime"),
        MoodPreset("dread", "Creeping dread", "creepy isolated horror"),
        MoodPreset("epic", "Epic adventure", "epic fantasy adventure")
    )

    // Finds a mood preset by id, falling back to the first one
    fun mood(id: String?): MoodPreset = MOODS.firstOrNull { it.id == id } ?: MOODS.first()

    // Ranks the catalog by IMDb rating for the numbered Top 10 row
    fun topRated(movies: List<CatalogMovie>, count: Int = 10): List<ShelfItem> =
        movies.sortedWith(compareByDescending<CatalogMovie> { it.rating() }.thenBy { it.title })
            .take(count)
            .mapIndexed { i, m -> m.toShelfItem(rank = i + 1) }

    // Lists catalog films strictly under 120 minutes, best rated first; unknown runtimes are left out
    fun underTwoHours(movies: List<CatalogMovie>, count: Int = 10): List<ShelfItem> =
        movies.filter { (it.runtimeMinutes ?: Int.MAX_VALUE) < LIMIT_MINUTES }
            .sortedWith(compareByDescending<CatalogMovie> { it.rating() }.thenBy { it.title })
            .take(count)
            .map { it.toShelfItem() }

    // Picks one film at random from a mood's strong matches, or from all matches when none are strong
    fun surprise(strong: List<CatalogMovie>, all: List<CatalogMovie>, random: Random = Random.Default): CatalogMovie? =
        strong.ifEmpty { all }.randomOrNull(random)

    // Maps a catalog record to a shelf card: runtime and first genre as meta
    fun CatalogMovie.toShelfItem(rank: Int? = null): ShelfItem {
        val meta = listOfNotNull(
            runtimeMinutes?.let { RuntimeFormat.short(it) },
            genres.firstOrNull(),
            releaseYear?.toString()
        ).joinToString(" • ")
        return ShelfItem(imdbId, title, poster, meta, rating(), rank)
    }

    // Builds the domain Movie the watchlist stores, from a catalog record
    fun CatalogMovie.toMovie(): Movie = Movie(
        imdbId = imdbId,
        title = title,
        year = year,
        rated = "",
        runtime = runtimeMinutes?.let { RuntimeFormat.short(it) } ?: "",
        genres = genres,
        director = "",
        actors = emptyList(),
        plot = plot,
        poster = poster,
        imdbRating = rating(),
        type = "movie"
    )

    // Parses the snapshot's IMDb rating, treating missing values as 0
    private fun CatalogMovie.rating(): Float = imdbRating.toFloatOrNull() ?: 0f
}
