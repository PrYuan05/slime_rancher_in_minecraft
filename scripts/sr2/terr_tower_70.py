"""Terrarium 12b, what stands on the jungle building's roof (SR2 zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_JungleRoom_Building, y 153 and up) at 70%:
the round tower with five bronze stems that open into a flower of glass petals under a glass dome, the open arched room beside it, the high walls in the
south-west and the terrace over the round room with its skylight.

Run from the root of the repo, after building 12: python -I scripts/sr2/terr_tower_70.py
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
import terr_foyer_70 as foyer
import terr_hall_70 as hall
import terr_jungle_70 as jun
import terr_wall_70 as wall
from dream_kit import G, LOG_ as log, MOSS, SMOOTH
from terr_hall_70 import TUFT, X, Z
from terr_jungle_70 import LEAF, LIGHT, N41, STEP, U, V, at, drum, ray
from terr_wall_70 import UP

NAME = 'terr_tower'
C = np.array([423.25, 0, -46.5])                                                             # the tower's middle
R, TOP = 8.05, 211                                                                           # its wall
VA, VB = jun.V0 - jun.THICK, jun.V1 + jun.THICK                                              # the slanted house: the hall's walls go on
U0, U1, UB = 335.0, 355.4, C @ U                                                              # its west end, its east end above the room's floor and below it
ROOM, ROOF = 159, 175                                                                        # the open room's floor (feet), the house's top
ARCH, RA, RI, WEST = 341.4, 11.4, 10.2, 339.0                                               # the room's arch: its middle, its radius at the two sides and between them, the wall across from it
DECK = 153
STEMS = (31, 103, 175, 247, 319)
WINDOWS = tuple((a + 36, y) for a in STEMS for y in (167.0, 180.0, 193.0))
TRIMS = json.load(open(f'{kit.HERE}/{NAME}_trims.json', encoding='utf-8'))


def drum_far(p):
    return np.hypot(p[0] - C[0], p[2] - C[2])


def in_house(p, y, less=0.0):
    """whether that point is in the slanted house's stone"""
    u, v = p @ U, p @ V
    if not (U0 < u < (UB if y < ROOM else U1) and VA + less < v < VB - less and y < ROOF):
        return False
    r = RI if VA + 1.6 < v < VB - 1.6 else RA
    return y < ROOM or u < WEST - less or y > ROOM + r + less or u > ARCH + np.sqrt(max(0, r ** 2 - (y - ROOM) ** 2)) + less


def capsule(p, y, more=0.0):
    """how far that point is from a window of the tower (below 0: in it)"""
    out = 9.0
    for a, h in WINDOWS:
        d = ray(np.radians(a))
        q = np.array([p[0] - C[0], 0, p[2] - C[2]])
        if q @ d > 0:
            out = min(out, np.hypot(q @ np.cross(UP, d), max(0, abs(y - h) - 3.0)) - 1.1)
    return out


def west(x, z, y):
    """the high square walls in the south-west"""
    if x in (391, 392) and -61 <= z < -41:
        return 155 <= y < 189
    if 392 <= x < 402 and -41 <= z < -32:
        return 155 <= y < 189
    if 392 <= x < 399 and -32 <= z < -28 or 399 <= x < 405 and -32 <= z < -23:
        return 140 <= y < 189
    if 392 <= x < 407 and -36 <= z < -24:
        return (173 if x >= 402 else 160) <= y < 189
    return 402 <= x < 407 and -41 <= z < -36 and 173 <= y < 189 and max(np.hypot(x + i - 402, z + j + 36) for i in (0, 1) for j in (0, 1)) < 5


def core():
    for x in range(390, 436):
        for z in range(-60, -22):
            P = [np.array([a, 0, b]) for a, b in jun.grow(x, z)]
            r = [drum_far(p) for p in P]
            for y in range(140, TOP):
                if west(x, z, y):
                    G[x, y, z] = SMOOTH
                elif y < 153:
                    continue
                elif max(r) < (8.85 if y < 157 else 7.95):
                    if min(r) > 5.8 or y < ROOM or y == TOP - 1:
                        G[x, y, z] = SMOOTH
                elif 155 <= y < ROOF and all(in_house(p, y + h, .06) for p in P for h in (.03, .97)):
                    G[x, y, z] = SMOOTH
    for p in [p for p in G if p[1] > 160 and min(drum_far(q) for q in (np.array([p[0] + .5, 0, p[2] + .5]),)) < R]:
        x, y, z = p
        if min(capsule(np.array([a, 0, b]), h) for a, b in jun.grow(x, z) for h in (y + .02, y + .98)) < .05:
            del G[p]


