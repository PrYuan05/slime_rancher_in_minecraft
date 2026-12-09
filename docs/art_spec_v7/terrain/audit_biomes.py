"""Continuity audit for the other islands' full-cube terrain blocks (Ember Valley, Starlight Strand, Powderfall).

For every block whose blockstate uses cube_all / cube_column / cube_bottom_top with island textures:
- self tiling: seam step across the wrap / 90th percentile of interior steps (same metric as paint_rf_connected,
  limit 1.15), left-right and top-bottom
- grass blocks (cube_bottom_top): does the side's first row continue the top's edge? (mean luminance difference
  of side row 0 vs top row 15 / row 0 / col 0 / col 15, in luminance units; RF's synced grass is 0)
- flatness: biggest single colour share and the share of neighbouring pixels that differ
Writes build/previews/biome_audit.png (each texture tiled 3x3) and prints a table.
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

sys.stdout.reconfigure(encoding='utf-8')
ROOT = Path(__file__).resolve().parents[3]
A = ROOT / 'src/main/resources/assets/mcslime'
PREFIX = ('ember_', 'ev_', 'ss_', 'starlight_', 'frozen_', 'icy_', 'sr2_snow', 'sr2_glacier')
LIMIT = 1.15


def lum(a):
    return a[..., :3].astype(float) @ [.2126, .7152, .0722]


def tex(ref):
    return np.array(Image.open(A / 'textures/block' / (ref.split('/')[-1] + '.png')).convert('RGBA'))


def seam(a):
    L = lum(a[:16])                                    # animated strips: first frame
    h = np.abs(L[:, -1] - L[:, 0]).mean() / max(1e-6, np.percentile(np.abs(np.diff(L, axis=1)).mean(axis=0), 90))
    v = np.abs(L[-1] - L[0]).mean() / max(1e-6, np.percentile(np.abs(np.diff(L, axis=0)).mean(axis=1), 90))
    return h, v


def flat(a):
    a = a[:16]
    cols, n = np.unique(a[..., :3].reshape(-1, 3), axis=0, return_counts=True)
    diff = (np.any(a[:, 1:, :3] != a[:, :-1, :3], -1).mean() + np.any(a[1:, :, :3] != a[:-1, :, :3], -1).mean()) / 2
    return n.max() / n.sum(), diff, len(cols)


def blocks():
    out = []
    for bs in sorted((A / 'blockstates').glob('*.json')):
        if not bs.stem.startswith(PREFIX):
            continue
        refs = {m.split('/')[-1] for m in json.dumps(json.load(open(bs, encoding='utf-8'))).split('"') if m.startswith('mcslime:block/')}
        for r in sorted(refs):
            mp = A / 'models/block' / f'{r}.json'
            if not mp.exists():
                continue
            m = json.load(open(mp, encoding='utf-8'))
            parent = m.get('parent', '')
            if any(p in parent for p in ('cube_all', 'cube_column', 'cube_bottom_top')):
                out.append((bs.stem, r, parent.split('/')[-1], m['textures']))
    return out


def main():
    rows, seen = [], {}
    for bstate, model, parent, t in blocks():
        for key, ref in t.items():
            if key == 'particle' or ref in seen:
                continue
            a = tex(ref)
            seen[ref] = a
            h, v = seam(a)
            mx, diff, nc = flat(a)
            rows.append((ref.split('/')[-1], h, v, mx, diff, nc))
        if parent == 'cube_bottom_top':
            top, side = lum(tex(t['top'])[:16]), lum(tex(t['side'])[:16])
            d = {'南': top[15], '北': top[0][::-1], '東': top[:, 15][::-1], '西': top[:, 0]}
            gap = {k: np.abs(side[0] - e).mean() for k, e in d.items()}
            print(f'草頂↔側面 {model:28} ' + '  '.join(f'{k}{g:5.1f}' for k, g in gap.items()))
    print()
    bad = 0
    for n, h, v, mx, diff, nc in rows:
        flag = '⚠' if max(h, v) > LIMIT else 'ok'
        bad += flag != 'ok'
        fl = ' 偏平' if mx > .40 or diff < .55 else ''
        print(f'{flag:2} {n:30} 左右 {h:.2f} 上下 {v:.2f}  最大單色 {mx:.0%} 相鄰不同 {diff:.0%} 色數 {nc}{fl}')
    print(f'== 接縫明顯：{bad} 項 / {len(rows)}')
    font = ImageFont.truetype('C:/Windows/Fonts/msjh.ttc', 12)
    cols = 8
    sheet = Image.new('RGBA', (cols * 156, ((len(rows) + cols - 1) // cols) * 170), (30, 30, 30, 255))
    d = ImageDraw.Draw(sheet)
    for i, (n, *_r) in enumerate(rows):
        im = Image.fromarray(seen['mcslime:block/' + n][:16], 'RGBA')
        t3 = Image.new('RGBA', (48, 48))
        for x in range(3):
            for y in range(3):
                t3.paste(im, (x * 16, y * 16))
        x0, y0 = (i % cols) * 156, (i // cols) * 170
        sheet.paste(t3.resize((144, 144), Image.NEAREST), (x0 + 6, y0 + 4))
        d.text((x0 + 6, y0 + 150), n, fill=(255, 230, 120), font=font)
    sheet.save(ROOT / 'build/previews/biome_audit.png')


if __name__ == '__main__':
    main()
