"""The dial of SR2's shadow plort collector (objLabyShadowPlortCollector_bronze) on the full size collector, and the whole collector at 70%.

Step 0:
  what      a half-round window in a stone arch, in a bronze ring. A disc turns behind it: a sun with rays when nothing has been fed;
            for every eighth it has got it turns 22.5 degrees to the right, the sun sets, stars and a moon come up from the left, and
            the enamel goes from olive gold over wine red to night violet. In the middle a stepped bronze boss with a pointed cap, in
            its hole a green sign on dark violet glass. When all is fed the moon lights up and the sign goes out. Two bronze lids lie
            on the tray before it
  made of   the small gem door's bronze (build_shadow_door_small.py): rose brown, light along its worn edges, green in patches. Dull
            enamel, dark glass. Sun, moon, stars and sign shine by themselves, flat and bright. The small one's drum, kerb, arch and
            dome are the large one's lilac-grey brick (bake_shadow_collector.py): the same colours, light and stains
  like      an old mantel clock with a moon dial
  vanilla   cut_copper, weathered_copper, sea_lantern, stone_bricks
  frames    the user's recordings. play4 seg_005 0:27 to 0:36 (Tower C): fed from nothing to full in one go, 0:29.4 sun, 0:32.8 five
            eighths, 0:34.4 nearly full, 0:35.4 the moon alight, 0:41 on: claimed, no lid standing up. play5 seg_005 3:28 to 4:14 (the
            hedge maze): 3:28 nothing, 3:36 a third, 3:59 two thirds, 4:14 full. Both are tinted by their zone's light (violet, pink):
            the colours here are the material's own (Shader/ShadowPlortDial.json), checked against the bronze and the stone beside it.
            The sign's triangles take turns to dim there; ours stand still
  shape     ShadowPlortDial.glb, plortCollector_base.glb, techDepositorPort01_*.glb, 1 m = 15.58 px, from the arch's middle: window 15,
            boss 8.2, the ring on it 5.4..6.7, the sign's disc 4.5, the cap's point 10.5, two legs that leave the boss at its sides
            and stand on the tray 8 to 10.5 px out. The picture is ShadowPlortDial_EmissiveMask.png: seven rays, the moon at 0.80 of
            the disc's radius, nine stars. At 70% every measure is rounded to whole px: 34 px wide, deep and high

Writes
  full size   textures/block/shadow_collector_large.png and the models shadow_plort_collector/fill_0..8 and claimed: the stone of the
              models as they are (gen_shadow_collector.py), with this in place of the old window, brass ring, port and lids. Run it again
              after that generator
  70%         textures/block/shadow_collector_small.png and the models shadow_plort_collector_small/fill_0..8 and claimed, all of it

Usage: python -I docs/art_spec_v7/labyrinth/build_shadow_dial.py [--check] [--only <texture name>] [--to <an assets/mcslime folder>]
"""
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sky_kit  # noqa: E402
from build_copper_gate import cloud  # noqa: E402
from sky_kit import STEP, T16, El, Thing, arc, box, flicker, hexes, num, rot, save  # noqa: E402

# px. mid: the arch's middle over the floor; win: the window's radius; out: the ring round it; wall: how far in front the stone wall under
# the arch stands (z, front +); floor: the tray's; cap: its side and how high its point stands; curl: the legs' bend, its middle's distance
# and height, its radii; lids: (from, to, half width) of each side's boards
FULL = dict(name='shadow_collector_large', model='shadow_plort_collector', mid=24, win=15, out=17, boss=8, ring=7, hole=5, cap=(5, 10.7), sill=21,
            curl=(6, 18, 2, 5), wall=13, floor=13, lids=((21, 27, 13), (17, 21, 16), (13, 17, 18)), seed=7, green=5.0)
# seven tenths of it, for the towers at that size. R: its stone's radius; foot, kerb: the plinth's height, the kerb's inner radius;
# course, brick: how high and how long a brick is
SMALL = dict(name='shadow_collector_small', model='shadow_plort_collector_small', mid=17, win=11, out=12, boss=6, ring=5, hole=4, cap=(4, 7.9), sill=15,
             curl=(4, 12, 2, 4), wall=11.5, floor=9, lids=((18, 22, 9), (15, 18, 11), (11, 15, 13)), seed=7, green=4.0,
             R=17, foot=2, kerb=13, course=3, brick=6)