def house_faces():
    """the slanted house: its two long sides with the arch cut out, the arch's round underside, the room's west wall"""
    hole = lambda p: 1.0 if in_house(np.array([p[0], 0, p[2]]) + V * (1 if p @ V < 228 else -1) * .3, p[1]) else -1.0
    for v, out in ((VA, -V), (VB, V)):
        for i in range(int(np.floor(U0 / STEP)), int(np.ceil(UB / STEP))):
            m = at((i + .5) * STEP, v) - out * .0625
            for y in range(155, ROOF):
                if y >= 157 or drum_far(m) > 9.0:
                    jun.cut(m + UP * (y + .5), U, out, STEP, 1.0, hole, least=.42)
    n = int(np.ceil((VB - VA - 3.2) / STEP))
    w = (VB - VA - 3.2) / n
    curve = lambda r: [at(ARCH + r * np.cos(a), 0, ROOM + r * np.sin(a)) for a in np.linspace(0, np.pi / 2, 11)] + [at(WEST, 0, ROOM + r)]

    def under(r, mid, wide):
        for p, q in zip(curve(r), curve(r)[1:]):
            m = (p + q) / 2 + mid
            d = np.cross(V, q - p)
            d = trim.unit(d if d @ (at(ARCH, 0, ROOM) - (p + q) / 2) > 0 else -d)
            trim.box(m - d * .0625, V, q - p, d, (wide / 2, np.linalg.norm(q - p) / 2 + .01, .0625), 'wall60', (0, 0, 0, 0, 0, 1))
    for v, s in ((VA, 1), (VB, -1)):
        under(RA, V * (v + s * .8), 1.6)
        for (p, q), (p1, q1) in zip(zip(curve(RA), curve(RA)[1:]), zip(curve(RI), curve(RI)[1:])):     # the step between the two
            m = (p + q + p1 + q1) / 4 + V * (v + s * 1.66)
            trim.box(m, q - p, p - p1, -V * s, (np.linalg.norm(q - p) / 2, (RA - RI) / 2, .06), 'stone', (0, 0, 0, 0, 0, 1))
    for i in range(n):
        s = V * (VA + 1.6 + (i + .5) * w)
        under(RI, s, w)
    n = int(np.ceil((VB - VA) / STEP))
    w = (VB - VA) / n
    for i in range(n):
        s = V * (VA + (i + .5) * w)
        for y in range(ROOM, int(ROOM + RA) + 1):
            trim.box(at(WEST, 0, y + .5) + s - U * .0625, V, UP, U, (w / 2, .5, .0625), 'wall70', (0, 0, 0, 0, 0, 1))
    for v, s, wide in ((VA, 1, 2.8), (VB, -1, 1.4)):                                         # the narrow ends beside the tower
        k = int(np.ceil(wide / 1.5))
        for i in range(k):
            for y in range(ROOM, ROOF):
                trim.box(at(U1, v + s * wide * (i + .5) / k, y + .5), V, UP, U, (wide / k / 2, .5, .0625), 'wall70', (0, 0, 0, 0, 0, 1))


def rail(p, q, y, n, high=1.7, wide=.8):
    """ruinBlockRailing01: a kerb, short posts, a coping"""
    p, q = np.asarray(p, float), np.asarray(q, float)
    t = trim.unit(q - p)
    step = np.linalg.norm(q - p) / n
    for y0, y1, w in ((0, .4, wide), (high - .5, high, wide + .16)):
        trim.bar(p + UP * (y + (y0 + y1) / 2), q + UP * (y + (y0 + y1) / 2), UP, w, y1 - y0, 'stone', step=step)
    for i in range(n):
        trim.box(p + t * step * (i + .5) + UP * (y + (high - .1) / 2), t, UP, np.cross(t, UP), (step * .2, (high - .9) / 2 + .01, wide * .42), 'stone', (1, 1, 0, 0, 1, 1))


