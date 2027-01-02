"""One SR2 building, on its own (2026-12-21, user: 「先一棟一棟蓋好，再放進地圖」).

SR2 builds the Hub in cells (cellHubSwitchRoom, cellHub_Tower_A ...); each cell's Sector holds its parts in groups:
Main Nav (the floors and the building's own shell), Solid Filler (walls, stairs, props), Constructs, Deco, and the
terrain groups (Cliffs, Mountains, Rocks) and the living things (Flora, Grass, Slimes, Resources ...).

This tool takes one cell's building parts only (no terrain, no plants, no colliders or proxies), and voxelizes each mesh
by itself, at the Hub's scale (0.4 across, 0.55 up), nothing patched, smoothed or cut:
  - every face marks the blocks it passes through (the separating-axis test, sr2_voxel.conservative); a level face only
    the block whose top it is, so floors do not rise a block;
  - the inside of a closed mesh is filled down each column from an upward face to the face under it.
Out (in <out>/): <name>_parts.json (every part: name, group, SR2 material, mod-frame box), <name>_grid.npz (grid,
origin, the same as sr2_area_model's so sr2_area_view can show it), and with --views, front / side / top orthographic
views of SR2's meshes and of our blocks in one frame (<name>_views.png).

Run: python -I sr2_building.py <SceneHierarchyObject dir> <scene file> <cell> <out dir> [--views] [--groups=A,B,...]
     [--with=<regex>] [--without=<regex>] [--as=<class>:<regex>] [--vines] [--paths] [--trim=<regex>] [--plain-tops] [--one-piece] [--pool=x,y,z,r] [--flora=<block>=<regex>] [--put=<state>@x,y,z]
     [--shape=<block>[~d]=<regex>] [--ivy=<block>=<regex>] [--pillar=<tapered|ringed>@x,y,z[,turn]]
     [--minus=<finished building,...>]
     [--nbt=<structure .nbt>]   (the building in the Sky's blocks, for StageCaptureHelper's sr2_bld shot set)
"""
import sys, os, re, json, math, struct, collections
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from sr2_voxel import conservative

H, V = 0.40, 0.55
SX, SY, SZ = 1378, 73, -1059          # the Hub's anchor (sr2_area_model AREAS['sky']): SR2 game point -> mod point
AX, AY, AZ = 0, 100, 20   # y100 (coordinator 12-21): at 81 the great windmill (SR2 y -18) fell under the world


def Ry(deg):
    a = math.radians(deg)
    M = np.eye(4)
    M[0, 0], M[0, 2], M[2, 0], M[2, 2] = math.cos(a), math.sin(a), -math.sin(a), math.cos(a)
    return M


def T(x, y, z):
    M = np.eye(4)
    M[:3, 3] = (x, y, z)
    return M


# where each scene file sits in SR2's world (sr2_area_model TA / TB / TS); the rest: TB
SCENE_FRAME = {'zoneLabyrinthHub': T(-444.86, 0, -1425.22) @ Ry(90), 'zoneLabStrandEntrance': T(-1292.1, 0, -449.7)}
TB = T(-616, 0, 128)

# the groups that are the building (the rest is terrain, plants, creatures, lights, loot)
# (Cliffs and Mountains hold SR2 columns and glass domes too - the Prisma garden's - their rocks are props and rock)
BUILD_GROUPS = {'Main Nav', 'Solid Filler', 'Constructs', 'Deco', 'Cliffs', 'Mountains'}
SKIP = re.compile(r'(?i)_?LOD0?[2-9]|Collider|Collision|Proxy|Occlusion|FX|Decal|Particle|Audio|Trigger|Light(?!house)'
                  r'|Glow|Fog|Card|Hologram|Projector|Beam|Portal|Shadow|Debug|Gadget|SpawnJoint')
# what is not the building though it sits in its groups: loose rocks and rubble, plants, statues, props
PROP = re.compile(r'(?i)rock|rubble|BlockPile|statue|(?<!labyrinth)planter|veg|tree|bush|flower|grass|vine|leaf|leaves|fern|moss'
                  r'|mushroom|shroom|crate|barrel|lamp|lantern|torch|bench|table|chair|(?<!de)sign|banner|flag|pot\b|pottery'
                  # SR2's gadgets: our mechanisms stand there (LabyrinthLayout's mechanism table), not their shells
                  r'|Stabiliz|(?<!hub)Switch|Geyser|Battery|Wiring|(?<!Half)(?<!Quarter)Door(?!.*frame)|Gate|Teleport|Pedestal|Emitter|Receiver')
# SR2 material -> class (the same classes as sr2_area_model; colours for the views)
CLASSES = ['air', 'rock', 'brick', 'trim', 'pipe', 'water', 'lava', 'floor', 'grass', 'hill', 'darkrock', 'lightrock',
           'gold', 'steel', 'bronze', 'glass', 'coursed', 'ashlar', 'crack', 'soil', 'sand', 'moss']
MAT = [(r'^GoldBlending|NodeMaterialGold', 12), (r'Glass', 15), (r'Pipe', 4), (r'Water|Puddle', 5), (r'Lava', 6),
       (r'greenGrass|blueGrass|FloorBrick01_grass', 8), (r'SteelTrim|MetalTrim|SteelTiling', 13),
       (r'BronzeTrim|BronzeTiling|BrickTrim_bronze', 14), (r'LargeBrick|WallFlatLarge', 17),
       (r'WallBrick|LabyBrickTrim', 16), (r'WallDamage', 18), (r'RadiantTile|FloorBrick', 7), (r'veggieDirt|Hills_Dirt', 19),
       (r'Rock|Cliff|areaHills|envCaves|Magma_DarkRock', 1),
       (r'WallFlat|Labyrinth|laby', 2)]
MAT = [(re.compile('(?i)' + p), c) for p, c in MAT]
SKIP_MAT = re.compile(r'(?i)SkyClouds|Prisma ?Barrier|^Transparent|DepthOnly|WhiteBoxGrid|Portal|EnergyBeam|Light|Fog'
                      r'|EdgeDecal|Gigi|Lightning|caretaker|MossShell|Billboard|objbarrier|PlortStatue|PlortDoor|Mural'
                      r'|Pottery|Containers|Gardentools|Lamps|Fountain|Burrow|Stabiliz|DefaultHDMaterial|DefaultMaterial'
                      r'|ShadowBase|objFields(Trees|Vines|Flowers|Grass)|objLabyTree|Overgrown|TreeBark|TreeLeaves')
COL = np.array([[0, 0, 0], [138, 132, 124], [214, 206, 190], [222, 204, 150], [184, 140, 84], [80, 140, 200],
                [240, 110, 40], [150, 186, 178], [96, 168, 124], [112, 160, 92], [104, 98, 116], [172, 170, 162],
                [232, 192, 70], [150, 160, 172], [180, 120, 70], [176, 212, 232], [212, 186, 172], [226, 200, 188],
                [182, 172, 160], [122, 92, 62], [222, 202, 152], [80, 160, 150]], float)
PRIORITY = {1: 1, 3: 2, 14: 2, 2: 3, 8: 3, 16: 3, 17: 3, 18: 3, 12: 3, 7: 3, 4: 4, 13: 4, 15: 4, 5: 5, 6: 5}


def load(path):
    b = open(path, 'rb').read()
    l = struct.unpack('<I', b[12:16])[0]
    g = json.loads(b[20:20 + l])
    b0 = 20 + l
    bl = struct.unpack('<I', b[b0:b0 + 4])[0]
    return g, memoryview(b)[b0 + 8:b0 + 8 + bl]


def local(n):
    if 'matrix' in n:
        return np.array(n['matrix']).reshape(4, 4).T
    t = n.get('translation', [0, 0, 0])
    x, y, z, w = n.get('rotation', [0, 0, 0, 1])
    s = n.get('scale', [1, 1, 1])
    R = np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                  [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                  [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])
    M = np.eye(4)
    M[:3, :3] = R @ np.diag(s)
    M[:3, 3] = t
    return M


def accessor(g, BIN, i):
    a = g['accessors'][i]
    v = g['bufferViews'][a['bufferView']]
    n = {'SCALAR': 1, 'VEC3': 3, 'VEC2': 2, 'VEC4': 4}[a['type']]
    dt = {5126: np.float32, 5123: np.uint16, 5125: np.uint32, 5121: np.uint8}[a['componentType']]
    off = v.get('byteOffset', 0) + a.get('byteOffset', 0)
    st = v.get('byteStride', 0)
    isz = np.dtype(dt).itemsize
    if st and st != n * isz:
        raw = np.frombuffer(BIN, np.uint8, count=st * a['count'], offset=off).reshape(a['count'], st)
        return raw[:, :n * isz].copy().view(dt).reshape(a['count'], n)
    return np.frombuffer(BIN, dt, count=a['count'] * n, offset=off).reshape(a['count'], n)


def to_mod(P):
    return np.stack([AX + H * (-P[:, 0] - SX), AY + V * (P[:, 1] - SY), AZ - H * (P[:, 2] - SZ)], 1)


def mat_class(mat):
    if not mat or SKIP_MAT.search(mat):
        return None
    for p, c in MAT:
        if p.search(mat):
            return c
    return 2


def gather(src, scene, cell, groups, keep_rx=None, cut_rx=None):
    """[(part name, group, material, class, triangles in mod blocks)] of the cell's building parts. keep_rx: parts taken
    though PROP names them; cut_rx: nodes and materials left out."""
    g, BIN = load(os.path.join(src, scene + '.glb'))
    Z = SCENE_FRAME.get(scene, TB)
    out = []
    stack = [(r, Z, None, None, '') for r in g['scenes'][0]['nodes']]
    while stack:
        i, P, incell, group, part = stack.pop()
        n = g['nodes'][i]
        nm = n.get('name', '')
        W = P @ local(n)
        if incell is None and nm == cell:
            incell = cell
        elif incell is not None and group is None and nm in groups:
            group = nm
        elif group is not None and not part:
            part = re.sub(r'\s*\(\d+\)$', '', nm).strip()
        if incell is not None and (SKIP.search(nm) or (part and PROP.search(part) and not (keep_rx and keep_rx.search(part)))
                                   or (cut_rx and cut_rx.search(nm))):
            continue
        for c in n.get('children', []):
            stack.append((c, W, incell, group, part))
        if 'mesh' not in n or group is None:
            continue
        for p in g['meshes'][n['mesh']]['primitives']:
            if 'indices' not in p or p.get('mode', 4) != 4:
                continue
            mi = p.get('material')
            mat = g['materials'][mi].get('name', '') if mi is not None else ''
            c = mat_class(mat)
            kept = keep_rx and keep_rx.search(part or '')
            if c is None or (c == 1 and not kept) or (cut_rx and cut_rx.search(mat)):
                continue
            Vw = accessor(g, BIN, p['attributes']['POSITION']).astype(np.float64) @ W[:3, :3].T + W[:3, 3]
            I = accessor(g, BIN, p['indices']).reshape(-1).astype(np.int64).reshape(-1, 3)
            out.append((part or nm, group, mat, c, to_mod(Vw)[I]))
    return out


