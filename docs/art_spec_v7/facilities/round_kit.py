"""What the makers of the gadgets and machines share: round shapes out of straight bars, and their painting as smooth enamel, plastic and rubber.

A thing is a list of Groups; each Group holds sky_kit's boxes (El) round x = z = 0 and, if it wants, a function that says which colour each px takes. Machine
bakes them: a place of its own in the picture for every face, 16 texels a block, nothing scaled, lit softly from above and the front. Shapes: lathe (what a
turner makes), plate (a board with cut corners), knob. poses writes how an item is held, framed and shown in its slot; main writes the files.

Used by build_small_gadgets.py and build_field_devices.py, beside this file. Add colours with RAMPS |= {name: (dark to light, tones up)}.
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.path[:0] = [str(Path(__file__).resolve().parents[1] / 'labyrinth'), str(Path(__file__).resolve().parents[1])]
import sky_kit as K  # noqa: E402
from hand_painted import locked  # noqa: E402
from sky_kit import El, Thing, box, hexes, rot, save, slant, within  # noqa: E402

STEP = K.STEP
MEET = 0.002                                                   # px that plates reach over the edge they share, so that no hair stays open; more shows as a thin line or as teeth where two colours meet
ASSETS = Path(__file__).resolve().parents[3] / 'src/main/resources/assets/mcslime'
RAMPS = {   # name: (dark to light, tones up)
    'white': (hexes('#6d7199', '#878bb0', '#a2a6c5', '#bbbfd7', '#d0d3e5', '#e0e2ee', '#ebecf4', '#f3f4f9', '#fafafd'), 1.5),
    'blue': (hexes('#12305f', '#1a4582', '#235ea6', '#2f74bf', '#3f8ad3', '#5a9fe0', '#7fb9ec', '#a8d1f4', '#d0e6fa'), -0.2),
    'grey': (hexes('#35304a', '#463f5c', '#585069', '#6b627b', '#7f768d', '#958c9f', '#aba3b2', '#c2bcc7', '#d9d5dc'), 0.3),
    'navy': (hexes('#0f1229', '#171b3a', '#20264d', '#2b3361', '#394377', '#4b578f', '#6271a8', '#8392c2', '#a9b6d9'), -0.9),
    'cream': (hexes('#6d6377', '#8d8290', '#aa9fa6', '#c3b9b9', '#d7cec8', '#e6dfd5', '#f1ece2', '#f8f5ed'), 0.4),
    'lime': (hexes('#6fc21e', '#93dd2c', '#b3ec3a', '#cdf765', '#e6ffa0'), -2.0),
    'green': (hexes('#1f8f2e', '#36b83c', '#5bdc4c', '#8df274', '#c4ffa8'), -2.0),
}
LIT = ('lime', 'green')                                         # these glow; add to it
SIDES = {'north': (0, 0, -1), 'south': (0, 0, 1), 'east': (1, 0, 0), 'west': (-1, 0, 0), 'up': (0, 1, 0), 'down': (0, -1, 0)}


class Group:
    """Elements that are painted in one frame, wherever they are put. stuff(Q, M, tags, mat): the ramp each texel takes, in that frame."""

    def __init__(self, els, stuff=None, eyes=()):
        self.els, self.eyes, self.stuff, self.r, self.t = list(els), list(eyes), stuff, np.eye(3), np.zeros(3)

    def put(self, x=0.0, y=0.0, z=0.0, yaw=0.0, at=(0, 0)):
        """Turned round the upright line at (x, z) = at, then moved."""
        r, p, by = rot(y=yaw), np.array([at[0], 0.0, at[1]]), np.array([x, y, z], float)
        for e in self.els + self.eyes:
            e.c, e.m = r @ (e.c - p) + p + by, r @ e.m
            if getattr(e, 'top', None) is not None:
                e.top = r @ e.top
        self.r, self.t = r @ self.r, r @ (self.t - p) + p + by
        return self


class Machine(Thing):
    """Groups, painted as enamel. The eyes blink in a texture of their own."""
    even = False                                                # True: no light or dark hairs along the steps, see hairlines

    def __init__(self, name, groups, seed=3):
        self.groups = groups
        for k, g in enumerate(groups):
            for e in g.els:
                e.group = k
        els = K.drop_unseen([e for g in groups for e in g.els], 6.0)   # finely: some faces close a step of 0.2 px
        for e in els:
            e.keep = True
        super().__init__(name, els, seed=seed)
        self.eyes = [e for g in groups for e in g.eyes]

    def paint(self):
        cv, P, N, m = self.cv, self.cv.pos, self.cv.nrm, self.cv.mask
        get = lambda f, none, t=None: np.array([f(e) for e in self.els] + [none], t)[cv.owner]
        mat, tags, grp = get(lambda e: e.mat, '', object), get(lambda e: e.tag, '', object), get(lambda e: e.group, -1)
        for r in self.rects:
            e = self.els[r.cube.idx]
            if getattr(e, 'top', None) is not None:            # a top's plates: all lit like the one face they make
                N[r.py:r.py + r.ph, r.px:r.px + r.pw] = e.top
        if self.even:
            self.hairlines()
        for k, g in enumerate(self.groups):
            w = m & (grp == k)
            if g.stuff and w.any():
                mat[w] = g.stuff((P[w] - g.t) @ g.r, N[w] @ g.r, tags[w], mat[w].copy())
        row, col, fh, fw = cv.face_rc()
        side = np.abs(N[..., 1]) < 0.75
        lv = 3.6 + 1.5 * N[..., 1] + 0.45 * N[..., 2] - 0.55 * np.abs(N[..., 0]) + 0.35 * self.soft((7, 4), 0.16)
        lv = lv + np.where(side & (row == 0) & (fh >= 4), 0.55, 0) - np.where(side & (row == fh - 1) & (fh >= 6), 0.55, 0)
        for name, (ramp, up) in RAMPS.items():
            w = m & (mat == name)
            if w.any():
                cv.paint_ramp(K.fine(ramp), w, 0, np.round(2 * (lv + up)).astype(int))
        left = sorted({v for v in np.unique(mat[m].astype(str)) if v not in RAMPS})
        if left:
            raise SystemExit(f'{self.name}: no colours for {left}')
        self.cut = np.zeros(m.shape, bool)

    def hairlines(self):
        """
        A board that stands a step before another shows a hair of its edges. Lit as the sides they are, those twinkle as thin lines from some blocks away.
        So a side of which less than half a px shows takes the light, and the colour, of the board's front.
        """
        P, N = self.cv.pos, self.cv.nrm
        C, H, M = (np.array([getattr(e, k) for e in self.els]) for k in 'chm')
        faces = {}
        for r in self.rects:
            at, n = np.s_[r.py:r.py + r.ph, r.px:r.px + r.pw], self.els[r.cube.idx].m @ np.array(SIDES[r.face], float)
            L = np.einsum('...ki,kij->...kj', P[at][..., None, :] + 0.01 * n - C, M)
            within_it = (np.abs(L) < H).all(-1)
            within_it[..., r.cube.idx] = False
            w, h = K.sb.face_size(r.cube, r.face)
            faces.setdefault(r.cube.idx, {})[r.face] = at, n, within_it.any(-1), (w, h)
        for k, mine in faces.items():
            e = self.els[k]
            if getattr(e, 'top', None) is not None:
                continue
            to = mine[max(mine, key=lambda f: mine[f][3][0] * mine[f][3][1] * (1 - mine[f][2].mean()))][1]        # the side that shows most
            for at, n, hid, size in mine.values():
                if abs(n @ to) < 0.5 and (hid.all() or min(size) < 0.5):               # neither the front itself nor its back
                    N[at] = to

    def model(self, cell=(0, 0, 0), yaw=0.0, texture=None):
        tex = texture or self.name
        out = []
        for n, e in enumerate(self.els + self.eyes):
            j = e.json(cell, yaw)
            if not all(-16 <= v <= 32 for v in (*j['from'], *j['to'])) and (j := within(j)) is None:
                raise SystemExit(f'{self.name}: element {n} {e.tag} {e.c} {e.h} reaches too far')
            if n < len(self.els):
                j['faces'] = {f: {'uv': self.uv[(n, f)], 'texture': '#0'} for f in e.faces}
            else:
                w, h, d = (K.num(2 * v) for v in e.h)
                j['faces'] = {f: {'uv': [0, 0, *{'n': (w, h), 's': (w, h), 'e': (d, h), 'w': (d, h), 'u': (w, d), 'd': (w, d)}[f[0]]], 'texture': '#eye'} for f in e.faces}
            if e.mat in LIT:
                j['light_emission'] = 15
            out.append(j)
        names = {'0': f'mcslime:block/{tex}', 'particle': f'mcslime:block/{tex}', **({'eye': 'mcslime:block/ranch_led_eye'} if self.eyes else {})}
        return {'parent': 'minecraft:block/block', 'ambientocclusion': False, 'textures': names, 'elements': out}


# ------------------------------------------------------------------------------------------------ shapes, round x = z = 0

def lathe(line, n, mat, span=180.0, tag=''):
    """What a turner makes: plates from each point (radius, height) of line to the next, n sides round x = z = 0, seen from the left of the way: up the
    outside, inwards over the top, down the inside. Neighbours meet edge to edge and no two lie in one plane, so nothing is open between them and nothing
    flickers; that is why a top has to fall outwards a little. mat: one colour, or one for each ring."""
    out, turn = [], 360.0 / n
    k0 = int((span + 1e-6) // turn)
    for (r0, y0), (r1, y1), col in zip(line, line[1:], [mat] * (len(line) - 1) if isinstance(mat, str) else mat):
        y0 = y0 or MEET                                        # what stands on the ground does not reach into it
        if abs(y1 - y0) < 0.1 * abs(r1 - r0):
            raise SystemExit(f'{tag}: {(r0, y0)} to {(r1, y1)} is level, its plates would lie in one plane')
        for k in range(-k0, k0 + 1) if span < 180 else range(n):
            q = rot(y=k * turn)
            m = q @ rot(x=math.degrees(math.atan2(r1 - r0, y1 - y0)))
            size = 2 * max(r0, r1) * math.tan(math.pi / n) + 2 * MEET, math.hypot(r1 - r0, y1 - y0) + 2 * MEET, 0.2
            out.append(El(q @ np.array([0, (y0 + y1) / 2, (r0 + r1) / 2]) - m @ np.array([0, 0, 0.1]), size, m, col, 'south', tag=tag))
            out[-1].true = True
            if abs(y1 - y0) < 0.3 * abs(r1 - r0):
                out[-1].top = np.array([0, math.copysign(1.0, r0 - r1), 0])
    return out


def turned(els, m, at=(0, 0, 0)):
    for e in els:
        e.c, e.m = m @ e.c + np.array(at, float), m @ e.m
        if getattr(e, 'top', None) is not None:
            e.top = m @ e.top
    return els


def plate(w, y0, y1, z0, z1, mat='white', low=0.0, high=0.0, faces='south', ends='up', tag=''):
    """An upright board, w px from its middle to its sides, its lower and upper corners cut off at 45 degrees, so many px in. The corners lie a hair's
    breadth deeper than the board; the faces beside them close that step."""
    out = [box(-w, w, y0 + low, y1 - high, z0, z1, mat, f'{faces} east west' + (' up' if high or 'up' in ends else '') + (' down' if low or 'down' in ends else ''), tag=tag)]
    for cut, y, s, f in ((high, y1, 1, 'up'), (low, y0, -1, 'down')):
        if cut:
            out.append(box(cut - w, w - cut, min(y, y - s * cut), max(y, y - s * cut), z0, z1, mat, f'{faces} east west' + (f' {f}' if f in ends else ''), tag=tag))
            t = math.ceil(cut / math.sqrt(2) + 0.3)
            for x in (-1, 1):
                c = np.array([x * (w - cut / 2), y - s * cut / 2, (z0 + z1) / 2]) - np.array([x, s, 0]) * t / 2 / math.sqrt(2)
                out.append(El(c, (slant(cut), t, z1 - z0 - STEP * (3 + x)), rot(z=-45 * s * x), mat, f'{faces} {f}', tag=tag))
                out[-1].true = True
    return out


def knob(y0, y1, r, mat, tag, lean=0.0, at=(0, 0, 0)):
    """A short round button: its side, and a top that rises a little to its middle."""
    return turned(lathe([(r, y0), (r, y1 - 0.06 * r), (0, y1 + 0.06 * r)], 8, mat, tag=tag), rot(x=lean), at)


# ------------------------------------------------------------------------------------------------ files

def poses(P, front, hand, tilt=30, frame=0, lean=0, lift=0):
    """An item's display. P: the model's corners, in px from the middle of its block; front: how many degrees its front is turned from the south. In the
    inventory the front is on the left, where that light comes from, and the machine fills the slot; everywhere it is held by its middle. frame, lean: how
    far a flat thing is tipped up in an item frame and in the hand, or one would only see its edge; lift: how much higher it is held."""
    def pose(tilt, turn, scale, at=(0, 0, 0), size=None):
        Q = P @ (rot(x=tilt) @ rot(y=turn)).T
        lo, hi = Q.min(0), Q.max(0)
        s = round(min(scale, size / (hi - lo)[:2].max()) if size else scale, 3)
        t = np.array(at) - s * (lo + hi) / 2 * ((1, 1, 0) if size else (1, 1, 1))
        return {'rotation': [tilt, turn % 360, 0], 'translation': [K.num(v, 2) for v in t], 'scale': [s] * 3}
    held = pose(lean, 315 - front, hand, (0, lift, 0))
    fixed = pose(-frame, 180 - front, 0.5, size=14.0)
    if frame:                                                  # the frame's back is 1 px behind the item's middle: a tipped thing has to stand before it
        back = (P @ (rot(x=-frame) @ rot(y=180 - front)).T)[:, 2].max()
        fixed['translation'][2] = K.num(0.8 - fixed['scale'][0] * back, 2)
    return {'gui': pose(tilt, 315 - front, 0.625, size=15.0), 'fixed': fixed, 'ground': pose(0, 0, 0.7 * hand, (0, 3, 0)),
            'thirdperson_righthand': pose(75, 225 - front, 0.9 * hand, (0, 2.5, 0)), 'firstperson_righthand': held, 'firstperson_lefthand': held}


def main(build, every):
    """What a maker does when it is run: [names] [--check] [--to assets]; build(name) gives the files and a line about them."""
    from concurrent.futures import ProcessPoolExecutor
    names = [a for i, a in enumerate(sys.argv[1:], 1) if not a.startswith('--') and sys.argv[i - 1] != '--to'] or every
    to = Path(sys.argv[sys.argv.index('--to') + 1]) if '--to' in sys.argv else ASSETS
    files = {}
    with ProcessPoolExecutor(5) as pool:
        for f, line in pool.map(build, names):
            print(line)
            files |= f
    return save({f: d for f, d in files.items() if not (f.endswith('.png') and locked(to / f))}, to)
