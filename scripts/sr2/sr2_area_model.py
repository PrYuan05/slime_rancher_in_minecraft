"""SR2 Grey Labyrinth area -> voxel model for the mod (2026-12-21, user: 「把 grey labyrinth 完整的復刻」).

Every static mesh of an area's SR2 scene files (sr2_resource/Assets/SceneHierarchyObject/zoneLab*.glb) is put into
the mod's world with one transform per area: 0.4 across and 0.55 up (Dream Land's scale), SR2's north on the mod's
north, and shifted so the SR2 point the area's config names lands on the mod point it names.

Solid fill: every column centre is cast down through each mesh instance; from each upward face the column is filled
down to the next face under it (a downward face, or another upward one), and from the lowest upward face down to the
instance's bottom (rocks are open underneath). Every face's surface is marked too, so thin walls stay. Each voxel keeps
the class of the mesh that made it (rock, brick, trim, pipe, water, lava), which the layout turns into its zone palette.

The walkable faces of each cell's Main Nav are the floors: each gets a solid block under it and 2 blocks of headroom
over it (SR2's lowest tunnels are 1.1 blocks high at 0.55; the player needs 2), then walks (step up 1, drop up to 3,
like LabyrinthLayoutTest.walk) say how much of the Main Nav floor hangs together.

Output: <out>/<area>_model.bin.gz (big-endian, gzip):
  int 'SRA1'; int columns; per column: short x, short z, byte spans, spans of (short y0, short y1, byte class);
  int points; per point: UTF name, short x, short y, short z, byte facing (0 N, 1 E, 2 S, 3 W; -1 none).
and <out>/<area>_plan.png, <out>/<area>_report.json, <out>/<area>_grid.npz.
Run: python -I sr2_area_model.py <SceneHierarchyObject dir> <area> <out dir> [mechanisms json]
"""
import sys, os, re, json, math, gzip, struct, collections
import numpy as np

SRC, AREA, OUT = sys.argv[1:4]
MECH_JSON = sys.argv[4] if len(sys.argv) > 4 else None
H, V = 0.40, 0.55

# classes (LabyrinthLayout's SR2 area model maps them to the zone's palette)
AIR, ROCK, BRICK, TRIM, PIPE, WATER, LAVA, FLOOR = 0, 1, 2, 3, 4, 5, 6, 7
CLASS_NAMES = ['air', 'rock', 'brick', 'trim', 'pipe', 'water', 'lava', 'floor']
PRIORITY = {ROCK: 1, TRIM: 2, BRICK: 3, PIPE: 4, WATER: 5, LAVA: 5, FLOOR: 6}   # a trim shows only where it stands out


def Ry(deg):
    a = math.radians(deg)
    M = np.eye(4)
    M[0, 0], M[0, 2], M[2, 0], M[2, 2] = math.cos(a), math.sin(a), -math.sin(a), math.cos(a)
    return M


def T(x, y, z):
    M = np.eye(4)
    M[:3, 3] = (x, y, z)
    return M


# where each zone file sits in SR2's world (zoneLabyrinthAudio.glb); the game frame is (-X, Y, Z) of it
TA = T(-444.86, 0, -1425.22) @ Ry(90)
TB = T(-616, 0, 128)
TS = T(-1292.1, 0, -449.7)

