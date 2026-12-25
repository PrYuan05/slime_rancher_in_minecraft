"""The Impossible Sky's middle courtyard (SR2 zoneLabyrinthHub/cellHub_MidCourtyard) at 70%: a garden on half a round drum that leans on Tower B.

  feet 87   the lower courtyard A (maze's branch): the winding stairs start on its lawn
  feet 90   the lower half ring in the west with a round platform on its edge
  feet 94   the garden: Tower B's door in the west, a stone door that never opens in the south, two round planters, hills, one great tree
  feet 99   Tower A's garden, up the winding stairs in the east

The two round walls towards the lower courtyard stand already, they belong to that one; their middles and radii are taken from there.

Run from the root of the repo: python -I scripts/sr2/sky_mid_courtyard_70.py
"""
import json
import os
import random
import subprocess
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np

import check_building
import dream_kit as kit
from dream_kit import G, KEEP, NEAR, LOG_ as log, L, SMOOTH, COURSING, COPPER, MOSS, ROCK, TEAL, BLUE, FULL, FLAT, add, span, disc, far, lay, parts

NAME = 'sky_mid_courtyard'
FEET, LOW = 94, 90
BIG, BIG_R, SMALL, SMALL_R = (30.6, 73.8), 29.1, (15.05, 61.65), 17.95                    # lower_courtyard_a_70.py MIDDLE
BACK = 74                                                        # the flat side, between the towers A and B
WEST, WEST_R = (16.5, 45.5), 4.6                                 # labyPlatform_01 on the lower ring; the one at Tower B's door is Tower B's
PLANTERS = ((22.5, 49.5), (50.5, 59.5))                          # ruinPlanter02
#         middle, inner and outer radius, bearings from foot to head, feet, how high
STAIRS = (((17.76, 39.0), 2.2, 6.4, (-12, 72), 87, 3, (0, .9)), ((9.6, 53.75), 2.2, 7.5, (243, 146), LOW, 4, (.9, .9)), ((48.1, 70.1), 2.2, 7.5, (264, 356), FEET, 5, (0, .9)))
ROCKS = ((17.3, 52.4, 2.9, 93, 100.2), (20.6, 51, 2.3, 93, 98), (46.2, 53, 2, 92, 96.4))      # rockFields01 and 03: middle, half width, from, to
WAY = ((8, 60), (17, 57), (27, 57.5), (37, 58), (44, 61.5), (50, 65)), ((37, 58), (41, 63)), ((17, 57), (13, 51))
DOOR = (41, 62)                                                  # where one stands before the stone door
COURTYARD = 'origin/claude/lower-courtyard-a'                    # the maze's branch, until it is merged


def beside():
    room = lambda x, y, z: -14 <= x <= 78 and 62 <= y <= 122 and 32 <= z <= 84
    for name in ('tower_a', 'tower_b', 'tower_c', 'main_bridge', 'sky_right_pathway', 'sky_broken_tower'):
        kit.beside(name, room)
    courtyard(room)
    G.update(NEAR)


def courtyard(room):
    """the lower courtyard A, from the maze's branch as long as it is not merged"""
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


garden = lambda x, z, r=BIG_R: far(x, z, BIG) <= r and z <= BACK
ring = lambda x, z, r=SMALL_R: far(x, z, SMALL) <= r and z <= 68 and not garden(x, z)


def hills():
    """areaFieldsHill, and the two groups of rocks that look like them: steep round hills with a cap of grass, round below where they hang over the edge"""
    out = lambda p: 1 if p['mid'][0] < 32 else 0                  # those in the north-west stand before the lower courtyard's wall: a block further out, else it swallows them
    shapes = [(p['mid'][0], p['mid'][2] - out(p) * (1 if p['size'][1] > 9 else 2), min(p['size'][0], p['size'][2]) / 2, p['lo'][1], p['hi'][1]) for p in parts(r'areaFieldsHill0\d')]
    for x0, z0, r, y0, y1 in shapes + list(ROCKS):
        for y in span(int(round(y0)), int(round(y1)) - 1):
            t = (y + .5 - y0) / (y1 - y0)
            wide = r * np.sqrt(max(0, 1 - (max(0, t - .3) / .7) ** 2 - (.7 * (max(0, .3 - t) / .3) ** 2 if y0 < 84 else 0)))
            cells = set(disc((x0, z0), max(wide, .8)))
            if wide > 1.6:                                       # no strip of single blocks up its sides
                cells = {(x, z) for x, z in cells if sum((x + a, z + b) in cells for a, b in FLAT) > 1}
            for x, z in cells:
                G.setdefault((x, y, z), ROCK)
                if t > .8:
                    caps.add((x, y, z))
    for p in caps:
        if G[p] == ROCK and add(p, (0, 1, 0)) not in G:
            G[p] = MOSS


