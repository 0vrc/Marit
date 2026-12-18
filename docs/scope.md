# Scope

[product-requirements.md](product-requirements.md) holds the detail. This page records what is in, what is out, and what costs money.

## MVP

- World map with crosshair selection, information panel, day and night overlay, and two map styles.
- Offline time engine with four clearly separated kinds of time.
- World clock with groups and comparison.
- Position panel with estimated speed and course.
- Sun and twilight times.
- Offline search for places and ports.
- Bundled world overview map.
- Downloadable areas anywhere in the world, inside the free provider's limits.
- Dark and Light Instrument themes.

## What "download any region" means at launch

The free provider allows offline downloads of at most 3,000 tiles and 50 MB each. Tile arithmetic gives these largest square areas for one download. The 50 MB limit may bind sooner in dense cities, and nobody has measured that yet.

| Detail | Max zoom | At the equator | At 35° | At 55° | Good for |
|---|---|---|---|---|---|
| Harbour | 14 | 110 km | 90 km | 63 km | Ports, towns, small islands |
| Coastal | 12 | 440 km | 360 km | 252 km | Island groups, coastlines |
| Passage | 10 | 1,761 km | 1,442 km | 1,010 km | Many whole countries |

A user can save as many areas as they like. Each one must be started by the user. Whole countries at harbour detail need hosted map files, which is a later phase.

## Future

- Hosted country packs (OFF-7).
- AIS vessel layer (MAP-10), airports (SRCH-3), online geocoding (SRCH-4).
- Home screen widgets, Wear OS, additional languages.

## Never in the MVP

Accounts, subscriptions, advertising, social features, analytics, and GPS history.

## What costs money

| Item | Needed for launch | Cost basis |
|---|---|---|
| Google Play developer account | Yes | One-time registration fee. Confirm the amount at sign-up |
| Map tiles and offline downloads | No | OpenFreeMap is free, with no service guarantee. Donations welcome |
| Hosted country packs | No | About 140 GB of storage. Near 2.10 USD a month at 0.015 USD per GB, plus requests |
| Privacy policy page | Yes, but free | A static page is enough |
| AIS data | No | Not priced. Providers need a server or a contract |