# per area: scene files, the SR2 game point (x, y, z) that lands on the mod point, the box kept (mod frame:
# x0 x1 z0 z1 y0 y1), and the area's name in the mechanism table
AREAS = {
    'sky': dict(scenes=[('zoneLabyrinthHub', TA), ('zoneLabyrinthHub_B', TB), ('zoneLabyrinthHub_C', TB), ('zoneLabyrinthHub_Vista', TB)],
                sr2=(1378, 73, -1059), mod=(0, 81, 20), box=(-120, 140, -110, 140, 34, 200), mech='Impossible Sky (Hub)'),
    'water': dict(scenes=[('zoneLabStrandEntrance', TS), ('zoneLabStrandEntranceMain_B', TB)],
                  sr2=(1192, 74, -1403), mod=(-140, 80, 270), box=(-300, 20, 140, 400, 34, 200), mech='Waterworks'),
    'lava': dict(scenes=[('zoneLabValleyEntrance', TA), ('zoneLabValleyEntrance_B', TB)],
                 sr2=(1800, 64, -1100), mod=(300, 61, 45), box=(160, 440, -90, 180, 34, 200), mech='Lava Depths'),
    'dream': dict(scenes=[('zoneLabyrinthDreamland', TA), ('zoneLabyrinthDreamland_B', TB), ('zoneLabyrinthDreamland_C', TB)],
                  sr2=(1272, 127, -922), mod=(-165, 92, 20), box=(-480, -130, -340, 140, 34, 250), mech='Dream Land'),
    'terrarium': dict(scenes=[('zoneLabyrinthTerrarium_Entry', TA), ('zoneLabyrinthTerrarium_FoyerGazebo', TA), ('zoneLabyrinthTerrarium_JungleGlacier', TA)],
                      sr2=(1595, 73, -856), mod=(160, 86, -200), box=(140, 400, -460, -100, 34, 220), mech='Terrarium'),
    'core': dict(scenes=[('zoneLabyrinthCorePath', TA), ('zoneLabyrinthCoreBase', TA)],
                 sr2=(2246, 97, -121), mod=(10, 60, -215), box=(-80, 100, -310, -120, 34, 200), mech='Prismacore'),
}
CFG = AREAS[AREA]
for k, v in [('sr2', os.environ.get('SR2_ANCHOR')), ('mod', os.environ.get('MOD_ANCHOR')), ('box', os.environ.get('MOD_BOX'))]:
    if v:
        CFG[k] = tuple(int(float(t)) for t in v.split(','))
SX, SY, SZ = CFG['sr2']
AX, AY, AZ = CFG['mod']
BX0, BX1, BZ0, BZ1, BY0, BY1 = CFG['box']
NX, NZ, NY = BX1 - BX0 + 1, BZ1 - BZ0 + 1, BY1 - BY0 + 1
# SR2_PROBE=x0,x1,y0,y1,z0,z1 (mod blocks): list every instance whose mesh reaches into that box (which SR2 mesh is that?)
PROBE = tuple(float(t) for t in os.environ['SR2_PROBE'].split(',')) if os.environ.get('SR2_PROBE') else None
probe_hits = []


def to_mod(P):
    """glTF world (X, Y, Z) -> mod blocks: game (-X, Y, Z), 0.4 / 0.55, game north (+z) on the mod's north (-z)."""
    gx, gy, gz = -P[:, 0], P[:, 1], P[:, 2]
    return np.stack([AX + H * (gx - SX), AY + V * (gy - SY), AZ - H * (gz - SZ)], 1)


def game_to_mod(x, y, z):
    return AX + H * (x - SX), AY + V * (y - SY), AZ - H * (z - SZ)


# ---------------------------------------------------------------- mesh classes
# LOD01 stays: many instances (labyBuildingCylinder_Base, labyBlock_Arch_A_01...) have no LOD0 mesh, only LOD01/02
SKIP = re.compile(r'(?i)_?LOD0?[2-9]|Collider|Collision|Proxy|FX|Decal|Particle|Audio|Trigger|Occlusion|Debug|Gadget|Fog'
                  r'|Shadow Caster|Light(?!house)|Glow|Sky ?Box|God ?Ray|Beam|Portal|Card|Hologram|Projector|Water ?Gate'
                  r'|veg|tree|bush|plant(?!er)|vine|grass|flower|leaf|leaves|fern|moss|ivy|mushroom|shroom|coral|kelp|weed|reed'
                  r'|petal|bloom|hive|ResourceNode|^node|Spawner|gordo|slime|plort|switch|statue|bell|collector|stabiliz'
                  r'|harmon|pedestal|emitter|receiver|geyser|windmill|crate|barrel|sign\d|lamp|lantern|torch|chain|rope|banner'
                  r'|flag|cart|bench|table|chair|locker|battery|cannister|wiring|wire|gauge|valve|teleterminal|shower|exchange'
                  r'|prismacore|core ?shell|core ?shield|tarr|sludge|meteor|label|text|arrow|marker|icon'
                  r'|labyrinthDoor_(?!frame)|labyDoor(?!.*frame)|BigDoors|DoorBlocker|LabHubDoor|HubMainPathDoors|caveDoor'
                  r'|Floor ?Door|PruneDoor|entranceGate|entranceDoor|goldRingDoor|Blocker|Railing to block')
