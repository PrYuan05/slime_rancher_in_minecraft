"""Terrarium 9, the overgrown passage behind the Hunter's door (SR2 zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_Jungle_OvergrownPassage) at
70%: a glass passage inside a greenhouse, both bent by 45 degrees about the same middle line. West of the passage lies a garden with the unstable
wall to the music room and, under a curtain of vines, the way on to the south; east of it a wild bed below a planter; its south end has caved in.

Run from the root of the repo, after the museum: python -I scripts/sr2/terr_weeds_70.py
It also writes terr_hunter_door: the round door's leaf, which stands askew, for the mechanism to put in and take away.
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
import terr_gate_70 as gate
import terr_gazebo_70 as gaz
import terr_hall_70 as hall
import terr_museum_70 as mus
import terr_wall_70 as wall
from dream_kit import G, HERE, LOG_ as log, MOSS, ROCK, SMOOTH
from terr_gate_70 import CLEAR
from terr_gazebo_70 import LIGHT, SLAB, solid
from terr_hall_70 import TUFT, X, Z, parts
from terr_wall_70 import UP

NAME, DOOR = 'terr_weeds', 'terr_hunter_door'
FEET = 147
BEND, R, S0 = np.array([414.0, -98.5]), 27.5, 17.5                                          # the middle line: straight from z -81 to the bend, a quarter of a half circle, straight
S1, END = S0 + R * np.pi / 4, 521.0                                                        # where it is straight again; x - z on the wall with the door
S2 = S1 + (END - (BEND[0] - BEND[1])) / 2 ** .5
IN, SPRING = 5.0, 154                                                                       # the passage: half its width, where its round top begins
OUT, HIGH, EDGE = 13.5, 155, np.radians(62)                                                 # the greenhouse; its vault is stone up to EDGE from the west, then glass
SOUTH = -82                                                                                 # the first cells of the south wall
FRAMES = [5.5, 11.5, 17.5] + [S0 + (S2 - S0) * k / 5 for k in range(1, 5)]
GAPS = {(-1, 3): 99, (1, 0): 99, (1, 1): 99, (1, 5): 153}                                    # (side, bay) without glass below the round top: one walks in and out there
HOLE = [(z, y) for z in range(-101, -95) for y in range(FEET, FEET + 6)]                     # the unstable wall's
EXIT = [(x, y) for x in range(375, 382) for y in range(FEET, FEET + 7)]
HUNTER = np.array([399.75, 149.65, -121.75])                                                 # the middle of the round door on that wall
NE, SE = np.array([1, 0, -1.]) / 2 ** .5, np.array([1, 0, 1.]) / 2 ** .5                     # out through the door, and along its wall
AIR = gaz.AIR
AIR.clear()
gaz.TOP.clear()
gaz.C, gaz.DECK = (0, 0), 999
mus.air = foyer.air = air = gaz.air


def at(s, u, y=0.0):
    """the point `s` along the middle line and `u` to the east of it"""
    if s <= S0:
        return np.array([386.5 + u, y, -81.0 - s])
    a = min((s - S0) / R, np.pi / 4)
    p = np.array([BEND[0] - (R - u) * np.cos(a), y, BEND[1] - (R - u) * np.sin(a)])
    return p + NE * max(0, s - S1)


def su(x, z):
    """the other way round, for a cell"""
    x, z = x + .5, z + .5
    if z > BEND[1]:
        return -81.0 - z, x - 386.5
    a = np.arctan2(BEND[1] - z, BEND[0] - x)
    if a < np.pi / 4:
        return S0 + R * a, R - np.hypot(x - BEND[0], z - BEND[1])
    p = np.array([x, 0, z]) - at(S1, 0)
    return S1 + p @ NE, p @ SE


def side(s):
    return trim.unit(at(s, 1) - at(s, 0))


def inside(x, z):
    return z < SOUTH and x - z < END


PLAN = {(x, z): su(x, z) for x in range(355, 432) for z in range(-150, -78)}


def shade(d):
    return 'wall%d' % (60 if abs(d[0]) > .88 else 80 if abs(d[2]) > .88 else 70)


def sheet(us, s0, s1, glass, long=1.15):
    """flat pieces between two neighbouring points (u, y) of a cross section, from s0 to s1"""
    (u0, y0), (u1, y1) = us
    cuts = [s0]
    for a, b in ((s0, min(s1, S0)), (max(s0, S0), s1)):
        if b - a > .05:
            stretch = 1 if b <= S0 else (R - min(u0, u1)) / R
            n = max(1, round((b - a) * stretch / long - (.0 if not glass else -.35)))
            cuts += [a + (b - a) * k / n for k in range(1, n + 1)]
    for a, b in zip(cuts, cuts[1:]):
        P = [at(a, u0, y0), at(b, u0, y0), at(a, u1, y1), at(b, u1, y1)]
        m = sum(P) / 4
        along, up = P[1] + P[3] - P[0] - P[2], P[2] + P[3] - P[0] - P[1]
        w = side((a + b) / 2)
        d = trim.unit(np.cross(along, up))
        d = d if d @ (at((a + b) / 2, 0, HIGH) - m) > 0 else -d
        wide, high = max(np.linalg.norm(P[1] - P[0]), np.linalg.norm(P[3] - P[2])), np.linalg.norm(up) / 2
        if glass:
            trim.pane(m, along, up, d, wide, high)
            continue
        trim.box(m - d * .0625, along, up, d, (wide / 2 + .012 * (S0 - .1 < a and b < S1 + .1), high / 2 + .012 * (abs(d[1]) > .05), .0625), shade(d) if abs(d[1]) < .05 else 'wall60', (0, 0, 0, 0, 0, 1))
        for i in np.linspace(.03, .97, 9):
            for j in np.linspace(.03, .97, 9):
                q = P[0] + (P[1] - P[0]) * i + (P[2] - P[0]) * j
                q = tuple(np.floor(q - d * .02).astype(int).tolist())
                G.pop(q, None)
                hall.ROUND_WALL.add(q)


def shell():
    for (x, z), (s, u) in PLAN.items():
        museum = (x, z) in mus.ROOM
        if not inside(x, z):
            if z <= SOUTH + 2 and x - z < END + 3 and -OUT - 2.4 < u < OUT + 3.9 and not museum:
                for y in range(FEET - 3, 171):
                    G[x, y, z] = SMOOTH
            continue
        if -OUT - 2.4 < u < OUT + 3.9:
            for y in range(FEET - 3, FEET):
                G[x, y, z] = MOSS if y == FEET - 1 else SMOOTH
        if -OUT < u < OUT:
            top = HIGH + np.sqrt(OUT ** 2 - u ** 2)
            AIR.update((x, y, z) for y in range(FEET, int(top + .5)))
        for y in range(FEET, 171) if -OUT - 2.4 < u < 0 else ():
            h = y + .5 - HIGH
            r = np.hypot(u, max(h, 0))
            if OUT < r < OUT + 2.4 and np.arctan2(max(h, 0), -u) < EDGE + .03:
                G[x, y, z] = SMOOTH
    sheet_ = [(-OUT * np.cos(a), HIGH + OUT * np.sin(a)) for a in np.linspace(0, EDGE, 13)]
    first = -81.0 - SOUTH
    for a, b in zip(sheet_, sheet_[1:]):                                                     # the stone part of the vault
        sheet((a, b), first + .5, S0, False)
        sheet((a, b), S0, S2, False)
    for y in range(FEET, HIGH):                                                              # the bent part of the west wall
        sheet(((-OUT, y), (-OUT, y + 1)), S0, S2, False)
    arc = [(-OUT * np.cos(a), HIGH + OUT * np.sin(a)) for a in np.linspace(EDGE, np.pi, 16)]
    for a, b in zip(arc, arc[1:]):
        sheet((a, b), first + .5, S0, True, 2)
        sheet((a, b), S0, S2, True, 1.75)
    for y in (153, 154):
        sheet(((OUT, y), (OUT, y + 1)), first + .5, S0, True, 2)
        sheet(((OUT, y), (OUT, y + 1)), S0, S2, True, 1.75)
    for u, y, out in ((-OUT * np.cos(EDGE) + .1, HIGH + OUT * np.sin(EDGE) - .2, UP), (OUT - .1, 153.1, UP)):      # the beams along the edges of the glass
        S = np.r_[np.linspace(first, S0, 9), np.linspace(S0, S2, 17)[1:]]
        trim.line([at(s, u, y) for s in S], [side(s) for s in S], [out] * len(S), .5, .45, 'steel')
    for s in (first + .35, 21.4, S2 - 3.2):                                                  # three great ribs
        w, m = side(s), at(s, 0, HIGH)
        f = np.cross(UP, w)
        trim.arc(m, -w * (OUT - .25), UP * (OUT - .25), f, 0, 180, .5, .55, 'steel', step=1.5)
        trim.bar(at(s, -OUT + .25, FEET), at(s, -OUT + .25, HIGH), f, .5, .55, 'steel', step=1.6)


def passage():
    """the glass passage in the middle, its frames, and where its panes are gone"""
    first = -81.0 - SOUTH + .4
    marks = [first, *FRAMES, S2 - .3]
    for i, s in enumerate(marks):
        w = side(s)
        f = np.cross(UP, w)
        trim.arc(at(s, 0, SPRING), -w * IN, UP * IN, f, 0, 180, .5, .5, 'steel', step=1.6)
        for k in (-1, 1):
            low = floor_at(s) if k < 0 or i not in (1, 2) else FEET
            trim.bar(at(s, k * IN, low), at(s, k * IN, SPRING), f, .5, .5, 'steel', step=1.75)
    arc = [(-IN * np.cos(a), SPRING + IN * np.sin(a)) for a in np.linspace(0, np.pi, 10)]
    for i, (s0, s1) in enumerate(zip(marks, marks[1:])):
        lo = first + .1 if i == 0 else s0
        for a, b in zip(arc, arc[1:]):
            sheet((a, b), lo, s1, True, 2 if s1 <= S0 else 1.7)
        for k in (-1, 1):
            gone = GAPS.get((k, i), 0)
            low = FEET
            for y in np.arange(low, SPRING, 1.75) if gone != 99 else ():
                if y + 1.75 > gone:
                    sheet(((k * IN, max(y, gone)), (k * IN, y + 1.75)), lo, s1, True, 2 if s1 <= S0 else 1.7)
            if not gone:
                S = np.linspace(s0, s1, 4 if s1 <= S0 else 5)
                trim.line([at(s, k * IN, FEET + .2) for s in S], [side(s) for s in S], [UP] * len(S), .5, .42, 'steel')
    log['bays of the passage'] = len(marks) - 1


def floor_at(s):
    """how high the passage's floor lies: it has heaved in the south"""
    z = -81.0 - s
    return FEET + (0 if z < -104 else 1 if z < -95 else 2 if z < -86.4 else 3)


