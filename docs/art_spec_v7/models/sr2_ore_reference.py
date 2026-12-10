"""SR2 礦脈內容物：量測、轉成方塊、和 SR2 原模型並排比對（使用者 2026-12-10：「體感礦物太小 樣式也與遊戲中不同
請你一個一個去量 然後一個一個包含參考圖做好給我看」）。

讀 sr2_resource/Assets/Actor/ResourceNodes/Ore_Assets/resourceNodeOre<名>.glb（本機才有，不打包），取 ReadyMesh 與
礦塊碎片（不含 BaseMesh、Empty*、*tapped、LOD），用和圓石底座一樣的換算（1 m = 0.88 × 16 × BOULDER_SCALE px，
SR2 原點 → 方塊 (8, 0, 8)）轉成 1 px 的體素，再用 3D greedy 合併成元素。

用法：
  python -I docs/art_spec_v7/models/sr2_ore_reference.py <礦> [--sr2 <sr2_resource 路徑>] [--out <png>]
    印出 SR2 尺寸（m、px）與元素數；輸出「SR2 原模型｜方塊版」並排圖（同一個相機、同一個比例，含圓石底座）。
  在別的腳本裡：from sr2_ore_reference import ore_boxes → 元素 spec 清單 (x1,y1,z1,x2,y2,z2,'res')。
"""
from __future__ import annotations

import io
import json
import struct
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

SR2_DEFAULT = Path(__file__).resolve().parents[4] / 'sr2_resource'
if not SR2_DEFAULT.exists():                       # 在 worktree 裡：往上找主資料夾
    for p in Path(__file__).resolve().parents:
        if (p / 'sr2_resource').exists():
            SR2_DEFAULT = p / 'sr2_resource'
            break

# 礦 → (glb 檔名, 要的零件名稱前綴；None＝ReadyMesh 與碎片全部)
ORES = {
    'jellystone': 'resourceNodeOreJellystone',
    'radiant_ore': 'resourceNodeOreRadiantOre',
    'strange_diamond': 'resourceNodeOreStrangeDiamond',
    'black_indigonium': 'resourceNodeOreBlackIndigonium',
    'tin_petal': 'resourceNodeOreTinPetal',
    'slime_fossil': 'resourceNodeOreSlimeFossil',
}
SKIP = ('BaseMesh', 'Empty', 'tapped', 'LOD', 'vaccable')


def px_per_m():
    sys.path.insert(0, str(Path(__file__).parent))
    import rebuild_resource_nodes as rr  # noqa: E402
    return 0.88 * 16 * rr.BOULDER_SCALE


# ------------------------------------------------------------------ glb
def _mat(n):
    if 'matrix' in n:
        return np.array(n['matrix']).reshape(4, 4).T
    t = n.get('translation', [0, 0, 0]); r = n.get('rotation', [0, 0, 0, 1]); s = n.get('scale', [1, 1, 1])
    x, y, z, w = r
    R = np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                  [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                  [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])
    M = np.eye(4); M[:3, :3] = R @ np.diag(s); M[:3, 3] = t
    return M


def load_glb(path):
    """回傳 [(零件名, 材質名, 三角形 (N,3,3) 公尺, 每個三角形的顏色 (N,3) 0..1)]。"""
    b = Path(path).read_bytes()
    jl = struct.unpack('<I', b[12:16])[0]
    g = json.loads(b[20:20 + jl])
    bo = 20 + jl
    BIN = b[bo + 8:bo + 8 + struct.unpack('<I', b[bo:bo + 4])[0]]

    def acc(i):
        a = g['accessors'][i]; v = g['bufferViews'][a['bufferView']]
        n = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4}[a['type']]
        dt = {5126: np.float32, 5123: np.uint16, 5125: np.uint32, 5121: np.uint8}[a['componentType']]
        off = v.get('byteOffset', 0) + a.get('byteOffset', 0); st = v.get('byteStride', 0)
        isz = np.dtype(dt).itemsize
        if st and st != n * isz:
            raw = np.frombuffer(BIN, np.uint8, count=st * a['count'], offset=off).reshape(a['count'], st)
            return raw[:, :n * isz].copy().view(dt).reshape(a['count'], n)
        return np.frombuffer(BIN, dt, count=a['count'] * n, offset=off).reshape(a['count'], n)

    imgs = []
    for im in g.get('images', []):
        v = g['bufferViews'][im['bufferView']]
        imgs.append(np.asarray(Image.open(io.BytesIO(BIN[v.get('byteOffset', 0):v.get('byteOffset', 0) + v['byteLength']]))
                               .convert('RGB')).astype(float) / 255)
    mats = []
    for m in g.get('materials', []):
        pbr = m.get('pbrMetallicRoughness', {})
        tex = pbr.get('baseColorTexture')
        img = imgs[g['textures'][tex['index']]['source']] if tex is not None else None
        mats.append((m.get('name', ''), img, np.array(pbr.get('baseColorFactor', [1, 1, 1, 1])[:3])))

    out = []

    def walk(i, P):
        n = g['nodes'][i]; W = P @ _mat(n)
        if 'mesh' in n:
            for p in g['meshes'][n['mesh']]['primitives']:
                pos = acc(p['attributes']['POSITION']).astype(float)
                pos = (W @ np.c_[pos, np.ones(len(pos))].T).T[:, :3]
                idx = acc(p['indices']).ravel().astype(int)
                tri = pos[idx].reshape(-1, 3, 3)
                name, img, fac = mats[p['material']] if 'material' in p else ('', None, np.ones(3))
                col = np.tile(fac, (len(tri), 1))
                if img is not None and 'TEXCOORD_0' in p['attributes']:
                    uv = acc(p['attributes']['TEXCOORD_0']).astype(float)[idx].reshape(-1, 3, 2).mean(1)
                    h, w = img.shape[:2]
                    col = img[np.clip((uv[:, 1] % 1) * h, 0, h - 1).astype(int), np.clip((uv[:, 0] % 1) * w, 0, w - 1).astype(int)] * fac
                out.append((n.get('name', ''), name, tri, col))
        for c in n.get('children', []):
            walk(c, W)

    for r in g['scenes'][g.get('scene', 0)]['nodes']:
        walk(r, np.eye(4))
    return out


