"""The labyrinth's stabilizing gate (SR2 labyStabilizerPrisma): a turning bronze ring in a stone cradle, a turning roller to step up on
at either side. Who walks through it gets their unstable plorts made stable.

Step 0:
  what      a machine one walks through, the same from both sides. The ring turns, its inside shines golden; the rollers turn towards it
  made of   cast bronze, worn light along its edges, a little verdigris; lilac grey stone, matt; the ring's inside: polished gold in its own light
  like      a ship's steering wheel lying in a cradle; a conveyor belt's drum; a wedding ring's bright inside
  vanilla   copper_block / exposed_copper (the bronze's few warm steps), polished_andesite (soft stone), raw_gold_block (gold in flat tones)
  frames    play4 seg_004 1:18 - 2:24 (day, the camera stands still), 2:26 - 2:30 (near, from the front, and through the ring to the back's roller),
            play5 seg_005 2:18 (night, before its light has come up), 4:29 (from above), seg_011 2:46 (from inside the ring)
  shape     SR2's own numbers, 1 m = 14.56 px (70 % of its scale 1.3): ring 28.4 - 45.2 round a middle 46.5 over the floor, 20 thick, twelve straps
            30 degrees apart, three crescents 120 apart; rollers 19.5 round, 16 straps; foot 126 x 44 x 6
  turns     ring and rollers 18 s a turn = 1 degree a tick (measured: strap over strap 1.125 s, crescent over crescent 6 s)

All in px, x to the right and z to the front from the gate's middle, y from the floor.

Writes the block models of its cells, the blockstate and the item; what turns (models/part) and what shines (textures/effect) are drawn by
LabyrinthStabilizingGateRenderer. The small gate, for places whose ceiling is four blocks high, is the same machine at 0.698 of the size, painted
anew with texels as large as everywhere. Run from the repository's root: python -X utf8 docs/art_spec_v7/labyrinth/build_stabilizing_gate.py [--check] [--to assets]
"""
import math
import os
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sky_kit  # noqa: E402
from sky_kit import STEP, El, Thing, fine, flicker, hexes, num, rot, save  # noqa: E402

NAME = 'labyrinth_stabilizing_gate'
K = 1.0                                                        # how large it is built (the small gate: SMALL); all measures below are the large one's
YC = 46.5                                                      # the ring's middle over the floor
HOLE, RIM, BAND, OUT = 28.3, 31.1, 41.0, 45.0                  # the ring: its inside, the slope's outer edge, the raised band's inner edge, its outside
FRONT, RAISED = 9.6, 10.4                                      # how far before its middle its plate and its band lie
AXLE = (-3.0, 18.0)                                            # the front roller's axle: y, z
DRUM = 19.5

COPPER = sky_kit.COPPER
GREEN = hexes('#4c3f3b', '#5f5146', '#746552', '#887a62', '#9b8d70', '#ae9f81', '#c4b697', '#d9cdae', '#eae1c7')      # verdigris that lets the bronze show
STONE = hexes('#4b4960', '#5b5972', '#6a6983', '#787892', '#86869f', '#9595ad', '#a8a7bc', '#bfbbcd', '#d8d2de')      # greyer and bluer than the walls it stands before
PALE = hexes('#57546a', '#68657b', '#79768b', '#8a879a', '#9a97a8', '#aaa7b5', '#bcb8c3', '#d0cbd2', '#e4dfe2')       # the bows beside the rollers, worn
# bronze that stands in the ring's golden light
GILT = hexes('#4f3228', '#6c442f', '#8b5836', '#a96d3c', '#c48443', '#d9994c', '#eaae5a', '#f6c270', '#fcdba0')
# the ring's inside
GOLD = hexes('#8c5a2b', '#a87033', '#c68c3a', '#dfa742', '#f0c04c', '#f9d35e', '#ffe37e', '#fff0a8', '#fff8d2')
mix = lambda a, b, k=0.5: [tuple(u * (1 - k) + v * k for u, v in zip(p, q)) for p, q in zip(a, b)]

KIT = {'gilt': 'copper', 'copper': 'copper', 'stone': 'stone', 'dusk': 'stone', 'pale': 'stone', 'gold': 'metal'}         # what the kit calls them
BRONZE, FOOT = mix(COPPER, GILT, 0.55), mix(COPPER, GILT, 0.2)                                    # the ring; the foot, further from the light

rad, unit = math.radians, lambda v: np.array(v, float) / np.linalg.norm(v)


def box(c, size, m, skin, faces, tag):
    e = El(c, size, m, KIT[skin], faces, tag=tag)
    e.true, e.skin = True, skin
    return e


def face(at, u, v, w, h, deep, mat, tag, faces='south', **k):
    """A box by its outer side: that side's middle, its directions right and up, its size, how deep the box is behind it."""
    u, v = unit(u), unit(v)
    n = np.cross(u, v)
    e = box(np.array(at, float) + (8, 0, 8) - n * deep / 2, (w, h, deep), np.column_stack([u, v, n]), mat, faces, tag)
    for a, b in k.items():
        setattr(e, a, b)
    return e


def block(x0, x1, y0, y1, z0, z1, mat, tag, faces, **k):
    e = box((8 + (x0 + x1) / 2, (y0 + y1) / 2, 8 + (z0 + z1) / 2), (x1 - x0, y1 - y0, z1 - z0), np.eye(3), mat, faces, tag)
    for a, b in k.items():
        setattr(e, a, b)
    return e


def built(els, base):
    """The same in the size it is built in, from the point base."""
    for e in els:
        e.c, e.h = np.array(base) + K * (e.c - np.array(base)), K * e.h
        e.base = base
    return els


def large(P, base):
    """A place on what is built, on the large gate."""
    return np.array(base) + (P - np.array(base)) / K


def mirrored(els):
    """The same on the left."""
    s, o = np.diag([-1.0, 1, 1]), []
    for e in els:
        f = [{'east': 'west', 'west': 'east'}.get(q, q) for q in e.faces]
        c = El((16 - e.c[0], e.c[1], e.c[2]), 2 * e.h, s @ e.m @ s, e.mat, ' '.join(f), e.trim, e.tag)
        c.true, c.skin = True, e.skin
        c.piece = getattr(e, 'piece', 0)
        o.append(c)
    return o


def turned(els):
    """The same at the back, or on the other side: half a turn about the upright line, with the same texels."""
    o = []
    for e in els:
        c = El((16 - e.c[0], e.c[1], 16 - e.c[2]), 2 * e.h, rot(y=180) @ e.m, e.mat, ' '.join(e.faces), e.trim, e.tag)
        c.true, c.of, c.skin = True, e, e.skin
        o.append(c)
    return o


