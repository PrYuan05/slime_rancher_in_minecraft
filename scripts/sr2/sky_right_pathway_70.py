"""The Impossible Sky's right pathway (SR2 zoneLabyrinthHub_C/cellHub_RightPathway) at 70%: two curved bridges that meet at a round platform. One
comes from the lower courtyard A in the north-west, the other breaks off behind a round gate in the south, where only its two copper edges
still reach Tower A. In the platform lies a ring of copper grates with lava under it. In the east the bridge of the lava exit goes on.

Colours as in the user's recording (play4, seg_007, 2:46 to 2:50): teal grass over the bridges, orange flowers, pale stones, dark purple rock.

Run from the root of the repo: python -I scripts/sr2/sky_right_pathway_70.py
"""
import json
import os
import random
import re
import subprocess
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage

import check_building
import dream_kit as kit
import sky_lava_exit_70 as island
from dream_kit import G, KEEP, NEAR, LOG_ as log, L, SMOOTH, COPPER, MOSS, ROCK, FULL, FLAT, add, box, span, disc, far, bearing, lay, parts

NAME = 'sky_right_pathway'
FEET = 87
MID, IN, OUT = (64, 56.5), 21.8, 28.8                            # the two bridges are pieces of one ring
NORTH, SOUTH, RAILS = (272, 360), (0, 60), (59, 93)              # bearings: the bridges, the copper edges without a bridge
ROUND, ROUND_R = island.HUB, island.HUB_R                        # the round platform
GRATE = (2.6, 4.5)                                               # the ring of grates, a ring of stone round it
GATE, GATE_AT = ((30, 31), (100, 107), (7, 16)), (49, -13, 64)   # the lower bridge's round gate, the same size in SR2, and where it goes
LAVA = 'minecraft:lava[level=0]'
STONE, SLAB = island.STONE, SMOOTH + '_slab[type=bottom]'
COURTYARD = 'origin/claude/lower-courtyard-a'                    # the maze's branch, until it is merged


def between(x, z, ways, inner=0):
    return IN + inner <= far(x, z, MID) <= OUT - inner and any(a <= bearing(x, z, MID) % 360 <= b for a, b in ways)


def joins(x, z):
    """the floor goes on over the platform's edge where a bridge comes in"""
    return between(x, z, (NORTH, SOUTH), 1) or island.on_bridge(x, z, 1)


def beside():
    room = lambda x, y, z: 60 <= x <= 112 and 68 <= y <= 104 and 20 <= z <= 90
    for name in ('tower_a', 'tower_d', 'main_bridge', 'sky_lava_exit'):
        kit.beside(name, room)
    path = f'{kit.BLD}/lower_courtyard_a'
    if not os.path.exists(path + '.nbt'):
        away = tempfile.mkdtemp()
        for end in ('.nbt', '_mechs.json'):
            with open(f'{away}/yard{end}', 'wb') as f:
                f.write(subprocess.run(['git', 'show', f'{COURTYARD}:{path}{end}'], capture_output=True, check=True).stdout)
        path = away + '/yard'
    _, P, kind, palette, _ = check_building.load(path + '.nbt')
    P = P + json.load(open(path + '_mechs.json', encoding='utf-8'))['origin_mod_y100']
    for p, k in zip(P.tolist(), kind.tolist()):
        if room(*p):
            NEAR.setdefault(tuple(p), palette[k])
    G.update(NEAR)


def hills():
    """three rocks beside the platform, round below, not cut off"""
    high = kit.rocks(NAME)
    low = min(y for _, y, _ in high)
    for i in range(4):
        for x, z in [(x, z) for x, y, z in high if y == low + i]:
            if any((x + a, low + i, z + b) not in high for a in range(-3 + i, 4 - i) for b in range(-3 + i, 4 - i) if np.hypot(a, b) <= 3.4 - i):
                high[x, low + i, z] = None
    G.update({p: v for p, v in high.items() if v})
    kit.trim((ROCK, MOSS))


