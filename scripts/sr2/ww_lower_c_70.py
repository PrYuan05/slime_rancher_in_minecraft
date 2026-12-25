"""The Waterworks' third lower tunnel at 70%, to sr2_bld/ww_lower_c.nbt: the vaulted hall with the round end, the bend, the corridor that
slopes down to the tower.

SR2's cellWaterWorks_LowerTunnels_C (zoneLabStrandEntranceMain_B); sizes measured in the model. Frame and helpers: ww_corridor_70.py and on;
the turned half stands two blocks along to one across, as in ww_lower_b_70.py, whose T and S these are.

  hall      its axis T -76 (north-west to south-east), 18 wide, floor 69, barrel vault from 78 up, radius 9; door 11 from lower tunnel B in the
            north-east side; the north-west end round, two shelves with corals under half a dome; two swirl windows in the south-west
  corridor  x -63..-45, axis x -54; both barrels have one radius, so they meet in a plane through the two corners (MITRE). Door 12 (an unstable
            wall, the Sanctuary of Steel) in the east at the bend; a wall across with an opening at z 216..219; from z 220 down 1 in 4
            to 63 at z 244, where door 13 leads to the tower; three swirl windows in the west

What lies behind the windows is SR2's central pavilion, ww_pavilion_70.py: this building's wall ends with the face it shows there (TO).

Run from the root of the repo: python -I scripts/sr2/ww_lower_c_70.py [--out=<.nbt>] [--with-mechs=<.nbt>] [--root=<folder>] [--dry=1]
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
from ww_lining import Round, Box, Dome
from ww_corridor_70 import G, MECH, POOLS, L, WATER, FLAT, SIX, add, full, put, ivy, kelp, reef, log
from ww_strand_70 import paint, AIR, WALL, STONE, FLOOR, STEEL, SAND, ROCK, DUSK
from ww_courtyard_70 import tree

KIND = st.KIND
SBLD = 'src/main/resources/data/mcslime/structure/sr2_bld/'
OUT = SBLD + 'ww_lower_c.nbt'
LO, HI = np.array((-104, 54, 166)), np.array((-36, 90, 252))
st.LO, st.HI, ww.HI = LO, HI, HI
R5 = 5 ** .5
AX, CROSS = (2, 0, 1), (-1, 0, 2)
ALONG, NORTH = np.array(AX) / R5, np.array((1, 0, -2)) / R5
R, SPRING = 9, 78
T0, X0 = -76, -54                                              # the two axes
TN, TS = T0 + R * R5, T0 - R * R5                              # the hall's sides
TO, GALLERY = TS - 2.9, 33                                     # the face the hall's wall shows to the pavilion; the pavilion's gallery before it begins at this S
APSE, SA = np.array((-80, 0, 189.5)), 29.5                     # the middle of the round end, on the axis; the hall begins at this S
MITRE = np.array(((5 ** .5 - 1) / 2, 0, 1))                    # square to the plane the two barrels meet in
MC = float(MITRE @ (X0, 0, 202.5))
TF = TS - 7.4                                                  # the pavilion's own wall, two blocks before its gallery's
BEFORE, BEYOND = (tuple(MITRE), MC), (tuple(-MITRE), -MC)
DOOR11 = 49
UP_ONLY = lambda y: ((0, -1, 0), -y)


def T(x, z):
    return x - 2 * z + 383


def S(x, z):
    return 2 * x + z


t_to, t_from = lambda c: ((1, 0, -2), c - 383), lambda c: ((-1, 0, 2), 383 - c)
s_to, s_from = lambda c: ((2, 0, 1), c), lambda c: ((-2, 0, -1), -c)


def at(s, t, y=0.0):
    """the point with these S and T"""
    x = (2 * s + t - 383) / 5
    return x, y, s - 2 * x


def ground(z):
    """the floor: half a block down every two from z 221 on"""
    return 69 - .5 * np.clip(np.floor((np.floor(z) + .5 - 220) / 2 + .5), 0, 12)


def crown(z):
    """the height the corridor's vault springs from: level, then down with the floor"""
    return np.where(z < 220, SPRING, SPRING - (z - 220) / 4)


RIBS = [(209, 212, 78), (219, 222, 78), (230, 233, 75), (241, 244, 73)]      # the corridor's: from, to, where it springs
FEET = [(b0 + 1.5, y) for b0, _, y in RIBS]
HALL_RIBS = [(SA, SA + 3.5), (59.6, 66.4)]                     # S from, to
PILLARS = [(*at(s, t)[::2], 69, 78) for s, t in ((31.5, TS + 1.3), (31.5, TN - 1.3), (56, TS + 1.3), (63, TN - 1.3), (84, TN - 1.3))] + [(-45.5, 197.5, 69, 78)] \
    + [(x, z, int(np.floor(ground(z + 1.6))), y) for z, y in FEET for x in (-62.5, -45.5)]
# the swirl windows: name, from, to (S or z), sill, top
SLANTED = [('SW1', 35, 52.5, 70, 77), ('SW2', 59.5, 79.5, 70, 77)]
STRAIGHT = [('W1', 212, 216, 70, 77), ('W2', 222.5, 229.5, 69, 75), ('W3', 233.5, 240.5, 66, 72)]
STATUE = (-81.5, 188.5)
DRUMS = [(-69.5, 195.5, 2.5, 71), (-62.5, 199.5, 2.5, 72)]     # the round planters: x, z, r, top
# the wall planters: a point of the wall in their middle, how it looks, half their length, how deep, y
TROUGHS = [(at(73.5, TN), -NORTH, 2, 1.25, 71), (at(94, TN), -NORTH, 2, 1.25, 71), ((-45, 0, 226), (-1, 0, 0), 2, 1.25, 71), ((-45, 0, 237), (-1, 0, 0), 2, 1.25, 68),
           ((-54, 0, 216), (0, 0, -1), 4, 1.25, 79), ((-54, 0, 219), (0, 0, 1), 3, 1.25, 79), ((-54, 0, 244), (0, 0, -1), 4, 1.25, 74)]