def round_rail(c, r, a0, a1, y, high=1.7, wide=.8):
    n = max(2, round(np.radians(a1 - a0) * r / 1.6))
    for y0, y1, w in ((0, .4, wide), (high - .5, high, wide + .16)):
        trim.arc(c + UP * (y + (y0 + y1) / 2), X * r, Z * r, UP, a0, a1, w, y1 - y0, 'stone', step=1.6)
    for i in range(n):
        d = ray(np.radians(a0 + (a1 - a0) * (i + .5) / n))
        trim.box(c + d * r + UP * (y + (high - .1) / 2), np.cross(UP, d), UP, d, (.32, (high - .9) / 2 + .01, wide * .42), 'stone', (1, 1, 0, 0, 1, 1))


def rails():
    for v, s in ((VA, 1), (VB, -1)):
        for k in (0, 1.65):
            rail(at(336.2 if s > 0 else 337.8, v + s * .45), at(350.6, v + s * .45), ROOF + k, 9)
        trim.bar(at(U0, v + s * .75, ROOF - .1), at(U1, v + s * .75, ROOF - .1), UP, 1.5, .3, 'stone', step=STEP)
        trim.bar(at(WEST, v + s * .7, ROOM + .35), at(ARCH + RA, v + s * .7, ROOM + .35), UP, 1.4, .9, 'stone', step=STEP)     # the kerb of the open room
    for k in (0, 1.65):
        rail((392.55, 0, -60.9), (392.55, 0, -41.2), 189 + k, 12)
        rail((392.6, 0, -40.55), (402.0, 0, -40.55), 189 + k, 6)
        round_rail(np.array([402.0, 0, -36.0]), 4.55, 270, 360, 189 + k)
        rail((406.55, 0, -36.0), (406.55, 0, -24.2), 189 + k, 7)
    jun.round_face(np.array([402.0, 0, -36.0]), 5.0, 270, 360, 1, ROOM, 189, 16)
    for y in (173.0,):
        trim.arc(np.array([402.0, y, -36.0]), X * 4.6, Z * 4.6, UP, 270, 360, .9, .3, 'stone', step=1.3)


def tower():
    """its wall in 32 flat strips, the thicker foot, the windows, the five stems"""
    hole = lambda p: capsule(p, p[1])
    for r, y0, y1, mat in ((9.0, 153, 157, 'wall70'), (8.45, 157, 162, 'wall60'), (R, 162, TOP, 'wall70')):
        side = 2 * r * np.tan(np.pi / 32)
        for i in range(32):
            d = ray((i + .5) * np.pi / 16)
            m = C + d * (r - .0625)
            for y in range(y0, y1):
                if any(in_house(m + d * k, y + h) for k in (.15,) for h in (.5,)) and y >= 157:
                    continue
                jun.cut(m + UP * (y + .5), np.cross(UP, d), d, side, 1.0, hole, mat, least=.4)
    for r, y, wide, high, mat in ((9.0, 154.05, 1.1, .3, 'stone'), (9.0, 155.75, 1.0, .45, 'stone'), (8.7, 156.9, 1.1, .22, 'stone')):
        trim.arc(C + UP * y, X * r, Z * r, UP, 0, 360, wide, high, mat, step=1.55)
    trim.arc(C + UP * 161.95, X * 8.4, Z * 8.4, UP, 186, 456, .7, .3, 'stone', step=1.55)
    for i in range(32):                                                                      # the row of short posts at its foot
        d = ray(i * np.pi / 16)
        trim.box(C + d * 9.1 + UP * 154.9, np.cross(UP, d), UP, d, (.3, .7, .22), 'stone', (1, 1, 0, 0, 0, 1))
    for a, h in WINDOWS:
        d = ray(np.radians(a))
        t = np.cross(UP, d)
        m = C + d * (R + .16) + UP * h
        for s in (-1, 1):
            trim.arc(m + UP * s * 3.0, t * 1.1, UP * s * 1.1, d, 0, 180, .42, .42, 'copper', step=.8)
            trim.bar(m + t * s * 1.1 - UP * 3.0, m + t * s * 1.1 + UP * 3.0, d, .42, .42, 'copper', step=1.0)
            for k in range(4):
                trim.pane(C + d * (R - .15) + t * s * .5 + UP * (h + (k - 1.5) * 1.95), t, UP, d, 1.0, 1.95)
    for a in STEMS:
        d = ray(np.radians(a))
        t = np.cross(UP, d)
        P = [C + d * 8.75 + UP * y for y in range(157 if a not in (103, 175) else 174, 201)]              # two of them only come out of the house's roof
        trim.line(P, [t] * len(P), [d] * len(P), 1.9, 1.5, 'copper')
        P = [C + d * r + UP * y for r, y in ((8.75, 200), (8.85, 201.4), (9.1, 202.8), (9.5, 204.2), (10.1, 205.6), (10.9, 207.0), (11.9, 208.2), (13.1, 209.4), (14.2, 210.4))]
        T = [trim.unit(P[min(i + 1, len(P) - 1)] - P[max(i - 1, 0)]) for i in range(len(P))]
        trim.line(P, [t] * len(P), [np.cross(q, t) * (1 if np.cross(q, t) @ d > 0 else -1) for q in T], 1.9, 1.4, 'copper')
        for y in (161.9, 174.0, 187.0, 200.0) if a not in (103, 175) else (187.0, 200.0):
            trim.box(C + d * 8.8 + UP * y, t, UP, d, (.99, .3, .86), 'copper', (1, 1, 1, 1, 0, 1))


