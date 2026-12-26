"""Terrarium 5, the Miniature Museum (SR2 zoneLabyrinthTerrarium_FoyerGazebo/cellTerrarium_MiniatureMuseum) at 70%: a glass hall 43 blocks high with
a pool in the middle, terraces of cypresses either side of the ramp to the foyer hallway, miniatures under glass, and the nook of the Hunter's door.

The plan (straight walls and quarter rings) is fitted to SR2's meshes by hand; every stone arc on the walls and under the roof comes from
terr_museum_stones.json, every trim from terr_museum_trims.json.

Run from the root of the repo: python -I scripts/sr2/terr_museum_70.py
"""
import json
import os
import random
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import copper_trim as trim
import dream_kit as kit
import terr_gate_70 as gate
import terr_hall_70 as hall
import terr_kit as terr
import terr_wall_70 as wall
import terr_trees as trees
from dream_kit import G, HERE, L, LOG_ as log, MOSS, SMOOTH, TEAL, disc, far
from stone_measure import ARCS, BLOCKS
from terr_gate_70 import CLEAR, grow, polygon
from terr_hall_70 import LIGHT, POT, SKY, TUFT, X, Z, parts
from terr_wall_70 import GLASS, POPPY, UP, round_level

NAME = 'terr_museum'
FEET, ROOF = 147, 190                                                                      # the floor one stands on; the skylight's cells
WEST, EAST = 150, 155                                                                      # feet on the platform of the way in, and in the way out
WATER = 'minecraft:water[level=0]'
SLAB = SMOOTH + '_slab[type=bottom]'
TRIMS = json.load(open(f'{HERE}/{NAME}_trims.json', encoding='utf-8'))
STONES = json.load(open(f'{HERE}/{NAME}_stones.json', encoding='utf-8'))


def bow(c, rx, rz, a0, a1, n=14):
    """points on an ellipse, degrees: 0 east, 90 south"""
    return [(c[0] + rx * np.cos(a), c[1] + rz * np.sin(a)) for a in np.radians(np.linspace(a0, a1, n))]


# round pieces of wall: middle, radii, from and to (degrees), whether it bulges into the room, lowest and highest cell, the glass ones
NW0, NW1 = ((389.4, -184.4), 5.4, 7.1, 90, 0, 1, 147, 181, True), ((400.2, -184.4), 5.4, 6.6, 180, 270, 0, 147, 181, True)
SOUTH = [((427.4, -138.6), 4.4, 4.4, 270, 180, 1, FEET, 188, False), ((419.3, -136.6), 3.7, 3.7, 0, 45, 0, FEET, 188, False),
         ((404.2, -143.4), 4.8, 4.8, 60, 0, 1, FEET, 188, False), ((404.4, -152.4), 4.6, 4.6, 0, -90, 1, FEET, 188, False)]
CORNERS = [((441, -182), 9, 9, 270, 360, 0, 168, 180, True), ((441, -152), 9, 9, 0, 90, 0, 168, 180, False)]
ROOM = polygon([(390, -177.3)] + bow(*NW0[:5]) + bow(*NW1[:5]) + bow(*CORNERS[0][:5]) + bow(*CORNERS[1][:5]) + bow(*SOUTH[0][:5]) + bow(*SOUTH[1][:5])
               + [(407, -119), (397, -129)] + bow(*SOUTH[2][:5]) + bow(*SOUTH[3][:5]) + [(390, -157)])
BOWS = [NW0, NW1, *CORNERS, *SOUTH]
NOOK = {(x, z) for x, z in ROOM if x - z < 544}                                             # behind the line the big window stands on
STONE_ROOF = {(x, z) for x, z in ROOM if z > -158 and x < 432 or x < 398 and z > -180} - NOOK
DRUMS = [((449, -192), 14.5, 12.4, 90, 180), ((449, -142), 14.5, 12.4, 180, 270)]            # round towers in the two east corners
TERRACES = [((438.4, 19.5), 15.3, 13.8, 150), ((443, 21.4), 18.3, 15.7, 152), ((446.1, 24.5), 19.6, 17.7, 153), ((448.2, 25.2), 18.5, 17.1, 154)]   # middle (x, off the axis), feet
MID = -167.0
SIDES = ((-1, 90, 180), (1, 180, 270))                                                      # north, south of the axis and the quarter that shows
RAILS = (((393.4, -171), 270, 360), ((393.4, -163), 0, 90))
POOL_RINGS = ((405.4, -177.5), (405.4, -156.5), (421.9, -177.5), (421.9, -156.5))
PLATE = (413, -167)
HATCH = set()                                                                              # the cells of the hole behind the Hunter's door


def in_drum(x, z):
    return any(((x - c[0]) / rx) ** 2 + ((z - c[1]) / rz) ** 2 < 1 for c, rx, rz, _, _ in DRUMS)


def air(p):
    """whether that point is in the hall"""
    x, y, z = p
    q = (int(np.floor(x)), int(np.floor(z)))
    return q in ROOM and FEET - .3 <= y < ROOF - (1 if q in STONE_ROOF else 0) and not (in_drum(x, z) and y < 167.7) and not (q in NOOK and y > 160)


# --- walls ---

def face(P, inward, y0, y1, glass=(), curved=True):
    """flat pieces of wall along the points P, facing `inward` of each"""
    P = np.asarray(P, float)
    hit = {tuple(np.floor(p + (q - p) * t).astype(int).tolist()) for p, q in zip(P, P[1:]) for t in np.linspace(.01, .99, 30)}
    for x, z in hit:
        for y in range(y0, y1 + 1):
            G.pop((x, y, z), None)
            hall.ROUND_WALL.add((x, y, z))
    for p, q in zip(P, P[1:]):
        m = (p + q) / 2
        d = trim.unit(inward(m))
        t = np.array([q[0] - p[0], 0, q[1] - p[1]])
        n = np.linalg.norm(t)
        for y in range(y0, y1 + 1):
            at = np.array([m[0], y + .5, m[1]])
            if glass:
                trim.pane(at, t, UP, d, n, 1)
            else:
                trim.box(at - d * .0625, t, UP, d, (n / 2 + .012, .5, .0625), 'wall%d' % (60 if abs(d[0]) > .88 else 80 if abs(d[2]) > .88 else 70), (0, 0, 0, 0, 0, 1))
    log['round and slanted walls'] += 1


def curve(b):
    c, rx, rz, a0, a1, bulge, y0, y1, glass = b
    n = max(2, round(abs(np.radians(a1 - a0)) * (rx + rz) / 2 / 1.15))
    face(bow(c, rx, rz, a0, a1, n + 1), lambda m: np.array([m[0] - c[0], 0, m[1] - c[1]]) * (1 if bulge else -1), y0, y1, glass)


