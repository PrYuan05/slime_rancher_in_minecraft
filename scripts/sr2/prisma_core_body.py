"""The Prisma Core's body at 70% (SR2 zoneLabyrinthCoreBase): the splashed one, and the round one that floats there once the labyrinth is purified.

SR2's meshes are only measured (where the skin is, which way it faces); the nets are our own: laid over a field of distances, evened out, brought
back to the measured skin, and evened out once more in the creases, where the petals run through the ball. Writes

  assets/mcslime/meshes/prisma_core_<splashed|calm>.bin   what PrismaCoreMesh.java puts on the graphics card. All little-endian: how many corners,
                                                          how many indices; a corner is x y z (float, blocks from the middle of its heart's cell, the
                                                          hall's way in towards +x), its normal (3 bytes and one spare), how hollow it lies, how
                                                          thin the body is there (a byte each) and two spare; the indices are shorts
  data/mcslime/structure/sr2_bld/core_hall_core.nbt       the splashed core in the hall: its skin (what one bumps into), hidden lights, its heart
  data/mcslime/structure/sr2_bld/core_hall_core_after.nbt the same of the round one

Run from the root of the repo: python -I -X utf8 scripts/sr2/prisma_core_body.py <sr2_resource/Assets> [--out=<folder in place of src/main/resources>]
"""
import collections
import gzip
import json
import os
import struct
import sys

import numpy as np
from scipy import ndimage
from scipy.spatial import cKDTree

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import sr2_building  # noqa: E402

RES = 'src/main/resources'
MIDDLE, SCALE = np.array([-1306, 92., -1803]), .7        # SR2's place of the design's 0, 0, 0
STEP = .35                                               # how far the net's corners are apart
FLOOR = 4                                                # the lowest layer over the basin's floor, in the structure files


# --- SR2's scene file

def read_glb(path):
    f = open(path, 'rb')
    f.read(12)
    n, _ = struct.unpack('<I4s', f.read(8))
    j = json.loads(f.read(n))
    f.read(8)
    at = f.tell()

    def values(i):
        a = j['accessors'][i]
        b = j['bufferViews'][a['bufferView']]
        n = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4}[a['type']]
        d = {5126: '<f4', 5125: '<u4', 5123: '<u2', 5121: 'u1'}[a['componentType']]
        size = np.dtype(d).itemsize * n
        step = b.get('byteStride') or size
        f.seek(at + b.get('byteOffset', 0) + a.get('byteOffset', 0))
        raw = np.frombuffer(f.read(step * (a['count'] - 1) + size), 'u1')
        rows = np.lib.stride_tricks.as_strided(raw, (a['count'], size), (step, 1)).copy()
        return np.frombuffer(rows.tobytes(), d).reshape(a['count'], n)
    return j, values


def placed(node):
    if 'matrix' in node:
        return np.array(node['matrix'], float).reshape(4, 4).T
    x, y, z, w = node.get('rotation', (0, 0, 0, 1))
    m = np.eye(4)
    m[:3, :3] = np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                          [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                          [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]]) * np.array(node.get('scale', (1, 1, 1)))
    m[:3, 3] = node.get('translation', (0, 0, 0))
    return m


def sr2_core(assets, name, parent=None):
    """corners in the design's places, and triangles with their front outside"""
    j, values = read_glb(os.path.join(assets, 'SceneHierarchyObject', 'zoneLabyrinthCoreBase.glb'))
    nodes = j['nodes']
    up = {c: i for i, n in enumerate(nodes) for c in n.get('children', ())}
    at = next(i for i, n in enumerate(nodes) if n.get('name') == name and (parent is None or nodes[up[i]].get('name') == parent))
    m, i = np.eye(4), at
    while i is not None:
        n = dict(nodes[i])
        if n.get('name') == 'CoreStable_postPulse':
            n['scale'] = (1, 1, 1)                       # 0 in the file: it grows from nothing once the fight is won. Its full size is taken to be 1
        m, i = placed(n) @ m, up.get(i)
    V, T, o = [], [], 0
    for p in j['meshes'][nodes[at]['mesh']]['primitives']:
        V.append(values(p['attributes']['POSITION']).astype(float))
        T.append(values(p['indices']).reshape(-1, 3).astype(int) + o)
        o += len(V[-1])
    V, T = (np.concatenate(V) @ m[:3, :3].T + m[:3, 3] - MIDDLE) * SCALE, np.concatenate(T)
    volume = np.einsum('ij,ij->i', V[T[:, 0]], np.cross(V[T[:, 1]], V[T[:, 2]])).sum()
    return V, T if volume > 0 else T[:, ::-1]


