"""Writes app/src/main/assets/licenses/libraries.txt: every library that ships in the release app.

Standard library only. Fails with a list of problems instead of guessing. Same input, same bytes.
See README.md.
"""
import argparse
import glob
import hashlib
import json
import os
import re
import sys
import xml.etree.ElementTree as ET

HEADER = "MariTime third-party licences v1"
POM = "{http://maven.apache.org/POM/4.0.0}"

# Maven licence names and URLs to SPDX ids. An unknown one stops the build, so add it here on purpose.
MAVEN_LICENCES = {
    "the apache software license, version 2.0": "Apache-2.0",
    "the apache license, version 2.0": "Apache-2.0",
    "apache-2.0": "Apache-2.0",
    "bsd-3-clause": "BSD-3-Clause",
    "lgpl-2.1-or-later": "LGPL-2.1-or-later",
}
# The name "BSD" says nothing; the URL does.
MAVEN_LICENCE_URLS = {"https://opensource.org/licenses/bsd-2-clause": "BSD-2-Clause"}

# What a licence file must contain to count as that licence.
SIGNATURES = {
    "MIT": "Permission is hereby granted, free of charge",
    "Apache-2.0": "Apache License",
    "Unlicense": "This is free and unencumbered software",
    "Unicode-3.0": "UNICODE LICENSE V3",
    "MPL-2.0": "Mozilla Public License",
    "ODbL-1.0": "Open Database License",
    "Apache-2.0 WITH LLVM-exception": "LLVM Exceptions",
    "BSD-3-Clause": "Neither the name",
}
# Standard texts, for crates and libraries that carry none. Never for MIT: its text holds the copyright.
STANDARD = ("Apache-2.0", "MPL-2.0", "BSD-2-Clause", "BSD-3-Clause")


class Problems(Exception):
    pass


def norm(text):
    return "\n".join(l.rstrip() for l in text.replace("\r\n", "\n").replace("\r", "\n").strip().split("\n")) + "\n"


def read(path):
    with open(path, encoding="utf-8") as f:
        return norm(f.read())


def copyright_lines(text):
    """The 'Copyright (c) 2015 Name' lines of a licence file. A year is required, so licence prose never matches."""
    found = [l.strip() for l in text.split("\n") if re.match(r"\s*(Copyright\b|\(c\)).*\b(19|20)\d\d", l, re.I)]
    return "; ".join(found) or None


# ---- Gradle

def gradle_coordinates(log):
    """Resolved group:artifact:version of everything on the runtime classpath."""
    if "releaseRuntimeClasspath - " not in log:
        raise Problems(["no releaseRuntimeClasspath in the Gradle log"])
    section = log.split("releaseRuntimeClasspath - ", 1)[1].split("\n\n", 1)[0]
    found = set()
    for line in section.splitlines()[1:]:
        if re.match(r"^[|+\\ -]*project ", line):
            continue
        m = re.match(r"^[|+\\ -]*([\w.\-]+:[\w.\-]+)(?::([^\s]+))?(?: -> ([^\s]+))?(.*)$", line)
        if not m or re.search(r"\((c|n)\)", m.group(4)) or "{" in (m.group(2) or ""):
            continue  # a constraint, or a version rule
        found.add((m.group(1), m.group(3) or m.group(2)))
    return sorted(found)


def parse_pom(cache, group, artifact, version):
    hits = glob.glob(f"{cache}/{group}/{artifact}/{version}/*/{artifact}-{version}.pom")
    if len(hits) != 1:
        raise Problems([f"{group}:{artifact}:{version}: POM not in the Gradle cache"])
    return ET.parse(hits[0]).getroot()


def maven_entry(cache, group, artifact, version):
    root = parse_pom(cache, group, artifact, version)
    if root.findtext(POM + "packaging") == "pom":
        return None  # a BOM or a redirect to the real artifact. Ships nothing
    node, licences = root, []
    for _ in range(6):
        licences = [
            (x.findtext(POM + "name") or "", (x.findtext(POM + "url") or ""))
            for x in node.findall(f"{POM}licenses/{POM}license")
        ]
        parent = node.find(POM + "parent")
        if licences or parent is None:
            break
        pg, pa, pv = (parent.findtext(POM + t) for t in ("groupId", "artifactId", "version"))
        node = parse_pom(cache, pg, pa, pv)
    ids = []
    for name, url in licences:
        spdx = MAVEN_LICENCES.get(name.strip().lower()) or MAVEN_LICENCE_URLS.get(url.strip().lower().replace("http://", "https://"))
        if not spdx:
            raise Problems([f"{group}:{artifact}:{version}: unknown licence {name!r} {url!r}"])
        ids.append(spdx)
    if not ids:
        raise Problems([f"{group}:{artifact}:{version}: the POM names no licence"])
    org = root.findtext(f"{POM}organization/{POM}name")
    devs = [d.findtext(POM + "name") for d in root.findall(f"{POM}developers/{POM}developer")]
    holder = org or ", ".join(d for d in devs if d)
    return {
        "name": f"{group}:{artifact}",
        "version": version,
        "expr": " OR ".join(ids),  # a Maven POM lists alternatives
        "copyright": f"Copyright {holder}" if holder else "Copyright holder not named by the project",
        "dir": None,
    }


