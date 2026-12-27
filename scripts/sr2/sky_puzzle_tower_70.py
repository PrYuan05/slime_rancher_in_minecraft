"""The Impossible Sky's puzzle tower (SR2 zoneLabyrinthHub_C/cellHub_TerrariumPuzzleTower with cellPuzzleTower_Interior) at 70%: a round tower
on a great drum. Outside, stairs climb round a hole to the terrace; through a round stone gate one comes into the hall, whose winding stairs go up round
a thick column to the floor where the column's top holds the light source. Once its beam is led into the receiver in the south wall, the column sinks
into the hall, the bronze door in the north opens and the beam goes out through it, to the four pillars before the terrarium (terr_pillars).

What moves or shines is not in the nbt but in the mechs. The column stands in the nbt as it is at first; dream_lifts_70.py cuts its two states out.

Run from the root of the repo: python -X utf8 -I scripts/sr2/sky_puzzle_tower_70.py
"""
import json
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage

import check_building
import dream_kit as kit
import pipe_lines
from dream_kit import G, KEEP, NEAR, LOG_ as log, L, SMOOTH, COURSING, PAVING, COPPER, ROCK, MOSS, TEAL, BLUE, FULL, FLAT, add, box, span, disc, far, bearing, lay, parts, rounded

NAME = 'sky_puzzle_tower'
ROUND, ROUND_COPPER = L + 'sky_round_corner', COPPER + '_round_corner'
SLAB = SMOOTH + '_slab[type=bottom]'
SEAM, DARK = 'mcslime:ss_ruin_stone', 'mcslime:ss_cave_rock'      # between the great stones, and at the bottom of the cracks
FULL.update((SEAM, DARK))
FOOT, HALL, TOP, CORNICE, DOME = 67, 115, 127, 154, 156           # the lowest row; feet in the hall and on the upper floor; the copper edge under the dome
B, RB = (116.5, -7.5), 22.3                                       # labyBuildingCylinder_Base_200
U, RU, RI = (112.5, -10.5), 18.5, 15.2                            # the tower's wall, outside and inside
E, RC, RS = (113.5, -8.5), 2.6, 7.9                               # the column with the light source, and the winding stairs round it
HOLE = (178, 365)                                                 # bearings from E between which the upper floor is open over the stairs
GATE, DOOR = 118, (117, 117, -28)                               # the middle of the round stone gate; the bronze door's middle cell, in front
SOURCE, ORB, SINK = (113, TOP, -9), (110, TOP, 3), 11
PROJECTORS = [(113, TOP, -19), (121, TOP, -19), (121, TOP, -8)]   # one way to solve it
TARGET = (131, 116, -78)                                          # where the greenhouse's first projector goes, on the first pillar
NW, NE, SE, SW = (114, 21), (120, 21), (120, 26), (114, 26)       # the corners of the hole the outer stairs wind round


def beside():
    room = lambda x, y, z: 80 <= x <= 160 and 50 <= y <= 180 and -55 <= z <= 50
    for name in ('sky_lava_exit', 'sky_right_pathway', 'switchroom'):
        kit.beside(name, room)
    G.update(NEAR)


def put(cells, ys, state):
    """like lay(), but what stands there already stays"""
    for y in ys:
        for x, z in cells:
            G.setdefault((x, y, z), state)


# --- 1 the round bodies ---

def drum():
    """the lower one, with its cornice and two bands; under the tower's north-west side, where that reaches further out, it follows it"""
    for y in span(FOOT, HALL - 1):
        cells = disc(B, RB + (1 if 93 <= y <= 97 else .7 if y in (98, 109) or y >= HALL - 2 else 0))
        if y >= HALL - 4:
            cells = set(cells) | set(disc(U, 19 - .5 * (HALL - 1 - y)))
        if y in (98, 109):
            rounded(cells, y, COPPER, ROUND_COPPER)
        elif y in (FOOT, FOOT + 1) or 93 <= y <= 97 or y >= HALL - 2:
            rounded(cells, y, SMOOTH, ROUND)
        else:
            lay(cells, (y,), COURSING)


def band(y, r, state, corner):
    """a row of the tower's wall that stands out: rounded outside, stone inside"""
    keep = {c: G.get((c[0], y, c[1])) for c in disc(U, r) if far(*c, U) <= RI}
    rounded(disc(U, r), y, state, corner)
    for (x, z), v in keep.items():
        G.pop((x, y, z)) if v is None else G.__setitem__((x, y, z), v)
    lay([c for c in disc(U, RU - 1.1) if far(*c, U) > RI], (y,), SMOOTH)


def wall():
    for y in span(HALL, DOME - 1):
        if y in (128, 145) or y >= CORNICE:
            band(y, RU + (1.1 if y >= CORNICE else .7), COPPER, ROUND_COPPER)
        elif y == CORNICE - 1:
            band(y, RU + .7, SMOOTH, ROUND)
        else:
            for c in disc(U, RU):
                if far(*c, U) > RI:
                    G[c[0], y, c[1]] = COURSING if far(*c, U) > RU - 1.1 else SMOOTH


def dome():
    """a stone dome under six copper ribs, two blocks thick, with a small round head"""
    high, r0 = 12.5, 19
    size = lambda h: r0 * np.sqrt(max(0, 1 - (h / high) ** 2))
    for y in span(DOME, DOME + 9):
        r, up = size(y - DOME), size(y - DOME + 1)
        for x, z in disc(U, r):
            d = far(x, z, U)
            if d > up - 2.2:
                off = min(abs((bearing(x, z, U) - a + 180) % 360 - 180) for a in range(30, 390, 60))
                G[x, y, z] = COPPER if d > up - 1.2 and d * np.radians(off) < .95 else SMOOTH
    for y, r, copper in ((DOME + 9, 4.3, True), (DOME + 10, 3.4, False), (DOME + 11, 3.4, True), (DOME + 12, 2.6, False)):
        rounded(disc(U, r), y, COPPER if copper else SMOOTH, ROUND_COPPER if copper else ROUND)


