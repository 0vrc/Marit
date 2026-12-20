# Privacy requirements

This page lists what the app must do and what the privacy policy must say. It is not legal advice.

## Data

| Data | Where it goes | Kept |
|---|---|---|
| GPS position | Stays on the device | In memory only |
| Saved places, groups, settings | On the device, and in the user's own Android backup | Until deleted |
| Recent searches | On the device, and in the user's own Android backup | Newest 20, until cleared |
| Map tile requests | OpenFreeMap, through Cloudflare | Under their policies |

**Tile requests reveal something.** They carry the user's IP address and the map area being viewed. If the map is centred on the user, that area is close to where they are. The policy must say so. Turning off "Online map" in Settings (SET-5) stops all tile requests, downloads included. Tiles stay on the phone in the map database and a 20 MB cache, and Android backup leaves both out.

## Rules for the app

- Ask for location only when the user opens a feature that needs it, and explain why first.
- Work fully without location permission.
- Never log coordinates in release builds.
- No analytics, advertising or crash reporting SDK.
- No API keys exist in the MVP. If one is added later, keep it out of source control.
- Allow only HTTPS.

## The privacy policy must cover

1. Who you are and how to contact you.
2. Each row in the table above.
3. That tile requests reach OpenFreeMap, with a link to its policy.
4. That location is not collected, sold or shared.
5. How to delete data in the app. "Delete all my data" in Settings clears everything on the phone, but an older Android backup can remain until the user deletes it.
6. Foreground tracking, if that milestone ships.

## Play declarations

- The Data safety form must match this page. Decide how to declare tile requests by reading the current form guidance in Phase 11.
- Precise location declaration, required from 27 January 2027.
- Location foreground service declaration with a video, only if tracking ships.
