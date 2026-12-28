"""通用淡青銅方塊的畫法和樣本貼圖（圖 104 的 A，使用者 2026-12-29：照建議做）。這支只寫到這個資料夾；遊戲檔案由 build_bronze_blocks.py 產生。

繪製前設定卡
1. 這是什麼：迷宮建築用的青銅，整塊、半磚、樓梯、牆共用一種。取代 labyrinth_brass_block 一組和 labyrinth_bronze。
   常常只有一格寬（門框、池邊、橫帶），所以要讀成一條金屬，不是一塊一塊的銅磚。
2. 特性：包漿的老青銅，半光面。面上安靜，只有長條、柔和的深淺；亮邊只走在整片金屬的外緣。
3. 現實參照：老教堂的青銅窗框和包邊；SR2 envLabyrinthBronzeTrim01（大片很平，只有邊上一條細亮線，綠鏽只佔幾處）。
4. 原版基準：block/copper_block（相鄰色階差很小、整片連續）、block/smooth_stone（一個面需要多少東西）。
顏色只用 materials.json 的 bronze 和 bronze_olive；石頭用 labyrinth_pale_brick 的顏色。

- gilded_labyrinth_brick 用甲：連成長條時是同一種青銅，單獨一顆、整面牆都畫成石磚（client/model/BronzeStrip）。乙是 stone_with_line.png，灰磚加一條細銅線，沒有用。
- labyrinth_bronze.png 給水工廠 8 個燈圈零件：它們和舊方塊用同一張貼圖，剪上面五列當長條。
- 亮邊要看旁邊有沒有同一種金屬：遊戲裡由 client/model/BronzeBlockModel 算，和這裡的 rim() 是同一個算法（bronze_cases.py 有幾十組對照答案）。

    python -X utf8 docs/art_spec_v7/labyrinth/bronze_set/bronze_block.py      -> 同資料夾的 png
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
from materials import tones  # noqa: E402

N = 128
hexes = lambda names: np.array([[int(c[i:i + 2], 16) for i in (1, 3, 5)] for c in names], np.uint8)
BRONZE, OLIVE = hexes(tones('bronze')), hexes(tones('bronze_olive'))[0]
GROOVE, DEEP, DARK, LOW, WARM, MID, LIGHT, SHINE = range(8)
STONE = hexes('#6c6980 #78748b #86829a #958fa9 #9b95ae #a199b3 #a79fb9 #ada4be #b9aec8 #c6bbd3'.split())      # labyrinth_pale_brick


def noise(seed, cx, cy):
    """Soft noise that wraps, 0 to 1."""
    g = np.random.default_rng(seed).random((cy, cx))
    y, x = np.mgrid[:N, :N]
    u, v = x / N * cx, y / N * cy
    i, j = u.astype(int), v.astype(int)
    f, h = u - i, v - j
    f, h = f * f * (3 - 2 * f), h * h * (3 - 2 * h)
    a = g[j % cy, i % cx] * (1 - f) + g[j % cy, (i + 1) % cx] * f
    b = g[(j + 1) % cy, i % cx] * (1 - f) + g[(j + 1) % cy, (i + 1) % cx] * f
    o = a * (1 - h) + b * h
    return (o - o.min()) / (o.max() - o.min())


def runs(l, least=3):
    """No short scrap of a tone: soft edges in level steps of at least `least` px."""
    l = l.copy()
    for y in range(N):
        cut = [0] + [k for k in range(1, N) if l[y, k] != l[y, k - 1]] + [N]
        for a, b in zip(cut[:-1], cut[1:]):
            if b - a < least:
                l[y, a:b] = l[y, a - 1]
    return l


def metal():
    """8 x 8 blocks of the surface under the edge: broad quiet patches, a few longer streaks, verdigris in a handful of places. Indices into BRONZE, 9 = olive."""
    n = .66 * noise(131, 6, 12) + .34 * noise(132, 14, 42)
    lo, hi, top = (np.quantile(n, q) for q in (.10, .50, .93))
    l = LOW + runs((n > hi).astype(int) + (n > top).astype(int) - (n < lo).astype(int))
    s = .7 * noise(141, 7, 16) + .3 * noise(142, 18, 40)
    return np.where(runs((s > np.quantile(s, .992)).astype(int), 3) > 0, 9, l)


def colour(l):
    return np.concatenate([BRONZE, BRONZE[:1], OLIVE[None]])[l]


SHEET = metal()
RIM = (LIGHT, MID)                                        # from the outline inwards: the lit edge and its fall
GLINT = runs((noise(151, 11, 8) > .60).astype(int), 5) > 0        # where along an upper edge it shines


def rim(cover, beside=None):
    """For each px of a face: 0 the lit edge (two px wide), 1 its fall (one px), more: the surface; and whether open air lies right above it.
    client/model/BronzeFace.java does the same sum in the game."""
    beside = cover if beside is None else beside
    k = np.full((16, 16), 9.0)
    for dy in range(-3, 4):
        for dx in range(-3, 4):
            if dx or dy:
                off = ~(cover if dy < 0 else beside)[16 + dy:32 + dy, 16 + dx:32 + dx]
                d = max(abs(dx), abs(dy)) - 1 if not (dx and dy) else np.hypot(dx, dy) - 1.25 + .25 * (abs(dx) == abs(dy))
                k = np.where(off, np.minimum(k, d), k)
    return np.where(k < 3, np.floor(k + .01), 9).astype(int), ~cover[15:31, 16:32]


def face(cover, at, beside=None):
    """One face of one block. cover: 48 x 48, True where the same metal goes on in this plane (or before it), the block itself in the middle.
    beside: the same, and where it goes on one block further back too: a round wall is a flight of such steps, and only their upper edges stay lit.
    at: its place in the 8 x 8 sheet. Every px near the outline gets the rim's tone; an outer corner is turned round."""
    j, i = at // 8 * 16, at % 8 * 16
    l = SHEET[j:j + 16, i:i + 16].copy()
    near, up = rim(cover, beside)
    for r, tone in enumerate(RIM):
        l[near == r] = tone
    l[(near == 0) & up & GLINT[j:j + 16, i:i + 16]] = SHINE
    return colour(l)


