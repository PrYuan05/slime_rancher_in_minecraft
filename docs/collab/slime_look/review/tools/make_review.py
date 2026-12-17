# 史萊姆外觀審核圖：左 SR2（模型正交四視圖＋16 texel 格線＋圖示＋金像），右我們（trait_look 截圖上疊 SR2 同機位輪廓）。
# 用法：python -I make_review.py <截圖資料夾> <輸出資料夾> [物種,...]
# 量測：SR2 用同一台相機（fov 48×1.1 飛行、腳位置＋1.62 眼高）、比例 s＝0.82 方塊/SR2 單位 × 身體倍率（Pink 正面身體寬校正，#181 身體）。
#       舊版（#174）相機少算飛行的 ×1.1、比例 0.74：SR2 零件尺寸（格）少約 11%，疊圖上下偏約 0.8 格。
#       我們身體靜止時寬比高多約 10%（#181 微扁），改用身體高校正會得 ≈0.74；所以「格」數有 ±5% 的定義差。
#       身體倍率：環境變數 MCSLIME_REVIEW_BODY_SCALE，預設 1.25（BaseSlimeEntity.BODY_SCALE，#181 起）；#181 以前的截圖設 1。
#       我們的輪廓＝截圖減掉「28 隻同角度截圖的逐像素中位數」（＝空背景）。
#       身體內部的補洞（顏色和背景太像時）只補在我們自己輪廓的凸包裡；#174 版整塊補，SR2 身體比我們大的地方
#       （Puddle、Yolky 的裙擺，Batty 身體自帶的耳朵，Gold 的水滴尖）會被當成我們也有。
import sys, os, json
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy import ndimage
import sr2render as R
import species as S

SS, OUT = sys.argv[1], sys.argv[2]
ONLY = sys.argv[3].split(',') if len(sys.argv) > 3 else None
os.makedirs(OUT, exist_ok=True)
ICON = r'C:/Users/hoeyl/Documents/Minecraft Modding/slime_rancher_in_minecraft/sr2_resource/Assets/UI/Textures/IconSlimes'
FONT = 'C:/Windows/Fonts/msjh.ttc'; FONTB = 'C:/Windows/Fonts/msjhbd.ttc'
f14 = ImageFont.truetype(FONT, 14); f16 = ImageFont.truetype(FONT, 16); f20 = ImageFont.truetype(FONTB, 20); f30 = ImageFont.truetype(FONTB, 30)
f12 = ImageFont.truetype(FONT, 12)

W, H = 854, 480
LABEL = os.environ.get('MCSLIME_REVIEW_LABEL', 'main e8809af5')   # 標題上註明截圖是哪個版本
BODY = float(os.environ.get('MCSLIME_REVIEW_BODY_SCALE', '1.25'))   # 史萊姆整體倍率：SR2 跟著放大，「格」仍是身體的 1 texel
# 相機：trait_look 設 fov 48，但拍照的玩家在飛，Minecraft 飛行時 FOV ×1.1 → 實際 52.8°（用固定位置的標記方塊驗證過，殘差 < 1 px）。
FOV, SCALE = 48.0 * 1.1, 0.82 * BODY     # 方塊 / SR2 單位
TEX = BODY / 16                     # 1 格（身體的 1 texel）＝倍率/16 方塊
CAMS = {'front': ((0, -0.9, 2.1), 180, 8), 'q34': ((1.5, -0.55, 1.5), 135, 20), 'side': ((3.0, -0.75, -0.7), 90, 8),
        'back': ((0, -0.5, -3.9), 0, 10), 'top': ((0, 1.4, 1.3), 180, 60)}
VNAME = {'front': '正面', 'q34': '斜前', 'side': '側面（臉朝左）', 'back': '背面', 'top': '上方'}
ALL = list(S.SPECIES)
ZH = dict(pink='粉紅 Pink', honey='蜂蜜 Honey', puddle='水窪 Puddle', tabby='虎斑 Tabby', rock='岩石 Rock', phosphor='磷光 Phosphor',
          cotton='棉花 Cotton', angler='鮟鱇 Angler', batty='蝙蝠 Batty', flutter='蝴蝶 Flutter', ringtail='環尾 Ringtail', boom='爆炸 Boom',
          rad='輻射 Rad', crystal='水晶 Crystal', hunter='獵人 Hunter', fire='火焰 Fire', quantum='量子 Quantum', dervish='旋風 Dervish',
          tangle='藤蔓 Tangle', mosaic='馬賽克 Mosaic', saber='劍齒 Saber', yolky='蛋黃 Yolky', twin='雙子 Twin', sloomber='瞌睡 Sloomber',
          shadow='暗影 Shadow', hyper='亢奮 Hyper', gold='黃金 Gold', lucky='幸運 Lucky')


