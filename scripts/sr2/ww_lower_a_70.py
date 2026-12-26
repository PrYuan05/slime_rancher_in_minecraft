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
import ww_stones as stones
import ww_corridor_70 as ww
import ww_strand_70 as st
import ww_courtyard_70 as yard
import ww_lining as lin
from ww_lining import Round
from ww_corridor_70 import G, MECH, POOLS, L, WATER, FLAT, SIX, add, full, put, ivy, kelp, reef, log, ring
from ww_strand_70 import paint, drum, AIR, WALL, STONE, FLOOR, STEEL, SAND, ROCK, DUSK, WET
from ww_courtyard_70 import KIND, PANE, INDIGO, SBLD, round_lamp, tree

OUT = SBLD + 'ww_lower_a.nbt'
LO, HI = np.array((-194, 60, 142)), np.array((-86, 104, 204))
st.LO, st.HI, ww.HI = LO, HI, HI
MID = 181.5                                                  # the middle line of tunnel and gatehouse
RINGS = [(-149, -146), (-142, -139), (-134, -131)]           # the tunnel's three rings, each with a lamp on both sides
CORNER = (-161, 177)                                         # the middle of the bent glass, radius 11


# --- the open space ---

def slope(x):
    """the tunnel's floor, before it is cut into half steps: one block down in two, SR2's is 24.4 degrees and this 26.6"""
    return np.clip(84 - (x + 156) / 2, 69, 84)


def step(x):
    return np.floor(2 * slope(np.floor(x) + .5) + .501) / 2


def seat(x, z):
    """the floor, or the top of the bench there"""
    return step(x) + ((x > -157) & (x < -124) & (np.abs(z - MID) > 2.5))


def aquarium(x, z):
    return (x > -172) & (x < -160) & (z > 166) & (z < 185) & ~((x < CORNER[0]) & (z < CORNER[1]) & (np.hypot(x - CORNER[0], z - CORNER[1]) > 11))


def tank(x, z):
    return (x > -184) & (x < -160) & (z < 184) & np.where(z < 164, np.hypot(x + 172, z - 164) < 12, True)


def rounds():
    """every round opening: SR2's cylinder, its rings, the barrel vault, the arches of the doors, the bent glass"""
    ring = dict(tone=10, long=3)
    out = [Round('head', (-160, 86.5, MID), (1, 0, 0), 'x', 4.5, -160, -157, 12, **ring)]
    mids = [-157] + [v for r in RINGS for v in r] + [-124]
    for x0, x1 in zip(mids[::2], mids[1::2]):
        out.append(Round('tube', (-156, 88.5, MID), (2, -1, 0), 'x', 5.5, x0, x1, 10, tone=-10, half=False, low=-.72))       # SR2's tunnel is a shade darker than its rings
    for x0, x1 in RINGS:
        y = np.floor(slope((x0 + x1) / 2) + 4.5) + .5
        out.append(Round('ring', (x0, y, MID), (1, 0, 0), 'x', 4.5, x0, x1, 12, **ring))
    out += [Round('foot', (-124, 72.5, MID), (1, 0, 0), 'x', 4.5, -124, -121, 12, **ring), Round('recess', (-121, 72.5, MID), (1, 0, 0), 'x', 6.5, -121, -119, 180 / 21, long=2),
            Round('vault', (-119, 75.5, MID), (1, 0, 0), 'x', 8.5, -119, -110, 180 / 27), Round('rib', (-110, 75.5, MID), (1, 0, 0), 'x', 7.5, -110, -108, 7.5, leg=8.5), Round('vault', (-108, 75.5, MID), (1, 0, 0), 'x', 8.5, -108, -96, 180 / 27),
            Round('door 9', (-103.5, 71.5, 164), (0, 0, 1), 'z', 3.5, 164, 173, 15), Round('door 8, outer', (-109.5, 71.5, 190), (0, 0, 1), 'z', 3.5, 190, 191, 15, long=1),
            Round('door 8, inner', (-109.5, 71.5, 191), (0, 0, 1), 'z', 2.5, 191, 192, 22.5, long=1), Round('door 8, back', (-109.5, 71.5, 193), (0, 0, 1), 'z', 2.5, 193, 194, 22.5, long=1)]
    return out