def ore_pieces(ore, sr2=SR2_DEFAULT):
    pieces = load_glb(Path(sr2) / 'Assets/Actor/ResourceNodes/Ore_Assets' / (ORES[ore] + '.glb'))
    keep = [p for p in pieces if not any(s in p[0] for s in SKIP)]
    base = [p for p in pieces if p[0] == 'BaseMesh' or (ore == 'slime_fossil' and 'base' in p[1].lower())]
    return keep, base


# ------------------------------------------------------------------ 體素化
def voxelize(pieces, k, lo=(-16, -4, -16), hi=(32, 48, 32)):
    """每個零件自己做 y 方向的射線奇偶判斷（零件可以互相穿插），聯集成 1 px 體素。座標：SR2 原點 → (8, 0, 8)。"""
    nx, ny, nz = (hi[i] - lo[i] for i in range(3))
    V = np.zeros((nx, ny, nz), bool)
    for _, _, tri, _ in pieces:
        T = tri * k + np.array([8.0, 0.0, 8.0])
        hits = {}
        for t in T:
            xz = t[:, [0, 2]]
            x0, z0 = np.floor(xz.min(0) - .5).astype(int); x1, z1 = np.ceil(xz.max(0) - .5).astype(int)
            a, b, c = xz
            d = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1])
            if abs(d) < 1e-12:
                continue
            for X in range(x0, x1 + 1):
                for Z in range(z0, z1 + 1):
                    px, pz = X + .5, Z + .5
                    w1 = ((b[1] - c[1]) * (px - c[0]) + (c[0] - b[0]) * (pz - c[1])) / d
                    w2 = ((c[1] - a[1]) * (px - c[0]) + (a[0] - c[0]) * (pz - c[1])) / d
                    w3 = 1 - w1 - w2
                    if min(w1, w2, w3) < 0:
                        continue
                    hits.setdefault((X, Z), []).append(w1 * t[0, 1] + w2 * t[1, 1] + w3 * t[2, 1])
        for (X, Z), ys in hits.items():
            ys = sorted(ys)
            if len(ys) % 2:
                ys = ys[:-1] if len(ys) > 1 else []
            for y0, y1 in zip(ys[0::2], ys[1::2]):
                a0, a1 = int(np.ceil(y0 - .5)), int(np.floor(y1 - .5))
                i, kk = X - lo[0], Z - lo[2]
                if 0 <= i < nx and 0 <= kk < nz and a1 >= a0:
                    V[i, max(0, a0 - lo[1]):max(0, min(ny, a1 - lo[1] + 1)), kk] = True
    return V, np.array(lo)


def surface_voxels(pieces, k, V, lo):
    """薄片（花瓣）用：三角形碰到的格子都算（射線奇偶法對薄片會斷成雜點）。每個三角形以 ≤ 0.35 px 的間距取樣。"""
    for _, _, tri, _ in pieces:
        T = tri * k + np.array([8.0, 0.0, 8.0])
        for t in T:
            e = max(np.linalg.norm(t[1] - t[0]), np.linalg.norm(t[2] - t[0]), np.linalg.norm(t[2] - t[1]))
            m = max(2, int(np.ceil(e / 0.35)))
            a, b = np.meshgrid(np.arange(m + 1), np.arange(m + 1))
            ok = a + b <= m
            a, b = a[ok] / m, b[ok] / m
            P = t[0] + np.outer(a, t[1] - t[0]) + np.outer(b, t[2] - t[0])
            I = np.floor(P).astype(int) - np.array(lo)
            good = ((I >= 0) & (I < np.array(V.shape))).all(1)
            V[I[good, 0], I[good, 1], I[good, 2]] = True
    return V


THIN = {'tin_petal'}                           # 薄片的礦：體素用「碰到就算」


def greedy_boxes(V, lo, key='res', min_y=0):
    """3D greedy：先 x、再 z、最後 y。地面以下（y < min_y）不要。"""
    V = V.copy()
    V[:, :max(0, min_y - lo[1]), :] = False
    used = np.zeros_like(V)
    out = []
    X, Y, Z = V.shape
    for y in range(Y):
        for z in range(Z):
            for x in range(X):
                if not V[x, y, z] or used[x, y, z]:
                    continue
                x1 = x + 1
                while x1 < X and V[x1, y, z] and not used[x1, y, z]:
                    x1 += 1
                z1 = z + 1
                while z1 < Z and V[x:x1, y, z1].all() and not used[x:x1, y, z1].any():
                    z1 += 1
                y1 = y + 1
                while y1 < Y and V[x:x1, y1, z:z1].all() and not used[x:x1, y1, z:z1].any():
                    y1 += 1
                used[x:x1, y:y1, z:z1] = True
                out.append((x + lo[0], y + lo[1], z + lo[2], x1 + lo[0], y1 + lo[1], z1 + lo[2], key))
    return out


def components(tri):
    """一個零件裡互相不相連的幾塊（共用頂點才算相連）。"""
    P = tri.reshape(-1, 3).round(4)
    _, inv = np.unique(P, axis=0, return_inverse=True)
    inv = inv.ravel()
    par = list(range(inv.max() + 1))

    def f(a):
        while par[a] != a:
            par[a] = par[par[a]]
            a = par[a]
        return a
    for t in inv.reshape(-1, 3):
        for b in t[1:]:
            ra, rb = f(t[0]), f(b)
            if ra != rb:
                par[ra] = rb
    root = np.array([f(v) for v in inv.reshape(-1, 3)[:, 0]])
    return [tri[root == r] for r in np.unique(root)]


