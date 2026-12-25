"""The ranch's machines in SR2's own shapes: round where SR2's are round, out of straight bars at 22.5 and 45 degrees instead of steps.

Step 0:
  what      feeder, plort collector, music box, plort intake, garden dome, harvester, price sign, the two links, and the refinery's parts before it is
            put together: one family of enamelled ranch machines
  made of   enamel and hard plastic: smooth, soft light, no grain; rubber and steel in mauve greys; lamps lime and yellow
  real      a petrol pump's or a vending machine's enamelled casing
  vanilla   white_concrete / iron_block (few soft tones), blue_concrete
  SR2       Environment/Ranch/patchCorral.glb, patchSilo.glb, Mesh/refinery.glb with mask_ranchtech.png read through the second set of texture
            coordinates (black = white body, red = blue, green = grey, blue = navy); references/machines/fandom_SR2*.jpg

What the user asked for in December stays (build_ranch_towers.py): the mouth is a slime's, sunk in, with a lip that stands out a little and two green
eyes that blink; the collector is an L round the corral's corner, one kind of plort to a mouth, and its lamp post shows the level; the harvester shows
on its back what it holds, its screen's corners round.

16 texels a block everywhere, nothing scaled. Ground at y = 0, the front to +z, in px from the low corner of the machine's own block.
Run from the repository's root: python -X utf8 docs/art_spec_v7/facilities/build_ranch_machines.py [names] [--check] [--to assets]
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.path[:0] = [str(Path(__file__).resolve().parents[1] / 'labyrinth'), str(Path(__file__).resolve().parents[1])]
import sky_kit as K  # noqa: E402
from hand_painted import locked  # noqa: E402
from sky_kit import El, Thing, box, flicker, hexes, rot, save, slant, within  # noqa: E402

STEP = K.STEP
MEET = 0.002                                                   # px that plates reach over the edge they share, so that no hair stays open; more shows as a thin line or as teeth where two colours meet
ASSETS = Path(__file__).resolve().parents[3] / 'src/main/resources/assets/mcslime'
RAMPS = {   # name: (dark to light, tones up)
    'white': (hexes('#6d7199', '#878bb0', '#a2a6c5', '#bbbfd7', '#d0d3e5', '#e0e2ee', '#ebecf4', '#f3f4f9', '#fafafd'), 1.5),
    'blue': (hexes('#12305f', '#1a4582', '#235ea6', '#2f74bf', '#3f8ad3', '#5a9fe0', '#7fb9ec', '#a8d1f4', '#d0e6fa'), -0.2),
    'grey': (hexes('#35304a', '#463f5c', '#585069', '#6b627b', '#7f768d', '#958c9f', '#aba3b2', '#c2bcc7', '#d9d5dc'), 0.3),
    'recess': (hexes('#2c2640', '#372f4b', '#433957', '#504563', '#5f5370', '#70637e'), -1.6),
    'navy': (hexes('#0f1229', '#171b3a', '#20264d', '#2b3361', '#394377', '#4b578f', '#6271a8', '#8392c2', '#a9b6d9'), -0.9),
    'cream': (hexes('#6d6377', '#8d8290', '#aa9fa6', '#c3b9b9', '#d7cec8', '#e6dfd5', '#f1ece2', '#f8f5ed'), 0.4),
    'card': (hexes('#b9a878', '#cdbd8e', '#ddcfa3', '#eadfb8', '#f3ebcc'), -1.2),
    'dark': (hexes('#0c0f22', '#121630', '#1a1f3e', '#242a4e', '#30375f'), -2.6),
    'icon': (hexes('#3a4060', '#474e70', '#555d80', '#646c90'), -2.4),
    'lime': (hexes('#6fc21e', '#93dd2c', '#b3ec3a', '#cdf765', '#e6ffa0'), -2.0),
    'slot': (hexes('#5d6a5c', '#6f7d6b', '#83917c', '#97a48e'), -2.6),
    'yellow': (hexes('#d5a91f', '#ecc92f', '#f8e14a', '#fdf07a', '#fffabc'), -2.0),
    'green': (hexes('#1f8f2e', '#36b83c', '#5bdc4c', '#8df274', '#c4ffa8'), -2.0),
    'leaf': (hexes('#1d6a34', '#2b8a3a', '#43ab42', '#68c950', '#97e06a', '#c4f093'), -1.0),
}
LIT = ('lime', 'yellow', 'green')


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


def disc(r, z0, z1, mat, y=0.0, x=0.0, faces='south', tag=''):
    """A flat round plate facing the front, eight-sided: an upright cross at one level, a slanting one a hair's breadth behind it."""
    w, zc, d = 2 * r * math.tan(math.pi / 8), (z0 + z1) / 2, z1 - z0
    half, out = r - w / 2, []
    for a, back in ((0, 0.0), (45, STEP)):
        m = rot(z=a)
        out.append(El((x, y, zc - back), (2 * r, w, d), m, mat, f'{faces} east west' + ('' if a else ' up down'), tag=tag))
        for s in (1, -1):
            out.append(El(m @ np.array([0, s * (w / 2 + half / 2), 0]) + np.array([x, y, zc - back]), (w, half, d), m, mat, f'{faces} ' + ('up' if s > 0 else 'down') + ('' if a else ' east west'), tag=tag))
    for e in out:
        e.true = True
    return out


def knob(y0, y1, r, mat, tag, lean=0.0, at=(0, 0, 0)):
    """A short round button: its side, and a top that rises a little to its middle."""
    return turned(lathe([(r, y0), (r, y1 - 0.06 * r), (0, y1 + 0.06 * r)], 8, mat, tag=tag), rot(x=lean), at)


