package com.neonnoir.domain.discovery

data class Concept(
    val id: String,
    val labelEn: String,
    val labelAr: String,
    val synonyms: List<String>
) {
    // Returns the display label in the requested language
    fun label(language: QueryLanguage): String =
        if (language == QueryLanguage.ARABIC) labelAr else labelEn
}

data class ConceptHit(val conceptId: String, val surface: String)

object ConceptLexicon {

    val concepts: List<Concept> = listOf(
        Concept("winter", "wintry", "شتوي", listOf(
            "winter", "wintry", "wintery", "snow", "snowy", "snowbound", "snowed in", "snowstorm",
            "blizzard", "frozen", "freezing", "frost", "frosty", "icy", "cold", "chilly", "arctic",
            "شتاء", "شتا", "شتوي", "شتويه", "ثلج", "ثلوج", "ثلجي", "ثلجيه", "مثلج", "برد", "بارد",
            "بارده", "جليد", "جليدي", "صقيع", "متجمد", "عاصفه ثلجيه", "كانون")),
        Concept("mystery", "mystery", "غموض", listOf(
            "mystery", "mysteries", "mysterious", "whodunit", "whodunnit", "enigma", "enigmatic",
            "puzzle", "puzzling", "clue", "clues", "secret", "secrets", "unsolved",
            "غموض", "غامض", "غامضه", "لغز", "الغاز", "سر", "اسرار", "من القاتل")),
        Concept("investigation", "investigation", "تحقيق", listOf(
            "investigation", "investigate", "investigator", "detective", "cop", "cops", "police",
            "procedural", "sleuth", "inspector",
            "تحقيق", "تحقيقات", "محقق", "محققه", "شرطه", "مخبر", "بوليسي", "بوليسيه")),
        Concept("crime", "crime", "جريمة", listOf(
            "crime", "criminal", "murder", "murders", "killer", "killing",
            "جريمه", "جرائم", "قتل", "قاتل", "اجرام", "جنائي")),
        Concept("isolation", "isolation", "عزلة", listOf(
            "isolated", "isolation", "remote", "cabin", "cut off", "trapped", "stranded",
            "secluded", "claustrophobic",
            "عزله", "معزول", "معزوله", "منعزل", "منعزله", "محاصر", "محاصرين", "نائي", "نائيه")),
        Concept("loneliness", "loneliness", "وحدة", listOf(
            "lonely", "loneliness", "alone", "solitude", "solitary",
            "وحده", "وحيد", "وحيده")),
        Concept("suspense", "suspense", "تشويق", listOf(
            "suspense", "suspenseful", "thriller", "thrilling", "tense", "tension", "gripping",
            "nail biting", "edge of your seat",
            "تشويق", "مشوق", "مشوقه", "اثاره", "توتر", "متوتر", "مثير", "مثيره")),
        Concept("dread", "dread", "رهبة", listOf(
            "dread", "creepy", "eerie", "unsettling", "ominous", "chilling", "menacing", "bleak",
            "grim", "dark",
            "رهبه", "مقلق", "قاتم", "قاتمه", "سوداوي", "سوداويه", "مظلم", "مظلمه")),
        Concept("horror", "horror", "رعب", listOf(
            "horror", "scary", "terrifying", "frightening", "spooky", "monster", "creature",
            "رعب", "مرعب", "مرعبه", "مخيف", "مخيفه", "وحش")),
        Concept("night_city", "night-city", "ليل المدينة", listOf(
            "night city", "nighttime", "night time", "night", "nocturnal", "neon", "neon lit",
            "city lights", "after dark", "late night", "urban",
            "ليل", "ليلي", "ليليه", "نيون", "اضواء المدينه", "ليل المدينه")),
        Concept("noir", "neo-noir", "نوار", listOf(
            "noir", "neo noir", "neonoir", "hardboiled", "hard boiled", "femme fatale",
            "نوار", "نوار جديد", "نوير")),
        Concept("rain", "rain", "مطر", listOf(
            "rain", "rainy", "raining", "storm", "stormy", "downpour",
            "مطر", "ماطر", "ممطر", "امطار", "عاصفه", "عاصف")),
        Concept("fog", "fog", "ضباب", listOf(
            "fog", "foggy", "mist", "misty", "haze", "hazy",
            "ضباب", "ضبابي", "ضبابيه")),
        Concept("gothic", "gothic", "قوطي", listOf(
            "gothic", "haunted", "haunting", "ghost", "ghosts", "mansion", "victorian",
            "قوطي", "قوطيه", "مسكون", "مسكونه", "اشباح", "شبح")),
        Concept("melancholic", "melancholic", "حزين", listOf(
            "melancholy", "melancholic", "sad", "sadness", "bittersweet", "wistful",
            "heartbreaking", "tearjerker", "moody", "somber", "sombre", "nostalgic",
            "حزين", "حزينه", "حزن", "كئيب", "كئيبه", "كابه", "شجن", "حنين", "مؤثر", "مؤثره")),
        Concept("romance", "romance", "رومانسي", listOf(
            "romance", "romantic", "love", "love story", "in love", "relationship",
            "رومانسي", "رومانسيه", "رومانس", "حب", "قصه حب", "غرام", "عشق", "عاطفي", "عاطفيه")),
        Concept("mind_bending", "mind-bending", "يلعب بالعقل", listOf(
            "mind bending", "mindbending", "mind blowing", "twist", "twists", "twisty", "trippy",
            "surreal", "puzzle box", "nonlinear", "cerebral", "complex",
            "معقد", "معقده", "ملتوي", "ملتويه", "تويست", "حبكه ملتويه", "يلعب بالعقل", "محير",
            "محيره")),
        Concept("dreams", "dreams", "أحلام", listOf(
            "dream", "dreams", "dreamlike", "subconscious",
            "حلم", "احلام")),
        Concept("time_loop", "time loop", "حلقة زمنية", listOf(
            "time loop", "same day", "repeating day",
            "حلقه زمنيه", "نفس اليوم", "يوم يتكرر")),
        Concept("scifi", "sci-fi", "خيال علمي", listOf(
            "sci fi", "scifi", "science fiction", "futuristic", "future", "alien", "aliens",
            "خيال علمي", "مستقبلي", "مستقبل", "فضائيين", "كاينات فضاييه")),
        Concept("space", "space", "فضاء", listOf(
            "space", "outer space", "astronaut", "astronauts", "galaxy", "planets", "cosmic",
            "فضاء", "رواد فضاء", "مجره", "كواكب")),
        Concept("cyberpunk", "cyberpunk", "سايبربانك", listOf(
            "cyberpunk", "cyber punk", "replicant", "replicants", "android", "androids", "hacker",
            "سايبربانك", "سايبر بانك")),
        Concept("ai", "artificial intelligence", "ذكاء اصطناعي", listOf(
            "ai", "artificial intelligence", "robot", "robots",
            "ذكاء اصطناعي", "روبوت", "روبوتات")),
        Concept("dystopia", "dystopian", "ديستوبي", listOf(
            "dystopia", "dystopian", "apocalypse", "apocalyptic", "post apocalyptic", "totalitarian",
            "ديستوبيا", "ديستوبي", "نهايه العالم")),
        Concept("action", "action", "أكشن", listOf(
            "action", "explosive", "fight", "fights", "chase", "chases", "adrenaline", "shootout",
            "اكشن", "حركه", "قتال", "مطارده", "مطاردات")),
        Concept("epic", "epic", "ملحمي", listOf(
            "epic", "sweeping", "saga", "spectacle",
            "ملحمي", "ملحميه", "ملحمه")),
        Concept("fantasy", "fantasy", "فانتازيا", listOf(
            "fantasy", "wizard", "wizards", "elves", "dragons", "mythical",
            "فانتازيا", "خيالي", "خياليه")),
        Concept("adventure", "adventure", "مغامرة", listOf(
            "adventure", "adventures", "quest", "journey", "expedition",
            "مغامره", "مغامرات", "رحله")),
        Concept("superhero", "superhero", "أبطال خارقون", listOf(
            "superhero", "superheroes", "super hero", "comic book",
            "ابطال خارقين", "ابطال خارقون", "بطل خارق", "خارق", "خارقين")),
        Concept("dark_comedy", "dark comedy", "كوميديا سوداء", listOf(
            "dark comedy", "black comedy", "darkly funny", "deadpan", "gallows humor",
            "كوميديا سوداء", "كوميديا سوداويه")),
        Concept("comedy", "comedy", "كوميدي", listOf(
            "comedy", "comedies", "funny", "hilarious", "laugh", "lighthearted", "light hearted",
            "كوميدي", "كوميديا", "كوميديه", "مضحك", "مضحكه", "ضحك")),
        Concept("whimsical", "whimsical", "طريف", listOf(
            "whimsical", "quirky", "playful", "charming", "storybook", "pastel",
            "طريف", "طريفه", "ظريف", "ظريفه", "غريب الاطوار")),
        Concept("cozy", "cozy", "دافئ", listOf(
            "cozy", "cosy", "comforting", "warm", "feel good", "feelgood",
            "دافئ", "دافي", "مريح")),
        Concept("drama", "drama", "دراما", listOf(
            "drama", "dramatic",
            "دراما", "درامي", "دراميه")),
        Concept("small_town", "small-town", "بلدة صغيرة", listOf(
            "small town", "village", "rural", "townsfolk",
            "بلده صغيره", "قريه", "ريف", "ريفي", "ضيعه")),
        Concept("summer_heat", "summer heat", "حرّ الصيف", listOf(
            "summer", "summery", "heat", "heatwave", "heat wave", "hot", "sweltering", "sunny",
            "صيف", "صيفي", "صيفيه", "حر", "حار", "حاره", "مشمس")),
        Concept("desert", "desert", "صحراء", listOf(
            "desert", "wasteland", "sand", "dunes",
            "صحراء", "صحراوي", "رمال")),
        Concept("slow_burn", "slow-burn", "إيقاع هادئ", listOf(
            "slow burn", "slow burning", "slow paced", "quiet", "contemplative", "atmospheric",
            "brooding", "meditative",
            "بطيء", "بطيء الايقاع", "هادئ", "هادي", "تاملي")),
        Concept("holiday", "holiday season", "موسم الأعياد", listOf(
            "christmas", "holiday", "holidays", "xmas", "new year",
            "عيد الميلاد", "كريسماس", "راس السنه", "الاعياد")),
        Concept("psychological", "psychological", "نفسي", listOf(
            "psychological", "mind games", "paranoia", "paranoid", "obsession", "obsessive",
            "نفسي", "نفسيه", "هوس", "بارانويا", "جنون")),
        Concept("survival", "survival", "نجاة", listOf(
            "survival", "survive", "surviving",
            "نجاه", "بقاء")),
        Concept("train", "train", "قطار", listOf(
            "train", "trains", "railway",
            "قطار", "قطارات")),
        Concept("vampire", "vampire", "مصاص دماء", listOf(
            "vampire", "vampires",
            "مصاص دماء", "مصاصي دماء", "مصاصين دماء")),
        Concept("heist", "heist", "سطو", listOf(
            "heist", "robbery", "caper",
            "سرقه", "سطو")),
        Concept("gangster", "gangster", "عصابات", listOf(
            "gangster", "gangsters", "mob", "mafia", "mobster",
            "عصابه", "عصابات", "مافيا")),
        Concept("family", "family saga", "ملحمة عائلية", listOf(
            "family saga", "dynasty",
            "ملحمه عائليه", "عائله", "عائلي")),
        Concept("magic", "magic", "سحر", listOf(
            "magic", "magician", "magicians", "illusion", "illusionist", "magical",
            "سحر", "ساحر", "سحره")),
        Concept("serial_killer", "serial killer", "قاتل متسلسل", listOf(
            "serial killer", "serial killers",
            "قاتل متسلسل", "سفاح")),
        Concept("satire", "satire", "ساخر", listOf(
            "satire", "satirical", "social commentary",
            "ساخر", "ساخره", "سخريه"))
    )