def state_of(x, y, z):
    """what the straight walls are made of: glass to the north, over the balconies and round the way out's tall stones"""
    if z < -190 and 400 <= x < 441 and FEET <= y:
        return GLASS if y > (153 if x > 421 else 148) else SMOOTH
    if x > 448 and y > 152:
        if -170 <= z < -163 and y < 181 or -175 <= z < -171 or -163 <= z < -159:
            return SMOOTH
        return GLASS if y > 167 or z < -175 or z > -159 else SMOOTH
    return SMOOTH


def walls():
    one = grow(ROOM, 1) - ROOM
    two = grow(grow(ROOM, 1), 1) - ROOM - one
    for x, z in one:
        for y in range(FEET - 3, ROOF + 1):
            G[x, y, z] = state_of(x, y, z)
    for x, z in two:
        for y in range(FEET - 3, ROOF + 1):
            if x >= 388 and (not any(G.get((x + a, y, z + b)) == GLASS for a in (-1, 0, 1) for b in (-1, 0, 1))):
                G[x, y, z] = SMOOTH
    for b in BOWS:
        curve(b)
    for (x0, z0), n, way in (((422, -134), 15, (-1, 1)), ((407, -119), 10, (-1, -1)), ((397, -129), 9, (1, -1))):    # the three slanted walls
        d = {(-1, 1): (-1, 0, -1), (-1, -1): (1, 0, -1), (1, -1): (1, 0, 1)}[way]
        P = [(x0 + way[0] * k, z0 + way[1] * k) for k in range(n + 1)]
        face(P, lambda m, d=d: np.array(d, float), FEET, 188 if way == (-1, 1) else 160)


def fillet(P, n):
    """the quarter round of glass between a wall and the skylight: P (two points on the wall's face), n the way into the room"""
    p, q = (np.array([a, 0, b], float) for a, b in P)
    n = np.array([n[0], 0, n[1]], float)
    long = np.linalg.norm(q - p)
    A = np.radians(np.linspace(0, 90, 9))
    for a, b in zip(A, A[1:]):
        u, v = (n * 9 * (1 - np.cos(t)) + UP * (181 + 9 * np.sin(t)) for t in (a, b))
        out = n * np.cos((a + b) / 2) - UP * np.sin((a + b) / 2)
        for k in range(round(long)):
            trim.pane(p + (q - p) * (k + .5) / round(long) + (u + v) / 2, q - p, v - u, out, long / round(long), np.linalg.norm(v - u))
    log['round eaves of glass'] += 1


def octant(c, y, rx, ry, rz, a0):
    """an eighth of a ball of glass over a round corner"""
    A = np.radians(np.linspace(0, 90, 9))
    m = np.array([c[0], y, c[1]], float)
    for a, b in zip(A, A[1:]):
        n = max(2, round(8 * np.cos((a + b) / 2)))
        for k in range(n):
            t = np.radians(a0 + 90 * (k + .5) / n)
            d, side = np.array([np.cos(t) * rx, 0, np.sin(t) * rz]), np.array([-np.sin(t) * rx, 0, np.cos(t) * rz])
            u, v = (d * np.cos(q) + UP * ry * np.sin(q) for q in (a, b))
            trim.pane(m + (u + v) / 2, side, v - u, -(u + v), np.linalg.norm(side) * np.cos((a + b) / 2) * np.pi / 2 / n, np.linalg.norm(v - u))
    log['round corners of glass'] += 1


def roof():
    for x, z in grow(ROOM, 1):
        if (x, z) in STONE_ROOF or (x, z) not in ROOM and not (z < -190 or x > 449 or x > 431 and z > -145):
            G[x, ROOF, z] = SMOOTH
            if (x, z) in STONE_ROOF:
                G[x, ROOF - 1, z] = SMOOTH
        elif 399 <= x < 441 and z >= -182 and (z < -152 or x < 432) or x >= 399 and x < 441 and -182 <= z < -152:
            G[x, ROOF, z] = SKY
        else:
            G.pop((x, ROOF, z), None)
    for x, z in grow(ROOM, 2):                                                               # above the eaves' foot the walls are glass
        if z < -182 and x >= 398 or x > 441 or x > 431 and z > -152:
            for y in range(181, ROOF + 1):
                if G.get((x, y, z)) != SKY:
                    G.pop((x, y, z), None)
        if x < 398 and z < -180:
            for y in range(182, ROOF + 1):
                G.pop((x, y, z), None)
    fillet(((400.2, -191), (441, -191)), (0, 1))
    fillet(((450, -182), (450, -152)), (-1, 0))
    fillet(((441, -143), (432, -143)), (0, -1))
    octant((441, -182), 181, 9, 9, 9, 270)
    octant((441, -152), 181, 9, 9, 9, 0)
    octant((400.2, -180), 182, 10.2, 8, 11, 180)
    for x, z in {(x, z) for x, z in grow(ROOM, 2) if x < 399 and z < -179} | {(x, z) for x in range(389, 399) for z in range(-192, -179)}:
        if (x, z) not in ROOM and ((x + .5 - 399) / 9) ** 2 + ((z + .5 + 180) / 11) ** 2 < 1.05:
            G[x, 181, z] = SMOOTH                                                            # the round ledge at the foot of the north-west dome
    for z in range(-191, -142):                                                              # where the dome of glass meets stone: a gable each
        for x in (431,):
            if z > -153:
                for y in range(181, ROOF):
                    if (x, z) in ROOM and np.hypot(z + .5 + 152, y + .5 - 181) > 8.2 and z > -152:
                        G[x, y, z] = SMOOTH
    P = np.radians(np.linspace(0, 90, 6))                                                    # a round eave of stone over the way in
    for a, b in zip(P, P[1:]):
        u, v = (np.array([390 + 4.4 * (1 - np.cos(t)), 184.6 + 4.4 * np.sin(t), 0]) for t in (a, b))
        for z in range(-180, -157):
            trim.box((u + v) / 2 + Z * (z + .5), Z, v - u, X * np.cos((a + b) / 2) - UP * np.sin((a + b) / 2), (.506, np.linalg.norm(v - u) / 2 + .03, .06), 'wall60', (0, 0, 0, 0, 0, 1))


# --- floors ---

