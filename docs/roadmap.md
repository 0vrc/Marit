# MariTime roadmap

**Status on 2026-12-16.** Phases 0 to 2 are documented. In Phase 3, the colours and typeface are chosen and in the app. In Phase 4, tasks 4.1 to 4.3 are done. The app shows a start screen with the device time and UTC. **There is no map, search, GPS or offline feature yet.**

Phases 0 to 5 follow the numbering in your specification. Phases 6 to 12 order the remaining sections. Sizes are relative: S, M, L.

## Decisions

On 2026-12-16 you handed over the app ID, the colours and anything else that could be improved. D1 to D3 were settled on that basis. You can still change them.

| # | Decision | Outcome | Blocks |
|---|---|---|---|
| D1 | App name and application ID | Settled 2026-12-20. `app.marit.worldtime`, name Marit. Permanent only after the first upload to Play | Nothing |
| D2 | Colours and typeface | Settled. New palette and IBM Plex Sans, in [design-system.md](design-system.md) | Nothing |
| D3 | Launch with free map downloads limited to 3,000 tiles and 50 MB each | Settled. Accept, and add hosted country packs if users ask | Nothing |
| D4 | Play account type and testers. The phone is settled: a realme 8 on Android 13 | **Open. Needs you** | Phases 7, 11 and 12 |

## Dependency graph

```mermaid
flowchart LR
  P0["0 to 2 Documents"] --> G1{"Your review"}
  G1 --> P3["3 Design prototypes"]
  G1 --> P4["4 Foundation and spikes"]
  P3 --> P5["5 World map"]
  P4 --> P5
  P5 --> P6["6 Search and places"]
  P5 --> P7["7 Position"]
  P5 --> P8["8 Sun"]
  P5 --> P9["9 Offline regions"]
  P6 --> P10["10 Settings and polish"]
  P7 --> P10
  P8 --> P10
  P9 --> P10
  P10 --> P11["11 Hardening"]
  P11 --> P12["12 Release"]
```

Phases 6 to 9 do not depend on each other. Do them in the order shown unless a spike changes the risk.

## Phase 0: Product discovery. Documented

[Vision](product-vision.md), [requirements](product-requirements.md), [scope](scope.md), [risks](risks.md).

## Phase 1: Research and feasibility. Documented, spikes open

[Research](technical-research.md), [dependencies](dependency-decisions.md), [map providers](map-provider-evaluation.md), [API limits](api-limitations.md). The spikes run in Phase 4 because they need code.

## Phase 2: Architecture. Documented

[Architecture](architecture.md), [data flow](data-flow.md), [database](database-schema.md), [offline maps](offline-architecture.md), [decision records](architecture-decisions/README.md).

**Gate 1.** Passed on 2026-12-16, when you handed over D1 to D3.

## Phase 3: Design. Colours and typeface done, layouts open

[Design system](design-system.md), [screens](ui-specification.md), [interaction](interaction-guidelines.md).

| Task | Size | Done when |
|---|---|---|
| 3.1 Compare three typefaces with real clock and coordinate samples | S | Done. Compared in a browser, then checked on the emulator. Not yet checked on a phone |
| 3.2 Prototype the map screen, panel and hour scale, in two or three layouts. One layout is drawn so far | M | One is chosen. The hour scale is kept or dropped |
| 3.3 Build tokens, type and the first components in `:designsystem` | M | Screenshots exist for both themes and 200% text. Tokens and type are done, in `:app` for now |

Task 3.3 needs task 4.2.

**Gate 2.** You approve the look before the full interface is built.

## Phase 4: Foundation and spikes

