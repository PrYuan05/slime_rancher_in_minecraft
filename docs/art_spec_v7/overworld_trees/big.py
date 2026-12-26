"""Strand 的大樹：巨樹、中線的鹿角樹、紅樹林。和小樹同一種畫法（bark.py），只是太粗，不能用一根斜條做。

粗的地方（半徑 1 格以上）是沿著中線的一圈圈斜板，每塊最大 2 格 × 2 格，貼著弧面，只有朝外那一面；裡面填實心的原木（core），
皮和實木之間的空隙是看不見、擋得住人的一格（fill）。樹冠是橢圓的葉團，由地形程式用原本的樹葉方塊堆（crown）。
座標單位：格。x、z 從樹腳那一格的中心算，y = 0 是那一格的底。線上每一點是 (x, y, z, 半徑)。

巨樹照 SR2 的 overgrownHeroTree01：扭成 S 形的樹幹、分成兩股、拱起來再鑽回地裡的大根；高度和原本一樣約 58 格。
"""
import math

import numpy as np
from sky_kit import El, rot

THIN = 15.4                                                         # px: a limb this thin is two crossed bars a piece, as in the small trees
PLATE = 1.9                                                         # the most a plate is long or wide, in blocks


def great():
    lines = [
        [(9.6, -2.5, 3.6, 3.0), (11.8, 1.2, 2.4, 3.5), (10.6, 5.0, 0.6, 4.0), (6.8, 8.0, -0.6, 4.3), (2.6, 11.4, -0.6, 4.2), (-1.4, 15.4, 0.2, 3.9), (-3.6, 20.0, 1.0, 3.3),
         (-4.6, 24.4, 1.7, 2.7), (-3.0, 28.6, 2.4, 2.3), (-1.4, 33.0, 2.8, 1.9), (-1.8, 39.0, 3.2, 1.5), (-0.8, 45.0, 3.0, 1.1), (-1.0, 52.0, 2.6, 0.6)],                # the trunk and its left arm
        [(-1.8, 16.0, -0.6, 3.0), (0.6, 20.4, -2.6, 2.9), (4.4, 24.2, -3.6, 2.4), (8.6, 27.8, -4.4, 1.8), (13.6, 31.0, -4.8, 1.45), (17.2, 34.6, -5.0, 1.15), (18.6, 40.0, -5.2, 0.8), (18.8, 46.0, -5.0, 0.5)],
        [(4.6, 24.6, -3.6, 1.7), (5.4, 29.6, -5.0, 1.5), (4.6, 35.0, -6.6, 1.25), (6.6, 41.0, -8.0, 0.9), (6.8, 47.0, -8.2, 0.5)],
        [(-2.6, 29.6, 2.4, 1.4), (-6.4, 32.0, 3.6, 1.3), (-11.2, 33.6, 4.4, 1.15), (-15.0, 36.8, 4.8, 0.95), (-16.6, 42.0, 5.0, 0.6), (-16.4, 46.0, 5.0, 0.45)],
        [(-1.6, 32.6, 2.8, 1.2), (0.8, 35.4, 6.4, 1.1), (2.4, 37.6, 10.6, 0.95), (2.6, 42.0, 13.4, 0.7), (2.0, 46.0, 13.8, 0.45)],
        [(-4.4, 24.6, 1.4, 1.2), (-6.8, 27.4, -2.2, 1.1), (-9.4, 29.4, -6.6, 1.0), (-10.2, 34.0, -9.6, 0.8), (-9.8, 41.0, -10.4, 0.45)],
        [(12.6, 30.4, -4.7, 0.9), (13.8, 32.6, -0.6, 0.85), (15.0, 36.0, 3.0, 0.7), (15.2, 42.0, 4.6, 0.45)],
        [(-11.6, 33.8, 4.4, 0.7), (-13.4, 35.4, 8.4, 0.6), (-13.8, 40.0, 10.6, 0.45)],
        [(5.2, 28.4, -4.8, 0.8), (4.6, 30.6, -9.6, 0.75), (4.2, 34.4, -13.6, 0.65), (4.4, 40.0, -14.8, 0.45)],
        # the roots: two arches, and long ones that crawl away over the ground
        [(6.6, 7.6, 0.2, 2.9), (1.8, 8.4, 2.6, 2.5), (-3.0, 7.6, 4.4, 2.2), (-7.0, 4.4, 5.2, 2.0), (-9.4, 0.6, 5.0, 1.8), (-10.6, -3.0, 4.4, 1.6)],
        [(3.4, 10.0, -1.4, 2.2), (-1.0, 8.6, -4.4, 2.0), (-5.0, 5.4, -6.8, 1.8), (-8.0, 1.0, -8.2, 1.6), (-9.6, -2.6, -8.8, 1.4)],
        [(10.4, 3.6, 0.0, 2.8), (12.4, 2.0, -5.0, 2.1), (12.0, 1.0, -9.6, 1.6), (9.6, 0.4, -13.8, 1.2), (8.6, -1.8, -17.2, 0.8)],
        [(11.4, 2.6, 2.0, 2.6), (15.6, 1.4, 4.8, 1.8), (19.0, 0.6, 5.0, 1.3), (22.6, -1.6, 7.0, 0.8)],
        [(9.8, 1.6, 3.4, 2.4), (6.4, 1.6, 8.4, 1.7), (6.6, 0.8, 12.8, 1.3), (4.2, 0.2, 16.4, 1.0), (4.0, -1.8, 19.6, 0.7)],
        [(-8.6, 1.8, 5.2, 1.5), (-12.6, 0.9, 8.6, 1.1), (-15.4, -1.4, 9.6, 0.7)],
        [(-7.4, 1.8, -8.0, 1.4), (-11.0, 0.8, -12.0, 1.0), (-11.4, -1.6, -15.4, 0.7)],
    ]
    crown = [(-1, 53, 2.6, 13, 6.5, 12), (-15.5, 45.5, 5, 10, 5.6, 9.5), (18, 46, -4, 10.5, 6, 9), (6, 47, -11, 11.5, 6, 10), (2.5, 46, 14, 10.5, 5.5, 9), (-10, 42.5, -10.5, 8.5, 4.6, 8), (15, 42.5, 6.5, 7.5, 4, 7),
             (-14, 39.5, 12, 6.5, 3, 5.5), (4.5, 40, -16.5, 6.5, 2.8, 5.5)]
    return lines, crown, 'hero'


