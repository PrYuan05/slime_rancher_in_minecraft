"""2026-12-24：極光花、星綻花、各種尖刺花、罌粟、雛菊、垂鈴花、兩種發光菇、螺旋菇的模型改由 docs/art_spec_v7/old_flowers/build_old_flowers.py 產生；再跑這支會蓋掉，跑完要重跑那一支。

Models for the islands' flowers and mushrooms, the vanilla way (user 2026-12-10: 原版偏向用單片, 花朵用單片貼圖描述).

Vanilla describes small plants with single textured planes, not stacked boxes (pink petals, spore blossom, the
cross plants). So here:
  * stem and leaves: two crossed planes carrying the stem-and-leaf pixel art cut from the plant's own sprite;
  * an upward-facing flower head: ONE horizontal plane with a top-down picture of the flower (petals round a
    centre, transparent between them), seen from above as the flower and from below as its darker underside;
  * a mushroom cap: horizontal disc planes (cap and spots on top, gills underneath); the spiral shroom is three
    such discs up its stem;
  * side-profile plants (hanging bells, the moondew's bud, open fan and wilted head) stay crossed sprite planes,
    as vanilla draws lily of the valley: their original models are restored.
Nothing is a box, so no two parts can overlap except where crossed planes meet, as in vanilla.

Each plant gets a 16x16 <plant>_3d.png: head top (0,0,8,8), head underside (8,0,8,8), stem art (0,8,8,8), small disc
top (8,8,4,4), small disc underside (12,8,4,4). 16 texels per block on every face.

    python -I docs/art_spec_v7/vegetation/build_plant_models.py          # write
    python -I docs/art_spec_v7/vegetation/build_plant_models.py --dry    # preview only
"""
import json
import math
import shutil
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
A = ROOT / 'src/main/resources/assets/mcslime'
TEX = A / 'textures/block'
MOD = A / 'models/block'
SRC = Path(__file__).resolve().parent / 'sources/plant_models_original'
PREVIEW = ROOT / 'build/previews/plant_models.png'

R_HEAD, R_HEAD_UNDER, R_STEM = (0, 0, 8, 8), (8, 0, 8, 8), (0, 8, 8, 8)
R_DISC, R_DISC_UNDER = (8, 8, 4, 4), (12, 8, 4, 4)


def lum(c):
    return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]


def shade(c, k):
    return tuple(int(max(0, min(255, round(v * k)))) for v in c[:3]) + (255,)


def sprite(name):
    return np.array(Image.open(TEX / f'{name}.png').convert('RGBA'))[:16, :16]


def split(a):
    """Head = the top run of rows wider than 2 px; stem = the rows under it. Returns (head pixels, stem top row)."""
    op = a[..., 3] > 128
    rows = [y for y in range(16) if op[y].any()]
    y = rows[0]
    while y < 16 and op[y].sum() < 3:    # a narrow knob on top (the spiral shroom's tip) belongs to the head
        y += 1
    while y < 16 and op[y].sum() >= 3:
        y += 1
    return [tuple(int(v) for v in a[yy, xx]) for yy in range(rows[0], y) for xx in range(16) if op[yy, xx]], y


