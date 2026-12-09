"""第 E 批：六個物品圖示（16×16，item/generated；nullifier 改 item/handheld）。

用法：python -I docs/art_spec_v7/batch_e/paint_batch_e.py [--dry-run]
寫入前備份到 .texture_backups/2026-12-09_batch_e/；預覽 build/previews/batch_e.png（本作放大＋SR2 圖示）。
色階沿用晶粉腳本的 ramp()：亮部往黃 60°、暗部往藍紫，W 反光／L 亮／B 固有／S 暗／D 極暗／O 外框。
外框是選擇性外框：左上側的外框用 D（亮一階），右下側用 O。

設定卡（Material Brief）
- sun_sap（太陽樹液）：Starlight Strand 樹上滲出的樹脂。現實參照：琥珀、松脂——半透明、溫暖、黏稠，
  內部有小氣泡與較深的流紋，表面一道濕亮的高光。原版骨架：item/resin_clump（不規則樹脂團的剪影與暖橘色階），
  改成 SR2 圖示的單顆、往右上收尖的水滴團。
- royal_jelly（蜂王漿）：蜂巢資源點的稀有產物，SR2 圖示是矮胖玻璃罐、灰色蓋、罐身紫色、金色皇冠標。
  現實參照：玻璃果醬罐、蜂王漿（乳白半透明，這裡照 SR2 用紫色）。原版骨架：item/honey_bottle（玻璃容器的左側直條反光、
  罐頸與蓋），改成寬口矮罐。
- perfect_snowflake（完美雪花）：Powderfall 的冰晶資源，SR2 圖示是冰藍色球裡封著白色雪花。現實參照：冰珠、雪花六角晶。
  原版骨架：item/heart_of_the_sea、item/snowball（16 px 球體的輪廓階梯與左上受光），球裡畫六臂雪花。
- prisma_plort（Prisma 晶粉）：迷宮 Prisma 能量凝成的晶粉，沿用全部晶粉的等角圓角方塊樣板（paint_plorts.TEMPLATE），
  淡紫白底＋斜向彩虹光帶（粉 → 金 → 薄荷 → 青 → 紫，SR2 PrismaGadgetsGradient）＋白色星芒。和其他晶粉一樣有 3D 手持模型。
- nullifier_matrix（抵消矩陣）：Nullifier 的核心零件。現實參照：裝在金屬托架裡的寶石、羅盤（框住的核心）。
  原版骨架：item/recovery_compass（外圈金屬環＋中央發光核心）。外圈是迷宮的青銅（和 gilded_labyrinth_brick 同色），
  中間是青色八面晶體，深色刻面往紫。
- nullifier（抵消器）：拿在手上對著不穩定牆用的裝置。現實參照：音叉、望遠鏡。原版骨架：item/spyglass（45° 主軸手持裝置，
  末端一顆寶石）。淡紫灰迷宮石握柄＋青銅箍，頂端兩根青銅爪夾著抵消矩陣的青色晶體。
"""
from __future__ import annotations

import json
import math
import shutil
import subprocess
import sys
from pathlib import Path

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE.parent / 'plorts'))
from paint_plorts import TEMPLATE, KEY, ramp, H  # noqa: E402

ASSETS = ROOT / 'src/main/resources/assets/mcslime'
OUT = ASSETS / 'textures/item'
BACKUP = ROOT / '.texture_backups/2026-12-09_batch_e'
PREVIEW = ROOT / 'build/previews/batch_e.png'
SR2 = ROOT.parents[1] / 'sr2_resource/_UI_Export' if (ROOT.parents[1] / 'sr2_resource').exists() else None
CLEAR = (0, 0, 0, 0)


def grid_img(rows, pal):
    im = Image.new('RGBA', (16, 16), CLEAR)
    for y, r in enumerate(rows):
        assert len(r) == 16, (y, r, len(r))
        for x, ch in enumerate(r):
            if ch != '.':
                im.putpixel((x, y), pal[ch])
    return im


