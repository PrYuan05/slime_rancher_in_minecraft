"""The stones of SR2's way from Starlight Strand into the Grey Labyrinth -> datagen/StrandGateStones.java.

SR2 builds that way out of great round arches, wall stones, crags and sand (zoneStrandLabyrinthGate, and zoneStrand_Area4 for the
cave under the Flutter Gordo). This reads every such mesh, brings it to 70 % (1 m = 0.7 block) in StrandGate's own axes (u from the
Gordo's hole along the way, y the template's, z the template's) and fills the cells whose middle lies inside it. A mesh is moved in
one piece, by its middle, so nothing is bent:
  - the cave under the Gordo is mirrored left to right and the rest is not (the way has to run under the high ground);
  - the last stretch, 29 degrees askew in SR2, is turned straight along the way (user: the portal faces straight along it);
  - heights are kept but for two shifts (OVER), so that the portal's hall lies under the ground there.
The scenes are no part of the repository: give their folder.

    python docs/art_spec_v7/strand_gate/build_gate_stones.py <folder with the two .glb files> [--check]
"""
import base64
import json
import re
import struct
import sys
import zlib
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np

OUT = Path(__file__).resolve().parents[3] / 'src/main/java/com/pryuan/mcslime/datagen/StrandGateStones.java'
# scene, where it stands in the first one's axes, the part of it that is read
SCENES = (('zoneStrandLabyrinthGate', (0, 0, 0), (375, -5, -1025), (480, 62, -812)), ('zoneStrand_Area4', (622, 4.2, -225), (396, -5, -840), (480, 60, -700)))
U0, NU, NY, NZ = -20, 236, 60, 84
# lilac masonry 1, the pale arches 2, rock 3, sand 4
KINDS = ((4, r'moundSand'), (2, r'Arch16m|ArchHalf|labyArchway'), (1, r'laby|ruin'), (3, r'Crag|cliff|cave|Cave|rockFields|Rocks'))
SKIP = re.compile(r'LOD0?[1-9]|ollider|roxy|[Ss]hadow|Quad|Volume|Invis|VISBLOCK|Collision|cliffBase|areaPlane|Particle|FX|Light|Gradient|Cloud Ocean|Nav|Damage|DesignWall'
                  r'|FloorBlock|Sand Stream|obble')
NOT = re.compile(r'floating|labyrinthDoor|[Ll]amp|labyHang|ottery|Slime|Statue|labyTrim|Pod|symbol|caveRoof|rocksOcean|Collar')
ASKEW = np.arctan2(-36.0, 65.0)
TYPES = {5120: np.int8, 5121: np.uint8, 5122: np.int16, 5123: np.uint16, 5125: np.uint32, 5126: np.float32}
WIDE = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4}


def local(n):
    if 'matrix' in n:
        return np.array(n['matrix'], float).reshape(4, 4).T
    m = np.eye(4)
    x, y, z, w = n.get('rotation', (0, 0, 0, 1))
    m[:3, :3] = np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                          [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                          [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]]) * np.array(n.get('scale', (1, 1, 1)))
    m[:3, 3] = n.get('translation', (0, 0, 0))
    return m


def meshes(path, off, lo, hi):
    """Every mesh's name and triangles in that part of the scene."""
    raw = np.memmap(path, np.uint8, 'r')
    size = struct.unpack('<I', bytes(raw[12:16]))[0]
    j = json.loads(bytes(raw[20:20 + size]))
    seen = {}

    def read(i):
        if i not in seen:
            a = j['accessors'][i]
            v, k, t = j['bufferViews'][a['bufferView']], WIDE[a['type']], np.dtype(TYPES[a['componentType']])
            seen[i] = np.array(np.ndarray((a['count'], k), t, raw, 28 + size + v.get('byteOffset', 0) + a.get('byteOffset', 0), (v.get('byteStride') or k * t.itemsize, t.itemsize)), np.float32)
        return seen[i]

    out, todo = [], [(i, np.eye(4)) for i in j['scenes'][0]['nodes']]
    while todo:
        i, above = todo.pop()
        n = j['nodes'][i]
        m, name = above @ local(n), n.get('name', '')
        if SKIP.search(name) and name != 'Lights':
            continue
        todo += [(k, m) for k in n.get('children', [])]
        for p in j['meshes'][n['mesh']]['primitives'] if 'mesh' in n else ():
            a = j['accessors'][p['attributes']['POSITION']]
            mid = (m @ np.r_[(np.array(a['min']) + a['max']) / 2, 1])[:3] + off
            far = np.linalg.norm(m[:3, :3] @ ((np.array(a['max']) - a['min']) / 2))
            if ((mid + far < lo) | (mid - far > hi)).any():
                continue
            x = read(p['attributes']['POSITION'])
            x = (np.c_[x, np.ones(len(x))] @ m.T)[:, :3] + off
            t = x[read(p['indices']).astype(int).ravel() if 'indices' in p else np.arange(len(x))].reshape(-1, 3, 3)
            t = t[((t.mean(1) > lo) & (t.mean(1) < hi)).all(1)]
            if len(t):
                out.append((name, t))
    return out


