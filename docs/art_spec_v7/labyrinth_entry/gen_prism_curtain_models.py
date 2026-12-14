"""Writes the prism curtain's models and blockstate: one 8 x 8 block picture, a tile per cell.

Same layout as rainbow_arch_veil (docs/art_spec_v7/labyrinth/gen_rainbow_veil_models.py), so a gateway can swap a
veil cell for a curtain cell keeping AXIS / COL / ROW: the texture (paint_prism_curtain.py) is 128 x 128 a frame,
COL = floorMod(-(x, or z on a Z sheet), 8), ROW = floorMod(height above the opening's foot - 1, 8); in model UV
(16 = the whole texture) a tile is 2 x 2, and both faces map u = tile + (16 - x) / 8 so neighbouring cells meet.
The sheet is 2 px thick (z 7..9), full-bright, unshaded.
LIT / SIDE as on the veil: unlit (its gate shut) every cell is the empty {NAME}_off model, so the opening shows
nothing until the beam opens the gate; SIDE (the opening's outer columns, a thin wall) does not change the look.

Usage (repo root): python -I docs/art_spec_v7/labyrinth_entry/gen_prism_curtain_models.py
"""
import json
from pathlib import Path

ASSETS = Path('src/main/resources/assets/mcslime')
NAME = 'labyrinth_prism_curtain'
TILES = 8


def n(q):
    return int(q) if q == int(q) else q


def model(col, row):
    u = lambda x: 2 * col + (16 - x) / 8
    v = lambda y: 2 * (TILES - 1 - row) + (16 - y) / 8
    north = [n(u(16)), n(v(16)), n(u(0)), n(v(0))]
    south = [n(u(0)), n(v(16)), n(u(16)), n(v(0))]
    return {
        'render_type': 'minecraft:translucent',
        'ambientocclusion': False,
        'textures': {'particle': 'mcslime:block/' + NAME, 'sheet': 'mcslime:block/' + NAME},
        'elements': [{
            'from': [0, 0, 7], 'to': [16, 16, 9], 'shade': False, 'light_emission': 15,
            'faces': {'north': {'uv': north, 'texture': '#sheet'}, 'south': {'uv': south, 'texture': '#sheet'}},
        }],
    }


def write(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')


def main():
    variants = {}
    off = NAME + '_off'
    write(ASSETS / 'models/block' / (off + '.json'), {'textures': {'particle': 'mcslime:block/' + NAME}, 'elements': []})
    for col in range(TILES):
        for row in range(TILES):
            m = f'{NAME}_{col}_{row}'
            write(ASSETS / 'models/block' / (m + '.json'), model(col, row))
            for lit in ('false', 'true'):
                for side in ('false', 'true'):
                    for axis, y in (('x', None), ('z', 90)):
                        v = {'model': 'mcslime:block/' + (m if lit == 'true' else off)}
                        if y and lit == 'true':
                            v['y'] = y
                        variants[f'axis={axis},col={col},lit={lit},row={row},side={side}'] = v
    write(ASSETS / 'blockstates' / (NAME + '.json'), {'variants': variants})
    write(ASSETS / 'items' / (NAME + '.json'), {'model': {'type': 'minecraft:model', 'model': 'mcslime:item/' + NAME}})
    write(ASSETS / 'models/item' / (NAME + '.json'), {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'mcslime:item/' + NAME}})
    print('wrote', TILES * TILES, 'models and the blockstate')


if __name__ == '__main__':
    main()
