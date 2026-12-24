"""The round pipe fittings' and clay pots' own textures (user 2026-12-23: cut faces must not be one flat colour, nor look torn).

Material brief
  pipe body   the labyrinth's indigo pipe metal, brushed round the pipe; the straight pipe's own six colours. Repeats every
              48 texels round (three times round the 16 bars of 9) and every 32 along, so a bend's bars carry on from one another.
  brass       old turned brass (the look of vanilla cut copper): brushed along the ring, a worn bright outer edge, dull inside,
              a little green in the dull parts. Four tones, one a texture; the right-hand column is a plate's outer edge.
  edge        the narrow faces: one strip for each height, bright along the top, dark along the bottom; then the pipe wall cut across, and
              the same for the joints of a bend, where a hair of it shows beside the skin: no bright edge, about 0.72 of the skin's light.
  sky copper  the sky's rose copper band as the half slab's top (plates of 4 x 4 blocks, the full band's own seams) and the
              planter's rim: brushed along the plate, five near tones, where the full band's top is two thirds one colour.
  window      the glowing water behind a pipe's window, SR2's courtyard pipe (labyPipe01_glassPort): blue violet, pale veins that
              drift, a bright line all round its edge. Five near tones and two bright ones; the round ends are cut out.
  clay        hand-thrown terracotta: rings left by the fingers, a pale worn lip, a darker foot. 48 texels round, 32 up.

  python -I docs/art_spec_v7/labyrinth/paint_pipe_kit_textures.py [--check]
"""
import math
import os
import random
import sys

from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', '..', 'src', 'main', 'resources', 'assets', 'mcslime', 'textures', 'block')
hexc = lambda h: tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))
ramp = lambda s: [hexc(h) for h in s.split()]
BODY = ramp('2a2738 3c3d52 4e4c65 615c78 756d8b 897f9e')
BRASS = {'mid': ramp('94603f b07c4c c3915a d1a267 e2b97a f0d295'), 'dark': ramp('66392b 7d4b34 925e3d a57049 b98658 cfa06d'),
         'light': ramp('b5834f cb9c60 dbb06f e8c281 f2d497 f8e3b0'), 'deep': ramp('3d221d 4f2d24 603a2d 714a38 866046 9d7755')}
PATINA = ramp('4b756d 6b978a')
CLAY = ramp('683628 7e4632 93563d a5664a b87a5a cc9570')
WATER = ramp('5a55d6 6662e2 726fec 827ff2 a3a4f8 c6caff e2f1ff')
ROSE = ramp('ab787c bf8e8a cfa59b d5afa3 debdaf e5c9ba ebd7c7')
# strips of the edge texture: face height -> first row
STRIPS = {3: 0, 4: 6, 5: 13, 7: 21, 8: 31}
CUT_ROW, JOINT_ROW = 42, 52
FRAMES = 12                                             # of the window's drift
SIDE = 2 * 22 * math.tan(math.radians(11.25))           # one of the 16 sides of the pipe's outside, in px


def streaks(w, h, rng, share, runs, along='x'):
    """Steps 0..n of a ramp as short brushed runs, repeating every w and h."""
    g = [[2] * w for _ in range(h)]
    n = w * h
    for _ in range(int(n * share)):
        x, y, ln, d = rng.randrange(w), rng.randrange(h), rng.randint(*runs), rng.choice((-1, -1, 1, 1, 1))
        for i in range(ln):
            a, b = ((x + i) % w, y) if along == 'x' else (x, (y + i) % h)
            g[b][a] = max(1, min(4, 2 + d if g[b][a] == 2 else g[b][a]))
    return g


def body():
    rng, W, H = random.Random(231), 48, 32
    g = streaks(W, H, rng, 0.11, (4, 11))
    for _ in range(9):                                  # a few worn dark and bright scratches
        x, y, ln, v = rng.randrange(W), rng.randrange(H), rng.randint(2, 5), rng.choice((0, 0, 5))
        for i in range(ln):
            g[y][(x + i) % W] = v
    im = Image.new('RGB', (64, 64))
    for y in range(64):
        for x in range(64):
            im.putpixel((x, y), BODY[g[y % H][x % W]])
    return im


