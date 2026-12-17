"""Before (main) / after (this branch) / difference x40 of the 8 teleporter colours + home portal, frozen scene
(MCSLIME_CAPTURE_STAGE=review_tp_palettes in both worktrees, the same run/options.txt).
Run from the repo root: python -I docs/collab/models_review/grey_labyrinth_portal/make_tp_diff.py <baseline screenshots dir>"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont

B, A = Path(sys.argv[1]), Path('run/screenshots')
F = ImageFont.truetype('C:/Windows/Fonts/msjh.ttc', 18)
rows, lines = [], []
for n in ['tp_palettes_a.png', 'tp_palettes_b.png', 'tp_palettes_side.png']:
    a = np.asarray(Image.open(A / n).convert('RGB')).astype(int)
    b = np.asarray(Image.open(B / n).convert('RGB')).astype(int)
    d = np.abs(a - b).max(2)
    lines.append(f'{n}: 最大差 {d.max()}/255，差 >2 的像素 {(d > 2).sum()}')
    rows.append((Image.fromarray(b.astype(np.uint8)), Image.fromarray(a.astype(np.uint8)),
                 Image.fromarray(np.clip(np.stack([d * 40] * 3, 2), 0, 255).astype(np.uint8)), lines[-1]))
W, H = 427, 240
sheet = Image.new('RGB', (W * 3 + 20, 40 + len(rows) * (H + 30)), (24, 24, 30))
dr = ImageDraw.Draw(sheet)
for j, t in enumerate(['main（改之前）', '這個分支（改之後）', '差異 ×40（黑 = 相同）']):
    dr.text((j * (W + 10), 10), t, font=F, fill=(230, 230, 230))
for i, (b, a, d, t) in enumerate(rows):
    y = 40 + i * (H + 30)
    for j, im in enumerate((b, a, d)):
        sheet.paste(im.resize((W, H)), (j * (W + 10), y))
    dr.text((0, y + H + 4), t, font=F, fill=(200, 200, 200))
out = Path('docs/collab/models_review/grey_labyrinth_portal/tp_palettes_before_after.jpg')
sheet.save(out, quality=90)
print(out); print('\n'.join(lines))