TRIM_RE = re.compile(r'(?i)trim')
PIPE_RE = re.compile(r'(?i)pipe')
ROCK_RE = re.compile(r'(?i)rock|cliff|cave|stal[ag]?|crag|mtn|hill|boulder|mountain|areaFields|terrain|ground|dirt|sand'
                     r'|iceberg|glacier|ice(?!.*brick)|snow|shore|island')
WATER_RE = re.compile(r'(?i)water|ocean(?!.*rock)|\bsea\b|river|lake|waterfall')
LAVA_RE = re.compile(r'(?i)lava|magma(?!.*rock)')
BRICK_RE = re.compile(r'(?i)laby|ruin|design|arch|wall|block|building|pillar|column|stair|step|platform|planter|bridge'
                      r'|floor|tile|cube|ceiling|tower|dome|frame|railing|balust|base|plane|gazebo|museum|temple|shrine'
                      r'|ring|donut|plinth|ledge|slab|support|bracket|cap|corner|half|quarter|hollow')


def classify(name):
    if SKIP.search(name):
        return None
    if TRIM_RE.search(name):
        return TRIM
    if PIPE_RE.search(name):
        return PIPE
    if LAVA_RE.search(name):
        return LAVA
    if ROCK_RE.search(name):
        return ROCK
    if WATER_RE.search(name):
        return WATER
    if BRICK_RE.search(name):
        return BRICK
    return -1          # unknown: reported, not built


# ---------------------------------------------------------------- glTF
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


# ---------------------------------------------------------------- voxelize
grid = np.zeros((NX, NY, NZ), np.uint8)          # class per voxel
prio = np.zeros((NX, NY, NZ), np.uint8)
nav = np.zeros((NX, NY, NZ), bool)               # Main Nav floor voxels (the block stood on)
unknown = collections.Counter()
built = collections.Counter()
names = collections.defaultdict(collections.Counter)


def put(ix, iy, iz, c):
    ok = (ix >= 0) & (ix < NX) & (iy >= 0) & (iy < NY) & (iz >= 0) & (iz < NZ)
    ix, iy, iz = ix[ok], iy[ok], iz[ok]
    p = PRIORITY[c]
    m = prio[ix, iy, iz] <= p
    grid[ix[m], iy[m], iz[m]] = c
    prio[ix[m], iy[m], iz[m]] = p


def surface_points(Tr, step=0.7, inset=0.0):
    """Points over each triangle at most `step` apart (Tr: n x 3 x 3), moved `inset` blocks against the face's normal
    (half a block in: the voxel under a face is the one whose centre is inside, so tops don't rise a block)."""
    nr = np.cross(Tr[:, 1] - Tr[:, 0], Tr[:, 2] - Tr[:, 0])
    nr = nr / (np.linalg.norm(nr, axis=1, keepdims=True) + 1e-12) * inset
    e = np.max(np.linalg.norm(Tr - np.roll(Tr, 1, axis=1), axis=2), axis=1)
    ks = np.clip(np.ceil(e / step), 1, 60).astype(int)
    out = [Tr.mean(1) - nr]
    for k in np.unique(ks):
        sel = ks == k
        S = Tr[sel]
        u, v = np.meshgrid(np.arange(k + 1), np.arange(k + 1))
        m = u + v <= k
        a = (u[m] / k)[None, :, None]
        c = (v[m] / k)[None, :, None]
        out.append((S[:, 0:1] * (1 - a - c) + S[:, 1:2] * a + S[:, 2:3] * c - nr[sel][:, None, :]).reshape(-1, 3))
    return np.concatenate(out)


