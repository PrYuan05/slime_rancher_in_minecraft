"""閃爍（z-fighting）檢查：讀 trait_flicker 拍的連拍，標出連續兩張之間換色的地方。

用法：python -I flicker_check.py <截圖資料夾> <輸出資料夾> [物種,物種...]

拍照：MCSLIME_TRAIT_REST_POSE=1 MCSLIME_AUDIT_ONLY=hyper MCSLIME_FLICKER_KINDS=slime,largo,gordo \
      bash scripts/capture/capture.sh trait_flicker '^flicker_' cap_flicker

每個機位有 3 張（f0、f1、f2），鏡頭位置不動、每張只轉 0.15°（畫面約平移 1 px）。
兩張比對時，每個像素在對方 ±2 px 內找最接近的顏色，所以平移、身體輕微晃動都不算；
留下來的差異是「同一個位置突然換成另一種顏色」，也就是兩個重疊的面在搶誰在前面。
連成 6 px 以上的一塊才算，零星的雜點不算。

輸出：
  flicker_<物種>_<形態>.jpg  48 個機位的縮圖，紅色＝連拍之間換色的地方，標分數；下方放分數最高的 6 個機位放大
  flicker_summary.json      每個機位的分數和範圍
分數＝換色的像素數。0 是乾淨的；有分數的機位一定要看放大圖，確認是閃爍，還是動畫（眨眼、光環、流動的金）。
"""
import json
import os
import re
import sys
from collections import defaultdict

import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy import ndimage

SS, OUT = sys.argv[1], sys.argv[2]
ONLY = sys.argv[3].split(',') if len(sys.argv) > 3 else None
os.makedirs(OUT, exist_ok=True)
FONT = 'C:/Windows/Fonts/msjh.ttc'
f14, f18, f24 = (ImageFont.truetype(FONT, n) for n in (14, 18, 24))
RX = re.compile(r'^flicker_(?P<sp>[a-z0-9]+)_(?P<kind>[a-z]+)_(?P<dist>near|far)_p(?P<pitch>\d+)_y(?P<yaw>\d+)_f(?P<f>\d)\.png$')
SHIFT, THRESH, MIN_BLOB = 2, 48, 6

groups = defaultdict(dict)
for fn in sorted(os.listdir(SS)):
    m = RX.match(fn)
    if not m or (ONLY and m['sp'] not in ONLY):
        continue
    groups[(m['sp'], m['kind'], m['dist'], int(m['pitch']), int(m['yaw']))][int(m['f'])] = os.path.join(SS, fn)


def load(p):
    return np.asarray(Image.open(p).convert('RGB')).astype(np.int16)


def near_diff(a, b):
    """For each pixel of b: the smallest max-channel difference to any pixel of a within ±SHIFT px."""
    h, w, _ = a.shape
    pad = np.pad(a, ((SHIFT, SHIFT), (SHIFT, SHIFT), (0, 0)), mode='edge')
    best = np.full((h, w), 999, np.int16)
    for dy in range(-SHIFT, SHIFT + 1):
        for dx in range(-SHIFT, SHIFT + 1):
            s = pad[SHIFT + dy:SHIFT + dy + h, SHIFT + dx:SHIFT + dx + w]
            np.minimum(best, np.abs(b - s).max(2), out=best)
    return best


def flicker_mask(fr):
    m = np.zeros(fr[0].shape[:2], bool)
    for a, b in ((fr[0], fr[1]), (fr[1], fr[2])):
        d = np.maximum(near_diff(a, b), near_diff(b, a))   # both ways: a colour that appears and one that vanishes
        m |= d > THRESH
    lab, n = ndimage.label(m, structure=np.ones((3, 3)))
    if n == 0:
        return m
    sizes = ndimage.sum(m, lab, range(1, n + 1))
    keep = np.zeros(n + 1, bool)
    keep[1:] = sizes >= MIN_BLOB
    return keep[lab]


