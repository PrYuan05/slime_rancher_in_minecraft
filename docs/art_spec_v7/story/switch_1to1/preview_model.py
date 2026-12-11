"""Splat-render a block model JSON (elements with y/z rotation, per-face UV) to a 4-view sheet. Usage: preview_model.py model.json tex.png out.png"""
import json, math, sys
import numpy as np
from PIL import Image
FN = {'north': (2, -1), 'south': (2, 1), 'west': (0, -1), 'east': (0, 1), 'down': (1, -1), 'up': (1, 1)}
SHADE = {'up': 1.0, 'down': 0.5, 'north': 0.8, 'south': 0.8, 'west': 0.6, 'east': 0.6}

def rot(p, r):
    if not r: return p
    o = np.array(r['origin'], float); a = math.radians(r['angle']); c, s = math.cos(a), math.sin(a)
    q = p - o; x, y, z = q[..., 0], q[..., 1], q[..., 2]
    if r['axis'] == 'y': q = np.stack([x * c + z * s, y, -x * s + z * c], -1)
    elif r['axis'] == 'z': q = np.stack([x * c - y * s, x * s + y * c, z], -1)
    else: q = np.stack([x, y * c - z * s, y * s + z * c], -1)
    return q + o

def samples(m, tex, step=0.2):
    TH, TW = tex.shape[:2]
    P, C, N = [], [], []
    for e in m['elements']:
        f0, t0 = np.array(e['from'], float), np.array(e['to'], float)
        for fn, f in e['faces'].items():
            ax, sg = FN[fn]
            others = [i for i in range(3) if i != ax]
            a, b = others
            na = max(2, int((t0[a] - f0[a]) / step) + 1); nb = max(2, int((t0[b] - f0[b]) / step) + 1)
            A, B = np.meshgrid(np.linspace(0, 1, na), np.linspace(0, 1, nb), indexing='ij')
            p = np.zeros(A.shape + (3,)); p[..., ax] = t0[ax] if sg > 0 else f0[ax]
            p[..., a] = f0[a] + A * (t0[a] - f0[a]); p[..., b] = f0[b] + B * (t0[b] - f0[b])
            # face-local (s, t) in vanilla UV orientation
            if fn in ('north',): s, t = 1 - A, 1 - B          # a=x, b=y
            elif fn == 'south': s, t = A, 1 - B
            elif fn == 'west': s, t = B, 1 - A                # a=y, b=z  -> s along z, t down y
            elif fn == 'east': s, t = 1 - B, 1 - A
            elif fn == 'up': s, t = A, B                      # a=x, b=z
            else: s, t = A, 1 - B
            u0, v0, u1, v1 = f['uv']
            U = (u0 + (u1 - u0) * s) / 16 * TW; V = (v0 + (v1 - v0) * t) / 16 * TH
            U = np.clip(U - 1e-3 * np.sign(u1 - u0) * (s > 0.999), 0, TW - 1e-3).astype(int)
            V = np.clip(V - 1e-3 * np.sign(v1 - v0) * (t > 0.999), 0, TH - 1e-3).astype(int)
            col = tex[np.clip(V, 0, TH - 1), np.clip(U, 0, TW - 1), :3].astype(float)
            n = np.zeros(3); n[ax] = sg
            p = rot(p, e.get('rotation')); n = rot(n[None] + np.array(e['rotation']['origin'], float), e['rotation'])[0] - np.array(e['rotation']['origin'], float) if e.get('rotation') else n
            P.append(p.reshape(-1, 3)); C.append(col.reshape(-1, 3)); N.append(np.repeat(n[None], p.size // 3, 0))
    return np.concatenate(P), np.concatenate(C), np.concatenate(N)

def view(P, C, N, yaw, pitch, S=440, sc=6.0):
    cy, sy, cp, sp = math.cos(yaw), math.sin(yaw), math.cos(pitch), math.sin(pitch)
    q = P - [8, 12, 8]
    x = q[:, 0] * cy - q[:, 2] * sy; z = q[:, 0] * sy + q[:, 2] * cy
    y = q[:, 1] * cp - z * sp; d = -(q[:, 1] * sp + z * cp)
    nx = N[:, 0] * cy - N[:, 2] * sy; nz = N[:, 0] * sy + N[:, 2] * cy; nd = N[:, 1] * sp + nz * cp
    vis = nd > 0.02
    sh = np.clip(0.55 + 0.45 * N[:, 1] + 0.12 * (N[:, 0] * 0.3 - N[:, 2] * 0.0), 0.5, 1.0)
    sh = np.where(N[:, 1] > 0.5, 1.0, np.where(N[:, 1] < -0.5, 0.5, np.where(abs(N[:, 2]) > abs(N[:, 0]), 0.8, 0.6)))
    img = np.full((S, S, 3), (190, 208, 232), float); zb = np.full((S, S), 1e9)
    X = (S / 2 + x * sc).astype(int); Y = (S * 0.62 - y * sc).astype(int)
    o = np.argsort(d)
    for i in o:
        if not vis[i]: continue
        xi, yi = X[i], Y[i]
        if 0 <= xi < S - 1 and 0 <= yi < S - 1 and d[i] < zb[yi, xi]:
            zb[yi:yi + 2, xi:xi + 2] = np.minimum(zb[yi:yi + 2, xi:xi + 2], d[i]); img[yi:yi + 2, xi:xi + 2] = C[i] * sh[i]
    return img.astype(np.uint8)

if __name__ == '__main__':
    m = json.load(open(sys.argv[1])); tex = np.asarray(Image.open(sys.argv[2]).convert('RGBA'))
    P, C, N = samples(m, tex)
    vs = [view(P, C, N, math.radians(a), math.radians(p)) for a, p in ((0, 8), (35, 28), (90, 8), (180, 8))]
    Image.fromarray(np.concatenate(vs, 1)).save(sys.argv[3])