def mound():
    """the low rock with grass on it in the gate (rockFields01), too flat for kit.rocks"""
    p, = parts('rockFields01')
    for y, r in ((FEET, p['wide'] / 2), (FEET + 1, p['wide'] / 4)):
        for x, z in disc((p['mid'][0], p['mid'][2]), r):
            if (x, z) in floor | edge and (x, z) not in stands and G.get((x, y - 1, z)) in FULL:
                G[x, y, z] = MOSS


def bridges():
    hub = set(disc(ROUND, ROUND_R))
    for x in span(60, 96):
        for z in span(24, 88):
            if (x, z) in hub or not between(x, z, (NORTH, SOUTH)):
                continue
            rim = not between(x, z, (NORTH, SOUTH, RAILS), 1)
            kit.carve([(x, z)], span(FEET - 3, FEET + (5 if not rim else 0)))
            lay([(x, z)], (FEET - 3, FEET - 2), SMOOTH)
            G[x, FEET - 1, z] = COPPER if rim else MOSS
            (edge if rim else floor).add((x, z))
    for x in span(60, 82):                                       # where the bridge fell its copper edges still hang
        for z in span(68, 88):
            r, t = far(x, z, MID), bearing(x, z, MID)
            if RAILS[0] <= t <= RAILS[1] and (IN <= r < IN + 1.3 or OUT - 1.3 < r <= OUT) and (x, z) not in floor | edge:
                G.setdefault((x, FEET - 1, z), COPPER)
                rails.add((x, z))


def platform():
    cells = disc(ROUND, ROUND_R)
    kit.carve(cells, span(FEET - 12, FEET + 5))
    for y in span(FEET - 12, FEET - 1):
        band = y == FEET - 1
        kit.rounded(cells, y, COPPER if band else SMOOTH, (COPPER if band else L + 'sky') + '_round_corner')
    for c in cells:
        r = far(*c, ROUND)
        if r < ROUND_R - 1 or joins(*c):
            G[c[0], FEET - 1, c[1]] = SMOOTH if r <= GRATE[1] + 1 else MOSS
            (paved if r <= GRATE[1] + 1 else floor).add(c)
        else:
            edge.add(c)


def grates():
    """copper grates over a round channel of lava, which stone shuts in on all sides"""
    ring = [c for c in disc(ROUND, GRATE[1]) if far(*c, ROUND) > GRATE[0]]
    lay(disc(ROUND, GRATE[1] + 2.2), span(FEET - 4, FEET - 2), SMOOTH)
    ways = {'down': (0, -1, 0), 'east': (1, 0, 0), 'north': (0, 0, -1), 'south': (0, 0, 1), 'up': (0, 1, 0), 'west': (-1, 0, 0)}
    for x, z in ring:
        G[x, FEET - 2, z] = LAVA
        G[x, FEET - 1, z] = L + 'sky_copper_grate[' + ','.join(f"{w}={'true' if d[1] == 0 and (x + d[0], z + d[2]) in ring else 'false'}" for w, d in ways.items()) + ']'
    for x, z in ring:
        for d in kit.SIX:
            q = add((x, FEET - 2, z), d)
            assert G[q] in FULL or G[q] == LAVA or 'grate' in G[q], ('the lava would run out', q, G.get(q))
    log['grates over lava'] = len(ring)


def gate():
    _, P, kind, palette, _ = check_building.load(f'{kit.BLD}/lower_bridge.nbt')
    P = P + json.load(open(f'{kit.BLD}/lower_bridge_mechs.json', encoding='utf-8'))['origin_mod_y100']
    for p, k in zip(P.tolist(), kind.tolist()):
        if all(a <= v <= b for v, (a, b) in zip(p, GATE)) and re.search('bridge_arch|sky_smooth$', palette[k]):
            q = add(p, GATE_AT)
            G[q] = palette[k]
            foot = q[0], FEET - 1, q[2]
            if q[1] == FEET and (foot not in G or G[foot] == MOSS):
                lay([(q[0], q[2])], span(FEET - 3, FEET - 1), SMOOTH)
            stands.add((q[0], q[2]))
    log['round gate'] += 1


