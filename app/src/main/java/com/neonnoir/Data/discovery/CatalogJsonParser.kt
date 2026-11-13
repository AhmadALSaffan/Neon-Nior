package com.neonnoir.Data.discovery

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.neonnoir.domain.discovery.CatalogMovie
import com.neonnoir.domain.discovery.DiscoveryCatalog
import java.io.Reader

data class CatalogSnapshotDto(
    @SerializedName("snapshotDate") val snapshotDate: String?,
    @SerializedName("source")       val source: String?,
    @SerializedName("movies")       val movies: List<CatalogMovieDto>?
)

data class CatalogMovieDto(
    @SerializedName("imdbId")         val imdbId: String?,
    @SerializedName("title")          val title: String?,
    @SerializedName("year")           val year: String?,
    @SerializedName("runtimeMinutes") val runtimeMinutes: Int?,
    @SerializedName("genres")         val genres: List<String>?,
    @SerializedName("plot")           val plot: String?,
    @SerializedName("poster")         val poster: String?,
    @SerializedName("imdbRating")     val imdbRating: String?,
    @SerializedName("moodTags")       val moodTags: List<String>?
)

object CatalogJsonParser {

    // Parses the bundled snapshot, dropping records without an IMDb ID or title
    fun parse(reader: Reader): DiscoveryCatalog {
        val dto = Gson().fromJson(reader, CatalogSnapshotDto::class.java)
            ?: throw IllegalStateException("Discovery catalog is empty")
        val movies = dto.movies.orEmpty().mapNotNull { it.toDomain() }
        if (movies.isEmpty()) throw IllegalStateException("Discovery catalog has no movies")
        return DiscoveryCatalog(dto.snapshotDate.orEmpty(), dto.source.orEmpty(), movies)
    }

    // Maps one snapshot record to the domain model, or null when it cannot be shown
    private fun CatalogMovieDto.toDomain(): CatalogMovie? {
        val id = imdbId?.takeIf { it.isNotBlank() } ?: return null
        val name = title?.takeIf { it.isNotBlank() } ?: return null
        return CatalogMovie(
            imdbId = id,
            title = name,
            year = year.orEmpty(),
            runtimeMinutes = runtimeMinutes?.takeIf { it > 0 },
            genres = genres.orEmpty(),
            plot = plot.orEmpty(),
            poster = poster.orEmpty(),
            imdbRating = imdbRating.orEmpty(),
            moodTags = moodTags.orEmpty()
        )
    }
}
