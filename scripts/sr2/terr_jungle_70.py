"""Terrarium 12, the jungle building's ground floor (SR2 zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_JungleRoom_Building, cellTerrarium_JungleSwitchesDoors)
at 70%: from the hallway of secrets a slanted hall with two caged trees whose stone boughs carry the bright ceiling, and behind it a round room that opens
into a square one. Four bronze gates and an open arch lead out, a fifth gate stands between the two rooms.

The tower on its roof (y 154 and up) is a building of its own. The slanted walls run five cells east for every four north, so that their parts repeat.

Run from the root of the repo, after building 11: python -I scripts/sr2/terr_jungle_70.py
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
import terr_secrets_70 as sec
import terr_trees as trees
import terr_wall_70 as wall
from dream_kit import G, LOG_ as log, MOSS, SMOOTH
from terr_gate_70 import CLEAR
from terr_gazebo_70 import LIGHT, SLAB
from terr_hall_70 import TUFT, X, Z
from terr_wall_70 import UP

NAME = 'terr_jungle'
FEET, CEIL, SKY, DECK = 144, 152, 153.62, 153                                                # the floor, the round room's ceiling, the hall's bright ceiling, the terrace on the roof
N41 = 41 ** .5
U, V = np.array([5, 0, -4]) / N41, np.array([4, 0, 5]) / N41                                 # along the hall to the north-east, across it to the south-east
V0, V1, THICK = 220.1, 234.8, 1.5                                                            # its two walls, how thick they are
STEP = N41 / 4
C2, R2 = np.array([431.5, 0, -58.5]), 7.2                                                    # the round room
C3, R3 = np.array([434.0, 0, -51.0]), 4.2                                                    # the round bay with the curved pane
CORNER, RC = np.array([403.0, 0, -28.0]), 4.8                                                # the round corner beside the entry
QX, QZ0, QZ1 = 448, -60, -47                                                                 # the square room's east, north and south
TREES = ((412.5, -38.5), (420.5, -44.5))
HALF, SPRING = 2.12, 146.4                                                                   # a doorway: half its width, where its round top begins
LEAF = 'mcslime:rf_cypress_leaves[crown=round,tone=%d]'                                       # leaves with blades: 1 blue to 8 green
# SR2's vines that lie flat under the bright ceiling (decoFieldsVines, 33 of them): {z: runs of x they cover}
VINES = {-55: ((422, 423),), -54: ((421, 424),), -53: ((421, 423),), -51: ((423, 424),), -50: ((419, 421), (423, 425)), -49: ((415, 417), (419, 425)), -48:
         ((415, 417), (419, 425)), -47: ((416, 422), (430, 430)), -46: ((414, 414), (417, 422), (430, 431)), -45: ((411, 412), (414, 414), (418, 423), (429,
         430)), -44: ((409, 412), (414, 415), (418, 424)), -43: ((408, 415), (418, 420)), -42: ((409, 415), (419, 421)), -41: ((409, 415), (418, 418), (420,
         422)), -40: ((407, 418), (421, 422), (424, 424)), -39: ((407, 414), (417, 417), (420, 421)), -38: ((409, 413), (417, 417)), -37: ((410, 413), (417,
         417), (420, 420)), -36: ((406, 413),), -35: ((406, 410), (412, 412)), -34: ((406, 409),), -33: ((408, 409),), -30: ((408, 411),), -29: ((409, 410),),
         -28: ((409, 409),)}
# and those that hang down over the mouldings: x, z, how wide, how far down
HANGING = ((409.0, -28.5, 1, 149.2), (418.1, -34.4, 1, 149.2), (419.2, -35.7, 1, 150.4), (420.1, -36.1, 1, 150.2), (426.1, -40.8, 2, 147.3), (429.9, -43.7, 2, 149.3), (430.9, -45.0, 1, 149.2),
           (411.5, -29.0, 2, 150.1), (423.6, -54.2, 1, 149.6), (416.6, -52.4, 2, 149.8))
AIR = sec.AIR
AIR.clear()


def ray(a):
    return np.array([np.cos(a), 0, np.sin(a)])


def at(u, v, y=0.0):
    return U * u + V * v + UP * y


def far(x, z, c):
    return np.hypot(x - c[0], z - c[2])


def hall_(x, z):
    v = (4 * x + 5 * z) / N41
    return max(V0 - v, v - V1, 402 - x, z + 27, RC - far(x, z, CORNER) if x > 403 else 0 - 9, z + 33 if x < 403 else -9, R2 + 1.0 - far(x, z, C2), R3 + .8 - far(x, z, C3), (5 * x - 4 * z) / N41 - 367.6)


def entry(x, z):
    return max(393 - x, x - 404, -40 - z, z + 33)


def room(x, z):
    square = max(432 - x, x - QX, QZ0 - z, z - QZ1, 3.8 - np.hypot(x - 449, z + 61), 3.2 - np.hypot(x - 449, z + 46))
    return min(far(x, z, C2) - R2, max(far(x, z, C3) - R3, z - QZ1), square)


def inside(x, z):
    """how far that point is outside the rooms (below 0: inside)"""
    return min(hall_(x, z), entry(x, z), room(x, z))


# the doorways: name, middle of the way through, the direction out, how deep the wall is there
B_AT = at((418.2 * 5 + 33.1 * 4) / N41, V1 + THICK / 2)
ARCH_AT = at((414.6 * 5 + 49.8 * 4) / N41, V0 - THICK / 2)
DOORS = {
    'A': (C2 + np.array([.6, 0, -.8]) * (R2 + .58), np.array([.6, 0, -.8]), 2.0),
    'B': (B_AT, V, THICK),
    'C': (np.array([440.0, 0, -46.0]), Z, 2.0),
    'D': (np.array([449.0, 0, -52.0]), X, 2.0),
    'E': (C2 + np.array([-1, 0, 1]) / 2 ** .5 * (R2 + .5), np.array([-1, 0, 1]) / 2 ** .5, 2.4),
    'arch': (ARCH_AT, -V, THICK)}


def in_door(p, y, more=0.0):
    """whether that point is in a doorway"""
    for m, n, deep in DOORS.values():
        d = np.array([p[0] - m[0], 0, p[2] - m[2]])
        s = abs(d @ np.cross(UP, n))
        if abs(d @ n) < deep / 2 + .25 and np.hypot(s, max(0, y - SPRING)) < HALF + more:
            return True
    return False


# the round windows of the entry's north wall (cells) and of the hall (along u); the long ones in the south-east wall: middle, half the straight part
ROUND_Z = (395.5, 399.5)
ROUND_U = tuple((x * 5 - z * 4) / N41 for x, z in ((406.9, -44.2), (410.35, -46.95), (418.35, -53.35), (421.4, -55.8)))
LONG_U = (((413.2 * 5 + 29.1 * 4) / N41, 1.0), ((425.9 * 5 + 39.5 * 4) / N41, 4.4))
RW, YW = 1.3, 146.4
CURVES = ((C2, R2, 193, 252), (C3, R3, 103, 168))                                            # the bent panes: middle, radius, from and to (degrees)


def window(p, y):
    """how far that point is outside a window of the slanted walls or a bent pane (below 0: in it)"""
    u, v = p @ U, p @ V
    out = 9.0
    if v < V0 + .5 and p[0] > 402:
        out = min(np.hypot(u - w, y - YW) - RW for w in ROUND_U)
    elif v > V1 - .5 and p[2] > -47.5 and p[0] < 434 and far(p[0], p[2], C3) > R3 + 1:
        out = min(np.hypot(max(0, abs(u - w) - h), y - YW) - 1.5 for w, h in LONG_U)
    for c, r, a0, a1 in CURVES:
        a = np.degrees(np.arctan2(p[2] - c[2], p[0] - c[0])) % 360
        if abs(far(p[0], p[2], c) - r - .5) < .95 and (c is not C3 or p[0] < 434):
            out = min(out, max(np.radians(max(a0 - a, a - a1)) * r, 145.1 - y, y - 149.0))
    return out


def grow(x, z):
    """the nine places of a cell that count"""
    return [(x + i, z + j) for i in (.05, .5, .95) for j in (.05, .5, .95)]


def shell():
    cells = {}
    for x in range(393, 452):
        for z in range(-70, -24):
            d = [inside(*q) for q in grow(x, z)]
            if min(d) < 3.2:
                cells[x, z] = min(d), max(d)
    square = lambda x, z: x < 403 or x >= 436 and z > -63                                    # walls in line with the cells: two blocks, not a slanted face
    for (x, z), (lo, hi) in cells.items():
        tall = min(hall_(*q) for q in grow(x, z)) < .1 or min(entry(*q) for q in grow(x, z)) < .1
        deep = 2.4 if square(x, z) else THICK
        if x >= 436 and z >= -62:                                                            # the square room's outside is square too
            deep = 99 if x < 450 and z < -45 else -1
        if lo < .04 or hi <= deep:
            for y in range(140, FEET):
                G[x, y, z] = SMOOTH
        if lo < .04:
            AIR.update((x, y, z) for y in range(FEET, 154 if tall else CEIL))
            if tall:
                if hi <= deep:
                    G[x, 154, z] = SMOOTH
            else:
                G[x, CEIL, z] = SMOOTH
        elif hi <= deep:
            for y in range(FEET, 154 if x < 434 else DECK):
                G[x, y, z] = SMOOTH
            if tall or hall_(x + .5, z + .5) < 2 and x < 432 or x < 403:
                G[x, 154, z] = SMOOTH
    sec.fill(393, 403, FEET, 154, -33, -29)
    for (x, y, z) in list(G):
        if y >= FEET and (in_way(x, y, z) or y < 150 and min(window(np.array([a, 0, b]), h) for a, b in grow(x, z) for h in (y + .02, y + .98)) < .1):
            G.pop((x, y, z))
            AIR.add((x, y, z))


def in_way(x, y, z):
    return any(in_door(np.array([a, 0, b]), h, -.01) for a, b in grow(x, z) for h in (y + .02, y + .98))


def cut(mid, t, out, w, h, hole, mat='wall70', least=.3):
    """a piece of wall, without what lies in a hole; the frames cover its rough edge"""
    P = [mid + t * w * i + UP * h * j for i in (-.5, 0, .5) for j in (-.5, 0, .5)]
    d = [hole(p) for p in P]
    if min(d) > 0:
        trim.box(mid, t, UP, out, (w / 2, h / 2, .0625), mat, (0, 0, 0, 0, 0, 1))
    elif max(d) > .02:
        if max(w, h) > 2 * least:
            for i in (-.25, .25):
                for j in (-.25, .25):
                    cut(mid + t * w * i + UP * h * j, t, out, w / 2, h / 2, hole, mat, least)
        elif d[4] > .1:
            trim.box(mid, t, UP, out, (w / 2, h / 2, .0625), mat, (0, 0, 0, 0, 0, 1))


def hole(p):
    q = np.array([p[0], 0, p[2]])
    return min(window(q, p[1]), .0 if in_door(q, p[1], .05) else 1.0)


def flat(v, u0, u1, out, y0, y1):
    """the face of a slanted wall"""
    for i in range(int(np.floor(u0 / STEP)), int(np.ceil(u1 / STEP))):
        m = at((i + .5) * STEP, v) - out * .0625
        if inside(*(m + out * .4)[[0, 2]]) < .1 if (out @ V > 0) == (v < 230) else m[0] > 402.6:
            for y in range(y0, y1):
                cut(m + UP * (y + .5), U, out, STEP, 1.0, hole)


def round_face(c, r, a0, a1, out, y0, y1, n, where=lambda p: True):
    side = 2 * r * np.tan(np.pi / n)
    for i in range(n):
        a = (i + .5) * 360 / n
        if not a0 <= a <= a1:
            continue
        d = ray(np.radians(a))
        m = c + d * (r - out * .0625)
        if where(c + d * r):
            for y in range(y0, y1):
                cut(m + UP * (y + .5), np.cross(UP, d), d * out, side, 1.0, hole)


def faces():
    flat(V0, 339.4, 367.5, V, FEET, 154)
    flat(V0 - THICK, 339.0, 366.0, -V, 142, 155)
    flat(V1, 335.0, 367.5, -V, FEET, 154)
    flat(V1 + THICK, 335.0, 368.5, V, 142, 155)
    round_face(C2, R2, 0, 360, -1, FEET, CEIL, 24, lambda p: not (p[0] > 432 and QZ0 < p[2]) and far(p[0], p[2], C3) > R3 - .1)
    round_face(C2, R2 + 1.0, 60, 195, 1, FEET, 154, 24, lambda p: hall_(*(p + (p - C2) * .03)[[0, 2]]) < .1)
    round_face(C2, R2 + THICK, 195, 338, 1, 142, DECK, 24)
    round_face(C3, R3, 95, 200, -1, FEET, CEIL, 16, lambda p: far(p[0], p[2], C2) > R2 - .1 and p[0] < 434)
    round_face(C3, R3 + .8, 95, 200, 1, FEET, 154, 16, lambda p: hall_(*(p + (p - C3) * .05)[[0, 2]]) < .1)
    round_face(CORNER, RC, 270, 360, 1, FEET, 154, 16)
    round_face(np.array([449.0, 0, -61.0]), 3.8, 90, 180, 1, FEET, CEIL, 16, lambda p: p[0] < 448.2 and p[2] > -60.2)
    round_face(np.array([449.0, 0, -46.0]), 3.2, 180, 270, 1, FEET, CEIL, 16, lambda p: p[0] < 448.2 and p[2] < -46.8)


def arches():
    """each doorway's round lining, and the stone band round it on both sides"""
    for name, (m, n, deep) in DOORS.items():
        t = np.cross(UP, n)
        A = np.linspace(0, np.pi, 9)
        k = max(1, int(np.ceil(deep / 1.55)))
        for i in range(k):
            o = n * (deep * ((i + .5) / k - .5))
            for a, b in zip(A, A[1:]):
                p, q = (m + o + UP * (SPRING + HALF * np.sin(v)) + t * HALF * np.cos(v) for v in (a, b))
                d = trim.unit(m + o + UP * SPRING - (p + q) / 2)
                trim.box((p + q) / 2 - d * .0625, n, trim.unit(q - p), d, (deep / k / 2, np.linalg.norm(q - p) / 2 + .012, .0625), 'wall60', (0, 0, 0, 0, 0, 1))
            for s in (-1, 1):
                for y0, y1 in ((144, 145.2), (145.2, SPRING)):
                    trim.box(m + o + t * s * (HALF + .0625) + UP * (y0 + y1) / 2, n, UP, -t * s, (deep / k / 2, (y1 - y0) / 2, .0625), 'wall60', (0, 0, 0, 0, 0, 1))
        for out in (-1, 1):
            f = m + n * out * (deep / 2 + .1)
            trim.arc(f + UP * SPRING, t * (HALF + .46), UP * (HALF + .46), n * out, 0, 180, .92, .32, 'stone', step=1.4)
            for s in (-1, 1):
                for y0, y1, w, h in ((144, 144.6, 1.2, .6), (144.6, SPRING - .3, .92, .32), (SPRING - .3, SPRING + .2, 1.1, .5)):
                    trim.box(f + t * s * (HALF + .5) + UP * (y0 + y1) / 2, t, UP, n * out, (w / 2, (y1 - y0) / 2, h / 2), 'stone', (1, 1, 1, 1, 0, 1))


