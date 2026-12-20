# MariTime

Native Android app for exploring time and place on a world map, built for use at sea with no network. Scope is in `docs/product-requirements.md`. Don't add features outside it.

**Status (2026-12-20):** the Rust engine resolves zones, offsets, transitions and local times against tzdb 2026f (5.1). The Map tab shows an offline MapLibre map with a centre crosshair, a point panel, zoom buttons, an offline chip, a locate button, and a Layers sheet for night shading and time zone borders (5.2 to 5.7). Places saves points from the map and lists them with live local times in groups (6.3, 6.4). Position shows the GPS fix, its zone, UTC, device time and an optional ship's time (7.1, 7.2). Search finds countries, settlements, ports, saved places and typed coordinates offline (6.1, 6.2). Online, the map adds OpenFreeMap detail from zoom 6. Compare shows the saved places on one 24-hour scale (6.5), which completes Phase 6. The map panel shows a daylight bar with sunrise, sunset, solar noon and twilight, which completes Phase 8. Offline areas can be chosen, downloaded, paused, resumed and deleted with the space they take (9.1 to 9.4), which completes Phase 9. Settings holds the theme, clock and coordinate formats, the online map switch, the data credits and "Delete all my data" (10.1). A one-screen welcome shows once (10.2). Search keeps the last 20 picks. Position shows speed, course and movement state (7.3), still unchecked on a real route. Motion and haptics are in (10.3), and every screen was seen at 320 dp, on a tablet and in landscape (10.4). Settings also lists the software licences, and the privacy policy is public at https://0vrc.github.io/marit-privacy/ (11.4). Next are the TalkBack pass (10.5) and the checks that need a real phone.

**Start here:** `docs/roadmap.md` for phases, spikes and decisions needed. `docs/architecture.md` and `docs/architecture-decisions/` for design. `docs/testing.md` for the status words to use in progress reports.

## Project facts

