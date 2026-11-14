package com.neonnoir.domain.library

import kotlin.random.Random

enum class WatchlistSort(val label: String) {
    RECENT("Recently added"),
    RATING("Highest rated"),
    SHORTEST("Shortest first"),
    TITLE("A–Z")
}

data class LibraryItem(
    val imdbId: String,
    val title: String,
    val year: String,
    val poster: String,
    val genre: String,
    val rating: Float,
    val runtimeMinutes: Int?,
    val addedAt: Long
)

data class WatchlistStats(
    val count: Int,
    val totalMinutes: Int,
    val unknownRuntimes: Int,
    val averageRating: Float?
)

object Library {

    private const val TONIGHT_LIMIT_MINUTES = 120

    // Orders the watchlist; unknown runtimes go last when sorting by length
    fun sort(items: List<LibraryItem>, sort: WatchlistSort): List<LibraryItem> = when (sort) {
        WatchlistSort.RECENT -> items.sortedByDescending { it.addedAt }
        WatchlistSort.RATING -> items.sortedWith(compareByDescending<LibraryItem> { it.rating }.thenBy { it.title.lowercase() })
        WatchlistSort.SHORTEST -> items.sortedWith(compareBy<LibraryItem> { it.runtimeMinutes ?: Int.MAX_VALUE }.thenBy { it.title.lowercase() })
        WatchlistSort.TITLE -> items.sortedBy { it.title.lowercase().removePrefix("the ") }
    }

    // Counts films, adds up known runtimes and averages the ratings that exist
    fun stats(items: List<LibraryItem>): WatchlistStats {
        val known = items.mapNotNull { it.runtimeMinutes }
        val rated = items.map { it.rating }.filter { it > 0f }
        return WatchlistStats(
            count = items.size,
            totalMinutes = known.sum(),
            unknownRuntimes = items.size - known.size,
            averageRating = rated.takeIf { it.isNotEmpty() }?.average()?.toFloat()
        )
    }

    // Picks one film for tonight, preferring ones strictly under two hours when there are any
    fun pickForTonight(items: List<LibraryItem>, random: Random = Random.Default): LibraryItem? {
        val short = items.filter { (it.runtimeMinutes ?: Int.MAX_VALUE) < TONIGHT_LIMIT_MINUTES }
        return short.ifEmpty { items }.randomOrNull(random)
    }

    // Formats a total runtime as "21h 30m", or "48m" under an hour
    fun formatTotal(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0 -> "${m}m"
            m == 0 -> "${h}h"
            else -> "${h}h ${m}m"
        }
    }

    // Describes when a film was viewed: "Today", "Yesterday", "3 days ago", or a date
    fun viewedLabel(viewedAt: Long, now: Long, dateText: (Long) -> String): String {
        val days = ((startOfDay(now) - startOfDay(viewedAt)) / DAY_MS).toInt()
        return when {
            days <= 0 -> "Viewed today"
            days == 1 -> "Viewed yesterday"
            days < 7 -> "Viewed $days days ago"
            else -> "Viewed ${dateText(viewedAt)}"
        }
    }

    // Rounds a timestamp down to the start of its UTC day for day differences
    private fun startOfDay(t: Long): Long = t - Math.floorMod(t, DAY_MS)

    private const val DAY_MS = 24L * 60 * 60 * 1000
}