# --- our own net

def crossings(V, T, lo, h, n):
    """for each upright line of the grid: how high the skin crosses it, and whether one comes out there (+1) or goes in (-1) on the way up"""
    out = {}
    for a, b, c in V[T]:
        out_up = np.cross(b - a, c - a)[1]
        if abs(out_up) < 1e-14:
            continue
        t = np.array((a, b, c))
        i, k = (np.arange(max(0, int(np.ceil((t[:, x].min() - lo[x]) / h))), min(n[x] - 1, int(np.floor((t[:, x].max() - lo[x]) / h))) + 1) for x in (0, 2))
        if not len(i) or not len(k):
            continue
        X, Z = np.meshgrid(lo[0] + i * h, lo[2] + k * h, indexing='ij')
        d = (b[2] - c[2]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[2] - c[2])
        p = ((b[2] - c[2]) * (X - c[0]) + (c[0] - b[0]) * (Z - c[2])) / d
        q = ((c[2] - a[2]) * (X - c[0]) + (a[0] - c[0]) * (Z - c[2])) / d
        r = 1 - p - q
        for u, w in np.argwhere((p >= 0) & (q >= 0) & (r >= 0)):
            out.setdefault((i[u], k[w]), []).append((p[u, w] * a[1] + q[u, w] * b[1] + r[u, w] * c[1], 1 if out_up > 0 else -1))
    return out


def filled(V, T, lo, h, n):
    """inside is wherever the petals and the ball, which run through one another, count one or more"""
    g, y = np.zeros(n, bool), lo[1] + np.arange(n[1]) * h
    for (i, k), c in crossings(V, T, lo, h, n).items():
        c.sort()
        deep = 0
        for (a, s), (b, _) in zip(c, c[1:] + [(1e9, 0)]):
            deep -= s
            if deep > 0 and b < 1e8:
                g[i, (y >= a) & (y < b), k] = True
    return g


def corner_normals(v, f):
    d = np.cross(v[f[:, 2]] - v[f[:, 0]], v[f[:, 3]] - v[f[:, 1]])
    n = np.zeros_like(v)
    for k in range(4):
        np.add.at(n, f[:, k], d)
    return n / (np.linalg.norm(n, axis=1, keepdims=True) + 1e-12)


def edges(f):
    return np.unique(np.sort(np.concatenate([f[:, [k, (k + 1) % 4]] for k in range(4)]), 1), axis=0)


class Around:
    """the mean of a corner's neighbours"""

    def __init__(self, f, corners):
        self.e = edges(f)
        self.count = np.bincount(self.e.ravel(), minlength=corners)

    def __call__(self, x):
        s = np.zeros_like(x)
        np.add.at(s, self.e[:, 0], x[self.e[:, 1]])
        np.add.at(s, self.e[:, 1], x[self.e[:, 0]])
        return s / self.count.reshape((-1,) + (1,) * (x.ndim - 1))


