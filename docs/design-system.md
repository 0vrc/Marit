# Design system

The sea carries the colour and the land stays quiet. Orange marks where you are pointing. Numbers come first. Colour carries meaning and never decorates.

The tokens live in `app/src/main/java/com/maritime/app/ui/theme/`. If this page and the code disagree, the code is right and this page needs a fix.

## Why this direction

On 2026-12-16 the user handed over the colour decision. Three directions were drawn on the same map screen, each in dark and light.

| Direction | Result |
|---|---|
| **Lit water**: blue sea, quiet land, orange pointer | Chosen. Land and sea separate at a glance in both themes, and the pointer is easy to find |
| Muted cyan, from the specification | At night the land, the sea and the buttons merge. The cyan pointer is easy to lose on a blue-green map |
| Paper chart: buff land, magenta pointer | Good by day. At night the land turns brown and the buttons disappear |

Contrast values were computed with the WCAG formula. Text reaches at least 4.5 on every surface. Coastlines, borders, field outlines and the pointer reach at least 3.0. The palette has been seen on the emulator, but not on a real phone or in sunlight.

## Colour tokens

Names in the first column are Material roles, read through `MaterialTheme.colorScheme`.

| Role | Dark | Light Instrument | Use |
|---|---|---|---|
| `background` | `#071017` | `#F3F7F8` | Screens |
| `surface` | `#0D1A23` | `#FFFFFF` | Panels, cards |
| `surfaceVariant` | `#152733` | `#E3ECEF` | Sheets, selected rows |
| `onSurface` | `#F2F7F8` | `#0C2230` | Times, names |
| `onSurfaceVariant` | `#9DB3BE` | `#4A606C` | Labels, metadata |
| `primary` | `#FF8A5C` | `#B83A10` | Crosshair, current tab, actions |
| `onPrimary` | `#2A0D02` | `#FFFFFF` | Text on orange |
| `outlineVariant` | `#21343F` | `#CFDCE1` | Decorative lines only |
| `outline` | `#5C8094` | `#5F7987` | Borders of fields and buttons |
| `error` | `#FF9DA3` | `#A3243B` | Failures |

Two status colours are chosen but not in the code, because nothing uses them yet. Warning is `#F2C14E` in dark and `#785400` in light. Success is `#7FD1A0` in dark and `#1F6B45` in light.

Status always pairs colour with an icon or a word. This matters most for errors, because the error red and the orange accent are related hues. `surfaceTint` is set in both schemes, because Material otherwise tints raised surfaces with the orange of `primary`. Material dynamic colour is off, because it would replace this palette with the user's wallpaper colours.

## Map colours

Read these through `MaterialTheme.mapColors`.

| Feature | Dark | Light |
|---|---|---|
| Sea | `#0F3A52` | `#A5D3E2` |
| Land | `#0A141B` | `#FCFBF6` |
| Coastline | `#5F93AB` | `#3F7085` |
| Border | `#54707E` | `#6F7F86` |
| Time zone border | `#C3A6FF` | `#6B3FB8` |
| Main road | `#4A6070` | `#B9B3A2` |
| Minor road | `#2C3F4A` | `#DEDACD` |
| Place label | `#E6EFF2` | `#0C2230` |
| Water label | `#9CCADD` | `#1C5068` |
| Daylight bar, day | `#8FD0E6` | `#A5D3E2` |
| Daylight bar, twilight | `#2F6C8A` | `#4C8BA5` |
| Daylight bar, night | `#2F4A59` | `#16384B` |

Roads stay fainter than the coast, and ferry routes are a dashed coast colour at half strength, because a port can have dozens of them.

Borders are thin, and dashed where the data marks a dispute. Neighbouring daylight bar colours do not all reach 3.0 against each other, so the bar also needs the sunrise and sunset times as text.

## Typography

The typeface is **IBM Plex Sans**, under the SIL Open Font License. Four open typefaces were compared with the same clock and coordinate samples, rendered in a desktop browser.

| Typeface | Result |
|---|---|
| **IBM Plex Sans** | Chosen. Open figures, a serif on the 1 and the capital I, and even spacing in coordinates |
| B612 | Distinct letters, but wide. It has only two weights |
| Barlow, Barlow Semi Condensed | Compact, but 1, I and l look alike, and the degree and minute marks space unevenly |

Equal-width digits are on in every style, so a clock does not shake as it ticks.

| Material style | Size and line height | Use |
|---|---|---|
| `displayLarge` | 52 / 58 | Selected time |
| `displayMedium` | 32 / 38 | Clock rows, position |
| `titleLarge` | 22 / 28 | Screen and place names |
| `titleMedium` | 16 / 24 | Row titles, dates |
| `bodyLarge` | 16 / 24 | Text, coordinates |
| `bodyMedium` | 15 / 22 | Secondary text |
| `labelMedium` | 13 / 18 | Metadata |

Sizes are in sp. No text is smaller than 13 sp. Headings use sentence case.

## Space, shape and depth

- Spacing steps are 4, 8, 12, 16, 24 and 32 dp. Screen margins are 16 dp.
- Corners are 4 dp for fields and chips, 12 dp for cards and panels, and 20 dp for the top of sheets. No other values.
- Separate layers with surface colour first and a divider second. Only elements that float over the map have a shadow.
- Touch targets are at least 48 dp. Map controls are 56 dp.

## Icons

Use one outlined set with a 24 dp grid and a 1.75 dp stroke. Start from Material Symbols and draw only what is missing: crosshair, twilight phases and operational time.

## Components

| Component | Variants and states |
|---|---|
| `TimeDisplay` | Hero, large, inline. Shows its time basis. Shows an estimate mark when needed |
| `TimeBasisTag` | Device, geographic, UTC, operational |
| `CoordinateText` | Three formats. Copy action |
| `PlaceRow` | Saved, search result, clock. Drag handle in edit mode |
| `PointPanel` | Collapsed, open. Resolving, resolved, estimate, overlapping, unresolved |
| `StatusChip` | Offline, searching for GPS, stale fix, no detail |
| `DaylightBar` | 24 hours with day, twilight and night. Polar day and polar night |
| `RegionCard` | Each download state |
| `SearchField` | Empty, typing, results, no results, coordinate recognised |
| `MapControl` | Default, active, disabled |
| `EmptyState` | Title, one sentence, one action |
| `ConfirmDialog` | Standard, destructive |
| `AppBar` and `BottomBar` | Three destinations |

Each component has previews for both themes, 200% text size and right-to-left layout.

## The signature element

A thin hour scale runs along the bottom edge of the map, like the border of a paper chart. It shows the nautical hour for the longitudes in view, and slides as the map moves. It answers "what time is it over there" before the user selects anything.

Prototype it in Phase 3. If it is unclear or crowds the screen, drop it. Nothing depends on it.
