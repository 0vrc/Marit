# Technical research

Research date: 2026-12-16. Every finding has a label.

- **Verified** means read from the linked primary source, or observed on this PC, on that date.
- **Secondary** means a search summary or third-party page reported it.
- **Unproven** means a spike in [roadmap.md](roadmap.md) must settle it.

## Verdict

The specified architecture is feasible. Kotlin, Compose, Rust through UniFFI, and MapLibre Native all have current releases that fit this project. Worldwide regional downloads are possible at no cost within published limits. Nothing found rules out the plan. Six questions need a spike because documentation alone cannot answer them.

## Development environment

| Item | State |
|---|---|
| Android Studio, SDK platform 37, build tools 36.0.0 | Verified, installed |
| NDK 30.0.16248370, CMake 4.1.2, `ANDROID_HOME`, `ANDROID_NDK_HOME` | Verified, installed and set |
| Gradle 9.6.0, AGP 9.5.3, JDK 25 | Verified, debug and release builds pass |
| Rust 1.100.1 with arm64, armv7 and x86_64 Android targets | Verified, installed |
| Emulator `Pixel_8`, API 37.2, 16 KB pages | Verified, boots and runs the app |
| `cargo-ndk` | Missing. Install in Phase 4 |
| An API 26 emulator image | Missing. Needed to test the minimum version |
| `pmtiles` command line tool | Missing. Needed to build the overview map. See spike S6 |
| Git remote and CI | Missing |
| Disk space | 50 GB free |

## Rust on Android

- **Verified.** UniFFI 0.33.0 shipped in November 2026 and generates Kotlin bindings that run on JNA ([changelog](https://github.com/mozilla/uniffi-rs/blob/main/CHANGELOG.md)).
- **Verified.** Kotlin option `java_8_compatible` replaces `disable_java_cleaner`. Without it the bindings need API 28.
- **Verified.** A JNI-based Kotlin generator exists and is marked experimental, "use at your own risk". Do not use it yet.
- **Verified.** UniFFI's [Gradle page](https://mozilla.github.io/uniffi-rs/latest/kotlin/gradle.html) uses `android.libraryVariants`. Google's [AGP roadmap](https://developer.android.com/build/releases/gradle-plugin-roadmap) replaces that API with `androidComponents`.
- **Unproven.** The full build chain of cargo-ndk, UniFFI and AGP 9.5 on Windows. Spike S3.

## Map rendering

- **Verified.** MapLibre Native Android 13.8.0 is the newest stable release on Maven Central. The changelog lists 13.8.1, which was not published when checked.
- **Verified.** `org.maplibre.gl:android-sdk` uses Vulkan since 13.0. `android-sdk-opengl` uses OpenGL ES. The OpenGL package is 15.9 MB and the Vulkan package is 18.8 MB, for all ABIs together.
- **Verified.** 13.8.0 fixes many Vulkan-specific rendering bugs. OpenGL ES 3.0 covers every API 26 device that MapLibre supports. This plan uses the OpenGL package.
- **Verified.** MapLibre reads local PMTiles files with `pmtiles://file://` and bundled ones with `pmtiles://asset://` ([PMTiles guide](https://maplibre.org/maplibre-native/android/examples/data/PMTiles/)).
- **Verified.** PMTiles sources cannot be used with MapLibre's offline region downloads. The same page says so.
- **Verified.** The default HTTP client allows 20 requests per host. `HttpRequestUtil.setOkHttpClient` accepts a replacement. The default User-Agent starts with the app's package name and version.
- **Verified.** `OfflineManager` has a default limit of 6,000 tiles, changed with `setOfflineMapboxTileCountLimit`.
- **Tested.** That limit does not apply to OpenFreeMap tiles. A region cannot use a style from `asset://` or `file://`, but one stored in the database with `putResourceWithUrl` works. See [spike S1](spikes/s1-offline-regions.md).

## Offline map data

[map-provider-evaluation.md](map-provider-evaluation.md) holds the comparison. The finding that shapes the plan is that OpenFreeMap's terms, updated 24 November 2026, allow in-app offline downloads within set limits.

## Time zones

- **Verified.** `tzf-rs` 2.3.1 embeds about 4 MB of boundary data built from timezone-boundary-builder. Its simplified borders stay within about 111 m of the originals. It includes a low-memory finder that upstream measures at about 6 MB of memory and a few microseconds for a border query ([README](https://github.com/ringsaturn/tzf-rs)).
- **Verified.** `get_tz_names` returns every zone at a point, which covers overlapping claims.
- **Verified.** The source project publishes ocean zones from `Etc/GMT+12` to `Etc/GMT-12` outside territorial waters ([README](https://github.com/evansiroky/timezone-boundary-builder)). The tzf-dist build commands reference the "with-oceans" data.
- **Unproven.** That the published crate returns those ocean zones. Spike S4.
- **Verified.** The newest IANA release is 2026f, dated 27 October 2026. It cancels Cuba's 1 November 2026 clock change ([NEWS](https://data.iana.org/time-zones/tzdb/NEWS)).
- **Verified.** `chrono-tz` 0.10.4 dates from 11 July 2025 and embeds its own copy of the rules, so it cannot contain that change.
- **Verified.** `jiff` 1.1.1 bundles 2026f, and can load Android's concatenated database with `TimeZoneDatabase::from_concatenated_path`.

## Sun calculations

- **Verified.** `solar-positioning` 0.8.0 implements the SPA algorithm, works with `jiff`, accepts custom horizons for each twilight, and reports days with no sunrise or sunset. Its authors test against JPL and USNO data ([README](https://github.com/klausbrunner/solarpositioning-rs)).
- **Verified.** Results can hold zero or several sunrises in one local day. The data model must allow both.

## Location and Play policy

- **Verified.** New apps must target API 36 or higher since 31 August 2026 ([target API requirements](https://developer.android.com/google/play/requirements/target-sdk)). The project targets 37.
- **Verified.** [Google's minimum scope policy](https://support.google.com/googleplay/android-developer/answer/17033915?hl=en) becomes mandatory on 27 January 2027, with 60-day extensions available. "Live tracking" is a listed use case for precise location.
- **Verified.** [The location button](https://developer.android.com/guide/topics/permissions/private-alternatives/location-button) has a Jetpack Compose library at `1.0.0-alpha01`. It falls back to the normal prompt on older versions.
- **Verified.** A location foreground service must continue a user-started action and stop when that action ends. Each type needs a Play declaration and a video.
- **Verified.** Location updates while the app is visible need no foreground service.

## Search data

- **Verified.** GeoNames is licensed CC BY 4.0. `cities5000` holds about 50,000 places in a 5.7 MB zip. `cities500` holds about 185,000 in 14 MB ([readme](https://download.geonames.org/export/dump/readme.txt)).
- **Secondary.** The NGA World Port Index is public domain. Sources disagree on the count, from about 2,950 to 3,800 ports. The NGA site returned an error when checked.
- **Verified.** The public Nominatim service forbids autocomplete and discourages use from apps ([policy](https://operations.osmfoundation.org/policies/nominatim/)). Offline search avoids the problem.

## Play packaging

- **Verified.** An app bundle allows far more than this app needs. Users on mobile data see a warning above 200 MB ([size limits](https://support.google.com/googleplay/android-developer/answer/9859372?hl=en)).
- **Secondary.** Organisation accounts are exempt from the 12-tester rule.