def midday(seed):
    """A curved trunk with antler branches, each under a flat fan of leaves."""
    g = np.random.default_rng(seed)
    h, la, lean = (27.0, 24.0, 29.0)[seed % 3], g.random() * 6.28, (6.0, 7.5, 5.0)[seed % 3]
    side = la + 1.57
    P = lambda t: np.array([math.cos(la) * lean * t * t + math.cos(side) * 2.6 * math.sin(t * 5.2), h * t, math.sin(la) * lean * t * t + math.sin(side) * 2.6 * math.sin(t * 5.2)])
    lines, crown = [[(*P(t), 2.9 - 1.75 * t + 0.9 * max(0, 0.12 - t) / 0.12) for t in (-0.06, 0.06, 0.2, 0.36, 0.52, 0.68, 0.84, 1.0)]], []
    for i in range(6):
        t = (0.56, 0.98, 0.7, 0.9, 0.62, 0.8)[i]
        b, a = P(t), i * 1.047 + g.uniform(-0.25, 0.25)
        out, up = g.uniform(8, 11), g.uniform(5, 8)
        d, e = np.array([math.cos(a), 0, math.sin(a)]), np.array([-math.sin(a), 0, math.cos(a)]) * g.choice([-1, 1])
        tip = b + d * out + (0, up, 0)
        lines.append([(*b, 1.05), (*(b + d * out * 0.4 + e * 1.0 + (0, up * 0.12, 0)), 0.95), (*(b + d * out * 0.8 + e * 0.8 + (0, up * 0.5, 0)), 0.75), (*tip, 0.45)])
        crown.append((*(tip + (0, 1.0, 0)), g.uniform(6, 7.6), 2.4, g.uniform(5.2, 7)))
    top = P(1.0)
    crown.append((top[0], top[1] + 3.2, top[2], 7.5, 2.8, 6.8))
    lines.append([(*top, 1.1), (*(top + (0.6, 1.6, 0.3)), 0.8), (*(top + (0.2, 3.4, 0.2)), 0.5)])
    for i in range(5):
        a = i * 1.257 + g.uniform(-0.3, 0.3)
        n = g.uniform(5.5, 8)
        c, s, w = math.cos(a), math.sin(a), g.uniform(-1.2, 1.2)
        lines.append([(c * 1.2, 2.6, s * 1.2, 1.7), (c * n * 0.45 - s * w, 1.3, s * n * 0.45 + c * w, 1.2), (c * n * 0.8 - s * w * 0.5, 0.5, s * n * 0.8 + c * w * 0.5, 0.85), (c * n, -1.6, s * n, 0.6)])
    return lines, crown, 'strand'


