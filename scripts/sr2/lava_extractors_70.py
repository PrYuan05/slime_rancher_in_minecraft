"""Lava Depths 17 and 18, the lava extractors and the twisted hallway (SR2 zoneLabValleyEntrance_B / cellLavaExtractors, cellTwistedHallway) at 70%.

The greatest hall of the zone: round towers stand in a lake of lava, joined by stone bridges and stairs. On four of them lava falls from a stone
spout in the roof into a round basin; a fifth fall comes out of the mouth of a giant stone slime. One comes in from the round tower of the lower maze
in the south, or by the twisted hallway from the hall of falls in the east.

Run from the root of the repo, after lava_lower_70.py: python -I -X utf8 scripts/sr2/lava_extractors_70.py
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import brass_kit
import copper_trim as trim
import lava_deep as deep
import lava_kit as lk
from lava_deep import G, SMOOTH, COURSING, GLASS, CAVE, UP, X_AX, Z_AX, span, disc

NAMES = ('lava_extractors', 'lava_twisted_hall')
MILL, HALL = 1, 2
LAKE = 75
ROOM = ((262, -72), (245, -71), (230, -66), (210, -62), (206, -52), (207, -42), (221, -38), (224, -28), (236, -14), (243, -2), (254, 4), (277, 4), (277, -6), (275, -16), (270, -28),
        (268, -40), (271, -50), (266, -61))
# middle, radius, foot. Whole numbers for the middle and few radii: their rims then share their parts
TOWERS = (((246, -63), 10.5, 88), ((248, -55), 7.5, 87), ((260, -32), 7.5, 87), ((235, -31), 7.5, 91), ((249, -9), 8.5, 90), ((265, -6), 8.5, 87), ((265, 5), 10.5, 90))
WELLS = (((247, -62), 88, 106), ((235, -31), 91, 109), ((260, -32), 87, 105), ((249, -10), 90, 108))      # basins: middle, foot, the mouth of the spout over it
BRIDGES = (((256, 87, -38), (250, 87, -49)), ((262, 87, -25), (264, 87, -14)), ((253, 87, -31), (248, 87, -31), (243, 91, -31), (241, 91, -31)),
           ((269, 86, -48), (266, 86, -47), (263, 86, -42), (262, 87, -38)))
FLIGHT = ((265, 87, -11), (265, 87, -10), (265, 90, -6), (265, 90, -4))        # the wide stairs in the south
LEDGE = ((237, 91, -37), (237, 93, -40), (233, 95, -41), (229, 95, -39), (224, 95, -36), (220, 96, -38), (216, 96, -43), (216, 96, -49), (219, 96, -52))      # round the smaller statue
TWISTED = ((299, 90, -15), (296, 90, -19), (292, 90, -25), (288, 89, -32), (284, 88, -38), (279, 88, -43), (274, 87, -46), (269, 86, -48))
PANES = ((282, -31), (286, -26), (292, -17))                                   # lava behind glass in the wall of the hallway
STATUES = (((229, 93, -58), 16.6, 13, 4, -4), ((225, 92, -46), 10.9, 13, 1, 11))      # foot, width, turn, tilt, roll as SR2's; the great one spits lava


def main():
    count = len(trim.book())
    s = deep.Space('lava_extractors_rocks.npz', ('lava_hidden_hall', 'lava_maze', 'lava_cave_b', 'lava_tunnel_a', 'lava_tunnel_b'))
    s.off((250, 277), (80, 110), (4, 11))                                      # the way to the round tower of the maze
    s.off((293, 309), (80, 110), (-14, 11))                                    # the hall of falls
    hallway(s)
    hall(s)
    s.shell()
    for x, z in PANES:
        pane(s, x, z)
    trims(s)
    out = s.run()
    print('lava', len(out), 'springs', len(s.springs))
    deep.kit.no_pits(False)
    goals = {'the maze': (267, 90, 3), 'the hall of falls': (299, 90, -15), 'the middle tower': (260, 87, -38), 'the north tower': (248, 87, -54), 'the west tower': (240, 91, -31),
             'the south tower': (249, 90, -4), 'the statues': (218, 96, -51)}
    deep.walk(s, [(267, 90, 3), (299, 90, -15), (218, 96, -51)], goals)
    deep.finish(s, NAMES, ABOUT, count)


def hallway(s):
    s.way(HALL, TWISTED, 2.75, 5, SMOOTH)
    for (x, y, z), t in list(G.items()):
        if t == SMOOTH and s.air[s.at((x, y + 1, z))]:
            G[x, y, z] = COURSING
    deep.frames(s, TWISTED, (4, 10, 16, 22, 28, 34, 40))
    guard = deep.nd.binary_dilation(s.air, deep.BOX, iterations=2) & ~s.air & (s.X > 269)
    s.K[guard] = 4
    s.S[guard] = 0


def hall(s):
    print('the hall', int(s.cave(MILL, ROOM, 74, 131, (255, 95, -30)).sum()))
    for way in BRIDGES:
        cells = s.way(MILL, way, 2.2, 5, SMOOTH)
        for (x, z), foot in cells.items():
            G[x, foot - 1, z] = COURSING
    s.way(MILL, LEDGE, 1.9)
    statues(s)
    done = {}
    for mid, r, foot in TOWERS:                                                # the later one stands before the earlier one where they meet
        for p in disc(mid, r):
            done[p] = max(foot, done.get(p, 0))
    flight = s.way(MILL, FLIGHT, 4.5, 5, SMOOTH)
    done.update({p: foot for p, foot in flight.items() if p in done and p[1] > -11 and p[1] < -4})
    for (x, z), foot in done.items():
        for y in span(LAKE - 2, foot + 5):
            p = (x, y, z)
            if not s.has(p) or p in s.others:
                continue
            i = s.at(p)
            if y < foot:
                G[p] = COURSING if y == foot - 1 else SMOOTH
                s.air[i] = s.stay[i] = False
                s.firm[i] = True
            elif s.K[i] != 4 or y < foot + 2:                                  # rubble goes, pillars stay
                s.firm[i] = False
                if s.inside(ROOM)[i[0], 0, i[2]]:
                    s.air[i] = s.stay[i] = not s.theirs[i]
                    s.whose[i] = MILL
    s.level(MILL)
    print('the lake', s.pool(ROOM, LAKE))
    for hole in ((s.X < 234.5) & (s.Z < -48) & (s.Y < 91), (s.X < 223) & (s.Z < -41) & (s.Y < 95)):       # no holes behind the statues
        hole &= s.Y > LAKE + 1
        s.fill(hole & s.air, CAVE)
        s.air &= ~hole
    for mid, foot, mouth in WELLS:
        well(s, mid, foot, mouth)


def statues(s):
    """two giant stone slimes on the rock in the north-west. The mouth of the great one is full of lava, which falls before it into the lake"""
    for at, size, turn, tilt, roll in STATUES:
        seat = (np.hypot(s.X - at[0] - .5, s.Z - at[2] - .5) < size * .42) & (s.Y < at[1]) & (s.Y > at[1] - 4) & ~s.theirs     # no hollow under it
        s.fill(seat & s.air, CAVE)
        s.air &= ~seat
        s.stay &= ~seat
        s.firm |= seat
        side, up, front, out = deep.statue(s, MILL, 'laughing', at, size, turn, tilt, roll)
        if size < 12:
            continue
        mouth = (abs(side) < .175) & (up > .31) & (up < .535 - .045 * np.exp(-side ** 2 / .008)) & (front > .2) & (out > -.115) & (out < .05)
        fall = (abs(side) < .17) & (up < .40) & (front > .2) & (out > .01) & (out < .05) & (s.Y > LAKE)
        below = (abs(side) < .17) & (front > .2) & (np.hypot(side, front) > .51) & (np.hypot(side, front) < .56) & (up <= .40) & (s.Y > LAKE)
        s.open(mouth | fall | below, MILL, True)
        s.firm &= ~(mouth | fall | below)
        s.springs |= {tuple(int(v) for v in p + s.lo) for p in np.argwhere(mouth)}


def well(s, mid, foot, mouth):
    """a round basin, and the spout over it that hangs down from the roof"""
    for x, z in disc(mid, 3):
        near = np.hypot(x + .5 - mid[0], z + .5 - mid[1])
        for y in span(foot, foot + 1):
            G.pop((x, y, z), None)
            s.air[s.at((x, y, z))] = True
        if near < 2.2:
            G[x, foot, z] = SMOOTH
            s.springs.add((x, foot, z))
        else:
            G[x, foot, z] = COURSING
            s.air[s.at((x, foot, z))] = False
    for x, z in disc(mid, 1.5):                                                # nothing stands in the way of the fall
        for y in span(foot + 1, mouth):
            G.pop((x, y, z), None)
            s.air[s.at((x, y, z))] = True
            s.whose[s.at((x, y, z))] = MILL
    for x, z in disc(mid, 2.9):
        core = mid[0] - 1 <= x <= mid[0] and mid[1] - 1 <= z <= mid[1]
        for y in span(mouth, mouth + 24):
            p = (x, y, z)
            if not s.has(p) or y > mouth + 3 and not s.air[s.at(p)]:
                break
            if core and y <= mouth + 1:
                if y == mouth + 1:
                    s.springs.add(p)
                continue
            G[p] = COURSING if (y - mouth) % 6 == 0 else SMOOTH
            s.air[s.at(p)] = False


def pane(s, x, z):
    """a flat niche in the slanting wall: a stone frame, glass two wide, lava behind and SR2's bronze grate (two rings and bars) before it"""
    rows = span(z - 1, z + 2)
    foot = 90 if x > 290 else 89
    plane = min(next(a for a in range(x + 6, x - 12, -1) if s.air[s.at((a + 1, foot + 2, b))] and s.whose[s.at((a + 1, foot + 2, b))] == HALL and not s.air[s.at((a, foot + 2, b))]) for b in rows)
    for b in rows:
        for y in span(foot - 1, foot + 5):
            for a in span(plane + 1, plane + 5):
                p = (a, y, b)
                if s.air[s.at(p)] or y in (foot - 1, foot + 5):
                    continue
                G.pop(p, None)
                s.air[s.at(p)], s.whose[s.at(p)] = True, HALL
            for a in (plane - 2, plane - 1, plane):
                G[a, y, b] = COURSING if a == plane else SMOOTH
                s.air[s.at((a, y, b))] = False
    for b in (z, z + 1):
        for y in span(foot, foot + 4):
            G[plane, y, b] = GLASS
            s.springs.add((plane - 1, y, b))
    face, mid = plane + 1.12, z + 1.0
    for y in (foot + .95, foot + 4.05):
        lk.arc_nc(np.array([face, y, mid]), Z_AX * .74, UP * .74, X_AX, 0, 360, .15, .12, 'bronze', n_seg=16, jitter=.02)
    for off in (-.89, .89):
        lk.bar_nc((face + .07, foot + .1, mid + off), (face + .07, foot + 4.9, mid + off), X_AX, .14, .14, 'bronze')
    for off in (-.42, 0, .42):
        lk.bar_nc((face + .045, foot + 1.6, mid + off), (face + .045, foot + 3.4, mid + off), X_AX, .10, .11, 'bronze')


