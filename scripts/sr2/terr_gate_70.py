"""Terrarium 3, the garden, the pillar islands and the Gates of Gold (SR2 zoneLabyrinth_Terrarium/cellTerrarium_GatesOfGold) at 70%: the
hanging garden with its three stone gates and its round pavilion, three pillars with a floor on top, the balcony with its stairs, the gate
with its rings and domes and the round foyer behind it.

Shapes and measures are fitted to SR2's meshes; the bronze that is not level comes from terr_gate_trims.json (copper_trim.py). The two towers
(Mountains/tower1) and the wall round it all (Mountains/skyboxWalls) are scenery, building 19. Everything about the gate mirrors at CZ.

Run from the root of the repo: python -I scripts/sr2/terr_gate_70.py
"""
import json
import os
import random
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage
import check_building
import copper_trim as trim
import dream_kit as kit
import terr_kit as terr
import terr_wall_70 as wall
from sr2_building import PILLAR_CELLS
import terr_trees as trees
from dream_kit import G, HERE, L, LOG_ as log, MOSS, PAVING, ROCK, SMOOTH, TEAL, add, disc, far, parts, rounded
from terr_kit import COPPER
from terr_wall_70 import CORNERS, GLASS, POPPY, UP, ring, round_level, skin

NAME = 'terr_gate'
CZ = -143.5
GARDEN, BALCONY, LOW = 110, 151, 146                                                       # feet
#     west of the garden the wall's edge, east of it the foot of the hills
FLOOR = [(195, -144.5), (194.6, -147), (196, -150), (199, -151.8), (206, -152.5), (214, -150), (220, -146), (225, -143), (232, -143), (236, -139),
         (237, -130), (237, -122), (232, -118), (230.5, -112), (229, -107), (225.5, -104.6), (221.5, -104.6), (218, -108), (213, -114), (212.4, -119),
         (207, -119.4), (202, -126), (200, -132), (196.6, -136)]
PAVILION = (220, -131)                                                                     # its middle cell, and those of the islands' geysers
GEYSERS = [(PAVILION[0], GARDEN, PAVILION[1]), (226, 131, -162), (239, 138, -109)]
#     cylinder's middle, its foot and top, the floor's middle, its radius, feet
ISLANDS = [((229.5, -162.5), 60, 102, 125, (228, -162), 9.2, 131), ((241, -108.5), 62, 109, 131, (240, -109.5), 10.7, 138), ((254.1, -143.4), 72, 116, 139, (250.6, -143.4), 7.8, LOW)]
GATES = [((195.4, -140.2), 180), ((204.5, -123.7), 135), ((217, -110.9), 135)]              # middle, the way out (degrees: 90 south, 180 west)
TRIMS = json.load(open(f'{HERE}/{NAME}_trims.json', encoding='utf-8'))
SLAB = SMOOTH + '_slab[type=bottom]'
CLEAR = set()


def inside(pts, x, z):
    p, q = x + .5, z + .5
    hit = False
    for (a, b), (c, d) in zip(pts, pts[1:] + pts[:1]):
        if (b > q) != (d > q) and p < (c - a) * (q - b) / (d - b) + a:
            hit = not hit
    return hit


def polygon(pts):
    xs, zs = zip(*pts)
    return {(x, z) for x in range(int(min(xs)) - 1, int(max(xs)) + 2) for z in range(int(min(zs)) - 1, int(max(zs)) + 2) if inside(pts, x, z)}


def grow(cells, n):
    for k in range(abs(n)):
        near = kit.FLAT if k % 2 else [(a, b) for a in (-1, 0, 1) for b in (-1, 0, 1)]
        cells = cells | {(x + a, z + b) for x, z in cells for a, b in near} if n > 0 else {(x, z) for x, z in cells if all((x + a, z + b) in cells for a, b in near)}
    return cells


def rim(cells):
    return cells - grow(cells, -1)


# --- the garden ---

def garden():
    cells = polygon(FLOOR)
    P = np.array(sorted(cells))
    lo = P.min(0) - 1
    V = np.zeros(np.ptp(P, 0) + 3, bool)
    V[tuple((P - lo).T)] = True
    D = ndimage.distance_transform_edt(V)
    for x, z in cells:
        for y in range(108 - min(9, int(1.3 * D[x - lo[0], z - lo[1]])), 109):
            G.setdefault((x, y, z), ROCK)
        hill = (x, 110, z) in G and (x > 231 or z < -146 or (x > 224 and z < -140))
        for y in range(GARDEN, 126) if not hill else ():
            G.pop((x, y, z), None)
        G[x, 109, z] = MOSS
    for x, y, z in [p for p in G if p[1] >= 110 and p[0] < 232 and p[2] > -146 and p[1] < 122 and p[0] < 219]:
        del G[x, y, z]                                                                     # the hills lie to the east and north only
    edge = {p for p in rim(cells) if (p[0] < 231 and p[1] > -121) or p[0] < 213 and p[1] > -121 or p[0] < 203}
    rounded_edge(cells, edge)
    for c, way in GATES:
        gate(c, way)
    # outsideBoundsRails: a low wall on the inner edge of building 2's terrace, open where the three walkways meet it
    near = lambda x, z: min(abs((x + .5 - c[0]) * np.sin(np.radians(w)) - (z + .5 - c[1]) * np.cos(np.radians(w))) for c, w in GATES if np.hypot(x - c[0], z - c[1]) < 16) if any(np.hypot(x - c[0], z - c[1]) < 16 for c, w in GATES) else 99
    for x, z in ring(wall.FLOOR, 63.2, 64.9, 116, 176):
        if near(x, z) > 3.2:
            G[x, 109, z] = G[x, 110, z] = SMOOTH
        else:
            G.setdefault((x, 109, z), SMOOTH)
            G.pop((x, 110, z), None)
    built = terrace()
    for p in [p for p in G if p[0] < 222 and 100 < p[1] < 120 and (p in built or far(p[0], p[2], wall.FLOOR) > 64.9)]:
        del G[p]
    pavilion()


