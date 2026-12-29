"""Lava Depths 7, the tunnel in the middle (SR2 zoneLabValleyEntrance_B / cellMidLavaTunnel) at 70%.

A narrow cave of violet rock from the floor switch room north to the hall of lava falls: thick stalagmites on both sides, a floor of red clay
with sand along the walls, and blocks of a fallen ruin. No lava in it.

The rocks and the sand are SR2's own, as cells (lava_mid_tunnel_rocks.npz: 2 rock, 5 sand).
Run from the root of the repo, after lava_floor_switch_70.py: python -I -X utf8 scripts/sr2/lava_mid_tunnel_70.py
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage as nd
import check_building
import dream_kit as kit
from dream_kit import G, SMOOTH, COURSING, FULL, span

NAME = 'lava_mid_tunnel'
RED, CAVE, SAND = 'mcslime:ember_clay_red', 'mcslime:ss_cave_rock', 'minecraft:packed_mud'
STONE = 'mcslime:ember_boulder_rock'                                       # the stalagmites, a little lighter than the walls as in SR2
FULL.update({SMOOTH, COURSING, RED, CAVE, SAND, STONE})
rocks = np.load(os.path.join(kit.HERE, 'lava_mid_tunnel_rocks.npz'))
LO, K = rocks['lo'], rocks['K']
X, Y, Z = np.meshgrid(*(np.arange(a, a + n) + .5 for a, n in zip(LO, K.shape)), indexing='ij')
NORTH, SOUTH, RISE = 9, 37, 20                                                 # the first and last cell in z; north of RISE the floor is a block higher
FOOT = lambda z: 93 if z < RISE else 92                                        # where one stands
PATH = ((305.2, 9, 5.0), (305.4, 16, 5.9), (305.0, 24, 6.1), (305.8, 31, 5.0), (308.6, 37, 3.4))       # the middle: x, z, how far it reaches at most
WAY = 1.35                                                                     # what stays open to walk on, on either side of the middle
PAVED = ((309, 30, 3, 3), (306, 20, 3, 2), (304, 29, 2, 2), (302, 23, 2, 2))   # flat blocks of the ruin in the floor: x, z, how many in x and z
RUINS = ((309, 18, 2, 4, 2), (309, 19, 2, 2, 3), (300, 22, 2, 2, 2), (302, 34, 3, 2, 1), (308, 13, 3, 3, 2), (309, 13, 2, 2, 3), (303, 32, 2, 2, 1))       # x, z, how many in x and z, how high
STAL, POST = (3.0, 2.6, 2.6, 1.6, 1.6, .9), (3.1, 2.6, 2.6, 1.6, 1.6, .9, .9, 1.6, 2.6)      # a stalagmite, and one that meets the roof: radius of each layer
STONES = (((301.0, 18.0), STAL), ((301.5, 28.5), POST), ((302.5, 33.0), STAL[1:]), ((309.2, 25.0), STAL), ((309.6, 14.6), STAL[1:]), ((311.0, 34.0), STAL[1:]), ((300.2, 13.0), STAL[2:]))
ORIGIN = {'lava_corridor': (296, 90, 66), 'lava_floor_switch': (296, 82, 27)}
at = lambda p: tuple(np.array(p) - LO)


def fill(mask, state):
    for i, j, k in np.argwhere(mask):
        G[int(i + LO[0]), int(j + LO[1]), int(k + LO[2])] = state


def along(wide=None):
    near = np.zeros(K.shape, bool)
    for (x0, z0, r0), (x1, z1, r1) in zip(PATH, PATH[1:]):
        t = (((X - x0) * (x1 - x0) + (Z - z0) * (z1 - z0)) / ((x1 - x0) ** 2 + (z1 - z0) ** 2)).clip(0, 1)
        near |= np.hypot(X - x0 - t * (x1 - x0), Z - z0 - t * (z1 - z0)) < (wide or r0 + t * (r1 - r0))
    return near & (Z > NORTH) & (Z < SOUTH)


def space(others):
    ground = np.where(Z < RISE, 93, 92)
    solid = K == 2
    solid = nd.binary_closing(solid, iterations=1) | solid
    clear = along() & (Y > ground) & (Y < 101) & ~solid
    for (x, z), rows in STONES[:5]:                                            # room behind them, so that they stand free of the wall
        foot = int(FOOT(z))
        clear |= (np.hypot(X - x, Z - z) < 4.4) & (Y > foot + 1) & (Y < foot + 7) & (Z > NORTH) & (Z < 34)
    for (x, z), rows in STONES:                                                # SR2's cavePillar01, 02 and caveStal01, 03
        for i, r in enumerate(rows):
            y = int(FOOT(z)) + i
            clear &= ~((np.hypot(X - x, Z - z) < r) & (Y > y) & (Y < y + 1))
    clear |= along(WAY) & (Y > ground) & (Y < ground + 4)
    clear |= (X > 307) & (X < 311) & (Z > 34) & (Z < SOUTH) & (Y > 92) & (Y < 96)
    for p in others:                                                           # what the neighbours have built stays
        i = at(p)
        if all(0 <= v < n for v, n in zip(i, K.shape)):
            clear[i] = False
    lab, _ = nd.label(clear)
    air = lab == lab[at((305, 94, 24))]
    door = air & (along(WAY) & (Y < ground + 4) | (Z > 34))
    return nd.binary_opening(air) | door | air & (nd.uniform_filter(air.astype(float), 3) > .42)


def walls(air):
    shell = nd.binary_dilation(air, nd.generate_binary_structure(3, 3), iterations=2) & ~air
    fill(shell, CAVE)
    for (x, z), rows in STONES:
        for i, r in enumerate(rows):
            y = int(FOOT(z)) + i
            fill(shell & (np.hypot(X - x, Z - z) < r) & (Y > y) & (Y < y + 1), STONE)
    sandy = (K == 5).any(1)                                                    # columns with one of SR2's heaps of sand
    sandy = nd.uniform_filter(sandy.astype(float), 3) > .45
    for i, j, k in np.argwhere(air & ~np.roll(air, 1, 1)):                     # the floor
        x, y, z = (int(v) for v in np.array((i, j, k)) + LO)
        if y > FOOT(z):
            continue
        stone = SAND if sandy[i, k] else RED
        G[x, y - 1, z] = G[x, y - 2, z] = stone
    for k in span(NORTH, 17):                                                  # the bank of sand on the east side by the hall of falls
        row = [i for i in range(K.shape[0]) if air[i, 93 - LO[1], k - LO[2]]]
        for i in row[-2:]:
            if i + LO[0] > 307:
                G[int(i + LO[0]), 93, k] = SAND


def ruins(air):
    keep = along(WAY)
    for x, z, a, b in PAVED:
        for i in range(x, x + a):
            for k in range(z, z + b):
                if air[at((i, FOOT(k), k))]:
                    G[i, FOOT(k) - 1, k] = SMOOTH
    for x, z, a, b, h in RUINS:
        for i in range(x, x + a):
            for k in range(z, z + b):
                for y in range(FOOT(k), FOOT(k) + h):
                    if air[at((i, y, k))] and not keep[at((i, y, k))]:
                        G[i, y, k] = COURSING if h > 2 and y == FOOT(k) + h - 1 else SMOOTH


def walk(others):
    solid = lambda p: p in G or p in others
    stand = lambda x, y, z: solid((x, y - 1, z)) and not solid((x, y, z)) and not solid((x, y + 1, z))
    start = (308, 92, 36)
    assert stand(*start)
    seen, todo = {start}, [start]
    while todo:
        x, y, z = todo.pop()
        for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            for up in (1, 0, -1, -2):
                q = (x + a, y + up, z + b)
                if q not in seen and stand(*q) and (up < 1 or not solid((x, y + 2, z))):
                    seen.add(q)
                    todo.append(q)
    end = [p for p in seen if p[2] == NORTH]
    print('on foot', len(seen), 'to the hall of falls', len(end), sorted(end)[:4], 'narrowest', min(len({p[0] for p in seen if p[2] == z}) for z in span(NORTH, 36)))
    assert end


def main():
    others = set()
    folder = os.path.join(kit.HERE, '../../src/main/resources/data/mcslime/structure/sr2_bld')
    for name, lo in ORIGIN.items():
        _, P, _, _, _ = check_building.load(os.path.join(folder, name + '.nbt'))
        others |= set(map(tuple, (P + np.array(lo)).tolist()))
    air = space(others)
    print('air', int(air.sum()), 'highest', int(np.argwhere(air)[:, 1].max() + LO[1]))
    walls(air)
    ruins(air)
    inside = {tuple(int(v) for v in np.array(p) + LO) for p in np.argwhere(air)}
    print('neighbours in the way', sorted(others & inside)[:8], 'shared', len(others & set(G)))
    assert not others & inside
    for p in others & set(G):
        del G[p]
    for p in [p for p in G if p[2] >= SOUTH]:                                  # the floor switch room's own
        del G[p]
    for p in [p for p in G if p[2] < NORTH]:                                   # the hall of lava falls begins here (lava_falls)
        del G[p]
    for p in [p for p in G if 306 <= p[0] <= 313 and 92 <= p[1] <= 95 and 30 <= p[2] <= 32]:        # the opening high over the fire river (lava_river)
        del G[p]
    kit.no_pits()
    walk(others)
    open_ = [p for p in inside for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))
             for n in [tuple(np.add(p, d).tolist())] if n not in inside and n not in G and n not in others and n[2] < SOUTH - 1]
    print('holes in the shell', len(open_), open_[:6])
    kit.write(NAME, {
        'note': '照 SR2 場景檔蓋的中熔岩隧道：地板開關房往北到熔岩瀑布廳的岩洞。暗影結晶、碎石、植物、沙瀑還沒放。',
        'interfaces': [{'to': '地板開關房（lava_floor_switch）', 'at': [308, 92, 37], 'foot_y': 92},
                       {'to': '熔岩瀑布廳 cellLavaFalls', 'at': [305, 93, 9], 'foot_y': 93, 'note': 'lava_falls'},
                       {'to': '火河 cellLFireRiver', 'at': [313, 92, 40], 'foot_y': 92, 'note': '東牆的口（x 315，z 30..32），往下跳到火河，lava_ways_70.py 打通'},
                       {'to': '隱藏走廊 cellHiddenHallway', 'at': [302, 90, 24], 'note': '西牆腳下，比地面低，還沒開'}],
        'mechs': [{'kind': 'shadow_plort（暗影結晶）', 'at': p, 'sr2_node': 'nodeSlimeSHADOW', 'note': '還沒放'} for p in ([305, 98, 30], [307, 94, 14])]})


if __name__ == '__main__':
    main()
