"""The Waterworks' main court at 70%, to sr2_bld/ww_courtyard.nbt.

SR2's cellWaterworksCourtyardMain (zoneLabStrandEntrance) is put together from square blocks, arches and drums. What stands
there is SR2's own, in half blocks (ww_courtyard_shape.py); this file says which space is open, puts a shell round it, and
lays the floors, pools, pipes, lamps and plants. Frame and helpers: ww_corridor_70.py and ww_strand_70.py.

  hall      x -178..-150, z 213..246, floor 84, under a round dome; the coral stands in the pool in its middle
  north     z 195..213, floor 85: the way to the aquarium, door 5 at z 188; a pool in its east that spills into the pit
  south     z 246..259 under the gallery: the Rock door, door 6, up three steps; door 7 to the pavilion in the east
  gallery   floor 101, behind the bent window: the upper button, the big doors in the east
  recess    x -142..-131, z 222..234: a geyser in a round shaft that leads up to the room at 122
  below     z 212..243, y 51..69: the sea, a ledge at 58.5 and the door to the Sanctuary of Water; two pits lead down

The corridor's high hall (ww_corridor) ends in this building's west wall at x -178; no cell belongs to both.
The mechanisms and the falling water are left out of the file and listed in ww_courtyard_mechs.json; --with-mechs=<file.nbt>
also writes a copy that has them, for photos.

Run from the root of the repo: python -I scripts/sr2/ww_courtyard_70.py [--out=<.nbt>] [--with-mechs=<.nbt>]
"""
import sys, os, re, json, random, collections
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage
import sr2_building, check_building
import ww_stones as stones
import ww_corridor_70 as ww
import ww_strand_70 as st
from ww_corridor_70 import G, MECH, POOLS, L, WATER, SOUTH, NORTH, SIDE, FLAT, add, full, put, ivy, kelp, reef, statue, log, ring
from ww_strand_70 import paint, drum, AIR, WALL, STONE, FLOOR, STEEL, SAND, ROCK, PINK, DUSK, LILAC, DARK, WET, FALLS

HERE = os.path.dirname(os.path.abspath(__file__))
SBLD = 'src/main/resources/data/mcslime/structure/sr2_bld/'
OUT = SBLD + 'ww_courtyard.nbt'
EAST, WEST = 12, 4
SHAPE = np.load(os.path.join(HERE, 'ww_courtyard_shape.npz'))
LO = SHAPE['lo']
HI = LO + np.array(SHAPE['kind'].shape) // 2
CORAL, PANE, INDIGO = 12, 13, 14                             # indigo: SR2's darker wall behind the arches
KIND = [*st.KIND, L + 'coral_block', ww.GLASS, L + 'indigo_brick']
st.CUT.add(INDIGO)
st.LO, st.HI, st.KIND, ww.HI = LO, HI, KIND, HI
STANDS = [AIR, INDIGO, WALL, WALL, WALL, WALL, STONE, STONE, ROCK, CORAL, PANE]                    # of what the pieces of ww_courtyard_shape.KINDS are built
CX, CZ = -166.5, 228.5                                       # the middle of the coral's pool and of the dome
SEA = 51


# --- the open space ---

def rooms(x, y, z):
    box = lambda x0, x1, y0, y1, z0, z1: (x > x0) & (x < x1) & (y > y0) & (y < y1) & (z > z0) & (z < z1)
    r = np.hypot(x - CX, z - CZ)
    a = box(-178, -142, 84, 114, 213, 246)
    a = a | (r < 13) & (y > 112) & (y < np.minimum(126, 121 + 6.5 * np.sqrt(np.clip(1 - (r / 13) ** 2, 0, 1))))
    a = a | box(-176, -148, 84, 112, 195, 214)
    a = a | box(-178, -138, 84, 99, 243, 259)
    a = a | box(-146, -129, 84, 99, 238, 251)
    a = a | box(-183, -129, 100, 119, 246, 269) & (y < np.interp(z, [246, 250, 256, 259, 262, 266, 269], [111, 112.5, 113.5, 117, 117.5, 116, 110]))
    a = a | box(-150, -131, 84, 94, 222, 234)
    a = a | box(-142, -131, 84, 129.5, 222, 234) & ((x < -136.5) | (np.hypot(x + 136.5, z - 228) < 6))
    a = a | box(-141, -121, 122, 129.5, 222, 234)
    a = a | box(-186, -139, 46, 70, 212, 250)
    a = a | box(-160, -149, 64, 70, 206, 218) | box(-155, -149, 64, 85, 209, 222) | box(-155, -142, 64, 85, 236, 243)      # the two pits
    a = a | box(-190, -184, 59, 65, 225, 231)                 # the way to the Sanctuary of Water
    a = a | box(-172, -162, 85, 92, 187, 196)                 # door 5
    a = a | box(-158, -148, 86, 94, 258, 266)                 # door 6
    return a


ENDS = [(-172, -162, 85, 92, 184, 188), (-158, -148, 86, 94, 265, 278), (-129, -118, 84, 98, 240, 249), (-129, -118, 101, 111, 257, 266), (-121, -118, 122, 129.5, 222, 234),
        (-200, -188, 59, 65, 225, 231), (-139, -118, 55, 69, 219, 236)]                    # where the next building begins: no shell across these


def shell():
    """half blocks: what stands in the open space, and a wall round it. Gives the open cells and the blocks to build."""
    d = SHAPE['kind']
    x, y, z = np.meshgrid(*[np.arange(n) * .5 + .25 + a for n, a in zip(d.shape, LO)], indexing='ij', sparse=True)
    room = np.broadcast_to(rooms(x, y, z), d.shape)
    dome = (np.hypot(x - CX, z - CZ) < 13) & (y > 113)
    open_ = room & ((d == 0) | dome)
    parts, _ = ndimage.label(open_)                           # hollows behind the walls that nobody gets to are filled
    open_ = parts == parts[tuple(((np.array([-175, 86, 228]) - LO) * 2).tolist())]
    M = np.take(np.array(STANDS, np.int8), d)
    near = ndimage.distance_transform_edt(~((d > 0) & (d < 7)), return_distances=False, return_indices=True)      # the shell goes on with the wall next to it
    M = np.where((M == AIR) & ~open_, np.where(d[tuple(near)] == 1, INDIGO, WALL), M).astype(np.int8)
    M[open_] = AIR
    M[(M == PANE) & ~room] = WALL
    M[(M == CORAL) & (y < 85)] = STONE
    return (M, *around(M))


