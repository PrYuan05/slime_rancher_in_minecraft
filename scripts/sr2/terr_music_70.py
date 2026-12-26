"""Terrarium 18, the music room (SR2 zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_MusicRoom) at 70%: behind the unstable wall in the weeds' passage a
vaulted hall bends round to the south and goes down a winding stair into a round room under a stone dome. In its floor lies a record with its arm, its south
side is the front of a juke box: a great arch of bronze and light with glass in it, records and a tree under glass behind. Six glass planters on pillars
stand along the walls, round stones and bronze rings hang on them. To the north-west an arch leads into a smaller round room with steps round its middle.

Both rooms are true circles: whole blocks behind, thin flat pieces (`skin`) on the round. The user's recordings do not show this room: shapes from SR2's
meshes, colours from its textures. terr_music_floor.npz: how high the stairs and the small room's steps are, by rays through the meshes.

Run from the root of the repo, after building 17: python -I scripts/sr2/terr_music_70.py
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
import terr_hall_70 as hall
import terr_play_70 as play
from dream_kit import G, LOG_ as log, MOSS, SMOOTH
from terr_gazebo_70 import LIGHTS, SLAB
from terr_hall_70 import X, Z, parts
from terr_play_70 import unit
from terr_wall_70 import UP

NAME = 'terr_music'
C, R, FEET = np.array([343.5, 0, -72.5]), 17.8, 138                                          # the round room (SR2's middle is 343.75; on the half its quarters share their parts)
C2, R2 = np.array([325.5, 0, -98.9]), 10.4                                                   # the small one
BEND, MID, WIDE, SPRING = np.array([366.04, 0, -87.3]), 11.0, 3.0, 154.6                       # the hall's bend: its middle, radius of the middle line, half its width, where the vault begins
IN = 147                                                                                     # feet at the unstable wall
LEDGE, DRUM = 159, 162                                                                       # the wide wall's top, the dome's foot
DOME = [(14.3, 162), (13.7, 164), (12.6, 166), (10.7, 168), (9.0, 169.2), (6.9, 170.1)]
DOME2 = [(8.9, 152), (8.7, 154), (7.5, 156), (5.9, 157.6), (4.6, 158.3)]
WAY2 = unit(C2 - C)                                                                          # from the round room to the small one
SIDE2 = np.array([-WAY2[2], 0, WAY2[0]])
ARCH, OFF, SPR2 = 3.6, .6, 143.0                                                             # that archway: half its width, its middle off the line, where it turns round
BALL, BR = np.array([338.5, 138.5, -55.5]), np.array([19.5, 17.3, 19.5])                     # the hollow behind the juke box's front
WR, W0, WU, WY = 17.0, np.radians(107), -.3, 137.8                                           # its front: radius from C, the way it looks, its middle along the wall and up
GLASS_FLOOR = ('mcslime:terrarium_glass', 'minecraft:purple_stained_glass')                          # over the record, by the walls
load = lambda kind: json.load(open(f'{kit.HERE}/{NAME}_{kind}.json', encoding='utf-8'))
DISCS = ((360.2, -60.5, 7.5), (323.6, -70.2, 7.5))                                           # round windows in the floor, cut off by the wall
STEPS = (3.3, 5.64, 8.1)                                                                     # the small room's steps


def under(profile, r, y):
    """whether a point is below a dome given by (radius, height) from its foot up"""
    p = np.array(profile)
    return y < np.interp(r, p[::-1, 0], p[::-1, 1])


def shut(x, y, z):
    """0 in the open, 1 in stone; arrays"""
    x, y, z = np.broadcast_arrays(*(np.asarray(v, float) for v in (x, y, z)))
    r = np.hypot(x - C[0], z - C[2])
    main = (y > FEET) & ((r < R) & (y < LEDGE) | (r < DOME[0][0]) & (y < DRUM) | (r < DOME[0][0]) & (y >= DRUM) & under(DOME, r, y))
    q = np.hypot(x - C2[0], z - C2[2])
    side = (y > FEET) & ((q < R2) & (y < 149) | (q < DOME2[0][0]) & (y < 152) | (q < DOME2[0][0]) & (y >= 152) & under(DOME2, q, y))
    a, u = (x - C[0]) * WAY2[0] + (z - C[2]) * WAY2[2], (x - C[0]) * SIDE2[0] + (z - C[2]) * SIDE2[2] - OFF
    way = (y > FEET) & (a > 15) & (a < 23.5) & (abs(u) < ARCH) & (y < SPR2 + np.sqrt(np.maximum(0, ARCH ** 2 - u ** 2)))
    b = np.where((x <= BEND[0]) & (z <= BEND[2]), np.hypot(x - BEND[0], z - BEND[2]), np.where(x > BEND[0], BEND[2] - z, BEND[0] - x))
    w = abs(b - MID)
    hall_ = (w < WIDE) & (y > FEET) & (y < SPRING + np.sqrt(np.maximum(0, WIDE ** 2 - w ** 2))) & (x < 371) & ((z < -74) & (x <= BEND[0]) | (z < BEND[2]) & (x > BEND[0]))
    n = np.stack([(x - BALL[0]) / BR[0], (y - BALL[1]) / BR[1], (z - BALL[2]) / BR[2]])
    ball = (y > FEET) & ((n ** 2).sum(0) < 1) & (r > R + 1.2)
    e = np.angle(np.exp(1j * (np.arctan2(z - C[2], x - C[0]) - W0))) * WR
    front = (r > 15) & (r < R + 1.7) & (y > FEET) & (np.hypot(e - WU, y - WY) < 14.6)
    return ~(main | side | way | hall_ | ball | front)


air = lambda p: not shut(*p)


def shell():
    """whole blocks wherever a cell is wholly in stone and no more than three from the open"""
    lo, hi = np.array([309, 134, -115]), np.array([371, 178, -30])
    g = np.stack(np.meshgrid(*(np.arange(a, b) for a, b in zip(lo, hi)), indexing='ij'), -1)
    inside = np.zeros(g.shape[:3], bool)
    for d in [(a, b, c) for a in (.03, .5, .97) for b in (.03, .5, .97) for c in (.03, .5, .97)]:
        inside |= ~shut(*(g[..., i] + d[i] for i in range(3)))
    near = inside.copy()
    for _ in range(2):
        s = near.copy()
        for k in range(3):
            s |= np.roll(near, 1, k) | np.roll(near, -1, k)
        near = s
    for p in g[near & ~inside].tolist():
        G[tuple(p)] = SMOOTH


def shade(n):
    return 'wall%d' % (60 if abs(n[1]) > .5 or abs(n[0]) > .88 else 80 if abs(n[2]) > .88 else 70)


def tile(p, q, r, s, into, deep=0):
    """one flat piece between four points of a round surface, unless there is an opening behind it; at an opening's edge in quarters"""
    m = (p + q + r + s) / 4
    n = unit(np.cross(q - p, s - p))
    n = n if n @ into(m) > 0 else -n
    behind = [air(v - n * .7) for v in ((m + p * 2) / 3, (m + q * 2) / 3, (m + r * 2) / 3, (m + s * 2) / 3, m)]
    if all(behind):
        return
    if any(behind) and deep < 1:
        a, b, c, d = (p + q) / 2, (q + r) / 2, (r + s) / 2, (s + p) / 2
        for v in ((p, a, m, d), (a, q, b, m), (m, b, r, c), (d, m, c, s)):
            tile(*v, into, deep + 1)
        return
    if behind[-1]:
        return
    t, h = (q - p + r - s) / 2, (s - p + r - q) / 2
    wide = (min if deep or abs(n[1]) > .85 else max)(np.linalg.norm(q - p), np.linalg.norm(r - s))     # nearly level ones and quarters would lie on their neighbours
    trim.box(m - n * .0625, t, h, n, (wide / 2 + (-.0003 if deep else .014), np.linalg.norm(h) / 2 - (.0003 if deep else 0), .0625), shade(n), (0, 0, 0, 0, 0, 1))


