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

三組（--set，預設 craft）：
- craft：21 張資源（iconCraft*）→ textures/item/<名稱>.png
- slimes：26 種史萊姆（iconSlime*）→ textures/item/<種類>_slime_spawn_egg.png（圖鑑的史萊姆分頁用生怪蛋圖示）。
  SR2 沒有的 mosaic、quantum、rad 不動。
- pedia：圖鑑裡原本借別的東西當圖示的條目（radiant 用原版下界之星、gordo／largo 借生怪蛋、區域與天氣借資源）
  → textures/gui/icons/pedia_<名稱>.png。gui 圖示一律當 32×32 讀，所以 16 px 轉完再放大 2 倍（像素大小和物品一樣）。

用法：python -I docs/art_spec_v7/batch_e/sr2_icons.py [--set craft|slimes|pedia] [名稱 ...] [--dry-run]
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
PREVIEW = ROOT / 'build/previews/sr2_icons_{}.png'
UI = next(p for p in (ROOT, *ROOT.parents) if (p / 'sr2_resource').exists()) / 'sr2_resource/_UI_Export'
SR2 = UI / '04_Icons_Craft_Resources/Textures/iconCraft'
N = 16
WHITE = (244, 242, 248, 255)
EYES = {'birds'}   # 這幾組把原圖的小黑點（眼睛）找回來
K = {'default': 7, 'radiant_ore': 9, 'dream_bubble': 6, 'lightning_mote': 6}


def snake(s):
    return re.sub(r'(?<!^)(?=[A-Z])', '_', s).lower().replace('jelly_stone', 'jellystone')


PEDIA = {   # 圖鑑條目 → SR2 圖示
    'radiant': '01_Icons_Slimes_Gordos/Textures/IconSlimes/iconRadiantPedia.png',
    'gordo': '01_Icons_Slimes_Gordos/Textures/IconGordos/iconGordoPedia.png',
    'largo': '11_Icons_Misc/Textures/IconMisc/iconLargoPedia.png',
    'rainbow_fields': '10_World_Map_Weather/Textures/iconsWorld/iconZoneFields.png',
    'starlight_strand': '10_World_Map_Weather/Textures/iconsWorld/iconZoneStrand.png',
    'ember_valley': '10_World_Map_Weather/Textures/iconsWorld/iconZoneGorge.png',
    'powderfall_bluffs': '10_World_Map_Weather/Texture2D_sprites/iconZonePowderfall.png',
    'rainbow_island': '10_World_Map_Weather/Textures/iconsWorld/iconZoneConservatory.png',
    'weather': '10_World_Map_Weather/Texture2D_sprites/iconPediaHomeWeather.png',
}


# 圖鑑裡原本是 SR2 圖直接縮小（顏色 30～150 種）的物品圖示 → 改成同一套像素畫法。
# 本來就是手畫的（胡蘿蔔、防風草、灰燼、能量電池、拼圖方塊、迪斯可球）和 SR2 沒有的 SR1 食物不動。
FOOD_MAP = {'iconFruitCuberry': 'cuberry', 'iconFruitMango': 'mint_mango', 'iconFruitPear': 'prickle_pear',
            'iconFruitPogo': 'pogofruit', 'iconFruitPolaricherry': 'polaricherry',
            'iconFruitPommegranite': 'pomegranite', 'iconVeggieBeet': 'heart_beet', 'iconVeggieGinger': 'gilded_ginger',
            'iconVeggieLettuce': 'water_lettuce', 'iconVeggieOnion': 'odd_onion', 'iconVeggieTater': 'turbo_tater'}
TOY_MAP = {f'iconToy{k}': v for k, v in {
    'BeachBall': 'beach_ball', 'BigRock': 'big_rock', 'Bomb': 'bomb_ball', 'BouncyBall': 'bouncy_ball',
    'BuzzyBee': 'buzzy_bee', 'CharcoalBrick': 'charcoal_brick', 'CrystalBall': 'crystal_ball', 'GlowWorm': 'glow_worm',
    'GyroTop': 'gyro_top', 'HappyPlushBreadLoaf': 'happy_plush_bread_loaf', 'Moon': 'full_moon',
    'NightLight': 'night_light', 'PufferFish': 'pufferfish', 'RocketShip': 'rocket_ship', 'RubberDucky': 'rubber_ducky',
    'SolMate': 'sol_mate', 'Spinner': 'spinner_toy', 'StegoBuddy': 'stego_buddy', 'StuffedChicken': 'stuffed_chicken',
    'StuffedSheep': 'stuffed_sheep', 'TrashCan': 'trash_can', 'YarnBall': 'yarn_ball'}.items()}
