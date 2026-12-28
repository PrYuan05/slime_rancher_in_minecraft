"""Lava Depths 6, the floor switch room (SR2 zoneLabValleyEntrance_B / cellFloorSwitchRoom and cellLavaFloor) at 70%.

A round hall, its north half fallen in under cooled lava. In the middle of its floor lies a round door of glass (SR2 calls it Floor Door) over a
lower cave; the switch for it stands outside a bronze door high up in the west, on top of a round tower. In the east a cave with three stone
slimes behind a wall that is not stable. The south doorway leads to the small hall (lava_corridor).

The rocks are SR2's own, as cells (lava_floor_switch_rocks.npz: 1 red, 2 violet, 3 cooled lava, 4 masonry).
Run from the root of the repo: python -I -X utf8 scripts/sr2/lava_floor_switch_70.py
"""
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage as nd
import check_building
import copper_trim as trim
import dream_kit as kit
import lava_flow
import lava_kit as lk
import sr2_building
from dream_kit import G, L, SMOOTH, COURSING, PAVING, FULL, disc, span

NAME = 'lava_floor_switch'
UP, X_AX, Z_AX = lk.UP, lk.X_AX, lk.Z_AX
RED, CAVE, COLD = 'mcslime:ember_clay_red', 'mcslime:ss_cave_rock', 'minecraft:gray_terracotta'
DARK, CLEAR, ROUND, STAIRS = L + 'dark_brick', L + 'ash_glass', L + 'sky_round_corner', L + 'sky_smooth_stairs'
FULL.update({SMOOTH, COURSING, PAVING, RED, CAVE, COLD, DARK})
rocks = np.load(os.path.join(kit.HERE, 'lava_floor_switch_rocks.npz'))
LO, K = rocks['lo'], rocks['K']
HI = LO + K.shape
X, Y, Z = np.meshgrid(*(np.arange(a, b) + .5 for a, b in zip(LO, HI)), indexing='ij')
FEET, LOW, HIGH = 92, 84, 101                                                  # the hall, the cave under it, the tower's top with the bronze door
HATCH = (320.5, 53.5)
PILLARS = ((308.5, 51.5), (308.5, 59.5), (315.5, 64.5), (323.5, 64.5), (331.5, 51.5), (331.5, 59.5))
WEST, EAST = (307.5, 55.0), (333.5, 55.5)                                      # the two round towers
FALLS = ((320, 41, 108, 94), (327, 41, 101, 94))            # x, z, where the lava comes out, the pool it falls into
# the cooled lava in round heaps, ring on ring (magmaClump): middle, foot, how far each ring reaches
HEAPS = (((324.5, 43.5), FEET, (2.5, 2.7, 2.4, 2.0, 2.3, 2.1, 1.7, 1.8, 1.6, 1.2, .8)), ((320.5, 45.5), FEET, (2.5, 2.2, 1.4)),
         ((331.5, 43.5), FEET, (2.4, 2.6, 2.1, 1.7, 1.0)), ((330.5, 50.5), FEET, (1.9, 2.1, 1.6, 1.8, 1.4, .8)), ((317.5, 42.5), FEET, (1.9, 2.0, 1.8, 1.5, 1.0)))
KEEP, SPRINGS = set(), set()
far = lambda c: np.hypot(X - c[0], Z - c[1])
at = lambda p: tuple(np.array(p) - LO)


def fill(mask, state):
    for i, j, k in np.argwhere(mask):
        G[int(i + LO[0]), int(j + LO[1]), int(k + LO[2])] = state


def bend(x):
    """the round corners of the hall: 1 at the wall's face"""
    return np.hypot((X - x) / 9.5, (Z - 59.5) / 7)


