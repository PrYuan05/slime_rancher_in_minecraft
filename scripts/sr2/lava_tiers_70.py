"""Lava Depths 2, the cave of lava steps under the entrance corridor (SR2 zoneLabValleyEntrance / cellLavaTiers_PlortStatuteB) at 70%.

One comes in from the cave under the floor switch room, through a round bronze doorway high in the north east. The whole floor is lava: a low
pool with a rim, a tall basin in it that runs over, and a lake that rises towards the south west. Stones lead across it to a bank of rubble
with the Rock Plort statue, where the lava of the corridor's spout comes down through the roof.

The walls and the roof are SR2's own rocks, as cells (lava_tiers_rocks.npz: 1 red, 2 violet).
Run from the root of the repo, after lava_floor_switch_70.py: python -I -X utf8 scripts/sr2/lava_tiers_70.py
"""
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage as nd
import check_building
import copper_trim as trim
import dream_kit as kit
import lava_flow
import lava_kit as lk
from dream_kit import G, L, SMOOTH, COURSING, FULL, disc, span

NAME = 'lava_tiers'
UP, X_AX, Z_AX = lk.UP, lk.X_AX, lk.Z_AX
RED, CAVE, COLD = 'mcslime:ember_clay_red', 'mcslime:ss_cave_rock', 'mcslime:ember_ash_rock'
FULL.update({SMOOTH, COURSING, RED, CAVE, COLD})
rocks = np.load(os.path.join(kit.HERE, 'lava_tiers_rocks.npz'))
LO, K = rocks['lo'], rocks['K']
X, Y, Z = np.meshgrid(*(np.arange(a, a + n) + .5 for a, n in zip(LO, K.shape)), indexing='ij')
LAKE, UPPER, ROOF = 80, 81, 89                                                 # the lava's own blocks, low and in the south west; the roof's first block
PATH = ((321, 74, 3.2), (315.5, 79.5, 6.2), (311, 85, 5.8), (307.5, 90.5, 5.6), (304, 97.5, 5.2))      # the cave's middle: x, z, how far it reaches at most
POOL, BASIN = (314.5, 81.5), (316.5, 82.5)                                     # the low rim, and the tall basin that runs over
ISLANDS = (((322, 75.5), 2.6, 81), ((319.4, 78.0), 1.5, 81), ((313.0, 86.0), 1.5, 81), ((316.5, 87.8), 2.2, 82), ((312, 90), 1.7, 81), ((303.7, 83.4), 3.1, 82),
           ((306.4, 85.6), 1.1, 81), ((302.4, 91), 1.1, 82), ((306, 93.4), 1.8, 82), ((308.5, 90.6), 1.2, 81), ((304.0, 97.0), 4.0, 83), ((306.0, 100.0), 2.2, 83))   # middle, radius, top block
FALLS = ((306, 80, 89), (301, 97, 89))                                         # x, z, where the lava comes out
RUBBLE = ((307, 84, 99), (307, 84, 98), (306, 84, 100), (307, 85, 99), (301, 84, 99), (302, 84, 99), (302, 84, 100), (301, 85, 99), (306, 83, 94), (303, 84, 99))
GATE = (319, 84, 71)                                                           # its lowest western cell; 4 x 4
KEEP, SPRINGS = set(), set()
ORIGIN = {'lava_corridor': (296, 90, 66), 'lava_plort_hall': (271, 93, 82), 'lava_floor_switch': (296, 82, 27)}
at = lambda p: tuple(np.array(p) - LO)


def fill(mask, state):
    for i, j, k in np.argwhere(mask):
        G[int(i + LO[0]), int(j + LO[1]), int(k + LO[2])] = state


