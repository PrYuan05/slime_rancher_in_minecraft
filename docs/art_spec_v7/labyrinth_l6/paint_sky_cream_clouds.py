#!/usr/bin/env python3
"""天空區：奶油白磚改淺灰藍石、雲海三種色調（2026-12-13，地形 #94 L6，使用者回饋）。

使用者：「走道的奶油白還是太白了，可以偏向你的牆體顏色一點（粉白色）」、
「地面的雲朵也可以再做一下（調整白一點，也讓它顏色可以疊加深度）」。

1. labyrinth_cream_brick（本體＋_v1＋_v2；半磚／階梯／牆共用同一張）：磚形不動，只換顏色。
   使用者修正：「還是用灰藍石的方向去重繪（上方有陽光所以會偏向粉色，但接近地面灰藍路面還是要有）」。
   上方的粉色交給 #97 的夕陽光，貼圖本身是中性的淺灰藍：比鋪石（labyrinth_sky_paving，#8da2ae H202 S19 V68）
   亮、飽和度低、稍微暖一點，結構物看起來仍然是淡色石。目前 7 色（平均 #d7c9b4 H36）依明度排名換色：
   暗部 H218（藍）→ 亮部 H200、S 0.11 → 0.04，保留原本 7 階的明度關係。
2. labyrinth_cloud_white／_mist／_shade：和 labyrinth_cloud 同樣的屬性（不擋路、不遮光），但完全不透明，
   三種色調疊在同一團雲裡才不會互相透出內面。貼圖是 64 px 的連接材質（4×4，tile4 模板）：柔和低對比的
   2~6 px 色簇，沒有格線，大面積平鋪也看不出 16 px 的方格。
   - white #f3f5fa（頂面）、mist #dde2ec（中層灰藍）、shade #c6c4da（凹處與底面的藍紫）。

現實參照：雲海（從山頂看下去的層雲）：頂面受光、近乎白，凹處帶天空的藍紫反光。原版基準：block/snow（低對比的白）、
block/white_concrete_powder（顆粒色簇）。

用法（worktree 根目錄）：python -I docs/art_spec_v7/labyrinth_l6/paint_sky_cream_clouds.py [--dry-run]
寫入前備份到 .texture_backups/2026-12-13_sky_cream_clouds/。
"""
from __future__ import annotations

import colorsys
import json
import random
import shutil
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import paint_sky_stone_ctm as K  # noqa: E402

RES = Path('src/main/resources/assets/mcslime')
TEX = RES / 'textures/block'
BACKUP = Path('.texture_backups/2026-12-13_sky_cream_clouds')
PREVIEW = Path('build/previews/sky_cream_clouds')
DRY = '--dry-run' in sys.argv
B = 'mcslime:block/'
CREAM = ['labyrinth_cream_brick', 'labyrinth_cream_brick_v1', 'labyrinth_cream_brick_v2']
CLOUDS = {'white': (0xf3, 0xf5, 0xfa), 'mist': (0xdd, 0xe2, 0xec), 'shade': (0xc6, 0xc4, 0xda)}
CN = 64
CT = 4


def hsv(h, s, v):
    r, g, b = colorsys.hsv_to_rgb((h % 360) / 360, s, v)
    return (round(r * 255), round(g * 255), round(b * 255))


# ---------------------------------------------------------------- 1. 天空磚的高度漸層（4 階，同一個磚形）
# 地形依世界高度挑色階，交界用抖動帶混合：0 地面灰藍 → 1 灰紫 → 2 淡粉灰 → 3 牆的粉奶油。
# 每階：(方塊, 目標平均色, 暗部色相, 亮部色相, 暗部 S, 亮部 S)。暗部偏冷、亮部 S 降低（看起來比較暖、不冰）。
TONES = [
    ('labyrinth_cream_brick', '#c4cbd6', 222, 212, .13, .05),   # 0 地面：淺灰藍（不畫粉色，上方的粉交給 #97 的夕陽）
    ('labyrinth_dusk_brick', '#c8c2d0', 258, 276, .11, .05),    # 1 灰紫
    ('labyrinth_rose_brick', '#d0c0c6', 328, 346, .12, .07),    # 2 淡粉灰
    ('labyrinth_blush_brick', '#d2b4c0', 326, 344, .19, .12),   # 3 頂：牆的大方石粉奶油（#98 labyrinth_sky_ashlar）
]


