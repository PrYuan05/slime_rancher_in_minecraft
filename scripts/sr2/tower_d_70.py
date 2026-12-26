"""Tower D at 70% (SR2 zoneLabyrinthHub, cellHub_Tower_D), to sr2_bld/tower_d.nbt and tower_d_mechs.json.

Laid from the sizes of SR2's cylinders, rings and arches, as the garden and the button room are; colours and what is of metal follow
the user's recording (play5 seg_001, 1:30 to 3:25).

Frame: x = 0.7(sx-1378), y = 100+0.7(sy-73), z = 20-0.7(sz+1059); s = SR2's own. South is +z. feet: the height one stands at.

  foot     two drums: the west garden (feet 90) and the east terrace (feet 95, where Tower A's lower bridge comes down), steps between
           them round the north-west of the tower, broken walls, a tree
  door     south, feet 111, at the end of the main bridge: the gem door, 5 x 5 cells, two deep; it is no part of the .nbt (mechs)
  hall     behind it: stairs half round the wall to a half floor (feet 119), a pipe down from the geyser's stand
  shaft    the geyser throws one up through the empty tower to the balcony (feet 147), 28 blocks
  hallway  from there to the north under round glass, on two storeys of arches; it ends in the air, where SR2's next room begins
  outside  a balcony over the door (feet 132) and the steps to it, which lead nowhere in SR2 either

The round linings of the connection, the garden and the button room are numbered first, so their files stay good: after any of those
scripts run this one again. Cells that the two bridges hold are left to them.

Run from the root of the repo: python -I scripts/sr2/tower_d_70.py [--out=<.nbt>] [--dry]        --dry: no models and no list written
"""
import json
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import check_building
import connection_70 as south
import courtyard_70 as court
import garden_70 as garden
import round_lining_model as lining
import sr2_building
from garden_70 import COPPER, DOME_GLASS, FLAT, G, L, MOSS, PAVING, SIDE, SMOOTH, add, body, box, box2, disc, empty, far, log, ring, span
from pipe_lines import Laid
from ww_corridor_70 import RING_WIDTH

BLD = court.BLD
OUT = BLD + 'tower_d.nbt'
NEAR = {'lower_bridge': (19, 76, 6), 'main_bridge': (52, 72, 19)}
BESIDE = court.BESIDE
COURSING = L + 'sky_coursing'
C = (63.5, 10.5)                        # the tower's middle: that of block (63, 10)
CX, CZ = 63, 10
WEST, EAST = (57.6, 8.9), (72.7, 12.3)  # the two drums'
LOW, TERRACE, DOOR, FLOOR, TOP = 90, 95, 111, 119, 147                                   # feet
IN, OUTER = 8.3, 10.5                   # the wall's radii: two thick, 17 blocks across inside
GEYSER = (65, FLOOR, 11)
TUFTS = garden.tufts                    # kept: the button room's script switches the garden's own off

#        from, to (feet), inner radius (0: solid), outer, what. One course each: SR2's labyTrim is copper, its proud rings are coursed stone
RINGS = [(LOW, 100, 0, 11.5, SMOOTH), (100, 106, 0, OUTER, SMOOTH), (106, 107, 0, 11.5, COPPER), (107, 110, 0, 11.5, COURSING), (110, 111, 0, 11.5, COPPER),
         (111, 118, IN, OUTER, SMOOTH), (118, 119, IN, OUTER, COPPER), (119, 122, IN, OUTER, COURSING), (122, 123, IN, OUTER, SMOOTH),
         (123, 126, 7.4, 11.5, COURSING), (126, 127, 7.4, 11.5, COPPER), (127, 143, IN, OUTER, SMOOTH), (143, 144, IN, OUTER, COPPER),
         (144, 147, IN, 11.5, COURSING), (147, 154, 9.5, 11.5, SMOOTH), (154, 157, IN, 11.5, COURSING), (157, 158, IN, 11.5, COPPER)]


def neighbours():
    court.build()                                                                        # its linings, and those of the garden and the connection before them
    for d in (G, log, BESIDE, garden.KEEP):
        d.clear()
    for name, at in NEAR.items():
        _, P, K, names, _ = check_building.load(BLD + name + '.nbt')
        for p, k in zip((P + np.array(at)).tolist(), K.tolist()):
            BESIDE[tuple(p)] = names[k]
    garden.MID, garden.RADIUS = C, 1000                                                  # the garden's helpers work on all of G
    random.seed(13)


# --- the foot ---

def terrace():
    """cells of the part at feet 95: its own drum, the wedge of the west one in the north, the corner where the lower bridge's stairs end"""
    return set(disc(EAST, 14.7)) | {c for c in ring(WEST, 0, 21, -78, -20) if c[0] >= 61} | {c for c in box2((59, 71), (17, 25)) if far(*c, WEST) < 21}


def drums():
    body(disc(WEST, 21), 75, LOW)
    body(disc((45.2, -6.1), 4.4), 75, LOW)
    body(disc(EAST, 14.7), 75, TERRACE)
    body(terrace(), LOW, TERRACE)


