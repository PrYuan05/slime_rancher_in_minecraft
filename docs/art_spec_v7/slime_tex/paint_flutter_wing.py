"""Flutter 翅膀貼圖（textures/entity/slime/flutter_wing.png，32×48，翅膀正面；背面用同一張）。

Step 0 設定卡
1. 是什麼：Flutter 史萊姆背上的蝴蝶翅膀（Starlight Strand 一帶），一對大翅比身體還大，會拍動。
2. 物理／視覺：薄膜，啞光；深色翅脈把翅膜隔成一格格圓角翅室，前緣一條長翅室，下方小後翅有兩顆圓點。
   遊戲會依面向打光，所以只畫很淡的上亮下暗，不畫左上光源和外框以外的陰影線。
3. 現實參考：帝王蝶（Danaus plexippus）——黑色翅脈＋橘紅翅室；翅室靠翅脈處略深，中間略亮。
4. 原版參考：entity/allay（薄翼的半透明感）、entity/phantom（翼膜色塊），只借「大色塊＋細脈」的比例。

做法：用 SR2 模型 LF_flutterfly_wing_L 的 UV，把 SR2 遮罩 mask_flutterfly.png 投影到翅膀平面（局部座標：往後 back、往上 up），
每格 1/2.61 模組單位（＝32 格寬覆蓋 back -0.75～11.5），再分類上色：
  遮罩黑＝翅脈；黑底上的綠色＝翅脈上的微光；紅→藍漸層＝翅室（紅＝亮橘、藍＝深紅橘）。
用法：python -I paint_flutter_wing.py <sr2 Assets 資料夾> <輸出 png>
"""
import sys, numpy as np
from PIL import Image

sys.path.insert(0, __import__('os').path.dirname(__file__))
from flutter_wing_geom import load_glb  # noqa

ASSETS, OUT = sys.argv[1], sys.argv[2]
B0, B1, U0 = -0.75, 11.5, -4.0
TW, TH = 32, 48
PPU = TW / (B1 - B0)
S = 12 / 0.976          # SR2 單位 → 模組 px（身體直徑 0.976 ＝ 12）

VEIN = [(0x2D, 0x25, 0x42), (0x37, 0x2D, 0x50)]          # 翅脈：深靛藍兩階（交錯成簇）
SHEEN = (0x4A, 0x3B, 0x6C)                               # 翅脈上的微光（遮罩綠）
EDGE = (0x22, 0x1B, 0x33)                                # 外緣 1 格
CELL = [(0xFF, 0x8A, 0x48), (0xF8, 0x6A, 0x3A), (0xEE, 0x55, 0x30), (0xDC, 0x42, 0x2C)]  # 翅室：亮→深


def raster(res):
    P, I, UV, N = load_glb(ASSETS + '/Mesh/LF_flutterfly_wing_L.glb')[0]
    T = np.asarray(Image.open(ASSETS + '/Actor/Material/Slime/Texture/mask_flutterfly.png').convert('RGB')).astype(float) / 255
    W, H = TW * res, TH * res
    out = np.zeros((H, W, 3)); m = np.zeros((H, W), bool)
    for t in I:
        if N[t[0], 0] > 0:
            continue
        A = np.array([[(-P[i, 2] * S - B0) * PPU * res, (TH - (P[i, 1] * S - U0) * PPU) * res] for i in t]); U = UV[t]
        (x0, y0), (x1, y1), (x2, y2) = A
        den = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
        if abs(den) < 1e-9:
            continue
        xs = np.arange(max(int(A[:, 0].min()), 0), min(int(A[:, 0].max()) + 2, W))
        ys = np.arange(max(int(A[:, 1].min()), 0), min(int(A[:, 1].max()) + 2, H))
        if len(xs) == 0 or len(ys) == 0:
            continue
        X, Y = np.meshgrid(xs + 0.5, ys + 0.5)
        l0 = ((y1 - y2) * (X - x2) + (x2 - x1) * (Y - y2)) / den
        l1 = ((y2 - y0) * (X - x2) + (x0 - x2) * (Y - y2)) / den
        l2 = 1 - l0 - l1
        ok = (l0 >= -1e-3) & (l1 >= -1e-3) & (l2 >= -1e-3)
        u = l0 * U[0, 0] + l1 * U[1, 0] + l2 * U[2, 0]; v = l0 * U[0, 1] + l1 * U[1, 1] + l2 * U[2, 1]
        px = np.clip((u * 511).astype(int), 0, 511); py = np.clip(((1 - v) * 511).astype(int), 0, 511)
        sub = out[ys[0]:ys[-1] + 1, xs[0]:xs[-1] + 1]; sm = m[ys[0]:ys[-1] + 1, xs[0]:xs[-1] + 1]
        sub[ok] = T[py[ok], px[ok]]; sm[ok] = True
    return out, m


def main():
    R = 8
    hi, hm = raster(R)
    r, g, b = hi[..., 0], hi[..., 1], hi[..., 2]
    cell = (r + b) > 0.45
    t = np.where(cell, b / np.maximum(r + b, 1e-6), 0)      # 0＝紅（亮）、1＝藍（深）
    img = np.zeros((TH, TW, 4), np.uint8)
    for y in range(TH):
        for x in range(TW):
            blk = (slice(y * R, (y + 1) * R), slice(x * R, (x + 1) * R))
            cov = hm[blk].mean()
            if cov < 0.35:
                continue
            c = cell[blk].mean()
            if c >= 0.5:
                tt = t[blk][cell[blk]].mean()
                k = int(np.clip(tt * 3.2 + 0.25, 0, 3))
                img[y, x, :3] = CELL[k]
            else:
                img[y, x, :3] = SHEEN if g[blk].mean() > 0.45 else VEIN[(x // 2 + y // 3) % 2]
            img[y, x, 3] = 255
    # 外緣 1 格：沒有四鄰的格子
    a = img[..., 3] > 0
    edge = a & ~(np.roll(a, 1, 0) & np.roll(a, -1, 0) & np.roll(a, 1, 1) & np.roll(a, -1, 1))
    img[edge, :3] = EDGE
    # 翅室靠翅脈的一格壓暗一階（像素簇陰影）、離脈最遠的格子提亮一階
    cellpx = np.zeros((TH, TW), bool)
    for k, col in enumerate(CELL):
        cellpx |= np.all(img[..., :3] == col, -1)
    vein_n = ~cellpx & a
    near = cellpx & (np.roll(vein_n, 1, 0) | np.roll(vein_n, -1, 1))       # 上方或右邊貼脈 → 暗一階
    for y, x in zip(*np.nonzero(near)):
        k = [i for i, c in enumerate(CELL) if tuple(img[y, x, :3]) == c][0]
        img[y, x, :3] = CELL[min(3, k + 1)]
    out = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    out.paste(Image.fromarray(img, 'RGBA'), (0, 0))
    out.save(OUT)
    print('saved', OUT, 'coverage', a.mean().round(3))


if __name__ == '__main__':
    main()
