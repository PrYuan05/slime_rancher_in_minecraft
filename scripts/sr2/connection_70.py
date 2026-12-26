"""The connection from the dome garden to the top of the Waterworks tower at 70% (SR2 zoneLabStrandEntranceMain_B,
cellStrandEntry_TowerHubConnectionB), to sr2_bld/strand_hub_connection.nbt.

SR2's cell is made of boxes, tubes, barrel vaults and round arches, so it is laid here from the sizes measured in the model, not
cleaned up from voxels: flat walls stay flat, and what is round is round_lining_model.py's turned elements. The materials are those
of the user's recording (play4 seg_002, 4:15 to 4:48).

Frame: x = 0.7(sx-1378), y = 100+0.7(sy-73), z = 20-0.7(sz+1059); s = SR2's own. From north to south, then west:

  passage  z 196..206             the garden's side (feet 111), half a step up to the tube (feet 112)
  tube     z 207..263             a round stone pipe and three glass bays, each with a round tank of water about it
  hall     z 264..278             barrel vault, a fountain in each side wall
  arm      z 280..286, x 24..42   barrel vault; the slime fountain at its east end; down to feet 111 over x 26..30
  alcove   z 288..292             the way on is buried
  room     x 16..22, z 277..289   two columns, a vault between two cornices
  frame    x 13..15               the big round opening the round door of the Waterworks tower stands before

The dome garden's linings are numbered after these: run garden_70.py again after this one, or its arches lose their models.

Run from the root of the repo: python -I scripts/sr2/connection_70.py [--out=<.nbt>] [--dry]        --dry: no models written
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import sr2_building
import round_lining_model as lining
from pipe_lines import Laid
from tower_a_70 import G, log, add, L, SIDE, SIX

OUT = 'src/main/resources/data/mcslime/structure/sr2_bld/strand_hub_connection.nbt'
SMOOTH, PAVING, STEEL, CORNICE = (L + n for n in ('sky_smooth', 'sky_paving', 'steel', 'sky_cornice'))
ROCK, MOSS, SAND, WATER, GLASS = L + 'violet_rock', L + 'teal_moss', 'mcslime:sr2_sand', 'minecraft:water', 'mcslime:terrarium_glass'
AXIS = (38, 115)                    # the cell the tube's middle lies in, x and y; the hall and the alcove share its x
ARM = 283                           # the same for the arm, the room and the frame: z
SHELL = 9.0                         # outer radius of the stone about it all, SR2's 8.94
COLLARS = ((207, 215, 'lH'), (227, 233, 'LH'), (241, 247, 'LH'), (256, 263, 'Lh'))     # capitals: the end stands in the water
BAYS = ((216, 226), (234, 240), (248, 255))
LAMPS = (212, 230, 244, 259)        # z of the round lamps, one on each side of the tube
ROOM = set()                        # cells to be empty

span = lambda a, b: range(a, b + 1)
box = lambda x, y, z: {(i, j, k) for i in span(*x) for j in span(*y) for k in span(*z)}


def opening(name, axis, across, up, lo, hi, ends=''):
    """A round section along `axis` over the cells lo..hi, its middle in the cell (across, up). ends: 'l', 'h' where its lower or
    higher end can be seen, 'L', 'H' in the water."""
    cut, inside = lining.cells(name)
    for d in span(lo, hi):
        shown = ''.join(e for e in ends if d == (lo if e in 'lL' else hi))
        at = lambda a, q: (across + a, up + q, d) if axis == 'z' else (d, up + q, across + a)
        ROOM.update(at(*c) for c in inside)
        for a, q in cut:
            LINING[at(a, q)] = lining.part(name, shown, axis, a, q, name == 'tube' and d in LAMPS and abs(a) == 4 and q == 0)


LINING = {}


def rooms():
    ROOM.update(box((33, 43), (111, 119), (196, 206)))                                  # passage
    for lo, hi, ends in COLLARS:
        opening('tube', 'z', *AXIS, lo, hi, ends)
    for lo, hi in BAYS:
        for a, b, ends in ((lo, lo, 'l'), (lo + 1, hi - 1, ''), (hi, hi, 'h')):
            opening('bay', 'z', *AXIS, a, b, ends)
    ROOM.update(box((33, 43), (112, 120), (264, 278)))                                  # hall
    opening('vault88', 'z', AXIS[0], 121, 264, 278)
    for x in (32, 44):                                                                  # the fountains' niches
        ROOM.update(box((x, x), (112, 114), (268, 274)))
        opening('arch56', 'x', 271, 115, x, x, 'lh')
    for z in (279, 287):                                                                # to the arm, to the alcove
        ROOM.update(box((35, 41), (112, 114), (z, z)))
        opening('arch56', 'z', AXIS[0], 115, z, z, 'lh')
    ROOM.update(box((31, 42), (112, 118), (280, 286)), box((24, 30), (111, 118), (280, 286)))     # arm
    opening('vault56', 'x', ARM, 119, 24, 42)
    ROOM.update(box((35, 41), (112, 117), (288, 292)))                                  # alcove
    opening('vault56', 'z', AXIS[0], 118, 288, 292)
    for x in (34, 42):                                                                  # its windows, two on a side
        for z in (288, 291):
            ROOM.update(box((x, x), (113, 116), (z, z + 1)))
            opening('arch16', 'x', z + 1, 117, x, x, 'l' if x == 42 else 'h')
    ROOM.update(box((43, 44), (112, 117), (281, 285)), box((23, 23), (111, 117), (281, 285)))     # slime fountain, the room's door
    opening('arch40', 'x', ARM, 118, 43, 44, 'lh')
    opening('arch40', 'x', ARM, 118, 23, 23, 'lh')
    ROOM.update(box((16, 22), (111, 117), (277, 289)), box((16, 22), (118, 118), (279, 287)))     # room, over the cornices
    opening('vault72', 'x', ARM, 119, 16, 22)
    opening('frame88', 'x', ARM, 116, 13, 15, 'lh')


def shell():
    r = lambda x, y: float(np.hypot(x - AXIS[0], y - AXIS[1]))
    for x in span(29, 47):                                                              # the round shell and what is in it
        for y in span(106, 124):
            d = r(x, y)
            if d > SHELL:
                continue
            for z in span(207, 263):
                stone = any(a <= z <= b for a, b, _ in COLLARS)
                tank = 216 <= z <= 255
                a = abs(x - AXIS[0])
                if not stone and y == 111 and a <= 7:
                    G[x, y, z] = SAND if a > 3 else STEEL if a == 3 else SMOOTH
                elif d > 8 and 209 <= z <= 261 or stone and y > 111 and (tank or z in (215, 256)):
                    G[x, y, z] = ROCK
                elif stone or y < 111:
                    G[x, y, z] = SMOOTH
                else:
                    G[x, y, z] = WATER
    cut, inside = lining.cells('tank')
    for lo, hi in BAYS:                                                                 # the tanks' round walls
        for z in span(lo, hi):
            for a, q in cut:
                LINING[AXIS[0] + a, AXIS[1] + q, z] = lining.part('tank', '', 'z', a, q)
                for i in (-1, 0, 1):
                    for j in (-1, 0, 1):
                        if (a + i, q + j) not in cut | inside:
                            G.setdefault((AXIS[0] + a + i, AXIS[1] + q + j, z), ROCK)
    for lo, hi in BAYS:                                                                 # the plain walls at its ends
        for z, end in ((lo - 1, 'h'), (hi + 1, 'l')):
            for a, q in cut | inside:
                p = (AXIS[0] + a, AXIS[1] + q, z)
                if G.get(p) == ROCK and p not in ROOM and p not in LINING:
                    LINING[p] = lining.part('tank_end', end, 'z', 0, q)
    cut, inside = lining.cells('rim136')
    for x in span(13, 15):                                                              # the big stone ring round the frame
        for a, q in inside:
            G[x, 116 + q, ARM + a] = SMOOTH
        for a, q in cut:                                                                # (its lower end is in the ledge)
            LINING[x, 116 + q, ARM + a] = lining.part('rim136', {13: 'l', 15: 'h'}.get(x, ''), 'x', a, q)
    open_ = ROOM | set(LINING)
    rooms_ = {p for p in open_ if not 208 <= p[2] <= 262 and p[0] >= 16}
    walls = set(rooms_)
    near = [(i, j, k) for i in (-1, 0, 1) for j in (-1, 0, 1) for k in (-1, 0, 1)]
    for steps in (near, SIX):                                                           # walls, floors and roofs two thick
        walls |= {add(p, d) for p in walls for d in steps}
    for p in walls:
        if p[2] < 196 or p[0] < 13 or 209 <= p[2] <= 261:
            continue
        if p[0] <= 26 and np.hypot(p[1] - 115.5, p[2] - ARM) > 8.6 and not any(add(p, d) in rooms_ for d in SIX):
            continue                                                                    # nothing that looks out from behind the ring
        G.setdefault(p, SMOOTH)
    for p in open_:
        G.pop(p, None)
    G.update(LINING)


def floors():
    for x, y, z in ROOM:
        below = (x, y - 1, z)
        if G.get(below) == SMOOTH and not 207 <= z <= 263:
            G[below] = PAVING
    for x in span(26, 30):                                                              # down from the hall to the room, half a step
        for z in span(280, 286):
            G[x, 111, z] = PAVING + '_slab[type=bottom,waterlogged=false]'
    for x in span(34, 42):                                                              # up from the garden's floor to the tube's
        G[x, 111, 206] = PAVING + '_slab[type=bottom,waterlogged=false]'
    for x in span(10, 12):                                                              # the ledge before the round door
        for z in span(278, 288):
            G[x, 110, z] = PAVING
            G[x, 109, z] = SMOOTH


def trims():
    """SR2's dark steel: a band round the hall under its vault, beams along the arm, which carry its lamps; the room's cornices"""
    for p in box((32, 44), (120, 120), (263, 279)):
        if G.get(p) == SMOOTH:
            G[p] = STEEL
    for z in (280, 286):
        for x in span(24, 42):
            G[x, 119, z] = STEEL
    for p in box((16, 22), (118, 118), (277, 278)) | box((16, 22), (118, 118), (288, 289)):
        assert G.get(p) == SMOOTH, p
        G[p] = CORNICE


RING_WIDTH = {3: 4, 9: 9}


def ring(d, middle, facing):
    """one of the mod's round brass frames, its back against the wall behind it (LabyrinthBrassRingBlock.cells: row by row from the bottom left
    as one looks at it); a cell that something else fills is left out"""
    w, i, m = RING_WIDTH[d], 0, d // 2
    dx, dz = next(k for k, v in SIDE.items() if v == facing)
    x, y, z = middle
    for cy in range(d):
        for cx in range(d):
            g = [((2 * (cx * 16 + u) + 1 - 16 * d) ** 2 + (2 * (cy * 16 + v) + 1 - 16 * d) ** 2) for u in range(16) for v in range(16)]
            if any((2 * (8 * d - w)) ** 2 <= q < (16 * d) ** 2 for q in g):
                p = (x + dz * (cx - m), y - m + cy, z - dx * (cx - m))
                if p in G:
                    log[f'ring d{d} cells under something'] += 1
                else:
                    G[p] = f'{L}brass_ring_d{d}[cell={i},facing={facing}]'
                    log[f'ring d{d} cells'] += 1
                i += 1


def put(p, state, on=None):
    """one thing into an empty cell (or into `on`)"""
    assert G.get(p) == on, (p, state, G.get(p))
    G[p] = state


def corners(x0, z0, x1, z1, y):
    """quarter rounds at the four corners of the cells x0..x1, z0..z1"""
    for x, z, facing in ((x1, z0, 'north'), (x1, z1, 'east'), (x0, z1, 'south'), (x0, z0, 'west')):
        G[x, y, z] = f'{L}sky_round_corner[facing={facing}]'


def pillars():
    for x, z, y in [(x, z, 111) for x in (33, 43) for z in (206,)] + [(x, z, 112) for x in (33, 43) for z in (267, 275)]:
        for h in range(y, 120 if z == 206 else 118):
            put((x, h, z), SMOOTH)
    for z in (279, 286):                                                                # the two round ones before the arm
        for h in range(111, 121):
            for p in box((20, 21), (h, h), (z, z + 1)):
                if p not in G:
                    G[p] = SMOOTH
            if 112 <= h <= 117:
                corners(20, z, 21, z + 1, h)


def basin(x, way, z):
    """half a round basin, 5 wide, its middle at z; x: the cell by the wall, way: +1 or -1, to where it stands out"""
    wide = 3 if z == 271 else 4
    for a in range(wide + 1):
        for b in span(-2, 2):
            p = (x + way * a, 112, z + b)
            put(p, WATER if a < wide and abs(b) < 2 else SMOOTH)
    front = x + way * wide
    for b, facing in ((-2, 'north' if way > 0 else 'west'), (2, 'east' if way > 0 else 'south')):
        G[front, 112, z + b] = f'{L}sky_round_corner[facing={facing}]'


def statue(p, kind, width, pose, tilt=0, rotation=4):
    put(p, f'mcslime:ruin_slime_statue_{kind}[pose={pose},rotation={rotation}]{{id:mcslime:ruin_slime_statue,Scale:{width},Tilt:{tilt}}}')


def fittings():
    for x, z, r in ((33, 265, 12), (43, 265, 4), (33, 277, 12), (43, 277, 4), (30, 280, 0), (30, 286, 8)):
        for h in range(5):
            put((x, 113 + h, z), f'{L}wall_lamp[part={h},rotation={r}]')
    for z, r in ((277, 0), (289, 8)):
        for h in range(5):
            put((17, 112 + h, z), f'{L}wall_lamp[part={h},rotation={r}]')
    for z in (280, 286):                                                                # from the beams, before the slime fountain
        put((40, 118, z), f'{L}lamp_chain[piece=cap]')
        for part in (0, 1):
            put((40, 116 + part, z), f'{L}ring_lamp[part={part},rotation=4]')
    grates = Laid()
    grates.piece('round_grate', (32, 115, 271), '+x')
    grates.piece('round_grate', (44, 115, 271), '-x')
    for p, v in grates.items():
        put(p, v)
    basin(32, 1, 271)
    basin(44, -1, 271)
    basin(44, -1, 283)
    statue((44, 118, 283), 'laughing', 4.3, 'wall', -26)
    statue((44, 114, 283), 'shattered', 3.6, 'wall', -26)
    G.pop((42, 112, 284))
    statue((42, 112, 284), 'cracked', 1.7, 'floor', rotation=0)
    for x, y, z, kind, plant in ((41, 112, 280, 'round', 'blue'), (41, 112, 286, 'round', 'pink'), (19, 111, 278, 'round', 'pink'), (19, 111, 288, 'round', 'pink'),
                                 (12, 111, 279, 'round', 'pink'), (12, 111, 287, 'round', 'pink'), (11, 111, 280, 'low', 'none'), (11, 111, 286, 'low', 'none')):
        put((x, y, z), f'{L}pot_{kind}[plant={plant}]')
    for x, z, side, y0, y1 in ((43, 273, 'east', 116, 119), (43, 272, 'east', 118, 119), (33, 268, 'west', 118, 119), (33, 269, 'west', 116, 119), (33, 270, 'west', 118, 119),        # over the fountains
                               (19, 280, 'east', 117, 119), (19, 279, 'east', 116, 118)):                                                                                       # the northern pillar
        sides = ','.join(f'{d}={str(d == side).lower()}' for d in ('east', 'north', 'south', 'up', 'west'))
        for y in span(y0, y1):
            put((x, y, z), f'{L}ivy[{sides},tip={str(y == y0).lower()}]')
    for h in range(118, 113, -1):                                                       # weed from the beam, beside the fountain
        put((42, h, 286), f'{L}hanging_kelp[tip={str(h == 114).lower()}]')
    # what grows in the basins: a tuft of moss under it, as high as the water
    for x, z, plant in ((34, 270, 'broad'), (33, 270, 'bud'), (34, 272, 'broad'), (33, 272, 'broad'), (42, 272, 'broad'), (43, 272, 'bud'), (42, 270, 'broad'), (41, 282, 'broad'), (42, 282, 'bud')):
        put((x, 112, z), MOSS, WATER)
        put((x, 113, z), f'{L}{plant}_grass')
    for x, z, facing, y1, thin in ((33, 271, 'east', 114, 'true'), (43, 271, 'west', 114, 'true'), (43, 282, 'west', 117, 'true'), (43, 284, 'west', 117, 'true')):        # from the two grates; beside the slime
        for y in span(113, y1):
            put((x, y, z), f"{L}water_stream[facing={facing},part={'foot' if y == 113 else 'fall'},thin={thin}]")
    put((42, 113, 283), f'{L}water_stream[facing=west,part=foot,thin=true]')            # out of its mouth
    for x, z in ((34, 271), (43, 271), (42, 283)):
        put((x, 112, z), L + 'sound[sound=labyrinth_fountain,waterlogged=true]', WATER)


def alcove():
    """the way on is buried; the two ore nodes' cells stay free"""
    for kind, x, z, (w, d, h) in (('boulder_tall', 37, 291, (2, 2, 3)), ('boulder', 40, 291, (2, 2, 2)), ('boulder', 35, 290, (2, 2, 2)), ('boulder_group', 38, 289, (2, 2, 1))):
        for k in range(h):
            for j in range(d):
                for i in range(w):
                    put((x + i, 112 + k, z + j), f'{L}violet_{kind}[facing=north,part={k * w * d + j * w + i}]')
    for p in ((38, 112, 288), (35, 112, 289)):
        put(p, L + 'violet_pebbles')
    for x in (33, 43):
        for z in (288, 289, 291, 292):
            for y in span(113, 117):
                put((x, y, z), GLASS, SMOOTH)


