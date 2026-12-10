#!/usr/bin/env python3
"""粉雪崖的 SR2 樹種：紅葉冰杉與岩漿棕櫚（2026-12-10）。

使用者 2026-12-10：SR2 陽光樹液旁邊的樹和模組不一樣，「模組內已經有模組的樹了，請想辦法融合兩邊的（例如樹種與葉子重繪）」。
SR2 雪崖只有兩種樹（從 zoneBluffs_Area2 場景量的顏色）：
  icetree01~04      紅葉冰杉：深梅色細樹幹 #45303d~#523d4a，鮭魚紅針葉一層層往下垂 #6e3647 / #d15a60 / #d96268。
  magmaPalmTree01~03 岩漿棕櫚：灰紫分節樹幹 #4d4a63~#605471（一節節套在一起的葉鞘），綠葉 #363942 / #3f7a57 / #467e5a，
                    葉尖與頂上的果苞轉成暗紅 #793f4a / #84474c / #915e60。
模組原本用 redwood 樹幹＋青綠圓球樹冠和紅色圓灌木；新方塊沿用模組的方塊語言（連接＋隨機 4 組、樹幹頂 4 款截面、
葉子透空），只把樹種和顏色換成 SR2 的。

材質設定卡（Material Brief）
- crimson_spruce_log（側／頂）：紅葉冰杉樹幹。物理：細而直、縱向纖維樹皮，啞光。現實參照：西部紅柏（Thuja plicata）
  一條條剝落的縱向樹皮，換成 SR2 的深梅色。原版基準：spruce_log（借縱向溝紋骨架，色階重映射）。
- crimson_spruce_leaves：紅葉冰杉針葉。物理：成簇往下斜的細針葉，簇之間透空。現實參照：秋天的落羽杉／紅葉日本柳杉
  的羽狀針葉。原版基準：spruce_leaves（只借透空比例）；畫法用 island_gens.lobes 的細長斜葉。
- magma_palm_log（側／頂）：岩漿棕櫚樹幹。物理：一節一節往上套的葉鞘，每節上緣亮、下緣被上一節蓋住而暗，相鄰欄
  錯開 1 px。現實參照：加那利海棗（Phoenix canariensis）菱形葉鞘疤的樹幹，換成 SR2 的灰紫。原版基準：jungle_log
  （只借節的密度）；和 ev_palm_log 同一套畫法，所以兩種棕櫚看得出是親戚。
- magma_palm_leaves：岩漿棕櫚的綠葉。物理：羽狀複葉，細長小葉斜向排列，葉間透空。現實參照：椰子樹羽狀葉。
  原版基準：jungle_leaves；和 ev_palm_leaves 同一套細長斜葉參數，色階換成 SR2 偏灰的墨綠。
- magma_palm_frond_tip：葉尖與頂上果苞的暗紅色葉。物理同上，色階暗紅。現實參照：紅頂棕櫚（Cyrtostachys renda）
  的紅色葉鞘。

用法（worktree 根目錄）：python -I docs/art_spec_v7/terrain/paint_powderfall_sr2_trees.py [--dry]
寫入前先備份到 .texture_backups/2026-12-10_powderfall_sr2_trees/。預覽：build/previews/powderfall_sr2_trees.png。
"""
from __future__ import annotations

import importlib.util
import random
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import ctm_core as C  # noqa: E402
import island_gens as G  # noqa: E402

_argv, sys.argv = sys.argv, [sys.argv[0], 'powderfall', '--dry']   # the shared painter reads argv at import
_spec = importlib.util.spec_from_file_location('pic', HERE / 'paint_island_connected.py')
pic = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(pic)
_spec = importlib.util.spec_from_file_location('rf', HERE / 'paint_route_a_rf.py')
rf = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(rf)
sys.argv = _argv

DRY = '--dry' in sys.argv
W = C.Writer(Path('.texture_backups/2026-12-10_powderfall_sr2_trees'), DRY)
P = C.hs

