"""Voxelize SR2 Dreamland's rock and cliff meshes into the mod's Dream zone (2026-12-20, user: "照模型蓋岩山").

The rocks are placed with the same transform as LabyrinthLayout.DREAM_TOWERS + dreamTowerShrunk: SR2 1:1 mod
coordinates (dreamland_placements.py), then shrunk to 0.4 across and 0.55 in height. Each mesh instance is sampled
into surface voxels and every column it covers is filled from its lowest to its highest voxel (rocks read as solid).
Output: big-endian int column count, then per column: short x, short z, byte span count, spans as (short y0, short y1).
Run: python -I dreamland_rocks.py <SceneHierarchyObject dir> <out .bin>
"""
import json, struct, sys, re, numpy as np
SRC, OUT = sys.argv[1], sys.argv[2]
ROCK = r'(?i)^(cliffCurved|cliffBase|areaCrag|rockLayered|rockFields|decoFieldsRock)'
SKIP = r'(?i)LOD[1-9]|Collider|Proxy|FX|Decal'
PLACE, VERT = 0.40, 0.55
def to_mod(P, part):            # zone-local glTF xyz -> SR2 1:1 mod coords (dreamland_placements.md)
    x, y, z = P[:, 0], P[:, 1], P[:, 2]
    if part == 'A': mx, mz = -z - 1028.41, x + 523.74
    else: mx, mz = -x - 857.27, -z - 1029.48
    return mx, y - 30.5, mz
def shrink(mx, my, mz):
    return -143 + PLACE * (mx + 133), 92 + VERT * (my - 92), -52 + PLACE * (mz + 157)   # base 92: SR2's entry floor on the landing's
