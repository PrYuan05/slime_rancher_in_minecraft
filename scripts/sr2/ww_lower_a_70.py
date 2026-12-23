"""The Waterworks' first lower tunnel at 70%, to sr2_bld/ww_lower_a.nbt: the aquarium, the sloping round tunnel, the gatehouse.

SR2's cellWaterworkLowerTunnels (zoneLabStrandEntranceMain_B) is boxes, barrels and rings, so the rooms are cut here from the
sizes measured in the model, in half blocks. Frame and helpers: ww_corridor_70.py, ww_strand_70.py, ww_courtyard_70.py.

  aquarium   x -172..-160, z 166..185, floor 84; door 5 to the main court in the south, a step up to 85. Its west side is glass,
             bent round the north-west corner (radius 11); outside it the tank, x -184..-160, z 152..184, full of water
  tunnel     x -160..-119, middle z 181.5, floor 84 down to 69 half a block at a time, a bench down each side, three rings
  gatehouse  x -119..-96, z 173..190, floor 69, barrel vault (middle y 76, radius 8.5); in the south door 8 to the pavilion between
             two plort statues, in the north door 9 to lower tunnel B, terraced beds in the south-east corner

The main court (ww_courtyard) is there first: no cell belongs to both. The mechanisms are left out of the file and listed in
ww_lower_a_mechs.json; --with-mechs=<file.nbt> also writes a copy that has them, for photos.

Run from the root of the repo: python -I scripts/sr2/ww_lower_a_70.py [--out=<.nbt>] [--with-mechs=<.nbt>]
"""
import sys, os, json, random
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage
import sr2_building, check_building
import ww_corridor_70 as ww
import ww_strand_70 as st
import ww_courtyard_70 as yard
from ww_corridor_70 import G, MECH, POOLS, L, WATER, FLAT, SIX, add, full, put, ivy, kelp, reef, log, ring
from ww_strand_70 import paint, drum, AIR, WALL, STONE, FLOOR, STEEL, SAND, ROCK, DUSK, WET
from ww_courtyard_70 import KIND, PANE, INDIGO, SBLD, round_lamp, tree

OUT = SBLD + 'ww_lower_a.nbt'
LO, HI = np.array((-194, 60, 142)), np.array((-86, 104, 204))
st.LO, st.HI, ww.HI = LO, HI, HI
MID = 181.5                                                  # the middle line of tunnel and gatehouse
RINGS = [(-149, -146), (-142, -139), (-134, -131)]           # the tunnel's three rings, each with a lamp on both sides


# --- the open space ---

def slope(x):
    """the tunnel's floor, before it is cut into half steps"""
    return np.clip(84 - (x + 158.5) * 15 / 33, 69, 84)


def step(x):
    return np.round(2 * slope(np.floor(x) + .5)) / 2


def arch(z, y, mid, spring, r):
    """a round arch on straight legs"""
    return np.where(y < spring, np.abs(z - mid), np.hypot(z - mid, y - spring)) < r


def aquarium(x, z):
    return (x > -172) & (x < -160) & (z > 166) & (z < 185) & ~((x < -161) & (z < 177) & (np.hypot(x + 161, z - 177) > 11))


def tank(x, z):
    return (x > -184) & (x < -160) & (z < 184) & np.where(z < 164, np.hypot(x + 172, z - 164) < 12, True)


def rooms(x, y, z):
    box = lambda x0, x1, y0, y1, z0, z1: (x > x0) & (x < x1) & (y > y0) & (y < y1) & (z > z0) & (z < z1)
    f, dz = slope(x), np.abs(z - MID)
    a = aquarium(x, z) & (y > 84) & (y < 94)
    a = a | (x > -161) & (x < -154) & (y > step(x)) & arch(z, y, MID, 86.5, 4.6)                                # the ring at the tunnel's head
    tube = (dz / 5.4) ** 2 + ((y - f - 4.6) / 5.7) ** 2 < 1
    for x0, x1 in RINGS:
        tube = tube & ~((x > x0) & (x < x1) & ~arch(z, y, MID, slope((x0 + x1) / 2) + 4.6, 4.5))
    a = a | (x > -155) & (x < -124) & (y > step(x)) & tube
    a = a | (x > -125) & (x < -118) & (y > 69) & arch(z, y, MID, 73, 4.6)                                       # and two at its foot, one in the other
    a = a | (x > -121) & (x < -118) & (y > 69) & arch(z, y, MID, 73, 6.6)
    a = a | (x > -119) & (x < -96) & (y > 69) & arch(z, y, MID, 76, 8.5) & ~((np.abs(x + 109) < 1) & (y > 76) & (np.hypot(z - MID, y - 76) > 7.5))
    a = a | box(-107, -100, 69, 78, 164, 174) & arch(x, y, -103.5, 72, 3.5)                                      # door 9
    a = a | box(-113, -106, 69, 78, 189, 191) & arch(x, y, -109.5, 72, 3.5) | box(-112, -107, 69, 74, 190, 198)  # door 8
    return a