def around(M):
    """the blocks that are open, and those near enough to an open place to be built"""
    n = HI - LO
    each = M.reshape(n[0], 2, n[1], 2, n[2], 2).transpose(0, 2, 4, 1, 3, 5).reshape(*n, 8)
    air = (each == AIR).sum(-1) >= 4
    near = np.sqrt((np.mgrid[-3:4, -3:4, -3:4] ** 2).sum(0)) < 3.1
    hull = ndimage.binary_dilation((each == AIR).any(-1), near)
    bx, by, bz = np.meshgrid(*[np.arange(a, b) + .5 for a, b in zip(LO, HI)], indexing='ij', sparse=True)
    for x0, x1, y0, y1, z0, z1 in ENDS:
        hull &= ~((bx > x0) & (bx < x1) & (by > y0) & (by < y1) & (bz > z0) & (bz < z1)) | air
    _, P, _, _, _ = check_building.load(SBLD + 'ww_corridor.nbt')                      # the corridor is there first
    at = json.load(open(SBLD + 'ww_corridor_mechs.json', encoding='utf-8'))['origin_mod_y100']
    P = P + np.array(at) - LO
    P = P[((P >= 0) & (P < n)).all(1)]
    hull[tuple(P.T)] = False
    hull &= ~((bx < -178) & (by > 81) & (by < 98) & (bz > 218) & (bz < 238))             # nor anything in its open end
    return air, hull


# --- floors, planters, the pool ---

def box_planter(x, z, y, wide=3, deep=3):
    paint(DUSK, (x, x + wide, y, y + 1, z, z + deep))
    paint(SAND, (x + 1, x + wide - 1, y, y + 1, z + 1, z + deep - 1))


BEDS = [(-177, 250, 84), (-169, 250, 84), (-142, 249, 84), (-157, 197, 84), (-141, 239, 84)]


def build_floors():
    deck = lambda x0, x1, z0, z1, y, k=FLOOR: paint(k, (x0, x1, y - 2, y, z0, z1), over=[WALL, STONE, DUSK, INDIGO])
    drum(FLOOR, CX, CZ, 13.5, 80, 84)
    deck(-178, -150, 213, 246, 84)
    deck(-178, -138, 243, 262, 84)
    deck(-146, -129, 238, 251, 84)
    deck(-150, -142, 222, 234, 84)
    paint(FLOOR, (-142, -131, 82, 84, 222, 234))
    deck(-176, -148, 188, 212, 85)
    deck(-157, -148, 188, 213, 84)
    deck(-183, -129, 252, 269, 101)
    deck(-141, -121, 222, 234, 122)
    paint(AIR, (-157, -150, 84, 86, 196, 213), over=[WALL, STONE, FLOOR, DUSK, INDIGO])                # the low corner in the north-east
    paint(AIR, (-174, -158, 84, 88, 212, 213), over=[WALL, STONE, FLOOR, DUSK, INDIGO])                # one step up to the north room
    paint(STONE, (-174, -157, 84, 84.5, 212, 213))
    # up from the corridor, whose floor is 82
    paint(AIR, (-178, -174, 82, 86, 224, 233), over=[WALL, STONE, FLOOR, DUSK, INDIGO])
    for i in range(4):
        paint(STONE, (-178 + i / 2, -177.5 + i / 2, 80, 82.5 + i / 2, 222, 235), over=[AIR, WALL, FLOOR, DUSK, INDIGO])
    paint(FLOOR, (-176, -174, 82, 84, 222, 235))
    # the coral's pool: a low round wall, water inside it, a ring of water round it with four ways over
    paint(AIR, (-175, -158, 84, 87, 220, 237), lambda x, y, z: np.hypot(x - CX, z - CZ) < 8.4, over=[WALL, STONE, DUSK, INDIGO])
    drum(STONE, CX, CZ, 5.6, 84, 85)
    drum(DUSK, -165.5, 239.5, 2.6, 84, 85)                    # round planters
    drum(SAND, -165.5, 239.5, 1.6, 84, 85)
    drum(AIR, -157.5, 211.5, 2.6, 85, 89, over=[WALL, STONE, DUSK, INDIGO])
    drum(DUSK, -158.5, 210.5, 2.6, 84, 86)
    drum(SAND, -158.5, 210.5, 1.6, 85, 86)
    drum(AIR, -165.5, 255.5, 4.4, 84, 90, over=[STONE, DUSK, WALL, INDIGO])
    drum(WALL, -165.5, 255.5, 3.6, 84, 86)
    drum(DUSK, -165.5, 255.5, 1.6, 86, 87)
    paint(SAND, (-166, -165, 86, 87, 255, 256))
    for x, z, y in BEDS:
        paint(AIR, (x, x + 3, y, y + 2, z, z + 3), over=[WALL, STONE, DUSK, INDIGO])
        box_planter(x, z, y)
    # the pit under the collector
    drum(AIR, -152.5, 228.5, 2.6, 81, 84)
    drum(STEEL, -152.5, 228.5, 3.6, 83, 84, 2.6, over=[FLOOR, STONE, WALL, AIR, DUSK, INDIGO])
    drum(WALL, -152.5, 228.5, 3.6, 78, 81, over=[AIR, STONE, WALL, DUSK, INDIGO])
    # below
    paint(WET, (-187, -139, 46, SEA, 212, 250), over=[AIR])
    paint(FLOOR, (-187, -160, 57.5, 58.5, 212, 250), over=[WALL, STONE, DUSK, INDIGO])
    paint(FLOOR, (-162, -146, 63, 64, 206, 236), over=[WALL, STONE, DUSK, INDIGO])


def rock_slope():
    """Rocks along the lower level's north wall, a step a block: out of the sea, on to the west ledge (58), on to the geyser's
    pool (63). SR2's rocks rise from the sea here too, but steeper; without these one is stuck in the water."""
    for x in range(-176, -160):
        for z in range(211, 224):
            ridge = 58 + max(0, x + 165) + (max(z - 212, 0) if x == -162 else 0) if z < 215 else 0      # it climbs past the pipe: under it there is no room to jump
            top = max(ridge, int(58.5 - max(0, np.hypot(x + 171.5, (z - 213) * .95) - 2.5)))
            for y in range(46, min(top, 63)):
                if G.get((x, y, z)) in (None, WATER) and (x, y, z) in ww.INSIDE | wet_cells():
                    G[x, y, z] = KIND[ROCK]
                    ww.INSIDE.discard((x, y, z))
                    log['rock slope'] += 1