def great_wall():
    """the wall of great round stones round the north and the east, in four storeys, each further out than the one below it"""
    quarter = lambda c, r, x0, z1: [p for p in disc(c, r) if p[0] >= x0 and p[1] <= z1 and far(*p, U) > RI + 1]
    first, second = quarter((124, -9.5), 23, 127, -9), quarter((122, -7.5), 26, 127, -7)
    third, fourth = quarter((116.5, -7.5), 34, 117, -7), quarter((113.5, -4.5), 38.5, 114, -4)
    put([(x, z) for x, z in box2(119, 141, -36, -23) if abs(x + .5 - 130) + abs(z + .5 + 29) <= 6.6], span(HALL, 132), COURSING)     # labyBlock_CubeTall01, turned by 45 degrees
    put(box2(121, 128, -32, -25), span(125, 132), COURSING)
    put(box2(130, 137, -12, -7), span(HALL, 132), COURSING)
    put(box2(129, 134, -12, -7), span(133, 146), COURSING)
    for cells, y0, y1 in ((first, HALL, 122), (second, 123, 132), (third, 133, 146), (fourth, 147, 169)):
        stands = {(x, z) for x, z in cells if (x, y0 - 1, z) in G}
        put(cells, span(y0, y1), ROCK)
        brace(cells, stands, y0, 9 if y0 == HALL else 7, ROCK)
    great_stones()


CRACKS = ((286, 137, 169), (322, 117, 160), (349, 124, 166))      # bearing from the tower's middle, from what height to what height


def great_stones():
    """the wall is of round stones, large and small, with seams between them and a few cracks; they are only cut into it, so its outline and what stands
    beside it stay as they were"""
    P = np.array([p for p, v in G.items() if v == ROCK])
    lo = P.min(0) - 4
    solid = np.zeros(np.ptp(P, 0) + 9, bool)
    for p in G:
        i = tuple(np.array(p) - lo)
        if all(0 <= a < n for a, n in zip(i, solid.shape)):
            solid[i] = True
    x, z = np.ogrid[:solid.shape[0], :solid.shape[2]]
    solid |= (np.hypot(x + lo[0] + .5 - U[0], z + lo[2] + .5 - U[1]) <= RI + 2.5)[:, None, :]      # the hall is no outside
    deep = np.stack([ndimage.distance_transform_edt(solid[:, h]) for h in range(solid.shape[1])], 1)[tuple((P - lo).T)]
    near = deep < 7
    near &= (P[:, 1] >= HALL) & ((P[:, 1] > HALL + 6) | (P[:, 2] < -13))               # beside the terrace it stays whole, so that no one falls into a seam
    skin, deep = P[near], deep[near]
    chance = np.random.default_rng(3)
    bearing_of = lambda q: np.degrees(np.arctan2(q[:, 2] - U[1], q[:, 0] - U[0])) % 360
    beside_crack = np.min([np.abs(bearing_of(skin) - at) for at, _, _ in CRACKS], 0) < 9
    seeds, size = [], []
    for want in (14, 10, 6.5):                                   # the large ones first; small ones only along the cracks, as in SR2
        some = skin[beside_crack] if want < 10 else skin
        for q in some[chance.permutation(len(some))[:1500]] + .5:
            if all(np.linalg.norm((q - s) * (1, 1.15, 1)) > (want + w) / 2 for s, w in zip(seeds, size)):
                seeds.append(q)
                size.append(want)
    seeds, size = np.array(seeds), np.array(size)
    way = bearing_of(seeds)
    side = [(way > at, (seeds[:, 1] > y0) & (seeds[:, 1] < y1)) for at, y0, y1 in CRACKS]
    back = np.where(chance.random(len(seeds)) < .45, 1, 0)       # some stones lie a block further in
    q = skin + .5
    away = np.linalg.norm((q[:, None] - seeds) * (1, 1.15, 1), axis=2) ** 2 - (size / 2) ** 2       # a large stone reaches further than a small one
    one, two = np.argsort(away, 1)[:, :2].T
    n = np.arange(len(q))
    edge = (away[n, two] - away[n, one]) / (2 * np.linalg.norm((seeds[one] - seeds[two]) * (1, 1.15, 1), axis=1))
    crack = np.zeros(len(q), bool)
    for left, high in side:
        crack |= (left[one] != left[two]) & high[one] & high[two] & (np.abs(way[one] - way[two]) < 90)
    cut = np.where(crack & (edge < 1.5), 4, back[one] + (edge < .75))
    for p, d, c, e, k in zip(map(tuple, skin.tolist()), deep, cut, edge, crack):
        if d <= c and p not in NEAR:
            del G[p]
        elif d <= c + 1.6 and k and e < 1.5:
            G[p] = DARK
        elif d <= c + 1.6 and e < .75:
            G[p] = SEAM
    for _ in range(6):                                           # no single block sticks out of a stone, and no hole one block wide goes into it
        for p in kit.bumps((ROCK, SEAM, DARK)):
            if p not in NEAR:
                del G[p]
        gaps = {q for p in map(tuple, skin.tolist()) for q in [p] if q not in G and sum(G.get(add(q, d)) in FULL for d in kit.SIX) >= 5}
        G.update({p: ROCK for p in gaps})
    log['great stones'] = len(set(one.tolist()))


def box2(x0, x1, z0, z1):
    return [(x, z) for x in span(x0, x1) for z in span(z0, z1)]


