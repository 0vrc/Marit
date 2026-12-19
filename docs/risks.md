# Risks and blockers

Ordered by how much they can hurt. "Owner" is who must act. Spike IDs refer to [roadmap.md](roadmap.md).

## Blockers that need you

| ID | Blocker | Evidence | Needed by |
|---|---|---|---|
| R1 | **The app ID has no matching domain behind it.** `com.maritime.app` was taken, so the app now uses `app.maritime.worldtime`. The project does not own `maritime.app`. Other listings also use the word "Maritime", which invites confusion | No Play listing used the new ID on 2026-12-16. That does not reserve it | Before the first upload to Play. Check again, and change it then if you prefer a domain you own. It is permanent afterwards |
| R2 | **No Google Play developer account is confirmed.** Personal accounts created after 13 November 2023 must run a closed test with at least 12 testers opted in for 14 continuous days before production | Play Console help | Start in Phase 9 at the latest |
| R3 | **No physical Android phone is confirmed.** The emulator cannot prove GPS behaviour, battery use, real frame rates or sunlight legibility | Environment check | Phase 5 |

## High risks

| ID | Risk | Response |
|---|---|---|
| R4 | **Play location policy changes on 27 January 2027.** Every app using precise location must file a declaration. Apps targeting API 37 must use the system location button for one-time use. The Jetpack library for it is `1.0.0-alpha01` | Use the button for "locate me" and justify precise access for the live Position panel as live tracking. Fallback is target API 36, which Play accepts today. ADR 0007, spike S5 |
| R5 | **The map provider has no service guarantee** and can change its terms | Keep provider details in one place. The bundled overview keeps the app useful if the provider disappears. Country packs remove the dependency. ADR 0004 |
| R6 | **Saved regions could go blank** if their tile URLs change. OpenFreeMap's TileJSON points at a dated path that changes weekly | Use the documented stable `/planet/latest/` tile path, never the TileJSON path. Spike S1 must prove it across a week |
| R7 | **MapLibre defaults break the provider's terms.** Its HTTP client allows 20 parallel requests per host. The provider allows 4 for offline downloads | Supply our own OkHttp client with a limit of 4. Assert it in a test. Spike S1 |
| R8 | **Stale time zone rules show wrong times.** Cuba cancelled its November 2026 clock change in tzdb 2026f. `chrono-tz` last shipped in July 2025, so it would be wrong today | Use `jiff`, which bundles 2026f and reads Android's own copy. Use whichever is newer. ADR 0003, spike S4 |
| R9 | **Users treat the app as a navigation aid** | "Not for navigation" notice at onboarding, on the Position screen, in settings and in the store listing |

## Medium risks

| ID | Risk | Response |
|---|---|---|
| R10 | UniFFI's Gradle instructions use an Android API removed from current AGP | Use `androidComponents` with `addGeneratedSourceDirectory`. Spike S3 |
| R11 | UniFFI 0.33 Kotlin bindings use Java 9 features that need API 28. This project supports API 26 | Set `java_8_compatible = true`. Spike S3 tests on an API 26 emulator |
| R12 | Layering overview and detail maps causes gaps or flicker | Spike S2 before any map feature work |
| R13 | The overview map is too large to bundle | Spike S6 measures it. Reduce zoom or label languages to fit the budget |
| R14 | Border and place-name disputes cause store complaints in some countries | Use the provider's data unmodified, draw disputed borders dashed where the data marks them, and document the source |
| R15 | Ocean zones appear as `Etc/GMT-8`, which means UTC+8. The sign is inverted | Never display the raw identifier as the offset. Golden tests cover the sign |
| R16 | Libraries compiled with newer Kotlin may not load under Kotlin 2.2.10 | Upgrade the toolchain first in Phase 4, as one isolated change |
| R17 | This PC has 50 GB free. The full planet map file is 140 GB | Never download the planet. Extract ranges remotely |
| R18 | `solar-positioning` is version 0.8 from a small project | Checked against 67 published almanac times on 2026-12-20, all within 31 seconds. It sits behind our own function, so it can be replaced |
| R19 | Developer verification for Android apps starts rolling out globally in 2027 | Verify as part of the Play account setup |

## Low risks

| ID | Risk | Response |
|---|---|---|
| R20 | No remote Git repository, so no off-site backup or CI | Create a private remote in Phase 4 if you agree |
| R21 | Automatic update tools will pick MapLibre `2026.11.2-globe`, a preview that sorts above the stable 13.x releases | Pin the version and exclude that pattern |
