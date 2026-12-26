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
import connection_parts as parts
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
    for x in span(13, 15):                                                              # under the round frame: its own stone goes on in the floor (recording, 4:47)
        for z in span(ARM - 5, ARM + 5):
            if G.get((x, 110, z)) == PAVING:
                G[x, 110, z] = SMOOTH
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


# What follows is measured in SR2's cell (labels: its names), moved to the middle of our tube.
# The bed of the tank is three cells wide on either side of the walk; where a dune lies against the round rock it covers the fourth.
# mounds of sand: x, z, half their length along x, along z, how high, blocks
MOUNDS = [(31.9, 226.2, 2.6, 5.0, 0.95), (31.7, 234.8, 3.3, 4.2, 2.3), (32.4, 237.9, 2.6, 3.0, 0.9),                                    # moundSand01b (2), 01 (3), 01 (2)
          (45.0, 224.2, 2.6, 4.1, 1.15), (43.8, 224.6, 2.2, 2.9, 0.75), (44.3, 254.0, 2.9, 3.6, 2.0),                                    # 01b (1), 01b, 01 (1)
          (32.6, 220.6, 2.0, 1.9, 0.4), (32.4, 252.9, 2.2, 2.4, 0.5), (44.6, 217.2, 2.2, 1.9, 0.45), (44.5, 240.2, 2.2, 2.2, 0.5), (44.4, 249.6, 2.0, 2.0, 0.6)]     # the foot of each clump
# blocks fallen from the ruin: middle, size, turned about x, y and z, degrees
FALLEN = [((33.0, 112.43, 216.75), (2.6, 1.22, 1.9), (-169, -57, -179)), ((32.9, 113.5, 216.6), (1.63, 1.03, 1.03), (-173, 23, -158)),
          ((32.3, 113.35, 218.3), (2.1, 1.0, 1.4), (-150, -67, 166)), ((32.2, 112.45, 218.84), (2.2, 1.1, 1.6), (-18, 70, -7)),                 # ruinBlockPile03
          ((44.3, 112.4, 219.9), (1.84, 1.08, 1.15), (-20, 16, 82)), ((33.9, 112.0, 222.6), (1.4, 0.82, 0.87), (-40, 59, -25)),                # ruinBlock04
          ((44.1, 112.4, 234.7), (2.2, 1.4, 1.4), (106, -64, -38)), ((44.5, 113.5, 234.7), (1.96, 1.12, 1.3), (16, -63, -37)),
          ((44.9, 113.2, 236.0), (1.3, 0.52, 1.26), (16, -64, -38)), ((44.6, 111.95, 236.4), (1.81, 1.2, 1.3), (76, 60, 144)),               # ruinBlockPile04
          ((32.3, 112.75, 248.7), (3.0, 1.7, 1.8), (-72, 36, -68)), ((31.9, 113.3, 249.4), (1.9, 0.95, 1.5), (17, 35, -69)), ((33.2, 112.0, 249.0), (1.5, 0.7, 1.2), (143, 14, -169))]     # ruinPillar03
ROCKS = [('boulder', 32, 112, 235), ('boulder', 43, 112, 254)]                          # Rocks: boulders look out of the dunes' sides: north-western cell
# what grows there, in clumps with bare sand between them, the tall by the glass and the low behind: kind, x, z. yellow is bushReef03, pink treeReef05, 06 and 08,
# broad decoSeaweed04 and 05, tall decoSeaweed02 and 07; blue and anemone stand for popCluster02 and 03 until there are blocks for them
SEA = [('blue', 33, 220), ('anemone', 32, 220), ('anemone', 32, 221), ('pink', 32, 223), ('tall', 33, 225), ('broad', 32, 225),                         # west, by the hall's end first
       ('yellow', 32, 237), ('broad', 33, 239), ('tall', 33, 234), ('broad', 32, 240), ('anemone', 32, 239), 
       ('blue', 33, 253), ('anemone', 32, 252), ('anemone', 32, 254), ('broad', 33, 251), ('tall', 32, 251), ('broad', 33, 255),
       ('blue', 43, 217), ('pink', 44, 217), ('anemone', 44, 216), ('anemone', 43, 216), ('pink', 43, 222), ('anemone', 44, 222), ('anemone', 44, 221),       # east
       ('pink', 44, 225), ('tall', 43, 225), ('broad', 43, 226),
       ('broad', 43, 236), ('tall', 43, 238), ('blue', 43, 240), ('anemone', 44, 239), ('anemone', 44, 240),
       ('yellow', 43, 250), ('pink', 44, 248), ('broad', 43, 248), ('yellow', 44, 251), ('pink', 44, 253), ('tall', 43, 252)]
