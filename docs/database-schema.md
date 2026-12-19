# Database schema

Room 3 stores the user's places and regions. DataStore holds settings. MapLibre keeps its own tile database, which the app does not read directly. A second, read-only SQLite file holds the place index.

## User database

```mermaid
erDiagram
  PLACE_GROUP ||--o{ SAVED_PLACE : contains
  PLACE_GROUP {
    long id PK
    string name
    int sort_order
  }
  SAVED_PLACE {
    long id PK
    string name
    double latitude
    double longitude
    string zone_id "IANA, from the engine at save time"
    long group_id FK "nullable"
    int sort_order
    long created_at
  }
  OFFLINE_REGION {
    long id PK
    string name
    string provider
    double north
    double south
    double east
    double west
    int max_zoom
    long maplibre_region_id "nullable"
    string status
    long bytes
    long created_at
  }
  RECENT_SEARCH {
    long id PK
    string label
    double latitude
    double longitude
    long searched_at
  }
```

| Choice | Reason |
|---|---|
| One table for saved places and clocks | A clock is a saved place, and the Places screen shows both. Two tables would duplicate names and coordinates |
| `zone_id` is never null | The engine always gives one: the land zone, the nautical `Etc/GMT±N` zone at sea, or the first candidate where zones overlap |
| No `country_code` yet | The place index does not exist yet (6.1), so nothing could fill it |
| No `zone_chosen_by_user` yet | There is no zone chooser yet, so the engine always chooses |
| No `clock_order` | Every saved place is a clock, so `sort_order` is the clock order |
| `place_group.name` is unique, and `group_id` is `ON DELETE SET NULL` | Deleting a group keeps its places. A group left empty by a delete or edit is removed in the same transaction |
| `west` can exceed `east` | Regions may cross the 180° meridian |
| No position history table | The app does not keep GPS history |
| `status` records only lasting states | Live progress comes from MapLibre. Startup compares both and repairs differences |
| Recent searches keep the newest 20 | Enough to be useful, and easy to clear |

## Settings in DataStore

Theme, clock format, units, coordinate format, operational time, last camera, onboarding state and tracking preferences. The specification lists these as tables. They are single values, so a table adds nothing.

## Place index

A script in `data-tools` builds this file from GeoNames and the World Port Index. The app ships it as an asset and opens it read-only.

| Column | Use |
|---|---|
| `name`, `ascii_name`, `alternate_names` | Full-text search |
| `kind` | Country, city, town or port |
| `country_code`, `admin_name` | Telling apart places with the same name |
| `latitude`, `longitude` | Selection and nearest-place lookup |
| `population` | Ranking |

An R-tree index on position makes the nearest-place lookup fast. Phase 4 confirms that the chosen SQLite build includes FTS5 and R-tree.

## Safety

- Export every schema version to source control and test each migration from a database file created by the older version.
- Run reorder and group deletion inside transactions. Deleting a group keeps its places.
- Check coordinates when they enter the app, before they reach the database.
- Android backup includes the user database and settings. It excludes map tiles and the place index, which can be downloaded or rebuilt.
- "Delete all my data" clears the database, settings, regions and map cache.
