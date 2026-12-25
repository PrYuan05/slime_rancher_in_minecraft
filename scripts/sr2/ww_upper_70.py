"""The Waterworks' upper tunnel and the hall west of it at 70%, to sr2_bld/ww_upper.nbt.

SR2's cellWaterworksUpperTunnel and cellWaterWorks_UpperPassage (zoneLabStrandEntrance); sizes measured in the model. Frame and helpers:
ww_corridor_70.py and on.

  tunnel    x -127..-80, floor 84, 15 wide (z 273..288). The north wall swells into the room (radius 9, its middle at y 95, z 268); from its edge
            a roof of glass goes up to the south wall in an S: radius 6 round (95, 283), then radius 10 round (111, 283); six ribs of stone. Five
            strips of water across the floor, each fed by a grate high in the south wall. Door 14 of the tower in the east
  hall      x -172..-129, z 264..304, floor 84, ceiling 122, a cove along the south. In the north, under the courtyard's upper storey (from 96
            up), the Rock door (6) between two planters, pillars and half rounds; two alcoves under half domes in the west; a great column on
            steps in the middle; two round pools under grates in the south; planters on the east wall

Run from the root of the repo: python -I scripts/sr2/ww_upper_70.py [--out=<.nbt>] [--with-mechs=<.nbt>] [--root=<folder>] [--dry=1]
"""
import sys, os, json, random
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage
import sr2_building, check_building
import ww_stones as stones
import ww_corridor_70 as ww
import ww_strand_70 as st
import ww_lower_c_70 as low
import ww_lining as lin
from ww_lining import Round, Box, Dome, Bowl
from ww_lower_c_70 import CUT, PANES, TAKEN, bar, arc, steel_box, trough, legs, upright
from ww_corridor_70 import G, MECH, POOLS, L, WATER, FLAT, SIX, add, put, ivy, kelp, reef, log
from ww_strand_70 import paint, AIR, WALL, STONE, FLOOR, STEEL, SAND, DUSK, LILAC

KIND = st.KIND
SBLD = 'src/main/resources/data/mcslime/structure/sr2_bld/'
OUT = SBLD + 'ww_upper.nbt'
LO, HI = np.array((-184, 78, 258)), np.array((-74, 128, 312))
st.LO, st.HI, ww.HI = LO, HI, HI
UP = (0, 1, 0)
W0, W1, NORTH_, SOUTH_, TOP = -172, -129, 273, 304, 122            # the hall
E0, E1 = -127, -80                                             # the tunnel
RIBS = [(-127, -125), (-120, -117), (-111, -108), (-102, -99), (-94, -91), (-86, -80)]
BAYS = [(a[1], b[0]) for a, b in zip(RIBS, RIBS[1:])]
CHANNELS = [(-119, -116), (-110, -107), (-102, -99), (-94, -91), (-85, -82)]
ALCOVES = [(279, 98), (295, 95)]                               # z of the middle, from where the half dome begins; radius 6
COLUMN = (-152, 285)
POOLS_ = [('南牆圓池（西）', -162.5, 304, 5.5, 85), ('南牆圓池（東）', -141, 302, 5.5, 87)]       # x, z, r, the rim's top
BEAM = (-155, -149, 118, 122)
FRAME = (-160, -146, 83, 96, 264, 268)                         # the Rock door's surround, which ww_courtyard has built
WAY = (-157, -149, 85, 93, 264, 268)
PLANTERS = [((-172, -166), (-166, 264), 1), ((-140, -129), (-140, 264), -1)]      # x of the straight part, middle of the round part, the way it lies
DAIS = (-131, 293, 5)
TROUGHS = [((-129, 0, 295.5), (-1, 0, 0), 4.5, 1.75, y) for y in (92, 98)]
BOWL = (-153, 268, 3, 93)
MEDALS = [('z', 304, -1, 91, -162.5, 4.75, False), ('z', 304, -1, 102, -141, 4.75, False), ('x', -172, 1, 98, 279, 6, True), ('x', -172, 1, 95, 295, 6, True)]


def step_of(r):
    """degrees a flat piece covers: about a block of the round, a whole number of them to the quarter"""
    return 90 / max(2, int(np.ceil(np.pi * r / 2 - .02)))


