package com.neonnoir.domain.search

import com.neonnoir.domain.discovery.QueryParser

enum class SearchMode { TITLES, MOOD }

enum class TypeFilter(val label: String) { ALL("All"), MOVIE("Movies"), SERIES("Series") }

enum class DecadeFilter(val label: String, val from: Int?, val to: Int?, val moodPhrase: String) {
    D2020S("2020s", 2020, 2029, "from the 2020s"),
    D2010S("2010s", 2010, 2019, "from the 2010s"),
    D2000S("2000s", 2000, 2009, "from the 2000s"),
    D1990S("90s", 1990, 1999, "from the 1990s"),
    OLDER("Older", null, 1989, "before 1990")
}

data class SearchFilters(
    val type: TypeFilter = TypeFilter.ALL,
    val decade: DecadeFilter? = null,
    val underTwoHours: Boolean = false
) {
    val isActive: Boolean get() = type != TypeFilter.ALL || decade != null || underTwoHours
}

data class TitleResult(
    val imdbId: String,
    val title: String,
    val year: String,
    val type: String,
    val poster: String,
    val rating: Float,
    val runtimeMinutes: Int?,
    val genre: String
) {
    val firstYear: Int? get() = Regex("\\d{4}").find(year)?.value?.toIntOrNull()
}

object TitleSearch {

    private const val LIMIT_MINUTES = 120

    // Applies the visible filter chips to title results; "under 2h" drops titles whose runtime is unknown
    fun filter(results: List<TitleResult>, filters: SearchFilters): List<TitleResult> = results.filter { r ->
        val typeOk = when (filters.type) {
            TypeFilter.ALL -> true
            TypeFilter.MOVIE -> r.type.equals("movie", ignoreCase = true)
            TypeFilter.SERIES -> r.type.equals("series", ignoreCase = true)
        }
        val decadeOk = filters.decade?.let { d ->
            val y = r.firstYear ?: return@let false
            (d.from == null || y >= d.from) && (d.to == null || y <= d.to)
        } ?: true
        val runtimeOk = !filters.underTwoHours || (r.runtimeMinutes ?: Int.MAX_VALUE) < LIMIT_MINUTES
        typeOk && decadeOk && runtimeOk
    }

    // Turns the filter chips into words the mood engine reads as strict limits
    fun moodQuery(text: String, filters: SearchFilters): String = buildList {
        add(text.trim())
        if (filters.underTwoHours) add("under 2 hours")
        filters.decade?.let { add(it.moodPhrase) }
    }.filter { it.isNotBlank() }.joinToString(" ")

    // True when the text reads like a mood or a limit rather than a title, e.g. "wintry mystery under 2h"
    fun looksLikeMood(text: String): Boolean {
        if (text.isBlank()) return false
        val parsed = QueryParser.parse(text)
        return parsed.hasConstraints || parsed.conceptIds.size >= 2 ||
            (parsed.conceptIds.size == 1 && parsed.unmatchedTerms.isEmpty())
    }

    // Reads "2h 22m", "48m" or "142 min" back into minutes; null when unknown
    fun runtimeMinutes(text: String?): Int? {
        if (text.isNullOrBlank()) return null
        Regex("^(\\d+)\\s*min$").find(text.trim())?.let { return it.groupValues[1].toInt() }
        val h = Regex("(\\d+)h").find(text)?.groupValues?.get(1)?.toInt() ?: 0
        val m = Regex("(\\d+)m(?!in)").find(text)?.groupValues?.get(1)?.toInt() ?: 0
        return (h * 60 + m).takeIf { it > 0 }
    }

    // Finds where the typed text appears in a title, ignoring case, so it can be highlighted
    fun matchRanges(title: String, query: String): List<IntRange> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        val out = mutableListOf<IntRange>()
        var from = 0
        while (true) {
            val i = title.indexOf(q, from, ignoreCase = true)
            if (i < 0) break
            out += i until i + q.length
            from = i + q.length
        }
        return out
    }
}
