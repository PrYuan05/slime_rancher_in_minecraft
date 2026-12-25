"""Terrarium 16, the glacier's exhibition (SR2 zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_IceAgeGlacier) at 70%: a cave of blue ice. From building 15's
tunnel it climbs over snow to an upper hall; there an arch with a bronze ring leads on to the glacier's hallway, a second opening to a round room of pale stone
with a pogo tree, a third to a small cave with a nest. A great curled reef tree stands under the hole in the roof.

The cave's walls come from terr_iceage_cave.npz (cave_measure.py: what one sees from inside), the reef trees from terr_iceage_reef.json (reef_measure.py).

Run from the root of the repo, after the wall of ice: python -I scripts/sr2/terr_iceage_70.py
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
from copper_trim import unit
from dream_kit import G, L, LOG_ as log, SMOOTH, parts
from terr_gazebo_70 import LIGHT
from terr_hall_70 import X, Z
from terr_play_70 import SNOW
from terr_wall_70 import UP

NAME = 'terr_iceage'
load = lambda kind: json.load(open(f'{kit.HERE}/{NAME}_{kind}.json', encoding='utf-8'))
DEEP, BLUE = 'mcslime:glacier_deep_ice', 'mcslime:chiseled_monolith_ice'                      # BLUE until the glacier's own ice is painted
HARD = {*kit.FULL, SNOW, DEEP, BLUE}
KIND = (BLUE, SNOW, BLUE, BLUE, DEEP, DEEP)                                                  # shards and reef tables, heaps, blocks of ice, arches, the outer walls, the rest
FOOT = 156
AXIS = np.array([157.86, -52.69])                                                            # building 15's tunnel: y, z
ROOM = np.array([546.4, 0, -69.75])                                                          # the round room's middle
START = (485, FOOT, -53)
PLUGS = set()                                                                                # rock where the measured one had cracks
GATE = np.array([521.65, 170.3, 0])                                                       # the arches of the way to the hallway: their middle, where they spring
cave = np.load(f'{kit.HERE}/{NAME}_cave.npz')
FREE, LO = cave['free'], cave['lo'].astype(int)


def air(p):
    q = np.array(p) - LO
    return bool((q >= 0).all() and (q < FREE.shape).all() and FREE[tuple(q)])


def tunnel(x, y, z):
    """building 15's way out"""
    return x < 485 and y >= FOOT and (np.hypot(y + .5 - AXIS[0], z + .5 - AXIS[1]) < 3.9 or y < AXIS[0] and abs(z + .5 - AXIS[1]) < 3.6)


def rocks(built):
    for x, y, z, k, flat in cave['cells'].tolist():
        if (x, y, z) in built or tunnel(x, y, z):
            continue
        top = flat and air((x, y + 1, z))
        inside = np.hypot(x + .5 - ROOM[0], z + .5 - ROOM[2]) < 8 and y < 173
        G[x, y, z] = SMOOTH if k == 5 and top and (inside or y < 157) else SNOW if top and k in (1, 4, 5) else BLUE if k == 1 else KIND[k]
    for _ in range(2):                                                                       # one colour alone in another takes that one
        for p, v in list(G.items()):
            near = [G[q] for q in (kit.add(p, d) for d in kit.SIX) if q in G]
            if near and near.count(v) < 1 and v != SMOOTH:
                G[p] = max(sorted(set(near)), key=near.count)
    log['cells of the cave'] = len(G)


def smooth_floor():
    """a pit of one cell in the snow is filled, a single cell on it taken away"""
    for _ in range(2):
        tops = [p for p, v in G.items() if v == SNOW and kit.add(p, (0, 1, 0)) not in G]
        for x, y, z in tops:
            round_ = [(x + a, z + b) for a, b in kit.FLAT]
            if sum((a, y + 1, b) in G for a, b in round_) > 2 and air((x, y + 1, z)):
                G[x, y + 1, z] = SNOW
            elif sum((a, y, b) in G for a, b in round_) < 2 and (x, y - 1, z) in G:
                del G[x, y, z]
                if G[x, y - 1, z] != SNOW:
                    G[x, y - 1, z] = SNOW


