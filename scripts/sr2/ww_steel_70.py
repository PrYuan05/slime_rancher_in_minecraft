"""The Waterworks' Sanctuary of Steel at 70%, to sr2_bld/ww_steel.nbt.

SR2's cellWaterworks_SanctuaryOfSteel (zoneLabStrandEntranceMain_B); sizes measured in the model, there is no recording of it. Frame and helpers: ww_corridor_70.py and on.

  corridor  x -42..-12, axis z 204, 8 wide, floor 69, a barrel of radius 4 from 73 up; three ribs of radius 3 edged with steel; two rows of
            wall planters on either side. Its west end is the hole behind ww_lower_c's unstable wall 3
  hall      a horseshoe: back wall x -12 with two hollow corners of radius 4, sides z 196 and 212, in the east half a round of radius 8 about (-1, 204);
            glass from 71 to 78 on three sides; a drum and a dome of radius 7 over it, top 87, with steel ribs and a lamp; a round pool with a stepped stone
  tank      behind the glass, 7 deep, full of water: sand, sunken logs, corals

Run from the root of the repo: python -I scripts/sr2/ww_steel_70.py [--out=<.nbt>] [--with-mechs=<.nbt>] [--root=<folder>] [--dry=1]
"""
import sys, os, json, random
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage
import sr2_building, check_building
import ww_corridor_70 as ww
import ww_strand_70 as st
import ww_lower_c_70 as low
import ww_lining as lin
import ww_stream
from ww_lining import Round, Dome
from ww_lower_c_70 import CUT, PANES, TAKEN, arc, steel_box, pane, trough, legs, upright
from ww_corridor_70 import G, MECH, POOLS, L, WATER, FLAT, SIX, add, put, ivy, reef, log
from ww_strand_70 import paint, AIR, WALL, STONE, FLOOR, STEEL, SAND, ROCK, DUSK, LILAC

KIND = st.KIND
SBLD = 'src/main/resources/data/mcslime/structure/sr2_bld/'
OUT = SBLD + 'ww_steel.nbt'
LO, HI = np.array((-46, 62, 184)), np.array((20, 91, 224))
st.LO, st.HI, ww.HI = LO, HI, HI
UP = (0, 1, 0)
WEST, BACK = -42, -12                                         # the corridor's two ends
AXIS, FLOOR_Y, SPRING = 204, 69, 73
CX, CZ, R = -1, 204, 8                                        # the hall's round
CORNER, CORNER_R = -8, 4                                      # x of the hollow corners' middles
GLASS0, GLASS1 = 71, 78
TANK_R = 15
DRUM, DOME_Y = 7, 80
POOL_R, RIM = 5.5, 69.5
RIBS = [(-42, -40), (-28, -26), (-14, -12)]
COLUMNS = [(CX, 197), (CX, 211), (6, CZ), (-6, 198), (-6, 210)]
TROUGHS = [((x, 0, z), (0, 0, n), 2, 1, y) for y in (70, 72) for z, n in ((200, 1), (208, -1)) for x in (-36, -31, -23, -17)]
LOGS = [((-8.5, 72, 193.2), (1.5, 72.2, 190.6), .9), ((3.4, 72, 192.4), (9.8, 72.2, 196.4), .8), ((-6, 72, 215.4), (4.6, 72.2, 214), .9)]      # from, to, radius
DISC = (2, 84, 87)                                            # the lamp under the dome: radius, from, to
RAILS, RAIL = [(110, 160), (200, 250)], (7, 8, 70.5)          # SR2's two stone railings on the rim, beside the steps: degrees from +x to +z; inner and outer radius, top
STAIR = (-11, 202, 206, (3, 5))                               # the small steps from the corridor up to the rim: x, z from, to, their heights in px
UP_ONLY = lambda y: ((0, -1, 0), -y)
QUARTERS = low.QUARTERS


def step_of(r):
    return 90 / max(2, int(np.ceil(np.pi * r / 2 - .02)))


def off(x, z):
    return np.hypot(x - CX, z - CZ)


def shapes():
    solid = dict(half=False, solid='in', long=1)
    floor = (UP_ONLY(FLOOR_Y),)
    out = [Round('corridor', (0, SPRING, AXIS), (1, 0, 0), 'x', 4, a, b, 11.25, clip=floor) for a, b in ((-40, -28), (-26, -14))]
    out += [Round('rib', (0, SPRING, AXIS), (1, 0, 0), 'x', 3, a, b, 15, long=1, clip=floor) for a, b in RIBS]
    for z, way in ((200, -1), (208, 1)):
        for a, b, stone in ((FLOOR_Y, 71, 'stone'), (71, GLASS1, 'pale')):
            out.append(Round('corner', (CORNER, a, z), UP, 'y', CORNER_R, a, b, step_of(CORNER_R), stone, half=False, long=1, when=lambda x, y, z_, z=z, way=way: (x < CORNER) & ((z_ - z) * way > 0)))
    east = lambda x, y, z: x > CX
    out.append(Round('hall', (CX, FLOOR_Y, CZ), UP, 'y', R, FLOOR_Y, GLASS0, step_of(R), 'stone', half=False, long=1, when=east))
    out.append(Round('tank', (CX, GLASS0, CZ), UP, 'y', TANK_R, GLASS0, GLASS1, step_of(TANK_R), half=False, long=1, when=east))
    out.append(Round('drum', (CX, GLASS1, CZ), UP, 'y', DRUM, GLASS1, DOME_Y, step_of(DRUM), half=False, long=1))
    out.append(Dome('dome', (CX, DOME_Y, CZ), DRUM, lambda x, z: x > -1e9, step_of(DRUM)))
    out.append(Round('pool', (CX, 67, CZ), UP, 'y', POOL_R, 67, FLOOR_Y, step_of(POOL_R), 'stone', half=False, long=1))
    # what stands in it
    out.append(Round('rim', (CX, FLOOR_Y, CZ), UP, 'y', R, FLOOR_Y, RIM, step_of(R), 'stone', when=lambda x, y, z: off(x, z) > POOL_R, **solid))
    out += [Round('stone', (CX, 67, CZ), UP, 'y', 2.5, 67, FLOOR_Y, step_of(2.5), 'stone', **solid), Round('stone', (CX, FLOOR_Y, CZ), UP, 'y', 2, FLOOR_Y, RIM, step_of(2), 'stone', **solid)]
    inside = lambda x, y, z: (x < CX) & (np.abs(z - CZ) < R) | (x >= CX) & (off(x, z) < R)
    for x, z in COLUMNS:
        for r, a, b in ((1.5, FLOOR_Y, 70), (1.2, 70, 71), (.8, 71, 77), (1.3, 77, GLASS1)):
            out.append(Round('column', (x, a, z), UP, 'y', r, a, b, 22.5, 'pale' if r < 1 else 'stone', when=inside, **solid))
    r0, r1, top = RAIL
    on_rail = lambda x, y, z: (off(x, z) > r0) & np.any([np.abs(np.degrees(np.arctan2(z - CZ, x - CX)) % 360 - (a + b) / 2) < (b - a) / 2 for a, b in RAILS], 0)
    out.append(Round('rail', (CX, RIM, CZ), UP, 'y', r1, RIM, top, step_of(r1), 'stone', when=on_rail, **solid))
    r, a, b = DISC
    out.append(Round('disc', (CX, a, CZ), UP, 'y', r, a, b, 15, **solid))
    for a, b, r in LOGS:
        out.append(Round('log', a, np.subtract(b, a), 'x', r, a[0], b[0], 30, half=False, solid='in', long=1))
    for p, n, half, deep, y in TROUGHS:
        out.append(lin.Box('trough', [((1, 0, 0), p[0] + half), ((-1, 0, 0), half - p[0]), (n, p[2] * n[2] + deep), ((0, 0, -n[2]), .5 - p[2] * n[2])], y, y + 1, 'in'))
    return out