def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def straight(p):
    """The scene's axes -> blocks along the way from the hole, up from the garden's ground 56 less 0.7 m a block, across; past the portal's arch turned straight."""
    x, z = p[..., 0], p[..., 2]
    dx, dz, c, s = x - 431, z + 935, np.cos(ASKEW), np.sin(ASKEW)
    past = z < -935
    x, z = np.where(past, 431 + dx * c + dz * s, x), np.where(past, -935 - dx * s + dz * c, z)
    return np.stack([(-733.1 - z) * 0.7, 50 + (p[..., 1] - 54.2) * 0.7, 20.5 + (x - 426) * 0.7], -1)


def place(p, mid):
    u = mid[0]
    if u < 46:
        across = p[..., 2] + 8 * smooth(8, 40, u)
    else:
        across = 72 - p[..., 2] + 10 * smooth(116, 140, u)
    over = -6 if u < 30 else -9 + 3 * (1 - smooth(30, 44, u)) - 3 * smooth(118, 132, u)
    return np.stack([p[..., 0], p[..., 1] + over, across], -1)


def crossings(t, lo, hi, ax):
    """For each cell, how often a line along one axis has gone into the mesh, counted from both of its ends."""
    p, q = [k for k in range(3) if k != ax]
    n = hi - lo
    acc = np.zeros((n[p], n[q], n[ax] + 1), np.float32)
    for a, b, c in t - lo:
        det = (b[p] - a[p]) * (c[q] - a[q]) - (c[p] - a[p]) * (b[q] - a[q])
        if abs(det) < 1e-9:
            continue
        i0, i1 = max(int(np.ceil(min(a[p], b[p], c[p]) - .5)), 0), min(int(np.floor(max(a[p], b[p], c[p]) - .5)), n[p] - 1)
        j0, j1 = max(int(np.ceil(min(a[q], b[q], c[q]) - .5)), 0), min(int(np.floor(max(a[q], b[q], c[q]) - .5)), n[q] - 1)
        if i0 > i1 or j0 > j1:
            continue
        i, j = np.mgrid[i0:i1 + 1, j0:j1 + 1]
        x, y = i + .5 - a[p], j + .5 - a[q]
        f, g = (x * (c[q] - a[q]) - (c[p] - a[p]) * y) / det, ((b[p] - a[p]) * y - x * (b[q] - a[q])) / det
        m = (f >= 0) & (g >= 0) & (f + g <= 1)
        if m.any():
            k = np.clip(np.ceil(a[ax] + f[m] * (b[ax] - a[ax]) + g[m] * (c[ax] - a[ax]) - .5).astype(int), 0, n[ax])
            np.add.at(acc, (i[m], j[m], k), np.sign(det) * (-1 if ax == 1 else 1))
    run = np.cumsum(acc, -1)
    return np.moveaxis((run - run[..., -1:] / 2)[..., :-1], (0, 1, 2), (p, q, ax))


def fill(job):
    t, lo, hi = job
    w = sum(crossings(t, lo, hi, k) for k in range(3)) / 3
    return -w if w.sum() < 0 else w


