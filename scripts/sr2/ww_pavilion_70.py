"""The Waterworks' central pavilion at 70%, to sr2_bld/ww_pavilion.nbt.

SR2's cellWaterWorks_CentralPavilion (zoneLabStrandEntrance); sizes measured in the model. Frame and helpers: ww_corridor_70.py and on.

A deep shaft over the sea (surface at 51), x -130..-65, z 200..272, ceiling 140: coves of radius 10 in the north, west and east, an S in the south.
  walls     from 82 up: north z 204, a hollow quarter round in the north-west (radius 10), a slanting wall in the north-east, east x -67, the tower's round
            (radius 17) in the south-east, south z 267, west x -126. Below: west x -130, south z 262
  gallery   in the north-east and the east, y 66..77, columns before ww_lower_c's swirl windows
  islands   the great one (-106, 243), top 78, with the rune button's steps; two low ones, 58 and 60
  north     gem door 8 (ww_lower_a): a balcony at 69, stairs down by a landing at 64 to the island at 60
  west      rune gate 7 (ww_courtyard), floor 84, over broken steps; two round planters above it, behind the southern one a broken swirl window, open to the courtyard's upper gallery;
            the bay round the opening of the courtyard's upper room
  south     a gallery at 75 to the tower's round hole; seven grates, two rows of planters, a glowing pipe

Run from the root of the repo: python -I scripts/sr2/ww_pavilion_70.py [--out=<.nbt>] [--with-mechs=<.nbt>] [--root=<folder>] [--dry=1]
"""
import sys, os, json, random
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from concurrent.futures import ProcessPoolExecutor
import numpy as np
from scipy import ndimage
import sr2_building, check_building
import ww_stones as stones
import ww_corridor_70 as ww
import ww_strand_70 as st
import ww_lower_c_70 as low
import ww_lining as lin
import ww_gate
from ww_lining import Round, Box, Dome, Bowl
from ww_lower_c_70 import CUT, PANES, TAKEN, T, S, TO, TF, GALLERY, NORTH, ALONG, at, bar, arc, steel_box, swirl, pane, trough, legs, upright
from ww_corridor_70 import G, MECH, POOLS, L, WATER, FLAT, SIX, add, put, ivy, kelp, reef, log
from ww_strand_70 import paint, AIR, WALL, STONE, FLOOR, STEEL, SAND, ROCK, DUSK, LILAC
from ww_courtyard_70 import tree
import pipe_lines

KIND = st.KIND
SBLD = 'src/main/resources/data/mcslime/structure/sr2_bld/'
OUT = SBLD + 'ww_pavilion.nbt'
LO, HI = np.array((-136, 40, 190)), np.array((-58, 146, 278))
st.LO, st.HI, ww.HI = LO, HI, HI
UP = (0, 1, 0)
BOT, SEA, STEP, SPRING, TOP = 45, 51, 82, 130, 140               # the sea's floor and surface; where the upper walls begin; the vaults
TIERS = ((BOT, 62, 'stone'), (62, 84, 'pale'), (84, 109, 'lilac'), (109, 113, 'pale'), (113, 127, 'lilac'), (127, 141, 'pale'))
NW, NE, NE_R, SE, SE_R = (-111, 214), (-92, 198), 6, (-62, 261), 17
EAST, WEST = -67, -125                                        # the upper walls; ww_courtyard's outside lies right behind the western one
ISLAND = (-106, 243)                                           # the great one
LOW_A, LOW_B = (-101, 218, 6.5, 58), (-92, 224, 6.5, 60)
DAIS = (-115, 244, 3, 79)                                      # the rune button's
BALCONY = (-118, -104, 64, 69, 204, 210)
LANDING = (-94, -88, 58, 64, 204, 210)
DOOR8 = (-109.5, 73, 4.5)                                       # x, y, r
GATE7 = ww_gate.Gate(-125, -128, -127, 244, 84, True)          # in the west wall (WEST); its leaf fills the opening
BAY = (-117, 117, 134, 219, 237)                               # its face, from y, to y, z
BASINS = [('7 號門上花台（北）', 247), ('7 號門上花台（南）', 262)]            # round (WEST, z), radius 6, top 101
WINDOW = (101, 111, 257, 266)
COLUMNS = [(WEST, 220), (-111, 204), (-86.2, 200.1), (EAST, 209.75), (EAST, 244)]
SMALL = [('z', -104, 204), ('z', -97, 204), ('x', EAST, 219), ('x', EAST, 226), ('x', EAST, 233)]       # little arched windows, at 103 and at 117
# where the thick pipes go into the tower: SR2's connectors, square blocks of steel that give the round wall a flat face. x, y, z from, to
CONNECTORS = [(-77, -60, 116, 123, 245, 257), (-81, -72, 110, 117, 250, 262), (-78, -60, 65, 72, 246, 253)]
BUTTRESSES = [(-125, -121), (-83, -79)]                        # SR2's quarter arches against the south wall: x from, to
BUTTRESS = (72, 270.5, 10, 13.5)                               # their middle (y, z), inner and outer radius
# wall planters: a point of the wall in their middle, how it looks, half their length, how deep, y, what grows there
SLANT = tuple(at(48, TF)[::2])
TROUGHS = [((-101, 0, 267), (0, 0, -1), 16, 1.75, 90, 'pink'), ((-101, 0, 267), (0, 0, -1), 16, 1.75, 97, 'blue')] \
    + [(p, n, 3, 1.75, y, 'blue') for y in (90, 97) for p, n in (((-100, 0, 204), (0, 0, 1)), ((SLANT[0], 0, SLANT[1]), tuple(-NORTH)), ((EAST, 0, 220), (-1, 0, 0)), ((EAST, 0, 233), (-1, 0, 0)))] \
    + [((WEST, 0, 230), (1, 0, 0), 3, 1.75, 90, 'pink'), ((WEST, 0, 257), (1, 0, 0), 3, 1.75, 90, 'pink')]
LAMPS = [((x, 71.75, 204), (0, 0, 1)) for x in (-116.25, -102.75)]       # SR2's round orange ones; two more by gate 7 (ww_gate)
MEDALS = [('z', 204, 1, 73, -109.5, 6.75, True)]
GRATES = [(x, 84, 1.25) for x in (-116, -101, -94, -87)] + [(x, 107.5, 1.5) for x in (-112, -101, -90)]        # in the south wall


def step_of(r):
    """degrees a flat piece covers: about a block of the round, a whole number of them to the quarter"""
    return 90 / max(2, int(np.ceil(np.pi * r / 2 - .02)))


def tiers(y0, y1):
    return [(max(a, y0), min(b, y1), s) for a, b, s in TIERS if min(b, y1) > max(a, y0)]


def out_of_s(y, z):
    """not in the roof's southern swell"""
    return (z > 257) | (np.hypot(y - TOP, z - 257) > 11)