def ringed(m, out, half=0.0, r=RW, t=U):
    """a round or long window: the broad stone band, the bronze ring in it"""
    for rr, wide, deep, mat in ((r + .42, .84, .26, 'stone'), (r - .02, .2, .4, 'steel')):
        o = m + out * deep / 2
        if not half:
            trim.arc(o, t * rr, UP * rr, out, 0, 360, wide, deep, mat, step=.65)
            continue
        for s in (-1, 1):
            trim.arc(o + t * s * half, UP * rr, t * s * rr, out, 0, 180, wide, deep, mat, step=.7)
            trim.bar(o - t * half + UP * s * rr, o + t * half + UP * s * rr, out, wide, deep, mat, step=1.5)


def windows():
    for x in ROUND_Z:                                                                        # those of the entry stand square: three cells by three
        sec.dig(int(x - 1.5), int(x + .5), 145, 147, -42, -41)
        m = np.array([x, 146.5, -40.0])
        ringed(m, Z, r=1.32, t=X)
        ringed(m - Z * 2, -Z, r=1.32, t=X)
        for i in (-1, 0, 1):
            for j in (-1, 0, 1):
                trim.pane(m + X * i + UP * j - Z * 1.0, X, UP, Z, 1, 1)
    for u in ROUND_U:
        for v, o in ((V0, V), (V0 - THICK, -V)):
            ringed(at(u, v, YW), o)
        for i in (-.7, .7):
            for j in (-.7, .7):
                trim.pane(at(u + i, V0 - THICK / 2, YW + j), U, UP, V, 1.4, 1.4)
    for u, h in LONG_U:
        for v, o in ((V1, -V), (V1 + THICK, V)):
            ringed(at(u, v, YW), o, h, 1.5)
        n = int(np.ceil((h + 1.5) * 2 / 1.6))
        w = (h + 1.5) * 2 / n
        for i in range(n):
            for j in (-.75, .75):
                trim.pane(at(u + (i + .5 - n / 2) * w, V1 + THICK / 2, YW + j), U, UP, V, w, 1.5)
    for c, r, a0, a1 in CURVES:                                                              # the bent panes, a stone sill and bronze bars above and below
        n = 24 if r > 5 else 16
        rr = r + .45
        side = 2 * rr * np.tan(np.pi / n)
        for i in range(n):
            a = (i + .5) * 360 / n
            if a0 - 8 < a < a1 + 8:
                d = ray(np.radians(a))
                for y in (146.1, 148.05):
                    trim.pane(c + d * rr + UP * y, np.cross(UP, d), UP, d, side, 1.95)
        for y, wide, high, mat in ((145.05, 1.7, .3, 'stone'), (149.05, 1.7, .3, 'stone'), (145.32, .34, .24, 'steel'), (148.78, .34, .24, 'steel')):
            trim.arc(c + UP * y, X * rr, Z * rr, UP, a0, a1, wide, high, mat, step=1.3)
        for a in (a0, a1):
            d = ray(np.radians(a))
            trim.bar(c + d * rr + UP * 145.2, c + d * rr + UP * 148.9, d, .5, 1.6, 'stone', step=1.5)
    sec.dig(440, 444, 145, 148, -62, -61)                                                    # the square one in the north
    for i in range(5):
        for y in range(145, 149):
            trim.pane(np.array([440.5 + i, y + .5, -61.0]), X, UP, Z, 1, 1)
    for z, o in ((-60.0, Z), (-62.0, -Z)):
        for y in (144.82, 149.18):
            trim.bar(np.array([439.6, y, z]), np.array([445.4, y, z]), o, .42, .5, 'steel', step=1.5)
        for x in (439.8, 445.2):
            trim.bar(np.array([x, 145.0, z]), np.array([x, 149.0, z]), o, .42, .5, 'steel', step=1.35)