RIM = ((13.4, 0), (14.2, -3.5), (17, -5.8), (21, -7.4), (26, -8.6), (30, -7.9), (32.5, -4.5), (33.4, 0), (32.6, 4.3), (30, 7.2), (26.5, 8), (22, 6.9), (17, 5.2), (14.3, 3))
CURLS = (((13.8, 0), (17, .3), (20, -.3), (22.5, -2), (23.5, -4.6), (23.5, -7.4)), ((32.9, -2.6), (29, -2.2), (26, -.7), (24.2, 1.7), (23.4, 4), (23.3, 6.8)), ((25.3, .6), (27.5, 1.2), (29.5, 3.1), (30.3, 6.4)))


def lift(r):
    return np.interp(r, (13.4, 16, 20, 22, 24, 26, 30, 33.5), (210.4, 212.1, 214.4, 215.7, 216.7, 217.3, 217.8, 217.9))


def smooth(P, step, closed=False):
    """points as far apart as that along a round curve through those"""
    P = np.asarray(P, float)
    n = len(P)
    Q = []
    for i in range(n if closed else n - 1):
        a, b, c, d = (P[(i + k) % n] if closed else P[min(max(i + k, 0), n - 1)] for k in (-1, 0, 1, 2))
        for f in np.linspace(0, 1, 12, endpoint=False):
            Q.append(.5 * (2 * b + (c - a) * f + (2 * a - 5 * b + 4 * c - d) * f ** 2 + (3 * b - a - 3 * c + d) * f ** 3))
    Q = np.array(Q + [Q[0] if closed else P[-1]])
    s = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(Q, axis=0), axis=1))])
    k = max(3, round(s[-1] / step))
    w = np.linspace(0, s[-1], k + 1)[:k if closed else None]
    return np.stack([np.interp(w, s, Q[:, j]) for j in (0, 1)], 1)


def flower():
    edge = smooth(RIM, 1.5, True)
    for a in STEMS:
        d = ray(np.radians(a))
        t = np.cross(UP, d) * -1
        up = lambda r: trim.unit(UP - d * (lift(r + .5) - lift(r - .5)))
        for pts, wide, closed in ((edge, .95, True), *((smooth(c, 1.4), .7, False) for c in CURLS)):
            P = [C + d * r + t * q + UP * lift(r) for r, q in pts]
            n = len(P)
            T = [P[(i + 1) % n if closed else min(i + 1, n - 1)] - P[i - 1 if closed else max(i - 1, 0)] for i in range(n)]
            O = [up(r) for r, _ in pts]
            trim.line(P, [np.cross(v, o) for v, o in zip(T, O)], O, wide, wide * .9, 'copper', closed)

        def leaf(r, q, w):
            """a square of the petal's glass, smaller ones at the rim"""
            inside = [_in(edge, r + i * w, q + j * w) for i in (-.5, 0, .5) for j in (-.5, 0, .5)]
            if all(inside):
                s = lift(r + w / 2) - lift(r - w / 2)
                trim.pane(C + d * r + t * q + UP * (lift(r + w / 2) + lift(r - w / 2)) / 2, t, d * w + UP * s, up(r), w - .004, np.hypot(w, s) - .004)
            elif any(inside):
                if w > .6:
                    for i in (-.25, .25):
                        for j in (-.25, .25):
                            leaf(r + i * w, q + j * w, w / 2)
                elif inside[4]:
                    s = lift(r + w / 2) - lift(r - w / 2)
                    trim.pane(C + d * r + t * q + UP * lift(r), t, d * w + UP * s, up(r), w - .004, np.hypot(w, s) - .004)
        for r in np.arange(20.0, 34, 1.9):
            for q in np.arange(-8.55, 9, 1.9):
                leaf(r, q, 1.9)
        log['petals'] += 1
    for r, y, wide, high, mat in ((17.0, 211.2, 1.8, 2.6, 'stone'), (18.3, 211.4, .8, 1.1, 'copper'), (22.6, 216.0, .8, .8, 'copper')):
        trim.arc(C + UP * y, X * r, Z * r, UP, 0, 360, wide, high, mat, step=1.5)
    trim.arc(C + UP * 210.9, X * 8.3, Z * 8.3, UP, 0, 360, 1.0, .9, 'stone', step=1.5)


