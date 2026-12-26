"""Terrarium 10, the hallway of secrets (SR2 zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_JungleHallwayOfSecrets) at 70%: a hall under a round
glass vault with three alcoves in the west, a long round window and an open arch in the east and the Shadow door's place in the south. Its north end
has caved in; one comes in beside that, through a crack in the rock from the overgrown passage.

Run from the root of the repo, after building 9: python -I scripts/sr2/terr_secrets_70.py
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
import terr_trees as trees
from dream_kit import G, HERE, LOG_ as log, MOSS, ROCK, SMOOTH
from terr_gate_70 import CLEAR
from terr_gazebo_70 import LIGHT, SLAB, solid
from terr_hall_70 import TUFT, X, Z, parts
from terr_wall_70 import UP

NAME = 'terr_secrets'
FEET = 144
CX, SPRING, R, RN = 384.0, 150, 6.0, 5.0                                                     # the vault's middle, where it begins, its radius over the hall and over the bay in the north
BAYS = (-47, -40, -33)                                                                       # the middles of the alcoves
ARCH, AH = 146.5, 3.0                                                                        # the round top of the alcoves and of the open arch: its middle's height, its radius
OPEN = -36                                                                                   # the middle of the open arch to the jungle building
WINDOW = (146.5, -47.0, 3.5, 1.5)                                                            # height and z of its middle, half its straight part, the radius of its ends
AIR = gaz.AIR
AIR.clear()
gaz.TOP.clear()
gaz.C, gaz.DECK = (0, 0), 999
mus.air = foyer.air = air = gaz.air


def fill(x0, x1, y0, y1, z0, z1, state=SMOOTH):
    G.update({(x, y, z): state for x in range(x0, x1 + 1) for y in range(y0, y1 + 1) for z in range(z0, z1 + 1)})


def dig(x0, x1, y0, y1, z0, z1):
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1):
            for z in range(z0, z1 + 1):
                G.pop((x, y, z), None)
                AIR.add((x, y, z))


def vault(z, a, r=R):
    return np.array([CX - r * np.cos(a), SPRING + r * np.sin(a), z])


def shell():
    fill(370, 392, 140, FEET - 1, -79, -25)
    fill(370, 377, FEET, SPRING - 1, -52, -25)                                               # west, with the alcoves in it
    fill(390, 392, FEET, SPRING - 1, -57, -25)                                               # east
    fill(378, 378, FEET, SPRING - 1, -68, -58)                                               # the bay in the north
    fill(389, 392, FEET, SPRING - 1, -68, -58)
    fill(379, 379, FEET, 156, -79, -69)                                                      # what has caved in
    fill(388, 392, FEET, 156, -79, -69)
    fill(380, 387, 155, 156, -79, -69)
    dig(378, 389, FEET, SPRING - 1, -57, -27)
    dig(379, 388, FEET, SPRING - 1, -68, -58)
    dig(380, 387, FEET, 154, -79, -69)
    for z in range(-68, -26):
        r = RN if z < -58 else R
        AIR.update((x, y, z) for x in range(378, 390) for y in range(SPRING, 157) if np.hypot(x + .5 - CX, y + .5 - SPRING) < r - .4)
    for z0, z1, r in ((-57.5, -25.5, R), (-67.5, -59.5, RN)):                                # the glass
        A = np.linspace(0, np.pi, 13)
        for a, b in zip(A, A[1:]):
            m, up = (vault(0, a, r) + vault(0, b, r)) / 2, vault(0, b, r) - vault(0, a, r)
            for z in np.arange(z0 + 1, z1, 2):
                trim.pane(m + Z * z, Z, up, vault(0, (a + b) / 2, -1) - vault(0, 0, 0), 2, np.linalg.norm(up))
    for x, z0, z1 in ((CX - R, -57.5, -25.5), (CX + R, -57.5, -25.5), (CX - RN, -68.5, -58.5), (CX + RN, -68.5, -58.5)):       # the ledge below it (pieces two long fit a cell only from its middle)
        out = X if x < CX else -X
        trim.bar(np.array([x, 150.05, z0]) + out * .15, np.array([x, 150.05, z1]) + out * .15, UP, .8, .3, 'stone', step=2)
        trim.bar(np.array([x, 149.6, z0]) + out * .08, np.array([x, 149.6, z1]) + out * .08, out, .45, .16, 'stone', step=2)


def rib(f, n, wide=.55):
    """a steel bar on the inside of the glass along f(t) = (z, angle), t from 0 to 1"""
    P = [vault(z, a, R - .22) for z, a in (f(t) for t in np.linspace(0, 1, n + 1))]
    outs = [trim.unit(np.array([CX, SPRING, p[2]]) - p) for p in P]
    T = [trim.unit(P[min(i + 1, n)] - P[max(i - 1, 0)]) for i in range(n + 1)]
    trim.line(P, [np.cross(t, o) for t, o in zip(T, outs)], outs, wide, .42, 'steel')


def ribs():
    for z in (-56.9, -48.5, -33.5, -26.1):
        trim.arc((CX, SPRING, z), -X * (R - .22), UP * (R - .22), Z, 0, 180, .42, .55, 'steel', step=1.6)
    for z in (-65.5, -60.5):
        trim.arc((CX, SPRING, z), -X * (RN - .22), UP * (RN - .22), Z, 0, 180, .42, .55, 'steel', step=1.6)
    top = np.radians(52)
    trim.arc((CX, SPRING, -41), -X * (R - .22), UP * (R - .22), Z, 52, 128, .42, .55, 'steel', step=1.6)
    trim.bar(vault(-52.5, np.pi / 2, R - .22), vault(-30.5, np.pi / 2, R - .22), -UP, .55, .42, 'steel', step=2)
    for side in (0, 1):                                                                      # the round lobes on both sides of the vault, and the loops at its ends
        turn = (lambda a: np.pi - a) if side else (lambda a: a)
        rib(lambda t: (-41 - 5 * np.cos(t * np.pi), turn(top * np.sin(t * np.pi))), 10)
        for end, way in ((-56.9, 1), (-26.1, -1)):
            rib(lambda t: (end + way * 5 * np.cos(t * np.pi / 2), turn(top * np.sin(t * np.pi / 2))), 5)
            rib(lambda t: (end + way * 4.9 * np.sin(t * np.pi / 2), turn(top + (np.pi / 2 - top) * (1 - np.cos(t * np.pi / 2)))), 4)


def round_top(cells, z0, half=3):
    """clear a gateway's cells: straight up to the round top, then all that the round cuts"""
    for x in cells:
        for z in range(z0 - half, z0 + half):
            for y in range(FEET, 151):
                near = np.hypot(min(abs(z - z0), abs(z + 1 - z0)), max(0, y - ARCH))
                if near < AH - .01:
                    G.pop((x, y, z), None)
                    AIR.add((x, y, z))


