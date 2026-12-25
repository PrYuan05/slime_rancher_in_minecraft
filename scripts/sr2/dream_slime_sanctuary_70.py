"""Dreamland 19, the sanctuary of the slimes (SR2 zoneLabyrinthDreamland_C/cellGardenWing_SanctuaryOfSlime) at 70%: a white cave with a lilac floor and
stone pillars, and behind it a round hall under a stepped ceiling with eight niches round it, purple leaves everywhere.

One comes from the temple (building 18) in the south-east, through the arch the discordant wall shuts, crosses the cave and goes up north into the hall.

The temple was turned to face east, so the cave moves 15 blocks west and 9 south to its new back door. The hall stays where SR2 has it, but turns by 45 degrees
about its own middle: its gate now looks due south, to the cave, and its niches lie every 30 degrees, the same on all sides.

Feet: 189 all through.
Run from the root of the repo, after dream_windfarm_temple_70.py: python -I scripts/sr2/dream_slime_sanctuary_70.py
"""
import json
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, COPPER, ROCK, LILAC, PURPLE, VIOLET, COBALT, GLASS, FULL, add, box, span, disc, far, bearing, parts

NAME = 'dream_slime_sanctuary'
CORNER = L + 'sky_round_corner'
FEET = 189
HALL, R = (-497.5, -470.5), 15.7                                 # the hall's middle and its inside
NICHES = (0, 330, 300, 270, 240, 210, 180, 150)                  # by bearing: 0 east, 90 south, where the gate is
COLUMNS = (15, 345, 315, 285, 255, 225, 195, 165, 135, 105, 75)
GATE = -498                                                      # the gate's middle, by x
CAVE, WIDE = (-480.5, -435.5), 16.4
MOVE = (-15, 9)                                                  # from SR2's cave to this one
WAYS = (((-463, -420.5), (-468, -421), (-472, -427), (-477, -433)), ((-486, -441), (-492, -446.5), (-497, -451), (-497.5, -456)))    # in from the temple, on to the hall
CEILING = 197                                                    # the cave's
TURN = np.radians(45.5)


OPEN = set()                                                     # the cells of the niches and of the gate


def polar(deg, r, mid=HALL):
    return mid[0] + r * np.cos(np.radians(deg)), mid[1] + r * np.sin(np.radians(deg))


def at(deg, r):
    x, z = polar(deg, r)
    return int(np.floor(x)), int(np.floor(z))


def moved():
    """SR2's objects as the turned hall and the moved cave have them"""
    for p in kit.PARTS:
        mid = [(a + b) / 2 for a, b in zip(p['lo'], p['hi'])]
        dx, dz = mid[0] - HALL[0], mid[2] - HALL[1]
        if np.hypot(dx, dz) < 17:
            new = HALL[0] + dx * np.cos(TURN) - dz * np.sin(TURN), HALL[1] + dx * np.sin(TURN) + dz * np.cos(TURN)
            a, b, c = p['look']
            p['look'] = [a * np.cos(TURN) - c * np.sin(TURN), b, a * np.sin(TURN) + c * np.cos(TURN)]
            p['hall'] = True
        else:
            new = mid[0] + MOVE[0], mid[2] + MOVE[1]
        for k, v in ((0, new[0]), (2, new[1])):
            half = (p['hi'][k] - p['lo'][k]) / 2
            p['lo'][k], p['hi'][k] = v - half, v + half


def off_way(x, z, only=None):
    """how far a cell is from the middle of the ways in and on"""
    best, q = 99, np.array((x + .5, z + .5))
    for way in WAYS if only is None else (WAYS[only],):
        for a, b in zip(way, way[1:]):
            a, b = np.array(a), np.array(b)
            t = np.clip((q - a) @ (b - a) / ((b - a) @ (b - a)), 0, 1)
            best = min(best, np.linalg.norm(q - a - t * (b - a)))
    return best


# --- the cave ---