def wet_cells(seen={}):
    return seen.setdefault('sea', {p for p, s in G.items() if s == WATER and p[1] < SEA})


def lone():
    """no single block sticking out of a face"""
    for p in [p for p, s in G.items() if s.startswith(tuple(KIND[k] for k in (WALL, STONE, FLOOR, DUSK, INDIGO)))]:
        if sum(add(p, d) in G for d in ww.SIX) <= 1:
            del G[p]
            log['lone blocks taken away'] += 1


def two_tones():
    """Which wall is pale and which is indigo, without specks: SR2's arches stand less than half a block before the darker wall,
    so on the two walls with doors they are drawn as whole arches, and elsewhere a block goes with most of those round it."""
    tone = lambda s: 0 if s.startswith(KIND[WALL]) else 1 if s.startswith(KIND[INDIGO]) else None
    T = {p: tone(s) for p, s in G.items() if tone(s) is not None}
    near = [(a, b, c) for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1) if a or b or c]
    for _ in range(4):
        flip = []
        for p, t in T.items():
            n = [T[q] for q in (add(p, d) for d in near) if q in T]
            if sum(v == t for v in n) < .42 * len(n):
                flip.append(p)
        for p in flip:
            T[p] = 1 - T[p]
    for (x, y, z), t in list(T.items()):
        if 192 < z < 197 and -178 < x < -148 and 84 < y < 114:                         # round door 5: two arches one in the other
            a = abs(x + .5 + 166.5)
            r = np.hypot(a, y + .5 - 88) if y >= 88 else a
            T[x, y, z] = 0 if r < 5.2 or 8 < r < 10.2 else 1
        if 258 < z < 263 and -180 < x < -136 and 83 < y < 100:                         # round door 6: a pale bay, a half arch on each side
            a = abs(x + .5 + 152.5)
            arc = min(abs(np.hypot(x + .5 + 166.5, y + .5 - 84) - 7), abs(np.hypot(x + .5 + 138.5, y + .5 - 84) - 7))
            T[x, y, z] = 0 if a < 5.6 or arc < 1.1 or y < 86 else 1
    for p, t in T.items():
        old = KIND[INDIGO if tone(G[p]) else WALL]
        G[p] = KIND[INDIGO if t else WALL] + G[p][len(old):]


def recolour(air):
    """whole courses of the darker stone round the rooms, sand on the sea's floor"""
    inside = lambda p: p in ww.INSIDE
    for p in list(G):
        s = G[p]
        if G.get(add(p, (0, 1, 0))) == WATER and p[1] < SEA and s != WATER:
            G[p] = KIND[SAND if s != KIND[ROCK] else ROCK]
        if not s.startswith(KIND[WALL]) or not any(inside(add(p, (a, 0, b))) for a, b in FLAT):
            continue
        x, y, z = p
        if y in (84, 100, 112) or y in (59, 68) or (y, z < 213) == (85, True):
            G[p] = KIND[STONE] + s[len(KIND[WALL]):]


def pools():
    r = lambda x, z: np.hypot(x + .5 - CX, z + .5 - CZ)
    square = [(x, z) for x in range(-176, -157) for z in range(219, 238)]
    way = lambda x, z: abs(x + 167) <= 1 or abs(z - 228) <= 1
    ww.pool('珊瑚池外圈', {c for c in square if 5.6 <= r(*c) < 7.8 and not way(*c)}, 83)
    ww.pool('珊瑚池內圈', {c for c in square if r(*c) < 3.9 and full((c[0], 84, c[1])) and G[c[0], 84, c[1]] != L + 'coral_block' and (c[0], 85, c[1]) not in G}, 84, KIND[SAND])
    ring(9, (-167, 85, 228), 'up')
    ring(17, (-167, 84, 228), 'up')
    ww.pool('東北池', {(x, z) for x in range(-155, -150) for z in range(201, 208)}, 83, KIND[SAND])
    c = {(x, z) for x in range(-162, -146) for z in range(205, 218) if full((x, 63, z)) and (x, 64, z) in ww.INSIDE and (x, 64, z) not in G and not (-157 <= x <= -150 and 208 <= z <= 215)}
    solid = lambda x, z: (x, z) in c or full((x, 63, z))
    c = {(x, z) for x, z in c if all(solid(x + a, z + b) for a, b in FLAT) and full((x, 62, z))}
    if c:
        ww.pool('下層噴泉池', c, 63, KIND[SAND])
    POOLS['海'] = {p for p, s in G.items() if s == WATER and p[1] < SEA}


# --- pipes and geysers ---

def geyser(name, x, y, z):
    for a in range(5):
        for b in range(5):
            p = (x - 2 + a, y, z - 2 + b)
            G.pop(p, None)
            MECH[p] = f'{L}geyser[cell={a + 5 * b},patina=true]'
    log['geysers'] += 1


def relay():
    """SR2's geyser goes all the way up the round shaft, 37 blocks here; ours throws 22. A shelf half way with a small one on it does the rest."""
    for x in range(-137, -130):
        for z in range(223, 227):
            for y in (101, 102):
                if (x, y, z) not in G or not full((x, y, z)):
                    G[x, y, z] = KIND[INDIGO]
    for a in range(3):
        for b in range(3):
            p = (-136 + a, 103, 224 + b)
            G.pop(p, None)
            MECH[p] = f'{L}geyser_small[cell={a + 3 * b},patina=true]'
    log['geysers'] += 1


