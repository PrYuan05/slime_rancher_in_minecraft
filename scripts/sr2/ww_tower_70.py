"""The Waterworks' main tower at 70%, to sr2_bld/ww_tower.nbt: a hall 80 by 71 and 87 high over an abyss, the square tower in its middle, the
hanging basins one climbs by, the round way out to the sky.

SR2's cellWaterworksTowerMain (zoneLabStrandEntranceMain_B); sizes measured in the model. Frame and helpers: ww_corridor_70.py and on.

  hall     x -75..5, z 248..319, its corners round (13); ceiling 138; under it an abyss as in ww_lower_b_70.py: sea to 46.9, bottom 42
  ledges   63 in the north (door 13 from lower tunnel C) and the west; 51 round the tower's foot; 84 in the south, with the room behind the
           unstable wall (door 15); 84 and 94 in the west, round: Batty's door (14) and over it the great geyser
  tower    x -51..-37, z 275..292, on three round steps to 56; open at 81..88 and 105..118, with swirl windows
  basins   on the tower: the west one at 105, the east ones at 81 and 91; hanging: x -17.5, z 283.5 at 86 and 106, small ones north and
           south of it, one at -54, 308; one at the south ledge
  ways     13 (z 247), the pavilion's (x -76, 75), 14 (x -76, 84), 15, 16: the round one in the east, 9 wide, to strand_hub_connection at x 13

No stairs lead up from 63: as in SR2 one flies. With the mod's jetpack of 12 blocks every floor and basin can be reached, also from the water.

Run from the root of the repo: python -I scripts/sr2/ww_tower_70.py [--out=<.nbt>] [--with-mechs=<.nbt>] [--root=<folder>] [--dry=1]
"""
import sys, os, json, random
from concurrent.futures import ProcessPoolExecutor
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage
import sr2_building, check_building
import ww_stones as stones
import ww_corridor_70 as ww
import ww_strand_70 as st
import ww_courtyard_70 as yard
import ww_lower_c_70 as low
import ww_lining as lin
from ww_lining import Round, Box
from ww_lower_c_70 import CUT, PANES, TAKEN, bar, arc, trough, legs, upright
from ww_corridor_70 import G, MECH, POOLS, L, WATER, FLAT, SIX, add, full, put, ivy, kelp, reef, log
from ww_strand_70 import paint, AIR, WALL, STONE, FLOOR, STEEL, SAND, ROCK, DUSK, LILAC
from ww_courtyard_70 import tree

KIND = st.KIND
SBLD = 'src/main/resources/data/mcslime/structure/sr2_bld/'
OUT = SBLD + 'ww_tower.nbt'
LO, HI = np.array((-82, 36, 243)), np.array((18, 142, 340))
st.LO, st.HI, ww.HI = LO, HI, HI
BOT, SEA, TOP = 42, 47, 138
ZM = 283.5                                                     # the middle line, tower and exit
UP = (0, 1, 0)
TIERS = ((42, 62, 'stone'), (62, 138, 'pale'))       # the hall's stone, from the dark up
CORNERS = [(-8, 261, 1, -1, 42), (-8, 306, 1, 1, 42), (-62, 261, -1, -1, 63), (-62, 306, -1, 1, 84)]      # x, z, the way it lies, from
# what stands in the hall, sides along the axes
LEDGES = [(-65, -40, 42, 51, 257, 292), (-75, -40, 42, 63, 248, 257), (-75, -65, 42, 63, 248, 306), (-75, -19, 42, 84, 308, 319), (-75, -62, 42, 84, 306, 319)]
STEPS = [(10, 42, 52), (8, 52, 54), (6, 54, 56)]               # the tower's foot: the corners' radius, from, to
CORE = (-51, -37, 42, 138, 275, 292)
FLOORS = [(81, 88), (105, 118)]                                # the tower's two open floors
WAYS = [(-77, -74, 84, 92, 280, 287)]                          # door 14
DOOR16 = (6, 115, 283)                                         # labyrinth_round_door's front middle; it looks west and is two deep, wall fills the round way about it
PLATFORM = (-6, 5, 107, 112, 277, 290)                         # where the exit platform (ww_tower_platform_70.py) comes out of the wall: nothing of this building may be there


def step_of(r):
    """degrees a flat piece covers: about a block of the round"""
    return 90 / max(2, round(np.pi * r / 2))


# basins: name, x, z, radius, top, water?, how much of it there is (x, z)
EAST, WEST_, NORTH_ = (lambda x, z: x > -37), (lambda x, z: x < -51), (lambda x, z: z < 308)
BASINS = [('西側大水盤', -51, ZM, 5, 105, True, WEST_), ('東側吊盤（上）', -17.5, ZM, 5, 106, True, None), ('東側吊盤（下）', -17.5, ZM, 5, 86, False, None),
          ('塔東小盤', -37, ZM, 3, 91, True, EAST), ('塔東花盤', -37, ZM, 5, 81, 'sand', EAST), ('西南吊盤', -54, 308, 4.5, 99, True, None), ('南牆水盤', -36.5, 308, 4.5, 77, True, NORTH_)] \
    + [(f'西側平台花台 {n}', -70.5, z, 3.5, 85, 'sand', None) for n, z in (('北', ZM - 10), ('南', ZM + 10))] \
    + [(f'{n}小吊盤 {y}', -17.5, z, 2.5, y, True, None) for n, z in (('北', 260.5), ('南', 304.5)) for y in (83, 94, 110)]
BLUSH = 'mcslime:labyrinth_blush_brick'
RIMS = {'floor': 'labyrinth_wine_brick', 'indigo': 'labyrinth_indigo_brick'}
rim_of = lambda name: 'indigo' if '小吊盤' in name or '花台' in name else 'floor'       # SR2's bronze rims, dark ones on the small basins
# SR2's green wall planters on the tower: a point of the wall in their middle, how it looks, half their length, how deep, y
TROUGHS = [((-44, 0, 275), (0, 0, -1), 5, 2.5, 79), ((-51, 0, ZM), (-1, 0, 0), 4.5, 2.5, 79)] + [((x, 0, z), (0, 0, n), 2, 1.5, 102) for x in (-48, -40) for z, n in ((275, -1), (292, 1))]
CUPS = [(-51, 275, 3.5, 64, 67), (-51, 292, 3.5, 69, 72)]      # the round planters at the tower's corners
BALCONY, PERCH = (-80, ZM, 11, 81, 84), (-80, ZM, 11, 92, 94)
PILLARS = [(-73, z, 84, 92) for z in (ZM - 7, ZM + 7)]
HOOP = (-17.5, 110, 7)                                         # SR2's crescent over the upper eastern basin: x, y, inner radius
# medallions of raised stone on the walls: the wall ('x' or 'z' and where), its face, middle (y, across), radius, upper half only
MEDALS = [('x', 5, -1, 116, ZM, 8, False), ('x', 5, -1, 116, ZM, 11.5, False), ('x', -75, 1, 94, ZM, 13, True), ('z', 248, 1, 108, -35, 12, False), ('z', 319, -1, 108, -35, 12, False)]


def basin_drums(r, top, deep):
    """a basin's upright rounds: radius, from, to. Under the first hangs a Bowl, but for the flat ones"""
    if deep < 4 and r >= 3:
        return [(r, top - 2, top), (r - 1, top - 3, top - 2)]
    return [(r, top - 2, top)] + [(1.8, top - 8, top - 6)] * (deep > 6)


