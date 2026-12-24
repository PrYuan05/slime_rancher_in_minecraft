"""Terrarium 2, the outer wall (SR2 zoneLabyrinthHub_Vista/cellT_ExteriorWall) at 70%: the round wall with the great round window and the beam
door, the entry platform with its stairs, the terrace behind it, the corner building, the turrets and the storey over it all.

Everything round stands on SR2's own middles and radii (fitted to its meshes); the bronze trims come from terr_wall_trims.json, piece by
piece (copper_trim.py). The far towers and the side bridge of that cell (Main Nav/backTower, sideBridge, Mountains/tower (1)) are scenery, building 19.

Run from the root of the repo: python -I scripts/sr2/terr_wall_70.py
"""
import itertools
import json
import os
import random
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import copper_trim as trim
import dream_kit as kit
import terr_kit as terr
from dream_kit import COPPER, G, HERE, L, LOG_ as log, MOSS, PAVING, SMOOTH, TEAL, add, bearing, disc, far, parts, rounded

NAME = 'terr_wall'
FEET = 110
WALL, FLOOR, BASE, ABOVE, EAVES = (221.1, -149.2), (247.6, -156.6), (246.2, -155.7), (246.7, -155.9), (247.7, -156.5)
ENTRY, CORNER, DRUM = (168.6, -127.3), (194.8, -91.4), (195.7, -91.9)
TURRET = (161.1, -166.7)
SMALL = [((180.1, -101.8), 146), ((217.8, -94.8), 150), ((184.9, -149.8), 150)]              # middle, lowest cell
GLASS, POPPY = L + 'dome_glass', L + 'amber_poppy'
GEYSER = (161, FEET, -119)
CORNERS = {SMOOTH: L + 'sky_round_corner', COPPER: COPPER + '_round_corner'}
#     the window's own directions: along the wall, out of it; the middle of its big arch, and what it is made of there
N = np.array([-.917, 0, .398])
N /= np.linalg.norm(N)
T = np.array([-N[2], 0, N[0]])
UP = np.array([0, 1., 0])
WIN, SPRING = np.array([168.4, 0, -127.2]), 119.35
LAMP = (169, 115, -127)
TRIMS = json.load(open(f'{HERE}/{NAME}_trims.json', encoding='utf-8'))


def ring(mid, r0, r1, a0=0, a1=360):
    """cells between two radii, from a0 to a1 degrees (0 east, 90 south)"""
    return {p for p in disc(mid, r1) if far(*p, mid) > r0 and (a1 - a0 >= 360 or terr.within(bearing(*p, mid), a0, a1))}


def skin(cells, y0, y1, state, floor=1, roof=1, thick=1):
    """a hollow body: the cells of its outline all the way up, its lowest and highest levels whole"""
    cells = set(cells)
    edge = set()
    left = cells
    for _ in range(thick):
        e = {p for p in left if any((p[0] + a, p[1] + b) not in left for a in (-1, 0, 1) for b in (-1, 0, 1))}
        edge, left = edge | e, left - e
    for y in range(y0, y1 + 1):
        for x, z in (cells if y < y0 + floor or y > y1 - roof else edge):
            G[x, y, z] = state


def hoop(cells, y, state=COPPER):
    """a copper course: the wall's own cells of that level"""
    for x, z in cells:
        if G.get((x, y, z)) in (SMOOTH,):
            G[x, y, z] = state


def edge_of(cells, mid, r):
    return {p for p in cells if far(*p, mid) > r}


def round_level(mid, r, y, state, a0=0, a1=360, hole=0):
    cells = ring(mid, hole, r, a0, a1)
    whole = set(disc(mid, r))
    for x, z in cells:
        out = [(a, b) for a in (1, -1) for b in (1, -1) if (x + a, z) not in whole and (x, z + b) not in whole]
        v = state
        if len(out) == 1 and state in CORNERS and G.get((x, y, z)) is None:
            v = f"{CORNERS[state]}[facing={ {(1, -1): 'north', (1, 1): 'east', (-1, 1): 'south', (-1, -1): 'west'}[out[0]]}]"
        G[x, y, z] = v


# --- the masses ---

def body():
    skin(ring(BASE, 63, 84.7, 118, 209), 11, 101, SMOOTH, floor=1, roof=0)
    skin(ring(FLOOR, 64.9, 86.3, 116, 205), 101, FEET - 2, SMOOTH, floor=1, roof=1)
    for y in (101, 103):
        kit.lay(ring(FLOOR, 64.3, 87.1, 116, 205), (y,), SMOOTH)
    kit.lay(ring(FLOOR, 64.9, 86.3, 116, 205), (FEET - 1,), MOSS)
    kit.lay(ring(FLOOR, 85, 86.3, 116, 205) | ring(FLOOR, 64.9, 66, 116, 205), (FEET - 1,), SMOOTH)                    # its two edges
    end = ring((216, -91), 0, 8.4, 295, 115)
    skin(end, 101, FEET - 2, SMOOTH)
    kit.lay(end, (FEET - 1,), MOSS)
    # the outer wall
    low, high = ring(WALL, 56.1, 59.5, 128, 187), ring(WALL, 55.4, 58.6, 128, 188)
    for y in range(FEET, 137):
        kit.lay(low, (y,), SMOOTH)
    for y in range(137, 151):
        kit.lay(high, (y,), SMOOTH)
    for y in (136, 137, 142, 149):
        hoop(low | high, y)


