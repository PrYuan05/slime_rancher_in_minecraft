"""What stays of the old outer court of the Waterworks beside the new one (the user, 2026-12-29: keep the windmills and the jump route).

  ww_court_mills   three windmills on round towers out of the clouds, west of the court
  ww_court_route   two round windows in the court's west wall to see them by, three discs with bounce blooms from the dish's rim
                   up to a half-round landing over the pipes, with a treasure pod

The new court is a closed cave, so the route stands in it and not out over the clouds: from outside one could fly round the
Shadow door to Dreamland. SR2 has neither the windows nor the route here; their places are ours. The windmill is SR2's
labyWindmill02 (dream_vista_70.py), half as large as the huge one.

Run from the root of the repo: python -I scripts/sr2/ww_court_view_70.py      (then outer_dress.py, labyrinth_map.py check)
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import dream_kit as kit
import dream_vista_70 as vista
import round_pane
from dream_kit import G, KEEP, LOG_ as log, L, GLASS, disc, lay

PALE, WINE = 'mcslime:waterworks_pale_stone', 'mcslime:waterworks_wine_stone'
MILLS = (((-401.5, 112.5), 99), ((-389.5, 84.5), 96), ((-387.5, 141.5), 97))                  # a tower's middle, how high its hub is
WINDOWS = ((-319, 91, 111), (-319, 91, 120))                                                 # 6 wide, between the three pipes
DISCS = ((-298, 86, 116), (-303, 90, 114), (-308, 94, 112))                                  # corner middles, each 5.4 out and 4 up: a bloom's throw (LabyrinthLayout.SC_ROUTE)
TOP = (-318.5, 98, 112)


def mills():
    for mid, hub in MILLS:
        foot = hub - 43
        vista.body(mid, ((12, 27, 30, 30), (10.5, 31, foot - 9), (11.5, foot - 8, foot - 7, foot - 8), (10.5, foot - 6, foot - 3), (11.5, foot - 2, foot - 1, foot - 2)))
        vista.mill(mid, foot, .5, 'east')
    kit.hollow(1, None)


def windows():
    """glass as thick as the wall, cut round behind the gold rings of six: in whole blocks its corners stood out past them"""
    panes = round_pane.Panes('ww_court_route')
    for x, y, z in WINDOWS:
        cells = [(a, b) for a in range(-2, 4) for b in range(-2, 4) if np.hypot(a - .5, b - .5) < 3]
        for a, b in cells:
            lay([(x - t, z + a) for t in (1, 2, 3)], (y + b,), GLASS)
        for t, seen in ((1, '+'), (2, ''), (3, '-')):
            panes.cut(G, 'x', x - t, [round_pane.ring(6, (z + 1, y + 1))], lambda h, v: GLASS if np.hypot(h - z - 1, v - y - 1) < 3 - kit.RING_WIDTH[6] / 32 else PALE, seen)
        for way, at in (('east', x), ('west', x - 4)):
            dz, i = {'east': -1, 'west': 1}[way], 0
            for cy in range(6):
                for cx in range(6):
                    g = [((2 * (cx * 16 + u) + 1 - 96) ** 2 + (2 * (cy * 16 + v) + 1 - 96) ** 2) for u in range(16) for v in range(16)]
                    if any((2 * (48 - kit.RING_WIDTH[6])) ** 2 <= q < 96 ** 2 for q in g):
                        G[at, y - 2 + cy, z - 2 + cx if dz > 0 else z + 3 - cx] = f'{L}brass_ring_d6[cell={i},facing={way}]'
                        i += 1
    print(panes.write())


def route(taken):
    for n, (x, y, z) in enumerate(DISCS):
        mid = (x, z)
        lay(disc(mid, 2.6), (y,), PALE)
        lay(disc(mid, 1), (y - 1,), WINE)
        for a in (0, 1):
            for b in (0, 1):
                G[x - 1 + a, y + 1, z - 1 + b] = f'{L}bounce_bloom[fling=0,quarter={a + 2 * b}]'
        b = y - 2
        while (x - 1, b, z - 1) not in taken and b > 40:
            G[x - 1, b, z - 1] = L + 'sky_pilaster[axis=y]'
            b -= 1
    x, y, z = TOP
    for k, r in enumerate((5.1, 3.9, 2.6, 1.6)):
        cells = [c for c in disc((x, z), r) if c[0] >= -319 and (c[0], y - k, c[1]) not in taken]
        lay(cells, (y - k,), WINE if k == 1 else PALE)


def build(name, *parts):
    for d in (G, KEEP, log, kit.NEAR):
        d.clear()
    for p in parts:
        p()
    print(dict(log))
    kit.write(name, {'build_note': 'scripts/sr2/ww_court_view_70.py：舊外庭留下來的風車和跳台（使用者 12-29）；窗和跳台的位置是我們定的，SR2 沒有。', 'mechs': []})


if __name__ == '__main__':
    import check_building
    at = (-325, 36, 61)
    P = check_building.load(f'{kit.BLD}/ww_strand.nbt')[1]
    build('ww_court_mills', mills)
    build('ww_court_route', windows, lambda: route({tuple(p) for p in (P + np.array(at)).tolist()}))
