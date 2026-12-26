"""What one sees of a room of SR2's from inside, a cell at a time: rays through the middle of each cell on to the walls, the ground and the roof.

cast_measure.py <tri.npz> <parts.txt> <plan.json> <out.json>
plan: {name: {"axis": 0..2, "sign": 1 | -1, "from": where the rays start, "u": [lo, hi], "v": [lo, hi], "far": how far they go, "skip": regular expression}}
out: {name: {"u,v": [where the ray hits, the name of what it hits]}}; u, v are the other two axes in the order x, y, z
"""
import json
import re
import sys

import numpy as np

z = np.load(sys.argv[1])
T, P = z['T'].astype(float), z['P'].reshape(len(z['T']), -1)[:, 0]
names = open(sys.argv[2], encoding='utf8').read().split('\n')
plan = json.load(open(sys.argv[3], encoding='utf8'))
out = {}
for name, p in plan.items():
    a, s = p['axis'], p['sign']
    b, c = [k for k in range(3) if k != a]
    skip = re.compile(p['skip'])
    ok = np.array([not skip.search(n) for n in names])
    lo, hi = T.min(1), T.max(1)
    far = p.get('far', 60)
    near, end = sorted((p['from'], p['from'] + s * far))
    keep = ok[P] & (hi[:, b] > p['u'][0]) & (lo[:, b] < p['u'][1] + 1) & (hi[:, c] > p['v'][0]) & (lo[:, c] < p['v'][1] + 1) & (hi[:, a] > near) & (lo[:, a] < end)
    t, q = T[keep], P[keep]
    best = {}
    for tri, who in zip(t, q):
        x, y, w = tri[:, b], tri[:, c], tri[:, a]
        d = (x[1] - x[0]) * (y[2] - y[0]) - (x[2] - x[0]) * (y[1] - y[0])
        if abs(d) < 1e-9:
            continue
        us = np.arange(max(p['u'][0], int(np.ceil(x.min() - .5))), min(p['u'][1], int(np.floor(x.max() - .5))) + 1)
        vs = np.arange(max(p['v'][0], int(np.ceil(y.min() - .5))), min(p['v'][1], int(np.floor(y.max() - .5))) + 1)
        if not len(us) or not len(vs):
            continue
        U, V = np.meshgrid(us + .5, vs + .5, indexing='ij')
        m = ((U - x[0]) * (y[2] - y[0]) - (x[2] - x[0]) * (V - y[0])) / d
        n = ((x[1] - x[0]) * (V - y[0]) - (U - x[0]) * (y[1] - y[0])) / d
        on = (m > -1e-6) & (n > -1e-6) & (m + n < 1 + 1e-6)
        h = w[0] + m * (w[1] - w[0]) + n * (w[2] - w[0])
        for i, j in zip(*np.nonzero(on & ((h - p['from']) * s > 0) & ((h - p['from']) * s < far))):
            k = (int(us[i]), int(vs[j]))
            if k not in best or (h[i, j] - best[k][0]) * s < 0:
                best[k] = (h[i, j], who)
    short = lambda n: re.sub(r'.*/(?=[^/]*/[^/]*$)', '', n)
    out[name] = {f'{u},{v}': [round(float(h), 2), names[w]] for (u, v), (h, w) in sorted(best.items())}
    print(name, len(best), 'of', (p['u'][1] - p['u'][0] + 1) * (p['v'][1] - p['v'][0] + 1))
who = sorted({v[1] for d in out.values() for v in d.values()})
at = {n: i for i, n in enumerate(who)}
json.dump({'who': who, **{k: {q: [h, at[n]] for q, (h, n) in d.items()} for k, d in out.items()}}, open(sys.argv[4], 'w', encoding='utf8', newline='\n'), ensure_ascii=False, separators=(',', ':'))
