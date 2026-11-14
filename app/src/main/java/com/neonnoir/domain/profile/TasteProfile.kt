package com.neonnoir.domain.profile

import com.neonnoir.domain.discovery.CatalogMovie
import com.neonnoir.domain.discovery.ConceptLexicon
import com.neonnoir.domain.discovery.QueryLanguage

data class MoodShare(val conceptId: String, val label: String, val score: Int, val fraction: Float)

data class TasteProfile(
    val moods: List<MoodShare>,
    val genres: List<String>,
    val basedOn: Int
) {
    val isEmpty: Boolean get() = basedOn == 0
}

object Taste {

    private const val SAVED_WEIGHT = 2
    private const val VIEWED_WEIGHT = 1
    private val GENERIC_TAGS = setOf("drama", "comedy", "action", "crime", "suspense", "adventure")

    // Builds "your moods" and favourite genres from saved films (weight 2) and viewed films (weight 1)
    fun build(
        savedIds: List<String>,
        viewedIds: List<String>,
        catalog: Map<String, CatalogMovie>,
        knownGenres: Map<String, String> = emptyMap(),
        topMoods: Int = 5,
        topGenres: Int = 4
    ): TasteProfile {
        val weights = mutableMapOf<String, Int>()
        savedIds.forEach { weights[it] = (weights[it] ?: 0) + SAVED_WEIGHT }
        viewedIds.forEach { weights[it] = (weights[it] ?: 0) + VIEWED_WEIGHT }

        val moodScores = mutableMapOf<String, Int>()
        val genreScores = mutableMapOf<String, Int>()
        for ((id, w) in weights) {
            val movie = catalog[id]
            movie?.moodTags?.filter { it !in GENERIC_TAGS }?.forEach { moodScores[it] = (moodScores[it] ?: 0) + w }
            val genres = movie?.genres ?: knownGenres[id]?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }.orEmpty()
            genres.forEach { genreScores[it] = (genreScores[it] ?: 0) + w }
        }

        val top = moodScores.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).take(topMoods)
        val max = top.firstOrNull()?.value ?: 1
        val moods = top.map { (id, score) ->
            MoodShare(id, ConceptLexicon.label(id, QueryLanguage.ENGLISH).replaceFirstChar { it.uppercase() }, score, score.toFloat() / max)
        }
        val genres = genreScores.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(topGenres).map { it.key }
        return TasteProfile(moods, genres, weights.size)
    }
}