def shapes():
    solid = dict(half=False, solid='in', long=1)
    out = []
    # walls
    for a, b, stone in tiers(STEP, SPRING):
        out.append(Round('north-west', (NW[0], a, NW[1]), UP, 'y', 10, a, b, step_of(10), stone, half=False, long=1, when=lambda x, y, z: (x < NW[0]) & (z < NW[1])))
        out.append(Round('west corner', (-127, a, 214), UP, 'y', 6, a, b, step_of(6), stone, when=lambda x, y, z: (x > WEST - .01) & (z > 214), **solid))
    for a, b, stone in tiers(BOT, SPRING):
        out.append(Round('north-east', (NE[0], a, NE[1]), UP, 'y', NE_R, a, b, step_of(NE_R), stone, when=lambda x, y, z: (x > NE[0]) & (z > NE[1]) & (T(x, z) < TF), **solid))
    for a, b, stone in tiers(BOT, TOP + 1):
        out.append(Round('tower', (SE[0], a, SE[1]), UP, 'y', SE_R, a, b, step_of(SE_R), stone, when=lambda x, y, z: (x < SE[0]) & (z < SE[1]), **solid))
    behind = low.t_from(TF)
    out += [Box('slant', (behind,), BOT - 6, 66, 'in'), Box('slant', (behind,), 77, TOP + 6, 'in'), Box('slant', (behind, low.s_to(GALLERY)), 65.9, 77.1, 'in'), Box('slant', (low.t_from(TO),), 65.9, 77.1, 'in')]
    out.append(Round('corbel', (WEST, 77, 213), (0, 0, 1), 'z', 5, 213, 262, 11.25, half=False, long=1, when=lambda x, y, z: (x < WEST) & (y > 77)))
    # the roof
    zn, xw, xe = NW[1], NW[0], EAST - 10
    out += [Round('cove', (xw, SPRING, zn), (1, 0, 0), 'x', 10, xw, xe, step_of(10), half=False, when=lambda x, y, z: (y > SPRING) & (z < zn)),
            Round('cove', (xw, SPRING, zn), (0, 0, 1), 'z', 10, zn, 257, step_of(10), half=False, when=lambda x, y, z: (y > SPRING) & (x < xw)),
            Round('cove', (xe, SPRING, zn), (0, 0, 1), 'z', 10, zn, 257, step_of(10), half=False, when=lambda x, y, z: (y > SPRING) & (x > xe)),
            Dome('roof corner', (xw, SPRING, zn), 10, lambda x, z: (x < xw) & (z < zn), step_of(10)), Dome('roof corner', (xe, SPRING, zn), 10, lambda x, z: (x > xe) & (z < zn), step_of(10)),
            Round('south cove', (WEST, 119, 257), (1, 0, 0), 'x', 10, WEST, EAST, step_of(10), half=False, when=lambda x, y, z: (y > 119) & (z > 257) & ((x < -79) | (z < 261))),
            Round('swell', (WEST, TOP, 257), (1, 0, 0), 'x', 11, WEST, EAST, step_of(11), solid='in', half=False, when=lambda x, y, z: (y < TOP) & (z < 257))]
    # ways
    floor = lambda y: ((0, -1, 0), -y)
    out += GATE7.rounds(step_of(GATE7.r / 16))
    x, y, r = DOOR8
    out.append(Round('door 8', (x, y, 198), (0, 0, 1), 'z', r, 198, 204, step_of(r), long=1, clip=(floor(69),)))
    out.append(Round('bay door', (-119, 125, 228), (1, 0, 0), 'x', 4, -119, BAY[0], step_of(4), half=False, long=1, clip=(floor(122),)))
    out.append(Bowl('bay foot', (WEST, BAY[1], 228), 8.8, 7, when=lambda x, y, z: x > WEST))
    for run, a, b in SMALL:
        for y in (103, 117):
            if run == 'z':
                out.append(Round('small window', (a, y + 3, b - 1), (0, 0, 1), 'z', 1, b - 1, b, 22.5, long=1, clip=(floor(y),)))
            else:
                out.append(Round('small window', (a, y + 3, b), (1, 0, 0), 'x', 1, a, a + 1, 22.5, long=1, clip=(floor(y),)))
    # what stands in it
    x, z = ISLAND
    for r, a, b, stone in ((8, BOT, 57, 'stone'), (5.5, 57, 73, 'pale'), (8, 73, 77, 'pale'), (8, 77, 78, 'floor')):
        out.append(Round('island', (x, a, z), UP, 'y', r, a, b, step_of(r), stone, **solid))
    for x, z, r, top in (LOW_A, LOW_B):
        for q, a, b, stone in ((r, BOT, top - 4, 'stone'), (r, top - 4, top - 1, 'pale'), (r, top - 1, top, 'floor')):
            out.append(Round('low island', (x, a, z), UP, 'y', q, a, b, step_of(q), stone, **solid))
    x, z, r, top = DAIS
    out += [Round('dais', (x, 74, z), UP, 'y', r, 74, top, step_of(r), 'pale', **solid), Bowl('dais foot', (x, 74, z), r - .3, 2.9)]
    for _, z in BASINS:
        front = lambda x, y, z: x > WEST
        out += [Round('basin', (WEST, 98, z), UP, 'y', 6, 98, 100, step_of(6), 'pale', when=front, **solid), Round('basin', (WEST, 100, z), UP, 'y', 6, 100, 101, step_of(6), 'indigo', when=front, **solid), Bowl('bowl', (WEST, 98, z), 5.7, 2.9, when=front)]
    for x, z in COLUMNS:
        for r, a, b in ((2.5, 82, 84), (2, 84, 87), (1.4, 87, 107), (2, 107, 110), (1.4, 110, 126), (2, 126, 130)):
            out.append(Round('column', (x, a, z), UP, 'y', r, a, b, step_of(r) if r > 2 else 22.5, 'pale', **solid))
        out.append(Bowl('column foot', (x, 82, z), 2.2, 2.4))
    for x, z in GALLERY_POSTS:
        out += [Round('post', (x, a, z), UP, 'y', r, a, b, 30, **solid) for r, a, b in ((.9, 66, 67), (.65, 67, 76), (.9, 76, 77))]
    for x0, x1, y0, y1, z0, z1 in CONNECTORS:
        out.append(lin.Box('connector', [((1, 0, 0), x1), ((-1, 0, 0), -x0), ((0, 0, 1), z1), ((0, 0, -1), -z0)], y0, y1, 'in'))
    y, z, r0, r1 = BUTTRESS
    for a, b in BUTTRESSES:
        out.append(Round('buttress', (a, y, z), (1, 0, 0), 'x', r1, a, b, step_of(r1), when=lambda x, Y, Z, y=y, z=z: (Y > y) & (Z < 267.2) & (np.hypot(Y - y, Z - z) > r0), **solid))
    for p, n, half, deep, y, _ in TROUGHS:
        n = np.array(n, float)
        w, c = np.cross((0, 1., 0), n), np.array(p, float)
        out.append(Box('trough', [(w, w @ c + half), (-w, -(w @ c) + half), (n, n @ c + deep), (-n, -(n @ c) + .5)], y, y + 1, 'in'))
    return out


GALLERY_POSTS = [tuple(at(s, TF + 1.8)[::2]) for s in (33.6, 56, 81)] + [(EAST + .8, z) for z in (211, 219.25, 231.5, 242)]


def stairs(x, z):
    """the steps' height, 0 where there are none; the blocks under them go down three"""
    i = lambda v: np.floor(v) + 1
    a = np.where((x > -104) & (x < -94) & (z > 205) & (z < 210), 69 - .5 * i(x + 104), 0)
    b = np.where((x > -93) & (x < -89) & (z > 210) & (z < 219), 64 - .5 * np.minimum(i(z - 210), 8), 0)
    c = np.where((x > WEST) & (x < WEST + 6) & (z > 240) & (z < 249), 84 - .5 * np.maximum(i(x - WEST) - 2, 0), 0)
    return a + b + c


def flat(p):
    """the open space whose sides lie along the axes"""
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    b = lambda x0, x1, y0, y1, z0, z1: (x > x0) & (x < x1) & (y > y0) & (y < y1) & (z > z0) & (z < z1)
    a = b(-125, EAST, BOT, STEP + .1, 204, 262) | b(-130, WEST + .1, BOT, 77.1, 213, 262)
    a |= b(-92, EAST, BOT, SPRING + .1, 198, 204.1) | b(WEST, EAST, STEP, SPRING + .1, 214, 267) | b(NW[0], EAST, STEP, SPRING + .1, 204, 214.1)
    a |= b(WEST, EAST, 75, STEP + .1, 261.9, 267)                 # the south gallery
    a &= ~b(-127, EAST + 1, 119, SPRING + 1, 257, 268)
    a |= b(NW[0], EAST - 10, SPRING, TOP, 213.9, 257.1)
    a &= ~(b(NW[0] + 2, NW[0] + 4, 138, TOP + 1, 213, 258) | b(-85, -83, 138, TOP + 1, 213, 258))           # two beams
    a |= b(EAST - .1, -64, 66, 77, 209, 243)                    # before the windows
    a &= ~b(-79, -60, BOT - 1, TOP + 1, 261, 268)
    a |= b(-84, -77, 75, 81, 262, 272)                         # to the tower's hole
    y0, y1, z0, z1 = WINDOW
    a |= b(-128, WEST + .1, y0, y1, z0, z1)
    a &= ~b(-127, BAY[0], *BAY[1:])
    for q in (BALCONY, LANDING):
        a &= ~b(*q)
    h = stairs(x, z)
    return a & ~((h > 0) & (y < np.floor(h)) & (y > np.floor(h) - 3))


