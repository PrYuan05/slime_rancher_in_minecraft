"""把 SR2 資源節點的 GLB 模型算繪成參考圖（正交 3/4 視角＋正側面剪影，附 1 m 格線）。

SR2 的節點模型在 sr2_resource/Assets/Actor/ResourceNodes/，貼圖內嵌在 GLB 裡。
本機沒有 trimesh，所以這裡用 numpy 寫一個最小的 z-buffer 算繪器：
走訪節點樹、套用節點變換，依名稱挑出要畫的網格（略過 LOD1/LOD2、碰撞、空殼、FX），
逐三角形取樣貼圖並依法向量打光。

用法：
  python -I docs/art_spec_v7/models/render_sr2_nodes.py <sr2_resource 路徑> <輸出 png>
"""
from __future__ import annotations

import io
import json
import struct
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

CT = {5120: np.int8, 5121: np.uint8, 5122: np.int16, 5123: np.uint16, 5125: np.uint32, 5126: np.float32}
NC = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4}

# (標題, 檔案, 要畫的節點名稱關鍵字, 略過的關鍵字)
SKIP_COMMON = ('LOD1', 'LOD2', 'LOD01', 'LOD02', '_COL', 'collision', 'Empty', 'Broken', 'FX', 'Drill')
NODES = [
    ('mineral: jellystone', 'Ore_Assets/resourceNodeOreJellystone.glb', None),
    ('mineral: radiant ore', 'Ore_Assets/resourceNodeOreRadiantOre.glb', None),
    ('mineral: strange diamond', 'Ore_Assets/resourceNodeOreStrangeDiamond.glb', None),
    ('mineral: black indigonium', 'Ore_Assets/resourceNodeOreBlackIndigonium.glb', None),
    ('mineral: tin petal', 'Ore_Assets/resourceNodeOreTinPetal.glb', None),
    ('mineral: slime fossil', 'Ore_Assets/resourceNodeOreSlimeFossil.glb', None),
    ('mineral: sun sap', 'Ore_Assets/resourceNodeOreSunSap.glb', None),
    ('mineral: empty base', 'Ore_Assets/resourceNode_base.glb', None),
    ('geyser: deep brine', 'Spouts_Assets/resourceNodeSpoutDeepBrine.glb', None),
    ('geyser: primordy oil', 'Spouts_Assets/resourceNodeSpoutPrimordy.glb', None),
    ('geyser: aqua glass', 'Spouts_Assets/resourceNodeSpoutAquaGlass.glb', None),
    ('geyser: dream bubble', 'Spouts_Assets/resourceNodeSpoutDreamBubble.glb', None),
    ('geyser: snowflake', 'Spouts_Assets/resourceNodeSpoutPerfectSnowflake.glb', None),
    ('geyser: lava dust', 'Spouts_Assets/resourceNodeSpoutLava.glb', None),
    ('geyser: silky sand', 'Spouts_Assets/resourceNodeSpoutSand.glb', None),
    ('geyser: stream (column)', 'Spouts_Assets/resourceNode_Stream.glb', None),
    ('hive: wild honey', 'Hive_Assets/resourceNodeHiveWild.glb', None),
    ('hive: buzz wax', 'Hive_Assets/resourceNodeBuzzWax.glb', None),
    ('hive: royal jelly', 'Hive_Assets/resourceNodeHiveRoyal.glb', None),
    ('hive: magma comb', 'Hive_Assets/resourceNodeHiveMagmaComb.glb', None),
]


def quat_mat(q):
    x, y, z, w = q
    return np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                     [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                     [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])


def node_m(n):
    if 'matrix' in n:
        return np.array(n['matrix']).reshape(4, 4).T
    m = np.eye(4)
    m[:3, :3] = quat_mat(n.get('rotation', [0, 0, 0, 1])) * np.array(n.get('scale', [1, 1, 1]))
    m[:3, 3] = n.get('translation', [0, 0, 0])
    return m


