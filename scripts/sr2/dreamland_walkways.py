"""SR2 Dreamland's walkable floors (the upward faces under each cell's "Main Nav" collision group), shrunk like the
towers and rocks (0.4 across, 0.55 high), as a plan for laying our Dream zone's platforms and paths over SR2's.
Output: an .npz with per-column top walk height and cell index, and a plan PNG.
Run: python -I dreamland_walkways.py <SceneHierarchyObject dir> <out prefix>
"""
import json, struct, sys, re, numpy as np
SRC, OUT = sys.argv[1], sys.argv[2]
PLACE, VERT = 0.40, 0.55
def to_mod(P, part):
    x, y, z = P[:, 0], P[:, 1], P[:, 2]
    if part == 'A': mx, mz = -z - 1028.41, x + 523.74
    else: mx, mz = -x - 857.27, -z - 1029.48
    return -155 + PLACE * (mx + 133), 100 + VERT * (y - 30.5 - 92), -100 + PLACE * (mz + 157)
X0, Z0, NX, NZ = -480, -340, 340, 480
top = np.full((NX, NZ), -1, np.int32); cellid = np.full((NX, NZ), -1, np.int32); cells = []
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
    def walk(i, W, cell, nav):
        n = g['nodes'][i]; nm = n.get('name', '')
        if re.search(r'(?i)LOD[1-9]|Collider|Proxy|FX', nm): return
        W = W @ mat(n)
        if cell is None and nm.startswith('cell'):
            cell = len(cells); cells.append(nm)
        nav = nav or nm == 'Main Nav'
        if nav and 'mesh' in n and cell is not None and not re.search(r'(?i)tree|bush|plant|vine|grass|flower|leaf', nm):
            for p in g['meshes'][n['mesh']]['primitives']:
                if 'indices' not in p or p.get('mode', 4) != 4: continue
                V = acc(p['attributes']['POSITION']).astype(np.float64) @ W[:3, :3].T + W[:3, 3]
                I = acc(p['indices']).reshape(-1).astype(np.int64).reshape(-1, 3)
                T = np.stack(to_mod(V, part), 1)[I]
                nrm = np.cross(T[:, 1] - T[:, 0], T[:, 2] - T[:, 0]); ln = np.linalg.norm(nrm, axis=1) + 1e-9
                up = np.abs(nrm[:, 1] / ln) > 0.85          # flat faces (winding differs after the axis flip)
                T = T[up]
                if not len(T): continue
                e = np.max(np.linalg.norm(T - np.roll(T, 1, axis=1), axis=2), axis=1)
                for k in np.unique(np.clip(np.ceil(e / 0.7), 1, 40).astype(int)):
                    S = T[np.clip(np.ceil(e / 0.7), 1, 40).astype(int) == k]
                    u, v = np.meshgrid(np.arange(k + 1), np.arange(k + 1)); m = u + v <= k
                    a = (u[m] / k)[None, :, None]; c = (v[m] / k)[None, :, None]
                    P = np.floor((S[:, 0:1] * (1 - a - c) + S[:, 1:2] * a + S[:, 2:3] * c).reshape(-1, 3)).astype(np.int64)
                    ok = (P[:, 0] >= X0) & (P[:, 0] < X0 + NX) & (P[:, 2] >= Z0) & (P[:, 2] < Z0 + NZ) & (P[:, 1] < 135)
                    P = P[ok]
                    ix, iz = P[:, 0] - X0, P[:, 2] - Z0
                    np.maximum.at(top, (ix, iz), P[:, 1].astype(np.int32))
                    hit = top[ix, iz] == P[:, 1]; cellid[ix[hit], iz[hit]] = cell
        for ch in n.get('children', []): walk(ch, W, cell, nav)
    for r in g['scenes'][0]['nodes']: walk(r, np.eye(4), None, False)
np.savez_compressed(OUT + '.npz', top=top, cell=cellid, cells=np.array(cells), origin=np.array([X0, Z0]))
used = sorted(set(cellid[cellid >= 0].tolist()))
print('walk columns', int((top >= 0).sum()), 'cells', len(used))
for c in used:
    w = np.argwhere(cellid == c); print(cells[c], 'x', w[:, 0].min() + X0, w[:, 0].max() + X0, 'z', w[:, 1].min() + Z0, w[:, 1].max() + Z0,
                                     'y', int(np.median(top[cellid == c])))
