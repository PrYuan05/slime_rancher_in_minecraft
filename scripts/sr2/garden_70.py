"""The dome garden at 70% (SR2 zoneLabyrinthHub, cellHubPrismaRoom), to sr2_bld/prisma_garden.nbt.

SR2's room is made of cylinders, rings and quarter rings, so it is laid here from their sizes, measured in the model, not cleaned up
from voxels. What grows and hangs in it follows the user's recording (play4 seg_003, 15:10 to 15:15).

Frame: x = 0.7(sx-1378), y = 100+0.7(sy-73), z = 20-0.7(sz+1059); s = SR2's own. South is +z. feet: the height one stands at.

  room     round, its middle (38, 165.7), radius 30, feet 108; steel bands at 110 and 123, six tall pillars, windows under the dome
  dome     glass, whole (SR2 has half of it), six steel ribs, a crown with a lamp and a copper rim, as in the user's recording
  south    the arch to the connection (connection_70.py, z 196 on), feet 111
  north    the arch to the button room (feet 108) and the drum it stands in
  pools    in the west, one above the other; water one deep
  tower    in the middle: a drum with niches, stairs round it (SR2 leaves a gap there), a balcony (feet 119), a room, a planter on top
  hills    the round bodies outside

The round linings of the connection are numbered first, so its file stays good: after connection_70.py run this one again.

Run from the root of the repo: python -I scripts/sr2/garden_70.py [--out=<.nbt>] [--dry]        --dry: no models written
"""
import math
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import sr2_building
import connection_70 as south
import mod_trees
import round_lining_model as lining
from pipe_lines import Laid
from tower_a_70 import G, log, add, L, FLAT, SIDE, SIX

OUT = 'src/main/resources/data/mcslime/structure/sr2_bld/prisma_garden.nbt'
SMOOTH, PAVING, STEEL, CORNICE, MOSS, COPPER = (L + n for n in ('sky_smooth', 'sky_paving', 'steel', 'sky_cornice', 'teal_moss', 'sky_copper_band'))
GLASS, PANE, WATER, SAND = 'minecraft:light_blue_stained_glass', 'mcslime:terrarium_glass', 'minecraft:water', 'mcslime:sr2_sand'
DOME_GLASS = 'mcslime:labyrinth_dome_glass'              # the dome's own; GLASS is for windows (courtyard_70)
MID, RADIUS = (38.0, 165.7), 30.0       # the room
FEET = 108
TOWER = (39.5, 169.5)
LINING = {}

span = lambda a, b: range(a, b + 1)
box = lambda x, y, z: {(i, j, k) for i in span(*x) for j in span(*y) for k in span(*z)}


def ring(mid, r0, r1, a0=None, a1=None):
    """cells (x, z) whose middle lies r0 to r1 from mid, between the angles a0 and a1 (degrees, 0 east, 90 south)"""
    n = int(r1) + 2
    x, z = np.meshgrid(np.arange(int(mid[0]) - n, int(mid[0]) + n + 1), np.arange(int(mid[1]) - n, int(mid[1]) + n + 1), indexing='ij')
    dx, dz = x + .5 - mid[0], z + .5 - mid[1]
    r = np.hypot(dx, dz)
    on = (r < r1) & (r >= r0)
    if a0 is not None:
        on &= (np.degrees(np.arctan2(dz, dx)) - a0) % 360 <= a1 - a0
    return list(zip(x[on].tolist(), z[on].tolist()))


disc = lambda mid, r: ring(mid, 0, r)


def body(cells, y0, y1, state=SMOOTH, over=True):
    """blocks from y0 up to feet height y1"""
    for y in range(y0, y1):
        for x, z in cells:
            if over or (x, y, z) not in G:
                G[x, y, z] = state


def empty(cells):
    for c in cells:
        G.pop(c, None)


def arch(name, axis, across, up, lo, hi, ends='lh'):
    cut, inside = lining.cells(name)
    for d in span(lo, hi):
        shown = ''.join(e for e in ends if d == (lo if e == 'l' else hi))
        at = lambda a, q: (across + a, up + q, d) if axis == 'z' else (d, up + q, across + a)
        empty(at(*c) for c in inside)
        for a, q in cut:
            LINING[at(a, q)] = lining.part(name, shown, axis, a, q)


# --- 1 hills ---
#         middle, radius, from, to (feet): labyBuildingCylinder_Base of SR2, the ones outside the room or in its wall
HILLS = [((17.5, 130.8), 11.4, 94, 136), ((17.4, 129.9), 10.8, 136, 158), ((19.9, 134.2), 15.9, 51, 97), ((51.6, 129.9), 11.4, 44, 98), ((58.6, 129.5), 11, 68, 148),
         ((-6.9, 149), 12.9, 106, 141), ((-15.6, 166.8), 12.9, 106, 144), ((-4.6, 183.3), 12.9, 106, 142), ((12.3, 216), 15.2, 122, 152), ((-8, 209.6), 11.3, 124, 161),
         ((31.3, 229.1), 11.3, 125, 144), ((96.5, 162.6), 24.6, 116, 140), ((83.5, 183.1), 24.6, 107, 119), ((89, 162.5), 24.6, 97, 114), ((80.8, 161.3), 24.6, 99, 110)]
CARVE = 2.4


def hills():
    for mid, r, y0, y1 in HILLS:
        body(disc(mid, r), y0, y1)


