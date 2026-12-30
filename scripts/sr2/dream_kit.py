"""What the 70% Dreamland buildings (dream_*_70.py) have in common: the blocks, round shapes, rock out of SR2's hills, the plants, the
walk check and the files. A building lays its cells into G, {(x, y, z): block state} in the 70% mod frame, and calls write().

What SR2 has where comes from dream_measure.py (<name>_parts.json, <name>_rocks.npz), so a building is made without SR2's files.
"""
import collections
import json
import os
import random
import re

import numpy as np
from scipy import ndimage

import check_building
import check_pits
import mod_trees
import sr2_building

HERE = os.path.dirname(os.path.abspath(__file__))
BLD = 'src/main/resources/data/mcslime/structure/sr2_bld'
TREES = 'src/main/java/com/pryuan/mcslime/world/terrain/TreeShapesData.java'
L = 'mcslime:labyrinth_'
SMOOTH, COURSING, PAVING, COPPER, STEEL = (L + n for n in ('sky_smooth', 'sky_coursing', 'sky_paving', 'sky_copper_band', 'steel'))
ROCK, MOSS, LILAC = 'mcslime:ss_ruin_stone_pale', L + 'teal_moss', L + 'lilac_moss'
TEAL, BLUE = 'mcslime:rf_cypress_leaves', 'mcslime:starlight_blue_leaves'
PURPLE, VIOLET, COBALT = 'mcslime:dream_canopy', 'mcslime:starlight_violet_leaves', L + 'cobalt_leaves'
GLASS, WISTERIA = L + 'dome_glass', 'mcslime:dream_wisteria[top=%s]'
LOG = 'mcslime:rf_cypress_log[axis=%s]'
MASONRY = (SMOOTH, COURSING, PAVING, COPPER, STEEL)
FULL = {*MASONRY, ROCK, MOSS, LILAC}
FLAT = ((1, 0), (-1, 0), (0, 1), (0, -1))
SIDE = {(1, 0): 'east', (-1, 0): 'west', (0, 1): 'south', (0, -1): 'north'}
WAY = {v: k for k, v in SIDE.items()}
SIX = ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))
THROUGH = ('tuft', 'ivy', 'capsule_lamp', 'pebbles', 'wisteria', 'brass_ring', 'beam_door', 'chain', 'pendant')    # one walks through these (or over them)

G, LOG_, KEEP = {}, collections.Counter(), set()                    # KEEP: cells that stay free of plants and stones
CROWNED = set()                                                     # the leaves of the trees that stand: the next one's keep off them, and write() gives them their blades
PARTS = []
NEAR = {}                                                           # what the buildings beside this one have here: to stand on, not to write


def add(p, d):
    return p[0] + d[0], p[1] + d[1], p[2] + d[2]


def span(a, b):
    return range(a, b + 1)


def box(x, y, z):
    return [(a, b, c) for a in span(*x) for b in span(*y) for c in span(*z)]


def far(x, z, mid):
    return float(np.hypot(x + .5 - mid[0], z + .5 - mid[1]))


def disc(mid, r):
    n = int(r) + 2
    return [(x, z) for x in range(int(mid[0]) - n, int(mid[0]) + n) for z in range(int(mid[1]) - n, int(mid[1]) + n) if far(x, z, mid) <= r]


def bearing(x, z, mid):
    """degrees round `mid`: 0 east, 90 south"""
    return float(np.degrees(np.arctan2(z + .5 - mid[1], x + .5 - mid[0]))) % 360


def lay(cells, ys, state):
    for y in ys:
        for x, z in cells:
            G[x, y, z] = state


def rounded(cells, y, state, corner):
    """a level of `cells` with its outer corners truly round: `corner` is the block's round-corner twin"""
    cells = set(cells)
    for x, z in cells:
        out = [(a, b) for a in (1, -1) for b in (1, -1) if (x + a, z) not in cells and (x, z + b) not in cells]
        G[x, y, z] = state if len(out) != 1 else f"{corner}[facing={ {(1, -1): 'north', (1, 1): 'east', (-1, 1): 'south', (-1, -1): 'west'}[out[0]]}]"


EVERY = [False]                                                  # True: parts() also gives objects that have the same name in different places (buildings 5 on)


def parts(mesh, where=lambda p: True):
    """SR2's objects of that mesh (a regular expression), each once, with middle and size"""
    out, seen = [], set()
    for p in PARTS:
        key = p['path'].rsplit('/', 1)[0] if '/' in p['path'] else p['path']
        if EVERY[0]:
            mid = [(a + b) / 2 for a, b in zip(p['lo'], p['hi'])]
            key = next((k for k, m in seen if m == p['mesh'] and k[0] == key and max(abs(a - b) for a, b in zip(k[1], mid)) < .8), (key, tuple(mid)))
        if re.fullmatch(mesh + r'(_LOD0+)?( ?\(\d+\))?(_LOD0+)?', p['mesh']) and (key, p['mesh']) not in seen:
            q = dict(p, mid=[(a + b) / 2 for a, b in zip(p['lo'], p['hi'])], size=[b - a for a, b in zip(p['lo'], p['hi'])])
            turn = abs(p['look'][0]) + abs(p['look'][2])
            q['wide'] = max(q['size'][0], q['size'][2]) / max(1, turn)                  # of a square thing that stands slanted
            q['feet'] = int(np.ceil(p['lo'][1] - .05))
            if where(q):
                seen.add((key, p['mesh']))
                out.append(q)
    return out


def measured(name):
    PARTS[:] = json.load(open(f'{HERE}/{name}_parts.json', encoding='utf-8'))
    return PARTS


def beside(name, room):
    """the cells of a building that is finished, where `room(x, y, z)` wants them: they are in G while this one is built, and out() takes them out again"""
    size, P, kind, palette, _ = check_building.load(f'{BLD}/{name}.nbt')
    P = P + json.load(open(f'{BLD}/{name}_mechs.json', encoding='utf-8'))['origin_mod_y100']
    NEAR.update({(x, y, z): palette[k] for (x, y, z), k in zip(P.tolist(), kind.tolist()) if room(x, y, z)})
    G.update(NEAR)


def out():
    gone = [p for p in NEAR if p not in G]
    assert not gone, ('a building beside this one has lost cells', len(gone), gone[:5])
    for p, v in NEAR.items():
        if G[p] == v:
            del G[p]


def cell(p):
    return int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2]))


# --- rock ---

def rocks(name, leave=()):
    """the hills and cliffs as whole cells, without single ones that stick out, grass on what lies flat enough"""
    spans = np.load(f'{HERE}/{name}_rocks.npz')['spans'].astype(int)
    spans = spans[~np.isin(spans[:, 5], leave)]
    lo = spans[:, (0, 2, 1)].min(0) - 2
    V = np.zeros(spans[:, (0, 3, 1)].max(0) - lo + 3, bool)
    cap = np.zeros((*V.shape, 4), bool)
    for x, z, y0, y1, top, _ in spans:
        a, c = x - lo[0], z - lo[2]
        V[a, y0 - lo[1]:y1 - lo[1], c] = True
        cap[a, y1 - lo[1] - 1, c, top] = True
    near = ndimage.generate_binary_structure(3, 1).astype(int)
    for _ in range(4):
        n = ndimage.convolve(V.astype(int), near, mode='constant') - V
        flat = sum(np.roll(V, s, a) for s, a in ((1, 0), (-1, 0), (1, 2), (-1, 2)))
        V = V & (n > 2) & ((flat > 1) | (np.roll(V, -1, 1))) | ~V & (n > 4) | ~V & (flat == 4)
    open_up = V & ~np.roll(V, -1, 1)
    out = {tuple(p): ROCK for p in (np.argwhere(V) + lo).tolist()}
    spread = ndimage.generate_binary_structure(3, 3)
    green, purple, stone, bare = (ndimage.binary_dilation(cap[..., k], spread) for k in (1, 2, 3, 0))
    top = {}
    for x, y, z in (np.argwhere(open_up & (green | purple | stone)) + lo).tolist():
        i = (x - lo[0], y - lo[1], z - lo[2])
        at_ = [cap[i[0], max(0, i[1] - 1):i[1] + 2, i[2], k].any() for k in range(4)]
        if at_[0] and not any(at_[1:]):
            continue
        top[x, y, z] = PAVING if stone[i] and at_[3] else LILAC if purple[i] and not green[i] else MOSS
    for (x, y, z), state in top.items():                                    # down to where the grass goes on beside it, so a slope is not striped
        down = [h for a, b in FLAT for h in (y - 1, y - 2, y - 3) if (x + a, h, z + b) in top]
        for h in range(y, min(down, default=y - 1), -1) if state != PAVING else (y,):
            if out.get((x, h, z)):
                out[x, h, z] = state
    for (x, y, z), state in top.items():
        for h in range(y - 11, y) if state == PAVING else ():
            if out.get((x, h, z)) == ROCK:
                out[x, h, z] = SMOOTH
    return out