def tank(x, y, z):
    """the water behind the glass"""
    b = lambda x0, x1, z0, z1: (x > x0) & (x < x1) & (z > z0) & (z < z1)
    side = b(BACK, CORNER, CZ - TANK_R, 194) | b(CORNER - .1, CX + .1, CZ - TANK_R, CZ - R) | b(BACK, CORNER, 214, CZ + TANK_R) | b(CORNER - .1, CX + .1, CZ + R, CZ + TANK_R)
    return (y > GLASS0) & (y < GLASS1) & (side | (x > CX) & (off(x, z) < TANK_R) & (off(x, z) > R))


def flat(p):
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    b = lambda x0, x1, y0, y1, z0, z1: (x > x0) & (x < x1) & (y > y0) & (y < y1) & (z > z0) & (z < z1)
    a = b(BACK, CORNER + .1, FLOOR_Y, GLASS1, 200, 208) | b(CORNER, CX + .1, FLOOR_Y, GLASS1, CZ - R, CZ + R)
    a |= (x > CX) & (off(x, z) < R) & (y > GLASS0 - .1) & (y < GLASS1)
    return a | tank(x, y, z)


ALL = shapes()
OUTS, INS = [o for o in ALL if o.solid == 'out'], [o for o in ALL if o.solid == 'in']
by = lambda name: [o for o in ALL if o.name == name]
REACH = {id(o): o.reach() for o in ALL if isinstance(o, Round)}
LEVEL = [o for o in INS if o.name in ('rim', 'stone') and o.t1 == RIM]


def open_(p):
    a = np.array(flat(p))
    lo, hi = p.reshape(-1, 3).min(0), p.reshape(-1, 3).max(0)
    here = lambda o: id(o) not in REACH or ((REACH[id(o)][0] <= hi) & (REACH[id(o)][1] >= lo)).all()
    for o in OUTS:
        if here(o):
            a |= o.within(p)
    for o in INS:
        if here(o):
            a &= ~o.within(p)
    return a


def ends(x, y, z):
    """where ww_lower_c begins"""
    return x < WEST


def sorted_cells():
    return lin.sort_cells(OUTS + INS, flat, LO, HI)


def shell():
    n = HI - LO
    CUTS, inside = sorted_cells()
    CUT.update({c: 'stone' for c in sorted(CUTS)})
    for x in range(CX - 2, CX + 2):                            # the lamp's whole under side is one picture
        for z in range(CZ - 2, CZ + 2):
            CUT.setdefault((x, DISC[1], z), 'lamp')
    CUT.update({(x, y, 200 if n[2] > 0 else 207): 'stone' for p, n, half, _, y in TROUGHS for x in range(p[0] - half, p[0] + half)})      # they fill whole cells, but look like parts
    g = np.stack(np.meshgrid(*[np.arange(a, b) + .5 for a, b in zip(LO, HI)], indexing='ij'), -1)
    M = np.full(tuple(n * 2), WALL, np.int8)
    room = np.zeros(n, bool)
    room[tuple((np.array(sorted(inside)) - LO).T)] = True
    M[room.repeat(2, 0).repeat(2, 1).repeat(2, 2)] = AIR
    seen_ = room.copy()
    seen_[tuple((np.array(sorted(CUT)) - LO).T)] = True
    near = np.sqrt((np.mgrid[-2:3, -2:3, -2:3] ** 2).sum(0)) < 2.3        # two blocks thick
    hull = ndimage.binary_dilation(seen_, near) & ~ends(g[..., 0], g[..., 1], g[..., 2])
    _, P, _, _, _ = check_building.load(SBLD + 'ww_lower_c.nbt')          # that is there first
    P = P + np.array(json.load(open(SBLD + 'ww_lower_c_mechs.json', encoding='utf-8'))['origin_mod_y100']) - LO
    P = P[((P >= 0) & (P < n)).all(1)]
    log['cells ww_lower_c has already'] = int((hull & seen_)[tuple(P.T)].sum())
    hull[tuple(P.T)] = False
    TAKEN.update(map(tuple, (P + LO).tolist()))
    for c in [c for c in CUT if c in TAKEN or ends(*(np.array(c) + .5))]:
        del CUT[c]
    return M, hull


def build_floors():
    old = [WALL, STONE, DUSK]
    paint(FLOOR, (WEST, CX + R + 1, 67, 69, 195, 213), lambda x, y, z: (off(x, z) > POOL_R - .5) & ((x < CX) | (off(x, z) < R + 1)), over=old)
    paint(STONE, (CX - 7, CX + 7, 65, 67, CZ - 7, CZ + 7), over=old)
    paint(SAND, (BACK - 1, CX + TANK_R + 1, 70, 71, CZ - TANK_R - 1, CZ + TANK_R + 1), lambda x, y, z: tank(x, 71.5, z), over=old)


