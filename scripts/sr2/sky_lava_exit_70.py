"""The Impossible Sky's lava exit (SR2 zoneLabyrinthHub_C/cellHub_LavaExit) at 70%: a rock island in the open, on the way from the Sky to the
Lava Depths. From the west a curved bridge comes to a round platform; over grass, ledges and two ramps one gets up to the flat rock before the
cave, and through the cave to the round door, which the Lava Depths build (x 167 on). In the south lava falls from a crag into three pools, one
below the other, and out into the clouds. In the north stands a round pillar with the shadow collector on it; one flies there, as in SR2.

Colours as in the user's recording (play4, seg_007, 2:46 to 3:02): dark purple rock, teal grass, red trees, orange lava.
The lava lies as vanilla's own rule leaves it (lava_flow.py), so nothing starts to run in the game.

Run from the root of the repo: python -I scripts/sr2/sky_lava_exit_70.py
"""
import os
import random
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
import lava_flow
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COPPER, MOSS, ROCK, FULL, FLAT, add, box, span, disc, far, bearing, lay, parts, spot

NAME = 'sky_lava_exit'
STONE, RUBBLE, RED, CRUST, LAVA = 'mcslime:ss_cave_rock', L + 'violet_rock', 'mcslime:ember_red_shrub', 'mcslime:ember_ash_rock', 'minecraft:lava[level=%d]'
EDGE = 167                                                       # from this x on the Lava Depths build
ARC, IN, OUT = (88.7, 76.5), 21.8, 28.7                          # the curved bridge: middle, radii
ROUND, ROUND_R = (104, 55.5), 5.9                                # the round platform
HUB, HUB_R = (89.5, 50.5), 7.6                                   # the right pathway's platform, where the bridge starts (sky_right_pathway_70.py)
PILLAR = (134.5, 44.5)
TOP = 133                                                        # feet on the pillar
COLLECTOR = (134, 134, 44)
CAVE = ((149, 97, 88), (157, 97, 88), (161, 98.5, 87.5), (164, 100, 87.5), (166, 100, 87.5))         # feet along the middle of the cave
FALL = (139.5, 121.5)                                            # the lava that comes down from the crag
SPOUT, DOME = 150, 118                                           # the rows of the spring under the crag's lip and of the crater it falls into
BOWL = (118, 106)                                              # under the lowest falls
# middle, radius, the row the lava lies in
POOLS = (((141, 109), 5.6, 106), ((128, 115), 4.2, 105), ((130, 110), 6.6, 102))
CRUSTS = (((133.5, 101.5), 2.9, 100), ((141.7, 98.7), 2.6, 97))    # lava that has gone hard
# SR2's magmaTree01B and 02B: which of the mod's trunks, its foot, the balls of leaves (middle, radius)
BENT, TALL = 'ev_charwood_tree/ash_2', 'ember_dead_tree'
TREES = ((BENT, (117, 88, 78), ((115.3, 93.7, 78.3, 1.7), (116.1, 91.4, 82.2, 1.3), (117, 93.6, 80.9, 2.1))),
         (BENT, (130, 92, 76), ((127.5, 100, 71, 2.9), (127.2, 96.7, 69.4, 1.7), (131.6, 100.3, 72.4, 2.4))),
         (BENT, (146, 97, 98), ((147.1, 107.6, 93.5, 3.6), (148.7, 107.6, 99, 3.1))),
         (BENT, (129, 97, 97), ((122.8, 102, 98.8, 1.7), (124.7, 104.4, 98.4, 2.7), (126.5, 104.8, 95.2, 2.2))),
         (BENT, (109, 87, 54), ((109.8, 94.4, 49.8, 2.4), (110.5, 91.7, 48.8, 1.5), (112.4, 94.7, 52.6, 2))),
         (BENT, (121, 95, 60), ((121.6, 101, 62.7, 1.6), (124, 100.8, 62.1, 1.9), (125, 99, 63, 1.3))),
         (TALL, (146, 97, 75), ((145.7, 108.6, 71.6, 2.8), (146.8, 109.4, 75, 2.4), (147.3, 104.6, 73.2, 1.5))),
         (TALL, (137, 101, 101), ((135.4, 114.5, 99.6, 2.9), (137.3, 114.9, 103.1, 2.5), (136.8, 110, 100.8, 1.6))),
         (TALL, (110, 92, 66), ((109, 103.1, 66, 1.9), (110.7, 103.3, 68.4, 2.2), (109.8, 99.6, 67.8, 1.2))))
