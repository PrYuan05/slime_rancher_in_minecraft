"""Dense grass tufts (草叢版) for Starlight Strand: ss_pink_tuft, ss_blue_tuft, ss_dune_tuft (user 2026-12-10:
下面的草叢要真的比較多草).

The old sprites were a handful of short strokes. Here each tuft is a real clump: ~18 thin blades rooted in the
middle of the block, fanning out as they rise, the inner ones tallest. Each blade is 1 px wide, dark at the root and
light at the tip, on the tuft's own palette (sampled from the old sprite). Frames: 20, a gentle sway where each
pixel moves by its height squared (roots still), as an mcmeta animation like the other tufts. The model is four
planes (two crossed diagonals plus two smaller offset ones), so the clump looks full from every side.

    python -I docs/art_spec_v7/vegetation/paint_dense_tufts.py          # write
    python -I docs/art_spec_v7/vegetation/paint_dense_tufts.py --dry    # preview only
"""
import json
import math
import random
import shutil
import sys
import zlib
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
A = ROOT / 'src/main/resources/assets/mcslime'
TEX = A / 'textures/block'
MOD = A / 'models/block'
SRC = Path(__file__).resolve().parent / 'sources/tufts_original'
PREVIEW = ROOT / 'build/previews/dense_tufts.png'

TUFTS = ['ss_pink_tuft', 'ss_blue_tuft', 'ss_dune_tuft']
FRAMES = 20
BLADES = 13


def lum(c):
    return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]


def ramp(name):
    """Five tones, dark to light, from the old sprite's own pixels."""
    a = np.array(Image.open(SRC / f'{name}.png').convert('RGBA'))[:16]
    px = sorted({tuple(int(v) for v in p[:3]) for p in a[a[..., 3] > 128]}, key=lum)
    return [px[min(len(px) - 1, int(q * (len(px) - 1)))] for q in (0.0, 0.25, 0.5, 0.75, 1.0)]


def blades(seed):
    rng = random.Random(seed)
    out = []
    for i in range(BLADES):
        t = (i + 0.5) / BLADES                           # spread evenly across the fan
        spread = (t - 0.5) * 2.0                         # -1 (left) .. 1 (right)
        root = 8.0 + spread * 2.6 + rng.uniform(-0.4, 0.4)
        inner = 1.0 - abs(spread)
        height = 7.0 + 8.0 * inner ** 0.7 + rng.uniform(-1.0, 1.0)   # inner blades tallest
        lean = spread * (5.0 + 2.0 * rng.random())       # outer blades lean out further
        curl = rng.uniform(-0.6, 0.6)
        out.append((root, height, lean, curl, i % 3))   # neighbours take different tones
    out.sort(key=lambda b: -b[1])   # tall ones first, so the short front ones draw over them
    return out


def frame(bl, pal, phase):
    img = np.zeros((16, 16, 4), np.uint8)
    for (root, height, lean, curl, tone) in bl:
        steps = int(math.ceil(height * 1.6))
        for s in range(steps + 1):
            f = s / steps
            y = 15.0 - f * height
            sway = 1.3 * f * f * math.sin(phase + root * 0.4)
            x = root + lean * f * f + curl * f * (1 - f) * 2 + sway
            xi, yi = int(round(x)), int(round(y))
            if not (0 <= xi < 16 and 0 <= yi < 16):
                continue
            k = min(4, (0, 1, 2)[tone] + (2 if f > 0.75 else 1 if f > 0.4 else 0))   # each blade its own shade, tip lighter
            img[yi, xi] = pal[k] + (255,)
    for x in range(6, 11):   # the clump's heart: no see-through gap at the very bottom
        if img[15, x, 3] == 0:
            img[15, x] = pal[0] + (255,)
    return img


def model(name):
    t = f'mcslime:block/{name}'
    def plane(frm, to, axis_faces, angle=None):
        e = {'from': frm, 'to': to, 'shade': False,
             'faces': {f: {'uv': [0, 0, 16, 16], 'texture': '#cross'} for f in axis_faces}}
        if angle is not None:
            e['rotation'] = {'origin': [8, 8, 8], 'axis': 'y', 'angle': angle}
        return e
    els = [plane([0.8, 0, 8], [15.2, 16, 8], ('north', 'south'), 45),
           plane([8, 0, 0.8], [8, 16, 15.2], ('west', 'east'), 45),
           # two smaller planes, off the middle, so the clump is full from the side too
           {'from': [2, 0, 5.5], 'to': [14, 12, 5.5], 'shade': False,
            'faces': {f: {'uv': [2, 4, 14, 16], 'texture': '#cross'} for f in ('north', 'south')}},
           {'from': [10.5, 0, 2], 'to': [10.5, 12, 14], 'shade': False,
            'faces': {f: {'uv': [2, 4, 14, 16], 'texture': '#cross'} for f in ('west', 'east')}}]
    return {'ambientocclusion': False, 'render_type': 'minecraft:cutout',
            'textures': {'particle': t, 'cross': t}, 'elements': els}


def main():
    SRC.mkdir(parents=True, exist_ok=True)
    for n in TUFTS:
        for suffix in ('.png', '.png.mcmeta'):
            p = TEX / f'{n}{suffix}'
            if p.exists() and not (SRC / p.name).exists():
                shutil.copy(p, SRC / p.name)
        if not (SRC / f'{n}.json').exists():
            shutil.copy(MOD / f'{n}.json', SRC / f'{n}.json')
    sheet = Image.new('RGBA', (len(TUFTS) * 3 * 136, 140), (60, 70, 90, 255))
    for i, n in enumerate(TUFTS):
        pal = ramp(n)
        bl = blades(zlib.crc32(n.encode()))
        strip = np.concatenate([frame(bl, pal, 2 * math.pi * f / FRAMES) for f in range(FRAMES)], 0)
        for k, f in enumerate((0, 5, 10)):
            fr = Image.fromarray(strip[f * 16:(f + 1) * 16], 'RGBA').resize((128, 128), Image.NEAREST)
            sheet.paste(fr, ((i * 3 + k) * 136 + 4, 6), fr)
        if '--dry' not in sys.argv:
            Image.fromarray(strip, 'RGBA').save(TEX / f'{n}.png')
            (TEX / f'{n}.png.mcmeta').write_text(json.dumps({'animation': {'frametime': 3, 'interpolate': False}}, indent=2) + chr(10), encoding='utf-8')
            (MOD / f'{n}.json').write_text(json.dumps(model(n), indent=1) + chr(10), encoding='utf-8')
        print(n, '色階', ['%02x%02x%02x' % c for c in pal])
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(PREVIEW)


if __name__ == '__main__':
    main()