def _in(E, r, q):
    on = False
    for (a, b), (c, d) in zip(E, np.roll(E, -1, 0)):
        if (b > q) != (d > q) and r < a + (q - b) / (d - b) * (c - a):
            on = not on
    return on


def dome():
    """glassDome: flat panes, fewer to a ring the higher they are"""
    rows = [(18.1 * np.cos(f), 213.0 + 21.6 * np.sin(f)) for f in np.linspace(0, np.pi / 2, 18)]
    for (r0, y0), (r1, y1) in zip(rows, rows[1:]):
        n = next(k for k in (8, 16, 32, 48, 64) if 2 * r0 * np.tan(np.pi / k) < 1.95)
        for i in range(n):
            d = ray((i + .5) * 2 * np.pi / n)
            p, q = C + d * r0 + UP * y0, C + d * r1 + UP * y1
            t = np.cross(UP, d)
            o = np.cross(q - p, t)
            trim.pane((p + q) / 2, t, q - p, o if o @ (d + UP) > 0 else -o, (r0 + r1) * np.tan(np.pi / n), np.linalg.norm(q - p))
    for r, y, w in ((18.1, 212.9, .7),):
        trim.arc(C + UP * y, X * r, Z * r, UP, 0, 360, w, .6, 'copper', step=1.5)


def terrace():
    """over the round room: two low rings, the skylight with eight bronze spokes; the wall in the east with a window under it"""
    c = jun.C2 + np.array([0, 0, -.1])
    for r, y0, y1, wide in ((5.85, 152.9, 153.35, 1.75), (4.25, 152.9, 153.68, 1.75), (3.05, 152.9, 153.9, .8)):
        trim.arc(c + UP * (y0 + y1) / 2, X * r, Z * r, UP, 0, 360, wide, y1 - y0, 'stone', step=1.3)
    for x in (-1, 0, 1):
        for z in (-1, 0, 1):
            trim.pane(c + X * x * 1.8 + Z * z * 1.8 + UP * 153.55, X, Z, UP, 1.8, 1.8)
    for z0, z1, y0, y1 in ((-60, -56, 153, 156), (-49, -47, 153, 156), (-60, -47, 156, 163), (-60, -53, 163, 165), (-51, -48, 163, 164)):
        for x in (448, 449):
            for z in range(z0, z1):
                for y in range(y0, y1):
                    G[x, y, z] = SMOOTH
    for z in range(-56, -49):
        for y in range(153, 156):
            trim.pane(np.array([448.6, y + .5, z + .5]), Z, UP, X, 1, 1)
    for x, o in ((447.9, -X), (450.1, X)):
        for z in (-56.0, -49.0):
            trim.bar(np.array([x, 153.0, z]), np.array([x, 156.1, z]), o, .4, .4, 'steel', step=1.5)
        trim.bar(np.array([x, 156.0, -56.2]), np.array([x, 156.0, -48.8]), o, .4, .4, 'steel', step=1.5)
    rail((447.3, 0, -60.0), (447.3, 0, -56.6), DECK, 2)
    rail((447.3, 0, -49.2), (447.3, 0, -47.0), DECK, 2)


