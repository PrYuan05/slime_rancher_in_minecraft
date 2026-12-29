"""Lava Depths 9, the fire river (SR2 zoneLabValleyEntrance_B / cellLFireRiver) at 70%.

A canyon with a river of lava in it. One comes in from the hall of falls in the north; in the middle stands a round table of red rock. From there one
arm runs west to three broken round towers, over which a door leads into the cave under the floor switch hall, the other runs east through a narrow
cleft to the Boom statue that opens this door. High in the west the tunnel looks down on it all from a broken platform.

The rocks are SR2's own, as cells (lava_river_rocks.npz: 1 red, 2 violet, 3 dark, 4 ruin, 5 sand).
Run from the root of the repo, after lava_bell_70.py: python -I -X utf8 scripts/sr2/lava_river_70.py
"""
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from matplotlib.path import Path
from scipy import ndimage as nd
import check_building
import copper_trim as trim
import dream_kit as kit
import lava_flow
import lava_kit as lk
from dream_kit import G, SMOOTH, COURSING, FULL, disc, span

NAME = 'lava_river'
UP, X_AX, Z_AX = lk.UP, lk.X_AX, lk.Z_AX
RED, CAVE, SAND, COLD = 'mcslime:ember_clay_red', 'mcslime:ss_cave_rock', 'minecraft:packed_mud', 'mcslime:ember_ash_rock'
STONE = 'mcslime:ember_boulder_rock'
FULL.update({SMOOTH, COURSING, RED, CAVE, SAND, COLD, STONE})
rocks = np.load(os.path.join(kit.HERE, 'lava_river_rocks.npz'))
LO, K = rocks['lo'], rocks['K']
X, Y, Z = np.meshgrid(*(np.arange(a, a + n) + .5 for a, n in zip(LO, K.shape)), indexing='ij')
RIVER = 77                                                                     # the row of the lava; one stands on a stone at 79
CANYON = ((338, -8), (342, -2), (350, -1), (358, -3), (361, 3), (363, 9), (391, 9), (394, 12), (392, 16), (378, 15.5), (362, 14.5), (357, 14), (355, 19), (351, 22),
          (344, 25), (338, 30), (333, 36), (331, 47), (322, 49), (310, 47), (307, 38), (309, 27), (311, 19), (318, 14), (328, 14), (334, 17), (342, 15), (342, 9), (338, 3))
WEST = ((311, 36), (311, 19), (318, 14), (334, 17), (338, 24), (332, 36))
MIDDLE = ((339, -2), (350, -1), (358, -1), (360, 5), (359, 12), (352, 20), (340, 22), (336, 17), (342, 14))
BANDS = ((RIVER, 90, CANYON), (90, 95, WEST), (90, 93, MIDDLE))
# where one walks: x, foot, z
WAYS = (((337, 82, -4), (340, 82, -3), (341, 81, -1)),
        ((345, 81, 4), (346, 81, 5), (351, 81, 5), (353, 81, 7)), ((345, 81, 5), (344, 81, 9)),
        ((345, 80, 20), (344, 80, 23)),
        ((328, 80, 18), (322, 80, 20), (319, 81, 21), (316, 82, 22), (313, 82, 25), (312, 82, 30), (312, 83, 34), (313, 84, 38), (317, 84, 41), (322, 84, 42)),
        ((382, 80, 12), (387, 80, 11)))
STONES = ((342, 80, 1, 1.3), (320, 80, 30, 1.3), (316, 81, 28, 1.3), (342, 79, 12, 1.1), (343, 80, 16, 1.3), (340, 79, 19, 1.1), (336, 80, 18, 1.3), (332, 79, 19, 1.1),
          (356, 80, 9, 1.1), (360, 79, 10, 1.1), (364, 79, 12, 1.1), (368, 79, 10, 1.1), (372, 79, 12, 1.1), (376, 79, 10, 1.1), (380, 79, 12, 1.1))       # and how wide
