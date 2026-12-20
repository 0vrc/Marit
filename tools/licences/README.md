# Licence list

Writes `app/src/main/assets/licenses/libraries.txt`: name, version, licence, copyright line and licence text of every library in the release app. The Software licences screen reads it. Standard library only. Rerun after every dependency change, then commit the file.

## What it reads

| Source | Gives |
|---|---|
| `:app` `releaseRuntimeClasspath` from Gradle | Android libraries, resolved versions. Their licences come from the POM files in the Gradle cache. A POM with no licence uses its parent's |
| `cargo metadata --filter-platform aarch64-linux-android` | Rust crates linked into `maritime-ffi`: normal dependencies only. Build scripts, dev dependencies and proc-macro crates are left out |
| `extras.json` | What no build tool lists: MapLibre's bundled C++ libraries, the font and the data notices |
| `texts/` | Standard texts for libraries that carry none: Apache 2.0, BSD 2 and 3 clause, MPL 2.0 (`uniffi` has no licence file). MIT texts always come from the crate, because they hold the copyright |

`texts/maplibre-native-android.md` is MapLibre's own third-party list, copied from `platform/android/LICENSE.md` in its repository (tag `android-v13.8.0`, checked 2026-12-20). The AAR itself carries no licence file. It names the C++ libraries bundled in `libmaplibre.so`. Check it against the new version at every MapLibre update.

## Rerun

From the repo root. `cargo metadata` builds nothing.

```powershell
.\gradlew.bat :app:dependencies --configuration releaseRuntimeClasspath > build\deps.txt
cargo metadata --manifest-path rust/Cargo.toml --format-version 1 --filter-platform aarch64-linux-android > build\meta.json
python -I tools/licences/build_licences.py --gradle-log build/deps.txt --cargo-metadata build/meta.json --out app/src/main/assets/licenses/libraries.txt
python -I tools/licences/test_build_licences.py
```

Needs the Gradle cache (`~/.gradle/caches/modules-2/files-2.1`, or `--gradle-cache`) and the Cargo registry sources. The same input gives the same bytes.

## When it stops

It prints every problem and writes nothing: an unknown licence name (add it to `MAVEN_LICENCES` on purpose), a crate with no licence text for its expression, a library whose POM is missing.

## Limits

- `cargo metadata` cannot tell what the linker kept. `uniffi` is built with its `cli` feature, so the bindgen crates and their dependencies (clap, askama, goblin and others) are listed although the library probably holds none of their code. Listing too many is safe.
- Where a POM or crate names no copyright holder, the line says so. The text still ships.
- A Maven POM with several licences is read as a choice, as Maven does. `jna` is listed as `LGPL-2.1-or-later OR Apache-2.0`, and only the Apache text is stored.
- The map and place data entries hold the notices already in `assets/licenses/`, not the full ODbL or CC BY texts.
