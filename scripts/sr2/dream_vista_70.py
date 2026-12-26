"""Dreamland 30, what one sees from afar at 70%: five structures nobody has to walk on, laid from the cells SR2 calls Vista and LighthouseMountains.

  dream_vista_hills     the mountains between the lighthouses and the maze, and two watch towers behind them
  dream_vista_gate      the great domed drum beside the lighthouse gate with its fan windows, and the high arches south of it
  dream_vista_bridge    the six high arches of a broken bridge in the west, a round wall and a watch tower at their end
  dream_vista_mills     two windmills on round towers, west of the wind farm
  dream_vista_windfarm  the hills behind the wind farm and two windmills

Most Vista cells of SR2 are stand-ins for the real buildings while those are not loaded. What stands where a real building of ours is, is left out here; the
domed drum and the two windmills of the west would stand on ground one walks on and are moved to where it is free.
What would reach over y 255, where the world ends, is moved down whole. All of it is hollow, one block thick where it is of stone.
Run from the root of the repo: python -I scripts/sr2/dream_vista_70.py [name ...]
"""
import glob
import json
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage
import dream_kit as kit
from dream_kit import G, KEEP, LOG_ as log, L, SMOOTH, COURSING, COPPER, GLASS, BLUE, FULL, FLAT, box, span, disc, far, bearing, lay

CORNER, BAND = L + 'sky_round_corner', COPPER + '_round_corner'
SLAB = SMOOTH + '_slab[type=bottom]'


# --- the pieces ---

def body(mid, rows, where=lambda x, z: True):
    """a round body, row by row: (radius, first, last, copper rows)"""
    for r, y0, y1, *copper in rows:
        cells = [c for c in disc(mid, r) if where(*c)]
        for y in span(y0, y1):
            band = y in copper
            kit.rounded(cells, y, COPPER if band else SMOOTH if y in (y0, y1) else COURSING, BAND if band else CORNER)


def points(mid, turns):
    return [(mid[0] + 90 * np.cos(np.radians(a)), mid[1] + 90 * np.sin(np.radians(a))) for a in turns]


def mill(mid, foot, s, facing):
    """labyWindmill02, `s` times as large as the huge windmill (building 29): the shaft with two rows of windows, a ledge, the arcade with its hedge, the
    dome, and the blades, which the game turns. Its foot is a plate."""
    at = lambda v: foot + int(round(v * s))
    rows = ((18.1, 0, 3, 1), (16.9, 3, 34), (18.1, 34, 35), (16.9, 35, 48), (18.1, 48, 49), (16.9, 49, 57), (18.1, 57, 59, 57), (20, 59, 61), (22, 61, 63), (20, 63, 65),
            (16.9, 65, 76), (18.1, 76, 79, 77), (19.4, 79, 82, 80), (23.8, 82, 88))
    body(mid, [(r * s, at(a), at(b) - 1, *(at(c) for c in copper)) for r, a, b, *copper in rows if at(b) > at(a)])
    kit.dome(mid, 22.6 * s, at(88), 17.6 * s, SMOOTH)
    for y in (35, 49):
        kit.slits(mid, 16.9 * s, points(mid, np.arange(15, 360, 30)), at(y) + 1, 5 if s > .7 else 4, COPPER)
    ring = [c for c in disc(mid, 18.1 * s) if far(*c, mid) > 16.9 * s]
    posts = {min(ring, key=lambda c: abs((bearing(*c, mid) - a + 180) % 360 - 180)) for a in np.arange(7.5, 360, 15 if s > .7 else 22.5)}
    lay(posts, span(at(65), at(76) - 1), SMOOTH)
    lay(ring, (at(76) - 1,), SMOOTH)
    for x, z in disc(mid, 19.9 * s):
        if far(x, z, mid) > 17 * s and (x, z) not in posts:
            for y in span(at(65), at(65) + int(max(0, 1.6 + 1.1 * np.sin(bearing(x, z, mid) * .31)))):
                G.setdefault((x, y, z), BLUE)
    dx, dz = kit.WAY[facing]
    hub = (int(mid[0] - .5) + dx * round(27.5 * s), at(86), int(mid[1] - .5) + dz * round(27.5 * s))
    for t in span(round(15 * s), round(27.5 * s) - 1):                                       # the housing that carries them
        for h in span(-6, 6):
            for w in span(-6, 6):
                p = (int(mid[0] - .5) + dx * t + dz * w, hub[1] + h, int(mid[1] - .5) + dz * t + dx * w)
                if np.hypot(h, w) <= 5.5 * s:
                    G.setdefault(p, COPPER if round(27.5 * s) - t in (1, 4) else SMOOTH)
    kit.ring(max(3, int(5.5 * s) * 2 + 1), hub, facing, on=FULL | {None})                      # its corners reach past the housing
    G[hub] = f'{L}windmill_hub[facing={facing},scale={min(10, round(10 * s))}]'
    log['windmills'] += 1


