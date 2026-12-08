"""原版立體模型怎麼畫：逐面量測原版 26.3 非立方體方塊模型的貼圖（2026-12-09，使用者：「原版的立體模型都是怎麼畫的你也可以歸結一下重點」）。

對每個模型的每個可見面，取它 UV 範圍內的像素，量：
- 色數：整個模型、每張貼圖用到幾種顏色；每面幾種顏色。
- 邊緣：側面最上一列、最下一列、最左／右一行，和內部平均明度的差（看原版有沒有畫斜面亮邊、底部暗邊）。
- 漸層：側面內部「列號 → 平均明度」的斜率（每列的明度變化），看原版有沒有上亮下暗。
- 橫向色段：同一列相鄰兩格同色的比例（左右共用顏色），和直向比較。
- 孤兒像素：四鄰都不同色的像素比例。
- 色相偏移：每張貼圖最亮 15% 與最暗 15% 的平均色相差。

用法（在專案根目錄）：python -I docs/art_spec_v7/audit/vanilla_3d_scan.py [jar 路徑]
輸出：表格印在終端（Markdown），對照圖 build/previews/vanilla_3d/sheet.png。
"""
from __future__ import annotations

import colorsys
import io
import json
import sys
import zipfile
from pathlib import Path

import numpy as np
from PIL import Image

JAR = Path(sys.argv[1]) if len(sys.argv) > 1 else Path('build/moddev/artifacts/minecraft-patched-26.3.0.118.jar')
MODELS = ['lantern', 'grindstone', 'lectern', 'anvil', 'brewing_stand', 'cauldron', 'hopper', 'campfire',
          'stonecutter', 'end_rod', 'decorated_pot', 'dragon_egg', 'sniffer_egg_not_cracked', 'heavy_core',
          'conduit', 'enchanting_table', 'composter', 'lightning_rod', 'bell_floor', 'chain']
SIDES = ('north', 'south', 'east', 'west')


def load_model(z, name):
    m = json.loads(z.read(f'assets/minecraft/models/block/{name}.json'))
    tex, els = dict(m.get('textures', {})), m.get('elements')
    while 'parent' in m and (els is None or True):
        p = m['parent'].split(':')[-1]
        if not p.startswith('block/') or p in ('block/block', 'block/cube', 'block/thin_block'):
            break
        m = json.loads(z.read(f'assets/minecraft/models/{p}.json'))
        for k, v in m.get('textures', {}).items():
            tex.setdefault(k, v)
        if els is None:
            els = m.get('elements')
    return tex, els or []


def resolve(tex, ref):
    seen = 0
    while ref.startswith('#') and seen < 8:
        ref = tex.get(ref[1:], ref)
        seen += 1
    return ref.split(':')[-1]


def face_pixels(img, uv, w_units, h_units):
    W, H = img.size
    u0, v0, u1, v1 = (c / 16 * W if i % 2 == 0 else c / 16 * H for i, c in enumerate(uv))
    x0, x1 = sorted((int(round(u0)), int(round(u1))))
    y0, y1 = sorted((int(round(v0)), int(round(v1))))
    if x1 - x0 < 1 or y1 - y0 < 1:
        return None
    a = np.asarray(img.crop((x0, y0, x1, y1)).convert('RGBA'))
    if u1 < u0:
        a = a[:, ::-1]
    if v1 < v0:
        a = a[::-1]
    return a


def default_uv(el, f):
    (x0, y0, z0), (x1, y1, z1) = el['from'], el['to']
    return {'north': [16 - x1, 16 - y1, 16 - x0, 16 - y0], 'south': [x0, 16 - y1, x1, 16 - y0],
            'east': [16 - z1, 16 - y1, 16 - z0, 16 - y0], 'west': [z0, 16 - y1, z1, 16 - y0],
            'up': [x0, z0, x1, z1], 'down': [x0, 16 - z1, x1, 16 - z0]}[f]


def lum(a):
    return a[..., :3].astype(float) @ np.array([0.299, 0.587, 0.114]) / 255


