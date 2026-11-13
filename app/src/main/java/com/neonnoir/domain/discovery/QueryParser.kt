package com.neonnoir.domain.discovery

enum class Comparison { LESS_THAN, AT_MOST, MORE_THAN, AT_LEAST }

data class RuntimeConstraint(val comparison: Comparison, val minutes: Int, val surface: String) {

    // Applies the limit to a known runtime; "under two hours" means strictly less than 120
    fun allows(runtime: Int): Boolean = when (comparison) {
        Comparison.LESS_THAN -> runtime < minutes
        Comparison.AT_MOST -> runtime <= minutes
        Comparison.MORE_THAN -> runtime > minutes
        Comparison.AT_LEAST -> runtime >= minutes
    }
}

data class YearConstraint(val from: Int?, val to: Int?, val surface: String) {

    // Checks an inclusive release-year range
    fun allows(year: Int): Boolean = (from == null || year >= from) && (to == null || year <= to)
}

data class ParsedQuery(
    val raw: String,
    val language: QueryLanguage,
    val runtime: RuntimeConstraint?,
    val year: YearConstraint?,
    val concepts: List<ConceptHit>,
    val keywordTerms: List<String>,
    val unmatchedTerms: List<String>
) {
    val conceptIds: List<String> get() = concepts.map { it.conceptId }.distinct()
    val hasConstraints: Boolean get() = runtime != null || year != null
}

object QueryParser {

    private data class Span(val start: Int, val end: Int)
    private data class Duration(val minutes: Int, val end: Int)

    private val enPrefix = Regex(
        "\\b(no longer than|not longer than|no more than|at most|up to|maximum|max|within|" +
            "less than|shorter than|under|below|fewer than|more than|longer than|over|at least)\\s+"
    )
    private val arPrefix = Regex(
        "(اقل من|اقصر من|تحت|دون|ما يتجاوز|لا يتجاوز|ما بيتجاوز|ما تتجاوز|لا تتجاوز|ما بتتجاوز|" +
            "ما يزيد عن|لا يزيد عن|بحد اقصي|كحد اقصي|اكثر من|اطول من|فوق)\\s*"
    )
    private val suffixWords = Regex(
        "^\\s+(or less|or shorter|or under|max|maximum|tops|at most|or more|or longer|at least|minimum|" +
            "علي الاكثر|بالكثير|كحد اقصي|حد اقصي|او اقل|علي الاقل|او اكثر)(?=\\s|$)"
    )

    private val enNumber = "(\\d+(?:\\.\\d+)?|an?|one|two|three|four)"
    private val enHalfHourWords = Regex("^(?:an?\\s+|one\\s+)?hour and a half\\b")
    private val enAndAHalf = Regex("^$enNumber\\s+and a half hours?\\b")
    private val enHoursMinutes = Regex("^(\\d+)\\s*h\\s*(\\d+)\\s*(?:m|min|mins|minutes)?\\b")
    private val enHours = Regex("^$enNumber\\s*(?:hours?|hrs?|h)\\b")
    private val enExtraHalf = Regex("^\\s*(?:and\\s+)?a\\s+half\\b")
    private val enExtraMinutes = Regex("^\\s*(?:and\\s+)?(\\d+)\\s*(?:minutes?|mins?|m)\\b")
    private val enMinutes = Regex("^(\\d+)\\s*(?:minutes?|mins?|m)\\b")

    private val end = "(?=\\s|$)"
    private val arWords: List<Pair<Regex, Int>> = listOf(
        Regex("^ساعتين\\s*و\\s*نصف?$end") to 150,
        Regex("^ساعتين\\s*و\\s*ربع$end") to 135,
        Regex("^ساعه\\s*و\\s*نصف?$end") to 90,
        Regex("^ساعه\\s*و\\s*ربع$end") to 75,
        Regex("^(?:ثلاث|ثلاثه|تلات|تلاته)\\s*ساعات$end") to 180,
        Regex("^(?:ساعتين|ساعتان)$end") to 120,
        Regex("^نص\\s*ساعه$end") to 30,
        Regex("^ساعه(?:\\s*واحده)?$end") to 60
    )
    private val arHoursDigits = Regex("^(\\d+(?:\\.\\d+)?)\\s*(?:ساعات|ساعه|ساعتين|س)$end")
    private val arExtraHalf = Regex("^\\s*و\\s*نصف?$end")
    private val arExtraMinutes = Regex("^\\s*و\\s*(\\d+)\\s*(?:دقيقه|دقايق|د)$end")
    private val arMinutes = Regex("^(\\d+)\\s*(?:دقيقه|دقايق|د)$end")