def shapes():
    up = (0, 1, 0)
    solid = dict(half=False, solid='in', long=1)
    head = lambda x, y, z: y > SPRING
    out = [Box('hall', (t_to(TN), t_from(TS), s_from(SA), BEFORE), 69, SPRING), Box('bend', (((-1, 0, 0), 63), ((1, 0, 0), -45), BEYOND, ((0, 0, 1), 210)), 69, SPRING)]
    edges = [SA] + [v for r in HALL_RIBS for v in r]
    for a, b in ((edges[2], edges[3]), (edges[4], None)):
        out.append(Round('hall vault', at(0, T0, SPRING), AX, 'x', R, -100, -30, 6, half=False, when=head, clip=(s_from(a), s_to(b) if b else BEFORE)))
    for a, b in HALL_RIBS:
        out.append(Round('hall rib', at(0, T0, SPRING), AX, 'x', R - 1, -100, -30, 180 / 26, half=False, when=head, clip=(s_from(a), s_to(b))))
    side = lambda x, y, z: S(x, z) < SA
    foot = lambda r, a, b, step, stone: Round(f'apse {a}', (*APSE[:1], a, APSE[2]), up, 'y', r, a, b, step, stone, half=False, long=1, when=side)
    out += [foot(9, 69, 72, 6, 'lilac'), foot(7, 72, 74, 7.5, 'pale'), foot(9, 74, 76, 6, 'lilac'), foot(7, 76, 78, 7.5, 'pale')]
    out.append(Dome('half dome', (APSE[0], SPRING, APSE[2]), 9, lambda x, z: S(x, z) < SA, 6, 'lilac'))
    out.append(Round('door 11', at(DOOR11, 0, 72.5), CROSS, 'z', 3.5, 100, 240, 15, clip=(UP_ONLY(69), t_to(-31), t_from(TN))))
    # the corridor
    out += [Round('vault', (X0, SPRING, 200), (0, 0, 1), 'z', R, 190, 209, 6, half=False, when=head, clip=(BEYOND,)), Round('vault', (X0, SPRING, 200), (0, 0, 1), 'z', R, 212, 216, 6, half=False, when=head)]
    out += [Round('rib', (X0, y, a), (0, 0, 1), 'z', R - 1, a, b, 180 / 26, half=False, long=1, when=lambda x, v, z, y=y: v > y) for a, b, y in RIBS]
    out += [Round('slope', (X0, SPRING, 220), (0, -1, 4), 'z', R, a, b, 6) for a, b in ((222, 230), (233, 241))]
    out += [Round('door 13', (X0, 68, 244), (0, 0, 1), 'z', 5, 244, 247, 11.25, long=1, clip=(UP_ONLY(63),)), Round('door 12', (-45, 72, 204), (1, 0, 0), 'x', 4, -45, -44, 180 / 14, long=1, clip=(UP_ONLY(69),))]
    out += [Box('window ' + n, (t_to(TS), t_from(TS - 2.9), s_from(a), s_to(b)), y0, y1) for n, a, b, y0, y1 in SLANTED]
    out.append(Box('pavilion', (t_to(TO), t_from(TS - 12), s_from(GALLERY), ((1, 0, 0), -64)), 66, 77))
    # what stands in it
    for x, z, y0, y1 in PILLARS:
        out += [Round('pillar foot', (x, y0, z), up, 'y', 1.5, y0, y0 + (1 if y0 == 69 and z < 222 else 2), 22.5, **solid), Round('pillar', (x, y0, z), up, 'y', 1.2, y0 + (1 if y0 == 69 and z < 222 else 2), y1 - 1, 22.5, **solid),
                Round('pillar head', (x, y0, z), up, 'y', 1.6, y1 - 1, y1, 22.5, **solid)]
    x, z = STATUE
    out += [Round('basin', (x, 69, z), up, 'y', 2.7, 69, 70, 20, **solid), Round('canopy', (x, 73, z), up, 'y', 2.7, 73, 74, 20, **solid)]
    out += [Round('post', (x + a, 70, z + b), up, 'y', .5, 70, 73, 45, **solid) for a in (-1.5, 1.5) for b in (-1.5, 1.5)]
    out += [Round('drum', (x, 69, z), up, 'y', r, 69, y, 20, **solid) for x, z, r, y in DRUMS]
    for p, n, half, deep, y in TROUGHS:
        n = np.array(n, float)
        w, c = np.cross((0, 1., 0), n), np.array(p, float)
        out.append(Box('trough', [(w, w @ c + half), (-w, -(w @ c) + half), (n, n @ c + deep), (-n, -(n @ c) + .5)], y, y + 1, 'in'))
    return out


def flat(p):
    """the open space whose sides lie along the axes, over the floor's lower halves"""
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    b = lambda x0, x1, y0, y1, z0, z1: (x > x0) & (x < x1) & (y > y0) & (y < y1) & (z > z0) & (z < z1)
    a = b(-63, -45, 69, 78, 209, 216) | b(-60, -48, 69, 78, 216, 219) | b(-63, -45, 60, 78, 219, 222) | b(-63, -45, 60, 75, 230, 233) | b(-63, -45, 60, 73, 241, 244)
    a |= (np.abs(x - X0) < 9) & (z > 222) & (z < 244) & (y < crown(z)) | b(-44, -42, 69, 75, 201, 207)
    for _, z0, z1, y0, y1 in STRAIGHT:
        a |= b(-64.1, -62.9, y0, y1, z0, z1)
    a |= b(-69, -64, 66, 77, 209, 243)                         # the pavilion's gallery
    return a & ((y > np.floor(ground(z))) | (x < -64))


class Ground(Box):
    always = True

    def __init__(self):
        super().__init__('ground', (), 0, 1, 'in')

    def within(self, p, grow=0.0):
        return (p[..., 1] < np.floor(ground(p[..., 2]))) & (p[..., 2] > 220) & (p[..., 0] > -64)


ALL = shapes()
OUTS, INS = [o for o in ALL if o.solid == 'out'], [o for o in ALL if o.solid == 'in']
by = lambda name: [o for o in ALL if o.name == name]
CUT, PANES, ROUND_LAMPS = {}, {}, {}
QUARTERS = np.array([(x, y, z) for z in range(4) for y in range(4) for x in range(4)]) / 4 + .125


REACH = {id(o): o.reach() for o in ALL if isinstance(o, Round)}


def open_(p):
    a = np.array(flat(p))
    lo, hi = p.reshape(-1, 3).min(0), p.reshape(-1, 3).max(0)
    here = lambda o: id(o) not in REACH or ((REACH[id(o)][0] <= hi) & (REACH[id(o)][1] >= lo)).all()        # most are far away
    for o in OUTS:
        if here(o):
            a |= o.within(p)
    for o in INS:
        if here(o):
            a &= ~o.within(p)
    return a & ~((p[..., 1] < ground(p[..., 2])) & (p[..., 2] > 220) & (p[..., 0] > -64))


ENDS = lambda x, y, z: (T(x, z) > -31) | (z > 247) | (x > -42) & (z > 197) & (z < 211) & (y > 66) & (y < 79) | (T(x, z) < TS - 5.4) & (S(x, z) > 20) & (x < -64) | (x < -65) & (z > 209)      # where the next building begins


TAKEN = set()


def shell():
    n = HI - LO
    CUTS, inside = lin.sort_cells(OUTS + INS + [Ground()], flat, LO, HI)
    CUT.update({c: 'stone' for c in CUTS})
    g = np.stack(np.meshgrid(*[np.arange(a, b) + .5 for a, b in zip(LO, HI)], indexing='ij'), -1)
    M = np.full(tuple(n * 2), WALL, np.int8)
    big = lambda a: a.repeat(2, 0).repeat(2, 1).repeat(2, 2)
    room = np.zeros(n, bool)
    for c in inside:
        room[tuple(np.array(c) - LO)] = True
    M[big(room)] = AIR
    near = np.sqrt((np.mgrid[-3:4, -3:4, -3:4] ** 2).sum(0)) < 3.1
    seen_ = room.copy()
    for c in CUTS:
        seen_[tuple(np.array(c) - LO)] = True
    hull = ndimage.binary_dilation(seen_, near) & ~ENDS(g[..., 0], g[..., 1], g[..., 2])
    for f in ('ww_lower_a', 'ww_lower_b', 'ww_courtyard'):    # those are there first
        _, P, _, _, _ = check_building.load(SBLD + f + '.nbt')
        P = P + np.array(json.load(open(SBLD + f + '_mechs.json', encoding='utf-8'))['origin_mod_y100']) - LO
        P = P[((P >= 0) & (P < n)).all(1)]
        log[f'cells {f} has already'] = int((hull & seen_)[tuple(P.T)].sum())
        hull[tuple(P.T)] = False
        TAKEN.update(map(tuple, (P + LO).tolist()))
        for c in (P + LO).tolist():
            CUT.pop(tuple(c), None)
    for c in [c for c in CUT if ENDS(*(np.array(c) + .5))]:
        del CUT[c]
    return M, hull


def build_floors():
    old = [WALL, STONE, DUSK]
    paint(FLOOR, (-96, -40, 67, 69, 170, 221), lambda x, y, z: T(x, z) < -30, over=old)
    for z in range(221, 247):
        y = float(ground(z))
        paint(FLOOR, (-63, -45, y - 2, y, z, z + 1), over=old)
        paint(FLOOR, (-63, -45, np.floor(y), y, z, z + 1), over=[AIR])
    for a, b, s in ((-60, -48, 215), (-60, -48, 219)):         # a sill across, before and behind the opening
        paint(STONE, (a - 3, b + 3, 68, 69, s, s + 1), over=[FLOOR])


# --- what the parts show ---

def panel(y):
    return 'lilac' if 69 < y < 77 else 'stone' if y <= 69 else 'pale'


