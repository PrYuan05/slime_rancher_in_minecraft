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
sys.path.insert(0, str(HERE.parent))
from hand_painted import locked  # noqa: E402  手繪定稿的圖不覆寫
ASSETS = ROOT / 'src/main/resources/assets/mcslime'
OUT = ASSETS / 'textures/item'
BACKUP = ROOT / '.texture_backups/2026-12-09_batch_e'
PREVIEW = ROOT / 'build/previews/sr2_icons_{}.png'
UI = next(p for p in (ROOT, *ROOT.parents) if (p / 'sr2_resource').exists()) / 'sr2_resource/_UI_Export'
SR2 = UI / '04_Icons_Craft_Resources/Textures/iconCraft'
N = 16
RING = (1, 1)   # (白框寬, 深框寬)，格數


def use_grid(n, outer_w=1, inner_w=1):
    """切換格數與框寬（史萊姆 v3 規格：32 格，全套 26 隻同一組框寬）。"""
    global N, RING
    N, RING = n, (outer_w, inner_w)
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


WIKI_SLIMES = {'quantum': 'IconSlimeQuantumSR2.png', 'rad': 'IconSlimeRadSR2.png', 'mosaic': 'Mosaic_Slime_SP.png'}


def icons(which='craft'):
    """名稱 → (SR2 圖, 輸出檔, 放大倍數)。"""
    if which == 'slimes':
        d = UI / '01_Icons_Slimes_Gordos/Textures/IconSlimes'
        res = {f'slime_{p.stem[9:].lower()}': (p, OUT / f'{p.stem[9:].lower()}_slime_spawn_egg.png', 1)
               for p in sorted(d.glob('iconSlime*.png'))}
        for n, f in WIKI_SLIMES.items():          # SR2 匯出沒有的一代史萊姆：用 Slime Rancher 維基的圖（sr2_resource/_wiki_extra）
            if (UI.parent / '_wiki_extra' / f).exists():
                res[f'slime_{n}'] = (UI.parent / '_wiki_extra' / f, OUT / f'{n}_slime_spawn_egg.png', 1)
        return dict(sorted(res.items()))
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


# 貼五官時不要的原圖顏色（例如水窪的青色外緣，靠近眼睛、反光就會被一起貼上）
PASTE_CORE_ONLY = {'slime_ringtail'}
FACE_ERODE = {'slime_ringtail': 1.0}   # 格
FACE_DROP = {'slime_puddle': ['#36D8F4']}
# 史萊姆 v3：五官整組縮放／平移（縮放, dx 格, dy 格），給太貼近框的五官留空間
FACEADJ32 = {
    'slime_hunter': (1.0, -1.2, 0.0),       # 右眼原圖貼在輪廓上 → 整組往左 1 格多，右眼才完整
    'slime_ringtail': (0.9, 0.8, -1.4),     # 臉往右上、略縮，嘴巴離開底邊深框
}
LAST = {}   # 上一次 convert 的對位（原圖 → 16 格）與五官遮罩，給 256 px 疊五官用


# 自動找不到（五官和身體顏色太近、亮五官在暗身體上）或會誤抓（鰭、鬍子）的，改用框：原圖座標比例 (x0, y0, x1, y1)，
# 框裡和框內主色差很多的像素就是五官（連同反光、舌頭）。
# 史萊姆 v3：五官框用 32 格座標（x0, y0, x1, y1[, 門檻[, 身體色]]），比照片比例好對
FACEBOX32 = {
    # 棉花兔：兩眼、嘴（自動摳圖左眼只摳到一半）
    'slime_cotton': [(9.4, 15.4, 12.4, 18.9, 60, (236, 196, 115)), (19.4, 15.8, 22.2, 19.2, 60, (236, 196, 115)),
                     (10.4, 17.2, 19.8, 23.8, 60, (236, 196, 115))],
    # 獵手：只貼兩眼、嘴（含鬍鬚）、頭頂反光；面罩、耳朵、尾巴都在 32 格
    'slime_hunter': [(12.6, 17.0, 20.6, 22.4, 28, (60, 57, 90)), (26.8, 14.0, 30.8, 19.0, 28, (60, 57, 90)),
                     (19.4, 20.6, 28.2, 27.8, 50, (132, 89, 79)), (23.0, 10.2, 25.2, 12.2, 60, (132, 89, 79))],
    # 蜂蜜：兩眼、嘴（自動遮罩把嘴下半的圓漏掉）；蜂巢在 32 格用畫的
    'slime_honey': [(11.0, 7.8, 13.6, 12.0), (24.8, 9.0, 27.4, 13.2), (19.2, 11.6, 22.8, 17.4)],
}
FACEBOX = {
    'slime_fire': [(0.28, 0.50, 0.38, 0.66), (0.63, 0.50, 0.73, 0.66)],   # 兩眼（自動遮罩漏掉右眼的反光點）
    'slime_batty': [(0.36, 0.36, 0.66, 0.62, 38)],        # 第 5 個數是色差門檻（預設 70）
    'slime_puddle': [(0.29, 0.36, 0.38, 0.50), (0.67, 0.36, 0.76, 0.50), (0.55, 0.265, 0.67, 0.36)],   # 兩眼＋反光（大框會把頂上的青色邊一起貼上）
    'slime_shadow': [(0.26, 0.26, 0.80, 0.50)],
    'slime_tarr': [(0.12, 0.05, 0.92, 0.80)],   # 往上到頭頂：頂上的青綠觸手和左上反光也要貼
    'slime_saber': [(0.26, 0.36, 0.85, 0.87, 45, (200, 154, 104))],   # 第 6 個：身體色（嘴套整塊比它深，整塊貼上，左眉才不會落在淺色身體上）
    'slime_hunter': [(0.40, 0.40, 0.98, 0.88)],
    'slime_phosphor': [(0.28, 0.28, 0.76, 0.82)],
    'slime_angler': [(0.24, 0.50, 0.78, 0.82)],
    'slime_ringtail': [(0.05, 0.50, 0.66, 1.0)],   # 整個口鼻到底（框邊不能切在口鼻上）
    'slime_rock': [(0.28, 0.52, 0.82, 0.78)],
}


def box_mask(rgb, body, boxes, thr=70.0):
    h, w = body.shape
    m = np.zeros_like(body)
    for bx in boxes:
        bx0, by0, bx1, by1 = bx[:4]
        t = bx[4] if len(bx) > 4 else thr
        ya, yb, xa, xb = int(by0 * h), int(by1 * h), int(bx0 * w), int(bx1 * w)
        reg, b = rgb[ya:yb, xa:xb].astype(float), body[ya:yb, xa:xb]
        q = (reg[b] // 24).astype(int)
        key = q[:, 0] * 10000 + q[:, 1] * 100 + q[:, 2]
        if len(bx) > 5:                 # 指定身體色：和它差很多的都算五官
            dom = np.array(bx[5], float)
        else:                           # 框裡最多的色
            dom = reg[b][key == np.bincount(key - key.min()).argmax() + key.min()].mean(axis=0)
        sub = b & (np.sqrt(((reg - dom) ** 2).sum(axis=2)) > t)
        if len(bx) > 6:                 # 第 7 個數：只要比這個亮度暗的（例如只摳眼睛、嘴，不摳淺色的臉頰）
            sub &= (reg @ np.array([0.299, 0.587, 0.114])) < bx[6]
        m[ya:yb, xa:xb] |= sub
    m = ndimage.binary_opening(m, iterations=2)
    return ndimage.binary_fill_holes(m) & body


def face_mask(rgb, body, side):
    """原圖裡的五官：本體內部又暗又小的連通塊（眼睛、嘴巴、眉毛），連同包在裡面的反光和舌頭（補洞）。"""
    lumv = rgb @ np.array([0.299, 0.587, 0.114])
    ref = float(np.median(lumv[body]))
    inside = ndimage.binary_erosion(body, iterations=max(2, int(0.035 * side)))
    lab, nf = ndimage.label(inside & (lumv < min(95.0, 0.6 * ref)))
    m = np.zeros_like(body)
    for f in range(1, nf + 1):
        c = lab == f
        if 0.0003 * side * side <= c.sum() <= 0.13 * side * side:
            m |= c
    m = ndimage.binary_fill_holes(m)
    return ndimage.binary_dilation(m, iterations=max(1, int(0.006 * side))) & body


def convert(path, k, eyes=False, noface=False, name=None):
    """eyes：把原圖裡又暗又小的圓點（眼睛）畫回 1 px。
    noface：五官不算進身體（五官的格子改取周圍身體的顏色），五官另外在 256 px 疊回去（compose256）。"""
    src = np.asarray(Image.open(path).convert('RGBA')).astype(np.int32)
    A = src[..., 3] > 127
    rgb = src[..., :3]
    white = A & (rgb.min(axis=2) > 222)
    lab, _ = ndimage.label(white)
    edge = A & ~ndimage.binary_erosion(A, iterations=3)
    border_ids = set(np.unique(lab[edge & white])) - {0}
    border = np.isin(lab, list(border_ids))
    body = A & ~border
    fm = None
    if noface:
        ys_, xs_ = np.nonzero(A)
        boxes = FACEBOX.get(name)
        if N == 32 and name in FACEBOX32:   # 32 格座標的框 → 原圖比例
            hh, ww = A.shape
            sd = max(np.ptp(ys_), np.ptp(xs_)) + 1
            oy_ = ys_.min() - (sd - np.ptp(ys_) - 1) / 2
            ox_ = xs_.min() - (sd - np.ptp(xs_) - 1) / 2
            boxes = [((ox_ + b[0] * sd / 32) / ww, (oy_ + b[1] * sd / 32) / hh,
                      (ox_ + b[2] * sd / 32) / ww, (oy_ + b[3] * sd / 32) / hh) + tuple(b[4:]) for b in FACEBOX32[name]]
        bm = body
        if name in FACE_ERODE:          # 五官框貼到輪廓時，先把原圖輪廓往內縮，免得把白邊的混色一起貼上
            bm = ndimage.binary_erosion(body, iterations=max(1, int(FACE_ERODE[name] * (max(np.ptp(ys_), np.ptp(xs_)) + 1) / 32)))
        fm = box_mask(rgb, bm, boxes) if boxes else face_mask(rgb, body, max(np.ptp(ys_), np.ptp(xs_)))
        body = body & ~fm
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
    LAST.update(src=src, ox=ox, oy=oy, side=side, face=fm, name=name)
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
    noring = np.zeros((N, N), bool)
    halo = np.zeros((N, N), bool)       # 配件外面長出來的那圈：一律是白框
    drawn = np.zeros((N, N), bool)
    base = None                         # 清掉之後、加配件之前的身體：配件預設畫在身體後面
    for shp in PRE32.get(name, []) if N == 32 else []:
        if shp['k'] == 'clear':         # 先拿掉自動轉出來、形狀不對的配件（顏色接近者）
            near = np.zeros(len(pal), bool) | (not shp.get('cols'))
            for h in shp.get('cols') or []:
                near |= np.sqrt(((pal - hx(h)[:3]) ** 2).sum(axis=1)) < 60
            x0, y0, x1, y1 = shp.get('box', (0, 0, N, N))
            inbox = np.zeros((N, N), bool)
            inbox[y0:y1, x0:x1] = True
            sil &= ~(near[np.clip(cell, 0, None)] & (cell >= 0) & inbox)
            continue
        # 先把配件（燈桿、燈籠…）畫進剪影，再算白框／深框，框才會包住整個配件
        if base is None:
            base = sil.copy()
        on = shape_cells(shp)
        if 'ymax' in shp:               # 只畫上半（例如頭頂的圓頂）
            on[shp['ymax']:] = False
        drawn |= on
        pal = np.vstack([pal, hx(shp['col'])[:3]])
        grown = ndimage.binary_dilation(on, iterations=RING[0])   # 白框畫在配件外面，配件本身不被框吃掉
        new = grown & ~sil
        halo |= new & ~on
        sil |= grown
        cell[new] = len(pal) - 1
        cell[on & (new | ~base | bool(shp.get('over')))] = len(pal) - 1
        if shp.get('noring'):
            noring |= on
    halo &= ~drawn
    pad = np.pad(sil, 1)
    nb_out = ~pad[:-2, 1:-1] | ~pad[2:, 1:-1] | ~pad[1:-1, :-2] | ~pad[1:-1, 2:]
    outer = sil & nb_out

    def grow(ring, inside):
        pr = np.pad(ring, 1)
        return inside & (pr[:-2, 1:-1] | pr[2:, 1:-1] | pr[1:-1, :-2] | pr[1:-1, 2:])

    for _ in range(RING[0] - 1):
        outer = outer | grow(outer, sil & ~outer)
    outer |= halo & ~noring
    inner = grow(outer, sil & ~outer)
    for _ in range(RING[1] - 1):
        inner = inner | grow(inner, sil & ~outer & ~inner)
    inner &= ~noring                    # 發光的配件只加白框、不加深框
    outer &= ~noring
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
                        if sil[b, a] and not outer[b, a] and not noring[b, a] and cell[b, a] not in light]
                if near:
                    c = tuple(int(v) for v in pal[np.bincount(near).argmax()]) + (255,)
                c = darken(c)
            im.putpixel((i, j), WHITE if outer[j, i] else c)
    for i, j, col in dots:   # 眼睛常貼在頭的邊上，落在深框也畫（白框不畫）
        if 0 <= i < N and 0 <= j < N and sil[j, i] and not outer[j, i]:
            im.putpixel((i, j), col)
    if N == 32:                         # 白框上的 1 格缺口（三面以上是白框）補白
        for j in range(1, N - 1):
            for i in range(1, N - 1):
                if im.getpixel((i, j))[3] == 0 and sum(im.getpixel(q) == WHITE for q in
                                                       ((i - 1, j), (i + 1, j), (i, j - 1), (i, j + 1))) >= 3:
                    im.putpixel((i, j), WHITE)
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

