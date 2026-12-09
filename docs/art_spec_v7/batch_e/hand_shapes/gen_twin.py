"""Twin 32 grid: round body, blue half (B outer, cyan C band) and red half (A, light d below the face), flat shapes;
two floating balls (red top-left, blue right) with their own frame, not glued into spikes."""
import math
import numpy as np
from scipy import ndimage
from collections import Counter
N, K = 32, 8
cross = ndimage.generate_binary_structure(2, 1)
def ell(px, py, cx, cy, rx, ry, pw=2.0):
    return abs((px - cx) / rx) ** pw + abs((py - cy) / ry) ** pw <= 1
def body(px, py):
    return ell(px, py, 15.5, 17.6, 13.3, 12.1, 2.0 if py < 17.6 else 2.5)
BND = [(19.6, 5.0), (19.2, 8.6), (17.4, 11.6), (12.6, 13.2), (10.0, 16.0), (9.5, 20.0), (9.8, 25.0), (11.0, 30.0)]
def red_side(px, py):            # 紅藍分界線右邊
    for (x1, y1), (x2, y2) in zip(BND, BND[1:]):
        if y1 <= py <= y2:
            return px > x1 + (x2 - x1) * (py - y1) / (y2 - y1)
    return py < BND[0][1] and px > BND[0][0]
def paint(px, py):
    c = '.'
    if body(px, py):
        if red_side(px, py):
            c = 'a'
        else:
            c = 'b'
            if not ell(px, py, 15.6, 18.2, 10.6, 9.4) and ell(px, py, 15.5, 17.8, 12.0, 10.9): c = 'c'
    if ell(px, py, 4.7, 4.6, 3.1, 3.1):
        c = 'a'
    if ell(px, py, 26.5, 16.6, 2.9, 2.9):
        c = 'b' if not ell(px, py, 26.5, 16.8, 1.5, 1.5) else 'c'
    return c
g = np.array([[Counter(paint(x + (i + 0.5) / K, y + (j + 0.5) / K) for i in range(K) for j in range(K)).most_common(1)[0][0]
               for x in range(N)] for y in range(N)])
# 右邊的藍球疊在身體前面：球外圍一圈（在身體裡的那部分）畫深框，球和身體分開
ball = np.isin(g, ['b', 'c'])
ball[:12] = False; ball[22:] = False; ball[:, :23] = False
nbb = ndimage.convolve(ball.astype(int), np.array([[0, 1, 0], [1, 0, 1], [0, 1, 0]]), mode='constant')
g[ball & (nbb <= 1)] = 'a'; ball &= nbb >= 2                 # 球底 1 格凸點不要
edge = ndimage.binary_dilation(ball, structure=cross) & ~ball & (g != '.')
g[edge] = 'D'
print('\n'.join(''.join(r) for r in g))