DAY = hexes('#3d3a24', '#504b2b', '#645d32', '#79703a', '#8d8443', '#a0974f', '#b3ab60')            # the small gem door's enamel
DUSK = hexes('#3a1a2a', '#502131', '#692b37', '#823839', '#99473b', '#ae583f', '#c06b48')
NIGHT = hexes('#1a1430', '#221a3c', '#2c2249', '#372b58', '#433667', '#504276', '#5f5086')
SUN = hexes('#cf9a35', '#eec640', '#fbe45a', '#fff5a4')                                                         # by day, and the moon when all is fed
LOW = hexes('#a5683f', '#cf8d47', '#e9ab5c', '#f6cc86')                                                         # the setting sun, the moon and the stars
GLASS = hexes('#221b36', '#2a2242', '#33294f', '#3e3360')
SIGN = hexes('#4aa03a', '#74d847', '#a6f56c')
SIGNS = {5: ('...222...', '.........', '2..222..2', '2.22.22.2', '..1...1..', '2.11.11.2', '2..111..2', '.........', '...222...'),
         4: ('..222..', '2.....2', '2.121.2', '..2.1..', '2.010.2', '2.....2', '..222..')}
STATES = list(range(9)) + ['claimed']
RAYS = [(0, 3), (22.5, 1), (45, 2), (67.5, 1), (90, 3), (112.5, 1), (135, 2), (157.5, 1), (180, 3)]          # where they stand unfed, how long
LONG = {1: (0.77, 0.095), 2: (0.85, 0.115), 3: (0.95, 0.20)}                                                     # tip, half as wide at its root, in window radii
# by the window's radius. The moon at five eighths, six, seven and when full: its place (row, column) and how it looks. It opens upwards at
# first, to the right and a little up in the end
MOONS = {15: {5: (8, 2, '..... 1...1 11.11 11111 .111.'), 6: (4, 5, '..... 1...1 11..1 11111 .111.'), 7: (1, 8, '.1... 11... 11..1 11111 .111.'), 8: (0, 13, '.11.. 11... 11..1 11111 .111.')},
         11: {5: (6, 2, '1...1 11.11 11111 .111.'), 6: (3, 4, '1...1 11..1 11111 .111.'), 7: (1, 6, '.1... 11..1 11111 .111.'), 8: (0, 9, '.11.. 11..1 11111 .111.')}}
# where they stand when full, from the middle, and how big they are
STARS = {15: [(-0.32, 0.787, 3), (-0.637, 0.53, 2), (-0.38, 0.55, 1), (-0.597, 0.273, 3), (-0.80, 0.177, 1), (0.31, 0.62, 2), (0.607, 0.53, 3), (0.757, 0.353, 1), (0.62, 0.21, 2)],
         11: [(-0.36, 0.77, 1), (-0.66, 0.50, 3), (-0.80, 0.14, 1), (0.36, 0.66, 2), (0.68, 0.45, 3), (0.80, 0.10, 1)]}


# ------------------------------------------------------------------------------------------------ the parts

def disc(S, r0, r1, z0, z1, tag, faces, angles=range(16)):
    e = arc(S['mid'], r0, r1, z0, z1, [22.5 * i for i in angles], 'copper', faces, tag=tag)
    for b in e:
        b.h[0], b.true = r1 * T16, True
    return e


def lids(S):
    """Two lids over the tray, each in three boards, for the tray is round, and the bar between them."""
    f, e = S['floor'], []
    for z0, z1, w in S['lids']:
        e += [box(*sorted((8 + s, 8 + s * w)), f, f + 1, z0, z1, 'copper', 'up', tag='lid') for s in (-1, 1)]
    return e + [box(7, 9, f + 1, f + 2, S['lids'][-1][0], S['lids'][0][1] - 1, 'copper', 'up east west', tag='bar')]              # as far as the kerb