def storey():
    """the storey over the wall: its eaves, a round body with five great windows, the roof"""
    a = (118, 209)
    skin(ring(EAVES, 66.2, 89, *a), 150, 155, SMOOTH)
    hoop(edge_of(ring(EAVES, 66.2, 89, *a), EAVES, 87.6), 155)
    kit.lay(ring(EAVES, 85.4, 87.6, *a), (155,), MOSS)
    skin(ring(ABOVE, 63, 84.6, *a), 156, 170, SMOOTH, thick=2)
    kit.lay(ring(ABOVE, 62.4, 85.2, *a), (171,), SMOOTH)
    hoop(edge_of(ring(ABOVE, 62.4, 85.2, *a), ABOVE, 84.2), 171)
    hoop({p for p in ring(ABOVE, 63, 64.4, *a)}, 163)


def bowl(mid, r, y0, y1, bottom=.55):
    """labyPlatform_01: a round foot that swells out"""
    for y in range(y0, y1 + 1):
        t = (y - y0 + .5) / (y1 - y0 + 1)
        round_level(mid, r * (bottom + (1 - bottom) * np.sqrt(1 - (1 - t) ** 2)), y, SMOOTH)


def hollow_drum(mid, r, y0, y1, state=SMOOTH, a0=0, a1=360):
    whole = ring(mid, 0, r, a0, a1)
    skin(whole, y0, y1, state)
    return whole


ROUND = [d for d in itertools.product((-1, 0, 1), repeat=3) if 0 < sum(map(abs, d)) < 3]


def dome(mid, y, r, high):
    """a glass dome on the rim at level y; its ribs come with the trims"""
    n = int(np.ceil(high))
    at = lambda x, h, z: (far(x, z, mid) / r) ** 2 + ((h + .5) / high) ** 2 <= 1
    count = 0
    for x, z in disc(mid, r):
        for h in range(n + 1):
            if at(x, h, z) and not all(at(x + a, h + b, z + c) for a, b, c in ROUND if h + b >= 0):
                G[x, y + h, z] = GLASS
                count += 1
    log['glass of domes'] += count


def turrets():
    bowl(TURRET, 12.1, 109, 117, .8)
    whole = hollow_drum(TURRET, 11.1, 118, 146)
    hoop(set(disc(TURRET, 12.2)), 117)
    for y in (137, 142):
        hoop(whole, y)
    for y, r in ((147, 11.9), (148, 12.6), (149, 12.6), (150, 12.2)):
        round_level(TURRET, r, y, COPPER if y == 150 else SMOOTH)
    dome(TURRET, 151, 11.6, 9.7)
    for mid, y in SMALL:
        bowl(mid, 7.6, y, y + 4)
        hoop(set(disc(mid, 7.7)), y + 4)
        hollow_drum(mid, 7.35, y + 5, y + 18)
        for h, r in ((19, 7.7), (20, 8.1), (21, 7.9)):
            round_level(mid, r, y + h, COPPER if h == 21 else SMOOTH)
        dome(mid, y + 22, 7.4, 6.4)


def corner():
    out = ring(CORNER, 0, 16.1, 45, 225)
    skin(out, 83, 127, SMOOTH)
    inside = ring(DRUM, 0, 12.2, 222, 45)
    skin(inside, FEET, 119, SMOOTH, floor=0, thick=2)                                       # the broken doorway's drum, one can go in
    kit.lay(inside, (FEET - 1,), SMOOTH)
    skin(ring(CORNER, 0, 16.5, 225, 45), 119, 127, SMOOTH)
    for y, r in ((128, 16.9), (129, 17.4), (130, 17.8), (131, 18.1), (132, 18.1), (133, 18.1), (134, 18.9), (135, 18.9), (136, 18.9)):
        round_level(CORNER, r, y, SMOOTH)
    kit.lay(ring(CORNER, 16.6, 17.9), (136,), MOSS)
    whole = hollow_drum(CORNER, 16.2, 137, 166)
    hoop(set(disc(CORNER, 19)), 134)
    for y in (142, 160):
        hoop(whole, y)
    hoop(ring(CORNER, 0, 16.5, 225, 45), 119)
    hoop(ring(CORNER, 0, 16.5, 225, 45), 127)
    for y in range(167, 171):
        round_level(CORNER, 16.9 if y > 167 else 16.5, y, COPPER if y == 170 else SMOOTH)
    dome(CORNER, 171, 16.0, 13.7)
    # its broken door, towards the terrace (labyBuildingCylinder_HalfDoor, bustedDoor)
    a = np.radians(-42)
    o, t = np.array([np.cos(a), np.sin(a)]), np.array([-np.sin(a), np.cos(a)])
    for x, y, z in [p for p in G if FEET <= p[1] <= 118 and far(p[0], p[2], DRUM) < 12.6]:
        d = np.array([x + .5 - DRUM[0], z + .5 - DRUM[1]])
        s, h = abs(d @ t), y + .5 - FEET
        if d @ o > 4 and s < 3.1 and (h < 4.6 or (h - 4.6) ** 2 + s * s < 3.1 ** 2):
            del G[x, y, z]
    log['broken doorway'] += 1


