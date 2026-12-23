"""Shared by build_sky_ivy.py and build_sky_plants.py: leaves painted as small sprites -> one sheet -> flat, tilted planes in block models.

A plant is a list of Leaf (a sprite on a plane: middle, turn), in px round the upright line x = z = 8 of its cell. One texel is one
px (16 to a block) whatever the turn, because a plane is exactly as large as its sprite. Both sides show the same outline. The
light is in the sprites, so the models carry shade_direction_override up and look the same whichever way a block faces.
"""
import math

import numpy as np

import sky_kit as kit
from sky_kit import El, num, rot

NONE = -99


def ramp(*h):
    return np.array([[int(c[i:i + 2], 16) for i in (1, 3, 5)] for c in h], float)


class Sprite:
    """Tones (whole numbers into a ramp, NONE = clear) that turn into colours; other parts can be put on top in other ramps."""

    def __init__(self, w, h):
        self.w, self.h = w, h
        self.rgb, self.on = np.zeros((h, w, 3)), np.zeros((h, w), bool)

    def put(self, tones, colours, x=0, y=0):
        """tones: rows from the top; x, y: its left upper corner."""
        t = np.array(tones)
        for j in range(t.shape[0]):
            for i in range(t.shape[1]):
                if t[j, i] != NONE and 0 <= x + i < self.w and 0 <= y + j < self.h:
                    self.rgb[y + j, x + i], self.on[y + j, x + i] = colours[int(np.clip(t[j, i], 0, len(colours) - 1))], True
        return self

    def rgba(self):
        return np.dstack([self.rgb, np.where(self.on, 255, 0)]).round().astype(np.uint8)


def table(*rows, add=0):
    """Rows of digits (a tone each) and dots (clear)."""
    w = max(map(len, rows))
    return np.array([[NONE if c in '. ' else int(c) + add for c in r.ljust(w, '.')] for r in rows])


def leaves(w, h, spots, shapes, seed=1, wrap=False, dark=2):
    """Tones of leaves laid like tiles: each hangs over the ones below it and throws a dark edge on them. spots: (left, top, shape
    number, tone added), drawn from the lowest up. wrap: what leaves the sheet on one side comes in on the other."""
    out = np.full((h, w), NONE)

    def at(j, i):
        if wrap:
            return j % h, i % w
        return (j, i) if 0 <= j < h and 0 <= i < w else None

    for x, y, k, add in sorted(spots, key=lambda s: -s[1]):
        t = shapes[k]
        body = [(j, i) for j in range(t.shape[0]) for i in range(t.shape[1]) if t[j, i] != NONE]
        for j, i in body:                                       # the shade under it, on leaves that are there
            p = at(y + j + 1, x + i)
            if p and out[p] != NONE and (j + 1, i) not in body:
                out[p] -= dark
        for j, i in body:
            p = at(y + j, x + i)
            if p:
                out[p] = t[j, i] + add
    return out


class Leaf(El):
    """A sprite standing on a plane. m turns its own x (to the right), y (up) and z (towards who looks at it)."""

    def __init__(self, name, sprite, c, m=None, faces='south north', upper=None):
        super().__init__(c, (sprite.w, sprite.h, 0), m, name, faces)
        self.sprite, self.upper = sprite, upper or name         # upper: the sprite on its north side, the one a leaning leaf turns up

    @staticmethod
    def hung(name, sprite, top, m, faces='south north', upper=None):
        """Placed by the middle of its upper edge."""
        return Leaf(name, sprite, np.array(top, float) - m @ np.array([0, sprite.h / 2, 0]), m, faces, upper)

    @staticmethod
    def stood(name, sprite, foot, m, faces='south north', upper=None):
        """Placed by the middle of its lower edge."""
        return Leaf(name, sprite, np.array(foot, float) + m @ np.array([0, sprite.h / 2, 0]), m, faces, upper)

    def tip(self):
        return self.c + self.m @ np.array([0, self.sprite.h / 2, 0])


