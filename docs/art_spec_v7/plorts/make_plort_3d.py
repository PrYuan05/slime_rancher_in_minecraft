"""3D plorts: build a bevelled-cube item model + 16x16 face texture per plort from its 16x16 icon.

Icon layout (isometric cube): top lozenge rows 2-5, left face cols 2-7 / right face cols 8-13, rows 6-11.
Texture layout: (0,0) N/S side 8x8, (8,0) top 8x8, (0,8) bottom 8x8, (8,8) E/W side 8x8.
Each 8x8 region = 1px bevel ring + 6x6 face. Item definition keeps the flat icon in the GUI / on shelves
and uses the 3D model everywhere else (ground, hands, item frames).
Run from the repo root: python3 docs/art_spec_v7/plorts/make_plort_3d.py
"""
import colorsys, glob, json, os
from collections import Counter
from PIL import Image

ROOT = 'src/main/resources/assets/mcslime'
TEX_IN = f'{ROOT}/textures/item'
TEX_OUT = f'{ROOT}/textures/item/plort3d'
os.makedirs(TEX_OUT, exist_ok=True)


def lum(c):
    return 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]


def shade(c, f, hue=0.0):
    h, l, s = colorsys.rgb_to_hls(*(v / 255 for v in c[:3]))
    l = max(0, min(1, l * f))
    s = max(0, min(1, s * (1.0 + (1 - f) * 0.6)))
    h = (h + hue) % 1.0
    r, g, b = colorsys.hls_to_rgb(h, l, s)
    return (round(r * 255), round(g * 255), round(b * 255), 255)


def crop(im, x0, y0, w=6, h=6):
    return [[im.getpixel((x0 + x, y0 + y)) for x in range(w)] for y in range(h)]


def most_common(px):
    return Counter(p for row in px for p in row if p[3]).most_common(1)[0][0]


def remap(face, src_base, dst_base):
    """Recolour a face so its base colour becomes dst_base, keeping markings' relative tone."""
    out = []
    for row in face:
        r2 = []
        for p in row:
            if p[:3] == src_base[:3]:
                r2.append(dst_base)
            else:
                f = (lum(p) + 1) / (lum(src_base) + 1)
                r2.append(shade(dst_base, f) if abs(f - 1) > 0.02 else dst_base)
        out.append(r2)
    return out


def region(img, ox, oy, face, ring):
    for i in range(8):
        for j in range(8):
            img.putpixel((ox + i, oy + j), ring)
    for y in range(6):
        for x in range(6):
            img.putpixel((ox + 1 + x, oy + 1 + y), face[y][x])


ELEMENTS = [((4, 5, 5), (12, 11, 11)), ((5, 4, 5), (11, 12, 11)), ((5, 5, 4), (11, 11, 12))]


def faces_for(frm, to, tex):
    x0, y0, z0 = frm
    x1, y1, z1 = to
    # regions: side NS (0,0), top (8,0), bottom (0,8), side EW (8,8); coords 4..12 -> 0..8
    def r(ox, oy, u0, v0, u1, v1):
        return {'uv': [(ox + u0) / 1.0, (oy + v0) / 1.0, (ox + u1) / 1.0, (oy + v1) / 1.0], 'texture': '#plort'}
    return {
        'north': r(0, 0, 12 - x1, 12 - y1, 12 - x0, 12 - y0),
        'south': r(0, 0, x0 - 4, 12 - y1, x1 - 4, 12 - y0),
        'west': r(8, 8, z0 - 4, 12 - y1, z1 - 4, 12 - y0),
        'east': r(8, 8, 12 - z1, 12 - y1, 12 - z0, 12 - y0),
        'up': r(8, 0, x0 - 4, z0 - 4, x1 - 4, z1 - 4),
        'down': r(0, 8, x0 - 4, 12 - z1, x1 - 4, 12 - z0),
    }


DISPLAY = {
    'ground': {'rotation': [0, 30, 0], 'translation': [0, -1.6, 0], 'scale': [0.62, 0.62, 0.62]},
    'thirdperson_righthand': {'rotation': [10, 45, 0], 'translation': [0, 2.5, 1.5], 'scale': [0.45, 0.45, 0.45]},
    'thirdperson_lefthand': {'rotation': [10, 45, 0], 'translation': [0, 2.5, 1.5], 'scale': [0.45, 0.45, 0.45]},
    'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [1, 3.5, 0], 'scale': [0.55, 0.55, 0.55]},
    'firstperson_lefthand': {'rotation': [0, 45, 0], 'translation': [1, 3.5, 0], 'scale': [0.55, 0.55, 0.55]},
    'fixed': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [0.9, 0.9, 0.9]},
    'head': {'rotation': [0, 0, 0], 'translation': [0, 12, 0], 'scale': [1.2, 1.2, 1.2]},
    'gui': {'rotation': [30, 225, 0], 'translation': [0, 0, 0], 'scale': [0.9, 0.9, 0.9]},
}

names = []
for f in sorted(glob.glob(f'{TEX_IN}/*_plort.png')):
    name = os.path.basename(f)[:-4]
    names.append(name)
    im = Image.open(f).convert('RGBA')
    left = crop(im, 2, 6)
    right = crop(im, 8, 6)
    top_base = most_common(crop(im, 5, 3, 6, 2))
    left_base = most_common(left)
    right_base = most_common(right)
    highlight = max((p for row in crop(im, 2, 2, 12, 3) for p in row if p[3]), key=lum)

    side = left
    ew = [list(reversed(row)) for row in remap(right, right_base, left_base)]
    dominant = sum(1 for row in left for q in row if q[:3] == left_base[:3]) >= 18 and lum(top_base) < 225
    top = remap(left, left_base, top_base) if dominant else [[shade(q, 1.12) for q in row] for row in left]
    top[0][4] = top[0][5] = top[1][5] = highlight     # glossy glint corner
    bottom = [[shade(p, 0.82) for p in row] for row in left]

    tex = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    region(tex, 0, 0, side, shade(left_base, 0.86))
    region(tex, 8, 0, top, shade(top_base, 1.06))
    region(tex, 0, 8, bottom, shade(left_base, 0.7))
    region(tex, 8, 8, ew, shade(left_base, 0.86))
    tex.save(f'{TEX_OUT}/{name}.png')

    model = {
        'parent': 'minecraft:block/block',
        'textures': {'plort': f'mcslime:item/plort3d/{name}', 'particle': f'mcslime:item/{name}'},
        'elements': [{'from': list(a), 'to': list(b), 'faces': faces_for(a, b, name)} for a, b in ELEMENTS],
        'display': DISPLAY,
    }
    with open(f'{ROOT}/models/item/{name}_3d.json', 'w') as fh:
        json.dump(model, fh, indent=2)
    item = {'model': {
        'type': 'minecraft:select', 'property': 'minecraft:display_context',
        'cases': [{'when': ['gui', 'on_shelf'], 'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{name}'}}],
        'fallback': {'type': 'minecraft:model', 'model': f'mcslime:item/{name}_3d'},
    }}
    with open(f'{ROOT}/items/{name}.json', 'w') as fh:
        json.dump(item, fh, indent=2)
print(len(names), 'plorts')