def bent():
    return Round('glass', (*CORNER[:1], 84, CORNER[1]), (0, 1, 0), 'y', 11, 84, 94, 5.625, half=False, glass=True, long=1, when=lambda x, y, z: (x < CORNER[0]) & (z < CORNER[1]))


def planters():
    """the round beds and tables that stand on the floor"""
    room = lambda x, y, z: (x < -96) & (z < 190)
    up = (0, 1, 0)
    stand = dict(half=False, solid='in', long=1)
    return [Round('table', (-166.5, 84, 174.5), up, 'y', 2.5, 84, 85, 22.5, **stand),
            Round('bed', (-95, 69, 191), up, 'y', 9, 69, 71, 360 / 57, when=room, **stand), Round('upper bed', (-95, 71, 191), up, 'y', 6.8, 71, 72, 360 / 43, when=room, **stand),
            Round('drum', (-96.5, 69, 182.5), up, 'y', 3.3, 69, 72, 360 / 21, when=room, **stand), Round('low drum', (-96.5, 69, 177.5), up, 'y', 2.6, 69, 70, 360 / 17, when=room, **stand)]


def in_planter(x, y, z):
    p = np.stack(np.broadcast_arrays(x, y, z), -1).astype(float)
    return np.any([o.within(p) for o in BEDS], 0)


def set_planters():
    cut, whole = lin.classify(BEDS, lambda p: np.zeros(p.shape[:-1], bool), (-171, 69, 170), (-96, 86, 190))
    for c in whole:
        G[c] = KIND[SAND] if add(c, (0, 1, 0)) not in whole and add(c, (0, 1, 0)) not in cut else KIND[DUSK]
        ww.INSIDE.discard(c)
    for c in cut:
        if c in CUT or c in G:                                # the statue's plinth, a pillar
            log['planter cells under something'] += 1
            continue
        CUT[c] = 'planter'
        G[c] = KIND[DUSK]                                     # for now
        ww.INSIDE.discard(c)
    ww.KEEP.update(q for q in (add(c, (0, 1, 0)) for c in cut) if q not in cut and q not in whole)      # its rim is not a whole block to stand on


OPEN = rounds()
BEDS = planters()


def flat(x, y, z):
    """the open space with flat sides"""
    box = lambda x0, x1, y0, y1, z0, z1: (x > x0) & (x < x1) & (y > y0) & (y < y1) & (z > z0) & (z < z1)
    return aquarium(x, z) & (y > 84) & (y < 94) | box(-112, -107, 60, 74, 194, 198) | box(-112, -107, 60, 74, 192, 193)      # the plort door stands in a slot of its own, 5 x 5


def hollow(x, y, z):
    """open, were there no floors"""
    a = np.array(np.broadcast_to(flat(x, y, z), np.broadcast_shapes(np.shape(x), np.shape(y), np.shape(z))))
    grid = a.ndim == 3 and np.size(x) == a.shape[0] and np.size(y) == a.shape[1] and np.size(z) == a.shape[2]
    for o in OPEN:
        s = (slice(None),) * a.ndim
        v = (x, y, z)
        if grid:                                              # only the box round it
            v = [np.ravel(w) for w in v]
            s = tuple(slice(*np.searchsorted(w, (lo, hi))) for w, lo, hi in zip(v, *o.reach()))
            v = np.meshgrid(*[w[t] for w, t in zip(v, s)], indexing='ij')
        a[s] |= o.within(np.stack(np.broadcast_arrays(*v), -1).astype(float))
    return a


def rooms(x, y, z):
    return hollow(x, y, z) & (y > np.where(x < -160, 84, step(x)))


ENDS = [(-172, -162, 85, 92, 185, 204), (-108, -99, 66, 80, 142, 166), (-114, -105, 66, 80, 197, 204)]           # where the next building begins: no shell across these


CUT = {}                                                     # cells the edge of something round runs through -> which kind


