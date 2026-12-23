"""天空區的藍紫色圓岩：整塊石材（方塊、樓梯、半磚）和五種擺件（大、高、寬、成群、碎石）。

繪製前設定卡
1. 這是什麼：迷宮塔內外、草地邊、牆腳的天然巨石。現在用 minecraft:andesite 代替（塔 A 70% 有 77 格）。
     labyrinth_violet_rock（＋_stairs、_slab）  整塊石材，巨石的內部和地形用
     labyrinth_violet_boulder                 rockFields08／05   35×33×32 px（2×2×2 格）
     labyrinth_violet_boulder_tall            rockFields07       38×52×36 px（2×3×2 格）
     labyrinth_violet_boulder_wide            rockFields09       54×34×37 px（3×2×2 格）
     labyrinth_violet_boulder_group           rockFieldsGrp03    一大四小（2×1×2 格）
     labyrinth_violet_pebbles                 decoFieldsRock06／07／02／04   碎石，四種樣子隨機（1 格）
2. 特性：堅硬、啞光、磨圓的大切面。明暗對比低；稜線磨得較亮；頂面偏藍、底部偏紫紅。
3. 現實參照：帶紫色調的花崗岩轉石、藍片岩。
4. 原版基準：block/smooth_basalt（低對比的大色塊）、block/tuff。只借顆粒密度，色階照白天錄影取樣（play4 的巨石 #445685～#687399，
   受光面 #8b83a6～#aa96c1）。
做法：一顆大岩石是一個多面體，面就是 SR2 模型的主要切面（11～17 個）；每個切面一片平面，貼圖照切面的輪廓裁掉外側，16 texel／格。
小石頭是轉過角度的方塊。

    python -I docs/art_spec_v7/labyrinth/build_sky_rocks.py [--check]
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import numpy as np  # noqa: E402

import sky_kit as kit  # noqa: E402
from leaf_kit import Leaf, Sheet, Sprite, noise, rot  # noqa: E402

ROCK = np.array(kit.fine(kit.hexes('#39406a', '#444e7c', '#515c8c', '#606a9b', '#7178a8', '#8587b4', '#9b98c1', '#b2accf', '#c9c3dd'))) * 255
SLACK = 0.6                                                     # px a facet's texels may reach past its edges: no gap shows between two
UNDER = 0.4                                                     # but px that an underside's stay away from an edge to a side that looks up
# planes (x, y, z, how far out) of the large stones, (middle, size, turns x y z) of the small ones, in px at 70 percent
BOULDER = [
    (-0.197, -0.978, 0.061, 2.713), (0.852, -0.521, -0.048, 8.232), (-0.029, 0.009, -1, 15.477), (-0.828, 0.554, -0.087, 20.744),
    (-0.493, 0.054, 0.868, 16.477), (-0.303, 0.951, 0.067, 26.474), (0.319, 0.372, 0.872, 20.609), (0.959, 0.28, 0.041, 19.823),
    (0.119, -0.055, 0.991, 14.998), (-0.007, 0.862, -0.508, 25.94), (0.27, -0.934, -0.235, 4.191), (-0.724, -0.067, -0.686, 14.807),
    (0.704, -0.085, 0.705, 15.624), (0.332, 0.943, -0.006, 27.824), (-0.964, -0.263, -0.048, 13.692), (0.256, 0.469, -0.845, 22.106),
    (0.179, -0.669, 0.721, 8.861)]      # rockFields08 x 0.80
TALL = [
    (0.983, 0.186, -0, 18.855), (-0.201, 0.066, 0.977, 15.21), (-0.347, 0.08, -0.934, 14.152), (0.097, -0.995, 0.009, 4.026), (-0.513, -0.857, -0.044, 4.813),
    (-0.982, 0.188, -0.016, 19.477), (-0.593, 0.803, 0.054, 35.771), (0.361, 0.037, -0.932, 20.003), (-0.774, 0.38, -0.506, 22.592),
    (-0.642, 0.228, 0.732, 21.024), (0.376, 0.869, 0.32, 41.012), (0.445, 0.155, 0.882, 22.188), (0.119, 0.504, -0.855, 30.088),
    (0.883, -0.469, -0.037, 14.604), (-0.2, -0.563, -0.802, 10.89), (0.225, -0.797, 0.561, 10.764), (0.722, -0.134, 0.679, 19.782)]      # rockFields07 x 0.98
WIDE = [
    (-0.224, 0.576, 0.786, 18.721), (0.337, -0.93, 0.143, 3.196), (-0.207, -0.723, 0.659, 6.543), (-0.323, 0.829, -0.456, 23.019),
    (0.443, 0.014, -0.897, 15.597), (0.529, 0.686, -0.499, 24.368), (-0.409, -0.897, -0.168, 5.632), (0.119, -0.661, -0.741, 6.738),
    (-0.498, 0.765, 0.408, 22.529), (0.371, 0.762, 0.53, 24.749), (-0.077, 0.214, -0.974, 18.532), (0.306, -0.844, -0.44, 4.447),
    (-0.378, 0.919, 0.115, 23.774), (-0.778, 0.531, -0.335, 25.406), (0.442, 0.312, 0.841, 21.078), (0.941, 0.269, 0.206, 25.574),
    (-0.541, -0.811, 0.223, 8.679)]      # rockFields09 x 0.92
GROUP = [[
    (0.925, -0.031, 0.378, 3.392), (-0.041, -0.183, 0.982, 4.922), (-0.025, 0.28, -0.96, 9.563), (-0.193, 0.937, 0.291, 13.871),
    (0.332, -0.712, -0.618, 2.75), (-0.614, 0.033, -0.788, 10.104), (-0.375, -0.915, -0.149, 3.425), (-0.751, -0.277, 0.599, 7.914),
    (-0.798, 0.474, -0.372, 13.349), (0.103, -0.99, -0.096, 1.177), (0.421, 0.825, -0.376, 12.302), (0.609, 0.095, 0.787, 5.095),
    (0.452, 0.312, -0.836, 8.886)],
    [
    (-0.113, -0.958, 0.262, -0.045), (-0.858, 0.113, -0.501, -0.59), (0.596, 0.61, -0.523, 12.665), (0.577, 0.159, 0.801, 9.548),
    (0.263, -0.935, -0.239, 3.404), (0.181, 0.945, -0.273, 11.169), (-0.985, 0.163, -0.051, -0.886), (-0.297, 0.682, 0.668, 6.173),
    (-0.269, -0.039, 0.962, 3.3), (-0.609, -0.504, -0.612, -0.738), (0.181, 0.17, -0.969, 9.07), (0.723, -0.059, -0.689, 12.094)],
    [
    (-0.246, 0.96, 0.132, 8.802), (-0.725, -0.393, -0.566, -4.4), (0.502, 0.513, 0.696, 13.32), (0.541, 0.002, -0.841, -0.485),
    (-0.732, -0.164, 0.661, 6.246), (0.995, 0.07, -0.076, 7.006), (-0.087, -0.929, -0.361, -3.296), (-0.901, -0.345, 0.261, 1.696),
    (0.6, -0.427, 0.676, 9.075), (-0.197, -0.91, 0.366, 1.859), (-0.161, 0.96, -0.229, 6.976)]]      # rockFieldsGrp03: its three large stones
GROUP_SMALL = [
    ((-8.79, 4.31, -9.71), (4, 5, 5), (-111.3, -19.6, 104)), ((-8.75, 4.89, -9.43), (4, 5, 5), (106.3, -59.8, -35.7)),
    ((-12.06, 4.69, -4.92), (3, 4, 4), (-164.8, 27, -154.3)), ((-12.08, 4.73, -4.97), (4, 3, 3), (-164.8, 27, -154.3))]
PEBBLES = [[
    ((-3.8, 2.13, 5.14), (3, 4, 3), (174.6, -24.3, 174.2)), ((-4.56, 2.04, 4.87), (3, 4, 3), (-81.6, 2.8, -29.1)),
    ((-4.12, 1.9, 5.22), (5, 3, 2), (87.3, 22.8, -22.1)), ((-2.18, 1.49, -5.62), (3, 3, 4), (-83.7, -7, -158.4)),
    ((-1.74, 1.69, -5.71), (3, 3, 4), (-1.1, -4.5, -49)), ((10.47, 1.75, 1.86), (3, 3, 3), (126.8, 43.7, 88.4)),
    ((10.37, 1.84, 2.24), (3, 2, 3), (-119.7, -12.5, -100.3)), ((3.92, 1.87, 0.19), (3, 2, 2), (-11.6, -18.8, 47.1)),
    ((-7.33, 1.93, 6.53), (2, 2, 3), (-83, 33.9, 158.4)), ((-10.84, 1.89, 0.31), (2, 2, 3), (-83, 33.9, -21.6))],
    [
    ((2.21, 2.43, -6.89), (3, 3, 4), (30.7, -1.1, 64.2)), ((2.26, 1.7, -7.2), (3, 4, 3), (-129.6, -52.9, 51.1)),
    ((1.98, 2.39, -7.07), (4, 3, 3), (30.7, -1.1, 64.2)), ((8.55, 2.13, 0.84), (3, 3, 3), (-135.2, 62.2, 165.2)),
    ((8.86, 2.3, 0.91), (2, 3, 3), (-125.3, -2.5, -2.9)), ((1.31, 2.13, -13.23), (3, 3, 3), (-135.2, 62.2, 165.2)),
    ((1.5, 2.23, -13.17), (2, 4, 2), (-61.5, -2.6, 54)), ((5.64, 2.44, 7.77), (2, 2, 2), (26.1, 23.8, -129)),
    ((-3.08, 2.29, -0.4), (2, 2, 2), (-172.2, -22.9, -58.8)), ((-11.78, 2.48, -10.09), (2, 3, 2), (76.9, 64.4, 65.8)),
    ((6.62, 2.43, 13.76), (3, 2, 2), (164, -13.3, -136.1)), ((-0.85, 2.18, 4.22), (2, 2, 2), (-44.7, 62.9, 153.4)),
    ((11.63, 2.31, -6.45), (2, 2, 2), (59.7, 27.1, -87.3)), ((-6.49, 2.31, 5.38), (2, 2, 2), (119.8, 27.7, 15.7))],
    [
    ((1.38, 2.09, -2), (4, 4, 5), (-159.1, 26, -126.7)), ((2.24, 2.16, -1.25), (3, 4, 5), (-112.2, 69.4, 159.3)),
    ((2.19, 1.94, -1.94), (5, 3, 4), (-77, -40.6, -10.9)), ((-2.98, 2.35, 2.82), (3, 3, 3), (100.8, 70.6, -87.1)),
    ((-3.38, 2.3, 2.69), (2, 3, 3), (117, 78.1, -92.1)), ((8.33, 1.78, 0.79), (2, 2, 2), (-46.3, -47.6, -107.3)),
    ((8.24, 1.93, 1.16), (2, 1, 3), (119.1, -32.1, 26.1)), ((-8.23, 2.34, 3.86), (2, 2, 2), (64.4, 52.2, 13.6))],
    [
    ((-0.11, 2.59, -0.72), (6, 6, 6), (169.4, -9.1, 27.4)), ((-1.41, 2.66, -1.37), (5, 7, 5), (30.7, 77.3, -170.2)),
    ((0.13, 2.36, -1.04), (7, 5, 5), (61.9, 78.2, -92.8)), ((-7.05, 2.78, 0.99), (3, 4, 3), (-75.7, -73.3, 81.6)),
    ((-6.81, 2.92, 1.09), (2, 4, 3), (79, -8.4, 101.3)), ((6.32, 2.75, -0.29), (4, 2, 3), (-87.6, 63.1, -5)),
    ((7.15, 3.02, -0.28), (3, 2, 3), (-162.2, -44.5, -29.8)), ((-3.54, 2.91, 3.44), (2, 2, 3), (-58, -0.1, 100.7))]]      # decoFieldsRock06, 07, 02, 04


def body(planes):
    """The facets of what lies behind all the planes: [(normal, its outline, the number of the facet beyond each edge)]."""
    out, planes = [], [np.array(p, float) for p in planes]
    for i, p in enumerate(planes):
        n = p[:3] / np.linalg.norm(p[:3])
        u, v = frame(n)
        ring = [(n * p[3] + 200 * (a * u + b * v), None) for a, b in ((-1, -1), (1, -1), (1, 1), (-1, 1))]
        for j, q in enumerate(planes):
            if j == i:
                continue
            side, new = [c @ q[:3] - q[3] for c, _ in ring], []
            for k, (a, edge) in enumerate(ring):
                b, sa, sb = ring[(k + 1) % len(ring)][0], side[k], side[(k + 1) % len(ring)]
                if sa <= 0:
                    new.append((a, edge))
                if sa * sb < 0:
                    new.append((a + (b - a) * sa / (sa - sb), edge if sa > 0 else j))
            ring = new
        out.append((n, u, v, [c for c, _ in ring], [e for _, e in ring]))
    return out


def frame(n):
    """Along a facet, level, and up its slope."""
    u = np.cross((0, 1, 0), n) if abs(n[1]) < 0.985 else np.array([1.0, 0.0, 0.0]) - n[0] * n
    u = u / np.linalg.norm(u)
    return u, np.cross(n, u)


def brick(c, size, turns):
    """A turned box as facets, its rows along its own edges."""
    m, h = rot(*turns), np.array(size, float) / 2
    out = []
    for f, (n, u) in enumerate((((0, 0, 1), (1, 0, 0)), ((0, 0, -1), (-1, 0, 0)), ((1, 0, 0), (0, 0, -1)), ((-1, 0, 0), (0, 0, 1)), ((0, 1, 0), (1, 0, 0)), ((0, -1, 0), (1, 0, 0)))):
        n, u = np.array(n, float), np.array(u, float)
        v = np.cross(n, u)
        a, b, o = abs(u @ h), abs(v @ h), n * abs(n @ h)
        ring = [np.array(c, float) + m @ (o + s * a * u + t * b * v) for s, t in ((-1, -1), (1, -1), (1, 1), (-1, 1))]
        near = [next(k for k, w in enumerate(((0, 0, 1), (0, 0, -1), (1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0))) if np.allclose(w, d)) for d in (-v, u, v, -u)]
        out.append((m @ n, m @ u, m @ v, ring, near))
    return out


def patch(P, cell, share, seed):
    """-1, 0 or 1 in soft patches, wider than high, that run on from facet to facet."""
    q = [np.floor((P[..., k] + (0.31, 0.17, 0.43)[k] * seed) / cell[k % 2]).astype(np.int64) for k in range(3)]
    r = ((((q[0] * 73856093) ^ (q[1] * 19349663) ^ (q[2] * 83492791) ^ (seed * 2654435761)) >> 5) & 0xFFFF) / 65535.0
    return np.where(r < share, 1.0, 0.0) - np.where(r > 1 - share, 1.0, 0.0)


def painted(facets, key, seed, top):
    """({name: sprite}, [Leaf]) of a stone's facets. top: how high the whole thing stands, for the light from below to above."""
    sprites, leaves, rnd = {}, [], noise(seed)
    for i, (n, u, v, ring, near) in enumerate(facets):
        o = sum(ring) / len(ring)
        poly = np.array([((c - o) @ u, (c - o) @ v) for c in ring])
        lo, hi = poly.min(0), poly.max(0)
        w, h = (max(1, int(math.ceil(d - 0.02 if len(facets) <= 6 else d + 0.7))) for d in hi - lo)
        a0, b1 = (lo[0] + hi[0]) / 2 - w / 2, (lo[1] + hi[1]) / 2 + h / 2
        A, B = np.meshgrid(a0 + np.arange(w) + 0.5, b1 - np.arange(h) - 0.5)
        P = o + A[..., None] * u + B[..., None] * v
        edge = np.array([((e[0] - s[0]) * (B - s[1]) - (e[1] - s[1]) * (A - s[0])) / max(1e-9, math.hypot(*(e - s))) for s, e in zip(poly, np.roll(poly, -1, 0))])
        up = np.clip(P[..., 1] / top, 0, 1)
        tone = 2.25 + 1.95 * n[1] + 0.65 * n[2] - 0.5 * n[0] + 0.7 * (up - 0.45) + ((i * 7 + 3) % 5 - 2) * 0.14
        tone = tone + 0.4 * patch(P, (7, 3), 0.2, seed) + 0.3 * patch(P, (3, 2), 0.12, seed + 3)
        worn = patch(P, (4, 3), 0.3, seed + 5)
        for d, k in zip(edge, near):                            # ridges are worn light, those that look up the most
            open_ = np.clip(0.55 + 0.75 * (n[1] + (facets[k][0][1] if k < len(facets) else 0)) / 2, 0, 1)
            tone = tone + np.where(d < 1.0, 0.95 * open_ + 0.35 * worn, np.where(d < 2.2, 0.3 * open_, 0)) * (min(w, h) >= 4)
        tone = tone - 0.7 * np.clip(1 - P[..., 1] / 3.0, 0, 1)
        t = np.clip(np.round(2 * tone), 0, len(ROCK) - 1).astype(int)
        for j in range(h):                                      # neighbours share a tone now and then
            for k in range(1, w):
                if abs(t[j, k] - t[j, k - 1]) == 1 and rnd.random() < 0.45:
                    t[j, k] = t[j, k - 1]
        s = Sprite(w, h)
        blue, wine = max(0.0, n[1] - 0.45), np.round(3 * np.clip(0.8 - 1.9 * up, 0, 1))[..., None] / 3
        s.rgb = np.clip(ROCK[t] * (1 + blue * np.array([-0.10, 0.03, 0.05])) * (1 + wine * np.array([0.13, -0.05, -0.02])), 0, 255)
        under = np.array([k < len(facets) and n[1] < 0 < facets[k][0][1] for k in near])       # the dark underside keeps behind the side above it, which reaches over
        s.on = (edge >= np.where(under, UNDER, -SLACK)[:, None, None]).all(0)
        name = f'{key}{i}'
        sprites[name] = s
        leaves.append(Leaf(name, s, o + (a0 + w / 2) * u + (b1 - h / 2) * v, np.array([u, v, n]).T, 'south'))
    return sprites, leaves