ALL = shapes()
OUTS, INS = [o for o in ALL if o.solid == 'out'], [o for o in ALL if o.solid == 'in']
by = lambda name: [o for o in ALL if o.name == name]
QUARTERS = low.QUARTERS
REACH = {id(o): o.reach() for o in ALL if isinstance(o, (Round, Bowl))}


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
    """where the next building begins"""
    way = (x < -128) & (z > 239) & (z < 250) & (y > 82) & (y < 99) | (x < -128) & (z > 255) & (z < 268) & (y > 99) & (y < 113) | (x < -119) & (z > 221) & (z < 235) & (y > 120) & (y < 131)
    way = way | (z < 198) & (x > -115) & (x < -104) & (y > 67) & (y < 80) | (x > -77) & (z > 266) & (y > 73) & (y < 83)
    return way | (y > 63) & (y < 80) & (S(x, z) > GALLERY - 3) & (z < 247) & ((T(x, z) > TO - 1.5) | (x > -64))


def tile(at_):
    """lin.sort_cells for one upright piece of the building, with the shapes that come near it"""
    lo, hi = np.array(at_[:3]), np.array(at_[3:])
    near = [o for o in OUTS + INS if id(o) not in REACH or ((REACH[id(o)][0] <= hi + 3) & (REACH[id(o)][1] >= lo - 3)).all()]
    return lin.sort_cells(near, flat, lo, hi)


def sorted_cells(size=20, workers=8):
    """(cut, open): several processes share the cells"""
    import ww_pavilion_70 as me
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
    hull = ndimage.binary_dilation(seen_, near) & ~ends(g[..., 0], g[..., 1], g[..., 2])
    for f in ('ww_courtyard', 'ww_lower_a', 'ww_lower_b', 'ww_lower_c', 'ww_tower', 'ww_upper'):       # those are there first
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
    deck = lambda x0, x1, z0, z1, y: paint(FLOOR, (x0, x1, y - 2, y, z0, z1), over=old)
    deck(BALCONY[0], BALCONY[1], 196, BALCONY[5], 69)
    deck(LANDING[0], LANDING[1], LANDING[4], LANDING[5], 64)
    deck(-128, -76, 262, 273, 75)
    deck(-129, WEST + 1, 239, 250, 84)
    deck(-121, -116, 222, 234, 122)
    for x, z, r, top in (LOW_A, LOW_B, (*ISLAND, 8, 78), DAIS):
        paint(FLOOR, (x - r, x + r, top - 1, top, z - r, z + r), over=old)
    for x0, x1, z0, z1 in ((-104, -94, 205, 210), (-93, -89, 210, 218), (WEST, WEST + 6, 240, 249)):
        for x in range(x0, x1):
            for z in range(z0, z1):
                y = float(stairs(x + .5, z + .5))
                paint(FLOOR, (x, x + 1, np.floor(y) - 1, np.floor(y), z, z + 1), over=old)
                paint(FLOOR, (x, x + 1, np.floor(y), y, z, z + 1), over=[AIR])
    paint(FLOOR, (-112, -111, 78, 78.5, 242, 246), over=[AIR])


# --- what the parts show ---

def sheet(c, way):
    x, y, z = c[0] + .5, c[1], c[2] + .5
    if way == 'up':
        if low_trough(c) or y == 100 and x < WEST + 7 and np.hypot(x - WEST, z - BASINS[0][1]) < 5.2:
            return 'sr2_sand'
        if y == 65 and (T(x, z) > TF - 2 or x > EAST - 1):
            return 'labyrinth_wine_brick'
        return 'labyrinth_wine_brick' if y in (68, 63, 74, 78, 77, 59, 57, 83, 121) else 'labyrinth_pale_brick'
    return 'labyrinth_lilac_brick' if low_trough(c) else 'labyrinth_pale_brick'


def low_trough(c):
    q = np.array(c) + .5
    return any(c[1] == p[4] and abs((q - p[0]) @ np.cross((0, 1., 0), p[1])) < p[2] + 1 and abs(((q - p[0]) * (1, 0, 1)) @ np.array(p[1], float)) < 2.4 for p in TROUGHS)


# the broken window (SR2's labyWater_gate01, in envLabyrinthBronzeTrim01): its upper part stands, the lower quarter lies on the basin before it, and
# who comes along the courtyard's upper gallery walks out through the hole. Heights and radii in blocks, u along the wall from the south end
BRONZE = {'metal': 'bronze', 'both': True}
HOLE = (98.7, 7.4)                                             # the round of the hole: its middle's height, on the north end of the window; radius
FALLEN = (np.array((-127.8125, 101, 257.875)), 7.0)            # the corner of the piece that lies there, its radius
LYING = {}


def in_hole(y, z):
    return np.hypot(z - WINDOW[2], y - HOLE[0]) < HOLE[1]


def fallen(x, z, r=FALLEN[1]):
    c = FALLEN[0]
    return (x > c[0]) & (z > c[2]) & (np.hypot(x - c[0], z - c[2]) < r)


def pane_cells():
    """what the window takes of each cell it is in, and what lies before it"""
    y0, y1, z0, z1 = WINDOW
    for y in range(y0, y1):
        for z in range(z0, z1):
            c = (WEST - 1, y, z)
            g = np.array(c) + QUARTERS
            post = (g[:, 2] < z0 + .5) | (g[:, 2] > z1 - .5)
            hit = post | (np.abs(QUARTERS[:, 0] - .625) < .1) & ~in_hole(g[:, 1], g[:, 2])
            if c in TAKEN or in_hole(g[:, 1], g[:, 2] + .5).all() and not post.any():
                continue
            CUT.setdefault(c, 'leg')
            ww.INSIDE.discard(c)
            G.pop(c, None)
            PANES[c] = sum(1 << int(j) for j in np.flatnonzero(hit))
    c, r = FALLEN
    for x in range(int(np.floor(c[0])), int(np.ceil(c[0] + r))):
        for z in range(int(c[2]), int(np.ceil(c[2] + r))):
            g = np.array((x, 101, z)) + QUARTERS
            hit = fallen(g[:, 0], g[:, 2]) & (QUARTERS[:, 1] < .25)
            if hit.any():
                LYING[x, 101, z] = sum(1 << int(j) for j in np.flatnonzero(hit))
                if (x, 101, z) not in PANES:
                    assert (x, 101, z) not in TAKEN, (x, z)
                    CUT.setdefault((x, 101, z), 'leg')
                    ww.INSIDE.discard((x, 101, z))
                    G.pop((x, 101, z), None)