def steel_box(L_, m, n, out, size, metal='steel', both=False, ends=False):
    """a steel piece before a wall that looks along n: size: along, outward (out), deep. Its own x or z is the axis n lies along, so that on a straight wall it is turned about that alone"""
    long, wide, deep = size
    if n[1] > .99:                                            # it lies on the ground
        Q, box, fronts = np.stack([np.cross(n, out), n, out], 1), (long, deep, wide), ('up', 'up', 'north', 'south')
    elif abs(n[0]) > .99:
        e = np.array((1., 0, 0))
        Q, box, fronts = np.stack([e, out, np.cross(e, out)], 1), (deep, wide, long), ('east' if n[0] > 0 else 'west', 'west' if n[0] > 0 else 'east', 'up', 'down')
    else:
        e = n if abs(n[2]) < .99 else np.array((0, 0, 1.))
        Q, box, fronts = np.stack([np.cross(out, e), out, e], 1), (long, wide, deep), ('south' if e @ n > 0 else 'north', 'north' if e @ n > 0 else 'south', 'up', 'down')
    if not both:                                              # both: its back is seen too
        fronts = fronts[:1] + fronts[2:]
    ends = (('north', 'south') if abs(n[0]) > .99 and n[1] < .99 else ('west', 'east')) if ends else ()     # where the next piece lies 1 px deeper one would look into this one
    tone = lambda v: f'#{metal}_' + ('light' if v[1] > .5 else 'deep' if v[1] < -.5 else 'mid' if abs(v @ n) > .7 else 'dark')
    L_.box(m, Q, box, {f: {'uv': [4, 4, 5, 5], 'texture': tone(Q @ np.array(lin.WAY[f], float))} for f in fronts} | {f: {'uv': [4, 4, 5, 5], 'texture': f'#{metal}_mid'} for f in ends}, m)


def bar(L_, a, b, n, high, deep, front, **look):
    """a straight steel bar from a to b (blocks), n: the way it looks, its face so many px before that line"""
    a, b, n = np.array(a, float), np.array(b, float), np.array(n, float)
    long = np.linalg.norm(b - a) * 16
    w = (b - a) / np.linalg.norm(b - a)
    out = np.cross(n, w) * np.sign(np.cross(n, w)[1])
    k = max(1, int(np.ceil(long / 16 - .02)))
    for i in range(k):
        size = 16 if (i + 1) * 16 <= long + .3 else int(np.ceil(long - i * 16))
        if size < 1:
            continue
        m = a * 16 + w * (i * 16 + size / 2) + n * (front - deep / 2 - (0 if look else i % 2))      # the windows' bars in one plane: no slit between two pieces
        steel_box(L_, m, n, out, (size, high, deep), **look)


def arc(L_, c, w, n, r, wide, deep, front, a0, a1, step=None, up=(0, 1., 0), **look):
    """a steel arc in a wall. c: its middle (blocks); w: sideways, n: the way it looks; r: blocks; a0, a1: degrees from w up"""
    k = max(2, int(np.ceil(abs(np.radians(a1 - a0)) * r * 16 / 13)), int(np.ceil(abs(a1 - a0) / 22.5 - .01)))
    d = np.radians(a1 - a0) / k
    for i in range(k):
        phi = np.radians(a0) + (i + .5) * d
        out = np.cos(phi) * w + np.sin(phi) * np.array(up)
        size, inner = int(np.ceil(2 * (r * 16 + wide / 2) * np.tan(abs(d) / 2))), 2 * (r * 16 - wide / 2) * np.tan(abs(d) / 2)
        size += size + 1 < 1.9 * inner                             # 1 px into its neighbours, as its place is rounded; not in a small ring, where it would meet the next but one
        m = np.array(c, float) * 16 + out * r * 16 + n * (front - deep / 2 - i % 2)
        steel_box(L_, m, n, out, (size, wide, deep), **{'ends': True} | look)


def swirl(L_, a, b, y0, y1, n, front, **look):
    """SR2's openwork: a quarter of a disc in the lower corner by a, another in the upper corner by b: a band with a wave in it, two arcs inside. a, b: the window's ends, blocks. Seen from both sides, in SR2's grey steel"""
    look = {'metal': 'grey', 'both': True} | look           # no two faces in one plane, before or behind (every other piece lies 1 px deeper): bars 2 before front,
    # the big arcs at front, the small ones 2 behind it, the glass 4 behind it, and the same way out again on the far side
    a, b, n = np.array(a, float), np.array(b, float), np.array(n, float)
    w = (b - a) / np.linalg.norm(b - a)
    wide, high = np.linalg.norm(b - a), y1 - y0
    big = min(high - .35, wide - .4)
    for c, turn, r in ((a + (0, y0, 0), 0, big), (b + (0, y1, 0), 180, np.hypot(wide, high) - big - .5)):       # they touch, as SR2's do
        arc(L_, c, w, n, r, 7, 8, front, turn, turn + 90, **look)
        if r < 3.6:
            arc(L_, c, w, n, r * .5, 6, 4, front - 2, turn, turn + 90, **look)
            continue
        inner = r - (1.8 if r > 5.5 else 1.4)
        arc(L_, c, w, n, inner, 7, 8, front, turn, turn + 90, **look)
        arc(L_, c, w, n, inner * .62, 6, 4, front - 2, turn, turn + 90, **look)
        arc(L_, c, w, n, inner * .32, 6, 4, front - 2, turn, turn + 90, **look)
        k = 5 if r > 5.5 else 3
        for i in range(k):                                    # half rings by turns on the outer arc and on the inner one
            deg = turn + 90 * (i + .5) / k
            out = np.cos(np.radians(deg)) * w + np.sin(np.radians(deg)) * np.array((0, 1., 0))
            arc(L_, c + out * (r - .2 if i % 2 else inner + .2), w, n, .62 if r > 5.5 else .5, 4, 4, front - 2, deg + (90 if i % 2 else -90), deg + (270 if i % 2 else 90), **look)
    bar(L_, a + (0, y0 + .1875, 0), b + (0, y0 + .1875, 0), n, 6, 12, front + 2, **look)
    bar(L_, a + (0, y1 - .1875, 0), b + (0, y1 - .1875, 0), n, 6, 12, front + 2, **look)


GLAZED = {'uv': [7, 7, 8, 8], 'texture': '#pane'}


def pane_over(L_, a, w, y0, y1, wide, n, front, m, r):
    """glass from y0 to y1 but for a quarter of a disc: its middle at height m on the end a, r blocks. Along the round the cells are cut in strips of 2 px, upright where it
    lies flat and level where it stands, so that no step is more than 2 px: an arc as deep as the glass hides them"""
    a, n = np.array(a, float) * (1, 0, 1), np.array(n, float)
    Q, f = np.stack([np.cross((0, 1., 0), n), (0, 1., 0), n], 1), {'uv': [7, 7, 8, 8], 'texture': '#pane'}
    R = r * 16

    def put(u0, u1, v0, v1):
        if u1 > u0 and v1 > v0:
            q = a * 16 + w * (u0 + u1) / 2 + (0, (v0 + v1) / 2, 0) + n * (front - .5)
            L_.box(q, Q, (u1 - u0, v1 - v0, 1), {'north': f, 'south': f}, q)
    for i in range(int(round(wide))):
        for y in range(y0, y1):
            u0, u1, v0, v1 = i * 16, i * 16 + 16, y * 16, min(y * 16 + 16, y1 * 16 - 1)
            if np.hypot(u0, max(0, v0 - m * 16)) >= R:
                put(u0, u1, v0, v1)
            elif np.hypot(u1, v1 - m * 16) > R:
                if y + .5 - m >= i + .5:
                    for u in range(u0, u1, 2):
                        put(u, u + 2, max(v0, int(round(m * 16 + np.sqrt(max(0, R * R - (u + 1) ** 2))))), v1)
                else:
                    for v in range(v0, v1, 2):
                        put(max(u0, int(round(np.sqrt(max(0, R * R - (v + 1 - m * 16) ** 2))))), u1, v, min(v + 2, v1))