def pool_cell(x, z):
    """in the water, or touched by it: the kerb's band of stone covers the rest"""
    def wet(p, q):
        if not 405.6 < p < 424:
            return False
        s = abs(q - MID)
        if s < 4.1:
            return True
        for cx, w in ((405.4, 1), (421.9, -1)):
            if (p - cx) * w < 6.4 and (p - 413.65) * w <= 0:
                return s < 10.5 and np.hypot(p - cx, s - 10.5) > 6.4 and p > 405.4 and p < 421.9 or p >= 421.9 and s < 4.1
        return s < 10.5 or np.hypot(p - 413.65, s - 10.5) < 1.85
    return any(wet(x + a, z + b) for a in (.1, .5, .9) for b in (.1, .5, .9))


def ramp(x):
    """what one stands on there"""
    return min(EAST, max(FEET, round((FEET + (x + .5 - 430) * .415) * 2) / 2))


def terrace(x, z):
    """feet on the terraces, 0 off them"""
    s = abs(z + .5 - MID)
    out = 0
    for (cx, off), rx, rz, feet in TERRACES:
        dx, dz = max(0, cx - x - .5) / rx, max(0, off - s) / rz
        if x + .5 > cx - rx and s > off - rz and np.hypot(dx, dz) < 1:
            out = feet
    return out


def step(x, z, feet, state=SMOOTH, deep=3):
    """ground one stands on at `feet`, half blocks too"""
    y = int(np.floor(feet))
    for h in range(max(FEET - 3, y - deep), y):
        G[x, h, z] = state if h == y - 1 or state != MOSS else SMOOTH
    if feet > y:
        G[x, y, z] = SLAB


def on_platform(x, z):
    p, q = x + .5, z + .5
    if x < 390 or q < -177.4 or p > 399 + (0 if -171 < q < -163 else .5):
        return False
    c = -171 if q < -171 else -163 if q > -163 else None
    return c is None or p < 393.4 and abs(q - c) < 6.4 or np.hypot(p - 393.4, q - c) < 6.0


def floors():
    for x, z in grow(ROOM, 1):
        if (x, z) in ROOM or (x, FEET, z) in hall.ROUND_WALL:
            step(x, z, FEET)
    for x, z in ROOM:
        if pool_cell(x, z):
            G[x, FEET - 1, z] = WATER
            G[x, FEET - 2, z] = G[x, FEET - 3, z] = SMOOTH
            POOL.add((x, z))
        if in_drum(x + .5, z + .5):
            continue
        if x >= 430 and -172 <= z <= -163:
            step(x, z, ramp(x), deep=9)
        t = terrace(x, z)
        if t and not -172 <= z <= -163:
            step(x, z, t, MOSS, deep=t - FEET + 1)
        if x >= 430 and z in (-173, -162) and not t:
            step(x, z, ramp(x) + .5, deep=9)
        if on_platform(x, z):
            step(x, z, WEST, MOSS if abs(z + .5 - MID) > 5 and x > 390 else SMOOTH, deep=4)     # flower beds either side of the way
        elif 399 <= x < 405 and -171 <= z < -163:
            step(x, z, WEST - .5 - .5 * (x - 399), deep=3)


POOL = set()


def kerbs():
    top = FEET + .04
    for x, z in POOL_RINGS:
        w, s = (1 if x < 413 else -1), (1 if z > MID else -1)
        trim.arc(np.array([x, top - .45, z]), X * 5.7 * w, Z * -5.7 * s, UP, 0, 90, 1.45, .9, 'stone', step=1.5)
    for z, s in ((-177.5, -1), (-156.5, 1)):
        trim.arc(np.array([413.65, top - .45, z]), X * 2.5, Z * 2.5 * s, UP, 0, 180, 1.45, .9, 'stone', step=1.3)
    trim.bar(np.array([405.5, top - .45, -171.1]), np.array([405.5, top - .45, -162.9]), UP, 1.4, .9, 'stone', step=1.5)
    trim.bar(np.array([424.3, top - .45, -171.1]), np.array([424.3, top - .45, -162.9]), UP, 1.4, .9, 'stone', step=1.5)
    for z in (-171.8, -162.2):
        trim.bar(np.array([421.9, top - .45, z]), np.array([424.9, top - .45, z]), UP, 1.45, .9, 'stone', step=1.5)
    log['kerbs'] += 1
    # the gold plate in the water, and the arch at the pool's end the first beam comes from
    c = (PLATE[0] + .5, PLATE[1] + .5)
    round_level(c, 3.6, FEET - 1, SMOOTH)
    terr.ring(7, (PLATE[0], FEET, PLATE[1]), 'up', over=True)
    for r, wide in ((2.05, .95),):
        trim.arc(np.array([422.6, FEET - .2, MID]), Z * r, UP * r, X, 0, 180, wide, .9, 'stone', step=1.0)


def edges():
    """the terraces' round fronts, a band of stone along the top"""
    for (cx, off), rx, rz, feet in TERRACES:
        for s, a0, a1 in SIDES:
            cz = MID + s * off
            low = max(FEET, {150: 147, 152: 150, 153: 152, 154: 153}[feet])
            P = [p for p in bow((cx, cz), rx, rz, a0, a1, round(np.pi / 2 * (rx + rz) / 2 / 1.2) + 1) if (int(np.floor(p[0])), int(np.floor(p[1]))) in ROOM and not in_drum(*p)]
            if len(P) < 3:
                continue
            face(P, lambda m: np.array([m[0] - cx, 0, m[1] - cz]), low, feet - 1)
            a = [np.degrees(np.arctan2((p[1] - cz) / rz, (p[0] - cx) / rx)) % 360 for p in (P[0], P[-1])]
            r = .62
            trim.arc(np.array([cx, feet - .06, cz]), X * (rx - r), Z * (rz - r), UP, min(a), max(a), 1.3, .24, 'stone', step=1.5)
    for c, a0, a1 in RAILS:                                                                  # the platform's round corners with their low walls
        P = bow(c, 6.0, 6.0, a0, a1, 9)
        face(P, lambda m: np.array([m[0] - c[0], 0, m[1] - c[1]]), FEET, WEST - 1)
        trim.arc(np.array([c[0], WEST + .5, c[1]]), X * 5.65, Z * 5.65, UP, a0, a1, .7, 1.1, 'stone', step=1.2)
        trim.arc(np.array([c[0], WEST + 1.15, c[1]]), X * 5.65, Z * 5.65, UP, a0, a1, .95, .3, 'stone', step=1.2)
    for z in (-176.75, -157.25):
        trim.bar(np.array([390.2, WEST + .5, z]), np.array([393.4, WEST + .5, z]), UP, .7, 1.1, 'stone')
        trim.bar(np.array([390.2, WEST + 1.15, z]), np.array([393.4, WEST + 1.15, z]), UP, .95, .3, 'stone')