ENDS = [(-172, -162, 85, 92, 185, 204), (-108, -99, 66, 80, 142, 166), (-114, -105, 66, 80, 197, 204)]           # where the next building begins: no shell across these


def shell():
    x, y, z = np.meshgrid(*[np.arange(2 * (b - a)) * .5 + .25 + a for a, b in zip(LO, HI)], indexing='ij', sparse=True)
    size = tuple((HI - LO) * 2)
    M = np.full(size, WALL, np.int8)
    dz = np.abs(z - MID)
    M[np.broadcast_to((x > -154) & (x < -125) & (dz < 9) & (y > 60), size)] = INDIGO                             # the tunnel's own wall is SR2's darker brick
    for x0, x1 in RINGS:
        M[np.broadcast_to((x > x0) & (x < x1) & (dz < 9), size)] = WALL
    M[np.broadcast_to((x > -121) & (x < -119) & (dz < 9) & (y > 69) & (y < 82), size) & np.broadcast_to(arch(z, y, MID, 73, 7.6), size)] = INDIGO      # the hollow round the tunnel's foot
    n = HI - LO
    bx, by, bz = np.meshgrid(*[np.arange(a, b) + .5 for a, b in zip(LO, HI)], indexing='ij', sparse=True)
    room = np.broadcast_to(aquarium(bx, bz), n)               # the tank has a wall of its own before the court's
    wet = np.broadcast_to(tank(bx, bz) & (by > 84) & (by < 94), n) & ~room
    flat = np.zeros((3, 3, 3), bool)
    flat[1, 1], flat[:, 1, 1], flat[1, 1, 1] = (0, 0, 0), True, True
    flat[1, 1, 0] = flat[1, 1, 2] = True
    glass = wet & ndimage.binary_dilation(room & (by > 84) & (by < 94), flat) & (bx < -160)
    wet &= ~glass
    big = lambda a: a.repeat(2, 0).repeat(2, 1).repeat(2, 2)
    M[np.broadcast_to(rooms(x, y, z), size)] = AIR
    M[big(np.broadcast_to(room & (by > 84) & (by < 94), n))] = AIR                                               # the bent side in whole blocks, as the glass
    M[big(glass)] = PANE
    M[big(wet)] = WET
    each = M.reshape(n[0], 2, n[1], 2, n[2], 2).transpose(0, 2, 4, 1, 3, 5).reshape(*n, 8)
    near = np.sqrt((np.mgrid[-3:4, -3:4, -3:4] ** 2).sum(0)) < 3.1
    hull = ndimage.binary_dilation((each == AIR).any(-1) | wet, near)
    for x0, x1, y0, y1, z0, z1 in ENDS:
        hull &= ~((bx > x0) & (bx < x1) & (by > y0) & (by < y1) & (bz > z0) & (bz < z1))
    _, P, _, _, _ = check_building.load(SBLD + 'ww_courtyard.nbt')                                               # the court is there first
    P = P + np.array(json.load(open(SBLD + 'ww_courtyard_mechs.json', encoding='utf-8'))['origin_mod_y100']) - LO
    hull[tuple(P[((P >= 0) & (P < n)).all(1)].T)] = False
    return M, hull


# --- floors, benches, beds ---