- The app's name for users is "Marit" (`app_name`, decided 2026-12-20). "MariTime" stays as the project name in code, log tags and folders. Never show it to users.
- The GitHub repo `0vrc/Marit` is public, by the user's choice (2026-12-20). Never commit anything private.
- `docs/privacy-policy.md` is the source of the public page, which is `index.md` in the repo `0vrc/marit-privacy`. After a change, update both and the date. The policy must match what the app does.
- Modules: `:app` and `:engine` (ADR 0001 adds `:designsystem` later). The Kotlin package is `com.maritime.app`, but the application ID is `app.marit.worldtime` (changed from `app.maritime.worldtime` on 2026-12-20). Use the application ID with `adb`. Entry point: `MainActivity.kt`. Theme: `ui/theme/`.
- The map lives in `map/`. `MapHost.kt` wraps `MapView`, `MapViewModel.kt` throttles zone lookups to ten a second and keeps the camera in `SavedStateHandle`, and `PointPanel.kt` shows the point. The map stays composed under the other tabs so the camera survives.
- MapLibre (`android-sdk-opengl` 13.8.0) needs OpenGL ES 3, so the manifest requires it. Its 11 MB native library loads off the main thread before the map is created. Loading it on the main thread doubled cold start, from about 300 ms to about 620 ms on `API_26`.
- The only network use is map tiles from OpenFreeMap. MapLibre logs every tile address by default, which tells what area the user looks at, so `MapHost` turns that log off. Keep it off. `AndroidManifest.xml` removes MapLibre's `ACCESS_WIFI_STATE`, keeps `ACCESS_NETWORK_STATE` for the offline chip and declares coarse and fine location for Position. It never asks for background location. Its lint rule `LogNotTimber` is disabled because the project uses `android.util.Log`.
- Map data, label glyphs and both styles are in `app/src/main/assets/map/`. `tools/overview/` rebuilds them from OpenFreeMap's planet file, and a rebuild gives the same bytes. Never edit them by hand.
- `shell/AppShell.kt` holds the three destinations in a `NavigationSuiteScaffold`: a bottom bar, or a side rail from 600 dp wide. Back from Places or Position returns to Map. The selected tab is `rememberSaveable`. Navigation 3 is not added. Search (an overlay) and Compare (inside the Places tab) are one level deep without arguments, so each is a `rememberSaveable` flag and a `BackHandler` in `AppShell`. Add Navigation 3 with the first screen that takes arguments or opens another one.
- `shell/AppViewModel.kt` loads the engine off the main thread. If it fails, `MariTimeApp` shows a blocking error screen with the reason.
- Logging uses `android.util.Log` with the tag `MariTime`. Never log coordinates, place names or zones derived from the user's position in release builds (`docs/privacy.md`). Guard such logs with `BuildConfig.DEBUG`, and turn on `buildFeatures.buildConfig` the first time one is needed.
- Rust lives in `rust/`: `maritime-core` holds the logic and has no UniFFI types, and `maritime-ffi` only exports it. `:engine`'s `cargoBuild` task runs cargo-ndk and UniFFI, and the generated Kotlin (package `com.maritime.engine`) and `.so` files go to `engine/build/rust/`. Never commit or edit generated code. Gradle needs `cargo` on PATH. A clean build compiles Rust for about 7 minutes; later builds skip it unless `rust/` changed.
- `sun_day` gives sun times for one local day. Its tests hold US Naval Observatory times, so after any `solar-positioning` update run `cargo test`. A day can hold no, one or several sunrises; never assume one. The panel is `map/SunSection.kt`; it formats each time with the offset in force at that time, because clocks can change that day.
- The first zone lookup loads about 4 MB of boundary data, which takes 0.1 to 0.2 s. Never call the engine on the main thread.
- `abiFilters` in `app/build.gradle.kts` keeps `arm64-v8a` and `x86_64`, because JNA ships eight CPU types.
- `ndkVersion` in `app/build.gradle.kts` must name the installed NDK, the same one as `ANDROID_NDK_HOME`. Without it the plugin packages the native libraries with their symbol tables and only prints a warning.
- Kotlin, Jetpack Compose and Material 3. Min SDK 26, target SDK 37, compile SDK 37.2, Java 11 bytecode. Compose 1.13 needs compile SDK 37.1 or later.
- Kotlin support is built into AGP, so there is no `kotlin-android` plugin. Don't add one. The Kotlin version comes from the `kotlin` entry in the version catalog, through the Compose compiler plugin.
- The Gradle daemon runs on JDK 25 (`gradle/gradle-daemon-jvm.properties`).
- Configuration cache, build cache and parallel builds are on. Build logic must stay compatible with the configuration cache.
- Release builds use R8, limited to `androidx`, `kotlin` and `kotlinx` by `packageScope` in `app/build.gradle.kts`. Keep rules go in `app/src/main/keepRules/`. No release signing is configured.
- Launch every release build on the `API_26` emulator as well as `Pixel_8`. R8 once produced a release that crashed only on Android 8 (`docs/spikes/s3-rust-bridge.md`). To install an unsigned release for testing, sign a copy with the debug key using `apksigner`.
- `app/src/main/baseline-prof.txt` lists the code that Android precompiles for launch. It made cold start 15 to 23% faster on `API_26` once compiled, and changes nothing right after a manual install. Never edit it by hand. `tools/startup-profile/record.py` rebuilds it on `API_26` in about 2 minutes; run it after large UI changes or library updates. `-Punshrunk` turns R8 off and exists only for that script.
- Spike code lives on local branches (`spike/s1-offline`, `spike/s3-s4-engine`, `spike/s5-location`), never on `main`.
- Position lives in `position/`. `PlatformLocationSource` uses `LocationManagerCompat` with the GPS provider, never Play services. Remove updates with `LocationManagerCompat.removeUpdates`: below API 30 the compat library registers a wrapper, so `LocationManager.removeUpdates` leaves the listener running. Ship's time is stored with DataStore Preferences. The map's locate button is `locationbutton-compose`, which needs `USE_LOCATION_BUTTON` in the manifest.
- The overview tiles stop at zoom 5 and MapLibre overzooms them. Detail tiles cover zoom 6 to 14. `DetailCover` collects the detail tiles that have loaded, and `MapHost` paints land colour under them (layer `detail-cover`), because the coarse overview coast would show around the detailed one. `DetailCover` also keeps every loaded tile, which decides whether the offline chip says "no detail here". The PMTiles metadata must say `maxzoom 5`: with the planet's 14 the map went blank past zoom 5.
- `zones.pmtiles` holds the time zone borders, built from the same `tzf-rs` polygons the engine looks up. Rebuild it with every `tzf-rs` update (`tools/overview/README.md`). Its three layers are in the style files, hidden until the user turns them on in `map/MapLayers.kt`. MapLibre's credits dialog lists only links, so a source's `attribution` must be an `<a>` in the PMTiles metadata.
- The welcome is in `onboarding/`. `MainActivity` shows it until `welcome_seen` is stored. Its tests and `record.py` tap "Start".
- Speed, course and movement state come from `MovementTracker` in `position/Movement.kt`. Some fixes carry no speed, so the last answer stands for 10 seconds. The API 26 emulator sends such pairs by itself and ignores `geo nmea`, so it always reads 9.7 kn.
- Camera moves go through `moveOrAnimate` in `MapHost`, because MapLibre ignores Android's animation setting. `ZoneTicker` limits zone ticks to two a second. Never animate the panel's height: it resizes the map on every frame.
- List screens use `Modifier.listWidth()` (`ui/ScreenTitle.kt`), at most 640 dp wide and centred.
- `tools/licences/build_licences.py` writes `assets/licenses/libraries.txt`. Rerun it after every dependency change and never edit the file by hand.
- Search lives in `search/`. `assets/search/places.db` comes from `tools/search/build_index.py`; never edit it by hand. It uses FTS4, because Android's own SQLite has no FTS5. `foldForSearch` in Kotlin and `fold` in the script must give the same result, and their tests share the same word pairs. `parseCoordinates` refuses anything that could be read two ways; keep it that way.
- GeoNames is CC BY 4.0. Its credit is under Data and credits in Settings, with those of the other data. Update that screen (`credits_*` strings) when a data source or the tzdb version changes.
- Settings live in `settings/`. `LocalAppSettings` gives them to every screen. Read the clock format with `use24Hour()` and pass `LocalAppSettings.current.coordinates` to `formatLatitude` and `formatLongitude`; never ask Android for the clock format in a screen.
- With the online map off, `MapHttp.allowRequests` tells MapLibre it is offline (`MapLibre.setConnected(false)`) and an interceptor blocks whatever still comes. Both are needed: MapLibre never asks again for a tile that failed while it believed it was online. Requests are blocked until the setting has been read. A test that uses `MapHttp.client` must call `MapHttp.allowRequests(true)` first.
- "Delete all my data" is `ActivityManager.clearApplicationUserData`, which also ends the process, so device tests cannot call it.
- Offline regions live in `regions/`. `RegionTiles.kt` holds OpenFreeMap's limits, counts tiles exactly and estimates the size as a range. `AreaPicker.kt` is a fixed frame over a north-up map plus three detail levels, and `regionInFrame` turns the camera into an area. Its panel has a fixed height on purpose. `MapLibreTileCountTest` compares the count with MapLibre's own, without network. MapLibre refuses an area that crosses the 180° meridian, so save it as two regions. `tools/regions/measure_tile_sizes.py` rebuilds the tile sizes; it reads only the planet file's index.
- `MapLibreAreas.kt` runs the downloads. MapLibre's region list with JSON metadata is the only record; don't add a Room table for it. MapLibre stores tiles 64 at a time and drops unstored ones on a pause, so `DownloadCount` counts arrivals and the cache in `MapHttp` (`map/MapLibreSetup.kt`) keeps them. After a stop its queue of 20 requests can still arrive, which is why the limit is 45 MB. A restart never downloads by itself.
- Clearing MapLibre's cache also removes the download style and leaves tiles in the map's memory. So `resume` stores the style every time, and `cacheClears` gives `MapScreen` a new `MapHost`.
- Test downloads with more than 64 tiles; smaller ones hide the batching. `MapLibreAreasTest` uses made-up tiles, needs the device's network switched on, and deletes every saved area on the device.
- `okhttp` in the version catalog must match the version MapLibre asks for.
- DataStore allows one instance per file, so every setting shares the one in `MariTimeApplication`. Recent searches are one value in it, not a table.
- Saved places live in `places/`. Room 3 (`androidx.room3`, KSP) stores them in `maritime.db`, created lazily by `MariTimeApplication`; the `room3 { schemaDirectory(...) }` block in `app/build.gradle.kts` exports schemas to `app/schemas/`, which are committed. Room 3 needs an explicit driver (`AndroidSQLiteDriver`). `PlacesViewModel` takes a `PlacesStore` so tests can fake storage. Local times on the Places tab come from the engine's `zone_snapshot`, cached until `validUntil`, never from `java.time` zone rules.

