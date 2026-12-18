# 0004: OpenFreeMap plus a bundled overview

**Status.** Accepted, 2026-12-16. Depends on spikes S1, S2 and S6.

**Context.** The app needs worldwide maps, offline downloads, no running cost and no key. OpenStreetMap's own servers prohibit offline downloads. OpenFreeMap allows them within limits.

**Decision.** Use OpenFreeMap online and for user-started areas, through MapLibre's `OfflineManager`. Bundle a PMTiles overview. Use the stable `/planet/latest/` address. Keep provider name, addresses, limits and attribution in one `MapProvider` definition.

**Consequences.** Launch costs nothing. One area is limited to 3,000 tiles and 50 MB. There is no service guarantee, and the overview covers outages. Countries at harbour detail wait for hosted packs, which need your spending approval.

**Spike S1, 2026-12-18.** Confirmed with one change. Regions use a style stored in MapLibre's database under a `maritime.invalid` address, because the downloader cannot read a style from the app. Details in [spike S1](../spikes/s1-offline-regions.md).

**Spikes S2 and S6, 2026-12-18.** Confirmed. The overview shows through where detail is missing, and fits at 6.4 MB. Details in [S2 and S6](../spikes/s2-s6-overview.md).

**Rejected.** Self-hosting from day one adds cost and operations before anyone has asked for large areas.
