"""Flutter 32 grid: big left wing + small lower wing (navy n frame/veins, red w cells), right slim wing,
body a with orange rim e, two antennae k (2 cells wide)."""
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
def seg(px, py, a, b, w):
    ax, ay = a; bx, by = b
    dx, dy = bx - ax, by - ay
    t = max(0, min(1, ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy)))
    return (px - ax - t * dx) ** 2 + (py - ay - t * dy) ** 2 <= (w / 2) ** 2
UP = [(2.0, 6.6), (5.4, 6.2), (11.0, 10.6), (15.0, 14.0), (13.6, 18.4), (10.6, 20.0), (6.6, 19.8), (3.4, 16.4), (2.0, 11.0)]
LO = [(7.2, 20.4), (11.4, 20.0), (12.4, 24.6), (10.6, 26.4), (7.6, 24.8)]
RW = [(26.0, 4.0), (28.0, 3.6), (29.0, 8.0), (29.0, 15.0), (25.6, 15.0), (25.8, 8.0)]
VEINS = [((4.4, 8.6), (12.6, 16.8)), ((3.0, 12.4), (8.6, 12.4)), ((6.0, 12.4), (6.0, 19.0)), ((8.4, 21.8), (12.0, 23.0)), ((26.0, 9.5), (27.5, 9.5))]
def body(px, py):
    return ((px - 20.1) / 9.5) ** 2 + ((py - 20.5) / 9.1) ** 2 <= 1
def wing(px, py):
    return inside(UP, px, py) or inside(LO, px, py) or inside(RW, px, py)
import math
def ell(px, py, cx, cy, rx, ry, ang=0.0):
    c, sn = math.cos(ang), math.sin(ang)
    u = (px - cx) * c + (py - cy) * sn; v = -(px - cx) * sn + (py - cy) * c
    return (u / rx) ** 2 + (v / ry) ** 2 <= 1
CELLS = [(9.2, 12.4, 5.2, 1.7, math.pi / 4), (4.2, 8.4, 1.0, 0.9, 0), (3.4, 11.0, 0.9, 1.6, 0), (5.0, 14.2, 1.6, 1.4, 0),
         (8.4, 17.4, 2.0, 1.3, 0.3), (9.8, 23.0, 1.5, 1.6, 0), (27.4, 6.8, 0.6, 2.2, 0), (27.4, 12.0, 0.6, 2.2, 0)]
def vein(px, py):
    return not any(ell(px, py, *c) for c in CELLS)
def cell(fn, x, y):
    return sum(fn(x + (i + 0.5) / K, y + (j + 0.5) / K) for i in range(K) for j in range(K)) / (K * K)
B = np.array([[cell(body, x, y) >= 0.5 for x in range(N)] for y in range(N)])
B[29, :] = False; B[11, :] = False                                   # 底部 2 格小凸起、頭頂 1 格不要
W = np.array([[cell(wing, x, y) >= 0.5 for x in range(N)] for y in range(N)]) & ~B
V = np.array([[cell(vein, x, y) >= 0.5 for x in range(N)] for y in range(N)])
wing_edge = W & ~ndimage.binary_erosion(W | B, structure=cross, border_value=0)    # 翅膀外緣（對外）
wing_body = W & ndimage.binary_dilation(B, structure=cross)                        # 翅膀貼著身體那一圈
g = np.full((N, N), '.', dtype='<U1')
g[W] = 'w'
g[W & (V | wing_edge | wing_body)] = 'n'
g[B] = 'a'
ANT = [  # (row, x0, x1)：彎的觸角
    (3, 15, 16), (4, 15, 16), (5, 15, 16), (6, 15, 16), (7, 16, 17), (8, 16, 17), (9, 17, 18), (10, 17, 18),
    (11, 18, 19), (12, 18, 19), (13, 19, 20), (14, 19, 20), (15, 19, 20),
    (2, 23, 24), (3, 23, 24), (4, 23, 24), (5, 22, 23), (6, 22, 23), (7, 22, 23), (8, 22, 23), (9, 23, 24),
    (10, 23, 24), (11, 23, 24), (12, 23, 24), (13, 23, 24), (14, 23, 24)]
for y, x0, x1 in ANT:
    g[y, x0:x1 + 1] = 'k'

bn = g != '.'
ring = bn & ~ndimage.binary_erosion(bn, structure=cross, border_value=0) & ~np.isin(g, ['n', 'k'])
g[B & ~ring & ~(g == 'k') & ndimage.binary_dilation(ring | W, structure=cross)] = 'e'      # 身體框內、貼翅膀：一圈橘邊
print(chr(10).join(''.join(r) for r in g))