def flared(lines, curve):
    """midday()'s lines for the bark alone: each root starts on the trunk's side, runs down it and then bends out, so that the strands go
    from the trunk into the root. The tree's wood, and what stands in the way, stay as midday() has them."""
    trunk, roots = curve(np.array(lines[0], float)), lines[-5:]
    foot = [(*p[:3], p[3] + 0.46 * max(0, 1 - max(0, p[1] - 3) / 4)) for p in trunk[::2].tolist()]     # a little wider where the roots leave it
    out = [foot] + lines[1:-5]
    for r in roots:
        away = np.array([r[0][0], 0, r[0][2]]) / math.hypot(r[0][0], r[0][2])
        top = []
        for y, deep, wide in ((6.2, 1.15, 0.9), (4.4, 0.95, 1.1), (2.9, 0.65, 1.3)):
            at = trunk[np.argmin(np.abs(trunk[:, 1] - y))]
            p = at[:3] + away * (at[3] - deep)
            top.append((p[0], y, p[2], wide))
        out.append(top + r[1:])
    return out


def mangrove(seed):
    """A trunk that stands high on arching roots, with room to walk under it."""
    g = np.random.default_rng(100 + seed)
    lift, h, n = (5.0, 5.5, 4.6)[seed], (15.0, 18.0, 12.5)[seed], (6, 7, 6)[seed]
    la, lean = g.random() * 6.28, (1.6, 2.4, 1.2)[seed]
    top = np.array([math.cos(la) * lean, h - 2.5, math.sin(la) * lean])
    e = np.array([-math.sin(la), 0, math.cos(la)])
    at = lambda f: np.array([0, lift, 0]) + (top - (0, lift, 0)) * f + e * 1.3 * math.sin(f * 5.5)
    lines, crown = [[(0, lift - 0.4, 0, 1.0), *((*at(f), 1.3 - 0.45 * f) for f in (0.1, 0.35, 0.6, 0.85, 1.0))]], []
    a0 = g.random() * 6.28
    for i in range(n):
        a, r = a0 + i * 6.283 / n + g.uniform(-0.2, 0.2), g.uniform(5.5, 7.5)
        c, s, w = math.cos(a), math.sin(a), g.uniform(-0.9, 0.9)
        lines.append([(c * 0.3, lift + 1.4, s * 0.3, 0.95), (c * r * 0.4 - s * w, lift + 1.5, s * r * 0.4 + c * w, 0.85), (c * r * 0.76 - s * w, lift * 0.68, s * r * 0.76 + c * w, 0.72),
                      (c * r * 0.98, 0.6, s * r * 0.98, 0.62), (c * r * 1.06, -3.8, s * r * 1.06, 0.55)])      # down through the marsh's water
    R = (7.4, 8.4, 6.6)[seed]
    crown.append((top[0], top[1] + 1.4, top[2], R, 2.3, R * 0.92))
    for k in range(4):
        a = la + k * 1.571 + g.uniform(-0.4, 0.4)
        b = top + np.array([math.cos(a) * R * 0.6, 0.6, math.sin(a) * R * 0.6])
        lines.append([(*(at(0.86)), 0.62), (*((at(0.86) + b) / 2 + (0, -0.5, 0)), 0.55), (*b, 0.42)])
        if k < 3:
            a += 0.8
            b = np.array([top[0] + math.cos(a) * 4.8, top[1] - g.uniform(3, 4.4), top[2] + math.sin(a) * 4.8])
            f = at(0.55)
            lines.append([(*f, 0.62), (*((f + b) / 2 + (0, -0.5, 0)), 0.55), (*b, 0.42)])
            crown.append((b[0], b[1] + 0.8, b[2], g.uniform(2.9, 3.6), 1.6, g.uniform(2.9, 3.6)))
    return lines, crown, 'strand'


