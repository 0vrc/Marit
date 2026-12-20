# External service and API limits

| Service or API | Limit | Effect on MariTime |
|---|---|---|
| OpenFreeMap tiles | 3,000 tiles, 50 MB and 4 parallel requests per offline download. No service guarantee | Region picker enforces all three. The overview map covers outages |
| MapLibre `OfflineManager` | Works with tile URLs, not PMTiles. Reads the style only over HTTP. Its tile limit ignores non-Mapbox tiles. It refuses an area that crosses the 180° meridian. Deleting a region keeps its tiles as cache | Store the style with `putResourceWithUrl`. Count tiles in the app. Save an area across the meridian as two regions. Trim the cache after deleting. Country packs need a separate download path |
| MapLibre label fonts | Needs font glyph files. Chinese, Japanese and Korean can use device fonts | Bundle glyphs for the scripts shown at launch |
| Android location button | API 37 system feature. Alpha Jetpack library. Icon is fixed and labels come from a set list | Style colours and shape only. Keep a fallback. Needs `USE_LOCATION_BUTTON` in the manifest, and a fixed size ([S5](spikes/s5-location-button.md)) |
| Precise location on Play | Declaration required. Enforced from 27 January 2027 | File it before release |
| Foreground services | Each type needs a declaration and a video. Data sync services stop after 6 hours in 24 | The MVP uses none for downloads |
| Nominatim geocoding | No autocomplete. One request per second | Not used |
| `tzf-rs` boundaries | Up to about 111 m off near borders | The panel notes when a point is near a border |
| Phone GPS | Speed and course are poor at low speed | Show "unknown" instead of a noisy value |

## AIS providers, for the future

Nothing here is integrated.

| Provider | Finding | Status |
|---|---|---|
| AISstream | New API key creation was disabled when checked. Clients may not connect directly, so it needs your own server. No service guarantee ([documentation](https://aisstream.io/documentation)) | Verified 2026-12-16 |
| MarineTraffic | API documentation was not readable during research. Expect a commercial contract | Not evaluated |
| AISHub | Offers data in exchange for sharing your own AIS receiver feed | Secondary |

Limits that apply to any AIS source:

- Land receivers cover coastal waters. Ocean coverage needs satellite data, which is a paid product.
- Positions arrive late or not at all. Vessels can switch off their transmitters.
- AISstream, the one provider checked in full, rules out connecting from the app. AIS would probably end the "no server" design.

The app must never present the phone's GPS position as an AIS position. The two have different types in the code.