def reef():
    """the reef trees, tubes of eight sides where they are thick"""
    for t in load('reef'):
        big = 'Swirl' in t['name']
        for l in t['lines']:
            q = np.array(l)
            pts, r = q[:, :3], np.maximum(q[:, 3], .1) * (1 if big else 1.15)
            d = np.gradient(pts, axis=0)
            d = np.array([unit(v) for v in d])
            side = X if abs(d.mean(0) @ X) < .7 else Z
            across, outs = [], []
            for v in d:
                side = unit(side - (side @ v) * v)
                across.append(side)
                outs.append(np.cross(v, side))
            tube(pts, d, across, outs, r)
        log['reef trees'] += 1


def tube(pts, d, across, outs, r):
    """each bit as thick as it is there, in pieces of less than a block"""
    for i in range(len(pts) - 1):
        a, b, k = pts[i], pts[i + 1], (r[i] + r[i + 1]) / 2
        t = b - a
        n = max(1, int(np.ceil(np.linalg.norm(t) / 1.5)))
        for j in range(n):
            m = a + t * (j + .5) / n
            half = np.linalg.norm(t) / n / 2 + k * .22
            for turn in ((0, 45) if k > .2 else (0,)):
                w = np.radians(turn)
                u = np.cos(w) * across[i] + np.sin(w) * outs[i]
                v = np.cross(unit(t), u)
                s = k * (.92 if turn == 0 and k <= .2 else .707)
                if k > .55:
                    play.chunk(m, (unit(t), u, v), (half, k * .924, k * .383), 'reef', (1, 1, 1, 1, 1, 1))
                    play.chunk(m, (unit(t), v, u), (half, k * .924, k * .383), 'reef', (1, 1, 1, 1, 1, 1))
                else:
                    trim.box(m, t, u, v, (half + (.01 if turn else 0), s, s), 'reef', (int(j == 0), int(j == n - 1), 1, 1, 1, 1))


def anemones():
    """bushReef01: the pink ones that glow, leaves of a crown on a short brown foot"""
    for p in parts('bushReef01'):
        w = p['size'][1]
        foot = np.array([p['mid'][0], p['lo'][1] + .1, p['mid'][2]])
        c = tuple(np.floor(foot + UP * .6).astype(int).tolist())
        c = next(((c[0], c[1] + h, c[2]) for h in range(4) if (c[0], c[1] + h, c[2]) not in G), None)
        if not c or not air(c):
            continue
        foot[1] = c[1]
        foot[[0, 2]] = np.floor(foot[[0, 2]]) + .5
        foot[1] = next((h + 1 for h in range(c[1] - 1, c[1] - 4, -1) if (c[0], h, c[2]) in G), foot[1])
        trim.box(foot + UP * .3, UP, X, Z, (.32, .16, .16), 'reef', (0, 1, 1, 1, 1, 1))
        for k in range(8):
            a = k * np.pi / 4
            r = np.array([np.cos(a), 0, np.sin(a)])
            lean = unit(UP + r * (.75 if k % 2 else .4))
            h = w * (.3 if k % 2 else .36)
            trim.box(foot + UP * .5 + lean * h, lean, np.cross(UP, r), np.cross(lean, np.cross(UP, r)), (h, .13, .09), 'anemone' if k % 2 else 'anemone_hi', (0, 1, 1, 1, 1, 1))
        LAMPS.append(tuple(np.floor(foot + UP * 1.3).astype(int).tolist()))
        log['anemones'] += 1


LAMPS = []


