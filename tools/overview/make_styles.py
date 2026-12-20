"""Write style-dark.json and style-light.json from one layer list, so the two themes cannot drift.

Usage: python -I make_styles.py <out_dir>
Colours come from docs/design-system.md, "Map colours".
"""
import json
import os
import sys

FONT = ['IBM Plex Sans Regular']
NAME = ['coalesce', ['get', 'name_en'], ['get', 'name']]

COLOURS = {
    'dark': dict(sea='#0F3A52', land='#0A141B', coast='#5F93AB', border='#54707E', place='#E6EFF2', water='#9CCADD', zone='#C3A6FF', road='#2C3F4A', main='#4A6070'),
    'light': dict(sea='#A5D3E2', land='#FCFBF6', coast='#3F7085', border='#6F7F86', place='#0C2230', water='#1C5068', zone='#6B3FB8', road='#DEDACD', main='#B9B3A2'),
}


# Detail starts where the bundled overview ends. `latest` is the provider's stable address; the dated one changes weekly.
DETAIL_TILES = 'https://tiles.openfreemap.org/planet/latest/{z}/{x}/{y}.pbf'
DETAIL_MIN_ZOOM, DETAIL_MAX_ZOOM = 6, 14
# Overview labels sit up to 150 m off. Below this zoom that is less than a line of text, so the detailed label hides the copy.
OVERVIEW_LABEL_MAX_ZOOM = 13
DETAIL_NAME = ['coalesce', ['get', 'name_en'], ['get', 'name:latin'], ['get', 'name']]


def classes(*names):
    return ['in', ['get', 'class'], ['literal', list(names)]]


def zoom(*stops):
    return ['interpolate', ['linear'], ['zoom'], *stops]


