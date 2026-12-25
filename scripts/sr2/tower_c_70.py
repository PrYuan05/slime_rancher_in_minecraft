"""Tower C at 70%, from sr2_building.py's raw shell to sr2_bld/tower_c.nbt, the way tower_a_70.py does Tower A.

The raw shell (build_opts in tower_c_mechs.json) has no planters, rocks or round pillars, and its copper is only where SR2's
thin trim happened to fall. All of that is laid here with its own blocks, at the places of SR2's own meshes at 70%:

  1 stone     copper back to stone, no lone blocks, then the arched wall drawn again
  2 rounds    the pillar the stairs wind round, two pillar stumps, the floors under the collector and the statue
  3 bands     SR2's copper trims, one block high and all the way round
  4 planters  the five troughs in the garden, on their copper feet
  5 tree      the blue tree's trunk
  6 fittings  lamps, copper pendants, clay pots, rocks, tufts

The collector, the statue and the stabilizing gates are not in the file: tower_c_mechs.json lists them, like every building's.

--with-mechs=<file.nbt> also writes a copy that has the collector and the statue, for photos.

Run from the root of the repo: python -I scripts/sr2/tower_c_70.py <raw .nbt> [--out=<.nbt>] [--with-mechs=<.nbt>]
"""
import sys, os, random, collections
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import sr2_building, check_building
import tower_a_70 as kit
from tower_a_70 import G, log, add, L, FLAT, SIDE
from tower_b_70 import runs
import mod_trees

ORIGIN, SIZE = (-51, 59, -16), (74, 95, 58)
OUT = 'src/main/resources/data/mcslime/structure/sr2_bld/tower_c.nbt'
COPPER = L + 'sky_copper_band'
MECHS = {(-4, 119, 16): 'mcslime:shadow_plort_collector[claimed=false,facing=south,fill=0,small=true]',        # as tower_c_mechs.json
         (-3, 129, 16): 'mcslime:plort_statue[activated=false,facing=west]{id:mcslime:plort_statue,RequiredSpecies:shadow,Scale:2.1}'}
OPEN = ('vine', 'leaves', 'grass', 'tuft', 'chain', 'lantern', 'pot', 'cornflower', 'log')      # what a wall shows behind

DRUM, TOWER = (-5.8, 14.2), (-4.1, 16.1)
#        y, middle, reach from the middle, side of the wall
BANDS = [(99, DRUM, (22, 27), 'out'), (101, TOWER, (7.5, 11), 'out'), (107, TOWER, (7.5, 11.5), 'out'), (109, TOWER, (7.5, 11.5), 'out'),
         (126, (-3.2, 16.1), (8, 12), 'out'), (128, (-3.8, 16.6), (5, 9), 'in')]


def far(p, middle):
    return np.hypot(p[0] + .5 - middle[0], p[2] + .5 - middle[1])


def clear(p):
    return G.get(p) is None or any(w in G[p] for w in OPEN)


# --- 1 stone ---

def arched_wall():
    """The wall from the tower to the rim (x 5..18, z 15..16): its outer corner is a quarter round, edged with copper, and two
    copper quarter rounds are drawn on both its faces. SR2: labyTrim_box02_b, arch02_b, arch01_b under Main Nav/Wall."""
    top = {x: 109 if x < 13 else int(np.floor(104.5 + np.sqrt(max(0, 5.8 ** 2 - (x + .5 - 12.9) ** 2)) - .5)) for x in range(6, 19)}
    for x in range(6, 19):
        for z in (14, 15, 16, 17):
            for y in range(101, 113):
                p = (x, y, z)
                if z in (15, 16) and y <= top[x]:
                    edge = y == top[x] or y > top.get(x + 1, 100)
                    d = np.hypot(x + .5 - 4.5, y + .5 - 101.2)
                    G[p] = COPPER if edge or abs(d - 6.6) < .7 or abs(d - 4.1) < .7 else L + 'sky_smooth'
                elif (z in (15, 16) or 'copper' in G.get(p, '') or x < 17) and p in G and x > 6:
                    del G[p]
    for p in [p for p, v in G.items() if ':vine' in v and 6 <= p[0] <= 17 and p[2] in (14, 17) and p[1] > 104]:
        del G[p]


