"""Cut an OpenMapTiles PMTiles extract down to the layers and fields the overview map draws.

Usage: python -I build_overview.py <extract.pmtiles> <overview.pmtiles> [maxzoom=5]
Same input gives the same bytes: tiles are written in tile-id order and gzip mtime is 0.
"""
import gzip
import sys

import mapbox_vector_tile as mvt
from pmtiles.reader import MmapSource, Reader, all_tiles
from pmtiles.tile import Compression, TileType, zxy_to_tileid
from pmtiles.writer import Writer

KEEP = {
    'water': {'class'},
    'landcover': {'class', 'subclass'},
    'boundary': {'admin_level', 'maritime', 'disputed'},
    'place': {'name', 'name_en', 'class', 'rank', 'capital', 'iso_a2'},
    'water_name': {'name', 'name_en', 'class'},
}


def slim(raw):
    tile = mvt.decode(raw, default_options={'y_coord_down': True})
    out = []
    for name, layer in tile.items():
        if name not in KEEP:
            continue
        feats = [
            {'geometry': f['geometry'],
             'properties': {k: v for k, v in f['properties'].items() if k in KEEP[name]},
             'id': f.get('id')}
            for f in layer['features']
        ]
        if feats:
            out.append({'name': name, 'features': feats, 'extent': layer.get('extent', 4096)})
    if not out:
        return None
    return mvt.encode(out, default_options={'y_coord_down': True, 'extents': out[0]['extent']})


def main(src_path, dst_path, maxz):
    with open(src_path, 'rb') as f, open(dst_path, 'wb') as o:
        reader = Reader(MmapSource(f))
        meta = reader.metadata()
        hdr = reader.header()
        writer = Writer(o)
        n = 0
        tiles = sorted(
            ((zxy_to_tileid(z, x, y), d) for (z, x, y), d in all_tiles(MmapSource(f)) if z <= maxz),
            key=lambda t: t[0])
        for tile_id, d in tiles:
            s = slim(gzip.decompress(d))
            if s:
                writer.write_tile(tile_id, gzip.compress(s, 9, mtime=0))
                n += 1
        meta['vector_layers'] = [l for l in meta.get('vector_layers', []) if l['id'] in KEEP]
        for l in meta['vector_layers']:
            l['fields'] = {k: v for k, v in l.get('fields', {}).items() if k in KEEP[l['id']]}
            l['maxzoom'] = maxz
        # The planet's metadata says maxzoom 14; MapLibre trusts it and asks for tiles that are not here.
        meta['minzoom'], meta['maxzoom'] = '0', str(maxz)
        writer.finalize({
            'tile_type': TileType.MVT, 'tile_compression': Compression.GZIP,
            'min_zoom': 0, 'max_zoom': maxz,
            'min_lon_e7': hdr['min_lon_e7'], 'min_lat_e7': hdr['min_lat_e7'],
            'max_lon_e7': hdr['max_lon_e7'], 'max_lat_e7': hdr['max_lat_e7'],
            'center_zoom': 0, 'center_lon_e7': 0, 'center_lat_e7': 0,
        }, meta)
    print(dst_path, n, 'tiles')


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2], int(sys.argv[3]) if len(sys.argv) > 3 else 5)