# --- what the parts show ---

GLOW = '!minecraft:block/ochre_froglight_side'
SEA_BLUE = '!minecraft:block/light_blue_concrete_powder'            # what one sees through the water
BARK, BLUE, PINK = '!mcslime:block/pogofruit_log', '!minecraft:block/light_blue_wool', '!mcslime:block/labyrinth_coral_block'


def sheet(c, way):
    x, y, z = c[0] + .5, c[1], c[2] + .5
    if over_trough(c):
        return 'sr2_sand' if way == 'up' else 'labyrinth_stone_brick'
    if way == 'up':
        column = any(np.hypot(x - a, z - b) < 2 for a, b in COLUMNS)
        return 'sr2_sand' if y == 70 and off(x, z) > R - .8 and not column else 'labyrinth_stone_brick' if column or off(x, z) < R + 1 else 'labyrinth_wine_brick'
    if y == DISC[1] and off(x, z) < DISC[0] + 1:
        return GLOW[1:]
    return 'labyrinth_pale_brick'


def lit(els):
    return any(f['texture'] == GLOW for e in els for f in e['faces'].values())


def over_trough(c):
    return c[1] in (70, 72) and c[2] in (200, 207) and any(p[0] - half <= c[0] < p[0] + half for p, _, half, _, _ in TROUGHS)


def pane_cells():
    """what the glass takes of each cell it is in"""
    for y in range(GLASS0, GLASS1):
        for x in range(CORNER, CX + R + 1):
            for z in range(CZ - R - 1, CZ + R + 1):
                g = np.array((x, y, z)) + QUARTERS
                if x < CX:
                    hit = (z == CZ - R - 1) & (g[:, 2] > CZ - R - .25) | (z == CZ + R) & (g[:, 2] < CZ + R + .25)
                else:
                    hit = np.abs(off(g[:, 0], g[:, 2]) - R - .03) < .17
                if hit.any():
                    c = (x, y, z)
                    CUT.setdefault(c, 'leg')
                    ww.INSIDE.discard(c)
                    G.pop(c, None)
                    PANES[c] = sum(1 << int(j) for j in np.flatnonzero(hit))


def round_glass(L_):
    f = {'uv': [7, 7, 8, 8], 'texture': '#pane'}
    k = 26
    wide = int(np.ceil(2 * (R * 16 + 1) * np.tan(np.pi / k / 2)))
    for i in range(k):
        phi = np.pi * (i + .5) / k - np.pi / 2
        n = -np.array((np.cos(phi), 0, np.sin(phi)))
        Q = np.stack([np.cross((0, 1., 0), n), (0, 1., 0), n], 1)
        for y in range(GLASS0, GLASS1):
            m = np.array((CX * 16, y * 16 + 8, CZ * 16)) - n * (R * 16 + .5)
            L_.box(m, Q, (wide, 16, 1), {'north': f, 'south': f}, m)


def tank_wall(L_):
    """the round wall behind the water, plain blue as SR2's"""
    k = 48
    wide = int(np.ceil(2 * TANK_R * 16 * np.tan(np.pi / k / 2)))
    for i in range(k):
        phi = np.pi * (i + .5) / k - np.pi / 2
        n = -np.array((np.cos(phi), 0, np.sin(phi)))
        Q = np.stack([np.cross((0, 1., 0), n), (0, 1., 0), n], 1)
        for y in range(GLASS0, GLASS1):
            m = np.array((CX * 16, y * 16 + 8, CZ * 16)) - n * TANK_R * 16
            L_.box(m - n * 1.5, Q, (wide, 16, 3), {'south': {'uv': [0, 0, 16, 16], 'texture': SEA_BLUE}}, m - n * .6)


def bar(L_, a, b, n, high, deep, front):
    """as ww_lower_c_70.bar, but its pieces in one line: with a step there one sees through its joints from close by"""
    a, b, n = np.array(a, float), np.array(b, float), np.array(n, float)
    long, w = np.linalg.norm(b - a) * 16, lin.norm(b - a)
    out = np.cross(n, w) * np.sign(np.cross(n, w)[1])
    for i in range(int(np.ceil(long / 16 - .02))):
        size = 16 if (i + 1) * 16 <= long + .3 else int(np.ceil(long - i * 16))
        if size > 0:
            steel_box(L_, a * 16 + w * (i * 16 + size / 2) + n * (front - deep / 2), n, out, (size, high, deep))


def round_bar(L_, c, r, a0, a1, y, inward, high=6, deep=4, k=None):
    """a steel strip along an upright round wall: a0, a1 in degrees from +x to +z; inward: the wall is hollow"""
    k = k or max(1, int(np.ceil(np.radians(abs(a1 - a0)) * r - .02)))
    for i in range(k):
        phi = np.radians(a0 + (a1 - a0) * (i + .5) / k)
        n = np.array((np.cos(phi), 0, np.sin(phi))) * (-1 if inward else 1)
        size = int(np.ceil(2 * (r * 16 + (0 if inward else deep)) * np.tan(np.radians(abs(a1 - a0)) / k / 2)))
        m = np.array((c[0] * 16, y * 16, c[1] * 16)) + r * 16 * np.array((np.cos(phi), 0, np.sin(phi))) + n * (deep / 2 - .5 - i % 2)
        steel_box(L_, m, n, np.array((0, 1., 0)), (size, high - i % 2 * 2, deep))


def post(L_, x, z, n, y0, y1, wide=6, deep=4, front=5):
    """an upright steel strip before a wall that looks along n"""
    n = np.array(n, float)
    k = 0 if abs(n[0]) > .5 else 2                             # it looks along x or z
    size = (deep, wide) if k == 0 else (wide, deep)
    tone = {f: '#steel_' + ('mid' if lin.WAY[f][k] == n[k] else 'dark') for f in ('west', 'east', 'north', 'south') if lin.WAY[f][k] != -n[k]}
    y = y0
    while y < y1 - .01:
        high = min(1, y1 - y)
        last = {'up': '#steel_light'} if y + high > y1 - .01 and y1 != SPRING else {}      # its lower end stands on something, the ribs' upper ones are under the arc
        m = np.array((x * 16, (y + high / 2) * 16, z * 16)) + n * (front - deep / 2)
        L_.box(m, np.eye(3), (size[0], int(round(high * 16)), size[1]), {f: {'uv': [4, 4, 5, 5], 'texture': c} for f, c in {**tone, **last}.items()}, m)
        y += high