def edges():
    """The light worn edges are drawn as whole lines only: a short piece of one is a patch."""
    light = {p for p, v in G.items() if v == L + 'cream_brick'}
    for run in runs(light):
        if len(run) < 10:
            for p in run:
                G[p] = L + 'sky_smooth'
                log['odd edges'] += 1


# --- 2 rounds ---

def disc(x, y, z, corners, middle):
    """a round of 3 x 3 cells: its corners are quarter rounds. LabyrinthRoundCornerBlock: the round lies between facing and the next side clockwise"""
    for a in (-1, 0, 1):
        for b in (-1, 0, 1):
            p = (x + a, y, z + b)
            if a and b:
                if not kit.full(p):
                    G[p] = f"{L}{corners}[facing={ {(1, -1): 'north', (1, 1): 'east', (-1, 1): 'south', (-1, -1): 'west'}[a, b]}]"
            else:
                G[p] = L + middle


def round_floor(y, middle, reach, height):
    """one level floor, and the air over it free of the raw shell's odd cells"""
    for x in range(int(middle[0]) - 10, int(middle[0]) + 11):
        for z in range(int(middle[1]) - 10, int(middle[1]) + 11):
            if far((x, 0, z), middle) < reach:
                yield x, y, z
                for h in range(1, height):
                    p = (x, y + h, z)
                    if p in G and 'vine' not in G[p] and not (y == 116 and x <= -6 and z in (15, 16)):     # SR2's arm from the wall
                        del G[p]
                        log['room cleared'] += 1


def rounds():
    disc(-4, 117, 16, 'sky_round_corner', 'sky_smooth')                                     # the collector's step
    disc(-3, 128, 16, 'sky_copper_band_round_corner', 'sky_copper_band')                    # the statue's
    G[-3, 128, 16] = L + 'sky_smooth'
    # the pillar the stairs wind round: a foot, an open middle for the stabilizing field, and the hanging part
    for y in range(101, 113):
        for a in (-1, 0, 1):
            for b in (-1, 0, 1):
                if y < 105:
                    G.pop((-5 + a, y, 16 + b), None)
    disc(-5, 101, 16, 'sky_copper_band_round_corner', 'sky_copper_band')
    G[-5, 101, 16] = L + 'sky_smooth'
    for y in range(105, 113):
        ring = y in (106, 112)
        disc(-5, y, 16, 'sky_copper_band_round_corner' if ring else 'sky_round_corner', 'sky_copper_band' if ring else 'sky_smooth')
    for x, z in ((12, 2), (5, 13)):                 # SR2's labyrinthPillar01: two broken round pillars
        for y in (101, 102):
            disc(x, y, z, 'sky_round_corner', 'sky_smooth')


def stone_door():
    """SR2's labyDoorSolid_stone on the south side of the drum: a shut stone door in its frame, one block deep. Nothing opens it."""
    for x in range(-2, 4):
        for y in range(84, 90):
            for z in (37, 38, 39):
                G.pop((x, y, z), None)
            frame = x in (-2, 3) or y == 89
            G[x, y, 36] = L + ('sky_smooth' if frame else 'sky_ashlar')
            for z in (37, 38) if frame else ():
                G[x, y, z] = L + 'sky_smooth'
        G[x, 83, 37] = G[x, 83, 38] = L + 'sky_smooth'
    for x, turn in ((-1, 0), (2, 4)):
        G[x, 88, 37] = f'{L}sky_arch_corner[turn={turn}]'


# --- 3 bands ---