def column_hits(Tr):
    """Vertical rays through column centres: rows (x, z, y, up) for every triangle a centre falls in."""
    nrm = np.cross(Tr[:, 1] - Tr[:, 0], Tr[:, 2] - Tr[:, 0])
    keep = np.abs(nrm[:, 1]) > 1e-9
    Tr, ny = Tr[keep], nrm[keep, 1]
    if not len(Tr):
        return None
    x0 = np.floor(Tr[:, :, 0].min(1) - 0.5).astype(int)
    x1 = np.floor(Tr[:, :, 0].max(1) - 0.5).astype(int) + 1
    z0 = np.floor(Tr[:, :, 2].min(1) - 0.5).astype(int)
    z1 = np.floor(Tr[:, :, 2].max(1) - 0.5).astype(int) + 1
    w, d = x1 - x0 + 1, z1 - z0 + 1
    res = []
    for (ww, dd) in set(zip(w.tolist(), d.tolist())):
        sel = (w == ww) & (d == dd)
        S, X0, Z0, NYs = Tr[sel], x0[sel], z0[sel], ny[sel]
        u, v = np.meshgrid(np.arange(ww), np.arange(dd), indexing='ij')
        cx = X0[:, None] + u.reshape(-1)[None, :] + 0.5          # (n, cand)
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
            res.append(np.stack([np.floor(cx[ti, ci]), np.floor(cz[ti, ci]), y[ti, ci], (NYs[ti] > 0).astype(np.float64)], 1))
    return np.concatenate(res) if res else None


def fill_instance(Tr, c):
    """Solid fill of one instance (Tr in mod blocks) plus its surface."""
    P = np.floor(surface_points(Tr, 0.7, 0.5)).astype(np.int64)
    put(P[:, 0] - BX0, P[:, 1] - BY0, P[:, 2] - BZ0, c)
    hits = column_hits(Tr)
    if hits is None:
        return
    ymin = Tr[:, :, 1].min()
    order = np.lexsort((-hits[:, 2], hits[:, 1], hits[:, 0]))      # by column, y descending
    h = hits[order]
    same_next = np.r_[(h[1:, 0] == h[:-1, 0]) & (h[1:, 1] == h[:-1, 1]), False]
    ups = np.nonzero(h[:, 3] > 0)[0]
    if not len(ups):
        return
    top = h[ups, 2]
    bottom = np.where(same_next[ups], h[np.minimum(ups + 1, len(h) - 1), 2], ymin)
    xs, zs = h[ups, 0].astype(np.int64), h[ups, 1].astype(np.int64)
    y0 = np.ceil(bottom - 0.5).astype(np.int64)        # voxels whose centre lies between the two faces
    y1 = np.floor(top - 0.5).astype(np.int64)
    n = np.minimum(np.maximum(y1 - y0 + 1, 0), NY)
    if not n.sum():
        return
    rep = np.repeat(np.arange(len(n)), n)
    off = np.arange(n.sum()) - np.repeat(np.cumsum(n) - n, n)
    put(xs[rep] - BX0, y0[rep] + off - BY0, zs[rep] - BZ0, c)


