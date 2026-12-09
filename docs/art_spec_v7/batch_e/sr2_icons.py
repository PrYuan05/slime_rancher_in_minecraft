"""SR2 資源圖示 → 16×16 像素圖示（使用者：「參考原圖……顏色位置與形狀一樣，並且皆有內深色框與外白框」）。

做法（每張 512×512 的 SR2 iconCraft 圖）：
1. 剪影：alpha 的外框縮到 16×16（長邊撐滿），每格覆蓋 ≥ 45% 就算在剪影裡。
2. 本體：去掉 SR2 貼紙的白邊（和外緣相連的近白色區塊），剩下的本體顏色用 k-means 收成 K 色（預設 7）。
   內部的白色（雪花、反光）不和外緣相連，會留下來。
3. 每個 16×16 格子取本體像素裡**最多的那個色**（多數決，不取平均），所以邊界不會糊成中間色、位置照原圖。
   格子裡沒有本體像素（落在白邊上）時，用最近的本體像素。
4. 外框：剪影最外一圈 1 px 是白框（近白、不用純白）；再往內一圈 1 px 是深色框，取那一格的顏色壓暗、往藍紫偏，
   所以每一段深框跟著旁邊的材質換色（像 SR2 圖示的內描邊）。
5. 孤兒像素：內部一格的顏色和四鄰都不同、而且不是最亮的反光色時，改成四鄰最多的顏色。

用法：python -I docs/art_spec_v7/batch_e/sr2_icons.py [名稱 ...] [--dry-run]
寫入前備份到 .texture_backups/2026-12-09_batch_e/，預覽 build/previews/sr2_icons.png（SR2 原圖｜本作放大｜1×）。
"""
from __future__ import annotations

import colorsys
import re
import shutil
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
ASSETS = ROOT / 'src/main/resources/assets/mcslime'
OUT = ASSETS / 'textures/item'
BACKUP = ROOT / '.texture_backups/2026-12-09_batch_e'
PREVIEW = ROOT / 'build/previews/sr2_icons.png'
SR2 = next(p for p in (ROOT, *ROOT.parents) if (p / 'sr2_resource').exists()) / \
    'sr2_resource/_UI_Export/04_Icons_Craft_Resources/Textures/iconCraft'
N = 16
WHITE = (244, 242, 248, 255)
K = {'default': 7, 'radiant_ore': 9, 'dream_bubble': 6, 'lightning_mote': 6}


def snake(s):
    return re.sub(r'(?<!^)(?=[A-Z])', '_', s).lower().replace('jelly_stone', 'jellystone')


def icons():
    return {snake(p.stem[9:]): p for p in sorted(SR2.glob('iconCraft*.png')) if 'Chick' not in p.stem}


def darken(c):
    h, s, v = colorsys.rgb_to_hsv(*(x / 255 for x in c[:3]))
    d = (250 / 360 - h + 0.5) % 1.0 - 0.5                 # 往藍紫偏 18°
    h = (h + max(-0.05, min(0.05, d))) % 1.0
    if s < 0.08:                                           # 灰、白：給一點冷色
        s = 0.18
    s = min(0.92, s * 1.15 + 0.12)
    v = max(0.16, min(0.42, v * 0.42))
    r, g, b = colorsys.hsv_to_rgb(h, s, v)
    return (round(r * 255), round(g * 255), round(b * 255), 255)