def tone_map(srcs, tone):
    """原本 7 色依明度排名換成這一階：色相暗→亮從 h0 到 h1、S 從 s0 到 s1；V 等比例縮放到目標平均明度。"""
    _, target, h0, h1, s0, s1 = tone
    tv = colorsys.rgb_to_hsv(*[int(target[i:i + 2], 16) / 255 for i in (1, 3, 5)])[2]
    counts = {}
    for im in srcs:
        for p in im.getdata():
            counts[p[:3]] = counts.get(p[:3], 0) + 1
    cols = sorted(counts, key=lambda c: sum(c))
    vs = {c: colorsys.rgb_to_hsv(*[x / 255 for x in c])[2] for c in cols}
    k = tv / (sum(vs[c] * n for c, n in counts.items()) / sum(counts.values()))
    n = len(cols)
    out = {}
    for i, c in enumerate(cols):
        t = i / max(1, n - 1)
        out[c] = hsv(h0 + (h1 - h0) * t, s0 + (s1 - s0) * t, min(.97, vs[c] * k))
    return out


def recolor(im, cmap):
    a = np.asarray(im.convert('RGBA')).copy()
    for y in range(a.shape[0]):
        for x in range(a.shape[1]):
            a[y, x, :3] = cmap[tuple(int(v) for v in a[y, x, :3])]
    return Image.fromarray(a, 'RGBA')


# ---------------------------------------------------------------- 2. 雲
def tor_noise(seed, cell, n=CN):
    """環面無縫的平滑雜訊（cell 必須整除 n）。"""
    rng = np.random.default_rng(seed)
    g = n // cell
    grid = rng.random((g, g))
    ys, xs = np.mgrid[0:n, 0:n] / cell
    y0, x0 = np.floor(ys).astype(int), np.floor(xs).astype(int)
    fy, fx = ys - y0, xs - x0
    fy, fx = fy * fy * (3 - 2 * fy), fx * fx * (3 - 2 * fx)
    a = grid[y0 % g, x0 % g]; b = grid[y0 % g, (x0 + 1) % g]
    c = grid[(y0 + 1) % g, x0 % g]; d = grid[(y0 + 1) % g, (x0 + 1) % g]
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy


def cloud_ramp(rgb):
    """5 階：中間是目標色；亮一階往暖（H+12）、暗一階往藍紫（H→240）；每階 ΔV 約 2.5%。"""
    h, s, v = colorsys.rgb_to_hsv(*[x / 255 for x in rgb])
    h *= 360
    out = []
    for k in (-2, -1, 0, 1, 2):
        hh = h + (12 * k / 2 if k > 0 else (240 - h) * (-k) * 0.15 if k < 0 else 0)
        ss = s * (1 - 0.18 * k) if k > 0 else s * (1 + 0.15 * -k)
        out.append(hsv(hh, min(.4, ss), min(.985, v + 0.026 * k)))
    return out


def cloud(name, rgb, seed):
    n = (0.42 * tor_noise(seed, 16) + 0.26 * tor_noise(seed + 1, 8) + 0.18 * tor_noise(seed + 2, 4)
         + 0.14 * tor_noise(seed + 3, 2))              # 最細的一層給 2 px 的小簇，避免大片平塗與長直邊
    q = np.quantile(n, [0.12, 0.34, 0.66, 0.88])
    idx = np.digitize(n, q)                               # 0..4，中間三階佔大部分
    # 打散孤立像素：和四鄰都不同的像素改成四鄰最多的那一階（成簇）
    for _ in range(2):
        nb = [np.roll(idx, s, a) for s, a in ((1, 0), (-1, 0), (1, 1), (-1, 1))]
        st = np.stack(nb)
        lone = np.all(st != idx, axis=0)
        mode = np.apply_along_axis(lambda v: np.bincount(v, minlength=5).argmax(), 0, st)
        idx = np.where(lone, mode, idx)
    pal = np.array(cloud_ramp(rgb), np.uint8)
    rgba = np.concatenate([pal[idx], np.full((CN, CN, 1), 255, np.uint8)], 2)
    return Image.fromarray(rgba, 'RGBA')


def cloud_files(name):
    full = f'labyrinth_cloud_{name}'
    f = {}
    for i in range(CT * CT):
        f[f'models/block/ctm/{full}_{i}.json'] = {'parent': f'mcslime:block/ctm/tile{CT}_{i}',
                                                 'textures': {'all': B + full + '_ctm'}}
    f[f'blockstates/{full}.json'] = {'variants': {'': {'type': 'mcslime:position_tiled', 'size': CT,
                                                       'tiles': [{'model': f'{B}ctm/{full}_{i}'} for i in range(CT * CT)]}}}
    f[f'models/block/{full}.json'] = {'parent': 'minecraft:block/cube_all', 'textures': {'all': B + full}}
    f[f'items/{full}.json'] = {'model': {'type': 'minecraft:model', 'model': B + full}}
    return f


