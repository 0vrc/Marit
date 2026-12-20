# Offline map architecture

The map has two layers. The overview is always there. Detail appears on top where it is available.

```mermaid
flowchart TB
  subgraph style["One MapLibre style"]
    D["Detail layers, zoom 6 to 14"]
    O["Overview layers, zoom 0 to 5, stretched beyond"]
  end
  D --> A["Saved regions"]
  D --> C["Recently viewed tiles"]
  D --> N["OpenFreeMap online"]
  O --> F["Overview file inside the app"]
```

| Situation | What the user sees |
|---|---|
| Online | Full detail everywhere |
| Offline, inside a saved region | Full detail to the saved zoom |
| Offline, recently viewed area | Detail where tiles remain in the cache |
| Offline, anywhere else | The overview map, with the note "Offline · overview only here" |

Detail starts at zoom 6, because the overview already covers 0 to 5. That also saves about 2 MB in every saved region. Where a detail tile has loaded, the app paints land colour over the overview, so only one coastline shows.

Spike S2 confirmed the stacking on 2026-12-18, online and offline. See [the result](spikes/s2-s6-overview.md).

## Layer 1: the world overview

- One PMTiles file inside the app, read through `pmtiles://asset://`.
- Cut from a published OpenFreeMap planet file, so that it uses the same schema as the detail tiles.
- Zoom 0 to 5, 6.4 MB, keeping only the layers and fields the overview draws. Zoom 6 would be 19.7 MB, over the 15 MB budget.
- Bundled rather than downloaded, because the first launch may happen at sea.
- Label fonts are bundled too. Without them the offline map would have no names.

## Layer 2: saved regions

MapLibre's `OfflineManager` downloads and stores region tiles. The app adds the limits, the estimate and the interface.

Before a download, the app:

1. Counts the tiles for the chosen area and zoom. This count is exact: a device test compares it with MapLibre's own.
2. Estimates the size as a range, such as "1 to 6 MB", and labels it as an estimate. Tiles of different ports differ up to 40 times in size, so one average would mislead. Tested on 60 ports the range was not built from, 91% of 540 sizes fell inside it and 1% came out larger. Dense areas can be well above the range: 399 tiles around Rotterdam were estimated at up to 18 MB and came to 27 MB. `tools/regions/measure_tile_sizes.py` rebuilds the numbers.
3. Checks free storage, keeping 200 MB spare.
4. Blocks areas over 3,000 tiles and suggests a lower detail level or a smaller area.

An area that crosses the 180° meridian is saved as two MapLibre regions, one on each side, because MapLibre refuses bounds that cross it. The user sees one region, and the tile limit applies to both halves together.

During a download, the app allows 4 parallel requests and counts each tile as it arrives. It stops at 45 MB, because MapLibre has 20 requests queued and all of them can still arrive after a stop.

MapLibre stores and reports tiles 64 at a time, and drops the unstored ones on a pause or a restart. Two things make up for that:

- `DownloadCount` adds the tiles that wait, so progress moves steadily and the size limit is not several megabytes late.
- A 20 MB HTTP cache keeps fetched tiles for as long as the provider allows, which is one day. A resume reads them from the phone. Measured on API 26: after a forced stop at 2.7 MB, going on to 4.4 MB used 1.75 MB of network.

After a restart the list can therefore show fewer tiles than before, at worst 0. The count comes back within a second or two of resuming.

MapLibre's own region list is the only record. Each region carries the area's name, detail, bounds and id as metadata, so nothing can disagree with it after a crash.

**The app must be open.** MVP downloads pause when Android ends the app, and the user resumes them. Each download is at most 50 MB, so this is a small cost. It avoids a background service and its Play review. If testing shows it is a problem on slow ship connections, add a user-initiated transfer job.

## Region suggestions

There is one picker: a fixed frame over the map. Search goes to any port in the place index, and the user moves the map until the port, island or rectangle fits. The place index has no islands of its own.

## Failure handling

| Failure | Response |
|---|---|
| Network lost | Say that it waits, keep finished tiles, go on by itself |
| Storage full | Stop with 200 MB left, keep finished tiles, say how much must stay free |
| Provider refuses or limits requests | Stop after three errors and tell the user. Only the user starts it again |
| Size limit reached | Stop and suggest a smaller area |
| App killed | The area is paused when the list is next opened. A missing half at the 180° meridian is created again |
| Saved tiles damaged | Show the overview and offer to download again |

## Storage

The regions screen shows the size of each region, the viewing cache and the total. The viewing cache has a 100 MB limit. Deleted regions free their space, which spike S1 verifies because MapLibre compacts its database separately.

## Country packs, later

A country pack is one PMTiles file on storage that you control. The app would download it with resumable range requests and add it as another detail source. Nothing in the MVP blocks this. The `provider` column in `offline_region` already tells the two kinds apart.
