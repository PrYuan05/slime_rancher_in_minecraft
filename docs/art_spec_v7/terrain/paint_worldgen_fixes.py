"""Island-own blocks for terrain spots that borrowed another island's block (worldgen_block_audit.md, part 1).

材質設定卡（Material Brief）
每張都用「工法 C」：借一張結構已定稿的貼圖（明度排名），換成這座島自己的色階（暗部往冷、亮部往暖）。
- ss_pink_tuft／ss_blue_tuft：星光海濱粉紅側／藍側草毯上的草叢（SR2：洋紅、粉紅、紫色的高草）。借 rainbow_short_grass
  的灰階草葉結構；現實參照：粉黛亂子草（Muhlenbergia capillaris）、藍羊茅。
- ss_dune_tuft：星光北端金沙上的金色草叢。借 ev_amber_tuft 的扇形草葉；現實參照：海岸濱麥。
- pb_spire_leaves：粉雪崖尖塔樹的霜青針葉（原本借熔岩谷的金橘柏葉）。借 rf_cypress_leaves 的細密鱗片；現實參照：覆霜的藍雲杉。
- pb_frost_shrub：粉雪崖溫泉綠洲的灌木（原本借熔岩谷的暗紅灌木）。借 ember_red_shrub 的團塊；現實參照：雪地裡的藍紫杜鵑叢。
- pb_frost_flower：綠洲的冰晶花（原本借熔岩谷的尖刺花）。ember_spike_flower 的花形，暖色花瓣轉成冰藍白，莖葉不變。
- rf_bonsai_log：彩虹原野盆景巨樹的樹幹（原本借粉雪崖果樹原木）。借 polaricherry_log 的樹皮；現實參照：櫻樹的玫瑰褐樹皮。
- rf_cypress_log：彩虹原野柏樹的樹幹（原本借 Cuberry 果樹原木）。借 cuberry_log；現實參照：義大利柏樹的灰褐纖維樹皮。
- ss_golden_sand：星光北端的金沙（原本借彩虹原野的米黃沙）。借 sr2_sand；窄明度跨度。
- ss_sandstone：星光北端的平滑金砂岩（原本借 sr2_sandstone）。借 sr2_sandstone 三面。
- ss_sandstone_amber／ss_sandstone_rose：星光北端砂岩的金、玫瑰兩色岩帶（原本借熔岩谷 ember_clay_yellow／_red）。
- ss_cave_rock：星光海蝕洞的暗岩（原本借彩虹原野 sr2_soft_rock_dark）。暮色藍紫。
- ruby_grass_block_side（重畫）：草皮原本只蓋最上面一列，一格台階像直切的等高線；改成垂下 9~14 列、下緣參差。
  用 paint_ember_reshape.grass_side（熔岩谷草側面的做法）。

寫入前先備份到 .texture_backups/2026-12-09_worldgen_fixes/。預覽：build/previews/worldgen_fixes.png。加 --dry 只出預覽。
"""
from __future__ import annotations

import colorsys
import importlib.util
import shutil
import sys
from pathlib import Path

from PIL import Image

HERE = Path(__file__).parent


def _load(name):
    spec = importlib.util.spec_from_file_location(name, HERE / f'{name}.py')
    m = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(m)
    return m


rf = _load('paint_route_a_rf')
ember = _load('paint_ember_reshape')
OUT = rf.OUT
BACKUP = Path('.texture_backups/2026-12-09_worldgen_fixes')
DRY = '--dry' in sys.argv


def src(name: str) -> Image.Image:
    return Image.open(OUT / f'{name}.png').convert('RGBA')


def lum(p):
    return 0.2126 * p[0] + 0.7152 * p[1] + 0.0722 * p[2]


def rank_recolor(im: Image.Image, ramp: list[str]) -> Image.Image:
    """Keep the source's value structure (rank of each pixel's luminance), paint it with the ramp (dark -> light)."""
    cols = [tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) for h in ramp]
    px = list(im.getdata())
    vals = sorted({round(lum(p), 1) for p in px if p[3] > 0})
    out = []
    for p in px:
        if p[3] == 0:
            out.append(p)
            continue
        r = vals.index(round(lum(p), 1)) / max(1, len(vals) - 1)
        out.append(cols[min(len(cols) - 1, int(r * len(cols)))] + (p[3],))
    res = Image.new('RGBA', im.size)
    res.putdata(out)
    return res