def lining(x0, x1, z0):
    """the round ceiling inside an arch"""
    A = np.linspace(0, np.pi, 9)
    n = round((x1 - x0) / 1.5)
    for a, b in zip(A, A[1:]):
        P, Q = (np.array([0, ARCH + AH * np.sin(v), z0 - AH * np.cos(v)]) for v in (a, b))
        d = trim.unit(np.array([0, ARCH, z0]) - (P + Q) / 2)
        for k in range(n):
            w = (x1 - x0) / n
            trim.box((P + Q) / 2 - d * .0625 + X * (x0 + w * (k + .5)), X, trim.unit(Q - P), d, (w / 2, np.linalg.norm(Q - P) / 2 + .012, .0625), 'wall60', (0, 0, 0, 0, 0, 1))


def front(x, out, z0):
    """the broad round band before it, on two posts with a foot and a head"""
    m = np.array([x, ARCH, z0]) + out * .15
    trim.arc(m, Z * (AH + .52), UP * (AH + .52), out, 0, 180, 1.05, .3, 'stone', step=1.5)
    for k in (-1, 1):
        p = m + Z * k * (AH + .5)
        for y0, y1, w, h in ((144, 144.55, 1.3, .66), (144.55, 146, .98, .3), (146, 146.6, 1.24, .6)):
            trim.box(np.array([x, (y0 + y1) / 2, p[2]]) + out * h / 2, Z, UP, out, (w / 2, (y1 - y0) / 2, h / 2), 'stone', (1, 1, 1, 1, 0, 1))


