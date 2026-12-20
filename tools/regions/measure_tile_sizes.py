"""Prints the tile sizes used by app/.../regions/RegionTiles.kt, and how well they predict other ports.

Reads only the index of OpenFreeMap's planet file, by range request. It downloads no map tiles.
Needs `pmtiles` and `mercantile`. Run from the repo root: python -I tools/regions/measure_tile_sizes.py <planet url>
"""
import functools
import math
import random
import sqlite3
import sys
import urllib.request
from concurrent.futures import ThreadPoolExecutor

import mercantile
from pmtiles.tile import deserialize_directory, deserialize_header, find_tile, zxy_to_tileid

URL = sys.argv[1]
PORT = 2
SIDES_KM = (10, 30, 80)
ZOOMS = range(15)
# A download starts here, because the app has the zooms below it built in.
FIRST_ZOOM = 6
PORTS = 60


@functools.lru_cache(None)
def read(offset, length):
    request = urllib.request.Request(
        URL, headers={"Range": f"bytes={offset}-{offset + length - 1}", "User-Agent": "tile-size-sampler/1"}
    )
    with urllib.request.urlopen(request, timeout=60) as response:
        data = response.read()
    assert len(data) == length
    return data


@functools.lru_cache(None)
def directory(offset, length):
    return deserialize_directory(read(offset, length))


header = deserialize_header(read(0, 127))


def tile_bytes(tile):
    tile_id = zxy_to_tileid(tile.z, tile.x, tile.y)
    offset, length = header["root_offset"], header["root_length"]
    while True:
        entry = find_tile(directory(offset, length), tile_id)
        if entry is None:
            return 0
        if entry.run_length:
            return entry.length
        offset, length = header["leaf_directory_offset"] + entry.offset, entry.length


def region(west, south, east, north):
    """(tile count, total bytes) for each zoom."""
    tiles = [list(mercantile.tiles(west, south, east, north, [z])) for z in ZOOMS]
    return [(len(t), sum(map(tile_bytes, t))) for t in tiles]


def around(job):
    (latitude, longitude), side = job
    dy = side / 2 / 111.32
    dx = dy / math.cos(math.radians(latitude))
    return region(longitude - dx, latitude - dy, longitude + dx, latitude + dy)


def sample(ports):
    with ThreadPoolExecutor(4) as pool:
        return list(pool.map(around, [(p, side) for p in ports for side in SIDES_KM]))


def quantile(values, p):
    return sorted(values)[int(p * len(values))]


if __name__ == "__main__":
    print("Spike S1 saved 64 tiles and 4.60 MB here:", [sum(c) for c in zip(*region(123.85, 10.25, 123.95, 10.35))])
    database = sqlite3.connect("app/src/main/assets/search/places.db")
    # Away from the poles and the 180 degree meridian, where a box around the port would not be a plain rectangle.
    ports = database.execute(
        "select latitude, longitude, score from place where kind = ? and abs(latitude) < 80 and abs(longitude) < 177 order by id",
        (PORT,),
    ).fetchall()
    largest = max(score for *_, score in ports)
    every = random.Random(9).sample([p[:2] for p in ports], 2 * PORTS)
    large = random.Random(9).sample([p[:2] for p in ports if p[2] == largest], 2 * PORTS)
    # Most ports in the index are small, but people mostly download large ones, where tiles hold far more.
    # So the bottom of the range comes from all ports and the top from the largest.
    low, high = (
        [round(quantile([r[z][1] / r[z][0] for r in built], p) / 100) * 100 for z in ZOOMS]
        for built, p in ((sample(every[:PORTS]), 0.1), (sample(large[:PORTS]), 0.95))
    )
    print("low ", low)
    print("high", high)
    for name, others in (("all", every[PORTS:]), ("the largest", large[PORTS:])):
        below = above = total = 0
        for r in sample(others):
            for detail in (10, 12, 14):
                counted = list(zip(r, low, high))[FIRST_ZOOM : detail + 1]
                actual = sum(size for (_, size), _, _ in counted)
                below += actual < sum(n * b for (n, _), b, _ in counted)
                above += actual > sum(n * b for (n, _), _, b in counted)
                total += 1
        print(f"{name} other ports: {total} estimates, {below} smaller than the range, {above} larger")
