"""The round edges that the heaps of cooled lava in the hall of the floor switch had lost (SR2 magmaClump): their narrower rows were drawn as bars too long
for a trim block, and only the one stone in the middle was left, a cap on a thin neck.

Works on the finished structure and gives the same result when it runs again.
Run from the root of the repo, after lava_pots_70.py and before lava_seal_70.py: python -I -X utf8 scripts/sr2/lava_heaps_70.py
"""
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import copper_trim as trim
import lava_deep as deep
import lava_floor_switch_70 as hall
import lava_kit as lk
import lava_open_70 as opened
from lava_deep import G, FULL, UP, X_AX, Z_AX

NAME = 'lava_floor_switch'
COUNT = len(trim.book())


def heaps(W):
    book = trim.book()
    cold = lambda c: (m := re.search(r'copper_trim\[part=(\d+)', W.get(c, ''))) and 'cold' in str(book[int(m[1])])
    G.clear()
    G.update(W)
    rows = 0
    for h, ((x, z), foot, reach) in enumerate(hall.HEAPS):
        for n, r in enumerate(reach[:-1]):
            c = (int(np.floor(x)), foot + n, int(np.floor(z)))
            if r > 1.85 or any(cold((c[0] + a, c[1], c[2] + b)) for a, b in ((1, 1), (1, -1), (-1, 1), (-1, -1))):
                continue                                                       # whole from the start, or mended before
            wide = .5                                                          # the row above covers the rest; wider pieces would lie in one another
            mid = np.array([x, c[1] + .5 + (h - 2) * .005, z])
            lk.arc_nc(mid, X_AX * (r - wide / 2), Z_AX * (r - wide / 2), UP, 0, 360, wide, .97, 'cold', n_seg=16, jitter=.0125)
            rows += 1
    print('rows mended', rows)
    if rows:
        G.update(trim.place(G))
        lk.ensure_trim_crlf_and_write(COUNT)
        lk.check_coplanar(G, FULL)
        W.update(G)


if __name__ == '__main__':
    opened.change(NAME, heaps)
