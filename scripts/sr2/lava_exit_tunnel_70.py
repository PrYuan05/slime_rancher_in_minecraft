"""Lava Depths 5, the exit tunnel (SR2 zoneLabValleyEntrance / cellLavaExitTunnel) at 70%, made from SR2's scene file.

A round tube runs from the main room to the west: the first part is stone, the rest is glass, and lava stands all round the glass. Bronze
hoops, two bronze bands and four pairs of lava channels under grates in the floor, bronze rails along the walls. In the west the portal
switch, and the round bronze door to the Sky area.

Run from the root of the repo, after the lava corridor's script: python -I -X utf8 scripts/sr2/lava_exit_tunnel_70.py
"""
import itertools
import math
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import check_building
import copper_trim as trim
import dream_kit as kit
import lava_flow
import lava_kit as lk
import round_lining_model
from dream_kit import G, L, SMOOTH, COURSING, PAVING, FULL, span

NAME = 'lava_exit_tunnel'
BASE_TRIM_COUNT = 52865                                                        # what main has: 0..52864 never change
UP, X_AX, Z_AX = lk.UP, lk.X_AX, lk.Z_AX
DARK, GLASS, ROCK, LAVA = L + 'dark_brick', L + 'ember_glass', 'mcslime:ss_cave_rock', 'minecraft:lava[level=0]'
LINING = 'mcslime:labyrinth_round_lining[part=%d]'
FULL.update({SMOOTH, COURSING, PAVING, DARK, ROCK})
FEET, Y, Z = 101, 103, 87                                                      # where one's feet are; the middle of the round: the row that begins there, the middle cell
WEST, FIRST, STONE, EAST = 166, 168, 198, 209                                  # the door's back, the glass from FIRST to STONE - 1, the stone to EAST
CHANNELS = ((176, 180), (182, 187), (200, 203), (205, 208))
AROUND = [(a, b) for a in (-1, 0, 1) for b in (-1, 0, 1) if a or b]
KEEP, SPRINGS = set(), set()
grown = lambda cells: {(a + i, q + j) for a, q in cells for i, j in AROUND} | set(cells)
low_rows = {(a, q) for a in span(-4, 4) for q in (-2, -1)}
walls = {(a, q) for a in (-5, 5) for q in (-2, -1)}


def tube():
    glass, stone = lk.lining_x('sky70', 'mcslime:block/labyrinth_ember_glass'), lk.lining('vault72', 1)
    glass_cut, glass_in = round_lining_model.cells('sky70')
    stone_cut, stone_in = round_lining_model.cells('vault72')
    skin = glass_cut | walls
    bath = {c for c in grown(skin) - skin - glass_in - low_rows if c[1] >= -2}
    whole = {c for c in grown(bath) | grown(stone_cut | walls) if c[1] >= -2}
    for x in span(WEST, EAST):
        is_glass = FIRST <= x < STONE
        inside = glass_in | low_rows if is_glass else stone_in | low_rows if x >= STONE else set()
        for a, q in whole - inside:
            p = (x, Y + q, Z + a)
            if is_glass and (a, q) in bath:
                G[p] = LAVA
                SPRINGS.add(p)
            elif is_glass and (a, q) in walls:
                G[p] = GLASS
            elif is_glass and (a, q) in glass_cut:
                G[p] = LINING % glass[0 if x == FIRST else 2 if x == STONE - 1 else 1][a, q]
            elif x >= STONE and (a, q) in stone_cut:
                G[p] = LINING % stone[0 if x == STONE else 2 if x == EAST else 1][a, q]
            elif is_glass or (a, q) not in grown(stone_cut | walls) and x not in (166, 167):
                G[p] = ROCK
            else:
                G[p] = SMOOTH
        for a in span(-7, 7):                                                  # the floor and what is under it
            for y in (99, 100):
                G[x, y, Z + a] = ROCK if abs(a) > 5 else SMOOTH if abs(a) == 5 or y == 99 else COURSING if x in (174, 188, 198, 209) else PAVING