def pillars():
    for x, z in ((420, -176), (420, -158)):                                                  # labyrinthPillar02 either side of the pool's end
        gate.pillar((x, z), FEET, 155)
        for a, b in ((0, 0), *kit.FLAT):
            G[x + a, 156, z + b] = TEAL
        G[x, 157, z] = TEAL
        POOL.difference_update({(x + a, z + b) for a in (-1, 0, 1) for b in (-1, 0, 1)})


def drums():
    """the two round towers: their tops are gardens"""
    for (c, rx, rz, a0, a1) in DRUMS:
        cells = {(x, z) for x, z in ROOM if in_drum(x + .5, z + .5)}
        cells = {q for q in cells if (q[1] < MID) == (c[1] < MID)}
        edge = cells - {q for q in cells if all((q[0] + a, q[1] + b) in cells or (q[0] + a, q[1] + b) not in ROOM for a in (-1, 0, 1) for b in (-1, 0, 1))}
        for x, z in cells:
            for y in range(FEET, 168):
                if y > 164 or (x, z) in edge or any((x + a, z + b) in edge for a in (-1, 0, 1) for b in (-1, 0, 1)):
                    G[x, y, z] = SMOOTH
            G[x, 167, z] = MOSS
        P = [p for p in bow(c, rx, rz, a0, a1, 18) if (int(np.floor(p[0])), int(np.floor(p[1]))) in ROOM]
        face(P, lambda m: np.array([m[0] - c[0], 0, m[1] - c[1]]), 150, 167)
        for y, r, wide, high in ((167.1, -.2, 1.9, 1.5), (167.0, -1.7, 1.3, 1.4)):
            a = [np.degrees(np.arctan2((p[1] - c[1]) / rz, (p[0] - c[0]) / rx)) % 360 for p in (P[0], P[-1])]
            trim.arc(np.array([c[0], y, c[1]]), X * (rx + r), Z * (rz + r), UP, min(a), max(a), wide, high, 'stone', step=1.5)
        log['round towers'] += 1


# --- the ways in and out ---

def tunnel(x0, x1, mid, feet, west=0):
    """labyArchway01: an arch five wide through the wall, a stone ring round it"""
    for x in range(x0 - west, x1 + 1):
        inner = x0 <= x
        for z in range(mid - 5, mid + 6):
            s = abs(z - mid)
            for y in range(feet - 2, feet + 9):
                h = y + .5 - feet - 2.8
                r = s if h < 0 else np.hypot(s, h)
                if y < feet:
                    if s < 4 or inner:
                        G[x, y, z] = SMOOTH
                elif s < 3 and y < feet + 4 or y == feet + 4 and s < 2:
                    G.pop((x, y, z), None)
                    CLEAR.add((x, y, z))
                elif y == feet + 4 and s == 2:
                    G[x, y, z] = f'{L}sky_arch_corner[turn={6 if z < mid else 2}]'
                elif r < 4.9 and (h > 0 or s < 5) or inner:
                    G[x, y, z] = SMOOTH
    log['doorways'] += 1


def way_in():
    for x in (388, 389):
        for z in range(-171, -163):
            for y in range(WEST - 3, 163):
                s, h = abs(z + .5 - MID), y + .5 - 158
                if y < (WEST + 1 if x == 388 else WEST):
                    G[x, y, z] = SMOOTH
                elif x == 389 and y == WEST:
                    G[x, y, z] = SLAB
                elif h < 0 or np.hypot(s, h) < 4.1:
                    G.pop((x, y, z), None)
                    CLEAR.add((x, y, z))
    for z in (-173, -162):
        gate.pillar((390, z), WEST, 157)
    # the niche over it with its three round balconies
    for y in range(166, 182):
        for z in range(-171, -163):
            deep = np.sqrt(max(0, 3.8 ** 2 - (z + .5 - MID) ** 2))
            for x in (388, 389):
                if 390 - deep < x + .5:
                    G.pop((x, y, z), None)
                    G.setdefault((387, y, z), SMOOTH)
                    G.setdefault((388, y, z), SMOOTH) if x == 389 and 390 - deep > 388.5 else None
    for y, r in ((164, 4.4), (165, 4.4), (172, 4.6), (180, 4.6)):
        for x, z in disc((390, MID), r - 1.6):
            if x >= 388:
                G[x, y, z] = SMOOTH
        for x, z in disc((390, MID), r - .4):
            if x < 390 and x >= 388:
                G[x, y, z] = SMOOTH
        for k in (0, 1):
            trim.arc(np.array([390, y + .5, MID]), X * (r - .47 - .94 * k), Z * (r - .47 - .94 * k), UP, -90, 90, .96, 1.0, 'stone', step=1.3)
    for x, z in disc((390, MID), 3.4):
        if x >= 388:
            G[x, 173, z] = MOSS
    for i, z in enumerate((-173.4, -160.5)):                                                 # labyPlanterGlass02b on their two brackets
        for y, r in ((164, 1.6), (165, 2.6)):
            for x, q in disc((390, z), r):
                if x >= 390:
                    G.setdefault((x, y, q), SMOOTH)
        hall.hood((390, z), 166, (1, 0), r=2.3, kind=i)


# --- the miniatures ---

def barrel(p, q, out, r, straight, rise, y, half=False):
    """a long glass hood from p to q: round ends, a barrel between; half: against a wall, `out` the way it faces"""
    p, q, n = (np.array([v[0], 0, v[1]], float) for v in (p, q, out))
    t = trim.unit(q - p)
    n = trim.unit(n)
    m = UP * y
    for c, w in ((p, -1), (q, 1)):
        trim.hood(c + m, n if half else -n, t * w, r, straight, rise, 90 if half else 180, mat='steel', rib=.16)
    k = max(1, round(np.linalg.norm(q - p)))
    rows = [(r, 0), (r, straight)] if straight > .05 else [(r, 0)]
    rows += [(v, straight + rise * np.sqrt(max(0, 1 - (v / r) ** 2))) for v in np.linspace(r, 0, 7)[1:]]
    for s in (1,) if half else (1, -1):
        for (a, h0), (b, h1) in zip(rows, rows[1:]):
            u, v = n * a * s + UP * h0, n * b * s + UP * h1
            for i in range(k):
                trim.pane(p + (q - p) * (i + .5) / k + m + (u + v) / 2, t, v - u, np.cross(t, v - u) * (1 if np.cross(t, v - u) @ (n * s + UP) > 0 else -1), np.linalg.norm(q - p) / k, np.linalg.norm(v - u))
        for h in (.05,):
            trim.bar(p + n * r * s + m + UP * h, q + n * r * s + m + UP * h, UP, .28, .22, 'steel')
        for c in (p, q):
            trim.line([c + m + n * a * s + UP * h for a, h in rows], [t] * len(rows), [trim.unit(n * s * max(a, .05) + UP * (.05 + h)) for a, h in rows], .16, .16, 'steel')
    for c, w in ((p, -1), (q, 1)):
        trim.arc(c + m + UP * .05, (n if half else -n) * r, t * w * r, UP, 0, 90 if half else 180, .28, .22, 'steel')
    log['long hoods'] += 1


