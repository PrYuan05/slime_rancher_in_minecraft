"""Opens the two ways out of the tunnel in the middle (lava_mid_tunnel) that the rooms behind it had walled up with their own shells: to the hall of the
lava falls in the south, and over the broken platform down to the river of fire in the east. Without them no one gets past the first two Plort doors.

Works on the finished structures and gives the same result when it runs again.
Run from the root of the repo, after lava_seal_70.py and before lava_lamps_70.py: python -I -X utf8 scripts/sr2/lava_ways_70.py
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import lava_deep as deep
import lava_open_70 as opened
from lava_deep import span, CAVE

FALLS = {(x, y, z) for x in span(303, 306) for y in span(93, 96) for z in (15, 16)} - {(x, 96, z) for x in (303, 306) for z in (15, 16)}
RIVER = {(x, y, z) for x in span(315, 318) for y in span(92, 95) for z in span(30, 32)} - {(x, 95, z) for x in span(315, 318) for z in (30, 32)}


def clear(way, edge=()):
    def act(W):
        for p in way:
            W.pop(p, None)
        for p in edge:
            W.setdefault(p, CAVE)
    return act


if __name__ == '__main__':
    near = deep.load_building('lava_mid_tunnel')
    # between the two shells lies a gap: rock round the way, so that one does not look out there
    edge = sorted({(316, y + a, z + b) for x, y, z in RIVER if x == 316 for a, b in ((0, 1), (0, -1), (1, 0))} - RIVER - set(near))
    opened.change('lava_falls', clear(FALLS))
    opened.change('lava_mid_tunnel', clear(RIVER))
    opened.change('lava_river', clear(RIVER, edge))