def broken_window(L_):
    y0, y1, z0, z1 = WINDOW
    n, w, up, high = np.array((1., 0, 0)), np.array((0, 0, -1.)), np.array((0, 1., 0)), np.array((0, 0, 1.))
    corner, far = np.array((WEST, y1, z1), float), np.array((WEST, HOLE[0], z0), float)

    def post(z, a, b, wide, deep, front):
        for i in range(int(np.ceil(b - a))):
            size = int(round(min(1, b - a - i) * 16))
            steel_box(L_, np.array((WEST * 16 + front - deep / 2, (a + i) * 16 + size / 2, z * 16)), n, high, (size, wide, deep), **BRONZE)
    # what stands: a frame, an arch before it, a quarter of openwork in the upper corner, the round edge of the hole; the depths as in low.swirl
    bar(L_, (WEST, y1 - .1875, z1), (WEST, y1 - .1875, z0), n, 6, 12, 0, **BRONZE)
    mid = (z0 + z1) / 2
    for z in (z0, z1):
        way = 1 if z == z0 else -1
        post(z + way * .1875, 106, y1 - .375, 6, 12, 0)
        post(z + way * .25, y0, 106, 8, 17, 3)
    arc(L_, (WEST, 106, mid), w, n, (z1 - z0) / 2 - .25, 8, 17, 3, 0, 180, **BRONZE)
    openwork(L_, corner, w, up, n, 5.7, (3.5, 2.5), 3.5, 270, -2, 8)
    arc(L_, far, w, n, HOLE[1], 7, 8, -2, 90, 180 - np.degrees(np.arcsin((y0 - HOLE[0]) / HOLE[1])), **BRONZE)
    low.fill(L_, (WEST, y0, z1), w, z1 - z0, y1 - y0, n, -6, lambda *q: low.GLAZED,
             lambda u, v: ((np.hypot(u, y1 - y0 - v) < 2.5) | (np.hypot(u, y1 - y0 - v) > 5.7)) & ~in_hole(y0 + v, z1 - u))
    # what fell: a quarter of a disc, flat on the stone
    c, r = FALLEN
    x_ = np.array((1., 0, 0))
    flat_ = {'up': (0, 0, 1.), **BRONZE}
    openwork(L_, c, x_, high, up, r, (4.7, 2.9, 1.5), 4.7, 0, 4, 5, flat_)
    for way, side, top in ((x_, high, 6), (high, x_, 5)):
        for i in range(int(r)):
            steel_box(L_, c * 16 + way * (i * 16 + 8) + up * top / 2, up, side, (16, 5, top), **BRONZE)
    low.fill(L_, c, x_, int(r), int(r), up, 1, lambda *q: low.GLAZED, lambda u, v: (np.hypot(u, v) > 2.9) & (np.hypot(u, v) < 4.7), up=high)


def openwork(L_, c, w, up, n, r, bands, inner, turn, front, deep, look=BRONZE):
    """a quarter of a disc from c, from the angle turn on: its bands, and a wave between the outer two (inner: the second)"""
    for q in (r, *bands):
        arc(L_, c, w, n, q, 7, deep, front, turn, turn + 90, **look)
    k, small = 5, (r - inner) * .32
    for i in range(k):
        deg = turn + 90 * (i + .5) / k
        out = np.cos(np.radians(deg)) * w + np.sin(np.radians(deg)) * up
        arc(L_, c + out * (r - .2 if i % 2 else inner + .2), w, n, small, 4, deep - 4 if n[1] < .5 else deep, front - 2, deg + (90 if i % 2 else -90), deg + (270 if i % 2 else 90), **look)


def medals():
    """each as the frame of a round that is not there; the cells before the wall that take its stones"""
    out = []
    for run, at_, way, y, q, r, half in MEDALS:
        o = Round('medal', (at_, y, q) if run == 'x' else (q, y, at_), (1, 0, 0) if run == 'x' else (0, 0, 1), run, r, at_ - 1, at_ + 1, step_of(r), 'pale', half=half)
        front = at_ if way > 0 else at_ - 1
        for a in range(int(-r) - 3, int(r) + 3):
            for h in range(0 if half else int(-r) - 3, int(r) + 3):
                c = (front, int(np.floor(y)) + h, int(np.floor(q)) + a) if run == 'x' else (int(np.floor(q)) + a, int(np.floor(y)) + h, front)
                p = np.array(c) + .5
                d = np.hypot(p[1] - y, (p[2] if run == 'x' else p[0]) - q)
                if r - .8 < d < r + 1.8 and c in ww.INSIDE and c not in G:
                    CUT.setdefault(c, 'leg')
                    ww.INSIDE.discard(c)
        out.append((o, at_, way))
    return out


RINGS = []


def linings():
    """twice: what stands out into cells no curve cuts gets those cells too"""
    pane_cells()
    RINGS.extend(medals())
    for c in GATE7.front_cells():
        if c in ww.INSIDE and c not in G:
            CUT.setdefault(c, 'leg')
            ww.INSIDE.discard(c)
    lost = lay(False)
    more = {c for c in lost if c not in CUT and (c not in G or 'minecraft:light[' in G[c]) and c not in MECH and (c in ww.INSIDE or any(add(c, d) in ww.INSIDE for d in SIX)) and c not in TAKEN and not ends(*(np.array(c) + .5))}
    ww.INSIDE.difference_update(more)
    CUT.update({c: 'leg' for c in more})
    for c in more:
        G.pop(c, None)
    lost = lay(True)
    print('cells more for what stands out:', len(more), 'no cell:', sorted({c for c in lost if c not in CUT})[:20], 'no place in one:', sorted({c for c in lost if c in CUT})[:20])


FLATS = {f: {'uv': [4, 4, 5, 5], 'texture': '#steel_' + k} for f, k in (('south', 'mid'), ('up', 'light'), ('down', 'deep'))}


def round_bar(L_, c, r, a0, a1, y, inward, deep=4, **look):
    """a steel strip along an upright round wall: a0, a1 in degrees from +x to +z; inward: the wall is hollow"""
    k = max(1, int(np.ceil(np.radians(abs(a1 - a0)) * r - .02)))
    for i in range(k):
        phi = np.radians(a0 + (a1 - a0) * (i + .5) / k)
        n = np.array((np.cos(phi), 0, np.sin(phi))) * (-1 if inward else 1)
        size = int(np.ceil(2 * (r * 16 + (0 if inward else 4)) * np.tan(np.radians(abs(a1 - a0)) / k / 2)))
        m = np.array((c[0] * 16, y * 16, c[1] * 16)) + np.abs(r * 16) * np.array((np.cos(phi), 0, np.sin(phi))) + n * (3.5 - deep / 2 - i % 2)
        steel_box(L_, m, n, np.array((0, 1., 0)), (size, 6 - i % 2 * 2, deep), **look)


def plate(L_, m, n, out, size, picture, lift=0.0, sides=True):
    """a piece before a wall that looks along n: size: along, outward (out), deep (whole px); m: the middle of its back, blocks; lift: px before that"""
    Q = np.stack([np.cross(out, n), out, n], 1)
    wide, high, deep = size
    f = {'south': {'uv': [0, 0, min(16, wide), min(16, high)], 'texture': picture}}
    if sides:
        f |= {k: {'uv': [0, 0, 16, 2], 'texture': picture} for k in ('up', 'down')} | {k: {'uv': [0, 0, 2, 16], 'texture': picture} for k in ('east', 'west')}
    L_.box(np.array(m, float) * 16 + n * (lift + deep / 2), Q, size, f, np.array(m, float) * 16 + n)


def grate(L_, x, y, r):
    """SR2's round grate in the south wall: a ring, an S in it"""
    c, w, s = np.array((x, y, 267.)), np.array((1., 0, 0)), np.array((0, 0, -1.))
    arc(L_, c, w, s, r, 7, 6, 6, 0, 360)
    for turn in (0, 180):
        arc(L_, c + ((r / 2 if turn else -r / 2), 0, 0), w, s, r / 2, 5, 4, 4 if turn else 2, turn, turn + 180)