def build_floors():
    old = [WALL, STONE, DUSK, INDIGO]
    paint(FLOOR, (-176, -154, 82, 84, 162, 189), over=old)
    paint(FLOOR, (-125, -95, 67, 69, 170, 192), over=old)
    paint(FLOOR, (-108, -99, 67, 69, 160, 174), over=old)
    paint(FLOOR, (-113, -106, 67, 69, 189, 199), over=old)
    paint(STONE, (-172, -160, 84, 84.5, 184, 185))                                                               # up to the court, whose floor is 85
    for x in range(-158, -121):                                                                                  # the slope, half a block at a time
        y = float(step(x + .5))
        paint(FLOOR, (x, x + 1, y - 2, y, 176, 187), over=old)
        if -159 < x < -121:
            for z0, z1 in ((175, 179), (184, 188)):                                                              # SR2's benches
                paint(STONE, (x, x + 1, y - 1, y + 1, z0, z1), over=[AIR, FLOOR, INDIGO])
    paint(SAND, (-185, -159, 83, 84, 150, 186), lambda x, y, z: ~aquarium(np.floor(x) + .5, np.floor(z) + .5), over=[*old, FLOOR])                                                        # the tank's floor
    # the gatehouse
    paint(STONE, (-119, -118, 76.5, 77, 173, 174), over=[AIR])
    for b in ((-119, -96, 76.5, 77, 173, 174), (-119, -96, 76.5, 77, 189, 190), (-97, -96, 76.5, 77, 173, 190)):  # a moulding all round
        paint(STONE, b, over=[AIR])
    quarter = lambda r: lambda x, y, z: np.hypot(x + 95, z - 191) < r
    paint(DUSK, (-106, -96, 69, 71, 180, 190), quarter(9), over=[AIR])                                           # the terraced beds
    paint(SAND, (-106, -96, 70, 71, 180, 190), quarter(7.9), over=[DUSK])
    paint(DUSK, (-106, -96, 71, 72, 180, 190), quarter(6.8), over=[AIR])
    paint(SAND, (-106, -96, 71, 72, 180, 190), quarter(5.6), over=[DUSK])
    drum(DUSK, -96.5, 182.5, 3.3, 69, 72, over=[AIR, DUSK, SAND])
    drum(DUSK, -96.5, 177.5, 2.6, 69, 70, over=[AIR])
    for x in (-116, -106):                                                                                       # what the plort statues stand on
        paint(DUSK, (x, x + 3, 69, 70, 187, 190), over=[AIR])
    drum(DUSK, -166.5, 174.5, 2.5, 84, 85)                                                                       # the pogofruit tree's round table
    drum(SAND, -166.5, 174.5, 1.4, 84, 85)


def door_frames():
    """darker stone round the arches"""
    rim = lambda mid, spring, r0, r1: lambda x, y, z: arch(x, y, mid, spring, r1) & ~arch(x, y, mid, spring, r0)
    paint(STONE, (-116, -103, 69, 78, 190, 191), rim(-109.5, 72, 3.5, 4.5), over=[WALL])
    paint(STONE, (-116, -103, 69, 78, 191, 193), over=[WALL])
    paint(STONE, (-110, -97, 69, 78, 172, 173), rim(-103.5, 72, 3.5, 4.5), over=[WALL])
    side = lambda spring, r0, r1: lambda x, y, z: arch(z, y, MID, spring, r1) & ~arch(z, y, MID, spring, r0)
    paint(STONE, (-161, -160, 84, 94, 174, 189), side(86.5, 4.6, 5.6), over=[WALL])
    paint(STONE, (-122, -121, 69, 80, 174, 189), side(73, 4.6, 5.6), over=[WALL, INDIGO])


