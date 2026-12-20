"""
SR2 Dreamland's walkable ground, rebuilt for our Dream zone (user 2026-12-20: 「先把現有的拔起來」, re-lay the paths
on SR2's floors, mechanisms where SR2 has them, randomness only where it cannot touch the story).

Reads the three Dreamland scene GLBs (sr2_resource/Assets/SceneHierarchyObject), takes the lowest upward face of each
cell's "Main Nav" collision under every column (the floor, not the arch and wall tops over it), shrinks it like the
towers and rocks (0.4 across, 0.55 up, SR2's entry floor on our Sky bridge landing at (-165, 92, 20)), and splits it
into the four areas the doors keep apart:

  0 central  the Sky gate's side: entry courtyards, main and small courtyards, the switch room
  1 north    the Garden Wing behind SR2's beam door (-244, -54): hallway, paths, wind farm, the Sloomber Gordo
  2 west     the Lighthouse side behind SR2's steel door (-263, 3): landing, lost lighthouse, pavilion, the maze
  3 secret   the maze's secret behind SR2's Shadow door (-343, 74): the shortcut back to the Waterworks starts here

Each area keeps a chasm (6+ wide, no floor, no rock) from every other one; only the door bridges cross it. Inside an
area the floors are smoothed, holes filled, specks dropped, and fixed paths (3 wide, ramped no steeper than walkable)
carved between the door pads, the puzzle courts and the Sloomber dais, so the way through never depends on SR2's
stairs surviving the shrink. Ponds, a bounce-bloom terrace, pods and spawn anchors are picked here (seeded, never on
a path); the mounds, grass and keel are drawn in Java from the per-column numbers written out.

Output (big-endian, read by LabyrinthLayout.dreamGround):
  int 0x44524731 ('DRG1'); int n; n x (short x, short z, short top, byte area, byte flags, byte pathDist, byte edgeDist)
    flags: 1 paved (path or pad), 2 pond, 4 terrace
  int m; m x (utf name, short x, short y, short z, byte extra)
and an .npz (top, area grids) for dreamland_rocks.py, and a plan PNG.

Run: python -I dreamland_ground.py <SceneHierarchyObject dir> <LabyrinthLayout.java> <out .bin> <out prefix for npz/png>
"""
import json, os, re, struct, sys
from collections import deque
import numpy as np

SRC, JAVA, OUT_BIN, OUT = sys.argv[1:5]
PLACE, VERT, BASE = 0.40, 0.55, 92
X0, Z0, NX, NZ = -480, -340, 360, 480          # grid: x -480..-121, z -340..139
NAMES = ['central', 'north', 'west', 'secret']


def to_mod(P, part):
    x, y, z = P[:, 0], P[:, 1], P[:, 2]
    if part == 'A':
        mx, mz = -z - 1028.41, x + 523.74
    else:
        mx, mz = -x - 857.27, -z - 1029.48
    return -143 + PLACE * (mx + 133), BASE + VERT * (y - 30.5 - 92), -52 + PLACE * (mz + 157)


# ---------------------------------------------------------------- 1. the lowest flat face under each column, per cell
high = np.full((NX, NZ), -1, np.int32)
SAMPLES = []
cellid = np.full((NX, NZ), -1, np.int32)
cells = []
for fn, part in (('zoneLabyrinthDreamland.glb', 'A'), ('zoneLabyrinthDreamland_B.glb', 'B'), ('zoneLabyrinthDreamland_C.glb', 'C')):
    b = open(SRC + '/' + fn, 'rb').read()
    l = struct.unpack('<I', b[12:16])[0]
    g = json.loads(b[20:20 + l])
    b0 = 20 + l
    bl = struct.unpack('<I', b[b0:b0 + 4])[0]
    BIN = memoryview(b)[b0 + 8:b0 + 8 + bl]

    def acc(i):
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

    def mat(n):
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

    def walk(i, W, cell, nav):
        n = g['nodes'][i]
        nm = n.get('name', '')
        if re.search(r'(?i)LOD[1-9]|Collider|Proxy|FX', nm):
            return
        W = W @ mat(n)
        if cell is None and nm.startswith('cell'):
            cell = len(cells)
            cells.append(nm)
        nav = nav or nm == 'Main Nav'
        if nav and 'mesh' in n and cell is not None and not re.search(r'(?i)tree|bush|plant|vine|grass|flower|leaf', nm):
            for p in g['meshes'][n['mesh']]['primitives']:
                if 'indices' not in p or p.get('mode', 4) != 4:
                    continue
                V = acc(p['attributes']['POSITION']).astype(np.float64) @ W[:3, :3].T + W[:3, 3]
                I = acc(p['indices']).reshape(-1).astype(np.int64).reshape(-1, 3)
                T = np.stack(to_mod(V, part), 1)[I]
                nrm = np.cross(T[:, 1] - T[:, 0], T[:, 2] - T[:, 0])
                ln = np.linalg.norm(nrm, axis=1) + 1e-9
                T = T[np.abs(nrm[:, 1] / ln) > 0.85]
                if not len(T):
                    continue
                e = np.max(np.linalg.norm(T - np.roll(T, 1, axis=1), axis=2), axis=1)
                ks = np.clip(np.ceil(e / 0.7), 1, 40).astype(int)
                for k in np.unique(ks):
                    S = T[ks == k]
                    u, v = np.meshgrid(np.arange(k + 1), np.arange(k + 1))
                    m = u + v <= k
                    a = (u[m] / k)[None, :, None]
                    c = (v[m] / k)[None, :, None]
                    P = np.floor((S[:, 0:1] * (1 - a - c) + S[:, 1:2] * a + S[:, 2:3] * c).reshape(-1, 3)).astype(np.int64)
                    ok = (P[:, 0] >= X0) & (P[:, 0] < X0 + NX) & (P[:, 2] >= Z0) & (P[:, 2] < Z0 + NZ)
                    P = P[ok]
                    ix, iz = P[:, 0] - X0, P[:, 2] - Z0
                    y = np.clip(P[:, 1], 0, 255)
                    SAMPLES.append(np.unique((ix * NZ + iz) * 256 + y))
                    np.maximum.at(high, (ix, iz), P[:, 1].astype(np.int32))
                    hit = high[ix, iz] == P[:, 1]
                    cellid[ix[hit], iz[hit]] = cell
        for ch in n.get('children', []):
            walk(ch, W, cell, nav)

    for r in g['scenes'][0]['nodes']:
        walk(r, np.eye(4), None, False)