def convert(path, k):
    src = np.asarray(Image.open(path).convert('RGBA')).astype(np.int32)
    A = src[..., 3] > 127
    rgb = src[..., :3]
    white = A & (rgb.min(axis=2) > 222)
    lab, _ = ndimage.label(white)
    edge = A & ~ndimage.binary_erosion(A, iterations=3)
    border_ids = set(np.unique(lab[edge & white])) - {0}
    border = np.isin(lab, list(border_ids))
    body = A & ~border
    # k-means 色盤（只用本體像素）
    pix = rgb[body].astype(np.uint8)
    sample = pix[:: max(1, len(pix) // 40000)]
    pal_img = Image.fromarray(sample.reshape(1, -1, 3), 'RGB').quantize(colors=k, method=Image.Quantize.MEDIANCUT, kmeans=4)
    pal = np.array(pal_img.getpalette()[: 3 * k]).reshape(k, 3)
    idx = np.full(A.shape, -1)
    d2 = ((rgb[body][:, None, :] - pal[None, :, :]) ** 2).sum(axis=2)
    idx[body] = d2.argmin(axis=1)
    # 最近的本體像素（給落在白邊上的格子）
    _, (iy, ix) = ndimage.distance_transform_edt(~body, return_indices=True)
    ys, xs = np.nonzero(A)
    y0, y1, x0, x1 = ys.min(), ys.max() + 1, xs.min(), xs.max() + 1
    side = max(y1 - y0, x1 - x0)
    s = side / N
    oy, ox = y0 - (side - (y1 - y0)) / 2, x0 - (side - (x1 - x0)) / 2
    sil = np.zeros((N, N), bool)
    cell = np.full((N, N), -1)
    for j in range(N):
        for i in range(N):
            ya, yb = int(round(oy + j * s)), int(round(oy + (j + 1) * s))
            xa, xb = int(round(ox + i * s)), int(round(ox + (i + 1) * s))
            ya, xa = max(ya, 0), max(xa, 0)
            reg = A[ya:yb, xa:xb]
            if reg.size == 0 or reg.mean() < 0.45:
                continue
            sil[j, i] = True
            r = idx[ya:yb, xa:xb]
            r = r[r >= 0]
            if r.size:
                cell[j, i] = np.bincount(r, minlength=k).argmax()
            else:
                cy, cx = min((ya + yb) // 2, A.shape[0] - 1), min((xa + xb) // 2, A.shape[1] - 1)
                cell[j, i] = idx[iy[cy, cx], ix[cy, cx]]
    pad = np.pad(sil, 1)
    nb_out = ~pad[:-2, 1:-1] | ~pad[2:, 1:-1] | ~pad[1:-1, :-2] | ~pad[1:-1, 2:]
    outer = sil & nb_out
    po = np.pad(outer, 1)
    inner = sil & ~outer & (po[:-2, 1:-1] | po[2:, 1:-1] | po[1:-1, :-2] | po[1:-1, 2:])
    core = sil & ~outer & ~inner
    # 孤兒像素（保留最亮的反光色）
    lum = pal @ np.array([0.299, 0.587, 0.114])
    brightest = int(lum.argmax())
    c2 = cell.copy()
    for j in range(N):
        for i in range(N):
            if not core[j, i] or cell[j, i] == brightest:
                continue
            nbs = [cell[j + dy, i + dx] for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1))
                   if 0 <= j + dy < N and 0 <= i + dx < N and sil[j + dy, i + dx] and not outer[j + dy, i + dx]]
            if nbs and cell[j, i] not in nbs:
                c2[j, i] = np.bincount(nbs).argmax()
    cell = c2
    # 深框的顏色：取附近（5×5）本體格子裡最多、而且不是近白色的那個色，壓暗。白色的雪花、反光貼到邊上時，深框才不會變灰。
    light = set(np.nonzero(pal.min(axis=1) > 215)[0])
    im = Image.new('RGBA', (N, N), (0, 0, 0, 0))
    for j in range(N):
        for i in range(N):
            if not sil[j, i]:
                continue
            c = tuple(int(v) for v in pal[cell[j, i]]) + (255,)
            if inner[j, i]:
                near = [cell[b, a] for b in range(max(0, j - 2), min(N, j + 3)) for a in range(max(0, i - 2), min(N, i + 3))
                        if sil[b, a] and not outer[b, a] and cell[b, a] not in light]
                if near:
                    c = tuple(int(v) for v in pal[np.bincount(near).argmax()]) + (255,)
                c = darken(c)
            im.putpixel((i, j), WHITE if outer[j, i] else c)
    return im, core


def hx(h):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def paint(im, core, pts, c):
    for x, y in pts:
        if 0 <= x < N and 0 <= y < N and core[y, x]:
            im.putpixel((x, y), c)


def pattern(im, core, x0, y0, rows, c):
    paint(im, core, [(x0 + i, y0 + j) for j, r in enumerate(rows) for i, ch in enumerate(r) if ch == '#'], c)


def t_royal_jelly(im, core):
    """罐身中間（SR2 金色圓章的位置）畫一頂金色三尖皇冠。16 px 裡「金圓章＋深紫皇冠」縮小後像一張臉，
    所以改成金冠直接放在紫色罐身上：尖端亮金、冠身金、下緣一條暗金帶。"""
    base = im.getpixel((5, 6))
    hi, gold, low = hx('#FFE27A'), hx('#E8A23A'), hx('#A8601C')
    paint(im, core, [(x, y) for y in range(7, 13) for x in range(5, 12)], base)
    paint(im, core, [(6, 8), (8, 8), (10, 8)], hi)
    paint(im, core, [(x, y) for y in (9, 10) for x in range(6, 11)], gold)
    paint(im, core, [(8, 9)], hx('#E0508A'))                 # 中間一顆寶石
    paint(im, core, [(x, 11) for x in range(6, 11)], low)
    paint(im, core, [(5, 5), (6, 2)], hx('#F4EEFA'))       # 罐身、蓋子左上的白色反光點
    return im


def t_perfect_snowflake(im, core):
    """球體重新上色（左上淺、中間、右下深三段），再畫右上的大雪花（7×7，六臂）和左下的小雪花（5×5）。"""
    light, mid, deep = hx('#62D2F6'), hx('#16B4EC'), hx('#0C88D2')
    for y in range(N):
        for x in range(N):
            if core[y, x]:
                im.putpixel((x, y), light if x + y < 8 else mid if x + y < 17 else deep)
    w = hx('#F4FAFF')
    pattern(im, core, 7, 2, ["...#...", "#..#..#", ".#.#.#.", "..###..", ".#.#.#.", "#..#..#", "...#..."], w)
    pattern(im, core, 2, 8, ["..#..", "#.#.#", ".###.", "#.#.#", "..#.."], w)
    paint(im, core, [(4, 3), (3, 4)], w)                    # 左上反光
    return im


def t_lightning_mote(im, core):
    """整張手畫：SR2 的圖上下有閃電，外框是瘦長的，自動縮下來圓會變菱形。
    同心圓由外往內：白框、深藍框、青環、黃環、近白核心；右上、左下各一小段青色閃電（白框包住）。"""
    out = Image.new('RGBA', (N, N), (0, 0, 0, 0))
    bolt = {(9, 1), (10, 0), (9, 2), (6, 13), (5, 14), (6, 12)}
    obj = set()
    for y in range(N):
        for x in range(N):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if d <= 5.6:
                obj.add((x, y))
                out.putpixel((x, y), hx('#FFFDF2') if d <= 2.2 else hx('#F2F07A') if d <= 3.3 else
                             hx('#3CD8F2') if d <= 4.5 else hx('#14407C'))
    for p in bolt:
        if p not in obj:
            obj.add(p)
            out.putpixel(p, hx('#3CD8F2'))
    for y in range(N):
        for x in range(N):
            if (x, y) not in obj and any((x + dx, y + dy) in obj for dx in (-1, 0, 1) for dy in (-1, 0, 1)
                                         if abs(dx) + abs(dy) == 1 or (x + dx, y + dy) in bolt):
                out.putpixel((x, y), WHITE)
    return out


def t_magma_comb(im, core):
    """灰紫底上的橘色蜂巢格。每個格子照 SR2 圖的位置放一個中心，每格像素歸最近的中心（Voronoi）；
    兩個中心差不多近的地方留灰紫縫，自然長成六角格。格內左上亮、右下暗紅。"""
    grey = hx('#5E5470')
    L, M, D = hx('#FFA23A'), hx('#F26A12'), hx('#B5300E')
    centers = [(2.5, 7.5), (6, 4.5), (10.5, 4.5), (5, 10), (9, 11), (12.8, 9.5), (12.5, 12.5)]
    for y in range(N):
        for x in range(N):
            if not core[y, x]:
                continue
            d = sorted((((x - cx) ** 2 + (y - cy) ** 2) ** 0.5, k) for k, (cx, cy) in enumerate(centers))
            if d[1][0] - d[0][0] < 0.9:
                im.putpixel((x, y), grey)
                continue
            cx, cy = centers[d[0][1]]
            t = (x - cx) + (y - cy)
            im.putpixel((x, y), L if t < -1.2 else D if t > 1.2 else M)
    return im


def t_wild_honey(im, core):
    """罐上的臉：淺黃圓臉、兩顆眼睛、張開的嘴（照 SR2 的笑臉）。"""
    face, dark = im.getpixel((6, 9)), hx('#5A2A12')
    for y in range(7, 13):
        for x in range(4, 11):
            if core[y, x] and sum(im.getpixel((x, y))[:3]) < sum(face[:3]) - 60:
                im.putpixel((x, y), face)
    paint(im, core, [(5, 8), (9, 8), (6, 10), (7, 10), (8, 10), (7, 11)], dark)
    paint(im, core, [(7, 11)], hx('#E0605A'))                # 舌頭
    return im


def t_sun_sap(im, core):
    """SR2 樹液右上角那顆白色反光點。"""
    paint(im, core, [(11, 3)], hx('#FFF6E0'))
    return im


TOUCH = {'sun_sap': t_sun_sap, 'royal_jelly': t_royal_jelly, 'perfect_snowflake': t_perfect_snowflake, 'lightning_mote': t_lightning_mote,
         'magma_comb': t_magma_comb, 'wild_honey': t_wild_honey}


def backup(p: Path):
    if p.exists():
        bk = BACKUP / p.relative_to(ASSETS)
        if not bk.exists():
            bk.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(p, bk)


def main():
    want = [a for a in sys.argv[1:] if not a.startswith('--')]
    src = icons()
    names = want or list(src)
    res = {}
    for n in names:
        im, core = convert(src[n], K.get(n, K['default']))
        res[n] = TOUCH[n](im, core) if n in TOUCH else im
    cols = 4
    sheet = Image.new('RGBA', (cols * 360, ((len(res) + cols - 1) // cols) * 150), (52, 54, 64, 255))
    d = ImageDraw.Draw(sheet)
    for i, (n, im) in enumerate(res.items()):
        x, y = (i % cols) * 360, (i // cols) * 150
        r = Image.open(src[n]).convert('RGBA')
        r.thumbnail((128, 128))
        sheet.alpha_composite(r, (x, y + 16))
        sheet.alpha_composite(im.resize((128, 128), Image.NEAREST), (x + 134, y + 16))
        sheet.alpha_composite(im, (x + 270, y + 16))
        sheet.alpha_composite(im.resize((32, 32), Image.NEAREST), (x + 270, y + 40))
        d.text((x + 2, y + 2), n, fill=(230, 230, 230, 255))
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(PREVIEW)
    print('preview', PREVIEW.relative_to(ROOT))
    if '--dry-run' in sys.argv:
        return
    for n, im in res.items():
        p = OUT / f'{n}.png'
        backup(p)
        im.save(p)
    print('wrote', len(res))


if __name__ == '__main__':
    main()