def watch(mid, foot, top, r):
    """quickTower: a slim round tower with a broad room of windows under its dome"""
    dome, room, neck = top - int(1.25 * r), top - int(4 * r), top - int(6.1 * r)
    body(mid, ((r, foot, neck - 1, foot + (neck - foot) * 2 // 3), (1.2 * r, neck, room - 3), (1.32 * r, room - 2, room - 2), (1.46 * r, room - 1, room, room), (1.38 * r, room + 1, dome - 1, dome - 2)))
    kit.dome(mid, 1.46 * r, dome, 1.25 * r + .5, SMOOTH)
    kit.slits(mid, 1.38 * r, points(mid, np.arange(22.5, 360, 45)), room + int(.8 * r), 5, COPPER)
    log['watch towers'] += 1


def arches(x0, x1, z0, wide, n, y0, y1, pier, ends=(8, 8)):
    """labyArchwayPillar01: a row of high arches along z, round above and below with straight sides of 22.5 degrees; a wall on either edge of the way on it.
    ends: how much of the next arch, broken off, is left at either end"""
    r = (wide - pier) / 2
    turns = np.radians((0, 22.5, 45, 67.5))
    cap = lambda d: min((r - d * np.sin(t)) / np.cos(t) for t in turns)                      # how high the round end is `d` from the middle
    for z in range(z0 - ends[0], z0 + n * wide + pier + ends[1]):
        d = abs((z + .5 - z0 - pier) % wide - r)
        gap = (z + .5 - z0 - pier) % wide < 2 * r
        for y in span(y0, y1):
            if gap and y0 + 9 + r - cap(d) <= y + .5 <= y1 - 6 - r + cap(d):
                continue
            for x in span(x0, x1):
                G[x, y, z] = SMOOTH if y in (y0, y1 - 1, y1) else COURSING
        for x in (*span(x0, x0 + 2), *span(x1 - 2, x1)):
            lay([(x, z)], (y1 + 1, y1 + 2), SMOOTH)
    for y in (y1 - 2,):
        for z in range(z0 - ends[0], z0 + n * wide + pier + ends[1]):
            for x in (x0, x1):
                if (x, y, z) in G:
                    G[x, y, z] = COPPER
    log['high arches'] += n


def walls(name, keep=lambda p: True, bands=(), down=0):
    """labyBlock_Arch: the curved walls, as SR2 has them"""
    leave = [i for i, p in enumerate(kit.measured(name)) if not keep(p)]
    new = {(x, y - down, z) for x, y, z in kit.rocks(name, leave)}
    for x, y, z in new:
        end = (x, y + 1, z) not in new or (x, y - 1, z) not in new
        G[x, y, z] = COPPER if y in bands and any((x + a, y, z + b) not in new for a, b in FLAT) else SMOOTH if end else COURSING


def lower(cells, y0, high, top):
    """hills whose heads would be cut off: what is over y0 is pressed together, so that `high` comes to `top`"""
    out = {}
    for (x, y, z), v in sorted(cells.items(), key=lambda c: c[0][1]):
        out[x, y if y <= y0 else y0 + int((y - y0) * (top - y0) / (high - y0)), z] = v
    return out


# --- the five ---

def stand_back(cells):
    """the foot of the mountain over the low garden of the lost lighthouse, a few blocks back: the stairs one comes up again by begin there"""
    top = {}
    for x, y, z in cells:
        if -424 <= x <= -384 and -125 <= z <= -100:
            top[x, z] = max(y, top.get((x, z), 0))
    back = lambda z: min(6, round(6 * (-100 - z) / 11))
    return {(x, y, z): v for (x, y, z), v in cells.items()
            if not ((x, z) in top and y >= 134 and y > top.get((x, z - back(z)), 0))}


def hills():
    G.update(stand_back(lower(kit.rocks('dream_vista_lighthouse'), 200, 266, 250)))
    G.update(kit.rocks('dream_vista_maze'))
    kit.tidy_grass()
    watch((-296.5, 6.5), 150, 249, 8)
    watch((-312.5, -2.5), 150, 237, 5.4)


def fan(at, mid, y0, side):
    """a quarter of a round window on the plane of `at`: rings of stone and of glass with copper spokes round (mid, y0), on the side `side` (1, -1) of it"""
    for u in span(0, 26):
        for h in span(0, 26):
            d, a = np.hypot(u + .5, h + .5), np.degrees(np.arctan2(h + .5, u + .5))
            if d > 25.4:
                continue
            glass = 15.5 <= d < 19.5 or 8.5 <= d < 12
            spoke = glass and min(abs(a - k) for k in (22.5, 45, 67.5)) * np.pi / 180 * d < .62
            for t in (-1, 0, 1):
                p = at(mid + side * u, t, y0 + h)
                if p in G:
                    continue
                if glass:
                    if t == 0:
                        G[p] = COPPER if spoke else GLASS
                else:
                    G[p] = COPPER if d >= 24.4 or 7.5 <= d < 8.5 else COURSING


def gate():
    mid = (-286.5, -206.5)
    at = lambda u, t, y: (-315 - u, y, -207 + t)                                             # u: how far west of the drum
    fan(at, 0, 163, 1)
    fan(at, 27, 141, -1)
    for y in span(94, 162):                                                                  # the wall below them, and what is between the two
        for u in span(0, 27):
            arc = abs(np.hypot(u + .5, y + .5 - 118) - 22) < .6 and y > 118
            for t in (-1, 0, 1):
                p = at(u, t, y)
                if y < 141 or t == 0 and p not in G and np.hypot(27.5 - u, y + .5 - 141) > 25:
                    G[p] = COPPER if arc and t and y < 141 else SMOOTH if y in (94, 140) else COURSING
    for u in span(0, 27):
        if np.hypot(27.5 - u, 22) > 25:
            for t in (-1, 1):
                for y in span(141, 162):
                    if np.hypot(27.5 - u, y + .5 - 141) > 25:
                        G[at(u, t, y)] = COURSING
    pillar = (-346.5, -206.5)
    body(pillar, ((5.6, 112, 135), (6.6, 136, 145, 144), (5.6, 146, 162, 151), (6.6, 163, 166), (5.6, 167, 181), (6.4, 182, 185, 183)))
    kit.dome(pillar, 6, 186, 6, SMOOTH)
    body(mid, ((29, 61, 128), (32, 129, 143, 143), (33, 144, 153), (31, 154, 180, 157, 170), (33, 181, 190, 181), (31, 191, 192)))
    kit.dome(mid, 30.6, 193, 39, SMOOTH)
    kit.slits(mid, 31, points(mid, (*range(100, 172, 12), *range(190, 262, 12), *range(280, 352, 12))), 160, 6, COPPER)
    arches(-244, -225, -62, 30, 3, 51, 183, 9)


def bridge():
    # without the floor that would hang over the lost lighthouse's island, Arch_C_01 (7)
    walls('dream_vista_bridge', lambda p: p['hi'][0] < -453 and p['lo'][0] > -560 and p['hi'][1] < 236 and '_C_01_0 (7)' not in p['path'], (192, 203))
    for y in span(180, 206):                                                                 # the quarters of a ring do not quite meet
        cells = np.array([(x, z) for x, h, z in G if h == y and G[x, h, z] in FULL])
        lo = cells.min(0) - 8
        flat = np.zeros(np.ptp(cells, 0) + 17, bool)
        flat[tuple((cells - lo).T)] = True
        near = np.hypot(*np.ogrid[-6:7, -6:7]) <= 6.3
        for x, z in (np.argwhere(ndimage.binary_closing(flat, near) & ~flat) + lo).tolist():
            G[x, y, z] = SMOOTH
    body((-515.5, -183.5), ((12, 190, 212, 211),))
    watch((-515.5, -183.5), 206, 253, 6)
    arches(-560, -544, -351, 29, 6, 107, 199, 9, (12, 0))                                    # its north end is in the windmill's round tower


def mills():
    for mid, y1, foot, s, facing in (((-552.5, -379.5), 176, 139, 1.08, 'east'), ((-592.5, -336.5), 160, 130, .82, 'east')):
        body(mid, ((26, 40, y1 - 44), (28, y1 - 43, y1 - 30, y1 - 31), (26, y1 - 29, y1 - 15), (28, y1 - 14, y1, y1 - 1)))
        mill(mid, foot, s, facing)


def windfarm():
    G.update(kit.rocks('dream_vista_windfarm'))
    kit.tidy_grass()
    for mid, foot, s in (((-371.5, -452.5), 117, 1), ((-384.5, -552.5), 160, .85)):          # the second, moved down, would turn in the hill beside it: it stands behind that
        body(mid, ((12 * s, foot - 7, foot - 6), (19 * s, foot - 5, foot - 4), (22 * s, foot - 3, foot - 1, foot - 2)))
        mill(mid, foot, s, 'east')


NAMES = {'hills': (hills, 'zoneLabyrinthDreamland_B/cellSkyBridges_LighthouseMountains、cellSkyBridges_Maze_Mountains_Vista', '燈塔和迷宮之間的山，後面兩座圓塔'),
         'gate': (gate, 'zoneLabyrinthDreamland_B/cellSkybridges_Lighthousegate_Vista', '燈塔大門旁邊的大圓樓、扇形窗，南邊的高拱牆'),
         'bridge': (bridge, 'zoneLabyrinthDreamland_B/cellSkyBridges_VistaBridge_Vista', '西邊的六拱高架橋，盡頭的弧牆和圓塔'),
         'mills': (mills, 'zoneLabyrinthDreamland_B/cellSkyBridges_VistaBridge_B_Vista', '風車田西邊兩座站在圓樓上的風車'),
         'windfarm': (windfarm, 'zoneLabyrinthDreamland_C/cellGardenWing_WindFarm_Vista', '風車田後面的山和兩座風車')}


def neighbours(name):
    """what is built already where this comes to stand: it wins"""
    P = np.array(list(G))
    lo, hi = P.min(0) - 2, P.max(0) + 2
    for f in sorted(glob.glob(f'{kit.BLD}/dream_*_mechs.json')):
        d = json.load(open(f, encoding='utf-8'))
        a, b = np.array(d['origin_mod_y100']), np.array(d['origin_mod_y100']) + d['size']
        if d['building'] != name and (a < hi).all() and (b > lo).all() and list(NAMES).index(name[12:]) > (list(NAMES).index(d['building'][12:]) if 'vista' in d['building'] else -1):
            kit.beside(d['building'], lambda x, y, z: lo[0] <= x <= hi[0] and lo[1] <= y <= hi[1] and lo[2] <= z <= hi[2])
            print('beside', d['building'])


def rooms(mine):
    """nothing of this may stand in a room of a building that is there: the cells of mine that have a floor of it below them and a roof of it above"""
    solid = [p for p, v in kit.NEAR.items() if v in FULL and 'leaves' not in v and 'canopy' not in v]
    column = {}
    for x, y, z in solid:
        column.setdefault((x, z), []).append(y)
    out = set()
    for (x, z), ys in column.items():
        ys.sort()
        for a, b in zip(ys, ys[1:]):
            if 3 < b - a < 16:
                out |= {(x, y, z) for y in span(a + 1, b - 1)} & mine
    return out


def build(short):
    for d in (G, KEEP, log, kit.NEAR):
        d.clear()
    random.seed(30)
    make, cell, what = NAMES[short]
    make()
    mine = dict(G)
    neighbours('dream_vista_' + short)
    gone = rooms(set(mine))
    log['cells in rooms of others'] = len(gone)
    G.clear()
    G.update({p: v for p, v in mine.items() if p not in gone})
    thin = {'hills': lambda x, y, z: (y > 180) | (x > -285), 'windfarm': lambda x, y, z: (y > 135) | (z < -525)}.get(short)
    kit.hollow(2 if thin else 1, thin)                                                       # two where one comes near
    G.update(kit.NEAR)
    for n, p in kit.pieces():                                                                # crumbs, cut off by what is there already
        if p not in kit.NEAR and n <= 12:
            todo = [p]
            while todo:
                q = todo.pop()
                if G.pop(q, None):
                    log['crumbs'] += 1
                    todo += [r for r in ((q[0] + a, q[1] + b, q[2] + c) for a, b, c in kit.SIX) if r in G and r not in kit.NEAR]
    print('loose pieces', [(n, p, G[p]) for n, p in kit.pieces() if p not in kit.NEAR][:8])
    kit.out()
    print(dict(log))
    kit.write('dream_vista_' + short, {
        'sr2_cell': cell, 'build_note': f'scripts/sr2/dream_vista_70.py {short}：{what}。遠景，裡面是空的，不能進去。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。和別棟重疊的格子已經拿掉，要在夢境其他棟之後放。會轉的葉片在 nbt 裡（labyrinth_windmill_hub）。', 'mechs': []})


if __name__ == '__main__':
    for one in sys.argv[1:] or NAMES:
        build(one)