def shapes():
    solid = dict(half=False, solid='in', long=1)
    out = []
    # the tunnel
    low_, west, east = (lambda x, y, z: (y < 95) & (z > 268)), (lambda x, y, z: (y > 95) & (z < 283)), (lambda x, y, z: (y < 111) & (z > 283) & (z < 288))
    out.append(Round('swell', (E0, 95, 268), (1, 0, 0), 'x', 9, E0, E1, 6, 'lilac', half=False, solid='in', when=low_))
    for spans, glass in ((RIBS, False), (BAYS, True)):
        for a, b in spans:
            out += [Round('roof', (a, 95, 283), (1, 0, 0), 'x', 6, a, b, 9, half=False, long=1, glass=glass, when=west),
                    Round('roof beyond', (a, 111, 283), (1, 0, 0), 'x', 10, a, b, 5.625, half=False, long=1, solid='in', glass=glass, when=east)]
    floor = ((0, -1, 0), -84)
    out += [Round('arch west', (W1, 90, 282.5), (1, 0, 0), 'x', 4.5, W1, E0, 12, long=1, clip=(floor,)), Round('arch east', (E1, 88.5, 283.5), (1, 0, 0), 'x', 3.5, E1, -77, 15, long=1, clip=(floor,))]
    # the hall
    cove = lambda top: lambda x, y, z: (y > 114) & (y < top) & (z > 296)
    for a, b, top in ((W0, BEAM[0], TOP), (BEAM[0], BEAM[1], BEAM[2]), (BEAM[1], W1, TOP)):
        out.append(Round('cove', (a, 114, 296), (1, 0, 0), 'x', 8, a, b, 90 / 13, half=False, long=1, when=cove(top)))
    behind = lambda x, y, z: x < W0
    for z, y in ALCOVES:
        out.append(Round('alcove', (W0, 84, z), UP, 'y', 6, 84, y, 9, 'lilac', half=False, long=1, when=behind))
        out.append(Dome('alcove head', (W0, y, z), 6, lambda x, z: x < W0, 9, 'lilac'))
    x, z = COLUMN
    for r, y0, y1, stone in ((8, 84, 85, 'floor'), (5, 85, 87, 'pale'), (3.5, 87, 90, 'pale'), (2.75, 90, 91, 'pale'), (2, 91, 110, 'lilac'), (2.5, 110, 112, 'pale'), (2, 112, 115, 'lilac'), (3, 115, 118, 'pale')):
        out.append(Round('column', (x, y0, z), UP, 'y', r, y0, y1, step_of(r), stone, **solid))
    for x in (-168.5, -138.5):
        out += [Round('pillar foot', (x, 87, 270), UP, 'y', 2, 87, 89, 22.5, **solid), Round('pillar', (x, 89, 270), UP, 'y', 1.4, 89, 94, 22.5, **solid), Round('pillar head', (x, 94, 270), UP, 'y', 2, 94, 96, 22.5, **solid)]
    out += [Round('half round', (x, 87, 264), UP, 'y', 5, 87, 96, step_of(5), 'lilac', when=lambda x, y, z: z > 264, **solid) for x in (-166.5, -140.5)]
    for _, (x, z), way in PLANTERS:
        out.append(Round('planter', (x, 84, z), UP, 'y', 9, 84, 87, 6, when=lambda X, y, Z, x=x, way=way: ((X - x) * way > 0) & (Z > 264), **solid))
    for z, rows in ((279, ((3, 84, 87), (2, 87, 93), (3, 93, 96))), (295, ((3, 84, 86), (2, 86, 90), (3, 90, 92)))):
        out += [Round('pedestal', (-176, y0, z), UP, 'y', r, y0, y1, step_of(r), **solid) for r, y0, y1 in rows]
    front = lambda x, y, z: z < SOUTH_
    for name, x, z, r, top in POOLS_:
        if top > 85:
            out.append(Round('pool', (x, 84, z), UP, 'y', r, 84, top - 1, step_of(r), when=front, **solid))
        out.append(Round('pool', (x, top - 1, z), UP, 'y', r, top - 1, top, step_of(r), 'indigo', when=lambda X, y, Z, x=x, z=z, r=r: (Z < SOUTH_) & (np.hypot(X - x, Z - z) > r - 1), **solid))
        out.append(Round('pool inside', (x, top - 1, z), UP, 'y', r - 1, top - 1, top, step_of(r - 1), 'indigo', half=False, long=1, when=front))
    x, z, r = DAIS
    out.append(Round('dais', (x, 84, z), UP, 'y', r, 84, 85, step_of(r), 'floor', when=lambda X, y, Z, x=x, z=z: (X < x) & (Z < z), **solid))
    x, z, r, top = BOWL
    out += [Round('bowl rim', (x, top - 1, z), UP, 'y', r, top - 1, top, step_of(r), 'indigo', when=lambda x, y, z: z > 268, **solid), Bowl('bowl', (x, top - 1, z), r - .3, 1.8, when=lambda x, y, z: z > 268)]
    for p, n, half, deep, y in TROUGHS:
        n = np.array(n, float)
        w, c = np.cross((0, 1., 0), n), np.array(p, float)
        out.append(Box('trough', [(w, w @ c + half), (-w, -(w @ c) + half), (n, n @ c + deep), (-n, -(n @ c) + .5)], y, y + 1, 'in'))
    return out