def parts(S):
    m, w, win, out = S['mid'], S['wall'], S['win'], S['out']
    e = []
    for k in STATES:
        e.append(box(8 - win - 0.5, 8 + win + 0.5, m, m + win, w - 2, w - 1, 'stone', 'south', tag=f'ground{k}'))          # an odd number of texels,
        e.append(box(8 - win - 0.5, 8 + win + 0.5, m, m + win, w - 2, w - 1 + STEP, 'glow', 'south', tag=f'sky{k}'))        # so that there is a middle one
    for tag, some in (('rim', (-3, -2, 2, 3)), ('top', (-1, 0, 1)), ('lit', (-1, 0, 1))):
        e += disc(S, win, out, w - 1, w + 2, tag, 'south up down', some)
    for s in (-1, 1):
        x = sorted((8 + s * win, 8 + s * out))
        e.append(box(*x, S['sill'], m + out * T16, w - 1, w + 2, 'copper', 'south east west down', tag='rim'))
        e[-1].true = True
        x = sorted((8 + s * (S['boss'] - 2), 8 + s * win))
        e.append(box(*x, S['sill'], m, w - 1, w + 1, 'copper', 'south up down', tag='sill'))
        cx, cy, r0, r1 = S['curl']
        curl = arc(cy, r0, r1, w, w + 2.2, [s * a for a in (22.5, 45, 67.5)], 'copper', 'south up down', x=8 + s * cx, tag='curl')
        for i, b in enumerate(curl):                            # each a little deeper than the one before, for at their inner ends they overlap
            b.h[0], b.true = r1 * T16, True
            b.c[2] = w + 1.1 - STEP * i
            b.h[2] = 1.1
        x = sorted((8 + s * (cx + r0), 8 + s * (cx + r1)))
        curl.append(box(*x, S['floor'], cy + r1 * T16, w, w + 2.2 - 3 * STEP, 'copper', 'south east west', tag='foot'))
        curl[-1].true = True
        e += curl
    e += disc(S, S['hole'], S['boss'], w - 1, w + 1.5, 'boss', 'south up')                      # behind the whole ring: nothing dark shows at its joints
    e += disc(S, S['hole'], S['ring'], w, w + 3, 'ring', 'south up down')
    a, top = S['cap']
    e.append(El((8, m + top - a / math.sqrt(2), w - 0.3), (a, a, 2), rot(z=45), 'copper', 'south up east', tag='cap'))          # its lower half ends behind the boss and the hole
    h, n = S['hole'], len(SIGNS[S['hole']]) / 2
    e.append(box(8 - h, 8 + h, m - h, m + h, w - 1, w + 0.9, 'metal', 'south', tag='hole'))
    e.append(box(8 - n, 8 + n, m - n, m + n, w - 1, w + 0.9 + STEP, 'glow', 'south', tag='sign'))
    return e + lids(S) + (masonry(S) if 'R' in S else [])


def masonry(S):
    """The small one's stone, as the large one's (gen_shadow_collector.py): a plinth and a drum of sixteen sides, a kerb round the tray's front
    half, behind it a hood that ends in half a dome, and an arch of stones round the window, every other one standing out."""
    R, w, f, m, e = S['R'], S['wall'], S['floor'], S['mid'], []
    b = R * T16                                                 # half as wide as each side

    def put(c, size, m, faces, tag):
        e.append(El(c, size, m, 'stone', faces, tag=tag))
        e[-1].true = True

    def side(a, y0, y1, faces, tag, r0=S['kerb']):
        q, r = math.radians(a), (r0 + R) / 2
        g = w - 8 - b if abs(a) == 90 else 0                    # the hood's two foremost come as far as the wall
        put((8 + r * math.sin(q), (y0 + y1) / 2, 8 + r * math.cos(q) + g / 2), (2 * b + g, y1 - y0, R - r0), rot(y=a), faces, tag)

    for i in range(-7, 9):
        side(22.5 * i, 0, S['foot'], 'south', 'plinth')
        side(22.5 * i, S['foot'], f if abs(i) < 4 else m - b, 'south', 'wall')
        if abs(i) < 4:
            side(22.5 * i, f, f + 2 + i % 2, 'south north up' + ' east west' * (i % 2), 'kerb')
    put((8, (f + m) / 2, w - 0.5), (2 * R, m - f, 1), None, 'south', 'wall')
    for i in range(-4, 5):
        e.extend(arc(m, S['win'], R, w - 1, w + (i % 2 == 0), [22.5 * i], 'stone', 'south up' + ' east west' * (i % 2 == 0), inset=0, tag='arch'))
        e[-1].h[0], e[-1].true = b, True
    for i in range(4, 13):                                      # the dome's ribs, each of four stones, and the one on top
        for k in range(4 + (i == 4)):
            t, q, r = math.radians(22.5 * k), math.radians(22.5 * i), R - 3
            g = w - 9 - b if i in (4, 12) else 0                # the arch's stones go on in front of these two
            put((8 + r * math.cos(t) * math.sin(q), m + r * math.sin(t), 8 + r * math.cos(t) * math.cos(q) + g / 2), (2 * b + g, 2 * b, 6), rot(x=-22.5 * k, y=22.5 * i), 'south', 'dome')
    return e


