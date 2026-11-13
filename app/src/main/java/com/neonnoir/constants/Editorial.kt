package com.neonnoir.constants

object Editorial {

    // Hero feature shown in the home screen banner
    const val FEATURED_HERO_ID = "tt1856101"  // Blade Runner 2049

    // Trending Now carousel IDs
    val TRENDING_IDS = listOf(
        "tt1856101",  // Blade Runner 2049
        "tt0816692",  // Interstellar
        "tt4154796",  // Avengers: Endgame
        "tt0133093",  // The Matrix
        "tt0468569",  // The Dark Knight
        "tt2015381"   // Guardians of the Galaxy
    )

    // Recently Added carousel IDs
    val RECENTLY_ADDED_IDS = listOf(
        "tt1375666",  // Inception
        "tt0110912",  // Pulp Fiction
        "tt0482571",  // The Prestige
        "tt0120737",  // The Fellowship of the Ring
        "tt0167260"   // Return of the King
    )

    // Genre tile labels mapped to OMDB search keywords
    val GENRE_SEARCHES = mapOf(
        "SCI-FI"   to "sci-fi",
        "HORROR"   to "horror",
        "DRAMA"    to "drama",
        "ACTION"   to "action",
        "THRILLER" to "thriller",
        "NEO-NOIR" to "noir"
    )

    // Curated cover movie IDs for genre tiles — one per genre, same order as GENRE_SEARCHES.
    // These are chosen for visual impact and genre accuracy; fetched by ID so poster is guaranteed.
    val GENRE_COVER_IDS = listOf(
        "tt1856101",  // Blade Runner 2049    → SCI-FI
        "tt5052448",  // Get Out              → HORROR
        "tt0068646",  // The Godfather        → DRAMA
        "tt1392190",  // Mad Max: Fury Road   → ACTION
        "tt0114369",  // Se7en                → THRILLER
        "tt0083658"   // Blade Runner (1982)  → NEO-NOIR
    )

    // Mood-discovery shelf: extra curated titles indexed alongside every ID above.
    // Snapshot + mood tags live in assets/discovery/catalog.json (tools/discovery/build_catalog.py).
    val DISCOVERY_IDS = listOf(
        "tt0116282",  // Fargo
        "tt5362988",  // Wind River
        "tt0084787",  // The Thing
        "tt3402236",  // Murder on the Orient Express
        "tt0278504",  // Insomnia
        "tt1139797",  // Let the Right One In
        "tt0100157",  // Misery
        "tt0120324",  // A Simple Plan
        "tt3460252",  // The Hateful Eight
        "tt1392214",  // Prisoners
        "tt1568346",  // The Girl with the Dragon Tattoo
        "tt0081505",  // The Shining
        "tt2278388",  // The Grand Budapest Hotel
        "tt0209144",  // Memento
        "tt2267998",  // Gone Girl
        "tt0443706",  // Zodiac
        "tt1130884",  // Shutter Island
        "tt0230600",  // The Others
        "tt0047396",  // Rear Window
        "tt0071315",  // Chinatown
        "tt0780504",  // Drive
        "tt2872718",  // Nightcrawler
        "tt0369339",  // Collateral
        "tt0335266",  // Lost in Translation
        "tt0338013",  // Eternal Sunshine of the Spotless Mind
        "tt1798709",  // Her
        "tt2402927",  // Carol
        "tt2543164",  // Arrival
        "tt0470752",  // Ex Machina
        "tt2866360",  // Coherence
        "tt0107048",  // Groundhog Day
        "tt1706620",  // Snowpiercer
        "tt8946378"   // Knives Out
    )

    // Every curated IMDb ID the mood-discovery index covers, deduplicated
    val CATALOG_IDS: List<String>
        get() = (listOf(FEATURED_HERO_ID) + TRENDING_IDS + RECENTLY_ADDED_IDS +
            GENRE_COVER_IDS + DISCOVERY_IDS).distinct()
}