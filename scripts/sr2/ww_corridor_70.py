"""The Waterworks' entry corridor and the Refuge of Bells at 70%, to sr2_bld/ww_corridor.nbt.

SR2's two cells (zoneLabStrandEntrance: cellWaterWorks_EntryCooridor, cellWaterworks_RefugeOfBells) are boxes, barrels and
quarter rounds, so their rooms are cut here from the sizes measured in the model instead of being cleaned up from voxels:
that keeps the walls flat and every vault round. Rooms are cut out in half blocks; a vault's half blocks become stairs and
slabs. The shell round them is whole blocks.

Frame: x = 0.7(sx-1378), y = 100+0.7(sy-73), z = 20-0.7(sz+1059); s = SR2's own. In order from the north door:

  hall     z 165..180  gold ring door, barrel vault        W    x -302..-286  three crates, three steps down
  neck     z 180..189                                      D    the quarter-round pool room, its pipes, five stone slimes
  cross    x -286..-281, z 189..194                        bend the ramp that winds up to y 77
  gigi     x -262..-257, z 207..236, the round nook west of it, the small pool at its south end
  bell     the Refuge of Bells, behind the unstable wall
  long     x -255..-217, four steps up, water under grates    high  x -217..-178, a water trough down each side

The mechanisms are left out of the file and listed in ww_corridor_mechs.json; --with-mechs=<file.nbt> also writes a copy
that has them (stand-ins for the ones not made yet), for photos.

Run from the root of the repo: python -I scripts/sr2/ww_corridor_70.py [--out=<.nbt>] [--with-mechs=<.nbt>]
"""
import sys, os, json, random, collections
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage
import sr2_building
import ww_gate
import ww_lining as lin
import ww_stones as stones
from pipe_lines import Laid, footing

OUT = 'src/main/resources/data/mcslime/structure/sr2_bld/ww_corridor.nbt'
LO, HI = np.array((-308, 66, 160)), np.array((-172, 106, 246))
L = 'mcslime:labyrinth_'
GATE3 = ww_gate.Gate(-255, -257, -256, 228, 77, False)      # the smaller steel gate, from Gigi's hall into the long corridor
WALL, STONE, FLOOR, STEEL, DUSK = (L + n for n in ('pale_brick', 'stone_brick', 'wine_brick', 'steel', 'dusk_brick'))
SAND, GLASS, WATER = 'mcslime:sr2_sand', 'mcslime:terrarium_glass', 'minecraft:water'
FLAT = ((1, 0), (-1, 0), (0, 1), (0, -1))
SIX = ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))
SIDE = {(1, 0): 'east', (-1, 0): 'west', (0, 1): 'south', (0, -1): 'north'}
SOUTH, WEST, NORTH, EAST = 0, 4, 8, 12                       # a lamp's or a statue's rotation: the way it looks
G, MECH, log = {}, {}, collections.Counter()
POOLS = {}                                                   # name -> its water cells
add = lambda p, d: (p[0] + d[0], p[1] + d[1], p[2] + d[2])

# --- the rooms, in half blocks ---

X, Y, Z = np.meshgrid(*[np.arange(a, b, .5) + .25 for a, b in zip(LO, HI)], indexing='ij', sparse=True)
between = lambda v, a, b: (v > a) & (v < b)
box = lambda x0, x1, y0, y1, z0, z1: between(X, x0, x1) & between(Y, y0, y1) & between(Z, z0, z1)
WINDING = np.linspace(0, 1, 400)
BEND = np.stack([-267.5 + 4 * (1 - np.cos(np.pi * WINDING)), 194 + 15 * WINDING], 1)     # the ramp's middle line


def vault(u, mid, spring, r):
    """under a round vault: u is the coordinate across it"""
    return (Y < spring) & (np.abs(u - mid) < r) | ((u - mid) ** 2 + (Y - spring) ** 2 < r * r)


def bend():
    """the ramp: cells within 2.5 of its middle line, the floor in half steps from 74 to 77"""
    x, z = X[:, 0, 0][:, None], Z[0, 0][None, :]
    d = np.full((X.shape[0], Z.shape[2]), 1e9)
    t = np.zeros_like(d)
    for (a, b), s in zip(BEND, WINDING):
        e = np.hypot(x - a, z - b)
        t = np.where(e < d, s, t)
        d = np.minimum(d, e)
    inside = (d < 2.5) & (z > 194) & (z < 209.5)
    floor = 74 + np.clip(np.ceil((t - .12) / .8 * 6), 0, 6) / 2
    return inside[:, None, :] & (Y > floor[:, None, :]) & (Y < 82)


RIBS_LONG = [(-253, -251), (-246, -244), (-237, -235), (-229, -227), (-220, -218)]
RIBS_HIGH = [(-208, -206), (-202, -200), (-195, -193), (-189, -187), (-181, -179)]
NOOK = (-263, 214, 5.0)                                       # middle and radius of the round nook beside Gigi's hall
BELL = (-281.5, 228.5, 7.5)
QUARTER = (-275, 194, 14.0)
NICHES = (79, 62, 45, 28, 11)                                 # where the five pairs of stone slimes stand on its round wall, in degrees from east


def rooms():
    R = {}
    R['hall'] = between(X, -287, -280) & between(Z, 165, 180) & (Y > 74) & vault(X, -283.5, 78, 3.5)
    neck = lambda u, mid: (Y > 74) & vault(u, mid, 76, 2.5)
    R['neck'] = between(Z, 180, 189) & neck(X, -283.5)
    R['cross'] = box(-286, -281, 74, 82, 189, 194)
    west = between(X, -302, -286) & vault(Z, 191.5, 76, 2.5)
    R['west'] = west & (Y > np.where(X < -291, 71, np.where(X < -290, 71.5, np.where(X < -289, 72.5, np.where(X < -288, 73.5, 74)))))
    R['rubble'] = box(-300, -295, 71, 75, 194, 197)
    R['east'] = between(X, -281, -275) & neck(Z, 191.5)
    r = np.hypot(X - QUARTER[0], Z - QUARTER[1])
    dome = 82 + 8 * np.sqrt(np.clip(1 - (r / QUARTER[2]) ** 2, 0, 1))
    R['quarter'] = (X > -275) & (Z < 194) & (r < QUARTER[2]) & (Y > 74) & (Y < dome)
    cx, cz = np.floor(X) + .5 - QUARTER[0], QUARTER[1] - np.floor(Z) - .5     # arched niches in its wall, cut in whole blocks
    for deg in NICHES:
        a = np.radians(deg)
        out, side = cx * np.cos(a) + cz * np.sin(a), np.abs(cx * np.sin(a) - cz * np.cos(a))
        R['quarter'] = R['quarter'] | (cx > 0) & (cz > 0) & (out > 12) & (out < 15.4) & (side < 1.8) & (Y > 74) & (np.floor(Y) + .5 < 79 + np.sqrt(np.clip(3.6 - side ** 2, 0, None)))
    R['bend'] = bend() & ~box(-272, -262, 80, 82, 194, 196)
    R['gigi'] = between(X, -262, -257) & (Y > 77) & (between(Z, 207, 213) & (Y < 82) | between(Z, 215, 233) & vault(X, -259.5, 84, 2.5))     # a wall between them, z 213..215: the way goes round through the nook
    e = np.hypot(X + 259.5, Z - 233)
    R['end'] = (Z > 233) & (e < 2.5) & (Y > 77) & (Y < 84 + np.sqrt(np.clip(6.25 - e * e, 0, None)))
    R['nook'] = (X < NOOK[0]) & (np.hypot(X - NOOK[0], Z - NOOK[1]) < NOOK[2]) & (Y > 77) & (Y < 82)
    for z in (211.5, 216.5):
        R['nook'] = R['nook'] | between(X, -263, -262) & (Y > 77) & vault(Z, z, 80, 1.5)
    d = np.hypot(X - BELL[0], Z - BELL[1])
    corner = (X > -269) & (np.abs(Z - 228.5) > 4.5) & (np.hypot(X + 269, np.abs(Z - 228.5) - 4.5) > 3)
    R['bell'] = between(Y, 77, 85) & ((X < BELL[0]) & (d < BELL[2]) | between(X, -281.5, -266) & between(Z, 221, 236) & ~corner)
    R['bell door'] = box(-266, -262, 77, 80, 227, 230)
    R['gate'] = box(-257, -255, 77, 80, 226, 230) | box(-257, -255, 80, 81, 227, 229)       # its whole cells; gate() cuts the round ones
    middle = np.abs(Z - 228) < np.where(X < -251, 3, 2)       # as wide before the gate as its round stones, as SR2 has it
    steps = lambda x0, x1, a: np.where(X < x0, a, a + .5)     # half a step in the block that ends at x1
    way = np.select([X < -251, X < -250, X < -245, X < -244, X < -243, X < -232, X < -231, X < -220, X < -219],
                    [77, 77.5, 78, 78.5, 79.5, 80, 80.5, 81, 81.5], 82)
    beside = np.select([X < -243, X < -235, X < -233, X < -223, X < -221], [81, 80, 80.5, 81, 81.5], 82)
    R['long'] = between(X, -255, -217) & (Y > np.where(middle, way, beside)) & vault(Z, 228, 85, 5)
    for a, b in RIBS_LONG:
        R['long'] = R['long'] & ~(between(X, a, b) & (Y > 85) & (np.hypot(Z - 228, Y - 85) > 4.5))
    R['high'] = between(X, -217, -178) & (Y > 82) & vault(Z, 228, 90, 6)
    for a, b in RIBS_HIGH:
        R['high'] = R['high'] & ~(between(X, a, b) & (Y > 90) & (np.hypot(Z - 228, Y - 90) > 5.5))
    return R


