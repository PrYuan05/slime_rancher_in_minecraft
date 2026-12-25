"""琪琪玻璃房大窗的窗線 labyrinth_gigi_window（SR2 zoneLabyrinthCoreBase 的 70%，使用者選的甲）：整扇窗一個模型，切成一格一個方塊。

每條線是一串圓弧。線的截面拆成幾條平行的細條（側邊、兩片斜面、頂面），每條細條各自算到真正的交點才停：
轉折處兩條線的細條一對一碰頭，像木框的斜切接頭，不會錯開、不會有一截多伸出來；細線的端頭都收在粗框底下。
數字的單位：曲線用方塊（x 以窗的中線為 0，y 是高度，地面 7），截面用像素；高度從玻璃那一面量起。
銅的截面和線條照圖 119 的乙，顏色是定案的淡青銅，和 labyrinth_bronze_ring.png 同一組九色（圓框 labyrinth_brass_ring_d* 也換成這一種）。

輸出：models/block/gigi_window/*.json、blockstates/labyrinth_gigi_window.json、LabyrinthGigiWindowCells.java。
從 repo 根目錄執行：python -I docs/art_spec_v7/labyrinth/gen_gigi_window.py [--write]
"""
import json
import sys
from math import asin, atan2, ceil, cos, degrees, floor, hypot, pi, radians, sin, tan
from pathlib import Path

import numpy as np
from PIL import Image

A = Path('src/main/resources/assets/mcslime')
JAVA = Path('src/main/java/com/pryuan/mcslime/block/LabyrinthGigiWindowCells.java')
NAME = 'labyrinth_gigi_window'
FLOOR = 7.
MAIN, SIDE = (0., 11.5, 7.), (6.67, 7.83, 4.6)                          # 三個圓瓣：中心、半徑（銅框的外緣）
LOBES = (MAIN, SIDE, (-SIDE[0], SIDE[1], SIDE[2]))
EPS = .2                                                                # 相鄰兩段錯開這麼多，不在同一個平面上
LAP = .15                                                               # 截面上高的那一片蓋住低的一點點
OVER, STEP = .05, .05                                                            # 並排或碰頭的兩片互相疊一點，一高一低差一點：光不會從縫裡漏出來，也不在同一個平面上
# 銅線貼圖（64×64）裡每種零件的位置：第幾列起、幾列高；橫的方向沿著線走，48 px 一輪
ROW = {'steep': (0, 2), 'flat': (2, 2), 'one3': (4, 3), 'one2': (7, 2), 'flat_': (9, 2), 'steep_': (11, 2), 'one3_': (13, 3), 'one2_': (16, 2), 'c2': (18, 2), 'c4': (20, 4), 'c7': (24, 7)}


def open_cells():
    """窗洞裡的格子（玻璃前面那一層），從左下一列一列往上"""
    return [(x, y) for y in range(7, 20) for x in range(-13, 14) if min(hypot(x - a, y + .5 - b) - r for a, b, r in LOBES) < 0]


CELLS = open_cells()
els = {c: [] for c in CELLS}


# ---------------------------------------------------------------- 曲線
class Arc:
    """圓弧：從 a0 走到 a1（度）；a1 > a0 是逆時針"""

    def __init__(self, x, y, r, a0, a1):
        self.x, self.y, self.r, self.a0, self.a1 = x, y, r, radians(a0), radians(a1)
        self.way = 1 if a1 > a0 else -1

    def radius(self, g):
        """往前進方向左邊移 g（方塊）之後的半徑"""
        return self.r - self.way * g


def meet(p, q, g, near):
    """兩條弧各往左移 g 之後，離 near 最近的交點"""
    r, s = p.radius(g), q.radius(g)
    dx, dy = q.x - p.x, q.y - p.y
    d = hypot(dx, dy)
    a = (d * d + r * r - s * s) / (2 * d)
    h2 = r * r - a * a
    if h2 < 0:
        h2 = 0.
    pts = [(p.x + a * dx / d + k * h2 ** .5 * dy / d, p.y + a * dy / d - k * h2 ** .5 * dx / d) for k in (1, -1)]
    return min(pts, key=lambda c: hypot(c[0] - near[0], c[1] - near[1]))