## Commands

PowerShell, from the project root. Verified on 2026-12-16; `scripts/check.ps1` on 2026-12-19.

```powershell
.\scripts\check.ps1                                        # every check; fails when any test fails. Uninstalls the app from the connected device
.\scripts\check.ps1 -NoDevice                              # without instrumented tests and the release launch
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug   # quick check while working
.\gradlew.bat assembleRelease                             # R8 build, unsigned APK
.\gradlew.bat testDebugUnitTest --tests "com.maritime.app.ExampleUnitTest"
cargo test --manifest-path rust/Cargo.toml                 # Rust unit tests on this PC

# Need a running emulator or device
& "$env:LOCALAPPDATA\Android\Sdk\emulator\emulator.exe" -avd Pixel_8   # blocks; run in the background
& "$env:LOCALAPPDATA\Android\Sdk\emulator\emulator.exe" -avd API_26 -feature GLESDynamicVersion -gpu host   # oldest supported Android. Without these flags it offers only OpenGL ES 2 and the map crashes
.\gradlew.bat installDebug
.\gradlew.bat connectedDebugAndroidTest                  # runs :app and :engine tests
.\gradlew.bat :engine:connectedDebugAndroidTest          # engine only; leaves the app and its data alone
.\gradlew.bat connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.maritime.app.ExampleInstrumentedTest"
```