SUN = ('..##..', '......', '#.##.#', '#.##.#', '......', '..##..')
LEAVES = ('..##..', '##..##', '......', '......', '##..##', '..##..')
HOOP = ('..##..', '.#..#.', '#....#', '#....#', '.#..#.', '..##..')         # the garden's: the plant's shape is drawn into it


def dome(r, y, rings, n=16, mat='white', span=90.0, tag='dome'):
    """Rings of plates that lean in, from radius r at height y: (plates, the radius and the height they end at). rings: (degrees, px)."""
    line = [(r, y)]
    for lean, ln in rings:
        line.append((line[-1][0] - ln * math.sin(math.radians(lean)), line[-1][1] + ln * math.cos(math.radians(lean))))
    return lathe(line, n, mat, span, tag), *line[-1]


def pod(r=6.5, y0=0.0, top=14, my=11, foot=6, span=90.0, rings=((20, 4), (52, 3)), cap='blue', guard=14, hole=3, eyes=True, sill=True, lamp=SUN, shield='grey', look=42):
    """The round body with its mouth's middle at height my; the lip's front stands at r + 1. span < 180: something stands behind it."""
    lip, out = r + 1, []
    if sill:
        out += lathe([(r + 0.7, y0 + 0.2), (r, y0 + 1.2)], 16, 'white', span, 'sill')
    for e in lathe([(r, y0 + sill), (r, top)], 16, 'white', span, 'body'):
        if e.m[2, 2] > 0.9:                                    # the mouth's place: as much as its ring covers
            gone = hole + (1 if e.m[2, 2] > 0.99 else 0.3)
            for a, b in ((y0 + sill, my - gone), (my + gone, top)):
                if b - a > 0.3:
                    out.append(El((e.c[0], (a + b) / 2, e.c[2]), (2 * e.h[0], b - a, 2 * e.h[2]), e.m, e.mat, 'south', tag='body'))
                    out[-1].true = True
        else:
            out.append(e)
    plates, rr, y = dome(r, top, rings, span=180)              # all round: what stands behind it hides the rest
    out += plates
    lean, ln = rings[0]
    for e in plates:                                           # the first ring's three front plates end behind the mouth's wall
        ahead = (e.m @ np.array([0, 0, 1.0]))[2] / math.cos(math.radians(lean))
        over = my + hole + (1.2 if ahead > 0.99 else 0.2) - top
        if e.c[1] < top + ln and ahead > 0.9 and over > 0:
            cut = (over + math.sin(math.radians(lean))) / math.cos(math.radians(lean))
            e.c, e.h[1] = e.c + e.m @ np.array([0, cut / 2, 0]), e.h[1] - cut / 2
    first = lean, r - ln / 2 * math.sin(math.radians(lean)), top + ln / 2 * math.cos(math.radians(lean))
    wide = max(2 * e.h[0] for e in plates[-3:])
    if cap:
        out += knob(y - 0.8, y + 0.6, math.ceil(math.hypot(rr, wide / 2) - 0.1), cap, 'cap')
    else:
        out += lathe([(rr, y), (0, y + 0.13 * rr)], 16, 'white', tag='dome')
    ring = lathe([(hole + 2, lip - 4), (hole + 2, lip - 0.15), (hole + 1, lip), (hole, lip - 1)], 16, ('white', 'white', 'grey'), tag='lip')
    out += turned(ring + lathe([(hole, lip - 0.95), (hole, lip - 4.6)], 8, 'grey', tag='wall'), rot(x=90), (0, my, 0))
    out.append(box(-hole - 1, hole + 1, my - hole - 1, my + hole + 1, lip - 5, lip - 4.2, 'lime', 'south', tag='lamp'))
    ends = (3, -5) if span >= 180 else (3,)                    # the guards reach into the body at both their edges, or into what stands behind it
    into = min((r - z * math.cos(a)) / math.sin(a) for z in ends for a in np.radians([45, 67.5, 90, 112.5, 135]))
    for s in (-1, 1) if guard else ():
        out += Group(plate(4, y0, y0 + guard, r + 1.5 - math.ceil(r + 1.55 - into), r + 1.5, shield, high=2, tag='guard')).put(0, 0, -1, 90 * s).els
    see = []
    for s in (-1, 1) if eyes else ():
        lean, er, ey = first
        m = rot(y=look * s) @ rot(x=-lean)
        see.append(El(rot(y=look * s) @ np.array([0, ey, er]) + m @ np.array([0, 0, 0.1]), (2, 2, 1), m, 'green', 'south up down east west'))

    def stuff(Q, M, tags, mat):
        x, y, z = Q.T
        low = (tags == 'body') & (y < y0 + foot)
        mat[low] = 'blue'
        turn = np.round(np.arctan2(M[:, 0], M[:, 2]) / (math.pi / 8))                                         # which plate, and which px round the body
        t, h, k = turn * math.pi / 8, np.floor(y - y0 + 1e-3), round(2 * r * math.tan(math.pi / 16))
        u = np.clip(np.floor(x * np.cos(t) - z * np.sin(t) + k / 2 + 1e-3), 0, k - 1)
        c = np.abs(k * turn + u + 0.5 - k / 2)
        mat[low & (h == foot - 1) & np.isin(turn, (2, -3, 5, -6)) & (u == 0)] = 'white'                      # worn
        if foot > 4:                                           # the arrow
            mat[low & (((h < foot - 3) & (c < 1.25)) | ((h >= foot - 3) & (c < foot - h - 0.25)))] = 'navy'
        L = tags == 'lamp'
        if L.any():
            i, j = np.clip(np.floor(x[L] + 3).astype(int), 0, 5), np.clip(np.floor(my + 3 - y[L]).astype(int), 0, 5)
            mat[L] = np.where((np.array([list(s) for s in lamp])[j, i] == '#') & (np.maximum(np.abs(x[L]), np.abs(y[L] - my)) < 3), 'lime', 'dark')
        return mat
    return Group(out, stuff, see)