def west_end():
    """the wall with the round bronze door, shut, a step up to it from the Sky area's cave, and the switch before it"""
    fx = 1
    for part in range(50):
        right, up, back = part % 5 - 2, 2 - part // 5 % 5, part // 25
        p = (167 - back, 103 + up, Z - right * fx)
        G[p] = f'{L}round_door[facing=east,gate=shut,part={part}]'
        KEEP.add(p)
    for z in span(Z - 2, Z + 2):                                               # the Sky area's cave (sky_lava_exit) ends one lower
        G[165, 100, z] = L + 'sky_smooth_stairs[facing=east,half=bottom,shape=straight]'
    c = np.array([168.2, 103.5, 87.5])
    lk.arc_nc(c, Z_AX * 2.95, UP * 2.95, X_AX, -56, 236, .62, .36, 'bronze', step=1.0)
    lk.arc_nc(c + X_AX * .1, Z_AX * 3.62, UP * 3.62, X_AX, -40, 220, .30, .20, 'bronze', step=1.0, jitter=.012)
    G[174, FEET, Z] = f'{L}portal_switch[active=false,facing=east,lift=up]'
    KEEP.add((174, FEET, Z))


def channels():
    for x0, x1 in CHANNELS:
        for z in (Z - 3, Z + 3):
            for x in span(x0 - 1, x1 + 1):
                for b in (-1, 0, 1):
                    G[x, 98, z + b] = DARK
                    G[x, 99, z + b] = DARK
            for x in span(x0, x1):
                G[x, 99, z] = LAVA
                G[x, 100, z] = GLASS
                SPRINGS.add((x, 99, z))
            for d in (.10, .90):
                lk.bar_nc((x0 + .02, 101.06, z + d), (x1 + .98, 101.06, z + d), UP, .16, .10, 'bronze', max_len=.95)
            for x in np.arange(x0 + .1, x1 + 1, .8):
                lk.bar_nc((x, 101.05, z + .19), (x, 101.05, z + .81), UP, .13, .07, 'bronze', max_len=.9)


def strip(x0, x1, s, y, d, ends=(0, 0), under=0):
    """a straight strip along the tunnel on its side s; y: from and to above the floor, d: from and to away from the middle line, in pixels. It lies on whole pixels and
    is cut where the blocks are, so that all its cells are one and the same part. ends: which of its two are seen; under: is it seen from below"""
    cuts = [x0, *range(math.floor(x0) + 1, math.ceil(x1)), x1]
    for a, b in zip(cuts, cuts[1:]):
        trim.box(((a + b) / 2, FEET + sum(y) / 32, Z + .5 + s * sum(d) / 32), X_AX, UP, -Z_AX * s, ((b - a) / 2, (y[1] - y[0]) / 32, (d[1] - d[0]) / 32), 'bronze',
                 (int(ends[0] and a == x0), int(ends[1] and b == x1), under, 1, int(d[0] < 50), 1))


def across(x, z0, z1):
    """a band over the floor from side to side, between two of those along it"""
    cuts = [z0, *range(math.floor(z0) + 1, math.ceil(z1)), z1]
    for a, b in zip(cuts, cuts[1:]):
        trim.box((x, FEET + 1 / 32, (a + b) / 2), Z_AX, X_AX, UP, ((b - a) / 2, 1 / 4, 1 / 32), 'bronze', (0, 0, 1, 1, 0, 1))


