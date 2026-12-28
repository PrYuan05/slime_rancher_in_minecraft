"""Lava Depths 7, the hall of lava falls (SR2 zoneLabValleyEntrance_B / cellLavaFalls) at 70%.

One comes in from the tunnel in the middle, high in the south west, onto a ledge. East of it the ground drops to a pool of lava. In the north a
wide fall comes down into the pool from a shelf, whose own lava pours out on both sides of a stone archway: the way to the bell hall.

The walls and the roof are SR2's own rocks, as cells (lava_falls_rocks.npz: 1 red, 2 violet, 3 dark, 4 ruin, 5 sand).
Run from the root of the repo, after lava_mid_tunnel_70.py: python -I -X utf8 scripts/sr2/lava_falls_70.py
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
from dream_kit import G, L, SMOOTH, COURSING, FULL, disc, span

NAME = 'lava_falls'
UP, X_AX, Z_AX = lk.UP, lk.X_AX, lk.Z_AX
RED, CAVE, SAND, COLD = 'mcslime:ember_clay_red', 'mcslime:ss_cave_rock', 'minecraft:packed_mud', 'minecraft:gray_terracotta'
STONE, GLOW = 'mcslime:ember_boulder_rock', f'{L}ember_glass'                  # the rocks one climbs on, lighter as in the tunnel; the pane before the lava
FULL.update({SMOOTH, COURSING, RED, CAVE, SAND, COLD, STONE})
rocks = np.load(os.path.join(kit.HERE, 'lava_falls_rocks.npz'))
LO, K = rocks['lo'], rocks['K']
X, Y, Z = np.meshgrid(*(np.arange(a, a + n) + .5 for a, n in zip(LO, K.shape)), indexing='ij')
POOL, LEDGE, SHELF, ROOF = 79, 89, 96, 105                                     # the pool's lava; where one stands on the ledge; the shelf's lava; the roof
BANDS = ((POOL, 85, ((317, -15), (331, -15), (334, -12), (338, -8), (338, 1), (329, 1), (319, -3), (316, -10))),
         (85, 89, ((313, -13), (318, -15), (331, -15), (334, -9), (332, 1), (318, 3), (311, 0), (311, -9))),
         (89, 97, ((291, -9), (300, -12), (314, -15), (331, -15), (332, -8), (330, 1), (312, 4), (309, 15), (302, 15), (301, 4), (292, 5))),
         (97, ROOF, ((292, -9), (300, -14), (312, -18), (315, -27), (333, -27), (333, -8), (330, 1), (312, 4), (309, 15), (302, 15), (301, 4), (292, 5))))
WAYS = (((305, 93, 8), (304, 93, 6), (304, 89, 1), (303, 89, -5), (308, 90, -7), (309, 93, -10), (309, 96, -13), (313, 97, -15), (317, 97, -19), (318, 97, -23)),   # where one
        ((304, 89, 0), (309, 89, -2), (314, 87, -4), (318, 84, -4), (322, 81, -4), (326, 81, -2), (331, 82, -4), (335, 82, -4)),                             # walks: x, foot, z
        ((309, 97, -14), (305, 98, -15)))
STEP = {(318, 97, -23): 1.8, (335, 82, -4): 2.0}
LIP = (322, 326)                                                               # the fall's first and last cell in x, at z = -15
# the rocks that part the big fall: middle (x, z), top row, how wide, how many rows down to its point
PARTING = (((320.0, -13.5), 96, 2.6, 5), ((328.5, -13.0), 92, 3.0, 5))
STEPS = ((87, 322, 325, -15), (83, 321, 326, -14))                             # row, first and last x, z: where the fall lands and spreads, wider each time
ISLAND = (325.5, -20.5)
DOOR = (325, 98, -28)                                                          # its lowest western cell; 4 wide, 4 high
SANDS = ((291, 306, -1, 12), (306, 314, -16, -10), (301, 309, -12, -5), (308, 315, 4, 11))      # SR2's heaps of sand: x and z
KEEP, SPRINGS = set(), set()
ORIGIN = {'lava_mid_tunnel': (295, 90, 9), 'lava_floor_switch': (296, 82, 27), 'lava_corridor': (296, 90, 66)}
at = lambda p: tuple(np.array(p) - LO)


def fill(mask, state):
    for i, j, k in np.argwhere(mask):
        G[int(i + LO[0]), int(j + LO[1]), int(k + LO[2])] = state


def steps():
    """the cells of the ways, each with where one stands: one block up or down at a time"""
    out = {}
    for way in WAYS:
        for a, b in zip(way, way[1:]):
            n = max(int(np.hypot(b[0] - a[0], b[2] - a[2]) * 2), abs(b[1] - a[1]) * 2, 1)
            for t in np.linspace(0, 1, n + 1):
                x, y, z = (a[i] + (b[i] - a[i]) * t for i in range(3))
                r = STEP.get(b, 1.25) if t > .8 else 1.25
                for p in disc((x + .5, z + .5), r):
                    out[p] = min(out.get(p, 999), int(round(y)))
    return out


def space(others, way):
    near = np.zeros(K.shape, bool)
    for y0, y1, poly in BANDS:
        flat = Path(poly).contains_points(np.stack([X[:, 0, :].ravel(), Z[:, 0, :].ravel()], 1)).reshape(K.shape[0], K.shape[2])
        near |= flat[:, None, :] & (Y > y0) & (Y < y1)
    clear = near & ((K == 0) | (K == 5) & (Y > LEDGE + 1))
    clear |= (X > 318) & (X < 332) & (Z > -27) & (Z < -14) & (Y > SHELF) & (Y < np.where(Z < -20, 110, 105))       # over the shelf
    clear |= (X > LIP[0] - 1) & (X < LIP[1] + 2) & (Z > -15) & (Z < -11) & (Y > POOL) & (Y < 102)   # before the fall
    for (x, z), foot in way.items():
        i, _, k = at((x, 0, z))
        clear[i, foot - LO[1]:foot - LO[1] + 4, k] = True
        clear[i, foot - LO[1] - 2:foot - LO[1], k] = False
    for p in others:
        i = at(p)
        if all(0 <= v < n for v, n in zip(i, K.shape)):
            clear[i] = False
    lab, _ = nd.label(clear)
    air = lab == lab[at((322, 90, -8))]
    keep = np.zeros(K.shape, bool)
    for (x, z), foot in way.items():
        i, _, k = at((x, 0, z))
        keep[i, foot - LO[1]:foot - LO[1] + 4, k] = True
    return nd.binary_opening(air) | air & keep | air & (nd.uniform_filter(air.astype(float), 3) > .42)


def walls(air, way):
    nearest = tuple(nd.distance_transform_edt((K == 0) | (K == 5), return_distances=False, return_indices=True))
    kind = K[nearest]
    votes = np.stack([nd.uniform_filter((kind == n).astype(np.float32), 9) for n in (1, 2, 3, 4)])     # big patches of one stone, no mixture
    kind = np.array((1, 2, 2, 4))[votes.argmax(0)]
    shell = nd.binary_dilation(air, nd.generate_binary_structure(3, 3), iterations=2) & ~air
    fill(shell & (kind == 1), RED)
    fill(shell & (kind == 2), CAVE)
    fill(shell & (kind == 4), SMOOTH)
    sandy = np.zeros((K.shape[0], K.shape[2]), bool)
    for x0, x1, z0, z1 in SANDS:
        sandy |= (((X - (x0 + x1) / 2) / (x1 - x0) * 2.3) ** 2 + ((Z - (z0 + z1) / 2) / (z1 - z0) * 2.3) ** 2 < 1)[:, 0, :]
    for i, j, k in np.argwhere(air & ~np.roll(air, 1, 1)):                     # the ground of the ledge
        x, y, z = (int(v) for v in np.array((i, j, k)) + LO)
        if LEDGE - 1 <= y <= SHELF + 1 and x < 315:
            G[x, y - 1, z] = SAND if sandy[i, k] and (y <= LEDGE + 1 or SHELF <= y) else RED
    for (x, z), foot in way.items():                                           # the rocks one climbs on
        if (x, z) not in PLAIN(way) and air[at((x, foot, z))]:
            G[x, foot - 1, z] = G[x, foot - 2, z] = STONE


def PLAIN(way):
    """where the way lies in the ledge or on the shelf's bank it is ground like the rest"""
    return {p for p, foot in way.items() if foot in (LEDGE, SHELF + 1, 93)}