def log_(L_, a, b, r):
    """a sunken trunk, twelve sides"""
    a, b = np.array(a, float), np.array(b, float)
    long = np.linalg.norm(b - a)
    u = (b - a) / long
    side = np.cross(u, (0, 1., 0))
    side /= np.linalg.norm(side)
    up = np.cross(side, u)
    high = int(np.ceil(2 * r * 16 * np.tan(np.radians(15))))
    for j in range(int(np.ceil(long))):
        size = 16 if j + 1 <= long else int(np.ceil((long - j) * 16))
        for i in range(12):
            phi = np.radians(30 * i + 15)
            n = np.cos(phi) * side + np.sin(phi) * up
            Q = np.stack([np.cross(np.cross(n, u), n), np.cross(n, u), n], 1)
            m = a * 16 + u * (j * 16 + size / 2) + n * (r * 16 - 1.5 - i % 2 * .25 - j % 2 * .12)
            v = (i * 5 + j * 3) % (16 - high)
            L_.box(m, Q, (size, high, 3), {'south': {'uv': [v, 0, v + high, size], 'texture': BARK, 'rotation': 90}}, m)
    for end, way in ((a, -u), (b, u)):                       # its cut ends
        Q = np.stack([np.cross((0, 1., 0), way), np.cross(way, np.cross((0, 1., 0), way)), way], 1)
        for turn in range(3):
            T = lin.about('z', 30 * turn)
            q = int(2 * r * 16 * np.cos(np.radians(15)) / np.sqrt(2))
            L_.box(end * 16 - way * (1.5 + turn * .2), Q @ T, (q, q, 1), {'south': {'uv': [0, 0, 16, 16], 'texture': '!mcslime:block/pogofruit_log_top'}}, end * 16 - way * 2)


def cup(L_, p, axis, size, picture):
    """one tube of SR2's popping corals: a box with a dark mouth. p: its middle, blocks; axis: where it opens; size: wide, high px"""
    c = tuple(int(v) for v in np.floor(p))
    if c not in L_.els:
        L_.lost.append(c)
        return
    axis = lin.norm(axis)
    side = lin.norm(np.cross(axis, (.31, .2, .93)))
    Q = np.stack([side, axis, np.cross(side, axis)], 1)
    a = [round(v, 3) + 0.0 for v in lin.euler(Q)]
    wide, high = size
    lo = np.round((np.array(p) - c) * 16 - np.array((wide, high, wide)) / 2)
    o = [float(v) for v in lo + np.array((wide, high, wide)) / 2]
    turn = {'origin': o, 'x': a[0], 'y': a[1], 'z': a[2]}
    u = {'uv': [2, 2, 2 + wide, 2 + high], 'texture': picture}
    L_.els[c].append({'from': [float(v) for v in lo], 'to': [float(v) for v in lo + (wide, high, wide)], 'rotation': turn, 'shade_direction_override': 'up',
                      'faces': {**{f: dict(u) for f in ('north', 'south', 'east', 'west')}, 'up': {'uv': [2, 2, 2 + wide, 2 + wide], 'texture': picture}}})
    L_.els[c].append({'from': [float(lo[0] + 1), float(lo[1] + high), float(lo[2] + 1)], 'to': [float(lo[0] + wide - 1), float(lo[1] + high + 1), float(lo[2] + wide - 1)], 'rotation': turn, 'shade_direction_override': 'up',
                      'faces': {**{f: {'uv': [3, 3, 1 + wide, 4], 'texture': picture} for f in ('north', 'south', 'east', 'west')}, 'up': {'uv': [6, 6, 10, 10], 'texture': '!minecraft:block/cyan_wool' if picture == BLUE else '!minecraft:block/crimson_planks'}}})


def pops(L_):
    """SR2's clusters of tubes: blue ones climbing the glass, pink ones by the pool and over the door"""
    rnd = random.Random(7)
    at = lambda deg, y, d: np.array((CX + (R - d) * np.cos(np.radians(deg)), y, CZ + (R - d) * np.sin(np.radians(deg))))
    inward = lambda deg: -np.array((np.cos(np.radians(deg)), 0, np.sin(np.radians(deg))))
    line = [(-78 + 50 * t + 14 * np.sin(np.pi * t), 69.7 + 7.4 * t ** 1.6) for t in np.linspace(0, 1, 30)]        # up the north-east glass, as in SR2's picture
    for i, (deg, y) in enumerate(line):
        for k in range(2 if i % 3 else 3):
            d, h = deg + rnd.uniform(-5, 5), y + rnd.uniform(-.45, .45)
            cup(L_, at(d, max(h, 69.8), .3), inward(d) + np.array((0, rnd.uniform(-.3, .8), 0)), (rnd.choice((6, 7, 8)), rnd.choice((7, 8, 9))), BLUE)
    for i in range(14):                                       # pink ones on the rim in the south-east
        d = rnd.uniform(28, 52)
        cup(L_, at(d, 69.75 + rnd.random() * .4, rnd.uniform(.5, 2)), (rnd.uniform(-.4, .4), 1, rnd.uniform(-.4, .4)), (rnd.choice((6, 7, 8)), rnd.choice((7, 9))), PINK)
    for mid, picture, n in (((BACK + .3, 76.6, 201.6), PINK, 12), ((BACK + .3, 76.4, 206.6), BLUE, 9), ((BACK + .3, 70.4, 208.3), PINK, 8), ((BACK + .3, 70.3, 199.8), BLUE, 6)):
        for i in range(n):
            q = np.array(mid) + (0, rnd.uniform(-.5, .5), rnd.uniform(-.9, .9))
            cup(L_, q, (1, rnd.uniform(-.3, .5), rnd.uniform(-.5, .5)), (rnd.choice((6, 7, 8)), rnd.choice((7, 8, 9))), picture)


