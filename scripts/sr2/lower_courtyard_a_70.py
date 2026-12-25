"""The lower courtyard A at 70% (SR2 zoneLabyrinthHub, cellHub_LowerCourtyard_A), to sr2_bld/lower_courtyard_a.nbt and _mechs.json.

Laid from the sizes of SR2's drum, planters, rings and stairs, as Tower D is; what grows on it follows the user's recording (play5
seg_000, 4:01 to 4:12). It is the way back from the core's long road: the road's south hill (feet 86), this lawn, the round stairs, Tower D's garden.

Frame: x = 0.7(sx-1378), y = 100+0.7(sy-73), z = 20-0.7(sz+1059); s = SR2's own. South is +z. feet: the height one stands at.

  drum     round, its middle (38, 30.1), radius 31.9, feet 87; Tower C stands in its west, Tower D in its north-east, the main bridge's foot in
           its south-east. The middle courtyard's two round walls bound it in the south; that courtyard is not built yet and its place is empty
  pond     a round pool with the moon ring on a stone in it, copper and stone rings round it, a grate beside it
  stairs   a quarter turn from the lawn to Tower D's west garden (feet 90)

Cells of the neighbours are left to them. Tower D and the road are on branches of their own until they are merged: read from there then.

Run from the root of the repo: python -I scripts/sr2/lower_courtyard_a_70.py [--out=<.nbt>]
"""
import json
import os
import random
import subprocess
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import check_building
import connection_70 as south
import garden_70 as garden
import mod_trees
import sky_bridges_70
import sr2_building
from garden_70 import COPPER, FLAT, G, L, MOSS, PAVING, SMOOTH, WATER, add, body, box2, disc, empty, far, log, ring, span

BLD = 'src/main/resources/data/mcslime/structure/sr2_bld/'
OUT = BLD + 'lower_courtyard_a.nbt'
COURSING = L + 'sky_coursing'
NEAR = {'tower_c': None, 'lower_bridge': None, 'main_bridge': None, 'tower_d': 'origin/claude/sky-tower-d-70', 'core_road': 'origin/claude/core-road-70'}
BESIDE, WHOSE = garden.BESIDE, {}
C, R, LOW, F = (38.05, 30.1), 31.9, 68, 87
POND = (30.5, 31.5)
MIDDLE = [((30.6, 73.8), 29.1), ((15.05, 61.65), 17.95)]                                 # the middle courtyard's round walls: middle, radius
STAIRS = (47.4, 27.85)
GAP = [(69, z) for z in span(30, 33)] + [(8, 40), (8, 41)]                                # in the low wall along the drop: to the right pathway, and down to lower courtyard B


def neighbours():
    BESIDE.clear()
    for name, branch in NEAR.items():
        path = [BLD + name + e for e in ('.nbt', '_mechs.json')]
        if not os.path.exists(path[0]):
            away = tempfile.mkdtemp()
            for i, p in enumerate(path):
                path[i] = os.path.join(away, os.path.basename(p))
                with open(path[i], 'wb') as f:
                    f.write(subprocess.run(['git', 'show', f'{branch}:{p}'], capture_output=True, check=True).stdout)
        with open(path[1], encoding='utf-8') as f:
            lo = np.array(json.load(f)['origin_mod_y100'])
        _, P, K, names, _ = check_building.load(path[0])
        for p, k in zip((P + lo).tolist(), K.tolist()):
            BESIDE[tuple(p)] = names[k]
            WHOSE[tuple(p)] = name
    garden.MID, garden.RADIUS = C, 1000                                                  # the garden's helpers work on all of G
    random.seed(17)


# --- the ground ---

def taken(x, z):
    """a column a tower or the hill stands in; the bridges' feet only take their own cells"""
    return any(WHOSE.get((x, y, z)) in ('tower_c', 'tower_d', 'core_road') for y in (F - 3, F - 2, F - 1))


ours = lambda x, z: all(far(x, z, mid) >= r - 1.5 for mid, r in MIDDLE)
lawn = lambda x, z: all(far(x, z, mid) >= r + .5 for mid, r in MIDDLE)