STAIR = {}
for half in ('bottom', 'top'):
    for (dx, dz), side in SIDE.items():
        s = np.zeros((2, 2, 2), bool)
        s[:, 0 if half == 'bottom' else 1, :] = 1
        s[(slice(None) if dx == 0 else int(dx > 0)), :, (slice(None) if dz == 0 else int(dz > 0))] = 1
        STAIR[s.tobytes()] = f'_stairs[facing={side},half={half},shape=straight,waterlogged=false]'
for half, y in (('bottom', 0), ('top', 1)):
    s = np.zeros((2, 2, 2), bool)
    s[:, y, :] = 1
    STAIR[s.tobytes()] = f'_slab[type={half},waterlogged=false]'


def shell():
    """G: whole blocks round the rooms, stairs and slabs where a vault or a step runs through a block. Gives each room's cells."""
    R = rooms()
    air = np.zeros(np.broadcast_shapes(X.shape, Y.shape, Z.shape), bool)
    cells = {}
    whole = lambda a: np.lib.stride_tricks.sliding_window_view(a, (2, 2, 2))[::2, ::2, ::2]
    for n, a in R.items():
        a = np.broadcast_to(a, air.shape)
        air |= a
        cells[n] = {tuple(p) for p in (np.argwhere(whole(a).sum((3, 4, 5)) >= 4) + LO).tolist()}
    W = ~whole(air)
    n = W.sum((3, 4, 5))
    inside = n < 8
    thick = np.sqrt((np.mgrid[-3:4, -3:4, -3:4] ** 2).sum(0))
    mass = ndimage.binary_dilation(inside, thick < 2.3)
    high = np.zeros_like(inside)
    for name in ('long', 'high'):
        for p in cells[name]:
            high[tuple(np.array(p) - LO)] = 1
    mass |= ndimage.binary_dilation(high, thick < 3.1)
    at = lambda *b: tuple(slice(int(b[2 * i] - LO[i]), int(b[2 * i + 1] - LO[i])) for i in range(3))
    mass[at(-181, -178, 80, 101, 218, 238)] = 1               # the end's own wall, with SR2's flat top
    mass[at(-217, -178, 80, 82, 216, 240)] = 1                # the slab the high hall stands on
    mass[at(-178, HI[0], LO[1], HI[1], LO[2], HI[2])] = 0
    mass[at(LO[0], HI[0], LO[1], HI[1], LO[2], 165)] = 0
    for p in np.argwhere(mass | inside):
        s, k = W[tuple(p)], n[tuple(p)]
        q = tuple(int(v) for v in p + LO)
        if not mass[tuple(p)] or k == 0:
            continue
        kind = STAIR.get(s.tobytes()) if k < 8 else ''
        if kind is None:
            kind = '' if k >= 4 else None
        if kind is not None:
            G[q] = WALL + kind
    for c in cells.values():                                  # what a room leaves of the blocks it cuts
        c -= {p for p in c if p in G and '[' not in G[p]}
    return cells


def recolour(cells):
    """floors, bands and ribs: whole courses of the grey stone, never single blocks"""
    def to(p, stone):
        if p in G and G[p].startswith(WALL):
            G[p] = stone + G[p][len(WALL):]
    room = {p: n for n, c in cells.items() for p in c}
    for p in list(G):
        up = add(p, (0, 1, 0))
        if up in room or (p in room and ('bottom' in G[p])):
            to(p, FLOOR)
    bands = {'hall': (74, 77), 'neck': (74,), 'cross': (74, 81), 'quarter': (74, 80, 81), 'gigi': (77, 83), 'end': (77, 83), 'nook': (77, 81), 'bell': (77, 84),
             'long': (84,), 'high': (82, 89), 'east': (74,), 'west': (71, 75), 'bend': (81,)}
    for (x, y, z), n in room.items():
        if y in bands.get(n, ()):
            for a, b in FLAT:
                q = (x + a, y, z + b)
                if q not in room:
                    to(q, STEEL if (n, y) in (('long', 84), ('gigi', 83)) and '[' not in G.get(q, '[') else STONE)   # SR2's dark trim at the foot of the vault
    for ribs, spring, name in ((RIBS_LONG, 85, 'long'), (RIBS_HIGH, 90, 'high')):
        near = {q for p in cells[name] if p[1] >= spring - 1 for q in (add(p, d) for d in (*SIX, (0, 1, 1), (0, 1, -1), (0, 0, 0)))}
        for p in near:
            if any(a <= p[0] < b for a, b in ribs):
                to(p, STONE)
    for (x, y, z) in list(G):                                 # the frames of the doorways
        if (x in (-266, -263) and 226 <= z <= 230 and 77 <= y <= 80) \
                or (z in (180, 188) and -287 <= x <= -281 and 74 <= y <= 79) or (x == -276 and 188 <= z <= 194 and 74 <= y <= 79) \
                or (x == -263 and 209 <= z <= 218 and 77 <= y <= 81) or (x in (-181, -179) and 82 <= y < 98) or (z == 194 and -271 <= x <= -264 and 74 <= y <= 81):
            to((x, y, z), STONE)


def arches():
    """A frame of posts and a flat head at both ends of the neck and of the short way east: 3 wide, 4 high"""
    for z in (180, 188):
        for y in range(74, 79):
            for x in (-286, -282):
                G[x, y, z] = STONE
        for x in range(-285, -282):
            G[x, 78, z] = STONE
    for x in (-281, -276):
        for y in range(74, 79):
            for z in (189, 193):
                G[x, y, z] = STONE
        for z in range(190, 193):
            G[x, 78, z] = STONE


CUT, ROUNDS = {}, GATE3.rounds(90 / 4)


def open_(p):
    """what is open about the gate: its opening, the hall before it, the corridor behind it"""
    x, y, u = p[..., 0], p[..., 1] - GATE3.floor, np.abs(p[..., 2] - GATE3.z)
    spring = GATE3.spring / 16
    way = np.where(y < spring, u, np.hypot(u, y - spring)) < GATE3.r / 16
    return (y > 0) & np.where(x < GATE3.back, (x > -262) & (u < 5), np.where(x > GATE3.wall, u < 3, way))


