"""Puts the place of the Boom statue on the tunnel's side of the round door between the gold room's tunnel (lava_gold_tunnel) and the entrance hall.

In SR2 (PlortSwitch_boom_terrariumtunnel, 5 blocks above the floor, right of the door as one comes down the tunnel) the door is first opened from the
tunnel, with a Boom plort. The hall had stairs up to a ledge for the statue on its own side: those go, and its wall is closed. In the tunnel the rock over
the ledge is hollowed out, and a heap of rock in the lava leads up to it. The statue itself stands in lava_entrance_mechs.json.

The door too shows its front, the gem, to the tunnel in SR2, nearly flush with the wall and in a round frame of smooth stone: it is turned round and
moved forward to the tunnel's side of the wall (user 2026-12-29).

Works on the finished structures and gives the same result when it runs again.
Run from the root of the repo, after lava_ways_70.py and before lava_lamps_70.py: python -I -X utf8 scripts/sr2/lava_boom_70.py
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import lava_deep as deep
import lava_kit as lk
import lava_open_70 as opened
from lava_deep import span, CAVE, SMOOTH, COURSING, PAVING

LEDGE = {(x, y, z) for x in span(372, 376) for y in span(98, 101) for z in span(52, 54)} | {(x, y, z) for x in span(372, 376) for y in (102, 103) for z in (53, 54)}
FRONT = {(x, y, z) for z in span(49, 51) for y, x0, x1 in ((98, 373, 378), (99, 373, 378), (100, 374, 378)) for x in span(x0, x1)} - {(373, 99, 49), (374, 100, 49), (378, 100, 49)}
CORNER = {(377, y, z) for y in span(99, 101) for z in (52, 53)} | {(x, y, z) for x in (378, 379) for y in span(99, 101 if x == 378 else 100) for z in (52, 53)}   # seen from before the door too
HOLLOW = LEDGE | FRONT | CORNER
HEAP = {(378, 51): 92, (377, 51): 92, (376, 51): 93, (375, 51): 96, (374, 51): 96, (377, 50): 92, (376, 50): 93, (375, 50): 94, (374, 50): 95, (375, 49): 93, (374, 49): 94, (376, 49): 91, (373, 49): 95}
STAIRS = {(x, y, z) for x in (374, 375) for y in span(93, 97) for z in span(56, 60)} | {(373, y, 56) for y in span(93, 97)}
STATUE = 374, 98, 52                                                           # looks east, up the tunnel
DOOR = 379, 95, 53                                                             # the middle of its front, which looks north
OLD_DOOR = {(x, y, z) for x in span(377, 381) for y in span(93, 97) for z in (56, 57)}
RING = {(376, 93): 8, (376, 94): 10, (376, 95): 12, (376, 96): 14, (376, 97): 18, (377, 97): 17, (377, 98): 23, (378, 98): 22, (379, 98): 21, (380, 98): 20,
        (381, 98): 19, (381, 97): 16, (382, 97): 15, (382, 96): 13, (382, 95): 11, (382, 94): 9, (382, 93): 5}   # the hall's ring round the door, turned round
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
    for p in OLD_DOOR:
        W.pop(p, None)
    for x in span(376, 382):                                                   # the door's frame of smooth stone
        for y in span(93, 98):
            W.pop((x, y, 52), None)
            for z in (53, 54):
                if x in (376, 382) or y == 98:
                    W[x, y, z] = SMOOTH
    lk.gem_door(W, set(), DOOR, 'north')
    for x in span(377, 381):                                                   # one floor from the tunnel to the hall
        for z in span(52, 55):
            W[x, 92, z] = PAVING
    for (x, y), cell in RING.items():
        W[x, y, 52] = 'mcslime:labyrinth_brass_ring_d7[cell=%d,facing=north]' % cell


def tunnel(W, taken):
    kept = {p for p, s in W.items() if p in LEDGE - {STATUE} and 'minecraft:light' in s}
    for p in HOLLOW:
        if p not in kept:
            W.pop(p, None)
    for p in [p for p in W if p[2] >= SPLIT and (p in taken or 377 <= p[0] <= 381 and 93 <= p[1] <= 97)]:   # the ledge's floor and the door are the hall's
        del W[p]
    for (x, z), top in HEAP.items():
        for y in span(91, top):
            if 'minecraft:lava' in W.get((x, y, z), 'minecraft:lava'):
                W[x, y, z] = CAVE
    W[379, 95, 51] = 'minecraft:light[level=12,waterlogged=false]'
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
