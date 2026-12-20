# Data flow

## Selecting a point on the map

```mermaid
sequenceDiagram
  participant U as User
  participant M as MapLibre
  participant V as MapViewModel
  participant E as Rust engine
  participant P as Place index
  U->>M: Drags the map
  M->>V: Centre coordinate, every frame
  V-->>U: Coordinates update at once
  V->>E: Resolve zone, at most 10 times a second
  E-->>V: ZoneResolution
  V->>E: Zone snapshot, only if the zone changed
  E-->>V: Offset and expiry
  V-->>U: Zone, offset and time update
  M->>V: Camera settled
  V->>P: Nearest place
  P-->>V: "12 km from Cebu City, Philippines"
  V-->>U: Place name updates
```

A newer position cancels older work. The panel keeps the last resolved values, dimmed, until new ones arrive. It never shows a blank or a spinner during a drag.

Place text always says "near". The nearest place can be across a border, so the app does not claim that the point lies in that country.

## Time zone pipeline

```mermaid
flowchart LR
  A["Coordinate"] --> B{"Valid?"}
  B -- no --> X["Typed error"]
  B -- yes --> C["Zone names at point"]
  C -- none --> U["Unresolved"]
  C -- "one, land" --> L["Land"]
  C -- "one, ocean" --> N["Nautical estimate"]
  C -- several --> O["Overlapping"]
  L --> S["Snapshot from newest rules"]
  N --> S
  O --> S
```

The engine compares the version of Android's time zone rules with its bundled version and uses the newer one. Device time is the exception. It always uses Android's own offset, so it matches the status bar.

## Clock ticks

```mermaid
flowchart LR
  T["One ticker"] --> F["Now"]
  S["Snapshots by zone"] --> C["Now plus offset"]
  F --> C --> R["Each clock row reads its own text"]
  B["Time or zone changed broadcast"] --> S
```

The ticker runs each minute, or each second when a screen shows seconds. It stops when the app is not visible.

## Position

```mermaid
stateDiagram-v2
  [*] --> NoPermission
  NoPermission --> LocationOff: granted, location off
  NoPermission --> Searching: granted
  LocationOff --> Searching: turned on
  Searching --> Fix: first fix
  Fix --> Fix: new fix
  Fix --> Stale: no fix for 30 s
  Stale --> Fix: new fix
  Fix --> NoPermission: revoked
```

Thirty seconds is a starting value. Phase 7 tunes it on a real device.

## Downloading a region

```mermaid
stateDiagram-v2
  [*] --> Downloading: user taps Download, with enough free space
  Downloading --> Downloading: network lost, goes on when it returns
  Downloading --> Paused: user, or Android ended the app
  Paused --> Downloading: user taps Resume
  Downloading --> Complete
  Downloading --> StorageFull: under 200 MB free
  Downloading --> ProviderError: three errors
  Downloading --> SizeLimit: 45 MB
  StorageFull --> Downloading: user taps Resume
  ProviderError --> Downloading: user taps Resume
```

Every state can also be deleted. After a restart nothing downloads until the user taps Resume, because ship internet can cost money. The names are those of `AreaStatus`.