def cave():
    """a lump of rock, and in it the room SR2's own curved walls leave free"""
    area = [(x, z) for x in span(-512, -465) for z in span(-460, -414)]
    way = {c: off_way(*c) for c in area}
    lump = {c for c in area if min(far(*c, CAVE) - WIDE, way[c] - 4) < 2.6}
    for x, z in lump:
        d = max(0, min(far(x, z, CAVE) - WIDE, way[x, z] - 4))
        for y in span(166, 200):
            if min(far(x, z, CAVE) - WIDE, way[x, z] - 4) < 2.6 - max(0, 186 - y) * .75 - max(0, y - 198) * 1.2:
                G[x, y, z] = ROCK
    walls = set()
    for x, z, y0, y1, _, i in np.load(f'{kit.HERE}/{NAME}_rocks.npz')['spans'].astype(int).tolist():
        p = kit.PARTS[i]
        if p['mesh'] == 'caveWallCurved02' and p['hi'][1] < 200:
            walls.update((x + MOVE[0], y, z + MOVE[1]) for y in span(y0, y1 - 1))
    room = set()
    for x, z in area:
        if far(x, z, CAVE) < WIDE or way[x, z] < 4:
            high = CEILING - 1 - (way[x, z] > 2.4 and far(x, z, CAVE) >= WIDE) - (np.sin(x * .7) * np.cos(z * .6) > .55)
            for y in span(FEET, high):
                if (x, y, z) not in walls or way[x, z] < 3.6:
                    room.add((x, y, z))
            G[x, FEET - 1, z] = LILAC
    AROUND = [d for d in box((-1, 1), (-1, 1), (-1, 1))]
    for _ in range(3):                                           # worn round: a cell is what most of the cells round it are
        both = {p for p in {add(p, d) for p in room for d in kit.SIX} | room if FEET <= p[1] < CEILING and far(p[0], p[2], CAVE) < WIDE}
        full = {p for p in both if sum(add(p, d) in room or d[1] < 0 and p[1] == FEET and (p[0] + d[0], FEET, p[2] + d[2]) in room for d in AROUND) > 13 or way[p[0], p[2]] < 3.6}
        dug = {p for p in full - room if G.get(p) == ROCK}
        room = {p for p in room if p in full or p not in both} | dug
    near = lambda p: sum(add(p, d) in room for d in kit.SIX)     # no single stones left standing, no single holes
    for _ in range(4):
        fill = {p for p in room if near(p) < 3 and way[p[0], p[2]] >= 3}
        dig = {p for p in G if FEET <= p[1] < CEILING and p not in room and G[p] == ROCK and far(p[0], p[2], CAVE) < WIDE and near(p) > 3}
        room = room - fill | dig
        if not fill and not dig:
            break
    for p in room:
        G.pop(p, None)
        if p[1] == CEILING - 1 or add(p, (0, 1, 0)) not in room:
            top = add(p, (0, 1, 0))
            if G.get(top) == ROCK:
                G[top] = LILAC                                   # SR2's cave has a dark violet ceiling
    return room