def alcoves():
    for z0 in BAYS:
        round_top(range(372, 378), z0)
        lining(372, 378, z0)
        m = np.array([372.12, ARCH, z0])                                                     # the blind arch on the back wall
        trim.arc(m, Z * 2.4, UP * 2.4, X, 0, 180, .42, .34, 'steel', step=1.5)
        for k in (-1, 1):
            trim.bar(m + Z * k * 2.4 - UP * 2.5, m + Z * k * 2.4, X, .42, .34, 'steel', step=1.25)
        for x in range(373, 378):                                                            # the round bed with its little tree
            for z in range(z0 - 2, z0 + 2):
                if np.hypot(x + .5 - 375.5, z + .5 - z0) < 1.65:
                    G[x, FEET - 1, z] = MOSS
        bed = np.array([375.5, FEET + .1, z0])
        trim.arc(bed, X * 1.9, Z * 1.9, UP, 0, 360, .5, .3, 'stone', step=1.3)
        with trees.place('ball', (375, 144, z0), 5, 2.8):                                    # labyTree01c
            for y in (144, 145):
                G[375, y, z0] = 'minecraft:dark_oak_fence[east=false,north=false,south=false,waterlogged=false,west=false]'
            for p in ((375, 146, z0), (374, 146, z0), (376, 146, z0), (375, 146, z0 - 1), (375, 146, z0 + 1), (375, 147, z0), (374, 146, z0 - 1), (376, 146, z0 + 1), (375, 147, z0 - 1), (376, 147, z0)):
                kit.leaf(p, 'minecraft:azalea_leaves[distance=7,persistent=true,waterlogged=false]')
        cup = np.array([375.0, 149.2, z0])                                                   # the round lamp under the ceiling
        trim.arc(cup, X * .8, Z * .8, -UP, 0, 360, .4, .5, 'stone', step=.8)
        trim.box(cup - UP * .1, X, Z, -UP, (.5, .5, .2), 'lamp', (0, 0, 1, 1, 1, 1))
        trim.box(cup - UP * .1, (X + Z) / 2 ** .5, (Z - X) / 2 ** .5, -UP, (.5, .5, .18), 'lamp', (0, 0, 1, 1, 1, 1))
    for z0 in BAYS:
        front(378, X, z0)


def stadium(x, out, r, wide, deep, mat):
    y, z, half, _ = WINDOW
    for k in (-1, 1):
        c = np.array([x, y, z + k * half])
        n = max(3, round(r * np.pi / 1.5))
        A = np.radians(np.linspace(-90, 90, n + 1))
        P = [c + Z * k * r * np.cos(a) + UP * r * np.sin(a) for a in A]
        keep = [p for p in P if p[1] > FEET - .4]
        trim.line(keep, [trim.unit(p - c) for p in keep], [out] * len(keep), wide, deep, mat)
        if y + k * r > FEET:
            trim.bar(np.array([x, y + k * r, z - half]), np.array([x, y + k * r, z + half]), out, wide, deep, mat, step=1.75)


def east():
    y, z, half, r = WINDOW
    dig(390, 392, 145, 147, -52, -43)
    stadium(389.86, -X, r + .5, .95, .3, 'stone')
    stadium(389.87, -X, r + 2.1, .9, .28, 'stone')
    stadium(390.45, -X, r - .08, .3, .4, 'steel')
    for k in range(10):
        for h in (145.75, 147.25):
            trim.pane(np.array([390.5, h, -51.5 + k]), Z, UP, -X, 1, 1.5)
    round_top(range(390, 393), OPEN)
    lining(390, 393, OPEN)
    front(390, -X, OPEN)
    for z0, z1 in ((-57.5, -39.5), (-32.5, -26.5)):                                                  # the low plinth
        trim.bar(np.array([389.75, 144.2, z0]), np.array([389.75, 144.2, z1]), -X, .4, .5, 'stone', step=2)