def growth(rng=random.Random(16)):
    """blue fans where SR2 has its bushes of blue tubes, and its curled weed as tufts"""
    def stand(x, y, z):
        for h in range(y + 2, y - 4, -1):
            if (x, h - 1, z) in G and G[x, h - 1, z] in HARD and (x, h, z) not in G and air((x, h, z)):
                return x, h, z
    for p in parts('bushReef03'):
        r = max(p['size'][0], p['size'][2]) / 2
        for a in range(-1, 2):
            for b in range(-1, 2):
                if np.hypot(a, b) <= r - .5 and (q := stand(int(np.floor(p['mid'][0])) + a, int(p['lo'][1]), int(np.floor(p['mid'][2])) + b)):
                    G[q] = L + ('coral_fan' if (a + b) % 2 else 'anemone') + '[waterlogged=false]'
                    log['fans'] += 1
    for p in parts(r'decoSeaweed0\d'):
        if q := stand(int(np.floor(p['mid'][0])), int(p['lo'][1]), int(np.floor(p['mid'][2]))):
            G[q] = 'mcslime:ember_teal_tuft'
            log['weed'] += 1


def gate(first):
    """three arches of ice one in another, SR2's caveDoor01, with the bronze ring round the outer one"""
    if first:                                                                                # room for them in the rock
        for x in range(514, 530):
            for y in range(169, 179):
                a, b = np.hypot(x + .5 - GATE[0], max(0, y + .5 - GATE[1])), np.hypot(x + .5 - GATE[0], max(0, y + .5 - 172.1))
                for z in range(-77, -69):
                    if a < 2.95 or z > -74 and b < 5.9:
                        G.pop((x, y, z), None)
                    elif z < -73 and b < 8:
                        G.setdefault((x, y, z), BLUE)
        return
    for r0, r1, z0, z1, y in ((1.75, 3.4, -77, -73.6, GATE[1]), (2.75, 4.2, -74.1, -72.5, GATE[1]), (3.65, 5.1, -73.9, -71.3, GATE[1] + .9)):
        m = np.array([GATE[0], y, (z0 + z1) / 2])
        n = int(np.ceil((z1 - z0) / 1.9))
        for k in range(n):
            trim.arc(m + Z * ((k + .5) / n - .5) * (z1 - z0), X * (r0 + r1) / 2, UP * (r0 + r1) / 2, Z, 0, 180, (z1 - z0) / n + .02, r1 - r0, 'reef', step=1.2)
        trim.arc(m + Z * .08, X * (r1 - .12), UP * (r1 - .12), Z, 0, 180, z1 - z0 + .1, .26, 'reef_edge', step=1.2)
        for s in (-1, 1):
            play.chunk(np.array([m[0] + s * (r0 + r1) / 2, (168.9 + y) / 2, m[2]]), (X * s, UP, Z), ((r1 - r0) / 2, (y - 168.9) / 2 + .02, (z1 - z0) / 2), 'reef', (1, 1, 0, 0, 1, 1))


def spikes(look=lambda t: (BLUE, 'reef')):
    """SR2's hanging ice, each spike upright on the middle of a block so that they share their pieces: whole blocks where it is thick"""
    todo = sorted(load('spikes'), key=lambda t: -max(t['r']))
    for t in todo:
        x, z = (int(np.floor(v)) for v in t['at'])
        row = []
        for i in range(len(t['r']) + 5):
            y, q = t['y'] + i, t['r'][min(i, len(t['r']) - 1)]
            if (x, y, z) in G:
                break
            if not air((x, y, z)):
                row = [] if len(row) < 2 else row
                if row:
                    break
                continue
            row.append((y, q))
        else:
            row = []
        if len(row) < 2 or (x, row[-1][0] + 1, z) not in G:
            continue
        log['ice spikes'] += 1
        rock, thin = look(t)
        for y, q in row:
            if q > .75:
                for a in range(-4, 5):
                    for b in range(-4, 5):
                        if np.hypot(a, b) < q and air((x + a, y, z + b)):
                            G.setdefault((x + a, y, z + b), rock)
            else:
                k = max(.125, round(min(q, .5) * 16) / 16)
                for turn in (0, 45):
                    w = np.radians(turn)
                    u, v = np.cos(w) * X + np.sin(w) * Z, np.cos(w) * Z - np.sin(w) * X
                    trim.box(np.array([x + .5, y + .5, z + .5]), UP, u, v, (.5 - (.01 if turn else 0), k * .707, k * .707), thin, (1, 0, 1, 1, 1, 1))


