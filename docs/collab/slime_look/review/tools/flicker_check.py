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
畫面左右兩條只有沙和天空的地方如果也換色，表示那個機位連拍時鏡頭在動，標「鏡頭沒對齊」，不算分，要重拍。
沙地顏色淡，鏡頭平移好幾 px 也不一定被上面的檢查抓到，所以另外看左右兩條的亮度：每張只轉 0.15° 時約 3% 的像素亮度變超過 8，
超過 5% 就是鏡頭在動（run 7 有 Pink Largo、Batty Largo 各一個機位整張平移 5～12 px，只靠換色檢查抓不到）。
對照組：MCSLIME_FLICKER_KINDS=control 拍兩個側面重疊的方塊，48 個機位都要被標紅，才表示拍法和工具都正常。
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
SHIFT, THRESH, MIN_BLOB, BG_LIMIT = 2, 48, 6, 0.005
DRIFT_STEP, DRIFT_LIMIT = 8, 0.05   # 左右兩條亮度變超過 DRIFT_STEP 的比例；轉 0.15° 時約 0.03

groups = defaultdict(dict)
for fn in sorted(os.listdir(SS)):
    m = RX.match(fn)
    if not m or (ONLY and m['sp'] not in ONLY):
        continue
    groups[(m['sp'], m['kind'], m['dist'], int(m['pitch']), int(m['yaw']))][int(m['f'])] = os.path.join(SS, fn)


def load(p):
    return np.asarray(Image.open(p).convert('RGB')).astype(np.int16)


def changed(a, b):
    """Pixels whose colour in b has no match in a within ±SHIFT px, or whose colour in a has none in b
    (both ways: a colour that appears and one that vanishes). Only pixels that differ at all are searched."""
    h, w, _ = a.shape
    ys, xs = np.nonzero(np.abs(a - b).max(2) > THRESH)
    out = np.zeros((h, w), bool)
    if len(ys) == 0:
        return out
    pa = np.pad(a, ((SHIFT, SHIFT), (SHIFT, SHIFT), (0, 0)), mode='edge')
    pb = np.pad(b, ((SHIFT, SHIFT), (SHIFT, SHIFT), (0, 0)), mode='edge')
    va, vb = a[ys, xs], b[ys, xs]
    best_b = np.full(len(ys), 999, np.int16)   # b's colour looked up around the same spot in a
    best_a = np.full(len(ys), 999, np.int16)
    for dy in range(-SHIFT, SHIFT + 1):
        for dx in range(-SHIFT, SHIFT + 1):
            yy, xx = ys + SHIFT + dy, xs + SHIFT + dx
            np.minimum(best_b, np.abs(vb - pa[yy, xx]).max(1), out=best_b)
            np.minimum(best_a, np.abs(va - pb[yy, xx]).max(1), out=best_a)
    hit = np.maximum(best_a, best_b) > THRESH
    out[ys[hit], xs[hit]] = True
    return out


def flicker_mask(fr):
    m = changed(fr[0], fr[1]) | changed(fr[1], fr[2])
    b = SHIFT + 2   # the picture edge: new content slides in when the view turns
    m[:b, :] = m[-b:, :] = False
    m[:, :b] = m[:, -b:] = False
    lab, n = ndimage.label(m, structure=np.ones((3, 3)))
    if n == 0:
        return m
    sizes = ndimage.sum(m, lab, range(1, n + 1))
    keep = np.zeros(n + 1, bool)
    keep[1:] = sizes >= MIN_BLOB
    return keep[lab]


def misaligned(fr):
    """Share of the left / right picture strips (sand and sky only) that changed: the camera did not sit still between frames."""
    h, w = fr[0].shape[:2]
    worst = 0.0
    for xs in (slice(4, int(w * .12)), slice(int(w * .88), w - 4)):
        st = [f[4:h - 4, xs] for f in fr]
        for a, b in ((st[0], st[1]), (st[1], st[2])):
            worst = max(worst, float(changed(a, b)[SHIFT:-SHIFT, SHIFT:-SHIFT].mean()))
    return worst