def bowl_of(r, deep):
    """how far the Bowl under a basin goes down, 0: it has none"""
    return 1.9 if r < 3 else 0 if deep < 4 else 4.3 if deep > 6 else 2.9


def shapes():
    solid = dict(half=False, solid='in', long=1)
    out = []
    for x, z, a, b, y0 in CORNERS:
        for u, v, stone in TIERS:
            if v > y0:
                out.append(Round('corner', (x, u, z), UP, 'y', 13, max(u, y0), v, 90 / 20, stone, half=False, long=1, when=lambda X, y, Z, x=x, z=z, a=a, b=b: ((X - x) * a > 0) & ((Z - z) * b > 0)))
    floor = lambda y: ((0, -1, 0), -y)
    out += [Round('door 13', (-54, 68, 247), (0, 0, 1), 'z', 5, 247, 248, 11.25, long=1, clip=(floor(63),)),
            Round('pavilion', (-77, 77.5, 269.5), (1, 0, 0), 'x', 2.5, -77, -75, 22.5, long=1, clip=(floor(75),)),
            Round('door 15', (-16, 92, 319), (0, 0, 1), 'z', 3, 319, 321, 18, long=1, clip=(floor(84),)),
            Round('rim', (5, 116, ZM), (1, 0, 0), 'x', 6.5, 5, 6, 8, half=False, long=1, clip=(floor(111),)),
            Round('door 16', (6, 116, ZM), (1, 0, 0), 'x', 4.5, 8, 10, 12, half=False, long=1, clip=(floor(112),)),     # half a step up before the door
            Round('door 16', (6, 116, ZM), (1, 0, 0), 'x', 4.5, 10, 13, 12, half=False, long=1, clip=(floor(111),))]
    # what stands in it
    for r, y0, y1 in [(10, 42, 51), (10, 51, 52)] + STEPS[1:]:     # the floor at 51 hides three quarters of the lowest
        for x, a in ((-50, -1), (-38, 1)):
            for z, b in ((276, -1), (291, 1)):
                out.append(Round('foot', (x, y0, z), UP, 'y', r, y0, y1, step_of(r), 'stone' if y1 <= 52 else 'pale', when=lambda X, y, Z, x=x, z=z, a=a, b=b, y1=y1: ((X - x) * a > 0) & ((Z - z) * b > 0) & ((y1 > 51) | (X > -40) | (Z > 292)), **solid))
    out.append(Round('south ledge', (-19, 42, 319), UP, 'y', 11, 42, 62, step_of(11), 'stone', when=lambda x, y, z: (x > -19) & (z < 319), **solid))
    out.append(Round('south ledge', (-19, 62, 319), UP, 'y', 11, 62, 84, step_of(11), 'pale', when=lambda x, y, z: (x > -19) & (z < 319), **solid))
    for name, x, z, r, top, wet, part in BASINS:
        hole = r - 1 if r > 3 else r - .75
        deep = 8 if name in ('西側大水盤', '東側吊盤（上）') else 3 if name in ('塔東小盤', '塔東花盤') or '花台' in name else 5
        if bowl_of(r, deep):
            out.append(lin.Bowl('bowl', (x, top - 2, z), r - .3, bowl_of(r, deep), when=(lambda X, y, Z, part=part: part(X, Z)) if part else None))
        for q, y0, y1 in basin_drums(r, top, deep):
            hollow = wet and y1 == top
            keep = lambda X, y, Z, part=part, x=x, z=z, hollow=hollow, top=top, deep=hole: (True if part is None else part(X, Z)) & ~(hollow & (y > top - 1) & (np.hypot(X - x, Z - z) < deep))
            if hollow:                                        # in two courses: the lower one is whole
                out += [Round('basin', (x, y0, z), UP, 'y', q, y0, y1 - 1, step_of(q), 'pale', when=keep, **solid), Round('basin', (x, y1 - 1, z), UP, 'y', q, y1 - 1, y1, step_of(q), rim_of(name), when=keep, **solid)]
                out.append(Round('basin inside', (x, y1 - 1, z), UP, 'y', hole, y1 - 1, y1, step_of(hole), rim_of(name), half=False, long=1, when=(lambda X, y, Z, part=part: part(X, Z)) if part else None))
            elif y1 == top:
                out += [Round('basin', (x, u, z), UP, 'y', q, u, v, step_of(q), stone, when=keep if part else None, **solid) for u, v, stone in ((y0, top - 1, 'pale'), (top - 1, top, rim_of(name)))]
            else:
                out.append(Round('basin', (x, y0, z), UP, 'y', q, y0, y1, step_of(q), 'pale', when=keep if part else None, **solid))
    for x, z, r, y0, y1 in (BALCONY, PERCH):
        out.append(Round('balcony', (x, y0, z), UP, 'y', r, y0, y1, step_of(r), 'pale', when=lambda X, y, Z: X > -75, **solid))
    for x, z, y0, y1 in PILLARS:
        out += [Round('pillar foot', (x, y0, z), UP, 'y', 1.5, y0, y0 + 1, 22.5, **solid), Round('pillar', (x, y0, z), UP, 'y', 1.2, y0 + 1, y1 - 1, 22.5, **solid), Round('pillar head', (x, y0, z), UP, 'y', 1.6, y1 - 1, y1, 22.5, **solid)]
    for x, z, r, y0, y1 in CUPS:
        out.append(Round('cup', (x, y0, z), UP, 'y', r, y0, y1, step_of(r), 'pale', when=lambda X, y, Z: (X < -51) | (Z < 275) | (Z > 292), **solid))
    x, y, r = HOOP
    below = lambda X, Y, Z, x=x, y=y, r=r: Y < y + 6
    ring = lambda X, Y, Z: (Y < y + 6) & (np.hypot(Y - y, Z - ZM) > r)
    out += [Round('hoop', (x, y, ZM), (1, 0, 0), 'x', r + 1, x - .5, x + .5, 360 / 56, when=ring, **solid), Round('hoop inside', (x, y, ZM), (1, 0, 0), 'x', r, x - .5, x + .5, 7.5, half=False, long=1, when=below)]
    for p, n, half, deep, y in TROUGHS:
        n = np.array(n, float)
        w, c = np.cross((0, 1., 0), n), np.array(p, float)
        out.append(Box('trough', [(w, w @ c + half), (-w, -(w @ c) + half), (n, n @ c + deep), (-n, -(n @ c) + .5)], y, y + 1, 'in'))
    return out


def stairs(x, z):
    """the way up the tower's foot in the north: half a block every block"""
    return np.where((x > -45) & (x < -41) & (z > 261) & (z < 271), 51 + .5 * np.clip(np.floor(z - 260), 0, 10), 0)


def flat(p):
    """the open space whose sides lie along the axes"""
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    b = lambda x0, x1, y0, y1, z0, z1: (x > x0) & (x < x1) & (y > y0) & (y < y1) & (z > z0) & (z < z1)
    a = b(-75, 5, BOT, TOP, 261, 306) | b(-62, -8, BOT, TOP, 248, 319)
    for q in LEDGES:
        a &= ~b(*q)
    for r, y0, y1 in STEPS:
        a &= ~(b(-50, -38, y0, y1, 276 - r, 291 + r) | b(-50 - r, -38 + r, y0, y1, 276, 291))
    a &= ~b(*CORE)
    for y0, y1 in FLOORS:
        a |= b(-51, -37, y0, y1, 278, 289) | b(-48, -40, y0, y1, 275, 292)
    a |= b(-24, -8, 84, 96, 321, 333)
    for q in WAYS:
        a |= b(*q)
    x0, y0, z0 = DOOR16
    a |= b(x0 - .1, x0 + 2.1, y0 - 2, y0 + 3, z0 - 2, z0 + 3)
    return a & (y > np.floor(stairs(x, z)))