def net(V, T, h=STEP):
    lo = np.floor(V.min(0) / h - 3) * h + (1.37e-4, 0, 2.11e-4)
    n = np.ceil((V.max(0) - lo) / h + 3).astype(int)
    inside, fine, twice = filled(V, T, lo, h, n), filled(V, T, lo, h / 2, n * 2), n * 2
    # the measured skin: points on SR2's triangles with the way out, without those that lie inside another petal
    A, B, C = V[T[:, 0]], V[T[:, 1]], V[T[:, 2]]
    N = np.cross(B - A, C - A)
    area = np.linalg.norm(N, axis=1)
    ok = area > 1e-12
    A, B, C, N = A[ok], B[ok], C[ok], N[ok] / area[ok, None]
    P = np.concatenate([(A + B + C) / 3] + [A * a + B * b + C * c for a, b, c in ((.66, .17, .17), (.17, .66, .17), (.17, .17, .66))])
    Q = np.tile(N, (4, 1))
    seen = ~fine[tuple(np.clip(np.round((P + Q * h * .55 - lo) / (h / 2)).astype(int), 0, twice - 1).T)]
    P, Q = P[seen], Q[seen]
    skin = cKDTree(P)
    # how far each grid point is from it, inside below 0
    X = np.stack(np.meshgrid(*[np.arange(m) for m in n], indexing='ij'), -1).reshape(-1, 3) * h + lo
    d, i = skin.query(X, distance_upper_bound=2.5 * h, workers=2)
    near = np.isfinite(d)
    s = np.full(len(X), 2.5 * h)
    flat = abs(((X[near] - P[i[near]]) * Q[i[near]]).sum(1))
    s[near] = np.where(d[near] < 1.5 * h, np.maximum(flat, .15 * d[near]), d[near])
    s = np.maximum(s, .02 * h)
    f = np.where(inside.ravel(), -s, s).reshape(n)
    soft = ndimage.gaussian_filter(f, .8)                # a gap between two petals narrower than the net can show is closed
    f = np.where((f > 0) & ((soft < 0) | (abs(soft) < .25 * h)), soft, f)
    parts, count = ndimage.label(f < 0)
    size = ndimage.sum(f < 0, parts, range(1, count + 1))
    f[(f < 0) & (parts != 1 + np.argmax(size))] = .02 * h
    holes, _ = ndimage.label(f >= 0)
    f[(f >= 0) & (holes != holes[0, 0, 0])] = -.02 * h
    inside = f < 0
    # one corner in every small cube that the skin runs through, one face for every crossed line of the grid
    count, where = np.zeros(n - 1), np.zeros(tuple(n - 1) + (3,))
    cut = lambda o: tuple(slice(o[a], n[a] - 1 + o[a]) for a in range(3))
    for o in np.ndindex(2, 2, 2):
        for a in range(3):
            if o[a]:
                continue
            u, v = f[cut(o)], f[cut(tuple(1 if b == a else o[b] for b in range(3)))]
            x = (u < 0) != (v < 0)
            t = np.where(x, u / np.where(x, u - v, 1), 0)
            for b in range(3):
                where[..., b] += x * (t if b == a else o[b])
            count += x
    has = count > 0
    number = -np.ones(count.shape, int)
    number[has] = np.arange(has.sum())
    U, F = (np.argwhere(has) + where[has] / count[has][:, None]) * h + lo, []
    for a in range(3):
        b, c = (a + 1) % 3, (a + 2) % 3
        u, v = inside.take(range(n[a] - 1), a), inside.take(range(1, n[a]), a)
        e = np.argwhere(u != v)
        out = u[tuple(e.T)]

        def cell(db, dc):
            q = e.copy()
            q[:, b] -= db
            q[:, c] -= dc
            return number[tuple(q.T)]
        q = np.stack([cell(1, 1), cell(0, 1), cell(0, 0), cell(1, 0)], 1)
        q[~out] = q[~out][:, ::-1]
        F.append(q)
    F = np.concatenate(F)
    assert (F >= 0).all()
    around = Around(F, len(U))
    for _ in range(14):                                  # evened out, and back to the measured skin; in a crease, where two skins pull, only the first
        U = U + .5 * (around(U) - U)
        M = corner_normals(U, F)
        d, i = skin.query(U, k=12, workers=2)
        w = np.maximum((Q[i] * M[:, None]).sum(2) - .1, 1e-4) ** 2 / (d ** 2 + (.3 * h) ** 2)
        w /= w.sum(1, keepdims=True)
        K = (Q[i] * w[..., None]).sum(1)
        one = np.linalg.norm(K, axis=1)
        K /= one[:, None] + 1e-12
        one = np.clip((one - .8) / .15, 0, 1)
        U = U - K * np.clip((((U[:, None] - P[i]) * Q[i]).sum(2) * w).sum(1), -h / 2, h / 2)[:, None] * one[:, None]
    return creases(U, F, around), F