TABLE = (348.5, 8.5), 6.3, 9.0                                                 # the lava runs all round the table
TOWERS = (((312.5, 40.5), 4.7, 84), ((318.5, 43.5), 4.7, 84), ((326.0, 42.5), 4.5, None))     # middle, radius, foot; the third is a broken ring with lava in it
LOOK = ((313, 92, 31), (316, 92, 31))                                          # the broken platform under the tunnel's opening
HOLE = ((319, 323), (84, 95), (28, 32))                                        # past its edge one jumps down: a ledge of the old wall, the top of a broken pillar, a stone
DOOR = (320, 86, 43)                                                           # the round Plort door to the cave under the floor switch
ARCH = {(0, 3): 15, (0, 4): 17, (0, 5): 21, (1, 5): 22, (1, 6): 27, (2, 6): 28, (3, 6): 29, (4, 6): 30, (5, 6): 31, (5, 5): 25, (6, 5): 26, (6, 4): 20, (6, 3): 16}
#       column, row -> cell: what draws the upper half of labyrinth_brass_ring_d7w14 (its other cells draw nothing there)
LEDGE = ((315, 320), 88, (28, 29))
FALL = (339, 24)                                                               # the corner of the 2 x 2 cells of the big fall
SPOUT = ((316, 90, 31), (317, 90, 31))                                                          # a thin fall from under the broken platform
ORIGIN = {'lava_mid_tunnel': (295, 90, 9), 'lava_floor_switch': (296, 82, 27), 'lava_falls': (293, 77, -30), 'lava_tiers': (297, 78, 70)}
SPRINGS = set()
at = lambda p: tuple(np.array(p) - LO)


def fill(mask, state):
    for i, j, k in np.argwhere(mask):
        G[int(i + LO[0]), int(j + LO[1]), int(k + LO[2])] = state


def steps(ways, r=1.25):
    """the cells of the ways, each with where one stands: one block up or down at a time"""
    out = {}
    for way in ways:
        for a, b in zip(way, way[1:]):
            n = max(int(np.hypot(b[0] - a[0], b[2] - a[2]) * 2), abs(b[1] - a[1]) * 2, 1)
            for t in np.linspace(0, 1, n + 1):
                x, y, z = (a[i] + (b[i] - a[i]) * t for i in range(3))
                for p in disc((x + .5, z + .5), r):
                    out[p] = min(out.get(p, 999), int(round(y)))
    return out


def space(others, way, look):
    near = np.zeros(K.shape, bool)
    for y0, y1, poly in BANDS:
        flat = Path(poly).contains_points(np.stack([X[:, 0, :].ravel(), Z[:, 0, :].ravel()], 1)).reshape(K.shape[0], K.shape[2])
        near |= flat[:, None, :] & (Y > y0) & (Y < y1)
    clear = near & ((K == 0) | (K == 5))
    clear |= (abs(X - FALL[0]) < 2) & (Z > FALL[1] - 4) & (Z < FALL[1] + 1) & (Y > RIVER) & (Y < 91)
    clear |= (X > 328) & (X < 331) & (Z > 39) & (Z < 42) & (Y > RIVER) & (Y < 84)          # a breach in the third tower, or one could not get out of it
    (x0, z0), r0, r1 = TABLE
    far = np.hypot(X - x0, Z - z0)
    clear |= near & (far > r0) & (far < r1) & (Y < 87)
    clear |= (X > 358) & (X < 382) & (abs(Z - 12) < np.where(Y < 80, 2.6, 2.1)) & (Y > RIVER) & (Y < 83)       # and through the cleft
    keep = np.zeros(K.shape, bool)
    for cells in (way, look):
        for (x, z), foot in cells.items():
            i, _, k = at((x, 0, z))
            clear[i, foot - LO[1]:foot - LO[1] + 4, k] = keep[i, foot - LO[1]:foot - LO[1] + 4, k] = True
            clear[i, foot - LO[1] - 2:foot - LO[1], k] = False
    hole = np.zeros(K.shape, bool)
    hole[tuple(slice(a - lo, b + 1 - lo) for (a, b), lo in zip(HOLE, LO))] = True
    hole |= (abs(X - DOOR[0] - .5) < 4) & (Y > DOOR[1] - 2) & (Y < DOOR[1] + 4) & (Z > DOOR[2] - 2) & (Z < DOOR[2])      # room for the frame of the door
    clear |= hole
    keep |= hole
    for p in others:
        i = at(p)
        if all(0 <= v < n for v, n in zip(i, K.shape)):
            clear[i] = False
    lab, _ = nd.label(clear)
    air = lab == lab[at((343, 84, 2))]
    return nd.binary_opening(air) | air & keep | air & (nd.uniform_filter(air.astype(float), 3) > .42)


