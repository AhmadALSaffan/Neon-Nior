package com.neonnoir.home

import com.neonnoir.discovery.TestCatalog
import com.neonnoir.domain.discovery.DiscoveryEngine
import com.neonnoir.domain.home.HomeShelves
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class HomeShelvesTest {

    private val movies = TestCatalog.catalog.movies
    private val engine = DiscoveryEngine(TestCatalog.catalog)

    // Ranks ten films by rating, numbered 1 to 10
    @Test
    fun topTenIsSortedAndNumbered() {
        val top = HomeShelves.topRated(movies)
        assertEquals(10, top.size)
        assertEquals((1..10).toList(), top.map { it.rank })
        assertTrue(top.zipWithNext().all { (a, b) -> a.rating >= b.rating })
    }

    // Keeps only films strictly under 120 minutes, so exactly-two-hour films are out
    @Test
    fun underTwoHoursIsStrict() {
        val shelf = HomeShelves.underTwoHours(movies, count = 100)
        val byId = movies.associateBy { it.imdbId }
        assertTrue(shelf.isNotEmpty())
        assertTrue(shelf.all { byId.getValue(it.imdbId).runtimeMinutes!! < 120 })
        assertTrue(shelf.none { it.title == "Collateral" || it.title == "Mad Max: Fury Road" })
    }

    // Every mood chip returns a real shelf from the engine, with at least three films
    @Test
    fun everyMoodPresetFindsFilms() {
        for (mood in HomeShelves.MOODS) {
            val result = engine.discover(mood.query)
            assertTrue("${mood.label} found ${result.results.size}", result.results.size >= 3)
        }
    }

    // Surprise me picks among strong matches when there are any
    @Test
    fun surprisePrefersStrongMatches() {
        val result = engine.discover(HomeShelves.mood("wintry").query)
        val strong = result.results.filter { it.score.isStrong }.map { it.movie }
        repeat(20) { seed ->
            val pick = HomeShelves.surprise(strong, result.results.map { it.movie }, Random(seed))
            assertTrue(pick in strong)
        }
    }
}
