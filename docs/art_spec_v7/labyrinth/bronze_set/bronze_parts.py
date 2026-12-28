"""通用淡青銅的共用零件樣本（圖 104 的 B）：方框的轉角，和對齊格線的長條。只寫到這個資料夾，不動遊戲檔案。

繪製前設定卡
1. 這是什麼：貼在牆上和地上的銅邊。圓框（labyrinth_brass_ring_d*）和直條（labyrinth_brass_band）已經有了，這裡只補缺的。
2. 特性：和圓框同一個剖面：外側面、斜面、中間的平脊。長條是方的，上緣亮、下緣暗。
3. 現實參照：老教堂的青銅窗框，轉角是彎過去的；步道兩側的金屬路緣和扶手。
4. 原版基準：block/copper_block；剖面和貼圖直接用 build_sky_bronze.py 的圓框。

- 轉角 corner(w)：四分之一圈，外半徑一格，寬 w px（4 到 14）。兩端剛好接上同寬的直條。
  和圓框用同一支產生器，所以剖面、貼圖、亮暗都一樣。寬 4 px 的就是現有的 labyrinth_brass_ring_d2。
- 圓弧 arch(d, w)：圓框的上半，最低的兩格下半截是直的，往下接同寬的直條；whole(d, w) 是整圈。寬度可以和現有的圓框不同。
  熔岩河的圓門用 d=7、w=14：SR2 那扇門外面是一道兩腳落地的銅拱（labyTrim_arch03_b 兩段加 labyTrim_box03_b 兩根），
  寬 0.89 格、凸出門框 0.87 格（70%）。這裡一樣寬，但貼著牆只凸 0.25 格，和其他圓框同厚。
- calm()：最寬的銅條（14 px）中間的平脊改成一道寬的亮帶。現有貼圖在那裡是五條直線，放大看像木紋。
  真的要換，main 上 14 px 的直條和 d17 的圓框會跟著變，要先問過協調。
- 長條 STRIPS：熔岩區出口隧道兩側的路緣、扶手，和地板上的嵌條。一段剛好一格長，貼圖四格一輪。
  現在的長條一段長 0.984 格，沒有對齊格線，所以幾乎每一格的零件都不一樣（出口隧道這 152 格用了 132 種；換成這裡的長條只要 18 種）。
  明暗的畫法和旁邊的專用零件一樣：遊戲不加方向明暗，每一面自己一個色階。
- skin()：拱圈、格柵這些專用零件加上同樣花紋的示範。真的要換，要改熔岩組的 copper_trim.py 的貼圖座標，編號和形狀不變。

    python -X utf8 docs/art_spec_v7/labyrinth/bronze_set/bronze_parts.py      -> corner_w*.json、bronze_strip.png、bronze_ring_calm.png
"""
import json
import sys
from math import cos, degrees, pi, sin
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE.parent)]
import bronze_block as bb  # noqa: E402
import build_sky_bronze as sky  # noqa: E402

TEXTURES = {'particle': 'mcslime:block/labyrinth_sky_copper_band', 'ring': 'mcslime:block/labyrinth_bronze_ring', 'back': 'mcslime:block/labyrinth_sky_copper_band_top_ctm'}


def corner(w):
    """{(column, row): elements} of the four corners of a frame w px wide, made with the rings' own bars.
    Of the bars every second one lies a hair lower. In a ring that goes on all the way round; here both ends of each corner are the lower ones,
    or their fronts would lie in one plane with the straight pieces they run into and flicker."""
    many = 5
    r, rm, h, out = 16, 16 - w / 2, pi / 4 / many, {}
    for q, c in enumerate(((1, 1), (0, 1), (0, 0), (1, 0))):
        els = out[c] = []
        for j in range(many):
            f = q * pi / 2 + h * (2 * j + 1)
            m = rm * cos(h)
            ends = [e for e, k in (('west', 0), ('east', many - 1)) if j == k]
            sky.bar(els, 16 - (r + m * cos(f) - 16 * c[0]), r + m * sin(f) - 16 * c[1], 90 - degrees(f), rm * sin(h), (2 * h, 2 * h), w, 1 - j % 2, (rm * (f - h), -rm * (f + h)), ends)
    return out