STONE = ('plinth', 'wall', 'kerb', 'arch', 'dome')


def of_state(k):
    """The tags of what one sees of it."""
    return set(STONE) | {f'ground{k}', f'sky{k}', 'rim', 'sill', 'curl', 'foot', 'boss', 'ring', 'cap', 'hole', 'lid', 'bar'} | ({'lit'} if k == 'claimed' else {'top', 'sign'})


# ------------------------------------------------------------------------------------------------ the picture that turns

def lab(c):
    c = np.asarray(c, float)
    c = np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4)
    m = np.cbrt(c @ np.array([[0.4122214708, 0.2119034982, 0.0883024619], [0.5363325363, 0.6806995451, 0.2817188376], [0.0514459929, 0.1073969566, 0.6299787005]]))
    return m @ np.array([[0.2104542553, 1.9779984951, 0.0259040371], [0.7936177850, -2.4285922050, 0.7827717662], [-0.0040720468, 0.4505937099, -0.8086757660]])


def rgb(v):
    m = (v @ np.array([[1.0, 1.0, 1.0], [0.3963377774, -0.1055613458, -0.0894841775], [0.2158037573, -0.0638541728, -1.2914855480]])) ** 3
    c = np.clip(m @ np.array([[4.0767416621, -1.2684380046, -0.0041960863], [-3.3077115913, 2.6097574011, -0.7034186147], [0.2309699292, -0.3413193965, 1.7076147010]]), 0, 1)
    return np.where(c <= 0.0031308, 12.92 * c, 1.055 * c ** (1 / 2.4) - 0.055)


def between(a, b, u):
    return np.array(rgb(lab(a) * (1 - u) + lab(b) * u))


def enamel(t):
    """Its seven tones when t of it is fed: night falls at five eighths and is there at seven."""
    return between(DAY, DUSK, 2 * t) if t < 0.5 else between(DUSK, NIGHT, min(1.0, (t - 0.5) / 0.32))


def share(shape, x, y, n=8):
    """How much of each texel round x, y the shape covers."""
    o = (np.arange(n) + 0.5) / n - 0.5
    return sum(shape(x + a, y + b) for a in o for b in o) / n ** 2


def places(S):
    R = S['win']
    return np.meshgrid(np.arange(2 * R + 1.0) - R, R - 0.5 - np.arange(R))


def moon(S, k):
    """Where it stands in the picture and which texels it is."""
    j, i, shape = MOONS[S['win']][8 if k == 'claimed' else k]
    shape = np.array([[c == '1' for c in line] for line in shape.split()])
    return np.s_[j:j + shape.shape[0], i:i + shape.shape[1]], shape


def heavens(S, k):
    """The disc's lights, a tone 1..4 for each texel or 0, row by row from the top."""
    R, full = S['win'], k in (8, 'claimed')
    x, y = places(S)
    turn = 22.5 * (8 if full else k)
    out = np.zeros(x.shape, int)
    for a, n in RAYS:
        a = math.radians(a - turn)
        if full or math.sin(a) < -0.05:
            continue
        tip, half, root = LONG[n][0] * R, LONG[n][1] * R, 0.42 * R
        far, off = lambda p, q: p * math.cos(a) + q * math.sin(a), lambda p, q: q * math.cos(a) - p * math.sin(a)
        ray = lambda p, q: (far(p, q) > root) & (np.abs(off(p, q)) < half * (tip - far(p, q)) / (tip - root))
        line = (np.abs(off(x, y)) <= max(abs(math.cos(a)), abs(math.sin(a))) / 2 + 1e-6) & (far(x, y) > root) & (far(x, y) < tip - 0.35)
        f = (far(x, y) - root) / (tip - root)
        tone = np.where(f < 0.42, 4, np.where(f < 0.8, 3, 2)) - (off(x, y) < -0.6) * (n == 3)
        out = np.where((share(ray, x, y) >= 0.5) | line, np.maximum(out, np.maximum(tone, 1)), out)
    if full or k in MOONS[R]:
        at, shape = moon(S, k)
        lit = np.where(np.subtract.outer(np.arange(shape.shape[0]), np.arange(shape.shape[1])) > shape.shape[0] - shape.shape[1], 3, 2)              # its lower left the lightest
        out[at] = np.where(shape, lit + (k == 'claimed'), out[at])
    for u, v, n in STARS[R]:
        c, s = math.cos(math.radians(180 - turn)), math.sin(math.radians(180 - turn))
        p, q = (u * c - v * s) * R, (u * s + v * c) * R
        if q < 0.6:
            continue
        i, j = np.round(p), np.floor(q) + 0.5
        d = np.abs(x - i) + np.abs(y - j)
        out = np.where((out == 0) & (d == 1) & (n > 1), n - 1, out)
        out = np.where(d == 0, {1: 2, 2: 3, 3: 4}[n], out)
    return out