def space():
    near = np.zeros(K.shape, bool)
    for (x0, z0, r0), (x1, z1, r1) in zip(PATH, PATH[1:]):
        t = (((X - x0) * (x1 - x0) + (Z - z0) * (z1 - z0)) / ((x1 - x0) ** 2 + (z1 - z0) ** 2)).clip(0, 1)
        near |= np.hypot(X - x0 - t * (x1 - x0), Z - z0 - t * (z1 - z0)) < r0 + t * (r1 - r0)
    near |= np.hypot(X - 303.6, Z - 84) < 3
    near &= (Y > LAKE) & (Y < ROOF)
    clear = near & (K == 0)
    j = 84 - LO[1]                                                             # as wide at the lava as at one's head: SR2's rocks are thicker under its lava
    clear[:, LAKE + 1 - LO[1]:j] |= clear[:, j:j + 1]
    flat = np.zeros((3, 3, 3), bool)
    flat[1, 1], flat[:, 1, 1] = (False, True, False), True
    flat[1, 1] = True
    clear |= nd.binary_dilation(clear, flat) & near & (Y < 88)                 # a cell that a rock's face goes through is half open: count it as open
    for x, z, top in FALLS:                                                    # nothing stands before a fall
        clear |= (np.abs(X - x - .5) < 1.6) & (np.abs(Z - z - .5) < 1.6) & (Y > LAKE) & (Y < top)
    for (x, z), r, top in ISLANDS:                                             # head room over each stone
        clear |= (np.hypot(X - x, Z - z) < min(r, 2.6) + .3) & (Y > top) & (Y < top + 4)
    clear |= (np.hypot(X - BASIN[0], Z - BASIN[1]) < 4.2) & (Y > LAKE) & (Y < 87)
    clear |= (X > 318) & (X < 324) & (Z > 72) & (Z < 77) & (Y > 81) & (Y < 88)     # from the doorway down
    clear |= (X > 319) & (X < 323) & (Z > 70) & (Z < 73) & (Y > 84) & (Y < 88)
    lab, _ = nd.label(clear)
    air = lab == lab[at((311, 84, 85))]
    return nd.binary_opening(air) | air & (nd.uniform_filter(air.astype(float), 3) > .45)


def walls(air):
    kind = np.where(K == 1, 1, 2)[tuple(nd.distance_transform_edt(K == 0, return_distances=False, return_indices=True))]
    red = nd.uniform_filter((kind == 1).astype(np.float32), 7) > .5            # big patches of one stone, no mixture
    cube = nd.generate_binary_structure(3, 3)
    shell = nd.binary_dilation(air, cube, iterations=2) & ~air & (Y > LAKE - 3)
    fill(shell & ~red, CAVE)
    fill(shell & red & (Y > LAKE) & (Y < ROOF), RED)


def lake(air):
    """lava over the whole floor, a block higher in the south west, and the stones in it"""
    low = {(int(i + LO[0]), int(k + LO[2])) for i, k in np.argwhere(air[:, LAKE + 1 - LO[1], :])}
    for x, z in low:
        for y in span(LAKE, UPPER if z > 89 else LAKE):
            G[x, y, z] = COLD
            SPRINGS.add((x, y, z))
        G[x, LAKE - 1, z] = COLD
    for (x, z), r, top in ISLANDS:
        for a, b in disc((x, z), r):
            for y in span(LAKE, top):
                G[a, y, b] = CAVE
                SPRINGS.discard((a, y, b))
    for z, top in ((72, 83), (73, 83), (74, 83), (75, 82)):                    # the way down from the doorway
        for x in span(318 if z > 72 else 319, 323 if z > 72 else 322):
            for y in span(LAKE, top):
                G[x, y, z] = CAVE
                SPRINGS.discard((x, y, z))
    for p in RUBBLE:
        G[p] = COURSING if sum(p) % 3 == 0 else SMOOTH