def flat(p):
    """the open space whose sides lie along the axes"""
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    b = lambda x0, x1, y0, y1, z0, z1: (x > x0) & (x < x1) & (y > y0) & (y < y1) & (z > z0) & (z < z1)
    a = b(E0, E1, 84, 95, 273, 288) | b(E0, E1, 94.9, 103, 283, 288)
    a |= b(W0, W1, 84, 114, NORTH_, SOUTH_) | b(W0, W1, 113.9, TOP, NORTH_, 296) | b(W0, W1, 84, 96, 264, NORTH_ + .1)
    a &= ~b(BEAM[0], BEAM[1], BEAM[2], BEAM[3], NORTH_ - 1, SOUTH_)
    for (x0, x1), _, _ in PLANTERS:
        a &= ~b(x0, x1, 84, 87, 263, 273)
    x0, z0, r = DAIS
    a &= ~(b(x0 - r, W1, 84, 85, z0, SOUTH_) | b(x0, W1, 84, 85, z0 - r, z0))
    a &= ~b(*FRAME)
    return a | b(*WAY)


ALL = shapes()
OUTS, INS = [o for o in ALL if o.solid == 'out'], [o for o in ALL if o.solid == 'in']
by = lambda name: [o for o in ALL if o.name == name]
QUARTERS = low.QUARTERS
REACH = {id(o): o.reach() for o in ALL if isinstance(o, (Round, Bowl))}


def open_(p):
    a = np.array(flat(p))
    lo, hi = p.reshape(-1, 3).min(0), p.reshape(-1, 3).max(0)
    here = lambda o: id(o) not in REACH or ((REACH[id(o)][0] <= hi) & (REACH[id(o)][1] >= lo)).all()
    for o in OUTS:
        if here(o):
            a |= o.within(p)
    for o in INS:
        if here(o):
            a &= ~o.within(p)
    return a


def ends(x, y, z):
    """where the next building begins"""
    return (x > -77) | (z < 264) & (np.abs(x + 153.5) < 5) & (y > 83) | (z < 262)


def behind(p):
    """how far a point lies behind the glass, blocks; less than 0: not at all"""
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    d = np.where(z < 283, np.where(y > 95, np.hypot(y - 95, z - 283) - 6, -1), np.where((y > 100) & (y < 111), 10 - np.hypot(y - 111, z - 283), -1))
    return np.where((x > E0) & (x < E1 + 1) & (z > 273) & (z < 290), d, -1)


def shell():
    n = HI - LO
    CUTS, inside = lin.sort_cells(OUTS + INS, flat, LO, HI)
    CUT.update({c: 'stone' for c in sorted(CUTS)})
    g = np.stack(np.meshgrid(*[np.arange(a, b) + .5 for a, b in zip(LO, HI)], indexing='ij'), -1)
    M = np.full(tuple(n * 2), WALL, np.int8)
    big = lambda a: a.repeat(2, 0).repeat(2, 1).repeat(2, 2)
    room = np.zeros(n, bool)
    room[tuple((np.array(sorted(inside)) - LO).T)] = True
    cut = np.zeros(n, bool)
    cut[tuple((np.array(sorted(CUTS)) - LO).T)] = True
    d = behind(g)
    wet = (d > 0) & (d < 3.6) & ~room & ~cut
    M[big(room)] = AIR
    M[big(wet)] = st.WET
    near = np.sqrt((np.mgrid[-2:3, -2:3, -2:3] ** 2).sum(0)) < 2.3        # two blocks thick
    seen_ = room | wet | cut
    hull = ndimage.binary_dilation(seen_, near) & ~ends(g[..., 0], g[..., 1], g[..., 2])
    for f in ('ww_courtyard', 'ww_tower'):                    # those are there first
        _, P, _, _, _ = check_building.load(SBLD + f + '.nbt')
        P = P + np.array(json.load(open(SBLD + f + '_mechs.json', encoding='utf-8'))['origin_mod_y100']) - LO
        P = P[((P >= 0) & (P < n)).all(1)]
        log[f'cells {f} has already'] = int((hull & seen_)[tuple(P.T)].sum())
        hull[tuple(P.T)] = False
        TAKEN.update(map(tuple, (P + LO).tolist()))
        for c in (P + LO).tolist():
            CUT.pop(tuple(c), None)
    for c in [c for c in CUT if ends(*(np.array(c) + .5))]:
        del CUT[c]
    return M, hull


def build_floors():
    old = [WALL, STONE, DUSK]
    paint(FLOOR, (W0 - 8, -77, 82, 84, 262, 306), over=old)
    paint(FLOOR, (WAY[0], WAY[1], 83, 85, 264, 268), over=old)
    for i in range(3):                                         # up to the Rock door, whose floor is at 86
        paint(FLOOR, (WAY[0], WAY[1], 84, 85.5 - i / 2, 268 + i, 269 + i), over=[AIR])
    paint(FLOOR, (DAIS[0] - DAIS[2], W1, 84, 85, DAIS[1] - DAIS[2], SOUTH_), over=old)


# --- what the parts show ---

