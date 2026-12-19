# 0006: Search runs on the device

**Status.** Accepted, 2026-12-16.

**Context.** Search must help users with no signal. Public Nominatim forbids autocomplete. Online search would also send the user's interests to a third party.

**Decision.** Ship a place index built from GeoNames `cities5000` and the World Port Index. Ship no online search in the MVP.

**Consequences.** Search is instant, private and always available. Villages and street addresses are missing. The empty state says so and offers coordinate entry. `cities500` is a larger option if 70,000 places prove too few.

**Built, 2026-12-19.** 74,195 places with FTS4, because Android's own SQLite has no FTS5. Coordinates that could be read two ways are refused.

**Open point.** The specification asks for a search provider abstraction. The search repository is one class with a small public surface. An interface waits for a second provider.