def drum():
    from scipy import ndimage
    worn = ndimage.zoom(np.random.default_rng(5).random((24, 5)), (15, 4), order=3, mode='wrap')     # by angle and height: the sides are uneven, like the hills'
    for x, z in disc(C, R):
        if taken(x, z) or not ours(x, z):
            continue
        a = int(np.degrees(np.arctan2(z + .5 - C[1], x + .5 - C[0])) % 360) * worn.shape[0] // 360
        for y in range(LOW, F):
            worn_by = 0 if y > F - 5 else 2.2 * np.clip(worn[a, y - LOW] * 1.5 - .3, 0, 1) + max(0, 3 - (y - LOW)) * .9
            if far(x, z, C) < R - worn_by:
                G[x, y, z] = COURSING if y == F - 3 and far(x, z, C) > R - 1.5 else SMOOTH


def slivers():
    """thin columns the wearing has left between the hill and Tower D"""
    for p in sorted(p for p, v in G.items() if p not in BESIDE and p[1] < F - 4):
        if sum(add(p, (a, 0, b)) in G for a, b in FLAT) < 2:
            del G[p]


def height(x, table):
    return next(h for x0, h in table if x < x0)


#       up to which x, feet on top: SR2's broken blocks (ruinBlock, ruinBlockPile, labyBlock_Cube02) along the two walls
TOPS = [[(27, 89), (29, 90), (31, 92), (34, 93), (37, 94), (39, 91), (42, 92), (46, 94), (48, 92), (50, 91), (53, 90), (55, 93), (57, 94), (99, 91)],
        [(5, 88), (8, 90), (11, 89), (14, 90), (20, 90), (23, 89), (99, 90)]]
#        x, z, from, to (feet): rows of blocks on the lawn
ROWS = [((46, 49), (28, 29), F, 90), ((50, 52), (28, 29), F, 89), ((58, 61), (28, 30), F, 90), ((62, 65), (28, 29), F, 89), ((66, 69), (26, 28), F, 90),
        ((35, 36), (14, 17), F, 88), ((35, 35), (9, 12), F, 88)]


def walls():
    for (mid, r), tops in zip(MIDDLE, TOPS):
        other = [m for m in MIDDLE if m[0] != mid][0]
        for x, z in ring(mid, r - 1.5, r + .5, 180, 360):
            if (x, F - 1, z) in G and far(x, z, other[0]) >= other[1] - 1.5:
                body([(x, z)], F, height(x, tops), over=False)
    for x, z, y0, y1 in ROWS:
        body([c for c in box2(x, z) if (c[0], F - 1, c[1]) in G], y0, y1, over=False)
    edge = [(x, z) for x, z in ring(C, R - 1.2, R) if (x, F - 1, z) in G and (x, F, z) not in G]
    for x, z in edge:                                                                    # what is left of a low wall along the drop
        a = np.degrees(np.arctan2(z + .5 - C[1], x + .5 - C[0])) % 360
        if int(a / 9) % 5 not in (1, 3):
            body([(x, z)], F, F + 1, over=False)


def pillars():
    """labyrinthPillar02 on its base, one at each side of the way to the middle courtyard"""
    for x, z in ((35, 45), (43, 47)):
        for a, b in box2((-1, 1), (-1, 1)):
            for y in range(F, 97):
                G.pop((x + a, y, z + b), None)
            body([(x + a, z + b)], F, F + 1)
        body(box2((x - 1, x + 1), (z - 1, z + 1)), 93, 94)
        garden.pillar(x, z, F + 1, 92)


# --- the pond, rings and stairs ---

def flat(mid, r0, r1, what):
    """rings let into the ground"""
    for x, z in ring(mid, r0, r1):
        if G.get((x, F - 1, z)) in (SMOOTH, PAVING, COPPER) and (x, F, z) not in G:
            G[x, F - 1, z] = what


ROUND = {(1, -1): 'north', (1, 1): 'east', (-1, 1): 'south', (-1, -1): 'west'}         # LabyrinthRoundCornerBlock: by the two open sides


def pond():
    flat(POND, 5.6, 8.4, PAVING)                                                         # SR2's four arches lie flat round it
    rim = set(ring(POND, 4.6, 5.7))
    body(rim, F, F + 1)
    for x, z in disc(POND, 4.6):
        G[x, F, z] = WATER
    for x, z in rim:                                                                     # its outer corners are round
        open_ = [d for d in FLAT if (x + d[0], F, z + d[1]) not in G]
        if len(open_) == 2 and open_[0][0] * open_[1][0] + open_[0][1] * open_[1][1] == 0:
            G[x, F, z] = f'{L}sky_round_corner[facing={ROUND[open_[0][0] + open_[1][0], open_[0][1] + open_[1][1]]}]'
    x, z = int(POND[0]), int(POND[1])
    del G[x, F, z]
    moon((x, F, z), 'south')
    sky_bridges_70.floor_ring(15, (x, F, z))                                             # labyTrim_ring01_a: the mod's round brass frame, lying
    moon((60, F, 38), 'east')                                                            # labyWater_platformMoon_01 (11), by itself in the east
    for a, b in box2((36, 38), (36, 38)):                                                # laby_grateLava01, moved out of the ring's way
        G[a, F - 1, b] = L + 'sky_copper_grate'
        garden.KEEP.add((a, F, b))
    flat((54.75, 50.4), 6.2, 7.2, COPPER)
    flat((15.8, 24.5), 7.8, 8.8, COPPER)
    flat((37.7, 20.5), 4.2, 5.2, PAVING)