def shell():
    x, y, z = np.meshgrid(*[np.arange(2 * (b - a)) * .5 + .25 + a for a, b in zip(LO, HI)], indexing='ij', sparse=True)
    size = tuple((HI - LO) * 2)
    M = np.full(size, WALL, np.int8)
    n = HI - LO
    bx, by, bz = np.meshgrid(*[np.arange(a, b) + .5 for a, b in zip(LO, HI)], indexing='ij', sparse=True)
    room = np.broadcast_to(aquarium(bx, bz) & (by > 84) & (by < 94), n).copy()
    cut, _ = lin.classify([bent()], lambda p: aquarium(p[..., 0], p[..., 2]) & (p[..., 1] > 84) & (p[..., 1] < 94), (-174, 84, 164), (-159, 94, 178))
    CUT.update({c: 'glass' for c in cut})
    for x_, y_, z_ in cut:
        room[tuple(np.array((x_, y_, z_)) - LO)] = False
    wet = np.broadcast_to(tank(bx, bz) & (by > 84) & (by < 94), n) & ~np.broadcast_to(aquarium(bx, bz) & (by > 84) & (by < 94), n)
    for c in cut:
        wet[tuple(np.array(c) - LO)] = False
    flat_ = np.zeros((3, 3, 3), bool)
    flat_[:, 1, 1] = flat_[1, 1, :] = True
    pane = wet & ndimage.binary_dilation(room, flat_) & (bx < -160)                                              # the glass with flat sides: the west and the north
    wet &= ~pane
    CUT.update({tuple(int(v) for v in p + LO): 'pane' for p in np.argwhere(pane)})
    big = lambda a: a.repeat(2, 0).repeat(2, 1).repeat(2, 2)
    M[np.broadcast_to(rooms(x, y, z), size)] = AIR
    M[big(room)] = AIR
    stone, _ = lin.classify([o for o in OPEN], lambda p: flat(p[..., 0], p[..., 1], p[..., 2]), (-162, 68, 160), (-95, 98, 200))
    for c in stone:
        top = float(seat(c[0] + .5, c[2] + .5)) if -160 <= c[0] < -119 else 69
        if c[1] + 1 > top:
            CUT[c] = 'stone'
    for c in CUT:
        s = tuple(slice(2 * int(v), 2 * int(v) + 2) for v in np.array(c) - LO)
        M[s] = WALL                                           # for now; its part takes the place at the end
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


def low(x, z):
    """the floor or the bench there"""
    return float(seat(x + .5, z + .5)) if -157 <= x < -124 else 84 if x < -157 else 69


