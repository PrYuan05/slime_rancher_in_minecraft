"""The labyrinth's smooth wall stone, with relief: labyrinth_sky_smooth_ctm (128 x 128), labyrinth_sky_smooth (one stone, 16 x 16) and its darker copies _shade50 .. 90.

Step 0:
  what      the stone that most of the labyrinth's walls are built of: large dressed slabs of pale limestone, 4 x 2 blocks, staggered
  why       user 2027-01-01: 「我看材質也是偏平喔」. Its light and dark lay 9 steps apart (standard deviation); the labyrinth's other stones have 17 to 30
  how       every slab has a broad bevel, lit above and on the left, in shadow below and on the right; the joints between them are deep; two in eight lie
            further in, so the one above throws a shadow on them; corners are broken off, here and there is a crack or a pit. The slabs' faces stay quiet:
            wide soft patches in runs of several px, two steps up and down
  like      weathered limestone ashlar; vanilla polished_andesite (bevel), stone_bricks (joints)
  kept      the joints' places since 2026-12-21 (build_round_corners.py, build_sky_edge.py and bridge_arch_model.py take parts that have none) and the mean colour,
            3 % darker
  shade     _shadeNN is the 16 px stone at NN %, for turned pieces that the game would light wrongly (round_pillar_model.py, labyrinth_geyser_model.py, copper_trim.py)

Usage: python -I docs/art_spec_v7/labyrinth/paint_sky_smooth.py [<folder>]
"""
import os
import sys

import numpy as np
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../src/main/resources/assets/mcslime/textures/block')
N = 128
# nine steps, cool grey: warmer towards the light, more violet towards the dark; the lowest three are for joints and shadows
P = [(118, 114, 132), (138, 134, 150), (158, 155, 168), (176, 173, 183), (189, 186, 195), (201, 199, 205), (210, 208, 212), (219, 217, 220), (229, 227, 228)]