def ground(S, k):
    """The enamel under it: a tone of enamel()'s for each texel, and for the full one how much the moon lights it."""
    R, full = S['win'], k == 'claimed'
    x, y = places(S)
    r = np.hypot(x, y)
    n = 0.6 * cloud(np.floor((x + 40) / 2) * 2, np.floor(y + 40), 6, 4.0) + 0.4 * cloud(np.floor((x + 40) / 2) * 2, np.floor(y + 40), 3, 9.0)
    tone = 5.0 - 4.0 * (r - S['boss']) / (R - S['boss']) + 1.6 * (n - 0.5) - 0.9 * (y < 1) - 0.8 * (r > R - 1.2)
    if not full and k < 4:                                      # the sun's shine round its rays
        on = np.pad(heavens(S, k) > 0, 1)
        tone = tone + (1.3 - 0.3 * k) * (on[:-2, 1:-1] | on[2:, 1:-1] | on[1:-1, :-2] | on[1:-1, 2:])
    if not full:
        return np.clip(np.round(tone), 0, 6).astype(int), np.zeros(x.shape)
    at, _ = moon(S, k)
    glow = np.clip(1 - (np.hypot(x - x[at].mean(), y - y[at].mean()) - 0.133 * R) / (0.36 * R), 0, 1)
    return np.clip(np.round(tone), 0, 6).astype(int), np.round(glow * 3) / 3


# ------------------------------------------------------------------------------------------------ painting

def many(x, y, angles):
    """How far a point lies from the middle of a ring of flat bars, each reckoned outwards from its own flat."""
    a = np.radians(np.array(angles))
    return (x[..., None] * np.sin(a) + y[..., None] * np.cos(a)).max(-1)


def tones(S):
    def f(P, L, N, tags):
        """Light from above; the edges worn light, what lies behind a higher part dark beside it."""
        x, y = P[..., 0] - 8, P[..., 1] - S['mid']
        front, t = N[..., 2] > 0.9, tags.astype(str)
        is_ = lambda *q: np.isin(t, q)
        g = lambda *q: front & is_(*q)
        arch, ring = many(x, y, [22.5 * i for i in range(-4, 5)]), many(x, y, [22.5 * i for i in range(16)])
        thin = S['out'] - S['win'] < 2
        out = -1.0 - 0.45 * N[..., 2] + 0.012 * y
        out = out + np.where(g('rim', 'top', 'lit'), 1.0 if thin else np.where(arch < S['win'] + 1, 1.9, 0.0), 0)
        h = y - (S['sill'] - S['mid'])
        out = out + np.where(g('sill'), np.select([h > S['mid'] - S['sill'] - 1, h > 1], [1.7, 0.1], -0.8), 0)
        cx, cy, r0, r1 = S['curl']
        curl = many(np.abs(x) - cx, P[..., 1] - cy, [0, 22.5, 45, 67.5, 90])
        out = out + np.where(g('curl', 'foot'), np.select([curl > r1 - 1, curl > r1 - 2], [1.5, 0.3], -0.4), 0)
        out = out + np.where(g('boss'), 0.6 + np.select([ring > S['boss'] - 1], [1.1 + 0.05 * y], -1.2), 0)
        out = out + np.where(g('ring'), 0.8 + np.select([ring > S['ring'] - 1], [0.3 + 0.08 * y], 1.9 if S['ring'] - S['hole'] > 1 else 0.8), 0)
        out = out + np.where(g('cap'), np.where(L[..., 1] > L[..., 0], 2.0, 0.6), 0)
        out = out - np.where(is_('hole'), 1.2 - 0.12 * y, 0) - np.where(~front & is_('rim', 'top', 'lit', 'sill', 'foot'), 0.4, 0)
        out = out + np.where(is_('bar'), np.where(N[..., 1] > 0.9, 0.9, -0.2), 0)
        out = out + np.where(is_('lid'), np.select([np.abs(x) < 2, P[..., 2] < S['wall'] + 1], [0.4, -1.6], -0.4), 0)
        return out
    return f