angle = lambda x, z, mid: float(np.degrees(np.arctan2(z + .5 - mid[1], x + .5 - mid[0])) % 360)
#         middle, radii, [(from, to in degrees, its top)]: SR2's broken walls of big blocks, and the low one along the terrace's drop
WALLS = [(WEST, 17.6, 21, [(181, 187, 94), (187, 197, 96), (197, 204, 95), (204, 214, 96), (214, 219, 93)]),
         (WEST, 17.2, 21, [(240, 246, 94), (246, 257, 96), (257, 265, 95), (265, 277, 96)]),
         (WEST, 19.6, 21, [(277, 306, 97)]),
         (EAST, 13.2, 14.7, [(262, 318, 97), (318, 365, 96)]), (EAST, 13.2, 14.7, [(5, 27, 97), (27, 96, 96)]),
         (C, 11.5, 12.6, [(306, 340, 96), (340, 360, 97), (0, 18, 97), (18, 44, 96)])]


def walls():
    """the rows of stone on the ground, one or two blocks thick at least; the terrace's own edge"""
    for mid, r0, r1, parts in WALLS:
        for x, z in ring(mid, r0, r1):
            a = angle(x, z, mid)
            for lo, hi, top in parts:
                if lo <= a < hi or lo <= a + 360 < hi:
                    y = LOW if (x, TERRACE - 1, z) not in G else TERRACE
                    body([(x, z)], y, top, over=False)
    up = terrace()
    for x, z in up:                                                                      # where it looks down on the west garden; the bridge's stairs and the steps stay open
        if any(c not in up and (c[0], LOW - 1, c[1]) in G for c in ((x + a, z + b) for a, b in FLAT)) and far(x, z, C) > 11.5 and not 20 <= z <= 24 and z > 10:
            body([(x, z)], TERRACE, TERRACE + 1, over=False)


STEPS = (62.1, 3.9)                     # the middle of the quarter turn from the garden to the terrace


def half(x, z, top, under):
    """one column of a stair, its top at `top` (halves), stone under it from `under` on"""
    y = int(np.ceil(top)) - 1
    if (x, y, z) in G:
        return
    for h in range(under, y):
        G.setdefault((x, h, z), SMOOTH)
    G[x, y, z] = SMOOTH if top == int(top) else SMOOTH + '_slab[type=bottom,waterlogged=false]'
    garden.KEEP.update((x, y + h, z) for h in range(4))


def steps():
    for x, z in ring(STEPS, 5, 9.8, 176, 272):                                           # labyStairsSpiral_r1_90 (8)
        half(x, z, LOW + min(10, int(max(0, angle(x, z, STEPS) - 180) / 9) + 1) / 2, LOW)
    for x, z in ring((59, 14.9), 5.4, 8.9, 92, 184):                                     # (6): from the ring round the tower to the balcony over the door
        if far(x, z, C) > OUTER:
            top = 127 + min(10, int((182 - angle(x, z, (59, 14.9))) / 9) + 1) / 2
            half(x, z, top, int(np.ceil(top)) - 3)


# --- the tower ---

def tower():
    for y0, y1, r0, r1, what in RINGS:
        body(ring(C, r0, r1), y0, y1, what)
    inner = ring(C, 7.4, IN)
    body(inner, 126, 127, COURSING)                                                      # copper on the outside of that ring only
    body(ring(C, IN, 9.5), 146, 147, COPPER)                                             # the ledge's lip
    body(disc(C, IN), 110, 111, MOSS)


def stairs():
    """half a turn along the wall, from beside the door to the half floor (labyStairsSpiral_r1_90 (4), (5)), a stone railing on the open side"""
    for x, z in ring(C, 3.9, IN):
        i = int(((angle(x, z, C) - 112) % 360) / 10)
        if i < 16:
            top = DOOR + (i + 1) / 2
            half(x, z, min(FLOOR, top + 1) if far(x, z, C) < 4.9 else top, max(DOOR, int(np.ceil(top)) - 2))
    floor = {(x, z) for x, z in disc(C, IN) if x >= (64 if z <= 6 else 65)} | set(disc((65.5, 11.5), 3.9))
    for c in floor:
        G[c[0], 117, c[1]] = SMOOTH
        edge = any((c[0] + a, c[1] + b) not in floor and (c[0] + a, 118, c[1] + b) not in G for a, b in FLAT)
        G[c[0], 118, c[1]] = COPPER if edge else MOSS if c[0] >= 66 and c[1] <= 7 else PAVING       # grass and flowers in the north-east, as the recording has it


def dome():
    """the skylight: glass, three copper ribs, a stone disc in the middle with a copper rim (labyrinthSkylight)"""
    r0, h0, y0 = 11.5, 7.3, 158
    n = 13
    x, y, z = np.meshgrid(np.arange(-n, n + 1) + CX, np.arange(-1, 10) + y0, np.arange(-n, n + 1) + CZ, indexing='ij')
    dx, dz = x - CX, z - CZ
    r = np.hypot(dx, dz)
    on = (r / r0) ** 2 + ((y + .5 - y0) / h0) ** 2 < 1
    core = on.copy()
    for a, s in ((0, 1), (0, -1), (1, -1), (2, 1), (2, -1)):
        core &= np.roll(on, s, a)
    skin = on & ~core & (y >= y0)
    a = np.arctan2(dz, dx)
    rib = np.min([np.abs((a - np.radians(k) + np.pi) % (2 * np.pi) - np.pi) for k in (90, 208, 332)], 0) * r <= .8
    for c in np.argwhere(skin):
        c = tuple(c)
        G[int(x[c]), int(y[c]), int(z[c])] = COPPER if rib[c] else DOME_GLASS
    for y1 in (163, 164):
        body(disc(C, 4.5), y1, y1 + 1)
    body(ring(C, 3.5, 4.5), 163, 164, COPPER)
    body(disc(C, 2.5), 165, 166, COPPER)


