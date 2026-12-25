"""The Terrarium's blue glacier ice (labyrinth_glacier_ice, sheet 117): the walls and tunnels of its last halls (SR2 zoneLabyrinthTerrarium_JungleGlacier);
and labyrinth_deep_glacier_ice, the same pattern darker, for the outer walls and the top of the cave of the last two buildings.
One 128 x 128 sheet laid over 8 x 8 blocks by place (mcslime:position_tiled), the same on all six sides.

Material brief: (1) the ice of whole walls, tunnels and shelves in the Terrarium's halls 13 to 16; it is looked at from close by and as walls of 20 blocks.
(2) hard, smooth, faintly shining: wide flat facets a tone apart, a few long fine cracks that catch the light; opaque, no glow, no streaks. (3) blue glacier
ice from an ice cave: broad scooped faces, thin healed cracks. (4) vanilla block/blue_ice.png for how little the tones of ice differ, block/packed_ice.png for
its long light lines; neither pattern is taken over. Colours measured in the play recording (walls at hue 225 - 233, saturation 57 - 66, value 78 - 96;
the dark outer walls 63, 71, 199).

python -I -X utf8 docs/art_spec_v7/labyrinth/paint_glacier_ice.py [--check]   writes (or compares) the sheets, block states, block models and items."""
import colorsys, io, json, math, os, sys
import numpy as np
from PIL import Image

S, ICON = 128, 17                                                         # texels round the sheet; the tile of it that the item shows
TONES = {'labyrinth_glacier_ice': ((233, 65, 84), (231, 62.5, 89), (230, 61.3, 91), (228.7, 60, 92.8), (227.3, 58.3, 94.6), (225.5, 56, 96.2), (219, 48, 98.5)),   # hue, saturation, value
         'labyrinth_deep_glacier_ice': ((241, 74, 67.5), (239, 71.5, 73), (238, 70, 75.4), (236.5, 68.8, 77.6), (235, 67, 79.8), (233, 64.5, 82), (226.5, 56, 87.5))}
SHARE = (.09, .21, .31, .25, .14)                                         # how much of the sheet tones 1 to 5 get; 0 and 6 are for the cracks
CRACKS = (((14, -6), (27, 40), (31, 74), (45, 104)), ((27, 41), (52, 55), (66, 58)), ((101, 42), (92, 72), (84, 103)))
FINE = ((46, 6, -5, 17), (52, 9, -3, 10), (74, 60, -7, 22), (79, 64, -4, 13), (112, 78, -8, 24), (117, 86, -4, 12), (20, 88, -5, 16), (61, 96, -6, 19), (104, 6, -5, 15), (8, 30, -4, 14))   # faint lines: from x, y, over and down
Y, X = np.mgrid[0:S, 0:S]


def wrap(d):
    """The shorter way round the sheet."""
    return (d + S / 2) % S - S / 2


def soft(rng, wide, tall, n):
    """Smooth noise that goes on over the sheet's edges."""
    f = np.zeros((S, S))
    for _ in range(n):
        cx, cy, a = rng.random() * S, rng.random() * S, rng.choice((-1, 1)); f += a * np.exp(-(wrap(X - cx) / wide) ** 2 - (wrap(Y - cy) / tall) ** 2)
    return (f - f.mean()) / f.std()


def facets(rng, n, lean):
    """n facets, taller than wide, leaning by lean, with slightly wavering edges: which one each texel lies in, and how far below its middle."""
    x, y = X + 1.3 * soft(rng, 9, 9, 90), Y + 1.3 * soft(rng, 9, 9, 90); mid = []
    far = lambda u, v: np.hypot(wrap(u - lean * wrap(v)) * 1.3, wrap(v) * .75)
    for _ in range(6000):                                                 # middles that keep apart
        c = rng.random(2) * S
        if all(far(c[0] - q[0], c[1] - q[1]) > .86 * S / math.sqrt(n) for q in mid): mid.append(c)
        if len(mid) == n: break
    k = np.array([far(x - q[0], y - q[1]) for q in mid]).argmin(0)
    return k, np.array([wrap(y - q[1]) for q in mid])[k, Y, X] / 24, len(mid)