def bands():
    """the stone ledges along the walls, the bronze frame of the bright ceiling"""
    long = lambda v, s, u0, u1, y, wide, high, mat: trim.bar(at(u0, v + s * wide / 2, y), at(u1, v + s * wide / 2, y), UP, wide, high, mat, step=STEP)
    for v, s, u0, u1 in ((V0, 1, 342.6, 363.5), (V1, -1, 336.4, 366.0)):
        long(v, s, u0, u1, 150.2, .7, .9, 'stone')
        long(v, s, u0, u1, 151.3, .4, .5, 'stone')
        long(v, s, u0, u1, 153.2, .6, .7, 'stone')
        long(v, s, u0 + .4, u1 - .4, 152.72, .34, .3, 'steel')
        if s > 0:
            long(v, s, u0, u1, 144.2, .6, .5, 'stone')
    for z, s, x1 in ((-40.0, 1, 402.4), (-33.0, -1, 403.0)):
        for y, wide, high, mat in ((150.2, .7, .9, 'stone'), (153.2, .6, .7, 'stone'), (152.72, .34, .3, 'steel'), (144.2, .6, .5, 'stone')):
            trim.bar(np.array([393.0, y, z + s * wide / 2]), np.array([x1, y, z + s * wide / 2]), UP, wide, high, mat, step=1.6)
    for y, wide, high, mat in ((150.2, .7, .9, 'stone'), (153.2, .6, .7, 'stone'), (152.72, .34, .3, 'steel')):
        r = RC + wide / 2
        trim.arc(CORNER + UP * y, X * r, Z * r, UP, 270, 360, wide, high, mat, step=1.3)
        r = R2 + 1.0 + wide / 2
        trim.arc(C2 + UP * y, X * r, Z * r, UP, 100, 178, wide, high, mat, step=1.4)
    for c, r, a0, a1 in ((np.array([389.5, 153.35, -36.5]), 11.2, -19, 19), (np.array([407.6, 153.35, -48.6]), 10.6, -16, 34), (np.array([428.5, 153.35, -37.0]), 10.6, 160, 214)):
        trim.arc(c, X * r, Z * r, UP, a0, a1, .45, .5, 'steel', step=1.5)                    # the bent bars across the ceiling
    for x in range(393, 436):                                                                # the ceiling itself
        for z in range(-60, -27):
            if min(hall_(x + .5, z + .5), entry(x + .5, z + .5)) < .35:
                trim.box(np.array([x + .5, SKY + .3, z + .5]), X, Z, -UP, (.5, .5, .04), 'lamp', (0, 0, 0, 0, 1, 1))


