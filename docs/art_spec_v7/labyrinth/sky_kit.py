"""Shared by build_sky_lamps.py, build_copper_gate.py and build_round_corners.py: boxes in round and slanted shapes -> one atlas
-> block models.

A thing is a list of El (a box: middle, half sizes, turn, material, the faces drawn), in px round the upright line x = z = 8 of
its lowest cell, its front to +z. Sizes are whole px (16 texels a block); only the places and turns are free. Every drawn face
has its own spot in the atlas (tools/ssbrush_baker.py) and is painted once, unturned, with its light in it: the crystal lights
the stone round it, which the game's light by the axes cannot do and which would differ between the 16 ways a lamp can face.
So the models carry shade_direction_override up. The turned models (22.5, 45, -22.5 degrees) share the atlas.
"""
import json
import math
import sys
from pathlib import Path

import numpy as np

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / 'tools'))
import ssbrush_baker as sb  # noqa: E402

ASSETS = ROOT / 'src' / 'main' / 'resources' / 'assets' / 'mcslime'
AX = np.array([8.0, 0.0, 8.0])                    # the line everything turns round
STEP = 0.2                                        # px between the level faces of neighbours
T16, T8 = math.tan(math.radians(11.25)), math.tan(math.radians(22.5))


def hexes(*h):
    return [tuple(int(c[i:i + 2], 16) / 255 for i in (1, 3, 5)) for c in h]


# dark to light. Stone: labyrinth_sky_smooth's greys, warmer where the crystal lights it (play5 seg_000 1:24, seg_001 0:11).
STONE = hexes('#6a6577', '#7e7987', '#928d98', '#a5a0a8', '#b5b1b8', '#c4c1c8', '#d0ccd0', '#dcd5d4', '#e9dbd0', '#f5dcc6', '#fdd6b4')
# the lamps' feet and holders: a dark purple grey with light edges (r_lamp04 play4 seg_005, r_lamp03 by day play4 seg_005 0:54)
FOOT = hexes('#4b4662', '#5a5472', '#6a6381', '#7b7490', '#8f88a1', '#a59eb3', '#bdb6c6', '#d6cdd6', '#ecdcd6', '#fbe2cc')
# labyrinth_sky_smooth's own five greys with a darker and a lighter end
WALL = hexes('#8f8d96', '#a19fa8', '#b3b1b9', '#c0bdc4', '#c8c6cd', '#d1ced5', '#dad7dd', '#e4e1e6')
# the lamps' dark metal: labyrinth_capsule_lamp's own purples
METAL = hexes('#2b2341', '#352c4f', '#40345a', '#4b3c65', '#594972', '#6a5984', '#7f6d98', '#9a89b0', '#b7a8c8', '#d9b9bd')
# bottom to top of a lit crystal (same frames)
CRYSTAL = hexes('#fff1d3', '#ffe4bb', '#ffd5a7', '#ffc597', '#feb287', '#f89e79', '#ee896d', '#df7364')
# the light behind a grille, middle to rim (play4 seg_004 2:46)
GLOW = hexes('#fff6d8', '#ffe9b4', '#ffd690', '#fbbd70', '#eda055')
# SR2's bronze in the towers: the geyser's rose copper with the gate photo's browns under it
COPPER = hexes('#4f3638', '#664643', '#7d574e', '#966a5b', '#ad7d69', '#c49178', '#d8a98b', '#ebc5a4', '#f8dfc0')
PATINA = hexes('#4a3a38', '#565047', '#646456', '#737865', '#848c75', '#97a187', '#adb69b', '#c6ccb2', '#dfe0c8')

# material: (ramp, tones above or below the ramp's fourth, how much the crystal lights it, a step's light upper edge, how much
# darker its sides are than its front)
MATS = {'wall': (WALL, 0.3, 4.0, 0.6, 0.0), 'stone': (STONE, -1.1, 4.8, 0.6, 1.3), 'foot': (FOOT, -1.2, 4.2, 2.6, 0.5), 'metal': (METAL, -0.7, 3.4, 1.2, 0.35),
        'copper': (COPPER, -0.2, 3.4, 0.9, 0.35), 'patina': (PATINA, 0.0, 3.0, 0.9, 0.35)}


def fine(ramp):
    """The ramp with a half step between every two tones: soft patches differ by one of these, edges by two or more."""
    out = [ramp[0]]
    for a, b in zip(ramp, ramp[1:]):
        out += [tuple((u + v) / 2 for u, v in zip(a, b)), b]
    return out


def rot(x=0.0, y=0.0, z=0.0):
    return sb.rot_matrix('z', z) @ sb.rot_matrix('y', y) @ sb.rot_matrix('x', x)


def euler(m):
    """x, y, z in degrees with m = Rz Ry Rx, the game's order."""
    y = math.asin(max(-1.0, min(1.0, -m[2, 0])))
    if abs(m[2, 0]) > 1 - 1e-9:
        return [math.degrees(math.atan2(-m[1, 2], m[1, 1])), math.degrees(y), 0.0]
    return [math.degrees(v) for v in (math.atan2(m[2, 1], m[2, 2]), y, math.atan2(m[1, 0], m[0, 0]))]


def num(v, d=3):
    v = round(float(v), d) + 0.0
    return int(v) if v == int(v) else v