def turned(c, profile, into, a0=0, a1=360, step=1.5):
    """a surface of revolution round c out of flat pieces; profile: (radius, height) from below"""
    big = max(r for r, _ in profile)
    n = max(4, round(np.radians(a1 - a0) * big / step / 4) * 4)
    A = np.radians(np.linspace(a0, a1, n + 1))
    at = lambda a, r, y: np.array([c[0] + r * np.cos(a), y, c[2] + r * np.sin(a)])
    for (r0, y0), (r1, y1) in zip(profile, profile[1:]):
        rows = max(1, int(np.ceil(np.hypot(r1 - r0, y1 - y0) / 1.45))) if r0 != r1 else round(y1 - y0)
        for j in range(rows):
            f, g = j / rows, (j + 1) / rows
            for a, b in zip(A, A[1:]):
                tile(at(a, r0 + (r1 - r0) * f, y0 + (y1 - y0) * f), at(b, r0 + (r1 - r0) * f, y0 + (y1 - y0) * f),
                     at(b, r0 + (r1 - r0) * g, y0 + (y1 - y0) * g), at(a, r0 + (r1 - r0) * g, y0 + (y1 - y0) * g), into)


def rounds():
    turned(C, [(R, FEET), (R, LEDGE)], lambda m: (C - m) * (1, 0, 1), step=1.15)
    turned(C, [(DOME[0][0], LEDGE), (DOME[0][0], DRUM)], lambda m: (C - m) * (1, 0, 1), step=1.15)
    turned(C, DOME, lambda m: C + UP * 160 - m, step=1.5)
    turned(C2, [(R2, FEET), (R2, 149)], lambda m: (C2 - m) * (1, 0, 1), step=1.15)
    turned(C2, [(DOME2[0][0], 149), (DOME2[0][0], 152)], lambda m: (C2 - m) * (1, 0, 1), step=1.15)
    turned(C2, DOME2, lambda m: C2 + UP * 150 - m, step=1.4)
    f = np.radians(np.arange(0, 91, 90 / 18))
    turned(BALL, [(BR[0] * np.cos(a), BALL[1] + BR[1] * np.sin(a)) for a in f[:-2]], lambda m: BALL - m, step=1.5)
    ring = lambda c, r, y, wide, high, mat='stone', step=1.6: trim.arc(c + UP * y, X * r, Z * r, UP, 0, 360, wide, high, mat, step=step)
    ring(C, DOME[0][0] + .8, LEDGE + .1, 1.7, .3)                                            # the undersides of the two ledges
    ring(C2, DOME2[0][0] + .7, 149.1, 1.5, .3)
    ring(C, 6.05, 169.7, 1.8, 1.4)                                                           # what hangs from the middle of the domes
    play.drum(C, 5.3, 168.5, 170.4)
    ring(C2, 3.55, 158.4, 2.3, .8)
    play.drum(C2, 2.35, 158.1, 159.6)
    for x in range(330, 357):
        for z in range(-87, -58):
            if np.hypot(x + .5 - C[0], z + .5 - C[2]) < 7.2:
                G[x, 171, z] = G[x, 172, z] = SMOOTH
    for x in range(318, 333):
        for z in range(-107, -91):
            if np.hypot(x + .5 - C2[0], z + .5 - C2[2]) < 5:
                G[x, 160, z] = G[x, 161, z] = SMOOTH
    for y in (158.75, 161.75):
        ring(C, DOME[0][0] - .2, y, .5, .5, 'copper', 1.15)
    for k in range(4):                                                                       # ribs under the big dome
        a = np.radians(63 + 90 * k)
        d, s = np.array([np.cos(a), 0, np.sin(a)]), np.array([-np.sin(a), 0, np.cos(a)])
        for c, prof, base in ((C, DOME, 160), (C2, DOME2, 150)):
            f = np.linspace(0, len(prof) - 1, 3 * len(prof) - 2)
            pts = [c + d * (np.interp(v, range(len(prof)), [r for r, _ in prof]) - .22) + UP * (np.interp(v, range(len(prof)), [y for _, y in prof]) - .1) for v in f]
            trim.line(pts, [s] * len(pts), [unit(c + UP * base - p) for p in pts], .5, .4)