def tidy_grass():
    """no single green or bare cells: a top cell goes with most of the eight round it"""
    for _ in range(3):
        tops = {p for p, v in G.items() if v in (ROCK, MOSS, LILAC) and G.get(add(p, (0, 1, 0))) not in FULL}
        change = {}
        for x, y, z in tops:
            if (x, y, z) in NEAR:
                continue
            beside = [next((G[x + a, y + h, z + b] for h in (0, 1, -1, 2, -2, 3, -3, 4, -4) if (x + a, y + h, z + b) in tops), None) for a in (-1, 0, 1) for b in (-1, 0, 1) if a or b]
            for state in (ROCK, MOSS, LILAC):
                if G[x, y, z] != state and beside.count(state) >= 5:
                    change[x, y, z] = state
        G.update(change)
        LOG_['odd tops of rock'] += len(change)


def hollow(deep=2, thin=None):
    """nobody sees the inside of a hill or a drum: only the outer `deep` cells stay; thin(x, y, z): where one is enough, on what is only seen from afar"""
    P = np.array([p for p, v in G.items() if v in FULL])
    lo = P.min(0) - 1
    V = np.zeros(np.ptp(P, 0) + 3, bool)
    V[tuple((P - lo).T)] = True
    inside = ndimage.minimum_filter(V, size=2 * deep + 1, mode='constant', cval=0)
    if thin:
        inside |= ndimage.minimum_filter(V, size=3, mode='constant', cval=0) & thin(*np.ogrid[tuple(slice(a, a + n) for a, n in zip(lo.tolist(), V.shape))])
    for p in (np.argwhere(inside) + lo).tolist():
        del G[tuple(p)]
    LOG_['hollowed out'] = int(inside.sum())


def outdoors():
    """tells whether a cell is in the open, not shut in inside a hollow wall"""
    P = np.array(list(G))
    lo = P.min(0) - 2
    V = np.ones(np.ptp(P, 0) + 5, bool)
    F = np.array([p for p, v in G.items() if v in FULL or 'round_corner' in v or 'pipe_large' in v])
    V[tuple((F - lo).T)] = False
    label, _ = ndimage.label(V)
    return lambda p: label[tuple(np.array(p) - lo)] == label[0, 0, 0]


def no_pits(shut=True):
    """where one falls in and cannot walk out again the ground comes up, a block at a time; shut=False: not in the hollows nobody gets into"""
    for _ in range(4):
        found = check_pits.pits(G, True)
        if not shut:
            free = outdoors()
            found = [pit for pit in found if free(pit[0])]
        for x, y, z in (p for pit in found for p in pit):
            G[x, y, z] = G[x, y - 1, z] if G.get((x, y - 1, z)) in FULL else SMOOTH
            LOG_['ground raised in pits'] += 1
        if not found:
            return


# --- masonry ---

def ring_pillar(mid, foot, top, axis):
    """labyPillar_Base01 to Base05 and Center02: a round pillar from `foot` up to `top` (the last cell), with the round hole low in it"""
    x0, z0 = mid
    c = (x0 + .5, z0 + .5)
    corner = L + 'sky_round_corner'
    level = lambda y, r: rounded(disc(c, r), y, SMOOTH, corner)
    wide = {3: 1.5, 5: 2.6, 7: 3.4}
    rows = [7, 7, 7, 5, 5, 3, 5]
    for i, w in enumerate(rows):
        level(foot + i, wide[w])
    y0 = foot + len(rows)                                                                # the ring: 7 across, a hole of 3
    for a in range(-3, 4):
        for h in range(7):
            r = np.hypot(a, h - 3)
            for t in (-1, 0, 1):
                p = (x0 + a, y0 + h, z0 + t) if axis == 'z' else (x0 + t, y0 + h, z0 + a)
                if r <= 3.3 and max(abs(a), abs(h - 3)) > 1:
                    G[p] = SMOOTH
    level(y0 + 7, wide[5])
    for y in range(y0 + 8, top - 2):
        level(y, wide[3])
    level(top - 2, wide[5])
    level(top - 1, wide[5])
    level(top, wide[7])
    LOG_['pillars with a hole'] += 1
    return y0 + 3


def drum(mid, r, y0, y1, state=COURSING, top=None, where=lambda x, z: True):
    """labyBuildingCylinder: a round body of courses, its last row (and its top) of smooth stone"""
    cells = [c for c in disc(mid, r) if where(*c)]
    lay(cells, span(y0, y1 - 1), state)
    lay(cells, (y1,), top or SMOOTH)


def body(mid, rows):
    """a round body, row by row: (radius, first, last, copper rows)"""
    for r, y0, y1, *copper in rows:
        cells = disc(mid, r)
        for y in span(y0, y1):
            band = y in copper
            rounded(cells, y, COPPER if band else SMOOTH if y in (y0, y0 + 1, y1 - 1, y1) else COURSING, COPPER + '_round_corner' if band else L + 'sky_round_corner')


def dome(mid, r, y0, high, state=SMOOTH, shell=None, ribs=None):
    """a round roof from row y0 up; `shell`: only that thick; `ribs`: the block of the cross over it"""
    size = lambda h: r * np.sqrt(max(0, 1 - (h / high) ** 2))
    for y in span(y0, int(y0 + high)):
        out, up = size(y - y0), size(y - y0 + 1)
        for x, z in disc(mid, out):
            if shell and far(x, z, mid) <= up - shell:
                continue
            G[x, y, z] = ribs if ribs and min(abs(x + .5 - mid[0]), abs(z + .5 - mid[1])) < 1 else state


def slits(mid, r, towards, y, high=5, frame=STEEL):
    """labyrinthWindow01: slim windows in frames in the round wall, one towards each of the points `towards`"""
    rim = [c for c in disc(mid, r) if any(far(c[0] + d[0], c[1] + d[1], mid) > r for d in FLAT)]
    for a, b in towards:
        turn = np.degrees(np.arctan2(b - mid[1], a - mid[0]))
        c = min(rim, key=lambda c: abs((bearing(*c, mid) - turn + 180) % 360 - 180))
        for h in range(high):
            G[c[0], y + h, c[1]] = frame if h in (0, high - 1) else GLASS
        LOG_['windows'] += 1


def arch(across, depth, spring, r0, r1, state, axis, foot=None):
    """half a ring of stone over an opening. across: the opening's middle (a cell's middle) along x (axis 'x') or z; depth: the cells the other way;
    r0..r1: inner and outer radius from the middle of row `spring`; foot: straight legs down to that row"""
    for a in range(int(across - r1) - 2, int(across + r1) + 2):
        for y in range(foot if foot is not None else spring, int(spring + r1) + 2):
            r = np.hypot(a + .5 - across, max(0, y - spring))
            if r0 < r <= r1:
                for b in depth:
                    G[(a, y, b) if axis == 'x' else (b, y, a)] = state


def soffit(cells):
    """the steps under an arch or a vault made soft: an upside-down stair in each inner corner of the opening"""
    new = {}
    for p in cells:
        over = G.get(add(p, (0, 1, 0)))
        if p in G or over != SMOOTH:                                                     # there are no stairs of the copper
            continue
        walls = [d for d in FLAT if G.get((p[0] + d[0], p[1], p[2] + d[1])) in (SMOOTH, COPPER)]
        if len(walls) == 1:
            new[p] = f"{over}_stairs[facing={SIDE[walls[0]]},half=top,shape=straight,waterlogged=false]"
    G.update(new)
    LOG_['soft corners under arches'] += len(new)