def pilasters():
    """ruinPillar01 and _Cube02: tall blocks where one round thing meets the next"""
    for p in parts('ruinPillar01') + parts('labyBlock_Cube02'):
        if p['lo'][1] > 80:
            w = max(3, round(min(p['size'][0], p['size'][2]) * .55))
            x, z = (int(round(p['mid'][k] - w / 2)) for k in (0, 2))
            y0, y1 = max(FEET if p['lo'][1] > 108 else 0, round(p['lo'][1])), round(p['hi'][1]) - 1
            for q in kit.box((x, x + w - 1), (y0, y1), (z, z + w - 1)):
                if G.get(q) != GLASS and not (far(q[0], q[2], DRUM) < 10 and FEET <= q[1] < 119):
                    G[q] = SMOOTH
            log['tall blocks at the joints'] += 1


# --- the entry platform ---

def entry():
    c = ENTRY
    for y in range(71, 96):
        round_level(c, 8.4, y, SMOOTH)
    for y, r in ((96, 8.7), (97, 9.0), (98, 9.0), (99, 8.1), (100, 8.1), (101, 8.1), (102, 9.4), (103, 11.6), (104, 13.6), (105, 13.3), (106, 13.3), (107, 13.3), (108, 13.3)):
        round_level(c, r, y, SMOOTH if y != 97 else COPPER)
    for q in [q for q in G if 74 < q[1] < 95 and far(q[0], q[2], c) < 6.8 and far(q[0], q[2], BASE) < 83]:
        G.pop(q)                                                                              # hollow inside
    inner = ring(FLOOR, 0, 85)
    round_level(c, 14, 109, SMOOTH)
    # the round floor behind the door
    mid = (166.4, -126.4)
    for x, z in ring(mid, 0, 15.6):
        if (x, z) in inner and G.get((x, 109, z)) in (MOSS, SMOOTH):
            G[x, 109, z] = SMOOTH
    stairs()


def stairs():
    """labyStairsSpiral: the steps from the platform down to where they broke off, a low wall on either side. SR2's bend by 30 degrees; these
    run straight west, half a block a step"""
    slab = SMOOTH + '_slab[type=bottom]'
    for i, x in enumerate(range(157, 147, -1)):
        top = 2 * FEET - 1 - i                                                                 # feet, in half blocks
        for z in range(-124, -118):
            if far(x, z, ENTRY) < 13.9:
                continue
            k = top // 2
            for h in range(k - 2 - (i < 6), k):
                G[x, h, z] = SMOOTH
            if z in (-124, -119):
                G[x, k, z] = SMOOTH
                if top % 2:
                    G[x, k + 1, z] = slab
            elif top % 2:
                G[x, k, z] = slab
    log['steps'] += 1


# --- the great window and the door in it ---

def on_window(x, y, z):
    d = np.array([x + .5, 0, z + .5]) - WIN
    return float(d @ T), y + .5, float(d @ N)


def cut_window():
    """the hole in the wall: under the big arch, as deep as the wall"""
    for p in [p for p, v in G.items() if FEET <= p[1] < 130 and far(p[0], p[2], WALL) > 54 and v in (SMOOTH, COPPER)]:
        s, h, n = on_window(*p)
        if abs(n) < 4.4 and (abs(s) < 9.6 if h < SPRING else s * s + (h - SPRING) ** 2 < 9.6 ** 2):
            del G[p]
        elif 1.7 < n < 6 and (abs(s) < 10.6 if h < SPRING else s * s + (h - SPRING) ** 2 < 10.6 ** 2):    # nothing of the round wall before the frame
            del G[p]


def window_glass():
    """panes in the middle of the wall, all but the doorway"""
    for h in np.arange(FEET + .5, 129.5):
        for s in np.arange(-8.5, 9):
            inside = abs(s) < 9 if h < SPRING else (s / 9.2) ** 2 + ((h - SPRING) / 9.2) ** 2 < 1
            door = abs(s) < 3.4 and (h < 114 or s * s + (h - 113.9) ** 2 < 3.4 ** 2)
            if inside and not door:
                trim.pane(WIN + T * s + UP * h + N * -.35, T, UP, N, 1, 1)