def vault():
    """the hall behind the unstable wall: its two walls and its vault"""
    A = np.radians(np.linspace(180, 270, 13))                                                # from the south end to the north, then east
    line = [BEND + np.array([np.cos(a), 0, np.sin(a)]) * MID for a in A]
    ways = [np.array([-np.sin(a), 0, np.cos(a)]) for a in A]
    line = [line[0] + Z * s for s in (13.3, 11.4, 9.5, 7.6, 5.7, 3.8, 1.9)] + line + [line[-1] + X * s for s in (1.7, 3.4, 5)]
    ways = [-Z] * 7 + ways + [X] * 3
    side = [unit(np.cross(UP, w)) for w in ways]
    for i in range(len(line) - 1):
        for s in (-1, 1):
            p, q = line[i] + side[i] * s * WIDE, line[i + 1] + side[i + 1] * s * WIDE
            rows = 9
            for j in range(rows):
                y0, y1 = FEET + (SPRING - FEET) * j / rows, FEET + (SPRING - FEET) * (j + 1) / rows
                if not (air((p + q) / 2 * (1, 0, 1) + UP * (y0 + y1) / 2 - side[i] * s * .5) and np.hypot(*((p + q) / 2 - C)[[0, 2]]) > R + .3):
                    continue
                tile(p + UP * y0, q + UP * y0, q + UP * y1, p + UP * y1, lambda m, i=i: line[i] - m * (1, 0, 1))
        for j in range(6):
            f, g = np.pi * j / 6, np.pi * (j + 1) / 6
            at = lambda k, a: line[k] + UP * SPRING + side[k] * WIDE * np.cos(a) + UP * WIDE * np.sin(a)
            if np.hypot(*(line[i] - C)[[0, 2]]) > R - 1:
                tile(at(i, f), at(i + 1, f), at(i + 1, g), at(i, g), lambda m, i=i: line[i] + UP * SPRING - m)


def archway():
    """from the round room to the small one: walls and a round vault, a stone frame on either side"""
    at = lambda a, u, y: C * (1, 0, 1) + WAY2 * a + SIDE2 * (OFF + u) + UP * y
    a0, a1 = 17.2, 22.2
    for i in range(3):
        a, b = a0 + (a1 - a0) * i / 3, a0 + (a1 - a0) * (i + 1) / 3
        for s in (-1, 1):
            for j in range(3):
                y0, y1 = FEET + (SPR2 - FEET) * j / 3, FEET + (SPR2 - FEET) * (j + 1) / 3
                tile(at(a, s * ARCH, y0), at(b, s * ARCH, y0), at(b, s * ARCH, y1), at(a, s * ARCH, y1), lambda m, s=s: -SIDE2 * s)
        for j in range(8):
            f, g = np.pi * j / 8, np.pi * (j + 1) / 8
            q = lambda v, t: at(v, ARCH * np.cos(t), SPR2 + ARCH * np.sin(t))
            tile(q(a, f), q(b, f), q(b, g), q(a, g), lambda m: at(20, 0, SPR2) - m)
    for a, out in ((17.25, -WAY2), (22.0, WAY2)):
        m = at(a, 0, SPR2)
        r = ARCH + .62
        trim.arc(m, SIDE2 * r, UP * r, out, 0, 180, 1.3, 1.1, 'stone', step=1.3)
        for s in (-1, 1):
            trim.bar(at(a, s * r, FEET), at(a, s * r, SPR2), out, 1.3, 1.1, 'stone', step=1.3)