def fit_obb(tri):
    """以面積加權的法向量找三個軸（方塊晶體的面只有三個方向）。回傳 (中心, 3×3 軸（行向量）, 半邊長, 盒子填滿率)。"""
    n = np.cross(tri[:, 1] - tri[:, 0], tri[:, 2] - tri[:, 0])
    area = np.linalg.norm(n, axis=1)
    keep = area > 1e-12
    n, area = n[keep] / area[keep, None], area[keep]
    # 把法向量（不分正反）分群，面積最大的方向＝第一軸；和它垂直（夾角 > 78°）面積最大的方向＝第二軸。
    # （不用 Σ n·nᵀ 的特徵向量：正立方體三個特徵值相同，軸會亂取。）
    groups = []                                # [方向, 面積]
    for v, A in sorted(zip(n, area), key=lambda x: -x[1]):
        for g in groups:
            if abs(g[0] @ v) > 0.985:
                g[1] += A
                break
        else:
            groups.append([v, A])
    groups.sort(key=lambda g: -g[1])
    a0 = groups[0][0]
    perp = [g for g in groups[1:] if abs(g[0] @ a0) < 0.2]
    if perp:
        a1 = perp[0][0] - a0 * (perp[0][0] @ a0)
    else:
        a1 = np.cross(a0, [0.0, 1.0, 0.0] if abs(a0[1]) < 0.9 else [1.0, 0.0, 0.0])
    a1 /= np.linalg.norm(a1)
    ax = np.stack([a0, a1, np.cross(a0, a1)])
    P = tri.reshape(-1, 3)
    q = P @ ax.T
    lo, hi = q.min(0), q.max(0)
    # 方正度：法向量貼齊三個軸之一（夾角 < 14°）的面積比例（方塊晶體≈1，球、花瓣很低）
    al = (np.abs(n @ ax.T).max(1) > 0.97)
    return (lo + hi) / 2 @ ax, ax, (hi - lo) / 2, float(area[al].sum() / area.sum())


def obb_element(c, ax, half, k, key='res'):
    """OBB（公尺）→ 一個三軸旋轉的元素（px，整數長寬高）。"""
    sys.path.insert(0, str(Path(__file__).parent))
    import rebuild_resource_nodes as rr  # noqa: E402
    cc = c * k + np.array([8.0, 0.0, 8.0])
    size = np.maximum(1.0, np.round(2 * half * k))
    R = ax.T                                   # 行＝局部 x、y、z 軸
    if np.linalg.det(R) < 0:
        R[:, 2] *= -1
    return (cc[0] - size[0] / 2, cc[1] - size[1] / 2, cc[2] - size[2] / 2,
            cc[0] + size[0] / 2, cc[1] + size[1] / 2, cc[2] + size[2] / 2, key, 'euler', rr.euler_zyx(R), tuple(cc))


BOXY = 0.55   # 方正度 > 0.9（立方晶體），或 > BOXY 且最長邊 ≤ 10 px（小碎晶）→ 一個旋轉方塊；其餘（圓的、融合的晶簇）→ 1 px 體素


def ore_boxes(ore, sr2=SR2_DEFAULT, min_y=0):
    keep, _ = ore_pieces(ore, sr2)
    k = px_per_m()
    rot, rest = [], []
    for name, mat, tri, col in keep:
        for comp in components(tri):
            c, ax, half, fill = fit_obb(comp)
            small = (2 * half * k).max() <= 10
            if (fill > 0.9 or (fill > BOXY and small)) and c[1] * k > -2:
                rot.append(obb_element(c, ax, half, k))
            else:
                rest.append((name, mat, comp, col[:len(comp)]))
    V, lo = voxelize(rest, k)
    if ore in THIN:
        V = surface_voxels(rest, k, V, lo)
    return rot + greedy_boxes(V, lo, min_y=min_y)


def _old_ore_boxes(ore, sr2=SR2_DEFAULT, min_y=0):
    keep, _ = ore_pieces(ore, sr2)
    V, lo = voxelize(keep, px_per_m())
    return greedy_boxes(V, lo, min_y=min_y)


# ------------------------------------------------------------------ 比對圖
LIGHT = np.array([-0.35, 1.0, -0.55]) / np.linalg.norm([-0.35, 1.0, -0.55])


def rot(yaw, pitch):
    cy, sy, cp, sp = np.cos(yaw), np.sin(yaw), np.cos(pitch), np.sin(pitch)
    return np.array([[1, 0, 0], [0, cp, -sp], [0, sp, cp]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])