def floor():
    """grass with worn paving, broken stone steps up to the cave-in"""
    for (x, z), (s, u) in PLAN.items():
        if not inside(x, z) or abs(u) > IN - .45:
            continue
        up = 0 if z < -104 else .5 if z == -104 else 1 if z < -95 else 1.5 if z == -95 else 2 if z < -86 else 2.5 if z == -86 else 3
        n = np.sin(x * .9 + 1.7 * np.sin(z * .5)) + np.sin(z * .8 + x * .3)
        for h in range(int(up)):
            G[x, FEET + h, z] = MOSS if h == int(up) - 1 and up % 1 == 0 and n > .35 else SMOOTH
        if up % 1:
            G[x, FEET + int(up), z] = SLAB
        if s > S2 - 3.4:
            G[x, FEET - 1, z] = SMOOTH
    for p in parts(r'decoRuinBlockPath0\d(_0)?', lambda p: p['mid'][2] < -104):
        for x in range(round(p['lo'][0]), round(p['hi'][0])):
            for z in range(round(p['lo'][2]), round(p['hi'][2])):
                if inside(x, z) and G.get((x, FEET - 1, z)) == MOSS:
                    G[x, FEET - 1, z] = SMOOTH


def hills():
    """SR2's mounds in both beds and beyond the glass, with a planter's stone face below the east glass"""
    ground = kit.rocks(NAME)
    for p, v in ground.items():
        x, y, z = p
        s, u = PLAN.get((x, z), (0, 99))
        if inside(x, z) and FEET <= y < 153 and (-OUT + .4 < u < -IN - .7 or IN + .7 < u < OUT - .6) and not (u < 0 and -104 <= z < -92.5 and x < 377) and s > 2:
            G[p] = v
    for (x, z), (s, u) in PLAN.items():
        if inside(x, z) and OUT - 1 < u < OUT + 3.9:
            for y in range(FEET - 3, 153 if u > OUT + .3 else 152):
                G[x, y, z] = SMOOTH if y < 152 else MOSS
                AIR.discard((x, y, z))
            AIR.discard((x, 152, z)) if u > OUT else None
    for y in range(FEET, 152):
        sheet(((OUT - 1, y), (OUT - 1, y + 1)), S0, S2, False)
    S = np.r_[np.linspace(1.4, S0, 9), np.linspace(S0, S2, 13)[1:]]
    trim.line([at(s, OUT - .55, 152.2) for s in S], [side(s) for s in S], [UP] * len(S), 1.0, .4, 'stone')