def carve():
    """user on the 1.0 ones: 「外觀的山請消一下形狀」 - up to 2.4 blocks off the sides that look out, by a smooth noise; tops and all of the room stay"""
    from scipy import ndimage
    rng = np.random.default_rng(7)
    P = np.array(list(G))
    lo, n = P.min(0) - 3, np.ptp(P, 0) + 7
    on = np.zeros(n, bool)
    on[tuple((P - lo).T)] = True
    x, y, z = np.meshgrid(*(np.arange(k) + o for k, o in zip(n, lo)), indexing='ij', sparse=True)
    out = np.hypot(x + .5 - MID[0], z + .5 - MID[1]) > RADIUS + 7
    out = out & ~((x > 24) & (x < 53) & (z > 190) & (y < 126)) & ~((x > 26) & (x < 51) & (z < 140) & (y > 98))         # nor by the two ways in
    deep = ndimage.distance_transform_edt(on, sampling=(1, 2.5, 1))
    low = ndimage.zoom(rng.random([k // 8 + 2 for k in (n[0], n[2])]), 8, order=3)[:n[0], None, :n[2]]     # the same all the way down: no ledges
    over = np.zeros(n, np.int16)                                                         # how much stone there is below, to round the feet
    for k in range(1, n[1]):
        over[:, k] = np.where(on[:, k], over[:, k - 1] + on[:, k - 1], 0)
    cut = on & out & (deep <= CARVE * np.clip(low * 1.5 - .25, 0, 1) + np.clip(3 - over, 0, 3) * .8)
    solid = on & ~cut                               # nothing left that is one block thin
    near = sum(np.roll(solid, s, a).astype(np.int8) for a in range(3) for s in (1, -1))
    cut |= on & out & (near <= 2)
    solid = on & ~cut
    near = sum(np.roll(solid, s, a).astype(np.int8) for a in range(3) for s in (1, -1))
    cut &= ~(near >= 5)
    for c in (np.argwhere(cut) + lo).tolist():
        G.pop(tuple(c), None)
    log['carved'] = int(cut.sum())


# --- 2 room ---

far = lambda x, z, mid: float(np.hypot(x + .5 - mid[0], z + .5 - mid[1]))
inside = lambda x, z: far(x, z, MID) < RADIUS + 3
ellipse = lambda mid, a, b: [(x, z) for x, z in disc(mid, max(a, b)) if ((x + .5 - mid[0]) / a) ** 2 + ((z + .5 - mid[1]) / b) ** 2 <= 1]
BEDS = [((80.8, 161.3), 24.6, 110), ((89, 162.5), 24.6, 114), ((83.5, 183.1), 24.6, 119), ((8.5, 152.8), 11.4, 114), ((16.5, 144.6), 6.6, 112), ((13.5, 192.2), 11.8, 122),
        ((38.4, 189.8), 9.2, 111), ((54, 190.9), 7.5, 114), ((28.7, 190.4), 3.7, 112), ((46.3, 192.4), 3.3, 113), ((38.5, 176.8), 6.5, 113), ((38.7, 174.9), 6.5, 115),
        ((10, 169.3), 2.8, 114), ((12.7, 178.8), 2.8, 116), ((32.1, 182), 2.6, 114), ((31.8, 173.6), 2.3, 115)]
#          middle, half widths, feet on its rim, what is under it: labyPlatform_02B and ruinPlanter01, their water one deep
POOLS = [((24.9, 172.7), (9.2, 7.1), 109, FEET - 1), ((19.1, 179.1), (7.2, 9.1), 110, FEET - 1), ((12.3, 175.6), (5.6, 5.6), 112, FEET - 1), ((32.5, 174.1), (3.7, 3.7), 117, 114),
         ((12.1, 174.8), (4.1, 4.1), 127, 122)]


def shell():
    body(ring(MID, RADIUS, RADIUS + 7.5), 102, 136)                                     # its wall, and the ground under it
    body(disc(MID, RADIUS + .5), 102, FEET)
    for x in (23, 54):                                                                  # two round towers in the wall, beside the north arch
        body(disc((x, 134.1), 7.5), 102, 137)
    north = (38.5, 124.8)
    body(ring(north, 9.6, 12.1, 2, 178), 102, 121)
    body(ring((38.5, 125.3), 9.4, 11.8, 40, 140), 120, 137)
    body(ring((38.5, 151), 16.2, 20.4, -135, -45), 129, 137)
    body(disc(north, 9.8), 102, FEET)
    empty((x, y, z) for x, z in disc(north, 9.6) for y in range(FEET, 129) if z >= 114)
    body(box2((33, 43), (134, 136)), FEET, 122)                                         # flat round the arch
    body(ring((38.5, 205.8), 9.4, 11.8, -140, -40), 102, 122)                           # the south wall bends into the room
    body(ring((38.5, 208.2), 11.6, 14.6, -140, -40), 121, 137)
    body(box2((33, 43), (194, 195)), FEET, 121)
    body(ring((32, 179.5), 15.1, 19, 70, 160), 122, 136)                                # the south-west wall stands further in, above
    body(disc((14.2, 191), 8.8), 122, 136)
    body(disc((26.7, 193.5), 4), 112, 122)
    body(disc((53.1, 191.3), 4.6), 114, 120)


box2 = lambda x, z: [(i, k) for i in span(*x) for k in span(*z)]


def beds():
    """what stands higher than the lawn: terraces to the east and the west, the way in from the south, planters round the middle"""
    room = lambda cells: [c for c in cells if far(*c, MID) < RADIUS + 1]
    for mid, r, top in BEDS:
        body(room(disc(mid, r)), FEET - 1, top)
    body(room(ellipse((8.9, 161), 13, 17.6)), FEET - 1, 111, over=False)
    body(disc((16.5, 144.6), 5.4), FEET, 128)                                            # the round stack in the north-west
    body(disc((16.5, 144.6), 5.8), 128, 136)
    body(box2((30, 31), (183, 187)), FEET, 111, over=False)                              # the floor goes on to the arched wall
    body([(47, 186)], FEET, 111, over=False)


def pools():
    for mid, half, top, low in POOLS:
        cells = {c for c in ellipse(mid, *half) if far(*c, MID) < RADIUS + 1}
        body([c for c in cells if (*c[:1], top, c[1]) not in G], low, top, over=False)
        for x, z in cells:
            if (x, top, z) not in G and all((x + a, z + b) in cells or (x + a, top - 1, z + b) in G for a in (-1, 0, 1) for b in (-1, 0, 1)):
                WET.add((x, top - 1, z))
            RIMS.add((x, top - 1, z))


WET, RIMS, KEEP = set(), set(), set()                                                     # the pools' water, their rims, where one walks


def dome():
    """SR2's glass half dome made whole, as the recording shows it: six dark ribs, a ring and a lamp at its crown, the rim steel inside and
    copper outside (user on the 1.0 one: 「上方的圓頂加上六字 然後加上包邊」). The sizes are those of SR2's glassDome, which the scene file
    keeps 181 blocks further south: ribs every 60 degrees from +x, the ring 11 from the middle, the lamp's drum 4.6"""
    r0, h0, y0 = RADIUS + .6, 17.1, 137
    n = int(r0) + 1
    x, y, z = np.meshgrid(np.arange(-n, n + 1) + int(MID[0]), np.arange(-1, 20) + y0, np.arange(-n, n + 1) + int(MID[1]), indexing='ij')
    dx, dz = x + .5 - MID[0], z + .5 - MID[1]
    r = np.hypot(dx, dz)
    on = (r / r0) ** 2 + ((y + .5 - y0) / h0) ** 2 < 1
    core = on.copy()
    for a, s in ((0, 1), (0, -1), (1, -1), (2, 1), (2, -1)):
        core &= np.roll(on, s, a)
    skin = on & ~core & (y >= y0)
    th = np.arctan2(dz, dx) % (np.pi / 3)
    rib = (np.minimum(th, np.pi / 3 - th) * r <= .9) | (np.abs(r - 10.7) <= .8)
    for c in np.argwhere(skin):
        c = tuple(c)
        G[int(x[c]), int(y[c]), int(z[c])] = STEEL if rib[c] else DOME_GLASS
    body(ring(MID, RADIUS - .4, RADIUS + .6), 136, 138, STEEL)
    body(ring(MID, RADIUS + .6, RADIUS + 1.8), 136, 138, COPPER)
    body(disc((38.5, 166.5), 4.6), 151, 153)                                             # the crown's lamp, ivy round it
    body(ring((38.5, 166.5), 3.6, 4.6), 151, 153, STEEL)
    G[38, 150, 166] = f'{L}ceiling_lamp[rotation=0]'
    for i in range(-6, 7):
        for k in range(-6, 7):
            at = [d for d in FLAT if (38 + i, 151, 166 + k) not in G and G.get((38 + i + d[0], 151, 166 + k + d[1])) == STEEL]
            if len(at) == 1 and (i + k) % 3:
                for y, tip in ((152, 'false'), (151, 'true')):
                    G[38 + i, y, 166 + k] = f'{L}ivy[' + ','.join(f'{w}={str(w == SIDE[at[0]]).lower()}' for w in ('east', 'north', 'south', 'up', 'west')) + f',tip={tip}]'


# --- 3 the tower in the middle ---

def tower():
    body(disc(TOWER, 7.4), FEET, 119)
    body(ring(TOWER, 4.4, 5.7), 119, 126)
    body(disc(TOWER, 5.7), 125, 126)
    body(disc((39.5, 168.5), 2.4), 126, 129)
    body(disc((34, 177.4), 4.2), FEET, 127)                                              # the tall round one beside it, and its wide top
    body(disc((34, 177.4), 5.4), 127, 129)
    body(disc((34, 177.4), 6.4), 129, 132)
    body(ellipse((32.6, 168.2), 3.8, 3.2), 118, 119, over=False)                          # SR2's round step before the door
    body(ellipse((16.2, 181.9), 3.8, 3.2), 121, 122, over=False)


def arched_wall():
    """two storeys of arches from the south-west wall to the tall column (SR2's ArchHalf_16m, askew there, straight here)"""
    body(box2((28, 29), (181, 193)), FEET, 131, over=False)
    body(box2((28, 32), (180, 181)), FEET, 131, over=False)


STEPS, TURN, START = 22, 8.6, 40                                                         # half steps, degrees for each, where the first is


def stairs():
    """From the lawn to the balcony. SR2 has two quarter turns with a gap between them, which its player jumps; a walker needs them whole."""
    for x, z in ring(TOWER, 7.4, 10.4):
        a = (START - np.degrees(np.arctan2(z + .5 - TOWER[1], x + .5 - TOWER[0]))) % 360
        i = int(a / TURN)
        if i < STEPS:
            step((x, z), FEET + (i + 1) / 2)
    for n, r in enumerate(np.arange(9.2, 15.2, 1.2)):                                    # from the way in to the lawn (labyStairs_01a)
        for x, z in ring((38.4, 189.8), r, r + 1.2, -62, -24):
            step((x, z), 110.5 - n / 2)
    for n, r in enumerate(np.arange(24.6, 28.2, 1.2)):                                   # and to the east terrace, which has none in SR2
        for x, z in ring((80.8, 161.3), r, r + 1.2, 174, 183):
            step((x, z), 109.5 - n / 2)


def step(c, top):
    """one column of a stair, its top at `top` (halves), two blocks thick where it is off the ground"""
    x, z = c
    y = int(np.ceil(top)) - 1
    if (x, y, z) in G and G[x, y, z] != MOSS:
        return
    for h in range(y - 1 if top > 111 else FEET, y):
        G[x, h, z] = SMOOTH
    G[x, y, z] = SMOOTH if top == int(top) else SMOOTH + '_slab[type=bottom,waterlogged=false]'
    KEEP.update((x, y + h, z) for h in (0, 1, 2, 3))
    log['steps'] += 1


def openings():
    empty(box((35, 41), (FEET, 112), (134, 136)))                                        # north
    arch('arch56', 'z', 38, 113, 134, 136)
    empty(box((35, 41), (111, 114), (194, 195)))                                         # south
    arch('arch56', 'z', 38, 115, 194, 195, 'l')
    empty(box((34, 34), (119, 121), (168, 170)))                                         # the tower's room
    arch('arch24', 'x', 169, 122, 34, 34)
    for x, end in ((32, 'l'), (46, 'h')):                                                # niches in the drum
        empty(box((x, x), (110, 114), (168, 170)))
        arch('arch24', 'x', 169, 115, x, x, end)
    for y in (111, 122):                                                                 # the arched wall's
        empty(box((28, 29), (y, y + 4), (183, 187)))
        arch('arch40', 'x', 185, y + 5, 28, 29)


# --- 4 surfaces ---

def grass():
    """moss on every top, a stone rim round the raised beds; stone under the ways in"""
    for x, y, z in [p for p, v in G.items() if v == SMOOTH and add(p, (0, 1, 0)) not in G]:
        if inside(x, z):
            edge = (x, y, z) in RIMS or y < 134 and any((x + a, y, z + b) not in G for a, b in FLAT)
        else:                                                                            # the carved sides stay bare, and the moss on top has a stone rim (recording, 1:34)
            edge = any((x + a, y, z + b) not in G and (x + a, y, z + b) not in BESIDE for a, b in FLAT) \
                or not any(top - 4 < y < top and far(x, z, mid) < r for mid, r, _, top in HILLS) and not (y > 133 and far(x, z, MID) < RADIUS + 8) and y != FEET - 1
        G[x, y, z] = SMOOTH if edge or (x, y - 1, z) not in G else MOSS                  # no moss for a ceiling
    for x, z in box2((35, 41), (134, 136)):
        G[x, FEET - 1, z] = PAVING
    for x, z in box2((35, 41), (194, 195)):
        G[x, 110, z] = PAVING
    for x, z in disc(TOWER, 4.4):
        G[x, 118, z] = PAVING
    for x, z in ring((38, 125), 3.3, 5.2):                                               # the ring in the lawn round the button (courtyard_70.py)
        G[x, FEET - 1, z] = PAVING
    for y in (111, 122):
        for x, z in box2((28, 29), (183, 187)):
            G[x, y - 1, z] = PAVING
    for mid, r, y in (((43.6, 180.4), 3.6, 107), ((36.2, 184.2), 2.4, 110)):              # SR2's drifts of sand
        for x, z in disc(mid, r):
            if G.get((x, y, z)) in (MOSS, SMOOTH) and (x, y + 1, z) not in G and G.get((x, y - 1, z)):
                G[x, y, z] = SAND
    for p in WET:
        G[p] = WATER
        for d in SIX:
            q = add(p, d)
            if d[1] < 1 and q not in G:
                G[q] = SMOOTH


# height, where, what: SR2's labyTrim
near = lambda mid, r: lambda x, z: far(x, z, mid) < r
BANDS = [(124, lambda x, z: 27 < far(x, z, MID) < 31, STEEL), (111, lambda x, z: 27 < far(x, z, MID) < 31, STEEL)] \
    + [(y, near((x, 134.1), 7.6), STEEL) for x in (23, 54) for y in (120, 132)] \
    + [(y, lambda x, z: 28 < x < 48 and (z < 140 or z > 190), STEEL) for y in (121, 132)] \
    + [(y, near(TOWER, 7.5), STEEL) for y in (108, 118, 125)] + [(y, near((34, 177.4), 6.5), STEEL) for y in (127, 131)] \
    + [(y, near((54, 190.9), 7.6), STEEL) for y in (108, 113)] + [(119, near((53.1, 191.3), 4.7), STEEL), (127, near((16.5, 144.6), 5.9), STEEL), (135, near((16.5, 144.6), 5.9), STEEL)] \
    + [(126, near((12.1, 174.8), 4.2), STEEL), (121, lambda x, z: x in (28, 29) and 180 <= z <= 193, STEEL), (130, lambda x, z: 28 <= x <= 32 and 180 <= z <= 193, STEEL)]


def bands():
    for y, where, what in BANDS:
        run = set()
        for p in [p for p, v in G.items() if p[1] == y and v in (SMOOTH, MOSS) and where(p[0], p[2]) and inside(p[0], p[2])]:
            if any((p[0] + a, y, p[2] + b) not in G and inside(p[0] + a, p[2] + b) for a, b in FLAT) and not (y == 111 and 31 < p[0] < 46):
                run.add(p)
        while run:                                                                       # no stretch shorter than four
            part, todo = set(), [run.pop()]
            while todo:
                p = todo.pop()
                part.add(p)
                for q in [q for q in run if max(abs(q[0] - p[0]), abs(q[2] - p[2])) == 1]:
                    run.discard(q)
                    todo.append(q)
            if len(part) > 3:
                G.update((p, what) for p in part)
                log['band'] += len(part)


# --- 5 fittings ---

def pillar(x, z, y0, y1):
    """labyrinthPillar01: the round pillar of the mod, its shaft made as long as SR2's by laying the same layers again"""
    n = y1 - y0 + 1
    layers = list(range(13)) if n == 13 else [0, 1] + [2 + i % 8 for i in range(n - 6)] + [17, 18, 19, 20]
    for h, layer in enumerate(layers):
        for (a, b), cell in sr2_building.PILLAR_CELLS.items():
            G[x + a, y0 + h, z + b] = f'{L}pillar_tapered[cell={cell},layer={layer}]' if n == 13 else f'{L}pillar_ringed[cell={cell},layer={layer},turn=0]'
    log['pillars'] += 1


def pillars():
    for x, z in ((22, 142), (54, 142), (30, 137), (46, 137), (32, 193), (44, 193)):
        pillar(x, z, 111 if z == 193 else FEET, 135)
    for x in (33, 43):
        pillar(x, 138, FEET, 120)
    for x, z in box2((32, 44), (137, 139)):                                              # the beam on them, which carries the lamps
        G[x, 121, z] = STEEL
    for x in (35, 41):                                                                   # beside the slime's face
        for y in span(FEET, 115):
            G[x, y, 144] = SMOOTH


def face():
    """ruinSlimeStatue01 in its bit of wall, looking at who comes in from the north"""
    body(box2((36, 40), (145, 145)), FEET, 116)
    body(box2((37, 39), (146, 146)), FEET, 116)
    south.statue((38, 112, 144), 'laughing', 3.7, 'wall', 0, 8)


def windows():
    """labyrinthWindow01 and 01b, one wide: glass in the wall and light behind it; 02, a round one over the south arch"""
    for x, z, y, h in [(x, z, 122, 5) for x, z in ((26, 141), (29, 139), (35, 136), (42, 136), (48, 139), (51, 141))] + [(38, 137, 122, 6), (39, 137, 122, 6)] \
            + [(x, z, 133, 3) for x, z in ((26, 141), (29, 139), (35, 137), (38, 137), (42, 137), (48, 139), (51, 141), (35, 194), (38, 193), (41, 194))] \
            + [(34, 172, 121, 3), (36, 165, 121, 3), (39, 163, 121, 3), (43, 165, 121, 3), (45, 168, 121, 3), (44, 171, 121, 3), (42, 174, 121, 3)]:
        spots = [(abs(a) + abs(b), x + a, z + b, d) for a in range(-3, 4) for b in range(-3, 4) for d in FLAT
                 if all(G.get((x + a, y + k, z + b)) in (SMOOTH, STEEL) and (x + a + d[0], y + k, z + b + d[1]) not in G for k in range(h)) and inside(x + a + d[0], z + b + d[1])]
        if not spots:
            log['no wall for a window'] += 1
            continue
        _, i, k, d = min(spots)
        for j in range(h):
            G[i, y + j, k] = PANE
            back = (i - d[0], y + j, k - d[1])
            if y != 121:
                G[back] = 'minecraft:light[level=10,waterlogged=false]'
        for j in (y - 1, y + h):
            if G.get((i, j, k)) == SMOOTH:
                G[i, j, k] = STEEL
        log['windows'] += 1
    for a in (-1, 0, 1):
        for b in (-1, 0, 1):
            G[38 + a, 127 + b, 194] = PANE
            G[38 + a, 127 + b, 195] = 'minecraft:light[level=10,waterlogged=false]'
    south.RING_WIDTH[5] = RING5
    south.ring(5, (38, 127, 193), 'north')


RING5 = 6


def planter(cells, y):
    """labyrinthPlanter01 to 03, on the bed at feet y"""
    way = ((0, -1), (1, 0), (0, 1), (-1, 0))
    cells = {c for c in cells if (c[0], y, c[1]) not in G and (c[0], y - 1, c[1]) in G}
    for x, z in sorted(cells):
        on = [(x + a, z + b) in cells for a, b in way]
        across = [on[k] and on[(k + 1) % 4] and (x + way[k][0] + way[(k + 1) % 4][0], z + way[k][1] + way[(k + 1) % 4][1]) in cells for k in range(4)]
        plant = random.choices(('blue', 'dream', 'pink', 'none'), (4, 2, 1, 3))[0]
        state = dict(zip(('north', 'east', 'south', 'west', 'north_east', 'south_east', 'south_west', 'north_west'), on + across), plant=plant)
        G[x, y, z] = f'{L}planter[' + ','.join(f'{k}={str(v).lower()}' for k, v in sorted(state.items())) + ']'
    log['planters'] += 1


def planters():
    for x, z, y in (((37, 39), (143, 143), FEET), ((20, 23), (149, 151), FEET), ((15, 17), (166, 169), 111), ((45, 47), (191, 193), 113), ((41, 43), (175, 177), 115),
                    ((26, 27), (188, 190), 112), ((31, 32), (181, 183), 114), ((38, 40), (167, 169), 129)):
        planter(set(box2(x, z)), y)
    for x, z in ((32, 169), (46, 169)):                                                  # half bowls in the niches
        G[x, 111, z] = COPPER
        G[x, 112, z] = LEAF[1]


def lamps():
    for x in (36, 40):
        hang(x, 138, 118, f'{L}hanging_lamp[part=1,rotation=8]', f'{L}hanging_lamp[part=0,rotation=8]')
    for x, z in ((30, 180), (29, 176), (37, 181), (34, 182)):
        hang(x, z, 123, f'{L}hanging_lamp[part=1,rotation=8]', f'{L}hanging_lamp[part=0,rotation=8]')
    G[39, 124, 169] = f'{L}ceiling_lamp[rotation=0]'
    for x, z, y, kind in ((29, 172, 111, 'plate'), (31, 171, 110, 'ring'), (29, 174, 110, 'flower'), (30, 176, 111, 'loop')):
        hang(x, z, y, f'{L}copper_pendant_{kind}[rotation=2]', chain='copper_chain')


def hang(x, z, y, *ends, chain='lamp_chain'):
    """a chain from what is over (x, z) down to y, `ends` under it"""
    top = next((h for h in range(y, y + 14) if (x, h, z) in G), None)
    if top is None or any((x, h, z) in G for h in range(y - len(ends), y)) or top <= y:
        log['nothing to hang from'] += 1
        return
    for i, h in enumerate(range(top - 1, y - 1, -1)):
        G[x, h, z] = f"{L}{chain}[piece={'cap' if i == 0 else 'rod' if i % 2 else 'joint'}]"
    for i, v in enumerate(ends):
        G[x, y - 1 - i, z] = v
    log['hangs'] += 1


def pipes():
    s = Laid()
    s.seat((13, 114, 154), '+y')                                                         # up from the west bed and into the wall
    s.straight((13, 115, 154), (13, 128, 154), (120,))
    s.piece('elbow', (13, 129, 154), '+y', '-x')
    s.seat((10, 131, 154), '+x')
    s.seat((12, 112, 175), '+y')                                                         # out of the third pool, under the highest one
    s.straight((12, 113, 175), (12, 120, 175), (116,))
    s.seat((12, 121, 175), '-y')
    s.seat((25, 110, 181), '+y')                                                         # the big bend behind the arched wall
    s.piece('s_long', (25, 111, 181), '+y', '+z')
    s.straight((25, 120, 185), (25, 125, 185), (122,))
    s.piece('elbow', (25, 126, 185), '+y', '+z')
    s.straight((25, 128, 188), (25, 128, 191), (189,))
    s.seat((25, 128, 192), '-z')
    for at, out in (((65, 129, 156), '-x'), ((61, 119, 146), '-x'), ((20, 117, 182), '-z'), ((33, 122, 172), '-z'), ((10, 129, 174), '+x')):      # SR2's streams come out of these
        s.piece('round_grate', at, out)
        s.joints.append((at, tuple({'x': (1, 0, 0), 'y': (0, 1, 0), 'z': (0, 0, 1)}[out[1]][i] * (1 if out[0] == '+' else -1) for i in range(3))))
    for (o, d) in s.joints:                                                              # whole stone behind, nothing in front
        across = [i for i in range(3) if not d[i]]
        for i in (-1, 0, 1):
            for j in (-1, 0, 1):
                c = list(o)
                c[across[0]] += i
                c[across[1]] += j
                back = tuple(c[k] - d[k] for k in range(3))
                if G.get(back) in (None, WATER, MOSS) or 'slab' in G[back]:
                    G[back] = SMOOTH
                for n in (0, 1):
                    G.pop(tuple(c[k] + d[k] * n for k in range(3)), None)
    G.update(s)


# --- 6 what grows ---

LEAF = [f'{b}[distance=1,persistent=true,waterlogged=false]' for b in (L + 'cobalt_leaves', 'mcslime:rf_cypress_leaves')]
LOG = 'mcslime:rf_cypress_log[axis=%s]'
#        foot (x, z), feet, crown: middle, half width, from, to: labyTree01, 01b
TREES = [((28, 147), 108, (28.8, 148.4), 4.4, 113, 119, 0), ((16, 153), 114, (15.9, 152.9), 4.0, 119, 124, 0), ((64, 175), 119, (63, 175.5), 5.0, 126, 133, 0),
         ((64, 154), 110, (64.6, 154.2), 3.9, 116, 121, 0), ((20, 154), 111, (21.3, 154.4), 2.5, 114, 117, 0), ((37, 175), 132, (37.5, 174.8), 2.5, 135, 138, 1),
         ((36, 178), 132, (35.5, 178.5), 2.9, 136, 139, 0), ((56, 187), 114, (56.5, 187.1), 3.0, 118, 121, 0), ((65, 163), 114, (65.5, 163.4), 2.6, 117, 120, 0)]
THICK = 'ss_umbrella_tree/umbrella_1'      # the trunk of the great ones (labyTree01a): the stoutest of the mod's that is no taller than SR2's, with its crown six blocks up
#        x, z, feet: labyTree01c, a ball on a stick
SMALL = [(11, 165, 111), (12, 157, 114), (36, 181, 113), (59, 175, 110), (61, 148, 110), (62, 156, 110), (63, 159, 110), (66, 160, 114), (66, 167, 119), (39, 168, 130)]
#        x, z, feet, height, width: FieldsTree01 to 03
CYPRESS = [(10, 167, 114, 8, 2.4), (15, 181, 122, 8, 2.4), (29, 140, 108, 6, 1.8), (30, 187, 112, 7, 2.2), (38, 178, 115, 8, 2.4), (48, 191, 114, 7, 2), (49, 141, 108, 7, 2),
           (50, 143, 108, 6, 1.8), (63, 168, 110, 8, 2.4), (62, 162, 110, 7, 2), (12, 168, 114, 6, 2.8), (12, 179, 116, 6, 2.8), (18, 183, 122, 6, 2.8), (23, 188, 122, 6, 2.7),
           (28, 191, 112, 6, 2.8), (48, 145, 108, 5, 2.4), (61, 166, 110, 6, 2.7), (30, 142, 108, 9, 3), (46, 141, 108, 10, 3.3), (57, 145, 110, 11, 3.7), (60, 169, 110, 12, 4.3)]
#        x, z, feet, how big: fieldsBush
BUSH = [(10, 164, 111, 2), (12, 168, 111, 2), (13, 170, 111, 2), (13, 180, 116, 2), (14, 182, 122, 3), (17, 182, 122, 2), (19, 183, 122, 3), (22, 186, 122, 2), (20, 148, 112, 2), (22, 146, 112, 3),
        (23, 145, 108, 3), (30, 139, 108, 2), (31, 174, 117, 2), (36, 164, 119, 3), (38, 163, 119, 2), (41, 163, 119, 3), (43, 165, 119, 2), (45, 168, 119, 3), (45, 171, 119, 2), (42, 174, 119, 3),
        (39, 175, 119, 3), (37, 167, 126, 2), (41, 166, 126, 2), (41, 171, 126, 2), (37, 171, 126, 2), (46, 173, 108, 3), (49, 192, 114, 3), (50, 188, 114, 2), (54, 186, 114, 2), (58, 186, 114, 2),
        (53, 144, 108, 3), (56, 144, 110, 2), (61, 172, 110, 3), (62, 170, 110, 3), (63, 152, 110, 3), (62, 164, 110, 2), (63, 161, 110, 3), (66, 164, 114, 2), (66, 158, 114, 2), (65, 180, 119, 2)]


def spot(x, z, y, ok, r=3, up=1):
    """the nearest free cell with a floor under it"""
    found = [(a * a + b * b + 2 * h * h, x + a, y + h, z + b) for a in range(-r, r + 1) for b in range(-r, r + 1) for h in range(-up, up + 1)]
    return next((q[1:] for q in sorted(found) if ok(q[1:])), None)


ground = lambda p: p not in G and add(p, (0, 1, 0)) not in G and G.get(add(p, (0, -1, 0))) in (MOSS, SMOOTH, SAND, PAVING) and p not in KEEP


def keep_ways():
    for x, z in box2((35, 41), (137, 142)) + box2((35, 41), (188, 195)) + box2((32, 33), (166, 172)) + box2((30, 31), (183, 187)) + box2((26, 27), (184, 187)):
        KEEP.update((x, y, z) for y in span(107, 120))
    for x, z in disc(TOWER, 4.6):                                                        # the tower's room
        KEEP.add((x, 119, z))
    for x, z in ring(TOWER, 10.4, 12.4, 5, 75):                                          # the foot of the stairs
        KEEP.add((x, FEET, z))
    for x, z in ring((38.4, 189.8), 7, 18, -62, -24) + ring((80.8, 161.3), 22, 31, 172, 185):
        KEEP.update((x, y, z) for y in span(107, 112))


def leaf(c, kind):
    if c not in G and far(c[0], c[2], MID) < RADIUS + 1:
        G[c] = LEAF[kind]


#        the middles of SR2's StabilizingFieldSpawners, balls of 2.8 blocks
FIELDS = [(59.9, 113.3, 155.6), (61.0, 120.9, 176.8), (16.6, 116.2, 156.6), (38.6, 122.3, 169.3), (41.9, 115.8, 160.0), (26.1, 110.8, 170.1)]


class Away:
    """where no tree may be: where one walks, in a stabilizing field, and outside the wall"""
    def __contains__(self, c):
        return c in KEEP or any(math.dist((c[0] + .5, c[1] + .5, c[2] + .5), f) < 1.9 for f in FIELDS) or far(c[0], c[2], MID) >= RADIUS + 1


def grow(kind, x, y, z, high, wide, mid, crowns):
    """one of the mod's trees (mod_trees.py), where SR2's height finds no room up to three blocks lower, or at the nearest place a few steps aside.
    mid: the middle of SR2's crown, a ball's trunk leans that way"""
    soil, wide = lambda v: v in (MOSS, SMOOTH, SAND, PAVING) or 'planter' in (v or ''), max(wide, 2.4)     # a narrower cypress is a bare stick

    def put(a=0, b=0, less=0, least=.6, facing=None, shape=None):
        return high - less >= 5 and mod_trees.plant(G, kind, (x + a, y, z + b), high - less, facing, wide, shape=shape, keep=Away(), trees=crowns, stands=soil, least=least)

    def lean(way, shape):
        crown = mod_trees.tree(kind, (x, y, z), high, way, wide, shape=shape)[1]
        return math.dist(np.mean([(a + .5, b + .5) for a, _, b in crown], 0), mid)

    for shape in ((THICK, None) if high >= 10 else (None,)) if mid else ():
        for way in sorted(mod_trees.FACES, key=lambda way: lean(way, shape)):
            if stood := put(facing=way, shape=shape):
                return stood
    for less in range(4):
        if stood := put(less=less):
            return stood
    found = []
    for a, b in [(a, b) for a in (0, -3, 3) for b in (0, -3, 3) if a or b]:
        if stood := put(a, b):
            for c in (*stood['wood'], *stood['leaves']):
                del G[c]
                crowns.discard(c)
            found.append((math.dist(stood['foot'], (x, y, z)), a, b))
    return put(*min(found)[1:]) if found else put(least=.4) or put(less=2, least=.4)


def trees():
    """the mod's own trees where SR2 has its: labyTree01 a ball on a brown trunk, FieldsTree a cypress, both blue below and green above"""
    before = {p for p, v in G.items() if 'crown=' in v}
    balls = [('ball', x, y, z, hi + 1 - y, 2 * r, mid) for (x, z), y, mid, r, lo, hi, _ in TREES]
    rest = [('cypress', x, y, z, high, wide, None) for x, z, y, high, wide in CYPRESS] + [('ball', x, y, z, 5, 3, None) for x, z, y in SMALL]
    order = balls + sorted(rest, key=lambda t: -t[4])                                     # the great ones first
    for _ in range(8):
        crowns = set(before)
        stood = {t: grow(*t, crowns) for t in order}
        none = [t for t in order if not stood[t]]
        if not none:
            break
        for t in stood.values():                                                         # the one that found no place is planted first
            for p in (*t['wood'], *t['leaves']) if t else ():
                del G[p]
        order = none + [t for t in order if t not in none]
    else:
        stood = {t: grow(*t, before) for t in order}
    for t, s in stood.items():
        log[f'{t[0]} trees' if s else f'no place for a {t[0]} tree'] += 1
        if not s or math.dist(s['foot'], t[1:4]) > 2.9:
            print(t, 'stands at', s and s['foot'])


def bushes():
    for x, z, y, wide in BUSH:
        at = spot(x, z, y, ground, 2)
        if not at:
            log['no place for a bush'] += 1
            continue
        x, y, z = at
        for a, b in ((0, 0), (1, 0), (0, 1), (-1, 0), (0, -1)) if wide == 3 else ((0, 0), (1, 0)):
            if ground((x + a, y, z + b)):
                leaf((x + a, y, z + b), 1)
        if wide == 3:
            leaf((x, y + 1, z), 1)
        log['bushes'] += 1


#      x, top, z, length, wide: decoFieldsVines
VINES = [(15, 122, 178, 4, 2), (16, 114, 180, 4, 2), (20, 128, 185, 3, 2), (21, 126, 185, 4, 2), (23, 136, 191, 5, 3), (28, 121, 188, 5, 2), (28, 131, 189, 5, 2), (29, 132, 139, 3, 2),
         (30, 119, 166, 3, 1), (30, 122, 191, 4, 2), (31, 122, 192, 5, 3), (31, 115, 193, 4, 1), (31, 133, 137, 7, 1), (32, 112, 171, 5, 1), (32, 122, 183, 4, 2), (33, 118, 166, 5, 1), (34, 128, 136, 4, 2),
         (35, 118, 163, 3, 1), (36, 116, 146, 3, 2), (37, 113, 146, 3, 1), (36, 124, 171, 3, 1), (36, 112, 162, 3, 1), (37, 133, 137, 3, 1), (39, 133, 137, 3, 2), (41, 132, 137, 2, 2), (43, 120, 176, 4, 2),
         (43, 122, 165, 3, 1), (45, 122, 169, 4, 1), (47, 118, 168, 4, 1), (47, 130, 194, 5, 2), (48, 137, 193, 6, 2), (49, 127, 194, 4, 2), (51, 121, 142, 7, 2), (52, 111, 142, 3, 2), (53, 124, 142, 4, 2),
         (54, 120, 142, 5, 1), (55, 126, 142, 6, 1), (57, 134, 189, 6, 2), (58, 118, 188, 5, 2), (60, 135, 186, 4, 2), (62, 135, 184, 4, 2), (62, 122, 148, 5, 2), (63, 121, 149, 4, 1), (66, 130, 155, 5, 1),
         (67, 135, 156, 3, 2), (67, 135, 158, 5, 2), (68, 133, 160, 3, 1), (61, 134, 185, 11, 1), (67, 131, 159, 8, 1), (47, 124, 193, 8, 1), (49, 121, 141, 6, 1), (63, 120, 150, 6, 1), (32, 130, 180, 6, 2),
         (10, 126, 163, 5, 2), (9, 130, 168, 6, 2), (24, 121, 141, 6, 2), (27, 118, 140, 5, 1)]


def vines(kind='ivy', on=(SMOOTH, STEEL, MOSS, PAVING, COPPER)):
    free = lambda q: q not in G and q not in BESIDE
    hold = lambda q: G.get(q) in on
    for x, y, z, long, wide in VINES:
        spots = sorted((a * a + b * b + h * h, x + a, y + h, z + b, d) for a in range(-3, 4) for b in range(-3, 4) for h in (-1, 0, 1) for d in FLAT
                       if free((x + a, y + h, z + b)) and hold((x + a + d[0], y + h, z + b + d[1])) and inside(x + a, z + b))
        if not spots:
            log['no wall for ivy'] += 1
            continue
        _, x, y, z, d = spots[0]
        side = SIDE[d]
        for n in range(wide):                                                            # the next ones beside it, along the wall
            i, k = x + d[1] * n, z + d[0] * n
            run = []
            for h in range(y, y - long + n, -1):
                if not free((i, h, k)) or not hold((i + d[0], h, k + d[1])) or G.get((i, h - 1, k)) == WATER:
                    break
                run.append((i, h, k))
            for p in run:
                G[p] = f'{L}{kind}[' + ','.join(f'{s}={str(s == side).lower()}' for s in ('east', 'north', 'south', 'up', 'west')) + f',tip={str(p == run[-1]).lower()}]'
        log[kind] += 1


POTS = [('round', 34, 178, 132), ('round', 37, 181, 132), ('round', 37, 183, 111), ('round', 37, 175, 132), ('round', 38, 172, 119), ('round', 42, 144, 108), ('round', 42, 180, 113), ('round', 42, 168, 119),
        ('round', 48, 190, 114), ('round', 61, 151, 110), ('round', 65, 165, 114), ('round', 34, 143, 108), ('round', 59, 172, 110), ('low', 37, 180, 113), ('low', 43, 143, 108), ('low', 49, 191, 114),
        ('low', 60, 171, 110), ('low', 60, 150, 110), ('low', 33, 171, 119), ('low', 34, 165, 119), ('low', 35, 176, 132), ('low', 53, 187, 114), ('tall', 32, 191, 111), ('tall', 34, 176, 132), ('tall', 39, 183, 111),
        ('tall', 42, 172, 119), ('tall', 48, 189, 114), ('tall', 51, 190, 120)]
#        what, x, z, feet: mtnRock, rockFields, decoFieldsRock
ROCKS = [('boulder_tall', 50, 161, 108), ('boulder', 52, 163, 108), ('boulder_group', 50, 165, 108), ('boulder_tall', 57, 183, 108), ('boulder', 55, 182, 108), ('boulder', 58, 180, 108), ('boulder_tall', 13, 150, 114),
         ('boulder', 13, 156, 114), ('boulder_group', 17, 151, 114), ('boulder', 63, 181, 119), ('boulder_tall', 62, 184, 119), ('boulder', 63, 178, 119), ('boulder', 39, 146, 108), ('boulder', 56, 147, 108),
         ('boulder', 21, 155, 108), ('boulder_group', 58, 161, 110), ('boulder', 62, 166, 110), ('boulder_group', 46, 193, 113), ('boulder', 51, 193, 120), ('pebbles', 44, 181, 108), ('pebbles', 47, 169, 108),
         ('pebbles', 50, 183, 108), ('pebbles', 54, 180, 108), ('pebbles', 57, 178, 108), ('pebbles', 40, 159, 108), ('pebbles', 23, 154, 108), ('pebbles', 23, 158, 108), ('pebbles', 42, 190, 111), ('pebbles', 12, 166, 111)]
KINDS = {'boulder': (2, 2, 2), 'boulder_tall': (2, 2, 3), 'boulder_group': (2, 2, 1), 'pebbles': (1, 1, 1)}


def loose():
    for shape, x, z, y in POTS:
        at = spot(x, z, y, ground, 2)
        if at:
            G[at] = f"{L}pot_{shape}[plant={random.choices(('blue', 'pink', 'dream', 'none'), (4, 3, 2, 1))[0]}]"
        log['pots' if at else 'no place for a pot'] += 1
    for kind, x, z, y in ROCKS:
        w, d, h = KINDS[kind]
        cells = lambda p: [(p[0] + i, p[1] + k, p[2] + j) for k in range(h) for j in range(d) for i in range(w)]
        at = spot(x, z, y, lambda p: all(q not in G for q in cells(p)) and all(ground(q) for q in cells(p)[:w * d]), 3)
        if at:
            for part, q in enumerate(cells(at)):
                G[q] = f'{L}violet_{kind}' + (f'[facing=north,part={part}]' if kind != 'pebbles' else '')
        log[kind if at else f'no place for a {kind}'] += 1
    tufts(list(G.items()))


def tufts(cells):
    for p, v in cells:                                                                   # on the open moss, as in the towers
        q = add(p, (0, 1, 0))
        if v == MOSS and inside(p[0], p[2]) and q not in G and q not in BESIDE and add(q, (0, 1, 0)) not in G and random.random() < .12:
            G[q] = 'mcslime:ember_teal_tuft'
            log['tufts'] += 1


# --- 7 neighbours and checks ---

def beside(connection):
    """what the connection and Tower A have there is theirs"""
    for p in connection:
        if G.pop(p, None):
            log["the connection's"] += 1
    empty(p for p in south.ROOM if p[2] < 212)
    import check_building
    import tower_a_70
    _, P, _, _, _ = check_building.load(tower_a_70.OUT)
    for p in (P + np.array(tower_a_70.ORIGIN)).tolist():
        if G.pop(tuple(p), None):
            log["Tower A's"] += 1


BESIDE = {}                                                                              # the connection, to walk on
def loose_ends():
    """what the carving left hanging: outside, blocks held by one side only, then all that is joined neither to the rest nor to the connection (two hills stand on its roof)"""
    there = lambda q: q in G or q in BESIDE
    for _ in range(6):                                                                   # and single ones that stick out under the sky
        for p in [p for p, v in G.items() if v in (SMOOTH, MOSS) and not inside(p[0], p[2])
                  and (sum(there(add(p, d)) for d in SIX) < 2 or not there(add(p, (0, 1, 0))) and sum(there((p[0] + a, p[1], p[2] + b)) for a, b in FLAT) < 2)]:
            del G[p]
            log['loose ends'] += 1
    from scipy import ndimage
    P = np.array(list(G) + list(BESIDE))
    lo = P.min(0)
    V = np.zeros(np.ptp(P, 0) + 1, bool)
    V[tuple((P - lo).T)] = True
    part, n = ndimage.label(V)
    size = np.bincount(part[V])
    for p in P[part[tuple((P - lo).T)] != size.argmax()].tolist():
        if G.get(tuple(p)) in (SMOOTH, MOSS) and not (inside(p[0], p[2]) and p[1] > 137):         # the dome touches by its edges only
            del G[tuple(p)]
            log['not joined'] += 1


THROUGH = ('tuft', 'ivy', 'light[', 'chain', 'pendant', 'lamp', 'brass_ring')


def reach(start, low=FEET - 1):
    """(feet places one can walk to from `start`, those of them, from `low` up, one cannot come back from): half a block up, a whole one by a jump, down any"""
    def top(x, y, z):
        v = G.get((x, y, z)) or BESIDE.get((x, y, z))
        if v is None or any(w in v for w in THROUGH):
            return 0
        return .5 if 'slab[type=bottom' in v else 2 if 'lining' in v else 3 if v == WATER else 1

    def onto(x, y, z):
        """where one stands in the column (x, z), coming from height y"""
        for h in range(int(y) + 1, int(y) - 14, -1):
            t = top(x, h, z)
            if t:
                f = None if t == 2 else h if t == 3 else h + t
                return f if f is not None and f <= y + 1.01 and not any(top(x, n, z) not in (0, 3) for n in range(int(np.ceil(f)), int(np.ceil(f)) + 2)) else None
    ways, back, seen = [start], {}, {start}
    while ways:
        x, y, z = p = ways.pop()
        for a, b in FLAT:
            f = onto(x + a, y, z + b) if inside(x + a, z + b) or z + b > 180 else None
            if f is None or f - y > .6 and top(x, int(np.ceil(y)) + 2, z) not in (0, 3):
                continue
            q = (x + a, f, z + b)
            back.setdefault(q, []).append(p)
            if q not in seen:
                seen.add(q)
                ways.append(q)
    home, ways = {start}, [start]
    while ways:
        for p in back.get(ways.pop(), ()):
            if p not in home:
                home.add(p)
                ways.append(p)
    return seen, {q for q in seen - home if inside(q[0], q[2]) and q[1] >= low}


def check():
    assert not (set(G) & set(BESIDE)), 'something stands in the connection'
    for p, v in G.items():
        if v == WATER:
            assert all(G.get(add(p, d)) for d in SIX if d[1] < 1), ('water runs out', p)
        if any(w in v for w in ('chain', 'hanging_lamp', 'pendant')):
            assert G.get(add(p, (0, 1, 0))), ('hangs on nothing', p, v)
        if any(w in v for w in ('pot_', 'tuft', 'pebbles', 'planter')):
            assert G.get(add(p, (0, -1, 0))), ('stands on nothing', p, v)
    seen, lost = reach((38, 111, 195))
    for what, (x, y, z) in {'north gate': (38, 108, 135), "the tower's room": (38, 119, 169), 'east terrace': (60, 110, 160), 'behind the arched wall': (27, 111, 185)}.items():
        ok = any(abs(q[0] - x) < 3 and abs(q[2] - z) < 3 and abs(q[1] - y) <= 1 for q in seen)
        log[f"{'one can walk to' if ok else 'NO WAY TO'} {what}"] += 1
    log['places one can walk to'], log['with no way back'] = len(seen), len(lost)
    if lost:
        print('no way back from', sorted(lost)[:60])


def build():
    south.build()                                                                        # the connection first: its linings keep their numbers
    connection = set(G)
    BESIDE.update(G)
    G.clear()
    log.clear()
    random.seed(7)
    hills()
    shell()
    beds()
    carve()
    tower()
    arched_wall()
    pools()
    dome()
    openings()
    beside(connection)
    loose_ends()
    grass()
    bands()
    face()
    stairs()
    pillars()
    G.update(LINING)
    windows()
    pipes()
    keep_ways()
    planters()
    lamps()
    trees()
    bushes()
    vines()
    loose()
    check()


def main():
    opt = dict(a[2:].split('=', 1) for a in sys.argv[1:] if '=' in a)
    build()
    if '--dry' not in sys.argv:
        print('lining: %d parts, up to %d elements' % lining.write())
    lo, hi = np.array(list(G)).min(0), np.array(list(G)).max(0)
    out = opt.get('out', OUT)
    os.makedirs(os.path.dirname(out) or '.', exist_ok=True)
    sr2_building.write_structure(np.zeros(hi - lo + 1, np.int64), out, extra={tuple(int(p[i] - lo[i]) for i in range(3)): v for p, v in G.items()})
    print('origin', lo.tolist(), 'size', (hi - lo + 1).tolist(), len(G), 'blocks', dict(log))


if __name__ == '__main__':
    main()
