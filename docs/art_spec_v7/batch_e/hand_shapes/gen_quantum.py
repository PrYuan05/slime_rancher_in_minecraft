"""Quantum 32 grid: yellow dome a with a light swirl b, then a neck, a wide afterimage band, a neck and a bottom band
(all one connected shape so nothing floats)."""
import math
import numpy as np
from collections import Counter
N, K = 32, 8
def ell(px, py, cx, cy, rx, ry, pw=2.0):
    return abs((px - cx) / rx) ** pw + abs((py - cy) / ry) ** pw <= 1
def cap(px, py, x0, x1, y0, y1):            # 圓頭長條
    r = (y1 - y0) / 2; cy = (y0 + y1) / 2
    if x0 + r <= px <= x1 - r: return y0 <= py <= y1
    cx = x0 + r if px < x0 + r else x1 - r
    return (px - cx) ** 2 + (py - cy) ** 2 <= r * r
def swirl(px, py):                          # 螺旋：從中心往外逆時針 1.5 圈、橫向拉長，最外圈停在右上（照原圖，繞過兩隻眼睛）
    dx, dy = (px - 17.4) / 1.34, py - 10.0
    r = math.hypot(dx, dy)
    ang = math.atan2(dy, dx)
    base = (math.radians(120) - ang) % (2 * math.pi)
    for k in range(3):
        t = base + 2 * math.pi * k
        if t > 3.0 * math.pi: break
        if abs(r - (0.8 + 0.78 * t)) < 0.6: return True
    return False
def paint(px, py):
    c = '.'
    if py <= 19.0 and ell(px, py, 16.0, 12.6, 14.0, 10.8, 2.6 if py < 12.6 else 4.0): c = 'a'   # 圓頂加大，佔掉四角多出來的白
    if c == 'a' and swirl(px, py): c = 'b'
    if cap(px, py, 13.6, 23.2, 16.0, 21.0): c = 'a'          # 圓頂下的脖子（裡面有原圖的白點）
    if cap(px, py, 5.0, 29.0, 21.0, 25.0): c = 'a'           # 寬的殘影帶
    if cap(px, py, 15.6, 19.4, 24.0, 27.4): c = 'a'          # 中間的細脖子
    if cap(px, py, 10.6, 23.4, 27.0, 30.0): c = 'a'          # 最下面的殘影帶
    return c
g = [''.join(Counter(paint(x + (i + 0.5) / K, y + (j + 0.5) / K) for i in range(K) for j in range(K)).most_common(1)[0][0]
             for x in range(N)) for y in range(N)]
print('\n'.join(g))