    private val enBetween = Regex("\\bbetween\\s+(\\d{4})\\s+and\\s+(\\d{4})\\b")
    private val enRange = Regex("\\b(\\d{4})\\s*(?:to|until)\\s*(\\d{4})\\b")
    private val enBefore = Regex("\\b(?:before|pre|older than|earlier than)\\s+(\\d{4})\\b")
    private val enAfter = Regex("\\b(?:after|post|newer than|later than)\\s+(\\d{4})\\b")
    private val enSince = Regex("\\b(?:since|from|starting)\\s+(\\d{4})\\b(?!\\s*s\\b)")
    private val enExact = Regex("\\b(?:in|released in|made in|year)\\s+(\\d{4})\\b(?!\\s*s\\b)")
    private val enDecade = Regex("\\b(?:(?:from|in)\\s+)?(?:the\\s+)?((?:19|20)?\\d0)\\s?s\\b")

    private val arBetween = Regex("بين\\s*(?:سنه|عام)?\\s*(\\d{4})\\s*و\\s*(\\d{4})")
    private val arBefore = Regex("قبل\\s*(?:سنه|عام)?\\s*(\\d{4})")
    private val arAfter = Regex("بعد\\s*(?:سنه|عام)?\\s*(\\d{4})")
    private val arSince = Regex("(?:من|منذ)\\s*(?:سنه|عام)?\\s*(\\d{4})")
    private val arExact = Regex("(?:سنه|عام|في)\\s*(\\d{4})")
    private val arDecade = Regex("(?:من\\s*)?(?:ال)?(خمسين|ستين|سبعين|ثمانين|تسعين|الفين)(?:يات|ات)")

    private val arDecadeStart = mapOf(
        "خمسين" to 1950, "ستين" to 1960, "سبعين" to 1970,
        "ثمانين" to 1980, "تسعين" to 1990, "الفين" to 2000
    )

    // Parses a free-text request into hard constraints and mood concepts
    fun parse(raw: String): ParsedQuery {
        val language = TextNormalizer.detectLanguage(raw)
        var text = TextNormalizer.normalize(raw)

        val runtime = findRuntime(text)
        if (runtime != null) text = blank(text, runtime.second)

        val year = findYear(text)
        if (year != null) text = blank(text, year.second)

        val (hits, rest) = ConceptLexicon.match(text)
        val keywordTerms = TextNormalizer.tokens(text).filterNot { isFiller(it) }
        val unmatched = rest.filterNot { isFiller(it) }
        return ParsedQuery(
            raw = raw,
            language = language,
            runtime = runtime?.first,
            year = year?.first,
            concepts = hits.distinctBy { it.conceptId },
            keywordTerms = keywordTerms,
            unmatchedTerms = unmatched
        )
    }

    // Treats a token as filler when it, or a prefix-stripped form, is a stopword
    private fun isFiller(token: String): Boolean =
        TextNormalizer.variants(token).any { TextNormalizer.isStopword(it) } || token.all { it.isDigit() }

    // Replaces a matched constraint span with spaces so it is not read as mood text
    private fun blank(text: String, span: Span): String =
        text.substring(0, span.start) + " ".repeat(span.end - span.start) + text.substring(span.end)

    // Finds the first explicit runtime limit written before or after a duration
    private fun findRuntime(text: String): Pair<RuntimeConstraint, Span>? {
        val prefixed = (enPrefix.findAll(text) + arPrefix.findAll(text))
            .sortedBy { it.range.first }
            .firstNotNullOfOrNull { m ->
                val duration = parseDuration(text, m.range.last + 1) ?: return@firstNotNullOfOrNull null
                val comparison = comparisonFor(m.groupValues[1])
                RuntimeConstraint(comparison, duration.minutes, text.substring(m.range.first, duration.end).trim()) to
                    Span(m.range.first, duration.end)
            }
        if (prefixed != null) return prefixed

        var pos = 0
        while (pos < text.length) {
            if (pos == 0 || text[pos - 1] == ' ') {
                val duration = parseDuration(text, pos)
                if (duration != null) {
                    val suffix = suffixWords.find(text.substring(duration.end))
                    if (suffix != null) {
                        val stop = duration.end + suffix.range.last + 1
                        val comparison = if (suffix.groupValues[1] in setOf(
                                "or more", "or longer", "at least", "minimum", "علي الاقل", "او اكثر"
                            )) Comparison.AT_LEAST else Comparison.AT_MOST
                        return RuntimeConstraint(comparison, duration.minutes, text.substring(pos, stop).trim()) to
                            Span(pos, stop)
                    }
                }
            }
            pos++
        }
        return null
    }

    // Maps a comparator phrase to its comparison operator
    private fun comparisonFor(phrase: String): Comparison = when (phrase) {
        "less than", "shorter than", "under", "below", "fewer than",
        "اقل من", "اقصر من", "تحت", "دون" -> Comparison.LESS_THAN
        "more than", "longer than", "over", "اكثر من", "اطول من", "فوق" -> Comparison.MORE_THAN
        "at least" -> Comparison.AT_LEAST
        else -> Comparison.AT_MOST
    }