def tone_family_files():
    """新的三階（dusk／rose／blush）：方塊、v1／v2、階梯、半磚、牆的 blockstate、模型、物品，全部照 labyrinth_cream_brick 那一組複製改名。"""
    out = {}
    src = 'labyrinth_cream_brick'
    for sub in ('blockstates', 'models/block', 'items'):
        for f in sorted((RES / sub).glob(src + '*.json')):
            text = f.read_text(encoding='utf-8')
            for tone in TONES[1:]:
                out[f'{sub}/{f.name.replace(src, tone[0])}'] = json.loads(text.replace(src, tone[0]))
    return out


def main():
    PREVIEW.mkdir(parents=True, exist_ok=True)
    src_dir = BACKUP if all((BACKUP / f'{n}.png').exists() for n in CREAM) else TEX   # 重跑：一律從原本的奶油白換色
    srcs = [Image.open(src_dir / f'{n}.png').convert('RGBA') for n in CREAM]
    cream = {}
    for tone in TONES:
        cmap = tone_map(srcs, tone)
        for n, im in zip(CREAM, srcs):
            cream[n.replace('labyrinth_cream_brick', tone[0])] = recolor(im, cmap)
    clouds = {}
    for i, (name, rgb) in enumerate(CLOUDS.items()):
        big = cloud(name, rgb, 970 + i * 10)
        clouds[f'labyrinth_cloud_{name}_ctm'] = big
        clouds[f'labyrinth_cloud_{name}'] = big.crop((0, 0, 16, 16))
    files = {}
    for name in CLOUDS:
        files.update(cloud_files(name))
    files.update(tone_family_files())
    cream = {}   # 磚的四階改由 paint_sky_gradient.py 畫（審查第 2 輪：拿掉磚內圖案）；這支只寫雲與三組新磚的階梯／牆模型
    # 預覽：4 階由下而上疊成一面 6 格寬 × 16 格高的牆，交界 2 格抖動混合（和地形的做法一樣）；右邊三種雲
    sheet = Image.new('RGBA', (96 + 8 + 128, 256), (40, 44, 60, 255))
    rnd = random.Random(5)
    for j in (range(16) if cream else ()):
        y = 15 - j                                             # 由下往上
        for i in range(6):
            f = y / 4.0 - 0.5 + (rnd.random() - 0.5) * 0.9    # 交界抖動
            tone = TONES[max(0, min(3, round(f)))][0]
            v = ['', '_v1', '_v2'][rnd.choice((0, 0, 0, 0, 1, 2))]
            sheet.alpha_composite(cream[tone + v], (i * 16, j * 16))
    for k, name in enumerate(('white', 'mist', 'shade')):
        big = clouds[f'labyrinth_cloud_{name}_ctm']
        sheet.alpha_composite(big, (104, k * 64)); sheet.alpha_composite(big, (104 + 64, k * 64))
    sheet.resize((sheet.width * 3, sheet.height * 3), Image.NEAREST).save(PREVIEW / 'cream_clouds.png')
    for n, im in {**cream, **clouds}.items():
        im.save(PREVIEW / f'{n}.png')
    for tone in ([] if not cream else TONES):
        ims = [cream[tone[0] + v] for v in ('', '_v1', '_v2')]
        avg = np.mean([np.asarray(im)[..., :3].reshape(-1, 3).mean(0) for im in ims], 0)
        print('%s 平均 #%02x%02x%02x（目標 %s）' % (tone[0], *[int(v) for v in avg], tone[1]))
    if DRY:
        print(f'（dry-run）預覽 {PREVIEW}')
        return
    BACKUP.mkdir(parents=True, exist_ok=True)
    for n in CREAM:
        if not (BACKUP / f'{n}.png').exists():
            shutil.copy2(TEX / f'{n}.png', BACKUP / f'{n}.png')
    for n, im in {**cream, **clouds}.items():
        im.save(TEX / f'{n}.png')
    for p, d in files.items():
        out = RES / p
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(d, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
    print(f'寫入 貼圖 {len(cream) + len(clouds)} 張、JSON {len(files)} 個；備份 {BACKUP}')


if __name__ == '__main__':
    main()
