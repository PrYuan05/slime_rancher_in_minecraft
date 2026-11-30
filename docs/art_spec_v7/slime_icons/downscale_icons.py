"""Slime icons = the SR2 Slimepedia icons shrunk to 16x16 (user's choice, v4).

1. drop the white sticker outline (near-white pixels connected to the outside),
2. crop, fit into 14x14 (bottom-aligned; the outline takes the outer ring), area-average on premultiplied alpha,
3. alpha cut at 50 %, reduce to a small palette (stepped colours, no smooth gradients),
4. a 1 px outline outside the silhouette (deep shade of the touching colour, no pure black),
5. hand touch-ups (patch) where 16 px loses the signature: Cotton (redrawn), Saber (tusks).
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
    """1 px outline OUTSIDE the silhouette (8-neighbour), coloured as a deep, slightly cooler shade of the
    pixel it touches (sel-out: no pure black)."""
    w, h = im.size
    src = im.copy()
    for y in range(h):
        for x in range(w):
            if src.getpixel((x, y))[3]:
                continue
            nb = [src.getpixel((x + dx, y + dy)) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, -1), (1, -1), (-1, 1))
                  if 0 <= x + dx < w and 0 <= y + dy < h and src.getpixel((x + dx, y + dy))[3]]
            if not nb:
                continue
            # darkest-looking neighbour decides the outline hue
            p = min(nb, key=lambda c: c[0] + c[1] + c[2])
            hh, s, v = colorsys.rgb_to_hsv(*[c / 255 for c in p[:3]])
            r, g, b = colorsys.hsv_to_rgb((hh + 0.02) % 1, min(0.85, s + 0.20), max(0.10, min(0.30, v * 0.38)))
            im.putpixel((x, y), (round(r * 255), round(g * 255), round(b * 255), 255))
    return im


def _fill(im, box, c):
    x0, y0, x1, y1 = box
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            if im.getpixel((x, y))[3]:
                im.putpixel((x, y), c + (255,))


def _eyes(put, l, r, y, ink, glint, h=2):
    """SR2-style eyes: dark ink, h px tall, a light glint on the top pixel's outer side."""
    for x in (l, r):
        put([(x, y + k) for k in range(h)], ink)
    if glint:
        put([(l, y), (r, y)], glint)
        put([(l, y + 1), (r, y + 1)], ink)


def f_pink(im, put, hexc):
    body, ink = hexc('F45D8C'), hexc('3A0A20')
    _fill(im, (3, 5, 12, 12), body)
    put([(5, 5), (10, 5)], hexc('F98AB0'))                       # little lit cheeks above the eyes
    for x in (5, 6, 9, 10):
        put([(x, 6), (x, 7)], ink)
    put([(5, 6), (9, 6)], hexc('FFE8F0'))                         # glints
    put([(6, 9), (7, 9), (8, 9), (9, 9), (6, 10), (9, 10), (7, 11), (8, 11)], ink)   # big open mouth
    put([(7, 10), (8, 10)], hexc('FF6698'))


def f_honey(im, put, hexc):
    body, ink = hexc('C86C21'), hexc('3A1A06')
    _fill(im, (4, 4, 12, 11), body)
    for x in (5, 9):
        put([(x, 6), (x, 7)], ink)
    put([(5, 6), (9, 6)], hexc('FFE0B0'))
    put([(6, 9), (7, 10), (8, 9)], ink)                           # smile


def f_tabby(im, put, hexc):
    body, ink = hexc('979E9F'), hexc('283436')
    _fill(im, (3, 6, 12, 12), body)
    put([(4, 9), (5, 8), (6, 9), (9, 9), (10, 8), (11, 9)], ink)   # closed happy eyes ^ ^
    put([(6, 11), (7, 12), (8, 11), (9, 12)], ink)                # :3 mouth (w)
    put([(3, 10), (12, 10)], hexc('D9A0A0'))                      # cheeks


def f_phosphor(im, put, hexc):
    w1, w2 = hexc('C8C6F4'), hexc('E8E6FF')
    for (x, y) in [(1, 2), (2, 2), (1, 3), (2, 3), (3, 3), (2, 4)]:   # wings: one each side, mirrored
        for xx in (x, 15 - x):
            if not (5 <= xx <= 10 and y >= 4):
                im.putpixel((xx, y), (w2 if y == 2 else w1) + (255,))
    for y in range(0, 5):
        for x in range(4, 12):
            p = im.getpixel((x, y))
            if p[3] and max(p[:3]) < 90:
                im.putpixel((x, y), (0, 0, 0, 0))


def f_batty(im, put, hexc):
    body, ink = hexc('733F9F'), hexc('1E0A30')
    _fill(im, (4, 6, 11, 12), body)
    for x in (5, 10):
        put([(x, 7), (x, 8)], ink)
    put([(5, 7), (10, 7)], hexc('F0E0FF'))
    put([(7, 10), (8, 10)], ink)
    put([(7, 11), (8, 11)], hexc('FF7B8C'))
    put([(6, 10), (9, 10)], hexc('F4F0FA'))                       # fangs