cols = {}                       # (x, z) -> list of (y0, y1)
for fn, part in (('zoneLabyrinthDreamland.glb', 'A'), ('zoneLabyrinthDreamland_B.glb', 'B'), ('zoneLabyrinthDreamland_C.glb', 'C')):
    b = open(SRC + '/' + fn, 'rb').read(); l = struct.unpack('<I', b[12:16])[0]; g = json.loads(b[20:20 + l])
    b0 = 20 + l; bl = struct.unpack('<I', b[b0:b0 + 4])[0]; BIN = memoryview(b)[b0 + 8:b0 + 8 + bl]
    def acc(i):
        a = g['accessors'][i]; v = g['bufferViews'][a['bufferView']]
        n = {'SCALAR': 1, 'VEC3': 3, 'VEC2': 2, 'VEC4': 4}[a['type']]
        dt = {5126: np.float32, 5123: np.uint16, 5125: np.uint32, 5121: np.uint8}[a['componentType']]
        off = v.get('byteOffset', 0) + a.get('byteOffset', 0); st = v.get('byteStride', 0); isz = np.dtype(dt).itemsize
        if st and st != n * isz:
            raw = np.frombuffer(BIN, np.uint8, count=st * a['count'], offset=off).reshape(a['count'], st)
            return raw[:, :n * isz].copy().view(dt).reshape(a['count'], n)
        return np.frombuffer(BIN, dt, count=a['count'] * n, offset=off).reshape(a['count'], n)
    def mat(n):
        if 'matrix' in n: return np.array(n['matrix']).reshape(4, 4).T
        t = n.get('translation', [0, 0, 0]); x, y, z, w = n.get('rotation', [0, 0, 0, 1]); s = n.get('scale', [1, 1, 1])
        R = np.array([[1-2*(y*y+z*z), 2*(x*y-z*w), 2*(x*z+y*w)], [2*(x*y+z*w), 1-2*(x*x+z*z), 2*(y*z-x*w)], [2*(x*z-y*w), 2*(y*z+x*w), 1-2*(x*x+y*y)]])
        M = np.eye(4); M[:3, :3] = R @ np.diag(s); M[:3, 3] = t; return M
    count = 0
    def walk(i, W, cell):
        global count
        n = g['nodes'][i]; nm = n.get('name', '')
        if re.search(SKIP, nm): return
        W = W @ mat(n)
        if cell is None and nm.startswith('cell'): cell = nm
        if 'mesh' in n and cell is not None and re.search(ROCK, nm):
            for p in g['meshes'][n['mesh']]['primitives']:
                if 'indices' not in p or p.get('mode', 4) != 4: continue
                V = acc(p['attributes']['POSITION']).astype(np.float64); I = acc(p['indices']).reshape(-1).astype(np.int64).reshape(-1, 3)
                V = V @ W[:3, :3].T + W[:3, 3]
                mx, my, mz = shrink(*to_mod(V, part)); T = np.stack([mx, my, mz], 1)[I]   # (n, 3 verts, xyz) in blocks
                e = np.max(np.linalg.norm(T - np.roll(T, 1, axis=1), axis=2), axis=1)
                pts = [T.mean(1)]
                for k in np.unique(np.clip(np.ceil(e / 0.7), 1, 40).astype(int)):
                    S = T[np.clip(np.ceil(e / 0.7), 1, 40).astype(int) == k]
                    u, v = np.meshgrid(np.arange(k + 1), np.arange(k + 1)); m = u + v <= k
                    a = (u[m] / k)[None, :, None]; c = (v[m] / k)[None, :, None]
                    pts.append((S[:, 0:1] * (1 - a - c) + S[:, 1:2] * a + S[:, 2:3] * c).reshape(-1, 3))
                P = np.floor(np.concatenate(pts)).astype(np.int64)
                P = P[(P[:, 1] >= 34) & (P[:, 1] < 250)]
                if not len(P): continue
                key = (P[:, 0] + 4096) * 8192 + (P[:, 2] + 4096)
                o = np.argsort(key); key, ys = key[o], P[o, 1]
                uk, st = np.unique(key, return_index=True)
                lo = np.minimum.reduceat(ys, st); hi = np.maximum.reduceat(ys, st)
                for kk, a0, a1 in zip(uk, lo, hi):
                    cols.setdefault((int(kk // 8192 - 4096), int(kk % 8192 - 4096)), []).append((int(a0), int(a1)))
                count += 1
        for ch in n.get('children', []): walk(ch, W, cell)
    for r in g['scenes'][0]['nodes']: walk(r, np.eye(4), None)
    print(fn, 'rock primitives', count, 'columns so far', len(cols))
# denoise (user 2026-12-20: "還是要稍微去躁聲"): drop columns with fewer than 3 rock neighbours (the pebble speckle),
# then every patch under 30 columns; a lone 1-2 block bump on a span's top is shaved off
for _ in range(2):
    keep = {c for c in cols if sum((c[0] + a, c[1] + b) in cols for a in (-1, 0, 1) for b in (-1, 0, 1)) - 1 >= 3}
    cols = {c: cols[c] for c in keep}
seen = set()
for c in list(cols):
    if c in seen: continue
    comp, st = [], [c]; seen.add(c)
    while st:
        u = st.pop(); comp.append(u)
        for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            v = (u[0] + a, u[1] + b)
            if v in cols and v not in seen: seen.add(v); st.append(v)
    if len(comp) < 30:
        for u in comp: del cols[u]
top = {c: max(a1 for _, a1 in sp) for c, sp in cols.items()}
for c, sp in cols.items():
    nb = [top[(c[0] + a, c[1] + b)] for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)) if (c[0] + a, c[1] + b) in top]
    if len(nb) == 4 and top[c] - max(nb) in (1, 2):
        cut = max(nb)
        cols[c] = [(a0, min(a1, cut)) for a0, a1 in sp if a0 <= cut]
out = bytearray(struct.pack('>i', len(cols))); xs = []; tot = 0
for (x, z), sp in sorted(cols.items()):
    sp.sort(); m = [list(sp[0])]
    for a0, a1 in sp[1:]:
        if a0 <= m[-1][1] + 1: m[-1][1] = max(m[-1][1], a1)
        else: m.append([a0, a1])
    out += struct.pack('>hhB', x, z, len(m))
    for a0, a1 in m: out += struct.pack('>hh', a0, a1); tot += a1 - a0 + 1
    xs.append((x, z))
open(OUT, 'wb').write(out)
X = np.array(xs); print('columns', len(cols), 'blocks', tot, 'x', X[:, 0].min(), X[:, 0].max(), 'z', X[:, 1].min(), X[:, 1].max(), 'bytes', len(out))
