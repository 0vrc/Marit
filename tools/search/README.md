# Offline place index

Builds `app/src/main/assets/search/places.db`, the SQLite file behind the search screen.

## Rerun

From the repo root. It needs only Python, with no extra packages.

```powershell
mkdir place-sources
python -I tools/search/build_index.py place-sources app/src/main/assets/search/places.db
python tools/search/test_build_index.py
```

The script downloads any source that is missing and stops if a hash differs. The Internet Archive sometimes answers 503.
Run the script again, and it keeps what it already has.

The same sources and SQLite version give the same bytes. SQLite 3.50.4 gives a SHA-256 that starts with `e35b7c92`.
Another version writes its own number into the file, so the hash changes but the data does not.

## Sources

| Source | Copy | Licence | Used for |
|---|---|---|---|
| GeoNames `cities5000` | 2026-12-05 | CC BY 4.0 | 70,139 cities and towns |
| GeoNames `countryInfo`, `admin1CodesASCII` | 2026-11-18, 2026-12-15 | CC BY 4.0 | Country and region names |
| NGA World Port Index | 2026-09-29 | Public domain | 3,807 ports |
| Natural Earth 5.1.2 | Git tag | Public domain | Country positions and names in other languages |

The first three come from dated Internet Archive copies. GeoNames changes its files every day, and the NGA site was down on
2026-12-16 and 2026-12-19.

To update, change the dates and hashes in `SOURCES`.

## What is in the file

- `place` has one row for each country, settlement and port. `score` is the population, or a value from the harbour size.
- `place_terms` is an FTS4 index of every name, without accents. Android's own SQLite has no FTS5.
- `fold` in the script and `foldForSearch` in the app must give the same result. Their tests share the same word pairs.
- Bouvet Island is left out, because no source gives its position. Abandoned and destroyed settlements are left out too.
