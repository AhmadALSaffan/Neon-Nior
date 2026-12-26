<div align="center">

<img src="app/src/main/ic_launcher-playstore.png" alt="Neon Noir app icon: a neon N" width="96" />

# 🎬 Neon Noir
### A cinematic, dark-themed Android movie app

[![Kotlin](https://img.shields.io/badge/Kotlin-2.0+-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Android](https://img.shields.io/badge/Android-API%2026+-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com/)
[![MVVM](https://img.shields.io/badge/Architecture-MVVM-FF8B9B?style=flat-square)](#architecture)
[![OMDB API](https://img.shields.io/badge/API-OMDB-81ECFF?style=flat-square)](https://www.omdbapi.com/)
[![Firebase](https://img.shields.io/badge/Auth-Firebase-FFCA28?style=flat-square&logo=firebase&logoColor=black)](https://firebase.google.com/)
[![Release](https://img.shields.io/github/v/release/AhmadALSaffan/Neon-Nior?style=flat-square&color=FF6B3D)](https://github.com/AhmadALSaffan/Neon-Nior/releases/latest)
[![RAG](https://img.shields.io/badge/RAG-Grounded%20itineraries-0F766E?style=flat-square&logo=databricks&logoColor=white)](#rag-grounded-itineraries)
[![Languages](https://img.shields.io/badge/Mood%20search-English%20%C2%B7%20%D8%A7%D9%84%D8%B9%D8%B1%D8%A8%D9%8A%D8%A9-1B1B1A?style=flat-square)](#rag-grounded-itineraries)

</div>
<div align="center">
  <img src="docs/demo/neon-noir-2.jpg" alt="Neon Noir on a phone beside a neon N sign, cinema tickets and popcorn" width="100%" />

  **[Download the latest APK](https://github.com/AhmadALSaffan/Neon-Nior/releases/latest)** (Android 8.0 or newer)
</div>


---

## Overview

**Neon Noir** is a native Android movie discovery app built with Kotlin and a clean MVVM architecture. It lets users search millions of movies and series via the OMDB API, manage a personal watchlist, track viewing history, and sign in with email or Google — all in a dark, film-graded look: petrol-ink surfaces, one lit neon orange, and light borrowed from each film's poster.

> Fonts: **Sofia Sans Extra Condensed** (titles) and **Sofia Sans** (everything else)  
> Color palette: `#0A1013` ink base · `#FF6B3D` neon orange · every other colour comes from the posters

---

## What's new in 2.0

- **A new look on every page:** new colours, typefaces, icons and a neon "N" logo with an animated splash.
- **Light from the film:** Home, the film page and Reviews take their background colour from the poster on show.
- **Motion throughout:** a tapped poster grows into its film page, the hero follows your finger, tabs fade, and numbers and bars fill in. It all goes still when animations are off in system settings.
- **Forgot password works:** it now emails a real reset link.
- **Release builds work:** the minified build could not load films or the mood catalog before.

---

## Screenshots

**Onboarding & sign-in**

| Describe a mood | Strict limits | Keep what you find | Sign in | Sign up |
|---|---|---|---|---|
| <img src="docs/screenshots/onboarding-1.jpg" width="100%" alt="Onboarding: describe a mood"> | <img src="docs/screenshots/onboarding-2.jpg" width="100%" alt="Onboarding: limits are strict"> | <img src="docs/screenshots/onboarding-3.jpg" width="100%" alt="Onboarding: keep what you find"> | <img src="docs/screenshots/sign-in.jpg" width="100%" alt="Sign in"> | <img src="docs/screenshots/sign-up.jpg" width="100%" alt="Sign up"> |

**Home & detail**

| Home | Mood shelves | Detail |
|---|---|---|
| <img src="docs/screenshots/home.jpg" width="100%" alt="Home with featured hero and mood picker"> | <img src="docs/screenshots/home-shelves.jpg" width="100%" alt="Home mood shelf and watchlist"> | <img src="docs/screenshots/detail.jpg" width="100%" alt="Movie detail"> |

**Search**

| Smart search | Search by mood | Top 10 |
|---|---|---|
| <img src="docs/screenshots/search.jpg" width="100%" alt="Search with recent searches, moods and genres"> | <img src="docs/screenshots/search-mood.jpg" width="100%" alt="Mood search results with grounded reasons"> | <img src="docs/screenshots/search-top10.jpg" width="100%" alt="Top 10 by IMDb rating"> |

**Library & profile**

| Library | Profile | Taste & settings |
|---|---|---|
| <img src="docs/screenshots/library.jpg" width="100%" alt="Watchlist-first library"> | <img src="docs/screenshots/profile.jpg" width="100%" alt="Profile with sign-in card and stats"> | <img src="docs/screenshots/profile-taste.jpg" width="100%" alt="Taste profile and settings"> |
---

## Features

- 🎬 **Animated onboarding** *(new)* — Three pages where the app's own screens move: a mood request typing itself into Discover, the runtime limit moving long films aside, and a film saved to the watchlist. Live Compose UI, replayed when you swipe back, with the last frame shown when animations are off.
- 🔐 **Authentication** — **Continue with Google** first (Credential Manager → Firebase), then email sign-up and sign-in, password reset by email, and optional two-step verification with an authenticator app; guests can still browse without an account
- 🎬 **Curated Home Screen** — A swipeable hero that lights the page, a mood picker with its shelf, your watchlist, and recently viewed films
- 🔍 **Search** — Real-time movie/series search with 400ms debounce and Paging 3
- 🧭 **Discover by mood** *(new)* — Describe a mood in Arabic or English ("بدي فيلم غموض بأجواء شتوية وأقل من ساعتين") and get ranked movie cards from the curated catalog, each with its runtime and a short, spoiler-free reason built only from that movie's record. Runtime and year limits are strict filters. [More below](#rag-grounded-itineraries).
- 🎞️ **Detail Screen** — Full plot, cast, runtime, IMDb rating, genre chips, and poster
- 📚 **Watchlist** — Add/remove movies, persisted locally via Room Database
- 🕒 **History** — View and manage your recently browsed titles
- 👤 **Profile** — User info, settings, and sign-out
- 📴 **Offline-first** — In-memory cache + Room DB minimise repeated API calls

---

<a id="rag-grounded-itineraries"></a>

## RAG: grounded mood discovery

Discover by mood uses **retrieval-augmented generation (RAG)** over the app's own curated catalog. Retrieval finds the matching records first. Each card's reason is then generated only from that record: its mood tags, genres, runtime and year. Everything runs on the phone from a bundled snapshot, with no language model in the loop and no OMDb call per search, so nothing in an answer can be invented.

| ع · the user story | Left out by the 2-hour limit | English, night-city | Every match filtered out |
|:---:|:---:|:---:|:---:|
| <img src="docs/discovery/screenshots/ar-user-story.png" width="190"> | <img src="docs/discovery/screenshots/ar-left-out.png" width="190"> | <img src="docs/discovery/screenshots/en-night-city.png" width="190"> | <img src="docs/discovery/screenshots/en-all-filtered.png" width="190"> |

**How it works** (`app/src/main/java/com/neonnoir/domain/discovery/`)

1. **The catalog**: every IMDb ID in `Editorial.kt` (the Home rows, the genre covers, and a new 33-title mood shelf), **49 titles** in total. `tools/discovery/build_catalog.py` fetches each title from OMDb once, caches the responses on disk and throttles requests (49 requests on the first run, 0 after that). It merges hand-curated mood tags from `tools/discovery/mood_tags.json` and writes `app/src/main/assets/discovery/catalog.json`. The app loads this file once per process and keeps the index in memory, the same caching pattern as `MovieRepositoryImpl`.
2. **Read the request**: runtime and year limits are read first, in Arabic or English, including Arabic-Indic digits, prefixes like "و" and "بـ", and phrasings such as "أقل من ساعتين", "ساعة ونص", "under 2h", "2 hours or less", "from the 2010s", "قبل ٢٠١٠" and "من التسعينات". The rest of the request is mood text.
3. **Retrieve by meaning**: a bilingual concept lexicon (49 concepts) links words such as *snowy*, *شتوية* and *ثلج* to *wintry*, or *whodunit* and *غموض* to *mystery*. A record's concepts come from its mood tags (weight 1.0), its OMDb genres (0.7) and words in its synopsis (0.35). Related concepts count at a reduced weight; for example, a request for mystery matches an investigation tag at 0.6. Rarer concepts count for more (IDF). A record must cover at least half of the request's concepts. There are no embeddings, so retrieval stays deterministic and explainable over a small catalog.
4. **Apply hard filters**: runtime and year limits are checked against the structured metadata, never against mood, and they are identical whichever ranker runs.
   - **"Under two hours" means strictly less than 120 minutes**, so *Collateral* (exactly 120 min) is left out.
   - **A record with unknown runtime is excluded** whenever a runtime limit is set.
5. **Explain only from the record**: each card shows the title, poster, runtime and IMDb ID straight from the retrieved record. Its reason is assembled from the record's own tags, genres, runtime and year, in the request's language. It never quotes the synopsis, so it stays spoiler-free. `ExplanationCheck` verifies every cited tag, genre, match, runtime and limit against the record, and flags any five-word run copied from the synopsis. Each card opens the existing movie detail screen.

**Edge cases.** The app handles each of these and says so on screen:

- strong mood matches removed by a limit ("Left out by your limits: The Hateful Eight · 2h 48m, outside runtime < 120 min");
- every match filtered out (an empty state that lists what the limits removed);
- a request with no mood the lexicon knows ("tarantino vibes"), which gets an empty state with words to try;
- partial matches, labeled as partial with what is missing ("Partial match: wintry, but not tagged mystery");
- a catalog that cannot be read, which shows an error state with *Try again* (the next try reloads it).

The card follows the request's language: Arabic reasons for Arabic requests, English for English.

**Demo and evaluation**, reproducible from the dated snapshot (no network):

```bash
./gradlew :app:testDebugUnitTest --tests "com.neonnoir.discovery.*"
```

- [`docs/discovery/demo.md`](docs/discovery/demo.md) runs three requests:
  - the Arabic user story: *The Thing*, *Wind River*, *Murder on the Orient Express* and *Fargo*, all under 120 minutes. *The Hateful Eight* (168 min), *Prisoners* and *The Girl with the Dragon Tattoo* are strong mood matches left out by runtime;
  - *"A neon-lit night-city thriller under 2 hours"*, where *Collateral*, a strong match, is left out at exactly 120 minutes;
  - *"mind-bending mystery from the 2010s"*, where *Memento* and *The Prestige* are left out by year.
- [`docs/discovery/eval-report.md`](docs/discovery/eval-report.md) compares keyword ranking (BM25 over the records' literal words) with semantic ranking (the concept lexicon), using **identical hard filters**, on a labeled set ([`eval-set.json`](app/src/test/resources/discovery/eval-set.json)) of 16 requests, 6 of them in Arabic:

| Metric (top 5) | Keyword | Semantic |
|---|---|---|
| Precision@5 | 0.43 | 0.59 |
| Recall@5 (capped at 5) | 0.75 | 0.93 |
| nDCG@5 | 0.73 | 0.94 |
| MRR | 0.78 | 1.00 |
| Requests with no results | 2 | 0 |
| Results breaking a hard filter | 0 | 0 |
| Explanations supported by their record (demo) | — | 18/18 |

Both reports are regenerated by the tests and fail the build if the checked-in copy is stale (`UPDATE_DISCOVERY_DOCS=1` rewrites them).

**Limits.**

- The catalog has 49 titles, and I labeled the evaluation set myself, the same person who wrote the mood tags and the lexicon. These scores are a regression check, not a benchmark, and the semantic ranker's lead is partly built in.
- One relation weight (neo-noir toward night-city) and the strong-match threshold were adjusted after reading these same outputs.
- "Meaning" is limited to the concept lexicon. A word outside it only matches literally, and vague words like "short" or "قصير" do not set a limit.
- The snapshot is dated (see `snapshotDate` in `catalog.json`). Re-run the build script to refresh it; the curated tags are not refreshed automatically.
- The interface text is in English; the reasons follow the request's language.

---

## Videos

Short animations of each feature, made in the design before 2.0 (made in [`motion/`](motion/README.md); click one for the full 60 fps MP4). The onboarding replays 01, 02 and 04 as live UI.

| Discover by mood | Strict limits |
|:---:|:---:|
| <a href="motion/out/01-hero.mp4"><img src="docs/videos/01-hero.gif" width="100%"></a> | <a href="motion/out/02-limits.mp4"><img src="docs/videos/02-limits.gif" width="100%"></a> |

| Arabic and English | Search → detail → watchlist |
|:---:|:---:|
| <a href="motion/out/03-languages.mp4"><img src="docs/videos/03-languages.gif" width="100%"></a> | <a href="motion/out/04-library.mp4"><img src="docs/videos/04-library.gif" width="100%"></a> |

| Neon Noir |
|:---:|
| <a href="motion/out/05-sting.mp4"><img src="docs/videos/05-sting.gif" width="50%"></a> |

---

## Tech Stack

| Layer | Technology | Version |
|---|---|---|
| Language | Kotlin | 2.0+ |
| UI | XML Layouts + ViewBinding | — |
| Architecture | MVVM + Clean Architecture | — |
| Navigation | Navigation Component (Single Activity) | 2.7+ |
| DI | Hilt | 2.51+ |
| Networking | Retrofit 2 + OkHttp 3 | 2.9 / 4.12 |
| JSON | Gson | 2.10 |
| Image Loading | Glide | 4.16 |
| Async | Kotlin Coroutines + Flow | 1.7+ |
| Local Storage | Room Database | 2.6+ |
| Preferences | DataStore (Preferences) | 1.1+ |
| Auth | Firebase Auth (Google via Credential Manager, Email) | 22+ |
| Onboarding | Jetpack Compose (in a `ComposeView`) | BOM 2024.12 |
| Product videos | HTML motion scenes → Playwright → ffmpeg (`motion/`) | — |
| Animations | Material container transforms, AndroidX springs, shared motion helpers (`common/motion`) | — |
| Blur | BlurView (Dimezis) | 2.0.3 |
| Paging | Paging 3 | 3.2+ |
| Fonts | Sofia Sans and Sofia Sans Extra Condensed (bundled TTF) | — |
| Mood discovery (RAG) | On-device retrieval over a bundled OMDb snapshot (bilingual concept lexicon, deterministic runtime/year filters), reasons built from each record and verified | — |

---

## Architecture

Neon Noir follows **Clean MVVM** with a strict one-way dependency rule — each layer only knows about the layer directly below it.

```text
Presentation  (Fragment + ViewModel)
      ↓
Domain       (UseCase + Model)
      ↓
Data         (Repository → Remote API + Local Room DB)
```

### Project Structure

```text
app/
├── data/
│   ├── remote/
│   │   ├── api/          OmdbApiService.kt
│   │   └── dto/          OmdbMovieDto.kt, OmdbSearchResponseDto.kt
│   ├── local/
│   │   ├── db/           AppDatabase.kt
│   │   ├── dao/          WatchlistDao.kt, HistoryDao.kt
│   │   └── entity/       WatchlistEntity.kt, HistoryEntity.kt
│   ├── repository/
│   │   ├── MovieRepository.kt         (interface)
│   │   └── MovieRepositoryImpl.kt     (implementation + in-memory cache)
│   ├── mapper/
│   │   └── MovieMapper.kt             (DTO → Domain)
│   └── discovery/        CatalogJsonParser.kt, DiscoveryRepository.kt (asset snapshot + in-memory index)
│
├── domain/
│   ├── model/            Movie.kt, SearchResult.kt
│   ├── discovery/        RAG mood discovery: QueryParser, ConceptLexicon, HardFilters,
│   │                     Rankers (semantic + keyword), Explanation (+ check), DiscoveryEngine
│   └── usecase/          GetMovieByIdUseCase, SearchMoviesUseCase,
│                         GetTrendingUseCase, AddToWatchlistUseCase,
│                         RemoveFromWatchlistUseCase, GetWatchlistUseCase,
│                         GetHistoryUseCase
│
├── presentation/
│   ├── onboarding/       OnboardingFragment (Compose): screen, scenes, motion helpers
│   ├── auth/             splash · signin · signup · forgot_password
│   ├── home/             HomeFragment + HomeViewModel
│   ├── search/           SearchFragment + SearchViewModel
│   ├── discover/         DiscoverFragment + DiscoverViewModel (mood discovery)
│   ├── detail/           DetailFragment + DetailViewModel
│   ├── library/          LibraryFragment + LibraryViewModel
│   ├── profile/          ProfileFragment + ProfileViewModel
│   └── common/
│       ├── motion/       Motion.kt, Transitions.kt (curves, springs, page moves)
│       ├── views/        NavDock, StarsView, Dials and other custom views
│       └── adapters/     ShelfAdapter, HeroPagerAdapter, GenreTileAdapter, CastAdapter, DiscoveryResultAdapter
│
├── di/                   NetworkModule, DatabaseModule,
│                         RepositoryModule, UseCaseModule
│ 
├── constants/            Editorial.kt 
├── util/                 Resource.kt, Extensions.kt, Constants.kt
└── MainActivity.kt       (Single Activity host)
```

---

## Navigation

`MainActivity` is the launcher (there is no launch video) and hosts a single `NavHostFragment`. On the first launch, while signed out, it starts on the onboarding; after that it opens Home. `nav_main` includes `nav_auth`, so the onboarding can open sign-up and sign-in without swapping graphs.

```text
nav_auth.xml
  splash ──► sign_in ──► sign_up
                    └──► forgot_password

nav_main.xml  (BottomNavigationView — 4 tabs, includes nav_auth)
  onboarding ──► Google ──► home
             ├──► sign_up / sign_in
             └──► home (browse without an account)
  home    ──► detail
  search  ──► detail
          └──► discover ──► detail
  library ──► detail
  profile ──► settings
```

---

## Getting Started

### Prerequisites

- Android Studio Hedgehog (2023.1.1) or newer
- JDK 17+
- A free [OMDB API key](https://www.omdbapi.com/apikey.aspx)
- A Firebase project with **Email/Password** and **Google Sign-In** enabled

### 1 — Clone the repository

```bash
git clone https://github.com/AhmadALSaffan/Neon-Nior.git
cd Neon-Nior
```

### 2 — Add secrets to `local.properties`

> ⚠️ **Never commit `local.properties`.** It is already listed in `.gitignore`.

```properties
# local.properties
OMDB_API_KEY=your_omdb_key_here
# Web client ID (client type 3) from Firebase → Authentication → Google; leave empty and the Google button explains it isn't set up
GOOGLE_WEB_CLIENT_ID=1234567890-xxxx.apps.googleusercontent.com
```

Two more optional keys, `OTP_EMAIL` and `OTP_EMAIL_PASSWORD` (a Gmail app password), let **debug** builds email a sign-up code. Release builds always leave them out, because anyone can unpack an APK, and skip the code page.

### 3 — Add Firebase config

1. Go to your [Firebase Console](https://console.firebase.google.com/) → Project settings → Download **`google-services.json`**
2. Place it in `app/google-services.json`
3. Enable **Email/Password** and **Google** sign-in methods under Authentication → Sign-in method
4. For Google: add your debug and release **SHA-1** under Project settings → Your apps, download `google-services.json` again, and copy the **Web client ID** into `GOOGLE_WEB_CLIENT_ID`

### 4 — Build & Run

```bash
./gradlew assembleDebug
```

Or press **▶ Run** in Android Studio.

---

## API — OMDB Integration

The app uses the [OMDB API](https://www.omdbapi.com/) for all movie data.

| Endpoint | Purpose |
|---|---|
| `?s={query}&page={n}` | Paginated title search |
| `?i={imdbId}&plot=full` | Full movie details by IMDb ID |
| `?t={title}&plot=short` | Movie details by exact title |

### Rate Limit Strategy (Free tier: 1,000 req/day)

- **In-memory cache** — `Map<String, Movie>` skips the network if a movie was already fetched this session
- **Room DB** — Watchlist items load from local DB first; no extra API call on revisit
- **Search debounce** — `Flow.debounce(400ms)` prevents firing on every keystroke
- **Paging 3** — Next page only fetched on scroll, not eagerly
- **Mood discovery** — Ranks a bundled snapshot on-device: zero OMDb calls per search. The snapshot script caches every response on disk and throttles requests, so a rebuild costs 0 requests unless new IDs are added

---

## Curated Content (`Editorial.kt`)

The Home screen is powered by a hardcoded editorial list of IMDb IDs — no backend required.

| Row | Titles |
|---|---|
| Hero | Blade Runner 2049 |
| Trending | Blade Runner 2049, Interstellar, Avengers: Endgame, The Matrix, The Dark Knight, Guardians of the Galaxy |
| Recently Added | Inception, Pulp Fiction, The Prestige, Fellowship of the Ring, Return of the King |
| Genre Tiles | SCI-FI · HORROR · DRAMA · ACTION · THRILLER · NEO-NOIR |
| Mood shelf (`DISCOVERY_IDS`) | 33 extra titles (Fargo, Wind River, The Thing, Collateral, Arrival…) indexed with every ID above for [mood discovery](#rag-grounded-itineraries) |

---

## Design System

| Token | Value |
|---|---|
| Base background `surface` | `#0A1013` |
| Card background `surface_container` | `#141E23` |
| Accent `primary` (neon orange) | `#FF6B3D` |
| Text on the accent `on_primary` | `#1C0A03` |
| Primary text `on_surface` | `#F2F4F1` |
| Secondary text `on_surface_variant` | `#9DADB2` |
| Screen horizontal padding | `20dp` |
| Section gap | `36dp` |
| Button height | `56dp` |

**Light:** `PosterLight` reads one colour from a poster and `AmbientView` casts it on the page behind it.

**Motion:** curves, durations and moves live in `Motion.kt` and `Transitions.kt`. Things arrive with a strong ease-out, gestures use springs, tabs fade through, deeper pages slide, and a tapped poster grows into its film page. Everything goes still when animations are turned off in system settings.

All TextViews use `@style/TextAppearance.NeonNoir.*` — never inline `textSize` or `fontFamily`.

---

## Contributing

Pull requests are welcome! For major changes, please open an issue first to discuss what you'd like to change.

1. Fork the repo
2. Create your feature branch: `git checkout -b feature/your-feature`
3. Commit your changes: `git commit -m "feat: add your feature"`
4. Push to the branch: `git push origin feature/your-feature`
5. Open a Pull Request

---

## License

```text
This is my project — any help, feedback, or contributions are more than welcome!
```

---

<div align="center">
  Built with ❤️ by <a href="https://github.com/AhmadALSaffan">Ahmad AlSaffan</a>
</div>