def tank_ground():
    """what stands in the tank: drifts of sand, SR2's layered rocks, three great cups of coral"""
    def heap(kind, x, z, rx, rz, top):
        for a in range(int(x - rx) - 1, int(x + rx) + 2):
            for b in range(int(z - rz) - 1, int(z + rz) + 2):
                t = 1 - ((a + .5 - x) / rx) ** 2 - ((b + .5 - z) / rz) ** 2
                for y in range(84, 84 + int(round((top - 84) * max(t, 0) ** .6))):
                    if G.get((a, y, b)) == WATER:
                        G[a, y, b] = kind
    heap(KIND[SAND], -182, 164, 5, 11, 87)
    heap(KIND[SAND], -182, 182, 7, 6, 87)
    heap(KIND[SAND], -171, 153, 9, 4, 86)
    heap(KIND[SAND], -163, 163, 4, 3, 86)
    heap(KIND[ROCK], -181.5, 182.5, 2.8, 2.8, 92)
    heap(KIND[ROCK], -183, 176.5, 2.6, 2.6, 88)
    heap(KIND[ROCK], -163.5, 162, 1.8, 1.8, 87)
    for cx, cz, top, r in ((-166.5, 158.5, 92, 4.6), (-178, 161.5, 89, 3.3), (-174.5, 158, 87, 2.4)):               # platformReefCoral03
        for a in range(int(cx - r) - 1, int(cx + r) + 2):
            for b in range(int(cz - r) - 1, int(cz + r) + 2):
                d, t = np.hypot(a + .5 - cx, b + .5 - cz), np.arctan2(b + .5 - cz, a + .5 - cx)
                for y in range(84, top):
                    h = (y + 1 - 84) / (top - 84)
                    edge = max(1.2, r * h ** 1.5) * (1 + .1 * np.sin(5 * t + cx))
                    if d < edge and not (y == top - 1 and d < edge - 1.5) and G.get((a, y, b)) in (WATER, KIND[SAND], KIND[ROCK]):
                        G[a, y, b] = L + 'coral_block'
    mine = {p for p, s in G.items() if s == L + 'coral_block'}
    for p in [p for p in mine if p[1] > 84 and sum(add(p, d) in mine for d in SIX) <= 1]:
        G[p] = WATER
    POOLS['水族箱'] = {p for p, s in G.items() if s == WATER}


def sea_plants():
    tank_ = POOLS['水族箱']
    ground = [p for p in sorted(tank_) if full(add(p, (0, -1, 0))) and G[add(p, (0, -1, 0))] in (KIND[SAND], KIND[ROCK])]
    for p in ground:
        q, k = random.random(), 0
        while add(p, (0, k, 0)) in tank_ and G[add(p, (0, k, 0))] == WATER:
            k += 1
        if q < .07 and k > 3:                                 # tall weed: as SR2's, 3 to 5 high
            n = random.randint(2, min(5, k - 1))
            for i in range(n):
                G[add(p, (0, i, 0))] = 'minecraft:kelp_plant' if i < n - 1 else 'minecraft:kelp[age=25]'
            log['tall weed'] += 1
        elif q < .20:
            G[p] = 'minecraft:seagrass'
        elif q < .30:
            G[p] = L + random.choice(('coral', 'coral_fan', 'anemone')) + '[waterlogged=true]'
            log['corals in water'] += 1
    for p in sorted(tank_):                                   # SR2's water glows blue
        x, y, z = p
        if x % 4 == 0 and z % 4 == 0 and y in (86, 89, 92) and G[p] == WATER:
            G[p] = 'minecraft:light[level=15,waterlogged=true]'
            log['unseen lights in the tank'] += 1


def window():
    """steel round the glass, and SR2's arch before the flat part of it: a quarter of a round bronze frame"""
    panes = {p for p, s in G.items() if s == KIND[PANE]}
    for x, y, z in panes:
        if y in (84, 93) or (x, z) in ((-173, 183), (-173, 176)):
            G[x, y, z] = KIND[STEEL]
    ring(17, (-172, 85, 185), 'east', rows=8, skip={(-172, y, z) for y in range(76, 95) for z in range(185, 195)})


def recolour():
    """courses of darker stone, and the gatehouse's two tones"""
    inside = lambda p: p in ww.INSIDE
    for p, s in list(G.items()):
        if not s.startswith(KIND[WALL]) or not any(inside(add(p, (a, 0, b))) for a, b in FLAT):
            continue
        x, y, z = p
        if y == 84 and x < -153 or x > -119 and y in (69, 71, 76):
            G[p] = KIND[STONE] + s[len(KIND[WALL]):]
        elif x > -119 and (72 <= y < 76 or x >= -96 and y > 76 and np.hypot(z + .5 - MID, y + .5 - 76) < 7.2):         # SR2's darker brick between the pale courses and in the gable
            G[p] = KIND[INDIGO] + s[len(KIND[WALL]):]


