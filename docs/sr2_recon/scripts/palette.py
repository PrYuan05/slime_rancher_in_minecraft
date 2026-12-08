"""Low / mid / high colour tiers + k-means dominant colours of SR2 textures. Usage: palette.py <Texture2D dir> <out json> <swatch png>"""
import json, sys, os
import numpy as np
from PIL import Image, ImageDraw

GROUPS = {
  'rainbow_fields': ['Map_Fields', 'envFieldsGrass_Green2', 'envFieldsGrass_Rainbow03', 'envFieldsGrass_YellowHay', 'envFieldsDirt01_darker',
                     'objFieldsTree01_Orange', 'objFieldsHeroTreeLeaves01', 'objFieldsTreeBonsai01', 'objDecoFieldsRocksPainted01'],
  'ember_valley':   ['Map_Gorge_CU5', 'envFieldsGrass_GreenMagma', 'envAshCobbled01', 'envDarkRockWall01', 'objGorgeShell01', 'envLabyrinthBlocksGorge01_gradient'],
  'starlight_strand': ['Map_Strand_CU5', 'envFieldsGrass_Blue02', 'envSandFine01_dpt', 'envSeaTop03_purple', 'Ramp_Starlight'],
  'powderfall_bluffs': ['Map_Bluffs', 'envIceGrass_Red', 'envIceRock03_soft', 'envIceSnow01', 'SnowColor'],
  'grey_labyrinth': ['envLabyBrickTrim01', 'envLabyBrickTrim01_steel', 'envLabyBronzeTiling01', 'envLabySteelTiling01', 'envLabyrinthFloorBrick02_dif',
                     'envLabyrinthBlocks01_static_gradient', 'envLabyRadiance01_gradient', 'envLabyrinthCoreRadiance03_ramp', 'envRuinStone_honey'],
  'sky_fog':        ['FarmSkyGradient', 'Shot_3_Sky', 'GorgeToLabyrinth', 'StrandToLabyrinth'],
}

def kmeans(px, k=6, it=12, seed=1):
    rng = np.random.default_rng(seed)
    c = px[rng.choice(len(px), k, replace=False)].astype(float)
    for _ in range(it):
        d = ((px[:, None, :] - c[None]) ** 2).sum(2); lab = d.argmin(1)
        for j in range(k):
            if (lab == j).any(): c[j] = px[lab == j].mean(0)
    cnt = np.bincount(lab, minlength=k)
    o = cnt.argsort()[::-1]
    return [(c[j], cnt[j] / len(px)) for j in o]

hx = lambda c: '#%02X%02X%02X' % tuple(int(round(v)) for v in c)
dec = lambda c: (int(round(c[0])) << 16) | (int(round(c[1])) << 8) | int(round(c[2]))

src, out, sw = sys.argv[1:4]
res = {}
for g, names in GROUPS.items():
    res[g] = {}
    for n in names:
        p = os.path.join(src, n + '.png')
        if not os.path.exists(p): res[g][n] = 'missing'; continue
        im = Image.open(p).convert('RGBA'); im.thumbnail((256, 256))
        a = np.asarray(im).reshape(-1, 4)
        a = a[a[:, 3] > 128][:, :3].astype(float)
        if len(a) < 50: res[g][n] = 'empty'; continue
        lum = a @ np.array([0.2126, 0.7152, 0.0722])
        q = np.quantile(lum, [0.33, 0.66])
        tiers = {t: a[m] for t, m in (('low', lum <= q[0]), ('mid', (lum > q[0]) & (lum <= q[1])), ('high', lum > q[1]))}
        e = {t: {'hex': hx(np.median(v, 0)), 'mc': dec(np.median(v, 0))} for t, v in tiers.items() if len(v)}
        e['dominant'] = [{'hex': hx(c), 'mc': dec(c), 'share': round(float(s), 3)} for c, s in kmeans(a[:: max(1, len(a) // 20000)])]
        e['size'] = Image.open(p).size
        res[g][n] = e
json.dump(res, open(out, 'w'), indent=1)
# swatch sheet
rows = [(g, n, e) for g in res for n, e in res[g].items() if isinstance(e, dict)]
W, H = 980, 26 * len(rows) + 10
img = Image.new('RGB', (W, H), (245, 245, 245)); d = ImageDraw.Draw(img)
for i, (g, n, e) in enumerate(rows):
    y = 5 + 26 * i
    d.text((5, y + 6), f'{g[:12]:12} {n[:34]}', fill=(0, 0, 0))
    x = 330
    for t in ('low', 'mid', 'high'):
        if t in e: d.rectangle([x, y, x + 60, y + 22], fill=e[t]['hex']); d.text((x + 2, y + 6), e[t]['hex'], fill=(255, 255, 255) if t == 'low' else (0, 0, 0)); x += 64
    x += 12
    for dm in e['dominant']:
        wdt = max(8, int(380 * dm['share'])); d.rectangle([x, y, x + wdt, y + 22], fill=dm['hex']); x += wdt + 2
img.save(sw)
for g in res:
    print('==', g)
    for n, e in res[g].items():
        print('  ', n, e if not isinstance(e, dict) else {t: e[t]['hex'] for t in ('low', 'mid', 'high') if t in e}, [d['hex'] for d in e['dominant'][:4]] if isinstance(e, dict) else '')
