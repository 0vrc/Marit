# 0003: `jiff` and `tzf-rs`, not `chrono-tz`

**Status.** Accepted, 2026-12-16. Spike S4 confirmed it on 2026-12-19, see [the result](../spikes/s4-time-zones.md).

**Context.** Governments change clocks at short notice. IANA release 2026f cancelled Cuba's November 2026 change. The newest `chrono-tz` dates from July 2025. `jiff` 1.1.1 bundles 2026f and can read Android's own rules.

**Decision.** Use `tzf-rs` for the zone at a coordinate and `jiff` for the rules. At startup, compare Android's rules version with the bundled one and use the newer. Show device time from Android itself.

**Consequences.** Users with updated phones get new rules without an app update. Each app release should refresh the bundled data. On an outdated phone, device time can differ from MariTime's time for the same zone. The app explains this when it detects it.