def balconies():
    top = {c for c in disc((63.5, 1), 7.7) if far(*c, C) < 9.5}                          # inside, where the geyser throws one
    body(top, 143, 146)
    for x, z in top:
        G[x, 146, z] = COPPER if any((x + a, z + b) not in top and (x + a, 146, z + b) not in G for a, b in FLAT) else PAVING
    for y, r in ((127, 2.6), (128, 3.6), (129, 4.6), (130, 5.4)):                        # over the door, on its round corbel
        body([c for c in disc((63.5, 19.5), r) if c[1] > 18], y, y + 1)
    out = {c for c in disc((63.5, 19.5), 6.2) if c[1] > 18 and far(*c, C) > OUTER}
    for x, z in out:
        G[x, 131, z] = COPPER if any((x + a, z + b) not in out and (x + a, 131, z + b) not in G for a, b in FLAT) else MOSS


# --- the door ---

def brass(d, middle, facing, keep=lambda cx, cy: True, legs=0):
    """one of the mod's brass rings, or a part of it: keep says which of its cells, counted from its lower left as one looks at it.
    legs: bands under both ends of its upper half"""
    w, m, i = RING_WIDTH[d], d // 2, 0
    dz = {'south': 1, 'north': -1}[facing]
    x, y, z = middle
    put = lambda p, v: log.update([f'ring d{d} cells' if G.setdefault(p, v) == v else f'ring d{d} cells under something'])
    for cy in range(d):
        for cx in range(d):
            g = [(2 * (cx * 16 + u) + 1 - 16 * d) ** 2 + (2 * (cy * 16 + v) + 1 - 16 * d) ** 2 for u in range(16) for v in range(16)]
            if any((2 * (8 * d - w)) ** 2 <= q < (16 * d) ** 2 for q in g):
                if keep(cx, cy):
                    put((x + dz * (cx - m), y - m + cy, z), f'{L}brass_ring_d{d}[cell={i},facing={facing}]')
                i += 1
    for h in range(1, legs + 1):
        for cx, turn in ((0, 1), (d - 1, 3)):
            put((x + dz * (cx - m), y - h, z), f'{L}brass_band[facing={facing},shape=straight,turn={turn},width={w}]')


def lay(name, axis, across, up, lo, hi, ends='', clear=True):
    """a round section at once (garden.arch keeps them for later)"""
    cut, inside = lining.cells(name)
    for d in span(lo, hi):
        shown = ''.join(e for e in ends if d == (lo if e == 'l' else hi))
        at = lambda a, q: (across + a, up + q, d) if axis == 'z' else (d, up + q, across + a) if axis == 'x' else (across + a, d, up - q)
        if clear:
            empty(at(*c) for c in inside)
        for a, q in cut:
            G[at(a, q)] = lining.part(name, shown, axis, a, q)
    return cut, inside


def door():
    body(box2((57, 69), (17, 19)), DOOR, 118)                                            # a flat piece of wall, three thick, for the door and its frames
    empty(box((57, 69), (DOOR, 117), (20, 21)))
    empty(box((61, 65), (DOOR, 115), (18, 19)))                                          # the gem door's own cells
    empty(box((61, 65), (111, 112), (17, 17)))
    line = box((57, 69), (118, 118), (19, 20))                                           # the copper line, straight over that wall, one block out: the outer
    assert all(G.get(p, COPPER) == COPPER for p in line)                                 # quarter rounds run up into it from below, as SR2's do
    G.update((p, COPPER) for p in line)
    lay('arch40', 'z', CX, 113, 17, 17, 'lh')                                            # both ends: the higher one is seen while the gem door is open
    G.update((p, PAVING) for p in box((61, 65), (110, 110), (17, 19)))


GEMS = {'twin': (60, 116, 20), 'sloomber': (63, 117, 20), 'shadow': (66, 116, 20)}      # LabyrinthTowerGemBlock.Kind.at over the door at (63, 113, 19)


def frames():
    """SR2's bronze about the door: an arch, a quarter round on each side of its foot, one down from the copper line to each of the outer lamps.
    The three lamps join it: each outer quarter round to the arch, and the arch's top to the copper line. Without them the quarter rounds
    end in the air (user 2026-12-25), so they stand in the nbt, dull; the door lights them"""
    upper = lambda cx, cy: cy > 2
    brass(7, (CX, 113, 20), 'south', upper, 2)                                          # its feet stand on the main bridge's deck, which leaves them the place
    brass(7, (CX, 113, 16), 'north', upper, 2)
    brass(7, (60, 110, 20), 'south', lambda cx, cy: cx < 3 and cy > 3)
    brass(7, (66, 110, 20), 'south', lambda cx, cy: cx > 3 and cy > 3)
    brass(7, (60, 119, 20), 'south', lambda cx, cy: cx < 3 and cy < 2)
    brass(7, (66, 119, 20), 'south', lambda cx, cy: cx > 3 and cy < 2)
    for k, p in GEMS.items():
        assert p not in G, ('a gem lamp has no place', k, p, G[p])
        G[p] = f'{L}tower_gem_{k}[facing=south,lit=false]'
    brass(9, (CX, 151, 2), 'south', lambda cx, cy: cy > 3, 4)                            # inside, round the way to the hallway
    brass(15, (CX, 151, -3), 'north', lambda cx, cy: cy >= 7)                            # outside: a tall ring with straight sides
    brass(15, (CX, 146, -3), 'north', lambda cx, cy: cy <= 7)
    for y in span(147, 150):
        for x, turn in ((70, 1), (56, 3)):
            G[x, y, -3] = f'{L}brass_band[facing=north,shape=straight,turn={turn},width={RING_WIDTH[15]}]'


