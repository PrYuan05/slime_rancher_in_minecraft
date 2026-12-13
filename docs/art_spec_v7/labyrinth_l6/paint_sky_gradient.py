#!/usr/bin/env python3
"""天空區磚的高度漸層（2026-12-13，地形 #94 L6；審查第 2 輪重畫）。

審查：原本的奶油白磚每一小塊磚裡都有小圖案／小勾，牆的距離看起來像一片小圖示，太花。
使用者原本要的是「比較平滑的磚，深度靠層次與大小，不是表面細節」。所以整組重畫：

繪製前設定卡：
1. 是什麼：天空遺跡的牆與門座的磚，依世界高度從地面的灰藍（0）漸變到上方受陽光照的粉奶油（3）。
2. 特性：切割過的平滑石磚，啞光；大層（16~24 px）夾小層（8 px），磚內只有 2~3 個很近的色調（柔和斑駁），
   上緣、左緣受光，下緣、縫是陰影。沒有任何磚內的刻痕或圖案。
3. 現實參照：粉灰的砂岩方石牆（佛羅倫斯 Pietra Serena 灰藍石＋粉紅砂岩），雨後平滑的石面。
4. 原版基準：block/quartz_bricks（平滑磚面＋淡斜邊）、block/smooth_stone；排石用 #98 天空石 paint_sky_stone_ctm
   的 courses／make_sets（128 px＝8×8 格，4 組隨機，格邊 1 px 四組相同），和要接的天空石牆同一套尺度。

四階共用同一張索引圖（同一個排石、同一個斑駁），只換色盤，所以地形用抖動帶混合兩階時，磚縫對得起來。
整格方塊與半磚：連接＋隨機（ctm/cube8、ctm/slab8、ctm/slab8top）；階梯與牆：16 px 單張（同一套畫法，週期 16）。
"""
from __future__ import annotations

import colorsys
import json
import random
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import paint_sky_stone_ctm as K  # noqa: E402

RES = Path('src/main/resources/assets/mcslime')
TEX = RES / 'textures/block'
PREVIEW = Path('build/previews/sky_gradient')
SHEET = Path('docs/collab/models_review/labyrinth_l6/sky_paving/flat_gradient_clouds.png')
DRY = '--dry-run' in sys.argv
B = 'mcslime:block/'

# (方塊, 目標平均色, 暗部色相, 亮部色相, 暗部 S, 亮部 S)
TONES = [
    ('labyrinth_cream_brick', '#c4cbd6', 224, 210, .14, .05),   # 0 地面：淺灰藍（不畫粉色）
    ('labyrinth_dusk_brick', '#c8c2d0', 258, 278, .12, .05),    # 1 灰紫
    ('labyrinth_rose_brick', '#d0c0c6', 326, 346, .13, .07),    # 2 淡粉灰
    ('labyrinth_blush_brick', '#d2b4c0', 322, 344, .21, .12),   # 3 頂：牆的粉奶油
]
# 0 橫縫、1 直縫（K.paint 的 hjoint=0／vjoint=1）→ 2~6 磚身 → 7 受光邊。磚縫只比磚身暗一點（平滑、不搶眼）。
PROFILE = [.68, .75, .815, .875, .93, .98, 1.035, 1.09]


def hsv(h, s, v):
    r, g, b = colorsys.hsv_to_rgb((h % 360) / 360, s, v)
    return (round(r * 255), round(g * 255), round(b * 255))


def ramp(tone, hist):
    """8 色：色相、S 由暗到亮漸變；V 依 PROFILE 等比例縮放，讓這張圖的平均明度等於目標。"""
    _, target, h0, h1, s0, s1 = tone
    tv = colorsys.rgb_to_hsv(*[int(target[i:i + 2], 16) / 255 for i in (1, 3, 5)])[2]
    k = tv / (sum(p * n for p, n in zip(PROFILE, hist)) / sum(hist))
    return [hsv(h0 + (h1 - h0) * t / 7, s0 + (s1 - s0) * t / 7, min(.97, PROFILE[t] * k)) for t in range(8)]