- To test offline on `API_26`, run `adb root`, then `adb shell svc wifi disable` and `svc data disable`. The shell user cannot. Turn both back on and run `adb unroot` afterwards.
- Time cold starts only on a freshly started emulator. After hours of use the `API_26` emulator read 1.8 s for a build that reads 0.36 s after a restart, and `adb reboot` alone did not help. `.audit/mapready.sh` is local and not committed.
- `adb` is not assumed to be on PATH; it is in `$env:LOCALAPPDATA\Android\Sdk\platform-tools`.
- `Pixel_8` runs API 37.2 with 16 KB memory pages, so any native library must support 16 KB alignment.
- Test phone: realme 8 (RMX3085), Android 13 (API 33), arm64, 4 KB pages, connected by USB. With both connected, pick one by setting `$env:ANDROID_SERIAL`.
- This PC has 16 GB of RAM. The emulator takes about 4 GB, and with Android Studio open, Gradle has crashed for lack of memory. If that happens, rerun once the emulator has finished starting.
- Read the test results in `*/build/outputs/androidTest-results/`, not only Gradle's exit code. Once, when the engine's test process crashed before any test ran, `connectedDebugAndroidTest` still exited 0.
- `connectedDebugAndroidTest` uninstalls the app when it finishes. Run `installDebug` afterwards, as a separate command, to keep the app on the device. In one command together they clash, and API 26 refuses the second install. After `installDebugAndroidTest`, the next connected run on API 26 also refuses the install and runs 0 tests. Run it again.
- Emulators: `Pixel_8` (API 37.2) and `API_26` (Android 8.0, x86_64, Google APIs). Run one at a time, because of memory.
- Rust 1.100.1 with the `aarch64-linux-android` and `x86_64-linux-android` targets, and `cargo-ndk` 4.1.2, are installed. The NDK is 30.0.16248370 (`ANDROID_NDK_HOME`).
- `pmtiles` 1.31.2 is at `$env:LOCALAPPDATA\Programs\pmtiles\pmtiles.exe`, not on PATH.
- Lint reports: `app/build/reports/lint-results-debug.html` and `engine/build/reports/lint-results-debug.html`. The baseline is 1 warning (`RedundantLabel`) in `:app`, none in `:engine`, and 0 errors. Don't add new ones.