def drums():
    """labyBuildingCylinder_BaseHalf, twice: the garden's, and the lower one it stands in"""
    for y in span(70, FEET - 1):
        r = BIG_R - max(0, 72 - y)
        state = SMOOTH if y <= 72 or 81 <= y <= 82 or y >= FEET - 2 else COURSING
        lay([c for c in disc(BIG, r) if garden(*c)], (y,), state)
    for y in span(78, LOW - 1):
        r = SMALL_R - 1.6 * max(0, 81 - y)
        lay([c for c in disc(SMALL, r) if ring(*c)], (y,), SMOOTH if y <= 82 or y >= LOW - 2 else COURSING)
    lay([c for c in disc(BIG, BIG_R - 1.5) if garden(*c)], (FEET - 1,), MOSS)
    lay([c for c in disc(SMALL, SMALL_R - 1.5) if ring(*c)], (LOW - 1,), MOSS)


def ways():
    """SR2's pale ground where one walks most, with an edge that goes in and out, and grass beside it"""
    for way in WAY:
        for (x0, z0), (x1, z1) in zip(way, way[1:]):
            for t in np.linspace(0, 1, 60):
                a, b = x0 + t * (x1 - x0), z0 + t * (z1 - z0)
                for c in disc((a, b), 2.6 + .9 * np.sin(a * .55) + .7 * np.sin(b * .8 + a * .23)):
                    if G.get((c[0], FEET - 1, c[1])) == MOSS and garden(*c, BIG_R - 1.5):
                        G[c[0], FEET - 1, c[1]] = SMOOTH


def platforms():
    kit.platform((int(WEST[0]), int(WEST[1])), WEST_R, LOW, SMOOTH)
    for mid in PLANTERS:
        kit.carve(disc(mid, 3.5), span(FEET, FEET + 1))
        lay(disc(mid, 3.5), (FEET,), SMOOTH)
        kit.rounded(disc(mid, 3.5), FEET, SMOOTH, L + 'sky_round_corner')
        kit.rounded(disc(mid, 3.5), FEET + 1, COPPER, COPPER + '_round_corner')
        lay(disc(mid, 2.6), (FEET + 1,), MOSS)


def door_wall():
    """labyBuildingCylinder_HalfDoor: the round wall that carries Tower B's garden, with labyrinthDoor_solid, a stone door that never opens"""
    for x in span(28, 50):
        for z in span(62, BACK):
            top = 101 if x > 33 else 99
            if all((x + a, top, z + b) in NEAR for a, b in ((0, 0), *FLAT)):
                for y in span(FEET, top):
                    G.setdefault((x, y, z), COURSING if y < 98 else SMOOTH)
    kit.carve([(x, z) for x in span(37, 45) for z in span(60, 63)], span(FEET, FEET + 5))
    for x in span(38, 44):                                       # the frame, a block before the wall, and the door a block behind it
        for y in span(FEET, FEET + 5):
            for z in (63, 64):
                G[x, y, z] = SMOOTH
            G.setdefault((x, y, 65), COURSING)
            if 39 <= x <= 43 and y <= FEET + 3:
                del G[x, y, 63]
                G[x, y, 64] = L + 'sky_ashlar'
    G[39, FEET + 3, 63], G[43, FEET + 3, 63] = (f'{L}sky_arch_corner[turn={t}]' for t in (0, 4))
    KEEP.update((x, y, z) for x in span(38, 44) for y in span(FEET, FEET + 4) for z in (61, 62, 63))
    KEEP.update((x, y, z) for x in (36, 37) for y in span(FEET, FEET + 5) for z in (62, 63, 64))
    kit.post((35, 63), FEET, 100)


def stairs():
    for mid, r0, r1, turns, feet, rise, rails in STAIRS:
        kit.winding(mid, r0, r1, turns, feet, rise, rails=rails, beyond=1.5)
    for p in [p for p in NEAR if p in G and any(w in NEAR[p] for w in ('tuft', 'poppy')) and G[p] != NEAR[p]]:
        log['plants of the lower courtyard under the stairs'] += 1                      # this one is placed after it
        del NEAR[p]


