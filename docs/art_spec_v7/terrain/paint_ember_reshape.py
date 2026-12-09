"""Ember Valley reshape (spec 三.2, SR2 art language): textures for the blocks that replace the last vanilla blocks on
the island, and the Ember grass sides.

材質設定卡（Material Brief）
- ember_grass_side／ember_teal_grass_side（重畫）：熔岩谷琥珀草與北側青綠草方塊的側面。原本草皮只蓋上 3~4 列，1 格台階
  一圈圈露出棕土帶，緩坡變成直切等高線（違反規格）。改成草皮沿側面垂下 9~14 列、下緣參差滴垂（相鄰 2~3 欄共用長度），
  每往下 5 列暗一階、最下列次暗緩衝，只在底部露出 ember_soil。顆粒取自各自的 _top 貼圖，頂面側面接得上。
  現實參照：被草根抓住、從土坡邊緣垂下的草皮。原版基準：grass_block_side（只借「上亮下暗、下緣參差」）。
- ev_magma_crack：西側火山高地裂開的熔岩板（取代原版 magma_block）。物理：冷卻的黑灰火山岩殼，裂縫裡透出熔岩。
  底材沿用 ember_ash_rock 的色階壓暗一階，上面是環面無縫的 Voronoi 裂縫網（半封閉、不是直線），裂縫外緣 1 px 暗紅
  緩衝、內層橘、核心淡金（80/20：80% 低飽和岩殼 + 20% 高飽和發光）。現實參照：夏威夷繩狀熔岩的裂縫。
  原版基準：block/magma（只借裂縫密度）。
- ev_charwood_log（側／頂）：火山高地焦黑扭曲樹的樹幹（取代 dark_oak_log）。物理：燒焦的硬木，表皮碳化龜裂成方塊狀
  鱗片，縫裡帶一點暗紅餘燼色。側面借 dark_oak_log 的縱向紋理骨架重映射到焦紅灰色階；頂面借 dark_oak_log_top 年輪。
  現實參照：森林大火後的焦木（alligator char）。
- ev_amber_log（側／頂）：琥珀柏樹的樹幹（取代 acacia_log）。物理：暖琥珀褐、縱向纖維樹皮。借 acacia_log 骨架。
  現實參照：義大利柏樹（Cupressus sempervirens）的樹皮。
- ev_palm_log（側／頂）：北側瀑布峽谷的棕櫚樹幹（取代 jungle_log）。物理：一圈圈葉痕環節的纖維樹幹，每 4 px 一節、
  相鄰欄錯開 1 px，上緣亮下緣暗。現實參照：椰子樹幹的葉痕環。
- ev_amber_glow：大洞穴與瀑布密室頂上的琥珀發光岩（取代 shroomlight）。借 shroomlight 的團塊骨架重映射到琥珀色階。
  現實參照：琥珀與發光真菌團。
- ev_ochre_poppy：東側溪谷的赭黃罌粟（取代 orange_tulip）。杯狀四瓣赭黃花、深褐花心、橄欖綠莖葉。
  現實參照：加州罌粟（Eschscholzia californica）。原版基準：block/poppy（只借花頭高度與莖長）。
- ev_sun_daisy：東側溪谷的烈陽雛菊（取代 dandelion）。一圈金黃花瓣、橘色花心。現實參照：金盞菊／黃色雛菊。
  原版基準：block/oxeye_daisy。
- ev_amber_tuft：琥珀乾草叢（取代 short_dry_grass 與 dead_bush）。6 片從中心扇開、彎向兩側的琥珀草葉。
  現實參照：秋天的芒草叢。原版基準：block/short_dry_grass。
- ev_palm_leaves：北側瀑布峽谷的翠綠棕櫚葉（新方塊，取代借用的水果樹葉）。物理：羽狀複葉，細長小葉排成斜向條紋，
  葉間透空。借 jungle_leaves 的透空骨架（只取不透明像素重排色階），色階翠綠、亮部往黃綠、暗部往青。
  現實參照：椰子樹的羽狀葉。原版基準：block/jungle_leaves。
- ev_teal_bell：北側青綠草上的垂鈴花（取代 blue_orchid）。兩朵下垂青綠鈴鐺花。現實參照：風鈴草。

寫入前若檔案已存在先備份到 .texture_backups/2026-12-09_ember_reshape/。預覽：build/previews/ember_reshape.png。
加 --dry 只出預覽。
"""
from __future__ import annotations