def steelwork(L_):
    e, n, s = np.array((1., 0, 0)), np.array((0, 0, 1.)), np.array((0, 0, -1.))
    for a, b in RIBS:                                         # the ribs' edges
        for x, way in ((a, -1), (b, 1)):
            if x == WEST:
                continue
            arc(L_, (x, SPRING, AXIS), n, e * way, 3.35, 6, 4, 5, 0, 180)
            for z in (AXIS - 3.35, AXIS + 3.35):
                post(L_, x, z, e * way, FLOOR_Y, SPRING)
    for a, b in ((-40, -28), (-26, -14)):                     # along the corridor: at the foot, in the vault
        bar(L_, (a, 69.25, 200), (b, 69.25, 200), n, 6, 4, 3)
        bar(L_, (b, 69.25, 208), (a, 69.25, 208), s, 6, 4, 3)
        for way in (-1, 1):
            c, q = np.cos(np.radians(33.75)), np.sin(np.radians(33.75))
            p = [(x, SPRING + 4 * q, AXIS + way * 4 * c) for x in (a, b)]
            bar(L_, *(p if way < 0 else p[::-1]), np.array((0, -q, -way * c)), 6, 4, 3)
    for x in (-38.2, -33.8, -33.2, -28.8, -25.2, -20.8, -19.2, -14.8):      # upright, beside the planters
        for z, way in ((200, n), (208, s)):
            post(L_, x, z, way, 69.5, 74, 4, 4, 3)
    # the hall: under and over the glass
    for y in (70.875, 78 - .1875):
        round_bar(L_, (CX, CZ), R, -90, 90, y, True, 8, 5)
        bar(L_, (CORNER, y, CZ - R), (CX, y, CZ - R), n, 8, 5, 4)
        bar(L_, (CX, y, CZ + R), (CORNER, y, CZ + R), s, 8, 5, 4)
        round_bar(L_, (CORNER, 200), CORNER_R, 180, 270, y, True, 8, 5)
        round_bar(L_, (CORNER, 208), CORNER_R, 90, 180, y, True, 8, 5)
    for z, way in ((CZ - R, n), (CZ + R, s)):                # where the glass begins
        post(L_, CORNER + .2, z, way, 71, 77.75, 6, 5, 4)
    for y in (78.125, 79.75):
        round_bar(L_, (CX, CZ), DRUM, 0, 360, y, True, 8, 5)
    round_bar(L_, (CX, CZ), POOL_R, 0, 360, 69.1875, True, 6, 3)
    for x, z in COLUMNS:
        for y, r in ((71.2, .8), (76.8, .8), (69.8, 1.5)):
            if r < 1:
                round_bar(L_, (x, z), r, 0, 360, y, False, 6, 3, 12)
    # under the dome: four ribs, a ring, the lamp's edge
    for i in range(4):
        side = np.array((np.cos(np.pi / 4 + i * np.pi / 2), 0, np.sin(np.pi / 4 + i * np.pi / 2)))
        across = np.cross((0, 1., 0), side)
        k = 9
        for j in range(k):
            phi = np.radians(2 + 72 * (j + .5) / k)
            out = np.cos(phi) * side + np.array((0, np.sin(phi), 0))
            steel_box(L_, np.array((CX, DOME_Y, CZ)) * 16. + out * (DRUM * 16 - 2 + j % 2), -out, across, (int(np.ceil(DRUM * 16 * np.radians(72 / k))) + 1, 8, 6))
    round_bar(L_, (CX, CZ), 3.9, 0, 360, 85.5, True, 6, 5)
    round_bar(L_, (CX, CZ), DISC[0], 0, 360, DISC[1] + .0625, False, 6, 3, 16)


