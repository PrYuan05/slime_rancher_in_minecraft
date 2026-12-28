"""把通用淡青銅寫進遊戲：貼圖、六個方塊的 blockstate、物品圖示。圖 104，使用者 2026-12-29 說照建議做。

- labyrinth_bronze_ctm：面上的花紋，8 x 8 格一張，照世界位置鋪。labyrinth_bronze_edge_ctm：上緣最外一列，有幾段反光。
  亮邊和它的內側用現成的單色圖 labyrinth_bronze_flat_hi、labyrinth_bronze_flat_light。
- 哪裡是亮邊由遊戲看旁邊的方塊決定（client/model/BronzeBlockModel）；鍍金磚連成長條才是青銅（BronzeStrip）。
- labyrinth_bronze.png 是給別的模型剪長條用的（水工廠的燈圈、水輪門）。
- 物品圖示：同一套算法，把一顆方塊自己的面切好寫成模型。
- labyrinth_brass_block*.png、gilded_labyrinth_brick*.png 沒有東西再用，留著，等使用者同意才刪。

    python -X utf8 docs/art_spec_v7/labyrinth/bronze_set/build_bronze_blocks.py
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[3]
sys.path[:0] = [str(HERE), str(ROOT / 'docs/art_spec_v7')]
import bronze_block as bb  # noqa: E402
from hand_painted import locked  # noqa: E402

ASSETS = ROOT / 'src/main/resources/assets/mcslime'
B = 'mcslime:block/labyrinth_bronze'
PICTURES = {'surface': B + '_ctm', 'upper': B + '_edge_ctm', 'light': B + '_flat_hi', 'mid': B + '_flat_light'}
BLOCKS = ('labyrinth_bronze', 'labyrinth_brass_block', 'labyrinth_brass_slab', 'labyrinth_brass_stairs', 'labyrinth_brass_wall', 'gilded_labyrinth_brick')
# side: which way the picture's right and down lie in the block, as (axis, sign)
SIDES = {'down': ((1, -1), (0, 1), (2, -1)), 'up': ((1, 1), (0, 1), (2, 1)), 'north': ((2, -1), (0, -1), (1, -1)), 'south': ((2, 1), (0, 1), (1, -1)),
         'west': ((0, -1), (2, 1), (1, -1)), 'east': ((0, 1), (2, -1), (1, -1))}
SHAPES = {'block': [((0, 0, 0), (16, 16, 16))], 'slab': [((0, 0, 0), (16, 8, 16))], 'stairs': [((0, 0, 0), (16, 8, 16)), ((8, 8, 0), (16, 16, 16))],
          'wall_inventory': [((4, 0, 4), (12, 16, 12)), ((5, 0, 0), (11, 13, 16))]}
DISPLAY = {'stairs': {'gui': {'rotation': [30, 135, 0], 'translation': [0, 0, 0], 'scale': [.625, .625, .625]},
                      'head': {'rotation': [0, -90, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]},
                      'thirdperson_lefthand': {'rotation': [75, -135, 0], 'translation': [0, 2.5, 0], 'scale': [.375, .375, .375]}},
           'wall_inventory': {'gui': {'rotation': [30, 135, 0], 'translation': [0, 0, 0], 'scale': [.625, .625, .625]},
                              'fixed': {'rotation': [0, 90, 0], 'translation': [0, 0, 0], 'scale': [.5, .5, .5]},
                              'on_shelf': {'rotation': [0, 90, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]}}}      # as the game's own stairs and wall
ICON = (3, 2)        # the block of the surface that the icons show: {column, row}


def save(im, name):
    p = ASSETS / 'textures/block' / (name + '.png')
    if not locked(p):
        Image.fromarray(im).save(p)


def write(path, data):
    p = ASSETS / path
    end = '\r\n' if p.exists() and b'\r\n' in p.read_bytes() else '\n'
    text = json.dumps({k: v for k, v in data.items() if k != 'elements'}, indent=2)
    if 'elements' in data:                                                              # a face a line
        text = text[:-2] + ',\n  "elements": [\n' + ',\n'.join('    ' + json.dumps(e) for e in data['elements']) + '\n  ]\n}'
    p.write_bytes((text + '\n').replace('\n', end).encode('utf-8'))


def rects(tone):
    """The same cut as BronzeFace.rects."""
    t = tone.copy()
    for y in range(16):
        for x in range(16):
            k = t[y, x]
            if not k:
                continue
            x1, y1 = x + 1, y + 1
            while x1 < 16 and t[y, x1] == k:
                x1 += 1
            while y1 < 16 and all(t[y1, x:x1] == k):
                y1 += 1
            t[y:y1, x:x1] = ''
            yield k, x, y, x1, y1


def icon(shape):
    """A block by itself, each of its faces cut where the edge ends."""
    v = np.zeros((16, 16, 16), bool)
    for a, b in SHAPES[shape]:
        v[a[0]:b[0], a[1]:b[1], a[2]:b[2]] = True
    out = []
    for side, ((n, out_), (r, right), (d, down)) in SIDES.items():
        f = v.transpose(n, d, r)[:, ::down, ::right][::-out_]                    # f[depth, y, x]
        for depth in range(16):
            before = f[depth - 1] if depth else np.zeros((16, 16), bool)
            here = f[depth] & ~before
            if not here.any():
                continue
            near, up = bb.rim(np.pad(f[depth] | before, 16))
            tone = np.where(near == 0, np.where(up, 'upper', 'light'), np.where(near == 1, 'mid', 'surface')).astype(object)
            tone[~here] = ''
            for k, x0, y0, x1, y1 in rects(tone):
                lo, hi = [0, 0, 0], [0, 0, 0]
                for axis, sign, a, b in ((r, right, x0, x1), (d, down, y0, y1), (n, out_, 16 - depth, 16 - depth)):
                    lo[axis], hi[axis] = (a, b) if sign > 0 else (16 - b, 16 - a)
                uv = [x0, y0, x1, y1] if k in ('light', 'mid') else [(ICON[i % 2] * 16 + c) / 8 for i, c in enumerate((x0, y0, x1, y1))]
                out.append({'from': lo, 'to': hi, 'faces': {side: {'uv': uv, 'texture': '#' + k}}})
    return {'parent': 'minecraft:block/block', **({'display': DISPLAY[shape]} if shape in DISPLAY else {}),
            'textures': {'particle': B, **PICTURES}, 'elements': out}


if __name__ == '__main__':
    save(bb.colour(bb.SHEET), 'labyrinth_bronze_ctm')
    save(bb.colour(np.where(bb.GLINT, bb.SHINE, bb.LIGHT)), 'labyrinth_bronze_edge_ctm')
    save(bb.plain(), 'labyrinth_bronze')
    for name in BLOCKS:
        write(f'blockstates/{name}.json', {'variants': {'': {'type': 'mcslime:bronze', **PICTURES}}})
    for shape in SHAPES:
        m = icon(shape)
        write(f'models/block/labyrinth_brass_{shape}.json', m)
        print(shape, len(m['elements']), 'faces')
    for name in ('labyrinth_bronze', 'gilded_labyrinth_brick'):
        write(f'models/block/{name}.json', {'parent': 'mcslime:block/labyrinth_brass_block'})
    for name in ('slab_top', 'stairs_inner', 'stairs_outer', 'wall_post', 'wall_side', 'wall_side_tall'):       # nothing uses them now; they show the new bronze all the same
        p = ASSETS / f'models/block/labyrinth_brass_{name}.json'
        p.write_bytes(p.read_bytes().replace(b'mcslime:block/labyrinth_brass_block"', B.encode() + b'"'))
