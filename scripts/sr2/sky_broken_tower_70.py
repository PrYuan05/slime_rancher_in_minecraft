"""The Impossible Sky's broken tower (SR2 zoneLabyrinthHub/cellHub_BrokenTower) at 70%: a leaning tower between the towers B, C and E that broke in
the middle. On the stump lies a round terrace with a geyser; over it hangs half the wall of the upper part, with stone ledges to fly up by.

The tower leans 26 degrees in SR2. Here it is a pile of level drums, three rows high, each one block further east and south than the one under
it, which is the same lean (leaning_shell.py has the numbers). Its top leans on tower B's garden, as in SR2.

Run from the root of the repo: python -I scripts/sr2/sky_broken_tower_70.py
"""
import json
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np

import dream_kit as kit
from dream_kit import G, KEEP, NEAR, LOG_ as log, L, SMOOTH, COURSING, COPPER, MOSS, TEAL, FULL, FLAT, add, box, span, disc, far, bearing, lay, parts
from leaning_shell import level

NAME = 'sky_broken_tower'
FEET, FOOT, TOP = 105, 67, 134                                   # the terrace, the lowest row, over the highest
SHELL = json.load(open(f'{kit.HERE}/{NAME}_shell.json', encoding='utf-8'))
R, INNER = 7.2, 5.4                                              # the wall, outside and inside
BODY = ((67, 83, 7.2, COURSING), (84, 86, 8.2, SMOOTH), (87, 92, 7.2, COURSING), (93, 95, 8.2, SMOOTH), (96, 101, 7.2, COURSING), (102, 104, 8.5, SMOOTH))
BANDS = (103, 124)                                               # labyTrim_arch01: the copper
PLATE = (96, 101)                                                # a slab of wall on the outside of the stump, north
GEYSER, LIFT = (-12, FEET, 57), 118
DOOR = (195, 250)                                                # bearings: here one walks in from the landing in the west
# where SR2 has its blocks of stone, all of them level: x, z, feet, grass on it
LEDGES = {'the landing': ((-21, -16), (45, 51), 105, False), 'the south ledge': ((-13, -4), (64, 69), 117, True), 'the ledge inside': ((-5, 0), (62, 66), 123, True),
          'the west ledge': ((-15, -10), (54, 59), 127, False)}


def mid(y):
    """the middle of the drum that row y belongs to; the terrace and the stumps round it are two drums high, and over them the tower has slid south"""
    k = 0 if FEET - 3 <= y < FEET + 3 else (y - FEET) // 3 if y > FEET else (y - FEET + 3) // 3
    return -12.5 + k, 53.5 + k + min(max(k, 0), 3)


def wall(x, y, z):
    row = SHELL['rows'].get(str(y))
    return bool(row) and row[int(bearing(x, z, mid(y)) / SHELL['step']) % len(row)] == '#'


def beside():
    room = lambda x, y, z: -45 <= x <= 22 and 60 <= y <= 145 and 26 <= z <= 88
    for name in ('tower_b', 'tower_c', 'tower_e', 'dream_pathway'):
        kit.beside(name, room)
    G.update(NEAR)


def stump():
    for y0, y1, r, state in BODY:
        for y in span(y0, y1):
            if state == COURSING:
                lay(disc(mid(y), r), (y,), state)
            else:
                kit.rounded(disc(mid(y), r), y, COPPER if y in BANDS else state, (COPPER if y in BANDS else L + 'sky') + '_round_corner')
    for y in span(*PLATE):
        for x, z in disc(mid(y), 8.6):
            if wall(x, y, z):
                G.setdefault((x, y, z), SMOOTH)
    for x, z in disc(mid(FEET - 1), INNER):
        G[x, FEET - 1, z] = SMOOTH


def shell():
    """the broken wall over the terrace: smooth inside, copper where SR2's band runs"""
    for y in span(FEET, TOP):
        for x, z in disc(mid(y), R):
            r, t = far(x, z, mid(y)), bearing(x, z, mid(y))
            if r > INNER and wall(x, y, z) and not (y <= FEET + 3 and DOOR[0] <= t <= DOOR[1]):
                G[x, y, z] = COPPER if y in BANDS and r > R - 1.1 else COURSING if r > R - 1.1 else SMOOTH