def crack(points):
    """The texels along a bent line, one a step, and whether it runs flatter than 45 degrees there."""
    out = []
    for (x0, y0), (x1, y1) in zip(points, points[1:]):
        n, flat = int(max(abs(x1 - x0), abs(y1 - y0))), abs(x1 - x0) > abs(y1 - y0)
        out += [(round(x0 + (x1 - x0) * i / n), round(y0 + (y1 - y0) * i / n), flat) for i in range(n)]
    return out


def pattern():
    rng = np.random.default_rng(86)
    big, down, n = facets(rng, 9, .22); level = rng.permutation(np.linspace(-.8, .8, n))
    small, _, m = facets(rng, 26, -.3)
    v = .42 * level[big] + .26 * down + .66 * rng.permutation(np.linspace(-.8, .8, m))[small] + .18 * soft(rng, 22, 28, 60)
    t = np.digitize(v, np.quantile(v, np.cumsum(SHARE)[:-1])) + 1
    for _ in range(4):                                                    # no specks: a texel that shares its tone with fewer than three of its eight neighbours takes their middle one
        near = np.stack([np.roll(t, s, (0, 1)) for s in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (1, -1), (-1, 1), (-1, -1))])
        t = np.where((near == t).sum(0) < 3, np.median(near, 0).astype(int), t)
    was = t.copy()
    for a in range(n):                                                    # some of the big facets catch the light along an edge
        for b in range(n):
            if level[a] <= level[b]: continue
            edge = [(big == a) & (np.roll(big, d, ax) == b) for d, ax in ((1, 1), (-1, 1), (1, 0), (-1, 0))]
            if max(e.sum() for e in edge) >= 6 and rng.random() < .3:
                e = max(edge, key=lambda e: e.sum()); t[e] = np.minimum(6, was[e] + 1)
    for x, y, over, fall in FINE:                                        # faint lines inside the ice, a tone lighter than what they cross
        for a, b, _ in crack(((x, y), (x + over, y + fall))): t[b % S, a % S] = min(5, was[b % S, a % S] + 1)
    for line in map(crack, CRACKS):                                       # a light line, fainter at its ends, with a soft shadow beside a steep one and under a flat one
        for i, (x, y, flat) in enumerate(line):
            end, at, by = min(i, len(line) - 1 - i) / len(line), (y % S, x % S), ((y + flat) % S, (x + (not flat)) % S)
            t[at] = max(t[at], 6 if end > .2 else 5)
            if end > .12: t[by] = max(0, min(was[by], 4) - 1)
    return t


def sheet(tones, t):
    return np.array([[round(255 * c) for c in colorsys.hsv_to_rgb(h / 360, s / 100, v / 100)] + [255] for h, s, v in tones], np.uint8)[t]


def files():
    """Every file of the two blocks: path -> bytes."""
    a, js, t, out = 'src/main/resources/assets/mcslime/', lambda d: (json.dumps(d, indent=1) + '\n').encode(), pattern(), {}
    for name, tones in TONES.items():
        b = io.BytesIO(); Image.fromarray(sheet(tones, t)).save(b, 'PNG', optimize=True); tex = {s: f'mcslime:block/{name}_ctm' for s in ('side', 'top', 'bottom')}
        out |= {f'{a}textures/block/{name}_ctm.png': b.getvalue(),
                f'{a}blockstates/{name}.json': js({'variants': {'': {'type': 'mcslime:position_tiled', 'size': 8, 'template': 'mcslime:block/ctm/cube8', 'maps': [tex]}}}),
                f'{a}models/block/{name}.json': js({'parent': f'mcslime:block/ctm/cube8_{ICON}', 'textures': tex}),          # in the hand: one tile of the sheet
                f'{a}items/{name}.json': js({'model': {'type': 'minecraft:model', 'model': f'mcslime:block/{name}'}})}
    return out


def same(path, data):
    if not os.path.exists(path): return False
    if path.endswith('.png'): return np.array_equal(np.array(Image.open(path).convert('RGBA')), np.array(Image.open(io.BytesIO(data)).convert('RGBA')))
    return open(path, 'rb').read().replace(b'\r\n', b'\n') == data


if __name__ == '__main__':
    out = files(); todo = [p for p, d in out.items() if not same(p, d)]
    if '--check' not in sys.argv:
        for p in todo: open(p, 'wb').write(out[p])
    print(len(out), 'files,', len(todo), 'not up to date' if '--check' in sys.argv else 'written')
