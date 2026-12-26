"""SR2's reef trees as lines with a thickness: the vertices of a tube, sorted by how far along the mesh they lie from its foot, give its middle line.

reef_measure.py <tri.npz> <parts.txt> <regular expression> <out.json>      out: [{"name", "lines": [[[x, y, z, r], ...], ...]}, ...]
"""
import json
import re
import sys

import numpy as np
from scipy.sparse import coo_matrix
from scipy.sparse.csgraph import connected_components, dijkstra

z = np.load(sys.argv[1])
T, P = z['T'].astype(float), z['P']
out = []
for i, name in enumerate(open(sys.argv[2], encoding='utf8').read().split('\n')):
    if not name or not re.search(sys.argv[3], name):
        continue
    t = T[P == i]
    V, inv = np.unique(t.reshape(-1, 3).round(3), axis=0, return_inverse=True)
    F = inv.reshape(-1, 3)
    E = np.r_[F[:, :2], F[:, 1:], F[:, ::2]]
    w = np.linalg.norm(V[E[:, 0]] - V[E[:, 1]], axis=1) + 1e-6
    A = coo_matrix((w, (E[:, 0], E[:, 1])), shape=(len(V),) * 2).tocsr()
    n, shell = connected_components(A, directed=False)
    size = np.ptp(V, 0).max()
    step = max(.45, size / 22)
    nodes, lines = [], []                                                                    # nodes of all the shells done so far
    for k in sorted(range(n), key=lambda k: V[shell == k][:, 1].min()):
        ids = np.flatnonzero(shell == k)
        if len(ids) < 8:
            continue
        if nodes:
            d = np.linalg.norm(V[ids, None] - np.array(nodes)[None, :, :3], axis=2)
            root = ids[d.min(1).argmin()]
        else:
            root = ids[V[ids, 1].argmin()]
        far = dijkstra(A, directed=False, indices=root)
        level = np.where(np.isfinite(far), np.floor(far / step), -1).astype(int)
        made, prev = {}, {}
        for lv in range(level[ids].max() + 1):
            m = ids[level[ids] == lv]
            if not len(m):
                continue
            sub = A[m][:, m]
            _, c = connected_components(sub, directed=False)
            for j in range(c.max() + 1):
                g = m[c == j]
                if len(g) < 3:
                    continue
                q = V[g].mean(0)
                r = np.linalg.norm(V[g] - q, axis=1)
                back = [prev[a] for a in np.unique(A[g].indices) if level[a] == lv - 1 and a in prev]
                key = (lv, j)
                made[key] = (np.r_[q, np.median(r)], max(set(back), key=back.count) if back else None)
                prev.update({a: key for a in g})
        kids = {}
        for key, (q, b) in made.items():
            kids.setdefault(b, []).append(key)
        starts = [(b, key) for b, ks in kids.items() if b is None or len(ks) > 1 for key in ks]
        for b, key in starts:
            line = [made[b][0]] if b is not None else []
            if b is None and nodes:
                q = np.array(nodes)
                j = np.linalg.norm(q[:, :3] - made[key][0][:3], axis=1).argmin()
                if np.linalg.norm(q[j, :3] - made[key][0][:3]) < 2 * step + q[j, 3]:
                    line = [np.r_[q[j, :3], made[key][0][3]]]
            while True:
                line.append(made[key][0])
                n2 = kids.get(key, [])
                if len(n2) != 1:
                    break
                key = n2[0]
            if len(line) > 1:
                lines.append(line)
        nodes += [q for q, _ in made.values()]
    long = [l for l in lines if sum(np.linalg.norm(a[:3] - b[:3]) for a, b in zip(l, l[1:])) > step * .8]
    out.append({'name': name.split(' | ')[0], 'lines': [[[round(float(v), 3) for v in q] for q in l] for l in long]})
    print(name.split(' | ')[0][-46:], 'size %.1f' % size, 'shells', n, 'lines', len(long), 'points', sum(map(len, long)), 'r %.2f..%.2f' % (min(q[3] for l in long for q in l), max(q[3] for l in long for q in l)))
json.dump(out, open(sys.argv[4], 'w', encoding='utf8'))