def bands():
    for y, middle, (near, off), side in BANDS:
        sign = 1 if side == 'out' else -1
        for p in [p for p in G if p[1] == y and kit.stone(p) and near <= far(p, middle) <= off]:
            if any(clear(q) and sign * (far(q, middle) - far(p, middle)) > .3 for q in ((p[0] + a, y, p[2] + b) for a, b in FLAT)):
                G[p] = COPPER
                log[f'band y {y}'] += 1
    for p in [p for p in G if -50 <= p[0] <= -15 and p[2] > 5 and p[1] == (133 if p[0] < -33 else 134) and kit.stone(p)]:
        if any(clear((p[0] + a, p[1], p[2] + b)) for a, b in FLAT) and p[2] < 34:
            G[p] = COPPER                           # both sides of the bridge
            log['band of the bridge'] += 1
    for run in list(runs({p for p, v in G.items() if v == COPPER and p[1] in (99, 101, 107, 109, 126, 128) and not (6 <= p[0] <= 18 and 15 <= p[2] <= 16)})):
        if len(run) < 5:                            # a stretch SR2 hides behind a planter or a doorway
            for p in run:
                G[p] = L + 'sky_smooth'


# --- 4 planters ---

def troughs():
    cells = {(x, z) for x in range(8, 16) for z in (17, 18)} | {(x, z) for x in (0, 1, 2) for z in (34, 35, 36)} - {(0, 34), (2, 36)}
    for lo, hi in ((-14, 21), (33, 62), (76, 112)):  # the three round the tower, in degrees from east to south
        for x in range(-14, 9):
            for z in range(12, 30):
                if 9.6 <= far((x, 0, z), TOWER) < 11.9 and lo + 14 <= np.degrees(np.arctan2(z + .5 - TOWER[1], x + .5 - TOWER[0])) <= hi + 14:
                    cells.add((x, z))
    return {(x, z) for x, z in cells if all(clear((x, y, z)) for y in (101, 102)) or not kit.full((x, 103, z))}


def planters():
    cells = troughs()
    for x, z in cells:
        for y in (102, 103, 104):
            if clear((x, y, z)):
                G.pop((x, y, z), None)
        G[x, 101, z] = COPPER
    way = ((0, -1), (1, 0), (0, 1), (-1, 0))        # LabyrinthPlanterBlock.SIDE and CORNER
    for i, (x, z) in enumerate(sorted(cells)):
        on = [(x + a, z + b) in cells for a, b in way]
        across = [on[k] and on[(k + 1) % 4] and (x + way[k][0] + way[(k + 1) % 4][0], z + way[k][1] + way[(k + 1) % 4][1]) in cells for k in range(4)]
        plant = random.choices(('blue', 'dream', 'pink', 'none'), (5, 2, 1, 2))[0]
        state = dict(zip(('north', 'east', 'south', 'west', 'north_east', 'south_east', 'south_west', 'north_west'), on + across), plant=plant)
        G[x, 102, z] = f'{L}planter[' + ','.join(f'{k}={str(v).lower()}' for k, v in sorted(state.items())) + ']'
        log['planters'] += 1
    return cells


# --- 5 tree ---

# SR2's labyTree01 and FieldsTree01: the old crown's cells (from, to), kind, foot, height, width, which way (the ball leans to the wall as SR2's does)
TREES = (((-23, 105, 9), (-13, 114, 22), 'ball', (-17, 101, 15), 14, 11, 'north'), ((7, 101, 28), (10, 108, 31), 'cypress', (9, 101, 30), 8, 2.4, None))