# every flat height under each column; the walk level is the one closest to its neighbours' (arch and wall tops are
# thin, foundation ledges under the floor far off it): start from the highest, then thrice pick the candidate nearest
# the 7 x 7 median of the picks round it
keys = np.unique(np.concatenate(SAMPLES))
col, ys = keys // 256, (keys % 256).astype(np.int32)
choice = np.full(NX * NZ, -1, np.int32)
choice[np.unique(col)] = -1
first = np.r_[0, np.flatnonzero(np.diff(col)) + 1]
choice[col[first]] = high.reshape(-1)[col[first]]
for _ in range(3):
    ch = np.where(choice >= 0, choice, np.nan).reshape(NX, NZ).astype(np.float64)
    stack = [np.roll(np.roll(ch, a, 0), b, 1) for a in range(-3, 4) for b in range(-3, 4)]
    ref = np.nanmedian(np.array(stack), axis=0).reshape(-1)
    d = np.abs(ys - ref[col])
    d[np.isnan(d)] = 1e9
    order = np.lexsort((d, col))
    firsts = order[np.r_[0, np.flatnonzero(np.diff(col[order])) + 1]]
    choice[col[firsts]] = ys[firsts]
low = np.where(choice.reshape(NX, NZ) >= 0, choice.reshape(NX, NZ), 10_000).astype(np.int32)

# ---------------------------------------------------------------- 2. areas
CENTRAL = {'SkyBridgesEntry', 'EntryTransitionCourtyard', 'SkyBridges_MainCourtyard', 'SkyBridges_SmallCourtyard',
           'SkyBridges_CentralTower', 'SkyBridges_SmallTowerA', 'SkyBridges_LighthouseGate_SwitchRoom', 'TinyPlatform'}
NORTH = {'GardenWing_Hallway', 'GardenWing_PathA', 'GardenWing_PathB', 'GardenWing_BigPipesRoom', 'GardenWing_WindFarm_Transition',
         'GardenWing_WindFarm', 'GardenWing_WindFarm_Offshoot', 'GardenWing_StabilizerTower'}
WEST = {'SkyBridges_LighthouseMidTower', 'SkyBridges_LighthouseLanding', 'SkyBridges_LighthouseLanding_NadoRocks',
        'SkyBridges_LostLighthouse', 'SkyBridges_LighthouseLane', 'SkyBridges_StabilizerTowerB', 'SkyBridges_TinyIsland',
        'SkyBridges_Lighthouse_Pavilion', 'Skybridges_TheMaze', 'SkyBridges_TheRotunda'}
SECRET = {'Skybridges_TheMaze_Secret', 'SkyBridges_TheMaze_SmallRoom'}
N_DOOR_Z, W_DOOR_X = -54, -263

area = np.full((NX, NZ), -1, np.int8)
xs = np.arange(NX)[:, None] + X0 + np.zeros((1, NZ), int)
zs = np.arange(NZ)[None, :] + Z0 + np.zeros((NX, 1), int)
for c, nm in enumerate(cells):
    m = cellid == c
    short = nm[4:]
    if short in CENTRAL:
        area[m] = 0
    elif short in NORTH:
        area[m] = 1
    elif short in WEST:
        area[m] = 2
    elif short in SECRET:
        area[m] = 3
    elif short == 'GardenWing_Entrance':
        area[m & (zs < N_DOOR_Z)] = 1
        area[m & (zs >= N_DOOR_Z)] = 0
    elif short == 'SkyBridges_LighthouseGate':
        area[m & (xs < W_DOOR_X)] = 2
        area[m & (xs >= W_DOOR_X)] = 0
top = np.where(area >= 0, low, -1).astype(np.int32)
area[(top < 82) | (top > 130)] = -1
top[area < 0] = -1


def neighbours8(mask):
    s = np.zeros(mask.shape, np.int32)
    for a in (-1, 0, 1):
        for b in (-1, 0, 1):
            if a or b:
                s += np.roll(np.roll(mask, a, 0), b, 1)
    return s


def dilate(mask, r):
    out = mask.copy()
    for _ in range(r):
        o = out.copy()
        for a in (-1, 0, 1):
            for b in (-1, 0, 1):
                o |= np.roll(np.roll(out, a, 0), b, 1)
        out = o
    return out


# smooth each area: the median of its own columns round each column; holes with 5+ of 8 neighbours filled
for k in range(4):
    for _ in range(2):
        m = area == k
        stack = []
        for a in range(-2, 3):
            for b in range(-2, 3):
                stack.append(np.where(np.roll(np.roll(m, a, 0), b, 1), np.roll(np.roll(top, a, 0), b, 1), np.nan))
        med = np.nanmedian(np.array(stack, np.float64), axis=0)
        fill = (~m) & (area < 0) & (neighbours8(m) >= 5)
        top = np.where(m | fill, np.round(med), top).astype(np.int32)
        area[fill] = k


def components(mask):
    seen = np.zeros(mask.shape, bool)
    out = []
    for sx, sz in np.argwhere(mask):
        if seen[sx, sz]:
            continue
        q = deque([(sx, sz)])
        seen[sx, sz] = True
        comp = []
        while q:
            x, z = q.popleft()
            comp.append((x, z))
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                a, c = x + dx, z + dz
                if 0 <= a < NX and 0 <= c < NZ and mask[a, c] and not seen[a, c]:
                    seen[a, c] = True
                    q.append((a, c))
        out.append(comp)
    return out


for k in range(4):
    for comp in components(area == k):
        if len(comp) < 40:
            for x, z in comp:
                area[x, z] = -1
top[area < 0] = -1


def G(x, z):
    return x - X0, z - Z0


# ---------------------------------------------------------------- 3. what the Java side builds by hand (door bridges,
# the Sky gate landing, the shortcut bridge, its node and corridor): each half belongs to the area on its side
virtual = np.full((NX, NZ), -1, np.int8)


