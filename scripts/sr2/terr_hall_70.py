"""Terrarium 4, the Halls of Lore (SR2 zoneLabyrinth_Terrarium/cellTerrarium_HallsOfLore) at 70%: a colonnade under a barrel of glass, a hall
with miniatures in glass pillars and hoods, a small room with two glass tanks, the arch into the museum, and behind an unstable wall the
round-ended room of the way out.

Walls and curves are fitted to SR2's meshes (all quarter rings, their middles and radii below); trims come from terr_hall_trims.json. The big
dome above the second hall (labyMiniature, 30 times as large) can only be seen from outside and is left out.

Run from the root of the repo: python -I scripts/sr2/terr_hall_70.py
"""
import json
import os
import random
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import check_building
import copper_trim as trim
import dream_kit as kit
import terr_gate_70 as gate
import terr_kit as terr
import terr_wall_70 as wall
import terr_trees as trees
from dream_kit import BLUE, G, HERE, L, LILAC, LOG_ as log, MOSS, SMOOTH, STEEL, TEAL, add, disc, far
from terr_gate_70 import CLEAR, grow, polygon, rim
from terr_wall_70 import GLASS, POPPY, UP, ring, round_level

NAME = 'terr_hall'
FEET, TOP = 151, 160                                                                       # the ceilings' lowest cells
CZ = gate.CZ                                                                               # the colonnade's middle line, the foyer's
ICE = 'minecraft:light_blue_stained_glass'
SKY = 'mcslime:terrarium_glass'                                                              # the flat skylights: nearly white
LIGHT = 'minecraft:light[level=%d,waterlogged=false]'
TUFT = 'mcslime:ember_teal_tuft'
TRIMS = json.load(open(f'{HERE}/{NAME}_trims.json', encoding='utf-8'))
X, Z = np.array([1., 0, 0]), np.array([0, 0, 1.])


def parts(mesh, where=lambda p: True):
    return [p for p in kit.parts(mesh) if where(p)]


def bow(c, r, a0, a1, n=12):
    """points on a circle, degrees: 0 east, 90 south"""
    return [(c[0] + r * np.cos(a), c[1] + r * np.sin(a)) for a in np.radians(np.linspace(a0, a1, n))]


# the round corners: middle, radius, from and to (degrees), whether the wall bulges into the room; their ends meet the straight walls' faces
HALL_BOWS = [((344.2, -166.8), 3.2, 180, 270, 0), ((351.8, -166.8), 3.2, 270, 360, 0), ((350.3, -139.7), 4.7, 0, 90, 0), ((337.5, -138.5), 3.5, 90, 180, 0),
             ((336.6, -146.4), 2.6, 180, 270, 0), ((338.1, -151.9), 2.9, 90, 0, 1)]
HALL = polygon([p for c, r, a, b, _ in HALL_BOWS for p in bow(c, r, a, b)])
NORTH_TANK, SOUTH_TANK = ((364.94, -174.21), 5.37, 28, 117), ((372.99, -156.56), 4.85, 201, 270)
ROOM_BOWS = [((361.6, -166.8), 2.6, 180, 281, 0), (*NORTH_TANK[:2], 117, 28, 1), ((371.9, -170.0), 2.6, 209, 295, 0), (*SOUTH_TANK[:2], 270, 201, 1),
             ((366.1, -159.68), 2.6, 29, 122, 0), ((362.97, -152.43), 5.29, 289, 222, 1)]
ROOM = polygon([p for c, r, a, b, _ in ROOM_BOWS[:3] for p in bow(c, r, a, b)] + [(373, -172.3)] + [p for c, r, a, b, _ in ROOM_BOWS[3:] for p in bow(c, r, a, b)])
VAULT = {(x, z) for x in range(341, 354) for z in range(-190, -175)}                       # the portal's room
PILLARS = ((345, -163), (347, -153), (345, -144))
BEDS = [(303.1, 8.5), (312.0, 8.5), (320.9, 8.5), (330.6, 7.0)]                            # quarter rings of brick, 13.9 off the middle line


def off(z):
    return z + .5 - CZ


def walls(cells, y0, y1, state=SMOOTH, thick=2):
    out = grow(grow(cells, 1), 1) - cells if thick == 2 else grow(cells, 1) - cells
    for x, z in out:
        for y in range(y0, y1 + 1):
            G.setdefault((x, y, z), state)


def curve(bow_, y0, y1, glass=()):
    """a truly round piece of wall: flat pieces about a block wide on the arc, the stones they pass through taken out (glass: at these heights)"""
    c, r, a0, a1, bulge = bow_
    n = max(2, round(abs(np.radians(a1 - a0)) * r / 1.15))
    A = np.radians(np.linspace(a0, a1, n + 1))
    P = np.stack([c[0] + r * np.cos(A), c[1] + r * np.sin(A)], 1)
    hit = {tuple(np.floor(p + (q - p) * t).astype(int)) for p, q in zip(P, P[1:]) for t in np.linspace(.01, .99, 30)}
    for x, z in hit:
        for y in range(y0, y1 + 1):
            G.pop((x, y, z), None)
            ROUND_WALL.add((x, y, z))
    for p, q in zip(P, P[1:]):
        m = (p + q) / 2
        d = trim.unit([m[0] - c[0], 0, m[1] - c[1]]) * (1 if bulge else -1)
        t = np.array([q[0] - p[0], 0, q[1] - p[1]])
        for y in range(y0, y1 + 1):
            at = np.array([m[0], y + .5, m[1]])
            if y in glass:
                trim.pane(at, t, UP, d, np.linalg.norm(t), 1)
            else:
                trim.box(at - d * .0625, t, UP, d, (np.linalg.norm(t) / 2 + .012, .5, .0625), 'wall%d' % (60 if abs(d[0]) > .88 else 80 if abs(d[2]) > .88 else 70), (0, 0, 0, 0, 0, 1))
    log['round walls'] += 1


