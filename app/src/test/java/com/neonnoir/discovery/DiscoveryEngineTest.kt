package com.neonnoir.discovery

import com.neonnoir.constants.Editorial
import com.neonnoir.domain.discovery.CatalogMovie
import com.neonnoir.domain.discovery.ConceptLexicon
import com.neonnoir.domain.discovery.DiscoveryCatalog
import com.neonnoir.domain.discovery.DiscoveryDemo
import com.neonnoir.domain.discovery.DiscoveryEngine
import com.neonnoir.domain.discovery.ExclusionReason
import com.neonnoir.domain.discovery.ExplanationCheck
import com.neonnoir.domain.discovery.HardFilters
import com.neonnoir.domain.discovery.KeywordRanker
import com.neonnoir.domain.discovery.QueryParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoveryEngineTest {

    private val catalog = TestCatalog.catalog
    private val engine = DiscoveryEngine(catalog)

    // Keeps the snapshot in sync with Editorial.kt and the concept lexicon
    @Test
    fun catalogMatchesEditorialAndLexicon() {
        assertEquals(Editorial.CATALOG_IDS.toSet(), catalog.movies.map { it.imdbId }.toSet())
        assertEquals(catalog.movies.size, catalog.movies.map { it.imdbId }.distinct().size)
        for (m in catalog.movies) {
            assertTrue(m.imdbId, m.moodTags.isNotEmpty())
            m.moodTags.forEach { assertTrue("${m.imdbId} tag $it", it in ConceptLexicon.byId) }
            assertTrue(m.imdbId, m.poster.startsWith("https://"))
        }
    }

    // Returns only titles strictly under 120 minutes and leaves out longer strong matches with a reason
    @Test
    fun userStoryAppliesStrictRuntime() {
        val result = engine.discover(DiscoveryDemo.USER_STORY)
        assertTrue(result.results.isNotEmpty())
        result.results.forEach { assertTrue(it.movie.title, it.movie.runtimeMinutes!! < 120) }
        val top = result.results.take(4).map { it.movie.title }.toSet()
        assertEquals(setOf("Wind River", "The Thing", "Murder on the Orient Express", "Fargo"), top)
        assertTrue(result.results.take(4).all { it.score.isStrong })
        val excluded = result.excluded.associate { it.movie.title to it.reason }
        assertEquals(ExclusionReason.RUNTIME_OVER_LIMIT, excluded["The Hateful Eight"])
        assertTrue(result.excluded.all { it.score.isStrong })
    }

    // Excludes a title that runs exactly 120 minutes from "under 2 hours"
    @Test
    fun exactlyTwoHoursIsExcluded() {
        val result = engine.discover(DiscoveryDemo.NIGHT_CITY)
        val titles = result.results.map { it.movie.title }
        assertFalse(titles.contains("Collateral"))
        assertTrue(result.excluded.any { it.movie.title == "Collateral" && it.reason == ExclusionReason.RUNTIME_OVER_LIMIT })
        assertEquals("Nightcrawler", titles.first())
    }

    // Applies a decade filter and leaves out older strong matches
    @Test
    fun decadeFilter() {
        val result = engine.discover(DiscoveryDemo.MIND_BENDING)
        result.results.forEach { assertTrue(it.movie.title, it.movie.releaseYear!! in 2010..2019) }
        assertTrue(result.excluded.any { it.movie.title == "Memento" && it.reason == ExclusionReason.YEAR_OUT_OF_RANGE })
    }

    // Excludes records with unknown runtime whenever a runtime limit is active, and keeps them otherwise
    @Test
    fun unknownRuntimeIsExcludedOnlyUnderALimit() {
        val unknown = CatalogMovie("tt0000001", "Snow Puzzle", "2001", null, listOf("Mystery"), "", "", "", listOf("winter", "mystery"))
        val withUnknown = DiscoveryCatalog("test", "test", catalog.movies + unknown)
        val small = DiscoveryEngine(withUnknown, maxResults = 50, maxExcluded = 50)
        val limited = small.discover("snowy mystery under 2 hours")
        assertFalse(limited.results.any { it.movie.imdbId == "tt0000001" })
        assertTrue(limited.excluded.any { it.movie.imdbId == "tt0000001" && it.reason == ExclusionReason.RUNTIME_UNKNOWN })
        val open = small.discover("snowy mystery")
        assertTrue(open.results.any { it.movie.imdbId == "tt0000001" })
    }

    // Returns an empty result for a request with no mood the lexicon knows
    @Test
    fun unknownMoodGivesEmptyResult() {
        val result = engine.discover("tarantino vibes")
        assertTrue(result.isEmpty)
        assertTrue(result.excluded.isEmpty())
    }

    // Returns an empty result with reasons when every match fails the limits
    @Test
    fun everythingFilteredGivesEmptyResultWithExclusions() {
        val result = engine.discover("epic fantasy adventure under 90 minutes")
        assertTrue(result.isEmpty)
        assertTrue(result.excluded.isNotEmpty())
    }

    // Grounds every explanation in its own record across the demo and eval queries
    @Test
    fun explanationsAreGroundedAndSpoilerFree() {
        val queries = DiscoveryDemo.QUERIES + EvalSet.load().map { it.query } +
            listOf("under 90 minutes", "فيلم بعد ٢٠١٥ أقل من ساعتين")
        var checked = 0
        for (q in queries) {
            val result = engine.discover(q)
            for (r in result.results) {
                val problems = ExplanationCheck.problems(r.explanation, r.movie, result.query)
                assertTrue("$q / ${r.movie.title}: $problems", problems.isEmpty())
                assertTrue(HardFilters.check(r.movie, result.query).passed)
                checked++
            }
        }
        assertTrue(checked > 40)
    }

    // Writes Arabic explanations for Arabic requests and English ones for English requests
    @Test
    fun explanationFollowsQueryLanguage() {
        val ar = engine.discover(DiscoveryDemo.USER_STORY).results.first().explanation.text
        val en = engine.discover(DiscoveryDemo.NIGHT_CITY).results.first().explanation.text
        assertTrue(ar, ar.contains("يطابق طلبك") && ar.contains("دقيقة"))
        assertTrue(en, en.startsWith("Matches your") && en.contains("under your 2h limit"))
    }

    // Applies identical hard filters whichever ranker is used
    @Test
    fun keywordAndSemanticShareFilters() {
        val keyword = DiscoveryEngine(catalog, KeywordRanker(catalog.movies))
        for (q in EvalSet.load()) {
            val parsed = QueryParser.parse(q.query)
            listOf(engine, keyword).forEach { e ->
                e.discover(parsed).results.forEach { assertTrue(HardFilters.check(it.movie, parsed).passed) }
            }
        }
    }
}
