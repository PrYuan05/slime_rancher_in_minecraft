"""天空區奶油粉石材的「連接＋隨機」大圖（2026-12-13；使用者：磚要連接材質＋隨機材質，6×6 牆看不出重複、沒有 16 px 格線）。

做法：沿用本專案的 PositionTiledBlockModel（blockstate `mcslime:position_tiled` 的 template + maps 形式），
  - 連接：一張 128×128 大圖 = 8×8 格，每一面依世界座標取對應的 16×16 一塊，所以一塊石頭可以跨 2~3 格，
    一層石（course）沿整面牆連續，8 格才重複一次（6×6 牆不會看到重複）。
  - 隨機：每個方塊 4 組大圖，每一面依座標雜湊選一組（和 Java pickSet 同一個雜湊）。4 組的石塊排法相同，
    差在：有的石塊被多切一刀（大小不同）、表面的細微差不同。每 16×16 一塊的最外 1 px 四組完全相同，任意混用都無縫。
  - 不需要讀鄰居方塊、也不需要額外的 blockstate 屬性：地形照常放方塊，接縫就會對上。

方塊：labyrinth_sky_ashlar（大方石，層高 8／16／24 混用）、labyrinth_sky_coursing（4 px 細層）、
labyrinth_sky_smooth（平滑大石板，接縫很淡）、labyrinth_sky_copper_band（淡銅帶，銅板接縫隨機分布）。
半磚、階梯、牆仍用 16 px 單張（原版做法；只有整塊方塊連接）。

由 paint_sky_stone.py 的 main() 呼叫（先寫 16 px 單張，再寫這裡的大圖、模板與 blockstate）。
"""
from __future__ import annotations

import json
import math
import random
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(HERE.parent / 'terrain'))
import paint_sky_stone as base  # noqa: E402
import ctm_core as C  # noqa: E402

N = 128           # 大圖
T = 8             # 每邊幾格
SETS = 4
RES = base.RES
B = 'mcslime:block/'


# ---------------------------------------------------------------- 工具
def vnoise(seed: int, cell: int) -> np.ndarray:
    """可平鋪（週期 128）的柔和值雜訊，0~1。"""
    rnd = random.Random(seed)
    n = N // cell
    g = np.array([[rnd.random() for _ in range(n)] for _ in range(n)])
    xs = np.arange(N) / cell
    i = np.floor(xs).astype(int)
    t = xs - i
    s = (1 - np.cos(np.pi * t)) / 2
    i0, i1 = i % n, (i + 1) % n
    a = g[np.ix_(i0, i0)] * (1 - s)[None, :] + g[np.ix_(i0, i1)] * s[None, :]
    b = g[np.ix_(i1, i0)] * (1 - s)[None, :] + g[np.ix_(i1, i1)] * s[None, :]
    return a * (1 - s)[:, None] + b * s[:, None]


def ring() -> np.ndarray:
    """每 16×16 一塊的最外 1 px（四組共用）。"""
    m = np.zeros((N, N), bool)
    k = np.arange(N) % 16
    m[(k == 0) | (k == 15), :] = True
    m[:, (k == 0) | (k == 15)] = True
    return m


RING = ring()


class Stone:
    def __init__(self, x0, y0, w, h, off):
        self.x0, self.y0, self.w, self.h, self.off = x0, y0, w, h, off

    def cells(self):
        return [((self.x0 + i) % N, (self.y0 + j) % N) for i in range(self.w - 1) for j in range(self.h - 1)]


