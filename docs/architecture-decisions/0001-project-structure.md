# 0001: Three Gradle modules and two Rust crates

**Status.** Accepted, 2026-12-16.

**Context.** The specification suggests ten Android modules and six crates, and warns against modules that only look sophisticated. One developer and an agent will maintain the code.

**Decision.** Use `:app`, `:designsystem` and `:engine`, with `maritime-core` and `maritime-ffi` in Rust. Organise features as packages inside `:app`. Keep the Gradle project at the repository root.

**Consequences.** Fewer build files and faster changes. Nothing stops one feature package from importing another except review. Split a feature out when build time or a real ownership boundary demands it.