def creases(U, F, around):
    """The little teeth where two skins meet: only there, by turns inwards and outwards, so nothing shrinks."""
    n, e = corner_normals(U, F), around.e
    jump = 1 - (n[e[:, 0]] * n[e[:, 1]]).sum(1)
    most = np.zeros(len(U))
    np.maximum.at(most, e[:, 0], jump)
    np.maximum.at(most, e[:, 1], jump)
    w = (most > .16).astype(float)
    for _ in range(3):
        w = np.maximum(w, around(w) * 1.6 > .3).astype(float)
    for _ in range(4):
        w = .5 * w + .5 * around(w)
    for _ in range(40):
        U = U + .5 * w[:, None] * (around(U) - U)
        U = U - .36 * w[:, None] * (around(U) - U)
    return U


# --- what its look needs

def grid_of(v, f, s):
    """the body as small cubes s apart, and the lowest corner of the grid"""
    lo, t = np.floor(v.min(0)) - 1, np.concatenate([f[:, [0, 1, 2]], f[:, [0, 2, 3]]])
    n = ((np.ceil(v.max(0)) + 1 - lo) / s).astype(int)
    return filled(v, t, lo + s / 2 + (1.3e-5, 0, 2.1e-5), s, n), lo


def look(v, n, g, lo, s, rays=96, far=7.):
    """how hollow a corner lies (0 open, 1 shut in), and how thick the body is behind it"""
    at = lambda p: g[tuple(np.clip(((p - lo) / s).astype(int), 0, np.array(g.shape) - 1).T)]
    k = np.arange(rays) + .5
    c, a = 1 - 2 * k / rays, np.pi * (1 + 5 ** .5) * k
    shut, weight = np.zeros(len(v)), np.zeros(len(v))
    for d in np.stack([np.cos(a) * np.sqrt(1 - c * c), c, np.sin(a) * np.sqrt(1 - c * c)], 1):
        w, hit, start = np.clip(n @ d, 0, 1), np.zeros(len(v)), v + n * .45
        for r in np.arange(.3, far, s):
            hit[at(start + d * r) & (hit == 0)] = 1 - r / far
        shut += w * hit * (w > .05)
        weight += w * (w > .05)
    thick, on = np.zeros(len(v)), np.ones(len(v), bool)
    for r in np.arange(.35, 12, s):
        on &= at(v - n * r)
        thick[on] = r
    return shut / weight, thick


def write_mesh(path, v, f, n, hollow, thin):
    assert len(v) < 65536
    corner = np.zeros(len(v), np.dtype([('at', '<f4', 3), ('n', 'i1', 4), ('look', 'u1', 4)]))
    corner['at'], corner['n'][:, :3] = v, np.round(n * 127)
    corner['look'][:, 0], corner['look'][:, 1] = np.round(hollow * 255), np.round(thin * 255)
    t = np.concatenate([f[:, [0, 1, 2]], f[:, [0, 2, 3]]]).astype('<u2')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'wb') as out:
        out.write(struct.pack('<ii', len(v), t.size) + corner.tobytes() + t.tobytes())


# --- what one bumps into

def read_blocks(path):
    """size and {cell: state} of a structure file"""
    b, at = gzip.open(path, 'rb').read(), 0

    def take(fmt):
        nonlocal at
        v = struct.unpack_from('>' + fmt, b, at)
        at += struct.calcsize('>' + fmt)
        return v[0]

    def text():
        nonlocal at
        n = take('H')
        at += n
        return b[at - n:at].decode('utf-8')

    def value(tag):
        if tag == 9:
            t = take('b')
            return [value(t) for _ in range(take('i'))]
        if tag == 10:
            out = {}
            while t := take('b'):
                name = text()
                out[name] = value(t)
            return out
        return text() if tag == 8 else take({1: 'b', 2: 'h', 3: 'i', 4: 'q', 5: 'f', 6: 'd'}[tag])
    take('b'), text()
    root = value(10)
    names = [p['Name'] + (''.join(('[', ','.join(f'{k}={v}' for k, v in sorted(p['Properties'].items())), ']')) if 'Properties' in p else '') for p in root['palette']]
    return tuple(root['size']), {tuple(q['pos']): names[q['state']] for q in root['blocks']}


