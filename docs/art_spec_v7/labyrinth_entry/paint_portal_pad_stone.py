#!/usr/bin/env python3
"""迷宮傳送門腳下的傳送台（story_portal 的 stone=brick、stone=sky 兩種石材）。

材質設定卡（Material Brief）
1. 這是什麼：灰色迷宮傳送門門洞裡的 3×3 踏板。原本和主世界各島共用同一張貼圖（長青苔的暖灰石、四周是草），放在迷宮的石門裡接不起來
   （使用者 2027-01-02：「你檢查一下進入迷宮的傳送門 材質有沒有放對 現在不連貫」）。
2. 特性：和門檻同一種石頭，啞光、窄跨度；黃銅圓環和中央的彩虹光維持原樣，踏板仍然認得出來。沒有青苔和草。
3. 現實參照：嵌了一圈銅線的石砌門檻。
4. 基準：旁邊那塊石頭自己的貼圖。brick＝labyrinth_pale_brick（兩座入口的門框），sky＝labyrinth_sky_smooth（迷宮裡面的門框）。
   側面直接用那張貼圖，所以和門檻是同一面牆；頂面的石色也從那張貼圖取。

圖形沿用 docs/art_spec_v7/terrain/paint_story_portal.py（圖集排法、圓環、翼板、中央），只換石色。哪塊踏板用哪種石材由 StoryPortalBlock.Stone.of 依
傳送門的名字決定，所以已經生成的世界也會自己換過來。

輸出：textures/block/story_portal_<brick|sky>_<active|inactive>.png、對應的 40 個模型、blockstates/story_portal.json（加上 stone）。
用法（專案根目錄）：python -I docs/art_spec_v7/labyrinth_entry/paint_portal_pad_stone.py [--write]
"""
import importlib.util
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path('.')
RES = ROOT / 'src/main/resources/assets/mcslime'
TEX = RES / 'textures/block'
LOOKS = {'brick': ('labyrinth_pale_brick', 'labyrinth_stone_brick'), 'sky': ('labyrinth_sky_smooth', 'labyrinth_sky_smooth')}


def painter():
    spec = importlib.util.spec_from_file_location('sp', ROOT / 'docs/art_spec_v7/terrain/paint_story_portal.py')
    m = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(m)
    return m


def ramp(name, n):
    """n colours from dark to light out of a stone's own texture"""
    a = np.asarray(Image.open(TEX / (name + '.png')).convert('RGB')).reshape(-1, 3) / 255
    c = np.unique(a, axis=0)
    c = c[np.argsort(c @ [.299, .587, .114])]
    return [c[int(round(i * (len(c) - 1) / (n - 1)))] for i in range(n)]


def atlas(look, active):
    sp = painter()
    stone, wing = LOOKS[look]
    s = sp.STONE = ramp(stone, 6)
    sp.WING = [w * .94 for w in ramp(wing, 6)]
    sp.MOSS = [s[2], s[2], s[3], s[3]]                # 原本長青苔的地方：只是磨舊的石頭
    sp.VERD = [sp.CREAM[2]] * 3                       # 銅環不長綠鏽
    face = np.asarray(Image.open(TEX / (stone + '.png')).convert('RGBA'))
    sp.side = lambda active, seed: face
    sp.bottom = lambda seed: face
    return sp, sp.atlas(active)


def main():
    write = '--write' in sys.argv
    prev = Image.new('RGBA', (4 * 396, 384), (34, 34, 40, 255))
    sp = None
    for i, look in enumerate(LOOKS):
        for j, state in enumerate(('active', 'inactive')):
            sp, im = atlas(look, state == 'active')
            prev.alpha_composite(im.resize((384, 384), Image.NEAREST), ((2 * i + j) * 396, 0))
            if not write:
                continue
            im.save(TEX / f'story_portal_{look}_{state}.png')
            for part in sp.PARTS:
                m = sp.model(part, state)
                m['textures'] = {k: f'mcslime:block/story_portal_{look}_{state}' for k in m['textures']}
                (RES / f'models/block/story_portal_{look}_{part}_{state}.json').write_text(json.dumps(m, indent=2) + '\n', encoding='utf-8')
    if write:
        v = {}
        for key, model in sp.blockstate()['variants'].items():
            v[key + ',stone=field'] = model
            for look in LOOKS:
                v[f'{key},stone={look}'] = {'model': model['model'].replace('story_portal_', f'story_portal_{look}_')}
        (RES / 'blockstates/story_portal.json').write_text(json.dumps({'variants': v}, indent=2) + '\n', encoding='utf-8')
    out = ROOT / 'build/previews/story_portal_stone.png'
    out.parent.mkdir(parents=True, exist_ok=True)
    prev.save(out)
    print('preview', out)


if __name__ == '__main__':
    main()