def stroke(arcs, strips, step, lift=0., corner=()):
    """把一串弧畫成細條。strips：(左移幾 px, 寬, 底, 頂, 斜度, 貼圖列, 露出哪些面)；corner：第幾個接點是折角（其餘是順順接過去的）。

    每條弧切成一段一段的直條（多邊形）。碰到折角的那一段再切成細條（平的 1 px 寬，斜面再切 4 份），每一條都停在兩邊同一條細條的交點上。
    高低：相鄰的兩段差 EPS：直段 0/1 交錯，折角前那一段 1、折角後那一段 2；
    同方向的兩段（橫檻、順順接過去的換弧處）幾乎同高。順順接過去的兩條弧，每段的角度要一樣大。
    """
    parts = []
    for i, a in enumerate(arcs):
        n = step[i] if isinstance(step, tuple) else max(1, ceil(abs(a.a1 - a.a0) * a.r * 16 / step))
        if i - 1 in corner and i in corner and n % 2 == 0:
            n += 1
        parts.append((n, abs(a.a1 - a.a0) / n))

    def line(i, j, g):
        """第 i 條弧的第 j 段，左移 g px：中點和方向。中線的頂點剛好在圓弧上"""
        a, (n, d) = arcs[i], parts[i]
        t = a.a0 + a.way * (j + .5) * d
        rho = a.r * cos(d / 2) - a.way * g / 16
        return a.x + rho * cos(t), a.y + rho * sin(t), -a.way * sin(t), a.way * cos(t)

    def along(i, j, k, l, g):
        """兩段的交點，從第 i 條弧第 j 段的中點量起（像素）；和兩段夾角一半的正切"""
        x, y, u, v = line(i, j, g)
        p, q, m, o = line(k, l, g)
        cross = u * o - v * m
        return ((p - x) * o - (q - y) * m) / cross * 16, abs(tan(atan2(cross, u * m + v * o) / 2))

    ran, count = 0., 0
    for i, a in enumerate(arcs):
        n, d = parts[i]
        first, last = i - 1 in corner, i in corner
        for j in range(n):
            here = (j == 0 and first, j == n - 1 and last)
            level = 2 if here[0] else 1 if here[1] else (n - 2 - j) % 2 if last else (j - 1) % 2 if first else (count + j - i) % 2 if d > .03 else 0
            for g, w, z0, z1, tilt, tex, faces in strips:
                flat = w * cos(radians(tilt))
                many = 1 if not any(here) else 4 if tilt else max(1, round(w))
                for k in range(many):
                    over = 3 * OVER if many > 1 else 0                   # 並排的細條互相疊這麼多
                    q, wide = g + (0 if many == 1 else flat / 2 - (k + .5) * flat / many), flat / many
                    z = z1 - (q - g) * tan(radians(tilt))                # 斜面的細條各在自己的高度
                    side = (a.r * 16 * cos(d / 2) - a.way * q + wide / 2) * tan(d / 2) + (.2 if d > .03 else OVER)      # 外側的邊接上，裡側略為重疊
                    joint = a.r * 16 * sin(d / 2) + OVER                # 換弧的地方兩段同方向，碰頭
                    lo, hi = -joint if j == 0 and i else -side, joint if j == n - 1 and i < len(arcs) - 1 else side
                    if here[0]:
                        x, t = along(i, j, i - 1, parts[i - 1][0] - 1, q)
                        lo = x - (wide + over) / 2 * t
                    if here[1]:
                        x, t = along(i, j, i + 1, 0, q)
                        hi = x + (wide + over) / 2 * t
                    x, y, u, v = line(i, j, q)
                    m = (lo + hi) / 32
                    odd = (j if d < .03 else i) % 2 * STEP + k % 2 * .02
                    show = [f for f in faces if many == 1 or f in ('north', 'south') or k == {'up': 0, 'down': many - 1}[f]]
                    bar(x + u * m, y + v * m, atan2(v, u), hi - lo, w / many + (over or (0 if tilt else 2 * odd)), z + odd / cos(radians(tilt)) - EPS * level, z0 + lift + EPS * level - odd, tilt, tex, show,
                        ran + j * d * a.r * 16, k, many)
        ran += n * d * a.r * 16
        count += n


