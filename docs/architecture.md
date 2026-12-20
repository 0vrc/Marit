# Architecture

MariTime is one Android app with a Rust library inside it. There is no server. Decisions and their reasons are in [architecture-decisions](architecture-decisions/README.md).

## Structure

```mermaid
flowchart TB
  subgraph app[":app"]
    UI["Compose screens by feature"] --> VM["ViewModels"]
    VM --> REPO["Repositories"]
    MAP["Map host, wraps MapView"]
    UI --> MAP
    REPO --> DB[("Room 3")]
    REPO --> DS[("DataStore")]
    REPO --> LOC["LocationSource"]
    REPO --> OFF["RegionDownloader"]
  end
  DSYS[":designsystem tokens and components"] --> UI
  subgraph engine[":engine"]
    KAPI["Kotlin API"] --> BIND["UniFFI bindings"]
  end
  REPO --> KAPI
  BIND --> FFI["maritime-ffi"]
  FFI --> CORE["maritime-core: timezone, sun, geodesy, coordinates"]
  MAP --> ML["MapLibre Native"]
  OFF --> ML
  ML --> OV[("Overview map, bundled")]
  ML --> OFM["OpenFreeMap"]
```

## Project layout

```text
MariTime/
  app/            screens by feature: map, places, position, settings, regions
                  plus data/, location/, map/ for shared code
  designsystem/   tokens, type, components. No feature knowledge
  engine/         Gradle build of the Rust library, generated bindings, Kotlin wrapper
  rust/
    maritime-core/   pure logic, no Android or UniFFI types
    maritime-ffi/    UniFFI exports only
  tools/          scripts that build the overview map and the place index
  docs/
```

The specification suggests ten Gradle modules and six crates and allows changes. This plan uses three modules and two crates. `engine` is separate because it has its own build and generated code. `designsystem` is separate so that it cannot depend on features. The other suggested modules would add build files without enforcing anything new. The Gradle project stays at the root because moving it into `android/` would change every path for no gain.

## Who owns what

| Owner | Responsibility |
|---|---|
| Kotlin | Lifecycle, screens, navigation, permissions, GPS, storage, downloads, network state, text formatting for the user's locale |
| Rust | Coordinate parsing and checks, zone lookup, offsets and transitions, sun events, distance, bearing, day and night outline |
| MapLibre | Rendering, gestures, camera, layers, offline tile storage |

## The Kotlin and Rust boundary

The engine exposes a small set of synchronous functions. Kotlin calls them on a background dispatcher.

| Call | Input | Result |
|---|---|---|
| Parse coordinates | Text | A valid coordinate, or a typed error |
| Resolve zone | Coordinate | `ZoneResolution` |
| Zone snapshot | Zone, instant | Offset, abbreviation, daylight saving flag, and the instant it stops being valid |
| Local to UTC | Zone, local date and time | One instant, two instants, or "this time does not exist" |
| Sun day | Coordinate, zone, instant | `SunDay` for the local date at that instant |
| Distance and bearing | Two coordinates | Metres and degrees |
| Night outline | Instant | Polygon points for the map overlay |
| Data versions | None | Boundary data and rules versions |

**Clocks do not call Rust every second.** A zone snapshot holds an offset and an expiry. Kotlin adds the offset to the current instant and asks for a new snapshot only after expiry. One shared ticker drives every clock on screen.

### Core types

`ZoneResolution` has four cases, and the screen handles each one.

| Case | Meaning | Screen |
|---|---|---|
| `Land` | One zone contains the point | Zone and local time |
| `Overlapping` | Several zones claim the point | All candidates, none preferred |
| `Nautical` | Open sea | "Estimated, UTC+8", with UTC and a manual choice |
| `Unresolved` | No answer | UTC and a manual choice |

`TimeBasis` labels every displayed time as device, geographic, UTC or operational. A time without a basis cannot reach the screen.

Operational time is either an IANA zone or a fixed offset. Ships set clocks by whole or half hours, so a fixed offset is the true value here and not a shortcut.

`SunDay` holds the start and end of the local day, the solar noons, and one `HorizonDay` each for sunrise and sunset, civil, nautical and astronomical twilight. A `HorizonDay` is always above, always below, or the lists of rises and sets. A missing sunrise is a state and never a null time. Near the polar circles a day can have two sunsets, or a sunset and no sunrise.

### Errors

Rust returns typed errors at the boundary and does not panic on user input. The Kotlin wrapper turns them into UI states. If the native library fails to load, the app shows a blocking error screen with the reason, because nothing useful works without it.

## Screen state

Each screen has one `ViewModel` that exposes one immutable state through `StateFlow`. States are sealed types with loading, content and error cases. Composables receive state and send events. Navigation 3 holds the back stack.

## Map host

- One composable wraps `MapView` and forwards lifecycle events.
- The map stays alive while the user switches tabs, so the camera and tiles survive.
- The map reports camera movement as a stream. The crosshair coordinate updates every frame in Kotlin. Zone lookup runs at most ten times a second while moving and once when the camera settles.
- A theme change swaps the style and then re-adds the app's own sources. The camera does not move.

## Location

`LocationManager` supplies GPS fixes while the Position screen or the map locator is visible. `LocationSource` turns fixes into a `PositionState`: no permission, location off, searching, fix, or stale fix.

Movement has three states: moving, stationary and unknown. The rule (`position/Movement.kt`) averages the last five reported speeds. Moving starts at 1.0 m/s and stops below 0.5 m/s, so the state does not flicker. Without a usable speed for ten seconds, or with a fix older than 30 seconds, the state is unknown. Course shows only while moving.

## Network

The app listens to Android's connectivity callback and shows an offline chip. It does not block map use. The overview layer is always local, so losing the network never empties the map.

## Future vessel data

AIS is not built. Two choices keep it possible. Map overlays are added through one layer registry, and the user's own position has its own type. No vessel interface exists until there is a real provider to shape it.

## Versions and identity

The app name and application ID each live in one place in the build. The Kotlin package name does not need to match the application ID.
