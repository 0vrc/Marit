# MariTime

Native Android app for exploring time and place on a world map, built for use at sea with no network. Scope is in `docs/product-requirements.md`. Don't add features outside it.

**Status (2026-12-16):** the theme, typeface and app ID are in place, with a start screen that shows device time and UTC. There is no map, search, GPS, offline data or Rust yet. The next task is 4.2 in the roadmap.

**Start here:** `docs/roadmap.md` for phases, spikes and decisions needed. `docs/architecture.md` and `docs/architecture-decisions/` for design. `docs/testing.md` for the status words to use in progress reports.

## Project facts

- One module, `:app`. The Kotlin package is `com.maritime.app`, but the application ID is `app.maritime.worldtime`. Use the application ID with `adb`. Entry point: `MainActivity.kt`. Theme: `ui/theme/`.
- `StartScreen.kt` stands in until the map exists. Replace it in Phase 5.
- Kotlin, Jetpack Compose and Material 3. Min SDK 26, target and compile SDK 37, Java 11 bytecode.
- Kotlin support is built into AGP, so there is no `kotlin-android` plugin. Don't add one.
- The Gradle daemon runs on JDK 25 (`gradle/gradle-daemon-jvm.properties`).
- Configuration cache, build cache and parallel builds are on. Build logic must stay compatible with the configuration cache.
- Release builds use R8, limited to `androidx`, `kotlin` and `kotlinx` by `packageScope` in `app/build.gradle.kts`. Keep rules go in `app/src/main/keepRules/`. No release signing is configured.

## Commands

PowerShell, from the project root. All verified on 2026-12-16.

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug   # standard check before calling work done
.\gradlew.bat assembleRelease                             # R8 build, unsigned APK
.\gradlew.bat testDebugUnitTest --tests "com.maritime.app.ExampleUnitTest"

# Need a running emulator or device
& "$env:LOCALAPPDATA\Android\Sdk\emulator\emulator.exe" -avd Pixel_8   # blocks; run in the background
.\gradlew.bat installDebug
.\gradlew.bat connectedDebugAndroidTest
.\gradlew.bat connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.maritime.app.ExampleInstrumentedTest"
```

- `adb` is not assumed to be on PATH; it is in `$env:LOCALAPPDATA\Android\Sdk\platform-tools`.
- `Pixel_8` runs API 37.2 with 16 KB memory pages, so any native library must support 16 KB alignment.
- Lint report: `app/build/reports/lint-results-debug.html`. The baseline is 7 warnings and 0 errors. Don't add new ones.

## Working rules

- Read the relevant code and Gradle setup before changing anything.
- Don't overwrite or delete working code without a reason tied to the task.
- Agree architectural changes and new features with the user first.
- Test UI changes on the emulator when it is available, not only by compiling.
- Update this file when a convention or technical decision is confirmed. Keep undecided items under "Open decisions".

## Confirmed direction

- Kotlin, Compose and Rust through UniFFI. MapLibre Native Android for the map.
- A bundled low-detail world map plus downloadable regions. Never bundle the detailed planet.
- Dark theme by default, with a separately designed "Light Instrument" theme. Dark does not follow the system setting. The light theme exists in code, but users cannot switch to it until Settings is built.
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

- The application ID can still change until the first upload to Google Play. The project does not own the domain `maritime.app`.
- Google Play account type, testers and a physical test phone (D4 in the roadmap).
- Spikes S1 to S6 in the roadmap are unanswered. Don't treat what they cover as proven.

## Known issues

Recorded during setup and deliberately not fixed yet.

- Several libraries are well behind the Compose BOM, notably `core-ktx`, `lifecycle` and `activity-compose`. Lint lists the available updates. The old `lifecycle` version also makes lint skip some of its lifecycle checks.
- `MainActivity` always uses light status bar icons. Make them follow the theme when users can switch to the light theme.
- `gradlew` is committed without its executable bit, so it needs `git update-index --chmod=+x gradlew` before any Linux or macOS CI.
