#!/usr/bin/env python3
"""熔岩深處的暖色洞穴岩：sr2_soft_rock_ember／sr2_soft_rock_ember_light（2026-12-13，迷宮 #93 第 12 輪）。

使用者：「熔岩區的整體色調照 sr2 走」：暖橘粉、明亮，不要紫。原本迷宮熔岩區的洞穴岩借用彩虹原野的
sr2_soft_rock（平均 #8E8BAB）／_light（#B2AECA），看起來是丁香灰。水道還要用那兩種，所以另開兩個新方塊。

繪製前設定卡：
1. 是什麼：熔岩深處洞穴的軟岩壁與岩柱（SR2 Ember Valley／Lava Depths 的圓鈍麵包岩），被熔岩照成鮭魚粉。
2. 特性：啞光軟岩，水平波浪層理，風化凹洞；柔和窄跨度，只有最深的縫帶一點淡紫（SR2 熔岩光照不到的地方）。
3. 現實參照：風化的粉紅流紋凝灰岩（Pink tuff，例：卡帕多奇亞的玫瑰谷）、被夕陽照的紅砂岩層。
4. 原版基準：block/calcite（低對比的淺色軟岩）、block/tuff（凝灰岩的層理）；結構沿用 sr2_soft_rock 的
   strata64 層理（4×4 連接材質）與 16 px strata，只換色階和種子。

SR2 截圖取色（f_032／034／035，熔岩光照的岩面）：中間調 (158,47,78)、亮部 (240,130,110)、H 335~350。
Minecraft 沒有區域的彩色光，只有霧（L1 設成 0xE48A76），所以貼圖本身要亮、飽和度比 SR2 實機低一些（SR2 的
強飽和多半是光，不是岩石本色），亮部往橘桃色走，暗部往淡紫走。

用法（worktree 根目錄）：python -I docs/art_spec_v7/terrain/paint_ember_rock.py [--dry]
寫入：textures/block/<name>.png（16 px：物品圖示、粒子）、<name>_ctm.png（64 px）、ctm 模型 16 個、blockstate、
方塊模型、物品模型。新方塊，沒有舊貼圖要備份。
"""
from __future__ import annotations

import colorsys
import json
import random
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import paint_rf_repaint as P  # noqa: E402
import paint_rf_connected as RC  # noqa: E402

TEX = Path('src/main/resources/assets/mcslime/textures/block')
MODELS = Path('src/main/resources/assets/mcslime/models/block')
STATES = Path('src/main/resources/assets/mcslime/blockstates')
ITEMS = Path('src/main/resources/assets/mcslime/items')
PREVIEW = Path('build/previews/ember_rock.png')
DRY = '--dry' in sys.argv


def hsv(h, s, v):
    r, g, b = colorsys.hsv_to_rgb((h % 360) / 360, s, v)
    return '#%02x%02x%02x' % (round(r * 255), round(g * 255), round(b * 255))


# 0 最深的縫（淡紫）→ 5 亮唇（桃橘）。層的本體是 2／3。
EMBER = [hsv(330, .32, .50), hsv(345, .38, .64), hsv(355, .38, .75), hsv(2, .37, .83),
         hsv(10, .33, .90), hsv(18, .28, .95)]
EMBER_LIGHT = [hsv(332, .26, .60), hsv(346, .29, .73), hsv(354, .28, .82), hsv(0, .27, .88),
               hsv(8, .24, .93), hsv(16, .20, .97)]

BLOCKS = {
    'sr2_soft_rock_ember': dict(ramp=EMBER, s16=dict(seed=21), grain16=[(1, 18), (-1, 17)], grain64=[(1, 200), (-1, 180)],
                                s64=dict(seed=211)),
    'sr2_soft_rock_ember_light': dict(ramp=EMBER_LIGHT, grain16=[(1, 13), (-1, 13)], grain64=[(1, 260), (-1, 260)], s16=dict(seed=22, bounds=(2, 7, 12), amp=1.0, extra_runs=12),
                                      s64=dict(seed=212, n_lines=7, amp=1.6, pockets=5)),
}