def shot(sp, v):
    p = os.path.join(SS, f'trait_{sp}_{v}.png')
    return np.asarray(Image.open(p).convert('RGB')).astype(np.int16) if os.path.exists(p) else None


# ---- 背景板：同角度所有物種截圖的逐像素中位數 ----
# 背景：雲會飄，所以每隻用「拍攝時間最近、而且那個像素不是前景」的別隻截圖（物種照列舉順序拍，每隻隔 4.5 秒）。
# 先用中位數粗抓每張的前景（放大 6 像素），再逐像素往前後找最近的乾淨截圖。全被蓋住的像素（身體中心）直接算前景。
BG, COVER = {}, {}
for v in CAMS:
    sps = [sp for sp in ALL if shot(sp, v) is not None]
    stack = np.stack([shot(sp, v) for sp in sps]).astype(np.int16)
    med = np.median(stack, 0)
    fg = np.stack([ndimage.binary_dilation(ndimage.binary_fill_holes(np.abs(stack[i] - med).max(-1) > 40), iterations=8) for i in range(len(sps))])
    cnt = fg.sum(0)
    for i, sp in enumerate(sps):
        COVER[(sp, v)] = (cnt - fg[i]) >= len(sps) - 1   # 其他每一隻都蓋住的像素（身體中心）→ 這隻也算前景
        bg = np.zeros_like(stack[i]); done = np.zeros(fg.shape[1:], bool)
        for k in range(1, len(sps)):
            for j in (i - k, i + k):
                if 0 <= j < len(sps):
                    ok = ~fg[j] & ~done
                    bg[ok] = stack[j][ok]; done |= ok
        bg[~done] = med[~done].astype(np.int16)
        BG[(sp, v)] = bg


def our_mask(sp, v, near):
    """near：SR2 輪廓放大後的範圍；只留跟它相連的前景塊（去掉地平線、遠處的 Largo/Gordo）。"""
    im = shot(sp, v).astype(float); bg = BG[(sp, v)].astype(float)
    d = np.abs(im - bg).max(-1)
    # 影子：比背景暗、色相相同 → 不算
    cs_i = im / (im.sum(-1, keepdims=True) + 1); cs_b = bg / (bg.sum(-1, keepdims=True) + 1)
    ratio = (im.sum(-1) + 1) / (bg.sum(-1) + 1)
    shadow = (np.abs(cs_i - cs_b).max(-1) < 0.03) & (ratio < 0.97) & (ratio > 0.3)
    m = ((d > 28) & ~shadow) | COVER[(sp, v)]
    m = ndimage.binary_opening(m, iterations=1)
    m = ndimage.binary_opening(m, structure=np.ones((7, 1), bool)) | COVER[(sp, v)]   # 去掉地平線那種很扁的橫條
    lab, n = ndimage.label(m)
    if n == 0:
        return m
    hit = np.unique(lab[near & m]); hit = hit[hit > 0]
    m = np.isin(lab, hit)
    return ndimage.binary_fill_holes(m)


def sr2_parts(sp):
    out = []
    for lab, fn, col, M in S.SPECIES[sp]:
        T = R.load(fn)
        if M is not None:
            T = R.xform(T, M)
        out.append((lab, T, col))
    return out


def world(T):   # SR2 → 世界（方塊）；臉朝 +z（正面相機那側）
    return T * SCALE


def px_per_tex(v):
    p = R.mc_camera(*CAMS[v], FOV, W, H)
    c = np.array([[0, 0.45 * BODY, 0]]); a = p(c)[0]; b = p(c + [[TEX, 0, 0]])[0]; b2 = p(c + [[0, TEX, 0]])[0]
    return float(np.hypot(*(b2[:2] - a[:2])))


def contour(mask):
    return mask & ~ndimage.binary_erosion(mask, iterations=1)


def extents(m):
    ys, xs = np.nonzero(m)
    if len(xs) == 0:
        return None
    return xs.min(), xs.max(), ys.min(), ys.max()


def pil(a):
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8))


