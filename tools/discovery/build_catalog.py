"""Builds the Neon Noir mood-discovery catalog snapshot.

Reads every curated IMDb ID from Editorial.kt, fetches each title once from OMDb
(disk-cached and throttled, so re-runs cost zero requests), merges the
hand-curated mood tags and writes app/src/main/assets/discovery/catalog.json.

The app never calls OMDb to search: it ranks this bundled snapshot on-device.

Usage (from the repo root):
    python tools/discovery/build_catalog.py            # uses OMDB_API_KEY from local.properties
    python tools/discovery/build_catalog.py --offline  # rebuild from the cache only
"""

import argparse
import json
import re
import sys
import time
import urllib.parse
import urllib.request
from datetime import date
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
EDITORIAL = ROOT / "app/src/main/java/com/neonnoir/constants/Editorial.kt"
TAGS = Path(__file__).with_name("mood_tags.json")
CACHE_DIR = Path(__file__).with_name(".omdb-cache")
OUT = ROOT / "app/src/main/assets/discovery/catalog.json"
THROTTLE_SECONDS = 0.25


def curated_ids():
    text = EDITORIAL.read_text(encoding="utf-8")
    seen, ids = set(), []
    for imdb_id in re.findall(r'"(tt\d{7,8})"', text):
        if imdb_id not in seen:
            seen.add(imdb_id)
            ids.append(imdb_id)
    return ids


def api_key():
    props = (ROOT / "local.properties").read_text(encoding="utf-8")
    match = re.search(r"^OMDB_API_KEY=(.+)$", props, re.MULTILINE)
    if not match or not match.group(1).strip():
        sys.exit("OMDB_API_KEY missing from local.properties")
    return match.group(1).strip()


def fetch(imdb_id, key, offline):
    cached = CACHE_DIR / f"{imdb_id}.json"
    if cached.exists():
        return json.loads(cached.read_text(encoding="utf-8")), False
    if offline:
        sys.exit(f"{imdb_id} is not cached and --offline was given")
    query = urllib.parse.urlencode({"i": imdb_id, "plot": "short", "apikey": key})
    with urllib.request.urlopen(f"https://www.omdbapi.com/?{query}", timeout=20) as resp:
        data = json.loads(resp.read().decode("utf-8"))
    if data.get("Response") != "True":
        sys.exit(f"OMDb error for {imdb_id}: {data.get('Error')}")
    CACHE_DIR.mkdir(exist_ok=True)
    cached.write_text(json.dumps(data, ensure_ascii=False, indent=1), encoding="utf-8")
    time.sleep(THROTTLE_SECONDS)
    return data, True


def runtime_minutes(raw):
    match = re.fullmatch(r"(\d+)\s*min", (raw or "").strip())
    return int(match.group(1)) if match else None


def clean(raw):
    return "" if raw in (None, "N/A") else raw


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--offline", action="store_true")
    args = parser.parse_args()

    ids = curated_ids()
    tags = json.loads(TAGS.read_text(encoding="utf-8"))["tags"]
    missing = [i for i in ids if i not in tags]
    extra = [i for i in tags if i not in ids]
    if missing or extra:
        sys.exit(f"mood_tags.json out of sync. missing={missing} extra={extra}")

    key = None if args.offline else api_key()
    records, fetched = [], 0
    for imdb_id in ids:
        data, was_fetched = fetch(imdb_id, key, args.offline)
        fetched += was_fetched
        records.append({
            "imdbId": imdb_id,
            "title": data["Title"],
            "year": data["Year"],
            "runtimeMinutes": runtime_minutes(data.get("Runtime")),
            "genres": [g.strip() for g in clean(data.get("Genre")).split(",") if g.strip()],
            "plot": clean(data.get("Plot")),
            "poster": clean(data.get("Poster")),
            "imdbRating": clean(data.get("imdbRating")),
            "moodTags": tags[imdb_id],
        })

    snapshot = {
        "snapshotDate": date.today().isoformat(),
        "source": "OMDb (www.omdbapi.com) by IMDb ID, plot=short; moodTags hand-curated in tools/discovery/mood_tags.json",
        "movies": records,
    }
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(snapshot, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"wrote {len(records)} records to {OUT.relative_to(ROOT)} ({fetched} OMDb requests)")


if __name__ == "__main__":
    main()