# ------------------------------------------------------------------------------------------------ the cradle

LINE = [(17.0, 17.6), (22.0, 20.4), (28.0, 26.2), (35.4, 39.0), (39.4, 42.4), (51.2, 42.4)]        # the bronze strip's top, from the roller up
# the stone: its front leans back and its side leans in, the corner between them is cut off, and so is the one between side and top
FACE, SIDE, TOP, CUT = (12.0, 18.5, math.tan(math.radians(6))), (57.6, math.tan(math.radians(9))), 41.7, 3.5
zf = lambda y: FACE[1] - (y - 12) * FACE[2]                    # the front's z at height y
xs = lambda y: SIDE[0] - (y - 12) * SIDE[1]                    # the side's x
THICK = 5.0


def under(x, y):
    """How far a place lies under the strip's top (less than 0: over it)."""
    d, s = np.full(np.shape(x), 1e9), np.ones(np.shape(x))
    for (ax, ay), (bx, by) in zip(LINE, LINE[1:]):
        ux, uy = bx - ax, by - ay
        n = math.hypot(ux, uy)
        t = np.clip(((x - ax) * ux + (y - ay) * uy) / n / n, 0, 1)
        q = np.hypot(x - ax - t * ux, y - ay - t * uy)
        side = np.sign((x - ax) * uy - (y - ay) * ux + 1e-9)
        s, d = np.where(q < d, side, s), np.minimum(q, d)
    return d * s


def strip():
    """The bronze strip along the stone's inner edge. It lies in the stone's leaning front, 1 px before it, so its pieces have no steps between them."""
    o, t = [], math.atan(FACE[2])
    V, N = np.array([0, math.cos(t), -math.sin(t)]), np.array([0, math.sin(t), math.cos(t)])
    at = lambda x, y: np.array([x, y, zf(y) + 1 / math.cos(t)])
    for i, (a, b) in enumerate(zip(LINE, LINE[1:])):
        a, b = at(*a), at(*b)
        u = unit(b - a)
        v = np.cross(N, u)
        before = 1.4 if i in (1, 2) else 0.0                   # where the line bends up its pieces reach under each other
        after = 1.4 if i in (0, 1) else 0.0
        n = np.linalg.norm(b - a) + before + after
        mid = (a + b) / 2 + u * (after - before) / 2 - N * STEP * (i % 2)
        deep = mid[2] - 9.6                                    # back to z = 8
        ends = ' east west' if i % 2 == 0 else ''
        k = dict(piece=i)
        o.append(face(mid - N * (1.5 + deep / 2), u, -N, n, deep, THICK, 'gilt', 'strip', 'south' + (' west' if i == 0 else ' east' if i == 4 else ''), **k))      # its top
        o.append(face(mid - v * (1.5 + THICK) / 2, u, v, n, THICK - 1.5, 1.5 if i in (0, 4) else 4, 'gilt', 'strip', 'south down' + ends, **k))
        lo, hi = ((-STEP if i == 0 else STEP), (-STEP if i == 4 else STEP)) if ends else (0, 0)          # a little into the next piece, a little within a free end
        o.append(face(mid - v * 0.75 - N * 0.75 + u * (hi - lo) / 2, u, unit(v - N), n + lo + hi, 2.12, 2, 'gilt', 'strip', 'south' + ends, **k))      # the edge between them
    return o


def saddle():
    """The stone's front, on the right. Its outer edge runs aslant, so a narrow piece that is turned with it lies along it."""
    t, d = math.atan(FACE[2]), unit((-SIDE[1], 1, -FACE[2]))
    v, n = np.array([0, math.cos(t), -math.sin(t)]), np.array([0, math.sin(t), math.cos(t)])
    far = np.array([xs(27) - CUT, 27.0, zf(27)])               # on the front, where the cut corner begins
    u = np.cross(d, n)
    o = [face((32.5, 27.1, zf(27.1)), (1, 0, 0), v, 33, 30.4, 3, 'stone', 'saddle')]
    o.append(face(far - u * (5.5 - STEP) / 2 - n * STEP, u, d, 5.5 + STEP, 30.6, 3, 'stone', 'saddle'))        # as far under the cut corner's piece as it lies deeper
    n = unit(np.array([1.0, 0, 1]) - d * (np.array([1.0, 0, 1]) @ d))
    y, h = (12 + TOP - 3) / 2, (TOP - 15) / d[1]
    w = 4.42 - 2 * math.sqrt(2) * (STEP - sky_kit.STEP)        # to where it comes out of its neighbours, which lie STEP deeper than the stone's sides
    o.append(face((xs(y) - CUT / 2, y, zf(y) - CUT / 2), np.cross(d, n), d, w, h, 3.2, 'stone', 'edge', 'south up'))
    return o


ROOF = (np.array([xs(TOP) - 3, TOP, 0]), unit((3, xs(TOP - 3) - xs(TOP) + 3, 0)))                 # the cut between side and top: a point of it, outwards
SLAB = 16.5, 10.5                                              # the round slab before the side: its half width, how high over its foot its middle lies


def flank():
    """The right side, front to back."""
    o, n, hi = [], unit((1, SIDE[1], 0)), TOP - 3
    y = (12 + hi) / 2
    v, h = unit((-SIDE[1], 1, 0)), (hi - 12) * math.hypot(1, SIDE[1])
    o.append(face((xs(y), y, 0), (0, 0, -1), v, 23, h, 3, 'stone', 'flank'))
    for q in (1, -1):
        d = unit((-SIDE[1], 1, -q * FACE[2]))
        u = np.cross(d, n)
        o.append(face(np.array([xs(y), y, q * (zf(y) - CUT)]) + u * q * (4 - STEP) / 2 - n * STEP, u, d, 4 + STEP, h, 3, 'stone', 'flank'))
    o.append(block(43, xs(TOP) - 3, 39, TOP, -8.05, 8.05, 'stone', 'top', 'up'))
    p, m = ROOF
    v = unit((-m[1], m[0], 0))
    w = 3 / m[0]                                               # how wide the cut is
    o.append(face(p - v * w / 2, (0, 0, -1), v, 2 * (zf(TOP - 3) - CUT), w, 2.5, 'stone', 'crown', 'south east west'))
    # the round slab before it: its upper half round
    v = np.array([-math.sin(rad(10)), math.cos(rad(10)), 0])
    n = np.cross((0, 0, -1), v)
    foot = np.array([61.4, 6.0, 0])
    a, up = SLAB
    deep = 4 if K == 1 else 5.8                                # to the stone behind its upper corners, where that is cut off (the large one's leaves a small opening there)
    m, b = foot + v * up, a * math.tan(rad(22.5))
    o.append(face(foot + v * (up + b) / 2, (0, 0, -1), v, 2 * a, up + b, deep, 'dusk', 'slab', 'south east west up'))
    o.append(face(m + v * a / 2 - n * STEP, (0, 0, -1), v, 2 * b, a, deep - STEP, 'dusk', 'slab', 'south up'))
    for q in (1, -1):
        w = unit(v + q * np.array([0, 0, 1.0]))
        o.append(face(m + w * a / 2 - n * STEP * (2 if q > 0 else 3), np.cross(w, n), w, 2 * b, a, deep - 3 * STEP, 'dusk', 'slab', 'south up'))
    for e in o:
        if e.tag == 'slab':
            e.mid, e.up = m, v
    return o