SPECS = {
    'crimson_spruce_leaves': dict(kind='leaves', seed=617, pal=P(['#5c2436', '#94394b', '#bc4b56', '#d25a62', '#e06b6f', '#ec8a85'], 330, warm=3.0),
                                  gen=G.lobes(count=250, r=(1.0, 1.5), elong=2.4, angle=.95, tilt=.3, holes=.22, veins=50)),
    'magma_palm_leaves': dict(kind='leaves', seed=612, pal=P(['#1f3033', '#2a4440', '#355c4c', '#3f7a57', '#4f925f', '#6aab6c'], 200),
                              gen=G.lobes(count=230, r=(1.2, 1.8), elong=2.6, angle=.55, tilt=.35, holes=.24, veins=60)),
    'magma_palm_frond_tip': dict(kind='leaves', seed=613, pal=P(['#3a1a26', '#51242f', '#69313c', '#7f3f47', '#925053', '#a8686a'], 330, warm=3.0),
                                 gen=G.lobes(count=230, r=(1.2, 1.8), elong=2.6, angle=.55, tilt=.35, holes=.24, veins=60)),
    'crimson_spruce_log': dict(kind='log', seed=621, pal=['#2c1b27', '#382331', '#45303d', '#523b48', '#644b58', '#7a5f6b'],
                               top=dict(rings=4, bark=(0, 1), wood=(2, 3, 4, 5), square=.5)),
    'magma_palm_log': dict(kind='log', seed=622, pal=['#3a3850', '#454259', '#504c66', '#5c5672', '#69617e', '#7b7090'],
                           top=dict(bark=(0, 1), wood=(2, 3, 4, 5), fibrous=True, cracks=0)),
}


def spruce_side() -> Image.Image:
    """Western-red-cedar strips: the vanilla spruce_log furrows remapped onto the SR2 plum."""
    side, _ = rf.surface('spruce_log', '#4f3844', 0.16, 0.40, (5, 0), n=6, warm=8.0, cold=18.0, cold_target=330.0)
    return side


def palm_side() -> Image.Image:
    """Stacked leaf sheaths, 4 px a ring: lit upper lip, body, the shadow under the next sheath; columns of 3 share a ring
    height and neighbours shift a row, like ev_palm_log, so the two palms read as kin."""
    pal = [C.hx(h) for h in ('#3a3850', '#484560', '#555168', '#625b77', '#716886', '#837899')]
    out = Image.new('RGBA', (16, 16))
    for x in range(16):
        off = (x // 3) % 2
        for y in range(16):
            k = (y + off) % 4            # 0 lip, 1-2 body, 3 shadow under the sheath above
            i = (5, 3, 2, 0)[k]
            if k == 2 and (x * 7 + y * 3) % 5 == 0:
                i = 1                    # a darker fibre in the body, short runs only
            if k == 0 and x % 3 == 2:
                i = 4                    # the lip rolls off at the column edge
            out.putpixel((x, y), pal[i] + (255,))
    return out


def main():
    results = {n: pic.build(n, s) for n, s in SPECS.items()}
    results['crimson_spruce_log']['small']['crimson_spruce_log'] = spruce_side()
    results['magma_palm_log']['small']['magma_palm_log'] = palm_side()
    lines = []
    for n, r in results.items():
        lines += r['lines']
        if not DRY:
            pic.W = W
            pic.write(n, r)
            # the log's own base model (cube_column); the _v1.._v3 ones come from build()
            if n.endswith('_log'):
                W.json(C.MODELS / f'{n}.json', {'parent': 'minecraft:block/cube_column',
                                                 'textures': {'side': f'mcslime:block/{n}', 'end': f'mcslime:block/{n}_top'}})
            else:
                W.json(C.MODELS / f'{n}.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'mcslime:block/{n}'},
                                                 'render_type': 'minecraft:cutout'})
    # preview: each block's 4 big maps + its 16 px, on snow-blue so the holes read like in the world
    tiles = []
    for n, r in results.items():
        row = [im for t in r['maps'].values() for im in t] + list(r['small'].values())
        tiles.append((n, row))
    wmax = max(sum(im.width + 4 for im in row) for _, row in tiles)
    sheet = Image.new('RGBA', (wmax + 4, sum(68 for _ in tiles) + 4), (196, 214, 236, 255))
    y = 4
    for _, row in tiles:
        x = 4
        for im in row:
            sheet.alpha_composite(im if im.width == 64 else im.resize((64, 64), Image.NEAREST), (x, y))
            x += 68
        y += 68
    Path('build/previews').mkdir(parents=True, exist_ok=True)
    sheet.resize((sheet.width * 3, sheet.height * 3), Image.NEAREST).save('build/previews/powderfall_sr2_trees.png')
    print('\n'.join(lines))
    print('preview build/previews/powderfall_sr2_trees.png')


if __name__ == '__main__':
    main()
