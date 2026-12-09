"""Crystal slime 32 grid: purple body a; thick faceted crystals (light e left facet, mid d right facet, dark b base),
yellow g / red i rim on the outside edge like SR2; bottom hanging spikes removed."""
import math
import numpy as np
from scipy import ndimage
from collections import Counter
N, K = 32, 8
cross = ndimage.generate_binary_structure(2, 1)
def inside(poly, x, y):
    c = False
    for i in range(len(poly)):
        x1, y1 = poly[i]; x2, y2 = poly[(i + 1) % len(poly)]
        if (y1 > y) != (y2 > y) and x < (x2 - x1) * (y - y1) / (y2 - y1) + x1:
            c = not c
    return c
CR = [  # polygon, tip, base, rim colour, front(on body)；後面的先畫，水晶互相稍微重疊
    ([(21.0, 1.8), (23.4, 1.8), (24.6, 8.0), (23.0, 9.6), (19.2, 9.4), (18.8, 5.6)], (22.2, 1.8), (21.4, 9.4), 'I', False),
    ([(3.6, 2.4), (9.4, 2.4), (13.8, 7.6), (13.2, 13.4), (8.2, 12.6), (3.6, 7.0)], (4.4, 3.0), (12.0, 12.6), 'g', False),
    ([(15.2, 2.4), (18.0, 2.4), (19.8, 6.6), (19.4, 11.2), (15.0, 11.2), (12.8, 6.4)], (16.6, 2.4), (17.2, 11.0), None, False),
    ([(25.4, 8.4), (28.2, 8.4), (28.6, 12.6), (25.2, 13.2)], (27.8, 8.6), (25.6, 12.6), 'I', False),
    ([(2.2, 12.6), (7.8, 12.4), (9.8, 15.2), (7.8, 17.2), (2.2, 16.4)], (2.2, 14.4), (9.0, 15.0), 'g', False),
    ([(2.2, 17.4), (7.6, 17.6), (9.6, 20.8), (7.8, 23.0), (2.4, 22.2)], (2.4, 20.0), (9.0, 20.6), 'i', False),
    ([(9.6, 22.4), (12.6, 22.0), (13.0, 25.4), (9.8, 25.8)], (9.8, 22.4), (12.6, 25.4), None, True),
]
def body(px, py):
    return ((px - 18.2) / 10.8) ** 2 + ((py - 18.8) / 9.5) ** 2 <= 1
def paint(px, py):
    c, k = '.', -1
    for i, (poly, tip, base, rim, front) in enumerate(CR):
        if not front and inside(poly, px, py): c, k = 'x', i
    if body(px, py) and not (k == 2 and py < 9.6): c, k = 'a', -1      # 中間那根在身體前面一點
    for i, (poly, tip, base, rim, front) in enumerate(CR):
        if front and inside(poly, px, py): c, k = 'x', i
    if c == 'x':
        poly, tip, base, rim, front = CR[k]
        ax, ay = base[0] - tip[0], base[1] - tip[1]
        t = ((px - tip[0]) * ax + (py - tip[1]) * ay) / (ax * ax + ay * ay)
        side = ax * (py - tip[1]) - ay * (px - tip[0])
        c = 'b' if t > 0.8 else ('e' if side < 0 else 'd')
        c = c + str(k)
    return c
grid = []
for y in range(N):
    r = []
    for x in range(N):
        v = Counter(paint(x + (i + 0.5) / K, y + (j + 0.5) / K) for i in range(K) for j in range(K))
        ch, n = v.most_common(1)[0]
        if ch == '.' and n < K * K * 0.55: ch = Counter({k: c for k, c in v.items() if k != '.'}).most_common(1)[0][0]
        r.append(ch)
    grid.append(r)
g = np.array([[c[0] for c in r] for r in grid])
kid = np.array([[int(c[1:]) if len(c) > 1 else -1 for c in r] for r in grid])
bn = g != '.'
for _ in range(2):   # 1 格的尖刺不要
    nb = ndimage.convolve(bn.astype(int), np.array([[0, 1, 0], [1, 0, 1], [0, 1, 0]]), mode='constant')
    bn &= nb >= 2
g[~bn] = '.'
ring = bn & ~ndimage.binary_erosion(bn, structure=cross, border_value=0)
inner = ndimage.binary_dilation(ring, structure=cross) & bn & ~ring
for k, (poly, tip, base, rim, front) in enumerate(CR):
    if rim:
        if rim == 'I':                                            # 右上、右邊兩根（使用者選的第一版）：兩側都紅邊
            g[inner & (kid == k) & (g != 'b')] = 'i'
        else:
            g[inner & (kid == k) & (g == ('e' if rim == 'g' else 'd'))] = rim   # 水晶外緣：亮面那側黃、暗面那側紅（和原圖一樣）

# 重疊：後面那根貼著前面那根的一格改成深藍（被擋住的陰影），兩根才分得開
for k in range(len(CR)):
    front_k = ndimage.binary_dilation(kid == k, structure=cross)
    for j in range(k):
        g[front_k & (kid == j) & (g != '.') & ~ring] = 'b'
# 水晶根部在身體上的陰影：身體裡、貼著水晶下方 1~2 格
xt = np.isin(g, ['b', 'd', 'e', 'g', 'i'])
sh = np.zeros_like(xt)
for dy, dx in ((1, 0), (1, 1), (0, 1)):
    sh |= np.roll(np.roll(xt, dy, 0), dx, 1)
g[sh & (g == 'a') & ~ring] = 's'
print(chr(10).join(''.join(r) for r in g))