class Sheet:
    """All sprites of one texture, each in a place of its own with a frame 1 px wide that goes on with its edge (none at the sheet's
    edge): the game mixes the last texel of a face with the next one in the sheet. Clear texels take their neighbours' colour."""

    def __init__(self, texture, sprites):
        self.texture = texture
        items = sorted(sprites.items(), key=lambda t: (-t[1].h, -t[1].w, t[0]))
        for size in (16, 32, 64, 128):
            sky, self.at = [0] * size, {}
            for name, s in items:
                best = None
                for x in range(0, size - s.w + 1):
                    y = max(sky[max(0, x - 1):x + s.w + 1])
                    y += y > 0
                    if y + s.h <= size and (best is None or y < best[0]):
                        best = (y, x)
                if best is None:
                    break
                self.at[name] = (best[1], best[0], s.w, s.h)
                a, b = max(0, best[1] - 1), min(size, best[1] + s.w + 1)
                sky[a:b] = [best[0] + s.h + 1] * (b - a)
            else:
                break
        else:
            raise SystemExit(f'{texture}: too many sprites for 128 x 128')
        self.size, img, on = size, np.zeros((size, size, 3)), np.zeros((size, size), bool)
        for name, (x, y, w, h) in self.at.items():
            s = sprites[name]
            ys, xs = (np.arange(max(0, a - 1), min(size, a + n + 1)) for a, n in ((y, h), (x, w)))
            at, own = np.ix_(ys, xs), np.ix_(np.clip(ys - y, 0, h - 1), np.clip(xs - x, 0, w - 1))
            on[at], img[at] = s.on[own], np.where(s.on[own][..., None], s.rgb[own], 0)
        known = on.copy()
        while not known.all():
            for ax, d in ((0, 1), (0, -1), (1, 1), (1, -1)):
                k, n = np.roll(known, d, ax), np.roll(img, d, ax)
                new = k & ~known
                img[new], known[new] = n[new], True
        self.rgba = np.dstack([img, np.where(on, 255, 0)]).round().astype(np.uint8)
        self.used = sum(w * h for _, _, w, h in self.at.values()) / size ** 2

    def uv(self, name, back=False):
        x, y, w, h = self.at[name]
        k = 16 / self.size
        a = [x * k, y * k, (x + w) * k, (y + h) * k]
        return [num(v, 4) for v in ([a[2], a[1], a[0], a[3]] if back else a)]

    def element(self, e, by=(0, 0, 0), scale=1.0, mid=None):
        """Its json; for an item scale and mid shrink the whole thing round mid into the middle of the cell."""
        c = e.c + np.array(by, float) if mid is None else 8 + scale * (e.c - mid)
        h, d = e.h * scale, 3 if scale == 1.0 else 4
        out = {'from': [num(v, d) for v in c - h], 'to': [num(v, d) for v in c + h]}
        turns = [num(v) for v in kit.euler(e.m)]
        axes = [(k, v) for k, v in zip('xyz', turns) if v]
        if axes:
            out['rotation'] = {'origin': [num(v, d) for v in c], **({'axis': axes[0][0], 'angle': axes[0][1]} if len(axes) == 1 else dict(zip('xyz', turns)))}
        out['shade_direction_override'] = 'up'
        out['faces'] = {f: {'uv': self.uv(e.upper if f == 'north' else e.mat, f == 'north'), 'texture': '#0'} for f in e.faces}
        return out

    def model(self, els, by=(0, 0, 0)):
        t = f'mcslime:block/{self.texture}'
        out = {'ambientocclusion': False, 'render_type': 'minecraft:cutout', 'textures': {'0': t, 'particle': t}, 'elements': [self.element(e, by) for e in els]}
        for e in out['elements']:
            if any(not -16 <= v <= 32 for v in e['from'] + e['to']):
                raise SystemExit(f'{self.texture}: {e["from"]} {e["to"]} reaches past its cell')
        return out

    def item(self, els, size=15.0, turn=(20, 30, 0)):
        """The whole plant as small as an item: size px at its longest, or less where it would reach out of the slot once turned."""
        p = np.concatenate([[e.c + e.m @ (e.h * np.array([a, b, 0])) for a in (-1, 1) for b in (-1, 1)] for e in els])
        lo, hi = p.min(0), p.max(0)
        mid, t = (lo + hi) / 2, f'mcslime:block/{self.texture}'
        seen = (p - mid) @ (kit.rot(x=turn[0]) @ kit.rot(y=turn[1]) @ kit.rot(z=turn[2])).T
        k = min(1.0, size / (hi - lo).max(), 8 / np.abs(seen[:, :2]).max())
        k = 0.9999 if k == 1.0 else k
        show = lambda s, r=(0, 0, 0), up=0: {'rotation': list(r), 'translation': [0, up, 0], 'scale': [s, s, s]}
        return {'parent': 'minecraft:block/block', 'ambientocclusion': False, 'render_type': 'minecraft:cutout',
                'display': {'gui': show(1.0, turn), 'ground': show(0.6, up=3), 'fixed': show(1.0, (0, 180, 0)), 'thirdperson_righthand': show(0.6, (75, 45, 0), 2.5),
                            'firstperson_righthand': show(0.6, (0, 45, 0))},
                'textures': {'0': t, 'particle': t}, 'elements': [self.element(e, scale=k, mid=mid) for e in els]}


def noise(seed):
    return np.random.default_rng(seed)