def trims():
    """SR2's own bronze, but for what lies in a wall's round as a level hoop: that is a course of copper stone"""
    for t in TRIMS:
        path = t['path']
        if re.search(r'Main Nav/(backTower|sideBridge)|tower \(1\)|wallPlanter|labyPlanter', path):
            continue
        t = dict(t)
        level = abs(np.array(t['m'])[1, 1]) > .95 * np.linalg.norm(np.array(t['m'])[:, 1])
        floor = level and t['kind'] == 'arch01_a' and 'Deco' in path and t['at'][1] < 112          # the ring in the floor behind the door
        if level and not floor and ('newWall' in path or 'cornerB' in path or 'turret' in path or t['kind'] in ('arch01_a', 'arch01_b')):
            continue
        mid, r = next(((m, q) for w, m, q in (('cornerB', (CORNER[0], 171, CORNER[1]), 16), ('turretBldg01', (TURRET[0], 151, TURRET[1]), 11.7)) if w in path), (None, 0))
        if 'turretBldg02' in path:
            k = min(SMALL, key=lambda k: far(t['at'][0], t['at'][2], k[0]))
            mid, r = (k[0][0], k[1] + 22, k[0][1]), 7.5
        if mid and t['at'][1] > mid[1] - 2:                                                    # a dome's rib: just outside the glass blocks
            k = (r + .75) / r
            t['at'] = (np.array(mid) + (np.array(t['at']) - mid) * k).tolist()
            t['m'] = (np.array(t['m']) * k).tolist()
        elif floor:
            t['at'][1] = FEET - .12
        elif 'Deco' in path:                                                                   # on the wall's inner side, clear of its blocks
            d = np.array([WALL[0] - t['at'][0], 0, WALL[1] - t['at'][2]])
            if far(t['at'][0], t['at'][2], CORNER) < 22:
                d = -np.array([CORNER[0] - trim.ends(t)[0][0], 0, CORNER[1] - trim.ends(t)[0][2]]) if t['kind'] in trim.KINDS else np.array([.7, 0, -.7])
                t['at'] = (np.array(t['at']) + d / np.linalg.norm(d) * .5).tolist()
            elif np.linalg.norm(d) > 40:
                t['at'] = (np.array(t['at']) + d / np.linalg.norm(d) * .45).tolist()
        great = 'doorwayWindows' in path and np.linalg.norm(np.array(t['m'])[:, 1]) > 2           # its thick frame stands clear of the wall's blocks
        trim.sr2(t, high=.6 if floor else 1.3 if great else 1)


def lamp():
    """labyLampWall04: the round lamp over the door, on its inner side"""
    c = np.array([168.75, 115.9, -127.45])
    trim.arc(c, T * .5, UP * .5, N, 0, 360, .24, .5, step=.4)
    trim.plate(c, T, UP, N, .72, .72, .36, 'lamp')
    G[170, 115, -128] = 'minecraft:light[level=14,waterlogged=false]'


def leaf():
    """the beam door's leaf, closed: a bronze plate with a round light, given to the mechanisms and not to the building"""
    c = np.array([167.75, 0, -126.95])
    for h in np.arange(FEET + .5, 117):
        for s in np.arange(-2.5, 3):
            if h < 114 or s * s + (h - 113.8) ** 2 < 2.95 ** 2:
                trim.plate(c + T * s + UP * h, T, UP, N, 1, 1, .3)
    y = UP * 115.2
    trim.arc(c + y, T * .85, UP * .85, N, 0, 360, .3, .62, step=.55)
    trim.bar(c + UP * FEET + N * .02, c + UP * 114.2 + N * .02, N, .36, .5)
    for s in (-1, 1):
        trim.bar(c + T * 1.6 * s + UP * FEET, c + T * 1.6 * s + UP * 115.4, N, .3, .46)
    return trim.place(G)


# --- smaller windows ---

def great_windows():
    """the five windows of the upper storey, their arch over the eaves, three bars each (laby_grateLava05)"""
    for x, z in ((162.3, -166.0), (161.9, -151.6), (164.0, -138.3), (167.7, -125.4), (173.0, -113.7)):
        n = np.array([x - ABOVE[0], 0, z - ABOVE[1]])
        n /= np.linalg.norm(n)
        t = np.array([-n[2], 0, n[0]])
        c = np.array([ABOVE[0], 0, ABOVE[1]]) + n * 84.6
        r, y0, y1 = 3.7, 157, 163.4
        for p in [p for p, v in G.items() if y0 <= p[1] < 168 and abs(p[0] - x) < 9 and abs(p[2] - z) < 9 and v in (SMOOTH,)]:
            d = np.array([p[0] + .5, 0, p[2] + .5]) - c
            s, h = d @ t, p[1] + .5
            if abs(d @ n) < 3.2 and (abs(s) < r if h < y1 else s * s + (h - y1) ** 2 < r * r):
                del G[p]
        for h in np.arange(y0 + .5, 168):
            for s in np.arange(-3.5, 4):
                if abs(s) < r and (h < y1 + .5 or s * s + (h - y1) ** 2 < 3.9 ** 2):
                    trim.pane(c + t * s + UP * h - n * .9, t, UP, n, 1, 1)
        m = c - n * .15
        trim.arc(m + UP * y1, t * r, UP * r, n, 0, 180, .9, 1.7)
        for s in (-1, 1):
            trim.bar(m + t * r * s + UP * y0, m + t * r * s + UP * y1, n, .9, 1.7)
        for s in (-1.7, 0, 1.7):
            trim.bar(m + t * s + UP * y0, m + t * s + UP * (y1 + np.sqrt(3.3 ** 2 - s * s)), n, .4, .5, step=1.6)
        log['great windows'] += 1