def halves(leaf, sprites, room):
    """A facet that no cell can hold (a model reaches 16 px past its cell) as two."""
    if any(fits(leaf, c) for c in room):
        return [leaf]
    s, out = leaf.sprite, []
    k = s.h // 2 if s.h >= s.w else s.w // 2
    for tag, cut, by in ((('a', np.s_[:k], (0, (s.h - k) / 2)), ('b', np.s_[k:], (0, -k / 2))) if s.h >= s.w else (('a', np.s_[:, :k], (-(s.w - k) / 2, 0)), ('b', np.s_[:, k:], (k / 2, 0)))):
        q = Sprite(*s.on[cut].shape[::-1])
        q.rgb, q.on = s.rgb[cut], s.on[cut]
        sprites[leaf.mat + tag] = q
        out += halves(Leaf(leaf.mat + tag, q, leaf.c + leaf.m @ np.array([*by, 0]), leaf.m, 'south'), sprites, room)
    del sprites[leaf.mat]
    return out


def fits(e, cell):
    c = e.c - 16 * np.array(cell)
    return ((c - e.h >= -16) & (c + e.h <= 32)).all()


def solid(stones, cell):
    """What stops a player in a cell: boxes of 4 px steps, x0 y0 z0 x1 y1 z1."""
    g = (np.arange(4) + 0.5) * 4
    P = np.stack(np.meshgrid(g + 16 * cell[0], g + 16 * cell[1], g + 16 * cell[2], indexing='ij'), -1)
    full = np.zeros((4, 4, 4), bool)
    for facets in stones:
        full |= np.all([(P - ring[0]) @ n <= 0.6 for n, _, _, ring, _ in facets], axis=0)
    out = []
    while full.any():
        best = None
        for x0, y0, z0 in np.argwhere(full):
            for x1 in range(x0 + 1, 5):
                for y1 in range(y0 + 1, 5):
                    for z1 in range(z0 + 1, 5):
                        v = (x1 - x0) * (y1 - y0) * (z1 - z0)
                        if full[x0:x1, y0:y1, z0:z1].all() and (best is None or v > best[0]):
                            best = (v, x0, y0, z0, x1, y1, z1)
        _, x0, y0, z0, x1, y1, z1 = best
        full[x0:x1, y0:y1, z0:z1] = False
        out.append([int(4 * v) for v in (x0, y0, z0, x1, y1, z1)])
    return out