    // Reads an English or Arabic duration starting at the given index
    private fun parseDuration(text: String, start: Int): Duration? {
        if (start >= text.length) return null
        val s = text.substring(start)

        enHalfHourWords.find(s)?.let { return Duration(90, start + it.range.last + 1) }
        enAndAHalf.find(s)?.let { m ->
            val h = enNumberValue(m.groupValues[1]) ?: return null
            return Duration((h * 60).toInt() + 30, start + m.range.last + 1)
        }
        enHoursMinutes.find(s)?.let { m ->
            return Duration(m.groupValues[1].toInt() * 60 + m.groupValues[2].toInt(), start + m.range.last + 1)
        }
        enHours.find(s)?.let { m ->
            val h = enNumberValue(m.groupValues[1]) ?: return null
            var minutes = (h * 60).toInt()
            var stop = m.range.last + 1
            val tail = s.substring(stop)
            enExtraHalf.find(tail)?.let { minutes += 30; stop += it.range.last + 1 }
                ?: enExtraMinutes.find(tail)?.let { minutes += it.groupValues[1].toInt(); stop += it.range.last + 1 }
            return Duration(minutes, start + stop)
        }
        enMinutes.find(s)?.let { return Duration(it.groupValues[1].toInt(), start + it.range.last + 1) }

        for ((regex, minutes) in arWords) {
            regex.find(s)?.let { return Duration(minutes, start + it.range.last + 1) }
        }
        arHoursDigits.find(s)?.let { m ->
            var minutes = (m.groupValues[1].toDouble() * 60).toInt()
            var stop = m.range.last + 1
            val tail = s.substring(stop)
            arExtraHalf.find(tail)?.let { minutes += 30; stop += it.range.last + 1 }
                ?: arExtraMinutes.find(tail)?.let { minutes += it.groupValues[1].toInt(); stop += it.range.last + 1 }
            return Duration(minutes, start + stop)
        }
        arMinutes.find(s)?.let { return Duration(it.groupValues[1].toInt(), start + it.range.last + 1) }
        return null
    }

    // Converts an English number word or numeral to hours
    private fun enNumberValue(word: String): Double? = when (word) {
        "a", "an", "one" -> 1.0
        "two" -> 2.0
        "three" -> 3.0
        "four" -> 4.0
        else -> word.toDoubleOrNull()
    }

    // Finds the first explicit release-year limit in English or Arabic
    private fun findYear(text: String): Pair<YearConstraint, Span>? {
        val candidates = listOf<Pair<Regex, (MatchResult) -> Pair<Int?, Int?>?>>(
            enBetween to { m -> range(m.groupValues[1], m.groupValues[2]) },
            arBetween to { m -> range(m.groupValues[1], m.groupValues[2]) },
            enRange to { m -> range(m.groupValues[1], m.groupValues[2]) },
            enBefore to { m -> year(m.groupValues[1])?.let { null to it - 1 } },
            arBefore to { m -> year(m.groupValues[1])?.let { null to it - 1 } },
            enAfter to { m -> year(m.groupValues[1])?.let { it + 1 to null } },
            arAfter to { m -> year(m.groupValues[1])?.let { it + 1 to null } },
            enDecade to { m -> decade(m.groupValues[1])?.let { it to it + 9 } },
            arDecade to { m -> arDecadeStart[m.groupValues[1]]?.let { it to it + 9 } },
            enSince to { m -> year(m.groupValues[1])?.let { it to null } },
            arSince to { m -> year(m.groupValues[1])?.let { it to null } },
            enExact to { m -> year(m.groupValues[1])?.let { it to it } },
            arExact to { m -> year(m.groupValues[1])?.let { it to it } }
        )
        for ((regex, convert) in candidates) {
            for (m in regex.findAll(text)) {
                val bounds = convert(m) ?: continue
                val span = Span(m.range.first, m.range.last + 1)
                return YearConstraint(bounds.first, bounds.second, m.value.trim()) to span
            }
        }
        return null
    }

    // Parses a plausible four-digit release year
    private fun year(raw: String): Int? = raw.toIntOrNull()?.takeIf { it in 1900..2099 }

    // Builds an inclusive range from two years in either order
    private fun range(a: String, b: String): Pair<Int?, Int?>? {
        val x = year(a) ?: return null
        val y = year(b) ?: return null
        return minOf(x, y) to maxOf(x, y)
    }

    // Resolves "90s", "1990s" or "2010s" to the decade's first year
    private fun decade(raw: String): Int? = when (raw.length) {
        4 -> year(raw)
        2 -> raw.toInt().let { if (it >= 30) 1900 + it else 2000 + it }
        else -> null
    }
}