def gate():
    """the round opening and what stands round it: linings where a cell is cut, or holds a piece"""
    import ww_lower_c_70 as low                               # that one builds on this file
    v = np.linspace(.001, .999, 17)
    grid = np.stack(np.meshgrid(v, v, v, indexing='ij'), -1).reshape(-1, 3)
    for c in [(x, y, z) for x in (-257, -256) for y in range(77, 84) for z in range(223, 233)]:
        near = np.array(c) + grid
        o = open_(near)
        if o.all():
            assert c not in G, c
        elif o.any() or open_((near - (0, GATE3.floor + GATE3.spring / 16, GATE3.z)) * (1, .96, .96) + (0, GATE3.floor + GATE3.spring / 16, GATE3.z)).any():
            G.pop(c, None)
            CUT[c] = 'stone'
    for c in GATE3.front_cells():
        assert c not in G, (c, G[c])
        CUT.setdefault(c, 'leg')
    INSIDE.difference_update(CUT)
    L_ = lin.Lining(set(CUT))
    L_.loose = .3
    for o in ROUNDS:
        L_.pieces(o)
    back = next(o for o in ROUNDS if o.name == 'gate back')
    L_.frame(back, GATE3.back, -1)
    low.legs(L_, back, GATE3.back, -1, GATE3.floor)
    GATE3.surround(L_)
    assert not L_.lost, L_.lost
    bits = lin.solid_bits(CUT, open_)
    for c in sorted(CUT):
        G[c] = lin.part(L_.els[c], bits[c] | GATE3.bits(c), 'stone')


BELL_WINDOWS = [(221, 1), (236, -1)]                           # z of the wall's face, the way it looks
WINDOW_X, WINDOW_Y = (-281, -271), (77, 85)
BEHIND = set()                                                  # the windows' cells: a whole face to the room