    val byId: Map<String, Concept> = concepts.associateBy { it.id }

    val related: Map<String, Map<String, Double>> = mapOf(
        "mystery" to mapOf("investigation" to 0.6),
        "investigation" to mapOf("mystery" to 0.6, "crime" to 0.4),
        "crime" to mapOf("gangster" to 0.6, "heist" to 0.5, "noir" to 0.4, "investigation" to 0.4),
        "suspense" to mapOf("dread" to 0.5, "psychological" to 0.4),
        "dread" to mapOf("horror" to 0.6, "suspense" to 0.5),
        "horror" to mapOf("dread" to 0.6, "vampire" to 0.6, "gothic" to 0.5),
        "night_city" to mapOf("noir" to 0.3),
        "noir" to mapOf("night_city" to 0.5, "crime" to 0.5),
        "scifi" to mapOf("cyberpunk" to 0.7, "space" to 0.6, "ai" to 0.6, "dystopia" to 0.5),
        "mind_bending" to mapOf("time_loop" to 0.6, "dreams" to 0.5, "psychological" to 0.4),
        "melancholic" to mapOf("loneliness" to 0.6),
        "loneliness" to mapOf("melancholic" to 0.5, "isolation" to 0.5),
        "isolation" to mapOf("loneliness" to 0.5),
        "fantasy" to mapOf("magic" to 0.5, "epic" to 0.3),
        "comedy" to mapOf("dark_comedy" to 0.6, "whimsical" to 0.6),
        "cozy" to mapOf("whimsical" to 0.5),
        "gothic" to mapOf("fog" to 0.4, "horror" to 0.4),
        "epic" to mapOf("adventure" to 0.5),
        "adventure" to mapOf("epic" to 0.4)
    )