def voxelize(parts, bounds_parts=None):
    bp = bounds_parts if bounds_parts is not None else parts
    lo = np.floor(np.min([t.reshape(-1, 3).min(0) for *_, t in bp], 0)).astype(int) - 1
    hi = np.ceil(np.max([t.reshape(-1, 3).max(0) for *_, t in bp], 0)).astype(int) + 1
    shape = tuple(hi - lo + 1)
    grid = np.zeros(shape, np.uint8)
    prio = np.zeros(shape, np.uint8)

    def put(Q, c):
        Q = Q - lo
        ok = np.all((Q >= 0) & (Q < shape), 1)
        Q = Q[ok]
        p = PRIORITY.get(c, 3)
        m = prio[Q[:, 0], Q[:, 1], Q[:, 2]] <= p
        grid[Q[m, 0], Q[m, 1], Q[m, 2]] = c
        prio[Q[m, 0], Q[m, 1], Q[m, 2]] = p

    # where two parts share a block (an inner wall a third of a block behind the shell, at 0.4), the part that wraps
    # more wins: parts go smallest box first, so the building's outer shell, laid last, is what shows
    vol = lambda t: float(np.prod(np.ptp(t.reshape(-1, 3), 0) + 0.5))
    box = collections.defaultdict(float)
    for part, group, _, _, Tr in parts:
        box[(group, part)] = max(box[(group, part)], vol(Tr))
    for _, _, _, c, Tr in sorted(parts, key=lambda q: box[(q[1], q[0])]):
        nr = np.cross(Tr[:, 1] - Tr[:, 0], Tr[:, 2] - Tr[:, 0])
        ln = np.linalg.norm(nr, axis=1) + 1e-12
        steep = np.abs(nr[:, 1]) <= 0.7 * ln
        if steep.any():
            put(conservative(Tr[steep]), c)
        flat = Tr[~steep]
        if len(flat):   # a level face: the block whose top it is (its centre half a block under the face)
            put(np.floor(_points(flat) - [0, 0.5, 0] + [0, 1e-6, 0]).astype(np.int64) + [0, 0, 0], c)
        if c != 15:
            _fill(Tr, c, put)
    _skin(grid, lo, parts)
    return grid, lo


def _skin(grid, lo, parts):
    """The material a block shows: where an inner and an outer wall fall in one block (a third of a block apart at
    0.4), each face of the block open to the air takes the SR2 surface nearest that face, so the outside shows the
    outer wall and a room shows its own wall. A block with several open faces takes the side faces' vote first."""
    P, C = [], []
    for _, _, _, c, Tr in parts:
        q = _points(Tr, 0.3)
        P.append(q)
        C.append(np.full(len(q), c, np.uint8))
    P, C = np.concatenate(P), np.concatenate(C)
    Q = np.floor(P).astype(np.int64) - lo
    ok = np.all((Q >= 0) & (Q < grid.shape), 1)
    P, C, Q = P[ok], C[ok], Q[ok]
    S = np.array(grid.shape)
    key = (Q[:, 0] * S[1] + Q[:, 1]) * S[2] + Q[:, 2]
    solid = grid > 0
    pad = np.pad(solid, 1)
    best = {}
    # sides first, then top, then bottom: a wall's face reads before its cap
    for ax, sgn in [(0, 1), (0, -1), (2, 1), (2, -1), (1, 1), (1, -1)]:
        sl = [slice(1, -1)] * 3
        sl[ax] = slice(2, None) if sgn > 0 else slice(0, -2)
        open_ = solid & ~pad[tuple(sl)]                     # this face of the block is in the air
        o = np.lexsort((sgn * P[:, ax], key))                # per block, the point farthest out last
        last = np.r_[key[o][1:] != key[o][:-1], True]
        kk, cc = key[o][last], C[o][last]
        qi = np.unravel_index(kk, grid.shape)
        sel = open_[qi]
        for k, c in zip(kk[sel].tolist(), cc[sel].tolist()):
            best.setdefault(k, c)
    if best:
        k = np.fromiter(best.keys(), np.int64)
        grid.reshape(-1)[k] = np.fromiter(best.values(), np.uint8)


def _points(Tr, step=0.5):
    e = np.max(np.linalg.norm(Tr - np.roll(Tr, 1, axis=1), axis=2), axis=1)
    ks = np.clip(np.ceil(e / step), 1, 80).astype(int)
    out = [Tr.mean(1)]
    for k in np.unique(ks):
        S = Tr[ks == k]
        u, v = np.meshgrid(np.arange(k + 1), np.arange(k + 1))
        m = u + v <= k
        a, b = (u[m] / k)[None, :, None], (v[m] / k)[None, :, None]
        out.append((S[:, 0:1] * (1 - a - b) + S[:, 1:2] * a + S[:, 2:3] * b).reshape(-1, 3))
    return np.concatenate(out)


def _fill(Tr, c, put):
    """Inside a closed mesh: down each column centre from an upward face to the next face under it."""
    nrm = np.cross(Tr[:, 1] - Tr[:, 0], Tr[:, 2] - Tr[:, 0])
    keep = np.abs(nrm[:, 1]) > 1e-9
    Tr, ny = Tr[keep], nrm[keep, 1]
    if not len(Tr):
        return
    rows = []
    x0 = np.floor(Tr[:, :, 0].min(1) - 0.5).astype(int)
    x1 = np.floor(Tr[:, :, 0].max(1) - 0.5).astype(int) + 1
    z0 = np.floor(Tr[:, :, 2].min(1) - 0.5).astype(int)
    z1 = np.floor(Tr[:, :, 2].max(1) - 0.5).astype(int) + 1
    w, d = x1 - x0 + 1, z1 - z0 + 1
    for (ww, dd) in set(zip(w.tolist(), d.tolist())):
        sel = (w == ww) & (d == dd)
        S, X0, Z0, NY = Tr[sel], x0[sel], z0[sel], ny[sel]
        u, v = np.meshgrid(np.arange(ww), np.arange(dd), indexing='ij')
        cx = X0[:, None] + u.reshape(-1)[None, :] + 0.5
        cz = Z0[:, None] + v.reshape(-1)[None, :] + 0.5
        ax, az = S[:, 0, 0][:, None], S[:, 0, 2][:, None]
        bx, bz = S[:, 1, 0][:, None], S[:, 1, 2][:, None]
        qx, qz = S[:, 2, 0][:, None], S[:, 2, 2][:, None]
        den = (bz - qz) * (ax - qx) + (qx - bx) * (az - qz)
        den = np.where(np.abs(den) < 1e-12, 1e-12, den)
        l1 = ((bz - qz) * (cx - qx) + (qx - bx) * (cz - qz)) / den
        l2 = ((qz - az) * (cx - qx) + (ax - qx) * (cz - qz)) / den
        l3 = 1 - l1 - l2
        inside = (l1 >= -1e-9) & (l2 >= -1e-9) & (l3 >= -1e-9)
        y = l1 * S[:, 0, 1][:, None] + l2 * S[:, 1, 1][:, None] + l3 * S[:, 2, 1][:, None]
        ti, ci = np.nonzero(inside)
        if len(ti):
            rows.append(np.stack([np.floor(cx[ti, ci]), np.floor(cz[ti, ci]), y[ti, ci], (NY[ti] > 0).astype(float)], 1))
    if not rows:
        return
    h = np.concatenate(rows)
    h = h[np.lexsort((-h[:, 2], h[:, 1], h[:, 0]))]
    same_next = np.r_[(h[1:, 0] == h[:-1, 0]) & (h[1:, 1] == h[:-1, 1]), False]
    ups = np.nonzero((h[:, 3] > 0) & same_next)[0]       # an upward face with a face under it in the same column
    nxt = h[ups + 1]
    ups = ups[nxt[:, 3] == 0]                             # ... and that face faces down: inside the mesh
    if not len(ups):
        return
    top, bottom = h[ups, 2], h[ups + 1, 2]
    y0 = np.ceil(bottom - 0.5).astype(np.int64)
    y1 = np.floor(top - 0.5).astype(np.int64)
    n = np.maximum(y1 - y0 + 1, 0)
    if not n.sum():
        return
    rep = np.repeat(np.arange(len(n)), n)
    off = np.arange(n.sum()) - np.repeat(np.cumsum(n) - n, n)
    put(np.stack([h[ups, 0].astype(np.int64)[rep], y0[rep] + off, h[ups, 1].astype(np.int64)[rep]], 1), c)


# ---------------------------------------------------------------- views
def _shade(nrm, base):
    L = np.array([-0.45, 0.8, 0.4])
    L /= np.linalg.norm(L)
    k = 0.55 + 0.45 * np.clip(np.abs(nrm @ L), 0, 1)
    return np.atleast_2d(base) * k[..., None] if np.ndim(base) == 1 else base * k[..., None]


def mesh_view(parts, axis, lo, hi, px):
    """Orthographic z-buffer of SR2's triangles: axis 'front' (from +z), 'side' (from +x), 'top' (from +y)."""
    u, v, d, flipu = {'front': (0, 1, 2, False), 'side': (2, 1, 0, True), 'top': (0, 2, 1, False)}[axis]
    Wd, Ht = int((hi[u] - lo[u]) * px) + 1, int((hi[v] - lo[v]) * px) + 1
    img = np.full((Ht, Wd, 3), 245.0)
    zb = np.full((Ht, Wd), -1e9)
    for _, _, _, c, Tr in parts:
        nr = np.cross(Tr[:, 1] - Tr[:, 0], Tr[:, 2] - Tr[:, 0])
        nr /= np.linalg.norm(nr, axis=1, keepdims=True) + 1e-12
        col = _shade(nr, COL[c])
        U = (Tr[:, :, u] - lo[u]) * px
        if flipu:
            U = Wd - 1 - U
        Vv = (hi[v] - Tr[:, :, v]) * px if axis != 'top' else (Tr[:, :, v] - lo[v]) * px
        D = Tr[:, :, d]
        for t in range(len(Tr)):
            x0, x1 = int(max(U[t].min(), 0)), int(min(U[t].max(), Wd - 1))
            y0, y1 = int(max(Vv[t].min(), 0)), int(min(Vv[t].max(), Ht - 1))
            if x1 < x0 or y1 < y0:
                continue
            xs, ys = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
            (ax_, bx_, cx_), (ay_, by_, cy_) = U[t], Vv[t]
            den = (by_ - cy_) * (ax_ - cx_) + (cx_ - bx_) * (ay_ - cy_)
            if abs(den) < 1e-9:
                continue
            l1 = ((by_ - cy_) * (xs - cx_) + (cx_ - bx_) * (ys - cy_)) / den
            l2 = ((cy_ - ay_) * (xs - cx_) + (ax_ - cx_) * (ys - cy_)) / den
            l3 = 1 - l1 - l2
            m = (l1 >= 0) & (l2 >= 0) & (l3 >= 0)
            if not m.any():
                continue
            z = l1 * D[t, 0] + l2 * D[t, 1] + l3 * D[t, 2]
            sub = zb[y0:y1 + 1, x0:x1 + 1]
            w = m & (z > sub)
            sub[w] = z[w]
            img[y0:y1 + 1, x0:x1 + 1][w] = col[t]
    return img


