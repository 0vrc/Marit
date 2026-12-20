"""Run with: python -I tools/licences/test_build_licences.py"""
import json
import os
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build_licences as b

POM = '''<project xmlns="http://maven.apache.org/POM/4.0.0"><licenses><license><name>%s</name><url>u</url></license></licenses>
<organization><name>Acme</name></organization></project>'''
LOG = """
releaseRuntimeClasspath - Runtime classpath of '/release'.
+--- g:lib:1.0
|    \\--- g:old:0.1 -> 2.0
+--- g:ignored:1.0 (c)
\\--- project ':engine'

other
"""


def fixture(root, licence, crate_files):
    for ga, v in (("g/lib", "1.0"), ("g/old", "2.0")):
        d = f"{root}/cache/{ga}/{v}/h"
        os.makedirs(d)
        open(f"{d}/{ga.split('/')[1]}-{v}.pom", "w").write(POM % licence)
    crate = f"{root}/crates/dep-1.0"
    os.makedirs(crate)
    for n, t in crate_files.items():
        open(f"{crate}/{n}", "w").write(t)
    meta = {"packages": [
        {"id": "ffi", "name": "maritime-ffi", "version": "0", "source": None, "targets": [{"kind": ["lib"]}], "license": None, "authors": [], "manifest_path": ""},
        {"id": "dep", "name": "dep", "version": "1.0", "source": "r", "targets": [{"kind": ["lib"]}], "license": "MIT", "authors": [], "manifest_path": crate + "/Cargo.toml"},
        {"id": "mac", "name": "mac", "version": "1.0", "source": "r", "targets": [{"kind": ["proc-macro"]}], "license": None, "authors": [], "manifest_path": ""},
        {"id": "bld", "name": "bld", "version": "1.0", "source": "r", "targets": [{"kind": ["lib"]}], "license": None, "authors": [], "manifest_path": ""},
    ], "resolve": {"nodes": [
        {"id": "ffi", "deps": [{"pkg": "dep", "dep_kinds": [{"kind": None}]}, {"pkg": "mac", "dep_kinds": [{"kind": None}]}, {"pkg": "bld", "dep_kinds": [{"kind": "build"}]}]},
        {"id": "dep", "deps": []}, {"id": "mac", "deps": []}, {"id": "bld", "deps": []},
    ]}}
    texts = f"{root}/texts"
    os.makedirs(texts)
    open(f"{texts}/Apache-2.0.txt", "w").write("Apache text\n")
    return meta, texts


MIT = "MIT License\n\nCopyright (c) 2020 Jane Doe\n\nPermission is hereby granted, free of charge, to any person\n"

with tempfile.TemporaryDirectory() as root:
    meta, texts = fixture(root, "Apache-2.0", {"LICENSE": MIT})
    out = b.build(LOG, root + "/cache", meta, texts).decode()
    lines = out.split("\n")
    libs = [l.split("\t") for l in lines if l.startswith("@lib")]
    assert lines[0] == b.HEADER
    assert [l[1:5] for l in libs] == [
        ["dep", "1.0", "MIT", "Copyright (c) 2020 Jane Doe"],
        ["g:lib", "1.0", "Apache-2.0", "Copyright Acme"],
        ["g:old", "2.0", "Apache-2.0", "Copyright Acme"],
    ], libs
    assert libs[1][5] == libs[2][5], "one stored text for two libraries"
    assert out.count("@@text") == 2 and out.count("Apache text") == 1
    assert b.build(LOG, root + "/cache", meta, texts).decode() == out, "same input, same bytes"

with tempfile.TemporaryDirectory() as root:
    meta, texts = fixture(root, "Weird Licence 3", {"LICENSE": MIT})
    try:
        b.build(LOG, root + "/cache", meta, texts)
        raise SystemExit("expected failure for an unknown Maven licence")
    except b.Problems as e:
        assert "unknown licence 'Weird Licence 3'" in e.args[0][0]

with tempfile.TemporaryDirectory() as root:
    meta, texts = fixture(root, "Apache-2.0", {})
    try:
        b.build(LOG, root + "/cache", meta, texts)
        raise SystemExit("expected failure for a crate without a MIT text")
    except b.Problems as e:
        assert "dep 1.0: no licence text for 'MIT'" in e.args[0][0]

assert b.covered(b.tokens("(MIT OR Apache-2.0) AND Unicode-3.0"), {"MIT", "Unicode-3.0"})
assert not b.covered(b.tokens("MIT AND ODbL-1.0"), {"MIT"})
assert b.covered(b.tokens("MIT/Apache-2.0"), {"Apache-2.0"})
print("ok")
