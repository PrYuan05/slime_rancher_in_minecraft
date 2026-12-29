"""Closes the places where one could look, and walk, out of the finished rooms of the Lava Depths.

Works on the finished structures and gives the same result when it runs again.
Run from the root of the repo, after lava_pots_70.py: python -I -X utf8 scripts/sr2/lava_seal_70.py
"""
import glob
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import lava_deep as deep
import lava_open_70 as opened
from lava_deep import span, CAVE, RED, SMOOTH

for name in ('lava_maze', 'lava_gold_tunnel', 'lava_tunnel_a'):
    deep.ORIGIN[name] = tuple(json.load(open(os.path.join(deep.FOLDER, name + '_mechs.json'), encoding='utf-8'))['origin_mod_y100'])

TAKEN = set()                                                                  # every cell that a room beside has something in


def fill(W, p, state):
    if p not in W and p not in TAKEN:
        W[p] = state


def seal(name, act):
    def then(W):
        act(W)
        TAKEN.update(W)
    opened.change(name, then)


def maze(W):
    """the wall on both sides of the round tower's door, to the lava extractors: dressed stone below, rock above as over the hall"""
    for x in span(253, 275):
        for y in span(90, 102):
            for z in (4, 5):
                if not (y < 96 and 263 <= x <= 271):                           # the tower's own doorway
                    fill(W, (x, y, z), SMOOTH if y < 96 else CAVE)


def entrance(W):
    """the rock over the four pots of lava, in the north west beside the dome, and between the dome and the walls; its loose edge over the roof goes"""
    for p in [p for p in W if p[1] == 117 and p[0] < 363 and p[2] < 71]:
        del W[p]
    for x in span(360, 406):
        for z in span(52, 100):
            top = max((y for y in span(108, 115) if (x, y, z) in W), default=None)
            if top is None or top < 115:
                rough = (x * 7 + z * 13 + x * z) % 5 == 0
                for y in span(114 - rough if top is None else top + 1, 115):
                    fill(W, (x, y, z), CAVE)
    for x in span(388, 403):                                                    # the south wall behind the gallery
        for y in span(92, 97):
            fill(W, (x, y, 100), CAVE)
        for y in span(92, 94):                                                  # the hollow under the gallery's floor
            for z in span(94, 99):
                if x > 389:
                    fill(W, (x, y, z), SMOOTH)
    for y in span(79, 90):
        fill(W, (360, y, 82), CAVE)
    for x in span(364, 382):                                                    # under the pots
        for z in span(52, 56):
            for y in (79, 80):
                fill(W, (x, y, z), CAVE)
    for x in span(372, 384):                                                    # beside and over the way to the gold tunnel
        for y in span(92, 103):
            if x < 377 or y > 99:
                fill(W, (x, y, 55), SMOOTH)


def main_room(W):
    """the slit between its wall and the hall of the Plort door, round the round door"""
    for z in span(80, 92):
        for y in span(93, 105):
            if not (84 <= z <= 88 and y < 102):
                fill(W, (270, y, z), SMOOTH)


def mid_tunnel(W):
    """the east wall, and the rock over the bay before it"""
    for z in span(20, 35):
        for y in span(91, 101):
            fill(W, (315, y, z), CAVE)
        for x in span(309, 314):
            if z > 26 and not any((x, y, z) in W for y in span(96, 101)):
                fill(W, (x, 99, z), CAVE)
                fill(W, (x, 100, z), CAVE)
    for x in span(297, 314):
        for z in span(11, 35):
            fill(W, (x, 101, z), CAVE)
    for xs, zs in (((301, 306), (33, 36)), ((296, 304), (9, 10))):
        for x in span(*xs):
            for z in span(*zs):
                for y in (98, 99, 100, 101):
                    fill(W, (x, y, z), CAVE)


def tunnel_a(W):
    """the shaft in the corner against the main room's wall"""
    for y in span(87, 104):
        fill(W, (262, y, 62), RED)
        fill(W, (262, y, 63), RED)


def falls(W):
    """the rock beside the arch to the twisted hallway"""
    for x in span(293, 295):
        for y in span(88, 97):
            fill(W, (x, y, -14), RED)


def gold_tunnel(W):
    """the west side between the gold room and the tunnel, and the rock over it"""
    for x in span(390, 404):                                                    # under the way in
        for z in (-4, -3, -2):
            for y in span(98, 101):
                fill(W, (x, y, z), CAVE)
    for z in (-1, 0, 1):
        for y in span(98, 108):
            for x in span(389, 391 if z < 0 else 390):
                fill(W, (x, y, z), CAVE)
    for x in (391, 392, 393):
        for y in (107, 108, 109):
            fill(W, (x, y, -2), CAVE)
    for z in (-1, 0, 1):
        for x in span(389, 396):
            for y in (107, 108):
                fill(W, (x, y, z), CAVE)


if __name__ == '__main__':
    for path in glob.glob(os.path.join(deep.FOLDER, 'lava_*_mechs.json')) + [os.path.join(deep.FOLDER, 'terr_gold_mechs.json')]:
        TAKEN.update(deep.load_building(os.path.basename(path)[:-len('_mechs.json')]))
    seal('lava_maze', maze)
    seal('lava_entrance', entrance)
    seal('lava_main_room', main_room)
    seal('lava_mid_tunnel', mid_tunnel)
    seal('lava_falls', falls)
    seal('lava_tunnel_a', tunnel_a)
    seal('lava_gold_tunnel', gold_tunnel)