# 整張手畫的 16 px 身體（自動轉不好的：棉花兔高高的兩隻耳朵在 16 px 會黏成一塊）。W 白框、D 深框，其餘照各自的色表。
# 不畫五官，五官由 compose256 從原圖貼。
FULL = {
    'slime_cotton': ([   # 32 格手畫（v3）：兩隻分開、頂端圓弧的耳朵（右耳往右斜、底部藏在左耳後）、圓身體；鬍鬚在 256 用細線畫（POST256）
        '...............WWW......WWW.....',
        '..............WWWWW....WWWWW....',
        '.............WWDDDWW..WWDDDWW...',
        '............WWDLLMDWWWWDLLMDWW..',
        '............WWDLLMDWWWWDLLMDWW..',
        '............WWDLLMDWWWDLLMDWW...',
        '............WWDLLMDWWWDLLMDWW...',
        '............WWDLLMDWWWDLLMDWW...',
        '............WWDLLMDWWDLLMDWW....',
        '............WWDLLMDWWDLLMDWW....',
        '............WWDLLMDWDLLMDWW.....',
        '............WWDLLMDWDLLMDWW.....',
        '............WWDLLMDDLLMDWW......',
        '..........WWDMMLLMMLLMMDWW......',
        '........WWDMMMHHMMMMMMMMDWW.....',
        '......WWDMMMMMMMMMMMMMMMMDWW....',
        '.....WWDMMMMMMMMMMMMMMMMMMDWW...',
        '....WWDMMMMMMMMMMMMMMMMMMMDWW...',
        '...WWDMMMMMMMMMMMMMMMMMMMMMDWW..',
        '...WWDMMMMMMMMMMMMMMMMMMMMMDWW..',
        '...WWDMMMMMMMMMMMMMMMMMMMMMDWW..',
        '...WWDMMMMMMMMMMMMMMMMMMMMMDWW..',
        '...WWDMMMMMMMMMMMMMMMMMMMMMDWW..',
        '...WWDMMMMMMMMMMMMMMMMMMMMMDWW..',
        '...WWDMMMMMMMMMMMMMMMMMMMMMDWW..',
        '...WWDMMMMMMMMMMMMMMMMMMMMMDWW..',
        '....WWDMMMMMMMMMMMMMMMMMMMDWW...',
        '.....WWDMMMMMMMMMMMMMMMMMDWW....',
        '......WWDDMMMMMMMMMMMMMDDWW.....',
        '.......WWWDDDDDDDDDDDDDWWW......',
        '........WWWWWWWWWWWWWWWWW.......',
        '..........WWWWWWWWWWWWW.........'],
        {'L': '#FFDB94', 'M': '#ECC473', 'S': '#DFBA71', 'H': '#FEF4E2', 'D': '#63371D'}),
}


def disc(im, cx, cy, r, rings):
    """在已有的身體上畫圓（白框不動）：rings = [(半徑, 色)…] 由內往外，例如發光的燈籠。"""
    w = im.size[0]
    for y in range(w):
        for x in range(w):
            c = im.getpixel((x, y))
            if c[3] == 0 or c == WHITE:
                continue
            d = ((x + 0.5 - cx) ** 2 + (y + 0.5 - cy) ** 2) ** 0.5
            if d <= r:
                im.putpixel((x, y), hx(next(col for rr, col in rings if d <= rr)))
    return im


def angler_stalk(im):
    """鮟鱇燈桿：自動轉出的淺藍一大片改回身體色，只留一條 1 格寬的淺藍斜線（從燈往右下）。"""
    for y in range(8, 19):
        for x in range(0, 15):
            if im.getpixel((x, y))[:3] == (0x73, 0xB6, 0xE8):
                im.putpixel((x, y), hx('#319EE9'))
    # 逐格手修（32 格座標）：燈右邊接背鰭的深框，燈旁一小塊淺藍（燈桿）
    rows = {12: (8, 'aa'), 13: (8, 'iia'), 14: (8, 'iic'), 15: (9, 'i'), 24: (6, 'h')}
    col = {'W': WHITE, 'a': hx('#060946'), 'h': hx('#082262'), 'b': hx('#1E4FA7'), 'c': hx('#319EE9'), 'i': hx('#73B6E8')}
    for y, (x0, cs) in rows.items():
        for i, ch in enumerate(cs):
            im.putpixel((x0 + i, y), col[ch])
    return im


def recolor(im, mapping):
    """把某些顏色整個換掉：mapping = {'#舊': '#新'}。"""
    m = [(np.array(hx(a)[:3]), hx(b)) for a, b in mapping.items()]
    for y in range(im.size[1]):
        for x in range(im.size[0]):
            c = im.getpixel((x, y))
            if c[3] and c != WHITE:
                for a, b in m:          # 色盤每次分群會差幾個數值，用距離比
                    if np.abs(np.array(c[:3]) - a).sum() < 30:
                        im.putpixel((x, y), b)
                        break
    return im


def lucky_coin(im, cx=16.3, cy=7.1, r=6.2):
    """招財貓頭上的金幣：圓形、1 格外緣（右下較深，和身體分開），左上半亮、右下半橘，中間一個淺色的 n。"""
    for y in range(im.size[1]):
        for x in range(im.size[0]):
            c = im.getpixel((x, y))
            if c[3] == 0 or c == WHITE:
                continue
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            d = (dx * dx + dy * dy) ** 0.5
            if d > r:
                continue
            if d > r - 1.0:
                col = '#B86E10' if dx + dy > 1.5 else '#E2961E'
            elif 13 <= x <= 19 and 4 <= y <= 10 and (x in (13, 14, 18, 19) and y >= 5 or y in (4, 5) and 14 <= x <= 18):
                col = '#FFE584'
            else:
                col = '#FFC84A' if dx + dy < 0 else '#F5A82A'
            im.putpixel((x, y), hx(col))
    return im


def ringtail_muzzle(im):
    """環尾：口鼻和兩頰用原圖的（256 貼上，跟著臉往右上移）。臉移上去後，下面露出來的格子要是口鼻的淺色：
    比貼上的口鼻弧線低一格以下整片塗淺色，弧線以上塗身體色（清掉原本的淺色碎格）。"""
    body, tan = hx('#734C37'), hx('#BD8F6B')    # 淺色＝原圖口鼻的顏色，和貼上的接得起來
    w, h = im.size
    edge = lambda x, y: any(not (0 <= x + dx < w and 0 <= y + dy < h) or im.getpixel((x + dx, y + dy))[3] == 0
                            or im.getpixel((x + dx, y + dy)) == WHITE for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
    inner = [(x, y) for y in range(18, h) for x in range(0, 23)
             if im.getpixel((x, y))[3] and im.getpixel((x, y)) != WHITE and not edge(x, y)]
    ring = {(x, y) for y in range(18, h) for x in range(0, 23)
            if im.getpixel((x, y))[3] and im.getpixel((x, y)) != WHITE and edge(x, y)}
    for x, y in inner:
        if (x + 1, y) in ring or (x - 1, y) in ring or (x, y + 1) in ring or (x, y - 1) in ring:
            pass
        cx = x + 0.5
        arc = 23.0 + (9.3 - cx) ** 2 * (0.08 if cx <= 9.3 else 0.05)
        im.putpixel((x, y), tan if y + 0.5 > arc or (y >= 25 and x <= 20) else body)
    return im


def hunter_fix(im):
    """獵手：五官左移後，32 格裡留下的黃色眼睛碎格改回面罩色；嘴巴右下那塊面罩藍改成身體褐色（嘴的底色）。"""
    w, h = im.size
    for y in range(h):                  # 黃色眼睛碎格（k-means 每次顏色略不同，用色相判斷）→ 面罩色
        for x in range(w):
            r, g, b_, al = im.getpixel((x, y))
            if al and (r, g, b_, al) != WHITE and r > 150 and g > 150 and b_ < r - 30:
                im.putpixel((x, y), hx('#3C395A'))
    navy = [np.array(hx(h)[:3]) for h in ('#3C395A', '#2F3143', '#191629', '#161329')]
    for y in range(21, 28):
        for x in range(21, 29):
            c = im.getpixel((x, y))
            if c[3] == 0 or c == WHITE:
                continue
            nb = [im.getpixel((x + dx, y + dy)) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))]
            if any(q[3] == 0 or q == WHITE for q in nb):
                continue                # 深框不動
            if any(np.abs(np.array(c[:3]) - n).sum() < 30 for n in navy):
                im.putpixel((x, y), hx('#67413B'))
    return im