def moved(facets, by):
    return [(n, u, v, [c + np.array(by, float) for c in ring], near) for n, u, v, ring, near in facets]


def cells(w, h, d):
    return [(x, y, z) for y in range(h) for z in range(d) for x in range(w)]


# the stones, the cells they take, how many px deeper they stand in the ground than SR2's lowest point says (no underside shows)
BIG = {'boulder': ([BOULDER], [], 2, 2, 2, 2.5), 'boulder_tall': ([TALL], [], 2, 3, 2, 2), 'boulder_wide': ([WIDE], [], 3, 2, 2, 5), 'boulder_group': (GROUP, GROUP_SMALL, 2, 1, 2, 1)}


def whole():
    """The plain block: broad soft patches in the boulders' tones, a few worn lines where two of them meet. Repeats without a seam."""
    rnd, spots = noise(77), []
    for k in range(7):                                          # facets: every texel belongs to the nearest of seven points, the sheet wrapped round
        spots.append((rnd.uniform(0, 16), rnd.uniform(0, 16), (2.9, 3.3, 2.5, 3.0, 3.5, 2.7, 3.1)[k]))
    J, I = np.mgrid[0:16, 0:16] + 0.5
    far = np.array([np.hypot(np.minimum(abs(I - x), 16 - abs(I - x)) * 0.75, np.minimum(abs(J - y), 16 - abs(J - y))) for x, y, _ in spots])
    order = np.sort(far, 0)
    near = far.argmin(0)
    tone = np.array([t for _, _, t in spots])[near]
    ridge = (order[1] - order[0] < 0.55)
    low = np.array([y for _, y, _ in spots])[near]
    slope = ((J - low + 8) % 16 - 8) / 8                         # each facet a little lighter at its top
    tone = tone - 0.75 * slope + 0.55 * ridge * (rnd.random((16, 16)) < 0.7)
    for _ in range(9):                                          # short soft runs
        j, i, n = int(rnd.integers(16)), int(rnd.integers(16)), int(rnd.integers(3, 6))
        tone[j, [(i + k) % 16 for k in range(n)]] += rnd.choice([-0.5, 0.5])
    t = np.clip(np.round(2 * (tone + 0.2)), 0, len(ROCK) - 1).astype(int)
    for j in range(16):
        for k in range(16):
            if abs(t[j, k] - t[j, k - 1]) == 1 and rnd.random() < 0.35:
                t[j, k] = t[j, k - 1]
    return np.dstack([ROCK[t], np.full((16, 16), 255)]).round().astype(np.uint8)