def voxel_view(grid, org, axis, lo, hi, px):
    """The same frame over our blocks: the nearest block's face, one shade per face direction, grid lines."""
    u, v, d, flipu = {'front': (0, 1, 2, False), 'side': (2, 1, 0, True), 'top': (0, 2, 1, False)}[axis]
    G = np.moveaxis(grid, (u, v, d), (0, 1, 2))
    solid = G > 0
    n = G.shape[2]
    idx = np.where(solid.any(2), n - 1 - np.argmax(solid[:, :, ::-1], 2), -1)   # the nearest block (largest d)
    cls = np.where(idx >= 0, np.take_along_axis(G, np.maximum(idx, 0)[:, :, None], 2)[:, :, 0], 0)
    face = {'front': np.array([0, 0, 1.]), 'side': np.array([1., 0, 0]), 'top': np.array([0, 1., 0])}[axis]
    rgb = _shade(face[None], COL[cls])
    rgb[cls == 0] = 245
    # depth shading: farther blocks darker, so the steps read
    depth = np.where(idx >= 0, idx, 0) / max(n - 1, 1)
    rgb = rgb * (0.7 + 0.3 * depth[:, :, None])
    rgb[cls == 0] = 245
    o_u, o_v = org[u], org[v]
    Wd, Ht = int((hi[u] - lo[u]) * px) + 1, int((hi[v] - lo[v]) * px) + 1
    img = np.full((Ht, Wd, 3), 245.0)
    for j in range(Ht):
        wv = (hi[v] - (j + 0.5) / px) if axis != 'top' else (lo[v] + (j + 0.5) / px)
        bj = int(np.floor(wv)) - o_v
        if not 0 <= bj < G.shape[1]:
            continue
        for i0 in range(Wd):
            wu = lo[u] + (i0 + 0.5) / px
            if flipu:
                wu = hi[u] - (i0 + 0.5) / px
            bi = int(np.floor(wu)) - o_u
            if 0 <= bi < G.shape[0]:
                img[j, i0] = rgb[bi, bj]
    # block grid lines over solid pixels
    for j in range(Ht):
        wv = (hi[v] - (j + 0.5) / px) if axis != 'top' else (lo[v] + (j + 0.5) / px)
        if abs(wv - round(wv)) < 0.5 / px:
            img[j] *= np.where((img[j] < 244).any(1, keepdims=True), 0.85, 1)
    for i0 in range(Wd):
        wu = lo[u] + (i0 + 0.5) / px if not flipu else hi[u] - (i0 + 0.5) / px
        if abs(wu - round(wu)) < 0.5 / px:
            img[:, i0] *= np.where((img[:, i0] < 244).any(1, keepdims=True), 0.85, 1)
    return img


def sheet(parts, grid, org, out, title):
    from PIL import Image, ImageDraw, ImageFont
    lo = org.astype(float)
    hi = org + np.array(grid.shape)
    px = max(3, int(560 / max(hi - lo)))
    font = ImageFont.truetype('C:/Windows/Fonts/msjh.ttc', 20)
    rows = []
    for ax, name in [('front', '正面（從南往北看）'), ('side', '側面（從東往西看）'), ('top', '俯視')]:
        a = Image.fromarray(np.clip(mesh_view(parts, ax, lo, hi, px), 0, 255).astype(np.uint8))
        b = Image.fromarray(np.clip(voxel_view(grid, org, ax, lo, hi, px), 0, 255).astype(np.uint8))
        rows.append((name, a, b))
    W = max(r[1].width for r in rows) * 2 + 30
    Ht = sum(r[1].height + 34 for r in rows) + 40
    S = Image.new('RGB', (W, Ht), (30, 30, 30))
    dr = ImageDraw.Draw(S)
    dr.text((8, 6), title, fill=(255, 230, 150), font=font)
    y = 40
    for name, a, b in rows:
        dr.text((8, y), name + '　左：SR2 模型　右：我們的方塊', fill=(255, 230, 150), font=font)
        S.paste(a, (8, y + 30))
        S.paste(b, (a.width + 22, y + 30))
        y += a.height + 34
    S.save(out, quality=90)


