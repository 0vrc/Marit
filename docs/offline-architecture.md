# Offline map architecture

The map has two layers. The overview is always there. Detail appears on top where it is available.

```mermaid
flowchart TB
  subgraph style["One MapLibre style"]
    D["Detail layers, zoom 0 to 14"]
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
| Offline, anywhere else | The overview map, with the note "Overview only here" |

The stacking behaviour is unproven. MapLibre must show the overview when a detail tile is missing. Spike S2 tests that before any feature depends on it.

## Layer 1: the world overview

- One PMTiles file inside the app, read through `pmtiles://asset://`.
- Cut from a published OpenFreeMap planet file, so that it uses the same schema as the detail tiles.
- Starts at zoom 0 to 5. Spike S6 measures the real size. The budget is 15 MB. If zoom 6 fits, use it.
- Bundled rather than downloaded, because the first launch may happen at sea.
- Label fonts are bundled too. Without them the offline map would have no names.

## Layer 2: saved regions

MapLibre's `OfflineManager` downloads and stores region tiles. The app adds the limits, the estimate and the interface.

Before a download, the app:

1. Counts the tiles for the chosen area and zoom. This count is exact.
2. Estimates the size from average tile sizes per zoom, and labels it as an estimate.
3. Checks free storage, keeping 200 MB spare.
4. Blocks areas over 3,000 tiles and suggests a lower detail level or a smaller area.

During a download, the app allows 4 parallel requests, watches the byte count and stops before 50 MB.

**The app must be open.** MVP downloads pause when Android stops the app, and resume when the user returns. Each download is at most 50 MB, so this is a small cost. It avoids a background service and its Play review. If testing shows it is a problem on slow ship connections, add a user-initiated transfer job.

## Region suggestions

The picker offers ports and islands from the place index and draws a suitable rectangle around each. It also accepts a rectangle drawn by the user. All of them use the same download path.

## Failure handling

| Failure | Response |
|---|---|
| Network lost | Pause, keep finished tiles, resume later |
| Storage full | Stop, keep finished tiles, show how much space is needed |
| Provider refuses or limits requests | Stop, wait, and tell the user. Never retry in a tight loop |
| Size limit reached | Stop and suggest a smaller area |
| App killed | Repair the status at next launch |
| Saved tiles damaged | Show the overview and offer to download again |

## Storage

The regions screen shows the size of each region, the viewing cache and the total. The viewing cache has a 100 MB limit. Deleted regions free their space, which spike S1 verifies because MapLibre compacts its database separately.

## Country packs, later

A country pack is one PMTiles file on storage that you control. The app would download it with resumable range requests and add it as another detail source. Nothing in the MVP blocks this. The `provider` column in `offline_region` already tells the two kinds apart.