def r3(v):
    return round(v + 0., 4)


def bar(x, y, phi, length, w, z1, back, tilt, tex, faces, s, k, many):
    """一根細條：中心 (x, y)（方塊）、朝 phi 走、長寬（像素），從 back 到 z1 高；是並排 many 條裡的第 k 條，貼圖也只取那一份"""
    at = lambda c: (16 - (x - c[0] + .5) * 16, (y - c[1]) * 16)          # 觀看者的右邊是模型的 -x
    cell = min(CELLS, key=lambda c: max(abs(at(c)[0] - 8) + length / 2, abs(at(c)[1] - 8) + w / 2))
    mx, my = at(cell)
    psi = (180 - degrees(phi)) % 360 - 180
    z = 16 - z1
    ox, oy = mx, my
    if not tilt:                                                         # 離格子太遠的（石線腳）：零件留在範圍內，靠旋轉中心送過去
        c, d = cos(radians(psi)), sin(radians(psi))
        far = lambda m, half: min(max(m, half - 15.9), 31.9 - half)
        qx, qy = far(mx, length / 2), far(my, w / 2)
        if (qx, qy) != (mx, my):
            ex, ey, k = mx - (c * qx - d * qy), my - (d * qx + c * qy), 2 - 2 * c
            ox, oy, mx, my = ((1 - c) * ex - d * ey) / k, (d * ex + (1 - c) * ey) / k, qx, qy
    f, t = [mx - length / 2, my - w / 2, z], [mx + length / 2, my + w / 2, z + .5 if tilt else 16 - back]
    turn = {'origin': [r3(ox), r3(oy), r3(z)], 'x': r3(tilt), 'y': 0, 'z': r3(psi)} if tilt else {'origin': [r3(ox), r3(oy), 8], 'axis': 'z', 'angle': r3(psi)}
    L, off, out = min(length, 16), floor(s % 48), {}
    deep = f'#{"stone" if tex == "stone" else "back"}'
    for name in faces:
        if name == 'north' and tex != 'stone':
            row, high = ROW[tex]
            v = min(w, high)
            top = row + min(max((k + .5) * high / many - v / 2, 0), high - v)
            out[name] = {'uv': [r3(off / 4), r3(top / 4), r3((off + L) / 4), r3((top + v) / 4)], 'texture': '#ring'}
        else:                                                           # 石頭，和銅線的側面、背面、兩端：16×16 的貼圖，1:1
            depth = min(16, t[2] - f[2])
            wide, high = depth if name in ('east', 'west') else L, depth if name in ('up', 'down') else min(16, w)
            o, v = min(off % 16, 16 - wide), min(4 + k, 16 - high)
            out[name] = {'uv': [r3(o), r3(v), r3(o + wide), r3(v + high)], 'texture': deep}
    els[cell].append({'from': [r3(v) for v in f], 'to': [r3(v) for v in t], 'rotation': turn, 'faces': out})