def columns():
    for x, z, keep in ((-118, 173, None), (-98, 173, None), (-118, 188, None)):
        ww.pillar(x, z, 69, 76)
    ww.pillar(-98, 188, 72, 76)
    ww.pillar(-162, 166, 84, 94)                              # between glass and wall, and on both sides of the tunnel's head
    ww.pillar(-162, 174, 84, 94)
    ww.pillar(-172, 175, 84, 94)                              # where the glass begins to bend


def lamps():
    for x0, x1 in RINGS:
        y = int(np.floor(slope((x0 + x1) / 2) + 4.6))
        for z, side in ((177, 'south'), (185, 'north')):
            round_lamp(x0 + 1, y, z, side)
    round_lamp(-119, 81, 181, 'east')
    round_lamp(-97, 80, 181, 'west')
    q = (-167, 94, 181)                                       # the round lamp in the aquarium's ceiling
    assert full(q)
    G[q] = 'minecraft:pearlescent_froglight'
    ring(3, (-167, 93, 181), 'down')
    for x, z, y in ((-110, 183, 78), (-110, 179, 78), (-109, 177, 75), (-109, 185, 75)):
        ww.hang(x, z, y)
    G[-167, 93, 184] = f'{L}capsule_lamp[facing=north]'       # over door 5, on the court's wall
    for x, y, z, side in ((-111, 74, 173, 'south'), (-99, 74, 173, 'south'), (-104, 74, 189, 'north'), (-115, 74, 189, 'north')):
        ww.capsule(x, y, z, side)


def beds():
    """what grows in the gatehouse"""
    ripe = 'mcslime:slime_carrot_crop[age=3]'
    for x, y, z in ((-97, 71, 181), (-97, 71, 182), (-97, 71, 183), (-97, 69, 176), (-97, 69, 177), (-97, 69, 178)):
        G[x, y, z] = 'minecraft:coarse_dirt'
        G[x, y + 1, z] = ripe
        ww.INSIDE.discard((x, y, z))
        log['carrots'] += 1
    for x in (-114, -113, -112):                              # the cuberry's trough on the north wall
        G[x, 72, 173] = KIND[DUSK]
    G[-113, 73, 173] = 'mcslime:cuberry_log[axis=y]'
    for a in (-1, 0, 1):
        for b in (0, 1):
            for h in (1, 2) if not a or not b else (1,):
                p = (-113 + a, 73 + h, 173 + b)
                if p not in G and p in ww.INSIDE:
                    G[p] = 'mcslime:cuberry_leaves[distance=1,persistent=true,waterlogged=false]'
    tree(-167, 85, 174, 1)
    ring(5, (-167, 85, 174), 'up')
    ring(7, (-97, 72, 182), 'up')                             # bronze rims, as on SR2's planters
    ring(5, (-97, 70, 177), 'up')


def furniture():
    for q, plant in (((-120.5, 69, 185.5), 'pink'), ((-120.5, 69, 177.5), 'pink')):
        put(q, f'{L}pot_round[plant={plant}]', 2, note='pots')
    put((-159.5, 84, 176.5), 'minecraft:pale_oak_sign[rotation=4,waterlogged=false]', 1, note='danger sign')
    for a in (('_group', -100, 71, 187), ('_group', -99, 69, 174), ('', -121, 69, 174), ('_group', -115, 69, 184), ('_group', -164, 84, 166)):
        st.boulder(*a)


