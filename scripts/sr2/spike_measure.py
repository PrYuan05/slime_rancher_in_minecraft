"""SR2's hanging ice as upright spikes: every shell of a mesh, cut level by level, gives a middle and a radius for each block of height.

spike_measure.py <tri.npz> <parts.txt> <regular expression> <out.json>     out: [{"name", "at": [x, z], "y": lowest block, "r": [radius of each block, from below]}]
"""
import json
import re
import sys

import numpy as np
from scipy.sparse import coo_matrix
from scipy.sparse.csgraph import connected_components

def loops(f, y):
    """the closed lines in which a level cuts the triangles f, as (middle, radius)"""
    a, b = [], []
    for t in f[(f[:, :, 1].min(1) < y) & (f[:, :, 1].max(1) >= y)]:
        c = [p + (q - p) * (y - p[1]) / (q[1] - p[1]) for p, q in ((t[0], t[1]), (t[1], t[2]), (t[2], t[0])) if (p[1] < y) != (q[1] < y)]
        if len(c) == 2:
            a.append(c[0])
            b.append(c[1])
    if not a:
        return []
    V, inv = np.unique(np.r_[a, b][:, ::2].round(2), axis=0, return_inverse=True)
    inv = inv.reshape(2, -1)
    n, own = connected_components(coo_matrix((np.ones(inv.shape[1]), (inv[0], inv[1])), shape=(len(V),) * 2), directed=False)
    r = []
    for k in range(n):
        q = V[own == k]
        w = np.ptp(q, 0)
        if min(w) > .1:
            r.append((q.min(0) + w / 2, (w[0] * w[1]) ** .5 / 2))
    return r


z = np.load(sys.argv[1])
T, P = z['T'].astype(float), z['P']
out = []
for i, name in enumerate(open(sys.argv[2], encoding='utf8').read().split('\n')):
    if not name or not re.search(sys.argv[3], name):
        continue
    f = T[P == i]
    lo, hi = f.min((0, 1)), f.max((0, 1))
    low, high = (np.ptp(f[(f[:, :, 1] < lo[1] + .2 * (hi[1] - lo[1])).all(1)].reshape(-1, 3), 0), np.ptp(f[(f[:, :, 1] > hi[1] - .4 * (hi[1] - lo[1])).all(1)].reshape(-1, 3), 0))
    if max(low[0], low[2]) > max(high[0], high[2]):                                           # it stands on the ground
        continue
    open_ = []
    for y in range(int(np.floor(lo[1] + .3)), int(np.ceil(hi[1]))):
        here = loops(f, max(y + .5, lo[1] + .1))
        nxt = []
        for c, r in sorted(here, key=lambda q: -q[1]):
            under = [s for s in open_ if np.linalg.norm(s['c'] - c) < max(r, .35)]
            if under:                                                                        # the others grew into this one: they end here
                s = max(under, key=lambda s: len(s['r']))
                open_ = [q for q in open_ if not any(q is u for u in under)]
            else:
                s = {'name': name.split('/')[-1].split(' ')[0], 'y': y, 'r': [], 'all': []}
                out.append(s)
            s['c'] = c
            s['all'].append(c)
            s['r'].append(round(r, 2))
            nxt.append(s)
        open_ = nxt
out = [{'name': s['name'], 'at': [round(float(v), 2) for v in np.mean(s['all'][:4], 0)], 'y': s['y'], 'r': s['r']} for s in out if len(s['r']) > 1]
json.dump(out, open(sys.argv[4], 'w', encoding='utf8'), indent=0)
print(len(out), 'spikes', sum(len(s['r']) for s in out), 'blocks of height')
