# Architecture decision records

All records are **accepted**. The user handed over these decisions on 2026-12-16 and can still change them. A record that depends on a spike is not proven until that spike passes.

| ADR | Decision |
|---|---|
| [0001](0001-project-structure.md) | Three Gradle modules and two Rust crates |
| [0002](0002-rust-kotlin-bridge.md) | UniFFI with JNA, built by cargo-ndk |
| [0003](0003-time-zone-data.md) | `jiff` and `tzf-rs`, not `chrono-tz` |
| [0004](0004-map-data-and-offline.md) | OpenFreeMap plus a bundled overview |
| [0005](0005-map-renderer.md) | MapLibre OpenGL package inside `AndroidView` |
| [0006](0006-offline-place-search.md) | Search runs on the device |
| [0007](0007-location-access.md) | Location button, declared precise access, separable tracking |
| [0008](0008-supported-devices.md) | API 26 and later, 64-bit only |
