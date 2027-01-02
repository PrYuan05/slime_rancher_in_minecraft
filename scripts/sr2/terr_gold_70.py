"""Terrarium 11, the gold room and the shaft below it (SR2 zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_GoldRoom, cellTerrarium_DropToTheDepths)
at 70%: behind the Shadow door an eight sided room of gold and glass with a round stone pillar in the middle. The button before it lets the pillar down
forty blocks; one drops after it into a round hall of old stone, whose broken side leads to the lava.

It also writes terr_gold_pillar: the pillar's head, which the mechanism moves. The lookout over the room (y 157 and up) is a building of its own.

Run from the root of the repo, after building 10: python -I scripts/sr2/terr_gold_70.py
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
import terr_hall_70 as hall
import terr_secrets_70 as sec                                                                # its fill, dig and fallen blocks
import terr_wall_70 as wall
from dream_kit import G, LOG_ as log, MOSS, ROCK, SMOOTH
from terr_gate_70 import CLEAR
from terr_gazebo_70 import LIGHT, SLAB
from terr_hall_70 import X, Z, parts
from terr_wall_70 import UP

NAME, PILLAR = 'terr_gold', 'terr_gold_pillar'
FEET, LOW, DROP = 144, 104, 40
CX, CZ = 384.0, -11.0                                                                        # the middle of the pillar, the shaft and the hall below
ROOM = ((377, -24), (390, -24), (397, -17), (397, -6), (389, 2), (378, 2), (370, -6), (370, -17))      # the room's corners
TOP, ROOF, IN = 153.3, 155.7, .5                                                            # where the glass walls end, the skylight's height and size
RS, RH = 3.95, 9.0                                                                           # the shaft and the hall below
BUTTON = {(x, FEET, z) for x in range(382, 386) for z in range(-20, -16)} | {(x, FEET + 1, z) for x in (383, 384) for z in (-19, -18)}   # the button's own cells: no trim is drawn from them, or it would go when the button is put there
CAVE = np.radians(31)                                                                        # which way the broken side looks
SAND = 'mcslime:ss_golden_sand'
GRASS = 'mcslime:ev_amber_tuft'
LEAF = 'mcslime:ember_cypress_leaves'
AIR = sec.AIR
AIR.clear()
C = lambda y: np.array([CX, y, CZ])


def ray(a):
    return np.array([np.cos(a), 0, np.sin(a)])


def inside(x, z, off=0.0):
    """in the eight sided room, `off` away from its walls"""
    for (x0, z0), (x1, z1) in zip(ROOM, ROOM[1:] + ROOM[:1]):
        n = np.array([-(z1 - z0), x1 - x0]) / np.hypot(x1 - x0, z1 - z0)
        if (x - x0) * n[0] + (z - z0) * n[1] < off:
            return False
    return True


def split(p, q, wide=1.9):
    """p to q in equal pieces: their middles, their length"""
    n = max(1, int(np.ceil(np.linalg.norm(q - p) / wide)))
    return [p + (q - p) * (i + .5) / n for i in range(n)], np.linalg.norm(q - p) / n


def drum(mid, r, y0, y1, out=1, mat='wall60', n=16, skip=lambda a: False, turn=0):
    """the round face of a drum (out: 1 seen from outside, -1 from within)"""
    side = 2 * r * np.tan(np.pi / n)
    for i in range(n):
        d = ray((i + .5 + turn) * 2 * np.pi / n)
        if skip((i + .5) * 360 / n):
            continue
        t = np.cross(UP, d)
        rows, h = split(UP * y0, UP * y1, 1.94)
        cols, w = split(-t * side / 2, t * side / 2)
        for a in rows:
            for b in cols:
                trim.box(mid * (1, 0, 1) + a + b + d * (r - out * .0625), t, UP, d * out, (w / 2, h / 2, .0625), mat, (0, 0, 0, 0, 0, 1))


def rings(mid, r0, r1, high, mat='brass', wide=1.1, gap=.07, out=UP, x=X, y=Z):
    """a round floor of boards laid in rings, with narrow gaps between them"""
    n = max(1, round((r1 - r0) / wide))
    w = (r1 - r0) / n
    for i in range(n):
        r = r0 + w * (i + .5)
        trim.arc(mid + out * high / 2, x * r, y * r, out, 0, 360, w - gap, high, mat, step=1.4 if r > 5 else 1.1 if r > 3 else .85 if r > 1.5 else .6)


def room():
    for x in range(368, 399):
        for z in range(-24, 4):
            if inside(x + .5, z + .5, -.2):
                G[x, 141, z] = G[x, 142, z] = SMOOTH
                AIR.update((x, y, z) for y in range(143, 157))
            elif inside(x + .5, z + .5, -1.6):                                               # the low wall the glass stands on
                for y in range(140, 144):
                    G[x, y, z] = SMOOTH
    for x in range(369, 398):                                                                # floor: gold plates; sand and gold grass along the south
        for z in range(-24, 3):
            if inside(x + .5, z + .5, .3) and z > -7 and not inside(x + .5, z + .5, 2.3 + .7 * np.sin(x * 1.3)) and abs(x - 383.5) > 2:
                G[x, 143, z] = SAND
    for x in range(369, 398):
        for z in range(-24, 3):
            if inside(x + .5, z + .5, -.2) and (x, 143, z) not in G and np.hypot(x + .5 - CX, z + .5 - CZ) > 3.4:
                trim.box(np.array([x + .5, 143.9, z + .5]), X, Z, UP, (.5, .5, .1), 'brass', (0, 0, 0, 0, 0, 1))
    for (x0, z0), (x1, z1) in zip(ROOM, ROOM[1:] + ROOM[:1]):                                # walls of glass, the roof that leans in, the skylight
        p, q = np.array([x0, 0, z0], float), np.array([x1, 0, z1], float)
        t, m = trim.unit(q - p), np.array([383.5, 0, -11.0])
        n = np.cross(UP, t)
        n = n if np.dot(m - p, n) > 0 else -n
        cols, w = split(p, q)
        if z0 != -24 or z1 != -24:
            rows, h = split(UP * FEET, UP * TOP, 1.94)
            for a in cols:
                for b in rows:
                    trim.pane(a + b, t, UP, n, w, h)
        u, v = (m + (c - m) * IN for c in (p, q))
        k = 4
        for i in range(k):
            f, g = i / k, (i + 1) / k
            a0, a1 = p + (u - p) * f + UP * (TOP + (ROOF + .3 - TOP) * f), p + (u - p) * g + UP * (TOP + (ROOF + .3 - TOP) * g)
            b0, b1 = q + (v - q) * f + UP * (TOP + (ROOF + .3 - TOP) * f), q + (v - q) * g + UP * (TOP + (ROOF + .3 - TOP) * g)
            lean = trim.unit((a1 + b1) / 2 - (a0 + b0) / 2)
            row, w = split(a0 + (a1 - b1 - a0 + b0) * .0 + (a1 + b1 - a0 - b0) / 4, b0 + (a1 + b1 - a0 - b0) / 4)
            for c in row:
                trim.pane(c, t, lean, np.cross(t, lean), w, np.linalg.norm((a1 + b1) / 2 - (a0 + b0) / 2))
    for x in range(375, 392):
        for z in range(-20, -3):
            if all(np.array([x + .5 - 383.5, 0, z + .5 + 11.5]) @ ray(np.pi / 8 * (2 * k + 1)) < 7.1 for k in range(8)):
                trim.box(np.array([x + .5, ROOF + .12, z + .5]), X, Z, -UP, (.5, .5, .04), 'lamp', (0, 0, 0, 0, 1, 1))
    sec.fill(376, 391, 150, 153, -25, -25)                                                   # the wall over the door


def frames():
    """SR2's own bronze frames; those of the wall with the door come forward with it"""
    skip = re.compile('Hanging|Vista|iniature|Switch|HallwayOfSecrets')
    T = json.load(open(f'{kit.HERE}/{NAME}_trims.json', encoding='utf-8'))
    use = []
    for t in T:
        a, b = trim.ends(t) if not t['kind'].startswith('archCurved') else [np.array(t['at'], float)] * 2
        m = (a + b) / 2
        if 369 < m[0] < 398 and -28 < m[2] < 3.5 and 142 < m[1] < 156.6 and not skip.search(t['path']) and not (t['kind'].startswith('ring') and np.hypot(m[0] - CX, m[2] - CZ) < 3):
            use.append(t)
    for t in use:                                                                            # the two bows over the door: flatter, or their top is behind the leaning glass
        if t['kind'].startswith('arch0') and t['at'][2] < -24.2 and t['at'][1] > 150:
            low = min(trim.ends(t)[k][1] for k in (0, 1))
            t['at'][1] = low + (t['at'][1] - low) * .7
            t['m'][1] = [v * .7 for v in t['m'][1]]
    was = len(trim.WAITING)
    foyer.lay_trims(use, [(142, 143.7, FEET)], lambda t, m: np.array([0, 0, 1.1]) if m[2] < -24.2 else None)
    trim.WAITING[was:] = [(*w[:3], 'brass' if w[3] in ('copper', trim.RIB) else w[3], w[4]) for w in trim.WAITING[was:]
                          if abs(w[0][1] - FEET) > .3 or np.hypot(w[0][0] - CX, w[0][2] + 18) > 3.1]            # none across the button's stone foot