def drum(p, r, y0, y1):
    for k in range(4):
        d = ray(k * np.pi / 4)
        trim.box(p + UP * (y0 + y1) / 2, d, np.cross(UP, d), UP, (r * .924, r * .383, (y1 - y0) / 2), 'stone', (1, 1, 1, 1, 1, 1))


def tree(x, z, arms, bush):
    """ruinPlanter03 with its cage and the stone tree on it; the one by the way in holds flowers only"""
    p = np.array([x, 0, z])
    for r, y0, y1, wide in ((2.75, 143.9, 144.25, .62), (1.9, 143.9, 145.0, .5)):
        trim.arc(p + UP * (y0 + y1) / 2, X * r, Z * r, UP, 0, 360, wide, y1 - y0, 'stone', step=1.1)
    trim.arc(p + UP * 145.05, X * 1.92, Z * 1.92, UP, 0, 360, .3, .24, 'steel', step=1.1)
    trim.arc(p + UP * 144.32, X * 2.75, Z * 2.75, UP, 0, 360, .24, .16, 'steel', step=1.1)
    c = p + UP * 146.5
    for k in (0, 1):                                                                         # the cage: two round hoops
        t = X if k else Z
        for s in (-1, 1):
            trim.arc(c, t * s * 2.1, UP * 2.0, np.cross(t * s, UP), -38, 62, .26, .26, 'steel', step=.95)
    trim.arc(p + UP * 148.3, X * 1.05, Z * 1.05, UP, 0, 360, .3, .3, 'steel', step=.8)
    trim.box(p + UP * 148.2, X, Z, -UP, (.6, .6, .06), 'lamp', (0, 0, 0, 0, 0, 1))
    trim.box(p + UP * 148.2, X + Z, X - Z, -UP, (.6, .6, .05), 'lamp', (0, 0, 0, 0, 0, 1))
    for r, y0, y1 in ((1.0, 148.25, 149.3), (1.0, 149.3, 150.4), (1.05, 150.4, 150.85), (.78, 150.85, 152.0), (.78, 152.0, 152.6), (1.05, 152.6, 153.1)):
        drum(p, r, y0, y1)
    trim.arc(p + UP * 153.1, X * 1.3, Z * 1.3, UP, 0, 360, .7, .4, 'stone', step=.9)
    for (ax, az) in arms:                                                                    # boughs: out and up in a quarter round, a round knob at the end
        d = np.array([ax - x, 0, az - z])
        long = np.linalg.norm(d)
        d = d / long
        k = long - .8
        P = [p + d * (.8 + k * np.sin(a)) + UP * (152.9 - 1.9 * np.cos(a)) for a in np.linspace(0, np.pi / 2, max(4, round(long * 1.1)))]
        T = [trim.unit(P[min(i + 1, len(P) - 1)] - P[max(i - 1, 0)]) for i in range(len(P))]
        trim.line(P, [np.cross(t, np.cross(UP, d)) for t in T], [np.cross(UP, d)] * len(P), .8, .8, 'stone')
        drum(p + d * long, .85, 152.8, 153.3)
    for i in range(-1, 2):                                                                   # moss in the bed, a round green bush, yellow flowers
        for j in range(-1, 2):
            G[int(x - .5) + i, 144, int(np.floor(z)) + j] = MOSS
    a, b = int(x - .5), int(np.floor(z))
    G[a, 145, b] = trees.TRUNK if bush else 'mcslime:ev_amber_tuft'
    for q in bush * ((a, 146, b), (a - 1, 146, b), (a + 1, 146, b), (a, 146, b - 1), (a, 146, b + 1), (a, 147, b)):       # more leaves, and their blades reach out of the cage
        G[q] = LEAF % (q[1] - 139)
    for i, j, s in ((-1, 0, 'mcslime:ev_amber_tuft'), (1, 1, 'mcslime:ev_amber_tuft'), (0, 1, 'mcslime:ember_teal_tuft'), (1, -1, 'mcslime:ember_teal_tuft'), (-1, -1, 'mcslime:ev_amber_tuft')):
        G[a + i, 145, b + j] = s
    log['caged trees'] += 1


