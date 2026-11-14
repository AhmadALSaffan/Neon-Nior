package com.neonnoir.library

import com.neonnoir.domain.library.Library
import com.neonnoir.domain.library.LibraryItem
import com.neonnoir.domain.library.WatchlistSort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LibraryTest {

    private fun item(title: String, rating: Float, minutes: Int?, addedAt: Long) =
        LibraryItem(title.lowercase(), title, "2010", "", "Drama", rating, minutes, addedAt)

    private val items = listOf(
        item("The Thing", 8.2f, 109, 3),
        item("Prisoners", 8.2f, 153, 1),
        item("Arrival", 7.9f, null, 2),
        item("Wind River", 7.7f, 107, 4)
    )

    // Sorts by when added, rating, length (unknown last) and title (ignoring "The")
    @Test
    fun sortsEveryWay() {
        assertEquals(listOf("Wind River", "The Thing", "Arrival", "Prisoners"), Library.sort(items, WatchlistSort.RECENT).map { it.title })
        assertEquals(listOf("Prisoners", "The Thing", "Arrival", "Wind River"), Library.sort(items, WatchlistSort.RATING).map { it.title })
        assertEquals(listOf("Wind River", "The Thing", "Prisoners", "Arrival"), Library.sort(items, WatchlistSort.SHORTEST).map { it.title })
        assertEquals(listOf("Arrival", "Prisoners", "The Thing", "Wind River"), Library.sort(items, WatchlistSort.TITLE).map { it.title })
    }

    // Adds up only known runtimes and averages only real ratings
    @Test
    fun statsCountWhatIsKnown() {
        val s = Library.stats(items)
        assertEquals(4, s.count)
        assertEquals(109 + 153 + 107, s.totalMinutes)
        assertEquals(1, s.unknownRuntimes)
        assertEquals(8.0f, s.averageRating!!, 0.01f)
        assertNull(Library.stats(emptyList()).averageRating)
        assertEquals("6h 9m", Library.formatTotal(369))
        assertEquals("48m", Library.formatTotal(48))
        assertEquals("2h", Library.formatTotal(120))
    }

    // Prefers films strictly under two hours for tonight's pick
    @Test
    fun tonightPrefersShortFilms() {
        repeat(30) { seed ->
            val pick = Library.pickForTonight(items, Random(seed))!!
            assertTrue(pick.title, pick.runtimeMinutes != null && pick.runtimeMinutes!! < 120)
        }
        assertEquals("Prisoners", Library.pickForTonight(listOf(items[1]))!!.title)
        assertNull(Library.pickForTonight(emptyList()))
    }

    // Describes viewing time in plain words
    @Test
    fun viewedLabels() {
        val day = 24L * 60 * 60 * 1000
        val now = 100 * day + 5000
        assertEquals("Viewed today", Library.viewedLabel(now - 1000, now) { "x" })
        assertEquals("Viewed yesterday", Library.viewedLabel(now - day, now) { "x" })
        assertEquals("Viewed 3 days ago", Library.viewedLabel(now - 3 * day, now) { "x" })
        assertEquals("Viewed Jan 1", Library.viewedLabel(now - 30 * day, now) { "Jan 1" })
    }
}
