# Neon Noir motion

Short product videos, made with the motion-broll engine (`motion/engine`, MIT, from the `motion-broll` skill) and Neon Noir's own brand layer (`motion/brand`). The onboarding pages replay clips 01, 02 and 04 as live Compose UI (`presentation/onboarding/OnboardingScenes.kt`).

| Folder | What's in it |
|---|---|
| `clips/` | One HTML fragment per video (the source you edit) |
| `brand/` | `build.py` (engine + the app's Manrope, palette and `{{img:…}}` embedding), `brand.css`, `brand.js` (wordmark, extra icons, typing helpers) |
| `inputs/` | Posters from the catalog snapshot (`app/src/main/assets/discovery/catalog.json`) |
| `dist/` | Built, self-contained pages; open one in a browser to preview it |
| `out/` | Rendered MP4s (1920×1080, 60 fps) and `posters/` |

| Clip | What it shows |
|---|---|
| `01-hero` | The Arabic user story typed into Discover by mood; four strong matches land with runtimes and IMDb IDs |
| `02-limits` | The `runtime < 120 min` filter: The Hateful Eight and Prisoners move under "Left out by your limits"; Collateral at exactly 120 min is left out |
| `03-languages` | The same request in English and Arabic returns the same four titles; the reason follows the language |
| `04-library` | Search → Wind River's detail → My List → the watchlist |
| `05-sting` | The Neon Noir wordmark |

## Build, check, render

From the repo root, in Git Bash:

```bash
export PATH="$(pwd)/motion/node_modules/ffmpeg-static:$PATH" NODE_PATH="$(pwd)/motion/node_modules"
python motion/brand/build.py motion/dist motion/clips/01-hero.html
node motion/engine/beats.js motion/dist/01-hero.html motion/work/01.png 1.5 4 6 11   # contact sheet
node motion/engine/render.js motion/dist/01-hero.html motion/out/01-hero.mp4 60
```

`npm install` in `motion/` restores Playwright and the bundled ffmpeg; then `npx playwright install chromium`.

## Rules

- 60 fps, 1920×1080.
- Brand only: Manrope (the app's Epilogue TTFs are empty files, so the app itself falls back to the system sans), surface `#0A0A0A`, containers `#121214`/`#18181A`, crimson `#D6263A`.
- No invented data: titles, runtimes, ratings, IMDb IDs and reasons come from the catalog snapshot and the app's real output (`docs/discovery/demo.md`).
