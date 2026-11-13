package com.neonnoir.domain.discovery

data class RankedMovie(
    val movie: CatalogMovie,
    val score: Score,
    val explanation: Explanation
)

data class ExcludedMovie(
    val movie: CatalogMovie,
    val score: Score,
    val reason: ExclusionReason
)

data class DiscoveryResult(
    val query: ParsedQuery,
    val ranker: String,
    val results: List<RankedMovie>,
    val excluded: List<ExcludedMovie>,
    val catalogSize: Int,
    val snapshotDate: String
) {
    val isEmpty: Boolean get() = results.isEmpty()
}

class DiscoveryEngine(
    private val catalog: DiscoveryCatalog,
    private val ranker: Ranker = SemanticRanker(catalog.movies),
    private val maxResults: Int = 6,
    private val maxExcluded: Int = 3
) {

    // Retrieves candidates, applies hard filters, ranks survivors and explains each one from its record
    fun discover(rawQuery: String): DiscoveryResult = discover(QueryParser.parse(rawQuery))

    // Runs retrieval for an already parsed query so rankers can be compared on identical filters
    fun discover(query: ParsedQuery): DiscoveryResult {
        val scored = catalog.movies.map { it to scoreFor(query, it) }
        val candidates = scored.filter { it.second.isCandidate }

        val passed = mutableListOf<Pair<CatalogMovie, Score>>()
        val excluded = mutableListOf<ExcludedMovie>()
        for ((movie, score) in candidates) {
            val outcome = HardFilters.check(movie, query)
            if (outcome.passed) passed += movie to score
            else excluded += ExcludedMovie(movie, score, outcome.reason!!)
        }

        val ordering = compareByDescending<Pair<CatalogMovie, Score>> { it.second.isStrong }
            .thenByDescending { it.second.value }
            .thenByDescending { it.first.imdbRating.toDoubleOrNull() ?: 0.0 }
            .thenBy { it.first.imdbId }
        val ranked = passed.sortedWith(ordering).take(maxResults).map { (movie, score) ->
            RankedMovie(movie, score, ExplanationBuilder.build(movie, query, score))
        }

        val weakestShown = ranked.lastOrNull()?.score?.value ?: 0.0
        val notable = excluded
            .filter { it.score.isStrong || it.score.value >= weakestShown }
            .sortedWith(compareByDescending<ExcludedMovie> { it.score.isStrong }
                .thenByDescending { it.score.value }
                .thenBy { it.movie.imdbId })
            .take(maxExcluded)

        return DiscoveryResult(query, ranker.name, ranked, notable, catalog.movies.size, catalog.snapshotDate)
    }

    // Scores by mood, or treats every record as a candidate when the request only sets limits
    private fun scoreFor(query: ParsedQuery, movie: CatalogMovie): Score {
        val noMood = query.conceptIds.isEmpty() && query.keywordTerms.isEmpty()
        return if (noMood && query.hasConstraints) Score(0.0, emptyList(), emptyList(), true, true)
        else ranker.score(query, movie)
    }
}
