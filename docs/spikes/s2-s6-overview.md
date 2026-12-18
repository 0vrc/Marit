# Spikes S2 and S6: the built-in world map

**S2 answer.** Yes. The bundled overview shows wherever detail is missing, online and offline, with no blank area or flicker at the edge of a saved region.

**S6 answer.** Yes, once the overview is cut down. The app is estimated at about 31 MB installed, against a budget of 60 MB. Spike S4 later added about 4.4 MB of zone boundaries, so about 36 MB. The overview is 6.4 MB, against a budget of 15 MB.

Run on 2026-12-18, on the `Pixel_8` emulator (API 37.2). The throwaway code and the two scripts are on the local branch `spike/s1-offline`, in `spike-tools/`.

## Building the overview

Source: OpenFreeMap's weekly planet file, `https://btrfs.openfreemap.com/areas/planet/20261214_190122_pt/tiles.pmtiles`, read with `pmtiles extract` and range requests.

| File | Zoom | Size |
|---|---|---|
| Planet extract, every layer | 0 to 5 | 60.4 MB |
| Planet extract, every layer | 0 to 6 | 117.1 MB |
| **Slimmed overview** | **0 to 5** | **6.4 MB** |
| Slimmed overview | 0 to 6 | 19.7 MB, over budget |

Where the space went at zoom 0 to 5, uncompressed: `place` 77.5%, because each place carries its name in about 70 languages. `park` 13.5%. Everything else 9%.

The slim script keeps these layers and fields only:

| Layer | Fields |
|---|---|
| `water` | `class` |
| `landcover` | `class`, `subclass` |
| `boundary` | `admin_level`, `maritime`, `disputed` |
| `place` | `name`, `name_en`, `class`, `rank`, `capital`, `iso_a2` |
| `water_name` | `name`, `name_en`, `class` |

Phase 5 task 5.3 turns this into the real build script. Keeping only two names limits labels to local and English names. Adding a language later costs space.

## S2 results

The test style drew the overview underneath and OpenFreeMap detail on top. A 64-tile region around Cebu was saved, and the cache was cleared.

| View | Offline | Online |
|---|---|---|
| World, zoom 2.5 | Overview with labels | Not checked |
| Philippines, zoom 5.5 | Overview with labels | Not checked |
| Cebu, zoom 8.5 | Overview plus the region's low-zoom tiles | Not checked |
| Edge of the region, zoom 12.5 | Detail meets overview with no gap | Not checked |
| Manila, zoom 10 to 11 | Overview only. Coarse coastline and **no labels** | Lower-zoom detail at 0.2 s, full detail at 0.8 s. No blank frame |

Screens were also captured 0.3 s after each move. None was blank.

## What this changes

- The overview stays at zoom 0 to 5.
- The style must keep overview labels on screen at higher zooms when detail is missing. In the spike they stopped at zoom 8, which left Manila unlabelled offline. Fix this in Phase 5. One option is to keep overview labels at every zoom and let symbol collision drop duplicates.
- Label fonts must be bundled. Offline labels in the spike only worked because the region download had fetched them.

## Size estimate for an arm64 phone

| Part | Installed | Source |
|---|---|---|
| MapLibre `libmaplibre.so` | 11.1 MB | Measured in the 13.8.0 AAR. 3.9 MB compressed |
| Overview | 6.4 MB | Measured |
| Place index, GeoNames `cities5000`, SQLite with FTS5 | 7.3 MB | Measured, 70,246 places. 3.5 MB compressed |
| Ports | Under 1 MB | Estimate. The World Port Index site was down when last checked |
| Label fonts, Noto Sans Regular and Italic | About 4 MB | Estimate. A region download fetched about 2 MB of ranges for one style |
| App code and resources | About 2 MB | Current release build 1.2 MB, plus MapLibre's Java code |
| **Total** | **About 31 MB** | Under the 60 MB budget |

Measure the real release bundle in Phase 5.
