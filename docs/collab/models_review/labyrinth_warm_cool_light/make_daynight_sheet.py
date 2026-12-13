"""Grey Labyrinth warm/cool light + night: before (#104) / after, by day (noon 6000) and at midnight (18000).

Usage: python -I make_daynight_sheet.py <before_day> <after_day> <before_night> <after_night> <out_dir>
Each dir holds the labyrinth_sky_light capture stage's sky_light_NN_<name>.png files (MCSLIME_SL_TIME sets the clock).
"""
import json, os, sys
from PIL import Image, ImageDraw, ImageFont

BD, AD, BN, AN, OUT = sys.argv[1:6]
ROWS = [(8, 'Prisma Core hall'), (9, 'Lava Depths hub'), (10, 'Waterworks hub'), (11, 'Dream Land central'),
        (12, 'Terrarium outside'), (6, 'Sky: across the clouds'), (7, 'Sky: lamp'), (13, 'Sky: low over the clouds'),
        (14, 'Sky: overview (l6_overview_se)')]
COLS = [(BD, 'before, day'), (AD, 'after, day'), (BN, 'before, midnight'), (AN, 'after, midnight')]


def shot(d, idx):
    for f in sorted(os.listdir(d)):
        if f.startswith('sky_light_%02d_' % idx) and f.endswith('.png'):
            return os.path.join(d, f)
    return None


def lum(p):
    return 0.2126 * p[0] + 0.7152 * p[1] + 0.0722 * p[2]


def stats(path):
    im = Image.open(path).convert('RGB').resize((160, 90))
    px = list(im.get_flattened_data()) if hasattr(im, 'get_flattened_data') else list(im.getdata())
    n = len(px)
    mean = [round(sum(p[k] for p in px) / n) for k in range(3)]
    ls = sorted(lum(p) for p in px)
    dark = [p for p in px if lum(p) < ls[n // 2]]
    lit = [p for p in px if lum(p) >= ls[n // 2]]
    m = lambda ps: [round(sum(p[k] for p in ps) / len(ps)) for k in range(3)]
    return dict(mean=mean, luma=round(sum(ls) / n, 1), darker_half=m(dark), lighter_half=m(lit),
                top_white=round(100.0 * sum(1 for v in ls if v > 235) / n, 2))


def lava_shade(path):
    """The lava hub's shadowed rock and ruins: pixels darker than luma 110 (the lava and its glow are far brighter)."""
    im = Image.open(path).convert('RGB').resize((320, 180))
    px = [p for p in im.get_flattened_data() if lum(p) < 110] if hasattr(im, 'get_flattened_data') else [p for p in im.getdata() if lum(p) < 110]
    if not px:
        return None
    mean = [round(sum(p[k] for p in px) / len(px)) for k in range(3)]
    return dict(mean=mean, red_over_blue=round(mean[0] / max(1, mean[2]), 2), n=len(px))


report = {}
for idx, label in ROWS:
    report[label] = {c[1]: stats(shot(c[0], idx)) for c in COLS if shot(c[0], idx)}
report['lava hub shadows (luma < 110)'] = {c[1]: lava_shade(shot(c[0], 9)) for c in COLS if shot(c[0], 9)}
with open(os.path.join(OUT, 'daynight_checks.json'), 'w') as fh:
    json.dump(report, fh, indent=1)

try:
    FONT = ImageFont.truetype('arialbd.ttf', 20)
    SMALL = ImageFont.truetype('arial.ttf', 16)
except OSError:
    FONT = SMALL = ImageFont.load_default()
W, H = 480, 270
CROP = (0.0, 0.25, 0.5, 0.75)   # the lava hub's left half: shadowed rock, ruins and a lavafall
sheet = Image.new('RGB', (4 * W, 46 + (len(ROWS) + 1) * H), (16, 16, 16))
d = ImageDraw.Draw(sheet)
d.text((10, 12), 'Grey Labyrinth light: warm lights x cool shadows per zone, and night (Rainbow Island clock). before = #104',
       fill=(255, 255, 255), font=FONT)
for r, (idx, label) in enumerate(ROWS):
    for c, (folder, col) in enumerate(COLS):
        p = shot(folder, idx)
        im = Image.open(p).convert('RGB').resize((W, H)) if p else Image.new('RGB', (W, H), (40, 40, 40))
        dr = ImageDraw.Draw(im)
        dr.rectangle([0, 0, W, 26], fill=(0, 0, 0))
        dr.text((6, 3), '%s: %s' % (col, label), fill=(255, 255, 255), font=SMALL)
        if p:
            s = report[label][col]
            dr.rectangle([0, H - 22, W, H], fill=(0, 0, 0))
            dr.text((6, H - 20), 'shade %s  lit %s  luma %.0f' % (s['darker_half'], s['lighter_half'], s['luma']),
                    fill=(255, 230, 120), font=SMALL)
        sheet.paste(im, (c * W, 46 + r * H))
for c, (folder, col) in enumerate(COLS):
    p = shot(folder, 9)
    if not p:
        continue
    src = Image.open(p).convert('RGB')
    w0, h0 = src.size
    im = src.crop((int(CROP[0] * w0), int(CROP[1] * h0), int(CROP[2] * w0), int(CROP[3] * h0))).resize((W, H))
    dr = ImageDraw.Draw(im)
    dr.rectangle([0, 0, W, 26], fill=(0, 0, 0))
    dr.text((6, 3), '%s: Lava hub shadows, close' % col, fill=(255, 255, 255), font=SMALL)
    ls = report['lava hub shadows (luma < 110)'].get(col)
    if ls:
        dr.rectangle([0, H - 22, W, H], fill=(0, 0, 0))
        dr.text((6, H - 20), 'shadow pixels %s  red/blue %.2f' % (ls['mean'], ls['red_over_blue']), fill=(255, 230, 120), font=SMALL)
    sheet.paste(im, (c * W, 46 + len(ROWS) * H))
sheet.save(os.path.join(OUT, 'daynight_sheet.jpg'), quality=86)
print('sheet', sheet.size)
for label, cols in report.items():
    print(label, {k: (v.get('luma'), v.get('darker_half', v.get('mean')), v.get('lighter_half')) for k, v in cols.items() if v})
