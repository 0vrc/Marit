# Spike S4: are zone results right on Android?

**Answer.** Yes, on both emulators. Ocean points get nautical zones such as `Etc/GMT+10`. All boundary zone names resolve to rules. The engine compares Android's rules with its bundled copy and uses the newer. On Android 8, that corrects a wrong answer from Android's own clock library.

Run on 2026-12-19, on the `API_26` and `Pixel_8` emulators, in debug and release. The throwaway code is on the local branch `spike/s3-s4-engine`, on top of the S3 spike.

## Setup

- `tzf-rs` 2.3.1 with `default-features = false` and `features = ["bundled"]`. `DefaultFinder::new()` answers the zone at a coordinate. Its boundary data is version 2026f.
- `jiff` 1.1.1 with `std`, `alloc`, `tz-system`, `tzdb-bundle-always` and `tzdb-concatenated`. `TimeZoneDatabase::bundled()` holds tzdb 2026f. `TimeZoneDatabase::from_concatenated_path` reads Android's `tzdata` file.
- At first use, the engine reads the 6-byte `tzdata` header and the 5-byte version of each Android file below. It then picks whichever of those and the bundled copy is newest:
  - `/apex/com.android.tzdata/etc/tz/tzdata`, used by Android 10 and later and updated through Google Play
  - `/data/misc/zoneinfo/current/tzdata`
  - `/system/usr/share/zoneinfo/tzdata`

## Results

| Check | API 26 (Android 8) | API 37 |
|---|---|---|
| Android's rules version | 2017b, system file only | 2026c, APEX and system |
| Rules chosen | Bundled 2026f | Bundled 2026f |
| Manila (120.98 E, 14.60 N) | `Asia/Manila` | `Asia/Manila` |
| Kathmandu | `Asia/Kathmandu` | `Asia/Kathmandu` |
| Mid-Pacific (150 W, 0) | `Etc/GMT+10` | `Etc/GMT+10` |
| Mid-Atlantic (30 W, 0) | `Etc/GMT+2` | `Etc/GMT+2` |
| Chatham Islands, offset in July 2026 | `Pacific/Chatham`, UTC+12:45 | Same |
| Mexico City, July 2026, from MariTime | UTC−6 (correct) | UTC−6 (correct) |
| Mexico City, July 2026, from Android's `java.time` | **UTC−5 (wrong)** | UTC−6 |
| Boundary zone names that fail to resolve | 0 | 0 |
| jiff reading Android's own rules files | Not run | Both files: 597 zones, Mexico City correct |
| First lookup, release build | 86 to 99 ms | 162 ms |
| Later lookups | 0.1 to 0.5 ms | 0.04 ms |

Mexico ended daylight saving in October 2022. Android 8's rules from 2017 still apply it, so any time shown from `java.time` on that phone is an hour off for Mexico City. That is the failure ADR 0003 exists to prevent.

## What this changes

- **Size.** The boundary data adds about 4.4 MB to `libmaritime_ffi.so`, for each CPU type. A phone installs one CPU type, so the estimate in S6 rises from about 31 MB to about 36 MB. That is still under the 60 MB budget.
- **Startup.** The first lookup loads the boundary data, which took up to 162 ms on an emulator and will be slower on a real phone. In task 4.5, warm it up on a background thread at launch, and never on the main thread.
- **Device time on old phones.** On Android 8, the device's own clock and MariTime's time can disagree for zones whose rules changed after 2017. ADR 0003 already says the app explains this when it detects it.
- **Version order.** Versions compare as text, so `2026f` sorts after `2026c` and after `2025z`. That holds while tzdb keeps one letter per release.

## Not yet verified

- A phone whose own rules are newer than the bundled copy, so that Android's file wins. Neither emulator has one. The pieces are tested separately: jiff reads Android's file on API 37, and the version comparison picked correctly on both emulators.
- Accuracy near land borders and disputed areas. The test points are city centres and open sea. Kashmir returned only `Asia/Kolkata`.
- jiff reading Android 8's 2017 file. It uses the same format as the API 37 file, which jiff read correctly.