def middle():
    """the round boards round the pillar, the gold ring round the button (its stone foot is the button's own)"""
    rings(C(FEET), 4.1, 5.1, .3, wide=1.15)
    rings(C(FEET), 5.1, 7.5, 1 / 16, wide=1.2)                                               # lower than the button's stone foot, which stands across it
    rings(C(FEET), 2.95, 4.05, .42)
    for x in (379.5, 387.5):                                                                 # the two columns by the door
        sec.pillar(x, -22.5)
    s = np.array([CX, FEET, -18.0])
    rings(s, 1.78, 2.95, 1.5 / 16, wide=1.17)
    for x in range(382, 386):
        for z in range(-20, -16):
            if np.hypot(x + .5 - CX, z + .5 + 18) < 1.2:
                G[x, 143, z] = SMOOTH


STATUES = (((382, 146, 0), 'laughing', 8, 1.5), ((384, 146, 0), 'sleeping', 8, 1.5),                                              # on the upper step
           ((380, 145, -1), 'smiling', 9, 1.4), ((383, 145, -2), 'laughing', 8, 1.3), ((386, 145, -1), 'sleeping', 7, 1.4),           # on the lower one
           ((378, FEET, -2), 'laughing', 9, 1.5), ((388, FEET, -2), 'laughing', 7, 1.5), ((380, FEET, -4), 'sleeping', 8, 1.3),        # on the floor
           ((386, FEET, -4), 'smiling', 8, 1.3), ((376, FEET, -3), 'smiling', 10, 1.2), ((390, FEET, -3), 'smiling', 6, 1.2))