def slits():
    """labyrinthWindow01: narrow windows, a pane let into the wall"""
    done = set()
    for p in parts('labyrinthWindow01'):
        x, z = p['mid'][0], p['mid'][2]
        if 'backTower' in p['path'] or 'tower (1)' in p['path'] or p['lo'][1] > 180:
            continue
        near = min(((abs(far(x - .5, z - .5, m) - r), m, r) for m, r in ((WALL, 59.5), (WALL, 55.4), (CORNER, 16.2), (ABOVE, 63))), key=lambda t: t[0])
        if near[0] > 2.6:
            continue
        m, r = near[1:]
        out = np.sign(far(x - .5, z - .5, m) - r + (1 if r in (55.4, 63) else -1) * -.01) or 1
        n = np.array([x - m[0], z - m[1]]) / np.hypot(x - m[0], z - m[1])
        if r in (55.4, 63):
            n = -n
        h = max(3, round(p['size'][1]) - 1)
        y0 = int(round(p['lo'][1]))
        for k in np.arange(3, -3, -.5):                                                        # the first cell of the wall from outside
            c = (int(np.floor(x + n[0] * k)), int(np.floor(z + n[1] * k)))
            if G.get((c[0], y0 + 1, c[1])) in (SMOOTH,):
                break
        else:
            continue
        if c in done:
            continue
        done.add(c)
        for y in range(y0, y0 + h):
            G[c[0], y, c[1]] = GLASS
        G[c[0], y0 - 1, c[1]] = COPPER
        G[c[0], y0 + h, c[1]] = COPPER
        log['narrow windows'] += 1


def arrow_windows():
    """labyrinthWindow03: a tall pane, wide at its foot, in a thick bronze frame, on the turrets"""
    for p in parts('labyrinthWindow03'):
        if p['size'][1] < 4 or 'Dark' in p['material']:
            continue
        x, z = p['mid'][0], p['mid'][2]
        m, r = min([(TURRET, 11.1)] + [(k[0], 7.35) for k in SMALL], key=lambda t: far(x, z, t[0]))
        n = np.array([x - m[0], 0, z - m[1]])
        n /= np.linalg.norm(n)
        t = np.array([-n[2], 0, n[0]])
        h, y0 = p['size'][1], p['lo'][1]
        w0, w1 = h * .27, h * .09
        c = np.array([m[0], 0, m[1]]) + n * (r + .35)
        pts = [(-w0 + .3, .5), (w0 - .3, .5), (w0, 1.0), (w1 + .25, h - 1), (w1 * .4, h - .4), (-w1 * .4, h - .4), (-w1 - .25, h - 1), (-w0, 1.0)]
        P = [c + t * a + UP * (y0 + b) for a, b in pts]
        fine = []
        for i in range(8):
            a, b = P[i], P[(i + 1) % 8]
            k = max(1, round(np.linalg.norm(b - a) / 1.1))
            fine += [a + (b - a) * j / k for j in range(k)]
        mid = c + UP * (y0 + h / 2)
        trim.line(fine, [np.cross(fine[(i + 1) % len(fine)] - fine[i - 1], n) for i in range(len(fine))], [n] * len(fine), .55, .8, closed=True)
        for b in np.arange(.5, h - .5):
            half = w0 + (w1 - w0) * b / h - .05
            for q in [q for q, v in G.items() if q[1] == int(y0 + b) and v in (SMOOTH,)]:
                d = np.array([q[0] + .5, 0, q[2] + .5]) - c
                if abs(d @ t) < half and -1.8 < d @ n < .8:
                    G[q] = GLASS
        log['arrow windows'] += 1


# --- the terrace ---