def trims(s):
    for mid, r, foot in TOWERS:                                                # a hoop round each tower, under its upper course of stone: the shared band, it follows the steps of the wall
        k, y = int(r) + 3, foot - 2
        off = lambda m, q, x, z: np.hypot(x + .5 - m[0], z + .5 - m[1]) - q
        wall = {(x, z) for x, z in disc(mid, r + 1.3) if G.get((x, y, z)) in (SMOOTH, COURSING)                    # it stands up to a block outside the circle;
                and all(off(mid, r, x, z) <= off(m, q, x, z) for m, q, f in TOWERS if f > y)}                      # where two towers meet, each stone belongs to the nearer one
        wall |= {(x, z) for x, z in disc(mid, r + 1.3) if (x, y, z) in G and sum((x + a, z + b) in wall for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))) > 1}   # rock in a corner of it
        n = brass_kit.hoop(G, lambda x, z: (x, z) in wall, y, (mid[0] - k, mid[0] + k, mid[1] - k, mid[1] + k), int(2 * r),
                           free=lambda x, z: s.has((x, y, z)) and s.air[s.at((x, y, z))])
        print('hoop round', mid, 'cells', n)
    for mid, foot, mouth in WELLS:
        c = np.array([mid[0], 0, mid[1]], float)
        lk.arc_nc(c + UP * (mouth + .45), X_AX * 3.1, Z_AX * 3.1, UP, 0, 360, .40, .8, 'bronze', n_seg=24)
        grate(s, mid, foot, c + UP * foot)


