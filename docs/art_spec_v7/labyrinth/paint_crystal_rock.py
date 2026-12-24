"""The long road's big crystals (labyrinth_crystal_rock_1 .. _6, sheet 78, user 2026-12-24: 「都可以」): six steps of smooth blue-violet rock from
the foot to the tip. Each is one 64 x 64 sheet laid over 4 x 4 blocks by place (mcslime:position_tiled). One pattern for all six, so a patch goes on
from one step into the next; the lightest tone of a step is close to the darkest of the step above.

Material brief: (1) the rock of the giant crystals that lean over the core's long road, 11 to 17 blocks high. (2) hard, smooth and dull: few tones, a
faint grain along the crystal, some short bright edges; no glow. (3) fluorite and sugar quartz: broad even faces with fine cleavage lines. (4) vanilla
block/calcite.png for how little a smooth rock's tones differ, block/amethyst_block.png for the slanting edges; neither pattern is taken over.

python -I -X utf8 docs/art_spec_v7/labyrinth/paint_crystal_rock.py [--check]   writes (or compares) textures, block states, block models and items."""
import io, json
import os, sys
import numpy as np
from PIL import Image
STEPS = np.array([(70, 64, 140), (92, 88, 170), (112, 112, 190), (140, 142, 212), (172, 178, 228), (208, 214, 242)], float)
TONES = (-.62, -.30, 0.0, .30, .62); S = 64


def colour(x):
    """The colour x steps up the crystal; beyond both ends it goes on as between the last two."""
    i = int(np.clip(np.floor(x), 0, len(STEPS) - 2)); return np.clip(STEPS[i] + (STEPS[i + 1] - STEPS[i]) * (x - i), 0, 250)


def field(rng, long, wide, turn):
    """Smooth noise that goes on over the sheet's edges, drawn out along the crystal's grain (turn: px across for each px up)."""
    n = np.zeros((S, S)); y, x = np.mgrid[0:S, 0:S].astype(float)
    for _ in range(70):
        cx, cy, a = rng.random() * S, rng.random() * S, rng.choice((-1, 1)); dy = (y - cy + S / 2) % S - S / 2; dx = (x - cx - turn * dy + S / 2) % S - S / 2; n += a * np.exp(-(dx / wide) ** 2 - (dy / long) ** 2)
    return n / n.std()


def pattern():
    rng = np.random.default_rng(29); v = field(rng, 11, 4.6, -.5) * .8 + field(rng, 6, 3.0, -.5) * .35; t = np.full((S, S), 2)
    t[v > .55] = 3; t[v > 1.45] = 4; t[v < -.6] = 1; t[v < -1.55] = 0
    for cx, cy, n in ((9, 6, 7), (41, 15, 9), (24, 30, 6), (57, 39, 8), (13, 47, 9), (37, 55, 6)):              # a few fine edges along the grain, two across for each step
        for k in range(n):
            for d, tone in ((0, 4), (1, 4), (2, 1)): t[(cy + k) % S, (cx - k // 2 + d) % S] = tone if 0 < k < n - 1 else 3 if d < 2 else 2
    for _ in range(3):                                                                                       # no single texels: each takes the tone of its neighbours if none of them shares its own
        near = np.stack([np.roll(t, s, a) for s, a in ((1, 0), (-1, 0), (1, 1), (-1, 1))]); alone = (near != t).all(0); t[alone] = np.sort(near, 0)[1][alone]
    return t


def sheets():
    t = pattern(); return [np.dstack([np.array([colour(k + d) for d in TONES])[t], np.full((S, S), 255.0)]).round().astype(np.uint8) for k in range(6)]


def files():
    """Every file of the six blocks: path -> bytes."""
    a, out = 'src/main/resources/assets/mcslime/', {}
    js = lambda d: (json.dumps(d, indent=1) + '\n').encode()
    for k, im in enumerate(sheets(), 1):
        n = f'labyrinth_crystal_rock_{k}'; tex = {s: f'mcslime:block/{n}_ctm' for s in ('side', 'top', 'bottom')}; b = io.BytesIO(); Image.fromarray(im).save(b, 'PNG', optimize=True)
        out[f'{a}textures/block/{n}_ctm.png'] = b.getvalue()
        out[f'{a}blockstates/{n}.json'] = js({'variants': {'': {'type': 'mcslime:position_tiled', 'size': 4, 'template': 'mcslime:block/ctm/cube4', 'maps': [tex]}}})
        out[f'{a}models/block/{n}.json'] = js({'parent': 'mcslime:block/ctm/cube4_5', 'textures': tex})           # in the hand: one tile of the sheet
        out[f'{a}items/{n}.json'] = js({'model': {'type': 'minecraft:model', 'model': f'mcslime:block/{n}'}})
    return out


def same(path, data):
    if not os.path.exists(path): return False
    if path.endswith('.png'): return np.array_equal(np.array(Image.open(path).convert('RGBA')), np.array(Image.open(io.BytesIO(data)).convert('RGBA')))
    return open(path, 'rb').read().replace(b'\r\n', b'\n') == data


if __name__ == '__main__':
    todo = [p for p, d in files().items() if not same(p, d)]
    if '--check' not in sys.argv:
        for p, d in files().items():
            if p in todo: open(p, 'wb').write(d)
    print(len(files()), 'files,', len(todo), 'not up to date' if '--check' in sys.argv else 'written')