# --- the hallway ---

RIBS = [(-2, 0), (-12, -10), (-23, -21)]                                                 # the first one in the tower's wall
BAYS = [(-9, -3), (-20, -13), (-33, -24)]
END = -33


def hallway():
    wall = box((58, 59), (147, 151), (END, 1)) | box((67, 68), (147, 151), (END, 1))
    for x, y, z in box((58, 68), (145, 146), (END - 2, 1)) | wall:
        if far(x, z, C) > IN:
            G[x, y, z] = COURSING if y in (145, 151) else SMOOTH
    ends = [(151, 1), (146, -1)]                                                         # the flange: two half rounds and what is between them
    cut, inside = lining.cells('rim120')
    for z in span(-2, 1):
        for y, way in ends:
            for a, q in cut | inside:
                if q * way >= 0 and far(CX + a, z, C) > 9.5 and (CX + a, y + q, z) not in G:
                    G[CX + a, y + q, z] = SMOOTH if (a, q) in inside else lining.part('rim120', 'l' if z == -2 else '', 'z', a, q)
        body([(x, z) for x in span(56, 70) if far(x, z, C) > 9.5], 147, 151, over=False)
    for x, z in [(x, z) for x in span(56, 70) for z in (0, 1)]:                          # nothing of it under the dome
        if 'glass' not in G.get((x, 158, z), 'glass'):
            del G[x, 158, z]
    body([(x, 1) for x in span(58, 68)], 147, 157, over=False)                           # flat behind the inner arch
    empty(box((58, 68), (147, 156), (2, 2)))
    for lo, hi in RIBS:
        if lo != -2:
            for z in span(lo, hi):
                cut, inside = lining.cells('rim88')
                for a, q in cut | inside:
                    G[CX + a, 152 + q, z] = SMOOTH if (a, q) in inside else lining.part('rim88', {lo: 'l', hi: 'h'}.get(z, ''), 'z', a, q)
    empty(box((60, 66), (147, 151), (END, 1)))
    for lo, hi in RIBS:
        lay('vault56', 'z', CX, 152, lo, hi if hi else 1, 'lh')
    for lo, hi in BAYS:
        lay('sky70', 'z', CX, 152, lo, lo, 'l')
        lay('sky70', 'z', CX, 152, lo + 1, hi - 1)
        lay('sky70', 'z', CX, 152, hi, hi, 'h')
    for z in span(END, 1):
        for x in span(60, 66):
            G[x, 146, z] = COPPER if x in (60, 66) and z < -2 else PAVING
        if any(lo <= z <= hi for lo, hi in BAYS):
            for x in (59, 67):                                                           # SR2's copper along the shoulder, under the glass
                G[x, 151, z] = COPPER
    for z in (END - 2, END - 1):
        for x in span(59, 67):
            G[x, 146, z] = PAVING


PILLARS = (-1, -17, -33)                # z of the round pillars; the first one stands before the tower's wall


def arcades():
    """what carries it: tall openings, round at both ends, on wide arches between three round pillars (lB_Arch, labyrinthPillar01)"""
    free = lambda p: far(p[0], p[2], C) > OUTER and p not in G
    for p in box((60, 66), (111, 144), (END - 1, 1)):
        if free(p):
            G[p] = COURSING if p[1] in (119, 120) else SMOOTH
    mine = lambda p: far(p[0], p[2], C) > OUTER
    for x in span(60, 66):
        ends = {60: 'l', 66: 'h'}.get(x, '')
        for name, up, mids in (('vault72', 139, (0, -11, -22, -33)), ('bowl72', 126, (0, -11, -22, -33)), ('arch104', 111, (-9, -25))):
            cut, inside = lining.cells(name)
            for mid in mids:
                for a, q in cut | inside:
                    p = (x, up + q, mid + a)
                    if mine(p) and END - 1 <= p[2] < (-2 if up > 111 else 1):
                        if (a, q) in inside:
                            G.pop(p, None)
                        else:                                                            # the last row, in the open: whole stone
                            G[p] = SMOOTH if p[2] < END else lining.part(name, ends, 'x', a, q)
        for mid in (0, -11, -22, -33):                                                   # the straight middle of each
            for z in span(mid - 4, mid + 4):
                for y in span(126, 138):
                    if mine((x, y, z)) and END - 1 <= z < -2:
                        G.pop((x, y, z), None)
    for z in PILLARS:
        garden.pillar(CX, z, TERRACE if z == -1 else 59, 110)


# --- the ground ---

def paths():
    """paved: round the tower on the terrace, from the bridge's stairs and to the steps; in the garden along SR2's loose flags (decoRuinBlockPath)"""
    out = set(ring(C, 11.5, 15.2, -95, 118)) | set(box2((59, 66), (19, 24))) | set(box2((61, 66), (-6, 0)))
    for (x0, z0), (x1, z1) in (((54, 2.5), (50, 5)), ((50, 5), (45, 9)), ((45, 9), (42, 16)), ((42, 16), (45, 24))):
        for t in np.linspace(0, 1, 12):
            out |= set(disc((x0 + (x1 - x0) * t, z0 + (z1 - z0) * t), 1.6))
    return out