def outline(im, mat, ramps):
    """選擇性外框：透明且 4 鄰有內容的格子。顏色取鄰格材質的外框色；內容在右或下（＝左上側外框）用 D，否則 O。
    mat[y][x] 是材質名（None＝透明），ramps[材質] 是該材質的色階。"""
    px = im.load()
    add = []
    for y in range(16):
        for x in range(16):
            if mat[y][x] is not None:
                continue
            nb = [(x + dx, y + dy) for dx, dy in ((1, 0), (0, 1), (-1, 0), (0, -1))
                  if 0 <= x + dx < 16 and 0 <= y + dy < 16 and mat[y + dy][x + dx] is not None]
            if not nb:
                continue
            m = mat[nb[0][1]][nb[0][0]]
            top_left = all(n[0] >= x and n[1] >= y for n in nb)
            add.append((x, y, ramps[m]['D' if top_left else 'O']))
    for x, y, c in add:
        px[x, y] = c
    return im


# ---------------------------------------------------------------- 太陽樹液
def sun_sap():
    P = ramp(34, 84, 94)
    pal = {'O': P['O'], 'D': P['D'], 'S': P['S'], 'B': P['B'], 'L': P['L'], 'W': P['W'], '*': P['X'],
           'b': ramp(44, 60, 99)['L']}                      # 氣泡：比亮部更淡更黃
    rows = [
        "................",
        "..........OO....",
        ".........OLO....",
        "........OLBO....",
        "......OOLLBSO...",
        "....OOLWLBBBSO..",
        "...OLL**LBBBSO..",
        "..OLWLLBBBBBBSO.",
        "..OLLLBBBBSBBSO.",
        ".OLLBBBBSSBBBSO.",
        ".OLBBBBBBBBbbSO.",
        ".OLBBBBBBBBbSDO.",
        ".OBBBBBBBBBSSDO.",
        "..OSBBBBBBSSDO..",
        "...OOOOOOOOOO...",
        "................",
    ]
    im = grid_img(rows, pal)
    # 左上側外框提亮一階
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch == 'O' and x + 1 < 16 and y + 1 < 16 and r[x + 1] not in '.O' and (x == 0 or r[x - 1] == '.') \
                    and y < 9:
                im.putpixel((x, y), P['D'])
    return im


# ---------------------------------------------------------------- 蜂王漿
def royal_jelly():
    J = ramp(278, 60, 72)
    G = ramp(46, 80, 94)
    Lid = ramp(232, 10, 64)
    pal = {'O': J['O'], 'D': J['D'], 'S': J['S'], 'B': J['B'], 'L': J['L'], 'W': J['W'],
           'C': G['L'], 'c': G['B'], 'k': G['S'],
           'q': Lid['O'], 'g': Lid['L'], 'h': Lid['B'], 'i': Lid['S'],
           }
    rows = [
        "................",
        "....qqqqqqqq....",
        "...qgggghhhiq...",
        "...qghhhhhhiq...",
        "...qqqqqqqqqq...",
        "..OOWLLBBBBSOO..",
        ".OWLLBBBBBBBSSO.",
        ".OWLBBCBCBCBBSO.",
        ".OLLBBCCCCCBBSO.",
        ".OLLBBcccccBBDO.",
        ".OLBBBkkkkkBSDO.",
        ".OLBBBBBBBBSSDO.",
        ".OBBBBBBBBSSDDO.",
        "..OODDDDDDDDOO..",
        "....OOOOOOOO....",
        "................",
    ]
    im = grid_img(rows, pal)
    for (x, y) in ((1, 6), (1, 7), (1, 8), (2, 5)):
        im.putpixel((x, y), J['D'])                         # 左上側外框亮一階
    for (x, y) in ((3, 2), (3, 3), (4, 1)):
        im.putpixel((x, y), Lid['D'])
    return im


# ---------------------------------------------------------------- 完美雪花
def perfect_snowflake():
    """11 px 寬的冰球（中心在第 7 格，左右對稱），中間一朵 9×9 的六臂雪花（直臂＋四條 45° 斜臂，臂上有 V 形小枝）。"""
    I = ramp(198, 58, 92)
    F = ramp(196, 10, 99)
    mat = [[None] * 16 for _ in range(16)]
    im = Image.new('RGBA', (16, 16), CLEAR)
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7, y - 7
            r = math.hypot(dx, dy)
            if r > 5.6:
                continue
            mat[y][x] = 'ice'
            lit = -(dx + dy) / 5.6 * 0.75 + (5.6 - r) / 5.6 * 0.45      # 左上亮＋中間厚
            c = I['L'] if lit > 0.6 else I['B'] if lit > 0.0 else I['S'] if lit > -0.5 else I['D']
            im.putpixel((x, y), c)
    for p in ((4, 3), (5, 3), (3, 4), (3, 5)):
        im.putpixel(p, I['W'])                             # 左上弧形高光
    FLAKE = [
        "....#....",
        ".#.###.#.",
        "..#.#.#..",
        ".#.###.#.",
        "###.#.###",
        ".#.###.#.",
        "..#.#.#..",
        ".#.###.#.",
        "....#....",
    ]
    for j, row in enumerate(FLAKE):
        for i, ch in enumerate(row):
            if ch == '#':
                x, y = 3 + i, 3 + j
                im.putpixel((x, y), F['W'] if (x - 7) + (y - 7) <= 0 else F['L'])
    return outline(im, mat, {'ice': I})