def bronze():
    m = np.array([0, float(Y), Z + .5])
    hoop = lambda x, r, wide, deep, j=0.: lk.arc_nc(m + X_AX * x, Z_AX * r, UP * r, X_AX, 0, 180, wide, deep, 'bronze', step=1.0, jitter=.01 + j)

    def legs(x, r, wide, deep):
        for s in (-1, 1):
            lk.bar_nc((x, 101.02, Z + .5 + s * r), (x, Y - .03, Z + .5 + s * r), X_AX, wide - .02, deep - .10, 'bronze', max_len=.95)

    for x in (174.6, 188.8):
        hoop(x, 4.02, .52, .66)
        legs(x, 4.02, .52, .66)
    for x, r, wide, deep in ((197.35, 3.86, .84, 1.10), (198.5, 3.98, .60, 1.12), (209.35, 3.92, .72, 1.20)):
        hoop(x, r, wide, deep)
        legs(x, r, wide, deep)
    across(174 + 9 / 16, 83.75, 86)                                            # to the edge of the switch, and on behind it
    across(174 + 9 / 16, 89, 91.25)
    across(188.75, 83.75, 91.25)
    for s in (-1, 1):
        for x0, x1 in ((168, 197), (198.5, 209)):                              # from the door's wall under the arches, and out to the hall
            strip(x0, x1, s, (0, 4), (62, 70))                                 # the kerb
            strip(x0, x1, s, (10, 22), (66, 70), under=1)                      # the rail
        for x0, x1, *ends in ((168.25, 174 + 5 / 16, 0, 0), (174 + 13 / 16, 188.5, 0, 0), (189, 197, 0, 1), (199, 209, 1, 1)):
            strip(x0, x1, s, (0, 1), (25, 32), ends)                           # the band in the floor


def walk():
    solid = lambda p: p in G and not re.search('lava\\[|trim|lamp|lining', G[p])
    ok = lambda x, y, z: solid((x, y - 1, z)) and not solid((x, y, z)) and not solid((x, y + 1, z)) and 'lava[' not in G.get((x, y, z), '')
    seen, todo = {(208, FEET, Z)}, [(208, FEET, Z)]
    while todo:
        x, y, z = todo.pop()
        for a, b in kit.FLAT:
            q = (x + a, y, z + b)
            if q not in seen and q[0] <= EAST and ok(*q):
                seen.add(q)
                todo.append(q)
    assert (168, FEET, Z) in seen and (173, FEET, Z) in seen
    print('on foot to the round door,', len(seen), 'cells')


def main():
    trim_count = len(trim.book())
    assert trim_count >= BASE_TRIM_COUNT
    tube()
    west_end()
    channels()
    bronze()
    others = set()
    for name, lo in (('lava_main_room', (210, 83, 56)), ('sky_lava_exit', (95, 61, 35))):
        _, P, _, _, _ = check_building.load(os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/data/mcslime/structure/sr2_bld', name + '.nbt'))
        others |= set(map(tuple, (P + np.array(lo)).tolist()))
    shared = others & set(G)
    assert not shared & (KEEP | SPRINGS) and all(p[0] < 167 for p in shared)
    for p in shared:                                                           # the cave's own rock stands there
        del G[p]
    run = lava_flow.settle({p for p, v in G.items() if 'minecraft:lava' not in v}, SPRINGS, low=80)
    out = [p for p in run if p not in SPRINGS]
    print('lava', len(SPRINGS), 'out of its place', len(out), out[:6])
    assert not out
    no = KEEP | SPRINGS | others
    G.update(trim.place(G, only=lambda c: c not in no))
    walk()
    lk.ensure_trim_crlf_and_write(trim_count)
    lk.check_coplanar(G, FULL)
    kit.write(NAME, {
        'note': '照 SR2 場景檔蓋的出口隧道。圓門和開關已經在 nbt 裡，門關著。植物、吊飾、碎石還沒放。',
        'interfaces': [{'to': '熔岩稜晶主廳', 'at': [209, 101, 87], 'foot_y': 101, 'note': '東口，寬 9'},
                       {'to': '天空區 Hub_LavaExit', 'at': [165, 100, 87], 'foot_y': 100, 'note': '圓門後面接 sky_lava_exit 的山洞，x=165 一階樓梯'}],
        'mechs': [{'kind': 'round_door（圓形大銅門）', 'at': [167, 103, 87], 'facing': 'east', 'block': 'mcslime:labyrinth_round_door[facing=east,gate=shut,part=0..49]'},
                  {'kind': 'portal_switch（迷宮開關）', 'at': [174, 101, 87], 'sr2_node': 'labyrinthPortalSwitch', 'block': 'mcslime:labyrinth_portal_switch',
                   'note': '開哪扇門照 SR2 推測是同一條隧道的圓門，不確定'}]})


if __name__ == '__main__':
    main()