## Working rules

- Read the relevant code and Gradle setup before changing anything.
- Don't overwrite or delete working code without a reason tied to the task.
- Agree architectural changes and new features with the user first.
- Test UI changes on the emulator when it is available, not only by compiling.
- Update this file when a convention or technical decision is confirmed. Keep undecided items under "Open decisions".

## Confirmed direction

- Kotlin, Compose and Rust through UniFFI. MapLibre Native Android for the map.
- A bundled low-detail world map plus downloadable regions. Never bundle the detailed planet.
- Dark theme by default, with a separately designed "Light Instrument" theme. Dark does not follow the system setting. Users choose dark, light or the same as the phone in Settings.
- Three destinations: Map, Places and Position. A clock is a saved place, so there is no separate Clock tab.
- The user delegated design and technical choices on 2026-12-16. Make reasonable choices and report them. Still ask before anything costly, public or irreversible.
- AIS is future scope. No accounts, ads, analytics or subscriptions.
- Nothing is published without the user's explicit approval.

## Conventions

**Dependencies**
- Versions live only in `gradle/libs.versions.toml`. Compose library versions come from the BOM.
- Add a library only when a feature needs it.

**Structure**
- Package by feature inside `:app`. The plan proposes adding only `:designsystem` and `:engine`, plus a `rust/` workspace (ADR 0001).
- Each screen gets a `ViewModel` exposing immutable UI state through `StateFlow`, with explicit loading, error and content states. Introduce this with the first real screen.

**Compose**
- Follow the official Kotlin style. UI is Compose only, with no XML layouts.
- Composables take `modifier: Modifier = Modifier` and hoist their state.
- User-visible text goes in `strings.xml`. Colours and type come from `MaterialTheme`, and map colours from `MaterialTheme.mapColors`. Never write a colour value in a screen.
- Orange (`primary`) is for the crosshair, the current tab and actions only. The reasons are in `docs/design-system.md`.
- Layouts adapt to window size. Activities are edge-to-edge, so apply insets.

**Accessibility**
- Give meaningful content descriptions, touch targets of at least 48 dp, and support for large font scales.
- Never convey meaning by colour alone.

**Time**
- Use `java.time`; min SDK 26 supports it without desugaring.
- Store instants in UTC and zones as IANA IDs such as `Asia/Manila`. Never store a fixed offset as a zone, because DST and zone rules change. The one exception is a ship's operational time, which the user may set as a fixed offset.
- Inject `Clock` instead of calling `now()` directly, so time logic can be tested.

**Map**
- The centre crosshair is the selected point. Hover is an extra for mouse and stylus.
- Never use OpenStreetMap Foundation tile servers for downloads. Provider limits are in `docs/map-provider-evaluation.md`.

## Open decisions

- The application ID can still change until the first upload to Google Play. The project does not own the domain `marit.app`.
- Google Play account type and testers (D4 in the roadmap). The user will pay for the developer account once the app is finished.
- Spikes S1 to S6 have all passed (results in `docs/spikes/`). S1's one-week check is due on 2026-12-25, using the region saved on the `Pixel_8` emulator by the app with the old ID `app.maritime.worldtime`. Never uninstall that one before then. Until then, don't run `scripts/check.ps1` or `connectedDebugAndroidTest` on `Pixel_8`, because they uninstall the app and delete that region. Use `API_26`, or `:engine:connectedDebugAndroidTest`. A byte copy of its database is in the session scratchpad, but don't rely on it.

## Known issues

Recorded during setup and deliberately not fixed yet.

- The launch background is dark in the light theme too, because Android draws it before the app can read the setting.
- On Windows, DataStore cannot replace its file, so a unit test can write to one only once.
- `gradlew` is committed without its executable bit, so it needs `git update-index --chmod=+x gradlew` before any Linux or macOS CI.