ROUND_WALL = set()


def sill(bow_, y, wide, high):
    """a stone band along a round wall, on the room's side"""
    c, r, a0, a1, bulge = bow_
    trim.arc(np.array([c[0], y + high / 2, c[1]]), X * (r + (wide if bulge else -wide) / 2), Z * (r + (wide if bulge else -wide) / 2), UP, a0, a1, wide, high, 'stone', step=1.15)


def ring_on_floor(c, r0, r1, a0=0, a1=360):
    """a low round step of stone with a steel line at its edge, on the glass floor"""
    m = np.array([c[0], FEET + .05, c[1]])
    r = (r0 + r1) / 2
    trim.arc(m, X * r, Z * r, UP, a0, a1, r1 - r0, .12, 'stone', step=1.1)
    trim.arc(m + UP * .03, X * r1, Z * r1, UP, a0, a1, .3, .2, 'steel', step=1.1)


def straight(cells, bows, wide):
    """the cells of the straight walls' borders: the rim without what lies along the round corners"""
    edge = set(cells) if wide == 0 else cells - (grow(cells, -1) if wide == 1 else grow(grow(cells, -1), -1))
    def bent(x, z):
        for c, r, a0, a1, bulge in bows:
            d = far(x, z, c)
            a = kit.bearing(x, z, c)
            lo, hi = min(a0, a1), max(a0, a1)
            if lo < a < hi and (r - .5 < d < r + wide + .6 if bulge else r - wide - .6 < d < r + .8):
                return True
    return {q for q in edge if not bent(*q)}


