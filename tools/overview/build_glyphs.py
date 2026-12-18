"""Render a font into MapLibre SDF glyph PBF ranges.

Usage: python -I build_glyphs.py <font.ttf> <out_dir>
Ports the rendering of the Rust crate build_pbf_glyphs 1.5.1 (FreeType, 24 px, buffer 3, radius 8,
cutoff 0.25), because that crate needs a C compiler to build. Files go to <out_dir>/<family style>/<start>-<end>.pbf.
A range with no glyph in the font gets no file.
"""
import os
import sys

import freetype

SIZE, BUFFER, RADIUS, CUTOFF = 24, 3, 8, 0.25
INF = 1e300


def dt(f):
    n = len(f)
    v = [0] * n
    z = [0.0] * (n + 1)
    k = 0
    z[0], z[1] = -INF, INF
    for q in range(1, n):
        while True:
            s = ((f[q] + q * q) - (f[v[k]] + v[k] * v[k])) / (2 * q - 2 * v[k])
            if s <= z[k]:
                k -= 1
            else:
                k += 1
                v[k] = q
                z[k] = s
                z[k + 1] = INF
                break
    k = 0
    out = [0.0] * n
    for q in range(n):
        while z[k + 1] < q:
            k += 1
        out[q] = (q - v[k]) ** 2 + f[v[k]]
    return out


def sdf(alpha, w, h):
    outer = [INF if a == 0 else max(0.0, 0.5 - a / 255) ** 2 for a in alpha]
    inner = [INF if a == 255 else max(0.0, a / 255 - 0.5) ** 2 for a in alpha]
    for grid in (outer, inner):
        for c in range(w):
            col = dt([grid[r * w + c] for r in range(h)])
            for r in range(h):
                grid[r * w + c] = col[r]
        for r in range(h):
            row = dt(grid[r * w:(r + 1) * w])
            grid[r * w:(r + 1) * w] = row
    out = bytearray()
    for o, i in zip(outer, inner):
        d = max(-1.0, min(1.0, (o ** 0.5 - i ** 0.5) / RADIUS))
        out.append(max(0, min(255, int(255.0 - 255.0 * (d + CUTOFF)))))
    return bytes(out)


def varint(n):
    out = bytearray()
    while True:
        b = n & 0x7F
        n >>= 7
        if n:
            out.append(b | 0x80)
        else:
            out.append(b)
            return bytes(out)


def field(tag, wire, payload):
    return varint(tag << 3 | wire) + payload


def zigzag(n):
    return (n << 1) ^ (n >> 31) if n < 0 else n << 1


def glyph_msg(face, cp, ascender):
    idx = face.get_char_index(cp)
    if idx == 0:
        return None
    face.load_glyph(idx, freetype.FT_LOAD_NO_HINTING | freetype.FT_LOAD_RENDER)
    g = face.glyph
    bm = g.bitmap
    w, h = bm.width, bm.rows
    buf = bytes(bm.buffer)
    bw, bh = w + 2 * BUFFER, h + 2 * BUFFER
    alpha = bytearray(bw * bh) if w and h else bytearray()
    for y in range(h):
        for x in range(w):
            alpha[(y + BUFFER) * bw + x + BUFFER] = buf[y * bm.pitch + x]
    data = sdf(alpha, bw, bh) if alpha else b''
    msg = (field(1, 0, varint(cp)) + field(2, 2, varint(len(data)) + data) + field(3, 0, varint(w))
           + field(4, 0, varint(h)) + field(5, 0, varint(zigzag(g.bitmap_left)))
           + field(6, 0, varint(zigzag(g.bitmap_top - ascender))) + field(7, 0, varint(g.metrics.horiAdvance >> 6)))
    return msg


def main(font_path, out_dir):
    face = freetype.Face(font_path)
    face.set_char_size(0, SIZE << 6, 0, 0)
    name = f'{face.family_name.decode()} {face.style_name.decode()}'
    ascender = face.size.ascender >> 6
    os.makedirs(os.path.join(out_dir, name), exist_ok=True)
    total = 0
    for start in range(0, 65536, 256):
        end = start + 255
        glyphs = [m for cp in range(start, end + 1) if (m := glyph_msg(face, cp, ascender))]
        if not glyphs:
            continue
        rng = f'{start}-{end}'
        stack = field(1, 2, varint(len(name.encode())) + name.encode()) + field(2, 2, varint(len(rng)) + rng.encode())
        for m in glyphs:
            stack += field(3, 2, varint(len(m)) + m)
        with open(os.path.join(out_dir, name, rng + '.pbf'), 'wb') as f:
            f.write(field(1, 2, varint(len(stack)) + stack))
        total += len(glyphs)
        print(rng, len(glyphs), 'glyphs')
    print(name, total, 'glyphs')


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])
