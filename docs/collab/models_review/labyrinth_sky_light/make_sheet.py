"""Sky-lighting review sheet (night plan C) and its measured checks.

usage: python make_sheet.py <before_dir> <after_dir> <sr2_frames_dir> <out_dir>

checks.json was measured on the capture's own PNGs and rays files (run/screenshots); raw/ keeps JPG copies to look at.

The dirs hold the labyrinth_sky_light capture (sky_light_NN_<name>.png and .rays.csv). The rays file gives,
for a 64x36 grid of screen points, the distance and block a ray from the camera hits. The checks:
  C1  in each wall_pair shot: mean luminance of wall pixels 80-112 blocks out vs wall pixels within 16 blocks;
      the lamp shot: where the lamp's pixels rank among all pixels by brightness.
  C2  the y 120 / y 50 shots: mean colour of the sky (ray misses, upper half) and of the haze.
  C3  the other zones: mean absolute pixel difference before/after and the sky colour in each.
"""
import csv
import json
import os
import sys

from PIL import Image, ImageDraw, ImageFont

BEFORE, AFTER, SR2, OUT = sys.argv[1:5]
os.makedirs(OUT, exist_ok=True)


def shot(d, idx):
    for f in sorted(os.listdir(d)):
        if f.startswith('sky_light_%02d_' % idx) and f.endswith(('.png', '.jpg')):
            return os.path.join(d, f)
    return None


def lum(p):
    return 0.2126 * p[0] + 0.7152 * p[1] + 0.0722 * p[2]


def rays(png):
    path = png[:-4] + '.rays.csv'   # written by the capture next to each png (not kept in the repo)
    if not os.path.exists(path):
        return []
    with open(path) as fh:
        return [dict(u=float(r['u']), v=float(r['v']), dist=float(r['dist']), block=r['block']) for r in csv.DictReader(fh)]


def sample(im, u, v, r=3):
    w, h = im.size
    x, y = int(u * w), int(v * h)
    acc = [0, 0, 0]
    n = 0
    for dy in range(-r, r + 1):
        for dx in range(-r, r + 1):
            px = im.getpixel((min(w - 1, max(0, x + dx)), min(h - 1, max(0, y + dy))))
            for k in range(3):
                acc[k] += px[k]
            n += 1
    return [a / n for a in acc]


SOFT = ('glass', 'leaves', 'vine', 'flower', 'grass', 'lamp', 'light', 'glow', 'lantern', 'bloom', 'moss', 'air', 'plant', 'lily', 'fern', 'bush')


def is_wall(block):
    return block != '-' and not any(s in block for s in SOFT)


def wall_check(png):
    im = Image.open(png).convert('RGB')
    near, far, by_block = [], [], {}
    for r in rays(png):
        if not is_wall(r['block']):
            continue
        l = lum(sample(im, r['u'], r['v']))
        if 0 < r['dist'] <= 16:
            near.append(l)
            by_block.setdefault(r['block'], [[], []])[0].append(l)
        elif 80 <= r['dist'] <= 112:
            far.append(l)
            by_block.setdefault(r['block'], [[], []])[1].append(l)
    res = dict(near_n=len(near), far_n=len(far))
    if near and far:
        res['near_lum'] = sum(near) / len(near)
        res['far_lum'] = sum(far) / len(far)
        res['drop'] = 1 - res['far_lum'] / res['near_lum']
    # the same block in both bands, when there is one (same material, only distance differs)
    same = {b: (sum(n) / len(n), sum(f) / len(f), len(n), len(f)) for b, (n, f) in by_block.items() if n and f}
    res['same_block'] = {b: dict(near=v[0], far=v[1], drop=1 - v[1] / v[0], n=v[2], f=v[3]) for b, v in same.items()}
    return res


def lamp_check(png):
    """Lantern glow (warm pixels: r >= 180, g >= 140, b <= 0.62 r) against the whole frame and against the walls."""
    im = Image.open(png).convert('RGB')
    w, h = im.size
    px = list(im.getdata())
    warm = [lum(p) for p in px if p[0] >= 180 and p[1] >= 140 and p[2] <= 0.62 * p[0]]
    if not warm:
        return dict(lamp_n=0)
    warm.sort()
    lamp = warm[int(len(warm) * 0.9)]   # the lanterns' bright core
    allpx = sorted(lum(p) for p in px)
    walls = sorted(lum(sample(im, r['u'], r['v'], 1)) for r in rays(png) if is_wall(r['block']))
    return dict(lamp_n=len(warm), lamp_lum=lamp,
                lamp_percentile=sum(1 for v in allpx if v <= lamp) / len(allpx),
                lamp_vs_walls_percentile=(sum(1 for v in walls if v <= lamp) / len(walls)) if walls else None)


def sky_colour(png):
    im = Image.open(png).convert('RGB')
    miss = [sample(im, r['u'], r['v'], 2) for r in rays(png) if r['block'] == '-' and r['v'] < 0.45]
    if not miss:
        return None
    return [round(sum(c[k] for c in miss) / len(miss)) for k in range(3)]


def cloud_floor(png):
    """Mean colour and luminance of the open view below the horizon (rays that hit nothing, lower half): the cloud sea."""
    im = Image.open(png).convert('RGB')
    px = [sample(im, r['u'], r['v'], 2) for r in rays(png) if r['block'] == '-' and r['v'] > 0.55]
    if not px:
        return None
    c = [round(sum(p[k] for p in px) / len(px)) for k in range(3)]
    return dict(n=len(px), rgb=c, lum=round(lum(c), 1))


def mad(a, b):
    ia = Image.open(a).convert('RGB').resize((480, 270))
    ib = Image.open(b).convert('RGB').resize((480, 270))
    pa, pb = list(ia.getdata()), list(ib.getdata())
    return sum(abs(x[k] - y[k]) for x, y in zip(pa, pb) for k in range(3)) / (3 * len(pa))