BARE = ((113, 97, 66), (139, 97, 87), (142, 97, 81))             # magmaTree02
DEAD = 'src/main/java/com/pryuan/mcslime/block/EmberGatePartsData.java'
lava = {}


def ground():
    kit.measured(NAME)
    of = lambda names: {i for i, p in enumerate(kit.PARTS) if re.match(names, p['mesh'])}
    G.update({p: v for p, v in kit.rocks(NAME, sorted(of('magmaPoolRock_Top|magmaClump|ruinRockRubble'))).items() if p[0] < EDGE})
    for x in span(143, EDGE - 1):                                # areaPlane01 and areaRamp03: the flat rock before the cave
        for z in span(79, 94):
            if any((x, y, z) in G for y in span(94, 97)) or x > 150:
                for y in span(94, 96):
                    G[x, y, z] = ROCK
    kit.trim((ROCK, MOSS))
    FULL.add(RUBBLE)                                             # ruinRockRubble: walls of fallen boulders
    for p in kit.rocks(NAME, sorted(set(range(len(kit.PARTS))) - of('ruinRockRubble'))):
        if p[0] < EDGE:
            G.setdefault(p, RUBBLE)


def cave():
    X, Y, Z = np.array(CAVE, float).T
    for x in span(int(X[0]), int(X[-1])):
        feet, mid = np.interp(x + .5, X + .5, Y), np.interp(x + .5, X + .5, Z)
        low = int(np.floor(feet + .25))
        half = feet - low >= .25
        r = np.interp(x, (149, 155, 160, 166), (6.6, 5.4, 4.2, 4.5))
        high = np.interp(x, (149, 155, 160, 166), (12.5, 10, 7.6, 8.2))
        for z in span(int(mid - 8), int(mid + 8)):
            off = abs(z + .5 - mid)
            for y in span(low - 3, low + 12):
                e = (off / r) ** 2 + (max(0, y + .5 - low - 3) / (high - 3)) ** 2
                if y >= low and e < 1:
                    G.pop((x, y, z), None)
                    KEEP.add((x, y, z))
                elif x > 156 and off < r + 2 and y < low:
                    G[x, y, z] = ROCK
                elif x > 160 and 1 <= e < (1 + 2.2 / r) ** 2 and off < r + 2.2:
                    G.setdefault((x, y, z), ROCK)
            if half and off < r and (x, low, z) not in G:
                G[x, low, z] = RUBBLE + '_slab[type=bottom]'


def on_bridge(x, z, inner=0):
    return IN + inner <= far(x, z, ARC) <= OUT - inner and 262 <= bearing(x, z, ARC) <= 353


def bridge():
    hub = disc(HUB, HUB_R)
    for x in span(85, 118):
        for z in span(46, 76):
            if on_bridge(x, z) and (x, z) not in hub:
                for y in span(84, 86):
                    G[x, y, z] = SMOOTH if y < 86 else MOSS if on_bridge(x, z, 1) else COPPER            # grass, as in the recording
                if far(x, z, ROUND) > ROUND_R and x < 104:
                    kit.carve([(x, z)], span(87, 92))
                    KEEP.update((x, y, z) for y in span(87, 90))
    cells = disc(ROUND, ROUND_R)
    for y in span(78, 86):
        kit.rounded(cells, y, COPPER if y in (84, 86) else SMOOTH, (COPPER if y in (84, 86) else L + 'sky') + '_round_corner')
    lay([c for c in cells if far(*c, ROUND) < ROUND_R - 1], (86,), MOSS)                            # in the recording grass has grown over it


