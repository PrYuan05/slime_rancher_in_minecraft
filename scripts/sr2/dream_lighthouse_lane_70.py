"""Dreamland 26, the lane to the lost lighthouse (SR2 zoneLabyrinthDreamland_B/cellSkyBridges_LighthouseLane) at 70%: from a round platform at the landing's
western wall a bridge on tall arches goes west to a round gate with things on chains in it. Behind it lies a small lawn; a curved path climbs round it, and
stairs go up from it to two paved terraces and on to the lighthouse's own lawn.

In SR2 all of it runs 38 degrees askew. Here the gate, the lawn and the terraces stay where SR2 has them, but square to the grid; the bridge runs due west
and is shorter (13 blocks between the platform and the steps instead of 20), and leaves the landing at its paved terrace instead of the lawn's south-west.
Feet: the bridge 145, behind the gate 147, the lawn 148, the terraces 151 and 153, the top of the last stairs 156.
Run from the root of the repo, after dream_lighthouse_landing_70.py: python -I scripts/sr2/dream_lighthouse_lane_70.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, COPPER, ROCK, LILAC, COBALT, FULL, add, box, span, disc, far, bearing, lay, parts, spot

NAME = 'dream_lighthouse_lane'
CORNER, BAND, SLAB = L + 'sky_round_corner', COPPER + '_round_corner', SMOOTH + '_slab[type=bottom]'
STAIR = SMOOTH + '_stairs[facing=%s,half=%s,shape=straight,waterlogged=false]'
FEET, HIGH = 145, 147                                                                  # on the bridge, behind the gate
START, R = (-371, -123), 5.6                                                           # the round platform: its middle cell
Z = -123                                                                               # the bridge's middle row; it is nine wide
LEGS, HOLES, BASE = ((-380, -378), (-392, -390)), ((-373, 'e'), (-385, 'both'), (-397, 'w')), 90       # by x; the arches' middles
GATE, RING = (-392, -390), (148, 5.9, 4.2)                                             # by x; the middle's height, outer and inner radius
SQUARE = ((-399, -393), (-127, -119))                                                  # behind the gate
LAWN, C, PATH = 148, (-400.5, -137.5), (9.9, 14.4)                                     # the lawn; the path round it
TURN = (54, -45, -82)                                                                  # the path: its foot, where it is up, its end (0 east, 90 south)
LOWER, UPPER = ((-408, -398), (-149, -139)), ((-421, -411), (-146, -136))              # the terraces
LOW, TOP, END = 151, 153, 156                                                          # their feet, the last stairs' top


def under(d, r):
    """how high an arch with 22.5 degree straight sides is `d` blocks from its foot, r its radius"""
    t = np.radians(np.arange(0, 91, 22.5))
    return float(np.interp(d, r * (1 - np.cos(t)), r * np.sin(t)))


def moved():
    """what SR2 has on its bridge goes to this one: turned by 38 degrees about the gate, and closer together"""
    a, b = np.array((.788, .616)), np.array((.616, -.788))
    for p in kit.PARTS:
        mid = [(p['lo'][k] + p['hi'][k]) / 2 for k in (0, 2)]
        v = np.array(mid) - (-389.8, -123.7)
        along, across = v @ a, v @ b
        if along < -1 or abs(across) > 7:
            continue
        new = -390.5 + along * (.62 if along > 0 else 1), Z + .5 - across
        x, y, z = p['look']
        p['look'] = [x * a[0] + z * a[1], y, -(x * b[0] + z * b[1])]
        for k, v in ((0, new[0]), (2, new[1])):
            half = (p['hi'][k] - p['lo'][k]) / 2
            p['lo'][k], p['hi'][k] = v - half, v + half
        p['bridge'] = True


# --- the platform, the bridge, the gate ---

def platform():
    c = (START[0] + .5, START[1] + .5)
    kit.platform(START, R, FEET, SMOOTH)
    kit.rounded(disc(c, R), FEET - 2, SMOOTH, CORNER)
    kit.rounded(disc(c, R), FEET - 3, COPPER, BAND)
    for y in (FEET - 4, FEET - 5):
        kit.rounded(disc(c, R - 1.1), y, SMOOTH, CORNER)
    lay(((START[0] + 5, z) for z in span(Z - 2, Z + 2)), (FEET,), SLAB)                # half a step up to the landing


def bridge():
    a, b = Z - 4, Z + 4
    for x in span(HOLES[-1][0], HOLES[0][0]):
        for z in span(a, b):
            side = z in (a, b)
            for y in span(FEET - 4, FEET - 1):
                G.setdefault((x, y, z), COPPER if side and y in (FEET - 4, FEET - 1) or y == FEET - 1 and z in (a + 1, b - 1) else SMOOTH)
        crown, foot = FEET - 5, BASE + 4                         # the arches are as round below as above, as in SR2
        hole = next((h for h, _ in HOLES if abs(x - h) <= 4), None)
        for y in span(BASE, crown):
            if hole is None:
                state = COURSING if foot + 5 < y < crown - 5 else SMOOTH
            elif y >= crown + 1 - 4.5 + under(4.5 - abs(x - hole), 4.5) or y < foot + 4.5 - under(4.5 - abs(x - hole), 4.5):
                state = SMOOTH
            else:
                continue
            for z in span(a + 1, b - 1):
                G.setdefault((x, y, z), state)
    for x in span(GATE[1] + 1, START[0] - 6):                    # the walls, with a post at both ends
        post = x in (GATE[1] + 1, START[0] - 7)
        for z in (a, b):
            G[x, FEET, z] = SMOOTH
            G[x, FEET + 1, z] = SMOOTH if post else SLAB
    for z in (a, b):
        for y in (FEET, FEET + 1):
            G.pop((START[0] - 6, y, z), None)                    # the lamps stand there
    log['bridge'] += 1


def gate():
    y0, r1, r0 = RING
    ring = {(y, z) for y in span(y0 - 6, y0 + 6) for z in span(Z - 6, Z + 6) if r0 < np.hypot(y - y0, z - Z) <= r1}
    hole = {(y, z) for y in span(y0 - 6, y0 + 6) for z in span(Z - 6, Z + 6) if np.hypot(y - y0, z - Z) <= r0}
    for x in span(*GATE):
        for y, z in ring:
            G[x, y, z] = SMOOTH
        for y, z in hole:
            G.pop((x, y, z), None)
            if y < HIGH:
                G[x, y, z] = SMOOTH
            else:
                KEEP.add((x, y, z))
        for y, z in {(y + i, z + k) for y, z in ring for i in (-1, 1) for k in (-1, 1)} - ring - hole:     # its outline: a stair in every corner
            i, k = 1 if y > y0 else -1, 1 if z > Z else -1
            if (y - i, z) in ring and (y, z - k) in ring and (x, y, z) not in G:
                G[x, y, z] = STAIR % ('north' if k > 0 else 'south', 'bottom' if i > 0 else 'top')
    for z in span(Z - 3, Z + 3):                                 # the steps through it
        G[GATE[1] + 1, FEET, z] = STAIR % ('west', 'bottom')
        G[GATE[1], FEET + 1, z] = STAIR % ('west', 'bottom')
        KEEP.update((x, y, z) for x in (GATE[1] + 1, GATE[1] + 2) for y in span(FEET + 1, FEET + 3))
    kit.soffit([(x, y, z) for x in span(*GATE) for y, z in hole if y > y0])
    for x, way in ((GATE[1] + 1, 'east'), (GATE[0] - 1, 'west')):
        kit.ring(9, (x, y0, Z), way, lambda p: p[1] >= HIGH and p not in G, FULL | {None} | {v for v in G.values() if 'stairs' in v})
    log['round gate'] += 1


def chains():
    for k, low, end in ((-3, 149, 'keyhole'), (-1, 150, 'loop'), (1, 150, 'ring'), (3, 149, 'flower')):
        x, z = GATE[0] + 1, Z + k
        for y in span(low, 153):
            if 'stairs' in (G.get((x, y, z)) or ''):
                G[x, y, z] = SMOOTH                              # a chain hangs from a whole block
        kit.strand(x, low + 1, z, 'copper_chain', [f'{L}copper_pendant_{end}[rotation={2 * (k > 0)}]'])


# --- behind the gate ---

def square():
    cells = list(box(SQUARE[0], (0, 0), SQUARE[1]))
    lay([(x, z) for x, _, z in cells], span(HIGH - 4, HIGH - 1), SMOOTH)
    kit.carve([(x, z) for x, _, z in cells], span(HIGH, HIGH + 5))
    for x, _, z in cells:
        if z == SQUARE[1][1] or x == SQUARE[0][0]:
            post = (x, z) in ((SQUARE[0][0], SQUARE[1][1]), (SQUARE[0][0], SQUARE[1][0]))
            G[x, HIGH, z] = SMOOTH
            G[x, HIGH + 1, z] = SMOOTH if post else SLAB
    for x in span(*SQUARE[0]):                                   # half a step up to the lawn
        if x > SQUARE[0][0]:
            G[x, HIGH, SQUARE[1][0]] = SLAB


def path():
    """the curved one: half a block higher every few steps, four blocks thick"""
    tops = {}
    for x, z in disc(C, PATH[1]):
        t = (bearing(x, z, C) + 180) % 360 - 180
        if far(x, z, C) > PATH[0] and TURN[2] <= t <= TURN[0] and not (SQUARE[0][0] <= x <= SQUARE[0][1] and z >= SQUARE[1][0]):
            tops[x, z] = min(2 * LOW, 2 * HIGH + int(np.interp(TURN[0] - t, (0, TURN[0] - TURN[1]), (0, 2 * (LOW - HIGH) + .99))))
    for (x, z), h in tops.items():
        for y in span(h // 2, h // 2 + 5):
            G.pop((x, y, z), None)
        if h % 2:
            G[x, h // 2, z] = SLAB
    for y in span(HIGH - 5, LOW - 1):
        now = {c: G.get((c[0], y, c[1])) for c in tops}
        level = [c for c, h in tops.items() if h // 2 - 5 <= y < h // 2]
        kit.rounded(level, y, SMOOTH, CORNER)
    log['steps of the curved path'] = len(set(tops.values()))


def terraces():
    for (xs, zs), feet in ((LOWER, LOW), (UPPER, TOP)):
        cells = [(x, z) for x in span(*xs) for z in span(*zs)]
        kit.carve(cells, span(feet, feet + 6))
        lay(cells, span(feet - 6, feet - 1), SMOOTH)
        for x, z in cells:                                       # an edge of courses along the foot
            if x in xs or z in zs:
                G[x, feet - 6, z] = COURSING
    def climb(cells, way, feet, rise):
        for k in range(rise):
            for x, z in cells(k):
                for h in span(-4, 5):
                    G.pop((x, feet + k + h, z), None)
                lay([(x, z)], span(feet + k - 4, feet + k - 1), SMOOTH)
                G[x, feet + k, z] = STAIR % (way, 'bottom')
                KEEP.update((x, feet + k + h, z) for h in span(1, 3))
    climb(lambda k: [(x, LOWER[1][1] + 3 - k) for x in span(LOWER[0][0], LOWER[0][1] - 1)], 'north', LAWN, LOW - LAWN)
    climb(lambda k: [(LOWER[0][0] - 1 - k, z) for z in span(UPPER[1][0], LOWER[1][1])], 'west', LOW, TOP - LOW)
    climb(lambda k: [(UPPER[0][0] + 2 - k, z) for z in span(UPPER[1][0], UPPER[1][0] + 7)], 'west', TOP, END - TOP)
    lay([(UPPER[0][0] - 1, z) for z in span(UPPER[1][0], UPPER[1][0] + 7)], span(END - 6, END - 1), SMOOTH)
    log['terraces'] += 2


# --- lamps, plants ---

def fittings():
    def lamp(x, y, z, turn):
        assert not any((x, y + h, z) in G for h in range(3)), ('no room for a lamp', x, y, z)
        for h in range(3):
            G[x, y + h, z] = f'{L}niche_lamp[part={h},rotation={turn}]'
        log['slim lamps'] += 1
    for z in (Z - 4, Z + 4):
        lamp(START[0] - 6, FEET, z, 12)
    lamp(SQUARE[0][0] + 1, HIGH, SQUARE[1][1] - 1, 12)
    lamp(LOWER[0][0] + 5, LOW, LOWER[1][0], 0)
    lamp(UPPER[0][1] - 1, TOP, UPPER[1][1], 8)
    for i, p in enumerate((*((x, FEET + 2, z) for x in (GATE[1] + 1, START[0] - 7) for z in (Z - 4, Z + 4)), (SQUARE[0][0], HIGH + 2, SQUARE[1][1]), (SQUARE[0][0], HIGH + 2, SQUARE[1][0]))):
        kit.pot('round', p, ('dream', 'blue')[i % 2])
    for p, shape in (((LOWER[0][1] - 1, LOW, LOWER[1][0] + 1), 'low'), ((LOWER[0][1] - 1, LOW, LOWER[1][1]), 'low')):
        kit.pot(shape, p, 'pink')


def plants():
    at = lambda p: (int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2])))
    grass = lambda q: G.get(add(q, (0, -1, 0))) == LILAC
    for p in parts('FieldsTree0[12].*'):
        q = spot(at(p), grass, r=4)
        if q:
            kit.cypress(q, int(p['size'][1]) + 1, p['wide'], COBALT)
    for p in parts('fieldsBush0[12].*'):
        q = spot(at(p), grass, r=3)
        log['bushes' if q else 'no place for a bush'] += 1
        if q:
            kit.bush(q, min(2.4, p['wide']), COBALT)
    for q in ((UPPER[0][1] - 2, TOP, UPPER[1][0]), (UPPER[0][1] - 6, TOP, UPPER[1][0])):      # beside the last stairs
        kit.bush(q, 2.4, COBALT)
        log['bushes'] += 1
    kit.boulder('boulder_tall', (UPPER[0][1], TOP, UPPER[1][0] + 1))
    kit.boulder('boulder_group', (LOWER[0][0] + 1, LOW, LOWER[1][0] + 1))
    paved = lambda p: any(xs[0] - 3 <= p['mid'][0] <= xs[1] + 1 and zs[0] <= p['mid'][2] <= zs[1] + 1 for xs, zs in (LOWER, UPPER))
    for p in parts('rockFields0[1-9].*', lambda p: 1.5 < p['wide'] < 5 and not paved(p)):
        kit.boulder('boulder_tall' if p['size'][1] > 2.4 else 'boulder', at(p))
    for p in parts('rockFieldsGrp0[1-4].*', lambda p: p['wide'] > 1.8 and not paved(p)):
        kit.boulder('boulder_group' if p['wide'] > 2.8 else 'pebbles', at(p))
    kit.vines(lambda p: p['size'][1] > 1.6 and (p.get('bridge') or p['mid'][2] < -126))
    for p in box((SQUARE[0][0] + 1, SQUARE[0][1] + 2), (HIGH, HIGH + 4), (SQUARE[1][0] - 3, SQUARE[1][0] + 3)):      # nothing hangs in the way to the lawn
        if any(w in G.get(p, '') for w in ('dream_canopy', 'violet_leaves', 'wisteria')):
            del G[p]
    for p in [p for p, v in G.items() if 'leaves' in v and p not in kit.NEAR and p not in kit.CROWNED and not any(add(p, d) in G for d in kit.SIX)]:
        del G[p]
        log['lone leaves taken away'] += 1


def fields():
    for x, y, z in sorted((x, y, z) for (x, y, z), v in G.items() if v == LILAC and (x, y + 1, z) not in G and (x, y, z) not in kit.NEAR):
        if random.random() < .1 and (x, y + 1, z) not in KEEP:
            G[x, y + 1, z] = 'mcslime:dream_tuft'
            log['tufts'] += 1


# --- all of it, checks, files ---

def build():
    random.seed(26)
    kit.EVERY[0] = True
    kit.measured(NAME)
    kit.beside('dream_lighthouse_landing', lambda x, y, z: x < -350)
    for p in kit.NEAR:
        del G[p]
    G.update(kit.rocks(NAME, [i for i, p in enumerate(kit.PARTS) if not p['mesh'].startswith('cliff')]))
    kit.trim((ROCK, LILAC))
    kit.tidy_grass()
    moved()
    square()
    path()
    terraces()
    platform()
    bridge()
    gate()
    kit.hollow()
    G.update(kit.NEAR)
    chains()
    fittings()
    kit.no_pits(shut=False)
    plants()
    while odd := [p for p in kit.bumps() if p not in kit.NEAR]:
        for p in odd:
            del G[p]
        log['lone stones taken away'] += len(odd)
    kit.no_pits(shut=False)
    fields()


def check():
    kit.stands()
    free = kit.outdoors()
    print('pits', [p for p in kit.check_pits.pits(G) if free(p[1]) and p[1] not in kit.NEAR][:8])
    seen, lost = kit.reach((-362, 146, -120))
    log['places one can walk to'] = len(seen)
    for what, (x, y, z) in {'the round platform': (-371, FEET, -123), 'the bridge': (-384, FEET, -123), 'behind the gate': (-396, HIGH, -123), 'the lawn': (-396, LAWN, -134), "the path's top": (-391, LOW, -148),
                            'the lower terrace': (-402, LOW, -144), 'the upper terrace': (-415, TOP, -141), 'the last stairs': (-422, END, -143)}.items():
        near = [q for q in seen if abs(q[0] - x) < 2 and abs(q[2] - z) < 2 and abs(q[1] - y) <= 1]
        log[f"one can walk to {what}{' and back' if any(q not in lost for q in near) else ''}" if near else f'NO WAY to {what}'] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in kit.NEAR])
    odd = [p for p in kit.bumps() if p not in kit.NEAR]
    print('single blocks that stick out', len(odd), odd[:20])


def lists():
    mid = lambda p: tuple(round((a + b) / 2, 1) for a, b in zip(p['lo'], p['hi']))
    node = lambda key: sorted({mid(p) for p in kit.PARTS if key in p['path']})
    return {
        'sr2_cell': 'zoneLabyrinthDreamland_B/cellSkyBridges_LighthouseLane',
        'build_note': 'scripts/sr2/dream_lighthouse_lane_70.py。橋 145，圓門後 147，草地 148，兩座鋪石平台 151 和 153，最後的樓梯頂 156。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。先放燈塔降落台（第 22 棟），再放這一棟。',
        'joints': {'東': '圓台接降落台鋪石平台西牆的缺口（x -365，z -125..-121）。', '西': '樓梯頂 x -422、z -146..-139、腳高 156，接失落燈塔（第 27 棟）的草地；平台南半邊腳高 153，直接走到燈塔的低台。'},
        'mechs': [],
        'not_built': {'史萊姆生成點': node('/nodeSlime'), '粗樹根 labyTree_Branch01': sorted({mid(p) for p in kit.PARTS if 'labyTree_Branch01' in p['mesh']})},
        'decor': {'改過的': ['SR2 整條步道斜 38 度；這裡全部轉正，圓門、草地、平台留在 SR2 的位置，橋改成正東西向。', '橋因此短了大約三分之一，從降落台的鋪石平台出發，不是草地西南角。', '圓門裡的吊飾 SR2 有五串，這裡四串。', '平台地上的圓形銅飾沒有做（要新方塊）。']}}


def main():
    build()
    check()
    print({k: v for k, v in log.items() if v})
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