def render(tris, cols, R, size=360, scale=7.0, center=(8, 12, 8)):
    img = np.full((size, size, 3), 0.13); zb = np.full((size, size), -1e9)
    V = (tris - np.array(center)) @ R.T
    for t, c, t0 in zip(V, cols, tris):
        n = np.cross(t[1] - t[0], t[2] - t[0]); nn = np.linalg.norm(n)
        if nn < 1e-9:
            continue
        n /= nn
        if n[2] <= 0:
            t = t[[0, 2, 1]]; n = -n
        nw = np.cross(t0[1] - t0[0], t0[2] - t0[0]); nw /= max(1e-9, np.linalg.norm(nw))
        shade = 0.55 + 0.45 * abs(nw @ LIGHT)
        s = t[:, :2] * scale + [size / 2, size / 2]; s[:, 1] = size - s[:, 1]
        x0, y0 = np.maximum(np.floor(s.min(0)).astype(int), 0); x1, y1 = np.minimum(np.ceil(s.max(0)).astype(int), size - 1)
        if x1 < x0 or y1 < y0:
            continue
        xs, ys = np.meshgrid(np.arange(x0, x1 + 1) + .5, np.arange(y0, y1 + 1) + .5)
        a, b, cc = s
        d = (b[1] - cc[1]) * (a[0] - cc[0]) + (cc[0] - b[0]) * (a[1] - cc[1])
        if abs(d) < 1e-9:
            continue
        w1 = ((b[1] - cc[1]) * (xs - cc[0]) + (cc[0] - b[0]) * (ys - cc[1])) / d
        w2 = ((cc[1] - a[1]) * (xs - cc[0]) + (a[0] - cc[0]) * (ys - cc[1])) / d
        w3 = 1 - w1 - w2
        m = (w1 >= 0) & (w2 >= 0) & (w3 >= 0)
        z = w1 * t[0, 2] + w2 * t[1, 2] + w3 * t[2, 2]
        sub = zb[y0:y1 + 1, x0:x1 + 1]; upd = m & (z > sub); sub[upd] = z[upd]
        img[y0:y1 + 1, x0:x1 + 1][upd] = np.clip(c * shade, 0, 1)
    return img


def box_tris(specs, rotations=None):
    """元素 → 三角形（世界座標，px）；支援 ('euler', (rx,ry,rz), origin) 的斜板。"""
    sys.path.insert(0, str(Path(__file__).resolve().parents[3] / 'tools'))
    import ssbrush_baker as sb  # noqa: E402
    import rebuild_resource_nodes as rr  # noqa: E402
    out = []
    for s in specs:
        el = rr.element(s)
        c = sb.parse_mc_model({'elements': [el]})[0]
        f, t = c.frm, c.to
        P = np.array([[x, y, z] for x in (f[0], t[0]) for y in (f[1], t[1]) for z in (f[2], t[2])])
        P = (c.rot @ (P - c.origin).T).T + c.origin
        for q in ((0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)):
            out.append(P[[q[0], q[1], q[2]]]); out.append(P[[q[0], q[2], q[3]]])
    return np.array(out)


def compare_sheet(ore, out_png, sr2=SR2_DEFAULT, boxes=None, ore_rgb=None):
    sys.path.insert(0, str(Path(__file__).parent))
    import rebuild_resource_nodes as rr  # noqa: E402
    k = px_per_m()
    keep, base = ore_pieces(ore, sr2)
    off = np.array([8.0, 0.0, 8.0])
    st = np.vstack([p[2] for p in keep]) * k + off
    sc = np.vstack([p[3] for p in keep])
    if base:
        bt = np.vstack([p[2] for p in base]) * k + off
        bc = np.vstack([p[3] for p in base])
    else:
        bt, bc = np.zeros((0, 3, 3)), np.zeros((0, 3))
    # SR2 的底座有 1 m 在地下：只畫地面以上（三角形三個點都在地下的丟掉）
    keepb = bt[..., 1].max(1) > 0
    sr2_t, sr2_c = np.concatenate([st, bt[keepb]]), np.concatenate([sc, bc[keepb]])
    boxes = boxes if boxes is not None else ore_specs(ore, sr2)
    rgb = np.array(ore_rgb) if ore_rgb is not None else sc.mean(0)
    rock = box_tris(rr.BASE['resource_node_mineral'])
    ours = box_tris(boxes)
    our_t = np.concatenate([rock, ours])
    our_c = np.concatenate([np.tile([0.62, 0.6, 0.66], (len(rock), 1)), np.tile(rgb, (len(ours), 1))])
    views = [('3/4', rot(np.pi / 4, 0.42)), ('front', rot(0, 0.12)), ('side', rot(np.pi / 2, 0.12))]
    tiles = []
    for name, R in views:
        tiles.append(np.hstack([render(sr2_t, sr2_c, R), np.full((360, 4, 3), .3), render(our_t, our_c, R)]))
    im = Image.fromarray((np.vstack(tiles) * 255).astype(np.uint8))
    d = ImageDraw.Draw(im)
    smin, smax = np.vstack([p[2] for p in keep]).reshape(-1, 3).min(0), np.vstack([p[2] for p in keep]).reshape(-1, 3).max(0)
    d.text((6, 4), f'SR2 {ore}  ore {smax[0]-smin[0]:.2f} x {smax[1]-max(smin[1],0):.2f} x {smax[2]-smin[2]:.2f} m (above ground)', fill=(255, 230, 120))
    bx = np.array([b[:6] for b in boxes]) if boxes else np.zeros((1, 6))
    d.text((370, 4), f'mod: {len(boxes)} elements, {bx[:,3].max()-bx[:,0].min():.0f} x {bx[:,4].max():.0f} x {bx[:,5].max()-bx[:,2].min():.0f} px (top y)', fill=(150, 230, 255))
    Path(out_png).parent.mkdir(parents=True, exist_ok=True)
    im.save(out_png)
    return boxes


# ------------------------------------------------------------------ 第二版：能斜放就斜放（使用者：「記得能斜著放的就斜著放」）
# 每一塊（components）依形狀選做法，全部是旋轉元素，不再用 1 px 體素：
#   1. 小塊（最長邊 ≤ SMALL px）或方正的晶體（方正度 > 0.9）→ 一個三軸旋轉方塊。
#   2. 融合的晶簇 → k-means 拆成 2～5 根，每根一個旋轉方塊（加權方正度 ≥ SPLIT_FILL 才算拆得好）。
#   3. 其他（圓的果凍、鑽石原石、化石）→ 沿主軸量幾圈截面，圈與圈之間鋪斜板（和岩石同一種做法），兩端加端蓋。
#   PETALS 裡的礦（錫花瓣）：花一朵一朵拆成薄片，每片一個旋轉的薄板。
SMALL = 9
ROUND = {'jellystone'}                        # 大塊一律用斜板殼（IoU 會低估殼，不用 best_fit）
GEMS = {'strange_diamond'}                    # 大塊用 gem()：八角柱＋兩端收尖
GEM_CHIP_MIN = 4.5                            # 鑽石碎晶最長邊小於這個（px）就不放
SPLIT_K = {'black_indigonium': 4}             # 主晶簇拆成 4 根（SR2：一根高的＋三根矮的）
SPLIT_FILL = 0.72
PETALS = {'tin_petal': 10}                      # 一朵大花拆幾片