class Glb:
    def __init__(self, path):
        b = path.read_bytes()
        ln = struct.unpack_from('<I', b, 12)[0]
        self.g = json.loads(b[20:20 + ln])
        off = 20 + ln
        bl = struct.unpack_from('<I', b, off)[0]
        self.bin = b[off + 8:off + 8 + bl]
        self.imgs = {}

    def acc(self, i):
        a = self.g['accessors'][i]
        bv = self.g['bufferViews'][a['bufferView']]
        dt = np.dtype(CT[a['componentType']])
        n = NC[a['type']]
        start = bv.get('byteOffset', 0) + a.get('byteOffset', 0)
        stride = bv.get('byteStride', 0) or dt.itemsize * n
        raw = np.frombuffer(self.bin, dtype=np.uint8, count=stride * (a['count'] - 1) + dt.itemsize * n, offset=start)
        out = np.lib.stride_tricks.as_strided(raw, shape=(a['count'], dt.itemsize * n), strides=(stride, 1)).copy()
        arr = out.view(dt).reshape(a['count'], n)
        if a.get('normalized'):
            arr = arr.astype(np.float32) / np.iinfo(dt).max
        return arr.astype(np.float32) if dt != np.uint32 and n > 1 else arr

    def image(self, mat_i):
        if mat_i is None:
            return None
        if mat_i in self.imgs:
            return self.imgs[mat_i]
        m = self.g['materials'][mat_i]
        pbr = m.get('pbrMetallicRoughness', {})
        img = None
        if 'baseColorTexture' in pbr:
            tex = self.g['textures'][pbr['baseColorTexture']['index']]
            src = self.g['images'][tex['source']]
            bv = self.g['bufferViews'][src['bufferView']]
            data = self.bin[bv.get('byteOffset', 0):bv.get('byteOffset', 0) + bv['byteLength']]
            im = Image.open(io.BytesIO(data)).convert('RGB')
            im.thumbnail((256, 256))
            img = np.asarray(im).astype(np.float32)
        fac = np.array(pbr.get('baseColorFactor', [1, 1, 1, 1])[:3], np.float32)
        self.imgs[mat_i] = (img, fac)
        return self.imgs[mat_i]

    def tris(self):
        """回傳 [(三角形頂點 (N,3,3), uv (N,3,2) 或 None, 材質)]，已套用世界變換。"""
        out = []

        def walk(i, pm, names):
            n = self.g['nodes'][i]
            m = pm @ node_m(n)
            nm = n.get('name', '')
            path = names + (nm,)
            if any(s.lower() in nm.lower() for s in SKIP_COMMON):
                return
            if 'mesh' in n:
                for p in self.g['meshes'][n['mesh']]['primitives']:
                    if p.get('mode', 4) != 4:
                        continue
                    pos = self.acc(p['attributes']['POSITION'])
                    pos = (np.c_[pos, np.ones(len(pos))] @ m.T)[:, :3]
                    idx = self.acc(p['indices']).reshape(-1) if 'indices' in p else np.arange(len(pos))
                    tri = pos[idx.reshape(-1, 3)]
                    uv = None
                    if 'TEXCOORD_0' in p['attributes']:
                        uv = self.acc(p['attributes']['TEXCOORD_0'])[idx.reshape(-1, 3)]
                    out.append((tri, uv, p.get('material')))
            for c in n.get('children', []):
                walk(c, m, path)

        for r in self.g['scenes'][self.g.get('scene', 0)]['nodes']:
            walk(r, np.eye(4), ())
        return out


