"""Builds the offline place index: countries, settlements and ports in one SQLite file.

Usage: python -I build_index.py <source dir> <out.db>
Missing sources are downloaded. Every source is a dated copy with a checked hash, so a rebuild gives the same bytes.
"""

import csv
import gzip
import hashlib
import io
import json
import os
import sqlite3
import sys
import unicodedata
import urllib.request
import zipfile

GEONAMES = "https://web.archive.org/web/{}id_/https://download.geonames.org/export/dump/{}"
# Name, address, and the SHA-256 of the unpacked content.
SOURCES = {
    "cities5000.zip": (
        GEONAMES.format("20261205192938", "cities5000.zip"),
        "e0421a0e64d0dbb138ae616b874cbd64a0d2c33ca1c6e1ec4a4c3f64c36783f9",
    ),
    "countryInfo.txt": (
        GEONAMES.format("20261118110012", "countryInfo.txt"),
        "79f8f59ea01cbb40438bf1856dd6c2ff201f03f8fc72d0530b2646aaf603ef04",
    ),
    "admin1CodesASCII.txt": (
        GEONAMES.format("20261215122921", "admin1CodesASCII.txt"),
        "2e4867f5397acb056ea26377601b57af37cb4c81399770225018e9e439e91ad3",
    ),
    "UpdatedPub150.csv": (
        "https://web.archive.org/web/20260929232408id_/https://msi.nga.mil/api/publications/download"
        "?type=view&key=16920959%2FSFH00000%2FUpdatedPub150.csv",
        "315644f1e77966291633145fd351c2762b37702d115926b9ed074b39e8e21667",
    ),
    "ne_10m_admin_0_countries.geojson": (
        "https://raw.githubusercontent.com/nvkelso/natural-earth-vector/v5.1.2/geojson/ne_10m_admin_0_countries.geojson",
        "239eec57ac17f100a11e2536cffc56752c318b50ae765b0918ff7aab4ce8f255",
    ),
}

COUNTRY, SETTLEMENT, PORT = 0, 1, 2
FORMER_COUNTRIES = {"CS", "AN"}
GONE_SETTLEMENTS = {"PPLQ", "PPLH", "PPLW", "PPLCH"}  # abandoned, historical, destroyed, former capital

# Ports have no population, so the harbour size ranks them among settlements.
PORT_SCORE = {"Large": 300_000, "Medium": 100_000, "Small": 30_000}
SMALLEST_PORT_SCORE = 10_000

# World Port Index names that differ from GeoNames names.
PORT_COUNTRIES = {
    "Netherlands": "NL",
    "Burma": "MM",
    "The Bahamas": "BS",
    "Cote D'Ivoire": "CI",
    "Saint Helena, Ascension, and Tristan da Cunha": "SH",
    "Congo (Brazzaville)": "CG",
    "Congo (Kinshasa)": "CD",
    "Federated States of Micronesia": "FM",
    "Caribbean Netherlands": "BQ",
    "South Georgia and South Sandwich Islands": "GS",
    "Svalbard": "SJ",
    "Johnson Atoll": "UM",
    "Wake Island": "UM",
    "Midway Islands": "UM",
    "Macau": "MO",
    "Falkland Islands (Islas Malvinas)": "FK",
    "Saint Vincent and the Grenadines (Windward Islands)": "VC",
    "The Gambia": "GM",
    "Timor-Leste": "TL",
}

LETTERS = str.maketrans({
    "ø": "o", "ł": "l", "đ": "d", "ð": "d", "þ": "th", "ß": "ss", "æ": "ae", "œ": "oe", "ı": "i", "ħ": "h", "ς": "σ",
    **dict.fromkeys(".'’‘ʻʼ`´", ""),
})


def fold(text):
    """Lower case, no accents, words split by one space. `foldForSearch` in the app must give the same result."""
    decomposed = unicodedata.normalize("NFKD", text.lower().translate(LETTERS))
    kept = (c if unicodedata.category(c)[0] in "LN" or unicodedata.category(c) == "Mc" else " "
            for c in decomposed if unicodedata.category(c) != "Mn")
    return " ".join("".join(kept).split())


def source(folder, name):
    url, expected = SOURCES[name]
    path = os.path.join(folder, name)
    if not os.path.exists(path):
        with urllib.request.urlopen(url, timeout=300) as response:
            body = response.read()
            # The archive can send a stored file compressed even when the request does not ask for it.
            if response.headers.get("Content-Encoding") == "gzip":
                body = gzip.decompress(body)
        with open(path, "wb") as out:
            out.write(body)
    with open(path, "rb") as f:
        data = f.read()
    actual = hashlib.sha256(data).hexdigest()
    if actual != expected:
        sys.exit(f"{name}: sha256 is {actual}, expected {expected}")
    return data


