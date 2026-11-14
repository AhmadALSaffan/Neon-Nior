package com.neonnoir.search

import com.neonnoir.domain.search.DecadeFilter
import com.neonnoir.domain.search.SearchFilters
import com.neonnoir.domain.search.TitleResult
import com.neonnoir.domain.search.TitleSearch
import com.neonnoir.domain.search.TypeFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleSearchTest {

    private fun r(title: String, year: String, type: String, minutes: Int?) =
        TitleResult(title.lowercase(), title, year, type, "", 7f, minutes, "Drama")

    private val results = listOf(
        r("Inception", "2010", "movie", 148),
        r("Sherlock", "2010–2017", "series", 88),
        r("Fargo", "1996", "movie", 98),
        r("Collateral", "2004", "movie", 120),
        r("Unknown Runtime", "2015", "movie", null)
    )

    // Filters by type, decade (using a series' first year) and strict runtime
    @Test
    fun chipsFilterResults() {
        assertEquals(listOf("Sherlock"), TitleSearch.filter(results, SearchFilters(type = TypeFilter.SERIES)).map { it.title })
        assertEquals(listOf("Inception", "Sherlock", "Unknown Runtime"),
            TitleSearch.filter(results, SearchFilters(decade = DecadeFilter.D2010S)).map { it.title })
        assertEquals(listOf("Sherlock", "Fargo"), TitleSearch.filter(results, SearchFilters(underTwoHours = true)).map { it.title })
        assertEquals(listOf("Fargo"), TitleSearch.filter(results,
            SearchFilters(type = TypeFilter.MOVIE, decade = DecadeFilter.D1990S, underTwoHours = true)).map { it.title })
    }

    // Turns chips into strict limits the mood engine understands
    @Test
    fun moodQueryAddsLimits() {
        assertEquals("wintry mystery under 2 hours from the 2010s",
            TitleSearch.moodQuery("wintry mystery", SearchFilters(decade = DecadeFilter.D2010S, underTwoHours = true)))
        assertEquals("noir before 1990", TitleSearch.moodQuery(" noir ", SearchFilters(decade = DecadeFilter.OLDER)))
    }

    // Tells moods apart from titles
    @Test
    fun recognisesMoods() {
        assertTrue(TitleSearch.looksLikeMood("wintry mystery under 2h"))
        assertTrue(TitleSearch.looksLikeMood("بدي فيلم غموض بأجواء شتوية"))
        assertTrue(TitleSearch.looksLikeMood("something scary"))
        assertFalse(TitleSearch.looksLikeMood("inception"))
        assertFalse(TitleSearch.looksLikeMood("the godfather"))
        assertFalse(TitleSearch.looksLikeMood(""))
    }

    // Reads runtimes in the app's and OMDb's formats
    @Test
    fun parsesRuntimes() {
        assertEquals(142, TitleSearch.runtimeMinutes("2h 22m"))
        assertEquals(48, TitleSearch.runtimeMinutes("48m"))
        assertEquals(120, TitleSearch.runtimeMinutes("2h 0m"))
        assertEquals(98, TitleSearch.runtimeMinutes("98 min"))
        assertEquals(null, TitleSearch.runtimeMinutes("N/A"))
    }

    // Finds every case-insensitive match for highlighting
    @Test
    fun findsMatchRanges() {
        assertEquals(listOf(4 until 9), TitleSearch.matchRanges("The Thing", "thing"))
        assertEquals(2, TitleSearch.matchRanges("Alien vs. Alien", "alien").size)
        assertTrue(TitleSearch.matchRanges("Fargo", "f").isEmpty())
    }
}
