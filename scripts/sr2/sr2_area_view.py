"""Perspective views of an SR2 area model (sr2_area_model.py's <area>_grid.npz), to set beside SR2 footage.

Each pixel's ray is marched through the voxel grid in half-block steps; the face it enters is shaded by its normal
(sun from the south-west, up), coloured by the voxel's class, and faded with distance.
Run: python -I sr2_area_view.py <grid.npz> <out.png> <eye x,y,z> <look-at x,y,z> [fov degrees] [width] [height]
Coordinates are the mod's (blocks).
"""
import sys
import numpy as np
from PIL import Image

npz, out = sys.argv[1], sys.argv[2]
eye = np.array([float(t) for t in sys.argv[3].split(',')])
at = np.array([float(t) for t in sys.argv[4].split(',')])
fov = float(sys.argv[5]) if len(sys.argv) > 5 else 70
W = int(sys.argv[6]) if len(sys.argv) > 6 else 640
H_ = int(sys.argv[7]) if len(sys.argv) > 7 else 400
d = np.load(npz)
grid, origin = d['grid'], d['origin']
NX, NY, NZ = grid.shape
COL = np.array([[0, 0, 0], [138, 132, 124], [206, 200, 186], [222, 204, 150], [184, 140, 84], [80, 140, 200],
                [240, 110, 40], [128, 172, 104],
                # v4 classes: grass, hill, darkrock, lightrock, gold, steel, bronze, glass, coursed, ashlar, crack, soil, sand
                [96, 168, 124], [112, 160, 92], [104, 98, 116], [172, 170, 162], [232, 192, 70], [150, 160, 172],
                [180, 120, 70], [176, 212, 232], [212, 198, 172], [222, 208, 188], [182, 172, 160], [122, 92, 62],
                [222, 202, 152]], float)
fwd = at - eye
fwd /= np.linalg.norm(fwd)
right = np.cross(fwd, [0, 1, 0])
right /= np.linalg.norm(right)
up = np.cross(right, fwd)
t = np.tan(np.radians(fov) / 2)
u, v = np.meshgrid((np.arange(W) + 0.5) / W * 2 - 1, 1 - (np.arange(H_) + 0.5) / H_ * 2)
dirs = fwd[None, None, :] + u[..., None] * t * right + v[..., None] * t * (H_ / W) * up
dirs = (dirs / np.linalg.norm(dirs, axis=2, keepdims=True)).reshape(-1, 3)
n = len(dirs)
hit = np.zeros(n, np.uint8)
dist = np.full(n, np.inf)
normal = np.zeros((n, 3))
alive = np.arange(n)
prev = np.floor(eye - origin).astype(int)[None, :].repeat(n, 0)
step = 0.5
for k in range(1, 1400):
    if not len(alive):
        break
    p = eye[None, :] + dirs[alive] * (k * step) - origin
    idx = np.floor(p).astype(int)
    inb = (idx[:, 0] >= 0) & (idx[:, 0] < NX) & (idx[:, 1] >= 0) & (idx[:, 1] < NY) & (idx[:, 2] >= 0) & (idx[:, 2] < NZ)
    c = np.zeros(len(alive), np.uint8)
    c[inb] = grid[idx[inb, 0], idx[inb, 1], idx[inb, 2]]
    h = c > 0
    if h.any():
        a = alive[h]
        hit[a] = c[h]
        dist[a] = k * step
        dif = idx[h] - prev[alive[h]]
        ax = np.argmax(np.abs(dif), axis=1)
        nr = np.zeros((h.sum(), 3))
        nr[np.arange(h.sum()), ax] = -np.sign(dif[np.arange(h.sum()), ax])
        normal[a] = nr
    prev[alive] = idx
    alive = alive[~h]
sun = np.array([-0.45, 0.8, 0.4])
sun /= np.linalg.norm(sun)
shade = 0.55 + 0.45 * np.clip(normal @ sun, 0, 1)
shade[normal[:, 1] < -0.5] = 0.42
rgb = COL[hit] * shade[:, None]
sky = np.array([196, 222, 240], float)
fog = np.clip(dist / 260, 0, 0.75)[:, None]
rgb = np.where(hit[:, None] > 0, rgb * (1 - fog) + sky * fog, sky)
Image.fromarray(rgb.reshape(H_, W, 3).astype(np.uint8)).save(out)
print(out, 'hit fraction', round(float((hit > 0).mean()), 3))