STEPS = np.array([383.5, 0, 1.6]), ((4.4, FEET), (2.4, FEET + 1))                            # their middle; radius and foot of each


def south():
    """the great round frame in the south; before it two round steps of stone with SR2's golden slime statues, whole ones only (the startled one is cracked too), each on its own flat place"""
    m = np.array([383.6, 146.8, 1.55])
    rings(m, .1, 5.2, .16, 'copper', wide=1.3, gap=-.03, out=-Z, x=X, y=UP)
    for x in range(378, 390):                                                                # no daylight through its seams
        for y in range(FEET, 153):
            if np.hypot(x + .5 - m[0], y + .5 - m[1]) < 5.4:
                trim.box(np.array([x + .5, y + .5, 1.68]), X, UP, -Z, (.5, .5, .04), 'copper', (0, 0, 0, 0, 1, 1))
    mid, steps = STEPS
    for r, y in steps:
        for x in range(378, 389):
            for z in range(-3, 1):
                if np.hypot(abs(x + .5 - mid[0]) + .5, abs(z + .5 - mid[2]) + .5) < r - .1:
                    G[x, y, z] = SMOOTH
        for back, y0, y1, mat in ((.68, 0, .82, 'stone'), (.64, .81, 1.1, 'copper')):       # the round rim; its cap lies on the blocks, not level with them
            trim.arc(mid + UP * (y + (y0 + y1) / 2), X * (r - back), Z * (r - back), UP, 180, 360, 1.3, y1 - y0, mat, step=1.1 if r > 3 else .8)
        n = max(3, round(np.pi * (r - .64) / (1.1 if r > 3 else .8)))                        # as many boards as the cap's arc has: a peg behind each joint, no light through it
        for a in np.pi + np.pi * np.arange(1, n) / n:
            ray = X * np.cos(a) + Z * np.sin(a)
            trim.box(mid + UP * (y + .955) + ray * (r - .055), ray, np.cross(UP, ray), UP, (.08, .06, .085), 'copper', (1, 1, 1, 1, 0, 0))
    trim.arc(mid + UP * (FEET + 1.032), X * 2.6, Z * 2.6, UP, 180, 360, 1.3, .03, 'copper', step=.9)          # thin plates inside the rims, a hair lower, and clear of the upper rim's underside
    trim.box(mid + UP * (FEET + 2.015) - Z * .62, X, Z, UP, (1.35, .62, .015), 'copper', (1, 1, 1, 1, 0, 1))
    for p, face, turn, wide in STATUES:
        G[p] = f'mcslime:ruin_slime_statue_{face}[pose=floor,rotation={turn}]{{id:mcslime:ruin_slime_statue,Scale:{wide},Tilt:0,Gold:1}}'
        log['slime statues'] += 1