def tower(z=7, y1=38, y0=4, w=7, deep=5, glass=(19, 34), bars=None, card=20):
    """The slab with the screen: its front at z, the glass 1 px behind it. card: where the cream card begins; the renderer lays its 6 px square over the
    dark one, 5 px higher. bars: the feeder's speed (0..3 lit)."""
    a, out = w - 2, []
    for s, f in ((-1, 'west east'), (1, 'east west')):
        out.append(box(*sorted((s * w, s * a)), y0, y1 - 2, z - deep, z, 'white', 'south north up ' + f, tag='slab'))
    out += [e for e in plate(w, y0, y1, z - deep, z, high=2, faces='south north', tag='slab') if abs(e.m[0, 0]) < 0.99]
    out += [box(-a, a, glass[1], y1, z - deep, z, 'white', 'south north up down east west', tag='slab'), box(-a, a, glass[0], glass[1], z - 2, z - 1, 'recess', 'south', tag='glass'), box(-a, a, y0, glass[0], z - 2, z, 'white', 'south up', tag='slab'),
            box(-a, a, y0, glass[1], z - deep, z - deep + 1, 'white', 'north', tag='slab')]
    if y0 > 2:                                                 # down to the ground, where one could look into the pod from behind
        out.append(box(-w, w, 0, y0, z - deep, z - deep + 1, 'white', 'north', tag='slab'))

    def stuff(Q, M, tags, mat):
        x, y = np.floor(Q[:, 0] + 1e-4), np.floor(Q[:, 1] + 1e-4)
        ax = np.where(x < 0, -x - 1, x)                        # 0 1 2 .. from the middle outwards
        mat[(tags == 'slab') & (M[:, 2] > 0.9) & (ax >= w - 4) & (ax <= w - 3) & (y >= y1 - 3) & (y <= y1 - 2)] = 'grey'
        g = tags == 'glass'
        if card:
            h = y - card
            on = g & (ax <= 3) & (h >= 0) & (h <= 11) & ~((ax == 3) & ((h == 0) | (h == 11)))
            mat[on] = 'card'
            mat[on & (ax <= 2) & (h >= 5) & (h <= 10) & ~((ax == 2) & ((h == 5) | (h == 10)))] = 'icon'
            if bars is not None:
                p = on & (h == 1) & (ax <= 2)
                mat[p] = np.where(x[p] < -3 + 2 * bars, 'yellow', 'slot')
        return mat
    return Group(out, stuff)


def tank(z=0.4, y1=32, r=4.8):
    """What stands behind a slab: a round tank, seen from behind."""
    out = lathe([(r, 0), (r, y1 - 0.8), (0, y1)], 8, 'grey', 112.5, 'tank')

    def stuff(Q, M, tags, mat):
        mat[(Q[:, 1] > 9) & (Q[:, 1] < 27)] = 'navy'
        return mat
    return Group(out, stuff).put(z=z, yaw=180)


def clamp(z, reach=None):
    """The ring that holds the corral's post at z, with an arm forward to reach where no tank touches it."""
    return Group([box(-4, 4, 24, 27, z - 4, z + 4, 'white', tag='clamp')] + ([box(-3, 3, 21, 30, z + 4, reach, 'grey', 'up down east west north', tag='clamp')] if reach else []))


def lamp_post(tier):
    """The collector's lamp post: blue foot, three bars that show the level, white neck, blue ring, yellow button."""
    out = lathe([(3.1, 0), (2.7, 5)], 8, 'blue', tag='post') + lathe([(2.7, 5), (2.7, 14)], 8, 'lime', tag='bars')
    out += lathe([(2.7, 13.9), (3.5, 14.1), (3.5, 19.8), (1.8, 20.2)], 8, 'white', tag='post') + knob(19.6, 21, 2, 'yellow', 'button')

    def stuff(Q, M, tags, mat):
        y, b = np.floor(Q[:, 1] + 1e-3), tags == 'bars'
        mat[b] = 'navy'
        for i in range(3):
            mat[b & (y >= 6 + 3 * i) & (y < 8 + 3 * i)] = 'lime' if i < tier else 'slot'
        mat[(tags == 'post') & (y >= 18)] = 'blue'
        return mat
    return Group(out, stuff)


# ------------------------------------------------------------------------------------------------ the machines

def name_of(base, tier):
    return base + ('' if tier == 1 else f'_lv{tier}')


def button(y, z, lean=48):
    return knob(-1.6, 1.6, 3, 'blue', 'ring', lean, (0, y, z)) + knob(1.2, 2.8, 2, 'yellow', 'button', lean, (0, y, z))