def space():
    """what is open: the hall, the cave in the east, the slimes' corner, the cave below, and the ways out"""
    corner = (Z > 59.5) & ((X < 316) & (bend(316) > 1) | (X > 324) & (bend(324) > 1))
    plan = (X > 306.5) & (X < 333.5) & (Z > 37) & (Z < 66) & ~corner
    dome = ((X - 320.5) / 13.5) ** 2 + ((Z - 53) / 15) ** 2 + ((Y - 105) / 8.5) ** 2 < 1
    hall = plan & (Y > FEET) & ((Y < 106) | dome)
    nook = ((far(EAST) < 4) & (X > 331) | (far(WEST) < 4) & (X > 307) & (X < 311) & (np.abs(Z - 55.5) < 3.6)) & (Y > HIGH) & (Y < 106)
    cave = (((X - 340) / 9.5) ** 2 + ((Z - 40) / 8.5) ** 2 + ((Y - 92) / 11) ** 2 < 1) & (Y > 91)
    cave |= (X > 328) & (X < 338) & (Z > 42.5) & (Z < 49) & (Y > FEET) & (Y < 98)
    slimes = (((X - 349.5) / 5.6) ** 2 + ((Z - 31.8) / 5.6) ** 2 + ((Y - 92) / 8) ** 2 < 1) & (Y > 91)
    slimes |= (np.abs((X - 344.5) * .5 + (Z - 36) * .87) < 3) & (np.abs((X - 344.5) * .87 - (Z - 36) * .5) < 4) & (Y > 91) & (Y < 98)
    below = ((np.hypot(X - 321, Z - 53) < 8.2) | (X > 317) & (X < 324) & (Z > 53) & (Z < 70)) & (Y > LOW) & (Y < np.where(Z > 62, 88, 90))
    shaft = (far(HATCH) < 4.6) & (Y > LOW) & (Y < FEET)
    north = (X > 304) & (X < 313) & (Z > 42) & (Z < 47) & (Y > FEET) & (Y < 97)
    outside = (X > 298) & (X < 305) & (np.abs(Z - 55.5) < 2.6) & (Y > HIGH) & (Y < 106)
    return hall, nook, cave | slimes, below | shaft, north, outside


def masonry(hall):
    """the round corners, the wall over the south doorway, the pillars and the two towers"""
    for c, side in (((316, 59.5), X < 316), ((324, 59.5), X > 324)):
        r = bend(c[0])
        fill(side & (Z > 59.5) & (r > 1) & (r < 1.22) & (Y > 90) & (Y < 113), SMOOTH)
        fill(side & (Z > 59.5) & (r > 1) & (r < 1.22) & ((Y > 90) & (Y < 93) | (Y > 104) & (Y < 106)), COURSING)
    fill((X > 316) & (X < 324) & (Z > 66) & (Z < 68) & (Y > 90) & (Y < 113), SMOOTH)
    for x, z in PILLARS:                                                       # the mod's round pillar, narrower towards the top, as high as SR2's
        for layer in range(13):
            for (a, b), cell in sr2_building.PILLAR_CELLS.items():
                p = (int(x) + a, FEET + layer, int(z) + b)
                G[p] = f'{L}pillar_tapered[cell={cell},layer={layer}]'
                KEEP.add(p)
        for a in (-1, 0, 1):
            for b in (-1, 0, 1):
                G[int(x) + a, FEET + 13, int(z) + b] = COURSING
    for c in (WEST, EAST):
        for y in range(FEET, HIGH):
            kit.rounded(disc(c, 3.3), y, COURSING if y == HIGH - 1 else SMOOTH, ROUND)