def drifted(fr):
    """Share of the left / right strips whose brightness moved by more than DRIFT_STEP: catches a camera that slid on
    low-contrast sand, which the colour test above misses."""
    h, w = fr[0].shape[:2]
    lum = [f.astype(np.int32) @ np.array([299, 587, 114]) // 1000 for f in fr]
    worst = 0.0
    for xs in (slice(4, int(w * .12)), slice(int(w * .88), w - 4)):
        for a, b in ((lum[0], lum[1]), (lum[1], lum[2])):
            worst = max(worst, float((np.abs(a[4:h - 4, xs] - b[4:h - 4, xs]) > DRIFT_STEP).mean()))
    return worst


results = defaultdict(list)
for key in sorted(groups):
    fr = groups[key]
    if len(fr) < 3:
        print('incomplete', key, sorted(fr))
        continue
    frames = [load(fr[i]) for i in range(3)]
    h, w = frames[0].shape[:2]
    bg = misaligned(frames)
    if bg <= BG_LIMIT and drifted(frames) > DRIFT_LIMIT:
        bg = BG_LIMIT + 0.0001   # slid on the sand: same verdict as a camera that moved
    if bg > BG_LIMIT:   # the camera moved, not the model: say so and leave the pose out of the count
        results[key[:2]].append(dict(dist=key[2], pitch=key[3], yaw=key[4], score=-1, bg=round(bg, 4), box=None, files=[fr[i] for i in range(3)], mask=None))
        continue
    # only look around the slime: near views fill the middle, the ~8-block views are a small box in the centre
    x0, x1, y0, y1 = (int(w * .12), int(w * .88), int(h * .04), int(h * .98)) if key[2] == 'near' else (w // 2 - 110, w // 2 + 110, h // 2 - 90, h // 2 + 90)
    sub = flicker_mask([f[y0:y1, x0:x1] for f in frames])
    m = np.zeros((h, w), bool)
    m[y0:y1, x0:x1] = sub
    score = int(m.sum())
    ys, xs = np.where(m)
    box = [int(xs.min()), int(ys.min()), int(xs.max()), int(ys.max())] if score else None
    results[key[:2]].append(dict(dist=key[2], pitch=key[3], yaw=key[4], score=score, bg=round(bg, 4), box=box, files=[fr[i] for i in range(3)], mask=m))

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
    skew = sum(1 for r in rows if r['score'] < 0)
    d.text((10, 8), f'閃爍檢查 {sp} {kind}：{len(rows)} 個機位，{bad} 個有換色（紅＝連拍之間換色）' + (f'，{skew} 個鏡頭沒對齊要重拍' if skew else ''), font=f24, fill=(255, 255, 255))
    d.text((10, 40), '每排 12 個方位（0°＝正面，每 30°）；前兩排近距離（平視、俯視），後兩排約 8 格（平視、俯視）。數字＝換色像素數', font=f18, fill=(200, 200, 200))
    for i, r in enumerate(rows):
        x, y = 10 + (i % cols) * (TW + 4), 70 + (i // cols) * (TH + 24)
        im = Image.open(r['files'][0]).convert('RGB')
        if r['score'] > 0:
            a = np.asarray(im).copy()
            mm = ndimage.binary_dilation(r['mask'], iterations=3)
            a[mm] = (0.35 * a[mm] + 0.65 * np.array([255, 0, 0])).astype(np.uint8)
            im = Image.fromarray(a)
        out.paste(im.resize((TW, TH), Image.LANCZOS), (x, y))
        col = (255, 90, 90) if r['score'] > 0 else (150, 150, 150) if r['score'] < 0 else (140, 220, 140)
        d.text((x + 2, y + TH + 2), f"{r['dist']} p{r['pitch']} {r['yaw']}°  " + ('鏡頭沒對齊' if r['score'] < 0 else str(r['score'])), font=f14, fill=col)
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
    print(f'{sp} {kind}: {bad}/{len(rows)} views changed colour' + (f', {skew} camera not still' if skew else '') + '; worst ' +
          ', '.join(f"{r['dist']} p{r['pitch']} {r['yaw']}° {r['score']}px" for r in top[:3]))
json.dump(summary, open(os.path.join(OUT, 'flicker_summary.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