def fill(L_, a, w, wide, high, n, front, face, inside, up=(0, 1., 0)):
    """a sheet 1 px thick from the corner a along w and up: where inside(u, v) says so, blocks along either, in steps of 2 px, for bars to hide.
    face(u0, u1, v0, v1): the look of a piece, px in its cell"""
    a, n, up = np.array(a, float), np.array(n, float), np.array(up)
    Q = np.stack([np.cross(up, n), up, n], 1)
    g = (np.arange(8) + .5) / 8
    for i in range(wide):
        for y in range(high):
            left = inside(*np.meshgrid(i + g, y + g, indexing='ij')).astype(bool)
            while left.any():                                 # the largest rectangle first
                best = max(((p1 - p0) * (q1 - q0), p0, p1, q0, q1) for p0 in range(8) for q0 in range(8) if left[p0, q0]
                           for p1 in range(p0 + 1, 9) for q1 in range(q0 + 1, 9) if left[p0:p1, q0:q1].all())
                _, p0, p1, q0, q1 = best
                left[p0:p1, q0:q1] = False
                m = a * 16 + w * (i * 16 + p0 + p1) + up * (y * 16 + q0 + q1) + n * (front - .5)
                f = face(p0 * 2, p1 * 2, q0 * 2, q1 * 2)
                L_.box(m, Q, ((p1 - p0) * 2, (q1 - q0) * 2, 1), {'north': dict(f), 'south': dict(f)}, a * 16 + w * (i * 16 + 8) + up * (y * 16 + 8) - n * 8 * (abs(n[1]) < .5))


def pane(L_, a, b, y0, y1, n, front):
    a, b, n = np.array(a, float), np.array(b, float), np.array(n, float)
    w = (b - a) / np.linalg.norm(b - a)
    long = np.linalg.norm(b - a) * 16
    f = {'uv': [7, 7, 8, 8], 'texture': '#pane'}
    k = int(np.ceil(long / 24))
    edge = [round(i * np.ceil(long) / k) for i in range(k + 1)]
    for e0, e1 in zip(edge, edge[1:]):
        for y in range(y0, y1, 2):
            h = min(2, y1 - y) * 16
            m = a * 16 + w * ((e0 + e1) / 2) + (0, y * 16 + h / 2, 0) + n * (front - .5)
            L_.box(m, np.stack([np.cross((0, 1., 0), n), (0, 1., 0), n], 1), (e1 - e0, h, 1), {'north': f, 'south': f}, m)


def trough(L_, p, n, half, deep, y, green='!minecraft:block/dark_prismarine', rim='!minecraft:block/oxidized_copper'):
    """SR2's green wall planter: a rim over a box, corals in it"""
    n = np.array(n, float)
    w = np.cross((0, 1., 0), n)
    c = np.array(p, float) * (1, 0, 1)
    Q = np.stack([w, (0, 1., 0), n], 1)
    for i in range(int(half * 2)):
        q = c + w * (i + .5 - half) + n * deep
        L_.box(q * 16 + (0, y * 16 + 5.5, 0) - n * .5, Q, (16, 11, 1), {'south': {'uv': [0, 0, 16, 11], 'texture': green}}, q * 16 + (0, y * 16 + 8, 0))
        L_.box(q * 16 + (0, y * 16 + 14, 0) + n * .5, Q, (16, 6, 3), {'south': {'uv': [0, 0, 16, 6], 'texture': rim}, 'up': {'uv': [0, 0, 16, 3], 'texture': rim}, 'down': {'uv': [0, 13, 16, 16], 'texture': rim}}, q * 16 + (0, y * 16 + 13, 0))
    long = int(np.ceil(deep * 16))
    for s in (-1, 1):
        q = c + w * half * s + n * deep / 2
        L_.box(q * 16 + (0, y * 16 + 8, 0) + w * s * .5, Q, (1, 16, long), {'east' if s > 0 else 'west': {'uv': [0, 0, min(long, 16), 16], 'texture': green}, 'south': {'uv': [0, 0, 1, 16], 'texture': green}}, q * 16 + (0, y * 16 + 8, 0))


def corals():
    """crossed pictures in cells that are not empty, and where: the wall planters and the apse's shelves"""
    out = []
    for p, n, half, deep, y in TROUGHS:
        n = np.array(n, float)
        w = np.cross((0, 1., 0), n)
        for i in range(int(half * 2)):
            q = np.array(p, float) * (1, 0, 1) + w * (i + .5 - half) + n * deep * .5 + (0, y + 1.5, 0)
            out.append((q, 'labyrinth_coral'))
    for y, k in ((74, 13), (78, 11)):
        for i in range(k):
            a = np.radians(206.6 - 80 + 160 * (i + .5) / k)     # the apse opens to the hall
            q = np.array((APSE[0] + 7.9 * np.cos(a), y + .5, APSE[2] + 7.9 * np.sin(a)))
            out.append((q, 'labyrinth_coral' if i % 4 else 'labyrinth_coral_fan'))
    return out


def upright(o, t0, t1, y0, face):
    """the cells for an arch's straight sides where they lie in whole blocks: the stones before them (face: which layer), and what shows between"""
    j = 0 if o.run == 'z' else 2
    cells = []
    for s in (-1, 1):
        c = int(np.floor(o.at[j] + s * (o.r + .5)))
        for y in range(y0, int(o.at[1])):
            for t in range(int(t0), int(t1)):
                p = (c, y, t) if o.run == 'z' else (t, y, c)
                if t == face or p in CUT:
                    CUT.setdefault(p, 'leg')
                    cells.append((p, {('z', -1): 'east', ('z', 1): 'west', ('x', -1): 'south', ('x', 1): 'north'}[o.run, s], y))
    return cells


def legs(L_, o, t, way, y0):
    """straight legs under an arch whose middle lies on a whole block"""
    e = (o.u if o.turned else np.eye(3)[o.k]) * way * (np.sign(o.u[o.k]) if o.turned else 1)
    a = (o.at + o.u * ((t - o.at[o.k]) / o.u[o.k])) * 16
    side = np.cross((0, 1., 0), e)
    Q = np.stack([side, (0, 1., 0), e], 1)
    for s in (-1, 1):
        top = int(np.ceil(o.at[1]))
        for y in range(y0, top):
            high = 16 if y + 1 <= o.at[1] else 8
            proud = 2 - (top - 1 - y + (0 if s * (side @ o.side) > 0 else round(180 / o.step) - 1)) % 2
            px, v = lin.brick(o.stone, 16, y * 5 + 1)
            tex = lambda n_: f'#{o.stone}{v}@{lin.light(n_, o.tone)}'
            faces = {'south': {'uv': lin.uv8([px[0], px[3] - high, px[2], px[3]]), 'texture': tex(e)}}
            faces |= {f: {'uv': lin.uv8([px[0] + 3, px[3] - high, px[0] + 3 + proud, px[3]]), 'texture': tex(Q @ lin.WAY[f])} for f in ('west', 'east')}
            faces |= {f: {'uv': lin.uv8([px[0], px[1] + 4, px[2], px[1] + 4 + proud]), 'texture': tex(Q @ lin.WAY[f])} for f in ('up', 'down')}
            m = np.array((a[0], y * 16 + high / 2, a[2])) + side * s * (o.r * 16 + 8)
            L_.box(m + e * proud / 2, Q, (16, high, proud), faces, m - e * 3, 0)


def mitre_rib(L_):
    """a band of stone over the seam of the two barrels: half an ellipse"""
    n = MITRE / np.linalg.norm(MITRE)
    h = np.cross((0, 1., 0), n)
    c, a_, b_ = np.array((X0, SPRING, 202.5)) * 16, R * 16 / (n @ (0, 0, 1)), R * 16
    k = 38
    for i in range(k):
        p0, p1 = (c + h * a_ * np.cos(v) + np.array((0, b_ * np.sin(v), 0)) for v in (np.pi * i / k, np.pi * (i + 1) / k))
        t = (p1 - p0) / np.linalg.norm(p1 - p0)
        out = np.cross(n, t)
        out = out if out @ ((p0 + p1) / 2 - c) > 0 else -out
        m = (p0 + p1) / 2
        Q = np.stack([n, out, np.cross(n, out)], 1)
        size = min(16, int(np.ceil(np.linalg.norm(p1 - p0) + 1)))
        px, v = lin.brick('pale', 16, i * 5)
        tex = lambda q: f'#pale{v}@{lin.light(q, 10)}'
        proud = 5 + i % 2
        face = {'down': {'uv': lin.uv8([px[0], px[1], px[0] + 16 - i % 2 * 2, px[1] + size]), 'texture': tex(-out)}}
        face |= {f: {'uv': lin.uv8([px[0], px[1], px[0] + size, px[1] + 12]), 'texture': tex(Q @ np.array(lin.WAY[f], float))} for f in ('west', 'east')}
        L_.box(m - out * (proud - 6), Q, (16 - i % 2 * 2, 12, size), face, m + out * 1)