def levels(off):
    """石塊本體只用 3~5 三個很近的色調；off 只改哪一個佔多數（和步道 paint_sky_paving.py 同一個做法）。"""
    return {-1: (3, 3, 4), 0: (3, 4, 5), 1: (4, 5, 5)}[max(-1, min(1, off))]


def grain(idx, seed, p, keep=None):
    """石塊本體裡加很淡的 2 px 橫向小簇（3~5 之間差一階），平面不死平也不會變成斑點；keep（格邊）不動。"""
    rnd = random.Random(seed)
    n = idx.shape[0]
    for y in range(n):
        for x in range(n - 1):
            a, b = idx[y, x], idx[y, x + 1]
            if a == b and 3 <= a <= 5 and rnd.random() < p and (keep is None or not (keep[y, x] or keep[y, x + 1])):
                c = a + rnd.choice((-1, 1))
                if 3 <= c <= 5:
                    idx[y, x] = idx[y, x + 1] = c
    K.undither(idx, keep)


def big_sets():
    """128 px：層高 16／24／32 px（大塊方石，和步道同一個尺度），石長 16~48 px；每塊整體略亮／略暗（off）。"""
    for seed in range(981, 1200):                        # 使用者：「牆面…也要改成大片的方塊」→ 和步道同一個尺度
        rnd = random.Random(seed)                         # 16／24／32 的列高要剛好排滿 128 px：換種子直到排得下
        try:
            st = K.courses(rnd, (16, 24, 32), (3, 4, 2), 16, 48, gap=8)
            break
        except IndexError:
            continue
    for s in st:
        s.off = rnd.choice((0, 0, 0, 1, -1))
    sets = K.make_sets(st, 98, levels, vjoint=1, hjoint=0, split_p=0.3, fine_w=0.72, micro=1.0)
    for k, idx in enumerate(sets):
        grain(idx, 990 + k, 0.26, keep=K.RING if k else None)
    return sets


def single16():
    saved = (K.N, K.RING, K.vnoise)
    orig = K.vnoise
    try:
        K.N = 16
        K.RING = K.ring()
        K.vnoise = lambda s, cell: orig(s, min(cell, 8))
        rnd = random.Random(986)
        st = K.courses(rnd, (8,), (1,), 16, 16, gap=6)       # 兩層、每層一條直縫（錯開），遠看和大圖一樣
        for s in st:
            s.off = rnd.choice((0, 0, 1, -1))
        idx = K.paint(st, 987, levels, vjoint=1, hjoint=0, fine_w=0.6, micro=0.5)
        K.undither(idx)
        grain(idx, 989, 0.26)
        return idx
    finally:
        K.N, K.RING, K.vnoise = saved


def to_img(idx, pal):
    a = np.array(pal, np.uint8)[idx]
    return Image.fromarray(np.concatenate([a, np.full(idx.shape + (1,), 255, np.uint8)], 2), 'RGBA')


def maps(name):
    return [{'side': B + f'{name}_ctm' + ('' if k == 0 else f'_v{k}'), 'top': B + f'{name}_ctm' + ('' if k == 0 else f'_v{k}'),
             'bottom': B + f'{name}_ctm' + ('' if k == 0 else f'_v{k}')} for k in range(K.SETS)]


def tiled(name, template):
    return {'type': 'mcslime:position_tiled', 'size': K.T, 'template': B + 'ctm/' + template, 'maps': maps(name)}


def json_files(name):
    """只換整格方塊與半磚的 blockstate；階梯、牆、物品、單張模型沿用（都指向 16 px 單張 <name>.png）。"""
    return {
        f'blockstates/{name}.json': {'variants': {'': tiled(name, 'cube8')}},
        f'blockstates/{name}_slab.json': {'variants': {'type=bottom': tiled(name, 'slab8'), 'type=top': tiled(name, 'slab8top'),
                                                       'type=double': tiled(name, 'cube8')}},
    }


