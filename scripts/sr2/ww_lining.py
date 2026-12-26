"""Round openings of the Waterworks out of turned elements: the block labyrinth_waterworks_lining.

The user's rule: what is round is built of turned elements, not of stairs. The sky zone's labyrinth_round_lining is that for sky stone
and for level tubes; this one is in the Waterworks' own bricks and may slope. A building says where its round openings are (Round), and
for every cell the edge of one runs through this gives a `part` of the block: its flat pieces of the curve, and which 4 px cubes of the
cell are solid. The cells outside are plain blocks, those inside are empty.

The numbers never change: ww_lining_parts.txt has a line for every part there is, in order; what a building needs and is not there yet is
added at the end (open_parts, write). Buildings already saved keep their numbers.

A flat piece is a brick, or a run of them, cut from the walls' own sheets (labyrinth_pale_brick_ctm and so on) pixel for pixel, 16 px
high; the joints are where the pieces meet. The game lights a turned face by its nearest axis, so the light is painted in instead, in
steps of 10 %. Pieces have whole pixels for sizes, a little more than they need, and never two faces in one plane: the stones of a frame
stand 1 and 2 px proud by turns.
"""
import hashlib
import json
import math
import os
import time

import numpy as np
from PIL import Image

NAME = 'labyrinth_waterworks_lining'
STONES = {'pale': 'labyrinth_pale_brick', 'indigo': 'labyrinth_indigo_brick', 'dusk': 'labyrinth_dusk_brick', 'stone': 'labyrinth_stone_brick', 'lilac': 'labyrinth_lilac_brick', 'floor': 'labyrinth_wine_brick'}
BAND = 16                                                       # px, how wide the frame round an opening is; a course of the bricks
SKIN = 3
A = 'src/main/resources/assets/mcslime/'
JAVA = 'src/main/java/com/pryuan/mcslime/block/LabyrinthWaterworksLiningData.java'
LIST = 'scripts/sr2/ww_lining_parts.txt'


def norm(v):
    v = np.array(v, float)
    return v / np.linalg.norm(v)


class Round:
    """One round opening. at: a point of its axis (blocks); along: the axis; r: radius; t0, t1: from, to along the axis, in blocks measured
    along `run` ('x', 'y' or 'z'); half: only the upper half, straight legs below; stone; tone: so much lighter or darker, %; step: degrees a flat piece covers;
    long: a brick's length along the axis, blocks of `run`; solid: 'out' an opening, 'in' something round that stands free"""

    def __init__(self, name, at, along, run, r, t0, t1, step, stone='pale', tone=0, half=True, long=2, solid='out', low=-2.0, glass=False, leg=None, when=None, clip=()):
        self.__dict__.update(locals())
        self.at = np.array(at, float)
        self.u = norm(along)
        self.k = 'xyz'.index(run)
        self.side = norm(np.cross(self.u, (0, 1, 0))) if run != 'y' else np.array((1., 0, 0))
        self.up = np.cross(self.side, self.u) if run != 'y' else np.array((0, 0, 1.))
        if run != 'y' and self.up[1] < 0:
            self.up = -self.up
        self.turned = run != 'y' and abs(self.u[1]) < 1e-9 and abs(self.u[self.k]) < 1 - 1e-9       # level, but not along x or z: its ends are square to it, t0 and t1 are where the axis passes there

    def place(self, p):
        """where along `run` it is"""
        return self.at[self.k] + ((p - self.at) @ self.u) * self.u[self.k] if self.turned else p[..., self.k]

    def kept(self, p, grow=0.0):
        """on the right side of every plane that cuts it off: (n, c) keeps n . p < c"""
        ok = np.ones(p.shape[:-1], bool)
        for n, c in self.clip:
            ok &= p @ np.array(n, float) < c + grow * np.linalg.norm(n)
        return ok

    def reach(self):
        """the corners of a box round it"""
        a, b = (self.at + self.u * ((t - self.at[self.k]) / self.u[self.k]) for t in (self.t0, self.t1))
        m = self.r * 1.2 + .5
        lo, hi = np.minimum(a, b) - m, np.maximum(a, b) + m
        if not self.turned:
            lo[self.k], hi[self.k] = self.t0, self.t1
        if self.half:
            lo[1] = -1e9
        return lo, hi

    def across(self, p):
        """sideways and upward from the axis, blocks"""
        d = p - self.at
        return d @ self.side, d @ self.up

    def within(self, p, grow=0.0):
        a, b = self.across(p)
        t = self.place(p)
        d = np.hypot(a, b)
        if self.half:
            d = np.where(b < 0, np.abs(a) + self.r - (self.leg or self.r), d)
        more = grow if self.turned else 0
        d = (d < self.r + grow) & (t > self.t0 - more) & (t < self.t1 + more)
        if self.clip:
            d &= self.kept(p, grow)
        return d if self.when is None else d & self.when(p[..., 0], p[..., 1], p[..., 2])


# --- which cells ---

def lattice(cells, n):
    """the points of every cell, blocks: n a side, from edge to edge, or the middles of n x n x n cubes if n < 0"""
    v = (np.arange(-n) + .5) / -n if n < 0 else np.linspace(0, 1, n)
    g = np.stack(np.meshgrid(v, v, v, indexing='ij'), -1).reshape(-1, 3)
    return cells[:, None, :] + g[None]


EDGE = np.array([p for p in np.ndindex(9, 9, 9) if 0 in p or 8 in p]) / 8       # a cell's skin: what runs through a cell runs through this