def south():
    """the wall with the Shadow door's place: the door itself comes with building 11"""
    fill(376, 379, FEET, SPRING - 1, -26, -25)
    fill(388, 392, FEET, SPRING - 1, -26, -25)
    dig(380, 387, FEET, SPRING - 1, -26, -25)
    m = np.array([CX, SPRING, -25.6])
    for r, wide, deep in ((4.75, 1.5, .9), (5.7, .5, .6)):
        trim.arc(m, -X * r, UP * r, -Z, 0, 180, wide, deep, 'stone', step=1.5)
    trim.bar(np.array([380, 150, -25.6]), np.array([388, 150, -25.6]), -Z, .5, .5, 'steel', step=1.6)
    for y, tall, n, wide in ((150.75, 1.5, 5, 1.6), (152.25, 1.5, 5, 1.6), (153.5, 1.0, 4, 1.5)):     # the half round pane over the door
        for i in range(n):
            trim.pane(np.array([CX + wide * (i - (n - 1) / 2), y, -25.5]), X, UP, -Z, wide, tall)
    for x, out in ((378, X), (390, -X)):                                                     # half a round band on each side wall
        trim.arc(np.array([x, ARCH, -26.0]) + out * .14, -Z * 3.0, UP * 3.0, out, 0, 90, .8, .28, 'stone', step=1.5)
        trim.bar(np.array([x, FEET, -29.0]) + out * .14, np.array([x, ARCH, -29.0]) + out * .14, out, .8, .28, 'stone', step=1.25)


def pillar(x, z, up=0.0, tilt=0.0):
    for y0, y1, r in ((144, 144.6, 1.58), (144.6, 145.2, 1.4), (145.2, 147.2, 1.1), (147.2, 149.2, 1.1), (149.2, 149.8, 1.35), (149.8, 150.6, 1.58)):
        for a in range(4):
            d = np.array([np.cos(a * np.pi / 4), 0, np.sin(a * np.pi / 4)])
            trim.box(np.array([x, up + (y0 + y1) / 2, z]), d, np.cross(UP, d), UP, (r * .924, r * .383, (y1 - y0) / 2), 'stone', (1, 1, 1, 1, 1, 1))


def cave_floor(z):
    return 147 if z < -77 else 146.5 if z == -77 else 146 if z < -74 else 145.5 if z == -74 else 145 if z < -70 else 144.5 if z == -70 else 144


def crack():
    """the way in from the north: grass between rock in the west and the hall's old wall in the east"""
    for z in range(-79, -52):
        west = 374 if z < -57 else 375 if z < -54 else 376
        if -62 < z < -58:
            west = 375                                                                       # SR2's pillar of rock
        f = cave_floor(z)
        for x in range(370, 379 if z < -68 else 378):
            for y in range(FEET, 156):
                roof = 152.6 - (z + 79) * .12 - 1.7 * abs((x - 376) / 2.6) ** 2
                if west <= x and f <= y < roof:
                    G.pop((x, y, z), None)
                    AIR.add((x, y, z))
                elif y < f - .4:
                    G[x, y, z] = SLAB if y + .5 == f else ROCK
                elif y < roof + 3 or x < west:
                    G[x, y, z] = ROCK
            top = int(np.floor(f))
            if west <= x:
                G[x, top - 1, z] = MOSS
                if f % 1:
                    G[x, top, z] = SLAB
    dig(377, 377, FEET, 148, -57, -53)
    for (m, size, yaw, slope, lean) in (((378.8, 147.2, -72.5), (3.0, 3.6, 1.0), 88, 0, 6), ((377.9, 146.0, -64.0), (3.2, 2.6, 1.0), 92, 3, 8), ((374.1, 148.0, -76.0), (2.2, 1.7, .8), 95, 0, -6),
                                        ((378.6, 150.4, -76.4), (2.6, 1.6, 1.2), 80, 8, 14), ((377.8, 149.3, -67.6), (2.2, 1.3, 1.1), 97, -6, 10)):
        block(m, size, yaw, slope, lean)
    for q, a in (((374.8, 145.2, -63.4), 12), ((377.4, 145.0, -59.6), -10), ((378.3, 147.6, -77.6), 14)):        # fallen lamps, leaning
        q = np.array(q)
        d = np.array([np.sin(np.radians(a)), np.cos(np.radians(a)), 0])
        trim.bar(q - d * .9, q + d * .9, X, .22, .22, 'steel', step=2)
        trim.bar(q - d * .1, q + d * .7, X, .32, .32, 'lamp', step=2)