WAY = {'east': (1, 0), 'west': (-1, 0), 'south': (0, 1), 'north': (0, -1)}


def ivy(on, tip):
    return 'mcslime:labyrinth_ivy[' + ','.join(f'{s}={str(s in on).lower()}' for s in ('east', 'north', 'south', 'up', 'west')) + f',tip={str(tip).lower()}]'


def vines():
    """the ceiling's vines, before the trims are set: the bright panes over them are drawn from the cells beside them, everything else keeps its own cell.
    The strands hang from the ceiling in front of the mouldings, on the side that is nearest to the wall"""
    taken = {tuple(np.floor(p[0]).astype(int).tolist()) for p in trim.WAITING if p[3] != 'lamp'}
    free = lambda p: p not in taken and p not in kit.KEEP and (p not in G or 'ivy[' in G[p])
    for z, runs in VINES.items():
        for x in (x for a, b in runs for x in range(a, b + 1)):
            if free((x, 153, z)) and G.get((x, 154, z)) in kit.FULL:
                G[x, 153, z] = ivy(('up',), False)
                log['ceiling with vines'] += 1
    for x, z, wide, low in HANGING:
        found = []
        for a in range(int(np.floor(x)) - 2, int(np.floor(x)) + 3):
            for b in range(int(np.floor(z)) - 2, int(np.floor(z)) + 3):
                on = [s for s, (i, j) in WAY.items() if (a + i, 153, b + j) in taken or G.get((a + i, 153, b + j)) in kit.FULL]
                if on and hall_(a + .5, b + .5) < 0 and all(free((a, y, b)) for y in (153, 152, 151)) and G.get((a, 154, b)) in kit.FULL:
                    found.append((np.hypot(a + .5 - x, b + .5 - z), a, b, max(on, key=lambda s: hall_(a + WAY[s][0] + .5, b + WAY[s][1] + .5))))
        for n, (_, a, b, on) in enumerate(sorted(found)[:wide]):
            run = [(a, 153, b)]
            while run[-1][1] > low + 1.2 * n and free((a, run[-1][1] - 1, b)):
                run.append((a, run[-1][1] - 1, b))
            for p in run:
                G[p] = ivy((on, 'up') if p[1] == 153 else (on,), p == run[-1])
            log['strands before the mouldings'] += 1
        log['no place for a strand'] += not found