results = defaultdict(list)
for key in sorted(groups):
    fr = groups[key]
    if len(fr) < 3:
        print('incomplete', key, sorted(fr))
        continue
    frames = [load(fr[i]) for i in range(3)]
    m = flicker_mask(frames)
    score = int(m.sum())
    ys, xs = np.where(m)
    box = [int(xs.min()), int(ys.min()), int(xs.max()), int(ys.max())] if score else None
    results[key[:2]].append(dict(dist=key[2], pitch=key[3], yaw=key[4], score=score, box=box, files=[fr[i] for i in range(3)], mask=m))

summary = {}
for (sp, kind), rows in results.items():
    rows.sort(key=lambda r: (r['dist'] != 'near', r['pitch'], r['yaw']))
    TW, TH = 213, 120
    cols = 12
    nrow = (len(rows) + cols - 1) // cols
    top = sorted([r for r in rows if r['score'] > 0], key=lambda r: -r['score'])[:6]
    ZW = 3 * 300 + 40
    sheet_h = 70 + nrow * (TH + 24) + 20 + (len(top) * 330 if top else 40) + 20
    out = Image.new('RGB', (max(cols * (TW + 4) + 20, ZW + 20), sheet_h), (24, 24, 28))
    d = ImageDraw.Draw(out)
    bad = sum(1 for r in rows if r['score'] > 0)
    d.text((10, 8), f'閃爍檢查 {sp} {kind}：{len(rows)} 個機位，{bad} 個有換色（紅＝連拍之間換色）', font=f24, fill=(255, 255, 255))
    d.text((10, 40), '每排 12 個方位（0°＝正面，每 30°）；前兩排近距離（平視、俯視），後兩排約 8 格（平視、俯視）。數字＝換色像素數', font=f18, fill=(200, 200, 200))
    for i, r in enumerate(rows):
        x, y = 10 + (i % cols) * (TW + 4), 70 + (i // cols) * (TH + 24)
        im = Image.open(r['files'][0]).convert('RGB')
        if r['score']:
            a = np.asarray(im).copy()
            mm = ndimage.binary_dilation(r['mask'], iterations=3)
            a[mm] = (0.35 * a[mm] + 0.65 * np.array([255, 0, 0])).astype(np.uint8)
            im = Image.fromarray(a)
        out.paste(im.resize((TW, TH), Image.LANCZOS), (x, y))
        col = (255, 90, 90) if r['score'] else (140, 220, 140)
        d.text((x + 2, y + TH + 2), f"{r['dist']} p{r['pitch']} {r['yaw']}°  {r['score']}", font=f14, fill=col)
    y = 70 + nrow * (TH + 24) + 20
    if not top:
        d.text((10, y), '所有機位連拍之間都沒有換色。', font=f18, fill=(140, 220, 140))
    for r in top:
        x0, y0, x1, y1 = r['box']
        cx, cy = (x0 + x1) // 2, (y0 + y1) // 2
        half = max(40, (x1 - x0) // 2 + 20, (y1 - y0) // 2 + 20)
        bx = (max(0, cx - half), max(0, cy - half), min(853, cx + half), min(479, cy + half))
        d.text((10, y), f"{r['dist']} 俯角 {r['pitch']}° 方位 {r['yaw']}°：換色 {r['score']} px（左 f0、中 f1、右 紅＝換色）", font=f18, fill=(255, 200, 90))
        ims = [Image.open(p).convert('RGB').crop(bx) for p in r['files'][:2]]
        a = np.asarray(Image.open(r['files'][0]).convert('RGB')).copy()
        a[r['mask']] = (255, 0, 0)
        ims.append(Image.fromarray(a).crop(bx))
        for k, im in enumerate(ims):
            out.paste(im.resize((300, 300), Image.NEAREST), (10 + k * 310, y + 26))
        y += 330
    out = out.crop((0, 0, out.width, y + 10))
    out.save(os.path.join(OUT, f'flicker_{sp}_{kind}.jpg'), quality=90)
    summary[f'{sp}_{kind}'] = [dict((k, v) for k, v in r.items() if k not in ('mask', 'files')) for r in rows]
    print(f'{sp} {kind}: {bad}/{len(rows)} views changed colour; worst ' +
          ', '.join(f"{r['dist']} p{r['pitch']} {r['yaw']}° {r['score']}px" for r in top[:3]))
json.dump(summary, open(os.path.join(OUT, 'flicker_summary.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