def displays():
    y = FEET + 1
    a, b = (401.0, -181.5), (408.0, -181.5)
    cells = {(x, z) for x in range(396, 413) for z in range(-186, -177) if np.hypot(x + .5 - min(max(x + .5, a[0]), b[0]), z + .5 + 181.5) < 2.7}
    for x, z in cells:
        out = [(i, j) for i in (1, -1) for j in (1, -1) if (x + i, z) not in cells and (x, z + j) not in cells]
        G[x, FEET, z] = SMOOTH if len(out) != 1 else f"{L}sky_round_corner[facing={ {(1, -1): 'north', (1, 1): 'east', (-1, 1): 'south', (-1, -1): 'west'}[out[0]]}]"
    for x, z in {q for q in cells if all((q[0] + i, q[1] + j) in cells for i in (-1, 0, 1) for j in (-1, 0, 1))}:
        G[x, FEET, z] = MOSS
    barrel(a, b, (0, 1), 2.4, .5, 2.0, y)
    for x, kind in ((400.5, 0), (403.5, 1), (406.5, 2), (409.0, 0)):
        hall.town((np.floor(x) + .5, -181.5), y, kind)
    kit.KEEP.update((x, h, z) for x, z in cells for h in range(y, y + 3))
    for c, r, straight, rise, kinds in (((418.5, -181.5), 2.2, .3, 2.0, ((-.9, 1), (.9, 2))), ((408.5, -130.5), 2.2, 2.6, 2.0, ((-.9, 2), (.9, 0)))):
        round_level(c, 2.6, FEET, SMOOTH)
        kit.lay(disc(c, 1.6), (FEET,), MOSS)
        trim.hood(np.array([c[0], y, c[1]]), X, Z, r, straight, rise, 360, rib=.18)
        trim.arc(np.array([c[0], y + .05, c[1]]), X * r, Z * r, UP, 0, 360, .28, .22, 'steel')
        for d, kind in kinds:
            hall.town((np.floor(c[0] + d) + .5, c[1]), y, kind)
        kit.KEEP.update((x, h, z) for x, z in disc(c, 2.6) for h in range(y, y + 5))
    # the one along the slanted wall
    n = np.array([-1, 0, -1.]) / 2 ** .5
    p, q = np.array([416.0, -128.0]), np.array([411.0, -123.0])
    for x in range(404, 421):
        for z in range(-134, -116):
            u = np.array([x + .5, z + .5])
            t = np.clip((u - p) @ (q - p) / ((q - p) @ (q - p)), 0, 1)
            if (x, z) in ROOM and np.hypot(*(u - p - (q - p) * t)) < 2.5:
                G[x, FEET, z] = MOSS if np.hypot(*(u - p - (q - p) * t)) < 1.5 else SMOOTH
                kit.KEEP.update((x, h, z) for h in range(y, y + 3))
    barrel(p + n[[0, 2]] * .15, q + n[[0, 2]] * .15, n[[0, 2]], 2.3, 0, 2.1, y, half=True)
    for c, kind in (((414.5, -128.5), 1), ((411.5, -125.5), 2)):
        hall.town(c, y, kind)


def hunter():
    """the frame of the round door on the slanted wall at the nook's end, and the hole behind it (its leaf: terr_weeds_70.py)"""
    n, t = np.array([1, 0, -1.]) / 2 ** .5, np.array([1, 0, 1.]) / 2 ** .5
    m = np.array([399.75, 149.65, -121.75])
    m = m + n * ((526 - (m[0] - m[2])) / 2 ** .5 + .12)
    for x in range(394, 410):
        for y in range(FEET, 153):
            for z in range(-131, -114):
                d = np.array([x + .5, y + .5, z + .5]) - m
                if -5 < d @ n < .5 and np.hypot(max(0, abs(d @ t) - .7), max(0, abs(d[1]) - .5)) < 2.62 and d[1] > -2.7:
                    G.pop((x, y, z), None)
                    G[x, FEET - 1, z] = SMOOTH
                    HATCH.add((x, y, z))
    trim.WAITING[:] = [w for w in trim.WAITING if not (w[3].startswith('wall') and abs((w[0] - m) @ n) < 6 and np.hypot((w[0] - m) @ t, w[0][1] - m[1]) < 3.1)]
    trim.arc(m, t * 3.05, UP * 3.05, n, 0, 360, .8, .3, 'stone', step=1.1)
    for k in (-1, 1):
        trim.bar(m + t * k * 4.35 - UP * 2.6, m + t * k * 4.35, n, 1.7, .5, 'stone', step=1.4)
    trim.arc(m, t * 4.35, UP * 4.35, n, 0, 180, 1.7, .5, 'stone', step=1.4)
    log['round doors'] += 1


def big_window():
    """the planted ledge over the nook, behind a pane twenty two high"""
    for x, z in NOOK:
        for y in range(160, 167):
            G[x, y, z] = SMOOTH
        G[x, 166, z] = MOSS
        for y in range(167, ROOF + 1):
            G.pop((x, y, z), None)
        G[x, 185, z] = SMOOTH
        if x - z < 531:
            for y in range(161, 185):
                G[x, y, z] = SMOOTH
        elif x - z < 535:
            G[x, 167, z] = G[x, 168, z] = SMOOTH
            G[x, 169, z] = MOSS
    back = {(x, z) for x, z in grow(NOOK, 1) - ROOM}
    for x, z in back:
        for y in range(160, ROOF + 1):
            G.setdefault((x, y, z), SMOOTH)
    n = np.array([1, 0, -1.]) / 2 ** .5
    line = [(405 + k, -139 + k) for k in range(12)]
    for x, z in line:                                                                       # the wall's own cells, x - z = 544
        for y in range(160, ROOF):
            G.pop((x, y, z), None)
    for k in range(12):
        x, z = 405 + k, -139 + k
        for y in range(160, ROOF):
            m = np.array([x + .5, y + .5, z + .5])
            if 162 <= y < 184 and 1 <= k < 10:
                trim.pane(m, (1, 0, 1), UP, n, 2 ** .5, 1)
            else:
                trim.box(m - n * .0625, (1, 0, 1), UP, n, (2 ** .5 / 2 + .012, .5, .0625), 'wall70', (0, 0, 0, 0, 1, 1))
        trim.box(np.array([x + .5, 160.0625, z + .5]) - n * .354, (1, 0, 1), n, -UP, (2 ** .5 / 2 + .012, .354, .0625), 'wall70', (0, 0, 0, 0, 1, 1))   # the ledge's straight edge from below
    a, b = np.array([406.0, 0, -138.0]), np.array([415.0, 0, -129.0])
    for y in (162.0, 184.0):
        trim.bar(a + UP * y + n * .1, b + UP * y + n * .1, UP, .5, .45, 'steel')
    for p in (a, b):
        trim.bar(p + UP * 162 + n * .1, p + UP * 184 + n * .1, n, .5, .45, 'steel')
    G[405, 178, -132] = LIGHT % 15
    G[410, 176, -127] = LIGHT % 15


