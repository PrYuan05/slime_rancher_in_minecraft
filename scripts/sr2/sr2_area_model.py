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
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from sr2_voxel import conservative   # watertight walls (scripts/sr2/sr2_voxel.py)
import sr2_route                     # walkways routed, not cut straight (scripts/sr2/sr2_route.py)

SRC, AREA, OUT = sys.argv[1:4]
MECH_JSON = sys.argv[4] if len(sys.argv) > 4 else None
H, V = 0.40, 0.55

# classes (LabyrinthLayout's SR2 area model maps them to the zone's palette)
AIR, ROCK, BRICK, TRIM, PIPE, WATER, LAVA, FLOOR = 0, 1, 2, 3, 4, 5, 6, 7
# v4 (#224 review): the SR2 material of each primitive picks a finer class; the old values keep their meaning
GRASS, HILL, DARKROCK, LIGHTROCK, GOLD, STEEL, BRONZE, GLASS, COURSED, ASHLAR, CRACK, SOIL, SAND = range(8, 21)
CLASS_NAMES = ['air', 'rock', 'brick', 'trim', 'pipe', 'water', 'lava', 'floor',
               'grass', 'hill', 'darkrock', 'lightrock', 'gold', 'steel', 'bronze', 'glass', 'coursed', 'ashlar', 'crack',
               'soil', 'sand']
PRIORITY = {ROCK: 1, DARKROCK: 1, LIGHTROCK: 1, HILL: 1, SOIL: 1, SAND: 1, TRIM: 2, BRONZE: 2, BRICK: 3, GRASS: 3,
            COURSED: 3, ASHLAR: 3, CRACK: 3, GOLD: 3, PIPE: 4, STEEL: 4, GLASS: 4, WATER: 5, LAVA: 5, FLOOR: 6}   # a trim shows only where it stands out