def railings(L_):
    """SR2's railing: a thick rail on short feet, round openings between them"""
    r0, r1, top = RAIL
    mid = (r0 + r1) / 2 * 16
    stone = lambda n, seed: (lambda q: {'uv': lin.uv8(q[0]), 'texture': f'#stone{q[1]}@{lin.light(n)}'})(lin.brick('stone', 16, seed))
    def face(n, seed, wide, high):
        f = stone(n, seed)
        u, v = f['uv'][:2]
        return {**f, 'uv': [u, v, round(u + wide / 8, 4), round(v + high / 8, 4)]}
    for a, b in RAILS:
        k = 7
        for i in range(k * 2 + 1):
            foot = i % 2 == 0                                  # a foot under every joint
            phi = np.radians(a + (b - a) * i / k / 2)
            out = np.array((np.cos(phi), 0, np.sin(phi)))
            p = np.array((CX, 0, CZ)) + out * mid / 16
            if any(np.hypot(p[0] - x, p[2] - z) < (1.35 if foot else 1.1) for x, z in COLUMNS):
                continue
            Q = np.stack([np.cross((0, 1., 0), out), (0, 1., 0), out], 1)
            wide, high, deep = (6, 6, 12) if foot else (int(np.ceil(2 * (r1 * 16) * np.tan(np.radians((b - a) / k / 2)))), 10 - i // 2 % 2, 16)
            y0 = RIM * 16 if foot else RIM * 16 + 6
            m = np.array((p[0] * 16, y0 + high / 2, p[2] * 16))
            f = {'south': face(out, i, wide, high), 'north': face(-out, i + 3, wide, high), **{s: face(Q @ lin.WAY[s], i, deep, high) for s in ('east', 'west')}}
            if not foot:
                f |= {'up': face((0, 1, 0), i, wide, deep), 'down': face((0, -1, 0), i, wide, deep)}
            L_.box(m, Q, (wide, high, deep), f, m, 0)
    x, z0, z1, h = STAIR                                       # what is left between the upper step and the round rim
    for z in range(z0, z1):
        L_.els[x + 2, FLOOR_Y, z].append({'from': [0, 0, 0], 'to': [5, h[1], 16], 'faces': {'up': {'uv': [0, 0, 5, 16], 'texture': '!mcslime:block/labyrinth_stone_brick'}}})


def steps():
    """SR2's small steps up to the rim"""
    x, z0, z1, h = STAIR
    for i, high in enumerate(h):
        q = {f: {'uv': [0, 0, 16, 16] if f == 'up' else [0, 16 - high, 16, 16], 'texture': '!mcslime:block/labyrinth_stone_brick', **({'cullface': 'down'} if f == 'down' else {})} for f in ('up', 'north', 'south', 'west', 'east')}
        low = {f: dict(q[f]) for f in q}
        for z in range(z0, z1):
            p = (x + i, FLOOR_Y, z)
            G[p] = lin.part([{'from': [0, 0, 0], 'to': [16, high, 16], 'faces': low}], sum(1 << j for j in range(64) if j // 4 % 4 < 1))
            ww.INSIDE.discard(p)


def level_tops(L_):
    """the tops of what is half a block high"""
    g = (np.arange(16) + .5) / 16
    for c in sorted(CUT):
        if c[1] != FLOOR_Y:
            continue
        p = np.zeros((16, 16, 3))
        p[..., 0], p[..., 1], p[..., 2] = c[0] + g[None], RIM - .03, c[2] + g[:, None]
        low_ = np.zeros((16, 16), bool)
        for o in LEVEL:
            low_ |= o.within(p)
        for o in by('column'):
            low_ &= ~o.within(p)
        for z0, z1, x0, x1 in lin.strips(low_):
            L_.els[c].append({'from': [x0, 0, z0], 'to': [x1, 8, z1], 'faces': {'up': {'uv': [x0, z0, x1, z1], 'texture': '!mcslime:block/labyrinth_stone_brick'}}})


def linings():
    """twice: what stands out into cells no curve cuts gets those cells too"""
    pane_cells()
    lost = lay(False)
    more = {c for c in lost if c not in CUT and (c not in G or G[c] == WATER or 'minecraft:light[' in G[c]) and c not in MECH and (c in ww.INSIDE or G.get(c) == WATER or any(add(c, d) in ww.INSIDE for d in SIX)) and c not in TAKEN and not ends(*(np.array(c) + .5))}
    ww.INSIDE.difference_update(more)
    for c in more:
        G.pop(c, None)
    CUT.update({c: 'leg' for c in more})
    lost = lay(True)
    print('cells more for what stands out:', len(more), 'no cell:', len({c for c in lost if c not in CUT}), sorted({(c, G.get(c, 'inside' if c in ww.INSIDE else None)) for c in lost if c not in CUT}, key=str)[:20], 'no place in one:', sorted({c for c in lost if c in CUT})[:20])


def lay(last):
    faces = []
    for o in by('rib'):
        for t in {int(o.t0), int(o.t1) - 1}:
            faces += [(o, *v) for v in upright(o, o.t0, o.t1, FLOOR_Y, t)]
    L_ = lin.Lining(set(CUT))
    L_.loose = .3
    hid = lambda o_, q: any(b is not o_ and b.name != 'log' and b.within(np.array((q[0], (o_.t0 + o_.t1) / 2, q[2])), .02) for b in INS)
    for o in ALL:
        if isinstance(o, Round) and o.name not in ('log', 'rim', 'tank', 'rail'):
            L_.pieces(o, hid if o.solid == 'in' else None)
        elif isinstance(o, Dome):
            L_.dome(o)
    rim = by('rim')[0]                                        # its outside is seen in the west only, its inside goes round the pool
    west = Round('rim', rim.at, UP, 'y', R, FLOOR_Y, RIM, rim.step, 'stone', half=False, solid='in', long=1, when=lambda x, y, z: x < CX)
    L_.pieces(west, lambda o_, q: any(b.name == 'column' and b.within(np.array((q[0], 69.25, q[2])), .02) for b in INS))
    L_.pieces(Round('rim', rim.at, UP, 'y', POOL_R, FLOOR_Y, RIM, step_of(POOL_R), 'stone', half=False, long=1))
    seen_ = set()
    for o, c, inner, y in faces:
        if (c, inner) not in seen_:
            seen_.add((c, inner))
            L_.jamb(c, inner, y, o.stone, o.tone)
    for o in by('rib'):
        for t, way in ((o.t0, -1), (o.t1, 1)):
            L_.frame(o, t, way)
            legs(L_, o, t, way, FLOOR_Y)
    steelwork(L_)
    pane(L_, (CORNER, 0, CZ - R), (CX, 0, CZ - R), GLASS0, GLASS1, (0, 0, 1), 0)
    pane(L_, (CX, 0, CZ + R), (CORNER, 0, CZ + R), GLASS0, GLASS1, (0, 0, -1), 0)
    round_glass(L_)
    railings(L_)
    tank_wall(L_)
    for q in LOGS:
        log_(L_, *q)
    for p, n, half, deep, y in TROUGHS:
        trough(L_, p, n, half, deep, y, green='!mcslime:block/labyrinth_stone_brick', rim='!mcslime:block/labyrinth_steel')
        for i in range(half * 2):
            q = np.array((p[0] - half + i + .5, y + 1.5, p[2] + n[2] * .55))
            c = tuple(int(v) for v in np.floor(q))
            k = (i + p[0] + y) % 3
            for c_, picture, move in ((c, 'labyrinth_coral' if y == 70 and k else 'labyrinth_coral_fan', q),) + (((c[0], y, p[2] + (1 if n[2] > 0 else -2)), 'labyrinth_hanging_kelp', (q[0], y + .5, p[2] + n[2] * 1.35)),) * (y == 72 and k != 1):
                if c_ in L_.els:
                    L_.cross(c_, 'mcslime:block/' + picture, np.round((np.array(move) - np.array(c_) - .5) * 16))
                elif not last:
                    L_.lost.append(c_)
    pops(L_)
    if not last:
        return L_.lost
    L_.lids(open_, sheet)
    level_tops(L_)
    stone = sorted(CUT)                                       # the parts' numbers go by it
    bits = lin.solid_bits(stone, open_)
    whole = (1 << 64) - 1
    for c in stone:
        if c in PANES:
            bits[c] = PANES[c]
        q = np.array(c) + QUARTERS
        wet = tank(q[:, 0], q[:, 1], q[:, 2]).any() or c[1] < FLOOR_Y and (off(q[:, 0], q[:, 2]) < POOL_R).any()
        G[c] = lin.part(L_.els[c], bits[c], 'glass' if c in PANES else 'lamp' if lit(L_.els[c]) else 'wet' if wet and bits[c] != whole else 'stone')
        log['cells of round lining'] += 1
        log['of them with nothing drawn'] += not L_.els[c]
    return L_.lost


def recolour():
    """a dark foot under the corridor's walls and the glass; SR2's lilac between the corridor's ribs"""
    blue = lin.part([{'from': [0, 0, 0], 'to': [16, 16, 16], 'shade_direction_override': 'up', 'faces': {f: {'uv': [0, 0, 16, 16], 'texture': SEA_BLUE, 'cullface': f} for f in lin.WAY}}], (1 << 64) - 1)
    for p, s in list(G.items()):
        x, y, z = p
        if s == KIND[SAND] and z in (CZ - R - 1, CZ + R) and CORNER <= x < CX:       # the hall's wall under the glass
            G[p] = KIND[STONE]
        if s == KIND[WALL]:
            if any(tank(*(np.array(add(p, d)) + .5)) for d in SIX):
                G[p] = blue
                continue
            if y < 71 and x < BACK + 1 and y < 70 or x >= BACK and y < GLASS0:
                G[p] = KIND[STONE]
            elif x < BACK - 2 and 70 <= y < 73 and not any(a <= x < b for a, b in RIBS):
                G[p] = KIND[LILAC]


# --- water, furniture, plants ---

def water():
    basin = {p for p in ww.INSIDE if p[1] < FLOOR_Y}
    behind = {p for p in ww.INSIDE if tank(*(np.array(p) + .5))}
    for name, cells in (('噴泉池', basin), ('水族箱', behind)):
        for p in cells:
            if p not in G:
                G[p] = WATER
        POOLS[name] = cells
    ww.INSIDE.difference_update(basin | behind)


def tank_life(cells):
    """sand heaps, SR2's big corals, small ones"""
    rnd = random.Random(11)
    sand = lambda x, z, r, h: [(a, 71 + k, b) for a in range(int(x - r) - 1, int(x + r) + 2) for b in range(int(z - r) - 1, int(z + r) + 2) for k in range(h) if np.hypot(a + .5 - x, b + .5 - z) < r * (1 - k * .45)]
    free = lambda p: p in cells and G.get(p) == WATER and p not in CUT
    for a in ((-6, 190.5, 2.4, 1), (4, 191, 3, 2), (11, 197, 2.6, 1), (12.2, 205, 2.6, 2), (10.5, 212, 2.4, 1), (3, 217.2, 3, 2), (-7, 216.8, 2.6, 1)):
        for p in sand(*a):
            if free(p):
                G[p] = KIND[SAND]
    ground = lambda x, z: next((y for y in range(71, 76) if free((x, y, z))), None)
    big = ((-9, 191, 3), (-3, 190, 4), (7, 191, 3), (12, 201, 4), (11, 209, 3), (7, 214, 4), (0, 217, 3), (-3, 213, 2), (-10, 213, 3))
    for x, z, h in big:                                       # a stalk with a broad head
        y = ground(x, z)
        if y is None:
            log['no room: big coral'] += 1
            continue
        for k in range(h):
            if free((x, y + k, z)):
                G[x, y + k, z] = L + 'coral_block'
        for a, b in ((0, 0), *FLAT, *(((1, 1), (-1, 1), (1, -1), (-1, -1)) if h > 3 else ())):
            for up in (0, 1):
                p = (x + a, y + h - 1 + up, z + b)
                if free(p):
                    G[p] = L + ('coral_block' if not up else rnd.choice(('coral', 'coral_fan', 'anemone')) + '[waterlogged=true]')
        log['big corals'] += 1
    for x, y, z in sorted(cells):
        p = (x, y, z)
        if free(p) and G.get((x, y - 1, z)) == KIND[SAND] and rnd.random() < .2:
            G[p] = L + rnd.choice(('coral', 'coral_fan', 'anemone', 'coral_fan')) + '[waterlogged=true]'
            log['small corals'] += 1
    for x, y, z in sorted(cells):
        if x % 4 == 0 and z % 4 == 0 and y in (73, 76) and free((x, y, z)):
            G[x, y, z] = 'minecraft:light[level=15,waterlogged=true]'


def drifts():
    """SR2's sand all along the corridor, half a block high against the walls"""
    for a in ((-38, 202, 3.2, 69), (-33, 206, 3.4, 69), (-29, 201.5, 2.8, 69), (-24, 205.5, 3.2, 69), (-18, 202, 3.2, 69), (-15, 206, 2.6, 69), (-10.5, 204, 2.2, 69), (-9, 199, 2, 69), (-9, 209, 2, 69)):
        ww.sand(*a)
    half = [{'from': [0, 0, 0], 'to': [16, 8, 16], 'faces': {f: {'uv': [0, 0, 16, 16] if f == 'up' else [0, 8, 16, 16], 'texture': '!mcslime:block/sr2_sand', **({'cullface': 'down'} if f == 'down' else {})} for f in ('up', 'north', 'south', 'west', 'east')}}]
    for x in range(-40, -12):
        for z in (201, 202, 205, 206):
            p = (x, FLOOR_Y, z)
            edge = z in (201, 206)
            if p in ww.INSIDE and p not in G and p not in CUT and G.get((x, 68, z)) in (KIND[SAND], KIND[FLOOR]) and np.sin(x * .9 + z) + .5 * np.sin(x * 2.3) > (.1 if edge else 1.05):
                G[p] = lin.part(half, sum(1 << j for j in range(64) if j // 4 % 4 < 2))
                G[x, 68, z] = KIND[SAND]
                log['half sand'] += 1


def hang(x, z, y):
    """a hanging lamp under a curve too"""
    ww.lamp('hanging_lamp', x, y, z, 0, 2)
    top = next(h for h in range(y + 2, HI[1]) if (x, h, z) in G or (x, h, z) in CUT)
    for h in range(y + 2, top):
        G[x, h, z] = f'{L}lamp_chain[piece={"cap" if h == top - 1 else "rod" if (top - h) % 2 else "joint"}]'


def lamps():
    for a, b, y in ((4.5, -3.5, 74), (3.5, 4.5, 75), (-3.5, 4.5, 74), (-3.5, -4.5, 75), (-5.5, 1.5, 77)):
        hang(int(np.floor(CX + a)), int(np.floor(CZ + b)), y)
    for x in (-21, -20):
        for z, side in ((200, 'south'), (207, 'north')):
            if x == -20:
                ww.capsule(x, 71, z, side) if (x, 71, z) in ww.INSIDE and (x, 71, z) not in CUT else None
    for x, z, rot in ((-34, 201, ww.SOUTH), (-34, 206, ww.NORTH), (-11, 201, ww.SOUTH), (-11, 206, ww.NORTH)):
        ww.lamp('niche_lamp', x, FLOOR_Y, z, rot, 3)


def plants():
    big = lambda i: L + ('broad_grass' if i % 3 else 'bud_grass')
    for i, q in enumerate(((-39, 69, 201), (-37, 69, 206), (-30, 69, 201), (-29, 69, 206), (-25, 69, 206), (-24, 69, 201), (-17, 69, 206), (-16, 69, 201), (-10, 69, 199), (-10, 69, 208), (-8, 69, 198), (-8, 69, 210))):
        put(q, big(i), 2, note='seaweed')
    for a in (('_group', -36, 69, 201), ('', -30, 69, 206), ('_group', -23, 69, 205), ('', -18, 69, 201)):
        st.boulder(*a)
    for q in ((-9, 69, 198), (-9, 69, 210)):                  # stand-in for SR2's glowing finger corals at the hall's corners
        c = put(q, L + 'coral_block', 2, note='glowing corals')
        if c:
            G[add(c, (0, 1, 0))] = L + 'coral_fan[waterlogged=false]'
            for a, b in FLAT:
                p = add(c, (a, 0, b))
                if ww.free(p):
                    G[p] = 'minecraft:light[level=12,waterlogged=false]'
                    break


SANDFALLS = [('流沙 1', (-29, 202), 'west', False), ('流沙 2', (-25.2, 206.2), 'east', False), ('流沙 3', (-21.4, 201.6), 'south', False), ('流沙 4', (-22.6, 205.7), 'north', True),
             ('流沙 5', (-34.1, 207.3), 'north', False)]      # in the corridor, where SR2's land, .75 farther north as the whole building; which way they bow; which one is thin
SANDS = []


def sandfalls():
    sand, runs = ww_stream.lay('sand', SANDFALLS, {p for p in ww.INSIDE if p not in G and p not in CUT})
    G.update(sand)
    SANDS.extend(runs)
    log['cells of falling sand'] += len(sand)
    for name, (x, z), way, thin in SANDFALLS:
        ww.sand(x, z, 1.4, 69)


def light():
    for x, y, z in sorted(ww.INSIDE):
        if (x + y // 3 % 2 * 2) % 4 == 0 and (z + y // 3 % 2 * 2) % 4 == 1 and y in (71, 74, 77, 80, 83) and (x, y, z) not in G and (x, y, z) not in CUT:
            G[x, y, z] = 'minecraft:light[level=15,waterlogged=false]'
            log['unseen lights'] += 1


def furnish():
    ww.INSIDE.difference_update(G)
    water()
    tank_life(POOLS['水族箱'])
    ww.KEEP.update((x, y, z) for x in range(WEST, -7) for y in range(69, 74) for z in (203, 204))      # the way in stays clear
    lamps()
    steps()
    drifts()
    plants()
    sandfalls()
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
    pools = []
    for name, cells in POOLS.items():
        for y in sorted({p[1] for p in cells}):
            c = {p for p in cells if p[1] == y}
            rim = {add(p, (a, 0, b)) for p in c for a, b in FLAT} - c
            pools.append({'name': f'{name} y{y}', 'surface_y': round(y + .89, 2), 'rim_top_y': min([y + (2 if add(q, (0, 1, 0)) in G else 1) for q in rim]), 'cells_mod': [list(p) for p in sorted(c)]})
    num = lambda v: [round(float(x), 6) for x in v]
    rounds = [(o, seen(o)) for o in ALL if isinstance(o, Round) and o.name not in ('log', 'rail')]
    doc = {'building': 'ww_steel', 'sr2_cell': 'zoneLabStrandEntranceMain_B/cellWaterworks_SanctuaryOfSteel', 'origin_mod_y100': [int(v) for v in lo], 'size': [int(v) for v in size], 'scale': .7,
           'scale_note': '使用者：「70%」。x = 0.7(SR2x-1378)，y = 100+0.7(SR2y-73)，z = 20-0.7(SR2z+1059)；放進地圖的位置還沒決定。中線放在 z 204（SR2 是 204.75），對準 4c 的不穩定牆。',
           'build_steps': ['python -I scripts/sr2/ww_steel_70.py（要先有 ww_lower_c.nbt）'],
           'joins': '西端（x -42）接 ww_lower_c 的不穩定牆 3，牆洞 x -44、y 69..74、z 201..206。頂在 y 90 以下。',
           'note': '結構座標 = mod − origin。這棟沒有機關；水族箱裡的水是封住的，碰不到。SR2 這間沒有錄影，照模型做。',
           'rounds': [{'name': o.name, 'at': num(o.at), 'along': num(o.u), 'run': o.run, 'r': o.r, 't': [o.t0, o.t1], 'half': o.half, 'leg': o.leg or o.r, 'solid': o.solid, 'clip': [[num(n), round(float(c), 6)] for n, c in o.clip], 'seen': v} for o, v in rounds],
           'mechs': [], 'falls': [], 'sand_falls': SANDS, 'falls_note': 'columns_mod 是 [x, z, 最低 y, 最高 y]。已經在 nbt 裡（labyrinth_sand_stream），只是外觀，不是真的沙。from_sr2 是離 SR2 落點幾格。', 'pools': pools, 'pools_note': '水只准在 cells_mod 這些格子（check_building.py 會查）。',
           'stand_ins': ['水族箱裡的大珊瑚：粉紅珊瑚方塊', '發光指狀珊瑚：粉紅珊瑚方塊加隱形光源', '枯木：寶果樹皮'],
           'not_built': []}
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(doc, f, ensure_ascii=False, indent=1)
        f.write('\n')


def build(root=''):
    random.seed(31)
    lin.open_parts(root)
    st.M, hull = shell()
    build_floors()
    st.blocks(hull)
    n = HI - LO
    each = st.M.reshape(n[0], 2, n[1], 2, n[2], 2).transpose(0, 2, 4, 1, 3, 5).reshape(*n, 8)
    ww.INSIDE.update(tuple(p) for p in (np.argwhere((each == AIR).all(-1) & hull) + LO).tolist())
    for c in CUT:
        G.pop(c, None)
        ww.INSIDE.discard(c)
    recolour()
    furnish()
    linings()
    for c in POOLS.values():
        c -= {p for p in c if p in CUT or G.get(p) != WATER and 'waterlogged=true' not in G.get(p, '')}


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