def trees():
    """the mod's own trees (mod_trees.py) for the crowns the converter left"""
    crowns = set()
    for lo, hi, kind, foot, high, wide, way in TREES:
        for p in [p for p, v in G.items() if 'leaves' in v and all(a <= b <= c for a, b, c in zip(lo, p, hi))]:
            del G[p]
        shape = 'ss_umbrella_tree/umbrella_1' if kind == 'ball' else None                       # a stout trunk, bare for six blocks as SR2's labyTree01a
        stood = mod_trees.plant(G, kind, foot, high, way, wide, shape=shape, keep=MECHS, least=.5, trees=crowns, free=lambda v: any(w in v for w in ('leaves', 'vine', 'grass', 'tuft')))
        assert stood, (kind, foot)
        print(kind, foot, 'stands at', stood['foot'], len(stood['leaves']), 'leaves')
        log[f'{kind} trees'] += 1


# --- 6 fittings ---

def ceiling(x, y, z):
    return next((h for h in range(y, y + 16) if kit.full((x, h, z))), None)


def strand(x, y, z, chain, ends):
    """a chain from the ceiling over (x, z) down to y, then the states of `ends` from the top down. chain: the block and its three pieces"""
    top = ceiling(x, y, z)
    if top is None or any(not clear((x, h, z)) for h in range(y - len(ends), top)):
        return False
    for i, h in enumerate(range(top - 1, y - 1, -1)):
        G[x, h, z] = f"{L}{chain}[piece={'cap' if i == 0 else 'rod' if i % 2 else 'joint'}]"
    for i, v in enumerate(ends):
        G[x, y - 1 - i, z] = v
    return True


HANGING = [(-10.4, 103.1, 16.0), (-8.7, 108.8, 20.5), (-7.6, 105.7, 21.4), (-3.1, 110.8, 22.3)]
STAFFS = [(1.5, 13.0, 8, False), (-4.4, 22.1, 15, True), (-10.7, 12.3, 8, True), (-17.3, 9.95, 8, False), (-32.9, 18.9, 8, True), (-48, 32.2, 8, True)]
#            x, z, lowest end (all at 1.0), pendant, rotation: SR2's labyHanging01..06 in the statue's room
STRANDS = [(-12.1, 22.6, 143.7, 'plate', 2), (4.0, 14.9, 143.7, 'plate', 3), (2.0, 22.2, 144.7, None, 0), (-2.0, 24.3, 143.4, None, 0), (-12.3, 21.8, 143.2, 'flower', 3),
           (3.8, 15.6, 143.2, 'flower', 5), (-11.3, 22.9, 145.0, 'ring', 7), (3.5, 14.2, 145.0, 'ring', 1), (0.2, 9.6, 145.0, 'ring', 3), (-0.8, 24.1, 145.3, 'loop', 6),
           (0.6, 22.1, 144.7, 'loop', 7), (0.4, 23.8, 142.0, 'loop', 7), (-10.9, 12.2, 142.7, 'loop', 0), (-14.3, 15.0, 144.3, 'plate', 5)]
POTS = [('tall', 'pink', p) for p in ((-47.8, 133.9, 31.7), (-13.5, 135.5, 16.6), (-18.3, 135.3, 15.3), (-5.6, 127.5, 23.1), (3.7, 127.1, 9.8), (-6.3, 135.7, 10.5), (-1.3, 117, 10.6))] \
    + [('round', 'blue', p) for p in ((7.2, 100.6, 19.5), (-7.2, 135.5, 10.9), (-25, 134.8, 16), (-1.5, 135.6, 23.7), (3.2, 127.4, 16), (-15.1, 135.3, 9.8))] \
    + [('round', 'dream', p) for p in ((3.5, 135.7, 15.8), (1.8, 127.6, 21.2), (-40.3, 134.4, 26.9), (6.1, 127, 9.5))] \
    + [('low', 'blue', p) for p in ((-10.9, 127.4, 17.4), (-2.1, 116.8, 10.2), (3, 135.6, 14.9), (-37.6, 134.2, 16.4), (5.2, 126.8, 9.7))]
