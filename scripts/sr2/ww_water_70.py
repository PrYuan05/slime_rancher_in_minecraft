"""The Waterworks' Sanctuary of Water at 70%, to sr2_bld/ww_water.nbt.

SR2's cellWaterworks_SanctuaryofWater (zoneLabStrandEntrance); sizes measured in the model, there is no recording of it. Frame and helpers: ww_corridor_70.py and on.
It lies 6 blocks farther west than in SR2 and .5 farther south: the courtyard's outer wall is that thick there, and its unstable wall 2 has its middle on z 228.

  room      four leaves about (-200, 228): hollows of radius 3 in the north and the south, one of radius 4 in the west, between them four round corners of radius 4 that
            stand out into the room; floor 59, ceiling 67. In the north and the south a course from 63 to 65 lies a block back. In the east an arch before the unstable wall
  west      a round pool with a rim half a block high, a round stone with sand behind it, two round grates in the wall
  north,    two round steps edged with steel in each
  south
  ceiling   a stone ring with a round lamp in it over each hollow

Run from the root of the repo: python -I scripts/sr2/ww_water_70.py [--out=<.nbt>] [--with-mechs=<.nbt>] [--root=<folder>] [--dry=1]
"""
import sys, os, json, random
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage
import sr2_building, check_building
import ww_corridor_70 as ww
import ww_strand_70 as st
import ww_lower_c_70 as low
import ww_steel_70 as sn
import ww_lining as lin
import ww_stream
from ww_lining import Round
from ww_lower_c_70 import CUT, TAKEN, arc, steel_box, legs, upright
from ww_steel_70 import cup, round_bar, step_of, BLUE, PINK
from ww_corridor_70 import G, MECH, POOLS, L, WATER, FLAT, SIX, add, put, log
from ww_strand_70 import paint, AIR, WALL, STONE, FLOOR, SAND, DUSK

KIND = st.KIND
SBLD = 'src/main/resources/data/mcslime/structure/sr2_bld/'
OUT = SBLD + 'ww_water.nbt'
LO, HI = np.array((-216, 53, 210)), np.array((-186, 71, 246))
st.LO, st.HI, ww.HI = LO, HI, HI
UP = (0, 1, 0)
FLOOR_Y, TOP = 59, 67
MID, WX, EX, AXIS = -200, -207, -193, 228                     # x of the north and south hollows, of the west one, of the east wall; the middle's z
NZ, SZ = 220, 236
TIERS = [(59, 63, 'stone', 0), (63, 65, 'pale', 1), (65, 67, 'stone', 0)]      # from, to, stone, how far back
WEST_R, POOL_R, RIM_R, RIM = 4, 4, 5, 59.5
STAGE = (-210, 2.5, 61)                                       # the stone behind the pool: x, radius, top
STEPS = [((MID, NZ + 1), (MID, NZ)), ((MID, SZ - 1), (MID, SZ))]      # the low one (radius 3), the high one (2.5)
LAMPS = [(MID, NZ), (MID, SZ), (WX, AXIS)]
UNDER = 66.5
SPRING, GATE = 62, (EX, EX + 1)
COLUMNS = [(-194, 223.5), (-194, 232.5)]
SANDFALLS = [('流沙 1（南凹室西邊）', (-202.6, 234.1), 'east', True), ('流沙 2（南凹室東邊）', (-198.3, 235.6), 'west', True), ('流沙 3（西池後面的石台）', (-210.3, 228.8), 'east', True),
             ('流沙 4（北凹室西邊）', (-202.6, 223.7), 'south', True), ('流沙 5（北凹室東邊）', (-197.7, 221.2), 'south', True)]      # where SR2's land, a block of ours; which way they bow; all thin
GRATES = [np.radians(-105), np.radians(105)]                  # where in the west hollow
GRATE_Y = 63.25
QUARTERS = low.QUARTERS
CRATES = [((-207, 59, 225), 14), ((-207, 59, 230), -20), ((-206, 59, 227), 38)]       # SR2's blue boxes, afloat in the pool: cell, degrees turned. The first two a block east of SR2's place, beside the falling water
SHELLS = [(-206.5, 57, 225.2, 0), (-205.3, 57, 230.2, 1), (-198.3, 60, 234.8, 2), (-197.7, 59, 232.2, 3), (-201.6, 59, 224.4, 4), (-197.6, 59, 224.6, 5)]      # decoReefShells01-05: x, floor, z, which heap


def dist(x, z, c):
    return np.hypot(x - c[0], z - c[1])