def on_front(u, y, r=WR):
    a = W0 + u / WR
    return np.array([C[0] + r * np.cos(a), y, C[2] + r * np.sin(a)])


def front():
    """the juke box: from outside in a bronze arch, stone, a band of light, bronze, glass, and in the glass two bronze doorways one within the other"""
    n = 26
    ang = np.linspace(0, np.pi, n + 1)
    at = lambda rho, t, r=WR: on_front(WU + rho * np.cos(t), WY + rho * np.sin(t), r)
    look = lambda p: unit((C - p) * (1, 0, 1))
    for r0, r1, mat, r in ((15.9, 17.5, 'wall70', WR), (14.3, 15.95, 'glow', WR + .04)):
        for a, b in zip(ang, ang[1:]):
            v = [at(r0, a, r), at(r1, a, r), at(r1, b, r), at(r0, b, r)]
            m = sum(v) / 4
            d = look(m)
            h, w = (v[1] + v[2] - v[0] - v[3]) / 2, v[2] - v[1]
            trim.box(m - d * .0625, w, h, d, (np.linalg.norm(w) / 2 + .02, np.linalg.norm(h) / 2, .0625), mat, (0, 0, 0, 0, 0, 1))
    tube = lambda pts, wide, high: trim.line(pts, [np.cross(look(p), g) for p, g in zip(pts, np.gradient(np.array(pts), axis=0))], [look(p) for p in pts], wide, high)
    tube([at(17.45, t, WR - .1) for t in ang], .6, .6)
    tube([at(14.3, t, WR - .1) for t in ang], .6, .55)
    for half, foot, top in ((6.2, 146.2, 152.1), (4.5, 146.4, 151.0)):
        A = np.linspace(0, np.pi, 13)
        pts = [on_front(WU + half, y, WR - .06) for y in np.linspace(FEET, foot, 6)[:-1]] + [on_front(WU + half * np.cos(t), foot + (top - foot) * np.sin(t), WR - .06) for t in A] \
            + [on_front(WU - half, y, WR - .06) for y in np.linspace(foot, FEET, 6)[1:]]
        tube(pts, .45, .45)
    tube([on_front(u, FEET + .2, WR - .35) for u in np.linspace(-17.5, 17, 28)], .7, .5)
    p = on_front(WU, 154.1, WR - .35)                                                        # the round lamp at the top
    d = look(p)
    s = np.cross(UP, d)
    trim.arc(p, s * 1.75, UP * 1.75, d, 0, 360, .9, .6, 'stone', step=1.1)
    trim.arc(p + d * .2, s * 1.2, UP * 1.2, d, 0, 360, .4, .5, step=1.0)
    for k in range(4):
        e = s * np.cos(k * np.pi / 4) + UP * np.sin(k * np.pi / 4)
        trim.box(p - d * .02 * k, e, np.cross(d, e), d, (.98, .41, .1), 'glow', (0, 0, 0, 0, 0, 1))
    size = 1.0                                                                               # the glass, in quarters along the arch
    for i in range(-15, 15):
        for j in range(0, 15):
            def lay(u, y, w, deep):
                far = [np.hypot(u + a * w / 2 - WU, y + b * w / 2 - WY) for a in (-1, 1) for b in (-1, 1)]
                if min(far) > 14.35:
                    return
                if max(far) > 14.55 and deep < 2:
                    for a in (-1, 1):
                        for b in (-1, 1):
                            lay(u + a * w / 4, y + b * w / 4, w / 2, deep + 1)
                    return
                if max(far) > 14.75:
                    return
                m = on_front(u, y, WR + .12)
                trim.pane(m, np.cross(look(m), UP), UP, look(m), w + .0125, w, 1 / 32, 'glass')
            lay(i + .5, FEET + j + .5, size, 0)
    log['panes of the front'] = len([w for w in trim.WAITING if w[3] == 'glass'])


def behind():
    """what one sees through the front: six records, each half in the floor, and a tree under a glass hood on a round stand"""
    for t in load('trims')[:6]:
        at, n = np.array(t['at']), unit(np.array(t['m'])[:, 1])
        s = unit(np.cross(UP, n))
        v = np.cross(n, s)
        for r in (3.2, 5.0):
            trim.arc(at, s * r, v * r, n, 0, 180, 1.9, .5, 'stone', step=1.9)
        trim.arc(at + n * .1, s * 2.2, v * 2.2, n, 0, 180, .4, .6, step=1.2)
    c = np.array([337.6, 0, -49.7])
    for r, y0, y1 in ((2.6, 138, 138.9), (1.9, 138.9, 140.2), (2.7, 140.2, 141.3), (3.5, 141.3, 142.2), (3.95, 142.2, 143)):
        play.drum(c, r, y0, y1)
    band(c + UP * 142.9, 3.95, .35, .4)
    trim.hood(c + UP * 143, X, Z, 3.6, 4.4, 3.6, rib=.2)
    for x in range(334, 341):
        for z in range(-54, -46):
            q = np.hypot(x + .5 - c[0], z + .5 - c[2])
            for y in range(143, 150):
                if q < (2.6, 2.6, 2.3, 2.3, 1.7, 1.2, .8)[y - 143] and (q > .8 or y > 144):
                    G[x, y, z] = MOSS if y == 143 else kit.TEAL + '[distance=7,persistent=true,waterlogged=false]'


