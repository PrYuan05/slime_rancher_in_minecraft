"""Render SR2 beam devices (gadget=projector, emitter=light source, receiver=light orb) from sr2_resource meshes.
Colour: COLOR_0 vertex colour when present, else PrismaGadgetsGradient sampled at u (TEXCOORD_0.x).
Usage: python render_beam_devices.py <sr2 Assets dir> <out.png>"""
import json, struct, sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw

CT = {5120: np.int8, 5121: np.uint8, 5122: np.int16, 5123: np.uint16, 5125: np.uint32, 5126: np.float32}
NC = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4, 'MAT4': 16}


def load(path):
    b = path.read_bytes()
    off, js, bin_ = 12, None, b''
    while off < len(b):
        ln, typ = struct.unpack_from('<II', b, off)
        ch = b[off + 8: off + 8 + ln]
        if typ == 0x4E4F534A: js = json.loads(ch)
        elif typ == 0x004E4942: bin_ = ch
        off += 8 + ln

    def acc(i):
        a = js['accessors'][i]; bv = js['bufferViews'][a['bufferView']]
        dt = np.dtype(CT[a['componentType']]); n = NC[a['type']]
        st = bv.get('byteOffset', 0) + a.get('byteOffset', 0)
        stride = bv.get('byteStride', 0) or dt.itemsize * n
        cnt = a['count']
        raw = np.frombuffer(bin_, np.uint8, count=stride * (cnt - 1) + dt.itemsize * n, offset=st)
        out = np.lib.stride_tricks.as_strided(raw, (cnt, dt.itemsize * n), (stride, 1)).copy().view(dt).reshape(cnt, n)
        if a.get('normalized'):
            out = out.astype(np.float32) / np.iinfo(dt).max
        return out.astype(np.float32)

    def mat(n):
        if 'matrix' in n: return np.array(n['matrix'], np.float32).reshape(4, 4).T
        M = np.eye(4, dtype=np.float32)
        t = n.get('translation', [0, 0, 0]); r = n.get('rotation', [0, 0, 0, 1]); s = n.get('scale', [1, 1, 1])
        x, y, z, w = r
        R = np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                      [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                      [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])
        M[:3, :3] = R * np.array(s); M[:3, 3] = t
        return M

    tris = []
    def walk(ni, P):
        n = js['nodes'][ni]; M = P @ mat(n)
        if 'mesh' in n:
            for pr in js['meshes'][n['mesh']]['primitives']:
                at = pr['attributes']
                pos = acc(at['POSITION'])
                col = acc(at['COLOR_0'])[:, :3] if 'COLOR_0' in at else None
                uv = acc(at['TEXCOORD_0']) if 'TEXCOORD_0' in at else None
                idx = acc(pr['indices']).astype(int).reshape(-1, 3) if 'indices' in pr else np.arange(len(pos)).reshape(-1, 3)
                p = (np.c_[pos, np.ones(len(pos))] @ M.T)[:, :3]
                tris.append((p[idx], None if col is None else col[idx], None if uv is None else uv[idx]))
        for c in n.get('children', []): walk(c, M)
    for r in js['scenes'][js.get('scene', 0)]['nodes']: walk(r, np.eye(4, dtype=np.float32))
    return tris


