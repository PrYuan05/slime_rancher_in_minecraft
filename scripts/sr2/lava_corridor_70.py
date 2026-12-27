"""Lava Depths 2, the entrance corridor (SR2 zoneLabValleyEntrance / cellMainEntranceCorridor) and the small hall north of it
(cellSmallConnectionHall_SwitchRoom) at 70%, made anew from SR2's scene file.

A stone hall under a round vault runs from west to east: a round Plort door at the end of its western stairs, two channels of lava under bronze
grates in its floor, four tall lava windows with a basin under each. Two rooms open to the north (the niche of the Rock Plort statue; the small
hall with the steel gate) and two to the south (the niche of a lava spout; a room that has fallen in). In the east the hall ends in a round tube
under bronze hoops, that bends to the entrance hall. The cave of lava steps under it (cellLavaTiers_PlortStatuteB) is a building of its own.

The measures are SR2's own, in the mod's coordinates.
Run from the root of the repo, after lava_plort_hall_70.py and lava_entrance_70.py: python -I -X utf8 scripts/sr2/lava_corridor_70.py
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

NAME = 'lava_corridor'
BASE_TRIM_COUNT = 52865                                                        # what main has: 0..52864 never change
UP, X_AX, Z_AX = lk.UP, lk.X_AX, lk.Z_AX
DARK, GLASS, ROCK = L + 'dark_brick', L + 'dome_glass', 'mcslime:ss_cave_rock'
STAIRS, SLAB, LAMP = L + 'sky_smooth_stairs', L + 'sky_smooth_slab', L + 'capsule_lamp'
LINING = 'mcslime:labyrinth_round_lining[part=%d]'
FULL.update({SMOOTH, COURSING, PAVING, DARK, ROCK})
FEET = 93                                                                      # where one's feet are, all but at the tube's east end
MID = 86.5                                                                     # the middle of the hall, z
PIERS = (312, 316, 324)                                                        # the hall's cross walls, with a stepped opening each
VAULT = 101                                                                    # where the round vault begins
TUBE_Y = 97                                                                    # the middle of the tube, 5.5 blocks in radius
TUBE = ((340, 347, 85), (348, 350, 84), (351, 353, 83), (354, 355, 82), (356, 357, 81), (358, 359, 80))    # from x, to x, z of the middle's cell
HOOPS = ((341.3, 85.5), (350.7, 84.5), (352.4, 83.5), (358.6, 80.5))           # SR2's gold rings: x, z of the middle
WINDOWS = tuple((x, z, s) for x in (327, 334) for z, s in ((81, 1), (91, -1)))  # the middle's x, the wall's z, the way into the hall
AIR, KEEP, SPRINGS, LININGS = set(), set(), set(), {}                          # KEEP: the doors' own cells
HERE = os.path.dirname(os.path.abspath(__file__))


def neighbours():
    out = set()
    for name, lo in (('lava_entrance', (360, 78, 52)), ('lava_plort_hall', (271, 93, 83))):
        _, P, _, _, _ = check_building.load(os.path.join(HERE, '../../src/main/resources/data/mcslime/structure/sr2_bld', name + '.nbt'))
        out |= set(map(tuple, (P + np.array(lo)).tolist()))
    return out


OTHERS = neighbours()


def box(x0, x1, y0, y1, z0, z1):
    return set(itertools.product(span(x0, x1), span(y0, y1), span(z0, z1)))


def lining(section, axis):
    """the numbers of one of round_lining_model.py's round walls, as (across, up): part, for its lower end, between, and its upper end"""
    src = open(os.path.join(os.path.dirname(trim.JAVA), 'LabyrinthRoundLiningData.java'), encoding='utf-8').read()
    n = [int(v) for v in re.findall(r'-?\d+', src[src.index('int[] PARTS'):].split('{', 1)[1])]
    name = list(round_lining_model.SECTIONS).index(section)
    sets = []
    for i in range(len(n) // 4):
        if n[4 * i:4 * i + 2] == [name, axis]:
            c = tuple(n[4 * i + 2:4 * i + 4])
            if not sets or c in sets[-1]:
                sets.append({})
            sets[-1][c] = i
    assert len(sets) == 3 and len({len(s) for s in sets}) == 1, (section, [len(s) for s in sets])
    return sets


def line(section, x0, x1, y, zc):
    low, mid, high = lining(section, 1)
    cut, inside = round_lining_model.cells(section)
    for x in span(x0, x1):
        part = low if x == x0 else high if x == x1 else mid
        for a, q in cut:
            LININGS[x, y + q, zc + a] = LINING % part[a, q]
        AIR.update((x, y + q, zc + a) for a, q in inside)


def rooms():
    """what is open"""
    # the hall: straight walls, the vault over them, and three cross walls with a stepped opening
    for x in span(306, 339):
        if x in PIERS or x == 307:
            AIR.update(box(x, x, FEET, 98, 83, 89) | box(x, x, 99, 100, 84, 88))
        elif x == 306:
            AIR.update(box(x, x, FEET, 99, 84, 88))
        else:
            AIR.update(box(x, x, FEET, VAULT - 1, 82, 90))
    for x0, x1 in ((308, 311), (313, 315), (317, 323), (325, 339)):
        line('vault72', x0, x1, VAULT, 86)
    for x0, x1, zc in TUBE:
        line('frame88', x0, x1, TUBE_Y, zc)
    # north west: the statue looks out of a niche with two frames
    AIR.update(box(300, 311, FEET, 97, 76, 80) | box(307, 311, FEET, 97, 81, 81) | box(308, 310, 98, 98, 81, 81))
    AIR.update(box(299, 299, FEET + 1, 97, 76, 80) | box(298, 298, FEET + 1, 96, 77, 79))
    # the small hall, its aisle in the west, and the way out through the steel gate
    AIR.update(box(317, 322, FEET, 98, 70, 79) | box(317, 322, FEET, 98, 80, 81) | box(318, 321, 99, 99, 80, 81))
    AIR.update((x, y, z) for x, y, z in box(317, 322, 99, 101, 70, 79) if math.hypot(max(abs(x + .5 - 320) - .5, 0), y - 99) < 2.8)
    AIR.update(box(313, 316, FEET, 97, 72, 78) | box(316, 316, 98, 98, 73, 77))
    AIR.update(box(318, 321, FEET, 96, 66, 69) | box(319, 320, 97, 97, 66, 69))
    # south west: the lava spout's niche; south east: the room that has fallen in
    AIR.update(box(306, 311, FEET, 98, 92, 103) | box(306, 311, FEET, 98, 91, 91) - box(306, 306, 98, 98, 91, 91) - box(311, 311, 98, 98, 91, 91))
    AIR.update(box(300, 305, FEET, 97, 95, 99) | box(299, 299, FEET, 97, 95, 99) | box(298, 298, FEET, 96, 96, 98))
    AIR.update(box(317, 322, FEET, 98, 91, 101) - box(317, 317, 98, 98, 91, 91) - box(322, 322, 98, 98, 91, 91))


def walls():
    """two blocks of wall round all that is open, and the floors"""
    skin = {(x + a, y + b, z + c) for x, y, z in AIR | set(LININGS) for a, b, c in itertools.product((-1, 0, 1), repeat=3)} - AIR - set(LININGS)
    back = {(x + a, y + b, z + c) for x, y, z in skin for a, b, c in itertools.product((-1, 0, 1), repeat=3)} - AIR - set(LININGS) - skin
    for p in back:
        G[p] = ROCK
    for x, y, z in skin:
        G[x, y, z] = COURSING if y == FEET or y == 100 or x in (306, 340) else SMOOTH
    for x, y, z in AIR | set(LININGS):
        low = 91 if x > 356 else 92
        if x >= 340 and y <= low:                                              # the tube's paved floor
            LININGS.pop((x, y, z), None)
            AIR.discard((x, y, z))
            G[x, y, z] = PAVING if y == low else DARK
        elif (x, y - 1, z) in skin and y == FEET:
            G[x, y - 1, z] = COURSING if x in PIERS or (x + z) % 9 == 0 and x % 3 == 0 else PAVING
    G.update(LININGS)


def west_end():
    """the stairs up to the round Plort door, in two square frames"""
    for x, y in ((306, 94), (307, 94), (308, 93)):
        for z in span(82, 90):
            if (x, y, z) in AIR:
                for h in span(FEET, y - (x > 306)):
                    G[x, h, z] = SMOOTH
                if x > 306:
                    G[x, y, z] = STAIRS + '[facing=west,half=bottom,shape=straight]'
    lk.gem_door(G, KEEP, (305, 97, 86), 'east')
    for x, half, top in ((307.0, 2.5, 100.0), (308.0, 2.5, 101.0)):            # a raised edge along each frame's top
        lk.bar_nc((x + .05, top + .2, MID - half), (x + .05, top + .2, MID + half), X_AX, .34, .22, 'wall90', max_len=.95)


def hall_dress():
    for x in (331, 338):                                                       # stone ribs under the vault, on flat pillars
        lk.arc_nc(np.array([x + .5, float(VAULT), MID]), Z_AX * 4.28, UP * 4.28, X_AX, 0, 180, .5, .96, 'wall90', n_seg=12)
        for s in (-1, 1):
            z = MID + s * 4.28
            lk.bar_nc((x + .5, 93.03, z), (x + .5, 100.96, z), X_AX, .5, .84, 'wall80', max_len=.98)
    for x0, x1 in ((312, 320), (323, 331)):                                    # the channels of lava in the floor
        for x in span(x0 - 1, x1 + 1):
            for z in span(84, 88):
                edge = x in (x0 - 1, x1 + 1) or z in (84, 88)
                G[x, 90, z] = DARK
                G[x, 91, z] = DARK if edge else 'minecraft:lava[level=0]'
                if not edge:
                    G[x, 92, z] = GLASS
                    SPRINGS.add((x, 91, z))
        for z in (85.35, 86.05, 86.95, 87.65):
            lk.bar_nc((x0 + .08, 93.06, z), (x1 + .92, 93.06, z), UP, .09, .06, 'bronze', max_len=.95)
        for x in range(x0 + 1, x1 + 1, 3):
            lk.bar_nc((x + .5, 93.11, 85.12), (x + .5, 93.11, 87.88), UP, .10, .05, 'bronze', max_len=.9)
    for x, z, s in WINDOWS:                                                    # the lava windows, a basin under each
        for a in span(x - 2, x + 2):
            for y in span(93, 101):
                hole = abs(a - x) < 2 and 93 < y < 101
                for deep, state in ((0, None), (1, GLASS), (2, 'minecraft:lava[level=0]'), (3, DARK)):
                    p = (a, y, z - s * deep)
                    if hole and state is None:
                        G.pop(p, None)
                    else:
                        G[p] = state if hole else COURSING if not deep else DARK
                        if hole and deep == 2:
                            SPRINGS.add(p)
        lk.draw_lava_bronze_grate(x + .5, 93.98, z + .55, out_axis=-Z_AX, width=2.76, mat='bronze')
        front = z + 1.02 if s > 0 else z - .02
        lk.arc_nc(np.array([x + .5, 93.42, front]), X_AX * 1.48, Z_AX * (1.02 * s), UP, 0, 180, .24, .80, 'wall80', n_seg=12, jitter=.015)
        lk.arc_nc(np.array([x + .5, 93.86, front]), X_AX * 1.54, Z_AX * (1.06 * s), UP, 0, 180, .30, .14, 'wall100', n_seg=12, jitter=.015)


def small_hall():
    """a round vault of six blocks, a stone rib at each end, and the steel gate under its arch"""
    for z in span(70, 79):
        rib = z in (70, 79)
        r = 2.95 + z % 2 * .012                                                # the slices reach into each other by a hair, so no gap shows
        lk.arc_nc(np.array([320.0, 99.0 + z % 2 * .015, z + .5]), X_AX * r, UP * r, Z_AX, 0, 180, .52 if rib else .36, 1.04, 'wall90' if rib else 'wall70', n_seg=12,
                  jitter=.01)
    middle = 93 + 38 / 16                                                      # the arch's middle, waterworks_gate_small's own
    for q in ((318, 96), (321, 96), (319, 97), (320, 97)):
        for z in (66, 67, 68, 69):
            G.pop((*q, z), None)
    for z in (66, 67, 68, 69):                                                 # the stone round the gate's round top
        r = 2.52 + z % 2 * .012
        lk.arc_nc(np.array([320.0, middle + z % 2 * .015, z + .5]), X_AX * r, UP * r, Z_AX, 0, 180, .64, 1.04, 'wall70', n_seg=12, jitter=.01)
    for column in span(-2, 1):
        for row in span(0, 3):
            if (32 if column in (-2, 1) else 16) ** 2 + max(0, 16 * (row + 1) - 38) ** 2 <= 35 ** 2:
                p = (320 + column, 93 + row, 69)
                G[p] = 'mcslime:waterworks_gate_small[axis=x,gate=shut,part=%d]' % (8 * row + column + 4)
                KEEP.add(p)
    lk.arc_nc(np.array([320.0, middle, 70.06]), X_AX * 2.30, UP * 2.30, Z_AX, 0, 180, .22, .30, 'steel', n_seg=12)
    lk.arc_nc(np.array([320.0, middle, 70.12]), X_AX * 2.66, UP * 2.66, Z_AX, 0, 180, .42, .52, 'wall90', n_seg=12)
    for s in (-1, 1):
        lk.bar_nc((320 + s * 2.30, 93.03, 70.06), (320 + s * 2.30, middle - .04, 70.06), Z_AX, .22, .30, 'steel', max_len=.95)
        lk.bar_nc((320 + s * 2.66, 93.03, 70.12), (320 + s * 2.66, middle - .04, 70.12), Z_AX, .42, .52, 'wall90', max_len=.95)


def side_windows():
    """two lava windows in the small hall's eastern wall"""
    for z in (73, 77):
        for a in span(z - 2, z + 2):
            for y in span(93, 99):
                hole = abs(a - z) < 2 and 93 < y < 99
                for deep, state in ((0, None), (1, GLASS), (2, 'minecraft:lava[level=0]'), (3, DARK)):
                    p = (323 + deep, y, a)
                    if hole and state is None:
                        G.pop(p, None)
                    elif hole:
                        G[p] = state
                        if deep == 2:
                            SPRINGS.add(p)
                    else:
                        G[p] = DARK if deep else COURSING
        x, m = 323.45, z + .5
        for d in (-1.05, -.52, 0., .52, 1.05):
            lk.bar_nc((x, 94.02, m + d), (x, 97.45 if d else 96.55, m + d), -X_AX, .09, .10, 'bronze')
        for y, w in ((94.38, .10), (96.65, .11)):
            lk.bar_nc((x + .06, y, m - 1.25), (x + .06, y, m + 1.25), -X_AX, w, w, 'bronze', max_len=.95)
        for s in (-1, 1):
            lk.bar_nc((x - .08, 94.02, m + s * 1.28), (x - .08, 96.68, m + s * 1.28), -X_AX, .12, .14, 'bronze')
        for dx, y, r, w, h in ((.07, 97.55, .72, .13, .11), (.12, 97.55, .30, .09, .08)):
            lk.arc_nc(np.array([x + dx, y, m]), Z_AX * r, UP * r, -X_AX, 0, 360, w, h, 'bronze', n_seg=16, jitter=.018)
        lk.arc_nc(np.array([x - .03, 96.65, m]), Z_AX * 1.28, UP * 1.95, -X_AX, 0, 180, .14, .14, 'bronze', n_seg=12)


def niches():
    for x, z in itertools.product((299, 298), span(76, 80)):                   # the statue's
        if (x, 94, z) in AIR:
            G[x, 93, z] = COURSING
    for z in (96, 97, 98):                                                     # the lava spout, and its basin in the floor
        G[298, 95, z] = 'minecraft:lava[level=0]'
        SPRINGS.add((298, 95, z))
        G[298, 93, z] = G[298, 94, z] = SMOOTH
    for x, z in itertools.product(span(299, 301), span(95, 99)):
        G[x, 91, z] = DARK
        if 96 <= z <= 98 and x < 301:
            G[x, 92, z] = 'minecraft:lava[level=0]'
            SPRINGS.add((x, 92, z))
        else:
            G[x, 92, z] = COURSING


def fallen():
    """the far ends of the two southern rooms lie under what came down"""
    rng = np.random.default_rng(3)
    for x0, x1, z0, z1 in ((306, 311, 99, 103), (317, 322, 95, 101)):
        for x in span(x0, x1):
            for z in span(z0, z1):
                high = min(6.0, (z - z0 + 1) * 1.05 + abs(x - (x0 + x1) / 2) * .45 + rng.uniform(-.5, .5))
                for y in range(FEET, 99):
                    if y - FEET + 1 <= high:
                        G[x, y, z] = COURSING if rng.random() < .22 else ROCK
                    elif y - FEET + .5 <= high and (x, y - 1, z) in G:
                        G[x, y, z] = SLAB + '[type=bottom,waterlogged=false]'


def lamps():
    for x, y, z, way in ((313, 96, 82, 'south'), (315, 96, 90, 'north'), (308, 96, 76, 'south')):
        back = (x, y, z - 1 if way == 'south' else z + 1)
        assert G.get(back) in FULL and (x, y, z) not in G, (x, y, z, G.get(back))
        G[x, y, z] = f'{LAMP}[facing={way}]'


def walk():
    """every room can be reached on foot from the entrance hall, and left again"""
    solid = lambda p: p in G and not re.search('lava\\[|trim|lamp|lining', G[p])
    stand = lambda x, y, z: solid((x, y - 1, z)) and not any(solid((x, h, z)) or 'lava[' in G.get((x, h, z), '') for h in (y, y + 1))
    half = lambda x, y, z: re.search('stairs|slab', G.get((x, y, z), '')) and not solid((x, y + 1, z)) and not solid((x, y + 2, z))
    ok = lambda p: stand(*p) or half(*p)
    seen, todo = {(357, 92, 81)}, [(357, 92, 81)]
    while todo:
        x, y, z = todo.pop()
        for (a, b), up in itertools.product(kit.FLAT, (1, 0, -1)):
            q = (x + a, y + up, z + b)
            if q not in seen and q[0] < 360 and ok(q):
                seen.add(q)
                todo.append(q)
    for name, p in (('west door', (306, 95, 86)), ('statue', (300, 93, 78)), ('steel gate', (320, 93, 71)), ('aisle', (314, 93, 75)),
                    ('lava spout', (303, 93, 97)), ('fallen room', (320, 93, 93))):
        assert p in seen, ('cannot walk to', name, p)
    print('on foot to all six places,', len(seen), 'cells')


def main():
    trim_count = len(trim.book())
    assert trim_count >= BASE_TRIM_COUNT
    rooms()
    walls()
    west_end()
    hall_dress()
    side_windows()
    small_hall()
    niches()
    fallen()
    for x, z in HOOPS:
        lk.arc_nc(np.array([x, float(TUBE_Y), z]), Z_AX * 5.18, UP * 5.18, X_AX, -54 if x < 356 else -72, 234 if x < 356 else 252, .46, .44, 'bronze', step=1.0)
    lamps()
    for p in [p for p in G if p in OTHERS or p[0] > 359]:
        del G[p]
    dry = {p for p, v in G.items() if 'minecraft:lava' not in v}
    run = lava_flow.settle(dry, SPRINGS, low=80)
    run = {p: lv for p, lv in run.items()}
    G.update({p: f'minecraft:lava[level={lv}]' for p, lv in run.items()})
    out = [p for p in run if p not in AIR and p not in SPRINGS]
    print('lava', len(run), 'springs', len(SPRINGS), 'out of its place', len(out), out[:6])
    assert not out
    no = KEEP | OTHERS | set(run)
    cells = trim.place(G, only=lambda c: c not in no)
    G.update(cells)
    walk()
    lk.ensure_trim_crlf_and_write(trim_count)
    lk.check_coplanar(G, FULL)
    kit.write(NAME, {
        'note': '照 SR2 場景檔重新量、重新蓋的走廊和小連接廳。門已經在 nbt 裡，關著。底下的熔岩階梯洞窟（cellLavaTiers_PlortStatuteB）在 SR2 是另一個區，不在這一棟。'
                '植物、吊燈、鋼管還沒放。',
        'interfaces': [{'to': '入口大廳', 'at': [359, 92, 80], 'foot_y': 92, 'note': '圓管東口；合入地圖時拿掉入口大廳 x=360 的暫封'},
                       {'to': 'Plort 門走廊', 'at': [304, 95, 86], 'foot_y': 95, 'note': '西邊的圓門'},
                       {'to': '地板開關房', 'at': [320, 93, 66], 'foot_y': 93, 'note': '鋼門後面，寬 4'}],
        'mechs': [{'kind': 'gem_door（Plort 圓門）', 'at': [305, 97, 86], 'facing': 'east', 'sr2_node': 'objLabyrinthPlortDoor01Small (2)',
                   'block': 'mcslime:labyrinth_tower_gem_door[facing=east,gate=shut,part=0..49]', 'note': '開門的雕像要由使用者定'},
                  {'kind': 'steel_gate（鋼門）', 'at': [320, 93, 69], 'sr2_node': 'labyrinthDoor_simple', 'block': 'mcslime:waterworks_gate_small[axis=x,gate=shut]'},
                  {'kind': 'plort_statue（Rock）', 'at': [299, 94, 78], 'facing': 'east', 'sr2_node': 'PlortSwitch Rock', 'note': '壁龕已留，雕像還沒放'}]})


if __name__ == '__main__':
    main()