def pipes():
    s = ww.Laid()
    across = {'x': lambda x, y, z, w: [(x, y, z + b) for b in (-1, 0, 1)], 'z': lambda x, y, z, w: [(x + b, y, z) for b in (-1, 0, 1)]}

    def spout(name, p, way):
        """a short pipe out of a wall, water pouring from its grate"""
        s.seat(p, way)
        d = np.array({'-x': (-1, 0, 0), '-z': (0, 0, -1)}[way])
        q = tuple(int(v) for v in np.array(p) + d)
        s.piece('round_grate', q, way)
        x, y, z = (int(v) for v in np.array(q) + d)
        FALLS[name] = [(a, c, b) for a, b, c in across[way[1]](x, y, z, 1)]
    spout('東北池水管（北）', (-151, 98, 203), '-x')
    spout('東北池水管（南）', (-151, 94, 210), '-x')
    FALLS['東北池水管（南）'].remove((-153, 211, 94))             # it fell into the middle of the geyser below, and water stops who rides it
    spout('下層南牆水管（中）', (-157, 62, 242), '-z')
    spout('下層南牆水管（東）', (-146, 67, 242), '-z')
    s.seat((-178, 110, 255), '+x')                            # along under the gallery's vault
    s.straight((-177, 110, 255), (-136, 110, 255), (-172, -166, -160, -154, -148, -142))
    s.seat((-135, 110, 255), '-x')
    s.seat((-166, 62, 212), '+z')                             # below: out of the north wall and up into the roof
    s.straight((-166, 62, 213), (-166, 62, 217), (215,))
    s.piece('elbow', (-166, 62, 218), '+z', '+y')
    s.straight((-166, 65, 220), (-166, 67, 220), (66,))
    s.seat((-166, 68, 220), '-y')
    s.seat((-162, 68, 237), '-y')                             # and out of the roof down into the sea
    s.straight((-162, 67, 237), (-162, 47, 237), (64, 56))
    for joint in s.joints:
        for r, into, before in ww.footing(joint, 1):
            if G.get(into[0]) is None or not full(into[0]):
                G[into[0]] = KIND[WALL]
                log['seat bedded'] += 1
    for p, v in s.items():
        if G.get(p) == WATER:                                 # it stands in the water: waterlogged, and still one of the pool's cells
            log['pipe cells in water'] += 1
            G[p] = v[:-1] + ',waterlogged=true]'
            continue
        if p in G:
            log['stone cut for a pipe'] += 1
        G[p] = v
        for c in POOLS.values():
            c.discard(p)
    FALLS['東北池滿出來的水'] = [(x, 209, 84) for x in (-154, -153, -152)]
    FALLS['下層噴泉池滿出來的水'] = [(x, 217, 63) for x in (-155, -154, -153, -152)]
    geyser('下層', -153, 64, 212)
    geyser('東側圓井', -136, 84, 228)
    relay()
    return s


# --- the coral, trees, lamps, plants ---

def coral_tower():
    """SR2's coral: narrow at the foot, cup upon cup leaning outward, the largest on top (y 97), and four fans at its sides to
    stand on (platformReefCoral01_0, where SR2 has them)"""
    cups = [(85, 87.5, 1.7, 2.5), (87.5, 90, 1.7, 3.2), (90, 92.5, 2.1, 4), (92.5, 95, 2.6, 4.7), (95, 97, 3.4, 5.5)]             # from, to, radius below, radius at the lip
    fans = [(-165.6, 226.4, 89, 2), (-163, 228.4, 91, 2.3), (-165.6, 232.2, 92, 2.4), (-164.6, 225, 95, 2.6)]
    for x in range(-175, -156):
        for z in range(219, 238):
            for y in range(85, 97):
                n = next(k for k, c in enumerate(cups) if y + .5 < c[1])
                y0, y1, r0, r1 = cups[n]
                t = (y + .5 - y0) / (y1 - y0)
                mx, mz = CX + (y - 85) * .1, CZ + (y - 85) * .08
                a, r = np.arctan2(z + .5 - mz, x + .5 - mx), np.hypot(x + .5 - mx, z + .5 - mz)
                edge = (r0 + (r1 - r0) * t ** 1.3) * (1 + .09 * np.sin(5 * a + 1.7 * n))
                hollow = y == 96 and r < edge - 1.6                                    # the top is a shallow cup
                if (r < edge and not hollow) or any(y == fy and np.hypot(x + .5 - fx, z + .5 - fz) < fr for fx, fz, fy, fr in fans):
                    G[x, y, z] = L + 'coral_block'
                    ww.INSIDE.discard((x, y, z))
                    log['coral'] += 1
    mine = {p for p, s in G.items() if s == L + 'coral_block'}
    again = True
    while again:                                              # nothing hangs by a corner
        again = [p for p in mine if sum(add(p, d) in mine for d in ww.SIX) <= 1 and p[1] > 86]
        for p in again:
            mine.discard(p)
            del G[p]
            ww.INSIDE.add(p)
    tops = sorted(p for p in mine if add(p, (0, 1, 0)) not in G and add(p, (0, 2, 0)) not in G and p[1] > 88)
    for p in tops:
        if random.random() < .3:
            G[add(p, (0, 1, 0))] = L + random.choice(('coral', 'coral_fan', 'anemone', 'coral')) + '[waterlogged=false]'


def tree(x, y, z, high=2):
    """a small pogofruit tree in a planter"""
    for h in range(high):
        G[x, y + h, z] = 'mcslime:pogofruit_log[axis=y]'
    leaf = 'mcslime:pogofruit_leaves[age=0]'
    for a in range(-1, 2):
        for b in range(-1, 2):
            for h in (0, 1):
                p = (x + a, y + high + h, z + b)
                if p not in G and p in ww.INSIDE and not (h and a and b):
                    G[p] = leaf
    log['trees'] += 1


def round_lamp(x, y, z, side):
    """SR2's round bronze lamp: a light in the wall, a bronze ring round it"""
    d = next(k for k, v in SIDE.items() if v == side)
    q = (x - d[0], y, z - d[1])
    assert full(q) and (x, y, z) not in G, ('round lamp', (x, y, z), G.get(q), G.get((x, y, z)))
    G[q] = 'minecraft:pearlescent_froglight'
    ring(3, (x, y, z), side)
    log['round lamps'] += 1


def wall_face(x, y, z, side):
    """from a point in a room to the cell before the wall behind it"""
    d = next(k for k, v in SIDE.items() if v == side)
    for _ in range(8):
        if full((x - d[0], y, z - d[1])):
            return x, y, z
        x, z = x - d[0], z - d[1]
    raise AssertionError(('no wall', x, y, z, side))