def main():
    a = [x for x in sys.argv[1:] if not x.startswith('--')]
    opts = [x for x in sys.argv[1:] if x.startswith('--')]
    src, scene, cell, out = a[:4]
    groups = set(BUILD_GROUPS)
    global H, V
    for o in opts:
        if o.startswith('--scale='):   # blocks per SR2 metre, across and up (the Hub's 0.4 / 0.55; 1 = 1 block a metre)
            v = [float(t) for t in o.split('=', 1)[1].split(',')]
            H, V = v[0], v[-1]
        if o.startswith('--groups='):
            groups = set(o.split('=', 1)[1].split(','))
    os.makedirs(out, exist_ok=True)
    # --with=<regex>: parts PROP would drop that are the building here (stone planters, block piles, a door's stone frame);
    # --without=<regex>: nodes or materials to leave out (a door's leaf, SR2's rain puddles)
    rx = lambda key: next((re.compile(o.split('=', 1)[1]) for o in opts if o.startswith(key)), None)
    parts = gather(src, scene, cell, groups, rx('--with='), rx('--without='))
    # --as=<class>:<regex>: parts of plain wall stone (class 2) shown in another class's block, so a ledge or a cornice
    # reads against the wall behind it as SR2's light worn edges make it do
    for o in opts:
        if o.startswith('--as='):
            k, r = o[5:].split(':', 1)
            r = re.compile(r)
            parts = [(q[0], q[1], q[2], int(k) if q[3] == 2 and r.search(q[0]) else q[3], q[4]) for q in parts]
    # one building out of a cell that holds several (the Prisma room's cell: the garden, a tower, a glass dome): a part
    # (all its meshes together) stays when its box's centre, across, is in a --keep box and in no --drop box
    inside = lambda c, b: b[0] <= c[0] <= b[2] and b[1] <= c[2] <= b[3]
    keep = [[float(t) for t in o.split('=', 1)[1].split(',')] for o in opts if o.startswith('--keep=')]
    drop = [[float(t) for t in o.split('=', 1)[1].split(',')] for o in opts if o.startswith('--drop=')]
    if keep or drop:
        box = {}
        for part, group, _, _, Tr in parts:
            P = Tr.reshape(-1, 3)
            lo_, hi_ = box.get((group, part), (P.min(0), P.max(0)))
            box[(group, part)] = (np.minimum(lo_, P.min(0)), np.maximum(hi_, P.max(0)))
        centre = {k: (l + h) / 2 for k, (l, h) in box.items()}
        ok = {k for k, c in centre.items()
              if (not keep or any(inside(c, b) for b in keep)) and not any(inside(c, b) for b in drop)}
        parts = [q for q in parts if (q[1], q[0]) in ok]
    name = next((o.split('=', 1)[1] for o in opts if o.startswith('--name=')), cell)
    if '--full-dome' in opts:   # user: 「現在上方的圓頂要變全部補滿」 - SR2's half glass domes made whole
        parts = parts + full_domes(parts)
    if not parts:
        sys.exit('no building parts in ' + cell)
    summary = collections.OrderedDict()
    for part, group, mat, c, Tr in parts:
        k = (group, part)
        s = summary.setdefault(k, dict(group=group, part=part, tris=0, mats=collections.Counter(),
                                       lo=[1e9] * 3, hi=[-1e9] * 3))
        s['tris'] += len(Tr)
        s['mats'][CLASSES[c]] += len(Tr)
        s['lo'] = np.minimum(s['lo'], Tr.reshape(-1, 3).min(0)).tolist()
        s['hi'] = np.maximum(s['hi'], Tr.reshape(-1, 3).max(0)).tolist()
    rows = [dict(group=s['group'], part=s['part'], tris=s['tris'], mats=dict(s['mats']),
                 at=[round((l + h) / 2, 1) for l, h in zip(s['lo'], s['hi'])],
                 size=[round(h - l, 1) for l, h in zip(s['lo'], s['hi'])]) for s in summary.values()]
    rows.sort(key=lambda r: -r['tris'])
    if '--list' in opts:   # the parts only (the building list), no blocks
        lo = np.min([t.reshape(-1, 3).min(0) for *_, t in parts], 0)
        hi = np.max([t.reshape(-1, 3).max(0) for *_, t in parts], 0)
        print(json.dumps(dict(cell=cell, scene=scene, at=np.round((lo + hi) / 2).astype(int).tolist(),
                              size=np.round(hi - lo).astype(int).tolist(), parts=rows[:12]), ensure_ascii=False))
        return
    # --model=name:x,y,z,facing:regex - a piece SR2 has that we draw as a block model of its own (user on Tower B's ring:
    # 「塔B那個圓弧額外做模型」): its meshes (names matching regex, within 3.5 across and -1..7 up of the base block) are not
    # voxelized; its part blocks go in at the base block and the offsets MODELS gives (model frame, turned to facing)
    models = []
    for o in opts:
        if o.startswith('--model='):
            mname, xyz, rx = o[8:].split(':', 2)
            x, y, z, facing = xyz.split(',')
            models.append((mname, np.array([int(x), int(y), int(z)]), facing, re.compile(rx)))
    for mname, at, facing, rx in models:
        near = lambda T: (np.hypot(*(T.reshape(-1, 3).mean(0)[[0, 2]] - (at[[0, 2]] + 0.5))) < 3.5
                          and at[1] - 1 <= T.reshape(-1, 3).mean(0)[1] <= at[1] + 7)
        n0 = len(parts)
        parts = [q for q in parts if not (rx.search(q[0]) and near(q[4]))]
        print('model', mname, 'drops', n0 - len(parts), 'meshes')
    all_parts = parts
    pipe_segs = []
    if '--no-round-pipes' not in opts:
        parts, pipe_segs = extract_round_pipes(parts)
        if pipe_segs:
            print('round pipes:', collections.Counter(s['tier'] for s in pipe_segs))
    grid, org = voxelize(parts, bounds_parts=all_parts)
    pipe_extra = {}
    if pipe_segs:
        pipe_extra = apply_round_pipes(grid, org, pipe_segs)
    if '--no-round-pipes' not in opts:
        round_pipe_nozzles(grid, org, all_parts)
    water_extra = {}
    if '--tidy-water' in opts:
        water_extra, wstats = tidy_water(grid)
        print('tidy water:', wstats)
    if '--rough' in opts:   # user: the hills 「看起來太平整」 - carved, moss down their sides
        roughen(grid)
    for shaft in next((a[10:].split(',') for a in opts if a.startswith('--columns=')), []):
        print('columns', shaft, columns(grid, org, parts, shaft))   # user on D's gazebo: 「柱子感覺不太對」
    if '--full-dome' in opts:   # user: 「上方的圓頂加上六字 然後加上包邊」 - six copper ribs and a copper rim
        dome_frame(grid, org, parts)
    json.dump(dict(cell=cell, scene=scene, origin=org.tolist(), shape=list(grid.shape),
                   blocks=int((grid > 0).sum()), parts=rows), open(os.path.join(out, name + '_parts.json'), 'w',
                                                                       encoding='utf-8'), ensure_ascii=False, indent=1)
    np.savez_compressed(os.path.join(out, name + '_grid.npz'), grid=grid, origin=org)
    print(f'{cell}: {len(parts)} meshes in {len(rows)} parts, {int((grid > 0).sum())} blocks, box {org.tolist()} '
          f'+ {list(grid.shape)}')
    if '--views' in opts:
        sheet(all_parts, grid, org, os.path.join(out, name + '_views.jpg'), f'{cell}（SR2 對我們的方塊，{H} / {V} 比例）')
    for o in opts:
        if o.startswith('--nbt='):
            path = o.split('=', 1)[1]
            extra = {**pipe_extra, **water_extra} if (pipe_extra or water_extra) else None
            if '--decor' in opts:   # the decor of this building only: kept and dropped by its centre, as the parts
                tree_extra = []
                for a in opts:   # --tree=kind:x,y,z - a tree the play shows that SR2 spawns in game (no node), SR2's mango size
                    if a.startswith('--tree='):
                        k, xyz = a[7:].split(':')
                        x, y, z = map(float, xyz.split(','))
                        tree_extra.append((k, np.array([x - 2.5, y, z - 2.5]), np.array([x + 2.5, y + 6, z + 2.5])))
                boxes = tree_extra + [b for b in decor_boxes(src, scene, cell)
                         if (not keep or any(inside((b[1] + b[2]) / 2, k) for k in keep))
                         and not any(inside((b[1] + b[2]) / 2, d) for d in drop)]
                dec = decor_blocks(boxes, grid, org)
                extra = {**dec, **(extra or {})}
            extra = dict(extra or {})
            if '--one-piece' in opts:
                # what stands on a round pillar is held by it, so the pillars count as stone here
                held = [c for c, *_ in pillar_cells(opts, org) if not grid[c]]
                for c in held:
                    grid[c] = 1
                one_piece(grid)
                for c in held:
                    grid[c] = 0
            if '--paths' in opts:
                paint_paths(src, scene, cell, grid, org)
            for a in opts:
                if a.startswith('--trim='):
                    trim_lines(src, scene, cell, grid, org, 22, re.compile(a[7:]))
            for a in opts:   # --pool=x,y,z,r: still water at that level, from that block out to its rim; none if it would run out
                if a.startswith('--pool='):
                    pool(grid, org, extra, *map(int, a[7:].split(',')))
            for a in opts:   # --shape=<block>[~d]=<regex of a prop's name or material>: those props as round bodies of that block, over
                # the wall they sit in (a carved head); ~d moves each d blocks toward the middle of them all, out of a wall that
                # the voxels made thicker
                if a.startswith('--shape='):
                    st, r = a[8:].rsplit('=', 1)
                    st, _, d = st.partition('~')
                    T_ = [Tr.reshape(-1, 3) for nm, mat, Tr, _ in cell_tris(src, scene, cell) if re.search(r, nm + ' ' + mat)]
                    box = [((t.min(0) + t.max(0)) / 2, (t.max(0) - t.min(0)) / 2) for t in T_]
                    mid, n = np.mean([c for c, _ in box], 0) if box else None, 0
                    for c, h in box:
                        v = (mid - c) * [1, 0, 1]
                        c = c + v / (np.linalg.norm(v) + 1e-9) * float(d or 0)
                        q = np.stack(np.meshgrid(*(np.arange(int(l), int(u) + 1) for l, u in zip(np.floor(c - h), np.ceil(c + h))),
                                                 indexing='ij'), -1).reshape(-1, 3)
                        for t in map(tuple, (q[(((q + 0.5 - c) / h) ** 2).sum(1) <= 1.0] - org).tolist()):
                            if all(0 <= x_ < m for x_, m in zip(t, grid.shape)):
                                grid[t] = 0
                                extra[t] = st
                                n += 1
                    print(f'shape: {len(box)} in {n} {st}')
            ivy = [a[6:].rsplit('=', 1) for a in opts if a.startswith('--ivy=')]
            for st, r in ivy:   # --ivy=<block>=<regex of a material>: SR2's coloured ivy as leaf blocks on the wall, where it is dense
                extra.update(ivy_blocks(src, scene, cell, grid, org, extra, st, re.compile(r)))
            if '--vines' in opts:
                extra.update(vine_blocks(src, scene, cell, grid, org, extra, [re.compile(r) for _, r in ivy]))
            for a in opts:   # --flora=<block>=<regex of a prop's name or material>: one on the open top under each such prop's middle
                if a.startswith('--flora='):
                    st, r = a[8:].rsplit('=', 1)
                    n = 0
                    for nm, mat, Tr, _ in cell_tris(src, scene, cell):
                        if not re.search(r, nm + ' ' + mat) or re.search('(?i)vine', nm):
                            continue
                        x, y, z = (np.floor((Tr.min((0, 1)) + Tr.max((0, 1))) / 2).astype(int) - org).tolist()
                        small = lambda c: re.search('short_grass|flower|tuft', extra.get(c, '')) and 'tuft' not in st
                        for dx, dz in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (1, -1), (-1, 1), (-1, -1)):
                            q = next((c for c in ((x + dx, yy, z + dz) for yy in (y, y - 1, y + 1, y - 2))
                                      if all(0 <= t < m for t, m in zip(c, grid.shape)) and c[1] and not grid[c]
                                      and (c not in extra or small(c))
                                      and grid[c[0], c[1] - 1, c[2]] in (1, 2, 3, 7, 8, 14, 16, 17, 18, 21, 22)), None)
                            if q:   # against a wall or a plant its own cell is taken: the open one beside it
                                extra[q] = st
                                n += 1
                                break
                    print(f'flora: {n} {st}')
            for a in opts:   # --put=<block state>@x,y,z: one block, over what is there (a lamp in its niche; a preview's mechanism)
                if a.startswith('--put='):
                    st, xyz = a[6:].rsplit('@', 1)
                    c = tuple(int(v) - int(o_) for v, o_ in zip(xyz.split(','), org))
                    grid[c] = 0
                    extra.pop(c, None)
                    if st != 'air':
                        extra[c] = st
            # --pillar=<tapered|ringed>@x,y,z[,turn]: a round stone pillar (LabyrinthRoundPillarBlock), its foot's middle there;
            # drop SR2's own with --without. Where the pillar is thin, a wall or beam it meets keeps its blocks
            kept = 0
            for c, state, thin in pillar_cells(opts, org):
                if thin and grid[c]:
                    kept += 1
                    continue
                grid[c] = 0
                extra[c] = state
            if kept:
                print(f'pillars: {kept} wall blocks kept')
            for mname, at, facing, rx in models:
                extra = dict(extra or {})
                if mname == 'moon_ring':
                    # User 2026-12-21: 「留模型就好」 - strip old pedestal voxels around part 0 and keep a flat teal moss floor underneath
                    for dy in (0, 1):
                        for dx in (-1, 0, 1):
                            for dz in (-1, 0, 1):
                                c = tuple(int(v) for v in at + [dx, dy, dz] - org)
                                if all(0 <= c[i] < grid.shape[i] for i in range(3)):
                                    grid[c] = 0
                                    extra.pop(c, None)
                    for dx in (-1, 0, 1):
                        for dz in (-1, 0, 1):
                            c = tuple(int(v) for v in at + [dx, -1, dz] - org)
                            if all(0 <= c[i] < grid.shape[i] for i in range(3)):
                                grid[c] = 21
                                extra.pop(c, None)
                for part, (mx, my, mz) in MODELS[mname].items():
                    dx, dz = {'north': (mx, mz), 'east': (-mz, mx), 'south': (-mx, -mz), 'west': (mz, -mx)}[facing]
                    c = tuple(int(v) for v in at + [dx, my, dz] - org)
                    grid[c] = 0
                    extra[c] = f'mcslime:labyrinth_{mname}[facing={facing},part={part}]'
            for a in opts:   # --minus=<name,...>: finished buildings (sr2_bld/<name>.nbt with its _mechs.json) keep the blocks they share
                if a.startswith('--minus='):
                    minus(grid, org, extra, a[8:].split(','))
                    one_piece(grid)   # slivers of a pier that ran into the finished building
            write_structure(grid, path, extra, '--plain-tops' in opts)
            if extra:
                print('decor', collections.Counter(v.split('[')[0] for v in extra.values()).most_common())
            print(f'structure {path}: size {list(grid.shape)}')


def minus(grid, org, extra, names):
    """Takes out of this building every block another, finished one has too, and the vines left with nothing to hang on."""
    import check_building as cb
    for name in names:
        path = os.path.join(cb.BLD, name + '.nbt')
        P = cb.load(path)[1] + np.array(cb.origin_of(path)) - org
        P = P[np.all((P >= 0) & (P < grid.shape), 1)]
        n = 0
        for c in map(tuple, P.tolist()):
            n += bool(grid[c]) or c in extra
            grid[c] = 0
            extra.pop(c, None)
        print(f'minus {name}: {n} blocks')
    side = dict(north=(0, -1), south=(0, 1), west=(-1, 0), east=(1, 0))
    gone = 0
    for c in sorted((c for c, s in extra.items() if s.startswith('minecraft:vine')), key=lambda c: -c[1]):
        faces = [f for f in side if f + '=true' in extra[c]]
        up = extra.get((c[0], c[1] + 1, c[2]), '')

        def holds(f):
            w = (c[0] + side[f][0], c[1], c[2] + side[f][1])
            return (all(0 <= v < m for v, m in zip(w, grid.shape)) and grid[w]) or (up.startswith('minecraft:vine') and f + '=true' in up)
        if faces and not any(holds(f) for f in faces):
            del extra[c]
            gone += 1
    print(f'minus: {gone} vines with nothing left to hang on')


def full_domes(parts):
    """The other half of each SR2 half glass dome: mirrored across the plane through its apex (its flat side)."""
    out = []
    for part, group, mat, c, Tr in parts:
        if not re.search(r'(?i)GlassDomeHalf', part):
            continue
        P = Tr.reshape(-1, 3)
        ext = np.ptp(P, 0)
        ax = 0 if ext[0] < ext[2] else 2            # the short side across is the cut one
        apex = P[P[:, 1].argmax(), ax]
        M = Tr.copy()
        M[:, :, ax] = 2 * apex - M[:, :, ax]
        out.append((part + '_mirror', group, mat, c, M[:, ::-1]))
    return out


def dome_frame(grid, org, parts, spokes=6):
    """Each whole glass dome (a GlassDomeHalf and its mirror): six copper ribs from the crown down (one along the
    seam the mirror made), a copper ring round the crown, and the rim - a copper band two blocks high round the foot,
    one block proud of the glass - as SR2's domes are framed (the arcade dome C, the footage's copper-ribbed dome)."""
    for part, group, mat, c, Tr in parts:
        if not re.search(r'(?i)GlassDomeHalf', part) or part.endswith('_mirror'):
            continue
        P = Tr.reshape(-1, 3)
        lo, hi = P.min(0), P.max(0)
        ax = 0 if (hi - lo)[0] < (hi - lo)[2] else 2
        apex = P[P[:, 1].argmax()]
        centre = np.array([(lo[0] + hi[0]) / 2, (lo[2] + hi[2]) / 2])
        centre[0 if ax == 0 else 1] = apex[ax]
        R = (hi - lo)[2 if ax == 0 else 0] / 2
        y0, y1 = lo[1], hi[1]
        X, Y, Z = np.meshgrid(np.arange(grid.shape[0]) + org[0] + 0.5, np.arange(grid.shape[1]) + org[1] + 0.5,
                              np.arange(grid.shape[2]) + org[2] + 0.5, indexing='ij')
        dx, dz = X - centre[0], Z - centre[1]
        r = np.hypot(dx, dz)
        inside = (r <= R + 2.5) & (Y >= y0 - 1) & (Y <= y1 + 1.5)
        glass = inside & (grid == 15)
        seam = 0.0 if ax == 2 else np.pi / 2                 # a rib along the seam
        th = np.mod(np.arctan2(dz, dx) - seam, np.pi / (spokes / 2))
        off = np.minimum(th, np.pi / (spokes / 2) - th) * r  # blocks to the nearest rib, round the dome
        rib = glass & (off <= 0.9)
        crown = glass & (np.abs(r - 0.18 * R) <= 1.0)
        foot = glass & (Y <= y0 + 2.0)
        grid[rib | crown | foot] = 14
        # the rim proud of the glass: the ring one block outside the foot, where it is air
        rim = inside & (grid == 0) & (Y >= y0 - 0.5) & (Y <= y0 + 2.0) & (r > R - 0.5) & (r <= R + 1.5)
        grid[rim] = 14