def plate(tone, seed):
    rng, N, c = random.Random(seed), 32, BRASS[tone]
    g = streaks(N, N, rng, 0.13, (3, 9), 'y')
    im = Image.new('RGB', (N, N))
    for y in range(N):
        for x in range(N):
            im.putpixel((x, y), c[g[y][x]])
    for y in range(N):                                  # the outer edge: worn bright, then a turned groove
        im.putpixel((N - 1, y), c[5 if (y * 7 + seed) % 11 < 7 else 4])
        im.putpixel((N - 2, y), c[4 if (y * 5 + seed) % 9 < 6 else 3])
        im.putpixel((N - 4, y), c[1 if (y * 3 + seed) % 10 < 7 else 0])
    for _ in range(5):                                  # green in the dull parts
        x, y, ln = rng.randrange(6, N - 6), rng.randrange(N), rng.randint(2, 4)
        for i in range(ln):
            im.putpixel((x, (y + i) % N), PATINA[0 if tone in ('dark', 'deep') else 1])
    return im


def edge():
    rng, W = random.Random(77), 64
    im = Image.new('RGB', (W, 64), BRASS['mid'][2])

    def strip(row, h, c, foot):
        g = streaks(W, h, rng, 0.14, (3, 9))
        for x in range(W):
            for y in range(h):
                im.putpixel((x, row + y), c[g[y][x]])
            im.putpixel((x, row), c[5 if (x * 7 + h) % 12 < 7 else 4])
            im.putpixel((x, row + h - 1), c[foot if (x * 5 + h) % 9 < 7 else 1])
            for y in range(h, h + 2):                   # spare rows, so nothing bleeds in from the next strip
                im.putpixel((x, row + y), im.getpixel((x, row + h - 1)))
    for h, row in STRIPS.items():
        strip(row, h, BRASS['dark'][1:] + BRASS['mid'][4:5], 0)
    strip(CUT_ROW, 5, BODY, 0)
    for y in range(CUT_ROW + 7, 64):
        for x in range(W):
            im.putpixel((x, y), im.getpixel((x, CUT_ROW + 2)))
    rng = random.Random(52)
    for y in range(JOINT_ROW, JOINT_ROW + 7):
        x = 0
        while x < W:
            n, c = rng.randint(2, 5), BODY[rng.choice((0, 0, 0, 1, 1, 1, 1, 1, 1, 1, 2))]
            for i in range(x, min(W, x + n)):
                im.putpixel((i, y), c)
            x += n
    return im


def clay():
    rng, W, H = random.Random(415), 48, 32
    g = streaks(W, H, rng, 0.10, (4, 12))
    for y, d in ((6, -1), (7, 1), (11, -1), (15, -1), (16, 1), (20, -1), (24, 1), (25, -1)):      # rings, wavering
        gap = rng.randrange(W)
        for x in range(W):
            if (x - gap) % W > 6:
                yy = y + (1 if (x + y * 5) % 24 > 17 else 0)
                g[yy][x] = max(0, min(5, 2 + d))
    for y, v in ((2, 1), (3, 2), (4, 3), (5, 2)):       # the neck: whole rings, for its staves overlap in teeth that any break would show
        g[y] = [v] * W
    im = Image.new('RGB', (64, 64))
    for y in range(64):
        for x in range(64):
            v = g[min(y, H - 1)][x % W]
            if y == 0:
                v = 5 if (x % W * 5) % 13 < 9 else 4
            elif y == 1:
                v = max(v, 3)
            im.putpixel((x, y), CLAY[v])
    return im