def plain():
    """The 16 x 16 picture that other models cut strips from (the Waterworks' lamp rings take its first five rows): a lit upper edge, a dark lower one."""
    def odd(j, i):
        b = SHEET[j * 16:j * 16 + 16, i * 16:i * 16 + 16]
        return abs((b == DARK).mean() - .14) + abs((b == WARM).mean() - .3) + 9 * (b == 9).mean() + (b[:, 0] != b[:, 15]).mean(), j, i
    _, j, i = min(odd(j, i) for j in range(8) for i in range(8))
    l = SHEET[j * 16:j * 16 + 16, i * 16:i * 16 + 16].copy()
    l[0], l[1], l[3, 3:9], l[4], l[14], l[15] = np.where(GLINT[0, :16], SHINE, LIGHT), MID, WARM, DARK, DARK, DEEP
    return colour(l)


def stones(edge_up, edge_down, line=True):
    """What the gilded brick may become: long quiet stones, four blocks by one; where the masonry ends above or below, a thin bronze strip."""
    y, x = np.mgrid[:N, :N]
    row = y // 16
    sx = (x + 24 * row) % N
    one = np.zeros((N, N), int)
    r = np.random.default_rng(7)
    for a in range(8):
        for b in range(2):
            one[(row == a) & (sx // 64 == b)] = r.choice([-1, 0, 0, 1])
    n = .72 * noise(71, 5, 9) + .28 * noise(72, 12, 30)
    l = 5 + one + runs((n > np.quantile(n, .82)).astype(int) - (n < np.quantile(n, .2)).astype(int))
    px, py = sx % 64, y % 16
    l[(px == 62) | (py == 14)] = 3
    l[(px == 0) | (py == 0)] = 8
    l[(px == 63) | (py == 15)] = 1
    o = STONE[l]
    if edge_up and line:
        o[py == 0], o[py == 1], o[py == 2], o[py == 3] = BRONZE[LIGHT], BRONZE[MID], BRONZE[LOW], STONE[2]
    if edge_down and line:
        o[py == 12], o[py == 13], o[py == 14], o[py == 15] = STONE[3], BRONZE[MID], BRONZE[LOW], BRONZE[GROOVE]
    return o


if __name__ == '__main__':
    Image.fromarray(colour(SHEET)).save(HERE / 'bronze_surface.png')
    shapes = ('########', '########', '##....##', '##....##', '##....##', '........', '########', '.#...#..')
    big = np.kron(np.array([[c == '#' for c in r] for r in shapes]), np.ones((16, 16), bool))
    big = np.pad(big, 16)
    o = np.zeros((N, N, 3), np.uint8)
    o[:] = (90, 86, 104)
    for j in range(8):
        for i in range(8):
            if shapes[j][i] == '#':
                o[j * 16:j * 16 + 16, i * 16:i * 16 + 16] = face(big[j * 16:j * 16 + 48, i * 16:i * 16 + 48], j * 8 + i)
    Image.fromarray(o).save(HERE / 'bronze_outline.png')
    Image.fromarray(plain()).save(HERE / 'labyrinth_bronze.png')
    Image.fromarray(np.concatenate([stones(True, False), stones(False, True)], 1)).save(HERE / 'stone_with_line.png')
    a = colour(SHEET).astype(float)
    share = [float((SHEET == k).mean().round(3)) for k in (DARK, LOW, WARM, MID, 9)]
    print('surface: dark, low, warm, mid, olive', share, 'mean', a.mean((0, 1)).round())