def brace(cells, stands, y0, deep, state=SMOOTH):
    """what hangs over gets a slope of stone under it, back to what it stands on"""
    lo = np.array(cells).min(0) - 1
    on = np.ones(np.ptp(np.array(cells), 0) + 3, bool)
    for x, z in stands:
        on[x - lo[0], z - lo[1]] = False
    away = ndimage.distance_transform_edt(on)
    most = max(away[x - lo[0], z - lo[1]] for x, z in cells)
    for k in span(1, deep):
        reach = most * (1 - (k / (deep + 1)) ** .8)
        put([(x, z) for x, z in cells if 0 < away[x - lo[0], z - lo[1]] <= reach], (y0 - k,), state)


# --- 2 inside ---

def floors():
    lay([c for c in disc(U, RI)], (HALL - 1,), MOSS)
    lay([c for c in disc(B, RB - 1) if far(*c, U) > RU], (HALL - 1,), MOSS)
    open_ = lambda x, z: far(x, z, E) <= RC or far(x, z, E) <= RS and (bearing(x, z, E) - HOLE[0]) % 360 <= HOLE[1] - HOLE[0]
    cells = [c for c in disc(U, RI) if not open_(*c)]
    lay(cells, (TOP - 2,), SMOOTH)
    lay(cells, (TOP - 1,), MOSS)
    lay([c for c in cells if RS < far(*c, E) <= RS + 1 and (bearing(*c, E) - 186) % 360 <= 172], (TOP - 1, TOP), SMOOTH)               # a low wall round the opening
    lay([c for c in cells if far(*c, E) <= 5.2 and G[c[0], TOP - 1, c[1]] == MOSS], (TOP - 1,), PAVING)
    for p in parts('decoRuinBlockPath0[1-4]'):                    # flagstones
        x, y, z = p['mid']
        row = HALL - 1 if y < 116 else TOP - 1 if y > 126 else None
        for c in disc((x, z), max(1.6, p['wide'] * .75)) if row else ():
            if G.get((c[0], row, c[1])) == MOSS:
                G[c[0], row, c[1]] = PAVING
    lay([c for c in disc((GATE, 6), 5.5) if G.get((c[0], HALL - 1, c[1])) == MOSS], (HALL - 1,), PAVING)
    lay([c for c in disc((117.5, -23), 3.6) if G.get((c[0], HALL - 1, c[1])) == MOSS], (HALL - 1,), PAVING)
    lay([c for c in disc((110, -15.5), 3.6) if G.get((c[0], HALL - 1, c[1])) == MOSS], (HALL - 1,), PAVING)


def column(feet, into):
    """laby_stackPlatformColumn01: the round column with a planter on top, on which the light source stands. It sinks; what gets below the hall's floor is gone"""
    held = dict(G)
    G.clear()
    for y in span(HALL, feet - 1):
        rounded(disc(E, RC + .1), y, *((COPPER, ROUND_COPPER) if y == feet - 1 else (SMOOTH, ROUND)))
    y = feet - 1
    for c in disc(E, RC + .1):
        d = far(*c, E)
        if d < 1.6:
            G[c[0], y, c[1]] = SMOOTH if d < .5 else MOSS
    into.update(G)
    G.clear()
    G.update(held)
    return into


def winding_stairs():
    for turns, feet, beyond in (((240, 150), HALL, 7), ((70, -20), HALL + 4, 8), ((-110, -190), HALL + 8, .4)):
        kit.winding(E, RC + .1, RS, turns, feet, 4, beyond=beyond)
    for x, z in disc(E, RS):                                     # where the stairs are low they stand on the floor
        low = next((y for y in span(HALL, HALL + 3) if G.get((x, y, z)) == SMOOTH), None)
        if low and low - HALL <= 2 and far(x, z, E) > RC + .1:
            lay([(x, z)], range(HALL, low), SMOOTH)


def ceiling():
    """the steps of stone under the tower's roof, and the great wheel over them, held by four beams; copper rings lie under its rims"""
    for y, r in ((139, 13.4), (140, 12), (141, 10.6)):
        lay([c for c in disc(U, RI) if far(*c, U) > r], (y,), SMOOTH)
    for x, z in disc(U, RI):
        if min(abs(x + .5 - U[0]), abs(z + .5 - U[1])) < 1 and far(x, z, U) > 2.6:
            lay([(x, z)], span(146, 147) if far(x, z, U) > 6.9 else span(149, 151), SMOOTH)
    for y, r0, r1, d in ((145, 6.6, 10.6, 17), (146, 6.6, 10.6, 0), (148, 2.4, 7.6, 11), (149, 2.4, 7.6, 0), (151, 0, 3.6, 3)):
        lay([c for c in disc(U, r1) if far(*c, U) > r0], (y,), SMOOTH)
        if d:
            kit.ring(d, (112, y - 1, -11), 'down')
    log['wheels in the ceiling'] += 1


# --- 3 ways in and out ---