def grate(s, mid, foot, c):
    """SR2's round grate (labyGrateLava_FullCircle): it lies flat on the floor round the basin, and lava glows through its slots"""
    for x, z in disc(mid, 5):
        if 3.4 < np.hypot(x + .5 - mid[0], z + .5 - mid[1]) < 4.55 and G.get((x, foot - 1, z)) == COURSING and s.air[s.at((x, foot, z))]:
            G[x, foot - 1, z] = GLASS
            s.springs.add((x, foot - 2, z))
            G[x, foot - 3, z] = SMOOTH
    lk.arc_nc(c + UP * .055, X_AX * 3.5, Z_AX * 3.5, UP, 0, 360, 1.0, .23, 'bronze', n_seg=24)
    lk.arc_nc(c + UP * .045, X_AX * 5.02, Z_AX * 5.02, UP, 0, 360, .42, .19, 'bronze', n_seg=48)
    for i in range(24):
        a = np.radians(15 * i + 7.5)
        ray = np.cos(a) * X_AX + np.sin(a) * Z_AX
        lk.bar_nc(c + UP * .04 + ray * 3.93, c + UP * .04 + ray * 4.87, UP, .84, .13, 'bronze', max_len=1.0)


LEFT = '燈、鐵鍊、植物、花盆、碎石和暗影收集器還沒放。'
ABOUT = {
    'lava_extractors': {'note': '照 SR2 場景檔蓋的熔岩抽取廠。' + LEFT,
                        'interfaces': [{'to': '下層迷宮圓塔（lava_maze）', 'at': [267, 90, 3], 'foot_y': 90}, {'to': '扭曲走廊（lava_twisted_hall）', 'at': [269, 86, -48], 'foot_y': 86}],
                        'mechs': [{'kind': 'shadow_plort_collector（暗影收集器）', 'at': [219, 96, -53], 'sr2_node': 'ShadowPlortDial', 'note': '還沒放'}]},
    'lava_twisted_hall': {'note': '照 SR2 場景檔蓋的扭曲走廊。' + LEFT,
                          'interfaces': [{'to': '熔岩瀑布廳（lava_falls）', 'at': [299, 90, -14], 'foot_y': 90, 'note': '天然石拱'}, {'to': '熔岩抽取廠（lava_extractors）', 'at': [269, 86, -48], 'foot_y': 86}]}}

if __name__ == '__main__':
    main()