def walls():
    """what is left of the low walls along the edges (ruinBlock, ruinBlockPile): a block and a half high, more where SR2's stones lie on one another"""
    kit.rim((30.5, 73.5), BIG_R - 1.6, FEET, (222, 344), more=((236, 7, 5), (251, 5, 4), (283, 6, 4), (300, 5, 5), (318, 5, 4)))
    kit.rim((15, 61.5), SMALL_R - .2, LOW, (188, 246), more=((205, 6, 5), (226, 6, 4), (240, 5, 5)))
    lay([(x, z) for x in span(-4, -1) for z in span(62, 68)], span(LOW - 1, LOW + 1), SMOOTH)      # labyBlock_Cube02 in the west
    lay([(x, z) for x in span(-3, -1) for z in span(63, 65)], span(LOW + 2, LOW + 3), SMOOTH)


def curtain(p):
    """decoFieldsVines01 and 02: thick leaves that hang down a wall, longest in the middle"""
    x, z, top, long, wide = p['mid'][0], p['mid'][2], int(p['hi'][1]) - 1, p['size'][1], p['wide'] / 2 + .3
    walls = [c for c in disc((x, z), 5) if (c[0], top, c[1]) not in G and any(G.get((c[0] + a, top, c[1] + b)) in FULL for a, b in FLAT)]
    if not walls:
        log['no wall for leaves'] += 1
        return
    x0, z0 = min(walls, key=lambda c: far(*c, (x, z)))
    for a, b in walls:
        off = np.hypot(a - x0, b - z0)
        if off < wide:
            for h in range(max(2, round(long * (1 - .5 * (off / wide) ** 2) + random.uniform(-1.3, .5)))):
                if (a, top - h, b) in G or (a, top - h, b) in KEEP:
                    break
                G[a, top - h, b] = TEAL
    log['curtains of leaves'] += 1


def plants():
    trunks = parts('labyTree01[ab]')
    for p in parts('labyTree01b?_leaves'):
        if p['mesh'].startswith('labyTree01_') or p['mid'][0] > 45:
            kit.grow(p, trunks, (TEAL, BLUE))
    for p in parts(r'fieldsBush0\d'):
        kit.bush((int(np.floor(p['mid'][0])), FEET, int(np.floor(p['mid'][2]))), p['wide'])
    for p in parts(r'rockFields0[4-7]'):
        kit.boulder('boulder_group' if p['size'][1] < 2 else 'boulder', (int(np.floor(p['mid'][0])), FEET, int(np.floor(p['mid'][2]))))
    for p in parts(r'decoFieldsVines0[12]C?'):
        curtain(p)
    for p in parts(r'decoFieldsVines(Thin)?0[3-9]C?'):
        kit.drape('ivy', int(np.floor(p['mid'][0])), int(round(p['hi'][1])) + 1, int(np.floor(p['mid'][2])), max(2, round(p['size'][1])), max(1.2, p['wide'] * .6))
    chance = random.Random(5)
    for x, y, z in sorted(p for p, v in G.items() if v == MOSS and p not in NEAR and add(p, (0, 1, 0)) not in G and add(p, (0, 1, 0)) not in KEEP):
        n, v = np.sin(x * .7 + 1.2 * np.sin(z * .4)) + np.sin(z * .63), chance.random()
        if v < (.16 if n > .5 else .02):
            G[x, y + 1, z] = L + 'amber_poppy'
            log['orange flowers'] += 1
        elif v < .42:
            G[x, y + 1, z] = 'mcslime:ember_teal_tuft'
            log['tufts'] += 1


caps = set()


def build():
    random.seed(35)
    kit.EVERY[0] = True
    kit.measured(NAME)
    drums()
    ways()
    hills()
    walls()
    platforms()
    door_wall()
    stairs()
    G.update(NEAR)
    kit.trim((COURSING, SMOOTH, MOSS, ROCK))
    kit.whole_corners()
    kit.hollow()
    G.update(NEAR)
    for y in span(73, LOW - 2):                                  # a shaft one block wide that is left beside Tower B's wall
        G.setdefault((7, y, 61), COURSING)
    for n, p in kit.pieces():                                    # single slabs that are left between the walls and the stairs
        if n < 3 and p not in NEAR:
            del G[p]
    for x, z in ((52, 62), (53, 61), (53, 62), (52, 61)):        # a hole between the planter and the hills
        if (x, FEET, z) not in G:
            G[x, FEET - 1, z], G[x, FEET, z] = ROCK, MOSS
    plants()