def walls():
    """ruinBlockPile and ruinBlock04: what is left of the low walls along the edges, a block high; two where SR2's stones lie on one another"""
    rim = edge | {(x, z) for x, y, z in NEAR if y == FEET - 1 and 97 <= x <= 101 and island.on_bridge(x, z) and not island.on_bridge(x, z, 1)}
    near = lambda x, z: min(rim, key=lambda c: (c[0] + .5 - x) ** 2 + (c[1] + .5 - z) ** 2)
    low, high = set(), set()
    for p in parts('ruinBlockPile0[34]'):
        a, b = p['look'][0], p['look'][2]
        (x0, _, z0), (x1, _, z1) = p['lo'], p['hi']
        way = max(((a, b), (-b, a)), key=lambda d: abs(d[0]) * (x1 - x0) + abs(d[1]) * (z1 - z0))
        for t in np.linspace(-1.8, 1.8, 24):
            c = near(p['mid'][0] + way[0] * t, p['mid'][2] + way[1] * t)
            if np.hypot(c[0] + .5 - p['mid'][0] - way[0] * t, c[1] + .5 - p['mid'][2] - way[1] * t) < 2.2:
                low.add(c)
                if '04' in p['mesh'] and abs(t) < 1.3:
                    high.add(c)
    low -= stands
    for _ in range(2):                                           # no gaps of one block, no single blocks
        low |= {c for c in rim - stands if sum((c[0] + a, c[1] + b) in low for a, b in FLAT) >= 2}
    beside_ = lambda c, s: [(c[0] + a, c[1] + b) for a in (-1, 0, 1) for b in (-1, 0, 1) if (a or b) and (c[0] + a, c[1] + b) in s]
    low = {c for c in low if beside_(c, low)}
    for x, z in sorted(low):                                     # no blocks that touch only with a corner
        for a, b in ((1, 1), (1, -1)):
            two = [(x + a, z), (x, z + b)]
            if (x + a, z + b) in low and not low & set(two):
                low |= set([c for c in two if c in floor | edge and c not in stands and G.get((c[0], FEET - 1, c[1])) in (MOSS, COPPER)][:1])
    for c in low:
        p = c[0], FEET, c[1]
        if G.get(p) is None:
            G[p] = SMOOTH if len(beside_(c, low)) > 1 or beside_(c, stands) else SLAB
    for c in high & low:
        if G.get((c[0], FEET, c[1])) == SMOOTH and beside_(c, high):
            G.setdefault((c[0], FEET + 1, c[1]), SLAB)
    log['blocks of low wall'] = len(low)


def planters():
    """ruinPlanter01_empty: a ring of stone level with the grass, a tree in the middle"""
    for p in parts('ruinPlanter01_empty'):
        mid = np.floor(p['mid'][0]) + .5, np.floor(p['mid'][2]) + .5
        for c in disc(mid, 2.5):
            if far(*c, mid) > 1.6 and c in floor and c not in edge:
                G[c[0], FEET - 1, c[1]] = SMOOTH
        x, z = int(mid[0]), int(mid[1])
        kit.cypress((x, FEET, z), 7, 3.1)
        for c in disc(mid, 3):                                   # one can walk below the leaves, the tree would stop up the bridge
            G.pop((c[0], FEET + 1, c[1]), None)
        G[x, FEET + 1, z] = G[x, FEET, z]


def plants():
    for p in parts('decoFieldsVines(01|07)'):
        kit.drape('ivy', int(np.floor(p['mid'][0])), int(round(p['hi'][1])) + 1, int(np.floor(p['mid'][2])), max(2, round(p['size'][1])), 2)
    chance = random.Random(5)
    for x, y, z in sorted(p for p, v in G.items() if v == MOSS and p not in NEAR and add(p, (0, 1, 0)) not in G):
        n, v = np.sin(x * .7 + 1.2 * np.sin(z * .4)) + np.sin(z * .63), chance.random()
        if v < (.2 if n > .5 else .02):
            G[x, y + 1, z] = L + 'amber_poppy'
            log['orange flowers'] += 1
        elif v < .5:
            G[x, y + 1, z] = 'mcslime:ember_teal_tuft'
            log['tufts'] += 1