def classify(rounds, others, lo, hi):
    """rounds: the openings; others(p) -> bool: open space with flat sides. (cut, open): cells that need a part, cells the rounds leave empty"""
    cut, inside = set(), set()
    G = np.stack(np.meshgrid(*[np.arange(a, b) for a, b in zip(lo, hi)], indexing='ij'), -1).reshape(-1, 3)
    for o in rounds:
        c = G + .5
        a, b = o.across(c)
        near = np.hypot(a, b) < o.r + 1.2 if not o.half else np.where(b < 0, np.abs(a), np.hypot(a, b)) < o.r + 1.2
        t = c[:, o.k]
        near &= (t > o.t0 - .01) & (t < o.t1 + .01)
        cells = G[near]
        for part in np.array_split(cells, max(1, len(cells) // 400)):
            p = part[:, None, :] + EDGE[None]
            p = p + (part[:, None, :] + .5 - p) * 1e-3
            low, high = part.min(0), part.max(0) + 1
            beside = [q for q in rounds if q is o or q.solid == o.solid and (q.reach()[0] < high).all() and (q.reach()[1] > low).all()]
            hit, most = np.zeros(p.shape[:-1], bool), others(p)
            for q in beside:
                hit |= q.within(p, -.4 / 16)
                hit |= ((q.across(p)[1] > 0) | (not q.half)) & q.within(p, (q.r * (1 / math.cos(math.radians(q.step / 2)) - 1) if q.solid == 'out' else 0) + .06 / 16)     # the flat pieces lie a little outside the circle: no corner of a block may stand out through them
                most |= q.within(p, .15 / 16)
            some, all_ = hit.any(1), most.all(1)
            inside.update(map(tuple, part[all_].tolist()))
            cut.update(map(tuple, part[some & ~all_].tolist()))
    return cut - inside, inside


def solid_bits(cells, open_):
    """{cell: 64 bits, x + 4 y + 16 z} of what is solid, by the middles of its 4 px cubes"""
    out = {}
    cells = sorted(cells)
    for i in range(0, len(cells), 2000):
        c = np.array(cells[i:i + 2000])
        v = (np.arange(4) + .5) / 4
        z, y, x = np.meshgrid(v, v, v, indexing='ij')
        p = c[:, None, :] + np.stack([x, y, z], -1).reshape(-1, 3)[None]
        s = ~open_(p)
        for q, row in zip(c.tolist(), s):
            out[tuple(q)] = sum(1 << j for j in np.flatnonzero(row).tolist())
    return out


# --- bricks ---

COURSES = {}


def courses(stone):
    """the courses 16 px high of a sheet, or the upper 16 px of higher ones: (sheet, y, the columns the joints are in)"""
    if stone not in COURSES:
        found = []
        for v in ('', '_v1'):
            g = np.array(Image.open(f'{A}textures/block/{STONES[stone]}_ctm{v}.png').convert('L'), float)
            rows = g.mean(1)
            low = [y for y in range(128) if rows[y] < rows[(y - 1) % 128] - 4 and rows[y] < rows[(y + 1) % 128] - 4]
            for y0, y1 in zip(low, low[1:]):
                if y1 - y0 == 16:
                    m = g[y0 + 2:y1]
                    found.append((v, y0 + 1, [x for x in range(1, 127) if (m[:, x] < m[:, x + 1] - 3).mean() > .8]))
        assert found, stone
        COURSES[stone] = found
    return COURSES[stone]


FINE = {}


def fine(stone):
    """the rows of a sheet of low courses that have a joint 16 px above another: what is between them fits over and under itself"""
    if stone not in FINE:
        m = np.array(Image.open(f'{A}textures/block/{STONES[stone]}_ctm.png').convert('L'), float).mean(1)
        low = [y for y in range(128) if m[y] < m[(y - 1) % 128] - 2 and m[y] < m[(y + 1) % 128] - 2]
        FINE[stone] = [y + 1 for y in low if y + 16 in low and y % 8 == 7]
        assert FINE[stone], stone
    return FINE[stone]


def brick(stone, w, seed, place=None):
    """a piece w x 16 px, [x0, y0, x1, y1] px, that ends in a joint, and the sheet it is on: one whole brick if there is one so long"""
    if stone in ('indigo', 'stone'):                            # low courses: runs of them, one behind the other along a wall. place: (row, how many along)
        row, along = place or (seed // 3, seed)
        x, y = along % 3 * w, fine(stone)[row % len(fine(stone))]
        return [x, y, x + w, y + 16], ''
    found = [(v, b + 1 - w, y) for v, y, j in courses(stone) for a, b in zip(j, j[1:]) if b - a == w]
    found = found or [(v, b + 1 - w, y) for v, y, j in courses(stone) for b in j if b + 1 >= w]
    v, x, y = found[seed % len(found)]
    return [x, y, x + w, y + 16], v


def uv8(px):
    return [round(v / 8, 4) for v in px]


def light(n, more=0):
    """how bright the game shows a face that looks along n, blended between the axes, in steps of 10"""
    v = n[0] ** 2 * .6 + n[2] ** 2 * .8 + n[1] ** 2 * (1 if n[1] > 0 else .5)
    return max(50, min(100, int(math.floor(v * 10 + more / 10 + .5)) * 10))


# --- elements ---

WAY = {'west': (-1, 0, 0), 'east': (1, 0, 0), 'down': (0, -1, 0), 'up': (0, 1, 0), 'north': (0, 0, -1), 'south': (0, 0, 1)}
PLAIN = {'pale': lambda x0, x1, y0, y1: uv8([76 + x0, 66 + y0, 76 + x1, 66 + y1])}


# which way u and v run on a face: (axis, sign)
RUNS = {'up': ((0, 1), (2, 1)), 'down': ((0, 1), (2, -1)), 'north': ((0, -1), (1, -1)), 'south': ((0, 1), (1, -1)), 'west': ((2, 1), (1, -1)), 'east': ((2, -1), (1, -1))}


def window(f, e, k, a, b, n):
    """the part of a face that lies from a to b px of the box's n along its axis k"""
    assert not (e.get('rotation') == 90 and (f, k) == ('up', 2)), 'not worked out yet: a free round along z'
    if e.get('rotation') == 90 and (f, k) == ('down', 2):       # a brick that lies along z: its picture runs against z
        u0, v0, u1, v1 = e['uv']
        return {**e, 'uv': [round(x, 4) for x in (u0 + (u1 - u0) * (n - b) / n, v0, u0 + (u1 - u0) * (n - a) / n, v1)]}
    if WAY[f][k] or e.get('rotation') or e['texture'] == '#pane':
        return e
    u0, v0, u1, v1 = e['uv']
    U, V = RUNS[f]
    if U[0] == k:
        a, b = (a, b) if U[1] > 0 else (n - b, n - a)
        u0, u1 = u0 + (u1 - u0) * a / n, u0 + (u1 - u0) * b / n
    else:
        a, b = (a, b) if V[1] > 0 else (n - b, n - a)
        v0, v1 = v0 + (v1 - v0) * a / n, v0 + (v1 - v0) * b / n
    return {**e, 'uv': [round(x, 4) for x in (u0, v0, u1, v1)]}


def whole_px(m, Q, size, slack=.01):
    """(corner, origin): a box with whole px for its corner that, turned by Q about the origin, has its middle at m, to a hundredth of a px; None if there is none in reach"""
    size = np.array(size)
    if np.abs(Q - np.eye(3)).max() < 1e-6:
        lo = m - size / 2
        return lo.round(3), None
    ax = np.linalg.svd(np.eye(3) - Q)[2][2]                      # the axis it turns about
    near = np.floor(m - size / 2).astype(int)
    c = near + CLOSE
    c = c[((c >= -16) & (c + size <= 32)).all(1)]
    off = np.abs((m - c - size / 2) @ ax)
    if not len(c) or off.min() > slack:
        return None
    c, off = c[off < max(off.min() + 1e-6, 2e-3)], off.min()
    lo = c[0]
    o = np.linalg.lstsq(np.eye(3) - Q, m - Q @ (lo + size / 2) - (np.eye(3) - Q) @ m, rcond=None)[0] + m
    OFF.append(np.abs(Q @ (lo + size / 2 - o) + o - m).max())
    return lo, o


OFF = [0.0]
CLOSE = np.array(sorted(np.ndindex(21, 21, 21), key=lambda d: sum((v - 10) ** 2 for v in d))) - 10


def about(axis, deg):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return np.array({'x': [[1, 0, 0], [0, c, -s], [0, s, c]], 'y': [[c, 0, s], [0, 1, 0], [-s, 0, c]], 'z': [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[axis])


def euler(Q):
    b = math.asin(max(-1, min(1, -Q[2, 0])))
    if abs(math.cos(b)) < 1e-6:
        return 0.0, math.degrees(b), math.degrees(math.atan2(-Q[0, 1], Q[1, 1]))
    return math.degrees(math.atan2(Q[2, 1], Q[2, 2])), math.degrees(b), math.degrees(math.atan2(Q[1, 0], Q[0, 0]))


def strips(S):
    """a 16 x 16 mask as boxes [y0, y1, x0, x1], 2 px steps upward"""
    boxes = []
    for y in range(0, 16, 2):
        on = np.flatnonzero(S[y] & S[y + 1])
        for run in np.split(on, np.flatnonzero(np.diff(on) > 1) + 1) if len(on) else ():
            x0, x1 = int(run[0]), int(run[-1]) + 1
            last = next((q for q in boxes if q[1] == y and q[2:] == [x0, x1]), None)
            if last:
                last[1] = y + 2
            else:
                boxes.append([y, y + 2, x0, x1])
    return boxes


ROUND_ABOUT = np.array(sorted(np.ndindex(5, 5, 5), key=lambda d: sum((v - 2) ** 2 for v in d))) - 2


class Box:
    """open space with upright sides that stand askew. planes: (n, c) keeps n . p < c; y0, y1: its floor and its ceiling; solid: as for Round"""

    def __init__(self, name, planes, y0, y1, solid='out'):
        self.name, self.y0, self.y1, self.solid = name, y0, y1, solid
        self.planes = [(np.array(n, float) / np.linalg.norm(n), c / np.linalg.norm(n)) for n, c in planes]

    def within(self, p, grow=0.0):
        d = (p[..., 1] > self.y0 - grow) & (p[..., 1] < self.y1 + grow)
        for n, c in self.planes:
            d = d & (p @ n < c + grow)
        return d


class Dome:
    """a quarter of a hollow ball. at: the ball's middle; keep(x, z): which side of it; step: degrees a flat piece covers"""

    def __init__(self, name, at, r, keep, step=6, stone='pale', tone=0):
        self.name, self.at, self.r, self.keep, self.step, self.stone, self.tone, self.solid = name, np.array(at, float), r, keep, step, stone, tone, 'out'
        self.spare = r * (1 / math.cos(math.radians(step / 2)) ** 2 - 1) + .06 / 16      # its flat pieces lie so much outside the ball

    def within(self, p, grow=0.0):
        d = p - self.at
        return ((d ** 2).sum(-1) < (self.r + grow) ** 2) & (d[..., 1] > -1e-6 - grow) & self.keep(p[..., 0], p[..., 2])


class Bowl:
    """the under side of a round basin, solid. at: the middle of its upper edge; r: radius there; deep: down to its lowest point; when: as for Round"""

    def __init__(self, name, at, r, deep, stone='pale', tone=0, when=None):
        self.name, self.at, self.r, self.deep, self.stone, self.tone, self.when, self.solid = name, np.array(at, float), r, deep, stone, tone, when, 'in'

    def reach(self):
        return self.at - (self.r + .5, self.deep + .5, self.r + .5), self.at + (self.r + .5, 0, self.r + .5)

    def within(self, p, grow=0.0):
        d = p - self.at
        a = (np.hypot(d[..., 0], d[..., 2]) / (self.r + grow)) ** 2 + (d[..., 1] / (self.deep + grow)) ** 2 < 1
        a &= d[..., 1] < 1e-6 + max(grow, 0)
        return a if self.when is None else a & self.when(p[..., 0], p[..., 1], p[..., 2])


def sort_cells(shapes, plain, lo, hi):
    """(cut, open) as classify gives, for Rounds and Boxes together. shapes: solid 'in' ones are taken out of the rest; plain(p): open space with sides along the axes"""
    outs, ins = [o for o in shapes if o.solid == 'out'], [o for o in shapes if o.solid == 'in']

    def space(p, grow, flat=False, outs=outs, ins=ins):
        a = np.array(plain(p))
        for o in outs:
            a |= o.within(p, grow + o.spare if flat and isinstance(o, Dome) else grow)
            if flat and isinstance(o, Round):                   # the flat pieces lie a little outside the circle
                a |= ((o.across(p)[1] > 0) | (not o.half)) & o.within(p, o.r * (1 / math.cos(math.radians(o.step / 2)) - 1) + .06 / 16)
        for o in ins:
            a &= ~o.within(p, -grow - (.06 / 16 if flat else 0))
        return a

    lo, hi = np.array(lo), np.array(hi)
    n = (hi - lo) * 2 + 4
    near = np.zeros(n, bool)
    for i in range(n[0]):                                       # half blocks: a cell is looked at if anything changes in it or beside it
        g = np.stack(np.meshgrid([i * .5 + .25 - 1 + lo[0]], np.arange(n[1]) * .5 + .25 - 1 + lo[1], np.arange(n[2]) * .5 + .25 - 1 + lo[2], indexing='ij'), -1)
        near[i] = space(g, 0)[0]
    from scipy import ndimage
    some, all_ = ndimage.maximum_filter(near, 4, origin=-1)[2:-2:2, 2:-2:2, 2:-2:2], ndimage.minimum_filter(near, 4, origin=-1)[2:-2:2, 2:-2:2, 2:-2:2]
    cut, inside = set(), set(map(tuple, (np.argwhere(some & all_) + lo).tolist()))
    look = np.argwhere(some & ~all_) + lo
    look = look[np.lexsort((look[:, 1] // 8, look[:, 2] // 8, look[:, 0] // 8))]
    if not len(look):
        return cut, inside
    corners = np.array(list(np.ndindex(3, 3, 3))) / 2
    for part_ in np.array_split(look, max(1, len(look) // 200)):
        q = part_.min(0) + corners * (part_.max(0) + 1 - part_.min(0))
        far = float(np.linalg.norm(part_.max(0) + 1 - part_.min(0))) / 2 + .2
        mine, theirs = [[o for o in g if getattr(o, 'always', False) or isinstance(o, Round) and not o.turned and ((o.reach()[0] < part_.max(0) + 1.2) & (o.reach()[1] > part_.min(0) - .2)).all() or not (isinstance(o, Round) and not o.turned) and o.within(q, far).any()] for g in (outs, ins)]
        p = part_[:, None, :] + EDGE[None]
        p = p + (part_[:, None, :] + .5 - p) * 1e-3
        a, b = space(p, -.4 / 16, True, mine, theirs).any(1), space(p, .15 / 16, False, mine, theirs).all(1)
        inside.update(map(tuple, part_[b].tolist()))
        cut.update(map(tuple, part_[a & ~b].tolist()))
    return cut, inside


class Lining:
    def __init__(self, cut):
        self.cut = cut
        self.els = {c: [] for c in cut}
        self.lost = []
        self.loose = 0                                          # px a piece may lie beside its place if it fits nowhere else; a building sets it

    def box(self, mid, Q, size, faces, look, halves=2):
        """mid: px, world; Q: columns are the box's own x, y, z; look: where on the surface its cell is sought. Where it came to lie: [(cell, middle)]"""
        mid = np.array(mid, float)
        size = np.array(size, int)
        c0 = np.floor(np.array(look) / 16).astype(int)
        best = None
        for slack in (.01, self.loose) if self.loose else (.01,):
            for d in ROUND_ABOUT:
                c = tuple(int(v) for v in c0 + d)
                if c in self.cut:
                    m = mid - np.array(c) * 16
                    fit = whole_px(m, Q, size, slack) if (m - size / 2 >= -16.01).all() and (m + size / 2 <= 32.01).all() else None
                    if fit:
                        best, (lo, o) = c, fit
                        break
            if best is not None:
                break
        k = int(np.argmax(size))
        if best is None and halves and size[k] > 12:              # too long for any cell near it: in two pieces
            half, at, all_ = int(size[k]) // 2, None, []
            for a, b in ((0, half), (half, int(size[k]))):
                part_ = size.copy()
                part_[k] = b - a
                off = Q[:, k] * ((a + b - size[k]) / 2)
                these = {f: window(f, e, k, a, b, int(size[k])) for f, e in faces.items() if not WAY[f][k] or WAY[f][k] > 0 and b == size[k] or WAY[f][k] < 0 and a == 0}
                push = 0.0
                for _ in range(6):                              # neither half lies quite where it should, and by a hair they may be one over the other
                    got = self.box(mid + off + Q[:, k] * push, Q, part_, these, np.array(look) + off, halves - 1)
                    over = max((size[k] / 2 - (v[1] - w[1]) @ Q[:, k] for v, w in zip(got, at)), default=0) if at else 0
                    if over < 1e-3 or _ == 5:
                        break
                    for c, _m in reversed(got):
                        self.els[c].pop()
                    push += .004
                at = got
                all_ += got
            return all_
        if best is None:
            self.lost.append(tuple(int(v) for v in c0))
            return []
        if o is None and self.loose:                              # one that stands straight, on whole px too
            lo = np.floor(np.array(lo, float) + .5)
        r3 = lambda v: [round(float(x), 3) + 0.0 for x in v]
        e = {'from': r3(lo), 'to': r3(lo + size)}
        if o is not None:
            a = [round(v, 3) + 0.0 for v in euler(Q)]
            on = [i for i in range(3) if abs(a[i]) > 1e-3]
            e['rotation'] = {'origin': r3(o), 'axis': 'xyz'[on[0]], 'angle': a[on[0]]} if len(on) == 1 else {'origin': r3(o), **{'xyz'[i]: a[i] for i in range(3)}}
        e['shade_direction_override'] = 'up'
        e['faces'] = faces
        self.els[best].append(e)
        middle = (lo + size / 2) if o is None else Q @ (lo + size / 2 - o) + o
        return [(best, middle + np.array(best) * 16)]

    def pieces(self, o, hidden=None):
        """the curve itself"""
        n = round(360 / o.step)
        along = o.u
        stretch = 1 / abs(along[o.k])                           # px along the axis for one px of run
        lo, hi = o.t0 * 16, o.t1 * 16
        for i in range(n):
            phi = math.radians((i + .5) * o.step)
            if o.half and math.sin(phi) < 0 or math.sin(phi) < o.low:
                continue
            out = math.cos(phi) * o.side + math.sin(phi) * o.up
            q = o.at + out * o.r
            if o.when is not None and not o.when(q[0], q[1] if o.run != 'y' else (o.t0 + o.t1) / 2, q[2]):
                continue
            if hidden is not None and hidden(o, q):
                continue
            wide = math.ceil(2 * o.r * 16 * math.tan(math.radians(o.step / 2)) - .01)
            slope = abs(along[1]) > 1e-6 and o.run != 'y'
            if o.turned or o.clip:
                lo, hi = o.t0 * 16, o.t1 * 16
                for m_, c_ in o.clip:                           # where this strip meets the plane
                    m_ = np.array(m_, float)
                    way, off = m_ @ along / along[o.k], (c_ - m_ @ (o.at + out * o.r)) * 16
                    if abs(way) < 1e-9:
                        lo, hi = (lo, hi) if off > 0 else (0, 0)
                    elif way > 0:
                        hi = min(hi, o.at[o.k] * 16 + off / way)
                    else:
                        lo = max(lo, o.at[o.k] * 16 + off / way)
                if hi - lo < 1:
                    continue
            if slope:                                           # square to a sloping axis the roof lies further on than the floor
                lo, hi = o.t0 * 16 - out[o.k] * o.r * 16, o.t1 * 16 - out[o.k] * o.r * 16
            L = o.long * 16
            grid = o.long == 2 and not o.glass                  # the joints of all such rounds lie on one grid, so that parts are alike
            k = math.floor(lo / L) - 1 if grid else 0
            while (k * L if grid else lo + k * L) < hi + L:
                a = k * L + (i % 2) * L / 2 if grid else lo + k * L
                b, turn = a + L, k % 2
                k += 1
                a1, b1 = (max(a, lo - 12), min(b, hi + 12)) if slope else (max(a, lo), min(b, hi))      # a sloping one runs on a little into what it ends at
                if b1 - a1 < (13 if slope else 1 if o.turned or o.clip else 1e-6):
                    continue
                n = math.ceil(L * stretch - .01)                # px, the whole brick
                p0, p1 = (int(math.floor((v - a) * stretch + .01)) for v in (a1, b1))
                p1 = n if b1 == b else p1
                mid_t = a + (p0 + p1 - n) / 2 / stretch + L / 2
                base = o.at * 16 + along * ((mid_t - o.at[o.k] * 16) / along[o.k])
                r = o.r * 16 + (turn * .06 if slope or o.turned else 0)     # a brick is a fifth of a px longer than its place: by turns a hair further out
                look = base + out * (o.r * 16 - .6)
                see = -out if o.solid == 'out' else out
                mid = base + out * (r + SKIN / 2 if o.solid == 'out' else r - SKIN / 2)
                if o.run == 'y':                                # courses lie level
                    Q = np.stack([np.cross((0, 1., 0), out), (0, 1., 0), out], 1)
                    size = (wide, p1 - p0, SKIN)
                elif o.run == 'z':
                    Q = np.stack([np.cross(out, along), out, along], 1)
                    size = (wide, SKIN, p1 - p0)
                else:
                    Q = np.stack([along, out, np.cross(along, out)], 1)
                    size = (p1 - p0, SKIN, wide)
                if o.glass:
                    f = {'uv': [7, 7, 8, 8], 'texture': '#pane'}
                    self.box(mid - out * 1, Q, (wide, p1 - p0, 1), {'north': f, 'south': f}, look)
                    continue
                face = 'south' if o.run == 'y' else 'down' if o.solid == 'out' else 'up'      # something that stands free is seen from outside
                if o.run == 'y' and o.solid == 'out':
                    face = 'north'
                if o.run == 'y':
                    assert n == 16
                    px, v = brick(o.stone, wide, i * 7)
                else:
                    assert wide <= 16, (o.name, wide)
                    px, v = brick(o.stone, n, i * 7 + turn * 3)
                    size = (size[0], SKIN, 16) if o.run == 'x' else (16, SKIN, size[2])
                    px = [px[0] + p0, px[1], px[0] + p1, px[3]]
                self.box(mid, Q, size, {face: {'uv': uv8(px), **({'rotation': 90} if o.run == 'z' else {}), 'texture': f'#{o.stone}{v}@{light(see, o.tone)}'}}, look, 0 if o.run == 'z' and not self.loose else 2)

    def dome(self, o):
        """a Dome's pieces, row over row"""
        for j in range(round(90 / o.step)):
            low = math.radians(j * o.step)
            mid_ = math.radians((j + .5) * o.step)
            n = max(4, math.ceil(2 * math.pi * math.cos(low) * o.r * 16 / 15.6))
            wide = min(16, math.ceil(2 * o.r * 16 * math.cos(low) * math.tan(math.pi / n)))
            for i in range(n):
                phi = 2 * math.pi * (i + j % 2 / 2) / n
                flat = np.array((math.cos(phi), 0, math.sin(phi)))
                if not o.keep(*(o.at + flat * o.r * math.cos(mid_) * .999)[[0, 2]]):
                    continue
                out = math.cos(mid_) * flat + np.array((0, math.sin(mid_), 0))
                up = np.array((0, math.cos(mid_), 0)) - math.sin(mid_) * flat
                high = math.ceil(2 * o.r * 16 * math.tan(math.radians(o.step / 2)))
                px, v = brick(o.stone, wide, i * 7 + j * 3)
                self.box(o.at * 16 + out * (o.r * 16 + SKIN / 2), np.stack([np.cross(up, out), up, out], 1), (wide, high, SKIN), {'north': {'uv': uv8([px[0], px[3] - high, px[2], px[3]]), 'texture': f'#{o.stone}{v}@{light(-out, o.tone)}'}}, o.at * 16 + out * (o.r * 16 - .6), 0)

    def bowl(self, o):
        """a Bowl's pieces, row under row"""
        t = np.linspace(0, math.pi / 2, 721)
        run = np.concatenate([[0], np.cumsum(np.hypot(np.diff(o.r * np.cos(t)), np.diff(o.deep * np.sin(t))))])
        rows = math.ceil(run[-1])
        for j in range(rows):
            a, m, b = (np.interp(run[-1] * v / rows, run, t) for v in (j, j + .5, j + 1))
            n = max(5, math.ceil(2 * math.pi * math.cos(a) * o.r * 16 / 15.6))
            wide = min(16, math.ceil(2 * o.r * 16 * math.cos(a) * math.tan(math.pi / n)))
            high = min(16, math.ceil(16 * math.hypot(o.r * (math.cos(a) - math.cos(b)), o.deep * (math.sin(b) - math.sin(a)))))
            for i in range(n):
                for turn in (0, .4, -.4, .8, -.8, 1.2, -1.2, 1.6, -1.6):        # degrees: a piece that fits no cell fits one when it is turned a little
                    phi = 2 * math.pi * (i + j % 2 / 2) / n + math.radians(turn)
                    side = np.array((math.cos(phi), 0, math.sin(phi)))
                    q = o.at + side * o.r * math.cos(m) - (0, o.deep * math.sin(m), 0)
                    if o.when is not None and not o.when(*q):
                        break
                    out = norm(side * math.cos(m) / o.r - np.array((0, math.sin(m) / o.deep, 0)))
                    up = norm(np.cross(out, np.cross((0, 1., 0), out)))
                    px, v = brick(o.stone, wide, i * 7 + j * 3)
                    lost = len(self.lost)
                    if self.box(q * 16 - out * SKIN / 2, np.stack([np.cross(up, out), up, out], 1), (wide, high, SKIN), {'south': {'uv': uv8([px[0], px[3] - high, px[2], px[3]]), 'texture': f'#{o.stone}{v}@{light(out, o.tone)}'}}, q * 16 - out * .6, 0):
                        break
                    if turn != -1.6:
                        del self.lost[lost:]

    def cross(self, c, texture, move=(0, 0, 0)):
        """a plant of two crossed pictures in this cell, moved by so many px"""
        for a in (45, -45):
            m = np.array((8, 8, 8)) + np.array(move, float)
            self.els[c].append({'from': [float(v) for v in m - (8, 8, 0)], 'to': [float(v) for v in m + (8, 8, 0)], 'rotation': {'origin': [float(v) for v in m], 'axis': 'y', 'angle': a}, 'shade_direction_override': 'up',
                                'faces': {f: {'uv': [0, 0, 16, 16], 'texture': '!' + texture} for f in ('north', 'south')}})

    def wall(self, at, n, a0, a1, y0, y1, stone='pale', tone=0, holes=(), clip=(), depth=0.0):
        """a flat wall that stands askew, in bricks two blocks of its run long. at: a point of it where a joint is; n: the way it looks; a0, a1: from, to along its run, as the
        coordinate it runs along most; holes: Rounds whose openings are in it; stone: a name, or f(y); clip: as for Round; depth: px, set back"""
        n = norm(n)
        w = np.cross((0, 1., 0), n)
        k = 0 if abs(w[0]) > abs(w[2]) else 2
        at = np.array(at, float)
        stretch = 1 / abs(w[k])
        Q = np.stack([w, (0, 1., 0), n], 1)
        lo0, hi0 = a0, a1
        for m_, c_ in clip:
            way, off = np.array(m_, float) @ w / w[k], c_ - np.array(m_, float) @ (at * (1, 0, 1))
            if way > 0:
                hi0 = min(hi0, at[k] + off / way)
            else:
                lo0 = max(lo0, at[k] + off / way)
        long = math.ceil(32 * stretch - .01)
        for y in range(y0, y1):
            i, odd = math.floor((lo0 - at[k]) / 2) - 1, y % 2
            while at[k] + 2 * i + odd < hi0:
                a = at[k] + 2 * i + odd
                i += 1
                a2, b2 = max(a, lo0), min(a + 2, hi0)
                if b2 - a2 < 1 / 16:
                    continue
                what = stone(y) if callable(stone) else stone
                px, v = brick(what, long, y % 4 * 7 + (i % 2) * 3, (y % 4, i))
                rows = [(0, 16, [(a2, b2)])]
                if holes:
                    rows = []
                    for h in range(0, 16, 4):                   # beside an opening in strips 4 px high; the stones round it lie over their ends
                        spans = [(a2, b2)]
                        for o in holes:
                            if any(tuple(m_) == (0, -1, 0) and y < -c_ for m_, c_ in o.clip):      # below its floor
                                continue
                            c = at + w * ((o.at - at) @ w)
                            near_y = min(max(o.at[1], y + h / 16), y + (h + 4) / 16)
                            d = near_y - o.at[1]
                            R = o.r + .4
                            if abs(d) >= R if not o.half else d >= R:
                                continue
                            half_ = (math.sqrt(R * R - d * d) if d > 0 or not o.half else R) * abs(w[k])
                            spans = [q for s0, s1 in spans for q in ((s0, min(s1, c[k] - half_)), (max(s0, c[k] + half_), s1)) if q[1] - q[0] > 1 / 16]
                        if rows and rows[-1][2] == spans:
                            rows[-1] = (rows[-1][0], h + 4, spans)
                        else:
                            rows.append((h, h + 4, spans))
                for h0, h1, spans in rows:
                    for s0, s1 in spans:
                        # px from the brick's end where w starts
                        f0, f1 = ((s0 - a) if w[k] > 0 else (a + 2 - s1)) * 16 * stretch, ((s1 - a) if w[k] > 0 else (a + 2 - s0)) * 16 * stretch
                        p0, p1 = int(math.floor(f0 + .01)), long if f1 > 32 * stretch - .02 else int(math.floor(f1 + .01))
                        if p1 <= p0:
                            continue
                        start = a if w[k] > 0 else a + 2
                        q = at + w * ((start - at[k]) / w[k])
                        base = np.array((q[0] * 16, y * 16 + (h0 + h1) / 2, q[2] * 16)) + w * ((p0 + p1) / 2 - (long - 32 * stretch) / 2)
                        base = base - n * (depth + (i % 2) * .06)
                        self.box(base - n * SKIN / 2, Q, (p1 - p0, h1 - h0, SKIN), {'south': {'uv': uv8([px[0] + p0, px[3] - h1, px[0] + p1, px[3] - h0]), 'texture': f'#{what}{v}@{light(n, tone)}'}}, base - n * .6)

    def lids(self, open_, sheet=lambda c, way: 'labyrinth_wine_brick'):
        """floors and ceilings of the cells that are only partly solid, in strips 2 px wide, as the whole blocks beside them show them"""
        g = (np.arange(16) + .5) / 16
        for c in sorted(self.cut):
            p = np.zeros((16, 16, 3))
            p[..., 0], p[..., 2] = c[0] + g[None], c[2] + g[:, None]
            for way, inn, out_ in (('up', c[1] + .97, c[1] + 1.03), ('down', c[1] + .03, c[1] - .03)):
                p[..., 1] = inn
                solid = ~open_(p)
                p[..., 1] = out_
                for z0, z1, x0, x1 in strips(solid & open_(p)):
                    v = [x0, z0, x1, z1] if way == 'up' else [x0, 16 - z1, x1, 16 - z0]
                    self.els[c].append({'from': [x0, 0, z0], 'to': [x1, 16, z1], 'faces': {way: {'uv': v, 'texture': '!' + (sheet(c, way) if ':' in sheet(c, way) else 'mcslime:block/' + sheet(c, way)), 'cullface': way}}})

    def frame(self, o, t, side, sunk=False, metal=None):
        """the stones round an opening's end. t: blocks along run; side: -1 or 1, the way it looks; sunk: 1 and 2 px behind the wall's face instead of before it"""
        e = np.zeros(3)
        e[o.k] = side
        if o.turned:
            e = o.u * side * np.sign(o.u[o.k])
        r = o.r * 16
        base = o.at * 16 + o.u * ((t - o.at[o.k]) * 16 / o.u[o.k])
        for i in range(round(360 / o.step)):
            phi = math.radians((i + .5) * o.step)
            if o.half and math.sin(phi) < 0 or math.sin(phi) < o.low:
                continue
            out = math.cos(phi) * o.side + math.sin(phi) * o.up
            if o.when is not None and not o.when(*(o.at + out * o.r)):
                continue
            proud = 1 + i % 2
            wide = math.ceil(2 * (r + BAND) * math.tan(math.radians(o.step / 2)))
            axis = np.abs(e) if not o.turned else o.u * np.sign(o.u[o.k])
            X, Z = (axis, np.cross(axis, out)) if o.k == 0 else (np.cross(out, axis), axis)
            Q = np.stack([X, out, Z], 1)
            wide += wide % 2 if np.abs(out).max() > 1 - 1e-6 else 0            # not turned at all: only an even one has whole px for its corner
            px, v = brick(o.stone, wide, i * 5)
            tex = lambda n_: f'#{o.stone}{v}@{light(n_, o.tone)}' if metal is None else f'!mcslime:block/labyrinth_{metal}_flat_' + ('light' if n_[1] > .6 else 'deep' if n_[1] < -.6 else 'mid' if n_[1] > -.2 else 'dark')
            long, short = {'uv': uv8([px[0], px[1] + 4, px[2], px[1] + 4 + proud]), **({'rotation': 90} if o.k == 0 else {})}, {'uv': uv8([px[0] + 3, px[1], px[0] + 3 + proud, px[3]])}
            front = {(0, -1): 'west', (0, 1): 'east', (2, -1): 'north', (2, 1): 'south'}[o.k, side]
            faces = {front: {'uv': uv8(px), 'texture': tex(e)}, 'down': {**long, 'texture': tex(-out)}, 'up': {**long, 'texture': tex(out)}}
            faces |= {f: {**short, 'texture': tex(Q @ WAY[f])} for f in (('north', 'south') if o.k == 0 else ('west', 'east'))}
            if sunk:
                del faces['down']                                 # the curve itself is there
            self.box(base + out * (r + BAND / 2 + (.2 if o.turned else 0)) + e * (proud * 1.5 - 3 if sunk else proud / 2), Q, (proud, BAND, wide) if o.k == 0 else (wide, BAND, proud), faces, base + out * (r + 2) - e * 4, 0)
        if not o.turned:
            self.fill(o, t, side)

    def fill(self, o, t, side):
        """the wall round the frame, flush with it, where the cells are not whole blocks: strips 2 px wide."""
        layer = int(t) if side < 0 else int(t) - 1
        ax = [i for i in range(3) if i != o.k]
        for c in sorted(self.cut):
            if c[o.k] != layer:
                continue
            g = (np.arange(16) + .5) / 16
            p = np.zeros((16, 16, 3))
            p[..., o.k] = c[o.k] + .5
            p[..., ax[0]] = c[ax[0]] + g[None]
            p[..., ax[1]] = c[ax[1]] + g[:, None]
            a, b = o.across(p)
            d = np.where((b < 0) & o.half, np.abs(a), np.hypot(a, b))
            if (d > o.r + 2.5).any() or not (d < o.r + .1).any() or any(tuple(m_) == (0, -1, 0) and c[1] < -c_ for m_, c_ in o.clip):
                continue
            S = d >= o.r + BAND / 32
            face = {(0, -1): 'west', (0, 1): 'east', (2, -1): 'north', (2, 1): 'south', (1, 1): 'up', (1, -1): 'down'}[o.k, side]
            for y0, y1, x0, x1 in strips(S):
                f, to = [0, 0, 0], [16, 16, 16]
                f[ax[0]], to[ax[0]], f[ax[1]], to[ax[1]] = x0, x1, y0, y1
                self.els[c].append({'from': f, 'to': to, 'shade_direction_override': 'up', 'faces': {face: {'uv': PLAIN['pale'](x0, x1, y0, y1), 'texture': f'#pale@{light(WAY[face])}', 'cullface': face}}})

    def leg(self, c, face, k, stone, tone, low, top, out):
        """a stone of a straight leg under a frame, before the cell of the wall c: from low to top px, out px proud. face: the way it looks"""
        a = [i for i in range(3) if WAY[face][i]][0]
        f, to = [0, low, 0], [16, top, 16]
        f[a], to[a] = (-out, 0) if WAY[face][a] < 0 else (16, 16 + out)
        px, v = brick(stone, 16, k * 5 + 1)
        tex = lambda g: f'#{stone}{v}@{light(WAY[g], tone)}'
        faces = {face: {'uv': uv8([px[0], px[3] - top, px[2], px[3] - low]), 'texture': tex(face)}}
        for g in WAY:
            if not WAY[g][a]:
                faces[g] = {'uv': uv8([px[0] + 3, px[3] - top, px[0] + 3 + out, px[3] - low]), 'texture': tex(g)}
                if WAY[g][1]:
                    faces[g] = {'uv': uv8([px[0], px[1] + 4, px[2], px[1] + 4 + out]), **({'rotation': 90} if a == 0 else {}), 'texture': tex(g)}
        self.els[c].append({'from': f, 'to': to, 'shade_direction_override': 'up', 'faces': faces})

    def jamb(self, c, inner, k, stone, tone):
        """the side of a straight leg"""
        px, v = brick(stone, 16, k * 5 + 3)
        self.els[c].append({'from': [0, 0, 0], 'to': [16, 16, 16], 'shade_direction_override': 'up', 'faces': {inner: {'uv': uv8(px), 'texture': f'#{stone}{v}@{light(WAY[inner], tone)}'}}})

    def graft(self, c, path, turn=None, move=(0, 0, 0)):
        """another block's model in this cell. turn: 'x' or 'y' quarter turns, as in a block state"""
        m = json.load(open(f'{A}models/block/{path}.json', encoding='utf-8'))
        while 'elements' not in m:
            q = json.load(open(f'{A}models/{m["parent"].split(":")[1]}.json', encoding='utf-8'))
            m = {**q, 'textures': {**q.get('textures', {}), **m.get('textures', {})}, **({'parent': q['parent']} if 'parent' in q else {})}
        T = turn if turn is not None else np.eye(3)
        for e in m['elements']:
            lo, hi = np.array(e['from'], float), np.array(e['to'], float)
            rot, Q, g = e.get('rotation'), np.eye(3), np.full(3, 8.)
            if rot:
                g = np.array(rot['origin'], float)
                Q = about(rot['axis'], rot['angle']) if 'axis' in rot else about('z', rot.get('z', 0)) @ about('y', rot.get('y', 0)) @ about('x', rot.get('x', 0))
            mid = T @ (Q @ ((lo + hi) / 2 - g) + g - 8) + 8 + np.array(move, float)
            a = [round(v, 3) + 0.0 for v in euler(T @ Q)]
            size = hi - lo
            r3 = lambda v: [round(float(x), 3) + 0.0 for x in v]
            f = {'from': r3(mid - size / 2), 'to': r3(mid + size / 2), 'rotation': {'origin': r3(mid), 'x': a[0], 'y': a[1], 'z': a[2]}}
            assert min(f['from']) >= -16 and max(f['to']) <= 32, (path, f)
            if 'light_emission' in e:
                f['light_emission'] = e['light_emission']
            faces = {}
            for k, d in e['faces'].items():
                t = d['texture']
                while t.startswith('#'):
                    t = m['textures'][t[1:]]
                    t = t if isinstance(t, str) else t['sprite']
                uv = d.get('uv') or {'north': (16 - hi[0], 16 - hi[1], 16 - lo[0], 16 - lo[1]), 'south': (lo[0], 16 - hi[1], hi[0], 16 - lo[1]), 'west': (lo[2], 16 - hi[1], hi[2], 16 - lo[1]),
                                    'east': (16 - hi[2], 16 - hi[1], 16 - lo[2], 16 - lo[1]), 'up': (lo[0], lo[2], hi[0], hi[2]), 'down': (lo[0], 16 - hi[2], hi[0], 16 - lo[2])}[k]
                faces[k] = {'uv': [float(x) for x in uv], 'texture': '!' + t, **({'rotation': d['rotation']} if 'rotation' in d else {})}
            f['faces'] = faces
            self.els[c].append(f)

    def tops(self, rounds):
        """the flat tops of round things that stand on the floor, in strips 2 px wide, one stone for all that ends at one height"""
        g = (np.arange(16) + .5) / 16
        for c in sorted(self.cut):
            p = np.zeros((16, 16, 3))
            p[..., 0], p[..., 2] = c[0] + g[None], c[2] + g[:, None]
            low, high = np.zeros((16, 16), bool), np.zeros((16, 16), bool)
            p[..., 1] = c[1] + .97
            for o in rounds:
                low |= o.within(p)
            p[..., 1] = c[1] + 1.03
            for o in rounds:
                high |= o.within(p)
            for y0, y1, x0, x1 in strips(low & ~high):
                self.els[c].append({'from': [x0, 0, y0], 'to': [x1, 16, y1], 'shade_direction_override': 'up', 'faces': {'up': {'uv': PLAIN[rounds[0].stone](x0, x1, y0, y1), 'texture': f'#{rounds[0].stone}@100'}}})

    def floor(self, c, stone):
        """a half slab in the cell's lower half: picture, place on it and light just as the slab blocks in the cells beside it"""
        t = '!mcslime:block/' + STONES[stone]
        self.els[c].append({'from': [0, 0, 0], 'to': [16, 8, 16], 'faces': {f: {'uv': [0, 0, 16, 16] if f == 'up' else [0, 8, 16, 16], 'texture': t} for f in ('up', 'north', 'south', 'west', 'east')}})


# --- the block's files ---

PARTS = {}                                                      # the first 16 digits of a part's sha1 -> its number
NEW = {}                                                        # number -> what is not on disk yet
STATE = {'stone': 0, 'glass': 1, 'lamp': 2, 'wet': 3}            # wet: the sea fills what is open of it


def open_parts(root=''):
    """the parts there are already. root: the folder all files are under, the project's if none"""
    PARTS.clear()
    NEW.clear()
    if os.path.exists(root + LIST):
        for line in open(root + LIST, encoding='utf-8'):
            PARTS[line.split()[0]] = len(PARTS)


def part(els, bits, kind='stone'):
    text = json.dumps([els, f'{bits:016x}', kind], sort_keys=True)
    key = hashlib.sha1(text.encode()).hexdigest()[:16]
    if key not in PARTS:
        PARTS[key] = len(PARTS)
        NEW[PARTS[key]] = key, els, bits, kind
    return f'mcslime:{NAME}[part={PARTS[key]}]'


def write(root=''):
    """adds the new parts: models, block state, shaded sheets, the list, the class with their shapes"""
    a = root + A
    for d in ('models/block/' + NAME, 'textures/block', 'blockstates'):
        os.makedirs(a + d, exist_ok=True)
    os.makedirs(os.path.dirname(root + JAVA), exist_ok=True)
    os.makedirs(os.path.dirname(root + LIST), exist_ok=True)
    dump = lambda path, v: open(a + path, 'w', encoding='utf-8', newline='').write(json.dumps(v, separators=(',', ':')) + '\n')
    sheets, lines = set(), []
    for n, (key, els, bits, kind) in sorted(NEW.items()):
        tex = {'particle': f'mcslime:block/{STONES["pale"]}'}
        for e in els:
            for f in e['faces'].values():
                t = f['texture']
                if t[0] == '!':
                    k = 'g_' + t.split('/')[-1]
                    tex[k] = t[1:]
                elif t.startswith('#steel_'):
                    k = t[1:]
                    tex[k] = 'mcslime:block/labyrinth_steel_flat_' + k[6:]
                elif t == '#pane':
                    k = 'pane'
                    tex[k] = 'minecraft:block/light_blue_stained_glass'
                else:
                    s, lev = t[1:].split('@')
                    stone, _, v = s.partition('_')
                    v = '_' + v if v else ''
                    k = f'{s}_{lev}'
                    tex[k] = f'mcslime:block/{STONES[stone]}_ctm{v}' + ('' if lev == '100' else f'_shade{lev}')
                    sheets.add((stone, v, int(lev)))
                f['texture'] = '#' + k
        dump(f'models/block/{NAME}/p{n}.json', {'ambientocclusion': False, **({'render_type': 'minecraft:translucent'} if 'pane' in tex else {'render_type': 'minecraft:cutout'} if any(k.startswith(('g_labyrinth_coral', 'g_labyrinth_hanging_kelp')) for k in tex) else {}), 'textures': tex, 'elements': els})
        lines.append(f'{key} {bits:016x} {STATE[kind]}')
    for left in range(20, -1, -1):              # on Windows another program (a virus scanner) may hold the list for a moment
        try:
            with open(root + LIST, 'a', encoding='utf-8', newline='') as f:
                f.write(''.join(v + '\n' for v in lines))
            break
        except PermissionError:
            if not left:
                raise
            time.sleep(.5)
    dump(f'blockstates/{NAME}.json', {'variants': {f'part={n}': {'model': f'mcslime:block/{NAME}/p{n}'} for n in range(len(PARTS))}})
    for stone, v, lev in sheets:
        path = f'{a}textures/block/{STONES[stone]}_ctm{v}_shade{lev}.png'
        if lev != 100 and not os.path.exists(path):
            p = np.array(Image.open(f'{A}textures/block/{STONES[stone]}_ctm{v}.png').convert('RGB'), float)
            Image.fromarray(np.clip(p * lev / 100, 0, 255).round().astype(np.uint8)).save(path)
    java(root)
    return {'parts': len(PARTS), 'new': len(NEW), 'most elements': max([len(v[1]) for v in NEW.values()] or [0]), 'shaded sheets': len(sheets), 'a piece is off by, px': round(float(max(OFF)), 4)}


def java(root=''):
    rows = [line.split()[1:] for line in open(root + LIST, encoding='utf-8')]
    word = [f'{b}{k}' for b, k in rows]
    text = ['package com.pryuan.mcslime.block;', '', '/** Written by scripts/sr2/ww_lining.py from ww_lining_parts.txt: the parts of {@link LabyrinthWaterworksLiningBlock}. New ones come at the end only. */',
            'final class LabyrinthWaterworksLiningData {', f'    static final int COUNT = {len(rows)};',
            '    /** 17 signs a part: 64 bits for its 4 px cubes, x + 4 y + 16 z, set where it is solid; then 0 stone, 1 glass, 2 stone with a lamp, 3 stone under water. Six parts a line. */', '    static final String[] PARTS = {']
    text += ['            "' + ''.join(word[i:i + 6]) + '",' for i in range(0, len(word), 6)]
    text += ['    };', '', '    private static final int SIGNS = 17, A_LINE = 6;', '', '    private LabyrinthWaterworksLiningData() {}', '',
             '    /** Which 4 px cubes are solid: bit x + 4 y + 16 z. */', '    static long solid(int part) {', '        int i = part % A_LINE * SIGNS;', '        return Long.parseUnsignedLong(PARTS[part / A_LINE], i, i + SIGNS - 1, 16);', '    }', '',
             '    /** 0 stone, 1 glass, 2 stone with a lamp, 3 stone under water. */', '    static int kind(int part) {', "        return PARTS[part / A_LINE].charAt(part % A_LINE * SIGNS + SIGNS - 1) - '0';", '    }', '}', '']
    with open(root + JAVA, 'w', encoding='utf-8', newline='') as f:
        f.write('\r\n'.join(text))