def check():
    hung = {p: v for p, v in NEAR.items() if any(w in v for w in kit.THROUGH)}
    for p in hung:
        del G[p]
    kit.stands()
    G.update(hung)
    pits = [pit for pit in kit.check_pits.pits(G, True) if any(p not in NEAR and garden(p[0], p[2]) or ring(p[0], p[2]) for p in pit)]
    print('pits', len(pits), [pit[0] for pit in pits[:8]], [sorted(pit)[-1] for pit in pits[:3]])
    seen, lost = kit.reach((21, 87, 34))
    for what, (x, y, z) in {'the round platform': (16, LOW, 46), 'the lower ring': (5, LOW, 50), "Tower B's door": (8, FEET, 66), 'the garden': (30, FEET, 56), 'the stone door': (*DOOR[:1], FEET, DOOR[1]),
                            "Tower A's garden": (54, 99, 73)}.items():
        near = [q for q in seen if abs(q[0] - x) < 3 and abs(q[2] - z) < 3 and abs(q[1] - y) <= 1]
        log[f"{'one can walk to' if near else 'NO WAY TO'} {what}{' and back' if any(q not in lost for q in near) else ''}"] += 1
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces()[:20] if p not in NEAR])
    odd = [p for p in kit.bumps() if p not in NEAR]
    print('single blocks that stick out', len(odd), [(p, G[p].split('_')[-1]) for p in odd[:40]])


def lists():
    flames = [[[int(round(v)) for v in p['lo']], [int(round(v)) for v in p['hi']]] for p in kit.PARTS if p['mesh'] == 'PrismaBarrierPlane 0 A']
    return {
        'sr2_cell': 'zoneLabyrinthHub/cellHub_MidCourtyard',
        'build_note': 'scripts/sr2/sky_mid_courtyard_70.py。走法：下層中庭 A 的草地（腳高 87）→ 弧形樓梯 → 圓平台（90）→ 弧形樓梯 → 塔 B 門前的圓平台（94）→ 花園（94）→ 東邊的弧形樓梯 → 塔 A 的花園（99）。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。這一棟要放在塔 A、塔 B 和下層中庭 A 之後：第一座樓梯會蓋掉下層中庭 A 草地上的四叢草。',
        'joints': {'北（下層中庭 A，PR 297）': '兩道圓牆是下層中庭 A 的，這一棟從牆的內側接下去。樓梯從草地上 x 18..24、z 37..44 往上三格。',
                   '西南（塔 B）': '塔 B 自己的圓平台（中心 (5.5, 59.5)、腳高 94）和門，這一棟不動，樓梯接到平台邊。',
                   '東南（塔 A）': '弧形樓梯接到塔 A 花園的西北角（腳高 99），x 48..55、z 63..71。',
                   '下面（下層中庭 B）': '小圓台的底在 y 78，下面是下層中庭 B。'},
        'mechs': [],
        'not_built': {'彩虹火焰（PrismaBarrier）': flames,
                      '穩定力場生成點（StabilizingFieldSpawner）': [[5.6, 95.1, 59.2], [25.9, 100, 47.3], [26.6, 95.8, 61.3], [32.9, 106.3, 59.2]],
                      'Gigi 的投影機': [2.5, 94, 64.5], '菜地 ×3': [[24.6, 94, 61.4], [30.3, 94, 49.2], [33.7, 94, 52.9]], '果樹（cuberry）': [45, 98, 55],
                      '雞窩 ×2': [[23, 96, 48], [50, 96, 60]], '史萊姆生成點': 12},
        'decor': {'石門': 'labyrinthDoor_solid 在 (41, 94, 63)，SR2 也打不開，只是裝飾。',
                  '歪的石塊': 'SR2 的矮牆是一塊塊歪的石頭，這裡是一格半高的矮牆，有幾段比較高。'}}


def main():
    beside()
    build()
    check()
    print(dict(log))
    kit.out()
    kit.write(NAME, lists())


if __name__ == '__main__':
    main()