def band(p, r, wide, high, mat='copper'):
    """a ring that lies on an eight sided drum of that radius (play.drum), its sides along the drum's"""
    q = r * .924 + .02
    trim.arc(p, X * q, Z * q, UP, 22.5, 382.5, wide, high, mat, step=q * np.pi / 4 + .001)


def record():
    """the turning record in the floor, its arm, the round windows in the floor by the walls"""
    for x in range(325, 363):
        for z in range(-91, -53):
            r = np.hypot(x + .5 - C[0], z + .5 - C[2])
            if r < 8.5:
                G.pop((x, 136, z), None)
                G[x, 137, z] = GLASS_FLOOR[0]
                G[x, 135, z] = G[x, 134, z] = SMOOTH
            elif any(np.hypot(x + .5 - a, z + .5 - b) < c + .15 for a, b, c in DISCS) and 12.4 < r < R + .3:
                G[x, 137, z] = GLASS_FLOOR[1]
                G[x, 136, z] = LIGHTS % 9
                G[x, 135, z] = G[x, 134, z] = SMOOTH
                log['glass in the floor'] += 1
    ring = lambda r, wide, high, mat, y=FEET: trim.arc(C + UP * (y + high / 2 - .06), X * r, Z * r, UP, 0, 360, wide, high, mat, step=1.4)
    ring(8.35, 1.7, .1, 'stone')
    ring(7.65, .4, .2, 'copper')
    ring(11.66, .5, .2, 'copper')
    ring(2.2, .45, .24, 'copper')
    play.drum(C, 2.15, 137.9, 138.08)
    for k in range(4):                                                                       # its middle shines
        d = np.array([np.cos(k * np.pi / 4), 0, np.sin(k * np.pi / 4)])
        trim.box(C + UP * 138.09, d, np.cross(UP, d), UP, (1.75, .725, .03), 'glow', (0, 0, 0, 0, 0, 1))
    for r, wide, mat in ((7.6, 1.6, 'stone'), (6.6, .4, 'wall60'), (5.7, 1.4, 'stone'), (4.8, .4, 'wall60'), (3.9, 1.4, 'stone'), (3.0, .4, 'wall60'), (2.3, 1.0, 'stone')):
        trim.arc(C + UP * (136.8 if mat == 'stone' else 136.7), X * r, Z * r, UP, 0, 360, wide, .16, mat, step=1.35)
    for a, b, c, wide in (*((*d, .6) for d in DISCS), (360.4, -64.5, 5.9, .4), (325.2, -74.0, 5.9, .4)):
        run = []
        for t in np.linspace(0, 2 * np.pi, 73):
            p = np.array([a + c * np.cos(t), FEET + .04, b + c * np.sin(t)])
            r = np.hypot(p[0] - C[0], p[2] - C[2])
            if 12.1 < r < R - .1:
                run.append(p)
            elif len(run) > 2:
                break
            else:
                run = []
        if len(run) > 2:
            run = run[::2]
            trim.line(run, [np.cross(UP, g) for g in np.gradient(np.array(run), axis=0)], [UP] * len(run), wide, .18)
    foot, head = np.array([343.85, 0, -81.9]), np.array([339.3, 0, -76.2])
    d = unit(head - foot)
    s = np.cross(UP, d)
    play.chunk(foot + UP * 138.75, (d, s, UP), (1.1, .8, .78))
    play.chunk(head + UP * 138.35, (d, s, UP), (1.3, .75, .32))
    p, q = foot + d * 1.0 + UP * 138.85, head - d * 1.1 + UP * 138.75
    for t in (0, 45):
        v = s * np.cos(np.radians(t)) + UP * np.sin(np.radians(t))
        play.chunk((p + q) / 2, (unit(q - p), v, np.cross(unit(q - p), v)), (np.linalg.norm(q - p) / 2, .48, .2), 'stone')
    for m in (p + d * .3, q - d * .5):
        trim.arc(m, s * .55, UP * .55, d, 0, 360, .16, .3, step=.6)


