"""SR2's round gem doors (objLabyrinthPlortDoor_door_mesh, 4.81 m wide): a thick round stone in a round hole through the wall.
plort_door_5, plort_door_3: every plort door, 5 x 5 blocks at SR2's size and 3 x 3, as parts for PlortDoorRenderer, which draws the front half twice
and gives the frame the rock's colour. labyrinth_tower_gem_door: Tower D's own (objLabyrinthPlortDoor02Small in cellHub_Tower_D) at 70 %, two blocks
deep, with the three gems over it that tell which statues have been fed; what follows was written for it.
build_gem_doors.py [--to <assets folder>] [--only <part of a path>]

Step 0:
  what      the way into the switch room: a stone as big as a mill's, with a cut gem in its middle. When the third statue is fed it turns a quarter
            round to the right and sinks into the floor; the hole stays, with the groove the stone stood in. Over it three glass balls in bronze
            mounts, one for each statue: Twin, Sloomber, Shadow; dull glass until their statue is fed
  made of   the door: lilac grey stone, matt, chipped at its edge; the hole's edge: the wall's own pale stone; the gem: a cut stone that shows
            another colour on every side; the mounts: the pale bronze of the frames round the doors (build_sky_bronze.py), a ring and two round ears cast
            in one piece, so without a joint; the balls: glass, lit from inside
  like      a rolling tomb stone; a watermelon tourmaline cut as a pyramid; a ship's brass porthole with a lamp behind it
  vanilla   polished_andesite (soft stone), amethyst_block (the facets' values), copper_block (the metal's few warm steps), sea_lantern (glass)
  frames    the user's play5 at this door (the shut door near by; the three gems, Twin and Sloomber lit); play4 seg_009 1:35 - 1:38 the same kind
            of door opening at the Hunter statue: a quarter turn to the right, then down; video RPOdy1XP2WI 10:11:53 - 10:11:56 this very door
            sinking, all three gems lit; the open hole from the front
  shape     SR2's mesh at 70 %, px: stone 37.5 from its middle to its edge, 10 thick, its front 3 behind the wall's; the hole 37.5, the groove 40;
            grooves in the stone 2 wide, 13 and 5 left of the middle, bending left round a point 26.5 left of and 10 over it, 13.5 and 21.5
            away; gem 25 from tip to tip, sunk 3 at its edge, its point 1 before the stone; its mount 36; balls 15. Their mounts
            (labyrinthAccentWindow01_gold): 27.3 wide, 36.9 from ear to ear, one flat front with a bevel round it all, 1.15 across and 2.3 deep

All in px: x 8 is the door's middle, y 0 the floor, z 16 the wall's front (0 - 16: the wall's front block, -16 - 0 the one behind it).
"""
import copy
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path('docs/art_spec_v7/labyrinth').resolve()))
import sky_kit  # noqa: E402
from build_sky_bronze import ORDER  # noqa: E402
from materials import ramp  # noqa: E402
from sky_kit import STEP, T16, T8, El, Thing, fine, flicker, hexes, num, rot, save  # noqa: E402

DOOR, GEMS, PLORT = 'labyrinth_tower_gem_door', 'labyrinth_tower_gem', 'plort_door'
# YC: the stone's middle over the floor; R: its edge; FRONT, BACK: its two faces; EDGE, SLOT: how far out the hole's edge goes, and its groove;
# HALF, WIDE, SUNK: half the gem's side, its mount's width, how deep it lies; WALLS: half the opening; WHOLE: both sides, else the front half, which
# PlortDoorRenderer draws twice; PLATE: with the wall round the hole. The big plort door needs none, the small one only in the hand: in the world the
# wall beside them goes on there (GemDoorWallModel)
TOWER = dict(YC=32, R=37.5, FRONT=13, BACK=3, EDGE=42, SLOT=39.6, HALF=9, WIDE=4, SUNK=3, WALLS=40, K=1.0, WHOLE=True, PLATE=True, LIP=17)
# LIP: how far the hole's edge comes out. Ivy hangs in the plane 17 on the walls round plort doors, vines in 16.8: it has to lie well behind both
BIG = TOWER | dict(BACK=8, WHOLE=False, PLATE=False, LIP=16.6)
SMALL = dict(YC=19, R=22.5, FRONT=12, BACK=8, EDGE=25.5, SLOT=24, HALF=4.5, WIDE=3, SUNK=1.6, WALLS=24, K=.6, WHOLE=False, PLATE=True, LIP=16.6)


def use(door):
    globals().update(door)


use(TOWER)
rad = math.radians
dim = lambda f, ramp: [tuple(f * v for v in c) for c in ramp]

WALL = hexes('#8f8d96', '#a19fa8', '#b3b1b9', '#c0bdc4', '#c8c6cd', '#d1ced5', '#dad7dd', '#e4e1e6')                      # labyrinth_sky_smooth's own
PALE = dim(0.84, WALL)                                         # as bright as the game shows that block's front
LILAC = hexes('#4d4860', '#5d5871', '#6d6881', '#7b758e', '#88829a', '#958fa6', '#a59eb4', '#bab2c5', '#d3c9d8')          # a step darker than the wall, as in all three recordings
BRONZE = ramp('bronze')                       # the frames' own, and what has tarnished in their grooves
OLIVE = ramp('bronze_olive')
# the cut gem: every side its own colour (the user's play5 at this door), dark, itself, light
SIDES = {(-1, 1): hexes('#a08fd6', '#c6b4ee', '#e4dafb'), (1, 1): hexes('#d8a07c', '#f0cba4', '#fcebd0'),
         (-1, -1): hexes('#c8436e', '#ee6d8f', '#ffa9ba'), (1, -1): hexes('#7d49bd', '#a96fdc', '#d3a8f4')}