report = {}
for idx, name in [(1, 'wall_pair_north'), (2, 'wall_pair_east'), (3, 'wall_pair_west'), (6, 'sr2_cloud_view')]:
    for tag, d in (('before', BEFORE), ('after', AFTER)):
        p = shot(d, idx)
        if p:
            report['%s_%s' % (name, tag)] = wall_check(p)
for tag, d in (('before', BEFORE), ('after', AFTER)):
    p = shot(d, 7)
    if p:
        report['lamp_' + tag] = lamp_check(p)
    for idx, name in [(4, 'high_y120'), (5, 'low_y50')]:
        p = shot(d, idx)
        if p:
            report['%s_%s_sky' % (name, tag)] = sky_colour(p)
for idx, name in [(6, 'sr2_cloud_view'), (13, 'across_clouds')]:
    for tag, d in (('before', BEFORE), ('after', AFTER)):
        p = shot(d, idx)
        if p:
            report['%s_%s_cloud_floor' % (name, tag)] = cloud_floor(p)
for idx in range(8, 13):
    a, b = shot(BEFORE, idx), shot(AFTER, idx)
    if a and b:
        report[os.path.basename(b)[:-4] + '_c3'] = dict(mean_abs_diff=mad(a, b), sky_before=sky_colour(a), sky_after=sky_colour(b))
with open(os.path.join(OUT, 'checks.json'), 'w') as fh:
    json.dump(report, fh, indent=1)
print(json.dumps(report, indent=1))

# ---------------------------------------------------------------- sheet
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


def pct(r, key):
    v = report.get(r, {})
    return ('wall 96 out vs 16 in: %d%% darker' % round(100 * v['drop'])) if v and 'drop' in v else None


def floor_note(key):
    v = report.get(key + '_cloud_floor')
    return ('cloud sea under the horizon: RGB %s' % v['rgb']) if v else None


BIG = (640, 360)
SM = (480, 270)
wall_idx = int(os.environ.get('SL_WALL', '1'))
wall_name = {1: 'wall_pair_north', 2: 'wall_pair_east', 3: 'wall_pair_west'}[wall_idx]
rows = [
    [tile(os.path.join(SR2, 'f_104.jpg'), BIG, 'SR2 104'),
     tile(shot(BEFORE, wall_idx), BIG, 'before: ring wall', pct(wall_name + '_before', 'drop')),
     tile(shot(AFTER, wall_idx), BIG, 'after: ring wall', pct(wall_name + '_after', 'drop'))],
    [tile(os.path.join(SR2, 'f_105.jpg'), BIG, 'SR2 105'),
     tile(shot(BEFORE, 6), BIG, 'before: across the clouds', pct('sr2_cloud_view_before', 'drop')),
     tile(shot(AFTER, 6), BIG, 'after: across the clouds', pct('sr2_cloud_view_after', 'drop'))],
    [tile(os.path.join(SR2, 'f_105.jpg'), BIG, 'SR2 105'),
     tile(shot(BEFORE, 13), BIG, 'before: across the clouds, low', floor_note('across_clouds_before')),
     tile(shot(AFTER, 13), BIG, 'after: across the clouds, low', floor_note('across_clouds_after'))],
]
lp = report.get('lamp_after', {})
lamp_note = ('lantern glow brighter than %d%% of pixels, %d%% of wall pixels' % (round(100 * lp['lamp_percentile']), round(100 * (lp['lamp_vs_walls_percentile'] or 0)))) if lp.get('lamp_n') else None
rows.append([tile(shot(AFTER, 7), BIG, 'after: Sky lamp', lamp_note),
             tile(shot(AFTER, 4), BIG, 'after: y 120 (lavender)', 'sky %s' % report.get('high_y120_after_sky')),
             tile(shot(AFTER, 5), BIG, 'after: y 50 (blue-purple)', 'sky %s' % report.get('low_y50_after_sky'))])
rows.append([tile(shot(BEFORE, 4), BIG, 'before: y 120'), tile(shot(BEFORE, 5), BIG, 'before: y 50'),
             Image.new('RGB', BIG, (24, 24, 24))])
zone_tiles = []
for idx in range(8, 13):
    a, b = shot(BEFORE, idx), shot(AFTER, idx)
    nm = os.path.basename(b or a or 'zone')[13:-4] if (a or b) else 'zone'
    c3 = report.get(os.path.basename(b)[:-4] + '_c3', {}) if b else {}
    zone_tiles.append(tile(a, SM, 'before: ' + nm))
    zone_tiles.append(tile(b, SM, 'after: ' + nm, ('mean |diff| %.1f / 255' % c3['mean_abs_diff']) if c3 else None))
W = 3 * BIG[0]
H = len(rows) * BIG[1] + ((len(zone_tiles) + 3) // 4) * SM[1] + 50
sheet = Image.new('RGB', (W, H), (16, 16, 16))
d = ImageDraw.Draw(sheet)
d.text((10, 12), 'Grey Labyrinth L6 Impossible Sky light (night plan C): SR2 | before | after; high/low; other zones unchanged',
       fill=(255, 255, 255), font=FONT)
y = 50
for row in rows:
    for i, im in enumerate(row):
        sheet.paste(im, (i * BIG[0], y))
    y += BIG[1]
for i, im in enumerate(zone_tiles):
    sheet.paste(im, ((i % 4) * SM[0], y + (i // 4) * SM[1]))
sheet.save(os.path.join(OUT, 'sheet.jpg'), quality=88)
print('sheet', os.path.join(OUT, 'sheet.jpg'), sheet.size)