# ---- Rust

def rust_crates(meta):
    byid = {p["id"]: p for p in meta["packages"]}
    nodes = {n["id"]: n for n in meta["resolve"]["nodes"]}
    root = next(p["id"] for p in meta["packages"] if p["name"] == "maritime-ffi")
    seen, stack = set(), [root]
    while stack:
        i = stack.pop()
        if i in seen:
            continue
        seen.add(i)
        if any("proc-macro" in t["kind"] for t in byid[i]["targets"]):
            continue  # runs at build time. Its own dependencies do not ship
        for d in nodes[i]["deps"]:
            if any(k["kind"] is None for k in d["dep_kinds"]):
                stack.append(d["pkg"])
    out = []
    for i in sorted(seen):
        p = byid[i]
        if p["source"] is None or any("proc-macro" in t["kind"] for t in p["targets"]):
            continue
        out.append(p)
    return out


def tokens(expr):
    """The ids an SPDX expression needs, as ('OR'|'AND', [children]) or an id."""
    toks = re.findall(r"\(|\)|[^\s()]+(?: WITH [^\s()]+)?", expr.replace("/", " OR "))
    pos = 0

    def parse_or():
        nonlocal pos
        parts = [parse_and()]
        while pos < len(toks) and toks[pos] == "OR":
            pos += 1
            parts.append(parse_and())
        return parts[0] if len(parts) == 1 else ("OR", parts)

    def parse_and():
        nonlocal pos
        parts = [parse_atom()]
        while pos < len(toks) and toks[pos] == "AND":
            pos += 1
            parts.append(parse_atom())
        return parts[0] if len(parts) == 1 else ("AND", parts)

    def parse_atom():
        nonlocal pos
        t = toks[pos]
        pos += 1
        if t == "(":
            inner = parse_or()
            pos += 1
            return inner
        return t

    tree = parse_or()
    if pos != len(toks):
        raise Problems([f"cannot read licence expression {expr!r}"])
    return tree


def leaves(tree):
    return [tree] if isinstance(tree, str) else [x for c in tree[1] for x in leaves(c)]


def covered(tree, have):
    if isinstance(tree, str):
        return tree in have
    ok = [covered(c, have) for c in tree[1]]
    return any(ok) if tree[0] == "OR" else all(ok)


def crate_texts(crate_dir, expr, standard_dir, label):
    """{licence id: text} for the ids in expr that this crate can show, plus any NOTICE file."""
    files = {}
    for path in sorted(glob.glob(os.path.join(crate_dir, "*"))):
        base = os.path.basename(path).upper()
        if os.path.isfile(path) and re.match(r"(LICEN[CS]E|COPYING|UNLICENSE|NOTICE)", base):
            files[os.path.basename(path)] = read(path)
    have, notices = {}, {}
    for name, text in files.items():
        if name.upper().startswith("NOTICE"):
            notices[name] = text
            continue
        for spdx in leaves(tokens(expr)):
            sig = SIGNATURES.get(spdx)
            # "Apache-2.0 WITH LLVM-exception" files also say Apache, so match the longest id first
            if sig and sig in text and (spdx not in have) and not (spdx == "Apache-2.0" and "LLVM Exceptions" in text):
                have[spdx] = text
    for spdx in leaves(tokens(expr)):
        if spdx not in have and spdx in STANDARD:
            have[spdx] = read(os.path.join(standard_dir, spdx + ".txt"))
    if not covered(tokens(expr), have):
        raise Problems([f"{label}: no licence text for {expr!r} (found {sorted(have)})"])
    have.update({"NOTICE": t for t in notices.values()})
    return have