cells = collections.Counter()
for fn, Z in CFG['scenes']:
    g, BIN = load(os.path.join(SRC, fn + '.glb'))
    stack = [(r, Z, None, False, '') for r in g['scenes'][0]['nodes']]
    while stack:
        i, P, cell, under_nav, parent = stack.pop()
        n = g['nodes'][i]
        nm = n.get('name', '')
        W = P @ local(n)
        if cell is None and nm.startswith('cell'):
            cell = nm
        is_nav = under_nav or nm == 'Main Nav'
        if 'mesh' in n and cell is not None:
            key = re.sub(r'\s*\(\d+\)$', '', nm).strip()
            if re.fullmatch(r'(?i)LOD\d*|mesh|geo|default', key):   # a bare "LOD01" mesh: its parent names it
                key = parent
                if SKIP.search(key):
                    continue
            if is_nav:
                if not re.search(r'(?i)tree|bush|plant|vine|grass|flower|leaf', nm):
                    for p in g['meshes'][n['mesh']]['primitives']:
                        if 'indices' not in p or p.get('mode', 4) != 4:
                            continue
                        Vw = accessor(g, BIN, p['attributes']['POSITION']).astype(np.float64) @ W[:3, :3].T + W[:3, 3]
                        I = accessor(g, BIN, p['indices']).reshape(-1).astype(np.int64).reshape(-1, 3)
                        Tr = to_mod(Vw)[I]
                        nr = np.cross(Tr[:, 1] - Tr[:, 0], Tr[:, 2] - Tr[:, 0])
                        ln = np.linalg.norm(nr, axis=1) + 1e-12
                        Tr = Tr[nr[:, 1] / ln > 0.7]
                        if len(Tr):
                            Q = np.floor(surface_points(Tr, 0.5) - [0, 0.5, 0]).astype(np.int64)   # the block whose top is the face
                            ix, iy, iz = Q[:, 0] - BX0, Q[:, 1] - BY0, Q[:, 2] - BZ0
                            ok = (ix >= 0) & (ix < NX) & (iy >= 0) & (iy < NY) & (iz >= 0) & (iz < NZ)
                            nav[ix[ok], iy[ok], iz[ok]] = True
                            cells[cell] += int(ok.sum())
            elif not SKIP.search(nm):
                c = classify(key)
                if c == -1:
                    unknown[key] += 1
                elif c is not None:
                    for p in g['meshes'][n['mesh']]['primitives']:
                        if 'indices' not in p or p.get('mode', 4) != 4:
                            continue
                        Vw = accessor(g, BIN, p['attributes']['POSITION']).astype(np.float64) @ W[:3, :3].T + W[:3, 3]
                        Vm = to_mod(Vw)
                        if (Vm[:, 0].max() < BX0 or Vm[:, 0].min() > BX1 or Vm[:, 2].max() < BZ0 or Vm[:, 2].min() > BZ1
                                or Vm[:, 1].max() < BY0 or Vm[:, 1].min() > BY1):
                            continue
                        I = accessor(g, BIN, p['indices']).reshape(-1).astype(np.int64).reshape(-1, 3)
                        fill_instance(Vm[I], c)
                        if PROBE and not (Vm[:, 0].max() < PROBE[0] or Vm[:, 0].min() > PROBE[1] or Vm[:, 1].max() < PROBE[2]
                                          or Vm[:, 1].min() > PROBE[3] or Vm[:, 2].max() < PROBE[4] or Vm[:, 2].min() > PROBE[5]):
                            probe_hits.append((key, nm, cell, CLASS_NAMES[c], [round(float(v), 1) for v in (*Vm.min(0), *Vm.max(0))]))
                        built[CLASS_NAMES[c]] += 1
                        names[c][key] += 1
        if SKIP.search(nm) and not is_nav and not nm.startswith('cell'):   # a cell is never skipped (cellHubSwitchRoom...)
            continue
        for ch in n.get('children', []):
            stack.append((ch, W, cell, is_nav, re.sub(r'\s*\(\d+\)$', '', nm).strip()))

# ---------------------------------------------------------------- floors and headroom
# a nav voxel is the block stood on: keep the highest of each vertical run of nav voxels (a slope rasterizes as a run)
navtop = nav & ~np.concatenate([nav[:, 1:, :], np.zeros((NX, 1, NZ), bool)], axis=1)
ix, iy, iz = np.nonzero(navtop)
for dy in (1, 2):
    ok = iy + dy < NY
    grid[ix[ok], iy[ok] + dy, iz[ok]] = AIR
empty = grid[ix, iy, iz] == AIR
grid[ix[empty], iy[empty], iz[empty]] = FLOOR

