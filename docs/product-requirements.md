# Product requirements

Each requirement has an ID that [roadmap.md](roadmap.md) and [testing.md](testing.md) cite. "MVP" means required for launch.

## Functional requirements

### Map

| ID | Requirement | Scope |
|---|---|---|
| MAP-1 | Pan, pinch zoom, double-tap zoom, rotate, compass reset | MVP |
| MAP-2 | A fixed centre crosshair selects the point under it as the map moves | MVP |
| MAP-3 | Tap or long-press moves the crosshair to that point | MVP |
| MAP-4 | The information panel shows place, country or region, coordinates, IANA zone, UTC offset, local time, date, weekday and difference from device time | MVP |
| MAP-5 | The panel collapses to one line | MVP |
| MAP-6 | Dark and light map styles with labels, borders and coastlines | MVP |
| MAP-7 | Day and night overlay | MVP |
| MAP-8 | Markers for GPS position, selected point and saved places | MVP |
| MAP-9 | Time zone boundary overlay | MVP, last in its phase |
| MAP-10 | Vessel overlay | Future |

### Time

| ID | Requirement | Scope |
|---|---|---|
| TIME-1 | Resolve coordinates to an IANA zone offline | MVP |
| TIME-2 | Compute local time, offset and daylight saving from IANA rules, including historical dates | MVP |
| TIME-3 | Keep device time, geographic estimate, UTC and operational time distinct and labelled | MVP |
| TIME-4 | At sea, show the nautical zone as an estimate, always show UTC, and offer a manual choice | MVP |
| TIME-5 | Show every candidate zone where zones overlap | MVP |
| TIME-6 | Let the user set operational time as an IANA zone or a fixed UTC offset | MVP |

### Position

| ID | Requirement | Scope |
|---|---|---|
| POS-1 | Show coordinates, accuracy, fix age, local time, UTC and zone | MVP |
| POS-2 | Show estimated speed and course, labelled as phone GPS estimates | MVP |
| POS-3 | Show moving, stationary or unknown | MVP |
| POS-4 | Copy coordinates. Enter coordinates by hand | MVP |
| POS-5 | Stop location updates when the Position screen and map locator are not visible | MVP |
| POS-6 | User-started continuous tracking with a visible notification | MVP, separable. See ADR 0007 |

### Clock, saved places and search

| ID | Requirement | Scope |
|---|---|---|
| CLK-1 | Add, remove and reorder clocks. Show time, date, weekday, offset, difference and previous or next day | MVP |
| CLK-2 | Compare zones on a shared 24-hour scale | MVP |
| CLK-3 | Organise saved places in groups | MVP |
| SRCH-1 | Offline search for countries, cities, towns, ports, coordinates and saved places | MVP |
| SRCH-2 | Accept decimal degrees, degrees and decimal minutes, and degrees, minutes and seconds | MVP |
| SRCH-3 | Airports | Future |
| SRCH-4 | Online geocoding provider | Future |

### Sun

| ID | Requirement | Scope |
|---|---|---|
| SUN-1 | Sunrise, sunset, solar noon, day length, and civil, nautical and astronomical twilight | MVP |
| SUN-2 | Explicit polar day and polar night states | MVP |

### Offline maps

| ID | Requirement | Scope |
|---|---|---|
| OFF-1 | A world overview map that works on first launch with no network | MVP |
| OFF-2 | Download a custom rectangle, a port, an island or a suggested region anywhere in the world | MVP, within provider limits |
| OFF-3 | Choose detail level. Show tile count and estimated size before download | MVP |
| OFF-4 | Progress, pause, resume, cancel, delete and storage total | MVP |
| OFF-5 | Keep the camera, selection and all calculations when the network drops | MVP |
| OFF-6 | Show overview detail where no region is saved, and say so | MVP |
| OFF-7 | Whole countries at full detail | Future. Needs hosted map files. See ADR 0004 |

### Settings

| ID | Requirement | Scope |
|---|---|---|
| SET-1 | Dark by default. Light Instrument and follow-system options | MVP |
| SET-2 | 12 or 24 hour time, coordinate format, distance and speed units | MVP |
| SET-3 | Clear recent searches, map cache, regions, or all app data | MVP |
| SET-5 | Turn off online map tiles and use saved and overview maps only | MVP |
| SET-4 | Licences, data sources and a "not for navigation" notice | MVP |

## Non-functional requirements

Targets are proposed budgets. None has been measured yet.

| ID | Requirement | Target |
|---|---|---|
| NFR-1 | Zone resolution and local time, engine call end to end | Under 5 ms at p95 on a mid-range arm64 phone |
| NFR-2 | Map frames while panning | 90% of frames within 16.7 ms on the same phone |
| NFR-3 | Cold start to an interactive map | Under 2 s on the same phone, release build |
| NFR-4 | Download size from Play, arm64 | Under 60 MB including the overview map |
| NFR-5 | Accessibility | WCAG 2.2 AA contrast, 48 dp targets, usable at 200% font size, TalkBack path for every task |
| NFR-6 | Devices | Android 8.0 (API 26) and later, 64-bit |
| NFR-7 | Large screens | Adapts to any window size. Android 17 ignores orientation locks at 600 dp and wider |
| NFR-8 | Native libraries | 16 KB page alignment |
| NFR-9 | Privacy | No GPS coordinate leaves the device |
