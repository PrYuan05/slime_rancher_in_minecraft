"""Lava Depths 8, the hall of the big bell (SR2 zoneLabValleyEntrance_B / cellLavaSwitchRoom) at 70%.

A round cave behind the arch of the hall of falls. In the floor a wide bronze ring with slots around a round pool of lava, the big bell over it on a
chain, and a steel pipe under the roof whose two mouths pour lava into the pool.

The rocks and the broken walls are SR2's own, as cells (lava_bell_rocks.npz: 2 violet rock, 4 ruin, 5 sand).
Run from the root of the repo, after lava_falls_70.py: python -I -X utf8 scripts/sr2/lava_bell_70.py
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage as nd
import check_building
import copper_trim as trim
import dream_kit as kit
import lava_flow
import lava_kit as lk
from dream_kit import G, L, SMOOTH, COURSING, FULL, span

NAME = 'lava_bell'
UP, X_AX, Z_AX = lk.UP, lk.X_AX, lk.Z_AX
CAVE, SAND, COLD, GLOW = 'mcslime:ss_cave_rock', 'minecraft:packed_mud', 'minecraft:gray_terracotta', f'{L}ember_glass'
FULL.update({SMOOTH, COURSING, CAVE, SAND, COLD})
rocks = np.load(os.path.join(kit.HERE, 'lava_bell_rocks.npz'))
LO, K = rocks['lo'], rocks['K']
X, Y, Z = np.meshgrid(*(np.arange(a, a + n) + .5 for a, n in zip(LO, K.shape)), indexing='ij')
FOOT, ROOF = 98, 111
C = np.array([328.5, 0., -39.5])                                               # the axis of the room, the pool and the bell
R = np.hypot(X - C[0], Z - C[2])
BELL = (328, 98, -40)                                                          # LabyrinthBigBellBlock: 3 x 6 x 3 cells, this is the middle of the lowest
INNER, OUTER = 4.0, 6.2                                                        # the bronze ring
LEFT, RIGHT = np.array([326.5, 106., -41.5]), np.array([330.5, 104., -37.5])   # the two mouths of the pipe
PIPE_Y = 107.5
DOOR = (325, 98, -30)                                                          # the way in, 4 wide and 4 high; the hall of falls ends here
ORIGIN = {'lava_falls': (293, 77, -30)}
at = lambda p: tuple(np.array(p) - LO)


def fill(mask, state):
    for i, j, k in np.argwhere(mask):
        G[int(i + LO[0]), int(j + LO[1]), int(k + LO[2])] = state


def space(others):
    wide = np.interp(Y, (98, 102, 105, 108, ROOF), (9.6, 9.4, 8.6, 7.4, 5.6))  # a dome, before SR2's rocks are taken out of it
    air = (R < wide) & (Y > FOOT) & (Y < ROOF) & ((K == 0) | (K == 5))
    keep = (R < OUTER + 1.6) & (Y > FOOT) & (Y < 104)                          # one can always walk round the ring
    keep |= (R < 2.2) & (Y > FOOT) & (Y < ROOF)                                # the bell and its chain
    for mouth in (LEFT, RIGHT):
        keep |= (np.hypot(X - mouth[0], Z - mouth[2]) < 1.8) & (Y > FOOT) & (Y < ROOF)
    keep |= (X > LEFT[0]) & (X < RIGHT[0] + 1.8) & (abs(Z - LEFT[2]) < 1.8) & (abs(Y - PIPE_Y) < 1.8)
    keep |= (abs(X - RIGHT[0]) < 1.8) & (Z > LEFT[2]) & (Z < RIGHT[2] + 1.8) & (abs(Y - PIPE_Y) < 1.8)
    keep |= (X > DOOR[0]) & (X < DOOR[0] + 4) & (Z > -36) & (Z < DOOR[2]) & (Y > FOOT) & (Y < FOOT + 4)
    smooth = nd.binary_opening(air) | air & (nd.uniform_filter(air.astype(float), 3) > .45)
    air = smooth | keep
    lab, _ = nd.label(air)
    return lab == lab[at((328, 101, -36))]


def walls(air):
    nearest = tuple(nd.distance_transform_edt((K != 2) & (K != 4), return_distances=False, return_indices=True))
    ruin = nd.uniform_filter((K[nearest] == 4).astype(np.float32), 3) > .5
    shell = nd.binary_dilation(air, nd.generate_binary_structure(3, 3), iterations=2) & ~air
    low = Y < FOOT + 4                                                         # the broken walls stand on the floor, over them there is only rock
    fill(shell, CAVE)
    fill(shell & ruin & low, SMOOTH)
    fill(shell & (K == 4) & low, COURSING)
    floor = shell & (Y < FOOT) & (Y > FOOT - 1) & np.roll(air, -1, 1)
    sandy = nd.uniform_filter((K == 5).any(1).astype(float), 5) > .20
    fill(floor, SMOOTH)
    fill(floor & sandy[:, None, :] & (R > OUTER + .1), SAND)


def pool():
    """the ring with its slots, the round pool inside it"""
    springs = set()
    for x in span(320, 336):
        for z in span(-48, -32):
            r = np.hypot(x + .5 - C[0], z + .5 - C[2])
            if r < INNER + .62:
                G.pop((x, FOOT - 1, z), None)
                G.pop((x, FOOT - 2, z), None)
                G[x, FOOT - 3, z] = COLD
                springs.add((x, FOOT - 2, z))
            elif r < OUTER + .1:
                G[x, FOOT - 1, z] = GLOW                                       # one sees the lava under the slots, but cannot fall in
                G.pop((x, FOOT - 2, z), None)
                G[x, FOOT - 3, z] = COLD
                springs.add((x, FOOT - 2, z))
            if r < OUTER + .1:
                for a in (-1, 0, 1):
                    for b in (-1, 0, 1):
                        G.setdefault((x + a, FOOT - 3, z + b), CAVE)
                        if np.hypot(x + a + .5 - C[0], z + b + .5 - C[2]) >= OUTER + .1:
                            G.setdefault((x + a, FOOT - 2, z + b), CAVE)
    ring = lambda y: C + UP * y
    lk.arc_nc(ring(FOOT - .44), X_AX * (INNER - .02), Z_AX * (INNER - .02), UP, 0, 360, .16, 1.0, 'bronze', n_seg=48)
    lk.arc_nc(ring(FOOT + .11), X_AX * (INNER + .45), Z_AX * (INNER + .45), UP, 0, 360, 1.0, .16, 'bronze', n_seg=32)
    lk.arc_nc(ring(FOOT + .11), X_AX * (OUTER - .26), Z_AX * (OUTER - .26), UP, 0, 360, .46, .16, 'bronze', n_seg=40)
    lk.arc_nc(ring(FOOT + .15), X_AX * (OUTER + .04), Z_AX * (OUTER + .04), UP, 0, 360, .16, .26, 'bronze', n_seg=40)
    lk.arc_nc(ring(FOOT + .07), X_AX * (OUTER + .36), Z_AX * (OUTER + .36), UP, 0, 360, .60, .09, 'bronze', n_seg=48)
    for n in range(36):
        a = np.radians(n * 10 + 5)
        ray = np.cos(a) * X_AX + np.sin(a) * Z_AX
        lk.bar_nc(ring(FOOT + .10) + ray * (INNER + .93), ring(FOOT + .10) + ray * (OUTER - .47), UP, .66, .13, 'bronze')
    return springs


def tube(p0, p1, r, x, y):
    """a round steel pipe from p0 to p1 with a flange at both ends"""
    p0, p1 = np.asarray(p0, float), np.asarray(p1, float)
    long = np.linalg.norm(p1 - p0)
    out = (p1 - p0) / long
    n = max(1, round(long / .9))
    for i in range(n):
        lk.arc_nc(p0 + out * long * (i + .5) / n, x * r, y * r, out, 0, 360, .20, long / n - .02, 'steel', n_seg=16)
    for q in (p0 + out * .22, p1 - out * .22):
        lk.arc_nc(q, x * (r + .14), y * (r + .14), out, 0, 360, .22, .26, 'steel', n_seg=16)


def pipes():
    tube(LEFT, (LEFT[0], ROOF - .1, LEFT[2]), 1.05, X_AX, Z_AX)                # down out of the roof, open below
    tube((LEFT[0] + 1.1, PIPE_Y, LEFT[2]), (RIGHT[0] + 1.1, PIPE_Y, LEFT[2]), .92, UP, Z_AX)   # behind the bell
    tube((RIGHT[0], PIPE_Y + .03, LEFT[2] + .9), (RIGHT[0], PIPE_Y + .03, RIGHT[2] - .9), .98, X_AX, UP)
    tube(RIGHT, (RIGHT[0], ROOF - .1, RIGHT[2]), 1.08, X_AX, Z_AX)
    for n in range(4):                                                         # the lid of its blind end, four plates crossed to a round one
        ray = np.cos(np.pi * n / 4) * UP + np.sin(np.pi * n / 4) * Z_AX
        mid = np.array([RIGHT[0] + .90 + n * .03, PIPE_Y, LEFT[2]])
        lk.bar_nc(mid - ray * .80, mid + ray * .80, X_AX, .66, .10, 'steel', max_len=2.)
    # the springs lie in the rock over the pipes: a spring in the open would run out to its sides, what falls from it does not
    springs = {(326, ROOF, -42), (330, ROOF, -38)}
    for x, y, z in springs:
        G.pop((x, y, z))
    return springs


def bell():
    x, y, z = BELL
    for n in range(12):                                                        # its chain, link by link
        u, v = (X_AX, Z_AX) if n % 2 else (Z_AX, X_AX)
        if y + 6.95 + n * .52 < ROOF:
            lk.arc_nc(np.array([x + .5, y + 6.95 + n * .52, z + .5]), u * .20, UP * .34, v, 0, 360, .12, .13, 'bronze', n_seg=8)
    return {(x + a, y + h, z + b) for a in (-1, 0, 1) for b in (-1, 0, 1) for h in range(6)}


def walk(others):
    solid = lambda p: p in others or p in G and not any(w in G[p] for w in ('lava[', 'copper_trim', 'big_bell'))
    free = lambda p: not solid(p) and 'lava[' not in G.get(p, '')
    seen, todo = {(326, 98, -27)}, [(326, 98, -27)]
    while todo:
        x, y, z = todo.pop()
        for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            for up in (0, 1, -1):
                q = (x + a, y + up, z + b)
                if q not in seen and solid((q[0], q[1] - 1, q[2])) and all(free((q[0], h, q[2])) for h in range(min(y, q[1]) + (up == 1), max(y, q[1]) + 2)):
                    seen.add(q)
                    todo.append(q)
    for name, p in (('the back', (328, 98, -47)), ('the west', (321, 98, -40)), ('the east', (335, 98, -40))):
        print('to', name, p in seen)
        assert p in seen, name


def main():
    trim_count = len(trim.book())
    folder = os.path.join(kit.HERE, '../../src/main/resources/data/mcslime/structure/sr2_bld')
    others = set()
    for name, lo in ORIGIN.items():
        _, P, _, _, _ = check_building.load(os.path.join(folder, name + '.nbt'))
        others |= set(map(tuple, (P + np.array(lo)).tolist()))
    air = space(others)
    walls(air)
    springs = pool()
    springs |= pipes()
    mine = bell()
    for p in others & set(G):
        del G[p]
    for p in [p for p in G if p[2] > -28 or p[2] >= DOOR[2] and DOOR[0] <= p[0] < DOOR[0] + 4 and FOOT <= p[1] < FOOT + 4]:
        del G[p]                                                               # the way through the arch belongs to the hall of falls
    assert not springs & (others | set(G)), springs & (others | set(G))
    run = lava_flow.settle(set(G) | others, springs, low=int(LO[1]))
    print('lava', len(run), 'springs', len(springs), 'run on by itself', sorted(p for p in run if p not in springs and (p[0], p[2]) not in ((325, -42), (330, -38))))
    for p, lv in run.items():
        G[p] = f'minecraft:lava[level={lv}]'
    kit.KEEP.update(mine)
    no = set(run) | others | mine
    G.update(trim.place(G, only=lambda c: c not in no))
    walk(others)
    lk.ensure_trim_crlf_and_write(trim_count)
    lk.check_coplanar(G, FULL)
    kit.write(NAME, {
        'note': '照 SR2 場景檔蓋的大鐘房。冰火花、小鐵鍊、碎石、暗影結晶點還沒放。',
        'interfaces': [{'to': '熔岩瀑布廳（lava_falls）', 'at': [326, 98, -30], 'foot_y': 98, 'note': '石拱門；不穩定牆還沒放'}],
        'mechs': [{'kind': 'big_bell（熔岩區的大鐘）', 'sr2_node': 'labySwitchBell', 'at': list(BELL),
                   'block': 'mcslime:labyrinth_big_bell[color=red,active=false,facing=south]', 'note': '敲響後才算數；上地圖時由程式放'}]})


if __name__ == '__main__':
    main()
