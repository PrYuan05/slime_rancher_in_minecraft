#!/usr/bin/env python3
"""熔岩區出口門的磚：labyrinth_ember_brick（2026-12-13，L1 #103 的需求）。

使用者核准夢境出口門用淡紫磚（約 H259 S.16 V.80，霧紫灰），要其他區的門也一樣：同一個亮度、低飽和，只換色相。
熔岩區沒有這個亮度的磚（wine 太暗），所以新增一組暖灰桃色的磚。

繪製前設定卡：
1. 是什麼：熔岩區出口門的門框與門柱，切割過的平整方石，在鮭魚色霧（0xE48A76）裡和夢境門的淡紫磚同一個亮度。
2. 特性：啞光、低飽和（S 約 .15）、V 約 .80；8／16 px 平整方石大小不一，左上斜角受光、右下陰影。
3. 現實參照：淺色的粉灰凝灰岩（Rhyolite tuff）、褪色的陶土色砂岩。
4. 原版基準：block/tuff_bricks、block/quartz_bricks；排石和 labyrinth_lilac_brick 完全一樣（同一個 LAYOUTS['lilac']），
   只換色盤，所以兩扇門的磚形相同。

色盤（8 色，索引角色同 paint_lab_bricks_ctm.py）：色相暗→亮 352°→40°（暗部往冷、往紫紅，亮部往暖、往橘黃），
S .20→.12，V .55→.93；石面（3~5）平均約 H24 S.15 V.80。
方塊：本體（連接＋隨機，128 px 4 組）＋階梯、半磚、牆（16 px 單張），模型與 blockstate 照 labyrinth_lilac_brick 那一組改名。
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import paint_lab_bricks_ctm as L  # noqa: E402

hsv = L.hsv
NAME = 'labyrinth_ember_brick'
SRC = 'labyrinth_lilac_brick'
L.RAMPS['ember'] = [hsv(352, .20, .55), hsv(2, .19, .62), hsv(12, .175, .70), hsv(20, .16, .76), hsv(24, .15, .80),
                    hsv(28, .14, .84), hsv(34, .13, .89), hsv(40, .12, .93)]


def build():
    tex, files = {}, {}
    sets = L.big_sets('lilac', 'ember')
    maps = []
    for k, im in enumerate(sets):
        n = L.tex_name(NAME, 'ctm', k)
        tex[n] = im
        maps.append({'side': L.B + n, 'top': L.B + n, 'bottom': L.B + n})
    tex[NAME] = L.single16('lilac', 'ember')
    files[f'blockstates/{NAME}.json'] = {'variants': {'': {'type': 'mcslime:position_tiled', 'size': 8,
                                                           'template': 'mcslime:block/ctm/cube8', 'maps': maps}}}
    for sub in ('blockstates', 'models/block', 'items'):
        for f in sorted((L.RES / sub).glob(SRC + '*.json')):
            rel = f'{sub}/{f.name.replace(SRC, NAME)}'
            if rel not in files:
                files[rel] = json.loads(f.read_text(encoding='utf-8').replace(SRC, NAME))
    return tex, files


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    tex, files = build()
    face = np.asarray(tex[L.tex_name(NAME, 'ctm', 0)])[..., :3].reshape(-1, 3).mean(0)
    import colorsys
    h, s, v = colorsys.rgb_to_hsv(*(face / 255))
    print('平均 #%02x%02x%02x  H%.0f S%.2f V%.2f' % (*[int(x) for x in face], h * 360, s, v))
    L.PREVIEW.mkdir(parents=True, exist_ok=True)
    lil = [L.Image.open(L.TEX / f'{L.tex_name(SRC, "ctm", k)}.png').convert('RGBA') for k in range(4)]
    emb = [tex[L.tex_name(NAME, 'ctm', k)] for k in range(4)]
    a, b = L.wall_preview(lil), L.wall_preview(emb)
    sheet = L.Image.new('RGBA', (a.width + b.width + 8, a.height), (30, 30, 36, 255))
    sheet.alpha_composite(a, (0, 0)); sheet.alpha_composite(b, (a.width + 8, 0))
    sheet.resize((sheet.width * 2, sheet.height * 2), L.Image.NEAREST).save(L.PREVIEW / 'ember_vs_lilac.png')
    if '--dry-run' in sys.argv:
        for n, im in tex.items():
            im.save(L.PREVIEW / f'{n}.png')
        print(f'（試跑）貼圖 {len(tex)} 張、JSON {len(files)} 個；預覽 {L.PREVIEW}')
        return
    for n, im in tex.items():
        im.save(L.TEX / f'{n}.png')
    for rel, data in files.items():
        p = L.RES / rel
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(json.dumps(data, indent=2, ensure_ascii=False) + chr(10), encoding='utf-8')
    print(f'寫入 貼圖 {len(tex)} 張、JSON {len(files)} 個；預覽 {L.PREVIEW}')


if __name__ == '__main__':
    main()
