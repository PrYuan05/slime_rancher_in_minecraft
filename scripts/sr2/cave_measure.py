"""A cave of SR2's as cells: what of it is air is what one sees from the places one can stand in it, all behind the first surface is solid. So a gap between two
of SR2's rocks that nobody can look through is closed, and the cave has no holes but its true ones.

cave_measure.py <plan.json> <out.npz>
plan: {"meshes": [[tri.npz, parts.txt], ...], "solid": what counts (regular expression over "path | material"), "not": what does not, "box": [x0, x1, y0, y1, z0, z1],
       "eyes": [[x, y, z], ...], "plugs": [[axis, where, x0, x1, y0, y1, z0, z1], ...], "within": the box later eyes are taken from, "cut": boxes that stay solid, "thick": how deep the walls are,
       "kinds": [regular expression, ...] numbered in turn}
out: cells [x, y, z, kind, looks up]
"""
import json
import re
import sys

import numpy as np

plan = json.load(open(sys.argv[1], encoding='utf8'))
STEP = 2                                                                                     # half cells
rng = np.random.default_rng(16)
lo, hi = np.array(plan['box'][::2]), np.array(plan['box'][1::2])
shape = (hi - lo) * STEP
hit = np.zeros(shape, np.uint8)                                                              # kind + 1 of what passes through the half cell
steep = np.ones(shape, np.float32)
for tri, parts in plan['meshes']:
    z = np.load(tri)
    T, P = z['T'].astype(float), z['P']
    for i, n in enumerate(open(parts, encoding='utf8').read().split('\n')):
        if not n or not re.search(plan['solid'], n) or re.search(plan['not'], n):
            continue
        t = T[P == i]
        t = t[(t.max(1) > lo).all(1) & (t.min(1) < hi).all(1)]
        if not len(t):
            continue
        k = next(k for k, r in enumerate(plan['kinds']) if re.search(r, n))
        a, u, v = t[:, 0], t[:, 1] - t[:, 0], t[:, 2] - t[:, 0]
        cross = np.cross(u, v)
        up = np.abs(cross[:, 1]) / np.maximum(1e-9, np.linalg.norm(cross, axis=1))
        many = np.ceil(np.maximum(np.linalg.norm(u, axis=1), np.linalg.norm(v, axis=1)) / .2).astype(int) + 1
        for m in np.unique(many):
            s = many == m
            g = np.stack(np.meshgrid(np.arange(m + 1), np.arange(m + 1), indexing='ij'), -1).reshape(-1, 2) / m
            g = g[g.sum(1) <= 1 + 1e-9]
            q = (a[s, None] + u[s, None] * g[None, :, :1] + v[s, None] * g[None, :, 1:]).reshape(-1, 3)
            w = np.repeat(up[s], len(g))
            c = np.floor((q - lo) * STEP).astype(int)
            ok = ((c >= 0) & (c < shape)).all(1)
            hit[tuple(c[ok].T)] = k + 1
            steep[tuple(c[ok].T)] = w[ok]
for ax, at, *b in plan['plugs']:
    b0, b1 = ((np.array(b[::2]) - lo) * STEP).astype(int), ((np.array(b[1::2]) - lo) * STEP).astype(int)
    b0[ax], b1[ax] = int((at - lo[ax]) * STEP), int((at - lo[ax]) * STEP) + 1
    hit[tuple(slice(max(0, i), max(0, j)) for i, j in zip(b0, b1))] |= 128
air, edge = np.zeros(shape, bool), np.zeros(shape, bool)


def look(eyes, rays, far=80):
    global gone
    for e in eyes:
        d = rng.normal(size=(rays, 3))
        d /= np.linalg.norm(d, axis=1)[:, None]
        p = (np.array(e) - lo) * STEP + d * 0
        live = np.arange(rays)
        for s in range(int(far * STEP / .45)):
            q = p[live] + d[live] * s * .45
            c = np.floor(q).astype(int)
            ok = ((c >= 0) & (c < shape)).all(1)
            live, c = live[ok], c[ok]
            if not len(live):
                break
            h = hit[tuple(c.T)] > 0
            edge[tuple(c[h].T)] = True
            air[tuple(c[~h].T)] = True
            live = live[~h]


look(plan['eyes'], 60000)
w0, w1 = ((np.array(plan['within'][::2]) - lo) * STEP).astype(int), ((np.array(plan['within'][1::2]) - lo) * STEP).astype(int)
for turn in range(2):
    a = air.copy()
    for ax in range(3):                                                                      # not the ones close to a wall
        a &= np.roll(air, 1, ax) & np.roll(air, -1, ax)
    m = np.zeros(shape, bool)
    m[tuple(slice(i, j) for i, j in zip(w0, w1))] = True
    c = np.argwhere(a & m)
    print('turn', turn, 'air', int(air.sum()), 'places to look from', len(c))
    look(c[rng.choice(len(c), 260, replace=False)] / STEP + lo + .25, 12000)
full = shape // STEP
sum8 = lambda A: A.reshape(full[0], STEP, full[1], STEP, full[2], STEP).sum((1, 3, 5))
free = sum8(air) >= 4
for b in plan['cut']:                                                                        # what one sees through a crack, or through a door that ends there
    free[tuple(slice(max(0, i - l), max(0, j - l)) for i, j, l in zip(b[::2], b[1::2], lo))] = False
from scipy import ndimage

free = ndimage.binary_opening(np.pad(free, 1, 'edge'), np.ones((2, 2, 2)))[1:-1, 1:-1, 1:-1] & free
lab, n = ndimage.label(free)
free = lab == lab[tuple(np.floor(np.array(plan['eyes'][0]) - lo).astype(int))]
print('cells of air', int(free.sum()), 'at the edge of the box', [int(np.take(free, i, a).sum()) for a in range(3) for i in (0, -1)])
near = free.copy()
for _ in range(plan['thick']):
    n = near.copy()
    for ax in range(3):
        for s in (1, -1):
            r = np.roll(near, s, ax)
            r[tuple(slice(None) if a != ax else (0 if s > 0 else -1) for a in range(3))] = False
            n |= r
    near = n
wall = near & ~free
seen = edge & (hit < 128)
_, at = ndimage.distance_transform_edt(~seen, return_indices=True)
C = np.argwhere(wall)
mid = C * STEP + STEP // 2
src = at[(slice(None), *mid.T)]
out = np.c_[C + lo, hit[tuple(src)] - 1, (steep[tuple(src)] > .75)]
np.savez_compressed(sys.argv[2], cells=out.astype(np.int16), free=free, lo=lo)
print('cells of wall', len(out), 'kinds', np.bincount(out[:, 3]))