def _kmeans(tri, n, seed=0, tries=24):
    C = tri.mean(1)
    a = np.linalg.norm(np.cross(tri[:, 1] - tri[:, 0], tri[:, 2] - tri[:, 0]), axis=1) + 1e-12
    rng = np.random.default_rng(seed)
    best = None
    for _ in range(tries):
        cen = C[rng.choice(len(C), n, replace=False, p=a / a.sum())]
        for _ in range(30):
            lab = ((C[:, None] - cen[None]) ** 2).sum(-1).argmin(1)
            cen = np.array([np.average(C[lab == j], 0, a[lab == j]) if (lab == j).any() else cen[j] for j in range(n)])
        parts = [tri[lab == j] for j in range(n) if (lab == j).sum() >= 2]
        if len(parts) < n:
            continue
        fills = [fit_obb(p)[3] for p in parts]
        sc = np.average(fills, weights=[a[lab == j].sum() for j in range(n)])
        if best is None or sc > best[0]:
            best = (sc, parts)
    return best


def hull_slabs(P, key='res'):
    """一團圓的頂點 P（px）→ 沿主軸的幾圈截面，圈間每格一片斜板，兩端端蓋。"""
    sys.path.insert(0, str(Path(__file__).parent))
    import rebuild_resource_nodes as rr  # noqa: E402
    c0 = P.mean(0)
    _, _, Vt = np.linalg.svd(P - c0, full_matrices=False)
    ax, ew, eh = Vt[0], Vt[1], np.cross(Vt[0], Vt[1])
    t = (P - c0) @ ax
    L = t.max() - t.min()
    nr = int(np.clip(round(L / 4), 3, 6))
    thick = 2.0 if L < 16 else 3.0
    sectors = 8 if L < 12 else 12
    ts = np.linspace(t.min(), t.max(), nr + 2)[1:-1]
    win = max(1.0, L / (nr + 1) * 0.7)
    rings = []
    for t0 in ts:
        m = np.abs(t - t0) <= win
        if m.sum() < 3:
            continue
        w, h = (P[m] - c0) @ ew, (P[m] - c0) @ eh
        rings.append((t0, (w.max() + w.min()) / 2, (h.max() + h.min()) / 2,
                      max(1.0, (w.max() - w.min()) / 2), max(1.0, (h.max() - h.min()) / 2)))
    # 兩端各收一圈（半徑 0.45 倍），讓端蓋小一點
    t_lo, t_hi = t.min() + 0.6, t.max() - 0.6
    rings = [(t_lo, rings[0][1], rings[0][2], rings[0][3] * .45, rings[0][4] * .45)] + rings + \
            [(t_hi, rings[-1][1], rings[-1][2], rings[-1][3] * .45, rings[-1][4] * .45)]
    pts = []
    for tt, cw, ch, rw, rh in rings:
        cc = c0 + ax * tt + ew * cw + eh * ch
        pts.append([cc + rw * np.cos(th) * ew + rh * np.sin(th) * eh
                    for th in (2 * np.pi * (j - .5) / sectors for j in range(sectors + 1))])
    out = []
    for i in range(len(rings) - 1):
        ap = c0 + ax * (rings[i][0] + rings[i + 1][0]) / 2
        for j in range(sectors):
            pa, pb, qa, qb = pts[i][j], pts[i][j + 1], pts[i + 1][j], pts[i + 1][j + 1]
            if rings[i][3] >= rings[i + 1][3]:
                out.append(rr.slab3(pa, pb, qa, qb, ap, key, thick))
            else:
                out.append(rr.slab3(qb, qa, pb, pa, ap, key, thick))
    for end, sgn in ((rings[0], -1), (rings[-1], 1)):          # 端蓋：垂直於主軸的一塊板，外面朝外
        tt, cw, ch, rw, rh = end
        cc = c0 + ax * tt + ew * cw + eh * ch
        ex, ey, ez = ew.copy(), eh.copy(), ax * sgn
        if np.cross(ex, ey) @ ez < 0:
            ex = -ex
        w, l = float(np.ceil(2 * rw + 1)), float(np.ceil(2 * rh + 1))
        out.append((cc[0] - w / 2, cc[1] - l / 2, cc[2] - thick, cc[0] + w / 2, cc[1] + l / 2, cc[2], key, 'euler',
                    rr.euler_zyx(np.stack([ex, ey, ez], 1)), tuple(cc)))
    # 實心核：主軸方向的一個旋轉方塊，縮在殼裡
    rmin = min(min(r[3], r[4]) for r in rings[1:-1])
    core = np.array([L * 0.5, rmin * 1.1, rmin * 1.1])
    if core.min() >= 2:
        R = np.stack([ax, ew, eh], 1)
        if np.linalg.det(R) < 0:
            R[:, 2] *= -1
        size = np.round(core)
        cc = c0
        out.append((cc[0] - size[0] / 2, cc[1] - size[1] / 2, cc[2] - size[2] / 2, cc[0] + size[0] / 2,
                    cc[1] + size[1] / 2, cc[2] + size[2] / 2, key, 'euler', rr.euler_zyx(R), tuple(cc)))
    return out