# --- SR2's stone arcs and blocks ---

HAND = re.compile('Main Nav/|Cliffs/Arch_A_03_0|Cliffs/labyBlock_Arch_A_03_0|Cliffs/labyBlock_Arch_A_01|halfBldgRound')


def span_in_hall(pts, d, deep):
    """how much of a piece's depth is inside the hall: pts its middle at depth 0, d the way it goes"""
    f = np.linspace(0, deep, max(6, int(deep / .1)) + 1)
    ok = [np.mean([air(p + d * v) for p in pts]) for v in f]
    good = [v for v, o in zip(f, ok) if o >= max(.35, .7 * max(ok))]
    return (min(good), max(good)) if good and max(ok) > .2 else None


def stone_arc(t):
    c, r0, r1, deg = ARCS[t['kind']]
    at, (A, B, C) = np.array(t['at']), np.array(t['m']).T
    mid = at + A * c
    n = np.linalg.norm
    d, deep = B / n(B), 6 * n(B)
    ray = lambda a, r: mid - A * r * np.cos(a) - C * r * np.sin(a)
    rad = np.radians(deg)
    got = span_in_hall([ray(a, (r0 + r1) / 2) for a in np.linspace(.05, .95, 9) * rad], d, deep)
    if got is None or got[1] - got[0] < .1:
        log['stone arcs outside the hall'] += 1
        return
    lo, hi = got
    k = (n(A) + n(C)) / 2
    wide = (r1 - r0) * k
    if wide > 7:
        return
    bands, layers = max(1, int(np.ceil(wide / 1.94))), max(1, int(np.ceil((hi - lo) / 1.9)))
    steps = max(3, round(rad * r1 * k / 1.7))
    angle = np.linspace(0, rad, steps + 1)
    for i in range(bands):
        rr = r0 + (r1 - r0) * (i + .5) / bands
        for a, b in zip(angle, angle[1:]):
            p, q = ray(a, rr), ray(b, rr)
            out = ray((a + b) / 2, rr) - mid
            long = n(q - p) / 2 * (1 + (r1 - r0) / bands / 2 / rr)
            for j in range(layers):
                h = (hi - lo) / layers
                m = (p + q) / 2 + d * (lo + h * (j + .5))
                if not air(m) and not air(m + d * h * .4) and not air(m - d * h * .4):
                    continue
                trim.box(m, q - p, out, d, (long, wide / bands / 2, h / 2), 'stone', (int(a == 0), int(b == angle[-1]), int(i == 0), int(i == bands - 1), int(j == 0), int(j == layers - 1)))
    log['stone arcs'] += 1


def stone_block(t):
    w, h, dp = BLOCKS[t['kind']]
    at, M = np.array(t['at']), np.array(t['m'])
    half = np.abs(M) @ np.array([w, h / 2, dp])
    mid = at + M[:, 1] * h / 2
    big = np.abs(M).max(0) / np.linalg.norm(M, axis=0)
    if big.min() < .97:
        log['slanted stone blocks left out'] += 1
        return
    lo, hi = mid - half, mid + half
    a, b = np.round(lo).astype(int), np.round(hi).astype(int)
    n = 0
    for x in range(a[0], b[0]):
        for y in range(a[1], b[1]):
            for z in range(a[2], b[2]):
                if air((x + .5, y + .5, z + .5)) and (x, y, z) not in CLEAR and (x, y, z) not in G and (x, y, z) not in hall.ROUND_WALL:
                    G[x, y, z] = SMOOTH
                    n += 1
    if n:
        log['stone blocks'] += 1
        return
    k = int(np.argmin(half))                                                                 # flush with the wall: a plate on it
    e = np.eye(3)
    got = span_in_hall([mid + e[(k + 1) % 3] * half[(k + 1) % 3] * u + e[(k + 2) % 3] * half[(k + 2) % 3] * v - e[k] * half[k] for u in (-.6, 0, .6) for v in (-.6, 0, .6)], e[k], 2 * half[k])
    if got is None or not .1 < got[1] - got[0] < 1:
        return
    u, v = (k + 1) % 3, (k + 2) % 3
    nu, nv = (max(1, int(np.ceil(2 * half[q] / 1.9))) for q in (u, v))
    for i in range(nu):
        for j in range(nv):
            m = mid.copy()
            m[k] = lo[k] + sum(got) / 2
            m[u] += half[u] * ((2 * i + 1) / nu - 1)
            m[v] += half[v] * ((2 * j + 1) / nv - 1)
            trim.box(m, e[u], e[v], e[k], (half[u] / nu + (.015 if nu > 1 else 0), half[v] / nv + (.015 if nv > 1 else 0), (got[1] - got[0]) / 2), 'stone', (int(i == 0), int(i == nu - 1), int(j == 0), int(j == nv - 1), 1, 1))
    log['stone plates'] += 1


def stones():
    for t in STONES:
        if not HAND.search(t['path']) and t['kind'] not in ARCS and not t['green']:
            stone_block(t)
    for x in range(422, 435):                                                               # the planted shelf on the north wall
        for z in range(-191, -187):
            for y, v in ((167, SMOOTH), (168, SMOOTH), (169, MOSS)):
                G[x, y, z] = v
    for t in STONES:
        if not HAND.search(t['path']) and t['kind'] in ARCS and not t['green']:
            stone_arc(t)


# --- trims, windows, lamps, plants ---