import importlib.util
import math
import shutil
import sys
from pathlib import Path

from PIL import Image

_spec = importlib.util.spec_from_file_location('rf', Path(__file__).with_name('paint_route_a_rf.py'))
rf = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(rf)

OUT = rf.OUT
BACKUP = Path('.texture_backups/2026-12-09_ember_reshape')
DRY = '--dry' in sys.argv


def hx(h: str):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def mod(name: str) -> Image.Image:
    p = OUT / f'{name}.png'
    if (BACKUP / p.name).exists():          # repaint from the original, not from our own output
        p = BACKUP / p.name
    return Image.open(p).convert('RGBA')


# ---------------------------------------------------------------- grass sides

def grass_side(top: Image.Image, soil: Image.Image) -> Image.Image:
    vals = sorted({top.getpixel((x, y))[:3] for y in range(16) for x in range(16)}, key=rf.lum)
    runs = [(3, 11), (2, 9), (3, 12), (2, 10), (2, 13), (2, 10), (2, 11)]
    length = []
    for w, L in runs:
        length += [L] * w
    length[4], length[11] = 14, 14
    out = soil.copy()
    for x in range(16):
        L = length[x]
        for y in range(L):
            c = top.getpixel((x, y))[:3]
            i = vals.index(c)
            i = max(0, i - y // 5)
            if y == L - 1:
                i = max(0, min(i, 1))
            out.putpixel((x, y), vals[i] + (255,))
    return out


# ---------------------------------------------------------------- magma crack

def torus_voronoi(points, x, y):
    ds = []
    for (px, py) in points:
        dx = min(abs(x - px), 16 - abs(x - px))
        dy = min(abs(y - py), 16 - abs(y - py))
        ds.append(math.hypot(dx, dy))
    ds.sort()
    return ds[1] - ds[0]


def magma_crack() -> Image.Image:
    rock = mod('ember_ash_rock')
    vals = sorted({rock.getpixel((x, y))[:3] for y in range(16) for x in range(16)}, key=rf.lum)
    dark = [tuple(int(c * 0.78) for c in v) for v in vals]
    out = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            out.putpixel((x, y), dark[vals.index(rock.getpixel((x, y))[:3])] + (255,))
    pts = [(3.0, 3.5), (11.5, 2.0), (6.5, 11.0), (14.0, 11.5)]
    glow = [hx('#7a1e14'), hx('#c4441c'), hx('#f08a2a'), hx('#ffcf6a')]
    for y in range(16):
        for x in range(16):
            e = torus_voronoi(pts, x + 0.5, y + 0.5)
            if (x // 4 + (y // 4) * 3) % 5 == 2:
                e += 1.0     # a few crack segments stay closed: a half-open network, not a honeycomb
            if e < 0.28:
                out.putpixel((x, y), glow[3] + (255,))
            elif e < 0.6:
                out.putpixel((x, y), glow[2] + (255,))
            elif e < 0.95:
                out.putpixel((x, y), glow[1] + (255,))
            elif e < 1.3:
                out.putpixel((x, y), glow[0] + (255,))
    return out


# ---------------------------------------------------------------- logs

def log_pair(skeleton: str, base: str, v_lo: float, v_hi: float, roll, top_base: str, top_lo: float, top_hi: float, **kw):
    side, _ = rf.surface(skeleton, base, v_lo, v_hi, roll, n=6, **kw)
    top, _ = rf.surface(skeleton + '_top', top_base, top_lo, top_hi, (0, 0), n=6, **kw)
    return side, top


def char_embers(side: Image.Image) -> Image.Image:
    """A few dark-ember pixels in the char cracks (the darkest step), in short vertical runs."""
    out = side.copy()
    lums = sorted({rf.lum(out.getpixel((x, y))) for y in range(16) for x in range(16)})
    darkest = lums[0]
    for (x, y) in [(3, 2), (3, 3), (11, 6), (11, 7), (6, 11), (14, 13), (14, 14), (8, 1)]:
        if rf.lum(out.getpixel((x, y))) <= lums[min(1, len(lums) - 1)]:
            out.putpixel((x, y), hx('#7c2a1e') + (255,))
    return out


def palm_side() -> Image.Image:
    pal = rf.ramp('#a98658', 5, 0.36, 0.74, warm=12.0, cold=18.0, cold_target=20.0)
    out = Image.new('RGBA', (16, 16))
    for x in range(16):
        off = (x // 3) % 2      # columns of 3 share their ring height, neighbours offset by a row
        for y in range(16):
            k = (y + off) % 4    # 0: lit upper lip of a ring, 3: shadowed lower edge
            i = [4, 3, 2, 0][k]
            if k == 2 and (x * 7 + y) % 5 == 0:
                i = 1
            out.putpixel((x, y), pal[i] + (255,))
    return out


def palm_top() -> Image.Image:
    pal = rf.ramp('#a98658', 5, 0.36, 0.74, warm=12.0, cold=18.0, cold_target=20.0)
    out = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 7.5)
            i = 0 if r > 7.1 else 1 if r > 6.0 else (3 if int(r) % 2 == 0 else 2)
            if r < 1.5:
                i = 4
            out.putpixel((x, y), pal[i] + (255,))
    return out


# ---------------------------------------------------------------- plants (cross models)

def blank():
    return Image.new('RGBA', (16, 16), (0, 0, 0, 0))


STEM = [hx('#4f5a24'), hx('#6f7a32'), hx('#8f9a44')]


def stem(im, x, y0, y1, lean=0):
    for y in range(y0, y1):
        xx = x + (lean if y < (y0 + y1) // 2 else 0)
        im.putpixel((xx, y), STEM[1] + (255,))
        if y % 4 == 0:
            im.putpixel((xx + 1, y), STEM[0] + (255,))


def leaf(im, x, y, d):
    for k in range(3):
        im.putpixel((x + d * k, y - (k // 2)), (STEM[2] if k == 1 else STEM[1]) + (255,))


def ochre_poppy() -> Image.Image:
    im = blank()
    stem(im, 7, 7, 16)
    leaf(im, 8, 12, 1)
    leaf(im, 6, 14, -1)
    pet = rf.ramp('#d98a2b', 5, 0.52, 0.96, warm=14.0, cold=16.0, cold_target=10.0)
    cup = {2: (5, 10), 3: (4, 11), 4: (4, 11), 5: (5, 10), 6: (6, 9)}
    for y, (a, b) in cup.items():
        for x in range(a, b + 1):
            edge = x in (a, b)
            i = 4 if (x < 8 and y <= 3) else 3 if y <= 4 else 2 if not edge else 1
            if y == 6 or (edge and x >= 8):
                i = 0 if edge else 1
            im.putpixel((x, y), pet[i] + (255,))
    for (x, y) in ((7, 4), (8, 4)):
        im.putpixel((x, y), hx('#5a2a1a') + (255,))
    im.putpixel((7, 3), hx('#7a3a20') + (255,))
    return im


def sun_daisy() -> Image.Image:
    im = blank()
    stem(im, 8, 8, 16)
    leaf(im, 9, 13, 1)
    leaf(im, 7, 11, -1)
    pet = rf.ramp('#f2c230', 5, 0.62, 0.98, warm=10.0, cold=14.0, cold_target=30.0)
    cx, cy = 7.5, 4.5
    for y in range(0, 9):
        for x in range(3, 13):
            r = math.hypot(x + 0.5 - cx - 0.5, y + 0.5 - cy - 0.5)
            a = math.atan2(y - cy, x - cx)
            petal = 0.5 + 0.5 * math.cos(a * 8)
            if r < 1.6:
                im.putpixel((x, y), (hx('#e07a1f') if (x + y) % 3 else hx('#b85a18')) + (255,))
            elif r < 3.0 + 1.1 * petal:
                i = 4 if (y < cy and x < cx + 1) else 3 if petal > 0.5 else 2
                if r > 3.0 + 1.1 * petal - 0.9:
                    i = max(1, i - 1)
                im.putpixel((x, y), pet[i] + (255,))
    return im


def amber_tuft() -> Image.Image:
    im = blank()
    pal = rf.ramp('#d9a14a', 5, 0.42, 0.9, warm=12.0, cold=18.0, cold_target=15.0)
    blades = [(-5, 6), (-3, 3), (-1, 1), (1, 2), (3, 4), (5, 7)]   # (tip dx, tip y)
    for k, (dx, ty) in enumerate(blades):
        for y in range(ty, 16):
            t = (16 - y) / (16 - ty)
            x = int(round(7.5 + dx * t * t))
            i = 4 if t > 0.75 else 3 if t > 0.45 else 2 if t > 0.2 else 1
            if k % 2:
                i = max(0, i - 1)
            im.putpixel((max(0, min(15, x)), y), pal[i] + (255,))
    return im


def teal_bell() -> Image.Image:
    im = blank()
    stem(im, 7, 3, 16)
    leaf(im, 8, 13, 1)
    pal = rf.ramp('#3fc7b5', 5, 0.42, 0.92, warm=8.0, cold=16.0, cold_target=220.0)
    # an arching stalk from the stem top, two bells hanging from it
    for (x, y) in ((8, 3), (9, 2), (10, 2), (11, 3), (6, 4), (5, 4), (4, 5)):
        im.putpixel((x, y), STEM[2] + (255,))
    for (bx, by) in ((11, 4), (4, 6)):
        rows = [(0, 1, 4), (1, 0, 3), (2, -1, 2), (3, -1, 0)]
        for dy, a, i in rows:
            for x in range(bx - 1 + (a if a > 0 else 0) - (0 if a >= 0 else 1), bx + 2 - (1 if a > 0 else 0) + (1 if a < 0 else 0)):
                if 0 <= x < 16:
                    im.putpixel((x, by + dy), pal[i if x <= bx else max(0, i - 1)] + (255,))
    return im


def palm_leaves() -> Image.Image:
    pal = rf.ramp('#3f9a4a', 6, 0.3, 0.82, warm=9.0, cold=26.0, cold_target=200.0)
    return rf.remap(rf.transform(rf.vanilla('jungle_leaves'), True, 3, 5), pal)


def build() -> dict[str, Image.Image]:
    out = {}
    out['ember_grass_side'] = grass_side(mod('ember_grass_top'), mod('ember_soil'))
    out['ember_teal_grass_side'] = grass_side(mod('ember_teal_grass_top'), mod('ember_soil'))
    out['ev_magma_crack'] = magma_crack()
    side, top = log_pair('dark_oak_log', '#5c4444', 0.16, 0.42, (5, 0), '#6a4a42', 0.2, 0.5, warm=8.0, cold=18.0, cold_target=330.0)
    out['ev_charwood_log'], out['ev_charwood_log_top'] = char_embers(side), top
    out['ev_amber_log'], out['ev_amber_log_top'] = log_pair('acacia_log', '#9a6436', 0.3, 0.66, (3, 0), '#c48a4a', 0.4, 0.8,
                                                            warm=12.0, cold=18.0, cold_target=15.0)
    out['ev_palm_log'], out['ev_palm_log_top'] = palm_side(), palm_top()
    out['ev_amber_glow'], _ = rf.surface('shroomlight', '#f0a63c', 0.62, 0.98, (3, 5), n=6, warm=12.0, cold=14.0, cold_target=10.0)
    out['ev_ochre_poppy'] = ochre_poppy()
    out['ev_sun_daisy'] = sun_daisy()
    out['ev_amber_tuft'] = amber_tuft()
    out['ev_teal_bell'] = teal_bell()
    out['ev_palm_leaves'] = palm_leaves()
    return out


def main():
    imgs = build()
    sheet = Image.new('RGBA', (len(imgs) * 52, 52), (40, 40, 48, 255))
    for i, (n, im) in enumerate(imgs.items()):
        tile = Image.new('RGBA', (48, 48))
        for ty in range(3):
            for tx in range(3):
                tile.paste(im, (tx * 16, ty * 16))
        sheet.alpha_composite(tile, (i * 52 + 2, 2))
        if DRY:
            continue
        dst = OUT / f'{n}.png'
        if dst.exists() and not (BACKUP / dst.name).exists():
            BACKUP.mkdir(parents=True, exist_ok=True)
            shutil.copy2(dst, BACKUP / dst.name)
        im.save(dst)
        print('wrote', dst)
    Path('build/previews').mkdir(parents=True, exist_ok=True)
    sheet.resize((sheet.width * 4, sheet.height * 4), Image.NEAREST).save('build/previews/ember_reshape.png')
    print('preview build/previews/ember_reshape.png')


if __name__ == '__main__':
    main()
