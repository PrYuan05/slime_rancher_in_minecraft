"""The Waterworks' second lower tunnel at 70%, to sr2_bld/ww_lower_b.nbt: the hall behind the gatehouse, the deep pit with the walkway that
rises out of it, the room with the round windows.

SR2's cellWaterWorks_LowerTunnels_B (zoneLabStrandEntranceMain_B); sizes measured in the model. Frame and helpers: ww_corridor_70.py and on.
From the pit's middle on SR2 turns the building by 30 degrees; here it is two blocks along to one across (26.6), so that the turned parts
repeat. There T = x - 2z + 383 counts across (north is more) and S = 2x + z along; a block is sqrt(5) of either.

  hall    x -117..-95, z 146..161, floor 69, ceiling 81, coves of radius 5; the west end round; door 9 in the south, an alcove in the north
  pit     x -95.., z 142..161, then T -21..21 as far as S 26; an abyss, dark from 63 down: sea to 51.9, bottom 38 (nothing solid below 35:
          the labyrinth keeps y 34 and lower free). No way across: SR2's walkway rises when the button in the ceiling is hit; mechs.json has its cells
  room    S 36..62, T -21..21; the great arch to the pit in the west, three round windows in the east (the sea behind), door 11 in the south

Run from the root of the repo: python -I scripts/sr2/ww_lower_b_70.py [--out=<.nbt>] [--with-mechs=<.nbt>]
It runs itself once more with --risen, which builds the same with the walkway up; what differs is the walkway (--walkway=no leaves that out).
"""
import sys, os, json, random, re, subprocess, tempfile
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage
import sr2_building, check_building
import ww_stones as stones
import ww_corridor_70 as ww
import ww_strand_70 as st
import ww_courtyard_70 as yard
import ww_lining as lin
from ww_lining import Round, Box
from ww_corridor_70 import G, MECH, POOLS, L, WATER, FLAT, SIX, add, full, put, ivy, kelp, reef, log, ring
from ww_strand_70 import paint, AIR, WALL, STONE, FLOOR, STEEL, SAND, ROCK, DUSK
from ww_courtyard_70 import INDIGO, tree, round_lamp

KIND = st.KIND
SBLD = 'src/main/resources/data/mcslime/structure/sr2_bld/'
OUT = SBLD + 'ww_lower_b.nbt'
RISEN = '--risen' in sys.argv
BOT = 38                                                       # of the pit
LO, HI = np.array((-124, 32, 132)), np.array((-32, 90, 190))
st.LO, st.HI, ww.HI = LO, HI, HI
R5 = 5 ** .5
AX, CROSS = (2, 0, 1), (-1, 0, 2)
NORTH = np.array((1, 0, -2)) / R5
UP_ONLY = ((0, -1, 0), -69)
WEST_OF, EAST_OF = ((19, 0, 4), -914), ((-19, 0, -4), 914)     # the plane through both corners of the bend


def T(x, z):
    return x - 2 * z + 383


def S(x, z):
    return 2 * x + z


def t_to(c):
    return (1, 0, -2), c - 383


def t_from(c):
    return (-1, 0, 2), 383 - c


def s_to(c):
    return (2, 0, 1), c


def s_from(c):
    return (-2, 0, -1), -c


def at(s, t, y=0.0):
    """the point with these S and T"""
    x = (2 * s + t - 383) / 5
    return x, y, s - 2 * x


def off(d, y):
    """the turned axis, d blocks to the north"""
    p = np.array((-80, y, 151.5)) + NORTH * d
    return tuple(p)


COVE = 21 / R5 - 7                                             # how far the turned coves' middles lie from the axis
TIERS = (69, 57)                                               # the blind arches in the pit, one row over the other
NICHE = 21 + R5


def deep(base):
    """the pit's stone, darker from tier to tier"""
    return lambda y: base if y >= 63 or base == 'indigo' else 'stone' if y >= 51 else 'indigo'


def post(name, x, z, r, top, step):
    """a round column from the pit's bottom, in the stone of each tier"""
    return [Round(name, (x, a, z), (0, 1, 0), 'y', r, a, b, step, deep('pale')(a), half=False, solid='in', long=1) for a, b in ((BOT, 51), (51, 63), (63, top))]


