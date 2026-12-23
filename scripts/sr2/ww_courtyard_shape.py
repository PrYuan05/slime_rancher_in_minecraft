"""What stands in the Waterworks' main court (SR2 zoneLabStrandEntrance, cellWaterworksCourtyardMain) at 70%, in half blocks.

Writes scripts/sr2/ww_courtyard_shape.npz, which ww_courtyard_70.py reads: kind[x, y, z] (0 open, else 1 + the place in KINDS) and
its low corner, in the same frame as ww_corridor_70.py. SR2 builds this room from square blocks, arches, drums and pillars. A
square block is set to whole blocks (its height to half ones), so that walls come out flat; of anything else the half blocks
whose middle lies inside the mesh are taken. The coral cups and the curved glass are sheets: there it is the blocks they run through.
'panel' is SR2's darker brick (DesignWallFloor, ArchFiller): the flat wall behind the arches.

Run from the root of the repo: python -I scripts/sr2/ww_courtyard_shape.py <SR2 export>/Assets/SceneHierarchyObject/zoneLabStrandEntrance.glb
"""
import sys, os, re, collections
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from ww_strand_rock import Scene

OUT = 'scripts/sr2/ww_courtyard_shape.npz'
LO, HI = np.array((-200, 40, 184)), np.array((-118, 134, 278))
KINDS = ('panel', 'block', 'arch', 'drum', 'pillar', 'stair', 'planter', 'rock', 'coral', 'glass')      # a later one covers an earlier one
KIND = [('glass', r'CurvedGlass'), ('coral', r'platformReefCoral'), ('rock', r'rocksOcean'), ('planter', r'laby(rinth)?Planter|ruinPlanter03'), ('stair', r'labyStairs'),
        ('pillar', r'labyPillar|labyrinthPillar|ruinPillar'), ('drum', r'Cylinder|ruinPlanter01'), ('arch', r'Arch(?!Filler)|CeilingCorner'), ('block', r'Block_(Cube|Block)|Cube'), ('panel', r'DesignWall|ArchFiller')]
SKIP = r'Collider|Trigger|/FX|Light|Grate|glow|decal|SpawnJoint|Barrier|Weather|EnvironmentInter|Hanging|Seaweed|tree|Dirt|Lamp|Pipe|Block0\d|BlockP'


def crossings(T, t):
    """adds the mesh's crossings of the rays along the first axis: T in cells of t"""
    (y0, z0), (y1, z1) = T[..., 1:].min(1).T, T[..., 1:].max(1).T
    a, b = np.ceil(y0 - 1e-3).clip(0), np.floor(y1).clip(None, t.shape[1] - 1)
    c, d = np.ceil(z0 - 1e-3).clip(0), np.floor(z1).clip(None, t.shape[2] - 1)
    for k in np.flatnonzero((a <= b) & (c <= d)):
        p, q, r = T[k]
        area = (q[1] - p[1]) * (r[2] - p[2]) - (q[2] - p[2]) * (r[1] - p[1])
        if abs(area) < 1e-9:
            continue
        Y, Z = np.meshgrid(np.arange(a[k], b[k] + 1) + 1.3e-4, np.arange(c[k], d[k] + 1) + 2.7e-4, indexing='ij')
        u = ((Y - p[1]) * (r[2] - p[2]) - (Z - p[2]) * (r[1] - p[1])) / area
        v = ((q[1] - p[1]) * (Z - p[2]) - (q[2] - p[2]) * (Y - p[1])) / area
        hit = (u >= 0) & (v >= 0) & (u + v <= 1)
        x = np.ceil((p[0] + u * (q[0] - p[0]) + v * (r[0] - p[0]))[hit]).astype(int)
        ok = x < t.shape[0]
        np.add.at(t, (x[ok].clip(0), Y[hit].astype(int)[ok], Z[hit].astype(int)[ok]), 1 if area > 0 else -1)


