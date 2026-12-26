"""The two sky bridges at 70% (SR2 cellHub_LowerBridge and cellHub_MainBridge), laid at the places of SR2's own meshes.

The converter's raw shell (sr2_building.py, build_opts in the two _mechs.json) makes a bridge 4 cells wide to walk on, full of
odd copper and brick, and its deck a block lower than the round floor in its middle. So only the places of the ivy are taken
from it. All else is laid here:

  1 decks     floor, copper along both sides, beam, pillars; the main bridge's round floor, its column and its statue pillar;
              SR2's copper relief in that floor is two of the mod's brass rings (the user: round floor patterns from them)
  2 rails     the stones along the edges, two thick, never one cell alone
  3 stairs    the quarter turn from the lower bridge down to Tower D's walk, half a block a step
  4 fittings  bushes, pots, lamps, rocks, ivy
  5 arches    bridge_arch_model.py

What Towers A and C have already stays theirs. The Sloomber statue is not in the file (main_bridge_mechs.json).

Run from the root of the repo: python -I scripts/sr2/sky_bridges_70.py <folder with lower/raw.nbt and main/raw.nbt>
     --tower-a=<nbt> --tower-c=<nbt> [--out=<folder>] [--dry] [--sides=0|22.5|45] [--models=<folder>]
     --dry: no models written; --sides: for samples, degrees from one straight side of an arch to the next (22.5; 0: round); --models: the models go there
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import sr2_building, check_building
import bridge_arch_model as arches
import tower_a_70 as kit
from tower_a_70 import G, log, add, L, FLAT

SIZE = {'lower_bridge': (41, 33, 21), 'main_bridge': (23, 66, 55)}
RAW = {'lower_bridge': ('lower/raw.nbt', (13, 93, 6)), 'main_bridge': ('main/raw.nbt', (51, 76, 17))}
OUT = 'src/main/resources/data/mcslime/structure/sr2_bld'
SMOOTH, PAVING, COPPER = L + 'sky_smooth', L + 'sky_paving', L + 'sky_copper_band'
DRUM = (63.5, 48.0)                 # middle of the main bridge's round floor
SHAFT = (63.5, 48.5)                # of the column under it
STATUE = (63, 48)                   # the corner the statue's pillar stands round
# how high the tops of SR2's stones stand over its floor along the edges, cell by cell from the first one named (level_tops.Tops)
EDGES = {
    ('left', 19): (2.8, 1.1, 1.1, .6, .9, .9, 1.3, 2, 2.5, 2.6, 2.6, 1.5, .1, 2.6, 2.6, 2.5, 2.1, 2.8, 2, 1.6, 1.6, 1.6, 1.6, 2.5, 0, 2.5, 2.5, 1.7, 1.2, .9, 1.4, 2.5, 2.5, 2.6, 1.5, 0),
    ('right', 19): (2.6, 2.6, 2.5, 2.5, 1, 1, 1, 1.8, 1.8, .8, 1.3, .1, .1, 2.4, .7, 1.5, .3, 1.2, 1.2, 1.2, 1.9, 2.4, 2.5, 2.5, .1, 2.4, 2.5, 1.1, 1.1, 1),
    ('west', 19): (0, 0, 1.6, 1.6, 2.5, 2.5, 2.4, 1.9, 1, 1, 1.1, 0, 0, 2.1, 1.9, 1.6, 1.6, 1, 1),
    ('west', 58): (2.5, 2.5, 2.4, 1.4, 0, 0, .8, 1.5, 2.1, 1.8, 1.8, 1.4, 2.4, 2.5, 2.5, 2.5),
    ('east', 19): (0, 1.1, 1.4, 1.4, 1.4, 1.8, 1, 1.3, 1.2, 1.2, 2.1, 0, 0, 2.5, 2.5, 2.4, 1.9, 1.2, 1),
    ('east', 58): (1.1, 1.1, 1.1, 2.2, 0, 1.9, 2.4, 2.5, 2.5, 1.6, 2.1, 1, 1.4, 1.4, 1.4, 1.4)}
ROUND_EDGE = (1, 1.4, .3, 1.1, .9, 1, 1, 1.3, 2.2, 2.2, 2, 1.7, .9, .9, .8, .9, .4, 1, 1, .5, .9, 2.3, 1.8, .7)     # every 15 degrees from east over south


def fill(xs, ys, zs, block):
    for x in xs:
        for y in ys:
            for z in zs:
                G[x, y, z] = block


def span(a, b):
    return range(a, b + 1)


def steps(heights):
    """whole blocks, one to three, and no cell that stands alone, higher or lower"""
    h = [min(3, max(1, int(v + .5))) for v in heights]
    for _ in range(4):
        for i in range(len(h)):
            near = [h[j] for j in (i - 1, i + 1) if 0 <= j < len(h)]
            if near and h[i] not in near:
                h[i] = min(near, key=lambda v: (abs(v - h[i]), v))
    return h


def rail(side, first, runs, cells, floor):
    """the stones on one edge, `cells` across, in runs with the gates between them"""
    for run in runs:
        for a, h in zip(run, steps([EDGES[side, first][a - first] for a in run])):
            for c in cells:
                x, z = (a, c) if side in ('left', 'right') else (c, a)
                fill((x,), span(floor + 1, floor + h), (z,), SMOOTH)


def disc(middle, reach, y, block, edge=None):
    """a round of whole cells; its outermost ones of another block"""
    cells = {(x, z) for x in range(int(middle[0]) - 13, int(middle[0]) + 14) for z in range(int(middle[1]) - 13, int(middle[1]) + 14)
             if np.hypot(x + .5 - middle[0], z + .5 - middle[1]) <= reach}
    for x, z in cells:
        G[x, y, z] = edge if edge and any((x + a, z + b) not in cells for a, b in FLAT) else block
    return cells


def floor_ring(d, middle):
    """one of the mod's round brass frames lying on the floor, d (odd) across (LabyrinthBrassRingBlock.cells, facing up)"""
    width, m, n = {11: 10, 15: 12}[d], d // 2, 0
    for cy in range(d):
        for cx in range(d):
            if any((16 * d - 2 * width) ** 2 <= (2 * (cx * 16 + u) + 1 - 16 * d) ** 2 + (2 * (cy * 16 + v) + 1 - 16 * d) ** 2 < (16 * d) ** 2
                   for u in range(16) for v in range(16)):
                q = middle[0] + m - cx, middle[1], middle[2] + cy - m
                assert q not in G, ('ring', d, q)
                G[q] = f'{L}brass_ring_d{d}[cell={n},facing=up]'
                n += 1