def style(name, c):
    def place(id_, flt, minzoom, size, **layout):
        return {
            'id': id_, 'type': 'symbol', 'source': 'overview', 'source-layer': 'place', 'minzoom': minzoom, 'maxzoom': OVERVIEW_LABEL_MAX_ZOOM,
            'filter': flt,
            'layout': {'text-field': NAME, 'text-font': FONT, 'text-size': size, 'text-max-width': 7,
                       'symbol-sort-key': ['get', 'rank'], **layout},
            'paint': {'text-color': c['place'], 'text-halo-color': c['land'], 'text-halo-width': 1.2},
        }

    # The app shows these when the user turns on time zone borders. A hidden layer loads no tiles.
    def zone_border(kind, width, opacity, minzoom=0):
        return {
            'id': f'zone-border-{kind}', 'type': 'line', 'source': 'zones', 'source-layer': 'zone_border', 'minzoom': minzoom,
            'filter': ['==', ['get', 'kind'], kind],
            'layout': {'line-join': 'round', 'visibility': 'none'},
            'paint': {'line-color': c['zone'], 'line-width': width, 'line-opacity': opacity},
        }

    def detail(id_, type_, source_layer, paint, minzoom=DETAIL_MIN_ZOOM, **rest):
        return {'id': id_, 'type': type_, 'source': 'detail', 'source-layer': source_layer, 'minzoom': minzoom, **rest, 'paint': paint}

    def detail_line(id_, source_layer, colour, width, flt, minzoom=DETAIL_MIN_ZOOM, dash=None):
        paint = {'line-color': c[colour], 'line-width': width, **({'line-dasharray': dash} if dash else {})}
        return detail(id_, 'line', source_layer, paint, minzoom, filter=flt, layout={'line-join': 'round', 'line-cap': 'butt' if dash else 'round'})

    def detail_label(id_, source_layer, flt, minzoom, size, colour='place', halo='land', **layout):
        return detail(id_, 'symbol', source_layer,
                      {'text-color': c[colour], 'text-halo-color': c[halo], 'text-halo-width': 1.2}, minzoom, filter=flt,
                      layout={'text-field': DETAIL_NAME, 'text-font': FONT, 'text-size': size, 'text-max-width': 7,
                              'symbol-sort-key': ['get', 'rank'], **layout})

    not_pool = ['!=', ['get', 'class'], 'swimming_pool']
    land_border = ['all', ['<=', ['get', 'admin_level'], 2], ['!=', ['get', 'maritime'], 1]]

    detail_shapes = [
        detail('detail-water', 'fill', 'water', {'fill-color': c['sea'], 'fill-antialias': False}, filter=not_pool),
        detail_line('detail-waterway', 'waterway', 'sea', zoom(10, 0.8, 14, 2.5), classes('river', 'canal'), 10),
        detail_line('detail-coastline', 'water', 'coast', zoom(6, 0.8, 14, 1.6), not_pool),
        detail('detail-pier-area', 'fill', 'transportation', {'fill-color': c['land'], 'fill-outline-color': c['coast']}, 12,
               filter=['all', classes('pier'), ['==', ['geometry-type'], 'Polygon']]),
        detail_line('detail-pier', 'transportation', 'coast', zoom(12, 1, 16, 4),
                    ['all', classes('pier'), ['==', ['geometry-type'], 'LineString']], 12),
        detail('detail-ferry', 'line', 'transportation', {'line-color': c['coast'], 'line-width': 0.7, 'line-opacity': 0.5, 'line-dasharray': [5, 4]},
               8, filter=classes('ferry')),
        detail_line('detail-road', 'transportation', 'road', zoom(12, 0.6, 16, 4), classes('minor', 'service', 'tertiary'), 12),
        detail_line('detail-road-main', 'transportation', 'main', zoom(7, 0.6, 12, 1.4, 16, 6),
                    classes('motorway', 'trunk', 'primary', 'secondary'), 7),
        detail_line('detail-border', 'boundary', 'border', zoom(6, 1.2, 12, 2), land_border + [['!=', ['get', 'disputed'], 1]]),
        detail_line('detail-border-disputed', 'boundary', 'border', zoom(6, 1.2, 12, 2), land_border + [['==', ['get', 'disputed'], 1]], dash=[3, 2]),
    ]
    detail_labels = [
        detail_label('detail-district', 'place', classes('suburb', 'quarter'), 12, 11),
        detail_label('detail-village', 'place', classes('village', 'hamlet'), 10, 11),
        detail_label('detail-island', 'place', classes('island', 'islet'), 8, 12),
        detail_label('detail-town', 'place', classes('town'), 7, zoom(7, 11, 12, 14)),
        detail_label('detail-city', 'place', classes('city'), 6, zoom(6, 13, 12, 17)),
        detail_label('detail-water-label', 'water_name', ['==', ['geometry-type'], 'Point'], 6, 13, 'water', 'sea', **{'text-letter-spacing': 0.15}),
    ]

    return {
        'version': 8,
        'name': f'MariTime {name}',
        'sources': {
            'overview': {'type': 'vector', 'url': 'pmtiles://asset://map/overview.pmtiles',
                         'attribution': '© OpenMapTiles © OpenStreetMap contributors'},
            'detail': {'type': 'vector', 'tiles': [DETAIL_TILES], 'minzoom': DETAIL_MIN_ZOOM, 'maxzoom': DETAIL_MAX_ZOOM,
                       'attribution': '<a href="https://openfreemap.org">OpenFreeMap</a>'},
            'detail-cover': {'type': 'geojson', 'data': {'type': 'FeatureCollection', 'features': []}},
            'zones': {'type': 'vector', 'url': 'pmtiles://asset://map/zones.pmtiles'}},
        'glyphs': 'asset://map/glyphs/{fontstack}/{range}.pbf',
        'layers': [
            {'id': 'background', 'type': 'background', 'paint': {'background-color': c['land']}},
            {'id': 'water', 'type': 'fill', 'source': 'overview', 'source-layer': 'water',
             'paint': {'fill-color': c['sea'], 'fill-antialias': False}},
            {'id': 'coastline', 'type': 'line', 'source': 'overview', 'source-layer': 'water',
             'paint': {'line-color': c['coast'], 'line-width': zoom(0, 0.6, 6, 1.2)}},
            {'id': 'border', 'type': 'line', 'source': 'overview', 'source-layer': 'boundary',
             'filter': ['all', ['<=', ['get', 'admin_level'], 2], ['!=', ['get', 'maritime'], 1], ['!=', ['get', 'disputed'], 1]],
             'layout': {'line-join': 'round'},
             'paint': {'line-color': c['border'], 'line-width': zoom(0, 0.5, 6, 1.2)}},
            {'id': 'border-disputed', 'type': 'line', 'source': 'overview', 'source-layer': 'boundary',
             'filter': ['all', ['<=', ['get', 'admin_level'], 2], ['!=', ['get', 'maritime'], 1], ['==', ['get', 'disputed'], 1]],
             'layout': {'line-join': 'round'},
             'paint': {'line-color': c['border'], 'line-width': zoom(0, 0.5, 6, 1.2), 'line-dasharray': [3, 2]}},
            # The app fills this with the area of every loaded detail tile, so the coarse overview never shows around a detailed coast.
            {'id': 'detail-cover', 'type': 'fill', 'source': 'detail-cover', 'paint': {'fill-color': c['land'], 'fill-antialias': False}},
            *detail_shapes,
            zone_border('coast', zoom(3, 0.6, 8, 1.2), 0.55, minzoom=3),
            zone_border('sea', zoom(0, 0.7, 6, 1.2), 0.7),
            zone_border('land', zoom(0, 0.5, 3, 1.2, 6, 2), 0.9),
            place('place-town', ['all', ['in', ['get', 'class'], ['literal', ['city', 'town']]],
                                 ['>', ['get', 'rank'], 2], ['!=', ['get', 'capital'], 2]], 4.5, 11),
            place('place-city', ['all', ['==', ['get', 'class'], 'city'],
                                 ['<=', ['get', 'rank'], 2], ['!=', ['get', 'capital'], 2]], 3, zoom(3, 12, 8, 14)),
            place('place-capital', ['==', ['get', 'capital'], 2], 2, zoom(2, 12, 8, 15)),
            place('place-country', ['==', ['get', 'class'], 'country'], 0, zoom(1, 11, 4, 13, 8, 16),
                  **{'text-transform': 'uppercase', 'text-letter-spacing': 0.12}),
            {'id': 'water-label', 'type': 'symbol', 'source': 'overview', 'source-layer': 'water_name', 'maxzoom': OVERVIEW_LABEL_MAX_ZOOM,
             'layout': {'text-field': NAME, 'text-font': FONT, 'text-size': zoom(1, 11, 6, 13),
                        'text-letter-spacing': 0.15, 'text-max-width': 6},
             'paint': {'text-color': c['water'], 'text-halo-color': c['sea'], 'text-halo-width': 1.2}},
            *detail_labels,
        ],
    }


if __name__ == '__main__':
    for theme, colours in COLOURS.items():
        with open(os.path.join(sys.argv[1], f'style-{theme}.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump(style(theme, colours), f, indent=2, ensure_ascii=False)
            f.write('\n')