def open_hole(m, n, t):
    """the flat pieces of a wall that lie across the round door go"""
    trim.WAITING[:] = [w for w in trim.WAITING if not (w[3].startswith('wall') and abs((w[0] - m) @ n) < 6 and np.hypot((w[0] - m) @ t, w[0][1] - m[1]) < 3.1)]


def ends():
    """the south wall and the wall with the door: SR2's round bands of stone, the way out, the round shields, the cave-in"""
    for x, y in EXIT:
        for z in range(SOUTH, SOUTH + 3):
            G.pop((x, y, z), None)
            CLEAR.add((x, y, z))
            AIR.add((x, y, z))
    for z, y in HOLE:
        for x in (371, 372):
            G.pop((x, y, z), None)
            CLEAR.add((x, y, z))
    P = [(394 + k, -127 + k) for k in range(-10, 22)]                                        # half way through the cells of x - z = 521: every piece the same
    mus.face(P, lambda m: -NE, FEET, 169)
    for y in range(FEET, 153):                                                               # the round hole through this wall and the museum's
        for x in range(394, 408):
            for z in range(-130, -114):
                d = np.array([x + .5, y + .5, z + .5]) - HUNTER
                if -1 < d @ NE < 4 and np.hypot(d @ SE, d[1]) < 3.0:
                    G.pop((x, y, z), None)
                    AIR.add((x, y, z))
                    if np.hypot(d @ SE, d[1]) < 2.0:
                        CLEAR.add((x, y, z))
    open_hole(HUNTER, NE, SE)
    for k, (r, wide, deep) in enumerate(((2.98, .7, 1.25), (2.98, .7, 1.25), (2.98, .7, 1.25), (3.6, .55, .4))):
        trim.arc(HUNTER + NE * ((.4, 1.6, 2.8, -.2)[k]), SE * r, UP * r, NE, -52 if k < 3 else 0, 232 if k < 3 else 180, wide, deep, 'stone', step=1.15)
    for k in (-1, 1):
        p = HUNTER + SE * k * 3.62 - NE * .55
        p[1] = 0
        for y0, y1, r in ((147, 147.6, 1.15), (147.6, 148.2, .95), (148.2, 150.1, .78), (150.1, 151.9, .78), (151.9, 152.5, .95), (152.5, 153.3, 1.15)):
            for a in range(4):
                d = np.array([np.cos(a * np.pi / 4), 0, np.sin(a * np.pi / 4)])
                trim.box(p + UP * (y0 + y1) / 2, d, np.cross(UP, d), UP, (r * .924, r * .383, (y1 - y0) / 2), 'stone', (1, 1, 1, 1, 1, 1))
        q = p - NE * .86 + UP * 149.4                                                        # the lamp on it
        trim.arc(q, SE * .26, UP * .5, -NE, 0, 360, .14, .24, 'steel', step=.6)
        trim.box(q, SE, UP, -NE, (.2, .42, .08), 'lamp')
    trim.bar(HUNTER + SE * -4.6 + UP * 4.0 - NE * .3, HUNTER + SE * 4.6 + UP * 4.0 - NE * .3, UP, .9, .7, 'stone', step=1.8)
    for m, u, d in ((np.array([386.5, 154, SOUTH]), X, -Z), (np.array([399.5, 154, -121.5]), SE, -NE)):    # labyBlock_Arch_A_03, B_01, C_03: broad round bands, a step between each
        for r, wide, deep in ((12.4, .9, .4), (8.6, .9, .4), (5.55, .8, .4)):
            trim.arc(m + d * deep / 2, u * r, UP * r, d, 0, 180, wide, deep, 'stone', step=1.5)
        for k in (-1, 1):
            for r in (12.4, 8.6):
                if d @ Z < -.9 and k < 0:                                                    # the way out is there
                    continue
                trim.bar(m + d * .2 + u * k * r - UP * 7, m + d * .2 + u * k * r, d, .9, .4, 'stone', step=1.75)
    log['stone bands'] += 6
    for x in (377.5, 395.6):                                                                 # labyPipeGrate_01: a round shield with three waves
        c = np.array([x, 157.4, SOUTH - .15])
        trim.arc(c, X * 1.75, UP * 1.75, -Z, 0, 360, .4, .5, 'steel', step=1.1)
        for k in (.3, .95):
            trim.arc(c + Z * .1, X * k * 1.05, UP * k * 1.05, -Z, 0, 360, .75, .12, 'stone', step=1.0)
        for h in (-.62, 0, .62):
            w = np.sqrt(1.55 ** 2 - h ** 2)
            f = np.linspace(-1, 1, 6)
            trim.line([c + X * w * v + UP * (h + .2 * np.sin(v * np.pi)) - Z * .12 for v in f], [UP] * 6, [-Z] * 6, .2, .16, 'steel')
    for y in range(FEET, FEET + 5):                                                          # the frame of stone round the way to the music room
        for z in (-103, -102, -95, -94):
            if (373, y, z) not in G:
                G[373, y, z] = SMOOTH
    for z in range(-103, -93):
        for y in (FEET + 6, FEET + 7):
            G[373, y, z] = SMOOTH