def statues_stand():
    """each has ground under its foot and nothing else in its body"""
    def full(q):
        c = tuple(int(np.floor(v)) for v in q)
        v = G.get(c, '')
        if 'copper_trim[' in v:
            a, b, d = (int((q[i] - c[i]) * 4) for i in range(3))
            return trim.mask(json.loads(trim.book()[int(re.search(r'part=(\d+)', v)[1])])) >> (a + 4 * d + 16 * b) & 1
        return bool(v) and not any(w in v for w in ('statue', 'light['))
    for (x, y, z), face, _, wide in STATUES:
        foot = [full((x + .5 + r * wide * np.cos(a), y - .02, z + .5 + r * wide * np.sin(a))) for r in (0, .15, .3) for a in np.arange(0, 6.28, .4)]
        body = [q for h in (.12, .3, .45, .6, .8) for r in (.2, .35, .47) for a in np.arange(0, 6.28, .3)
                for q in [(x + .5 + r * wide * np.cos(a), y + h * wide, z + .5 + r * wide * np.sin(a))] if (r / .5) ** 2 + ((h - .45) / .48) ** 2 < 1 and full(q)]
        print('statue', (x, y, z), face, 'foot on the ground', round(np.mean(foot), 2), 'in something', len(body), [tuple(round(float(v), 1) for v in q) for q in body[:3]])


def hangings():
    """the bronze charms on their chains under the roof"""
    tops = [p['mid'] for p in parts('labyHangingTop', lambda p: p['mid'][1] < 156.5)]
    charms = [(p['mid'], p['mesh']) for p in parts(r'labyHanging0\d', lambda p: p['mid'][1] < 156.5)]
    for t in tops:
        near = [c for c in charms if np.hypot(c[0][0] - t[0], c[0][2] - t[2]) < .45]
        low = np.array(min(near, key=lambda c: abs(c[0][1] - t[1]))[0] if near else (t[0], t[1] - 2.4, t[2]))
        t, low = np.array([low[0], t[1], low[2]]), low
        if low[2] < -23.4:
            continue
        trim.bar(t + UP * .5, low + UP * .35, X, .1, .1, 'copper', step=1.6)
        trim.box(t, X, Z, UP, (.28, .28, .09), 'copper', (1, 1, 1, 1, 1, 1))
        if near and re.search('0[35]', near[0][1]):
            trim.arc(low, X * .26, UP * .26, Z, 0, 360, .14, .12, 'copper', step=.4)
        else:
            trim.box(low, X, UP, Z, (.2, .36, .08), 'copper', (1, 1, 1, 1, 1, 1))
        log['charms'] += 1


def shaft():
    for x in range(371, 397):
        for z in range(-24, 3):
            r = np.hypot(x + .5 - CX, z + .5 - CZ)
            near = np.hypot(max(0, abs(x + .5 - CX) - .5), max(0, abs(z + .5 - CZ) - .5))
            if r < 6.3:
                for y in range(124, 143):
                    if near >= RS + .1:
                        G[x, y, z] = SMOOTH
                    else:
                        G.pop((x, y, z), None)
                        AIR.add((x, y, z))
            if r < 2.95:
                G.pop((x, 143, z), None)
                AIR.add((x, 143, z))
    drum(C(0), RS, 124, 141, -1)
    trim.arc(C(141.4), X * 3.5, Z * 3.5, UP, 0, 360, 1.0, .8, 'brass', step=1.4)             # the lip where the stone wall ends, and SR2's gold rim from there up to the floor: no way to see under that
    drum(C(0), 3.12, 141.7, FEET, -1, 'brass', n=32)
    drum(C(0), 3.24, 141.7, FEET - .1, -1, 'brass', n=32, turn=.5)                            # behind the joints of the first
    trim.arc(C(142.9), X * 3.1, Z * 3.1, UP, 0, 360, .2, .3, 'brass', step=1.4)
    trim.arc(C(124), X * 3.75, Z * 3.75, UP, 0, 360, .4, .5, 'steel', step=1.4)


def broken(a):
    """degrees round the hall where its wall has fallen and the cave shows"""
    return 8 < a % 360 < 62


