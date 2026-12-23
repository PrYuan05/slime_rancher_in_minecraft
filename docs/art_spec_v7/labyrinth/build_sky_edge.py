"""天空平滑石的牆緣雕線：labyrinth_sky_edge（half=top 亮邊在上緣，half=bottom 在下緣）。

繪製前設定卡
1. 這是什麼：塔牆、平台、門框邊緣那一道磨亮的淺色線（SR2 的 EdgeDecal 貼片）。現在用整排 labyrinth_cream_brick 代替（塔 A 70% 有 1071 格），
   看起來像另外鑲了一圈奶油色磚；SR2 是同一塊石頭，只有邊緣磨亮。
2. 特性：啞光石材。亮邊 3～4 px 高，下緣不規則（照 EdgeDecal 貼圖的波浪邊），底下一道斷續的淺陰影。石縫照原本的牆走。
3. 現實參照：石灰岩階梯和窗台的磨損邊。
4. 原版基準：block/smooth_stone_slab_side（上緣亮、下緣暗的 1～2 px）；底圖就是 labyrinth_sky_smooth 自己的 8×8 格大圖，磚縫和旁邊的牆對得上。

    python -I docs/art_spec_v7/labyrinth/build_sky_edge.py [--check]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import numpy as np  # noqa: E402
from PIL import Image  # noqa: E402

import sky_kit as kit  # noqa: E402

LIGHT, SOFT, SHADE = (np.array([int(h[i:i + 2], 16) for i in (1, 3, 5)], float) for h in ('#efeae9', '#e2dde1', '#b0adb7'))


def edge(sheet, low):
    """The wall's sheet with the worn edge on every row of blocks: along the top, or along the foot (low)."""
    out, rnd = sheet.astype(float).copy(), np.random.default_rng(9 + low)
    for row in range(8):
        deep = np.full(128, 3)                                  # how far down the light goes in each column, in runs
        x = 0
        while x < 128:
            n = int(rnd.integers(4, 13))
            deep[x:x + n] = rnd.choice([2, 3, 3, 3, 4, 5], p=[.16, .24, .24, .16, .14, .06])
            x += n
        for i in range(128):
            for k in range(int(deep[i]) + 1):
                y = 16 * row + (15 - k if low else k)
                if k == deep[i]:                                # the shade under it, broken here and there
                    if (i // 5 * 7 + row * 3) % 4:
                        out[y, i, :3] = 0.45 * out[y, i, :3] + 0.55 * SHADE
                else:
                    out[y, i, :3] = LIGHT if k == 0 or (k == 1 and (i // 6 + row) % 3) else SOFT
    return out.round().astype(np.uint8)


def apart(sheet):
    """大圖的 8 排各自拉開到每 32 px 一排，上下各補 8 px 自己的邊。遊戲在一面的邊界會把貼圖裡隔壁的像素混進來：
    不拉開的話，每一格的下緣都會混到下一排的亮邊，牆中間就出現一條虛線。"""
    lines = np.clip(np.arange(-8, 24), 0, 15)
    return np.concatenate([sheet[16 * row + lines] for row in range(8)])


def template(i):
    """第 i 個窗口：側面取拉開的大圖，上下面照 ctm/cube8 取原本的大圖。"""
    u, v = 2 * (i % 8), 2 * (i // 8)
    side, end = [u, v + 0.5, u + 2, v + 1.5], [u, v, u + 2, v + 2]
    faces = {f: {'uv': end if f in ('up', 'down') else side, 'texture': {'up': '#top', 'down': '#bottom'}.get(f, '#side'), 'cullface': f} for f in ('down', 'up', 'north', 'south', 'west', 'east')}
    return {'parent': 'minecraft:block/block', 'textures': {'particle': '#side'}, 'elements': [{'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': faces}]}


def files():
    block = kit.ASSETS / 'textures' / 'block'
    wall = np.array(Image.open(block / 'labyrinth_sky_smooth_ctm.png').convert('RGBA'))
    import json
    state = json.loads((kit.ASSETS / 'blockstates' / 'labyrinth_sky_smooth.json').read_text(encoding='utf-8'))['variants']['']
    name, out, variants = 'labyrinth_sky_edge', {}, {}
    for low, half in enumerate(('top', 'bottom')):
        sheet = f'{name}{"_low" if low else ""}_ctm'
        out[f'textures/block/{sheet}.png'] = apart(edge(wall, low))
        maps = [{**m, 'side': f'mcslime:block/{sheet}'} for m in state['maps'][:1]]
        variants[f'half={half}'] = {**state, 'template': 'mcslime:block/ctm/cube8pad', 'maps': maps}
    out |= {f'models/block/ctm/cube8pad_{i}.json': template(i) for i in range(64)}
    out[f'blockstates/{name}.json'] = {'variants': variants}
    one = edge(wall, 0)[:16, :16]                               # the item, and what breaks off: one block of it
    out[f'textures/block/{name}.png'] = one
    top = np.array(Image.open(block / 'labyrinth_sky_smooth.png').convert('RGBA'))[:16, :16]
    out[f'textures/block/{name}_top.png'] = top
    out[f'models/block/{name}.json'] = {'parent': 'minecraft:block/cube_column', 'textures': {'side': f'mcslime:block/{name}', 'end': f'mcslime:block/{name}_top'}}
    out[f'items/{name}.json'] = {'model': {'type': 'minecraft:model', 'model': f'mcslime:block/{name}'}}
    return out


if __name__ == '__main__':
    sys.exit(1 if kit.save(files()) and '--check' in sys.argv else 0)