def planters():
    """labyPlanter_glass01: a tall glass hood with a small tree in it on a round pillar"""
    for t in load('trims')[31:37]:
        x, y, z = t['at']
        p = np.array([x, 0, z])
        p = C * (1, 0, 1) + unit(p - C * (1, 0, 1)) * 15.95                                 # out of the wall, so that the hood is whole
        for r, y0, y1 in ((1.35, 138, 139), (1.05, 139, 139.6), (.9, 139.6, y - 2.6), (1.15, y - 2.6, y - 1.8), (1.55, y - 1.8, y - .9), (1.9, y - .9, y + .15)):
            play.drum(p, r, y0, y1)
        band(p + UP * 139.1, 1.35, .3, .3)
        band(p + UP * (y + .1), 1.9, .3, .4)
        trim.hood(p + UP * (y + .2), X, Z, 1.6, 4.4, 1.6, rib=.16)
        a, b, c = int(np.floor(p[0])), int(y + .5), int(np.floor(p[2]))
        for k in range(1, 5):
            G[a, b + k, c] = kit.TEAL + '[distance=7,persistent=true,waterlogged=false]'
        log['planters'] += 1


def small_room():
    """the steps round the middle of the small room, its pillars, the round stone on its wall"""
    f = np.load(f'{kit.HERE}/{NAME}_floor.npz')
    H = {tuple(p): float(t) for p, t in zip(f['cells'].tolist(), f['top'])}
    level = lambda h: np.round((h + .2) * 2) / 2
    hall_ = [(p, h) for p, h in H.items() if p[0] >= 351 and h > 138.2]
    for x in range(351, 371):                                                                # the cells on the hall's edge, half in its walls: as high as the next one
        for z in range(-104, -74):
            if H.get((x, z), 0) < 138.2 and np.hypot(x + .5 - C[0], z + .5 - C[2]) > R + .2 and any(air((x + a, 148, z + b)) for a in (.03, .5, .97) for b in (.03, .5, .97)):
                H[x, z] = min(hall_, key=lambda v: (v[0][0] - x) ** 2 + (v[0][1] - z) ** 2)[1]
    inner = {e: [p for p in H if e - 1.8 < np.hypot(p[0] + .5 - C2[0], p[1] + .5 - C2[2]) <= e - .4] for e in STEPS}
    tops = {}
    for (x, z), h in H.items():
        q = np.hypot(x + .5 - C2[0], z + .5 - C2[2])
        if x < 340 and q < R2 + .9 and z < -86:
            for e in STEPS:                                                                  # the round stones on the edges cover the rest
                if e - .4 < q < e + 1.2:
                    h = min(h, min((((a - x) ** 2 + (b - z) ** 2, H[a, b]) for a, b in inner[e]))[1])
            top = level(h)
        elif x >= 351 and h > 138.2:
            top = level(h)
            log['stairs'] += 1
        else:
            continue
        tops[x, z] = top
    for (x, z), top in tops.items():
        top = 140 if (x, z) == (334, -98) else top                                           # between two edges, half a block low: one could not jump out
        for y in range(136, int(np.floor(top))):
            G[x, y, z] = SMOOTH
        if top % 1:
            G[x, int(top), z] = SLAB
    for e in STEPS:
        n = round(2 * np.pi * e / 1.1)
        A = np.linspace(0, 2 * np.pi, n + 1)
        for a, b in zip(A, A[1:]):
            d = np.array([np.cos((a + b) / 2), 0, np.sin((a + b) / 2)])
            h = [H.get(tuple(int(np.floor(v)) for v in (C2 + d * (e + o))[[0, 2]])) for o in (-.6, .9)]
            if None in h or level(h[1]) - level(h[0]) < .4:
                continue
            y0, y1 = level(h[0]) - .1, level(h[1]) + .03
            trim.box(C2 + d * (e + .475) + UP * (y0 + y1) / 2, np.cross(UP, d), d, UP, (np.pi * (e + .95) / n + .02, .475, (y1 - y0) / 2), 'stone', (0, 0, 1, 1, 0, 1))
            trim.box(C2 + d * (e + 1.425) + UP * (y1 - .06), np.cross(UP, d), d, UP, (np.pi * (e + 1.9) / n + .02, .475, .06), 'stone', (0, 0, 0, 0, 0, 1))
    for x, z in ((327.9, -108.9), (335.7, -98.7), (322.2, -89.1), (315.1, -99.9)):
        p = np.array([x, 0, z])
        for r, y0, y1 in ((1.35, 140.5, 141.6), (.95, 141.6, 147.7), (1.35, 147.7, 149)):
            play.drum(p, r, y0, y1)
        for y in (141.7, 147.6):
            band(p + UP * y, .95, .3, .3)
    m = np.array([319.6, 144.9, -107.0])
    d = unit((C2 - m) * (1, 0, 1))
    s = np.cross(UP, d)
    for r, wide, high, mat in ((3.05, 1.1, .7, 'stone'), (2.1, .85, .5, 'stone'), (1.55, .3, .6, 'copper'), (1.0, .85, .5, 'stone'), (.35, .6, .7, 'stone')):
        trim.arc(m, s * r, UP * r, d, 0, 360, wide, high, mat, step=min(1.1, r))


