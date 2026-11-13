package com.neonnoir.domain.discovery

enum class ExclusionReason { RUNTIME_OVER_LIMIT, RUNTIME_UNKNOWN, YEAR_OUT_OF_RANGE, YEAR_UNKNOWN }

data class FilterOutcome(val passed: Boolean, val reason: ExclusionReason?)

object HardFilters {

    // Applies runtime and year limits from structured metadata only; unknown values fail an active limit
    fun check(movie: CatalogMovie, query: ParsedQuery): FilterOutcome {
        query.runtime?.let { limit ->
            val runtime = movie.runtimeMinutes ?: return FilterOutcome(false, ExclusionReason.RUNTIME_UNKNOWN)
            if (!limit.allows(runtime)) return FilterOutcome(false, ExclusionReason.RUNTIME_OVER_LIMIT)
        }
        query.year?.let { limit ->
            val year = movie.releaseYear ?: return FilterOutcome(false, ExclusionReason.YEAR_UNKNOWN)
            if (!limit.allows(year)) return FilterOutcome(false, ExclusionReason.YEAR_OUT_OF_RANGE)
        }
        return FilterOutcome(true, null)
    }
}
