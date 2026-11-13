package com.neonnoir.discovery

import com.neonnoir.domain.discovery.Comparison
import com.neonnoir.domain.discovery.QueryLanguage
import com.neonnoir.domain.discovery.QueryParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QueryParserTest {

    // Parses the Arabic user story into a strict 120-minute limit plus mystery and winter
    @Test
    fun arabicUserStory() {
        val q = QueryParser.parse("بدي فيلم غموض بأجواء شتوية وأقل من ساعتين")
        assertEquals(QueryLanguage.ARABIC, q.language)
        assertEquals(Comparison.LESS_THAN, q.runtime!!.comparison)
        assertEquals(120, q.runtime!!.minutes)
        assertEquals(listOf("mystery", "winter"), q.conceptIds)
        assertNull(q.year)
        assertTrue(q.unmatchedTerms.isEmpty())
    }

    // Reads English runtime phrasings with the right comparison and minutes
    @Test
    fun englishRuntimePhrasings() {
        val cases = mapOf(
            "under two hours" to (Comparison.LESS_THAN to 120),
            "less than 2 hours" to (Comparison.LESS_THAN to 120),
            "shorter than 90 minutes" to (Comparison.LESS_THAN to 90),
            "under 1h30" to (Comparison.LESS_THAN to 90),
            "under an hour and a half" to (Comparison.LESS_THAN to 90),
            "under 2 hours and 15 minutes" to (Comparison.LESS_THAN to 135),
            "at most 100 min" to (Comparison.AT_MOST to 100),
            "2 hours or less" to (Comparison.AT_MOST to 120),
            "longer than 3 hours" to (Comparison.MORE_THAN to 180),
            "at least 150 minutes" to (Comparison.AT_LEAST to 150)
        )
        for ((text, expected) in cases) {
            val r = QueryParser.parse("a mystery $text").runtime
            assertEquals(text, expected.first, r?.comparison)
            assertEquals(text, expected.second, r?.minutes)
        }
    }

    // Reads Arabic runtime phrasings, including Arabic-Indic digits and the "و" prefix
    @Test
    fun arabicRuntimePhrasings() {
        val cases = mapOf(
            "أقل من ساعتين" to (Comparison.LESS_THAN to 120),
            "واقل من ساعة ونص" to (Comparison.LESS_THAN to 90),
            "أقصر من ٩٠ دقيقة" to (Comparison.LESS_THAN to 90),
            "ما يتجاوز ساعتين" to (Comparison.AT_MOST to 120),
            "ساعتين على الأكثر" to (Comparison.AT_MOST to 120),
            "أطول من ٣ ساعات" to (Comparison.MORE_THAN to 180)
        )
        for ((text, expected) in cases) {
            val r = QueryParser.parse("فيلم رعب $text").runtime
            assertEquals(text, expected.first, r?.comparison)
            assertEquals(text, expected.second, r?.minutes)
        }
    }

    // Reads year limits in both languages as inclusive ranges
    @Test
    fun yearPhrasings() {
        val cases = mapOf(
            "noir from the 2010s" to (2010 to 2019),
            "noir from the 90s" to (1990 to 1999),
            "noir before 2000" to (null to 1999),
            "noir after 2000" to (2001 to null),
            "noir since 2010" to (2010 to null),
            "noir in 2014" to (2014 to 2014),
            "noir between 1990 and 2005" to (1990 to 2005),
            "فيلم نوار من التسعينات" to (1990 to 1999),
            "فيلم نوار قبل ٢٠١٠" to (null to 2009),
            "فيلم نوار بعد سنة ٢٠٠٠" to (2001 to null)
        )
        for ((text, expected) in cases) {
            val y = QueryParser.parse(text).year
            assertEquals(text, expected.first, y?.from)
            assertEquals(text, expected.second, y?.to)
            assertEquals(text, listOf("noir"), QueryParser.parse(text).conceptIds)
        }
    }

    // Leaves vague length words as mood text instead of inventing a hard limit
    @Test
    fun vagueWordsAreNotConstraints() {
        val q = QueryParser.parse("a short cozy mystery under the snow")
        assertNull(q.runtime)
        assertNull(q.year)
        assertEquals(listOf("cozy", "mystery", "winter"), q.conceptIds)
    }

    // Reports words the lexicon does not know so the empty state can say so
    @Test
    fun unknownWordsAreReported() {
        val q = QueryParser.parse("tarantino vibes")
        assertTrue(q.conceptIds.isEmpty())
        assertEquals(listOf("tarantino"), q.unmatchedTerms)
    }
}