def linings():
    """twice: what stands out into cells no curve cuts gets those cells too"""
    lost = lay(False)
    more = {c for c in lost if c not in CUT and (c not in G or G[c] == WATER or 'minecraft:light[' in G[c]) and (c in ww.INSIDE or G.get(c) == WATER or any(add(c, d) in ww.INSIDE for d in SIX)) and c not in TAKEN and not ENDS(*(np.array(c) + .5))}
    ww.INSIDE.difference_update(more)
    CUT.update({c: 'leg' for c in more})
    lost = lay(True)
    print('cells more for what stands out:', len(more), 'no cell:', sorted({c for c in lost if c not in CUT}), 'no place in one:', sorted({c for c in lost if c in CUT}))


def window_lines():
    """every window: its ends on the wall's face, sill, top, the way it looks, how far back glass and steel stand (px)"""
    for _, a, b, y0, y1 in SLANTED:
        yield at(a, TS), at(b, TS), y0, y1, NORTH, -6, -2
    for _, a, b, y0, y1 in STRAIGHT:
        yield (-63, 0, b), (-63, 0, a), y0, y1, np.array((1., 0, 0)), -6, -2


def lay(last):
    faces = []
    for name, t0, t1, y0, face in (('door 13', 244, 247, 63, 244), ('door 12', -45, -44, 69, -45)):
        faces += [(by(name)[0], *v) for v in upright(by(name)[0], t0, t1, y0, face)]
    for a, b, y0, y1, n, glass, _ in window_lines():
        a, b = np.array(a, float), np.array(b, float)
        w = (b - a) / np.linalg.norm(b - a)
        lo, hi = np.floor(np.minimum(a, b) - 2).astype(int), np.ceil(np.maximum(a, b) + 2).astype(int)
        for c in np.ndindex(hi[0] - lo[0], y1 - y0, hi[2] - lo[2]):
            c = tuple(int(v) for v in np.array(c) + (lo[0], y0, lo[2]))
            g = np.array(c) + QUARTERS
            d, e = (g - a) @ n - glass / 16, (g - a) @ w
            hit = (np.abs(d + .03) < (.17 if abs(n[0]) == 1 else .22)) & (e > -.1) & (e < np.linalg.norm(b - a) + .1)
            if hit.any():
                CUT.setdefault(c, 'leg')
                PANES[c] = sum(1 << int(j) for j in np.flatnonzero(hit))
                if c in G and (G[c] == WATER or 'light[' in G[c]):
                    del G[c]
                ww.INSIDE.discard(c)
    L_ = lin.Lining(set(CUT))
    L_.loose = .3
    hid = lambda o_, q: any(b is not o_ and b.within(np.array((q[0], (o_.t0 + o_.t1) / 2, q[2])), .02) for b in INS)
    for o in ALL:
        if isinstance(o, Round):
            L_.pieces(o, hid if o.solid == 'in' else None)
        elif isinstance(o, Dome):
            L_.dome(o)
    for o, c, inner, y in faces:
        L_.jamb(c, inner, y, o.stone, o.tone)
    for c in CUT:                                             # the straight walls where the sloping vault springs from them
        if c[0] in (-64, -45) and 222 <= c[2] < 244 and ground(c[2]) - 1 < c[1] < float(crown(c[2])) and bool(open_(np.array((X0 + (c[0] + 54.5) * .94, c[1] + .1, c[2] + .5)))):
            if c not in PANES:
                rib = any(a <= c[2] < b for a, b, _ in RIBS)
                L_.jamb(c, 'east' if c[0] == -64 else 'west', c[1], 'pale' if rib or c[1] >= float(crown(c[2])) - 1.5 else 'lilac', 0)
    # the hall's flat sides
    X = lambda s, t: at(s, t)[0]
    d11 = by('door 11')[0]
    L_.wall(at(DOOR11, TN), -NORTH, X(SA, TN), X(59.5, TN), 69, 78, 'pale', 0, (d11,))
    L_.wall(at(DOOR11, TN), -NORTH, X(59.5, TN), -45, 69, 78, panel)
    cuts = [SA] + [v for _, a, b, _, _ in SLANTED for v in (a, b)] + [None]
    for a, b in zip(cuts[::2], cuts[1::2]):
        for u, v in ((69, 72), (72, 74), (74, 76), (76, 78)):      # the round end's last stones, r 9, reach as far as S 30.47
            L_.wall(at(56, TS), NORTH, X(30.45 if a == SA and u in (69, 74) else a, TS), X(b, TS) if b else -63, u, v, lambda y: 'stone' if y == 69 else 'pale')
    for _, a, b, y0, y1 in SLANTED:
        for u, v in ((69, y0), (y1, 78)):
            L_.wall(at(56, TS), NORTH, X(a, TS), X(b, TS), u, v, 'stone' if u == 69 else 'pale')
        for s, n in ((a, ALONG), (b, -ALONG)):
            L_.wall(at(s, TS), n, *sorted((at(s, TS)[2], at(s, TS - 2.9)[2])), y0, y1)
    L_.wall((-63, 0, 210), (1, 0, 0), 208.06, 209, 69, 78, lambda y: 'stone' if y == 69 else 'pale')
    gallery_wall(L_)
    for way in (-1, 1):                                       # door 11's passage; the ends of the apse's shelves
        q = DOOR11 + way * d11.r * R5
        L_.wall(at(q, -21), -way * ALONG, *sorted((at(q, -31)[2], at(q, TN)[2])), 69, 73)
        t = sorted(at(SA, T0 + way * d * R5)[2] for d in (7, 9))
        for y0 in (72, 76):
            L_.wall(at(SA, T0 + way * 7 * R5), ALONG, *t, y0, y0 + 2)
            if way < 0:                                       # the shelf's last stone ends at S 28.56 on this side: the piece up to its end
                L_.wall(at(SA, T0 - 7 * R5), NORTH, *sorted((X(28.4, T0 - 7 * R5), X(SA, T0 - 7 * R5))), y0, y0 + 2)
                bar(L_, at(SA, T0 - 7 * R5, y0 + 1.9375), at(28.4, T0 - 7 * R5, y0 + 1.9375), NORTH, 6, 3, 2)
    # frames
    here = lambda s, t: at(s, t)[0]
    for o, (a, b) in zip(by('hall rib'), HALL_RIBS):
        L_.frame(o, here(a, T0), -1, metal='steel' if a == SA else None)
        L_.frame(o, here(b, T0), 1)
    for o in by('rib'):
        for t, way in ((o.t0, -1), (o.t1, 1)):
            if t not in (219, 244):
                L_.frame(o, t, way)
    L_.frame(d11, at(DOOR11, TN)[2], 1)
    legs(L_, d11, at(DOOR11, TN)[2], 1, 69)
    d12, d13 = by('door 12')[0], by('door 13')[0]
    L_.frame(d12, -45, -1)
    legs(L_, d12, -45, -1, 69)
    L_.frame(d13, 244, -1)
    legs(L_, d13, 244, -1, 63)
    mitre_rib(L_)
    # steel: the rims of the shelves, the rails the vaults stand on, the windows
    for y in (74, 78):
        for i in range(48):
            phi = np.radians((i + .5) * 7.5)
            out = np.array((np.cos(phi), 0, np.sin(phi)))
            q = APSE + out * 7
            if S(q[0], q[2]) < SA:
                m = q * 16 + (0, y * 16 - 2 + i % 2, 0) - out * (1 + i % 2 / 2)
                Q = np.stack([np.cross((0, 1., 0), -out), (0, 1., 0), -out], 1)
                L_.box(m, Q, (16, 6, 3), {f: {'uv': [4, 4, 5, 5], 'texture': '#steel_' + k} for f, k in (('south', 'mid'), ('up', 'light'), ('down', 'deep'))}, m)
    rail = lambda a, b, n: bar(L_, a, b, n, 8, 6, 5)
    rail(at(33, TS, 77.7), at(81.5, TS, 77.7), NORTH)
    rail(at(59.7, TN, 77.7), at(106, TN, 77.7), -NORTH)
    for x, n in ((-63, (1, 0, 0)), (-45, (-1, 0, 0))):
        for z0, z1 in ((212, 216), (222, 230), (233, 241)):
            a, b = (x, float(crown(z0)) - .3125, z0), (x, float(crown(z1)) - .3125, z1)
            rail(*((a, b) if x == -45 else (b, a)), n)
    for a, b, y0, y1, n, glass, front in window_lines():
        swirl(L_, a, b, y0, y1, n, front)
        pane(L_, a, b, y0, y1, n, glass)
    for p in TROUGHS:
        trough(L_, *p)
    for q, name in corals():
        c = tuple(int(v) for v in np.floor(q))
        CUT_ = c if c in L_.els else None
        if CUT_:
            L_.cross(c, 'mcslime:block/' + name, np.round((q - np.array(c) - .5) * 16))
        elif not last:
            L_.lost.append(c)
    if not last:
        return L_.lost
    L_.lids(open_, sheet)
    stone = list(CUT)
    bits = lin.solid_bits(stone, open_)
    for c in stone:
        els = L_.els[c]
        bits[c] |= PANES.get(c, 0)
        y = float(ground(c[2]))
        if c[2] > 220 and c[1] < y < c[1] + 1 and -63 <= c[0] < -45 and bits[c] != (1 << 64) - 1:
            L_.floor(c, 'floor')
        if c in ROUND_LAMPS:
            L_.graft(c, 'labyrinth_ceiling_lamp/turn0_0', *ROUND_LAMPS[c])
        G[c] = lin.part(els, bits[c], 'lamp' if c in ROUND_LAMPS else 'glass' if c in PANES else 'stone')
        log['cells of round lining'] += 1
        log['of them with nothing drawn'] += not els
    return L_.lost