def columns():
    """the gallery's four columns with a steel rail above them, the window's steel frames, the four columns of the room over the shaft"""
    for x in (-166, -155, -143):
        ww.pillar(x, 267, 101, 108)
    for x in range(-172, -131):
        for y in (108, 109):
            p = (x, y, 268)
            if G.get(p, '').startswith((KIND[WALL], KIND[STONE], KIND[INDIGO])):
                G[p] = KIND[STEEL]
    panes = {p for p, s in G.items() if s.startswith(ww.GLASS)}
    for x, y, z in sorted(panes):                             # where the bend steps back a pane closes the corner
        if (x, y + 1, z - 1) in panes and (x, y + 1, z) not in panes and add((x, y, z), (0, 1, 0)) not in G:
            panes.add((x, y + 1, z))
            G[x, y + 1, z] = ww.GLASS
            ww.INSIDE.discard((x, y + 1, z))
    for x, y, z in panes:
        if x in (-175, -166, -155, -146):
            G[x, y, z] = KIND[STEEL]
    for x, z in ((-137, 222), (-131, 222), (-137, 232), (-131, 232)):
        if all((x + a, 121, z + b) in G for a in (0, 1) for b in (0, 1)):
            ww.pillar(x, z, 122, 129)
        else:
            log['no floor: column'] += 1


def lamps():
    for x, y, z, side in ((-172, 94, 202, 'east'), (-160, 90, 256, 'north'), (-147, 90, 256, 'north'), (-155, 89, 199, 'south')):
        round_lamp(*wall_face(x, y, z, side), side)
    for x, z, y in ((-159, 220, 65), (-159, 235, 65), (-137, 246, 92), (-137, 242, 92), (-172, 254, 91), (-149, 253, 91), (-163, 249, 91), (-172, 218, 95), (-172, 239, 95),
                    (-155, 219, 95), (-155, 239, 95), (-171, 200, 96), (-162, 206, 96), (-172, 262, 106), (-160, 262, 106), (-148, 262, 106), (-139, 262, 106)):
        if (x, y, z) in G or (x, y + 1, z) in G:
            log['no room: hanging lamp'] += 1
            continue
        ww.hang(x, z, y)
    for x, y, z, side in ((-176, 88, 247, 'east'), (-148, 88, 225, 'west'), (-148, 88, 232, 'west'), (-141, 88, 248, 'north'), (-170, 88, 197, 'south'), (-152, 88, 200, 'west'), (-140, 90, 224, 'south'),
                          (-140, 90, 232, 'north'), (-138, 104, 224, 'south'), (-138, 113, 232, 'north'), (-128, 125, 223, 'south'), (-128, 125, 232, 'north'), (-184, 62, 224, 'east'), (-184, 62, 232, 'east'),
                          (-175, 62, 246, 'north'), (-172, 62, 214, 'south')):
        try:
            p = wall_face(x, y, z, side)
            if p not in G:
                ww.capsule(*p, side)
        except AssertionError:
            log['no wall: lamp'] += 1