def rose_top():
    rng, N, P = random.Random(808), 128, 64
    im = Image.new('RGB', (N, N))
    for py in range(0, N, P):
        for px in range(0, N, P):
            dull = (px, py) == (0, P)                       # one plate in four is duller, as on the full band
            g = streaks(P, P, rng, 0.10, (5, 14))
            for _ in range(7):                              # broad worn patches, so no block's face is plain
                cx, cy, r = rng.randrange(P), rng.randrange(P), rng.randint(6, 10)
                d = rng.choice((-1, 1))
                for y in range(cy - r // 2, cy + r // 2):
                    half = r - abs(y - cy) + rng.randint(-1, 2)
                    for x in range(cx - half, cx + half):
                        if g[y % P][x % P] == 2:
                            g[y % P][x % P] = 2 + d
            for y in range(P):
                for x in range(P):
                    v = ROSE[(1 if dull else 2) + g[y][x] - 1]
                    if x == P - 1 or y == P - 1:
                        v = ROSE[0]
                    elif x == P - 2 or y == P - 2:
                        v = ROSE[1]
                    elif x == 0 or y == 0:
                        v = ROSE[6] if (x + y) % 9 < 7 else ROSE[5]
                    im.putpixel((px + x, py + y), v)
    return im


def rose_rim():
    rng, N = random.Random(17), 16
    g = streaks(N, N, rng, 0.16, (3, 7))
    im = Image.new('RGB', (N, N))
    for y in range(N):
        for x in range(N):
            im.putpixel((x, y), ROSE[1 + g[y][x]])
    for x in range(N):                                      # rows 6..8 are the rim's front, 0 and 13 the outer edges of its top
        for y, v in ((0, 6 if x % 7 < 5 else 5), (6, 6 if x % 8 < 5 else 5), (8, 1 if x % 9 < 7 else 2), (15, 5 if x % 5 < 3 else 4)):
            im.putpixel((x, y), ROSE[v])
    return im


MCMETA = '{\r\n "animation": {\r\n  "width": 64,\r\n  "height": 128,\r\n  "frametime": 8,\r\n  "interpolate": true\r\n }\r\n}\r\n'


def window():
    """64 x 128 a frame, the pane's 45 x 76 texels at its corner: x round the pipe, y along it."""
    rng, W, H = random.Random(1857), 45, 76
    spots = []                                          # the veins run where two spots are as near: kept apart, or they crowd
    while len(spots) < 15:
        p = (rng.uniform(-6, W + 6), rng.uniform(-6, H + 6))
        if all(math.dist(p, q[:2]) > 12 for q in spots):
            spots.append((*p, rng.uniform(1.4, 2.6), rng.random(), rng.choice((-1, 1))))
    cloud = [(rng.uniform(0, W), rng.uniform(0, H), rng.uniform(5, 9), rng.choice((-1, -1, 1))) for _ in range(12)]
    im = Image.new('RGBA', (64, 128 * FRAMES), WATER[2] + (0,))
    for f in range(FRAMES):
        at = [(x + r * math.cos(math.tau * (t + d * f / FRAMES)), y + r * math.sin(math.tau * (t + d * f / FRAMES))) for x, y, r, t, d in spots]
        for x in range(W):
            k, t = x // 9 - 2, x % 9 - 4                                        # the frame crosses each of the pipe's five sides straight
            a, b = (14.0 * (1 - math.sqrt(1 - ((k + d) * SIDE / 21.9) ** 2)) for d in (-0.5, 0.5))      # window_end in the models' script
            end, slope = a + (b - a) * (t / SIDE + 0.5), abs(b - a) / SIDE
            for y in range(H):
                into = min(y + 0.5, H - y - 0.5) - end
                if into < -0.6:
                    continue
                px, py = x + 0.5 + 1.9 * math.sin(y / 6.1 + 1.0) + 0.9 * math.sin(y / 2.9), y + 0.5 + 1.9 * math.sin(x / 5.3) + 0.9 * math.sin(x / 2.3 + 2.0)
                (a, i), (b, j), (c, _) = sorted((math.dist((px, py), p), i) for i, p in enumerate(at))[:3]
                node = max(0.0, 1 - (c - a) / 6)                                # stout where three meet, thin between, some broken off
                line = b - a - 1.5 * node + (1.8 * min(1.0, (c - a) / 7) if (i * j + i + j) % 3 == 0 else 0)
                near = sum(d for cx, cy, r, d in cloud if math.dist((x, y), (cx, cy)) < r)
                v = 5 if line < 0.8 else 4 if line < 1.7 else 2 + max(-2, min(1, near))
                side = min(x, W - 1 - x)
                rim = min(into / math.hypot(1, slope), side + 0.5)
                v = 6 if rim < 3.0 else max(v, 4) if rim < 4.2 else v
                im.putpixel((x, 128 * f + y), WATER[v] + (255,))
    return im


def files():
    out = {'labyrinth_pipe_kit_body': body(), 'labyrinth_pipe_kit_edge': edge(), 'labyrinth_pot_clay': clay(),
           'labyrinth_pipe_kit_window': window(), 'labyrinth_sky_copper_band_slab_top_ctm': rose_top(), 'labyrinth_sky_copper_band_slab_top': rose_top().crop((16, 16, 32, 32)), 'labyrinth_planter_rim': rose_rim()}
    out.update({f'labyrinth_pipe_kit_brass_{t}': plate(t, 90 + i) for i, t in enumerate(BRASS)})
    return out


if __name__ == '__main__':
    bad = 0
    for n, im in files().items():
        p = os.path.join(OUT, n + '.png')
        same = os.path.exists(p) and Image.open(p).convert(im.mode).tobytes() == im.tobytes()
        bad += not same
        if '--check' not in sys.argv and not same:
            im.save(p, optimize=True)
    p, b = os.path.join(OUT, 'labyrinth_pipe_kit_window.png.mcmeta'), MCMETA.encode()
    if not os.path.exists(p) or open(p, 'rb').read() != b:
        bad += 1
        if '--check' not in sys.argv:
            open(p, 'wb').write(b)
    print(len(files()), 'textures', f'{bad} differ' if '--check' in sys.argv else f'{bad} written')
    sys.exit(1 if bad and '--check' in sys.argv else 0)