def columns(grid, org, parts, name, rmax=2.0):
    """Round shafts a part's thin columns lost in voxelizing: per 1 m band its vertices cluster in xz;
    a cluster no wider than rmax that comes back in 2+ bands is a column, filled round from the
    colonnade's lowest band to its highest where the grid is air (D's gazebo kept a few blocks of its six)."""
    from scipy.cluster.hierarchy import fcluster, linkage
    P = np.concatenate([Tr.reshape(-1, 3) for p, _, _, c, Tr in parts if p == name])
    found = {}
    for y in range(int(np.floor(P[:, 1].min())), int(np.ceil(P[:, 1].max()))):
        Q = np.unique(np.round(P[(P[:, 1] >= y) & (P[:, 1] < y + 1)][:, [0, 2]], 2), axis=0)
        if len(Q) < 4:
            continue
        L = fcluster(linkage(Q, 'single'), 1.0, 'distance')
        for k in np.unique(L):
            S = Q[L == k]
            c = S.mean(0)
            r = np.linalg.norm(S - c, axis=1).max()
            if r <= rmax and len(S) >= 4:
                key = tuple(np.round(c))
                f = found.setdefault(key, [c, r, y, y, 0])
                f[1], f[2], f[3], f[4] = min(f[1], r), min(f[2], y), max(f[3], y), f[4] + 1   # the shaft: its narrowest band
    done = []
    cols = [f for f in found.values() if f[4] >= 2]
    if not cols:
        return done
    Y0, Y1 = min(f[2] for f in cols), max(f[3] for f in cols)   # one colonnade: its columns share base and capital
    for c, r, y0, y1, nb in cols:
        y0, y1 = Y0, Y1
        # a shaft 2-3 m across is a plus of 5 blocks round its block (the coordinator: a square section
        # reads wrong); the rest of the 2 m round it is cleared, so a 4x3 lump or two shafts run together go
        cx, cz = int(np.floor(c[0])), int(np.floor(c[1]))
        ci, ck = cx - org[0], cz - org[2]
        open_ = [y for y in range(y0, y1 + 1)   # bands where the column stands free: base, capital and the ring they carry stay
                 if (grid[max(ci - 3, 0):ci + 4, y - org[1], max(ck - 3, 0):ck + 4] > 0).mean() < 0.4]
        for x in range(cx - 2, cx + 3):
            for z in range(cz - 2, cz + 3):
                i, k = x - org[0], z - org[2]
                if not (0 <= i < grid.shape[0] and 0 <= k < grid.shape[2]):
                    continue
                col = grid[i, max(y0 - org[1], 0):y1 + 1 - org[1], k]
                if abs(x - cx) + abs(z - cz) <= (1 if r < 1.6 else 2):
                    col[col == 0] = 2
                elif np.hypot(x + 0.5 - c[0], z + 0.5 - c[1]) <= 2.0:
                    for y in open_:
                        grid[i, y - org[1], k] = 0
        done.append((round(float(c[0]), 1), round(float(c[1]), 1), round(float(r), 2), y0, y1))
    return done