def inside(T, size):
    """where rays along at least two of the three axes find themselves in the mesh"""
    votes = np.zeros(size, np.int8)
    for axis in range(3):
        o = [axis, (axis + 1) % 3, (axis + 2) % 3]
        t = np.zeros([size[i] for i in o], np.int16)
        crossings(T[..., o], t)
        t = np.cumsum(t, 0)
        votes += ((t != 0) & (t[-1:] == 0)).transpose(np.argsort(o))
    return votes >= 2


def square(T):
    """a block with its faces along the axes"""
    n = np.cross(T[:, 1] - T[:, 0], T[:, 2] - T[:, 0])
    area = np.linalg.norm(n, axis=1)
    return area[np.abs(n).max(1) > .995 * area].sum() > .8 * area.sum()


def main():
    s, parts = Scene(sys.argv[1]), collections.defaultdict(list)
    for i, x in enumerate(s.nodes):
        name = x.get('name', '')
        if 'mesh' not in x or re.search(r'LOD_?0?[1-9]', name):
            continue
        cell, _, path = s.path(i).partition('cellWaterworksCourtyardMain')
        if not path or re.search(SKIP, path):
            continue
        piece = i
        while piece in s.parent and re.search(r'LOD|trim|^[^/]*_0( \(\d+\))?$', s.nodes[piece].get('name', '')) and re.search(r'laby|ruin|Arch|Cube|rocks|platform', s.nodes[s.parent[piece]].get('name', '')):
            piece = s.parent[piece]
        for T in s.triangles(i):
            parts[piece].append(T)
    kind, seen = np.zeros((HI - LO) * 2, np.int8), collections.Counter()
    jobs = []
    for piece, ts in parts.items():
        T, name = np.concatenate(ts), s.nodes[piece].get('name', '')
        what = next((k for k, rx in KIND if re.search(rx, name)), None)
        if what is None or (T.max((0, 1)) < LO + .5).any() or (T.min((0, 1)) > HI - .5).any():
            continue
        jobs.append((KINDS.index(what) + 1, what, name, T))
    for k, what, name, T in sorted(jobs, key=lambda j: j[0]):
        lo, hi = T.min((0, 1)), T.max((0, 1))
        seen[what] += 1
        if (what == 'block' or 'DesignWall' in name) and square(T):
            a, b = np.round((lo - LO)) * 2, np.round((hi - LO)) * 2
            a[1], b[1] = np.round((lo[1] - LO[1]) * 2), np.round((hi[1] - LO[1]) * 2)
            a, b = a.astype(int), np.maximum(b, a + 1).astype(int)
            seen['set to whole blocks'] += 1
            kind[tuple(slice(max(p, 0), max(q, 0)) for p, q in zip(a, b))] = k
            continue
        a = np.floor((lo - LO) * 2).astype(int).clip(0) - 0
        b = np.minimum(np.ceil((hi - LO) * 2).astype(int) + 2, kind.shape)
        if (b <= a).any():
            continue
        part = kind[tuple(slice(p, q) for p, q in zip(a, b))]
        U = (T - LO) * 2 - a
        if what in ('coral', 'glass'):
            n = np.ceil(np.linalg.norm(np.cross(U[:, 1] - U[:, 0], U[:, 2] - U[:, 0]), axis=1) * 2 + 1).astype(int)
            rng = np.random.default_rng(1)
            at = np.repeat(np.arange(len(U)), n)
            u, v = rng.random((2, len(at)))
            f = u + v > 1
            u[f], v[f] = 1 - u[f], 1 - v[f]
            q = U[at, 0] + u[:, None] * (U[at, 1] - U[at, 0]) + v[:, None] * (U[at, 2] - U[at, 0])
            q = np.floor(q).astype(int)
            q = q[((q >= 0) & (q < part.shape)).all(1)]
            part[tuple(q.T)] = k
        else:
            part[inside(U - .5, part.shape)] = k
    np.savez_compressed(OUT, kind=kind, lo=LO)
    print(dict(seen), os.path.getsize(OUT), 'bytes', {n: int((kind == i + 1).sum()) for i, n in enumerate(KINDS)})


if __name__ == '__main__':
    main()