def knob():
    """The rounded block beside the ring, on the right: bronze towards it, stone outside, its outer edge cut off all round."""
    o, y, (x0, r0), (x1, r1) = [], 47.4, (50.6, 7.7), (53.6, 4.9)
    t = math.tan(rad(22.5))
    for a, b, mat, tag in ((43.0, 48.2, 'gilt', 'collar'), (48.2, x0, 'stone', 'knob')):
        o.append(block(a, b, 41 if tag == 'collar' else 38.2, y + r0 * t, -r0, r0, mat, tag, 'south north'))
        o.append(block(a, b, y - 1, y + r0, -r0 * t, r0 * t, mat, tag, 'up'))
        for q in (1, -1):
            e = box((0, 0, 0), (b - a, r0, 2 * r0 * t), rot(x=45 * q), mat, 'up', tag)
            e.c = np.array([8 + (a + b) / 2, y, 8.0]) + e.m @ np.array([0, r0 / 2, 0])
            o.append(e)
    out = lambda a: rot(x=a) @ np.array([0, 1.0, 0])           # away from the axle
    n = lambda a: unit(np.array([r0 - r1, 0, 0]) + (x1 - x0) * out(a))
    r = lambda x: r1 + (x1 - x) * (r0 - r1) / (x1 - x0)
    at_ = {-90: 0.0, 90: 0.0, 0: STEP, -45: 2 * STEP, 45: 3 * STEP}                                   # how far inside the end each of its plates lies
    for a in (-90, -45, 0, 45, 90):                            # its slopes, no wider than where they are narrowest
        w, low = 2 * r1 * t, y - 38.2 - r1 * t if abs(a) == 90 else 0.0                   # the outer two go on down to the stone below
        along, x2 = rot(x=a) @ np.array([0, 0, -1.0]), x1 - at_[a]
        c = np.array([(x0 + x2) / 2, y - low / 2, 0]) + out(a) * (r0 + r(x2)) / 2
        o.append(face(c, along, np.cross(n(a), along), w + low, math.hypot(x2 - x0, r0 - r(x2)), 2, 'stone', 'knob'))
    k, gap = 1 / math.cos(rad(22.5)), (r0 - r1) * t
    for a in (-67.5, -22.5, 22.5, 67.5):                       # and a narrow one along each edge between two of them
        m, e = unit(n(a - 22.5) + n(a + 22.5)), np.array([x1 - x0, 0, 0]) + (r1 - r0) * k * out(a)
        half = math.acos(n(a - 22.5) @ m)
        c = np.array([(x0 + x1) / 2, y, 0]) + out(a) * k * (r0 + r1) / 2 - m * gap * math.sin(half)
        o.append(face(c, np.cross(unit(-e), m), unit(-e), 2 * gap * math.cos(half) + 0.15, np.linalg.norm(e), 1.5, 'stone', 'knob'))
    b = r1 * t
    o.append(block(50, x1, 38.2, y + b, -r1, r1, 'stone', 'knob', 'east'))
    for a in (0, 45, -45):
        x2 = x1 - at_[a]
        e = box((0, 0, 0), (3, r(x2), 2 * b + 0.2), rot(x=a), 'stone', 'east', 'knob')
        e.c = np.array([8 + x2 - 1.5, y, 8.0]) + e.m @ np.array([0, r(x2) / 2, 0])
        o.append(e)
    return o


def foot():
    o = [block(24, 57, 0, 6, 8, 22, 'copper', 'foot', 'south up'), block(24, 56.3, 6, 12, 6, 20.5, 'dusk', 'base', 'south up')]
    o.append(face((60, 3 - STEP / 2, 19), (1, 0, -1), (0, 1, 0), 8.5, 6 - STEP, 5, 'copper', 'foot', 'south up'))
    o.append(face((58.45, 9 - STEP / 2, 18.35), (1, 0, -1), (0, 1, 0), 6.08, 6 - STEP, 5, 'dusk', 'base', 'south up'))
    return o


def foot_side():
    return [block(50, 63, 0, 6 - 2 * STEP, -16, 16, 'copper', 'foot', 'east up')]


def on_axle(r0, r1, x0, x1, a, mat, tag, faces, back=0.0, **k):
    """A box on the front roller's axle, a degrees from the top towards the front; back: px longer towards the back."""
    m = rot(x=a)
    w = 2 * r1 * math.tan(rad(11.25))
    c = np.array([8 + (x0 + x1) / 2, AXLE[0], 8 + AXLE[1]]) + m @ np.array([0, (r0 + r1) / 2, -back / 2])
    e = box(c, (x1 - x0, r1 - r0, w + back), m, mat, faces, tag)
    e.a, e.rm = a, (r0 + r1) / 2
    for p, q in k.items():
        setattr(e, p, q)
    return e