def raster(specs, lo, shape):
    """元素（可三軸旋轉）→ 1 px 體素（格子中心在元素裡面才算）。"""
    sys.path.insert(0, str(Path(__file__).resolve().parents[3] / 'tools'))
    import ssbrush_baker as sb  # noqa: E402
    V = np.zeros(shape, bool)
    lo = np.array(lo)
    for s in specs:
        f, t = np.array(s[:3], float), np.array(s[3:6], float)
        if len(s) > 7 and s[7] == 'euler':
            rx, ry, rz = s[8]
            R = sb.rotation_of({'x': rx, 'y': ry, 'z': rz})
            o = np.array(s[9], float)
        else:
            R, o = np.eye(3), np.zeros(3)
        C = np.array([[x, y, z] for x in (f[0], t[0]) for y in (f[1], t[1]) for z in (f[2], t[2])])
        W = (R @ (C - o).T).T + o
        a = np.maximum(np.floor(W.min(0)).astype(int) - lo, 0)
        b = np.minimum(np.ceil(W.max(0)).astype(int) - lo, np.array(shape))
        if (b <= a).any():
            continue
        g = np.stack(np.meshgrid(*[np.arange(a[i], b[i]) + lo[i] + .5 for i in range(3)], indexing='ij'), -1)
        q = (g - o) @ R + o                              # 世界 → 元素局部（R 是正交矩陣）
        ins = ((q >= f) & (q <= t)).all(-1)
        V[a[0]:b[0], a[1]:b[1], a[2]:b[2]] |= ins
    return V


def _obbs(parts, k):
    return [obb_element(*fit_obb(p)[:3], k) for p in parts]


def prism_split(comp, n, k):
    """幾根大致平行的晶柱融在一起：沿整團的主軸投影到垂直平面，在平面上 k-means 分成 n 根；
    每根的長軸＝整團的主軸，另外兩軸用那根自己的頂點 PCA，盒子包住那根的頂點。"""
    P = comp.reshape(-1, 3)
    c0 = P.mean(0)
    _, _, Vt = np.linalg.svd(P - c0, full_matrices=False)
    ax = Vt[0]
    if ax[1] < 0:
        ax = -ax
    C = comp.mean(1)
    Q = (C - c0) - np.outer((C - c0) @ ax, ax)
    rng = np.random.default_rng(1)
    best = None
    for _ in range(30):
        cen = Q[rng.choice(len(Q), n, replace=False)]
        for _ in range(30):
            lab = ((Q[:, None] - cen[None]) ** 2).sum(-1).argmin(1)
            cen = np.array([Q[lab == j].mean(0) if (lab == j).any() else cen[j] for j in range(n)])
        sse = ((Q - cen[lab]) ** 2).sum()
        if best is None or sse < best[0]:
            best = (sse, lab)
    out = []
    for j in range(n):
        part = comp[best[1] == j]
        if len(part) < 2:
            continue
        V = part.reshape(-1, 3)
        _, _, W = np.linalg.svd(V - V.mean(0), full_matrices=False)
        pa = W[0] if W[0] @ ax > 0 else -W[0]                 # 每根用自己的長軸（SR2 的晶柱比整團的主軸更直立）
        e1 = W[1] - pa * (W[1] @ pa); e1 /= np.linalg.norm(e1)
        A = np.stack([pa, e1, np.cross(pa, e1)])
        pr = V @ A.T
        lo, hi = pr.min(0), pr.max(0)
        # 使用者：「黑靛石沒有這麼大顆中心的」→ 截面不用整群頂點的範圍（融合處會撐胖），改用頂點到晶柱軸線距離的中位數
        mid = (lo + hi) / 2
        rad = np.median(np.hypot(pr[:, 1] - mid[1], pr[:, 2] - mid[2]))
        half = np.array([(hi[0] - lo[0]) / 2, rad * 0.8, rad * 0.8])
        out.append(obb_element(mid @ A, A, half, k))
    return out


def gem(comp, k):
    """寶石原石（奇異鑽石）：沿主軸三段（中段粗、兩端收窄），每段兩塊交叉方塊，共 6 個元素。
    使用者：「Strange diamond太雜亂」→ 不用斜板殼，大面、少元素。"""
    P = comp.reshape(-1, 3)
    c0 = P.mean(0)
    _, _, Vt = np.linalg.svd(P - c0, full_matrices=False)
    ax, ew = Vt[0], Vt[1]
    eh = np.cross(ax, ew)
    pr = (P - c0) @ np.stack([ax, ew, eh]).T
    lo, hi = pr.min(0), pr.max(0)
    mid = (lo + hi) / 2
    L, w, h = (hi - lo) * np.array([1.0, 0.92, 0.92])
    cc = c0 + np.stack([ax, ew, eh]).T @ mid
    F = np.stack([ax, ew, eh])
    out = []
    # 每段兩塊交叉的方塊（截面是「十」字形＝切角的八角形，角不凸出）：中段長 56%，兩端各 22% 收窄到 62%
    for off, fl, fw in ((0.0, 0.56, 1.0), (0.39, 0.22, 0.62), (-0.39, 0.22, 0.62)):
        for a_, b_ in ((1.0, 0.62), (0.62, 1.0)):
            half = np.array([L * fl / 2, w * fw * a_ / 2, h * fw * b_ / 2])
            out.append(obb_element(cc + ax * L * off, F, half, k))
    return out


def _prism(base, tip, width, k_unused=None):
    """從 base 到 tip（px）的一根方截面晶柱（三軸旋轉元素）。"""
    sys.path.insert(0, str(Path(__file__).parent))
    import rebuild_resource_nodes as rr  # noqa: E402
    ax = tip - base
    L = float(np.ceil(np.linalg.norm(ax)))
    ax = ax / np.linalg.norm(ax)
    e1 = np.cross(ax, [0.0, 0.0, 1.0] if abs(ax[2]) < 0.9 else [1.0, 0.0, 0.0])
    e1 /= np.linalg.norm(e1)
    R = np.stack([e1, ax, np.cross(e1, ax)], 1)              # 局部 y＝晶柱長軸
    c = base + ax * L / 2
    w = float(max(1, round(width)))
    return (c[0] - w / 2, c[1] - L / 2, c[2] - w / 2, c[0] + w / 2, c[1] + L / 2, c[2] + w / 2, 'res', 'euler',
            rr.euler_zyx(R), tuple(c))