def below():
    """the round hall: old walls, five pillars, three bronze gratings, a glass dome on eight ribs, the cave where the wall has fallen"""
    for x in range(370, 399):
        for z in range(-25, 4):
            v = np.array([x + .5 - CX, z + .5 - CZ])
            r, a = np.hypot(*v), np.degrees(np.arctan2(v[1], v[0]))
            near = np.hypot(max(0, abs(v[0]) - .5), max(0, abs(v[1]) - .5))
            if r > 12.4:
                continue
            for y in range(100, 124):
                rock = broken(a) and y < 119
                hole = RH if y < 118 else RH - .3 - (RH - RS) * (1 - np.sqrt(max(0, 1 - ((y + .5 - 118) / 6.2) ** 2)))
                bulge = 8.2 if rock else 0
                if y < LOW:
                    G[x, y, z] = SMOOTH if y > 101 else ROCK
                elif (r < max(5.5, bulge)) if rock else near < hole + .1:
                    AIR.add((x, y, z))
                elif r < hole + (2.6 if y < 118 else 3.4) and r < 12.4:
                    if not rock and y >= 118 and r < hole + 1.4:
                        AIR.add((x, y, z))                                                   # room for the glass
                        continue
                    G[x, y, z] = ROCK if rock or y >= 118 else SMOOTH
    drum(C(0), RH, LOW, 118, -1, skip=broken)
    s = lambda t, r0=0.0: (RS + (RH - RS - .5) * np.cos(t) + r0, 118 + 6 * np.sin(t))
    A = np.linspace(0, np.pi / 2, 6)
    for i in range(16):                                                                      # the glass of the dome
        d = ray((i + .5) * np.pi / 8)
        t = np.cross(UP, d)
        for a, b in zip(A, A[1:]):
            (r0, y0), (r1, y1) = s(a), s(b)
            p, q = d * r0 + UP * y0, d * r1 + UP * y1
            row, w = split(-t * (r0 + r1) / 2 * np.tan(np.pi / 16), t * (r0 + r1) / 2 * np.tan(np.pi / 16))
            for c in row:
                trim.pane(C(0) + (p + q) / 2 + c, t, trim.unit(q - p), np.cross(t, trim.unit(q - p)), w, np.linalg.norm(q - p))
    for i in range(8):
        d = ray((i + .5) * np.pi / 4)
        P = [C(0) + d * r + UP * y for r, y in (s(a, -.35) for a in np.linspace(0, np.pi / 2 - .12, 6))]
        o = [trim.unit(C(118) + d * RS * .5 - p) for p in P]
        trim.line(P, [np.cross(UP, d)] * 6, o, 1.1, .7, 'stone')
    trim.arc(C(117.4), X * 8.3, Z * 8.3, UP, 0, 360, 1.5, 1.3, 'stone', step=1.4)            # the stone ring under it, the bronze one under that
    trim.arc(C(116.3), X * 8.7, Z * 8.7, UP, 62, 368, .55, .7, 'copper', step=1.4)
    trim.arc(C(LOW + .15), X * 4.1, Z * 4.1, UP, 0, 360, .55, .32, 'copper', step=1.6)       # the rim the pillar comes down in
    trim.arc(C(LOW + .3), X * 3.35, Z * 3.35, UP, 0, 360, .85, .6, 'stone', step=1.1)
    for a in (86, 146, 201, 250, 300):
        p = np.floor(C(0) + ray(np.radians(a)) * 7.75) * (1, 0, 1) + (.5, 0, .5)                # in the middle of a cell, or its broad foot fits none
        for y0, y1, r in ((104, 104.7, 1.35), (104.7, 105.4, 1.15), (105.4, 107.1, .8), (107.1, 108.75, .8), (108.75, 110.4, .8), (110.4, 112.0, .8), (112.0, 113.6, .8), (113.6, 115.2, .8), (115.2, 115.8, 1.1), (115.8, 116.75, 1.35)):
            for k in range(4):
                d = ray(k * np.pi / 4)
                for u, v in ((y0, y1),):
                    trim.box(p + UP * (u + v) / 2, d, np.cross(UP, d), UP, (r * .924, r * .383, (v - u) / 2), 'stone', (1, 1, 1, 1, 1, 1))
    for a in (174, 225, 275):
        grating(np.radians(a))
    cave()


