# Testing

## Status words

Use these words in every progress report. Each one needs evidence.

| Status | Evidence |
|---|---|
| Implemented | The code exists |
| Compiled | Build output |
| Unit tested | Test report |
| Integration tested | Test report from an emulator or a device |
| Manually verified | Date, device and a screenshot or recording |
| Not yet verified | Says what is missing |

## Where tests run

| Level | Tool | Covers |
|---|---|---|
| Rust unit | `cargo test` on this PC | Engine logic with literal expected values |
| Kotlin unit | JUnit on this PC | ViewModels, state, formatting, tile counting |
| Integration | Instrumented tests on an emulator | Bridge, database, map, offline regions |
| Interface | Compose tests and screenshots | Components, states, accessibility |
| Manual | A real phone | GPS, battery, sunlight, real networks |

Emulators: API 37.2 and API 26, both installed. Phone: a realme 8 (arm64, Android 13).

## Engine reference cases

Expected values must come from a published source and not from the engine's own output. Confirm each zone rule against tzdb 2026f when you write the test.

| Case | Expect |
|---|---|
| 10.3157, 123.8854 | `Asia/Manila`, UTC+8 |
| Cuba, 15 December 2026 | UTC-4, because 2026f cancelled the change |
| Nepal | UTC+5:45 |
| Lord Howe Island, across a change | A 30-minute shift |
| Chatham Islands | UTC+12:45 or UTC+13:45 by season |
| Open Pacific near 120° E nautical band | `Nautical`, UTC+8, with the sign correct |
| Both sides of the 180° meridian | Correct zone and date on each side |
| Both poles | No crash. A defined result |
| A disputed or shared area | `Overlapping`, with every candidate |
| Local time skipped by a change | "Does not exist" |
| Local time repeated by a change | Two instants |
| Latitude 90.1, longitude 181, NaN, infinity | Typed error |
| Every zone name in the boundary data | Exists in the rules data |
| Longyearbyen, 21 June and 21 December | Polar day and polar night |
| Sunrise, twilight and solar noon for seven cities | Within 1 minute of published almanac times |
| Distance and bearing for five pairs | Match GeographicLib reference values |

## Integration tests

- The engine loads and answers on API 26 and on API 37, in debug and in minified release builds.
- All native libraries have 16 KB alignment.
- Moving the map to Cebu shows Manila time in the panel.
- A simulated GPS fix produces the right zone.
- With networking off from a clean install, the overview map renders land and labels.
- A region downloaded, then used after a restart with networking off, renders at its saved zoom.
- The downloader never opens more than 4 connections and never exceeds 3,000 tiles or 50 MB.
- The database migrates from each earlier version with its data intact.

## Manual scenarios

The sixteen scenarios in the specification, with their pass conditions.

| # | Scenario | Pass when |
|---|---|---|
| 1 | Open with internet | Detailed map appears |
| 2 | Open without internet, first launch | Overview, search and clocks work |
| 3 | Explore a saved region offline | Saved detail appears |
| 4 | Explore an unsaved region offline | Overview and note appear. No blank map |
| 5 | GPS on | Fix, accuracy and zone appear |
| 6 | Permission denied | Screen explains and offers manual entry |
| 7 | Poor accuracy | Accuracy is shown. Speed shows "unknown" |
| 8 | Moving while tracking | State changes to moving and does not flicker |
| 9 | Device time zone changes | Differences update without a restart |
| 10 | Device date changes | Dates and sun times update |
| 11 | Save many places | 200 places scroll and reorder without a stutter |
| 12 | Switch themes | Camera and selection do not move |
| 13 | Large region | Limits apply. Progress, pause and resume work |
| 14 | Storage runs out | Download stops with a clear message. App keeps working |
| 15 | Network drops while loading | Chip appears. Camera stays |
| 16 | Restart after downloading | Regions are listed and render |

## Performance

Measure on a release build on a real phone. Record the device, the number of runs, the spread and what limits the result. The targets are in [product-requirements.md](product-requirements.md), NFR-1 to NFR-4.

## Accessibility

Check each screen with TalkBack, 200% text, both themes, animation off, and a hardware keyboard.
