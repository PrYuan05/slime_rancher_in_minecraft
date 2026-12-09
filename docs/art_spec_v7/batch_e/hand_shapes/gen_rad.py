"""Rad 32 grid: rounded-trapezoid green body a with a light-green rim l one cell inside the frame,
thicker wavy bulges at the bottom corners and a bump top-left, plus one 2x2 bubble bottom-right."""
import numpy as np
from scipy import ndimage
from collections import Counter
N, K = 32, 8
cross = ndimage.generate_binary_structure(2, 1)
HW = [(2.9, 5.2), (3.6, 7.0), (4.6, 8.7), (6.0, 10.3), (8.0, 12.0), (10.0, 13.2), (12.0, 13.9), (14.0, 14.1), (22.0, 14.1), (24.0, 13.6), (26.0, 12.2), (27.6, 10.0), (28.9, 6.6)]
def half(py):
    if py < HW[0][0] or py > HW[-1][0]: return -1
    for (y1, w1), (y2, w2) in zip(HW, HW[1:]):
        if y1 <= py <= y2:
            return w1 + (w2 - w1) * (py - y1) / (y2 - y1)
def ell(px, py, cx, cy, rx, ry):
    return ((px - cx) / rx) ** 2 + ((py - cy) / ry) ** 2 <= 1
def paint(px, py):
    if abs(px - 16.0) > half(py): return '.'
    if ell(px, py, 4.4, 24.2, 2.7, 2.6) or ell(px, py, 26.2, 26.4, 3.2, 1.9) or ell(px, py, 9.4, 5.9, 2.0, 1.0):
        return 'l'                                   # 左下、右下、左上的淡綠鼓起（原圖的波浪邊）
    return 'a'
g = np.array([[Counter(paint(x + (i + 0.5) / K, y + (j + 0.5) / K) for i in range(K) for j in range(K)).most_common(1)[0][0]
               for x in range(N)] for y in range(N)])
bn = g != '.'
ring = bn & ~ndimage.binary_erosion(bn, structure=cross, border_value=0)
g[bn & ~ring & ndimage.binary_dilation(ring, structure=cross)] = 'l'     # 框內一圈淡綠
for y, x in [(22, 25), (22, 26), (23, 25), (23, 26), (20, 26), (23, 8), (6, 13)]:
    g[y, x] = 'l'                                                        # 原圖的泡泡
print(chr(10).join(''.join(r) for r in g))