def sheet(c, way):
    x, y, z = c[0] + .5, c[1], c[2] + .5
    if way == 'up':
        if any(y == p[4] and z > 290 and x > -132 for p in TROUGHS) or y == 86 and z < 274:
            return 'sr2_sand'
        for name, a, b, r, top in POOLS_:
            if np.hypot(x - a, z - b) < r + 1 and y < top:
                return 'sr2_sand' if y < top - 1 else 'labyrinth_indigo_brick'
        return 'labyrinth_wine_brick' if y < 86 else 'labyrinth_pale_brick'
    return 'labyrinth_lilac_brick' if any(y == p[4] and x > -132 for p in TROUGHS) else 'labyrinth_pale_brick'


def pane_cells():
    """what the glass takes of each cell it is in"""
    for a, b in BAYS:
        for x in range(a, b):
            for y in range(94, 105):
                for z in range(275, 290):
                    c = (x, y, z)
                    if c not in CUT:
                        continue
                    hit = np.abs(behind(np.array(c) + QUARTERS) - .1) < .2
                    if hit.any():
                        PANES[c] = sum(1 << int(j) for j in np.flatnonzero(hit))


def medals():
    """each as the frame of a round that is not there; the cells before the wall that take its stones"""
    out = []
    for run, at_, way, y, q, r, half in MEDALS:
        o = Round('medal', (at_, y, q) if run == 'x' else (q, y, at_), (1, 0, 0) if run == 'x' else (0, 0, 1), run, r, at_ - 1, at_ + 1, step_of(r), 'pale', half=half)
        front = at_ if way > 0 else at_ - 1
        for a in range(int(-r) - 3, int(r) + 3):
            for h in range(0 if half else int(-r) - 3, int(r) + 3):
                c = (front, int(np.floor(y)) + h, int(np.floor(q)) + a) if run == 'x' else (int(np.floor(q)) + a, int(np.floor(y)) + h, front)
                p = np.array(c) + .5
                d = np.hypot(p[1] - y, (p[2] if run == 'x' else p[0]) - q)
                if r - .8 < d < r + 1.8 and c in ww.INSIDE and c not in G:
                    CUT.setdefault(c, 'leg')
                    ww.INSIDE.discard(c)
        out.append((o, at_, way))
    return out


RINGS = []


def linings():
    """twice: what stands out into cells no curve cuts gets those cells too"""
    pane_cells()
    RINGS.extend(medals())
    lost = lay(False)
    more = {c for c in lost if c not in CUT and (c not in G or 'minecraft:light[' in G[c] or '_ivy[' in G[c]) and (c in ww.INSIDE or any(add(c, d) in ww.INSIDE for d in SIX)) and c not in TAKEN and not ends(*(np.array(c) + .5))}
    ww.INSIDE.difference_update(more)
    CUT.update({c: 'leg' for c in more})
    for c in more:
        G.pop(c, None)
    lost = lay(True)
    print('cells more for what stands out:', len(more), 'no cell:', sorted({c for c in lost if c not in CUT})[:40], 'no place in one:', sorted({c for c in lost if c in CUT})[:40])


def steelwork(L_):
    n, s, w = np.array((0, 0, 1.)), np.array((0, 0, -1.)), np.array((1., 0, 0))
    bar(L_, (E0, 86.5, 273), (E1, 86.5, 273), n, 8, 4, 3)
    bar(L_, (E0, 95, 277), (E1, 95, 277), n, 8, 5, 3)
    bar(L_, (E1, 86.5, 288), (E0, 86.5, 288), s, 8, 4, 3)
    bar(L_, (E1, 102, 288), (E0, 102, 288), s, 8, 4, 3)
    for a, b in CHANNELS:                                      # half a round grate where the water leaves
        for r, wide in ((1.6, 6), (.8, 5)):
            arc(L_, ((a + b) / 2, 84, 273), w, n, r, wide, 4, 2, 0, 180)
    arc(L_, (-153, 87, 268), w, n, 6.4, 10, 6, 5, 0, 180)       # over the Rock door
    for x in (-159.4, -146.6):
        steel_box(L_, np.array((x * 16, 86 * 16, 268 * 16)), n, w, (32, 10, 6))
    arc(L_, (W0, 114, 304), w, s, 24, 22, 10, 11, -90, 0)      # SR2's great quarter ring on the south wall, over the western grate's edge
    arc(L_, (W0, ALCOVES[1][1], ALCOVES[1][0]), s, w, 7.7, 14, 8, 7, 0, 180)        # round the southern alcove's head
    x, z, r = DAIS
    for i in range(8):                                         # the low step's edge
        phi = np.radians(180 + 90 * (i + .5) / 8)
        out = np.array((np.cos(phi), 0, np.sin(phi)))
        steel_box(L_, np.array((x, 84.875, z)) * 16 + out * (r * 16 + 1 - i % 2), out, np.array((0, 1., 0)), (int(np.ceil(2 * (r * 16 + 3) * np.tan(np.pi / 32))), 6, 4))
    for x, y, r in [(-162.5, 91, 3.8), (-141, 102, 3.8)] + [((a + b) / 2, 97.5, 1.5) for a, b in CHANNELS]:       # SR2's round grates: a ring, an S in it, three drops
        c = np.array((x, y, 304 if r > 2 else 288))
        big = r > 2
        arc(L_, c, w, s, r, 9 if big else 8, 8, 7, 0, 360)
        for turn in (0, 180):
            out = np.array((r / 2 if turn else -r / 2, 0, 0))
            arc(L_, c + out, w, s, r / 2, 8 if big else 5, 5, 5 if turn else 3, turn, turn + 180)
            if big:
                arc(L_, c - out * .9, w, s, 1, 7, 5, 3, 0, 360)


