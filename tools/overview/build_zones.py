"""Turn the engine's zone polygons into border-line tiles for the time zone overlay.

Usage: python -I build_zones.py <zones.geojson> <zones.pmtiles> [maxzoom=5]
Every border is drawn once. `kind` is `land`, `sea` (between two nautical zones) or `coast` (a country's waters
against the open sea). Same input gives the same bytes.
"""
import gzip
import json
import math
import sys
from collections import defaultdict

import mapbox_vector_tile as mvt
import shapely
from pmtiles.tile import Compression, TileType, zxy_to_tileid
from pmtiles.writer import Writer
from shapely.geometry import LineString, MultiLineString
from shapely.ops import linemerge

EXTENT = 4096
BUFFER = 64
MAX_LAT = 85.0511287


def segments(features):
    """Undirected segment -> the set of zones it bounds. Neighbouring zones share exact vertices."""
    found = defaultdict(set)
    for feature in features:
        for polygon in feature['geometry']['coordinates']:
            for ring in polygon:
                for a, b in zip(ring, ring[1:]):
                    if a != b:
                        found[tuple(sorted((tuple(a), tuple(b))))].add(feature['properties']['tzid'])
    return found


def on_map_edge(segment):
    (lon1, lat1), (lon2, lat2) = segment
    return (abs(lon1) == 180 and lon1 == lon2) or (abs(lat1) == 90 and lat1 == lat2)


def date_line(found):
    """Polygons are cut at 180°, so a border there has one zone on each side of the map. Keep the parts that differ."""
    sides = {180: [], -180: []}
    for ((lon, lat1), (lon2, lat2)), zones in found.items():
        if abs(lon) == 180 and lon == lon2:
            sides[lon].append((lat1, lat2, zones))

    def at(lon, lat):
        return {z for low, high, zones in sides[lon] if low < lat < high for z in zones}

    lats = sorted({lat for side in sides.values() for low, high, _ in side for lat in (low, high)})
    for low, high in zip(lats, lats[1:]):
        east, west = at(180, (low + high) / 2), at(-180, (low + high) / 2)
        if east and west and east != west:
            for lon in (180, -180):
                yield ((lon, low), (lon, high)), east | west


def kind(zones):
    nautical = sum(z.startswith('Etc/GMT') for z in zones)
    return 'land' if nautical == 0 else 'sea' if nautical == len(zones) else 'coast'


def mercator(point):
    """World coordinates from 0 to 1, y down."""
    lon, lat = point
    lat = math.radians(max(-MAX_LAT, min(MAX_LAT, lat)))
    return lon / 360 + 0.5, 0.5 - math.asinh(math.tan(lat)) / (2 * math.pi)


def borders(features):
    found = segments(features)
    by_kind = defaultdict(list)
    inside = ((s, z) for s, z in found.items() if not on_map_edge(s))
    for segment, zones in [*inside, *date_line(found)]:
        a, b = map(mercator, segment)
        if a != b:
            by_kind[kind(zones)].append((a, b))
    return {k: linemerge(MultiLineString(sorted(v))) for k, v in sorted(by_kind.items())}


def lines(geometry):
    return [g for g in getattr(geometry, 'geoms', [geometry]) if isinstance(g, LineString) and not g.is_empty]


def tiles(lines_by_kind, maxz):
    for z in range(maxz + 1):
        n = 2 ** z
        unit = 1 / (n * EXTENT)
        pad = BUFFER * unit
        trees = {}
        for k, geometry in lines_by_kind.items():
            kept = [g for g in lines(geometry.simplify(unit)) if g.length > unit]
            trees[k] = kept, shapely.STRtree(kept)
        for x in range(n):
            for y in range(n):
                box = (x / n - pad, y / n - pad, (x + 1) / n + pad, (y + 1) / n + pad)
                features = []
                for k, (kept, tree) in trees.items():
                    parts = []
                    for i in sorted(tree.query(shapely.box(*box))):
                        for part in lines(shapely.clip_by_rect(kept[i], *box)):
                            points = []
                            for px, py in part.coords:
                                q = round((px * n - x) * EXTENT), round((py * n - y) * EXTENT)
                                if not points or q != points[-1]:
                                    points.append(q)
                            if len(points) > 1:
                                parts.append(points)
                    if parts:
                        features.append({'geometry': MultiLineString(parts), 'properties': {'kind': k}})
                if features:
                    yield zxy_to_tileid(z, x, y), mvt.encode(
                        [{'name': 'zone_border', 'features': features}],
                        default_options={'y_coord_down': True, 'extents': EXTENT})


def main(src_path, dst_path, maxz):
    with open(src_path, encoding='utf-8') as f:
        lines_by_kind = borders(json.load(f)['features'])
    with open(dst_path, 'wb') as o:
        writer = Writer(o)
        count = 0
        for tile_id, data in sorted(tiles(lines_by_kind, maxz)):
            writer.write_tile(tile_id, gzip.compress(data, 9, mtime=0))
            count += 1
        writer.finalize({
            'tile_type': TileType.MVT, 'tile_compression': Compression.GZIP, 'min_zoom': 0, 'max_zoom': maxz,
            'min_lon_e7': -1800000000, 'min_lat_e7': -850511287, 'max_lon_e7': 1800000000, 'max_lat_e7': 850511287,
            'center_zoom': 0, 'center_lon_e7': 0, 'center_lat_e7': 0,
        }, {
            # MapLibre's credits dialog lists only links.
            'attribution': '<a href="https://github.com/evansiroky/timezone-boundary-builder">Timezone Boundary Builder</a>',
            'name': 'MariTime time zone borders', 'minzoom': '0', 'maxzoom': str(maxz),
            'vector_layers': [{'id': 'zone_border', 'fields': {'kind': 'String'}, 'minzoom': 0, 'maxzoom': maxz}],
        })
    print(dst_path, count, 'tiles')


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2], int(sys.argv[3]) if len(sys.argv) > 3 else 5)
