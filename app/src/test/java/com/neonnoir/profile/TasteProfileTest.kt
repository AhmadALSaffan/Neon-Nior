package com.neonnoir.profile

import com.neonnoir.discovery.TestCatalog
import com.neonnoir.domain.profile.Taste
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TasteProfileTest {

    private val catalog = TestCatalog.catalog.movies.associateBy { it.imdbId }

    // Saved snowbound films make "Wintry" the top mood, with bars relative to the strongest
    @Test
    fun savedFilmsShapeTheMoods() {
        val saved = listOf("tt5362988", "tt0084787", "tt0116282", "tt0100157")
        val taste = Taste.build(saved, emptyList(), catalog)
        assertEquals("winter", taste.moods.first().conceptId)
        assertEquals(1f, taste.moods.first().fraction, 0.001f)
        assertTrue(taste.moods.all { it.fraction in 0f..1f })
        assertTrue(taste.moods.none { it.conceptId == "crime" || it.conceptId == "drama" })
        assertEquals(4, taste.basedOn)
    }

    // Saved films count double compared with viewed ones
    @Test
    fun savedOutweighsViewed() {
        val taste = Taste.build(savedIds = listOf("tt0338013"), viewedIds = listOf("tt0084787"), catalog = catalog, topMoods = 20)
        val romance = taste.moods.first { it.conceptId == "romance" }
        val horror = taste.moods.first { it.conceptId == "horror" }
        assertTrue(romance.score > horror.score)
    }

    // Films outside the catalog still count toward genres from what the watchlist stored
    @Test
    fun usesStoredGenresForOtherFilms() {
        val taste = Taste.build(listOf("tt9999999"), emptyList(), catalog, knownGenres = mapOf("tt9999999" to "Animation, Family"))
        assertEquals(listOf("Animation", "Family"), taste.genres)
        assertTrue(taste.moods.isEmpty())
    }

    // An empty library gives an empty profile
    @Test
    fun emptyLibrary() {
        assertTrue(Taste.build(emptyList(), emptyList(), catalog).isEmpty)
    }
}