def furniture():
    for q, shape, plant in (((-158.5, 84, 258.4), 'tall', 'blue'), ((-148, 84, 258.4), 'round', 'pink'), ((-172, 84, 252.6), 'tall', 'none'), ((-174.6, 84, 252.6), 'round', 'blue'), ((-164.6, 86, 257.6), 'round', 'none'),
                            ((-156, 101, 267.6), 'tall', 'none'), ((-144.6, 101, 267.6), 'round', 'blue'), ((-170, 101, 266), 'low', 'pink'), ((-151, 101, 267.6), 'low', 'none'), ((-140, 101, 255.6), 'round', 'dream'),
                            ((-177, 84, 223), 'low', 'dream'), ((-177, 84, 234), 'round', 'none'), ((-174, 85, 197), 'tall', 'pink')):
        put(q, f'{L}pot_{shape}[plant={plant}]', 2, note='pots')
    for x, z, y in ((-157, 226, 64), (-151, 231, 64), (-172, 245, 59), (-176, 214, 59)):                             # sea nests
        cells = [(x + i % 2, y, z + i // 2) for i in range(4)]
        if all(ww.free(c) for c in cells):
            for i, c in enumerate(cells):
                G[c] = f'mcslime:chicken_nest[part={i},style=seaweed]'
            log['nests'] += 1
    put((-155.5, 84, 219.5), statue('smiling', 6, 'floor', 2.2), 2, note='stone slimes')
    for a in (('', -178, 84, 243), ('_group', -151, 84, 246), ('', -174, 85, 208), ('_wide', -181, 59, 246), ('', -178, 59, 213)):
        st.boulder(*a)


def plants():
    for a in ((-171, 243, 3.4, 84, 1.3), (-161, 247.5, 3, 84, 1.6), (-147, 254, 2.6, 84), (-172.5, 217.5, 2.8, 84), (-160, 217.5, 2.4, 84), (-168, 203, 3.2, 85, 1.4), (-160, 199, 2, 85), (-143, 244, 2.4, 84, 1.6),
              (-138, 225, 2.2, 84), (-173, 260, 3, 101, 1.4), (-147, 263, 2.6, 101, 1.6), (-132, 228, 3, 122, 1.4)):
        ww.sand(*a)
    tree(-166, 85, 239)
    tree(-159, 86, 210)
    tree(-166, 87, 255)
    big = lambda i: L + ('broad_grass' if i % 3 else 'bud_grass')
    for i, (x, z, y) in enumerate(BEDS):
        G[x + 1, y + 1, z + 1] = big(i)
    for a, b in ((-1, 0), (0, 1), (1, 0), (0, -1)):
        for x, y, z in ((-166, 85, 239), (-159, 86, 210)):
            G.setdefault((x + a, y, z + b), big(a + b + 3))
    grass = [(-176, 84, 220), (-176, 84, 238), (-175, 84, 216), (-158, 84, 218), (-158, 84, 243), (-174, 84, 246), (-160, 84, 251), (-145, 84, 251), (-150, 84, 224), (-150, 84, 233), (-139, 84, 223), (-139, 84, 233),
             (-133, 84, 240), (-133, 84, 248), (-174, 85, 203), (-172, 85, 197), (-163, 85, 197), (-164, 85, 209), (-151, 84, 199), (-156, 84, 209), (-178, 101, 257), (-168, 101, 253), (-154, 101, 253), (-137, 101, 266),
             (-161, 101, 266), (-139, 122, 224), (-139, 122, 232), (-126, 122, 224), (-126, 122, 232), (-179, 59, 215), (-169, 59, 246), (-180, 59, 244), (-160, 64, 208), (-149, 64, 216), (-156, 64, 231), (-149, 64, 226)]
    for i, q in enumerate(grass):
        put(q, big(i), 2, note='seaweed')
    yellow = [(-174, 84, 241), (-161, 84, 241), (-159, 84, 222), (-174, 84, 226), (-162, 85, 200), (-173, 85, 206), (-151, 84, 248), (-155, 84, 251), (-144, 84, 239.5), (-176, 101, 262), (-150, 101, 260), (-175, 59, 247), (-181, 59, 216)]
    for q in yellow:                                          # stand-in for SR2's glowing finger corals: a coral, an unseen light over it
        c = put(q, L + 'coral[waterlogged=false]', 2, note='finger corals')
        if c:
            G[add(c, (0, 1, 0))] = 'minecraft:light[level=12,waterlogged=false]'
    for x, y, z, h in ((-161, 84, 224, (2, 3)), (-164, 84, 236, (1, 2)), (-171, 85, 198, (3, 2, 1)), (-162, 85, 198, (2, 3)), (-176, 84, 229, (1,)), (-159, 84, 246, (2, 1)), (-172, 59, 214, (2, 1)), (-177, 101, 265, (2, 3, 1))):
        reef(x, y, z, h)
    wet = lambda c: G.get(c) == WATER and any(c in p for n, p in POOLS.items() if '海' not in n) and G.get(add(c, (0, 1, 0))) is None
    for q in ((-171, 83, 224), (-162, 83, 224), (-171, 83, 233), (-162, 83, 233), (-169, 84, 226), (-164, 84, 231), (-154, 83, 202), (-152, 83, 206), (-153, 83, 204)):
        put(q, L + random.choice(('coral', 'coral_fan', 'anemone')) + '[waterlogged=true]', 1, wet, 'corals in water')
    for x, y, z, side, n in ((-176, 92, 244, 'west', (3, 5, 4)), (-176, 92, 217, 'west', (3, 5, 6, 3)), (-172, 92, 197, 'north', (4, 6, 3)), (-161, 92, 197, 'north', (3, 5, 3)), (-150, 97, 216, 'east', (4, 6, 5)),
                             (-150, 97, 240, 'east', (3, 6, 4)), (-163, 98, 257, 'south', (4, 6, 3)), (-143, 97, 257, 'south', (5, 3)), (-139, 118, 224, 'north', (6, 9, 5)), (-138, 110, 232, 'south', (4, 7, 5)),
                             (-184, 68, 220, 'west', (4, 6)), (-178, 68, 247, 'south', (3, 5, 2)), (-158, 78, 215, 'west', (4, 7, 3)), (-150, 80, 241, 'south', (5, 8, 6))):
        try:
            ivy(*wall_face(x, y, z, {'west': 'east', 'east': 'west', 'north': 'south', 'south': 'north'}[side]), side, n)
        except AssertionError:
            log['no wall: ivy'] += 1
    under = lambda y, x0, x1, z0, z1: [(x, z) for x in range(x0, x1) for z in range(z0, z1) if full((x, y + 1, z)) and (x, y, z) not in G and (x, y, z) in ww.INSIDE]
    for y, box, share, deep in ((98, (-176, -140, 249, 256), .10, 5), (69, (-184, -150, 213, 243), .06, 7), (68, (-184, -150, 213, 243), .06, 7), (106, (-176, -143, 246, 250), .25, 4), (107, (-176, -143, 246, 250), .25, 4)):
        for x, z in under(y, *box):                           # seaweed hangs under the gallery, under its window's beam and over the sea
            if random.random() < share:
                kelp(x, z, y, random.randint(2, deep))


def light():
    """SR2's court is bright: unseen lights through the open space"""
    for p in ((-167, 88, 187), (-164, 88, 187), (-144, 85, 217), (-131, 87, 240), (-131, 87, 245), (-131, 87, 249), (-153, 88, 264)):
        if p in ww.INSIDE and p not in G and p not in MECH:
            G[p] = 'minecraft:light[level=13,waterlogged=false]'
            log['unseen lights'] += 1
    for x in range(-187, -120, 7):
        for z in range(190, 268, 7):
            for y in (53, 60, 66, 73, 80, 87, 93, 99, 104, 110, 117, 124):
                shift = 3 if y in (60, 73, 87, 99, 110, 124) else 0
                p = (x + shift, y, z + shift)
                if p in ww.INSIDE and p not in G and p not in MECH and p not in ww.KEEP:
                    G[p] = f'minecraft:light[level={13 if y < 80 else 14},waterlogged=false]'
                    log['unseen lights'] += 1


def sanctuary_arch():
    """The door to the Sanctuary of Water is a round arch, as in SR2, cut in straight edges of 22.5 degrees (the user's choice):
    one corner of 3 blocks to each side, on both faces of the wall. Between the two faces the ceiling stays flat, and the
    unstable wall stands whole, so nothing of it shows past the corners."""
    for x in (-190, -187):
        for z, inward, facing in ((225, 1, 'south'), (230, -1, 'north')):
            assert full((x, 65, z)) and full((x, 65, z + inward)) and full((x, 64, z - inward)) and full((x, 63, z - inward)), ('arch corner', x, z)
            for part, p in enumerate(((x, 64, z), (x, 64, z + inward), (x, 63, z))):
                assert p not in G, ('in the way of the arch', p, G.get(p))
                G[p] = f'{L}pale_wide_arch_corner[facing={facing},part={part}]'


def mechanisms():
    for x in range(-155, -150):
        for z in range(226, 231):
            if np.hypot(x + 153, z - 228) < 2.7:
                MECH[x, 83, z] = L + 'sky_copper_grate'
    MECH[-153, 81, 228] = 'mcslime:shadow_plort_collector[claimed=false,facing=west,fill=0]'
    MECH[-165, 101, 257] = 'mcslime:portal_switch[active=false,facing=north]'
    for x in range(-188, -187):
        for y in range(59, 65):
            for z in range(225, 231):
                MECH[x, y, z] = 'mcslime:unstable_wall'
    for name, tops in FALLS.items():
        cells = []
        for x, z, y in tops:
            while y >= LO[1] and G.get((x, y, z)) != WATER and ((x, y, z) not in G or any(w in G[x, y, z] for w in ('light', 'grass', 'kelp', 'ivy', 'coral[', 'fan', 'anemone'))) and (x, y, z) not in MECH:
                G.pop((x, y, z), None)
                cells.append((x, y, z))
                y -= 1
        FALLS[name] = cells
        if not cells:
            log['no fall: ' + name] += 1
        MECH.update({p: 'minecraft:water[level=8]' for p in cells})


# --- written down ---

def write_mechs(path, lo, size):
    at = lambda sx, sy, sz: [round(.7 * (sx - 1378), 1), round(100 + .7 * (sy - 73), 1), round(20 - .7 * (sz + 1059), 1)]
    entry = lambda kind, node, mod, sr2, **more: {'kind': kind, 'sr2_node': node, 'struct': [int(a - b) for a, b in zip(mod, lo)] if mod else None, 'mod': mod, 'sr2_centre_mod': at(*sr2) if sr2 else None, **more}
    unknown = 'SR2 的開法查不到，先一直開著。'
    spout = 'SR2 是一直噴；mod 的噴泉有人靠近或每隔一陣子才噴。mod／struct 是中心格（cell=12），整座 5×5×1。'
    short = '井高 37 格，mod 的噴泉只能把人送高約 22 格，所以井壁半路加了小平台和一座小噴泉接著推。'
    mechs = [
        entry('不穩定牆 2（後面是水之聖所）', '不穩定牆 2', [-188, 59, 225], (1112, 18, -1356), block='mcslime:unstable_wall', cells='6×6 一層：x=-188、y 59..64、z 225..230，mod／struct 是最低最北那格。前後兩面（x=-187、-190）上角各有直邊圓拱角 labyrinth_pale_wide_arch_corner（每個 3 格），不是門的一部分', links_to='水之聖所'),
        entry('地板格柵 FloorDoor', 'FloorDoor', [-153, 83, 228], (1160.3, 50, -1356.9), block='暫代：mcslime:labyrinth_sky_copper_grate', cells='圓形，直徑 5，中心格在 mod', note=unknown),
        entry('暗影收集器 TankBooster（在格柵下面，台座會升 2.4）', 'TankBooster', [-153, 81, 228], (1160, 47, -1357), block='mcslime:shadow_plort_collector[facing=west]', note='升起來的動作還沒有方塊可用。'),
        entry('拱門閘 Geyser_GateSwitch（擋東側圓井）', 'Geyser_GateSwitch', None, (1168.5, 50.6, -1354.3), block='缺：現在是開的門洞', note=unknown),
        entry('間歇泉（東側圓井，通到 y 122 的房間）', 'mesh_rockGeyser', [-136, 84, 228], None, block='mcslime:labyrinth_geyser[patina=true]', note=spout + short),
        entry('間歇泉（下層，往上回中庭）', 'mesh_rockGeyser', [-153, 64, 212], None, block='mcslime:labyrinth_geyser[patina=true]', note=spout),
        entry('小間歇泉（東側圓井半路的平台，接著推到 y 122 的房間）', '（SR2 沒有，我們加的）', [-135, 103, 225], None, block='mcslime:labyrinth_geyser_small[patina=true]', note='3×3。大的只推 22 格，井高 37 格，所以分兩段。'),
        entry('上層大門 BigDoorsC', 'BigDoorsC', None, (1192, 74.2, -1403.3), block='mcslime:labyrinth_water_gate（升 6，外形 9×13）', note='門洞在樓上走廊東端，先開著。開法是推論：可能是中庭上層按鈕。'),
        entry('中庭上層按鈕', 'objLabySwitchSimple', [-165, 101, 257], (1142.6, 75.2, -1396.8), block='mcslime:portal_switch[facing=north]', note='作用查不到。推論：SR2 中間那片彎玻璃的節點名叫 GlassDissolve（會溶掉的玻璃），就在按鈕正前方，可能是它開的。'),
        entry('稜晶裝置 1（8 片簾幕，擋 5 號門）', 'PrismaBarrier', None, (1127.8, 50.3, -1357.2), block='mcslime:labyrinth_prism_curtain'),
        entry('寶石門 6（Rock）', 'objLabyrinthPlortDoor', [-153, 86, 262], (1159.2, 52.75, -1404), block='mcslime:plort_door（5×5）', note='從上層通道那一側餵 Rock。門洞先開著。'),
        entry('符文鋼門 7（往中央涼亭）', '符文鋼門', None, (1192.6, 50.25, -1379.2), block='缺，可先用 labyrinth_copper_gate', note='按鈕在涼亭那一側（推論）。門洞先開著。'),
    ]
    sounds = [('envLabSeaMedium', (1143.4, 4.5, -1358.9)), ('envLabPipesGrate', (1133.5, 12.6, -1348.2)), ('envLabPipesGrate', (1169.6, 28.1, -1377.2)), ('envLabPipesGrate', (1154.2, 20.3, -1377.2)),
              ('envLabPipesGrateTiny', (1132.6, 50.5, -1362.9)), ('envLabPipesGrateTiny', (1147.6, 50.5, -1364.0)), ('envLabPipesGrateTiny', (1149.4, 50.5, -1351.5)), ('envLabPipesGrateTiny', (1131.3, 50.5, -1353.3)),
              ('envLabPipesGrate', (1163.6, 64.7, -1330.0)), ('envLabPipesGrate', (1163.6, 70.1, -1322.1)), ('envLabSplashPool', (1138.7, 51.8, -1356.8)), ('envLabPipesBright', (1133.9, 87.1, -1396.7)),
              ('envLabPipesBright', (1149.6, 87.2, -1396.8)), ('envLabPipesBright', (1166.9, 87.1, -1396.4))]
    pools = []
    layers = {n if n != '海' else f'海 y{y}': {p for p in c if p[1] == y} for n, c in POOLS.items() for y in {p[1] for p in c}}      # check_building.py wants one entry a layer
    for name, c in layers.items():
        y = next(iter(c))[1]
        rim = {add(p, (a, 0, b)) for p in c for a, b in FLAT} - c
        pools.append({'name': name, 'surface_y': round(y + .89, 2), 'rim_top_y': min(y + (2 if add(q, (0, 1, 0)) in G else 1) for q in rim), 'cells_mod': [list(p) for p in sorted(c)]})
    falls = []
    for name, c in FALLS.items():
        runs = collections.defaultdict(list)
        for x, y, z in c:
            runs[x, z].append(y)
        falls.append({'name': name, 'columns_mod': [[x, z, min(v), max(v)] for (x, z), v in sorted(runs.items())]})
    doc = {'building': 'ww_courtyard', 'sr2_cell': 'zoneLabStrandEntrance/cellWaterworksCourtyardMain', 'origin_mod_y100': [int(v) for v in lo], 'size': [int(v) for v in size], 'scale': .7,
           'scale_note': '使用者：「70%」。x = 0.7(SR2x-1378)，y = 100+0.7(SR2y-73)，z = 20-0.7(SR2z+1059)；放進地圖的位置還沒決定。',
           'build_steps': ['python -I scripts/sr2/ww_courtyard_shape.py <SR2 匯出>/…/zoneLabStrandEntrance.glb：構件轉成半格方塊，存 ww_courtyard_shape.npz（只有外形要改時才重跑）', 'python -I scripts/sr2/ww_courtyard_70.py（要先有 ww_corridor.nbt）'],
           'joins': 'ww_corridor：西牆 x -178、z 222..234，走廊地面 82，往上兩級到 84，兩棟沒有共用的格子。其他門洞（5、6、7 號門、樓上大門、圓井頂房間）先開著，等隔壁那棟蓋好再接。水之聖所是 ww_water（x -193 往西）。',
           'note': '結構座標 = mod − origin。機關和落水不放進 nbt（要看全貌：--with-mechs=<檔案>）。海面 y 51 以下是水，池底 y 46；SR2 的海更深，而且和中央涼亭的井底相通，蓋涼亭時再一起決定。',
           'mechs': mechs, 'falls': falls, 'falls_note': 'columns_mod 是 [x, z, 最低 y, 最高 y]，用落水方塊（water level=8）填。',
           'ambient_sounds': [{'sr2_source': n, 'mod': at(*p)} for n, p in sounds],
           'sound_note': 'ambient_sounds 是 SR2 的音源位置，這裡都還沒放音源方塊；水管聲、格柵聲和燈聲由方塊標籤 mcslime:ambience/* 自己播。',
           'pools': pools, 'pools_note': '水只准在 cells_mod 這些格子（check_building.py 會查）。',
           'stand_ins': ['中央大珊瑚：SR2 的六片珊瑚台轉成珊瑚方塊，還沒有薄片零件', '弧形水格柵：露天水圈加四條石路，外圈放 ⌀17 銅環', '球形樹：小的彈跳果樹', '圓壁燈：牆裡的光加 ⌀3 銅環', '長壁燈：膠囊壁燈', '發光電管：一般中水管', '曲面玻璃：方塊玻璃',
                         '方花台、圓花台：暮色磚', '寬葉海草：現有的兩種海草', '黃色手指珊瑚：現有珊瑚加隱形光源', '圓柱：照 SR2 外形用石磚', '水之聖所的圓拱：半徑 2 格的圓角石，拱頂中間平 2 格；SR2 是整個半圓，要有半徑 3 格的零件才做得到', '下層北牆的岩石坡：SR2 的岩石比較陡；這裡做成一格一階，讓掉進海裡的人走得回來'],
           'not_built': ['圓頂上的雕花（只放 ⌀15 銅環）', '海面下的深處', 'SR2 的稜晶光體積（PrismaBarrier 旁的 Cube Light）', '飄著的金色星環（場景檔裡找不到）']}
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(stones.texts(doc), f, ensure_ascii=False, indent=1)
        f.write('\n')


def build():
    random.seed(13)
    st.M, air, hull = shell()
    build_floors()
    hull |= around(st.M)[1]                                   # what the floors and planters cut into the walls has a wall behind it too
    st.M[st.M == CORAL] = AIR                                 # the coral comes back in whole blocks
    st.blocks(hull)
    n = HI - LO
    each = st.M.reshape(n[0], 2, n[1], 2, n[2], 2).transpose(0, 2, 4, 1, 3, 5).reshape(*n, 8)
    ww.INSIDE.update(tuple(p) for p in (np.argwhere(((each == AIR).sum(-1) >= 4) & hull) + LO).tolist())
    ww.INSIDE.difference_update({p for p in ww.INSIDE if p in G and '[' not in G[p]})
    lone()
    for z in (233, 243):                                      # one block at the foot of each pier by the grate
        del G[-157, 84, z]
    rock_slope()
    two_tones()
    recolour(air)
    coral_tower()
    pools()
    s = pipes()
    columns()
    ring(15, (-167, 125, 228), 'down')
    sanctuary_arch()
    mechanisms()
    ww.KEEP.update(MECH)
    keep = lambda *b: ww.KEEP.update((x, y, z) for x in range(b[0], b[1]) for y in range(b[2], b[3]) for z in range(b[4], b[5]))
    keep(-178, -172, 82, 88, 226, 231)                        # ways that stay clear
    keep(-169, -165, 84, 89, 188, 220)
    keep(-155, -151, 84, 90, 246, 266)
    keep(-150, -129, 84, 88, 242, 246)
    keep(-150, -139, 84, 88, 227, 230)
    lamps()
    furniture()
    plants()
    light()
    ww.grates()
    ww.check(s)
    for p in MECH:
        assert p not in G, ('in the way of a mechanism', p, G.get(p), MECH[p])


def main():
    opt = dict(a[2:].split('=', 1) for a in sys.argv[1:] if a.startswith('--'))
    build()
    P = np.array(list(G))
    lo, size = P.min(0), np.ptp(P, 0) + 1
    empty = np.zeros(size, np.int8)
    local = lambda d: {tuple(int(v) for v in np.array(p) - lo): v for p, v in sorted(stones.ours(d).items())}
    sr2_building.write_structure(empty, opt.get('out', OUT), local(G), True)
    if 'with-mechs' in opt:
        sr2_building.write_structure(empty, opt['with-mechs'], local({**G, **MECH}), True)
    write_mechs(opt.get('out', OUT)[:-4] + '_mechs.json', lo, size)
    print(dict(log))
    print('origin', lo.tolist(), 'size', size.tolist(), len(G), 'blocks,', len(MECH), 'cells of mechanisms and falling water left out')


if __name__ == '__main__':
    main()