def arch(d, w):
    """{(column, row): elements} of the upper half of a round frame d blocks across and w px wide, as seen from the front, for an odd d: its two lowest cells are
    straight in their lower half, so that straight pieces of the same width carry on below. whole(d, w): all of the round frame."""
    was, sky.WIDTH[d] = sky.WIDTH[d], w
    try:
        cells, halves = sky.ring(d)
    finally:
        sky.WIDTH[d] = was
    mid = d // 2
    out = {c: e for c, e in cells.items() if c[1] > mid}
    out.update({(x, mid): halves[(x, mid), 'down'] for x in (0, d - 1)})
    return {c: shown(e) for c, e in out.items()}


def whole(d, w):
    was, sky.WIDTH[d] = sky.WIDTH[d], w
    try:
        cells, _ = sky.ring(d)
    finally:
        sky.WIDTH[d] = was
    return {c: shown(e) for c, e in cells.items()}


def shown(els):
    """Without the faces that the game only draws where a frame runs into something else."""
    keep = [dict(e, faces={k: f for k, f in e['faces'].items() if 'tintindex' not in f}) for e in els]
    return [e for e in keep if e['faces']]


def calm():
    """The rings' picture with a quiet crest for the widest frames (14 px): five lines on nine pixels make a broad arch look like planed wood. Here one broad
    sheen lies along the middle, as on every narrower frame, and the edges fall off to both sides. Every other row stays as it is."""
    im = np.asarray(Image.open(HERE.parents[3] / 'src/main/resources/assets/mcslime/textures/block/labyrinth_bronze_ring.png').convert('RGB')).copy()
    y, n = sky.AT['c9']
    l = np.repeat(np.array([bb.LOW, bb.WARM, bb.MID, bb.MID, bb.LIGHT, bb.MID, bb.WARM, bb.WARM, bb.LOW])[:, None], 48, 1)
    for j, i, long, tone in ((4, 6, 13, bb.SHINE), (4, 33, 9, bb.SHINE), (3, 2, 21, bb.LIGHT), (5, 28, 17, bb.LIGHT), (2, 25, 14, bb.WARM), (6, 5, 16, bb.LOW), (1, 34, 12, bb.LOW),
                             (8, 12, 10, bb.DARK), (0, 40, 11, bb.DARK), (7, 22, 6, 9), (8, 23, 4, 9)):      # where the sheen runs broader or gives out, and one patch of verdigris
        l[j, (np.arange(long) + i) % 48] = tone
    c = bb.colour(l)
    im[y:y + n, :48], im[y:y + n, 48:] = c, c[:, :16]
    return im


# ================================================================= strips one block long, laid along x; the wall or the way's edge is in the south (z 16)
ROWS = {'rail': (0, 12), 'rail_top': (12, 4), 'kerb': (16, 4), 'kerb_top': (20, 8), 'floor': (28, 7), 'under': (35, 2)}


def move(tone, rows, across):
    """The broad surface of the block moved to a side's own tone: the special trims are not shaded by the game, each side has a tone of its own instead."""
    b = bb.SHEET[rows[0]:rows[1], :across]
    return np.clip(np.where(b == 9, tone, np.where(b <= bb.LOW, tone - 1, np.where(b == bb.WARM, tone, tone + 1))), 0, 7)