# ---------------------------------------------------------------- Prisma 晶粉
def prisma_plort():
    P = ramp(266, 18, 97)
    g = [[CLEAR] * 16 for _ in range(16)]
    for y, row in enumerate(TEMPLATE):
        for x, ch in enumerate(row):
            if ch != '.':
                g[y][x] = P[KEY[ch]]
    bands = [330, 44, 158, 190, 262]                       # 粉、金、薄荷、青、紫
    for y, row in enumerate(TEMPLATE):
        for x, ch in enumerate(row):
            if ch not in 'BSD':                              # 頂面保持淡紫白，兩個側面才有彩虹光帶
                continue
            k = int(y - ((x - 1) if x < 8 else (14 - x)) * 0.5) - 6   # 和側面上緣平行的斜帶，只在下半部
            if not 0 <= k < len(bands):
                continue
            R = ramp(bands[k], 44, 96)
            g[y][x] = R['L'] if ch == 'B' and x < 8 else R['S'] if ch == 'S' else R['D'] if ch == 'D' else R['B']
    X = P['X']
    for p in ((10, 3), (11, 3), (6, 4), (7, 4), (7, 3)):   # 頂面反光點＋左上一小片亮面
        g[p[1]][p[0]] = X
    im = Image.new('RGBA', (16, 16), CLEAR)
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), g[y][x])
    return im


# ---------------------------------------------------------------- 抵消矩陣
CRYSTAL = ramp(186, 66, 92, dark_target=262)
BRONZE = ramp(38, 70, 86)


def crystal_at(im, mat, cx, cy, rad):
    """以 (cx, cy) 為中心、曼哈頓半徑 rad 的八面晶體：左上刻面亮、右下暗，中心一道橫的稜線。"""
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            if abs(dx) + abs(dy) > rad:
                continue
            mat[y][x] = 'cry'
            if dx <= 0 and dy <= 0:
                c = CRYSTAL['L']
            elif dx > 0 and dy <= 0:
                c = CRYSTAL['B']
            elif dx <= 0:
                c = CRYSTAL['S']
            else:
                c = CRYSTAL['D']
            im.putpixel((x, y), c)