ALL = shapes()
OUTS, INS = [o for o in ALL if o.solid == 'out'], [o for o in ALL if o.solid == 'in']
by = lambda name: [o for o in ALL if o.name == name]
QUARTERS = low.QUARTERS
REACH = {id(o): o.reach() for o in ALL if isinstance(o, (Round, lin.Bowl))}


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
    return a & ~(p[..., 1] < stairs(p[..., 0], p[..., 2]))


def ends(x, y, z):
    """where the next building begins"""
    return (z < 247) & (np.abs(x + 54) < 7) & (y > 62) & (y < 75) | (x < -77) & (z > 266) & (z < 288) & (y > 74) & (y < 93) | (x > 13) | (x > 10) & (y > 109) & (y < 111) & (z > 278) & (z < 289)


def tile(at_):
    """lin.sort_cells for one upright piece of the building, with the shapes that come near it"""
    lo, hi = np.array(at_[:3]), np.array(at_[3:])
    near = [o for o in OUTS + INS if id(o) not in REACH or ((REACH[id(o)][0] <= hi + 3) & (REACH[id(o)][1] >= lo - 3)).all()]
    return lin.sort_cells(near, flat, lo, hi)


def sorted_cells(size=20, workers=8):
    """(cut, open): a million cells, so several processes share them"""
    import ww_tower_70 as me
    tiles = [(x, LO[1], z, min(x + size, HI[0]), HI[1], min(z + size, HI[2])) for x in range(LO[0], HI[0], size) for z in range(LO[2], HI[2], size)]
    cut, inside = set(), set()
    with ProcessPoolExecutor(workers) as pool:
        for a, b in pool.map(me.tile, tiles):
            cut |= a
            inside |= b
    return cut, inside


def shell():
    n = HI - LO
    CUTS, inside = sorted_cells()
    CUT.update({c: 'stone' for c in sorted(CUTS)})
    g = np.stack(np.meshgrid(*[np.arange(a, b) + .5 for a, b in zip(LO, HI)], indexing='ij'), -1)
    M = np.full(tuple(n * 2), WALL, np.int8)
    room = np.zeros(n, bool)
    room[tuple((np.array(sorted(inside)) - LO).T)] = True
    M[room.repeat(2, 0).repeat(2, 1).repeat(2, 2)] = AIR
    seen_ = room.copy()
    seen_[tuple((np.array(sorted(CUTS)) - LO).T)] = True
    near = np.sqrt((np.mgrid[-2:3, -2:3, -2:3] ** 2).sum(0)) < 2.3        # two blocks thick
    over = ends(g[..., 0], g[..., 1], g[..., 2])
    hull = ndimage.binary_dilation(seen_, near) & ~over
    for f in ('ww_lower_c', 'strand_hub_connection'):         # those are there first
        _, P, _, _, _ = check_building.load(SBLD + f + '.nbt')
        P = P + np.array(json.load(open(SBLD + f + '_mechs.json', encoding='utf-8'))['origin_mod_y100']) - LO
        P = P[((P >= 0) & (P < n)).all(1)]
        log[f'cells {f} has already'] = int((hull & seen_)[tuple(P.T)].sum())
        hull[tuple(P.T)] = False
        TAKEN.update(map(tuple, (P + LO).tolist()))
        for c in (P + LO).tolist():
            CUT.pop(tuple(c), None)
    for c in [c for c in CUT if ends(*(np.array(c) + .5))]:
        del CUT[c]
    return M, hull


def build_floors():
    old = [WALL, STONE, DUSK]
    deck = lambda b, y: paint(FLOOR, (b[0], b[1], y - 2, y, b[2], b[3]), over=old)
    for x0, x1, _, y, z0, z1 in LEDGES:
        deck((x0 - 2, x1, z0 - 2, z1 + (2 if z1 == 319 else 0)), y)
    deck((-60, -28, 266, 301), 52)
    deck((-58, -30, 268, 299), 54)
    deck((-56, -32, 270, 297), 56)
    for z in range(261, 271):
        y = float(stairs(-43., z + .5))
        paint(STONE, (-45, -41, 50, y, z, z + 1))
    for y, _ in FLOORS:
        deck((-51, -37, 275, 292), y)
    deck((-26, -6, 319, 335), 84)
    paint(FLOOR, (-77, -69, 83, 84, 272, 295), over=old)
    paint(FLOOR, (-77, -69, 93, 94, 272, 295), over=old)


# --- what the parts show ---

def sheet(c, way):
    x, y, z = c[0] + .5, c[1], c[2] + .5
    if way == 'up':
        for name, a, b, r, top, wet, _ in BASINS:
            if y in (top - 1, top - 2) and np.hypot(x - a, z - b) < r + 1:
                return 'sr2_sand' if wet and y == top - 2 else RIMS[rim_of(name)] if wet else 'labyrinth_wine_brick'
        if any(y == b - 1 and np.hypot(x - a, z - d) < r + 1 for a, d, r, _, b in CUPS) or low_trough(c):
            return 'sr2_sand'
        return 'labyrinth_wine_brick' if y < 105 and -60 < x < -28 or z > 306 or x < -68 else 'labyrinth_pale_brick'
    return 'labyrinth_lilac_brick' if low_trough(c) else 'labyrinth_pale_brick'


def low_trough(c):
    q = np.array(c) + .5
    return any(c[1] == p[4] and abs((q - p[0]) @ np.cross((0, 1., 0), p[1])) < p[2] + 1 and -.5 < ((q - p[0]) * (1, 0, 1)) @ np.array(p[1], float) < p[3] + 1 for p in TROUGHS)


def face_lines():
    """the tower's windows: a, b (their ends on the face), sill, top, how they look, radius of the open quarter by a, 0 if none"""
    for y0, y1 in FLOORS:
        for x, n in ((-51, -1), (-37, 1)):
            a, b = ((x, 0, 278), (x, 0, 289)) if n < 0 else ((x, 0, 289), (x, 0, 278))
            yield a, b, y0, y1, np.array((n, 0., 0)), 9.5 if y1 - y0 > 9 else 10.2
        for z, n in ((275, -1), (292, 1)):
            a, b = ((-40, 0, z), (-48, 0, z)) if n < 0 else ((-48, 0, z), (-40, 0, z))
            yield a, b, y0, y1, np.array((0, 0., n)), 0


def gate_middle(y0, y1):
    """the open quarter's middle lies lower at the first floor: SR2's gate has sunk there"""
    return y0 if y1 - y0 > 9 else y0 - 3


GLASS, BARS = -6, -2                                            # the glass stands inside the arc, which hides its edge; the depths, see low.swirl
LOOK = {'metal': 'grey', 'both': True}


def window(L_, a, b, y0, y1, n, r):
    a, b = np.array(a, float), np.array(b, float)
    wide = np.linalg.norm(b - a)
    w = (b - a) / wide
    m = gate_middle(y0, y1)
    low.pane_over(L_, a, w, y0, y1, wide, n, GLASS, m, r)
    if not r:
        low.swirl(L_, a, b, y0, y1, n, BARS)
        return
    cut = lambda lo_: np.degrees(np.arcsin(min(1, max(0, (y0 - lo_)) / r)))
    arc(L_, a + (0, m, 0), w, n, r, 9, 8, BARS, cut(m), 90 if m + r < y1 else np.degrees(np.arcsin((y1 - m) / r)), **LOOK)
    for k in (4.6, 3, 1.5) if y1 - y0 > 9 else ():            # SR2's openwork in the upper corner
        arc(L_, b + (0, y1, 0), w, n, k, 6, 4, BARS - 2, 180, 270, **LOOK)
    bar(L_, a + (0, y1 - .1875, 0), b + (0, y1 - .1875, 0), n, 6, 12, BARS + 2, **LOOK)
    recess(L_, a, w, wide, y0, n, 1)
    recess(L_, a, w, wide, y1, n, -1)


