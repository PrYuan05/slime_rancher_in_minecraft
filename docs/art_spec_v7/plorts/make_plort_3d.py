"""3D plorts: a plain 8x8x8 cube per plort, unfolded from its 16x16 isometric icon, plus a glow halo.

Icon layout (isometric cube): top lozenge with vertices T(7.5,1.5) R(13.5,4.5) L(1.5,4.5); left face cols 2-7 and
right face cols 8-13, each column 7 px tall starting at y = 4.67 + |x - 1.5| / 3 (mirrored for the right face).
Cube texture (16x16): (0,0) left face, (8,0) top (lozenge flattened to a square), (0,8) right face, (8,8) bottom.
Halo: a camera-facing soft round glow (PlortHaloSpecialRenderer, textures/misc/plort_halo.png) tinted with
the icon's outline colour, added on the ground and in item frames through a composite item model. Item definition keeps the flat icon in the GUI / on shelves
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


def content(im, outline):
    """Pixel at (x, y) if it is part of the cube's faces (not transparent, not the outline)."""
    def get(x, y):
        x, y = int(x), int(y)
        if not (0 <= x < 16 and 0 <= y < 16):
            return None
        p = im.getpixel((x, y))
        return None if p[3] == 0 or p[:3] == outline[:3] else p
    return get


def sample(get, x, y, fallback):
    p = get(x, y)
    if p:
        return p
    for r in (1, 2):
        for dx, dy in ((0, r), (0, -r), (r, 0), (-r, 0), (r, r), (-r, r), (r, -r), (-r, -r)):
            p = get(x + dx, y + dy)
            if p:
                return p
    return fallback


def top_face(get, base):
    T, R, L = (7.5, 1.5), (13.5, 4.5), (1.5, 4.5)
    out = []
    for v in range(8):            # v: north -> south (away from / toward the viewer's left edge)
        row = []
        for u in range(8):        # u: west -> east
            a, b = (u + 0.5) / 8, (v + 0.5) / 8
            x = T[0] + a * (R[0] - T[0]) + b * (L[0] - T[0])
            y = T[1] + a * (R[1] - T[1]) + b * (L[1] - T[1])
            row.append(sample(get, x, y, base))
        out.append(row)
    return out


def side_face(get, base, right):
    out = [[None] * 8 for _ in range(8)]
    for u in range(8):
        x = (2 + (u + 0.5) * 6 / 8) if not right else (8 + (u + 0.5) * 6 / 8)
        top = 4.67 + (abs(x - 1.5) if not right else abs(13.5 - x)) / 3
        for v in range(8):
            y = top + (v + 0.5) * 7 / 8
            out[v][u] = sample(get, x, y, base)
    return out


def put(img, ox, oy, face):
    for y, row in enumerate(face):
        for x, p in enumerate(row):
            img.putpixel((ox + x, oy + y), p)


def ring(img, ox, oy, n, color, alpha):
    for i in range(n):
        for j in range(n):
            if i == 0 or j == 0 or i == n - 1 or j == n - 1:
                img.putpixel((ox + i, oy + j), color[:3] + (alpha,))


CUBE = ((4, 4, 4), (12, 12, 12))


def cube_faces():
    def f(ox, oy, flip=False):
        return {'uv': [ox, oy, ox + 8, oy + 8] if not flip else [ox + 8, oy, ox, oy + 8], 'texture': '#plort'}
    return {'north': f(0, 0), 'south': f(0, 0, True), 'east': f(0, 8), 'west': f(0, 8, True),
            'up': f(8, 0), 'down': f(8, 8)}


def halo_texture():
    """32x32 white disc, alpha in 4 hard steps (Minecraft-ish, not a smooth blur)."""
    img = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    for y in range(32):
        for x in range(32):
            d = ((x - 15.5) ** 2 + (y - 15.5) ** 2) ** 0.5 / 16
            if d < 1:
                a = (1 - d) ** 1.3
                a = round(a * 4) / 4
                img.putpixel((x, y), (255, 255, 255, int(a * 245)))
    os.makedirs(f'{ROOT}/textures/misc', exist_ok=True)
    img.save(f'{ROOT}/textures/misc/plort_halo.png')


halo_texture()
names = []
for f in sorted(glob.glob(f'{TEX_IN}/*_plort.png')):
    name = os.path.basename(f)[:-4]
    names.append(name)
    im = Image.open(f).convert('RGBA')
    outline = Counter(im.getpixel((x, y)) for x, y in ((6, 1), (7, 1), (8, 1), (9, 1), (1, 6), (14, 6), (7, 14), (8, 14))).most_common(1)[0][0]
    get = content(im, outline)
    left_base = most_common(crop(im, 2, 7, 5, 4))
    top_base = most_common(crop(im, 5, 3, 6, 2))
    left = side_face(get, left_base, False)
    right = side_face(get, left_base, True)
    top = top_face(get, top_base)
    bottom = [[shade(p, 0.78) for p in row] for row in left]

    tex = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    put(tex, 0, 0, left)
    put(tex, 8, 0, top)
    put(tex, 0, 8, right)
    put(tex, 8, 8, bottom)
    tex.save(f'{TEX_OUT}/{name}.png')

    glow = shade(outline, 1.35)
    glow_int = (glow[0] << 16) | (glow[1] << 8) | glow[2]
    stale = f'{TEX_OUT}/{name}_halo.png'
    if os.path.exists(stale):
        os.remove(stale)

    elements = [{'from': list(CUBE[0]), 'to': list(CUBE[1]), 'faces': cube_faces()}]
    model = {
        'parent': 'minecraft:block/block',
        'textures': {'plort': f'mcslime:item/plort3d/{name}', 'particle': f'mcslime:item/{name}'},
        'elements': elements,
        'display': DISPLAY,
    }
    with open(f'{ROOT}/models/item/{name}_3d.json', 'w') as fh:
        json.dump(model, fh, indent=2)
    item = {'model': {
        'type': 'minecraft:select', 'property': 'minecraft:display_context',
        'cases': [
            {'when': ['gui', 'on_shelf'], 'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{name}'}},
            {'when': ['ground', 'fixed'], 'model': {'type': 'minecraft:composite', 'models': [
                {'type': 'minecraft:model', 'model': f'mcslime:item/{name}_3d'},
                {'type': 'minecraft:special', 'base': f'mcslime:item/{name}_3d',
                 'model': {'type': 'mcslime:plort_halo', 'color': glow_int}}]}},
        ],
        'fallback': {'type': 'minecraft:model', 'model': f'mcslime:item/{name}_3d'},
    }}
    with open(f'{ROOT}/items/{name}.json', 'w') as fh:
        json.dump(item, fh, indent=2)
print(len(names), 'plorts')