def textures() -> dict[str, Image.Image]:
    out = {}
    for name, b in BLOCKS.items():
        kw16 = dict(b['s16']); seed16 = kw16.pop('seed')
        kw64 = dict(b['s64']); seed64 = kw64.pop('seed')
        rng = random.Random(seed16 * 7 + 1)
        i16 = P.strata(seed16, **kw16)
        RC.grain(rng, i16, b['grain16'], size=(2, 3), rows=(1, 1))      # 微差副色：一階亮／暗的短橫條
        out[name] = P.render(P.deorphan(i16, keep=(0,)), b['ramp'])
        i64 = RC.strata64(seed64, **kw64)
        RC.grain(rng, i64, b['grain64'], size=(2, 3), rows=(1, 2))
        out[name + '_ctm'] = P.edge_roll(P.render(P.deorphan(i64, keep=(0,)), b['ramp']))
    return out


def json_files() -> dict[Path, dict]:
    T = RC.T
    files: dict[Path, dict] = {}
    for name in BLOCKS:
        for i in range(T * T):
            files[MODELS / 'ctm' / f'{name}_{i}.json'] = {'parent': f'mcslime:block/ctm/tile{T}_{i}',
                                                         'textures': {'all': f'mcslime:block/{name}_ctm'}}
        files[STATES / f'{name}.json'] = {'variants': {'': {
            'type': 'mcslime:position_tiled', 'size': T,
            'tiles': [{'model': f'mcslime:block/ctm/{name}_{i}'} for i in range(T * T)]}}}
        files[MODELS / f'{name}.json'] = {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'mcslime:block/{name}'}}
        files[ITEMS / f'{name}.json'] = {'model': {'type': 'minecraft:model', 'model': f'mcslime:block/{name}'}}
    return files


def preview(tex: dict[str, Image.Image]):
    """左：新的兩種各 8×4 格連接牆（上淺下主，像熔岩區的岩壁）；右：舊的丁香灰岩同樣排法，對照用。"""
    def wall(name, w, h):
        big = tex.get(name + '_ctm') or Image.open(TEX / f'{name}_ctm.png').convert('RGBA')
        im = Image.new('RGBA', (w * 16, h * 16))
        for y in range(0, h * 16, 64):
            for x in range(0, w * 16, 64):
                im.alpha_composite(big, (x, y))
        return im
    W, H = 8, 4
    sheet = Image.new('RGBA', (W * 16 * 2 + 8, H * 16 * 2 + 40), (30, 28, 34, 255))
    sheet.alpha_composite(wall('sr2_soft_rock_ember_light', W, H), (0, 0))
    sheet.alpha_composite(wall('sr2_soft_rock_ember', W, H), (0, H * 16))
    sheet.alpha_composite(wall('sr2_soft_rock_light', W, H), (W * 16 + 8, 0))
    sheet.alpha_composite(wall('sr2_soft_rock', W, H), (W * 16 + 8, H * 16))
    for i, n in enumerate(('sr2_soft_rock_ember', 'sr2_soft_rock_ember_light')):
        sheet.alpha_composite(tex[n].resize((32, 32), Image.NEAREST), (i * 40, H * 32 + 4))
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    sheet.resize((sheet.width * 4, sheet.height * 4), Image.NEAREST).save(PREVIEW)


def main():
    tex = textures()
    files = json_files()
    preview(tex)
    if DRY:
        print(f'（dry）貼圖 {len(tex)} 張、JSON {len(files)} 個；預覽 {PREVIEW}')
        return
    for k, im in tex.items():
        im.save(TEX / f'{k}.png')
    for p, d in files.items():
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(json.dumps(d, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
    print(f'寫入 貼圖 {len(tex)} 張、JSON {len(files)} 個；預覽 {PREVIEW}')


if __name__ == '__main__':
    main()