def green(S):
    def f(P, tags):
        """Where the bronze has gone green: soft patches on the ring, the legs and the lids."""
        x, y, z, t = P[..., 0] - 8, P[..., 1] - S['mid'], P[..., 2], tags.astype(str)
        hoop, legs, lid = np.isin(t, ('rim', 'top', 'lit')), np.isin(t, ('curl', 'foot')), t == 'lid'
        far = S['out'] * np.arctan2(x, np.maximum(y, 0)) - np.sign(x) * np.minimum(y, 0)
        u, v = np.where(hoop, far, x), np.where(hoop, np.hypot(x, np.maximum(y, 0)), np.where(lid, z, y))
        u = np.floor(u / 2) * 2
        n = 0.65 * cloud(u, np.floor(v), 9, S['green']) + 0.35 * cloud(u, np.floor(v), 4, 8.0)
        return n > np.select([hoop & (np.abs(far) > 5), legs, lid], [0.62, 0.62, 0.70], 9)
    return f


def bricks(S, cv, tags):
    """The small one's stone painted as the large one's is (bake_shadow_collector.py): light from the left, over it and in front, courses that
    run round it and up the dome, worn patches. Gives each texel its step on that ramp and where the plinth's paler stone is."""
    P, N = cv.pos, cv.nrm
    x, y, z = P[..., 0] - 8, P[..., 1], P[..., 2] - 8
    t = tags.astype(str)
    R, f, m, foot, c, long = S['R'], S['floor'], S['mid'], S['foot'], S['course'], S['brick']
    lit = N @ (np.array([-0.55, 0.62, 0.56]) / np.linalg.norm([0.55, 0.62, 0.56]))
    out = 3 + np.where(lit > 0.45, 1, 0) - np.where(lit < -0.25, 1, 0) + np.where(y > m + 7, 1, 0) - np.where(y < f - 4, 1, 0)
    out = out + cv.cluster_steps(cell=2.0, up=0.16, down=0.18, seed=7) + cv.rim_steps(min_side=3)
    rh = np.hypot(x, z)
    way = np.where(N[..., 2] > 0.9, x, rh * np.arctan2(x, z))
    dome, up = (t == 'dome') & (y > m), N[..., 1] > 0.9
    h = np.where(dome, m - foot + R * np.arctan2(np.maximum(y - m, 0), np.maximum(rh, 1e-3)), y - foot)
    n = np.floor(h / c).astype(int)
    joint = (np.floor(h) % c == 0) | ((np.floor(way + long / 2 * (n % 2)) % long == 0) & (~dome | (rh > 3)))
    out = out - np.where(joint & np.isin(t, ('wall', 'dome')) | (joint & (t == 'kerb') & ~up & (rh > R - 1)), 2, 0)
    out = out + np.where((t == 'kerb') & up, np.where(rh > R - 1.1, 1, 0) - np.where(rh < S['kerb'] + 1.1, 1, 0), 0)
    out = out - np.where((t == 'plinth') & (y < foot / 2), 1, 0)
    return out, t == 'plinth'


def pack(cubes, els):
    """As sky_kit's, the highest first whatever they are made of: that packs the pictures close."""
    items = [(c, f, *(max(1, int(round(v))) for v in sky_kit.sb.face_size(c, f))) for c in cubes for f in c.faces]
    items.sort(key=lambda t: (-t[3], -t[2], t[0].idx, t[1]))
    for W, H in ((128, 64), (256, 64), (128, 128), (256, 128)):
        sky, rects = [0] * W, []
        for c, f, w, h in items:
            y, x = min((max(sky[x:x + w + 2]), x) for x in range(W - w - 1))
            if y + h + 2 > H:
                break
            rects.append(sky_kit.sb.FaceRect(c, f, x + 1, y + 1, w, h))
            sky[x:x + w + 2] = [y + h + 2] * (w + 2)
        else:
            return rects, W, H
    raise SystemExit('too many faces')