def recess(L_, a, w, wide, y, n, way):
    """SR2's labyWater_gateFloorRecess01: a rail on either side of the slot the gate sinks into, 12 .. 1 px behind the wall's face; way -1: the one overhead.
    Its cells are sought before the wall, not in the opening: the gate's own blocks stand there"""
    up = np.array((0, 1., 0))
    k = int(np.argmax(np.abs(w)))                               # along x or z; the pieces' own axes are the world's, or a cell's limits are held against the wrong side
    sides = ('north', 'south') if k == 0 else ('west', 'east')
    for i in range(int(round(wide))):
        for d0, d1, h in ((-16, -12, 3), (-1, 3, 3), (-12, -1, 1)) if way > 0 else ((-19, -14, 3), (1, 4, 3)):
            q = a * (16, 0, 16) + w * (i * 16 + 8) + n * (d0 + d1) / 2 + up * (y * 16 + way * h / 2)
            top, side = ('deep' if h == 1 else 'light' if way > 0 else 'deep'), ('up' if way > 0 else 'down')
            tone = lambda t: {'uv': [4, 4, 5, 5], 'texture': '#grey_' + t}
            L_.box(q, np.eye(3), (16, h, d1 - d0) if k == 0 else (d1 - d0, h, 16), {side: tone(top), **({v: tone('mid') for v in sides} if h > 1 else {})}, a * (16, 0, 16) + w * (i * 16 + 8) + n * 8 + up * (y * 16 + way * 8))


def pane_cells():
    for a, b, y0, y1, n, r in face_lines():
        a, b = np.array(a, float), np.array(b, float)
        w = (b - a) / np.linalg.norm(b - a)
        lo, hi = np.floor(np.minimum(a, b) - 1.5).astype(int), np.ceil(np.maximum(a, b) + 1.5).astype(int)
        for c in np.ndindex(hi[0] - lo[0], y1 - y0, hi[2] - lo[2]):
            c = tuple(int(v) for v in np.array(c) + (lo[0], y0, lo[2]))
            g = np.array(c) + QUARTERS
            u = (g - a) @ w
            hit = (np.abs((g - a) @ n - GLASS / 16 + .03) < .17) & (u > 0) & (u < np.linalg.norm(b - a)) & (np.hypot(u, np.maximum(0, g[:, 1] - gate_middle(y0, y1))) >= r)
            if hit.any():
                CUT.setdefault(c, 'leg')
                PANES[c] = sum(1 << int(j) for j in np.flatnonzero(hit))
                ww.INSIDE.discard(c)


def in_platform(c):
    return all(PLATFORM[2 * i] <= c[i] < PLATFORM[2 * i + 1] for i in range(3))


def medals():
    """each as the frame of a round that is not there; the cells before the wall that take its stones"""
    out = []
    for run, at_, way, y, q, r, half in MEDALS:
        gap = (lambda X, Y, Z: (Y > PLATFORM[3]) | (np.abs(Z - ZM) > 7.6) | (Y < PLATFORM[2] - 2)) if (run, at_, r) == ('x', 5, 8) else None      # the platform comes out through this one
        o = Round('medal', (at_, y, q) if run == 'x' else (q, y, at_), (1, 0, 0) if run == 'x' else (0, 0, 1), run, r, at_ - 1, at_ + 1, step_of(r), 'pale', half=half, when=gap)
        front = at_ if way > 0 else at_ - 1
        for a in range(int(-r) - 3, int(r) + 3):
            for h in range(0 if half else int(-r) - 3, int(r) + 3):
                c = (front, int(np.floor(y)) + h, int(np.floor(q)) + a) if run == 'x' else (int(np.floor(q)) + a, int(np.floor(y)) + h, front)
                p = np.array(c) + .5
                d = np.hypot(p[1] - y, (p[2] if run == 'x' else p[0]) - q)
                if r - .8 < d < r + 1.8 and c in ww.INSIDE and c not in G and not in_platform(c):
                    CUT.setdefault(c, 'leg')
                    ww.INSIDE.discard(c)
        out.append((o, at_, way))
    return out


RINGS = []


def linings():
    """twice: what stands out into cells no curve cuts gets those cells too"""
    pane_cells()
    RINGS.extend(medals())
    lost = lay(False)
    more = {c for c in lost if c not in CUT and (c not in G or 'minecraft:light[' in G[c]) and (c in ww.INSIDE or any(add(c, d) in ww.INSIDE for d in SIX)) and c not in TAKEN and not ends(*(np.array(c) + .5))}
    ww.INSIDE.difference_update(more)
    CUT.update({c: 'leg' for c in more})
    lost = lay(True)
    print('cells more for what stands out:', len(more), 'no cell:', sorted({c for c in lost if c not in CUT})[:40], 'no place in one:', sorted({c for c in lost if c in CUT})[:40])


def lay(last):
    faces = []
    for name, t0, t1, y0, face in (('door 13', 247, 248, 63, 247), ('pavilion', -77, -75, 75, -76), ('door 15', 319, 321, 84, 319)):
        faces += [(by(name)[0], *v) for v in upright(by(name)[0], t0, t1, y0, face)]
    L_ = lin.Lining(set(CUT))
    L_.loose = .3
    for o in ALL:
        if isinstance(o, Round):
            L_.pieces(o)
        elif isinstance(o, lin.Bowl):
            L_.bowl(o)
    for o, c, inner, y in faces:
        L_.jamb(c, inner, y, o.stone, o.tone)
    d13, dp, d15, rim, d16 = (by(n)[0] for n in ('door 13', 'pavilion', 'door 15', 'rim', 'door 16'))
    for o, t, way, y0 in ((d13, 248, 1, 63), (dp, -75, 1, 75), (d15, 319, -1, 84)):
        L_.frame(o, t, way)
        legs(L_, o, t, way, y0)
    L_.frame(rim, 5, -1)
    for o, t, way in RINGS:
        L_.frame(o, t, way)
    hoop = by('hoop inside')[0]
    for t, way in ((hoop.t0, -1), (hoop.t1, 1)):
        L_.frame(hoop, t, way)
    for q in face_lines():
        window(L_, *q)
    for p in TROUGHS:
        trough(L_, *p, green='!mcslime:block/labyrinth_lilac_brick', rim='!mcslime:block/labyrinth_wine_brick')
        n = np.array(p[1], float)
        for i in range(int(p[2] * 2)):
            q = np.array(p[0], float) * (1, 0, 1) + np.cross((0, 1., 0), n) * (i + .5 - p[2]) + n * p[3] * .5 + (0, p[4] + 1.5, 0)
            c = tuple(int(v) for v in np.floor(q))
            if c in L_.els:
                L_.cross(c, 'mcslime:block/labyrinth_coral', np.round((q - np.array(c) - .5) * 16))
            elif not last:
                L_.lost.append(c)
            if last and i % 2 == 0 and add(c, (0, 1, 0)) in ww.INSIDE and add(c, (0, 1, 0)) not in G:
                G[add(c, (0, 1, 0))] = L + 'coral[waterlogged=false]'
    weed(L_, last)
    rail(L_)
    if not last:
        return L_.lost
    stone = sorted(CUT)                                       # the parts' numbers go by it
    bits = lids(L_, stone)
    whole = (1 << 64) - 1
    for c in stone:
        bits[c] |= PANES.get(c, 0)
        wet = bits[c] != whole and (c[1] < SEA or any(w is True and c[1] == top - 1 and np.hypot(c[0] + .5 - x, c[2] + .5 - z) < r - .4 and _holds(c, x, z, r) for _, x, z, r, top, w, _p in BASINS))
        G[c] = lin.part(L_.els[c], bits[c], 'glass' if c in PANES else 'wet' if wet else 'stone')
        log['cells of round lining'] += 1
        log['of them with nothing drawn'] += not L_.els[c]
    return L_.lost