def bar(r0, r1, z0, z1, a, faces, mat, tag, wide=None, at=None):
    """A box from r0 to r1 px from a middle, a degrees clockwise from the top."""
    t, w, at = rad(a), 2 * r1 * T16 if wide is None else wide, at or (8, YC)
    e = El((at[0] + (r0 + r1) / 2 * math.sin(t), at[1] + (r0 + r1) / 2 * math.cos(t), (z0 + z1) / 2), (w, r1 - r0, z1 - z0), rot(z=-a), mat, faces, tag=tag)
    e.true, e.a, e.rm, e.at = True, a, (r0 + r1) / 2, at
    return e


def ring(r0, r1, z0, z1, tag, faces, mat, sides=range(-7, 9), back=False, at=None, front=True):
    """Every other one's front (back: its back too) lies STEP deeper, so that no two that overlap lie in one plane."""
    return [bar(r0, r1, z0 + STEP * (i % 2) * back, z1 - STEP * (i % 2) * front, 22.5 * i, faces, mat, tag, at=at) for i in sides]


def slab(x0, x1, y0, y1, z0, z1, faces, mat, tag, turn=0.0, at=None):
    """A box round a middle, turned by turn degrees counter-clockwise about it."""
    m, at = rot(z=turn), at or (8, YC)
    e = El(np.array([at[0], at[1], 0.0]) + m @ np.array([(x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2]), (x1 - x0, y1 - y0, z1 - z0), m, mat, faces, tag=tag)
    e.true, e.a, e.rm, e.at = True, 0.0, 0.0, at
    return e


# ------------------------------------------------------------------------------------------------ the hole

def hole():
    """What stays when the stone has gone: the wall's front and back round the hole, its edge, the way through and the groove in it."""
    low = range(-6, 7)                                         # the three lowest sides lie under the floor
    o = ring(R, EDGE, FRONT + .3, LIP, 'lip', 'south up down north', 'stone', low, back=True)
    o += ring(SLOT, EDGE, BACK - .3 * WHOLE, FRONT + .3, 'slot', 'down', 'stone', low, front=False)
    if WHOLE:
        o += ring(R, EDGE, -16, BACK - .3, 'bore', 'down south north', 'stone', low, back=True)
    w = WALLS
    for s in (-1, 1) if PLATE else ():
        for y0, y1 in ((-YC, 0), (0, 16), (16, 2 * w - YC)):       # none higher than 32 px: sky_kit would cut it and forget the hole
            for z0, z1, f in ((15, 16, 'south'), (-15.6, -14.6, 'north'))[:1 + WHOLE]:
                e = slab(*sorted((0, w * s)), y0, y1, z0, z1, f, 'wall' if WHOLE else 'stone', 'plate' + ('_b' if f == 'north' else ''))
                j, i = np.mgrid[0:int(y1 - y0), 0:w] + 0.5
                x = (i if s > 0 else i - w) if f == 'south' else (w - i if s > 0 else -i)
                e.hole = np.hypot(x, y1 - j) < (R + EDGE) / 2
                o.append(e)
    return o


# ------------------------------------------------------------------------------------------------ the stone

def cut_stone(size, table, z0, tilt=25):
    """A square stone, size px a side, on a corner: a setting 1 px wide round four sides tilted by tilt degrees that rise to a tiny table."""
    t, k = rad(tilt), math.sqrt(2) / math.cos(rad(tilt))
    foot = z0 + 0.2
    top = foot + (size / 2 - 1) * math.tan(t)
    far, near = math.floor(size / 2 * k - 1), math.floor(table / 2 * k)
    assert far >= (size / 2 - 1) * k and near >= 1, (far, near)
    n, out = far, []
    for sx, sy in ((-1, 1), (1, 1), (1, -1), (-1, -1)):
        v = np.array([sx, sy, 0]) / math.sqrt(2)
        a = np.cross((0, 0, 1), v)
        K = np.array([[0, -a[2], a[1]], [a[2], 0, -a[0]], [-a[1], a[0], 0]])
        m = np.eye(3) + math.sin(t) * K + (1 - math.cos(t)) * K @ K
        e = El(np.array([8, YC, top]) + m @ np.array([sx * n / 2, sy * n / 2, -0.5]), (n, n, 1), m, 'crystal', 'south', tag='gem')
        i, j = np.meshgrid(np.arange(n) + 0.5, np.arange(n) + 0.5)
        e.ox, e.oy = i if sx > 0 else n - i, n - j if sy > 0 else j
        e.far = e.ox + e.oy
        e.hole = (e.far > far + 0.1) | (e.far < near - 0.1)
        e.way = (sx, sy)
        out.append(e)
    high = foot + (size / 2 - 1 - (near - 1) / k) * math.tan(t) + 0.1
    out.append(El((8, YC, high - 0.5), (table, table, 1), rot(z=45), 'crystal', 'south east west up down', tag='gem_table'))
    for i in range(4):
        m = rot(z=45 + 90 * i)
        out.append(El(np.array([8, YC, z0]) + m @ np.array([-0.5, size / 2 - 0.5, 0]), (size - 1, 1, 2), m, 'crystal', 'south up down west', tag='gem_edge'))
    return out


def stone():
    m = 24 if K == 1 else 14                                   # half the square in its middle, whose rim the ring covers
    o = ring(m - .5, R, BACK, FRONT + .2, 'face', 'south up' + ' north' * WHOLE, 'stone', back=WHOLE)
    for y0 in (0, -m):
        mid = slab(-m, m, y0, y0 + m, FRONT - 1, FRONT - .2, 'south', 'stone', 'mid')
        j, i = np.mgrid[0:m, 0:2 * m] + 0.5
        mid.hole = np.abs(i - m) + np.abs(y0 + m - j) < (HALF + WIDE / 2) * math.sqrt(2)     # the gem lies deeper; the mount hides the steps
        o.append(mid)
        if WHOLE:
            o.append(slab(-m, m, y0, y0 + m, BACK + .4, BACK + 1.4, 'north', 'stone', 'behind'))
    # the grooves: from under the mount or the floor's side up and to the left. k: how much longer than the others the last piece is, to end at the edge
    left, high, grooves = (26.5, 10, ((13.5, ((-34.8, -4), (4, 10)), 2.2), (21.5, ((-36.8, -11),), -4.6))) if K == 1 else \
        (15.9, 6, ((8, ((-20.6, -1.5), (1.5, 6)), 1.2), (13, ((-22.1, -6.5),), -2.8)))
    z, c = FRONT + .4, (8 - left, YC + high)
    for r, straight, k in grooves:
        x = r - left
        o += [slab(x - 1, x + 1, y0, y1, z - .3, z, 'south', 'stone', 'groove') for y0, y1 in straight]
        for n, t in enumerate((11.25, 33.75, 56.25, 78.75)):
            b = bar(r - 1, r + 1, z - .3, z + STEP * (1 - n % 2), 90 - t, 'south', 'stone', 'groove', at=c)
            if n == 3:                                         # the last one ends at the stone's edge
                w = 2 * b.h[0] + k
                b.c = b.c + b.m @ np.array([-k / 2, 0, 0])
                b.h[0] = w / 2
            o.append(b)
    for i in range(4):                                         # the mount: each bar runs from a corner to the next bar
        ln = 2 * HALF + WIDE
        o.append(slab(-HALF - WIDE, -HALF - WIDE + ln, HALF, HALF + WIDE, FRONT - SUNK - .4, FRONT + .8 + .6 * K, 'south up down west', 'stone', 'mount', 45 + 90 * i))
    return o + cut_stone(2 * HALF, 2, FRONT - SUNK)


# ------------------------------------------------------------------------------------------------ the three gems

PLACES = {'twin': ((-38, 80), 27, (-45, 135)), 'sloomber': ((8, 104), 35, (0, 180)), 'shadow': ((54, 80), 27, (45, -135))}      # middle, front, ears
LEAN = 25.0                                                    # how far the glass's sides lean back, degrees
BALL, TOP = 1.5 / T16, 1.5 / T8                                # sixteen sides 3 px wide meet corner to corner 7.54 px from the middle, eight 3.62 px from it
HAIR = .02


def ball(at, z):
    """The glass (its sides once had their corners cut out in whole px: in the game those were saw teeth). It stands on the ring, a hair over the
    hole's edge, and has as many sides as the ring. Every other one lies STEP deeper and runs on under its neighbours, and wherever one stands over
    the next its flank is drawn: there is no gap to look through from any side. On top eight flat pieces and a square. z: the ring's front."""
    o, m, long, foot = [], rot(x=-LEAN), (BALL - TOP) / math.cos(rad(LEAN)), z + .05 + STEP
    for i in range(16):
        turn = rot(z=-22.5 * i)
        mid = np.array([0.0, BALL, foot - STEP * (i % 2)]) + m @ np.array([0.0, -long / 2, -0.5])
        e = El(turn @ mid + np.array([*at, 0]), (3 + HAIR, long, 1), turn @ m, 'crystal', 'south up' if i % 2 else 'south up east west', tag='ball')
        e.true, e.a, e.at = True, 22.5 * i, at
        o.append(e)
    top = foot + (BALL - TOP) * math.tan(rad(LEAN))
    for i in range(8):
        # the upper ones are thin: their flanks lie in the planes of the sides' flanks, and must not reach down to them
        o.append(bar(TOP - 2, TOP + HAIR, top - .8 * (i % 2), top + STEP * (1 - i % 2), 45 * i, 'south up' if i % 2 else 'south up east west', 'crystal', 'ball', wide=3 + HAIR, at=at))
    return o + [slab(-2.5, 2.5, -2.5, 2.5, top - .6, top + 2 * STEP, 'south east west up down', 'crystal', 'ball', at=at)]


# the mounts: OUT, EAR: from the ring's middle to its sides, from an ear's to its; FAR: how far out the ears' middles lie; BEVEL: across, deep; IN: under the ball
OUT, EAR, FAR, BEVEL, IN = 13.65, 4.6, 13.6, (1.15, 2.3), 6.5
RISE = .02                                                     # what neighbours' fronts lie apart; more shows as a dark line from low down
WAYS = (-75, -45, -15, 15, 45, 75)                             # an ear's sides: half a post with twelve


def cast(c, a, r, half, z, tag, low, deep, more=(0, 0)):
    """One side of a post round c that stands on the wall: the side itself, r px from the middle, its bevel, and deep px of the front, low px behind z.
    a: degrees clockwise from the top; half: to where it meets its neighbours, so many degrees to either side; more: px that it runs on there."""
    across, down = BEVEL
    m, lean, long = rot(z=-a), math.degrees(math.atan2(down, across)), math.hypot(across, down)

    def el(edge, out, high, size, thick, turn, face, name):
        """edge: how far out it is widest, where it has to reach its neighbours; out, high: the middle of the face that shows."""
        l, r_ = (edge * math.tan(rad(half)) + HAIR + v for v in more)
        w = turn @ np.array([0, -thick / 2, 0] if face == 'up' else [0, 0, -thick / 2])
        e = El(np.array([*c, high]) + m @ np.array([(r_ - l) / 2, out, 0]) + w, (l + r_, thick, size) if face == 'up' else (l + r_, size, thick), turn, 'copper', face, tag=name)
        e.true, e.a = True, a
        return e

    return [el(r, r, (16 + z - down) / 2, z - down - 16, .5, m, 'up', tag), el(r, r - across / 2, z - down / 2, long + HAIR, .5, m @ rot(x=-lean), 'south', tag + '_bevel'),
            el(r - across, r - across - deep / 2, z - low, deep, .5, m, 'south', tag + '_front')]


def mount(kind, rise=RISE):
    """The ring's sixteen sides are cut where they meet; the lower fronts reach in under the higher ones. The ears' fronts lie a hair under the ring's."""
    at, z, ears = PLACES[kind]
    o = [e for i in range(-7, 9) for e in cast(at, 22.5 * i, OUT, 11.25, z, 'ring', rise * (i % 2), OUT - BEVEL[0] - IN)]
    for a in ears:
        c = (at[0] + FAR * math.sin(rad(a)), at[1] + FAR * math.cos(rad(a)))
        for k, way in enumerate(WAYS):                         # the outer two run on into the ring
            o += cast(c, a + way, EAR, 15, z, 'ear', rise * (1.75 + .75 * (k % 2)), 1.8, (3 * (way == -75), 3 * (way == 75)))
        o.append(slab(-2, 2, -2.5, 2, z - .5, z - 3.25 * rise, 'south', 'copper', 'ear_middle', -a, c))
    for e in o:
        e.at, e.ears, e.face = at, ears, z
    return o + ball(at, z)


# ------------------------------------------------------------------------------------------------ paint

_holes = sky_kit.holes_of


def holes_of(e, pw, ph):
    if getattr(e, 'hole', None) is not None:
        return e.hole
    n = getattr(e, 'octagon', None)
    if n is None:
        return _holes(e, pw, ph)
    j, i = np.mgrid[0:ph, 0:pw]
    return np.abs(i + 0.5 - pw / 2) + np.abs(j + 0.5 - ph / 2) > n * math.sqrt(2) + 0.2


sky_kit.holes_of = holes_of


class Piece(Thing):
    kind, lit = '', False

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
        C, M, H = get(lambda e: e.c, np.zeros(3)), get(lambda e: e.m, np.eye(3)), get(lambda e: e.h, np.ones(3))
        rm, at = get(lambda e: getattr(e, 'rm', 0.0), 0.0), get(lambda e: np.array(getattr(e, 'at', (8, YC)), float), np.zeros(2))
        L = np.einsum('...i,...ij->...j', P - C, M)            # from the element's middle, along its own axes
        front = np.abs(N[..., 2]) > 0.9
        x, y, z = P[..., 0] - at[..., 0], P[..., 1] - at[..., 1], P[..., 2]
        out = L[..., 1] + rm                                   # how far out on a ring, along its bar
        cx, cy = C[..., 0] - at[..., 0], C[..., 1] - at[..., 1]
        sky = np.round(1.2 * (cy * 0.85 - cx * 0.5) / (np.hypot(cx, cy) + 1e-6)) / 1.2          # the bar looks to the light, upper left, or away from it
        is_ = lambda *t: np.isin(tags, t)
        soft = lambda cell, share, k=0: self.soft_(P + 7.3 * k, cell, share)
        self.cut = np.zeros(m.shape, bool)
        for r in self.rects:
            h = sky_kit.holes_of(self.els[r.cube.idx], r.pw, r.ph)
            if h is not None:
                self.cut[r.py:r.py + r.ph, r.px:r.px + r.pw] = h

        def put(ramp, where, level):
            cv.paint_ramp(fine(ramp), m & where, 0, np.round(2 * np.broadcast_to(level, m.shape) + 1e-6).astype(int))

        ny = N[..., 1]
        # the wall round the hole: one dressed slab with a joint round it, a little darker where the hole's edge stands before it
        d, w = np.hypot(x, y), is_('plate', 'plate_b')
        joint = (np.abs(x) > WALLS - 1) | (y > 2 * WALLS - 1 - YC)
        put(WALL if WHOLE else PALE, w, 3.9 + 0.5 * soft((8, 4), 0.16) + 0.5 * soft((3, 2), 0.05, 1) - np.select([joint, d < EDGE + 1.2], [2.6, 0.9], 0) + np.where((y > 2 * WALLS - 2 - YC) & ~joint, 0.6, 0))
        # its edge, the way through and the groove
        s = 3.6 + 0.5 * soft((5, 3), 0.16)
        w = is_('lip')
        put(PALE, w & front, s + 0.35 * sky + np.select([out > EDGE - 1, out < R + 1, out < R + 2], [1.6, 1.0, -0.5], 0))
        put(PALE, w & ~front, 2.5 + 1.0 * ny + np.where(z > 15.9, 1.4, 0))
        put(PALE, is_('slot'), 0.3 + 0.7 * ny + 0.3 * soft((5, 3), 0.15) - np.where((z > FRONT - .8) | (z < BACK + .8), 0.5, 0))
        w = is_('bore')
        put(PALE, w & ~front, 2.0 + 0.9 * ny + 0.5 * soft((5, 3), 0.16) + np.select([z > BACK - 1.4, np.abs(z + 8) < 0.6, np.abs(z + 9) < 0.6], [1.2, -1.2, 0.8], 0) - np.where(z < -15, 0.8, 0))
        put(PALE, w & front, np.where(N[..., 2] > 0, 1.6, 3.0 + 0.5 * soft((5, 3), 0.16)) + np.where(out < R + 1, 0.8, 0))
        # the stone
        a = np.degrees(np.arctan2(x, y))                       # clockwise from the top
        s = 3.7 + 0.5 * soft((6, 3), 0.18) + 0.5 * soft((3, 2), 0.07, 1) + 0.35 * np.round(1.4 * (y * 0.7 - x * 0.4) / R) / 1.4
        w = is_('face', 'mid')
        broken = np.zeros(m.shape, bool)                       # bits broken off its edge: degrees from the top, half as many wide, px deep
        for at_, half, deep_ in ((24, 6, 2), (52, 4, 3), (67, 7, 2), (101, 5, 2), (158, 4, 2), (-139, 6, 2), (-73, 4, 2), (-12, 3, 2)):
            broken |= (np.abs(a - at_) < half) & (d > R - deep_ * (1 if K == 1 else .67))
        crack = (np.abs(d - R + 4.2 * K + 0.9 * K * np.sin(a * 0.17)) < 0.55) & (a > 40) & (a < 84)
        nick = (np.abs(np.hypot(x - 15.5 * K, y - 13.5 * K) - 4 * K) < 0.6) & (y > 14.5 * K)                        # the scratch at the upper right
        s = s + np.select([broken & (d > R - 1.2), broken, (d > R - 1) & (a > 8) & (a < 140), d > R - 1, crack, nick], [-1.5, 1.0, 1.3, -0.4, -1.3, -1.4], 0)
        under = np.abs(x) + np.abs(y) - (HALF + WIDE) * math.sqrt(2)                                # the mount's shadow on the stone under it
        s = s - np.where((under > 0) & (under < 2.6) & (y < 0), 0.9, 0)
        put(LILAC, w & front & (N[..., 2] > 0), s)
        put(LILAC, is_('face', 'behind') & (N[..., 2] < -0.9), 3.4 + 0.5 * soft((7, 3), 0.14) - np.select([d > R - 1, np.abs(d - 30) < 0.6], [-1.0, 1.1], 0))
        w = is_('face') & ~front
        put(LILAC, w, 3.3 + 0.9 * ny + 0.5 * soft((5, 3), 0.15) + np.select([z > FRONT - 1, z < BACK + 1], [1.6, 0.6], 0))
        put(LILAC, is_('groove'), np.where(L[..., 1] * (np.abs(M[..., 0, 0]) < 0.999) + L[..., 0] * (np.abs(M[..., 0, 0]) >= 0.999) > 0, 1.0, 5.4))
        w = is_('mount')
        lx, ly = x * M[..., 0, 0] + y * M[..., 1, 0], x * M[..., 0, 1] + y * M[..., 1, 1]           # along the bar, outwards across it
        turn_ = -lx > ly                                       # past the mitre: this corner looks like the next bar's end
        o_ = np.where(turn_, -lx, ly) - HALF - WIDE / 2
        lit = np.where(turn_, M[..., 0, 0] - M[..., 1, 0], M[..., 1, 1] - M[..., 0, 1]) / math.sqrt(2)   # 1: the upper left bar
        put(LILAC, w & front, 4.3 + 0.5 * np.round(lit) + 0.4 * soft((4, 3), 0.15) + np.select([o_ > 1, o_ < -1], [1.3, -0.8], 0))
        put(LILAC, w & ~front, np.where(np.einsum('...i,...i->...', N, M[..., :, 1]) > 0, 2.9 + 1.2 * lit, 1.0 - 0.7 * lit) + np.where(z > FRONT + .4, 0.8, 0))
        # the gem
        for q in self.rects:
            e = self.els[q.cube.idx]
            if e.tag != 'gem':
                continue
            where, lv = np.zeros(m.shape, bool), np.zeros(m.shape)
            edge = np.minimum(e.ox, e.oy)
            lv_ = 1.0 + np.where(edge < 1, 0.9, 0) - np.where(e.far > e.far.max() * 0.5 - 2.2, 0.0, 0) - np.where(e.far > HALF * math.sqrt(2) + 0.6, 0.7, 0) + np.where((e.ox - e.oy) * e.way[0] * e.way[1] > 5, 0.35, 0)
            where[q.py:q.py + q.ph, q.px:q.px + q.pw], lv[q.py:q.py + q.ph, q.px:q.px + q.pw] = True, lv_
            put(SIDES[e.way], where, lv)
        w = is_('gem_table')
        put(hexes('#f3dfe8', '#fff6ee', '#fffdf8'), w, np.where(front, 1.0 + 0.5 * np.sign(y - x), 0.3))
        put(hexes('#2f2850', '#43386b', '#6a5a98', '#a893cf', '#d3c0ec'), is_('gem_edge'), np.where(front, np.where(cy > 0, 0.6, 3.2), 0.4))
        # the mounts. The game darkens the frames beside them by the way each face looks; here every texel gets that light, so that the sides go dark by
        # and by. A light edge and a dark groove run along the outline of ring and ears together, as on the frames
        w = is_('ring', 'ring_bevel', 'ring_front', 'ear', 'ear_bevel', 'ear_front', 'ear_middle')
        if w.any():
            face, ears = next((e.face, e.ears) for e in self.els if e.tag == 'ring')
            across, down = BEVEL
            open_ = np.max([np.where(x * math.sin(rad(v)) + y * math.cos(rad(v)) > 0, 3.9 - np.abs(x * math.cos(rad(v)) - y * math.sin(rad(v))), -9) for v in ears], 0)
            # px from the line in which an ear's edge goes on into the ring: between two of them the ring's own edge is missing
            turn = np.floor((np.degrees(np.arctan2(x, y)) % 360) * 4).astype(int) % 1440

            def lap(seed, n, share):
                """True on that share of the way round, in stretches about 360 / n degrees long."""
                g, t = np.random.default_rng(self.seed * 100 + seed).random(n), np.arange(1440) / 1440 * n
                i, f = t.astype(int), t % 1
                v = g[i] + (g[(i + 1) % n] - g[i]) * f * f * (3 - 2 * f)
                return (v.argsort().argsort() < share * 1440)[turn]

            tone = {k: i for i, k in enumerate(ORDER)}
            pick = lambda d, names: np.array([tone[k] for k in names])[np.clip(np.floor(d + 1e-6), 0, len(names) - 1).astype(int)]
            inside = H[..., 1] - L[..., 1]                     # px from this plate's outer edge
            ring_, ear_, slope = is_('ring_front'), is_('ear_front'), is_('ring_bevel', 'ear_bevel')
            row = np.zeros(m.shape)
            row = np.where(ring_, pick(np.where(inside < 2, np.clip(open_, inside, 2), inside), ('light', 'dark', 'warm', 'mid', 'deep', 'deep')), row)
            row = np.where(ear_, pick(inside, ('light', 'dark', 'warm')), row)
            row = np.where(is_('ear_middle'), tone['warm'], row)
            row = np.where(slope, pick((L[..., 1] / math.hypot(across, down) + .5) * 3, ('mid', 'warm', 'low')), row)          # from the front down
            back, high = face - down - z, z - 16               # px behind the bevel, px out of the wall
            side = pick(back, ('low', 'dark', 'low'))
            side = np.where((face > 30) & (np.floor(high) == 4), tone['dark'], np.where(high < 1, tone['deep'], np.where(high < 2, tone['dark'], side)))
            row = np.where(is_('ring', 'ear'), side, row)
            groove = row == tone['dark']
            row = row - .5 * (np.isin(row, (tone['low'], tone['warm'], tone['mid'])) & lap(1, 5, .4)) - .5 * ((row == tone['light']) & ~lap(2, 9, .28)) + .5 * (slope & (row == tone['mid']) & lap(2, 9, .28))
            light = np.round((.6 * N[..., 0] ** 2 + ny ** 2 * (3 + ny) / 4 + .8 * N[..., 2] ** 2) * 25) / 25
            under = is_('ring_bevel') & (open_ > 0) & (L[..., 1] < 1 - H[..., 1])     # its top shows as a hair before the ear's front: in that front's colour
            row, light = np.where(under, tone['warm'], row), np.where(under, .8, light)
            for v in np.unique(light[w & m]):
                put(dim(v, BRONZE), w & (light == v), row)
                put(dim(v, OLIVE), w & (light == v) & groove & lap(3, 14, .15), 0)
        # the balls
        w = is_('ball')
        if w.any():
            q = P - 0.5 * N * ~front[..., None]
            self.glass(put, w, q[..., 0] - at[..., 0], q[..., 1] - at[..., 1], soft)
        cv.share_horizontal(0.45, 0.05, self.seed, m & ~is_('ball', 'gem', 'gem_table', 'gem_edge', 'groove'))

    def glass(self, put, w, x, y, soft):
        """x, y: from the ball's middle. What the videos show: dull green grey glass with a blue band; Twin half pale blue, half hot pink,
        parted by a white wave; Sloomber violet over pink with specks of light; Shadow a deep slate blue, teal where the light falls on it."""
        d = np.hypot(x, y)
        shine = np.hypot(x + 2.6, y - 3.2)
        if not self.lit:
            G = hexes('#565c66', '#6a717a', '#7f878c', '#949d9d', '#abb4b0', '#c6ccc8', '#e0e4e2')
            B = hexes('#4a5a78', '#586b8d', '#667da1', '#7a92b3', '#93a9c4')
            put(G, w, 2.9 + 0.16 * y - np.where(d > 6.3, 1.1, 0) + np.select([shine < 1.2, shine < 2.2], [2.4, 1.0], 0) + np.where((x > 4.4) & (y > -3) & (y < 4), 0.9, 0))
            put(B, w & (np.abs(y + 0.6) < 1.7) & (shine > 2.2), 2.4 - np.where(np.abs(y + 0.6) > 0.8, 0.5, 0) + np.where(x > 3.5, 0.7, 0))
        elif self.kind == 'twin':
            up = y - 0.7 - 1.15 * np.sin((x + 2.2) * 0.42)
            put(hexes('#ab2059', '#d92b6c', '#f63f7f', '#ff6a98', '#ff9cb8'), w, 2.3 + 0.12 * (y + 3) - np.where(d > 6.2, 1.0, 0) + np.where(np.hypot(x + 2, y + 3) < 2.1, 0.7, 0))
            put(hexes('#6b8fe0', '#93b4f0', '#b9d8f9', '#dbeefe', '#f6fcff'), w & (up > 0), 2.5 + 0.1 * y - np.where((np.abs(up - 2.4 + 0.25 * x) < 0.8) & (x > -3), 1.7, 0) - np.where(d > 6.6, 0.7, 0) + np.where(shine < 1.9, 1.4, 0))
            put(hexes('#ffe9f1', '#ffffff'), w & (np.abs(up) < 0.52), 0.6)
        elif self.kind == 'sloomber':
            put(hexes('#a07fe0', '#b796ec', '#cdaef4', '#e2b4f2', '#f3b6ee', '#fcbdec', '#ffd3f3'), w, 3.3 - 0.36 * y - np.where(d > 6.4, 0.6, 0))
            put(hexes('#a9c8f6', '#cfe2ff', '#f2f8ff'), w & (d > 6.2) & (y > 1.5), 1.0 + np.where(x < 0, 0.5, 0))
            put(hexes('#fff4ff', '#ffffff'), w & ((np.hypot(x + 3, y - 2.4) < 0.8) | (np.hypot(x - 2.5, y - 4.0) < 0.6) | (np.hypot(x - 3.8, y + 0.7) < 0.6) | (np.hypot(x + 1, y + 4.1) < 0.6)), 0.8)
        else:
            put(hexes('#141d3b', '#1c2a50', '#273a64', '#344d78', '#436489', '#5a859c', '#86b2ba'), w,
                2.6 + 0.2 * (y * 0.8 - x * 0.45) - np.where(d > 6.2, 1.1, 0) + np.select([shine < 1.0, shine < 2.3], [2.4, 1.0], 0) + np.where(np.hypot(x - 2.6, y + 3.4) < 1.6, 0.7, 0))


# ------------------------------------------------------------------------------------------------ put together

def model(t, tex, cells, light=8, tags=None):
    """{cell: model json} of a baked piece, each element in the nearest of the cells that can hold it."""
    out = {c: [] for c in cells}
    for n, e in enumerate(t.els):
        if tags and e.tag not in tags:
            continue
        for c in sorted(cells, key=lambda c: (np.abs(e.c - 16 * np.array(c) - 8).max().round(3), c)):
            j = e.json(c)
            if all(-16 <= v <= 32 for v in j['from'] + j['to']):
                break
            j = sky_kit.within(j)
            if j:
                break
        else:
            raise SystemExit(f'no cell holds {e.tag} {e.c} {e.h}')
        if 'light_emission' in j:
            j['light_emission'] = light
        j['faces'] = {f: {'uv': t.uv[(n, f)], 'texture': '#0'} for f in e.faces}
        out[c].append(j)
    head = {'ambientocclusion': False, 'render_type': 'minecraft:cutout', 'textures': {'0': f'mcslime:block/{tex}', 'particle': f'mcslime:block/{tex}'}}
    return {c: head | {'elements': v} for c, v in out.items() if v}


CELLS = [(x, y, z) for z in (0, -1) for y in range(4, -1, -1) for x in range(-2, 3)]             # as LabyrinthRoundDoorBlock.PART counts them
RIM, GEM = ('lip', 'slot', 'bore'), ('gem', 'gem_table', 'gem_edge')
FRAME = ('plate', 'plate_b') + RIM


def parts(t, prefix, **which):
    """Parts for a renderer: {file: model json}, each with the elements whose tags are named."""
    out = {}
    for part, tags in which.items():
        els = []
        for n, e in enumerate(t.els):
            if e.tag in tags:
                els.append(e.json() | {'faces': {f: {'uv': t.uv[(n, f)], 'texture': '#0'} for f in e.faces}})
        out[f'part_models/{prefix}_{part}.json'] = {'textures': {'0': f'mcslime:block/{t.name}'}, 'elements': els}
    return out


def in_hand(t, name, floor=0):
    """The item: the whole thing small, without what lies under the floor."""
    m = t.item(15, (10, 20, 0))
    m['elements'] = [j for j, e in zip(m['elements'], t.els) if e.c[1] > floor]
    return {f'models/item/{name}.json': m, f'items/{name}.json': {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{name}'}}}


def behind(els):
    """The front half once more, turned round: the back."""
    m = np.diag([-1.0, 1.0, -1.0])
    out = []
    for e in els:
        b = copy.copy(e)
        b.c, b.m, b.h = np.array([16, 0, 16]) + m @ e.c, m @ e.m, e.h.copy()
        out.append(b)
    return out


def checked(t, counts, whole=lambda els: els):
    bad, n = flicker(whole(t.els)), len(t.els)
    bad = [b for b in bad if b[4] < .011 or not {t.els[b[0] % n].tag, t.els[b[2] % n].tag} <= {'ring_front', 'ear_front', 'ear_middle'}]       # the mounts' fronts lie so close on purpose: one tone where they overlap
    counts[t.name] = (*t.counts(), t.tw, t.th, round(t.area(), 2), len(bad))
    if bad:
        print(t.name, 'FLICKER', [(t.els[a % n].tag, f, t.els[b % n].tag, g, ap, ar) for a, f, b, g, ap, ar in bad[:12]])
    return t


def build():
    files, counts = {}, {}
    use(TOWER)
    t = checked(Piece(DOOR, hole() + stone(), seed=5).bake(), counts)
    files[f'textures/block/{DOOR}.png'] = t.rgba
    for kind, tags in (('shut', None), ('open', FRAME)):
        for c, m in model(t, DOOR, CELLS, tags=tags).items():
            files[f'models/block/{DOOR}/{kind}_{CELLS.index(c)}.json'] = m
    files[f'models/block/{DOOR}/empty.json'] = {'textures': {'particle': f'mcslime:block/{DOOR}'}}

    def shown(kind, n, y):
        there = f'models/block/{DOOR}/{kind}_{n}.json' in files
        return {'model': f'mcslime:block/{DOOR}/' + (f'{kind}_{n}' if there else 'empty')} | ({'y': 90 * y} if y and there else {})

    facings = list(enumerate(('south', 'west', 'north', 'east')))
    files[f'blockstates/{DOOR}.json'] = {'variants': {f'facing={f},gate={gate},part={n}': shown(kind, n, y) for y, f in facings
                                                       for gate, kind in (('shut', 'shut'), ('sinking', 'open'), ('open', 'open')) for n in range(len(CELLS))}}
    files |= parts(t, DOOR, stone={e.tag for e in t.els} - set(FRAME + GEM), gem=GEM) | in_hand(t, DOOR)
    for kind, (at, z, ears) in PLACES.items():
        cell = tuple(int(math.floor(v / 16)) for v in (at[0], at[1] + (0 if kind == 'sloomber' else 1), 20))
        for lit in (False, True):
            t = Piece(f'{GEMS}_{kind}' + '_lit' * lit, mount(kind), seed=7)
            t.kind, t.lit = kind, lit
            checked(t.bake(), counts)
            files[f'textures/block/{t.name}.png'] = t.rgba
            for m in model(t, t.name, [cell], 12 if lit else 3).values():
                files[f'models/block/{t.name}.json'] = m
        t.els = mount(kind, 2.5 * RISE)                        # the item is this small: its fronts still lie as far apart as the block's
        files |= in_hand(t, f'{GEMS}_{kind}', -99)
        files[f'blockstates/{GEMS}_{kind}.json'] = {'variants': {f'facing={f},lit={str(lit).lower()}': {'model': f'mcslime:block/{GEMS}_{kind}' + '_lit' * lit} | ({'y': 90 * y} if y else {})
                                                                 for y, f in facings for lit in (False, True)}}
    for size, door in ((5, BIG), (3, SMALL)):
        use(door)
        t = checked(Piece(f'{PLORT}_{size}', hole() + stone(), seed=5 + size).bake(), counts, lambda els: els + behind(els))
        files[f'textures/block/{t.name}.png'] = t.rgba
        files |= parts(t, t.name, frame=RIM, stone={e.tag for e in t.els} - set(FRAME + GEM), gem=GEM)
        if size == 3:
            files |= in_hand(t, PLORT)
        f = [t.rgba[int(v0):int(v1), int(u0):int(u1)] for u0, v0, u1, v1 in ([q * s / 16 for q, s in zip(t.uv[(n, 'south')], (t.tw, t.th) * 2)] for n, e in enumerate(t.els) if e.tag in RIM and 'south' in e.faces) if u1 > u0 and v1 > v0]
        f = np.concatenate([q[q[..., 3] > 25][:, :3] for q in f]) / 255.0
        print(t.name, 'frame mean (DoorRockTint.FRAME)', np.round(f.mean(0), 3))
    use(TOWER)
    return files, counts


if __name__ == '__main__':
    files, counts = build()
    for k, v in counts.items():
        print(k, 'boxes %d faces %d sheet %dx%d used %s flicker %d' % v)
    if '--only' in sys.argv:                                   # only the files whose path holds this
        files = {k: v for k, v in files.items() if sys.argv[sys.argv.index('--only') + 1] in k}
    save(files, sys.argv[sys.argv.index('--to') + 1] if '--to' in sys.argv else None)