def steelwork(L_):
    e, w, n, s = np.array((-1., 0, 0)), np.array((1., 0, 0)), np.array((0, 0, 1.)), np.array((0, 0, -1.))
    x0, x1 = at(S(-86.2, 200.1), TF)[0], EAST
    for y in (90.5, 98.5):
        bar(L_, (NW[0], y, 204), (NE[0], y, 204), n, 8, 4, 3)
        round_bar(L_, NW, 10, 180, 270, y, True)
        round_bar(L_, NE, NE_R, 80, 20, y, False)
        a, b = np.array((x0, y, (x0 + 383 - TF) / 2)), np.array((x1, y, (x1 + 383 - TF) / 2))
        bar(L_, a, b, -NORTH, 8, 4, 3)
        bar(L_, (EAST, y, 244), (EAST, y, 210), e, 8, 4, 3)
        round_bar(L_, SE, SE_R, 180, 254, y, False)
        bar(L_, (-79, y, 267), (WEST, y, 267), s, 8, 4, 3)
        if y < 95:
            bar(L_, (WEST, y, 267), (WEST, y, 252), w, 6, 4, 2)
            bar(L_, (WEST, y, 237), (WEST, y, 220), w, 6, 4, 2)
    for _, z in BASINS:
        for y in (98, 100.9375):                              # SR2's two hoops, the upper one over the edge of the stone: bronze below the broken window, as that is
            round_bar(L_, (WEST, z), 6, -90, 90, y, False, 4 if y == 98 else 7, ends=True, **({'metal': 'bronze'} if z == BASINS[1][1] else {}))
    for q in GRATES:
        grate(L_, *q)
    for q in LAMPS:
        ww_gate.lamp(L_, *q)
    broken_window(L_)


def walls(L_):
    """the slanting wall: before the gallery, over it, under it"""
    a = float(at(S(-86.4, 199.9), TF)[0])
    X = lambda s: at(s, TF)[0]
    for y0, y1, x0 in ((BOT, 66, a), (66, 77, a), (77, 136, a)):
        L_.wall(at(56, TF), -NORTH, x0, X(GALLERY) if y0 == 66 else EAST, y0, y1, lambda y: next(s for u, v, s in TIERS if u <= y < v))
    L_.wall(at(GALLERY, TO), ALONG, *sorted((at(GALLERY, TO)[2], at(GALLERY, TF)[2])), 66, 77)


def buttresses(L_):
    """the under side of the quarter arches, their sides, and a row of stones along either edge"""
    y, z, r0, r1 = BUTTRESS
    there = lambda x, Y, Z: (Y > y) & (Z < 267)
    g = (np.arange(16) + .5) / 16
    for a, b in BUTTRESSES:
        L_.pieces(Round('buttress under', (a, y, z), (1, 0, 0), 'x', r0, a, b, step_of(r0), half=False, long=1, when=there))
        for t, side, face in ((a, -1, 'west'), (b, 1, 'east')):
            if (t + side * .5 < WEST) or t == b == BUTTRESSES[1][1]:       # a wall is there
                continue
            layer = t if side < 0 else t - 1
            for c in sorted(L_.cut):
                if c[0] != layer or not (y <= c[1] < y + r1 + 1 and z - r1 - 1 < c[2] < 267):
                    continue
                d = np.hypot(c[1] + g[:, None] - y, c[2] + g[None] - z)
                for y0, y1, z0, z1 in lin.strips((d > r0) & (d < r1)):
                    L_.els[c].append({'from': [0, y0, z0], 'to': [16, y1, z1], 'shade_direction_override': 'up', 'faces': {face: {'uv': lin.PLAIN['pale'](z0, z1, y0, y1), 'texture': f'#pale@{lin.light(lin.WAY[face])}', 'cullface': face}}})
            L_.fill, kept = lambda *_: None, L_.fill                # frame would fill the wall round it, and there is none
            for r in (r0, r1 - 1):
                L_.frame(Round('buttress edge', (t, y, z), (1, 0, 0), 'x', r, a, b, step_of(r), half=False, long=1, when=there), t, side)
            L_.fill = kept


def lay(last):
    faces = []
    d8, bay = (by(n)[0] for n in ('door 8', 'bay door'))
    faces += [(d8, *v) for v in upright(d8, 198, 204, 69, 203)]
    for o in by('small window'):
        faces += [(o, *v) for v in upright(o, o.t0, o.t1, int(-o.clip[0][1]), int(o.t0))]
    L_ = lin.Lining(set(CUT))
    L_.loose = .3
    hid = lambda o_, q: any(b is not o_ and b.within(np.array((q[0], (o_.t0 + o_.t1) / 2, q[2])), .02) for b in INS if o_.run == 'y')
    for o in ALL:
        if isinstance(o, Round):
            L_.pieces(o, hid if o.solid == 'in' else None)
        elif isinstance(o, Bowl):
            L_.bowl(o)
        elif isinstance(o, Dome):
            L_.dome(o)
    for o, c, inner, y in faces:
        L_.jamb(c, inner, y, o.stone, o.tone)
    back = by('gate back')[0]
    for o, t, way, y0 in ((back, -128, -1, 84), (d8, 204, 1, 69)):
        L_.frame(o, t, way)
        legs(L_, o, t, way, y0)
    GATE7.surround(L_)
    L_.frame(bay, BAY[0], 1)
    for o, t, way in RINGS:
        L_.frame(o, t, way)
    walls(L_)
    buttresses(L_)
    steelwork(L_)
    for p, n, half, deep, y, kind in TROUGHS:
        trough(L_, p, n, half, deep, y, green='!mcslime:block/labyrinth_lilac_brick', rim='!mcslime:block/labyrinth_wine_brick')
        n = np.array(n, float)
        for i in range(int(half * 2)):
            q = np.array(p, float) * (1, 0, 1) + np.cross((0, 1., 0), n) * (i + .5 - half) + n * deep * .5 + (0, y + 1.5, 0)
            c = tuple(int(v) for v in np.floor(q))
            if c in L_.els:
                L_.cross(c, 'mcslime:block/labyrinth_coral_fan' if kind == 'blue' else 'minecraft:block/brain_coral', np.round((q - np.array(c) - .5) * 16))
            elif not last:
                L_.lost.append(c)
    if not last:
        return L_.lost
    stone = sorted(CUT)                                       # the parts' numbers go by it
    bits = lids(L_, stone)
    whole = (1 << 64) - 1
    for c in stone:
        if c in PANES:
            bits[c] = PANES[c]
        bits[c] |= LYING.get(c, 0)
        if GATE7.back - 1 < c[0] <= GATE7.wall and abs(c[2] + .5 - 244) < 10 and 83 < c[1] < 95:
            bits[c] |= GATE7.bits(c)
        G[c] = lin.part(L_.els[c], bits[c], 'glass' if c in PANES or any(f['texture'] == '#pane' for e in L_.els[c] for f in e['faces'].values()) else 'lamp' if ww_gate.lit(L_.els[c]) else 'wet' if c[1] < SEA and bits[c] != whole else 'stone')
        log['cells of round lining'] += 1
        log['of them with nothing drawn'] += not L_.els[c]
    for p, s in G.items():                                    # the pipes' ports: SR2's blue glowing water
        if s == PORT:
            G[p] = lin.part([{'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': {f: {'uv': [0, 0, 16, 16], 'texture': '!minecraft:block/packed_ice', 'cullface': f} for f in lin.WAY}}], whole, 'lamp')
    return L_.lost


def lids_of(cells):
    """for one lot of cells: their floors and ceilings, what is solid in them"""
    L_ = lin.Lining(set(cells))
    L_.lids(open_, sheet)
    return L_.els, lin.solid_bits(cells, open_)