# thin parts the smoothing leaves as they are (rails, trims, pipes, panes) and what it never fills or empties
THIN = {TRIM, PIPE, STEEL, BRONZE, GLASS}
# the buildings (user 12-21: 「sr2中是完整建立的房子」): their walls are voxelized watertight (sr2_voxel.conservative) into
# the shell, which no later step opens but the headroom inside a room and a walkway's own cut (sr2_hole_check.py checks)
ARCH = {BRICK, TRIM, PIPE, GOLD, STEEL, BRONZE, GLASS, COURSED, ASHLAR, CRACK}
FLUID = {WATER, LAVA}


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
                sr2=(1378, 73, -1059), mod=(0, 81, 20), box=(-120, 140, -110, 140, 34, 200), mech='Impossible Sky (Hub)',
                # SR2's ways out to the other zones (Waterworks, Lava, Terrarium, Dreamland x2, the switch room), mod frame
                exits=[('exit_water', -68, 52, 102), ('exit_lava', 101, 40, 33), ('exit_terrarium', 137, 82, -74),
                       ('exit_dream', -140, 82, 7), ('exit_dream_north', -85, 82, -58), ('exit_switchroom', 29, 117, -24)],
                root=(0, 82, 20),
                # where our ways to the other zones leave the Hub (LabyrinthLayout.sky(): bridges 7, 3, 5 and 4 start
                # here, at deck 80): a 7 x 7 pad each, joined to the network like an exit
                pads=[('pad_core', 0, 81, -104), ('pad_lava', 136, 81, 20), ('pad_dream', -116, 81, 20),
                      ('pad_water', -10, 81, 136)]),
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
# v4: SR2 keeps real walls in groups named Colliders (towerColliders), the switch room's outside in hubswitch_exterior
# and the big windmill as visible meshes: none of those is skipped by its name any more.
# LOD01 stays: many instances (labyBuildingCylinder_Base, labyBlock_Arch_A_01...) have no LOD0 mesh, only LOD01/02
SKIP = re.compile(r'(?i)_?LOD0?[2-9]|Collision|Proxy|FX|Decal|Particle|Audio|Trigger|Occlusion|Debug|Gadget|Fog'
                  r'|Shadow Caster|Light(?!house)|Glow|Sky ?Box|God ?Ray|Beam|Portal|Card|Hologram|Projector|Water ?Gate'
                  r'|mushroom|shroom|coral|kelp|weed|reed|SpawnJoint'
                  r'|petal|bloom|hive|ResourceNode|^node|Spawner|gordo|slime|plort|(?<!hub)switch|statue|bell|collector|stabiliz'
                  r'|harmon|pedestal|emitter|receiver|geyser|crate|barrel|sign\d|lamp|lantern|torch|chain|rope|banner'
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


# plants (by node name or SR2 material): not voxels but points the layout plants our own trees and plants on
VEG_NAME = re.compile(r'(?i)veg(?!gie ?dirt)|tree|bush|plant(?!er)|vine|grass|flower|leaf|leaves|fern|moss(?!y)|ivy|sprout|crop'
                      r'|seaweed|nest\b')
VEG_MAT = re.compile(r'(?i)^(objFields(Trees|Vines|Flowers|Grass)|objLabyTree|objOvergrown(Tree(Leaves|Trunk)|Flowers)'
                     r'|objMagma(Flowers|Trees)|objTree(Bark|Leaves)|objSeaweed|objReefBush|objPopCluster|ObjNest|treeReefSwirl'
                     r'|carrot|lettuce|heartbeet|pogo|polaricherry|cuberry|mintmango|pomegranite|pricklepear|caretaker_flowers)')
# materials that are no solid of ours: clouds, fields, cards, beams, decals laid over walls, gadgets' own parts
SKIP_MAT = re.compile(r'(?i)SkyClouds|Prisma ?Barrier|^Transparent|StabilizingField|DepthOnly|WhiteBoxGrid|PortalCard|PortalTrigger'
                      r'|EnergyBeam|^NodeMaterial|^plort|^Orb|Light|Fog|EdgeDecal|Gigi|ShadowPlortDial|TechDepositor|Lightning'
                      r'|caretaker|MossShell|Orbital|Gordo|EnvIntBillboard|RanchTech|MapDevice|objbarrier|PlortStatue|PlortDoor'
                      r'|objLabyMural|PortalSwitch|Pottery|Containers|Gardentools|GardenLamps|objLabyrinthLamps|Fountain|Geyser'
                      r'|Burrow|objDecoReef|veggieDirtClod02|DefaultHDMaterial|DefaultMaterial|LabyrinthDonut|ShadowBase')
MAT_CLASSES = [   # first match wins; a GoldBlending_* material is the gold set over whatever stone it names
    (r'^GoldBlending', GOLD), (r'NodeMaterialGold', GOLD), (r'Glass', GLASS), (r'Pipe', PIPE),
    (r'Water|Waterfall|Puddle|Depth Water', WATER), (r'Lava(?!Pool02_emissivePan)|Magma.*Fall', LAVA),
    (r'greenGrass|blueGrass|FloorBrick01_grass', GRASS),
    (r'areaHills_(Green|Purple|Rainbow)', HILL),
    (r'DarkRock|RocksOcean|CavesWalls|MagmaRockHardened|MagmaLavaPool02_emissivePan', DARKROCK),
    (r'DecoFieldsRocks|RuinRockRubble|MtnRock', LIGHTROCK),
    (r'SteelTrim|MetalTrim|SteelTiling', STEEL),
    (r'BronzeTrim|BronzeTiling|BrickTrim_bronze', BRONZE),
    (r'LargeBrick|WallFlatLarge', ASHLAR),
    (r'WallBrick|LabyBrickTrim', COURSED),
    (r'WallDamage', CRACK),
    (r'veggieDirt|Hills_Dirt|_Dirt', SOIL),
    (r'Sand', SAND),
    (r'RadiantTile|FloorBrick', BRICK),
    (r'WallFlat|Labyrinth', BRICK),
]
MAT_CLASSES = [(re.compile('(?i)' + p), c) for p, c in MAT_CLASSES]


def material_class(mat):
    """The class an SR2 material gives, None for a material that builds nothing, -1 for one that says nothing."""
    if not mat:
        return -1
    if SKIP_MAT.search(mat) and not mat.startswith('GoldBlending'):
        return None
    for p, c in MAT_CLASSES:
        if p.search(mat):
            return c
    return -1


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
shell = np.zeros((NX, NY, NZ), bool)             # the buildings' walls as SR2 has them (ARCH classes)
sampled = np.zeros((NX, NY, NZ), bool)           # what the plain sampling fills (no watertight extra): a doorway stays open
unknown = collections.Counter()
built = collections.Counter()
names = collections.defaultdict(collections.Counter)


def put(ix, iy, iz, c, mark=True):
    ok = (ix >= 0) & (ix < NX) & (iy >= 0) & (iy < NY) & (iz >= 0) & (iz < NZ)
    ix, iy, iz = ix[ok], iy[ok], iz[ok]
    if mark:
        sampled[ix, iy, iz] = True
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
    if c in ARCH:
        # walls and slopes watertight: every block a face passes through (a level face stays in the block whose top it
        # is, above, so floors do not rise)
        nr = np.cross(Tr[:, 1] - Tr[:, 0], Tr[:, 2] - Tr[:, 0])
        steep = np.abs(nr[:, 1]) <= 0.7 * (np.linalg.norm(nr, axis=1) + 1e-12)
        # a wall, not a stair's riser or a tile's bevel (under half a block high): those fill a stair solid and crust
        # the floors, and stay sampled as before
        steep &= (Tr[:, :, 1].max(1) - Tr[:, :, 1].min(1)) >= 0.5
        Q = np.concatenate([P, conservative(Tr[steep])]) if steep.any() else P
        ix, iy, iz = Q[:, 0] - BX0, Q[:, 1] - BY0, Q[:, 2] - BZ0
        ok = (ix >= 0) & (ix < NX) & (iy >= 0) & (iy < NY) & (iz >= 0) & (iz < NZ)
        put(ix, iy, iz, c, mark=False)
        shell[ix[ok], iy[ok], iz[ok]] = True
    if c == GLASS:   # a pane, a dome: its shell, never filled
        return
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


veg_pieces = []          # (kind, colour, min xyz, max xyz) of every plant primitive in the box
veg_names = collections.defaultdict(collections.Counter)
mat_names = collections.defaultdict(collections.Counter)


def mats_of(g, p):
    i = p.get('material')
    return g['materials'][i].get('name', '') if i is not None and i < len(g.get('materials', [])) else ''


def veg_kind(s):
    if re.search(r'(?i)vine|ivy', s):
        return 'vine'
    if re.search(r'(?i)carrot|lettuce|heartbeet|sprout|crop', s):
        return 'crop'
    if re.search(r'(?i)bush|PopCluster|leafPile|Nest', s):
        return 'bush'
    if re.search(r'(?i)tree|trunk|bark|root|log|branch|ReefSwirl|pogo|polaricherry|cuberry|mintmango|pomegranite|pricklepear', s):
        return 'tree'
    if re.search(r'(?i)flower', s):
        return 'flower'
    return 'grass'


def veg_colour(mat):
    for pat, c in ((r'Blue', 'blue'), (r'Red|Pink|polaricherry|pomegranite', 'pink'), (r'Purple', 'purple'),
                   (r'Orange|Magma', 'orange'), (r'Gold', 'gold')):
        if re.search('(?i)' + pat, mat):
            return c
    return 'green'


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
                cn = classify(key)
                veg_name = bool(VEG_NAME.search(key))
                for p in g['meshes'][n['mesh']]['primitives'] if cn is not None else []:
                    if 'indices' not in p or p.get('mode', 4) != 4:
                        continue
                    mat = mats_of(g, p)
                    gb = re.match(r'GoldBlending_.*?_[0-9a-f-]{36}_(.*?)(?: \(MaterialBlendSDF\))?$', mat)
                    if gb and VEG_MAT.search(gb.group(1)):   # gold set over a plant: the plant
                        mat = gb.group(1)
                    mc = material_class(mat)
                    veg = bool(VEG_MAT.search(mat)) or (veg_name and mc == -1)
                    if veg:
                        c = None
                    elif mc is None:
                        continue
                    elif cn in (TRIM, PIPE, WATER, LAVA) and mc in (-1, BRICK):
                        c = cn
                    else:
                        c = mc if mc != -1 else cn
                    if c == -1:
                        unknown[key] += 1
                        continue
                    Vw = accessor(g, BIN, p['attributes']['POSITION']).astype(np.float64) @ W[:3, :3].T + W[:3, 3]
                    Vm = to_mod(Vw)
                    if (Vm[:, 0].max() < BX0 or Vm[:, 0].min() > BX1 or Vm[:, 2].max() < BZ0 or Vm[:, 2].min() > BZ1
                            or Vm[:, 1].max() < BY0 or Vm[:, 1].min() > BY1):
                        continue
                    if veg:
                        veg_pieces.append((veg_kind(key + ' ' + mat), veg_colour(mat), Vm.min(0), Vm.max(0)))
                        veg_names[veg_pieces[-1][0]][key + ' / ' + mat] += 1
                        continue
                    I = accessor(g, BIN, p['indices']).reshape(-1).astype(np.int64).reshape(-1, 3)
                    fill_instance(Vm[I], c)
                    if PROBE and not (Vm[:, 0].max() < PROBE[0] or Vm[:, 0].min() > PROBE[1] or Vm[:, 1].max() < PROBE[2]
                                      or Vm[:, 1].min() > PROBE[3] or Vm[:, 2].max() < PROBE[4] or Vm[:, 2].min() > PROBE[5]):
                        probe_hits.append((key, nm, cell, CLASS_NAMES[c], mat, [round(float(v), 1) for v in (*Vm.min(0), *Vm.max(0))]))
                    built[CLASS_NAMES[c]] += 1
                    names[c][key] += 1
                    mat_names[c][mat] += 1
        if SKIP.search(nm) and not is_nav and not nm.startswith('cell'):   # a cell is never skipped (cellHubSwitchRoom...)
            continue
        for ch in n.get('children', []):
            stack.append((ch, W, cell, is_nav, re.sub(r'\s*\(\d+\)$', '', nm).strip()))

# SR2_STAGES=1: the grid after each step, to see which one opens a wall (<out>/<area>_stages.npz)
STAGES = {} if os.environ.get('SR2_STAGES') == '1' else None
if STAGES is not None:
    STAGES['raw'] = grid.copy()

# ---------------------------------------------------------------- floors and headroom
# a nav voxel is the block stood on: keep the highest of each vertical run of nav voxels (a slope rasterizes as a run)
navtop = nav & ~np.concatenate([nav[:, 1:, :], np.zeros((NX, 1, NZ), bool)], axis=1)
# a building block the headroom takes (a wall standing on a floor's edge, by rounding) moves out a block, off the
# floor, so the wall still closes (sr2_hole_check.py counts what is left open)
# a floor running on under a wall (SR2's floor sheets do): the plain sampling solid 3 high over it is the wall standing
# on it, not a room, so it is no floor here and the wall stays whole (a doorway's jambs, only touching its column, are
# no plain-sampled block: the doorway opens)
ix, iy, iz = np.nonzero(navtop)
under = np.ones(len(ix), bool)
for k in (1, 2, 3):
    yy = np.minimum(iy + k, NY - 1)
    under &= sampled[ix, yy, iz] & (grid[ix, yy, iz] != AIR)
navtop[ix[under], iy[under], iz[under]] = False
print('headroom: floors under a wall dropped', int(under.sum()), 'of', len(ix))
headc = np.zeros_like(navtop)
ix, iy, iz = np.nonzero(navtop)
for dy in (1, 2):
    ok = iy + dy < NY
    headc[ix[ok], iy[ok] + dy, iz[ok]] = True
cut = headc & shell & (grid != AIR) & ~navtop
cx, cy, cz = np.nonzero(cut)
cls = grid[cx, cy, cz].copy()
grid[headc & ~navtop] = AIR
# only a wall that goes on up past the headroom moves; what has nothing over it is the crust a floor tile's bevel leaves
# (the watertight voxelizer marks every block a face touches) and goes
wall = np.zeros(len(cx), bool)
for k in (1, 2, 3):
    yy = np.minimum(cy + k, NY - 1)
    wall |= shell[cx, yy, cz] & (grid[cx, yy, cz] != AIR) & ~headc[cx, yy, cz]
cx, cy, cz, cls = cx[wall], cy[wall], cz[wall], cls[wall]
moved = 0
for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
    nx_, nz_ = cx + dx, cz + dz
    ok = (nx_ >= 0) & (nx_ < NX) & (nz_ >= 0) & (nz_ < NZ)
    ok[ok] &= ~headc[nx_[ok], cy[ok], nz_[ok]] & ~navtop[nx_[ok], cy[ok], nz_[ok]] & (grid[nx_[ok], cy[ok], nz_[ok]] == AIR)
    grid[nx_[ok], cy[ok], nz_[ok]] = cls[ok]
    shell[nx_[ok], cy[ok], nz_[ok]] = True
    moved += int(ok.sum())
print('headroom: building blocks cut', int(cut.sum()), 'of them walls', int(wall.sum()), '-> moved off the floor', moved)
empty = grid[ix, iy, iz] == AIR
grid[ix[empty], iy[empty], iz[empty]] = FLOOR

if STAGES is not None:
    STAGES['head'] = grid.copy()

# ---------------------------------------------------------------- smoothing (v4, #224 review: 「去躁聲」)
# The voxelized meshes come out with 1-block bumps, dents and staircase jaggies on their walls and hanging rock. Where
# the stone is at least 3 thick a 3x3x3 majority vote evens it; then (everywhere) a block held by only one face goes and a
# notch closed on five faces is filled, twice; then the pieces that stick out of what an opening keeps, under SR2_BUMP
# blocks, go. The floors, the headroom over them, the water and lava, and the thin rails, trims, pipes and panes stay.
from scipy import ndimage
SMOOTH = os.environ.get('SR2_SMOOTH', '1') != '0'
BUMP = int(os.environ.get('SR2_BUMP', '8'))
smooth_report = {}
if SMOOTH:
    thin = np.isin(grid, list(THIN))
    fluid = np.isin(grid, list(FLUID))
    floor = grid == FLOOR
    stone = (grid != AIR) & ~thin & ~fluid & ~floor
    # never touched: the headroom over every floor (and 1 over it), the block under a floor, the fluids, thin parts
    fixed = floor | fluid | thin | (shell & (grid != AIR))   # the buildings are as SR2 built them: never smoothed
    # (the floor block itself and one block round it across, so a 1-wide or diagonal walkway keeps its edges)
    across = np.zeros((3, 3, 3), bool)
    across[:, 1, :] = True   # 3 x 3 in x and z, one layer
    walk = ndimage.binary_dilation(navtop, across)
    ix, iy, iz = np.nonzero(walk)
    for dy in (-1, 0, 1, 2, 3):
        ok = (iy + dy >= 0) & (iy + dy < NY)
        fixed[ix[ok], iy[ok] + dy, iz[ok]] = True
    del walk
    before = int(stone.sum())
    cube = np.ones((3, 3, 3), bool)
    thick = ndimage.binary_opening(stone, cube)
    near = ndimage.binary_dilation(thick, cube)
    votes = ndimage.uniform_filter(stone.astype(np.float32), 3, mode='constant') * 27
    maj = votes >= 13.5
    new = np.where(near & ~fixed, maj, stone)
    six = np.zeros((3, 3, 3), bool)
    six[1, 1, :] = six[1, :, 1] = six[:, 1, 1] = True
    six[1, 1, 1] = False
    for _ in range(2):
        held = new | thin | floor
        n6 = ndimage.convolve(held.astype(np.uint8), six.astype(np.uint8), mode='constant')
        new = np.where(~fixed & new & (n6 <= 1), False, new)
        new = np.where(~fixed & ~new & ~fluid & (n6 >= 5), True, new)
    # the thin stone too (slabs, bridges, walls 1-2 thick, which the vote leaves): per layer, a block hanging under or
    # sitting on a broad slab with little beside it (a drip, a nub), a 1-high ridge along a wall face, and the matching
    # holes and grooves
    def sh(a, dx, dy, dz):
        out = np.zeros_like(a)
        xs = slice(max(dx, 0), a.shape[0] + min(dx, 0)); xd = slice(max(-dx, 0), a.shape[0] + min(-dx, 0))
        ys = slice(max(dy, 0), a.shape[1] + min(dy, 0)); yd = slice(max(-dy, 0), a.shape[1] + min(-dy, 0))
        zs = slice(max(dz, 0), a.shape[2] + min(dz, 0)); zd = slice(max(-dz, 0), a.shape[2] + min(-dz, 0))
        out[xd, yd, zd] = a[xs, ys, zs]      # out[p] = a[p + d]
        return out
    for _ in range(2):
        held = new | thin | floor
        lay = np.rint(ndimage.uniform_filter(held.astype(np.float32), (3, 1, 3), mode='constant') * 9).astype(np.int8) - held
        up, dn = sh(held, 0, 1, 0), sh(held, 0, -1, 0)
        lay_up, lay_dn = sh(lay, 0, 1, 0) + up, sh(lay, 0, -1, 0) + dn
        drop = new & (lay <= 3) & ((~dn & up & (lay_up >= 7)) | (~up & dn & (lay_dn >= 7)))
        fill = ~new & ~fluid & (lay >= 7) & (up | dn)
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            back, front = sh(held, dx, 0, dz), sh(held, -dx, 0, dz)
            wall = back & sh(held, dx, 1, dz) & sh(held, dx, -1, dz)
            drop |= new & ~up & ~dn & wall & ~front & ~sh(held, -dx, 1, dz) & ~sh(held, -dx, -1, dz)
            fill |= ~new & ~fluid & up & dn & back & ~front & sh(held, 0, 1, 0) & ~sh(held, -dx, 1, dz) & ~sh(held, -dx, -1, dz)
        new = np.where(~fixed & drop, False, new)
        new = np.where(~fixed & fill, True, new)
        del lay, up, dn, lay_up, lay_dn, drop, fill
    ball = ndimage.generate_binary_structure(3, 1)
    stick = new & ~ndimage.binary_opening(new, ball) & ~fixed
    lab_, n_ = ndimage.label(stick, ball)
    if n_:
        sz = np.bincount(lab_.ravel())
        small_ = sz < BUMP
        small_[0] = False
        new &= ~small_[lab_]
    del lab_, stick
    # the class of a block the smoothing adds: the commonest stone class round it
    added = new & ~stone
    if added.any():
        classes = [c for c in range(1, len(CLASS_NAMES)) if c not in THIN and c not in FLUID and c != FLOOR]
        best = np.zeros(grid.shape, np.uint8)
        bestn = np.zeros(grid.shape, np.float32)
        for c in classes:
            m = grid == c
            if not m.any():
                continue
            cnt = ndimage.uniform_filter(m.astype(np.float32), 3, mode='constant')
            upd = added & (cnt > bestn)
            best[upd] = c
            bestn[upd] = cnt[upd]
        grid[added] = np.where(best[added] == 0, ROCK, best[added])
    removed = stone & ~new
    grid[removed] = AIR
    smooth_report = {'stone_before': before, 'added': int(added.sum()), 'removed': int(removed.sum())}
    del thin, fluid, floor, stone, fixed, thick, near, votes, maj, new, added, removed

if STAGES is not None:
    STAGES['smooth'] = grid.copy()

# ---------------------------------------------------------------- loose bits
# a piece under MIN_PIECE blocks touching nothing bigger (a sliver of trim, a chip of rock) would hang loose in the air
MIN_PIECE = int(os.environ.get('SR2_MIN_PIECE', '64'))
lab, nlab = ndimage.label(grid != AIR)          # 6-connected, as LabyrinthLayoutTest.nothingHangsLooseInTheAir counts
sizes = np.bincount(lab.ravel())
small = sizes < MIN_PIECE
built_n = np.bincount(lab.ravel(), weights=(shell & (grid != AIR)).ravel(), minlength=len(sizes))
small &= ~((built_n > 0) & (sizes >= 8))     # a bit of building (a lamp bracket, a broken arch) is SR2's, not noise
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

if STAGES is not None:
    STAGES['loose'] = grid.copy()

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

# ---------------------------------------------------------------- plants (v4): SR2's trees, bushes, vines and flowers as points
# A tree's trunk, bark, branches and leaves are separate primitives: the ones whose footprints overlap make one tree.
# Points: veg_tree_<colour>_<height>_<radius>, veg_bush_<colour>_<radius>, veg_vine_<length>, veg_flower_<colour>,
# veg_grass, veg_crop at the plant's foot (a vine's top); the layout plants its own trees and plants there.
veg_report = collections.Counter()
trees = []
for kind, col, lo, hi in veg_pieces:
    if kind != 'tree':
        continue
    for t in trees:
        if lo[0] <= t[2][0] + 1 and hi[0] >= t[1][0] - 1 and lo[2] <= t[2][2] + 1 and hi[2] >= t[1][2] - 1 and lo[1] <= t[2][1] + 1 and hi[1] >= t[1][1] - 1:
            t[1] = np.minimum(t[1], lo)
            t[2] = np.maximum(t[2], hi)
            if t[0] == 'green':
                t[0] = col
            break
    else:
        trees.append([col, lo.copy(), hi.copy()])
vseen = set()
for col, lo, hi in trees:
    cx, cz = (lo[0] + hi[0]) / 2, (lo[2] + hi[2]) / 2
    h = int(round(hi[1] - lo[1]))
    r = int(round(max(hi[0] - lo[0], hi[2] - lo[2]) / 2))
    if h < 3:
        continue
    k = ('tree', int(cx) // 3, int(cz) // 3)
    if k in vseen:
        continue
    vseen.add(k)
    points.append((f"veg_tree_{col}_{min(h, 60)}_{min(max(r, 1), 20)}", int(math.floor(cx)), int(round(lo[1])), int(math.floor(cz)), -1, 'veg', ''))
    veg_report['tree'] += 1
for kind, col, lo, hi in veg_pieces:
    if kind == 'tree':
        continue
    cx, cz = (lo[0] + hi[0]) / 2, (lo[2] + hi[2]) / 2
    k = (kind, int(math.floor(cx)), int(math.floor(cz)))
    if k in vseen:
        continue
    vseen.add(k)
    if kind == 'vine':
        name, y = f"veg_vine_{max(1, min(30, int(round(hi[1] - lo[1]))))}", int(round(hi[1]))
    elif kind == 'bush':
        name, y = f"veg_bush_{col}_{max(1, min(6, int(round(max(hi[0] - lo[0], hi[2] - lo[2]) / 2))))}", int(round(lo[1]))
    elif kind == 'flower':
        name, y = f"veg_flower_{col}", int(round(lo[1]))
    else:
        name, y = f"veg_{kind}", int(round(lo[1]))
    points.append((name, int(math.floor(cx)), y, int(math.floor(cz)), -1, 'veg', ''))
    veg_report[kind] += 1
seenp = collections.Counter()
for i, p_ in enumerate(points):   # names are unique in the model (the layout keys points by name)
    if p_[0].startswith('veg_'):
        seenp[p_[0]] += 1
        points[i] = (f"{p_[0]}#{seenp[p_[0]]}",) + tuple(p_[1:])

# ---------------------------------------------------------------- the network (full rebuild, user 12-21 「全拆，照 SR2 重排」)
# SR2's Hub is crossed by geysers, launchers and jumps; ours is walked. From the walkable piece at the area's root, every
# piece holding NET_MIN Main Nav floors, and the pieces at each exit and mechanism, are joined by 3-wide walkways
# (BRICK, so paved on top; never steeper than 1 up per block across; 3 clear over them, cut through the stone if need be),
# nearest first. The exits are exported as points (exit_*), each on the network.
from scipy.spatial import cKDTree
NET_MIN = int(os.environ.get('SR2_NET_MIN', '150'))
net_report = {'walkways': [], 'unreached': []}


def standable_of(gr):
    so = gr != AIR
    st = np.zeros_like(so)
    st[:, 1:-2, :] = so[:, :-3, :] & ~so[:, 1:-2, :] & ~so[:, 2:-1, :] & ~np.isin(gr[:, :-3, :], list(FLUID))
    return st


def walk_labels(st):
    k = np.zeros((3, 3, 3), bool)
    for dy in range(3):
        k[0, dy, 1] = k[2, dy, 1] = k[1, dy, 0] = k[1, dy, 2] = True
    k[1, 1, 1] = True
    return ndimage.label(st, k)


TRIED = set()   # (from, to) pairs already routed
ROUTES = []   # every walkway's cells (feet, grid indices), in order: re-laid in two phases at the end, as Java does


def lay_walkway(a, b):
    """Feet a -> feet b (grid indices): routed by sr2_route (floors, doorways, bridges; a wall cut only when there is no
    other way), 3 wide where it is open, the middle lane where walls close in. Returns the cells."""
    a, b = tuple(int(v) for v in a), tuple(int(v) for v in b)
    path = sr2_route.route(grid, a, b, ARCH, FLUID, reserved=sr2_route.rooms(grid.shape, ROUTES) if ROUTES else None)
    if path is None:
        path = sr2_route.raster(a, b)
        net_report.setdefault('straight', []).append([[a[0] + BX0, a[1] + BY0, a[2] + BZ0], [b[0] + BX0, b[1] + BY0, b[2] + BZ0]])
    path = [q for q in path if 0 <= q[0] < NX and 0 <= q[2] < NZ and 1 <= q[1] < NY - 4]
    if len(path) >= 2:   # a run needs two ends
        ROUTES.append(path)
        # the grid is always the one Java builds: all the routes so far laid over the grid before them, in two phases
        grid[...] = PRE_NET
        sr2_route.lay(grid, ROUTES, ARCH, BRICK)
    net_report['walkways'].append([[a[0] + BX0, a[1] + BY0, a[2] + BZ0], [b[0] + BX0, b[1] + BY0, b[2] + BZ0]])
    return path


for name, x, y, z in CFG.get('pads', []):
    gx, gy, gz = x - BX0, y - BY0, z - BZ0
    for dx in range(-3, 4):
        for dz in range(-3, 4):
            if 0 <= gx + dx < NX and 0 <= gz + dz < NZ:
                grid[gx + dx, gy - 1, gz + dz] = BRICK
                for h in range(3):
                    grid[gx + dx, gy + h, gz + dz] = AIR
PRE_NET = None
if CFG.get('root'):
    PRE_NET = grid.copy()
    targets = [('root',) + tuple(CFG['root'])] + [tuple(e) for e in CFG.get('exits', []) + CFG.get('pads', [])]
    targets += [(pn, px, py, pz) for pn, px, py, pz, fc, cat, cell in points if cat != 'veg']
    st = standable_of(grid)
    lab_w, nw = walk_labels(st)
    navst = np.zeros_like(st)
    navst[:, 1:, :] = navtop[:, :-1, :]
    navcount = np.bincount(lab_w[navst & st], minlength=nw + 1)
    pts_all = np.argwhere(st)
    lab_pts = lab_w[tuple(pts_all.T)]
    tree_all = cKDTree(pts_all * [1, 2, 1])

    def comp_near(x, y, z, r=6):
        d, i = tree_all.query([(x - BX0), (y - BY0) * 2, (z - BZ0)], distance_upper_bound=r)
        return 0 if not np.isfinite(d) else int(lab_pts[i])
    root = comp_near(*CFG['root'], r=20)
    want = set(np.nonzero(navcount >= NET_MIN)[0].tolist())
    for t in targets:
        c = comp_near(*t[1:])
        if c:
            want.add(c)
    want.discard(0)
    want.discard(root)
    order = np.argsort(lab_pts, kind='stable')
    starts_ = np.searchsorted(lab_pts[order], np.arange(nw + 2))

    def comp_pts(c):
        return pts_all[order[starts_[c]:starts_[c + 1]]]
    samples = {}
    for c in want:
        T = comp_pts(c)
        if len(T) > 400:
            T = T[np.random.default_rng(c).choice(len(T), 400, replace=False)]
        samples[c] = T
    C = comp_pts(root) if root else np.zeros((0, 3), int)
    while root and want:
        treeC = cKDTree(C * [1, 2, 1])
        best = None
        for c in want:
            T = samples[c]
            d, i = treeC.query(T * [1, 2, 1], k=6)
            Q = C[np.minimum(i, len(C) - 1)]                      # (n, k, 3)
            dxz = np.maximum(np.abs(Q[..., 0] - T[:, None, 0]), np.abs(Q[..., 2] - T[:, None, 2]))
            ok = np.isfinite(d) & (np.abs(Q[..., 1] - T[:, None, 1]) <= dxz)
            if not ok.any():
                continue
            dm = np.where(ok, d, np.inf)
            j, k = np.unravel_index(np.argmin(dm), dm.shape)
            if best is None or dm[j, k] < best[0]:
                best = (dm[j, k], tuple(int(v) for v in Q[j, k]), tuple(int(v) for v in T[j]), c)
        if best is None or best[0] > 260:
            break
        line = np.array(lay_walkway(best[1], best[2]), dtype=np.int64).reshape(-1, 3)
        C = np.concatenate([C, comp_pts(best[3]), line])
        want.discard(best[3])
    net_report['unreached'] = sorted(int(c) for c in want)

    # second pass, by LabyrinthLayoutTest.walk's own rules (step up 1 with room over the head, drop up to 3 past a
    # clear edge): every target the plaza still cannot walk to gets a walkway from the nearest place it can
    def strict_walk(start):
        so = grid != AIR
        sta = standable_of(grid)
        seen = {start}
        dq = collections.deque([start])
        while dq:
            x, y, z = dq.popleft()
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx_, nz_ = x + dx, z + dz
                if not (0 <= nx_ < NX and 0 <= nz_ < NZ):
                    continue
                for dy in (0, 1, -1, -2, -3):
                    ny_ = y + dy
                    if not (1 <= ny_ < NY - 2):
                        continue
                    if dy == 1 and so[x, y + 2, z]:
                        continue
                    if dy < 0 and (so[nx_, y, nz_] or so[nx_, y + 1, nz_]):
                        continue
                    if sta[nx_, ny_, nz_]:
                        if (nx_, ny_, nz_) not in seen:
                            seen.add((nx_, ny_, nz_))
                            dq.append((nx_, ny_, nz_))
                        break
        return seen, sta

    rt = np.array(CFG['root']) - [BX0, BY0, BZ0]
    sta = standable_of(grid)
    P_ = np.argwhere(sta)
    start = tuple(int(v) for v in P_[np.argmin(np.abs(P_ - rt).sum(1))])
    pending = [np.array(t[1:]) - [BX0, BY0, BZ0] for t in targets]
    for rnd in range(len(pending) + 1):
        reach, sta = strict_walk(start)
        R = np.array(sorted(reach))
        treeR = cKDTree(R * [1, 2, 1])
        left = []
        for t in pending:
            d, _ = treeR.query(t * [1, 2, 1])
            if d > 7:
                left.append(t)
        pending = left
        if not pending:
            break
        t = pending[0]
        P_ = np.argwhere(sta)
        near = P_[np.abs(P_ - t).max(1) <= 6]
        # nothing to stand on near it (an exit in the air, a point in the rock): the route ends on the point itself,
        # its deck and room laid there
        f = near[np.argmin(np.abs(near - t).sum(1))] if len(near) else np.array([int(v) for v in t])
        d, i = treeR.query(f * [1, 2, 1], k=40)
        Q = R[np.minimum(i, len(R) - 1)]
        dxz = np.maximum(np.abs(Q[:, 0] - f[0]), np.abs(Q[:, 2] - f[2]))
        ok = np.abs(Q[:, 1] - f[1]) <= dxz
        if not ok.any():
            pending = pending[1:] + [t] if rnd < len(targets) else pending[1:]
            continue
        q = Q[np.nonzero(ok)[0][0]]
        key = (tuple(int(v) for v in q), tuple(int(v) for v in f))
        if key in TRIED:   # the same way again would change nothing: leave the target to the report
            net_report.setdefault('gave_up', []).append([int(t[0]) + BX0, int(t[1]) + BY0, int(t[2]) + BZ0, int(q[0]) + BX0, int(q[1]) + BY0, int(q[2]) + BZ0])
            pending = pending[1:]
            continue
        TRIED.add(key)
        lay_walkway(*key)
    net_report['strict_unreached'] = [[int(t[0]) + BX0, int(t[1]) + BY0, int(t[2]) + BZ0] for t in pending]

    # third pass: the way back. SR2 drops up to 3 where it climbs 1, so a place the plaza walks down to may not walk up
    # again; every target the plaza cannot be walked back to from gets a walkway up to the nearest place that can
    def fwd_moves(sta, so, a):
        x, y, z = a
        out = []
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nx_, nz_ = x + dx, z + dz
            if not (0 <= nx_ < NX and 0 <= nz_ < NZ):
                continue
            for dy in (0, 1, -1, -2, -3):
                ny_ = y + dy
                if not (1 <= ny_ < NY - 2):
                    continue
                if dy == 1 and so[x, y + 2, z]:
                    continue
                if dy < 0 and (so[nx_, y, nz_] or so[nx_, y + 1, nz_]):
                    continue
                if sta[nx_, ny_, nz_]:
                    out.append((nx_, ny_, nz_))
                    break
        return out

    def back_walk(goal):
        so = grid != AIR
        sta = standable_of(grid)
        seen = {goal}
        dq = collections.deque([goal])
        while dq:
            b = dq.popleft()
            bx, by, bz = b
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                ax, az = bx - dx, bz - dz
                if not (0 <= ax < NX and 0 <= az < NZ):
                    continue
                for dy in (0, 1, -1, -2, -3):
                    ay = by - dy
                    if not (1 <= ay < NY - 2) or (ax, ay, az) in seen or not sta[ax, ay, az]:
                        continue
                    if b in fwd_moves(sta, so, (ax, ay, az)):
                        seen.add((ax, ay, az))
                        dq.append((ax, ay, az))
        return seen

    pending = [np.array(t[1:]) - [BX0, BY0, BZ0] for t in targets]
    net_report['back_walkways'] = 0
    for rnd in range(len(pending) + 1):
        back = back_walk(start)
        Bk = np.array(sorted(back))
        treeB = cKDTree(Bk * [1, 2, 1])
        left = []
        for t in pending:
            d, _ = treeB.query(t * [1, 2, 1])
            if d > 7:
                left.append(t)
        pending = left
        if not pending:
            break
        t = pending[0]
        sta = standable_of(grid)
        P_ = np.argwhere(sta)
        near = P_[np.abs(P_ - t).max(1) <= 6]
        # nothing to stand on near it (an exit in the air, a point in the rock): the route ends on the point itself,
        # its deck and room laid there
        f = near[np.argmin(np.abs(near - t).sum(1))] if len(near) else np.array([int(v) for v in t])
        d, i = treeB.query(f * [1, 2, 1], k=60)
        Q = Bk[np.minimum(i, len(Bk) - 1)]
        dxz = np.maximum(np.abs(Q[:, 0] - f[0]), np.abs(Q[:, 2] - f[2]))
        ok = np.abs(Q[:, 1] - f[1]) <= dxz
        if not ok.any():
            pending = pending[1:]
            continue
        q = Q[np.nonzero(ok)[0][0]]
        key = (tuple(int(v) for v in f), tuple(int(v) for v in q))
        if key in TRIED:
            net_report.setdefault('gave_up_back', []).append([int(t[0]) + BX0, int(t[1]) + BY0, int(t[2]) + BZ0])
            pending = pending[1:]
            continue
        TRIED.add(key)
        lay_walkway(*key)
        net_report['back_walkways'] += 1
    net_report['back_unreached'] = [[int(t[0]) + BX0, int(t[1]) + BY0, int(t[2]) + BZ0] for t in pending]
    # all the routes laid again over the grid as it was before them, in two phases (every headroom, then every deck),
    # exactly as LabyrinthLayout.sr2Walkways lays the exported runs over whatever it builds
    if STAGES is not None:
        STAGES['pre_net'] = PRE_NET
    grid[...] = PRE_NET
    sr2_route.lay(grid, ROUTES, ARCH, BRICK)
    # every route checked walked both ways, step by step, on the final grid
    broken = []
    for ri, path in enumerate(ROUTES):
        bad = sr2_route.check(grid, path, tuple(FLUID))
        if bad:
            q = path[bad[0]]
            broken.append([ri, len(bad), [int(q[0] + BX0), int(q[1] + BY0), int(q[2] + BZ0)]])
    net_report['broken_routes'] = broken
    print('routes not walked both ways:', len(broken), broken[:12])
    # the routes as straight runs (walkA_i -> walkB_i, feet) that rasterize back to exactly their cells
    i = 0
    for path in ROUTES:
        for a, b in sr2_route.segments(path):
            points.append((f'walkA_{i}', int(a[0] + BX0), int(a[1] + BY0), int(a[2] + BZ0), -1, 'walk', ''))
            points.append((f'walkB_{i}', int(b[0] + BX0), int(b[1] + BY0), int(b[2] + BZ0), -1, 'walk', ''))
            i += 1
    net_report['runs'] = i
    for name, x, y, z in CFG.get('exits', []) + CFG.get('pads', []):
        points.append((name, int(x), int(y), int(z), -1, 'exit', ''))
    # walkway ends walked both ways from the plaza (out and back), where LabyrinthLayout may put a spawn anchor
    fwd_reach, _ = strict_walk(start)
    back_reach = back_walk(start)
    j = 0
    for path in ROUTES:
        for g in (path[0], path[-1]):
            q = (g[0] + BX0, g[1] + BY0, g[2] + BZ0)
            if g in fwd_reach and g in back_reach:
                points.append((f'hubok_{j}', int(q[0]), int(q[1]), int(q[2]), -1, 'walk', ''))
                j += 1
    net_report['hub_ends'] = j
    fin = [np.array(t[1:]) - [BX0, BY0, BZ0] for t in targets]
    Rf = np.array(sorted(fwd_reach))
    Bf = np.array(sorted(back_reach))
    tf, tb = cKDTree(Rf * [1, 2, 1]), cKDTree(Bf * [1, 2, 1])
    net_report['final_unreached'] = [[int(t[0]) + BX0, int(t[1]) + BY0, int(t[2]) + BZ0] for t in fin if tf.query(t * [1, 2, 1])[0] > 7]
    net_report['final_back_unreached'] = [[int(t[0]) + BX0, int(t[1]) + BY0, int(t[2]) + BZ0] for t in fin if tb.query(t * [1, 2, 1])[0] > 7]
    print('network:', len(ROUTES), 'routes,', i, 'runs,', len(net_report.get('straight', [])), 'straight; unreached pieces',
          len(net_report['unreached']), 'final unreached', net_report['final_unreached'], 'back', net_report['final_back_unreached'])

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
          'built_names': {CLASS_NAMES[c]: n.most_common(40) for c, n in names.items()},
          'built_materials': {CLASS_NAMES[c]: n.most_common(40) for c, n in mat_names.items()},
          'smoothing': smooth_report, 'plants': dict(veg_report), 'network': net_report,
          'plant_names': {k: v.most_common(30) for k, v in veg_names.items()}}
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

if STAGES is not None:
    STAGES['net'] = grid.copy()
    STAGES['shell'] = shell
    os.makedirs(OUT, exist_ok=True)
    np.savez_compressed(os.path.join(OUT, f'{AREA}_stages.npz'), origin=np.array([BX0, BY0, BZ0]), **STAGES)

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
RT = np.array([[ri, q[0], q[1], q[2]] for ri, pth in enumerate(ROUTES) for q in pth], dtype=np.int32).reshape(-1, 4)
np.savez_compressed(os.path.join(OUT, f'{AREA}_grid.npz'), grid=grid, nav=navtop, shell=shell, routes=RT, origin=np.array([BX0, BY0, BZ0]))

# plan: the top class, shaded by height; mechanism points ringed
try:
    from PIL import Image, ImageDraw
    has = solid.any(1)
    top = np.where(has, NY - 1 - np.argmax(solid[:, ::-1, :], axis=1), 0)
    cls = np.take_along_axis(grid, top[:, None, :], 1)[:, 0, :]
    pal = {ROCK: (150, 140, 128), BRICK: (200, 194, 180), TRIM: (226, 210, 160), PIPE: (190, 150, 90), WATER: (90, 150, 200),
           LAVA: (240, 110, 40), FLOOR: (120, 170, 110), GRASS: (90, 170, 120), HILL: (110, 160, 90), DARKROCK: (100, 96, 110),
           LIGHTROCK: (170, 168, 160), GOLD: (230, 190, 60), STEEL: (150, 160, 170), BRONZE: (180, 120, 70), GLASS: (170, 210, 230),
           COURSED: (210, 196, 170), ASHLAR: (220, 205, 185), CRACK: (180, 170, 160), SOIL: (120, 90, 60), SAND: (220, 200, 150)}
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
        if cat == 'veg':
            dr.point((px, pz), fill=(20, 110, 30))
            continue
        dr.ellipse((px - 3, pz - 3, px + 3, pz + 3), outline=(200, 0, 120), width=2)
    im.save(os.path.join(OUT, f'{AREA}_plan.png'))
except ImportError:
    pass
print(json.dumps({k: report[k] for k in ('built_instances', 'voxels', 'nav_floor_columns', 'nav_standable', 'columns', 'spans')}, ensure_ascii=False))
print('unknown:', unknown.most_common(25))
print('walk components (nav reached, size, start):', comps[:6])