def flat_core(im, col):
    """深框以內整片塗成同一個身體色（花紋全部由原圖在 256 貼上時，用來清掉 32 格裡的雜點）。"""
    w, h = im.size
    out = im.copy()
    for y in range(h):
        for x in range(w):
            c = im.getpixel((x, y))
            if c[3] == 0 or c == WHITE:
                continue
            nb = [im.getpixel((x + dx, y + dy)) if 0 <= x + dx < w and 0 <= y + dy < h else (0, 0, 0, 0)
                  for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))]
            if not any(q[3] == 0 or q == WHITE for q in nb):
                out.putpixel((x, y), hx(col))
    return out


def ring_color(im, col):
    """深框（緊貼白框的那圈）整圈改成同一個顏色，例如暗影的灰色煙邊。"""
    w, h = im.size
    out = im.copy()
    for y in range(h):
        for x in range(w):
            c = im.getpixel((x, y))
            if c[3] == 0 or c == WHITE:
                continue
            nb = [im.getpixel((x + dx, y + dy)) if 0 <= x + dx < w and 0 <= y + dy < h else (0, 0, 0, 0)
                  for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))]
            if any(q[3] == 0 or q == WHITE for q in nb):
                out.putpixel((x, y), hx(col))
    return out


# 史萊姆 v3（32 格）逐隻確認時的手修：名稱 → 函式(im) 。座標是 32 格。
TOUCH32 = {
    'slime_hunter': hunter_fix,
    'slime_ringtail': ringtail_muzzle,
    # 爆炸：框上的棕色雜點（黃色裂紋碰到框時壓暗出來的）改回深框色，輪廓維持圓
    'slime_boom': lambda im: recolor(im, {'#6B3D10': '#510629'}),
    # 招財貓：金幣自動轉出來是一塊方方的黃 → 照原圖畫成圓幣（外緣、亮暗兩半、中間的 n）
    'slime_lucky': lambda im: lucky_coin(im),
    # 焦油：身體裡的雜點（觸手、紋路的碎片）統一成身體色；觸手和五官由原圖在 256 貼上
    'slime_tarr': lambda im: flat_core(im, '#262C39'),
    # 暗影：原圖白框裡是一圈灰色煙邊 → 深框整圈用灰；身體裡零散的灰格改回身體暗色
    'slime_shadow': lambda im: ring_color(recolor(im, {'#6D7483': '#152036'}), '#5C6273'),
    # 水窪：邊上零散的青色格（原圖青色外緣被框吃剩的碎點）改回身體色；兩種深框色統一
    'slime_puddle': lambda im: recolor(im, {'#36D8F4': '#0580BD', '#083C66': '#06214F'}),
    # 鮟鱇：燈籠自動轉成帶棕框的黃楔形 → 圓的發光球（外圈金黃、中間淺黃、正中央近白）
    'slime_angler': lambda im: angler_stalk(disc(im, 5.0, 14.0, 3.4, [(1.1, '#FFFBE0'), (2.0, '#FFF0A0'), (3.4, '#F6CF3A')])),
}


def shape_cells(shp, ss=8):
    """配件形狀在 N 格上（覆蓋 ≥ 50% 的格子）：line [(x, y)…] 寬 w，或 disc (cx, cy, r)。座標是格。"""
    if shp['k'] == 'mask':              # 已經算好的格子
        return shp['on'].copy()
    if shp['k'] == 'rows':              # 逐列指定：{y: (x0, x1)}，含兩端
        on = np.zeros((N, N), bool)
        for y, (x0, x1) in shp['rows'].items():
            on[y, x0:x1 + 1] = True
        return on
    m = Image.new('L', (N * ss, N * ss), 0)
    d = ImageDraw.Draw(m)
    if shp['k'] == 'line':
        d.line([(x * ss, y * ss) for x, y in shp['p']], fill=255, width=int(shp['w'] * ss), joint='curve')
    elif shp['k'] == 'poly':
        d.polygon([(x * ss, y * ss) for x, y in shp['p']], fill=255)
    elif shp['k'] == 'ell':             # (cx, cy, rx, ry[, 角度°，順時針])
        cx, cy, rx, ry = shp['c'][:4]
        t = np.radians(shp['c'][4] if len(shp['c']) > 4 else 0)
        pts = [(cx + rx * np.cos(u) * np.cos(t) - ry * np.sin(u) * np.sin(t),
                cy + rx * np.cos(u) * np.sin(t) + ry * np.sin(u) * np.cos(t)) for u in np.linspace(0, 2 * np.pi, 48)]
        d.polygon([(x * ss, y * ss) for x, y in pts], fill=255)
    else:
        cx, cy, r = shp['c']
        d.ellipse([(cx - r) * ss, (cy - r) * ss, (cx + r) * ss, (cy + r) * ss], fill=255)
    return np.asarray(m.resize((N, N), Image.BOX)) >= 128


def pix(at, rows, cols, **kw):
    """逐格手畫的配件：rows 是字串（'.' 不畫），cols = {字元: 色}；每個顏色變成一個 mask 配件。"""
    x0, y0 = at
    out = []
    for ch, col in cols.items():
        on = np.zeros((32, 32), bool)
        for j, r in enumerate(rows):
            for i, c in enumerate(r):
                if c == ch:
                    on[y0 + j, x0 + i] = True
        out.append(dict(k='mask', on=on, col=col, over=True, **kw))
    return out


# 史萊姆 v3（32 格）：算框之前先加進剪影的配件
PRE32 = {
    'slime_ringtail': [dict(k='rows', rows={12: (7, 8)}, col='#F5EDE6', over=True)],   # 頭頂反光
    # 虎斑貓：頭頂反光（2 格橢圓）、右臉頰兩道斜紋（原圖有，自動轉換只剩身體灰）
    'slime_tabby': [dict(k='rows', rows={10: (20, 21)}, col='#EFF0F1', over=True),
                    dict(k='rows', rows={9: (21, 21)}, col='#2D3943', over=True)] + pix((25, 17), [
        '..SS',
        '.SS.',
        '....',
        '.SSS',
        'SS..',
    ], {'S': '#767D7F'}),
    # 蜂蜜：左下那顆圓的蜜滴（黃外圈、橘心），先畫進輪廓，白框包在外面
    # 頭頂蜂巢：逐格畫三塊蠟塊（L 頂面、H 頂面亮處、D 側面、S 塊與塊之間的深接縫）；兩眼上方讓開，不和眼睛重疊，凸出頭頂，白框包在外面
    'slime_honey': pix((11, 2), [
        '.LLLLLL.........',
        'LHHLLLLSLLLL....',
        'LHLLLLLSHHLLLL..',
        'LLLLLLLSHLLLLLL.',
        'DDDDDDSSSSSSSLLL',
        '...DDSHHLLLLLSDD',
        '.....SHLLLLLLS..',
        '......LLLLLLLS..',
        '.......DDDDDDDD.',
        '........DDDDD...',
    ], {'L': '#905838', 'H': '#A76C48', 'D': '#683820', 'S': '#42200F'}, noring=True) + [
                    dict(k='rows', rows={25: (4, 6), 26: (3, 7), 27: (3, 7), 28: (3, 7), 29: (4, 6)}, col='#F6A91C', noring=True, over=True),
                    dict(k='rows', rows={26: (4, 6), 27: (4, 6), 28: (4, 6)}, col='#C9681E', noring=True, over=True)],
    # 超能：左邊那圈黃色光暈和左上的淡黃火焰（自動轉換時左側凹進去）→ 光暈畫成包住身體的橢圓，火焰用兩道粗線
    'slime_hyper': [dict(k='ell', c=(16.2, 17.0, 13.8, 12.4), col='#FFE52B'),
                    dict(k='line', p=[(2.4, 2.6), (4.8, 5.2), (7.8, 7.6)], w=2.8, col='#FAEB95'),
                    dict(k='line', p=[(2.6, 7.4), (3.6, 9.6), (4.6, 11.4)], w=2.4, col='#FFE52B'),
                    # 淡黃火舌疊在光暈上面，看得出一道道往左上飄
                    dict(k='line', p=[(3.4, 3.6), (5.4, 5.6), (8.4, 6.8)], w=1.4, col='#FFF6C0', over=True),
                    dict(k='line', p=[(3.6, 7.6), (4.4, 10.4)], w=1.2, col='#FFF6C0', over=True)],
    # 火焰：右上的小火花自動轉出來是空心白圈 → 清掉，畫成實心橘色小球，白框包在外面
    'slime_fire': [dict(k='clear', box=(17, 0, 25, 6)),
                   dict(k='rows', rows={2: (20, 21), 3: (19, 22), 4: (19, 22), 5: (20, 21)}, col='#F7780D', noring=True, over=True),
                   dict(k='ell', c=(20.6, 15.2, 1.6, 0.8, -10), col='#FFD9DC', over=True)],   # 身體右上的反光
    # 劍齒：兩根獠牙尖凸出身體底邊（原圖白框也跟著鼓出來），先畫進輪廓，256 再貼原圖獠牙
    'slime_saber': [dict(k='ell', c=c, col='#E3B58E', noring=True, over=True)
                    for c in ((15.1, 26.3, 1.0, 1.9, -8), (23.2, 25.4, 1.0, 1.7, -4))] + [
        dict(k='ell', c=(19.6, 7.3, 1.6, 0.9, -12), col='#FBF1E4', over=True)],   # 頭頂反光（原圖是一顆橢圓）
    # 焦油：左下的小泡泡（原圖有，自動轉換時被框吃掉）
    'slime_tarr': [dict(k='ell', c=(3.6, 26.4, 2.3, 1.7), col='#262C39', noring=True, over=True)],
    # 纏藤：自動轉出的花瓣是一整塊黃帽子 → 清掉，照原圖一片片畫（淺黃／橘黃交錯，疊在一起，外圈照常有深框）
    'slime_tangle': [dict(k='clear', cols=['#FFC22E', '#FFE45A', '#F5B82E', '#FFD84A', '#7A4A14', '#8A5A1A'], box=(0, 0, 32, 19))] + [
        dict(k='ell', c=c, col=col, over=True) for c, col in (
            ((6.0, 11.2, 3.8, 1.6, 10), '#FFE45A'),
            ((5.8, 9.0, 4.8, 1.8, 5), '#FFC22E'),
            ((6.8, 7.0, 4.8, 2.1, 8), '#FFE45A'),
            ((24.4, 15.0, 3.0, 1.8, 20), '#FFE45A'),
            ((26.0, 12.6, 5.2, 2.0, 15), '#FFC22E'),
            ((25.4, 9.6, 4.4, 2.2, 8), '#FFE45A'),
            ((15.6, 5.8, 6.6, 4.2, 0), '#FFC22E'))] + [
        # 頭頂圓頂：深綠一圈（原圖頭頂那條深綠）＋身體綠，蓋在花瓣前面
        dict(k='ell', c=(14.8, 17.8, 10.0, 10.2), col='#15A863', over=True, ymax=14),
        dict(k='ell', c=(14.8, 18.8, 10.0, 10.2), col='#26D083', over=True, ymax=14),
        dict(k='ell', c=(19.0, 11.3, 1.2, 1.0), col='#FCF7D9', over=True)],   # 反光
    # 暗影：灰色煙球（左上兩顆、頭頂兩顆、右邊兩顆），框算之前先加，白框包在外面
    'slime_shadow': [dict(k='disc', c=c, col='#5C6273', noring=True, over=True)
                     for c in ((6.6, 4.8, 2.1), (3.9, 8.0, 1.8), (11.2, 3.8, 1.8), (16.0, 3.3, 1.8),
                               (27.6, 10.6, 2.0), (29.4, 14.4, 1.6))],
    'slime_angler': [dict(k='clear', cols=['#6B5639', '#6B5030', '#FEF6B1'], box=(0, 0, 10, 20)),
                     dict(k='rows', rows={11: (3, 6), 12: (2, 7), 13: (2, 7), 14: (2, 7), 15: (2, 7), 16: (3, 6)}, col='#FFF0A0', noring=True, over=True),
                     # 燈下面的右鰭（深藍、只有白框）：原本 3 格寬，被兩圈框吃光
                     dict(k='rows', rows={20: (4, 5), 21: (3, 6), 22: (3, 6), 23: (3, 6), 24: (4, 5)}, col='#1E4FA7', noring=True, over=True)],
}