def pillars(room):
    """cavePillar01 and the CaveStal: pillars thin in the middle, cones from the ceiling and the floor, all with blunt ends"""
    for p in parts('cavePillar01'):
        x0, z0 = int(p['mid'][0] // 1) + .5, int(p['mid'][2] // 1) + .5
        for y in span(FEET, CEILING):
            r = 1.6 + 1.2 * (abs(y - 192.6) / 4.2) ** 1.5
            for x, z in disc((x0, z0), r):
                if off_way(x, z) > 2.6 and (x, y, z) not in KEEP:
                    G[x, y, z] = ROCK
        log['pillars of rock'] += 1
    for p in parts('[Cc]aveStal0[123]', lambda p: p['wide'] > 1.7 and 'hall' not in p):
        x0, z0, h = p['mid'][0], p['mid'][2], p['size'][1]
        hangs = p['lo'][1] > 191.5
        r0 = min(2.4, p['wide'] / 2)
        for k in span(0, int(min(5, h)) - 1):
            r = r0 * (1 - k / max(2, h))
            y = CEILING - 1 - k if hangs else FEET + k
            if r < 1.05:
                break
            for x, z in disc((x0, z0), r):
                if (x, y, z) in room and off_way(x, z) > 2.8 and (y > 192 or not hangs) and (x, y + (1 if hangs else -1), z) in G:
                    G[x, y, z] = ROCK
        log['cones of rock'] += 1
    for _ in range(5):                                           # no single holes and no slots of one block between them
        holes = [p for p in room if p not in G and off_way(p[0], p[2]) > 2.8 and (sum(add(p, d) in G for d in kit.SIX) > 3 or sum((p[0] + a, p[1], p[2] + b) in G for a, b in kit.FLAT) > 2)]
        G.update(dict.fromkeys(holes, ROCK))
        log['holes between the rocks'] += len(holes)


def lamps():
    """labyLampHanging01, from the ceiling that is over them"""
    for p in parts('labyLampHanging01.*'):
        for x, z in sorted(disc((p['mid'][0], p['mid'][2]), 2.6), key=lambda c: far(*c, (p['mid'][0], p['mid'][2]))):
            top = next((y for y in span(FEET + 1, 208) if (x, y, z) in G), None)
            if top is None or top < FEET + 6 or G[x, top, z] not in FULL:
                continue
            low = max(top - 6, int(round(p['lo'][1])))
            if low + 3 <= top and not any((x + a, y, z + b) in G for a, b in kit.FLAT for y in span(low, top - 1)):
                kit.strand(x, low + 2, z, 'lamp_chain', [f'{L}hanging_lamp[part={h},rotation=0]' for h in (1, 0)])
                KEEP.update(box((x, x), (low, top), (z, z)))
                break
        else:
            print('no room for a lamp at', [round(float(v), 1) for v in p['mid']])


# --- the hall ---

def niche(x, y, z, b, wide=2.6):
    """in the niche at bearing b: a half round room, 5 high; the shoulders of its arch are round blocks"""
    return FEET <= y < FEET + 5 and far(x, z, polar(b, R + .9)) < wide


def hall():
    for x, z in disc(HALL, 21.5):
        r = far(x, z, HALL)
        b = min(NICHES, key=lambda n: far(x, z, polar(n, R + .9)))
        shell = far(x, z, polar(b, R + .9)) < 4.2
        for y in span(162, 209):
            if y < FEET:
                solid, state = r < 20.6 - max(0, 186 - y) * .8 + .8 * np.sin(np.radians(bearing(x, z, HALL)) * 5 + y * .3), ROCK if y < FEET - 1 or r > 18.4 else SMOOTH
            elif y <= 197:
                solid, state = r < 18.4 or shell and np.hypot(far(x, z, polar(b, R + .9)), max(0, y - 192)) < 4.3, COURSING
            elif y <= 203:
                solid, state = r < 19.2, COPPER if y == 203 else COURSING
            elif y <= 206:
                solid, state = r < 14.4, COPPER if y == 206 else COURSING
            else:
                solid, state = r < 9.6, COPPER if y == 209 else COURSING
            if solid:
                G[x, y, z] = SMOOTH if FEET <= y and r < R + 1.6 else state
    for x, z in disc(HALL, R):
        r = far(x, z, HALL)
        for y in span(FEET, 206 if r < 6.4 else 204 if r < 10.6 else 201):
            G.pop((x, y, z), None)
    open_ = OPEN
    for x, z in disc(HALL, R + 5):
        for b in NICHES:
            for y in span(FEET, FEET + 6):
                if niche(x, y, z, b):
                    G.pop((x, y, z), None)
                    open_.add((x, y, z))
    for p in sorted(open_):                                      # no single holes at the back of a niche
        if sum(add(p, d) in G for d in kit.SIX) > 3 and p[1] > FEET:
            G[p] = SMOOTH
            log['single holes in niches'] += 1
    for x, y, z in box((GATE - 3, GATE + 3), (FEET, FEET + 6), (-457, -449)):
        if y < FEET + 6:
            G.pop((x, y, z), None)
            KEEP.add((x, y, z))
            OPEN.add((x, y, z))


def trims():
    """copper: arches round the niches and the gate, the band under the ceiling, frames of the small windows; the round floors"""
    face = [(x, z) for x, z in disc(HALL, R + 1.2) if (x, FEET + 7, z) in G and any((x + a, FEET + 7, z + c) not in G for a, c in kit.FLAT)]
    for x, z in face:
        b = bearing(x, z, HALL)
        G[x, 201, z] = COPPER
        for y in span(FEET, FEET + 7):
            if G.get((x, y, z)) == SMOOTH and any(add((x, y, z), d) in OPEN for d in kit.SIX):
                G[x, y, z] = COPPER
        n = min(NICHES, key=lambda n: abs((b - n + 180) % 360 - 180))
        x0, z0 = min(face, key=lambda c: abs((bearing(*c, HALL) - n + 180) % 360 - 180) + .01 * far(*c, HALL))
        if (x, z) == (x0, z0):
            for y in (198, 199):
                G[x, y, z] = GLASS
            G[x, 197, z] = COPPER
    for x, z in disc(HALL, R):
        r, b = far(x, z, HALL), bearing(x, z, HALL)
        gap = 28 < b < 66 or 112 < b < 146
        G[x, FEET - 1, z] = SMOOTH if 6.3 < r <= 9.7 and not (gap and r > 7.2) or 3.4 < r <= 4.7 and not 70 < b < 100 else LILAC
    for x, y, z in sorted(OPEN):                                 # round shoulders in the top corners of the niches and of the gate
        if far(x, z, HALL) > R + 2.4 or (x, y + 1, z) not in G:
            continue
        for k, (dx, dz) in enumerate(((1, 0), (0, -1), (-1, 0), (0, 1))):
            if (x - dx, y, z - dz) in G and all((x + n * dx, y, z + n * dz) in OPEN for n in (1, 2, 3)) and abs(x + .5 - HALL[0]) * abs(dz) + abs(z + .5 - HALL[1]) * abs(dx) > 10:
                G[x, y, z] = f'{L}sky_arch_corner[turn={2 * k}]'
                log['round shoulders'] += 1
                break
    for b in NICHES:
        x0, z0 = at(b, R + .7)
        for x, z in disc(polar(b, R + .9), 2.7):
            G[x, FEET - 1, z] = SMOOTH
        for x, _, z in box((x0 - 1, x0 + 1), (0, 0), (z0 - 1, z0 + 1)):      # labyFlatSlimeDeco, in every second niche: a copper disc with a slime's face
            if b % 60 == 0:
                G[x, FEET - 1, z] = COPPER


def columns():
    """labyrinthPillar01 on its three round bases: slim, with a lamp towards the middle"""
    for b in COLUMNS:
        x, z = at(b, 13.6)
        c = (x + .5, z + .5)
        for y in span(FEET, 201):
            if y < FEET + 2 or y > 199:
                kit.rounded([q for q in disc(c, 1.5) if (q[0], y, q[1]) not in G or G[q[0], y, q[1]].startswith(CORNER)], y, COPPER if y == FEET + 1 else SMOOTH, (COPPER if y == FEET + 1 else L + 'sky') + '_round_corner')
            else:
                G[x, y, z] = SMOOTH
        dx, dz = HALL[0] - c[0], HALL[1] - c[1]
        d = (int(np.sign(dx)), 0) if abs(dx) > abs(dz) else (0, int(np.sign(dz)))
        lamp = (x + d[0], FEET + 3, z + d[1])
        if lamp not in G:
            G[lamp] = f'{L}capsule_lamp[facing={kit.SIDE[d]}]'
            KEEP.add(lamp)
        log['slim columns'] += 1


def middle():
    """ruinPlanter01 in the middle, broken stones and a tree on either side of the way in"""
    for x, z in disc(HALL, 2.6):
        for y in (FEET, FEET + 1):
            G[x, y, z] = LILAC if y == FEET + 1 and far(x, z, HALL) < 1.6 else SMOOTH
    kit.rounded(disc(HALL, 2.6), FEET, SMOOTH, CORNER)
    for x, z in disc(HALL, 2.6):
        G[x, FEET + 1, z] = G[x, FEET, z] if far(x, z, HALL) >= 1.6 else LILAC


def ruins():
    """ruinWall02 and 04: broken walls of dressed stone on both sides of the way to the hall; decoRuinBlockPath: flat stones in the cave's floor"""
    for p in parts('ruinWall0[24]$'):
        x0, z0 = p['mid'][0], p['mid'][2]
        for x, y, z in box((int(p['lo'][0]) - 2, int(p['hi'][0]) + 1), (int(p['lo'][1]) - 1, int(p['hi'][1])), (int(p['lo'][2]) - 2, int(p['hi'][2]) + 1)):
            if G.get((x, y, z)) == ROCK and y >= FEET and off_way(x, z, 1) < 7 and any(add((x, y, z), d) not in G for d in kit.SIX):
                G[x, y, z] = SMOOTH
                log['cells of broken walls'] += 1
    for p in parts('decoRuinBlockPath0.*', lambda p: 'hall' not in p):
        for x, _, z in box((round(p['lo'][0]), round(p['hi'][0]) - 1), (0, 0), (round(p['lo'][2]), round(p['hi'][2]) - 1)):
            if G.get((x, FEET - 1, z)) == LILAC and (x, FEET, z) not in G:
                G[x, FEET - 1, z] = SMOOTH
                log['flat stones'] += 1


def heaps():
    for p in parts(r'ruinBlockPile0[34].*|labyBlock_debris02', lambda p: p['wide'] > 1.8):
        x, z = int(np.floor(p['mid'][0])), int(np.floor(p['mid'][2]))
        if (x, FEET, z) in G or (x, FEET - 1, z) not in G or off_way(x, z) < 3 or any((x + a, FEET, z + b) in KEEP or 'lamp' in G.get((x + a, FEET + 1, z + b), '') for a in (-2, 0, 2) for b in (-2, 0, 2)) or 78 < bearing(x, z, HALL) < 102 and far(x, z, HALL) < 20:
            continue
        p['feet'] = FEET
        kit.heap(p)


def white_rock():
    """on either side of the gate SR2's hall has fallen in: white rock in the wall, cones on the floor and under the ceiling"""
    for x, z in disc(HALL, R + 1.6):
        r, b = far(x, z, HALL), bearing(x, z, HALL)
        for y in span(FEET, 200):
            edge = 3.5 * np.sin(y * .42 + (b > 90) * 2)
            if not (23 + edge < b < 66 - edge or 111 + edge < b < 129 - edge):
                continue
            thick = .7 + 1.0 * np.sin(b * .13 + y * .1) + .4 * np.sin(y * .4) + max(0, FEET + 2 - y) * .5
            if G.get((x, y, z)) in (SMOOTH, COURSING) and r > R - .5 or r > R - thick and (x, y, z) not in G and (x, y, z) not in KEEP:
                G[x, y, z] = ROCK
    for p in parts('[Cc]aveStal0[123]', lambda p: p['wide'] > 1.7 and 'hall' in p and 20 < bearing(p['mid'][0], p['mid'][2], HALL) < 170):
        x0, z0 = p['mid'][0], p['mid'][2]
        hangs, r0, long = p['lo'][1] > 194, min(2.7, p['wide'] / 2 + .3), int(min(5, p['size'][1] + 1))
        pull = min(1, 13.6 / far(x0, z0, HALL))
        c = HALL[0] + (x0 - HALL[0]) * pull, HALL[1] + (z0 - HALL[1]) * pull
        if not hangs and (off_way(c[0], c[1]) < 5 or abs(c[0] - GATE) < 5):
            continue
        for x, z in disc(c, r0):
            t = far(x, z, c) / r0
            n = round(long * (1 - t ** 1.3))
            if hangs:
                top = next((y for y in span(FEET + 6, 208) if (x, y, z) in G), None)
                cells = [(x, top - 1 - k, z) for k in range(n)] if top and top > 199 else []
            else:
                cells = [(x, FEET + k, z) for k in range(n)]
            for q in cells:
                if q in G or q in KEEP or any('lamp' in G.get(add(q, d), '') for d in kit.SIX):
                    break
                G[q] = ROCK
        log['cones of rock'] += 1


# --- leaves ---

def put(p, state):
    if p not in G and p not in KEEP:
        G[p] = state


def garland(a, b, sag, thick=0):
    """a rope of leaves from a to b"""
    n = int(3 * np.linalg.norm(np.subtract(b, a))) + 1
    last = None
    for i in range(n + 1):
        t = i / n
        q = tuple(int(np.floor(v)) for v in (a[0] + t * (b[0] - a[0]), a[1] + t * (b[1] - a[1]) - sag * 4 * t * (1 - t), a[2] + t * (b[2] - a[2])))
        if last and sum(abs(u - v) for u, v in zip(q, last)) > 1:                       # no steps over a corner
            put((q[0], last[1], last[2]), VIOLET)
            put((q[0], q[1], last[2]), VIOLET)
        put(q, PURPLE if (q[0] * 3 + q[2] * 5) % 4 else VIOLET)
        last = q
    log['garlands'] += 1


def leaves():
    for x, z in disc(HALL, 10.6):                                # the great wreath under the ceiling, a small one in the middle
        r, b = far(x, z, HALL), np.radians(bearing(x, z, HALL))
        wave = .5 * np.sin(5 * b) + .3 * np.sin(9 * b + 1)
        if r > 6.4 + max(0, wave) * .6:
            put((x, 204, z), PURPLE)
            if 7.4 + wave < r < 9.9 + wave * .5:
                put((x, 203, z), VIOLET if (x + 2 * z) % 3 else PURPLE)
        if 1.1 < r < 3:
            put((x, 206, z), PURPLE)
            if 1.4 < r < 2.4:
                put((x, 205, z), VIOLET)
    for i, b in enumerate(COLUMNS):
        x, z = at(b, 12.4)
        if i % 2 == 0:                                           # ropes from every second column up to the wreath
            c = polar(b, 9.6)
            garland((x + .5, 200.5, z + .5), (c[0], 203.5, c[1]), .6)
    for a, b in zip(COLUMNS, COLUMNS[1:]):                       # and along the wall over the niches, from column to column
        if (a, b) in ((285, 255), (195, 165)):
            continue
        for t in np.linspace(0, 1, 40):
            d = a + ((b - a + 180) % 360 - 180) * t
            x, z = at(d, R - .5)
            put((x, int(np.floor(197.6 - 1.4 * np.sin(np.pi * t))), z), PURPLE if t * 40 % 4 > 1 else VIOLET)
        log['garlands'] += 1
    for b in (315, 225, 135, 15):                                # leaves wind up some of the columns
        x, z = at(b, 13.6)
        for y in span(FEET + 3, 199):
            k = int(y * 1.7 + b)
            for d in (kit.FLAT[k % 4], kit.FLAT[(k + 1) % 4]):
                put((x + d[0], y, z + d[1]), PURPLE if y % 3 else VIOLET)
    todo = [p for p, v in G.items() if v in (PURPLE, VIOLET) and p[1] > 194 and add(p, (0, -1, 0)) not in G]
    for x, y, z in random.sample(sorted(todo), len(todo) // 6):
        kit.wisteria(x, y - 1, z, random.choice((1, 2, 2, 3)))


def grow():
    trunks = parts('labyTree01[bc]_LOD00')
    done = []
    for p in parts('labyTree01[bc]_leaves_LOD00', lambda p: p['lo'][1] < 194 and far(p['mid'][0], p['mid'][2], HALL) < 12):
        if any(np.hypot(p['mid'][0] - a, p['mid'][2] - c) < 4 for a, c in done):
            continue
        done.append((p['mid'][0], p['mid'][2]))
        kit.grow(p, trunks)
    kit.staffs()
    where = lambda p: (int(np.floor(p['mid'][0])), FEET, int(np.floor(p['mid'][2])))
    for p in parts('fieldsBush0[12].*'):
        kit.bush(where(p), min(2.4, p['wide']), COBALT)
    for p in parts('mesh_labyPottery0[1-4]'):
        kit.pot('tall' if p['size'][1] > 1.1 else 'round' if p['size'][1] > .75 else 'low', where(p), random.choice(('dream', 'dream', 'pink')))
    for p in parts('decoFieldsRock0[1-9]', lambda p: p['wide'] > 1.6 and p['lo'][1] < 191):
        kit.boulder('boulder_tall' if p['size'][1] > 2.4 else 'boulder', where(p))
    for p in parts('rockFieldsGrp0[1-4].*', lambda p: p['lo'][1] < 191):
        kit.boulder('pebbles', where(p))


# --- all of it, checks, files ---

def build():
    random.seed(19)
    kit.EVERY[0] = True
    kit.measured(NAME)
    kit.beside('dream_windfarm', lambda x, y, z: x < -440 and z < -395)
    kit.beside('dream_windfarm_temple', lambda x, y, z: x < -440)
    for p in kit.NEAR:
        del G[p]
    room = cave()
    moved()
    pillars(room)
    hall()
    trims()
    for x, z in {(x, z) for x, y, z in room if off_way(x, z, 1) < 4}:                 # the hall's wall leaves the way in open
        if z > -454:
            for y in span(FEET, FEET + 5):
                if (x, y, z) in room and G.get((x, y, z)) in (SMOOTH, COURSING):
                    del G[x, y, z]
    kit.hollow()
    inside = [p for p in room if p in kit.NEAR]
    print('cells of the cave that are taken', len(inside), inside[:5], 'of the hall', len([p for p in kit.NEAR if far(p[0], p[2], HALL) < R and FEET <= p[1] < 207]))
    for p in [p for p in G if p in kit.NEAR]:
        log['cells left to the buildings beside this one'] += 1
        del G[p]
    G.update(kit.NEAR)
    middle()
    columns()
    lamps()
    white_rock()
    ruins()
    heaps()
    leaves()
    grow()
    kit.no_pits(shut=False)
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and y == FEET - 1 and (x, y + 1, z) not in G and (x, y, z) not in kit.NEAR):
        if random.random() < .12 and (x, y + 1, z) not in KEEP and off_way(x, z) > 1:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


def lone():
    return [p for p in kit.bumps() if p not in kit.NEAR and not any(G.get(add(p, d)) == GLASS for d in kit.SIX)]


def tidy():
    while odd := [p for p in lone() if G[p] in (ROCK, LILAC, SMOOTH, COPPER, COURSING)]:
        for p in odd:
            del G[p]
        log['lone stones taken away'] += len(odd)


def check():
    kit.stands()
    print('pits', [p for p in kit.check_pits.pits(G) if p[1] not in kit.NEAR][:8])
    wall = json.load(open(f'{kit.HERE}/../../src/main/resources/data/mcslime/structure/sr2_bld/dream_windfarm_temple_mechs.json', encoding='utf-8'))['mechs'][0]
    for p in map(tuple, wall['cells_mod']):
        assert p not in G, ('the discordant wall has no room', p, G[p])
    seen, lost = kit.reach((-464, FEET, -421), lambda x, z: x < -462)
    for what, (x, y, z) in {'the cave': (-478, FEET, -434), "the cave's west": (-489, FEET, -438), 'the gate': (GATE, FEET, -453), 'the middle of the hall': (GATE + 5, FEET, -471), 'the north of the hall': (GATE, FEET, -483),
                            **{f'the niche at {b}': (at(b, R + .5)[0], FEET, at(b, R + .5)[1]) for b in NICHES}}.items():
        near = [q for q in seen if abs(q[0] - x) < 2 and abs(q[2] - z) < 2 and abs(q[1] - y) <= .5]
        print(f"{'one can walk' if near else 'NO WAY'} from the temple's back door to {what}{' and back' if any(q not in lost for q in near) else ''}")
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = lone()
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['path']})
    return {
        'sr2_cell': 'zoneLabyrinthDreamland_C/cellGardenWing_SanctuaryOfSlime',
        'build_note': f'scripts/sr2/dream_slime_sanctuary_70.py。整棟腳高 {FEET}。洞的天花板 y {CEILING}，圓廳三層天花板 y 202、205、207。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。先放風車田（第 17 棟）、風車神殿（第 18 棟），再放這一棟。',
        'joints': {'東南': '風車神殿（第 18 棟）西邊的圓拱，x -464、z -424..-418，不穩定牆記在第 18 棟。'},
        'mechs': [],
        'not_built': {'光輝史萊姆（Radiant）的觸發點': node('SORadiant'), '寶箱': node('/nodeCrate'), '史萊姆生成點': [q for q in node('/nodeSlime') if q not in node('SORadiant')], '雞窩': node('nestChicken')},
        'decor': {'改過的': ['洞往西移 15、往南移 9，接上轉過方向的神殿。', '圓廳中心照 SR2，整間轉 45 度，門朝正南；八個壁龕改成每 30 度一個。'],
                  '代用品': ['壁龕地上的史萊姆臉銅盤（labyFlatSlimeDeco，SR2 有四個）先用 3×3 銅面。', '細圓柱（labyrinthPillar01）先用一格寬的石柱，底和頂是圓的。', '小窗用圓頂玻璃。']}}


def main():
    build()
    tidy()
    check()
    print(dict(log))
    G.update(kit.NEAR)
    kit.out()
    for n, p in kit.pieces(12):                                  # slivers of rock that only touch the hill beside
        todo = [p] if G.get(p) == ROCK else []
        while todo:
            q = todo.pop()
            if G.get(q) == ROCK:
                del G[q]
                todo += [add(q, d) for d in kit.SIX]
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
