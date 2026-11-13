package com.neonnoir.domain.discovery

data class Explanation(
    val language: QueryLanguage,
    val matches: List<ConceptMatch>,
    val missing: List<String>,
    val citedTags: List<String>,
    val citedGenres: List<String>,
    val runtimeMinutes: Int?,
    val year: Int?,
    val text: String
)

object ExplanationBuilder {

    private const val MAX_TAGS = 3

    // Writes a short, spoiler-free reason from the record's tags, genres, runtime and year only
    fun build(movie: CatalogMovie, query: ParsedQuery, score: Score): Explanation {
        val lang = query.language
        val ar = lang == QueryLanguage.ARABIC
        val sep = if (ar) "، " else ", "

        val matchedTags = score.matches.filter { it.source == MatchSource.MOOD_TAG }.map { it.via }
        val extraTags = movie.moodTags.filter { it !in matchedTags && it in moodFirst(movie) }
        val citedTags = (matchedTags + extraTags).distinct().take(MAX_TAGS)
        val citedGenres = movie.genres.take(3)

        val requested = score.matches.map { describeMatch(it, lang) }
        val missing = score.missing.joinToString(sep) { ConceptLexicon.label(it, lang) }

        val parts = mutableListOf<String>()
        if (requested.isNotEmpty()) {
            val joined = requested.joinToString(" + ")
            parts += when {
                ar && score.isStrong -> "يطابق طلبك: $joined."
                ar && missing.isNotEmpty() -> "تطابق جزئي: $joined، وغير موسوم بـ$missing."
                ar -> "تطابق جزئي: $joined."
                score.isStrong -> "Matches your $joined request."
                missing.isNotEmpty() -> "Partial match: $joined, but not tagged $missing."
                else -> "Partial match: $joined."
            }
        }
        if (citedTags.isNotEmpty()) {
            val tags = citedTags.joinToString(sep) { ConceptLexicon.label(it, lang) }
            parts += if (ar) "وسومه: $tags." else "Mood tags: $tags."
        }
        if (citedGenres.isNotEmpty()) {
            val genres = citedGenres.joinToString(" · ") { ConceptLexicon.genreLabel(it, lang) }
            parts += if (ar) "النوع: $genres." else "Genres: $genres."
        }
        parts += runtimeSentence(movie.runtimeMinutes, query.runtime, ar)
        if (query.year != null && movie.releaseYear != null) {
            parts += if (ar) "صدر عام ${RuntimeFormat.arabicDigits(movie.releaseYear!!)}."
            else "Released ${movie.releaseYear}."
        }

        return Explanation(
            language = lang,
            matches = score.matches,
            missing = score.missing,
            citedTags = citedTags,
            citedGenres = citedGenres,
            runtimeMinutes = movie.runtimeMinutes,
            year = movie.releaseYear,
            text = parts.filter { it.isNotBlank() }.joinToString(" ")
        )
    }

    // Labels one matched request, saying when it came from a related tag, the genre list or only the synopsis
    private fun describeMatch(m: ConceptMatch, lang: QueryLanguage): String {
        val ar = lang == QueryLanguage.ARABIC
        val asked = ConceptLexicon.label(m.requested, lang)
        val via = ConceptLexicon.label(m.via, lang)
        val related = m.via != m.requested
        return when (m.source) {
            MatchSource.MOOD_TAG -> when {
                !related -> asked
                ar -> "$asked (عبر وسم $via)"
                else -> "$asked (via its $via tag)"
            }
            MatchSource.GENRE -> when {
                !related -> if (ar) "$asked (من النوع)" else "$asked (genre)"
                ar -> "$asked (عبر النوع $via)"
                else -> "$asked (via the $via genre)"
            }
            MatchSource.SYNOPSIS -> if (ar) "$asked (من الملخص فقط)" else "$asked (synopsis only)"
        }
    }

    // Keeps atmosphere tags ahead of plain genre-like tags when filling the cited list
    private fun moodFirst(movie: CatalogMovie): List<String> =
        movie.moodTags.filter { it !in ConceptLexicon.genreConcepts.values }

    // States the runtime and, when a limit was asked for, how it compares
    private fun runtimeSentence(runtime: Int?, limit: RuntimeConstraint?, ar: Boolean): String {
        if (runtime == null) return ""
        if (ar) {
            val mins = "${RuntimeFormat.arabicDigits(runtime)} دقيقة"
            return if (limit == null) "مدته $mins." else "مدته $mins، ضمن حدّك (${limitText(limit, true).removePrefix("المدة ")})."
        }
        val pretty = RuntimeFormat.short(runtime)
        if (limit == null) return "Runs $pretty."
        val cap = RuntimeFormat.short(limit.minutes).removeSuffix(" 0m")
        return when (limit.comparison) {
            Comparison.LESS_THAN -> "Runs $pretty, under your $cap limit."
            Comparison.AT_MOST -> "Runs $pretty, within your $cap maximum."
            Comparison.MORE_THAN -> "Runs $pretty, longer than $cap as asked."
            Comparison.AT_LEAST -> "Runs $pretty, at least $cap as asked."
        }
    }