def frost_petals(im: Image.Image) -> Image.Image:
    """Warm petals (red / orange / yellow) turn ice blue-white; the green stem and leaves stay."""
    res = im.copy()
    px = res.load()
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            if s > 0.25 and (h < 0.17 or h > 0.92):
                nr, ng, nb = colorsys.hsv_to_rgb(0.54, s * 0.55, min(1.0, v * 0.9 + 0.12))
                px[x, y] = (int(nr * 255), int(ng * 255), int(nb * 255), a)
    return res


PINK_TUFT = ['#6e2a63', '#9c3a80', '#c9559c', '#e27fb8', '#f3aed3']
BLUE_TUFT = ['#2a3f86', '#3a5fb5', '#4f86d6', '#78b0ea', '#a9d6f6']
DUNE_TUFT = ['#7a5426', '#a8762f', '#cf9e42', '#e8c266', '#f6df98']
SPIRE = ['#1e4a55', '#2d6b74', '#3f8d92', '#6db6b2', '#a9dcd2']
SHRUB = ['#3b3a6e', '#55559a', '#7474bd', '#9c9fd8', '#c7cdef']
BONSAI = ['#4a2630', '#6b3a42', '#8a5056', '#a8686b', '#c38a86']
CYPRESS = ['#3a2c26', '#54403a', '#6e554c', '#8a6d60', '#a88a7a']
GOLD_SAND = ['#c49a52', '#d6ae62', '#e4c277', '#efd48e', '#f7e3aa']
SANDSTONE = ['#c7a066', '#d6b277', '#e2c48a', '#ecd49f', '#f5e3b8']
AMBER = ['#8d5a2c', '#b07535', '#cc9443', '#e0b25c', '#efcd80']
ROSE = ['#7c3b4e', '#9c4f62', '#bb687a', '#d48b98', '#e8b0b8']
CAVE = ['#2f2a45', '#403959', '#524a6d', '#665d82', '#7b7298']


def build() -> dict[str, Image.Image]:
    o = {}
    o['ss_pink_tuft'] = rank_recolor(src('rainbow_short_grass'), PINK_TUFT)
    o['ss_blue_tuft'] = rank_recolor(src('rainbow_short_grass'), BLUE_TUFT)
    o['ss_dune_tuft'] = rank_recolor(src('ev_amber_tuft'), DUNE_TUFT)
    o['pb_spire_leaves'] = rank_recolor(src('rf_cypress_leaves'), SPIRE)
    o['pb_frost_shrub'] = rank_recolor(src('ember_red_shrub'), SHRUB)
    o['pb_frost_flower'] = frost_petals(src('ember_spike_flower'))
    o['rf_bonsai_log'] = rank_recolor(src('polaricherry_log'), BONSAI)
    o['rf_bonsai_log_top'] = rank_recolor(src('polaricherry_log_top'), BONSAI)
    o['rf_cypress_log'] = rank_recolor(src('cuberry_log'), CYPRESS)
    o['rf_cypress_log_top'] = rank_recolor(src('cuberry_log_top'), CYPRESS)
    o['ss_golden_sand'] = rank_recolor(src('sr2_sand'), GOLD_SAND)
    o['ss_sandstone'] = rank_recolor(src('sr2_sandstone'), SANDSTONE)
    o['ss_sandstone_top'] = rank_recolor(src('sr2_sandstone_top'), SANDSTONE)
    o['ss_sandstone_bottom'] = rank_recolor(src('sr2_sandstone_bottom'), SANDSTONE)
    o['ss_sandstone_amber'] = rank_recolor(src('ember_clay_yellow'), AMBER)
    o['ss_sandstone_amber_top'] = rank_recolor(src('ember_clay_yellow_top'), AMBER)
    o['ss_sandstone_rose'] = rank_recolor(src('ember_clay_red'), ROSE)
    o['ss_sandstone_rose_top'] = rank_recolor(src('ember_clay_red_top'), ROSE)
    o['ss_cave_rock'] = rank_recolor(src('sr2_soft_rock_dark'), CAVE)
    o['ruby_grass_block_side'] = ember.grass_side(src('ruby_grass_block_top'), src('sr2_soil'))
    return o


def main():
    imgs = build()
    sheet = Image.new('RGBA', (len(imgs) * 52, 52), (90, 140, 90, 255))
    for i, (n, im) in enumerate(imgs.items()):
        tile = Image.new('RGBA', (48, 48))
        for ty in range(3):
            for tx in range(3):
                tile.paste(im.crop((0, 0, 16, 16)), (tx * 16, ty * 16))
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
    sheet.resize((sheet.width * 3, sheet.height * 3), Image.NEAREST).save('build/previews/worldgen_fixes.png')
    print('preview build/previews/worldgen_fixes.png')


if __name__ == '__main__':
    main()