def gallery_wall(L_):
    """the wall's other face, which the pavilion shows"""
    X = lambda s: at(s, TO)[0]
    cuts = [GALLERY] + [v for _, a, b, _, _ in SLANTED for v in (a, b)] + [None]
    for a, b in zip(cuts[::2], cuts[1::2]):
        L_.wall(at(56, TO), -NORTH, X(a), X(b) if b else -64, 66, 77)
    for _, a, b, y0, _ in SLANTED:
        L_.wall(at(56, TO), -NORTH, X(a), X(b), 66, y0)
    L_.wall(at(GALLERY, TO), ALONG, *sorted((at(GALLERY, TO)[2], at(GALLERY, TF)[2])), 66, 77)


def near(p, x, z, r):
    return np.hypot(p[0] + .5 - x, p[2] + .5 - z) < r


def in_apse(c):
    return S(c[0] + .5, c[2] + .5) < SA + 1


def over_trough(c):
    q = np.array(c) + .5
    return any(c[1] == p[4] and abs((q - p[0]) @ np.cross((0, 1., 0), p[1])) < p[2] + 1 and abs(((q - p[0]) * (1, 0, 1)) @ np.array(p[1], float)) < 2.2 for p in TROUGHS)


def sheet(c, way):
    if way == 'up':
        if over_trough(c):
            return 'sr2_sand'
        if c[1] in (73, 77) and in_apse(c) or any(c[1] == y - 1 and near(c, x, z, r + .8) for x, z, r, y in DRUMS):
            return 'sr2_sand'
        return 'labyrinth_wine_brick' if c[1] < 69 else 'labyrinth_dusk_brick'
    return 'minecraft:block/dark_prismarine' if over_trough(c) else 'labyrinth_pale_brick'


def recolour():
    """the corridor's panels between the pillars, SR2's lilac; a darker foot"""
    for p, s in list(G.items()):
        x, y, z = p
        if s != KIND[WALL] or z < 200 or x not in (-64, -45):
            continue
        if add(p, (1 if x == -64 else -1, 0, 0)) not in ww.INSIDE:
            continue
        low, top = float(ground(z)), float(crown(z)) - 1
        if low <= y < low + 1:
            G[p] = KIND[STONE]
        elif y < top and not any(a - .1 <= z < b for a, b, _ in RIBS) and z >= 212:
            G[p] = KIND[st.LILAC]


# --- water, furniture, plants ---

def channels():
    """SR2's gratings with water under them along the sides, level with the floor"""
    clear = lambda x, z: (x, 69, z) in ww.INSIDE and full((x, 68, z)) and full((x, 67, z)) and full((x, 66, z)) and all(add((x, 67, z), (a, 0, b)) in G and full(add((x, 67, z), (a, 0, b))) for a, b in FLAT)
    mid = lambda x, z: (x + .5, z + .5)
    spots = {
        '大廳西南水溝': [(x, z) for x in range(-90, -60) for z in range(190, 210) if TS + 3 < T(*mid(x, z)) < TS + 7.6 and 36 < S(*mid(x, z)) < 76],
        '大廳東北水溝': [(x, z) for x in range(-66, -44) for z in range(186, 204) if TN - 7.6 < T(*mid(x, z)) < TN - 3 and 67 < S(*mid(x, z)) < 98],
        '圓端水溝': [(x, z) for x in range(-90, -70) for z in range(180, 200) if S(*mid(x, z)) < 27 and 4.6 < np.hypot(x + .5 - APSE[0], z + .5 - APSE[2]) < 6.6],
        '廊道水溝': [(x, z) for x in (-61, -60, -49, -48) for z in (212, 213, 214)]}
    for name, c in spots.items():
        c = [q for q in c if clear(*q)]
        ww.pool(name, c, 67, STONE and KIND[STONE])
        for x, z in c:
            G[x, 68, z] = 'mcslime:waterworks_grey_steel_grate'
        for x, z in c:
            for a, b in FLAT:
                q = (x + a, 68, z + b)
                if G.get(q) == KIND[FLOOR]:
                    G[q] = KIND[STONE]
        ww.KEEP.update((x, 69, z) for x, z in c)


def grounds():
    for x, z, r, y in DRUMS:
        for a in range(int(x - r) - 1, int(x + r) + 2):
            for b in range(int(z - r) - 1, int(z + r) + 2):
                if (a, y - 1, b) in G and near((a, 0, b), x, z, r):
                    G[a, y - 1, b] = KIND[SAND]
    for p in list(G):                                         # the shelves
        if p[1] in (73, 77) and S(p[0] + .5, p[2] + .5) < SA - 1.5 and 6.5 < np.hypot(p[0] + .5 - APSE[0], p[2] + .5 - APSE[2]) < 9.5 and add(p, (0, 1, 0)) not in G:
            G[p] = KIND[SAND]