def grass():
    """moss on the ground, a stone rim along every drop, the paths paved"""
    way = paths()
    for x, y, z in [p for p, v in G.items() if v == SMOOTH and p not in BESIDE and p[1] in (LOW - 1, TERRACE - 1) and add(p, (0, 1, 0)) not in G]:
        edge = any((x + a, y, z + b) not in G for a, b in FLAT)
        G[x, y, z] = PAVING if (x, z) in way else SMOOTH if edge else MOSS
    for x, z in way:
        for f in (LOW, TERRACE):
            if G.get((x, f - 1, z)) == PAVING:
                garden.KEEP.update((x, f + h, z) for h in range(3))


# --- fittings ---

def pipes():
    s = Laid()
    end = s.slanted((65, 116, 11), '-y', '+x', 3)                                        # down from under the geyser, aslant to the floor (labyPipeZ_01)
    s.seat((end[0], end[1] - 1, end[2]), '+y')
    body(box2((55, 57), (17, 19)), 92, 95)                                               # out of the tower's foot in the south-west, into the ground
    s.seat((56, 93, 20), '+z')
    s.piece('elbow', (56, 93, 21), '+z', '-y')
    foot = min(p for p in s if p[0] == 56 and p[1] < 92)[1]
    s.seat((56, LOW, 23), '+y')
    log['the bend ends at'] = foot
    for p, v in s.items():
        assert p not in G, ('pipe', p, G.get(p))
        G[p] = v


def lamps():
    wall = [(56, 4, 14), (70, 4, 2), (56, 16, 10), (70, 16, 6)]                         # x, z, turn: on the round wall over the ledge
    for x, z, r in wall:
        a, b = np.sign(x - C[0]), np.sign(z - C[1])                                      # a corner of the round wall: stone behind it on both sides
        at = min((c for c in ring(C, 7.5, 9.5) if (c[0], 148, c[1]) not in G and (c[0] + a, 148, c[1]) in G and (c[0], 148, c[1] + b) in G), key=lambda c: (c[0] - x) ** 2 + (c[1] - z) ** 2)
        for h in range(5):
            south.put((at[0], 148 + h, at[1]), f'{L}wall_lamp[part={h},rotation={r}]')
    for z in (-1, -11, -22):
        for x, r in ((60, 12), (66, 4)):
            for h in range(5):
                south.put((x, 147 + h, z), f'{L}wall_lamp[part={h},rotation={r}]')
    for x, y, z, side in ((51, 93, 10, 'west'), (54, 93, 17, 'south'), (75, 98, 10, 'east'), (68, 98, 21, 'south')):      # at the foot
        found = [(abs(c[0] - x) + abs(c[1] - z), c) for c in ring(C, 11, 12.6) if (c[0], y, c[1]) not in G and (c[0] - court_way(side)[0], y, c[1] - court_way(side)[1]) in G]
        c = min(found)[1]
        south.put((c[0], y, c[1]), f'{L}capsule_lamp[facing={side}]')


court_way = lambda side: {'east': (1, 0), 'west': (-1, 0), 'south': (0, 1), 'north': (0, -1)}[side]


def statues():
    """ruinSlimeStatue06, one on each side of the way in"""
    for x, r in ((67, 1), (59, 15)):
        south.statue((x, TOP, 4), 'cracked', 2.6, 'floor', rotation=r)


#        foot (x, z), feet, crown: middle, half width, from, to
TREES = [((82, 5), 95, (81.4, 6), 5.2, 101, 107, 0), ((62, -10), 95, (62.1, -9.8), 3.4, 99, 103, 0)]
SMALL = [(79, 17, 95), (40, 11, 90)]
BUSH = [(49, -6, 90, 3), (75, -1, 95, 3), (75, 8, 95, 3), (76, 24, 95, 3), (41, 8, 90, 2), (38, 10, 90, 2), (58, -8, 90, 3), (74, 10, 95, 2), (48, -7, 90, 2), (68, 21, 95, 2), (62, 25, 95, 2),
        (74, 16, 95, 3), (72, 19, 95, 2), (52, 26, 90, 3), (60, 27, 90, 3), (47, 27, 90, 2), (52, 14, 90, 2), (51, 6, 90, 2)]
ROCKS = [('boulder', 81, 2, 95), ('boulder_group', 82, 9, 95), ('boulder_tall', 65, -9, 95), ('boulder_tall', 57, -6, 90), ('boulder_group', 52, -3, 90), ('boulder', 45, -3, 90),
         ('boulder_group', 48, -8, 90), ('boulder', 75, 22, 95), ('boulder', 54, 24, 90), ('pebbles', 42, -4, 90), ('pebbles', 46, -9, 90), ('pebbles', 72, -4, 95), ('pebbles', 84, 11, 95), ('pebbles', 78, 22, 95),
         ('boulder_group', 60, 9, 111), ('boulder', 60, 12, 111), ('pebbles', 62, 8, 111)]
FLOWERS = [(76, 10, 95), (78, 13, 95), (79, 15, 95), (81, 12, 95), (82, 16, 95), (77, 20, 95), (80, 21, 95), (79, 10, 95), (76, 14, 95), (83, 14, 95), (48, 20, 90), (50, 23, 90), (43, 20, 90),
           (62, 12, 111), (64, 14, 111), (66, 7, 111), (68, 7, 111), (62, 5, 111), (69, 14, 111), (65, 4, 111), (61, 7, 111), (67, 15, 111), (64, 9, 111), (68, 5, 119), (69, 6, 119), (67, 4, 119), (70, 7, 119), (62, 21, 132), (65, 22, 132), (67, 20, 132), (60, 21, 132)]
