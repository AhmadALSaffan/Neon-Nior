package com.neonnoir.domain.discovery

data class CatalogMovie(
    val imdbId: String,
    val title: String,
    val year: String,
    val runtimeMinutes: Int?,
    val genres: List<String>,
    val plot: String,
    val poster: String,
    val imdbRating: String,
    val moodTags: List<String>
) {
    val releaseYear: Int? get() = Regex("\\d{4}").find(year)?.value?.toIntOrNull()
}

data class DiscoveryCatalog(
    val snapshotDate: String,
    val source: String,
    val movies: List<CatalogMovie>
)

enum class QueryLanguage { ARABIC, ENGLISH }

object RuntimeFormat {

    // Formats minutes as "1h 47m" or "48m", matching the detail screen's runtime style
    fun short(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }

    // Formats a whole number with Arabic-Indic digits for Arabic explanations
    fun arabicDigits(value: Int): String =
        value.toString().map { if (it.isDigit()) '٠' + (it - '0') else it }.joinToString("")
}
