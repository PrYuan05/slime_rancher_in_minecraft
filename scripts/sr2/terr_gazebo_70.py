"""Terrarium 7, the gazebo ruins (SR2 zoneLabyrinthTerrarium_FoyerGazebo/cellTerrarium_GazeboRuins) at 70%: a high greenhouse with a pool in it,
in its middle a round house one walks through, a blue flower under glass inside and a flooded terrace on top; arcades to the north and the
south, three glass bays in the east with the Hyper Gordo in the middle one, and behind an unstable wall the way to the big bell.

Run from the root of the repo, after the hallway: python -I scripts/sr2/terr_gazebo_70.py
What is stone and what is glass, and how high the ground lies, is read off SR2's model: terr_gazebo_cast.json (cast_measure.py).
"""
import json
import os
import random
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage
import copper_trim as trim
import dream_kit as kit
import terr_foyer_70 as foyer
import terr_gate_70 as gate
import terr_hall_70 as hall
import terr_museum_70 as mus
import terr_wall_70 as wall
import terr_trees as trees
from dream_kit import BLUE, G, HERE, L, LOG_ as log, MOSS, SMOOTH, TEAL, disc
from terr_gate_70 import CLEAR
from terr_hall_70 import GLASS, LIGHT as LIGHTS, POT, SKY, TUFT, X, Z, parts
from terr_museum_70 import WATER, curve
from terr_wall_70 import POPPY, UP, round_level

NAME = 'terr_gazebo'
TRIMS, STONES, CAST = (json.load(open(f'{HERE}/{NAME}_{k}.json', encoding='utf-8')) for k in ('trims', 'stones', 'cast'))
WHO = CAST['who']
SLAB = f'{L}sky_smooth_slab[type=bottom,waterlogged=false]'
ROOF, DECK, DRUM = 190, 168, 156                                                            # the glass; feet on the terrace and in the round house
C = (514.7, -166.6)                                                                         # the middle of the round house
STEPS = (475.3, -166.6)                                                                     # and of the round steps before the west door
TURRET = (512.4, -137.0)                                                                    # the quarter round tower beside the canal
ROOM = {(x, z) for x in range(479, 551) for z in range(-194, -139)}
NORTH = {(x, z) for x in range(523, 551) for z in range(-202, -194)}
SOUTH = {(x, z) for x in range(523, 551) for z in range(-139, -129)}
AISLES = NORTH | SOUTH
NICHES = {(x, z) for x in range(534, 540) for z in (*range(-208, -202), *range(-129, -123))}
WAY = {(x, z) for x in range(510, 518) for z in range(-205, -194)}                          # to the unstable wall
BAYS = (((556.6, -181.4), 5.6, 163, 6.5, 5.6), ((557.2, -166.7), 6.1, 172, 7.5, 6.1), ((556.6, -151.8), 5.6, 163, 6.5, 5.6))  # middle, radius, floor, straight, round
AIR = set()
LIGHT = LIGHTS % 14


def r_to(p, c=C):
    return np.hypot(p[0] + .5 - c[0], p[1] + .5 - c[1])


def angle(p, c=C):
    return np.degrees(np.arctan2(p[1] + .5 - c[1], p[0] + .5 - c[0]))


def air(p):
    q = tuple(int(np.floor(v)) for v in p)
    return q in AIR and G.get(q) not in kit.FULL


mus.air = air


def cast(name):
    """{(u, v): (depth, kind)} kind: glass, stone or the like"""
    out = {}
    for k, (h, w) in CAST[name].items():
        path, stuff = WHO[w].rsplit(' | ', 1)
        out[tuple(map(int, k.split(',')))] = h, 'glass' if re.search('Glass|Skylight', stuff) or 'lanter' in path else 'flags' if 'FloorBrick' in stuff else 'grass' if re.search('area|cliff|fields|Hills', path) else 'stone'
    return out


def wall_of(name, cell, deep, back, us, vs, near):
    """a wall as SR2's rays saw it: cell(u, v, k) the cell k behind the face; stone `deep` cells thick, only the last where glass is close, so that
    the smooth stone arcs cover the uneven edge; glass in the layer `back`. near(depth) whether that hit belongs to this wall"""
    seen = cast(name)
    kind = {}
    for u in us:
        for v in vs:
            h = seen.get((u, v))
            kind[u, v] = 'open' if h and not near(h[0]) else h[1] if h else 'stone'
    for (u, v), k in kind.items():
        if k == 'open':
            continue
        far = [kind.get((u + a, v + b)) != 'glass' for a in range(-2, 3) for b in range(-2, 3)]
        by = [kind.get((u + a, v + b)) != 'glass' for a in range(-1, 2) for b in range(-1, 2)]
        if k == 'glass' or not all(by):
            G[cell(u, v, back)] = SKY
        else:
            for d in range(deep):
                if all(far) or d >= back:
                    G[cell(u, v, d)] = SMOOTH


