"""An arch of ice in one smooth skin and one smooth body that grows out of the rock beside it.

Both are surfaces where a field is nought, cut into triangles that share their corners, so that nothing overlaps and nothing gapes. The body is painted by the way the smoothed surface faces, not by the way each triangle lies.
"""
import os

import numpy as np
from PIL import Image
from scipy.ndimage import distance_transform_edt, gaussian_filter, map_coordinates

import copper_trim as trim

GAP = .28                                                            # from the skin to the solid ice, in blocks: 4 pixels
STEP = .25                                                           # blocks between two samples of the field
DEEP_IN = .12                                                        # how far the rounded rock lies within the blocks
LIGHTS = range(600, 1001, 25)                                        # the body's shades, thousandths
CLEAR = (102, 82, 62, 42, 22)                                    # the skin's, from whole to nearly gone
trim.GLASS.update({f'icebody{k}': f'labyrinth_ice_body_{k}' for k in LIGHTS})
trim.GLASS.update({f'iceskin{k}': f'labyrinth_ice_skin_{k}' for k in CLEAR})


def paint():
    """the textures: one colour each"""
    for name, colour in [(f'body_{k}', (*(np.array([96, 122, 238]) * k / 1000).round().astype(int).tolist(), 255)) for k in LIGHTS] + [(f'skin_{k}', (144, 187, 254, k)) for k in CLEAR]:
        Image.new('RGBA', (16, 16), colour).save(os.path.join(trim.RES, 'textures', 'block', f'labyrinth_ice_{name}.png'))


def round_ring(c, e, f, n=8):
    """n points round the middle c, on the oval with the half axes e and f: the flats of the figure lie on the oval's sides"""
    k = 1.04
    a = (np.arange(n) + .5) * 2 * np.pi / n
    return c + k * (np.cos(a)[:, None] * e + np.sin(a)[:, None] * f)


def within(p, rings):
    """whether p lies inside the piece"""
    for r, q in zip(rings, rings[1:]):
        r, q = np.asarray(r), np.asarray(q)
        a, b = r.mean(0), q.mean(0)
        t = (p - a) @ (b - a) / max((b - a) @ (b - a), 1e-9)
        if not -.05 <= t <= 1.05:
            continue
        s = r * (1 - t) + q * t
        m = s.mean(0)
        w = np.linalg.svd(s - m, full_matrices=False)[2][:2]
        h = np.abs((s - m) @ w.T).max(0)
        if (((p - m) @ w.T / h) ** 2).sum() < 1:
            return True
    return False


def filled(pieces, at):
    """which of the points lie in one of the pieces (rings of points)"""
    out = np.zeros(at.shape[:-1], bool)
    for rings in pieces:
        for r, q in zip(rings, rings[1:]):
            r, q = np.asarray(r, float), np.asarray(q, float)
            a, b = r.mean(0), q.mean(0)
            box = np.concatenate([r, q])
            near = ((at > box.min(0) - .1) & (at < box.max(0) + .1)).all(-1) & ~out
            p = at[near]
            if not len(p):
                continue
            t = np.clip((p - a) @ (b - a) / max((b - a) @ (b - a), 1e-9), 0, 1)
            m = a + (b - a) * t[:, None]
            w = np.linalg.svd((r + q) / 2 - (a + b) / 2, full_matrices=False)[2]
            h0, h1 = np.abs((r - a) @ w[:2].T).max(0), np.abs((q - b) @ w[:2].T).max(0)
            h = np.maximum(h0 + (h1 - h0) * t[:, None], .05)
            d = p - m
            out[near] |= ((d @ w[:2].T / h) ** 2).sum(1) < 1
    return out


def far(inside):
    return (distance_transform_edt(~inside) - distance_transform_edt(inside)) * STEP


def clip(p, f):
    """the part of a triangle where f > 0, in triangles"""
    poly = []
    for i in range(3):
        j = (i + 1) % 3
        if f[i] > 0:
            poly.append(p[i])
        if (f[i] > 0) != (f[j] > 0):
            poly.append(p[i] + (p[j] - p[i]) * f[i] / (f[i] - f[j]))
    return [np.array([poly[0], poly[i], poly[i + 1]]) for i in range(1, len(poly) - 1)]