def open_up(cells):
    """takes rock away; what lay behind it was never measured, so rock comes there"""
    cells = [p for p in cells if p in G]
    gone = set(cells)
    for p in cells:
        del G[p]
    for p in cells:
        for q in (kit.add(p, d) for d in kit.SIX):
            if q not in G and q not in gone and not air(q):
                G[q] = BLUE


def cave_floor(x, y, z):
    return (x, y, z) in G and G[x, y, z] in (SNOW, DEEP)


def great_arch(first):
    """the arch over the snow's way up: three swelling ridges of ice, the outer one to the front, as SR2's caveWallCurved01 lie on each other"""
    c = np.array([0, 164.0, -39.7])
    ridges = ((2.4, 3.6, 500.2, 502.4), (3.4, 4.7, 498.8, 500.6), (4.5, 5.8, 497.4, 499.2))
    if first:
        for x in range(493, 497):                                                            # what would hang before it
            open_up([(x, y, z) for y in range(165, 172) for z in range(-47, -33) if np.hypot(y + .5 - c[1], z + .5 - c[2]) < 6.2])
        gone = []
        for x in range(497, 503):
            for y in range(162, 172):
                for z in range(-47, -33):
                    q = np.hypot(max(0, y + .5 - c[1]), z + .5 - c[2])
                    out = 5.8 if x < 499 else 4.7 if x < 500 else 3.6
                    if q < 2.4 or y > 163 and q < out:
                        if y > 163 or not cave_floor(x, y, z):
                            gone.append((x, y, z))
                    elif x > 498 and y > 163 and q < 6.4:
                        G.setdefault((x, y, z), BLUE)
        open_up(gone)
        return
    for r0, r1, x0, x1 in ridges:
        m, mid, half = c + X * (x0 + x1) / 2, (r0 + r1) / 2, (r1 - r0) / 2
        n = int(np.ceil((x1 - x0) / 1.9))
        for k in range(n):
            trim.arc(m + X * ((k + .5) / n - .5) * (x1 - x0), Z * mid, UP * mid, X, 0, 180, (x1 - x0) / n + .02, half * 2, 'reef', step=1.2)
        trim.arc(m - X * .1, Z * (r1 - .12), UP * (r1 - .12), X, 0, 180, x1 - x0 + .1, .3, 'reef_edge', step=1.2)
        for s in (-1, 1):
            play.chunk(np.array([m[0], (158.0 + c[1]) / 2, c[2] + s * mid]), (Z * s, UP, X), (half, (c[1] - 158.0) / 2 + .02, (x1 - x0) / 2), 'reef', (1, 1, 0, 0, 1, 1))