def rect(x0, x1, z0, z1, val, grid=None):
    grid = virtual if grid is None else grid
    a0, c0 = G(min(x0, x1), min(z0, z1))
    a1, c1 = G(max(x0, x1), max(z0, z1))
    grid[max(a0, 0):a1 + 1, max(c0, 0):c1 + 1] = val


SKY = 9
# (these must match LabyrinthLayout.dream(): bridge frames, lengths and gate positions)
rect(-176, -154, 9, 31, SKY)            # the gate landing (the Sky's side of the gate)
rect(-153, -121, 13, 27, SKY)           # the Sky bridge coming in
rect(-177, -174, 20, 28, SKY)           # bridge 5: Frame(-174, 24, WEST), 11 long, its gate at u 3 (x -177)
rect(-185, -178, 20, 28, 0)
rect(-246, -238, -53, -50, 0)           # north door bridge: Frame(-242, -50, NORTH), 12 long, gate at u 4 (z -54)
rect(-246, -238, -62, -54, 1)
rect(-262, -259, -1, 7, 0)              # west door bridge: Frame(-259, 3, WEST), 12 long, gate at u 4 (x -263)
rect(-271, -263, -1, 7, 2)
rect(-326, -318, 60, 73, 2)             # Shadow door bridge: Frame(-322, 60, SOUTH), 22 long, gate at u 14 (z 74)
rect(-326, -318, 74, 82, 3)
rect(-312, -146, 84, 92, 3)             # shortcut bridge: Frame(-312, 88, EAST), 166 long, to the node (-140, 88)
rect(-146, -134, 82, 94, 3)             # the node
rect(-149, -131, 92, 139, 3)            # corridor 6 down to the Waterworks
virt = virtual >= 0

# a chasm between areas: drop every floor column within 3 of another area's floor or of the other side's pieces
owner = np.where(virt, virtual, area).astype(np.int16)
drop = np.zeros(area.shape, bool)
for k in range(4):
    others = (owner >= 0) & (owner != k)
    drop |= (area == k) & dilate(others, 3)
area[drop] = -1
area[virt] = -1
top[area < 0] = -1

# ---------------------------------------------------------------- 4. towers (to keep paths and pads clear of them)
src = open(JAVA, encoding='utf-8').read()
blk = src[src.index('DREAM_TOWERS'):]
blk = blk[:blk.index('};')]
towers = []
for r in re.findall(r'\{(-?\d+),\s*(-?\d+),\s*(\d+),\s*(\d+),\s*(\d+),\s*(\d+),\s*(\d)\}', blk):
    r = list(map(int, r))
    x = round(-143 + PLACE * (r[0] + 133))
    z = round(-52 + PLACE * (r[1] + 157))
    rad = max(5, round(max(r[2], r[3], r[4]) * 0.5))
    towers.append((x, z, rad))
print('towers', len(towers))
towered = np.zeros(area.shape, bool)           # their walls stand here: nothing put on it, walked only where a path tunnels
for x, z, r in towers:
    for a in range(-r - 1, r + 2):
        for c in range(-r - 1, r + 2):
            if np.hypot(a, c) <= r + 1:
                aa, cc = G(x + a, z + c)
                if 0 <= aa < NX and 0 <= cc < NZ:
                    towered[aa, cc] = True

# ---------------------------------------------------------------- 5. pads and paths, carved
paved = np.zeros(area.shape, bool)
forced = np.zeros(area.shape, bool)
POINTS = []


def local_floor(x, z, k, r=6):
    a, c = G(x, z)
    sl = (slice(max(a - r, 0), a + r + 1), slice(max(c - r, 0), c + r + 1))
    m = area[sl] == k
    if not m.any():
        return None
    return int(np.median(top[sl][m]))