# the cave-in at the south end, and what lies about: middle, size (length, height, depth), degrees round, slope of the length, lean of the depth
RUINS = (((387.1, 154.3, -83.6), (3.4, 1.1, 1.2), 8, -21, 8), ((386.6, 151.1, -84.1), (2.0, 1.5, 1.6), 41, 6, 15), ((390.3, 151.0, -84.0), (1.4, 1.5, 1.5), 12, 14, 9), ((386.9, 152.6, -83.5), (1.8, 1.3, 1.3), -20, -9, 12),
         ((384.6, 153.0, -83.2), (1.3, 1.2, 1.2), 50, 20, 14), ((388.0, 150.3, -87.6), (1.8, .8, 1.4), 18, 5, 3), ((389.0, 148.1, -101.3), (1.7, .5, 1.3), -24, -6, 4), ((388.9, 149.1, -92.0), (1.5, .5, 1.2), 40, 5, -6))


def ruins():
    for m, size, yaw, slope, lean in RUINS:
        y, s, l = np.radians((yaw, slope, lean))
        u = np.array([np.cos(y) * np.cos(s), np.sin(s), np.sin(y) * np.cos(s)])
        w = trim.unit(np.cross(u, UP + .001 * X))
        v = np.cross(w, u)
        v, w = v * np.cos(l) + w * np.sin(l), w * np.cos(l) - v * np.sin(l)
        solid(np.array(m), (u, v, w), np.array(size) / 2)
        log['fallen stones'] += 1
    c = np.array([388.9, 0, -83.6])                                                          # the broken pillar and the stub of the arch it held
    for y0, y1, r in ((150, 151.6, .7), (151.6, 153.2, .7), (153.2, 153.7, .9), (153.7, 154.2, 1.1)):
        for a in range(4):
            d = np.array([np.cos(a * np.pi / 4), 0, np.sin(a * np.pi / 4)])
            trim.box(c + UP * (y0 + y1) / 2, d, np.cross(UP, d), UP, (r * .924, r * .383, (y1 - y0) / 2), 'stone', (1, 1, 1, 1, 1, 1))
    trim.arc((386.4, 153.6, -82.6), X * 3.5, UP * 3.5, -Z, 62, 180, 1.4, 1.0, 'stone', step=1.3)
    for kind, q in (('boulder', (383, 150, -86)), ('boulder_tall', (384, 150, -84)), ('boulder', (389, 150, -86)), ('boulder_group', (386, 150, -86)), ('boulder_group', (386, 149, -90)), ('boulder_group', (383, 148, -97))):
        kit.boulder(kind, q, 1)
    for p, q, out in (((382.9, 147.35, -106.3), (386.6, 147.6, -103.6), (.1, 1, .1)), ((396.6, 147.5, -106.6), (396.9, 148.6, -102.9), (-1, .4, 0))):     # two fallen rails with SR2's wave on them
        p, q, out = np.array(p), np.array(q), np.array(out, float)
        trim.bar(p, q, out, 1.1, .22, 'copper', step=1.6)
        t = np.cross(trim.unit(q - p), trim.unit(out))
        for k in (-.5, .5):
            trim.bar(p + t * k, q + t * k, out, .16, .34, 'steel', step=1.6)