BIRD_MAP = {f'iconBird{k}': f'{v}_spawn_egg' for k, v in {
    'Chick': 'chickadoo', 'Hen': 'hen_hen', 'Rooster': 'roostro', 'HenElder': 'elder_hen',
    'RoosterElder': 'elder_roostro', 'ChickBriar': 'briar_chick', 'HenBriar': 'briar_hen',
    'ChickCandied': 'candied_chick', 'HenCandied': 'candied_hen', 'ChickPainted': 'painted_chick',
    'HenPainted': 'painted_hen', 'ChickSea': 'sea_chick', 'HenSea': 'sea_hen', 'ChickStony': 'stony_chick',
    'HenStony': 'stony_hen', 'ChickThunder': 'thunder_chick', 'HenThunder': 'thundercluck'}.items()}


def icons(which='craft'):
    """名稱 → (SR2 圖, 輸出檔, 放大倍數)。"""
    if which == 'slimes':
        d = UI / '01_Icons_Slimes_Gordos/Textures/IconSlimes'
        return {f'slime_{p.stem[9:].lower()}': (p, OUT / f'{p.stem[9:].lower()}_slime_spawn_egg.png', 1)
                for p in sorted(d.glob('iconSlime*.png'))}
    if which in ('food', 'toys', 'birds'):
        sub = {'food': '03_Icons_Food', 'toys': '08_Icons_Toys', 'birds': '03_Icons_Food'}[which]
        m = {'food': FOOD_MAP, 'toys': TOY_MAP, 'birds': BIRD_MAP}[which]
        files = {p.stem: p for p in (UI / sub).rglob('icon*.png')}
        files.update({p.stem: p for p in SR2.glob('iconBird*.png') if p.stem not in files})   # 糖果雞仔在 iconCraft
        return {f'{which}_{ours}': (files[sr2], OUT / f'{ours}.png', 1) for sr2, ours in m.items()}
    if which == 'pedia':
        return {f'pedia_{k}': (UI / v, ASSETS / f'textures/gui/icons/pedia_{k}.png', 2) for k, v in PEDIA.items()}
    return {snake(p.stem[9:]): (p, OUT / f'{snake(p.stem[9:])}.png', 1)
            for p in sorted(SR2.glob('iconCraft*.png')) if 'Chick' not in p.stem}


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


def convert(path, k, eyes=False):
    """eyes：把原圖裡又暗又小的圓點（眼睛）畫回 1 px。"""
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
    dots = []
    if eyes:
        # 眼睛：本體裡又暗又小的圓點（雞的眼睛在 16 px 會被多數決吃掉）。每個點畫回 1 px，用原圖那塊的平均色。
        lumv = rgb @ np.array([0.299, 0.587, 0.114])
        flab, nf = ndimage.label(body & (lumv < 70))
        for f in range(1, nf + 1):
            m = flab == f
            area = int(m.sum())
            if 0.0004 * side * side <= area <= 0.015 * side * side:
                fy, fx = np.nonzero(m)
                col = tuple(int(v) for v in rgb[m].mean(axis=0)) + (255,)
                dots.append((int((fx.mean() - ox) / s), int((fy.mean() - oy) / s), col))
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
    for i, j, col in dots:   # 眼睛常貼在頭的邊上，落在深框也畫（白框不畫）
        if 0 <= i < N and 0 <= j < N and sil[j, i] and not outer[j, i]:
            im.putpixel((i, j), col)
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


def voronoi(im, core, centers, gap, shade, gap_w=0.9):
    """每格歸最近的中心，兩個中心差不多近的地方畫 gap 色（縫），格內依相對中心的位置取 shade(t)，t = dx + dy。"""
    for y in range(N):
        for x in range(N):
            if not core[y, x]:
                continue
            d = sorted((((x - cx) ** 2 + (y - cy) ** 2) ** 0.5, k) for k, (cx, cy) in enumerate(centers))
            if len(d) > 1 and d[1][0] - d[0][0] < gap_w:
                im.putpixel((x, y), gap)
                continue
            cx, cy = centers[d[0][1]]
            im.putpixel((x, y), shade((x - cx) + (y - cy)))