def ledges():
    """labyBlock_Cube02: stones that stick out of the wall, three thick, smaller below"""
    for name, ((x0, x1), (z0, z1), feet, green) in LEDGES.items():
        for i, y in enumerate(span(feet - 3, feet - 1)):
            k = 1 if i == 0 else 0
            for x, z in {(x, z) for x in span(x0 + k, x1 - k) for z in span(z0 + k, z1 - k)}:
                if (x in (x0, x1)) + (z in (z0, z1)) < 2:
                    G[x, y, z] = MOSS if green and i == 2 else SMOOTH
        for x in span(x0 + 1, x1 - 1):                           # room to stand
            for z in span(z0 + 1, z1 - 1):
                for y in span(feet, feet + 2):
                    if (x, y, z) in G and name != 'the ledge inside':
                        del G[x, y, z]
        log['ledges'] += 1


def pillars():
    """labyrinthPillar01: two that lean on the wall in SR2; both upright here, one inside, one on a stone of its own outside"""
    kit.post((-9, 51), FEET, next(y for y in span(FEET + 3, 125) if (-9, y, 51) in G) - 1)
    for i, y in enumerate(span(FEET - 4, FEET - 1)):
        k = i == 0
        lay([(x, z) for x in span(-22 + k, -17) for z in span(55 + k, 58 - k)], (y,), SMOOTH)
    kit.post((-20, 57), FEET, FEET + 10)


def terrace():
    x, y, z = GEYSER
    for c in disc((x + .5, z + .5), 3.6):                        # objLabyrinthDonut01: soil with grass round the geyser
        if far(*c, mid(FEET)) < INNER:
            G[c[0], FEET - 1, c[1]] = MOSS
    for p in box((x - 1, x + 1), (FEET, LIFT + 2), (z - 1, z + 1)):
        KEEP.add(p)
        G.pop(p, None)
    lay([(x + a, z + b) for a in (-1, 0, 1) for b in (-1, 0, 1)], (FEET - 1,), SMOOTH)

def seat(p):
    """a thing of SR2's leaning tower in the level one: x, y, z"""
    t, r, y = (float(v[0]) for v in level(p['mid']))
    a, b = mid(int(y))
    return a + r * np.cos(np.radians(t)), y, b + r * np.sin(np.radians(t))


def curtain(p):
    """decoFieldsVines01: thick leaves that hang down from the wall's outside, longest in the middle"""
    x, y, z = seat(p)
    top, wide, long = int(y + p['size'][1] / 2), max(p['size'][0], p['size'][2]) / 2 + .4, p['size'][1]
    m = mid(top)
    t0, n = bearing(x - .5, z - .5, m), 0
    for a, b in disc(m, R + 1.3):
        off = abs((bearing(a, b, m) - t0 + 180) % 360 - 180) / 180 * np.pi * R
        if far(a, b, m) > R and off < wide and any(G.get((a + i, top, b + j)) in FULL for i in (-1, 0, 1) for j in (-1, 0, 1)):
            for h in range(max(2, round(long * (1 - .5 * (off / wide) ** 2) + random.uniform(-1.3, .5)))):
                if (a, top - h, b) in G or (a, top - h, b) in KEEP:
                    break
                G[a, top - h, b] = TEAL
                n += 1
    log['leaves of curtains'] += n


def plants():
    for p in parts('decoFieldsVines01_0'):
        curtain(p)
    for p in parts(r'decoFieldsVines(03|04|07|Thin0\d)_0'):
        x, y, z = seat(p)
        kit.drape('ivy', int(np.floor(x)), int(y + p['size'][1] / 2) + 1, int(np.floor(z)), max(2, round(p['size'][1])), max(1.2, max(p['size'][0], p['size'][2]) * .5))
    for p in parts('rockFieldsGrp0[24]_0'):
        x, y, z = (int(np.floor(v)) for v in p['mid'])
        kit.boulder('boulder_group' if p['wide'] > 2.6 else 'pebbles', (x, y, z))
    for p in parts('mesh_labyPottery01B?'):
        x, y, z = seat(p)
        kit.pot('round', (int(np.floor(x)), FEET, int(np.floor(z))), 'blue')
    for x, y, z in sorted(p for p, v in G.items() if v == MOSS and p not in NEAR and add(p, (0, 1, 0)) not in G and add(p, (0, 1, 0)) not in KEEP):
        if random.random() < .45:
            G[x, y + 1, z] = 'mcslime:ember_teal_tuft'
            log['tufts'] += 1