# SR2's round tree of the labyrinth, labyTree01a, cut from its model: x y z and radius in metres, the ground at 0
ROUND = [
    [(.79, .5, .38, 1.3), (.73, 1.25, .25, 1.18), (.5, 2.0, .1, 1.04), (.51, 2.75, .05, .94), (.54, 3.5, -.07, .97), (.5, 4.25, -.18, 1.04),
     (.3, 4.9, -.05, .95), (-.1, 5.4, .2, .76), (-.46, 5.9, .42, .64), (-.66, 6.5, .64, .54), (-1.1, 7.0, .72, .42), (-1.45, 7.4, .78, .35), (-1.53, 8.0, 1.09, .3), (-1.71, 8.75, 1.05, .28), (-2.31, 9.6, .78, .15)],
    [(-.4, 5.9, .5, .5), (-.2, 6.6, .62, .46), (.14, 7.25, .67, .41), (.51, 8.0, .44, .3), (.61, 8.8, .5, .18)],
    [(.5, 4.3, -.3, .7), (.4, 5.0, -.8, .66), (.37, 5.75, -1.37, .56), (.44, 6.5, -2.0, .48), (.75, 7.25, -1.95, .43), (1.15, 7.9, -2.3, .42), (1.67, 8.75, -3.3, .33), (1.95, 9.5, -3.8, .16)],
    [(.7, 4.4, 0, .66), (1.4, 5.2, .35, .56), (2.12, 5.75, .54, .5), (2.9, 6.1, .8, .43), (3.3, 6.5, .85, .4), (3.65, 7.25, .93, .32), (3.92, 8.0, 1.13, .22)],
]
# the foot of its trunk and its three roots: as they lie on flat ground, and under the great one, which stands up on them
LYING = [
    [(.85, -.7, .4, 1.55), (.8, -.1, .38, 1.45)],
    [(.2, 2.3, .1, .75), (-.5, 1.25, .1, .82), (-1.35, .3, -.05, .64), (-1.8, -.08, 0, .47), (-2.02, -.32, .06, .34), (-2.2, -.6, .12, .22)],
    [(.9, 2.2, .5, .72), (1.55, 1.05, 1.2, .82), (2.09, .3, 2.1, .68), (2.35, -.06, 2.75, .48), (2.5, -.5, 3.25, .28)],
    [(1.0, 2.2, 0, .72), (1.9, 1.0, 0, .86), (2.75, .15, -.3, .72), (3.2, -.15, -.55, .54), (3.55, -.42, -.8, .36), (3.85, -.75, -1.0, .22)],
]
STANDING = [
    [(.85, -2.2, .4, 1.2), (.85, -1.2, .4, 1.22), (.8, -.2, .38, 1.26)],
    [(.2, 2.0, .1, .8), (-.6, 1.0, .05, .86), (-1.63, .05, -.1, .76), (-2.36, -.5, 0, .62), (-2.95, -.95, .12, .54), (-3.59, -1.12, .34, .46), (-4.19, -1.2, .32, .4), (-4.75, -1.4, .26, .32), (-5.2, -1.9, .2, .2)],
    [(.9, 2.0, .5, .76), (1.6, .9, 1.3, .86), (2.09, 0, 2.17, .76), (2.35, -.6, 2.9, .64), (2.6, -1.0, 3.45, .5), (3.0, -1.4, 3.85, .36), (3.3, -1.95, 4.1, .22)],
    [(1.0, 2.0, 0, .76), (1.9, .8, 0, .9), (2.83, -.2, -.33, .86), (3.5, -.7, -.76, .74), (4.0, -1.02, -1.17, .6), (4.6, -1.3, -1.6, .44), (5.1, -1.85, -2.0, .26)],
]
# labyTree01b, the middling one: a curved trunk without branches, on two broad roots
SLIM = [
    [(-.05, -.6, -.1, 1.25), (-.05, .1, -.1, 1.15), (-.03, .7, -.25, 1.05), (.06, 1.3, -.4, .74), (.15, 1.9, -.51, .56), (.02, 2.5, -.69, .46), (-.23, 3.1, -.81, .41), (-.45, 3.7, -.65, .37), (-.5, 4.3, -.57, .33),
     (-.36, 4.9, -.78, .28), (-.29, 5.5, -1.01, .2), (-.3, 6.1, -1.1, .12)],
    [(-.2, 1.15, -.2, .56), (-.8, .58, .22, .66), (-1.25, .24, .55, .5), (-1.55, -.08, .82, .36), (-1.85, -.45, 1.1, .22)],
    [(.3, 1.2, -.42, .58), (.85, .58, -.58, .7), (1.35, .16, -.82, .54), (1.65, -.12, -1.02, .36), (1.95, -.5, -1.25, .22)],
]