# ---------------------------------------------------------------- loose bits
# a piece under MIN_PIECE blocks touching nothing bigger (a sliver of trim, a chip of rock) would hang loose in the air
MIN_PIECE = int(os.environ.get('SR2_MIN_PIECE', '64'))
from scipy import ndimage
lab, nlab = ndimage.label(grid != AIR)          # 6-connected, as LabyrinthLayoutTest.nothingHangsLooseInTheAir counts
sizes = np.bincount(lab.ravel())
small = sizes < MIN_PIECE
small[0] = False
LOOSE = (int(small.sum()), int(sizes[small].sum()))
grid[small[lab]] = AIR
# and a piece that is nothing but nav floor (a walkable sheet over a cloud or a skipped prop, no mesh of ours under it)
meshy = np.bincount(lab.ravel(), weights=((grid != AIR) & (grid != FLOOR)).ravel(), minlength=nlab + 1)
bare = (meshy == 0) & ~small
bare[0] = False
BARE = (int(bare.sum()), int(sizes[bare].sum()))
grid[bare[lab]] = AIR
navtop &= grid != AIR
del lab

# ---------------------------------------------------------------- points
points = []
if MECH_JSON:
    mech = json.load(open(MECH_JSON, encoding='utf-8'))['areas'].get(CFG['mech'], [])
    seen = collections.Counter()
    for r in mech:
        x, y, z = game_to_mod(r['x'], r['y'], r['z'])
        base = re.sub(r'[^A-Za-z0-9]+', '_', r['name']).strip('_').lower()
        seen[base] += 1
        points.append((f"{base}#{seen[base]}", int(math.floor(x)), int(math.floor(y)), int(math.floor(z)), -1, r['cat'], r['cell']))

# ---------------------------------------------------------------- walk check (LabyrinthLayoutTest.walk's rules)
solid = grid != AIR
standable = np.zeros_like(solid)
standable[:, 1:-2, :] = solid[:, :-3, :] & ~solid[:, 1:-2, :] & ~solid[:, 2:-1, :]
navstand = np.zeros_like(solid)
navstand[:, 1:, :] = navtop[:, :-1, :]
navstand &= standable
report = {'area': AREA, 'box': CFG['box'], 'anchor': {'sr2': CFG['sr2'], 'mod': CFG['mod']},
          'built_instances': dict(built), 'unknown_meshes': unknown.most_common(60),
          'voxels': {CLASS_NAMES[c]: int((grid == c).sum()) for c in range(1, len(CLASS_NAMES))},
          'loose_pieces_dropped': {'pieces': LOOSE[0], 'blocks': LOOSE[1]},
          'bare_floor_sheets_dropped': {'pieces': BARE[0], 'blocks': BARE[1]},
          'nav_floor_columns': int(navtop.any(1).sum()), 'nav_standable': int(navstand.sum()),
          'cells': cells.most_common(),
          'built_names': {CLASS_NAMES[c]: n.most_common(40) for c, n in names.items()}}
comps = []
if navstand.any():
    seen = np.zeros_like(solid)
    starts = np.argwhere(navstand)
    rng = np.random.default_rng(1)
    for s in starts[rng.permutation(len(starts))[:3000]]:
        if seen[tuple(s)]:
            continue
        q = collections.deque([tuple(s)])
        seen[tuple(s)] = True
        size = navhit = 0
        while q:
            x, y, z = q.popleft()
            size += 1
            navhit += int(navstand[x, y, z])
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx_, nz_ = x + dx, z + dz
                if not (0 <= nx_ < NX and 0 <= nz_ < NZ):
                    continue
                for dy in (0, 1, -1, -2, -3):
                    ny_ = y + dy
                    if not (1 <= ny_ < NY - 2):
                        continue
                    if dy == 1 and solid[x, y + 2, z]:
                        continue
                    if dy < 0 and (solid[nx_, y, nz_] or solid[nx_, y + 1, nz_]):
                        continue
                    if standable[nx_, ny_, nz_]:
                        if not seen[nx_, ny_, nz_]:
                            seen[nx_, ny_, nz_] = True
                            q.append((nx_, ny_, nz_))
                        break
        comps.append((navhit, size, [int(s[0]) + BX0, int(s[1]) + BY0, int(s[2]) + BZ0]))
    comps.sort(reverse=True)
    report['walk_components'] = comps[:12]
    report['nav_in_largest'] = comps[0][0] / max(1, int(navstand.sum()))

