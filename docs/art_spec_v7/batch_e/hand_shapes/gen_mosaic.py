"""Mosaic 32 grid (SR1 slimepedia render, no SR2 icon): round glass body. Blue shards on top (b mid blue,
d deep blue, i indigo, c pale cyan beam, s light blue), a green patch g/G wrapping an orange patch o/O where
the face sits, and a pale glass rim w one cell inside the frame."""
import numpy as np
from scipy import ndimage
from collections import Counter
N, K = 32, 8
cross = ndimage.generate_binary_structure(2, 1)
def poly(*pts): return pts
def inside(pts, px, py):                     # 射線法
    c = False
    for (x1, y1), (x2, y2) in zip(pts, pts[1:] + pts[:1]):
        if (y1 > py) != (y2 > py) and px < x1 + (py - y1) * (x2 - x1) / (y2 - y1):
            c = not c
    return c
PARTS = [   # 後面的蓋前面的
    ('d', poly((2, 16), (4, 9), (9, 4), (16, 2.5), (24, 4), (29, 10), (31, 17), (29, 26), (22, 31), (9, 31), (2, 26))),
    ('b', poly((8, 6), (13, 4.6), (14.5, 7), (10.5, 14), (5, 16), (3.5, 13), (5, 9))),
    ('s', poly((3, 13.5), (6.5, 10.5), (9.5, 12.5), (6, 16.5), (3, 17))),
    ('b', poly((18, 6.2), (25, 6.5), (27.5, 10), (25.8, 12.5), (22.5, 11), (19, 10.8))),
    ('s', poly((19.5, 6.3), (23.5, 6.5), (21.5, 9.6), (18.2, 9.8))),
    ('i', poly((14.5, 3.4), (20.5, 3.6), (19, 5.4), (15.5, 5.2))),
    ('i', poly((26, 9.5), (28.6, 13), (28.4, 18), (26.6, 15))),
    ('c', poly((14.6, 6.4), (18, 7.4), (14, 14), (10.6, 14.2))),
    ('g', poly((6.8, 19.5), (8.3, 15.5), (11, 13.8), (13, 12.2), (18, 11.3), (22.5, 11), (25.8, 12.5), (26.5, 16),
               (25.5, 22), (24, 26), (19, 28.2), (10, 28.2), (7, 26))),
    ('G', poly((6.8, 19.5), (8.3, 15.5), (9.6, 14.6), (8.6, 19), (8.4, 27.4), (7, 26))),
    ('o', poly((8.5, 21), (12, 18.6), (18, 17.4), (22.5, 17.2), (24.6, 19.2), (24.6, 23), (21, 25.6), (15, 26.8), (10.4, 26.8), (8.6, 24.6))),
    ('O', poly((10.4, 26.8), (15, 26.8), (21, 25.6), (22.2, 26.6), (15, 27.8), (10.6, 27.8))),
]
def body(px, py):
    return abs((px - 16.0) / 14.0) ** 2.2 + abs((py - 16.4) / (13.3 if py < 16.4 else 13.0)) ** 2.2 <= 1
def paint(px, py):
    if not body(px, py): return '.'
    c = 'd'
    for ch, pp in PARTS:
        if inside(pp, px, py): c = ch
    return c
g = np.array([[Counter(paint(x + (i + 0.5) / K, y + (j + 0.5) / K) for i in range(K) for j in range(K)).most_common(1)[0][0]
               for x in range(N)] for y in range(N)])
bn = g != '.'
ring = bn & ~ndimage.binary_erosion(bn, structure=cross, border_value=0)
rim = bn & ~ring & ndimage.binary_dilation(ring, structure=cross)
g[rim & np.isin(g, list('dbsic'))] = 'w'                                # 玻璃邊：藍色碎片那幾段才有，綠、橘的地方不畫
print(chr(10).join(''.join(r) for r in g))