def stats(z, name):
    tex, els = load_model(z, name)
    per = {'faces': 0, 'colors_face': [], 'edge_top': [], 'edge_bot': [], 'edge_lr': [], 'slope': [],
           'hshare': [], 'vshare': [], 'orphan': []}
    used = {}
    for el in els:
        if el.get('rotation') and abs(el['rotation'].get('angle', 0)) not in (0,):
            pass
        for f, d in el.get('faces', {}).items():
            t = resolve(tex, d.get('texture', ''))
            try:
                img = Image.open(io.BytesIO(z.read(f'assets/minecraft/textures/{t}.png')))
            except KeyError:
                continue
            if img.height > img.width:      # 動畫條取第一格
                img = img.crop((0, 0, img.width, img.width))
            a = face_pixels(img, d.get('uv') or default_uv(el, f), 0, 0)
            if a is None:
                continue
            op = a[..., 3] > 128
            if op.sum() < 4:
                continue
            per['faces'] += 1
            cols = {tuple(c) for c in a[op][:, :3]}
            used.setdefault(t, set()).update(cols)
            per['colors_face'].append(len(cols))
            L = lum(a)
            h, w = L.shape
            if f in SIDES and h >= 4 and w >= 3:
                inner = L[1:-1, 1:-1] if h > 2 and w > 2 else L
                m = inner.mean()
                per['edge_top'].append(L[0].mean() - m)
                per['edge_bot'].append(L[-1].mean() - m)
                per['edge_lr'].append((L[:, 0].mean() + L[:, -1].mean()) / 2 - m)
                rows = inner.mean(axis=1)
                if len(rows) >= 3:
                    per['slope'].append(np.polyfit(np.arange(len(rows)), rows, 1)[0])
            rgb = a[..., :3].astype(int)
            if w >= 2:
                same = np.all(rgb[:, 1:] == rgb[:, :-1], axis=-1) & op[:, 1:] & op[:, :-1]
                per['hshare'].append(same.sum() / max(1, (op[:, 1:] & op[:, :-1]).sum()))
            if h >= 2:
                same = np.all(rgb[1:] == rgb[:-1], axis=-1) & op[1:] & op[:-1]
                per['vshare'].append(same.sum() / max(1, (op[1:] & op[:-1]).sum()))
            if h >= 3 and w >= 3:
                c = rgb[1:-1, 1:-1]
                nb = [rgb[:-2, 1:-1], rgb[2:, 1:-1], rgb[1:-1, :-2], rgb[1:-1, 2:]]
                orphan = np.all([np.any(c != n, axis=-1) for n in nb], axis=0)
                per['orphan'].append(orphan.mean())
    hue_shift = []
    for t in used:
        img = Image.open(io.BytesIO(z.read(f'assets/minecraft/textures/{t}.png'))).convert('RGBA')
        a = np.asarray(img).reshape(-1, 4)
        a = a[a[:, 3] > 128][:, :3] / 255
        if len(a) < 8:
            continue
        L = a @ np.array([0.299, 0.587, 0.114])
        hi, lo = a[L >= np.percentile(L, 85)].mean(0), a[L <= np.percentile(L, 15)].mean(0)
        hh, sh, _ = colorsys.rgb_to_hsv(*hi)
        hl, sl, _ = colorsys.rgb_to_hsv(*lo)
        if sh > 0.12 and sl > 0.12:
            d = (hl - hh + 0.5) % 1 - 0.5
            hue_shift.append(d * 360)
    mean = lambda v: float(np.mean(v)) if v else float('nan')
    return {
        'name': name, 'faces': per['faces'], 'textures': len(used),
        'colors_tex': int(np.median([len(v) for v in used.values()])) if used else 0,
        'colors_face': mean(per['colors_face']),
        'edge_top': mean(per['edge_top']), 'edge_bot': mean(per['edge_bot']), 'edge_lr': mean(per['edge_lr']),
        'slope': mean(per['slope']), 'hshare': mean(per['hshare']), 'vshare': mean(per['vshare']),
        'orphan': mean(per['orphan']), 'hue_shift': mean(hue_shift), 'tex': sorted(used),
    }


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    z = zipfile.ZipFile(JAR)
    rows = []
    for n in MODELS:
        try:
            rows.append(stats(z, n))
        except KeyError as e:
            print('skip', n, e)
    hdr = '| 模型 | 面 | 貼圖 | 色數/張 | 色數/面 | 頂列Δ | 底列Δ | 左右行Δ | 每列斜率 | 橫向同色 | 直向同色 | 孤兒 | 暗部色相偏移° |'
    print(hdr)
    print('|' + '---|' * 13)
    for r in rows:
        print(f"| {r['name']} | {r['faces']} | {r['textures']} | {r['colors_tex']} | {r['colors_face']:.1f} | "
              f"{r['edge_top']:+.3f} | {r['edge_bot']:+.3f} | {r['edge_lr']:+.3f} | {r['slope']:+.4f} | "
              f"{r['hshare']:.2f} | {r['vshare']:.2f} | {r['orphan']:.2f} | {r['hue_shift']:+.0f} |")
    keys = ['colors_tex', 'colors_face', 'edge_top', 'edge_bot', 'edge_lr', 'slope', 'hshare', 'vshare', 'orphan', 'hue_shift']
    med = {k: float(np.nanmedian([r[k] for r in rows])) for k in keys}
    print('\n中位數：' + '、'.join(f'{k}={v:.3f}' for k, v in med.items()))
    # 對照圖：每個模型用到的貼圖放大
    out_dir = Path('build/previews/vanilla_3d')
    out_dir.mkdir(parents=True, exist_ok=True)
    tiles = []
    for r in rows:
        for t in r['tex'][:3]:
            img = Image.open(io.BytesIO(z.read(f'assets/minecraft/textures/{t}.png'))).convert('RGBA')
            if img.height > img.width:
                img = img.crop((0, 0, img.width, img.width))
            tiles.append(img.resize((128, 128), Image.NEAREST))
    cols = 10
    sheet = Image.new('RGBA', (cols * 132, ((len(tiles) + cols - 1) // cols) * 132), (40, 40, 46, 255))
    for i, t in enumerate(tiles):
        sheet.alpha_composite(t, ((i % cols) * 132, (i // cols) * 132))
    sheet.save(out_dir / 'sheet.png')
    return rows, med


if __name__ == '__main__':
    main()