def terrace():
    """the cells building 2 has laid (the feet of its glass hoods stand on that edge)"""
    f = f'{kit.BLD}/terr_wall'
    o = json.load(open(f + '_mechs.json', encoding='utf-8'))['origin_mod_y100']
    return {tuple(p) for p in (check_building.load(f + '.nbt')[1] + np.array(o)).tolist()}


def rounded_edge(cells, edge):
    """labyRailing01: a low wall on the garden's edge, its outer corners round"""
    for x, z in edge:
        out = [(a, b) for a in (1, -1) for b in (1, -1) if (x + a, z) not in cells and (x, z + b) not in cells]
        G[x, 109, z] = SMOOTH
        G[x, 110, z] = SMOOTH if len(out) != 1 else f"{CORNERS[SMOOTH]}[facing={ {(1, -1): 'north', (1, 1): 'east', (-1, 1): 'south', (-1, -1): 'west'}[out[0]]}]"


def gate(c, way):
    """ruinDoorFrame03: a round stone arch with a lamp in its head, and the walkway that breaks off behind it"""
    a = np.radians(way)
    o, t = np.array([np.cos(a), np.sin(a)]), np.array([-np.sin(a), np.cos(a)])
    thick = 1.0
    for x, z in disc(c, 15):
        d = np.array([x + .5 - c[0], z + .5 - c[1]])
        n, s = d @ o, abs(d @ t)
        if 0 < n < 10.4 and s < 4.3:                                                        # the walkway: flags along the sides, grass between them
            G[x, 109, z] = SMOOTH if s > 1.7 or n > 8.6 else MOSS
            G[x, 108, z] = SMOOTH
            if s < 2.6:
                G[x, 107, z] = SMOOTH
            if n > 1.2 and s > 3.2:
                G[x, 110, z] = SMOOTH
            elif (x, 110, z) in G and n < 3:
                del G[x, 110, z]
            CLEAR.update((x, y, z) for y in range(110, 114) if s < 2.4)
        if abs(n) < 2.4 and s < 2.9:
            for y in range(110, 117):
                G.pop((x, y, z), None)
            G[x, 109, z] = SMOOTH
            CLEAR.update((x, y, z) for y in range(110, 114) if s < 2.2)
        if abs(n) < thick:
            for y in range(110, 119):
                h = y + .5 - 113.6
                r = s if h < 0 else np.hypot(s, h)
                if 2.9 < r < 4.6:
                    G[x, y, z] = SMOOTH
        if abs(n) < thick + .8 and 2.8 < s < 4.9:                                            # its square feet
            for y in (110, 111):
                G[x, y, z] = SMOOTH
            G[x, 109, z] = SMOOTH
    for side in (1, -1):
        m = np.array([c[0], 118.2, c[1]]) + np.array([o[0], 0, o[1]]) * side * (1.12 if way % 90 == 0 else 1.5)
        X, N = np.array([t[0], 0, t[1]]), np.array([o[0], 0, o[1]]) * side
        trim.arc(m, X * .8, UP * .8, N, 0, 360, .3, .5, step=.7)
        trim.plate(m, X, UP, N, 1.05, 1.05, .3, 'lamp')
        trim.arc(m - UP * 4.6, X * 4.0, UP * 4.0, N, 0, 76, .5, .42)                            # its bronze line, on either side of the lamp
        trim.arc(m - UP * 4.6, X * 4.0, UP * 4.0, N, 104, 180, .5, .42)
    log['stone gates'] += 1


PILLAR = {v: k for k, v in PILLAR_CELLS.items()}


def pillar(mid, foot, top):
    """labyrinthPillar02B: the mod's tapered round pillar, some of its 13 layers left out where SR2's is shorter"""
    n = top - foot + 1
    layers = [round(k) for k in np.linspace(0, 12, 13)][:4] + list(range(17 - n, 13)) if n < 13 else list(range(13))
    for y, layer in zip(range(foot, top + 1), layers):
        for name, (a, b) in PILLAR.items():
            if a * b == 0 or (mid[0] + a, y, mid[1] + b) not in G:
                G[mid[0] + a, y, mid[1] + b] = f'{L}pillar_tapered[cell={name},layer={layer}]'
    log['round pillars'] += 1


def broken_ring(mid, y0, y1, a0, a1):
    """partialRing: a stone beam round the pillars' heads, broken off on one side, a copper line under it"""
    for y in range(y0, y1 + 1):
        whole = set(disc(mid, 6.2))
        for x, z in ring(mid, 4.3, 6.2, a0, a1):
            out = [(a, b) for a in (1, -1) for b in (1, -1) if (x + a, z) not in whole and (x, z + b) not in whole]
            state = COPPER if y == y0 and far(x, z, mid) > 5.2 else SMOOTH
            G[x, y, z] = state if len(out) != 1 else f"{CORNERS[state]}[facing={ {(1, -1): 'north', (1, 1): 'east', (-1, 1): 'south', (-1, -1): 'west'}[out[0]]}]"
    log['broken rings'] += 1