def lava(air, way):
    """the pool, the shelf with its island, the fall between them"""
    for i, k in np.argwhere(air[:, POOL + 1 - LO[1], :]):
        x, z = int(i + LO[0]), int(k + LO[2])
        if way.get((x, z), 0) in (81, 82) and (x, POOL + 1, z) in G:
            continue
        G[x, POOL - 1, z] = COLD
        SPRINGS.add((x, POOL, z))
    for (x, z), foot in way.items():
        if foot <= 82:
            for y in span(POOL - 1, foot - 1):
                G[x, y, z] = STONE
                SPRINGS.discard((x, y, z))
    island = set(disc(ISLAND, 1.9))
    for x in span(319, 331):
        for z in span(-27, -15):
            if not air[at((x, SHELF + 1, z))]:
                continue
            if x < 321 - (z < -21) or (x, z) in way or z == -15 and not LIP[0] <= x <= LIP[1]:
                G[x, SHELF, z] = G[x, SHELF - 1, z] = RED
                continue
            if z == -15:
                G.pop((x, SHELF, z), None)
                continue
            G[x, SHELF - 1, z] = COLD
            if (x, z) in {(321, -22), (322, -22), (321, -21), (322, -21)}:             # a low stone on the way to the island
                G[x, SHELF, z] = STONE
            elif (x, z) in island:
                G[x, SHELF, z] = G[x, SHELF + 1, z] = STONE
            else:
                SPRINGS.add((x, SHELF, z))