def walls(air):
    nearest = tuple(nd.distance_transform_edt((K == 0) | (K == 5), return_distances=False, return_indices=True))
    kind = K[nearest]
    votes = np.stack([nd.uniform_filter((kind == n).astype(np.float32), 7) for n in (1, 2, 3)])
    many = np.array((RED, CAVE, CAVE))[votes.argmax(0)]
    shell = nd.binary_dilation(air, nd.generate_binary_structure(3, 3), iterations=2) & ~air
    fill(shell & (many == RED), RED)
    fill(shell & (many == CAVE), CAVE)
    fill(shell & (K == 4), SMOOTH)                                             # pillars and broken walls keep their own shape
    fill(shell & (K == 2) & (Y > 80) & (abs(X - 348.5) < 4) & (abs(Z - 10) < 4.5), STONE)     # the big stalagmite on the table, light so that it shows


def land(air, way):
    """the river, and what one walks on"""
    for i, k in np.argwhere(air[:, RIVER - LO[1], :]):
        x, z = int(i + LO[0]), int(k + LO[2])
        G[x, RIVER - 1, z] = COLD
        SPRINGS.add((x, RIVER, z))
    for (x, z), foot in way.items():
        if air[at((x, foot, z))]:
            for y in span(RIVER - 1, foot - 1):
                G[x, y, z] = RED
                SPRINGS.discard((x, y, z))
    for x, foot, z, r in STONES:
        for a, b in disc((x + .5, z + .5), r):
            if air[at((a, foot, b))]:
                for y in span(RIVER - 1, foot - 1):
                    if G.get((a, y, b)) not in (RED, SMOOTH):
                        G[a, y, b] = STONE
                    SPRINGS.discard((a, y, b))


def towers(air):
    for i, (mid, r, foot) in enumerate(TOWERS):
        for x, z in disc(mid, r):
            if foot and z < 46:
                for y in span(RIVER - 1, foot - 1):
                    G[x, y, z] = SMOOTH if y < foot - 1 else COURSING
                    SPRINGS.discard((x, y, z))
        lk.arc_nc(np.array([mid[0], RIVER + 1.29 + .06 * i, mid[1]]), X_AX * (r + .42), Z_AX * (r + .42), UP, 0, 360, .40, .50, 'bronze', n_seg=32)


def door_wall():
    for p in [p for p in G if 311 < p[0] < 327 and 83 < p[1] < 90 and 41 < p[2] < 45 and G[p] in (RED, CAVE)]:
        G[p] = SMOOTH                                                          # the wall that the Plort door stands in is of stone


def door_arch():
    """the bronze arch before the Plort door, SR2's shape: the upper half of the broad round frame, and straight down to the ground on both sides"""
    x, y, z = DOOR[0] + 3, DOOR[1] - 3, DOOR[2] - 1                            # the frame's cell 0, 0: it looks north, so its columns run west
    for (cx, cy), cell in ARCH.items():
        G[x - cx, y + cy, z] = f'mcslime:labyrinth_brass_ring_d7w14[cell={cell},facing=north]'
    for h in (y + 1, y + 2):
        G[x, h, z] = 'mcslime:labyrinth_brass_band[facing=north,shape=straight,turn=1,width=14]'
        G[x - 6, h, z] = 'mcslime:labyrinth_brass_band[facing=north,shape=straight,turn=3,width=14]'