# The bed of the tank, measured in SR2's cell (labels: its names). Two cells wide on either side of the walk and a third on the rock's foot, x 31 and 45.
# sand laid on the bed: x, from z, to z, how high
DUNES = ((31, 221, 226, 1), (32, 224, 226, 1), (31, 234, 240, 1), (32, 235, 238, 1), (31, 236, 238, 2), (31, 251, 255, 1),          # moundSand01b, 01 (two)
         (45, 219, 226, 1), (44, 221, 225, 1), (45, 237, 240, 1), (45, 250, 255, 1), (44, 252, 255, 1), (45, 252, 254, 2))          # moundSand01b (two), 01
# blocks fallen from the ruin: x, z, how high
RUINS = ((31, 216, 2.5), (31, 217, 2), (32, 216, 1.5), (32, 217, 1), (31, 218, 1), (45, 234, 2.5), (45, 235, 2), (44, 234, 1.5), (44, 235, 1), (45, 236, 1), (31, 248, 3), (32, 248, 2), (31, 249, 2), (32, 249, 1))      # ruinBlockPile03, 04, ruinPillar03
STONES = ((31, 235, 1), (32, 235, 0), (31, 238, 0), (45, 253, 1), (44, 254, 0), (45, 255, 0), (43, 219, 0), (44, 219, 0), (33, 223, 0))      # envMagma_DarkRock, decoFieldsRock: x, z, 1 for a whole block and a slab on it, 0 for a slab
# what grows there: kind, x, z. coral stands for bushReef03 and treeReef05 / 06, anemone for popCluster02 / 03, fan for the shells, the others for the seaweeds, until there are blocks for them
SEA = [('anemone', *p) for p in ((31, 220), (32, 220), (32, 221), (43, 216), (44, 216), (44, 217), (44, 221), (44, 222), (43, 240), (44, 240), (44, 239), (32, 252), (32, 253), (31, 252), (33, 253), (43, 255))] \
    + [('coral', *p) for p in ((33, 221), (31, 224), (32, 225), (43, 218), (43, 221), (43, 224), (32, 236), (32, 237), (43, 238), (44, 249), (44, 250), (44, 251), (45, 250), (45, 251))] \
    + [('fan', *p) for p in ((33, 224), (43, 223), (33, 251), (43, 253))] \
    + [('grass', *p) for p in ((33, 219), (32, 219), (32, 224), (33, 226), (43, 222), (43, 226), (33, 234), (33, 238), (43, 236), (45, 238), (33, 249), (33, 254), (43, 251), (43, 254), (44, 225))] \
    + [('tall', *p) for p in ((31, 222), (33, 225), (32, 226), (44, 224), (45, 226), (33, 239), (32, 240), (33, 240), (43, 235), (44, 236), (33, 248), (33, 255), (43, 248), (43, 249), (45, 249))] \
    + [('kelp', *p) for p in ((31, 219, 4), (31, 226, 3), (45, 225, 5), (45, 222, 3), (31, 239, 6), (31, 240, 4), (44, 237, 3), (45, 237, 4), (32, 250, 3), (32, 254, 4), (31, 255, 5), (44, 252, 4), (45, 248, 3))]