def shapes():
    solid = dict(half=False, solid='in', long=1)
    out = []
    for a, b, stone, d in TIERS:
        k = dict(half=False, long=1)
        out.append(Round('hollow', (MID, a, NZ), UP, 'y', 3 + d, a, b, step_of(3 + d), stone, when=lambda x, y, z: z < NZ, **k))
        out.append(Round('hollow', (MID, a, SZ), UP, 'y', 3 + d, a, b, step_of(3 + d), stone, when=lambda x, y, z: z > SZ, **k))
        out.append(Round('hollow', (WX, a, AXIS), UP, 'y', WEST_R, a, b, step_of(WEST_R), stone, when=lambda x, y, z: x < WX, **k))
        for x0, sx in ((WX, 1), (EX, -1)):
            for z0, sz in ((NZ, 1), (SZ, -1)):
                out.append(Round('corner', (x0, a, z0), UP, 'y', 4 - d, a, b, step_of(4 - d), stone, when=lambda x, y, z, x0=x0, sx=sx, z0=z0, sz=sz: ((x - x0) * sx > 0) & ((z - z0) * sz > 0), **solid))
    out.append(Round('gate', (0, SPRING, AXIS), (1, 0, 0), 'x', 3, *GATE, 15, 'stone', long=1, clip=(((0, -1, 0), -FLOOR_Y),)))
    out.append(Round('pool', (WX, 57, AXIS), UP, 'y', POOL_R, 57, FLOOR_Y, step_of(POOL_R), 'stone', half=False, long=1))
    # what stands in it
    out.append(Round('rim', (WX, FLOOR_Y, AXIS), UP, 'y', RIM_R, FLOOR_Y, RIM, step_of(RIM_R), 'stone', when=lambda x, y, z: (x > WX) & (dist(x, z, (WX, AXIS)) > POOL_R), **solid))
    x, r, top = STAGE
    out.append(Round('stage', (x, 57, AXIS), UP, 'y', r, 57, top, step_of(r), 'stone', when=lambda x, y, z: (dist(x, z, (WX, AXIS)) < WEST_R) | (x > WX), **solid))
    for a, b in STEPS:
        out.append(Round('step', (a[0], FLOOR_Y, a[1]), UP, 'y', 3, FLOOR_Y, RIM, step_of(3), 'stone', when=inside, **solid))
        out.append(Round('step', (b[0], FLOOR_Y, b[1]), UP, 'y', 2.5, FLOOR_Y, 60, step_of(2.5), 'stone', when=inside, **solid))
    for x, z in COLUMNS:
        for r, a, b in ((1.3, FLOOR_Y, 60), (.8, 60, 65), (1.2, 65, TOP)):
            out.append(Round('column', (x, a, z), UP, 'y', r, a, b, 22.5, 'pale' if r < 1 else 'stone', when=inside, **solid))
    for x, z in LAMPS:
        out.append(Round('ring', (x, UNDER, z), UP, 'y', 4, UNDER, TOP, step_of(4), 'stone', when=lambda x_, y, z_, c=(x, z): (dist(x_, z_, c) > 2.5) & inside(x_, y, z_), **solid))
        out.append(Round('disc', (x, UNDER, z), UP, 'y', 1.5, UNDER, TOP, 22.5, 'stone', **solid))
    return out


def inside(x, y, z):
    """within the room's walls, whatever stands there"""
    d = np.where((y > 63) & (y < 65), 1, 0)
    a = (x > WX) & (x < EX) & (z > NZ) & (z < SZ)
    for x0 in (WX, EX):
        for z0 in (NZ, SZ):
            a = a & (dist(x, z, (x0, z0)) > 4 - d)
    return a | (z <= NZ) & (dist(x, z, (MID, NZ)) < 3 + d) | (z >= SZ) & (dist(x, z, (MID, SZ)) < 3 + d) | (x <= WX) & (dist(x, z, (WX, AXIS)) < WEST_R)


def flat(p):
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    return (x > WX - .1) & (x < EX) & (y > FLOOR_Y) & (y < TOP) & (z > NZ - .1) & (z < SZ + .1) & ((x > WX) | (np.abs(z - AXIS) < WEST_R)) & ((z > NZ) & (z < SZ) | (np.abs(x - MID) < 3))


ALL = shapes()
OUTS, INS = [o for o in ALL if o.solid == 'out'], [o for o in ALL if o.solid == 'in']
by = lambda name: [o for o in ALL if o.name == name]
REACH = {id(o): o.reach() for o in ALL}


def open_(p):
    a = np.array(flat(p))
    lo, hi = p.reshape(-1, 3).min(0), p.reshape(-1, 3).max(0)
    here = lambda o: ((REACH[id(o)][0] <= hi) & (REACH[id(o)][1] >= lo)).all()
    for o in OUTS:
        if here(o):
            a |= o.within(p)
    for o in INS:
        if here(o):
            a &= ~o.within(p)
    return a


def ends(x, y, z):
    """the courtyard's hole behind the unstable wall"""
    return (x > GATE[1]) & (y > FLOOR_Y) & (y < 65) & (abs(z - AXIS) < 3)


def sorted_cells():
    return lin.sort_cells(OUTS + INS, flat, LO, HI)


def shell():
    n = HI - LO
    CUTS, room_ = sorted_cells()
    CUT.update({c: 'stone' for c in sorted(CUTS)})
    g = np.stack(np.meshgrid(*[np.arange(a, b) + .5 for a, b in zip(LO, HI)], indexing='ij'), -1)
    M = np.full(tuple(n * 2), WALL, np.int8)
    room = np.zeros(n, bool)
    room[tuple((np.array(sorted(room_)) - LO).T)] = True
    M[room.repeat(2, 0).repeat(2, 1).repeat(2, 2)] = AIR
    seen_ = room.copy()
    seen_[tuple((np.array(sorted(CUT)) - LO).T)] = True
    near = np.sqrt((np.mgrid[-2:3, -2:3, -2:3] ** 2).sum(0)) < 2.3        # two blocks thick
    hull = ndimage.binary_dilation(seen_, near) & ~ends(g[..., 0], g[..., 1], g[..., 2])
    _, P, _, _, _ = check_building.load(SBLD + 'ww_courtyard.nbt')         # that is there first
    P = P + np.array(json.load(open(SBLD + 'ww_courtyard_mechs.json', encoding='utf-8'))['origin_mod_y100']) - LO
    P = P[((P >= 0) & (P < n)).all(1)]
    log['cells ww_courtyard has already'] = int((hull & seen_)[tuple(P.T)].sum())
    hull[tuple(P.T)] = False
    TAKEN.clear()
    TAKEN.update(map(tuple, (P + LO).tolist()))
    for c in [c for c in CUT if c in TAKEN or ends(*(np.array(c) + .5))]:
        del CUT[c]
    return M, hull


