package com.neonnoir.domain.discovery

object TextNormalizer {

    private val arabicPrefixes = listOf(
        "وبال", "وال", "بال", "فال", "كال", "لل", "ال", "و", "ب", "ف", "ك", "ل"
    )

    private val stopwords: Set<String> = setOf(
        "a", "an", "the", "i", "im", "id", "me", "my", "we", "want", "wanna", "need", "looking",
        "for", "find", "show", "give", "recommend", "suggest", "something", "anything", "some",
        "movie", "movies", "film", "films", "watch", "with", "and", "or", "of", "in", "on", "to",
        "that", "this", "is", "are", "be", "it", "its", "vibe", "vibes", "mood", "moods", "feel",
        "feeling", "feels", "like", "kind", "type", "please", "good", "great", "really", "very",
        "set", "about", "from", "at", "by", "has", "have", "tonight", "can", "you", "lit", "ish",
        "بدي", "بدنا", "ابي", "ابغى", "اريد", "عايز", "عاوز", "حابب", "ودي",
        "فيلم", "فلم", "افلام", "شي", "شيء", "اشي", "مع", "في", "من", "عن", "او", "و", "على",
        "الى", "لي", "اللي", "الذي", "التي", "فيه", "فيها", "يكون", "تكون", "ذو", "ذات",
        "اجواء", "جو", "طابع", "نوع", "كتير", "كثير", "جدا", "شوي", "حلو", "ممتاز", "اقترح",
        "اقترحلي", "ابحث", "عندك", "هل", "يا", "ممكن", "شوف", "نشوف", "اشوف", "الليله"
    ).map { normalize(it) }.toSet()

    // Lowercases, unifies Arabic letter forms and digits, and replaces punctuation with spaces
    fun normalize(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw.lowercase()) {
            when (ch) {
                in '٠'..'٩' -> sb.append('0' + (ch - '٠'))
                in '۰'..'۹' -> sb.append('0' + (ch - '۰'))
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ة' -> sb.append('ه')
                'ى' -> sb.append('ي')
                'ؤ' -> sb.append('و')
                'ئ' -> sb.append('ي')
                'ـ' -> Unit
                in 'ً'..'ْ', 'ٰ' -> Unit
                '-', '_', '/', ',', '،', '.', '!', '?', '؟', '؛', ';', ':', '"', '\'', '’', '(', ')' -> sb.append(' ')
                else -> sb.append(ch)
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    // Splits normalized text into tokens
    fun tokens(normalized: String): List<String> =
        normalized.split(' ').filter { it.isNotBlank() }

    // Returns true when the token is a filler word in either language
    fun isStopword(token: String): Boolean = token in stopwords

    // Returns the token plus its prefix-stripped Arabic forms and singular English forms
    fun variants(token: String): Set<String> {
        val out = linkedSetOf(token)
        if (token.any { it in '؀'..'ۿ' }) {
            for (p in arabicPrefixes) {
                val minRest = if (p.length == 1) 3 else 2
                if (token.startsWith(p) && token.length - p.length >= minRest) out += token.drop(p.length)
            }
        } else {
            if (token.endsWith("ies") && token.length > 4) out += token.dropLast(3) + "y"
            if (token.endsWith("s") && !token.endsWith("ss") && token.length > 3) out += token.dropLast(1)
        }
        return out
    }

    // Detects Arabic queries by the presence of Arabic letters
    fun detectLanguage(raw: String): QueryLanguage =
        if (raw.any { it in '؀'..'ۿ' }) QueryLanguage.ARABIC else QueryLanguage.ENGLISH
}