def feeder(tier=1):
    # the pipe from the tank round the slab down to the mouth's side
    pipe = [box(8, 11, 14, 27, -1, 2, 'grey', tag='pipe'), box(7.6, 11.4, 15.6, 17.6, -1.4, 2.4, 'white', tag='collar'), box(7.6, 11.4, 24, 26, -1.4, 2.4, 'white', tag='collar')]
    for y, s in ((28.2, 1), (12.8, -1)):
        pipe += [El((8.9, y, 0.5), (3, 4, 3 - 2 * STEP), rot(z=45 * s), 'grey', 'south north east west', tag='pipe'), box(3.9, 7.9, y + s * 1.1 - 1.5, y + s * 1.1 + 1.5, -1, 2, 'grey', 'south north up down east', tag='pipe')]
        pipe[-2].true = True

    def bands(Q, M, tags, mat):
        y = np.floor(Q[:, 1])
        mat[(tags == 'pipe') & (y >= 18) & (y < 25) & (np.floor(y / 2) % 2 == 0)] = 'navy'
        return mat
    g = [pod(cap=None, lamp=LEAVES).put(z=8.5), tower(bars=tier, card=21), tank(), clamp(-8), Group(pipe, bands), Group(button(17.6, 13.4))]
    return Machine(name_of('auto_feeder_tower', tier), [q.put(8) for q in g])


def collector(tier=1, twin=False):
    def one():
        return [pod().put(z=8.5), tower(), tank()]
    if twin:
        g = [q.put(-1) for q in one()] + [q.put(17) for q in one()]
        g += [lamp_post(tier).put(8, 0, 12.4), clamp(-8, -2).put(8), Group([box(1, 15, 21, 30, -2, 1, 'grey', 'up down north south', tag='clamp')])]
    else:
        g = [q.put(8) for q in one()] + [q.put(8, yaw=90, at=(0, -8)) for q in one()]
        g += [lamp_post(tier).put(20, 0, 4), clamp(-8).put(8)]
    return Machine(name_of('plort_collector_twin_tower' if twin else 'plort_collector_tower', tier), g)


def speaker(y, z, r, hole):
    """A speaker: a dark ring with its hole's front at z, where the renderer draws the cone."""
    def stuff(Q, M, tags, mat):
        d = np.hypot(np.floor(Q[:, 0] + 1e-3) + 0.5, np.floor(Q[:, 1] - y + 1e-3) + 0.5)
        mat[(M[:, 2] > 0.9) & (d < hole + 0.3)] = 'dark'
        return mat
    return Group(disc(r, z - 1.6, z, 'navy', y, tag='ring'), stuff)


def music(tier=1):
    out = plate(7, 23, 44, 3, 9, low=5.5, high=2, faces='south north', ends='up down', tag='shield')
    out += plate(4, 44, 47, 4, 8, high=2, faces='south north', tag='shield')
    out += [box(-5.5, 5.5, 31.5, 42.5, 8, 10, 'blue', 'south up down east west', tag='board')]

    def rivets(Q, M, tags, mat):
        b = (tags == 'board') & (M[:, 2] > 0.9)
        mat[b & (np.abs(Q[:, 0]) > 4.5 - 1e-3) & (np.abs(Q[:, 1] - 37) > 4.5 - 1e-3)] = 'white'
        return mat
    g = [Group(out, rivets), speaker(37, 11, 4, 3), speaker(27, 10, 3, 2)]
    for s in (-1, 1):                                          # the two strips, a little splayed: a third of their light for each level
        lights = [box(-3, 3, 3 + 8 * k, 11 + 8 * k, 1, 1.9, 'lime' if k < tier else 'cream', 'south east west' + (' down' if k == 0 else '') + (' up' if k == 2 else ''), tag='light') for k in range(3)]
        e = plate(5, 0.4, 32, -1.5, 1.5, high=3.5, faces='south north', tag='strip') + [*lights]
        g.append(Group(e).put(s * 4.6, 0, 2, 70 * s))

    def rings(Q, M, tags, mat):
        y = np.floor(Q[:, 1])
        mat[(y >= 3) & (y < 9)] = 'navy'
        mat[((y >= 13) & (y < 15)) | ((y >= 19) & (y < 21))] = 'navy'
        mat[((y >= 9) & (y < 11)) | ((y >= 16) & (y < 18))] = 'cream'
        return mat
    g += [Group(lathe([(3, 0), (3, 25.7), (0, 26.2)], 8, 'grey', 100, 'post'), rings), Group([box(-3, 3, 28, 31, -4, 3, 'grey', 'up down east west', tag='clamp'), box(-4, 4, 28, 31, -12, -4, 'white', tag='clamp')])]
    return Machine(name_of('slime_music_box_tower', tier), [q.put(8) for q in g])


def intake():
    return Machine('plort_intake', [pod(6, 0, 16, 12, 6, 180, guard=15).put(8, 0, 8)])


def garden():
    p = pod(5.8, 5, 21, 15, 5, 180, ((24, 4), (56, 2)), guard=13, lamp=HOOP, look=62)
    p.els += lathe([(5.5, 0), (5.5, 4.2), (6.5, 5.3)], 16, 'grey', tag='plinth')
    p.els += plate(4, 20.5, 24.5, 2, 6, high=1, tag='brow')      # where the renderer writes how many beds are planted
    return Machine('garden_dome', [p.put(8, 0, 8)])


def harvester():
    p = pod(5.8, 0, 13, 10, 4, 180, ((30, 3), (62, 2)), guard=0, cap='navy')

    def cells(Q, M, tags, mat):
        x, y = np.floor(Q[:, 0] + 1e-3) + 0.5, np.floor(Q[:, 1] + 1e-3) + 0.5 - 9
        f = M[:, 2] > 0.9
        ax, ay = np.abs(x), np.abs(y)
        mat[f & (ax < 5) & (ay < 5) & (ax + ay < 8.5)] = 'recess'
        near = np.abs(Q[:, 0]) + np.abs(Q[:, 1] - 9) < 7.1      # not on the board's slanted corners
        mat[f & (ax > 1) & (ax < 4) & (ay > 1) & (ay < 4) & near] = 'card'
        return mat
    back = Group(plate(6, 3, 15, 2, 6, low=2, high=2, faces='south north', ends='up down', tag='back'), cells).put(yaw=180)
    leaves = [box(-0.5, 0.5, 17, 20, -0.5, 0.5, 'leaf', 'north south east west')]
    leaves += [El((s * 2.2, 20.0, 0), (4, 1, 3), rot(z=24 * s), 'leaf', tag='leaf') for s in (-1, 1)]
    return Machine('harvester', [q.put(8, 0, 8) for q in (p, back, Group(leaves))])