def lamps():
    """the two standing lamps before the arch, those in the round room, and the hanging ones"""
    for p in parts('labyLamp03'):
        x, z = int(np.floor(p['mid'][0])), int(np.floor(p['mid'][2]))
        y = next(h for h in range(int(p['lo'][1]) + 3, 160, -1) if (x, h - 1, z) in G)
        for h in range(4):
            G[x, y + h, z] = f'{L}arch_lamp[part={h},rotation=0]'
        log['standing lamps'] += 1
    for p in parts('labyLamp01b'):
        m, d = np.array(p['mid']), unit(np.array(p['look']) * (1, 0, 1))
        a = np.cross(UP, d)
        m = m + d * .12
        trim.box(m, UP, a, d, (.42, .17, .12), 'ember', (1, 1, 1, 1, 1, 1))
        for s in (-1, 1):
            trim.box(m + a * s * .27 - UP * .1, UP, a, d, (.5, .1, .2), 'stone', (1, 1, 1, 1, 0, 1))
        trim.box(m - UP * .55, UP, a, d, (.12, .42, .24), 'stone', (1, 1, 1, 1, 0, 1))
        trim.arc(m + UP * .4, a * .27, UP * .27, d, 0, 180, .4, .2, 'stone', step=.4)
        LAMPS.append(tuple(np.floor(m + d * 1.2).astype(int).tolist()))
        log['lamps in the wall'] += 1
    for p in parts(r'labyLampHanging0[12]'):
        m = np.array(p['mid'])
        c = tuple(np.floor(m).astype(int).tolist())
        top = next((h for h in range(c[1] + 1, c[1] + 16) if (c[0], h, c[2]) in G), c[1] + 5)
        trim.bar(m + UP * .75, np.array([m[0], top, m[2]]), X, .1, .1, 'steel', step=1.6)
        trim.box(m + UP * .62, UP, X, Z, (.13, .2, .2), 'steel', (1, 1, 1, 1, 1, 1))
        trim.box(m, UP, X, Z, (.5, .13, .13), 'ember', (1, 0, 1, 1, 1, 1))
        for s in (-1, 1):
            trim.box(m + X * s * .18, UP, X, Z, (.5, .03, .05), 'steel', (1, 0, 1, 1, 1, 1))
        LAMPS.append(c)
        log['hanging lamps'] += 1


def charms():
    """the bronze tools on their chains, before the arch and under the round room's roof"""
    low = [(np.array(p['mid']), p['mesh']) for p in parts(r'labyHanging0\d')]
    for p in parts('labyHangingTop'):
        t = np.array(p['mid'])
        near = [c for c in low if np.hypot(c[0][0] - t[0], c[0][2] - t[2]) < .5 and 0 < t[1] - c[0][1] < 9]
        e = min(near, key=lambda c: abs(c[0][1] - t[1])) if near else (t - UP * (6 if t[1] > 182 else 2.6), '')
        e, kind = np.array([t[0], e[0][1], t[2]]), e[1]
        c = tuple(np.floor(t).astype(int).tolist())
        top = next((h for h in range(c[1], c[1] + 14) if (c[0], h, c[2]) in G), t[1])
        t[1] = max(t[1], top - .09)
        trim.bar(t, e + UP * .35, X, .1, .1, 'copper', step=1.6)
        trim.box(t, X, Z, UP, (.26, .26, .09), 'copper', (1, 1, 1, 1, 1, 1))
        if re.search('0[34]', kind):
            trim.arc(e, X * .3, UP * .3, Z, 0, 360, .14, .12, 'copper', step=.4)
        else:
            trim.box(e, X, UP, Z, (.2, .36, .08), 'copper', (1, 1, 1, 1, 1, 1))
        log['charms'] += 1


def on_arc(p, t, more=0.):
    """whether a point lies in the quarter that one of SR2's wide curved stones takes, and how far from its middle"""
    c, r0, r1, _ = play.ARCS[t['kind']]
    M = np.array(t['m'])
    m = np.array(t['at']) + M @ np.array([c, 0, 0])
    k = np.linalg.norm(M[:, 0])
    v = np.array([p[0] - m[0], 0, p[1] - m[2]])
    q = np.hypot(v[0], v[2])
    return v @ unit(np.array(t['at']) - m) > .707 * q and r0 * k - more < q < r1 * k + more


def room_wall():
    """SR2's curved stones stand before the rock: room for them, and rock behind"""
    walls = [t for t in load('stones') if t['kind'] == 'A_01' and t['at'][1] > 172]
    for x in range(535, 556):
        for z in range(-80, -58):
            for t in walls:
                y0 = int(round(t['at'][1]))
                if on_arc((x + .5, z + .5), t, -.1):
                    for y in range(y0, y0 + 2):
                        G.pop((x, y, z), None)
                elif on_arc((x + .5, z + .5), t, 1.2) and np.hypot(x + .5 - 545, z + .5 + 68.9) > 7:
                    for y in range(y0, y0 + 2):
                        G.setdefault((x, y, z), BLUE)