def floor():
    """paving, the raised way in from the south, and the glass door in the middle"""
    for x in span(317, 323):
        for z in span(60, 65):
            G[x, FEET, z] = PAVING
        G[x, FEET, 59] = STAIRS + '[facing=south,half=bottom,shape=straight]'
    glass = disc(HATCH, 4.75)
    for x, z in disc(HATCH, 6):
        G[x, 90, z] = G[x, 91, z] = COURSING
    for x, z in glass:
        G.pop((x, 90, z), None)
        G[x, 91, z] = CLEAR
    m = np.array([HATCH[0], 92.05, HATCH[1]])
    lk.arc_nc(m, X_AX * 4.62, Z_AX * 4.62, UP, 0, 360, .94, .12, 'bronze', step=.8)
    lk.arc_nc(m, X_AX * 2.45, Z_AX * 2.45, UP, 0, 360, .34, .10, 'bronze', step=.6)
    for a in (X_AX, Z_AX):
        for s in (-1, 1):
            lk.bar_nc(m + a * s * 2.64 - UP * .03, m + a * s * 4.12 - UP * .03, UP, .36, .05, 'bronze')
    lk.bar_nc(m - X_AX * 1.3, m + X_AX * 1.3, UP, .30, .07, 'bronze')
    for s in (-1, 1):
        lk.arc_nc(m + X_AX * s * 3.3 - UP * .03, X_AX * -s * 1.85, Z_AX * 1.85, UP, -40, 40, .26, .05, 'bronze', step=.8)


def bronze():
    for c, a0, a1, low in ((WEST, -80, 80, 93.1), (EAST, 100, 260, 93.14)):      # the east one a hair higher: its faces lay in the pillars' own
        for y, r in ((low, 3.46), (100.45, 3.46)):
            lk.arc_nc(np.array([c[0], y, c[1]]), X_AX * r, Z_AX * r, UP, a0, a1, .44, .72, 'bronze', step=1.0)
    for c, a0, a1 in (((316, 59.5), 100, 170), ((324, 59.5), 10, 80)):
        for y in (104.13, 106.07):
            lk.arc_nc(np.array([c[0], y, c[1]]), X_AX * 9.0, Z_AX * 6.5, UP, a0, a1, .5, .62, 'bronze', step=1.0)


def door():
    """the bronze door on the west tower, shut, and the switch outside it"""
    for y in span(HIGH - 1, 107):
        for z in span(52, 58):
            for x in (305, 306):
                G[x, y, z] = COURSING if y in (HIGH - 1, 107) else SMOOTH
    for y in span(HIGH, HIGH + 3):
        for z in span(53, 56):
            G.pop((305, y, z), None)
            G[306, y, z] = f'{L}copper_gate[gate=shut,part={(56 - z) + 4 * (y - HIGH)},turn=2]'
            KEEP.add((306, y, z))
    m = np.array([307.16, 103.6, 55.0])                                          # the arch round it, the plate with the sign over it, and a sill
    lk.arc_nc(m, Z_AX * 2.42, UP * 2.6, X_AX, 0, 180, .62, .42, 'wall80', n_seg=12, jitter=.01)
    for k in (-1, 1):
        lk.bar_nc((307.16, 101.02, 55 + k * 2.42), (307.16, 103.58, 55 + k * 2.42), X_AX, .60, .40, 'wall80')
    G[307, 105, 55] = f'{L}symbol_plate[facing=east,lit=false]'                  # its middle lies on the edge between two blocks, as the gate's does
    for a, b in ((52 + 5 / 16, 53), (53, 54), (54, 55), (55, 56), (56, 57), (57, 57 + 11 / 16)):       # the sill, on whole pixels and cut where the blocks are
        trim.box((307.25, HIGH + 1 / 8, (a + b) / 2), Z_AX, X_AX, UP, ((b - a) / 2, 1 / 4, 1 / 8), 'bronze', (int(a < 53), int(b > 57), 1, 1, 0, 1))
    G[300, HIGH, 55] = f'{L}portal_switch[active=false,facing=west,lift=up]'
    KEEP.add((300, HIGH, 55))


