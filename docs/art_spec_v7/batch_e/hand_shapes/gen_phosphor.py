"""Phosphor 32 grid: blue body a, flat glow (lavender ring g + yellow disk y), pale wings p (behind body),
curly lavender antennae e."""
import math
import numpy as np
from collections import Counter
N, K = 32, 8
def ell(px, py, cx, cy, rx, ry, ang=0.0, pw=2.0):
    c, s = math.cos(ang), math.sin(ang)
    u = (px - cx) * c + (py - cy) * s; v = -(px - cx) * s + (py - cy) * c
    return abs(u / rx) ** pw + abs(v / ry) ** pw <= 1
def seg(px, py, a, b, w):
    ax, ay = a; bx, by = b
    dx, dy = bx - ax, by - ay
    t = max(0, min(1, ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy)))
    return (px - ax - t * dx) ** 2 + (py - ay - t * dy) ** 2 <= (w / 2) ** 2
def body(px, py):
    if py > 18.3:
        return ell(px, py, 15.75, 18.3, 10.9, 10.8, pw=2.6)
    return ell(px, py, 15.75, 18.3, 10.9, 11.4)
def paint(px, py):
    c = '.'
    if ell(px, py, 6.0, 9.2, 6.3, 3.1, math.radians(42)): c = 'p'
    if ell(px, py, 25.7, 7.8, 5.5, 3.1, math.radians(-54)): c = 'p'
    if body(px, py):
        c = 'a'
        if ell(px, py, 15.9, 20.0, 6.4, 6.4): c = 'g'
        if ell(px, py, 15.9, 19.4, 4.7, 4.7): c = 'y'
    # 觸角（左：小圓頭＋斜柄；右：直柄＋往左捲的圓頭）
    if ell(px, py, 6.2, 4.8, 2.2, 2.2) or seg(px, py, (7.4, 6.2), (11.4, 9.6), 2.6): c = 'e'
    if seg(px, py, (17.6, 9.0), (17.6, 5.0), 2.6) or ell(px, py, 15.4, 3.4, 2.2, 2.2): c = 'e'
    return c
rows = []
for y in range(N):
    r = ''
    for x in range(N):
        v = Counter(paint(x + (i + 0.5) / K, y + (j + 0.5) / K) for i in range(K) for j in range(K))
        ch, n = v.most_common(1)[0]
        if ch == '.' and n < K * K * 0.55: ch = Counter({k: c for k, c in v.items() if k != '.'}).most_common(1)[0][0]
        r += ch
    rows.append(r)

# 左觸角疊在左翅膀上：翅膀貼著觸角的那一圈改成深框，把觸角圍出來
g = [list(r) for r in rows]
for y in range(N):
    for x in range(N // 2):
        if g[y][x] == 'p' and any(0 <= y + dy < N and rows[y + dy][x + dx] == 'e'
                                  for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            g[y][x] = 'D'
print(chr(10).join(''.join(r) for r in g))
