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

import math

import numpy as np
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


def soft_strata64(seed: int, n_lines=9, amp=2.0, pockets=7, grain=(230, 210)) -> np.ndarray:
    """#102 審查：64 px 大圖要和 16 px 單張同一個尺度（柔和水平層理、2~6 px 的像素簇），不要 1~2 px 的椒鹽雜點。
    和 RC.strata64 同一套層線，但：微紋理只撒少量 3~6 px 的短橫條（原本兩次 grain 共約 960 條）、縫一律是連續的
    一階暗（不再逐格亂跳 0／1）、亮唇是 3~9 px 一段段的（不是逐格 55% 隨機）、最亮階只出現在亮唇的 2~3 px 短段。"""
    S = RC.S
    rng = random.Random(seed)
    idx = np.zeros((S, S), int)
    gap = S / n_lines
    lines, shows = [], []
    for i in range(n_lines):
        base = gap * (i + .5) + rng.uniform(-.8, .8)
        k = rng.choice((1, 1, 2)); a = amp * rng.uniform(.55, 1.0); ph = rng.uniform(0, 6.28); ph2 = rng.uniform(0, 6.28)
        lines.append([int(base + a * math.sin(2 * math.pi * k * x / S + ph) + .5 * math.sin(2 * math.pi * 3 * x / S + ph2)
                          + .7 * math.sin(2 * math.pi * 7 * x / S + ph))
                      for x in range(S)])
        k3 = rng.choice((1, 2)); ph3 = rng.uniform(0, 6.28); cut = rng.uniform(-.4, .2)
        shows.append([math.sin(2 * math.pi * k3 * x / S + ph3) > cut for x in range(S)])
    tones = [rng.choice((2, 3, 3)) for _ in range(n_lines)]
    for i in range(1, n_lines):
        if tones[i] == tones[i - 1] == 2:
            tones[i] = 3
    for x in range(S):
        for y in range(S):
            idx[y, x] = tones[sum(1 for ln in lines if ln[x] <= y) % n_lines]
    RC.grain(rng, idx, [(1, grain[0]), (-1, grain[1])], size=(2, 4), rows=(1, 2), lo=1, hi=4)
    for ln, sh in zip(lines, shows):
        x = 0
        lip = rng.random() < .6
        while x < S:                                      # 亮唇：一段 3~9 px 開、一段 2~6 px 關
            run = rng.randint(2, 6) if lip else rng.randint(2, 5)
            for dx in range(run):
                xx = (x + dx) % S
                if not sh[xx]:
                    continue
                y = ln[xx] % S
                idx[y, xx] = 1
                if lip:
                    idx[(y + 1) % S, xx] = 4
            if lip and run >= 4 and rng.random() < .35:   # 少數長亮唇中間有 2~3 px 的最亮段
                x0 = x + rng.randint(1, run - 3)
                for dx in range(rng.randint(2, 3)):
                    xx = (x0 + dx) % S
                    if sh[xx]:
                        idx[(ln[xx] + 1) % S, xx] = 5
            x += run
            lip = not lip
    for _ in range(pockets):                              # 風化凹洞：暗的洞＋下緣亮唇（SR2 麵包岩的凹痕）
        cx, cy = rng.uniform(0, S), rng.uniform(0, S); rx, ry = rng.uniform(1.8, 3.0), rng.uniform(1.0, 1.5)
        for y in range(S):
            for x in range(S):
                dx, dy = RC.wd(x + .5, cx, S) / rx, RC.wd(y + .5, cy, S) / ry
                e = dx * dx + dy * dy
                if e <= 1:
                    idx[y, x] = 1 if dy < .2 else 2
                elif e <= 1.9 and dy > .5:
                    idx[y, x] = 4
    for _ in range(0):                                    # 短直縫：#102 審查拿掉（散在各處的 1×2 暗直點）
        x = rng.randrange(S); y = rng.randrange(S)
        for i in range(rng.randint(2, 3)):
            idx[(y + i) % S, x] = 0
            idx[(y + i) % S, (x - 1) % S] = max(idx[(y + i) % S, (x - 1) % S], 4)
    idx = P.hshare(idx, rng, 0.4, keep=(0,))
    return P.deorphan(idx, keep=(0,))


def textures() -> dict[str, Image.Image]:
    out = {}
    for name, b in BLOCKS.items():
        kw16 = dict(b['s16']); seed16 = kw16.pop('seed')
        kw64 = dict(b['s64']); seed64 = kw64.pop('seed')
        rng = random.Random(seed16 * 7 + 1)
        i16 = P.strata(seed16, **kw16)
        RC.grain(rng, i16, b['grain16'], size=(2, 3), rows=(1, 1))      # 微差副色：一階亮／暗的短橫條
        out[name] = P.render(P.deorphan(i16, keep=(0,)), b['ramp'])
        i64 = soft_strata64(seed64, **kw64)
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