def t_tin_petal(im, core):
    """SR2 錫花瓣是四片圓瓣（上中、右上、左、右下）從中心長出來，瓣與瓣之間是深色縫（花莖）。"""
    L, M, D = hx('#AEBAD2'), hx('#8C9AB6'), hx('#6C7A98')
    voronoi(im, core, [(7, 5), (11.5, 5), (3.5, 8.5), (10, 10)], hx('#3C4462'),
            lambda t: L if t < -1.5 else D if t > 1.5 else M, gap_w=0.8)
    paint(im, core, [(6, 4), (11, 4), (3, 8), (9, 9)], hx('#F2F4FA'))   # 每片左上的反光點
    return im


TONGUE = hx('#E8687E')

# 整張手畫（自動轉不好的：棉花兔高高的兩隻耳朵在 16 px 會黏成一塊）。W 白框、D 深框，其餘照各自的色表。
FULL = {
    'slime_cotton': ([
        '....WWW..WWW....',
        '...WDDDWWDDDW...',
        '...WDPDWWDPDW...',
        '...WDPDWWDPDW...',
        '...WDPDWWDPDW...',
        '..WWDMDWWDMDWW..',
        '..WDDMMDDMMDDW..',
        '.WDLLMMMMMMMMDW.',
        'WDLLMMMMMMMMMMDW',
        'WDLMMEMMMMEMMMDW',
        'WDMMMEMDDMEMMSDW',
        'WDMMMMDTTDMMMSDW',
        'WDSMMMMDDMMMMSDW',
        '.WDSSMMMMMMSSDW.',
        '..WDDDDDDDDDDW..',
        '...WWWWWWWWWW...'],
        {'L': '#FBE3A8', 'M': '#F0C878', 'S': '#D9A85E', 'P': '#F4B0A0', 'E': '#3A2026', 'D': '#6A4426'}),
}


def full(name):
    rows, pal = FULL[name]
    im = Image.new('RGBA', (N, N), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        assert len(row) == N, (name, y)
        for x, ch in enumerate(row):
            if ch != '.':
                im.putpixel((x, y), WHITE if ch == 'W' else TONGUE if ch == 'T' else hx(pal[ch]))
    return im


def face(im, core, spec):
    """史萊姆的臉：自動轉出來的臉在 16 px 會糊成一團，所以先清掉（wipe：框裡比本體暗很多的格子改回本體色），
    再用固定的像素形狀照 SR2 原圖的位置畫：
      eye x y          睜眼 1×2
      arc x y          閉眼的笑弧 ^（3 寬）
      line x y w       瞇眼／睡眼一橫
      smile x y w      微笑（兩端高、中間低）
      w x y            貓嘴 ω（5 寬）
      open x y w h     張嘴（圓角，倒數第二排中間是舌頭）
      px 色 [(x, y)…]  單點
    墨色（眼睛嘴巴）= 本體色壓暗（和內框同一套 darken），s 是取本體色的格子。"""
    sx, sy = spec['s']
    body = im.getpixel((sx, sy))
    ink = hx(spec['ink']) if 'ink' in spec else darken(body)
    lum = lambda c: 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]

    def put(x, y, c=None):
        if 0 <= x < N and 0 <= y < N and core[y, x]:
            im.putpixel((x, y), c or ink)

    for op in spec['ops']:
        k, a = op[0], op[1:]
        if k == 'wipe':
            x0, y0, x1, y1 = a[:4]
            th = a[4] if len(a) > 4 else 40          # 比本體暗多少才清（虎斑的碎條紋用小一點）
            for y in range(y0, y1 + 1):
                for x in range(x0, x1 + 1):
                    if core[y, x] and lum(im.getpixel((x, y))) < lum(body) - th:
                        im.putpixel((x, y), body)
        elif k == 'eye':
            put(a[0], a[1]); put(a[0], a[1] + 1)
        elif k == 'arc':
            put(a[0], a[1] + 1); put(a[0] + 1, a[1]); put(a[0] + 2, a[1] + 1)
        elif k == 'line':
            for i in range(a[2]):
                put(a[0] + i, a[1])
        elif k == 'smile':
            x, y, w = a
            put(x, y); put(x + w - 1, y)
            for i in range(1, w - 1):
                put(x + i, y + 1)
        elif k == 'w':
            x, y = a
            for i, dy in enumerate((0, 1, 0, 1, 0)):
                put(x + i, y + dy)
        elif k == 'open':
            x, y, w, h = a
            for r in range(h):
                for i in range(w):
                    edge = i in (0, w - 1)
                    if (r == 0 or r == h - 1) and edge and w > 2 and h > 2:
                        continue
                    tongue = h >= 3 and r == h - 2 and not edge
                    put(x + i, y + r, TONGUE if tongue else None)
        elif k == 'px':
            for x, y in a[1]:
                put(x, y, hx(a[0]))
    return im