KINDS = {'boulder': (2, 2, 2), 'boulder_tall': (2, 2, 3), 'boulder_group': (2, 2, 1), 'pebbles': (1, 1, 1)}
#             lowest middle point at 1.0, by SR2's rock meshes
ROCKS = [('boulder_tall', p) for p in ((21.4, 100, -2.1), (-19.8, 100, 18.2))] \
    + [('boulder', p) for p in ((-16.2, 149.4, 16.9), (12.6, 100.6, 36.9), (-3.9, 149.5, 25.3), (-1.5, 100, 43.5), (10.8, 100.2, 35), (-5.8, 101.4, 1.4), (17.2, 100, -8.2),
                                (-7.3, 100, -18.1), (4.2, 149.3, 10.6), (-11.7, 149.4, 7.8))] \
    + [('boulder_group', p) for p in ((-12.7, 100.2, 28.2), (-0.4, 138.9, 12.4), (-3.1, 139.1, 18.4), (18.3, 100.2, -2.5), (10.1, 100.3, 8.2), (-24.7, 150, 13.6), (-31.6, 100.5, 11.4),
                                      (-56.8, 148.6, 29.3), (-37, 149.4, 14.5), (21.6, 100.5, 20.4), (-4.6, 100.3, -18.9), (-27.2, 100.2, 14.6), (-50.4, 148.9, 22.3), (5.3, 100.7, 9),
                                      (3.9, 100.6, 40.1), (11.6, 100.1, 9.7))] \
    + [('pebbles', p) for p in ((1, 100.7, -15), (4.8, 100.6, -.8), (-41.2, 100.7, 12.6), (-10.4, 100.6, -4.5), (2.5, 100.9, 39.9), (16.4, 100.7, 6.6), (-60.5, 148.8, 24), (-33, 100.7, 18.2),
                                (6.7, 100.7, 1.6), (10.8, 100.7, 24.1), (-6.7, 100.9, 39.8), (8.6, 100.7, -5.2), (-21.6, 100.7, 24.9), (-8.1, 139.2, 20.2), (-8.2, 100.7, 23), (3, 139.2, 15.8),
                                (-61.7, 148.8, 30.8), (-52.3, 149.2, 15.8), (-39, 101.4, 28.4), (-35.9, 149.8, 8.3), (-28.4, 150.3, 11.9), (-8.5, 100.7, -12), (8.8, 101, 35.2), (-24.5, 150.2, 6.4),
                                (-66.4, 148.5, 38.3), (-39.3, 101.6, 20.4))]


def at70(x, y, z):
    return x * .7, 100 + (y - 100) * .7, 20 + (z - 20) * .7


def kept():
    """cells no rock or pot may stand on: the collector, the statue, the stabilizing fields, the stairs, and the ways in"""
    out = {(x, z, 118) for x in range(-7, 0) for z in range(13, 21)} | {(x, z, 128) for x in range(-6, 1) for z in range(14, 20)}
    out |= {(x, z, 101) for x in range(-12, 4) for z in range(8, 24)}                          # inside the tower's foot
    out |= {(x, z, 101) for x in range(-14, -7) for z in range(-2, 7)} | {(x, z, 101) for x in range(4, 9) for z in range(24, 29)}
    return out


def rocks(taken):
    keep = kept()
    for kind, at in ROCKS:
        w, d, h = KINDS[kind]
        x0, y0, z0 = at70(*at)
        spots = []
        for a in range(-3, 4):
            for b in range(-3, 4):
                for y in range(int(y0) - 1, int(y0) + 3):
                    x, z = int(np.floor(x0 - w / 2 + .5)) + a, int(np.floor(z0 - d / 2 + .5)) + b
                    foot = [(x + i, y, z + j) for i in range(w) for j in range(d)]
                    if all(kit.full((i, y - 1, j)) and 'planter' not in G[i, y - 1, j] and (i, j, y) not in keep for i, _, j in foot) \
                            and all(clear((i, y + k, j)) and (i, y + k, j) not in taken for i, _, j in foot for k in range(h)):
                        spots.append((abs(a) + abs(b) + abs(y - y0) / 2, x, y, z))
        if not spots:
            log[f'no place for a {kind}'] += 1
            continue
        _, x, y, z = min(spots)
        for k in range(h):
            for j in range(d):
                for i in range(w):
                    part = k * w * d + j * w + i
                    G[x + i, y + k, z + j] = f'{L}violet_{kind}' + (f'[facing=north,part={part}]' if kind != 'pebbles' else '')
                    taken.add((x + i, y + k, z + j))
        log[kind] += 1