def tank():
    """SR2's sea bed: dunes with rocks on them, what fell from the ruin, and corals and weeds in clumps, tall ones behind low ones"""
    for x, z0, z1, high in DUNES:
        for z in span(z0, z1):
            for y in range(112, 112 + high):
                G[x, y, z] = SAND
    for x, z, high in RUINS:
        for y in range(112, 112 + int(high)):
            G[x, y, z] = SMOOTH
        if high % 1:
            put((x, 112 + int(high), z), SMOOTH + '_slab[type=bottom,waterlogged=true]', WATER)
    top = lambda x, z: next(y for y in range(112, 120) if G.get((x, y, z)) == WATER)
    for x, z, whole in STONES:
        for part in ([ROCK] if whole else []) + [ROCK + '_slab[type=bottom,waterlogged=true]']:
            put((x, top(x, z), z), part, WATER)
    for kind, x, z, *high in SEA:
        c = (x, top(x, z), z)
        under = add(c, (0, -1, 0))
        if 'round_lining' in G[under]:                                                  # nothing roots on the round rock: the sand goes on up to there
            G[under] = SAND
        assert G[under] in (SAND, SMOOTH), (c, G[under])
        if kind == 'tall':
            for h, half in enumerate(('lower', 'upper')):
                put(add(c, (0, h, 0)), f'minecraft:tall_seagrass[half={half}]', WATER)
        elif kind == 'kelp':
            n = next(h for h in range(high[0] + 1) if h == high[0] or G.get(add(c, (0, h, 0))) != WATER)     # (no higher than the round wall)
            for h in range(n):
                put(add(c, (0, h, 0)), 'minecraft:kelp_plant' if h < n - 1 else 'minecraft:kelp[age=25]', WATER)      # 25: it grows no further
        else:
            put(c, 'minecraft:seagrass' if kind == 'grass' else L + {'coral': 'coral', 'fan': 'coral_fan', 'anemone': 'anemone'}[kind] + '[waterlogged=true]', WATER)
        log['in the tank: ' + kind] += 1
    for a, b in BAYS:                                                                   # its sound and its light, unseen
        put((38, 120, (a + b) // 2), L + 'sound[sound=labyrinth_aquarium,waterlogged=true]', WATER)
        for z in range(a + 1, b, 4):
            for x in (32, 44):
                put((x, 116, z), 'minecraft:light[level=14,waterlogged=true]', WATER)
    # the water stands still: nothing open at its sides or under it, and nothing but rock over it
    wet = lambda v: v is not None and (v == WATER or 'waterlogged=true' in v or 'seagrass' in v or 'kelp' in v and 'hanging' not in v)
    for p, v in G.items():
        if wet(v):
            for d in SIX:
                q = G.get(add(p, d))
                assert q is not None or d[1] > 0 and p[1] == 112 and not 209 <= p[2] <= 261, ('water runs out', p, d)


def sand():
    """SR2's drifts: in the hall's corner by the tube, along the arm's northern wall, and in the alcove"""
    for y, cells in ((111, [(33, z) for z in span(264, 266)] + [(34, z) for z in span(264, 268)] + [(35, z) for z in span(264, 268)] + [(36, z) for z in span(264, 270)] + [(37, z) for z in span(265, 269)] + [(38, 267), (38, 268)]),
                     (111, [(x, z) for x in span(35, 41) for z in span(289, 292)] + [(x, 288) for x in span(37, 40)] + [(37, 287), (38, 287), (39, 287), (38, 286), (39, 286), (37, 286), (38, 285)]),
                     (110, [(x, z) for x in (24, 25) for z in span(280, 283)] + [(23, 281), (23, 282), (22, 281), (22, 282)])):
        for x, z in cells:
            put((x, y, z), SAND, PAVING)
    for p in ((33, 112, 264), (33, 112, 265), (33, 112, 266), (34, 112, 265), (34, 112, 266)):                                     # the heap in the corner
        put(p, SAND)
    for p in ((34, 113, 266), (35, 112, 267)):
        put(p, ROCK + '_slab[type=bottom,waterlogged=false]')
    for p in ((35, 112, 265), (36, 112, 269), (24, 111, 280), (25, 111, 281), (38, 112, 286)):
        put(p, L + 'violet_pebbles')


def build():
    rooms()
    shell()
    floors()
    trims()
    pillars()
    fittings()
    alcove()
    tank()
    sand()
    ring(9, (*AXIS, 206), 'north')
    ring(9, (*AXIS, 264), 'south')


def main():
    opt = dict(a[2:].split('=', 1) for a in sys.argv[1:] if '=' in a)
    if any(not a.startswith('--') for a in sys.argv[1:]):
        sys.exit(__doc__)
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