def noise(seed, cx, cy):
    """soft noise that wraps, in cells of cx by cy px"""
    g = np.random.default_rng(seed).random((N // cy, N // cx))
    y, x = np.mgrid[0:N, 0:N]
    u, v = x / cx, y / cy
    i, j = u.astype(int), v.astype(int)
    f = lambda t: t * t * (3 - 2 * t)
    a, b = f(u - i), f(v - j)
    h, w = g.shape
    return (g[j % h, i % w] * (1 - a) + g[j % h, (i + 1) % w] * a) * (1 - b) + (g[(j + 1) % h, i % w] * (1 - a) + g[(j + 1) % h, (i + 1) % w] * a) * b


# (from, to, lies further in, tone) of each row's two slabs
ROWS = [[(0, 64, 0, -1), (64, 128, 0, 1)], [(32, 96, 1, 0), (96, 160, 0, 0)], [(0, 64, 0, 1), (64, 128, 0, -1)], [(32, 96, 0, 0), (96, 160, 1, 1)]]


def wall():
    f = .55 * noise(5, 32, 16) + .30 * noise(6, 16, 8) + .15 * noise(8, 8, 2)
    f = (f - f.mean()) / f.std()
    grain, wear, w2 = noise(12, 4, 1), noise(21, 8, 8), noise(22, 4, 4)
    T = np.zeros((N, N), int)
    for r, row in enumerate(ROWS):
        for s, (x0, x1, deep, tone) in enumerate(row):
            for ly in range(32):
                for lx in range(x1 - x0):
                    x, y = (x0 + lx) % N, r * 32 + ly
                    w, q = wear[y, x], w2[y, x]
                    R, B = x1 - x0 - 2 - lx, 30 - ly                          # the joint is the last column and the last line
                    v = f[y, x] * .75 + tone * .55 + (grain[y, x] - .5) * .6
                    t = 5 + (v > .8) + (v > 1.9) - (v < -.7) - (v < -1.7)
                    if R < 0 or B < 0:
                        t = 0 if q < .55 else 1
                    elif deep:                                                # further in: shadow falls on it from above and from the left, its foot catches the light
                        t = 4 + (v > -.1) + (v > 1.5)
                        if ly == 0: t = 1
                        elif ly == 1 or lx == 0: t = 2
                        elif ly == 2 and w > .35 or lx == 1: t = 3
                        elif B == 0: t = 7 if w > .3 else 6
                        elif R == 0: t = 6 if w > .5 else 5
                    else:
                        if ly == 0: t = 8 if w > .3 else 7
                        elif lx == 0: t = 8 if w > .62 else 7
                        elif ly == 1 or lx == 1: t = max(t, 7 if w > .55 else 6)
                        elif B == 0: t = 2
                        elif R == 0: t = 2 if w < .6 else 3
                        elif B == 1: t = 3
                        elif R == 1: t = 3 if w < .55 else 4
                        elif B == 2 and w < .6: t = min(t, 4)
                        for cx, cy, k in ((lx, ly, (r * 7 + s * 3) % 5), (R, ly, (r * 5 + s * 2 + 1) % 5), (lx, B, (r * 3 + s * 5 + 2) % 5), (R, B, (r + s * 4 + 3) % 5)):
                            if k >= 3:                                        # a corner broken off
                                d, z = cx + cy * 1.1 + 2.4 * (q - .5), (k - 1) * 1.5
                                if d < z - 1.2: t = 1 if cy < R and cx + cy < 2 else 2
                                elif d < z + .3: t = 7 if (cx, cy) != (R, B) else 3
                    T[y, x] = t
    for x, y, n, dx, seed in ((45, 1, 11, -1, 4), (52, 65, 9, 1, 8), (104, 125, 8, 1, 5)):    # cracks from a slab's edge inwards, a lit lip on their right
        q, dy = np.random.default_rng(seed), 1 if y < 120 else -1
        for i in range(n):
            if T[y % N, x % N] > 2: T[y % N, x % N] = 2 if i < n * .65 else 3
            if T[y % N, (x + 1) % N] in (4, 5, 6): T[y % N, (x + 1) % N] = 7
            if q.random() < .45:
                x += dx
                if T[y % N, x % N] in (4, 5, 6, 7): T[y % N, x % N] = 3
            y += dy
    q, put = np.random.default_rng(9), 0
    while put < 20:                                                           # pits, two or three px wide
        x, y = q.integers(0, N, 2)
        if all(T[(y + b) % N, (x + a) % N] in (4, 5, 6) for a in range(-1, 4) for b in (-1, 0, 1, 2)):
            put += 1
            for a in range(int(q.integers(2, 4))):
                T[y, (x + a) % N] = 2 if a else 3
                T[(y + 1) % N, (x + a) % N] = 7
    return T


def stone():
    """one stone of it: steps, slabs, walls, pots, pillars"""
    f = .6 * noise(31, 16, 8)[:16, :16] + .4 * noise(33, 8, 4)[:16, :16]
    f = (f - f.mean()) / f.std()
    g, w, T = noise(12, 4, 1), noise(21, 8, 8), np.zeros((16, 16), int)
    for y in range(16):
        for x in range(16):
            v = f[y, x] * .8 + (g[y, x] - .5) * .6
            t = 5 + (v > .8) - (v < -.8)
            if x == 15 or y == 15: t = 2 if (x + y) % 5 else 3
            elif y == 0: t = 7 if w[y, x] > .45 else 6                      # no more: a pillar's or a pot's strips start here, too
            elif x == 0: t = 6
            elif x == 14 or y == 14: t = 3 if w[y, x] < .75 else 4
            elif y == 1: t = max(t, 5)
            T[y, x] = t
    for x, y in ((9, 10),):
        T[y, x] = T[y, x + 1] = 3
        T[y + 1, x] = T[y + 1, x + 1] = 7
    return T


def main(out):
    see = lambda T: Image.fromarray(np.array(P, np.uint8)[T])
    see(wall()).save(out + '/labyrinth_sky_smooth_ctm.png')
    one = see(stone())
    one.save(out + '/labyrinth_sky_smooth.png')
    for k in (50, 60, 70, 80, 90):
        one.point(lambda v, k=k: round(v * k / 100)).save(f'{out}/labyrinth_sky_smooth_shade{k}.png')


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else OUT)
