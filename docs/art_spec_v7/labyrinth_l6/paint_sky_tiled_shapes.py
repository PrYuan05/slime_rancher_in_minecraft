#!/usr/bin/env python3
"""天空區的階梯與牆也接上大塊方石（2026-12-13，使用者：「牆面…也要改成大片的方塊」）。

整格方塊與半磚已經是 position_tiled（128 px 大圖切 8×8 格）。階梯與牆原本用 16 px 單張，
一排階梯或一道矮牆每格都重複同一小塊，和旁邊的大石塊接不上。這支把它們也接上同一張大圖：

- 大圖第 0 組切成 64 張 16 px（textures/block/tiles/<名稱>_<i>.png，i = 列 × 8 + 行）。
- 每個形狀 × 每一格一個模型（models/block/tiles/<名稱>_stairs[_inner|_outer]_<i>、_wall_post|_side|_side_tall_<i>），
  父模型是原版的 stairs／template_wall_*，三個貼圖欄都指向那一格。
- blockstate 的每個 variant（階梯）或 multipart 的每個 apply（牆）換成
  {"type": "mcslime:position_tiled", "size": 8, "tiles": [64 個同旋轉、同 uvlock 的那一格模型]}。
  PositionTiledBlockModel 依方塊世界座標與面的方向挑格（和整格方塊同一個公式），uvlock 讓旋轉過的階梯、牆側
  也是世界對齊，所以一排階梯、一道牆會接著旁邊整格方塊的大石塊連下去。
- 物品模型維持 16 px 單張。

重跑安全：blockstate 已經換過的話，從 tiles[0] 還原原本的 variant 再換一次。要在 paint_sky_gradient.py、
paint_sky_paving.py 之後跑（讀它們寫好的 <名稱>_ctm.png）。
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

from PIL import Image

RES = Path('src/main/resources/assets/mcslime')
TEX = RES / 'textures/block'
B = 'mcslime:block/'
SIZE = 8
DRY = '--dry-run' in sys.argv

TONES = ['labyrinth_cream_brick', 'labyrinth_dusk_brick', 'labyrinth_rose_brick', 'labyrinth_blush_brick']
FAMILIES = {n: ('stairs', 'wall') for n in TONES}
FAMILIES['labyrinth_sky_paving'] = ('stairs',)

STAIRS = {'': 'stairs', '_inner': 'inner_stairs', '_outer': 'outer_stairs'}
WALL = {'_post': 'template_wall_post', '_side': 'template_wall_side', '_side_tall': 'template_wall_side_tall'}


def tile_model(name, kind, suf, i):
    return f'{B}tiles/{name}_{kind}{suf}_{i}'


def wrap(v: dict, name: str, kind: str, shapes: dict) -> dict:
    if v.get('type') == 'mcslime:position_tiled':                 # 已經換過：從第 0 格還原
        v = dict(v['tiles'][0])
        m = v['model'].rsplit('_', 1)[0].replace(B + 'tiles/', B)
        v['model'] = m
    model = v['model']
    base = f'{B}{name}_{kind}'
    suf = model[len(base):]
    assert model.startswith(base) and suf in shapes, (name, model)
    rest = {k: x for k, x in v.items() if k != 'model'}
    return {'type': 'mcslime:position_tiled', 'size': SIZE,
            'tiles': [{'model': tile_model(name, kind, suf, i), **rest} for i in range(SIZE * SIZE)]}


def family_files(name, kinds):
    files, crops = {}, {}
    big = Image.open(TEX / f'{name}_ctm.png').convert('RGBA')
    assert big.size == (SIZE * 16, SIZE * 16), (name, big.size)
    for i in range(SIZE * SIZE):
        r, c = divmod(i, SIZE)
        crops[f'tiles/{name}_{i}'] = big.crop((c * 16, r * 16, c * 16 + 16, r * 16 + 16))
    for kind in kinds:
        shapes = STAIRS if kind == 'stairs' else WALL
        for suf, parent in shapes.items():
            for i in range(SIZE * SIZE):
                tex = f'{B}tiles/{name}_{i}'
                textures = {'bottom': tex, 'top': tex, 'side': tex} if kind == 'stairs' else {'wall': tex}
                files[f'models/block/tiles/{name}_{kind}{suf}_{i}.json'] = {'parent': f'minecraft:block/{parent}', 'textures': textures}
        p = RES / f'blockstates/{name}_{kind}.json'
        st = json.loads(p.read_text(encoding='utf-8'))
        if 'variants' in st:
            st['variants'] = {k: wrap(v, name, kind, shapes) for k, v in st['variants'].items()}
        else:
            for part in st['multipart']:
                part['apply'] = wrap(part['apply'], name, kind, shapes)
        files[f'blockstates/{name}_{kind}.json'] = st
    return files, crops


def main():
    files, crops = {}, {}
    for name, kinds in FAMILIES.items():
        f, c = family_files(name, kinds)
        files.update(f)
        crops.update(c)
    print(f'{len(FAMILIES)} 組：切片 {len(crops)} 張、JSON {len(files)} 個')
    if DRY:
        return
    (TEX / 'tiles').mkdir(parents=True, exist_ok=True)
    (RES / 'models/block/tiles').mkdir(parents=True, exist_ok=True)
    for n, im in crops.items():
        im.save(TEX / f'{n}.png')
    for p, d in files.items():
        (RES / p).write_text(json.dumps(d, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
    print('寫入完成')


if __name__ == '__main__':
    main()
