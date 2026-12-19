"""Run: python tools/overview/test_build_zones.py"""
import unittest

from build_zones import borders, lines


def zone(name, *rings):
    return {'properties': {'tzid': name}, 'geometry': {'coordinates': [[list(r)] for r in rings]}}


def box(west, south, east, north):
    return (west, south), (east, south), (east, north), (west, north), (west, south)


class BordersTest(unittest.TestCase):
    def test_a_shared_border_is_drawn_once_and_named_by_its_two_sides(self):
        found = borders([
            zone('Asia/Manila', box(0, 0, 10, 10)),
            zone('Asia/Tokyo', box(10, 0, 20, 10)),
            zone('Etc/GMT-9', box(20, 0, 30, 10)),
            zone('Etc/GMT-10', box(30, 0, 40, 10)),
        ])
        # x runs from 0 to 1 over 360 degrees. The outer edges border nothing, so they keep one zone's kind.
        at = {k: {round(x * 360 - 180) for line in lines(g) for x, _ in line.coords} for k, g in found.items()}
        self.assertIn(10, at['land'])
        self.assertEqual({20}, at['coast'])
        self.assertIn(30, at['sea'])

    def test_the_date_line_appears_only_where_its_two_sides_differ(self):
        found = borders([
            zone('Etc/GMT-12', box(170, 0, 180, 10)),
            zone('Etc/GMT+12', box(-180, 0, -170, 10)),
            zone('Asia/Anadyr', box(170, 10, 180, 20), box(-180, 10, -170, 20)),
        ])
        edge = [line.coords for k in found for line in lines(found[k])]
        on_180 = [c for c in edge if any(x in (0.0, 1.0) for x, _ in c)]
        spans = {round(abs(a[1] - b[1]) * 360) for c in on_180 for a, b in zip(c, c[1:]) if a[0] == b[0] and a[0] in (0.0, 1.0)}
        self.assertEqual({10}, spans)


if __name__ == '__main__':
    unittest.main()