def prism_cluster(comp, k, n_side=3, width=7.0):
    """融合的晶簇（黑靛石）：使用者「黑靛石沒有這麼大顆中心的」→ 中間一根細高的晶柱（最高點往下到簇底），
    其餘頂點分成 n_side 群，每群一根矮晶柱（自己的最低點→最高點），截面固定寬度，不再用整群範圍撐成大塊。"""
    P = np.unique(comp.reshape(-1, 3), axis=0) * k + np.array([8.0, 0.0, 8.0])
    y = P[:, 1]
    tip = P[y >= np.percentile(y, 96)].mean(0)
    low = P[y <= np.percentile(y, 25)]
    base = low.mean(0)
    out = [_prism(base, tip, width)]
    ax = (tip - base) / np.linalg.norm(tip - base)
    d = np.linalg.norm(np.cross(P - base, ax), axis=1)
    rest = P[d > width * 0.75]
    if len(rest) >= n_side * 4:
        rng = np.random.default_rng(3)
        Q = rest - np.outer((rest - base) @ ax, ax)
        best = None
        for _ in range(30):
            cen = Q[rng.choice(len(Q), n_side, replace=False)]
            for _ in range(30):
                lab = ((Q[:, None] - cen[None]) ** 2).sum(-1).argmin(1)
                cen = np.array([Q[lab == j].mean(0) if (lab == j).any() else cen[j] for j in range(n_side)])
            sse = ((Q - cen[lab]) ** 2).sum()
            if best is None or sse < best[0]:
                best = (sse, lab)
        for j in range(n_side):
            G = rest[best[1] == j]
            if len(G) < 4:
                continue
            t = (G - base) @ ax
            b = G[t <= np.percentile(t, 15)].mean(0)
            tp = G[t >= np.percentile(t, 92)].mean(0)
            if np.linalg.norm(tp - b) >= 4:
                out.append(_prism(b, tp, width * 0.8))
    return out


def best_fit(comp, k, off):
    """同一塊的幾種做法（1～6 個旋轉方塊、斜板殼）都轉成體素，和 SR2 原網格的體素比 IoU，扣一點元素數，取最好的。"""
    Vm, lo = voxelize([('', '', comp, None)], k)
    if Vm.sum() < 4:
        return _obbs([comp], k)
    cands = [_obbs([comp], k)]
    for n in range(2, 7):
        b = _kmeans(comp, n, tries=12)
        if b:
            cands.append(_obbs(b[1], k))
    cands.append(hull_slabs(np.unique(comp.reshape(-1, 3), axis=0) * k + off))
    best, bs = None, -1
    for c in cands:
        Vc = raster(c, lo, Vm.shape)
        iou = (Vc & Vm).sum() / max(1, (Vc | Vm).sum())
        sc = iou - 0.003 * len(c)
        if sc > bs:
            best, bs = c, sc
    return best


def ore_specs(ore, sr2=SR2_DEFAULT):
    keep, _ = ore_pieces(ore, sr2)
    k = px_per_m()
    off = np.array([8.0, 0.0, 8.0])
    out = []
    for name, mat, tri, col in keep:
        for comp in components(tri):
            c, ax, half, fill = fit_obb(comp)
            L = (2 * half * k).max()
            if c[1] * k + half.max() * k < 0.5:            # 整塊在地下
                continue
            if ore in PETALS and L > SMALL:                 # 花：拆成薄片，每片 1 px 厚
                n = max(3, min(PETALS[ore], int(round(L / 2.5))))
                for part in _kmeans(comp, n)[1]:
                    pc, pax, ph, _ = fit_obb(part)
                    ph = ph.copy()
                    srt = np.sort(ph)
                    if srt[0] < 0.6 * srt[1]:               # 扁的（花瓣）→ 1 px 薄片；細長的（花莖）照原樣
                        ph[ph.argmin()] = 0.5 / k
                    out.append(obb_element(pc, pax, ph, k))
                continue
            if ore in GEMS and L < GEM_CHIP_MIN:            # 鑽石：太小的碎晶不要（雜亂）
                continue
            if L <= SMALL or fill > 0.9:
                out.append(obb_element(c, ax, half, k))
                continue
            if ore in GEMS:
                out += gem(comp, k)
            elif ore in ROUND:                              # 圓的（果凍球）：斜板殼
                out += hull_slabs(np.unique(comp.reshape(-1, 3), axis=0) * k + off)
            elif ore in SPLIT_K:                            # 融合晶簇：一根細高的中心晶柱＋幾根矮的
                out += prism_cluster(comp, k, SPLIT_K[ore] - 1)
            else:
                out += best_fit(comp, k, off)
    return out


def color_samples(ore, sr2=SR2_DEFAULT):
    """SR2 礦的貼圖顏色，取在網格表面上：每個三角形取重心與三個往內的點，依 UV 取貼圖，再依 1 px 格子平均（px 整數座標＝格子左下角）。"""
    b = Path(sr2) / 'Assets/Actor/ResourceNodes/Ore_Assets' / (ORES[ore] + '.glb')
    pts, rgb = [], []
    for name, mat, tri, col in _load_glb_uv(b):
        if any(x in name for x in SKIP):
            continue
        pts.append(tri)
        rgb.append(col)
    P = np.concatenate(pts) * px_per_m() + np.array([8.0, 0.0, 8.0])
    C = np.concatenate(rgb)
    cell = np.floor(P).astype(int)                 # 同一個 1 px 格子裡的取樣點平均成一筆（檔案小很多）
    keys, inv = np.unique(cell, axis=0, return_inverse=True)
    inv = inv.ravel()
    avg = np.zeros((len(keys), 3)); np.add.at(avg, inv, C)
    avg /= np.bincount(inv)[:, None]
    return [[int(x) for x in kk] + ['%02x%02x%02x' % tuple(int(round(v * 255)) for v in np.clip(c, 0, 1))]
            for kk, c in zip(keys, avg)]