def nullifier_matrix():
    im = Image.new('RGBA', (16, 16), CLEAR)
    mat = [[None] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - 8, y + 0.5 - 8
            r = math.hypot(dx, dy)
            if 4.2 < r <= 6.0:
                mat[y][x] = 'br'
                t = -(dx + dy) / r
                outer = r > 5.1
                c = (BRONZE['L'] if t > 0.4 else BRONZE['B'] if t > -0.4 else BRONZE['S']) if outer else \
                    (BRONZE['S'] if t > 0.4 else BRONZE['B'] if t > -0.4 else BRONZE['L'])   # 內緣反過來：環的內側面
                im.putpixel((x, y), c)
    crystal_at(im, mat, 8, 8, 4.0)
    for p in ((6, 5), (5, 6)):
        im.putpixel(p, CRYSTAL['W'])                       # 左上刻面反光
    for p in ((7, 7), (8, 8), (8, 7), (7, 8)):
        im.putpixel(p, CRYSTAL['X'])                       # 核心亮點
    for p in ((8, 3), (7, 3), (3, 7), (3, 8), (12, 7), (12, 8), (7, 12), (8, 12)):
        im.putpixel(p, BRONZE['B'])                        # 四根托爪把晶體尖端扣在環上
        mat[p[1]][p[0]] = 'br'
    return outline(im, mat, {'br': BRONZE, 'cry': CRYSTAL})


# ---------------------------------------------------------------- 抵消器
def nullifier():
    """45° 主軸（y = 15 - x）：握柄 2 px 寬（左上亮、右下暗），端點一個青銅柄頭；握柄頂端一圈 3 格青銅箍，
    再沿晶體左下的兩個刻面貼一道青銅托（像戒指托住寶石），晶體在右上。"""
    STONE = ramp(262, 14, 74)
    im = Image.new('RGBA', (16, 16), CLEAR)
    mat = [[None] * 16 for _ in range(16)]

    def put(p, c, m):
        im.putpixel(p, c)
        mat[p[1]][p[0]] = m

    for x in range(2, 7):
        put((x, 14 - x), STONE['L'], 'st')
        put((x, 15 - x), STONE['S'] if x % 2 else STONE['B'], 'st')
    put((1, 13), BRONZE['L'], 'br'); put((1, 14), BRONZE['S'], 'br'); put((2, 14), BRONZE['S'], 'br')   # 柄頭
    put((7, 7), BRONZE['L'], 'br'); put((7, 8), BRONZE['B'], 'br'); put((8, 8), BRONZE['S'], 'br')      # 箍
    put((6, 7), BRONZE['L'], 'br')
    for p, c in (((8, 6), 'L'), ((8, 7), 'B'), ((9, 7), 'S'), ((8, 5), 'L'), ((10, 7), 'S')):          # 托
        put(p, BRONZE[c], 'br')
    crystal_at(im, mat, 11.5, 4.5, 3.6)
    for p in ((10, 2), (9, 3)):
        im.putpixel(p, CRYSTAL['W'])
    im.putpixel((11, 4), CRYSTAL['X'])
    return outline(im, mat, {'st': STONE, 'br': BRONZE, 'cry': CRYSTAL})


ITEMS = {'sun_sap': sun_sap, 'royal_jelly': royal_jelly, 'perfect_snowflake': perfect_snowflake,
         'prisma_plort': prisma_plort, 'nullifier_matrix': nullifier_matrix, 'nullifier': nullifier}
SR2_ICON = {'sun_sap': '04_Icons_Craft_Resources/Textures/iconCraft/iconCraftSunSap.png',
            'royal_jelly': '04_Icons_Craft_Resources/Textures/iconCraft/iconCraftRoyalJelly.png',
            'perfect_snowflake': '04_Icons_Craft_Resources/Textures/iconCraft/iconCraftPerfectSnowflake.png'}


def backup(p: Path):
    if p.exists():
        bk = BACKUP / p.relative_to(ASSETS)
        if not bk.exists():
            bk.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(p, bk)


def preview(t):
    sheet = Image.new('RGBA', (len(t) * 276, 186), (40, 40, 48, 255))
    d = ImageDraw.Draw(sheet)
    for i, (n, im) in enumerate(t.items()):
        x = i * 276
        d.text((x + 4, 2), n, fill=(230, 230, 230, 255))
        old = BACKUP / 'textures/item' / f'{n}.png'
        old = old if old.exists() else OUT / f'{n}.png'
        sheet.alpha_composite(Image.open(old).convert('RGBA').resize((64, 64), Image.NEAREST), (x + 4, 18))
        sheet.alpha_composite(im.resize((128, 128), Image.NEAREST), (x + 72, 18))
        sheet.alpha_composite(im, (x + 4, 90))                 # 1× 原尺寸
        if SR2 and n in SR2_ICON and (SR2 / SR2_ICON[n]).exists():
            r = Image.open(SR2 / SR2_ICON[n]).convert('RGBA')
            r.thumbnail((64, 64))
            sheet.alpha_composite(r, (x + 4, 112))
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(PREVIEW)
    print('preview', PREVIEW.relative_to(ROOT))


def main():
    t = {n: f() for n, f in ITEMS.items()}
    preview(t)
    if '--dry-run' in sys.argv:
        return
    for n, im in t.items():
        p = OUT / f'{n}.png'
        backup(p)
        im.save(p)
    p = ASSETS / 'models/item/nullifier.json'          # 手持裝置：照原版工具的握法
    backup(p)
    p.write_text(json.dumps({'parent': 'minecraft:item/handheld',
                             'textures': {'layer0': 'mcslime:item/nullifier'}}, indent=2) + '\n', encoding='utf-8')
    print('wrote', len(t), 'textures')


if __name__ == '__main__':
    main()