def render(parts, yaw, pitch, size, scale, center):
    cy, sy = np.cos(np.radians(yaw)), np.sin(np.radians(yaw)); cp, sp = np.cos(np.radians(pitch)), np.sin(np.radians(pitch))
    R = np.array([[1, 0, 0], [0, cp, -sp], [0, sp, cp]]) @ np.array([[cy, 0, -sy], [0, 1, 0], [sy, 0, cy]])
    img = np.full((size, size, 3), (40, 42, 52), np.float32); zb = np.full((size, size), -np.inf)
    L = np.array([-0.4, 0.8, 0.45]); L /= np.linalg.norm(L)
    for tri, rgb in parts:
        n = np.cross(tri[:, 1] - tri[:, 0], tri[:, 2] - tri[:, 0]); n /= np.maximum(np.linalg.norm(n, axis=1, keepdims=True), 1e-9)
        sh = 0.5 + 0.5 * np.abs(n @ L)
        q = (tri - center) @ R.T
        P = np.stack([size / 2 + q[..., 0] * scale, size * 0.55 - q[..., 1] * scale, -q[..., 2]], -1)
        for k in range(len(tri)):
            a, b, c = P[k]
            x0, x1 = int(max(0, min(a[0], b[0], c[0]))), int(min(size - 1, max(a[0], b[0], c[0]) + 1))
            y0, y1 = int(max(0, min(a[1], b[1], c[1]))), int(min(size - 1, max(a[1], b[1], c[1]) + 1))
            if x1 < x0 or y1 < y0: continue
            xs, ys = np.meshgrid(np.arange(x0, x1 + 1) + .5, np.arange(y0, y1 + 1) + .5)
            d = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1])
            if abs(d) < 1e-12: continue
            w0 = ((b[1] - c[1]) * (xs - c[0]) + (c[0] - b[0]) * (ys - c[1])) / d
            w1 = ((c[1] - a[1]) * (xs - c[0]) + (a[0] - c[0]) * (ys - c[1])) / d
            w2 = 1 - w0 - w1
            ins = (w0 >= 0) & (w1 >= 0) & (w2 >= 0)
            if not ins.any(): continue
            z = w0 * a[2] + w1 * b[2] + w2 * c[2]
            iy, ix = np.nonzero(ins); gy, gx = iy + y0, ix + x0; zz = z[iy, ix]
            ok = zz > zb[gy, gx]
            zb[gy[ok], gx[ok]] = zz[ok]
            img[gy[ok], gx[ok]] = np.clip(rgb[k] * sh[k], 0, 255)
    return Image.fromarray(img.astype(np.uint8))


def colors(tris, kind, grad):
    out = []
    for p, col, uv in tris:
        if kind == 'glass': rgb = np.tile([150, 200, 235], (len(p), 1))
        elif kind == 'light': rgb = np.tile([255, 220, 110], (len(p), 1))
        elif col is not None: rgb = col.mean(1) * 255
        elif uv is not None:
            u = np.clip(uv[:, :, 0].mean(1), 0, 0.999)
            rgb = grad[(u * (len(grad) - 1)).astype(int)]
        else: rgb = np.tile([200, 200, 200], (len(p), 1))
        out.append((p, rgb))
    return out


def main():
    A = Path(sys.argv[1]); M = A / 'Mesh'
    grad = np.asarray(Image.open(A / 'Texture2D/PrismaGadgetsGradient_01.png').convert('RGB'))[0].astype(np.float32)
    devices = [
        ('projector (energyBeam_gadget)', [('energyBeam_gadget', 'base'), ('energyBeam_gadget_glass', 'glass'),
                                           ('energyBeam_gadget_light', 'base'), ('energyBeam_gadget_lightBulb', 'light')]),
        ('light source (energyBeam_emitter)', [('energyBeam_emitter', 'base'), ('energyBeam_emitter_trim', 'base'),
                                               ('energyBeam_emitter_light', 'light'), ('energyBeam_emitterSymbol', 'base'),
                                               ('energyBeam_emitterSymbol_trim', 'base'), ('energyBeam_emitterSymbol_light', 'light')]),
        ('light orb (energyBeam_receiver)', [('energyBeam_receiver', 'base'), ('energyBeam_receiver_trim', 'base'),
                                             ('energyBeam_receiver_glass', 'glass'), ('energyBeam_receiver_light', 'light')]),
    ]
    size = 300
    views = [(0, 0, 'front'), (90, 0, 'side'), (35, 25, '3/4'), (215, 25, 'back 3/4')]
    sheet = Image.new('RGB', (size * len(views), (size + 40) * len(devices)), (24, 24, 30)); d = ImageDraw.Draw(sheet)
    for r, (title, parts) in enumerate(devices):
        allp = []
        for name, kind in parts:
            f = M / f'{name}.glb'
            if not f.exists(): print('missing', f); continue
            allp += colors(load(f), kind, grad)
        pts = np.concatenate([p.reshape(-1, 3) for p, _ in allp]); lo, hi = pts.min(0), pts.max(0); ext = hi - lo
        center = (lo + hi) / 2; scale = size * 0.8 / max(ext.max(), 1e-3)
        for c, (yaw, pitch, vn) in enumerate(views):
            sheet.paste(render(allp, yaw, pitch, size, scale, center), (c * size, r * (size + 40)))
            d.text((c * size + 6, r * (size + 40) + 4), vn, fill=(255, 255, 120))
        d.text((6, r * (size + 40) + size + 4), f'{title}  W {ext[0]:.2f} x H {ext[1]:.2f} x D {ext[2]:.2f} m', fill=(230, 230, 230))
        print(title, np.round(ext, 2), 'lo', np.round(lo, 2))
    sheet.save(sys.argv[2])


if __name__ == '__main__':
    main()