def hood_of(at, cuts, axis):
    """how far points lie from a bent sheet round the axis x through `axis`: cuts are (angle, lines of radius, x, half the thickness)"""
    deg = np.array([c[0] for c in cuts], float)
    L = np.array([c[1] for c in cuts], float)                        # angle, point of the line, (radius, x, half)
    d = at - axis
    rho, x = np.hypot(d[..., 1], d[..., 2]), d[..., 0]
    a = np.degrees(np.arctan2(d[..., 1], d[..., 2]))
    a = np.where(a < (deg[0] + deg[-1]) / 2 - 180, a + 360, a)
    b = np.clip(a, deg[0], deg[-1])
    i = np.clip(np.searchsorted(deg, b) - 1, 0, len(deg) - 2)
    t = ((b - deg[i]) / (deg[i + 1] - deg[i]))[..., None, None]
    l = L[i] * (1 - t) + L[i + 1] * t
    p, best = np.stack([rho, x], -1), np.full(rho.shape, 99.)
    for k in range(l.shape[-2] - 1):
        u, v = l[..., k, :], l[..., k + 1, :]
        e = v[..., :2] - u[..., :2]
        g = np.clip(((p - u[..., :2]) * e).sum(-1) / np.maximum((e ** 2).sum(-1), 1e-9), 0, 1)
        best = np.minimum(best, np.linalg.norm(p - u[..., :2] - e * g[..., None], axis=-1) - (u[..., 2] * (1 - g) + v[..., 2] * g))
    return np.hypot(np.maximum(best, 0), np.radians(np.abs(a - b)) * rho) + np.minimum(best, 0) * (a == b)