#        x, top, z, length, wide: on the garden's broken walls
WALL_IVY = [(41, 95, 5, 4, 3), (51, 95, -6, 4, 3), (57, 95, -7, 4, 2)]
#        angle (0 east, 90 south), top, length, width along the wall: on the tower's foot; in the hall
OUTSIDE = [(-163, 95, 4, 5), (-178, 94, 3, 4), (160, 95, 4, 4), (143, 99, 5, 5), (-128, 98, 4, 4), (-112, 103, 7, 4), (-92, 103, 5, 3), (37, 99, 4, 4), (62, 103, 5, 4), (8, 100, 5, 4), (20, 99, 3, 3), (-14, 99, 4, 3), (-60, 102, 6, 2)]
INSIDE = [(-154, 119, 8, 6), (-124, 120, 9, 6), (-103, 116, 5, 4), (-76, 116, 5, 5), (-39, 116, 6, 7), (-8, 116, 4, 4), (12, 116, 6, 6), (150, 113, 3, 4), (180, 122, 4, 5), (8, 122, 4, 5), (48, 122, 4, 5), (80, 122, 3, 4), (-140, 122, 4, 4), (-70, 122, 3, 4)]
LEDGE = [-12, -45, -110, -146, 148, 114]                                                 # what grows on the ring at 127 and up the wall over it


def curtain(a, top, long, wide, r0, r1):
    """ivy on the round wall between two radii, longest in the middle; a cell in a corner of the wall holds on to both sides"""
    turn = lambda c: (angle(*c, C) - a + 180) % 360 - 180
    for x, z in ring(C, r0, r1):
        t = np.radians(turn((x, z))) * (r0 + r1) / wide
        if abs(t) > 1:
            continue
        runs = [[]]
        for y in range(top, top - max(2, round(long * (1 - .55 * t * t) + random.uniform(-.9, .9))), -1):
            on = [SIDE[d] for d in FLAT if G.get((x + d[0], y, z + d[1])) in (SMOOTH, MOSS, PAVING, COPPER, COURSING) and (x + d[0], y, z + d[1]) not in BESIDE]
            if (x, y, z) in G or not on:                                                 # a step of the stairs: it goes on under it
                runs.append([])
            else:
                runs[-1].append(((x, y, z), on))
        for run, p, on in [(run, *c) for run in runs for c in run]:
            G[p] = f'{L}ivy[' + ','.join(f'{s}={str(s in on).lower()}' for s in ('east', 'north', 'south', 'up', 'west')) + f',tip={str(p == run[-1][0]).lower()}]'
        log['strands of ivy'] += any(runs)


