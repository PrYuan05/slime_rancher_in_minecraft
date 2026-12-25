#!/usr/bin/env python3
"""灰色迷宮 L3：blockstate、方塊／物品模型、物品定義（除了 build_l3_models.py 烘焙的 3D 模型）。

2026-12-25 起，大蓮葉的模型 giant_lily_pad_* 改由 docs/art_spec_v7/labyrinth/build_ornaments.py 產生；再跑這支會蓋回舊的樣子。

管子的旋轉：java 端 LabyrinthPipeBlock 的 CORNER、LabyrinthPipeBendBlock 的 OCTANT 說的是「管子中心線（接頭中心）在
這個方塊的哪一邊」，這裡用和遊戲一樣的旋轉（blockstate 先轉 x 再轉 y；x=90 把北面轉到下面，y=90 把北面轉到東面）
把標準方向的模型轉過去，找出每個 state 對應的 x、y。
用法（worktree 根目錄）：python -I docs/art_spec_v7/labyrinth_l3/gen_l3_assets.py
"""
from __future__ import annotations

import json
import sys
from itertools import product
from pathlib import Path

import numpy as np

RES = Path('src/main/resources/assets/mcslime')
BRICKS = ['wine', 'indigo', 'cream', 'lilac']


def put(rel: str, data: dict):
    p = RES / rel
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(data, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')


def item(name: str, model: str | None = None):
    put(f'items/{name}.json', {'model': {'type': 'minecraft:model', 'model': model or f'mcslime:block/{name}'}})


def flat_item(name: str, tex: str):
    put(f'models/item/{name}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'mcslime:block/{tex}'}})
    item(name, f'mcslime:item/{name}')


def single(name: str, model: str | None = None):
    put(f'blockstates/{name}.json', {'variants': {'': {'model': model or f'mcslime:block/{name}'}}})


# ---------------------------------------------------------------- 旋轉

def rx(deg):   # blockstate "x": deg → −deg about +x
    a = np.radians(-deg)
    c, s = round(np.cos(a)), round(np.sin(a))
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def ry(deg):   # blockstate "y": deg → −deg about +y
    a = np.radians(-deg)
    c, s = round(np.cos(a)), round(np.sin(a))
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def turn(xr, yr, p):
    return ry(yr) @ rx(xr) @ (np.asarray(p, float) - 8) + 8


assert np.allclose(turn(90, 0, (8, 8, 0)), (8, 0, 8))      # x=90: north face → bottom (vanilla dispenser facing=down)
assert np.allclose(turn(270, 0, (8, 8, 0)), (8, 16, 8))    # x=270: north → top (observer facing=up)
assert np.allclose(turn(0, 90, (8, 8, 0)), (16, 8, 8))     # y=90: north → east

AXES = ['x', 'y', 'z']
CROSS = {'x': (1, 2), 'y': (0, 2), 'z': (0, 1)}


def pipe_variants(model: str) -> dict:
    """標準模型：沿 z、中心線在 (16, 16)。"""
    out = {}
    for ax in AXES:
        a, b = CROSS[ax]
        for c in range(4):
            target = [8.0, 8.0, 8.0]
            target[a] = 16.0 if c & 1 else 0.0
            target[b] = 16.0 if c & 2 else 0.0
            want_axis = np.eye(3)[AXES.index(ax)]
            hit = None
            for xr, yr in product((0, 90, 180, 270), repeat=2):
                if np.allclose(turn(xr, yr, (16, 16, 8)), target) and \
                        abs(abs((ry(yr) @ rx(xr) @ np.array([0, 0, 1])) @ want_axis) - 1) < 1e-6:
                    hit = (xr, yr)
                    break
            assert hit, (ax, c)
            v = {'model': model}
            if hit[0]:
                v['x'] = hit[0]
            if hit[1]:
                v['y'] = hit[1]
            out[f'axis={ax},corner={c}'] = v
    return out


def bend_variants(model: str) -> dict:
    """標準模型：接頭中心在 (16, 16, 16)。只用 x=0／180，銅帶才一直是水平的。"""
    out = {}
    for o in range(8):
        target = [16.0 if o & (1 << i) else 0.0 for i in range(3)]
        hit = None
        for xr, yr in product((0, 180), (0, 90, 180, 270)):
            if np.allclose(turn(xr, yr, (16, 16, 16)), target):
                hit = (xr, yr)
                break
        assert hit, o
        v = {'model': model}
        if hit[0]:
            v['x'] = hit[0]
        if hit[1]:
            v['y'] = hit[1]
        out[f'octant={o}'] = v
    return out


# ---------------------------------------------------------------- 磚

def brick_set(c: str):
    n = f'labyrinth_{c}_brick'
    t = f'mcslime:block/{n}'
    put(f'models/block/{n}.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': t}})
    # 整塊方塊：主款＋兩個變體（裂紋、缺角等），加權隨機、主款權重高；半磚／階梯／牆只用主款
    for v in (1, 2):
        put(f'models/block/{n}_v{v}.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'{t}_v{v}'}})
    put(f'blockstates/{n}.json', {'variants': {'': [{'model': t, 'weight': 4},
                                                    {'model': f'{t}_v1', 'weight': 1},
                                                    {'model': f'{t}_v2', 'weight': 1}]}})
    item(n)
    tri = {'bottom': t, 'top': t, 'side': t}
    put(f'models/block/{n}_slab.json', {'parent': 'minecraft:block/slab', 'textures': tri})
    put(f'models/block/{n}_slab_top.json', {'parent': 'minecraft:block/slab_top', 'textures': tri})
    put(f'blockstates/{n}_slab.json', {'variants': {
        'type=bottom': {'model': f'{t}_slab'}, 'type=top': {'model': f'{t}_slab_top'}, 'type=double': {'model': t}}})
    item(f'{n}_slab')
    for sfx, parent in (('', 'stairs'), ('_inner', 'inner_stairs'), ('_outer', 'outer_stairs')):
        put(f'models/block/{n}_stairs{sfx}.json', {'parent': f'minecraft:block/{parent}', 'textures': tri})
    # stairs blockstate: copy the dark brick one with the name swapped (same rotations as vanilla)
    src = (RES / 'blockstates/labyrinth_dark_brick_stairs.json').read_text(encoding='utf-8')
    (RES / f'blockstates/{n}_stairs.json').write_text(src.replace('labyrinth_dark_brick', n), encoding='utf-8')
    item(f'{n}_stairs')
    for sfx, parent in (('_post', 'template_wall_post'), ('_side', 'template_wall_side'),
                        ('_side_tall', 'template_wall_side_tall'), ('_inventory', 'wall_inventory')):
        put(f'models/block/{n}_wall{sfx}.json', {'parent': f'minecraft:block/{parent}', 'textures': {'wall': t}})
    src = (RES / 'blockstates/labyrinth_dark_brick_wall.json').read_text(encoding='utf-8')
    (RES / f'blockstates/{n}_wall.json').write_text(src.replace('labyrinth_dark_brick', n), encoding='utf-8')
    item(f'{n}_wall', f'{t}_wall_inventory')


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    for c in BRICKS:
        brick_set(c)

    # dream ground and plants
    put('models/block/dream_grass_block.json', {'parent': 'minecraft:block/cube_bottom_top', 'textures': {
        'top': 'mcslime:block/dream_grass_block_top', 'side': 'mcslime:block/dream_grass_block_side',
        'bottom': 'mcslime:block/dream_soil', 'particle': 'mcslime:block/dream_soil'}})
    # 頂面兩個變體，每款再隨機轉 0/90/180/270（和原版草方塊一樣），主款權重高
    for v in (1, 2):
        put(f'models/block/dream_grass_block_v{v}.json', {'parent': 'minecraft:block/cube_bottom_top', 'textures': {
            'top': f'mcslime:block/dream_grass_block_top_v{v}', 'side': 'mcslime:block/dream_grass_block_side',
            'bottom': 'mcslime:block/dream_soil', 'particle': 'mcslime:block/dream_soil'}})
    grass = []
    for model, w in (('mcslime:block/dream_grass_block', 3), ('mcslime:block/dream_grass_block_v1', 1),
                     ('mcslime:block/dream_grass_block_v2', 1)):
        for y in (0, 90, 180, 270):
            grass.append({'model': model, 'weight': w} | ({'y': y} if y else {}))
    put('blockstates/dream_grass_block.json', {'variants': {'': grass}})
    item('dream_grass_block')
    put('models/block/dream_tuft.json', {'parent': 'minecraft:block/cross', 'textures': {'cross': 'mcslime:block/dream_tuft'},
                                         'render_type': 'minecraft:cutout'})
    single('dream_tuft')
    flat_item('dream_tuft', 'dream_tuft')
    put('models/block/dream_canopy.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': 'mcslime:block/dream_canopy'},
                                           'render_type': 'minecraft:cutout_mipped'})
    single('dream_canopy')
    item('dream_canopy')
    for sfx in ('', '_top'):
        put(f'models/block/dream_wisteria{sfx}.json', {'parent': 'minecraft:block/cross',
                                                       'textures': {'cross': f'mcslime:block/dream_wisteria{sfx}'},
                                                       'render_type': 'minecraft:cutout'})
    put('blockstates/dream_wisteria.json', {'variants': {'top=false': {'model': 'mcslime:block/dream_wisteria'},
                                                         'top=true': {'model': 'mcslime:block/dream_wisteria_top'}}})
    flat_item('dream_wisteria', 'dream_wisteria')

    # pipes (models baked by build_l3_models.py)
    for n in ('labyrinth_pipe', 'labyrinth_pipe_ring'):
        put(f'blockstates/{n}.json', {'variants': pipe_variants(f'mcslime:block/{n}')})
        item(n)
    put('blockstates/labyrinth_pipe_bend.json', {'variants': bend_variants('mcslime:block/labyrinth_pipe_bend')})
    item('labyrinth_pipe_bend')

    # the 3×3 lily pad: one plane like the vanilla lily pad, each part a 16×16 square of the 64×64 sheet
    var = {}
    for part in range(9):
        r, c = divmod(part, 3)
        uv = [c * 4, r * 4, c * 4 + 4, r * 4 + 4]
        put(f'models/block/giant_lily_pad_{part}.json', {
            'ambientocclusion': False, 'render_type': 'minecraft:cutout',
            'textures': {'pad': 'mcslime:block/giant_lily_pad', 'particle': 'mcslime:block/giant_lily_pad'},
            'elements': [{'from': [0, 0.25, 0], 'to': [16, 0.25, 16],
                          'faces': {'up': {'uv': uv, 'texture': '#pad'}, 'down': {'uv': uv, 'texture': '#pad'}}}]})
        var[f'part={part}'] = {'model': f'mcslime:block/giant_lily_pad_{part}'}
    put('blockstates/giant_lily_pad.json', {'variants': var})
    flat_item('giant_lily_pad', 'giant_lily_pad')

    # coral
    put('models/block/labyrinth_coral_block.json', {'parent': 'minecraft:block/cube_all',
                                                    'textures': {'all': 'mcslime:block/labyrinth_coral_block'}})
    single('labyrinth_coral_block')
    item('labyrinth_coral_block')
    for n in ('labyrinth_coral', 'labyrinth_anemone'):
        put(f'models/block/{n}.json', {'parent': 'minecraft:block/cross', 'textures': {'cross': f'mcslime:block/{n}'},
                                       'render_type': 'minecraft:cutout'})
    put('models/block/labyrinth_coral_fan.json', {'parent': 'minecraft:block/coral_fan',
                                                  'textures': {'fan': 'mcslime:block/labyrinth_coral_fan'},
                                                  'render_type': 'minecraft:cutout'})
    for n in ('labyrinth_coral', 'labyrinth_anemone', 'labyrinth_coral_fan'):
        put(f'blockstates/{n}.json', {'variants': {f'waterlogged={w}': {'model': f'mcslime:block/{n}'} for w in ('false', 'true')}})
        flat_item(n, n)

    # potted lava plant: vanilla flower pot geometry with our pot, soil and plant
    put('models/block/potted_lava_plant.json', {'parent': 'minecraft:block/flower_pot_cross', 'render_type': 'minecraft:cutout',
                                                'textures': {'flowerpot': 'mcslime:block/lava_plant_pot',
                                                             'dirt': 'mcslime:block/lava_plant_soil',
                                                             'plant': 'mcslime:block/lava_plant',
                                                             'particle': 'mcslime:block/lava_plant_pot'}})
    single('potted_lava_plant')
    item('potted_lava_plant')

    # terrarium
    put('models/block/terrarium_glass.json', {'parent': 'minecraft:block/cube_all', 'render_type': 'minecraft:translucent',
                                              'textures': {'all': 'mcslime:block/terrarium_glass'}})
    single('terrarium_glass')
    item('terrarium_glass')
    single('terrarium_display')
    item('terrarium_display')
    print('assets written')


if __name__ == '__main__':
    main()