def price_sign():
    e = [q for q in plate(8, 0, 16, 0, 3, low=2, high=2, faces='south north', ends='up down', tag='frame') if abs(q.m[0, 0]) < 0.99]
    e += [box(*sorted((s * 8, s * 6)), 2, 14, 0, 3, 'white', f'south north up down {f}', tag='frame') for s, f in ((-1, 'west east'), (1, 'east west'))]
    e += [box(-6, 6, 14, 16, 0, 3, 'white', tag='frame'), box(-6, 6, 0, 2, 0, 3, 'white', tag='foot'),
          box(-6, 6, 2, 14, 1, 2, 'dark', 'south', tag='glass'), box(-6, 6, 2, 14, 0, 1, 'white', 'north', tag='frame')]

    def stuff(Q, M, tags, mat):
        f, ax, y = M[:, 2] > 0.9, np.abs(Q[:, 0]), Q[:, 1]
        mat[f & (tags == 'foot') & (ax < 5)] = 'blue'
        mat[f & (tags == 'frame') & (y > 14) & (ax > 3) & (ax < 5)] = 'grey'
        return mat
    return Machine('plort_price_sign', [Group(e, stuff).put(8)])


def base(r=7.5, rim=1.2):
    return Group(lathe([(r, 0), (r, 0.9), (r - rim, 1.1), (r - rim, 1.9), (0, 2.8)], 16, ('white', 'white', 'blue', 'blue'), tag='base'))


def chimney(y, z, lean, yaw, r=1, long=3, cap=2):
    """A small chimney on a round shoulder: navy neck, grey cap."""
    m, out = rot(y=yaw) @ rot(x=lean), []
    for a, b, w, mat in ((-2, long, 2 * r, 'navy'), (long - STEP, long + cap - STEP, 2 * r + 1, 'grey')):
        out.append(El(rot(y=yaw) @ np.array([0, y, z]) + m @ np.array([0, (a + b) / 2, 0]), (w, b - a, w), m, mat, tag='chimney'))
    return out


def refinery_link():
    p = pod(5.5, 2, 11, 8, 5, 180, ((30, 2), (58, 2)), guard=9, shield='navy', eyes=False, sill=False)
    return Machine('refinery_link_shell', [q.put(yaw=180).put(8, 0, 8) for q in (base(rim=0.8), p, Group(chimney(12, 3.6, 38, 70) + chimney(12, 3.6, 38, -70) + chimney(12, 3.6, 38, 180)))])


def market_link():
    p = pod(4.5, 2, 8, 6, 2, 90, ((35, 2), (66, 2)), guard=6, hole=2, eyes=False, sill=False).put(z=1.6)
    t = tower(0, 16, 1, 5, 4, (10, 14), card=None)
    look = t.stuff

    def prices(Q, M, tags, mat):
        mat, x, y = look(Q, M, tags, mat), np.floor(Q[:, 0] + 1e-4), np.floor(Q[:, 1] + 1e-4)
        g = tags == 'glass'
        for k, h in enumerate((1, 2, 3)):
            mat[g & (x == 2 * k - 2) & (y >= 11) & (y < 10 + h)] = 'lime'
        mat[g & (x == -3) & (y == 12)] = 'yellow'
        return mat
    t.stuff = prices
    return Machine('market_link_shell', [q.put(yaw=180).put(8, 0, 8) for q in (base(), p, t)])


def small(name):
    """What stands where there is no room above: the pod alone."""
    if name == 'slime_music_box':
        out = plate(7, 0, 16, 3, 9, low=2, high=2, faces='south north', ends='up', tag='shield') + [box(-5.5, 5.5, 2.5, 13.5, 8, 10, 'blue', 'south up down east west', tag='board')]
        return Machine(name, [q.put(8) for q in (Group(out), speaker(8, 11, 4, 3))])
    p = pod(6.5, 0, 11, 8, 3, 180, ((42, 4), (72, 1)), guard=9, lamp=LEAVES if name == 'auto_feeder' else SUN, cap='yellow' if name == 'auto_feeder' else 'blue', eyes=name != 'auto_feeder')
    return Machine(name, [p.put(8, 0, 8)])


SILO_TOP = {1: 16, 2: 19, 3: 22, 4: 25}                         # where the dome begins