def small_round(middle, size, y, block, slab=''):
    """2 x 2 or 4 x 4 cells round a corner of the grid, truly round (LabyrinthRoundCornerBlock)"""
    x0, z0 = middle
    turns = {'north': ((0, -1), (1, 0)), 'east': ((1, 0), (0, 1)), 'south': ((0, 1), (-1, 0)), 'west': ((-1, 0), (0, -1))}
    for facing, (f, c) in turns.items():
        first = (x0 if f[0] + c[0] > 0 else x0 - 1, z0 if f[1] + c[1] > 0 else z0 - 1)
        for part in range((size // 2) ** 2):
            a, b = part & 1, part >> 1
            q = (first[0] + f[0] * a + c[0] * b, y, first[1] + f[1] * a + c[1] * b)
            G[q] = f"{block}{'_wide' if size == 4 else ''}_round_corner{slab}[facing={facing}{f',part={part}' if size == 4 else ''}]"


# --- the lower bridge ---

GATE_X = (20, 21), (30, 31), (43, 44)


def lower_bridge():
    deck = span(19, 54)
    fill(deck, (99,), span(7, 16), SMOOTH)
    fill(deck, (99,), span(9, 14), PAVING)
    fill(deck, (99,), (7, 16), COPPER)
    fill(deck, (98,), span(7, 16), SMOOTH)
    fill(deck, (97,), span(8, 15), SMOOTH)
    for x, low in ((19, 77), (29, 77), (39, 88), (49, 88)):          # SR2's middles 20.1, 29.8, 39.5, 49.2: even here
        for z in (8, 14):
            fill((x, x + 1), span(low, 96), (z, z + 1), SMOOTH)
    rail('left', 19, (span(19, 19), span(22, 29), span(32, 42), span(45, 54)), (7, 8), 99)
    rail('right', 19, (span(19, 19), span(22, 29), span(32, 42), span(45, 48)), (15, 16), 99)
    for g in GATE_X:                                                # the gates' feet
        fill(g, span(100, 102), (7, 8, 9), SMOOTH)
        fill(g, span(100, 102), (14, 15, 16), SMOOTH)
    for z in span(10, 13):                                          # up to Tower C's floor, a block higher
        G[20, 100, z] = L + 'sky_paving_slab[type=bottom]'
    stairs()
    bushes(((42, 100.6, 14.2), (2.1, 1.5, 1.4)), ((23.2, 100.6, 14.2), (1.9, 1.6, 1.4)), ((41.5, 100.6, 9.3), (1.9, 1.4, .9)))
    for shape, plant, q in (('low', 'blue', (32.6, 100, 9.7)), ('round', 'pink', (33.6, 100, 9.4)), ('round', 'dream', (24.6, 100, 9.4)), ('tall', 'pink', (25.4, 100, 9.4)),
                            ('low', 'pink', (45.6, 100, 10.4)), ('tall', 'blue', (45.6, 100, 9.5))):
        pot(shape, plant, q)
    for q, way in (((31, 103, 9), 'south'), ((43, 103, 9), 'south'), ((22, 101, 9), 'east')):      # SR2's labyLamp01, against the gates
        G[q] = f'{L}capsule_lamp[facing={way}]'
    rocks(('boulder', (51, 100, 9)), ('boulder_group', (34, 100, 13)), ('boulder_group', (38, 100, 9)), ('boulder_group', (46, 100, 9)), ('boulder', (53, 100, 11)),
          ('pebbles', (27, 100, 10)), ('pebbles', (33, 100, 12)), ('pebbles', (45, 100, 11)), ('pebbles', (47, 100, 14)), ('pebbles', (24, 100, 12)), ('pebbles', (49, 100, 11)))


def stairs():
    """labyStairsSpiral_r1_90: ten steps round (59.2, 15.4), from the deck's south side down to 95.5; Tower D's walk is at 95"""
    for x in range(48, 60):
        for z in range(16, 27):
            dx, dz = 59.3 - (x + .5), z + .5 - 15.4
            r, turn = np.hypot(dx, dz), np.degrees(np.arctan2(dz, dx))
            if not 4.3 <= r <= 9.7 or dx < 0 or (z == 16 and x < 55):
                continue
            step = min(9, int(turn // 9))
            y = 99 - step // 2
            if step % 2:                                            # a half step: a slab on the stone of the next one
                G[x, y, z] = L + 'sky_smooth_slab[type=bottom]'
                G[x, y - 1, z] = SMOOTH
            else:
                G[x, y, z] = SMOOTH


# --- the main bridge ---

def main_bridge():
    stand = disc(DRUM, 11.2, 109, SMOOTH)                           # the round floor
    disc(DRUM, 11.2, 110, SMOOTH, COPPER)
    disc(DRUM, 9.1, 110, PAVING)
    for d in (15, 11):                                              # SR2's round relief, 15 across
        floor_ring(d, (63, 111, 48))
    for y in (107, 108):
        disc(DRUM, 10.6, y, SMOOTH)
    for y in span(77, 106):                                         # the column under it, 13, 9 and 7 wide
        big = y <= 87
        disc(SHAFT, 6.6 if big else 4.6 if y <= 96 or y == 106 else 3.6, y, SMOOTH, COPPER if y in (85, 87, 96, 106) else None)
    for zs in (span(19, 38), span(57, 72)):                         # the straight decks
        for z in zs:
            for x in span(59, 67):
                if (x, z) in stand:
                    if 61 <= x <= 65:
                        G[x, 110, z] = PAVING
                    continue
                G[x, 110, z] = COPPER if x in (59, 67) else PAVING if 61 <= x <= 65 else SMOOTH
                G[x, 109, z] = SMOOTH
                if 60 <= x <= 66:
                    G[x, 108, z] = SMOOTH
    for z in (24, 35, 60, 71):                                      # SR2's middles 24.5, 35.3, 60.7, 71.6
        for x in (60, 65):
            fill((x, x + 1), span(72 if (x, z) == (65, 60) else 85, 107), (z, z + 1), SMOOTH)
    for z in (37, 58, 59):                                          # between a pillar and the round floor
        fill((60, 61, 65, 66), (107,), (z,), SMOOTH)
    for side, cells in (('west', (59, 60)), ('east', (66, 67))):
        rail(side, 19, (span(19, 29), span(32, 37)), cells, 110)
        rail(side, 58, (span(58, 61), span(64, 73)), cells, 110)
    for x in (60, 66):                                              # the feet of the bronze arch round Tower D's door come down to the deck here;
        for y, z in ((y, z) for z in (20, 21) for y in span(111, 113)):   # as in SR2 the stones beside them are one thick, or they would hide them
            assert G.pop((x, y, z), SMOOTH) == SMOOTH
    for x, z in stand:                                              # round the round floor
        dx, dz = x + .5 - DRUM[0], z + .5 - DRUM[1]
        if np.hypot(dx, dz) > 9.3 and not 61 <= x <= 65:
            fill((x,), span(111, 110 + max(1, int(ROUND_EDGE[int(np.degrees(np.arctan2(dz, dx)) % 360 // 15)] + .5))), (z,), SMOOTH)
    fill((59, 60, 61), span(111, 113), (30, 31), SMOOTH)            # the gates' feet
    fill((66, 67), span(111, 113), (30, 31), SMOOTH)
    fill((59, 60), span(111, 113), (62, 63), SMOOTH)
    fill((65, 66, 67), span(111, 113), (62, 63), SMOOTH)
    for x in span(61, 65):                                          # up to Tower A's sill, a block higher
        G[x, 111, 71] = L + 'sky_paving_slab[type=bottom]'
    G[65, 111, 72] = SMOOTH
    statue_pillar()
    bushes(((55.8, 111.4, 53.0), (2.1, 1.7, 1.8)), ((60.6, 111.2, 49.6), (1.4, 1.3, 1.6)), ((65.8, 111.2, 45.6), (1.6, 1.3, 1.5)))
    rocks(('boulder_group', (61, 137, 49)), ('pebbles', (61, 111, 23)), ('pebbles', (61, 111, 36)), ('pebbles', (65, 111, 33)), ('pebbles', (65, 111, 59)),
          ('pebbles', (55, 111, 45)), ('pebbles', (71, 111, 52)), ('pebbles', (62, 111, 67)), ('pebbles', (64, 137, 50)))
    for x, z in ((58, 41), (69, 43), (59, 55)):                     # SR2's objFieldsFlowers
        if kit.free((x, 111, z)):
            G[x, 111, z] = 'mcslime:ev_amber_tuft'


def statue_pillar():
    """SR2's round pillar with the Sloomber statue: labyPillar_Base01 and 05, labyrinthPillar01, Base04, Base02, labyPlatform_02"""
    x, z = STATUE
    small_round(STATUE, 4, 111, COPPER)
    small_round(STATUE, 4, 112, COPPER, '_slab')
    for y in span(112, 133):
        small_round(STATUE, 2, y, COPPER if y in (112, 113, 118, 119, 129, 130, 133) else L + 'sky')
    for y in (134, 135):
        small_round(STATUE, 4, y, COPPER)
    edge = {p for p in disc(STATUE, 4.1, 136, SMOOTH, COPPER) if G[p[0], 136, p[1]] == COPPER}
    for z, low in zip(range(STATUE[1] - 2, STATUE[1] + 2), (133, 130, 131, 134)):      # SR2's ivy hangs from its west edge
        x = min(x for x, w in edge if w == z) - 1
        for y in span(low, 136):
            G[x, y, z] = 'minecraft:vine[east=true,north=false,south=false,up=false,west=false]'


# --- fittings ---

def bushes(*places):
    for (x0, y0, z0), (rx, ry, rz) in places:
        for y in range(int(y0) - 2, int(y0 + ry) + 1):
            for x in range(int(x0 - rx) - 1, int(x0 + rx) + 2):
                for z in range(int(z0 - rz) - 1, int(z0 + rz) + 2):
                    q = (x, y, z)
                    if ((x + .5 - x0) / rx) ** 2 + ((y + .5 - y0) / ry) ** 2 + ((z + .5 - z0) / rz) ** 2 <= 1 and q not in G and add(q, (0, -1, 0)) in G \
                            and 'brass_ring' not in G[add(q, (0, -1, 0))]:
                        G[q] = L + 'cobalt_leaves'
                        log['leaves'] += 1


def pot(shape, plant, q):
    c = kit.nearest(q, lambda c: kit.free(c) and c[1] == q[1], 2)
    if c:
        G[c] = f'{L}pot_{shape}[plant={plant}]'
    log['pots' if c else 'no place for a pot'] += 1


def rocks(*places):
    for kind, (x, y, z) in places:
        w, d, h = {'boulder': (2, 2, 2), 'boulder_group': (2, 2, 1), 'pebbles': (1, 1, 1)}[kind]
        cells = [(x + i, y + k, z + j) for k in range(h) for j in range(d) for i in range(w)]
        if any(q in G for q in cells) or any(not kit.full((q[0], y - 1, q[2])) for q in cells):
            log[f'no place for {kind} {x, y, z}'] += 1
            continue
        for part, q in enumerate(cells):
            G[q] = f'{L}violet_{kind}' + (f'[facing=north,part={part}]' if kind != 'pebbles' else '')
        log[kind] += 1


def ivy(raw):
    """The raw shell's ivy, on the nearest stone it can hang on."""
    ways = {'east': (1, 0), 'west': (-1, 0), 'north': (0, -1), 'south': (0, 1)}
    solid = lambda q: q in G and G[q].split('[')[0] in (SMOOTH, PAVING, COPPER)
    for p in sorted((p for p, v in raw.items() if ':vine' in v), key=lambda p: (-p[1], p)):
        for d in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            q = (p[0] + d[0], p[1], p[2] + d[1])
            if q in G:
                continue
            above = G.get((q[0], q[1] + 1, q[2]), '')
            on = [w for w, (a, b) in ways.items() if solid((q[0] + a, q[1], q[2] + b)) or f'{w}=true' in above]
            if on:
                G[q] = 'minecraft:vine[' + ','.join(f'{w}={"true" if w in on else "false"}' for w in ('east', 'north', 'south', 'up', 'west')) + ']'
                log['ivy'] += 1
                break
    for p in [p for p, v in G.items() if ':vine' in v]:             # no single leaf
        if not any(':vine' in G.get(add(p, d), '') for d in ((0, 1, 0), (0, -1, 0), (1, 0, 0), (-1, 0, 0), (0, 0, 1), (0, 0, -1))):
            del G[p]
            log['single ivy'] += 1


# --- all ---

def load(path, origin):
    _, P, k, pal, _ = check_building.load(path)
    return {tuple(p): pal[i] for p, i in zip((P + np.array(origin)).tolist(), k.tolist())}


def theirs(name, others):
    for tower, T in others.items():
        for p in [p for p in G if p in T]:
            assert arches.NAME not in G[p], ('an arch where a tower stands', name, p, T[p])
            del G[p]
            log[f"{tower}'s own"] += 1


def main():
    args = [a for a in sys.argv[1:] if not a.startswith('--')]
    opt = dict(a[2:].split('=', 1) for a in sys.argv[1:] if '=' in a and a.startswith('--'))
    if len(args) != 1 or not {'tower-a', 'tower-c'} <= set(opt):
        sys.exit(__doc__)
    towers = {'tower a': load(opt['tower-a'], (31, 76, 66)), 'tower c': load(opt['tower-c'], (-51, 59, -16))}
    arches.SIDES = float(opt.get('sides', arches.SIDES))
    arches.ROOT = opt.get('models', arches.ROOT)
    done = {}
    for name, lay in (('lower_bridge', lower_bridge), ('main_bridge', main_bridge)):
        G.clear()
        log.clear()
        random.seed(7)
        path, origin = RAW[name]
        raw = load(os.path.join(args[0], path), origin)
        lay()
        ivy(raw)
        done[name] = dict(G), dict(log)
    local = {b: {tuple(p[i] - arches.ORIGIN[b][i] for i in range(3)): v for p, v in cells.items()} for b, (cells, _) in done.items()}
    parts = arches.build(local)
    print(len(parts), 'parts')
    if '--dry' not in sys.argv:
        arches.write(parts)
    for name in done:
        G.clear()
        log.clear()
        log.update(done[name][1])
        o = arches.ORIGIN[name]
        G.update({tuple(p[i] + o[i] for i in range(3)): v for p, v in local[name].items()})
        theirs(name, towers)
        kit.held_vines()
        outside = [p for p in G if any(not 0 <= p[i] - o[i] < SIZE[name][i] for i in range(3))]
        assert not outside, ('outside the box', name, outside[:5])
        out = os.path.join(opt.get('out', OUT), name + '.nbt')
        sr2_building.write_structure(np.zeros(SIZE[name], np.int64), out, extra={tuple(p[i] - o[i] for i in range(3)): v for p, v in G.items()})
        print(name, len(G), 'blocks', dict(log))


if __name__ == '__main__':
    main()
