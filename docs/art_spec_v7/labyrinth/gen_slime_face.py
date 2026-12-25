"""史萊姆臉浮雕圓牌 labyrinth_slime_face（SR2 labyFlatSlimeDeco＋貼圖 objLabyMuralSlime 上半的小圓：閉著的彎彎眼、小微笑）。

一塊 7×7 格去掉四角的古銅圓牌：外圈是 labyrinth_brass_ring_d7（同樣的像素和厚度），接一圈寬的古銅框、一道細凹溝，中間是凸起的臉，比例照 SR2（臉的半徑是整塊的 0.7，SR2 是 0.65）。
圓用 1 px 的格子判斷，和銅環同一種畫法。眼睛和嘴是刻進去的溝，不是貼圖畫的。

輸出：textures/block/labyrinth_slime_face.png、models/block/slime_face/*.json、blockstates/labyrinth_slime_face.json。
從 repo 根目錄執行：python -I docs/art_spec_v7/labyrinth/gen_slime_face.py [--write]（不加 --write 只出預覽到 build/previews）
"""
import colorsys
import json
import math
import random
import sys
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve()
sys.path.insert(0, str(HERE.parents[1] / 'labyrinth_brass'))
from paint_brass_frame import FACING_ROT, in_ring, rects_from_mask, relief, uvd_box

A = Path('src/main/resources/assets/mcslime')
NAME, SHEET = 'labyrinth_slime_face', 128
D = 7
CELLS = [(cx, cy) for cy in range(D) for cx in range(D) if (cx in (0, D - 1)) + (cy in (0, D - 1)) < 2]    # Java LabyrinthSlimeFaceBlock：從左下一列一列往上
N, MID, R, RIM = 16 * D, 8 * D, 39, 41                                                             # 整塊 112 px 見方，圓心 (56,56)；臉的半徑 39 px，古銅框從 41 px 開始
PLATE, CUT, GAP = 7, 4, 1                                                                          # 離牆：臉 7 px，眼和嘴的底 4 px，臉和框中間的細溝 1 px
STEPS = (4, 6)                                                                                     # 臉最外兩圈的斜邊
COLLAR = (3, 5, 5, 5, 5, 4, 3)                                                                     # 古銅框由內往外的高度，接到金環


def hsv(h, s, v):
    return tuple(round(c * 255) for c in colorsys.hsv_to_rgb(h / 360, s / 100, v / 100)) + (255,)


# 古銅：比後面的銅牆（#bd918c）暖一點、深一點，比銅環（#804930）淡；暗部往紅紫，亮部往黃
C0, C1, C2, C3a, C3, C3b, C4, C5 = (hsv(*c) for c in ((352, 48, 26), (0, 48, 39), (8, 47, 53), (13, 45, 61), (16, 44, 65), (18, 43, 69), (23, 40, 78), (32, 34, 91)))


def dist(x, y):
    return math.hypot(x + .5 - MID, y + .5 - MID)


def framed(x, y):
    return 0 <= x < N and 0 <= y < N and in_ring(D, x, y)


def inside(x, y):
    return 0 <= x < N and 0 <= y < N and (2 * x + 1 - 2 * MID) ** 2 + (2 * y + 1 - 2 * MID) ** 2 < (2 * R) ** 2


# 五官：(中間 x, 端點 y, 半寬, 弧高（正＝往上拱）, 中間粗, 兩端粗)，單位 px、圓心是 0
FACE = ((-21.5, -2.5, 8, 4.2, 4.4, 2.6), (21.5, -2.5, 8, 4.2, 4.4, 2.6), (0, -8, 8.5, -4.2, 3.8, 2.6))


def cut(x, y):
    """這一格是不是刻下去的"""
    px, py = x + .5 - MID, y + .5 - MID
    for cx, base, half, bow, thick, thin in FACE:
        for i in range(41):
            t = i / 20 - 1
            if math.hypot(px - cx - t * half, py - base - bow * (1 - t * t)) <= (thin + (thick - thin) * (1 - t * t)) / 2:
                return True
    return False


def depth(x, y):
    if framed(x, y):
        return relief(D, x, y)
    if not inside(x, y):
        if not (0 <= x < N and 0 <= y < N) or dist(x, y) > 8 * D - 4:
            return 0
        k = int(dist(x, y) - RIM)
        return GAP if dist(x, y) < RIM else COLLAR[min(k, len(COLLAR) - 1)]
    k = int(R - dist(x, y))
    return STEPS[k] if k < len(STEPS) else CUT if cut(x, y) else PLATE