def grating(a):
    """laby_grateLava01, as SR2 has it (terrarium_gold_room.jpg; the user chose it on sheet 127): two posts whose frame goes up at a slant over the middle, under it the
    lower half of a big ring from shoulder to shoulder, a small arch that stands in it, and three bars from the floor up to the ring"""
    d = ray(a)
    t, m, u = np.cross(UP, d), C(0) + ray(a) * (RH - .42), 1.4 / 27          # u: a pixel of the sheet
    at = lambda x, y: m + t * x * u + UP * y
    top = 112.4
    sh, ring = top - 9 * u, top - 14 * u
    r = 22 * u
    frame = [(-27, LOW), (-27, sh), (-19, sh), (-10, top), (10, top), (19, sh), (27, sh), (27, LOW)]
    for (x0, y0), (x1, y1) in zip(frame, frame[1:]):
        p, q = at(x0, y0), at(x1, y1)
        e = (q - p) / np.linalg.norm(q - p) * .12                              # into the next one, so the corners are full
        trim.bar(p - e * (y0 != LOW), q + e * (y1 != LOW), -d, .34, .5, 'copper', step=1.6)
    trim.arc(m + UP * ring, t * r, -UP * r, -d, -8, 188, .21, .38, 'copper', step=.42)
    trim.arc(m + UP * (ring - 15 * u), t * 9.5 * u, UP * 9.5 * u, -d, -22, 202, .2, .34, 'copper', step=.3)
    trim.bar(at(0, ring - 6 * u), at(0, top - .1), -d, .2, .36, 'copper', step=1.5)
    for x in (-13, 0, 13):
        trim.bar(at(x, LOW), at(x, ring - u * np.sqrt(22 ** 2 - x * x)), -d, .22, .3, 'copper', step=1.55)
    for y0, y1 in ((104.01, 105.95), (105.95, 107.95), (107.95, 109.9), (109.9, 111.85)):
        trim.box(m + d * .2 + UP * (y0 + y1) / 2, t, UP, -d, (.95, (y1 - y0) / 2, .04), 'steel', (0, 0, 0, 0, 0, 1))


def cave():
    """a way out through the rock, towards the lava; a broken round door frame stands in it"""
    d = ray(CAVE)
    t = np.cross(UP, d)
    for x in range(388, 399):
        for z in range(-12, 4):
            for y in range(LOW - 2, 112):
                v = np.array([x + .5 - CX, 0, z + .5 - CZ])
                f, s = v @ d, v @ t
                if 5 < f < 12.6:
                    if y >= LOW and np.hypot(s, max(0, y + .5 - LOW - 2.0)) < 2.4:
                        G.pop((x, y, z), None)
                        AIR.add((x, y, z))
                    elif f > 8.5 and np.hypot(s, max(0, y + .5 - LOW - 2.0)) < 4.6 and (x, y, z) not in AIR:
                        G[x, y, z] = ROCK
    m = C(106.0) + d * 7.9
    for q in [q for q in G if q[1] >= LOW and abs((np.array(q) + .5 - m) @ d) < 1.1 and np.linalg.norm(np.array(q) + .5 - m) < 3.9]:
        del G[q]
        AIR.add(q)
    trim.arc(m, t * 2.85, UP * 2.85, -d, -38, 218, 1.1, 1.3, 'stone', step=1.4)
    for p, size, yaw, slope, lean in (((390.0, 104.6, -2.6), (2.2, 1.3, 1.6), 70, 6, 12), ((392.4, 104.5, -8.9), (1.7, 1.1, 1.3), 25, -8, 5), ((388.6, 104.4, -17.0), (1.9, 1.0, 1.5), 40, 4, 8),
                                      ((377.2, 104.4, -5.6), (1.6, .9, 1.7), -20, 5, 6), ((376.6, 104.4, -13.4), (1.3, 1.0, 2.3), 8, 3, 9), ((381.6, 104.4, -4.4), (1.8, .8, 1.3), 15, -4, 3)):
        sec.block(p, size, yaw, slope, lean)


def plants():
    for x, y, z in sorted(p for p, v in G.items() if v == SAND):
        p = (x, y + 1, z)
        if p not in G and p not in kit.KEEP and random.random() < .7 and all(np.hypot(x - q[0], z - q[2]) > .5 + w / 2 for q, _, _, w in STATUES):
            G[p] = GRASS
    leaf = LEAF + '[distance=7,persistent=true,waterlogged=false]'
    for x, z, n in ((371, -7, 3), (372, -4, 2), (395, -6, 3), (394, -4, 2), (391, -1, 2), (375, -1, 2)):                          # golden bushes, and creepers that hang from the frame under the roof
        for i, j, k in ((0, 0, 0), (1, 0, 0), (0, 0, -1), (0, 1, 0), (1, 1, -1))[:n + 2]:
            kit.leaf((x + i, FEET + j, z + k), leaf)
    for x, z, n in ((372, -19, 3), (373, -20, 4), (374, -21, 2), (393, -20, 3), (394, -19, 2), (370, -10, 2), (396, -14, 3), (396, -13, 4), (396, -12, 2), (378, 0, 2), (389, 0, 3), (390, -1, 2), (376, -1, 3)):
        for y in range(n):
            if (x, 152 - y, z) in AIR:
                kit.leaf((x, 152 - y, z), leaf)
    for x, z, y in ((376, -7, 115), (375, -13, 115), (380, -19, 115), (388, -17, 114), (381, -13, 138), (386, -9, 134), (381, -9, 131), (386, -14, 128)):
        kit.drape('ivy', x, y, z, 5, 2)
    for q in ((389, LOW, -4), (391, LOW, -10), (379, LOW, -5), (377, LOW, -12), (386, LOW, -19), (381, LOW, -18)):
        kit.boulder('pebbles', q, 2)


