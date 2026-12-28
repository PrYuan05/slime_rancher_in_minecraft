"""Lava Depths 19, the tunnel towards the gold room (SR2 zoneLabValleyEntrance / cellValley_GoldRoomTunnel) at 70%.

Behind the north Plort door of the entrance hall stone slabs lie over a lake of lava, into which more lava falls from a pipe that sticks out of the rock.
Red ground then climbs north through a cave, lava to its right and higher up to its left, to the broken wall of the gold room (terr_gold).

Run from the root of the repo, after lava_extractors_70.py: python -I -X utf8 scripts/sr2/lava_gold_tunnel_70.py
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import copper_trim as trim
import lava_deep as deep
import lava_kit as lk
from lava_deep import G, SMOOTH, COURSING, STEEL, RED, UP, X_AX, Z_AX, span, disc

NAMES = ('lava_gold_tunnel',)
TUNNEL = 1
CAVE = ((371, 52), (388, 52), (394, 53), (411, 53), (416, 42), (415, 32), (418, 22), (419, 10), (415, 0), (406, -5), (399, -11), (385, -11), (386, -3), (392, 3), (397, 10), (397, 22), (397, 34), (386, 37), (372, 44))
SLABS = (((379, 93, 55), (381, 93, 50), (383, 93, 47)), ((387, 93, 45), (391, 94, 43), (395, 94, 42)))       # two pieces: one hops over the gap
HOP = (385, 93, 46)
GROUND = ((394, 94, 42), (401, 94, 40), (406, 94, 32), (407, 95, 25), (407, 96, 17), (406, 97, 12), (404, 98, 9), (402, 99, 7), (400, 101, 3), (399, 103, -2), (398, 104, -5), (395, 104, -6))
LAKE = ((371, 53), (396, 53), (411, 53), (416, 42), (415, 34), (398, 34), (386, 36), (371, 43))
STREAMS = ((((411.5, 29), (412, 20), (411, 13)), 93), (((394, 1), (396, 6)), 100))      # beside the way and lower: middle line, row of the lava
SPOUT = (403, 97, 49)                                                         # the mouth of the pipe, over the lake


def main():
    count = len(trim.book())
    s = deep.Space('lava_gold_tunnel_rocks.npz', ('terr_gold',))
    s.off((368, 393), (100, 111), (-14, 1))                                   # the gold room
    s.off((374, 384), (88, 105), (55, 61))                                    # the entrance hall behind its door
    print('the cave', int(s.cave(TUNNEL, CAVE, 90, 112, (385, 97, 44), leave=(4,)).sum()))
    for line, row in STREAMS:
        s.channel(TUNNEL, line, 1.6, row, 5)
    for way in SLABS:
        for (x, z), foot in s.way(TUNNEL, way, 2.3, 5, SMOOTH).items():
            G[x, foot - 1, z] = COURSING
    for x, z in disc((HOP[0] + .5, HOP[2] + .5), 1.0):
        G[x, HOP[1] - 1, z] = COURSING
        s.firm[s.at((x, HOP[1] - 1, z))] = s.firm[s.at((x, HOP[1] - 2, z))] = True
    s.way(TUNNEL, GROUND, 3.2, 5, RED)
    for x, z in disc((401.5, 40.5), 6.5):                                      # the round terrace of red clay in the lake
        for y in span(89, 93):
            if (x, y, z) not in G:
                G[x, y, z] = RED
            s.firm[s.at((x, y, z))] = True
        s.open((abs(s.X - x - .5) < .1) & (abs(s.Z - z - .5) < .1) & (s.Y > 94) & (s.Y < 99), TUNNEL, True)
    basin(s, LAKE, 91)
    s.level(TUNNEL)
    streams = [(((min(p[0] for p in line) - 4, line[0][1] + (3 if line[0][1] > line[-1][1] else -3)), (max(p[0] for p in line) + 4, line[0][1] + (3 if line[0][1] > line[-1][1] else -3)),
                 (max(p[0] for p in line) + 4, line[-1][1] + (3 if line[0][1] < line[-1][1] else -3)), (min(p[0] for p in line) - 4, line[-1][1] + (3 if line[0][1] < line[-1][1] else -3))), row) for line, row in STREAMS]
    print('lakes', s.pool(LAKE, 91), [s.pool(poly, row) for poly, row in streams])
    s.shell()
    spout(s)
    for p in [p for p in G if p[2] > 56]:                                      # the entrance hall has its own wall
        del G[p]
    out = s.run()
    print('lava', len(out), 'springs', len(s.springs), 'lowest', min(p[1] for p in out))
    deep.kit.no_pits(False)
    goals = {'the terrace': (401, 94, 40), 'the bend': (407, 95, 25), 'the climb': (402, 99, 7), 'the gold room': (394, 104, -6)}
    deep.walk(s, [(380, 93, 52), (394, 104, -6)], goals, drop=6)
    deep.finish(s, NAMES, ABOUT, count)


def basin(s, poly, row):
    """down to the lava wherever SR2 has it in the open: neither under the way nor where a rock stands in it"""
    j = row - s.lo[1]
    for i, k in np.argwhere(s.inside(poly)[:, 0, :]):
        up = np.nonzero(s.air[i, j:j + 9, k])[0]
        rock = np.isin(s.K[i, j + 1:j + 4, k], (1, 2, 3, 4)).sum() >= 2
        if len(up) and not rock and not s.firm[i, j:j + up[0] + 1, k].any() and not s.theirs[i, j:j + up[0] + 1, k].any():
            s.K[i, j:j + up[0] + 1, k] = 0
            s.air[i, j:j + up[0] + 1, k] = s.stay[i, j:j + up[0] + 1, k] = True
            s.whose[i, j:j + up[0] + 1, k] = TUNNEL


def spout(s):
    """a round steel mouth in the rock over the lake, lava pouring out of it to the north"""
    x0, y0, z0 = SPOUT
    for z in span(z0, z0 + 4):
        for x in span(x0 - 4, x0 + 3):
            for y in span(y0 - 4, y0 + 3):
                p, far = (x, y, z), np.hypot(x + .5 - x0, y + .5 - y0)
                if far > 3.3 or not s.has(p) or p in s.others:
                    continue
                s.air[s.at(p)] = False
                if far < 2.2 and z < z0 + 3:
                    G.pop(p, None)
                    if z > z0:
                        s.springs.add(p)
                    else:
                        s.air[s.at(p)], s.whose[s.at(p)] = True, TUNNEL
                else:
                    G[p] = STEEL
    for x in span(x0 - 2, x0 + 1):                                             # nothing in the way of the fall
        for z in (z0 - 1, z0 - 2):
            for y in span(91, y0 + 1):
                p = (x, y, z)
                G.pop(p, None)
                s.air[s.at(p)], s.whose[s.at(p)] = True, TUNNEL
    lk.arc_nc(np.array([x0, y0, z0 - .06], float), X_AX * 2.75, UP * 2.75, -Z_AX, 0, 360, .5, .22, 'bronze', n_seg=24)


LEFT = '水管、燈、長矛、植物、石蛋、碎石和暗影收集器還沒放。'
ABOUT = {
    'lava_gold_tunnel': {'note': '照 SR2 場景檔蓋的黃金房隧道。' + LEFT,
                         'interfaces': [{'to': '入口大廳北邊的 Plort 門（lava_entrance）', 'at': [379, 93, 55], 'foot_y': 93}, {'to': '黃金房東南角的破口（terr_gold）', 'at': [395, 104, -6], 'foot_y': 104}],
                         'mechs': [{'kind': 'shadow_plort_collector（暗影收集器）', 'at': [398, 98, 51], 'sr2_node': 'ShadowPlortDial', 'note': '還沒放'}]}}

if __name__ == '__main__':
    main()