def rust_entry(pkg, standard_dir):
    expr = pkg["license"]
    if not expr:
        raise Problems([f"{pkg['name']} {pkg['version']}: Cargo.toml names no licence"])
    crate_dir = os.path.dirname(pkg["manifest_path"])
    texts = crate_texts(crate_dir, expr, standard_dir, f"{pkg['name']} {pkg['version']}")
    copyright_ = copyright_lines(texts.get("MIT", ""))
    if not copyright_ and pkg["authors"]:
        copyright_ = "Copyright " + ", ".join(a.split(" <")[0] for a in pkg["authors"])
    return {
        "name": pkg["name"],
        "version": pkg["version"],
        "expr": expr.replace("/", " OR "),
        "copyright": copyright_ or "Copyright holder not named by the project",
        "texts": texts,
    }


# ---- Output

def build(gradle_log, cache, meta, standard_dir, extras_path=None):
    problems, libs = [], []
    for ga, version in gradle_coordinates(gradle_log):
        group, artifact = ga.split(":")
        try:
            entry = maven_entry(cache, group, artifact, version)
            if entry is None:
                continue
            tree = tokens(entry["expr"])
            texts = {}
            for spdx in leaves(tree):
                if spdx in STANDARD:
                    texts[spdx] = read(os.path.join(standard_dir, spdx + ".txt"))
            if not covered(tree, texts):
                raise Problems([f"{ga}:{version}: no text for {entry['expr']!r}"])
            entry["texts"] = texts
            libs.append(entry)
        except Problems as e:
            problems += e.args[0]
    for pkg in rust_crates(meta):
        try:
            libs.append(rust_entry(pkg, standard_dir))
        except Problems as e:
            problems += e.args[0]
    if extras_path:
        base = os.path.dirname(os.path.abspath(extras_path))
        for x in json.load(open(extras_path, encoding="utf-8")):
            libs.append({
                "name": x["name"], "version": x["version"], "expr": x["licence"], "copyright": x["copyright"],
                "texts": {x["textTitle"]: read(os.path.join(base, x["textFile"]))},
            })
    if problems:
        raise Problems(problems)
    return render(libs)


def render(libs):
    by_id, rows = {}, []
    for lib in sorted(libs, key=lambda l: (l["name"].lower(), l["version"])):
        ids = []
        for title, text in sorted(lib["texts"].items()):
            tid = hashlib.sha256((title + "\n" + text).encode()).hexdigest()[:8]
            by_id[tid] = (title, text)
            ids.append(tid)
        for field in (lib["name"], lib["version"], lib["expr"], lib["copyright"]):
            if "\t" in field or "\n" in field:
                raise Problems([f"{lib['name']}: tab or newline in a field"])
        rows.append("\t".join(["@lib", lib["name"], lib["version"], lib["expr"], lib["copyright"], ",".join(ids)]))
    out = [HEADER] + rows
    for tid in sorted(by_id):
        title, text = by_id[tid]
        if any(l.startswith("@@") for l in text.split("\n")):
            raise Problems([f"text {title} has a line that starts with @@"])
        out += [f"@@text\t{tid}\t{title}", text.rstrip("\n"), "@@end"]
    return ("\n".join(out) + "\n").encode("utf-8")


def main(argv):
    ap = argparse.ArgumentParser()
    ap.add_argument("--gradle-log", required=True, help="output of :app:dependencies --configuration releaseRuntimeClasspath")
    ap.add_argument("--cargo-metadata", required=True, help="cargo metadata --format-version 1 --filter-platform aarch64-linux-android")
    ap.add_argument("--gradle-cache", default=os.path.expanduser("~/.gradle/caches/modules-2/files-2.1"))
    ap.add_argument("--texts", default=os.path.join(os.path.dirname(os.path.abspath(__file__)), "texts"))
    ap.add_argument("--extras", default=os.path.join(os.path.dirname(os.path.abspath(__file__)), "extras.json"))
    ap.add_argument("--out", required=True)
    a = ap.parse_args(argv)
    try:
        data = build(
            open(a.gradle_log, encoding="utf-8").read(),
            a.gradle_cache,
            json.load(open(a.cargo_metadata, encoding="utf-8")),
            a.texts,
            a.extras if os.path.exists(a.extras) else None,
        )
    except Problems as e:
        print("\n".join(e.args[0]), file=sys.stderr)
        return 1
    with open(a.out, "wb") as f:
        f.write(data)
    print(f"wrote {a.out}: {len(data)} bytes")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