def slope_sand():
    """drifts of sand down the slope; where the floor is half a block, half a block of sand"""
    for x0, z0, rx, rz in ((-58.5, 225, 4.2, 4.5), (-49, 228, 3.6, 5), (-57, 234, 5.5, 4.2), (-50, 239, 4.5, 4.5), (-59.5, 240.5, 3, 3.5), (-54, 245, 3.2, 2)):
        for x in range(-63, -45):
            for z in range(221, 247):
                if ((x + .5 - x0) / rx) ** 2 + ((z + .5 - z0) / rz) ** 2 > 1 + .3 * np.sin(1.7 * x + z):
                    continue
                y = float(ground(z))
                p = (x, int(np.ceil(y)) - 1, z)
                if G.get(p) == KIND[FLOOR]:
                    G[p] = KIND[SAND]
                elif G.get(p, '').startswith(KIND[FLOOR] + '_slab'):
                    G[p] = lin.part([{'from': [0, 0, 0], 'to': [16, 8, 16], 'faces': {f: {'uv': [0, 0, 16, 16] if f == 'up' else [0, 8, 16, 16], 'texture': '!mcslime:block/sr2_sand'} for f in ('up', 'north', 'south', 'west', 'east')}}], sum(1 << j for j in range(64) if j // 4 % 4 < 2))
                    log['half sand'] += 1


def pipes():
    """the bent pipe out of the floor beside the second planter"""
    s = ww.Laid()
    s.seat((-67, 69, 201), '+y')
    s.piece('elbow', (-67, 70, 201), '+y', '-x')
    return s


def lamps():
    for x, z, y in ((-76, 192, 78), (-69, 189, 79), (-66, 201, 79), (-57, 197, 79), (-55, 206, 79), (-54, 213, 81), (-50, 201, 78)):
        ww.hang(x, z, y)
    for x, z, y in ((-58, 226, 77), (-51, 226, 77), (-58, 236, 74), (-51, 236, 74)):
        ww.hang(x, z, y)
    for x in (-62, -47):
        ww.lamp('niche_lamp', x, 69, 215, ww.NORTH, 3)
    for x in (-61, -48):
        y = int(np.ceil(ground(219)))
        ww.lamp('niche_lamp', x, y, 222, ww.SOUTH, 3) if (x, y, 222) in ww.INSIDE and (x, y, 222) not in G else None
        ww.lamp('niche_lamp', x, 64, 242, ww.NORTH, 3) if (x, 64, 242) in ww.INSIDE and (x, 64, 242) not in G else None
    q = (int(np.floor(STATUE[0])), 72, int(np.floor(STATUE[1])))
    G.pop(q, None)
    CUT.setdefault(q, 'leg')
    ww.INSIDE.discard(q)
    ROUND_LAMPS[q] = (None, (0, 0, 0))


def furniture():
    G[int(np.floor(STATUE[0])), 70, int(np.floor(STATUE[1]))] = ww.statue('smiling', 13, 'floor', 2.2)
    tree(-70, 71, 195, 2)
    for a in (('_group', -84, 69, 194), ('', -75, 69, 184), ('_group', -72, 69, 186), ('_wide', -76, 69, 199), ('_group', -66, 69, 204), ('_group', -56, 69, 196), ('_group', -58, 69, 209), ('', -50, 69, 199), ('_group', -51, 69, 213)):
        st.boulder(*a)


def plants():
    for a in ((-85, 186.5, 2.6, 69), (-78, 183.5, 2.4, 69), (-84.5, 192.5, 2.4, 69), (-69.5, 195.5, 4, 69, 1.2), (-62, 200, 3.8, 69), (-75, 198.5, 2.6, 69, 1.5), (-67, 189, 2.6, 69, 1.4), (-52, 199, 3.2, 69), (-56, 210, 3.6, 69, 1.3), (-50, 208, 2.4, 69), (-57.5, 218.5, 2.6, 69), (-50, 218, 2.2, 69)):
        ww.sand(*a)
    big = lambda i: L + ('broad_grass' if i % 3 else 'bud_grass')
    for i, q in enumerate(((-87, 69, 186), (-86, 69, 183), (-83, 69, 181), (-79, 69, 181), (-87, 69, 190), (-86, 69, 194), (-75, 69, 183), (-77, 69, 200), (-71, 69, 203), (-65, 69, 191), (-60, 69, 193), (-53, 69, 197), (-49, 69, 200),
                           (-61, 69, 208), (-48, 69, 209), (-62, 69, 213), (-47, 69, 213), (-70, 71, 197), (-68, 71, 194), (-62, 67, 224), (-47, 67, 225), (-62, 65, 237), (-47, 65, 238), (-60, 66, 229), (-49, 66, 234))):
        put(q, big(i), 2, note='seaweed')
    for i, q in enumerate(((-80, 69, 181), (-78, 69, 181), (-88, 69, 192), (-87, 69, 191))):
        c = put(q, 'mcslime:slime_carrot_crop[age=3]', 2, note='carrots')
        if c and G[add(c, (0, -1, 0))] in (KIND[SAND], KIND[FLOOR]):
            G[add(c, (0, -1, 0))] = 'minecraft:coarse_dirt'
    c = put((-61, 69, 214), 'mcslime:chicken_nest', 2, note='nests')
    for q in ((-83, 69, 184), (-76, 69, 197), (-66, 69, 206), (-57, 69, 194), (-59, 69, 211), (-48, 69, 211), (-61, 69, 216)):       # stand-in for SR2's glowing corals
        c = put(q, L + 'coral_fan[waterlogged=false]', 2, note='glowing corals')
        if c:
            G[add(c, (0, 1, 0))] = 'minecraft:light[level=12,waterlogged=false]'
    for x, y, z, h in ((-86, 69, 185, (2, 1)), (-81, 69, 198, (1, 3)), (-72, 69, 202, (2, 3)), (-67, 69, 207, (2, 1)), (-55, 69, 193, (1, 2)), (-51, 69, 211, (1, 2)), (-59, 69, 220, (1, 2))):
        reef(x, y, z, h)
    apse_reefs()
    whole, ww.full = ww.full, lambda p: whole(p) and p not in CUT
    for x, z in ((-71, 191), (-73, 195), (-62, 194), (-58, 201), (-52, 203), (-57, 207), (-50, 213), (-59, 214), (-54, 227), (-57, 235), (-51, 238)):
        y = next((y for y in range(74, 88) if (x, y, z) in ww.INSIDE and ww.full((x, y + 1, z)) and (x, y, z) not in G), None)
        if y is not None:
            kelp(x, z, y, random.randint(2, 4))
    for x, y, z, side, n in ((-46, 76, 214, 'east', (3, 4)), (-46, 73, 224, 'east', (2, 3)), (-46, 71, 235, 'east', (3,)), (-63, 76, 217, 'west', (3,))):
        ivy(x, y, z, side, n)
    ww.full = whole


def apse_reefs():
    """SR2's great red corals along the shelves, where a whole cell is free"""
    for y, hs in ((74, (1, 2, 1, 2, 1)), (78, (2, 1, 3, 1, 2))):
        spots = sorted({(int(np.floor(APSE[0] + 8 * np.cos(a))), y, int(np.floor(APSE[2] + 8 * np.sin(a)))) for a in np.radians(np.arange(122, 292, 4))}, key=lambda c: (np.arctan2(c[2] + .5 - APSE[2], c[0] + .5 - APSE[0]) - 1) % (2 * np.pi))
        spots = [c for c in spots if c in ww.INSIDE and c not in G and add(c, (0, -1, 0)) in {**CUT, **G}]
        for i, c in enumerate(spots[::2]):
            n = 0
            for h in range(hs[i % 5] if y == 78 else 1):
                q = add(c, (0, h, 0))
                if q in ww.INSIDE and q not in G and add(q, (0, 1, 0)) in ww.INSIDE:
                    G[q] = L + 'coral_block'
                    n += 1
            q = add(c, (0, n, 0))
            if q in ww.INSIDE and q not in G:
                G[q] = L + ('coral[waterlogged=false]' if i % 2 or not n else 'coral_fan[waterlogged=false]')
            log['corals on the shelves'] += 1
        for i, c in enumerate(spots[1::2]):
            if c not in G and i % 2 == 0:
                G[c] = 'minecraft:light[level=11,waterlogged=false]'


def light():
    for x, y, z in sorted(ww.INSIDE):
        if (x + y // 3 % 2 * 2) % 4 == 0 and (z + y // 3 % 2 * 2) % 4 == 1 and y in (65, 68, 71, 74, 77, 80, 83) and (x, y, z) not in G and (x, y, z) not in MECH:
            G[x, y, z] = 'minecraft:light[level=15,waterlogged=false]'
            log['unseen lights'] += 1


def mechanisms():
    for y in range(69, 75):
        for z in range(201, 207):
            MECH[-44, y, z] = 'mcslime:unstable_wall'
    x, z, _, y = DRUMS[1]
    for i in range(9):
        MECH[int(np.floor(x)) - 1 + i % 3, y, int(np.floor(z)) - 1 + i // 3] = f'{L}geyser_small[cell={i},patina=true]'


def furnish():
    grounds()
    slope_sand()
    channels()
    for p, b in pipes().items():
        assert p not in CUT and (p in ww.INSIDE or p in G), ('pipe', p, CUT.get(p), G.get(p))
        G[p] = b
        ww.INSIDE.discard(p)
    mechanisms()
    ww.KEEP.update(MECH)
    keep = lambda *b: ww.KEEP.update((x, y, z) for x in range(b[0], b[1]) for y in range(b[2], b[3]) for z in range(b[4], b[5]))
    ww.KEEP.update((x, y, z) for x in range(-80, -58) for y in range(69, 74) for z in range(172, 200) if abs(S(x + .5, z + .5) - DOOR11) < 5 and T(x + .5, z + .5) > -70)       # ways that stay clear
    keep(-58, -44, 69, 74, 201, 208)
    keep(-57, -51, 60, 74, 206, 248)
    lamps()
    furniture()
    plants()
    light()


def seen(o):
    """as in ww_lower_b_70.py: where a round's own surface is what one meets: [from, to, bits]"""
    if o.run == 'y':
        side, up = np.array((1., 0, 0)), np.array((0, 0, 1.))
    else:
        side, up = np.array((-o.u[2], 0, o.u[0])) / np.hypot(o.u[0], o.u[2]), np.array((0, 1., 0))
    if o.run == 'z' and abs(o.u[1]) > 1e-9:                    # a sloping one is round square to its axis
        return []
    t = np.arange(o.t0 + .125, o.t1, .25)
    a = np.radians(3.75 + 7.5 * np.arange(24 if o.half else 48))
    way = np.cos(a)[:, None] * side + np.sin(a)[:, None] * up
    ok = np.ones((len(t), len(a)), bool)
    for d in (-.25, .25):
        p = np.array(o.at, float) + way * (o.r + d)
        p = p[None] + o.u * ((t[:, None] - p[None, :, o.k]) / o.u[o.k])[..., None]
        for q in [(0, 0, 0)] + [(x, y, z) for x in (-.125, .125) for y in (-.125, .125) for z in (-.125, .125)]:
            ok &= open_(p + q) == ((d < 0) == (o.solid == 'out'))
        ok &= o.within(p) if d < 0 else True
        if o.when:
            ok &= o.when(p[..., 0], p[..., 1], p[..., 2])
        for i, j in np.argwhere(ok):
            c = tuple(int(v) for v in np.floor(p[i, j]))
            on = tuple(int(v) for v in np.floor(p[i, j] - way[j] * d))
            ok[i, j] = c not in PANES and not any(q in TAKEN or ENDS(*(np.array(q) + .5)) for q in (c, on))
    rows = []
    for x, line in zip(t, ok):
        bits = f'{sum(1 << int(i) for i in np.flatnonzero(line)):x}'
        if rows and rows[-1][1] == x - .125 and rows[-1][2] == bits:
            rows[-1][1] = float(x + .125)
        elif bits != '0':
            rows.append([float(x - .125), float(x + .125), bits])
    return rows


def write_mechs(path, lo, size):
    entry = lambda kind, node, mod, **more: {'kind': kind, 'sr2_node': node, 'struct': [int(a - b) for a, b in zip(mod, lo)] if mod else None, 'mod': list(mod) if mod else None, **more}
    mechs = [
        entry('不穩定牆 3（後面是鋼之聖所）', '12 號門的不穩定牆', (-44, 69, 201), block='mcslime:unstable_wall', cells='6×6 一層：x=-44、y 69..74、z 201..206，mod／struct 是最低最北那格。', note='牆後面是 ww_steel 的走廊。'),
        entry('間歇泉（圓花台上）', 'geyser（下層 C）', (-63, 72, 199), block='mcslime:labyrinth_geyser_small[patina=true]', note='3×3×1，mod／struct 是中心格。'),
        entry('稜晶不穩定場', 'StabilizingFieldSpawner（下層 C）', (-63, 75, 199), block='缺', note='SR2 中心在 (-62.2, 74.8, 199)，就在間歇泉上方。出現的條件查不到。'),
        entry('雞窩', 'chicken nest', (-61, 69, 214), block='mcslime:chicken_nest', note='SR2 在 (-62.4, 69, 214)。已經放進 nbt。'),
        entry('門 11（往下層隧道 B）', 'labyArchway（下層 C）', None, block='沒有門，一直開著', note='走道從 T -31 接過來，軸線 S 49，地板 69，寬 7。'),
        entry('門 13（往主塔）', 'labyBlock_Arch_A_03（z 244）', None, block='沒有門，一直開著', note='門洞 x -59..-49、地板 63、頂 73，走道做到 z 247。'),
    ]
    pools = []
    for name, cells in POOLS.items():
        for y in sorted({p[1] for p in cells}):
            c = {p for p in cells if p[1] == y}
            rim = {add(p, (a, 0, b)) for p in c for a, b in FLAT} - c
            pools.append({'name': f'{name} y{y}', 'surface_y': round(y + .89, 2), 'rim_top_y': min([y + (2 if add(q, (0, 1, 0)) in G else 1) for q in rim]), 'cells_mod': [list(p) for p in sorted(c)]})
    num = lambda v: [round(float(x), 6) for x in v]
    rounds = [(o, seen(o)) for o in ALL if isinstance(o, Round)]
    doc = {'building': 'ww_lower_c', 'sr2_cell': 'zoneLabStrandEntranceMain_B/cellWaterWorks_LowerTunnels_C', 'origin_mod_y100': [int(v) for v in lo], 'size': [int(v) for v in size], 'scale': .7,
           'scale_note': '使用者：「70%」。x = 0.7(SR2x-1378)，y = 100+0.7(SR2y-73)，z = 20-0.7(SR2z+1059)；放進地圖的位置還沒決定。',
           'turned_note': '大廳照下層隧道 B 的斜方向（走 2 格、橫 1 格）：T = x - 2z + 383、S = 2x + z，除以 √5 是格數；大廳軸線 T = -76。廊道是正的，軸線 x = -54。',
           'build_steps': ['python -I scripts/sr2/ww_lower_c_70.py（要先有 ww_lower_a.nbt、ww_lower_b.nbt、ww_courtyard.nbt）'],
           'joins': '11 號門接 ww_lower_b（T -31）；12 號門往鋼之聖所（ww_steel，x -42）、13 號門往主塔（z 247）。頂在 y 90 以下（上面是天空區的花園）。',
           'note': '結構座標 = mod − origin。間歇泉和不穩定牆不放進 nbt（要看全貌：--with-mechs=<檔案>）。',
           'round_note': '和 ww_lower_b_mechs.json 一樣；斜拱頂和圓頂不列露出的點（seen 是空的）。',
           'rounds': [{'name': o.name, 'at': num(o.at), 'along': num(o.u), 'run': o.run, 'r': o.r, 't': [o.t0, o.t1], 'half': o.half, 'leg': o.leg or o.r, 'solid': o.solid, 'clip': [[num(n), round(float(c), 6)] for n, c in o.clip], 'seen': v} for o, v in rounds],
           'mechs': mechs, 'falls': [], 'pools': pools, 'pools_note': '水只准在 cells_mod 這些格子（check_building.py 會查）。',
           'stand_ins': ['史萊姆頭噴水台：石史萊姆像', '長壁燈：壁龕燈', '粉紅和藍色發光珊瑚：珊瑚扇加隱形光源', '牆上花槽：原版的深海磷石和氧化銅材質', '海草和珊瑚：現有的種類'],
           'not_built': ['斜坡兩側的水溝格柵', '庫貝莓樹 (-51,72.8,216.8)', '箱子 (-84.4,68.8,187)', '藍色泡泡珊瑚串', '稜晶不穩定場', '12 號門後的鋼之聖所、13 號門後的主塔']}
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(stones.texts(doc), f, ensure_ascii=False, indent=1)
        f.write('\n')


def build(root=''):
    random.seed(16)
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
    solid = np.zeros(n, bool)                                 # nothing hangs loose at the edges
    for p in set(G) | set(CUT):
        solid[tuple(np.array(p) - LO)] = True
    lab, _ = ndimage.label(solid)
    most = np.bincount(lab.ravel())[1:].argmax() + 1
    for p in list(G):
        if lab[tuple(np.array(p) - LO)] != most:
            del G[p]
    recolour()
    furnish()
    linings()
    for c in POOLS.values():
        c -= {p for p in c if p in CUT}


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