| Task | Size | Depends on | Done when |
|---|---|---|---|
| 4.1 Set the application ID and name in one place | S | D1 | Done. Installed and tested under the new ID |
| 4.2 Upgrade Kotlin, Compose and AndroidX. Nothing else in the change | S | None | Done 2026-12-18. Tests pass on API 37.2 and on a phone with API 33 |
| 4.3 Install `cargo-ndk`, the `pmtiles` tool and an API 26 emulator | S | Your go-ahead | Done 2026-12-18. All three run. The app passes its tests on API 26 |
| 4.4 Spikes S1 to S6 | L | 4.2, 4.3 | Each has a written answer. **Done 2026-12-19,** [results](spikes/) |
| 4.5 Rust workspace and `:engine` with one real function | M | S3 | A test calls Rust from Kotlin on API 26 and API 37, also in release. **Done 2026-12-19.** `resolve_zone`, 5 tests on each API level, release warm-up checked on both |
| 4.6 App shell with three destinations, logging and an error screen | M | 4.2 | Navigation tests pass. **Done 2026-12-19.** 6 shell tests on API 26 and API 37. Navigation 3 waits for the first sub-screen |
| 4.7 One command that runs every check. CI if you want a private remote | S | 4.5 | It fails when a test fails. **Done 2026-12-19.** `scripts/check.ps1`, shown to fail on a broken Rust test and a broken UI test. No CI yet: GitHub Actions minutes on a private repository are your decision |

### Spikes

Spike code is thrown away. The answer goes into the matching decision record.

| ID | Question | Pass | If it fails |
|---|---|---|---|
| S1 | Can `OfflineManager` save an area from the stable address with our bundled style, inside the provider's limits? | Renders in airplane mode after a restart, and again a week later. At most 4 connections. Deleting frees space | Write our own small tile downloader into an MBTiles file. **Passed 2026-12-18 with one workaround, week check due 2026-12-25.** [Result](spikes/s1-offline-regions.md) |
| S2 | Does the overview show through where detail is missing? | No blank area and no flicker at region edges, online and offline | Switch layers by camera position and saved bounds. **Passed 2026-12-18.** [Result](spikes/s2-s6-overview.md) |
| S3 | Do UniFFI, cargo-ndk and AGP 9.5 build together on Windows? | Clean and incremental builds work. Runs on API 26, API 37 and in release. 16 KB aligned | Try the Gobley plugin, then hand-written JNI. **Passed 2026-12-18.** [Result](spikes/s3-rust-bridge.md) |
| S4 | Are zone results right on Android? | Ocean zones appear. Every zone name resolves. The newer rules are chosen | Build boundary data with oceans ourselves, or compute nautical zones from longitude. **Passed 2026-12-19.** [Result](spikes/s4-time-zones.md) |
| S5 | Does the location button work and suit the design? | Grants a fix on API 37 and falls back on API 26 | Target API 36. **Passed 2026-12-19.** [Result](spikes/s5-location-button.md) |
| S6 | How large are the overview, label fonts, place index and typical regions? | The app fits 60 MB, and the overview fits 15 MB | Lower the zoom, or trim languages. **Passed 2026-12-18. About 31 MB, overview 6.4 MB at zoom 0 to 5.** [Result](spikes/s2-s6-overview.md) |

S1 and S2 matter most, because the offline design rests on them. Run them first. The week-long check in S1 can finish during Phase 5.

**Milestone M1.** An installable app that runs real Rust code on both emulators. **Reached 2026-12-19.**

## Phase 5: Interactive world map

| Task | Size | Requirements | Done when |
|---|---|---|---|
| 5.1 Time zone engine with all reference cases | M | TIME-1, 2, 4, 5 | Done 2026-12-19. 27 Rust tests against tzdb 2026f, 7 engine tests on API 26 |
| 5.2 Map host, gestures, compass, lifecycle | M | MAP-1 | Done 2026-12-19. Rotation and tab changes seen on API 26. Theme change not seen, because users cannot switch theme yet |
| 5.3 Overview data, dark and light styles | L | MAP-6, OFF-1 | Done 2026-12-19. The app has no INTERNET permission and shows a labelled dark map on API 26. The light style loads in a test but has not been looked at |
| 5.4 Crosshair, tap, long press | M | MAP-2, 3 | Done 2026-12-19. Unit tests cover the lookup rate and the last position. Tap seen on API 26 |
| 5.5 Point panel with every zone state | M | MAP-4, 5, TIME-3 | Done 2026-12-19. Seven panel tests on API 26, including double text size |
| 5.6 Offline chip and network handling | S | OFF-5, 6 | Done 2026-12-19. On API 26 the chip appeared with wifi and data off and went away when they returned, and the camera did not move |
| 5.7 Day and night overlay, then zone boundaries | M | MAP-7, 9 | Done 2026-12-19. The night overlay draws from a NOAA solar position; unit tests check the subsolar point at both solstices and the equinox within 0.1°. Not compared with a published map image. Zone borders come from the engine's own polygons, so they match the panel. Both are switched in the Layers sheet, and the choice survived a force-stop on API 26 |