def unheld():
    """the strands whose top finds nothing to hold on to beside it: a full block, or a trim that is not all air"""
    solid = lambda v: v in kit.FULL or 'copper_trim[' in v and bool(trim.mask(json.loads(trim.book()[int(re.search(r'part=(\d+)', v)[1])])))
    return [(p, v[23:]) for p, v in G.items() if p[1] == 153 and 'ivy[' in v and any(f'{s}=true' in v and not solid(G.get((p[0] + i, 153, p[2] + j), '')) for s, (i, j) in WAY.items())]


LAMPS = ((395.5, -34.5, 153.4), (401.5, -34.5, 153.4), (421.5, -53.5, 153.4), (426.5, -49.5, 153.4), (427.5, -60.5, 151.9), (431.5, -64.5, 151.9), (433.5, -52.5, 151.9), (439.5, -58.5, 151.9))


def lamps():
    """labyLampPlant: a glass jar with a coral in it, hung on a chain"""
    for x, z, top in LAMPS:
        p = np.array([x, 0, z])
        trim.box(p + UP * (top - .1), X, Z, UP, (.35, .35, .12), 'copper', (1, 1, 1, 1, 1, 1))
        trim.bar(p + UP * 148.0, p + UP * (top - .2), X, .12, .12, 'copper', step=1.4)
        for y in np.arange(149.0, top - .8, 1.6):
            trim.arc(p + UP * y, X * .17, UP * .2, Z, 0, 360, .1, .14, 'copper', step=.4)
        for k in range(4):                                                                   # eight sided lid and foot
            d = ray(k * np.pi / 4)
            c = np.cross(UP, d)
            trim.box(p + UP * 147.8, d, c, UP, (.5, .217, .2), 'copper', (1, 1, 0, 0, 1, 1))
            trim.box(p + UP * 146.2, d, c, UP, (.5, .217, .2), 'copper', (1, 1, 0, 0, 1, 1))
        for s, d in ((1, X), (-1, X), (1, Z), (-1, Z)):
            trim.pane(p + d * s * .34 + UP * 147.0, np.cross(UP, d), UP, d * s, .68, 1.2)
        trim.bar(p + UP * 146.4, p + UP * 147.3, X, .3, .3, 'lamp', step=2)
        log['jar lamps'] += 1


def column(x, z, r=.8):
    for a, b, k in ((144, 144.55, r + .27), (144.55, 145.1, r + .12), (145.1, 146.9, r - .08), (146.9, 148.6, r - .08), (148.6, 149.1, r + .06), (149.1, 149.75, r + .24)):
        drum(np.array([x, 0, z]), k, a, b)


def round_room():
    """the round room's ceiling in rings about a skylight, the step the button stands on"""
    c = C2
    for r, y, wide, high, mat in ((6.75, 151.7, .9, .6, 'stone'), (5.2, 151.85, 1.1, .3, 'stone'), (6.3, 151.5, .24, .3, 'steel'), (3.0, 151.7, .9, .6, 'stone'), (2.45, 151.55, .32, .5, 'copper')):
        trim.arc(c + UP * y, X * r, Z * r, UP, 0, 360, wide, high, mat, step=1.4 if r > 5 else 1.1)
    for x in range(428, 435):
        for z in range(-62, -55):
            if far(x + .5, z + .5, c) < 2.95:
                trim.box(np.array([x + .5, 151.9, z + .5]), X, Z, -UP, (.5, .5, .04), 'lamp', (0, 0, 0, 0, 0, 1))
    for x in range(423, 436):                                                                # the ceiling over the thin walls to the hall
        for z in range(-62, -45):
            if (x, CEIL, z) not in G:
                for i in (.25, .75):
                    for j in (.25, .75):
                        if room(x + i, z + j) < .4:
                            trim.box(np.array([x + i, CEIL + .06, z + j]), X, Z, -UP, (.25, .25, .06), 'wall60', (0, 0, 0, 0, 0, 1))
    trim.arc(c + UP * 144.12, X * 2.6, Z * 2.6, UP, 0, 360, .8, .24, 'stone', step=1.1)
    trim.arc(c + UP * 144.2, X * 1.7, Z * 1.7, UP, 0, 360, .95, .4, 'stone', step=.85)
    for y in range(FEET, 154):                                                               # the corner where the entry's wall meets the slanted one
        trim.box((402.6, y + .5, -40.4), X, UP, Z, (.72, .5, .5), 'stone', (1, 1, 0, 0, 0, 1))
    for x, z in ((424.5, -55.5), (429.5, -49.5), (432.5, -45.5), (446.5, -48.5)):
        column(x, z)
    for a, b in ((149.75, 151.65), (151.65, 153.55)):                                        # where the thin wall meets the slanted one
        drum(np.array([432.5, 0, -45.5]), .85, a, b)