def shapes():
    out = []
    # the hall
    out += [Round('hall cove', (-103, 76, z), (1, 0, 0), 'x', 5, a, b, 10, half=False, when=w) for a, b in ((-109, -97),) for z, w in ((151, lambda x, y, z: (z < 151) & (y > 76)), (156, lambda x, y, z: (z > 156) & (y > 76)))]
    out += [Round('rib', (-103, 76, z), (1, 0, 0), 'x', 4, a, b, 11.25, half=False, when=w, long=1) for a, b in ((-111, -109), (-97, -95)) for z, w in ((151, lambda x, y, z: (z < 151) & (y > 76)), (156, lambda x, y, z: (z > 156) & (y > 76)))]
    out += [Round('apse', (-111, 69, 153.5), (0, 1, 0), 'y', 7.5, 69, 81, 7.2, half=False, long=1, when=lambda x, y, z: x < -111)]
    out += [Round('door 9', (-103.5, 71.5, 161), (0, 0, 1), 'z', 3.5, 161, 164, 15, long=1, clip=(UP_ONLY,)), Round('alcove', (-103.5, 71.5, 146), (0, 0, 1), 'z', 3.5, 143, 146, 15, long=1, clip=(UP_ONLY,))]
    # the pit
    out += [Round('pit cove', (-95, 74, z), (1, 0, 0), 'x', 7, -95, -70, 7.5, half=False, when=w, clip=(WEST_OF,)) for z, w in ((149, lambda x, y, z: (z < 149) & (y > 74)), (154, lambda x, y, z: (z > 154) & (y > 74)))]
    dist = lambda x, z: T(x, z) / R5
    out += [Round('turned cove', off(d, 74), AX, 'x', 7, -100, -50, 7.5, half=False, when=w, clip=(EAST_OF, s_to(26))) for d, w in ((COVE, lambda x, y, z: (dist(x, z) > COVE) & (y > 74)), (-COVE, lambda x, y, z: (dist(x, z) < -COVE) & (y > 74)))]
    out += [Box('turned pit', (t_to(21), t_from(-21), EAST_OF, s_to(26)), BOT, 74), Box('turned pit, top', (t_to(COVE * R5), t_from(-COVE * R5), EAST_OF, s_to(26)), 73.5, 81),
            Box('pit', (((-1, 0, 0), 95), ((0, 0, -1), -142), ((0, 0, 1), 161), WEST_OF), BOT, 74), Box('pit, top', (((-1, 0, 0), 95), ((0, 0, -1), -149), ((0, 0, 1), 154), WEST_OF), 73.5, 81)]
    for k, y in enumerate(TIERS):
        out += [Round(f'niche N{k}', (-90.5, y, 142), (0, 0, 1), 'z', 3.5, 141, 142, 15, deep('pale')(y - 6), long=1, clip=(((0, -1, 0), 6 - y),)), Round(f'niche S{k}', (-88.5, y, 161), (0, 0, 1), 'z', 3.5, 161, 162, 15, deep('pale')(y - 6), long=1, clip=(((0, -1, 0), 6 - y),)),
                Round(f'turned niche N{k}', at(6, 21, y), CROSS, 'z', 3.5, 100, 200, 15, deep('pale')(y - 6), clip=(((0, -1, 0), 6 - y), t_from(21), t_to(NICHE))), Round(f'turned niche S{k}', at(12, -21, y), CROSS, 'z', 3.5, 100, 200, 15, deep('pale')(y - 6), clip=(((0, -1, 0), 6 - y), t_to(-21), t_from(-NICHE)))]
    # the great arch and the room
    out += [Round('great arch', off(0, 69), AX, 'x', 8.5, -100, 0, 180 / 27, half=False, low=-.01, clip=(UP_ONLY, s_from(26), s_to(36))), Box('room', (t_to(21), t_from(-21), s_from(36), s_to(62)), 69, 81),
            Round('recess', off(0, 69), AX, 'x', 8.5, -100, 0, 180 / 27, half=False, low=-.01, clip=(UP_ONLY, s_from(62), s_to(70))),
            Round('door 11', at(49, 0, 72.5), CROSS, 'z', 3.5, 100, 200, 15, clip=(UP_ONLY, t_to(-21), t_from(-31)))]
    out += [Round('window', off(d, y), AX, 'x', r, -100, 0, 22.5, half=False, clip=(s_from(70), s_to(75))) for d, y, r in ((-5.5, 71.6, 1.4), (0, 72.1, 1.9), (5.5, 71.6, 1.4))]
    # what stands in it
    up = (0, 1, 0)
    solid = dict(half=False, solid='in', long=1)
    out += post('drum', -76, 141, 4, 66, 9)
    out += [Round('drum band', (-76, 66, 141), up, 'y', 4.5, 66, 69, 7.5, **solid), Round('drum neck', (-76, 69, 141), up, 'y', 4, 69, 71, 9, **solid), Round('drum bowl', (-76, 71, 141), up, 'y', 5, 71, 73, 7.5, **solid)]
    if RISEN:
        out += [Round('walkway disc', (-80, 67, 151.5), up, 'y', 6.5, 67, 69, 6, **solid), Round('walkway foot', (-80, 65, 151.5), up, 'y', 5, 65, 67, 7.5, **solid), Round('walkway column', (-80, BOT, 151.5), up, 'y', 3.5, BOT, 65, 11.25, **solid),
                Box('walkway east', (t_to(2.5 * R5), t_from(-2.5 * R5), s_from(-6), s_to(26)), 67, 69, 'in')]
    out += [Round('roundel', (-79.5, 80, 151.5), up, 'y', 4.5, 80, 81, 7.5, **solid)]
    nose = 26 - 2 * R5
    for d in (4.5, -4.5):
        x, _, z = at(nose, d * R5)
        out += post('pier', x, z, 2, 69, 15) + [Box('pier', (t_to((d + 2) * R5), t_from((d - 2) * R5), s_from(nose), s_to(26)), BOT, 69, 'in')]
    for z in (147, 156):
        out += post('pier W', -93, z, 2, 69, 15)
    out += [Round('bed', (-103.5, 69, 153.5), up, 'y', 3.5, 69, 70, 11.25, **solid)]
    return out


def flat(p):
    """the open space whose sides lie along the axes"""
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    b = lambda x0, x1, y0, y1, z0, z1: (x > x0) & (x < x1) & (y > y0) & (y < y1) & (z > z0) & (z < z1)
    return (b(-111, -95, 69, 75, 146, 161) | b(-109, -97, 75, 76, 146, 161) | b(-111, -95, 75, 76, 147, 160) | b(-109, -97, 76, 81, 151, 156) | b(-111, -95, 76, 80, 151, 156)
            | b(-109, -98, 69, 77, 139, 143))


def stands(p):
    """solid, with sides along the axes: in the pit the piers in the west, the geyser's ledge in the corner behind one of them, the walkway's western part when it is up; in the hall's west end the beds"""
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    return (x > -95) & (RISEN & (x < -86) & (y > 67) & (y < 69) & (z > 149) & (z < 154) | (x < -90) & (y < 52) & (z > 158) | (x < -93) & (y < 69) & ((z > 145) & (z < 149) | (z > 154) & (z < 158))) | (y > 69) & ((x < -113) & (y < 70) | (x < -116) & (y < 71))


ALL = shapes()
OUTS, INS = [o for o in ALL if o.solid == 'out'], [o for o in ALL if o.solid == 'in']
by = lambda name: [o for o in ALL if o.name == name]
CUT, PANES, PRESS = {}, {}, {}
# the floor button upside down, its middle under the middle of the great round lamp (the model has four corners; half a block over)
BUTTON = {(x, y, z): [(f'body_{a}{b}{top}', (mx, 0, mz))] for y, top in ((79, ''), (78, '_top')) for a, x, mx in ((0, -81, 8), (1, -79, -8)) for b, z, mz in ((0, 152, -8), (1, 150, 8))}
ON = Round('door 11, on into the next building', at(49, 0, 72.5), CROSS, 'z', 3.5, 100, 200, 15, clip=(UP_ONLY, t_to(-30.9), t_from(-36)))
QUARTERS = np.array([(x, y, z) for z in range(4) for y in range(4) for x in range(4)]) / 4 + .125


def open_(p):
    a = np.array(flat(p)) | ON.within(p)                      # the cells our passage ends in are not a wall across it
    for o in OUTS:
        a |= o.within(p)
    for o in INS:
        a &= ~o.within(p)
    return a & ~stands(p)


def tank(p):
    return (S(p[..., 0], p[..., 2]) > 72.6) & (S(p[..., 0], p[..., 2]) < 92) & (np.abs(T(p[..., 0], p[..., 2])) < 25) & (p[..., 1] > 67) & (p[..., 1] < 77)


