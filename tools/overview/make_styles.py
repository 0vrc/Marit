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
    'dark': dict(sea='#0F3A52', land='#0A141B', coast='#5F93AB', border='#54707E', place='#E6EFF2', water='#9CCADD', zone='#C3A6FF'),
    'light': dict(sea='#A5D3E2', land='#FCFBF6', coast='#3F7085', border='#6F7F86', place='#0C2230', water='#1C5068', zone='#6B3FB8'),
}


def zoom(*stops):
    return ['interpolate', ['linear'], ['zoom'], *stops]


def style(name, c):
    def place(id_, flt, minzoom, size, **layout):
        return {
            'id': id_, 'type': 'symbol', 'source': 'overview', 'source-layer': 'place', 'minzoom': minzoom,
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

    return {
        'version': 8,
        'name': f'MariTime {name}',
        'sources': {
            'overview': {'type': 'vector', 'url': 'pmtiles://asset://map/overview.pmtiles',
                         'attribution': '© OpenMapTiles © OpenStreetMap contributors'},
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
            {'id': 'water-label', 'type': 'symbol', 'source': 'overview', 'source-layer': 'water_name',
             'layout': {'text-field': NAME, 'text-font': FONT, 'text-size': zoom(1, 11, 6, 13),
                        'text-letter-spacing': 0.15, 'text-max-width': 6},
             'paint': {'text-color': c['water'], 'text-halo-color': c['sea'], 'text-halo-width': 1.2}},
        ],
    }


if __name__ == '__main__':
    for theme, colours in COLOURS.items():
        with open(os.path.join(sys.argv[1], f'style-{theme}.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump(style(theme, colours), f, indent=2, ensure_ascii=False)
            f.write('\n')