sky_kit.pack = pack


def average(name):
    return np.asarray(Image.open(sky_kit.ASSETS / f'textures/block/{name}.png').convert('RGB'), float).reshape(-1, 3).mean(0) / 255


class Dial(Thing):
    def __init__(self, S):
        super().__init__(S['name'], parts(S), seed=S['seed'], extra=tones(S), patina=green(S))
        self.S = S
        for e in self.els:
            if e.tag not in STONE:
                e.keep, e.seams = True, (True, True)

    def paint(self):
        super().paint()
        cv, S = self.cv, self.S
        if 'R' in S:
            tags = np.array([e.tag for e in self.els] + [''], object)[cv.owner]
            step, pale = bricks(S, cv, tags)
            mine = cv.mask & np.isin(tags.astype(str), STONE)
            for name, w in (('shadow_collector_stone', mine & ~pale), ('shadow_collector_trim', mine & pale)):
                cv.paint_ramp(sky_kit.sb.hue_ramp(average(name), steps=7, value_step=0.06), w, 0, step)
            cv.share_horizontal(0.4, 0.1, 3, mine)
        for r in self.rects:
            tag = self.els[r.cube.idx].tag
            at = np.s_[r.py:r.py + r.ph, r.px:r.px + r.pw]
            if tag.startswith('ground'):
                k = tag[6:] if tag == 'groundclaimed' else int(tag[6:])
                tone, glow = ground(S, k)
                c = enamel(1.0 if k == 'claimed' else k / 8)[tone]
                cv.rgba[at][..., :3] = c + (np.array(hexes('#a8705a')[0]) - c) * (0.55 * glow)[..., None]
            elif tag.startswith('sky') or tag == 'sign':
                k = tag[3:]
                if tag == 'sign':
                    s, ramp = np.array([['.012'.index(c) for c in line] for line in SIGNS[S['hole']]]), [SIGN[0], *SIGN]
                else:
                    s = heavens(S, k if k == 'claimed' else int(k))
                    ramp = [SUN[0], *between(SUN, LOW, 1.0 if k == 'claimed' else min(1.0, int(k) / 4))]
                c = np.array(ramp)[s]
                if k == 'claimed':                              # the moon alight
                    c[moon(S, k)[0]] = np.array([SUN[0]] + SUN)[s][moon(S, k)[0]]
                cv.rgba[at][..., :3] = c
                self.cut[at] = s == 0
            elif tag == 'hole':                                 # dark glass, a dull shine along its lower edge
                P = cv.pos[at]
                x, y = P[..., 0] - 8, P[..., 1] - S['mid']
                r = np.hypot(x, y)
                tone = 1 - (r < 0.45 * S['hole']) + (r > 0.62 * S['hole']) * (y < 0) + (r > 0.62 * S['hole']) * (y < -0.5 * S['hole'])
                cv.rgba[at][..., :3] = np.array(GLASS)[tone]
            elif tag == 'lit':                                  # the moon shines on the ring over it
                P, N = cv.pos[at], cv.nrm[at]
                d = np.hypot(P[..., 0] - 8, 0.7 * (P[..., 1] - S['mid'] - S['win']))
                g = np.clip(1 - d / (0.42 * S['win']), 0, 1) * np.where(N[..., 1] < -0.5, 1.0, 0.7)
                g = np.round(g * 4)[..., None] / 4
                c = cv.rgba[at][..., :3]
                cv.rgba[at][..., :3] = c + (np.array(hexes('#f1b264')[0]) - c) * 0.75 * g


# ------------------------------------------------------------------------------------------------ files

TURN = np.diag([-1.0, 1.0, -1.0])


def element(t, n):
    """Element n of t as the collector's models have it: its front to the north, the floor 16 px under the block."""
    e = t.els[n]
    c = np.array([16 - e.c[0], e.c[1] - 16, 16 - e.c[2]])
    j = {'from': [num(v, 5) for v in c - e.h], 'to': [num(v, 5) for v in c + e.h]}
    turns = [num(v) for v in sky_kit.euler(TURN @ e.m @ TURN)]
    axes = [(k, v) for k, v in zip('xyz', turns) if v]
    if axes:
        j['rotation'] = {'origin': [num(v, 5) for v in c], **({'axis': axes[0][0], 'angle': axes[0][1]} if len(axes) == 1 else dict(zip('xyz', turns)))}
    if e.tag not in STONE:
        j['shade_direction_override'] = 'up'
    if e.mat == 'glow':
        j['light_emission'] = 15
    j['faces'] = {}
    for f in e.faces:
        u0, v0, u1, v1 = t.uv[(n, f)]
        there = {'south': 'north', 'north': 'south', 'east': 'west', 'west': 'east'}.get(f, f)
        j['faces'][there] = {'uv': [u1, v1, u0, v0] if f in ('up', 'down') else [u0, v0, u1, v1], 'texture': '#d'}
    return j