def plants():
    for a in ((-161.5, 169, 3.2, 84, .8), (-161.5, 184, 2.6, 84), (-168, 183, 2, 84), (-116.5, 187, 4, 69), (-103, 176, 3, 69, 1.4), (-99, 181, 3, 69), (-109, 172, 2.4, 69), (-121, 184, 2, 69), (-102.5, 168, 2, 69)):
        ww.sand(*a)
    big = lambda i: L + ('broad_grass' if i % 3 else 'bud_grass')
    for i, q in enumerate(((-161, 84, 170), (-162, 84, 172), (-161, 84, 176), (-161, 84, 183), (-162, 84, 168), (-170, 84, 176), (-115, 69, 186), (-117, 69, 185), (-119, 69, 186), (-100, 71, 184), (-103, 71, 188),
                           (-98, 72, 187), (-99, 72, 189), (-97, 72, 185), (-102, 71, 186), (-104, 69, 184), (-101, 69, 181), (-116, 69, 176), (-100, 69, 174), (-108, 69, 174), (-98, 69, 180))):
        put(q, big(i), 2, note='seaweed')
    for q in ((-162, 84, 169), (-161, 84, 186), (-162, 84, 171), (-118, 69, 184), (-114, 69, 185), (-101, 71, 188), (-98, 72, 186)):       # stand-in for SR2's glowing blue corals
        c = put(q, L + 'coral_fan[waterlogged=false]', 2, note='glowing corals')
        if c:
            G[add(c, (0, 1, 0))] = 'minecraft:light[level=12,waterlogged=false]'
    for x, y, z, h in ((-162, 84, 167, (3, 2)), (-162, 84, 183, (3, 2)), (-119, 69, 187, (2, 3)), (-117, 69, 188, (1, 2)), (-100, 71, 189, (1, 2))):
        reef(x, y, z, h)
    opposite = {'west': 'east', 'east': 'west', 'north': 'south', 'south': 'north'}
    for x, y, z, side, n in ((-161, 93, 168, 'east', (3, 5, 4)), (-161, 91, 175, 'east', (4, 6)), (-161, 92, 188, 'east', (3, 4)), (-97, 81, 185, 'east', (5, 3, 6)), (-97, 76, 187, 'east', (4, 3, 5)), (-100, 76, 189, 'south', (3, 5, 4)),
                             (-104, 76, 189, 'south', (4, 2, 3)), (-116, 76, 189, 'south', (3, 2, 4)), (-118, 79, 176, 'west', (3, 5)), (-108, 76, 173, 'north', (3, 4)), (-149, 85, 185, 'south', (3,))):
        try:
            ivy(*yard.wall_face(x, y, z, opposite[side]), side, n)
        except AssertionError:
            log['no wall: ivy'] += 1
    for x, z in ((-159, 178), (-158, 184), (-156, 180), (-145, 183), (-137, 179), (-130, 184), (-123, 178), (-122, 184), (-120, 180), (-170, 181), (-163, 183), (-103, 188), (-99, 187)):
        y = next((y for y in range(int(step(x + .5)) + 3 if x < -119 else 72, 96) if (x, y, z) in ww.INSIDE and full((x, y + 1, z)) and (x, y, z) not in G), None)
        if y is not None:
            kelp(x, z, y, random.randint(2, 4))


def light():
    """unseen lights through the open space"""
    for p in ((-110, 71, 195), (-104, 71, 168)):               # the two doors' passages
        G[p] = 'minecraft:light[level=13,waterlogged=false]'
    for x, y, z in sorted(ww.INSIDE):
        if x % 6 == 0 and z % 5 == 2 and (y - (int(step(x + .5)) if -160 < x < -119 else 84 if x <= -160 else 69)) in (3, 8, 13) and (x, y, z) not in G and (x, y, z) not in MECH:
            G[x, y, z] = 'minecraft:light[level=13,waterlogged=false]'
            log['unseen lights'] += 1


STATUES = {'boom': (-115, 70, 188), 'angler': (-105, 70, 188)}


def mechanisms():
    """the plort door between its two statues; as in the Sanctuary of Water's door, quarter rounds make the square hole an arch"""
    for z in (191, 193):
        for x, turn in ((-112, 0), (-108, 4)):
            p = (x, 73, z)
            assert p not in G and full(add(p, (0, 1, 0))) and full(add(p, (1 if turn == 4 else -1, 0, 0))), ('arch corner', p)
            G[p] = f'{L}sky_arch_corner[turn={turn}]'
    MECH[-110, 69, 192] = 'mcslime:plort_door[axis=x,open=false]{id:mcslime:plort_door,Width:5,Height:5}'
    for kind, p in STATUES.items():
        MECH[p] = f'mcslime:plort_statue[activated=false,facing=north]{{id:mcslime:plort_statue,Scale:2.2}}'