def capsule(c, y, r, high, mat='glass'):
    """a round glass hood: eight sides and two rows of slanting panes"""
    rows = [(r, 0, r, high - r * .8), (r, high - r * .8, r * .72, high - r * .22), (r * .72, high - r * .22, .12, high)]
    for r0, y0, r1, y1 in rows:
        for k in range(8):
            a = np.pi / 4 * k
            n = np.array([np.cos(a), 0, np.sin(a)])
            t = np.array([-n[2], 0, n[0]])
            p, q = n * r0 + UP * y0, n * r1 + UP * y1
            up = q - p
            long = np.linalg.norm(up)
            steps = max(1, round(long / 1.2))
            for i in range(steps):
                m = p + up * (i + .5) / steps
                w = 2 * np.tan(np.pi / 8) * np.hypot(*(p + up * i / steps)[[0, 2]])
                trim.pane(np.array([c[0], y, c[1]]) + m, t, up, np.cross(t, up) * np.sign(np.cross(t, up) @ (n + UP * .01)), w, long / steps)
    log['glass hoods'] += 1


def hoods():
    """display1 on labyPlanterGlass03: six on the terrace's edge; wallPlanter: three on the walls"""
    seen = []
    for p in parts('labyPlanterGlass03_glass0') + [q for q in kit.PARTS if q['mesh'].startswith('labyPlanter_glass0') and 'labyPlanterGlass03' in q['path']]:
        x, z = (p['lo'][0] + p['hi'][0]) / 2, (p['lo'][2] + p['hi'][2]) / 2
        if any(np.hypot(x - a, z - b) < 2 for a, b in seen):
            continue
        seen.append((x, z))
        c = (int(np.floor(x)), int(np.floor(z)))
        m = (c[0] + .5, c[1] + .5)
        round_level(m, 1.6, FEET, SMOOTH)
        G[c[0], FEET, c[1]] = MOSS
        capsule(m, FEET + 1, 1.62, 3.4)
        trim.arc(np.array([m[0], FEET + 1.1, m[1]]), np.array([1.62, 0, 0]), np.array([0, 0, 1.62]), UP, 0, 360, .3, .26, step=1.2)
        G[c[0], FEET + 1, c[1]] = 'mcslime:ember_teal_tuft'
        kit.KEEP.update((c[0] + a, FEET + h, c[1] + b) for a in (-2, -1, 0, 1, 2) for b in (-2, -1, 0, 1, 2) for h in range(6))
    for x, z in ((216.4, -91.2), (185.3, -108.9), (176.7, -151.4)):
        c = (int(np.floor(x)), int(np.floor(z)))
        m = (c[0] + .5, c[1] + .5)
        round_level(m, 1.6, 116, SMOOTH)
        G[c[0], 115, c[1]] = SMOOTH
        G[c[0], 116, c[1]] = MOSS
        G[c[0], 117, c[1]] = kit.LOG % 'y'
        for h in range(118, 121):
            G[c[0], h, c[1]] = TEAL
        capsule(m, 117, 1.62, 7.2)
        trim.arc(np.array([m[0], 117.1, m[1]]), np.array([1.62, 0, 0]), np.array([0, 0, 1.62]), UP, 0, 360, .3, .26, step=1.2)
        for d in range(1, 6):                                                                 # its bracket, back to the wall
            back = min(kit.FLAT, key=lambda f: min((np.hypot(c[0] + f[0] * 4 - q[0], c[1] + f[1] * 4 - q[2]) for q in WALLS), default=0))
            q = (c[0] + back[0] * d, 115, c[1] + back[1] * d)
            if q in G:
                break
            G[q] = SMOOTH
            if d > 1 and add(q, (0, 1, 0)) not in G:
                G[add(q, (0, 1, 0))] = SMOOTH


WALLS = set()


def beds():
    """labyPlanter_Wall: raised beds beside the window, outside and in, two steps high"""
    lane = lambda x, z: abs(on_window(x, 0, z)[0]) < 3.9
    for (x0, x1, z0, z1), side in (((157.6, 166.6, -139.6, -129.6), 1), ((163.6, 170.6, -123.8, -114.2), 1), ((165.4, 171.4, -140.6, -132.4), -1), ((171.4, 178.4, -123.2, -115.6), -1)):
        mid = ((x0 + x1) / 2, (z0 + z1) / 2)
        cells = {(x, z) for x in range(int(x0) - 1, int(x1) + 2) for z in range(int(z0) - 1, int(z1) + 2)
                 if ((x + .5 - mid[0]) / (x1 - x0)) ** 2 + ((z + .5 - mid[1]) / (z1 - z0)) ** 2 < .25 and not lane(x, z)
                 and (x, FEET, z) not in G and (x, FEET - 1, z) in G and side * on_window(x, 0, z)[2] > 1.6}
        for y, back in ((FEET, 0), (FEET + 1, 2.4)):
            now = {p for p in cells if side * on_window(p[0], 0, p[1])[2] < 1e9 and all((p[0] + a, p[1] + b) in cells or (p[0] + a, y, p[1] + b) in G
                                                                                        for a in range(-int(back), int(back) + 1) for b in range(-int(back), int(back) + 1) if abs(a) + abs(b) <= back)}
            if len(now) < 5:
                continue
            for x, z in now:
                rim = any((x + a, z + b) not in now and (x + a, y, z + b) not in G for a, b in kit.FLAT)
                G[x, y, z] = SMOOTH if rim else MOSS
        log['beds'] += 1


