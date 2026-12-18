# Spike S3: Rust in the app through UniFFI

**Answer.** Yes. UniFFI 0.33.0, cargo-ndk 4.1.2 and AGP 9.5.3 build together on this Windows PC, with the configuration cache on. Rust runs from Kotlin on API 26 and API 37, in debug and in release, and the native libraries are 16 KB aligned.

The spike also found a release crash on Android 8 that had nothing to do with Rust. It is fixed in `main`. See the last section.

Run on 2026-12-18. The throwaway code is on the local branch `spike/s3-uniffi`.

## Setup that worked

- A Cargo workspace in `rust/` with one crate, `maritime-ffi`, built as `cdylib` and `lib`. It also builds a small `uniffi-bindgen` binary, so the binding generator always matches the library version.
- `uniffi.toml` sets `package_name = "com.maritime.engine"`, `java_8_compatible = true` and `kotlin_target_version = "2.5.0"`. All three keys exist in UniFFI 0.33.0's source.
- A `CargoBuild` Gradle task, written with `ExecOperations` so the configuration cache accepts it, runs:
  1. `cargo ndk -t arm64-v8a -t x86_64 -o <jniLibs> build --release -p maritime-ffi --lib`
  2. `cargo run --release -p maritime-ffi --bin uniffi-bindgen -- generate --library <arm64 .so> --language kotlin --no-format --out-dir <kotlin>`
- `androidComponents.onVariants` adds both outputs with `addGeneratedSourceDirectory`, to `sources.jniLibs` and `sources.kotlin`.
- Cargo's target folder is under `app/build/rust/target`, so the task's inputs exclude it.
- JNA 5.19.1 as an AAR. `abiFilters` keeps only `arm64-v8a` and `x86_64`, because JNA alone ships eight CPU types.

## Results

| Check | Result |
|---|---|
| `cargo test` on the PC | 1 test passed |
| First build, clean | 7 min 22 s, most of it compiling UniFFI's dependencies |
| Second build, no changes | 5 s. `cargoBuild` is `UP-TO-DATE` |
| Build after editing one Rust file | 71 s |
| Release build with R8 | Succeeds. No keep rules needed for JNA or the bindings, because `packageScope` leaves those packages alone |
| `EngineTest` calling Rust, API 26 emulator | Passed |
| `EngineTest`, API 37 emulator | Passed |
| Release build calling Rust at launch, API 26 and API 37 | Logged `maritime-ffi 0.1.0 | Asia/Kathmandu UTC+5:45` on both |
| ELF alignment of `libmaritime_ffi.so` and JNA's `libjnidispatch.so` | `0x4000` (16 KB) for both CPU types |
| `zipalign -c -P 16` on the release APK | Verification successful |
| Size added per CPU type | `libmaritime_ffi.so` about 0.6 MB, `libjnidispatch.so` about 0.18 MB |

## Things to carry into task 4.5

- Gradle runs `cargo` from `PATH`. rustup adds `%USERPROFILE%\.cargo\bin` to the user `PATH`, so Android Studio finds it. Fail with a clear message if it is missing.
- Generate bindings from the arm64 library only. Both libraries carry the same metadata.
- Keep the release profile with `lto = true` and `codegen-units = 1`. Debug builds use the release library too, so tests run the code that ships.

## The Android 8 release crash, fixed in `main`

The app's own release build, without any Rust, crashed at launch on API 26 with `NoClassDefFoundError` from `androidx.startup`. Release builds had only been tested on API 37.

**Cause.** Kotlin splits `CollectionsKt` into a chain of package-private classes. R8 kept one part in `kotlin.collections` but moved the class that extends it into the root package. Android 8 refuses a class whose package-private superclass is in another package. Newer Android versions accept it.

**Fix.** `-keeppackagenames kotlin.**` in `app/src/main/keepRules/rules.keep`. The mapping then keeps both parts in `kotlin.collections`.

**Evidence.** On the API 26 emulator, the old release build crashed with `Failed resolution of: Lt8;`, and the new one started with no fatal error and showed the correct time. The new one also starts on API 37.

**Lesson.** Every release build must be launched on the API 26 emulator, not only on API 37.