MOON = [(0, 0), (0, 3), (-1, 2), (1, 2)]                                                 # LabyrinthMoonRingBlock.OFFSETS: to the right, up


def moon(at, facing):
    dx, dz = {'north': (-1, 0), 'south': (1, 0), 'east': (0, 1), 'west': (0, -1)}[facing]
    for part, (r, u) in enumerate(MOON):
        p = add(at, (r * dx, u, r * dz))
        assert p not in G, ('the moon ring', p, G.get(p))
        G[p] = f'{L}moon_ring[facing={facing},part={part}]'


angle = lambda x, z, mid: float(np.degrees(np.arctan2(z + .5 - mid[1], x + .5 - mid[0])) % 360)


def half(x, z, top, under=F):
    """one column of a stair, its top at `top` (halves), stone under it"""
    y = int(np.ceil(top)) - 1
    for h in range(under, y):
        G.setdefault((x, h, z), SMOOTH)
    G[x, y, z] = SMOOTH if top == int(top) else SMOOTH + '_slab[type=bottom,waterlogged=false]'
    garden.KEEP.update((x, y + h, z) for h in range(4))


def stairs():
    """labyStairsSpiral_r1_90 (11), one step wider: six half steps and a landing against Tower D's garden"""
    for x, z in ring(STAIRS, 2.2, 7, 130, 250):
        if (x, F - 1, z) in G and (x, F, z) not in BESIDE:
            half(x, z, min(90, F + (1 + int((angle(x, z, STAIRS) - 130) / 13)) / 2))
    for x, z in box2((41, 47), (21, 26)):                                                # the landing reaches the garden's edge
        if angle(x, z, STAIRS) >= 208 and (x, F - 1, z) in G and (x, F, z) not in BESIDE and far(x, z, STAIRS) < 8.5:
            half(x, z, 90)
    for x, z in ring(STAIRS, 2, 9.5, 112, 131):
        garden.KEEP.update((x, y, z) for y in span(F, F + 2))


# --- surfaces and what grows ---

WAYS = [((26, 6), (27, 16)), ((27, 16), (26, 24)), ((9, 41), (20, 37)), ((20, 37), (25, 37)), ((25, 37), (31, 39)), ((31, 39), (36, 39)), ((36, 39), (42, 36)), ((42, 36), (47, 33)), ((47, 33), (56, 36)),
        ((56, 36), (66, 34))]                                                            # decoRuinBlockPath, and from the hill


def grass():
    way = set()
    for (x0, z0), (x1, z1) in WAYS:
        for t in np.linspace(0, 1, 14):
            way |= set(disc((x0 + (x1 - x0) * t + .5, z0 + (z1 - z0) * t + .5), 1.5))
    for x, y, z in [p for p, v in G.items() if v == SMOOTH and p not in BESIDE and add(p, (0, 1, 0)) not in G]:
        edge = any((x + a, y, z + b) not in G for a, b in FLAT)
        if y == F - 1:
            G[x, y, z] = PAVING if (x, z) in way and random.random() < .8 else SMOOTH if edge else MOSS
            if (x, z) in way:
                garden.KEEP.update((x, y + h, z) for h in (1, 2, 3))
    for mid, r, top in (((55.6, 45.6), 4.4, 88), ((39.5, 24.5), 3.2, 88), ((17, 31), 4.6, 88), ((56.1, 30.5), 3.9, 88), ((56.1, 30.5), 2.7, 89), ((56.1, 30.5), 1.7, 90)):
        for x, z in disc(mid, r):                                                        # moundSand02b and areaFieldsHill01: low round mounds
            if G.get((x, top - 2, z)) == MOSS and (x, top - 1, z) not in G and (x, top - 1, z) not in garden.KEEP:
                G[x, top - 2, z] = SMOOTH
                G[x, top - 1, z] = MOSS