PATH = {(x, y, z) for x in range(380, 388) for z in range(-15, -7) for y in range(LOW - 1, 151) if np.hypot(x + .5 - CX, z + .5 - CZ) < 2.95}     # all the cells the pillar passes: nothing else may be drawn from them


def pillar():
    """the round pillar's head, up in the room: the mechanism takes it down DROP blocks"""
    G.clear()
    kit.KEEP.clear()
    AIR.clear()
    AIR.update((x, y, z) for x in range(379, 389) for y in range(142, 151) for z in range(-16, -6))
    for x in range(380, 388):
        for z in range(-15, -7):
            r = np.hypot(abs(x + .5 - CX) + .5, abs(z + .5 - CZ) + .5)
            for y in range(143, 148):
                if r < (2.45 if y < 146 else 1.9):
                    G[x, y, z] = SMOOTH
    for r, y0, y1 in ((2.68, 143, 145.6), (2.08, 146.2, 147.7), (2.0, 147.7, 148.2)):
        side = 2 * r * np.tan(np.pi / 16)
        for i in range(16):
            d = ray((i + .5) * np.pi / 8)
            rows, h = split(UP * y0, UP * y1, 1.94)
            for a in rows:
                trim.box(C(0) + a + d * (r - .1), np.cross(UP, d), UP, d, (side / 2, h / 2, .1), 'stone', (0, 0, 0, 0, 0, 1))
    trim.arc(C(145.95), X * 2.5, Z * 2.5, UP, 0, 360, .65, .72, 'copper', step=1.1)
    trim.arc(C(147.65), X * 2.12, Z * 2.12, UP, 0, 360, .26, .24, 'copper', step=1.0)
    trim.arc(C(148.3), X * 1.85, Z * 1.85, UP, 0, 360, .6, .42, 'copper', step=1.0)
    trim.arc(C(148.2), X * 1.1, Z * 1.1, UP, 0, 360, .9, .4, 'stone', step=.9)
    G.update(trim.place(G, only=lambda c: c in PATH))
    assert all(p in PATH for p in G), sorted(p for p in G if p not in PATH)[:5]
    kit.write(PILLAR, {'sr2_cell': 'zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_GoldRoom', 'build_note': 'scripts/sr2/terr_gold_70.py',
                       'note': f'黃金房中央圓柱的頭。關著時放在 origin；按下按鈕後整個往下移 {DROP} 格，停在底下圓廳的圓框裡。', 'mechs': []})


def build():
    random.seed(21)
    kit.measured(NAME)
    gate.CLEAR.clear()
    built = hall.built('terr_secrets')
    room()
    below()
    shaft()
    middle()
    frames()
    south()
    hangings()
    CLEAR.update((x, y, z) for x in range(381, 386) for z in range(-24, -19) for y in range(FEET, FEET + 4))
    CLEAR.update((x, y, z) for x in range(371, 397) for z in range(-20, -4) for y in range(FEET, FEET + 3) if inside(x + .5, z + .5, 1.6))
    CLEAR.update((x, y, z) for x in range(379, 390) for z in range(-17, -5) for y in range(LOW, 144) if np.hypot(x + .5 - CX, z + .5 - CZ) < 2.9)
    CLEAR.update((x, LOW + y, z) for x in range(385, 397) for z in range(-12, 2) for y in range(3) if abs((np.array([x + .5 - CX, 0, z + .5 - CZ])) @ np.cross(UP, ray(CAVE))) < 1.2)
    kit.KEEP.update(CLEAR)
    wall.tidy_seams()
    for p in [p for p in G if p in built]:
        del G[p]
    held = trim.place(G, solid=built | PATH | BUTTON, quarter=True)
    G.update(held)
    log['cells of trims and panes'] = len(held)
    for x, y, z in sorted(AIR):
        if (x, y, z) not in PATH and (y in (147, 152) and x % 5 == 0 and z % 5 == 0 or y in (107, 113, 120) and x % 5 == 1 and z % 5 == 0 or y in (127, 133, 139) and (x, z) in ((380, -11), (387, -11))) and (x, y, z) not in G:
            G[x, y, z] = LIGHT
    plants()
    for _ in range(3):
        while kit.bumps():
            for p in kit.bumps():
                del G[p]
    for p in [p for p in G if p in built]:
        del G[p]


