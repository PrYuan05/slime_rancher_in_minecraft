"""四區戶外樹的樹皮和棕櫚葉（工法 H：每一面自己的 UV，沿著樹幹上色，轉角接得起來）。

繪製前設定卡
1. 這是什麼：野生樹的樹皮。每種樹一種筆觸，照 SR2 自己的樹皮貼圖。
2. 特性：筆觸畫在「繞著樹幹攤開」的一張紙上（上下是沿著樹幹，左右是繞一圈），再貼回每一面，所以跨過轉角還是同一筆。
   另外烘上圓柱的明暗：受光的一側亮、背光和朝下的暗，樹腳和樹葉下面再暗一階。
3. 參照（SR2 貼圖）：objMagmaPalmTrees01（棕櫚的環）、objFieldsTree01 和它的 Orange 版（斜刷）、objFieldsTreeBonsai01（藍色流紋）、
   objIceTrees01（直的木片）、objMagmaTrees01（炭灰流紋）、objOvergrownTreeTrunk01（暖灰、紫褐凹洞）、objOvergrownHeroTree01（珊瑚橘和灰藍）、
   objLabyTree01（迷宮圓樹：褐，帶赭紅和橄欖綠）和 objLabyTree02（夢境的那一種：石板藍）。
4. 原版基準：原木側面，16 texel／格，一筆 1 到 2 px 寬。每種樹 7 階色，暗的偏冷、亮的偏暖，左右常常共用同一色。
"""
import numpy as np

RAMPS = {   # dark to light, then the accents (tones 7 and up)
    'palm': ((50, 46, 76), (64, 59, 90), (80, 74, 107), (97, 89, 124), (115, 106, 143), (139, 131, 171), (172, 168, 209), (118, 82, 110), (134, 96, 120)),
    'cypress': ((48, 28, 20), (64, 39, 25), (82, 52, 30), (102, 66, 36), (125, 84, 46), (152, 108, 62), (184, 140, 88), (92, 48, 34)),
    'amber': ((40, 32, 42), (54, 44, 54), (70, 58, 64), (88, 74, 76), (108, 92, 90), (134, 117, 108), (166, 149, 132), (78, 62, 86), (86, 86, 64)),
    'bonsai': ((36, 42, 84), (48, 60, 108), (62, 82, 132), (80, 106, 152), (104, 136, 172), (136, 170, 194), (176, 206, 216), (84, 76, 138)),
    'ice': ((40, 24, 42), (54, 34, 54), (70, 45, 66), (86, 56, 78), (106, 70, 90), (130, 88, 106), (160, 114, 128), (74, 40, 74)),
    'redwood': ((46, 22, 30), (64, 31, 38), (84, 42, 46), (106, 54, 54), (130, 70, 64), (158, 92, 80), (188, 122, 104), (82, 36, 56)),
    'aurora': ((26, 44, 66), (34, 60, 82), (44, 80, 100), (58, 102, 118), (78, 128, 138), (108, 158, 160), (150, 192, 186), (62, 70, 116)),
    'charwood': ((30, 29, 34), (42, 41, 47), (56, 54, 61), (71, 69, 76), (89, 87, 94), (112, 110, 116), (142, 139, 142), (62, 50, 54)),
    'strand': ((78, 48, 58), (102, 70, 76), (126, 94, 92), (150, 118, 108), (174, 143, 126), (200, 172, 146), (228, 206, 172), (138, 114, 138)),
    'laby': ((62, 42, 40), (78, 53, 46), (95, 65, 52), (113, 78, 60), (132, 93, 70), (154, 111, 83), (180, 135, 102), (104, 86, 58), (138, 82, 60)),
    'dream': ((46, 56, 76), (58, 71, 91), (71, 88, 108), (86, 106, 126), (104, 127, 146), (127, 151, 168), (157, 180, 193), (90, 88, 128), (74, 110, 128)),
    'hero': ((70, 64, 82), (94, 84, 98), (128, 98, 98), (160, 114, 98), (190, 135, 106), (214, 160, 124), (236, 190, 150), (102, 104, 86), (104, 104, 122)),
}
STYLE = {'palm': 'rings', 'cypress': 'slant', 'amber': 'slant', 'bonsai': 'flow', 'ice': 'chips', 'redwood': 'chips', 'aurora': 'chips', 'charwood': 'flow',
         'strand': 'flow', 'hero': 'flow', 'laby': 'flow', 'dream': 'flow'}
HOLLOWS = {'strand': 1.0, 'hero': 0.7, 'charwood': 0.35, 'bonsai': 0.5, 'laby': 0.35, 'dream': 0.35}
LIGHT = np.array([-0.46, 0.74, -0.49])
SHEETS = {}