def laby(wood, base, crown, k, ground, foot, bark):
    """A round tree of the labyrinth at k blocks a metre: the ground is at this height of the model, the trunk's middle at foot. The crown's balls have a seventh number: no leaves lower than that."""
    at = lambda x, y, z, *r: ((x - foot[0]) * k, (y - ground) * k, (z - foot[1]) * k, *(v * k for v in r))
    return [[at(*p) for p in line] for line in [base[0] + wood[0], *wood[1:], *base[1:]]], [(*at(*c[:6]), (c[6] - ground) * k) for c in crown], bark


LOBES = [(.95, 9.4, -.75, 6.1, 4.4, 5.75, 7.2), (1.1, 12.6, -.1, 4.7, 4.3, 4.3, 7.2)]        # x y z, half sizes, its flat underside: SR2's is at 6.45, but the blades hang down over half a block
SHAPES = {'laby_1': lambda: laby(ROUND, LYING, LOBES, .83, 0, (.79, .38), 'laby'), 'laby_2': lambda: laby(SLIM, [[]], [(-.5, 6.3, -.6, 3.2, 3.5, 3.2, 4.8)], .82, 0, (-.05, -.1), 'laby'),
          'laby_3': lambda: laby(ROUND, STANDING, LOBES, 1.2, -1.49, (.8, .38), 'dream'), 'great_1': great, 'midday_1': lambda: midday(0), 'midday_2': lambda: midday(1),
          'mangrove_1': lambda: mangrove(0), 'mangrove_2': lambda: mangrove(1), 'mangrove_3': lambda: mangrove(2)}

BARK = {'midday_1': flared, 'midday_2': flared}                      # their bark follows other lines than their wood


def inside(p, runs, skip=None):
    """How far p (in px) is outside the wood: less than 0 is inside."""
    best, lo, hi = np.full(len(p), 1e9), p.min(0), p.max(0)
    for i, c in enumerate(runs):
        r = c[:, 3:]
        if i == skip or ((c[:, :3] - r).min(0) > hi + 40).any() or ((c[:, :3] + r).max(0) < lo - 40).any():
            continue                                                # too far off to matter
        c = c[::6] if len(c) % 6 == 1 else np.vstack([c[::6], c[-1:]])
        a, d = c[:-1, :3], c[1:, :3] - c[:-1, :3]
        q = p[:, None] - a
        t = np.clip((q * d).sum(2) / ((d * d).sum(1) + 1e-9), 0, 1)
        best = np.minimum(best, (np.linalg.norm(q - t[..., None] * d, axis=2) - (c[:-1, 3] + (c[1:, 3] - c[:-1, 3]) * t)).min(1))
    return best


def hidden(p, crown):
    """All of these points (px) lie well inside the leaves."""
    q = (p - (8, 0, 8)) / 16
    return any((((q - c[:3]) / np.maximum(0.5, np.array(c[3:]) - 1.4)) ** 2).sum(1).max() < 1 for c in crown)