def f_flutter(im, put, hexc):
    body, ink = hexc('DD523D'), hexc('302B49')
    w, h = im.size
    for y in range(0, 7):                                         # dark blob above the body -> thin antennae
        for x in range(5, 14):
            p = im.getpixel((x, y))
            if p[3] and max(p[:3]) < 70:
                im.putpixel((x, y), (0, 0, 0, 0))
    _fill(im, (8, 8, 12, 12), body)
    for x in (8, 11):
        put([(x, 9), (x, 10)], ink)
    put([(8, 9), (11, 9)], hexc('FFE0D0'))
    put([(9, 12), (10, 12)], ink)


def f_crystal(im, put, hexc):
    body, ink = hexc('4458C6'), hexc('0F0A47')
    _fill(im, (4, 6, 12, 12), body)
    for x in (5, 10):
        put([(x, 7), (x, 8)], ink)
    put([(5, 7), (10, 7)], hexc('C8F4FF'))
    put([(6, 10), (7, 10), (8, 10), (9, 10), (7, 11), (8, 11)], ink)   # open mouth, separate from the eyes
    put([(7, 11), (8, 11)], hexc('E878A4'))


def f_twin(im, put, hexc):
    blue, red = hexc('3C8FF6'), hexc('F34B57')
    # face area: blue on the left, red on the right, split running down through the mouth
    for y in range(6, 13):
        for x in range(3, 13):
            if im.getpixel((x, y))[3]:
                im.putpixel((x, y), (blue if x < 7 - (y - 6) // 3 + 1 else red) + (255,))
    put([(5, 7), (5, 8)], hexc('E8283C'))                         # left eye on blue -> red
    put([(10, 7), (10, 8)], hexc('1B4FD8'))                       # right eye on red -> blue
    put([(5, 7), (10, 7)], hexc('FFE8EE'))
    put([(6, 10), (7, 10), (8, 10), (9, 10), (6, 11), (9, 11), (7, 12), (8, 12)], hexc('380A14'))
    put([(7, 11), (8, 11)], hexc('FF7CA8'))


def post(sp, im):
    """Thin 1 px details drawn after the outline (so they stay thin): antennae."""
    def put(pts, c):
        for (x, y) in pts:
            im.putpixel((x, y), tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) + (255,))
    if sp == 'flutter':
        put([(8, 5), (8, 4), (7, 3), (11, 5), (11, 4), (12, 3)], '302B49')
        put([(7, 2), (12, 2)], 'FFD27A')
    elif sp == 'phosphor':
        put([(6, 3), (6, 2), (9, 3), (9, 2)], '30334E')
        put([(6, 1), (9, 1)], 'FFF2A8')
    return im


FACES = {'pink': f_pink, 'honey': f_honey, 'tabby': f_tabby, 'phosphor': f_phosphor, 'batty': f_batty,
         'flutter': f_flutter, 'crystal': f_crystal, 'twin': f_twin}


def patch(sp, im):
    """Hand touch-ups where 16 px loses the species' signature."""
    def put(pts, c):
        for (x, y) in pts:
            im.putpixel((x, y), tuple(c) + (255,))

    def hexc(h):
        return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))

    if sp == 'cotton':
        # the SR2 icon's tall ears squash the body at 16 px: hand-drawn in the icon's own colours
        pal = {'L': hexc('FFE3AC'), 'B': hexc('ECC473'), 'S': hexc('D2A85A'), 'P': hexc('F2B8A0'),
               'E': hexc('47350F'), 'W': hexc('9A7A40'), 'H': hexc('FFF2D8')}
        rows = ["..LB......BL..",
                "..LPB....BPL..",
                "..LPB....BPL..",
                "..LPB....BPL..",
                "..BBB....BBB..",
                "...BLLLLLLB...",
                "..BLHHLLLLLB..",
                ".BLHLBBBBBBBB.",
                ".BLBEBBBBEBBB.",
                "WBBBEBBBBEBBBW",
                ".SBBBBBBBBBBS.",
                "WSBBBBEBEBBBSW",
                ".SSBBBBEBBBSS.",
                "..SSSSSSSSSS.."]
        for y in range(16):
            for x in range(16):
                im.putpixel((x, y), (0, 0, 0, 0))
        for j, r in enumerate(rows):
            for i, ch in enumerate(r):
                if ch != '.':
                    im.putpixel((1 + i, 1 + j), pal[ch] + (255,))
    elif sp in FACES:
        FACES[sp](im, put, hexc)
    if sp == 'saber':
        # long white sabre tusks under the muzzle (lost when shrinking)
        put([(6, 12), (6, 13), (9, 12), (9, 13)], hexc('F4EEDC'))
        put([(6, 14), (9, 14)], hexc('D8CCB0'))
        put([(7, 12), (8, 12)], hexc('7A4A2E'))
    elif sp == 'puddle':
        pass  # keep the SR2 icon's own eyes and no mouth, exactly as the original (user preference)
    return im


def make(sp):
    im = shrink(strip_sticker(Image.open(source(sp))), size=14)
    im = reduce_palette(im)
    out = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    out.paste(im, (1, 1))
    out = patch(sp, out)
    return post(sp, outline(out))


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
