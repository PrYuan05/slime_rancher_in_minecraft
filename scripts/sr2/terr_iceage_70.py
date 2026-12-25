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
import ice_smooth as smooth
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
DEEP, BLUE = 'mcslime:labyrinth_deep_glacier_ice', 'mcslime:labyrinth_glacier_ice'
HARD = {*kit.FULL, SNOW, DEEP, BLUE}
KIND = (BLUE, SNOW, BLUE, BLUE, DEEP, DEEP)                                                  # shards and reef tables, heaps, blocks of ice, arches, the outer walls, the rest
FOOT = 156
AXIS = np.array([157.86, -52.69])                                                            # building 15's tunnel: y, z
ROOM = np.array([546.4, 0, -69.75])                                                          # the round room's middle
START = (485, FOOT, -53)
SHUT = []                                                                                    # what `seal` is to close when all the loose rock is gone
OTHERS = set()                                                                               # cells of the buildings next to it
LATE = []                                                                                    # the arches, to be joined to the rock when all of it is there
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


def box_of(rings):
    """the cells round a piece of ice"""
    P = np.concatenate([np.asarray(r) for r in rings])
    lo, hi = np.floor(P.min(0)).astype(int), np.floor(P.max(0)).astype(int)
    return [tuple((lo + d).tolist()) for d in np.ndindex(*(hi - lo + 1))]


def legs(rings, at):
    """an arch goes on straight down to the floor, so that the way is not narrower at one's feet"""
    down = lambda r: [np.asarray(r) - UP * h for h in (.55, 1.1, 1.65, 2.2)]
    return down(rings[0])[::-1] + rings + down(rings[-1])


def door_rings():
    """SR2's two thick rings of ice, one in the other, and a third behind them for the throat of the way"""
    M = load('ice')['rings']
    at = np.array([GATE[0], M['at'][1], M['at'][2]])
    out = []
    for r, least in zip(M['cuts'], (3.0, 2.1)):
        rings = []
        cuts = np.array(sorted((q if q[0] < 270 else [q[0] - 360, *q[1:]] for q in r), key=lambda q: q[0]))
        for _ in range(3):                                                                   # even all round, or its panes would be twisted
            cuts[1:-1, 1:] = (cuts[:-2, 1:] + 2 * cuts[1:-1, 1:] + cuts[2:, 1:]) / 4
        for a, mid, z, h, w in cuts:
            if -1 < a < 181:
                lo, hi = max(mid - h, least), max(mid + min(h, 1.7), least + 2)
                d = X * np.cos(np.radians(a)) + UP * np.sin(np.radians(a))
                rings.append(smooth.round_ring(at + d * (lo + hi) / 2 + Z * z, d * (hi - lo) / 2, Z * min(w, 1.9)))
        out.append(legs(rings, at))
    out.append(legs([smooth.round_ring(at + (X * np.cos(a) + UP * np.sin(a)) * 2.9 + Z * -2.9, (X * np.cos(a) + UP * np.sin(a)) * .8, Z * 1.1) for a in np.radians(range(0, 181, 9))], at))
    return out


def gate(first):
    """three arches of ice one in another, SR2's caveDoor01, with the bronze ring round the outer one"""
    if first:                                                                                # room for them in the rock
        before = set(G)
        for x in range(514, 530):
            for y in range(169, 179):
                a, b = np.hypot(x + .5 - GATE[0], max(0, y + .5 - GATE[1])), np.hypot(x + .5 - GATE[0], max(0, y + .5 - 172.1))
                for z in range(-77, -69):
                    if a < 2.95 or z > -74 and b < 5.9:
                        G.pop((x, y, z), None)
                    elif z < -73 and b < 8:
                        G.setdefault((x, y, z), BLUE)
        for rings in door_rings():
            for p in box_of(rings):
                if p[1] > 168 and smooth.within(np.array(p) + .5, rings):
                    G.pop(p, None)
        for x, y, z in np.ndindex(16, 11, 8):
            q = np.hypot(x + 514.5 - GATE[0], max(0, y + 169.5 - 170.5))
            if q < (3.3 if z < 3 else 4.2 if z < 5 else 5):
                G.pop((x + 514, y + 169, z - 77), None)
        SHUT.append((before, door_rings(), (511, 167, -78), (532, 180, -66)))
        return
    LATE.append((door_rings(), lambda p: p[1] > 168.4, (False, False), (509, 165, -80), (535, 183, -64), lambda p: np.minimum(np.where((p[..., 2] > -70.2) | (p[..., 2] < -75.5), -1., 1.), np.hypot(p[..., 0] - GATE[0], np.maximum(0, p[..., 1] - 171)) - 2.2)))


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


def seal(before, pieces, lo, hi):
    """rock behind the rock that was taken away since `before`, and wherever the cave between lo and hi has none; where the ice reaches out of the cave, round it"""
    gone = before - set(G)
    near = [tuple((np.array(lo) + d).tolist()) for d in np.ndindex(*(np.array(hi) - lo))]
    todo, seen = [p for p in near if p not in G and (p in gone or air(p))], set()
    while todo:
        p = todo.pop()
        for q in (kit.add(p, d) for d in kit.SIX):
            if q in G or q in gone or q in seen or q in OTHERS or air(q) or q[2] < -79:
                continue
            seen.add(q)
            if any(smooth.within(np.array(q) + .5, r) for r in pieces):
                todo.append(q)
            else:
                G[q] = BLUE
                PLUGS.add(q)


def cave_floor(x, y, z):
    return (x, y, z) in G and G[x, y, z] in (SNOW, DEEP)