def garland(pts, thick=.12, leaf=.19):
    """a climbing vine on a frame: a thin stem with leaves on both sides"""
    pts = [np.asarray(p, float) for p in pts]
    long = np.r_[0, np.cumsum([np.linalg.norm(b - a) for a, b in zip(pts, pts[1:])])]
    f = np.linspace(0, long[-1], max(3, round(long[-1] / 1.1)) + 1)
    line = [np.array([np.interp(v, long, [p[k] for p in pts]) for k in range(3)]) for v in f]
    line = [p + np.array([.16 * np.sin(2.4 * i), .12 * np.cos(1.9 * i), .16 * np.sin(1.7 * i + 1)]) for i, p in enumerate(line)]
    for i, (a, b) in enumerate(zip(line, line[1:])):
        d = trim.unit(b - a)
        n = trim.unit(np.cross(d, UP + .3 * X))
        trim.box((a + b) / 2, d, n, np.cross(d, n), (np.linalg.norm(b - a) / 2 + .04, thick / 2, thick / 2), 'stem', (0, 0, 1, 1, 1, 1))
        for j in range(6):
            v = 2.4 * (6 * i + j)
            o = trim.unit(n * np.cos(v) + np.cross(d, n) * np.sin(v))
            e = trim.unit(o + d * .4 - UP * .25)
            t = trim.unit(np.cross(e, d))
            trim.box(a + (b - a) * (j + .5) / 6 + e * leaf * 1.05, e, t, np.cross(e, t), (leaf, leaf * .72, .035), 'stem')
    log['garlands'] += 1