def bronze():
    """SR2's own bronze lines on these walls, brought out to where our walls stand"""
    for t in TRIMS:
        if 'Deco' not in t['path'] or re.search(r'Vista|box01_b_0 \((7|8)\)$', t['path']) and 'ceilingDome' not in t['path'] or t['steel']:
            continue
        a, b = trim.ends(t)
        m = (a + b) / 2
        if re.search(r'buildingDeco/labyTrim_arch01_b_0( \(4\))?$', t['path']) and m[0] > 400:                 # behind the tower's wall
            continue
        if t['kind'] == 'arch01_a' and abs(m[1] - 161.9) < .3:
            continue
        if t['kind'] == 'box01_a' and abs(m[1] - 154.5) < .3:                                # short pieces: the hall's own trims stand close by
            v = VA - .1 if m @ V < 228 else VB + .1
            trim.bar(at(U0 - 1.4, v, 154.5), at(UB - 1.2, v, 154.5), UP, .62, .66, 'copper', step=.8)
            continue
        if t['kind'] == 'box01_a' and m[0] < 395:                                            # along the high wall, no further than it
            trim.bar(np.array([393.2, 189.0, -60.9]), np.array([393.2, 189.0, -41.4]), UP, .5, .62, 'copper', step=1.5)
            continue
        if m[1] < 152.7 or m[2] < -75 or m[2] > 0:
            continue
        v, move = m @ V, np.zeros(3)
        if 'buildingDeco' in t['path'] and m[0] > 401 or 'box01_a' in t['kind'] and m[0] > 395:
            if v < 222:
                move = V * (VA - .1 - min(a @ V, b @ V))
            elif v > 233:
                move = V * (VB + .1 - max(a @ V, b @ V))
        elif m[0] < 402 and -41.6 < m[2] < -40 and abs(a[2] - b[2]) < .3:
            move = -Z * .4
        t = dict(t, at=[p + q for p, q in zip(t['at'], move)])
        trim.sr2(t)
        log['trims of SR2'] += 1
    for v in (VA - .1, VB + .1):                                                             # from the arch's foot to the tower
        trim.bar(at(353.4, v, 161.0), at(U1, v, 161.0), UP, .5, .5, 'copper', step=1.5)


def pillar(x, z, y0, y1):
    p = np.array([x, 0, z])
    for a, b, r in ((0, .65, 1.35), (.65, 1.5, 1.1), (1.5, 3.3, .85), (3.3, 5.1, .8), (5.1, 6.9, .75), (6.9, 7.8, .85), (7.8, 9.0, 1.1)):
        drum(p, r, y0 + a, min(y1, y0 + b))
    drum(p, 1.35, y0 + 9.0, y0 + 10.2)
    drum(p, 1.35, y0 + 10.2, y1)


def room():
    pillar(407.6, -34.9, ROOM, ROOM + RA)
    pillar(411.8, -28.9, ROOM, ROOM + RA)
    for x, y in ((396.0, 165.2), (397.2, 169.6), (398.4, 173.9)):                            # three small windows in the high wall
        foyer.window((x, y, -41.0), (0, 0, -1), w=.75, h=1.3)
    m = np.array([415.0, 0, -39.9])
    drum(m, 1.9, ROOM, ROOM + .45)
    for x, z, w, d, h, yaw in ((404.4, -40.2, 1.5, 1.0, .9, 12), (406.2, -41.8, 1.2, 1.3, .6, 50), (411.0, -45.4, 1.6, 1.1, .8, 38), (419.0, -34.6, 1.6, 1.2, .9, 38), (414.2, -30.7, 1.4, 1.1, 1.0, 30)):
        a = np.radians(yaw)
        trim.box((x, ROOM + h / 2, z), ray(a), ray(a + np.pi / 2), UP, (w / 2, d / 2, h / 2), 'stone', (1, 1, 1, 1, 0, 1))


