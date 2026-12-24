"""The labyrinth's round door (SR2 labyDoorOrnate_bronze): a bronze tube through a wall two blocks thick, shut by a round stone leaf.

Step 0:
  what      the door that a round button opens, one shape for four places: the leaf sinks into the wall under it and stays there, one walks
            through the tube. Round the tube's front lies a ring of light with an eye on either side, in the leaf's middle a ball of the same light
  made of   cast bronze, worn light along its edges, a little verdigris; lilac grey stone, matt; the light: cream glass with lines in it
  like      a bank vault's round door; a brass porthole; a leaded lamp glass
  vanilla   copper_block / exposed_copper (the bronze's few warm steps), polished_andesite (soft stone), ochre_froglight (a light's flat tones)
  frames    play5 seg_008 0:28.0 the shut door by day, 0:28.1 - 0:29.4 the leaf sinks and the light turns from cream to pink; play4 seg_003 3:13
            open, from the front; the button room's picture 3 its back: stone, bronze, no light
  shape     SR2's own numbers, 1 unit = 10.42 px (70 % of 0.93: so the opening is 5 blocks and the whole frame 7.75, which goes between the
            button room's pillars, 8.2 apart, and the switch room's, 7.8): tube 39 - 46, light 46 - 57, outer bronze ring 57 - 62,
            leaf 45.5, ball's ring 18 - 25; the wall 32 thick, the rings 3 before it, the leaf's face 10 behind the tube's edge

All in px round the door's middle, front to +z, z = 0 in the middle of the wall.

Writes textures/block/labyrinth_round_door*.png (everything; the light, shut and open), models/block/labyrinth_round_door/ (shut_<part>,
open_<part>: the frame alone, empty), the block state (LabyrinthRoundDoorBlock), the item, and for the renderer that draws the leaf on its way
down models/part/labyrinth_round_door_leaf (bronze and stone) and _ball (what shines).

Usage: python -I docs/art_spec_v7/labyrinth/build_round_door.py [--check]
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sky_kit  # noqa: E402
from sky_kit import STEP, T16, T8, El, Thing, fine, flicker, hexes, num, rot, save  # noqa: E402

NAME = 'labyrinth_round_door'
YC = 8                                                         # the middle's height in the kit's px
TUBE, LIGHT, OUTER, END = 39, 46, 57, 62                       # where the tube, the light and the outer ring begin and end
WALL, LIP, RIM, GLOW = 16, 19, 19.7, 17.4                                 # half the wall, the fronts of the tube, the outer ring and the light
LEAF, BALL, HOOP = 45.5, 18, 25                                # the leaf's edge, the ball's, its ring's
HOOK = 32                                                      # the raised stone's edge round the upper half
LEAN = 0.2                                                     # degrees the straight sides of the rings on the wall lean: the game lights a side that lies
#                                                                exactly along the blocks, outside its own cell, like the next cell, here the dark inside of the wall

COPPER = sky_kit.COPPER
GREEN = hexes('#4c3f3b', '#5f5146', '#746552', '#887a62', '#9b8d70', '#ae9f81', '#c4b697', '#d9cdae', '#eae1c7')      # verdigris that lets the bronze show
TINGE = [tuple((a + b) / 2 for a, b in zip(u, v)) for u, v in zip(COPPER, GREEN)]
LILAC = hexes('#5a556d', '#6d6782', '#7f7994', '#8f89a3', '#9c95ae', '#aaa3bb', '#bbb2c8', '#cfc4d6', '#e4d8e2')
# the light, far from its lines to the lines themselves: shut, open
CREAM = hexes('#dcb48f', '#e4c29a', '#e9d0a4', '#f1e2b6', '#fff6d4')
PINK = hexes('#dd9f88', '#e5ae97', '#edbfa9', '#f6d6c3', '#fff0e4')
GEM = {'': hexes('#b9a795', '#d8cab4', '#efe6d2', '#fffaf0'), '_open': hexes('#c39a90', '#e3c0b4', '#f5ddd4', '#fff6f2')}

rad = math.radians


def bar(r0, r1, z0, z1, a, faces, mat, tag, wide=None, lean=0.0):
    """A box from r0 to r1 px from the middle, a degrees clockwise from the top. lean: turned that much further if it stands straight."""
    t, w = rad(a), 2 * r1 * T16 if wide is None else wide
    e = El((8 + (r0 + r1) / 2 * math.sin(t), YC + (r0 + r1) / 2 * math.cos(t), 8 + (z0 + z1) / 2), (w, r1 - r0, z1 - z0), rot(z=-a - lean * (a % 90 == 0)), mat, faces, tag=tag)
    e.true, e.a, e.rm = True, a, (r0 + r1) / 2
    return e


def ring(r0, r1, z0, z1, tag, faces, mat='copper', at=range(-7, 9), back=False, deeper=STEP, lean=0.0):
    """at: which of the sixteen sides. Every other one's front (back: its back) lies deeper, so that no two that overlap lie in one plane."""
    return [bar(r0, r1, z0 + deeper * (i % 2) * back, z1 - deeper * (i % 2) * (not back), 22.5 * i, faces, mat, tag, lean=lean) for i in at]