STAIRS = {'arch': 2, 'A': 2, 'B': 4, 'C': 4, 'D': 4}                                         # steps of half a block, down to the garden


def stairs():
    for name, n in STAIRS.items():
        m, d, deep = DOORS[name]
        t = np.cross(UP, d)
        for i in range(-2, n):
            y = FEET - .5 * max(0, i + 1)
            f = m + d * (deep / 2 + .3 + .8 * (i + .5))
            for k in (-1, 0, 1):
                trim.box(f + t * k * 1.6 + UP * (y - .5), t, d, UP, (.8, .42, .5), 'stone', (int(k == -1), int(k == 1), 1, 1, 0, 1))


def floor():
    """pale flags with moss creeping in along the walls, the more the further north-east"""
    for x in range(393, 449):
        for z in range(-67, -26):
            if G.get((x, 143, z)) != SMOOTH or inside(x + .5, z + .5) > -.4 or in_way(x, FEET, z):
                continue
            n = np.sin(x * .7 + 1.4 * np.sin(z * .5)) + np.sin(z * .8 - x * .3)
            side = inside(x + .5, z + .5)
            if x > 404 and n > (.2 if side > -2.2 else 1.05 if hall_(x + .5, z + .5) < 0 else 1.4) and min(far(x + .5, z + .5, (a, 0, b)) for a, b in (*TREES, (C2[0], C2[2]))) > 3.4:
                G[x, 143, z] = MOSS
    for x, z, w, d, yaw in ((396.4, -36.2, 1.5, 1.1, 3), (400.2, -37.4, 1.2, 1.5, -6), (405.2, -36.8, 1.7, 1.2, 14), (407.6, -40.6, 1.4, 1.1, 40), (416.2, -41.8, 1.5, 1.2, 37), (424.2, -41.4, 1.6, 1.2, 40),
                            (424.4, -50.6, 1.6, 1.3, 33), (417.2, -49.0, 1.2, 1.4, 45), (437.0, -53.2, 1.5, 1.2, 8), (443.4, -52.0, 1.6, 1.2, -5)):
        a = np.radians(yaw)
        trim.box((x, 144.05, z), ray(a), ray(a + np.pi / 2), UP, (w / 2, d / 2, .06), 'stone', (1, 1, 1, 1, 0, 1))


def plants():
    for q, k in (((394, FEET, -39), 'boulder_group'), ((407, FEET, -33), 'boulder_group'), ((411, FEET, -46), 'boulder_group'), ((419, FEET, -39), 'pebbles'), ((437, FEET, -59), 'boulder_group'),
                 ((427, FEET, -62), 'boulder_group'), ((432, FEET, -64), 'pebbles'), ((398, FEET, -39), 'pebbles'), ((442, FEET, -58), 'pebbles'), ((429, FEET, -45), 'pebbles')):
        kit.boulder(k, q, 2)
    for x, y, z in ((413, FEET, -43), (416, FEET, -34), (425, FEET, -52)):                   # round bushes
        for i, j, h in ((0, 0, 0), (1, 0, 0), (0, 1, 0), (0, 0, 1)):
            kit.leaf((x + i, y + h, z + j), LEAF % (3 + 2 * h))
    for x, z, y in ((396, -40, 152), (401, -34, 152), (438, -59, 151), (444, -59, 151), (446, -55, 151), (437, -48, 151), (443, -48, 151)):
        kit.drape('ivy', x, y, z, 5, 3)
    for x, y, z in sorted(p for p, v in G.items() if v == MOSS):
        p = (x, y + 1, z)
        if p in G or p in kit.KEEP or p not in AIR:
            continue
        v = random.random()
        if v < .55:
            G[p] = 'mcslime:ss_pink_tuft' if v < .05 else 'mcslime:ember_teal_tuft' if v < .2 else TUFT


def build():
    random.seed(22)
    gate.CLEAR.clear()
    built = hall.built('terr_secrets')
    shell()
    windows()
    faces()
    arches()
    bands()
    floor()
    for t, arms in zip(TREES, (((409.2, -34.4), (411.0, -43.0), (415.5, -35.9)), ((417.8, -47.6), (424.2, -48.6), (422.4, -40.9)))):
        tree(*t, arms, t is not TREES[0])
    round_room()
    lamps()
    stairs()
    line = [np.array(p) for p in ((393, 0, -36.5), (404, 0, -36.5), (409, 0, -41.0), (417.5, 0, -48.2), (426.2, 0, -53.2), (428.5, 0, -55.6))]
    for p, q in zip(line, line[1:]):
        for f in np.linspace(0, 1, 30):
            m = p + (q - p) * f
            CLEAR.update((int(np.floor(m[0] + i)), FEET + y, int(np.floor(m[2] + j))) for i in (-.6, .6) for j in (-.6, .6) for y in range(3))
    for m, n, deep in DOORS.values():
        for f in np.arange(-deep / 2 - 2.0, deep / 2 + .3, .4):
            for s in (-1.2, 0, 1.2):
                p = m + n * f + np.cross(UP, n) * s
                CLEAR.update((int(np.floor(p[0])), FEET + y, int(np.floor(p[2]))) for y in range(3))
    kit.KEEP.update(CLEAR)
    wall.tidy_seams()
    for p in [p for p in G if p in built]:
        del G[p]
    vines()
    held = trim.place(G, solid=built, quarter=True)
    G.update(held)
    log['cells of trims and panes'] = len(held)
    for x, y, z in sorted(AIR):
        if (x, y, z) not in G and (y in (147, 151) and x % 5 == 0 and z % 5 == 0):
            G[x, y, z] = LIGHT
    plants()
    for _ in range(3):
        while kit.bumps():
            for p in kit.bumps():
                del G[p]
    for p in [p for p in G if p in built]:
        del G[p]