def vines():
    """where the recording has them: round the frames of the two gaps, on the first frames behind the door"""
    over = lambda s, u0, u1, n=6: [at(s, IN * -np.cos(a) * 1.0, SPRING + IN * np.sin(a)) for a in np.linspace(u0, u1, n)]
    for k, s, top in ((-1, 17.5, 154), (-1, FRAMES[3], 154.5), (1, FRAMES[4], 153), (1, FRAMES[5], 154), (1, 11.5, 153.5), (-1, FRAMES[5], 150.5), (-1, FRAMES[6], 149.6)):
        garland([at(s, k * (IN - .25), FEET + .2 if s > S0 or k > 0 else 148.2), at(s + .2, k * (IN - .3), (FEET + top) / 2), at(s, k * (IN - .25), top)])
    garland([at(s, -IN + .2, 154.3 - .9 * np.sin((s - 17.5) / (FRAMES[3] - 17.5) * np.pi)) for s in np.linspace(17.5, FRAMES[3], 5)])
    garland([at(s, IN - .2, 153.2 - .8 * np.sin((s - FRAMES[4]) / (FRAMES[5] - FRAMES[4]) * np.pi)) for s in np.linspace(FRAMES[4], FRAMES[5], 5)])
    garland(over(FRAMES[4], np.radians(180), np.radians(80)))
    garland(over(5.5, np.radians(15), np.radians(120)))
    for i, s in enumerate((4.5, 8.8, 14.0, 19.5, 26.0, 30.5, 36.0, 40.5)):                    # and down the stone vault, as SR2's hang there in strings
        a = np.linspace(EDGE - .06, .12 + .3 * (i % 3), 8)
        garland([at(s + .9 * np.sin(k * 1.3 + i), -(OUT - .22) * np.cos(v), HIGH + (OUT - .22) * np.sin(v)) for k, v in enumerate(a)], leaf=.24)
    for x in range(374, 383):                                                                # the curtain over the way out
        low = 149 + round(1.4 * abs(np.sin(x * 1.9))) + (1 if x in (377, 378) else 0)
        ys = range(158 - (x * 5 % 3), low - 1, -1)
        for y in ys:
            q = (x, y, SOUTH - 1)
            if q in G:
                break
            G[q] = f'{kit.L}{"blue_ivy" if x % 4 == 1 else "ivy"}[east=false,north=false,south=true,up=false,west=false,tip={str(y == low).lower()}]'
            CLEAR.discard(q)


def palm(shape, foot, high=0):
    """one of the mod's magma palms, turned so that the fewest of its fronds are in the way of something"""
    first, wood, _, _ = kit.SHAPES['magma_palm_tree/' + shape]
    best = None
    for a in range(-2, 3):
        for b in range(-2, 3):
            for way, (i, j, k, l) in kit.TURN.items():
                x, z = foot[0] + a, foot[2] + b
                y = next((h for h in range(foot[1] + 4, FEET - 1, -1) if G.get((x, h - 1, z)) in kit.FULL and (x, h, z) not in G), None)
                if y is None:
                    continue
                cells = [(x + i * w[0] + j * w[2], y + w[1], z + k * w[0] + l * w[2]) for w in wood]
                free = [q not in G and q in AIR and q not in CLEAR for q in cells]
                if not all(f for f, w in zip(free, wood) if w[0] == 0 == w[2] or w[1] < 3):
                    continue
                score = sum(free) - .7 * (abs(a) + abs(b))
                if best is None or score > best[0]:
                    best = score, way, cells, free
    if best is None:
        log['no place for a palm'] += 1
        return
    _, way, cells, free = best
    for n, (q, f) in enumerate(zip(cells, free)):
        if f:
            G[q] = f'mcslime:magma_palm_tree[facing={way},part={first + n}]'
    log['palms'] += 1
    log['palm cells left out'] += len(cells) - sum(free)


def palms():
    for p in parts(r'magmaPalmTree0\d', lambda p: p['mid'][0] < 402):
        foot = p.get('foot') or p['mid']
        shape = 'dwarf_1' if p['size'][1] < 6 else 'palm_4' if round(p['mid'][2]) % 2 else 'palm_3'
        palm(shape, (int(np.floor(p['at'][0])), int(round(p['lo'][1])), int(np.floor(p['at'][2]))))