def fittings():
    taken = set()
    for x, y, z in HANGING:
        x, z, y = int(np.floor(x)), int(np.floor(z)), int(round(y))
        lamp = [f'{L}hanging_lamp[part={p},rotation=8]' for p in (1, 0)]
        ok = next(((a, b, h) for h in (0, 1, 2, 3) for a, b in ((0, 0), (1, 0), (0, -1), (0, 1), (-1, 0), (1, -1), (1, 1)) if strand(x + a, y + 2 + h, z + b, 'lamp_chain', lamp)), None)
        log['hanging lamps' if ok else 'no place for a lamp'] += 1
    for x, y, z, r in ((-5, 104, 16, 7), (-5, 122, 15, 8)):
        assert kit.full((x, y + 1, z)) and clear((x, y, z)), ('ceiling lamp', x, y, z, G.get((x, y, z)))
        G[x, y, z] = f'{L}ceiling_lamp[rotation={r}]'
    for q, r, back in (((-28.5, 101, 19.3), 12, (-1, 0)), ((-16.7, 101, 34), 8, (0, 1))):
        c = kit.nearest(q, lambda c: all(clear((c[0], c[1] + h, c[2])) for h in range(3)) and kit.full((c[0], c[1] - 1, c[2])) and c[1] == 101
                        and kit.full((c[0] + back[0], c[1], c[2] + back[1])), 5)
        assert c, ('niche lamp', q)
        for h in range(3):
            G[c[0], c[1] + h, c[2]] = f'{L}niche_lamp[part={h},rotation={r}]'
            taken.add((c[0], c[1] + h, c[2]))
        log['niche lamps'] += 1
    for x, z, r, pair in STAFFS:
        ok = lambda c: clear(c) and clear(add(c, (0, 1, 0))) and kit.full(add(c, (0, -1, 0))) and c not in taken
        c = kit.nearest((x, 135.6, z), ok)
        assert c, ('staff lamp', x, z)
        for h in (0, 1):
            G[c[0], c[1] + h, c[2]] = f"{L}{'staff_lamp' if pair else 'staff_lamp_single'}[part={h},rotation={r}]"
            taken.add((c[0], c[1] + h, c[2]))
        log['staff lamps'] += 1
    for x, z, low, pendant, turn in STRANDS:
        x, y, z = at70(x, low, z)
        x, z, y = int(np.floor(x)), int(np.floor(z)), max(130, int(round(y)))
        ends = [f'{L}copper_pendant_{pendant}[rotation={turn}]'] if pendant else []
        ok = next((c for r in range(4) for a in range(-r, r + 1) for b in range(-r, r + 1) if max(abs(a), abs(b)) == r for c in [(x + a, z + b)]
                   if G.get((*c[:1], y, c[1])) is None and far((c[0], 0, c[1]), (-3.8, 17.4)) < 7 and strand(c[0], y + len(ends), c[1], 'copper_chain', ends)), None)
        log['pendants' if ok else 'no place for a pendant'] += 1
    for shape, plant, q in POTS:
        c = kit.nearest((q[0], q[1] + .4, q[2]), lambda c: kit.free(c) and c not in taken and 'planter' not in G[add(c, (0, -1, 0))] and (c[0], c[2], c[1]) not in kept())
        if c:
            G[c] = f'{L}pot_{shape}[plant={plant}]'
            taken.add(c)
        log['pots' if c else 'no place for a pot'] += 1
    rocks(taken)
    for p, v in list(G.items()):                    # tufts on the open moss, as on Tower A
        q = add(p, (0, 1, 0))
        if 'moss' in v and q not in G and add(p, (0, 2, 0)) not in G and random.random() < .12:
            G[q] = 'mcslime:ember_teal_tuft' if random.random() < .8 else 'mcslime:ev_amber_tuft'
            log['tufts'] += 1


