#!/usr/bin/env python3
"""路線 A（M2）Ember Valley 與 Powderfall 地表方塊貼圖。共用 M1 的 paint_route_a_rf.py 工具（ramp／linmap／transform）。

材質設定卡（Step 0）
- ember_clay_orange / _red / _yellow：Ember 峽谷的分層岩壁。現實參照：張掖丹霞的砂泥岩層、亞利桑那紅岩（啞光、細粒、
  雨水磨圓）。原版基準：block/sandstone（側面本身就是水平沉積層）。橙紅黃三塊並排疊成帶狀岩壁。
- ember_boulder_rock / _dark：盆地台地上一疊疊圓潤紫灰巨岩。現實參照：風化安山岩球狀剝落。原版基準：block/calcite。
- ember_ash_rock：西側火山的深灰紫火山灰岩（取代黑石、玄武岩）。深色材質分流 1（無彩亮部 → 冷色暗部）。
  現實參照：熔結凝灰岩。原版基準：block/tuff（細碎圓簇）。
- ember_red_shrub：火山樹與灌木的紅色樹冠（不透明整塊葉叢）。現實參照：紅葉石楠。原版基準：block/oak_leaves（剪影上色，空隙填次暗色）。
- ember_teal_tuft：Ember 北側青綠草地上的短草叢（交叉植物，取代扭曲菌絲）。原版基準：block/short_grass（灰階剪影）。
- ruby_grass_block：Powderfall 溫泉綠洲的紅寶石草（不染色，直接畫紅）。頂面骨架 moss_block（比 grass_block_top 噪點少）；側面是 sr2_soil
  加上 grass_block_side_overlay 剪影的紅草邊。
- sr2_snow：Powderfall 的雪（帶青的淡藍 #9CD4DE）。原版基準：block/calcite（block/snow 噪點太細，線性對應後變成斜紋；calcite 的大圓簇像被風吹平的雪面）。
- sr2_glacier_ice：冰川冰（偏青）。原版基準：block/packed_ice。

這些都是新檔；寫入前若檔案已存在會先備份到 .texture_backups/2026-12-08_route_a_m2/。預覽：build/previews/route_a_m2.png。
用法（專案根目錄）：python -I docs/art_spec_v7/terrain/paint_route_a_m2.py [--dry-run]
"""
from __future__ import annotations

import importlib.util
import shutil
import sys
from pathlib import Path

from PIL import Image

_spec = importlib.util.spec_from_file_location('rf', Path(__file__).with_name('paint_route_a_rf.py'))
rf = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(rf)

OUT = rf.OUT
BACKUP = Path('.texture_backups/2026-12-08_route_a_m2')
DRY = '--dry-run' in sys.argv


def layered(skeleton, base, v_lo, v_hi, roll, rows=(2, 7, 11), **kw):
    """沉積層岩壁：圓潤簇底，固定 y 列提亮 1 階（層理線），列下方 1 px 降 1 階（層縫陰影）。"""
    pal = rf.ramp(base, 6, v_lo, v_hi, **kw)
    im = rf.linmap(rf.transform(rf.vanilla(skeleton), True, *roll), pal)
    idx = {c: i for i, c in enumerate(pal)}
    for y in rows:
        for x in range(16):
            if (x * 7 + y * 3) % 11 == 0:
                continue   # 層理線斷斷續續，避免平鋪時一條直線
            c = im.getpixel((x, y))[:3]
            i = idx.get(c, 3)
            im.putpixel((x, y), pal[min(5, i + 1)] + (255,))
            c2 = im.getpixel((x, (y + 1) % 16))[:3]
            j = idx.get(c2, 3)
            im.putpixel((x, (y + 1) % 16), pal[max(0, j - 1)] + (255,))
    return im


def surface_g(skeleton, base, v_lo, v_hi, roll, n=6, gamma=0.7, **kw):
    """rf.surface 加上明度 gamma：骨架偏暗（moss_block、packed_ice）時把分布往中間調提，讓固有色（中階）成為最大宗，
    暗階只留在縫隙。"""
    pal = rf.ramp(base, n, v_lo, v_hi, **kw)
    src = rf.transform(rf.vanilla(skeleton), True, *roll)
    lums = sorted(rf.lum(src.getpixel((x, y))) for y in range(16) for x in range(16))
    lo, hi = lums[4], lums[-5]
    out = src.copy()
    for y in range(16):
        for x in range(16):
            t = min(1.0, max(0.0, (rf.lum(src.getpixel((x, y))) - lo) / max(1e-6, hi - lo))) ** gamma
            out.putpixel((x, y), pal[min(n - 1, int(t * n))] + (255,))
    return out