def tones(px):
    px = sorted(px, key=lum)
    return px[len(px) // 6], px[len(px) // 2], px[(len(px) * 5) // 6]


def centre_colour(px, mid):
    """The head's accent: the pixel colour furthest from the head's mid tone (yellow eye of an orange flower)."""
    cand = [c for c in px if not (c[1] > c[0] + 8 and c[1] > c[2] + 8)] or px   # never a leaf green
    return max(cand, key=lambda c: sum((int(c[i]) - int(mid[i])) ** 2 for i in range(3)))


# ------------------------------------------------------------------------------------------- top-down art

def head_art(style, dark, mid, light, eye, size=8):
    img = np.zeros((size, size, 4), np.uint8)
    c = (size - 1) / 2.0
    for y in range(size):
        for x in range(size):
            dx, dy = x - c, y - c
            r, th = math.hypot(dx, dy), math.atan2(dy, dx)
            if style == 'petals5':
                R = 2.2 + 1.6 * abs(math.cos(2.5 * th)) ** 0.6
            elif style == 'star':
                R = 1.7 + 2.4 * abs(math.cos(3.0 * th)) ** 2.5
            elif style == 'ice6':
                R = 1.4 + 2.7 * abs(math.cos(3.0 * th + 0.5)) ** 4
            elif style == 'cup':
                R = 2.7 + 1.2 * abs(math.cos(2.0 * th + 0.78)) ** 0.5
            elif style == 'daisy':
                R = 3.0 + 1.0 * abs(math.cos(6.0 * th)) ** 1.5
            else:   # cap
                R = c + 0.45
            R = min(R, c + 0.5)
            if r > R:
                continue
            eye_r = {'cup': 1.6, 'daisy': 1.3, 'cap': -1}.get(style, 1.1) * size / 8
            if r <= eye_r:
                col = shade(eye, 1.08 if (dx + dy) < 0 else 0.92)
            elif R - r < 0.75:
                col = shade(dark, 1.0)
            elif r <= eye_r + 1.0 or (style == 'cap' and dx + dy < -1.5):
                col = shade(light, 1.0)
            else:
                col = shade(mid, 1.0)
            img[y, x] = col
    if style == 'cap':   # pale spots
        for (sx, sy) in ((2, 2), (5, 3), (3, 5)) if size == 8 else ((1, 1),):
            if img[sy, sx, 3]:
                img[sy, sx] = shade(light, 1.15)
    return img


def under_art(top, dark, gills):
    img = top.copy()
    op = img[..., 3] > 0
    img[op] = shade(dark, 0.8)
    if gills:
        n = img.shape[0]
        for y in range(n):
            for x in range(n):
                if op[y, x] and (x + y) % 2 == 0:
                    img[y, x] = shade(dark, 0.62)
    return img


def stem_art(a, head_bottom, stem_only=False):
    """The sprite's stem-and-leaf rows, cropped round the stem to 8 px wide, bottom-aligned in 8 rows. stem_only
    keeps just the colours of the stem's foot (a mushroom's side-view caps are drawn as discs instead)."""
    op = a[..., 3] > 128
    if stem_only:
        foot = np.array([a[15, x, :3] for x in range(16) if op[15, x]], float)
        d = np.min(np.linalg.norm(a[..., :3].astype(float)[:, :, None] - foot[None, None], axis=-1), axis=-1)
        a = a.copy()
        a[d > 40] = 0
        op = a[..., 3] > 128
    cols = [x for x in range(16) if op[15, x]] or [7, 8]
    sc = (min(cols) + max(cols) + 1) // 2
    x0 = max(0, min(8, sc - 4))
    part = a[head_bottom:16, x0:x0 + 8]
    img = np.zeros((8, 8, 4), np.uint8)
    h = min(8, part.shape[0])
    img[8 - h:] = part[part.shape[0] - h:]
    return img, h


def paint(name, style, mushroom):
    a = sprite(name)
    px, hb = split(a)
    dark, mid, light = tones(px)
    eye = centre_colour(px, mid)
    img = np.zeros((16, 16, 4), np.uint8)
    top = head_art(style, dark, mid, light, eye if not mushroom else light)
    img[0:8, 0:8] = top
    img[0:8, 8:16] = under_art(top, dark, mushroom)
    st, h = stem_art(a, hb, stem_only=mushroom)
    img[8:16, 0:8] = st
    small = head_art(style, dark, mid, light, eye if not mushroom else light, size=4)
    img[8:12, 8:12] = small
    img[8:12, 12:16] = under_art(small, dark, mushroom)
    return img, h


# ------------------------------------------------------------------------------------------- elements

def cross_stem(h):
    """Two crossed planes, 8 px wide, carrying the stem art (bottom h rows of the 8x8 stem region)."""
    uv = [R_STEM[0], R_STEM[1] + 8 - h, R_STEM[0] + 8, R_STEM[1] + 8]
    rot = {'origin': [8, 8, 8], 'axis': 'y', 'angle': 45}
    return [{'from': [4, 0, 8], 'to': [12, h, 8], 'shade': False, 'rotation': rot,
             'faces': {'north': {'uv': uv, 'texture': '#t'}, 'south': {'uv': uv, 'texture': '#t'}}},
            {'from': [8, 0, 4], 'to': [8, h, 12], 'shade': False, 'rotation': rot,
             'faces': {'west': {'uv': uv, 'texture': '#t'}, 'east': {'uv': uv, 'texture': '#t'}}}]


def disc(y, size, top, under, ox=0, oz=0):
    """One horizontal plane, size x size, centred on the block (plus an offset), at height y."""
    lo = 8 - size // 2
    x, yy, w, h = top
    ux, uy, uw, uh = under
    return {'from': [lo + ox, y, lo + oz], 'to': [lo + ox + size, y, lo + oz + size],
            'faces': {'up': {'uv': [x, yy, x + w, yy + h], 'texture': '#t'},
                      'down': {'uv': [ux, uy, ux + uw, uy + uh], 'texture': '#t'}}}


def flower(h):
    return cross_stem(h) + [disc(h, 8, R_HEAD, R_HEAD_UNDER)]


def glow_mushroom(h):
    return cross_stem(h) + [disc(h, 8, R_HEAD, R_HEAD_UNDER), disc(h + 1, 4, R_DISC, R_DISC_UNDER)]


def spiral_mushroom(h):
    top = max(h, 9)
    return cross_stem(top) + [disc(3, 8, R_HEAD, R_HEAD_UNDER, -1, 0), disc(6, 8, R_HEAD, R_HEAD_UNDER, 1, 1),
                              disc(top, 4, R_DISC, R_DISC_UNDER, 0, -1)]


# plant -> (sprite, top-down style, mushroom?, element builder taking the stem height); None = restore the sprite
PLANTS = {
    'ember_spike_flower': None,   # GPU flower patches; the model is the vanilla-style crossed sprite
    'star_bloom_flower': None,   # GPU flower patches; the model is the vanilla-style crossed sprite
    'aurora_flower': None,   # GPU flower patches; the model is the vanilla-style crossed sprite
    'pb_frost_flower': None,   # GPU flower patches; the model is the vanilla-style crossed sprite
    'ev_ochre_poppy': None,   # GPU flower patches; the model is the vanilla-style crossed sprite
    'ev_sun_daisy': None,   # GPU flower patches; the model is the vanilla-style crossed sprite
    'starlight_glow_shroom_blue': ('starlight_glow_shroom_blue', 'cap', True, glow_mushroom),
    'starlight_glow_shroom_pink': ('starlight_glow_shroom_pink', 'cap', True, glow_mushroom),
    'ss_spiral_shroom': ('ss_spiral_shroom', 'cap', True, spiral_mushroom),
    'ev_teal_bell': None,
    'moondew_flower': None,
    'moondew_flower_open': None,
    'moondew_flower_spent': None,
}


def main():
    SRC.mkdir(parents=True, exist_ok=True)
    for m in PLANTS:
        if not (SRC / f'{m}.json').exists():
            shutil.copy(MOD / f'{m}.json', SRC / f'{m}.json')
    sheet = Image.new('RGBA', (len(PLANTS) * 72, 72), (40, 40, 40, 255))
    for i, (model, spec) in enumerate(PLANTS.items()):
        if spec is None:
            if '--dry' not in sys.argv:
                shutil.copy(SRC / f'{model}.json', MOD / f'{model}.json')
                stale = TEX / f'{model}_3d.png'
                if stale.exists():
                    stale.unlink()
            print(f'{model:28} 原本的交叉單片（側面輪廓的植物）')
            continue
        spr, style, mush, build = spec
        img, h = paint(spr, style, mush)
        sheet.paste(Image.fromarray(img, 'RGBA').resize((64, 64), Image.NEAREST), (i * 72 + 4, 4))
        mj = {'ambientocclusion': False, 'render_type': 'minecraft:cutout',
              'textures': {'particle': f'mcslime:block/{spr}', 't': f'mcslime:block/{spr}_3d'},
              'elements': build(h)}
        if '--dry' not in sys.argv:
            Image.fromarray(img, 'RGBA').save(TEX / f'{spr}_3d.png')
            (MOD / f'{model}.json').write_text(json.dumps(mj, indent=1) + chr(10), encoding='utf-8')
        print(f'{model:28} 莖 {h} px + {len(mj["elements"]) - 2} 片水平面  {style}')
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(PREVIEW)


if __name__ == '__main__':
    main()