def round_floor(cell, feet, r):
    mid = (cell[0] + .5, cell[1] + .5)
    kit.lay(disc(mid, r), (feet - 1,), SMOOTH)
    terr.ring(9, (cell[0], feet, cell[1]), 'up', over=True)
    CLEAR.update((cell[0] + a, feet + h, cell[1] + b) for a in range(-2, 3) for b in range(-2, 3) for h in range(5))
    return mid


def pavilion():
    mid = round_floor(PAVILION, GARDEN, 5.7)
    for x, z in ((216, -134), (219, -126), (225, -131)):
        pillar((x, z), GARDEN, 121)
    broken_ring(mid, 122, 124, 326, 244)
    for x, z in ((214, -120), (202, -132)):                                                 # labyrinthPillar01: two stumps
        c = (x + .5, z + .5)
        for y, r in ((110, 1.6), (111, 1.5), (112, 1.5), (113, 1.6)):
            round_level(c, r, y, SMOOTH)
        G[x, 114, z] = L + 'pot_round[plant=blue]'


# --- the islands ---

def islands():
    for k, (c, low, mid, top, floor, r, feet) in enumerate(ISLANDS):
        skin(set(disc(c, 5.6)), low, mid - 1, SMOOTH)
        skin(set(disc(c, 7.2)), mid, top, SMOOTH)
        for y in range(mid, mid + 2):
            round_level(c, 8, y, COPPER if y == mid + 1 else SMOOTH)
        for y in range(top - 1, top + 3):
            round_level(c, 8.1, y, COPPER if y == top - 1 else SMOOTH)
        for y in range(top + 3, feet):
            t = (y - top - 2) / (feet - top - 2)
            q = (c[0] + (floor[0] - c[0]) * t, c[1] + (floor[1] - c[1]) * t)
            for x, z in disc(q, 7.6 + (r - 7.6) * t):
                G.setdefault((x, y, z), ROCK)
        whole = set(disc(floor, r))
        for x, y, z in [p for p in G if feet <= p[1] < feet + 9 and far(p[0], p[2], floor) < r + 2]:
            if k < 2 or p_on_cap(x, z):
                del G[x, y, z]
        kit.lay(whole, (feet - 1,), MOSS)
        for x, z in rim(whole):
            G[x, feet - 1, z] = SMOOTH
        for x, z in rim(whole):
            if G.get((x, feet - 2, z)) == ROCK or (x, feet - 2, z) not in G:
                G[x, feet - 2, z] = COPPER
    (f1, r1, y1), (f2, r2, y2) = [(i[4], i[5], i[6]) for i in ISLANDS[:2]]
    terr.parapet(f1, r1, y1, 215, 45)
    terr.parapet(f2, r2, y2, 285, 150)
    mid = round_floor(GEYSERS[1][::2], y1, 5)
    for x, z in ((231, -163), (223, -166), (224, -158)):
        pillar((x, z), y1, y1 + 8)
    broken_ring(mid, y1 + 9, y1 + 10, 105, 5)
    mid = round_floor(GEYSERS[2][::2], y2, 5)
    for x, z in ((235, -112), (239, -104), (243, -112)):
        pillar((x, z), y2, y2 + 8)
    broken_ring(mid, y2 + 9, y2 + 10, 318, 225)
    for (x0, x1), (z0, z1), y, way in (((224, 227), (-153, -150), 130, (0, 1)), ((240, 243), (-145, -142), 145, (-1, 0))):
        for i in range(4):                                                                 # labyStairsArched: four half steps down, and no more
            for x in range(x0, x1 + 1):
                for z in range(z0, z1 + 1):
                    if (z - z0 if way[1] else x1 - x) == i and (x, y, z) not in G:
                        half = 2 * y + 1 - i
                        G[x, half // 2 - 1, z] = SMOOTH
                        if half % 2:
                            G[x, half // 2, z] = SLAB
        log['broken stairs'] += 1


def p_on_cap(x, z):
    return x < 256


# --- the balcony ---

NORTH = [(255, -147.6), (254, -151), (254, -154.5), (256.5, -159), (260, -161.6), (264, -161.8), (267, -163), (268.5, -168), (272, -170.8), (281, -169), (281, -147.6)]
SOUTH = [(256, -139), (253.4, -138), (252.6, -135), (252.6, -130), (254, -127.6), (258.5, -127), (262, -125.6), (266, -120.8), (270, -119.6), (281, -120.6), (281, -139)]
STAIR = range(-147, -140)


def balcony():
    top = polygon(NORTH) | polygon(SOUTH) | {(x, z) for x in range(262, 281) for z in STAIR}
    beside = lambda q: {(x, z) for x, z in q if x < 267 and not (z in STAIR and x < 262)}
    for k, (y0, y1) in enumerate(((149, 150), (147, 148), (145, 146), (143, 144), (142, 142))):
        cells = (beside(grow(top, k)) if k < 3 else beside(grow(top, 5 - 2 * k))) | top if k < 3 else beside(grow(top, 4 - k - (k > 3)))
        for y in range(y0, y1 + 1):
            lip = y == y1 and 0 < k < 3
            whole = cells
            for x, z in whole:
                e = any((x + a, z + b) not in whole for a, b in kit.FLAT)
                out = [(a, b) for a in (1, -1) for b in (1, -1) if (x + a, z) not in whole and (x, z + b) not in whole]
                state = COPPER if lip and e and x < 266 else SMOOTH
                G[x, y, z] = state if len(out) != 1 or x > 265 else f"{CORNERS[state]}[facing={ {(1, -1): 'north', (1, 1): 'east', (-1, 1): 'south', (-1, -1): 'west'}[out[0]]}]"
    for x, y, z in [p for p in G if BALCONY <= p[1] < 160 and p[0] < 283 and -172 < p[2] < -118]:
        del G[x, y, z]                                                                     # the rock ends at the floor
    way = {(x, z) for x, z in top if z in STAIR or x > 267 and abs(z + .5 - CZ) < 8}
    bed = grow(top - {(x, z) for x, z in top if z in STAIR or z in (STAIR[0] - 1, STAIR[-1] + 1) and x < 268}, -1)
    kit.lay(bed - way, (BALCONY - 1,), MOSS)
    kit.lay(way, (BALCONY - 1,), SMOOTH)
    kit.lay({(x, z) for x, z in way if x > 264 and abs(z + .5 - CZ) < 1.6}, (BALCONY - 1,), PAVING)
    for x, z in rim(top):                                                                  # labyRailing01 round the beds
        if x < 279 and z not in STAIR:
            out = [(a, b) for a in (1, -1) for b in (1, -1) if (x + a, z) not in top and (x, z + b) not in top]
            G[x, BALCONY, z] = SMOOTH if len(out) != 1 else f"{CORNERS[SMOOTH]}[facing={ {(1, -1): 'north', (1, 1): 'east', (-1, 1): 'south', (-1, -1): 'west'}[out[0]]}]"
    # the stairs: half a block a step, up to the balcony
    for i, x in enumerate(range(253, 262)):
        half = 2 * LOW + 1 + i
        for z in STAIR:
            for y in range(LOW - 2, BALCONY + 4):
                G.pop((x, y, z), None)
            for y in range(LOW - 2, half // 2):
                G[x, y, z] = SMOOTH
            if half % 2:
                G[x, half // 2, z] = SLAB
            CLEAR.update((x, y, z) for y in range(half // 2, half // 2 + 4))
        for z in (STAIR[0] - 1, STAIR[-1] + 1):                                               # a low wall on each side, it climbs with them
            for y in range(LOW - 1, half // 2 + 1):
                G[x, y, z] = SMOOTH
            if half % 2:
                G[x, half // 2 + 1, z] = SLAB
    CLEAR.update((x, y, z) for x in range(258, 283) for z in STAIR for y in range(BALCONY, BALCONY + 4))
    for x, y in ((254, 148), (263, 152)):                                                    # labyrinthPillar02 with a pot on it
        for z in (STAIR[0] - 1, STAIR[-1] + 1):
            c = (x + .5, z + .5)
            for h in range(y - 3, y + 1):
                if h >= y or not G.get((x, h, z)) == SMOOTH:
                    round_level(c, 1.5 if h == y else 1.0, h, SMOOTH)
                    G[x, h, z] = SMOOTH
            G[x, y + 1, z] = L + 'pot_round[plant=blue]'
    log['balcony'] += 1


# --- the gate ---

def rings():
    """the facade and its two great rings, the outer one broken open"""
    at = lambda z, y: (z + .5 + 144.5, y + .5 - 164)
    strip = [(-142.5, 202.6), (-136, 203.6), (-131, 205.8), (-127, 209.2), (-119, 197), (-122, 195.6), (-130, 192.4), (-136, 190.6), (-142.5, 189.7)]
    ends = [[(-129, 208.4), (-125.6, 211.8), (-115.6, 200.2), (-119, 197)], [(-125, 178.2), (-111.8, 186.2), (-109.4, 182.2), (-122.6, 174.6)]]
    big = set()
    for z in range(-184, -104):
        for y in range(118, 214):
            s, h = at(z, y)
            r, a = np.hypot(s, h), np.degrees(np.arctan2(h, s)) % 360
            if 25.5 < r < 38.6 and not 31 < a < 88 or inside(strip, z, y):
                big.add((z, y))
    for cells, x0, x1 in ((big, 276, 287), (set(polygon(ends[0])), 274, 288), (set(polygon(ends[1])), 274, 288)):
        edge = cells - {(z, y) for z, y in cells if all((z + a, y + b) in cells for a in (-1, 0, 1) for b in (-1, 0, 1))}
        for z, y in cells:
            for x in range(x0, x1 + 1) if (z, y) in edge else (x0, x1):
                G[x, y, z] = SMOOTH
    for z in range(-181, -106):                                                              # the wall between the rings
        for y in range(118, 178 if z < CZ else 173):
            for x in (281, 282):
                s, h = at(z, y)
                if np.hypot(s, h) < 38 and (x, y, z) not in G:
                    G[x, y, z] = SMOOTH
    inner = set()
    for z in range(-165, -122):
        for y in range(158, 187):
            s, h = abs(z + .5 - CZ), y + .5 - 165.5
            if 13.6 < (np.hypot(s, h) if h > 0 else s) < 20.6 and y > 158:
                inner.add((z, y))
    for z, y in inner:
        for x in range(267, 281):
            s = abs(z + .5 - CZ)
            if y < 166 and s > 13.6:                                                         # its two feet, round in front
                if x > 273 or ((x + .5 - 273.8) / 6.8) ** 2 + ((s - 17.1) / 3.6) ** 2 < 1:
                    G[x, y, z] = SMOOTH
            elif x < 274:
                G[x, y, z] = SMOOTH
    # behind the glass between that ring and the door
    for z in range(-157, -130):
        for y in range(155, 180):
            s, h = abs(z + .5 - CZ), y + .5 - 165.5
            if (h > 0 and np.hypot(s, h) < 13.6 or h <= 0 and s < 13.6) and (h > 1.6 or s > 6.6):
                G[269, y, z] = GLASS
                G[281, y, z] = SMOOTH
                if (y + z) % 5 == 0 and y % 3 == 0:
                    G[275, y, z] = 'minecraft:light[level=13,waterlogged=false]'
    log['rings of the gate'] += 2


DRUM = (287.4, CZ)


def door():
    for y in range(139, 167):
        for x, z in ring(DRUM, 15.2, 19.1, 90, 270):
            G[x, y, z] = SMOOTH
    kit.lay(ring(DRUM, 0, 15.2, 90, 270), (BALCONY - 1,), PAVING)
    for x in range(267, 284):
        for z in range(-152, -135):
            for y in range(BALCONY - 1, 166):
                s, h = abs(z + .5 - CZ), y + .5
                hole = lambda r, spring: s < r if h < spring else s * s + (h - spring) ** 2 < r * r
                if y >= BALCONY and hole(*((4.6, 158.4) if x < 272 else (3.5, 157) if x < 274 else (2.6, 154.8))):
                    G.pop((x, y, z), None)
                elif 269 < x < 279 and (s < 6.8 or x > 272):
                    G[x, y, z] = SMOOTH
    kit.lay([(x, z) for x in range(266, 283) for z in range(-146, -141)], (BALCONY - 1,), PAVING)
    CLEAR.update((x, y, z) for x in range(264, 302) for z in range(-146, -141) for y in range(BALCONY, BALCONY + 4))
    # trims round the three arches
    X = np.array([0, 0, 1.])
    W = np.array([-1., 0, 0])
    for x, r, spring, wide in ((269.9, 4.75, 158.4, .5), (271.9, 3.65, 157, .4), (273.9, 2.75, 154.8, .4)):
        m = np.array([x, 0, CZ])
        trim.arc(m + UP * spring, X * r, UP * r, W, 0, 180, wide, .45)
        for s in (-1, 1):
            trim.bar(m + X * r * s + UP * BALCONY, m + X * r * s + UP * spring, W, wide, .45)
    # the round roof over the door, a bed of plants round a glass dome
    c = (270.4, CZ)
    for y, r in ((165, 9.6), (166, 10.1)):
        round_level(c, r, y, COPPER if y == 166 else SMOOTH)
    kit.lay(ring(c, 7.6, 9.1), (166,), MOSS)
    kit.lay(disc(c, 7.6), (166,), SMOOTH)
    for x, y, z in [p for p in G if 166 < p[1] < 176 and (far(p[0], p[2], c) / 8.5) ** 2 + ((p[1] - 166.5) / 7) ** 2 <= 1 and G[p] == GLASS]:
        del G[x, y, z]
    wall.dome(c, 167, 8.5, 7)
    for a in range(0, 360, 45):
        t = np.array([np.cos(np.radians(a)), 0, np.sin(np.radians(a))])
        if t[0] < .5:
            trim.arc(np.array([c[0], 167, c[1]]), t * 9.1, UP * 7.6, np.cross(t, UP), 0, 80, .5, .5)
    for z in (-152, -136):
        lightning((268, z))


def lightning(cell):
    """labyrinthPillar01 of glass with PillarLightningFX: a bolt of gold light between a round foot and a round head"""
    c = (cell[0] + .5, cell[1] + .5)
    for y, r in ((151, 2.4), (152, 1.6), (164, 2.4), (163, 1.6)):
        round_level(c, r, y, SMOOTH if y != 163 and y != 152 else COPPER)
    for y in range(153, 163):
        for a, b in disc(c, 1.6):
            G.pop((a, y, b), None)
        G[cell[0], y, cell[1]] = 'minecraft:light[level=15,waterlogged=false]' if y % 3 == 0 else None
        if y % 3:
            del G[cell[0], y, cell[1]]
        for k in range(8):
            a = np.pi / 4 * k
            n = np.array([np.cos(a), 0, np.sin(a)])
            trim.pane(np.array([c[0], y + .5, c[1]]) + n * 1.1, np.array([-n[2], 0, n[0]]), UP, n, 2 * 1.1 * np.tan(np.pi / 8), 1)
    xs = [0, .35, -.1, .45, .05, -.4, .1, -.25, .3, -.05, 0]
    for i in range(10):
        p, q = (np.array([c[0] + xs[j] * .6, 153 + j, c[1] + xs[j]]) for j in (i, i + 1))
        trim.bar(p, q, np.array([-1., 0, 0]), .16, .16, 'lamp', step=2)
    log['pillars of lightning'] += 1


def foyer():
    """the round-ended hall behind the door: its wall, a ring of ceiling and a long glass dome"""
    def off(x, z):
        return np.hypot(x + .5 - 286.6, max(0, abs(z + .5 - CZ) - 6.7))
    box = [(x, z) for x in range(268, 304) for z in range(-164, -123)]
    base = set(disc((284, CZ), 17.3))
    skin(base, 137, BALCONY - 2, SMOOTH)
    kit.lay(base, (BALCONY - 1,), SMOOTH)
    grass = {p for p in box if off(*p) < 8.6 or 276 < p[0] < 287 and far(*p, DRUM) < 14.4}
    kit.lay(grass, (BALCONY - 1,), MOSS)
    for x, z in grass:                                                                      # as recorded: grass, with flags on the way to the hall
        if abs(z + .5 - CZ) < 2.6 and (x // 3 + z // 2) % 3:
            G[x, BALCONY - 1, z] = SMOOTH
    for x, z in box:
        r = off(x, z)
        if 9.1 < r < 11.7:
            for y in range(BALCONY - 1, 176):
                if y >= 166 or x >= 286:
                    G[x, y, z] = SMOOTH
        elif r <= 9.1:
            for y in range(BALCONY, 176):
                G.pop((x, y, z), None)
        elif x < 287 and far(x, z, DRUM) < 15.3:
            G[x, 166, z] = SMOOTH
    top = {p: off(*p) for p in box}
    for (x, z), r in top.items():
        for h in range(11):
            v = lambda r, h: r * r + (h + .5) ** 2 <= 10.2 ** 2
            if v(r, h) and not all(v(top.get((x + a, z + b), 99), h + e) for a, e, b in wall.ROUND if h + e >= 0):
                G[x, 175 + h, z] = GLASS
        if 9.1 < r < 11.7:
            G[x, 175, z] = COPPER if r > 10.7 else SMOOTH
    for z in range(-149, -138):                                                             # the way on to the hall of knowledge
        for x in range(294, 303):
            for y in range(BALCONY, 163):
                if abs(z + .5 - CZ) < 4.6 and y < 160:
                    G.pop((x, y, z), None)
    m = np.array([299.2, 0, CZ])
    for k in (-1, 1):
        q = m + np.array([-4.5 if k < 0 else -.4, 0, 0])
        trim.arc(q + UP * 157.6, np.array([0, 0, 5.5]), UP * 5.5, np.array([k * 1., 0, 0]), 0, 180, .6, .5, 'steel')
    for z in (-157, -130):
        lightning((286, z))
    for x, z in ((281, -148), (281, -139), (291, -149), (291, -138)):
        lamp(x, z, 165 if x < 286 and far(x, z, DRUM) < 15 and off(x, z) > 9.1 else 175, 158)


def hang(x, z, y, *ends, chain='lamp_chain'):
    while (x, y, z) not in G:
        y += 1
        if y > 190:
            return
    foot = ends[0]
    for i, state in enumerate(ends[1:]):
        G[x, foot + i, z] = state
    for h in range(foot + len(ends) - 1, y):
        G[x, h, z] = L + chain + ('[piece=cap]' if h == y - 1 else '[piece=joint]' if (y - h) % 3 == 0 else '[piece=rod]')


def lamp(x, z, y, foot):
    hang(x, z, y, foot, f'{L}hanging_lamp[part=0,rotation=8]', f'{L}hanging_lamp[part=1,rotation=8]')
    log['hanging lamps'] += 1


def hung():
    """labyLampHangingPlant01 and labyLampHanging01: planters and lamps under the broken rings and the door's roof"""
    done = []
    for p in parts('labyChain01c') + parts('labyLampHanging01', lambda p: p['lo'][0] < 275):
        x, z = int(np.floor(p['mid'][0])), int(np.floor(p['mid'][2]))
        if any(abs(x - a) + abs(z - b) < 2 for a, b in done):
            continue
        y = next((h for h in range(int(p['hi'][1]) - 1, int(p['hi'][1]) + 9) if G.get((x, h, z)) in kit.FULL), None)
        if y is None:
            q = next(((a, b) for a, b in sorted(disc((x + .5, z + .5), 2.3), key=lambda q: far(*q, (x + .5, z + .5))) for h in range(int(p['hi'][1]), int(p['hi'][1]) + 6) if G.get((a, h, b)) in kit.FULL), None)
            if q is None:
                continue
            x, z = q
            y = next(h for h in range(int(p['hi'][1]), int(p['hi'][1]) + 6) if G.get((x, h, z)) in kit.FULL)
        if any((x, h, z) in G for h in range(y - 7, y)) or (x, z) in done:
            continue
        done.append((x, z))
        if 'Lamp' in p['mesh'] or len(done) % 3 == 0:
            lamp(x, z, y, y - 5)
        else:
            hang(x, z, y, y - 6, L + 'pot_round[plant=blue]', chain='copper_chain')
            log['hanging planters'] += 1


# --- bronze, stones and plants ---

def trims():
    for t in TRIMS:
        path, m = t['path'], np.array(t['m'])
        level = abs(m[1, 1]) > .95 * np.linalg.norm(m[:, 1])
        if level or re.search('tower1|backDome|/steel|dome1|dome2|entranceDoor|gate1', path) or t['at'][0] > 276.5 and 'bigRing' not in path:
            continue
        t = dict(t)
        at = np.array(t['at'])
        if 'pillarDeco' in path:                                                            # round a pillar: a little further out than its blocks
            c = min((i[0] for i in ISLANDS), key=lambda c: far(at[0] - .5, at[2] - .5, c))
            k = 1.07
            t['m'] = (m * np.array([[k], [1], [k]])).tolist()
            t['at'] = [c[0] + (at[0] - c[0]) * k, at[1], c[1] + (at[2] - c[1]) * k]
        elif at[0] > 262:                                                                  # on the gate's front, clear of its blocks
            t['at'] = [at[0] - .55, at[1], at[2]]
        elif 'cellTerrarium' in path and at[0] > 272:
            continue
        trim.sr2(t)
        log['trims of SR2'] += 1
    X = np.array([0, 0, 1.])
    for a in (45, 90, 135):                                                                # the ribs of the round window
        d = X * np.cos(np.radians(a)) + UP * np.sin(np.radians(a))
        c = np.array([268.8, 165.5, CZ])
        trim.bar(c + d * 9, c + d * 13.6, np.array([-1., 0, 0]), .5, .5)
    for z in (-1, 1):                                                                      # and those of the foyer's glass
        trim.arc(np.array([286.6, 175, CZ + 6.7 * z]), np.array([10.9, 0, 0]), UP * 10.9, X, 0, 180, .5, .5)
        for a in (45, 90, 135):
            t = np.array([np.cos(np.radians(a)), 0, z * np.sin(np.radians(a))])
            trim.arc(np.array([286.6, 175, CZ + 6.7 * z]), t * 10.9, UP * 10.9, np.cross(t, UP), 0, 84, .5, .5)


def hoods():
    """display1 on planters: round glass hoods with bushes and flowers in them, a broken stone ring round those in the garden"""
    done = []
    for p in parts('labyPlanter_glass03_glass') + [q for q in kit.PARTS if q['mesh'].startswith('labyPlanter_glass03_glas')]:
        x, z = ((p['lo'][k] + p['hi'][k]) / 2 for k in (0, 2))
        if any(np.hypot(x - a, z - b) < 2 for a, b in done):
            continue
        done.append((x, z))
        c = (int(np.floor(x)), int(np.floor(z)))
        m = (c[0] + .5, c[1] + .5)
        y = BALCONY if x > 245 else GARDEN
        for a, b in disc(m, 3.4):
            for h in range(y, y + 6):
                G.pop((a, h, b), None)
            if (a, y - 1, b) not in G or G[a, y - 1, b] == ROCK:
                G[a, y - 1, b] = MOSS
        round_level(m, 2.4, y, SMOOTH)
        for a, b in disc(m, 1.5):
            G[a, y, b] = MOSS
        wall.capsule(m, y + 1, 2.3, 3.7)
        trim.arc(np.array([m[0], y + 1.12, m[1]]), np.array([2.34, 0, 0]), np.array([0, 0, 2.34]), UP, 0, 360, .32, .28, step=1.4)
        for a, b in disc(m, 1.5):
            v = (a * 7 + b * 3) % 4
            G[a, y + 1, b] = TEAL if v == 0 or (a, b) == c else POPPY if v == 1 else 'mcslime:ember_teal_tuft'
        G[c[0], y + 2, c[1]] = TEAL
        if x < 245:
            for a, b in ring(m, 3.6, 4.5, 40, 130) | ring(m, 3.6, 4.5, 200, 300):
                if G.get((a, y - 1, b)) == MOSS and (a, y, b) not in G:
                    G[a, y - 1, b] = SMOOTH
        kit.KEEP.update((a, h, b) for a, b in disc(m, 3.2) for h in range(y, y + 6))


def stones():
    for p in parts('labyBlock_Arch_B_01', lambda p: p['hi'][0] < 238 and 104 < p['lo'][1] < 107):  # the three old arcs that hold the hills
        cx, cz, r0, r1 = min(((211.4, -147.5, 5.1, 7.9), (228.0, -133.8, 5.5, 8.0)), key=lambda q: np.hypot(q[0] - p['mid'][0], q[1] - p['mid'][2]))
        for x, z in ring((cx, cz), r0, r1):
            if p['lo'][0] < x + .5 < p['hi'][0] and p['lo'][2] < z + .5 < p['hi'][2]:
                for y in range(108, min(114, int(p['hi'][1]))):
                    if (x, y, z) not in CLEAR:
                        G[x, y, z] = SMOOTH
        log['arcs of old wall'] += 1
    for p in parts(r'decoRuinBlockPath0\d(_0)?'):
        for a, b in disc((p['mid'][0], p['mid'][2]), 1.5):
            y = int(round(p['hi'][1])) - 1
            for h in (y, y - 1, y + 1):
                if G.get((a, h, b)) == MOSS and (a, h + 1, b) not in G:
                    G[a, h, b] = SMOOTH
    for p in parts(r'rockFieldsGrp0[1-4](_0)?') + parts(r'rockFields0[3-7](_0)?'):
        if p['lo'][0] < 250 and (int(p['mid'][0]), round(p['lo'][1]), int(p['mid'][2])) not in CLEAR:
            kit.boulder('boulder_group' if p['size'][0] + p['size'][2] > 4.3 else 'pebbles', (int(p['mid'][0]), round(p['lo'][1]), int(p['mid'][2])), 2)


def plants():
    for p in parts(r'FieldsTree0\d(_0)?', lambda p: 'display1' not in p['path']):
        trees.cypress((int(np.floor(p['mid'][0])), int(round(p['lo'][1])), int(np.floor(p['mid'][2]))), max(4, round(p['size'][1])), min(p['size'][0], p['size'][2]))
    for p in parts(r'fieldsBush0\d(_0)?(_LOD0)?', lambda p: 'display' not in p['path'] and 'Hanging' not in p['path']):
        kit.bush((int(np.floor(p['mid'][0])), int(round(p['lo'][1])), int(np.floor(p['mid'][2]))), max(p['size'][0], p['size'][2]))
    for x, y, z in sorted(p for p, v in G.items() if v == MOSS):
        p = (x, y + 1, z)
        if p in G or p in kit.KEEP or (x, y + 2, z) in G:
            continue
        v = random.random()
        if v < .07:
            G[p] = POPPY
            log['orange flowers'] += 1
        elif v < .4:
            G[p] = 'mcslime:ember_teal_tuft'
            log['tufts'] += 1
    for p in parts(r'decoFieldsVines(Thin)?\d\d[BC]?(_\w*)?', lambda p: 'display' not in p['path'] and 'Hanging' not in p['path']):
        if p['size'][1] > 1.4:
            wide = max(p['size'][0], p['size'][2])
            kit.drape('ivy', int(np.floor(p['mid'][0])), int(round(p['hi'][1])), int(np.floor(p['mid'][2])), round(p['size'][1]) + 1, 1.4 if 'Thin' in p['mesh'] else max(2.4, wide * 1.1))


def build():
    random.seed(13)
    kit.measured(NAME)
    G.update(kit.rocks(NAME))
    islands()
    garden()
    balcony()
    rings()
    door()
    foyer()
    kit.KEEP.update(CLEAR)
    kit.KEEP.update((x + a, y + h, z + b) for x, y, z in GEYSERS for a in (-1, 0, 1) for b in (-1, 0, 1) for h in range(4))
    hoods()
    stones()
    kit.tidy_grass()
    wall.tidy_seams()
    trims()
    held = trim.place(G)
    G.update(held)
    for n, p in kit.pieces(3):                                                              # a scrap of a trim whose neighbours are in the wall
        if n == 1 and 'copper_trim' in G[p] and not any('copper_trim' in G.get(add(p, (a, b, c)), '') for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1) if a or b or c):
            del G[p]
    log['cells of trims and panes'] = len(held)
    hung()
    for p in kit.bumps():
        del G[p]
    kit.no_pits()
    way_back((266, BALCONY, -144))
    way_back((228, 131, -157))
    way_back((212, GARDEN, -128))
    plants()


def way_back(start):
    """a stone or two on a ledge one could not climb back from, in its most sheltered corner"""
    for _ in range(30):
        seen, lost = kit.reach(start)
        home, best = seen - lost, None
        for x, y, z in lost:
            if y != int(y) or (x, y, z) in CLEAR:
                continue
            y = int(y)
            up = [h for a, b in kit.FLAT for h in (2, 2.5, 3) if (x + a, y + h, z + b) in home]
            side = [(x + a, y, z + b) for a, b in kit.FLAT if (x + a, y, z + b) in lost]
            if up and side:
                near = sum((x + a, y, z + b) in G for a in (-1, 0, 1) for b in (-1, 0, 1))
                key = (min(up) <= 2, near, x, z)
                if best is None or key > best[0]:
                    best = key, (x, y, z), min(up), side[0]
        if best is None:
            return
        (x, y, z), high, q = best[1:]
        G[x, y, z] = SMOOTH
        if high > 2:
            G[x, y + 1, z] = G[q] = SMOOTH
        log['steps back up'] += 1


def lists():
    return {
        'sr2_cell': 'zoneLabyrinth_Terrarium/cellTerrarium_GatesOfGold（不含 Mountains/tower1、skyboxWalls：第 19 棟遠景）',
        'build_note': 'scripts/sr2/terr_gate_70.py：圓心、半徑、樓層照 SR2 模型量，斜的銅條照 SR2 的位置（copper_trim.py）。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'西': '第 2 棟門後的平台腳高 110，它的內緣（半徑 65）接三條步道，走過三道石拱門進花園；步道之間的內緣是這一棟的矮牆。',
                   '柱島': '花園腳高 110，柱島 1 腳高 131，柱島 2 腳高 138，陽台前小島腳高 146，陽台和門廳腳高 151。',
                   '東': '門廳東門 x 299、z -148..-140、腳高 151，接知識大廳（第 4 棟）。'},
        'mechs': [
            {'kind': 'labyrinth_geyser_small', 'sr2_node': 'Constructs/labyGeyser', 'at': GEYSERS[0], 'block': 'mcslime:labyrinth_geyser_small', 'lift': 29,
             'note': '花園亭子中央。要升到柱島 1（上 21 格）和柱島 2（上 28 格），預設的 21.7 不夠。'},
            {'kind': 'labyrinth_geyser_small', 'sr2_node': 'Constructs/labyGeyser (1)', 'at': GEYSERS[1], 'block': 'mcslime:labyrinth_geyser_small', 'note': '柱島 1，往陽台。'},
            {'kind': 'labyrinth_geyser_small', 'sr2_node': 'Constructs/labyGeyser (2)', 'at': GEYSERS[2], 'block': 'mcslime:labyrinth_geyser_small', 'note': '柱島 2，往陽台。'}]}


def check():
    print('in the way:', [(p, G[p][:40]) for p in sorted(CLEAR) if p in G and not any(w in G[p] for w in (*kit.THROUGH, 'brass_ring', 'light['))][:12])
    loose = kit.pieces()
    print('loose pieces', len(loose), [(n, p, G[p][:44]) for n, p in loose[:14]])
    b = kit.bumps()
    print('single blocks that stick out', len(b), [(p, G[p][-20:]) for p in b[:24]])
    out = {p: G.pop(p) for p in [p for p, v in G.items() if 'pot_' in v and add(p, (0, -1, 0)) not in G]}
    try:
        kit.stands()
    except AssertionError as e:
        print('stands:', e)
    G.update(out)
    for name, start in (('garden', (212, GARDEN, -128)), ('island 1', (228, 131, -157)), ('island 2', (241, 138, -116)), ('balcony', (266, BALCONY, -144)), ('low island', (248, LOW, -144))):
        if any(add(start, (0, h, 0)) in G and not any(w in G[add(start, (0, h, 0))] for w in kit.THROUGH) for h in (0, 1)):
            print(name, 'start not free', G.get(start))
            continue
        seen, lost = kit.reach(start)
        print(name, 'one can walk to', len(seen), 'and not back from', len(lost), sorted(lost)[:8], 'as far as the hall:', any(p[0] > 297 for p in seen))


def main():
    build()
    trees.swap(NAME, lists()['mechs'])
    print(dict(log))
    check()
    kit.write(NAME, lists())
    trim.write()


if __name__ == '__main__':
    main()