#        SR2's tree, foot, how high, how wide its crown: labyTree01 (2), which SR2 has two blocks further west, in the prisma wall, and 01b;
#        then the four small ones of the recording
TREES = [('ball', (54, 88, 30), 15, 12), ('ball', (39, 87, 22), 7, 5), ('ball', (52, 87, 47), 5, 3.4), ('ball', (20, 87, 20), 5, 3.4),
         ('cypress', (24, 87, 41), 6, 2), ('cypress', (52, 87, 44), 6, 2)]
#        where the three prisma walls will stand (PrismaBarrier 7 to 9): from, to, feet, top
PRISMA = [((50.2, 29.1), (46.1, 37.1), 85, 100), ((49.1, 14.2), (40.1, 13.5), 88, 99), ((29.5, 14.4), (20.5, 14.9), 85, 100)]
BUSH = [(10, 34, 87, 3), (51, 42, 87, 3), (58, 41, 87, 3), (41, 25, 88, 3), (17, 40, 87, 3), (26, 40, 87, 3), (33, 42, 87, 2), (20, 17, 87, 2), (22, 18, 87, 2), (49, 42, 87, 2), (59, 40, 87, 2),
        (43, 45, 87, 2), (32, 43, 87, 2), (31, 13, 87, 3), (31, 16, 87, 2), (16, 42, 87, 2), (14, 42, 87, 2), (39, 28, 87, 2), (64, 40, 87, 2), (62, 33, 87, 3)]
ROCKS = [('boulder', 58, 40, 87), ('boulder_group', 31, 42, 87), ('boulder', 21, 10, 87), ('boulder_tall', 19, 8, 87), ('boulder_tall', 38, 24, 87), ('boulder', 21, 16, 87), ('boulder_tall', 59, 31, 87),
         ('boulder_tall', 31, 9, 87), ('boulder', 53, 53, 87), ('boulder', 61, 41, 87), ('boulder_group', 14, 41, 87), ('boulder', 54, 37, 87), ('boulder', 38, 28, 87), ('boulder_group', 29, 15, 87),
         ('boulder_group', 45, 30, 87), ('boulder_group', 51, 31, 87), ('pebbles', 38, 43, 87), ('pebbles', 41, 39, 87), ('pebbles', 33, 38, 87), ('pebbles', 18, 32, 87), ('pebbles', 34, 17, 87),
         ('pebbles', 48, 48, 87), ('pebbles', 13, 40, 87), ('pebbles', 41, 30, 87), ('pebbles', 58, 51, 87), ('pebbles', 29, 41, 87)]
FLOWERS = [(23, 6, 87), (34, 8, 87), (35, 20, 87), (20, 23, 87), (19, 27, 87), (50, 45, 87), (36, 41, 87), (53, 48, 87), (52, 50, 87), (56, 51, 87), (24, 22, 87), (62, 36, 87), (45, 40, 87), (23, 42, 87), (55, 44, 88), (40, 41, 87),
           (47, 38, 87), (32, 20, 87)]
#       x, top, z, length, wide: decoFieldsVines on the middle courtyard's walls
VINES = [(51, 91, 51, 4, 3), (36, 92, 44, 4, 1), (48, 91, 49, 3, 2), (40, 92, 46, 5, 2), (42, 92, 45, 4, 1), (33, 92, 44, 5, 2), (30, 91, 44, 4, 2), (45, 93, 47, 5, 2), (54, 92, 53, 5, 2), (47, 91, 48, 3, 1), (18, 89, 43, 2, 2),
         (28, 89, 44, 2, 2), (56, 93, 55, 5, 2), (10, 89, 43, 2, 2), (60, 89, 31, 2, 2), (48, 89, 30, 2, 2), (38, 90, 44, 3, 1)]


def trees():
    """the mod's own (mod_trees.py), at SR2's places and in SR2's sizes; none grows into a prisma wall's place"""
    keep = set(garden.KEEP)
    for a, b, low, top in PRISMA:
        for t in np.linspace(0, 1, 40):
            x, z = a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t
            keep.update((int(np.floor(x + i)), y, int(np.floor(z + k))) for i in (-.5, 0, .5) for k in (-.5, 0, .5) for y in span(low, top))
    crowns = set()
    for kind, foot, high, wide in TREES:
        t = mod_trees.plant(G, kind, foot, high, wide=wide, keep=keep, trees=crowns, stands=lambda v: v in (MOSS, SMOOTH))
        assert t, ('no place for a tree', kind, foot)
        print(kind, foot, '->', t['foot'], len(t['leaves']), 'leaves')
        log['trees'] += 1


