"""The four pots of lava in the north-west of the lava entrance hall (SR2 magmaPoolRockHot02): each runs over into the next lower one.

SR2's three giant slimes sit in the upper three, their feet in the lava. Works on the finished structure of the hall and gives the same result when it runs again.
Run from the root of the repo, after lava_entrance_70.py and lava_open_70.py: python -I -X utf8 scripts/sr2/lava_pots_70.py
"""
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import copper_trim as trim
import lava_deep as deep
import lava_flow
import lava_kit as lk
import lava_open_70 as opened
import pipe_lines
from lava_deep import G, CAVE, COLD, COURSING, FULL, UP, X_AX, Z_AX, span, disc

# middle, radius, bottom, row of the lava, where it runs over (degrees from east to south), least first: a higher pot stands before a lower one
POTS = (((369.0, 67.5), 5.6, 80, 84, (5,)), ((369.5, 66.0), 4.1, 85, 91, (-8,)), ((369.5, 61.0), 5.3, 89, 95, (68,)), ((365.0, 64.5), 6.2, 88, 96, (61, -3)))
STATUES = (((365, 97, 66), 'laughing', 5.5, 13, 10), ((370, 95, 60), 'sleeping', 3.9, 0, -12), ((369, 91, 67), 'cracked', 3.4, 0, 12))
PIPE = (375, 93, 61)
THIN = 'lava\\[|copper_trim|gem_door|light|pebbles|shrub|chain|pendant|lamp'


def pots(W):
    G.clear()
    G.update(W)
    dark = {f'[part={i}]' for i, part in enumerate(trim.book()) if 'cold' in part}  # the pots' own round edges, when this runs again
    for p, t in list(G.items()):                                               # what stood there: square pools, stone seats, the pipe in the wrong place
        x, y, z = p
        if 'pipe_med' in t and x < 378 and z < 66 or p in ((374, 93, 60), (375, 93, 60)):
            del G[p]
        elif 'ruin_slime_statue' in t or 'copper_trim' in t and t[t.index('['):] in dark or 'pebbles' in t and max(abs(x - PIPE[0]), abs(z - PIPE[2])) < 3:
            del G[p]
        elif 363 <= x <= 372 and 57 <= z <= 71 and re.search('cave_rock|ash_rock|coursing|dark_brick|terracotta|lava|copper_trim', t):
            if y > 87 or y > 83 and near(p, POTS[0]) < POTS[0][1] + .4 or 'lava' in t and y > 81 and z < 71:
                del G[p]
        elif 373 <= x <= 376 and 64 <= z <= 73 and 83 < y < (92 if x < 376 else 90) and re.search('cave_rock|ash_rock|coursing|lava|copper_trim', t):
            del G[p]
    for x in span(363, 373):                                                   # rock under the two upper pots
        for z in span(56, 71):
            for y in span(79, 88):
                p = (x, y, z)
                if near(p, POTS[3]) < 3.8 and y < 88 or near(p, POTS[2]) < 3.4 and near(p, POTS[1]) > 3:
                    G.setdefault(p, CAVE)
    for x in span(361, 366):                                                   # no holes behind the lowest one
        for z in span(62, 72):
            for y in span(79, 86):
                if near((x, y, z), POTS[0]) > POTS[0][1]:
                    G.setdefault((x, y, z), CAVE)
    for pot in POTS:
        put(pot)
    for (x, y, z), kind, size, tilt, roll in STATUES:
        for a, b in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)) if size > 5 else ():
            G[x + a, y - 1, z + b] = COLD
        for h in range(1, int(size) + 1):                                      # room for it
            for a, b in disc((x + .5, z + .5), size * .45):
                if G.get((a, y + h, b)) == CAVE and a > 362 and b > 56:
                    del G[a, y + h, b]
        G[x, y, z] = f'mcslime:ruin_slime_statue_{kind}[pose=floor,rotation=13]{{id:mcslime:ruin_slime_statue,Scale:{size},Tilt:{tilt},Roll:{roll}}}'
    for z in span(67, 71):                                                     # SR2's landing reaches a step nearer: one gets back to it from the pots
        for y in (91, 92):
            G.setdefault((375, y, z), COURSING)
    pipe()
    springs = {p for p, t in G.items() if t == 'minecraft:lava[level=0]'}
    for p in [p for p, t in G.items() if 'lava[' in t]:
        del G[p]
    run = lava_flow.settle({p for p, t in G.items() if not re.search(THIN, t)}, springs, low=78)
    for p, level in run.items():
        G[p] = f'minecraft:lava[level={level}]'
    print('lava', len(run), 'springs', len(springs), 'outside', sum(not (360 <= p[0] < 407 and 52 <= p[2] < 101) for p in run))
    G.update(trim.place(G, only=lambda c: 362 < c[0] < 380 and 53 < c[2] < 80))
    lk.ensure_trim_crlf_and_write(COUNT)
    lk.check_coplanar(G, FULL)
    W.clear()
    W.update(G)


