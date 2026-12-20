# UI specification

## Navigation

Three destinations sit in a bottom bar: **Map**, **Places** and **Position**. Map opens first. Settings opens from a gear icon on Places and Position, and from the layers sheet on Map. On wide windows, the bar becomes a side rail and panels sit beside the map.

The first plan had five destinations. Clock and Saved are now one screen, because a clock is a saved place and both read the same table. Settings is opened rarely, so it does not need a permanent tab.

No screen is more than two steps from a main destination.

## Screens

| Screen | Reached from | Purpose |
|---|---|---|
| Map | Bottom bar | Explore and select |
| Search | Map, Places | Find a place or enter coordinates |
| Point details | Map panel | Full time, sun and zone information |
| Layers | Map control | Turn overlays on and off |
| Places | Bottom bar | Saved places with their local time, in groups |
| Compare | Places | Zones on one 24-hour scale |
| Position | Bottom bar | Live GPS panel |
| Operational time | Position | Choose a zone or a fixed offset |
| Edit place | Places, Point details | Name, group, zone |
| Offline areas | Settings, layers sheet, Map offline chip | Regions and storage |
| New region | Offline maps, Map | Choose area and detail |
| Settings | Gear icon, layers sheet | Preferences |
| Data and credits | Settings | Sources, "not for navigation" |
| Software licences | Settings | Every library the app ships, with its licence text |
| Onboarding | First launch | One screen, skippable |

## Map

```text
+--------------------------------+
| [ Search places              ] |
| (L) ( Offline )           (N)  |   L = layers, chip only when offline
|                                |
|               +                |   fixed crosshair
|                                |
|                           (+)  |   N = compass, only when rotated
|                           (-)  |
|                           (o)  |   o = locate me
| 06  07  08  09  10  11  12  13 |   hour scale
+--------------------------------+
| Near Cebu City, Philippines    |
| 14:32   Wed 16 Dec    UTC+8    |   collapsed panel
+--------------------------------+
|   Map      Places    Position  |
+--------------------------------+
```

- The search button opens a full-screen search. Picking a result moves the map there, and the panel shows its name until the map moves.
- The map keeps at least 330 dp of height, and the panel scrolls. Below that the buttons cover each other.
- The collapsed panel covers at most 15% of the screen height. Dragging it up opens it to at most 55%.
- Opening the panel shifts the crosshair to the centre of the visible map, without changing the selected point.
- The open panel adds coordinates, zone name, difference from device time, the daylight bar, **Save** and **Download area**.
- **Save** and **Download area** are icon buttons under the collapse arrow. They do not scroll, so they stay in view on a short screen.
- The daylight bar covers the point's local day from midnight to midnight, with a marker for now. Below it are sunrise, sunset and hours of daylight, or "Polar day" or "Polar night".
- **Sun details** opens solar noon and the start and end of civil, nautical and astronomical twilight. The bar shows the three twilights as one.
- Where several time zones apply there is no bar, because the day it covers depends on the zone.
- Picking a place by name scrolls the panel back to the top. Moving the map does not.
- Map credits stay visible in a corner above the panel.

## Choosing an area

- **Download area** in the open panel frames the map around the crosshair, turns it north and zooms in to at least zoom 9. The user moves and zooms the map until the area fits. Search reaches any port first.
- The panel gives the limits, then three detail levels, each with its tile count and size: coast and towns (zoom 10), roads and piers (12), full detail (14).
- A download is named after the place that was searched for, then the largest place inside the area, then its centre.
- Above the tile limit the row says so and **Download** is off. Where the size may pass 50 MB, the row says the download stops there.

## Offline areas

- Opens after **Download**, from the **Layers** sheet and from the offline chip.
- Each area is a card with its name, detail, progress or size, and **Pause** or **Resume**, **Show on map** and **Delete**. A problem is said in words on the card.
- A line at the bottom gives the space the map files take, split into areas and viewed map, with **Clear viewed**, which asks first.
- **Delete** asks first. It also clears the detail kept from places viewed recently, because MapLibre frees space only that way.

## States

| Screen | Loading | Empty | Error | Offline |
|---|---|---|---|---|
| Map | Overview shows at once | Not applicable | "Map can't be drawn on this device." Times still work | Chip. "No detail here" outside saved areas, and where a saved tile is stretched by three zooms or more |
| Point panel | Last values, dimmed | Not applicable | "No time zone found. Showing UTC" with **Choose zone** | No change |
| Search | Results appear as you type | "No match. Try a nearby town, or enter coordinates" | "Search data is missing. Reinstall the app" | No change |
| Places | None. Data is local | "Add a place to see its time here" with **Add place** | Row shows UTC and a warning | No change |
| Position | "Searching for GPS" with elapsed time | Permission request with a reason | "Location is off" with **Open settings** | No change |
| Offline areas | Nothing for a moment | "Download an area before you lose signal" with **Choose area** | Card shows the reason and the fix | "Waiting for the internet. It goes on by itself." |

## Position screen

Order from top to bottom: coordinates with copy, local time with its basis, UTC, operational time if set, speed and course, accuracy and fix age, zone.

- Speed and course carry the label "Estimated from phone GPS".
- While stationary, course shows a dash and speed shows "Under 1.9 kn", because a slow drift also counts as stationary.
- A fix older than 30 seconds turns to the warning colour and shows its age.
- One line at the bottom reads "Not for navigation".

## Compare

Opens from Places and stays in that tab. Every row is a bar over the same 24 real hours, starting at the device's current hour. The first two rows are the device and UTC, then the saved places in their own order.

- The marks on a bar are that row's own midnight, 6, 12 and 18 hours. Midnight shows the weekday.
- The brighter part is 6:00 to 18:00 on that row's clock. It is not sunrise to sunset, which comes with phase 8.
- The slider moves every row in steps of 15 minutes. Dragging or tapping a bar does the same. **Back to now** follows the clock again.
- A row says so when its clocks change within the 24 hours.

## Time wording

| Situation | Text |
|---|---|
| On land | `Asia/Manila`, "UTC+8" |
| At sea | "Estimated zone, UTC+8" and "Ship's time may differ" |
| Overlapping claims | "2 zones are used here" and a list |
| Other day | "Tomorrow" or "Yesterday" beside the time |
| Difference | "3 h 30 min ahead of your device" |

## Onboarding

One screen names the three things the app does with the icon and name of their tab, says what works without internet, and offers **Start**. "Not for navigation" stays in view above the button at every size. It asks for no permission. The app requests location only when the user opens Position or taps **Locate me**.

## Accessibility

- TalkBack users cannot pan precisely, so every selection can also be made by search or coordinate entry.
- The point panel announces changes once the map settles, not during a drag.
- Reordering has "Move up" and "Move down" actions.
- At 200% text size, rows wrap and never cut off a time or an offset.