def build_floors():
    old = [WALL, STONE, DUSK]
    pool = lambda x, z: dist(x, z, (WX, AXIS)) < POOL_R - .5
    paint(FLOOR, (WX - 5, GATE[1], 57, 59, 215, 241), lambda x, y, z: ~pool(x, z), over=old)
    for x0, x1, z0, z1 in ((-203, -201, 229, 231), (-200, -198, 224, 226), (-197, -195, 229, 231)):      # SR2's loose slabs, let into the floor
        paint(STONE, (x0, x1, 58, 59, z0, z1), over=[FLOOR])
    paint(STONE, (WX - 6, WX + 6, 55, 57, AXIS - 6, AXIS + 6), over=old)


# --- what the parts show ---

GLOW = '!minecraft:block/ochre_froglight_side'
BRONZE = '!mcslime:block/labyrinth_bronze'
WOOD, ROPE = '!minecraft:block/stripped_acacia_log', '!minecraft:block/stripped_oak_log'
RED, VINE = '!minecraft:block/fire_coral_block', '!minecraft:block/dark_prismarine'
TABLE, STALK = '!minecraft:block/purple_wool', '!minecraft:block/blue_wool'
CRATE, LID, SHELL = '!minecraft:block/polished_andesite', '!minecraft:block/cyan_concrete', '!minecraft:block/white_terracotta'


def sheet(c, way):
    x, y, z = c[0] + .5, c[1], c[2] + .5
    if way == 'up':
        if y == STAGE[2] - 1 and x < WX or y == 59 and dist(x, z, (MID, SZ)) < 3.3:
            return 'sr2_sand'
        return 'labyrinth_wine_brick' if y == FLOOR_Y - 1 else 'labyrinth_stone_brick'
    return 'labyrinth_pale_brick' if y == TOP else 'labyrinth_stone_brick'


def lit(els):
    return any(f['texture'] == GLOW for e in els for f in e['faces'].values())


def place(L_, m, Q, size, f, look):
    """a small loose piece: where it finds no place on whole px, a hair beside it"""
    for d in sorted(np.ndindex(5, 5, 5), key=lambda v: sum(abs(k - 2) for k in v)):
        n = len(L_.lost)
        if L_.box(m + (np.array(d) - 2) * .22, Q, size, f, look, 0):
            return
        del L_.lost[n:]
        if not any(tuple(int(v) for v in np.floor(np.array(look) / 16).astype(int) + e) in L_.cut for e in lin.ROUND_ABOUT):
            break
    L_.box(m, Q, size, f, look)


def rod(L_, a, b, wide, picture, tip=False):
    """a square rod from a to b, blocks; wide: px"""
    a, b = np.array(a, float), np.array(b, float)
    long = np.linalg.norm(b - a) * 16
    u = lin.norm(b - a)
    side = lin.norm(np.cross(u, (.12, .05, .99) if abs(u[2]) < .9 else (0, 1., 0)))
    Q = np.stack([side, u, np.cross(side, u)], 1)
    at_ = 0
    while at_ < long - .5:
        high = min(16, int(np.ceil(long - at_)))
        m = a * 16 + u * (at_ + high / 2)
        f = {k: {'uv': [2, 0, 2 + wide, high], 'texture': picture} for k in ('north', 'south', 'east', 'west')}
        if tip and at_ + high >= long:
            f['up'] = {'uv': [2, 2, 2 + wide, 2 + wide], 'texture': picture}
        place(L_, m, Q, (wide, high, wide), f, m)
        at_ += high


def bronze_ring(L_, c, r, y):
    k = 16
    for i in range(k):
        phi = 2 * np.pi * (i + .5) / k
        n = np.array((np.cos(phi), 0, np.sin(phi)))
        Q = np.stack([np.cross((0, 1., 0), n), (0, 1., 0), n], 1)
        wide = int(np.ceil(2 * (r * 16 + 4) * np.tan(np.pi / k)))
        f = {'uv': [0, 0, wide, 4], 'texture': BRONZE}
        m = np.array((c[0], y, c[1])) * 16. + n * (r * 16 + 1.5 - i % 2)
        L_.box(m, Q, (wide, 6 - i % 2 * 2, 5), {'south': f, 'north': dict(f), 'down': {'uv': [0, 0, wide, 5], 'texture': BRONZE}}, m)


def grate(L_, a):
    """SR2's steel plate with four round lobes, a ring and an S in it, before the west hollow's wall"""
    n = -np.array((np.cos(a), 0, np.sin(a)))
    c = np.array((WX, GRATE_Y, AXIS)) - n * WEST_R
    w, up = np.cross((0, 1., 0), n), np.array((0, 1., 0))
    for turn in range(4):                                     # the plate, eight sides, and the dark behind the openwork
        d = np.radians(45 * turn)
        out = np.cos(d) * up + np.sin(d) * w
        Q = np.stack([np.cross(out, n), out, n], 1)
        L_.box(c * 16 + n * (turn * .4 - .8), Q, (12, 28, 8), {k: {'uv': [4, 4, 5, 5], 'texture': '#steel_dark'} for k in ('south', 'up', 'down')}, c * 16 + n * 4)
        L_.box(c * 16 + n * (4.4 + turn * .2), Q, (10, 24, 1), {'south': {'uv': [0, 0, 10, 16], 'texture': '!minecraft:block/black_concrete'}}, c * 16 + n * 4)
    for i in range(4):
        d = np.radians(90 * i)
        out = np.cos(d) * w + np.sin(d) * up
        arc(L_, c + out * .8, w, n, .72, 6, 14, 14 - i % 2 * 2, 90 * i - 100, 90 * i + 100)
    arc(L_, c, w, n, .86, 5, 5, 9, 0, 360)
    for turn in (0, 180):
        arc(L_, c + w * (.42 if turn else -.42), w, n, .42, 4, 3, 7, turn, turn + 180)