def near(p, pot):
    return np.hypot(p[0] + .5 - pot[0][0], p[2] + .5 - pot[0][1])


def put(pot):
    """a dark round pot, narrower towards its foot, with a lip; the lava stands as high as its wall"""
    mid, r, low, row, spill = pot
    for y in span(low, row):
        part = 1 if y > row - 2 else .55 + .45 * ((y - low) / (row - low)) ** .6
        for x, z in disc(mid, (r - .55) * part):
            if x > 362 and z > 54:
                G[x, y, z] = COLD
    for y in span(row + 1, row + 3):
        for x, z in disc(mid, r - .55):
            if G.get((x, y, z)) == CAVE and x > 362 and z > 56:
                del G[x, y, z]
    for x, z in disc(mid, r - 1.6):
        if x > 362 and z > 54:
            G[x, row, z] = 'minecraft:lava[level=0]'
    gaps = []
    for a in spill:
        ray = np.array([np.cos(np.radians(a)), np.sin(np.radians(a))])
        for x, z in disc(mid, r - .55):
            d = np.array([x + .5 - mid[0], z + .5 - mid[1]])
            if d @ ray > 1 and abs(d @ (-ray[1], ray[0])) < 1.0:
                G[x, row, z] = 'minecraft:lava[level=0]'
        half = np.degrees(np.arcsin(1.25 / r))
        gaps.append((a - half, a + half))
    c = np.array([mid[0], row, mid[1]])
    n = 2 * round(r * 3.2)
    lk.arc_nc(c + UP * -.53, X_AX * (r - .5), Z_AX * (r - .5), UP, 0, 360, .98, .99, 'cold', n_seg=n, jitter=.0125)
    gaps.sort()
    for (_, a), (b, _) in zip(gaps, gaps[1:] + [(gaps[0][0] + 360, 0)]):
        k = max(2, 2 * round(n * (b - a) / 720))
        lk.arc_nc(c + UP * .47, X_AX * (r - .5), Z_AX * (r - .5), UP, a, b, .98, .97, 'cold', n_seg=k, jitter=.0125)
        lk.arc_nc(c + UP * 1.03, X_AX * (r - .55), Z_AX * (r - .55), UP, a, b, .78, .20, 'cold', n_seg=k, jitter=.0125)


def pipe():
    """SR2's steel pipe stands on the landing beside the door, and goes up into the roof"""
    x, y, z = PIPE
    around = [(x + a, z + b) for a in (-1, 0, 1) for b in (-1, 0, 1)]
    top = next(h for h in range(y + 5, 118) if sum(G.get((a, h, b)) in FULL for a, b in around) >= 8)
    s = pipe_lines.Laid()
    s.seat((x, y, z), '+y')
    s.straight((x, y + 1, z), (x, top - 1, z), (y + 5,))
    print('the pipe goes up to', top)
    G.update(s)
    G[x + 1, y, z - 2] = 'mcslime:labyrinth_sky_smooth_stairs[facing=west,half=bottom]'     # it stands on the first step up to the Boom statue: one gets on from the side


if __name__ == '__main__':
    COUNT = len(trim.book())
    opened.change('lava_entrance', pots)