def house():
    """What holds the front roller's right end."""
    o, turns = [], (0, 22.5, 45, 67.5)
    for i, a in enumerate(turns):
        o.append(on_axle(16, 21.7, 12.6 + STEP * (i % 2), 17.2 - STEP * (i % 2), a, 'pale', 'bow', 'up east west' + ('', ' south', ' north south')[(i == 0) + 2 * (i == 2)], back=9 - 4.3 if i == 0 else 0))
        for (x0, r0), (x1, r1) in (((17.0, 20.0), (21.4, 18.1)), ((21.4, 18.1), (25.0, 13.8))):
            q = math.hypot(x1 - x0, r1 - r0)                   # a side of a cone, cut to what its neighbours leave it
            m = rot(x=a)
            u, v = m @ np.array([0, 0, 1.0]), m @ unit((x0 - x1, r0 - r1, 0))
            at = np.array([0, AXLE[0], AXLE[1]]) + m @ np.array([(x0 + x1) / 2, (r0 + r1) / 2, 0])
            w = 2 * r0 * math.tan(rad(11.25))
            e = face(at, -u, v, w, q, 2.5, 'stone', 'dome')
            e.trim = (w + 0.6, 2 * r1 * math.tan(rad(11.25)) + 0.6)
            o.append(e)
        o.append(on_axle(9, 14.3, 23, 28.4 - STEP * (i % 2), a, 'dusk', 'toe', 'up east' + ('', ' south', ' north south')[(i == 0) + 2 * (i == 2)]))
    o.append(block(12.6 + 2 * STEP, 17.2 - 2 * STEP, 0, 3, 34, 39.5, 'pale', 'bow', 'south east west'))
    o.append(block(16.6, 20.6, 0, 5.4, 32, 39.7, 'copper', 'sill', 'south up west'))
    o.append(face((22.9, 2.7 - STEP / 2, 37.3), (1, 0, -1), (0, 1, 0), 7.3, 5.4 - STEP, 4, 'copper', 'sill', 'south up'))
    o.append(block(20, 25.4, 0, 5.4 - 2 * STEP, 26, 34.8, 'copper', 'sill', 'east up'))
    return o


def body():
    """The still half that has texels of its own: the front, and the right side."""
    right = strip() + saddle() + house() + foot()
    bar = [block(-12.8, 12.8, 0, 2.6, 34, 39.9, 'copper', 'bar', 'south up')]
    return right + mirrored(right) + bar + flank() + knob() + foot_side()


# ------------------------------------------------------------------------------------------------ what turns

def ring():
    """Twenty-four sides round (8, YC, 8). Side i stands at 15 i degrees, clockwise from the top seen from the front."""
    o, t = [], math.tan(rad(7.5))

    def put(i, y0, y1, z0, z1, w, faces, mat, tag, x=0.0, m=None, at=None, **k):
        q = rot(z=-15 * i)
        c = np.array([x, (y0 + y1) / 2, (z0 + z1) / 2]) if at is None else np.array(at, float)
        e = box(q @ c + (8, YC, 8), (w, y1 - y0, z1 - z0), q if m is None else q @ m, mat, faces, tag)
        e.i = i
        for a, b in k.items():
            setattr(e, a, b)
        o.append(e)
        return e

    for i in range(24):
        d = STEP * (i % 2)
        put(i, BAND, OUT, -RAISED + d, RAISED - d, 2 * OUT * t, 'south north up down', 'copper', 'band')
        put(i, RIM - 0.02, BAND + 0.6, -FRONT + d, FRONT - d, 2 * (BAND + 0.6) * t, 'south north', 'copper', 'plate')
        put(i, HOLE, HOLE + 2, d - 6.78, 6.78 - d, 8, 'down', 'gold', 'wall')
        for s in (1, -1):                                      # the slope from the plate to the inside
            n = np.array([0, -1.0, s]) / math.sqrt(2)
            put(i, 0, 4, 0, 1.5, 2 * RIM * t, 'south' if s > 0 else 'north', 'gold', 'rim', m=rot(x=45 * s), at=np.array([0, RIM - math.sqrt(2), s * (FRONT - 0.02 - d - math.sqrt(2))]) - n * 0.75, s=s)
        if i % 2 == 0:
            over = i % 8 == 0                                  # over a crescent it rises; by the gold it lies low and ends 1 px short of it, or whoever walks through sees its end behind the gold
            for s in (1, -1):
                side = 'south' if s > 0 else 'north'
                put(i, RIM + 1, 34.6 if over else 40.6, *sorted((s * 8, s * 10.2)), 5, side + ' east west down', 'copper', 'strap', s=s)
                if over:
                    put(i, 34.6, 40.6, *sorted((s * 8, s * 11.4)), 5, side + ' east west down up', 'copper', 'strap', s=s)
        if i % 8 == 0:
            for s in (1, -1):
                put(i, 38.4, 44.8, *sorted((s * 8, s * 10.65)), 11, 'south' if s > 0 else 'north', 'copper', 'fan', s=s)
                for j in range(-3, 4):                         # its bow, round a place on the ring's outer edge
                    m = rot(z=-22.5 * j)
                    w = 2 * 9 * math.tan(rad(11.25))
                    put(i, 0, 2.4, 0, 3, w, ('south' if s > 0 else 'north') + ' down', 'copper', 'moon', m=m, j=j, s=s,
                        at=np.array([0, OUT, s * (11.0 + 2 * (STEP - sky_kit.STEP) - STEP * (j % 2) - 1.5)]) + m @ np.array([0, -7.8, 0]))
    return o


def roller():
    """Sixteen sides round the line y = z = 8, side i 22.5 i degrees from the top towards the front."""
    o = []
    for i in range(16):
        m = rot(x=22.5 * i)
        for r0, r1, x, w, faces, tag in ((DRUM - 3, DRUM, 13, 2 * DRUM * math.tan(rad(11.25)), 'up', 'drum'), (DRUM - 1, DRUM + 0.6, 10, 4, 'up north south', 'cleat')):
            e = box(m @ np.array([0, (r0 + r1) / 2, 0]) + (8, 8, 8), (2 * x, r1 - r0, w), m, 'gilt', faces, tag)
            e.i = i
            o.append(e)
    return o


# ------------------------------------------------------------------------------------------------ paint

_holes = sky_kit.holes_of


def holes_of(e, pw, ph):
    if e.tag == 'saddle':                                      # what stands over the strip's middle is cut away
        j, i = np.mgrid[0:ph, 0:pw]
        a, b = ((i + 0.5) / pw - 0.5) * 2 * e.h[0], (0.5 - (j + 0.5) / ph) * 2 * e.h[1]
        P = e.c + a[..., None] * e.m[:, 0] + b[..., None] * e.m[:, 1]
        P = large(P, e.base) if hasattr(e, 'base') else P      # what is not built yet is as large as the large gate
        return under(np.abs(P[..., 0] - 8), P[..., 1]) < 1.8
    if e.tag == 'strap' and ph > (7 * K if hasattr(e, 'base') else 7) or e.tag == 'cleat' and min(pw, ph) > 2:                             # rounded ends
        j, i = np.mgrid[0:ph, 0:pw]
        end = (j == 0) | (e.tag == 'cleat') & (j == ph - 1) if e.tag == 'strap' else (i == 0) | (i == pw - 1)
        side = (i == 0) | (i == pw - 1) if e.tag == 'strap' else (j == 0) | (j == ph - 1)
        return end & side
    return _holes(e, pw, ph)


sky_kit.holes_of = holes_of