def slab(x0, x1, y0, y1, z0, z1, faces, mat, tag, turn=0.0, at=(0, 0)):
    """A box round at, turned by turn degrees counter-clockwise about it."""
    m = rot(z=turn)
    c = np.array([8 + at[0], YC + at[1], 8.0]) + m @ np.array([(x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2])
    e = El(c, (x1 - x0, y1 - y0, z1 - z0), m, mat, faces, tag=tag)
    e.true, e.a, e.rm = True, 0.0, 0.0
    return e


def turned(els):
    """The same things on the other side: half a turn about the upright line, with the same texels."""
    out = []
    for e in els:
        c = El((16 - e.c[0], e.c[1], 16 - e.c[2]), 2 * e.h, rot(y=180) @ e.m, e.mat, ' '.join(e.faces), e.trim, e.tag + '_b')
        c.true, c.a, c.rm, c.of = True, -e.a, e.rm, e
        out.append(c)
    return out


def eye(s):
    """The bronze eye that parts the light at s (1: the right side): a middle and two slanted sides, a slanted bar over and under it, a stone."""
    o, sg = [], 1 if s > 0 else -1
    o.append(slab(*sorted((sg * 44, sg * 58)), -5.5, 5.5, 15, 18.6, 'south', 'copper', 'eye'))
    for up in (1, -1):
        for lo, hi, z, tag in ((27, 34, 18.4 if up > 0 else 18.2, 'eye_side'), (39.5, 43.5, 18.0 + 0.2 * (up > 0), 'eye_bar')):
            t = -30 * up * sg                                  # outwards and to the middle; lo - hi: how far from the middle, across it
            u = sorted((sg * (31 if tag == 'eye_side' else 19), sg * (49 if tag == 'eye_side' else 41)))
            y = sorted((up * lo, up * hi))
            o.append(slab(*u, *y, 15, z, 'south up down', 'copper', tag, t))
    o.append(slab(*sorted((sg * 44, sg * 48.5)), -3.5, 3.5, 17, 21, 'south up down ' + ('west' if s > 0 else 'east'), 'crystal', 'gem'))
    o.append(slab(-2.5, 2.5, -2.5, 2.5, 17, 20.8, 'south up down east west', 'crystal', 'gem', 45, (sg * 48.5, 0)))
    return o


def frame():
    # RIM: the corners of the outer ring reach into the gold ring labyrinth_brass_ring_d9 that buildings lay round it, whose fronts lie at
    # 19, 20 and 21, so its own lie between them
    front = ring(TUBE, LIGHT, WALL, LIP, 'lip', 'south up down', lean=LEAN) + ring(OUTER, END, WALL, RIM, 'outer', 'south up down', lean=LEAN)
    plate = ring(LIGHT, OUTER, WALL - 2, GLOW, 'plate', 'south', 'stone')
    e = front + ring(TUBE, LIGHT, -WALL, WALL, 'tube', 'down', deeper=0) + ring(LIGHT, OUTER, WALL - 2, GLOW, 'light', 'south', 'glow')
    return e + eye(-1) + eye(1) + turned(front) + turned(plate)


def dome():
    """Eight sides that lean 30 degrees, ten px long, and a top."""
    o, r = [], BALL + 0.5
    m = rot(x=-30)                                             # it leans back towards its outer edge
    for i in range(8):
        a = 45 * i
        top = np.array([0.0, r, 8.4])                          # the side's outer edge
        c = top + m @ np.array([0.0, -5.0, -0.5])
        e = El(rot(z=-a) @ c + np.array([8, YC, 8]), (16, 10, 1), rot(z=-a) @ m, 'glow', 'south', trim=None, tag='ball')
        n, f = r - 10 * math.cos(rad(30)), 2 * T8
        e.trim, e.true, e.a, e.rm = (r * f + 0.9, n * f + 0.9), False, a, (r + n) / 2
        o.append(e)
    n = r - 10 * math.cos(rad(30))
    z, n = 8.4 + 10 * math.sin(rad(30)) - 0.1, n + 0.35        # a little lower and wider than the sides' ends: it goes through them, so no slit
    top = slab(-n, n, -n, n, z - 1, z, 'south', 'glow', 'ball')
    top.octagon = n
    return o + [top]


def leaf():
    up, low = range(-4, 5), (-5, 5)
    o = ring(HOOP, HOOK, 5.6, 8.6, 'high', 'south up', 'stone', up) + ring(HOOK, 40, 4, 7, 'flat', 'south', 'stone', up)
    o += ring(HOOP, 40, 5.6, 8.6, 'high', 'south east west', 'stone', low) + ring(HOOP, 40, 2, 5, 'deep', 'south', 'stone', (-7, -6, 6, 7, 8))
    o += ring(BALL, HOOP, 4, 12, 'hoop', 'south up down')
    o += [bar(23, 42, 4, 10.4, s * 126, 'south east west', 'copper', 'spoke', 6) for s in (-1, 1)]
    o += [slab(-11, 11, -27, -19, 4, 8.4, 'south east west', 'copper', 'shield'), slab(-8, 8, -8, 8, 4, 8.2, 'south down west', 'copper', 'shield', 45, (0, -26.4)),
          slab(-4, 4, -4, 4, 8, 13, 'south up down east west', 'copper', 'collar', 45, (0, -24.9)),
          slab(-3, 3, -24.6, -20.6, 11, 15, 'south up east west', 'crystal', 'gem'), slab(-2.1, 2.1, -2.1, 2.1, 11, 14.8, 'south up down east west', 'crystal', 'gem', 45, (0, -24.6))]
    o += dome()
    o += ring(20, 40, -7, -4, 'behind', 'north', 'stone', back=True)                 # far over the plates in its middle: no slit at an angle
    o += [slab(-24, 24, -24 * T8, 24 * T8, -6.6 + 0.2 * i, -4, 'north', 'stone', 'behind', 45 * i) for i in range(4)]
    # the rim's inside shows on the upper half as soon as the leaf has begun to sink
    return o + [bar(39.5, LEAF, -10 + STEP * (i % 2), 10 - STEP * (i % 2), 22.5 * i, 'south north up' + ' down' * (abs(i) < 6), 'copper', 'rim') for i in range(-7, 9)]


def drum():
    """The door's outside, from the front's outer ring to the back's: a wall hides it, but in the hand and put down without a wall one sees it."""
    return ring(END - 1, END, -WALL, WALL, 'drum', 'up', deeper=0, lean=LEAN)


FRAME = ('lip', 'outer', 'tube', 'drum', 'light', 'eye', 'eye_side', 'eye_bar', 'lip_b', 'outer_b', 'plate_b')
SHINES = ('glow', 'crystal')                                   # what lies in the light's own sheet

# ------------------------------------------------------------------------------------------------ the light's lines

RING = (((-32, 50), (-27.5, 43.5), (-25, 36)), ((-47, 13), (-51, 27), (-43, 41)), ((-1, 43), (9, 51.5), (28, 50.5)), ((17, 40), (24, 44.5), (36, 46)),
        ((25, 44.5), (27, 40), (30, 34)), ((36, 44), (43.5, 32), (41.5, 19)), ((42, 29), (50, 23), (57, 10)), ((-52, -25), (-37, -42.5), (-8, -60)),
        ((-32, -49), (-28, -42), (-24, -36)), ((37, -26), (41.5, -37), (35, -48)), ((1, -42), (8, -50), (5, -62)), ((57, -8), (48.5, -19), (47, -33)), ((14, -44), (24, -47), (31, -53)))
BALL_ = (((0.5, 19), (-2.5, 4), (1.5, -7)), ((1.5, -7), (4, -12), (9, -18)), ((-19, -1), (-13, 7.5), (-1.5, 6.5)), ((-9, 6.5), (-9, 13), (0, 14)), ((-18, 10), (-13, 12.5), (-8.5, 11)),
         ((15, 14), (3, 10), (5, 0)), ((5, 0), (7.5, -8), (19, -6.5)), ((19, 9), (9, 9), (11, -1)), ((11, -1), (13, -3.5), (19, -2)))


def away(x, y, strokes):
    """How far each place is from the nearest stroke: (start, a point it bends towards, end)."""
    t = np.linspace(0, 1, 90)[:, None]
    pts = []
    for a, b, c in strokes:
        a, b, c = (np.array(v, float) for v in (a, b, c))
        b = 2 * b - (a + c) / 2                                # so that the curve goes through it
        pts.append((1 - t) ** 2 * a + 2 * t * (1 - t) * b + t ** 2 * c)
    pts = np.concatenate(pts)
    d = np.full(x.shape, 99.0)
    for px, py in pts:
        d = np.minimum(d, np.hypot(x - px, y - py))
    return d


# ------------------------------------------------------------------------------------------------ paint

_holes = sky_kit.holes_of


def holes_of(e, pw, ph):
    n = getattr(e, 'octagon', None)
    if n is None:
        return _holes(e, pw, ph)
    j, i = np.mgrid[0:ph, 0:pw]
    return np.abs(i + 0.5 - pw / 2) + np.abs(j + 0.5 - ph / 2) > n * math.sqrt(2) + 0.6


sky_kit.holes_of = holes_of


class Door(Thing):
    state = ''

    def soft_(self, P, cell, share):
        q = [np.floor(P[..., i] / c) for i, c in enumerate((cell[0], cell[1], cell[0]))]
        v = (q[0].astype(np.int64) * 73856093) ^ (q[1].astype(np.int64) * 19349663) ^ (q[2].astype(np.int64) * 83492791) ^ (self.seed * 2654435761)
        r = ((v >> 5) & 0xFFFF) / 65535.0
        return np.where(r < share, 1.0, 0.0) - np.where(r > 1 - share, 1.0, 0.0)

    def paint(self):
        cv, P, N, m = self.cv, self.cv.pos, self.cv.nrm, self.cv.mask
        pad = self.els + [None]
        get = lambda f, none: np.array([none if e is None else f(e) for e in pad])[cv.owner]
        tags = np.array([e.tag for e in self.els] + [''], object)[cv.owner].astype(str)
        C, M = get(lambda e: e.c, np.zeros(3)), get(lambda e: e.m, np.eye(3))
        H, rm = get(lambda e: e.h, np.ones(3)), get(lambda e: e.rm, 0.0)
        L = np.einsum('...i,...ij->...j', P - C, M)            # from the element's middle, along its own axes
        front = np.abs(N[..., 2]) > 0.9
        x, y, z = P[..., 0] - 8, P[..., 1] - YC, P[..., 2] - 8
        out = L[..., 1] + rm                                   # how far out on a ring, along its bar
        cx, cy = C[..., 0] - 8, C[..., 1] - YC
        sky = np.round(1.2 * (cy * 0.85 - cx * 0.5) / (np.hypot(cx, cy) + 1e-6)) / 1.2      # the bar looks to the light, upper left, or away from it
        is_ = lambda *t: np.isin(tags, t)
        soft = lambda cell, share, k=0: self.soft_(P + 7.3 * k, cell, share)
        self.cut = np.zeros(m.shape, bool)
        for r in self.rects:
            h = sky_kit.holes_of(self.els[r.cube.idx], r.pw, r.ph)
            if h is not None:
                self.cut[r.py:r.py + r.ph, r.px:r.px + r.pw] = h

        def put(ramp, where, level):
            cv.paint_ramp(fine(ramp), m & where, 0, np.round(2 * np.broadcast_to(level, m.shape) + 1e-6).astype(int))

        a, b = P[..., 0] + 0.35 * P[..., 2], P[..., 1] + 0.2 * P[..., 2]
        v = np.sin(a * 0.19 + 1.1) + np.sin(b * 0.23 + 0.4) + np.sin((a + b) * 0.13 + 2.6) + np.sin((a - 1.3 * b) * 0.17 + 0.9) + 0.35 * soft((3, 2), 0.3)
        green, tinge = v > 1.95, v > 1.45                     # verdigris in slow patches with a paler edge

        def bronze(where, level):
            put(COPPER, where, level)
            put(TINGE, where & tinge, level)
            put(GREEN, where & green, level)

        ny = N[..., 1]
        grain = 0.5 * soft((5, 3), 0.15, 2)
        # the rings: a worn edge outside, a dark one inside
        w = is_('lip')
        bronze(w & front, 4.0 + 0.5 * sky + grain + np.select([out > LIGHT - 1, out > LIGHT - 2, out < TUBE + 1, out < TUBE + 2], [1.5, 0.5, 0.9, -1.0], 0))
        bronze(w & ~front, 3.1 + 1.3 * ny + 0.5 * grain + np.where(z > LIP - 1.1, 1.2, 0))
        w = is_('outer')
        bronze(w & front, 3.9 + 0.6 * sky + grain + np.select([out > END - 1, out < OUTER + 1, out < OUTER + 2], [1.6, -1.2, -0.3], 0))
        bronze(w & ~front, 3.1 + 1.2 * ny + 0.5 * grain + np.where(z > RIM - 1.1, 1.3, 0))
        w = is_('tube')
        bronze(w, 2.9 + 1.25 * ny + grain - np.select([np.abs(z) > WALL - 1, np.abs(np.abs(z) - 11.5) < 0.6], [1.1, 0.6], 0) + np.where(np.abs(z) > 12, 0.3, 0))
        w = is_('drum')
        bronze(w, 3.0 + grain - np.where(np.abs(z) > WALL - 1, 1.0, 0))
        # the eyes
        inner = np.where(cy > 0, -1, 1) * np.where(is_('eye_bar', 'eye_side'), L[..., 1] * np.sign(M[..., 1, 1]), 0)       # towards the door's middle line
        w = is_('eye')
        bronze(w, 3.8 + grain)
        w = is_('eye_side')
        bronze(w & front, 3.8 + grain + np.where(inner < -2.5, 1.5, 0) - np.where((inner >= -2.5) & (inner < -1.5), 0.5, 0))
        bronze(w & ~front, 2.6 + 1.2 * ny)
        w = is_('eye_bar')
        bronze(w & front, 3.7 + 0.5 * grain + np.where(L[..., 1] * np.sign(M[..., 1, 1]) > 1, 1.2, np.where(L[..., 1] * np.sign(M[..., 1, 1]) < -1, -0.8, 0)))
        bronze(w & ~front, 2.4 + 1.2 * ny)
        # the leaf's stone
        s = 4.1 + 0.5 * soft((6, 3), 0.18) + 0.25 * sky
        end = np.sign(cx) * L[..., 0]                          # along a bar, towards the lower end on both sides
        w = is_('high')
        long_ = H[..., 1] > 5                                  # the two sides under the raised edge's hooks
        put(LILAC, w & front, s + 0.35 + np.select([~long_ & (out > HOOK - 1), long_ & (end < -H[..., 0] + 1) & (out > HOOK - 1), out < HOOP + 1.6], [2.3, 2.3, -1.5], 0))
        put(LILAC, w & ~front, 4.7 + 1.3 * ny + np.where(z > 7.6, 0.8, 0))
        put(LILAC, is_('flat'), s - 0.2 - np.select([out < HOOK + 1, out > TUBE - 1.5], [1.2, 0.9], 0))
        put(LILAC, is_('deep'), s - 1.0 - np.select([out > TUBE - 1.5, out < HOOP + 2], [0.8, 0.8], 0))
        put(LILAC, is_('behind'), 3.9 + 0.5 * soft((7, 3), 0.1) + np.where((np.abs(np.hypot(x, y) - 34) < 0.6), -0.9, 0) - np.where(np.hypot(x, y) > TUBE - 1.2, 1.0, 0))
        put(LILAC, is_('plate'), 4.0 + 0.5 * soft((6, 3), 0.1) - np.select([out < LIGHT + 1, out > OUTER - 1], [1.3, 1.1], 0))
        # its bronze
        w = is_('hoop')
        bronze(w & front, 3.9 + 0.6 * sky + 0.7 * grain + np.select([out > HOOP - 1, out > HOOP - 2, out < BALL + 1, out < BALL + 2], [1.5, 0.6, -1.2, 0.5], 0))
        bronze(w & ~front, 2.9 + 1.3 * ny + np.where(z > 10.9, 1.1, 0))
        w = is_('spoke', 'shield')
        d = np.where(is_('spoke'), np.abs(L[..., 0]) > 2, False)
        bronze(w & front, 3.6 + 0.6 * grain + np.where(d, np.where(L[..., 0] * np.sign(cx) < 0, 1.3, -0.9), 0) - np.where(is_('shield') & (np.hypot(x, y) < HOOP + 1.2), 1.2, 0)
               + np.where(is_('shield') & (np.abs(M[..., 0, 1]) > 0.1) & (np.abs(x) - y - 26.4 > 9.9) & (y < -26.4), 1.2, 0))
        bronze(w & ~front, 2.6 + 1.2 * ny)
        w = is_('collar')
        bronze(w & front, 3.9 + np.where(np.maximum(np.abs(L[..., 0]), np.abs(L[..., 1])) > 3, 1.1, -0.6))
        bronze(w & ~front, 2.8 + 1.2 * ny)
        w = is_('rim')
        bronze(w & front, 3.9 + 0.6 * sky + 0.7 * grain + np.select([out > LEAF - 1.1, out < 40.7], [1.4, -1.0], 0))
        bronze(w & ~front, 3.0 + 1.3 * ny + 0.7 * grain + np.where(np.abs(z) > 9, 1.0, 0) - np.where(np.abs(z) < 1, 0.8, 0))
        # the light
        for tag, strokes in (('light', RING), ('ball', BALL_)):
            w = is_(tag)
            if not w.any():
                continue
            d = np.full(m.shape, 99.0)
            d[w] = away(x[w], y[w], strokes)
            k = 0.85 if tag == 'ball' else 1.0
            lv = np.select([d < 0.72 * k, d < 1.55 * k, d < 3.4 * k], [4.0, 2.7, 1.8], 1.0) + np.where(d > 3.4, 0.5 * soft((6, 4), 0.2), 0)
            if tag == 'light':
                lv = lv - np.where((out < LIGHT + 0.9) | (out > OUTER - 0.9), 0.5, 0) * (d > 0.72)
            else:
                lv = lv - np.where(np.hypot(x, y) > BALL - 1.6, 0.8, 0) * (d > 0.72) + np.where(np.hypot(x + 5, y - 6) < 8, 0.4, 0) * (d > 1.6)
            put(PINK if self.state else CREAM, w, lv)
        w = is_('gem')
        put(GEM[self.state], w & front, 2.2 + 0.4 * np.sign(L[..., 1] + 0.01) * (np.abs(M[..., 0, 1]) > 0.1) + np.where(y - cy > 0, 0.4, -0.3))
        put(GEM[self.state], w & ~front, 1.2 + 0.8 * ny)
        cv.share_horizontal(0.45, 0.05, self.seed, m & ~is_('light', 'ball', 'gem'))


# ------------------------------------------------------------------------------------------------ put together

CELLS = [(x, y, z) for z in (0, -1) for y in range(2, -3, -1) for x in range(-2, 3)]                # front layer first; z = 0: the wall's front block


def make():
    els = frame() + leaf() + drum()
    want = {id(e): list(e.faces) for e in els}
    seen = {}
    for state, pick in (('shut', lambda t: t != 'rim'), ('open', lambda t: t in FRAME or t == 'gem_f'), ('leaf', lambda t: t not in FRAME)):
        for e in els:
            e.faces = list(want[id(e)])
        mine = [e for e in els if pick(e.tag if e.tag != 'gem' or abs(e.c[0] - 8) < 40 else 'gem_f')]
        for e in sky_kit.drop_unseen(mine):
            seen[state, id(e)] = list(e.faces)
    for e in els:                                              # what shows in one of the three
        e.faces = [f for f in want[id(e)] if any(f in seen.get((s, id(e)), ()) for s in ('shut', 'open', 'leaf'))]
        e.keep = True
    for e in els:                                              # a lender needs its borrower's faces
        if getattr(e, 'of', None) is not None:
            e.of.faces += [f for f in e.faces if f not in e.of.faces]
    own = [e for e in els if getattr(e, 'of', None) is None]
    plates = {id(e.of): e.of for e in els if e.tag == 'plate_b'}                                    # the back's stone has no front of its own
    own += list(plates.values())
    # sheets: everything, and the light by itself, shut and open
    uv, sheets = {}, {}
    for name, part, state in ((NAME, [e for e in own if e.mat not in SHINES], ''), (NAME + '_light', [e for e in own if e.mat in SHINES], ''),
                              (NAME + '_light_open', [e for e in own if e.mat in SHINES], '_open')):
        t = Door(name, part, seed=5)
        t.state, all_ = state, {id(e): list(e.faces) for e in part}
        t.els = part
        lent = share(part)
        for e in part:
            e.faces = [f for f in all_[id(e)] if (id(e), f) not in lent]
        t.els = [e for e in part if e.faces]
        keep, sky_kit.drop_unseen = sky_kit.drop_unseen, lambda q: q
        t.bake()
        sky_kit.drop_unseen = keep
        index = {id(e): n for n, e in enumerate(t.els)}
        for e in part:
            e.faces = all_[id(e)]
            for f in e.faces:
                if (id(e), f) not in lent:
                    uv[id(e), f] = t.uv[index[id(e)], f]
        for (k, f), (o, g, flip) in lent.items():
            a, b, c, d = uv[id(o), g]
            uv[k, f] = [c, b, a, d] if flip else [a, b, c, d]
        sheets[name] = t
    for e in els:
        if getattr(e, 'of', None) is not None:
            for f in e.faces:
                uv[id(e), f] = uv[id(e.of), f]
    return els, seen, uv, sheets


def share(part):
    """{(element, face): (whose texels it shows, which face of it, mirrored?)}: what is hardly seen or alike on the left and the right."""
    out = {}
    by = {}
    for e in part:
        by.setdefault(e.tag, []).append(e)
    for tag in ('tube',):                                      # the left half shows the right half's, mirrored
        for e in by.get(tag, ()):
            if -180 < e.a < 0:
                out[id(e), 'down'] = next(o for o in by[tag] if o.a == -e.a), 'down', True
    for tag, faces in (('lip', 'up down'), ('outer', 'up down'), ('hoop', 'up down'), ('rim', 'up north')):
        for e in by.get(tag, ()):
            if -180 < e.a < 0:
                for f in faces.split():
                    o = next(o for o in by[tag] if o.a == -e.a)
                    if f in e.faces and f in o.faces:
                        out[id(e), f] = o, f, True
    for tag, every, f in (('plate', 5, 'south'), ('behind', 5, 'north'), ('drum', 3, 'up')):         # without light and shade of its own: a few of the sixteen
        ring_ = [e for e in by.get(tag, ()) if e.rm]
        for n, e in enumerate(ring_):
            if n >= every:
                out[id(e), f] = ring_[n % every], f, False
        mids = [e for e in by.get(tag, ()) if not e.rm]
        for e in mids[1:]:
            out[id(e), 'north'] = mids[0], 'north', False
    return out


OTHER = {'up': 'down', 'down': 'up', 'east': 'west', 'west': 'east', 'north': 'north', 'south': 'south'}


def model(els, uv, faces, light, cells=None, yaw=0.0):
    """{cell: model json}, each element in the nearest cell that can hold it."""
    out = {c: [] for c in CELLS}
    for e in els:
        fs = faces(e)
        if not fs:
            continue
        tex = '#light' if e.mat in SHINES else '#0'
        for c in sorted(CELLS, key=lambda c: (np.abs(e.c - (8, YC, 8) - 16 * np.array(c) - (0, 0, 8)).max().round(3), c)):
            j, k = e.json(c, shift=-8), {f: uv[id(e), f] for f in fs}
            if all(-16 <= v <= 32 for v in j['from'] + j['to']):
                break
            j = sky_kit.within(j)
            if j:
                break
            h = El(e.c, 2 * e.h, e.m @ rot(z=180), e.mat, tag=e.tag)      # the same box, half a turn about its own depth: one that is
            h.true, k = True, {OTHER[f]: [q[2], q[3], q[0], q[1]] for f, q in k.items()}       # not turned in the door's plane can now turn round another point
            j = sky_kit.within(h.json(c, shift=-8))
            if j:
                break
        else:
            raise SystemExit(f'no cell holds {e.tag} {e.c} {e.h}')
        j['faces'] = {f: {'uv': [num(v, 4) for v in q], 'texture': tex} for f, q in k.items()}
        out[c].append(j)
    maps = {'0': f'mcslime:block/{NAME}', 'light': f'mcslime:block/{light}', 'particle': f'mcslime:block/{NAME}'}
    return {c: {'ambientocclusion': False, 'render_type': 'minecraft:cutout', 'textures': {k: v for k, v in maps.items() if k == 'particle' or any(f['texture'] == '#' + k for e in v_ for f in e['faces'].values())}, 'elements': v_}
            for c, v_ in out.items()}


def small(els, uv, faces, k, light, whole=False):
    """In one piece, k times its size, the door's middle at 8 8 8: a model may not reach past -16..32 px."""
    o = []
    for e in els:
        fs = faces(e)
        if fs:
            c, h = 8 + k * (e.c - np.array([8, YC, 8])), k * e.h
            j = {'from': [num(v, 5) for v in c - h], 'to': [num(v, 5) for v in c + h]}
            t = [num(v) for v in sky_kit.euler(e.m)]
            if any(t):
                j['rotation'] = {'origin': [num(v, 5) for v in c], 'x': t[0], 'y': t[1], 'z': t[2]}
            if whole:
                j |= {'shade_direction_override': 'up'} | ({'light_emission': 15} if e.mat in SHINES else {})
            j['faces'] = {f: {'uv': [num(v, 4) for v in uv[id(e), f]], 'texture': '#light' if e.mat in SHINES else '#0'} for f in fs}
            o.append(j)
    maps = {'0': f'mcslime:block/{NAME}', 'light': f'mcslime:block/{light}', 'particle': f'mcslime:block/{NAME}'}
    return {'textures': {k: v for k, v in maps.items() if k == 'particle' or any(f['texture'] == '#' + k for e in o for f in e['faces'].values())}, 'elements': o}


def state(there):
    """Which model each cell shows. On its way down and down it is the frame alone; there: the models that hold something."""
    out = {}
    for y, facing in enumerate(('south', 'west', 'north', 'east')):
        for gate, kind in (('shut', 'shut'), ('sinking', 'open'), ('open', 'open')):
            for n in range(len(CELLS)):
                name = f'{kind}_{n}' if f'{kind}_{n}' in there else 'empty'
                out[f'facing={facing},gate={gate},part={n}'] = {'model': f'mcslime:block/{NAME}/{name}'} | ({'y': 90 * y} if y and name != 'empty' else {})
    return {'variants': out}


def item(m):
    show = lambda turn, up, size: {'rotation': turn, 'translation': [0, up, 0], 'scale': [size] * 3}
    return {'gui_light': 'front', 'display': {'gui': show([12, 25, 0], 0, 0.9), 'ground': show([0, 0, 0], 3, 0.6), 'fixed': show([0, 180, 0], 0, 1.0),
                        'thirdperson_righthand': show([75, 45, 0], 2.5, 0.6), 'firstperson_righthand': show([0, 45, 0], 0, 0.6)}, **m}


def files(made):
    els, seen, uv, sheets = made
    out = {f'textures/block/{n}.png': t.rgba for n, t in sheets.items()}
    is_frame = lambda e: e.tag in FRAME or e.tag == 'gem' and abs(e.c[0] - 8) > 40
    both = lambda e: [f for f in e.faces if f in seen.get(('shut', id(e)), []) + seen.get(('open', id(e)), [])] if is_frame(e) else []
    shut = lambda e: both(e) or seen.get(('shut', id(e)), [])
    there = set()
    for kind, faces, light in (('shut', shut, NAME + '_light'), ('open', both, NAME + '_light_open')):
        for n, m in enumerate(model(els, uv, faces, light).values()):
            if m['elements']:
                there.add(f'{kind}_{n}')
                out[f'models/block/{NAME}/{kind}_{n}.json'] = m
    out[f'models/block/{NAME}/empty.json'] = {'textures': {'particle': f'mcslime:block/{NAME}'}}
    for part, shines in (('leaf', False), ('ball', True)):     # the renderer draws a part with one texture
        out[f'models/part/{NAME}_{part}.json'] = small([e for e in els if (e.mat in SHINES) == shines], uv, lambda e: [] if is_frame(e) else seen.get(('leaf', id(e)), []), 0.25, NAME + '_light_open')
    out[f'blockstates/{NAME}.json'] = state(there)
    out[f'models/item/{NAME}.json'] = item(small(els, uv, shut, 0.125, NAME + '_light', whole=True))
    out[f'items/{NAME}.json'] = {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{NAME}'}}
    return out


if __name__ == '__main__':
    made = make()
    fs = files(made)
    for n, t in made[3].items():
        print(f'{n}: {t.tw}x{t.th} ({t.area():.0%} full)')
    for k in ('block/' + NAME + '/shut_', 'block/' + NAME + '/open_', 'part/', 'item/'):
        ms = [m for n, m in fs.items() if n.startswith('models/' + k)]
        print(f'  {k:32} {sum(len(m["elements"]) for m in ms)} elements, {sum(len(e["faces"]) for m in ms for e in m["elements"])} faces, {sum(1 for m in ms if m["elements"])} models with something in them')
    els, seen = made[0], made[1]
    for s in ('shut', 'open', 'leaf'):
        keep = [(e, e.faces) for e in els]
        for e in els:
            e.faces = seen.get((s, id(e)), [])
        es = [e for e in els if e.faces]
        bad = flicker(es)
        print(f'  {s}: {len(bad)} pairs of faces that would flicker', [(es[i].tag, f, es[j].tag, g, d, q) for i, f, j, g, d, q in bad[:12]])
        for e, f in keep:
            e.faces = f
    if save(fs, sys.argv[sys.argv.index('--to') + 1] if '--to' in sys.argv else None) and '--check' in sys.argv:
        raise SystemExit(1)