# ---------- SR2 正交四視圖（含格線） ----------
def ortho_tile(parts, view, size=290):
    allp = np.vstack([T.reshape(-1, 3) for _, T, _ in parts])
    lo, hi = allp.min(0), allp.max(0)
    ctr = (lo + hi) / 2
    if view in ('front', 'back'):
        ext = max(hi[0] - lo[0], hi[1] - lo[1]); c = (0, ctr[1], 0)
    elif view == 'side':
        ext = max(hi[2] - lo[2], hi[1] - lo[1]); c = (0, ctr[1], ctr[2])
    else:
        ext = max(hi[0] - lo[0], hi[2] - lo[2]); c = (0, 0.5, ctr[2])
    ppu = (size - 30) / max(ext, 1.0)
    p = R.ortho_camera(view, ppu, size, size, c)
    img, ids, _ = R.raster([(T, col) for _, T, col in parts], p, size, size)
    a = np.full((size, size, 3), 34.0)
    a[ids >= 0] = img[ids >= 0] * 255
    im = pil(a); d = ImageDraw.Draw(im)
    # 格線：1 格＝SR2 1/(16·0.74)；每 4 格粗線
    tex_sr2 = TEX / SCALE
    org = p(np.array([[0, 0, 0]]))[0]
    step = tex_sr2 * ppu
    for k in range(-40, 41):
        x = org[0] + k * step; y = org[1] - k * step
        col = (90, 90, 90) if k % 4 else (140, 140, 140)
        if 0 <= x < size and view != 'top':
            pass
        if 0 <= x < size:
            d.line([(x, 0), (x, size)], fill=col + (0,), width=1) if k % 4 == 0 else None
        if 0 <= y < size:
            d.line([(0, y), (size, y)], fill=col, width=1) if k % 4 == 0 else None
    # 重畫模型在格線上面（格線只露在空白處）
    arr = np.asarray(im).copy(); arr[ids >= 0] = (img[ids >= 0] * 255).astype(np.uint8)
    im = Image.fromarray(arr); d = ImageDraw.Draw(im)
    if view != 'top':
        d.line([(0, org[1]), (size, org[1])], fill=(255, 255, 255), width=1)   # 地面
    # 零件標籤
    for pid, (lab, T, col) in enumerate(parts):
        if pid == 0:
            continue
        m = ids == pid
        if m.sum() < 6:
            continue
        ys, xs = np.nonzero(m)
        d.text((int(xs.mean()) + 4, int(ys.min()) - 2), lab, font=f12, fill=col, stroke_width=2, stroke_fill=(0, 0, 0))
    d.text((4, 2), {'front': '正面', 'side': '側面（臉朝左）', 'top': '上方（臉朝下）', 'back': '背面'}[view], font=f14, fill=(255, 255, 255))
    d.text((4, size - 18), '粗線＝4 格', font=f12, fill=(170, 170, 170))
    return im


def part_dims(parts):
    """每個零件的世界尺寸（格）：寬 x、高 y、長 z，和頂點最高處離地。"""
    rows = []
    for lab, T, col in parts:
        P = T.reshape(-1, 3) * SCALE / TEX
        lo, hi = P.min(0), P.max(0)
        rows.append((lab, col, hi - lo, lo, hi))
    return rows


# ---------- 透視疊圖 ----------
def hull_fill(m):
    """遮罩的凸包（填滿）。"""
    ys, xs = np.nonzero(m)
    if len(xs) < 3:
        return m
    from scipy.spatial import ConvexHull
    pts = np.c_[xs, ys]
    try:
        h = ConvexHull(pts)
    except Exception:
        return m
    img = Image.new('1', (m.shape[1], m.shape[0]), 0)
    ImageDraw.Draw(img).polygon([(float(pts[i][0]), float(pts[i][1])) for i in h.vertices], fill=1)
    return np.array(img, bool) | m


