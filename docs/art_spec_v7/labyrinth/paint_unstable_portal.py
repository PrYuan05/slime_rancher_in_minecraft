"""The unstable portal's ball of golden light (block unstable_portal, SR2's temporary Stabilizing Gate).

Step 0:
  what      the golden ring that opens for a minute during a Prisma event: an unstable plort thrown through it comes out stable
  made of   light: a soft ball, bright at its rim and clear in the middle, so that from every side it is a ring. Its rim is never
            quite still; a few sparks stand round it
  like      a soap bubble with the sun behind it, a ring of candle light
  vanilla   glow_squid_ink and the item glint for how light is drawn in few steps; nothing in vanilla is a ring of light
  frames    the user's recording play5: the fixed gate's golden light (the temporary one was not recorded; Gigi calls it a golden
            ring of energy). The look is the user's choice of 2026-12-23: sheet 48, picture 1

Drawn by UnstablePortalRenderer, 16 px a block:
  textures/effect/golden_ball.png   12 columns of 42 px: 64 moments of the ball (3 ticks each, the last goes over into the first),
                                    then the spark at four sizes and the crumb at two
  textures/effect/golden_halo.png   the light round it, added to what is behind
  textures/item/unstable_portal.png and the block's and the item's models
Usage: python -I docs/art_spec_v7/labyrinth/paint_unstable_portal.py [--check]
"""
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from sky_kit import save  # noqa: E402

WIDE = 2.3                                                    # the ball's diameter in blocks
CELL, COLUMNS, MOMENTS, ROUND = 42, 12, 64, 9.6               # px, frames in a row, frames, seconds until it begins again
GOLD = np.array([[196, 124, 16], [234, 156, 18], [251, 186, 28], [255, 208, 54], [255, 228, 124], [255, 244, 192]], float)
GLOW, SPARK, CRUMB = (255, 190, 80), (255, 236, 160), (255, 226, 140)
TURN = 2 * np.pi / ROUND
STARS = ({(0, 0): 1}, {(0, 0): 1, (1, 0): .6}, {(0, 0): 1, (1, 0): .8, (2, 0): .45}, {(0, 0): 1, (1, 0): .9, (2, 0): .7, (3, 0): .35, (1, 1): .3})


def lattice(ix, iy, seed):
    h = (ix.astype(np.int64) * 374761393 + iy.astype(np.int64) * 668265263 + seed * 1442695041) & 0xffffffff
    h = ((h ^ (h >> 13)) * 1274126177) & 0xffffffff
    return ((h ^ (h >> 16)) & 0xffff) / 65535.0


def noise(x, y, seed):
    """Soft noise that is the same again 4 further along y, so what drifts by 4 comes round."""
    ix, iy = np.floor(x).astype(np.int64), np.floor(y).astype(np.int64)
    fx, fy = x - ix, y - iy
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    a, b, c, d = (lattice(ix + i, (iy + j) % 4, seed) for j in (0, 1) for i in (0, 1))
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy


def places(n):
    """The middles of n x n px, in blocks from the picture's middle, y up."""
    k = (np.arange(n) + .5 - n / 2) / 16
    return np.meshgrid(k, -k)


def ball(n, t, wide=WIDE, sway=.045):
    x, y = places(n)
    a, drift = np.arctan2(y, x), 4 * t / ROUND
    r = np.hypot(x, y) / (wide / 2) / (1 + sway * (np.sin(a * 3 + 3 * TURN * t) + .7 * np.sin(a * 5 - 2 * TURN * t)))
    v = noise(x * 1.5 + 9, y * 1.5 - drift, 31) * .6 + noise(x * 3.1, y * 3.1 + drift, 32) * .4
    k = np.clip((r - .40 - .20 * (v - .5)) / .36, 0, 1)       # 0 in the clear middle, 1 from where the ring is full
    tone = np.clip(.16 + k * .52 + (v - .5) * .34, 0, .999)
    colour = GOLD[np.floor(tone * len(GOLD)).astype(int)]
    alpha = 20 + 212 * np.floor(k ** 1.15 * 6) / 6
    rim = (r >= .93) & (r < 1)
    colour, alpha = np.where(rim[..., None], GOLD[5], colour), np.where(rim, 246, np.where(r < 1, alpha, 0))
    return np.concatenate([np.where(alpha[..., None] > 0, colour, 0), alpha[..., None]], -1).round().astype(np.uint8)


def halo(n):
    """Half as light and twice as thick as it is to look, since the game leaves out what is thinner than a tenth."""
    x, y = places(n)
    r = np.hypot(x, y) / (WIDE / 2)
    k = np.where(r > .9, np.clip(1 - (r - .9) / .55, 0, 1), .35)
    alpha = np.floor(k ** 1.6 * 7) / 7 * 240
    return np.concatenate([np.where(alpha[..., None] > 0, np.array(GLOW) / 2, 0), alpha[..., None]], -1).round().astype(np.uint8)


def star(size):
    out = np.zeros((CELL, CELL, 4), np.uint8)
    for (i, j), a in STARS[size].items():
        for x, y in {(s * p, r * q) for s in (1, -1) for r in (1, -1) for p, q in ((i, j), (j, i))}:
            out[CELL // 2 + y, CELL // 2 + x] = (*((255, 250, 226) if a == 1 else SPARK), round(a * 255))
    return out


def crumb(size):
    out = np.zeros((CELL, CELL, 4), np.uint8)
    out[CELL // 2:CELL // 2 + size, CELL // 2:CELL // 2 + size] = (*CRUMB, 240)
    return out


def files():
    cells = [ball(CELL, ROUND * i / MOMENTS) for i in range(MOMENTS)] + [star(i) for i in range(4)] + [crumb(1), crumb(2)]
    sheet = np.zeros((256, 512, 4), np.uint8)
    for i, c in enumerate(cells):
        x, y = i % COLUMNS * CELL, i // COLUMNS * CELL
        sheet[y:y + CELL, x:x + CELL] = c
    return {
        'textures/effect/golden_ball.png': sheet,
        'textures/effect/golden_halo.png': halo(64),
        'textures/item/unstable_portal.png': ball(32, 0.0, 1.92, .012),
        'models/block/unstable_portal.json': {'textures': {'particle': 'minecraft:block/gold_block'}},
        'models/item/unstable_portal.json': {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'mcslime:item/unstable_portal'}},
        'items/unstable_portal.json': {'model': {'type': 'minecraft:model', 'model': 'mcslime:item/unstable_portal'}}}


if __name__ == '__main__':
    moments = np.array([ball(CELL, ROUND * i / MOMENTS).astype(int) for i in range(MOMENTS)])
    change = np.abs(moments - np.roll(moments, 1, 0)).max(-1)
    assert not moments[:, [0, -1]].any() and not moments[:, :, [0, -1]].any(), 'the ball is cut off'
    print(f'from one moment to the next {(change > 0).mean((1, 2)).min():.1%} to {(change > 0).mean((1, 2)).max():.1%} of the px change, '
          f'from the last to the first {(change[0] > 0).mean():.1%}')
    if save(files()) and '--check' in sys.argv:
        raise SystemExit(1)