PLANTS = {'yellow': 'yellow_finger_coral', 'pink': 'pink_finger_coral', 'blue': 'blue_finger_coral', 'broad': 'broad_seaweed', 'tall': 'tall_bubble_seaweed',
          'anemone': 'anemone'}
CLEAR = lining.SECTIONS['bay']['r'] / 16 + 0.18                                          # how near to the tube's middle a thing may come: the glass and a little


def lay(cells, name):
    """parts made of turned pieces into their cells; what a cell of sand showed before is drawn with them"""
    for c, (els, high) in cells.items():
        G[c] = parts.part(name, els, high)
        log['parts: ' + name] += 1


def sand(dunes, columns, wet, keep=(), under=()):
    """the dunes over `columns` (x, z). In water they hang from the cells of the bed below them, so that a plant can stand in its own cell over them; on a floor
    they lie in the empty cells over it, low sand to be walked through. keep: cells to leave to others; under: what grows stands on these"""
    mine, taken = {}, set(keep)
    for x, z in columns:                                                                # whole blocks where the sand lies over the top of the cell
        for y in range(dunes.floor, dunes.floor + 4):
            if min(dunes(x + i, z + j) for i in (0.1, .5, .9) for j in (0.1, .5, .9)) > y + 0.97 and (x, y, z) not in taken:
                if G.get((x, y, z)) in ((WATER,) if wet else (None,)) or wet and x in (31, 45) and 'round_lining' in G.get((x, y, z), ''):
                    G[x, y, z] = SAND
    for c in under:
        if G.get(c) == WATER:
            mine[c] = [[], parts.FULL]
    for n, (at, angles) in enumerate(dunes.pieces(columns)):
        best = None
        for i in (-1, 0, 1):
            for j in (-1, 0, 1):
                for y in range(dunes.floor - wet, max(int(at[1]), dunes.floor) + 2):
                    c = (int(at[0]) + i, y, int(at[2]) + j)
                    s = G.get(c)
                    if c in taken or not (c in mine or wet and s in (SAND, WATER) or not wet and s is None and (c[0], c[2]) in columns and G.get(add(c, (0, -1, 0)))):
                        continue
                    far = np.abs(np.array(at) - c - 0.5)
                    if (far > (1.1, 1.36 if y <= at[1] else 1.1, 1.1)).any():
                        continue
                    cost = float((far ** 2).sum()) + (3 if s == WATER and c not in mine else 0) + (2 if y > at[1] else 0) + (0 if (i, j) == (0, 0) else 0.5)
                    if best is None or cost < best[0]:
                        best = cost, c
        if best is None:
            log['sand: pieces no cell could hold'] += 1
            continue
        c = best[1]
        if c not in mine:
            top = [parts.bed(c) if wet else parts.flat(np.array([16.0, 2, 16]), [0, 14, 0], parts.sand, n, ['up'])] if G.get(c) == SAND else []
            mine[c] = [top, parts.FULL if wet else 0]
        mine[c][0].append(parts.piece(at, angles, c, n, wet))
    if not wet:                                                                         # what is knee-high can be stood on
        for c in mine:
            h = (np.mean([dunes(c[0] + i, c[2] + j) for i in (.25, .75) for j in (.25, .75)]) - c[1]) * 16
            mine[c][1] = int(min(parts.FULL, h // 2 * 2)) if h >= 6 else 0
    for name, low in (('sand', True), ('sand_wet', False)) if wet else (('sand', None),):       # the bed under the tank is dry, what stands in the water holds it
        lay({c: v for c, v in mine.items() if low is None or (c[1] < dunes.floor) == low}, name)


def tank():
    """SR2's sea bed: dunes with rocks in them, what fell from the ruin, and corals and weeds in clumps"""
    roots = {(x, z) for _, x, z in SEA}
    glass = lambda x, z: AXIS[1] + 0.5 - np.sqrt(max(0, (CLEAR + 0.1) ** 2 - (x - AXIS[0] - 0.5) ** 2)) if abs(x - AXIS[0] - 0.5) < CLEAR + 0.1 else 200           # a dune leans on the glass
    dunes = parts.Dunes(112, MOUNDS, sorted(roots), glass)
    dunes.pull += [(x + (1.7 if x < AXIS[0] else 0.3), z + 1.0, -0.75) for _, x, _, z in ROCKS]            # the sand is lower before a rock
    level = lambda x, z: 112 + max(0, int(np.floor(dunes(x + 0.5, z + 0.5) - 112 + 0.05)))
    keep = {(x, level(x, z) + h, z) for x, z in roots for h in (0, 1)}
    for kind, x, y, z in ROCKS:
        for i in range(8):
            c = (x + i % 2, y + i // 4, z + i // 2 % 2)
            assert (c[0], c[2]) not in roots and G.get(c) == WATER, (kind, c, G.get(c))
            G[c] = parts.sunk(kind, i)
    free = lambda c: G.get(c) == WATER and c not in keep and (c[0], c[2]) not in roots
    for at, size, angles in FALLEN:                                                     # none may touch the glass
        R = parts.turn(angles)
        for s in range(8):
            v = np.array(at) + R @ (np.array(size) / 2 * [1 if s >> k & 1 else -1 for k in range(3)])
            assert np.hypot(v[0] - AXIS[0] - 0.5, v[1] - AXIS[1] - 0.5) > CLEAR, ('a slab in the glass', at, v.round(2))
    lay({c: (els, parts.FULL) for c, els in parts.slabs(FALLEN, free, True).items()}, 'slab_wet')
    beds = [(x, z) for lo, hi in BAYS for z in span(lo, hi) for x in (*span(31, 34), *span(42, 45))]
    sand(dunes, beds, True, keep, [(x, y, z) for x, z in roots for y in range(112, level(x, z))])
    for kind, x, z in SEA:
        c = (x, level(x, z), z)
        under = G.get(add(c, (0, -1, 0)), '')
        assert G.get(c) == WATER and (under == SAND or 'round_lining' in under), (kind, c, G.get(c), under)
        put(c, f'{L}{PLANTS[kind]}[waterlogged=true]', WATER)
        log['in the tank: ' + kind] += 1
    for c in [c for c, v in G.items() if v == SAND and any(lo <= c[2] <= hi for lo, hi in BAYS)]:              # and the bare bed between the dunes, which sinks into the water as they do
        seen = [f for f, (k, d) in parts.SIDES.items() if G.get(add(c, (d * (k == 0), 0, d * (k == 2)))) == WATER or 'waterlogged=true' in G.get(add(c, (d * (k == 0), 0, d * (k == 2))), '')]
        G[c] = parts.part('sand' if c[1] < 112 else 'sand_wet', [parts.bed(c, ['up', *seen])], parts.FULL)
        log['bed'] += 1
    for a, b in BAYS:                                                                   # its sound and its light, unseen
        put((38, 120, (a + b) // 2), L + 'sound[sound=labyrinth_aquarium,waterlogged=true]', WATER)
        for z in range(a + 1, b, 4):
            for x in (32, 44):
                put((x, 116, z), 'minecraft:light[level=14,waterlogged=true]', WATER)
    # the water stands still: nothing open at its sides or under it, and nothing but rock over it
    for p, v in G.items():
        if v == WATER or 'waterlogged=true' in v:
            for d in SIX:
                q = G.get(add(p, d))
                assert q is not None or d[1] > 0 and p[1] == 112 and not 209 <= p[2] <= 261, ('water runs out', p, d)


def ruins():
    """two blocks that came out of the arm's walls (ruinBlock02)"""
    wall = lambda c: G.get(c) == SMOOTH and (c[2] == 279 and c[0] in (25, 26) or c == (34, 117, 287))
    lay({c: (els, parts.FULL) for c, els in parts.slabs([((26.0, 113.0, 279.6), (3.2, 1.41, 2.3), (87, 1, 0)), ((34.33, 117.5, 287.38), (2.7, 1.22, 2.12), (-88, 1, 91))], wall).items()}, 'slab')


def feet():
    """SR2's low stones along the walls, the hall's dark bar, and what the pillars stand on and carry"""
    solid = {SMOOTH, PAVING, STEEL, ROCK, CORNICE}
    shut = lambda p: G.get(p) in solid or 'round_corner' in G.get(p, '') or 'brass_ring' in G.get(p, '')
    for z0 in (279, 286):
        for i, j in ((0, 0), (0, 1), (1, 0), (1, 1)):
            for y, head in ((111, False), (117, True)):
                assert G[20 + i, y, z0 + j].startswith((SMOOTH, L + 'sky_round_corner')), (20 + i, y, z0 + j)
                G[20 + i, y, z0 + j] = parts.column((i, j), head)
    for x, z, y0, y1 in [(x, 206, 111, 119) for x in (33, 43)] + [(x, z, 112, 117) for x in (33, 43) for z in (267, 275)]:
        for y, head in ((y0, False), (y1, True)):
            free = [f for f, (k, d) in parts.SIDES.items() if not shut((x + d * (k == 0), y, z + d * (k == 2)))]
            G[x, y, z] = parts.pilaster(free, head, x + z, head and (x, y + 1, z) not in G)
    rows = [('z', 279, 'south', (24, 25), 111, 5, 15, 0), ('z', 279, 'south', span(26, 28), 111, 7, 12, 0), ('z', 279, 'south', (29, 30), 111, 5, 15.5, 0), ('z', 279, 'south', (31, 32), 112, 7, 12, 0), ('z', 279, 'south', (33, 34), 112, 5, 14, 0),
            ('z', 279, 'south', (42,), 112, 5, 14, 0), ('z', 287, 'north', span(24, 26), 111, 6, 14, 0), ('z', 287, 'north', (27, 28), 111, 4, 15.5, 0), ('z', 287, 'north', (29, 30), 111, 6, 13, 0), ('z', 287, 'north', span(31, 33), 112, 5, 13, 0),
            ('z', 287, 'north', (34,), 112, 7, 11, 0), ('z', 287, 'north', (42,), 112, 5, 14, 0),
            ('x', 32, 'east', span(264, 278), 112, 5, 15, 1), ('x', 44, 'west', span(264, 278), 112, 5, 15, 1), ('z', 279, 'north', (33, 34, 42, 43), 112, 5, 15.5, 1), ('z', 263, 'south', (33, 34, 42, 43), 112, 5, 15.5, 1)]
    for x in span(16, 19):                                                              # in the room they lie before the wall, which is one cell thick
        for z in (277, 289):
            if G.get((x, 111, z)) is None:
                G[x, 111, z] = SMOOTH + '_slab[type=bottom,waterlogged=false]'
    stones = {}
    for axis, at, facing, along, y, out, high, dark in rows:
        k, d = parts.SIDES[facing]
        cells = [(t, y, at) if axis == 'z' else (at, y, t) for t in along]
        cells = [c for c in cells if G.get(c) == SMOOTH and not shut(add(c, (d * (k == 0), 0, d * (k == 2))))]
        for c in cells:
            by = [(f, add(c, (e * (m == 0), 0, e * (m == 2)))) for f, (m, e) in parts.SIDES.items() if m != k]
            stones.setdefault(c, []).append((facing, out, high, [f for f, q in by if q not in cells], bool(dark)))
    for c, them in stones.items():                                                      # a wall one cell thick may have a row on either side
        seen = [f for f, (m, e) in parts.SIDES.items() if not shut(add(c, (e * (m == 0), 0, e * (m == 2)))) and add(c, (e * (m == 0), 0, e * (m == 2))) not in stones]
        G[c] = parts.kerb(seen, them, sum(c) % 5)
        log['kerb'] += 1


def drifts():
    """SR2's drifts, sand that thins out over the floor: in the hall's corner by the tube, in the arm by the pillar and before the way that is buried. The one on the ledge lies where ww_tower's tunnel comes in"""
    for p in ((33, 112, 267), (36, 112, 269), (25, 111, 281), (24, 111, 282), (38, 112, 286)):
        if G.get(p) is None:
            G[p] = L + 'violet_pebbles'
    for i in range(4):                                                                  # Rocks: they look out of the heap
        c = (34 + i % 2, 112, 265 + i // 2)
        put(c, f'{L}violet_boulder_group[facing=north,part={i}]')
    for floor, xs, zs, mounds in ((112, span(33, 38), span(264, 271), [(33.2, 265.4, 2.6, 2.7, 1.2), (35.0, 267.0, 3.7, 3.6, 0.2)]),                                              # moundSand01
                                  (111, span(22, 25), span(280, 284), [(25.6, 280.0, 2.4, 1.6, 0.75), (24.6, 281.6, 2.7, 2.3, 0.18)]),                                           # moundSand03b
                                  (112, span(35, 41), span(286, 292), [(35.9, 289.4, 2.4, 3.3, 0.8), (40.4, 291.6, 3.3, 2.6, 0.9), (38.4, 289.2, 3.8, 3.7, 0.2)])):                  # moundSand02, 02b
        sand(parts.Dunes(floor, mounds), [(x, z) for x in xs for z in zs], False)


def build():
    rooms()
    shell()
    floors()
    trims()
    pillars()
    fittings()
    alcove()
    tank()
    ring(9, (*AXIS, 206), 'north')
    ring(9, (*AXIS, 264), 'south')
    ruins()
    feet()
    drifts()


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