def lids_of(cells):
    """for one lot of cells: their floors and ceilings, what is solid in them"""
    L_ = lin.Lining(set(cells))
    L_.lids(open_, sheet)
    return L_.els, lin.solid_bits(cells, open_)


def lids(L_, cells, size=10, workers=8):
    import ww_tower_70 as me
    lots, bits = {}, {}
    for c in sorted(cells):
        lots.setdefault(tuple(v // size for v in c), []).append(c)
    with ProcessPoolExecutor(workers) as pool:
        for els, b in pool.map(me.lids_of, lots.values(), chunksize=4):
            bits.update(b)
            for c, more in els.items():
                L_.els[c] += more
    return bits


def weed(L_, last):
    """SR2's green weed over the basins' rims: crossed pictures where a rim's cells are, the block below them"""
    for name, x, z, r, top, _, part in BASINS:
        if '花台' in name or name in ('塔東小盤', '塔東花盤'):
            continue
        for n, a in enumerate((20, 38, 122, 200, 214, 305) if r > 3 else (35, 215)):
            a = np.radians(a + 40 * (top % 3))
            q = np.array((x + (r + .2) * np.cos(a), 0, z + (r + .2) * np.sin(a)))
            if part and not part(q[0], q[2]):
                continue
            long = 3 + (n * 2 + top) % 4 if r > 3 else 3
            for h in range(long):
                c = (int(np.floor(q[0])), top - 1 - h, int(np.floor(q[2])))
                if c in L_.els:
                    L_.cross(c, 'mcslime:block/labyrinth_hanging_kelp' + ('' if h == long - 1 else '_plant'), np.round((q + (0, c[1] + .5, 0) - np.array(c) - .5) * 16))
                elif c in ww.INSIDE and c not in G and c not in MECH:
                    if last:
                        G[c] = f'{L}hanging_kelp[tip={"true" if h == long - 1 else "false"}]'
                else:
                    break


def _holds(c, x, z, r):
    """all of the cell lies inside the basin's outer round: water in it cannot be seen from without"""
    return max(np.hypot(c[0] + a - x, c[2] + b - z) for a in (0, 1) for b in (0, 1)) < r + .05


def rail(L_):
    """SR2's dark rails round the hall, at the height of the ledges"""
    for y in (64.25, 84.75):
        for a, b, n in (((-62, y, 248), (-8, y, 248), (0, 0, 1)), ((-8, y, 319), (-62, y, 319), (0, 0, -1)), ((5, y, 261), (5, y, 306), (-1, 0, 0)), ((-75, y, 306), (-75, y, 261), (1, 0, 0))):
            a, b = np.array(a, float), np.array(b, float)
            long = int(round(np.linalg.norm(b - a)))
            w = (b - a) / long
            for i in range(long):                             # not over a door, nor where a ledge or a balcony is
                m = a + w * (i + .5) + np.array(n) * .4
                if bool(open_(m[None])[0]) and bool(open_((a + w * (i + .5) - np.array(n) * .4)[None])[0]) is False:
                    bar(L_, a + w * i, a + w * (i + 1), n, 6, 3, 3)
        for x, z, dx, dz, y0 in CORNERS:
            if y < y0:
                continue
            for i in range(20):
                phi = np.radians((i + .5) * 4.5)
                out = np.array((np.cos(phi) * dx, 0, np.sin(phi) * dz))
                Q = np.stack([np.cross((0, 1., 0), -out), (0, 1., 0), -out], 1)
                m = (np.array((x, y, z)) + out * 13) * 16 - out * (1.5 + i % 2 * .5)
                L_.box(m, Q, (17, 8 if i == 0 else 6 - i % 2 * 2, 3), {f: {'uv': [4, 4, 5, 5], 'texture': '#steel_' + k} for f, k in (('south', 'mid'), ('up', 'light'), ('down', 'deep'))}, m)


STONES_ = [(0, 4, 57, 62), (9, 14, 60, 65), (3, 8, 66, 71), (11, 17, 70, 75), (0, 3, 73, 78), (6, 10, 76, 80), (0, 5, 90, 95), (8, 13, 92, 97), (4, 7, 98, 103), (13, 17, 97, 101), (1, 5, 120, 125), (9, 15, 122, 127)]


def big_stone(x, y, z):
    """SR2's tower has pale slabs here and there: along each wall from its left end, from, to, y"""
    for n, (on, u) in enumerate(((x == -51, z - 275), (x == -38, 291 - z), (z == 275, -38 - x), (z == 291, x + 51))):
        if on and any(a <= (u + 3 * n) % 17 < b and c <= y < d for a, b, c, d in STONES_):
            return True
    return False


def recolour():
    """the hall's stone from the dark up, the tower's between bands of pale stone: SR2's is pinker than the walls"""
    x0, x1, _, _, z0, z1 = CORE
    for p, s in list(G.items()):
        if s != KIND[WALL]:
            continue
        x, y, z = p
        if x0 <= x < x1 and z0 <= z < z1:
            if y >= 56 and not any(a - 1 <= y < a + 1 or b <= y < b + 1 for a, b in FLOORS) and not big_stone(x, y, z):
                G[p] = BLUSH
        elif y < 62:
            G[p] = KIND[STONE]
        elif y >= 84 and y < 137 and (x < -75 or x >= 5 or z < 248 or z >= 319) and not (z >= 319 and x > -27 and x < -5 and y < 98):
            for run, at_, way, h, q, r, half in MEDALS[::-1]: # lilac inside each, a band of bricks round the way out
                if run == 'x' and (x - at_) * way < 1 and abs(x - at_) < 3 or run == 'z' and (z - at_) * way < 1 and abs(z - at_) < 3:
                    if np.hypot(y + .5 - h, (z if run == 'x' else x) + .5 - q) < r + .5 and (y >= h or not half):
                        G[p] = KIND[FLOOR if r == 11.5 else LILAC]


# --- water, furniture, plants ---

FALLS = {}


def sea():
    cells = {p for p in ww.INSIDE if p[1] < SEA and p not in G}
    for p in cells:
        G[p] = WATER
    ww.INSIDE.difference_update(cells)
    POOLS['深淵底的海'] = cells
    for i, (x, y) in enumerate(((-40, 50), (-39, 49), (-38, 48), (-37, 47), (-36, 46))):       # not SR2's: a way out of the water, broken stone beside the floor
        for z in (258, 259, 260):
            for h in range(BOT, y + 1):
                p = (x, h, z)
                if p not in CUT:
                    G[p] = KIND[STONE] if h < y else KIND[DUSK]
                    cells.discard(p)
                    ww.INSIDE.discard(p)
    for name, x, z, r, top, wet, part in BASINS:
        if wet is not True:
            continue
        c = {(a, top - 1, b) for a in range(int(x - r) - 1, int(x + r) + 2) for b in range(int(z - r) - 1, int(z + r) + 2) if np.hypot(a + .5 - x, b + .5 - z) < r and (part is None or part(a + .5, b + .5))}
        c = {p for p in c if p in ww.INSIDE and p not in G}
        for p in c:
            G[p] = WATER
            ww.INSIDE.discard(p)
        POOLS[name] = c


def grounds():
    for x, z, r, y0, y1 in CUPS + [(x, z, r - 1, 0, top - 1) for _, x, z, r, top, wet, _p in BASINS if wet == 'sand']:
        for a in range(int(x - r) - 1, int(x + r) + 2):
            for b in range(int(z - r) - 1, int(z + r) + 2):
                p = (a, y1 - 1, b)
                if p in G and p not in CUT and add(p, (0, 1, 0)) in ww.INSIDE and np.hypot(a + .5 - x, b + .5 - z) < r:
                    G[p] = KIND[SAND]


GRATES = [((-36, 68, 248), '+z'), ((-27, 68, 248), '+z'), ((-37, 80, 307), '-z'), ((-58, 79, 307), '-z'), ((-52, 95, 283), '-x')]
ww_way = lambda way: {'+z': (0, 0, 1), '-z': (0, 0, -1), '-x': (-1, 0, 0), '+x': (1, 0, 0)}[way]


def pipes():
    """SR2's thick pipes: one the whole height, one with a grate for a lid at 89, one to land on at 67"""
    st.large_pipe(-62, 300, BOT, TOP, (52, 67, 83, 100, 117, 133))
    st.large_pipe(-62, 259, 63, 88, (63, 71, 87))
    st.large_pipe(-22, 274, BOT, 66, (50, 58, 65))
    for x, z, y in ((-62, 259, 87), (-22, 274, 65)):
        for a in (-1, 0, 1):
            for b in (-1, 0, 1):
                G[x + a, y, z + b] = L + 'sky_copper_grate'
    s = ww.Laid()
    for o, way in GRATES:
        d = ww_way(way)
        s.seat(o, way)
        s.piece('round_grate', tuple(int(a + b) for a, b in zip(o, d)), way)
    for z in (264, 299):                                      # out of the west wall over the ledge, down to it
        s.seat((-72, 63, z), '+y')
        s.straight((-72, 64, z), (-72, 88, z), (70, 79))
        s.piece('elbow', (-72, 89, z), '+y', '-x')
        s.seat((-75, 91, z), '+x')
    s.seat((-60, 110, 248), '+z')                             # along the north wall
    s.piece('elbow', (-60, 110, 249), '+z', '+x')
    s.straight((-57, 110, 251), (-52, 110, 251), (-55,))
    s.piece('elbow', (-51, 110, 251), '+x', '-z')
    s.seat((-49, 110, 248), '+z')
    for p, b in s.items():
        if p in ww.INSIDE and p not in CUT:
            G[p] = b
            ww.INSIDE.discard(p)
        else:
            log['a grate in the wall'] += 1
    for p in list(G):
        if 'pipe_large' in G[p] or 'copper_grate' in G[p]:
            ww.INSIDE.discard(p)


def chains():
    for x, z, y in ((-18, 257, 80), (-18, 301, 80), (-18, 275, 84), (-18, 291, 84), (-18, 279, 86), (-18, 287, 86), (-59, 307, 97), (-50, 307, 97)):
        h = y
        while h < TOP:
            p = (x, h, z)
            if p in CUT or p in G and G[p] != WATER:
                if y == 86:                                   # these two end at the upper basin
                    break
                h += 1
                continue
            G[p] = f'{L}pipe_thin[angle=straight,axis=y,ring={"true" if h % 9 == 0 or h in (y, TOP - 1) else "false"}]'
            ww.INSIDE.discard(p)
            h += 1
        log['chains'] += 1


def lamps():
    rot = {(1, 0): ww.EAST, (-1, 0): ww.WEST, (0, 1): ww.SOUTH, (0, -1): ww.NORTH}
    spots = [(x, y, z, rot[d]) for y in (82, 107) for x, z, d in ((-52, 276, (-1, 0)), (-52, 290, (-1, 0)), (-37, 276, (1, 0)), (-37, 290, (1, 0)))]
    spots += [(4, 114, z, ww.WEST) for z in (275, 291)] + [(-75, 96, z, ww.EAST) for z in (275, 291)] + [(-75, 65, z, ww.EAST) for z in (269, 303)] + [(x, 65, 248, ww.SOUTH) for x in (-61, -47)]
    spots += [(x, 86, 318, ww.NORTH) for x in (-58, -30)] + [(-20, 86, 332, ww.NORTH), (-12, 86, 332, ww.NORTH)]
    for x, y, z, r in spots:
        if all((x, y + i, z) in ww.INSIDE and (x, y + i, z) not in G for i in range(3)):
            ww.lamp('niche_lamp', x, y, z, r, 3)
        else:
            log['no room: lamp'] += 1
    for x, z, y in ((-16, 280, 95), (-16, 286, 95), (-20, 325, 90), (-12, 328, 90), (-44, 283, 115)):
        if (x, y, z) in ww.INSIDE and (x, y, z) not in G:
            ww.hang(x, z, y)


def plants():
    for a in ((-60, 252, 3.4, 63, 1.4), (-46, 253, 3, 63), (-70, 262, 3, 63), (-70, 292, 3.2, 63, .8), (-60, 262, 4, 51, 1.3), (-59, 275, 3.6, 51), (-54, 289, 2.6, 51), (-36, 273, 2.6, 56), (-34, 290, 2.6, 56),
              (-60, 314, 5, 84, 1.6), (-46, 313, 4, 84, 1.5), (-33, 314, 3.6, 84, 1.5), (-20, 314, 3.4, 84), (-15, 326, 4, 84, 1.4)):
        ww.sand(*a)
    big = lambda i: L + ('broad_grass' if i % 3 else 'bud_grass')
    for i, q in enumerate(((-63, 51, 260), (-61, 51, 268), (-62, 51, 280), (-55, 51, 262), (-63, 51, 290), (-72, 63, 262), (-73, 63, 280), (-72, 63, 298), (-50, 63, 250), (-42, 63, 255), (-66, 84, 316), (-55, 84, 316), (-47, 84, 311), (-38, 84, 317), (-28, 84, 316),
                           (-22, 84, 312), (-22, 84, 330), (-10, 84, 331), (-10, 84, 323), (-49, 56, 272), (-35, 56, 295), (-54, 56, 292), (-74, 84, 278), (-74, 84, 289), (-53, 67, 273), (-53, 72, 294), (-34, 81, 280), (-34, 81, 287))):
        put(q, big(i), 2, note='seaweed')
    for i, q in enumerate(((-54, 56, 281), (-54, 56, 285), (-46, 56, 294), (-42, 56, 294), (-34, 56, 281), (-34, 56, 285))):       # SR2's six vegetable beds round the tower
        c = put(q, 'mcslime:slime_carrot_crop[age=3]', 1, note='carrots')
        if c:
            G[add(c, (0, -1, 0))] = 'minecraft:coarse_dirt'
    for q in ((-58, 51, 270), (-63, 63, 254)):
        put(q, 'mcslime:chicken_nest', 2, note='nests')
    for q in ((-62, 51, 264), (-57, 51, 290), (-71, 63, 270), (-44, 63, 250), (-68, 84, 312), (-36, 84, 312), (-20, 84, 322), (-12, 84, 322), (-70, 84, 281), (-70, 84, 287), (-40, 56, 272), (-48, 56, 295)):       # stand-in for SR2's glowing corals
        c = put(q, L + 'coral_fan[waterlogged=false]', 2, note='glowing corals')
        if c and G.get(add(c, (0, 1, 0))) is None:
            G[add(c, (0, 1, 0))] = 'minecraft:light[level=12,waterlogged=false]'
    for x, y, z, h in ((-63, 51, 272, (2, 1)), (-73, 63, 287, (1, 2)), (-72, 84, 276, (1,)), (-50, 84, 317, (2, 3)), (-31, 84, 311, (1, 2)), (-23, 84, 325, (2, 1)), (-55, 63, 250, (1, 2))):
        reef(x, y, z, h)
    for x, z in ((-64, 314), (-41, 313)):
        if free_tree(x, 84, z):
            tree(x, 84, z, 2)
    for a in (('_group', -58, 84, 312), ('', -29, 84, 314), ('_wide', -73, 63, 255), ('_group', -48, 51, 259), ('_group', -62, 51, 286)):
        st.boulder(*a)
    whole, ww.full = ww.full, lambda p: whole(p) and p not in CUT
    for x in range(-74, 5, 3):                                 # weed under the basins and the tower's bands
        for z in range(249, 319, 3):
            for y in (79, 91, 100):
                if (x, y, z) in ww.INSIDE and (x, y, z) not in G and whole((x, y + 1, z)) and random.random() < .5:
                    kelp(x, z, y, random.randint(2, 4))
    for x, y, z, side, n in ((-74, 82, 296, 'west', (3, 5, 2)), (-74, 112, 270, 'west', (4, 3)), (4, 110, 272, 'east', (5, 3, 4)), (4, 122, 294, 'east', (3, 5)), (-30, 104, 248, 'north', (3, 4, 2)), (-52, 80, 318, 'south', (3,)), (-25, 118, 318, 'south', (4, 6, 3))):
        ivy(x, y, z, side, n)
    ww.full = whole


def free_tree(x, y, z):
    return all((x, y + h, z) in ww.INSIDE and (x, y + h, z) not in G for h in range(4))


def light():
    """unseen lights through the open space; none in the abyss, which gets darker the deeper"""
    air = np.zeros(HI - LO, bool)
    air[tuple((np.array(sorted(ww.INSIDE)) - LO).T)] = True
    far = ndimage.distance_transform_edt(air)                 # not beside a wall: that leaves spots of light on it
    for x, y, z in sorted(ww.INSIDE):
        if (x + y // 5 % 2 * 3) % 5 == 0 and (z + y // 5 % 2 * 2) % 5 == 0 and y % 5 == 3 and y > 50 and far[x - LO[0], y - LO[1], z - LO[2]] > 1.9 and (x, y, z) not in G and (x, y, z) not in MECH and not in_platform((x, y, z)):
            G[x, y, z] = 'minecraft:light[level=15,waterlogged=false]'
            log['unseen lights'] += 1


def button(x, y, z):
    for i in range(16):
        MECH[x + i % 4, y, z + i // 4] = f'{L}floor_button[facing=north,part={i},press=up,rune=false]'
    for i in range(4):
        MECH[x + 1 + i % 2, y + 1, z + 1 + i // 2] = f'{L}floor_button[facing=north,part={16 + i},press=up,rune=false]'


def mechanisms():
    for x, y, z in ((-73, 94, 283), (-50, 51, 263)):
        for i in range(25):
            MECH[x - 2 + i % 5, y, z - 2 + i // 5] = f'{L}geyser[cell={i},patina=true]'
    for x in range(-19, -13):
        for y in range(84, 95):
            p = (x, y, 320)
            if p in ww.INSIDE:
                MECH[p] = 'mcslime:unstable_wall'
    button(-46, 81, 282)
    button(-20, 86, 282)
    button(-46, 105, 282)
    MECH[-47, 105, 290] = 'mcslime:shadow_plort_collector[claimed=false,facing=north,fill=0]'
    for name, tops in {'西側大水盤': [(-57, 104, 283), (-57, 104, 284)], '東側吊盤（上）': [(-24, 105, 283), (-24, 105, 284)], '北小吊盤': [(-21, 109, 260)], '南小吊盤': [(-21, 109, 304)], '西南吊盤': [(-54, 98, 302)], '南牆水盤': [(-37, 76, 302)], '塔東小盤': [(-34, 90, 283)],
                       **{f'圓格柵 {i + 1}': [tuple(int(v) for v in np.array(o) + 2 * np.array(ww_way(w)) + (a * (w[1] == 'z'), -1, a * (w[1] == 'x'))) for a in (-1, 0, 1)] for i, (o, w) in enumerate(GRATES)}}.items():
        cells = []
        for x, y, z in tops:
            while y >= SEA and (x, y, z) in ww.INSIDE and (x, y, z) not in G and (x, y, z) not in MECH:
                cells.append((x, y, z))
                y -= 1
        FALLS[name] = cells
        log['no fall'] += not cells
        MECH.update({p: 'minecraft:water[level=8]' for p in cells})


def door16():
    """the round door, shut: part of the building's file, LabyrinthRoundDoorBlock.cell's cells; and a step before and behind it"""
    x, y, z = DOOR16
    for part in range(50):
        G[x + part // 25, y + 2 - part // 5 % 5, z - 2 + part % 5] = f'{L}round_door[facing=west,gate=shut,part={part}]'
    for a in (x - 1, x + 2):
        for b in (-1, 0, 1):
            G[a, y - 3, z + b] = f'{L}pale_brick_slab[type=bottom,waterlogged=false]'


def furnish():
    ww.ring(11, (5, 116, 283), 'west')                        # the bronze frame of the way out
    door16()
    ww.INSIDE.difference_update(G)
    grounds()
    pipes()
    sea()
    chains()
    mechanisms()
    ww.KEEP.update(MECH)
    keep = lambda *b: ww.KEEP.update((x, y, z) for x in range(b[0], b[1]) for y in range(b[2], b[3]) for z in range(b[4], b[5]))
    keep(-57, -51, 63, 68, 247, 254)                          # ways that stay clear
    keep(-46, -40, 51, 60, 258, 275)
    keep(-76, -68, 84, 90, 281, 286)
    keep(-20, -12, 84, 90, 312, 325)
    lamps()
    plants()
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
    entry = lambda kind, node, mod, **more: {'kind': kind, 'sr2_node': node, 'struct': [int(a - b) for a, b in zip(mod, lo)] if mod else None, 'mod': list(mod) if mod else None, **more}
    guess = '下片整片往下沉進地板，上片的弧不動，約 2 秒（錄影）。哪個按鈕開哪扇看按鈕那幾項。'
    mechs = [
        entry('地面圓按鈕 1（下層）', 'labySwitchSimple (1)', (-46, 81, 282), block='mcslime:labyrinth_floor_button', cells='4×4，上面 2×2；mod／struct 是西北角最低那格。', opens='SecondSwitch_A、SecondSwitch_B 水閘（塔西面下層和上層）', note='照使用者的錄影（12-20 03:32 那支）改正：332 秒按下，西面下層那扇的格柵沉進地板；SecondSwitch_B 是照同名推的。'),
        entry('地面圓按鈕 2（東側吊盤）', 'labySwitchSimple', (-20, 86, 282), block='mcslime:labyrinth_floor_button', opens='FirstSwitch 水閘（塔東面下層）、出口平台', note='照使用者的錄影（12-20 03:32 那支）改正：311 秒按下，東面下層那扇的格柵沉進地板；出口平台在這之後才伸出來。'),
        entry('地面圓按鈕 3（塔頂，彩環）', 'ruinSwitch_Tower_C', (-46, 105, 282), block='mcslime:labyrinth_floor_button', opens='FinalSwitch 水閘（塔東面上層）、16 號門', note='SR2 這顆有彩環，先用一樣的圓按鈕。照使用者的錄影（12-20 03:32 那支）改正：300 秒按下，東面上層的格柵和 16 號門的圓片都往下沉。'),
        *[entry(f'水閘 {n}', 'objLaby_waterGateDoor01', p, block='缺：會開的下片', state='現在四扇都做成開著（玻璃下面的四分之一圓是空的）', note=guess) for n, p in (('FirstSwitch', (-38, 81, 278)), ('SecondSwitch_A', (-51, 81, 278)), ('SecondSwitch_B', (-51, 105, 278)), ('FinalSwitch', (-38, 105, 278)))],
        entry('塔心三段 TowerSwitchA／B／C', 'TowerSwitchA/B/C', (-51, 88, 275), block='缺：會升的塔心', travel='14×17，升 6／6／8', note='還沒做，塔心固定。'),
        entry('大間歇泉（塔底）', 'labyGeyser_0 (1)', (-50, 51, 263), block='mcslime:labyrinth_geyser[patina=true]', cells='5×5×1，mod／struct 是中心格。', note='SR2 中心在 (-48.3, 51.7, 262.2)；往西移 2 格，讓開階梯。'),
        entry('大間歇泉（西面高台）', 'labyGeyser_0', (-73, 94, 283), block='mcslime:labyrinth_geyser[patina=true]', cells='5×5×1，中心格。'),
        entry('暗影收集器', 'objLabyShadowPlortCollector_steel-Aquarium', (-47, 105, 290), block='mcslime:shadow_plort_collector[facing=north]'),
        entry('不穩定牆 4', 'Discordant Wall', (-19, 84, 320), block='mcslime:unstable_wall', cells='6 寬 11 高的圓拱，一層：z=320。'),
        entry('寶石門 14（Batty）', 'PlortSwitch_batty', (-77, 84, 280), block='plort_door（要一種 7×8 的）', cells='洞 7×8：x -77..-75、y 84..91、z 280..286。', note='從塔那側餵。門後是上層隧道，還沒蓋。'),
        entry('往天空大門 16', 'LabHubDoor', DOOR16, block='mcslime:labyrinth_round_door[facing=west,gate=shut]', cells='已經在 nbt 裡，關著。5×5×2：x 6..7、y 113..117、z 281..285，mod／struct 是正面中間那格（part 12）。', opens='按鈕 3', state='按塔頂按鈕後圓片往下沉'),
        entry('出口平台', 'EntryPlatform', (PLATFORM[0], PLATFORM[2], PLATFORM[4]), block='ww_tower_platform.nbt（伸出後的樣子）', travel='往西伸 11 格', cells='牆面在 x 5：伸出後佔 x -6..4、y 107..111、z 277..289，這個範圍在這棟裡是空的。', state='平常收在牆裡，按按鈕 2 後伸出來'),
        entry('地圖裝置', 'MapHologram', (-72, 95, 277), block='map_data_node'),
        entry('稜晶不穩定場', 'StabilizingFieldSpawner', None, block='缺', note='SR2 有 4 個：(-62,91,259)、(-67,87,312)、(-62,55,288)、(-57,66,265)。'),
    ]
    pools = []
    for name, cells in POOLS.items():
        for y in sorted({p[1] for p in cells}):
            c = {p for p in cells if p[1] == y}
            rim = {add(p, (a, 0, b)) for p in c for a, b in FLAT} - c
            pools.append({'name': f'{name} y{y}', 'surface_y': round(y + .89, 2), 'rim_top_y': min([y + (2 if add(q, (0, 1, 0)) in G else 1) for q in rim]), 'cells_mod': [list(p) for p in sorted(c)]})
    falls = []
    for name, c in FALLS.items():
        runs = {}
        for x, y, z in c:
            runs.setdefault((x, z), []).append(y)
        falls.append({'name': name, 'columns_mod': [[x, z, min(v), max(v)] for (x, z), v in sorted(runs.items())]})
    num = lambda v: [round(float(x), 6) for x in v]
    rounds = [(o, seen(o)) for o in ALL if isinstance(o, Round)]
    doc = {'building': 'ww_tower', 'sr2_cell': 'zoneLabStrandEntranceMain_B/cellWaterworksTowerMain', 'origin_mod_y100': [int(v) for v in lo], 'size': [int(v) for v in size], 'scale': .7,
           'scale_note': '使用者：「70%」。x = 0.7(SR2x-1378)，y = 100+0.7(SR2y-73)，z = 20-0.7(SR2z+1059)；放進地圖的位置還沒決定。',
           'build_steps': ['python -I scripts/sr2/ww_tower_70.py（要先有 ww_lower_c.nbt、strand_hub_connection.nbt）'],
           'joins': '13 號門接 ww_lower_c（z 247）；16 號圓門後面的圓洞接 strand_hub_connection（x 13，地板 111）；14 號門往上層隧道、西面 y 75 的圓洞往中央涼亭，都還沒蓋。',
           'note': '結構座標 = mod − origin。除了 16 號圓門，機關和落水不放進 nbt（要看全貌：--with-mechs=<檔案>）。',
           'rounds': [{'name': o.name, 'at': num(o.at), 'along': num(o.u), 'run': o.run, 'r': o.r, 't': [o.t0, o.t1], 'half': o.half, 'leg': o.leg or o.r, 'solid': o.solid, 'clip': [[num(n), round(float(c), 6)] for n, c in o.clip], 'seen': v} for o, v in rounds],
           'mechs': mechs, 'falls': falls, 'falls_note': 'columns_mod 是 [x, z, 最低 y, 最高 y]，用落水方塊（water level=8）填。', 'pools': pools, 'pools_note': '水只准在 cells_mod 這些格子（check_building.py 會查）。',
           'stand_ins': ['屋頂：SR2 往上看不到頂（牆到 y 186），這裡在 y 138 封平', '深淵底是海（和下層隧道 B 一樣），SR2 看不到底', '塔底東北角的碎石階：SR2 沒有，讓掉進水裡的人爬得回來', '碗形水盤：一圈圈圓盤疊起來', '粗鏈：細管', '長壁燈：壁龕燈', '發光珊瑚：珊瑚扇加隱形光源'],
           'not_built': ['會動的水閘下片、塔心三段', '14 號門上的 Batty 像', '南側小室的斷牆']}
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(stones.texts(doc), f, ensure_ascii=False, indent=1)
        f.write('\n')


def build(root=''):
    random.seed(17)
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
        c -= {p for p in c if p in CUT}


def main():
    opt = dict(a[2:].split('=', 1) for a in sys.argv[1:] if a.startswith('--') and '=' in a)
    build(opt.get('root', ''))
    P = np.array(list(G))
    lo, size = P.min(0), np.ptp(P, 0) + 1
    empty = np.zeros(size, np.int8)
    local = lambda d: {tuple(int(v) for v in np.array(p) - lo): v for p, v in sorted(stones.ours(d).items())}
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