def persp_tile(sp, v, parts, out_w=400, out_h=300):
    im = shot(sp, v)
    p = R.mc_camera(*CAMS[v], FOV, W, H)
    wp = [(world(T), col) for _, T, col in parts]
    img, ids, _ = R.raster(wp, p, W, H)
    sr2 = ids >= 0
    e = extents(sr2)
    ours = our_mask(sp, v, ndimage.binary_erosion(sr2, iterations=2) if sr2.sum() > 400 else sr2)
    # 身體內部一定有我們的身體（顏色和背景太像時會被誤判成洞），只在邊緣比。
    # 但只補在我們自己輪廓的凸包裡：SR2 身體比我們大的地方（Puddle、Yolky 的寬裙擺，Saber 的洋蔥腰）不能算我們也有。
    ours |= ndimage.binary_erosion(ids == 0, iterations=6) & hull_fill(ours)
    ours = ndimage.binary_fill_holes(ours)
    eo = extents(ours) or e
    # 疊圖：缺（SR2 有、我們沒有）紅；多（我們有、SR2 沒有）黃
    base = im.astype(float)
    miss = sr2 & ~ours; extra = ours & ~sr2
    base[miss] = base[miss] * 0.35 + np.array([255, 40, 40]) * 0.65
    base[extra] = base[extra] * 0.55 + np.array([255, 230, 0]) * 0.45
    x0 = min(e[0], eo[0]) - 25; x1 = max(e[1], eo[1]) + 25; y0 = min(e[2], eo[2]) - 25; y1 = max(e[3], eo[3]) + 20
    cw, ch = x1 - x0, y1 - y0
    sc = min(out_w / cw, (out_h - 50) / ch)
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    X0 = int(max(0, cx - out_w / sc / 2)); Y0 = int(max(0, cy - (out_h - 50) / sc / 2))
    X1 = int(min(W, X0 + out_w / sc)); Y1 = int(min(H, Y0 + (out_h - 50) / sc))
    size = (int((X1 - X0) * sc), int((Y1 - Y0) * sc))
    crop = np.asarray(pil(base[Y0:Y1, X0:X1]).resize(size, Image.NEAREST)).copy()
    idc = np.asarray(Image.fromarray((ids[Y0:Y1, X0:X1] + 1).astype(np.uint8)).resize(size, Image.NEAREST)).astype(int) - 1
    # SR2 各零件輪廓（零件色，2 px），身體輪廓白色
    for pid in range(len(parts)):
        m = idc == pid
        c = ndimage.binary_dilation(m, iterations=1) & ~ndimage.binary_erosion(m, iterations=1)
        crop[c] = (255, 255, 255) if pid == 0 else parts[pid][2]
    tile = Image.new('RGB', (out_w, out_h), (24, 24, 24)); tile.paste(Image.fromarray(crop), (0, 0))
    d = ImageDraw.Draw(tile)
    for pid in range(1, len(parts)):
        ys, xs = np.nonzero(idc == pid)
        if len(xs) > 20:
            d.text((int(xs.max()) + 3, int(ys.min())), 'SR2 ' + parts[pid][0], font=f12, fill=parts[pid][2], stroke_width=2, stroke_fill=(0, 0, 0))
    # 差距（格）：上、左、右、下 四個極值
    ppt = px_per_tex(v)
    dt = (e[2] - eo[2]) / ppt; dl = (e[0] - eo[0]) / ppt; dr = (eo[1] - e[1]) / ppt; db = (eo[3] - e[3]) / ppt
    # 我們比 SR2 多出去為正
    sgn = lambda x: f'{x:+.1f}'
    txt = f'{VNAME[v]}  上{sgn(dt)} 左{sgn(dl)} 右{sgn(dr)} 下{sgn(db)} 格'
    d.text((6, out_h - 46), txt, font=f14, fill=(255, 255, 255))
    a_s, a_o = int(sr2.sum()), int(ours.sum())
    d.text((6, out_h - 24), f'面積 我們/SR2 = {a_o / max(a_s, 1):.2f}　紅＝缺 黃＝多', font=f12, fill=(200, 200, 200))
    return tile, dict(view=v, top=dt, left=dl, right=dr, bottom=db, area=a_o / max(a_s, 1))


