"""python -I srcells.py name [k] : SR2 colours per 32 cell in the hires frame (body bbox, margin 2) + big ref image"""
import sys
sys.path.insert(0, 'docs/art_spec_v7/batch_e')
import sr2_icons as S
import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage
from collections import Counter
name = sys.argv[1]; K = int(sys.argv[2]) if len(sys.argv) > 2 else 8
src = Image.open(S.icons('slimes')[name][0]).convert('RGBA')
sq = np.asarray(src).astype(int)
sb = ndimage.binary_fill_holes((sq[..., 3] > 128) & ~(sq[..., :3].min(axis=2) > 235))
sb = ndimage.binary_opening(sb, structure=S.disk(max(2, src.size[0] // 36)))
ys, xs = np.nonzero(sb)
src = src.crop((xs.min(), ys.min(), xs.max() + 1, ys.max() + 1))
n, Z, m = 32, 8, 2
side = max(src.size); inner = (n - 2 * m) * Z; sc = inner / side
ref = Image.new('RGBA', (256, 256), (0, 0, 0, 0))
rs = src.resize((round(src.size[0] * sc), round(src.size[1] * sc)), Image.LANCZOS)
ref.alpha_composite(rs, ((256 - rs.size[0]) // 2, (256 - rs.size[1]) // 2))
q = np.asarray(ref).astype(int)
op = q[..., 3] > 128
body = ndimage.binary_fill_holes(op & ~(q[..., :3].min(axis=2) > 235))
cnt = Counter('#%02X%02X%02X' % tuple(q[y, x, :3]) for y, x in zip(*np.nonzero(body)))
pal = [h for h, c in cnt.most_common(K)]
P = {h: np.array(S.hx(h)[:3]) for h in pal}
letters = dict(zip(pal, 'abcdefghijk'))
cov = body.reshape(32, 8, 32, 8).mean(axis=(1, 3))
print('    ' + ''.join(str(i % 10) for i in range(32)))
for y in range(32):
    row = ''
    for x in range(32):
        if cov[y, x] < 0.5: row += '.'; continue
        blk = q[y * 8:(y + 1) * 8, x * 8:(x + 1) * 8, :3].reshape(-1, 3)
        v = Counter(min(P, key=lambda h: np.abs(px - P[h]).sum()) for px in blk)
        row += letters[v.most_common(1)[0][0]]
    print(f'{y:2d}  {row}')
print(letters, [cnt[h] for h in pal])
bg = Image.new('RGBA', (256, 256), (52, 54, 64, 255)); bg.alpha_composite(ref)
g = bg.resize((768, 768), Image.LANCZOS); d = ImageDraw.Draw(g)
for i in range(33):
    d.line([(i * 24, 0), (i * 24, 768)], fill=(255, 255, 0, 90)); d.line([(0, i * 24), (768, i * 24)], fill=(255, 255, 0, 90))
g.save(sys.argv[3] if len(sys.argv) > 3 else 'ref_grid.png')
