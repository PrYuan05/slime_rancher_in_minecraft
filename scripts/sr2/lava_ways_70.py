"""Opens the ways that rooms had walled up with their own shells: the two ways out of the tunnel in the middle (lava_mid_tunnel), to the hall of the
lava falls in the south, and over the broken platform down to the river of fire in the east. Without them no one gets past the first two Plort doors.
And the east end of the hidden hallway (lava_hidden_hall): behind its bronze door stood a wall, with the river of fire right behind that.
Its west end was open, but the hallway goes down right behind the door, and its ceiling with it: from the maze one saw a wall. There the ceiling stays up.

Works on the finished structures and gives the same result when it runs again.
Run from the root of the repo, after lava_seal_70.py and before lava_lamps_70.py: python -I -X utf8 scripts/sr2/lava_ways_70.py
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import lava_deep as deep
import lava_open_70 as opened
from lava_deep import span, CAVE, SMOOTH

FALLS = {(x, y, z) for x in span(303, 306) for y in span(93, 96) for z in (15, 16)} - {(x, 96, z) for x in (303, 306) for z in (15, 16)}
RIVER = {(x, y, z) for x in span(315, 318) for y in span(92, 95) for z in span(30, 32)} - {(x, 95, z) for x in span(315, 318) for z in (30, 32)}

HALLWAY = {(x, y, z) for x in span(310, 313) for y in span(82, 85) for z in span(23, 25)}


def clear(way, edge=()):
    def act(W):
        for p in way:
            W.pop(p, None)
        for p in edge:
            W.setdefault(p, CAVE)
    return act


def lofty(W):
    """the first stretch of the hidden hallway: its ceiling as high as the door's"""
    up = set()
    for x in span(278, 287):
        for z in span(15, 26):
            foot = next((y for y in range(90, 84, -1) if (x, y - 1, z) in W and not any((x, y + k, z) in W for k in range(3))), None)
            if foot:
                up |= {(x, y, z) for y in span(foot, 93)}
    for p in up:
        W.pop(p, None)
    for x, y, z in up:
        for a, b, c in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, 0, 1), (0, 0, -1)):
            if y > 88 and (x + a, y + b, z + c) not in up and 278 <= x + a <= 288:
                W.setdefault((x + a, y + b, z + c), SMOOTH)


if __name__ == '__main__':
    deep.ORIGIN['lava_hidden_hall'] = tuple(json.load(open(os.path.join(deep.FOLDER, 'lava_hidden_hall_mechs.json'), encoding='utf-8'))['origin_mod_y100'])
    near = deep.load_building('lava_mid_tunnel')
    # between the two shells lies a gap: rock round the way, so that one does not look out there
    edge = sorted({(316, y + a, z + b) for x, y, z in RIVER if x == 316 for a, b in ((0, 1), (0, -1), (1, 0))} - RIVER - set(near))
    opened.change('lava_falls', clear(FALLS))
    opened.change('lava_mid_tunnel', clear(RIVER))
    opened.change('lava_river', clear(RIVER, edge))
    hall = deep.load_building('lava_hidden_hall')
    rim = sorted({(x, y + a, z + b) for x, y, z in HALLWAY if x in (311, 312) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))} - HALLWAY - set(hall))
    opened.change('lava_hidden_hall', clear(HALLWAY))
    opened.change('lava_hidden_hall', lofty)
    opened.change('lava_river', clear({p for p in HALLWAY if p[1] > 82 or p[0] < 313}, rim))