def linings():
    """the parts, once everything else stands"""
    legs, jambs = [], []
    for o in OPEN:                                            # the straight legs under the frames
        if o.name == 'rib':
            continue
        for t, way in FRAMES[o.name](o) if o.name in FRAMES else ():
            face = {('x', -1): 'west', ('x', 1): 'east', ('z', -1): 'north', ('z', 1): 'south'}[o.run, way]
            layer = int(t) if way < 0 else int(t) - 1
            top = int(np.floor(o.at[1]))                      # the arch springs from the middle of this cell
            last = round(180 / o.step) - 1                    # the arch's last stone; a leg's top stands out the other way than the stone on it
            for s in (-1, 1):
                across = int(np.floor((o.at[2] if o.run == 'x' else o.at[0]) + s * (o.r + .5)))
                stone = last if s * o.side[2 if o.run == 'x' else 0] < 0 else 0
                inner = {('x', -1): 'south', ('x', 1): 'north', ('z', -1): 'east', ('z', 1): 'west'}[o.run, s]
                for y in range(68, top + 1):
                    c = (layer, y, across) if o.run == 'x' else (across, y, layer)
                    if y + 1 <= low(c[0], c[2]):
                        continue
                    front = add(c, lin.WAY[face])
                    foot = int(min(max(low(front[0], front[2]) - y, 0), 1) * 16)
                    head = 16 if y < top else 8
                    if foot < head and not (full(front) and front not in CUT):      # not where a block stands before it
                        legs.append((c, face, y, o.tone, foot, head, 2 - (top - y + stone) % 2))
                    if (c, inner) not in [v[:2] for v in jambs]:
                        jambs.append((c, inner, y, o.tone))
                    CUT.setdefault(c, 'leg')
    for o in OPEN:
        if o.name in ('ring', 'head', 'foot'):                # between a ring's two faces
            for y in range(68, int(np.floor(o.at[1])) + 1):
                for z, inner in ((176, 'south'), (186, 'north')):
                    c = (int(o.t0) + 1, y, z)
                    if y + 1 > low(c[0], z):
                        CUT.setdefault(c, 'leg')
                        jambs.append((c, inner, y, o.tone))
    L_ = lin.Lining(set(CUT))
    for c, face, y, tone, foot, head, out in legs:
        L_.leg(c, face, y, 'pale', tone, foot, head, out)
    for c, inner, y, tone in jambs:
        L_.jamb(c, inner, y, 'pale', tone)
    for o in OPEN:
        L_.pieces(o)
        for t, way in FRAMES[o.name](o) if o.name in FRAMES else ():
            L_.frame(o, t, way)
        if o.name in ('door 8, inner', 'door 8, back'):       # their backs, seen in the plort door's slot when it is open
            L_.frame(o, *((o.t1, 1) if o.name == 'door 8, inner' else (o.t0, -1)), sunk=True)
    L_.pieces(bent())
    window(L_)
    for c, (turn, move) in ROUND_LAMPS.items():
        L_.graft(c, 'labyrinth_ceiling_lamp/turn0_0', turn, move)
    for c in CHAINS:
        L_.graft(c, 'labyrinth_lamp_chain')
    under = lambda o, q: any(b is not o and b.within(np.array((q[0], (o.t0 + o.t1) / 2, q[2])), -.05) for b in BEDS)
    for o in BEDS:
        L_.pieces(o, under)
    L_.tops(BEDS)
    stone = [c for c in CUT if CUT[c] in ('stone', 'leg')]
    bits = lin.solid_bits(stone, lambda p: hollow(p[..., 0], p[..., 1], p[..., 2]))
    bits.update(lin.solid_bits([c for c in CUT if CUT[c] == 'glass'], lambda p: aquarium(p[..., 0], p[..., 2])))
    bits.update(lin.solid_bits([c for c in CUT if CUT[c] == 'planter'], lambda p: ~in_planter(p[..., 0], p[..., 1], p[..., 2])))
    for c in stone:
        x, y, z = c
        if -157 <= x < -124:
            top, kind = float(seat(x + .5, z + .5)), 'stone' if abs(z + .5 - MID) > 2.5 else 'floor'
            if y < top < y + 1 and bits[c] & sum(1 << j for j in range(64) if j // 4 % 4 < 2) != sum(1 << j for j in range(64) if j // 4 % 4 < 2):
                L_.floor(c, kind)
                bits[c] |= sum(1 << j for j in range(64) if j // 4 % 4 < 2)
    for c, kind in CUT.items():
        G[c] = lin.part(L_.els[c], bits[c] if c in bits else (1 << 64) - 1, 'lamp' if c in ROUND_LAMPS else 'glass' if kind in ('glass', 'pane') else 'stone')
        log['cells of round lining'] += 1
        if not L_.els[c]:
            log['of them with nothing drawn'] += 1
    if L_.lost:
        log['pieces with no cell to be in'] = len(L_.lost)
        print('lost', L_.lost[:12])


ROUND_LAMPS, CHAINS = {}, set()
FRAMES = {'rib': lambda o: [(o.t0, -1), (o.t1, 1)], 'head': lambda o: [(o.t0, -1), (o.t1, 1)], 'ring': lambda o: [(o.t0, -1), (o.t1, 1)], 'foot': lambda o: [(o.t0, -1), (o.t1, 1)], 'recess': lambda o: [(o.t1, 1)],
          'door 9': lambda o: [(o.t1, 1)], 'door 8, outer': lambda o: [(o.t0, -1)], 'door 8, inner': lambda o: [(o.t0, -1)], 'door 8, back': lambda o: [(o.t1, 1)]}


# --- floors, benches, beds ---

def build_floors():
    old = [WALL, STONE, DUSK, INDIGO]
    paint(FLOOR, (-176, -154, 82, 84, 162, 189), over=old)
    paint(FLOOR, (-125, -95, 67, 69, 170, 192), over=old)
    paint(FLOOR, (-108, -99, 67, 69, 160, 174), over=old)
    paint(FLOOR, (-113, -106, 67, 69, 189, 199), over=old)
    paint(STONE, (-172, -160, 84, 84.5, 184, 185))                                                               # up to the court, whose floor is 85
    for x in range(-157, -121):                                                                                  # the slope, half a block at a time
        y = float(step(x + .5))
        paint(FLOOR, (x, x + 1, y - 2, y, 176, 187), over=old)
        if x < -124:
            for z0, z1 in ((175, 179), (184, 188)):                                                              # SR2's benches
                paint(STONE, (x, x + 1, y - 1, y + 1, z0, z1), over=[AIR, FLOOR])
    paint(SAND, (-185, -159, 83, 84, 150, 186), lambda x, y, z: ~aquarium(np.floor(x) + .5, np.floor(z) + .5), over=[*old, FLOOR])                                                        # the tank's floor
    # the gatehouse
    for b in ((-119, -114, 75.5, 76, 189, 190), (-105, -96, 75.5, 76, 189, 190), (-119, -108, 75.5, 76, 173, 174), (-99, -96, 75.5, 76, 173, 174), (-97, -96, 75.5, 76, 174, 189)):      # a moulding all round, but over the doors
        paint(STONE, b, over=[AIR])
    for x in (-116, -106):                                                                                       # what the plort statues stand on
        paint(DUSK, (x, x + 3, 69, 70, 187, 190), over=[AIR])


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


def window(L_):
    """the flat glass, and dark steel round all of it with SR2's arch before the western side"""
    steel = lambda t: f'steel_{t}'
    def bar(c, lo, hi, tones):
        L_.els[c].append({'from': lo, 'to': hi, 'shade_direction_override': 'up', 'faces': {f: {'uv': [4, 4, 5, 5], 'texture': '#' + steel(t)} for f, t in zip(('up', 'down', 'north', 'south', 'west', 'east'), tones)}})
    tones = ('light', 'deep', 'mid', 'mid', 'dark', 'dark')
    for (x, y, z), kind in CUT.items():
        if kind != 'pane':
            continue
        west = aquarium(x + 1.5, z + .5)                      # the room lies to the east of it, or else to the south
        f = {'uv': [7, 7, 8, 8], 'texture': '#pane'}
        if west:
            L_.els[x, y, z].append({'from': [15, 0, 0], 'to': [16, 16, 16], 'shade_direction_override': 'up', 'faces': {'east': f, 'west': f}})
        else:
            L_.els[x, y, z].append({'from': [0, 0, 15], 'to': [16, 16, 16], 'shade_direction_override': 'up', 'faces': {'north': f, 'south': f}})
        for lo, hi in (((0, 8),) if y == 84 else ()) + (((8, 16),) if y == 93 else ()):
            out = 16 if full((x + 1, y, z) if west else (x, y, z + 1)) else 19          # flush where a pillar's foot stands before it
            bar((x, y, z), [13, lo, 0] if west else [0, lo, 13], [out, hi, 16] if west else [16, hi, out], tones)
            if out == 16:
                del L_.els[x, y, z][-1]['faces']['east' if west else 'south']
    o = bent()
    for i in range(64):
        phi = np.radians((i + .5) * 5.625)
        out = np.cos(phi) * o.side + np.sin(phi) * o.up
        q = o.at + out * o.r
        if not o.when(q[0], 0, q[2]):
            continue
        Q = np.stack([np.cross((0, 1., 0), out), (0, 1., 0), out], 1)
        wide = int(np.ceil(2 * (o.r * 16 + 3) * np.tan(np.radians(2.8125))))
        for y in (84.25, 93.75):
            base = o.at * 16 + np.array((0, (y - 84) * 16, 0))
            L_.box(base + out * o.r * 16, Q, (wide, 8, 6), {f: {'uv': [4, 4, 5, 5], 'texture': '#' + steel(t)} for f, t in (('up', 'light'), ('down', 'deep'), ('south', 'dark'), ('north', 'mid'))}, base + out * (o.r * 16 - 1))
    for i in range(12):                                       # labyTrim_arch01: a quarter circle, from the corner's foot up to the door's side
        phi = np.radians((i + .5) * 7.5)
        out = np.array((0, np.sin(phi), -np.cos(phi)))
        Q = np.stack([(1., 0, 0), out, np.cross((1., 0, 0), out)], 1)
        R = 8.4 * 16
        mid = np.array((-172 * 16 - 1 + (5 + i % 2) / 2, 84.5 * 16, 185 * 16)) + out * R
        L_.box(mid, Q, (5 + i % 2, 7, int(np.ceil(2 * (R + 3.5) * np.tan(np.radians(3.75))))), {f: {'uv': [4, 4, 5, 5], 'texture': '#' + steel(t)} for f, t in (('east', 'mid'), ('up', 'light'), ('down', 'dark'))}, mid - np.array((9, 0, 0)))


def recolour():
    """courses of darker stone, and the gatehouse's two tones"""
    inside = lambda p: p in ww.INSIDE
    for p, s in list(G.items()):
        gable = p[0] == -96 and p[1] >= 76 and np.hypot(p[2] + .5 - MID, p[1] + .5 - 75.5) < 9.6
        if not s.startswith(KIND[WALL]) or not gable and not any(inside(add(p, (a, 0, b))) for a, b in FLAT):
            continue
        x, y, z = p
        if y == 84 and x < -160 or x > -119 and y in (69, 71):
            G[p] = KIND[STONE] + s[len(KIND[WALL]):]
        elif x > -119 and (72 <= y < 75 or gable):         # SR2's darker brick between the pale courses and in the gable
            G[p] = KIND[INDIGO] + s[len(KIND[WALL]):]


def columns():
    for x, z, keep in ((-118, 173, None), (-98, 173, None), (-118, 188, None)):
        ww.pillar(x, z, 69, 76)
    ww.pillar(-98, 188, 72, 76)
    ww.pillar(-162, 166, 84, 94)                              # between glass and wall, and on both sides of the tunnel's head
    ww.pillar(-162, 174, 84, 94)
    ww.pillar(-172, 175, 84, 94)                              # where the glass begins to bend


def lamps():
    for o in OPEN:
        if o.name == 'ring':                                  # labyLampWall03, let into the ring's sides
            y = int(np.floor(o.at[1]))
            for z, k in ((176, 1), (186, -1)):
                c = (int(o.t0) + 1, y, z)
                CUT.setdefault(c, 'leg')
                ROUND_LAMPS[c] = (lin.about('x', 90 * k), (0, 0, k * 10.5))
    round_lamp(-119, 81, 181, 'east')
    round_lamp(-97, 80, 181, 'west')
    q = (-167, 94, 181)                                       # the round lamp in the aquarium's ceiling
    assert full(q)
    G[q] = 'minecraft:pearlescent_froglight'
    ring(3, (-167, 93, 181), 'down')
    for x, z, y in ((-111, 183, 77), (-111, 179, 77), (-107, 177, 75), (-107, 185, 75)):
        ww.hang(x, z, y)
        top = y
        while (x, top, z) not in CUT:
            top += 1
        CHAINS.add((x, top, z))
        G[x, top - 1, z] = f'{L}lamp_chain[piece=rod]'
    G[-167, 93, 184] = f'{L}capsule_lamp[facing=north]'       # over door 5, on the court's wall
    for x, y, z, side in ((-112, 73, 173, 'south'), (-99, 73, 173, 'south'), (-104, 73, 189, 'north'), (-115, 73, 189, 'north')):
        ww.capsule(x, y, z, side)


def beds():
    """what grows in the gatehouse"""
    ripe = 'mcslime:slime_carrot_crop[age=3]'
    for x, y, z in ((-97, 71, 181), (-97, 71, 182), (-97, 71, 183), (-97, 69, 176), (-97, 69, 177), (-97, 69, 178)):
        if CUT.get((x, y, z)):
            log['no room: carrot'] += 1
            continue
        G[x, y, z] = 'minecraft:coarse_dirt'
        G[x, y + 1, z] = ripe
        log['carrots'] += 1
    for x in (-114, -113, -112):                              # the cuberry's trough on the north wall
        G[x, 72, 173] = KIND[DUSK]
    G[-113, 73, 173] = 'mcslime:cuberry_log[axis=y]'
    for a in (-1, 0, 1):
        for b in (0, 1):
            for h in (1, 2) if not a or not b else (1,):
                p = (-113 + a, 73 + h, 173 + b)
                if p not in G and p in ww.INSIDE:
                    G[p] = 'mcslime:cuberry_leaves[age=0]'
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
    ww.full, whole = lambda p: whole(p) and p not in CUT, ww.full
    for x, z in ((-159, 178), (-158, 184), (-156, 180), (-145, 183), (-137, 179), (-130, 184), (-123, 178), (-122, 184), (-120, 180), (-170, 181), (-163, 183), (-103, 188), (-99, 187)):
        y = next((y for y in range(int(step(x + .5)) + 3 if x < -119 else 72, 96) if (x, y, z) in ww.INSIDE and ww.full((x, y + 1, z)) and (x, y, z) not in G), None)
        if y is not None:
            kelp(x, z, y, random.randint(2, 4))
    ww.full = whole


def light():
    """unseen lights through the open space"""
    for p in ((-110, 71, 195), (-104, 71, 168)):               # the two doors' passages
        G[p] = 'minecraft:light[level=13,waterlogged=false]'
    for x, y, z in sorted(ww.INSIDE):
        if x % 6 == 0 and z % 5 == 2 and (y - (int(step(x + .5)) if -160 < x < -119 else 84 if x <= -160 else 69)) in (3, 8, 13) and (x, y, z) not in G and (x, y, z) not in MECH and not (-112 <= x <= -108 and z == 192):
            G[x, y, z] = 'minecraft:light[level=13,waterlogged=false]'
            log['unseen lights'] += 1


STATUES = {'boom': (-115, 70, 188), 'angler': (-105, 70, 188)}


def mechanisms():
    """the plort door between its two statues; as in the Sanctuary of Water's door, quarter rounds make the square hole an arch"""
    MECH[-110, 69, 192] = 'mcslime:plort_door[axis=x,open=false]{id:mcslime:plort_door,Width:5,Height:5}'
    for kind, p in STATUES.items():
        MECH[p] = f'mcslime:plort_statue[activated=false,facing=north]{{id:mcslime:plort_statue,Scale:2.2}}'


# --- written down ---

def write_mechs(path, lo, size):
    at = lambda sx, sy, sz: [round(.7 * (sx - 1378), 1), round(100 + .7 * (sy - 73), 1), round(20 - .7 * (sz + 1059), 1)]
    entry = lambda kind, node, mod, sr2, **more: {'kind': kind, 'sr2_node': node, 'struct': [int(a - b) for a, b in zip(mod, lo)] if mod else None, 'mod': list(mod) if mod else None, 'sr2_centre_mod': at(*sr2) if sr2 else None, **more}
    mechs = [
        entry('寶石門 8（Boom＋Angler，往中央涼亭）', 'objLabyrinthPlortDoor01_waterworks', (-110, 69, 192), (1222, 28.75, -1307.5), block='mcslime:plort_door[axis=x]（5×5）', cells='x=-112..-108、y=69..73、z=192，mod／struct 是最下面一排的中間。前後兩面（z=191、193）是圓拱，不是門的一部分',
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
           'round_note': 'labyrinth_waterworks_lining 的圓：at 是軸上一點（mod）、along 是軸的方向、r 半徑、t 是沿 run 軸從哪到哪；half：下半是直的（leg：直牆離軸多遠）；solid in 表示圓的裡面才是實心。單元測試拿來對每一格的位置和半徑。',
           'rounds': [{'name': o.name, 'at': [float(v) for v in o.at], 'along': [round(float(v), 6) for v in o.u], 'run': o.run, 'r': o.r, 't': [o.t0, o.t1], 'half': o.half, 'leg': o.leg or o.r, 'solid': o.solid} for o in OPEN + BEDS],
           'mechs': mechs, 'falls': [],
           'ambient_sounds': [{'sr2_source': n, 'mod': at(*p)} for n, p in sounds],
           'sound_note': 'SR2 這裡有 2 個水族廳音源；位置是估的，還沒放音源方塊。',
           'pools': pools, 'pools_note': '水只准在 cells_mod 這些格子（check_building.py 會查）。',
           'stand_ins': ['水族箱裡的高海草：原版海帶和海草，SR2 是藍綠色的寬葉', '水族箱裡的珊瑚台：珊瑚方塊', '藍色發光珊瑚球（bushReef02）：珊瑚扇加隱形光源',
                         '紅色手指珊瑚（treeReef）：現有珊瑚方塊疊起來', '危險牌（objSign01）：原版蒼白橡木告示牌，沒有圖案', '天花圓燈、東西兩面高處的圓燈：牆裡的光加 ⌀3 銅環', '長壁燈：膠囊壁燈', '斜坡兩邊的長椅：半格一階，SR2 是一整條斜的', '紅蘿蔔田、方塊莓樹：直接種在花台上，沒有銅框花盆'],
           'not_built': ['東牆上半部的破損石磚', '水族箱裡後方的整圈石拱（只做成平的箱壁）', '地上的水漬貼花', '8 號門（寶石門）後面往中央涼亭：還沒接', '9 號門外往下層隧道 B：還沒接']}
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(stones.texts(doc), f, ensure_ascii=False, indent=1)
        f.write('\n')


def build(root=''):
    random.seed(14)
    lin.open_parts(root)
    st.M, hull = shell()
    build_floors()
    st.blocks(hull)
    n = HI - LO
    each = st.M.reshape(n[0], 2, n[1], 2, n[2], 2).transpose(0, 2, 4, 1, 3, 5).reshape(*n, 8)
    ww.INSIDE.update(tuple(p) for p in (np.argwhere(((each == AIR).sum(-1) >= 4) & hull) + LO).tolist())
    ww.INSIDE.difference_update({p for p in ww.INSIDE if p in G and '[' not in G[p]})
    recolour()
    set_planters()
    tank_ground()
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
    linings()
    for x, y, z in sorted(POOLS['水族箱']):
        for d in SIX:
            q = add((x, y, z), d)
            assert q in POOLS['水族箱'] or full(q) or q in CUT, ('the tank would leak', (x, y, z), q, G.get(q))
    for x in range(-112, -107):
        for y in range(69, 74):
            assert (x, y, 192) not in G, ('in the plort door', x, y, G.get((x, y, 192)))
    for p in MECH:
        assert p not in G, ('in the way of a mechanism', p, G.get(p), MECH[p])


def main():
    opt = dict(a[2:].split('=', 1) for a in sys.argv[1:] if a.startswith('--'))
    build(opt.get('root', ''))
    P = np.array(list(G))
    lo, size = P.min(0), np.ptp(P, 0) + 1
    empty = np.zeros(size, np.int8)
    local = lambda d: {tuple(int(v) for v in np.array(p) - lo): v for p, v in sorted(stones.ours(d).items())}
    sr2_building.write_structure(empty, opt.get('out', OUT), local(G), True)
    if 'dry' not in opt:
        print('linings:', lin.write(opt.get('root', '')))
    if 'with-mechs' in opt:
        sr2_building.write_structure(empty, opt['with-mechs'], local({**G, **MECH}), True)
    write_mechs(opt.get('out', OUT)[:-4] + '_mechs.json', lo, size)
    print(dict(log))
    print('origin', lo.tolist(), 'size', size.tolist(), len(G), 'blocks,', len(MECH), 'cells of mechanisms left out')


if __name__ == '__main__':
    main()