def pillar():
    corner, copper = L + 'sky_round_corner', COPPER + '_round_corner'
    level = lambda y, r, s=SMOOTH: kit.rounded(disc(PILLAR, r), y, s, copper if s == COPPER else corner)
    for y in span(70, 124):
        level(y, 3.6 if y in (87, 89, 107, 112, 121) or y > 121 else 3, COPPER if y in (87, 89, 107, 112, 121) else SMOOTH)
    level(125, 4.9, COPPER)
    x0, z0 = int(PILLAR[0]), int(PILLAR[1])
    for y in span(126, 131):
        level(y, 5.6 if y < 129 else 7.6)
        for dx, dz in FLAT:                                      # labyBlock_CubeArchHalf01 and the cubes over it: a bracket on each side
            for i in span(4, {126: 6, 127: 7, 128: 8}.get(y, 8)):
                for t in (-1, 0, 1):
                    p = x0 + dx * i + dz * t, y, z0 + dz * i + dx * t
                    G[p] = COPPER if y == 128 else SMOOTH
            if y in (126, 127):
                for t in (-1, 0, 1):
                    G[x0 + dx * (y - 119) + dz * t, y, z0 + dz * (y - 119) + dx * t] = f'{SMOOTH}_stairs[facing={kit.SIDE[-dx, -dz]},half=top,shape=straight,waterlogged=false]'
    level(132, 8.1, COPPER)
    lay(disc(PILLAR, 7), (TOP - 1,), SMOOTH)
    lay([c for c in disc(PILLAR, 5.9) if far(*c, PILLAR) > 4.9], (TOP - 1,), COPPER)
    x, y, z = COLLECTOR
    kit.rounded(disc(PILLAR, 1.5), TOP, SMOOTH, corner)
    KEEP.update(box((x - 1, x + 1), (y - 1, y + 3), (z - 1, z + 3)))


def melt():
    """the crag's spring, the crater it falls into, the pools and the two falls that leave the lowest; gives the cells where lava springs"""
    springs = set()
    rock = lambda cells, ys: [G.setdefault((x, y, z), ROCK) for y in ys for x, z in cells if (x, y, z) not in springs]

    def pool(cells, y, rim=1.6):
        cells = set(cells)
        near = {(x + a, z + b) for x, z in cells for a in range(-2, 3) for b in range(-2, 3) if np.hypot(a, b) <= rim} - cells
        rock(near, span(y - 2, y))
        kit.carve(cells, span(y, y + 5))
        rock(cells, span(y - 2, y - 1))
        springs.update((x, y, z) for x, z in cells)

    for mid, r, y in CRUSTS:
        rock(disc(mid, r + 1.2), span(y - 2, y))
        kit.carve(disc(mid, r), span(y, y + 3))
        lay(disc(mid, r), (y,), CRUST)
    for mid, r, y in sorted(POOLS, key=lambda p: p[2]):
        pool(disc(mid, r), y)
    # the crater on the dome; in the north it runs over, down into the first pool
    for x, z in disc(FALL, 5.2):
        rock([(x, z)], span(DOME - 5 + int(far(x, z, FALL) > 4), DOME - 1 + int(far(x, z, FALL) < 4.4)))
    rock([(x, z) for x in span(136, 142) for z in span(117, 120)], span(104, DOME - 1))
    pool(disc(FALL, 2.7), DOME, 1.1)
    pool([(x, z) for x in span(138, 141) for z in span(113, 115)], POOLS[0][2])
    kit.carve([(x, z) for x in span(138, 140) for z in span(114, 118)], span(DOME, DOME + 2))
    kit.carve([(x, z) for x in span(137, 141) for z in span(114, 116)], span(POOLS[0][2] + 1, DOME + 2))
    # the crag's lip, with the spring under it
    for x in span(133, 146):
        for y in span(SPOUT - 1, SPOUT + 5):
            for z in span(116, 136):
                e = ((x + .5 - 139.5) / 5.4) ** 2 + ((y + .5 - SPOUT - 1.6) / 2.8) ** 2 + (min(0, z + .5 - 127) / 9.6) ** 2
                if e < 1 and y > SPOUT - (far(x, z, FALL) > 3):
                    G.setdefault((x, y, z), ROCK)
    fall = disc(FALL, 1.6)
    kit.carve(disc(FALL, 2.7), span(DOME + 1, SPOUT))
    rock(fall, (SPOUT + 1, SPOUT + 2))
    springs.update((x, SPOUT, z) for x, z in fall)
    # out of the lowest pool over its western rim: a broad fall and a slim one beside it
    y = POOLS[2][2]
    for zs, x0 in ((span(106, 109), 120), (span(102, 102), 120)):
        cells = [(x, z) for x in span(x0, 126) for z in zs if (x, y, z) not in springs]
        rock([(x, z) for x in span(x0 + 2, 126) for z in (zs[0] - 1, zs[-1] + 1)], span(y - 1, y))
        rock([(127, z) for z in range(zs[0] - 1, zs[-1] + 2)], (y - 1, y))
        kit.carve(cells, span(y, y + 5))
        rock([c for c in cells if c[0] > 121], (y - 2, y - 1))
        springs.update((x, y, z) for x, z in cells)
        kit.carve([(x, z) for x in span(x0 - 2, 121) for z in range(zs[0] - 1, zs[-1] + 2)], span(65, y - 1))
        kit.carve([(x0 - 1, z) for z in zs], (y,))
    for h, r in zip(span(61, 64), (3.6, 5.2, 6.3, 7)):
        rock(disc(BOWL, r), (h,))
    bowl = [c for c in disc(BOWL, 5.6) if (*c[:1], 65, c[1]) not in G]
    kit.carve(bowl, (64,))
    springs.update((x, 64, z) for x, z in bowl)
    return springs