def _load_glb_uv(path):
    """和 load_glb 一樣，但每個三角形回傳 4 個取樣點（重心＋三個往內的點）與各自的貼圖顏色。"""
    b = Path(path).read_bytes()
    jl = struct.unpack('<I', b[12:16])[0]
    g = json.loads(b[20:20 + jl])
    bo = 20 + jl
    BIN = b[bo + 8:bo + 8 + struct.unpack('<I', b[bo:bo + 4])[0]]

    def acc(i):
        a = g['accessors'][i]; v = g['bufferViews'][a['bufferView']]
        n = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4}[a['type']]
        dt = {5126: np.float32, 5123: np.uint16, 5125: np.uint32, 5121: np.uint8}[a['componentType']]
        off = v.get('byteOffset', 0) + a.get('byteOffset', 0); st = v.get('byteStride', 0)
        isz = np.dtype(dt).itemsize
        if st and st != n * isz:
            raw = np.frombuffer(BIN, np.uint8, count=st * a['count'], offset=off).reshape(a['count'], st)
            return raw[:, :n * isz].copy().view(dt).reshape(a['count'], n)
        return np.frombuffer(BIN, dt, count=a['count'] * n, offset=off).reshape(a['count'], n)

    imgs = []
    for im in g.get('images', []):
        v = g['bufferViews'][im['bufferView']]
        imgs.append(np.asarray(Image.open(io.BytesIO(BIN[v.get('byteOffset', 0):v.get('byteOffset', 0) + v['byteLength']]))
                               .convert('RGB')).astype(float) / 255)
    mats = []
    for m in g.get('materials', []):
        pbr = m.get('pbrMetallicRoughness', {})
        tex = pbr.get('baseColorTexture')
        mats.append((imgs[g['textures'][tex['index']]['source']] if tex is not None else None,
                     np.array(pbr.get('baseColorFactor', [1, 1, 1, 1])[:3])))
    out = []
    W3 = np.array([[1 / 3, 1 / 3, 1 / 3], [2 / 3, 1 / 6, 1 / 6], [1 / 6, 2 / 3, 1 / 6], [1 / 6, 1 / 6, 2 / 3]])

    def walk(i, Pm):
        n = g['nodes'][i]; Wm = Pm @ _mat(n)
        if 'mesh' in n:
            for p in g['meshes'][n['mesh']]['primitives']:
                pos = acc(p['attributes']['POSITION']).astype(float)
                pos = (Wm @ np.c_[pos, np.ones(len(pos))].T).T[:, :3]
                idx = acc(p['indices']).ravel().astype(int)
                tri = pos[idx].reshape(-1, 3, 3)
                img, fac = mats[p['material']] if 'material' in p else (None, np.ones(3))
                sp = np.einsum('kj,njd->nkd', W3, tri).reshape(-1, 3)
                if img is not None and 'TEXCOORD_0' in p['attributes']:
                    uv = acc(p['attributes']['TEXCOORD_0']).astype(float)[idx].reshape(-1, 3, 2)
                    suv = np.einsum('kj,njd->nkd', W3, uv).reshape(-1, 2)
                    h, w = img.shape[:2]
                    col = img[np.clip((suv[:, 1] % 1) * h, 0, h - 1).astype(int),
                              np.clip((suv[:, 0] % 1) * w, 0, w - 1).astype(int)] * fac
                else:
                    col = np.tile(fac, (len(sp), 1))
                out.append((n.get('name', ''), '', sp, col))
        for c in n.get('children', []):
            walk(c, Wm)

    for r in g['scenes'][g.get('scene', 0)]['nodes']:
        walk(r, np.eye(4))
    return out


BOXES_JSON = Path(__file__).parent / 'sr2_ore_boxes.json'


def write_boxes(sr2=SR2_DEFAULT):
    """把 6 種礦量好的元素寫進 sr2_ore_boxes.json（rebuild_resource_nodes.py 讀這個檔，不需要 sr2_resource）。"""
    out, cols = {}, {}
    for ore in ORES:
        specs = []
        for b in ore_specs(ore, sr2):
            r6 = [round(float(v), 4) for v in b[:6]]
            if len(b) > 7:
                specs.append(r6 + [b[6], 'euler', [round(float(v), 3) for v in b[8]], [round(float(v), 4) for v in b[9]]])
            else:
                specs.append(r6 + [b[6]])
        out[ore] = specs
        # 顏色取樣（每個 1 px 格子一筆）；畫貼圖時取最近的格子
        cols[ore] = color_samples(ore, sr2)
    out = {'boxes': out, 'colors': cols}
    BOXES_JSON.write_text(json.dumps(out, separators=(',', ':')) + chr(10), encoding='utf-8')
    return out


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    if sys.argv[1] == '--write':
        d = write_boxes()
        for o, v in d['boxes'].items():
            print(o, len(v), 'elements,', len(d['colors'][o]), 'colour samples')
        raise SystemExit
    ore = sys.argv[1]
    out = sys.argv[sys.argv.index('--out') + 1] if '--out' in sys.argv else f'build/previews/ores/{ore}_compare.png'
    b = compare_sheet(ore, out)
    print(ore, len(b), 'elements ->', out)