FACE = {   # 座標照 build/previews/sr2_icons_slimes.png 的 16×16 格（x 往右、y 往下）
    'slime_pink': dict(s=(4, 9), ops=[('wipe', 3, 4, 12, 11), ('eye', 5, 4), ('eye', 11, 4), ('open', 6, 6, 5, 4)]),
    'slime_gold': dict(s=(8, 10), ops=[('wipe', 3, 4, 12, 10), ('eye', 5, 6), ('eye', 11, 6), ('smile', 7, 8, 3)]),
    'slime_tabby': dict(s=(6, 9), ops=[('wipe', 4, 4, 13, 12, 10), ('arc', 6, 6), ('arc', 10, 6), ('w', 7, 9),
                                       ('px', '#E8687E', [(9, 10)]),
                                       ('px', '#6E7078', [(8, 4), (10, 4), (9, 5), (4, 9), (4, 10), (13, 8), (13, 9)])]),
    'slime_boom': dict(s=(8, 6), ops=[('wipe', 3, 5, 12, 12), ('px', '#F6F2EE', [(4, 6), (5, 6), (4, 7), (5, 7),
                                                                                  (10, 6), (11, 6), (10, 7), (11, 7)]),
                                      ('px', '#2A1420', [(5, 7), (10, 7)]), ('open', 6, 9, 4, 3)]),
    'slime_honey': dict(s=(5, 9), ops=[('wipe', 4, 5, 12, 11), ('eye', 7, 6), ('eye', 11, 6), ('open', 9, 9, 2, 2),
                                       # 頭上的蜂巢帽：深棕一塊、兩個蜂巢孔、左上一點亮
                                       ('px', '#8A4420', [(5, 3), (6, 3), (7, 3), (8, 3), (9, 3), (10, 3),
                                                          (4, 4), (5, 4), (6, 4), (7, 4), (8, 4), (9, 4), (10, 4), (11, 4)]),
                                       ('px', '#5A2612', [(6, 4), (9, 4)]), ('px', '#B8743A', [(5, 3), (6, 3)])]),
    'slime_puddle': dict(s=(5, 9), ops=[('wipe', 3, 5, 12, 10), ('eye', 6, 6), ('eye', 9, 6), ('smile', 7, 8, 2)]),
    'slime_cotton': dict(s=(4, 11), ops=[('wipe', 4, 8, 11, 12), ('eye', 5, 9), ('eye', 10, 9), ('open', 7, 10, 2, 2)]),
    'slime_angler': dict(s=(7, 10), ops=[('wipe', 4, 8, 13, 12), ('arc', 5, 8), ('arc', 10, 8), ('smile', 8, 10, 2)]),
    'slime_batty': dict(s=(6, 10), ops=[('wipe', 5, 5, 11, 10), ('eye', 6, 5), ('eye', 10, 5),
                                        ('open', 7, 7, 3, 3)]),
    'slime_crystal': dict(s=(6, 11), ops=[('wipe', 4, 6, 12, 10), ('eye', 6, 6), ('eye', 10, 6), ('open', 7, 8, 3, 3)]),
    'slime_dervish': dict(s=(6, 6), ops=[('wipe', 5, 3, 11, 7), ('eye', 6, 4), ('eye', 10, 4), ('open', 7, 5, 3, 3)]),
    'slime_fire': dict(s=(6, 11), ops=[('wipe', 5, 7, 12, 12), ('eye', 7, 8), ('eye', 10, 8), ('open', 8, 10, 2, 2)]),
    'slime_flutter': dict(s=(8, 11), ops=[('wipe', 6, 7, 13, 12), ('eye', 8, 8), ('eye', 12, 8), ('smile', 9, 10, 3)]),
    'slime_hunter': dict(s=(5, 7), ops=[('px', '#3A3448', [(6, 9), (7, 9), (8, 9), (9, 9), (10, 9), (11, 9), (12, 9),
                                                           (7, 10), (8, 10), (9, 10), (10, 10), (11, 10)]),
                                        ('px', '#F2DC48', [(7, 9), (11, 9)]), ('px', '#1C1626', [(8, 9), (12, 9), (9, 11)])]),
    'slime_lucky': dict(s=(4, 10), ops=[('wipe', 3, 7, 12, 11), ('arc', 3, 8), ('arc', 10, 8), ('w', 6, 9),
                                        ('px', '#E8687E', [(8, 10)])]),
    'slime_ringtail': dict(s=(4, 11), ops=[('eye', 3, 9), ('eye', 7, 9), ('smile', 4, 11, 3)]),
    'slime_shadow': dict(s=(6, 9), ops=[('px', '#22344E', [(5, 5)]), ('px', '#D6E2F2', [(5, 7), (6, 6), (7, 7),
                                                                                        (9, 7), (10, 6), (11, 7)]),
                                        ('px', '#8AA0C0', [(7, 9), (8, 9), (9, 9)])]),
    'slime_sloomber': dict(s=(6, 5), ops=[('wipe', 5, 4, 11, 8), ('line', 5, 6, 2), ('line', 9, 6, 2),
                                          ('px', '#8E4A8E', [(8, 8)])], ink='#8E4A8E'),
    'slime_tangle': dict(s=(6, 11), ops=[('wipe', 3, 6, 12, 12), ('eye', 5, 8), ('arc', 8, 8), ('smile', 6, 10, 3)]),
    'slime_twin': dict(s=(9, 10), ops=[('wipe', 5, 5, 11, 9), ('px', '#1C2050', [(5, 5), (5, 6)]),
                                       ('eye', 10, 6), ('open', 6, 7, 3, 3)]),
    'slime_hyper': dict(s=(8, 5), ops=[('px', '#F4F0EA', [(5, 8), (6, 8)])]),
    'slime_yolky': dict(s=(9, 7), ops=[('wipe', 4, 5, 11, 8), ('arc', 4, 6), ('arc', 9, 6)]),
    # 圖鑑條目（--set pedia）
    'pedia_gordo': dict(s=(5, 10), ops=[('wipe', 4, 5, 12, 9), ('arc', 4, 6), ('arc', 10, 6), ('open', 7, 6, 3, 3)]),
    'pedia_largo': dict(s=(6, 10), ops=[('wipe', 4, 5, 10, 10), ('eye', 5, 7), ('eye', 9, 7), ('open', 7, 9, 2, 2)]),
    'pedia_radiant': dict(s=(5, 9), ops=[('px', '#3A1A4A', [(4, 8), (6, 8), (5, 10)]),
                                         ('px', '#0E3A26', [(9, 8), (11, 8), (10, 10)])]),
}


