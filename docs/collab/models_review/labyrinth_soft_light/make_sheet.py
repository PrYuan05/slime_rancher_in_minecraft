"""Grey Labyrinth soft light review sheet: SR2 | before (MCSLIME_SOFT_LIGHT=0) | after, plus every zone before/after.

Usage: python -I make_sheet.py <before_dir> <after_dir> <sr2_frames_dir> <out_dir>
The dirs hold the labyrinth_sky_light capture stage's sky_light_NN_<name>.png and .rays.csv files.
"""
import csv, json, os, sys
from PIL import Image, ImageDraw, ImageFont

BEFORE, AFTER, SR2, OUT = sys.argv[1:5]


def shot(d, idx):
    for f in sorted(os.listdir(d)):
        if f.startswith('sky_light_%02d_' % idx) and f.endswith(('.png', '.jpg')):
            return os.path.join(d, f)
    return None


def lum(p):
    return 0.2126 * p[0] + 0.7152 * p[1] + 0.0722 * p[2]


def rays(png):
    p = png[:-4] + '.rays.csv'
    if not os.path.exists(p):
        return []
    with open(p) as fh:
        return [dict(u=float(r['u']), v=float(r['v']), dist=float(r['dist']), block=r['block']) for r in csv.DictReader(fh)]


def tone_split(png):
    """Mean colour of the cream brick's shaded pixels (luminance under 140) and lit pixels (over 170)."""
    im = Image.open(png).convert('RGB')
    w, h = im.size
    shade, lit = [], []
    for r in rays(png):
        if not r['block'].endswith('cream_brick') or r['dist'] <= 0 or r['dist'] > 40:
            continue
        p = im.getpixel((min(w - 1, int(r['u'] * w)), min(h - 1, int(r['v'] * h))))
        (shade if lum(p) < 140 else lit if lum(p) > 170 else []).append(p)
    mean = lambda ps: [round(sum(p[k] for p in ps) / len(ps)) for k in range(3)] if ps else None
    return dict(shade=mean(shade), shade_n=len(shade), lit=mean(lit), lit_n=len(lit))


def mad(a, b):
    ia = Image.open(a).convert('RGB').resize((480, 270))
    ib = Image.open(b).convert('RGB').resize((480, 270))
    pa, pb = list(ia.getdata()), list(ib.getdata())
    return sum(abs(x[k] - y[k]) for x, y in zip(pa, pb) for k in range(3)) / (3 * len(pa))


report = {}
for idx in range(1, 14):
    a, b = shot(BEFORE, idx), shot(AFTER, idx)
    if a and b:
        name = os.path.basename(b)[13:-4]
        report[name] = dict(mean_abs_diff=round(mad(a, b), 2), before=tone_split(a), after=tone_split(b))
with open(os.path.join(OUT, 'checks.json'), 'w') as fh:
    json.dump(report, fh, indent=1)
print(json.dumps(report, indent=1))

try:
    FONT = ImageFont.truetype('arialbd.ttf', 22)
    SMALL = ImageFont.truetype('arial.ttf', 18)
except OSError:
    FONT = SMALL = ImageFont.load_default()


def tile(path, size, label, note=None):
    im = Image.open(path).convert('RGB').resize(size) if path else Image.new('RGB', size, (40, 40, 40))
    d = ImageDraw.Draw(im)
    d.rectangle([0, 0, size[0], 30], fill=(0, 0, 0))
    d.text((8, 4), label, fill=(255, 255, 255), font=FONT)
    if note:
        d.rectangle([0, size[1] - 28, size[0], size[1]], fill=(0, 0, 0))
        d.text((8, size[1] - 25), note, fill=(255, 230, 120), font=SMALL)
    return im


def shade_note(name, tag):
    t = report.get(name, {}).get(tag) or {}
    return ('shaded brick %s  lit brick %s' % (t.get('shade'), t.get('lit'))) if t.get('shade') or t.get('lit') else None


BIG = (640, 360)
SM = (480, 270)
rows = [
    (os.path.join(SR2, 'f_104.jpg'), 'SR2 104', 1, 'ring wall'),
    (os.path.join(SR2, 'f_105.jpg'), 'SR2 105', 13, 'across the clouds, low'),
    (os.path.join(SR2, 'f_105.jpg'), 'SR2 105', 6, 'across the clouds'),
    (None, None, 7, 'Sky lamp'),
    (None, None, 4, 'y 120'),
]
big = []
for ref, rlabel, idx, label in rows:
    a, b = shot(BEFORE, idx), shot(AFTER, idx)
    name = os.path.basename(b or a)[13:-4] if (a or b) else ''
    big.append([tile(ref, BIG, rlabel) if ref else Image.new('RGB', BIG, (24, 24, 24)),
                tile(a, BIG, 'before: ' + label, shade_note(name, 'before')),
                tile(b, BIG, 'after: ' + label, shade_note(name, 'after'))])
zone_tiles = []
for idx in range(8, 13):
    a, b = shot(BEFORE, idx), shot(AFTER, idx)
    nm = os.path.basename(b or a)[13:-4] if (a or b) else 'zone'
    zone_tiles.append(tile(a, SM, 'before: ' + nm))
    zone_tiles.append(tile(b, SM, 'after: ' + nm))
W = 3 * BIG[0]
H = 50 + len(big) * BIG[1] + ((len(zone_tiles) + 3) // 4) * SM[1]
sheet = Image.new('RGB', (W, H), (16, 16, 16))
d = ImageDraw.Draw(sheet)
d.text((10, 12), 'Grey Labyrinth soft light (post effect): SR2 | before | after; every zone before / after', fill=(255, 255, 255), font=FONT)
y = 50
for row in big:
    for i, im in enumerate(row):
        sheet.paste(im, (i * BIG[0], y))
    y += BIG[1]
for i, im in enumerate(zone_tiles):
    sheet.paste(im, ((i % 4) * SM[0], y + (i // 4) * SM[1]))
sheet.save(os.path.join(OUT, 'sheet.jpg'), quality=88)
print('sheet', os.path.join(OUT, 'sheet.jpg'), sheet.size)