def roughen(grid, seed=7):
    """SR2's grassy hills (class 8, cylinders at 1:1) carved: up to ~3.5 blocks off their sides by a smooth noise, less
    off their tops (a top is walked on), only where the body is thick; then teal moss runs 0-3 blocks down the sides
    under each top. Thin class-8 floors and every other class stay as they are."""
    from scipy import ndimage
    rng = np.random.default_rng(seed)
    hill = grid == 8
    if not hill.any():
        return
    dist = ndimage.distance_transform_edt(hill, sampling=(1, 2, 1))   # up and down count double: tops carve less
    thick = ndimage.maximum_filter(dist, size=13) >= 6
    sh = grid.shape
    low = rng.random((sh[0] // 8 + 2, sh[1] // 6 + 2, sh[2] // 8 + 2))
    noise = ndimage.zoom(low, (sh[0] / (low.shape[0] - 1), sh[1] / (low.shape[1] - 1), sh[2] / (low.shape[2] - 1)),
                         order=3)[:sh[0], :sh[1], :sh[2]]
    fine = ndimage.zoom(rng.random((sh[0] // 3 + 2, sh[1] // 3 + 2, sh[2] // 3 + 2)), 3, order=1)[:sh[0], :sh[1], :sh[2]]
    depth = 0.5 + 3.0 * np.clip(noise * 0.75 + fine * 0.35, 0, 1)
    # never the ground: a top anyone stands on (any class, air over it), the 2 blocks under it, and 1 block round
    # that across - v2 carved 241 blocks out from under the garden floor and split it in two (the road session's run)
    solid = grid > 0
    top = solid.copy()
    top[:, :-1] &= ~solid[:, 1:]
    keep = top.copy()
    for d in (1, 2):
        keep[:, :-d] |= top[:, d:]
    keep = ndimage.binary_dilation(keep, structure=np.ones((3, 1, 3), bool))
    cut = hill & thick & (dist <= depth) & ~keep
    grid[cut] = 0
    # moss down the sides: under each column's top hill block, 0-3 blocks of side-open hill turn moss (class 21)
    hill = grid == 8
    solid = grid > 0
    side = np.zeros_like(solid)
    side[1:-1] |= ~solid[2:] | ~solid[:-2]
    side[:, :, 1:-1] |= ~solid[:, :, 2:] | ~solid[:, :, :-2]
    up_open = np.ones_like(solid)
    up_open[:, :-1] = ~solid[:, 1:]
    run = np.floor(4 * fine).astype(int)                         # 0..3, in clusters
    tops = hill & up_open
    for d in range(1, 4):
        below = np.zeros_like(tops)
        below[:, :-d] = tops[:, d:]
        grid[below & hill & side & (run >= d)] = 21


# ---------------------------------------------------------------- round grey pipes (3-tier radius dispatch)
PIPE_PART_RX = re.compile(r'(?i)(^labyPipe|PipeSystem|CurvedPipes)')
PIPE_FITTING_RX = re.compile(r'(?i)(Connector|Grate|Support|Cap)')


def extract_round_pipes(parts):
    """Split straight cylindrical pipe meshes (class 13 steel) out of parts so they become clean round grey pipes
    instead of square conservative-voxelized pillars. Elbows / wall connectors stay in parts."""
    kept, segs = [], []
    for q in parts:
        part, group, mat, c, Tr = q
        if c != 13 or not PIPE_PART_RX.search(part) or PIPE_FITTING_RX.search(part):
            kept.append(q)
            continue
        P = np.unique(np.round(Tr.reshape(-1, 3), 3), axis=0)
        if len(P) < 12:
            kept.append(q)
            continue
        mean = P.mean(0)
        X = P - mean
        _, vecs = np.linalg.eigh(X.T @ X / len(P))
        axis = vecs[:, 2]
        proj = X @ axis
        t0, t1 = float(proj.min()), float(proj.max())
        length = t1 - t0
        perp = X - proj[:, None] * axis[None, :]
        rad = np.linalg.norm(perp, axis=1)
        r_med, r_std = float(np.median(rad)), float(rad.std())
        ax_align = float(np.max(np.abs(axis)))
        # Straight cylinder test: uniform cross-section radius and elongated along its axis
        if r_std >= 0.40 or length < max(3.0, 2.0 * r_med):
            kept.append(q)
            continue
        if r_med <= 0.65:
            tier = 'thin'
        elif r_med <= 1.30 and ax_align >= 0.85:
            tier = 'med_2x2'
        else:
            tier = 'thick'
        segs.append(dict(part=part, tier=tier, p0=mean + t0 * axis, p1=mean + t1 * axis,
                         axis=axis, length=length, r=r_med))
    return kept, segs


def apply_round_pipes(grid, org, segs):
    """Stamp 3-tier round grey pipes into grid / extra:
      - thin (r <= 0.65, d <= 1.3m): 1-block andesite_wall (vertical) / light_gray_concrete (horizontal), NEVER solo labyrinth_pipe
      - med_2x2 (0.65 < r <= 1.3, axis-aligned): 2x2 mcslime:labyrinth_pipe[axis,corner=0..3] + labyrinth_pipe_ring every 5 blocks
      - thick (r > 1.3, d > 2.6m): circular cross-section mask in class 13 (labyrinth_steel) + flange ring (class 14) every 7 blocks
    """
    extra = {}
    S = np.array(grid.shape)
    for seg in segs:
        tier, p0, p1, axis, length, r = seg['tier'], seg['p0'], seg['p1'], seg['axis'], seg['length'], seg['r']
        if tier == 'thin':
            n = max(int(math.ceil(length * 2)), 1)
            blk = 'minecraft:andesite_wall' if abs(axis[1]) >= 0.85 else 'minecraft:light_gray_concrete'
            for k in range(n + 1):
                pt = p0 + (p1 - p0) * (k / n)
                q = np.floor(pt).astype(int) - org
                if np.all(q >= 0) and np.all(q < S):
                    grid[tuple(q)] = 0
                    extra[tuple(q)] = blk
        elif tier == 'med_2x2':
            ax_i = int(np.argmax(np.abs(axis)))
            ax_name = ('x', 'y', 'z')[ax_i]
            cross = [a for a in (0, 1, 2) if a != ax_i]
            ctr = (p0 + p1) / 2
            a0 = int(round(ctr[cross[0]])) - 1
            b0 = int(round(ctr[cross[1]])) - 1
            s0 = int(math.floor(min(p0[ax_i], p1[ax_i])))
            s1 = int(math.ceil(max(p0[ax_i], p1[ax_i]))) - 1
            for s in range(s0, s1 + 1):
                is_ring = (s - s0) % 5 == 2 and s0 < s < s1
                bid = 'mcslime:labyrinth_pipe_ring' if is_ring else 'mcslime:labyrinth_pipe'
                for da in (0, 1):
                    for db in (0, 1):
                        # LabyrinthPipeBlock.state: corner = (da == 0 ? 1 : 0) | (db == 0 ? 2 : 0)
                        corner = (1 if da == 0 else 0) | (2 if db == 0 else 0)
                        wp = [0, 0, 0]
                        wp[ax_i] = s
                        wp[cross[0]] = a0 + da
                        wp[cross[1]] = b0 + db
                        q = np.array(wp, int) - org
                        if np.all(q >= 0) and np.all(q < S):
                            grid[tuple(q)] = 0
                            extra[tuple(q)] = f'{bid}[axis={ax_name},corner={corner}]'
        else:   # thick (r > 1.3): exact circular cross-section + copper flange ring every 7 blocks
            pad = r + 1.2
            lo = np.maximum(np.floor(np.minimum(p0, p1) - pad).astype(int) - org, 0)
            hi = np.minimum(np.ceil(np.maximum(p0, p1) + pad).astype(int) - org, S - 1)
            if np.any(lo > hi):
                continue
            xs = np.arange(lo[0], hi[0] + 1) + org[0] + 0.5
            ys = np.arange(lo[1], hi[1] + 1) + org[1] + 0.5
            zs = np.arange(lo[2], hi[2] + 1) + org[2] + 0.5
            X, Y, Z = np.meshgrid(xs, ys, zs, indexing='ij')
            dx, dy, dz = X - p0[0], Y - p0[1], Z - p0[2]
            t = dx * axis[0] + dy * axis[1] + dz * axis[2]
            px = dx - t * axis[0]
            py = dy - t * axis[1]
            pz = dz - t * axis[2]
            d = np.sqrt(px * px + py * py + pz * pz)
            sub = grid[lo[0]:hi[0] + 1, lo[1]:hi[1] + 1, lo[2]:hi[2] + 1]
            in_len = (t >= -0.35) & (t <= length + 0.35)
            body = in_len & (d <= r)
            # Flange ring every 7 blocks along straight pipe, slightly proud (+0.55) of the pipe surface
            ring_band = (t >= 1.5) & (t <= length - 1.5) & (np.abs(((t - 3.5) % 7.0) - 3.5) <= 0.55)
            flange = ring_band & (d > r - 0.5) & (d <= r + 0.55)
            sub[body] = 13
            sub[flange & (sub == 0)] = 14
            sub[flange & (sub == 13)] = 14
    return extra


def round_pipe_nozzles(grid, org, parts):
    """Turn blocky labyPipeConnectorWall meshes (like D courtyard's 3 waterfall outlets) into clear circular
    grey steel spouts (class 13) with a copper flange ring (class 14) so waterfalls clearly exit round pipes."""
    S = np.array(grid.shape)
    seen = []
    for part, group, mat, c, Tr in parts:
        if c != 13 or not re.search(r'(?i)labyPipeConnectorWall', part):
            continue
        P = Tr.reshape(-1, 3)
        lo_w, hi_w = P.min(0), P.max(0)
        ctr = (lo_w + hi_w) / 2
        # Only reshape outlets sitting above a water column (so unrelated interior wall flanges are untouched)
        cx, cy, cz = int(round(ctr[0])) - org[0], int(round(lo_w[1])) - org[1], int(round(ctr[2])) - org[2]
        x0, x1 = max(0, cx - 3), min(S[0], cx + 4)
        z0, z1 = max(0, cz - 3), min(S[2], cz + 4)
        y0, y1 = max(0, cy - 8), min(S[1], cy + 4)
        if x0 >= x1 or z0 >= z1 or y0 >= y1:
            continue
        if not np.any(grid[x0:x1, y0:y1, z0:z1] == 5):
            continue
        # Avoid processing duplicates
        if any(np.linalg.norm(ctr - s) < 2.0 for s in seen):
            continue
        seen.append(ctr)
        # Water column centre directly beneath this connector
        wpos = np.argwhere(grid[x0:x1, y0:y1, z0:z1] == 5)
        wcx = x0 + float(wpos[:, 0].mean()) + 0.5
        wcz = z0 + float(wpos[:, 2].mean()) + 0.5
        wy_top = y0 + int(wpos[:, 1].max())
        # Stamp a clean round vertical steel spout pipe (radius ~2.3, hollow water core radius ~1.0) down to wy_top
        spout_y0 = max(0, wy_top - 1)
        spout_y1 = min(S[1] - 1, wy_top + 4)
        r_out = 2.35
        r_in = 1.05
        # Clear old blocky steel cube around the nozzle
        bx0, bx1 = max(0, int(math.floor(lo_w[0])) - org[0]), min(S[0], int(math.ceil(hi_w[0])) - org[0])
        by0, by1 = max(0, spout_y0), min(S[1], int(math.ceil(hi_w[1])) - org[1])
        bz0, bz1 = max(0, int(math.floor(lo_w[2])) - org[2]), min(S[2], int(math.ceil(hi_w[2])) - org[2])
        if bx0 < bx1 and by0 < by1 and bz0 < bz1:
            blk = grid[bx0:bx1, by0:by1, bz0:bz1]
            blk[(blk == 13) | (blk == 14)] = 0
        # Build cylindrical spout with copper flange ring near the lip
        for y in range(spout_y0, spout_y1 + 1):
            is_ring = (y == spout_y0 + 1) or (y == spout_y1)
            rr = r_out + (0.45 if is_ring else 0.0)
            for x in range(max(0, int(math.floor(wcx - rr - 1))), min(S[0], int(math.ceil(wcx + rr + 1)))):
                for z in range(max(0, int(math.floor(wcz - rr - 1))), min(S[2], int(math.ceil(wcz + rr + 1)))):
                    d = math.hypot((x + 0.5) - wcx, (z + 0.5) - wcz)
                    if d <= r_in:
                        grid[x, y, z] = 5 if y <= wy_top else 0
                    elif d <= rr:
                        grid[x, y, z] = 14 if is_ring else 13


def tidy_water(grid):
    """Stop Minecraft water from flooding chaotically sideways:
      - Vertical waterfall runs (>=4 blocks tall): keep water[level=0] ONLY at the top block of the run (wrapped
        with a steel rim on exposed sides so it cannot spread sideways), and set all falling blocks below to
        water[level=8] (strictly vertical fall).
      - Where any water block rests on a solid block (shelf or landing floor), add a 1-block solid rim on any
        exposed horizontal air neighbor so water is contained instead of spilling over roofs/steps.
      - Standing puddles (height < 4): trim edge water blocks exposed to horizontal air so pools stay enclosed.
    Returns (water_extra, stats); clears grid[x,y,z] to 0 where water_extra writes so NBT has zero duplicates."""
    S = np.array(grid.shape)
    is_w = (grid == 5)
    stats = dict(initial=int(is_w.sum()), waterfalls=0, falling=0, rims=0, trimmed=0, final=0)
    if stats['initial'] == 0:
        return {}, stats

    def inb(x, y, z):
        return 0 <= x < S[0] and 0 <= y < S[1] and 0 <= z < S[2]

    dirs4 = ((1, 0), (-1, 0), (0, 1), (0, -1))
    wf_src = set()
    wf_fall = set()

    # 1. Classify contiguous vertical water runs
    xs, zs = np.nonzero(is_w.any(axis=1))
    for x, z in zip(xs.tolist(), zs.tolist()):
        col = is_w[x, :, z]
        y = 0
        while y < S[1]:
            if not col[y]:
                y += 1
                continue
            y0 = y
            while y < S[1] and col[y]:
                y += 1
            y1 = y - 1
            run_len = y1 - y0 + 1
            if run_len >= 4:
                stats['waterfalls'] += 1
                wf_src.add((x, y1, z))
                for yy in range(y0, y1):
                    wf_fall.add((x, yy, z))
                stats['falling'] += run_len - 1
                # Enclose top source block horizontally so it can never spread sideways
                for dx, dz in dirs4:
                    nx, nz = x + dx, z + dz
                    if inb(nx, y1, nz) and grid[nx, y1, nz] == 0:
                        grid[nx, y1, nz] = 13
                        stats['rims'] += 1
                # Whenever a waterfall cell hits a solid shelf/floor, enclose exposed sides with a catch rim
                for yy in range(y0, y1):
                    if inb(x, yy - 1, z) and grid[x, yy - 1, z] > 0 and grid[x, yy - 1, z] != 5:
                        for dx, dz in dirs4:
                            nx, nz = x + dx, z + dz
                            if inb(nx, yy, nz) and grid[nx, yy, nz] == 0:
                                grid[nx, yy, nz] = 13
                                stats['rims'] += 1

    # 2. Trim shallow standing puddles that touch open air horizontally (iterate until no spill edge remains)
    wf_all = wf_src | wf_fall
    while True:
        to_trim = []
        for x, y, z in zip(*np.nonzero(grid == 5)):
            p = (int(x), int(y), int(z))
            if p in wf_all:
                continue
            for dx, dz in dirs4:
                nx, nz = p[0] + dx, p[2] + dz
                if inb(nx, p[1], nz) and grid[nx, p[1], nz] == 0:
                    to_trim.append(p)
                    break
        if not to_trim:
            break
        for p in to_trim:
            grid[p] = 0
            stats['trimmed'] += 1

    # 3. Emit explicit water states into water_extra and clear grid[p] to 0 to avoid duplicate NBT entries
    water_extra = {}
    for x, y, z in zip(*np.nonzero(grid == 5)):
        p = (int(x), int(y), int(z))
        grid[p] = 0
        if p in wf_fall:
            water_extra[p] = 'minecraft:water[level=8]'
        else:
            water_extra[p] = 'minecraft:water[level=0]'
    stats['final'] = len(water_extra)
    return water_extra, stats


# ---------------------------------------------------------------- decor (Minecraft's way, not SR2's meshes)
# a tree is a trunk and a leaf mass the size of SR2's tree; a lamp a hanging lantern; a chain a chain; a pot a pot.
# Stand-ins (the 待畫清單): the Fields cypress = rf_cypress leaves and log, the Labyrinth's blue trees and bushes cobalt
DECOR = [(re.compile(r'(?i)^FieldsTree'), 'cypress'), (re.compile(r'(?i)^labyTree01\w*_leaves'), 'crown'),
         (re.compile(r'(?i)^labyTree01[abc]$'), 'trunk'), (re.compile(r'(?i)^fieldsBush'), 'bush'),
         (re.compile(r'(?i)^labyLamp(Hanging|01)'), 'lantern'), (re.compile(r'(?i)Chain'), 'chain'),
         (re.compile(r'(?i)^mesh_labyPottery'), 'pot'), (re.compile(r'(?i)TallGrass|OvergrownGrass'), 'grass'),
         (re.compile(r'(?i)Flower'), 'flower'),
         (re.compile(r'(?i)^treeMango'), 'mint_mango'), (re.compile(r'(?i)^treePolaricherry'), 'polaricherry'),
         (re.compile(r'(?i)^treePogo'), 'pogofruit')]
FRUIT = {'mint_mango', 'polaricherry', 'pogofruit', 'prickle_pear', 'cuberry'}   # Tower B's fruit trees (user's 12-20 play: Pogofruit, Mint Mango, Polaricherry)
# block models placed by --model: part -> its block's offset from the base block, model frame (north: +x = clockwise right).
# Verified against LabyrinthMoonRingBlock.OFFSETS = {{0,0},{0,3},{-1,2},{1,2}} (the 70% ring, 2026-12-23).
# wall_gear_ring: reserved hook for Tower B's 4 wall copper gear rings (mcslime:labyrinth_wall_gear_ring, line C pending;
# update part offsets to match LabyrinthWallGearRingBlock.OFFSETS once merged into main).
MODELS = {
    'moon_ring': {0: (0, 0, 0), 1: (0, 3, 0), 2: (-1, 2, 0), 3: (1, 2, 0)},
    'wall_gear_ring': {0: (0, 0, 0)},
}
PILLAR_CELLS = {(0, 0): 'middle', (0, -1): 'north', (1, -1): 'north_east', (1, 0): 'east', (1, 1): 'south_east', (0, 1): 'south',
                (-1, 1): 'south_west', (-1, 0): 'west', (-1, -1): 'north_west'}
DECOR_GROUPS = {'Flora', 'Lights', 'Deco', 'Grass'}
LOG, CYPRESS, COBALT = 'mcslime:rf_cypress_log', 'mcslime:rf_cypress_leaves', 'mcslime:labyrinth_cobalt_leaves'


def decor_boxes(src, scene, cell):
    """[(kind, lo, hi)] in mod blocks: each SR2 plant / lamp / chain / pot of the cell, its mesh's box."""
    g, BIN = load(os.path.join(src, scene + '.glb'))
    out = []
    stack = [(r, SCENE_FRAME.get(scene, TB), False, None) for r in g['scenes'][0]['nodes']]
    while stack:
        i, P, incell, group = stack.pop()
        n = g['nodes'][i]
        nm = n.get('name', '')
        W = P @ local(n)
        if not incell and nm == cell:
            incell = True
        elif incell and group is None and nm in DECOR_GROUPS:
            group = nm
        for c in n.get('children', []):
            stack.append((c, W, incell, group))
        if not incell or 'mesh' not in n or re.search(r'(?i)LOD[1-9]', nm):
            continue
        base = re.sub(r'(\s*\(\d+\)|_\d+)$', '', nm)
        kind = next((k for p, k in DECOR if p.search(base)), None)
        if kind is None or (group is None and kind not in FRUIT):   # a fruit tree may sit outside the decor groups
            continue
        lo, hi = np.full(3, 1e9), np.full(3, -1e9)
        for p in g['meshes'][n['mesh']]['primitives']:
            a = g['accessors'][p['attributes']['POSITION']]
            c8 = np.array([[x, y, z] for x in (a['min'][0], a['max'][0]) for y in (a['min'][1], a['max'][1])
                           for z in (a['min'][2], a['max'][2])]) @ W[:3, :3].T + W[:3, 3]
            m = to_mod(c8)
            lo, hi = np.minimum(lo, m.min(0)), np.maximum(hi, m.max(0))
        out.append((kind, lo, hi))
    return out


def pool(grid, org, extra, x, y, z, r):
    """Still water on one level: the air reached from (x, y, z) within r. Left dry, and said so, if any of it has no floor
    or it reaches r (no rim there), as in game it would then run over the building."""
    cells, todo = set(), [(x, z)]
    solid = lambda *q: (lambda c: all(0 <= c[i] < grid.shape[i] for i in range(3)) and (grid[c] > 0 or c in extra))(
        tuple(int(q[i] - org[i]) for i in range(3)))
    while todo:
        q = todo.pop()
        if q in cells or solid(q[0], y, q[1]):
            continue
        if max(abs(q[0] - x), abs(q[1] - z)) > r or not solid(q[0], y - 1, q[1]):
            print(f'pool {x},{y},{z}: would run out at {q}, left dry')
            return
        cells.add(q)
        todo += [(q[0] + 1, q[1]), (q[0] - 1, q[1]), (q[0], q[1] + 1), (q[0], q[1] - 1)]
    for q in cells:
        extra[(int(q[0] - org[0]), int(y - org[1]), int(q[1] - org[2]))] = 'minecraft:water[level=0]'
    print(f'pool {x},{y},{z}: {len(cells)} water')


def cell_tris(src, scene, cell):
    """(node name, material, triangles in mod blocks, their corners' colours or None) of all the cell's meshes at LOD0."""
    g, BIN = load(os.path.join(src, scene + '.glb'))
    stack = [(r, SCENE_FRAME.get(scene, TB), False) for r in g['scenes'][0]['nodes']]
    while stack:
        i, P, incell = stack.pop()
        n = g['nodes'][i]
        nm = n.get('name', '')
        W = P @ local(n)
        incell = incell or nm == cell
        if incell and re.search(r'(?i)LOD0?[1-9]|Proxy|Collider', nm):
            continue
        stack += [(c, W, incell) for c in n.get('children', [])]
        if not incell or 'mesh' not in n:
            continue
        for p in g['meshes'][n['mesh']]['primitives']:
            a = p['attributes']
            if 'indices' not in p:
                continue
            I = accessor(g, BIN, p['indices']).reshape(-1).astype(np.int64).reshape(-1, 3)
            V = to_mod(accessor(g, BIN, a['POSITION']).astype(np.float64) @ W[:3, :3].T + W[:3, 3])
            C = accessor(g, BIN, a['COLOR_0']).astype(np.float64)[I] if 'COLOR_0' in a else None
            yield nm, g['materials'][p['material']].get('name', '') if 'material' in p else '', V[I], C


def pillar_cells(opts, org):
    """Every cell of the --pillar options' pillars: (grid cell, state, whether a wall there wins)."""
    # each layer's radius in 1/16 block, as LabyrinthRoundPillarBlock's; the ringed one's layers 11..14 are its stone ring
    radii = {'tapered': (34, 32, 27, 24, 22, 20, 18, 17, 16, 15, 18, 31, 34),
             'ringed': (36, 22, 18, 18, 18, 18, 18, 18, 18, 18, 21, 26, 26, 26, 26, 21, 21, 24, 26, 34, 37)}
    for a in opts:
        if a.startswith('--pillar='):
            kind, xyz = a[9:].split('@')
            x, y, z, turn = (list(map(int, xyz.split(','))) + [0])[:4]
            for l, r in enumerate(radii[kind]):
                for (dx, dz), cell in PILLAR_CELLS.items():
                    thin = dx and dz or (dx or dz) and r <= 24 and not (kind == 'ringed' and 10 <= l <= 16)
                    yield ((x + dx - int(org[0]), y + l - int(org[1]), z + dz - int(org[2])),
                           f'mcslime:labyrinth_pillar_{kind}[cell={cell},layer={l}' + (f',turn={turn}]' if kind == 'ringed' else ']'), bool(thin))


def one_piece(grid):
    """Only the largest 6-connected body stays: a loose rock or a pipe's far end does not hang in the air."""
    left, best = {tuple(c) for c in np.argwhere(grid > 0).tolist()}, set()
    while len(left) > len(best):
        seed = left.pop()
        body, todo = {seed}, [seed]
        while todo:
            x, y, z = todo.pop()
            for q in ((x + 1, y, z), (x - 1, y, z), (x, y + 1, z), (x, y - 1, z), (x, y, z + 1), (x, y, z - 1)):
                if q in left:
                    left.discard(q)
                    body.add(q)
                    todo.append(q)
        best = max(best, body, key=len)
    n = int((grid > 0).sum()) - len(best)
    on = np.zeros(grid.shape, bool)
    on[tuple(np.array(list(best)).T)] = True
    grid[~on] = 0
    print(f'one piece: {n} loose blocks taken out')


def paint_paths(src, scene, cell, grid, org):
    """SR2 paints the stone paths over its grass floors in the vertices' red (0 stone, 255 grass): those tops to paving."""
    S, tot, cnt = np.array(grid.shape), np.zeros(grid.shape), np.zeros(grid.shape)
    k = 12
    u, v = np.meshgrid(np.arange(k + 1), np.arange(k + 1))
    m = u + v <= k
    w = np.stack([k - u[m] - v[m], u[m], v[m]], 1) / k
    for nm, mat, Tr, C in cell_tris(src, scene, cell):
        if C is None or not re.search('(?i)grass', mat):
            continue
        N = np.cross(Tr[:, 1] - Tr[:, 0], Tr[:, 2] - Tr[:, 0])
        up = np.abs(N[:, 1]) > 0.8 * (np.linalg.norm(N, axis=1) + 1e-12)
        q = np.floor(np.einsum('pw,twc->tpc', w, Tr[up]).reshape(-1, 3) - [0, 0.5, 0]).astype(int) - org
        r = np.einsum('pw,tw->tp', w, C[up][:, :, 0]).reshape(-1)
        ok = np.all((q >= 0) & (q < S), 1)
        np.add.at(tot, tuple(q[ok].T), r[ok])
        np.add.at(cnt, tuple(q[ok].T), 1)
    n = 0
    for x, y, z in zip(*np.nonzero((cnt > 0) & (tot < 150 * cnt))):
        for yy in (y, y + 1, y - 1):
            if 0 <= yy < S[1] and grid[x, yy, z] == 8 and (yy + 1 == S[1] or not grid[x, yy + 1, z]):
                grid[x, yy, z] = 7
                n += 1
                break
    print(f'paths: {n} grass tops to paving')


def trim_lines(src, scene, cell, grid, org, cls, rx):
    """SR2's light worn edge lines (its EdgeDecal strips, on the nodes rx names) in class cls's block. The strips are
    wider than the line drawn on them, so only the stone with air beside it in the part's top or bottom row, or at an open rim."""
    S, cells, ends = np.array(grid.shape), set(), set()   # ends: on its part's own top or bottom row
    for nm, mat, Tr, _ in cell_tris(src, scene, cell):
        if 'EdgeDecal' in mat and 'normalsOnly' not in mat and rx.search(nm):
            N = np.cross(Tr[:, 1] - Tr[:, 0], Tr[:, 2] - Tr[:, 0])
            N /= np.linalg.norm(N, axis=1)[:, None] + 1e-12
            for t, nn in zip(Tr, N):
                q = np.unique(np.floor(_points(t[None], 0.3) - nn * 0.3).astype(int) - org, axis=0)
                cells |= {tuple(c) for c in q.tolist()}
                lo, hi = (np.floor(v) - org[1] for v in (Tr[..., 1].min() + 0.1, Tr[..., 1].max() - 0.1))
                ends |= {tuple(c) for c in q[(q[:, 1] == lo) | (q[:, 1] == hi)].tolist()}
    air = np.pad(grid, 1) == 0
    at = lambda x, y, z: air[x + 1, y + 1, z + 1]
    rim = [c for c in cells if all(0 <= c[i] < S[i] for i in range(3)) and grid[c] in (2, 16, 17, 18)
           and (c in ends or at(c[0], c[1] + 1, c[2]) or at(c[0], c[1] - 1, c[2]))
           and any(at(c[0] + dx, c[1], c[2] + dz) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))]
    for c in rim:
        grid[c] = cls
    print(f'trim: {len(rim)} blocks')


def ivy_blocks(src, scene, cell, grid, org, extra, state, rx, dense=9):
    """{(x, y, z): state}: the air cells the ivy's leaves fill well (its thin stems are left out) that reach a wall."""
    S, hits = np.array(grid.shape), collections.Counter()
    for nm, mat, Tr, _ in cell_tris(src, scene, cell):
        if rx.search(mat):
            q = np.floor(_points(Tr, 0.35)).astype(int) - org
            for c in q[np.all((q >= 0) & (q < S), 1)].tolist():
                hits[tuple(c)] += 1
    want = {c for c, n in hits.items() if n >= dense and not grid[c] and c not in extra}
    near = lambda c: [(c[0] + i, c[1] + j, c[2] + k) for i, j, k in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))]
    todo = [c for c in want if any(all(0 <= v < m for v, m in zip(d, S)) and grid[d] for d in near(c))]
    out = set(todo)
    while todo:   # on from the wall, leaf to leaf, so none floats
        for d in near(todo.pop()):
            if d in want and d not in out:
                out.add(d)
                todo.append(d)
    print(f'ivy: {len(out)} {state}, {len(want) - len(out)} cells away from any wall')
    return {c: state for c in sorted(out)}


def vine_blocks(src, scene, cell, grid, org, extra, skip=()):
    """{(x, y, z): vine state}: the air SR2's vine meshes pass through, on the wall beside it; a strand hanging free goes
    on under the vine over it. What has neither (SR2's ropes across a gap) is left out: a vine would drop there."""
    S, cells = np.array(grid.shape), set()
    for nm, mat, Tr, _ in cell_tris(src, scene, cell):
        if re.search(r'(?i)vine', nm) and not any(r.search(mat) for r in skip):
            q = np.unique(np.floor(_points(Tr, 0.35)).astype(int) - org, axis=0)
            cells |= {tuple(c) for c in q[np.all((q >= 0) & (q < S), 1)].tolist()}
    out, free = {}, 0
    sides = {'east': (1, 0), 'north': (0, -1), 'south': (0, 1), 'west': (-1, 0)}
    for c in sorted(cells, key=lambda c: -c[1]):
        if grid[c] or c in extra:
            continue
        on = [f for f, (dx, dz) in sides.items()
              if 0 <= c[0] + dx < S[0] and 0 <= c[2] + dz < S[2] and grid[c[0] + dx, c[1], c[2] + dz]]
        over = out.get((c[0], c[1] + 1, c[2]), [])
        on = on or over
        if on:
            out[c] = on
        else:
            free += 1
    print(f'vines: {len(out)} blocks, {free} cells with nothing to hang on')
    return {c: 'minecraft:vine[' + ','.join(f'{f}=true' for f in on) + ']' for c, on in out.items()}


def decor_blocks(boxes, grid, org):
    """{(x, y, z) in the grid: block state}: only into air, a plant only on a solid block."""
    put = {}
    S = np.array(grid.shape)

    def air(q):
        return np.all(q >= 0) and np.all(q < S) and grid[tuple(q)] == 0 and tuple(q) not in put

    def mass(lo, hi, state):   # an ellipsoid filling the box
        c, r = (lo + hi) / 2, np.maximum((hi - lo) / 2, 0.6)
        for x in range(int(np.floor(lo[0])), int(np.ceil(hi[0])) + 1):
            for y in range(int(np.floor(lo[1])), int(np.ceil(hi[1])) + 1):
                for z in range(int(np.floor(lo[2])), int(np.ceil(hi[2])) + 1):
                    if (((np.array([x, y, z]) + 0.5 - c) / r) ** 2).sum() <= 1:
                        q = np.array([x, y, z]) - org
                        if air(q):
                            put[tuple(q)] = state

    def column(x, z, y0, y1, state):
        for y in range(int(np.floor(y0)), int(np.ceil(y1))):
            q = np.array([int(np.floor(x)), y, int(np.floor(z))]) - org
            if air(q):
                put[tuple(q)] = state

    for kind, lo, hi in boxes:
        cx, cz, h = (lo[0] + hi[0]) / 2, (lo[2] + hi[2]) / 2, hi[1] - lo[1]
        if kind == 'cypress':   # a trunk under a tall narrow leaf mass
            column(cx, cz, lo[1], lo[1] + 0.35 * h, LOG)
            mass(np.array([lo[0], lo[1] + 0.15 * h, lo[2]]), hi, CYPRESS)
        elif kind in FRUIT:   # the mod's own fruit tree in a round bronze pot (the user's 12-20 play), SR2's size
            b = int(np.floor(lo[1]))
            while b < lo[1] + 3 and not air(np.array([int(np.floor(cx)), b, int(np.floor(cz))]) - org):
                b += 1   # the pot stands on the floor
            for dx in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    q = np.array([int(np.floor(cx)) + dx, b, int(np.floor(cz)) + dz]) - org
                    if air(q):
                        put[tuple(q)] = 'mcslime:dream_soil' if dx == dz == 0 else 'minecraft:waxed_exposed_cut_copper_slab[type=bottom]'
            # a trunk of 2+ blocks out of the pot (a tree whose box starts on the floor had none: the pot took its
            # first block and the trunk's top was under the pot's), the crown over it
            column(cx, cz, b + 1, max(b + 3, lo[1] + 0.45 * h), f'mcslime:{kind}_log')
            mass(np.array([lo[0], max(lo[1] + 0.3 * h, b + 2), lo[2]]), np.maximum(hi, [hi[0], b + 5, hi[2]]), f'mcslime:{kind}_leaves')
        elif kind == 'trunk':
            column(cx, cz, lo[1], hi[1], LOG)
        elif kind in ('crown', 'bush'):
            mass(lo, hi, COBALT)
        elif kind == 'lantern':
            q = np.array([int(np.floor(cx)), int(np.floor(lo[1] + h / 2)), int(np.floor(cz))]) - org
            if air(q):
                put[tuple(q)] = 'minecraft:lantern[hanging=true]'
        elif kind == 'chain' and max(hi[0] - lo[0], hi[2] - lo[2]) < 3:
            column(cx, cz, lo[1], hi[1], 'minecraft:iron_chain[axis=y]')
        elif kind in ('pot', 'grass', 'flower'):
            q = np.array([int(np.floor(cx)), int(np.floor(lo[1] + 0.3)), int(np.floor(cz))]) - org
            under = q - [0, 1, 0]
            if air(q) and np.all(under >= 0) and grid[tuple(under)] > 0:
                put[tuple(q)] = {'pot': 'minecraft:decorated_pot', 'grass': 'minecraft:short_grass',
                                 'flower': 'minecraft:cornflower'}[kind]
    return put


# ---------------------------------------------------------------- structure file
# the Sky's blocks for each class (LabyrinthLayout.sr2Area's sky palette, LabyrinthChunkGenerator's blocks): walls
# cream smooth stone / coursing / ashlar, SR2's gold gilded brick, its bronze trim the copper band, glass light blue;
# a level top (air over it) is paving, a grass top moss
SKY_BLOCK = {1: 'minecraft:andesite', 2: 'mcslime:labyrinth_sky_smooth', 3: 'mcslime:labyrinth_pale_brick', 4: 'mcslime:labyrinth_brass_block',
             5: 'minecraft:water', 7: 'mcslime:labyrinth_sky_paving', 8: 'mcslime:labyrinth_sky_smooth',
             12: 'mcslime:gilded_labyrinth_brick', 13: 'mcslime:labyrinth_steel', 14: 'mcslime:labyrinth_sky_copper_band',
             15: 'minecraft:light_blue_stained_glass', 16: 'mcslime:labyrinth_sky_coursing',
             17: 'mcslime:labyrinth_sky_ashlar', 18: 'mcslime:labyrinth_sky_smooth', 19: 'mcslime:dream_soil',
             21: 'mcslime:labyrinth_teal_moss', 22: 'mcslime:labyrinth_cream_brick'}   # 22: --trim's lines
TOP_BLOCK = {2: 'mcslime:labyrinth_sky_paving', 7: 'mcslime:labyrinth_sky_paving', 8: 'mcslime:labyrinth_teal_moss',   # SR2's blue-green grass tops (the footage)
             16: 'mcslime:labyrinth_sky_paving', 17: 'mcslime:labyrinth_sky_paving', 18: 'mcslime:labyrinth_sky_paving'}
# 1.21.x's format (block 'Name', 'Properties'), which the game upgrades on load like the Gordo shrines'; written
# as 26.3 (5023) the palette's states were not read back
DATA_VERSION = 4325


def write_structure(grid, path, extra=None, plain=False):
    """plain: the stone's level tops stay its own block, not paving (ledges and rims; the floors have their own class)."""
    import gzip
    import joint_mend                                                      # and where it meets its neighbours
    import trim_mend                                                       # bars mended since: see there
    extra = trim_mend.again(os.path.basename(path)[:-4], extra)
    solid = grid > 0
    up_open = np.ones_like(solid)
    up_open[:, :-1, :] = ~solid[:, 1:, :]
    palette, blocks = [], []
    index = {}
    for x, y, z in zip(*np.nonzero(solid)):
        c = int(grid[x, y, z])
        name = TOP_BLOCK.get(c) if up_open[x, y, z] and not (plain and c in (2, 16, 17, 18)) else None
        name = name or SKY_BLOCK.get(c, 'mcslime:labyrinth_sky_smooth')
        if name not in index:
            index[name] = len(palette)
            palette.append(name)
        blocks.append((int(x), int(y), int(z), index[name], ''))
    for (x, y, z), name in (extra or {}).items():
        name, _, data = name.partition('{')   # <state>{id:<block entity>,Key:1.5}: a block entity's id and numbers
        if name not in index:
            index[name] = len(palette)
            palette.append(name)
        blocks.append((int(x), int(y), int(z), index[name], data.rstrip('}')))
    blocks = joint_mend.again(os.path.basename(path)[:-4], palette, blocks)

    def s(t):
        b = t.encode('utf-8')
        return struct.pack('>H', len(b)) + b

    def named(tag, name):
        return bytes([tag]) + s(name)

    def int_list(vals):
        return bytes([3]) + struct.pack('>i', len(vals)) + b''.join(struct.pack('>i', v) for v in vals)

    out = bytearray(named(10, ''))
    out += named(3, 'DataVersion') + struct.pack('>i', DATA_VERSION)
    out += named(9, 'size') + int_list(list(grid.shape))
    out += named(9, 'palette') + bytes([10]) + struct.pack('>i', len(palette))
    for p in palette:
        bid, _, props = p.partition('[')
        out += named(8, 'Name') + s(bid)
        if props:
            out += named(10, 'Properties')
            for kv in props.rstrip(']').split(','):
                k, v = kv.split('=')
                out += named(8, k) + s(v)
            out += b'\x00'
        out += b'\x00'
    out += named(9, 'blocks') + bytes([10]) + struct.pack('>i', len(blocks))
    for x, y, z, st, data in blocks:
        out += named(9, 'pos') + int_list([x, y, z]) + named(3, 'state') + struct.pack('>i', st)
        if data:
            out += named(10, 'nbt')
            for kv in data.split(','):
                k, v = kv.split(':', 1)
                out += named(8, k) + s(v) if k in ('id', 'RequiredSpecies') else named(1, k) + struct.pack('>b', int(v)) if k == 'Gold' else named(5, k) + struct.pack('>f', float(v))
            out += b'\x00'
        out += b'\x00'
    out += named(9, 'entities') + bytes([10]) + struct.pack('>i', 0)
    out += b'\x00'
    os.makedirs(os.path.dirname(os.path.abspath(path)), exist_ok=True)
    with gzip.GzipFile(path, 'wb', mtime=0) as f:      # no time stamp: the same building gives the same file
        f.write(bytes(out))


if __name__ == '__main__':
    main()