def green(cells, y, near):
    """ivy flat under a ceiling, thick round the points of `near` ((x, z), reach) and in patches between them"""
    seeds = [(random.choice(sorted(cells)), random.uniform(1.0, 2.2)) for _ in range(len(cells) // 26)]
    for x, z in sorted(cells):
        d = min((far(x, z, c) / r for c, r in [*near, *[((a + .5, b + .5), r) for (a, b), r in seeds]]), default=9)
        if d < .75 + random.uniform(-.12, .25) and (x, y, z) not in G and (x, y, z) not in kit.KEEP and G.get((x, y + 1, z)) in (SMOOTH, GLASS, SKY):
            G[x, y, z] = f'{L}ivy[east=false,north=false,south=false,up=true,west=false,tip=true]'
            log['ivy under the ceiling'] += 1


def floor(cells, state=SMOOTH):
    kit.lay(cells, (FEET - 2, FEET - 1), state)


def lamps(cells, y, every=5, level=15):
    """what light the glass overhead lets in"""
    for x, z in cells:
        if x % every == 0 and z % every == 0 and (x, y, z) not in G:
            G[x, y, z] = LIGHT % level


# --- doorways ---

def tunnel(x0, x1, mid, west=0, east=0):
    """labyArchway01B: an arch five wide through the wall, a stone ring round it on either side, as deep as said"""
    for x in range(x0 - west, x1 + 1 + east):
        inner = x0 <= x <= x1
        for z in range(mid - 6, mid + 7):
            s = abs(z - mid)
            for y in range(FEET - 2, FEET + 9):
                h = y + .5 - 153.8
                r = s if h < 0 else np.hypot(s, h)
                if y < FEET:
                    if s < 4 or inner:
                        G[x, y, z] = SMOOTH
                elif s < 3 and y < 155 or y == 155 and s < 2:
                    G.pop((x, y, z), None)
                    CLEAR.add((x, y, z))
                elif y == 155 and s == 2:
                    G[x, y, z] = f'{L}sky_arch_corner[turn={6 if z < mid else 2}]'
                elif r < 4.9 and (h > 0 or s < 5) or inner:
                    G[x, y, z] = SMOOTH
    log['doorways'] += 1


# --- the colonnade ---

def colonnade():
    cells = {(x, z) for x in range(299, 331) for z in range(-153, -134)}
    floor(cells)
    walls(cells, FEET - 2, TOP + 2)
    old = {(x, y, z) for x, y, z in BUILT if x > 290}
    for z in range(-155, -132):                                                            # the west wall, flush with the foyer's
        for y in range(FEET - 2, TOP + 10):
            s = abs(off(z))
            G.pop((297, y, z), None)
            G.pop((298, y, z), None)
            if (y < TOP + 2 or np.hypot(s, y + .5 - 162) < 8.2) and not (s < 4.9 and FEET <= y < 160):
                G[298, y, z] = SMOOTH
    for x in range(299, 331):
        for z in range(-153, -134):
            s = abs(off(z))
            if s > 6.6:
                G[x, 161, z] = SMOOTH                                                       # the aisles' ceiling
            elif s > 4.4:
                G[x, 160, z] = G[x, 161, z] = SMOOTH                                        # the beam on the pillars
    A = np.radians(np.linspace(0, 180, 17))
    for a, b in zip(A, A[1:]):                                                              # the barrel of glass: sixteen flat panes round, one a block long
        p, q = (np.array([0, 162 + 5.75 * np.sin(t), CZ + 5.75 * np.cos(t)]) for t in (a, b))
        m = (p + q) / 2
        for x in range(299, 331):
            trim.pane(m + X * (x + .5), X, q - p, trim.unit(m - [0, 162, CZ]), 1, np.linalg.norm(q - p))
    for x in (331, 332):                                                                    # the end wall and the round recess over the door
        for k in range(-8, 9):
            for h in range(-2, 9):
                if np.hypot(k, max(0, h + .5)) < 8.2:
                    G[x, 162 + h, -144 + k] = SMOOTH
    for x in (299, 330):
        for k in range(-6, 7):
            if abs(k) < 4.4:
                G[x, 161, -144 + k] = SMOOTH
    for x in (299.55, 330.45):                                                              # the two ends' round stone frames
        for r in (3.55, 4.75):
            trim.arc(np.array([x, 162, CZ]), Z * r, UP * r, X, 0, 180, 1.2, .8, 'stone', step=1.4)
    for x in (305.5, 312.6, 319.9, 327.0):
        trim.arc(np.array([x, 162, CZ]), Z * 5.35, UP * 5.35, X, 0, 180, .42, .42, 'steel')
    trim.bar(np.array([300, 167.75, CZ]), np.array([330, 167.75, CZ]), UP * -1, .42, .42, 'steel')
    # the beds
    for x, z in cells:
        s = abs(off(z))
        if any(np.hypot(x + .5 - c, 13.9 - s) < r for c, r in BEDS) and x < 329:
            for y in (FEET, FEET + 1):
                G[x, y, z] = SMOOTH
    bed = {(x, z) for x, z in cells if (x, FEET + 1, z) in G and abs(off(z)) > 2}
    for x, z in bed:
        if all((x + a, z + b) in bed or abs(off(z + b)) > 9.6 or x + a < 299 for a, b in kit.FLAT):
            G[x, FEET + 1, z] = MOSS
    for x in (300, 307, 316, 325):
        for s in (-6, 6):
            for y in (FEET, FEET + 1):
                for a in (-1, 0, 1):
                    for b in (-1, 0, 1):
                        if a * b == 0 or (x + a, -144 + s + b) not in bed:
                            G.pop((x + a, y, -144 + s + b), None)
            gate.pillar((x, -144 + s), FEET, TOP - 1)
    # ruinPlanter03: three round beds down the middle
    for i, (x, r) in enumerate(((304, 2.3), (310, 2.3), (317, 2.3))):
        c = (x + .5, CZ)
        if i:
            round_level(c, 1.6, FEET, SMOOTH)
            G[x, FEET, -144] = MOSS
            kit.KEEP.add((x, FEET + 1, -144))
            for d in (*kit.FLAT, (0, 0)):
                G[x + d[0], FEET + 1, -144 + d[1]] = TEAL
            if i == 2:
                G.pop((x, FEET + 2, -144), None)
        else:
            kit.lay(disc(c, 1.6), (FEET - 1,), MOSS)
        trim.arc(np.array([c[0], FEET + .06, c[1]]), X * r, Z * r, UP, 0, 360, .4, .28, 'steel', step=.9)
    tunnel(331, 334, -144, west=2)
    CLEAR.update((x, y, z) for x in range(298, 331) for z in range(-148, -139) for y in range(FEET, FEET + 4) if 1.9 < abs(off(z)) < 3.2)
    lamps({(x, z) for x, z in cells if abs(off(z)) < 3}, 163, 4)
    for p in [p for p in G if p in old]:                                                     # the foyer's blocks stay the foyer's
        del G[p]


# --- the hall of the miniatures ---

def stone_bar(pts, wide, high, out):
    side = [np.cross(np.asarray(pts[min(i + 1, len(pts) - 1)]) - np.asarray(pts[max(0, i - 1)]), out) for i in range(len(pts))]
    trim.line(pts, side, [np.asarray(out, float)] * len(pts), wide, high, 'stone')


def tower(p, r, h, roof='steel'):
    """one of labyMiniature's round towers: a stone shaft, a bronze rim, a stepped dome"""
    p = np.asarray(p, float)
    trim.bar(p, p + UP * h, X, 2 * r, 2 * r, 'stone')
    trim.bar(p + UP * (h - .06), p + UP * (h + .06), X, 2.5 * r, 2.5 * r, 'copper')
    for k, w in enumerate((2.1, 1.5, .7)):
        trim.bar(p + UP * (h + .06 + .62 * r * k), p + UP * (h + .06 + .62 * r * (k + 1)), X, w * r, w * r, roof)


def bridge(p, q, r):
    """a small arch from p to q with a deck on it"""
    p, q = np.asarray(p, float), np.asarray(q, float)
    d = trim.unit(q - p)
    trim.arc((p + q) / 2, d * r, UP * r, np.cross(d, UP), 0, 180, .1, .22, 'stone', step=.3)
    trim.bar(p + UP * (r + .08), q + UP * (r + .08), UP, .24, .08, 'stone', step=2)


def town(c, y, kind, out=(0, 1)):
    """the miniature in one glass: the same three stand in all of them, so that they share their parts"""
    m = np.array([c[0], y, c[1]], float)
    n = np.array([out[0], 0, out[1]], float)
    t = np.cross(UP, n)
    if kind == 0:
        tower(m + t * .22 - n * .15, .2, .85)
        tower(m - t * .3 + n * .2, .13, .45, 'copper')
        bridge(m - t * .3 - n * .1, m + t * .2 - n * .1, .22)
    elif kind == 1:
        tower(m - n * .1, .26, .5)
        tower(m + t * .42 + n * .15, .11, .7, 'copper')
        tower(m - t * .4 + n * .22, .12, .3, 'copper')
    else:
        tower(m - t * .3 - n * .1, .17, 1.05, 'copper')
        tower(m + t * .3 + n * .05, .22, .4)
        trim.bar(m - t * .1 + n * .32, m + t * .45 + n * .32, UP, .16, .14, 'stone')
    log['miniatures'] += 1


HOODS = []


def hood(wall_at, y, out, r=2.35, kind=0):
    """labyPlanter_glass02: half a round glass hood against a wall, on a low half round step"""
    n = np.array([out[0], 0, out[1]], float)
    t = np.cross(UP, n)
    m = np.array([wall_at[0], y + 1, wall_at[1]], float)
    HOODS.append(wall_at)
    trim.arc(m - UP * .52, t * (r - .3), n * (r - .3), UP, 0, 180, 1.0, .96, 'stone', step=1.2)
    for x, z in disc(wall_at, 1.6):
        d = (np.array([x + .5, 0, z + .5]) - [m[0], 0, m[2]]) @ n
        if d > 0:
            G[x, y, z] = MOSS
    trim.hood(m, t, n, r, 0, 2.2, 180, rib=.16)
    trim.arc(m + UP * .06 + n * .03, t * r, n * r, UP, 0, 180, .28, .2, 'steel', step=1.2)
    trim.arc(m + n * .16, t * r, UP * 2.25, n, 0, 180, .3, .3, 'steel', step=1.2)
    for k, s in ((kind, -1.0), (kind + 1, 1.0)):
        town(np.floor((m + t * s + n * .9)[[0, 2]]) + .5, y + 1, k % 3, out)
    kit.KEEP.update((x, y + h, z) for x, z in disc(wall_at, r) for h in range(1, 4))
    log['half hoods'] += 1


def glass_pillar(cell, kind):
    x, z = cell
    c = (x + .5, z + .5)
    kit.lay(disc(c, 1.6), (FEET - 1,), SMOOTH)
    ring_on_floor(c, 1.5, 3.0)
    round_level(c, 1.6, FEET, SMOOTH)
    for y in (155, 156):
        round_level(c, 1.6, y, SMOOTH)
    for y in (157, 158):
        for a, b in ((0, 0), *kit.FLAT):
            G[x + a, y, z + b] = SMOOTH
    for y in (159, 160):
        round_level(c, 1.6, y, SMOOTH)
    for y in range(152, 155):
        for a, b in disc(c, 1.6):
            G.pop((a, y, b), None)
        for k in range(8):
            a = np.pi / 4 * k
            n = np.array([np.cos(a), 0, np.sin(a)])
            trim.pane(np.array([c[0], y + .5, c[1]]) + n * 1.12, np.array([-n[2], 0, n[0]]), UP, n, 2 * 1.12 * np.tan(np.pi / 8), 1)
    town(c, 152, kind)
    G[x, 154, z] = LIGHT % 14
    for y in (152.1, 154.9):
        trim.arc(np.array([c[0], y, c[1]]), X * 1.22, Z * 1.22, UP, 0, 360, .26, .2, 'steel')
    kit.KEEP.update((a, y, b) for a, b in disc(c, 1.6) for y in range(152, 155))
    # its boughs, up to the skylight
    done = []
    for p in parts('labyBlock_CubeTall01', lambda p: 'pillars/pillar' in p['path'] and p['lo'][1] > 156.5):
        d = np.array([p['mid'][0] - c[0], p['mid'][2] - c[1]])
        if not .8 < np.hypot(*d) < 4.6:
            continue
        a = np.degrees(np.arctan2(d[1], d[0]))
        if any(abs((a - b + 180) % 360 - 180) < 35 for b in done):
            continue
        done.append(a)
        u = np.array([np.cos(np.radians(a)), 0, np.sin(np.radians(a))])
        m = np.array([c[0], 0, c[1]])
        stone_bar([m + u * r + UP * y for r, y in ((.7, 157.3), (1.7, 158.0), (2.7, 158.8), (3.7, 159.6), (4.6, 160.5))], .9, .8, UP)
        log['boughs'] += 1
    log['glass pillars'] += 1


def hall():
    floor(HALL)
    border = straight(HALL, HALL_BOWS, 2)
    kit.lay(HALL - border, (FEET - 1,), ICE)
    kit.lay(HALL, (FEET - 3,), SMOOTH)
    walls(HALL, FEET - 3, 162)
    kit.lay(HALL, (161,), SKY)
    kit.lay(border, (160, 161), SMOOTH)
    for b in HALL_BOWS:
        curve(b, FEET, 160)
        sill(b, FEET - .03, 1.94, .11)
        sill(b, 160, 1.94, .9)
    for i, c in enumerate(PILLARS):
        glass_pillar(c, i)
    for (x, z), out, kind in (((355, -151.5), (-1, 0), 0), ((355, -143.0), (-1, 0), 1), ((340.0, -135), (0, -1), 2), ((348.0, -135), (0, -1), 0)):
        kit.lay([q for q in disc((x, z), 2.6) if q in HALL], (FEET - 1,), SMOOTH)
        a = np.degrees(np.arctan2(out[1], out[0]))
        ring_on_floor((x, z), 2.4, 3.5, a - 90, a + 90)
        hood((x, z), FEET, out, kind=kind)
    for c in ((342, -169), (353, -169), (335, -136)):                                         # labyrinthPillar01 in three corners
        gate.pillar(c, FEET, TOP - 1)
    lamps(HALL - border, 159, 4)
    for x, z in ((343, -160), (352, -160), (343, -144)):
        G.setdefault((x, 157, z), LIGHT % 13)
    # the stack of slimes on its two round steps
    c = (349.5, -157.5)
    round_level(c, 1.6, FEET, SMOOTH)
    kit.lay(disc(c, 1.6), (FEET - 1,), SMOOTH)
    ring_on_floor(c, 1.4, 2.1)
    for x, z in HALL:                                                                       # the glass floor glows
        if x % 3 == 0 and z % 3 == 0:
            G.setdefault((x, FEET - 2, z), LIGHT % 13)
    for y, wide, kind, turn in ((152, 2.3, 'smiling', 12), (154, 1.8, 'laughing', 11), (155, 1.3, 'smiling', 13)):
        STATUES[349, y, -158] = (kind, wide, turn)


STATUES = {}


# --- the room of the way out ---

def portal_room():
    box_ = {(x, z) for x, z in VAULT}
    floor(box_)
    walls(box_, FEET - 2, 163)
    out = lambda x, z: np.hypot(x + .5 - 347.5, max(0, abs(z + .5 + 183) - 1.3))
    for x, z in grow(box_, 1):
        for h in range(8):
            v = lambda x, z, h: (out(x, z) / 7.1) ** 2 + ((h + .5) / 6.4) ** 2 <= 1
            if v(x, z, h) and not all(v(x + a, z + b, h + e) for a, e, b in wall.ROUND if h + e >= 0):
                G[x, 163 + h, z] = GLASS
        if out(x, z) > 6.0:
            G.setdefault((x, 163, z), SMOOTH)
    for x, z in box_:
        if out(x, z) > 6.3:
            G[x, 162, z] = SMOOTH
    # the passage behind the unstable wall, a stone ring round it towards the hall
    for x in range(341, 355):
        for z in range(-175, -170):
            for y in range(FEET - 3, 163):
                hole = 345 <= x <= 350 and FEET <= y <= 156
                if hole:
                    G.pop((x, y, z), None)
                    CLEAR.add((x, y, z))
                else:
                    G.setdefault((x, y, z), SMOOTH)
    for x in range(341, 355):
        for y in range(FEET, TOP):
            s, h = abs(x + .5 - 348), y + .5 - 154.4
            r = s if h < 0 else np.hypot(s, h)
            if 3 < s < 5 and h < 0 or h > 0 and r < 5.2 and not (s < 3 and y <= 156):
                if (x, -170) in HALL:
                    G[x, y, -170] = SMOOTH
    CLEAR.update((x, y, z) for x in range(345, 351) for z in range(-190, -166) for y in range(FEET, 155))
    for x in (342, 353):
        for z, r in ((-187, 2.4), (-183, 2.0), (-179, 2.4)):
            c = (x + .5, z + .5)
            round_level(c, r, FEET, SMOOTH)
            for a, b in disc(c, r - 1):
                if (a, b) in box_:
                    G[a, FEET, b] = LILAC
        for z in (-190, -176):
            gate.pillar((x, z), FEET, 161)
    terr.ring(9, (347, FEET, -183), 'up', over=True)
    for x, z in list(G_walls(box_)):
        G.setdefault((x, FEET, z), SMOOTH)
    for z in (-185, -179):
        for x, side in ((341, 'east'), (353, 'west')):
            G[x, 155, z] = f'{L}capsule_lamp[facing={side}]'
    lamps(box_, 164, 4)


def G_walls(cells):
    return grow(cells, 1) - cells - {(x, z) for x in range(345, 351) for z in (-175, -176)}


# --- the room of the tanks ---

def tank(circle, back, y0, plants):
    """a bowed glass front, earth and trees behind it"""
    c, r, a0, a1 = circle
    cells = {(x, z) for x, z in disc(c, r - .15) if (x, z) not in ROOM and (x, FEET, z) not in ROUND_WALL and back(x + .5, z + .5) and not (gate_wall(x))}
    for x, z in grow(cells, 1) - cells:
        for y in range(FEET - 2, 162):
            if (x, z) not in ROOM and (x, y, z) not in ROUND_WALL:
                G.setdefault((x, y, z), SMOOTH)
    for x, z in cells:
        for y in range(FEET - 2, 161):
            G.pop((x, y, z), None)
        for y in range(FEET - 2, y0):
            G[x, y, z] = SMOOTH
        G[x, y0 - 1, z] = MOSS
        G[x, 160, z] = SMOOTH
    inside = sorted(cells, key=lambda q: -min(np.hypot(q[0] - a, q[1] - b) for a, b in grow(cells, 1) - cells))
    x, z = inside[0]
    G[x, 158, z] = LIGHT % 14
    for (x, z), kind in plants:
        if (x, z) not in cells:
            x, z = min(cells, key=lambda q: np.hypot(q[0] - x, q[1] - z))
        with trees.place('cypress' if kind == 'cypress' else 'ball', (x, y0, z), 5, 1.6 if kind == 'cypress' else 3.7):
            if kind == 'cypress':
                G[x, y0, z] = kit.LOG % 'y'
                for h in range(1, 5):
                    for a, b in ((0, 0), *kit.FLAT) if h < 3 else ((0, 0),):
                        if (x + a, z + b) in cells:
                            kit.leaf((x + a, y0 + h, z + b), TEAL)
            else:
                for h in range(2):
                    G[x, y0 + h, z] = kit.LOG % 'y'
                for a, b in disc((x + .5, z + .5), 1.6):
                    for h in (2, 3):
                        if (a, b) in cells and (h == 2 or abs(a - x) + abs(b - z) < 2):
                            kit.leaf((a, y0 + h, b), BLUE)
    for x, z in cells:
        if (x, y0, z) not in G:
            G[x, y0, z] = TEAL if (x * 5 + z * 3) % 7 == 0 else TUFT
    log['glass tanks'] += 1


def gate_wall(x):
    return x > 373 or x < 360


def tank_room():
    floor(ROOM)
    walls(ROOM, FEET - 2, 162)
    kit.lay(ROOM, (160,), SKY)
    kit.lay(straight(ROOM, ROOM_BOWS, 1), (159, 160), SMOOTH)
    for i, b in enumerate(ROOM_BOWS):
        curve(b, FEET, 159, range(FEET + 2, 159) if i in (1, 3) else ())
        sill(b, FEET - .01, 1.1, 1.0)
        sill(b, 159.05, 1.15, .9)
    tank(NORTH_TANK, lambda p, q: np.hypot(p - 364.74, q + 176.71) > 4.4, 153, (((364, -171), 'cypress'), ((367, -171), 'tree')))
    tank(SOUTH_TANK, lambda p, q: q < -157 or np.hypot(p - 372.9, q + 155) > 2.6, 153, (((372, -159), 'tree'),))
    lamps(ROOM, 158, 5)
    G.setdefault((366, 156, -164), LIGHT % 13)


# --- the bay towards the museum ---

def bay():
    """two deep arches one behind the other, round over the way, level over the bank to the south"""
    def under(x, z, y, lift):
        p, h = z + .5 + 166.8, y + .5 - 154.7 - lift
        if p < 4.2:
            return np.hypot(p, max(0, h)) < 6.7 if p < 0 or h > 0 else True
        c = np.hypot(z + .5 + 156.5, y + .5 - 167.3 - lift) > 9.7 if z < -156 else True       # the S curve, its middle above
        return c and h < 9.7 and (z < -156 or h < 2.9)
    for x in range(379, 388):
        lift = 0 if x < 383 else 1
        for z in range(-176, -151):
            for y in range(FEET - 2, 167 + lift):
                if y < FEET:
                    G[x, y, z] = SMOOTH
                    continue
                free = under(x, z, y, lift) and z > -174 and (z < -154 or x > 382)
                if free:
                    G.pop((x, y, z), None)
                elif not all(under(x, z + a, y + b, lift) is False for a in (-3, 0, 3) for b in (-3, 0, 3)) or z < -173 and y < 164 or z > -155 and x < 383 and y < 161:
                    G.setdefault((x, y, z), SMOOTH)
    grass = {(x, z) for x in range(379, 387) for z in range(-173, -154) if not -172 < z + .5 < -162.6}
    kit.lay(grass, (FEET - 1,), MOSS)
    for z in (-171.5, -162.75):
        trim.bar(np.array([379.2, FEET + .08, z]), np.array([387.8, FEET + .08, z]), UP, .4, .28, 'steel')
    for x, y, z in ((380, 151, -174), (381, 151, -174), (380, 152, -174)):
        G[x, y, z] = SMOOTH
    CLEAR.update((x, y, z) for x in range(379, 388) for z in range(-170, -163) for y in range(FEET, FEET + 5))
    trim_disc((384.5, 162.6, -166.5))


def trim_disc(p):
    x, y, z = p
    G.setdefault((int(x), int(y) - 1, int(np.floor(z))), LIGHT % 15)


# --- trims, plants, stones ---

def trims():
    for t in TRIMS:
        path, at = t['path'], np.array(t['at'], float)
        if re.search('labyMiniature|entryHallway/roof|pillars/|Main Nav/other|floorTrim/labyTrim_box01_b_0 \\([23]\\)|portal|Portal', path):
            continue
        if at[1] < 152 and np.hypot(at[0] - 347.5, at[2] + 182.5) < 5.5:
            continue                                                                         # the portal's own ring is there
        if at[1] < 152.6 and any(np.hypot(*((trim.ends(t)[0] + trim.ends(t)[1])[[0, 2]] / 2 - c)) < 3.6 for c in HOODS):
            continue                                                                         # the hoods have their own
        t = dict(t)
        m = np.array(t['m'])
        level = abs(m[1, 1]) > .9 * np.linalg.norm(m[:, 1])
        if at[0] < 331 and not level:                                                         # on the colonnade's two walls
            north = at[2] < CZ
            t['at'] = [at[0], at[1], -152.72 if north else -134.28]
        elif level and at[1] < 152 and at[0] < 358 and at[2] > -169:
            t['at'] = [at[0], FEET - .12 if t['kind'].startswith('box') else FEET - .02, at[2]]
        elif level and 159.5 < at[1] < 161 and at[0] < 358:
            t['at'] = [at[0], 159.72, at[2]]
        elif at[0] > 358 and level and 158 < at[1] < 160:
            t['at'] = [at[0], 158.7, at[2]]
        if at[0] > 378:
            continue
        trim.sr2(t)
        log['trims of SR2'] += 1
    for x, z, k in ((328.6, CZ, -1), (373.0, -166.5, -1)):                                    # the bronze line round the doorways' rings
        m = np.array([x, 153.8, z])
        trim.arc(m, Z * 5.2, UP * 5.2, X * k, 0, 180, .5, .5, 'steel')


def hung():
    for x, z in ((303, -150), (312, -150), (321, -150), (303, -138), (312, -138), (321, -138)):
        if (x, 161, z) in G:
            gate.lamp(x, z, 161, 155)
    for x, z, foot in ((371, -170, 154), (371, -164, 154)):
        gate.lamp(x, z, 160 if (x, 159, z) not in G else 159, foot)


POT = {'01': 'low', '02': 'round', '03': 'round', '04': 'round'}


def plants():
    for p in parts(r'mesh_labyPottery0\d(B)?'):
        x, z = int(np.floor(p['mid'][0])), int(np.floor(p['mid'][2]))
        if x < 299:
            continue
        shape = POT[p['mesh'][-2:].strip('B') if p['mesh'][-1] != 'B' else p['mesh'][-3:-1]]
        on = lambda q: q not in G and 'copper_trim' in G.get((q[0], FEET, q[2]), '') and any(
            min(a, b) < kit.bearing(q[0], q[2], c) < max(a, b) and (.35 < far(q[0], q[2], c) - r < .75 if u else .35 < r - far(q[0], q[2], c) < .75) for c, r, a, b, u in ROOM_BOWS)
        at = kit.spot((x, FEET + 1, z), on, 2, 0, 0) if 360 < x < 373 and p['lo'][1] > 151.9 else None
        if at:
            G[at] = f'{L}pot_{shape}[plant=blue]'
            log['pots on the ledges'] += 1
            continue
        kit.pot(POT[p['mesh'][-2:].strip('B') if p['mesh'][-1] != 'B' else p['mesh'][-3:-1]], (x, int(round(p['lo'][1])), z), 'blue')
    for p in parts(r'labyTree01[bc]_leaves_LOD00'):
        if p['mid'][0] > 340:
            continue
        x, y, z = (int(np.floor(v)) for v in p['mid'])
        z = min(-137, z) if z > -144 else max(-152, z)
        z = max(z, -136) if False else z
        at = next(((x + a, FEET + 2, z + b) for a, b in sorted(((a, b) for a in range(-2, 3) for b in range(-2, 3)), key=lambda q: np.hypot(*q))
                   if G.get((x + a, FEET + 1, z + b)) == MOSS and (x + a, FEET + 2, z + b) not in G), None)
        if at is None:
            log['no place for a tree'] += 1
            continue
        with trees.round_tree(p, parts):
            big = p['size'][0] > 3.4
            for h in range(3 if not big else 4):
                G[at[0], at[1] + h, at[2]] = kit.LOG % 'y'
            r, lo = (2.2, 155) if big else (1.6, 154)
            for a, b in disc((at[0] + .5, at[2] + .5), r + .1):
                for h in range(lo, lo + (4 if big else 3)):
                    v = (h + .5 - lo - (1.4 if big else 1.1)) / (2.4 if big else 1.8)
                    if (far(a, b, (at[0] + .5, at[2] + .5)) / (r + .3)) ** 2 + v * v < 1 and abs(off(b)) < 9.6:
                        kit.leaf((a, h, b), BLUE)
        log['blue trees'] += 1
    for p in parts(r'FieldsTree0\d(_0)?', lambda p: 'Mini' not in p['path'] and not 361 < p['mid'][0] < 370):
        trees.cypress((int(np.floor(p['mid'][0])), int(round(p['lo'][1])), int(np.floor(p['mid'][2]))), min(8, max(4, round(p['size'][1]))), min(2.6, p['size'][0]), p['size'])
    for p in parts(r'fieldsBush0\d(_0)?(_LOD0)?', lambda p: 'Mini' not in p['path']):
        if (abs(p['mid'][2] - CZ) > 3 or p['mid'][0] > 335) and not 359 < p['mid'][0] < 374:
            kit.bush((int(np.floor(p['mid'][0])), int(round(p['lo'][1] + .4)), int(np.floor(p['mid'][2]))), max(p['size'][0], p['size'][2]))
    for x, y, z in sorted(p for p, v in G.items() if v in (MOSS, LILAC)):
        p = (x, y + 1, z)
        if p in G or p in kit.KEEP:
            continue
        v = random.random()
        if G[x, y, z] == LILAC:
            G[p] = 'mcslime:ss_pink_tuft' if v < .6 else TUFT
        elif v < .62 and not (y == FEET - 1 and x < 330):
            G[p] = POPPY if v < .06 else TUFT
        elif y == FEET - 1 and x < 330:
            G[p] = TUFT
    for p in parts(r'decoFieldsVines(Thin)?\d\d[BC]?(_\w*)?', lambda p: 'Mini' not in p['path']):
        if p['size'][1] > 1.2 and not 361 < p['mid'][0] < 375:
            wide = max(p['size'][0], p['size'][2])
            kit.drape('blue_ivy' if 'Purple' in p['material'] else 'ivy', int(np.floor(p['mid'][0])), int(round(p['hi'][1])), int(np.floor(p['mid'][2])), round(p['size'][1]) + 1, 1.4 if 'Thin' in p['mesh'] else max(2.0, wide * .9))
    for p in parts(r'decoFieldsRock0[67].*|ruinRockRubble0\d.*', lambda p: 'Mini' not in p['path'] and p['size'][0] > .9):
        kit.boulder('pebbles', (int(np.floor(p['mid'][0])), round(p['lo'][1]), int(np.floor(p['mid'][2]))), 1)


BUILT = set()


def built(name):
    o = json.load(open(f'{kit.BLD}/{name}_mechs.json', encoding='utf-8'))['origin_mod_y100']
    return {tuple(p) for p in (check_building.load(f'{kit.BLD}/{name}.nbt')[1] + np.array(o)).tolist()}


def build():
    random.seed(14)
    kit.measured(NAME)
    BUILT.update(built('terr_gate'))
    hall()
    colonnade()
    tank_room()
    portal_room()
    tunnel(355, 358, -162, west=1)
    tunnel(373, 378, -167, west=0)
    bay()
    kit.KEEP.update(CLEAR)
    wall.tidy_seams()
    for p in [p for p in G if p in BUILT]:
        del G[p]
    trims()
    held = trim.place(G)
    G.update(held)
    log['cells of trims and panes'] = len(held)
    hung()
    for p in kit.bumps():
        del G[p]
    for x, z in HALL:                                                                       # no hole in the glass floor (two cells were taken for lone bumps)
        if (x, FEET - 1, z) not in G:
            G[x, FEET - 1, z] = ICE
            log['holes in the glass floor closed'] += 1
    plants()
    green(HALL, 160, [((x + .5, z + .5), 4.2) for x, z in PILLARS])
    green({(x, z) for x, z in HALL if (x, 160, z) in G}, 159, [((341.5, -160), 3), ((354.5, -148), 3)])
    green({(x, z) for x in range(299, 331) for z in range(-151, -136) if G.get((x, 160, z)) == SMOOTH}, 159, [])
    for (x, y, z), (kind, wide, turn) in STATUES.items():
        G[x, y, z] = f'mcslime:ruin_slime_statue_{kind}[pose=floor,rotation={turn}]{{id:mcslime:ruin_slime_statue,Scale:{wide},Tilt:0}}'
    for p in [p for p in G if p in BUILT]:
        del G[p]


def lists():
    return {
        'sr2_cell': 'zoneLabyrinth_Terrarium/cellTerrarium_HallsOfLore（不含第二間屋頂上的大圓頂：只有從外面才看得到，算遠景）',
        'build_note': 'scripts/sr2/terr_hall_70.py：牆的弧線圓心、半徑照 SR2 模型量。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'西': '長柱廊西門接第 3 棟的圓廳：x 298、z -148..-140、腳高 151。',
                   '東': '兩層大拱接微縮博物館（第 5 棟）：x 387、z -174..-154、腳高 151。',
                   '北': '傳送門小間沒有別的出口。'},
        'mechs': [
            {'kind': 'unstable_wall（不穩定牆，後面是傳送門小間）', 'sr2_node': 'Constructs/Discordant Wall (3)', 'at': (345, FEET, -172), 'block': 'mcslime:unstable_wall',
             'cells': '6×6 一層：x 345..350、y 151..156、z -172', 'note': '要用大鐘震破。不在主線上。'},
            {'kind': 'portal（回程傳送門 LabyrinthPortal_staticDown）', 'sr2_node': 'Constructs/LabyrinthPortal_staticDown', 'at': (347, FEET, -183),
             'note': '圓形地面傳送門，直徑 9 的銅環已經在 nbt 裡。通到哪裡不確定（SR2 的節點叫 TeleportTrigger_Terrarium）。'}]}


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
    start = (302, FEET, -141)
    seen, lost = kit.reach(start)
    print('from the foyer one can walk to', len(seen), 'and not back from', len(lost), sorted(lost)[:8], 'as far as the museum:', any(p[0] > 386 for p in seen), 'portal room:', any(p[2] < -176 and p[0] < 356 for p in seen))


def main():
    build()
    trees.swap(NAME, lists()['mechs'])
    print(dict(log))
    check()
    kit.write(NAME, lists())
    trim.write()


if __name__ == '__main__':
    main()