def steelwork(L_):
    round_bar(L_, (WX, AXIS), POOL_R, -90, 90, 59.1875, True, 6, 3)
    round_bar(L_, (WX, AXIS), RIM_R, -72, 72, 59.1875, False, 6, 3)
    for y in (60.1875, 60.6875):
        round_bar(L_, (STAGE[0], AXIS), STAGE[1], -90, 90, y, False, 6, 3)
    for (low_, high), a0 in zip(STEPS, (0, 180)):
        round_bar(L_, low_, 3, a0, a0 + 180, 59.1875, False, 6, 3)
        round_bar(L_, high, 2.5, a0, a0 + 180, 59.6875, False, 6, 3)
    for c in LAMPS:
        bronze_ring(L_, c, 1.5, 66.5625)
    for a in GRATES:
        grate(L_, a)


def wall_at(c, r, deg, y, d=.3):
    """a point d before a hollow's wall, and the way in from there"""
    a = np.radians(deg)
    r = r + (1 if 63 < y < 65 and c[0] == MID else 0)
    n = np.array((np.cos(a), 0, np.sin(a)))
    return np.array((c[0], y, c[1])) + n * (r - d), -n


def pops(L_):
    """SR2's clusters of tubes: blue ones climbing the north hollow, pink ones round the stage"""
    rnd = random.Random(5)
    size = lambda: (rnd.choice((6, 7, 8)), rnd.choice((7, 8, 9)))
    north, west = (MID, NZ), (WX, AXIS)
    for t in np.linspace(0, 1, 24):                            # up the west side
        for _ in range(2):
            p, n = wall_at(north, 3, 178 + 62 * t + rnd.uniform(-7, 7), 59.8 + 4.6 * t ** 1.3 + rnd.uniform(-.4, .4), .3)
            cup(L_, p, n + (0, rnd.uniform(-.2, .8), 0), size(), BLUE)
    for t in np.linspace(0, 1, 13):                            # high in the east
        p, n = wall_at(north, 3, 352 - 58 * t + rnd.uniform(-6, 6), 62.2 + 2.2 * t + rnd.uniform(-.4, .4), .3)
        cup(L_, p, n + (0, rnd.uniform(-.3, .5), 0), size(), BLUE)
    for i in range(10):                                       # at the foot of the corner between north and west
        a = np.radians(rnd.uniform(4, 26))
        n = np.array((np.cos(a), 0, np.sin(a)))
        cup(L_, np.array((WX, rnd.uniform(59.3, 60.5), NZ)) + n * 4.35, n + (0, rnd.uniform(.1, .9), 0), size(), BLUE)
    for deg, y, n_ in ((236, 61.5, 12), (214, 61.8, 9), (160, 61.7, 8), (246, 60, 7), (96, 59.8, 8)):
        for i in range(n_):
            p, n = wall_at(west, WEST_R, deg + rnd.uniform(-10, 10), y + rnd.uniform(-.5, .5), .35)
            if not (59.5 < p[1] < 63 and open_(p[None])[0]):
                continue
            cup(L_, p, n + (0, rnd.uniform(0, .9), 0), size(), PINK)


def table(L_, x, y, z, r, foot):
    """SR2's table coral: a violet disc on a blue stalk"""
    for i in range(4):
        d = np.radians(45 * i + 11)
        e = np.array((np.cos(d), 0, np.sin(d)))
        up = lin.norm((0, 1, 0) + np.cross(e, (0, 1., 0)) * .04 * (-1) ** i)       # each a little aslant, so that no two lie in one plane
        Q = np.stack([e, up, np.cross(e, up)], 1)
        wide, deep = int(round(2 * r * 16 * np.cos(np.pi / 8))), int(round(2 * r * 16 * np.sin(np.pi / 8)))
        m = np.array((x, y, z)) * 16.
        f = {'uv': [0, 0, 16, 16 * deep / wide], 'texture': TABLE}
        place(L_, m, Q, (wide, 3, deep), {'up': f, 'down': dict(f), **{k: {'uv': [0, 0, 16, 3], 'texture': TABLE} for k in ('east', 'west', 'north', 'south')}}, m)
    for a, b, wide in ((foot, foot + (y - foot) * .4, 9), (foot + (y - foot) * .4, y - .05, 6)):
        rod(L_, (x, a, z), (x, b, z), wide, STALK, True)


def fingers(L_, x, y, z):
    """SR2's red finger coral"""
    p = np.array((x, y, z), float)
    for q in (((0, 0, 0), (.1, 1.5, .05), (0, 3.1, .1)), ((.05, .7, 0), (.55, 1.2, .2), (.6, 2.4, .3)), ((.05, .9, 0), (-.25, 1.4, .5), (-.2, 2.2, .6))):
        for i, (a, b) in enumerate(zip(q, q[1:])):
            rod(L_, p + a, p + b, 6 - i, RED, i == 1)