def heaps():
    for h, ((x, z), foot, rows) in enumerate(HEAPS):                            # each heap a hair higher or lower than the next: no two tops in one plane
        for n, r in enumerate(rows):
            y = foot + n
            for a, b in disc((x, z), r):
                if max(np.hypot(a + i - x, b + k - z) for i in (0, 1) for k in (0, 1)) < r - .12 and n < len(rows) - 1:
                    G[a, y, b] = COLD
            mid = np.array([x, y + .5 + (h - 2) * .005, z])
            if r > 1.85:
                lk.arc_nc(mid, X_AX * (r - .45), Z_AX * (r - .45), UP, 0, 360, .9, .97, 'cold', n_seg=16, jitter=.0125)
            else:                                                              # four bars across each other: round enough, and closed on top
                for k in range(4):
                    a = np.radians(45 * k + 22.5 * (n % 2))
                    lk.box_nc(mid - UP * .035 * k, X_AX * np.cos(a) + Z_AX * np.sin(a), Z_AX * np.cos(a) - X_AX * np.sin(a), UP, (r * .96, r * .40, .485), 'cold')


def falls(air):
    """three falls down the cooled lava, each into a pool with a rim"""
    for x, z, top, pool in FALLS:
        for a, b in span2(x, z):
            for y in span(pool, top):
                G.pop((a, y, b), None)
            G[a, pool - 1, b] = COLD
            for y in (top + 1, top + 2):
                G[a, y, b] = COLD
            if (a, b) != (x, z):                                               # one block of lava comes down into a pool of two by two
                G[a, top, b] = COLD
            SPRINGS.add((a, pool, b))
        SPRINGS.add((x, top, z))
        for a in span(x - 1, x + 2):
            for b in span(z - 1, z + 2):
                if (a, b) not in span2(x, z):
                    for y in span(FEET, pool):
                        G[a, y, b] = COLD
                    G[a, top, b] = COLD
                    if b < z:                                                  # rock behind the fall
                        for y in span(pool, top + 1):
                            G[a, y, b] = COLD


def span2(x, z):
    return {(x + i, z + k) for i in (0, 1) for k in (0, 1)}


def walk():
    high = lambda p: .5 if 'stairs' in G.get(p, '') or 'slab' in G.get(p, '') else 0
    solid = lambda p: p in G and not re.search('lava\\[|copper_trim', G[p])
    free = lambda p: not solid(p) and 'lava[' not in G.get(p, '')
    stand = lambda x, y, z: solid((x, y - 1, z)) and (free((x, y, z)) or high((x, y, z))) and free((x, y + 1, z))

    def reach(start):
        assert stand(*start), start
        seen, todo = {start}, [start]
        while todo:
            x, y, z = todo.pop()
            for a, b in kit.FLAT:
                for up in (1, 0, -1, -2, -3):
                    q = (x + a, y + up, z + b)
                    if stand(*q) and (up < 1 or free((x, y + 2, z))) and all(free((q[0], h, q[2])) for h in range(q[1] + 1, y + 2)):
                        if q not in seen:
                            seen.add(q)
                            todo.append(q)
                        break
        return seen
    seen, low = reach((320, 93, 64)), reach((320, LOW, 60))
    for name, near in (('the glass door', (320, 92, 53)), ('the east cave', (340, 91, 42)), ('the stone slimes', (348, 91, 33)), ('the northwest tunnel', (307, 92, 44))):
        d = min(abs(p[0] - near[0]) + abs(p[2] - near[2]) + abs(p[1] - near[1]) for p in seen)
        print('on foot to', name, d <= 2, d)
    print('hall', len(seen), 'cells; below', len(low), 'cells')


