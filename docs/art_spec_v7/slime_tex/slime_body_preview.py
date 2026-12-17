"""Offline 3D preview of a slime body texture on the in-game body mesh.

Mirrors SlimeBodyMesh.buildBase (rest pose, no deformation): a rounded box (shell -6..6 x 0..12 x -6..6,
core -4..4 x 1..9 x -4..4), 6 faces x 8x8 quads, cube-net UVs from SHELL_FRAME / SHELL_FULL / CORE_FRAME /
CORE_FULL. Core is drawn opaque (entityCutout), shell alpha-blended over it (entityTranslucent), with
Minecraft-like directional shading. No face, traits, sheen or halo -- this shows the texture alone.

Run:  python -I slime_body_preview.py <texture.png> <out.png> [--views front,q34,side,back,top] [--px 220]
      python -I slime_body_preview.py --sheet <out.png> <tex1.png> <tex2.png> ...
Also importable: build(shell) -> (pos, quads, uv, dir); render(tex, yaw, pitch, px) -> RGB image;
texel_positions(shell) -> {(u,v): (xyz, normal)} for painting in 3D.
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

GRID_SHELL = [0, 1, 2.5, 4, 6, 8, 9.5, 11, 12]
GRID_CORE = [0, 1, 2, 3, 4, 5, 6, 7, 8]
RADII_SHELL = (5.9, 6.0, 4.2)   # side, top, bottom (= SlimeBodyMesh, rounder since 2026-12)
RADII_CORE = (3.8, 4.0, 2.6)
SHELL_FRAME = [(0, 0), (12, 0), (24, 0), (36, 0), (48, 0), (0, 24)]
SHELL_FULL = [(1, 13), (13, 13), (25, 13), (37, 13), (49, 13), (13, 25)]
CORE_FRAME = [(0, 40), (8, 40), (16, 40), (24, 40), (32, 40), (40, 40)]
CORE_FULL = [(1, 49), (9, 49), (17, 49), (25, 49), (33, 49), (41, 49)]
FACE_NAMES = ["north", "south", "east", "west", "up", "down"]


def round_point(p, lo, hi, r):
    rs, rt, rb = r
    c = [min(max(p[0], lo[0] + rs), hi[0] - rs), min(max(p[1], lo[1] + rb), hi[1] - rt),
         min(max(p[2], lo[2] + rs), hi[2] - rs)]
    d = [p[i] - c[i] for i in range(3)]
    ry = rt if d[1] > 0 else rb
    e = [d[0] / rs, d[1] / ry, d[2] / rs]
    n = math.sqrt(sum(x * x for x in e))
    if n < 1e-9:
        return list(p)
    return [c[0] + e[0] / n * rs, c[1] + e[1] / n * ry, c[2] + e[2] / n * rs]


def face_frame(d, lo, hi):
    x0, y0, z0 = lo
    x1, y1, z1 = hi
    return [[(x1, y1, z0), (x0, y1, z0), (x1, y0, z0)], [(x0, y1, z1), (x1, y1, z1), (x0, y0, z1)],
            [(x1, y1, z1), (x1, y1, z0), (x1, y0, z1)], [(x0, y1, z0), (x0, y1, z1), (x0, y0, z0)],
            [(x0, y1, z0), (x1, y1, z0), (x0, y1, z1)], [(x0, y0, z1), (x1, y0, z1), (x0, y0, z0)]][d]


def build(shell=True):
    lo, hi = ((-6, 0, -6), (6, 12, 6)) if shell else ((-4, 1, -4), (4, 9, 4))
    G = GRID_SHELL if shell else GRID_CORE
    R = RADII_SHELL if shell else RADII_CORE
    n = 12 if shell else 8
    frame, full = (SHELL_FRAME, SHELL_FULL) if shell else (CORE_FRAME, CORE_FULL)
    keys, pos, quads, uvs, dirs = {}, [], [], [], []
    for d in range(6):
        f = face_frame(d, lo, hi)
        idx = [[0] * 9 for _ in range(9)]
        for i in range(9):
            for j in range(9):
                a, b = G[i] / n, G[j] / n
                p = [f[0][k] + a * (f[1][k] - f[0][k]) + b * (f[2][k] - f[0][k]) for k in range(3)]
                key = tuple(round(x * 1e4) for x in p)
                if key not in keys:
                    keys[key] = len(pos)
                    pos.append(round_point(p, lo, hi, R))
                idx[i][j] = keys[key]
        fu, fv = frame[d]
        cu, cv = full[d]
        for i in range(8):
            for j in range(8):
                ringC, ringR = i in (0, 7), j in (0, 7)
                ab = [(G[i], G[j]), (G[i], G[j + 1]), (G[i + 1], G[j + 1]), (G[i + 1], G[j])]
                uv = []
                for a, b in ab:
                    if ringC and ringR:
                        uv.append((fu + (1 if i == 0 else n - 2) + 0.5, fv + G[j] + 0.5))
                    elif ringC or ringR:
                        uv.append((fu + a, fv + b))
                    else:
                        uv.append((cu + a - 1, cv + b - 1))
                quads.append((idx[i][j], idx[i][j + 1], idx[i + 1][j + 1], idx[i + 1][j]))
                uvs.append(uv)
                dirs.append(d)
    return np.array(pos, float), np.array(quads, int), np.array(uvs, float), np.array(dirs, int)


SHELL = build(True)
CORE = build(False)


def vertex_normals(pos, quads):
    nrm = np.zeros_like(pos)
    for q in quads:
        a, b, c, d = pos[q]
        n = np.cross(c - a, d - b)
        for i in q:
            nrm[i] += n
    return nrm / np.maximum(np.linalg.norm(nrm, axis=1, keepdims=True), 1e-9)


SHELL_N = vertex_normals(SHELL[0], SHELL[1])
CORE_N = vertex_normals(CORE[0], CORE[1])
# entity lighting: two vanilla light directions, ambient 0.4
L0 = np.array([0.2, 1.0, -0.7]); L0 /= np.linalg.norm(L0)
L1 = np.array([-0.2, 1.0, 0.7]); L1 /= np.linalg.norm(L1)


def shade(n):
    return min(1.0, 0.4 + 0.6 * (max(0, n @ L0) + max(0, n @ L1)) * 0.6 + 0.12)


def camera(yaw, pitch, center=(0, 5.5, 0), dist=40.0):
    y, p = math.radians(yaw), math.radians(pitch)
    fwd = np.array([-math.sin(y) * math.cos(p), -math.sin(p), math.cos(y) * math.cos(p)])  # yaw 0 looks at the north (face) side
    eye = np.array(center) - fwd * dist
    right = np.cross(fwd, [0, 1, 0]); right /= np.linalg.norm(right)
    up = np.cross(right, fwd)
    return eye, fwd, right, up


def _tris(mesh, nrm):
    pos, quads, uvs, _ = mesh
    out = []
    for qi, q in enumerate(quads):
        for t in ((0, 1, 2), (0, 2, 3)):
            out.append((pos[q[list(t)]], nrm[q[list(t)]], uvs[qi][list(t)]))
    return out


TRIS_SHELL = _tris(SHELL, SHELL_N)
TRIS_CORE = _tris(CORE, CORE_N)


def _raster(px, scale, cam, tris, tex, img, zbuf, blend):
    eye, fwd, right, up = cam
    H, W = img.shape[:2]
    th, tw = tex.shape[:2]
    for P, N, UV in tris:
        rel = P - eye
        sx = rel @ right * scale + W / 2
        sy = -(rel @ up) * scale + H / 2
        z = rel @ fwd
        fn = np.cross(P[1] - P[0], P[2] - P[0])
        if fn @ fwd >= 0:   # back-face
            continue
        x0, x1 = int(max(0, math.floor(sx.min()))), int(min(W - 1, math.ceil(sx.max())))
        y0, y1 = int(max(0, math.floor(sy.min()))), int(min(H - 1, math.ceil(sy.max())))
        if x0 > x1 or y0 > y1:
            continue
        xs, ys = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
        d = (sy[1] - sy[2]) * (sx[0] - sx[2]) + (sx[2] - sx[1]) * (sy[0] - sy[2])
        if abs(d) < 1e-9:
            continue
        w0 = ((sy[1] - sy[2]) * (xs - sx[2]) + (sx[2] - sx[1]) * (ys - sy[2])) / d
        w1 = ((sy[2] - sy[0]) * (xs - sx[2]) + (sx[0] - sx[2]) * (ys - sy[2])) / d
        w2 = 1 - w0 - w1
        m = (w0 >= -1e-6) & (w1 >= -1e-6) & (w2 >= -1e-6)
        if not m.any():
            continue
        zz = w0 * z[0] + w1 * z[1] + w2 * z[2]
        sub = zbuf[y0:y1 + 1, x0:x1 + 1]
        m &= zz < sub
        if not m.any():
            continue
        u = w0 * UV[0, 0] + w1 * UV[1, 0] + w2 * UV[2, 0]
        v = w0 * UV[0, 1] + w1 * UV[1, 1] + w2 * UV[2, 1]
        ti = np.clip(np.floor(v).astype(int), 0, th - 1)
        tj = np.clip(np.floor(u).astype(int), 0, tw - 1)
        col = tex[ti, tj]
        n = w0[..., None] * N[0] + w1[..., None] * N[1] + w2[..., None] * N[2]
        n /= np.maximum(np.linalg.norm(n, axis=-1, keepdims=True), 1e-9)
        s = np.clip(0.52 + 0.6 * 0.6 * (np.clip(n @ L0, 0, None) + np.clip(n @ L1, 0, None)), 0, 1)
        rgb = col[..., :3] * s[..., None]
        a = col[..., 3]
        dst = img[y0:y1 + 1, x0:x1 + 1]
        if blend:
            mm = m & (a > 0.004)
            dst[mm] = dst[mm] * (1 - a[mm, None]) + rgb[mm] * a[mm, None]
        else:
            mm = m & (a > 0.1)
            dst[mm] = rgb[mm]
            sub[mm] = zz[mm]


def render(tex_img, yaw=0, pitch=12, px=220, bg=(0.55, 0.62, 0.70)):
    tex = np.asarray(tex_img.convert("RGBA"), float) / 255.0
    ss = 2
    W = px * ss
    img = np.ones((W, W, 3)) * np.array(bg)
    # checker ground hint behind (helps read translucency)
    yy, xx = np.mgrid[0:W, 0:W]
    chk = ((xx // (12 * ss) + yy // (12 * ss)) % 2) * 0.06
    img -= chk[..., None]
    zbuf = np.full((W, W), 1e9)
    cam = camera(yaw, pitch)
    scale = W / 17.0
    _raster(W, scale, cam, TRIS_CORE, tex, img, zbuf, blend=False)
    # shell: sort triangles back-to-front so the translucent layer blends in order
    eye, fwd = cam[0], cam[1]
    tris = sorted(TRIS_SHELL, key=lambda t: -((t[0].mean(0) - eye) @ fwd))
    zb2 = zbuf.copy()
    _raster(W, scale, cam, tris, tex, img, zb2, blend=True)
    out = Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8))
    return out.resize((px, px), Image.LANCZOS)


VIEWS = {"front": (0, 10), "q34": (40, 18), "side": (90, 8), "back": (180, 10), "top": (20, 62)}
VIEW_ZH = {"front": "正面", "q34": "斜前", "side": "側面", "back": "背面", "top": "上方"}


def texel_positions(shell=True):
    """Map every sampled texel (u, v) -> (mean xyz, mean normal) on the rest-pose body (for painting in 3D)."""
    pos, quads, uvs, _ = SHELL if shell else CORE
    nrm = SHELL_N if shell else CORE_N
    acc = {}
    for qi, q in enumerate(quads):
        P = pos[q].mean(0)
        Nn = nrm[q].mean(0)
        us, vs = uvs[qi][:, 0], uvs[qi][:, 1]
        for u in range(int(math.floor(us.min() + 1e-6)), int(math.ceil(us.max() - 1e-6))):
            for v in range(int(math.floor(vs.min() + 1e-6)), int(math.ceil(vs.max() - 1e-6))):
                acc.setdefault((u, v), []).append((P, Nn))
        if us.max() - us.min() < 1e-6:   # collapsed corner quad: one texel
            acc.setdefault((int(us[0]), int(vs[0])), []).append((P, Nn))
    return {k: (np.mean([a for a, _ in v], 0), np.mean([b for _, b in v], 0)) for k, v in acc.items()}


def main(argv):
    font = ImageFont.truetype("C:/Windows/Fonts/msjh.ttc", 16)
    if argv and argv[0] == "--sheet":
        out, texs = argv[1], argv[2:]
        views = ["front", "q34", "side", "back", "top"]
        px = 170
        sheet = Image.new("RGB", (len(views) * px + 140, len(texs) * (px + 4) + 24), (30, 30, 36))
        d = ImageDraw.Draw(sheet)
        for j, v in enumerate(views):
            d.text((140 + j * px + 6, 2), VIEW_ZH[v], font=font, fill=(230, 230, 230))
        for i, t in enumerate(texs):
            im = Image.open(t)
            d.text((6, 24 + i * (px + 4) + px // 2 - 10), Path(t).stem.replace("_slime", ""), font=font, fill=(255, 230, 160))
            for j, v in enumerate(views):
                sheet.paste(render(im, *VIEWS[v], px=px), (140 + j * px, 24 + i * (px + 4)))
        sheet.save(out)
        return
    tex, out = argv[0], argv[1]
    views = ["front", "q34", "side", "back", "top"]
    px = 220
    for k, a in enumerate(argv):
        if a == "--views":
            views = argv[k + 1].split(",")
        if a == "--px":
            px = int(argv[k + 1])
    im = Image.open(tex)
    row = Image.new("RGB", (len(views) * px, px))
    for j, v in enumerate(views):
        row.paste(render(im, *VIEWS[v], px=px), (j * px, 0))
    row.save(out)


if __name__ == "__main__":
    main(sys.argv[1:])