edge, floor, paved, rails, stands = set(), set(), set(), set(), set()


def build():
    random.seed(33)
    kit.EVERY[0] = True
    kit.measured(NAME)
    hills()
    bridges()
    platform()
    G.update(NEAR)
    kit.hollow()
    G.update(NEAR)
    grates()
    gate()
    mound()
    walls()
    planters()
    plants()
    for p, v in G.items():
        if v == ROCK and p not in NEAR:
            G[p] = STONE
    FULL.add(STONE)


def check():
    hung = {p: v for p, v in NEAR.items() if any(w in v for w in kit.THROUGH)}                         # of the others: what holds it may lie outside the room
    for p in hung:
        del G[p]
    kit.stands()
    G.update(hung)
    pits = [p for p in kit.check_pits.pits(G) if any((q[0], q[2]) in floor | edge | paved for q in p if isinstance(q, tuple))]
    print('pits', len(pits), pits[:6])
    seen, lost = kit.reach((66, FEET, 31))
    for what, (x, y, z) in {'the middle of the platform': (89, FEET, 50), 'the lava exit': (103, FEET, 57), 'the gate': (82, FEET, 71), 'the broken end': (77, FEET, 78)}.items():
        near = [q for q in seen if abs(q[0] - x) < 3 and abs(q[2] - z) < 3 and abs(q[1] - y) <= 1.5]
        log[f"{'one can walk to' if near else 'NO WAY TO'} {what}{' and back' if any(q not in lost for q in near) else ''}"] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20]])
    odd = [p for p in kit.bumps() if p not in NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def level():
    """from the courtyard to the lava exit and the gate without a single jump"""
    solid = lambda p: p in G and not any(w in G[p] for w in kit.THROUGH + ('poppy',))
    todo, seen = [(66, 31)], {(66, 31)}
    while todo:
        x, z = todo.pop()
        for a, b in FLAT:
            q = x + a, z + b
            if q not in seen and solid((q[0], FEET - 1, q[1])) and not solid((q[0], FEET, q[1])) and not solid((q[0], FEET + 1, q[1])):
                seen.add(q)
                todo.append(q)
    for what, c in {'the platform': (89, 50), "the lava exit's bridge": (101, 54), 'the gate': (82, 70)}.items():
        assert c in seen, ('one has to jump on the way to', what)
        log[f'level way to {what}'] += 1


def lists():
    return {
        'sr2_cell': 'zoneLabyrinthHub_C/cellHub_RightPathway',
        'build_note': 'scripts/sr2/sky_right_pathway_70.py。走法：下層中庭 A（腳高 87）→ 西北的弧形橋 → 圓台（中間一圈銅格柵，下面是岩漿）→ 往東接熔岩出口岩島的橋。南邊的橋過了圓門就斷了，只剩兩條銅邊連到塔 A。整條腳高 87。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。沒有機關。',
        'joints': {'西北（下層中庭 A，PR 297）': '橋從 x 70、z 28..35 接到中庭的圓台，兩邊腳高都是 87。中庭的矮邊在 (69, 87, 30..33) 開了四格寬的缺口，直接走得過去。',
                   '東（熔岩出口岩島）': 'sky_lava_exit 的弧形橋從圓台的邊開始（圓台中心 (89.5, 50.5)、半徑 7.6），腳高 87。',
                   '南（塔 A）': 'SR2 就是斷的，不通。'},
        'mechs': [],
        'lava': '圓台格柵下一圈岩漿（y 85），全部是水源方塊，四面和底都是石頭，上面是銅格柵，不會流。',
        'not_built': {},
        'decor': {'圓門': '沿用下層橋的圓門（labyrinth_bridge_arch）。SR2 斜約 36 度，這裡轉正。',
                  '石塊': 'SR2 的矮牆是一塊塊歪的石頭，這裡是一格高的矮牆，留了缺口。'}}


def main():
    beside()
    build()
    check()
    level()
    print(dict(log))
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
