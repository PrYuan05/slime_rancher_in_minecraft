#!/usr/bin/env python3
"""把 SR2 的 .glb 網格畫成正面／側面／俯視三張正交圖（Lambert 打光、z-buffer），當作做方塊模型的造型參考。
只讀未壓縮的 glTF 2.0（POSITION + indices），套用節點的 TRS／matrix。輸出附上包圍盒尺寸（公尺）。
用法：python -I docs/art_spec_v7/batch_d/glb_views.py <輸出.png> <a.glb> [b.glb ...]
"""
from __future__ import annotations

import json
import struct
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

CT = {5120: np.int8, 5121: np.uint8, 5122: np.int16, 5123: np.uint16, 5125: np.uint32, 5126: np.float32}
NC = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4, 'MAT4': 16}


def load(path: Path):
    b = path.read_bytes()
    assert b[:4] == b'glTF', path
    off = 12
    js, bin_ = None, b''
    while off < len(b):
        ln, typ = struct.unpack_from('<II', b, off)
        chunk = b[off + 8: off + 8 + ln]
        if typ == 0x4E4F534A:
            js = json.loads(chunk)
        elif typ == 0x004E4942:
            bin_ = chunk
        off += 8 + ln

    def acc(i):
        a = js['accessors'][i]
        bv = js['bufferViews'][a['bufferView']]
        dt = np.dtype(CT[a['componentType']])
        n = NC[a['type']]
        start = bv.get('byteOffset', 0) + a.get('byteOffset', 0)
        stride = bv.get('byteStride', 0) or dt.itemsize * n
        raw = np.frombuffer(bin_, np.uint8, count=stride * (a['count'] - 1) + dt.itemsize * n, offset=start)
        out = np.lib.stride_tricks.as_strided(raw, (a['count'], dt.itemsize * n), (stride, 1)).copy()
        return out.view(dt).reshape(a['count'], n)

    def mat(node):
        if 'matrix' in node:
            return np.array(node['matrix']).reshape(4, 4).T
        t = np.eye(4)
        if 'scale' in node:
            t = np.diag(list(node['scale']) + [1]) @ t
        if 'rotation' in node:
            x, y, z, w = node['rotation']
            r = np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                          [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                          [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])
            R = np.eye(4); R[:3, :3] = r
            t = R @ t
        if 'translation' in node:
            T = np.eye(4); T[:3, 3] = node['translation']
            t = T @ t
        return t

    tris = []

    def walk(ni, parent):
        node = js['nodes'][ni]
        m = parent @ mat(node)
        if 'mesh' in node:
            for p in js['meshes'][node['mesh']]['primitives']:
                if p.get('mode', 4) != 4 or 'POSITION' not in p['attributes']:
                    continue
                v = acc(p['attributes']['POSITION']).astype(float)
                v = (np.c_[v, np.ones(len(v))] @ m.T)[:, :3]
                idx = acc(p['indices']).ravel() if 'indices' in p else np.arange(len(v))
                tris.append(v[idx.reshape(-1, 3)])
        for c in node.get('children', []):
            walk(c, m)

    scene = js['scenes'][js.get('scene', 0)]
    for ni in scene['nodes']:
        walk(ni, np.eye(4))
    return np.concatenate(tris) if tris else np.zeros((0, 3, 3))


def render(tris, axis, size=220):
    """axis: 'front'（看 -z）、'side'（看 -x）、'top'（往下看）。glTF 是 y 向上。"""
    if axis == 'front':
        P = tris[..., [0, 1, 2]]; flip = (1, -1)
    elif axis == 'side':
        P = tris[..., [2, 1, 0]]; flip = (-1, -1)
    else:
        P = tris[..., [0, 2, 1]]; flip = (1, 1)
    lo = tris.reshape(-1, 3).min(0); hi = tris.reshape(-1, 3).max(0)
    span = (hi - lo).max()
    c2 = (P.reshape(-1, 3).min(0) + P.reshape(-1, 3).max(0)) / 2
    s = (size - 16) / span
    img = np.full((size, size), 0.0)
    zb = np.full((size, size), -np.inf)
    n = np.cross(tris[:, 1] - tris[:, 0], tris[:, 2] - tris[:, 0])
    n /= np.linalg.norm(n, axis=1, keepdims=True) + 1e-12
    light = np.array([-0.4, 0.8, 0.45]); light /= np.linalg.norm(light)
    shade = 0.25 + 0.75 * np.abs(n @ light)
    for t, sh in zip(P, shade):
        x = (t[:, 0] - c2[0]) * s * flip[0] + size / 2
        y = (t[:, 1] - c2[1]) * s * flip[1] + size / 2
        z = t[:, 2] * (1 if axis != 'top' else 1)
        x0, x1 = int(max(0, np.floor(x.min()))), int(min(size - 1, np.ceil(x.max())))
        y0, y1 = int(max(0, np.floor(y.min()))), int(min(size - 1, np.ceil(y.max())))
        if x1 < x0 or y1 < y0:
            continue
        xs, ys = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
        d = (y[1] - y[2]) * (x[0] - x[2]) + (x[2] - x[1]) * (y[0] - y[2])
        if abs(d) < 1e-9:
            continue
        a = ((y[1] - y[2]) * (xs - x[2]) + (x[2] - x[1]) * (ys - y[2])) / d
        b = ((y[2] - y[0]) * (xs - x[2]) + (x[0] - x[2]) * (ys - y[2])) / d
        c = 1 - a - b
        m = (a >= 0) & (b >= 0) & (c >= 0)
        zz = a * z[0] + b * z[1] + c * z[2]
        sub = zb[y0:y1 + 1, x0:x1 + 1]
        w = m & (zz > sub)
        sub[w] = zz[w]
        img[y0:y1 + 1, x0:x1 + 1][w] = sh
    out = np.stack([img * 220 + 20] * 3, -1)
    out[img == 0] = (34, 36, 44)
    return Image.fromarray(out.astype(np.uint8)), (hi - lo)


def main():
    out = Path(sys.argv[1])
    files = [Path(p) for p in sys.argv[2:]]
    size = 220
    sheet = Image.new('RGB', (3 * (size + 6), len(files) * (size + 20)), (20, 20, 24))
    d = ImageDraw.Draw(sheet)
    for i, f in enumerate(files):
        tris = load(f)
        for j, ax in enumerate(('front', 'side', 'top')):
            im, dim = render(tris, ax, size)
            sheet.paste(im, (j * (size + 6), i * (size + 20) + 18))
        d.text((4, i * (size + 20) + 2), f'{f.stem}  {len(tris)} tris  size x{dim[0]:.2f} y{dim[1]:.2f} z{dim[2]:.2f} m',
               fill=(240, 230, 160))
        print(f.name, len(tris), 'tris', np.round(dim, 2))
    sheet.save(out)


if __name__ == '__main__':
    main()