def shell():
    n = HI - LO
    CUTS, inside = lin.sort_cells([o for o in OUTS] + INS + [Stands()], flat, LO, HI)
    CUT.update({c: 'stone' for c in CUTS})
    g = np.stack(np.meshgrid(*[np.arange(a, b) + .5 for a, b in zip(LO, HI)], indexing='ij'), -1)
    M = np.full(tuple(n * 2), WALL, np.int8)
    big = lambda a: a.repeat(2, 0).repeat(2, 1).repeat(2, 2)
    room = np.zeros(n, bool)
    for c in inside:
        room[tuple(np.array(c) - LO)] = True
    wet = tank(g)
    room &= ~wet
    M[big(room)] = AIR
    for c in CUTS:
        wet[tuple(np.array(c) - LO)] = False
    M[big(wet)] = st.WET
    near = np.sqrt((np.mgrid[-3:4, -3:4, -3:4] ** 2).sum(0)) < 3.1
    seen = room | wet
    for c in CUTS:
        seen[tuple(np.array(c) - LO)] = True
    hull = ndimage.binary_dilation(seen, near)
    x, y, z = g[..., 0], g[..., 1], g[..., 2]
    seam = (z > 164) & (z < 166) & (y > 69) & np.where(y > 71.5, np.hypot(x + 103.5, y - 71.5) < 4.1, np.abs(x + 103.5) < 4.1)       # the gatehouse's passage starts with bare lining here: its shell is ours
    M[big(seam)] = AIR
    hull &= ~((z > 166) & (x < -95)) & ~((T(x, z) < -31) & (S(x, z) > 36) & (S(x, z) < 62) & (y > 66) & (y < 80))       # where the next building begins
    _, P, _, _, _ = check_building.load(SBLD + 'ww_lower_a.nbt')                                                    # the gatehouse is there first
    P = P + np.array(json.load(open(SBLD + 'ww_lower_a_mechs.json', encoding='utf-8'))['origin_mod_y100']) - LO
    hull[tuple(P[((P >= 0) & (P < n)).all(1)].T)] = False
    return M, hull


class Stands(Box):
    """`stands`, for sort_cells"""
    always = True

    def __init__(self):
        super().__init__('stands', (), 0, 1, 'in')

    def within(self, p, grow=0.0):
        return stands(p)


def build_floors():
    old = [WALL, STONE, DUSK]
    paint(FLOOR, (-120, -30, 67, 69, 132, 190), lambda x, y, z: (S(x, z) > 24) | (x < -94), over=old)
    paint(FLOOR, (-95, -60, 67, 69, 140, 170), lambda x, y, z: ~open_(np.stack(np.broadcast_arrays(x, y, z), -1)) & ((np.abs(T(x, z)) < 21) | (x < -80)) & (z > 142) & ((z < 161) | (x > -80)), over=old)


def niches(L_):
    """the backs of the turned blind arches, and the frames of all"""
    for k, y in enumerate(TIERS):
        for name, s, t, way in ((f'turned niche N{k}', 6, NICHE, -1), (f'turned niche S{k}', 12, -NICHE, 1)):
            n = -NORTH if way < 0 else NORTH
            c = np.array(at(s, t))
            wx = 4.2 * 2 / R5
            L_.wall(c - (0, 0, 0), n, c[0] - wx, c[0] + wx, y - 6, y + 4, 'indigo' if k else 'lilac')
        for name, t, way in ((f'niche N{k}', 142, 1), (f'niche S{k}', 161, -1)):
            L_.frame(by(name)[0], t, way)
        for name, t, way in ((f'turned niche N{k}', at(6, 21)[2], 1), (f'turned niche S{k}', at(12, -21)[2], -1)):
            L_.frame(by(name)[0], t, way)


def legs(L_, o, t, way, y0):
    """straight legs under an arch, stones 1 and 2 px proud by turns, along its own directions"""
    e = (o.u if o.turned else np.eye(3)[o.k]) * way * (np.sign(o.u[o.k]) if o.turned else 1)
    a = (o.at + o.u * ((t - o.at[o.k]) / o.u[o.k])) * 16
    side = np.cross((0, 1., 0), e)
    Q = np.stack([side, (0, 1., 0), e], 1)
    for s in (-1, 1):
        for y in range(y0, int(np.floor(o.at[1])) + 1):
            high = 16 if y + 1 <= o.at[1] else 8
            proud = 2 - (int(np.floor(o.at[1])) - y + (0 if s * (side @ o.side) > 0 else round(180 / o.step) - 1)) % 2      # by turns, as the arch's stones on them go on
            px, v = lin.brick(o.stone, 16, y * 5 + 1)
            tex = lambda n_: f'#{o.stone}{v}@{lin.light(n_, o.tone)}'
            faces = {'south': {'uv': lin.uv8([px[0], px[3] - high, px[2], px[3]]), 'texture': tex(e)}}
            faces |= {f: {'uv': lin.uv8([px[0] + 3, px[3] - high, px[0] + 3 + proud, px[3]]), 'texture': tex(Q @ lin.WAY[f])} for f in ('west', 'east')}
            faces |= {f: {'uv': lin.uv8([px[0], px[1] + 4, px[2], px[1] + 4 + proud]), 'texture': tex(Q @ lin.WAY[f])} for f in ('up', 'down')}
            m = np.array((a[0], y * 16 + high / 2, a[2])) + side * s * (o.r * 16 + 8)
            L_.box(m + e * proud / 2, Q, (16, high, proud), faces, m - e * 3, 0)


def steel_arc(L_, at_, e, r, low, spring):
    """a dark rib up the wall and along the cove, square to e. at_: the cove's middle; low: how far down it goes"""
    e = np.array(e, float) / np.linalg.norm(e)
    for s in (-1, 1):
        c, out0 = at_[s]
        for i in range(8):
            phi = np.radians((i + .5) * 11.25)
            out = np.cos(phi) * out0 + np.sin(phi) * np.array((0, 1., 0))
            Q = np.stack([e, out, np.cross(e, out)], 1)
            m = np.array(c) * 16 + out * (r * 16 - 1.5)
            w = int(np.ceil(2 * (r * 16) * np.tan(np.radians(5.625)))) + 1
            tone = lambda n_: '#steel_' + ('light' if n_[1] > .5 else 'deep' if n_[1] < -.5 else 'mid' if abs(n_ @ e) > .7 else 'dark')
            L_.box(m, Q, (6 + i % 2 * 2, 5, w), {f: {'uv': [4, 4, 5, 5], 'texture': tone(Q @ lin.WAY[f])} for f in ('west', 'east', 'down')}, m)
        Q = np.stack([e, out0, np.cross(e, out0)], 1)
        for y in range(low, int(spring)):
            m = np.array((c[0] * 16, y * 16 + 8, c[2] * 16)) + out0 * (r * 16 - 1.5)
            L_.box(m, Q, (8, 5, 16), {f: {'uv': [4, 4, 5, 5], 'texture': '#steel_' + t} for f, t in (('west', 'mid'), ('east', 'mid'), ('down', 'dark'))}, m)