class El:
    def __init__(self, c, size, m=None, mat='stone', faces='north south east west up down', trim=None, tag=''):
        self.c, self.h = np.array(c, float), np.array(size, float) / 2
        self.m = np.eye(3) if m is None else m
        self.mat, self.faces, self.trim, self.tag = mat, faces.split(), trim, tag
        self.seams = (False, False)                            # its top, its foot: cut there, no light or dark row
        self.ends = None                                       # its ends show only as hairs between neighbours: lit like this side of it
        self.tile = None                                       # another block's texture, laid as on that block's own faces
        self.slip = np.zeros(3)                                # px that texture is moved by, so that the box lies within one of its tiles
        self.deep = 0                                          # px at its back that only the turned models have: they fill a slanted wall's steps
        self.keep = False                                      # shows only through a hair's breadth: drop_unseen must leave it
        self.like = None                                       # hardly shows: its faces take their texels from a face as wide of the elements with this tag
        self.true = False                                      # not whole px wide, and still 16 texels a block: what its faces are wider comes out of their pieces' frames

    def pieces(self, most=32):
        """Itself, or if it stands higher than most px, cut across at multiples of 16 (a model reaches 16 px past its cell)."""
        lo, hi = self.c[1] - self.h[1], self.c[1] + self.h[1]
        if hi - lo <= most or abs(self.m[1, 1] - 1) > 1e-9:
            return [self]
        at = 16 * round((lo + hi) / 32)
        out = []
        for a, b, s in ((lo, at, (True, self.seams[1])), (at, hi, (self.seams[0], True))):
            f = [q for q in self.faces if not (q == 'up' and s[0]) and not (q == 'down' and s[1])]
            e = El((self.c[0], (a + b) / 2, self.c[2]), (2 * self.h[0], b - a, 2 * self.h[2]), self.m, self.mat, ' '.join(f), self.trim, self.tag)
            e.seams, e.deep, e.like, e.keep, e.true = s, self.deep, self.like, self.keep, self.true
            out += e.pieces(most)
        return out

    def json(self, cell=(0, 0, 0), yaw=0.0, shift=0.0, less=0.0):
        """less: px taken off its back."""
        r, h = rot(y=yaw), self.h - np.array([0, 0, less / 2])
        c = r @ (self.c + np.array([0, 0, shift + less / 2]) - AX) + AX - 16.0 * np.array(cell)
        turns = [num(v) for v in euler(r @ self.m)]
        e = {'from': [num(v, 5 if self.true else 3) for v in c - h], 'to': [num(v, 5 if self.true else 3) for v in c + h]}
        axes = [(k, v) for k, v in zip('xyz', turns) if v]
        if axes:
            e['rotation'] = {'origin': [num(v, 5 if self.true else 3) for v in c], **({'axis': axes[0][0], 'angle': axes[0][1]} if len(axes) == 1 else dict(zip('xyz', turns)))}
        if self.mat != 'wall':                                  # what continues a wall is shaded by the game like the wall
            e['shade_direction_override'] = 'up'
        if self.mat in ('crystal', 'glow'):
            e['light_emission'] = 15
        e['faces'] = {f: {} for f in self.faces}
        return e

    def moved(self, by):
        self.c = self.c + np.array(by, float)
        return self


# ------------------------------------------------------------------------------------------------ shapes