def pad(name, k, x0, x1, z0, z1, y):
    rect(x0, x1, z0, z1, k, area)
    rect(x0, x1, z0, z1, y, top)
    rect(x0, x1, z0, z1, True, paved)
    rect(x0, x1, z0, z1, True, forced)
    POINTS.append((name, (x0 + x1) // 2, y, (z0 + z1) // 2, 0))


def carve(k, way):
    """A 3-wide path through the (x, z, y) waypoints, its height ramped straight between them; where a stretch starts
    or ends inside a pad the ramp starts at the pad's edge, so the pad stays level and the path meets it level."""
    for (ax, az, ay), (bx, bz, by) in zip(way, way[1:]):
        n = max(abs(bx - ax), abs(bz - az), 1)
        pts = [(round(ax + (bx - ax) * i / n), round(az + (bz - az) * i / n)) for i in range(n + 1)]
        inpad = [bool(forced[G(x, z)] and not paved_path[G(x, z)]) for x, z in pts]
        i0 = next((i for i in range(n + 1) if not inpad[i]), n)
        i1 = next((i for i in range(n, -1, -1) if not inpad[i]), 0)
        span = max(i1 - i0, 1)
        assert abs(by - ay) * 2 <= span + 2, ('too steep', (ax, az, ay), (bx, bz, by), span)
        for i, (x, z) in enumerate(pts):
            t = min(max((i - i0) / span, 0), 1)
            y = round(ay + (by - ay) * t)
            for dx in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    a, c = G(x + dx, z + dz)
                    if forced[a, c] and not paved_path[a, c]:
                        continue                      # a pad keeps its own level
                    area[a, c] = k
                    top[a, c] = y
                    paved[a, c] = True
                    forced[a, c] = True
                    paved_path[a, c] = True


paved_path = np.zeros(area.shape, bool)


def render(path, extra=()):
    from PIL import Image, ImageDraw, ImageFont
    S = 2
    im = Image.new('RGB', (NX * S, NZ * S + 60), (250, 246, 240))
    dr = ImageDraw.Draw(im)
    f = ImageFont.truetype('C:/Windows/Fonts/msjh.ttc', 12)
    hue = [(70, 130, 220), (60, 170, 90), (220, 120, 60), (170, 80, 200)]
    for (a, c) in np.argwhere(virt):
        dr.rectangle([a * S, c * S + 60, a * S + 1, c * S + 61], fill=(150, 150, 150))
    for (a, c) in np.argwhere(area >= 0):
        k = area[a, c]
        t = (min(max(top[a, c], 85), 125) - 85) / 40
        base = hue[k]
        col = tuple(int(v * (0.55 + 0.45 * t)) for v in base)
        if paved[a, c]:
            col = (40, 40, 40)
        dr.rectangle([a * S, c * S + 60, a * S + 1, c * S + 61], fill=col)
    for x, z, r in towers:
        a, c = G(x, z)
        dr.ellipse([(a - r) * S, (c - r) * S + 60, (a + r) * S, (c + r) * S + 60], outline=(200, 0, 0))
    for nm, x, z in extra:
        a, c = G(x, z)
        dr.ellipse([a * S - 3, c * S + 57, a * S + 3, c * S + 63], fill=(0, 0, 0))
        dr.text((a * S + 4, c * S + 52), nm, font=f, fill=(0, 0, 0))
    for x in range(X0, X0 + NX, 20):
        dr.text(((x - X0) * S, 44), str(x), font=f, fill=(120, 120, 120))
    for z in range(Z0, Z0 + NZ, 20):
        dr.text((0, (z - Z0) * S + 60), str(z), font=f, fill=(120, 120, 120))
    dr.text((8, 4), 'Dream areas: 藍 中央 / 綠 北 / 橘 西 / 紫 密室, 深 = 低 亮 = 高, 灰 = 手做的橋與平台, 黑 = 路與平台, 紅圈 = 塔', font=f, fill=(0, 0, 0))
    im.save(path)


SR2_MECHS = [('入口門', -170, 19), ('北門', -244, -54), ('西門', -263, 3), ('Shadow門', -343, 74), ('Sloomber', -312, -197)]
if len(sys.argv) > 5 and sys.argv[5] == 'stage1':
    render(OUT + '_stage1.png', SR2_MECHS)
    for k in range(4):
        m = area == k
        print(NAMES[k], int(m.sum()), 'cols, y', np.percentile(top[m], [5, 50, 95]).astype(int).tolist())
    sys.exit(0)

# ---------------------------------------------------------------- pads (flat, paved) and the paths between them
def floor_or(x, z, k, fallback):
    f = local_floor(x, z, k)
    return fallback if f is None else f


ENTRY_Y = 92                                            # bridge 5 is level with the landing
n_y = round((floor_or(-242, -42, 0, 99) + floor_or(-242, -66, 1, 99)) / 2)
w_y = round((floor_or(-249, -3, 0, 99) + floor_or(-275, 3, 2, 99)) / 2)
s_y = round((floor_or(-322, 54, 2, 100) + floor_or(-322, 86, 3, 100)) / 2)
sl_y = floor_or(-312, -197, 1, 105)
# ---------------------------------------------------------------- the beam puzzles and the doors' mechanisms (Java
# places them; kept here so nothing else is put on them): source, projectors, orb
PUZZLES = {
    'north': [(-251, -33), (-251, -46), (-238, -46), (-238, -39), (-245, -39), (-245, -33)],
    'west': [(-241, 5), (-255, 5), (-255, -10), (-246, -10), (-246, -3), (-252, -3)],
}
blocked = set()


def court(name, k, x0, x1, z0, z1, y, pts, door):
    """A beam puzzle court (user 2026-12-20: not a flat box but SR2's: round pedestals, which the Java lays, along the
    beam's way): level and paved only in a band 2 either side of the beam's way and round the door's foot; the rest
    of the box and 3 round it grass, rising and falling a block or two in long swells, eased back to y by the band."""
    def seg_d(px, pz):
        best = np.hypot(px - door[0], pz - door[1]) - 2
        for (ax, az), (bx, bz) in zip(pts, pts[1:]):
            tx = 0 if (ax, az) == (bx, bz) else max(0, min(1, ((px - ax) * (bx - ax) + (pz - az) * (bz - az)) / ((bx - ax) ** 2 + (bz - az) ** 2)))
            best = min(best, np.hypot(px - ax - tx * (bx - ax), pz - az - tx * (bz - az)))
        return best
    for x in range(x0 - 3, x1 + 4):
        for z in range(z0 - 3, z1 + 4):
            g = G(x, z)
            inbox = x0 <= x <= x1 and z0 <= z <= z1
            if virtual[g] >= 0 or (not inbox and area[g] != k):
                continue
            d = seg_d(x, z)
            if d <= 2.5:
                area[g], top[g], paved[g], forced[g] = k, y, True, True
                continue
            w = min(1.0, (d - 2.5) / 4.0)
            w = w * w * (3 - 2 * w)
            n = np.sin(x * 0.37 + z * 0.11) * np.cos(z * 0.29 - x * 0.07) + 0.5 * np.sin((x - z) * 0.21)
            area[g], top[g], forced[g] = k, y + int(round(w * 1.5 * n)), True
    POINTS.append((name, (x0 + x1) // 2, y, (z0 + z1) // 2, 0))


pad('c_entry', 0, -194, -185, 20, 28, ENTRY_Y)          # past bridge 5
court('c_npad', 0, -252, -232, -50, -31, n_y, PUZZLES['north'], (-242, -50))   # the north door's beam puzzle court
pad('n_door', 1, -245, -239, -69, -63, n_y)             # past the north door
court('c_wpad', 0, -259, -238, -13, 7, w_y, PUZZLES['west'], (-259, 3))        # the west door's beam puzzle court
pad('w_door', 2, -278, -272, -1, 7, w_y)                # past the west door
pad('w_shadow', 2, -326, -318, 52, 59, s_y)             # before the Shadow door
pad('s_shadow', 3, -326, -312, 83, 92, s_y)             # past it, and where the shortcut bridge leaves
# the Sloomber Gordo (SR2 GardenWing_WindFarm_Offshoot, (-301.5, 146.7, -511) -> ours (-312, 105, -197)): past the end of
# SR2's north floor, so its knoll is drawn by hand from the footage (gBFserwA_E0, user 2026-12-20): a low round
# flagstone dais one step over a purple meadow, rounded boulders behind it, the path coming in from the east
SL_X, SL_Z, SL_R = -312, -197, 4.5
for a in range(NX):
    for c in range(NZ):
        x, z = a + X0, c + Z0
        dx, dz = x - SL_X, z - SL_Z
        r = np.hypot(dx, dz)
        if r > 19 or virtual[a, c] >= 0 or (area[a, c] >= 0 and area[a, c] != 1):
            continue
        th = np.arctan2(dz, dx)
        if r <= 15 + 2.2 * np.sin(3 * th + 0.7) + 1.4 * np.cos(5 * th + 2.1):
            area[a, c] = 1
            if r <= SL_R:                               # the dais: round, paved, level
                top[a, c] = sl_y
                paved[a, c] = forced[a, c] = True
            else:                                       # the meadow a step under it, falling a block every 3 out from 8
                top[a, c] = sl_y - 1 - int(max(0.0, r - 8) // 3)
POINTS.append(('sloomber', SL_X, sl_y, SL_Z, 0))
# the boulders: round outcrops on the far side from the path (x, z, radius, height over the meadow)
SL_BOULDERS = [(-321, -191, 4, 8), (-323, -201, 4, 10), (-317, -208, 3, 7), (-308, -209, 4, 9), (-320, -184, 3, 6)]
for bx, bz, br, bh in SL_BOULDERS:
    POINTS.append(('boulder', bx, int(top[G(bx, bz)]) + bh, bz, br))
    for a in range(-br - 1, br + 2):
        for c in range(-br - 1, br + 2):
            if np.hypot(a, c) <= br + 0.5:
                towered[G(bx + a, bz + c)] = True       # nothing is put there and no one walks there

def way(k, pts):
    """Waypoints (x, z) with heights from the area's floor round them, clamped so no stretch is steeper than 1 in 2."""
    w = []
    for x, z in pts:
        a, c = G(x, z)
        y = int(top[a, c]) if forced[a, c] else local_floor(x, z, k)
        w.append([x, z, y])
    for i in range(len(w)):                         # fill gaps from neighbours
        if w[i][2] is None:
            j = next((j for j in range(i + 1, len(w)) if w[j][2] is not None), None)
            w[i][2] = w[i - 1][2] if j is None else (w[i - 1][2] + w[j][2]) // 2 if i else w[j][2]
    for rng in (range(1, len(w)), range(len(w) - 2, -1, -1)):
        for i in rng:
            o = w[i - 1] if rng.step == 1 else w[i + 1]
            n = max(abs(w[i][0] - o[0]), abs(w[i][1] - o[1]), 1)
            pts = [(round(o[0] + (w[i][0] - o[0]) * j / n), round(o[1] + (w[i][1] - o[1]) * j / n)) for j in range(n + 1)]
            inside = sum(1 for x, z in pts if forced[G(x, z)] and not paved_path[G(x, z)])
            lim = (max(n - inside, 1) + 2) // 2
            if abs(w[i][2] - o[2]) > lim:
                fixed = forced[G(w[i][0], w[i][1])]
                if fixed:
                    raise SystemExit(f'too steep into pad at {w[i]} from {o}')
                w[i][2] = o[2] + (lim if w[i][2] > o[2] else -lim)
    carve(k, [tuple(v) for v in w])


way(0, [(-189, 24), (-212, 22), (-226, 10), (-226, -20), (-232, -40)])     # entry, round the courtyard towers, north court
way(0, [(-226, 0), (-238, -3)])                                            # ...and the west court
way(0, [(-226, -28), (-212, -48), (-198, -54)])                            # ...and down into the small courtyard
way(1, [(-242, -66), (-242, -95), (-265, -100), (-265, -125), (-272, -145), (-280, -160)])     # ...to the isles
way(1, [(-280, -160), (-295, -150), (-330, -150), (-350, -160)])            # ...and the wind farm
way(2, [(-275, 3), (-300, 3), (-326, 2), (-327, 30), (-322, 52)])
way(3, [(-319, 86), (-312, 88)])

# ---------------------------------------------------------------- the way on to the Sloomber: floating isles joined by
# pipes laid across the gaps, walked on (user 2026-12-20: 「走過去的路上也有看到很多漂浮的島嶼與幾個連接的水管可以跳躍飛過」,
# SR2 gBFserwA_E0 0:10-0:30), and more isles off the way. Each pipe is a 2 x 2 run sunk one into the isle it leaves,
# so its top is that isle's floor; it ends at the next isle's edge, one lower, and where the ground there is lower
# still its paving steps down a block at a time, so the way back climbs one at a time too (coordinator 2026-12-20).
# A 2-wide paving runs over each isle between its pipes.
BRIDGE = {}                       # (x, z) -> the height walked on over a pipe


ISLE_T = {}                       # isle centre -> its floor, the height its pipes and paving keep
rough = np.zeros(area.shape, bool)   # isle ground: no curbs or balusters, a ragged rock underside (user 2026-12-20:
                                     # 「現在太平坦 又是長方體…形狀自行修改成不規則」)


def isle(x, z, r, t, name='isle'):
    """An isle round (x, z), floor t: a ragged outline about radius r, a lumpy top a block or two either side of t
    (its paving, laid by link(), is level at t), kept 2 off any other ground."""
    h = (x * 73856093 ^ z * 19349663) & 0xFFFF
    f1, f2, f3 = h % 628 / 100, h // 7 % 628 / 100, h // 49 % 628 / 100
    def rad(th):
        return r + 1.1 * np.sin(2 * th + f1) + 0.7 * np.sin(3 * th + f2) + 0.4 * np.sin(5 * th + f3)
    R = int(np.ceil(r + 2.3))
    cells = []
    for a in range(-R - 3, R + 4):
        for c in range(-R - 3, R + 4):
            d, th = np.hypot(a, c), np.arctan2(c, a)
            g = G(x + a, z + c)
            if d <= rad(th) + 0.4:
                assert area[g] < 0 and virtual[g] < 0, ('isle on ground', x, z)
                cells.append((a, c, d / max(rad(th), 1)))
            elif d <= rad(th) + 2.4 and area[g] >= 0 and name == 'isle':
                print('isle skipped, too near ground', x, z)
                return
    for a, c, u in cells:
        g = G(x + a, z + c)
        n = np.sin((x + a) * 0.9 + f1) * np.cos((z + c) * 0.8 + f2) + 0.6 * np.sin((x + a + z + c) * 0.5 + f3)
        bump = int(round(1.3 * n + 1.0 - 2.4 * u * u))     # a knoll in the middle, falling off at the rim
        area[g], top[g], forced[g], rough[g] = 1, t + max(-2, min(2, bump)), True, True
    ISLE_T[(x, z)] = t
    POINTS.append((name, x, t, z, r))


def link(p, q):
    """A pipe from the ground at p to the ground at q, straight along x or z; cross cells (x, x + 1) or (z, z + 1)."""
    ax = 0 if p[1] == q[1] else 2
    assert (p[0] == q[0]) != (ax == 0)
    step = 1 if q[ax // 2] > p[ax // 2] else -1
    line = [(u, p[1]) if ax == 0 else (p[0], u) for u in range(p[ax // 2], q[ax // 2] + step, step)]
    cross = (lambda x, z: [(x, z), (x, z + 1)]) if ax == 0 else (lambda x, z: [(x, z), (x + 1, z)])
    for v in line:                                 # a row half on the ground: the other half filled, so no pipe end
        cs = [c for c in cross(*v) if area[G(*c)] >= 0]   # sticks out beside it (user 2026-12-20: 「底部沒有收尾」)
        if len(cs) == 1:
            for c in cross(*v):
                area[G(*c)], top[G(*c)] = 1, top[G(*cs[0])]
    ground = [all(area[G(*c)] >= 0 for c in cross(*v)) for v in line]
    i0 = ground.index(False)
    i1 = len(ground) - 1 - ground[::-1].index(False)
    assert all(not g for g in ground[i0:i1 + 1]), ('gap not clear', p, q)
    t = ISLE_T[p] if p in ISLE_T else int(top[G(*line[i0 - 1])])
    for v in line[:i0]:                            # the paving out to the pipe, level with it
        for c in cross(*v):
            if p in ISLE_T:
                top[G(*c)] = t
    assert all(int(top[G(*c)]) == t for c in cross(*line[i0 - 1])), ('uneven start', p)
    for v in line[:i0] + line[i1 + 1:]:
        for c in cross(*v):
            paved[G(*c)] = forced[G(*c)] = True
    for j, v in enumerate(line[i1 + 1:]):          # the landing: level with the pipe's top (its end sunk in the rock there), then down a block at a time
        for c in cross(*v):
            top[G(*c)] = ISLE_T[q] if q in ISLE_T else max(int(top[G(*c)]), t - j)
    for c in cross(*line[i1 + 1]):
        assert int(top[G(*c)]) in (t - 1, t), ('landing', p, q, t, int(top[G(*c)]))
    for v in line[i0:i1 + 1]:
        for c in cross(*v):
            BRIDGE[c] = t
    lo = line[min(i0, i1)] if step > 0 else line[i1]
    n = i1 - i0 + 1
    POINTS.append(('pipe', lo[0], t - 1, lo[1], n if ax == 0 else -n))


if os.environ.get('DREAM_MAP'):
    for zz in range(-215, -150):
        print('%4d ' % zz + ''.join('.' if area[G(xx, zz)] < 0 else chr(48 + int(top[G(xx, zz)]) % 10) for xx in range(-320, -255)))
    raise SystemExit
# the way: from the junction (floor 109 at its west side), past the tower on SR2's floor piece, two isles stepping
# down, the Sloomber's meadow (its edge at 102)
isle(-284, -174, 3, 108, 'isle_way')
isle(-284, -186, 3, 107, 'isle_way')
link((-284, -159), (-284, -174))
link((-284, -174), (-284, -186))
link((-284, -186), (-304, -186))
# off the way: a string of isles on an arc east of it, each a little higher than the last, so they read as one
# run of stepping stones and not as rocks strewn at random (user 2026-12-20: 「建築…有連貫性的，不是那麼隨機」)
for i in range(7):
    th = np.radians(-75 + 25 * i)
    isle(int(round(-284 + 17 * np.cos(th))), int(round(-186 + 17 * np.sin(th))), 3 if i % 2 == 0 else 2, 98 + 2 * i)

for pts in PUZZLES.values():
    for x, z in pts:
        blocked.add((x, z))

# ---------------------------------------------------------------- crumbs: a bit of a part cut off from the rest by the
# chasm or a carve would hang loose under its own small keel; drop any under 25 columns that holds no named point
from scipy import ndimage as _nd
for k in range(4):
    lab, n = _nd.label(area == k)
    if n <= 1:
        continue
    sizes = _nd.sum(np.ones_like(lab), lab, range(1, n + 1))
    held = {lab[G(x, z)] for nm, x, y, z, e in POINTS}
    for i, sz in enumerate(sizes, 1):
        if sz < 25 and i not in held:
            m = lab == i
            area[m] = -1
            paved[m] = False

# ---------------------------------------------------------------- distances: to a path (paved) and to the area's edge
def dist_to(mask, cap=30):
    d = np.full(mask.shape, cap, np.int32)
    cur = mask.copy()
    d[cur] = 0
    for r in range(1, cap):
        cur = dilate(cur, 1)
        d[cur & (d == cap)] = r
    return d


pathd = dist_to(paved & (area >= 0))
edged = np.zeros(area.shape, np.int32)
for k in range(4):
    m = area == k
    edged = np.where(m, dist_to(~m), edged)

# ---------------------------------------------------------------- check: every pad, pod and anchor of an area is
# walkable from its first pad on the bare floor (step up 1, down 3, like LabyrinthLayoutTest.walk)
def wtop(a, c):
    """The height walked on: the ground, a step up on the curbs the Java puts by the paths and along the edges."""
    t = int(top[a, c])
    if area[a, c] >= 0 and not paved[a, c] and not terr[a, c] and not rough[a, c] and (pathd[a, c] == 1 or (edged[a, c] == 1 and pathd[a, c] > 2)):
        return t + 1
    return t


def wblocked(a, c):
    """A baluster on the edge curb (every other block), a bounce bloom."""
    if (a + X0, c + Z0) in bloomcells:
        return True
    return bool(area[a, c] >= 0 and not paved[a, c] and not rough[a, c] and edged[a, c] == 1 and pathd[a, c] > 2 and (a + X0 + c + Z0) % 2 == 0)


bloomcells = set()


def walkable(k, start):
    seen = {start}
    q = deque([start])
    while q:
        x, z = q.popleft()
        y = BRIDGE[(x, z)] if (x, z) in BRIDGE else wtop(*G(x, z))
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            a, c = G(x + dx, z + dz)
            b = BRIDGE.get((x + dx, z + dz))
            if b is not None:
                if (x + dx, z + dz) not in seen and -3 <= b - y <= 1:
                    seen.add((x + dx, z + dz))
                    q.append((x + dx, z + dz))
                continue
            if area[a, c] != k or (x + dx, z + dz) in seen or (x + dx, z + dz) in blocked or pond[a, c] or terr[a, c] \
                    or (towered[a, c] and not paved[a, c]) or wblocked(a, c):
                continue
            if -3 <= wtop(a, c) - y <= 1:
                seen.add((x + dx, z + dz))
                q.append((x + dx, z + dz))
    return seen


FIRST = {0: 'c_entry', 1: 'n_door', 2: 'w_door', 3: 's_shadow'}


def reach_mask():
    m = np.zeros(area.shape, bool)
    for k in range(4):
        st = next((x, z) for nm, x, y, z, e in POINTS if nm == FIRST[k])
        for x, z in walkable(k, st):
            m[G(x, z)] = True
    return m


# ---------------------------------------------------------------- ponds, a terrace, pods, anchors (seeded)
rng = np.random.default_rng(20261220)
pond = np.zeros(area.shape, bool)
terr = np.zeros(area.shape, bool)
taken = []                                           # (x, z, r) kept clear of each other


def flat(a, c, r):
    sl = (slice(a - r, a + r + 1), slice(c - r, c + r + 1))
    return (area[sl] == area[a, c]).all() and (np.abs(top[sl] - top[a, c]) <= 1).all()


def pick(k, ok, r, clear):
    cand = np.argwhere((area == k) & ok)
    rng.shuffle(cand)
    for a, c in cand:
        x, z = a + X0, c + Z0
        if not flat(a, c, r) or towered[a - r - 1:a + r + 2, c - r - 1:c + r + 2].any():
            continue
        if any(np.hypot(x - tx, z - tz) < tr + clear for tx, tz, tr in taken):
            continue
        if any(np.hypot(x - px, z - pz) < clear + 3 for (px, pz) in blocked):
            continue
        return x, z
    return None


R = reach_mask()
for k in range(4):
    p = pick(k, R & (pathd >= 7) & (edged >= 5), 3, 4)
    if p is None:
        p = pick(k, R & (pathd >= 5) & (edged >= 4), 2, 3)
    if p is None:
        p = pick(k, R & (pathd >= 3) & (edged >= 2), 2, 2)
    assert p, f'no pond spot in {NAMES[k]}'
    cells_ = [G(p[0] + a, p[1] + c) for a in range(-4, 5) for c in range(-4, 5) if np.hypot(a, c) < 2.8]
    lvl = min(int(top[cc]) for cc in cells_)
    for cc in cells_:
        pond[cc] = True
        top[cc] = lvl                                # one level of water: the pond's floor is a block under it
    taken.append((p[0], p[1], 4))
    POINTS.append((f'pond_{NAMES[k]}', p[0], int(top[G(*p)]), p[1], 0))
LEDGE_TR = 4
def bloom_by(k, p, y):
    """The 2 x 2 bloom 2.5 out from the terrace's edge, toward the nearest path, or None."""
    best = None
    for ang in np.linspace(0, 2 * np.pi, 16, endpoint=False):
        bx = round(p[0] + np.cos(ang) * (LEDGE_TR + 2.5)) - 1
        bz = round(p[1] + np.sin(ang) * (LEDGE_TR + 2.5)) - 1
        cells_ = [G(bx + i % 2, bz + i // 2) for i in range(4)]
        if all(area[cc] == k and top[cc] == y and pathd[cc] >= 2 and R[cc] and not pond[cc] and not towered[cc] for cc in cells_) \
                and all(np.hypot(bx + i % 2 - p[0], bz + i // 2 - p[1]) > LEDGE_TR + 1 for i in range(4)):
            score = min(pathd[cc] for cc in cells_)
            if best is None or score < best[0]:
                best = (score, bx, bz)
    return best


for k in range(4):
    # the best spot that has room for its bloom: a spot without is struck off and the next one tried
    tried = np.ones(area.shape, bool)
    p = best = None
    for _ in range(12):
        p = None
        for m, sep in (((pathd >= 10) & (edged >= 7), 5), ((pathd >= 8) & (edged >= 6), 4), ((pathd >= 6) & (edged >= 4), 3)):
            p = pick(k, R & m & tried, 4, sep)
            if p is not None:
                break
        if p is None:
            break
        a0, c0 = G(*p)
        y = int(top[a0, c0])
        best = bloom_by(k, p, y)
        if best is not None:
            break
        tried[max(0, a0 - 3):a0 + 4, max(0, c0 - 3):c0 + 4] = False
    if p is None or best is None:
        print('no terrace with a bloom in', NAMES[k])
        continue
    for a in range(-6, 7):
        for c in range(-6, 7):
            if np.hypot(a, c) <= LEDGE_TR + 0.5:
                terr[a0 + a, c0 + c] = True
    taken.append((p[0], p[1], LEDGE_TR + 4))
    taken.append((best[1] + 1, best[2] + 1, 3))
    POINTS.append((f'ledge_{NAMES[k]}', p[0], y, p[1], LEDGE_TR))
    POINTS.append((f'bloom_{NAMES[k]}', best[1], y, best[2], 0))
    for i in range(4):
        bloomcells.add((best[1] + i % 2, best[2] + i // 2))
R = reach_mask()
for nm, x, y, z, e in list(POINTS):
    if not nm.startswith(('pond', 'ledge', 'bloom')):
        taken.append((x, z, 6))
DIRS = {(0, -1): 0, (1, 0): 1, (0, 1): 2, (-1, 0): 3}          # north, east, south, west: LabyrinthLayout.Dir order
for k in range(4):
    p = pick(k, R & (pathd >= 2) & (pathd <= 4) & ~pond & ~terr, 1, 6)
    if p is None:
        p = pick(k, R & (pathd >= 2) & (pathd <= 6) & ~pond & ~terr, 1, 3)
    assert p, f'no pod spot in {NAMES[k]}'
    a, c = G(*p)
    best = min(((pathd[a + dx, c + dz], d) for (dx, dz), d in DIRS.items()), key=lambda t: t[0])
    POINTS.append((f'pod_{NAMES[k]}', p[0], int(top[a, c]), p[1], best[1]))
    blocked.add(p)
    taken.append((p[0], p[1], 4))
for k in range(4):
    # one spawn spot per 16 x 16 tile it can be walked to (the spawner fills from 16-48 off: every spot has one in
    # that ring), at least two per part
    got = 0
    for tx in range(X0, X0 + NX, 16):
        for tz in range(Z0, Z0 + NZ, 16):
            tile = np.zeros(area.shape, bool)
            tile[tx - X0:tx - X0 + 16, tz - Z0:tz - Z0 + 16] = True
            if not (tile & (area == k)).any():
                continue
            p = pick(k, R & tile & (pathd >= 2) & ~pond & ~terr, 1, 4)
            if p is None:
                continue
            POINTS.append((f'anchor_{NAMES[k]}', p[0], int(top[G(*p)]), p[1], 0))
            taken.append((p[0], p[1], 3))
            got += 1
    assert got >= (2 if k < 3 else 1), f'only {got} spawn spots in {NAMES[k]}'
# and one more on the Sloomber's meadow: the knoll's own tile spot is too near its south rim, so that rim needs one
# 16-48 off (the test's coverage, MAX_UNCOVERED_PERCENT): the widest open meadow 17-40 from all of the rim
RIM = [(-308, -204), (-304, -204), (-300, -200), (-300, -204)]
best = None
for x in range(SL_X - 20, SL_X + 21):
    for z in range(SL_Z - 20, SL_Z + 21):
        g = G(x, z)
        if area[g] != 1 or towered[g] or paved[g] or rough[g] or pond[g] or (x, z) in blocked:
            continue
        d = [np.hypot(x - a, z - c) for a, c in RIM]
        if min(d) < 17 or max(d) > 40 or np.hypot(x - SL_X, z - SL_Z) < 7:
            continue
        if any(area[G(x + a, z + c)] != 1 or towered[G(x + a, z + c)] or abs(int(top[G(x + a, z + c)]) - int(top[g])) > 0
               for a in (-1, 0, 1) for c in (-1, 0, 1)):
            continue
        sc = edged[g]
        if best is None or sc > best[0]:
            best = (sc, x, z)
assert best, 'no meadow spot for the Sloomber rim anchor'
POINTS.append(('anchor_north', best[1], int(top[G(best[1], best[2])]), best[2], 0))
print('sloomber rim anchor', best)

bad = 0
for k in range(4):
    st = next((x, z) for nm, x, y, z, e in POINTS if nm == FIRST[k])
    seen = walkable(k, st)
    for nm, x, y, z, e in POINTS:
        if area[G(x, z)] != k or nm.startswith(('pond', 'ledge', 'boulder', 'isle', 'pipe')):
            continue
        targets = [(x, z)] if not nm.startswith('pod') else [(x + dx, z + dz) for dx, dz in DIRS]
        if nm.startswith('bloom'):
            targets = [(x + dx, z + dz) for dx in (-1, 2) for dz in (0, 1)] + [(x + dx, z + dz) for dx in (0, 1) for dz in (-1, 2)]
        if not any(t in seen for t in targets):
            print('NOT WALKABLE', NAMES[k], nm, x, z)
            bad += 1
    print(NAMES[k], 'walkable', len(seen), 'of', int((area == k).sum()))
back = walkable(1, (SL_X, SL_Z - 4))
nd = next((x, z) for nm, x, y, z, e in POINTS if nm == FIRST[1])
if nd not in back:
    print('NOT WALKABLE back from the Sloomber to', FIRST[1])
    bad += 1
assert bad == 0

# ---------------------------------------------------------------- out
flags = paved.astype(np.uint8) | (pond.astype(np.uint8) << 1) | (terr.astype(np.uint8) << 2) | (rough.astype(np.uint8) << 3)
cols = np.argwhere(area >= 0)
out = bytearray(struct.pack('>ii', 0x44524731, len(cols)))
for a, c in cols:
    out += struct.pack('>hhhbBBB', int(a + X0), int(c + Z0), int(top[a, c]), int(area[a, c]), int(flags[a, c]),
                       int(min(pathd[a, c], 255)), int(min(edged[a, c], 255)))
out += struct.pack('>i', len(POINTS))
for nm, x, y, z, e in POINTS:
    b = nm.encode('utf-8')
    out += struct.pack('>H', len(b)) + b + struct.pack('>hhhb', x, y, z, e)
open(OUT_BIN, 'wb').write(out)
np.savez_compressed(OUT + '.npz', top=top, area=area, virtual=virtual, origin=np.array([X0, Z0]))
render(OUT + '_plan.png', [(nm.split('_')[0] if nm.startswith(('anchor', 'pod', 'pond')) else nm, x, z) for nm, x, y, z, e in POINTS])
print('columns', len(cols), 'points', len(POINTS), 'bytes', len(out))
for nm, x, y, z, e in POINTS:
    print('  ', nm, x, y, z, e)

# ---------------------------------------------------------------- debugging: DREAM_ROUTE=x,z prints the way the walk
# check took from its part's first pad to (x, z)
if os.environ.get('DREAM_ROUTE'):
    tx, tz = map(int, os.environ['DREAM_ROUTE'].split(','))
    k = int(area[G(tx, tz)])
    st = next((x, z) for nm, x, y, z, e in POINTS if nm == FIRST[k])
    prev = {st: None}
    q = deque([st])
    while q:
        x, z = q.popleft()
        if (x, z) == (tx, tz):
            break
        y = wtop(*G(x, z))
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            a, c = G(x + dx, z + dz)
            if area[a, c] != k or (x + dx, z + dz) in prev or (x + dx, z + dz) in blocked or pond[a, c] or terr[a, c] \
                    or (towered[a, c] and not paved[a, c]) or wblocked(a, c):
                continue
            if -3 <= wtop(a, c) - y <= 1:
                prev[(x + dx, z + dz)] = (x, z)
                q.append((x + dx, z + dz))
    p, way = (tx, tz), []
    while p:
        way.append(p)
        p = prev.get(p)
    for x, z in way[:40]:
        a, c = G(x, z)
        print('route', x, z, 'top', int(top[a, c]), 'w', wtop(a, c), 'paved', bool(paved[a, c]), 'pd', int(pathd[a, c]), 'ed', int(edged[a, c]))
