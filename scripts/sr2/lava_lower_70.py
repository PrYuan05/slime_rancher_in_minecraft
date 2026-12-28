"""Lava Depths 12 to 16, the lower caves (SR2 zoneLabValleyEntrance_B / cellHiddenHallway, cellLowerCaveMaze, _B, _Tunnel_A, _Tunnel_B) at 70%.

From the river's round towers a bronze door leads into the hidden hallway, a stone passage that climbs west to a second bronze door. Behind it stands
a round domed tower with a switch in the middle; its north door goes to the lava extractors, a winding passage in the south west down into the cave.
The cave climbs east to the bronze gate of the floor switch hall. South of it a lake of lava with a broken steel pipe, through which one crawls into
the main room, and past a stone arch a cave with two pools and three falls of lava.

Run from the root of the repo, after lava_open_70.py: python -I -X utf8 scripts/sr2/lava_lower_70.py
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import copper_trim as trim
import lava_deep as deep
import lava_kit as lk
from lava_deep import G, SMOOTH, COURSING, STEEL, STONE, CAVE, GLASS, RED, UP, X_AX, Z_AX, span

NAMES = ('lava_hidden_hall', 'lava_maze', 'lava_cave_b', 'lava_tunnel_a', 'lava_tunnel_b')
HALL, MAZE, CAVE_B, TUNNEL_A, TUNNEL_B = range(1, 6)
HALLWAY = ((308, 82, 24), (301, 82, 24), (295, 83, 23), (289, 85, 22), (284, 87, 20), (280, 89, 18), (277, 90, 17), (276, 90, 17))
FRAMES = (305, 300, 294, 288, 283)                                             # x of the stone portals in it
TOWER = (267.5, 14.5), 6.8, 90, 98                                             # middle, radius, foot, where its dome begins
DOORS = (((275, 92, 17), 'west'), ((309, 84, 24), 'east'))
WINDING = ((263, 90, 17), (260, 90, 19), (257, 90, 21), (255, 90, 24), (254, 90, 27), (254, 91, 30), (256, 92, 32), (260, 92, 33))
NORTH = ((267, 90, 9), (267, 90, 3))
B_WAY = ((260, 92, 33), (265, 92, 36), (272, 92, 38), (277, 94, 39), (281, 96, 42), (286, 97, 44), (288, 99, 47), (291, 101, 50), (295, 101, 54), (300, 101, 54), (304, 101, 55))
A_WAY = ((265, 92, 41), (262, 91, 44), (259, 91, 47))
A_STONES = ((257, 91, 50), (255, 91, 53), (266, 91, 53), (262, 91, 51))
TUBE = ((254, 53), (253, 57), (252, 61), (252, 62))                            # the pipe's middle from the lake to the main room
AB_WAY = ((285, 97, 44), (285, 98, 48), (286, 98, 52), (289, 98, 56), (291, 99, 60), (292, 99, 64))
WEST_WAY = ((281, 98, 55), (280, 98, 59), (279, 98, 63), (277, 98, 66), (273, 98, 65), (269, 97, 61), (268, 97, 58))
CAVES = ((255, 28), (262, 24), (272, 24), (284, 32), (291, 42), (299, 47), (305, 47), (305.9, 60), (298, 62), (299, 68), (290, 70), (279, 69), (272, 67), (262, 63), (247, 61.9), (246, 54), (250, 46), (257, 40), (254, 34))
SOUTH_WEST = ((240, 44), (263, 44), (270, 45.5), (276, 50), (275, 62), (262, 64), (240, 64))
SOUTH_EAST = ((276, 47), (283, 47.5), (290, 49.5), (299, 60), (299, 72), (276, 72), (274, 62), (276, 55))
RIVER = ((279, 50), (281, 54), (284, 58), (285, 61))                            # between two banks, from the fall at the back to the edge of the lower lake
POND = ((281, 66), (285, 66))
OUT = ((286, 94, 67), (288, 95, 66), (289, 96, 65), (290, 97, 64), (291, 98, 63))                 # and back up from the lower lake
LAKE = ((236, 40), (276, 40), (276, 63), (236, 63))
UPPER, LOWER = ((272, 45), (293, 45), (293, 62.5), (272, 62.5)), ((272, 59), (293, 59), (293, 73), (272, 73))


def main():
    count = len(trim.book())
    s = deep.Space('lava_lower_rocks.npz')
    s.off((306, 316), (99, 111), (46, 64))                                     # behind the gate of the floor switch hall
    s.off((238, 262), (86, 111), (62, 84))                                     # the main room
    keep = set()
    hallway(s)
    tower(s)
    guard = deep.nd.binary_dilation(s.air, deep.BOX, iterations=2) & ~s.air
    s.K[guard & (s.whose == 0) & (s.Y < 104)] = 4                              # these two are built, not grown: stone all round
    s.S[guard] = 0
    caves(s)
    pools(s)
    s.shell()
    for p in [p for p in G if p[2] < 4]:                                       # open to the lava extractors
        del G[p]
    pipe(s)
    trims(s)
    for mid, facing in DOORS:
        stand_door(s, keep, mid, facing)
    out = s.run()
    print('lava', len(out), 'springs', len(s.springs))
    G[267, 90, 14] = f'{deep.kit.L}portal_switch[active=false,facing=south,lift=up]'
    homes = [(307, 82, 24), (277, 90, 17), (272, 90, 14), (303, 101, 55), (267, 97, 60)]
    goals = {'the maze': (263, 90, 14), 'the extractors': (267, 90, 4), 'the gate': (303, 101, 55), 'the pipe': (252, 91, 60), 'the arch': (277, 98, 66), 'the pools': (291, 98, 62)}
    deep.walk(s, homes[:2], {'the first door': (307, 82, 24), 'the second door': (277, 90, 17)})
    deep.walk(s, homes[2:], goals)
    deep.finish(s, NAMES, ABOUT, count, keep)


def hallway(s):
    s.way(HALL, HALLWAY, 2.75, 5, SMOOTH)
    for (x, y, z), t in list(G.items()):
        if t == SMOOTH and s.air[s.at((x, y + 1, z))]:
            G[x, y, z] = COURSING
    for x in FRAMES:                                                           # a portal: two pillars and a lintel
        col = s.air[x - s.lo[0]]
        js, ks = np.where(col)
        mid = (ks.min() + ks.max()) / 2
        for j, k in zip(js, ks):
            top = max(js[ks == k])
            if abs(k - mid) > 2 or j == top:
                p = (x, int(j + s.lo[1]), int(k + s.lo[2]))
                s.air[s.at(p)] = s.stay[s.at(p)] = False
                G[p] = COURSING if j == top else SMOOTH


def tower(s):
    (mx, mz), r, foot, high = TOWER
    far = np.hypot(s.X - mx, s.Z - mz)
    dome = (far / r) ** 2 + (np.maximum(s.Y - high, 0) / 5.2) ** 2 < 1
    s.open((s.Y > foot) & dome, MAZE, True)
    s.way(MAZE, NORTH, 2.3, 4, COURSING)
    s.way(MAZE, WINDING, 1.9, 6, COURSING)
    for p in deep.disc((mx, mz), r):
        G[p[0], foot - 1, p[1]] = SMOOTH if np.hypot(p[0] + .5 - mx, p[1] + .5 - mz) < 3.2 else COURSING
        G[p[0], foot - 2, p[1]] = SMOOTH


def caves(s):
    for y0, y1, who, poly, seed, sure in ((92, 110, CAVE_B, CAVES, (268, 95, 36), 1), (89, 110, TUNNEL_A, SOUTH_WEST, (262, 94, 50), 1), (92, 110, TUNNEL_B, SOUTH_EAST, (285, 101, 62), 1)):
        if who == CAVE_B:
            poly = [p for p in CAVES]
            cut = s.inside(SOUTH_WEST) | s.inside(SOUTH_EAST)
            held, s.S = s.S, np.where(cut, 0, s.S)
        got = s.cave(who, poly, y0, y1, seed, sure)
        if who == CAVE_B:
            s.S = held
        print(NAMES[who - 1], int(got.sum()))
    s.way(CAVE_B, B_WAY, 1.9)
    s.way(CAVE_B, ((300, 101, 54), (300, 101, 54)), 5.2, 5)
    s.way(TUNNEL_A, A_WAY, 1.8)
    s.way(TUNNEL_B, AB_WAY, 1.6)
    s.way(TUNNEL_B, WEST_WAY, 1.6)
    for who in (CAVE_B, TUNNEL_A, TUNNEL_B):
        s.level(who)
    s.channel(TUNNEL_B, RIVER, 1.7, 96)
    s.channel(TUNNEL_B, POND, 3.0, 93, 7)
    s.way(TUNNEL_B, OUT, 1.2)
    for x, foot, z in A_STONES:
        s.way(TUNNEL_A, ((x, foot, z), (x, foot, z)), 1.2, 3, STONE)


def pools(s):
    print('lakes', s.pool(LAKE, 89), s.pool(UPPER, 96), s.pool(LOWER, 93))
    for x, z, top in ((278, 49, 104), (278, 50, 104)):                         # the fall at the back comes out of the roof
        for y in span(97, top):
            if s.K[s.at((x, y, z))] == 6 or s.air[s.at((x, y, z))] or y > 99:
                s.air[s.at((x, y, z))] = True
                s.whose[s.at((x, y, z))] = TUNNEL_B
        s.springs.add((x, top, z))


def pipe(s):
    """broken off over the lake; it runs on through the rock into the main room (lava_open_70.main_room)"""
    y0, r = 93, 2.3
    line = [tuple(np.array(a) + (np.array(b) - a) * t) for a, b in zip(TUBE, TUBE[1:]) for t in np.linspace(0, 1, 12)]
    cells = {}
    for x, z in line:
        zi = int(np.floor(z))
        cells.setdefault(zi, x)
    for z, x0 in cells.items():
        x0 = round(x0)
        for x in span(x0 - 4, x0 + 3):
            for y in span(y0 - 4, y0 + 3):
                p, far = (x, y, z), np.hypot(x + .5 - x0, y + .5 - y0)
                if p in s.others or not s.has(p):
                    continue
                if far < r:
                    G.pop(p, None)
                    s.air[s.at(p)], s.whose[s.at(p)] = True, TUNNEL_A
                    s.springs.discard(p)
                elif far < r + 1.05:
                    G[p] = STEEL
                    s.air[s.at(p)] = False
                    s.springs.discard(p)


def trims(s):
    (mx, mz), r, foot, high = TOWER
    mid = np.array([mx, high + .1, mz])
    lk.arc_nc(mid, X_AX * (r - .25), Z_AX * (r - .25), UP, 0, 360, .5, .55, 'bronze', n_seg=32)
    for a in (105, 215, 325):                                                  # the three grates in the floor, lava glowing under glass
        for x, z in deep.disc((mx, mz), r - .4):
            dx, dz = x + .5 - mx, z + .5 - mz
            off = (np.degrees(np.arctan2(dz, dx)) - a + 180) % 360 - 180
            if 4.6 < np.hypot(dx, dz) < 6.2 and abs(off) < 26:
                G[x, foot - 1, z] = GLASS
                s.springs.add((x, foot - 2, z))
                for q in ((x, foot - 3, z), *((x + i, foot - 2, z + k) for i, k in ((1, 0), (-1, 0), (0, 1), (0, -1)))):
                    if q not in s.springs:
                        G.setdefault(q, SMOOTH)
        base = np.array([mx, foot + .08, mz])
        for q, w in ((4.55, .22), (6.25, .22)):
            lk.arc_nc(base, X_AX * q, Z_AX * q, UP, a - 27, a + 27, w, .10, 'bronze', step=.8, jitter=.0156)
        for i in (-26, -8, 10, 25):
            ray = np.array([np.cos(np.radians(a + i)), 0, np.sin(np.radians(a + i))])
            lk.bar_nc(base + ray * 4.70 + UP * .04, base + ray * 6.10 + UP * .04, UP, .2, .10, 'bronze')
    for q in (2.6, 4.5):                                                       # the big grate before the gate of the floor switch hall
        lk.arc_nc(np.array([300.5, 101.08, 55.0]), X_AX * q, Z_AX * q, UP, 0, 360, .3, .10, 'bronze', n_seg=24 if q < 3 else 32, jitter=.0156)
    for z in (53.4,):
        lk.arc_nc(np.array([254, 93, z]), X_AX * 2.55, UP * 2.55, Z_AX, 0, 360, .42, .5, 'steel', n_seg=16)


def stand_door(s, keep, mid, facing):
    fx, fz = {'west': (-1, 0), 'east': (1, 0)}[facing]
    cells = {(mid[0] - fx * b, mid[1] + u, mid[2] + r) for b in (0, 1) for u in span(-2, 2) for r in span(-2, 2)}
    assert not cells & set(s.others), sorted(cells & set(s.others))[:5]
    for b in (0, 1):                                                           # the wall it stands in
        for u in span(-3, 4):
            for r in span(-4, 4):
                p = (mid[0] - fx * b, mid[1] + u, mid[2] + r)
                if p not in cells and p not in s.others:
                    G[p] = SMOOTH
                    s.air[s.at(p)] = False
    for b in (-2, -1, 2, 3):                                                   # and room before and behind it
        for u in span(-2, 1):
            for r in span(-1, 1):
                p = (mid[0] - fx * b, mid[1] + u, mid[2] + r)
                if G.pop(p, None):
                    s.air[s.at(p)] = True
    deep.bronze_door(keep, mid, facing)


LEFT = '燈、鐵鍊、植物、花盆、碎石、水管和石像還沒放。'
ABOUT = {
    'lava_hidden_hall': {'note': '照 SR2 場景檔蓋的隱藏走廊。' + LEFT,
                         'interfaces': [{'to': '火河（lava_river）', 'at': [309, 82, 24], 'foot_y': 82, 'note': '實心青銅門，關著，在本棟的 nbt 裡'},
                                        {'to': '下層迷宮（lava_maze）', 'at': [275, 90, 17], 'foot_y': 90, 'note': '實心青銅門'}],
                         'mechs': [{'kind': 'bronze_door', 'at': [309, 84, 24], 'facing': 'east', 'block': 'mcslime:labyrinth_bronze_door', 'sr2_node': 'labyDoorSolid_bronze (1)', 'note': '由圓塔中央的開關打開'}]},
    'lava_maze': {'note': '照 SR2 場景檔蓋的下層迷宮圓塔。' + LEFT,
                  'interfaces': [{'to': '熔岩抽取廠（lava_extractors）', 'at': [267, 90, 4], 'foot_y': 90}, {'to': '下層岩洞 B（lava_cave_b）', 'at': [259, 92, 33], 'foot_y': 92}],
                  'mechs': [{'kind': 'bronze_door', 'at': [275, 92, 17], 'facing': 'west', 'block': 'mcslime:labyrinth_bronze_door', 'sr2_node': 'labyDoorSolid_bronze'},
                            {'kind': 'portal_switch', 'at': [267, 90, 14], 'sr2_node': 'labySwitchSimple', 'note': '打開兩道青銅門（cellLostHallwaySwitches）'}]},
    'lava_cave_b': {'note': '照 SR2 場景檔蓋的下層岩洞 B。' + LEFT,
                    'interfaces': [{'to': '地板開關房（lava_floor_switch）西邊銅柵門', 'at': [306, 101, 55], 'foot_y': 101}, {'to': '下層隧道 A（lava_tunnel_a）', 'at': [265, 92, 43], 'foot_y': 92},
                                   {'to': '下層隧道 B（lava_tunnel_b）', 'at': [285, 98, 47], 'foot_y': 98}]},
    'lava_tunnel_a': {'note': '照 SR2 場景檔蓋的下層隧道 A。' + LEFT,
                      'interfaces': [{'to': '岩漿主廳（lava_main_room）', 'at': [252, 91, 62], 'foot_y': 91, 'note': '爬鋼管過去，出口在主廳岩漿上方'},
                                     {'to': '下層隧道 B（lava_tunnel_b）', 'at': [275, 98, 65], 'note': '高處的平台，往下跳到岩漿湖的石頭上'}]},
    'lava_tunnel_b': {'note': '照 SR2 場景檔蓋的下層隧道 B。東南端在 SR2 是水管和碎石堵住的，這裡是岩壁。' + LEFT,
                      'interfaces': [{'to': '主入口走廊 / 熔岩階梯', 'at': [300, 98, 70], 'note': 'SR2 用水管和碎石堵住，沒有路'}]}}

if __name__ == '__main__':
    main()