def cone(L_):
    """what one hits: SR2's violet cone in the middle of the button, its pale tip down"""
    mid = np.array((-79.5, 78.25, 151.5)) * 16
    stone, tip = '!mcslime:block/labyrinth_violet_rock', '!mcslime:block/labyrinth_dusk_brick'
    lean = np.arctan2(3.5, 16)
    for i in range(8):
        a = np.radians(45 * i)
        e = np.array((np.cos(a), 0, np.sin(a)))
        u, n = e * np.sin(lean) + np.array((0, np.cos(lean), 0)), e * np.cos(lean) - np.array((0, np.sin(lean), 0))
        L_.box(mid + e * 8.25 - n, np.stack([np.cross(u, n), u, n], 1), (8, 16, 2), {'south': {'uv': [i % 2 * 8, 0, i % 2 * 8 + 8, 16], 'texture': stone}}, mid, 0)
    for k in (0, 1):
        side = {'uv': [3, 9, 13, 11], 'texture': tip}
        L_.box(mid - (0, 8 + k, 0), lin.about('y', 45 * k), (10, 2, 10), {'down': {'uv': [3, 2, 13, 12], 'texture': tip}, **{f: dict(side) for f in ('north', 'south', 'west', 'east')}}, mid, 0)


def linings():
    """twice: what stands out into cells no curve cuts gets those cells too"""
    lost = lay(False)
    more = {c for c in lost if c not in CUT and (c not in G or G[c] == WATER or 'minecraft:light[' in G[c]) and (c in ww.INSIDE or G.get(c) == WATER or any(add(c, d) in ww.INSIDE for d in SIX))}
    ww.INSIDE.difference_update(more)
    CUT.update({c: 'leg' for c in more})
    print('cells more for what stands out:', len(more), 'lost for good:', (lambda v: (len(v), sorted(v)[::max(1, len(v) // 30)]))({c for c in lay(True) if c not in CUT}))


def lay(last):
    for name in ('door 9', 'alcove', *(f'niche {w}{k}' for w in 'NS' for k in (0, 1))):                    # the straight sides of upright arches lie in whole blocks: the stones before them need cells
        o = by(name)[0]
        for t, way in {'door 9': [(161, -1)], 'alcove': [(146, 1)]}.get(name, [(142, 1) if ' N' in name else (161, -1)]):
            for a in (o.at[0] - 4, o.at[0] + 3):
                for y in range(int(o.at[1]) - (3 if name in ('door 9', 'alcove') else 0), int(o.at[1]) + 1):
                    CUT.setdefault((int(np.floor(a + .01)) if a < o.at[0] else int(np.floor(a + .51)), y, int(t) if way < 0 else int(t) - 1), 'leg')
    for c in np.ndindex(16, 8, 24):                           # the panes, a pixel or so thick to look at, a quarter block to walk into
        c = tuple(int(v) for v in np.array(c) + (-58, 68, 156))
        g = np.array(c) + QUARTERS
        pane = (np.abs(S(g[:, 0], g[:, 2]) - 71) < .6) & np.any([o.within(g, .2) for o in by('window')], 0)
        if pane.any():
            CUT.setdefault(c, 'leg')
            PANES[c] = sum(1 << int(j) for j in np.flatnonzero(pane))
            if c in G and (G[c] == WATER or 'light[' in G[c]):
                del G[c]
            ww.INSIDE.discard(c)
    for c in np.ndindex(3, 2, 3):                             # the button under the ceiling, to bump into
        c = tuple(int(v) for v in np.array(c) + (-81, 78, 150))
        g = np.array(c) + QUARTERS
        bump = np.hypot(g[:, 0] + 79.5, g[:, 2] - 151.5) < (1.6 if c[1] == 79 else 1.1)
        if c in BUTTON or bump.any():                         # y 78: also the cell the cone hangs in
            CUT.setdefault(c, 'leg')
            PRESS[c] = sum(1 << int(j) for j in np.flatnonzero(bump & (g[:, 1] > 78.5)))
            G.pop(c, None)
            ww.INSIDE.discard(c)
    L_ = lin.Lining(set(CUT))
    for o in ALL:
        if isinstance(o, Round) and o.name != 'window':
            L_.pieces(o, (lambda o_, q: any(b is not o_ and b.within(np.array((q[0], (o_.t0 + o_.t1) / 2, q[2])), .02) for b in INS if b.name.startswith('walkway')) or stands(np.array((q[0], (o_.t0 + o_.t1) / 2, q[2])))) if o.name.startswith(('walkway', 'pier')) else None)
    for name in ('door 9', 'alcove', *(f'niche {w}{k}' for w in 'NS' for k in (0, 1))):                    # the upright sides below them, where those are not whole blocks
        o = by(name)[0]
        for x, inner in ((int(np.floor(o.at[0] - o.r - .5)), 'east'), (int(np.floor(o.at[0] + o.r + .5)), 'west')):
            for z in range(int(o.t0), int(o.t1)):
                for y in range(int(o.at[1]) - 6, int(np.ceil(o.at[1]))):
                    if (x, y, z) in CUT:
                        L_.jamb((x, y, z), inner, y, o.stone, o.tone)
    for name, t0, t1, y0 in (('door 11', -31, -21, 69), ('turned niche N0', 21, NICHE, 63), ('turned niche N1', 21, NICHE, 51), ('turned niche S0', -NICHE, -21, 63), ('turned niche S1', -NICHE, -21, 51)):
        o = by(name)[0]
        s = S(o.at[0], o.at[2])
        for way in (-1, 1):
            q = s + way * o.r * R5
            L_.wall(at(q, -21 if t0 < 0 else 21), -way * np.array(AX) / R5, *sorted((at(q, t0)[2], at(q, t1)[2])), y0, int(np.ceil(o.at[1])), deep('pale'))
    P0 = (-78, 0, 142)
    P1 = (-82, 0, 161)
    holes = lambda w: [o for o in OUTS if o.name.startswith(f'turned niche {w}')]
    L_.wall(P0, -NORTH, -90, at(26, 21)[0], BOT, 74, deep('pale'), 0, holes('N'), (EAST_OF,))                         # the turned pit's sides
    L_.wall(P1, NORTH, -90, at(26, -21)[0], BOT, 74, deep('pale'), 0, holes('S'), (EAST_OF,))
    west, east = -np.array(AX) / R5, np.array(AX) / R5
    span = lambda s, t0, t1: sorted((at(s, t0)[2], at(s, t1)[2]))
    arch, rec = by('great arch')[0], by('recess')[0]
    c26, c36, c62, c70 = (np.array(at(s, 0)) for s in (26, 36, 62, 70))
    L_.wall(c26, west, *span(26, -21, 21), BOT, 69, deep('pale'))
    L_.wall(c26, west, *span(26, -21, 21), 69, 81, 'pale', 0, (arch,))
    L_.wall(c36, east, *span(36, -21, 21), 69, 81, 'pale', 0, (arch,))
    L_.wall(c62, west, *span(62, -21, 21), 69, 81, 'pale', 0, (rec,))
    L_.wall(c70, west, *span(70, -19.5, 19.5), 69, 78, 'indigo', 0, by('window'))
    L_.wall(at(49, 21), -NORTH, at(36, 21)[0], at(62, 21)[0], 69, 81)
    L_.wall(at(49, -21), NORTH, at(36, -21)[0], at(62, -21)[0], 69, 81, 'pale', 0, by('door 11'))
    # the solid things' flat sides
    for t, n in ((2.5 * R5, NORTH), (-2.5 * R5, -NORTH)) if RISEN else ():
        L_.wall(at(12, t), n, at(-6, t)[0], at(26, t)[0], 67, 69, 'stone')
    nose = 26 - 2 * R5
    for d in (4.5, -4.5):
        for q, n in ((d + 2, NORTH), (d - 2, -NORTH)):
            L_.wall(at(nose, q * R5), n, at(nose, q * R5)[0], at(26, q * R5)[0], BOT, 69, 'indigo')
    niches(L_)
    for name, t, way in (('door 9', 161, -1), ('alcove', 146, 1)):
        L_.frame(by(name)[0], t, way)
        legs(L_, by(name)[0], t, way, 69)
    for o in by('rib'):
        for t, way in ((o.t0, -1), (o.t1, 1)):
            if t != -111:
                L_.frame(o, t, way)
    L_.frame(arch, at(26, 0)[0], -1, metal='steel')
    L_.frame(arch, at(36, 0)[0], 1, metal='steel')
    L_.frame(rec, at(62, 0)[0], -1, metal='steel')
    d11 = by('door 11')[0]
    L_.frame(d11, at(49, -21)[2], -1)
    legs(L_, d11, at(49, -21)[2], -1, 69)
    for o in by('window'):
        L_.pieces(o)
        L_.frame(o, at(70, 0)[0] + (o.at - np.array(off(0, 0)))[0], -1, metal='brass')
        c = o.at + o.u * ((at(71, 0)[0] + (o.at - np.array(off(0, 0)))[0] - o.at[0]) / o.u[0])
        f = {'uv': [7, 7, 8, 8], 'texture': '#pane'}
        for a in (-1, 1):
            L_.box(c * 16 + o.side * a * 12, np.stack([o.side, (0, 1., 0), np.cross(o.side, (0, 1., 0))], 1), (24, 48, 1), {'north': f, 'south': f}, c * 16 + o.side * a * 20)
    up = np.array((0, 0, 1.))
    steel_arc(L_, {-1: ((-84, 74, 149), -up), 1: ((-84, 74, 154), up)}, (1, 0, 0), 7, 62, 74)
    q = np.array(at(3, 0, 74))
    steel_arc(L_, {-1: (q + NORTH * COVE, NORTH), 1: (q - NORTH * COVE, -NORTH)}, AX, 7, 62, 74)
    cone(L_)
    if not last:
        return L_.lost
    L_.lids(open_, sheet)
    stone = [c for c in CUT]
    bits = lin.solid_bits(stone, open_)
    for c in stone:
        els = L_.els[c]
        bits[c] |= PANES.get(c, 0) | PRESS.get(c, 0)
        for path, move in BUTTON.get(c, ()):
            L_.graft(c, 'labyrinth_floor_button/' + path, lin.about('x', 180), move)
        if c in ROUND_LAMPS:
            L_.graft(c, 'labyrinth_ceiling_lamp/turn0_0', *ROUND_LAMPS[c])
        G[c] = lin.part(els, bits[c], 'lamp' if c in ROUND_LAMPS else 'glass' if c in PANES else 'wet' if c[1] < 52 and c[0] >= -95 and bits[c] != (1 << 64) - 1 else 'stone')
        log['cells of round lining'] += 1
        log['of them with nothing drawn'] += not els
    return L_.lost


def sheet(c, way):
    if way == 'up' and c[1] in (69, 70) and c[0] < -113:
        return 'sr2_sand'
    if way == 'up' and (c[1] == 72 or c[1] == 69 and c[0] < -95):
        return 'labyrinth_dusk_brick'
    if way == 'down' and c[1] == 80 and near(c, -79.5, 151.5, 6):
        return 'labyrinth_dusk_brick'
    return 'labyrinth_wine_brick' if way == 'up' else 'labyrinth_pale_brick'


def recolour():
    """darker stone low in the pit and round the hall's foot"""
    for p, s in list(G.items()):
        x, y, z = p
        if not s.startswith(KIND[WALL]) or not any(add(p, (a, 0, b)) in ww.INSIDE for a, b in FLAT):
            continue
        if y in (69, 75) and x < -95:
            G[p] = KIND[STONE] + s[len(KIND[WALL]):]
        if x >= -96 and y < 63:
            G[p] = (KIND[STONE] if y >= 51 else L + 'indigo_brick') + s[len(KIND[WALL]):]
        if z in (140, 162) and -95 <= x < -84 and (51 <= y <= 60 or 63 <= y <= 72):
            G[p] = (KIND[st.LILAC] if y >= 63 else L + 'indigo_brick') + s[len(KIND[WALL]):]
    for p, s in list(G.items()):
        if BOT - 1 <= p[1] < BOT and s == KIND[WALL]:
            G[p] = L + 'indigo_brick'


def sea():
    cells = {p for p in ww.INSIDE if p[1] < 52 and p[0] >= -95 and p not in G}
    for p in cells:
        G[p] = WATER
    POOLS['坑底的海'] = cells
    POOLS['窗外的水族箱'] = {p for p, s in G.items() if s == WATER and p not in cells}


FALLS = {}


def near(p, x, z, r):
    return np.hypot(p[0] + .5 - x, p[2] + .5 - z) < r


def grounds():
    """sand and water on what stands in the rooms"""
    for p, s in list(G.items()):
        x, y, z = p
        up = add(p, (0, 1, 0))
        if y == 69 and near(p, -103.5, 153.5, 2.8) or x < -113 and y in (69, 70) and (up not in G):
            G[p] = KIND[SAND]
    for x in range(-119, -112):                               # the beds' kerbs
        for z in range(145, 162):
            for y, edge in ((69, -114), (70, -117)):
                if x == edge and (x, y, z) in G:
                    G[x, y, z] = KIND[STONE]
    bowl = {(x, 72, z) for x in range(-81, -71) for z in range(142, 146) if near((x, 0, z), -76, 141, 3.6) and (x, 72, z) in G}
    for p in bowl:
        G[p] = WATER
    POOLS['圓柱頂的水'] = bowl


def pipes():
    """a grate in the blind arch, water pouring from it into the pit"""
    s = ww.Laid()
    s.seat((-91, 68, 141), '+z')
    s.piece('round_grate', (-91, 68, 142), '+z')
    FALLS['坑北牆格柵'] = [(x, 143, 67) for x in (-92, -91, -90)]
    return s


def lamps():
    for x in range(-84, -75):
        for z in range(147, 156):
            if (x, 80, z) in G:
                G[x, 80, z] = 'minecraft:pearlescent_froglight' if abs(x + 80) < 2 and abs(z - 151) < 2 else KIND[DUSK]
    ring(9, (-80, 79, 151), 'down')                           # SR2's great round lamp with the button that raises the walkway
    ring(5, (-80, 79, 151), 'down')                           # the button itself: BUTTON
    for x, z, y in ((-78, 149, 74), (-82, 153, 74), (-57, 167, 74), (-62, 165, 74)):
        ww.hang(x, z, y)
    for x, y, z, side in ((-99, 73, 146, 'south'), (-109, 73, 146, 'south'), (-99, 73, 160, 'north'), (-109, 73, 160, 'north')):
        ww.capsule(x, y, z, side)
    p = (-119, 74, 153)
    if p in CUT or (-120, 74, 153) in G:                      # the round lamp in the apse
        q = (-119, 74, 153)
        CUT.setdefault(q, 'leg')
        ROUND_LAMPS[q] = (lin.about('z', 90), (8, 0, 0))


ROUND_LAMPS = {}


def columns():
    for x, z in ((-58, 154), (-51, 158), (-65, 167), (-58, 170)):
        if all((x + a, y, z + b) not in G and (x + a, y, z + b) not in CUT for a in (0, 1) for b in (0, 1) for y in range(69, 81)):
            ww.pillar(x, z, 69, 81)
        else:
            log[f'no room: pillar {x} {z}'] += 1


def furniture():
    G[-104, 70, 153] = ww.statue('smiling', 12, 'floor', 3.6)
    for a in (('_group', -109, 69, 148), ('', -109, 69, 141), ('_wide', -106, 69, 140), ('_group', -101, 69, 141), ('_group', -98, 69, 157), ('_group', -116, 70, 149), ('_group', -63, 69, 154), ('', -66, 69, 155), ('_group', -55, 69, 157), ('_group', -53, 69, 168)):
        st.boulder(*a)
    put((-53.5, 69, 172.5), f'{L}pot_round[plant=pink]', 3, note='pots')


def plants():
    for a in ((-108, 149, 3.2, 69), (-99, 158, 3.4, 69), (-98, 149, 2.6, 69), (-104, 142, 5, 69, 1.4), (-109, 158, 2.6, 69), (-57, 169, 4, 69), (-63, 166, 3, 69), (-47, 166, 2.6, 69), (-66, 158, 2.6, 69)):
        ww.sand(*a)
    big = lambda i: L + ('broad_grass' if i % 3 else 'bud_grass')
    for i, q in enumerate(((-106, 70, 153), (-102, 70, 153), (-104, 70, 155), (-103, 70, 151), (-105, 70, 152), (-102, 70, 155), (-116, 70, 157), (-115, 70, 150), (-118, 71, 151), (-118, 71, 156), (-117, 71, 149), (-114, 70, 158), (-108, 69, 147),
                           (-98, 69, 158), (-99, 69, 147), (-62, 69, 156), (-57, 69, 159), (-52, 69, 163), (-49, 69, 165), (-61, 69, 169), (-55, 69, 171), (-107, 69, 142))):
        put(q, big(i), 2, note='seaweed')
    for i, q in enumerate(((-116, 70, 154), (-114, 70, 152), (-114, 70, 155))):
        c = put(q, 'mcslime:slime_carrot_crop[age=3]', 1, note='carrots')
        if c:
            G[add(c, (0, -1, 0))] = 'minecraft:coarse_dirt'
    for q in ((-105, 70, 155), (-118, 71, 154), (-60, 69, 157), (-54, 69, 160), (-100, 69, 157)):              # stand-in for SR2's glowing blue corals
        c = put(q, L + 'coral_fan[waterlogged=false]', 2, note='glowing corals')
        if c:
            G[add(c, (0, 1, 0))] = 'minecraft:light[level=12,waterlogged=false]'
    for x, y, z, h in ((-61, 69, 153, (3, 4)), (-58, 69, 155, (2, 3)), (-117, 71, 157, (2, 1)), (-100, 69, 148, (1, 2)), (-52, 69, 172, (2, 1))):
        reef(x, y, z, h)
    for x, z in ((-74, 144), (-78, 144), (-76, 145)):         # what grows over the drum's rim
        put((x, 73, z), big(x), 1, note='on the drum')
    whole, ww.full = ww.full, lambda p: whole(p) and p not in CUT
    for x, z in ((-107, 153), (-100, 155), (-91, 150), (-88, 153), (-84, 150), (-72, 155), (-68, 158), (-56, 162), (-52, 168), (-65, 167), (-47, 164), (-114, 153)):
        y = next((y for y in range(74, 82) if (x, y, z) in ww.INSIDE and ww.full((x, y + 1, z)) and (x, y, z) not in G), None)
        if y is not None:
            kelp(x, z, y, random.randint(2, 4))
    for x, y, z, side, n in ((-94, 73, 142, 'north', (3, 5, 4)), (-86, 73, 142, 'north', (2, 4, 3)), (-93, 73, 160, 'south', (4, 6, 3)), (-84, 73, 160, 'south', (3, 5)), (-107, 74, 146, 'north', (2,))):
        ivy(x, y, z, side, n)
    ww.full = whole


def sea_life():
    wet_ = POOLS['窗外的水族箱']                               # the pit stays bare and dark
    for p in sorted(wet_):
        if G.get(p) != WATER or not full(add(p, (0, -1, 0))):
            continue
        q = random.random()
        G[add(p, (0, -1, 0))] = KIND[SAND] if G[add(p, (0, -1, 0))].startswith((KIND[WALL], KIND[STONE], KIND[SAND])) else G[add(p, (0, -1, 0))]
        if q < .06:
            n = random.randint(2, 5)
            if all(G.get(add(p, (0, i, 0))) == WATER for i in range(n + 1)):
                for i in range(n):
                    G[add(p, (0, i, 0))] = 'minecraft:kelp_plant' if i < n - 1 else 'minecraft:kelp[age=25]'
                log['tall weed'] += 1
        elif q < .2:
            G[p] = 'minecraft:seagrass'
        elif q < .3:
            G[p] = L + random.choice(('coral', 'coral_fan', 'anemone')) + '[waterlogged=true]'
            log['corals in water'] += 1
    for x, y, z in sorted(wet_):                              # SR2's water glows blue
        if x % 4 == 0 and z % 4 == 0 and y in (69, 72, 75) and G[x, y, z] == WATER:
            G[x, y, z] = 'minecraft:light[level=15,waterlogged=true]'
            log['unseen lights in water'] += 1


def light():
    """unseen lights through the open space; none in the pit, which gets darker the deeper"""
    for x, y, z in sorted(ww.INSIDE):
        if (x + y // 3 % 2 * 2) % 4 == 0 and (z + y // 3 % 2 * 2) % 4 == 1 and y in (66, 71, 74, 77, 79) and (x, y, z) not in G and (x, y, z) not in MECH:
            G[x, y, z] = 'minecraft:light[level=15,waterlogged=false]'
            log['unseen lights'] += 1


def walkway(root):
    """what the pit has more, or otherwise, when SR2's button has raised the walkway: {cell: state}"""
    f = os.path.join(tempfile.mkdtemp(), 'risen.nbt')
    subprocess.run([sys.executable, '-X', 'utf8', os.path.abspath(__file__), '--risen', '--out=' + f, *(['--root=' + root] if root else [])], check=True, stdout=subprocess.DEVNULL)
    _, P, k, names, _ = check_building.load(f)
    P = P + np.array(json.load(open(f[:-4] + '_mechs.json', encoding='utf-8'))['origin_mod_y100'])
    up = {tuple(p): names[i] for p, i in zip(P.tolist(), k.tolist())}
    close = lambda p: -96 <= p[0] < -60 and p[1] < 70 and (np.hypot(p[0] + 80, p[2] - 151) < 9 or 147 <= p[2] < 156 and p[0] < -80 or abs(T(p[0] + .5, p[2] + .5)) < 3.6 * R5 and -8 < S(p[0] + .5, p[2] + .5) < 30)
    stone = re.compile('_lining|_brick|_stone')
    more = {p: s for p, s in up.items() if close(p) and stone.search(s) and stones.block(G.get(p, '')) != s}
    gone = [p for p, s in G.items() if close(p) and stone.search(s) and p not in up and p[1] >= BOT]          # under the column the bottom just stays
    assert more and not gone, gone[:5]
    return more


def mechanisms():
    for i in range(9):                                        # in the corner, half behind a pier: up from the sea to the hall
        p = (-95 + i % 3, 52, 158 + i // 3)
        G.pop(p, None)
        MECH[p] = f'{L}geyser_small[cell={i},patina=true]'
    for name, tops in FALLS.items():
        cells = []
        for x, z, y in tops:
            while y >= LO[1] and G.get((x, y, z)) != WATER and (x, y, z) not in G:
                cells.append((x, y, z))
                y -= 1
        FALLS[name] = cells
        MECH.update({p: 'minecraft:water[level=8]' for p in cells})


def furnish():
    grounds()
    s = pipes()
    for p, b in s.items():
        G[p] = b
        CUT.pop(p, None)
        ww.INSIDE.discard(p)
    mechanisms()
    ww.KEEP.update(MECH)
    keep = lambda *b: ww.KEEP.update((x, y, z) for x in range(b[0], b[1]) for y in range(b[2], b[3]) for z in range(b[4], b[5]))
    keep(-106, -101, 69, 74, 157, 166)                        # ways that stay clear
    keep(-110, -86, 69, 74, 150, 153)
    keep(-98, -62, 69, 74, 150, 156)
    ww.KEEP.update((x, y, z) for x in range(-70, -50) for y in range(69, 74) for z in range(160, 180) if T(x + .5, z + .5) < -4 and abs(S(x + .5, z + .5) - 49) < 5)
    columns()
    lamps()
    furniture()
    plants()
    sea_life()
    light()


def seen(o):
    """where a round's own surface is what one meets, not a flat side, another round or a pane: [from, to, bits]: the run in steps of 1/4, bit i for 3.75 + 7.5 i degrees"""
    if o.run == 'y':
        side, up = np.array((1., 0, 0)), np.array((0, 0, 1.))
    else:
        side, up = np.array((-o.u[2], 0, o.u[0])) / np.hypot(o.u[0], o.u[2]), np.array((0, 1., 0))
    t = np.arange(o.t0 + .125, o.t1, .25)
    a = np.radians(3.75 + 7.5 * np.arange(24 if o.half else 48))
    way = np.cos(a)[:, None] * side + np.sin(a)[:, None] * up
    ok = np.ones((len(t), len(a)), bool)
    for d in (-.25, .25):
        p = np.array(o.at, float) + way * (o.r + d)
        p = p[None] + o.u * ((t[:, None] - p[None, :, o.k]) / o.u[o.k])[..., None]
        for q in [(0, 0, 0)] + [(x, y, z) for x in (-.125, .125) for y in (-.125, .125) for z in (-.125, .125)]:
            ok &= open_(p + q) == ((d < 0) == (o.solid == 'out'))
        ok &= o.within(p) if d < 0 else True                 # its own ends and sides
        if o.when:
            ok &= o.when(p[..., 0], p[..., 1], p[..., 2])
        for i, j in np.argwhere(ok):
            ok[i, j] = not {tuple(int(v) for v in np.floor(p[i, j]))} & (set(PANES) | set(PRESS))
    rows = []
    for x, line in zip(t, ok):
        bits = f'{sum(1 << int(i) for i in np.flatnonzero(line)):x}'
        if rows and rows[-1][1] == x - .125 and rows[-1][2] == bits:
            rows[-1][1] = float(x + .125)
        elif bits != '0':
            rows.append([float(x - .125), float(x + .125), bits])
    return rows


def write_mechs(path, lo, size, walk):
    entry = lambda kind, node, mod, **more: {'kind': kind, 'sr2_node': node, 'struct': [int(a - b) for a, b in zip(mod, lo)] if mod else None, 'mod': list(mod) if mod else None, **more}
    names = sorted(set(walk.values()))
    mechs = [
        entry('升降步道（按天花板按鈕才升起）', 'Tunnel_Pathway', (-80, 68, 151), block='預設沒有：nbt 裡沒有步道，坑是空的', gate='gate:ww_lower_b_walkway', default='absent',
              risen={'palette': names, 'cells_mod': [[*p, names.index(b)] for p, b in sorted(walk.items())]},
              note='SR2 平常沉在坑底，按下按鈕後升高約 29 格（70%）。risen 是升起後要放的方塊（最後一個數字是 palette 的編號）；收掉時把這些格子換回 nbt 原本的內容。會動的程式還沒做，之後和長路那兩座按鈕升起的石橋用同一套。'),
        entry('天花板按鈕（升起步道）', 'Tunnel_Pathway 的按鈕', (-80, 78, 151), block='外觀做好（labyrinth_floor_button 的模型朝下，在圓弧零件裡）；還不會動', gate='gate:ww_lower_b_walkway', note='朝下，掛在圓燈中間。SR2 要用水槍或跳起來碰。中心在 (-79.5, 151.5)，直徑約 3.3 格，y 78..80。'),
        entry('間歇泉（坑角，掉下去的人上來用）', '（SR2 沒有，我們加的）', (-94, 52, 159), block='mcslime:labyrinth_geyser_small[patina=true]', note='3×3×1，mod／struct 是中心格。在西南角、柱墩旁邊的窄台上，噴高約 22 格，回到西廳；到不了東邊。'),
        entry('稜晶不穩定場 1（西廳）', 'StabilizingFieldSpawner (1)', (-104, 74, 153), block='缺', note='SR2 在這裡生出不穩定稜晶場，直徑約 3 格。出現的條件查不到。'),
        entry('稜晶不穩定場 2（坑北，圓柱上方）', 'StabilizingFieldSpawner', (-78, 74, 143), block='缺', note='同上。'),
        entry('稜晶不穩定場 3（東室）', 'StabilizingFieldSpawner (2)', (-55, 76, 160), block='缺', note='同上。'),
        entry('門 9（往門房）', 'labyArchway01B_0 (1)', None, block='沒有門，一直開著', note='門洞 x -107..-101、y 69..75。z 164 以南是 ww_lower_a。'),
        entry('門 11（往下層隧道 C）', 'labyArchway（下層 C）', None, block='沒有門，一直開著', note='門洞中心在 (-61.2, 69, 171.4)，地面 69，寬 7、頂 76；走道沿 (-1, 0, 2) 的方向出去，做到 T -31。'),
    ]
    pools = []
    for name, cells in POOLS.items():
        for y in sorted({p[1] for p in cells}):               # check_building.py wants one entry a layer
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
    doc = {'building': 'ww_lower_b', 'sr2_cell': 'zoneLabStrandEntranceMain_B/cellWaterWorks_LowerTunnels_B', 'origin_mod_y100': [int(v) for v in lo], 'size': [int(v) for v in size], 'scale': .7,
           'scale_note': '使用者：「70%」。x = 0.7(SR2x-1378)，y = 100+0.7(SR2y-73)，z = 20-0.7(SR2z+1059)；放進地圖的位置還沒決定。',
           'turned_note': '坑的中段以東，SR2 把整棟轉 30 度；這裡轉 26.6 度（走 2 格、橫 1 格），零件才會重複。T = x - 2z + 383（北為正）、S = 2x + z，除以 √5 是格數；軸線 T = 0 通過 (-80, 151.5)。隔壁的下層隧道 C 也要照這個方向接。',
           'build_steps': ['python -I scripts/sr2/ww_lower_b_70.py（要先有 ww_lower_a.nbt）'],
           'joins': 'ww_lower_a：9 號門，z 164，兩棟沒有共用的格子。門 11 先開著，等下層隧道 C 蓋好再接。頂在 y 90 以下（上面是天空區的花園）。',
           'note': '結構座標 = mod − origin。噴泉和落水不放進 nbt（要看全貌：--with-mechs=<檔案>）。坑底的海面 y 51 和主中庭一樣是暫定，池底挖到 y 38（迷宮規定 y 34 以下不放實心方塊）；坑裡沒有燈，越深越暗；海裡的圓弧零件有水（kind 3）。',
           'round_note': 'labyrinth_waterworks_lining 的圓：at 是軸上一點（mod）、along 是軸的方向、r 半徑、t 是沿 run 軸從哪到哪；half：下半是直的；solid in 表示圓的裡面才是實心；clip：[n, c] 表示只留 n·p < c 的一邊；seen：[從, 到, 位元] 是圓面真的露出來的地方（沿 run 軸每 1/4 格一排，第 i 位是 3.75 + 7.5 i 度），單元測試只看這些點。',
           'rounds': [{'name': o.name, 'at': num(o.at), 'along': num(o.u), 'run': o.run, 'r': o.r, 't': [o.t0, o.t1], 'half': o.half, 'leg': o.leg or o.r, 'solid': o.solid, 'clip': [[num(n), round(float(c), 6)] for n, c in o.clip], 'seen': seen(o)} for o in ALL if isinstance(o, Round)],
           'mechs': mechs, 'falls': falls, 'falls_note': 'columns_mod 是 [x, z, 最低 y, 最高 y]，用落水方塊（water level=8）填。',
           'pools': pools, 'pools_note': '水只准在 cells_mod 這些格子（check_building.py 會查）。',
           'stand_ins': ['坑底的間歇泉：SR2 掉下去就重來，這裡給一條上來的路', '天花板按鈕：地面圓按鈕的模型倒過來放，還不會動', '史萊姆頭噴水台：中央放石史萊姆像', '長壁燈：膠囊壁燈', '藍色發光珊瑚球：珊瑚扇加隱形光源', '海草和珊瑚：現有的種類'],
           'not_built': ['按按鈕升起步道的程式（格子和零件列在 mechs 的 risen；和長路的石橋一起做）', '轉彎段的出水格柵 (-67.5, 67.7, 146.8)：牆是斜的，現有格柵只能正放', '東室北面牆上的大珊瑚', '圓柱外圍的綠布', '門 11 外面的下層隧道 C', '稜晶不穩定場']}
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(stones.texts(doc), f, ensure_ascii=False, indent=1)
        f.write('\n')


def build(root=''):
    random.seed(15)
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
    lab, count = ndimage.label(solid)
    most = np.bincount(lab.ravel())[1:].argmax() + 1
    for p in list(G):
        if lab[tuple(np.array(p) - LO)] != most:
            del G[p]
    recolour()
    sea()
    furnish()
    linings()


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
    walk = {} if RISEN or opt.get('walkway') == 'no' else walkway(opt.get('root', ''))
    write_mechs(opt.get('out', OUT)[:-4] + '_mechs.json', lo, size, walk)
    print('walkway:', len(walk), 'cells,', len(set(walk.values())), 'states')
    print(dict(log))
    print('origin', lo.tolist(), 'size', size.tolist(), len(G), 'blocks,', len(MECH), 'cells of mechanisms left out')


if __name__ == '__main__':
    main()


