package com.neonnoir.discovery

import com.google.gson.Gson
import com.neonnoir.domain.discovery.DiscoveryCatalog
import com.neonnoir.domain.discovery.DiscoveryEngine
import com.neonnoir.domain.discovery.HardFilters
import com.neonnoir.domain.discovery.ParsedQuery
import com.neonnoir.domain.discovery.QueryParser
import kotlin.math.ln

data class LabeledQuery(val id: String, val query: String, val relevant: List<String>)

private data class EvalFile(val about: String, val queries: List<LabeledQuery>)

data class QueryMetrics(
    val id: String,
    val query: ParsedQuery,
    val eligibleRelevant: Set<String>,
    val ranked: List<String>,
    val precision: Double,
    val recall: Double?,
    val ndcg: Double?,
    val reciprocalRank: Double,
    val filterViolations: Int
)

data class RankerMetrics(val ranker: String, val perQuery: List<QueryMetrics>) {
    val precision: Double get() = perQuery.map { it.precision }.average()
    val recall: Double get() = perQuery.mapNotNull { it.recall }.average()
    val ndcg: Double get() = perQuery.mapNotNull { it.ndcg }.average()
    val mrr: Double get() = perQuery.map { it.reciprocalRank }.average()
    val zeroResultQueries: Int get() = perQuery.count { it.ranked.isEmpty() }
    val filterViolations: Int get() = perQuery.sumOf { it.filterViolations }
}

object EvalSet {

    const val K = 5

    // Reads the hand-labeled relevance set from test resources
    fun load(): List<LabeledQuery> {
        val stream = EvalSet::class.java.classLoader!!.getResourceAsStream("discovery/eval-set.json")
            ?: error("eval-set.json missing")
        return stream.bufferedReader(Charsets.UTF_8).use { Gson().fromJson(it, EvalFile::class.java) }.queries
    }

    // Scores one engine over every labeled query; relevance is limited to titles that pass the same hard filters
    fun evaluate(name: String, engine: DiscoveryEngine, catalog: DiscoveryCatalog): RankerMetrics {
        val byId = catalog.movies.associateBy { it.imdbId }
        val perQuery = load().map { lq ->
            val parsed = QueryParser.parse(lq.query)
            val eligible = lq.relevant.filter { id -> byId[id]?.let { HardFilters.check(it, parsed).passed } == true }.toSet()
            val result = engine.discover(parsed)
            val ranked = result.results.take(K).map { it.movie.imdbId }
            val hits = ranked.count { it in eligible }
            val firstHit = ranked.indexOfFirst { it in eligible }
            QueryMetrics(
                id = lq.id,
                query = parsed,
                eligibleRelevant = eligible,
                ranked = ranked,
                precision = if (ranked.isEmpty()) 0.0 else hits.toDouble() / ranked.size,
                recall = if (eligible.isEmpty()) null else hits.toDouble() / minOf(K, eligible.size),
                ndcg = if (eligible.isEmpty()) null else ndcg(ranked, eligible),
                reciprocalRank = if (firstHit < 0) 0.0 else 1.0 / (firstHit + 1),
                filterViolations = result.results.count { !HardFilters.check(it.movie, parsed).passed }
            )
        }
        return RankerMetrics(name, perQuery)
    }

    // Computes binary-relevance nDCG@K
    private fun ndcg(ranked: List<String>, relevant: Set<String>): Double {
        val dcg = ranked.mapIndexed { i, id -> if (id in relevant) 1.0 / log2(i + 2.0) else 0.0 }.sum()
        val ideal = (0 until minOf(K, relevant.size)).sumOf { 1.0 / log2(it + 2.0) }
        return if (ideal == 0.0) 0.0 else dcg / ideal
    }

    // Returns the base-2 logarithm
    private fun log2(x: Double): Double = ln(x) / ln(2.0)
}
