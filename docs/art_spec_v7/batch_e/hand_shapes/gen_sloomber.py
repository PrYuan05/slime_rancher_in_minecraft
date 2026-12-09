"""Sloomber 32 grid: dome (blue rim e, lavender d, pink face disk b) behind a round fluffy cloud of puffs.
Each puff is a/c (light spot); where a front puff overlaps a back puff or the dome its edge is a darker lilac f line."""
import numpy as np
from scipy import ndimage
from collections import Counter
N, K = 32, 8
cross = ndimage.generate_binary_structure(2, 1)
def ell(px, py, cx, cy, rx, ry):
    return ((px - cx) / rx) ** 2 + ((py - cy) / ry) ** 2 <= 1
PUFFS = [  # back → front
    (5.4, 17.2, 3.4), (26.2, 17.2, 3.2), (9.2, 22.4, 5.0), (23.0, 22.4, 5.0), (16.2, 23.2, 3.9)]
FILL = (16.2, 21.6, 4.2)      # 中間補滿（不畫分界線）
def paint(px, py):
    c, k = '.', -1
    if ell(px, py, 16.8, 14.2, 9.8, 10.0): c = 'e'
    if ell(px, py, 17.0, 14.6, 8.6, 8.8): c = 'd'
    if ell(px, py, 17.4, 13.4, 6.6, 6.1): c = 'b'
    if ell(px, py, FILL[0], FILL[1], FILL[2], FILL[2]): c, k = 'a', 9
    for i, (cx, cy, r) in enumerate(PUFFS):
        if ell(px, py, cx, cy, r, r):
            c, k = 'a', i
            if r >= 4.5 and ell(px, py, cx - 0.4 * r, cy - 0.4 * r, 0.4 * r, 0.32 * r): c = 'c'
    return c + (str(k) if k >= 0 else '')
cells = [[Counter(paint(x + (i + 0.5) / K, y + (j + 0.5) / K) for i in range(K) for j in range(K)).most_common(1)[0][0]
          for x in range(N)] for y in range(N)]
g = np.array([[c[0] for c in r] for r in cells])
kid = np.array([[int(c[1:]) if len(c) > 1 else -1 for c in r] for r in cells])
bn = g != '.'
for _ in range(2):                                   # 1 格的凸點不要
    nb = ndimage.convolve(bn.astype(int), np.array([[0, 1, 0], [1, 0, 1], [0, 1, 0]]), mode='constant')
    bn &= nb >= 2
g[~bn] = '.'; kid[~bn] = -1
ring = bn & ~ndimage.binary_erosion(bn, structure=cross, border_value=0)
cloud = kid >= 0
line = np.zeros_like(cloud)
for k in range(len(PUFFS)):                       # 前面那朵的邊，壓在後面那朵或圓頂上：深一點的紫線
    behind = (~cloud & bn) | ((kid >= 0) & (kid < k)) | (kid == 9)
    line |= (kid == k) & ndimage.binary_dilation(behind, structure=cross)
g[line & ~ring] = 'f'
fm = g == 'f'                                        # 斷掉的單格線點不要（雲裡不要雜點）
nf = ndimage.convolve(fm.astype(int), np.ones((3, 3), int), mode='constant') - fm
g[fm & (nf < 1)] = 'a'
print('\n'.join(''.join(r) for r in g))