def silo(ports):
    top = SILO_TOP[ports]
    out = lathe([(7.5, 0), (7.5, 2), (5.2, 2.3)], 16, 'grey', tag='base') + lathe([(5.7, 2), (5.7, 9)], 8, 'navy', tag='core')
    for k in range(8):                                         # the cage below, as wide as the tank
        m = rot(y=45 * k + 22.5)
        out.append(El(m @ np.array([0, 5.5, 5.5]), (2, 7.4, 2), m, 'grey', 'south east west', tag='strut'))
    out += lathe([(5.5, 4.7), (6.1, 5.5), (5.5, 6.3)], 16, 'white', tag='hoop')
    out += lathe([(5.5, 8.8), (6.8, 9), (6.8, 14), (6.3, 14.2)], 16, 'white', tag='belt')
    if top > 14:
        out += lathe([(6.4, 14), (6.4, top)], 16, 'white', tag='wall')
    plates, r, y = dome(6.4, top, ((30, 4), (62, 2)), mat='navy', span=180)
    out += plates + knob(y - 0.8, y + 0.7, 3, 'grey', 'cap')
    m = rot(y=45)                                              # the little chimney with its lamp
    out.append(El(m @ np.array([0, y - 0.6, 4.4]), (1, 3, 1), m, 'grey', 'north south east west', tag='pole'))
    see = [El(m @ np.array([0, y + 1.5, 4.4]), (2, 2, 2), m, 'green')]

    def stuff(Q, M, tags, mat):
        x, y, z = Q.T
        b = tags == 'belt'
        ang = np.degrees(np.arctan2(x, z)) % 90 - 45           # blue print between the outlets
        mat[b & ((y < 10) | (y > 13))] = 'navy'
        mat[b & (((y > 11) & (y < 12) & (np.abs(ang) < 22)) | ((y > 10) & (y < 11) & (np.abs(ang + 6) < 13))) & (np.floor(ang / 5) % 4 != 0)] = 'blue'
        w, up = tags == 'wall', top - y
        mat[w & (up < 1)] = 'navy'
        if top > 16:
            mat[w & (up > 1) & (up < 4)] = 'blue'
            mat[w & (up > 2) & (up < 3) & (np.floor(ang / 6) % 3 > 0) & (np.abs(ang) < 26)] = 'white'
            mat[w & (up > 4) & (np.floor(up - 4) % 3 == 0)] = 'navy'
        return mat

    def screen(Q, M, tags, mat):
        x, y = np.floor(Q[:, 0] + 1e-4) + 0.5, np.floor(Q[:, 1] + 1e-4) + 0.5
        f, ax = M[:, 2] > 0.9, np.abs(x)
        mat[f & (ax < 4) & (y > 5) & (y < 18) & ~((ax > 3) & ((y < 6) | (y > 17)))] = 'recess'
        for low in (6, 10, 14):
            mat[f & (ax < 4) & (y > low) & (y < low + 3)] = 'icon'
        mat[f & (x > -2) & (x < 4) & (y > 2.6) & (y < 5)] = 'dark'
        return mat
    g = [Group(out, stuff, see)]
    for k in range(ports):
        g.append(Group(plate(5, 2, 19, 3, 8, high=2, tag='panel'), screen, [El((-2.9, 3.5, 8.1), (2, 2, 1), None, 'green', 'south up down east west')]).put(y=-STEP * (k % 2), yaw=180 - 90 * k))
    return Machine(f'silo_p{ports}', [q.put(8, 0, 8) for q in g])


def refinery_body():
    n = 24
    out = lathe([(21, 0), (21, 1.9), (17.4, 2.4), (17.4, 1.2), (6.4, 2.4)], n, ('blue', 'blue', 'grey', 'grey'), tag='foot')
    out += lathe([(8, 1.9), (6.4, 4), (8.3, 7.2), (14.9, 11.7), (18, 18)], n, 'navy', tag='bowl')
    out += lathe([(18, 18), (18.5, 23)], n, 'white', tag='belt') + lathe([(18.4, 22.8), (19.1, 24), (17.8, 25.1)], n, 'navy', tag='hoop')
    plates, r, y = dome(18, 25, ((20, 6), (48, 7), (74, 7)), n, 'navy', 180)
    out += plates + knob(y - 0.7, y + 0.8, 5, 'grey', 'cap')
    cable = [e for e in lathe([(21.1, 6.7), (22, 7.7), (21.1, 8.7), (20.2, 7.7), (21.1, 6.7)], n, 'navy', tag='cable') if e.c[2] < 12]
    for s in (-1, 1):                                          # the cable round its back, down to the foot in front
        a = math.degrees(math.acos(12 / 21.1)) + 2
        cable.append(El(rot(y=a * s) @ np.array([0, 4.8, 21.1]), (1.6, 6.4, 1.6), rot(y=a * s), 'navy', 'south north east west', tag='cable'))
        cable[-1].true = True
    out += cable
    for a in (45, 135, 225, 315):                              # the legs, from the belt out to the foot
        m = rot(y=a) @ rot(x=-5)
        out.append(El(rot(y=a) @ np.array([0, 11.4, 19.2]), (3, 21, 3), m, 'grey', 'north south east west up', tag='leg'))

    def stuff(Q, M, tags, mat):
        x, y, z = Q.T
        d, ang = np.hypot(x, z), np.degrees(np.arctan2(x, z))
        mat[(tags == 'foot') & (M[:, 1] > 0.9) & (d < 18.2)] = 'white'
        b = tags == 'belt'
        mat[b & (((y > 20) & (y < 21)) | ((y > 21) & (y < 22) & (np.floor(ang / 3) % 3 > 0))) & (np.abs(np.abs(ang % 120 - 60) - 25) < 11)] = 'blue'
        mat[(tags == 'leg') & (y > 15)] = 'white'
        mat[(tags == 'leg') & (y > 13) & (y < 15)] = 'navy'
        return mat
    port = pod(5.6, 9, 19, 16, 5, 90, ((26, 3), (58, 3)), guard=0).put(z=16.4)
    return Machine('refinery_formed_body', [q.put(8, 0, 8) for q in (Group(out, stuff), port)])