def stone(out):
    name = 'labyrinth_violet_rock'
    t = f'mcslime:block/{name}'
    out[f'textures/block/{name}.png'] = whole()
    out[f'models/block/{name}.json'] = {'parent': 'minecraft:block/cube_all', 'textures': {'all': t}}
    out[f'blockstates/{name}.json'] = {'variants': {'': [{'model': t, **({'y': y} if y else {})} for y in (0, 90, 180, 270)]}}
    side = {'bottom': t, 'top': t, 'side': t}
    for suffix, parent in (('_stairs', 'stairs'), ('_stairs_inner', 'inner_stairs'), ('_stairs_outer', 'outer_stairs'), ('_slab', 'slab'), ('_slab_top', 'slab_top')):
        out[f'models/block/{name}{suffix}.json'] = {'parent': f'minecraft:block/{parent}', 'textures': side}
    turn = {'east': 0, 'south': 90, 'west': 180, 'north': 270}
    states = {}
    for f, a in turn.items():
        for half in ('bottom', 'top'):
            for shape in ('straight', 'inner_left', 'inner_right', 'outer_left', 'outer_right'):
                y = (a + (0 if shape == 'straight' else (-90 if shape.endswith('left') else 0) + (90 if half == 'top' else 0))) % 360
                m = {'model': f'{t}_stairs' + ('' if shape == 'straight' else '_' + shape.split('_')[0]), **({'x': 180} if half == 'top' else {}), **({'y': y} if y else {})}
                states[f'facing={f},half={half},shape={shape}'] = {**m, 'uvlock': True} if len(m) > 1 else m
    out[f'blockstates/{name}_stairs.json'] = {'variants': states}
    out[f'blockstates/{name}_slab.json'] = {'variants': {'type=bottom': {'model': f'{t}_slab'}, 'type=double': {'model': t}, 'type=top': {'model': f'{t}_slab_top'}}}
    for suffix in ('', '_stairs', '_slab'):
        out[f'items/{name}{suffix}.json'] = {'model': {'type': 'minecraft:model', 'model': t + suffix}}