def lay(last):
    faces = []
    aw, ae = by('arch west')[0], by('arch east')[0]
    for o, face in ((aw, W1), (ae, E1)):
        faces += [(o, *v) for v in upright(o, o.t0, o.t1, 84, face)]
    L_ = lin.Lining(set(CUT))
    L_.loose = .3
    for o in ALL:
        if isinstance(o, Round):
            L_.pieces(o)
        elif isinstance(o, Bowl):
            L_.bowl(o)
        elif isinstance(o, Dome):
            L_.dome(o)
    for o, c, inner, y in faces:
        L_.jamb(c, inner, y, o.stone, o.tone)
    for o, t, way in ((aw, W1, -1), (aw, E0, 1), (ae, E1, -1)):
        L_.frame(o, t, way)
        legs(L_, o, t, way, 84)
    for o, t, way in RINGS:
        L_.frame(o, t, way)
    steelwork(L_)
    for p in TROUGHS:
        trough(L_, *p, green='!mcslime:block/labyrinth_lilac_brick', rim='!mcslime:block/labyrinth_wine_brick')
        for i in range(int(p[2] * 4)):                         # two rows
            q = np.array((p[0][0] - .5 - i % 2, p[4] + 1.5, p[0][2] + i // 2 + .5 - p[2]))
            c = tuple(int(v) for v in np.floor(q))
            if c in L_.els:
                L_.cross(c, 'mcslime:block/labyrinth_coral' + ('_fan' if i % 5 else ''), np.round((q - np.array(c) - .5) * 16))
            elif not last:
                L_.lost.append(c)
    if not last:
        return L_.lost
    L_.lids(open_, sheet)
    bits = lin.solid_bits(CUT, open_)
    whole = (1 << 64) - 1
    for c in sorted(CUT):                                     # the parts' numbers go by it
        if c in PANES:
            bits[c] = PANES[c]
        pool = any(c[1] == top - 1 and max(np.hypot(c[0] + a - x, c[2] + b - z) for a in (0, 1) for b in (0, 1)) < r + .05 for _, x, z, r, top in POOLS_)
        G[c] = lin.part(L_.els[c], bits[c], 'glass' if c in PANES else 'wet' if pool and bits[c] != whole else 'stone')
        log['cells of round lining'] += 1
        log['of them with nothing drawn'] += not L_.els[c]
    return L_.lost


def recolour():
    """the tunnel's walls are pinker than the hall's; dark stone at the foot"""
    for p, s in list(G.items()):
        if s != KIND[WALL]:
            continue
        x, y, z = p
        if x > W1 + 1:
            G[p] = L + 'indigo_brick' if z == 288 and y in (96, 97, 98) and any(abs(x + .5 - (a + b) / 2) < 1.5 for a, b in CHANNELS) else KIND[STONE] if y < 86 else KIND[LILAC] if y < 104 and not (z > 283 and y > 102) else s
        elif y < 86 or 96 <= y < 98 and z < NORTH_ or y == 113:
            G[p] = KIND[STONE]
        elif z >= SOUTH_ and any(np.hypot(x + .5 - a, y + .5 - h) < 4.5 for a, h in ((-162.5, 91), (-141, 102))):
            G[p] = L + 'indigo_brick'
        elif y >= 98 and y < 113:
            G[p] = KIND[LILAC]


# --- water, furniture, plants ---

FALLS = {}


def water():
    for i, (a, b) in enumerate(CHANNELS):
        c = {(x, 83, z) for x in range(a, b) for z in range(273, 287)}
        for x in (a - 1, b):
            for z in range(273, 287):
                if (x, 83, z) not in CUT:
                    G[x, 83, z] = L + 'indigo_brick'
        c -= set(CUT)
        for p in c:
            G[p] = WATER
            G[add(p, (0, -1, 0))] = KIND[SAND]
        POOLS[f'隧道水溝 {i + 1}'] = c
    for name, x, z, r, top in POOLS_:
        c = {(a, top - 1, b) for a in range(int(x - r) - 1, int(x + r) + 2) for b in range(int(z - r) - 1, SOUTH_) if np.hypot(a + .5 - x, b + .5 - z) < r}
        c = {p for p in c if p in ww.INSIDE and p not in G}
        for p in c:
            G[p] = WATER
            ww.INSIDE.discard(p)
        POOLS[name] = c
    tank = {p for p, s in G.items() if s == WATER and p[1] > 94}
    POOLS['玻璃頂上的水'] = tank
    for x, y, z in sorted(tank):
        if x % 3 == 0 and (y + z) % 3 == 0:
            G[x, y, z] = 'minecraft:light[level=15,waterlogged=true]'


def grounds():
    for p, s in list(G.items()):                              # earth in the planters
        x, y, z = p
        if y == 86 and z < 273 and x < W1 and p not in CUT and p not in TAKEN and (add(p, (0, 1, 0)) in ww.INSIDE) and s in (KIND[WALL], KIND[STONE], KIND[LILAC]):
            G[p] = KIND[SAND]


def grates():
    s = ww.Laid()
    s.seat((-130, 110, 296), '-x')
    s.piece('round_grate', (-131, 110, 296), '-x')
    for p, b in s.items():
        if p in ww.INSIDE and p not in CUT:
            G[p] = b
        else:
            log['a grate in the wall'] += 1
    ww.INSIDE.difference_update(p for p in G if 'copper_grate' in G[p] or 'pipe' in G[p])


def lamps():
    spots = [(-157, 88, 268, ww.SOUTH), (-150, 88, 268, ww.SOUTH), (-130, 86, 289, ww.WEST), (-172, 88, 287, ww.EAST), (-154, 90, 303, ww.NORTH), (-133, 90, 303, ww.NORTH), (-130, 88, 275, ww.WEST)]
    for x, y, z, r in spots:
        if all((x, y + i, z) in ww.INSIDE and (x, y + i, z) not in G for i in range(3)):
            ww.lamp('niche_lamp', x, y, z, r, 3)
        else:
            log['no room: lamp'] += 1
    for x, z, y in ((-131, 284, 100), (-133, 280, 96), (-173, 276, 99), (-174, 292, 97), (-126, 282, 94), (-118, 284, 95), (-118, 280, 92), (-109, 280, 93), (-100, 282, 90), (-100, 285, 93), (-92, 281, 91), (-84, 280, 90), (-84, 285, 92),
                    (-160, 279, 104), (-144, 279, 106), (-160, 292, 107), (-144, 292, 103)):
        if all((x, y + i, z) in ww.INSIDE and (x, y + i, z) not in G for i in range(3)):
            ww.hang(x, z, y)
        else:
            log['no room: hanging lamp'] += 1


def plants():
    for a in ((-124, 275, 3, 84, 1.3), (-125, 286, 2.4, 84), (-114, 275, 2, 84), (-105, 285, 2.4, 84, 1.2), (-96, 275, 2.2, 84), (-88, 286, 2, 84, 1.3), (-170, 277, 3, 84), (-170, 294, 3.4, 84), (-157, 281, 2.6, 85), (-147, 289, 2.6, 85), (-133, 279, 2.6, 84),
              (-158, 299, 3, 84, 1.3), (-167, 285, 2.4, 84), (-150, 300, 2.4, 84)):
        ww.sand(*a)
    big = lambda i: L + ('broad_grass' if i % 3 else 'bud_grass')
    for i, q in enumerate(((-126, 84, 286), (-122, 84, 274), (-113, 84, 286), (-105, 84, 274), (-96, 84, 286), (-88, 84, 274), (-170, 84, 285), (-171, 84, 302), (-158, 85, 280), (-147, 85, 290), (-153, 84, 302), (-134, 84, 284),
                           (-170, 87, 271), (-162, 87, 270), (-143, 87, 271), (-132, 87, 270), (-168, 84, 299))):
        put(q, big(i), 2, note='seaweed')
    for i, q in enumerate(((-133, 85, 290), (-133, 85, 291), (-132, 85, 290), (-132, 85, 291), (-133, 85, 297), (-133, 85, 298), (-132, 85, 297), (-132, 85, 298))):       # SR2's two vegetable beds
        c = put(q, 'mcslime:slime_carrot_crop[age=3]', 0, note='carrots')
        if c:
            G[add(c, (0, -1, 0))] = 'minecraft:coarse_dirt'
    for q in ((-168, 84, 281), (-168, 84, 297)):
        put(q, 'mcslime:chicken_nest', 2, note='nests')
    for q in ((-160, 87, 268), (-145, 87, 268), (-134, 85, 294), (-157, 85, 288), (-148, 85, 281), (-164, 84, 276), (-124, 84, 286), (-107, 84, 286), (-90, 84, 286)):
        c = put(q, L + 'coral_fan[waterlogged=false]', 2, note='glowing corals')
        if c and G.get(add(c, (0, 1, 0))) is None and add(c, (0, 1, 0)) in ww.INSIDE:
            G[add(c, (0, 1, 0))] = 'minecraft:light[level=12,waterlogged=false]'
    for x, y, z, h in ((-170, 84, 288, (2, 3)), (-131, 84, 276, (1, 2)), (-156, 84, 301, (1, 2)), (-164, 87, 271, (1,)), (-137, 87, 272, (1, 2))):
        reef(x, y, z, h)
    for a in (('_group', -123, 84, 285), ('', -97, 84, 285), ('_group', -114, 84, 274), ('_wide', -131, 84, 275), ('', -169, 84, 290), ('_group', -161, 84, 274), ('_group', -145, 87, 266)):
        st.boulder(*a)
    for p, b in (((-171, 87, 272), 'pot_tall'), ((-161, 87, 266), 'pot_round'), ((-141, 87, 272), 'pot_low')):
        if ww.free(p):
            G[p] = L + b
            log['pots'] += 1
    whole, ww.full = ww.full, lambda p: whole(p) and p not in CUT
    for x in range(W0 + 3, W1, 4):                             # weed under the ceiling and the upper storey
        for z in range(265, 303, 4):
            for y in (95, 117, 121):
                if (x, y, z) in ww.INSIDE and (x, y, z) not in G and whole((x, y + 1, z)) and random.random() < .4:
                    kelp(x, z, y, random.randint(2, 5 if y > 100 else 3))
    for x, y, z, side, n in ((-171, 111, 283, 'west', (3, 5, 4)), (-171, 110, 299, 'west', (4, 3)), (-158, 112, 273, 'north', (3, 5, 2)), (-137, 110, 273, 'north', (4, 6, 3)), (-130, 108, 280, 'east', (3, 4, 5, 2)), (-150, 110, 303, 'south', (3, 5, 4)), (-170, 106, 303, 'south', (4, 2)),
                             (-104, 101, 287, 'south', (3, 2)), (-122, 100, 287, 'south', (2, 3))):
        ivy(x, y, z, side, n)
    ww.full = whole


def light():
    """unseen lights through the open space, not beside a wall: that leaves spots of light on it"""
    air = np.zeros(HI - LO, bool)
    air[tuple((np.array(sorted(ww.INSIDE)) - LO).T)] = True
    far = ndimage.distance_transform_edt(air)
    for x, y, z in sorted(ww.INSIDE):
        if (x + y // 5 % 2 * 3) % 5 == 0 and (z + y // 5 % 2 * 2) % 5 == 0 and y % 5 == 1 and far[x - LO[0], y - LO[1], z - LO[2]] > 1.9 and (x, y, z) not in G and (x, y, z) not in MECH:
            G[x, y, z] = 'minecraft:light[level=15,waterlogged=false]'
            log['unseen lights'] += 1
    for p in ((-131, 90, 267), (-170, 90, 267), (-174, 89, 275), (-174, 89, 283), (-174, 88, 291), (-174, 88, 299)):       # corners behind things
        if p in ww.INSIDE and p not in G and p not in MECH:
            G[p] = 'minecraft:light[level=9,waterlogged=false]'


def mechanisms():
    MECH[-153, 93, 269] = 'mcslime:plort_statue[activated=false,facing=south]{id:mcslime:plort_statue,Scale:2.2}'
    tops = {f'隧道落水 {i + 1}': [(a + 1, 96, 285)] for i, (a, b) in enumerate(CHANNELS)}
    tops |= {'大格柵（西）': [(x, 88, 302) for x in range(-164, -161)], '大格柵（東）': [(x, 99, 302) for x in range(-143, -139)]}
    for name, cells_ in tops.items():
        cells = []
        for x, y, z in cells_:
            while (x, y, z) in ww.INSIDE and (x, y, z) not in G and (x, y, z) not in MECH:
                cells.append((x, y, z))
                y -= 1
        FALLS[name] = cells
        log['no fall'] += not cells
        MECH.update({p: 'minecraft:water[level=8]' for p in cells})


def furnish():
    ww.INSIDE.difference_update(G)
    water()
    ww.INSIDE.difference_update(G)
    grounds()
    grates()
    mechanisms()
    ww.KEEP.update(MECH)
    keep = lambda *b: ww.KEEP.update((x, y, z) for x in range(b[0], b[1]) for y in range(b[2], b[3]) for z in range(b[4], b[5]))
    keep(-157, -149, 84, 90, 264, 276)                         # ways that stay clear
    keep(-133, -76, 84, 89, 280, 285)
    G[-176, 96, 279] = ww.statue('smiling', ww.EAST, 'floor', 3.2)
    G[-176, 92, 295] = ww.statue('startled', ww.EAST, 'floor', 3.2)
    lamps()
    plants()
    light()


def seen(o):
    """as in ww_lower_c_70.py, with this building's open space"""
    saved = low.open_, low.ENDS
    low.open_, low.ENDS = open_, ends
    try:
        return low.seen(o)
    finally:
        low.open_, low.ENDS = saved


def write_mechs(path, lo, size):
    entry = lambda kind, node, mod, **more: {'kind': kind, 'sr2_node': node, 'struct': [int(a - b) for a, b in zip(mod, lo)] if mod else None, 'mod': list(mod) if mod else None, **more}
    mechs = [
        entry('寶石雕像 Rock', 'PlortSwitch_rock', (-153, 93, 269), required_species='rock', block='mcslime:plort_statue[facing=south]（Scale 2.2）', opens='寶石門 6（在 ww_courtyard，中心 (-153,86,262)）', note='從這一側餵。'),
        entry('稜晶裝置 2', 'PrismaBarrier', (-154, 84, 275), block='mcslime:labyrinth_prism_curtain', cells='8 片簾幕，從大廳西北繞到東南。', note='SR2 中心在 (-153.9, 84.0, 275.1)。還沒放。',
              curtains_mod=[[-164, -161, 275, 281], [-165, -164, 280, 287], [-165, -163, 286, 292], [-151, -144, 287, 288], [-145, -138, 287, 289], [-139, -133, 288, 292], [-135, -129, 291, 298], [-161, -155, 273, 276]]),
    ]
    pools = []
    for name, cells in POOLS.items():
        for y in sorted({p[1] for p in cells}):
            c = {p for p in cells if p[1] == y}
            rim = {add(p, (a, 0, b)) for p in c for a, b in FLAT} - c
            pools.append({'name': f'{name} y{y}', 'surface_y': round(y + .89, 2), 'rim_top_y': min([y + (2 if add(q, (0, 1, 0)) in G else 1) for q in rim]), 'cells_mod': [list(p) for p in sorted(c)]})
    falls = []
    for name, c in FALLS.items():
        runs = {}
        for x, y, z in c:
            runs.setdefault((x, z), []).append(y)
        falls.append({'name': name, 'columns_mod': [[x, z, min(v), max(v)] for (x, z), v in sorted(runs.items())]})
    num = lambda v: [round(float(x), 6) for x in v]
    rounds = [(o, seen(o)) for o in ALL if isinstance(o, Round)]
    doc = {'building': 'ww_upper', 'sr2_cell': 'zoneLabStrandEntrance/cellWaterworksUpperTunnel、cellWaterWorks_UpperPassage', 'origin_mod_y100': [int(v) for v in lo], 'size': [int(v) for v in size], 'scale': .7,
           'scale_note': '使用者：「70%」。x = 0.7(SR2x-1378)，y = 100+0.7(SR2y-73)，z = 20-0.7(SR2z+1059)；放進地圖的位置還沒決定。',
           'build_steps': ['python -I scripts/sr2/ww_upper_70.py（要先有 ww_courtyard.nbt、ww_tower.nbt）'],
           'joins': '東端 x -78 接主塔的 14 號門（x -77，地板都是 84）；北面 6 號門洞（x -157..-150，z 263）接主中庭，門洞地板 86，前面三個半階。',
           'note': '結構座標 = mod − origin。機關和落水不放進 nbt（要看全貌：--with-mechs=<檔案>）。',
           'rounds': [{'name': o.name, 'at': num(o.at), 'along': num(o.u), 'run': o.run, 'r': o.r, 't': [o.t0, o.t1], 'half': o.half, 'leg': o.leg or o.r, 'solid': o.solid, 'clip': [[num(n), round(float(c), 6)] for n, c in o.clip], 'seen': v} for o, v in rounds],
           'mechs': mechs, 'falls': falls, 'falls_note': 'columns_mod 是 [x, z, 最低 y, 最高 y]，用落水方塊（water level=8）填。', 'pools': pools, 'pools_note': '水只准在 cells_mod 這些格子（check_building.py 會查）。',
           'stand_ins': ['大廳北側的天花板在 y 96（SR2 約 99）：上面是主中庭樓上的地板，已經蓋好', 'Rock 雕像的托盤比 SR2 低 2 格，雕像才放得下', '發光的珊瑚：珊瑚扇加看不見的光'],
           'not_built': ['稜晶裝置的 8 片簾幕', '天花板掛的銅工具（圓盤、長牌）：沒有這種方塊', '往中央涼亭的水管（隧道北牆下，x -109）', '地上破掉的缺口（x -115..-102）']}
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(stones.texts(doc), f, ensure_ascii=False, indent=1)
        f.write('\n')


def build(root=''):
    random.seed(19)
    lin.open_parts(root)
    st.M, hull = shell()
    build_floors()
    st.blocks(hull)
    n = HI - LO
    each = st.M.reshape(n[0], 2, n[1], 2, n[2], 2).transpose(0, 2, 4, 1, 3, 5).reshape(*n, 8)
    ww.INSIDE.update(tuple(p) for p in (np.argwhere((each == AIR).all(-1) & hull) + LO).tolist())
    for c in CUT:
        G.pop(c, None)
        ww.INSIDE.discard(c)
    recolour()
    furnish()
    linings()
    for c in POOLS.values():
        c -= {p for p in c if p in CUT}
    solid = np.zeros(HI - LO, bool)                            # crumbs between what the courtyard has already
    solid[tuple((np.array(list(G)) - LO).T)] = True
    lab, _ = ndimage.label(solid)
    size = np.bincount(lab.ravel())
    for p in list(G):
        if size[lab[tuple(np.array(p) - LO)]] < 9 and p not in TAKEN and any(add(p, d) in TAKEN for d in SIX):
            del G[p]
            log['crumbs'] += 1


def main():
    opt = dict(a[2:].split('=', 1) for a in sys.argv[1:] if a.startswith('--') and '=' in a)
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