def lids(L_, cells, size=10, workers=8):
    import ww_pavilion_70 as me
    lots, bits = {}, {}
    for c in sorted(cells):
        lots.setdefault(tuple(v // size for v in c), []).append(c)
    with ProcessPoolExecutor(workers) as pool:
        for els, b in pool.map(me.lids_of, lots.values(), chunksize=4):
            bits.update(b)
            for c, more in els.items():
                L_.els[c] += more
    return bits


def recolour():
    """the same courses as on the round walls"""
    for p, s in list(G.items()):
        if s != KIND[WALL]:
            continue
        x, y, z = p
        kind = next((k for a, b, k in TIERS if a <= y < b), 'stone' if y < BOT else 'pale')
        if BAY[1] - 1 <= y < BAY[2] and x < BAY[0] + 1 and 218 <= z < 238 or 98 <= y < 101 and x >= WEST and x < WEST + 7 or -118 <= x < -88 and z < 211 and 57 < y < 69:
            kind = 'pale'
        if any(run == 'z' and z == b - 2 and abs(x + .5 - a) < 1 or run == 'x' and x == a + 1 and abs(z + .5 - b) < 1 for run, a, b in SMALL) and (103 <= y < 107 or 117 <= y < 121):
            G[p] = KIND[STEEL]
        elif kind != 'pale':
            G[p] = KIND[STONE if kind == 'stone' else LILAC]


# --- water, furniture, plants ---

FALLS = {}


def rocks():
    """SR2's sea rocks along the foot of the walls, broken; steps by the low island so that who falls into the sea gets out (not SR2's)"""
    lumps = [(-131, 217, 6, 64), (-131, 226, 5, 60), (-131, 236, 6, 62), (-131, 246, 5, 58), (-131, 256, 8, 66), (-123, 262, 6, 61), (-113, 263, 5, 56), (-100, 263, 5, 53), (-90, 263, 6, 58), (-82, 259, 6, 60), (-76, 247, 5, 57), (-68, 238, 5, 56), (-68, 227, 6, 58), (-73, 209, 5, 55), (-85, 203, 5, 55)]
    for n, (x, z, r, top) in enumerate(lumps):
        for a in range(int(x - r) - 1, int(x + r) + 2):
            for b in range(int(z - r) - 1, int(z + r) + 2):
                d = np.hypot(a + .5 - x, b + .5 - z) / r
                if d >= 1:
                    continue
                h = BOT + (top - BOT) * (1 - d ** 1.6) * (.82 + .18 * np.sin(a * 1.9 + n) * np.cos(b * 1.6 - n))
                for y in range(BOT - 1, int(h)):
                    p = (a, y, b)
                    if p in ww.INSIDE and p not in G and p not in CUT:
                        G[p] = KIND[ROCK]
    x, z, r, top = LOW_A
    for i in range(8):
        phi = np.radians(150 + 13 * i)
        for q in (r + .9, r + 1.9):
            for turn in (-3, 3):
                a, b = (int(np.floor(v)) for v in (x + q * np.cos(phi + np.radians(turn)), z + q * np.sin(phi + np.radians(turn))))
                for y in range(BOT - 1, 51 + i):
                    p = (a, y, b)
                    if p in ww.INSIDE and p not in G and p not in CUT:
                        G[p] = KIND[ROCK if y < 50 + i else STONE]
    ww.INSIDE.difference_update(G)


def sea():
    cells = {p for p in ww.INSIDE if p[1] < SEA and p not in G}
    for p in cells:
        G[p] = WATER
    ww.INSIDE.difference_update(cells)
    POOLS['井底的海'] = cells | {p for p in G if 'waterlogged=true' in G[p]}
    for x, y, z in sorted(cells):
        if x % 5 == 0 and z % 5 == 0 and y in (46, 49):
            G[x, y, z] = 'minecraft:light[level=13,waterlogged=true]'


def grounds():
    old = (KIND[WALL], KIND[FLOOR], KIND[STONE], KIND[LILAC])
    for x, z, r, y in [(*ISLAND, 6, 77), (LOW_A[0], LOW_A[1], 4.6, 57), (LOW_B[0], LOW_B[1], 4.6, 59)] + [(WEST, BASINS[0][1], 5, 100)]:
        for a in range(int(x - r) - 1, int(x + r) + 2):
            for b in range(int(z - r) - 1, int(z + r) + 2):
                p = (a, y, b)
                if G.get(p) in old and p not in CUT and np.hypot(a + .5 - x, b + .5 - z) < r and a >= WEST:
                    G[p] = KIND[SAND]
    for x in range(WEST, -84):                                 # the south gallery's bed along the wall
        for z in (265, 266):
            if G.get((x, 74, z)) in old:
                G[x, 74, z] = KIND[SAND]


EDGE = ((0, 0), (1, 0), (2, 0), (3, 0), (4, 0), (4, 1), (4, 2), (4, 3), (4, 4), (3, 4), (2, 4), (1, 4), (0, 4), (0, 3), (0, 2), (0, 1))      # the parts of labyrinth_pipe_large


PORT = 'port'


def big_pipe(middle, a, b, rings=(), glow=(), way=None):
    """5 x 5 blocks round `middle` (the two other coordinates), from a to b; glow: (from, to) of its lit ports, on the side `way` = (0 or 1, 0 or 4)"""
    m = [int(np.floor(v)) for v in middle]
    for t in range(a, b):
        for k, (u, v) in enumerate(EDGE):
            p = (m[0] - 2 + u, t, m[1] - 2 + v)
            if p not in ww.INSIDE or p in G or p in CUT or p in MECH:
                continue
            lit = way and (u, v)[way[0]] == way[1] and 0 < (u, v)[1 - way[0]] < 4 and any(c <= t < d for c, d in glow)
            G[p] = PORT if lit else f'{L}pipe_large[axis=y,part={k},ring={"true" if t in rings else "false"},waterlogged={"true" if t < SEA else "false"}]'
            log['pipe'] += 1


def level_pipe(z, y, x0, x1, rings=(), glow=()):
    """the same along x, its ports on the north side"""
    for x in range(x0, x1):
        for k, (u, v) in enumerate(EDGE):
            p = (x, y - 2 + v, z - 2 + u)
            if p not in ww.INSIDE or p in G or p in CUT or p in MECH:
                continue
            lit = u == 0 and 0 < v < 4 and any(c <= x < d for c, d in glow)
            G[p] = PORT if lit else f'{L}pipe_large[axis=x,part={k},ring={"true" if x in rings else "false"}]'
            log['pipe'] += 1


def line(*pieces):
    """a bent 5-wide pipe of pipe_lines.py's pieces: (from, to, rings) a straight one, (where, out, lean) an elbow. Nothing of it may be missing but the straight ends in a round wall"""
    s = pipe_lines.Laid()
    for a, b, more, *axis in pieces:
        if isinstance(b, str):
            s.piece('large_elbow', a, b, more)
        else:
            s.straight(a, b, more, *axis, wide=True)
    for p, state in s.items():
        if p in ww.INSIDE and p not in G and p not in CUT and p not in MECH:
            G[p] = state
            log['pipe'] += 1
        else:
            log['pipe cells in a wall'] += 1
            if 'elbow' in state:
                print('an elbow is cut off at', p, G.get(p, 'part' if p in CUT else None))


def lid(cells):
    for p in cells:
        if p in ww.INSIDE:
            G[p] = L + 'sky_copper_grate'


def pipes():
    three = (-1, 0, 1)
    # out of the north wall under the balcony, up, a step south, up, into the room over door 7
    line(((-114, 61, 204), (-114, 61, 209), (204, 209)), ((-114, 61, 210), '+z', '+y'), ((-114, 86, 213), '+y', '+z'), ((-114, 89, 217), (-114, 89, 217), (217,), 2), ((-114, 89, 218), '+z', '+y'), ((-114, 116, 221), '+y', '-x'))
    big_pipe((-113.5, 213.5), 65, 86, (65, 78, 79, 85), ((67, 77),), (1, 4))
    big_pipe((-113.5, 221.5), 93, 116, (93, 114, 115), ((95, 103), (105, 113)), (1, 4))
    # up the east wall, west, into the tower
    big_pipe((-70.5, 240.5), BOT, 110, (60, 61, 72, 73, 89, 90, 108, 109), ((75, 87),), (0, 0))
    line(((-71, 110, 240), '+y', '-x'), ((-75, 113, 240), '-x', '+z'), ((-78, 113, 244), (-78, 113, 249), (244, 249)))
    # out of the sea into the tower, and into the north wall
    big_pipe((-83.5, 249.5), BOT, 65, (56, 57, 64))
    line(((-84, 65, 249), '+y', '+x'), ((-80, 68, 249), (-79, 68, 249), (-79,)))
    big_pipe((-107.5, 207.5), BOT, 58, (54, 55))
    line(((-108, 58, 207), '+y', '-z'))
    # over the great island: from the room over door 7 to the tower; to a mouth over the island; from the tower to a mouth
    line(((-117, 119, 227), (-105, 119, 227), (-117, -106, -105)), ((-104, 119, 227), '+x', '+z'), ((-101, 119, 231), (-101, 119, 244), (231, 238, 244)), ((-101, 119, 245), '+z', '+x'), ((-97, 119, 248), (-78, 119, 248), (-97, -88, -87, -78)))
    line(((-117, 119, 233), (-111, 119, 233), (-117, -111)), ((-110, 119, 233), '+x', '+z'), ((-107, 119, 237), (-107, 119, 239), (237, 239)), ((-107, 119, 240), '+z', '-y'), ((-107, 115, 243), (-107, 113, 243), (113, 115)))
    line(((-92, 119, 254), (-78, 119, 254), (-92, -91, -84, -78)),)
    lid([(-107 + a, 113, 243 + b) for a in three for b in three] + [(-92, 119 + a, 254 + b) for a in three for b in three])
    level_pipe(264, 115, WEST, -79, (-125, -112, -111, -97, -96, -83), ((-124, -113), (-109, -99), (-94, -84)))
    level_pipe(259, 69, -130, -79, (-122, -121, -102, -101, -86))
    for x0, x1, y0, y1, z0, z1 in CONNECTORS:
        for p in np.ndindex(x1 - x0, y1 - y0, z1 - z0):
            p = add(p, (x0, y0, z0))
            if G.get(p) in KIND and SE_R < np.hypot(p[0] + .5 - SE[0], p[2] + .5 - SE[1]) + .7:
                G[p] = KIND[STEEL]
    ww.INSIDE.difference_update(p for p in G if 'pipe_large' in G[p] or G[p] == PORT or 'copper_grate' in G[p])


def rails():
    """SR2's low parapet along the south gallery"""
    for x in range(WEST, -79):
        p = (x, 75, 262)
        if p in ww.INSIDE and p not in G and x % 13 != 6:
            G[p] = L + ('pale_brick' if x % 4 == 0 else 'pale_brick_slab[type=bottom,waterlogged=false]')
            ww.INSIDE.discard(p)


def lamps():
    spots = [(-110, 78, 247, 6), (-102, 78, 238, 2), (-101, 78, 248, 4), (-104, 58, 214, 8), (-95, 60, 227, 10), (-88, 60, 227, 12), (-97, 58, 221, 6)]
    for x, y, z, rot in spots:
        if all((x, y + i, z) in ww.INSIDE and (x, y + i, z) not in G for i in range(3)):
            ww.lamp('niche_lamp', x, y, z, rot, 3)
        else:
            log['no room: lamp'] += 1


def plants():
    for a in ((-106, 243, 4.6, 78, 1.5), (-101, 218, 3.2, 58, 1.2), (-92, 226, 3, 60), (-113, 206, 2.6, 69), (-91, 206, 2, 64), (-120, 265, 2, 75), (-105, 265, 2, 75), (-92, 265, 2, 75)):
        ww.sand(*a)
    big = lambda i: L + ('broad_grass' if i % 3 else 'bud_grass')
    for i, q in enumerate(((-110, 78, 239), (-103, 78, 247), (-101, 78, 240), (-108, 78, 248), (-112, 78, 240), (-104, 58, 220), (-98, 58, 215), (-95, 60, 222), (-88, 60, 224), (-117, 69, 205), (-105, 69, 208), (-123, 75, 265), (-114, 75, 266), (-108, 75, 265),
                           (-97, 75, 266), (-87, 75, 265), (-81, 75, 270))):
        put(q, big(i), 2, note='seaweed')
    for i, q in enumerate(((-107, 78, 239), (-106, 78, 239), (-105, 78, 239), (-109, 78, 245), (-109, 78, 244), (-103, 78, 245), (-103, 78, 244), (-102, 78, 244))):       # SR2's vegetable beds
        c = put(q, 'mcslime:slime_carrot_crop[age=3]', 0, note='carrots')
        if c:
            G[add(c, (0, -1, 0))] = 'minecraft:coarse_dirt'
    for q in ((-102, 78, 246), (-103, 58, 216)):
        put(q, 'mcslime:chicken_nest', 2, note='nests')
    for i, x in enumerate(range(-125, -82, 3)):                # the south gallery's beds: pink and blue corals by turns
        c = put((x, 75, 266), L + ('coral[waterlogged=false]' if i % 2 else 'coral_fan[waterlogged=false]'), 1, note='gallery corals')
        if c and i % 2 == 0 and add(c, (0, 1, 0)) in ww.INSIDE and add(c, (0, 1, 0)) not in G:
            G[add(c, (0, 1, 0))] = 'minecraft:light[level=11,waterlogged=false]'
    for x, z in ((-119, 266), (-112, 266), (-104, 266), (-98, 266), (-90, 266)):
        reef(x, 75, z, (2, 3) if x % 2 else (1, 2))
    for a, b in ((-124, -3), (-123, 0), (-124, 3), (-124, 1), (-122, -1), (-122, 2)):
        put((a, 101, BASINS[0][1] + b), L + 'coral_fan[waterlogged=false]', 1, note='basin corals')
    st.boulder('_group', -125, 101, 265)                       # by the broken window: rubble where it came out of the wall, green on the rim
    for i, q in enumerate(((-120, 101, 262), (-121, 101, 265))):
        put(q, big(i), 1, note='seaweed')
    for a in (('_group', -115, 69, 208), ('', -98, 60, 220), ('_group', -90, 64, 208), ('', -110, 78, 242)):
        st.boulder(*a)
    whole, ww.full = ww.full, lambda p: whole(p) and p not in CUT
    for x, y, z, side, n in ((-120, 81, 204, 'north', (3, 5, 2)), (-104, 81, 204, 'north', (4, 5, 3)), (-98, 83, 204, 'north', (5, 3)), (WEST, 81, 238, 'west', (4, 3)), (WEST, 81, 250, 'west', (4, 5)), (-68, 81, 222, 'east', (3, 4)), (-68, 81, 235, 'east', (4, 3)),
                             (-107, 88, 266, 'south', (4, 3, 5)), (-95, 95, 266, 'south', (3, 4)), (-115, 95, 266, 'south', (3, 4)), (-68, 64, 214, 'east', (3, 4)), (-112, 63, 262, 'south', (3, 4, 2))):
        ivy(x, y, z, side, n)
    ww.full = whole
    for x, z, n in ((-124, 222, 4), (-124, 243, 5), (-123, 254, 4), (-122, 262, 4), (-93, 202, 5), (-89, 203, 4), (-113, 262, 3)):
        for y in (129, 117, 98, 81):
            if (x, y, z) in ww.INSIDE and (x, y, z) not in G and full_above((x, y + 1, z)):
                kelp(x, z, y, n)
                break


def full_above(p):
    return p in G and p not in CUT and p not in TAKEN and 'brick' in G[p]


def light():
    """unseen lights through the open space, not beside a wall: that leaves spots of light on it"""
    air = np.zeros(HI - LO, bool)
    air[tuple((np.array(sorted(ww.INSIDE)) - LO).T)] = True
    far = ndimage.distance_transform_edt(air)
    for x, y, z in sorted(ww.INSIDE):
        if (x + y // 5 % 2 * 2) % 5 == 0 and (z + y // 5 % 2 * 2) % 5 == 0 and y % 5 == 1 and far[x - LO[0], y - LO[1], z - LO[2]] > 1.9 and (x, y, z) not in G and (x, y, z) not in MECH:
            G[x, y, z] = 'minecraft:light[level=15,waterlogged=false]'
            log['unseen lights'] += 1


def gate():
    """rune gate 7, shut: part of the building's file, WaterworksGateBlock's cells. The opening's cells that are whole are just those"""
    cells = GATE7.parts()
    open_ones = {c for c in ww.INSIDE if c[0] == GATE7.leaf and 84 <= c[1] < 92 and abs(c[2] + .5 - 244) < 4}
    assert open_ones == set(cells), sorted(open_ones ^ set(cells))
    G.update(cells)
    ww.INSIDE.difference_update(G)


def mechanisms():
    x, z, _, y = DAIS
    gate()
    for i in range(16):                                        # the rune button on its round step
        MECH[x - 2 + i % 4, y, z - 2 + i // 4] = f'{L}floor_button[facing=west,part={i},press=up,rune=true]'
    for i in range(4):
        MECH[x - 1 + i % 2, y + 1, z - 1 + i // 2] = f'{L}floor_button[facing=west,part={16 + i},press=up,rune=true]'
    for x, z, y in ((*ISLAND, 78), (LOW_A[0], LOW_A[1], 58)):     # SR2's rock geysers
        for i in range(9):
            MECH[x - 1 + i % 3, y, z - 1 + i // 3] = f'{L}geyser_small[cell={i},patina=true]'
    for x, y, r in GRATES:
        cells = []
        for a in ((int(np.floor(x)),) if r < 1.4 else (int(np.floor(x)) - 1, int(np.floor(x)))):
            b, z = y, 266 if r < 1.4 else 265
            b = int(b) - 1 if r < 1.4 else int(b) - 1
            while (a, b, z) in ww.INSIDE and (a, b, z) not in G and (a, b, z) not in MECH and not low_trough((a, b, z)):
                cells.append((a, b, z))
                b -= 1
        FALLS[f'南牆落水 x{x} y{int(y)}'] = cells
        log['no fall'] += not cells
        MECH.update({p: 'minecraft:water[level=8]' for p in cells})


def furnish():
    ww.INSIDE.difference_update(G)
    rocks()
    pipes()
    sea()
    grounds()
    rails()
    ww.INSIDE.difference_update(G)
    mechanisms()
    ww.KEEP.update(MECH)
    keep = lambda *b: ww.KEEP.update((x, y, z) for x in range(b[0], b[1]) for y in range(b[2], b[3]) for z in range(b[4], b[5]))
    keep(-112, -107, 69, 74, 196, 209)                         # ways that stay clear
    keep(-108, -93, 64, 73, 205, 210)
    keep(-93, -89, 60, 68, 205, 220)
    keep(-128, -119, 82, 92, 241, 248)
    keep(-113, -110, 78, 82, 242, 246)
    keep(-128, -124, 101, 105, 258, 264)                       # from the courtyard's gallery through the broken window
    keep(WEST, -76, 75, 80, 263, 265)
    keep(-82, -76, 75, 80, 263, 272)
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
    x, z, _, y = DAIS
    mechs = [
        entry('符文按鈕', 'objLabySwitchSimple', (x - 2, y, z - 2), block='mcslime:labyrinth_floor_button[rune=true]（4×4）', opens='符文鋼門 7（往主中庭）', note='SR2 在 (-116.4, 79.6, 244.3)。開 7 號門是推論。'),
        entry('符文鋼門 7', 'DoorBlocker_B', (-127, 84, 244), block='mcslime:waterworks_gate[axis=z,gate=shut]', cells='已經在 nbt 裡，關著。整個落在門洞裡的 38 格：x -127、y 84..90、z 241..246；mod／struct 是有方塊實體的那格（part 4）。門扇半徑 53 px、圓心離地 70 px。', state='按涼亭的符文按鈕後整扇往下沉，沉完就一直開著。'),
        entry('暗影收集器', 'ShadowPlortCollector', (-128, 75, 265), block='mcslime:shadow_plort_collector', note='SR2 在 (-128.1, 74.8, 265.7)，南廊西端。我們的南廊從 x -125 開始，要往東移 3 格。'),
        entry('小間歇泉（大圓島）', 'mesh_rockGeyser', (ISLAND[0] - 1, 78, ISLAND[1] - 1), block='mcslime:labyrinth_geyser_small[patina=true]', note='3×3×1。'),
        entry('小間歇泉（低圓島）', 'mesh_rockGeyser', (LOW_A[0] - 1, 58, LOW_A[1] - 1), block='mcslime:labyrinth_geyser_small[patina=true]', note='3×3×1。'),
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
    rounds = [(o, seen(o) if o.name != 'gate slot' else []) for o in ALL if isinstance(o, Round)]
    doc = {'building': 'ww_pavilion', 'sr2_cell': 'zoneLabStrandEntrance/cellWaterWorks_CentralPavilion', 'origin_mod_y100': [int(v) for v in lo], 'size': [int(v) for v in size], 'scale': .7,
           'scale_note': '使用者：「70%」。x = 0.7(SR2x-1378)，y = 100+0.7(SR2y-73)，z = 20-0.7(SR2z+1059)；放進地圖的位置還沒決定。',
           'build_steps': ['python -I scripts/sr2/ww_lower_c_70.py（窗外改成涼亭的廊）', 'python -I scripts/sr2/ww_pavilion_70.py（要先有主中庭、4a、4b、4c、主塔、上層隧道的 nbt）'],
           'joins': '北面 8 號門洞（z 198，地板 69）接 ww_lower_a；西面 7 號門（x -128，地板 84，柵門在 x -127）、破掉的大漩渦窗（右下角是開的，走廊走得到南花台）和上層房間的開口接 ww_courtyard；東北和東邊的窗是 ww_lower_c 的漩渦窗；南廊東端的圓洞（x -77，地板 75）接 ww_tower。',
           'note': '結構座標 = mod − origin。除了 7 號柵門，機關和落水不放進 nbt（要看全貌：--with-mechs=<檔案>）。海面 y 51 以下是水，海底 y 45；SR2 的海更深。',
           'rounds': [{'name': o.name, 'at': num(o.at), 'along': num(o.u), 'run': o.run, 'r': o.r, 't': [o.t0, o.t1], 'half': o.half, 'leg': o.leg or o.r, 'solid': o.solid, 'clip': [[num(n), round(float(c), 6)] for n, c in o.clip], 'seen': v} for o, v in rounds],
           'mechs': mechs, 'falls': falls, 'falls_note': 'columns_mod 是 [x, z, 最低 y, 最高 y]，用落水方塊（water level=8）填。', 'pools': pools, 'pools_note': '水只准在 cells_mod 這些格子（check_building.py 會查）。',
           'stand_ins': ['西牆比 SR2 往東 4 格：主中庭的外牆已經在那裡', '發光管的窗：浮冰的材質，會發光', '大水管照 SR2 的走法轉彎，但都是直角彎（模組的大水管沒有 45 度的彎）；SR2 有幾段是斜的', '低圓島西邊一圈往上的石階是我們加的，掉進海裡的人才上得來'],
           'not_built': ['8 號門的門板', '大圓島上方管口流下來的水', '樹珊瑚']}
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(stones.texts(doc), f, ensure_ascii=False, indent=1)
        f.write('\n')


def build(root=''):
    random.seed(23)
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
    solid = np.zeros(HI - LO, bool)                            # crumbs between what the neighbours have already
    solid[tuple((np.array(list(G)) - LO).T)] = True
    lab, _ = ndimage.label(solid)
    size = np.bincount(lab.ravel())
    for p in list(G):
        if size[lab[tuple(np.array(p) - LO)]] < 9 and p not in TAKEN and any(add(p, d) in TAKEN for d in SIX):
            del G[p]
            log['crumbs'] += 1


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