def render(glb, size=260, yaw=35.0, pitch=25.0, flat=False):
    parts = glb.tris()
    if not parts:
        return Image.new('RGB', (size, size), (40, 40, 48)), (0, 0, 0)
    allp = np.concatenate([t.reshape(-1, 3) for t, _, _ in parts])
    lo, hi = allp.min(0), allp.max(0)
    ext = hi - lo
    cy, sy = np.cos(np.radians(yaw)), np.sin(np.radians(yaw))
    cp, sp = np.cos(np.radians(pitch)), np.sin(np.radians(pitch))
    R = np.array([[cy, 0, -sy], [0, 1, 0], [sy, 0, cy]])
    R = np.array([[1, 0, 0], [0, cp, -sp], [0, sp, cp]]) @ R
    center = (lo + hi) / 2
    scale = size * 0.80 / max(3.0, ext.max() * 1.15)  # 固定比例尺：3 m 以下的節點大小可直接比較
    img = np.full((size, size, 3), (38, 40, 50), np.float32)
    zb = np.full((size, size), -np.inf, np.float32)
    light = np.array([-0.4, 0.8, 0.45]); light /= np.linalg.norm(light)

    # 1 m 地面格線
    def proj(p):
        q = (p - center) @ R.T
        return np.stack([size / 2 + q[..., 0] * scale, size / 2 - q[..., 1] * scale, q[..., 2]], -1)

    gimg = Image.new('RGB', (size, size))
    for tri, uv, mi in parts:
        n = np.cross(tri[:, 1] - tri[:, 0], tri[:, 2] - tri[:, 0])
        nl = np.linalg.norm(n, axis=1, keepdims=True)
        n = n / np.where(nl == 0, 1, nl)
        shade = 0.45 + 0.55 * np.abs(n @ light)
        P = proj(tri)
        tex = glb.image(mi)
        for k in range(len(tri)):
            a, b, c = P[k]
            xmin, xmax = int(max(0, np.floor(min(a[0], b[0], c[0])))), int(min(size - 1, np.ceil(max(a[0], b[0], c[0]))))
            ymin, ymax = int(max(0, np.floor(min(a[1], b[1], c[1])))), int(min(size - 1, np.ceil(max(a[1], b[1], c[1]))))
            if xmax < xmin or ymax < ymin:
                continue
            xs, ys = np.meshgrid(np.arange(xmin, xmax + 1) + 0.5, np.arange(ymin, ymax + 1) + 0.5)
            d = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1])
            if abs(d) < 1e-9:
                continue
            w0 = ((b[1] - c[1]) * (xs - c[0]) + (c[0] - b[0]) * (ys - c[1])) / d
            w1 = ((c[1] - a[1]) * (xs - c[0]) + (a[0] - c[0]) * (ys - c[1])) / d
            w2 = 1 - w0 - w1
            inside = (w0 >= 0) & (w1 >= 0) & (w2 >= 0)
            if not inside.any():
                continue
            z = w0 * a[2] + w1 * b[2] + w2 * c[2]
            iy, ix = np.nonzero(inside)
            gy, gx = iy + ymin, ix + xmin
            zz = -z[iy, ix]  # 鏡頭朝 -z
            better = zz > zb[gy, gx]
            if not better.any():
                continue
            gy, gx, zz = gy[better], gx[better], zz[better]
            col = np.array([200, 200, 200], np.float32)
            if tex is not None:
                im, fac = tex
                if im is not None and uv is not None and not flat:
                    u = w0[iy, ix][better] * uv[k, 0, 0] + w1[iy, ix][better] * uv[k, 1, 0] + w2[iy, ix][better] * uv[k, 2, 0]
                    v = w0[iy, ix][better] * uv[k, 0, 1] + w1[iy, ix][better] * uv[k, 1, 1] + w2[iy, ix][better] * uv[k, 2, 1]
                    h, w = im.shape[:2]
                    col = im[(np.mod(v, 1) * (h - 1)).astype(int), (np.mod(u, 1) * (w - 1)).astype(int)] * fac
                else:
                    col = 255 * fac
            zb[gy, gx] = zz
            img[gy, gx] = np.clip(col * shade[k], 0, 255)
    out = Image.fromarray(img.astype(np.uint8))
    return out, tuple(float(round(e, 2)) for e in ext)


def main():
    root = Path(sys.argv[1]) / 'Assets/Actor/ResourceNodes'
    dst = Path(sys.argv[2])
    cell = 260
    cols = 5
    rows = (len(NODES) + cols - 1) // cols
    sheet = Image.new('RGB', (cols * cell, rows * (cell + 34)), (24, 24, 30))
    d = ImageDraw.Draw(sheet)
    info = {}
    for i, (title, f, _) in enumerate(NODES):
        g = Glb(root / f)
        im, ext = render(g, cell)
        x, y = (i % cols) * cell, (i // cols) * (cell + 34)
        sheet.paste(im, (x, y))
        d.text((x + 6, y + cell + 3), title, fill=(235, 235, 235))
        d.text((x + 6, y + cell + 17), f'W {ext[0]} x H {ext[1]} x D {ext[2]} m', fill=(170, 200, 255))
        info[title] = ext
        print(title, ext, flush=True)
    dst.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(dst)
    dst.with_suffix('.json').write_text(json.dumps(info, indent=1), encoding='utf-8')


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    main()
