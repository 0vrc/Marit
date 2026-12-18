# 0008: API 26 and later, 64-bit only

**Status.** Accepted, 2026-12-16.

**Context.** The project already sets API 26. The Rust toolchain can also build 32-bit ARM.

**Decision.** Keep API 26. Ship `arm64-v8a` and `x86_64`. Do not ship `armeabi-v7a`.

**Consequences.** Old and low-cost 32-bit phones cannot install the app. Some seafarers may use them. Adding 32-bit later needs one build target and a real test device. Without a device to test on, shipping it would be an unverified claim.
