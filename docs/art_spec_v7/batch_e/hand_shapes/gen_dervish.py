"""Paint dervish at 8x subcells with layered shapes, take majority per cell -> 32 rows."""
import math
from collections import Counter
N, K = 32, 8
TILT = math.radians(4.0)          # 環右邊略低
RC = (16.2, 19.4)
def rot(x, y, cx, cy):
    dx, dy = x - cx, y - cy
    return dx * math.cos(TILT) + dy * math.sin(TILT), -dx * math.sin(TILT) + dy * math.cos(TILT)
def inell(u, v, rx, ry): return (u / rx) ** 2 + (v / ry) ** 2 <= 1
def paint(px, py):
    c = '.'
    # tail
    if ((px - 14.6) / 5.6) ** 2 + ((py - 23.0) / 3.0) ** 2 <= 1: c = 'b'
    u, v = rot(px, py, *RC)
    outer = inell(u, v, 14.5, 4.5)
    hole = inell(u, v + 1.1, 9.6, 2.1)
    # ring back half
    if outer and not hole and v < 0: c = 'c'
    # dome
    if ((px - 16.4) / 9.3) ** 2 + ((py - 14.2) / 9.2) ** 2 <= 1 and py < 21:
        band = 13.4 + 0.9 * math.sin((px - 7.0) * 0.42)
        c = 'b' if band <= py < band + 1.7 else 'a'
        if hole or v > 0: c = 'b'                       # 環洞裡看到的下半身
    if hole: c = 'b'
    # ring front half
    if outer and not hole and v >= 0:
        c = 'c'
        if not inell(u, v + 0.8, 14.5, 4.5): c = 'f'     # 環底面
        elif inell(u, v + 1.1, 11.4, 3.0): c = 'd'       # 內圈淡色
    # ring back half inner pale band visible above hole
    if outer and not hole and v < 0 and inell(u, v + 1.1, 11.4, 3.0) and c == 'c': c = 'd'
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