def check():
    outside = [p for p in G if any(not 0 <= p[i] - ORIGIN[i] < SIZE[i] for i in range(3))]
    assert not outside, ('outside the box', outside[:5])
    for x in range(-5, -2):                         # the collector (SR2's box, 2.1 wide) and the statue stand free
        for z in range(15, 18):
            for y in (118, 119, 120):
                assert clear((x, y, z)), ('in the collector', x, y, z, G.get((x, y, z)))
    for p, v in G.items():                          # nothing hangs or stands on air
        if any(w in v for w in ('chain', 'hanging_lamp', 'pendant')):
            assert G.get(add(p, (0, 1, 0))) is not None, ('hangs on nothing', p, v)
        if any(w in v for w in ('pot_', 'tuft', 'pebbles', 'staff_lamp', 'niche_lamp', 'planter')):
            assert G.get(add(p, (0, -1, 0))) is not None, ('stands on nothing', p, v)


def main():
    args = [a for a in sys.argv[1:] if not a.startswith('--')]
    opt = dict(a[2:].split('=', 1) for a in sys.argv[1:] if a.startswith('--'))
    if len(args) != 1:
        sys.exit(__doc__)
    random.seed(7)
    _, P, k, pal, _ = check_building.load(args[0])
    G.update({tuple(p): pal[i] for p, i in zip((P + np.array(ORIGIN)).tolist(), k.tolist())})
    for p, v in list(G.items()):                    # the converter's stand-ins, laid again below; its copper is stone until 3
        if any(w in v for w in ('iron_chain', ':lantern', 'decorated_pot', 'short_grass', 'cornflower')):
            del G[p]
        elif v == COPPER:
            G[p] = L + 'sky_smooth'
    kit.clean_shell()
    edges()
    arched_wall()
    for p in round_floor(116, TOWER, 6.5, 6):       # the collector's floor and its round step
        if kit.full(p):
            G[p] = L + 'sky_paving'
    for p in [p for p in G if p[1] > 116 and p[1] < 123 and -13 < p[0] < -5 and p[2] in (15, 16) and kit.stone(p)]:
        G[p] = L + 'sky_smooth'                     # SR2's arm from the wall down to the collector
    for p in round_floor(127, (-3.8, 16.6), 6.4, 5):
        if kit.full(p) and 'moss' not in G[p]:
            G[p] = L + 'sky_paving'
    for p in [p for p in G if ':vine' in G[p] and 129 < p[1] < 136 and far(p, (-3.8, 17.4)) < 4.5]:
        del G[p]                                    # ivy round the edge of the hole in the ceiling hid it
    bands()
    rounds()
    stone_door()
    planters()
    trees()
    fittings()
    for p in ((10, 101, -1), (10, 102, -1), (10, 101, 0), (16, 101, 17), (16, 102, 17)):   # holes one could fall into and not leave
        assert clear(p), p                          # a tuft may have found its way there
        G[p] = L + 'sky_smooth'
    kit.held_vines()
    check()
    print(dict(log))
    cells = {tuple(p[i] - ORIGIN[i] for i in range(3)): v for p, v in G.items()}
    sr2_building.write_structure(np.zeros(SIZE, np.int8), opt.get('out', OUT), cells, True)
    if 'with-mechs' in opt:
        for p, v in MECHS.items():
            cells[tuple(p[i] - ORIGIN[i] for i in range(3))] = v
        sr2_building.write_structure(np.zeros(SIZE, np.int8), opt['with-mechs'], cells, True)
    print(len(cells), 'blocks')


if __name__ == '__main__':
    main()