def pebbles(out):
    full, kinds, sprites = 'labyrinth_violet_pebbles', [], {}
    for v, rows in enumerate(PEBBLES):
        rows = sorted(rows, key=lambda b: -np.prod(b[1]))[:7]   # the seven largest: enough stones for one block
        els, spread = [], max(max(abs(b[0][0]), abs(b[0][2])) for b in rows)
        k = min(1.0, 9.0 / spread)                              # SR2 strews them over up to 2 blocks; here they keep to 18 px
        for n, (c, size, turns) in enumerate(rows):
            at = (c[0] * k, max(c[1], min(size) / 2 - 1), c[2] * k)
            both = [(size, rot(*turns))]
            if 4 <= max(size) < 6:                              # a stone of one box gets a second one turned 45 degrees in it: rounder
                both.append(((max(1, size[0] - 1), size[1] + 1, max(1, size[2] - 1)), rot(*turns) @ rot(y=45)))
            for q, (dims, m) in enumerate(both):
                f = [g for g in moved(brick(at, dims, kit.euler(m)), (8, 0, 8)) if max(p[1] for p in g[3]) > 0.4 and g[0][1] > -0.55]
                s, e = painted(f, f'{v}_{n}{"ab"[q]}', 61 + 7 * v + n, 7.0)
                sprites.update(s)
                els += e
        for _ in range(40):                                     # two sides in one plane: the later stone moves by a hair
            bad = kit.flicker(els)
            if not bad:
                break
            j = bad[0][2]
            els[j].c = els[j].c - 0.2 * els[j].m[:, 2]
        else:
            raise SystemExit(f'{full} {v}: flickers {bad[:3]}')
        kinds.append(els)
    sheet = Sheet(full, sprites)
    out[f'textures/block/{full}.png'] = sheet.rgba
    for v, els in enumerate(kinds):
        out[f'models/block/{full}_{v}.json'] = sheet.model(els)
    out[f'blockstates/{full}.json'] = {'variants': {'': [{'model': f'mcslime:block/{full}_{v}', **({'y': y} if y else {})} for v in range(len(kinds)) for y in (0, 90, 180, 270)]}}
    out[f'models/item/{full}.json'] = sheet.item(kinds[0], 15.5, (30, 35, 0))
    out[f'items/{full}.json'] = {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{full}'}}
    print(f'{full}: {[len(e) for e in kinds]} planes, {sheet.size} px sheet {sheet.used:.0%}')


def files():
    out, shapes = {}, {}                                        # shapes: for the block, by java()
    stone(out)
    pebbles(out)
    for i, (name, (large, small, w, h, d, sink)) in enumerate(BIG.items()):
        full, room = f'labyrinth_violet_{name}', cells(w, h, d)
        stones = [moved(f, (8 * w, -sink, 8 * d)) for f in [body(p) for p in large] + [brick(*b) for b in small]]
        top = max(c[1] for f in stones for _, _, _, ring, _ in f for c in ring)
        sprites, els = {}, []
        for k, f in enumerate(stones):
            s, e = painted(f, f'{k}_', 21 + 5 * i + k, top)
            sprites.update(s)
            for leaf in e:
                els += halves(leaf, sprites, room)
        bad = kit.flicker(els)
        if bad:
            raise SystemExit(f'{full}: flickers {bad[:4]}')
        sheet, by_cell = Sheet(full, sprites), {c: [] for c in room}
        for e in els:
            by_cell[min((c for c in room if fits(e, c)), key=lambda c: np.abs(16 * np.array(c) + 8 - e.c).max())].append(e)
        for n, c in enumerate(room):
            out[f'models/block/{full}/{n}.json'] = sheet.model(by_cell[c], -16 * np.array(c))
        out[f'textures/block/{full}.png'] = sheet.rgba
        out[f'models/item/{full}.json'] = sheet.item(els, 15.5, (20, 35, 0))
        out[f'items/{full}.json'] = {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{full}'}}
        shapes[name] = (w, h, d, [solid(stones, c) for c in room])
        if any(by_cell[c] and not s for c, s in zip(room, shapes[name][3])):
            raise SystemExit(f'{full}: a cell shows stone but is not solid, the block leaves it out')
        turn = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
        out[f'blockstates/{full}.json'] = {'variants': {f'facing={f},part={n}': {'model': f'mcslime:block/{full}/{n}', **({'y': y} if y else {})} for f, y in turn.items() for n in range(len(room))}}
        print(f'{full}: {len(els)} planes, {sheet.size} px sheet {sheet.used:.0%}, by cell {[len(v) for v in by_cell.values()]}, solid boxes {[len(s) for s in shapes[name][3]]}')
    return out, java(shapes)


def java(shapes):
    """What the blocks need to know of the boulders, as Java."""
    out = ['package com.pryuan.mcslime.block;', '', "/** The sky boulders' sizes, written by docs/art_spec_v7/labyrinth/build_sky_rocks.py with their models: change them there. */",
           'final class LabyrinthBoulderData {', '    /**', '     * One boulder, facing north.', '     *', '     * @param width  cells from west to east', '     * @param height cells upwards',
           '     * @param depth  cells from north to south', '     * @param solids by cell (along the width, then the depth, then the height), what stops a player: boxes x0 y0 z0 x1 y1 z1 in px', '     */',
           '    record Boulder(int width, int height, int depth, double[][][] solids) {}', '']
    for name, (w, h, d, solids) in shapes.items():
        rows = ['            {' + ', '.join('{' + ', '.join(map(str, b)) + '}' for b in cell) + '}' for cell in solids]
        out.append(f'    static final Boulder {name.upper()} = new Boulder({w}, {h}, {d}, new double[][][]{{\n' + ',\n'.join(rows) + '});')
    return '\n'.join(out + ['', '    private LabyrinthBoulderData() {}', '}', '']).replace('\n', '\r\n')


if __name__ == '__main__':
    made, code = files()
    bad = kit.save(made)
    path = kit.ROOT / 'src/main/java/com/pryuan/mcslime/block/LabyrinthBoulderData.java'
    if not path.exists() or path.read_bytes().decode('utf-8') != code:
        bad.append(path.name)
        print(path.name, 'not up to date' if '--check' in sys.argv else 'written')
        if '--check' not in sys.argv:
            path.write_bytes(code.encode('utf-8'))
    sys.exit(1 if bad and '--check' in sys.argv else 0)
