"""SR2 間歇泉、蜂巢逐一量測 → Minecraft 元素（使用者 2026-12-10：「再來是修改其他資源點，大小要跟遊戲一樣」）。

和礦物同一個換算（1 m = 0.88 × 16 × BOULDER_SCALE ≈ 18.3 px），所以三種資源點之間的大小比例和 SR2 一樣。
讀 sr2_resource（本機、不進 git），量好的結果寫進 sr2_node_boxes.json，rebuild_resource_nodes.py 讀那個檔。

  間歇泉（resourceNodeSpout*.glb）：
    spoutBase  地上部分：一顆殼狀岩石＋4 顆圓石＋幾顆小石 → 每一塊各自轉成斜板殼（圓的）或一個旋轉方塊（小的）
    Puddle     地面上的液體水窪（2.5 m 寬），依頂視高度圖做 1～4 px 高的扁平元素，用該資源的液體貼圖
    Spout      充能時噴口上方的鐘罩形液團 → 每 2 px 一層的半徑表（ResourceNodeRenderer 畫，會動）
    夢泡泡／完美雪花：沒有岩石，是一塊寬扁的低丘（rscNode_PerfectSnowflakeBase）→ 斜板低丘
  蜂巢（resourceNode_hive.glb）：hiveBase＋hiveRing 的旋轉體 → 斜板殼；hiveNub 頂梗；hiveHoney 蜜層；hiveHoneyGoop 蜜滴

整個間歇泉往 −x 移 GEYSER_SHIFT（SR2 的底座偏 +x，不移會超出模型的 −16..32 範圍）。

用法：
  python -I docs/art_spec_v7/models/sr2_node_reference.py --write     # 量測、寫 sr2_node_boxes.json
  python -I docs/art_spec_v7/models/sr2_node_reference.py --preview   # build/previews/nodes_sr2/ 對照圖
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).parent))
sys.path.insert(0, str(Path(__file__).resolve().parents[3] / 'tools'))
import sr2_ore_reference as so  # noqa: E402

SR2 = so.SR2_DEFAULT
NODES = SR2 / 'Assets/Actor/ResourceNodes'
OUT_JSON = Path(__file__).with_name('sr2_node_boxes.json')
SPOUT = {   # 資源 → glb（熔岩粉的 glb 讀不了，用 resourceNode_Spout_LavaDust 的噴口；水窪共用）
    'deep_brine': 'resourceNodeSpoutDeepBrine', 'primordy_oil': 'resourceNodeSpoutPrimordy',
    'silky_sand': 'resourceNodeSpoutSand', 'aqua_glass': 'resourceNodeSpoutAquaGlass',
    'lava_dust': 'resourceNodeSpoutSand',
}
GEYSER_SHIFT = np.array([-3.5, 0.0, 1.0])     # px
FLAT_SHIFT = np.array([0.5, 0.0, 0.0])
SMALL = 7.0                                   # 比這小的石頭：一個旋轉方塊


def k():
    return so.px_per_m()


def pieces(path):
    """零件名 → (三角形, 顏色)；同名的零件（不同材質）合在一起。"""
    out = {}
    for n, m, t, c in so.load_glb(path):
        if n in out:
            out[n] = (np.vstack([out[n][0], t]), np.vstack([out[n][1], c]))
        else:
            out[n] = (t, c)
    return out


def _px(P, shift):
    return P * k() + np.array([8.0, 0.0, 8.0]) + shift


def _max_y(e):
    """元素轉完之後最高點的 y（px）。"""
    if len(e) <= 7:
        return e[4]
    import sr2_ore_reference as _so  # noqa: F401
    sys.path.insert(0, str(Path(__file__).resolve().parents[3] / 'tools'))
    import ssbrush_baker as sb  # noqa: E402
    R = sb.rotation_of({'x': e[8][0], 'y': e[8][1], 'z': e[8][2]})
    o = np.array(e[9])
    P = np.array([[x, y, z] for x in (e[0], e[3]) for y in (e[1], e[4]) for z in (e[2], e[5])])
    return float(((R @ (P - o).T).T + o)[:, 1].max())


def rock_cluster(tri, shift, key='rock'):
    """一個零件裡每一塊各自轉換：小的一個旋轉方塊，大的斜板殼（hull_slabs）。整塊在地下的不要。"""
    out = []
    for comp in so.components(tri):
        P = comp.reshape(-1, 3)
        if P[:, 1].max() * k() < 0.6:
            continue
        c, ax, half, fill = so.fit_obb(comp)
        L = (2 * half * k()).max()
        if L <= SMALL:
            e = so.obb_element(c + shift / k(), ax, half, k(), key)
            out.append(e)
        else:
            for s in so.hull_slabs(np.unique(P, axis=0) * k() + np.array([8.0, 0.0, 8.0]) + shift, key):
                out.append(s)
    import rebuild_resource_nodes as rr  # noqa: E402
    out = [rr.recenter(e) for e in out if _max_y(e) > 0.5]                  # 整塊在地下的不要；旋轉軸心改到盒子中心
    bad = [e for e in out if min(e[:6]) < -16 or max(e[:6]) > 32]
    assert not bad, bad[:2]
    return out


def height_map(tri, shift, lo=-16, hi=32):
    """頂視：每個 1 px 格子中心上方最高的三角形高度（px），沒蓋到的格子是 NaN。"""
    T = tri * k() + np.array([8.0, 0.0, 8.0]) + shift
    n = hi - lo
    H = np.full((n, n), np.nan)
    for t in T:
        x0, z0 = np.floor(t[:, [0, 2]].min(0)).astype(int)
        x1, z1 = np.ceil(t[:, [0, 2]].max(0)).astype(int)
        xs, zs = np.meshgrid(np.arange(x0, x1 + 1) + .5, np.arange(z0, z1 + 1) + .5, indexing='ij')
        a, b, c = t[:, [0, 2]]
        d = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1])
        if abs(d) < 1e-9:
            continue
        w1 = ((b[1] - c[1]) * (xs - c[0]) + (c[0] - b[0]) * (zs - c[1])) / d
        w2 = ((c[1] - a[1]) * (xs - c[0]) + (a[0] - c[0]) * (zs - c[1])) / d
        w3 = 1 - w1 - w2
        m = (w1 >= -1e-6) & (w2 >= -1e-6) & (w3 >= -1e-6)
        y = w1 * t[0, 1] + w2 * t[1, 1] + w3 * t[2, 1]
        for (i, j), inside in np.ndenumerate(m):
            if not inside:
                continue
            gx, gz = int(xs[i, j] - .5) - lo, int(zs[i, j] - .5) - lo
            if 0 <= gx < n and 0 <= gz < n:
                H[gx, gz] = np.nanmax([H[gx, gz], y[i, j]])
    return H


def rects(mask, lo=-16):
    """格子遮罩 → 貪婪長方形 (x0, z0, x1, z1)。"""
    used = np.zeros_like(mask)
    out = []
    n0, n1 = mask.shape
    for i in range(n0):
        for j in range(n1):
            if not mask[i, j] or used[i, j]:
                continue
            j2 = j
            while j2 + 1 < n1 and mask[i, j2 + 1] and not used[i, j2 + 1]:
                j2 += 1
            i2 = i
            while i2 + 1 < n0 and mask[i2 + 1, j:j2 + 1].all() and not used[i2 + 1, j:j2 + 1].any():
                i2 += 1
            used[i:i2 + 1, j:j2 + 1] = True
            out.append((i + lo, j + lo, i2 + 1 + lo, j2 + 1 + lo))
    return out


def puddle(tri, shift, key='res'):
    """水窪：頂視高度圖分 1／2／3／4 px 四層，每層一組長方形（下一層蓋住上一層的範圍）。"""
    H = height_map(tri, shift)
    h = np.where(np.isnan(H), 0, np.clip(np.round(H), 1, 2))
    out = []
    for level in (1, 2):
        m = h >= level
        for x0, z0, x1, z1 in rects(m):
            out.append((float(x0), float(level - 1), float(z0), float(x1), float(level), float(z1), key))
    return out


def radius_profile(tri, ys, band=0.07, center=(0.0, 0.0)):
    """每個高度（m）一圈：中位半徑（m）；沒有頂點的高度用前後內插。"""
    P = tri.reshape(-1, 3)
    out = []
    for y in ys:
        Q = P[np.abs(P[:, 1] - y) < band]
        out.append(np.nan if len(Q) < 3 else float(np.median(np.hypot(Q[:, 0] - center[0], Q[:, 2] - center[1]))))
    r = np.array(out)
    ok = ~np.isnan(r)
    return np.interp(np.arange(len(r)), np.flatnonzero(ok), r[ok])


def bell(res):
    """鐘罩液團（Spout）：每 2 px 一層 [y0, 半徑]（px，y 從地面算）。"""
    t, _ = pieces(NODES / 'Spouts_Assets' / (SPOUT[res] + '.glb'))['resourceNode_Spout']
    P = t.reshape(-1, 3)
    y0, y1 = P[:, 1].min(), P[:, 1].max()
    lo, hi = int(np.floor(y0 * k() / 2)) * 2, int(np.ceil(y1 * k() / 2)) * 2
    ys = np.arange(lo, hi, 2)
    r = radius_profile(t, (ys + 1) / k(), band=1.2 / k())
    # 中間有破洞的高度（SR2 的鐘罩是一片片的水幕）取前後較大的
    r = np.maximum(r, np.maximum.accumulate(r[::-1])[::-1] * 0.0)
    return [[int(y), round(float(rr * k()), 1)] for y, rr in zip(ys, r)]


def stream():
    t, _ = pieces(NODES / 'Spouts_Assets/resourceNodeSpoutDeepBrine.glb')['resourceNode_Stream']
    P = t.reshape(-1, 3)
    return {'r': round(float((P[:, 0].max() - P[:, 0].min()) / 2 * k()), 1), 'top': round(float(P[:, 1].max() * k()), 1)}


def flat_base():
    """夢泡泡／完美雪花的寬扁低丘：量每 0.1 m 的中位半徑，做成斜板低丘（8 片一圈）。"""
    t, _ = pieces(NODES / 'Spouts_Assets/resourceNodeSpoutDreamBubble.glb')['rscNode_PerfectSnowflakeBase']
    ys = np.array([0.0, 0.12, 0.24, 0.34, 0.44, 0.5])
    r = radius_profile(t, ys, band=0.06)
    c = np.array([8.0, 0.0, 8.0]) + FLAT_SHIFT
    return [[round(float(y * k()), 1), round(float(rr * k()), 1), round(float(c[0]), 2), round(float(c[2]), 2)]
            for y, rr in zip(ys, r)]


def hive():
    """蜂巢：hiveBase＋hiveRing 的半徑表（y 從 hiveNub 頂往下量，px），蜜層、蜜滴、頂梗。"""
    p = pieces(NODES / 'Hive_Assets/resourceNode_hive.glb')
    base = np.vstack([p['mesh_resourceNode_hiveBase'][0], p['mesh_resourceNode_hiveRing'][0]])
    top = p['mesh_resourceNode_hiveNub'][0].reshape(-1, 3)[:, 1].max()
    nub = p['mesh_resourceNode_hiveNub'][0].reshape(-1, 3)
    P = base.reshape(-1, 3)
    y_lo, y_hi = P[:, 1].min(), P[:, 1].max()
    ys = np.linspace(y_lo + 0.03, y_hi - 0.03, 9)
    r = radius_profile(base, ys, band=0.06)
    honey = p['mesh_resourceNode_hiveHoney'][0].reshape(-1, 3)
    hy = np.linspace(honey[:, 1].min() + 0.03, honey[:, 1].max() - 0.03, 5)
    hr = radius_profile(p['mesh_resourceNode_hiveHoney'][0], hy, band=0.06)
    goop = p['mesh_resourceNode_hiveHoneyGoop'][0].reshape(-1, 3)
    kk = k()
    return {
        'top': 0.0,
        'body': [[round(float((top - y) * kk), 1), round(float(rr * kk), 1)] for y, rr in zip(ys, r)],
        'body_bottom': round(float((top - y_lo) * kk), 1), 'body_top': round(float((top - y_hi) * kk), 1),
        'nub': {'r': round(float(np.abs(nub[:, [0, 2]]).max() * kk), 1), 'len': round(float((top - nub[:, 1].min()) * kk), 1)},
        'honey': [[round(float((top - y) * kk), 1), round(float(rr * kk), 1)] for y, rr in zip(hy, hr)],
        'goop_bottom': round(float((top - goop[:, 1].min()) * kk), 1),
    }


def measure():
    sp = pieces(NODES / 'Spouts_Assets/resourceNodeSpoutDeepBrine.glb')
    out = {
        'geyser_shift': GEYSER_SHIFT.tolist(),
        'geyser_rock': [list(map(lambda v: round(float(v), 4) if isinstance(v, (float, np.floating, int)) else v, s[:7])) +
                        ([s[7], [round(float(v), 3) for v in s[8]], [round(float(v), 4) for v in s[9]]] if len(s) > 7 else [])
                        for s in rock_cluster(sp['resourceNode_spoutBase'][0], GEYSER_SHIFT)],
        'geyser_puddle': puddle(sp['resourceNode_Puddle'][0], GEYSER_SHIFT),
        'bell': {r: bell(r) for r in SPOUT},
        'stream': stream(),
        'flat_base': flat_base(),
        'hive': hive(),
    }
    return out


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    d = measure()
    if '--write' in sys.argv:
        OUT_JSON.write_text(json.dumps(d, separators=(',', ':')) + chr(10), encoding='utf-8')
    print('geyser rock', len(d['geyser_rock']), 'elements; puddle', len(d['geyser_puddle']))
    for r, b in d['bell'].items():
        print('bell', r, b)
    print('stream', d['stream'])
    print('flat', d['flat_base'])
    print('hive', json.dumps(d['hive']))