def parting(way):
    """rocks standing out into the fall, wide on top and pointed below: the lava runs down to the left and right of them"""
    kept = {(x, y, z) for (x, z), foot in way.items() for y in range(foot, foot + 4)}
    for mid, top, wide, rows in PARTING:
        for n in range(rows):
            for x, z in disc(mid, max(wide * (1 - n / rows * .85), .75)):
                p = (x, top - n, z)
                if p not in SPRINGS and p not in kept and z >= -15:
                    G[p] = STONE
    for y, x0, x1, z1 in STEPS:
        for x in span(x0, x1):
            for z in span(-15, z1):
                if (x, y, z) not in kept:
                    G[x, y, z] = STONE


def archway():
    """the stone arch of the way to the bell hall, with lava on both sides and the round grate over it"""
    x0, y0, z0 = DOOR
    for x in span(x0 - 6, x0 + 9):
        for y in span(SHELF, ROOF + 6):
            for z in (z0 - 2, z0 - 1, z0):
                G[x, y, z] = SMOOTH if x0 - 2 <= x <= x0 + 5 else CAVE
    for x in span(x0, x0 + 3):
        for y in span(y0, y0 + 3):
            for z in (z0 - 2, z0 - 1, z0):                                     # through to the bell hall (lava_bell)
                del G[x, y, z]
        for z in (z0, z0 + 1, z0 + 2, z0 + 3):
            G[x, SHELF, z] = G[x, SHELF + 1, z] = COURSING if z > z0 else SMOOTH
            SPRINGS.discard((x, SHELF, z))
    mid = np.array([x0 + 2., y0 + 1.95, z0 + .97])
    lk.arc_nc(mid, X_AX * 2.42, UP * 2.42, Z_AX, 0, 180, .84, .70, 'wall90', n_seg=12)
    for s in (-1, 1):
        lk.bar_nc((x0 + 2 + 2.42 * s, y0 + .02, z0 + .95), (x0 + 2 + 2.42 * s, y0 + 1.93, z0 + .95), Z_AX, .82, .66, 'wall80')
    for x in span(x0, x0 + 3):                                                 # the brow over the arch: lava comes out over it and runs off left and right
        G[x, y0 + 5, z0 + 1] = COURSING
        G[x, y0 + 5, z0 + 2] = G[x, y0 + 6, z0 + 2] = SMOOTH
    for x in (x0 - 1, x0 + 4):
        G[x, y0 + 4, z0 + 1] = COURSING
    for x in (x0 + 1, x0 + 2):
        for z in (z0, z0 + 1):
            SPRINGS.add((x, y0 + 6, z))
    for x in (x0 + 1, x0 + 2):                                                 # behind the grate
        for y in (y0 + 8, y0 + 9):
            SPRINGS.add((x, y, z0 - 1))
            G[x, y, z0] = GLOW
            KEEP.add((x, y, z0))
    c = np.array([x0 + 2., y0 + 9., z0 + 1.16])
    lk.arc_nc(c, X_AX * 1.38, UP * 1.38, Z_AX, 0, 360, .46, .30, 'bronze', n_seg=16)
    for s in (-.62, 0, .62):
        h = np.sqrt(1.2 ** 2 - s * s)
        lk.bar_nc((c[0] + s, c[1] - h, c[2]), (c[0] + s, c[1] + h, c[2]), Z_AX, .17, .16, 'bronze')