# --- written down ---

def write_mechs(path, lo, size):
    at = lambda sx, sy, sz: [round(.7 * (sx - 1378), 1), round(100 + .7 * (sy - 73), 1), round(20 - .7 * (sz + 1059), 1)]
    entry = lambda kind, node, mod, sr2, **more: {'kind': kind, 'sr2_node': node, 'struct': [int(a - b) for a, b in zip(mod, lo)] if mod else None, 'mod': list(mod) if mod else None, 'sr2_centre_mod': at(*sr2) if sr2 else None, **more}
    mechs = [
        entry('寶石門 8（Boom＋Angler，往中央涼亭）', 'objLabyrinthPlortDoor01_waterworks', (-110, 69, 192), (1222, 28.75, -1307.5), block='mcslime:plort_door[axis=x]（5×5）', cells='x=-112..-108、y=69..73、z=192，mod／struct 是最下面一排的中間。前後兩面（z=191、193）上角各有圓角石 labyrinth_sky_arch_corner，不是門的一部分',
              gate='gate:ww_lower_a_pavilion', note='兩座雕像都餵過才開。nbt 裡門洞是空的。'),
        entry('寶石雕像 Boom', 'PlortSwitch_boom', STATUES['boom'], (1215.3, 31.1, -1300.8), required_species='boom', required_parts='boom,angler', block='mcslime:plort_statue[facing=north]（Scale 2.2）', gate='gate:ww_lower_a_pavilion'),
        entry('寶石雕像 Angler', 'PlortSwitch_angler_Waterworks', STATUES['angler'], (1228.2, 31.1, -1301), required_species='angler', required_parts='boom,angler', block='mcslime:plort_statue[facing=north]（Scale 2.2）', gate='gate:ww_lower_a_pavilion'),
        entry('稜晶不穩定場 1（水族廳）', 'StabilizingFieldSpawner (1)', (-167, 91, 181), None, block='缺', note='SR2 在這裡生出不穩定稜晶場，直徑約 3 格。出現的條件查不到。'),
        entry('稜晶不穩定場 2（門房東南花台上）', 'StabilizingFieldSpawner', (-100, 76, 181), None, block='缺', note='同上。'),
        entry('門 5（主中庭）', 'PrismaBarrier', None, (1140, 51.75, -1307), block='門洞和稜晶簾幕在 ww_courtyard', note='兩棟在 z 185 相接，這一棟的地面 84，半格階到主中庭的 85。'),
        entry('門 9（往下層隧道 B）', 'labyArchway01B_0 (1)', None, (1229, 29.25, -1267), block='沒有門，一直開著', note='門洞 x -107..-101、y 69..75，走道做到 z 166。'),
    ]
    sounds = [('envLabAquarium', (1132, 57, -1276)), ('envLabAquarium', (1128, 57, -1262))]
    tank_ = POOLS['水族箱']
    pools = []
    for y in sorted({p[1] for p in tank_}):                   # check_building.py wants one entry a layer
        c = {p for p in tank_ if p[1] == y}
        rim = {add(p, (a, 0, b)) for p in c for a, b in FLAT} - c
        pools.append({'name': f'水族箱 y{y}', 'surface_y': round(y + .89, 2), 'rim_top_y': min(y + (2 if add(q, (0, 1, 0)) in G else 1) for q in rim), 'cells_mod': [list(p) for p in sorted(c)]})
    doc = {'building': 'ww_lower_a', 'sr2_cell': 'zoneLabStrandEntranceMain_B/cellWaterworkLowerTunnels', 'origin_mod_y100': [int(v) for v in lo], 'size': [int(v) for v in size], 'scale': .7,
           'scale_note': '使用者：「70%」。x = 0.7(SR2x-1378)，y = 100+0.7(SR2y-73)，z = 20-0.7(SR2z+1059)；放進地圖的位置還沒決定。',
           'build_steps': ['python -I scripts/sr2/ww_lower_a_70.py（要先有 ww_courtyard.nbt）'],
           'joins': 'ww_courtyard：5 號門，z 185，兩棟沒有共用的格子。門 8、門 9 先開著，等隔壁那棟蓋好再接。',
           'note': '結構座標 = mod − origin。機關不放進 nbt（要看全貌：--with-mechs=<檔案>）。水族箱是真的水，從地面 84 灌滿到天花板 94。',
           'mechs': mechs, 'falls': [],
           'ambient_sounds': [{'sr2_source': n, 'mod': at(*p)} for n, p in sounds],
           'sound_note': 'SR2 這裡有 2 個水族廳音源；位置是估的，還沒放音源方塊。',
           'pools': pools, 'pools_note': '水只准在 cells_mod 這些格子（check_building.py 會查）。',
           'stand_ins': ['彎玻璃：方塊玻璃（terrarium_glass）排成半徑 11 格的弧', '玻璃前的拱形窗框：⌀17 銅環的四分之一', '水族箱裡的高海草：原版海帶和海草，SR2 是藍綠色的寬葉', '水族箱裡的珊瑚台：珊瑚方塊', '藍色發光珊瑚球（bushReef02）：珊瑚扇加隱形光源',
                         '紅色手指珊瑚（treeReef）：現有珊瑚方塊疊起來', '危險牌（objSign01）：原版蒼白橡木告示牌，沒有圖案', '圓壁燈、天花圓燈：牆裡的光加 ⌀3 銅環', '長壁燈：膠囊壁燈', '拱頂和圓環：半格階梯，SR2 是平滑的圓', '紅蘿蔔田、方塊莓樹：直接種在花台上，沒有銅框花盆'],
           'not_built': ['東牆上半部的破損石磚', '水族箱裡後方的整圈石拱（只做成平的箱壁）', '地上的水漬貼花']}
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(doc, f, ensure_ascii=False, indent=1)
        f.write('\n')