def build(sp):
    parts = sr2_parts(sp)
    Wd = 2080
    sheet = Image.new('RGB', (Wd, 1080), (18, 18, 20)); d = ImageDraw.Draw(sheet)
    d.text((16, 10), f'{ZH[sp]}　SR2 vs 我們（{LABEL}）', font=f30, fill=(255, 255, 255))
    d.text((16, 52), '左：SR2 原檔模型正交圖（16 格/方塊，粗線 4 格）＋遊戲圖示＋金像。右：我們實機截圖，疊上 SR2 在同一機位、同一比例的位置（白＝SR2 身體輪廓，彩色＝SR2 各特徵輪廓；紅＝SR2 有我們沒有，黃＝我們多出來）。數字：我們的輪廓比 SR2 多出去幾格（負＝少）。',
           font=f14, fill=(200, 200, 200))
    # 左上：圖示
    ic = None
    for name in ('iconSlime' + sp.capitalize() + '.png',):
        pth = os.path.join(ICON, name)
        if os.path.exists(pth):
            ic = Image.open(pth).convert('RGBA').resize((180, 180))
    x = 16; y = 84
    d.text((x, y), 'SR2 圖示', font=f16, fill=(255, 220, 120))
    if ic:
        bg = Image.new('RGBA', ic.size, (40, 40, 46, 255)); bg.alpha_composite(ic); sheet.paste(bg.convert('RGB'), (x, y + 22))
    else:
        d.text((x, y + 60), '（沒有圖示）', font=f16, fill=(160, 160, 160))
    st = S.STATUE.get(sp)
    if st:
        T = R.load(st); P = T.reshape(-1, 3); c = (P.min(0) + P.max(0)) / 2; ext = (P.max(0) - P.min(0)).max()
        p = R.ortho_camera('front', 170 / ext, 180, 180, c)
        img, ids, _ = R.raster([(T, (230, 190, 70))], p, 180, 180)
        a = np.full((180, 180, 3), 40.0); a[ids >= 0] = img[ids >= 0] * 255
        d.text((x, y + 208), 'SR2 金像（姿勢不同）', font=f12, fill=(255, 220, 120))
        sheet.paste(pil(a).resize((120, 120)), (x + 30, y + 226))
    # SR2 正交四視圖
    ox = 210
    d.text((ox, y), 'SR2 模型（sr2_resource/Assets/Mesh）', font=f16, fill=(255, 220, 120))
    for i, v in enumerate(['front', 'side', 'top', 'back']):
        sheet.paste(ortho_tile(parts, v), (ox + i * 296, y + 22))
    # 零件尺寸表
    tx = ox + 4 * 296 + 10
    d.text((tx, y), 'SR2 零件尺寸（格，1 格＝身體 1 texel）', font=f16, fill=(255, 220, 120))
    yy = y + 26
    d.text((tx, yy), '零件　　　寬 x　高 y　長 z　頂端離地', font=f14, fill=(220, 220, 220)); yy += 22
    for lab, col, sz, lo, hi in part_dims(parts):
        d.text((tx, yy), f'{lab:<6}', font=f14, fill=col)
        d.text((tx + 90, yy), f'{sz[0]:5.1f}  {sz[1]:5.1f}  {sz[2]:5.1f}   {hi[1]:5.1f}', font=f14, fill=(230, 230, 230)); yy += 20
    d.text((tx, yy + 6), f'檔案：', font=f12, fill=(160, 160, 160)); yy += 22
    for lab, fn, col, M in S.SPECIES[sp]:
        note = '' if M is None else ('（整組下移貼地）' if sp in ('puddle', 'yolky') else '（位置照骨架推測）')
        d.text((tx, yy), f'{lab}: {fn}' + note, font=f12, fill=(160, 160, 160)); yy += 16
    # 右：我們 5 個角度
    y2 = 440
    d.text((16, y2), '我們（實機 trait_look 截圖）＋ SR2 同機位疊圖', font=f20, fill=(140, 220, 255))
    meas = []
    for i, v in enumerate(['front', 'q34', 'side', 'back', 'top']):
        if shot(sp, v) is None:
            continue
        tile, m = persp_tile(sp, v, parts)
        sheet.paste(tile, (16 + i * 410, y2 + 30)); meas.append(m)
    # 下：Largo、Gordo 原圖小圖
    y3 = y2 + 345
    d.text((16, y3), '我們的 Largo（左：本種×Pink，右：Pink×本種）與 Gordo（只看，不疊圖）', font=f16, fill=(140, 220, 255))
    for i, v in enumerate(['largo', 'gordo']):
        s = shot(sp, v)
        if s is not None:
            sheet.paste(pil(s).resize((427, 240)), (16 + i * 440, y3 + 26))
    return sheet, meas


if __name__ == '__main__':
    allm = {}
    for sp in (ONLY or ALL):
        sh, meas = build(sp)
        sh.save(os.path.join(OUT, f'review_{sp}.jpg'), quality=90)
        allm[sp] = meas
        print(sp, ' '.join(f"{m['view']}:上{m['top']:+.1f}/左{m['left']:+.1f}/右{m['right']:+.1f}/下{m['bottom']:+.1f}/面積{m['area']:.2f}" for m in meas))
    json.dump(allm, open(os.path.join(OUT, 'measurements.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=1, default=float)
