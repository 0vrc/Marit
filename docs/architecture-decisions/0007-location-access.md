# 0007: Location button, declared precise access, separable tracking

**Status.** Accepted, 2026-12-16. Spike S5 confirmed the button on 2026-12-19, see [the result](../spikes/s5-location-button.md). The Position screen's ordinary precise request is not tested yet.

**Context.** From 27 January 2027, Play requires a declaration for precise location, and requires the system location button for one-time use in apps that target API 37.

**Decision.**

- "Locate me" on the map uses the location button.
- The Position screen requests precise location, because live speed and course are continuous. Declare it as live tracking.
- Updates run only while a screen that needs them is visible.
- Continuous tracking with a foreground service is the last position milestone. It can be dropped without changing anything else.
- The app never requests background location.

**Consequences.** One alpha dependency. If it fails or Play rejects the approach, release with target API 36, which Play accepts today. The rule that forces API 37 has not been announced in the pages read.