def plants():
    keep = garden.KEEP
    for x, z in box2((61, 65), (12, 17)) + box2((58, 60), (18, 25)):                     # the way in; the bridge's stairs
        keep.update((x, y, z) for y in span(DOOR, DOOR + 3) for y in (y, y - DOOR + TERRACE))
    for x, z in box2((60, 66), (0, 6)):
        keep.update((x, y, z) for y in span(TOP, TOP + 2))
    garden.TREES, garden.SMALL, garden.CYPRESS, garden.BUSH, garden.POTS, garden.ROCKS = TREES, SMALL, [], BUSH, [], ROCKS
    garden.trees()
    garden.bushes()
    garden.VINES = WALL_IVY
    garden.vines('ivy', (SMOOTH, MOSS, PAVING, COPPER, COURSING))
    for a in LEDGE:
        for x, z in ring(C, 7.4, IN):
            if abs((angle(x, z, C) - a + 180) % 360 - 180) < 21:
                garden.leaf((x, 127, z), 1)
        curtain(a, 133, 6, 6, 7.3, IN)
    for v in OUTSIDE:
        curtain(*v, OUTER, 12.6)
    for v in INSIDE:
        curtain(*v, 7.3, IN)
    for a in range(150, 272, 12):                                                        # and up along the inside of the stairs' railing
        curtain(a, DOOR + (a - 112) // 20, 3, 1.4, 2.9, 3.9)
    garden.tufts = lambda cells: None                                                    # the flowers first
    garden.loose()
    for x, z, y in FLOWERS:
        at = garden.spot(x, z, y, garden.ground, 2)
        if at:
            G[at] = L + 'amber_poppy'
        log['flowers' if at else 'no place for a flower'] += 1
    TUFTS([(p, v) for p, v in G.items() if p not in BESIDE and p[1] < 111])


# --- checks and the list of what is left out ---

def check():
    for p, v in G.items():
        if p in BESIDE:
            assert v == BESIDE[p], ("a neighbour's block was changed", p, v, BESIDE[p])
        elif any(w in v for w in ('tuft', 'pebbles', 'poppy')):
            assert G.get(add(p, (0, -1, 0))), ('stands on nothing', p, v)
    for p in box((63, 67), (FLOOR, TOP + 3), (9, 13)):
        assert p not in G, ('in the way of the geyser', p, G[p])
    places = {'the terrace': (74, 95, -2), 'the west garden': (44, 90, 18), "the lower bridge's stairs": (56, 96, 22), 'the hall': (64, 111, 12), 'the half floor': (69, 119, 12),
              'the balcony': (63, 147, 5), "the hallway's end": (63, 147, -30)}
    met = lambda seen, p: any(abs(q[0] - p[0]) < 2 and abs(q[2] - p[2]) < 2 and abs(q[1] - p[1]) <= .5 for q in seen)
    for start, see in (((63, 95, -5), list(places)[:3]), ((63, 111, 24), list(places)[3:5]), ((63, 147, 3), list(places)[5:])):
        seen, lost = garden.reach(start, LOW - 1)
        for what in see:
            log[f"{'one can walk to' if met(seen, places[what]) else 'NO WAY TO'} {what}"] += 1
        lost = [q for q in lost if (q[0], int(np.ceil(q[1])) - 1, q[2]) not in BESIDE]
        if lost:
            print('no way back to', start, 'from', len(lost), sorted(lost)[:30])


RULE = {
    'gate_id': 'labyrinth:sky_gem_door（還沒寫進 LabyrinthLayout）',
    'required_parts': ['sloomber', 'shadow', 'twin'],
    'statues': {'sloomber': '塔 A 上層，檔案在 main_bridge：mod (62, 137, 47)', 'shadow': '塔 C：mod (-3, 129, 16)', 'twin': '塔 E：mod (-38, 117, 70)'},
    'how': '三座雕像填同一個 GateId，PartId 各填自己的名字，RequiredParts 填三個。餵了哪座，門上就亮哪顆；三座都餵過門才開，開了就一直開著。',
    'leads_to': '開關房。這扇門是唯一的路。',
    'no_way_round': '離線查過（門關著、走廊北端接上開關房、挖得掉的方塊都當作沒有）：從外面進不了大廳、直井、陽台和走廊。走廊北端現在是開口，開關房要先接上，門才擋得住；開關房自己的外牆和其他出口也不能通到外面。',
    'tests_when_wired': ['只餵一座、只餵兩座：門不開', '每座只亮自己的那顆寶石', '三座都餵過：門打開，存檔重開後還是開的',
                         '門關著時，從外面走不進也飛不進大廳、走廊和開關房', '重置迷宮後三座雕像、三顆寶石和門都回到沒餵過的樣子'],
}


def write_list(lo, size):
    """tower_d_mechs.json: what the game has to put there, and what SR2 has there and we do not"""
    at = lambda *m: {'struct': [m[i] - lo[i] for i in range(3)], 'mod': list(m)}
    out = {
        'building': 'tower_d', 'sr2_cell': 'zoneLabyrinthHub_C/cellHub_Tower_D', 'origin_mod_y100': lo, 'size': size, 'scale': .7,
        'scale_note': '照塔 A 的 70%：1.0 的座標 (x,y,z) 換成 (0.7x, 100+0.7(y-100), 20+0.7(z-20))。',
        'build_note': 'scripts/sr2/tower_d_70.py 直接照 SR2 的圓筒、環和拱的尺寸砌，沒有用體素轉換。圓窗、圓肋和拱的 labyrinth_round_lining 編號接在 courtyard_70.py 後面。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs；只有標 in_nbt 的已經在 nbt 裡。',
        'mechs': [
            {'kind': 'gem_door（寶石圓門，Sloomber、Shadow、Twin 三座雕像都餵過才開）', 'sr2_node': 'Main Nav/objLabyrinthPlortDoor02Small (2)', **at(63, 113, 19), 'sr2_centre_mod': [63.5, 113.0, 19.5],
             'block': 'mcslime:labyrinth_tower_gem_door[facing=south,gate=shut,part=0..49]', 'facing': 'south',
             'cells': '門洞 5×5×2，nbt 裡是空的，放上地圖時要另外放 50 格：x = 61 + part%5、y = 115 − (part/5)%5、z = 19（part 0～24）或 18（25～49）；裡側 z 17 有圓拱（寬 5）。',
             'block_entity': {'part': 22, 'GateId': 'labyrinth:sky_gem_door'},
             'measured': '圓盤直徑 4.67 格、厚 0.64；中間四面菱形寶石，尖到尖 1.53 格，外面的菱形框 2.2 格。左半邊兩道淺溝由下往上，到上面往左彎。',
             'rule': RULE},
            *({'kind': f'gem_lamp_{k}（門上的指示寶石，{k} 雕像餵過才亮）', 'sr2_node': f'Constructs/{off} 和 {on}（外框 Mountains/{frame}）', **at(*GEMS[k]), 'sr2_centre_mod': c,
               'block': f'mcslime:labyrinth_tower_gem_{k}[facing=south,lit=false]', 'in_nbt': True, 'facing': 'south', 'part': k, 'look_off': '灰綠色玻璃球', 'look_on': look,
               'measured': f'寶石直徑 0.88 格，銅框 {size} 格；一格放一顆，銅框的模型超出格子。',
               'note': '已經在 nbt 裡，不用另外放：門框上方兩條弧要接到它，拱頂也靠它接到銅線。亮不亮由寶石門管。'}
              for k, c, off, on, frame, size, look in (
                  ('twin', [60.6, 116.0, 21.1], 'Sphere (3)_Twin_Off', 'Sphere (3)_Twin_On', 'labyrinthAccentWindow01_gold_0', '1.9×1.8', '上面白帶淡藍、下面桃紅（錄影）'),
                  ('sloomber', [63.5, 117.5, 21.3], 'Sphere_SloomberOff', 'Sphere_SloomberOn', 'labyrinthAccentWindow01_gold_0 (1)', '1.7×2.3', '粉紅，上緣淡藍紫（錄影）'),
                  ('shadow', [66.4, 116.0, 21.1], 'Sphere (2)_ShadowOff', 'Sphere (2)_Shadow_On', 'labyrinthAccentWindow01_gold_0 (2)', '1.8×1.8', '沒有拍到；SR2 用的材質是 plortShadowBase，先照我們的 Shadow plort'))),
            {'kind': 'labyrinth_geyser（迷宮大噴泉 5×5，把人往上推）', 'sr2_node': 'Constructs/labyGeyser_0 (3)', **at(*GEYSER), 'sr2_centre_mod': [65.3, 119.5, 11.0],
             'block': 'mcslime:labyrinth_geyser[cell=12,patina=false]', 'cells': '5×5 一起放：dx、dz 各 -2..2，cell=(dz+2)*5+(dx+2)；mod／struct 是中心格（cell=12）',
             'block_entity': {'Lift': 31}, 'lift': 31, 'target_y': 147, 'clear_to_y': 163,
             'height_note': '從腳高 119 到上面陽台腳高 147，要升 28 格；一般的噴泉只推約 22 格。這一座的中心格要寫 Lift=31（從格柵頂面算的格數，LabyrinthGeyserBlockEntity），其他噴泉不寫，照舊。上方 5×5 到 y 162 都是空的。',
             'measured': '離線用原版的飛行算式模擬（生存、無噴射背包，150 種站法和方向）：推 28 格有 99 種站上陽台，31 格有 135 種；沒上去的會落回來再噴一次。還沒在遊戲裡量。'},
            {'kind': 'open_end（走廊北端是開口，外面是空的）', 'sr2_node': 'Solid Filler/labyCurvedGlass', **at(63, 147, END), 'facing': 'north', 'cells': 'x 60–66、y 147–155；地板再往北伸 2 格到 z -35',
             'note': 'SR2 從這裡走到開關房（cellHubSwitchRoom）。接上之前，玩家會從這裡掉下去。'},
        ],
        'not_built': {
            '資源點': [{'sr2': n, 'mod': m} for n, m in (('ResourceNodeSpawnerHive_RoyalJelly', [79.1, 100.3, 3.2]), ('ResourceNodeSpawnerHive_RoyalJelly', [79.8, 100.2, 8.3]), ('ResourceNodeSpawnerHive_RoyalJelly', [84.6, 100.8, 6.2]),
                                                     ('ResourceNodeSpawnerOre_TinPetal/BlackIndigo', [77.6, 95, 23.1]), ('ResourceNodeSpawnerOre_TinPetal/BlackIndigo', [78.1, 95.6, 1.0]), ('treePolaricherry03', [74.6, 98.1, 9.3]))],
            '穩定力場生成點': [{'sr2': 'StabilizingFieldSpawner', 'mod': [79.5, 96, 12.1]}],
            '史萊姆生成點': [{'sr2': 'nodeSlimeTrigger', 'mod': m} for m in ([40.2, 92.4, 6.2], [51.4, 92.3, -7.2], [42.0, 92.1, .7], [64.0, 110.6, 9.1], [64.8, 119.4, 11.2], [60.6, 148.9, 5.3], [67.5, 148.9, 4.5])]},
        'decor': {'石雕史萊姆': 'ruin_slime_statue_cracked ×2，陽台兩邊', '燈': '壁燈 10、膠囊燈 4', '圓石柱': 'labyrinth_pillar_ringed ×3，撐走廊', '金環': 'labyrinth_brass_ring d7、d9、d15 加 labyrinth_brass_band', '藤': 'labyrinth_ivy（SR2 廳裡的藤有藍色果子，我們的沒有）'}}
    with open(OUT.replace('.nbt', '_mechs.json'), 'w', encoding='utf-8', newline='') as f:
        f.write((json.dumps(out, ensure_ascii=False, indent=1) + '\n').replace('\n', '\r\n'))


def build():
    neighbours()
    drums()
    court.carve((30, 92), (70, 96), (-20, 34), LOW - 4)
    court.ours(LOW - 4)
    G.update(BESIDE)
    tower()
    door()
    balconies()
    stairs()
    dome()
    hallway()
    arcades()
    walls()
    steps()
    empty(p for p in list(G) if p in BESIDE)
    G.update(BESIDE)
    grass()
    frames()
    pipes()
    lamps()
    statues()
    plants()
    check()
    empty(list(BESIDE))


def main():
    opt = dict(a[2:].split('=', 1) for a in sys.argv[1:] if '=' in a)
    build()
    if '--dry' not in sys.argv:
        print('lining: %d parts, up to %d elements' % lining.write())
    lo, hi = np.array(list(G)).min(0), np.array(list(G)).max(0)
    out = opt.get('out', OUT)
    os.makedirs(os.path.dirname(out) or '.', exist_ok=True)
    sr2_building.write_structure(np.zeros(hi - lo + 1, np.int64), out, extra={tuple(int(p[i] - lo[i]) for i in range(3)): v for p, v in G.items()})
    if '--dry' not in sys.argv:
        write_list(lo.tolist(), (hi - lo + 1).tolist())
    print('origin', lo.tolist(), 'size', (hi - lo + 1).tolist(), len(G), 'blocks', dict(log))


if __name__ == '__main__':
    main()