def rail():
    """the round wall beside the winding stair, down to the round room's floor"""
    top = lambda a: 142.9 + (a - 145) * .095
    at = lambda a, r=12.35: BEND + np.array([np.cos(np.radians(a)), 0, np.sin(np.radians(a))]) * r
    A = np.linspace(141, 204, 15)
    pts = [at(a) + UP * (top(a) - .85) for a in A]
    out = [unit(at(a) - BEND) for a in A]
    trim.line(pts, [np.cross(o, g) for o, g in zip(out, np.gradient(np.array(pts), axis=0))], out, 1.7, .75, 'stone')
    for a, b in zip(A, A[1:]):
        m = (a + b) / 2
        if np.hypot(*(at(m) - C)[[0, 2]]) > R + .6:
            continue
        o, y1 = unit(at(m) - BEND), top(m) - 1.6
        n = int(np.ceil((y1 - FEET) / 1.5))
        for j in range(n):
            trim.box(at(m, 12.52) + UP * (FEET + (y1 - FEET) * (j + .5) / n), np.cross(UP, o), UP, o, (np.radians(b - a) * 12.6 / 2 + .02, (y1 - FEET) / n / 2, .0625), 'wall70', (0, 0, 0, 0, 0, 1))


def lamp(p, out, r=.72):
    """a round lamp let into the stone: a bronze ring round a bright disc"""
    out = unit(out)
    s = unit(np.cross(UP, out))
    v = np.cross(out, s)
    trim.arc(p, s * r, v * r, out, 0, 360, .3, .45, step=.8)
    for k in range(2):
        e = s * np.cos(k * np.pi / 4) + v * np.sin(k * np.pi / 4)
        for w in (0, 1):
            e2 = e if not w else np.cross(out, e)
            trim.box(p, e2, np.cross(out, e2), out, (r * .92, r * .38, .12), 'glow', (0, 0, 0, 0, 0, 1))


def hung():
    """round lamps in the domes, bronze things on chains under the ledge, planters on chains, the small room's lamps"""
    for k in range(8):
        d = np.array([np.cos(np.radians(41 + 45 * k)), 0, np.sin(np.radians(41 + 45 * k))])
        lamp(C + d * 12.05 + UP * 166.3, -d * 12 - UP * 5)
    for k in range(4):
        d = np.array([np.cos(np.radians(-36 + 90 * k)), 0, np.sin(np.radians(-36 + 90 * k))])
        lamp(C2 + d * 6.95 + UP * 156.3, -d * 7 - UP * 6)
    seen = []
    for i, p in enumerate(sorted(parts('labyHangingTop'), key=lambda p: tuple(p['mid']))):
        x, _, z = p['mid']
        if any(np.hypot(x - a, z - b) < .75 for a, b in seen):
            continue
        seen.append((x, z))
        m = np.array([round(x * 4) / 4, 0, round(z * 4) / 4])
        long = (3.1, 3.9, 4.6)[i % 3]
        d = np.array([np.cos(i * 1.1), 0, np.sin(i * 1.1)]) if i % 2 else X
        trim.box(m + UP * 158.88, X, Z, UP, (.36, .36, .14), 'copper', (1, 1, 1, 1, 1, 0))
        trim.bar(m + UP * 158.8, m + UP * (158.8 - long), d, .1, .1, step=1.8)
        trim.arc(m + UP * (158.4 - long), d * .36, UP * .42, np.cross(d, UP), 0, 360, .16, .16, step=.5)
        log['things on chains'] += 1
    for x, z in ((359.0, -73.5), (343.5, -88.0), (330.5, -79.5)):
        m = np.array([x, 0, z])
        trim.bar(m + UP * 158.95, m + UP * 151.2, X, .12, .12, 'steel', step=1.9)
        for r, y0, y1 in ((.95, 150.3, 150.9), (.65, 149.8, 150.3)):
            play.drum(m, r, y0, y1)
        G[int(np.floor(x)), 151, int(np.floor(z))] = kit.TEAL + '[distance=7,persistent=true,waterlogged=false]'
    for k, a in enumerate((12, 35, 70, 97, 125, 147, 169, 214, 254, 300, 322, 344)):         # twelve small lamps round the small room, cyan and violet
        m = C2 * (1, 0, 1) + np.array([np.cos(np.radians(a)), 0, np.sin(np.radians(a))]) * 8.6
        trim.bar(m + UP * 149, m + UP * 145.2, X, .1, .1, 'steel', step=1.9)
        for t in (0, 45):
            d = np.array([np.cos(np.radians(t)), 0, np.sin(np.radians(t))])
            trim.box(m + UP * 144.5, d, np.cross(UP, d), UP, (.23, .1, .6), ('cyan', 'violet')[k % 2], (1, 1, 1, 1, 1, 1))
        trim.box(m + UP * 145.15, X, Z, UP, (.3, .3, .1), 'copper', (1, 1, 1, 1, 1, 1))
        log['small lamps'] += 1


def on_walls():
    """SR2's round stones and bronze rings on the walls"""
    for i, t in enumerate(load('stones')):
        if 20 <= i <= 60 and i != 45 or i >= 76:
            (play.stone_arc if t['kind'] in play.ARCS else play.stone_block)(t)
    for i, t in enumerate(load('trims')):
        if i in (16, 68) or 37 <= i <= 50 or i in (58, 59, 62, 63, 64, 65, 66, 67):
            trim.sr2(t)