class Smooth:
    def __init__(self, rock, pieces, lo, hi, soft, way, hood=None):
        """rock: the cells of the blocks; pieces: the arch's shapes; lo, hi: the corners of the room; way: how far a point lies outside the way through (less than nought: in it)"""
        self.lo, n = np.array(lo, float), ((np.array(hi) - lo) / STEP).astype(int)
        at = np.moveaxis(np.indices(n), 0, -1) * STEP + self.lo + STEP / 2
        full, k = np.zeros(n, bool), int(1 / STEP)
        for c in rock:
            i = ((np.array(c) - self.lo) / STEP).astype(int)
            if (i >= 0).all() and (i < n).all():
                full[i[0]:i[0] + k, i[1]:i[1] + k, i[2]:i[2] + k] = True
        parts = [gaussian_filter(far(filled([p], at)), .3 / STEP) for p in (pieces[1:] if hood else pieces)]
        if hood:                                                                                            # the sheet with its folds, as measured
            parts.append(gaussian_filter(hood_of(at, *hood), .12 / STEP))
        self.skin = np.min(parts, 0)                                                                        # each piece smooth, a fold where two meet
        core = self.skin + GAP
        stone = gaussian_filter(far(full), .8 / STEP) + DEEP_IN
        stone += np.clip((self.skin - 2) / 1.4, 0, 1) * 1.3                                                 # sinks into the blocks away from the arch
        h = np.clip(.5 + (core - stone) / (2 * soft), 0, 1)
        joined = core * (1 - h) + stone * h - soft * h * (1 - h)
        self.field = gaussian_filter(np.minimum(core, np.maximum(joined, -way(at))), .15 / STEP)
        self.dent = gaussian_filter(self.field - gaussian_filter(self.field, .55 / STEP), .2 / STEP)                                  # more than nought in a fold, less on a ridge

    def of(self, what, p):
        return map_coordinates(what, ((np.atleast_2d(p) - self.lo) / STEP - .5).T, order=1, mode='nearest')

    def slope(self, what, p, d=.3):
        p = np.atleast_2d(p)
        g = np.stack([self.of(what, p + e) - self.of(what, p - e) for e in np.eye(3) * d], 1)
        return g / np.maximum(np.linalg.norm(g, axis=1), 1e-9)[:, None]

    def clear(self, cell):
        """whether a block close to the arch stands out of the joined surface"""
        p = np.array([(x, y, z) for x in (.2, .8) for y in (.2, .8) for z in (.2, .8)]) + cell
        return self.of(self.skin, np.array(cell) + .5)[0] < 1.7 and self.of(self.field, p).max() > .3

    def mesh(self, what, size):
        """the surface where `what` is nought, in triangles whose corners run round against the clock seen from outside; they lie on the folds"""
        F, W = what[::size, ::size, ::size], STEP * size
        out, n = F > 0, F.shape
        at = lambda i: self.lo + STEP / 2 + np.array(i) * W
        spot = {}

        def corner(c):
            if c not in spot:
                cut = []
                for k in range(3):
                    for a in (0, 1):
                        for b in (0, 1):
                            p = [0, 0, 0]
                            p[(k + 1) % 3], p[(k + 2) % 3] = a, b
                            q = list(p)
                            q[k] = 1
                            i, j = tuple(np.add(c, p)), tuple(np.add(c, q))
                            if out[i] != out[j]:
                                l = np.linspace(0, 1, size + 1)
                                v = self.of(what, at(i) + (at(j) - at(i)) * l[:, None])
                                s = int(np.argmax((v[1:] > 0) != (v[:-1] > 0)))
                                cut.append(at(i) + (at(j) - at(i)) * (l[s] + v[s] / (v[s] - v[s + 1]) / size))
                cut = np.array(cut)
                m, N = cut.mean(0), self.slope(what, cut, .15)
                x = m + np.linalg.solve(N.T @ N + .3 * np.eye(3), N.T @ ((cut - m) * N).sum(1))
                spot[c] = np.clip(x, at(c), at(np.add(c, 1)))
            return spot[c]
        for k in range(3):
            a, b = (k + 1) % 3, (k + 2) % 3
            e = np.eye(3, dtype=int)
            for i in np.argwhere(np.diff(out, axis=k)):
                if min(i[a], i[b]) < 1 or max(i[a] - n[a], i[b] - n[b]) > -2:
                    continue
                q = np.array([corner(tuple(int(v) for v in i - e[a] * s - e[b] * t)) for s, t in ((1, 1), (0, 1), (0, 0), (1, 0))])
                ways = []
                for t in (((0, 1, 2), (0, 2, 3)), ((1, 2, 3), (1, 3, 0))):
                    c = [np.cross(q[y] - q[x], q[z] - q[x]) for x, y, z in t]
                    c = [v / max(np.linalg.norm(v), 1e-9) for v in c]
                    ways.append((abs(c[0] @ c[1]), t))
                for t in max(ways)[1]:
                    yield q[list(t if out[tuple(i + e[k])] else t[::-1])]

    def lay(self, G, size=2, folds=4.5):
        """body and skin; how many parts each took. folds: how dark they are painted"""
        body = skin = 0
        for p in self.mesh(self.field, size):
            m = p.mean(0)
            if self.of(self.skin, m)[0] > 3.6 or all(tuple(int(v) for v in np.floor(q)) in G for q in (*(p * .98 + m * .02), *((p + p[[1, 2, 0]]) * .49 + m * .02), m)):
                continue
            n = self.slope(self.field, m, .45)[0]
            light = (n[0] ** 2 * .6 + n[2] ** 2 * .8 + n[1] ** 2 * (1 if n[1] > 0 else .6)) * 1000
            light *= 1 - float(np.clip(self.of(self.dent, m)[0] * folds - .02, -.12, .4))                    # darker in the folds, as SR2 paints them
            body += trim.triangle(p, f'icebody{int(np.clip(round(light / 25) * 25, 600, 1000))}')
        for p in [q for p in self.mesh(self.skin, size) for q in clip(p, self.of(self.field, p) - .02)]:
            m = p.mean(0)
            if tuple(int(v) for v in np.floor(m)) in G:
                continue
            f = self.of(self.field, m)[0]
            skin += trim.triangle(p, f'iceskin{CLEAR[int(np.clip((.2 - f) / .2 * len(CLEAR), 0, len(CLEAR) - 1))]}')
        return body, skin