class Gate(Thing):
    def soft_(self, P, cell, share):
        q = [np.floor(P[..., i] / c) for i, c in enumerate((cell[0], cell[1], cell[0]))]
        v = (q[0].astype(np.int64) * 73856093) ^ (q[1].astype(np.int64) * 19349663) ^ (q[2].astype(np.int64) * 83492791) ^ (self.seed * 2654435761)
        r = ((v >> 5) & 0xFFFF) / 65535.0
        return np.where(r < share, 1.0, 0.0) - np.where(r > 1 - share, 1.0, 0.0)

    def paint(self):
        cv, Q, N, m = self.cv, self.cv.pos, self.cv.nrm, self.cv.mask                                    # Q: where a texel lies; P: there on the large gate
        P, p = large(Q, self.base), 1 / K                                                                # p: a texel's width there
        pad = self.els + [None]
        get = lambda f, none: np.array([none if e is None else f(e) for e in pad])[cv.owner]
        tags = np.array([e.tag for e in self.els] + [''], object)[cv.owner].astype(str)
        C, M, H = large(get(lambda e: e.c, np.zeros(3)), self.base), get(lambda e: e.m, np.eye(3)), get(lambda e: e.h / K, np.ones(3))
        L = np.einsum('...i,...ij->...j', P - C, M)            # from the element's middle, along its own axes
        F = np.einsum('...i,...ij->...j', N, M)                # which of its own sides this is
        row, col, fh, fw = cv.face_rc()
        is_ = lambda *t: np.isin(tags, t)
        soft = lambda cell, share, k=0: self.soft_(Q + 7.3 * k, cell, share)
        x, y, z = P[..., 0] - 8, P[..., 1], P[..., 2] - 8
        self.cut = np.zeros(m.shape, bool)
        for r in self.rects:
            h = sky_kit.holes_of(self.els[r.cube.idx], r.pw, r.ph)
            if h is not None:
                self.cut[r.py:r.py + r.ph, r.px:r.px + r.pw] = h

        def put(ramp, where, level):
            cv.paint_ramp(fine(ramp), m & where, 0, np.round(2 * np.broadcast_to(level, m.shape) + 1e-6).astype(int))

        a, b = Q[..., 0] + 0.35 * Q[..., 2], Q[..., 1] + 0.2 * Q[..., 2]
        v = np.sin(a * 0.19 + 1.1) + np.sin(b * 0.23 + 0.4) + np.sin((a + b) * 0.13 + 2.6) + np.sin((a - 1.3 * b) * 0.17 + 0.9) + 0.35 * soft((3, 2), 0.3)

        def bronze(where, level, ramp=COPPER, least=1.95):
            put(ramp, where, level)
            put(mix(ramp, GREEN), where & (v > least - 0.5), level)
            put(GREEN if ramp is COPPER else mix(ramp, GREEN, 0.8), where & (v > least), level)

        grain = 0.5 * soft((5, 3), 0.15, 2)
        lit = 3.7 + 1.45 * N[..., 1] + 0.4 * np.abs(N[..., 2]) - 0.35 * np.abs(N[..., 0])                 # light from above
        south = F[..., 2] > 0.9
        # ---- the stone: one tone a side, a lighter one along its edges, soft wide patches
        n = N
        plain = 3.55 + 1.75 * n[..., 1] + 0.85 * n[..., 2] - 0.15 * np.abs(n[..., 0])
        s = plain + 0.5 * soft((9, 5), 0.13)
        w = is_('saddle')
        d = under(np.abs(x), y)
        put(STONE, w, s - np.select([d < THICK + p, d < THICK + 2 * p], [1.2, 0.5], 0) - np.select([y < 12 + p, y < 12 + 2 * p], [1.0, 0.5], 0) + np.where(np.abs(x) > xs(y) - CUT - p, 0.6, 0))
        put(STONE, is_('edge'), s + np.where(south, 0.65 + np.where((col > 0) & (col < fw - 1), 0.7, 0.2) - np.where(y < 12 + p, 0.9, 0), 0))
        put(STONE, is_('flank'), s - np.where(np.abs(z) > zf(y) - CUT - p, -0.6, 0))
        put(STONE, is_('crown'), s + np.where(south, 0.3, -0.3))
        put(STONE, is_('top'), s - 0.8)
        w = is_('knob')
        put(STONE, w, s - np.where(y < 42.2 + p, 0.9, 0) + np.where((F[..., 2] > 0.9) & (np.abs(n[..., 0]) > 0.3), 0.5, 0))
        w = is_('base')
        put(STONE, w, s - 0.8 + np.where((np.abs(n[..., 1]) < 0.5) & (row == 0), 0.9, 0) - np.where((y < 6 + p) & (np.abs(n[..., 1]) < 0.5), 0.8, 0))
        w = is_('slab')
        up = P - (8, 0, 8) - get(lambda e: np.array(getattr(e, 'mid', (0.0, 0, 0)), float), np.zeros(3))
        high = np.einsum('...i,...i->...', up, get(lambda e: np.array(getattr(e, 'up', (0.0, 1, 0)), float), np.zeros(3)))
        out = np.maximum(np.maximum(np.abs(z), high), (np.abs(z) + high) / math.sqrt(2))
        q = np.hypot(z, y - 6.0)                               # the small round niche low in its middle
        put(STONE, w & south, s - 0.5 + np.where(out > SLAB[0] - p, 0.9, 0) - np.where(y < 6.2 + p, 0.7, 0) + np.select([q < 8, q < 8 + p], [0.8, -1.0], 0))
        put(STONE, w & ~south, s - 0.3)
        w = is_('bow')
        up = F[..., 1] > 0.9
        put(PALE, w & up, plain + 0.7 + np.where(np.abs(L[..., 0]) > H[..., 0] - p, 0.7, 0))
        put(PALE, w & ~up, plain - 0.5)
        put(STONE, is_('dome'), plain + 0.25 * soft((9, 5), 0.13) - np.where((row == 0) & (np.abs(x) < 19), 1.0, 0))
        put(STONE, is_('toe'), plain - 0.6 + np.where((F[..., 1] > 0.9) & (np.abs(x) > 27), 0.9, 0))
        # ---- its bronze
        w = is_('strip')
        k = np.array([getattr(e, 'piece', 0) for e in self.els] + [0])[cv.owner]
        d = under(np.abs(x), y)
        top, edge = np.abs(H[..., 2] * 2 - THICK) < 0.01, np.abs(H[..., 1] * 2 - 2.12) < 0.02
        bronze(w & top & south, 4.9 + 0.6 * N[..., 1] + grain, GILT, 2.2)
        bronze(w & edge & south, 6.0 + 0.7 * N[..., 1] + 0.5 * grain, GILT, 2.6)
        bronze(w & ~top & ~edge & south, 4.4 + 0.8 * N[..., 1] + grain + np.select([d > THICK - p, d > THICK - 2 * p], [-2.2, -0.7], 0), GILT, 2.2)
        bronze(w & ~south, 3.6 + N[..., 1], GILT, 9)
        w = is_('collar')
        bronze(w, 0.75 * lit + 1.2 + grain + np.where(np.abs(x) > 47, 0.8, 0) - np.where(y < 42.2 + p, 1.0, 0), GILT, 2.3)
        w = is_('foot', 'sill', 'bar')
        side = np.abs(N[..., 1]) < 0.5
        bronze(w & side, lit + 0.1 + grain + np.where((row == 0) & (fh > 2), 1.7, np.where((row == fh - 1) & (fh > 3), -0.9, 0)), FOOT, 1.7)
        bronze(w & ~side, lit - 0.5 + 0.5 * grain, FOOT, 1.7)
        # ---- what turns: no light from one side, for it goes round with it
        r_ = L[..., 1] + get(lambda e: float(np.linalg.norm((large(e.c, self.base) - (8, YC, 8))[:2])), 0.0)
        flat = np.abs(N[..., 2]) > 0.9
        w = is_('band')
        bronze(w & flat, 3.8 + grain + np.select([r_ > OUT - p, r_ < BAND + p], [0.9, 1.8], 0), BRONZE, 2.0)
        bronze(w & (F[..., 1] > 0.9), 3.6 + grain + np.select([np.abs(z) > RAISED - 0.2 - p, np.abs(np.abs(z) - 6) < 0.6 * p], [1.5, -1.3], 0), BRONZE, 2.0)
        put(BRONZE, w & (F[..., 1] < -0.9), 1.6)
        w = is_('plate')
        bronze(w, 3.2 + grain + np.select([r_ > BAND - p, r_ < RIM + p], [-1.3, 0.9], 0), BRONZE, 2.2)
        w = is_('strap')
        i = np.array([getattr(e, 'i', 0) for e in self.els] + [0])[cv.owner]
        old = np.where((i // 2) % 2 == 0, r_ > 34.5, r_ < 36.5) & (np.abs(L[..., 0]) < 1.6)
        lv = 4.2 + np.where(np.abs(L[..., 0]) > 1.6, 0.9, 0) + np.where(r_ > 39.4, 0.9, 0) + 0.5 * grain
        put(BRONZE, w & flat, lv)
        put(mix(BRONZE, GREEN, 0.7), w & flat & old, lv - 0.1)
        put(BRONZE, w & ~flat, 2.2)
        put(BRONZE, w & (F[..., 1] < -0.9), 4.0)                                                          # its end by the gold, as bright as the ring round it
        put(BRONZE, is_('fan'), 4.1 + grain)
        w = is_('moon')
        put(BRONZE, w & flat, 5.1 + np.where(L[..., 1] > 0.3, -1.4, 0.5))
        put(BRONZE, w & ~flat, 2.4)
        w = is_('wall')
        q, belt = np.abs(L[..., 0]), (i % 2 == 0) & (np.abs(z) < 5.6)                                    # every other side carries a belt
        patch = np.where((i // 2) % 2 == 0, np.abs(z - 3) < 2, np.abs(z + 2) < 2)
        put(GOLD, w, np.where(belt, np.select([q < 4 - 2 * p, q < 4 - p], [4.9 - 1.0 * patch, 6.2], 3.5), 4.6 + 0.5 * soft((7, 5), 0.12) - np.where(np.abs(z) > 5.6, 0.9, 0)))
        w = is_('rim')
        sg = np.where(N[..., 2] > 0, 1, -1)
        put(GOLD, w, np.select([row * 0 + L[..., 1] < -1, L[..., 1] < 0, L[..., 1] < 1], [6.9, 5.8, 4.6], 2.9) + 0.0 * sg)
        # ---- the rollers
        r0 = np.abs(L[..., 2])
        w = is_('drum')                                        # under each cleat a shadow, and none where its sides meet
        bronze(w, 4.2 + 0.7 * grain - np.where((L[..., 2] > 2) & (np.abs(x) < 9.5), 1.2, 0) - np.where(np.abs(x) > 11.6, 1.0, 0), GILT, 2.6)
        w = is_('cleat')
        up = F[..., 1] > 0.9
        end = np.where(i % 2 == 0, x, -x)
        old = np.where(i % 4 < 2, (end > 3) & (end < 9), (end > -6) & (end < 0)) & (r0 < 1)
        lv = 4.6 + np.select([L[..., 2] < -1, L[..., 2] > 1], [1.5, -0.4], 0) + np.where(np.abs(x) > 9, 0.6, 0)
        put(GILT, w & up, lv)
        put(mix(GILT, GREEN, 0.6), w & up & old, lv - 0.4)
        put(GILT, w & ~up, 2.2)
        cv.share_horizontal(0.45, 0.05, self.seed, m)


# ------------------------------------------------------------------------------------------------ the light

def light(n=128, seed=11):
    """The golden haze, one picture for the pane before the ring and the one behind it: clear in the middle, thickest where the ring
    begins, thinning out over the ring with an uneven edge. It turns slowly against the ring, so the edge seems to waver."""
    y, x = np.mgrid[0:n, 0:n] + 0.5 - n / 2
    r, a = np.hypot(x, y), np.arctan2(x, -y)
    edge = 40 + 2.4 * np.sin(3 * a + 0.6) + 1.8 * np.sin(5 * a + 2.1) + 1.2 * np.sin(8 * a + 4.0)
    q = (np.floor(x / 4).astype(np.int64) * 73856093) ^ (np.floor(y / 3).astype(np.int64) * 19349663) ^ (seed * 83492791)
    v = ((q >> 5) & 0xFFFF) / 65535.0 - 0.5
    inner = np.clip((r - 13) / 14.5, 0, 1) ** 1.6 * 0.50
    outer = np.clip(1 - (r - 28.5) / (edge - 28.5), 0, 1) ** 0.85 * 0.56
    al = np.where(r < 28.5, inner, outer)
    al = np.where(al > 0.02, al + 0.07 * v * (al < 0.45), 0)
    al = np.round(np.clip(al, 0, 0.6) * 12.5) / 12.5             # steps, no smooth run
    al = np.where((al > 0) & (al < 0.11), 0.11, al)              # what is thinner than a tenth is not drawn
    warm = np.clip((r - 27) / 14, 0, 1)[..., None]
    c = np.array([255, 221, 92]) * (1 - warm) + np.array([240, 170, 48]) * warm
    c = np.round(c / 6) * 6
    return np.dstack([np.clip(c, 0, 255), al * 255]).astype(np.uint8)


STAR = ("....1....", "....1....", "....2....", "...131...", "112343211", "...131...", "....2....", "....1....", "....1....")


SPARKS = (255, 226, 130), (255, 204, 96), (255, 170, 92), (255, 128, 196), (255, 238, 170)


def star():
    """A small star with four points, 16 px a cell, once in each colour: mostly gold, one orange, one pink. Its middle is nearly white."""
    v = np.array([[0 if c == '.' else int(c) for c in w] for w in STAR])
    o = np.zeros((16, 128, 4), np.uint8)
    for i, c in enumerate(SPARKS):
        k = (v == 4)[..., None] * 0.75
        o[:, 16 * i:16 * i + 16, :3] = c
        o[3:12, 16 * i + 3:16 * i + 12] = np.dstack([np.array(c) * (1 - k) + 255 * k, np.array([0, 120, 190, 235, 255])[v]])
    return o


# ------------------------------------------------------------------------------------------------ put together

def lend_ring(els):
    """{(element, side): (whose texels, which side)}: the ring's three thirds are alike, and its back is like its front."""
    first, out = {}, {}
    for e in els:
        key = (e.tag, e.i % 8, getattr(e, 'j', 0), getattr(e, 's', 1))
        if key not in first:
            first[key] = e
    for e in els:
        for f in e.faces:
            o, g = first[e.tag, e.i % 8, getattr(e, 'j', 0), 1 if getattr(e, 's', 1) else 1], f
            if f == 'north':
                g = 'south'
            if e.tag == 'band' and f == 'down':
                o = first['band', 0, 0, 1]
            if e.tag == 'strap' and f in ('east', 'west', 'up', 'down'):
                g = 'up' if f in ('up', 'down') else 'east'
            if o is not e or g != f:
                out[id(e), f] = (o, g)
    return out


def lend_roller(els):
    out, first = {}, {}
    for e in els:
        k = (e.tag, e.i % (4 if e.tag == 'cleat' else 8))
        first.setdefault(k, e)
        for f in e.faces:
            g = 'south' if f in ('north', 'south') else f
            if first[k] is not e or g != f:
                out[id(e), f] = (first[k], g)
    return out


def sheet(name, els, lent, seed, base):
    """Every side's texels in one picture: {(element, side): uv}, the thing."""
    all_ = {id(e): list(e.faces) for e in els}
    need = {(id(o), g) for (k, f), (o, g) in lent.items()}
    for e in els:
        e.faces = [f for f in all_[id(e)] if (id(e), f) not in lent]
        e.faces += [g for (k, g) in need if k == id(e) and g not in e.faces]
    t = Gate(name, [], seed=seed)
    t.els, t.base = [e for e in els if e.faces], base
    keep, sky_kit.drop_unseen = sky_kit.drop_unseen, lambda q: q
    t.bake()
    sky_kit.drop_unseen = keep
    uv = {(id(e), f): t.uv[n, f] for n, e in enumerate(t.els) for f in e.faces}
    for e in els:
        e.faces = all_[id(e)]
    for (k, f), (o, g) in lent.items():
        uv[k, f] = uv[id(o), g]
    return uv, t


FLOOR, AXLES = (8.0, 0.0, 8.0), (8.0, 8.0, 8.0)                 # what a gate, and a roller by itself, is made smaller from


def make():
    half = body()
    still = half + turned(half)
    ring_, rolls = ring(), roller()
    # what turns hides what lies behind it at every moment: the round of the ring, the rollers in their houses
    stand = [El(e.c, 2 * e.h, e.m, e.mat, ' '.join(e.faces), e.trim, 'hide') for e in ring_]
    for s in (1, -1):
        for e in rolls:
            c = El(e.c + np.array([0, AXLE[0] - 8, s * AXLE[1]]), 2 * e.h, e.m, e.mat, ' '.join(e.faces), None, 'hide')
            stand.append(c)
    floor = El((8, -24, 8), (200, 48, 200), None, 'stone', 'up', tag='hide')
    want = {id(e): list(e.faces) for e in still}
    sky_kit.drop_unseen(still + stand + [floor], float(os.environ.get('PPU', 3)))            # PPU=1.5: quicker, for a first look
    for e in still:                                            # a lender keeps what its borrower shows
        if getattr(e, 'of', None) is not None:
            e.of.faces += [f for f in e.faces if f not in e.of.faces]
    for e in still:
        if getattr(e, 'of', None) is not None:
            e.faces = list(e.of.faces)
    uv, sheets = {}, {}
    built(still, FLOOR), built(ring_, FLOOR), built(rolls, AXLES)
    for name, els, lent, seed, base in ((NAME, [e for e in half if e.faces], {}, 5, FLOOR), (NAME + '_ring', ring_, lend_ring(ring_), 3, FLOOR),
                                        (NAME + '_roller', rolls, lend_roller(rolls), 4, AXLES)):
        u, sheets[name] = sheet(name, els, lent, seed, base)
        uv |= u
    for e in still:
        if getattr(e, 'of', None) is not None:
            for f in e.faces:
                uv[id(e), f] = uv[id(e.of), f]
    return [e for e in still if e.faces], ring_, rolls, uv, sheets


SMALL = 0.698
# the cells of the block in the order of its part numbers, as in LabyrinthStabilizingGateBlock: how far it reaches to either side, by |z| and y
WIDE = ((4, 4, 3, 3, 2, 2), (4, 3, 3), (2,))
SMALL_WIDE = ((3, 3, 2, 2), (3, 2), (1,))


def parts():
    wide = WIDE if K == 1 else SMALL_WIDE
    return [(x, y, z) for y in range(len(wide[0])) for z in range(-2, 3) if y < len(wide[abs(z)]) for x in range(-wide[abs(z)][y], wide[abs(z)][y] + 1)]


def models(els, uv):
    """{cell: model json}: each element in the nearest cell that can hold it."""
    out = {}
    for e in els:
        for c in sorted((q for q in parts() if q[1] < 4), key=lambda c: (np.abs(e.c - (8, 8, 8) - 16 * np.array(c)).max().round(3), c)):
            j = e.json(c)
            if all(-16 <= v <= 32 for v in j['from'] + j['to']):
                break
            j = sky_kit.within(j)
            if j:
                break
        else:
            raise SystemExit(f'no cell holds {e.tag} {e.c} {e.h}')
        j['faces'] = {f: {'uv': [num(v, 4) for v in uv[id(e), f]], 'texture': '#0'} for f in e.faces}
        if 'NAMES' in os.environ:
            j['name'] = e.tag
        out.setdefault(c, []).append(j)
    return {c: {'ambientocclusion': False, 'render_type': 'minecraft:cutout', 'textures': {'0': f'mcslime:block/{NAME}', 'particle': f'mcslime:block/{NAME}'}, 'elements': v} for c, v in out.items()}


def part(els, uv, name, mid, k=0.25):
    """What turns, a quarter of its size, its middle at 8 8 8: a renderer draws it four times as big."""
    o = []
    for e in els:
        c, h = 8 + k * (e.c - np.array(mid)), k * e.h
        j = {'from': [num(v, 5) for v in c - h], 'to': [num(v, 5) for v in c + h]}
        t = [num(v) for v in sky_kit.euler(e.m)]
        if any(t):
            j['rotation'] = {'origin': [num(v, 5) for v in c], 'x': t[0], 'y': t[1], 'z': t[2]}
        j['faces'] = {f: {'uv': [num(v, 4) for v in uv[id(e), f]], 'texture': '#all'} for f in e.faces}
        if 'NAMES' in os.environ:
            j['name'] = e.tag
        o.append(j)
    return {'textures': {'all': f'mcslime:block/{name}', 'particle': f'mcslime:block/{NAME}'}, 'elements': o}


def state(there):
    """Which model each part shows; there: the cells that have one."""
    out = {}
    for y, facing in enumerate(('south', 'west', 'north', 'east')):
        for n, c in enumerate(parts()):
            out[f'facing={facing},part={n}'] = {'model': f'mcslime:block/{NAME}/' + (cell_name(c) if c in there else 'empty')} | ({'y': 90 * y} if y and c in there else {})
    return {'variants': out}


def cell_name(c):
    return 'c_{}_{}_{}'.format(*c).replace('-', 'm')


def item(still, ring_, rolls, uv, k=0.125):
    """The whole gate in one piece, an eighth of its size: a model may not reach past -16..32 px. Of the rollers only what stands over the floor."""
    o, mid = [], np.array([8, 46 * K, 8])
    away = [np.array([0, AXLE[0] * K - 8, s * AXLE[1] * K]) for s in (1, -1)]
    for es, tex, by in [(still, '#0', [np.zeros(3)]), (ring_, '#ring', [np.zeros(3)]), (rolls, '#roller', away)]:
        for d in by:
            for e in es:
                if tex == '#roller' and (e.c + d)[1] < 0:
                    continue
                c, h = 8 + k * (e.c + d - mid), k * e.h
                j = {'from': [num(v, 5) for v in c - h], 'to': [num(v, 5) for v in c + h]}
                t = [num(v) for v in sky_kit.euler(e.m)]
                if any(t):
                    j['rotation'] = {'origin': [num(v, 5) for v in c], 'x': t[0], 'y': t[1], 'z': t[2]}
                j |= {'shade_direction_override': 'up'} | ({'light_emission': 15} if e.skin == 'gold' else {})
                j['faces'] = {f: {'uv': [num(v, 4) for v in uv[id(e), f]], 'texture': tex} for f in e.faces}
                o.append(j)
    show = lambda turn, up, size: {'rotation': turn, 'translation': [0, up, 0], 'scale': [size] * 3}
    return {'gui_light': 'front', 'display': {'gui': show([12, 25, 0], 0, 0.84), 'ground': show([0, 0, 0], 3, 0.6), 'fixed': show([0, 180, 0], 0, 1.0),
                        'thirdperson_righthand': show([75, 45, 0], 2.5, 0.6), 'firstperson_righthand': show([0, 45, 0], 0, 0.6)},
            'textures': {'0': f'mcslime:block/{NAME}', 'ring': f'mcslime:block/{NAME}_ring', 'roller': f'mcslime:block/{NAME}_roller', 'particle': f'mcslime:block/{NAME}'}, 'elements': o}


def files(made):
    still, ring_, rolls, uv, sheets = made
    out = {f'textures/block/{n}.png': t.rgba for n, t in sheets.items()} | ({f'textures/effect/{NAME}_light.png': light(), f'textures/effect/{NAME}_star.png': star()} if K == 1 else {})
    cells = models(still, uv)
    for c, m in cells.items():
        out[f'models/block/{NAME}/{cell_name(c)}.json'] = m
    out[f'models/block/{NAME}/empty.json'] = {'textures': {'particle': f'mcslime:block/{NAME}'}}
    out[f'blockstates/{NAME}.json'] = state(cells)
    out[f'models/item/{NAME}.json'] = item(still, ring_, rolls, uv)
    out[f'items/{NAME}.json'] = {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{NAME}'}}
    mid = (8, K * YC, 8)
    out[f'models/part/{NAME}_ring.json'] = part([e for e in ring_ if e.skin != 'gold'], uv, NAME + '_ring', mid)
    out[f'models/part/{NAME}_gold.json'] = part([e for e in ring_ if e.skin == 'gold'], uv, NAME + '_ring', mid)
    out[f'models/part/{NAME}_roller.json'] = part(rolls, uv, NAME + '_roller', (8, 8, 8))
    return out


def of_size(k):
    """The files of the gate built k times as large as the large one, and what they are made of."""
    global NAME, K, STEP
    NAME, K, STEP = 'labyrinth_stabilizing_gate' + ('' if k == 1 else '_small'), k, sky_kit.STEP / k      # faces lie as far apart in either size
    made = make()
    return files(made), made


if __name__ == '__main__':
    all_ = {}
    for k in (1.0, SMALL):
        if '--small' in sys.argv and k == 1:
            continue
        fs, made = of_size(k)
        all_ |= fs
        for n, t in made[4].items():
            print(f'{n}: {t.tw}x{t.th} ({t.area():.0%} full)')
        for k in ('models/block/', *(n for n in fs if n.startswith(('models/part', 'models/item')))):
            ms = [m for n, m in fs.items() if n.startswith(k) and 'elements' in m]
            print(f'  {k:52} {sum(len(m["elements"]) for m in ms)} elements, {sum(len(e["faces"]) for m in ms for e in m["elements"])} faces, {len(ms)} models')
        for what, es in (('still', made[0]), ('ring', made[1]), ('roller', made[2])):
            bad = flicker(es)
            print(f'  {what}: {len(bad)} pairs of faces that would flicker', [(es[i].tag, f, es[j].tag, g, d, q) for i, f, j, g, d, q in bad[:14]])
    if save(all_, sys.argv[sys.argv.index('--to') + 1] if '--to' in sys.argv else None) and '--check' in sys.argv:
        raise SystemExit(1)