# ---------------------------------------------------------------- 截面
def bronze(w, foot):
    """銅線的截面，w 寬、底座 foot 高：兩側的底座、斜面、頂面。和圓框同一種圓背"""
    if w >= 9:
        c = w - 5
        x = 2.5 - 2 * cos(radians(66))
        plates, names = [(2 * cos(radians(66)), 2 * sin(radians(66))), (x, (4 - x * x) ** .5)], ['steep', 'flat']
    else:
        b, s = (2, 3) if w >= 7 else (1, 2)
        c = w - 2 * b
        plates, names = [(b, (s * s - b * b) ** .5)], ['one3' if s == 3 else 'one2']
    out = []
    out.append((0, w, 0, foot, 0, 'side', ('up', 'down', 'south')))        # 底座：兩側和背面（正面被斜面蓋住）
    x, z = w / 2, foot
    for (dx, dz), k in zip(plates, names):
        a, l = degrees(atan2(dz, dx)), hypot(dx, dz)
        for side, tag in ((1, k), (-1, k + '_')):
            down = LAP / 2 / l                                             # 每一片往外下方多伸一點，壓在外面那一片上
            out.append((side * (x - dx / 2 + dx * down), l + LAP, z + dz / 2 - dz * down, z + dz / 2 - dz * down, side * a, tag, ('north', 'up', 'down')))
        x -= dx
        z += dz
    out.append((0, c + 2 * LAP, foot - 1, z, 0, f'c{c}', ('north', 'up', 'down')))
    return out, z


def stone(w, back, top):
    """石線腳的一層，寬 w（方塊），從 back 到 top 高"""
    return (0, w * 16, back, top, 0, 'stone', ('north', 'south', 'up', 'down'))


# ---------------------------------------------------------------- 窗
def draw():
    for c in CELLS:
        els[c].clear()
    def outline(out):
        """三個圓瓣的輪廓往外 out（方塊）：右瓣、大圓、左瓣，折角在兩圓的交點。逆時針走，左邊是圓心"""
        p, q = Arc(SIDE[0], SIDE[1], SIDE[2] + out, 0, 90), Arc(MAIN[0], MAIN[1], MAIN[2] + out, 0, 90)
        x, y = meet(p, q, 0, (6.6, 12.4))
        s0 = degrees(asin((FLOOR - .2 - p.y) / p.r))
        s1, m0 = degrees(atan2(y - p.y, x - p.x)), degrees(atan2(y - q.y, x - q.x))
        return [Arc(p.x, p.y, p.r, s0, s1), Arc(q.x, q.y, q.r, m0, 180 - m0), Arc(-p.x, p.y, p.r, 180 - s1, 180 - s0)]

    stroke(outline(-.375), bronze(12, 16.8)[0], 12, .8, corner=(0, 1))     # 銅框 12 px 寬，外緣就是圓瓣的邊
    for out, w, back, top in ((.05, .22, 8, 17), (.28, .36, 9, 20.5), (.6, .4, 10, 23.4)):
        stroke(outline(out), [stone(w, back, top)], 11, corner=(0, 1))       # 石線腳三層，蓋住石牆一格一格的缺口；高的壓住低的 1 px
    # 鐘形窗格：上弧接左右的反弧
    a = degrees(atan2(14.2 - 12.33, 8.6))
    turn = (180 - 2 * a) / 18                                            # 每段轉幾度，三條弧都一樣
    end = 180 + a + 11 * turn
    bell = [Arc(8.6, 14.2, 4.6, end, 180 + a), Arc(0, 12.33, 4.2, a, 180 - a), Arc(-8.6, 14.2, 4.6, -a, 180 - end)]
    stroke(bell, bronze(9, 3.8)[0], (11, 18, 11), 1.5)
    for s in (1, -1):
        mirror = lambda c: c if s > 0 else Arc(-c.x, c.y, c.r, 180 - degrees(c.a0), 180 - degrees(c.a1))
        stroke([mirror(Arc(4., 12.2, 2.94, -3, 109))], bronze(8, 2.9)[0], 9, 2)        # 上面的短弧：從銅框到鐘形
        stroke([mirror(Arc(10.4, 6.9, 2.15, 78, 184))], bronze(9, 3)[0], 7, 2)       # 角落的弧
        k = 4000.                                                                   # 頂上兩支幾乎是直的
        dx, dy = 1.05 - 1.98, 16.38 - 17.85
        ln = hypot(dx, dy)
        cx, cy = 1.98 + dx / 2 - dy / ln * k, 17.85 + dy / 2 + dx / ln * k
        a0 = degrees(atan2(17.85 - cy, 1.98 - cx))
        stroke([mirror(Arc(cx, cy, hypot(17.85 - cy, 1.98 - cx), a0, a0 + degrees(ln / k)))], bronze(6, 3)[0], 14, 2)
    k = 4000.                                                                       # 底下的橫檻
    w = 11.1
    stroke([Arc(0, 7.16 - k, k, 90 - degrees(w / k), 90 + degrees(w / k))], bronze(6, 7)[0], 14, 2.5)