def main():
    trim_count = len(trim.book())
    hall, nook, caves, below, north, outside = space()
    air = hall | nook | caves | below | north | outside
    rock = np.isin(K, (1, 2, 3))
    rock = nd.binary_closing(rock, iterations=1) | rock
    towers = (far(WEST) < 3.3) | (far(EAST) < 3.3)
    # the rocks count where the hall has fallen in, in the caves and below; the middle of the hall stays clear
    ruin = hall & (Z < 46) | hall & (K == 3) & ((Z < 50) | (X > 325) & (Z < 55)) & (far(HATCH) > 6.2) & (Y < 104) | caves | below & (far(HATCH) > 5.2) | north & (X > 309)
    masonry_ = ruin & (K == 4) & ~below
    solid = ruin & (rock | (K == 4) & ~below)
    solid &= ~((X > 317.5) & (X < 323.5) & (Z > 50) & (Y < 88))                      # one can walk through the cave below
    way = np.zeros_like(air)                                                      # through SR2's cave door, and on to the slimes
    for (x0, z0), (x1, z1), foot in (((325, 48.4), (338, 43), FEET), ((338, 42), (349, 33), 91)):
        t = (((X - x0) * (x1 - x0) + (Z - z0) * (z1 - z0)) / ((x1 - x0) ** 2 + (z1 - z0) ** 2)).clip(0, 1)
        way |= (np.hypot(X - x0 - t * (x1 - x0), Z - z0 - t * (z1 - z0)) < (1.5 if foot == FEET else 2.3)) & (Y > foot) & (Y < foot + 4.6)
    for x, z, top, pool in FALLS:                                                # nothing stands before a fall
        way |= (X > x - 1) & (X < x + 3) & (Z > z) & (Z < 48) & (Y > pool + 1) & (Y < top + 1)
    for (x, z), foot, rows in HEAPS:
        way |= (far((x, z)) < rows[0] + .2) & (Y > foot) & (Y < foot + len(rows) + 1)
    air |= way
    solid &= ~way
    open_ = air & ~solid
    lab, _ = nd.label(open_)
    seeds = {lab[at(p)] for p in ((320, 96, 56), (320, 86, 55), (302, 103, 55), (333, 103, 55), (340, 95, 41), (349, 94, 32), (306, 94, 44))} - {0}
    main_air = np.isin(lab, list(seeds))
    main_air = nd.binary_opening(main_air, iterations=1) & main_air | main_air & (nd.uniform_filter(main_air.astype(float), 3) > .4)
    kind = np.where(K == 3, 3, np.where(K == 1, 1, 2))
    near = nd.distance_transform_edt(~rock, return_distances=False, return_indices=True)
    kind = kind[tuple(near)]                                                        # a cell takes the kind of the nearest rock
    votes = np.stack([nd.uniform_filter((kind == n).astype(np.float32), 7) for n in (1, 2, 3)])   # big patches of one stone, no mixture
    kind = votes.argmax(0) + 1
    shell = nd.binary_dilation(main_air, nd.generate_binary_structure(3, 3), iterations=2) & ~main_air
    for n, state in ((1, RED), (2, CAVE), (3, COLD)):
        fill(shell & (kind == n), state)
    fill(shell & masonry_, SMOOTH)
    body = nd.binary_dilation(hall & (Z > 47) & (Y < 106), nd.generate_binary_structure(3, 3), iterations=1) & shell & (Z > 47) & ~solid
    fill(body, SMOOTH)
    fill(shell & (Y > 90) & (Y < FEET) & (X > 307) & (X < 333) & (Z > 45) & (Z < 66), PAVING)
    masonry(hall)
    floor()
    bronze()
    door()
    falls(main_air)
    heaps()
    for p in [p for p in G if p[2] > 65 and p[1] < 99 and 316 <= p[0] <= 323 and p[1] > 89]:   # the small hall's own passage begins here
        del G[p]
    for p in [p for p in G if p[2] > 69 and p[1] < 90]:                         # the cave of lava steps begins there (lava_tiers)
        del G[p]
    for p in [p for p in G if 307 <= p[0] <= 310 and 92 <= p[1] <= 95 and p[2] < 37]:       # the way into the tunnel in the middle (lava_mid_tunnel)
        del G[p]
    others = set()
    folder = os.path.join(kit.HERE, '../../src/main/resources/data/mcslime/structure/sr2_bld')
    for name in ('lava_corridor', 'lava_plort_hall', 'lava_main_room', 'lava_entrance'):
        _, P, _, _, _ = check_building.load(os.path.join(folder, name + '.nbt'))
        others |= set(map(tuple, (P + np.array(ORIGIN[name])).tolist()))
    shared = others & set(G)
    print('left to the neighbours', len(shared))
    assert not shared & (KEEP | SPRINGS)
    for p in shared:
        del G[p]
    for p in [p for p in G if 314 <= p[0] <= 326 and 83 <= p[1] <= 89 and p[2] == 43 and G[p] in FULL]:           # a wall of stone around that door
        G[p] = SMOOTH
    for p in [p for p in G if 318 <= p[0] <= 322 and 84 <= p[1] <= 88 and 43 <= p[2] <= 47]:        # the round Plort door to the fire river stands here (it is in lava_river)
        del G[p]
    kit.no_pits()
    run = lava_flow.settle({p for p, v in G.items() if 'copper_trim' not in v}, SPRINGS, low=int(LO[1]))
    columns = {(a, y, b) for x, z, top, pool in FALLS for a, b in span2(x, z) for y in span(pool, top)}
    out = [p for p in run if p not in columns]
    print('lava', len(run), 'outside its falls and pools', len(out), out[:8])
    for p, lv in run.items():
        G[p] = f'minecraft:lava[level={lv}]'
    no = KEEP | set(run) | others
    G.update(trim.place(G, only=lambda c: c not in no))
    walk()
    lk.ensure_trim_crlf_and_write(trim_count)
    lk.check_coplanar(G, FULL)
    kit.write(NAME, {
        'note': '照 SR2 場景檔蓋的地板開關房和它下面的洞。銅門和開關在 nbt 裡，門關著；地板門是玻璃，也關著。石像、不穩定牆、鋼管、燈、植物、碎石還沒放。',
        'interfaces': [{'to': '小連接廳（lava_corridor）', 'at': [320, 93, 66], 'foot_y': 93, 'note': '南口，鋼門在 z=69'},
                       {'to': '中層熔岩隧道 cellMidLavaTunnel', 'at': [308, 92, 37], 'foot_y': 92, 'note': 'lava_mid_tunnel'},
                       {'to': '下層岩洞 cellLowerCaveMaze_B', 'at': [298, 101, 55], 'foot_y': 101, 'note': '西邊銅門外，暫時封住'},
                       {'to': '熔岩階梯洞窟 lava_tiers', 'at': [320, 84, 70], 'foot_y': 84, 'note': '圓銅圈門在 z=71'}],
        'mechs': [{'kind': 'floor_door（玻璃地板門）', 'at': [320, 91, 53], 'radius': 4.1, 'sr2_node': 'Floor Door', 'opened_by': [300, 101, 55]},
                  {'kind': 'copper_gate（符號銅門 labyDoorRunes_bronze，用迷宮銅柵門加石環和符號牌）', 'at': [306, 101, 53], 'facing': 'east', 'block': 'mcslime:labyrinth_copper_gate[gate=shut,part=0..15,turn=2]'},
                  {'kind': 'portal_switch（迷宮開關）', 'at': [300, 101, 55], 'sr2_node': 'labySwitchRunes'},
                  {'kind': 'unstable_wall（不穩定牆）', 'at': [344, 91, 36], 'sr2_node': 'Discordant Wall', 'note': '擋在三座石像前'},
                  *({'kind': 'ruin_slime_statue（石像）', 'at': p} for p in ([349, 92, 28], [351, 94, 30], [353, 91, 34]))]})


ORIGIN = {'lava_corridor': (296, 90, 66), 'lava_plort_hall': (271, 93, 82), 'lava_main_room': (210, 83, 56), 'lava_entrance': (360, 78, 52)}

if __name__ == '__main__':
    main()