    // Describes a runtime limit, e.g. "runtime < 120 min" or "المدة أقل من ١٢٠ دقيقة"
    fun limitText(limit: RuntimeConstraint, ar: Boolean): String {
        if (ar) {
            val op = when (limit.comparison) {
                Comparison.LESS_THAN -> "أقل من"
                Comparison.AT_MOST -> "حتى"
                Comparison.MORE_THAN -> "أكثر من"
                Comparison.AT_LEAST -> "على الأقل"
            }
            return "المدة $op ${RuntimeFormat.arabicDigits(limit.minutes)} دقيقة"
        }
        val op = when (limit.comparison) {
            Comparison.LESS_THAN -> "<"
            Comparison.AT_MOST -> "≤"
            Comparison.MORE_THAN -> ">"
            Comparison.AT_LEAST -> "≥"
        }
        return "runtime $op ${limit.minutes} min"
    }

    // Describes a release-year range, e.g. "year 2010–2019" or "سنة الإصدار ٢٠١٠–٢٠١٩"
    fun yearText(limit: YearConstraint, ar: Boolean): String {
        val fmt: (Int) -> String = { if (ar) RuntimeFormat.arabicDigits(it) else it.toString() }
        val body = when {
            limit.from != null && limit.to != null && limit.from == limit.to -> fmt(limit.from)
            limit.from != null && limit.to != null -> "${fmt(limit.from)}–${fmt(limit.to)}"
            limit.from != null -> if (ar) "${fmt(limit.from)} وما بعد" else "≥ ${limit.from}"
            limit.to != null -> if (ar) "حتى ${fmt(limit.to)}" else "≤ ${limit.to}"
            else -> ""
        }
        return if (ar) "سنة الإصدار $body" else "year $body"
    }
}

object ExplanationCheck {

    private const val SPOILER_WINDOW = 5

    // Returns every claim in the explanation that the record does not support; empty means grounded
    fun problems(explanation: Explanation, movie: CatalogMovie, query: ParsedQuery): List<String> {
        val out = mutableListOf<String>()
        val genreConcepts = movie.genres.mapNotNull { ConceptLexicon.genreConcepts[it] }.toSet()
        val synopsisConcepts = ConceptLexicon.match("${movie.title} ${movie.plot}").first.map { it.conceptId }.toSet()

        explanation.citedTags.filterNot { it in movie.moodTags }.forEach { out += "tag '$it' not on record" }
        explanation.citedGenres.filterNot { it in movie.genres }.forEach { out += "genre '$it' not on record" }
        for (m in explanation.matches) {
            val supported = when (m.source) {
                MatchSource.MOOD_TAG -> m.via in movie.moodTags
                MatchSource.GENRE -> m.via in genreConcepts
                MatchSource.SYNOPSIS -> m.via in synopsisConcepts
            }
            if (!supported) out += "match '${m.requested}' via '${m.via}' (${m.source}) not supported"
            if (m.requested !in query.conceptIds) out += "match '${m.requested}' was not requested"
        }
        explanation.missing.filter { it in movie.moodTags }.forEach { out += "'$it' called missing but is tagged" }
        if (explanation.runtimeMinutes != movie.runtimeMinutes) out += "runtime differs from record"
        query.runtime?.let { limit ->
            val r = movie.runtimeMinutes
            if (r == null || !limit.allows(r)) out += "runtime limit not satisfied"
        }
        query.year?.let { limit ->
            val y = movie.releaseYear
            if (y == null || !limit.allows(y)) out += "year limit not satisfied"
        }
        val lang = explanation.language
        explanation.citedTags.forEach { id ->
            if (!explanation.text.contains(ConceptLexicon.label(id, lang))) out += "tag '$id' cited but not shown"
        }
        if (sharesPlotWindow(explanation.text, movie.plot)) out += "explanation repeats synopsis text"
        return out
    }

    // Flags any run of consecutive synopsis words copied into the explanation, as a spoiler guard
    private fun sharesPlotWindow(text: String, plot: String): Boolean {
        val plotTokens = TextNormalizer.tokens(TextNormalizer.normalize(plot))
        if (plotTokens.size < SPOILER_WINDOW) return false
        val normalizedText = " ${TextNormalizer.normalize(text)} "
        return plotTokens.windowed(SPOILER_WINDOW).any { normalizedText.contains(" ${it.joinToString(" ")} ") }
    }
}