def plants():
    for p in parts(r'decoFieldsVines(Thin)?0\d[BC]?_0', lambda p: p['size'][1] > 2):
        wide, m = max(p['size'][0], p['size'][2]), p['mid']
        if np.hypot(m[0] - 337.6, m[2] + 49.7) > 7 and m[1] > 141:
            kit.drape('ivy', int(np.floor(m[0])), int(round(p['hi'][1])), int(np.floor(m[2])), round(p['size'][1]), 1.4 if 'Thin' in p['mesh'] else max(1.6, wide * .7), near=2)
    for p in parts(r'fieldsBush0\d(_LOD0)?', lambda p: p['lo'][1] < 143):
        kit.bush((int(np.floor(p['mid'][0])), FEET if p['mid'][0] > 337 else 141, int(np.floor(p['mid'][2]))), max(p['size'][0], p['size'][2]))
    for p in parts(r'(rockFields0\d|rockFieldsGrp0\d|decoFieldsRock0\d)', lambda p: p['lo'][1] < 140):
        kit.boulder('pebbles', tuple(int(np.floor(v)) for v in (p['mid'][0], FEET, p['mid'][2])), 1)


def lights():
    for x, y, z, l in ((343, 143, -64, 13), (335, 143, -76, 12), (352, 143, -74, 12), (343, 144, -85, 12), (343, 152, -72, 13), (343, 163, -72, 13), (325, 142, -99, 13), (325, 152, -99, 11),
                       (333, 142, -88, 9), (362, 150, -98, 11), (355, 149, -90, 11), (369, 150, -98, 9), (338, 146, -44, 14), (326, 144, -51, 14), (350, 144, -47, 14), (338, 145, -53, 13)):
        q = next((q for q in ((x + a, y + c, z + b) for a in (0, 1, -1) for b in (0, 1, -1) for c in (0, 1, -1)) if q not in G and air(np.array(q) + .5)), None)
        if q:
            G[q] = LIGHTS % l
            log['lights'] += 1


def build():
    random.seed(118)
    kit.measured(NAME)
    kit.KEEP.clear()
    play.FEET = FEET
    built = set().union(*(hall.built(n) for n in ('terr_weeds', 'terr_secrets', 'terr_play', 'terr_gold')))
    shell()
    record()
    small_room()
    planters()
    behind()
    for p in [p for p in G if p in built]:
        del G[p]
    rounds()
    vault()
    archway()
    front()
    rail()
    on_walls()
    hung()
    kit.KEEP.update((x, y, z) for x in range(326, 362) for z in range(-90, -55) for y in (138, 139) if np.hypot(x + .5 - C[0], z + .5 - C[2]) < 13)
    plants()
    held = trim.place(G, solid=built)
    G.update(held)
    log['cells of trims'] = len(held)
    lights()


def lists():
    trees = [{'sr2': re.sub('_mesh|_LOD0', '', t['mesh']) if 'mesh' in t else 'icetree', 'mod': [round(float(v), 1) for v in (t['mid'][0], t['lo'][1], t['mid'][2])], 'high': round(float(t['size'][1]), 1)}
             for t in parts(r'icetree0\d(_mesh|_bare)?.*') if t['mid'][0] < 340 and t['mid'][2] < -86]
    return {
        'sr2_cell': 'zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_MusicRoom',
        'build_note': 'scripts/sr2/terr_music_70.py。兩間圓房照模型檔的圓心和半徑，圓牆和圓頂用薄片貼成真的圓。使用者的錄影沒有拍到這間，顏色不確定。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'東北': '第 9 棟雜草通道的不穩定牆 x 371、z −101..−96，腳高 147。', '下面': '熔岩鐘房，不相通。'},
        'trees': trees,
        'mechs': []}


def check():
    loose = [(n, p, G[p][8:44]) for n, p in kit.pieces() if not re.search('light|ivy|leaves|copper_trim|tuft|grass', G[p])]
    print('loose pieces', len(loose), loose[:14])
    b = [p for p in kit.bumps() if any(air(np.array(p) + .5 + np.array(d)) for d in kit.SIX)]
    print('single blocks that stick out', len(b), b[:12])
    keep = dict(G)
    for p, v in keep.items():
        if 'light[' in v or 'copper_trim[' in v and (not trim.mask(json.loads(trim.book()[int(re.search(r'part=(\d+)', v)[1])])) or p[1] == FEET and np.hypot(p[0] + .5 - C[0], p[2] + .5 - C[2]) < 13 and p[2] > -79):
            del G[p]
    seen, lost = kit.reach((369, IN, -98), lambda x, z: x < 371)
    print('one can walk to', len(seen), 'not back from', len(lost), sorted(lost)[:10], 'lowest', min(p[1] for p in seen))
    for n, c in (('the record', C), ('the small room', C2)):
        print(' ', n, any(np.hypot(p[0] + .5 - c[0], p[2] + .5 - c[2]) < 2.5 for p in seen))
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