def gate():
    """ruinDoorFrame03: the round stone gate, square to the grid here (25 degrees in SR2). It is the main bridge's, the same mesh, once outside and once inside;
    cut stones lie on its head and at its feet"""
    _, P, kind, palette, _ = check_building.load(f'{kit.BLD}/main_bridge.nbt')
    P = P + json.load(open(f'{kit.BLD}/main_bridge_mechs.json', encoding='utf-8'))['origin_mod_y100']
    ring = {(x + 55, y + HALL - 111, z - 62): palette[k] for (x, y, z), k in zip(P.tolist(), kind.tolist()) if z in (62, 63) and 58 <= x <= 67 and 111 <= y <= 118}
    clear = [(x, y) for x in span(114, 121) for y in span(HALL, HALL + 6) if np.hypot(x + .5 - GATE, max(0, y - 118)) <= 3.1]
    for z in span(1, 8):
        for x, y in clear:
            G.pop((x, y, z), None)
    kit.arch(GATE, (5, 6), 118, 3.1, 4.6, SMOOTH, 'x', HALL)
    for z0 in (3, 7):
        for (x, y, z), v in ring.items():
            G[x, y, z + z0] = v
    for x0, x1 in ((111, 113), (122, 124)):
        put(box2(x0, x1, 4, 8), span(HALL, HALL + 3), SMOOTH)
    put(box2(117, 119, 5, 8), span(HALL + 8, HALL + 9), SMOOTH)
    # solid stone behind the ring's rim: a ring cell is half empty, and the game draws what lies deeper in such a hole black. Only cells
    # with part=0 make way: the others draw the ring's pieces, for their neighbours too
    unseen = lambda p: 'bridge_arch' in G.get(p, '') and G[p].endswith('part=0]')
    rim = lambda x, y: np.hypot(max(0, abs(x + .5 - GATE) - .5), max(0, abs(y + .5 - 118) - .5)) > 3.15
    for x, y in ((x, y) for x in span(111, 124) for y in span(HALL, HALL + 7)):
        if (x, y) not in clear and rim(x, y):
            for z in span(4, 7):
                if unseen((x, y, z)) or (x, y, z) not in G and (z > 4 or x > 121):
                    G[x, y, z] = COURSING
    for x, y in ((113, 118), (122, 118), (117, 122), (118, 122), (119, 122)):      # beside its feet and under the stones on its head
        for z in (3, 8):
            assert unseen((x, y, z))
            G[x, y, z] = SMOOTH
    for x in (112, 123):
        G[x, HALL + 2, 9] = L + 'capsule_lamp[facing=south]'
    KEEP.update((x, y, z) for x, y in clear for z in span(0, 11))
    log['round gates'] += 1


def north_door():
    """labyDoorSolid_bronze: a hole of 5 x 5 x 2 for the mod's bronze door, inside a stone frame round it, two pillars and the lamps before it"""
    x0, _, z0 = DOOR
    lay(box2(x0 - 5, x0 + 5, z0 - 1, z0 + 3), (HALL - 1,), SMOOTH)
    for y in span(HALL, HALL + 7):
        lay(box2(x0 - 5 + (y == HALL + 7), x0 + 5 - (y == HALL + 7), z0 + 2, z0 + 4), (y,), SMOOTH)
    for p in box((x0 - 2, x0 + 2), (HALL, HALL + 4), (z0 - 2, z0 + 1)) + box((x0 - 3, x0 + 3), (HALL, HALL + 5), (z0 + 2, z0 + 6)):
        G.pop(p, None)
        KEEP.add(p)
    for z in span(z0 + 2, z0 + 4):
        G[x0 - 3, HALL + 5, z], G[x0 + 3, HALL + 5, z] = (f'{L}sky_arch_corner[turn={t}]' for t in (0, 4))
    kit.post((110, -23), HALL, TOP - 3)
    kit.post((123, -22), HALL, TOP - 3)


def niche():
    """the receiver's place: a round-headed niche in the south wall in a round copper frame, before it a round floor in a copper ring"""
    x0, z0 = ORB[0], ORB[2]
    for c in disc((x0 + .5, z0 + .5), 5.8):
        if far(*c, U) <= RI:
            G[c[0], TOP - 1, c[1]] = PAVING
    lay(box2(x0 - 3, x0 + 3, z0, z0 + 3), span(TOP, TOP + 5), SMOOTH)
    lay(box2(x0 - 3, x0 + 3, z0 - 1, z0 + 2), (TOP - 1,), SMOOTH)
    for p in box((x0 - 1, x0 + 1), (TOP, TOP + 3), (z0, z0 + 1)):
        G.pop(p, None)
        KEEP.add(p)
    for z in (z0, z0 + 1):
        G[x0 - 1, TOP + 3, z], G[x0 + 1, TOP + 3, z] = (f'{L}sky_arch_corner[turn={t}]' for t in (0, 4))
    kit.ring(7, (x0, TOP + 2, z0 - 1), 'north')                   # a round frame that stands in the floor: the small rings have no straight pieces for SR2's legs
    kit.ring(11, (x0, TOP, z0), 'up')
    for x, turn in ((x0 - 4, 7), (x0 + 4, 9)):                    # labyLamp03
        for h in range(3):
            G[x, TOP + h, z0 - 1] = f'{L}niche_lamp[part={h},rotation={turn}]'
    KEEP.update(box((x0 - 4, x0 + 4), (TOP, TOP + 6), (z0 - 4, z0 - 1)))


# --- 4 the stairs outside ---