def plant(skeleton, base, v_lo, v_hi, flip=True, **kw):
    """灰階剪影植物：只重上不透明像素的顏色，透明度保留。"""
    src = rf.vanilla(skeleton)
    if flip:
        src = src.transpose(Image.FLIP_LEFT_RIGHT)
    pal = rf.ramp(base, 5, v_lo, v_hi, **kw)
    pts = [(x, y) for y in range(16) for x in range(16) if src.getpixel((x, y))[3] > 0]
    ls = sorted(rf.lum(src.getpixel(p)) for p in pts)
    lo, hi = ls[len(ls) // 50], ls[-1 - len(ls) // 50]
    out = Image.new('RGBA', (16, 16))
    for x, y in pts:
        t = min(1.0, max(0.0, (rf.lum(src.getpixel((x, y))) - lo) / max(1e-6, hi - lo)))
        out.putpixel((x, y), pal[min(4, int(t * 5))] + (src.getpixel((x, y))[3],))
    return out


def grass_side(soil: Image.Image, base, v_lo, v_hi) -> Image.Image:
    """sr2_soil 側面加上原版 grass_block_side_overlay 的草邊剪影，草邊依 overlay 明度上色。"""
    ov = rf.vanilla('grass_block_side_overlay')
    pal = rf.ramp(base, 5, v_lo, v_hi)
    out = soil.copy()
    pts = [(x, y) for y in range(16) for x in range(16) if ov.getpixel((x, y))[3] > 0]
    ls = sorted(rf.lum(ov.getpixel(p)) for p in pts)
    lo, hi = ls[0], ls[-1]
    for x, y in pts:
        t = min(1.0, max(0.0, (rf.lum(ov.getpixel((x, y))) - lo) / max(1e-6, hi - lo)))
        out.putpixel((x, y), pal[min(4, int(t * 5))] + (255,))
    return out


def recolor_ring(img: Image.Image, src_cols, dst_cols) -> Image.Image:
    out = img.copy()
    m = {a: b for a, b in zip(src_cols, dst_cols)}
    for y in range(16):
        for x in range(16):
            c = out.getpixel((x, y))[:3]
            if c in m:
                out.putpixel((x, y), m[c] + (255,))
    return out


TEAL = [(150, 226, 214), (72, 190, 178), (44, 132, 140)]   # guide beacon ring colours (light, mid, dark)


def booster_item() -> Image.Image:
    """16x16 物品：橘銅色推進器罐（左上受光、1 px 冷褐外框、右下最暗），底部噴口與一小段青白火焰。"""
    pal = {'o': (74, 40, 44), 'O': (52, 30, 40), 'd': (150, 74, 46), 'm': (206, 112, 58), 'l': (238, 160, 92),
           'h': (252, 214, 150), 'g': (92, 96, 112), 'G': (140, 146, 164), 'f': (150, 236, 226), 'F': (226, 252, 244)}
    rows = [
        '................',
        '......oooo......',
        '.....oGGgGo.....',
        '.....ogggGo.....',
        '....oohllmoo....',
        '....ohllmmdo....',
        '....ohlmmmdo....',
        '....olmmmddo....',
        '....olmmmddo....',
        '....olmmdddo....',
        '....oOmmdddO....',
        '.....ogGgGO.....',
        '......oGgO......',
        '......fFFf......',
        '.......Ff.......',
        '................',
    ]
    im = Image.new('RGBA', (16, 16))
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch in pal:
                im.putpixel((x, y), pal[ch] + (255,))
    return im


def build() -> dict[str, Image.Image]:
    out = {}
    warm = dict(cold_target=330, cold=18)
    # 原版砂岩側面本身就是水平沉積層（頂蓋層＋圓潤碎屑），比 calcite 的斜向簇更像分層岩壁
    out['ember_clay_orange'], _ = rf.surface('sandstone', '#d8844a', 0.60, 0.82, (5, 1), n=6, **warm)
    out['ember_clay_red'], _ = rf.surface('sandstone', '#c2553f', 0.48, 0.72, (11, 6), n=6, **warm)
    out['ember_clay_yellow'], _ = rf.surface('sandstone', '#e3b55a', 0.66, 0.88, (2, 11), n=6, cold_target=20, cold=14)
    out['ember_boulder_rock'], _ = rf.surface('calcite', '#8c6e92', 0.46, 0.72, (7, 4), n=6)
    out['ember_boulder_rock_dark'], _ = rf.surface('calcite', '#6a5577', 0.34, 0.58, (12, 9), n=6)
    out['ember_ash_rock'], _ = rf.surface('tuff', '#4e4552', 0.22, 0.44, (6, 3), n=6, cold_target=270, cold=16, s_dark=1.3)
    # 不透明葉叢：原版橡樹葉剪影上色，葉間空隙填次暗色（像原版「快速」樹葉），不留透明洞
    leaf = plant('oak_leaves', '#c43a3a', 0.44, 0.80, cold_target=330, cold=18)
    shrub = Image.new('RGBA', (16, 16), rf.ramp('#c43a3a', 5, 0.44, 0.80, cold_target=330, cold=18)[1] + (255,))
    shrub.alpha_composite(leaf)
    out['ember_red_shrub'] = shrub
    out['ember_teal_tuft'] = plant('short_grass', '#3e9e8c', 0.42, 0.80, cold_target=230)
    soil = rf.Image.open(OUT / 'sr2_soil.png').convert('RGBA')
    out['ruby_grass_block_top'] = surface_g('moss_block', '#d6494a', 0.60, 0.84, (3, 9), n=5, gamma=0.6,
                                            cold_target=330, cold=20, s_cap=0.78)
    out['ruby_grass_block_side'] = grass_side(soil, '#d6494a', 0.56, 0.86)
    out['sr2_snow'], _ = rf.surface('calcite', '#9cd4de', 0.80, 0.94, (2, 9), n=5, cold_target=230, cold=10)
    out['sr2_glacier_ice'] = surface_g('packed_ice', '#7fc8d6', 0.60, 0.88, (9, 3), n=6, gamma=0.65, cold_target=235, cold=20)
    # 海霧燈與自製傳送門：嚮導晶標同款淺灰紫岩底座，環／光帶改成霧藍（燈）與紫（傳送門），一眼分得出用途
    light = rf.surface('calcite', '#c3b9cf', 0.60, 0.84, (5, 13), n=6)[0]
    mist = [(214, 238, 246), (150, 204, 228), (96, 150, 190)]
    violet = [(214, 186, 246), (156, 120, 226), (102, 70, 170)]
    out['sea_fog_lamp_top'] = recolor_ring(rf.beacon_top(light), TEAL, mist)
    out['sea_fog_lamp_side'] = recolor_ring(rf.beacon_side(light), TEAL, mist)
    out['home_portal_top'] = recolor_ring(rf.beacon_top(light), TEAL, violet)
    out['home_portal_side'] = recolor_ring(rf.beacon_side(light), TEAL, violet)
    out['item:jetpack_booster'] = booster_item()
    return out


def main():
    imgs = build()
    names = [a for a in sys.argv[1:] if not a.startswith('--')] or list(imgs)
    sheet = Image.new('RGBA', (len(names) * 52, 52), (40, 40, 48, 255))
    for i, n in enumerate(names):
        tile = Image.new('RGBA', (48, 48))
        for ty in range(3):
            for tx in range(3):
                tile.paste(imgs[n], (tx * 16, ty * 16), imgs[n])
        sheet.paste(tile, (i * 52 + 2, 2), tile)
        if DRY:
            continue
        dst = (OUT.parent / 'item' / f'{n[5:]}.png') if n.startswith('item:') else OUT / f'{n}.png'
        if dst.exists():
            BACKUP.mkdir(parents=True, exist_ok=True)
            shutil.copy2(dst, BACKUP / dst.name)
        imgs[n].save(dst)
        print('wrote', dst)
    Path('build/previews').mkdir(parents=True, exist_ok=True)
    sheet.resize((sheet.width * 4, sheet.height * 4), Image.NEAREST).save('build/previews/route_a_m2.png')
    print('preview build/previews/route_a_m2.png')


if __name__ == '__main__':
    main()