def model(c):
    return {'parent': 'minecraft:block/block', 'ambientocclusion': False,
            'textures': {'particle': f'mcslime:block/{NAME}', 'ring': f'mcslime:block/{NAME}', 'back': f'mcslime:block/{NAME}_back', 'stone': 'mcslime:block/labyrinth_sky_smooth'},
            'elements': els[c]}


# ---------------------------------------------------------------- 貼圖：圖 119 的乙（偏淡的銅）
PALE = dict(groove='#8a5440', deep='#9a6049', dark='#ad6e50', low='#bb7b56', warm='#c4875f', mid='#cf966b', light='#dfab7d', shine='#e9be95', olive='#aa8c66')
TONES = ('groove', 'deep', 'dark', 'low', 'warm', 'mid', 'light', 'shine')
ROWS = {'steep': ('low', 'warm'), 'flat': ('mid', 'light'), 'one3': ('warm', 'mid', 'light'), 'one2': ('mid', 'light'), 'flat_': ('mid', 'low'), 'steep_': ('low', 'dark'),
        'one3_': ('mid', 'low', 'dark'), 'one2_': ('low', 'dark'), 'c2': ('mid', 'warm'), 'c4': ('dark', 'mid', 'warm', 'dark'), 'c7': ('dark', 'warm', 'mid', 'light', 'mid', 'warm', 'dark')}