# ---------------------------------------------------------------- write
os.makedirs(OUT, exist_ok=True)
cols = []
for x in range(NX):
    col = grid[x]
    for z in np.nonzero(col.any(0))[0]:
        c = col[:, z]
        ys = np.nonzero(c)[0]
        brk = np.nonzero((np.diff(ys) != 1) | (c[ys[1:]] != c[ys[:-1]]))[0]
        starts = np.r_[0, brk + 1]
        ends = np.r_[brk, len(ys) - 1]
        cols.append((x + BX0, int(z) + BZ0, [(int(ys[a]) + BY0, int(ys[b]) + BY0, int(c[ys[a]])) for a, b in zip(starts, ends)]))
with gzip.open(os.path.join(OUT, f'{AREA}_model.bin.gz'), 'wb') as f:
    f.write(struct.pack('>ii', 0x53524131, len(cols)))
    for x, z, spans in cols:
        f.write(struct.pack('>hhB', x, z, len(spans)))
        for y0, y1, c in spans:
            f.write(struct.pack('>hhb', y0, y1, c))
    f.write(struct.pack('>i', len(points)))
    for name, x, y, z, fc, *_ in points:
        b = name.encode('utf-8')
        f.write(struct.pack('>H', len(b)) + b + struct.pack('>hhhb', x, y, z, fc))
report['columns'] = len(cols)
report['spans'] = sum(len(s) for _, _, s in cols)
report['points'] = [list(p[:4]) + [p[5], p[6]] for p in points]
json.dump(report, open(os.path.join(OUT, f'{AREA}_report.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
if PROBE:
    json.dump(probe_hits, open(os.path.join(OUT, f'{AREA}_probe.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=0)
np.savez_compressed(os.path.join(OUT, f'{AREA}_grid.npz'), grid=grid, nav=navtop, origin=np.array([BX0, BY0, BZ0]))

# plan: the top class, shaded by height; mechanism points ringed
try:
    from PIL import Image, ImageDraw
    has = solid.any(1)
    top = np.where(has, NY - 1 - np.argmax(solid[:, ::-1, :], axis=1), 0)
    cls = np.take_along_axis(grid, top[:, None, :], 1)[:, 0, :]
    pal = {ROCK: (150, 140, 128), BRICK: (200, 194, 180), TRIM: (226, 210, 160), PIPE: (190, 150, 90), WATER: (90, 150, 200),
           LAVA: (240, 110, 40), FLOOR: (120, 170, 110)}
    img = np.full((NZ, NX, 3), 245, np.uint8)
    lo, hi = (np.percentile(top[has], 2), np.percentile(top[has], 98)) if has.any() else (0, 1)
    t = np.clip((top - lo) / max(1, hi - lo), 0, 1)
    for c, rgb in pal.items():
        m = (cls == c) & has
        xs_, zs_ = np.nonzero(m)
        img[zs_, xs_] = (np.array(rgb)[None, :] * (0.45 + 0.55 * t[m])[:, None]).astype(np.uint8)
    im = Image.fromarray(img).resize((NX * 2, NZ * 2), Image.NEAREST)
    dr = ImageDraw.Draw(im)
    for name, x, y, z, fc, cat, cell in points:
        px, pz = (x - BX0) * 2, (z - BZ0) * 2
        dr.ellipse((px - 3, pz - 3, px + 3, pz + 3), outline=(200, 0, 120), width=2)
    im.save(os.path.join(OUT, f'{AREA}_plan.png'))
except ImportError:
    pass
print(json.dumps({k: report[k] for k in ('built_instances', 'voxels', 'nav_floor_columns', 'nav_standable', 'columns', 'spans')}, ensure_ascii=False))
print('unknown:', unknown.most_common(25))
print('walk components (nav reached, size, start):', comps[:6])