def crates(L_):
    """a box of grey stone with a blue lid and four blue feet; it hangs 3 px in the water"""
    for c, turn in CRATES:
        Q = lin.about('y', turn)
        mid = (np.array(c) + .5) * 16
        for (x, y, z), size, picture in [((0, 0, 0), (9, 7, 9), CRATE), ((0, 5, 0), (11, 3, 11), LID), ((0, 7, 0), (7, 1, 7), LID)] + [((a * 4, -2.5, b * 4), (4, 4, 4), LID) for a in (-1, 1) for b in (-1, 1)]:
            m = np.array((mid[0], c[1] * 16 - 3 + 3.5 + y, mid[2])) + Q @ (x, 0, z)
            wide, high, deep = size
            f = {s: {'uv': [3, 3, 3 + (wide if s in ('north', 'south') else deep), 3 + high], 'texture': picture} for s in ('north', 'south', 'east', 'west')}
            f |= {s: {'uv': [2, 2, 2 + wide, 2 + deep], 'texture': picture} for s in (('up', 'down') if y else ('down',))}
            L_.box(m, Q, size, f, mid, 0)


def shells(L_):
    """SR2's heaps on the sand: a large star, a small one, a scallop"""
    def piece(x, y, z, turn, size, off, picture, down=0):
        Q = lin.about('y', turn) @ lin.about('x', down)          # its outer end lower: two that lie across each other never share a plane
        m = np.array((x, y, z)) * 16. + Q @ np.array(off, float)
        wide, high, deep = size
        f = {s: {'uv': [4, 4, 4 + (wide if s in ('north', 'south') else deep), 4 + high], 'texture': picture} for s in ('north', 'south', 'east', 'west')} | {'up': {'uv': [4, 4, 4 + wide, 4 + deep], 'texture': picture}}
        place(L_, m, Q, size, f, m + (0, 1, 0))

    def star(x, y, z, turn, r, picture):
        piece(x, y, z, turn, (4, 2, 4) if r > 4 else (2, 2, 2), (0, 1, 0), picture)
        for i in range(5):
            piece(x, y, z, turn + 72 * i, (2, 1, r - 1), (0, .5, 1 + (r - 1) / 2), picture, 5)

    def scallop(x, y, z, turn):
        for i in range(-2, 3):
            piece(x, y, z, turn + 24 * i, (2, 3 - abs(i), 5 - abs(i) // 2), (0, (3 - abs(i)) / 2, 3), SHELL, 5)
    for x, y, z, i in SHELLS:
        turn = 37 * i + 11
        a, b = np.radians(turn), np.radians(turn + 130)
        star(x, y, z, turn, 7, RED if i % 2 else BLUE)
        star(x + .75 * np.cos(a), y, z + .75 * np.sin(a), turn + 20, 4, BLUE if i % 2 else RED)
        scallop(x + np.cos(b), y, z + np.sin(b), 90 - turn)


def nets(L_):
    """SR2's fishing nets on poles, in the south hollow"""
    for a, b, h in (((-202, 235.2), (-199.6, 237.6), 2.6), ((-199.6, 237.6), (-197.8, 235), 2.2)):
        A, B = np.array((a[0], 60, a[1])), np.array((b[0], 60, b[1]))
        rod(L_, A, A + (.15, 3.1, .1), 4, WOOD, True)
        point = lambda s, t: A + (B - A) * s + np.array((0, .15 + h * t * (1 - .9 * s) - .35 * np.sin(np.pi * s) * t, 0))
        way = lin.norm(np.cross(B - A, (0, 1., 0))) * .07     # the ropes along lie before those up and down
        for s in np.linspace(.2, 1, 5):
            rod(L_, point(s, 0), point(s, 1), 1, ROPE)
        for t in (.05, .35, .68, 1):
            for s0, s1 in ((0, .34), (.34, .67), (.67, 1)):
                rod(L_, point(s0, t) + way, point(s1, t) + way, 1, ROPE)
    rod(L_, (-197.8, 59.5, 235), (-197.7, 62.2, 235.1), 4, WOOD, True)


def vines(L_):
    """SR2's garlands under the eaves, and the weed that hangs from them"""
    corner = lambda x0, z0, deg: np.array((x0 + 4.1 * np.cos(np.radians(deg)), 65.4, z0 + 4.1 * np.sin(np.radians(deg))))
    for a, b, sag in ((corner(WX, NZ, 62), corner(WX, NZ, 12), 1.2), (corner(WX, SZ, -62), corner(WX, SZ, -10), 1.3), (corner(EX, SZ, 192), corner(EX, SZ, 238), 1.1),
                      (np.array((-210.6, 65.4, 226.6)), np.array((-208.4, 65.4, 224.6)), .9), (np.array((-210.6, 65.4, 229.4)), np.array((-208.4, 65.4, 231.4)), .9)):
        k = 6
        p = [a + (b - a) * t + (0, -4 * sag * t * (1 - t), 0) for t in np.linspace(0, 1, k + 1)]
        out = np.cross(lin.norm(b - a), (0, 1., 0))
        out *= np.sign(out @ (np.array((MID, 0, AXIS)) - a * (1, 0, 1)))
        p = [q + out * 2.2 * t * (1 - t) for q, t in zip(p, np.linspace(0, 1, k + 1))]      # round the corner, not through it
        for q0, q1 in zip(p, p[1:]):
            rod(L_, q0, q1, 2, VINE)
    out = []
    for x0, z0, deg in ((WX, NZ, 70), (WX, NZ, 40), (WX, NZ, 16), (WX, SZ, -35), (WX, SZ, -65), (EX, NZ, 165), (EX, NZ, 130), (EX, SZ, 200), (EX, SZ, 225)):
        out.append(corner(x0, z0, deg) + np.array((0, -.9, 0)))
    return out


def level(L_):
    """the tops of what is half a block high, the under sides of what hangs half a block down"""
    g = (np.arange(16) + .5) / 16
    for c in sorted(CUT):
        if c[1] not in (FLOOR_Y, TOP - 1):
            continue
        up = c[1] == FLOOR_Y
        p = np.zeros((16, 16, 3))
        p[..., 0], p[..., 2] = c[0] + g[None], c[2] + g[:, None]
        at_ = lambda y: open_(np.concatenate([p[..., :1], np.full((16, 16, 1), y), p[..., 2:]], -1))
        hit = ~at_(RIM - .03) & at_(RIM + .03) if up else ~at_(UNDER + .03) & at_(UNDER - .03)
        lamp = min(dist(c[0] + .5, c[2] + .5, q) for q in LAMPS) < 2.3 and not up
        for z0, z1, x0, x1 in lin.strips(hit):
            v = [x0, z0, x1, z1] if up else [x0, 16 - z1, x1, 16 - z0]
            disc = lamp and min(dist(c[0] + (x0 + x1) / 32, c[2] + (z0 + z1) / 32, q) for q in LAMPS) < 1.6
            L_.els[c].append({'from': [x0, 0 if up else 8, z0], 'to': [x1, 8 if up else 16, z1], 'faces': {'up' if up else 'down': {'uv': v, 'texture': GLOW if disc else '!mcslime:block/labyrinth_stone_brick'}}})


def linings():
    """twice: what stands out into cells no curve cuts gets those cells too"""
    for c, _ in CRATES:
        CUT.setdefault(c, 'crate')
        ww.INSIDE.discard(c)
        G.pop(c, None)
    lost = lay(False)
    more = {c for c in lost if c not in CUT and (c not in G or G[c] == WATER or 'minecraft:light[' in G[c]) and c not in MECH and (c in ww.INSIDE or G.get(c) == WATER or any(add(c, d) in ww.INSIDE for d in SIX)) and c not in TAKEN and not ends(*(np.array(c) + .5))}
    ww.INSIDE.difference_update(more)
    for c in more:
        G.pop(c, None)
    CUT.update({c: 'leg' for c in more})
    lost = lay(True)
    print('cells more for what stands out:', len(more), 'no cell:', len({c for c in lost if c not in CUT}), sorted({(c, G.get(c, 'inside' if c in ww.INSIDE else None)) for c in lost if c not in CUT}, key=str)[:20], 'no place in one:', sorted({c for c in lost if c in CUT})[:20])


def lay(last):
    gate = by('gate')[0]
    faces = [(gate, *v) for v in upright(gate, *GATE, FLOOR_Y, GATE[0])]
    L_ = lin.Lining(set(CUT))
    L_.loose = .3

    def hid(o_, q):
        """nothing open before it, neither at its middle nor near its edges"""
        a = np.arctan2(q[2] - o_.at[2], q[0] - o_.at[0]) + np.radians(o_.step) * np.array((-.45, 0, .45))
        r = o_.r + .1
        return not open_(np.array([(o_.at[0] + r * np.cos(v), y, o_.at[2] + r * np.sin(v)) for v in a for y in (o_.t0 + .2, o_.t1 - .2)])).any()
    for o in ALL:
        if o.name not in ('rim', 'ring', 'disc'):
            L_.pieces(o, hid if o.solid == 'in' else None)
    for o in by('rim') + by('ring') + by('disc'):
        whole = Round(o.name, o.at, UP, 'y', o.r, o.t0, o.t1, o.step, 'stone', half=False, solid='in', long=1)
        L_.pieces(whole, hid)
    L_.pieces(Round('rim', (WX, FLOOR_Y, AXIS), UP, 'y', POOL_R, FLOOR_Y, RIM, step_of(POOL_R), 'stone', half=False, long=1, when=lambda x, y, z: x > WX))
    for x, z in LAMPS:
        L_.pieces(Round('ring', (x, UNDER, z), UP, 'y', 2.5, UNDER, TOP, step_of(2.5), 'stone', half=False, long=1))
    seen_ = set()
    for o, c, inner, y in faces:
        if (c, inner) not in seen_:
            seen_.add((c, inner))
            L_.jamb(c, inner, y, o.stone, o.tone)
    L_.frame(gate, GATE[0], -1)
    legs(L_, gate, GATE[0], -1, FLOOR_Y)
    steelwork(L_)
    pops(L_)
    table(L_, -197.6, 61.5, 221.2, 1.1, 59.5)
    table(L_, -196.6, 60.375, 223, .75, 59)
    fingers(L_, -203, 59, 222.3)
    crates(L_)
    shells(L_)
    nets(L_)
    for q in vines(L_):
        c = tuple(int(v) for v in np.floor(q))
        if c in L_.els:
            L_.cross(c, 'mcslime:block/labyrinth_hanging_kelp', np.round((q - np.array(c) - .5) * 16))
        elif not last:
            L_.lost.append(c)
    if not last:
        return L_.lost
    L_.lids(open_, sheet)
    level(L_)
    stone = sorted(CUT)                                       # the parts' numbers go by it
    bits = lin.solid_bits(stone, open_)
    whole = (1 << 64) - 1
    bits.update({c: sum(1 << j for j in range(64) if j // 4 % 4 < 2) for c, _ in CRATES})
    for c in stone:
        q = np.array(c) + QUARTERS
        wet = c[1] < FLOOR_Y and (dist(q[:, 0], q[:, 2], (WX, AXIS)) < POOL_R).any()
        G[c] = lin.part(L_.els[c], bits[c], 'lamp' if lit(L_.els[c]) else 'wet' if wet and bits[c] != whole else 'stone')
        log['cells of round lining'] += 1
        log['of them with nothing drawn'] += not L_.els[c]
    return L_.lost


def recolour():
    """plain stone under and over the brick course, sand on two of the round stones"""
    for p, s in list(G.items()):
        if s == KIND[WALL] and not 63 <= p[1] < 65 and p[1] < TOP:
            G[p] = KIND[STONE]
        x, y, z = p[0] + .5, p[1], p[2] + .5
        if y == STAGE[2] - 1 and dist(x, z, (STAGE[0], AXIS)) < STAGE[1] or y == 59 and dist(x, z, (MID, SZ)) < 2.5:
            G[p] = KIND[SAND]                                  # SR2's heaps on the stage and on the south steps


# --- water, furniture, plants ---

FALLS, SANDS = {}, []


def water():
    basin = {p for p in ww.INSIDE if p[1] < FLOOR_Y}
    for p in basin:
        G[p] = WATER
    POOLS['西池'] = basin
    ww.INSIDE.difference_update(basin)


def drifts():
    """SR2's sand round the steps, half a block high by the walls"""
    for a in ((-200, 224, 2.6, 59), (-203, 233, 2.6, 59), (-198, 232.5, 2.8, 59), (-196, 223.5, 2, 59), (-202.5, 224, 1.6, 59), (-195.5, 231, 1.4, 59)):
        ww.sand(*a)
    half = [{'from': [0, 0, 0], 'to': [16, 8, 16], 'faces': {f: {'uv': [0, 0, 16, 16] if f == 'up' else [0, 8, 16, 16], 'texture': '!mcslime:block/sr2_sand', **({'cullface': 'down'} if f == 'down' else {})} for f in ('up', 'north', 'south', 'west', 'east')}}]
    for p in sorted(ww.INSIDE):
        x, y, z = p
        if y == FLOOR_Y and p not in G and p not in CUT and p not in ww.KEEP and G.get((x, 58, z)) == KIND[SAND] and (abs(z + .5 - AXIS) > 3 and np.sin(x * 1.9 + z) > -.5):
            G[p] = lin.part(half, sum(1 << j for j in range(64) if j // 4 % 4 < 2))
            log['half sand'] += 1


def on_shells(p):
    """a leaf there would hide a star or a scallop"""
    return any(y == p[1] and np.hypot(p[0] + .5 - x, p[2] + .5 - z) < 1.6 for x, y, z, _ in SHELLS)


def plants():
    big = lambda i: L + ('broad_grass' if i % 3 else 'bud_grass')
    for i, q in enumerate(((-203, 59, 225), (-198, 59, 224), (-196, 59, 224), (-203, 59, 231), (-201, 59, 232), (-197, 59, 232), (-195, 59, 225), (-202, 59, 224))):
        if not on_shells(q):
            put(q, big(i), 2, note='seaweed')
    for q in ((-202, 59, 225), (-196, 59, 231), (-198, 59, 225)):
        if not on_shells(q):
            put(q, L + 'violet_pebbles', 2, note='pebbles')


def lamps():
    for z, rot in ((223, ww.SOUTH), (232, ww.NORTH)):
        ww.lamp('niche_lamp', -204, FLOOR_Y, z, rot, 3)


def light():
    for x, y, z in sorted(ww.INSIDE):
        if (x + y // 3 % 2 * 2) % 4 == 0 and (z + y // 3 % 2 * 2) % 4 == 1 and y in (61, 64) and (x, y, z) not in G and (x, y, z) not in CUT:
            G[x, y, z] = 'minecraft:light[level=15,waterlogged=false]'
            log['unseen lights'] += 1


def falls():
    """the water out of the two grates, and the sand out of the ceiling"""
    for a, name in zip(GRATES, ('北', '南')):
        x, z = WX + np.cos(a) * (WEST_R - 1.3), AXIS + np.sin(a) * (WEST_R - 1.3)
        cells = [(int(np.floor(x)), y, int(np.floor(z))) for y in range(62, 58, -1)]
        cells = [p for p in cells if p in ww.INSIDE and p not in G and p not in CUT]
        FALLS[f'西池落水（{name}）'] = cells
        log['no fall'] += not cells
        way = 'south' if name == '北' else 'north'
        for i, p in enumerate(cells):
            G[p] = f"mcslime:labyrinth_water_stream[facing={way},part={'lip' if not i else 'fall' if i < len(cells) - 1 else 'foot'},thin=false]"
    free = {p for p in ww.INSIDE if p not in G and p not in CUT and p not in ww.KEEP}
    sand, runs = ww_stream.lay('sand', SANDFALLS, free)
    G.update(sand)
    SANDS.extend(runs)
    log['cells of falling sand'] += len(sand)


def furnish():
    ww.INSIDE.difference_update(G)
    water()
    ww.KEEP.clear()
    ww.KEEP.update((x, y, z) for x in range(-201, GATE[1]) for y in range(59, 64) for z in range(226, 230))      # the way in stays clear
    lamps()
    drifts()
    plants()
    falls()
    light()


def seen(o):
    """as in ww_lower_c_70.py, with this building's open space"""
    saved = low.open_, low.ENDS
    low.open_, low.ENDS = open_, ends
    try:
        return low.seen(o)
    finally:
        low.open_, low.ENDS = saved


def write_mechs(path, lo, size):
    entry = lambda kind, node, mod, **more: {'kind': kind, 'sr2_node': node, 'struct': [int(a - b) for a, b in zip(mod, lo)], 'mod': list(mod), **more}
    crates = [entry('藍箱（戰利品）', 'nodeCrate', p, note='SR2 浮在水面上。現在畫在圓拱零件裡，踩得上去，但打不開；做好真的箱子方塊後換掉。') for p, _ in CRATES]
    pools = []
    for name, cells in POOLS.items():
        for y in sorted({p[1] for p in cells}):
            c = {p for p in cells if p[1] == y}
            rim = {add(p, (a, 0, b)) for p in c for a, b in FLAT} - c
            pools.append({'name': f'{name} y{y}', 'surface_y': round(y + .89, 2), 'rim_top_y': min([y + (2 if add(q, (0, 1, 0)) in G else 1) for q in rim]), 'cells_mod': [list(p) for p in sorted(c)]})
    runs = [{'name': name, 'columns_mod': [[c[0][0], c[0][2], min(p[1] for p in c), max(p[1] for p in c)]] if c else []} for name, c in FALLS.items()]
    num = lambda v: [round(float(x), 6) for x in v]
    rounds = [(o, seen(o)) for o in ALL]
    doc = {'building': 'ww_water', 'sr2_cell': 'zoneLabStrandEntrance/cellWaterworks_SanctuaryofWater', 'origin_mod_y100': [int(v) for v in lo], 'size': [int(v) for v in size], 'scale': .7,
           'scale_note': '使用者：「70%」。x = 0.7(SR2x-1378)，y = 100+0.7(SR2y-73)，z = 20-0.7(SR2z+1059)；放進地圖的位置還沒決定。整間比 SR2 往西 6 格、往南 0.5 格：主中庭的外牆在那裡有 6 格厚。',
           'build_steps': ['python -I scripts/sr2/ww_water_70.py（要先有 ww_courtyard.nbt）'],
           'joins': '東面圓拱（x -193，z 225..230，y 59..64）接 ww_courtyard 的不穩定牆 2（x -188）。上面是走廊，走廊的底在 y 79。',
           'note': '結構座標 = mod − origin。SR2 這間沒有錄影，照模型做。',
           'rounds': [{'name': o.name, 'at': num(o.at), 'along': num(o.u), 'run': o.run, 'r': o.r, 't': [o.t0, o.t1], 'half': o.half, 'leg': o.leg or o.r, 'solid': o.solid, 'clip': [[num(n), round(float(c), 6)] for n, c in o.clip], 'seen': v} for o, v in rounds],
           'mechs': crates, 'falls': runs, 'sand_falls': SANDS, 'falls_note': 'columns_mod 是 [x, z, 最低 y, 最高 y]。已經在 nbt 裡：labyrinth_water_stream、labyrinth_sand_stream，只是外觀，不是真的水和沙。from_sr2 是離 SR2 落點幾格。', 'pools': pools, 'pools_note': '水只准在 cells_mod 這些格子（check_building.py 會查）。',
           'stand_ins': ['桌形珊瑚、紅指狀珊瑚、漁網、藤：畫在圓拱零件裡，沒有碰撞', '立燈：現有的壁龕燈，站在水池旁邊；SR2 是嵌在牆裡', '藍箱 3 個（浮在西池上）：畫在圓拱零件裡，踩得上去，但打不開；真的藍箱要另外做一種方塊', '貝殼和海星：畫在圓拱零件裡，沒有碰撞'],
           'not_built': []}
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(doc, f, ensure_ascii=False, indent=1)
        f.write('\n')


def build(root=''):
    random.seed(37)
    lin.open_parts(root)
    st.M, hull = shell()
    build_floors()
    st.blocks(hull)
    n = HI - LO
    each = st.M.reshape(n[0], 2, n[1], 2, n[2], 2).transpose(0, 2, 4, 1, 3, 5).reshape(*n, 8)
    ww.INSIDE.clear()
    ww.INSIDE.update(tuple(p) for p in (np.argwhere((each == AIR).all(-1) & hull) + LO).tolist())
    for c in CUT:
        G.pop(c, None)
        ww.INSIDE.discard(c)
    recolour()
    furnish()
    linings()
    for c in POOLS.values():
        c -= {p for p in c if p in CUT or G.get(p) != WATER}


def main():
    opt = dict(a[2:].split('=', 1) for a in sys.argv[1:] if a.startswith('--') and '=' in a)
    build(opt.get('root', ''))
    P = np.array(list(G))
    lo, size = P.min(0), np.ptp(P, 0) + 1
    empty = np.zeros(size, np.int8)
    local = lambda d: {tuple(int(v) for v in np.array(p) - lo): v for p, v in sorted(d.items())}
    sr2_building.write_structure(empty, opt.get('out', OUT), local(G), True)
    if 'dry' not in opt:
        print('linings:', lin.write(opt.get('root', '')))
    if 'with-mechs' in opt:
        sr2_building.write_structure(empty, opt['with-mechs'], local({**G, **MECH}), True)
    write_mechs(opt.get('out', OUT)[:-4] + '_mechs.json', lo, size)
    print(dict(log))
    print('origin', lo.tolist(), 'size', size.tolist(), len(G), 'blocks,', len(MECH), 'cells of mechanisms left out')


if __name__ == '__main__':
    main()