def cells(folder):
    things = []                                                   # a stone and its trim are two meshes and one thing
    for name, off, lo, hi in SCENES:
        for nm, t in meshes(Path(folder) / f'{name}.glb', np.array(off, float), np.array(lo), np.array(hi)):
            kind = next((k for k, r in KINDS if re.search(r, nm)), 0)
            if not kind or NOT.search(nm):
                continue
            t = straight(t.astype(np.float64))
            flat, base = t.reshape(-1, 3), re.sub(r'(_LOD0|_trim|_01)+$', '', nm)
            mid = (flat.min(0) + flat.max(0)) / 2
            if mid[1] > 50 and mid[0] < 44:                       # the garden's own
                continue
            whole = next((o for o in things[-6:] if o[0] == kind and o[1] == base and np.linalg.norm(o[2] - mid) < 2.5), None)
            if whole:
                whole[3].append(t)
            else:
                things.append([kind, base, mid, [t]])
    jobs, kinds = [], []
    for kind, _, mid, ts in things:
        t = place(np.concatenate(ts), mid)
        lo, hi = np.floor(t.min((0, 1))).astype(int) - 1, np.ceil(t.max((0, 1))).astype(int) + 2
        lo, hi = np.maximum(lo, (U0, 0, 0)), np.minimum(hi, (U0 + NU, NY, NZ))
        if (hi > lo).all():
            jobs.append((t, lo, hi))
            kinds.append(kind)
    much = {k: np.zeros((NU, NY, NZ), np.float32) for k, _ in KINDS}
    with ProcessPoolExecutor(8) as pool:
        for kind, (_, lo, hi), w in zip(kinds, jobs, pool.map(fill, jobs, chunksize=4)):
            part = much[kind][lo[0] - U0:hi[0] - U0, lo[1]:hi[1], lo[2]:hi[2]]
            np.maximum(part, w, out=part)
    out = np.zeros((NU, NY, NZ), np.uint8)
    for k in (3, 4, 1, 2):
        out[much[k] > .42] = k
    print(len(jobs), 'things', {k: int((out == k).sum()) for k in much})
    return out


def java(grid):
    flat = grid.ravel()
    at = np.r_[0, np.flatnonzero(np.diff(flat)) + 1, len(flat)]
    runs = bytearray()
    for a, b in zip(at, at[1:]):
        n = int(b - a)
        while n > 0:
            runs += bytes((int(flat[a]), min(n, 255)))
            n -= 255
    text = base64.b64encode(zlib.compress(bytes(runs), 9)).decode()
    lines = ',\n            '.join(f'"{text[i:i + 120]}"' for i in range(0, len(text), 120))
    return f'''package com.pryuan.mcslime.datagen;

/**
 * The stones of SR2's way from Starlight Strand into the Grey Labyrinth at 70 %, cell by cell in {{@link StrandGate}}'s axes: its round
 * arches, wall stones, crags and sand. Written by docs/art_spec_v7/strand_gate/build_gate_stones.py: do not edit by hand.
 */
final class StrandGateStones {{
    static final int U0 = {U0}, NU = {NU}, NY = {NY}, NZ = {NZ};
    static final int LILAC = 1, PALE = 2, ROCK = 3, SAND = 4;
    /** (kind, run) byte pairs by u, then y, then z, deflated, base64. */
    private static final String DATA = String.join("",
            {lines});

    private StrandGateStones() {{}}

    /** The kinds [u - U0][y][z], 0 where no stone is. */
    static byte[][][] cells() {{
        byte[] runs;
        try (var in = new java.util.zip.InflaterInputStream(new java.io.ByteArrayInputStream(java.util.Base64.getDecoder().decode(DATA)))) {{
            runs = in.readAllBytes();
        }} catch (java.io.IOException e) {{
            throw new java.io.UncheckedIOException(e);
        }}
        byte[][][] out = new byte[NU][NY][NZ];
        int at = 0;
        for (int i = 0; i < runs.length; i += 2) for (int n = runs[i + 1] & 0xFF; n > 0; n--, at++) out[at / (NY * NZ)][at / NZ % NY][at % NZ] = runs[i];
        return out;
    }}
}}
'''


if __name__ == '__main__':
    want = java(cells(sys.argv[1])).replace('\n', '\r\n').encode('utf-8')
    if '--check' in sys.argv:
        sys.exit(0 if OUT.exists() and OUT.read_bytes() == want else 1)
    OUT.write_bytes(want)
    print(OUT.name, len(want))