def block(m, size, yaw, slope, lean):
    y, s, l = np.radians((yaw, slope, lean))
    u = np.array([np.cos(y) * np.cos(s), np.sin(s), np.sin(y) * np.cos(s)])
    w = trim.unit(np.cross(u, UP + .001 * X))
    v = np.cross(w, u)
    v, w = v * np.cos(l) + w * np.sin(l), w * np.cos(l) - v * np.sin(l)
    solid(np.array(m), (u, v, w), np.array(size) / 2)
    log['fallen stones'] += 1


def north():
    """the bay between the two great stone arches, and the stairs that have caved in behind it"""
    for z in (-58.4, -67.4):
        trim.arc((CX, SPRING, z), -X * 5.35, UP * 5.35, Z, 0, 180, 1.5, 1.6, 'stone', step=1.5)
    for x, z in ((379.5, -57.5), (388.5, -57.5), (379.5, -66.5), (388.5, -66.5), (378.5, -52.5)):
        pillar(x, z)
    for z in range(-79, -69):                                                                # broken stairs, sand and grass beside them
        f = min(149, 144 + .5 * (-69 - z))
        for x in range(380, 388):
            step = 382 <= x <= 386
            for y in range(FEET, int(f)):
                G[x, y, z] = SMOOTH if step or y < int(f) - 1 else MOSS
            if f % 1 and step:
                G[x, int(f), z] = SLAB
    for x, z, y in [(x, z, y) for x in range(380, 388) for z in (-79, -78) for y in range(149, 153 - (x % 3 == 0) - (z == -78) * (1 + x % 2))]:
        G[x, y, z] = SMOOTH
    fill(380, 387, 149, 154, -79, -79)                                                        # no daylight over them
    for b in (((383.2, 152.6, -77.0), (3.2, 1.4, 1.6), 12, 24, 10), ((385.8, 151.0, -76.4), (2.2, 1.5, 1.4), -30, -12, 20), ((381.6, 150.6, -76.3), (1.6, 1.5, 1.4), 40, 10, 8), ((384.0, 149.6, -75.9), (1.7, 1.2, 1.2), 15, -5, 12),
              ((386.3, 153.6, -73.6), (3.0, 1.0, 3.0), 10, -34, 0), ((381.6, 153.9, -72.6), (3.0, 1.0, 3.2), -8, 16, 0), ((387.0, 148.6, -74.2), (1.5, 2.0, 1.5), 20, 4, 9), ((381.0, 148.0, -73.2), (1.4, 1.8, 1.4), -15, 6, -8),
              ((384.4, 153.9, -70.8), (2.6, .9, 2.0), 25, 9, 6)):
        block(*b)


def floor():
    """pale paving with grass creeping in from the north and out of the alcoves"""
    for x in range(378, 390):
        for z in range(-68, -26):
            n = np.sin(x * .8 + 1.6 * np.sin(z * .45)) + np.sin(z * .7 + x * .35)
            if G.get((x, FEET - 1, z)) == SMOOTH and n > (.1 if z < -52 else 1.0 if x < 382 else 1.55):
                G[x, FEET - 1, z] = MOSS


def plants():
    for p in parts(r'(rockFields0[3-9]|rockFieldsGrp0\d|decoFieldsRock0\d)(_0)?', lambda p: -76 < p['mid'][2] and max(p['size']) > 1.2):
        big = max(p['size'][0], p['size'][2])
        q = (int(np.floor(p['mid'][0])), int(round(p['lo'][1] + .3)), int(np.floor(p['mid'][2])))
        kit.boulder('boulder' if big > 2.2 and p['size'][1] > 2 else 'boulder_group' if big > 2 and p['size'][1] > .85 else 'pebbles', q, 2)
    for x, z, y in ((379, -70, 154), (387, -71, 154), (377, -72, 151), (376, -66, 150), (374, -58, 149)):
        kit.drape('ivy', x, y, z, 4, 2)
    for x, y, z in sorted(p for p, v in G.items() if v == MOSS):
        p = (x, y + 1, z)
        if p in G or p in kit.KEEP or p not in AIR:
            continue
        v = random.random()
        if v < (.5 if z < -53 else .4):
            G[p] = 'minecraft:oxeye_daisy' if v < .05 else 'mcslime:ss_pink_tuft' if v < .08 else 'mcslime:ember_teal_tuft' if v < .2 else TUFT