def pools():
    """the low rim, open towards the south, and the tall basin with its notch"""
    for a, b in set(disc(POOL, 5.3)) - set(disc(POOL, 4.2)):
        if np.hypot(a + .5 - BASIN[0], b + .5 - BASIN[1]) > 4.1 and (a < 315 or b < 79) and b < 86 and (a, LAKE, b) in SPRINGS:
            G[a, LAKE, b] = COLD
            SPRINGS.discard((a, LAKE, b))
    lk.arc_nc(np.array([POOL[0], 81.28, POOL[1]]), X_AX * 4.75, Z_AX * 4.75, UP, 150, 292, .84, .60, 'cold', step=1.0)
    for y in (LAKE, LAKE + 1, LAKE + 2):
        for a, b in disc(BASIN, 3.45):
            G[a, y, b] = COLD
            SPRINGS.discard((a, y, b))
    for a, b in disc(BASIN, 2.4):
        SPRINGS.add((a, LAKE + 2, b))
    x = int(BASIN[0])
    z = min(b for a, b in disc(BASIN, 3.45) if a == x)
    for b in range(z, int(BASIN[1])):
        SPRINGS.add((x, LAKE + 2, b))                                          # where it runs over
    for y in (81.5, 82.47):
        lk.arc_nc(np.array([BASIN[0], y, BASIN[1]]), X_AX * 3.5, Z_AX * 3.5, UP, 0 if y < 82 else -77, 360 if y < 82 else 257, .98, .99, 'cold', n_seg=16, jitter=.0125)
    lk.arc_nc(np.array([BASIN[0], 83.18, BASIN[1]]), X_AX * 3.42, Z_AX * 3.42, UP, -76, 256, .90, .50, 'cold', n_seg=16, jitter=.0125)
    return x, z


def falls():
    for x, z, top in FALLS:
        for a in (-1, 0, 1):                                                   # it comes out of the roof itself
            for b in (-1, 0, 1):
                for y in (top, top + 1):
                    G.setdefault((x + a, y, z + b), CAVE)
        SPRINGS.add((x, top, z))
        foot = 83 if z > 94 else LAKE
        if foot == 83:                                                         # it comes down into a hollow of the bank
            for a in (0, 1):
                for b in (0, 1):
                    SPRINGS.add((x + a, foot, z + b))
                    G[x + a, foot - 1, z + b] = COLD