def refinery_chimneys():
    out = []
    for yaw in (0, 120, 240):
        m, at = rot(y=yaw) @ rot(x=36), rot(y=yaw) @ np.array([0, 0.6, 11.0])
        part = lathe([(3.5, -3), (3.5, 0.8), (2.5, 1.1)], 8, 'grey', tag='collar') + lathe([(2.6, 1), (2.6, 6)], 8, 'navy', tag='neck')
        part += lathe([(2.5, 5.9), (3.6, 6.1), (3.6, 8.7), (0, 9.2)], 8, 'grey', tag='lid')
        for e in part:
            e.level = e.c[1]
        out += turned(part, m, at)

    def stuff(Q, M, tags, mat):
        n = tags == 'neck'
        up = np.full(len(Q), 99.0)
        for yaw in (0, 120, 240):
            m, at = rot(y=yaw) @ rot(x=36), rot(y=yaw) @ np.array([0, 0.6, 11.0])
            L = (Q - at) @ m
            near = np.hypot(L[:, 0], L[:, 2]) < 4.2
            up[near] = L[near, 1]
        mat[n & (up > 3) & (up < 5)] = 'lime'
        return mat
    return Machine('refinery_formed_chimneys', [Group(out, stuff).put(8, 0, 8)])


def cubes():
    """The blocks the refinery is put together from: full cubes in its colours."""
    c = {k: RAMPS[k][0] for k in RAMPS}
    rgb = lambda name, i: np.array([*np.round(255 * np.array(c[name][i])), 255]).astype(np.uint8)
    yy, xx = np.mgrid[0:16, 0:16]

    def fill(a, x0, x1, y0, y1, name, i):
        a[y0:y1 + 1, x0:x1 + 1] = rgb(name, i)

    def grain(a, where, name, i, seed):                        # soft patches of the next tone, two to six px each
        r = np.random.default_rng(seed)
        for _ in range(9):
            x, y, w, h = r.integers(0, 15), r.integers(0, 15), r.integers(2, 4), r.integers(1, 3)
            p = where & (xx >= x) & (xx < x + w) & (yy >= y) & (yy < y + h)
            a[p] = rgb(name, i)

    def frame(a, name, i):                                     # lit from the upper left
        fill(a, 0, 15, 15, 15, name, i - 2)
        fill(a, 15, 15, 0, 15, name, i - 2)
        fill(a, 0, 15, 0, 0, name, i + 2)
        fill(a, 0, 0, 0, 15, name, i + 2)
        a[0, 15] = a[15, 0] = rgb(name, i)

    def casing(seed):
        a = np.zeros((16, 16, 4), np.uint8)
        fill(a, 0, 15, 0, 15, 'navy', 3)
        inner = (xx > 3) & (xx < 12) & (yy > 3) & (yy < 12)
        frame(a, 'navy', 3)
        fill(a, 3, 12, 3, 12, 'navy', 2)
        fill(a, 4, 12, 4, 12, 'navy', 4)
        a[inner] = rgb('navy', 3)
        grain(a, inner, 'navy', 2, seed)
        grain(a, inner, 'navy', 4, seed + 8)
        grain(a, inner, 'navy', 2, seed + 3)
        for x in (1, 13):
            for y in (1, 13):
                fill(a, x, x + 1, y, y + 1, 'grey', 4)
                a[y, x] = rgb('grey', 5)
                a[y + 1, x + 1] = rgb('grey', 3)
        return a

    front = casing(5)
    d = np.hypot(xx - 7.5, yy - 8.5)
    for r, name, i in ((6.2, 'white', 6), (4.6, 'grey', 4), (3.7, 'dark', 1)):
        front[d < r] = rgb(name, i)
    front[(d < 6.2) & (d >= 4.6) & (xx + yy > 18)] = rgb('white', 4)
    front[(d < 4.6) & (d >= 3.7) & (xx + yy < 14)] = rgb('grey', 2)
    for x, y in ((7, 8), (8, 8), (7, 9), (8, 9), (7, 6), (8, 6), (7, 11), (8, 11), (5, 8), (5, 9), (10, 8), (10, 9)):
        front[y, x] = rgb('lime', 2)
    fill(front, 6, 9, 1, 1, 'blue', 4)
    fill(front, 3, 4, 2, 2, 'green', 2)
    fill(front, 11, 12, 2, 2, 'green', 2)

    top = np.zeros((16, 16, 4), np.uint8)
    fill(top, 0, 15, 0, 15, 'blue', 4)
    frame(top, 'blue', 4)
    fill(top, 2, 13, 2, 13, 'white', 6)
    fill(top, 3, 13, 3, 13, 'white', 4)
    floor = (xx > 2) & (xx < 13) & (yy > 2) & (yy < 13)
    top[floor] = rgb('grey', 4)
    grain(top, floor, 'grey', 3, 8)
    grain(top, floor, 'grey', 5, 21)

    side = np.zeros((16, 16, 4), np.uint8)
    fill(side, 0, 15, 0, 15, 'grey', 4)
    frame(side, 'grey', 4)
    for y, i in enumerate((6, 5, 4, 4, 3)):
        fill(side, 0, 15, y, y, 'blue', i)
    fill(side, 0, 15, 5, 5, 'white', 6)
    fill(side, 0, 15, 6, 6, 'grey', 2)
    grain(side, (yy > 6) & (yy < 15) & (xx > 0) & (xx < 15), 'grey', 3, 4)
    for y in (8, 11):
        fill(side, 4, 11, y, y, 'grey', 1)
        fill(side, 4, 11, y + 1, y + 1, 'grey', 0)
        fill(side, 4, 11, y + 2, y + 2, 'grey', 5)
    files = {f'textures/block/refinery_{n}.png': a for n, a in (('casing', casing(5)), ('terminal_front', front), ('base_top', top), ('base_side', side))}
    corner = 8.0 * np.array(np.meshgrid(*[(-1, 1)] * 3)).T.reshape(-1, 3)
    look = {'particle': 'casing', 'north': 'casing', 'south': 'terminal_front', 'east': 'casing', 'west': 'casing', 'up': 'casing', 'down': 'casing'}
    files['models/block/refinery.json'] = {'parent': 'minecraft:block/cube', 'textures': {k: f'mcslime:block/refinery_{v}' for k, v in look.items()}, 'display': poses(corner, 0, 0.4)}
    return files


