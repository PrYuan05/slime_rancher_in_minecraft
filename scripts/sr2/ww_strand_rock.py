"""The cave rock round the Waterworks' outer court (SR2 zoneLabStrandEntrance, cellWaterworksEntryStrand) at 70%, one bit a block.

Writes scripts/sr2/ww_strand_rock.npz, which ww_strand_70.py reads: rock[x, y, z] and its low corner, in the same frame as
ww_corridor_70.py (x = 0.7(sx-1378), y = 100+0.7(sy-73), z = 20-0.7(sz+1059)). A block is rock where its middle lies inside
one of the closed cave meshes (walls, roofs, pillars, stalactites). The loose stones and the sand are laid by the builder.

Run from the root of the repo: python -I scripts/sr2/ww_strand_rock.py <SR2 export>/Assets/SceneHierarchyObject/zoneLabStrandEntrance.glb
"""
import sys, json, re, struct
import numpy as np

OUT = 'scripts/sr2/ww_strand_rock.npz'
LO, HI = np.array((-336, 34, 56)), np.array((-230, 130, 168))
ROCK = re.compile(r'caveWallCurved|caveRoof|caveCeilingHole|caveStal|cavePillar|cliffBase|cliffCurved|mtnRock|caveDoor', re.I)


class Scene:
    def __init__(self, path):
        b = open(path, 'rb').read()
        n = struct.unpack('<I', b[12:16])[0]
        self.j, self.bin = json.loads(b[20:20 + n]), memoryview(b)[28 + n:]
        self.nodes, self.parent, self.done = self.j['nodes'], {}, {}
        for i, x in enumerate(self.nodes):
            for c in x.get('children', []):
                self.parent[c] = i

    def local(self, x):
        if 'matrix' in x:
            return np.array(x['matrix'], float).reshape(4, 4).T
        a, b, c, d = x.get('rotation', (0, 0, 0, 1))
        m = np.eye(4)
        m[:3, :3] = np.array([[1 - 2 * (b * b + c * c), 2 * (a * b - c * d), 2 * (a * c + b * d)], [2 * (a * b + c * d), 1 - 2 * (a * a + c * c), 2 * (b * c - a * d)],
                              [2 * (a * c - b * d), 2 * (b * c + a * d), 1 - 2 * (a * a + b * b)]]) * np.array(x.get('scale', (1, 1, 1)))
        m[:3, 3] = x.get('translation', (0, 0, 0))
        return m

    def world(self, i):
        if i not in self.done:
            m = self.local(self.nodes[i])
            self.done[i] = self.world(self.parent[i]) @ m if i in self.parent else m
        return self.done[i]

    def path(self, i):
        s = self.nodes[i].get('name', '')
        while i in self.parent:
            i = self.parent[i]
            s = self.nodes[i].get('name', '') + '/' + s
        return s

    def array(self, a):
        a = self.j['accessors'][a]
        v = self.j['bufferViews'][a['bufferView']]
        t = np.dtype({5126: '<f4', 5123: '<u2', 5125: '<u4', 5121: 'u1'}[a['componentType']])
        k = {'VEC3': 3, 'SCALAR': 1}[a['type']]
        o, st = v.get('byteOffset', 0) + a.get('byteOffset', 0), v.get('byteStride') or t.itemsize * k
        ix = np.arange(a['count'])[:, None] * st + np.arange(t.itemsize * k)
        return np.frombuffer(self.bin, 'u1')[o + ix].copy().view(t).reshape(-1, k)

    def triangles(self, i):
        for p in self.j['meshes'][self.nodes[i]['mesh']]['primitives']:
            m, v = self.world(i), self.array(p['attributes']['POSITION'])
            v = v @ m[:3, :3].T + m[:3, 3] + (-1292.1, 0, -449.7)                    # where the zone stands in the world; glTF turns x round
            yield np.stack([.7 * (-v[:, 0] - 1378), 100 + .7 * (v[:, 1] - 73), 20 - .7 * (v[:, 2] + 1059)], 1)[self.array(p['indices']).ravel()].reshape(-1, 3, 3)


def inside(T, turns):
    """adds how often the mesh winds round each block's middle: rays along x, counted with the side they cross"""
    T = T - LO - .5
    (y0, z0), (y1, z1) = T[..., 1:].min(1).T, T[..., 1:].max(1).T
    ys, zs = turns.shape[1], turns.shape[2]
    a, b = np.ceil(y0).clip(0), np.floor(y1).clip(None, ys - 1)
    c, d = np.ceil(z0).clip(0), np.floor(z1).clip(None, zs - 1)
    for k in np.flatnonzero((a <= b) & (c <= d)):
        p, q, r = T[k]
        area = (q[1] - p[1]) * (r[2] - p[2]) - (q[2] - p[2]) * (r[1] - p[1])
        if abs(area) < 1e-9:
            continue
        Y, Z = np.meshgrid(np.arange(a[k], b[k] + 1) + 1.3e-4, np.arange(c[k], d[k] + 1) + 2.7e-4, indexing='ij')      # off the edges two triangles share
        u = ((Y - p[1]) * (r[2] - p[2]) - (Z - p[2]) * (r[1] - p[1])) / area
        v = ((q[1] - p[1]) * (Z - p[2]) - (q[2] - p[2]) * (Y - p[1])) / area
        hit = (u >= 0) & (v >= 0) & (u + v <= 1)
        for y, z, x in zip(Y[hit].astype(int), Z[hit].astype(int), np.ceil((p[0] + u * (q[0] - p[0]) + v * (r[0] - p[0]))[hit]).astype(int)):
            if x < turns.shape[0]:
                turns[max(x, 0), y, z] += 1 if area > 0 else -1


def main():
    s, rock, used = Scene(sys.argv[1]), np.zeros(HI - LO, bool), 0
    for i, x in enumerate(s.nodes):
        name = x.get('name', '')
        path = s.path(i)
        if 'mesh' not in x or re.search(r'LOD_?0?[1-9]', name) or 'cellWaterworksEntryStrand' not in path or not ROCK.search(name) \
                or re.search(r'FX|Collider|Trigger', path.split('cellWaterworksEntryStrand')[1]):
            continue
        for T in s.triangles(i):
            if (T.min((0, 1)) < HI).all() and (T.max((0, 1)) > LO).all():
                turns = np.zeros(rock.shape, np.int16)
                inside(T, turns)
                turns = np.cumsum(turns, 0)
                rock |= (turns != 0) & (turns[-1:] == 0)               # a ray that never gets out again went in through a hole in the mesh
                used += 1
    np.savez_compressed(OUT, rock=np.packbits(rock), shape=rock.shape, lo=LO)
    print(used, 'meshes', rock.sum(), 'blocks of rock')


if __name__ == '__main__':
    main()