def tab_rows(data):
    return [line.split("\t") for line in data.decode("utf-8").splitlines() if line.strip() and not line.startswith("#")]


def read_settlements(data, regions, country_names):
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        rows = tab_rows(archive.read("cities5000.txt"))
    for r in rows:
        if r[7] in GONE_SETTLEMENTS:
            continue
        region = regions.get(f"{r[8]}.{r[10]}", "")
        yield dict(
            kind=SETTLEMENT, name=r[1], region=region, country=r[8], latitude=float(r[4]), longitude=float(r[5]),
            score=int(r[14]), capital=r[7] == "PPLC", terms=[r[1], r[2], *r[3].split(","), region, country_names[r[8]]],
        )


def read_countries(rows, shapes, settlements):
    labels = {s["properties"]["ISO_A2_EH"]: s["properties"] for s in shapes["features"]}
    for r in rows:
        code, name, population = r[0], r[4].strip(), int(r[7])
        shape = labels.get(code)
        if shape:
            longitude, latitude = shape["LABEL_X"], shape["LABEL_Y"]
            other_names = [v for k, v in shape.items() if isinstance(v, str) and (k.startswith("NAME") or k in ("ABBREV", "FORMAL_EN"))]
        else:
            # Natural Earth draws some territories as part of another country. Their capital stands in.
            towns = [s for s in settlements if s["country"] == code]
            if not towns:
                print(f"left out, no position: {name}")
                continue
            town = max(towns, key=lambda s: (s["capital"], s["score"]))
            longitude, latitude, other_names = town["longitude"], town["latitude"], []
        yield dict(
            kind=COUNTRY, name=name, region="", country=code, latitude=round(latitude, 5), longitude=round(longitude, 5),
            score=population, terms=[name, code, r[1], *other_names],
        )


def read_ports(data, codes_by_name, country_names):
    for r in csv.DictReader(io.StringIO(data.decode("utf-8-sig"), newline="")):
        code = PORT_COUNTRIES.get(r["Country Code"]) or codes_by_name[r["Country Code"]]
        name = r["Main Port Name"].strip()
        yield dict(
            kind=PORT, name=name, region="", country=code,
            latitude=round(float(r["Latitude"]), 5), longitude=round(float(r["Longitude"]), 5),
            score=PORT_SCORE.get(r["Harbor Size"], SMALLEST_PORT_SCORE),
            terms=[name, r["Alternate Port Name"], country_names[code], "port of"],
        )


def write(places, out):
    if os.path.exists(out):
        os.remove(out)
    db = sqlite3.connect(out)
    # FTS4, because Android's own SQLite has no FTS5. The text is folded already, so the simple tokenizer is enough.
    db.executescript("""
        CREATE TABLE place (
            id INTEGER PRIMARY KEY, kind INTEGER NOT NULL, name TEXT NOT NULL, folded_name TEXT NOT NULL,
            region TEXT NOT NULL, country TEXT NOT NULL, latitude REAL NOT NULL, longitude REAL NOT NULL,
            score INTEGER NOT NULL
        );
        CREATE VIRTUAL TABLE place_terms USING fts4(terms, content="", matchinfo=fts3);
    """)
    for i, p in enumerate(places, start=1):
        db.execute("INSERT INTO place VALUES (?,?,?,?,?,?,?,?,?)", (
            i, p["kind"], p["name"], fold(p["name"]), p["region"], p["country"], p["latitude"], p["longitude"], p["score"],
        ))
        words = {word for term in p["terms"] for word in fold(term).split()}
        if words & {"st", "saint"}:
            words |= {"st", "saint"}
        db.execute("INSERT INTO place_terms (docid, terms) VALUES (?,?)", (i, " ".join(sorted(words))))
    db.execute("INSERT INTO place_terms (place_terms) VALUES ('optimize')")
    db.commit()
    db.execute("VACUUM")
    db.close()


def main():
    folder, out = sys.argv[1:]
    countries = [r for r in tab_rows(source(folder, "countryInfo.txt")) if r[0] not in FORMER_COUNTRIES]
    country_names = {r[0]: r[4].strip() for r in countries}
    regions = {r[0]: r[1] for r in tab_rows(source(folder, "admin1CodesASCII.txt"))}
    settlements = list(read_settlements(source(folder, "cities5000.zip"), regions, country_names))
    shapes = json.loads(source(folder, "ne_10m_admin_0_countries.geojson"))
    ports = list(read_ports(source(folder, "UpdatedPub150.csv"), {n: c for c, n in country_names.items()}, country_names))
    places = [*read_countries(countries, shapes, settlements), *settlements, *ports]
    write(places, out)
    print(f"{len(places)} places, {len(ports)} of them ports, {os.path.getsize(out)} bytes, SQLite {sqlite3.sqlite_version}")


if __name__ == "__main__":
    main()
