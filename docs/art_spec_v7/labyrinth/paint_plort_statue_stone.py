"""Plort statue stone (textures/entity/plort_statue_stone.png), 64 x 64, tiles both ways, 16 texel to a block.

Matte carved ruin stone, warm grey going cool in its hollows, laid in small pixel clusters (vanilla stone's density,
smooth stone's calm); PlortStatueRenderer tints it per slime. Run from the repo root: python -I <this file>
"""
import os
import numpy as np
from PIL import Image

N = 64
RAMP = [(136, 126, 139), (152, 143, 152), (164, 155, 161), (173, 164, 167), (181, 173, 174), (190, 182, 180), (202, 194, 188)]
rng = np.random.default_rng(226)


def noise(cx, cy):
    """Smooth value noise with cx by cy cells over the tile, wrapping round."""
    g = rng.random((cy, cx))
    x, y = np.meshgrid((np.arange(N) + 0.5) * cx / N, (np.arange(N) + 0.5) * cy / N)
    i, j = np.floor(x).astype(int), np.floor(y).astype(int)
    u, v = x - i, y - j
    u, v = u * u * (3 - 2 * u), v * v * (3 - 2 * v)
    at = lambda a, b: g[b % cy, a % cx]
    return (at(i, j) * (1 - u) + at(i + 1, j) * u) * (1 - v) + (at(i, j + 1) * (1 - u) + at(i + 1, j + 1) * u) * v


# broad worn patches, then clusters a little longer than tall
h = 0.50 * noise(4, 5) + 0.30 * noise(9, 14) + 0.34 * noise(20, 30)
h = (np.argsort(np.argsort(h.ravel())) / (N * N - 1)).reshape(N, N)          # even spread, so each step gets its share
idx = np.digitize(h, [0.05, 0.17, 0.36, 0.63, 0.85, 0.97])
# a few hairline chips: a dark run with a lit edge under it
for _ in range(9):
    x, y, n = rng.integers(N), rng.integers(N), rng.integers(3, 7)
    for k in range(n):
        idx[y % N, x % N] = 0 if 0 < k < n - 1 else 1
        idx[(y + 1) % N, x % N] = max(idx[(y + 1) % N, x % N], 5)
        x += 1
        y += rng.integers(-1, 2) if k % 2 else 0
# no lone pixels: one that matches none of its four neighbours takes the middle of them
for _ in range(3):
    nb = np.stack([np.roll(idx, s, a) for a in (0, 1) for s in (1, -1)])
    idx = np.where((nb == idx).any(0), idx, np.sort(nb, 0)[1])

out = "src/main/resources/assets/mcslime/textures/entity/plort_statue_stone.png"
os.makedirs(os.path.dirname(out), exist_ok=True)
Image.fromarray(np.array(RAMP, "u1")[idx]).save(out)
print(out, np.bincount(idx.ravel()) / N / N)