def arms():
    """the four stone arms over the terrace, a planter on a chain from each; square to the grid, with a round end"""
    for hx, hz, y in ((171, -141, 126), (174, -135, 130), (175, -125, 130), (180, -120, 126)):
        cells = {(x, z) for x in range(hx - 12, hx + 2) for z in (hz - 1, hz, hz + 1) if far(x, z, WALL) < 56.2}
        rounded({p for p in cells if (p[0] - 1, p[1]) in cells or p[0] > hx}, y, SMOOTH, CORNERS[SMOOTH])
        for x, z in cells:
            G.setdefault((x, y, z), SMOOTH)
            if x < hx - 1:
                G[x, y - 1, z] = SMOOTH
        G[hx, y - 1, hz] = L + 'copper_chain[piece=cap]'
        foot = {126: 116, 130: 120}[y]
        for h in range(foot + 1, y - 1):
            G[hx, h, hz] = L + 'copper_chain[piece=%s]' % ('joint' if (y - h) % 3 == 0 else 'rod')
        G[hx, foot, hz] = L + 'pot_round[plant=dream]'
        log['arms with a hanging planter'] += 1


def stones():
    for p in parts(r'ruinBlock01', lambda p: 'Edge' not in p['material'] and FEET - 2 < p['lo'][1] < 116):
        if p['size'][1] > 1.2:
            q = dict(p, feet=max(FEET, p['feet']))
            x, z = (int(np.floor(p['mid'][k])) for k in (0, 2))
            if abs(on_window(x, 0, z)[0]) > 4 and (x, FEET, z) not in G and (x, FEET - 1, z) in G:
                w = max(1, round(p['wide']))
                kit.cube(q, SMOOTH if p['hi'][1] > 111.2 and w > 1 else SMOOTH + '_slab[type=bottom]', high=1)
    for p in parts(r'ruinBlockPile0\d'):
        x, z = p['mid'][0], p['mid'][2]
        if FEET - 1 < p['lo'][1] < FEET + 1.5 and abs(on_window(x, 0, z)[0]) > 5 and G.get((int(x), FEET, int(z))) is None:
            kit.heap(dict(p, feet=FEET))
    for p in parts(r'decoRuinBlockPath0\d(_0)?', lambda p: p['lo'][0] > 175):
        x, z = p['mid'][0], p['mid'][2]
        for a, b in disc((x, z), 1.5):
            if G.get((a, FEET - 1, b)) == MOSS and (a, FEET, b) not in G:
                G[a, FEET - 1, b] = PAVING
    for p in parts(r'rockFieldsGrp0[1-4](_0)?'):
        kit.boulder('boulder_group' if p['size'][0] + p['size'][2] > 4.3 else 'pebbles', (int(p['mid'][0]), round(p['lo'][1]), int(p['mid'][2])), 2)
    for p in parts(r'decoFieldsRock0\d(_0)?'):
        q = kit.spot((int(np.floor(p['mid'][0])), round(p['lo'][1]), int(np.floor(p['mid'][2]))), r=1)
        if q and random.random() < .5:
            G[q] = L + 'violet_pebbles'
            log['pebbles'] += 1


def plants():
    for p in parts(r'FieldsTree0\d(_0)?', lambda p: 'display1' not in p['path']):
        if 'wallPlanter' in p['path'] or 116 < p['lo'][1] < 118:
            continue
        kit.cypress((int(np.floor(p['mid'][0])), int(round(p['lo'][1])), int(np.floor(p['mid'][2]))), max(4, round(p['size'][1])), min(p['size'][0], p['size'][2]))
    for p in parts(r'fieldsBush0\d(_0)?(_LOD0)?', lambda p: 'display1' not in p['path'] and 'Hanging' not in p['path']):
        kit.bush((int(np.floor(p['mid'][0])), int(round(p['lo'][1])), int(np.floor(p['mid'][2]))), max(p['size'][0], p['size'][2]))
    cells = [p for p, v in list(G.items()) if v == MOSS]
    random.shuffle(cells)
    for x, y, z in sorted(cells):
        p = (x, y + 1, z)
        if p in G or p in kit.KEEP or (x, y + 2, z) in G:
            continue
        near = min(np.hypot(x - 168, z + 127), 99) < 17
        v = random.random()
        if v < (.3 if near else .1):
            G[p] = POPPY
            log['orange flowers'] += 1
        elif v < (.5 if near else .3):
            G[p] = 'mcslime:ember_teal_tuft'
            log['tufts'] += 1
    for p in parts(r'decoFieldsVines(Thin)?\d\d[BC]?(_\w*)?', lambda p: 'display1' not in p['path'] and 'Hanging' not in p['path']):
        if p['size'][1] > 1.6:
            wide = max(p['size'][0], p['size'][2])
            kit.drape('ivy', int(np.floor(p['mid'][0])), int(round(p['hi'][1])), int(np.floor(p['mid'][2])), round(p['size'][1]) + 1, 1.4 if 'Thin' in p['mesh'] else max(2.4, wide * 1.1))
    for a in (-1, 1):                                                                          # the doorway's arch hangs full of ivy
        kit.drape('ivy', int(DRUM[0] + 9 + a), 119, int(DRUM[1] - 9 + a), 3, 5)