def trims():
    for t in TRIMS:
        path, at = t['path'], np.array(t['at'], float)
        a, b = trim.ends(t) if not t['kind'].startswith('archCurved') else (at, at)
        m = (a + b) / 2
        if re.search('Vista|Miniature|Planters|Window|labyLamp|Constructs', path) or not any(air(v + UP * .3 + np.array([i, 0, j])) for v in (a, b, m) for i in (-.5, 0, .5) for j in (-.5, 0, .5)):
            continue
        if 428 < m[0] < 449 and abs(m[2] - MID) < 6.5 and m[1] < 157:
            log['trims of the ramp, which is steps here'] += 1
            continue
        t = dict(t)
        d = a[0] + a[2] - 287.95, b[0] + b[2] - 287.95
        if m[2] > -136 and min(d) > 0 and max(d) < 1.2:                                     # flat on the slanted wall, which stands a little further in than SR2's
            t['at'] = at = at - np.array([1, 0, 1.]) * max(d) / 2
        level = abs(np.array(t['m'])[1, 1]) > .9 * np.linalg.norm(np.array(t['m'])[:, 1])
        if level and at[1] < 146:
            continue                                                                         # patterns at the bottom of the pool
        if level:                                                                            # a line in the floor: only its top shows
            kind = trim.KINDS.get(t['kind']) or trim.BOXES.get(t['kind'])
            tall = np.linalg.norm(np.array(t['m'])[:, 1]) * kind[-1] if kind else 0
            if at[1] < 148 and at[0] < 430:
                if any(np.hypot(at[0] - c[0], at[2] - c[1]) < 1 for c in POOL_RINGS):
                    log['trims under the kerbs'] += 1
                t['at'] = [at[0], FEET + (.09 if t['kind'].startswith('box') else .12) - tall, at[2]]
        trim.sr2(t)
        log['trims of SR2'] += 1


WALLS = (((390, -157), (0, -1)), ((409, -148), (1, 0)), ((435, -143), (0, -1)), ((450, -151), (-1, 0)), ((420, -132), (-1, -1)), ((446, -145), (-.7, -.7)))


def windows():
    for p in parts(r'labyrinthWindow01b?_LOD00', lambda p: 'Steel' in p['material']):
        m, s = np.array(p['mid']), p['size']
        if in_drum(m[0], m[2]) or 434 < m[0] < 444 and m[1] < 166:
            c = min((c for c, *_ in DRUMS), key=lambda c: abs(c[1] - m[2]))
            rx, rz = 14.5, 12.4
            a = np.arctan2((m[2] - c[1]) / rz, (m[0] - c[0]) / rx)
            foot = np.array([c[0] + rx * np.cos(a), m[1], c[1] + rz * np.sin(a)])
            n = trim.unit([np.cos(a) / rx, 0, np.sin(a) / rz])
        else:
            (wx, wz), d = min(WALLS, key=lambda w: abs((m[0] - w[0][0]) * w[1][0] + (m[2] - w[0][1]) * w[1][1]) + (0 if abs(w[1][0]) != 1 or abs(m[2] - w[0][1]) < 9 else 9) + (0 if abs(w[1][1]) != 1 or w[1][0] or abs(m[0] - w[0][0]) < 9 else 9))
            n = trim.unit([d[0], 0, d[1]])
            foot = m - n * ((m[0] - wx) * n[0] + (m[2] - wz) * n[2])
        t = np.cross(UP, n)
        w, h = 1.05, s[1] / 2
        c = foot + n * .1
        trim.arc(c + UP * (h - w), t * (w - .2), UP * (w - .2), n, 0, 180, .4, .36, 'steel', step=.8)
        for k in (-1, 1):
            trim.bar(c + t * k * (w - .2) - UP * h, c + t * k * (w - .2) + UP * (h - w), n, .4, .36, 'steel', step=1.4)
        trim.bar(c - t * w - UP * h, c + t * w - UP * h, n, .4, .4, 'steel')
        trim.bar(c - UP * h, c + UP * h, n, .16, .2, 'steel', step=1.4)
        for a in np.arange(-h + .9, h - w, 1.2):
            trim.bar(c - t * .8 + UP * a, c + t * .8 + UP * a, n, .14, .16, 'steel')
        log['windows'] += 1


def lamps():
    for p in parts('labyLampWall04.*|mesh_labyLampWall04.*') or []:
        log['wall lamps in the list'] += 1
    for (x, y, z), way in (((390, 171, -161), 'east'), ((390, 171, -174), 'east'), ((390, 159, -160), 'east'), ((390, 159, -175), 'east')):
        for a in (-1, 0, 1):
            for b in (-1, 0, 1):
                G.pop((x, y + a, z + b), None)
        terr.ring(3, (x, y, z), way, over=True)
        trim.plate(np.array([x + .06, y + .5, z + .5]), Z, UP, X, 1.5, 1.5, .1, 'lamp')
        G[x, y, z] = LIGHT % 14
    for x, z in ((439, -152), (439, -182), (435, -148), (435, -187), (443, -154), (443, -180)):
        q = min((q for q in ROOM if not in_drum(q[0] + .5, q[1] + .5)), key=lambda q: abs(q[0] - x) + abs(q[1] - z))
        HUNG.append((x, z) if not in_drum(x + .5, z + .5) else q)
    for z, side in ((-174, 'west'), (-161, 'west')):
        if G.get((450, 156, z)) == SMOOTH:
            G[449, 156, z] = f'{L}capsule_lamp[facing={side}]'


def glow():
    for y in (154, 166, 178, 187):
        for x, z in ROOM:
            if x % 7 == 0 and z % 7 == 0 and (x, y, z) not in G and air((x + .5, y + .5, z + .5)):
                G[x, y, z] = LIGHT % 15


HUNG = []