def bell_windows():
    """SR2's two swirl windows in the bell room, in its grey steel (labyWater_gate, envTechLabMetalTrim01): a quarter of a disc hangs from the upper west corner,
    stone between its bands, glass inside and beside it. In the wall, whose face stays whole for what hangs on it"""
    import ww_lower_c_70 as low
    (x0, x1), (y0, y1) = WINDOW_X, WINDOW_Y
    cut = {(x, y, z if way < 0 else z - 1): way for z, way in BELL_WINDOWS for x in range(x0, x1) for y in range(y0, y1)}
    for x, y, z in cut:
        assert (x, y, z) in G and (x, y, z - cut[x, y, z]) in G, ('no wall for a window', (x, y, z))
        del G[x, y, z], G[x, y, z - cut[x, y, z]]
    BEHIND.update(cut)
    L_ = lin.Lining(set(cut))
    w, look, big, mid, small = np.array((1., 0, 0)), {'metal': 'grey', 'both': True}, 7.3, 4.9, 3.1
    for z, way in BELL_WINDOWS:
        n, a = np.array((0., 0, way)), np.array((x0, y1, z), float)
        for r in (big, mid):
            low.arc(L_, a, w, n, r, 7, 8, -2, 270, 360, **look)
        low.arc(L_, a, w, n, small, 7, 8, -2, 270, 360, **look)
        for i in range(5):                                    # the wave between the two outer bands
            deg = 270 + 90 * (i + .5) / 5
            out = np.array((np.cos(np.radians(deg)), np.sin(np.radians(deg)), 0))
            low.arc(L_, a + out * (big - .2 if i % 2 else mid + .2), w, n, .75, 4, 4, -4, deg + (90 if i % 2 else -90), deg + (270 if i % 2 else 90), **look)
        for y in (y0 + .1875, y1 - .1875):
            low.bar(L_, (x0, y, z), (x1, y, z), n, 6, 12, 0, **look)
        away = lambda u, v: np.hypot(u, y1 - y0 - v)
        low.fill(L_, (x0, y0, z), w, x1 - x0, y1 - y0, n, -6, lambda *q: low.GLAZED, lambda u, v: (away(u, v) < small) | (away(u, v) > big))
        low.fill(L_, (x0, y0, z), w, x1 - x0, y1 - y0, n, -6, lambda *q: {'uv': lin.PLAIN['pale'](*q), 'texture': '#pale@100'}, lambda u, v: (away(u, v) >= small) & (away(u, v) <= big))
    assert not L_.lost, L_.lost
    for c, way in cut.items():                                # solid from the face to behind the glass
        G[c] = lin.part(L_.els[c], sum(1 << j for j in range(64) if (j // 16 >= 2) == (way > 0)), 'glass')


def seen(o):
    """as in ww_lower_c_70.py, with the open space here"""
    import ww_lower_c_70 as low
    saved = low.open_, low.ENDS
    low.open_, low.ENDS = open_, lambda *p: False
    try:
        return low.seen(o)
    finally:
        low.open_, low.ENDS = saved


# --- water: every pool lies level with the floor round it, one block deep ---

def pool(name, cells, y, floor=FLOOR):
    cells = {(x, y, z) for x, z in cells}
    for p in cells:
        assert p in G and full(p), ('no floor to sink a pool in', name, p, G.get(p))
        G[p] = WATER
        G[add(p, (0, -1, 0))] = floor
    POOLS[name] = cells
    return cells


def full(p):
    b = G.get(p)
    return b is not None and (p in BEHIND or b == L + 'coral_block' or not any(w in b for w in ('_stairs', '_slab', 'water', 'lamp', 'coral', 'ivy', 'kelp', 'pot_', 'nest', 'statue', 'grass', 'anemone', 'pipe', 'chain', 'corner', 'ring_d', 'brass_band')))


def bank(x, z):
    """dry floor in the quarter-round room: SR2's 10 x 8 corner, its own corner rounded"""
    a, b = x + .5 + 275, 194 - z - .5
    return a < 10 and b < 8 and (a < 6 or b < 4 or np.hypot(a - 6, b - 4) < 4)


def water(cells):
    pool('四分之一圓間水池', {(x, z) for x, y, z in cells['quarter'] if y == 74 and not bank(x, z)}, 73, SAND)
    pool('Gigi 前室水池', {(x, z) for x, y, z in cells['end'] | cells['gigi'] if y == 77 and z >= 232 and (x, z) != (-260, 233)}, 76, SAND)
    G[-260, 76, 233] = STONE                                  # the foot of Gigi's projector
    disc = lambda r0, r1: {(x, z) for x in range(-290, -273) for z in range(220, 238) if r0 <= np.hypot(x + .5 - BELL[0], z + .5 - BELL[1]) < r1}
    spoke = lambda x, z: abs(x + 282) <= 1 or abs(z - 228) <= 1
    pool('鐘房圓池', {c for c in disc(3.6, 6.6) if not spoke(*c)}, 76)
    for x, z in disc(0, 3.6):
        G[x, 76, z] = FLOOR
    for x, z in disc(3.6, 6.6):                               # four ways over the ring of water
        if spoke(x, z):
            G[x, 76, z] = STONE
    for x, z in disc(6.6, 7.5):
        if full((x, 76, z)):
            G[x, 76, z] = STONE
    for n, x0, x1, y in (('長廊水溝（西段）', -241, -236, 78), ('長廊水溝（中段）', -229, -224, 79)):
        c = {(x, z) for x in range(x0, x1) for z in (224, 225, 230, 231)}
        pool(n, c, y)
        for x, z in c:                                        # SR2's bronze grates lie over the water, level with the floor
            G[x, y + 1, z] = L + 'sky_copper_grate'
        for x in range(x0 - 1, x1 + 1):
            for z in (223, 226, 229, 232):
                G[x, y + 1, z] = STONE
        for x in (x0 - 1, x1):
            for z in (224, 225, 230, 231):
                G[x, y + 1, z] = STONE
    stands = [x for a, b in RIBS_HIGH for x in range(a, b)]
    for side, rows, rim in (('北', (222, 223), 224), ('南', (232, 233), 231)):
        c = {(x, z) for x in range(-216, -182) for z in rows if not (x in stands and z in (222, 233))}
        pool(f'長廊水溝（東段{side}）', c, 81)
        for x in range(-217, -181):
            G[x, 81, rim] = STONE
        for z in rows:
            for x in (-217, -182):
                G[x, 81, z] = STONE
        for x in stands:
            if x < -182:
                G[x, 81, rows[0] if side == '北' else rows[1]] = STONE


# --- pipes ---

def pipes():
    s = Laid()
    s.seat((-272, 74, 188), '+y')                             # 1 up from the floor and into the west wall
    s.straight((-272, 75, 188), (-272, 80, 188), (78,))
    s.piece('elbow', (-272, 81, 188), '+y', '-x')
    s.seat((-275, 83, 188), '+x')
    s.seat((-275, 86, 190), '+x')                             # 2 round the corner under the vault
    s.straight((-274, 86, 190), (-272, 86, 190), (-273,))
    s.piece('elbow', (-271, 86, 190), '+x', '+z')
    s.seat((-269, 86, 193), '-z')
    s.seat((-269, 83, 182), '+z')                             # 3 across the room
    s.straight((-269, 83, 183), (-269, 83, 192), (187,))
    s.seat((-269, 83, 193), '-z')
    s.seat((-264, 83, 193), '-z')                             # 4 the open one, whose water falls into the pool
    s.straight((-264, 83, 192), (-264, 83, 191), (192,))
    s.piece('round_grate', (-264, 83, 190), '-z')
    for joint in s.joints:
        for r, into, before in footing(joint, 1):
            if G.get(into[0]) is None or not full(into[0]):
                G[into[0]] = WALL
                log['seat bedded'] += 1
    for p, v in s.items():
        G[p] = v
    for y in range(75, 81):
        G.pop((-272, y, 188), None)
    return s


# --- round pillars of two by two quarter rounds, a square foot and head (stand-in for SR2's labyrinthPillar01 and 02) ---

def pillar(x, z, y0, y1, keep=((0, 0), (1, 0), (0, 1), (1, 1))):
    """x, z: the low corner of its 2 x 2; keep: the quarters that stand clear of the wall"""
    corner = {(0, 0): 'west', (1, 0): 'north', (1, 1): 'east', (0, 1): 'south'}      # the round lies between it and the side clockwise of it
    for a, b in keep:
        for y in range(y0, y1):
            G[x + a, y, z + b] = STONE if y in (y0, y1 - 1) else f'{L}sky_round_corner[facing={corner[a, b]}]'
    log['pillars'] += 1


def pillars():
    for x in (-283, -271):
        pillar(x, 220, 77, 85, ((0, 1), (1, 1)))
        pillar(x, 235, 77, 85, ((0, 0), (1, 0)))
    for z in (225, 230):
        pillar(-267, z, 77, 85, ((0, 0), (0, 1)))
    for z in (223, 231):
        pillar(-253, z, 81, 85)
    for a, b in RIBS_HIGH[:3]:
        pillar(a, 221, 82, 90, ((0, 1), (1, 1)))
        pillar(a, 233, 82, 90, ((0, 0), (1, 0)))
    pillar(-189, 221, 82, 90, ((0, 1), (1, 1)))
    pillar(-189, 233, 82, 90, ((0, 0), (1, 0)))
    pillar(-181, 221, 82, 90, ((0, 1), (1, 1)))
    pillar(-181, 233, 82, 90, ((0, 0), (1, 0)))


# --- round bronze frames ---

RING_WIDTH = (0, 0, 4, 4, 5, 6, 7, 8, 8, 9, 0, 10, 0, 11, 0, 12, 0, 14)       # BrassRingMath.RING_WIDTH


def ring(d, middle, facing, rows=0, skip=(), legs=0):
    """one of the mod's round brass frames, labyrinth_brass_ring_d<d> (d odd), its back against what is behind it; its cells run row by row from the
    bottom left as one looks at it (LabyrinthBrassRingBlock.cells). rows: leave out those below; a cell that something else fills is left out;
    legs: straight bands below it"""
    w, i, m = RING_WIDTH[d], 0, d // 2
    dx, dz = next((k for k, v in SIDE.items() if v == facing), (0, 0))
    dy = {'up': 1, 'down': -1}.get(facing, 0)
    x, y, z = middle
    at = lambda cx, cy: (x + m - cx, y, z + dy * (cy - m)) if dy else (x + dz * (cx - m), y - m + cy, z - dx * (cx - m))
    for cy in range(d):
        for cx in range(d):
            g = [((2 * (cx * 16 + u) + 1 - 16 * d) ** 2 + (2 * (cy * 16 + v) + 1 - 16 * d) ** 2) for u in range(16) for v in range(16)]
            if any((2 * (8 * d - w)) ** 2 <= q < (16 * d) ** 2 for q in g):
                p = at(cx, cy)
                if cy >= rows and p not in skip:
                    if p in G:
                        log[f'ring d{d} cells under something'] += 1
                    else:
                        G[p] = f'{L}brass_ring_d{d}[cell={i},facing={facing}]'
                        log[f'ring d{d} cells'] += 1
                        if add(p, (-dx, -dy, -dz)) not in G:
                            log[f'ring d{d} cells with nothing behind'] += 1
                i += 1
    for k in range(1, legs + 1):
        for cx, turn in ((0, 1), (d - 1, 3)):
            p = at(cx, rows - k)
            assert p not in G, ('leg', p, G.get(p))
            G[p] = f'{L}brass_band[facing={facing},shape=straight,turn={turn},width={w}]'


# --- the bell room's glass and ceiling ---

def bell_room(cells):
    edge = {(x + a, z + b) for x, y, z in cells['bell'] if y == 80 for a in (-1, 0, 1) for b in (-1, 0, 1)} - {(x, z) for x, y, z in cells['bell']}
    for x, z in edge:                                         # SR2's half round of glass, one block thick, between two stone rims
        if x < -282:
            for y in range(77, 85):
                G[x, y, z] = GLASS
    for p in [p for p in G if p[0] < -283 and 77 <= p[1] < 85 and p[2] > 217 and p[::2] not in edge and np.hypot(p[0] + .5 - BELL[0], p[2] + .5 - BELL[1]) > 7.5]:
        del G[p]
    for x in range(-289, -274):                               # the round window in the ceiling: teal glass, light behind
        for z in range(221, 236):
            r = np.hypot(x + .5 - BELL[0], z + .5 - BELL[1])
            if r < 5.6:
                G[x, 85, z] = GLASS
                G[x, 86, z] = 'minecraft:sea_lantern' if r < 4.6 else WALL
                G[x, 87, z] = WALL
    for k in range(-5, 6):                                    # its cross: bands under the glass
        for p, turn in (((-282 + k, 84, 228), 0), ((-282, 84, 228 + k), 1)):
            if p not in G:
                G[p] = f'{L}brass_band[facing=down,shape=straight,turn={turn},width=14]'
    ring(13, (-282, 84, 228), 'down')                         # the copper ring round it


def fountain(z, inward):
    """SR2's slime fountain against the wall: a back plate with a stone slime's face, a half-round basin before it"""
    pale = DUSK
    for x in range(-276, -271):
        for y in range(77, 80 if x in (-276, -272) else 81):
            G[x, y, z] = pale
    G[-276, 80, z] = f'{pale}_stairs[facing=east,half=bottom,shape=straight,waterlogged=false]'
    G[-272, 80, z] = f'{pale}_stairs[facing=west,half=bottom,shape=straight,waterlogged=false]'
    b = z + inward
    G[-274, 79, z] = statue('smiling', SOUTH if inward > 0 else NORTH, 'wall', 1.3)
    for x in (-277, -271):
        G[x, 77, b] = pale
    cells = {(x, 77, b) for x in range(-276, -271)}
    for p in cells:
        G[p] = WATER
    for x in range(-276, -271):
        G[x, 77, b + inward] = pale
    for x, side in ((-277, ('west', 'south')), (-271, ('south', 'east'))):
        f = {(-277, 1): 'south', (-271, 1): 'east', (-277, -1): 'west', (-271, -1): 'north'}[x, inward]
        G[x, 77, b + inward] = f'{L}sky_round_corner[facing={f}]'
    POOLS['鐘房史萊姆噴泉（' + ('北' if inward > 0 else '南') + '）'] = cells


def statue(face, rotation, pose, scale, tilt=0):
    return f'mcslime:ruin_slime_statue_{face}[pose={pose},rotation={rotation}]{{id:mcslime:ruin_slime_statue,Scale:{scale}' + (f',Tilt:{tilt}' if tilt else '') + '}'


# --- lamps, furniture, plants ---

def lamp(kind, x, y, z, rotation, cells):
    for n in range(cells):
        p = (x, y + n, z)
        assert p not in G, (kind, p, G.get(p))
        G[p] = f'{L}{kind}[part={n},rotation={rotation}]'
    log[kind] += 1


def hang(x, z, y, rotation=0):
    """a hanging lamp whose crystal is at y, on a chain from whatever is above"""
    lamp('hanging_lamp', x, y, z, rotation, 2)
    top = y + 2
    while (x, top, z) not in G:
        top += 1
        assert top < HI[1], ('nothing to hang from', x, z)
    piece = 'cap'
    for h in range(top - 1, y + 1, -1):
        G[x, h, z] = f'{L}lamp_chain[piece={piece}]'
        piece = 'joint' if piece == 'rod' else 'rod'


def capsule(x, y, z, side):
    d = next(k for k, v in SIDE.items() if v == side)
    assert (x, y, z) not in G and full((x - d[0], y, z - d[1])), ('capsule lamp', (x, y, z), G.get((x, y, z)), G.get((x - d[0], y, z - d[1])))
    G[x, y, z] = f'{L}capsule_lamp[facing={side}]'
    log['wall lamps'] += 1


def lamps():
    for x in (-287, -281):                                    # the north hall
        for z in (170, 176):
            capsule(x, 77, z, 'east' if x == -287 else 'west')
    capsule(-284, 79, 179, 'north')
    for x, z in ((-285, 190), (-283, 192), (-282, 190)):      # the cluster over the cross
        hang(x, z, 78)
    capsule(-286, 76, 184, 'east')
    capsule(-302, 75, 191, 'east')
    capsule(-294, 75, 189, 'south')
    capsule(-275, 79, 191, 'east')
    for deg in (70, 53, 37, 20):                              # the quarter-round room: one between every two stone slimes
        x, z = (int(np.floor(v)) for v in (QUARTER[0] + 13.3 * np.cos(np.radians(deg)), QUARTER[1] - 13.3 * np.sin(np.radians(deg))))
        side = next((n for d, n in SIDE.items() if (x, 79, z) not in G and full((x - d[0], 79, z - d[1]))), None)
        if side:
            capsule(x, 79, z, side)
    hang(-265, 188, 80)
    capsule(-275, 78, 183, 'east')
    capsule(-263, 78, 193, 'north')
    for x, z in ((-267, 197), (-263, 202)):                   # the ramp
        hang(x, z, 78)
    for z in (216, 224, 233):                                 # Gigi's hall
        hang(-260, z, 82)
    capsule(-268, 79, 213, 'east')
    capsule(-260, 80, 212, 'north')                           # on the wall across the hall, and on the nook's side of it
    capsule(-264, 80, 214, 'west')
    for a, _ in RIBS_LONG[1:]:
        for z, side in ((223, 'south'), (232, 'north')):
            capsule(a, 83, z, side)
    capsule(-255, 83, 228, 'east')
    for x in (-249, -241, -232, -224):                        # round lamps along the top of the vault
        assert (x, 89, 228) not in G and full((x, 90, 228)), x
        G[x, 89, 228] = L + 'ceiling_lamp[rotation=0]'
        log['ceiling lamps'] += 1
    for x in (-215, -204, -197):
        capsule(x, 85, 222, 'south')
        capsule(x, 85, 233, 'north')
    for x in (-211, -198, -185):
        for z in (224, 231):
            hang(x, z, 87)
    lamp('niche_lamp', -280, 77, 221, SOUTH, 3)                # the bell room: SR2's standing lamps beside the west pillars
    lamp('niche_lamp', -280, 77, 235, NORTH, 3)
    for z in (224, 232):
        hang(-275, z, 81)
    for z in (225, 231):                                      # beside the unstable wall
        hang(-269, z, 80)
    capsule(-258, 80, 209, 'west')                            # where the ramp comes out in Gigi's hall


def nearest(q, ok, r=3):
    c0 = [int(v // 1) for v in q]
    return min((c for c in ((c0[0] + i, c0[1] + h, c0[2] + j) for i in range(-r, r + 1) for j in range(-r, r + 1) for h in range(-2, 3)) if ok(c)),
               key=lambda c: (c[0] + .5 - q[0]) ** 2 + (c[2] + .5 - q[2]) ** 2 + (c[1] - q[1]) ** 2, default=None)


def free(c):
    return G.get(c) is None and G.get(add(c, (0, 1, 0))) is None and full(add(c, (0, -1, 0))) and c in INSIDE and c not in KEEP


INSIDE, KEEP = set(), set()


def put(q, block, r=2, ok=None, note='plants'):
    c = nearest(q, ok or free, r)
    if c:
        G[c] = block
        log[note] += 1
    else:
        log['no room: ' + note] += 1
    return c


def ivy(x, y, z, side, lengths):
    """side: where the wall is; a clump as wide as lengths, hanging from y"""
    d = next(k for k, v in SIDE.items() if v == side)
    along = (abs(d[1]), abs(d[0]))
    for i, n in enumerate(lengths):
        i -= len(lengths) // 2
        run = []
        for h in range(n):
            p = (x + along[0] * i, y - h, z + along[1] * i)
            if p in G or not full((p[0] + d[0], p[1], p[2] + d[1])):
                break
            run.append(p)
        for p in run:
            G[p] = f'{L}ivy[' + ','.join(f'{s}={"true" if s == side else "false"}' for s in ('east', 'north', 'south', 'west')) + f',tip={"true" if p == run[-1] else "false"},up=false]'
        log['ivy'] += len(run)


def kelp(x, z, y, n):
    """hanging seaweed, its top at y"""
    if not full((x, y + 1, z)):
        log['no room: kelp'] += 1
        return
    for h in range(n):
        p = (x, y - h, z)
        if p in G:
            break
        G[p] = f'{L}hanging_kelp[tip={"true" if h == n - 1 else "false"}]'
        log['kelp'] += 1


def reef(x, y, z, heights=(1,)):
    """a clump of coral: tubes of coral block side by side along x, coral on the tops, fans and anemones at their foot"""
    c = nearest((x, y, z), free, 2)
    if not c:
        log['no room: reef'] += 1
        return
    x, y, z = c
    for a, n in enumerate(heights):
        q = (x + a, y, z)
        if free(q):
            for h in range(n):
                G[x + a, y + h, z] = L + 'coral_block'
            G[x + a, y + n, z] = f'{L}coral[waterlogged=false]'
    for a, b in ((-1, 0), (0, 1), (0, -1), (1, 1), (len(heights), 0)):
        q = (x + a, y, z + b)
        if free(q) and random.random() < .7:
            G[q] = L + random.choice(('coral_fan', 'anemone', 'coral')) + '[waterlogged=false]'
    log['reefs'] += 1


def furniture():
    crate = STEEL                                             # stand-in for SR2's blue crate
    for x, y, z in ((-293, 71, 191), (-296, 71, 191), (-299, 71, 191), (-274, 74, 186), (-261, 77, 215)):
        assert (x, y, z) not in G, (x, y, z)
        G[x, y, z] = crate
        log['crates'] += 1
    for z, d in ((212, -1), (215, 1)):                        # rounded plinths with a pot on them, either side of the wall across Gigi's hall
        G[-258, 77, z] = STONE
        G[-259, 77, z] = G[-258, 77, z + d] = STONE + '_slab[type=bottom,waterlogged=false]'
    G[-258, 78, 212] = L + 'pot_tall[plant=pink]'
    G[-258, 78, 215] = L + 'pot_round[plant=blue]'
    G[-262, 77, 231] = 'minecraft:barrel[facing=up,open=false]'                      # stand-in for Gigi's cart
    G[-262, 78, 231] = L + 'pot_low[plant=none]'
    for i in range(4):                                        # SR2's sea nests in the east corners
        for z in (222, 233):
            p = (-269 + i % 2, 77, z + i // 2)
            assert p not in G, ('nest', p, G.get(p))
            G[p] = f'mcslime:chicken_nest[part={i},style=seaweed]'
    mid = lambda deg, r: (QUARTER[0] + r * np.cos(np.radians(deg)), QUARTER[1] - r * np.sin(np.radians(deg)))
    faces = ('smiling', 'smiling', 'startled', 'smiling', 'laughing')
    for look, (deg, face) in enumerate(zip(NICHES, faces)):        # five pairs of stone slimes on the round wall, the small one on the big one, on a plinth out of the water
        x, z = (int(np.floor(v)) for v in mid(deg, 14))
        G[x, 73, z] = STONE
        POOLS['四分之一圓間水池'].discard((x, 73, z))
        G[x, 74, z] = statue(face, look, 'floor', 3.7)
        G[x, 75, z] = G[x, 76, z] = f'{STONE}_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]'     # a post inside the big one carries the small one
        G[x, 77, z] = statue('smiling', look, 'floor', 3.0)
        log['stone slimes'] += 2


def rubble():
    """the broken wall south of the west way, heaped with fallen stone"""
    heap = {(-300, 0): 4, (-299, 0): 2, (-298, 0): 1, (-297, 0): 1, (-296, 0): 2, (-300, 1): 4, (-299, 1): 3, (-298, 1): 2, (-297, 1): 2, (-296, 1): 3,
            (-300, 2): 4, (-299, 2): 4, (-298, 2): 3, (-297, 2): 3, (-296, 2): 4}
    for (x, d), h in heap.items():
        for y in range(71, 71 + h):
            G[x, y, 194 + d] = STONE if (x + d) % 3 else L + 'cream_brick'
        if h < 4 and d < 2:
            G[x, 71 + h, 194 + d] = STONE + '_slab[type=bottom,waterlogged=false]'


def sand(x, z, r, y, k=1.0):
    """a drift of sand let into the floor"""
    for a in range(int(x - r) - 1, int(x + r) + 2):
        for b in range(int(z - r) - 1, int(z + r) + 2):
            wave = .5 * np.sin(1.7 * a + b) + .4 * np.cos(1.3 * b - a)
            p = (a, y - 1, b)
            if np.hypot((a + .5 - x) / k, b + .5 - z) < r + wave and G.get(p) == FLOOR and add(p, (0, 1, 0)) in INSIDE:
                G[p] = SAND
                log['sand'] += 1


def plants():
    for a in ((-283.5, 170, 3, 74, .8), (-284, 184, 1.8, 74), (-269, 189, 2.4, 74), (-279, 191.5, 1.6, 74), (-266, 214, 2.6, 77), (-266, 197, 1.6, 74), (-299, 191.5, 2.4, 71), (-294.5, 191.5, 1.9, 71, 1.3),
              (-270, 234, 2.4, 77), (-284.6, 234.4, 1.8, 77, 1.5), (-284.6, 222.6, 1.8, 77, 1.5), (-271, 224.8, 2.2, 77, 1.3), (-258.8, 219, 2.4, 77), (-248, 228, 1.7, 78, 1.6)):
        sand(*a)
    pots = [((-280.6, 74, 178.4), 'tall', 'none'), ((-286.4, 74, 178.4), 'round', 'pink'), ((-267, 77, 211.4), 'tall', 'blue'), ((-266.5, 77, 217), 'round', 'none'),
            ((-301.5, 71, 190), 'low', 'dream'), ((-257.6, 77, 209.6), 'low', 'dream'), ((-283.6, 77, 223), 'round', 'none'),
            ((-284.6, 77, 222.6), 'tall', 'blue'), ((-284.2, 77, 234.2), 'low', 'pink'), ((-267.5, 77, 225.6), 'low', 'blue'), ((-267.5, 77, 231.6), 'round', 'dream'),
            ((-254.5, 81, 225.5), 'low', 'none'), ((-254.5, 81, 230.5), 'round', 'pink')]
    for q, shape, plant in pots:
        put(q, f'{L}pot_{shape}[plant={plant}]', 2, note='pots')
    for x, y, z, heights in ((-246.5, 81, 223.5, (3, 2, 2, 1)), (-246.5, 81, 232.5, (3, 2, 2, 1)), (-249, 81, 224.4, (1,)), (-249.5, 81, 231.6, (1,)), (-233.5, 81, 223.5, (1,)), (-222.5, 82, 232.5, (1,)),
                         (-273.6, 74, 193.4, (1,)), (-278.5, 77, 234.6, (1,))):
        reef(x, y, z, heights)
    grass = [(-287, 74, 167), (-281, 74, 172), (-286, 74, 186), (-282, 74, 182), (-274.6, 74, 189.4), (-266, 74, 192.6), (-266, 74, 188.5), (-268.8, 74, 195.6), (-264.6, 75, 200), (-262, 76, 205),
             (-267.4, 77, 214), (-265, 77, 210), (-261.6, 77, 226), (-257.6, 77, 219), (-257.6, 77, 223), (-261.6, 77, 214), (-301.5, 71, 193.4), (-291.6, 71, 193.4), (-287, 77, 224.5),
             (-287, 77, 232.6), (-271.5, 77, 222), (-278.6, 77, 221.4), (-278, 77, 235.4), (-266.6, 77, 224.4), (-252, 81, 225.4), (-246.5, 81, 223.4), (-247, 81, 232.5), (-233, 80, 232.6),
             (-242, 80, 223.4), (-230.6, 81, 223.4), (-223, 81, 223.4), (-230.6, 81, 232.6), (-241.8, 80, 232.6)]
    for i, q in enumerate(grass):
        put(q, L + ('broad_grass' if i % 3 else 'bud_grass'), 2, note='seaweed')
    yellow = [(-255, 77, 226.4), (-249.6, 78, 226.3), (-249.6, 78, 229.6), (-243.4, 80, 226), (-231.4, 81, 225.6), (-231.4, 81, 230.4), (-219.4, 82, 225.6), (-219.4, 82, 230.4),
              (-285.4, 77, 222.8), (-285.4, 77, 234.2), (-277.6, 77, 222.4)]
    for q in yellow:                                          # stand-in for SR2's glowing yellow finger corals: a coral, an unseen light over it
        c = put(q, L + 'coral[waterlogged=false]', 2, note='finger corals')
        if c:
            G[add(c, (0, 1, 0))] = 'minecraft:light[level=12,waterlogged=false]'
    for x in (-215, -198):                                    # the high hall: tall red branch corals in the troughs, against the wall
        for z in (222, 233):
            for a, n in ((0, 3), (1, 2)):
                for h in range(n):
                    G[x + a, 81 + h, z] = L + 'coral_block'
                G[x + a, 81 + n, z] = L + 'coral[waterlogged=false]'
                for c in POOLS.values():
                    c.discard((x + a, 81, z))
    for x in (-210, -204, -192):                              # and clumps of yellow finger coral, half in the water and half on its edge
        for z, edge in ((223, 224), (232, 231)):
            for a in (0, 1):
                put((x + a, 81, z), L + 'coral[waterlogged=true]', 0, lambda c: G.get(c) == WATER, 'finger corals')
                put((x + a, 82, edge), L + 'coral[waterlogged=false]', 0, note='finger corals')
            G[x, 83, edge] = 'minecraft:light[level=11,waterlogged=false]'
    for i, x in enumerate((-216, -212, -206, -200, -196, -190, -186)):
        for z in (224, 231):
            put((x, 82, z), L + ('broad_grass' if i % 2 else 'bud_grass'), 1, note='seaweed')
    wet = lambda c: G.get(c) == WATER and any(c in p for n, p in POOLS.items() if '圓間' in n or '東段' in n or '前室' in n) and G.get(add(c, (0, 1, 0))) is None
    for x, y, z in ((-262, 73, 192.6), (-264, 73, 184.5), (-271, 73, 182), (-267.5, 73, 184), (-261, 73, 189), (-274, 73, 184), (-261.6, 76, 233.6), (-258, 76, 234),
                    (-214.5, 81, 222.5), (-210, 81, 223.4), (-204, 81, 222.6), (-198, 81, 223.4), (-191, 81, 222.6), (-185, 81, 223.4), (-214, 81, 233.4), (-209, 81, 232.6), (-203, 81, 233.4), (-197.6, 81, 232.6), (-191, 81, 233.4), (-184.6, 81, 232.6)):
        put((x + .1, y, z), L + random.choice(('coral', 'coral_fan', 'anemone')) + '[waterlogged=true]', 1, wet, 'corals in water')
    ivy(-275, 79, 185, 'west', (3, 5, 4, 2))
    ivy(-272, 80, 193, 'south', (2, 4, 3))
    ivy(-287, 77, 172, 'west', (2, 3, 2))
    ivy(-281, 77, 167, 'east', (2, 3, 1))
    ivy(-257, 82, 217, 'east', (3, 4, 5, 2))
    ivy(-262, 82, 223, 'west', (2, 4, 3))
    ivy(-267, 83, 229, 'east', (2, 3, 2))
    ivy(-278, 84, 221, 'north', (3, 4, 2))
    ivy(-274, 84, 235, 'south', (2, 3, 2))
    ivy(-240, 83, 223, 'north', (2, 3, 2))
    ivy(-232, 83, 232, 'south', (1, 2, 1))
    ivy(-213, 88, 222, 'north', (3, 5, 4, 2))
    ivy(-204, 88, 233, 'south', (2, 4, 5, 3))
    ivy(-198, 88, 222, 'north', (2, 4, 2))
    ivy(-262, 82, 234, 'west', (3, 5, 2))
    ivy(-258, 82, 234, 'east', (4, 6, 3))
    for x, z, y, n in ((-265, 212, 81, 2), (-266, 216, 81, 3), (-261, 208, 81, 2), (-285, 221, 84, 2), (-285, 235, 84, 3), (-268, 226, 84, 3), (-268, 231, 84, 2), (-265, 197, 81, 2), (-259, 206, 81, 2)):
        kelp(x, z, y, n)


# --- the mechanisms: written down in ww_corridor_mechs.json, built only in the photo copy ---

# two deep, as every unstable wall on the map (13..64 cells): the second one is on the bell room's side, the corridor's face stays
WALL_1 = [(x, y, z) for x in (-265, -264) for y in range(77, 80) for z in range(227, 230)]


def mechanisms():
    for p in WALL_1:
        MECH[p] = 'mcslime:unstable_wall'
    MECH.update(GATE3.parts())
    MECH[-282, 77, 228] = 'mcslime:harmonizer_blue[active=false,facing=east]'           # stand-in: the great bell (3.15 x 6.16 x 3.15, y 78.3..84.5) is not made yet
    MECH[-260, 77, 233] = STEEL                               # Gigi's projector
    for p in MECH:
        assert p not in G, ('in the way of a mechanism', p, G.get(p), MECH[p])


def write_mechs(path, lo, size):
    """ww_corridor_mechs.json: what LabyrinthLayout has to add, the pools' water cells, and what is only standing in"""
    at = lambda sx, sy, sz: [round(.7 * (sx - 1378), 1), round(100 + .7 * (sy - 73), 1), round(20 - .7 * (sz + 1059), 1)]
    entry = lambda kind, node, mod, sr2, **more: {'kind': kind, 'sr2_node': node, 'struct': [int(a - b) for a, b in zip(mod, lo)] if mod else None, 'mod': mod, 'sr2_centre_mod': at(*sr2) if sr2 else None, **more}
    unknown = 'SR2 的開法查不到。和熔岩走廊的鋼門是同一種（labyDoorSimple_steel），照使用者對那扇的決定：有人走近就自動開（RisingRoute.WATERWORKS_STEEL_DOOR）。'
    mechs = [
        entry('unstable_wall（不穩定牆 1，後面是鐘房）', '不穩定牆 1', [-265, 77, 227], (1002, 41, -1356), block='mcslime:unstable_wall',
              cells='3×3 兩層：x=-265..-264、y 77..79、z 227..229，mod／struct 是最低、最西、最北那格', cells_mod=[list(p) for p in WALL_1], links_to='鐘房',
              note='SR2 是一層。地圖上的不穩定牆每面要 13～64 格，所以往鐘房那側加一層；走廊這面和門洞 3×3 不變。'),
        entry('nullifier 投影機（Gigi）', 'Gigi 投影機', [-260, 77, 233], (1008, 41, -1363), block='暫代：mcslime:labyrinth_steel',
              links_to='核心大廳的 Gigi', note='只是擺著的投影機，不收 plort，也不給 Nullifier 藍圖；藍圖到核心找她才給（使用者 12-25 決定，蓋過 12-20）。沒有台詞來源，不編台詞。'),
        entry('大鐘 labySwitchBell（調和器，藍）', 'labySwitchBell', [-282, 77, 228], (976.4, 46, -1356.7), block='暫代：mcslime:harmonizer_blue[active=false,facing=east]',
              sr2_size='3.15 × 6.16 × 3.15（70%），y 78.3..84.5', note='現有的鐘先不搬：等 Nullifier 流程測過、這一棟進了地圖才搬。'),
        entry('小鋼柵門 3', 'labyDoorSimple_steel', [-256, 77, 228], (1012, 41, -1357), block='mcslime:waterworks_gate_small[axis=z,gate=shut]',
              cells=f'整個落在門洞裡的 {len(GATE3.parts())} 格：x -256、y 77..80、z 226..229；part = 8 × 高 + 橫 + 4（橫 -2..1，往南加），mod／struct 是有方塊實體的那格（part 4）。門扇半徑 35 px、圓心離地 38 px。', parts=sorted(int(v.split('part=')[1][:-1]) for v in GATE3.parts().values()), note=unknown),
        entry('金環門 goldRingDoor', 'goldRingDoor', None, (973, 40, -1269), block='缺：現在是空的門洞，寬 7、高 8', note=unknown),
        entry('stabilizing_gate（SR2 穩定場生成器）', 'StabilizingFieldSpawner', None, None, near=[-216.2, 85.9, 228.5], sr2_size='球，直徑 2.8（70%）'),
        entry('瀑布（從開口的水管流下）', 'Waterfall', None, None, near=[-263.6, 77.5, 191.9], block='缺'),
        entry('落沙（十字間天花板的格柵）', 'falling sand', None, None, near=[-283.8, 81.7, 191.1], block='缺'),
        entry('噴泉水柱 ×2', 'fountain stream', None, None, near=[[-273.1, 78, 222], [-273.1, 78, 235]], block='缺'),
        entry('漩渦水窗 ×2（鐘房南北牆）', 'swirl window', None, None, near=[[-275.5, 71, 221], [-275.5, 71, 235]], block='蓋在建築裡（灰鋼的花窗和玻璃），固定不開'),
    ]
    sounds = [('envLabSplashPool', (976.5, 40, -1356.6)), ('envLabWatertroughTiny', (1073.7, 47.8, -1349.3)), ('envLabWatertroughTiny', (1087.2, 48.9, -1350.3)),
              ('envLabWatertroughTiny', (1096.4, 47.8, -1349.8)), ('envLabWatertroughTiny', (1108.2, 47.8, -1349.7)), ('envLabWatertroughTiny', (1070.6, 47.8, -1364.5)),
              ('envLabWatertroughTiny', (1083.7, 48.4, -1364.1)), ('envLabWatertroughTiny', (1096.7, 47.8, -1364.6)), ('envLabWatertroughTiny', (1106.2, 49.4, -1363.9)),
              ('envLabPipesGrateTiny', (1054.3, 46, -1361.5)), ('envLabPipesGrateTiny', (1054, 46, -1352.5)), ('envLabPipesGrateTiny', (1036.5, 44.1, -1361.4)),
              ('envLabPipesGrateTiny', (1036.7, 44.1, -1352.2)), ('envLabPipes', (990.7, 41.1, -1297.8)), ('envCaveLabCorners', (1003.7, 42.7, -1332.2)), ('envCaveLabCorners', (949.3, 35.2, -1303.8))]
    num = lambda v: [round(float(x), 6) for x in v]
    pools = []
    for name, c in POOLS.items():
        y = next(iter(c))[1]
        rim = {add(p, (a, 0, b)) for p in c for a, b in FLAT} - c
        pools.append({'name': name, 'surface_y': round(y + .89, 2), 'rim_top_y': min(y + (2 if add(q, (0, 1, 0)) in G else 1) for q in rim), 'cells_mod': [list(p) for p in sorted(c)]})
    doc = {'building': 'ww_corridor', 'sr2_cell': 'zoneLabStrandEntrance/cellWaterWorks_EntryCooridor + cellWaterworks_RefugeOfBells', 'origin_mod_y100': [int(v) for v in lo],
           'size': [int(v) for v in size], 'scale': .7, 'scale_note': '使用者：「用 70%」。x = 0.7(SR2x-1378)，y = 100+0.7(SR2y-73)，z = 20-0.7(SR2z+1059)；放進地圖的位置還沒決定。',
           'build_steps': ['python -I scripts/sr2/ww_corridor_70.py：照 SR2 模型量的尺寸直接切出房間，不經過 sr2_building.py'],
           'rounds': [{'name': o.name, 'at': num(o.at), 'along': num(o.u), 'run': o.run, 'r': o.r, 't': [o.t0, o.t1], 'half': o.half, 'leg': o.leg or o.r, 'solid': o.solid, 'clip': [[num(n), round(float(c), 6)] for n, c in o.clip], 'seen': seen(o) if o.name != 'gate slot' else []} for o in ROUNDS],
           'note': '結構座標 = mod − origin。機關不放進 nbt（要看全貌：--with-mechs=<檔案>）。near 是 SR2 的位置，還沒定到格子。', 'mechs': mechs,
           'ambient_sounds': [{'sr2_source': n, 'mod': at(*p)} for n, p in sounds],
           'sound_note': 'ambient_sounds 是 SR2 的音源位置，這裡都還沒放音源方塊；水管聲、格柵聲和燈聲由方塊標籤 mcslime:ambience/* 自己播。',
           'pools': pools, 'pools_note': '水只准在 cells_mod 這些格子（check_building.py 會查）。',
           'stand_ins': ['圓壁燈：膠囊壁燈', '圓柱 01／02：天空區圓角 2×2', '藍木箱：鋼方塊', 'Gigi 推車：木桶加陶盆', '史萊姆噴泉：灰磚加石頭史萊姆臉', '圓弧水格柵：露天水圈加四條石路', '青銅直水格柵：天空區銅格柵',
                         '黃色手指珊瑚：現有珊瑚加隱形光源', '寬葉海草：現有的兩種海草', '曲面玻璃：方塊玻璃', '天花板大圓環和鐘下的圓形圖騰：現有銅環和銅邊條（SR2 是雕花木金盤，中間是整片圓盤）'],
           'not_built': ['x < -298 外面的粗水管（缺粗管零件）', 'labyFlatSlimeDeco 地面壁畫', '東端 SR2 圓平台 x -187..-167（算第 3 棟庭院）']}
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(stones.texts(doc), f, ensure_ascii=False, indent=1)
        f.write('\n')


def check(s):
    for joint in s.joints:
        for r, into, _ in footing(joint, 1):
            assert full(into[0]), ('open behind a seat', joint, into[0], G.get(into[0]))
    for n, c in POOLS.items():
        for x, y, z in c:
            for d in ((1, 0, 0), (-1, 0, 0), (0, 0, 1), (0, 0, -1), (0, -1, 0)):
                q = (x + d[0], y + d[1], z + d[2])
                assert q in c or full(q) or 'labyrinth_pipe_' in G.get(q, ''), ('water would run out', n, (x, y, z), q, G.get(q))


def grates():
    ways = {'up': (0, 1, 0), 'down': (0, -1, 0), 'north': (0, 0, -1), 'south': (0, 0, 1), 'east': (1, 0, 0), 'west': (-1, 0, 0)}
    all_ = {p for p, v in G.items() if v == L + 'sky_copper_grate'}
    for p in all_:
        G[p] += '[' + ','.join(f'{w}={"true" if add(p, d) in all_ else "false"}' for w, d in sorted(ways.items())) + ']'


def build():
    random.seed(7)
    lin.open_parts()
    cells = shell()
    INSIDE.update(p for c in cells.values() for p in c)
    recolour(cells)
    arches()
    gate()
    water(cells)
    bell_room(cells)
    bell_windows()
    s = pipes()
    pillars()
    fountain(221, 1)
    fountain(235, -1)
    rubble()
    KEEP.update((x, y, z) for x in range(-268, -260) for y in range(77, 80) for z in range(227, 230))      # ways that stay clear
    KEEP.update((x, y, z) for x in range(-259, -252) for y in range(77, 81) for z in range(227, 229))
    KEEP.update((x, y, z) for x in range(-286, -275) for y in range(74, 78) for z in (191,))
    KEEP.update((x, y, z) for x in (-284,) for y in range(74, 78) for z in range(165, 192))
    KEEP.update((x, y, z) for x in range(-283, -280) for y in range(77, 80) for z in range(221, 236))
    furniture()
    lamps()
    for d in (3, 7, 13):                                      # the round pattern under the bell: SR2's bronze disc, and its ring on the water
        ring(d, (-282, 77, 228), 'up')
    mechanisms()
    KEEP.update(MECH)
    plants()
    grates()
    check(s)
    for p in MECH:
        assert p not in G, ('in the way of a mechanism', p, G.get(p))
    return cells


def main():
    opt = dict(a[2:].split('=', 1) for a in sys.argv[1:] if a.startswith('--'))
    build()
    print('linings:', lin.write())
    P = np.array(list(G))
    lo, size = P.min(0), np.ptp(P, 0) + 1
    empty = np.zeros(size, np.int8)
    local = lambda d: {tuple(int(v) for v in np.array(p) - lo): v for p, v in sorted(stones.ours(d).items())}
    sr2_building.write_structure(empty, opt.get('out', OUT), local(G), True)
    if 'with-mechs' in opt:
        sr2_building.write_structure(empty, opt['with-mechs'], local({**G, **MECH}), True)
    write_mechs(opt.get('out', OUT)[:-4] + '_mechs.json', lo, size)
    print(dict(log))
    print('origin', lo.tolist(), 'size', size.tolist(), len(G), 'blocks,', len(MECH), 'cells of mechanisms left out')


if __name__ == '__main__':
    main()