def plates(lines, curve, crown, even=False, thin=THIN, least=6, twist=0.0):
    """[El], the lines' runs in px (for inside). even: the next ring has as many plates as the last one where it can, so that their edges meet.
    thin: up to this many px it is bars; least: the fewest plates round; twist: how far the trunk turns about itself, radians a px"""
    runs = []
    for p in lines:
        c = curve(np.array(p, float) * 16 + (8, 0, 8, 0))
        c = c[np.r_[True, np.linalg.norm(np.diff(c[:, :3], axis=0), axis=1) > 1e-6]]
        runs.append(c)
    out = []
    for i, c in enumerate(runs):
        big = c[:, 3].max()
        s = np.r_[0, np.cumsum(np.linalg.norm(np.diff(c[:, :3], axis=0), axis=1))]
        way = lambda q: np.array([np.interp(q + 6, s, c[:, k]) - np.interp(q - 6, s, c[:, k]) for k in range(3)])
        cut = [0.0]
        while cut[-1] < s[-1] - 1:                                  # shorter pieces where it bends or is thin
            r = np.interp(cut[-1], s, c[:, 3])
            a, b = way(cut[-1] + 3), way(cut[-1] + 22)
            turn = np.arccos(np.clip(a @ b / (np.linalg.norm(a) * np.linalg.norm(b) + 1e-9), -1, 1)) / 19      # radians a px
            cut.append(min(s[-1], cut[-1] + min(28.5 / (1 + 1.25 * r * turn), max(11, 1.5 * r))))
        P = np.array([[np.interp(q, s, c[:, k]) for k in range(4)] for q in cut])
        D = np.gradient(P[:, :3], axis=0)
        D /= np.linalg.norm(D, axis=1)[:, None]
        side, F = np.cross(D[0], (0, 0, 1)) if abs(D[0][2]) < .8 else np.cross(D[0], (1, 0, 0)), []
        for d in D:
            side = side - d * (side @ d)
            side /= np.linalg.norm(side)
            F.append((side, np.cross(d, side)))
        rib, turns = (0.10 if big > 30 else 0.0), (3 if big > 50 else 2)
        round_ = max(24, int(round(2 * math.pi * big / 4)) * 4)
        last = 0
        for k in range(len(P) - 1):
            if max(P[k, 3], P[k + 1, 3]) <= thin:
                u, v = P[k, :3], P[k + 1, :3]
                d, ln, r = (v - u) / np.linalg.norm(v - u), np.linalg.norm(v - u), max(P[k, 3], P[k + 1, 3])
                box = np.array([u + a * r * F[k][0] + b * r * F[k][1] for a in (-1, 1) for b in (-1, 1)] + [v + a * r * F[k + 1][0] + b * r * F[k + 1][1] for a in (-1, 1) for b in (-1, 1)])
                if inside(box, runs, i).max() < -3 or box[:, 1].max() < -62 or hidden(box, crown):
                    continue
                x = F[k][0] - d * (F[k][0] @ d)
                x /= np.linalg.norm(x)
                m = np.column_stack([x, d, np.cross(x, d)])
                for q in range(2):
                    w = 2 * r * 0.94 - 0.35 * (k % 2) - 0.3 * q
                    e = El((u + v) / 2, (w, min(31, ln + (0.45 if thin == THIN else 1.1) * r - 0.5 * q), w), m @ rot(y=45 * q), 'stone', 'north south east west', tag='16')
                    e.line, e.side, e.skin = i, q, (0, 0, cut[k], cut[k + 1], False, round_, ln, 0.0, 4)
                    out.append(e)
                continue
            n = max(least, math.ceil(2 * math.pi * max(P[k, 3], P[k + 1, 3]) / (PLATE * 16 * (1 if P[k, 3] > 26 else 0.72))))
            n = last if even and n <= last <= n + 2 else n
            last = n
            def corner(j, a):
                a += twist * cut[j] * (i == 0)
                r = P[j, 3] * (1 + rib * math.cos(turns * a + cut[j] / 95 + i)) / math.cos(math.pi / n) ** 0.5
                return P[j, :3] + r * (F[j][0] * math.cos(a) + F[j][1] * math.sin(a))
            for j in range(n):
                a, b = 2 * math.pi * j / n, 2 * math.pi * (j + 1) / n
                A, B, C, E = corner(k, a), corner(k, b), corner(k + 1, b), corner(k + 1, a)
                mid = (A + B + C + E) / 4
                up = (C + E) / 2 - (A + B) / 2
                ln = np.linalg.norm(up)
                if ln < 0.5:
                    continue
                up /= ln
                x = (B - A) + (C - E)
                x = x - up * (x @ up)
                x /= np.linalg.norm(x)
                nrm = np.cross(x, up)
                if nrm @ (mid - (P[k, :3] + P[k + 1, :3]) / 2) < 0:
                    x, nrm = -x, -nrm
                    flip = True
                else:
                    flip = False
                corners = np.array([A, B, C, E])
                if inside(corners, runs, i).max() < -5 or corners[:, 1].max() < -62 or hidden(corners, crown):
                    continue                                        # shut in another limb, under the ground, or deep in the leaves
                wide = min(31, math.ceil(max(np.linalg.norm(B - A), np.linalg.norm(C - E)) + 1.4))
                high = min(31, math.ceil(ln + (3.2 if even else 1.2)))
                e = El(mid - nrm * (0.22 * (k % 2)), (wide, high, 0), np.column_stack([x, up, nrm]), 'stone', 'south', tag='16')
                e.line, e.skin = i, (a, b, cut[k], cut[k + 1], flip, round_, ln, rib * math.cos(turns * (a + b) / 2 + cut[k] / 95 + i), n)
                out.append(e)
    return out, runs