def plants():
    clear = lambda p: p['mid'][2] < -82 and p['mid'][0] < 404
    for p in parts(r'(rockFields0[3-9]|rockFieldsGrp0\d|decoFieldsRock0\d)(_0)?', lambda p: clear(p) and max(p['size']) > 1.4):
        big = max(p['size'][0], p['size'][2])
        q = (int(np.floor(p['mid'][0])), int(round(p['lo'][1] + .3)), int(np.floor(p['mid'][2])))
        kit.boulder('boulder' if big > 4 and p['size'][1] > 2.8 else 'boulder_group' if big > 2 and p['size'][1] > 1.2 else 'pebbles', q, 2)
    for p in parts(r'fieldsBush0\d(_LOD0)?', lambda p: p['mid'][0] < 415):
        x, z = int(np.floor(p['mid'][0])), int(np.floor(p['mid'][2]))
        if p['mid'][0] > 401:                                                                # on the hill behind the planter: brought down to the planter
            x = 401
        kit.bush((x, int(round(p['lo'][1] + .4)) if p['mid'][0] < 401 else 153, z), max(p['size'][0], p['size'][2]))
    for (x, z), (s, u) in sorted(PLAN.items()):
        if OUT + .6 < u < OUT + 3.4 and inside(x, z) and G.get((x, 152, z)) == MOSS and (x, 153, z) not in G:
            v = random.random()
            if v < .2:
                kit.leaf((x, 153, z), kit.TEAL)
            elif v < .8:
                G[x, 153, z] = TUFT if v < .62 else 'mcslime:ember_teal_tuft'
    for p in parts(r'decoFieldsVines\d\dB?C?(_\w*)?', clear):
        if p['size'][1] > 1.2 and p['mid'][2] > -86 and not 373 < p['mid'][0] < 383 or p['mid'][0] < 377 and p['size'][1] > 1.2:
            kit.drape('blue_ivy' if 'Purple' in p['material'] else 'ivy', int(np.floor(p['mid'][0])), int(round(p['hi'][1])), int(np.floor(p['mid'][2])), round(p['size'][1]) + 1, max(2, max(p['size'][0], p['size'][2]) * .8))
    for x, y, z in sorted(p for p, v in G.items() if v == MOSS):
        p = (x, y + 1, z)
        if p in G or p in kit.KEEP or p not in AIR:
            continue
        s, u = PLAN[x, z]
        v, n = random.random(), np.sin(x * .55 + 1.3 * np.sin(z * .31)) + np.sin(z * .61 + 1.1 * np.sin(x * .27))
        if v < (.75 if n > 0 else .45):
            G[p] = 'minecraft:oxeye_daisy' if v < (.14 if n > .8 else .05) else 'mcslime:ss_pink_tuft' if v < .08 else 'mcslime:ember_teal_tuft' if v < .3 else TUFT


def build():
    random.seed(19)
    kit.measured(NAME)
    gate.CLEAR.clear()
    built = hall.built('terr_museum')
    shell()
    hills()
    floor()
    passage()
    ends()
    CLEAR.update((x, y, z) for (x, z), (s, u) in PLAN.items() if abs(u) < 1.6 and s > 24 and inside(x, z) for y in range(FEET, FEET + 4))      # the way from the door
    CLEAR.update((x, y, z) for x in range(373, 382) for z in range(-101, -95) for y in range(FEET, FEET + 4))                                 # out of the gap to the unstable wall
    CLEAR.update((x, y, z) for x in range(377, 380) for z in range(-96, -82) for y in range(FEET, FEET + 2))                                  # and south
    kit.KEEP.update(CLEAR)
    palms()
    ruins()
    vines()
    wall.tidy_seams()
    for p in [p for p in G if p in built]:
        del G[p]
    held = {p: v for p, v in trim.place(G, solid=built).items()}
    G.update(held)
    log['cells of trims and panes'] = len(held)
    for x, y, z in sorted(AIR):
        if (x * 3 + z) % 11 == 0 and y in (150, 156, 162) and x % 2 and (x, y, z) not in G and (x, y, z) not in kit.KEEP:
            G[x, y, z] = LIGHT
    for _ in range(3):
        while kit.bumps():
            for p in kit.bumps():
                del G[p]
        while holes := walk()[1]:
            for x, y, z in holes:
                q = (x, int(np.floor(y)), z)
                G[q] = MOSS if G.get((x, q[1] - 1, z)) == MOSS else SMOOTH
                if G[q] == MOSS:
                    G[x, q[1] - 1, z] = ROCK
                log['slits filled'] += 1
    plants()
    for p in [p for p in G if p in built]:
        del G[p]


def walk():
    """kit.reach from the museum's side of the door; thin lines in the floor hold nobody"""
    keep = dict(G)
    for p, v in keep.items():
        if 'copper_trim[' in v and not trim.mask(json.loads(trim.book()[int(re.search(r'part=(\d+)', v)[1])])):
            del G[p]
    G.update({(x, FEET - 1, z): SMOOTH for x in range(394, 408) for z in range(-130, -114) if 520 < x - z < 527})     # the museum's floor in the hole
    out = kit.reach((397, FEET, -120), lambda x, z: z < SOUTH + 3 and x > 370 and x - z < 526)
    G.clear()
    G.update(keep)
    return out