def compose256(im16, core, Z=None):
    """16 px 身體放大 16 倍（每格 16×16 實心），再把原圖的五官照同一個對位縮到 256 px 疊上去，位置和形狀照原圖。
    五官貼在白框以內（可以蓋到深框），邊緣用遮罩硬切（不留半透明），看起來是貼紙上的五官。"""
    Z = Z or 256 // im16.size[0]
    big = im16.resize((im16.size[0] * Z, im16.size[1] * Z), Image.NEAREST)
    fm = LAST.get('face')
    if fm is None or not fm.any():
        return big
    src, ox, oy, side = LAST['src'], LAST['ox'], LAST['oy'], LAST['side']
    box = (int(round(ox)), int(round(oy)), int(round(ox + side)), int(round(oy + side)))
    face = Image.fromarray(src.astype(np.uint8), 'RGBA').crop(box).resize(big.size, Image.LANCZOS)
    mask = Image.fromarray((fm * 255).astype(np.uint8), 'L').crop(box).resize(big.size, Image.BILINEAR)
    adj = FACEADJ32.get(LAST.get('name')) if im16.size[0] == 32 else None
    if adj:                             # (縮放, dx 格, dy 格)：以五官中心縮放後平移，讓五官離開框
        sc, dx, dy = adj
        ys_, xs_ = np.nonzero(np.asarray(mask) > 127)
        cx, cy = xs_.mean(), ys_.mean()
        zf = big.size[0] / im16.size[0]
        # 仿射：輸出點 → 原點 = (p - c - d) / sc + c
        a_ = (1 / sc, 0, cx - (cx + dx * zf) / sc, 0, 1 / sc, cy - (cy + dy * zf) / sc)
        face = face.transform(big.size, Image.AFFINE, a_, Image.BICUBIC)
        mask = mask.transform(big.size, Image.AFFINE, a_, Image.BILINEAR)
    a16 = np.asarray(im16)   # 深框也可以蓋（眼睛常貼著輪廓），白框不蓋
    keep = (a16[..., 3] > 0) & ~np.all(a16 == np.array(WHITE), axis=2)
    if LAST.get('name') in PASTE_CORE_ONLY:   # 只貼在深框以內（貼到底的口鼻不要蓋過底邊深框）
        keep &= core
    inside = Image.fromarray((keep * 255).astype(np.uint8), 'L').resize(big.size, Image.NEAREST)
    ok = (np.asarray(mask) > 127) & (np.asarray(inside) > 0)
    fa = np.asarray(face.convert('RGBA'))[..., :3].astype(int)
    for h in FACE_DROP.get(LAST.get('name'), []):
        ok &= np.abs(fa - hx(h)[:3]).sum(axis=2) > 90
    mask = Image.fromarray(ok.astype(np.uint8) * 255, 'L')
    big.paste(face.convert('RGBA'), (0, 0), mask)
    return big