def build():
    random.seed(14)
    st.M, hull = shell()
    build_floors()
    door_frames()
    st.blocks(hull)
    n = HI - LO
    each = st.M.reshape(n[0], 2, n[1], 2, n[2], 2).transpose(0, 2, 4, 1, 3, 5).reshape(*n, 8)
    ww.INSIDE.update(tuple(p) for p in (np.argwhere(((each == AIR).sum(-1) >= 4) & hull) + LO).tolist())
    ww.INSIDE.difference_update({p for p in ww.INSIDE if p in G and '[' not in G[p]})
    recolour()
    tank_ground()
    window()
    columns()
    mechanisms()
    ww.KEEP.update(MECH)
    keep = lambda *b: ww.KEEP.update((x, y, z) for x in range(b[0], b[1]) for y in range(b[2], b[3]) for z in range(b[4], b[5]))
    keep(-169, -164, 84, 88, 177, 186)                        # ways that stay clear
    keep(-164, -119, 69, 90, 179, 184)
    keep(-119, -106, 69, 73, 179, 184)
    keep(-113, -106, 69, 75, 181, 198)
    keep(-107, -100, 69, 75, 164, 182)
    beds()
    lamps()
    furniture()
    plants()
    sea_plants()
    light()
    for x, y, z in sorted(POOLS['水族箱']):
        for d in SIX:
            q = add((x, y, z), d)
            assert q in POOLS['水族箱'] or full(q), ('the tank would leak', (x, y, z), q, G.get(q))
    for p in MECH:
        assert p not in G, ('in the way of a mechanism', p, G.get(p), MECH[p])


def main():
    opt = dict(a[2:].split('=', 1) for a in sys.argv[1:] if a.startswith('--'))
    build()
    P = np.array(list(G))
    lo, size = P.min(0), np.ptp(P, 0) + 1
    empty = np.zeros(size, np.int8)
    local = lambda d: {tuple(int(v) for v in np.array(p) - lo): v for p, v in sorted(d.items())}
    sr2_building.write_structure(empty, opt.get('out', OUT), local(G), True)
    if 'with-mechs' in opt:
        sr2_building.write_structure(empty, opt['with-mechs'], local({**G, **MECH}), True)
    write_mechs(opt.get('out', OUT)[:-4] + '_mechs.json', lo, size)
    print(dict(log))
    print('origin', lo.tolist(), 'size', size.tolist(), len(G), 'blocks,', len(MECH), 'cells of mechanisms left out')


if __name__ == '__main__':
    main()