def carve(cells, ys):
    """room to walk: what this building laid there goes (never what stands beside it)"""
    for y in ys:
        for x, z in cells:
            if (x, y, z) in NEAR:
                LOG_['cells of a neighbour in the room'] += 1
            else:
                G.pop((x, y, z), None)


def rim(mid, r, feet, turns, more=(), pillars=()):
    """a low wall (ruinBlockRailing01) along the edge of a round floor between two bearings, a block and a half high; more: (bearing, half as wide, half
    blocks), where stones still lie on it; pillars: (bearing, half blocks), what is left of square pillars, 2 x 2"""
    slab, whole = SMOOTH + '_slab[type=bottom]', disc(mid, r)
    high = {}
    for c in whole:
        t = bearing(*c, mid)
        if r - far(*c, mid) < 1.3 and (t - turns[0]) % 360 <= (turns[1] - turns[0]) % 360:
            high[c] = max([3] + [n for a, w, n in more if abs((t - a + 180) % 360 - 180) < w])
    for y in range(feet, feet + max(high.values()) // 2 + 1):
        held = {c: G.get((c[0], y, c[1])) for c in whole}
        rounded([c for c in whole if high.get(c, 9) // 2 > y - feet], y, SMOOTH, L + 'sky_round_corner')      # what is not wall counts as full, so only the outside is rounded
        for c in whole:
            if high.get(c, 0) // 2 <= y - feet:
                G.pop((c[0], y, c[1]), None)
                if held[c]:
                    G[c[0], y, c[1]] = held[c]
                elif high.get(c, 0) == 2 * (y - feet) + 1:
                    G[c[0], y, c[1]] = slab
    for a, n in pillars:
        x, z = (int(round(mid[i] + (r - 1.3) * f(np.radians(a)) - 1)) for i, f in ((0, np.cos), (1, np.sin)))
        for i, j in ((0, 0), (1, 0), (0, 1), (1, 1)):
            for h in range(n // 2 + n % 2):
                G[x + i, feet + h, z + j] = SMOOTH if h < n // 2 else slab
        LOG_['broken pillars'] += 1
    LOG_['low walls'] += 1


def winding(mid, r0, r1, turns, feet, rise, rails=(.9, .9), beyond=2.5, where=lambda x, z: True):
    """labyStairsSpiral: stairs that wind round `mid` between the radii r0 and r1, half a block to a step, from the bearing turns[0] at their foot to turns[1];
    rails: how thick the cheek on the inner and on the outer side is; beyond: how many steps' lengths the top goes on on the level"""
    for x, z in disc(mid, r1):
        r = far(x, z, mid)
        k = ((bearing(x, z, mid) - turns[0] + 180) % 360 - 180) / (turns[1] - turns[0]) * 2 * rise
        if r < r0 or not 0 < k < 2 * rise + beyond or not where(x, z):
            continue
        top = 2 * feet + min(int(k) + 1, 2 * rise)                                       # in half blocks
        cheek = r < r0 + rails[0] or r > r1 - rails[1]
        top += 3 if cheek else 0
        for y in range((top - (9 if cheek else 6)) // 2, top // 2):
            G[x, y, z] = SMOOTH
        G.pop((x, top // 2, z), None)
        if top % 2:
            G[x, top // 2, z] = SMOOTH + '_slab[type=bottom]'
    LOG_['winding stairs'] += 1


def whole_corners():
    """a round corner where something else joins on is a whole block"""
    out = {'north': ((1, 0), (0, -1)), 'east': ((1, 0), (0, 1)), 'south': ((-1, 0), (0, 1)), 'west': ((-1, 0), (0, -1))}
    for (x, y, z), v in list(G.items()):
        if (x, y, z) not in NEAR and v.startswith((L + 'sky_round_corner', COPPER + '_round_corner')) and any((x + a, y, z + b) in G for a, b in out[v.split('=')[1][:-1]]):
            G[x, y, z] = SMOOTH if 'copper' not in v else COPPER


def flight(x0, x1, z, step, feet, rise, rail=True):
    """straight stairs along z from row z on, half a block to a row, between two sloping cheeks; feet: at their foot"""
    for k in range(2 * rise):
        top = 2 * feet + k + 1                                                          # in half blocks
        for x in span(x0 - rail, x1 + rail):
            t = top + (2 if x < x0 or x > x1 else 0)
            for y in range(feet - 1, feet + rise + 4):
                G.pop((x, y, z + step * k), None)
            for y in range(feet - 1, t // 2):
                G[x, y, z + step * k] = SMOOTH
            if t % 2:
                G[x, t // 2, z + step * k] = SMOOTH + '_slab[type=bottom]'
            KEEP.update((x, y, z + step * k) for y in range(feet, feet + rise + 3))
    LOG_['flights of stairs'] += 1


def against(x, y, z, near=4):
    """the free cell nearest to a point that has a wall or a ceiling beside it, and the wall's side"""
    found = []
    for a in span(-near, near):
        for b in span(-near, near):
            for h in (0, 1, -1, 2, -2):
                q = (x + a, y + h, z + b)
                if q not in G and q not in KEEP:
                    d = next((d for d in FLAT if G.get((q[0] + d[0], q[1], q[2] + d[1])) in MASONRY), None)
                    if d:
                        found.append((a * a + b * b + 2 * h * h, q, d))
    return min(found)[1:] if found else (None, None)


def vines(where, big=2.6):
    """decoFieldsVines in purple, where SR2 has them (`where(p)`): cushions on the walls for the thick ones, strands from under the ceiling for the thin"""
    for p in parts(r'decoFieldsVines(Thin)?0\d[A-Z]?(_\d)?', where):
        x, y, z = (int(np.floor(v)) for v in p['mid'])
        at, d = against(x, y, z)
        if not at:
            LOG_['no wall for vines'] += 1
            continue
        if 'Thin' in p['mesh'] or max(p['size']) < big:
            top = next((h for h in range(at[1], at[1] + 9) if G.get((at[0], h, at[2])) in FULL), None)
            if top:
                for t in (-1, 0, 1):
                    wisteria(at[0] + t * abs(d[1]), top - 1, at[2] + t * abs(d[0]), round(p['size'][1] * (1 - .3 * abs(t)) * random.uniform(.7, 1.1)))
        elif at[1] - (floor := next((h for h in range(at[1], at[1] - 7, -1) if G.get((at[0], h - 1, at[2])) in FULL), -99)) < 7 and p['feet'] < floor + 2:
            high, wide = max(2, round(p['size'][1] * .8)), min(3, p['wide'] / 2)         # one that climbs from the floor: broad below, pointed above
            for h in range(high):
                w = round(wide * (1 - h / high))
                for t in range(-w, w + 1):
                    row = [(at[0] + t * abs(d[1]) + i * d[0], floor + h, at[2] + t * abs(d[0]) + i * d[1]) for i in range(-3, 4)]       # a round wall steps back
                    q = next((q for q in row if q not in G and q not in KEEP and G.get(add(q, (d[0], 0, d[1]))) in FULL), None)
                    if q and (h or G.get(add(q, (0, -1, 0))) in FULL):
                        G[q] = PURPLE if (t + h) % 3 else VIOLET
                        LOG_['climbing leaves'] += 1
        else:
            w = min(3.2, p['wide'] / 2)
            clump(at, (w if d[1] else 1, min(1.5, p['size'][1] / 4), w if d[0] else 1), max(2, round(p['size'][1] * .7)))


def hangings(where, ceiling, move=lambda x, z: (x, z)):
    """labyLampHanging01 on their chains, and the copper pendants labyHanging01 to 06, where SR2 has them"""
    ends = {'01': 'plate', '02': 'flower', '03': 'loop', '04': 'ring', '05': 'keyhole', '06': 'ring'}
    for p in parts(r'labyLampHanging01.*', where) + parts(r'labyHanging0\d.*', where):
        x, z = (int(np.floor(v)) for v in move(p['mid'][0], p['mid'][2]))
        low = max(ceiling - 7, int(round(p['lo'][1])))
        lamp = 'Lamp' in p['mesh']
        things = [f'{L}hanging_lamp[part={h},rotation=0]' for h in (1, 0)] if lamp else [f"{L}copper_pendant_{ends[re.search(r'0([1-6])', p['mesh'])[0]]}[rotation={(x + z) % 4}]"]
        if any((x, y, z) in G or (x, y, z) in KEEP for y in range(low, ceiling)) or G.get((x, ceiling, z)) not in FULL:
            LOG_['no room for a thing on a chain'] += 1
            continue
        strand(x, low + len(things), z, 'lamp_chain' if lamp else 'copper_chain', things)


def round_hole(mid, y, axis):
    """the corners of the 3 x 3 hole in a ring_pillar, all four alike (the mod's round arch corners are for the top only)"""
    x0, z0 = mid
    for t in (-1, 0, 1):
        for a, h in ((-1, 1), (1, 1), (1, -1), (-1, -1)):
            p = (x0 + a, y + h, z0 + t) if axis == 'z' else (x0 + t, y + h, z0 + a)
            out = SIDE[(a, 0) if axis == 'z' else (0, a)]
            G[p] = f"{SMOOTH}_stairs[facing={out},half={'top' if h > 0 else 'bottom'},shape=straight,waterlogged=false]"


def platform(mid, r, feet, floor=PAVING):
    """labyPlatform_01 with labyTrim_ring01: a round floor in a copper rim"""
    c = (mid[0] + .5, mid[1] + .5)
    cells = disc(c, r)
    rounded(cells, feet - 1, COPPER, COPPER + '_round_corner')
    lay([p for p in disc(c, r - 1)], (feet - 1,), floor)
    rounded(disc(c, r - 1.1), feet - 2, SMOOTH, L + 'sky_round_corner')
    LOG_['round platforms'] += 1


def column(mid, foot, top, state=SMOOTH):
    """labyrinthPillar01 with Base01 and Base02: a round pillar, 3 across, 5 at its base and its head"""
    c = (mid[0] + .5, mid[1] + .5)
    for y in span(foot, top):
        rounded(disc(c, 2.6 if y < foot + 2 or y > top - 2 else 1.5), y, state, L + 'sky_round_corner')
    LOG_['round pillars'] += 1


RING_WIDTH = (0, 0, 4, 4, 5, 6, 7, 8, 8, 9, 0, 10, 0, 11, 0, 12, 0, 14)       # BrassRingMath.RING_WIDTH


def ring_cells(d):
    """LabyrinthBrassRingBlock.cells: the cells (cx, cy) a ring runs through, row by row from the bottom left as one looks at it"""
    q = lambda c, u: 2 * (c * 16 + u) + 1 - 16 * d
    near, far_ = (2 * (8 * d - RING_WIDTH[d])) ** 2, (16 * d) ** 2
    return [(cx, cy) for cy in range(d) for cx in range(d) if any(near <= q(cx, u) ** 2 + q(cy, v) ** 2 < far_ for u in range(16) for v in range(16))]


def ring(d, middle, facing, keep=lambda p: True, on=FULL):
    """one of the mod's round brass frames, labyrinth_brass_ring_d<d> (d odd), its back against what is behind it; its cells run row by row from
    the bottom left as one looks at it (LabyrinthBrassRingBlock.cells). A cell that something else fills is left out. on: what it may lie on"""
    w, i, m = RING_WIDTH[d], 0, d // 2
    dx, dz = WAY.get(facing, (0, 0))
    dy = {'up': 1, 'down': -1}.get(facing, 0)
    x, y, z = middle
    for cy in range(d):
        for cx in range(d):
            g = [((2 * (cx * 16 + u) + 1 - 16 * d) ** 2 + (2 * (cy * 16 + v) + 1 - 16 * d) ** 2) for u in range(16) for v in range(16)]
            if any((2 * (8 * d - w)) ** 2 <= q < (16 * d) ** 2 for q in g):
                p = (x + m - cx, y, z + dy * (cy - m)) if dy else (x + dz * (cx - m), y - m + cy, z - dx * (cx - m))
                if keep(p) and p not in G and G.get(add(p, (-dx, -dy, -dz))) in on:
                    G[p] = f'{L}brass_ring_d{d}[cell={i},facing={facing}]'
                    LOG_['cells of brass rings'] += 1
                i += 1


def bows(axis, at, way, rings, bars=(), frame=0):
    """copper that bends and meets in one plane (axis 'x' or 'z', at `at`), looking `way`: its ends run into each other instead of stopping short.
    rings: (d, (h, y), a, b): the brass ring of d whose middle is at (h, y), h being z or x, from bearing a to b in degrees, anticlockwise from +h.
    bars: (d, side, (h0, h1), (y0, y1)): straight pieces, the middle cell of that ring's 'left' (-h), 'right', 'top' or 'bottom' again and again.
    A cell holds one block, so it goes to the piece that leaves the least of the whole drawing out; what is missing over copper counts little.
    frame: so many of the rings, from the first, and the bars go round the others: they get every cell they run through, or an arc's end would stand out beyond them
    Cells that hold something else than such a ring stay as they are"""
    dx, dz = WAY[way]
    turn = 1 if way in ('west', 'south') else -1                                         # does h grow to the right of one who looks at it
    cell = lambda i, j: (at, j, i) if axis == 'x' else (i, j, at)
    lo = [int(np.floor(min([c[k] - d / 2 for d, c, *_ in rings] + [b[2 + k][0] for b in bars]))) for k in (0, 1)]
    hi = [int(np.ceil(max([c[k] + d / 2 for d, c, *_ in rings] + [b[2 + k][1] + 1 for b in bars]))) for k in (0, 1)]
    n = (hi[0] - lo[0], hi[1] - lo[1])
    H, Y = ((g + .5) / 16 + o for g, o in zip(np.indices((n[0] * 16, n[1] * 16)), lo))
    wide = lambda cells: np.repeat(np.repeat(cells, 16, 0), 16, 1)
    count = lambda px: px.reshape(n[0], 16, n[1], 16).sum((1, 3))
    free, weight = np.zeros(n, bool), np.zeros(n)
    for i in range(n[0]):
        for j in range(n[1]):
            p = cell(i + lo[0], j + lo[1])
            free[i, j] = p not in G or 'brass_ring' in G[p]
            weight[i, j] = 0 if not free[i, j] else .3 if G.get(add(p, (-dx, 0, -dz))) == COPPER else 1
    pieces = []
    for d, (h, y), a, b in rings:
        r = np.hypot(H - h, Y - y)
        px = (r < d / 2) & (r >= d / 2 - RING_WIDTH[d] / 16)
        pieces.append((px, px & ((np.degrees(np.arctan2(Y - y, H - h)) - a) % 360 <= b - a), lambda i, j, d=d, h=h, y=y: (d, int(i - h + d / 2), int(j - y + d / 2))))
    for d, side, (h0, h1), (y0, y1) in bars:
        t = {'left': H % 1, 'right': 1 - H % 1, 'bottom': Y % 1, 'top': 1 - Y % 1}[side]
        px = (t < RING_WIDTH[d] / 16) & (H >= h0) & (H < h1 + 1) & (Y >= y0) & (Y < y1 + 1)
        c = {'left': (0, d // 2), 'right': (d - 1, d // 2), 'bottom': (d // 2, 0), 'top': (d // 2, d - 1)}[side]
        pieces.append((px, px, lambda i, j, d=d, c=c: (d, *c)))
    want = np.any([w for _, w, _ in pieces], 0)
    w16 = wide(weight)
    least, owner = count(want * w16), np.full(n, -1)
    whole = least.copy()
    outer = [k < frame or k >= len(rings) for k in range(len(pieces))] if frame else [False] * len(pieces)
    taken = np.any([count(w) >= 8 for (_, w, _), f in zip(pieces, outer) if f], 0) if frame else np.zeros(n, bool)
    for k, (px, wanted, _) in enumerate(pieces):
        loss = whole - count((want & px) * w16) + .7 * count((px & ~want) * w16)
        better = (count(wanted) > 0) & free & (taken & (owner < 0) | (loss < least - 1e-3)) & (outer[k] | ~taken) & (~taken | (count(wanted) >= 8))
        least, owner = np.where(better, loss, least), np.where(better, k, owner)
    for i, j in zip(*np.nonzero(owner >= 0)):
        d, cx, cy = pieces[owner[i, j]][2](i + lo[0], j + lo[1])
        cx = cx if turn > 0 else d - 1 - cx
        G[cell(i + lo[0], j + lo[1])] = f'{L}brass_ring_d{d}[cell={ring_cells(d).index((cx, cy))},facing={way}]'
    LOG_['cells of brass rings'] += int((owner >= 0).sum())
    LOG_['px of bent copper left out'] += round(float(least[free].sum()))
    return {cell(i + lo[0], j + lo[1]) for i, j in zip(*np.nonzero(owner >= 0))}


def strand(x, y, z, chain, ends, top=40):
    """a chain from whatever is over (x, z) down to y, then the states of `ends` from the top down"""
    above = next((h for h in range(y, y + top) if (x, h, z) in G), None)
    assert above is not None and G[x, above, z] in FULL, ('nothing to hang from', x, y, z, G.get((x, above, z)))
    for i, h in enumerate(range(above - 1, y - 1, -1)):
        G[x, h, z] = f"{L}{chain}[piece={'cap' if i == 0 else 'rod' if i % 2 else 'joint'}]"
    for i, v in enumerate(ends):
        assert (x, y - 1 - i, z) not in G, ('in the way of a strand', x, y - 1 - i, z, G[x, y - 1 - i, z])
        G[x, y - 1 - i, z] = v
    LOG_['things on chains'] += 1


def cube(p, state=SMOOTH, high=None, wide=None, feet=None):
    """a cut stone block, as large as SR2's, square to the grid"""
    w = wide or max(1, round(p['wide']))
    h = high or max(1, round(p['size'][1]))
    y = feet or p['feet']
    x, z = (int(round(p['mid'][k] - w / 2)) for k in (0, 2))
    for q in box((x, x + w - 1), (y, y + h - 1), (z, z + w - 1)):
        G[q] = state
    LOG_['cut blocks'] += 1
    return x, y, z, w, h


def low_wall(p):
    """ruinBlockRailing01: a low wall as long as SR2's, along its middle line, on whatever is under it"""
    (x0, _, z0), (x1, y1, z1) = p['lo'], p['hi']
    a, b = p['look'][0], p['look'][2]
    way = max(((a, b), (-b, a)), key=lambda d: abs(d[0]) * (x1 - x0) + abs(d[1]) * (z1 - z0))
    long = max(2, p['wide'] - .6)
    for x, z in {(int(np.floor(p['mid'][0] + way[0] * t)), int(np.floor(p['mid'][2] + way[1] * t))) for t in np.linspace(-long / 2, long / 2, 40)}:
        y = int(round(y1)) - 1
        low = next((h for h in range(y, y - 6, -1) if G.get((x, h, z)) in FULL), None)
        if low is not None:
            for h in range(low + 1, y):
                G[x, h, z] = SMOOTH
            if low < y:
                G[x, y, z] = SMOOTH + '_slab[type=bottom]'
    LOG_['low walls'] += 1


def post(c, foot, top):
    """labyrinthPillar02: a slim round pillar, 2 across, 4 at its foot and its head. c: where its four cells meet"""
    for y in span(foot, top):
        rounded(disc(c, 2.2 if y in (foot, top) else 1), y, SMOOTH, L + 'sky_round_corner')
    LOG_['round pillars'] += 1


RIM = {(0, 0): 0, (1, 0): 1, (2, 0): 2, (3, 0): 3, (4, 0): 4, (4, 1): 5, (4, 2): 6, (4, 3): 7, (4, 4): 8, (3, 4): 9, (2, 4): 10, (1, 4): 11, (0, 4): 12, (0, 3): 13, (0, 2): 14, (0, 1): 15}


def pipe(axis, along, mid, rings=()):
    """a stretch of labyrinth_pipe_large, 5 across and 3 inside; mid: its middle in the two other axes. In a wall the stone stays in the corners"""
    for i in along:
        for a in range(5):
            for b in range(5):
                p = {'x': (i, mid[0] - 2 + b, mid[1] - 2 + a), 'y': (mid[0] - 2 + a, i, mid[1] - 2 + b), 'z': (mid[0] - 2 + a, mid[1] - 2 + b, i)}[axis]
                part = RIM.get((a, b))
                if part is None:
                    G.pop(p, None)
                    KEEP.add(p)
                elif part % 4 or G.get(p) not in FULL:
                    G[p] = f"{L}pipe_large[axis={axis},part={part},ring={str(i in rings).lower()}]"
        LOG_['blocks of big pipe'] += 1


def joint(x, y, z, high=2):
    """where two big pipes meet: the mod has no big bends yet, so a round housing in copper"""
    c = (x + .5, z + .5)
    for h in span(-3, 3):
        rounded(disc(c, 3.3 if abs(h) < 3 else 2.6), y + h, SMOOTH if abs(h) == 3 else COPPER, L + 'sky_round_corner' if abs(h) == 3 else COPPER + '_round_corner')
    for p in box((x - 1, x + 1), (y - 1, y + 1), (z - 1, z + 1)):
        G.pop(p, None)
        KEEP.add(p)


def heap(p, state=SMOOTH):
    """fallen stones (ruinBlockPile, ruinStairsRockRub): two or three steps that lean on one another, with slabs on the edges"""
    w, d, h = max(2, round(p['size'][0] * .72)), max(2, round(p['size'][2] * .72)), max(1, round(p['size'][1] * .85))
    x0, z0 = int(round(p['mid'][0] - w / 2)), int(round(p['mid'][2] - d / 2))
    lean = (p['mid'][0] > 0, p['mid'][2] > 0)
    slab = state + '_slab[type=bottom]'
    y = p['feet']
    for k in range(h):
        cut = k * min(w, d) // (h + 1)
        cells = [(x, z) for x in range(x0 + (cut if (k + int(p['mid'][0])) % 2 else 0), x0 + w - (0 if (k + int(p['mid'][0])) % 2 else cut)) for z in range(z0 + cut // 2, z0 + d - (cut + 1) // 2)]
        for x, z in cells:
            G[x, y + k, z] = state
    if w > 2 and d > 2:                                                                  # one corner is broken off
        x, z = x0 + (w - 1) * (int(p['mid'][2]) % 2), z0 + (d - 1) * (int(p['mid'][0]) % 2)
        t = max((q for q in range(y, y + h) if G.get((x, q, z)) == state), default=None)
        if t is not None and G.get((x, t + 1, z)) is None:
            G[x, t, z] = slab
    LOG_['heaps of stone'] += 1


FACES = {1: 'laughing', 2: 'smiling', 3: 'sleeping', 4: 'startled', 6: 'cracked'}
MIDDLE, LARGEST = .45, 8                                                                  # RuinStatueMesh.MIDDLE, RuinSlimeStatueBlockEntity.MAX_SCALE
SLIMES = []


def slimes(own=lambda p: None):
    """ruinSlimeStatue01 to 06: SR2's stone slimes, as large as there, looking down (or up) as there and with no stone inside them.
    own(p): the cell where one is to stand upright, where that is not SR2's own place; False: leave it out"""
    for p in parts('ruinSlimeStatue0[1-6].*'):
        face, size = FACES[int(p['mesh'][16])], min(LARGEST, round(p['size'][1], 1))
        look, mid, at = p['look'], p['mid'], own(p)
        if at is False:
            continue
        tilt = round(float(np.degrees(np.arcsin(-look[1])))) if abs(look[1]) > .3 and not at else 0
        turn = round(np.degrees(np.arctan2(-look[0], look[2])) / 22.5) % 16
        x, y, z = at or (int(np.floor(mid[0])), int(round(mid[1] - MIDDLE * size)), int(np.floor(mid[2])))
        c = np.array((x + .5, y + MIDDLE * size, z + .5))
        for q in box((x - 5, x + 5), (y - 1, y + 9), (z - 5, z + 5)):
            d = np.linalg.norm(np.array(q) + .5 - c)
            if not at and d < size * .36 and q not in NEAR:
                G.pop(q, None)
            if d < size * .6 and q != (x, y, z) and abs(q[0] - x) < 4 and abs(q[2] - z) < 4 and q[1] < y + 6:
                KEEP.add(q)
        G[x, y, z] = f'mcslime:ruin_slime_statue_{face}[pose=floor,rotation={turn}]{{id:mcslime:ruin_slime_statue,Scale:{size},Tilt:{tilt}}}'
        d = np.array(look if tilt else (look[0], 0, look[2])) / np.linalg.norm(look if tilt else (look[0], 0, look[2]))
        sight = [tuple(np.floor(c + d * t).astype(int).tolist()) in G for t in np.arange(.5 * size + .6, size + 5, .5)]
        SLIMES.append(((x, y, z), face, size, tilt, turn, 'stone before its face' if any(sight) else 'in sight'))


# --- what stands on the ground ---

def ground(p, on=(MOSS, LILAC, PAVING, SMOOTH, ROCK)):
    return p not in G and add(p, (0, 1, 0)) not in G and G.get(add(p, (0, -1, 0))) in on and p not in KEEP


def spot(p, ok=ground, r=2, up=2, down=5):
    x, y, z = p
    found = [(a * a + b * b + .7 * abs(h), x + a, y + h, z + b) for a in range(-r, r + 1) for b in range(-r, r + 1) for h in range(-down, up + 1)]
    return next((q[1:] for q in sorted(found) if ok(q[1:])), None)


KINDS = {'boulder': (2, 2, 2), 'boulder_tall': (2, 2, 3), 'boulder_group': (2, 2, 1), 'pebbles': (1, 1, 1)}


def boulder(kind, p, r=2):
    w, d, h = KINDS[kind]
    cells = lambda q: [(q[0] + i, q[1] + k, q[2] + j) for k in range(h) for j in range(d) for i in range(w)]
    at = spot(p, lambda q: all(c not in G and c not in KEEP for c in cells(q)) and all(ground(c) for c in cells(q)[:w * d]), r)
    if at:
        for part, q in enumerate(cells(at)):
            G[q] = f'{L}violet_{kind}' + (f'[facing=north,part={part}]' if kind != 'pebbles' else '')
    LOG_[kind if at else f'no place for a {kind}'] += 1


def pot(shape, p, plant):
    at = spot(p)
    if at:
        G[at] = f'{L}pot_{shape}[plant={plant}]'
    LOG_['pots' if at else 'no place for a pot'] += 1


def staffs():
    """labyLamp02: lamps on a staff; where SR2 leans two on each other there is one"""
    for p in {round(q['mid'][0] / 3): q for q in parts('labyLamp02')}.values():
        at = spot((int(np.floor(p['mid'][0])), p['feet'], int(np.floor(p['mid'][2]))), r=3)
        if at:
            for h in (0, 1):
                G[add(at, (0, h, 0))] = f'{L}staff_lamp[part={h},rotation={(at[0] * 5 + at[2] * 3) % 16}]'
            LOG_['standing lamps'] += 1


def leaf(p, state):
    if p not in G and p not in KEEP:
        G[p] = state


def species():
    """the mod's own trees (TreeShapes): {kind/shape: (first part, wood cells, lowest leaves, where the trunk ends)}"""
    text = open(TREES, encoding='utf-8').read()
    out, count = {}, collections.Counter()
    for row in re.findall(r'\{((?:\s*"[^"]*"\s*,?)+)\}', re.sub(r'"\s*\+\s*"', '', text[text.index('ROWS'):])):
        name, wood, leaves, tip = re.findall(r'"([^"]*)"', row)[:4]
        kind = name.split('/')[0]
        cells = [tuple(map(int, c.split()[:3])) for c in wood.split(';')]
        out[name] = count[kind], cells, min([int(c.split()[1]) for c in leaves.split(';') if c] or [0]), tuple(map(float, tip.split()))
        count[kind] += len(cells)
    return out


TURN = {'north': (1, 0, 0, 1), 'east': (0, -1, 1, 0), 'south': (-1, 0, 0, -1), 'west': (0, 1, -1, 0)}


def crown_of(mid, r, lo, hi, colours, waves=0):
    """a round crown of leaves; waves: how far its outline goes in and out, for a great one"""
    c, high = (lo + hi) / 2 - .4, (hi - lo) / 2 + .7
    for i, k in disc(mid, r + .3 + r * waves):
        way = np.radians(bearing(i, k, mid))
        for h in span(lo, hi):
            v = (h - c) / high
            wide = (r + .3) * (1 + waves * np.sin(3 * way + h * .45) * np.cos(2 * way - h * .3))
            if (far(i, k, mid) / wide) ** 2 + (v if v > 0 else v * 1.3) ** 2 < 1:
                p = (i, h, k)
                if p not in G and p not in KEEP:
                    G[p] = colours[0] if h > c + .16 * high + .26 * high * np.sin(i * .9 + k * .7) else colours[1]
                    CROWNED.add(p)
    LOG_['trees'] += 1


def tree(shape, foot, crown, r, lo, hi, colours=(TEAL, BLUE), waves=0, wood_at=lambda p: True, way=None):
    """one of the mod's trunks under a crown as wide and high as SR2's: teal on top and blue below, as in the recording"""
    first, wood, low, tip = SHAPES[shape]
    x, y, z = foot
    lean = lambda f: np.hypot(TURN[f][0] * tip[0] + TURN[f][1] * tip[2] + x - crown[0], TURN[f][2] * tip[0] + TURN[f][3] * tip[2] + z - crown[1])
    way = way or min(TURN, key=lean)
    for i, (a, h, b) in enumerate(wood):
        p = (x + TURN[way][0] * a + TURN[way][1] * b, y + h, z + TURN[way][2] * a + TURN[way][3] * b)
        if h < -90 or not wood_at(p):                               # a part this shape has no use for; a bough that is not wanted
            continue
        if (h > 1 or not G.get(add(p, (0, -1, 0)), 'x').startswith('minecraft:')) and p not in G:
            G[p] = f"mcslime:{shape.split('/')[0]}[facing={way},part={first + i}]"
        else:
            LOG_['tree wood in the way of something'] += 1
    crown_of(crown, r, lo, hi, colours, waves)


def trunk(foot, room, wide):
    """(shape, foot) of a trunk that suits: the umbrella tree's with roots and boughs under a wide crown, a plain one under a small"""
    best = None
    for shape in ('ss_umbrella_tree/umbrella_1', 'ss_umbrella_tree/umbrella_2', 'ss_umbrella_tree/umbrella_3') if wide > 3.6 else ():
        wood = SHAPES[shape][1]
        for a in range(-2, 3):
            for b in range(-2, 3):
                for h in range(-6, 4):
                    q = (foot[0] + a, foot[1] + h, foot[2] + b)
                    if not ground(q):
                        continue
                    at = [add(q, w) for w in wood]
                    held = sum(G.get(add(p, (0, -1, 0))) in FULL for p, w in zip(at, wood) if w[1] == 0) / max(1, sum(w[1] == 0 for w in wood))
                    free = sum(p not in G for p in at) / len(at)
                    score = held + 2 * free - .12 * (abs(a) + abs(b)) - .1 * abs(h) - .15 * abs(max(w[1] for w in wood) - 2 - room - (foot[1] - q[1]))
                    if free == 1 and held > .6 and (best is None or score > best[0]):
                        best = score, shape, q
    if best:
        return best[1:]
    q = spot(foot, r=2, up=4, down=8)
    room += foot[1] - q[1] if q else 0
    return ('redwood_tree/spire_1' if room > 3 else 'redwood_tree/round_1' if room > 2 else 'redwood_tree/round_2'), q


SHAPES = species()


def grow(p, trunks, colours=(PURPLE, VIOLET)):
    """one of SR2's trees: p its crown, trunks: the wood that may belong to it. The crown sits on the top of the mod's trunk, as near SR2's place as that lets it"""
    wood = min(trunks, key=lambda q: np.hypot(q['mid'][0] - p['mid'][0], q['mid'][2] - p['mid'][2]))
    r, lo, hi = max(p['size'][0], p['size'][2]) / 2, int(round(p['lo'][1])), int(round(p['hi'][1])) - 1
    at = (int(np.floor(wood['mid'][0])), int(round(wood['lo'][1] + 1)), int(np.floor(wood['mid'][2])))
    shape, foot = trunk(spot(at, r=3, up=3, down=3) or at, lo - at[1], 2 * r if r > 3 else 3)
    assert foot, ('no place for a tree', at)
    _, cells, _, tip = SHAPES[shape]
    ends = [np.array((foot[0] + w[0] * tip[0] + w[1] * tip[2] + .5, foot[2] + w[2] * tip[0] + w[3] * tip[2] + .5)) for w in TURN.values()]
    mid = np.array((p['mid'][0], p['mid'][2]))
    end = min(ends, key=lambda e: np.linalg.norm(e - mid))
    mid = end + (mid - end) * min(1, .5 * r / max(np.linalg.norm(mid - end), .01))
    top = foot[1] + max(c[1] for c in cells)
    lo = int(np.clip(lo, top - 2, top))
    tree(shape, foot, tuple(mid.tolist()), r, lo, max(hi, top + 1, lo + 2), colours)


def cypress(p, high, wide, colour=TEAL, sharp=False, most=2.4, keep=()):
    """FieldsTree: the mod's cypress as high and wide as SR2's (mod_trees.py), where that finds no room a little lower or a few steps aside.
    keep: more cells its leaves have to leave free. (sharp, most: of the flame of leaves this once built itself)"""
    at, wide = spot(p, r=1) or p, max(wide, 2.4)                        # narrower than that it is a bare stick
    soil = lambda v: v in (MOSS, LILAC, PAVING, SMOOTH, ROCK)
    aside = lambda r: sorted(((a, b) for a in (0, -r, r) for b in (0, -r, r)), key=lambda d: np.hypot(*d))
    for less, (a, b), least in [(n, (0, 0), .6) for n in range(4)] + [(n, d, .6) for n in (0, 2) for d in aside(3)] + [(n, d, least) for least in (.6, .4) for n in (0, 2) for d in aside(5)]:
        stood = (less == 0 or high - less >= 5) and mod_trees.plant(G, 'cypress', (at[0] + a, at[1], at[2] + b), max(5, high - less), wide=wide, leaves=colour, keep=KEEP.union(keep), trees=CROWNED, stands=soil, least=least)
        if stood:
            LOG_['cypresses'] += 1
            if np.hypot(stood['foot'][0] - p[0], stood['foot'][2] - p[2]) > 2.9:
                print('cypress', p, high, 'stands at', stood['foot'])
            return stood
    LOG_['no place for a cypress'] += 1
    print('no place for a cypress', p, high)


def wisteria(x, y, z, long):
    """a strand of the mod's wisteria from (x, y, z) down; what is over it holds it"""
    if (x, y, z) in G or (x, y, z) in KEEP or G.get((x, y + 1, z)) not in (*FULL, PURPLE, VIOLET):
        return
    for i in range(max(1, long)):
        if (x, y - i, z) in G or (x, y - i, z) in KEEP or G.get((x, y - i - 1, z)) in FULL:
            break
        G[x, y - i, z] = WISTERIA % str(i == 0).lower()
    LOG_['strands of wisteria'] += 1


def clump(mid, size, long=0, colours=(PURPLE, VIOLET)):
    """decoFieldsVines: a cushion of purple leaves against a wall or an edge, with strands under it"""
    x, y, z = mid
    a, b, c = size
    new = [(i, h, k) for i in span(int(x - a) - 1, int(x + a) + 1) for h in span(int(y - b) - 1, int(y + b) + 1) for k in span(int(z - c) - 1, int(z + c) + 1)
           if ((i - x) / (a + .3)) ** 2 + ((h - y) / (b + .3)) ** 2 + ((k - z) / (c + .3)) ** 2 < 1 and (i, h, k) not in G and (i, h, k) not in KEEP]
    for p in new:
        G[p] = colours[0] if p[1] > y - .35 * b + .4 * np.sin(p[0] * 1.1 + p[2] * .7) else colours[1]
    for i, h, k in new:
        if (i, h - 1, k) not in G and long and random.random() < .62:
            t = np.hypot((i - x) / (a + .3), (k - z) / (c + .3))
            wisteria(i, h - 1, k, round(long * (1.1 - .7 * t) * random.uniform(.5, 1.15)))
    LOG_['cushions of purple leaves'] += 1


def bush(p, wide, colour=TEAL):
    at = spot(p)
    if not at:
        LOG_['no place for a bush'] += 1
        return
    x, y, z = at
    for a, b in ((0, 0), (1, 0), (0, 1), (-1, 0), (0, -1)) if wide > 2.05 else ((0, 0), (1, 0)):
        if ground((x + a, y, z + b)):
            leaf((x + a, y, z + b), colour)
    if wide > 2.05:
        leaf((x, y + 1, z), colour)
    LOG_['bushes'] += 1


def drape(kind, x, top, z, long, wide, hold=None, near=3):
    """ivy on the nearest wall, longest in the middle"""
    hold = hold or (*MASONRY, ROCK, MOSS)
    holds = lambda c, y: [d for d in FLAT if G.get((c[0] + d[0], y, c[1] + d[1])) in hold]
    free = lambda q: q not in G and q not in KEEP
    found = [(a * a + b * b + 3 * h * h, (x + a, z + b), top - 1 - h) for a in range(-near, near + 1) for b in range(-near, near + 1) for h in range(3)
             if free((x + a, top - 1 - h, z + b)) and holds((x + a, z + b), top - 1 - h)]
    if not found:
        LOG_['no wall for ivy'] += 1
        return
    _, at, y0 = min(found)
    for i in span(at[0] - 5, at[0] + 5):
        for k in span(at[1] - 5, at[1] + 5):
            t = np.hypot(i - at[0], k - at[1]) / (wide / 2 + .3)
            if t > 1:
                continue
            run = []
            for y in range(y0, y0 - max(2, round(long * (1 - .5 * t * t) + random.uniform(-.9, .9))), -1):
                on = [SIDE[d] for d in holds((i, k), y)]
                if not free((i, y, k)) or not on:
                    break
                run.append(((i, y, k), on))
            for p, on in run:
                G[p] = f'{L}{kind}[' + ','.join(f'{s}={str(s in on).lower()}' for s in ('east', 'north', 'south', 'up', 'west')) + f',tip={str(p == run[-1][0]).lower()}]'
            LOG_['strands of ivy'] += bool(run)


def way(start, goals, wide=1.6, tight=2.2):
    """the cells of a path on the level: the shortest way that keeps off the walls, laid `wide` to either side"""
    import heapq
    level = {(x, z) for (x, y, z), v in G.items() if y == start[1] - 1 and v in FULL and all(G.get((x, y + h, z)) not in FULL for h in (1, 2))}
    lo = np.array(sorted(level)).min(0) - 1
    V = np.zeros(np.ptp(np.array(sorted(level)), 0) + 3, bool)
    V[tuple((np.array(sorted(level)) - lo).T)] = True
    room = ndimage.distance_transform_edt(V)
    path = set()
    for goal in goals:
        todo, cost, came = [(0, (start[0], start[2]))], {(start[0], start[2]): 0}, {}
        while todo:
            c, p = heapq.heappop(todo)
            if p == goal:
                break
            for a in (-1, 0, 1):
                for b in (-1, 0, 1):
                    q = (p[0] + a, p[1] + b)
                    if (a or b) and q in level:
                        n = c + np.hypot(a, b) * (1 + 4 / max(.5, room[q[0] - lo[0], q[1] - lo[1]] - tight + 1) ** 2) * (.6 if q in path else 1)
                        if n < cost.get(q, 1e9):
                            cost[q], came[q] = n, p
                            heapq.heappush(todo, (n, q))
        assert goal in cost, ('no level way to', goal)
        line = [goal]
        while line[-1] in came:
            line.append(came[line[-1]])
        soft = ndimage.uniform_filter1d(np.array(line, float), 9, axis=0, mode='nearest')
        path |= {tuple(np.round(q).astype(int).tolist()) for q in soft}
    return {q for q in level if min(np.hypot(q[0] - a, q[1] - b) for a, b in path) <= wide}


def flowers(cells, thick):
    """the garden's floor in the recording: teal grass, thick with small pink flowers"""
    for x, y, z in cells:
        p = (x, y + 1, z)
        if G.get((x, y, z)) in (MOSS, LILAC) and p not in G and p not in KEEP:
            n = np.sin(x * .55 + 1.3 * np.sin(z * .31)) + np.sin(z * .61 + 1.1 * np.sin(x * .27))
            t = thick * (1.25 if n > .5 else 1 if n > -.7 else .45)
            v = random.random()
            if v < t:
                G[p] = f"minecraft:pink_petals[facing={random.choice(list(WAY))},flower_amount={3 if random.random() < .35 else 4}]"
                LOG_['petals'] += 1
            elif v < t * 1.06:
                G[p] = 'mcslime:ss_pink_tuft'
                LOG_['pink flowers'] += 1
            elif v < t * 1.06 + .1:
                G[p] = 'mcslime:ember_teal_tuft'
                LOG_['tufts'] += 1


# --- checks ---

def reach(start, there=lambda x, z: True):
    """{feet places one can walk to from `start`}, those of them one cannot come back from: half a block up, a whole one by a jump, down any"""
    def top(x, y, z):
        v = G.get((x, y, z))
        if v is None or any(w in v for w in THROUGH):
            return 0
        return .5 if 'slab[type=bottom' in v else 1

    def onto(x, y, z):
        for h in range(int(y) + 1, int(y) - 14, -1):
            t = top(x, h, z)
            if t:
                f = h + t
                return f if f <= y + 1.01 and not any(top(x, n, z) for n in range(int(np.ceil(f)), int(np.ceil(f)) + 2)) else None
    ways, back, seen = [start], {}, {start}
    while ways:
        x, y, z = p = ways.pop()
        for a, b in FLAT:
            f = onto(x + a, y, z + b) if there(x + a, z + b) else None
            if f is None or f - y > .6 and top(x, int(np.ceil(y)) + 2, z):
                continue
            q = (x + a, f, z + b)
            back.setdefault(q, []).append(p)
            if q not in seen:
                seen.add(q)
                ways.append(q)
    home, ways = {start}, [start]
    while ways:
        for p in back.get(ways.pop(), ()):
            if p not in home:
                home.add(p)
                ways.append(p)
    return seen, seen - home


def fly(start, goal, climb=12, reach=34):
    """how many steps through the air from one floor to the other for a body of 1 x 2, never more than `climb` over where it starts (None: no way)"""
    clear = lambda p: all(q not in G or any(w in G[q] for w in THROUGH) for q in (p, add(p, (0, 1, 0))))
    seen, now, steps = {start}, [start], 0
    while now and steps < 90:
        steps += 1
        now = [q for q in {add(p, d) for p in now for d in SIX} - seen if q[1] <= start[1] + climb and max(abs(a - b) for a, b in zip(q, start)) <= reach and clear(q)]
        seen.update(now)
        if any(abs(q[0] - goal[0]) < 2 and abs(q[2] - goal[2]) < 2 and 0 <= q[1] - goal[1] < 2 for q in now):
            return steps
    return None


def stands():
    """nothing hangs in the air: plants and pots have ground, ivy a wall, and every bit of stone is joined to the rest"""
    for p, v in G.items():
        if any(w in v for w in ('tuft', 'pebbles', 'pot_')):
            assert G.get(add(p, (0, -1, 0))), ('stands on nothing', p, v)
        if 'petals' in v:
            assert G.get(add(p, (0, -1, 0))) in (MOSS, LILAC), ('petals grow on moss only', p)
        if 'ivy[' in v:
            assert any(f'{s}=true' in v and G.get((p[0] + d[0], p[1], p[2] + d[1])) in FULL for s, d in WAY.items()) or 'up=true' in v and add(p, (0, 1, 0)) in G \
                or any(f'{s}=true' in v and f'{s}=true' in G.get(add(p, (0, 1, 0)), '') and 'ivy[' in G[add(p, (0, 1, 0))] for s in WAY), ('ivy on nothing', p, v)
        if 'wisteria' in v or any(w in v for w in ('chain', 'pendant', 'hanging_lamp')):
            over = G.get(add(p, (0, 1, 0)), '')
            assert over.split('[')[0] in (*FULL, PURPLE, VIOLET) or any(w in over for w in ('wisteria', 'chain', 'hanging_lamp')), ('hangs from nothing', p, v, over)
        if 'capsule_lamp' in v:
            d = WAY[re.search(r'facing=(\w+)', v)[1]]
            assert G.get((p[0] - d[0], p[1], p[2] - d[1])) in FULL, ('no wall for a lamp', p, v)


def pieces(limit=40):
    """bits of stone that are not joined to a larger one by a side: [(cells, one of them)]; a tree's crown hangs on its trunk, and what touches it on the crown"""
    P = np.array([p for p, v in G.items() if not any(w in v for w in (*THROUGH, '_tree[', 'hanging_lamp'))])
    lo = P.min(0)
    V = np.zeros(np.ptp(P, 0) + 1, bool)
    V[tuple((P - lo).T)] = True
    part, n = ndimage.label(V)
    size = np.bincount(part[V])
    for p in P.tolist():
        if tuple(p) in CROWNED or 'crown=' in G[tuple(p)]:
            size[part[tuple(p - lo)]] = limit
    return [(int(size[k]), tuple((np.argwhere(part == k)[0] + lo).tolist())) for k in range(1, n + 1) if size[k] < limit]


def trim(states=(ROCK, MOSS, LILAC)):
    """takes away crumbs of ground: loose bits, and single blocks that stick out"""
    for _ in range(4):
        gone = [p for p in bumps(states) if p not in NEAR]
        for p in gone:
            del G[p]
        LOG_['crumbs taken away'] += len(gone)
    for n, p in pieces():
        todo = [p]
        while todo:
            q = todo.pop()
            if q in G and q not in NEAR and G[q] in states:
                del G[q]
                LOG_['crumbs taken away'] += 1
                todo += [add(q, d) for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))]


def bumps(only=FULL):
    """single whole blocks that stick out of a surface: joined to the rest by one side at most"""
    hard = {v for v in set(G.values()) if v in only or any(w in v for w in ('slab', 'stairs', 'corner'))}
    P = np.array([p for p, v in G.items() if v in hard])
    lo = P.min(0) - 1
    V = np.zeros(np.ptp(P, 0) + 3, bool)
    V[tuple((P - lo).T)] = True
    beside = sum(np.roll(V, s, a).astype(np.int8) for a in range(3) for s in (1, -1))
    return [p for p in map(tuple, (np.argwhere(V & (beside < 2)) + lo).tolist()) if G[p] in only]


# --- files ---

def crowns():
    """the leaves of the trees get the state crown, which gives them their blades; not where one of a tree's two leaf blocks has no such state yet"""
    names = {p: G[p].split('[')[0] for p in CROWNED if 'leaves' in G.get(p, '') or G.get(p) == PURPLE or 'shrub' in G.get(p, '')}
    if set(names.values()) - {COBALT} <= mod_trees.CROWNS:
        for p, v in names.items():
            if v in mod_trees.CROWNS and 'crown=' not in G[p]:
                G[p] = v + '[crown=round]'
                LOG_['leaves of round crowns'] += 1


def write(name, mechs):
    crowns()
    for p in json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'lids.json'), encoding='utf-8')).get(name, ()):     # see lids.py
        G.setdefault(tuple(p[:3]), (*p, SMOOTH)[3])
    over = [p for p in G if p[1] > 255]                          # the world ends at y 255
    for p in over:
        del G[p]
    if over:
        print('above the world, left out', len(over))
    P = np.array(list(G))
    lo = P.min(0).tolist()
    size = (np.ptp(P, 0) + 1).tolist()
    out = f'{BLD}/{name}.nbt'
    sr2_building.write_structure(np.zeros(size, np.int64), out, extra={tuple(p[i] - lo[i] for i in range(3)): v for p, v in G.items()})
    at = lambda m: {'struct': [m[i] - lo[i] for i in range(3)], 'mod': list(m)}
    data = {'building': name, 'origin_mod_y100': lo, 'size': size, 'scale': .7,
            'scale_note': '照塔 A 的 70%：x = 0.7(SR2x−1378)、y = 100+0.7(SR2y−73)、z = 20−0.7(SR2z+1059)。', **mechs}
    for m in data.get('mechs', []):
        if isinstance(m.get('at'), (list, tuple)):
            m.update(at(m.pop('at')))
    with open(f'{BLD}/{name}_mechs.json', 'w', encoding='utf-8', newline='') as f:
        f.write((json.dumps(data, ensure_ascii=False, indent=1) + '\n').replace('\n', '\r\n'))
    print(name, 'origin', lo, 'size', size, len(G), 'blocks', os.path.getsize(out), 'bytes')
    return lo, size