def stone(state):
    """The stone of the large collector's model as it is, without what is hidden now: the panel that the window takes the place of, the tray
    under the lids, and the inner sides of the arch's stones, where the bronze ring lies."""
    m = json.loads((sky_kit.ASSETS / f'models/block/{FULL["model"]}/{state}.json').read_text(encoding='utf-8'))
    out = []
    for e in m['elements']:
        lo, hi, faces = np.array(e['from'], float), np.array(e['to'], float), e['faces']
        if not {f['texture'] for f in faces.values()} <= {'#0', '#tD'} or (lo[2] == 4 and hi[2] == 5) or (list(faces) == ['up'] and hi[1] == FULL['floor'] - 16):
            continue
        if hi[2] == 4 and lo[2] in (2, 3):
            r = e.get('rotation', {'axis': 'z', 'angle': 0, 'origin': [0, 0, 0]})
            turn, o = rot(z=r['angle']), np.array(r['origin'], float)
            for f, n in (('west', (-1, 0, 0)), ('east', (1, 0, 0)), ('down', (0, -1, 0)), ('up', (0, 1, 0))):
                p = (lo + hi) / 2 + np.array(n) * (hi - lo) / 2
                if f in faces and abs((turn @ (p - o) + o - (8, FULL['mid'] - 16, 0)) @ (turn @ np.array(n, float)) + FULL['win']) < 0.01:
                    del faces[f]
        out.append(e)
    return {k: v for k, v in m['textures'].items() if k in ('0', 'tD', 'particle')}, out


def under(S):
    """The small one's under side, in strips."""
    R = S['R']
    return ({'tD': 'mcslime:block/shadow_collector_trim_flat_dark', 'particle': 'mcslime:block/shadow_collector_stone'},
            [{'from': [8 - w, -16, 8 + a], 'to': [8 + w, -15, 8 + b], 'faces': {'down': {'uv': [0, 0, 1, 1], 'texture': '#tD'}}}
             for a, b, w in ((-R + 1, -12, 6), (-12, -7, 12), (-7, 7, 15), (7, 12, 12), (12, R - 1, 6))])


def models(t):
    out = {}
    for k in STATES:
        name, tags = f'fill_{k}' if k != 'claimed' else k, of_state(k)
        tex, els = under(t.S) if 'R' in t.S else stone(name)
        mine = [n for n, e in enumerate(t.els) if e.tag in tags]
        out[f'models/block/{t.S["model"]}/{name}.json'] = {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'ambientocclusion': False,
                                                           'textures': {'d': f'mcslime:block/{t.name}', **tex}, 'elements': els + [element(t, n) for n in mine]}
    return out


if __name__ == '__main__':
    to = Path(sys.argv[sys.argv.index('--to') + 1]) if '--to' in sys.argv else None
    files = {}
    for S in (FULL, SMALL):
        if '--only' in sys.argv and S['name'] != sys.argv[sys.argv.index('--only') + 1]:
            continue
        t = Dial(S).bake()
        out = models(t)
        print(f'{t.name}: atlas {t.tw}x{t.th} ({t.area():.0%} full)')
        for k in (0, 'claimed'):
            els = [e for e in t.els if e.tag in of_state(k)]
            whole = out[f'models/block/{S["model"]}/{"claimed" if k else "fill_0"}.json']['elements']
            bad = flicker(els)
            print(f'  {k}: {len(els)} of its own elements, {sum(len(e.faces) for e in els)} faces; whole model {len(whole)}, {sum(len(e["faces"]) for e in whole)}; {len(bad)} pairs that would flicker',
                  [(els[i].tag, f, els[j].tag, g, d, q) for i, f, j, g, d, q in bad[:6]])
        files.update({f'textures/block/{t.name}.png': t.rgba, **out})
    if save(files, to) and '--check' in sys.argv:
        raise SystemExit(1)
