"""The two arches of ice of Terrarium 16 as SR2 has them, in cross sections: the hood over the snow (caveWallCurved05) as the outline of its cut every so
many degrees, the ropes of ice that lie on it (caveWallCurved01, 02) as a middle line with an oval, the two thick rings of the way to the hallway
(caveDoor01) as an oval every so many degrees.

ice_measure.py <glacier tri.npz> <hallway tri.npz> <out.json>
"""
import json
import sys

import numpy as np
from scipy.sparse import coo_matrix
from scipy.sparse.csgraph import dijkstra

UP = np.array([0, 1., 0])


def tris(f, ids):
    z = np.load(f)
    return z['T'][np.isin(z['P'], ids)].astype(float)


def cut(T, c, ax, a):
    """where the half plane at the angle a round the axis ax through c cuts the triangles: (from the axis, along it)"""
    H = np.abs(np.cross(UP, ax))
    d, n = np.cos(a) * H + np.sin(a) * UP, -np.sin(a) * H + np.cos(a) * UP
    q = T - c
    s, r, w = q @ n, q @ d, q @ ax
    out = []
    for S, R, W in zip(s, r, w):
        p = []
        for i in range(3):
            j = (i + 1) % 3
            if (S[i] < 0) != (S[j] < 0):
                t = S[i] / (S[i] - S[j])
                p.append((R[i] + t * (R[j] - R[i]), W[i] + t * (W[j] - W[i])))
        if len(p) == 2 and p[0][0] > 0:
            out.append(p)
    return np.array(out)


def outline(seg, n):
    """a thin wavy section as its middle line, n points from the front to the back, and half its thickness there"""
    P = seg.reshape(-1, 2)
    m = P.mean(0)
    ax = np.linalg.svd(P - m, full_matrices=False)[2][0]
    ax = ax if ax[1] > 0 else -ax
    no = np.array([-ax[1], ax[0]])
    t, h = (P - m) @ ax, (P - m) @ no
    k = np.linspace(t.min(), t.max(), n + 1)
    mid = (k[1:] + k[:-1]) / 2
    lo, hi = [], []
    for a, b in zip(k, k[1:]):
        g = h[(t >= a - .1) & (t <= b + .1)]
        lo.append(g.min())
        hi.append(g.max())
    c = m + mid[:, None] * ax + ((np.array(lo) + hi) / 2)[:, None] * no
    return [[*q, th] for q, th in zip(c.round(3).tolist(), ((np.array(hi) - lo) / 2).round(3).tolist())]


def oval(P):
    """middle, long half axis (as a vector) and short one of points in a plane"""
    m = (P.max(0) + P.min(0)) / 2
    w = np.linalg.eigh(np.cov((P - P.mean(0)).T))[1]
    e = w[:, ::-1][:, :2].T
    r = [np.abs((P - m) @ v).max() for v in e]
    return m, e[0] * r[0], e[1] * r[1]


def rope(T, step=.8):
    V, inv = np.unique(T.reshape(-1, 3).round(3), axis=0, return_inverse=True)
    F = inv.reshape(-1, 3)
    E = np.r_[F[:, :2], F[:, 1:], F[:, ::2]]
    A = coo_matrix((np.linalg.norm(V[E[:, 0]] - V[E[:, 1]], axis=1) + 1e-6, (E[:, 0], E[:, 1])), shape=(len(V),) * 2).tocsr()
    far = lambda i: np.where(np.isfinite(d := dijkstra(A, directed=False, indices=i)), d, -1)
    a = far(0).argmax()
    b = far(a).argmax()
    da, db = far(a), far(b)
    t = (da - db + da[b]) / 2
    k = np.arange(t.min(), t.max(), step)
    c = np.array([V[(t >= q - step * .2) & (t < q + step * 1.2)].mean(0) for q in k])
    for _ in range(2):
        c[1:-1] = (c[:-2] + 2 * c[1:-1] + c[2:]) / 4
    d = np.gradient(c, axis=0)
    d /= np.linalg.norm(d, axis=1)[:, None]
    rows, last = [], None
    for q, u in zip(c, d):
        s = (T - q) @ u
        P = [t[i] + v[i] / (v[i] - v[(i + 1) % 3]) * (t[(i + 1) % 3] - t[i]) for t, v in zip(T, s) for i in range(3) if (v[i] < 0) != (v[(i + 1) % 3] < 0)]
        P = np.array([p for p in P if np.linalg.norm(p - q) < 3.2])
        if len(P) < 12:
            continue
        x = np.cross(u, UP if abs(u[1]) < .9 else np.array([1., 0, 0]))
        x /= np.linalg.norm(x)
        y = np.cross(u, x)
        m, e, f = oval(np.stack([(P - q) @ x, (P - q) @ y], 1))
        e, f = e[0] * x + e[1] * y, f[0] * x + f[1] * y
        if last is not None:                                                                 # the long axis turns on smoothly, however SR2's section is counted
            if abs(e @ last[0]) < abs(f @ last[0]):
                e, f = f, e
            e, f = e * np.sign(e @ last[0]), f * np.sign(f @ last[1])
        last = e, f
        rows.append([*(q + m[0] * x + m[1] * y), *e, *f])
    q = np.array(rows)
    for _ in range(3):                                                                       # a rope turns evenly
        q[1:-1] = (q[:-2] + 2 * q[1:-1] + q[2:]) / 4
    return q.round(3).tolist()


gl, hw, out = sys.argv[1:]
X, Z = np.array([1., 0, 0]), np.array([0, 0, 1.])
hood = tris(gl, [502])
res = {'hood': {'at': [500, 163.5, -41], 'cuts': [[a, outline(s, 9)] for a in range(-52, 173, 14) if len(s := cut(hood, np.array([500, 163.5, -41]), X, np.radians(a))) > 8]}}
res['ropes'] = [{'mesh': i, 'line': rope(tris(gl, [i]))} for i in (514, 504, 508, 509)]
res['rings'] = {'at': [521.7, 170.5, -73], 'cuts': []}
for i in (169, 170):
    T = tris(hw, [i])
    r = []
    for a in range(0, 360, 8):
        m, e, f = oval(cut(T, np.array(res['rings']['at']), Z, np.radians(a)).reshape(-1, 2))
        P = cut(T, np.array(res['rings']['at']), Z, np.radians(a)).reshape(-1, 2)
        lo, hi = P.min(0), P.max(0)
        r.append([a, *((lo + hi) / 2).round(3).tolist(), *((hi - lo) / 2).round(3).tolist()])
    res['rings']['cuts'].append(r)
json.dump(res, open(out, 'w', encoding='utf-8', newline='\n'), separators=(',', ':'))
for r in res['ropes']:
    L = np.array(r['line'])
    print(r['mesh'], len(L), L[0, :3], L[-1, :3], 'long', np.linalg.norm(L[:, 3:6], axis=1).round(1).tolist(), 'short', np.linalg.norm(L[:, 6:], axis=1).round(1).tolist())
for r in res['rings']['cuts']:
    print('ring', [(q[0], round(q[1] - q[3], 1), round(q[1] + q[3], 1)) for q in r[::3]], 'z', [(round(q[2] - q[4], 1), round(q[2] + q[4], 1)) for q in r[::5]])
