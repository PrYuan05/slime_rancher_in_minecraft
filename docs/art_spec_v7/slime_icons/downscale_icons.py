"""Slime icons = the SR2 Slimepedia icons shrunk to 16x16 (user's choice, v4).

1. drop the white sticker outline (near-white pixels connected to the outside),
2. crop, fit into 15x15 (1 px margin, bottom-aligned), area-average on premultiplied alpha,
3. alpha cut at 50 %, reduce to a small palette (stepped colours, no smooth gradients),
4. 1 px edge pixels one step darker so the silhouette reads on any background.
Sources: docs/art_spec_v7/references/icons/<species>_slime_sr2.png (Mosaic: _sr1, SR2 has none).
Tarr keeps its hand-drawn icon.

Run:  python3 docs/art_spec_v7/slime_icons/downscale_icons.py
"""
import colorsys
import os
from collections import deque

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..', '..'))
REF = os.path.join(ROOT, 'docs/art_spec_v7/references/icons')
OUT = os.path.join(ROOT, 'src/main/resources/assets/mcslime/textures/item')
PREVIEW = os.path.join(os.path.dirname(__file__), 'previews')

SPECIES = ['pink', 'honey', 'puddle', 'tabby', 'rock', 'phosphor', 'cotton', 'angler', 'batty', 'flutter',
           'ringtail', 'boom', 'rad', 'crystal', 'hunter', 'fire', 'quantum', 'dervish', 'tangle', 'mosaic',
           'saber', 'yolky', 'twin', 'sloomber']
COLOURS = 14


def source(sp):
    for suf in ('_slime_sr2.png', '_slime_sr1.png'):
        p = os.path.join(REF, sp + suf)
        if os.path.exists(p):
            return p
    raise FileNotFoundError(sp)


def strip_sticker(im):
    """Make the white sticker border transparent: flood from outside through near-white pixels."""
    im = im.convert('RGBA')
    w, h = im.size
    px = im.load()

    def whiteish(p):
        if p[3] < 40:
            return True
        hh, s, v = colorsys.rgb_to_hsv(p[0] / 255, p[1] / 255, p[2] / 255)
        return v > 0.86 and s < 0.10

    seen = bytearray(w * h)
    q = deque()
    for x in range(w):
        q.append((x, 0)); q.append((x, h - 1))
    for y in range(h):
        q.append((0, y)); q.append((w - 1, y))
    while q:
        x, y = q.popleft()
        if not (0 <= x < w and 0 <= y < h) or seen[y * w + x]:
            continue
        seen[y * w + x] = 1
        if not whiteish(px[x, y]):
            continue
        px[x, y] = (0, 0, 0, 0)
        q.extend(((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)))
    return im


def shrink(im, size=15, dark_share=0.16, light_share=0.30):
    """Block sampling that keeps small facial features: a block takes the average of its dark
    pixels (eyes, mouth) when they cover >= dark_share of it, of its bright pixels (eye glints,
    tusks, sparkles) when those cover >= light_share, otherwise the plain average."""
    im = im.crop(im.getbbox())
    w, h = im.size
    s = max(w, h)
    sq = Image.new('RGBA', (s, s), (0, 0, 0, 0))
    sq.paste(im, ((s - w) // 2, s - h))                      # bottom-aligned
    px = sq.load()
    out = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    for by in range(size):
        for bx in range(size):
            x0, x1 = bx * s // size, (bx + 1) * s // size
            y0, y1 = by * s // size, (by + 1) * s // size
            tot = (x1 - x0) * (y1 - y0)
            opq, dark, light = [], [], []
            for y in range(y0, y1):
                for x in range(x0, x1):
                    p = px[x, y]
                    if p[3] < 128:
                        continue
                    opq.append(p)
                    v = max(p[:3]) / 255
                    if v < 0.33:
                        dark.append(p)
                    elif v > 0.93 and (max(p[:3]) - min(p[:3])) < 40:
                        light.append(p)
            if len(opq) < tot * 0.5:
                continue
            pick = opq
            if len(dark) >= len(opq) * dark_share:
                pick = dark
            elif len(light) >= len(opq) * light_share:
                pick = light
            n = len(pick)
            out.putpixel((bx, by), (sum(p[0] for p in pick) // n, sum(p[1] for p in pick) // n,
                                    sum(p[2] for p in pick) // n, 255))
    return out


def reduce_palette(im, n=COLOURS):
    opaque = [(x, y) for y in range(im.size[1]) for x in range(im.size[0]) if im.getpixel((x, y))[3]]
    strip = Image.new('RGB', (len(opaque), 1))
    strip.putdata([im.getpixel(p)[:3] for p in opaque])
    q = strip.quantize(n, method=Image.Quantize.MEDIANCUT).convert('RGB')
    for i, p in enumerate(opaque):
        im.putpixel(p, q.getpixel((i, 0)) + (255,))
    return im


def outline(im):
    w, h = im.size
    src = im.copy()
    for y in range(h):
        for x in range(w):
            p = src.getpixel((x, y))
            if not p[3]:
                continue
            edge = any(not (0 <= x + dx < w and 0 <= y + dy < h) or src.getpixel((x + dx, y + dy))[3] == 0
                       for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            if edge:
                hh, s, v = colorsys.rgb_to_hsv(*[c / 255 for c in p[:3]])
                r, g, b = colorsys.hsv_to_rgb(hh, min(1, s + 0.12), v * 0.62)
                im.putpixel((x, y), (round(r * 255), round(g * 255), round(b * 255), 255))
    return im


def make(sp):
    im = shrink(strip_sticker(Image.open(source(sp))))
    im = reduce_palette(im)
    im = outline(im)
    out = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    out.paste(im, (0, 1))
    return out


def main():
    os.makedirs(PREVIEW, exist_ok=True)
    sheet = Image.new('RGBA', (8 * 140, 3 * 140), (44, 46, 56, 255))
    for i, sp in enumerate(SPECIES):
        icon = make(sp)
        icon.save(os.path.join(OUT, sp + '_slime_spawn_egg.png'))
        sheet.alpha_composite(icon.resize((128, 128), Image.NEAREST), ((i % 8) * 140 + 6, (i // 8) * 140 + 6))
    sheet.save(os.path.join(PREVIEW, 'slime_icons_downscaled.png'))
    print('wrote', len(SPECIES), 'icons')


if __name__ == '__main__':
    main()