def walk(start):
    keep = dict(G)
    for p, v in keep.items():
        if 'copper_trim[' in v and not trim.mask(json.loads(trim.book()[int(re.search(r'part=(\d+)', v)[1])])):
            del G[p]
    G.update({(x, 143, z): SMOOTH for x in range(380, 388) for z in (-25, -26)})
    if start[1] > 120:
        G.update({(x, y, z): SMOOTH for x in range(381, 387) for z in range(-14, -8) for y in (143, 144, 145, 146)})     # the pillar is up
    out = kit.reach(start, lambda x, z: -27 < z < 4 and 368 < x < 399)
    G.clear()
    G.update(keep)
    return out


def lists():
    return {
        'sr2_cell': 'zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_GoldRoom、cellTerrarium_DropToTheDepths',
        'build_note': 'scripts/sr2/terr_gold_70.py。形狀照 SR2 模型檔，顏色照使用者的錄影（play4/seg_009，156–184 秒）。瞭望室（y 157 以上）另做一棟。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'北': 'Shadow 門接第 10 棟秘密走廊：x 381..385、y 144..149、z −25，腳高 144。',
                   '東南（井底）': '岩洞接熔岩隧道：往東南 31 度，洞口中心約 (394, 104, −5)，寬約 4、高約 4。'},
        'mechs': [
            {'kind': 'shadow_door（Shadow 門）', 'sr2_node': 'objLabyrinthPlortDoor', 'at': (381, FEET, -25), 'block': 'mcslime:shadow_sundial_door[axis=x,style=vault]', 'cells': 'x 381..385、y 144..149，part 1..30 從左上往右下',
             'note': '兩邊剩下的門洞 x 380、386、387 是石頭，銅框鑲在石頭前面。門上的轉盤收 6 顆 Shadow plort。'},
            {'kind': 'floor_button（按鈕）', 'sr2_node': 'Constructs/labySwitchSimple', 'at': (384, FEET, -18), 'block': 'mcslime:labyrinth_floor_button', 'note': '按下後中央圓柱沉下去。', 'flag': 'switch:terr_gold_pillar'},
            {'kind': 'sinking_pillar（會沉的圓柱）', 'sr2_node': 'labyBlock_Cylinder01', 'at': (384, FEET, -11), 'structure': PILLAR, 'drop': DROP, 'note': f'origin 看 {PILLAR}_mechs.json；按鈕按下後整個往下移 {DROP} 格。',
             'placed_by': '圓柱放在 origin 就好；按鈕按下後 RisingRoute.TERRARIUM_GOLD_PILLAR 讓它往下移。', 'flag': 'switch:terr_gold_pillar'},
            {'kind': 'labyrinth_geyser（圓柱頂的噴泉）', 'sr2_node': 'mesh_labyGeyser01', 'at': (383, 149, -12), 'block': 'mcslime:labyrinth_geyser[on_corner=true]', 'lift': 42,
             'note': '跟著圓柱下去（停在 y 109），把玩家送回黃金房。沒有它，掉下去只能從熔岩走回來。',
             'placed_by': 'RisingRoute.TERRARIUM_GOLD_PILLAR 會自己放在圓柱頂上，沉到底過 3 秒才開始噴；放地圖的時候不用另外放。'}]}


def check():
    print('in the way:', [(p, G[p][:40]) for p in sorted(CLEAR) if p in G and not any(w in G[p] for w in (*kit.THROUGH, 'light[', 'copper_trim', 'slab'))][:12])
    loose = [(n, p, G[p][8:44]) for n, p in kit.pieces() if not re.search('light|ivy|water|copper_trim|leaves', G[p])]
    print('loose pieces', len(loose), loose[:14])
    print('single blocks that stick out', len(kit.bumps()), kit.bumps()[:12])
    try:
        kit.stands()
    except AssertionError as e:
        print('stands:', str(e)[:300])
    statues_stand()
    seen, lost = walk((383, FEET, -25))
    print('room: one can walk to', len(seen), 'not back from', len(lost), sorted(lost)[:5], 'the south', any(p[2] > -3 for p in seen), 'falls', min(p[1] for p in seen))
    seen, lost = walk((384, LOW, -11))
    print('hall below:', len(seen), 'not back from', len(lost), sorted(lost)[:5], 'the cave', max((p[0] for p in seen), default=0))


def main():
    build()
    print(dict(log))
    check()
    kit.write(NAME, lists())
    pillar()
    trim.write()


if __name__ == '__main__':
    main()