def whiskers(big, lines, col, w=0.4):
    """256 上畫細線鬍鬚：lines = [((x0, y0), (x1, y1))…]，32 格座標；w 是線寬（格）。先 4 倍大畫再縮小，邊緣平滑。"""
    Z = big.size[0] / 32
    k = 4
    lay = Image.new('RGBA', (big.size[0] * k, big.size[1] * k), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    for (x0, y0), (x1, y1) in lines:
        d.line([(x0 * Z * k, y0 * Z * k), (x1 * Z * k, y1 * Z * k)], fill=hx(col), width=max(1, round(w * Z * k)))
        for (x, y) in ((x0, y0), (x1, y1)):      # 圓頭
            r = w * Z * k / 2
            d.ellipse([x * Z * k - r, y * Z * k - r, x * Z * k + r, y * Z * k + r], fill=hx(col))
    big.alpha_composite(lay.resize(big.size, Image.LANCZOS))
    return big


# 史萊姆 v3：貼完五官後在 256 上加的東西
POST256 = {
    # 棉花兔：兩側各兩根細線鬍鬚，從臉頰往外伸到白框裡（不碰眼睛）
    'slime_cotton': lambda big: whiskers(big, [((8.2, 18.0), (4.5, 17.3)), ((8.2, 19.8), (3.9, 20.6)),
                                               ((23.6, 19.6), (28.8, 18.9)), ((23.6, 21.2), (28.6, 22.0))], '#63371D'),
}


def disk(r):
    y, x = np.mgrid[-r:r + 1, -r:r + 1]
    return x * x + y * y <= r * r + r


def hires(name, path):
    """專門用較細的格子畫的史萊姆（使用者指定，例如棉花兔 128 格）：
    形狀＝原圖的彩色身體（不含原圖白邊，所以耳朵中間的白縫留著），深框往內 iw 格、白框往外 ow 格（和 32 格的 2 白 1 深同寬）；
    身體色取原圖、對到 pal 裡最近的顏色；五官照原圖貼在 256；鬍鬚用細線畫，只畫在身體和白框裡。"""
    cfg = HIRES[name]
    n, ow, iw = cfg['n'], cfg['ow'], cfg['iw']
    Z = 256 // n
    src = Image.open(path).convert('RGBA')
    sq = np.asarray(src).astype(int)
    sb = ndimage.binary_fill_holes((sq[..., 3] > 128) & ~(sq[..., :3].min(axis=2) > 235))
    sb = ndimage.binary_opening(sb, structure=disk(max(2, src.size[0] // 36)))    # 身體（去掉鬍鬚、原圖白邊）定大小
    ys, xs = np.nonzero(sb)
    src = src.crop((xs.min(), ys.min(), xs.max() + 1, ys.max() + 1))
    side = max(src.size)
    co = cfg.get('out', iw // 2)                 # 深框有幾格畫在原圖身體外（其餘在裡面）
    m = ow + co + cfg.get('pad', 0)              # 四邊留給白框
    inner = (n - 2 * m) * Z
    sc = inner / side
    ref = Image.new('RGBA', (256, 256), (0, 0, 0, 0))
    rs = src.resize((round(src.size[0] * sc), round(src.size[1] * sc)), Image.LANCZOS)
    ref.alpha_composite(rs, ((256 - rs.size[0]) // 2, (256 - rs.size[1]) // 2))
    q = np.asarray(ref).astype(int)
    op = q[..., 3] > 128
    body = op & ~(q[..., :3].min(axis=2) > 235)
    body = ndimage.binary_fill_holes(body)       # 先補反光的洞，免得頭頂被下一步削掉
    body = ndimage.binary_opening(body, structure=disk(cfg.get('open', 8)))       # 去掉原圖的鬍鬚
    bn = body.reshape(n, Z, n, Z).mean(axis=(1, 3)) > 0.5
    if n >= 64:
        bn = ndimage.binary_opening(bn, structure=disk(1))
    if 'shape' in cfg:                           # 手畫的身體形狀與顏色
        bn = np.array([[ch != '.' for ch in r] for r in cfg['shape']])
    cross = ndimage.generate_binary_structure(2, 1)   # 和 convert() 一樣：上下左右算距離，框在斜角不會變粗
    grown = ndimage.binary_dilation(bn, structure=cross, iterations=co) if co else bn
    ring = grown & ~ndimage.binary_erosion(bn, structure=cross, iterations=iw - co, border_value=0)
    white = ndimage.binary_dilation(grown, structure=cross, iterations=ow) & ~grown
    if 'ring_skip' in cfg:                       # 這些字母自己就是深色外框（觸角、翅膀的深色邊），不改成身體的框色
        ring &= ~np.array([[ch in cfg['ring_skip'] for ch in r] for r in cfg['shape']])
    for (wx, wy) in cfg.get('white_add', []):
        white[wy, wx] = True
    bn = grown
    pal = [np.array(hx(h)[:3]) for h in cfg['pal']]
    cm = q[..., :3].reshape(n, Z, n, Z, 3).mean(axis=(1, 3))
    out = np.zeros((n, n, 4), np.uint8)
    for y in range(n):
        for x in range(n):
            if white[y, x]:
                out[y, x] = WHITE
            elif ring[y, x]:
                out[y, x] = hx(cfg['ring'])
            elif bn[y, x] and 'shape' in cfg:
                out[y, x] = hx(cfg['letters'][cfg['shape'][y][x]])
            elif bn[y, x]:
                c = min(pal, key=lambda pc: np.abs(cm[y, x] - pc).sum())
                out[y, x] = (*c, 255)
    small = Image.fromarray(out, 'RGBA')
    for k in cfg.get('fix', []):                 # 補畫（例如頭頂反光）：(x0, y0, x1, y1, 色)，n 格座標
        x0, y0, x1, y1, col = k
        for yy in range(y0, y1 + 1):
            for xx in range(x0, x1 + 1):
                if bn[yy, xx] and not ring[yy, xx]:
                    small.putpixel((xx, yy), hx(col))
    big = small.resize((256, 256), Image.NEAREST)
    # 五官：身體裡、離身體色盤很遠的像素（眼、嘴、舌、眼睛反光）
    core = np.kron(bn & ~ring, np.ones((Z, Z), bool))
    far = np.min([np.abs(q[..., :3] - pc).sum(axis=2) for pc in pal], axis=0) > 90
    nb = op & ~(q[..., :3].min(axis=2) > 235)
    holes = ndimage.binary_fill_holes(nb) & ~nb               # 身體裡的白（眼睛反光、頭頂反光）
    hl, hn = ndimage.label(holes)                              # 只留身體上半、小塊的（反光）；其他是原圖白邊圍起來的縫
    cy_body = np.nonzero(body)[0].mean()
    for i in range(1, hn + 1):
        hy = np.nonzero(hl == i)[0]
        if len(hy) > cfg.get('hole_max', 300) or (hy.mean() > cy_body and not cfg.get('holes_low')):
            holes[hl == i] = False
    far &= ~(q[..., :3].min(axis=2) > 235)                    # 白色只從上面的反光來，不從「離身體色很遠」來
    for (x0, y0, x1, y1) in cfg.get('face_local', []):     # 和身體同色系的五官（例如藍底上的紅眼）：這個範圍裡跟「這格畫的顏色」比
        own = np.asarray(big)[..., :3].astype(int)
        lb = np.zeros_like(far)
        lb[int(y0 * Z):int(y1 * Z), int(x0 * Z):int(x1 * Z)] = True
        far |= lb & (np.abs(q[..., :3] - own).sum(axis=2) > 90) & ~(q[..., :3].min(axis=2) > 235)
    if 'face_dark' in cfg:                       # 原圖是立體算圖、身體顏色太雜：五官只取很暗的像素（深藍黑的眼、嘴）
        far = (q[..., :3].max(axis=2) < cfg['face_dark']) & op
    if 'face_box' in cfg:                        # 五官只從這個範圍取（n 格座標 x0, y0, x1, y1），身體上的觸角不要重貼
        x0, y0, x1, y1 = cfg['face_box']
        fb = np.zeros_like(far)
        fb[int(y0 * Z):int(y1 * Z), int(x0 * Z):int(x1 * Z)] = True
        far &= fb
    if cfg.get('face_open'):                    # 原圖白邊混色留下的細碎點不要（只刪小塊，嘴巴外圈不能斷）
        fl, fn = ndimage.label(far)
        for i in range(1, fn + 1):
            if (fl == i).sum() < 40:
                far[fl == i] = False
    fcore = core
    if 'face_adj' in cfg:                        # 要移動的五官：先在原圖身體裡整個摳出來，移好之後才切掉框（不然移之前被框切掉的缺口會跟著移）
        fcore = np.kron(body.reshape(n, Z, n, Z).mean(axis=(1, 3)) > 0.2, np.ones((Z, Z), bool)) & body
    if cfg.get('hole_clear'):                   # 離框太近的反光不要（貼著框看起來像框破一個白洞）
        near = ndimage.binary_dilation(np.kron(ring | ~bn, np.ones((Z, Z), bool)), iterations=cfg['hole_clear'])
        hl, hn = ndimage.label(holes)
        for i in range(1, hn + 1):
            if (near & (hl == i)).any():
                holes[hl == i] = False
    if cfg.get('hole_only'):                    # 反光只留在這些字母的格子裡（例如身體），落在水晶上的不要
        okc = np.kron(np.array([[ch in cfg['hole_only'] for ch in r] for r in cfg['shape']]), np.ones((Z, Z), bool))
        hl, hn = ndimage.label(holes)
        for i in range(1, hn + 1):
            if not okc[hl == i].all():
                holes[hl == i] = False
    if cfg.get('no_white'):
        holes[:] = False
    fixed = np.zeros_like(holes)
    if cfg.get('holes_fixed'):                   # 反光留在原位，不跟著五官移動
        hl, hn = ndimage.label(holes)
        for i in range(1, hn + 1):
            m = hl == i
            if not ndimage.binary_fill_holes(far | m)[m].all() or not (ndimage.binary_dilation(m, iterations=2) & far).any():
                fixed |= m                      # 沒被五官包住的反光（頭頂反光），眼睛裡的白點還是跟著五官
        holes = holes & ~fixed
    face = ndimage.binary_fill_holes(ndimage.binary_closing(far & fcore & op, iterations=cfg.get('face_close', 1)) | holes) & fcore
    if cfg.get('face_glint'):                   # 眼睛反光沒被眼睛整個包住（缺口朝外）：貼著五官、在這些字母格子裡的淺色小塊也算五官
        okc = np.kron(np.array([[ch in cfg['face_glint'] for ch in r] for r in cfg['shape']]), np.ones((Z, Z), bool))
        lt = (q[..., :3].min(axis=2) > 170) & op & okc
        gl, gn = ndimage.label(lt)
        gedge = np.zeros_like(face)
        for i in range(1, gn + 1):
            m = gl == i
            if m.sum() <= 150 and (ndimage.binary_dilation(m, iterations=2) & face).any():
                gedge |= ndimage.binary_dilation(m, iterations=2) & ~m & ~face   # 反光和眼睛中間的縫補成眼睛的顏色
                face |= m
    fimg, fm = ref, Image.fromarray(face.astype(np.uint8) * 255, 'L')
    if 'face_adj' in cfg:                        # (縮放, dx, dy)，256 px：五官整組離開框
        fs, fdx, fdy = cfg['face_adj']
        ys_, xs_ = np.nonzero(face)
        cx, cy = xs_.mean(), ys_.mean()
        af = (1 / fs, 0, cx - (cx + fdx) / fs, 0, 1 / fs, cy - (cy + fdy) / fs)
        fimg = ref.transform((256, 256), Image.AFFINE, af, Image.BICUBIC)
        fm = fm.transform((256, 256), Image.AFFINE, af, Image.BILINEAR)
        fm = Image.fromarray(((np.asarray(fm) > 127) & core).astype(np.uint8) * 255, 'L')
    big.paste(fimg, (0, 0), fm)
    if fixed.any():
        big.paste(ref, (0, 0), Image.fromarray((fixed & core).astype(np.uint8) * 255, 'L'))
    if cfg.get('face_glint') and gedge.any():
        dk = q[face & ~ndimage.binary_dilation(gedge | (q[..., :3].min(axis=2) > 170), iterations=1)][..., :3]
        big.paste(tuple(int(v) for v in np.median(dk, axis=0)) + (255,), (0, 0), Image.fromarray((gedge & core).astype(np.uint8) * 255, 'L'))
    if cfg.get('sparkle_layer'):                # 額外貼圖層：原圖身體上的白星星，照 256 原樣疊上去（不畫進 32 格）
        wpx = q[..., :3].min(axis=2) > 225
        st = ndimage.binary_fill_holes(nb) & ~nb & ~holes
        sl, sn = ndimage.label(st)
        keep = np.zeros_like(st)
        for i in range(1, sn + 1):
            if 20 <= (sl == i).sum() <= 900 and core[sl == i].all():
                keep |= sl == i
        keep = ndimage.binary_dilation(keep, iterations=1) & wpx & core
        ba = np.asarray(big).copy()
        ba[keep] = WHITE
        big = Image.fromarray(ba, 'RGBA')
    # 鬍鬚：原圖座標（0~1）→ 256，只留在身體＋白框裡
    if 'whiskers' in cfg:
        k = 4

        def stroke(width, col):
            lay = Image.new('RGBA', (256 * k, 256 * k), (0, 0, 0, 0))
            d = ImageDraw.Draw(lay)
            for (u0, v0), (u1, v1) in cfg['whiskers']:
                a_, b_ = (u0 * k, v0 * k), (u1 * k, v1 * k)
                d.line([a_, b_], fill=col, width=round(width))
                for (px, py) in (a_, b_):
                    d.ellipse([px - width / 2, py - width / 2, px + width / 2, py + width / 2], fill=col)
            return lay.resize((256, 256), Image.LANCZOS)
        w = cfg.get('whisker_w', 3) * k
        halo = cfg.get('whisker_halo', 0) * k
        if halo:                                 # 鬍鬚的白框：只畫在身體（含深框）外面
            hl = np.asarray(stroke(w + 2 * halo, WHITE)).copy()
            outside = ~np.kron(bn, np.ones((Z, Z), bool))
            hl[..., 3] = np.where(outside, hl[..., 3], 0)
            hl[..., 3] = np.where(hl[..., 3] > 90, 255, 0).astype(np.uint8)   # 白框邊緣不要半透明
            hl[..., :3] = WHITE[:3]                                          # 縮小時邊緣混到的暗色清掉
            big.alpha_composite(Image.fromarray(hl, 'RGBA'))
        big.alpha_composite(stroke(w, hx(cfg['ring'])))
    return big


# 史萊姆 v3：用較細格子專門畫的（使用者指定）。ow / iw＝白框／深框格數（和 32 格的 2／1 同寬）
HIRES = {
    'slime_mosaic': dict(n=32, ow=2, iw=1, out=0, ring='#1C2470', pal=['#2E62D6'],
                         # 一代史萊姆（SR2 沒有圖示；圖：Slime Rancher 維基的一代圖鑑算圖）。手畫：玻璃身體，上面藍色碎片
                         # （d 深藍、b 藍、s 淺藍、i 靛、c 淡青光），下面綠塊 g/G 包著橘塊 o/O，藍色那幾段框內一圈玻璃邊 w；
                         # 眼睛、「3」嘴照原圖貼在 256（只取很暗的像素）
                         shape=[
                             '................................',
                             '................................',
                             '................................',
                             '............dddiiiii............',
                             '.........dddwwwwwwwwddd.........',
                             '.......ddwwwbbddddddwwwdd.......',
                             '......dwwbbbbbddddbsssswwd......',
                             '.....dwbbbbbbbccccbssssbbwd.....',
                             '....dwbbbbbbbbcccddsssbbbbwd....',
                             '....dwbbbbbbbccccdsssbbbbbwd....',
                             '...dwbbbbbbbbcccdddbbbbbbbiwd...',
                             '...dwsssbbbbccccdgggggggbbiwd...',
                             '..dwsssssbbccgggggggggggggiiwd..',
                             '..dwsssssbbgggggggggggggggiiwd..',
                             '..dwssssbbggggggggggggggggiiwd..',
                             '..dwsssdGgggggggggggggggggdiwd..',
                             '..dwssddGgggggggggggggggggdiwd..',
                             '..dwddddGggggggggoooooogggddwd..',
                             '..dwdddGGggggoooooooooooggddwd..',
                             '..dwdddGGggoooooooooooooogddwd..',
                             '...dwddGGoooooooooooooooogdwd...',
                             '...dwddGGoooooooooooooooogdwd...',
                             '...dwddGGooooooooooooooooddwd...',
                             '....dwdGGooooooooooooooogdwd....',
                             '.....dwGGooooooooooooooggwd.....',
                             '.....dwGgoooooooooooogggwwd.....',
                             '......ddggoooooooOOOOOgwdd......',
                             '........dggOOOOOOggggwdd........',
                             '...........ddddddddddd..........',
                             '................................',
                             '................................',
                             '................................'],
                         letters={'d': '#2E62D6', 'b': '#3D8CEB', 's': '#8EC6F7', 'i': '#3A2E9E', 'c': '#A8EEF5',
                                  'g': '#5BD47A', 'G': '#3DAE52', 'o': '#FFB231', 'O': '#F08A2C', 'w': '#D2F0FF', 'D': '#1C2470'},
                         face_dark=90, face_glint='o', face_open=1, hole_only='cbdio', hole_max=700, hole_clear=4),
    'slime_rad': dict(n=32, ow=2, iw=1, out=0, ring='#0F4325', pal=['#449F4F', '#70E77B'],
                      # 一代史萊姆（圖：Slime Rancher 維基的 SR2 風格圖示）。手畫：圓梯形的綠身體 a，框內一圈淡綠 l，
                      # 左下、右下、左上照原圖鼓起；黃綠眼睛、嘴照原圖貼在 256
                      shape=[
                             '................................',
                             '................................',
                             '................................',
                             '.........aaaaaaaaaaaaaa.........',
                             '........alllllllllllllla........',
                             '......aalllaaaaaaaaaaaalaa......',
                             '.....alllllaalaaaaaaaaaalla.....',
                             '....alaaaaaaaaaaaaaaaaaaaala....',
                             '....alaaaaaaaaaaaaaaaaaaaala....',
                             '...alaaaaaaaaaaaaaaaaaaaaaala...',
                             '...alaaaaaaaaaaaaaaaaaaaaaala...',
                             '..alaaaaaaaaaaaaaaaaaaaaaaaala..',
                             '..alaaaaaaaaaaaaaaaaaaaaaaaala..',
                             '..alaaaaaaaaaaaaaaaaaaaaaaaala..',
                             '..alaaaaaaaaaaaaaaaaaaaaaaaala..',
                             '..alaaaaaaaaaaaaaaaaaaaaaaaala..',
                             '..alaaaaaaaaaaaaaaaaaaaaaaaala..',
                             '..alaaaaaaaaaaaaaaaaaaaaaaaala..',
                             '..alaaaaaaaaaaaaaaaaaaaaaaaala..',
                             '..alaaaaaaaaaaaaaaaaaaaaaaaala..',
                             '..alaaaaaaaaaaaaaaaaaaaaaalala..',
                             '..alaaaaaaaaaaaaaaaaaaaaaaaala..',
                             '..llllaaaaaaaaaaaaaaaaaaallala..',
                             '..lllllalaaaaaaaaaaaaaaaallala..',
                             '...llllaaaaaaaaaaaaaaaaaaaala...',
                             '...llllaaaaaaaaaaaaaaaallllll...',
                             '....llllaaaaaaaaaaaaaaalllll....',
                             '......aallllllllllllllllll......',
                             '........aaaaaaaaaaaaaaaa........',
                             '................................',
                             '................................',
                             '................................'],
                      letters={'a': '#449F4F', 'l': '#70E77B', 'D': '#0F4325'},
                      face_open=1),
    'slime_quantum': dict(n=32, ow=2, iw=1, out=0, ring='#6B3209', pal=['#FFC531', '#FFD163'],
                          # 一代史萊姆（圖：Slime Rancher 維基的 SR2 風格圖示）。手畫：黃色圓頂 a＋淡黃螺旋 b，
                          # 下面脖子、寬殘影帶、細脖子、底部殘影帶連成一塊（沒有浮空的部件）；白眼睛、白點照原圖貼在 256
                          shape=[
                             '................................',
                             '................................',
                             '.........aaaaaaaaaaaaaa.........',
                             '.......aaaaaaaaaaaaaaaabb.......',
                             '.....aaaaaaaaaaaaaaaaaaabba.....',
                             '....aaaaaaaaaaaaaaaaaaaaabba....',
                             '...aaaaaaaaaabbbbbbbaaaaaabaa...',
                             '...aaaaaaaabbbaaaaabbaaaaabba...',
                             '..aaaaaaaaabaaaaaaaabaaaaabbaa..',
                             '..aaaaaaaabbaaaaaaaabbaaaabbaa..',
                             '..aaaaaaaabbaaaaaaabbaaaaabbaa..',
                             '..aaaaaaaabbaaaaabbbaaaaaabbaa..',
                             '..aaaaaaaabbaaaaaaaaaaaaabbaaa..',
                             '..aaaaaaaaabbaaaaaaaaaaabbaaaa..',
                             '..aaaaaaaaaabbaaaaaaaaabbaaaaa..',
                             '..aaaaaaaaaaabbbbaaabbbbaaaaaa..',
                             '..aaaaaaaaaaaaaaaaaaaaaaaaaaaa..',
                             '..aaaaaaaaaaaaaaaaaaaaaaaaaaaa..',
                             '..aaaaaaaaaaaaaaaaaaaaaaaaaaaa..',
                             '..............aaaaaaaaa.........',
                             '...............aaaaaaa..........',
                             '......aaaaaaaaaaaaaaaaaaaaaa....',
                             '.....aaaaaaaaaaaaaaaaaaaaaaaa...',
                             '.....aaaaaaaaaaaaaaaaaaaaaaaa...',
                             '......aaaaaaaaaaaaaaaaaaaaaa....',
                             '................aaa.............',
                             '................aaa.............',
                             '...........aaaaaaaaaaaa.........',
                             '...........aaaaaaaaaaaa.........',
                             '...........aaaaaaaaaaaa.........',
                             '................................',
                             '................................'],
                          letters={'a': '#FFC531', 'b': '#FFD163', 'D': '#6B3209'},
                          face_open=1, hole_max=900, holes_low=True),
    'slime_yolky': dict(n=32, ow=2, iw=1, out=0, ring='#6B5746', pal=['#ECC434', '#FFF3CB', '#F4DB81'],
                        # 手畫：底部的蛋白 w 加寬成扁的橢圓（深框和外面的白框分開），上面是蛋黃 a、下緣淡黃 c；五官往上移一點
                        shape=[
                             '................................',
                             '................................',
                             '................................',
                             '................................',
                             '................................',
                             '................................',
                             '............aaaaaaaa............',
                             '..........aaaaaaaaaaaa..........',
                             '.........aaaaaaaaaaaaaa.........',
                             '........aaaaaaaaaaaaaaaa........',
                             '.......aaaaaaaaaaaaaaaaaa.......',
                             '.......aaaaaaaaaaaaaaaaaa.......',
                             '......aaaaaaaaaaaaaaaaaaaa......',
                             '......aaaaaaaaaaaaaaaaaaaa......',
                             '......aaaaaaaaaaaaaaaaaaaa......',
                             '....wwcaaaaaaaaaaaaaaaaaacww....',
                             '...wwwwcaaaaaaaaaaaaaaaacwwww...',
                             '...wwwwccaaaaaaaaaaaaaaccwwww...',
                             '..wwwwwwccaaaaaaaaaaaaccwwwwww..',
                             '..wwwwwwwcccaaaaaaaacccwwwwwww..',
                             '..wwwwwwwwwccccccccccwwwwwwwww..',
                             '...wwwwwwwwwwccccccwwwwwwwwww...',
                             '...wwwwwwwwwwwwwwwwwwwwwwwwww...',
                             '....wwwwwwwwwwwwwwwwwwwwwwww....',
                             '......wwwwwwwwwwwwwwwwwwww......',
                             '........wwwwwwwwwwwwwwww........',
                             '...........wwwwwwwwww...........',
                             '................................',
                             '................................',
                             '................................',
                             '................................',
                             '................................'],
                        letters={'a': '#ECC434', 'w': '#FFF3CB', 'c': '#F4DB81', 'D': '#6B5746'},
                        face_open=1, face_adj=(0.95, -5, -12), hole_max=900, holes_fixed=True),
    'slime_twin': dict(n=32, ow=2, iw=1, out=0, ring='#08156A', pal=['#398CFC', '#02AAF7', '#EF4355', '#FF5B5A'],
                       # 手畫：圓身體，左藍（外 b、淡藍一圈 c）右紅（a、臉下面淡紅 d），色塊都是平的、分界線平滑；
                       # 左上紅球、右邊藍球各自有框，左上那顆和身體之間留白，右邊那顆疊在身體前面用深框圍住
                       shape=[
                             '................................',
                             '................................',
                             '..aaaaa.........................',
                             '..aaaaaa........................',
                             '..aaaaaa........................',
                             '..aaaaaa........................',
                             '..aaaaa...bbbbbbbbbaa...........',
                             '....aa..bbbbcccccccaaaa.........',
                             '.......bbccccccccccaaaaa........',
                             '......bbccccbbbbbbbaaaaaa.......',
                             '.....bbcccbbbbbbbbaaaaaaaa......',
                             '....bbccbbbbbbbbbaaaaaaaaaa.....',
                             '...bbccbbbbbbbbaaaaaaaaaaaaa....',
                             '...bbcbbbbbbaaaaaaaaaaaaaDDD....',
                             '...bccbbbbbaaaaaaaaaaaaaDbbb....',
                             '..bbcbbbbbaaaaaaaaaaaaaDbbcbb...',
                             '..bbcbbbbbaaaaaaaaaaaaaDbcccb...',
                             '..bbcbbbbbaaaaaaaaaaaaaDbcccb...',
                             '..bbcbbbbbaaaaaaaaaaaaaDbbbbb...',
                             '..bbcbbbbbaaaaaaaaaaaaaaDDDDD...',
                             '..bbcbbbbbaaaaaaaaaaaaaaaaaaa...',
                             '...bccbbbbaaaaaaaaaaaaaaaaaa....',
                             '...bbcbbbbaaaaaaaaaaaaaaaaaa....',
                             '...bbccbbbaaaaaaaaaaaaaaaaaa....',
                             '....bbccbbaaaaaaaaaaaaaaaaa.....',
                             '....bbbccbaaaaaaaaaaaaaaaaa.....',
                             '.....bbbccaaaaaaaaaaaaaaaa......',
                             '......bbbbaaaaaaaaaaaaaaa.......',
                             '........bbbaaaaaaaaaaaa.........',
                             '............aaaaaaa.............',
                             '................................',
                             '................................'],
                       letters={'a': '#EF4355', 'b': '#398CFC', 'c': '#02AAF7', 'd': '#FF5B5A', 'D': '#08156A'},
                       face_open=1, face_local=[(6.2, 10.2, 9.6, 14.2)]),
    'slime_sloomber': dict(n=32, ow=2, iw=1, out=0, ring='#46386B',
                           pal=['#DEAFFF', '#F4A3FC', '#F1CCFF', '#B29FFF', '#76B3FF', '#D6B6FF', '#AFB3FF'],
                           # 手畫：圓頂（藍邊 e、淡紫 d、粉紅臉 b）在後面，前面是圓潤蓬鬆的雲 a（每朵一塊淡色 c）；
                           # 臉後面的粉紫雜點（泡泡）拿掉；白星星不畫進 32 格，改用額外貼圖層照原圖疊在 256
                           shape=[
                             '................................',
                             '................................',
                             '................................',
                             '................................',
                             '..............eeeee.............',
                             '............eeeeeeeeee..........',
                             '...........eeeddddddeee.........',
                             '..........eeddddbbbdddee........',
                             '.........eeddbbbbbbbbddee.......',
                             '........eeddbbbbbbbbbbdde.......',
                             '........edddbbbbbbbbbbbdde......',
                             '.......eeddbbbbbbbbbbbbbde......',
                             '.......eeddbbbbbbbbbbbbbde......',
                             '.......edddbbbbbbbbbbbbbdde.....',
                             '...aaaaedddbbbbbbbbbbbbbdffa....',
                             '..aaaaafdddbbbbbbbbbbbbbfaaaa...',
                             '..aaaaaafdddbbbbbbbbbbbfaaaaa...',
                             '..aaaaaaffdddbbaabbbbbffaaaaa...',
                             '..aaaaffaaffdaaaaaabffaaffaaa...',
                             '...aafcccaaafaaffaafcccaaafa....',
                             '....accccaaaaffaaffccccaaaaa....',
                             '....aacccaaaafaaaaafccaaaaaa....',
                             '....aaaaaaaafaaaaaafaaaaaaaa....',
                             '....aaaaaaaafaaaaaafaaaaaaaa....',
                             '.....aaaaaaaafaaaaafaaaaaaaa....',
                             '.....aaaaaaaaaaaaaaaaaaaaaa.....',
                             '......aaaaaa..aaaa..aaaaaa......',
                             '................................',
                             '................................',
                             '................................',
                             '................................',
                             '................................'],
                           letters={'a': '#DEAFFF', 'b': '#F4A3FC', 'c': '#F1CCFF', 'd': '#B29FFF', 'e': '#76B3FF', 'f': '#C49AEE', 'D': '#46386B'},
                           face_open=1, hole_only='ebd', sparkle_layer=True),   # 星星用額外貼圖層（256）
    'slime_crystal': dict(n=32, ow=2, iw=1, out=0, ring='#180C51', pal=['#5247C2', '#3E3499', '#056DCE', '#08B4EC', '#5DD9FF', '#FFE000', '#FF4221'],
                          # 手畫：厚的水晶（左面亮 e、右面 d、根部 b），互相稍微重疊，外緣一圈黃 g／紅 i；水晶根部在身體上有陰影 s；底部下垂的尖格拿掉
                          shape=[
                             '................................',
                             '................................',
                             '....eeeee......dde...dee........',
                             '....dgggge....dddee.diie........',
                             '....ddeeege...dddeedidie........',
                             '....ddeeeege.ddddeebddie........',
                             '....dddeeeegeddddeeebdie........',
                             '....ddddeeeebddddeeebdie........',
                             '.....ddddeeeebdddeeebbbb..dd....',
                             '......ddddeebbddsbbsbbb..die....',
                             '......ddddebbssssssssssa.die....',
                             '.......ddbbsssaaaaaaaaaaaiie....',
                             '...eeeegbbssaaaaaaaaaaaaasbe....',
                             '..eggggebssaaaaaaaaaaaaaaaa.....',
                             '..dgeeeebsaaaaaaaaaaaaaaaaaa....',
                             '..ddddddssaaaaaaaaaaaaaaaaaa....',
                             '...dbbbdsaaaaaaaaaaaaaaaaaaaa...',
                             '..eeeeessaaaaaaaaaaaaaaaaaaaa...',
                             '..eeeeesaaaaaaaaaaaaaaaaaaaaa...',
                             '..eeeeesaaaaaaaaaaaaaaaaaaaaa...',
                             '..didddsaaaaaaaaaaaaaaaaaaaaa...',
                             '..ddiiiisaaaaaaaaaaaaaaaaaaaa...',
                             '....dddbaaeeesaaaaaaaaaaaaaa....',
                             '.........adeesaaaaaaaaaaaaaa....',
                             '.........dddbsaaaaaaaaaaaaa.....',
                             '..........dassaaaaaaaaaaaa......',
                             '............aaaaaaaaaaaaa.......',
                             '..............aaaaaaaaa.........',
                             '................................',
                             '................................',
                             '................................',
                             '................................'],
                          letters={'a': '#5247C2', 's': '#3E3499', 'b': '#056DCE', 'd': '#08B4EC', 'e': '#5DD9FF', 'g': '#FFE000', 'i': '#FF4221', 'D': '#180C51'},
                          face_open=1, hole_clear=6, hole_only='as'),
    'slime_phosphor': dict(n=32, ow=2, iw=1, out=0, ring='#2B205E', pal=['#787CE1', '#A79FE1', '#F1D399', '#DEDFF4', '#AAACE4'],
                           # 手畫：左右兩片淡色翅膀 p（在身體後面）、兩根捲的淡紫觸角 e；
                           # 五官背後的發光改成平的兩層圓（淡紫 g 一圈、黃 y），不再有漸層雜點
                           shape=[
                             '................................',
                             '..............eee...............',
                             '.............eeee...............',
                             '....eeee.....eeeee........ppp...',
                             '..pDeeee.....eeeeee......ppppp..',
                             '.ppDeeeee......eeee.....pppppp..',
                             '.pppDeeeee......eee....ppppppp..',
                             '.ppppDDeeee.aaaaeee...ppppppp...',
                             '.ppppppDeeeeaaaaeeeaaappppppp...',
                             '..ppppppDeeeeaaaeeeaaaappppp....',
                             '...pppppaaeeaaaaaaaaaaaappp.....',
                             '....pppaaaaaaaaaaaaaaaaapp......',
                             '.....paaaaaaaaaaaaaaaaaaa.......',
                             '......aaaaaaaaaaaaaaaaaaaa......',
                             '.....aaaaaaaaggggggaaaaaaa......',
                             '.....aaaaaaggyyyyyggaaaaaa......',
                             '.....aaaaaagyyyyyyyygaaaaaa.....',
                             '.....aaaaaggyyyyyyyyggaaaaa.....',
                             '.....aaaaagyyyyyyyyyygaaaaa.....',
                             '.....aaaaagyyyyyyyyyygaaaaa.....',
                             '.....aaaaagyyyyyyyyyggaaaaa.....',
                             '.....aaaaaggyyyyyyyyggaaaaa.....',
                             '.....aaaaaggyyyyyyygggaaaa......',
                             '.....aaaaaagggyyyygggaaaaa......',
                             '......aaaaagggggggggaaaaaa......',
                             '......aaaaaaaggggggaaaaaa.......',
                             '.......aaaaaaaaaaaaaaaaa........',
                             '........aaaaaaaaaaaaaaa.........',
                             '...........aaaaaaaaaa...........',
                             '................................',
                             '................................',
                             '................................'],
                           letters={'a': '#787CE1', 'g': '#A79FE1', 'y': '#F1D399', 'p': '#DEDFF4', 'e': '#AAACE4', 'D': '#2B205E'},
                           face_open=1, hole_clear=6),
    'slime_flutter': dict(n=32, ow=2, iw=1, out=0, ring='#68081D', pal=['#E95239', '#FFAA63', '#F75142'],
                          # 手畫：左邊大翅膀＋下方小翅膀＋右邊細翅膀（深藍框 n、紅格 w），兩根觸角 k 2 格寬；
                          # 觸角和翅膀自己的深色當外框；身體 a 加一圈橘邊 e；五官只取臉的範圍，右眼離框 2 格
                          shape=[
                             '................................',
                             '................................',
                             '.......................kk.......',
                             '...............kk......kk.......',
                             '...............kk......kk.nn....',
                             '...............kk.....kk..nn....',
                             '...nnn.........kk.....kk..nwn...',
                             '..nnnnn.........kk....kk..nwn...',
                             '..nwwnnn........kk....kk..nwn...',
                             '..nwnwwwnn.......kk....kk.nnn...',
                             '..nwnnwwwwn......kk....kk.nwn...',
                             '..nwnnwwwwwn......kk...kk.nwn...',
                             '..nnnnnwwwwwn...aakkaaakk.nwn...',
                             '...nwwnnwwwwnnaaeeakkeekkanwn...',
                             '...nwwwnnwwwneeeaaakkaakkeenn...',
                             '...nwwnnnnwneaaaaaakkaaaaaea....',
                             '....nnnwwnnneaaaaaaaaaaaaaaea...',
                             '....nnnwwwneaaaaaaaaaaaaaaaea...',
                             '.....nnnwwneaaaaaaaaaaaaaaaea...',
                             '......nnnnneaaaaaaaaaaaaaaaaea..',
                             '........nnneaaaaaaaaaaaaaaaaea..',
                             '.......nnwneaaaaaaaaaaaaaaaaea..',
                             '.......nwwneaaaaaaaaaaaaaaaea...',
                             '.......nwwneaaaaaaaaaaaaaaaea...',
                             '........nwnneaaaaaaaaaaaaaaea...',
                             '.........nn.aeaaaaaaaaaaaaea....',
                             '.............aeeaaaaaaaaaea.....',
                             '..............aaeeeeeeeeea......',
                             '................aaaaaaaaa.......',
                             '................................',
                             '................................',
                             '................................'],
                          letters={'a': '#E95239', 'e': '#FFAA63', 'w': '#F75142', 'n': '#3C2C63', 'k': '#2E2B3F', 'D': '#68081D'},
                          ring_skip='nk', face_box=(12, 15.5, 29, 22), face_open=1),
    'slime_batty': dict(n=32, ow=2, iw=1, out=0, ring='#120845', pal=['#6537A5', '#522B86', '#42226E'],
                        # 手畫：實心的耳朵（外紫 a、內深 c）和翅膀（b），不中空；兩耳之間留白縫
                        shape=[
                             '................................',
                             '................................',
                             '................................',
                             '................................',
                             '................................',
                             '..bb.........aaaa.aaa...........',
                             '..bbb.......aaaaaDacca..........',
                             '..bbbb.....aacccaDacca..........',
                             '...bbbb...aaccccaDaccca.........',
                             '...bbbbb..aaccccaDaccca.........',
                             '...bbbbbbaacccccaaaccca......b..',
                             '....bbbbaaaccccaaaacccaa....bb..',
                             '.....bbbbaaaaaaaaaaaaaaa..bbbb..',
                             '......bbbaaaaaaaaaaaaaaa.bbbbb..',
                             '.......bbaaaaaaaaaaaaaaaabbbbb..',
                             '.......aaaaaaaaaaaaaaaaabbbbb...',
                             '.......aaaaaaaaaaaaaaaaabbbb....',
                             '.......aaaaaaaaaaaaaaaaaaa......',
                             '.......aaaaaaaaaaaaaaaaaa.......',
                             '.......aaaaaaaaaaaaaaaaaa.......',
                             '.......aaaaaaaaaaaaaaaaaa.......',
                             '.......aaaaaaaaaaaaaaaaaa.......',
                             '........aaaaaaaaaaaaaaaa........',
                             '........aaaaaaaaaaaaaaaa........',
                             '.........aaaaaaaaaaaaaa.........',
                             '...........aaaaaaaaaa...........',
                             '.............aaaaaa.............',
                             '................................',
                             '................................',
                             '................................',
                             '................................',
                             '................................'],
                        letters={'a': '#6537A5', 'b': '#522B86', 'c': '#42226E', 'D': '#120845'}, face_open=1, no_white=True),   # 不要白點
    'slime_rock': dict(n=32, ow=2, iw=1, out=0, ring='#111052', pal=['#4F70C3', '#556170', '#627289', '#7889A2'],
                       # 手畫：五根粗的石刺＋根部兩顆小石（每顆左面亮 d、右面 c、根部陰影 b），不是 1 格細針；底部左右兩顆小石頭
                       shape=[
                             '................................',
                             '................................',
                             '..............cc................',
                             '.............dcc.........dcc....',
                             '............dddcc.......ddcc....',
                             '....dcc.....dddcc.......ddcc....',
                             '....ddcc....dddccc.....dddccc...',
                             '....ddccc..ddddccc....ddddccc...',
                             '...dddcccc.ddddcccc...dddcccc...',
                             '...dddcccccddddcccc..ddddcccc...',
                             '...ddddcccdccddcccddcddddcccc...',
                             '...ddddccddccddcccddccdddcccc...',
                             '...cccdcdddcccbbbdddcccddcccc...',
                             '..cccccbdddccccbbdddcccbbbbdd...',
                             '..dcccbbdddcccbbbdddccbbbbdddc..',
                             '..ddcbbbbbbbbbbbbbbbbbbbbbbddc..',
                             '...dabaaaaaaaaaaaaaaaaaaaabbbc..',
                             '...aaaaaaaaaaaaaaaaaaaaaaaaaa...',
                             '....aaaaaaaaaaaaaaaaaaaaaaaa....',
                             '...aaaaaaaaaaaaaaaaaaaaaaaaa....',
                             '...aaaaaaaaaaaaaaaaaaaaaaaaaa...',
                             '...aaaaaaaaaaaaaaaaaaaaaaaaaa...',
                             '....aaaaaaaaaaaaaaaaaaaaaaaa....',
                             '....aaaaaaaaaaaaaaaaaaacaaaa....',
                             '....aacccaaaaaaaaaaaacccbbaa....',
                             '.....accbbaaaaaaaaaaaccbbbb.....',
                             '......cbbbaaaaaaaaaaacbbbb......',
                             '......bbbaaaaaaaaaaaaabbba......',
                             '...........aaaaaaaaaa...........',
                             '................................',
                             '................................',
                             '................................'],
                       letters={'a': '#4F70C3', 'b': '#556170', 'c': '#627289', 'd': '#7889A2', 'D': '#111052'}, face_open=1, holes_low=True),
    'slime_dervish': dict(n=32, ow=2, iw=1, out=0, ring='#28143A', pal=['#7E4A89', '#817CA1', '#91599F', '#9C98B8', '#683F73'],
                          # 手畫：圓頂＋波浪帶、斜的土星環（左高右低）、底部淺弧（不是柱子）；框照上下左右距離加
                          shape=[
                             '................................',
                             '................................',
                             '................................',
                             '................................',
                             '................................',
                             '.............aaaaaaa............',
                             '...........aaaaaaaaaaa..........',
                             '..........aaaaaaaaaaaaa.........',
                             '.........aaaaaaaaaaaaaaa........',
                             '........aaaaaaaaaaaaaaaa........',
                             '........aaaaaaaaaaaaaaaaa.......',
                             '.......aaaaaaaaaaaaaaaaaa.......',
                             '.......aaaaaaaaaaaaaaaaaaa......',
                             '.......aaaaaaabbbbbbbbaaaa......',
                             '.......bbbbbbbbbaaaabbbbbb......',
                             '......cabbbbbaaaaaaaaaabbb......',
                             '...cccdaabbbbbbbbbbaaaaaaa......',
                             '..cccddbbbbbbbbbbbbbbbbbadcc....',
                             '..cccddbbbbbbbbbbbbbbbbbbbdccc..',
                             '..fccccdddbbbbbbbbbbbbbbbddccc..',
                             '...fccccccdddddddbbbbdddddccccc.',
                             '.....ffccccccccccccccccccccccf..',
                             '.......ffffcccccccccccccccfff...',
                             '.........bbbfffffffffffff.......',
                             '..........bbbbbbbbb.............',
                             '...........bbbbbbb..............',
                             '................................',
                             '................................',
                             '................................',
                             '................................',
                             '................................',
                             '................................'],
                          letters={'a': '#7E4A89', 'b': '#817CA1', 'c': '#91599F', 'd': '#9C98B8', 'f': '#683F73', 'D': '#28143A'},
                          face_open=1),
    'slime_cotton': dict(n=32, ow=2, iw=1, out=0, ring='#63371D',    # 32 格（白 2 深 1），五官照樣貼 256
                         # 手畫身體（照原圖彩色身體逐列描，去掉原圖白邊、鬍鬚）；深框、白框由程式照上下左右距離加
                         shape=[
                             '................................',
                             '................................',
                             '.................LL.....LL......',
                             '...............LLLLL...LLLLL....',
                             '...............LLLLL..LLLLLL....',
                             '..............LLLLLL..LLLLLL....',
                             '..............LLLLLL.LLLLLLL....',
                             '..............LLLLLL.LLLLLLL....',
                             '..............LLLLL.LLLLLLL.....',
                             '..............LLLLL.LLLLLLL.....',
                             '..............LLLLL.LLLLLL......',
                             '..............LLLL.LLLLLLL......',
                             '..............LLLL.LLLLLL.......',
                             '..............LLLL.LLLLL........',
                             '............MMLMMMDMMM..........',
                             '..........MMMMMMMMMMMM..........',
                             '.........MMMMMMMMMMMMMM.........',
                             '.........MMMMMMMMMMMMMMM........',
                             '........MMMMMMMMMMMMMMMM........',
                             '.......MMMMMMMMMMMMMMMMMM.......',
                             '.......MMMMMMMMMMMMMMMMMM.......',
                             '.......MMMMMMMMMMMMMMMMMM.......',
                             '.......MMMMMMMMMMMMMMMMMM.......',
                             '.......MMMMMMMMMMMMMMMMMM.......',
                             '.......MMMMMMMMMMMMMMMMMM.......',
                             '.......MMMMMMMMMMMMMMMMMM.......',
                             '........MMMMMMMMMMMMMMMMM.......',
                             '.........MMMMMMMMMMMMMMM........',
                             '..........MMMMMMMMMMMMM.........',
                             '............MMMMMMMMM...........',
                             '................................',
                             '................................'],
                         letters={'L': '#FFDB94', 'M': '#ECC473', 'H': '#FEF4E2', 'D': '#63371D'},
                         face_adj=(0.95, 11, 2),    # 五官往右 11 px、略縮（照使用者修過的圖）
                         pal=['#ECC473', '#FFDB94', '#FEF4E2'],
                         # 鬍鬚：256 成品座標，從臉頰往外，尾端只留在白框裡
                         # 鬍鬚：32 格的白框不管鬍鬚，鬍鬚在 256 畫，伸出白框的部分自己帶一圈白框
                         whiskers=[((86, 161), (22, 155)), ((86, 173), (26, 189)),
                                   ((185, 156), (236, 150)), ((185, 168), (234, 183))], whisker_w=4, whisker_halo=5),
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


FACE = {   # 圖鑑條目的臉，座標是 16×16 格（x 往右、y 往下）。史萊姆改用 compose256，不在這裡。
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
    if which == 'slimes':               # 史萊姆 v3 規格：32 格身體，白框 2、深框 1（使用者選定，全套一致）
        use_grid(32, 2, 1)
    src = icons(which)
    names = want or list(src)
    res = {}
    for n in names:
        if which == 'slimes' and n in HIRES:
            res[n] = hires(n, src[n][0])
            continue
        smooth = which == 'slimes'          # 史萊姆：16 px 無五官身體 → 256 px，五官照原圖平滑貼上
        im, core = convert(src[n][0], K.get(n, K['default']), which in EYES, noface=smooth, name=n)
        res[n] = TOUCH[n](im, core) if n in TOUCH else im
        if n in FACE:
            res[n] = face(res[n], core, FACE[n])
        if n in FULL:
            res[n] = full(n)
        if smooth and n in TOUCH32:
            res[n] = TOUCH32[n](res[n])
        if smooth:
            res[n] = compose256(res[n], core)
            if n in POST256:
                res[n] = POST256[n](res[n])
    cols = 4
    sheet = Image.new('RGBA', (cols * 360, ((len(res) + cols - 1) // cols) * 150), (52, 54, 64, 255))
    d = ImageDraw.Draw(sheet)
    for i, (n, im) in enumerate(res.items()):
        x, y = (i % cols) * 360, (i // cols) * 150
        r = Image.open(src[n][0]).convert('RGBA')
        r.thumbnail((128, 128))
        sheet.alpha_composite(r, (x, y + 16))
        big = im.size[0] > N                    # 256 px 的史萊姆：放大圖用平滑縮小，小圖照遊戲的最近點取樣
        sheet.alpha_composite(im.resize((128, 128), Image.LANCZOS if big else Image.NEAREST), (x + 134, y + 16))
        sheet.alpha_composite(im.resize((N, N), Image.NEAREST), (x + 270, y + 16))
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
        if locked(p):
            continue
        backup(p)
        if scale != 1:
            im = im.resize((N * scale, N * scale), Image.NEAREST)
        im.save(p)
    print('wrote', len(res))


if __name__ == '__main__':
    main()
