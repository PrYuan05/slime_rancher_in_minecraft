"""The unstable wall without its film: the quiet violet that its blocks wear in the chunk, and the block as an item.

In the world a wall is one sheet of film as large as its doorway (client/render/UnstableFilm.java, shaders/core/unstable_film.fsh; the user chose the
look from sheet 48 on 2026-12-24). It lies on the blocks' own model, which this file writes: opaque, as bright on every side, in the film's two quiet
tones, so a wall can be seen where the film cannot be drawn. The item has no wall to be the middle of: its patch runs over the block's edges, and
its middle is the corner that points at you in the inventory.

1 thing: a wall that Prisma's disruption has made, light turned into a skin; nothing of masonry.   2 surface: it glows by itself, soft, no sharp lights.
3 in the world: oil on water, a soap film.   4 vanilla: end_portal and nether_portal, bright on all sides alike and quiet from afar.

  python -I docs/art_spec_v7/labyrinth/paint_unstable_wall.py [--check]
"""
import json, math, sys
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
OUT = ROOT / 'src/main/resources/assets/mcslime'
BASE, DEEP = (86, 84, 140), (76, 74, 128)                                       # the film's own two, unstable_film.fsh
RIM = [tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) for h in '8a7486 a87f8e bd72b0 a860d2 7f62e0 5f78ea 62a0f0'.split()]   # the first of its three ramps, from the patch's edge inwards


def lattice(x, y, seed):
    h = (x.astype(np.int64) * 374761393 + y.astype(np.int64) * 668265263 + seed * 1442695041) & 0xffffffff
    h = ((h ^ (h >> 13)) * 1274126177) & 0xffffffff
    return ((h ^ (h >> 16)) & 0xffff) / 65535.0


def noise(x, y, seed, turn=None):
    """Smooth noise as in the shader; with {turn} it repeats after that many steps."""
    i, j = np.floor(x), np.floor(y); f, g = x - i, y - j; f, g = f * f * (3 - 2 * f), g * g * (3 - 2 * g)
    at = lambda a, b: lattice(*((a % turn, b % turn) if turn else (a, b)), seed)
    return (at(i, j) * (1 - f) + at(i + 1, j) * f) * (1 - g) + (at(i, j + 1) * (1 - f) + at(i + 1, j + 1) * f) * g


def quiet():
    """A tile of the film where nothing happens: two tones in large soft shapes and one between them, without a seam."""
    y, x = np.mgrid[0:16, 0:16] + .5
    v = noise(x / 8, y / 8, 46, 2) * .5 + noise(x / 4, y / 4, 47, 4) * .5
    a, b = np.array(DEEP, float), np.array(BASE, float); step = np.digitize(v, np.quantile(v, (.38, .62)))
    return np.stack([a, (a + b) / 2, b])[step].round().astype(np.uint8)


def film(u, w, t):
    """The shader's patch for a wall of one block, {u}, {w} from its middle."""
    k = 5.8; wx = (noise(u * .42 * k + 4, w * .42 * k + t * .08, 41) - .5) * 1.7; wy = (noise(u * .42 * k + 9, w * .42 * k - t * .07, 42) - .5) * 1.7
    f = noise(u * .62 * k + wx + 20, w * .62 * k + wy + t * .07, 43) * .64 + noise(u * 1.35 * k + wy + 3, w * 1.35 * k - wx - t * .05, 44) * .36
    r = np.hypot(u, w) / .5 / 1.25; v = (f - .375 - .34 * np.clip(r - .22, 0, 2) ** 1.6) / .42; ring = np.floor(np.clip(v, 0, .999) * 7).astype(int)
    ramp = np.array(RIM, float); under = np.where((noise((u + .5) * .8 + 3, (w + .5) * .55 - t * .03, 46) > .55)[..., None], np.array(BASE, float), np.array(DEEP, float))
    a = np.where(v > 0, np.array([.38, .58, .70, .78, .83, .86, .88])[ring], 0)[..., None]; near = np.where((v <= 0) & (v > -.16), .16, 0)[..., None]
    return (under * (1 - a - near) + ramp[ring] * a + ramp[1] * near).round().astype(np.uint8)


MOMENT = 0.0                                                                     # of the film's flow, the one that reads best in a slot
# a face's texels, from its picture's top left: its place in the block (0..16) from the column and row
FACES = {'north': lambda c, r: (16 - c, 16 - r, 0 * c), 'east': lambda c, r: (0 * c + 16, 16 - r, 16 - c), 'south': lambda c, r: (c, 16 - r, 0 * c + 16),
         'west': lambda c, r: (0 * c, 16 - r, c), 'up': lambda c, r: (c, 0 * c + 16, r), 'down': lambda c, r: (c, 0 * c, 16 - r)}


def item(t):
    """All six sides on one sheet, 4 x 2 of 16: the patch as it lies on the block seen along its diagonal through the corner east, up, north."""
    im = np.zeros((64, 64, 4), np.uint8); uv = {}
    for i, (side, at) in enumerate(FACES.items()):
        r, c = np.mgrid[0:16, 0:16] + .5; x, y, z = (np.asarray(p) / 16 - .5 for p in at(c, r)); a, b = i % 4 * 16, i // 4 * 16
        u, w = (-x - z) / math.sqrt(2), y * math.cos(math.radians(30)) + (z - x) / math.sqrt(2) * math.sin(math.radians(30))
        im[b:b + 16, a:a + 16, :3] = film(u / 1.35, w / 1.35, t); im[b:b + 16, a:a + 16, 3] = 255; uv[side] = [a / 4, b / 4, a / 4 + 4, b / 4 + 4]
    return im, uv


def cube(texture, uv, cull):
    side = lambda s: {**({'uv': uv[s]} if uv else {}), 'texture': '#film', **({'cullface': s} if cull else {})}
    return {'parent': 'minecraft:block/block', 'textures': {'film': texture, 'particle': 'mcslime:block/unstable_wall'},
            'elements': [{'from': [0, 0, 0], 'to': [16, 16, 16], 'light_emission': 15, 'shade_direction_override': 'up', 'faces': {s: side(s) for s in FACES}}]}


def main():
    sheet, uv = item(MOMENT)
    files = {'textures/block/unstable_wall.png': quiet(), 'textures/block/unstable_wall_item.png': sheet,
             'models/block/unstable_wall.json': cube('mcslime:block/unstable_wall', None, True), 'models/item/unstable_wall.json': cube('mcslime:block/unstable_wall_item', uv, False)}
    off = 0
    for name, what in files.items():
        path = OUT / name
        if isinstance(what, dict):
            text = json.dumps(what, indent=2) + '\n'; same = path.exists() and path.read_text(encoding='utf-8') == text
            if not same and '--check' not in sys.argv: path.parent.mkdir(parents=True, exist_ok=True); path.write_text(text, encoding='utf-8', newline='\n')
        else:
            same = path.exists() and np.array_equal(np.asarray(Image.open(path).convert('RGBA' if what.shape[2] == 4 else 'RGB')), what)
            if not same and '--check' not in sys.argv: Image.fromarray(what).save(path, optimize=True)
        off += not same
    print(f'{len(files)} files, {off} ' + ('not up to date' if '--check' in sys.argv else 'written')); return '--check' in sys.argv and off > 0


if __name__ == '__main__': sys.exit(main())