TOUCH = {'tin_petal': t_tin_petal, 'sun_sap': t_sun_sap, 'royal_jelly': t_royal_jelly, 'perfect_snowflake': t_perfect_snowflake, 'lightning_mote': t_lightning_mote,
         'magma_comb': t_magma_comb, 'wild_honey': t_wild_honey}


def backup(p: Path):
    if p.exists():
        bk = BACKUP / p.relative_to(ASSETS)
        if not bk.exists():
            bk.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(p, bk)


def main():
    args = sys.argv[1:]
    which = args[args.index('--set') + 1] if '--set' in args else 'craft'
    want = [a for a in args if not a.startswith('--') and a != which]
    src = icons(which)
    names = want or list(src)
    res = {}
    for n in names:
        im, core = convert(src[n][0], K.get(n, K['default']), which in EYES)
        res[n] = TOUCH[n](im, core) if n in TOUCH else im
        if n in FACE:
            res[n] = face(res[n], core, FACE[n])
        if n in FULL:
            res[n] = full(n)
    cols = 4
    sheet = Image.new('RGBA', (cols * 360, ((len(res) + cols - 1) // cols) * 150), (52, 54, 64, 255))
    d = ImageDraw.Draw(sheet)
    for i, (n, im) in enumerate(res.items()):
        x, y = (i % cols) * 360, (i // cols) * 150
        r = Image.open(src[n][0]).convert('RGBA')
        r.thumbnail((128, 128))
        sheet.alpha_composite(r, (x, y + 16))
        sheet.alpha_composite(im.resize((128, 128), Image.NEAREST), (x + 134, y + 16))
        sheet.alpha_composite(im, (x + 270, y + 16))
        sheet.alpha_composite(im.resize((32, 32), Image.NEAREST), (x + 270, y + 40))
        d.text((x + 2, y + 2), n, fill=(230, 230, 230, 255))
    pv = Path(str(PREVIEW).format(which))
    pv.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(pv)
    print('preview', pv.relative_to(ROOT))
    if '--dry-run' in sys.argv:
        return
    for n, im in res.items():
        p, scale = src[n][1], src[n][2]
        backup(p)
        if scale != 1:
            im = im.resize((N * scale, N * scale), Image.NEAREST)
        im.save(p)
    print('wrote', len(res))


if __name__ == '__main__':
    main()