def platform(look):
    """the broken platform high in the west; under it a thin fall of lava"""
    for (x, z), foot in look.items():
        if x > 313:
            G[x, foot - 1, z] = COURSING
            G[x, foot - 2, z] = SMOOTH
    (x0, x1), foot, (z0, z1) = LEDGE
    for x in span(x0, x1):
        for z in span(z0, z1):
            G[x, foot - 1, z] = COURSING
            G[x, foot - 2, z] = SMOOTH
            for y in span(foot, foot + 2):
                G.pop((x, y, z), None)
    for x, y, z in SPOUT:
        for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1), (0, 0)):
            G[x + a, y + 1, z + b] = COURSING
            G[x + a, y, z + b] = SMOOTH
    for p in SPOUT:
        for y in span(RIVER + 1, p[1]):                                        # SR2's old wall stands in the way
            G.pop((p[0], y, p[2]), None)
        SPRINGS.add(p)


def big_fall():
    """it comes out of a steel collar in the roof; the springs lie in the rock"""
    x0, z0 = FALL
    for x in span(x0 - 3, x0 + 2):
        for z in span(z0 - 3, z0 + 2):
            for y in (91, 92, 93):
                G[x, y, z] = CAVE
    for x in (x0 - 1, x0):
        for z in (z0 - 1, z0):
            del G[x, 92, z], G[x, 91, z]
            SPRINGS.add((x, 92, z))
    for y, r in ((90.6, 1.78), (89.9, 1.74), (89.35, 1.90)):
        lk.arc_nc(np.array([x0, y, z0], float), X_AX * r, Z_AX * r, UP, 0, 360, .24 if r < 1.9 else .40, .66 if r < 1.9 else .34, 'steel', n_seg=16)


def walk(others):
    """on foot, one block up at a time, and over at most two cells of lava"""
    solid = lambda p: p in others or p in G and not re.search('lava\\[|copper_trim|gem_door', G[p])
    free = lambda p: not solid(p) and 'lava[' not in G.get(p, '')
    stand = lambda x, y, z: solid((x, y - 1, z)) and free((x, y, z)) and free((x, y + 1, z))
    goals = {'the hall of falls': (336, 82, -4), 'the table': (346, 81, 5), 'the towers': (318, 84, 41), 'the cave under the floor switch': (324, 84, 48), 'the statue': (387, 80, 11)}
    for home in ((336, 82, -4), (324, 84, 48), (387, 80, 11), (316, 92, 31)):
        assert stand(*home), home
        seen, todo = {home}, [home]
        while todo:
            x, y, z = todo.pop()
            for a in range(-3, 4):
                for b in range(-3, 4):
                    if not 0 < np.hypot(a, b) <= 3.2:
                        continue
                    for up in (1, 0, -1, -2) if home[1] < 90 else (1, 0, -1, -2, -3, -4):
                        q = (x + a, y + up, z + b)
                        if q in seen or not stand(*q):
                            continue
                        line = [(int(np.floor(x + .5 + a * t)), int(np.floor(z + .5 + b * t))) for t in np.linspace(0, 1, 9)]
                        if all(free((i, h, k)) for i, k in line for h in range(max(y, q[1]), max(y, q[1]) + 2)):
                            seen.add(q)
                            todo.append(q)
        print('from', home, {name: goal in seen or min(sum(abs(p[i] - goal[i]) for i in range(3)) for p in seen) for name, goal in goals.items()})