def grain(x, y):
    """橫的短擦痕：高 2 px、長 5～8 px，每列錯開；-0.5～0.5"""
    row = y // 2
    return random.Random(row * 977 + (x + row * row * 5) // (5 + row * 7 % 4)).random() - .5


def colour(x, y):
    """正面的顏色；光從左上來，臉微微鼓起"""
    a = math.atan2(y + .5 - MID, x + .5 - MID)
    lit = math.cos(a - math.radians(125))                                                           # 左上 1，右下 -1
    if not inside(x, y):
        k = int(dist(x, y) - RIM)
        if dist(x, y) < RIM:
            return C0 if lit > -.3 else C1
        if k == 0:                                                                                  # 朝裡的斜邊：右下那側接到光
            return C4 if lit < -.45 else C3a if lit < .2 else C1
        if k >= len(COLLAR) - 2:                                                                    # 朝外的斜邊
            return C3 if lit > .45 and k == len(COLLAR) - 2 else C1 if lit < -.2 or k > len(COLLAR) - 2 else C2
        v = lit * .9 + grain(x, y) * .7
        return C4 if v > .8 else C3b if v > .3 else C3 if v > -.3 else C3a if v > -.8 else C2
    k = R - dist(x, y)
    if k < 1:
        return C2 if lit > .1 else C1
    if k < 2:
        return C5 if lit > .55 else C4 if lit > -.25 else C2
    if cut(x, y):
        return C0 if not cut(x, y + 1) or not cut(x, y + 2) else C1
    if cut(x, y + 1):                                                                               # 溝的下緣接到光
        return C5
    if cut(x, y - 1):
        return C3a
    if k < 4:
        return C4 if lit > .5 else C2 if lit < -.45 else C3
    v = (dist(x, y) / R) ** 2 * lit * 1.7 + grain(x, y) * .75                                          # 左上亮、右下暗，中間平
    return C4 if v > .95 else C3b if v > .22 else C3 if v > -.32 else C3a if v > -.95 else C2


def paint():
    ring = Image.open(A / f'textures/block/labyrinth_brass_ring_d{D}.png').convert('RGBA')
    im = Image.new('RGBA', (SHEET, SHEET), C2)                                                      # 圓外填暗銅，遠處的邊不會變黑
    for x in range(N):
        for y in range(N):
            if framed(x, y):
                im.putpixel((x, N - 1 - y), ring.getpixel((x, N - 1 - y)))
            elif depth(x, y):
                im.putpixel((x, N - 1 - y), colour(x, y))
    for x in range(16):                                                                             # 側面用的兩塊，橫的擦痕：上面給臉，下面給外框（銅環自己的側面）
        for y in range(16):
            im.putpixel((N + x, y), (C3a, C2, C3a, C2, C1)[(y * 3 + (x + y * 5) // 7) % 5])
    im.paste(Image.open(A / 'textures/block/labyrinth_brass_edge.png').convert('RGBA'), (N, 16))
    return im


def side(a, b, s, frame):
    """側面 a×b px，取右邊的擦痕，1:1"""
    x, y, k = N + s % (16 - a + 1), 16 if frame else 0, 16 / SHEET
    return {'uv': [x * k, y * k, (x + a) * k, (y + b) * k], 'texture': '#face'}


def model(cx, cy):
    at = lambda u, v: depth(cx * 16 + u, cy * 16 + v)
    els, k = [], 16 / SHEET
    kind = lambda u, v: (at(u, v), framed(cx * 16 + u, cy * 16 + v))
    for d, frame in sorted({kind(u, v) for u in range(16) for v in range(16)} - {(0, False)}):
        for u0, u1, v0, v1 in rects_from_mask([[kind(u, v) == (d, frame) for u in range(16)] for v in range(16)]):
            f, t = uvd_box(u0, u1, v0, v1, 0, d)
            w, h, x, y = u1 - u0, v1 - v0, cx * 16 + u0, cy * 16 + v0
            faces = {'north': {'uv': [x * k, (N - y - h) * k, (x + w) * k, (N - y) * k], 'texture': '#face'}}
            open_ = lambda cells: any(depth(*c) < d for c in cells)                                  # 旁邊比較低才看得到側面
            for name, cells, a, b in (('up', [(x + i, y + h) for i in range(w)], w, d), ('down', [(x + i, y - 1) for i in range(w)], w, d),
                                      ('east', [(x - 1, y + i) for i in range(h)], d, h), ('west', [(x + w, y + i) for i in range(h)], d, h)):
                if open_(cells):
                    faces[name] = side(a, b, x + 3 * y, frame)
            els.append({'from': f, 'to': t, 'faces': faces})
    return {'parent': 'minecraft:block/block', 'textures': {'particle': f'mcslime:block/{NAME}', 'face': f'mcslime:block/{NAME}'}, 'elements': els}


def preview(im, path):
    """正面圖：銅牆上的圓牌（遊戲裡朝南的面亮度 0.8）；右邊是遠看的大小"""
    out = Image.open(A / 'textures/block/labyrinth_sky_copper_band_ctm.png').convert('RGB')
    for x in range(N):
        for y in range(N):
            if depth(x, y):
                out.putpixel((8 + x, 8 + N - 1 - y), im.getpixel((x, N - 1 - y))[:3])
    out = out.point(lambda v: round(v * .8))
    sheet = Image.new('RGB', (128 * 6 + 300, 768), (30, 30, 36))
    sheet.paste(out.resize((768, 768), Image.NEAREST), (0, 0))
    for i, s in enumerate((256, 128, 64)):
        sheet.paste(out.resize((s, s), Image.LANCZOS), (790, 20 + (0, 280, 430)[i]))
    path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(path)


def main():
    im = paint()
    preview(im, Path('build/previews') / f'{NAME}.png')
    models = {c: model(*c) for c in CELLS}
    print(len(CELLS), 'cells,', sum(len(m['elements']) for m in models.values()), 'elements, most in one', max(len(m['elements']) for m in models.values()))
    if '--write' not in sys.argv:
        return
    im.save(A / f'textures/block/{NAME}.png')
    (A / 'models/block/slime_face').mkdir(exist_ok=True)
    variants = {}
    for i, c in enumerate(CELLS):
        name = f'slime_face/{NAME}_c{c[0]}_{c[1]}'
        (A / f'models/block/{name}.json').write_text(json.dumps(models[c], indent=1) + '\n', encoding='utf-8')
        for facing, turn in FACING_ROT.items():
            variants[f'cell={i},facing={facing}'] = {'model': f'mcslime:block/{name}', **turn}
    (A / f'blockstates/{NAME}.json').write_text(json.dumps({'variants': variants}, indent=1) + '\n', encoding='utf-8')


if __name__ == '__main__':
    main()