def walk():
    keep = dict(G)
    for p, v in keep.items():
        if 'copper_trim[' in v and not trim.mask(json.loads(trim.book()[int(re.search(r'part=(\d+)', v)[1])])):
            del G[p]
    G.update({(x, 143, z): SMOOTH for x in (391, 392) for z in range(-39, -34)})
    out = kit.reach((391, FEET, -37), lambda x, z: 390 < x < 452 and -70 < z < -25)
    G.clear()
    G.update(keep)
    return out


GATES = {'A': 3, 'B': 1, 'C': 0, 'D': 2, 'E': 3}


def lists():
    mechs = []
    own = lambda k: {'flag': f'switch:terr_jungle_{k.lower()}', 'flag_note': 'RisingRoute.TERRARIUM_JUNGLE：每顆按鈕只開自己那扇門。'}
    for k, turn in GATES.items():
        m, n, _ = DOORS[k]
        wide = 4 if turn % 2 == 0 else 3
        mechs.append({'kind': f'labyrinth_copper_gate（格柵門 {k}，由按鈕 {k} 打開）', 'sr2_node': f'labyDoorSimple_bronze_{k}', 'centre': [round(float(m[0]), 2), FEET, round(float(m[2]), 2)],
                      'block': f'mcslime:labyrinth_copper_gate[gate=shut,turn={turn}]', 'cells': f'{wide} 格寬、4 格高（同 tower_a 的門 {"A" if wide == 4 else "B"}），放在門洞正中間',
                      'note': '最上排左右兩格是拱角，不放柵門。' + ('門洞斜 38.7 度，門板斜 45 度，藏在牆厚裡。' if k in 'AB' else ''), **own(k)})
    for k, p, note in (('E', (431, FEET, -59), '在圓房間正中間'), ('D', (451, 153, -53), '二樓平台，第 14 棟'), ('C', (463, 152, -34), '第 14 棟'), ('B', (447, 161, -29), '第 14 棟'), ('A', (438, 153, -82), '第 13 棟')):
        mechs.append({'kind': f'floor_button（按鈕 {k}）', 'sr2_node': f'labySwitchSimple_{k}', 'at': p, 'block': 'mcslime:labyrinth_floor_button', 'note': note + f'；打開格柵門 {k}。', **own(k)})
    return {
        'sr2_cell': 'zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_JungleRoom_Building、cellTerrarium_JungleSwitchesDoors',
        'build_note': 'scripts/sr2/terr_jungle_70.py。形狀照 SR2 模型檔，顏色照使用者的錄影（play4/seg_010，4–8 秒、47–52 秒）。屋頂上的高塔（y 154 以上）另做一棟。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'西': '接第 10 棟秘密走廊的圓拱門：x 393、z −40..−33、腳高 144。',
                   '西北': '開著的圓拱（414.6, −49.8）往第 13 棟叢林遊戲間，下 2 階（腳高 143）。',
                   '北': '格柵門 A（435.6, −64.1）往第 13 棟，下 2 階（腳高 143）。',
                   '南': '格柵門 B（418.2, −33.1）、C（440, −46）往第 14 棟，下 4 階（腳高 142）。',
                   '東': '格柵門 D（449, −52）往第 14 棟，下 4 階（腳高 142）。',
                   '上': '圓房間和方房間的屋頂是二樓平台，腳高 153。'},
        'mechs': mechs}


def check():
    print('in the way:', [(p, G[p][:40]) for p in sorted(CLEAR) if p in G and not any(w in G[p] for w in (*kit.THROUGH, 'light[', 'copper_trim', 'slab'))][:12])
    loose = [(n, p, G[p][8:44]) for n, p in kit.pieces() if not re.search('light|ivy|water|copper_trim|leaves|_tree|tuft', G[p])]
    print('loose pieces', len(loose), loose[:14])
    print('strands that nothing holds', unheld())
    print('single blocks that stick out', len(kit.bumps()), kit.bumps()[:12])
    try:
        kit.stands()
    except AssertionError as e:
        print('stands:', str(e)[:300])
    seen, lost = walk()
    print('one can walk to', len(seen), 'not back from', len(lost), sorted(lost)[:8])
    for k, (m, n, deep) in DOORS.items():
        print(' way', k, any(np.hypot(p[0] + .5 - m[0], p[2] + .5 - m[2]) < 1 for p in seen), 'beyond', any((np.array([p[0] + .5, 0, p[2] + .5]) - m * (1, 0, 1)) @ n > deep / 2 and np.hypot(p[0] + .5 - m[0], p[2] + .5 - m[2]) < 4 for p in seen))


def main():
    build()
    print(dict(log))
    check()
    kit.write(NAME, lists())
    trim.write()


if __name__ == '__main__':
    main()