def ground():
    seen = cast('ground')
    for x, z in ROOM:
        h, kind = seen.get((x, z), (153.9, 'stone'))
        r = r_to((x, z))
        if h > 163.4 or r < 12.6 or (506 < x < 520 and z < -178):
            h = 153.9
        far = max(np.hypot(x + a - STEPS[0], z + b - STEPS[1]) for a in (0, 1) for b in (0, 1))
        if r_to((x, z), STEPS) < 17.6:
            h, kind = 155 if far < 14.6 else 154.5 if 15.2 < far < 16.7 or far <= 15.2 and r_to((x, z), STEPS) < 13 else 154, 'stone'
        elif kind == 'stone' and h > 157:
            h = 153.9
        elif kind == 'flags' or h < 154.2 and kind == 'grass' and x < 512:
            kind = 'grass' if np.sin(x * .55 + 1.3 * np.sin(z * .31)) + np.sin(z * .47 + 1.1 * np.sin(x * .23)) > .55 else 'stone'
        TOP[x, z] = [np.floor(h + .55) if kind == 'grass' else np.floor(2 * h + .5) / 2, kind]
    for _ in range(3):                                                                       # no lone humps and holes in the grass
        now = {p: v[0] for p, v in TOP.items()}
        for (x, z), v in TOP.items():
            by = sorted(now[x + a, z + b] for a in (-1, 0, 1) for b in (-1, 0, 1) if (x + a, z + b) in now)
            if v[1] == 'grass':
                v[0] = np.floor(by[len(by) // 2] + .5)
    for (x, z), (h, kind) in TOP.items():
        pool = kind == 'stone' and h < 154.3 and x >= 512 and r_to((x, z)) > 12.6 and not (x < 524 and z < -178)
        if h < 154.3 and kind == 'grass' and x >= 512 and r_to((x, z)) > 12.6:
            pool = True
        full = int(np.floor(h))
        for y in range(151, full):
            G[x, y, z] = MOSS if kind == 'grass' and y >= full - 2 else SMOOTH
        if pool:
            G[x, 153, z] = WATER
        elif h > full:
            G[x, full, z] = SLAB
    for r, y, high in ((14.05, 154.49, .97), (15.65, 154.24, .47), (17.0, 154.12, .24)):       # their round edges
        a = np.degrees(np.arccos((479 - STEPS[0]) / r)) - .5
        trim.arc((STEPS[0], y, STEPS[1]), X * r, Z * r, UP, -a, a, 1.9 if r < 17 else 1.2, high, 'stone', step=1.5)
    log['pool'] = sum(v == WATER for v in G.values())


TOP = {}


def house():
    """the round house: walls with three ways in, a slab with the terrace's water on it and a parapet round that"""
    c = C
    for p in disc(c, 12.8):
        r, a = r_to(p), angle(p)
        kit.add
        for y in range(151, DRUM):
            G[p[0], y, p[1]] = SMOOTH
        way = min(abs(a), abs(abs(a) - 180), abs(a + 90)) < 18 or r < 9.9
        for y in range(DRUM, 165):
            if way and (y < 163 or r < 9.9):
                G.pop((p[0], y, p[1]), None)
                (CLEAR if r > 9 else AIR).add((p[0], y, p[1]))
            elif r < 12.2:
                G[p[0], y, p[1]] = SMOOTH
            else:
                G.pop((p[0], y, p[1]), None)
        for y in (165, 166):
            if r < 12.2:
                G[p[0], y, p[1]] = SMOOTH
        if r < 11.2:
            G[p[0], 167, p[1]] = WATER
        elif r < 12.2:
            canal = abs(a - 90) < 13
            for y in (167, 168):
                if not canal and (y < 168 or not (abs(a) < 17 or 178 < a % 360 < 195)):
                    G[p[0], y, p[1]] = SMOOTH
            if canal:
                G[p[0], 167, p[1]] = WATER
    for a0, a1 in ((18, 74), (106, 162), (198, 252), (288, 342)):
        curve((c, 12.3, 12.3, a0, a1, True, DRUM - 2, 164, False))
        curve((c, 9.9, 9.9, a1, a0, False, DRUM, 164, False))
    for a0, a1, y0 in ((106, 178, 165), (195, 343, 165), (17, 74, 165)):
        curve((c, 12.3, 12.3, a0, a1, True, y0, 168, False))
        curve((c, 11.2, 11.2, a1, a0, False, 168, 168, False))
        trim.arc((c[0], 169.2, c[1]), X * 11.75, Z * 11.75, UP, a0, a1, 1.6, .5, 'stone', step=1.5)
    for y, r in ((165.2, 12.35), (155.8, 12.4)):
        for a0, a1 in ((18, 74), (106, 162), (198, 252), (288, 342)) if y < 160 else ((106, 434),):
            trim.arc((c[0], y, c[1]), X * r, Z * r, UP, a0, a1, .4, .4, 'steel', step=1.3)
    for a in (0, 180, 270):                                                                  # the lintels over the ways in
        d = np.array([np.cos(np.radians(a)), 0, np.sin(np.radians(a))])
        t = np.cross(UP, d)
        trim.bar(np.array([c[0], 163, c[1]]) + d * 12.1 - t * 3.7, np.array([c[0], 163, c[1]]) + d * 12.1 + t * 3.7, d, .5, .5, 'steel', step=1.4)
    for x, z in ((508.3, -173.5), (521.7, -173.8), (508.3, -159.8), (521.6, -159.7)):
        gate.pillar((int(np.floor(x)), int(np.floor(z))), DRUM, 164)
    flower((514.6, -166.5), 2.5, DRUM, 164)
    for m in ((506.2, -166.6), (511.5, -159.0), (515.0, -175.2), (527.2, -166.6)):            # the round stands on the terrace, for the projectors
        for p in disc(m, 3.0):
            G[p[0], 167, p[1]] = SMOOTH
            if r_to(p) > 12:
                for y in (165, 166):
                    G[p[0], y, p[1]] = SMOOTH
        trim.arc((m[0], 167.96, m[1]), X * 2.75, Z * 2.75, UP, 0, 360, .4, .26, 'steel', step=1.0)


def flower(c, r, low, high):
    """the blue flower in a glass pillar between two round feet"""
    for y in (low, high):
        round_level(c, r + .3, y, SMOOTH)
        curve((c, r + .95, r + .95, 0, 360, True, y, y, False))
    for y, k in ((low + .85, r + 1.05), (low + 1.06, r + .15), (high - .06, r + .15), (high + .15, r + 1.05)):
        trim.arc((c[0], y, c[1]), X * k, Z * k, UP, 0, 360, .36, .3, 'steel', step=1.0)
    n, tall = (8 if r < 3 else 16), high - low - 1
    rows = int(np.ceil(tall / 1.9))
    for k in range(n):
        a = 2 * np.pi * (k + .5) / n
        d = np.array([np.cos(a), 0, np.sin(a)])
        for i in range(rows):
            trim.pane((c[0] + d[0] * r, low + 1 + tall * (i + .5) / rows, c[1] + d[2] * r), np.cross(UP, d), UP, d, 2 * r * np.tan(np.pi / n) if n < 9 else r * 2 * np.pi / n, tall / rows)
    x, z = int(np.floor(c[0])), int(np.floor(c[1]))
    for p in disc(c, r - .6):
        G[p[0], low, p[1]] = MOSS
    m = low + 1 + tall * .45
    blossom(np.array([c[0], low + 1, c[1]]), np.array([c[0], m, c[1]]), min(r - .5, 2.6))
    G[x, high - 1, z] = LIGHT
    log['flowers under glass'] += 1


def blossom(foot, m, r):
    """a big blue flower on a green stem"""
    trim.bar(foot, m, Z, .3, .3, 'stem', step=1.5)
    for k in range(6):
        a = np.pi / 3 * k
        d = np.array([np.cos(a), 0, np.sin(a)])
        t = np.cross(UP, d)
        p, q = m + d * .2, m + d * r * .62 + UP * r * .3
        e = m + d * r * .98 + UP * r * .12
        trim.box((p + q) / 2, q - p, t, np.cross(q - p, t) * -1, (np.linalg.norm(q - p) / 2, r * .2, .07), 'petal')
        trim.box((q + e) / 2, e - q, t, np.cross(e - q, t) * -1, (np.linalg.norm(e - q) / 2, r * .26, .07), 'petal')
    trim.box(m + UP * .25, X, Z, UP, (.22, .22, .2), 'lamp')


def canal():
    """the water runs from the south wall along the top of a thick wall on to the terrace; beside it the quarter round tower with a garden on top"""
    for x in range(511, 519):
        for z in range(-156, -136):
            if r_to((x, z)) < 12.2:
                continue
            for y in range(151, 170):
                if y < 167 or not 513 <= x <= 516:
                    G[x, y, z] = SMOOTH if y < 169 else SLAB
            if 513 <= x <= 516:
                G[x, 167, z] = WATER if z < -139 else SMOOTH
    for p in disc(TURRET, 13.3):
        if p[0] < 511 and p[1] < -139 and r_to(p, TURRET) < 12.6 and r_to(p) > 12.6:
            for y in range(151, DECK):
                G[p[0], y, p[1]] = MOSS if y >= DECK - 2 else SMOOTH
    curve((TURRET, 12.9, 12.9, 184, 262, True, 154, DECK - 1, False))
    trim.arc((TURRET[0], DECK - .3, TURRET[1]), X * 12.95, Z * 12.95, UP, 184, 262, .6, .6, 'steel', step=1.3)
    trim.arc((TURRET[0], DECK - 3.2, TURRET[1]), X * 12.95, Z * 12.95, UP, 184, 262, .4, .4, 'steel', step=1.3)
    for c, a0, a1, y0 in (((511.0, -138.0), 180, 270, DECK), ((518.5, -138.0), 270, 360, 152)):   # the two rounds the canal comes out between
        for p in disc(c, 6):
            if (p[0] < c[0]) == (a0 == 180) and p[1] < -138 and r_to(p, c) < 5.4:
                for y in range(y0, ROOF):
                    G[p[0], y, p[1]] = SMOOTH
        curve((c, 5.6, 5.6, a0, a1, True, y0, ROOF - 1, False))
    for x in range(511, 519):
        for z in range(-144, -138):
            for y in range(168, ROOF):
                if x in (511, 512, 517, 518) or y >= 178 or z >= -140:
                    G[x, y, z] = SMOOTH
    for x in (514, 515):
        for y in range(168, 178):
            G[x, y, -141] = WATER if y == 177 else 'minecraft:water[level=8]'
    for x in range(513, 517):
        G[x, 177, -142] = G[x, 177, -141] = G.get((x, 177, -141), SMOOTH) if x in (514, 515) else SMOOTH
        G[x, 177, -142] = SMOOTH


def aisles():
    """the arcades: floors, the walls behind with their niches, round pillars, stone arches and glass vaults between them"""
    for x, z in AISLES:
        for y in range(151, 155):
            G[x, y, z] = SMOOTH
    for z in (-194, -140):                                                                   # half a step up from the pool
        for x in range(523, 551):
            if TOP[x, z][0] <= 154.5:
                G[x, 153, z], G[x, 154, z] = SMOOTH, SLAB
    for s, back, front in ((-1, range(-205, -202), (-202, -194)), (1, range(-129, -126), (-130, -138))):
        for x in range(520, 554):
            for z in back:
                for y in range(151, 176):
                    door = 534 <= x < 540 and y >= 155 and (y < 160 or np.hypot(x + .5 - 537, y + .5 - 160) < 3)
                    if not door:
                        G[x, y, z] = SMOOTH
                    else:
                        G.pop((x, y, z), None)
        side = range(-202, -194) if s < 0 else range(-139, -129)
        for z in side:
            for y in range(151, 175):
                for x in (520, 521, 522):
                    if s < 0 or z > -138:
                        G.setdefault((x, y, z), SMOOTH)
                G[551, y, z] = SMOOTH if y < 155 or y > 169 else GLASS
        z0, z1 = side[0], side[-1] + 1
        for m in (528.2, 537.1, 545.9):
            for z in front:
                trim.arc((m, 169.2, z + .5), X * 3.75, UP * 3.75, Z, 0, 180, .8, 1.5, 'stone', step=1.3)
                trim.arc((m, 169.2, z + .5 - s * .8), X * 3.35, UP * 3.35, Z, 0, 180, .3, .3, 'steel', step=1.2)
            for k in range(8):                                                               # the vault
                a = np.pi * (k + .5) / 8
                d = np.array([np.cos(a), np.sin(a), 0])
                n = 4
                for i in range(n):
                    trim.pane((m + d[0] * 3.5, 169.2 + d[1] * 3.5, z0 + (z1 - z0) * (i + .5) / n), Z, np.cross(d, Z), d, (z1 - z0) / n, 2 * 3.5 * np.tan(np.pi / 16))
        for x in (523, 532, 541, 550):
            for z in side:
                for dx in (0, 1) if x in (532, 541) else (0,):
                    for y in (169, 170):
                        G[x + dx, y, z] = SMOOTH
            for z in front:
                gate.pillar((x, z), 155, 168)
        z = side[-1] if s < 0 else side[0]                                                    # the spandrels under the upper wall
        for x in range(523, 551):
            for y in range(169, 174):
                m = min((528.2, 537.1, 545.9), key=lambda m: abs(m - x - .5))
                for q in (z, z - s):
                    if np.hypot(x + .5 - m, y + .5 - 169.2) > 4.3:
                        G.setdefault((x, y, q), SMOOTH)
        for x in (528.3, 545.9):
            m = np.array([x, 155.5, -202.0 if s < 0 else -129.0])
            for y, r in ((155, 2.9),):
                round_level((m[0], m[2]), r, y, SMOOTH, *((0, 180) if s < 0 else (180, 360)))
            trim.hood(m + UP * .5, X * -s * -1, Z * -s, 2.6, 3.0, 2.6, 180)
            for dx in (-1, 0, 1):
                G[int(np.floor(x)) + dx, 155, int(m[2]) if s < 0 else int(m[2]) - 1] = MOSS
        for i, z in enumerate(range(-204, -209, -1) if s < 0 else range(-128, -123)):          # the steps in the doorway, and rubble that closes it
            h = 155.5 + min(4, i) * .5
            for x in range(533, 541):
                for y in range(151, 166):
                    inside = 534 <= x < 540 and h <= y < 162
                    if inside:
                        G.pop((x, y, z), None)
                    elif x in (533, 540) or y >= 162 or y < int(h):
                        G[x, y, z] = SMOOTH
                if 534 <= x < 540 and h > int(h):
                    G[x, int(h), z] = SLAB
        z = -209 if s < 0 else -123
        for x in range(533, 541):
            for y in range(151, 166):
                G[x, y, z] = SMOOTH


def passage():
    """from the round house's north way out over a platform and down into the shallow water before the unstable wall"""
    for x in range(505, 519):
        for z in range(-193, -178):
            if r_to((x, z)) < 12.4:
                continue
            low = {505: 154, 506: 155, 507: 155.5}.get(x, DRUM)
            for y in range(151, DRUM):
                if y < int(low):
                    G[x, y, z] = SMOOTH
                else:
                    G.pop((x, y, z), None)
            if low > int(low):
                G[x, int(low), z] = SLAB
    for x in range(505, 524):
        for z in range(-206, -192):
            for y in range(151, 190 if z > -196 else 169):
                if (x, z) in AISLES or x > 519 and z > -194:
                    continue
                round_ = 510 <= x < 518 and (y < 162 or np.hypot(x + .5 - 514, y + .5 - 162) < (4.7 if z >= -194 else 4))
                floor = 155 if z > -195 or z < -203 else 154
                if round_ and y >= floor:
                    G.pop((x, y, z), None)
                    CLEAR.add((x, y, z)) if y < 158 else None
                elif not (y >= 154 and z == -193 and x < 507):
                    G[x, y, z] = SMOOTH
                if round_ and z in (-195,) and y == 154:
                    G[x, y, z] = SMOOTH
    for x in range(510, 518):
        for z in range(-203, -195):
            G[x, 153, z], G[x, 154, z] = SMOOTH, WATER
    trim.arc((514, 162, -191.75), X * 4.9, UP * 4.9, Z, 0, 180, 1.9, .5, 'stone', step=1.3)
    trim.arc((514, 162, -191.6), X * 4.0, UP * 4.0, Z, 0, 180, .4, .5, 'steel', step=1.1)
    trim.arc((514, 162, -193.0), X * 4.2, UP * 4.2, Z, 0, 180, .5, 1.8, 'stone', step=1.3)
    for z, h in ((-193, 155.5), (-194, 155)):
        for x in range(510, 518):
            G[x, 154, z] = SMOOTH
            if h > 155:
                G[x, 155, z] = SLAB
    for x in range(519, 523):                                                                # the wall between the platform and the pool
        for z in range(-194, -178):
            if r_to((x, z)) > 12.2:
                for y in range(151, 168):
                    G[x, y, z] = SMOOTH
    trim.bar((520.9, 168.1, -193.5), (520.9, 168.1, -179), UP, 1.2, .5, 'steel', step=1.5)
    gate.pillar((509, -179), DRUM, 164)


def corners():
    """the south-west corner: a quarter round of wall, before it the tall glass with the second flower; the round cap in the north-west"""
    c = (477.3, -136.6)
    for p in disc(c, 9.4):
        if p in ROOM and r_to(p, c) < 8.6:
            for y in range(152, ROOF):
                G[p[0], y, p[1]] = SMOOTH
    curve((c, 8.8, 8.8, 286, 345, True, 154, ROOF - 1, False))
    m = (487.2, -146.6)
    for y in range(176, ROOF):
        round_level(m, 5.6, y, SMOOTH)
    for y in (176.2, 178.4, 184):
        trim.arc((m[0], y, m[1]), X * 5.75, Z * 5.75, UP, 0, 360, .4, .4, 'steel', step=1.3)
    low = int(max(TOP.get(p, (154,))[0] for p in disc(m, 4)))
    for p in disc(m, 5):
        for y in range(152, low):
            G[p[0], y, p[1]] = SMOOTH
    flower(m, 4.2, low, 175)
    for y in range(185, ROOF):
        for p in disc((483, -194), 7):
            if p in ROOM:
                G[p[0], y, p[1]] = SMOOTH
    trim.arc((483, 185.2, -194), X * 6.9, Z * 6.9, UP, 0, 124, .4, .4, 'steel', step=1.3)
    c = (500.3, -194.0)                                                                      # the half bowl on the north glass, a flower in it
    for y, r in ((170, 5.4), (169, 5.2), (168, 4.4), (167, 3.2), (166, 1.8)):
        round_level(c, r, y, SMOOTH, 0, 180)
    for p in disc(c, 4.2):
        if p in ROOM:
            G[p[0], 170, p[1]] = MOSS
    trim.arc((c[0], 170.7, c[1]), X * 5.4, Z * 5.4, UP, 0, 180, .4, .4, 'steel', step=1.2)
    dome((c[0], 171, c[1]), X, Z, 4.8, 0, 5.2)
    blossom(np.array([c[0], 171., -192.2]), np.array([c[0], 172.8, -192.2]), 1.3)


def bays():
    for (x, z), r, y, straight, rise in BAYS:
        middle = y > 170
        for a in range(551, 564):
            for b in range(int(z - r - 2), int(z + r + 3)):
                ins = np.hypot(max(0, a + .5 - x), b + .5 - z) < r
                for h in range(151, y):
                    if ins or a < 554 and h < y:
                        G[a, h, b] = MOSS if ins and h >= y - 2 and a > 550 else SMOOTH
                if ins:
                    for h in range(y, int(y + straight + rise) + 1):
                        if h - y < straight or np.hypot(b + .5 - z, (h + .5 - y - straight) * r / rise) < r:
                            G.pop((a, h, b), None)
                            AIR.add((a, h, b))
        dome((x, y, z), Z, X, r, straight, rise)
        for a, d in ((551.0, -1),):
            m = np.array([a, y + straight, z])
            trim.arc(m + X * d * .3, Z * (r + 1.3), UP * (r + 1.3), X * d, 0, 180, 1.9, .6, 'stone', step=1.5)
            trim.arc(m + X * d * .7, Z * (r + .2), UP * (r + .2), X * d, 0, 180, .4, .4, 'steel', step=1.2)
            trim.arc(m + X * 1.0, Z * (r + .3), UP * (r + .3), X, 0, 180, .5, 1.9, 'stone', step=1.4)
            for k in (-1, 1):
                q = m + Z * k * (r + 1.3) + X * d * .3
                trim.bar(q - UP * (y + straight - (y if middle else 156)), q, X * d, 1.9, .6, 'stone', step=1.8)
        kit.LOG_['bays'] += 1
    c, r = (555.7, -166.6), 7.3                                                              # the half round the Hyper Gordo sits on
    for p in disc(c, r):
        if p[0] < 551:
            for y in range(151, 172):
                if r_to(p, c) < r - .2:
                    G[p[0], y, p[1]] = SMOOTH
    a = np.degrees(np.arccos((551 - c[0]) / r))
    curve((c, r, r, a, 360 - a, True, 154, 171, False))
    for y in (171.7, 167.5):
        trim.arc((c[0], y, c[1]), X * (r + .1), Z * (r + .1), UP, a, 360 - a, .5, .5, 'steel', step=1.2)
    for lo, hi in ((-194, -175), (-159, -139)):                                              # the glass bends over from the wall to the roof
        A = np.radians(np.linspace(0, 90, 8))
        m = np.array([542.6, 181.3, 0])
        for s, t in zip(A, A[1:]):
            u, v = (m + np.array([9.2 * np.cos(q), 9.2 * np.sin(q), 0]) for q in (s, t))
            n = int(np.ceil((hi - lo) / 1.9))
            for i in range(n):
                q = (u + v) / 2 + Z * (lo + (hi - lo) * (i + .5) / n)
                d = np.array([np.cos((s + t) / 2), np.sin((s + t) / 2), 0])
                trim.pane(q, Z, v - u, d, (hi - lo) / n, np.linalg.norm(v - u))
        for z in (lo + .2, (lo + hi) / 2, hi - .2):
            trim.arc(m + Z * z, X * 9.1, UP * 9.1, Z, 0, 90, .4, .4, 'steel', step=1.2)


def columns():
    for z in (-174.0, -159.3):                                                               # the two high ones that carry the round arch over the west door
        c = (485.0, z)
        for y0, y1, r in ((155, 156, 1.7), (156, 173, 1.05)):
            for y in range(y0, y1):
                for k in range(8):
                    a = np.pi / 4 * (k + .5)
                    d = np.array([np.cos(a), 0, np.sin(a)])
                    trim.box(np.array([c[0], y + .5, c[1]]) + d * (r - .3), np.cross(UP, d), UP, d, (r * np.tan(np.pi / 8), .5, .3), 'stone', (0, 0, int(y == y0), int(y == y1 - 1), 0, 1))
        for y, r in ((155.25, 1.85), (155.95, 1.6), (156.6, 1.35), (172.1, 1.35), (172.7, 1.6)):
            trim.arc((c[0], y, c[1]), X * (r - .1), Z * (r - .1), UP, 0, 360, .5, .5, 'copper', step=.9)
        log['high columns'] += 1
    for x, z in ((502.8, -171.4), (502.8, -161.9), (527.1, -171.4), (527.1, -161.8)):        # the glass ones about the round house (lightning runs in them)
        low = max(TOP.get((int(x), int(np.floor(z))), (154,))[0], 154)
        for y, r, h in ((low + .3, 1.3, .6), (low + .85, 1.05, .5), (163.2, 1.05, .5), (163.75, 1.7, .6), (164.4, 1.3, .7)):
            trim.arc((x, y, z), X * (r - .35), Z * (r - .35), UP, 0, 360, .7, h, 'copper' if r < 1.2 else 'stone', step=1)
        n = int(np.ceil((163 - low - 1.1) / 1.8))
        for i in range(n):
            for k in range(8):
                a = np.pi / 4 * (k + .5)
                d = np.array([np.cos(a), 0, np.sin(a)])
                h = (163 - low - 1.1) / n
                trim.pane(np.array([x, low + 1.1 + h * (i + .5), z]) + d * .85, np.cross(UP, d), UP, d, 2 * .85 * np.tan(np.pi / 8), h)
        log['glass columns'] += 1
    for z, s in ((-192, 1), (-139, -1)):                                                     # round the half round windows over the arcades, and the big one in the south
        for r, w, h, k in ((8.7, 1.9, .5, 'stone'), (7.65, .4, .6, 'steel')):
            trim.arc((537, 172.7, z + s * .25), X * r, UP * r, Z * s, 0, 180, w, h, k, step=1.4)
        trim.bar((529, 172.7, z + s * .25), (545, 172.7, z + s * .25), Z * s, .4, .6, 'steel', step=1.6)
    for r, w, h, k in ((12.75, 1.9, .5, 'stone'), (11.75, .5, .7, 'steel')):
        trim.arc((507, 172.8, -139.25), X * r, UP * r, -Z, 100, 242, w, h, k, step=1.4)


def shell():
    west = cast('west')
    wall_of('west', lambda y, z, d: (478 - d, y, z), 2, 1, range(152, ROOF + 1), range(-196, -137), lambda d: True)
    wall_of('north', lambda x, y, d: (x, y, -195 - d), 2, 1, range(479, 508), range(152, ROOF + 1), lambda d: True)
    wall_of('north2', lambda x, y, d: (x, y, -193 - d), 3, 2, range(508, 551), range(174, ROOF + 1), lambda d: d < -186)
    wall_of('south', lambda x, y, d: (x, y, -139 + d), 3, 1, range(479, 551), range(152, ROOF + 1), lambda d: True)
    for p in [p for p, v in G.items() if p[2] >= -139 and 523 <= p[0] < 551 and p[1] < 174 or p[2] <= -193 and p[0] >= 508 and p[1] < 174]:
        del G[p]
    curved = lambda z: -194 <= z < -175 or -159 <= z < -139
    seen = cast('east')
    for z in range(-196, -137):
        for y in range(151, ROOF + 1):
            h, kind = seen.get((y, z), (550, 'stone'))
            bay = next((b for b in BAYS if abs(z + .5 - b[0][1]) < b[1] + .1), None)
            if bay and y >= bay[2] and (y + .5 < bay[2] + bay[3] or np.hypot(z + .5 - bay[0][1], y + .5 - bay[2] - bay[3]) < bay[1] + .8):
                continue
            if curved(z) and y > 180:
                continue
            for x in (551, 552):
                G[x, y, z] = SKY if kind == 'glass' and y > 170 and h < 556 else SMOOTH
    seen = cast('roof')
    solid = np.array([[seen.get((x, z), (0, 'glass'))[1] != 'glass' for z in range(-200, -132)] for x in range(473, 557)])
    lab, n = ndimage.label(solid)
    for k in range(1, n + 1):                                                                # SR2's thin frames leave single cells behind
        cells = [(int(a) + 473, int(b) - 200) for a, b in np.argwhere(lab == k)]
        if len(cells) < 60 and not any(r_to(p, (511.2, -167)) < 7 for p in cells):
            seen.update({p: (190.5, 'glass') for p in cells})
    for x in range(477, 553):
        for z in range(-196, -136):
            h, kind = seen.get((x, z), (190.5, 'glass'))
            if curved(z) and x >= 543:
                continue
            G[x, ROOF, z] = SKY if kind == 'glass' else SMOOTH
            if kind != 'glass' and h < 188.6 and (x, z) in ROOM:
                for y in range(int(round(h)), ROOF):
                    G[x, y, z] = SMOOTH
    for x in (477, 478):                                                                     # behind the golden disc
        for z in range(-171, -163):
            for y in range(165, 180):
                G[x, y, z] = SMOOTH
    mus.tunnel(477, 478, -167, 155)


def solid(mid, axes, half):
    """a slanted block of stone, cut into pieces a cell can draw; only its outside"""
    n = [max(1, int(np.ceil(2 * v / 1.85))) for v in half]
    for i in np.ndindex(*n):
        edge = [(int(i[k] == 0), int(i[k] == n[k] - 1)) for k in range(3)]
        m = mid + sum(axes[k] * half[k] * ((2 * i[k] + 1) / n[k] - 1) for k in range(3))
        if any(sum(edge, ())) and air(m):
            trim.box(m, axes[0], axes[1], axes[2], tuple(half[k] / n[k] + (.015 if n[k] > 1 else 0) for k in range(3)), 'stone', sum(edge, ()))


# SR2's ruinBlock, ruinDoorFrame, ruinPillar on the terrace: middle, size (length, height, depth), degrees round, slope of the length, lean of the depth
RUINS = (((512.4, 168.0, -165.1), (9.2, 1.9, 1.9), 44, 9, 12), ((513.2, 171.2, -169.1), (2.2, 7.2, 1.8), 28, 6, 14), ((514.9, 168.3, -170.9), (2.5, 2.5, 2.1), 50, 14, 9),
         ((503.4, 168.9, -164.2), (1.7, 2.1, 2.5), 12, 7, 0), ((511.6, 168.2, -168.0), (2.1, 2.6, 2.7), 21, 13, 17), ((509.4, 169.8, -167.2), (2.2, 1.6, 2.4), 63, 9, 6),
         ((520.1, 168.7, -159.1), (3.7, 3.5, 3.6), 45, 4, 3), ((516.4, 168.0, -157.6), (2.4, 1.9, 1.9), 17, 6, 5), ((517.6, 168.3, -160.9), (2.0, 2.2, 1.8), 70, 12, 15),
         ((510.5, 168.1, -173.5), (1.9, 1.5, 2.2), 8, 5, 8), ((510.8, 168.1, -176.1), (1.7, 1.6, 1.9), 40, 9, 11), ((507.4, 168.6, -162.4), (2.6, 2.2, 2.1), 33, 11, 6),
         ((506.0, 169.0, -160.0), (2.0, 2.0, 2.0), 66, 18, 12),
         *(((x, 168.9, z), (1.7, 3.0, 1.7), d, 0, 0) for x, z, d in ((525.8, -170.3, 20), (525.8, -162.7, -20), (518.6, -155.2, 8), (510.9, -155.1, -8))))


def ruins():
    for m, size, yaw, slope, lean in RUINS:
        y, s, l = np.radians((yaw, slope, lean))
        u = np.array([np.cos(y) * np.cos(s), np.sin(s), np.sin(y) * np.cos(s)])
        w = trim.unit(np.cross(u, UP + .001 * X))
        v = np.cross(w, u)
        v, w = v * np.cos(l) + w * np.sin(l), w * np.cos(l) - v * np.sin(l)
        solid(np.array(m), (u, v, w), np.array(size) / 2)
        log['ruins on the terrace'] += 1


def fallen():
    """SR2's stone: arcs and blocks from its own list, the slanted ones too"""
    skip = re.compile('Vista|BuildSites|Hanging')
    for flat in (True, False):
        for t in STONES:
            if skip.search(t['path']) or 'glassCubby' in t['path'] and t['at'][0] > 546 or (t['kind'] in mus.ARCS) == flat:
                continue
            if t['kind'] in mus.ARCS:
                mus.stone_arc(t)
                continue
            M = np.array(t['m'])
            if (np.abs(M).max(0) / np.linalg.norm(M, axis=0)).min() >= .97:
                mus.stone_block(t)
                continue
            w, h, dp = mus.BLOCKS[t['kind']]
            half = np.array([w, h / 2, dp]) * np.linalg.norm(M, axis=0)
            axes = [trim.unit(M[:, k]) for k in range(3)]
            mid = np.array(t['at']) + M[:, 1] * h / 2
            if not air(mid) and not any(air(mid + axes[k] * half[k] * s) for k in range(3) for s in (-.8, .8)):
                continue
            solid(mid, axes, half)
            log['fallen blocks'] += 1


def under(t, m):
    """SR2's trims of the ceiling lie in the glass: down until they hang below ours"""
    M = np.array(t['m'])
    if t['at'][1] < 188.4 or abs(M[1, 1]) < .9 * np.linalg.norm(M[:, 1]):
        return None
    kind = trim.KINDS.get(t['kind']) or trim.BOXES.get(t['kind'])
    top = t['at'][1] + np.linalg.norm(M[:, 1]) * kind[-1] if kind else 0
    return UP * (189.97 - top) if top > 189.97 else None


def dome(mid, x, z, r, straight, rise, a1=180):
    """like trim.hood, for wide ones: the panes no broader than a block or two, ribs at every fourth"""
    mid = np.array(mid, float)
    n = int(np.ceil(np.radians(a1) * r / 1.75 / 4) * 4)
    t = np.radians(a1) / n
    rows = [(r, y) for y in np.linspace(0, straight, int(np.ceil(straight / 1.8)) + 1)] if straight > .05 else [(r, 0)]
    q = np.radians(np.linspace(0, 88, max(5, int(np.ceil((r + rise) * .8 / 1.6)))))[1:]
    rows += [(r * np.cos(a), straight + rise * np.sin(a)) for a in q]
    way = lambda a: x * np.cos(a) + z * np.sin(a)
    for (r0, y0), (r1, y1) in zip(rows, rows[1:]):
        for k in range(n):
            d = way((k + .5) * t)
            across = np.cross(d, UP)
            p, e = mid + d * r0 + UP * y0, mid + d * r1 + UP * y1
            o = np.cross(across, e - p)
            trim.pane((p + e) / 2, across, e - p, o if o @ (d + UP * .01) > 0 else -o, (r0 + r1) * np.tan(t / 2), np.linalg.norm(e - p))
    for k in range(0, n + 1, 4) if a1 < 360 else range(0, n, 4):
        d = way(k * t)
        pts = [mid + d * a / np.cos(t / 2) + UP * b for a, b in rows]
        side = np.cross(d, UP)
        g = np.gradient(np.array(pts), axis=0)
        trim.line(pts, [side] * len(pts), [(lambda o: o if o @ (d + UP * .01) > 0 else -o)(trim.unit(np.cross(side, v))) for v in g], .3, .3, 'steel')


def windows():
    for p in parts('labyTerrariumTower_window.*', lambda p: p['size'][1] > 6.2):
        m, s = p['mid'], p['size']
        if r_to((m[0], m[2]), TURRET) < 15 and m[0] < 512:
            d = trim.unit(np.array([m[0] - TURRET[0], 0, m[2] - TURRET[1]]))
            c = np.array([TURRET[0], m[1], TURRET[1]]) + d * 12.95
        elif m[1] > 175:
            d = trim.unit(np.array([m[0] - 518.5, 0, m[2] + 138]))
            c = np.array([518.5, m[1], -138]) + d * 5.65
        else:
            k = next(((x, s_) for x, s_, lo, hi in ((523, 1, -203, -195), (523, 1, -194, -179), (519, -1, -194, -179)) if lo < m[2] < hi and abs(m[0] - x) < 1.4), None)
            if not k:
                continue
            c, d = np.array([k[0], m[1], m[2]]), X * k[1]
        t = np.cross(UP, d)
        w, h = .8, s[1] / 2
        for q in (-1, 1):
            trim.arc(c + UP * q * (h - w), t * (w - .15), UP * q * (w - .15), d, 0, 180, .35, .4, 'steel', step=.7)
            trim.bar(c + t * q * (w - .15) - UP * (h - w), c + t * q * (w - .15) + UP * (h - w), d, .35, .4, 'steel', step=1.6)
        for i in range(3):
            trim.box(c + UP * (i - 1) * (2 * h - 1.3) / 3 + d * .03, t, UP, d, (w - .2, (2 * h - 1.3) / 6, .04), 'lamp', (0, 0, 0, 0, 0, 1))
        log['lit windows'] += 1


def lamps():
    turn = lambda a: round(a / 22.5) % 16
    for x, z, a in ((506, -172, 0), (506, -162, 0), (523, -162, 180), (523, -172, 180)):
        d = np.array([C[0] - x - .5, C[1] - z - .5])
        niche(x, DRUM, z, np.degrees(np.arctan2(-d[0], d[1])))
    niche(501, 154, -194, 0)
    for z in (-173, -162):
        niche(479, 155, z, -90)
    for x, y, z in ((514, 176, -172), (515, 176, -163), (508, 178, -162), (507, 179, -171), (517, 179, -164), (518, 161, -188)):
        gate.lamp(x, z, 183, y)
    for x, z in ((486, -168), (495, -182), (495, -152), (535, -182), (535, -152), (530, -166)):
        gate.lamp(x, z, 183, 180)


def niche(x, y, z, deg):
    """SR2's lamp in a niche, looking `deg` round from the south"""
    r = round(deg / 22.5 + 8) % 16
    if all((x, y + h, z) not in G for h in range(3)):
        for h in range(3):
            G[x, y + h, z] = f'{L}niche_lamp[part={h},rotation={r}]'
        log['niche lamps'] += 1


def curls():
    """labyTerrariumTree: thick green stems that wind up, thin side shoots that roll in at the tip, and flat round heads with holes in them"""
    for p in parts(r'labyTerrariumTree0\d.*', lambda p: 'branch' not in p['mesh']):
        lo, hi = np.array(p['lo']), np.array(p['hi'])
        m = (lo + hi) / 2
        low = max(lo[1], TOP.get((int(m[0] // 1), int(m[2] // 1)), (0,))[0] if lo[1] < 160 else 0)
        foot = np.array([m[0], low - .3, m[2]])
        tall = hi[1] - foot[1]
        wide = min(3.2, (hi[0] - lo[0] + hi[2] - lo[2]) / 4)
        d = trim.unit(np.array([C[0] - m[0], 0, C[1] - m[2]]))
        if abs(m[0] - C[0]) > 4 and log['curled plants'] % 2:
            d = np.cross(UP, d)
        side = np.cross(UP, d)
        path = lambda q, k=1: foot + UP * tall * .9 * q + d * wide * k * .6 * np.sin(q * np.pi * 1.7)
        fat = np.clip(.062 * tall, .42, .95)
        for a, b, w in ((0, .36, 1), (.33, .68, .8), (.65, 1, .62)):
            stem([path(q) for q in np.linspace(a, b, max(4, round(tall * .36 / .9)))], side, fat * w)
        head(path(1), d, wide * (.62 if tall > 9 else .55))
        for q0, s, r, up in ((.45, 1, .5, .32), (.62, -1, .42, .2)) if tall > 9 else ((.5, 1, .42, .25),):
            a = path(q0)
            u = trim.unit(side * s + d * .35)
            n = np.cross(u, UP)
            f = np.linspace(0, 1, 7)
            pts = [a + u * wide * .85 * np.sin(v * np.pi / 2) + UP * tall * up * (1 - np.cos(v * np.pi / 2)) for v in f]
            stem(pts, n, fat * .5)
            head(pts[-1], u, wide * r)
        a = path(.24)                                                                        # and one that only rolls in
        u = trim.unit(side * -1 + d * .3)
        n = np.cross(u, UP)
        r = wide * .28
        stem([a + u * r * 1.6 * v + UP * r * .9 * v * v for v in np.linspace(0, 1, 5)], n, fat * .42)
        c = a + u * r * 1.6 + UP * (r * .9 + r * .62)
        trim.arc(c, -UP * r * .62, u * r * .62, n, 0, 265, fat * .38, fat * .38, 'stem', step=.5)
        log['curled plants'] += 1


def stem(pts, side, fat):
    pts = np.array(pts)
    way = np.gradient(pts, axis=0)
    trim.line(list(pts), [side] * len(pts), [trim.unit(np.cross(w, side)) for w in way], fat, fat, 'stem')


def head(m, d, r):
    """a flat head: five rounds with a hole in each about the middle, tilted towards d"""
    up = trim.unit(UP + d * .3)
    a = trim.unit(np.cross(up, d))
    b = np.cross(up, a)
    k = r * .36
    for i in range(5):
        v = np.radians(72 * i)
        c = m + (a * np.cos(v) + b * np.sin(v)) * r * .62 + up * .012 * i
        trim.arc(c, a * k * .8, b * k * .8, up, 0, 360, k * .62, .28, 'stem', step=.8)
    trim.box(m + up * .1, a, b, up, (r * .3, r * .3, .2), 'stem')


def plants():
    for x, z in ((502, -172), (502, -162), (527, -172), (527, -162)):                        # pots on the glass columns
        if (x, 165, z) not in G:
            G[x, 164, z], G[x, 165, z] = SMOOTH, f'{L}pot_round[plant=blue]'
    clear = lambda p: 'Vista' not in p['path'] and 'Hanging' not in p['path'] and p['mid'][0] < 563
    for p in parts(r'mesh_labyPottery0\d(B)?', clear):
        kit.pot(POT[re.search(r'0\d', p['mesh'])[0]], (int(np.floor(p['mid'][0])), int(round(p['lo'][1])), int(np.floor(p['mid'][2]))), 'blue')
    for p in parts(r'FieldsTree0\d(_0)?', lambda p: clear(p) and p['size'][1] > 3):
        trees.cypress((int(np.floor(p['mid'][0])), int(round(p['lo'][1] + .4)), int(np.floor(p['mid'][2]))), min(12, max(4, round(p['size'][1] - .5))), min(3.2, p['size'][0]), p['size'])
    for p in parts(r'fieldsBush0\d(_0)?(_LOD0)?', lambda p: clear(p) and p['mid'][0] > 480 and p['mid'][1] < 176):
        kit.bush((int(np.floor(p['mid'][0])), int(round(p['lo'][1] + .4)), int(np.floor(p['mid'][2]))), max(p['size'][0], p['size'][2]))
    for p in parts(r'labyTree01[abc]?_leaves(_LOD0)?', clear):
        x, z = int(np.floor(p['mid'][0])), int(np.floor(p['mid'][2]))
        with trees.round_tree(p, parts):
            kit.cypress((x, int(round(p['lo'][1] - 3)), z), 6, 2.4)
    for p in parts(r'laby[Ll]ilypad01.*', lambda p: clear(p) and p['size'][0] > 2.4):
        x, z = int(np.floor(p['mid'][0])) - 1, int(np.floor(p['mid'][2])) - 1
        y = 168 if p['mid'][1] > 160 else 154
        cells = [(x + a, y, z + b) for b in range(3) for a in range(3)]
        if all(q not in G and G.get((q[0], y - 1, q[2])) == WATER for q in cells):
            for i, q in enumerate(cells):
                G[q] = f'mcslime:giant_lily_pad[part={i}]'
            log['big lily pads'] += 1
    for x, y, z in sorted(p for p, v in G.items() if v == MOSS):
        p = (x, y + 1, z)
        if p in G or p in kit.KEEP:
            continue
        v = random.random()
        if v < .5:
            G[p] = POPPY if v < .04 else 'mcslime:ss_pink_tuft' if v < .08 else TUFT
    for x, y, z in sorted(p for p, v in G.items() if v == WATER and p[1] in (153, 167)):
        if random.random() < .025 and (x, y + 1, z) not in G and (x, y + 1, z) not in kit.KEEP:
            G[x, y + 1, z] = 'mcslime:giant_lilypad'
    for p in parts(r'decoFieldsVines(Thin)?\d\d[BC]?(_\w*)?', clear):
        if p['size'][1] > 1.2:
            wide = max(p['size'][0], p['size'][2])
            kit.drape('blue_ivy' if 'Purple' in p['material'] else 'ivy', int(np.floor(p['mid'][0])), int(round(p['hi'][1])), int(np.floor(p['mid'][2])), round(p['size'][1]) + 1, 1.4 if 'Thin' in p['mesh'] else max(2.0, wide * .9))


def rock(p):
    """a fallen boulder: a rounded heap of pale stone as large as SR2's"""
    m, s = np.array(p['mid']), np.array(p['size']) * .8
    cells = []
    if s.max() < 5.2:
        s = np.minimum(s, 4)
        if r_to((m[0], m[2])) < 11 and m[1] > 165 or not air(m + UP * s[1] * .3) or tuple(np.floor(m).astype(int)) in CLEAR:
            return
        for k in range(3):
            a = np.radians(37 * k + 11 * round(m[0]))
            u, tip = np.array([np.cos(a), (.34, -.3, .22)[k], np.sin(a)]), np.array([(.3, -.25, .1)[k], 1, (.2, .3, -.35)[k]])
            h = np.minimum((1.35, .93, .9)[k], s * np.array([.36, .4, .33]) * (1, .74, .82)[k])
            c = m + np.array([(0, .34, -.32)[k] * s[0], (0, -.16, -.12)[k] * s[1], (0, .28, .3)[k] * s[2]])
            u = trim.unit(u)
            w = trim.unit(np.cross(u, tip))
            if h.max() <= .93:
                trim.box(c, u, np.cross(w, u), w, tuple(h), 'stone')
                continue
            for i in np.ndindex(2, 2, 2):                                                    # a large one in eight pieces
                i = np.array(i) * 2 - 1
                e = [(int(v < 0), int(v > 0)) for v in i]
                trim.box(c + u * h[0] * i[0] / 2 + np.cross(w, u) * h[1] * i[1] / 2 + w * h[2] * i[2] / 2, u, np.cross(w, u), w, tuple(h / 2), 'stone', sum(e, ()))
        log['small boulders'] += 1
        return
    for x in range(int(m[0] - s[0] / 2) - 1, int(m[0] + s[0] / 2) + 2):
        for z in range(int(m[2] - s[2] / 2) - 1, int(m[2] + s[2] / 2) + 2):
            for y in range(int(p['lo'][1]) - 1, int(p['hi'][1]) + 1):
                q = (x, y, z)
                u = (np.array(q) + .5 - m) / (s / 2)
                if u @ u < 1 and q in AIR and G.get(q) in (None, WATER) and q not in CLEAR and q not in kit.KEEP:
                    cells.append(q)
    n = 0
    while n != len(cells):                                                                   # nothing that sticks out alone
        n, has = len(cells), set(cells)
        cells = [q for q in cells if sum((q[0] + a, q[1], q[2] + b) in has or G.get((q[0] + a, q[1], q[2] + b)) in kit.FULL for a, b in kit.FLAT) > 1]
    if len(cells) > 9:
        G.update(dict.fromkeys(cells, kit.ROCK))
        log['cells of boulders'] += len(cells)


def build():
    random.seed(17)
    kit.measured(NAME)
    built = hall.built('terr_foyer')
    shell()
    ground()
    aisles()
    passage()
    AIR.update((x, y, z) for x, z in ROOM for y in range(153, ROOF))
    AIR.update((x, y, z) for x, z in AISLES for y in range(155, 173))
    house()
    canal()
    bays()
    corners()
    CLEAR.update((x, y, z) for x in range(479, 503) for z in range(-169, -164) for y in range(156, 160))
    kit.KEEP.update(CLEAR)
    columns()
    ruins()
    fallen()
    wall.tidy_seams()
    foyer.air = air
    foyer.lay_trims([t for t in TRIMS if not re.search('Vista|glassCubby|BuildSites', t['path'])], [(153.6, 154.7, 154), (154.7, 155.4, 155), (155.4, 156.1, DRUM)], under)
    windows()
    lamps()
    curls()
    for p in parts(r'(rockFields0\d|rockFieldsGrp0\d|mtnRock05B?).*', lambda p: 'Vista' not in p['path'] and p['size'][0] > 1.5 and p['mid'][0] < 551):
        rock(p)
    for p in [p for p in G if p in built]:
        del G[p]
    held = {p: v for p, v in trim.place(G).items() if p[0] >= 477}
    G.update(held)
    log['cells of trims and panes'] = len(held)
    for x, z in ROOM:
        for y in (158, 164, 172, 180, 187):
            if x % 6 == 2 and z % 6 == 0 and (x, y, z) not in G:
                G[x, y, z] = LIGHT
    for x, z in AISLES | {p for p in disc(C, 9)}:
        for y in (159, 163):
            if x % 5 == 2 and z % 4 == 0 and (x, y, z) not in G:
                G[x, y, z] = LIGHT
    for _ in range(3):
        while kit.bumps():
            for p in kit.bumps():
                del G[p]
        while holes := walk()[1]:
            for x, y, z in holes:
                G[x, int(y), z] = SMOOTH
                log['slits filled'] += 1
    for p in [p for p, v in G.items() if v == WATER and p[1] < 170]:                         # the water stays in its pools
        if any(q not in G or 'light[' in G[q] or 'copper_trim' in G[q] for q in ((p[0] + a, p[1], p[2] + b) for a, b in kit.FLAT)):
            G[p] = SMOOTH
            log['rim of the water'] += 1
    plants()
    while holes := walk()[1]:
        for x, y, z in holes:
            p = (x, int(y), z)
            G.pop((x, p[1] + 1, z), None) if 'tuft' in G.get((x, p[1] + 1, z), '') else None
            G[p] = MOSS if G.get((x, p[1] - 1, z)) == MOSS else SMOOTH
            log['slits filled'] += 1

    for p in [p for p in G if p in built]:
        del G[p]


def walk():
    """kit.reach over the ground of this building: one swims in the water and walks over thin lines in the floor"""
    keep = dict(G)
    for p, v in keep.items():
        if v == WATER:
            G[p] = SMOOTH
        elif 'water[' in v or 'copper_trim[' in v and not trim.mask(json.loads(trim.book()[int(re.search(r'part=(\d+)', v)[1])])):
            del G[p]
    out = kit.reach((480, 155, -167), lambda x, z: 476 < x < 551)
    G.clear()
    G.update(keep)
    return out


def lists():
    return {
        'sr2_cell': 'zoneLabyrinthTerrarium_FoyerGazebo/cellTerrarium_GazeboRuins（窗外的小城市遠景沒做）',
        'build_note': 'scripts/sr2/terr_gazebo_70.py：牆的石頭和玻璃、地面高度、屋頂框照 terr_gazebo_cast.json（從 SR2 模型一格一格量）。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'西': '接第 6 棟前廳走廊的東門：x 476/477、z -169..-165、腳高 155。',
                   '北': '不穩定牆後面是第 8 棟大鐘房：x 510..517、z -205/-206、腳高 155。',
                   '南': '南拱廊中間的小門先封起來：x 534..539、z -124、腳高 157，後面是 Angler 門（第 9 棟）。'},
        'mechs': [
            {'kind': 'unstable_wall（不穩定牆，後面是大鐘房）', 'sr2_node': 'Constructs/Discordant Wall (2)', 'at': (510, 155, -204), 'block': 'mcslime:unstable_wall',
             'cells': '8 寬：x 510..517、y 155..165（上面是半圓）、z -204'},
            {'kind': 'beam_receiver（主光束接收器）', 'sr2_node': 'Constructs/energyBeamReceiver_TerrariumMainDoor_GazeBo', 'at': (538, 167, -167)},
            {'kind': 'plort_statue（青銅的暗影 Plort 收集器）', 'sr2_node': 'Constructs/objLabyShadowPlortCollector_bronze', 'at': (515, DECK, -167), 'note': '站在圓台水面的大睡蓮葉上。'},
            {'kind': 'gordo_hyper（Hyper Gordo）', 'sr2_node': 'Slimes/gordoKinetic', 'at': (556, 172, -167)},
            {'kind': 'beam_vent（西牆的大金色光束圓盤）', 'sr2_node': 'energyBeamWall', 'at': (479, 171, -167), 'note': '直徑約 7。'}]}


def check():
    print('in the way:', [(p, G[p][:40]) for p in sorted(CLEAR) if p in G and p[0] > 476 and not any(w in G[p] for w in (*kit.THROUGH, 'brass_ring', 'light[', 'copper_trim'))][:12])
    loose = [(n, p, G[p][8:44]) for n, p in kit.pieces() if not re.search('light|ivy|lily|water', G[p])]
    print('loose pieces', len(loose), loose[:20])
    print('single blocks that stick out', len(kit.bumps()), [(p, G[p][8:30], G.get((p[0], p[1] - 1, p[2]), '')[8:30]) for p in kit.bumps()][:20])
    try:
        kit.stands()
    except AssertionError as e:
        print('stands:', str(e)[:300])
    seen, lost = walk()
    print('from the hallway one can walk to', len(seen), 'and not back from', len(lost), 'the unstable wall:', any(p[2] < -203 for p in seen), 'the south arcade:', any(p[2] > -138 for p in seen),
          'the terrace:', any(p[1] >= DECK for p in seen))


def main():
    build()
    trees.swap(NAME, lists()['mechs'])
    print(dict(log))
    check()
    kit.write(NAME, lists())
    trim.write()


if __name__ == '__main__':
    main()