def sheet(kind, round_, high, seed=0):
    """The bark unrolled: tones, one row per px along the trunk, round_ columns round it; its four edges meet."""
    key = (kind, round_, high, seed)
    if key in SHEETS:
        return SHEETS[key]
    g = np.random.default_rng([seed, round_, high, sum(map(ord, kind))])
    t = np.full((high, round_), 3.0)
    many = round_ * high

    def stroke(y, x, n, tone, wide=1, lean=0.0, across=False):
        for i in range(n):
            a, b = (y + int(round(i * lean)), x + i) if across else (y + i, x + int(round(i * lean)))
            for w in range(wide if 0 < i < n - 1 else max(1, wide - 1)):
                yy, xx = (a + w, b) if across else (a, b + w)
                t[yy % high, xx % round_] = tone

    style = STYLE[kind]
    if style == 'slant':                                        # long strokes that climb round the trunk, as if brushed on
        t[:] = 2.6
        for tone, share, wide in ((2, 60, 2), (3.4, 60, 2), (1, 95, 1), (4, 80, 1), (0.6, 240, 1), (5, 190, 1), (7, 260, 1)):
            for _ in range(max(1, many // share)):
                if tone == 7 and len(RAMPS[kind]) > 8 and g.random() < 0.4:
                    tone_ = 8
                else:
                    tone_ = tone
                stroke(int(g.integers(high)), int(g.integers(round_)), int(g.integers(4, 10)), tone_, wide, -0.42, True)
    elif style == 'chips':                                      # upright splinters of wood, laid over each other from the top down
        for x in np.round(np.arange(0, round_, round_ / max(2, round(round_ / 2.8)))).astype(int).tolist():
            y = int(g.integers(high))
            end = y + high
            while y < end:
                n, tone, wide = int(g.integers(5, 12)), g.choice([2.3, 3, 3, 3.7, 4.2]), int(g.integers(3, 5))
                n = min(n, end - y) if end - y >= 4 else end - y
                stroke(y, x, n, tone, wide)
                stroke(y, x, max(1, n - 1), 1.2, 1)                   # the seam on its left
                t[(y + n - 1) % high, [(x + w) % round_ for w in range(wide)]] = 0.9   # its broken foot
                if g.random() < 0.7:
                    t[y % high, [(x + 1 + w) % round_ for w in range(wide - 1)]] = 5
                y += n
        for _ in range(max(1, many // 260)):
            stroke(int(g.integers(high)), int(g.integers(round_)), int(g.integers(3, 6)), 7, 1)
    elif style == 'flow':                                       # strands that wind along the trunk, part and join again
        rows, cols = np.mgrid[0:high, 0:round_]
        p, q, a0 = g.random(3) * 6.283
        k = max(1, round(high / (26 if round_ < 130 else 64)))
        wave = (1.7 if round_ < 130 else 5.0) * np.sin(rows / high * 6.283 * k + p) + 1.0 * np.sin(rows / high * 6.283 * 2 * k + q + cols / round_ * 6.283)
        bold = 1.0 if round_ < 130 else 1.8                               # a big tree's strands are broader and longer
        strands = max(2, round(round_ / (4.2 * bold)))
        at = ((cols + wave) / round_ * strands) % strands
        which, across = np.floor(at).astype(int) % strands, at % 1
        own = g.choice([2.6, 3.0, 3.4, 3.8], strands)
        t[:] = own[which]
        t[across > 0.72] -= 0.9
        t[across < 0.2] = 1.1
        t[(across > 0.24) & (across < 0.5)] += 0.9
        gap = np.sin(rows / high * 6.283 * k * 2 + which * 2.4 + a0) > 0.62              # a seam closes for a while
        t[gap & (across < 0.2)] = own[which][gap & (across < 0.2)] - 0.5
        for _ in range(max(1, many // 70)):                                      # short bright dabs of the brush, lying along the strand
            y, x = int(g.integers(high)), int(g.integers(round_))
            if t[y, x] > 2.8:
                for i in range(int(g.integers(2, 6) * bold)):
                    yy = (y + i) % high
                    xx = int(round(x - wave[yy, x] + wave[y, x])) % round_
                    t[yy, xx] = max(t[yy, xx], 5.2)
        for _ in range(int(many * HOLLOWS.get(kind, 0) / 420)):                  # long hollows, dark, with a lit lower rim
            y, x, n, w = int(g.integers(high)), int(g.integers(round_)), int(g.integers(8, 17) * bold), (3 if round_ > 20 else 2) + (2 if bold > 1 else 0)
            for i in range(n):
                f = w if 1 < i < n - 2 else max(1, w - 1)
                for v in range(f):
                    t[(y + i) % high, (x + v) % round_] = 0.0 if v < f - 1 and i < n * 0.55 else 1.0
            t[(y + n) % high, [(x + v) % round_ for v in range(w)]] = 5
        for tone in range(7, len(RAMPS[kind])):
            for _ in range(max(1, many // 200)):
                stroke(int(g.integers(high)), int(g.integers(round_)), int(g.integers(3, 8)), tone, 1)
    else:                                                       # the palm's fibres; its rings are laid over them where it is painted
        t[:] = 3
        for tone, share, wide in ((3.5, 26, 2), (2.4, 26, 1), (4, 40, 1), (7, 70, 2), (8, 120, 1), (1.8, 90, 1)):
            for _ in range(max(1, many // share)):
                stroke(int(g.integers(high)), int(g.integers(round_)), int(g.integers(3, 8)), tone, wide)
    SHEETS[key] = t
    return t


def shaded(tones, light):
    """Tones moved by the light: an accent keeps its hue until it is well in the shade or the light."""
    base = tones + light
    return np.where(tones >= 7, np.where(light < -1.1, 1, np.where(light > 1.3, 4, tones)), np.clip(np.round(base), 0, 6)).astype(int)


def share(c, g, much=0.35):
    """Now and then a texel takes its left neighbour's tone (the user: neighbours should share a colour)."""
    for x in range(1, c.shape[1]):
        take = (np.abs(c[:, x] - c[:, x - 1]) == 1) & (g.random(len(c)) < much) & (c[:, x] < 7) & (c[:, x - 1] < 7)
        c[take, x] = c[take, x - 1]
    return c


def tile(kind, seed=0):
    """One side of the log block, 16 x 16; tiles stacked on each other go on."""
    t = sheet(kind, 16, 16, seed)
    if kind == 'palm':
        t = t.copy()
        rag = np.random.default_rng(seed + 5).integers(0, 3, 16)
        for top in (0, 8):
            t[(top - 1) % 16], t[top], t[top + 1] = 0.8, 5.6, np.where(rag == 0, 5, t[top + 1])
    return np.array(RAMPS[kind], np.uint8)[share(shaded(t, 0.0), np.random.default_rng(seed + 9), 0.3)]


def top(kind, seed=0):
    """The log's cut end: rings of its own lighter wood inside a rim of bark."""
    g, y = np.random.default_rng(seed + 3), np.arange(16) - 7.5
    d = np.maximum(np.abs(y)[:, None], np.abs(y)[None]) * 0.55 + np.hypot(y[:, None], y[None]) * 0.5
    c = np.where(d.astype(int) % 2 == 0, 5, 4) + (g.random((16, 16)) < 0.12) * -1
    c = np.where(d < 1.4, 3, c)
    edge = np.maximum(np.abs(y)[:, None], np.abs(y)[None]) > 7
    return np.array(RAMPS[kind], np.uint8)[np.where(edge, np.where(g.random((16, 16)) < 0.3, 1, 2), c).astype(int)]


# ---------------------------------------------------------------- the palm's leaves

LEAF = ((14, 58, 60), (20, 80, 70), (30, 104, 78), (44, 130, 84), (66, 156, 88), (104, 184, 96), (156, 208, 112))      # teal shade to yellow-green light
RIM = ((74, 30, 58), (104, 40, 72), (138, 54, 88), (168, 76, 100), (192, 108, 106))                                         # crimson, warm where it meets the green


def leaf_half(t):
    """How wide the leaf is (0 to 1 of its widest) at t of its length."""
    return np.interp(t, [0, .1, .17, .28, .42, .56, .7, .84, .94, 1], [.11, .13, .3, .7, .96, 1, .9, .64, .34, .06])


def leaf(t, w, up, seed, half, long):
    """A leaf's colours and what of it is there. t: 0 at the stalk to 1 at the tip; w: px from the midrib, signed; half: its half width in px."""
    g = np.random.default_rng(seed)
    side = (w > 0).astype(int)
    a = np.abs(w)
    # torn a little: a few notches at the tip half
    cut = np.zeros(t.shape)
    for k in range(5):
        at, s = 0.5 + 0.45 * g.random(), g.integers(2)
        cut = np.maximum(cut, np.where(side == s, np.clip(1.6 - np.abs(t - at) * long / 1.1, 0, 2.4), 0))
    edge = leaf_half(t) * half - cut
    there = (a < edge) & (t >= 0) & (t <= 1)
    rib = np.abs(((t * long - a * 0.9) / 5.0) % 1 - 0.5)                    # side ribs, slanting to the tip
    c = 3.2 + 1.5 * np.sin(np.clip(t, 0, 1) * 3.1) - 1.2 * (side == 0) + 0.9 * (rib < 0.1) - 0.5 * (rib > 0.42) - 1.3 * (t < 0.14) - 1.2 * (t < 0.06)
    c = np.where(a < 1.0, 5.6, c)
    out = np.array(LEAF, float)[np.clip(np.round(c - (0 if up else 1.7)), 0, 6).astype(int)]
    wide = np.clip((t - 0.16) / 0.45, 0, 1) * half * 0.27 + (t > 0.86) * 2.0        # the crimson rim, broad round the tip
    d = edge - a
    r = np.where(d < 1.0, 1.0, np.where(d < wide - 1.0, 2.2, 3.4)) + 0.6 * (rib < 0.12) - (0.9 * (side == 0) if up else 1.1)
    return np.where((d < wide)[..., None], np.array(RIM, float)[np.clip(np.round(r), 0, 4).astype(int)], out), there


BUD = ((52, 34, 52), (88, 40, 58), (134, 50, 62), (176, 66, 70), (206, 92, 86), (230, 132, 112))
