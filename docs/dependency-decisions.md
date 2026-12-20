# Dependency decisions

Versions come from Maven Central, Google Maven and crates.io on 2026-12-16. The rows marked installed are in the build. Phase 4 adds each of the others when it is first needed and records the version that passed.

## Android

| Dependency | Version | Why | Licence |
|---|---|---|---|
| Kotlin and Compose compiler plugin | 2.5.0, from 2.2.10. Installed | Current libraries build against newer Kotlin | Apache 2.0 |
| Compose BOM | 2026.12.00, from 2026.02.01. Installed | Current release. Needs compile SDK 37.1 or later, so the project compiles against 37.2 | Apache 2.0 |
| core-ktx, lifecycle, activity-compose | 1.20.0, 2.11.1, 1.13.1. Installed | Template versions are years old | Apache 2.0 |
| AndroidX JUnit, Espresso | 1.3.0, 3.7.0 | Needed for UI tests on recent Android | Apache 2.0 |
| `org.maplibre.gl:android-sdk-opengl` | 13.8.0 | Map rendering. Widest device support | BSD 2-Clause |
| OkHttp | 4.12.0 | MapLibre already ships it. We configure its request limit | Apache 2.0 |
| Navigation 3 | 1.2.2 | Compose-first navigation, stable. Not needed yet. Search and Compare are one level deep and take no arguments, so a saved flag and a back handler are enough | Apache 2.0 |
| Material 3 adaptive navigation suite | 1.5.0, from the Compose BOM. Installed | Bottom bar on narrow windows, side rail on wide ones | Apache 2.0 |
| lifecycle-viewmodel, lifecycle-runtime-compose | 2.11.1. Installed | `AppViewModel` and `collectAsStateWithLifecycle` | Apache 2.0 |
| Room 3 | 3.0.3 | Stable. A new project avoids a later migration from Room 2 | Apache 2.0 |
| KSP | 2.3.16 | Room requires it | Apache 2.0 |
| DataStore Preferences | 1.3.0 | Settings | Apache 2.0 |
| Coroutines | 1.11.0 | Async work | Apache 2.0 |
| `androidx.core.locationbutton` | 1.0.0-alpha01 | Play policy. The only alpha dependency | Apache 2.0 |
| IBM Plex Sans | Variable font, 537 KB | The app typeface, bundled so that it works offline. Licence text is in `app/src/main/assets/licenses/` | SIL OFL 1.1 |
| JNA | 5.19.1. Installed | UniFFI's Kotlin bindings call Rust through it | LGPL 2.1 or later, or Apache 2.0, at our choice. The licence list stores the Apache text |
| Material Icons shapes: map, bookmark, gps_fixed | Copied as vector drawables. Installed | Tab icons, without the large icons library | Apache 2.0 |

## Rust

| Crate | Version | Why | Licence |
|---|---|---|---|
| `uniffi` | 0.33.0 | Kotlin bindings | MPL 2.0 |
| `tzf-rs` | 2.3.1, without default features, with `bundled` | Coordinates to zone | MIT. Data is ODbL |
| `jiff` | 1.1.1 | Time zone rules and calendar arithmetic | MIT or Unlicense |
| `solar-positioning` | 0.8.0, with `std` and `jiff`. Installed. 0.8.1 is only faster and came out the day before | Sun and twilight times | MIT |
| `geographiclib-rs` | 0.2.7 | Distance and bearing on the ellipsoid | MIT |
| `thiserror` | 2.0.21 | Error types | MIT or Apache 2.0 |

`cargo-ndk` 4.1.2 is a build tool and does not ship in the app.

## Considered and rejected

| Dependency | Reason |
|---|---|
| `chrono` and `chrono-tz` | The specification lists both. `chrono-tz` embeds rules from mid 2025 or earlier and has no current release. `jiff` does the work of both. See ADR 0003 |
| `serde` | UniFFI passes typed records, so nothing needs serialising. Add it if that changes |
| `maplibre-compose` 0.21.0 | Pre-1.0. The app wraps the official `MapView` in one composable |
| Hilt or Koin | One hand-written container is enough for an app this size |
| Play services location | `LocationManager` gives GPS speed, course and accuracy without a proprietary library |
| WorkManager | MVP downloads run while the app is open. See ADR 0004 |
| `sunrise`, `spa`, `astro` | Fewer twilight features, or no release since 2024 and 2016 |
| Analytics, crash reporting and advertising SDKs | Privacy. Play Console reports crashes without an SDK |

## Licence duties

- Show OpenFreeMap, OpenMapTiles and OpenStreetMap credit on the map, reachable when collapsed.
- Credit GeoNames and timezone-boundary-builder on the licences screen. Until that exists, the search screen credits GeoNames and the map credits name the boundary data.
- Include licence texts for every bundled library and font.
- `tools/licences/build_licences.py` generates the list in `app/src/main/assets/licenses/libraries.txt` from the Gradle release classpath and the Rust crates (`tools/licences/README.md`). The Software licences screen shows it. Rerun it after every dependency change. The tables above are the reasons for each choice, not the licence record.