def room():
    """the round room: the drum in its roof, the bed with the tree"""
    for x in range(543, 550):
        for z in range(-74, -66):
            q = np.hypot(x + .5 - 546.45, z + .5 + 69.75)
            if q < 2.3:
                for y in (178, 179, 180):
                    G.pop((x, y, z), None)
            if q < 3.4:
                G.setdefault((x, 181, z), BLUE)
                if q >= 2.3:
                    G.setdefault((x, 180, z), BLUE)
    play.drum(np.array([546.45, 0, -69.75]), 1.78, 179.0, 180.5)
    for p in parts('labyrinthPlanter03')[:1]:
        m = np.array([p['mid'][0], 0, p['mid'][2]])
        n = 172.0
        for k in range(8):
            a = np.radians(22.5 + 45 * k)
            r = np.array([np.cos(a), 0, np.sin(a)])
            trim.box(m + r * 1.12 + UP * (n + .22), np.cross(UP, r), r, UP, (.52, .1, .22), 'copper', (1, 1, 1, 1, 0, 1))
        x, z = int(np.floor(m[0])), int(np.floor(m[2]))
        G[x, 171, z] = 'minecraft:rooted_dirt'
        G[x, 172, z] = 'mcslime:pogofruit_log[axis=y]'
        for a in range(-1, 2):
            for b in range(-1, 2):
                if abs(a) + abs(b) < 2:
                    G[x + a, 173, z + b] = G[x + a, 174, z + b] = 'mcslime:pogofruit_leaves[persistent=true]'
        log['pogo tree'] += 1


def light():
    """SR2's cave is bright all over: lights that one does not see, well apart"""
    spots = []
    C = np.argwhere(FREE) + LO
    C = C[(C[:, 1] < 186)]
    random.Random(4).shuffle(order := list(map(tuple, C[(C[:, 0] % 7 == 3) & (C[:, 1] % 6 == 2) & (C[:, 2] % 7 == 2)].tolist())))
    for p in [*LAMPS, *order]:
        if p in G or not air(p) or any(sum((a - b) ** 2 for a, b in zip(p, q)) < 30 for q in spots):
            continue
        G[p] = LIGHT
        spots.append(p)
    log['lights'] = len(spots)


def build():
    kit.measured(NAME)
    kit.KEEP.clear()
    built = set().union(*(hall.built(n) for n in ('terr_play', 'terr_lab', 'terr_glacier')))
    rocks(built)
    smooth_floor()
    for _ in range(4):
        b = [p for p in kit.bumps(HARD) if p in G]
        if not b:
            break
        for p in b:
            del G[p]
    PLUGS.update(holes(built))
    for q in PLUGS:
        G[q] = DEEP
    great_arch(True)
    gate(True)
    room_wall()
    room()
    gate(False)
    great_arch(False)
    spikes()
    play.stones(load('stones'), lambda t: False)
    for b in load('blocks'):
        play.chunk(np.array(b['at']), tuple(np.array(b['axes'])), np.array(b['half']), 'stone')
    for t in load('trims'):
        if t['at'][0] > 500:
            trim.sr2(t)
    play.drum(np.array([490.15, 0, -38.9]), 1.0, 176.4, 177.1)
    lamps()
    charms()
    reef()
    anemones()
    growth()
    for _ in range(4):
        for p in [p for p in kit.bumps(HARD) if p in G and p not in PLUGS]:
            del G[p]
    for n, p in kit.pieces():
        if n < 12 and G.get(p) in HARD and p not in PLUGS:
            del G[p]
    held = trim.place(G, solid=built)
    G.update(held)
    log['cells of trims'] = len(held)
    light()
    for p in [p for p in G if p in built]:
        del G[p]