def doorway():
    """SR2's round doorway: a bronze ring on either side of a gate"""
    x0, y0, z0 = GATE
    for x in span(x0 - 2, x0 + 5):
        for y in span(y0 - 1, y0 + 5):
            for z in (z0 - 1, z0, z0 + 1):
                inside = x0 <= x < x0 + 4 and y0 <= y < y0 + 4
                if inside:
                    G.pop((x, y, z), None)
                elif z == z0 or (x, y, z) in G or y < y0 or y > y0 + 3:
                    G[x, y, z] = CAVE
    for part in range(16):
        p = (x0 + part % 4, y0 + part // 4, z0)
        G[p] = f'{L}copper_gate[gate=shut,part={part},turn=0]'
        KEEP.add(p)
    for z in (z0 - .27, z0 + 1.27):
        lk.arc_nc(np.array([x0 + 2., y0 + 2., z]), X_AX * 2.3, UP * 2.3, Z_AX, 0, 360, .74, .46, 'bronze', n_seg=16)


SEEN = set()


def walk():
    """on foot, and with a jump over at most three blocks of lava, from the doorway to the statue"""
    solid = lambda p: p in G and not re.search('lava\\[|copper_trim', G[p])
    free = lambda p: not solid(p) and 'lava[' not in G.get(p, '')
    stand = lambda x, y, z: solid((x, y - 1, z)) and free((x, y, z)) and free((x, y + 1, z))
    seen, todo = {(320, 84, 73)}, [(320, 84, 73)]
    while todo:
        x, y, z = todo.pop()
        for a in range(-4, 5):
            for b in range(-4, 5):
                far = np.hypot(a, b)
                if not a and not b or far > 4.2:
                    continue
                for up in (1, 0, -1, -2):
                    q = (x + a, y + up, z + b)
                    if q in seen or not stand(*q) or up == 1 and far > 3.2:
                        continue
                    line = [(int(np.floor(x + .5 + a * t)), int(np.floor(z + .5 + b * t))) for t in np.linspace(0, 1, 9)]
                    if all(free((i, h, k)) for i, k in line for h in range(max(y, q[1]), max(y, q[1]) + 3)):
                        seen.add(q)
                        todo.append(q)
    SEEN.update(seen)
    for name, near in (('the statue', (303, 84, 96)), ('the collector', (303, 83, 84)), ('the eastern stone', (316, 83, 88)), ('the way out', (320, 84, 72))):
        d = min(sum(abs(p[i] - near[i]) for i in range(3)) for p in seen)
        print('jumping to', name, d <= 2, d)
        assert d <= 2, name


def main():
    trim_count = len(trim.book())
    air = space()
    walls(air)
    lake(air)
    notch = pools()
    falls()
    doorway()
    others = set()
    folder = os.path.join(kit.HERE, '../../src/main/resources/data/mcslime/structure/sr2_bld')
    for name, lo in ORIGIN.items():
        _, P, _, _, _ = check_building.load(os.path.join(folder, name + '.nbt'))
        others |= set(map(tuple, (P + np.array(lo)).tolist()))
    for p in [p for p in G if p[2] < 70]:
        del G[p]
    shared = others & set(G)
    print('left to the neighbours', len(shared), 'air', int(air.sum()))
    assert not shared & (KEEP | SPRINGS), sorted(shared & (KEEP | SPRINGS))[:8]
    for p in shared:
        del G[p]
    G[305, 81, 80] = CAVE                                                      # a hole one could not climb out of, beside the fall
    kit.no_pits()
    for p in SPRINGS:
        G.pop(p, None)
    run = lava_flow.settle({p for p, v in G.items() if 'copper_trim' not in v}, SPRINGS, low=int(LO[1]))
    out = [p for p in run if p not in SPRINGS and not (p[0], p[2]) in {(x, z) for x, z, _ in FALLS} and np.hypot(p[0] - notch[0], p[2] - notch[1]) > 1.6]
    print('lava', len(run), 'springs', len(SPRINGS), 'run on by itself', len(out), out[:12])
    for p, lv in run.items():
        G[p] = f'minecraft:lava[level={lv}]'
    no = KEEP | set(run) | others
    G.update(trim.place(G, only=lambda c: c not in no))
    walk()
    lk.ensure_trim_crlf_and_write(trim_count)
    lk.check_coplanar(G, FULL)
    kit.write(NAME, {
        'note': '照 SR2 場景檔蓋的熔岩階梯洞窟，在主入口走廊下面。整個地面是岩漿，踩石頭過去。石雕、暗影收集器、植物、碎石還沒放。',
        'interfaces': [{'to': '地板開關房下面的洞（lava_floor_switch）', 'at': [320, 84, 70], 'foot_y': 84, 'note': '圓銅圈門，門在 z=71'},
                       {'to': '主入口走廊的岩漿口（lava_corridor）', 'at': [301, 90, 97], 'note': '只有岩漿流下來，人不能過'}],
        'mechs': [{'kind': 'copper_gate（圓銅圈裡的柵門 laby_grateLava01，用迷宮銅柵門）', 'at': list(GATE), 'facing': 'north', 'sr2_node': 'laby_grateLava01',
                   'block': 'mcslime:labyrinth_copper_gate[gate=shut,part=0..15,turn=0]', 'note': '由地板開關房的迷宮開關 (300, 101, 55) 一起打開（RisingRoute.LAVA_FLOOR_SWITCH）。是推測：SR2 的檔案沒有寫是哪個開關（有 WindowSwitch_A）'},
                  {'kind': 'plort_statue（Rock）', 'at': [303, 84, 96], 'sr2_node': 'objPlortStatueRock', 'note': '還沒放'},
                  {'kind': 'shadow_plort_collector（暗影收集器）', 'at': [303, 83, 84], 'sr2_node': 'ShadowPlortDial', 'note': '還沒放'}]})


if __name__ == '__main__':
    main()