def courses(rnd: random.Random, heights, weights, wmin, wmax, gap=5):
    """一層層排石：層高從 heights 依 weights 挑，每層石長 wmin~wmax，直縫和上一層至少錯開 gap px。"""
    out, y, prev = [], 0, []
    while y < N:
        opts = [(h, w) for h, w in zip(heights, weights) if h <= N - y]
        h = rnd.choices([o[0] for o in opts], [o[1] for o in opts])[0]
        for _ in range(60):
            start = rnd.randrange(N)
            joints, x, stones = [], start, []
            while x < start + N:
                w = rnd.randint(wmin, wmax)
                rest = start + N - x
                if rest - w < wmin:
                    w = rest
                stones.append(Stone(x % N, y, w, h, rnd.choice((-1, 0, 0, 1))))
                x += w
                joints.append((x - 1) % N)
            ok = all(min((j - p) % N, (p - j) % N) >= gap for j in joints for p in prev)
            if ok:
                break
        out += stones
        prev = joints
        y += h
    return out


def paint(stones, seed, levels_of, bevel=True, vjoint=2, hjoint=1, fine_w=0.55, micro=0.55):
    """把排好的石塊畫成色階索引圖；細微差用 seed。"""
    idx = np.full((N, N), 4, int)
    broad = vnoise(1000 + seed // 10, 32)
    fine = vnoise(seed, 4)
    rnd = random.Random(seed)
    for s in stones:
        lv = levels_of(s.off)
        cells = s.cells()
        vals = [(1 - fine_w) * broad[y, x] + fine_w * fine[y, x] for x, y in cells]
        if cells:
            q = sorted(vals)
            t1, t2 = q[int(len(q) * 0.22)], q[int(len(q) * 0.78)]
            for (x, y), v in zip(cells, vals):
                idx[y, x] = lv[0] if v < t1 else lv[1] if v < t2 else lv[2]
            cs = set(cells)
            for y in sorted(set(c[1] for c in cells)):          # 2 px 小簇（原版石英磚式的細微差）
                xs = [c[0] for c in cells if c[1] == y]
                x = min(xs) + rnd.randint(0, 3)
                while x < min(xs) + len(xs):
                    a, b2 = (x % N, y), ((x + 1) % N, y)
                    if a in cs and b2 in cs and idx[y, a[0]] == idx[y, b2[0]] and rnd.random() < micro:
                        i = lv.index(idx[y, a[0]]) if idx[y, a[0]] in lv else 1
                        j = i + rnd.choice((-1, 1))
                        if 0 <= j < 3:
                            idx[y, a[0]] = idx[y, b2[0]] = lv[j]
                    x += rnd.randint(2, 4)
        x0, y0, w, h = s.x0, s.y0, s.w, s.h
        for i in range(w - 1):
            if bevel:
                idx[y0 % N, (x0 + i) % N] = base.clamp(6 + s.off, 5, 7)
            if h > 4:
                idx[(y0 + h - 2) % N, (x0 + i) % N] = base.clamp(lv[0] - 1, 2, 4)
        for j in range(1, h - 1):
            idx[(y0 + j) % N, x0 % N] = max(idx[(y0 + j) % N, x0 % N], base.clamp(5 + s.off, 4, 6))
        if bevel:
            idx[y0 % N, x0 % N] = base.clamp(7 + s.off, 6, 7) if s.off >= 0 else 6
        for j in range(h):
            idx[(y0 + j) % N, (x0 + w - 1) % N] = vjoint
        hj = hjoint if hjoint is not None else (1 if (x0 * 7 + y0) % 3 else 0)
        for i in range(w):
            idx[(y0 + h - 1) % N, (x0 + i) % N] = hj
    return idx


def splittable(s: Stone) -> bool:
    """這層石只在最上／最下一列碰到塊邊框（中間不跨格），所以可以只在某一組裡多切一刀。"""
    rows = [(s.y0 + j) % N for j in range(1, s.h - 1)]
    return not any(r % 16 in (0, 15) for r in rows)


def split(idx, s: Stone, rnd: random.Random, levels_of, vjoint=2, min_w=22):
    if s.w < min_w or not splittable(s):
        return
    cand = [x for x in range(s.x0 + 8, s.x0 + s.w - 9) if x % N % 16 not in (0, 15)]
    if not cand:
        return
    xs = rnd.choice(cand) % N
    lv = levels_of(s.off)
    for j in range(s.h - 1):
        y = (s.y0 + j) % N
        idx[y, xs] = vjoint
        idx[y, (xs + 1) % N] = max(idx[y, (xs + 1) % N], base.clamp(5 + s.off, 4, 6)) if j else idx[y, (xs + 1) % N]


def make_sets(stones, seed, levels_of, split_p=0.55, **kw):
    sets = []
    for k in range(SETS):
        idx = paint(stones, seed * 10 + k, levels_of, **kw)
        if k:
            rnd = random.Random(seed * 77 + k)
            for s in stones:
                if rnd.random() < split_p:
                    split(idx, s, rnd, levels_of, vjoint=kw.get('vjoint', 2))
            undither(idx, RING)
            idx[RING] = sets[0][RING]
            undither(idx, RING)
        else:
            undither(idx)
        sets.append(idx)
    return sets


def undither(idx, protect=None):
    """拿掉 3×3 完全交錯的棋盤格（和檢核腳本 [14] 同一個判斷）：把窗口裡一格不在 protect 上的格子改成鄰色。"""
    for _ in range(4):
        hit = False
        for y in range(N - 2):
            for x in range(N - 2):
                a, b = idx[y, x], idx[y, x + 1]
                if a == b:
                    continue
                if all(idx[y + dy, x + dx] == (a if (dx + dy) % 2 == 0 else b) for dx in range(3) for dy in range(3)):
                    for dx, dy in ((1, 1), (0, 1), (1, 0), (2, 1), (1, 2), (0, 0), (2, 2), (0, 2), (2, 0)):
                        if protect is None or not protect[y + dy, x + dx]:
                            idx[y + dy, x + dx] = b if idx[y + dy, x + dx] == a else a
                            hit = True
                            break
        if not hit:
            break
    for _ in range(3):
        changed = False
        for y in range(1, N - 1):
            for x in range(1, N - 1):
                c, o = idx[y, x], idx[y - 1, x]
                if c != o and idx[y + 1, x] == o and idx[y, x - 1] == o and idx[y, x + 1] == o                         and idx[y - 1, x - 1] == c and idx[y + 1, x + 1] == c:
                    if protect is None or not protect[y, x]:
                        idx[y, x] = o
                        changed = True
        if not changed:
            break
    return idx


def to_img(idx, ramp) -> Image.Image:
    pal = np.array([c for c in ramp], np.uint8)
    rgb = pal[idx]
    a = np.full((N, N, 1), 255, np.uint8)
    return Image.fromarray(np.concatenate([rgb, a], 2), 'RGBA')


def stone_levels(off):
    return (base.clamp(3 + off, 2, 5), base.clamp(4 + off, 3, 6), base.clamp(5 + off, 3, 6))


# ---------------------------------------------------------------- 四種方塊
def ashlar():
    rnd = random.Random(611)
    st = courses(rnd, (8, 16, 24), (3, 5, 2), 16, 44)
    return [to_img(i, base.STONE) for i in make_sets(st, 61, stone_levels, fine_w=0.62, micro=0.75)]


def coursing():
    rnd = random.Random(621)
    st = courses(rnd, (4,), (1,), 7, 22, gap=3)

    def lv(off):
        return stone_levels(off)
    sets = make_sets(st, 62, lv, bevel=False, split_p=0.35, fine_w=0.5, hjoint=None)
    return [to_img(i, base.STONE) for i in sets]


def smooth():
    rnd = random.Random(631)
    st = courses(rnd, (16, 32), (3, 2), 30, 64, gap=8)
    for s in st:
        s.off = rnd.choice((0, 0, 1, -1))

    def lv(off):
        return stone_levels(off)
    sets = make_sets(st, 63, lv, vjoint=2, hjoint=1, split_p=0.3, fine_w=0.66, micro=0.9)
    return [to_img(i, base.STONE) for i in sets]


def copper_band():
    """每 16 px 一列都是同一條銅帶（上下銅唇），中間銅板的直縫位置每列、每組不同；鉚釘在縫旁，偶爾一道淡銅綠。"""
    ramp = base.COPPER + base.VERDI
    rnd = random.Random(641)
    broad, fine = vnoise(642, 32), vnoise(643, 4)
    seams = []
    for row in range(T):
        x, s = rnd.randrange(N), []
        start = x
        while x < start + N - 20:
            x += rnd.randint(22, 52)
            if x < start + N - 12:
                s.append(x % N)
        seams.append(s)
    sets = []
    for k in range(SETS):
        f2 = vnoise(650 + k * 7, 4)
        idx = np.full((N, N), 3, int)
        v = 0.2 * broad + 0.8 * (fine if k == 0 else f2)
        for row in range(T):
            y0 = row * 16
            for y in range(y0 + 3, y0 + 13):
                for x in range(N):
                    idx[y, x] = 2 if v[y, x] < 0.38 else 4 if v[y, x] > 0.62 else 3
                rm = random.Random(900 + y * 7 + k)
                x = rm.randint(0, 2)
                while x < N - 1:                                   # 2 px 橫向小簇（很淡的細微差）
                    if idx[y, x] == idx[y, x + 1] and rm.random() < 0.8:
                        idx[y, x] = idx[y, x + 1] = 2 if idx[y, x] == 3 and rm.random() < 0.5 else 3 if idx[y, x] != 3 else 4
                    x += rm.randint(2, 4)
            idx[y0, :], idx[y0 + 1, :], idx[y0 + 2, :] = 5, 4, 1
            idx[y0 + 13, :], idx[y0 + 14, :], idx[y0 + 15, :] = 2, 3, 0
            r2 = random.Random(700 + row * 10 + k)
            for sx in seams[row]:
                for y in range(y0 + 3, y0 + 13):
                    idx[y, sx % N], idx[y, (sx + 1) % N] = 1, 4
                for rx in ((sx - 3) % N, (sx + 4) % N):
                    for ry in (y0 + 4, y0 + 10):
                        idx[ry, rx], idx[ry + 1, rx] = 5, 1
                if k and r2.random() < 0.5:                      # 有的組在鉚釘下多一道銅綠
                    rx = (sx - 3) % N
                    idx[y0 + 6, rx], idx[y0 + 7, rx] = 7, 6
        if k:
            idx[RING] = sets[0][RING]
            undither(idx, RING)
        else:
            undither(idx)
        sets.append(idx)
    return [to_img(i, ramp) for i in sets]


def copper_top_big():
    small = base.TEXTURES['copper_band_top'].image()
    im = Image.new('RGBA', (N, N))
    for i in range(T):
        for j in range(T):
            im.paste(small, (i * 16, j * 16))
    return im


# ---------------------------------------------------------------- 輸出
def templates():
    """ctm/cube8_<i>：8×8 的窗口（每格 2 uv 單位），六面都開窗（#side / #top / #bottom）。"""
    out = {}
    for i in range(T * T):
        r, c = divmod(i, T)
        win = [c * 2, r * 2, c * 2 + 2, r * 2 + 2]
        faces = {f: {'uv': win, 'texture': '#' + C.SLOT.get(f, 'side'), 'cullface': f} for f in C.FACES}
        out[f'models/block/ctm/cube8_{i}.json'] = {'parent': 'minecraft:block/block', 'textures': {'particle': '#side'},
                                                    'elements': [{'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': faces}]}
    return out


def state(name, top=None):
    maps = []
    for k in range(SETS):
        t = B + f'labyrinth_sky_{name}_ctm' + ('' if k == 0 else f'_v{k}')
        maps.append({'side': t, 'top': top or t, 'bottom': top or t})
    return {'variants': {'': {'type': 'mcslime:position_tiled', 'size': T, 'template': 'mcslime:block/ctm/cube8', 'maps': maps}}}


def build():
    imgs = {'ashlar': ashlar(), 'coursing': coursing(), 'smooth': smooth(), 'copper_band': copper_band()}
    files = templates()
    for name in imgs:
        top = B + 'labyrinth_sky_copper_band_top_ctm' if name == 'copper_band' else None
        files[f'blockstates/labyrinth_sky_{name}.json'] = state(name, top)
    tex = {}
    for name, sets in imgs.items():
        for k, im in enumerate(sets):
            tex[f'{name}_ctm' + ('' if k == 0 else f'_v{k}')] = im      # 寫檔時會加上 labyrinth_sky_ 前綴
    tex['copper_band_top_ctm'] = copper_top_big()
    return imgs, tex, files


# ---------------------------------------------------------------- 預覽（和遊戲同一個雜湊與取塊方式）
def face_tile(sets, face, x, y, z):
    if face == 3:
        u, v = x, -y
    elif face == 2:
        u, v = -x, -y
    elif face == 5:
        u, v = -z, -y
    elif face == 4:
        u, v = z, -y
    elif face == 1:
        u, v = x, z
    else:
        u, v = x, -z
    u, v = u % T, v % T
    k = C.pick_set(x, y, z, face, len(sets))
    return sets[k].crop((u * 16, v * 16, u * 16 + 16, v * 16 + 16))


def wall(sets_at, cols, rows, x0=0, y_top=80, z=0, face=3):
    im = Image.new('RGBA', (cols * 16, rows * 16), (40, 40, 48, 255))
    for r in range(rows):
        for c in range(cols):
            x, y = x0 + c, y_top - r
            s = sets_at(x, y)
            if s is None:
                continue
            t = face_tile(s, face, x, y, z) if isinstance(s, list) else s
            im.alpha_composite(t, (c * 16, r * 16))
    return im


def check_sheet(ctm, path, ref=None):
    """驗收圖：6×6 大方石牆、轉角（南面接東面，展開）、細層與平滑 6×6、銅帶一排；旁邊放 SR2 #7、#18。"""
    from PIL import ImageDraw
    a = ctm['ashlar']
    panels = [('ashlar 6x6 (south face)', wall(lambda x, y: a, 6, 6, x0=3, y_top=70)),
              ('coursing 6x6', wall(lambda x, y: ctm['coursing'], 6, 6, x0=3, y_top=70)),
              ('smooth 6x6', wall(lambda x, y: ctm['smooth'], 6, 6, x0=3, y_top=70))]
    # 轉角：x=3..8 的南面（z=5），接著 x=8 那一列的東面（z=5 → 0），展開成一張；層線要連續
    south = wall(lambda x, y: a, 6, 6, x0=3, y_top=70, z=5)
    east = Image.new('RGBA', (6 * 16, 6 * 16))
    for r in range(6):
        for c in range(6):
            east.alpha_composite(face_tile(a, 5, 8, 70 - r, 5 - c), (c * 16, r * 16))
    corner = Image.new('RGBA', (12 * 16 + 2, 6 * 16), (255, 255, 255, 255))
    corner.paste(south, (0, 0))
    corner.paste(east, (6 * 16 + 2, 0))
    panels.append(('corner: south | east (unfolded)', corner))
    band = wall(lambda x, y: ctm['copper_band'], 12, 1, x0=0, y_top=70)
    panels.append(('copper band x12', band))
    sc = 3
    W = max(p.width for _, p in panels) * sc + 40
    H = sum(p.height * sc + 30 for _, p in panels) + 20
    refs = []
    if ref is not None:
        refs = [r.resize((640, 360)) for r in ref]
        H = max(H, len(refs) * 380 + 20)
    out = Image.new('RGB', (W + (660 if refs else 0), H), (30, 30, 36))
    d = ImageDraw.Draw(out)
    y = 10
    for name, p in panels:
        d.text((20, y), name, fill=(240, 240, 240))
        out.paste(p.resize((p.width * sc, p.height * sc), Image.NEAREST).convert('RGB'), (20, y + 16))
        y += p.height * sc + 30
    for i, r in enumerate(refs):
        out.paste(r, (W + 10, 10 + i * 380))
    out.save(path)
