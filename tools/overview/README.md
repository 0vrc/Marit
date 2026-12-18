# Overview map assets

Rebuilds `app/src/main/assets/map/`: the zoom 0 to 5 overview, the label glyphs and the two styles.

## Source

OpenFreeMap weekly planet `20261214_190122_pt` (the newest listed on 2026-12-19), read by range request:
`https://btrfs.openfreemap.com/areas/planet/20261214_190122_pt/tiles.pmtiles`. Never use OpenStreetMap Foundation servers.

## Rerun

From the repo root, in a Python venv with `mapbox-vector-tile`, `pmtiles`, `freetype-py`:

```powershell
pmtiles extract <planet url> extract.pmtiles --maxzoom=5
python -I tools/overview/build_overview.py extract.pmtiles app/src/main/assets/map/overview.pmtiles 5
python -I tools/overview/build_glyphs.py app/src/main/res/font/ibm_plex_sans.ttf app/src/main/assets/map/glyphs
python -I tools/overview/make_styles.py app/src/main/assets/map
```

The same extract gives the same bytes. Check with `sha256sum`. Run the scripts in an empty directory away from downloaded files.

## What the overview keeps

| Layer | Fields |
|---|---|
| `water` | `class` |
| `landcover` | `class`, `subclass` |
| `boundary` | `admin_level`, `maritime`, `disputed` |
| `place` | `name`, `name_en`, `class`, `rank`, `capital`, `iso_a2` |
| `water_name` | `name`, `name_en`, `class` |

Glyphs cover the ranges where IBM Plex Sans has a glyph. A label with a character in another range loses that label.
`build_glyphs.py` ports `build_pbf_glyphs` because that crate needs a C compiler to build.