**Milestone M2.** Anyone can point at a place and read its time, online or offline.

## Phase 6: Search and places

| Task | Size | Requirements | Done when |
|---|---|---|---|
| 6.1 Build the place index and its script | M | SRCH-1 | Done 2026-12-19. 74,195 places, 13 MB, or 6.6 MB in the APK. Two builds gave the same SHA-256. The sources are dated copies with checked hashes |
| 6.2 Search screen and coordinate entry | M | SRCH-1, 2, POS-4 | Done 2026-12-19. Device tests on API 26 cover accents, other scripts, partial names and old names. Unit tests cover the three formats and refuse unclear ones. Recent searches followed on 2026-12-20 |
| 6.3 Database, saved places, groups, map markers | M | CLK-3, MAP-8 | Done 2026-12-19. Room 3; places and groups survived force-stop on API 26. Places are saved from the map panel, also after a search |
| 6.4 Local times on the Places screen, with one ticker | M | CLK-1 | Done 2026-12-19 with one ticker per screen. Seen with 7 places on API 26; 50 not tried |
| 6.5 Compare view | S | CLK-2 | Done 2026-12-20. Unit tests place midnight for Kolkata, Kathmandu, St John's and Chatham to the quarter hour, and cover a clock change inside the 24 hours. Seen with 4 places on API 26 |

**Milestone M3.** A complete offline world clock.

## Phase 7: Position

| Task | Size | Requirements | Done when |
|---|---|---|---|
| 7.1 Permission flow and location button | M | POS-1, 5 | Done 2026-12-19 on API 26. Scenarios 5 and 6 pass. The denied screen opens the search for manual entry. `dumpsys location` showed the GPS listener only while Position was open and in front. The API 37 system button sheet not seen |
| 7.2 Position screen and operational time | M | POS-1, 4, TIME-6 | Done 2026-12-19. Every state has a unit test; ship's time persisted across a restart on API 26 |
| 7.3 Speed, course and movement state | M | POS-2, 3 | Correct on a recorded real route with no flicker at rest. Built 2026-12-20 with unit and screen tests. Open: the real route, and why API 26 once showed unknown for over 10 seconds while the emulator reported 5 m/s (4 of 16 samples, then 0 of 20) |
| 7.4 Continuous tracking service | M | POS-6 | Starts and stops only by the user. Droppable |

Needs a physical phone for 7.3 and 7.4.

**Milestone M4.** The Position screen is verified on a real device.

## Phase 8: Sun

| Task | Size | Requirements | Done when |
|---|---|---|---|
| 8.1 Sun engine | M | SUN-1, 2 | Within 1 minute of almanac times. Polar cases pass. **Done 2026-12-20.** 67 times in 8 places are within 31 seconds of the US Naval Observatory, whose times are whole minutes. No screen shows them yet |
| 8.2 Daylight bar and details | M | SUN-1, 2 | Clear for normal, polar day and polar night. **Done 2026-12-20.** Seen on API 26 for Kathmandu, Longyearbyen and McMurdo, and the times match the US Naval Observatory. A time close to the half minute can show one minute off, because both sides round. The bar is in the map panel only, and not where several time zones apply |

## Phase 9: Offline regions