    val genreConcepts: Map<String, String> = mapOf(
        "Mystery" to "mystery",
        "Crime" to "crime",
        "Thriller" to "suspense",
        "Horror" to "horror",
        "Sci-Fi" to "scifi",
        "Romance" to "romance",
        "Drama" to "drama",
        "Comedy" to "comedy",
        "Action" to "action",
        "Adventure" to "adventure",
        "Fantasy" to "fantasy"
    )

    private val phrases: List<Pair<List<String>, String>> = concepts
        .flatMap { c -> (c.synonyms + c.labelEn + c.labelAr).map { TextNormalizer.tokens(TextNormalizer.normalize(it)) to c.id } }
        .filter { it.first.isNotEmpty() }
        .distinct()
        .sortedByDescending { it.first.size }

    // Finds concept mentions in text, longest phrase first, and returns hits plus the unused tokens
    fun match(text: String): Pair<List<ConceptHit>, List<String>> {
        val tokens = TextNormalizer.tokens(TextNormalizer.normalize(text))
        val variants = tokens.map { TextNormalizer.variants(it) }
        val used = BooleanArray(tokens.size)
        val hits = mutableListOf<ConceptHit>()
        var i = 0
        while (i < tokens.size) {
            val hit = phrases.firstOrNull { (words, _) ->
                i + words.size <= tokens.size &&
                    words.indices.all { j -> !used[i + j] && words[j] in variants[i + j] }
            }
            if (hit != null) {
                val (words, id) = hit
                for (j in words.indices) used[i + j] = true
                hits += ConceptHit(id, tokens.subList(i, i + words.size).joinToString(" "))
                i += words.size
            } else {
                i++
            }
        }
        val rest = tokens.filterIndexed { idx, _ -> !used[idx] }
        return hits to rest
    }

    // Returns the localized label for a concept id, falling back to the id itself
    fun label(id: String, language: QueryLanguage): String = byId[id]?.label(language) ?: id

    // Returns the Arabic or English name for an OMDb genre
    fun genreLabel(genre: String, language: QueryLanguage): String {
        if (language == QueryLanguage.ENGLISH) return genre
        val concept = genreConcepts[genre]?.let { byId[it] }
        return concept?.labelAr ?: genre
    }
}