def trees():
    dead = [(int(a), int(b), int(c)) for a, b, c in re.findall(r'\{(-?\d+), (-?\d+), (-?\d+)\}', re.search(r'TREE = (.*)', open(DEAD, encoding='utf-8').read())[1])]
    first, bent, _, _ = kit.SHAPES[BENT]
    turned = lambda at, way, c: (at[0] + kit.TURN[way][0] * c[0] + kit.TURN[way][1] * c[2], at[1] + c[1], at[2] + kit.TURN[way][2] * c[0] + kit.TURN[way][3] * c[2])
    for shape, foot, balls in TREES + tuple((TALL, foot, ()) for foot in BARE):
        wood, name, first_ = (bent, 'mcslime:ev_charwood_tree', first) if shape == BENT else (dead, 'mcslime:ember_dead_tree', 0)
        high = [c for c in wood if c[1] >= max(w[1] for w in wood) - 1]
        big = max(balls, key=lambda b: b[3], default=(*foot, 0))
        best = []                                                # the place near its foot and the turn that suit it best
        for a in range(-3, 4):
            for b in range(-3, 4):
                at = next((q for h in (0, 1, -1, 2, -2, 3, -3) if kit.ground(q := (foot[0] + a, foot[1] + h, foot[2] + b), (ROCK, MOSS, CRUST))), None)
                for way in kit.TURN if at else ():
                    cells = [turned(at, way, c) for c in wood]
                    shut = sum(c in G or c in KEEP for c in cells)
                    top = np.mean([turned(at, way, c) for c in high], 0) + .5
                    best.append((3 * shut + .5 * np.hypot(a, b) + (np.hypot(top[0] - big[0], top[2] - big[2]) if balls else 0), at, way))
        if not best:
            log['no place for a tree'] += 1
            continue
        _, at, way = min(best)
        held = []
        for i, c in enumerate(wood):
            p = turned(at, way, c)
            if p in G or p in KEEP:
                log['tree wood in the way of something'] += 1
            else:
                G[p] = f'{name}[facing={way},part={first_ + i}]'
                if c[1] > max(w[1] for w in wood) / 2:
                    held.append(np.array(p) + .5)
        if balls:
            drop = np.clip(np.mean([h[1] for h in held]) + .55 * big[3] - big[1], -3.5, 1)
        for a, b, c, r in sorted(balls, key=lambda b: -b[3]):
            q = np.array((a, b + drop, c))                       # a ball that is off its bough comes nearer
            bough = min(held, key=lambda h: np.linalg.norm(h - q))
            if (gap := np.linalg.norm(bough - q)) > .8 * r:
                q += (bough - q) * (gap - .8 * r) / gap
            for i, k in disc((q[0], q[2]), r + .25):
                for h in span(int(q[1] - r) - 1, int(q[1] + r) + 1):
                    if (far(i, k, (q[0], q[2])) / (r + .25)) ** 2 + ((h + .5 - q[1]) / (r + .15 if h + .5 > q[1] else .85 * r + .15)) ** 2 < 1:
                        kit.leaf((i, h, k), RED)
                        kit.CROWNED.add((i, h, k))
            held.append(q)
        log['red trees' if balls else 'bare trees'] += 1