def cells(v, f, stone):
    """{cell of the structure file: how high the skin is in it, in eighths}. A cell belongs to the body from two fifths on, or if it is the low rest on top of one."""
    s = .125
    g, lo = grid_of(v, f, s)
    p = lo + (np.argwhere(g) + .5) * s
    # the design's place as the hall stands in its file: a quarter turn, the way in to the south
    count = collections.Counter(map(tuple, np.floor(np.stack([63 - p[:, 2], p[:, 1] + 2, p[:, 0] + 56], 1)).astype(int).tolist()))
    share = {c: k * s ** 3 for c, k in count.items() if c[1] >= FLOOR and c not in stone}
    body = {c for c, q in share.items() if q >= .4}
    body |= {c for c, q in share.items() if q >= .12 and (c[0], c[1] - 1, c[2]) in body}
    # low niches that one could be let out into but not step out of
    shut = lambda x, y, z: (x, y, z) in body or (x, y, z) in stone
    niche = {(x, y + 1, z) for x, y, z in body if not shut(x, y + 1, z) and not shut(x, y + 2, z) and shut(x, y + 3, z)
             and all(shut(x + a, y + 1, z + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))}
    body |= niche
    share.update(dict.fromkeys(niche, 1.))
    high = lambda c: 8 if (c[0], c[1] + 1, c[2]) in body else int(np.clip(round(share[c] * 8), 1, 8))
    return {c: high(c) for c in body}


def main():
    opt = dict(a[2:].partition('=')[::2] for a in sys.argv[1:] if a.startswith('--'))
    assets, out = next(a for a in sys.argv[1:] if not a.startswith('--')), opt.get('out', RES)
    folder = 'data/mcslime/structure/sr2_bld/'
    size, hall = read_blocks(os.path.join(RES, folder, 'core_hall.nbt'))
    lights = [c for c, st in read_blocks(os.path.join(RES, folder, 'core_hall_after.nbt'))[1].items() if st.startswith('minecraft:light[')]
    nets, body = {}, {}
    for name, node in (('splashed', ('objPrismaCoreMesh',)), ('calm', ('objPrismaCore_stable', 'CoreStable_postPulse'))):
        v, f = nets[name] = net(*sr2_core(assets, *node))
        body[name] = cells(v, f, hall)
    # the heart: a full cell of both, so that it never has to move, with as many full cells round it as there can be
    beside = lambda c: sum(body[k].get((c[0] + a, c[1] + b, c[2] + d)) == 8 for k in body for a, b, d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)))
    both = [c for c in body['splashed'] if body['splashed'][c] == 8 == body['calm'].get(c) and c not in lights]
    heart = min(both, key=lambda c: (-beside(c), abs(c[0] - 62) + abs(c[1] - 14) + abs(c[2] - 57), c))
    middle = np.array([heart[2] - 56, heart[1] - 2, 62 - heart[0]]) + .5
    print('heart in the file', heart, 'its middle in the design', middle.tolist(), 'full cells beside it', beside(heart), 'of 12')
    for name, (v, f) in nets.items():
        n = corner_normals(v, f)
        g, lo = grid_of(v, f, .25)
        hollow, thick = look(v, n, g, lo, .25)
        around = Around(f, len(v))
        for _ in range(4):
            hollow = (hollow + around(hollow)) / 2
        for _ in range(6):
            thick = (thick + around(thick)) / 2
        v = v - middle
        write_mesh(os.path.join(out, f'assets/mcslime/meshes/prisma_core_{name}.bin'), v, f, n, hollow, np.clip(1 - thick / 3.6, 0, 1))
        print(name, 'corners', len(v), 'triangles', 2 * len(f), 'box round the heart', v.min(0).round(2).tolist(), v.max(0).round(2).tolist())
    for name, file, level in (('splashed', 'core_hall_core', 13), ('calm', 'core_hall_core_after', 15)):
        put = {c: f'mcslime:prisma_core_skin[level={level if c in lights else 0},top={top}]' for c, top in body[name].items()}
        put.update({c: f'minecraft:light[level={level},waterlogged=false]' for c in lights if c not in put})
        put[heart] = f'mcslime:prisma_core[calm={str(name == "calm").lower()},facing=south]'      # it faces the way in
        sr2_building.write_structure(np.zeros(size, 'u1'), os.path.join(out, folder, file + '.nbt'), dict(sorted(put.items())), True)
        print(file, dict(collections.Counter(st.split('[')[0] for st in put.values())), 'lights in the skin', sum(c in lights for c in body[name]))


if __name__ == '__main__':
    main()