SHIFT = np.array([0, .3, 0])                                                                 # a little higher, for a player's head


def arch_ice():
    """SR2's hood of ice over the snow, a wavy sheet with a thick front, and the ropes that lie twisted on it"""
    M = load('ice')
    at, hood = np.array(M['hood']['at']) + SHIFT, []
    for a, line in M['hood']['cuts']:
        d = Z * np.cos(np.radians(a)) + UP * np.sin(np.radians(a))
        q = np.array(line)
        t = np.gradient(q[:, :2], axis=0)
        n = np.stack([t[:, 1], -t[:, 0]], 1) / np.linalg.norm(t, axis=1)[:, None]                # away from the way through
        n *= np.sign(n[:, :1])
        h = np.maximum(q[:, 2:], .28)
        up, low = q[:, :2] + n * (h + .3), q[:, :2] - n * h
        P = np.concatenate([low, [q[-1, :2] + t[-1] * .3], up[::-1], [q[0, :2] - t[0] * .3]])
        hood.append(at + P[:, :1] * d + P[:, 1:] * X)
    out = [hood]
    for r in M['ropes']:
        q = np.array(r['line'])
        out.append([smooth.round_ring(p[:3] + SHIFT, p[3:6] * min(1, 1.9 / np.linalg.norm(p[3:6])), p[6:] * min(1, 1.1 / np.linalg.norm(p[6:]))) for p in q])
    return out


def hood():
    """the hood's cuts for `smooth`: the middle of the sheet and half its thickness"""
    M, out = load('ice')['hood'], []
    for a, line in M['cuts']:
        q = np.array(line)
        t = np.gradient(q[:, :2], axis=0)
        n = np.stack([t[:, 1], -t[:, 0]], 1) / np.linalg.norm(t, axis=1)[:, None]
        n *= np.sign(n[:, :1])
        out.append((a, np.concatenate([q[:, :2] + n * .27, np.maximum(q[:, 2:], .28) + .27], 1)))
    return out, np.array(M['at']) + SHIFT


def great_arch(first):
    """the arch over the snow's way up: SR2's hood of ice with the twisted ropes on it, solid inside and a skin one sees through round it"""
    c = np.array([0, 164.0, -41.9])
    pieces = arch_ice()
    if first:
        before = set(G)
        for x in range(493, 497):                                                            # what would hang before it
            open_up([(x, y, z) for y in range(165, 172) for z in range(-49, -35) if np.hypot(y + .5 - c[1], z + .5 - c[2]) < 6.2])
        gone = []
        for x in range(497, 503):
            for y in range(162, 172):
                for z in range(-49, -35):
                    q = np.hypot(max(0, y + .5 - c[1]), z + .5 - c[2])
                    out = 5.8 if x < 499 else 4.7 if x < 500 else 3.6
                    if q < 2.4 or y > 163 and q < out:
                        if y > 163 or not cave_floor(x, y, z):
                            gone.append((x, y, z))
        open_up(gone)
        inside = {p for rings in pieces for p in box_of(rings) if smooth.within(np.array(p) + .5, rings) and not cave_floor(*p)}
        open_up({(x - k, y, z) for x, y, z in inside for k in range(4) if x - k < 498 and y > 162 and z < -39 or not k})
        for p in inside:
            G.pop(p, None)
        SHUT.append((before | inside, pieces, (491, 158, -50), (508, 178, -32)))
        return
    LATE.append((pieces, lambda p: True, (True, True), (489, 156, -52), (510, 180, -30), lambda p: np.where(p[..., 1] > 162, np.hypot(np.maximum(0, p[..., 1] - 164), p[..., 2] + 41.9) - 2.6, 1.)))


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
    OTHERS.update(built)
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
    hallway = np.load(f'{kit.HERE}/terr_ice_hall_cave.npz')                                     # the next building: its air and its blocks
    OTHERS.update(map(tuple, (np.argwhere(hallway['free']) + hallway['lo'].astype(int)).tolist()), hall.built('terr_ice_hall'))
    for a in SHUT:
        seal(*a)
    for pieces, only, ends, lo, hi, way in LATE:
        joined = lambda: smooth.Smooth([p for p, v in G.items() if v in HARD and v != SNOW], pieces, lo, hi, 2.0 if len(pieces) > 3 else 1.2, way, hood() if len(pieces) > 3 else None)
        join = joined()
        out = [p for p in G if G[p] in (BLUE, DEEP) and all(a + 1 < c < b - 2 for a, c, b in zip(lo, p, hi)) and kit.add(p, (0, 1, 0)) in G and way(np.array(p) + .5) > 0 and join.clear(p)]
        there = set(G).union(*(a[0] for a in SHUT))
        for p in out:
            del G[p]
        seal(there, pieces, lo, hi)                                                          # no way out where they were
        for _ in range(4):                                                                   # the ice is worked out anew without blocks that now stand alone
            alone = [p for p in kit.bumps(HARD) if G[p] in (BLUE, DEEP) and p not in PLUGS and all(a < c < b for a, c, b in zip(lo, p, hi))]
            if not alone:
                break
            for p in alone:
                del G[p]
            seal(there, pieces, lo, hi)
            join = joined()
        log['blocks shaped after an arch'] += len(out)
        if len(pieces) > 3:                                                                  # the narrow gap between the great arch's right foot and the ice beside it
            G.update({(x, y, z): BLUE for x in range(498, 503) for y in range(160, 166) for z in (-38, -37) if (x, y, z) not in G})
        log['parts of an arch, body and skin ' + str(join.lay(G, 2, 4.5 if len(pieces) > 3 else 1.5))] += 1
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