def smooth(seed, wide, high, n):
    """n×n 的平滑雜訊（四邊接得起來），值換成 0..1 的名次"""
    g = np.random.default_rng(seed).random((n // high, n // wide))
    v, u = np.meshgrid(np.arange(n) / high, np.arange(n) / wide, indexing='ij')
    j, i = v.astype(int), u.astype(int)
    ease = lambda t: t * t * (3 - 2 * t)
    v, u = ease(v - j), ease(u - i)
    at = lambda b, a: g[b % g.shape[0], a % g.shape[1]]
    return rank((at(j, i) * (1 - u) + at(j, i + 1) * u) * (1 - v) + (at(j + 1, i) * (1 - u) + at(j + 1, i + 1) * u) * v)


def rank(v):
    return v.ravel().argsort().argsort().reshape(v.shape) / (v.size - 1)


def picture():
    """銅線（64×64）：每一列是一條沿著線走的 1 px 線，亮暗一段一段慢慢變，凹線裡偶爾有綠鏽；48 px 一輪"""
    t = np.full((64, 64), 'low', dtype=object)
    line = lambda seed, wide: smooth(seed, wide, 48, 48)[0]
    slow = rank(line(5, 16))
    for part, (y, _) in ROW.items():
        code = sum(map(ord, part))
        stain, glint = rank(line(code + 50, 8)), rank(line(code + 90, 12))
        for j, tone in enumerate(ROWS[part]):
            for x in range(48):
                c = tone
                if tone in ('warm', 'low') and slow[x] < .34:
                    c = TONES[TONES.index(tone) - 1]
                if tone == 'light' and glint[x] > .72:
                    c = 'shine'
                if tone == 'dark' and part[0] == 'c' and stain[x] > .8:
                    c = 'olive'
                t[y + j, x] = c
    t[:, 48:] = t[:, :16]
    return colours(t)


def back():
    """側面和背面（16×16）：低一階的銅，2–6 px 的色塊，1 px 的綠鏽點連成小片"""
    n, stain = rank(.45 * smooth(31, 8, 8, 16) + .3 * smooth(37, 8, 4, 16) + .25 * smooth(43, 4, 4, 16)), smooth(41, 4, 4, 16)
    t = np.select([n < .3, n < .82], ['low', 'warm'], 'mid').astype(object)
    t[stain > .985] = 'olive'
    return colours(t)


def colours(t):
    return Image.fromarray(np.array([[[int(PALE[c][k:k + 2], 16) for k in (1, 3, 5)] for c in row] for row in t], np.uint8))


# ---------------------------------------------------------------- 輸出
def squares(c):
    """一格切成 4×4 個小方格，哪幾個有東西：外框和石線腳一張、窗格線一張（碰撞箱用）。第 0 位是觀看者左下"""
    frame = lines = 0
    for q, (mx, my) in enumerate((4 * a + 2, 4 * b + 2) for b in range(4) for a in range(4)):
        x, y = c[0] - .5 + mx / 16, c[1] + my / 16
        out = min(hypot(x - a, y - b) - r for a, b, r in LOBES)
        if out > -.75 - .06:
            frame |= 1 << q
        elif near_line(x, y):
            lines |= 1 << q
    return frame, lines


def near_line(x, y):
    x = abs(x)
    on = lambda a, b, r, ok: ok and abs(hypot(x - a, y - b) - r) < .34
    return (on(0, 12.33, 4.2, y > 13.2) or on(8.6, 14.2, 4.6, y < 13.3 and x < 10.7) or on(4, 12.2, 2.94, y > 12 and x > 3.1) or on(10.4, 6.9, 2.15, y > 7 and x < 10.4)
            or 1 < x < 2 and abs((x - 1.05) * 1.47 - (y - 16.38) * .93) < .4 and y > 16.4 or y < 7.36)


def main():
    draw()
    used = [c for c in CELLS if els[c]]
    far = max(abs(v - 8) for c in used for e in els[c] for v in e['from'] + e['to'])
    print(len(CELLS), 'cells in the opening,', len(used), 'with a piece;', sum(map(len, els.values())), 'elements, at most', max(map(len, els.values())), 'in one cell;',
          sum(len(e['faces']) for v in els.values() for e in v), 'faces; furthest', round(far, 1), 'px from a cell\'s middle (24 allowed)')
    if '--write' not in sys.argv:
        return
    picture().save(A / f'textures/block/{NAME}.png')
    back().save(A / f'textures/block/{NAME}_back.png')
    (A / 'models/block/gigi_window').mkdir(exist_ok=True)
    variants = {}
    for i, c in enumerate(used):
        name = f'gigi_window/{NAME}_{"l" if c[0] < 0 else "r"}{abs(c[0])}_{c[1]}'
        (A / f'models/block/{name}.json').write_text(json.dumps(model(c), indent=1) + '\n', encoding='utf-8')
        for facing, turn in (('north', {}), ('east', {'y': 90}), ('south', {'y': 180}), ('west', {'y': 270})):
            variants[f'cell={i},facing={facing}'] = {'model': f'mcslime:block/{name}', **turn}
    (A / f'blockstates/{NAME}.json').write_text(json.dumps({'variants': variants}, indent=1) + '\n', encoding='utf-8')
    rows = [f'            {{{c[0]}, {c[1]}, 0x{f:04x}, 0x{q:04x}}},' for c in used for f, q in [squares(c)]]
    JAVA.write_text(f"""package com.pryuan.mcslime.block;

/** Written by docs/art_spec_v7/labyrinth/gen_gigi_window.py: the cells of {{@link LabyrinthGigiWindowBlock}}. */
final class LabyrinthGigiWindowCells {{
    private LabyrinthGigiWindowCells() {{}}

    /**
     * For each cell: blocks to the viewer's right of the window's middle, blocks up (the floor before it is 7), then which of its 4×4 squares of
     * 4 px hold the outer frame, and which only the thin lines; bit 0 is the bottom left as seen from the front.
     */
    static final int[][] ALL = {{
{chr(10).join(rows)}
    }};
}}
""", encoding='utf-8')


if __name__ == '__main__':
    main()