def tidy_seams():
    """grass under stone is stone"""
    for (x, y, z), v in list(G.items()):
        if v == MOSS and G.get((x, y + 1, z)) in kit.FULL:
            G[x, y, z] = SMOOTH


def build():
    random.seed(12)
    kit.measured(NAME)
    body()
    corner()
    storey()
    turrets()
    pilasters()
    entry()
    cut_window()
    WALLS.update(q for q, v in G.items() if q[1] == 115 and v in (SMOOTH,))
    great_windows()
    slits()
    arrow_windows()
    kit.KEEP.update((x, FEET + h, z) for x in range(156, 184) for z in range(-142, -112) for h in range(5) if abs(on_window(x, 0, z)[0]) < 2.6)
    kit.KEEP.update((GEYSER[0] + a, FEET + h, GEYSER[2] + b) for a in (-1, 0, 1) for b in (-1, 0, 1) for h in range(4))
    beds()
    arms()
    hoods()
    trims()
    window_glass()
    lamp()
    tidy_seams()
    held = trim.place(G)
    G.update(held)
    log['cells of trims and panes'] = len(held)
    stones()
    for p in kit.bumps():
        del G[p]
    plants()
    for _ in range(4):                                                                        # a gap behind a bed one could not climb out of: a bush
        lost = {(x, int(y), z) for x, y, z in kit.reach((164, FEET, -125))[1] if y > 105.9 and y == int(y)}
        for p in lost - set(G):
            G[p] = TEAL
            log['gaps filled with a bush'] += 1
    return leaf()


def lists(door):
    lo = min(p[0] for p in door), min(p[1] for p in door), min(p[2] for p in door)
    return {
        'sr2_cell': 'zoneLabyrinthHub_Vista/cellT_ExteriorWall（不含 Main Nav/backTower、sideBridge、Mountains/tower (1)：第 19 棟遠景）',
        'build_note': 'scripts/sr2/terr_wall_70.py：圓心和半徑照 SR2 模型量，銅條逐條照 SR2 的位置（copper_trim.py）。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'西南': '四根柱子（第 1 棟）的第四座圓台飛到入口圓台，腳高 110。', '樓梯': '入口圓台往西南下 4 格就斷了，下面是雲。SR2 也是斷的。',
                   '東': '門後的平台腳高 110，往東接花園（第 3 棟），平台內緣是半徑 65 的圓弧，圓心 (247.6, -156.6)。'},
        'mechs': [
            {'kind': 'beam_door（光束門，labyDoorEnergyBeam_bronze）', 'sr2_node': 'Lights/labyDoorEnergyBeam', 'at': (168, FEET, -127),
             'opens_by': '第四根柱子的受光球（terr_pillars_up 的 light_orb）', 'closed_cells': [[*p, v] for p, v in sorted(door.items())],
             'needs': 'closed_cells 是關著時要放的方塊（[x, y, z, 方塊狀態]，mod 座標）；門開了就換成空氣，之後一直開著。'},
            {'kind': 'labyrinth_geyser_small', 'sr2_node': 'Constructs/labyGeyser', 'at': GEYSER, 'block': 'mcslime:labyrinth_geyser_small', 'note': '入口圓台上的小噴泉。'}],
        'lowest_corner_of_the_leaf': list(lo)}


def check(door):
    print('door cells', len(door), 'still free for it:', all(p not in G for p in door))
    lane = [(x, y, z) for x in range(156, 184) for z in range(-142, -112) for y in range(FEET, FEET + 3) if abs(on_window(x, y, z)[0]) < 1.4 and abs(on_window(x, y, z)[2]) < 10]
    print('in the doorway:', [(p, G[p]) for p in lane if p in G and not any(w in G[p] for w in kit.THROUGH)][:10])
    loose = kit.pieces()
    print('loose pieces', len(loose), [(n, p, G[p][:50]) for n, p in loose[:24]])
    b = kit.bumps()
    print('single blocks that stick out', len(b), [(p, G[p][-20:]) for p in b[:24]])
    hung = {p: G.pop(p) for p in [p for p, v in G.items() if 'pot_' in v and add(p, (0, -1, 0)) not in G]}
    kit.stands()
    G.update(hung)
    seen, lost = kit.reach((164, FEET, -125))
    print('one can walk to', len(seen), 'and not back from', len(lost), 'up here:', sorted(p for p in lost if p[1] > 105.9)[:40])


def main():
    door = build()
    print(dict(log))
    check(door)
    kit.write(NAME, lists(door))
    trim.write()


if __name__ == '__main__':
    main()