def plants():
    for x, z in ring(POND, 5.7, 8.4):                                                    # round the pond one can walk
        garden.KEEP.add((x, F, z))
    garden.BUSH, garden.POTS, garden.ROCKS = BUSH, [], ROCKS
    trees()
    garden.bushes()
    garden.VINES = VINES
    garden.vines()
    later, garden.tufts = garden.tufts, lambda cells: None                               # the flowers first
    garden.loose()
    garden.tufts = later
    for x, z, y in FLOWERS:
        at = garden.spot(x, z, y, garden.ground, 2)
        if at:
            G[at] = L + 'amber_poppy'
        log['flowers' if at else 'no place for a flower'] += 1
    later([(p, v) for p, v in G.items() if p not in BESIDE])


def lamps():
    """not SR2's: it has none here, and at night the lawn would be dark"""
    for x, z, side in ((32, 43, 'north'), (46, 46, 'north'), (53, 51, 'north'), (12, 43, 'north'), (22, 44, 'north')):
        d = {'north': (0, -1)}[side]
        found = [(abs(a) + abs(b), (x + a, F + 1, z + b)) for a in range(-3, 4) for b in range(-3, 4)
                 if (x + a, F + 1, z + b) not in G and G.get((x + a, F + 1, z + b + 1)) == SMOOTH and (x + a, F, z + b) not in G and G.get((x + a, F, z + b + 1)) == SMOOTH]
        if found:
            south.put(min(found)[1], f'{L}capsule_lamp[facing={side}]')
        log['lamps' if found else 'no wall for a lamp'] += 1


# --- checks, and the list of what is left out ---

PLACES = {"the road's hill": (28, 86, 1), 'the pond': (30, 88, 26), 'the east lawn': (62, 87, 35), "Tower D's west garden": (44, 90, 18), "the garden's stairs": (43, 90, 23)}


def check():
    for p, v in G.items():
        if p in BESIDE:
            assert v == BESIDE[p], ("a neighbour's block was changed", p, v, BESIDE[p])
        elif v == WATER:
            assert all(G.get(add(p, d)) for d in ((1, 0, 0), (-1, 0, 0), (0, 0, 1), (0, 0, -1), (0, -1, 0))), ('water runs out', p)
        elif any(w in v for w in ('tuft', 'pebbles', 'poppy')):
            assert G.get(add(p, (0, -1, 0))), ('stands on nothing', p, v)
    for start in ((40, 87, 40), (28, 86, 1), (44, 90, 18)):
        seen, lost = garden.reach(start, F - 1)
        for what, p in PLACES.items():
            met = any(abs(q[0] - p[0]) < 2 and abs(q[2] - p[2]) < 2 and abs(q[1] - p[1]) <= .6 for q in seen)
            print(start, 'to', what, 'yes' if met else 'NO WAY')
        lost = [q for q in lost if (q[0], int(np.ceil(q[1])) - 1, q[2]) not in BESIDE]
        if lost:
            print('no way back to', start, 'from', len(lost), sorted(lost)[:20])


