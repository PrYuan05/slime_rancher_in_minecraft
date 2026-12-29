"""Puts the place of the Boom statue on the tunnel's side of the round door between the gold room's tunnel (lava_gold_tunnel) and the entrance hall.

In SR2 (PlortSwitch_boom_terrariumtunnel, 5 blocks above the floor, right of the door as one comes down the tunnel) the door is first opened from the
tunnel, with a Boom plort. The hall had stairs up to a ledge for the statue on its own side: those go, and its wall is closed. In the tunnel the rock over
the ledge is hollowed out, and a heap of rock in the lava leads up to it. The statue itself stands in lava_entrance_mechs.json.

Works on the finished structures and gives the same result when it runs again.
Run from the root of the repo, after lava_ways_70.py and before lava_lamps_70.py: python -I -X utf8 scripts/sr2/lava_boom_70.py
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import lava_deep as deep
import lava_open_70 as opened
from lava_deep import span, CAVE, SMOOTH, COURSING

LEDGE = {(x, y, z) for x in span(372, 376) for y in span(98, 101) for z in span(52, 54)} | {(x, y, z) for x in span(372, 376) for y in (102, 103) for z in (53, 54)}
FRONT = {(x, y, z) for z in span(49, 51) for y, x0, x1 in ((98, 373, 378), (99, 373, 378), (100, 374, 378)) for x in span(x0, x1)} - {(373, 99, 49), (374, 100, 49), (378, 100, 49)}
CORNER = {(377, y, z) for y in span(98, 101) for z in (52, 53)} | {(x, y, z) for x in (378, 379) for y in span(99, 101 if x == 378 else 100) for z in (52, 53)}   # seen from before the door too
HOLLOW = LEDGE | FRONT | CORNER
HEAP = {(378, 51): 92, (377, 51): 93, (376, 51): 94, (375, 51): 95, (374, 51): 96, (377, 50): 92, (376, 50): 93, (375, 50): 95, (374, 50): 96, (375, 49): 93, (374, 49): 94, (376, 49): 91, (373, 49): 95}
STAIRS = {(x, y, z) for x in (374, 375) for y in span(93, 97) for z in span(56, 60)} | {(373, y, 56) for y in span(93, 97)}
STATUE = 374, 98, 52                                                           # looks east, up the tunnel
SPLIT = 52                                                                     # the hall's structure begins here


def hall(W):
    for p in HOLLOW | STAIRS:
        if 'minecraft:light' not in W.get(p, '') or p == STATUE:
            W.pop(p, None)
    for x in span(372, 376):                                                   # the wall behind the statue
        for y in span(98, 103):
            W[x, y, 55] = SMOOTH
        for z in span(SPLIT, 54):
            W[x, 97, z] = COURSING if (x + z) % 3 else SMOOTH


def tunnel(W, taken):
    kept = {p for p, s in W.items() if p in LEDGE - {STATUE} and 'minecraft:light' in s}
    for p in HOLLOW:
        if p not in kept:
            W.pop(p, None)
    for p in [p for p in W if p[1] == 97 and p[2] >= SPLIT and p in taken]:      # the ledge's floor belongs to the hall's structure
        del W[p]
    for (x, z), top in HEAP.items():
        for y in span(91, top):
            if 'minecraft:lava' in W.get((x, y, z), 'minecraft:lava'):
                W[x, y, z] = CAVE
    for x, y, z in HOLLOW:                                                     # rock where the hollow would look out
        for a, b, c in ((-1, 0, 0), (0, 1, 0), (0, 0, -1)):
            p = x + a, y + b, z + c
            if p not in HOLLOW and p not in taken and p[2] < SPLIT and (b == 1 or p[0] < 374):
                W.setdefault(p, CAVE)


if __name__ == '__main__':
    deep.ORIGIN['lava_gold_tunnel'] = (371, 88, -11)
    opened.change('lava_entrance', hall)
    taken = set(deep.load_building('lava_entrance'))
    opened.change('lava_gold_tunnel', lambda W: tunnel(W, taken))