def plants():
    for y0, y1, r0, r1, thick in ((193, 200, 8.2, 10.0, .25), (163, 166, 8.2, 9.3, .75)):      # leaves in a wreath under the flower, and on the ledge of the foot
        for x in range(410, 437):
            for z in range(-60, -33):
                p = np.array([x + .5, 0, z + .5])
                r = drum_far(p)
                a = np.arctan2(p[2] - C[2], p[0] - C[0])
                n = np.sin(5 * a + 1.0) + .6 * np.sin(8 * a)
                if r0 < r < r1 and n > thick - (.55 if y0 > 180 else 0):
                    for y in range(y1 - 1, max(y0, y1 - 2 - int(3 * n)) - 1, -1):
                        if capsule(p, y + .5) > .6 and not in_house(p, y + .5):
                            kit.leaf((x, y, z), LEAF)
    for i in np.arange(U0 + 5.5, ARCH + 8.5, 1.0):                                           # thick bunches that hang from the arch
        for v, s in ((VA, -1), (VB, 1)):
            top = ROOM + np.sqrt(max(0, RA ** 2 - max(0, i - ARCH) ** 2))
            n = 2.4 + 1.6 * np.sin(i * .9 + v) + (1.8 if i < 346 else 0)
            for k in (.5, 1.3, -.5):
                q = at(i, v + s * k)
                for y in range(int(top + 1.4), int(top - n), -1):
                    kit.leaf((int(np.floor(q[0])), y, int(np.floor(q[2]))), LEAF)
    for x, z, y in ((447, -58, 165), (447, -54, 163), (450, -55, 163), (450, -50, 162), (393, -50, 176), (393, -56, 168), (396, -42, 172)):
        kit.drape('ivy', x, y, z, 7, 5)
    for x, y, z, k in ((407, ROOM, -44, 'pebbles'), (416, ROOM, -33, 'boulder_group'), (426, DECK, -63, 'boulder_group'), (437, DECK, -62, 'pebbles'), (442, DECK, -50, 'pebbles')):
        kit.boulder(k, (x, y, z), 2)


def build():
    random.seed(23)
    built = hall.built('terr_jungle') | hall.built('terr_secrets') | hall.built('terr_gold')
    core()
    terrace()
    for p in [p for p in G if p in built]:
        del G[p]
    house_faces()
    rails()
    tower()
    flower()
    dome()
    bronze()
    room()
    kit.KEEP.update((x, y, z) for x in range(440, 446) for z in range(-58, -50) for y in range(DECK, DECK + 3))
    held = trim.place(G, solid=built, quarter=True)
    G.update(held)
    log['cells of trims and panes'] = len(held)
    for a, h in WINDOWS:
        d = ray(np.radians(a))
        p = C + d * 5.0 + UP * h
        G.setdefault(tuple(int(v) for v in np.floor(p)), LIGHT)
    for x, z in ((408, -39), (412, -34), (414, -36)):
        G.setdefault((x, 166, z), LIGHT)
    plants()
    for _ in range(3):
        while kit.bumps():
            for p in kit.bumps():
                del G[p]
    for p in [p for p in G if p in built]:
        del G[p]


def lists():
    return {
        'sr2_cell': 'zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_JungleRoom_Building',
        'build_note': 'scripts/sr2/terr_tower_70.py。叢林大樓屋頂上的高塔、開著圓拱的房間、西南邊的高牆和二樓平台。形狀照 SR2 模型檔，顏色照使用者的錄影（play4/seg_010，18–24 秒、57–59 秒）。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'下': '疊在第 12 棟叢林大樓一樓（terr_jungle）的屋頂上。',
                   '東': '二樓平台腳高 153，東邊玻璃窗外（451, 153, −53）是第 14 棟的按鈕 D。',
                   '開著圓拱的房間': '腳高 159，要用噴射背包飛上去；兩邊都開著，走得下來。'},
        'mechs': [{'kind': 'shadow_plort_collector（Shadow Plort 收集台）', 'sr2_node': 'objLabyShadowPlortCollector_bronze', 'at': (415, 160, -40), 'block': 'mcslime:shadow_plort_collector',
                   'note': '在圓拱房間裡，靠著塔的圓石座上（石座高 0.45，收集台可放低半格）。'}]}


def check():
    loose = [(n, p, G[p][8:44]) for n, p in kit.pieces() if not re.search('light|ivy|water|copper_trim|leaves|fence|tuft', G[p])]
    print('loose pieces', len(loose), loose[:14])
    print('single blocks that stick out', len(kit.bumps()), kit.bumps()[:12])
    keep = dict(G)
    G.update({p: SMOOTH for p in hall.built('terr_jungle')})
    for p, v in keep.items():
        if 'copper_trim[' in v and not trim.mask(json.loads(trim.book()[int(re.search(r'part=(\d+)', v)[1])])):
            del G[p]
    for name, start in (('terrace', (443, DECK, -54)), ('arched room', (411, ROOM, -36))):
        seen, lost = kit.reach(start, lambda x, z: 390 < x < 460 and -75 < z < -20)
        print(name, 'one can walk to', len(seen), 'lowest', min((p[1] for p in seen), default=None))
    G.clear()
    G.update(keep)


def main():
    build()
    print(dict(log))
    check()
    kit.write(NAME, lists())
    trim.write()


if __name__ == '__main__':
    main()
