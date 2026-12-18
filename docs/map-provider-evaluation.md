# Map provider evaluation

Terms were read on 2026-12-16. Read them again before release, because every provider can change them.

## Recommendation

1. **Launch on OpenFreeMap** for online tiles and user-started area downloads. It needs no key, account or payment.
2. **Bundle a world overview** as a PMTiles file in the app, so the map never depends on a provider.
3. **Add hosted country packs later** if users need large areas at full detail. That is a spending decision for you.

## Comparison

| | OpenFreeMap | Protomaps files, self-hosted | OpenStreetMap Foundation servers |
|---|---|---|---|
| Coverage | Worldwide, zoom 0 to 14 | Worldwide, zoom 0 to 15 | Worldwide |
| Offline downloads in an app | **Allowed within limits** | Allowed. You host the files | **Prohibited** |
| Limits | 3,000 tiles, 50 MB and 4 parallel requests per download. Unique User-Agent. Each download started by the user | Your own bandwidth | Not applicable |
| Commercial use | Allowed | Allowed under ODbL | Access can be withdrawn at any time |
| Key or account | None | Storage account | None |
| Cost | Free, donation funded | About 140 GB of storage | Free |
| Service guarantee | None | Your host's | None |
| Data format | OpenMapTiles schema | Protomaps schema | Shortbread schema |
| Attribution | OpenFreeMap, OpenMapTiles, OpenStreetMap | OpenStreetMap | OpenStreetMap |
| Sources | [Terms](https://openfreemap.org/tos/), [README](https://github.com/hyperknot/openfreemap) | [Downloads](https://docs.protomaps.com/basemaps/downloads) | [Vector policy](https://operations.osmfoundation.org/policies/vector/) |

Commercial providers with paid offline plans were not evaluated, because the specification rules out new paid dependencies without your approval.

## How to stay inside OpenFreeMap's terms

| Term | How the app complies |
|---|---|
| At most 3,000 tiles | Count tiles from the bounds and zoom range. Disable the download button above the limit |
| At most 50 MB | Show an estimate first. Watch the byte count and stop before the limit |
| At most 4 parallel requests | Our OkHttp client sets `maxRequestsPerHost` to 4 |
| Unique User-Agent | MapLibre sends the package name and version. A test asserts it |
| Started by the user | No automatic, scheduled or chained downloads |

Splitting one large request into many automatic downloads would break the terms. The app does not offer it. Before launch, email info@openfreemap.org to introduce the app and confirm this reading.

## Use the stable tile address

The provider's TileJSON pointed at `/planet/20261214_190122_pt/{z}/{x}/{y}.pbf` on the research date. That path changes with each weekly release. MapLibre stores offline tiles by address, so a region saved under a dated path could stop matching.

The provider documents a stable form, `https://tiles.openfreemap.org/planet/latest/{z}/{x}/{y}.pbf`. A request to it returned a valid tile. The app's styles use that form directly and never load the TileJSON.

## Country packs, if you choose them

The Protomaps planet file was 140.4 GB on 16 December 2026. OpenFreeMap also publishes its weekly planet as PMTiles, which keeps the schema and styles the same. Prefer that source.

- Storage costs about 2.10 USD a month at Cloudflare R2's listed 0.015 USD per GB. Press reports say the rate rises to 0.0185 USD in January 2027, which makes it about 2.60 USD. Confirm both on the pricing page.
- R2 does not charge for outbound data. Requests cost extra.
- Regional file sizes are unmeasured. Spike S6 covers them.
- ODbL requires you to offer the derived database or the method used to make it. Publishing the extract script meets that. Confirm the reading before launch.