def strip():
    """64 px along, a set of rows for every side of a strip, with a lit upper edge and a dark foot."""
    l = np.full((64, 64), bb.LOW)
    for k, tone in (('rail', bb.WARM), ('rail_top', bb.LIGHT), ('kerb', bb.WARM), ('kerb_top', bb.LIGHT), ('floor', bb.LIGHT), ('under', bb.DEEP)):
        y, n = ROWS[k]
        l[y:y + n] = move(tone, (8 + y, 8 + y + n), 64)
    lit = np.where(bb.GLINT[5, :64], bb.SHINE, bb.LIGHT)
    for k, rows in (('rail', {0: lit, 1: bb.MID, 10: bb.LOW, 11: bb.DARK}), ('kerb', {0: lit, 3: bb.DARK}), ('floor', {0: bb.SHINE, 6: bb.SHINE})):
        for i, v in rows.items():
            l[ROWS[k][0] + i] = v
    return bb.colour(l)


def skin(tone, high):
    """128 x 16 px for the side of a slanting trim, `high` px of it used: the block's surface moved to that side's own tone, with a lit upper edge and a darker lower one.
    The trims are plain today (labyrinth_bronze_flat_*); this shows them with the same pixels as the block. Their numbers and shapes stay."""
    l = move(tone, (40, 56), 128)
    if high >= 4:
        l[0], l[high - 1] = tone + 2, tone - 1
    return bb.colour(np.clip(l, 0, 7))


def bar(a, b, k, front, top, flip):
    """A box a..b for the k-th block of four. flip: for the other side of the way (its front looks south instead of north)."""
    (x0, y0, z0), (x1, y1, z1) = a, b

    def uv(row, n):
        y = ROWS[row][0]
        r = [k * 4 + x0 / 4, y / 4, k * 4 + x1 / 4, (y + n) / 4]
        return [r[2], r[1], r[0], r[3]] if flip else r
    if flip:
        z0, z1 = 16 - z1, 16 - z0
    n = ROWS[top][1]
    up = uv(top, n)
    f = {'up': {'uv': up if flip else [up[0], up[3], up[2], up[1]], 'texture': '#strip'}, 'south' if flip else 'north': {'uv': uv(*front), 'texture': '#strip'}}
    if y0 > 0:                                                                     # nobody sees the underside of what lies on the floor
        f['down'] = {'uv': uv('under', 2), 'texture': '#strip'}
    if flip:
        f['up']['uv'] = [up[2], up[1], up[0], up[3]]
    return {'from': [x0, y0, z0], 'to': [x1, y1, z1], 'shade_direction_override': 'up', 'faces': f}


def sill(k, x0=0, x1=16):
    """The kerb as a door's sill, against the gate in the south; x0, x1: where it ends inside the block."""
    e = bar((x0, 0, 8), (x1, 4, 16), k, ('kerb', 4), 'kerb_top', False)
    for side, on in (('west', x0 > 0), ('east', x1 < 16)):
        if on:
            e['faces'][side] = {'uv': [0, ROWS['kerb'][0] / 4, 2, ROWS['kerb'][0] / 4 + 1], 'texture': '#strip'}
    return [e]


def strips(k, flip):
    """{'side': the kerb with the rail over it, 'floor': the band in the floor}"""
    return {'side': [bar((0, 0, 6), (16, 4, 14), k, ('kerb', 4), 'kerb_top', flip), bar((0, 10, 10), (16, 22, 14), k, ('rail', 12), 'rail_top', flip)],
            'floor': [bar((0, 0, 1), (16, 1, 8), k, ('under', 1), 'floor', flip)]}


if __name__ == '__main__':
    for w in (6, 8):
        for (x, y), els in corner(w).items():
            (HERE / f'corner_w{w}_c{x}_{y}.json').write_text(json.dumps({'textures': TEXTURES, 'elements': els}, indent=1) + '\n', encoding='utf-8', newline='\n')
        print('corner', w, {c: len(e) for c, e in corner(w).items()}, 'elements')
    Image.fromarray(strip()).save(HERE / 'bronze_strip.png')
    Image.fromarray(calm()).save(HERE / 'bronze_ring_calm.png')