MIDDLE = (0, 1, 0)                                             # the towers are drawn by their middle block
BUILD = {'auto_feeder_tower': (feeder, MIDDLE, 3, True), 'plort_collector_tower': (collector, MIDDLE, 3, False), 'plort_collector_twin_tower': (lambda t=1: collector(t, True), MIDDLE, 3, False),
         'slime_music_box_tower': (music, MIDDLE, 3, True), 'plort_intake': (intake,), 'garden_dome': (garden,), 'harvester': (harvester,), 'plort_price_sign': (price_sign,),
         'refinery_link_shell': (refinery_link,), 'market_link_shell': (market_link,),
         **{f'silo_p{k}': (lambda k=k: silo(k),) for k in (1, 2, 3, 4)}, 'refinery_formed_body': (refinery_body, MIDDLE, 1, False), 'refinery_formed_chimneys': (refinery_chimneys,),
         **{n: (lambda n=n: small(n),) for n in ('auto_feeder', 'plort_collector', 'slime_music_box')}, 'refinery_blocks': (cubes,)}


# what shows a machine as an item: (the model that only poses it, or None: its own; how far round its front is from the south; how large it is in the hand)
ITEMS = {'auto_feeder_tower': ('block/auto_feeder_item', 0, 0.25), 'plort_collector_tower': ('block/plort_collector_item', 0, 0.25), 'slime_music_box_tower': ('block/slime_music_box_item', 0, 0.25),
         'plort_intake': (None, 0, 0.4), 'garden_dome': ('item/garden_dome', 0, 0.4), 'harvester': (None, 0, 0.4), 'plort_price_sign': ('item/plort_price_sign', 0, 0.4),
         'silo_p1': (None, 180, 0.35), 'market_link_shell': (None, 180, 0.4), 'refinery_link_shell': (None, 180, 0.4)}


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


def build(n):
    """{file: what it holds} of one machine, and a line about it."""
    if n == 'refinery_blocks':
        files = cubes()
        return files, f'{n:28s} {len(files)} files'
    make, cell, tiers, diag = (*BUILD[n], (0, 0, 0), 1, False)[:4] if len(BUILD[n]) == 1 else BUILD[n]
    files, t = {}, make().bake()
    bad, (els, faces) = flicker(t.els), t.counts()
    P = np.concatenate([e.c + (e.m @ (e.h * np.array(np.meshgrid(*[(-1, 1)] * 3)).T.reshape(-1, 3)).T).T for e in t.els + t.eyes])
    line = f'{n:28s} {els:4d} elements {faces + sum(len(e.faces) for e in t.eyes):4d} faces  {t.tw} x {t.th}  px {np.round(P.min(0), 1)} .. {np.round(P.max(0), 1)}  eyes {[list(np.round(e.c, 1)) for e in t.eyes]}  too near {len(bad)}'
    for q in sorted({(t.els[i].tag, f, t.els[j].tag, g, float(p)) for i, f, j, g, p, a in bad}):
        line += f'\n      {q}'
    files[f'textures/block/{n}.png'] = t.rgba
    files[f'models/block/{n}.json'] = t.model(cell)
    if n in ITEMS:
        item, front, hand = ITEMS[n]
        shown = {'display': poses(P - 16.0 * np.array(cell) - 8, front, hand)}
        if item:
            files[f'models/{item}.json'] = {'parent': f'mcslime:block/{n}'} | shown
        else:
            files[f'models/block/{n}.json'] |= shown
    if diag:
        files[f'models/block/{n}_diag.json'] = t.model(cell, 45)
    for k in range(2, tiers + 1):                              # the same model, other lamps lit
        other = make(k).bake()
        files[f'textures/block/{n}_lv{k}.png'] = other.rgba
        if [e.mat in LIT for e in other.els] != [e.mat in LIT for e in t.els]:
            for d, turn in (('', 0), ('_diag', 45)) if diag else (('', 0),):
                files[f'models/block/{n}_lv{k}{d}.json'] = other.model(cell, turn)
            continue
        for d in ('', '_diag') if diag else ('',):
            files[f'models/block/{n}_lv{k}{d}.json'] = {'parent': f'mcslime:block/{n}{d}', 'textures': {'0': f'mcslime:block/{n}_lv{k}', 'particle': f'mcslime:block/{n}_lv{k}'}}
    return files, line


def main(build=build, every=tuple(BUILD)):
    from concurrent.futures import ProcessPoolExecutor
    names = [a for i, a in enumerate(sys.argv[1:], 1) if not a.startswith('--') and sys.argv[i - 1] != '--to'] or every
    to = Path(sys.argv[sys.argv.index('--to') + 1]) if '--to' in sys.argv else ASSETS
    files = {}
    with ProcessPoolExecutor(5) as pool:
        for f, line in pool.map(build, names):
            print(line)
            files |= f
    return save({f: d for f, d in files.items() if not (f.endswith('.png') and locked(to / f))}, to)


if __name__ == '__main__':
    raise SystemExit(1 if main() and '--check' in sys.argv else 0)
