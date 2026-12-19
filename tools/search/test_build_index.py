import os
import sqlite3
import tempfile
import unicodedata
import unittest

from build_index import SETTLEMENT, fold, write


class BuildIndexTest(unittest.TestCase):
    def test_fold(self):
        # `FoldForSearchTest` in the app has the same pairs. Both sides must agree or a name cannot be found.
        for text, folded in {
            "São Paulo": "sao paulo",
            "Łódź": "lodz",
            "Aix-en-Provence": "aix en provence",
            "N’Djaména": "ndjamena",
            "St. John's": "st johns",
            "Straße, Ærø": "strasse aero",
            "İzmir": "izmir",
            "Αθήνας": "αθηνασ",
            "Йошкар-Ола": "иошкар ола",
            "दिल्ली": "दिलली",
            "서울": unicodedata.normalize("NFKD", "서울"),
            "東京": "東京",
            "  ": "",
        }.items():
            self.assertEqual(fold(text), folded)

    def test_search(self):
        place = dict(kind=SETTLEMENT, name="Łódź", region="", country="PL", latitude=51.8, longitude=19.5, score=1)
        with tempfile.TemporaryDirectory() as folder:
            out = os.path.join(folder, "places.db")
            write([{**place, "terms": ["Łódź", "Saint Example"]}], out)
            db = sqlite3.connect(out)
            for words in ("lod*", "st* exa*"):
                self.assertEqual(db.execute("SELECT docid FROM place_terms WHERE terms MATCH ?", (words,)).fetchall(), [(1,)])
            db.close()


if __name__ == "__main__":
    unittest.main()