def build():
    random.seed(20)
    kit.measured(NAME)
    gate.CLEAR.clear()
    built = hall.built('terr_weeds')
    shell()
    crack()
    ribs()
    alcoves()
    east()
    south()
    north()
    floor()
    CLEAR.update((x, y, z) for x in range(383, 386) for z in range(-68, -24) for y in range(FEET, FEET + 4))
    CLEAR.update((x, y, z) for x in range(375, 377) for z in range(-79, -56) for y in range(int(cave_floor(z) + .5), int(cave_floor(z) + .5) + 3))
    CLEAR.update((x, y, z) for x in range(376, 384) for z in range(-56, -53) for y in range(FEET, FEET + 3))
    CLEAR.update((x, y, z) for x in range(384, 393) for z in range(-38, -34) for y in range(FEET, FEET + 4))
    kit.KEEP.update(CLEAR)
    wall.tidy_seams()
    for p in [p for p in G if p in built]:
        del G[p]
    held = trim.place(G, solid=built)
    G.update(held)
    log['cells of trims and panes'] = len(held)
    for x, y, z in sorted(AIR):
        if (y in (149, 153) and x % 4 == 1 and z % 6 == 0 or y == 148 and x == 376 and z % 6 == 0) and (x, y, z) not in G:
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
    keep = dict(G)
    for p, v in keep.items():
        if 'copper_trim[' in v and not trim.mask(json.loads(trim.book()[int(re.search(r'part=(\d+)', v)[1])])):
            del G[p]
    G.update({(x, 146, -80): SMOOTH for x in range(375, 380)})
    out = kit.reach((376, 147, -80), lambda x, z: -81 < z < -24 and 370 < x < 393)
    G.clear()
    G.update(keep)
    return out


def lists():
    return {
        'sr2_cell': 'zoneLabyrinthTerrarium_JungleGlacier/cellTerrarium_JungleHallwayOfSecrets',
        'build_note': 'scripts/sr2/terr_secrets_70.py。形狀照 SR2 模型檔，顏色照使用者的錄影（play4/seg_009，138–156 秒）。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'北': '接第 9 棟雜草通道的藤蔓簾：x 375..378、z −80/−79、腳高 147。',
                   '東': '圓拱門接第 12 棟叢林大樓：z −39..−34、x 392/393、腳高 144，沒有門。',
                   '南': 'Shadow 門接第 11 棟黃金房：x 380..387、y 144..149、z −25/−24。'},
        'mechs': [
            {'kind': 'plort_door（Shadow 門，後面是黃金房）', 'sr2_node': 'objLabyrinthPlortDoor', 'at': (380, FEET, -25), 'cells': '洞寬 8、高 6：x 380..387、y 144..149',
             'note': '門板和門口的台階跟第 11 棟黃金房一起做。'}]}


def check():
    print('in the way:', [(p, G[p][:40]) for p in sorted(CLEAR) if p in G and not any(w in G[p] for w in (*kit.THROUGH, 'light[', 'copper_trim', 'slab'))][:12])
    loose = [(n, p, G[p][8:44]) for n, p in kit.pieces() if not re.search('light|ivy|water|copper_trim', G[p])]
    print('loose pieces', len(loose), loose[:14])
    print('single blocks that stick out', len(kit.bumps()), kit.bumps()[:12])
    try:
        kit.stands()
    except AssertionError as e:
        print('stands:', str(e)[:300])
    seen, lost = walk()
    print('one can walk to', len(seen), 'not back from', len(lost), 'the hall', any(p[2] > -40 for p in seen), 'alcoves', sum(p[0] < 377 and p[2] > -51 for p in seen), 'the open arch', any(p[0] > 391 for p in seen),
          'the door', any(p[2] > -26 for p in seen), 'the stairs', max((p[1] for p in seen if p[2] < -69 and p[0] > 379), default=0))


def main():
    build()
    trees.swap(NAME, lists()['mechs'])
    print(dict(log))
    check()
    kit.write(NAME, lists())
    trim.write()


if __name__ == '__main__':
    main()