def build():
    random.seed(34)
    kit.EVERY[0] = True
    kit.measured(NAME)
    stump()
    shell()
    ledges()
    terrace()
    pillars()
    G.update(NEAR)
    kit.trim((COURSING, SMOOTH, COPPER))
    kit.whole_corners()
    kit.hollow()
    for p in NEAR:                                               # nothing grows on the neighbours
        G.pop(p, None)
    KEEP.update(NEAR)
    plants()
    KEEP.difference_update(NEAR)
    G.update(NEAR)


def check():
    hung = {p: v for p, v in NEAR.items() if any(w in v for w in kit.THROUGH)}
    for p in hung:
        del G[p]
    kit.stands()
    G.update(hung)
    print('pits', kit.check_pits.pits({p: v for p, v in G.items() if p not in NEAR})[:4])
    floor = {k: ((a + b) // 2, f, (c + d) // 2) for k, ((a, b), (c, d), f, _) in LEDGES.items()}
    floor['the terrace'] = (-14, FEET, 52)
    seen, _ = kit.reach(floor['the landing'])
    log['one walks from the landing to the terrace' if floor['the terrace'] in seen else 'NO WAY FROM THE LANDING TO THE TERRACE'] += 1
    stand = [(x, y + 1, z) for (x, y, z), v in NEAR.items() if v in FULL and (x, y + 1, z) not in G and (x, y + 2, z) not in G]
    near = lambda to, ys: min((p for p in stand if p[1] in ys), key=lambda p: np.hypot(p[0] - to[0], p[2] - to[2]), default=None)
    floor["tower C's bridge"], floor["tower B's garden"] = near(floor['the landing'], span(100, 104)), near(floor['the ledge inside'], span(128, 129))
    way = ["tower C's bridge", 'the landing', 'the terrace', 'the south ledge', 'the ledge inside', "tower B's garden"]
    for a, b in list(zip(way, way[1:])) + [('the south ledge', 'the west ledge')]:
        p, q = (next((x, y + i, z) for i in range(4) if any(w in G.get((x, y + i, z), 'tuft') for w in (*kit.THROUGH, 'tuft'))) for x, y, z in (floor[a], floor[b]))
        log[f'{a} {p} to {b} {q}: {kit.fly(p, q)} steps'] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:12] if p not in NEAR])
    odd = [p for p in kit.bumps() if p not in NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:30]])


def lists():
    return {
        'sr2_cell': 'zoneLabyrinthHub/cellHub_BrokenTower',
        'build_note': 'scripts/sr2/sky_broken_tower_70.py。走法（要噴射背包）：塔 C 的橋（腳高 101、102）→ 西邊的落腳台（105）→ 走進平台（105，中間有間歇泉）→ 南台（117）→ 裡面的台（123）→ 塔 B 的花園（128）。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。SR2 整座斜 26 度，這裡是一疊平的圓盤，每 3 層往東、往南各挪 1 格，斜度差不多。上半截照 SR2 往南滑開 3 格，頂端靠在塔 B 的花園上。',
        'joints': {'塔 C 的橋': '不相連，中間約 10 格，要飛。', '塔 B 的花園': '塔頂靠在花園的西北角，重疊的格子都算塔 B 的。上去要從裡面的台飛過去。'},
        'mechs': [{'kind': 'labyrinth_geyser_small（小噴泉）', 'sr2_node': 'Constructs/Geyser', 'at': GEYSER, 'sr2_centre_mod': [-11.2, 105.2, 55.4],
                   'block': 'mcslime:labyrinth_geyser_small[cell=4,patina=false]', 'cells': '3×3 一起放：dx、dz 各 -1..1，cell=(dz+1)*3+(dx+1)。', 'target_y': LIFT,
                   'links_to': '沒有。SR2 這裡是岩石噴泉（mesh_rockGeyser），先用迷宮的小噴泉。往上到 y %d 都是空的。' % (LIFT + 2)}],
        'not_built': {'史萊姆生成點': 'nodeSlimeTrigger 5 處（平台 2、南台、裡面的台、上半截）。', '資源點': 'TinPetal/BlackIndigonium 4 處、RoyalJelly 2 處。', '斜靠的柱子': 'SR2 有兩根斜靠在牆上的圓柱，這裡都改成直的：一根在平台裡，一根在平台西南邊自己的石座上。'},
        'decor': {}}


def main():
    beside()
    build()
    check()
    print(dict(log))
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