def stones():
    for xs, ys, zs in (((107, 109), (87, 90), (53, 55)), ((107, 108), (91, 92), (54, 55))):        # two cut blocks, one on the other
        for p in box(xs, ys, zs):
            G[p] = SMOOTH
    seen = [(108.5, 54.7)]
    for p in parts('ruinBlock0[1-6]') + parts('ruinBlockPile0[1-4]'):
        if any(np.hypot(p['mid'][0] - a, p['mid'][2] - b) < 2.2 for a, b in seen):
            continue
        c = (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2])))
        big = 'Pile' in p['mesh'] and max(p['size'][0], p['size'][2]) > 3
        w, d = ((3, 2) if p['size'][0] > p['size'][2] else (2, 3)) if big else (2, 2)
        cells = lambda q: [(q[0] + i, q[1], q[2] + k) for i in range(w) for k in range(d)]
        at = spot((c[0] - 1, c[1], c[2] - 1), lambda q: all(kit.ground(e) for e in cells(q)), r=2, up=3, down=3)
        if not at:
            log['no place for a cut stone'] += 1
            continue
        seen.append((p['mid'][0], p['mid'][2]))
        low = p['size'][1] < .95
        for i, q in enumerate(cells(at)):
            G[q] = SMOOTH + '_slab[type=bottom]' if low else SMOOTH
            if big and i < 4 and p['size'][1] > 2.4 and i % 3 != 2:
                G[add(q, (0, 1, 0))] = SMOOTH + '_slab[type=bottom]'
        if not low and not big and p['size'][1] > 1.8:
            for q in cells(at):
                G[add(q, (0, 1, 0))] = SMOOTH
        log['cut stones'] += 1
    for p in parts('rockFields(Grp)?0[4-9].*'):
        kit.boulder('boulder_group' if 'Grp' in p['mesh'] else 'boulder' if p['size'][1] < 2.4 else 'boulder_tall', (round(p['mid'][0]), p['feet'], round(p['mid'][2])))
    for p in parts(r'magmaClump0[123]'):                         # lava that has set in lumps
        x, y, z = (int(np.floor(v)) for v in p['mid'])
        r = min(2.3, max(p['size'][0], p['size'][2]) / 2)
        for i, k in disc((p['mid'][0], p['mid'][2]), r):
            for h in span(p['feet'] - 2, int(p['hi'][1])):
                if (far(i, k, (p['mid'][0], p['mid'][2])) / r) ** 2 + (max(0, h + .5 - p['feet']) / (p['size'][1] + .3)) ** 2 < 1 and (i, h, k) not in KEEP:
                    G.setdefault((i, h, k), ROCK)
        log['lumps of hard lava'] += 1


def ivy():
    for p in parts(r'decoFieldsVines(Thin)?\d\d'):
        thin = 'Thin' in p['mesh']
        kit.drape('ivy', int(np.floor(p['mid'][0])), int(round(p['hi'][1])) + 1, int(np.floor(p['mid'][2])), max(2, round(p['size'][1])), 1.6 if thin else max(1.8, max(p['size'][0], p['size'][2]) * .9))


def small():
    for p in parts('deco obj'):
        if 'Magma' in p['material']:
            at = spot(kit.cell(p), r=2)
            if at:
                G[at] = L + 'lava_plant'
                log['glowing plants'] += 1
    for p in parts('labyLamp02'):
        c = kit.cell(p)
        if any(abs(c[0] - a) + abs(c[2] - b) < 4 for a, b in lamps):
            continue
        at = spot(c, lambda q: kit.ground(q) and all(add(q, (0, h, 0)) not in G for h in (1, 2, 3)), r=2)
        if at:
            lamps.append((c[0], c[2]))
            for h in range(LAMP):
                G[add(at, (0, h, 0))] = f'{L}staff_lamp[part={h},rotation={(at[0] * 5 + at[2] * 3) % 16}]'
            log['lamps'] += 1
    for p in parts('fieldsBush02'):
        kit.bush((round(p['mid'][0]), p['feet'], round(p['mid'][2])), p['wide'])
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == MOSS and (x, y + 1, z) not in G):
        p, v = (x, y + 1, z), random.random()
        if p in KEEP:
            continue
        n = np.sin(x * .7 + 1.2 * np.sin(z * .4)) + np.sin(z * .63)
        if v < (.16 if n > .6 else .02):
            G[p] = L + 'amber_poppy'
            log['orange flowers'] += 1
        elif v < .42:
            G[p] = 'mcslime:ember_teal_tuft'
            log['tufts'] += 1


lamps, LAMP = [], 2


def bridge_grass():
    """its own dice, so that the island's flowers stay where they are"""
    chance = random.Random(8)
    for x, y, z in sorted(p for p, v in G.items() if v == MOSS and p[1] == 86 and p[0] < 104 and on_bridge(p[0], p[2], 1) and far(p[0], p[2], ROUND) > ROUND_R and add(p, (0, 1, 0)) not in G):
        v = chance.random()
        if v < .45:
            G[x, y + 1, z] = L + 'amber_poppy' if v < .07 else 'mcslime:ember_teal_tuft'