def plants():
    for p in parts(r'mesh_labyPottery0\d(B)?', lambda p: 'Mini' not in p['path']):
        x, z = int(np.floor(p['mid'][0])), int(np.floor(p['mid'][2]))
        if air((x + .5, p['lo'][1] + 1, z + .5)):
            kit.pot(POT[p['mesh'][-2:].strip('B') if p['mesh'][-1] != 'B' else p['mesh'][-3:-1]], (x, int(round(p['lo'][1])), z), 'blue')
    for p in parts(r'FieldsTree0\d(_0)?', lambda p: 'Mini' not in p['path'] and p['size'][1] > 3):
        x, z = int(np.floor(p['mid'][0])), int(np.floor(p['mid'][2]))
        trees.cypress((x, int(round(p['lo'][1] + .4)), z), min(13, max(4, round(p['size'][1] - .5))), min(3.4, p['size'][0]), p['size'])
    for x, z in ((404, -132), (408, -128), (401, -131)):
        trees.cypress((x, 170, z), 8, 2.6)
    for p in parts(r'fieldsBush0\d(_0)?(_LOD0)?', lambda p: 'Mini' not in p['path']):
        kit.bush((int(np.floor(p['mid'][0])), int(round(p['lo'][1] + .4)), int(np.floor(p['mid'][2]))), max(p['size'][0], p['size'][2]))
    for x, y, z in sorted(p for p, v in G.items() if v == MOSS):
        p = (x, y + 1, z)
        if p in G or p in kit.KEEP:
            continue
        v = random.random()
        if v < .55:
            G[p] = POPPY if v < .05 else 'mcslime:ss_pink_tuft' if v < .09 else TUFT
        elif v > .985:
            G[p] = TEAL
    for p in parts(r'decoFieldsVines(Thin)?\d\d[BC]?(_\w*)?', lambda p: 'Mini' not in p['path']):
        if p['size'][1] > 1.2:
            wide = max(p['size'][0], p['size'][2])
            kit.drape('blue_ivy' if 'Purple' in p['material'] else 'ivy', int(np.floor(p['mid'][0])), int(round(p['hi'][1])), int(np.floor(p['mid'][2])), round(p['size'][1]) + 1, 1.4 if 'Thin' in p['mesh'] else max(2.0, wide * .9))
    for p in parts(r'decoFieldsRock0[67].*', lambda p: 'Mini' not in p['path'] and p['size'][0] > .9):
        if air(p['mid']):
            kit.boulder('pebbles', (int(np.floor(p['mid'][0])), round(p['lo'][1]), int(np.floor(p['mid'][2]))), 1)


def build():
    random.seed(15)
    kit.measured(NAME)
    built = hall.built('terr_hall')
    walls()
    roof()
    floors()
    drums()
    edges()
    kerbs()
    pillars()
    way_in()
    hunter()
    tunnel(450, 451, -167, EAST, west=0)
    big_window()
    displays()
    CLEAR.update((x, y, z) for x in range(426, 450) for z in range(-171, -163) for y in range(int(np.ceil(ramp(x))) + 1, int(np.ceil(ramp(x))) + 5))
    kit.KEEP.update(CLEAR)
    hall.ROUND_WALL.update(HATCH)
    stones()
    wall.tidy_seams()
    trims()
    windows()
    lamps()
    for p in [p for p in G if p in built]:
        del G[p]
    held = trim.place(G)
    G.update(held)
    log['cells of trims and panes'] = len(held)
    glow()
    for x, z in HUNG:
        y = next((h for h in range(163, 170) if (x, h, z) in G), None)
        if y:
            gate.lamp(x, z, y, y - 5)
    for x, z in ROOM:                                                                        # slits between a terrace and the round walls beside it
        t = terrace(x, z)
        if t and x > 423 and not in_drum(x + .5, z + .5) and not -172 <= z <= -163:
            for y in range(FEET, t):
                if (x, y, z) not in G and (x, y, z) not in CLEAR:
                    G[x, y, z] = MOSS if y == t - 1 else SMOOTH
    while kit.bumps():
        for p in kit.bumps():
            del G[p]
    while holes := walk()[1]:                                                               # narrow slits one could fall into and not leave
        for x, y, z in holes:
            G[x, int(y), z] = SMOOTH
            log['slits filled'] += 1
    plants()
    for p in [p for p in G if p in built]:
        del G[p]


def walk():
    keep = dict(G)
    for p in [p for p, v in G.items() if v == WATER]:                                        # one swims: the water's top is a floor here
        G[p] = SMOOTH
    out = kit.reach((388, WEST + 1, -167))
    G.clear()
    G.update(keep)
    return out


def lists():
    return {
        'sr2_cell': 'zoneLabyrinthTerrarium_FoyerGazebo/cellTerrarium_MiniatureMuseum',
        'build_note': 'scripts/sr2/terr_museum_70.py：平面照 SR2 模型量，牆上和屋頂下的石弧由 terr_museum_stones.json 自動擺。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'西': '接第 4 棟知識大廳的兩層大拱：x 388、z -171..-164、腳高 151。',
                   '東': '拱門接第 6 棟前廳走廊：x 451、z -169..-165、腳高 155。',
                   '南': 'Hunter 的圓門在 45 度斜牆上（中心約 (402,149,-124)），通往第 9 棟雜草通道。牆上有圓洞，門板另外放（terr_hunter_door）。'},
        'mechs': [
            {'kind': 'main_beam（主光束的發射器，SR2 會從水池升起來）', 'sr2_node': 'MainEnergyBeamPuzzle', 'at': (413, FEET, -167), 'note': '水池中間的金色圓台。升起後的高度約 y 168，光往東射到涼亭 (538,167)。'},
            {'kind': 'beam_vent（光束穿過東牆的洞）', 'sr2_node': 'Constructs/labyLightPuzzleVent', 'at': (450, 174, -167), 'note': '另一個在 (450,168,-167)。牆先沒有開洞。'},
            {'kind': 'beam_door（光束門）', 'sr2_node': 'FoyerHallway', 'at': (450, EAST, -167), 'cells': 'x 450、z -169..-165、y 155..159'},
            {'kind': 'hunter_door（Hunter 雕像餵滿後開的圓門）', 'sr2_node': 'Hunter Statue', 'at': (401, FEET, -124), 'structure': 'terr_hunter_door', 'note': '門在 45 度斜牆上，門板是另一個建築檔，看第 9 棟的 mechs。'}]}


def check():
    print('in the way:', [(p, G[p][:40]) for p in sorted(CLEAR) if p in G and not any(w in G[p] for w in (*kit.THROUGH, 'brass_ring', 'light['))][:12])
    loose = kit.pieces()
    print('loose pieces', len(loose), [(n, p, G[p][:44]) for n, p in loose[:14]])
    b = kit.bumps()
    print('single blocks that stick out', len(b), [(p, G[p][-20:]) for p in b[:24]])
    try:
        kit.stands()
    except AssertionError as e:
        print('stands:', e)
    seen, lost = walk()
    print('from the hall one can walk to', len(seen), 'and not back from', len(lost), sorted(lost)[:8], 'as far as the hallway:', any(p[0] > 450 for p in seen), 'the Hunter door:', any(p[0] - p[2] < 530 for p in seen))


def main():
    build()
    trees.swap(NAME, lists()['mechs'])
    print(dict(log))
    check()
    kit.write(NAME, lists())
    trim.write()


if __name__ == '__main__':
    main()