def write_list(lo, size):
    """lower_courtyard_a_mechs.json: what the game has to put there, and what SR2 has there and we do not"""
    at = lambda *m: {'struct': [m[i] - lo[i] for i in range(3)], 'mod': list(m)}
    wall = lambda node, x, y, z, across: {'kind': 'unstable_wall（不穩定波紋牆）', 'sr2_node': f'Constructs/{node}', **at(*(int(v[0]) for v in (x, y, z))), 'sr2_box_mod': [x, y, z], 'across': across}
    out = {
        'building': 'lower_courtyard_a', 'sr2_cell': 'zoneLabyrinthHub/cellHub_LowerCourtyard_A', 'origin_mod_y100': lo, 'size': size, 'scale': .7,
        'scale_note': '照塔 A 的 70%：1.0 的座標 (x,y,z) 換成 (0.7x, 100+0.7(y-100), 20+0.7(z-20))。',
        'build_note': 'scripts/sr2/lower_courtyard_a_70.py 直接照 SR2 的圓台、花圃、銅環和樓梯的尺寸砌，沒有用體素轉換。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt。',
        'joins': [
            {'to': 'core_road', 'where': '長路南端的山丘頂（腳高 86）往南走上中庭的草地（腳高 87），x 24–31、z 5–6'},
            {'to': 'tower_d', 'where': '中庭的彎樓梯往上到塔 D 西花園（腳高 90），x 43–46、z 21–25'},
            {'to': 'sky_right_pathway', 'where': '草地東邊（腳高 87）往東走上右側通道的橋，x 69–70、z 30–33；(69,87,30..33) 的矮邊留了缺口'},
            {'to': 'sky_lower_courtyard_b', 'where': '草地西邊（腳高 87）往西走下樓梯到下層中庭 B（腳高 84），x 7–8、z 38–41；(8,87,40..41) 的矮邊留了缺口'},
            {'to': '中庭 cellHub_MidCourtyard（還沒有人蓋）', 'where': '南邊兩道圓牆的後面留空。SR2 從中庭往下到這裡靠一座彎樓梯，在 x 18.5–24.6、z 36.7–46，屬於中庭那一棟'},
        ],
        'mechs': [wall('PrismaBarrier (9)', [20.4, 29.5], [85.4, 100], [14.4, 14.9], 'x'), wall('PrismaBarrier (8)', [40.1, 49.1], [88.9, 98.9], [13.5, 14.2], 'x'),
                  wall('PrismaBarrier (7)', [46.1, 50.2], [85.4, 100], [29.1, 37.1], 'z')],
        'mechs_note': '三道波紋牆只記位置，沒有放。(8) 站在塔 D 的西花園裡。放的時候要留一條不用消融器也走得回來的路：長路 → 草地 → 彎樓梯 → 塔 D 西花園 → 下層橋。',
        'not_built': {
            '穩定力場生成點': [{'sr2': n, 'mod': m} for n, m in (('StabilizingFieldSpawner', [49.3, 92, 21.8]), ('StabilizingFieldSpawner (1)', [24.5, 89.4, 34.4]), ('StabilizingFieldSpawner (2)', [57.5, 89.2, 40]),
                                                            ('StabilizingFieldSpawner (3)', [22.8, 89, 8]))],
            '箱子': [{'sr2': 'nodeCrate (24)', 'mod': [29.9, 87, 7.5]}, {'sr2': 'nodeCrate (25)', 'mod': [36.6, 89, -.9]}],
            '雞窩': [[58, 91.5, 47], [18.8, 95, 20.8], [28.2, 87, 41], [51.5, 89.8, 27]], '胡蘿蔔田': 14, '果樹': 5,
            '史萊姆生成點': 'nodeSlimeTrigger，草地上約 20 個',
            '石頭斜坡 ruinStairsRockRub01 (13)': '在 SR2 通往塔 D 的花園。我們的塔 D 在那裡是矮牆（腳高 94），所以不做，改由彎樓梯上去',
        },
        'decor': {'月環': 'labyrinth_moon_ring ×2（水池中間、東邊草地）', '金環': 'labyrinth_brass_ring_d15，平放在水池外圈', '膠囊燈': '5 盞，SR2 這裡沒有燈，是我們為了晚上看得到加的', '圓石柱': 'labyrinth_pillar_ringed ×2，南邊矮牆的缺口兩旁'},
    }
    with open(OUT.replace('.nbt', '_mechs.json'), 'w', encoding='utf-8', newline='') as f:
        f.write((json.dumps(out, ensure_ascii=False, indent=1) + '\n').replace('\n', '\r\n'))


def build():
    neighbours()
    drum()
    G.update(BESIDE)
    slivers()
    pond()
    walls()
    pillars()
    stairs()
    grass()
    plants()
    lamps()
    for x, z in GAP:                                                                     # last, so that nothing else changes its place
        del G[x, F, z]
    check()
    empty(list(BESIDE))


def main():
    opt = dict(a[2:].split('=', 1) for a in sys.argv[1:] if '=' in a)
    build()
    lo, hi = np.array(list(G)).min(0), np.array(list(G)).max(0)
    out = opt.get('out', OUT)
    sr2_building.write_structure(np.zeros(hi - lo + 1, np.int64), out, extra={tuple(int(p[i] - lo[i]) for i in range(3)): v for p, v in G.items()})
    if 'out' not in opt:
        write_list(lo.tolist(), (hi - lo + 1).tolist())
    print('origin', lo.tolist(), 'size', (hi - lo + 1).tolist(), len(G), 'blocks', dict(log))


if __name__ == '__main__':
    main()