def face(big, u, v):
    return big.crop((u * 16, v * 16, u * 16 + 16, v * 16 + 16))


def gradient_wall(imgs, cols=12, rows=16):
    """和遊戲同一個取塊（南面：u=x, v=-y），每 4 格一階，交界抖動。"""
    im = Image.new('RGBA', (cols * 16, rows * 16))
    rnd = random.Random(5)
    for j in range(rows):
        y = rows - 1 - j
        for i in range(cols):
            f = y / 4.0 - 0.5 + (rnd.random() - 0.5) * 0.9
            t = max(0, min(3, round(f)))
            k = rnd.randrange(K.SETS)
            im.alpha_composite(face(imgs[t][k], i % K.T, (-y) % K.T), (i * 16, j * 16))
    return im


def main():
    sets = big_sets()
    one = single16()
    hist = np.bincount(np.concatenate([s.ravel() for s in sets]), minlength=8)
    out, imgs, files = {}, [], {}
    for tone in TONES:
        name = tone[0]
        pal = ramp(tone, hist)
        big = [to_img(s, pal) for s in sets]
        imgs.append(big)
        for k, im in enumerate(big):
            out[f'{name}_ctm' + ('' if k == 0 else f'_v{k}')] = im
        out[name] = to_img(one, pal)
        files.update(json_files(name))
        avg = np.asarray(big[0])[..., :3].reshape(-1, 3).mean(0)
        print('%s 平均 #%02x%02x%02x（目標 %s）' % (name, *[int(v) for v in avg], tone[1]))
    PREVIEW.mkdir(parents=True, exist_ok=True)
    wall = gradient_wall(imgs)
    clouds = [Image.open(TEX / f'labyrinth_cloud_{n}_ctm.png').convert('RGBA') for n in ('white', 'mist', 'shade')]
    sheet = Image.new('RGBA', (wall.width + 8 + 128 + 8 + 16 * 4, 256), (40, 44, 60, 255))
    sheet.alpha_composite(wall, (0, 0))
    for k, c in enumerate(clouds):
        sheet.alpha_composite(c, (wall.width + 8, k * 64)); sheet.alpha_composite(c, (wall.width + 8 + 64, k * 64))
    x = wall.width + 8 + 128 + 8
    for t, tone in enumerate(TONES):                          # 右邊：各階的 16 px 單張（階梯、牆用）
        for j in range(4):
            sheet.alpha_composite(out[tone[0]], (x + t * 16, (15 - (t * 4 + j)) * 16))
    big3 = sheet.resize((sheet.width * 3, sheet.height * 3), Image.NEAREST)
    big3.save(PREVIEW / 'sky_gradient.png')
    if DRY:
        for n, im in out.items():
            im.save(PREVIEW / f'{n}.png')
        print(f'（dry-run）預覽 {PREVIEW}')
        return
    SHEET.parent.mkdir(parents=True, exist_ok=True)
    big3.save(SHEET)
    for n, im in out.items():
        im.save(TEX / f'{n}.png')
    for p, d in files.items():
        (RES / p).write_text(json.dumps(d, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
    gone = 0
    for tone in TONES:                                         # 舊的 v1／v2 隨機變體（換成連接＋隨機後用不到）
        for v in ('_v1', '_v2'):
            for p in (TEX / f'{tone[0]}{v}.png', RES / f'models/block/{tone[0]}{v}.json'):
                if p.exists():
                    p.unlink(); gone += 1
    print(f'寫入 貼圖 {len(out)} 張、blockstate {len(files)} 個，刪掉舊變體 {gone} 個；對照圖 {SHEET}')


if __name__ == '__main__':
    main()