def main():
    trim_count = len(trim.book())
    folder = os.path.join(kit.HERE, '../../src/main/resources/data/mcslime/structure/sr2_bld')
    others = set()
    for name, lo in ORIGIN.items():
        _, P, _, _, _ = check_building.load(os.path.join(folder, name + '.nbt'))
        others |= set(map(tuple, (P + np.array(lo)).tolist()))
    way, look = steps(WAYS), steps((LOOK,), 1.8)
    air = space(others, way, look)
    print('air', int(air.sum()), [(int(np.argwhere(air)[:, i].min() + LO[i]), int(np.argwhere(air)[:, i].max() + LO[i])) for i in range(3)])
    walls(air)
    land(air, way)
    towers(air)
    platform(look)
    big_fall()
    door_wall()
    for p in others & set(G):
        del G[p]
    for p in [p for p in G if p[0] < 338 and p[1] < 87 and p[2] < 2]:          # not into the hall of falls, under its roof
        del G[p]
    for p in [p for p in G if p[2] > 44 and p[1] > 83 and 313 < p[0] < 330 or DOORWAY(p)]:          # the cave under the floor switch keeps its own wall
        del G[p]
    SPRINGS.difference_update(others)
    for p in SPRINGS:
        G.pop(p, None)
    run = lava_flow.settle(set(G) | others, SPRINGS, low=int(LO[1]))
    print('lava', len(run), 'springs', len(SPRINGS), 'run on by itself', [p for p in run if p not in SPRINGS and (p[0], p[2]) not in {(338, 23), (339, 23), (338, 24), (339, 24), (316, 31), (317, 31)}][:12])
    for p, lv in run.items():
        G[p] = f'minecraft:lava[level={lv}]'
    for p in [p for p in G if not any((p[0] + a, p[1] + b, p[2] + c) in G for a, b, c in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)))]:
        del G[p]
    door = set()
    lk.gem_door(G, door, DOOR, 'north')                                        # shut; the Boom statue in the east opens it
    assert not door & others, sorted(door & others)[:4]
    door_arch()
    no = set(run) | others | door
    G.update(trim.place(G, only=lambda c: c not in no and air[at(c)]))
    walk(others)
    lk.ensure_trim_crlf_and_write(trim_count)
    lk.check_coplanar(G, FULL)
    kit.write(NAME, {
        'note': '照 SR2 場景檔蓋的火河。鐵鍊、碎石、破水管、Boom 石像還沒放。',
        'interfaces': [{'to': '熔岩瀑布廳（lava_falls）', 'at': [338, 82, -4], 'foot_y': 82},
                       {'to': '地板開關房地下層（lava_floor_switch）', 'at': [320, 84, 43], 'foot_y': 84, 'note': '圓結晶門，關著，放在本棟的 nbt 裡'},
                       {'to': '中熔岩隧道（lava_mid_tunnel）', 'at': [313, 92, 31], 'foot_y': 92, 'note': '高處的破平台，經石檐和斷柱往下跳，走不回去'},
                       {'to': '地板開關房上層（lava_floor_switch）', 'at': [345, 94, 36], 'note': 'SR2 是不穩定牆，還沒開'},
                       {'to': '隱藏走廊 cellHiddenHallway', 'at': [313, 81, 25], 'note': '青銅門在隱藏走廊那棟裡，由圓塔的開關打開；門後的口 lava_ways_70.py 打通'},
                       {'to': '黃金房隧道', 'at': [392, 83, 12], 'note': '位置不確定，還沒開'}],
        'mechs': [{'kind': 'plort_door（圓結晶門）', 'at': list(DOOR), 'facing': 'north', 'block': 'mcslime:labyrinth_tower_gem_door', 'sr2_node': 'objLabyrinthPlortDoor_Underground'},
                  {'kind': 'plort_statue_boom（Boom 石像）', 'at': [386, 82, 13], 'sr2_node': 'PlortSwitch_Underground', 'note': '餵 Boom 結晶後打開地板開關房地下層的結晶門；還沒放'}]})


DOORWAY = lambda p: 318 <= p[0] <= 322 and 84 <= p[1] <= 88 and p[2] >= 42 or 306 <= p[0] <= 313 and 92 <= p[1] <= 95 and 30 <= p[2] <= 32 or 338 <= p[0] <= 339 and 82 <= p[1] <= 86 and -5 <= p[2] <= 0


if __name__ == '__main__':
    main()