def lists():
    cell = lambda p: tuple(int(np.floor(v)) for v in (p['mid'][0], p['lo'][1] + .3, p['mid'][2]))
    m = []
    for kind, mesh in (('crate（箱子）', 'Body'), ('chicken_nest（雞窩）', 'nestChicken01'), ('Shadow Plort 收集台', 'plortCollector_base'), ('fruit（cuberry 樹枝）', 'treeBranch')):
        for p in parts(mesh):
            if p['mid'][0] > 485:
                m.append({'kind': kind, 'sr2_node': p['path'].split('/')[-2], 'at': cell(p)})
    for name, kind in (('patchCarrot', 'veggie（蘿蔔）'), ('patchTater', 'veggie（Turbo Tater）')):
        for p in sorted({q['path'].split('/Bed')[0]: q for q in kit.PARTS if name in q['path'] and 'Dirt' in q['path']}.items()):
            q = dict(p[1], mid=[(a + b) / 2 for a, b in zip(p[1]['lo'], p[1]['hi'])])
            m.append({'kind': kind, 'sr2_node': p[0].split('/')[-1], 'at': cell(q)})
    return {
        'sr2_cell': 'zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_IceAgeGlacier',
        'build_note': 'scripts/sr2/terr_iceage_70.py。岩壁照 SR2 模型檔從洞裡看得到的面做成冰和雪，珊瑚樹逐棵照模型的中線，顏色照使用者的錄影（play4/seg_010，69–114 秒）。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'西': '第 15 棟的石隧道 (485, 156, −53)。', '北': '銅環圓拱 (521, 168, −74)，接第 17 棟冰河走廊；第 16 棟蓋到 z −76。', '上': '洞頂的天窗，x 507..537、z −62..−34，y 215 以上是天空。'},
        'mechs': m}


def holes(built):
    """cells beside the cave's air that are neither air nor rock, but for its ways out"""
    inside = [tuple(p) for p in (np.argwhere(FREE) + LO).tolist()]
    out = {q for p in inside if p not in G for q in (kit.add(p, d) for d in kit.SIX) if q not in G and q not in built and not air(q)}
    return sorted(q for q in out if not (q[1] > 213 or q[0] < 484 and q[1] < 162 or q[2] < -74))


def check():
    left = holes(set().union(*(hall.built(n) for n in ('terr_play', 'terr_lab', 'terr_glacier'))))
    left = [q for q in left if not (515 < q[0] < 528 and q[2] < -69) and np.hypot(max(0, q[1] - 163.5), q[2] + 40.2) > 6.5 and np.hypot(q[0] - 545, q[2] + 69.4) > 9]
    print('holes to the outside, but for the arches and the round wall', len(left), left[:20])
    loose = [(n, p, G[p][8:44]) for n, p in kit.pieces() if not re.search('light|copper_trim|lamp|fan|anemone', G[p])]
    loose = [q for q in loose if q[1] not in PLUGS]
    print('loose pieces', len(loose), loose[:14])
    b = [p for p in kit.bumps(HARD) if p not in PLUGS]
    print('single blocks that stick out', len(b), b[:12], 'cracks filled', len(PLUGS))
    keep = dict(G)
    for p, v in keep.items():
        if re.search(r'light\[|fan\[|anemone\[', v) or 'copper_trim[' in v and not trim.mask(json.loads(trim.book()[int(re.search(r'part=(\d+)', v)[1])])):
            del G[p]
    seen, lost = kit.reach(START, lambda x, z: x > 483 and z > -77)
    print('one can walk to', len(seen), 'not back from', len(lost), sorted(lost)[:8])
    for n, t in (('the arch to the hallway', lambda p: p[2] < -73 and 515 < p[0] < 528), ('the round room', lambda p: p[0] > 545 and p[2] < -62), ('the nest', lambda p: p[0] > 540 and p[2] > -40), ('the upper hall', lambda p: 512 < p[0] < 530 and p[1] > 166)):
        print(' ', n, any(map(t, seen)))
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
