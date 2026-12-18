# 0002: UniFFI with JNA, built by cargo-ndk

**Status.** Accepted, 2026-12-16. Spike S3 confirmed it on 2026-12-18, see [the result](../spikes/s3-rust-bridge.md).

**Context.** The engine needs a typed, safe bridge. UniFFI offers stable JNA bindings and an experimental JNI generator.

**Decision.** Use the stable JNA bindings with `java_8_compatible = true`. Build with `cargo-ndk`. Register generated Kotlin and native libraries through AGP's `androidComponents` API. Generated code is never committed or edited.

**Consequences.** JNA adds a small library and some overhead to each call. The snapshot design keeps calls rare. If the experimental JNI generator becomes stable, switching changes only `:engine`.

**Rejected.** Hand-written JNI is error-prone. The Gobley Gradle plugin was not evaluated, and is the fallback if spike S3 fails.