def box(x0, x1, y0, y1, z0, z1, mat='stone', faces='north south east west up down', **k):
    return El(((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2), (x1 - x0, y1 - y0, z1 - z0), None, mat, faces, **k)


def arc(yc, r0, r1, z0, z1, angles, mat='stone', faces='south north up down east west', inset=STEP, tag='', x=8.0, step=22.5):
    """Bars round (x, yc) in the thing's own plane, one for every step degrees of angles (from the top towards +x), r0 to r1.
    Every other one (those beside 0, 90, 180 degrees) is inset px thinner at each side, so no two fronts lie in one plane."""
    out = []
    for a in angles:
        d, t, rm = (inset if round(a / step) % 2 else 0.0), math.radians(a), (r0 + r1) / 2
        out.append(El((x + rm * math.sin(t), yc + rm * math.cos(t), (z0 + z1) / 2), (math.ceil(2 * r1 * math.tan(math.radians(step / 2)) - 0.02), r1 - r0, z1 - z0 - 2 * d), rot(z=-a), mat, faces, tag=tag))
        out[-1].ends = (0.0, 0.0, 1.0)
    return out


def staves(r0, r1, y0, y1, n=16, mat='stone', faces='south up', span=112.5, x=8.0, z=8.0, lean=0.0, tag=''):
    """The outside of a round post with n sides, r1 from its middle to its flats: the sides within span of the front.
    lean > 0: the foot stands lean degrees out. Neighbours' tops lie STEP apart; r0 keeps those of every other one apart, and a
    lid fills what is left in the middle (when nothing else hides it, see lid)."""
    turn = 360.0 / n
    w = math.ceil(2 * (r1 + (y1 - y0) * math.tan(math.radians(max(0, lean)))) * math.tan(math.radians(turn / 2)) - 0.12)
    k0 = int(math.floor((span + 1e-6) / turn))
    if ('up' in faces or 'down' in faces) and r0 < w / 2 / math.tan(math.radians(turn)) - 1e-6:
        raise SystemExit(f'staves {r0} {r1}: the tops of every other one overlap, r0 must be {w / 2 / math.tan(math.radians(turn)):.2f} or more')
    out = []
    for k in (range(-k0, k0 + 1) if span < 180 else range(n)):
        e = np.array([0.0, y1, r1])                            # the top edge's middle, which it leans round
        c = e + rot(x=-lean) @ np.array([0.0, (y0 - y1) / 2, (r0 - r1) / 2])
        c = rot(y=k * turn) @ c + np.array([x, -STEP * (k % 2), z])
        out.append(El(c, (w, y1 - y0, r1 - r0), rot(y=k * turn) @ rot(x=-lean), mat, faces, tag=tag))
    return out


def lid(r, y0, y1, mat='stone', x=8.0, z=8.0, up=True, down=False, tag=''):
    """Fills the middle of a ring of staves, 2 STEP lower than their tops."""
    lo, hi = y0 + 2 * STEP * down, y1 - 2 * STEP * up
    return El((x, (lo + hi) / 2, z), (2 * r, hi - lo, 2 * r), None, mat, 'up' * up + ' ' + 'down' * down, tag=tag)


def slant(cut):
    """Whole px along a corner cut off cut px in at 45 degrees, never too short. 2 3.5 5.5 7 8.5 10.5 12 17 come out best."""
    return math.ceil(cut * math.sqrt(2) - 0.05)


def post(r, y0, y1, cut, mat='stone', x=8.0, z=8.0, front=True, back=None, up=True, down=False, tag=''):
    """A square post, r px from its middle to its flat sides, its corners cut off at 45 degrees, cut px in: Minecraft's flat
    sides with a rounded corner. front: only what shows in front of a wall (back: how far behind its middle it reaches)."""
    b = r if back is None else back
    w, h = r - cut, y1 - y0
    ends = (' up' if up else '') + (' down' if down else '')
    out = [box(x - w, x + w, y0, y1, z - (b if front else r), z + r, mat, 'south' + ('' if front else ' north') + ends, tag=tag)]
    if ends:                                                   # side by side, so that the top is one level face but for the corners
        for sx, f in ((-1, 'west'), (1, 'east')):
            out.append(box(min(x + sx * w, x + sx * r), max(x + sx * w, x + sx * r), y0, y1, z - (b if front else w), z + w, mat, f + ends, tag=tag))
    else:
        out.append(box(x - r, x + r, y0, y1, z - (b if front else w), z + w, mat, 'east west', tag=tag))
    d = (2 * r - cut) / math.sqrt(2)
    deep = min(math.ceil(cut / math.sqrt(2)) + (2 if ends else 0), max(1, int(d)))       # its top runs on under its neighbours'
    for i, a in enumerate((-45, 45) if front else (-45, 45, 135, -135)):
        low = (STEP if up else -STEP if down else 0.0) * (1 + i % 2)
        c = rot(y=a) @ np.array([0.0, 0.0, d - deep / 2]) + np.array([x, (y0 + y1) / 2 - low, z])
        out.append(El(c, (slant(cut), h, deep), rot(y=a), mat, 'south' + ends, tag=tag))
    return out


def crystal(y, radii, lengths, n=4, x=8.0, z=8.0, span=180.0, phase=0.0, down=False, core=()):
    """A crystal standing on height y (or hanging from it): tiers of n flat sides, radii[i] from the axis to the flats at the
    tiers' ends, lengths[i] px along each side, so every side is a whole number of texels long. The sides are cut to the
    trapezoids that their neighbours leave them. core: (half width, from, to) of boxes in it that show at the cuts."""
    turn, out, up, h = 360.0 / n, [], -1.0 if down else 1.0, 0.0
    t = 2 * math.tan(math.radians(turn / 2))
    for r0, r1, ln in zip(radii, radii[1:], lengths):
        dy = math.sqrt(ln * ln - (r0 - r1) ** 2)
        lean = math.degrees(math.atan2(r0 - r1, dy)) * up
        w = max(1, math.ceil(max(r0, r1) * t - 0.05))
        w += min(r0, r1) * t < 1 and w % 2 == 0                # a point runs out in one texel in the middle
        for k in range(n):
            a = (k * turn + phase + 180) % 360 - 180
            if abs(a) > span + 1e-6:
                continue
            m = rot(y=a) @ rot(x=-lean)
            c = rot(y=a) @ (np.array([0.0, y + up * (h + dy / 2), (r0 + r1) / 2]) + rot(x=-lean) @ np.array([0, 0, -0.5])) + np.array([x, 0.0, z])
            trim = (r0 * t, r1 * t) if down else (r1 * t, r0 * t)
            out.append(El(c, (w, ln, 1), m, 'crystal', 'south', trim=trim, tag='down' if down else 'up'))
        h += dy
    for half, a, b in core:
        lo, hi = sorted((y + up * a, y + up * b))
        out.append(El((x, (lo + hi) / 2, z), (2 * half, hi - lo, 2 * half), rot(y=phase + turn / 2 + 45), 'crystal',
                      'north south east west ' + ('down' if down else 'up'), tag='down' if down else 'up'))
    return out, y + up * h


def prism(y, w, n, x=8.0, z=8.0, phase=45.0, down=False, tilt=41.0):
    """A thin crystal about n px long standing on height y (or hanging from it): a column w px square that ends in the edge of a
    smaller tilted box, so nothing has to be cut out of its texture."""
    a, up, m, tag = w - 1, -1.0 if down else 1.0, rot(y=phase), 'down' if down else 'up'
    edge = a / 2 * (math.cos(math.radians(tilt)) + math.sin(math.radians(tilt)))
    ln = int(round(n - edge + STEP))
    return [El((x, y + up * ln / 2, z), (w, ln, w), m, 'crystal', 'north south east west ' + tag, tag=tag),
            El((x, y + up * (ln - STEP), z), (a, a, a), m @ rot(x=tilt), 'crystal', tag=tag)]


# ------------------------------------------------------------------------------------------------ what can be seen

CORNER = {'up': (0, 1, 0), 'down': (0, 0, 1), 'south': (0, 1, 1), 'north': (1, 1, 0), 'east': (1, 1, 1), 'west': (0, 1, 0)}    # uv (0, 0)
ALONG_U = {'up': (1, 0, 0), 'down': (1, 0, 0), 'south': (1, 0, 0), 'north': (-1, 0, 0), 'east': (0, 0, -1), 'west': (0, 0, 1)}
ALONG_V = {'up': (0, 0, 1), 'down': (0, 0, -1), 'south': (0, -1, 0), 'north': (0, -1, 0), 'east': (0, -1, 0), 'west': (0, -1, 0)}


def raster(quads, eye, ppu):
    """Which quad shows at each pixel, seen along eye. quads: (corner, along u, along v, normal, holes or None)."""
    f = np.array(eye, float) / np.linalg.norm(eye)
    r = np.cross((0, 1, 0) if abs(f[1]) < 0.99 else (0, 0, -1), f)
    r /= np.linalg.norm(r)
    B = np.array([r, np.cross(f, r), f])
    pts = np.array([[c, c + u, c + v, c + u + v] for c, u, v, _, _ in quads]).reshape(-1, 3) @ B.T
    lo = pts[:, :2].min(0) - 0.5
    w, h = (np.ceil((pts[:, :2].max(0) + 0.5 - lo) * ppu)).astype(int)
    Z, who = np.full((h, w), -1e9), np.full((h, w), -1)
    for i, (c, u, v, n, holes) in enumerate(quads):
        if n @ f < 1e-6:
            continue
        o, eu, ev = B @ c, B @ u, B @ v
        q = (np.array([o, o + eu, o + ev, o + eu + ev])[:, :2] - lo) * ppu
        x0, y0 = np.maximum(0, np.floor(q.min(0))).astype(int)
        x1, y1 = np.minimum((w, h), np.ceil(q.max(0)).astype(int) + 1)
        gx, gy = np.meshgrid((np.arange(x0, x1) + 0.5) / ppu + lo[0] - o[0], (np.arange(y0, y1) + 0.5) / ppu + lo[1] - o[1])
        det = eu[0] * ev[1] - eu[1] * ev[0]
        if abs(det) < 1e-9 or not gx.size:
            continue
        a, b = (gx * ev[1] - gy * ev[0]) / det, (gy * eu[0] - gx * eu[1]) / det
        z = o[2] + a * eu[2] + b * ev[2]
        ok = (a >= 0) & (a <= 1) & (b >= 0) & (b <= 1) & (z > Z[y0:y1, x0:x1])
        if holes is not None:
            H, W = holes.shape
            ok &= ~holes[np.clip((b * H).astype(int), 0, H - 1), np.clip((a * W).astype(int), 0, W - 1)]
        Z[y0:y1, x0:x1][ok] = z[ok]
        who[y0:y1, x0:x1][ok] = i
    return who


def holes_of(e, pw, ph):
    """The texels of a trimmed side that are cut away."""
    if e.trim is None:
        return None
    jj, ii = np.mgrid[0:ph, 0:pw]
    slack = 0.15 if min(e.trim) < 1 else 0.45
    return np.abs(ii + 0.5 - pw / 2) > (e.trim[0] + (e.trim[1] - e.trim[0]) * (jj + 0.5) / ph) / 2 + slack


def within(j):
    """An element's json turned round another point than its middle, so that its box lies in the 48 px a model may reach over, or None:
    only the box that is not yet turned has to."""
    a, b, t = np.array(j['from'], float), np.array(j['to'], float), j.get('rotation')
    if t is None:
        return None
    turns = {'x': 0, 'y': 0, 'z': 0} | ({t['axis']: t['angle']} if 'axis' in t else {k: t[k] for k in 'xyz'})
    m, c, h = rot(**turns), (a + b) / 2, (b - a) / 2
    for o in sorted(np.ndindex(7, 7, 7), key=sum):
        o = 8.0 * np.array(o) - 16
        q = o + m.T @ (c - o)
        if (q - h >= -16).all() and (q + h <= 32).all():
            return j | {'from': [num(v, 4) for v in q - h], 'to': [num(v, 4) for v in q + h], 'rotation': t | {'origin': [num(v) for v in o]}}
    return None


def drop_unseen(els, ppu=3.0):
    """Take off every face that shows from no side at all, and every element left with none."""
    quads, whose = [], []
    for i, e in enumerate(els):
        for f in e.faces:
            s = 2 * e.h
            u, v = e.m @ (s * ALONG_U[f]), e.m @ (s * ALONG_V[f])
            quads.append((e.c + e.m @ (s * (np.array(CORNER[f], float) - 0.5)), u, v, np.cross(v, u) / np.linalg.norm(np.cross(v, u)),
                          holes_of(e, int(round(np.linalg.norm(u))), int(round(np.linalg.norm(v))))))
            whose.append((i, f))
    seen = np.zeros(len(quads), bool)
    for up in (-85, -55, -28, -9, 9, 28, 55, 85):
        for a in range(0, 360, 15):
            t, b = math.radians(up), math.radians(a + up / 7)
            who = raster(quads, (math.cos(t) * math.sin(b), math.sin(t), math.cos(t) * math.cos(b)), ppu)
            seen[np.unique(who[who >= 0])] = True
    for i, e in enumerate(els):
        e.faces = [f for (k, f), s in zip(whose, seen) if k == i and (s or e.keep)]
    return [e for e in els if e.faces]


def tiled(e, f):
    """The uv of an unturned element's face when it carries a whole block's texture. It must lie within one cell."""
    c = e.c + e.slip
    o = 16 * np.floor(c / 16)
    (x0, y0, z0), (x1, y1, z1) = c - e.h - o, c + e.h - o
    uv = {'south': (x0, 16 - y1, x1, 16 - y0), 'north': (16 - x1, 16 - y1, 16 - x0, 16 - y0), 'west': (z0, 16 - y1, z1, 16 - y0),
          'east': (16 - z1, 16 - y1, 16 - z0, 16 - y0), 'up': (x0, z0, x1, z1), 'down': (x0, 16 - z1, x1, 16 - z0)}[f]
    return [num(v) for v in uv]


def flicker(els, near=0.15, least=0.05):
    """Pairs of faces that look the same way, lie within near px of one plane and cover each other by more than least px2, or in one
    plane by any sliver (CoplanarFacesTest): they would flicker. [(element, face, element, face, px apart, px2)]."""
    fs = []
    for i, e in enumerate(els):
        for f in e.faces:
            s = 2 * e.h
            c, u, v = e.c + e.m @ (s * (np.array(CORNER[f], float) - 0.5)), e.m @ (s * ALONG_U[f]), e.m @ (s * ALONG_V[f])
            n = np.cross(v, u)
            fs.append((i, f, n / np.linalg.norm(n), np.array([c, c + u, c + u + v, c + v])))

    def cover(a, b):                                            # area of what two convex outlines share (Sutherland-Hodgman)
        for k in range(4):
            p, d, out = b[k], b[(k + 1) % 4] - b[k], []
            side = lambda q: d[0] * (q[1] - p[1]) - d[1] * (q[0] - p[0])
            for q, r in zip(a, a[1:] + a[:1]):
                sq, sr = side(q), side(r)
                if sq >= 0:
                    out.append(q)
                if sq * sr < 0:
                    out.append(q + (r - q) * sq / (sq - sr))
            a = out
            if len(a) < 3:
                return 0.0
        return abs(sum(q[0] * r[1] - q[1] * r[0] for q, r in zip(a, a[1:] + a[:1]))) / 2

    bad = []
    for x, (i, f, n, p) in enumerate(fs):
        for j, g, m, q in fs[x + 1:]:
            apart = abs((q[0] - p[0]) @ n)
            if n @ m < 0.9999 or apart >= near:
                continue
            u = (p[1] - p[0]) / np.linalg.norm(p[1] - p[0])
            B = np.array([u, np.cross(n, u)])
            a, b = [B @ t for t in p], [B @ t for t in q]
            flip = lambda w: w if sum(s[0] * t[1] - s[1] * t[0] for s, t in zip(w, w[1:] + w[:1])) > 0 else w[::-1]
            area = cover(flip(a), flip(b))
            if area > (least if apart > 0.011 else 1e-5):
                bad.append((i, f, j, g, round(apart, 3), round(area, 4)))
    return bad


# ------------------------------------------------------------------------------------------------ the atlas

def pack(cubes, els):
    """A place of its own for every face, a frame 1 px wide round it, the materials side by side, in the smallest sheet that holds
    them. Where a face ends the game mixes its last texel with the next one in the sheet: that has to be the face's own too."""
    order = {m: i for i, m in enumerate(('wall', 'stone', 'foot', 'copper', 'patina', 'metal', 'glow', 'crystal'))}
    items = [(c, f, *(max(1, int(round(v))) for v in sb.face_size(c, f))) for c in cubes for f in c.faces if not els[c.idx].tile and not els[c.idx].like]
    items.sort(key=lambda t: (order.get(els[t[0].idx].mat, 9), els[t[0].idx].mat, -t[3], -t[2], t[0].idx, t[1]))
    for W, H in ((16, 16), (32, 16), (32, 32), (64, 32), (64, 64), (128, 64), (128, 128), (256, 128), (256, 256)):
        sky, rects = [0] * W, []                                # the lowest free row in each column
        for c, f, w, h in items:
            best = None
            for x in range(W - w - 1):
                y = max(sky[x:x + w + 2])
                if y + h + 2 <= H and (best is None or y < best[0]):
                    best = (y, x)
            if best is None:
                break
            y, x = best
            rects.append(sb.FaceRect(c, f, x + 1, y + 1, w, h))
            sky[x:x + w + 2] = [y + h + 2] * (w + 2)
        else:
            return rects, W, H
    raise SystemExit('too many faces for a 256 x 256 sheet')


class Thing:
    """els, unturned; cells: how many blocks high, the lowest being cell number first; lights: (point, strength), the glow
    for the painter; extra(P, L, N, tags): tones to add, for grooves
    and bands (P in the thing, L from the element's own middle along its own axes); patina(P, tags): where copper has gone green."""

    def __init__(self, name, els, cells=1, lights=(), first=0, seed=1, reach=9.0, extra=None, patina=None):
        self.name, self.cells, self.lights, self.first, self.seed, self.reach, self.extra, self.patina = name, cells, lights, first, seed, reach, extra, patina
        self.els = [q for e in els for q in e.pieces()]

    def bake(self):
        self.els = drop_unseen(self.els)
        cubes = sb.parse_mc_model({'elements': [e.json() for e in self.els]})
        self.rects, self.tw, self.th = pack(cubes, self.els)
        self.cv = sb.ScreenSpaceCanvas(cubes, self.rects, self.tw, self.th)
        self.paint()
        c = self.cv.rgba[..., :3]
        known = self.cv.mask.copy()
        for r in self.rects:                                    # the frame goes on with the face's edge, cut or not
            at = np.s_[r.py - 1:r.py + r.ph + 1, r.px - 1:r.px + r.pw + 1]
            edge = np.ix_(r.py + np.clip(np.arange(-1, r.ph + 1), 0, r.ph - 1), r.px + np.clip(np.arange(-1, r.pw + 1), 0, r.pw - 1))
            c[at], self.cut[at], known[at] = c[edge], self.cut[edge], True
        while not known.all():                                  # the empty places take their neighbours' colour (for far-off mipmaps)
            for ax, d in ((0, 1), (0, -1), (1, 1), (1, -1)):
                k, n = np.roll(known, d, ax), np.roll(c, d, ax)
                new = k & ~known
                c[new], known[new] = n[new], True
        self.rgba = np.dstack([np.clip(np.round(c * 255), 0, 255), np.where(self.cut, 0, 255)]).astype(np.uint8)
        self.uv = {}
        for r in self.rects:
            w, h = sb.face_size(r.cube, r.face) if self.els[r.cube.idx].true else (r.pw, r.ph)
            x, y = r.px + (r.pw - w) / 2, r.py + (r.ph - h) / 2
            self.uv[(r.cube.idx, r.face)] = [num(v, 4) for v in (x / self.tw * 16, y / self.th * 16, (x + w) / self.tw * 16, (y + h) / self.th * 16)]
        for c in cubes:
            e = self.els[c.idx]
            for f in c.faces if e.like else ():
                w, h = (int(round(v)) for v in sb.face_size(c, f))
                r = next(r for r in self.rects if self.els[r.cube.idx].tag == e.like and r.pw == w and r.ph >= h)
                self.uv[(c.idx, f)] = [num(v, 4) for v in (r.px / self.tw * 16, r.py / self.th * 16, (r.px + w) / self.tw * 16, (r.py + h) / self.th * 16)]
        return self

    def soft(self, cell, share):
        """-1, 0 or 1 in soft patches, wider than high, that run on from face to face."""
        P = self.cv.pos + np.array([0.31, 0.17, 0.43]) * (self.seed % 7)
        q = [np.floor(P[..., 0] / cell[0]), np.floor(P[..., 1] / cell[1]), np.floor(P[..., 2] / cell[0])]
        q[0], q[2] = q[0] + (q[1].astype(int) % 2) * 0.0, q[2]
        v = (q[0].astype(np.int64) * 73856093) ^ (q[1].astype(np.int64) * 19349663) ^ (q[2].astype(np.int64) * 83492791) ^ (self.seed * 2654435761)
        r = ((v >> 5) & 0xFFFF) / 65535.0
        return np.where(r < share, 1.0, 0.0) - np.where(r > 1 - share, 1.0, 0.0)

    def paint(self):
        cv, P, N, m = self.cv, self.cv.pos, self.cv.nrm, self.cv.mask
        get = lambda f, none, t=None: np.array([f(e) for e in self.els] + [none], t)[cv.owner]
        mat, tags = get(lambda e: e.mat, '', object), get(lambda e: e.tag, '', object)
        glow = np.zeros(m.shape)
        for p, s in self.lights:
            d = np.array(p, float) - P
            ln = np.linalg.norm(d, axis=-1) + 1e-6
            glow += s * np.clip((d * N).sum(-1) / ln * 0.8 + 0.2, 0, 1) / (1 + (ln / self.reach) ** 2)
        for r in self.rects:
            e = self.els[r.cube.idx]
            if e.ends and r.face in ('east', 'west'):
                N[r.py:r.py + r.ph, r.px:r.px + r.pw] = e.m @ np.array(e.ends)
        row, col, fh, fw = cv.face_rc()
        cut = get(lambda e: e.seams, (True, True))
        side = np.abs(N[..., 1]) < 0.75
        flat = (mat == 'wall')
        base = 3.6 + np.where(flat, 0, 1) * (1.5 * N[..., 1] + 0.45 * N[..., 2]) + np.where(mat == 'foot', 0.25, 0.5) * self.soft((7, 4), 0.16)
        base = base - np.where(side & (row == fh - 1) & (fh >= 4) & ~cut[..., 1], 0.8, 0)
        if self.extra:
            L = np.einsum('...i,...ij->...j', P - get(lambda e: e.c, np.zeros(3)), get(lambda e: e.m, np.eye(3)))
            base = base + self.extra(P, L, N, tags)
        for name, (ramp, off, lit, edge, turned) in MATS.items():
            w = m & (mat == name)
            if w.any():
                lv = base + off - turned * np.abs(N[..., 0]) + lit * glow + np.where(side & (row == 0) & (fh >= 3) & ~cut[..., 0], edge, 0)
                if name == 'foot':                              # the wedge of light down the middle of each step
                    lv = lv + 1.3 * np.clip(1.6 - np.abs(P[..., 0] - 8) / 2.2, 0, 1) * np.clip(1 - (row - 1) / np.maximum(1, 0.7 * fh), 0, 1) * (N[..., 2] > 0.85)
                cv.paint_ramp(fine(ramp), w, 0, np.round(2 * lv).astype(int))
                if name == 'copper' and self.patina:
                    cv.paint_ramp(fine(PATINA), w & self.patina(P, tags), 0, np.round(2 * lv).astype(int))
        warm = np.round(np.clip(glow * 1.5 - 0.1, 0, 1) * 3)[..., None] / 3        # the lamp's own colour on what it lights
        cv.rgba[..., :3] = np.clip(cv.rgba[..., :3] * (1 + warm * (np.array([0.05, -0.03, -0.15]))), 0, 1)
        lamp = fine(CRYSTAL)
        w = m & (mat == 'glow')
        if w.any():
            far = np.hypot(P[..., 0] - 8, P[..., 2] - 8) / 12
            cv.paint_ramp(fine(GLOW), w, 0, np.round(2 * (0.2 + 3.6 * far ** 1.4) + 0.7 * self.soft((3, 3), 0.2)).astype(int))
        self.cut = np.zeros(m.shape, bool)
        tone = N[..., 2] * math.cos(math.radians(40)) - N[..., 0] * math.sin(math.radians(40))     # lighter towards the front's left
        streak = np.sin(col * 1.3 + tone * 9 + self.seed) * 0.22     # columns that run lighter or darker, as in quartz
        for tag in sorted({e.tag for e in self.els if e.mat == 'crystal'}):
            mine = [e for e in self.els if e.mat == 'crystal' and e.tag == tag]
            y0, y1 = min(e.c[1] - e.h[1] for e in mine), max(e.c[1] + e.h[1] for e in mine)
            f = np.clip((P[..., 1] - y0) / (y1 - y0), 0, 1)
            f = 1 - f if tag == 'down' else f                    # a hanging one is lit from its top
            lv = 0.5 + 4.6 * f ** 1.3 - 1.5 * tone * (0.35 + 0.65 * f) + streak - np.where((col == 0) & (fw >= 4), 1.0 * f, 0)
            cv.paint_ramp(lamp, m & (mat == 'crystal') & (tags == tag), 0, np.round(2 * lv).astype(int))
        for r in self.rects:
            h = holes_of(self.els[r.cube.idx], r.pw, r.ph)
            if h is not None:
                self.cut[r.py:r.py + r.ph, r.px:r.px + r.pw] = h
        cv.share_horizontal(0.45, 0.05, self.seed, m & (mat != 'crystal'))

    # -------------------------------------------------------------------------------------------- models

    def models(self, yaws=(0.0, 22.5, 45.0, -22.5), shifts=(0, 0, 0, 0)):
        """{(yaw number, cell): model json}. Each element goes to the cell its middle is in, or the nearest that can hold it.
        shifts: how far it stands out of its cell's back at each yaw, px. Unturned it goes without its elements' deep backs."""
        out = {}
        for i, (yaw, sh) in enumerate(zip(yaws, shifts)):
            cells = {k: [] for k in range(self.cells)}
            for n, e in enumerate(self.els):
                at, less = int(math.floor(e.c[1] / 16)) - self.first, 0 if yaw else e.deep
                for k in sorted(cells, key=lambda q: abs(q - at)):
                    j = e.json((0, k + self.first, 0), yaw, sh, less)
                    if all(-16 <= v <= 32 for v in j['from'] + j['to']):
                        break
                else:
                    raise SystemExit(f'{self.name}: no cell holds element {n} {e.c} {e.h}')
                j['faces'] = {f: {'uv': self.short(n, f, less), 'texture': '#0'} for f in e.faces}
                if 'north' in j['faces'] and j.get('rotation', {'axis': 'z'}).get('axis') == 'z' and j['from'][2] <= 0:
                    j['faces']['north']['cullface'] = 'north'   # hidden by the wall it hangs on
                cells[k].append(j)
            for k, els in cells.items():
                tex = {'0': f'mcslime:block/{self.name}', 'particle': f'mcslime:block/{self.name}'}
                out[(i, k)] = {'ambientocclusion': False, **({'render_type': 'minecraft:cutout'} if self.cut.any() else {}), 'textures': tex, 'elements': els}
        return out

    def short(self, n, f, less):
        """The uv of element n's face f with less px taken off its back."""
        (a, b, c, d), u, v = self.uv[(n, f)], less / self.tw * 16, less / self.th * 16
        return [num(x, 4) for x in {'west': (a + u, b, c, d), 'east': (a, b, c - u, d), 'up': (a, b + v, c, d), 'down': (a, b, c, d - v)}.get(f, (a, b, c, d))]

    def item(self, size=15.0, turn=(12, 25, 0)):
        """The whole thing in one model, made as small as an item: size px at its longest."""
        p = np.concatenate([[e.c + e.m @ (e.h * np.array(s)) for s in np.ndindex(2, 2, 2) for s in [2 * np.array(s) - 1]] for e in self.els])
        lo, hi = p.min(0), p.max(0)
        k, mid, out = size / (hi - lo).max(), (lo + hi) / 2, []
        for n, e in enumerate(self.els):
            c, h = 8 + k * (e.c + np.array([0, 0, e.deep / 2]) - mid), k * (e.h - np.array([0, 0, e.deep / 2]))
            turns = [num(v) for v in euler(e.m)]
            j = {'from': [num(v, 4) for v in c - h], 'to': [num(v, 4) for v in c + h]}
            if any(turns):
                j['rotation'] = {'origin': [num(v, 4) for v in c], 'x': turns[0], 'y': turns[1], 'z': turns[2]}
            if e.mat != 'wall':
                j['shade_direction_override'] = 'up'
            if e.mat in ('crystal', 'glow'):
                j['light_emission'] = 15
            j['faces'] = {f: {'uv': tiled(e, f), 'texture': '#1'} if e.tile else {'uv': self.short(n, f, e.deep), 'texture': '#0'} for f in e.faces}
            out.append(j)
        show = lambda s, turn=(0, 0, 0), up=0: {'rotation': list(turn), 'translation': [0, up, 0], 'scale': [s, s, s]}
        return {'parent': 'minecraft:block/block', 'ambientocclusion': False, **({'render_type': 'minecraft:cutout'} if self.cut.any() else {}),
                'display': {'gui': show(1.0, turn), 'ground': show(0.6, up=3), 'fixed': show(1.0, (0, 180, 0)), 'thirdperson_righthand': show(0.6, (75, 45, 0), 2.5), 'firstperson_righthand': show(0.6, (0, 45, 0))},
                'textures': self.maps(), 'elements': out}

    def maps(self):
        tile = next((e.tile for e in self.els if e.tile), None)
        return {'0': f'mcslime:block/{self.name}', **({'1': f'mcslime:block/{tile}'} if tile else {}), 'particle': f'mcslime:block/{tile or self.name}'}

    def grid(self, cells, yaw=0.0, by=(0, 0, 0), without=''):
        """{cell: model json} for a thing that stands in more than one column: moved by px, then turned round x = z = 8, each
        element in the first of the cells (x, y, z) that can hold it. without: the tag of elements to leave out."""
        out = {tuple(c): [] for c in cells}
        for n, e in enumerate(self.els):
            if without and e.tag == without:
                continue
            c = e.c
            e.c = c + np.array(by, float)
            for k in out:
                j = e.json(k, yaw)
                if all(-16 <= v <= 32 for v in j['from'] + j['to']):
                    break
            else:
                k, j = next(((k, q) for k in out if (q := within(e.json(k, yaw)))), (None, None))
                if j is None:
                    raise SystemExit(f'{self.name}: no cell holds element {n} {e.c} {e.h}')
            e.c = c
            j['faces'] = {f: {'uv': tiled(e, f), 'texture': '#1'} if e.tile else {'uv': self.uv[(n, f)], 'texture': '#0'} for f in e.faces}
            out[k].append(j)
        return {k: {'ambientocclusion': False, **({'render_type': 'minecraft:cutout'} if self.cut.any() else {}), 'textures': self.maps(), 'elements': v} for k, v in out.items()}

    def counts(self):
        return len(self.els), sum(len(e.faces) for e in self.els)

    def area(self):
        return sum(r.pw * r.ph for r in self.rects) / (self.tw * self.th)


def text(d):
    """A json file's text: as usual, but a model's elements and a block state's variants one to a line."""
    row = lambda v: json.dumps(v, ensure_ascii=False)
    out = []
    for k, v in d.items():
        if k == 'elements':
            out.append(' "elements": [\n' + ',\n'.join('  ' + row(e) for e in v) + '\n ]')
        elif k == 'variants':
            out.append(' "variants": {\n' + ',\n'.join(f'  {row(n)}: {row(e)}' for n, e in v.items()) + '\n }')
        else:
            out.append(f' {row(k)}: {row(v)}')
    return '{\n' + ',\n'.join(out) + '\n}\n'


def save(files, assets=None):
    """files: {path under assets/mcslime: a json's dict or a picture's RGBA rows}. With --check on the command line it writes nothing
    and says which files are not as they should be."""
    from PIL import Image
    assets, check, bad = Path(assets or ASSETS), '--check' in sys.argv, []
    for name, d in files.items():
        path = assets / name
        if isinstance(d, dict):
            now = path.read_bytes() if path.exists() else None
            want = text(d).replace('\n', '\r\n').encode('utf-8')
            same = now == want
        else:
            same = path.exists() and np.array_equal(np.array(Image.open(path).convert('RGBA')), d)
        if same:
            continue
        bad.append(name)
        if not check:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(want) if isinstance(d, dict) else Image.fromarray(d).save(path)
    print(f'{len(files)} files, ' + (f'{len(bad)} not up to date: {bad[:5]}' if check else f'{len(bad)} written'))
    return bad
