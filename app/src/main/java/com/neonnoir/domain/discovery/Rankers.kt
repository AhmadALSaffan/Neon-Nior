package com.neonnoir.domain.discovery

import kotlin.math.ln

enum class MatchSource { MOOD_TAG, GENRE, SYNOPSIS }

data class ConceptMatch(
    val requested: String,
    val via: String,
    val source: MatchSource,
    val weight: Double
)

data class Score(
    val value: Double,
    val matches: List<ConceptMatch>,
    val missing: List<String>,
    val isCandidate: Boolean,
    val isStrong: Boolean
)

interface Ranker {
    val name: String

    // Scores one catalog record against a parsed query
    fun score(query: ParsedQuery, movie: CatalogMovie): Score
}

class SemanticRanker(catalog: List<CatalogMovie>) : Ranker {

    companion object {
        const val STRONG_WEIGHT = 0.6
    }

    override val name = "semantic"

    private val profiles: Map<String, Map<String, Pair<Double, MatchSource>>> =
        catalog.associate { it.imdbId to profile(it) }

    private val idf: Map<String, Double> = run {
        val n = catalog.size.toDouble()
        ConceptLexicon.concepts.associate { c ->
            val df = profiles.values.count { c.id in it }
            c.id to ln(1.0 + n / (1.0 + df))
        }
    }

    // Weighs each concept a movie carries: curated mood tag 1.0, OMDb genre 0.7, synopsis mention 0.35
    private fun profile(movie: CatalogMovie): Map<String, Pair<Double, MatchSource>> {
        val out = mutableMapOf<String, Pair<Double, MatchSource>>()
        fun put(id: String, w: Double, src: MatchSource) {
            if ((out[id]?.first ?: 0.0) < w) out[id] = w to src
        }
        ConceptLexicon.match("${movie.title} ${movie.plot}").first.forEach { put(it.conceptId, 0.35, MatchSource.SYNOPSIS) }
        movie.genres.mapNotNull { ConceptLexicon.genreConcepts[it] }.forEach { put(it, 0.7, MatchSource.GENRE) }
        movie.moodTags.forEach { put(it, 1.0, MatchSource.MOOD_TAG) }
        return out
    }

    // Scores IDF-weighted coverage of the requested concepts, allowing related concepts at reduced weight
    override fun score(query: ParsedQuery, movie: CatalogMovie): Score {
        val requested = query.conceptIds
        if (requested.isEmpty()) return Score(0.0, emptyList(), emptyList(), false, false)
        val profile = profiles[movie.imdbId] ?: profile(movie)
        val matches = mutableListOf<ConceptMatch>()
        val missing = mutableListOf<String>()
        var total = 0.0
        var got = 0.0
        for (q in requested) {
            val weight = idf[q] ?: 1.0
            total += weight
            val direct = profile[q]?.let { ConceptMatch(q, q, it.second, it.first) }
            val viaRelated = ConceptLexicon.related[q].orEmpty().mapNotNull { (rel, factor) ->
                profile[rel]?.let { ConceptMatch(q, rel, it.second, it.first * factor) }
            }.maxByOrNull { it.weight }
            val best = listOfNotNull(direct, viaRelated).maxByOrNull { it.weight }
            if (best == null) missing += q else {
                matches += best
                got += weight * best.weight
            }
        }
        val value = if (total == 0.0) 0.0 else got / total
        val needed = (requested.size + 1) / 2
        val candidate = matches.size >= needed && value > 0.0
        val strong = missing.isEmpty() && matches.all { it.weight >= STRONG_WEIGHT }
        return Score(value, matches, missing, candidate, strong)
    }
}

class KeywordRanker(catalog: List<CatalogMovie>) : Ranker {

    override val name = "keyword"

    private val k1 = 1.2
    private val b = 0.75

    private val docs: Map<String, List<String>> = catalog.associate { it.imdbId to document(it) }
    private val avgLength = docs.values.map { it.size }.average().takeIf { it > 0 } ?: 1.0
    private val df: Map<String, Int> = docs.values.flatMap { it.toSet() }.groupingBy { it }.eachCount()
    private val n = catalog.size.toDouble()

    // Builds the literal text a keyword search sees: title, synopsis, genres and tag labels in both languages
    private fun document(movie: CatalogMovie): List<String> {
        val tagLabels = movie.moodTags.flatMap { id ->
            ConceptLexicon.byId[id]?.let { listOf(it.labelEn, it.labelAr) } ?: listOf(id)
        }
        val genreLabels = movie.genres.flatMap { listOf(it, ConceptLexicon.genreLabel(it, QueryLanguage.ARABIC)) }
        val text = (listOf(movie.title, movie.plot) + genreLabels + tagLabels).joinToString(" ")
        return TextNormalizer.tokens(TextNormalizer.normalize(text))
            .filterNot { TextNormalizer.isStopword(it) }
            .map { stem(it) }
    }

    // Reduces a token to one canonical form so plurals and Arabic prefixes match literally
    private fun stem(token: String): String = TextNormalizer.variants(token).minByOrNull { it.length } ?: token

    // Scores Okapi BM25 over the query's literal terms
    override fun score(query: ParsedQuery, movie: CatalogMovie): Score {
        val terms = query.keywordTerms.map { stem(it) }.distinct()
        val doc = docs[movie.imdbId] ?: document(movie)
        if (terms.isEmpty()) return Score(0.0, emptyList(), emptyList(), false, false)
        var value = 0.0
        val hit = mutableListOf<String>()
        for (t in terms) {
            val tf = doc.count { it == t }
            if (tf == 0) continue
            hit += t
            val idf = ln(1.0 + (n - (df[t] ?: 0) + 0.5) / ((df[t] ?: 0) + 0.5))
            value += idf * (tf * (k1 + 1)) / (tf + k1 * (1 - b + b * doc.size / avgLength))
        }
        val matches = hit.map { ConceptMatch(it, it, MatchSource.SYNOPSIS, 1.0) }
        return Score(value, matches, terms - hit.toSet(), value > 0.0, hit.size == terms.size)
    }
}