def lists():
    return {
        'sr2_cell': 'zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_Jungle_OvergrownPassage（東邊玻璃外的山坡和棕櫚沒做，等第 13 棟叢林遊戲間一起）',
        'build_note': 'scripts/sr2/terr_weeds_70.py。形狀照 SR2 模型檔，顏色和植物照使用者的錄影（play4/seg_009，93–138 秒）。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'東北': '接第 5 棟微縮博物館的 Hunter 圓門（斜 45 度）：x−z = 521..526、中心 (401,−123)、腳高 147。',
                   '南': '藤蔓簾子下面接第 10 棟秘密走廊：x 375..381、z −80/−79、腳高 147。',
                   '西': '不穩定牆後面接第 18 棟音樂房：z −101..−96、x 370/371、腳高 147。'},
        'mechs': [
            {'kind': 'hunter_door（Hunter 圓門的門板）', 'sr2_node': 'objLabyrinthPlortDoor', 'at': tuple(np.floor(HUNTER).astype(int).tolist()), 'structure': DOOR,
             'note': '門斜 45 度，plort_door 方塊只能正著放，所以門板另存成一個建築檔：關著時放上，餵滿後拿掉。origin 看 terr_hunter_door_mechs.json。',
             'placed_by': 'RisingRoute.TERRARIUM_HUNTER_DOOR 會自己把關著的門板放進洞裡，餵了雕像以後讓它沉下去；放地圖的時候不用另外放。', 'flag': 'gate:terr_hunter_door'},
            {'kind': 'plort_statue（Hunter 雕像，在博物館那一邊）', 'sr2_node': 'Statue', 'at': (400, 147, -130), 'note': 'SR2 中心 (400.1, 149.1, -129.9)，面向東北。', 'gate_id': 'gate:terr_hunter_door', 'species': 'hunter'},
            {'kind': 'unstable_wall（不穩定牆，後面是音樂房）', 'sr2_node': 'Constructs/Discordant Wall', 'at': (371, FEET, -101), 'block': 'mcslime:unstable_wall',
             'cells': '6×6 一層：x 371、z −101..−96、y 147..152', 'note': '要用大鐘震破。不在主線上。'}]}


def leaf():
    """the round door's leaf by itself"""
    taken = set(G) | hall.built('terr_museum')
    G.clear()
    m = HUNTER + NE * 1.7
    for r, wide in ((.5, 1.0), (1.65, 1.5)):                                                 # near the middle: the cells further out hold the wall's round lining
        trim.arc(m, SE * r, UP * r, NE, 0, 360, wide, .5, 'stone', step=1.1)
    for f in (1, -1):
        for a, b in (((1, 0), (0, 1)), ((0, 1), (-1, 0)), ((-1, 0), (0, -1)), ((0, -1), (1, 0))):
            p, q = (m + NE * .3 * f + SE * u * 1.4 + UP * v * 1.4 for u, v in (a, b))
            trim.bar(p, q, NE * f, .3, .24, 'stone')
        trim.plate(m + NE * .28 * f, SE + UP, UP - SE, NE * f, 1.65, 1.65, .12, 'wall60')
    G.update(trim.place(G, solid=taken))
    kit.write(DOOR, {'sr2_cell': 'objLabyrinthPlortDoor_door_mesh', 'build_note': 'scripts/sr2/terr_weeds_70.py 的 leaf()。', 'note': 'Hunter 圓門關著時的門板，放在第 5 棟和第 9 棟之間的圓洞裡。'})


def check():
    print('in the way:', [(p, G[p][:40]) for p in sorted(CLEAR) if p in G and not any(w in G[p] for w in (*kit.THROUGH, 'light[', 'copper_trim', 'slab'))][:12])
    loose = [(n, p, G[p][8:44]) for n, p in kit.pieces() if not re.search('light|ivy|water', G[p])]
    print('loose pieces', len(loose), loose[:14])
    print('single blocks that stick out', len(kit.bumps()), kit.bumps()[:12])
    curtain = {p: G.pop(p) for p in [p for p, v in G.items() if 'ivy' in v and p[2] == SOUTH - 1 and 373 < p[0] < 383]}
    try:
        kit.stands()
    except AssertionError as e:
        print('stands:', str(e)[:300])
    G.update(curtain)
    seen, lost = walk()
    zone = lambda f: sum(f(*PLAN[p[0], p[2]], p) for p in seen if (p[0], p[2]) in PLAN)
    print('from the door one can walk to', len(seen), 'not back from', len(lost), 'west bed', zone(lambda s, u, p: u < -6), 'east bed', zone(lambda s, u, p: u > 6), 'the cave-in', zone(lambda s, u, p: abs(u) < 4 and s < 8),
          'the museum', any(p[0] - p[2] > 524 for p in seen), 'the way south', any(p[2] > SOUTH for p in seen), 'the unstable wall', any(p[0] < 373 for p in seen), 'highest', max(p[1] for p in seen))


def main():
    build()
    print(dict(log))
    check()
    kit.write(NAME, lists())
    leaf()
    trim.write()


if __name__ == '__main__':
    main()
