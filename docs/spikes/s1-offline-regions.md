# Spike S1: offline regions with our own style

**Answer.** Yes, with one workaround. MapLibre 13.8.0 can save an area from OpenFreeMap with our style, stay inside the provider's limits, and draw it offline after a restart. It cannot read the style for a download from inside the app, so the app must first put the style into MapLibre's database under a web address.

Run on 2026-12-18, on the `Pixel_8` emulator (API 37.2). The throwaway code is on the local branch `spike/s1-offline`.

## Test area

Cebu City harbour, 10.25 to 10.35° N and 123.85 to 123.95° E, zoom 0 to 14. That is 64 tiles, about 2% of the provider's 3,000-tile limit.

## Results

| Check | Result |
|---|---|
| Download from a style in the app, `asset://` or `file://` | **Fails.** Stuck at 0 of 1 resources. MapLibre logs `Unable to parse resourceUrl`, because the downloader only fetches over HTTP |
| Download after putting the style into the database with `putResourceWithUrl` under `https://maritime.invalid/...` | **Works.** 64 tiles and 162 resources, 6.66 MB. Of that, 4.60 MB is tiles and about 2 MB is label font ranges. `.invalid` never resolves, so the style can only come from the database |
| Parallel requests with OkHttp `maxRequestsPerHost = 4` | At most 4 at once, measured in an interceptor |
| User-Agent | `app.maritime.worldtime/1.0 (1) MapLibre Android/13.8.0 (d2a1ce9) Android/37 (x86_64)`. Unique, as the provider asks |
| Draw in airplane mode after clearing the cache and restarting the app, with the display style loaded from `asset://` | **Works.** Same picture as online, labels included. No network requests |
| Same after a full device reboot in airplane mode | **Works** |
| Outside the area, offline | Only stretched low-zoom tiles from the area's own pyramid. Roughly the S2 behaviour, but not yet tested with an overview source |
| `setOfflineMapboxTileCountLimit(10)` on the 64-tile area | **Ignored.** All 64 tiles downloaded. The limit does not apply to OpenFreeMap tiles |
| Delete the region, then `packDatabase` | File stays 6.9 MB. Deleted tiles become ordinary cache |
| Then `clearAmbientCache` | File drops to 64 KB |
| Draws again a week later | **Not yet run.** An area is saved on the `Pixel_8` emulator. Check on or after 2026-12-25 |

## What this changes

- Ship the style in the app, and on first launch store it with `putResourceWithUrl` under a fixed `https://maritime.invalid/styles/<name>-<version>.json` address. Regions use that address. The map can load the same style from `asset://`, because tiles and fonts are matched by their own addresses.
- Give the stored style a far expiry, and a new address for each style version, so an old region never points at a changed style.
- The app's own tile count is the only real limit. MapLibre's limit does not protect us.
- Deleting a region must also trim the cache, with `clearAmbientCache` or `setMaximumAmbientCacheSize`, or the space is not freed.
- Label fonts cost about 2 MB the first time and are shared by later regions. Bundling fonts, as planned, removes that cost.
