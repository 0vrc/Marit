# Privacy policy for Marit (DRAFT)

**This is a draft written from what the code does on 2026-12-20. It is not legal advice and it is not published. Have it checked before it goes on a public page. Every `[GAP: ...]` must be filled in by the developer.**

Effective date: [GAP: effective date]

## Who we are

Marit is made by [GAP: developer or company name]. You can reach us at vanraveb@gmail.com. [GAP: postal address, if the law where you publish requires one.]

## The short version

- Marit has no accounts, no advertising and no analytics. It has no crash reporting library.
- Your position stays on your phone. We do not collect, sell or share it.
- The only time the app uses the internet is to load map tiles from OpenFreeMap. You can turn that off.

## What the app handles

| Data | Where it goes | How long it is kept |
|---|---|---|
| Your GPS position, speed and course | Stay on your phone. The Position tab and the map's locate button use them while the app is open | In memory only. Not saved, not logged, not sent |
| Saved places, groups, ship's time, settings | Stay on your phone | Until you delete them |
| Searches | Run on your phone against a list inside the app. Nothing is sent. The last 20 places you picked stay on your phone | Until you clear them |
| Map tile requests | Sent to OpenFreeMap, through Cloudflare | Under their policies, see below |
| Offline map areas | Downloaded to your phone from OpenFreeMap, and stored there | Until you delete them |

## Location

The app asks for your location only when you use a feature that needs it, such as the Position tab or the locate button, and it works fully without the permission. It never asks for location in the background. Your position, speed and direction of travel come from the phone's GPS and are used on the phone to show your zone, time, the sun, your speed and your course. They are not saved, collected, sold or shared.

## Map tiles and the internet

The map comes from a small world map inside the app, plus detail that the app loads from OpenFreeMap (`tiles.openfreemap.org`) when you zoom in and the phone is online. Each request sends your phone's IP address and the map area you are looking at, as every web request does. If the map is centred on you, that area is close to where you are. OpenFreeMap delivers its tiles through Cloudflare. We do not receive these requests and cannot see them.

OpenFreeMap's policy is at https://openfreemap.org/privacy/. At the time of writing it says its access logs do not store IP addresses, and that it keeps no accounts and does no tracking. Read the current version there.

Turn off **Online map** in Settings and the app makes no tile requests at all, downloads of offline areas included. Saved offline areas keep working.

The app's use of the network is declared in its manifest. It uses HTTPS only. It has no API keys and talks to no other server.

## Data kept on your phone

Saved places, groups, recent searches, settings and offline map areas are stored in the app's private storage. Map tiles are also kept in a cache so that you do not load them twice. If your phone has Android backup on, your saved places, recent searches and settings can be copied to your own Google account backup, or to a new phone when you move. The downloaded map tiles are left out of backups.

## Deleting your data

- **Settings, Delete all my data** removes your places, groups, recent searches, ship's time, saved areas and settings from the phone, and closes the app.
- Uninstalling the app removes the same data.
- An older Android backup can still hold a copy until you delete that backup in your phone's backup settings.
- We hold no copy of your data, so there is nothing to ask us to delete.

## Children

The app is not aimed at children and collects nothing from anyone. [GAP: check the age statement against the Play Console target audience form.]

## Changes

If this policy changes, the new text will be posted here with a new effective date. [GAP: the public address of this page.]

## Data sources

Map data is from OpenStreetMap contributors. Place names are from GeoNames. The full credits are in the app under Settings, Data and credits, and the library licences under Settings, Software licences.