| Task | Size | Requirements | Done when |
|---|---|---|---|
| 9.1 Tile counter, size estimate, provider limits | S | OFF-3 | Done 2026-12-20. Counts match MapLibre on API 26 and the `mercantile` library, also across 180°. The size is a range, and 4 of 540 test sizes came out larger |
| 9.2 Region picker for rectangles, ports and islands | L | OFF-2 | Done 2026-12-20. Needed the online map first, which is also done. One frame covers rectangles, ports and islands. Seen on API 26 in both orientations and across 180° |
| 9.3 Download states, pause, resume, repair at launch | L | OFF-4 | Done 2026-12-20. Scenarios 13 and 16 pass on API 26 with real downloads of Cebu, Rotterdam and Taveuni. Scenario 14, the size limit and provider errors pass with made-up tiles and free space, not on a full phone |
| 9.4 Storage screen and cache limit | S | OFF-4, SET-3 | Done 2026-12-20. The total matches the files in a device test on API 26. MapLibre keeps its own 50 MB cache limit |

**Milestone M5.** A saved port works in airplane mode after a restart.

## Phase 10: Settings, onboarding and polish

| Task | Size | Requirements | Done when |
|---|---|---|---|
| 10.1 Settings and data deletion | M | SET-1 to 5 | Done 2026-12-20. On API 26 deletion left no file and no location permission, and the app sent nothing with the online map off, also after a restart. The speed unit came with 7.3. No distance unit, because nothing shows a distance. Recent searches are cleared on the search screen |
| 10.2 Onboarding and empty states | S | Screens | Done 2026-12-20. Scenario 2 passes on API 26 with the network off: welcome, world map, times and search. The empty screens already existed and each names its next step. No new user has tried it |
| 10.3 Motion, haptics, reduced motion | M | Interaction | Done 2026-12-20. With animations off the map jumps to a search result on API 26. Nobody has felt the haptic ticks yet |
| 10.4 Large screens and landscape | M | NFR-7 | Done 2026-12-20. Map, Places, Compare, Position, Settings, licences and search seen on API 26 at 320 dp with double text, at 1,280 dp and in landscape. Offline areas only in tests |
| 10.5 Accessibility pass | M | NFR-5 | Every task works with TalkBack. Labels, states and target sizes are tested. Nobody has used TalkBack yet |

**Gate 3.** You use the app and approve it as feature complete.

## Phase 11: Hardening

| Task | Size | Done when |
|---|---|---|
| 11.1 Run all 16 manual scenarios on a real phone | M | Results are recorded |
| 11.2 Measure NFR-1 to NFR-4 and fix what fails | M | Numbers are recorded with device and spread |
| 11.3 Battery check with the Position screen open | S | Use is recorded |
| 11.4 Licences, privacy text, data refresh | S | Generated licence list is complete. The list, its screen and a draft policy are done 2026-12-20. The policy is public. Open: a link to it inside the app, its launch date, and a data refresh before release |
| 11.5 Read every provider and Play policy again | S | Changes are recorded |

## Phase 12: Release

Follow [release.md](release.md). Closed testing can take 14 days or more of calendar time, so recruit testers during Phase 9.

**Milestone M6.** Available on Google Play, after your explicit approval.

## After launch

1. Hosted country packs, if users ask for large areas.
2. Airports and a larger place index.
3. Home screen widgets.
4. AIS, once there is a provider, a budget and a server.

## Definition of done, traced

| Specification condition | Phase |
|---|---|
| Builds and launches as a native app | 4 |
| Interactive map with geographic information | 5 |
| Time zones and world clock work offline | 5, 6 |
| GPS with proper permissions | 7 |
| Manual coordinate entry | 6 |
| Sunrise and sunset | 8 |
| Saved locations | 6 |
| Both themes | 3, 5, 10 |
| Offline overview | 5 |
| Regions download and survive a restart | 9 |
| Network loss does not crash the app | 5, 11 |
| Critical tests pass, limits documented | 11 |

## How each task is delivered

One task is one small change with its own tests. Run the checks before starting the next one. Report progress with the status words in [testing.md](testing.md).