def steps(rows, feet):
    """labyStairsArched_01b: half a block to a row, the full width of the ways; rows: the cells of each, from the foot up"""
    for k, cells in enumerate(rows):
        top = 2 * feet + k + 1
        for x, z in cells:
            for y in range((top - 7) // 2, top // 2):
                G[x, y, z] = SMOOTH
            for y in range(top // 2, top // 2 + 4):
                if G.get((x, y, z)) and (x, y, z) not in NEAR:
                    del G[x, y, z]
                KEEP.add((x, y, z))
            if top % 2:
                G[x, top // 2, z] = SLAB
    log['flights of stairs'] += 1


def wheel(axis, mid, along, y0, faces):
    """labyBlock_Cylinder01 with labyTrim_ring01: the round stone that lies under a flight, 7 across, a copper ring on its ends. mid: x or z of its middle cell"""
    for a in span(-3, 3):
        for h in span(-3, 3):
            if np.hypot(a, h) <= 3.5:
                for b in along:
                    G.setdefault((mid + a, y0 + h, b) if axis == 'z' else (b, y0 + h, mid + a), SMOOTH)
    for at, way in faces:
        kit.ring(7, (mid, y0, at) if axis == 'z' else (at, y0, mid), way)
    log['stone wheels'] += 1


def landing(cells, feet):
    cells = [c for c in cells if (c[0], feet - 1, c[1]) not in G]
    inner = {(x, z) for x, z in cells if all((x + a, z + b) in cells or (x + a, feet - 1, z + b) in G for a, b in FLAT)}
    rounded(cells, feet - 1, SMOOTH, ROUND)
    rounded(cells, feet - 2, SMOOTH, ROUND)
    lay(inner, (feet - 3,), SMOOTH)


def outer_stairs():
    """five flights round a hole, from the ledge at 98 to the terrace at 115, each on a stone wheel and a pillar"""
    corner = lambda at, sx, sz, r=7.4: [(x, z) for x, z in disc(at, r) if (x + .5 - at[0]) * sx > 0 and (z + .5 - at[1]) * sz > 0]
    kit.column((123, 23), FOOT, 94)
    kit.column((117, 29), FOOT, 97)
    kit.column((110, 23), FOOT, 100)
    kit.column((116, 17), FOOT, 90)
    landing([c for c in disc((108.5, 16), 6.4) if c[0] <= 112], 98)
    landing(corner(NE, 1, -1), 102)
    landing(corner(SE, 1, 1), 105)
    landing(corner(SW, -1, 1), 108)
    landing(corner(NW, -1, -1), 111)
    landing([c for c in box2(121, 127, 8, 20) if c[1] < 15 or far(*c, NE) <= 7.6], HALL)
    steps([[(113 + k, z) for z in span(14, 20)] for k in range(8)], 98)
    steps([[(x, 21 + k) for x in span(120, 126)] for k in range(6)], 102)
    steps([[(119 - k, z) for z in span(26, 32)] for k in range(6)], 105)
    steps([[(x, 25 - k) for x in span(107, 113)] for k in range(6)], 108)
    steps([[(113 + k, z) for z in span(14, 20)] for k in range(8)], 111)
    wheel('z', 116, span(12, 21), 94, [(22, 'south')])
    wheel('x', 23, span(119, 127), 98, [(128, 'east'), (118, 'west')])
    wheel('z', 117, span(25, 33), 101, [(34, 'south'), (24, 'north')])
    wheel('x', 23, span(106, 114), 104, [(105, 'west'), (115, 'east')])
    wheel('z', 116, span(12, 21), 107, [(22, 'south')])


# --- 5 pipes ---

def bend(o, out, to):
    """the large pipe's own bend: from its first opening at o, whose pipe goes `out`, it goes off `to` 3 blocks further. In a wall the stone stays round it"""
    laid = pipe_lines.Laid()
    laid.piece('large_elbow', o, out, to)
    a, b = np.array(pipe_lines.WAY[out]), np.array(pipe_lines.WAY[to])
    turn = np.array(o) + 3 * b                                   # the middle of the quarter ring its middle line is
    for p in box(*((min(o[i], o[i] + 5 * (a + b)[i]) - 2, max(o[i], o[i] + 5 * (a + b)[i]) + 2) for i in range(3))):
        v = np.array(p) - turn
        u, w, side = v @ a, -(v @ b), v @ np.cross(a, b)
        r = np.hypot(np.hypot(u, w) - 3, side)
        if u < 0 or w < 0:
            continue
        if p in laid:
            if r <= 2.3 or G.get(p) not in FULL:
                G[p] = laid[p]
        elif r < 1.6:
            G.pop(p, None)
            KEEP.add(p)
    log['bends of the large pipe'] += 1


def pipes():
    """labyPipe01, 5 across here, with the mod's bends for it; a brass ring where a bend begins and where it ends. Their lower ends go into the drum"""
    kit.pipe('x', span(95, 99), (132, -5), (95, 99))              # west: up from the clouds, through the wall and down into the hall
    kit.pipe('x', span(95, 96), (71, -5), (95,))
    kit.pipe('y', span(75, 128), (91, -5), (75, 85, 95, 105, 116, 128))
    kit.pipe('y', span(HALL, 128), (103, -5), (HALL, 122, 128))
    bend((91, 129, -5), '+y', '+x')
    bend((91, 74, -5), '-y', '+x')
    bend((103, 129, -5), '+y', '-x')
    kit.pipe('y', span(75, 103), (96, 8), (75, 85, 94, 103))      # south-west, into the drum
    kit.pipe('x', span(100, 101), (107, 8), (100,))
    kit.pipe('x', span(100, 101), (71, 8), (100,))
    bend((96, 104, 8), '+y', '+x')
    bend((96, 74, 8), '-y', '+x')
    kit.pipe('x', span(128, 136), (116, -1), (128, 136))          # south-east: over the terrace into the wall, up inside to the ceiling
    kit.pipe('y', span(75, 112), (140, -1), (75, 85, 94, 103, 112))
    kit.pipe('y', span(120, 138), (124, -1), (120, TOP, 138))
    bend((140, 113, -1), '+y', '-x')
    bend((140, 74, -1), '-y', '-x')
    bend((127, 116, -1), '-x', '+y')
    kit.pipe('y', span(HALL - 1, 141), (135, -6), (HALL, 124, 133, 141))      # east: out of the terrace, into the wall over it
    kit.pipe('x', span(128, 131), (145, -6), (131,))
    bend((135, 142, -6), '+y', '-x')
    kit.pipe('y', span(TOP - 1, 138), (125, -18), (TOP, 138))     # north-east, inside
    lay([p for p in box2(128, 133, -7, -3) if (p[0], HALL, p[1]) not in G], span(HALL, HALL + 2), SMOOTH)      # no way out between the two pipes: a raised bed
    lay([p for p in box2(128, 133, -7, -3) if G.get((p[0], HALL + 2, p[1])) == SMOOTH and (p[0], HALL + 3, p[1]) not in G], (HALL + 2,), MOSS)


# --- 6 light ---

def line(a, b):
    """every cell a straight beam from the middle of cell a to the middle of cell b goes through, and those it nearly touches"""
    a, b = np.array(a) + .5, np.array(b) + .5
    n = int(np.linalg.norm(b - a) * 8)
    return {tuple(np.floor(a + (b - a) * t / n + d).astype(int).tolist()) for t in range(n + 1) for d in ((.2, 0, 0), (-.2, 0, 0), (0, .2, 0), (0, -.2, 0), (0, 0, .2), (0, 0, -.2))}


UP = lambda p: add(p, (0, 1, 0))                                  # the beam runs in the upper one of a device's two cells
LOWERED = add(SOURCE, (0, -SINK, 0))


def beams():
    """the cells the light goes through: the puzzle's, on the upper floor, and the one out of the door once the column is down"""
    way = [SOURCE, *PROJECTORS, ORB]
    inside = {p for a, b in zip(way, way[1:]) for p in line(UP(a), UP(b))} | {q for p in way for q in (p, UP(p))}
    return inside, line(UP(LOWERED), UP(TARGET)) | {LOWERED}


# --- 7 what lies and grows there ---

def zone(p):
    """the feet of the floor a thing of SR2's stands on: hall and terrace, or the upper floor; None: neither"""
    x, y, z = p['mid']
    y -= p['size'][1] / 2
    return TOP if far(x - .5, z - .5, U) < RI and TOP - 2 < y < TOP + 2 else HALL if HALL - 2 < y < HALL + 2 and far(x - .5, z - .5, B) < RB else None


def rubble():
    for p in parts('ruinBlockPile0[2-4]'):
        feet = zone(p)
        w, d = (int(np.ceil(v / 2)) for v in (p['size'][0], p['size'][2]))
        x, z = int(p['mid'][0]), int(p['mid'][2])
        if not feet or any(q in KEEP or feet == HALL and far(q[0], q[2], E) < RS + 1.6 for q in box((x - w, x + w), (feet, feet + 1), (z - d, z + d))) or not all(
                G.get((a, feet - 1, b)) in FULL or far(a, b, U) > RI for a, b in box2(x - w, x + w, z - d, z + d)):
            log['no room for a heap'] += 1
            continue
        kit.heap(dict(p, feet=feet, size=[p['size'][0], min(3, p['size'][1]), p['size'][2]]))
    for (x, z), feet, size in (((126.5, 16), 102, (4, 2.5, 3)), ((105.5, 13.5), 98, (4, 2.5, 3)), ((125.5, 31), 105, (3, 2.3, 3)), ((108.5, 30.5), 108, (3, 2, 3))):
        kit.heap({'mid': (x, feet + 1, z), 'size': size, 'feet': feet})


def bed():
    """labyBlock_Cube04: the cut stones beside the pipe, with soil on them for the small tree"""
    put(box2(126, 129, 2, 5), (HALL, HALL + 1), SMOOTH)
    lay(box2(127, 128, 3, 4), (HALL + 1,), MOSS)
    put(box2(107, 109, 7, 9), (HALL,), SMOOTH)


def trees():
    trunks, crowns = parts('labyTree01[ab]'), sorted(parts('labyTree01b?_leaves'), key=lambda p: p['mid'][0])
    for p in crowns[:2]:                                          # west of the gate
        kit.grow(p, trunks, (TEAL, BLUE))
    move = lambda p, d: dict(p, **{k: [a + b for a, b in zip(p[k], d)] for k in ('mid', 'lo', 'hi')})
    for p, d in ((crowns[2], (-2.4, -4.2, 5)), (crowns[3], (-7, 1, 11.5))):       # east of it, where the pipes leave room
        kit.grow(move(p, d), [move(q, d) for q in trunks], (TEAL, BLUE))


def curtain(p):
    """decoFieldsVines01 and 02: thick leaves that hang down a wall, longest in the middle"""
    x, z, top, long, wide = p['mid'][0], p['mid'][2], int(p['hi'][1]) - 1, p['size'][1], p['wide'] / 2 + .3
    walls = [c for c in disc((x, z), 5) if (c[0], top, c[1]) not in G and any(G.get((c[0] + a, top, c[1] + b)) in FULL for a, b in FLAT)]
    if not walls:
        log['no wall for leaves'] += 1
        return
    x0, z0 = min(walls, key=lambda c: far(*c, (x, z)))
    for a, b in walls:
        off = np.hypot(a - x0, b - z0)
        if off < wide:
            for h in range(max(2, round(long * (1 - .5 * (off / wide) ** 2) + random.uniform(-1.3, .5)))):
                if (a, top - h, b) in G or (a, top - h, b) in KEEP:
                    break
                G[a, top - h, b] = TEAL
    log['curtains of leaves'] += 1


def hang():
    lamp = [f'{L}hanging_lamp[part={h},rotation=0]' for h in (1, 0)]
    for x, y, z in ((112, 119, -21), (120, 121, -20), (119, 132, -2), (106, 133, -1), (101, 136, -13)):
        kit.strand(x, y, z, 'lamp_chain', lamp)
    kit.strand(112, 148, -11, 'lamp_chain', lamp)
    for x, y, kind, turn in ((113, 122, 'ring', 1), (114, 121, 'plate', 0), (115, 122, 'loop', 2), (120, 122, 'loop', 1), (121, 121, 'keyhole', 3), (122, 122, 'plate', 2)):          # before the north door
        kit.strand(x, y, -23 if x < 122 else -20, 'copper_chain', [f'{L}copper_pendant_{kind}[rotation={turn}]'])


def plants():
    trees()
    for p in parts(r'fieldsBush0\d') + parts('fieldsBush01_LOD0'):
        if zone(p):
            kit.bush((int(np.floor(p['mid'][0])), zone(p), int(np.floor(p['mid'][2]))), p['wide'])
    for p in parts(r'rockFields0[4-7]') + parts(r'rockFieldsGrp0\d(_0)?'):
        if zone(p):
            kit.boulder('pebbles' if p['wide'] < 1.7 else 'boulder_group' if p['size'][1] < 1.6 else 'boulder', (int(np.floor(p['mid'][0])), zone(p), int(np.floor(p['mid'][2]))))
    for at, plant in (((106, TOP, 1), 'blue'), ((114, TOP, 2), 'blue')):
        kit.pot('round', at, plant)
    kit.staffs()
    for p in parts(r'decoFieldsVines0[12]C?(_0)?'):
        curtain(p)
    for p in parts(r'decoFieldsVines(Thin)?0[3-9]C?(_0)?'):
        kit.drape('ivy', int(np.floor(p['mid'][0])), int(round(p['hi'][1])) + 1, int(np.floor(p['mid'][2])), max(2, round(p['size'][1])), max(1.2, p['wide'] * .6))
    chance = random.Random(5)
    for x, y, z in sorted(p for p, v in G.items() if v == MOSS and p not in NEAR and add(p, (0, 1, 0)) not in G and add(p, (0, 1, 0)) not in KEEP):
        n, v = np.sin(x * .7 + 1.2 * np.sin(z * .4)) + np.sin(z * .63), chance.random()
        if v < (.3 if n > .3 else .06):
            G[x, y + 1, z] = L + 'rosette_flower'
            log['pale flowers'] += 1
        elif v < .55:
            G[x, y + 1, z] = 'mcslime:ember_teal_tuft'
            log['tufts'] += 1


def build():
    random.seed(70)
    kit.EVERY[0] = True
    kit.measured(NAME)
    drum()
    wall()
    dome()
    great_wall()
    floors()
    ceiling()
    outer_stairs()
    niche()
    winding_stairs()
    pipes()
    gate()
    north_door()
    G.update(column(TOP, {}))
    bed()
    inside, out = beams()
    KEEP.update(inside, out)
    KEEP.update(box((113, 113), (TOP, TOP + 2), (-12, -6)), ((x, TOP + h, z) for x, z in disc(E, RC + .1) for h in range(3)))
    KEEP.update((x, y, z) for x, z in disc((110, -15.5), 2.6) for y in span(HALL, HALL + 2))
    KEEP.update(box((111, 123), (HALL + 3, TOP - 3), (-25, -12)))   # no leaves before the north door
    rubble()
    G.update(NEAR)
    kit.trim((COURSING, SMOOTH, COPPER, ROCK, SEAM, DARK))
    G.update({(126, y, 1): COURSING for y in span(118, 121)})        # the edge of the wall over the bend; it rests on it
    kit.whole_corners()
    kit.hollow()
    G.update(column(TOP, {}))
    while pits := kit.check_pits.pits({p: v for p, v in G.items() if p not in NEAR}, True):          # holes one block wide between the pipes and the stones
        G.update({p: ROCK if any(G.get(add(p, d)) in (ROCK, SEAM, DARK) for d in kit.SIX) else SMOOTH for pit in pits for p in pit})
        log['small holes filled'] += len(pits)
    for p in NEAR:                                               # nothing grows on the neighbours
        G.pop(p, None)
    KEEP.update(NEAR)
    hang()
    plants()
    KEEP.difference_update(NEAR)
    G.update(NEAR)


def check():
    hung = {p: v for p, v in NEAR.items() if any(w in v for w in kit.THROUGH)}
    for p in hung:
        del G[p]
    kit.stands()
    G.update(hung)
    inside, out = beams()
    raised = column(TOP, {})
    for name, cells in (('the puzzle', inside), ('the way out', out)):
        shut = sorted(p for p in cells if p in G and p not in NEAR and 'brass_ring' not in G[p] and not (cells is out and p in raised))
        print('in the light of', name, len(shut), [(p, G[p]) for p in shut[:6]])
    print('the column is whole:', all(G.get(p) == v for p, v in raised.items()))
    print('pits', kit.check_pits.pits({p: v for p, v in G.items() if p not in NEAR})[:6])
    stand = {'the ledge': (107, 98, 17), 'the terrace': (124, HALL, 12), 'the hall': (117, HALL, 0), 'the upper floor': (110, TOP, 0), 'the north door': (117, HALL, -24)}
    seen, stuck = kit.reach(stand['the ledge'])
    for name, p in stand.items():
        log[f'one walks from the ledge to {name}' if p in seen else f'NO WAY FROM THE LEDGE TO {name.upper()}'] += 1
    print('no walk back from', len(stuck), sorted(stuck, key=lambda p: (p[1], p[0]))[::max(1, len(stuck) // 14)])
    p = min((q for q, v in NEAR.items() if v in FULL and add(q, (0, 1, 0)) not in G and add(q, (0, 2, 0)) not in G and q[1] > 84 and q[0] < 100), key=lambda q: np.hypot(q[0] - 107, q[2] - 17))
    log[f'the right pathway {add(p, (0, 1, 0))} to the ledge: {kit.fly(add(p, (0, 1, 0)), stand["the ledge"])} steps'] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:12] if p not in NEAR])
    odd = [p for p in kit.bumps(FULL) if p not in NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:30]])


def lists():
    way = [SOURCE, *PROJECTORS, ORB]
    names = {(0, -1): '北', (0, 1): '南', (1, 0): '東', (-1, 0): '西', (-1, 1): '西南'}
    seg = [{'from': list(UP(a)), 'to': list(UP(b)), 'direction': names[tuple(int(np.sign(b[i] - a[i])) for i in (0, 2))], 'steps': max(abs(b[0] - a[0]), abs(b[2] - a[2]))} for a, b in zip(way, way[1:])]
    a, b = np.array(UP(LOWERED)), np.array(UP(TARGET))
    d = b - a
    return {
        'sr2_cell': 'zoneLabyrinthHub_C/cellHub_TerrariumPuzzleTower＋cellPuzzleTower_Interior（機關在 cellPuzzleTowerObjects）',
        'build_note': 'scripts/sr2/sky_puzzle_tower_70.py。走法：從右側通道（腳高 88）用噴射背包飛到西南的落腳台（98）→ 五段石階繞一圈（102、105、108、111）→ 平台（115）→ 圓石門 → 大廳（115）→ 旋轉樓梯 → 頂樓（127）。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。圓石門在 SR2 偏 25 度、階梯偏 17 度，這裡都轉正。機關都不在 nbt 裡；發射台的圓柱在 nbt 裡是一開始（升起）的樣子。',
        'joints': {'右側通道': '不相連，要飛：水平約 27 格、往上 10 格。', '四根柱子（terr_pillars）': '從北邊的銅門（腳高 115）飛過去，第一根中心 (130, -81)，升起後腳高 116。', '熔岩側出口': '在塔的南邊，沒有相接。'},
        'mechs': [
            {'kind': 'light_source（光源，energyBeamEmitter）', 'sr2_node': 'cellPuzzleTowerObjects/energyBeam_emitter', 'sr2_centre_mod': [113.1, 127.6, -8.8], 'at': SOURCE, 'block': 'mcslime:light_source[facing=north]',
             'upper': '上半格 mcslime:prisma_upper 在 y+1，光從上半格射出。', 'after': list(LOWERED), 'needs': '跟著圓柱一起降：腳高 127 → 116。降到底之後，光改射向 (131, 116, -78) 那座投影器（見 long_beam）。'},
            {'kind': 'light_orb（受光球，energyBeamReceiver）', 'sr2_node': 'cellPuzzleTowerObjects/energyBeam_receiver', 'sr2_centre_mod': [110.5, 127.4, 3.3], 'at': ORB, 'block': 'mcslime:light_orb[activated=false]',
             'opens': ['圓柱下沉（sink）', '北邊的銅門（bronze_door）', '溫室的四根柱子升起（terr_pillars → terr_pillars_up，高 41 格）'], 'gate_id': 'gate:sky_puzzle_tower（建議的名字，還沒有註冊）',
             'solution': {'radiant_projectors': [list(p) for p in PROJECTORS], 'note': '第一座轉向東、第二座朝南、第三座朝西南。離線檢查過光走的格子是空的。', 'segments': seg}},
            {'kind': 'sink（發射台的圓柱降到大廳）', 'sr2_node': 'laby_stackPlatformColumn01', 'at': (113, HALL, -9), 'files': [f'sr2_bld/{NAME}_lift_raised', f'sr2_bld/{NAME}_lift_lowered'], 'drop': SINK,
             'sure': '錄影 play4 seg_006 1:36：解完後發射台在大廳，站在一階高的石台上。', 'numbers': 'scripts/sr2/dream_lifts.json 的 sky_puzzle_tower'},
            {'kind': 'bronze_door（銅拱門 labyDoorSolid_bronze）', 'sr2_node': 'Constructs/labyrinthDoor_solid_TerrariumPuzzleTowerDoor', 'sr2_centre_mod': [117.0, 117.9, -27.3], 'at': DOOR, 'facing': 'north',
             'block': 'mcslime:labyrinth_bronze_door[facing=north,gate=shut,part=0..49]，不在 nbt 裡，放進地圖時要另外放。',
             'cells': '門洞 5×5×2：x 115–119、y 115–119、z -28–-27，共 50 格；struct／mod 是正面正中央那一格（part 12）。門檻往前後各伸出 8 px，z -29 和 -26 的地面也空著。', 'rule': '受光球亮了才開，之後一直開著。'},
            {'kind': 'long_beam（降下來之後射出去的光）', 'at': UP(LOWERED), 'to': list(UP(TARGET)), 'vector': d.tolist(), 'length': round(float(np.linalg.norm(d)), 1), 'direction': [round(float(v), 3) for v in d / np.linalg.norm(d)],
             'sr2_direction': [.23, 0, -.97], 'through_door': '穿過銅門時在 x 117.7、y 117（門洞五排的中間那排），所以門要先開。',
             'needs': '長度超過現在的上限（RadiantBeamNetwork.MAX_SEGMENT_LENGTH = 48），方向也不是八方位：要讓光源指定一個目標格。塔裡和門口的格子離線檢查過是空的；門到柱子之間是空中。'}],
        'not_built': {'史萊姆生成點、資源點': 'SR2 的 nodeSlimeTrigger 和資源點沒有放。', '粗水管上的玻璃窗': '模組還沒有這麼粗的，先不開窗（待畫清單）。', '發藍光的藤蔓': '錄影裡藤蔓有藍色小光點，先用一般藤蔓（待畫清單）。',
                      '頂樓的四葉燈': 'SR2 labyLampWall03 在天花板正中央，先用吊燈。', '沙堆': '大廳兩處 moundSand，先用草地。'},
        'decor': {}}


def main():
    beside()
    build()
    check()
    print(dict(log))
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