def grass():
    """teal grass on the ledges near the bridge, bare rock nearer to the lava"""
    for (x, y, z), v in list(G.items()):
        if v in (ROCK, MOSS):
            top = G.get((x, y + 1, z)) not in FULL
            green = top and 86 <= y < 98 and z < 92 and x + .5 * max(0, z - 72) < 124 + 3 * np.sin(z * .5)
            G[x, y, z] = MOSS if green else ROCK
    kit.tidy_grass()


def build():
    random.seed(21)
    kit.EVERY[0] = True
    ground()
    grass()
    cave()
    bridge()
    pillar()
    kit.trim((ROCK, MOSS))
    springs = melt()
    kit.trim((ROCK, MOSS))
    kit.hollow()
    kit.no_pits()
    stones()
    kit.trim((ROCK, MOSS))
    trees()
    kit.no_pits()
    ivy()
    small()
    bridge_grass()
    solid = {p for p, v in G.items() if v in FULL or v == CRUST}
    lava.update(lava_flow.settle(solid, springs, 55))
    lost = [p for p in lava if p[1] < 64 or not (112 <= p[0] <= 147 and 99 <= p[2] <= 126)]
    assert not lost, ('the lava runs out of its bed', len(lost), sorted(lost, key=lambda p: -p[1])[:8])
    for p, level in lava.items():
        assert p not in G or G[p] not in FULL, p
        G[p] = LAVA % level
    log['cells of lava'] = len(lava)
    for p, v in G.items():
        if v == ROCK:
            G[p] = STONE


def check():
    kit.stands()
    pits = kit.check_pits.pits(G)
    print('pits', len(pits), pits[:6])
    dry = {(x, z) for x, _, z in lava}
    for name, start, goals in (('the bridge', (99, 87, 52), {'the round platform': (103, 87, 57), 'the grass': (107, 90, 62), 'the first ramp': (123, 90, 77), 'the second ramp': (134, 95, 82),
                                                             'the rock before the cave': (147, 97, 88), 'the round door': (166, 100, 87)}),
                               ('the pillar', (130, TOP, 41), {})):
        seen, lost = kit.reach(start, lambda x, z: (x, z) not in dry)
        log[f'{name}: places'] = len(seen)
        for what, (x, y, z) in goals.items():
            near = [q for q in seen if abs(q[0] - x) < 3 and abs(q[2] - z) < 3 and abs(q[1] - y) <= 1.5]
            log[f"{'one can walk to' if near else 'NO WAY TO'} {what}{' and back' if any(q not in lost for q in near) else ''}"] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20]])
    odd = kit.bumps({*FULL, STONE} - {ROCK})
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    node = lambda key: sorted({tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi'])) for p in kit.PARTS if key in p['mesh']})
    return {
        'sr2_cell': 'zoneLabyrinthHub_C/cellHub_LavaExit',
        'build_note': 'scripts/sr2/sky_lava_exit_70.py。露天的岩島。走法：西邊弧形橋腳高 87 → 圓台 87 → 草地 89～93 → 兩道斜坡 → 洞口前的岩台 97 → 山洞坡道 → 圓門前 100。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'東（熔岩）': 'x ≤ 166 是這一棟，x ≥ 167 由熔岩「出口隧道」蓋：圓門中心 (167, 102, 87)。分界處腳高 100，淨空 z 83..91、y 100..107。',
                   '西（天空）': '弧形橋從「右側通道」的圓台邊開始（圓台中心 (89.5, 50.5)、半徑 7.6，sky_right_pathway），腳高 87。先放哪一棟都可以，沒有共用格。',
                   '北邊圓柱頂': f'腳高 {TOP}，照 SR2 用飛的上去。'},
        'mechs': [{'kind': 'shadow_plort_collector（寶石收集器）', 'sr2_node': 'objLabyShadowPlortCollector / ShadowPlortDial', 'at': COLLECTOR, 'sr2_centre_mod': [135.1, 134.8, 45.1], 'facing': 'west',
                   'block': 'mcslime:shadow_plort_collector[claimed=false,facing=west,fill=0,small=true]', 'links_to': '待查（和塔 C 的收集器一樣）'}],
        'lava': '岩漿照原版的流法排好（scripts/sr2/lava_flow.py），放進遊戲不會再流動。最下面流進雲裡的那一段停在岩石接住的小池。',
        'not_built': {'可以打破的箱子 objLabyrinthContainers': node('ring'), 'Gigi 投影機': node('GigiProjectorGlow')},
        'decor': {'先用代替品的': '石頭上的沙堆 moundSand 沒做（錄影沒拍到，模型沒有顏色）'}}


def main():
    build()
    check()
    print(dict(log))
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
