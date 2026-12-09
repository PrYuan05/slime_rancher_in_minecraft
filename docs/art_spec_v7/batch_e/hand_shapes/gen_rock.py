"""Paint rock slime 32 grid: faceted thick stone spikes (light left facet d, mid right facet c, base shadow b)."""
import math
from collections import Counter
N, K = 32, 8
raw = [r for r in open(__import__('pathlib').Path(__file__).with_name('rock_rows.txt')).read().split('\n') if r]
SP = [  # (polygon, tip, base centre) painted in order (back first)
    ([(13.0, 2.6), (15.8, 2.4), (18.4, 7.6), (19.0, 14.8), (10.8, 14.8), (11.4, 7.6)], (14.4, 2.4), (14.9, 14.8)),   # centre
    ([(3.8, 4.8), (6.6, 4.4), (10.6, 9.6), (11.8, 15.6), (4.0, 16.6), (3.4, 10.0)], (5.2, 4.6), (8.0, 16.0)),        # left
    ([(25.0, 3.4), (27.8, 3.0), (28.9, 8.2), (28.8, 15.2), (19.8, 15.6), (21.2, 9.6)], (26.4, 3.2), (24.3, 15.4)),   # right
    ([(1.8, 13.2), (5.8, 11.8), (7.8, 16.4), (2.8, 16.6)], (2.0, 13.4), (5.3, 16.5)),                                # far left
    ([(26.8, 12.8), (29.8, 13.8), (29.9, 16.8), (25.8, 16.8)], (29.6, 13.6), (27.8, 16.8)),                          # far right
    ([(9.6, 10.4), (12.0, 9.8), (14.6, 13.0), (14.2, 16.0), (8.4, 16.0), (8.2, 12.8)], (10.8, 10.0), (11.3, 16.0)),    # 根部左小石
    ([(18.4, 9.8), (20.8, 10.4), (23.0, 13.2), (22.8, 16.0), (17.0, 16.0), (16.8, 12.8)], (19.6, 10.0), (19.9, 16.0)), # 根部右小石
]
def inside(poly, x, y):
    c = False
    for i in range(len(poly)):
        x1, y1 = poly[i]; x2, y2 = poly[(i + 1) % len(poly)]
        if (y1 > y) != (y2 > y) and x < (x2 - x1) * (y - y1) / (y2 - y1) + x1:
            c = not c
    return c
def paint(px, py):
    c = '.'
    cx, cy = int(px), int(py)
    if 10 <= cy < 16 and raw[cy][cx] != '.':
        c = 'b'                                           # 石刺之間的陰影
    if cy >= 16 and raw[cy][cx] != '.':
        c = 'a'
    for (sx, sy, rx, ry) in ((7.9, 26.0, 2.4, 2.0), (23.6, 25.6, 3.0, 2.2)):   # 底部兩顆圓石頭，左上亮面
        dd = ((px - sx) / rx) ** 2 + ((py - sy) / ry) ** 2
        if dd <= 1:
            c = 'c' if (px - sx) + (py - sy) < -0.9 else 'b'
    for poly, tip, base in SP:
        if inside(poly, px, py):
            ax, ay = base[0] - tip[0], base[1] - tip[1]
            t = ((px - tip[0]) * ax + (py - tip[1]) * ay) / (ax * ax + ay * ay)
            side = ax * (py - tip[1]) - ay * (px - tip[0])          # >0: left of axis (screen)
            c = 'b' if t > 0.78 else ('d' if side > 0 else 'c')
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
print('\n'.join(rows))

g = [list(r) for r in rows]
for _ in range(2):
    for y in range(N):
        for x in range(N):
            if g[y][x] != '.':
                nb = sum(1 for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))
                         if 0 <= x + dx < N and 0 <= y + dy < N and g[y + dy][x + dx] != '.')
                if nb <= 1: g[y][x] = '.'
print(chr(10).join(''.join(r) for r in g))