def walk(others, start=(305, 93, 10)):
    """on foot, one block up at a time, and over at most two cells of lava to the island and the arch"""
    solid = lambda p: p in others or p in G and not re.search('lava\\[|copper_trim', G[p])
    free = lambda p: not solid(p) and 'lava[' not in G.get(p, '')
    stand = lambda x, y, z: solid((x, y - 1, z)) and free((x, y, z)) and free((x, y + 1, z))
    seen, todo = {start}, [start]
    while todo:
        x, y, z = todo.pop()
        for a in range(-3, 4):
            for b in range(-3, 4):
                far = np.hypot(a, b)
                if not far or far > 3.2:
                    continue
                for up in (1, 0, -1, -2):
                    q = (x + a, y + up, z + b)
                    if q in seen or not stand(*q):
                        continue
                    line = [(int(np.floor(x + .5 + a * t)), int(np.floor(z + .5 + b * t))) for t in np.linspace(0, 1, 9)]
                    if all(free((i, h, k)) for i, k in line for h in range(max(y, q[1]), max(y, q[1]) + 2)):
                        seen.add(q)
                        todo.append(q)
    for name, goal in (('the tunnel', (305, 93, 10)), ('the ledge', (303, 89, -5)), ('the fire river', (335, 82, -4)), ('the twisted hallway', (305, 98, -15)), ('the bank of the shelf', (318, 97, -23)), ('the archway', (326, 98, -26))):
        d = min(sum(abs(p[i] - goal[i]) for i in range(3)) for p in seen)
        print('to', name, d <= 2, d)
        assert d <= 2, name


def main():
    trim_count = len(trim.book())
    others = set()
    folder = os.path.join(kit.HERE, '../../src/main/resources/data/mcslime/structure/sr2_bld')
    for name, lo in ORIGIN.items():
        _, P, _, _, _ = check_building.load(os.path.join(folder, name + '.nbt'))
        others |= set(map(tuple, (P + np.array(lo)).tolist()))
    way = steps()
    air = space(others, way)
    print('air', int(air.sum()), [(int(np.argwhere(air)[:, i].min() + LO[i]), int(np.argwhere(air)[:, i].max() + LO[i])) for i in range(3)])
    walls(air, way)
    lava(air, way)
    parting(way)
    archway()
    shared = others & set(G)
    assert not shared & (KEEP | SPRINGS)
    for p in shared:
        del G[p]
    G.pop((306, 93, -1), None)                                                 # a single cell of rock left hanging in the air
    for p in [p for p in G if p[0] >= 338 and 82 <= p[1] <= 86 and -5 <= p[2] <= 0]:               # the way to the fire river (lava_river)
        del G[p]
    for p in SPRINGS:
        G.pop(p, None)
    run = lava_flow.settle({p for p, v in G.items() if 'copper_trim' not in v} | others, SPRINGS, low=int(LO[1]))
    out = [p for p in run if p not in SPRINGS and not (p[2] >= -15 and p[0] in span(LIP[0] - 2, LIP[1] + 2) and p[2] < -11) and p[2] > -27]
    print('lava', len(run), 'springs', len(SPRINGS), 'run on by itself', len(out), out[:12])
    for p, lv in run.items():
        G[p] = f'minecraft:lava[level={lv}]'
    print('at the arch', sorted(p for p in run if p[2] >= -28 and p[2] <= -25 and p[1] in (99, 103, 104)))
    for y in (95, 91, 87, 83):
        print('fall', y, sorted((p[0], p[2]) for p in run if p[1] == y and p[2] > -16))
    no = KEEP | set(run) | others
    G.update(trim.place(G, only=lambda c: c not in no))
    walk(others)
    print('and back from the lowest place')
    walk(others, (334, 82, -4))
    walk(others, (326, 98, -26))
    lk.ensure_trim_crlf_and_write(trim_count)
    lk.check_coplanar(G, FULL)
    kit.write(NAME, {
        'note': '照 SR2 場景檔蓋的熔岩瀑布廳。燈、樹、植物、暗影收集器、結晶收集器、鐵鍊、碎石、不穩定牆還沒放。',
        'interfaces': [{'to': '中熔岩隧道（lava_mid_tunnel）', 'at': [305, 93, 9], 'foot_y': 93},
                       {'to': '鐘房 cellLavaSwitchRoom', 'at': [326, 98, -28], 'foot_y': 98, 'note': '石拱門（lava_bell）'},
                       {'to': '火河 cellLFireRiver', 'at': [338, 82, -4], 'foot_y': 82, 'note': 'lava_river'},
                       {'to': '扭曲走廊 cellTwistedHallway', 'at': [304, 98, -16], 'foot_y': 98, 'note': '暫時封住'}],
        'mechs': [{'kind': 'unstable_wall（不穩定牆）', 'at': [325, 98, -28], 'sr2_node': 'Discordant Wall', 'note': '在石拱門裡，還沒放'},
                  {'kind': 'shadow_plort_collector（暗影收集器）', 'at': 'SR2 ShadowPlortDial', 'note': '還沒放'}]})


if __name__ == '__main__':
    main()
