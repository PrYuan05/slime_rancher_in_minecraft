"""Boom 史萊姆：裂紋改成平滑細線（審核 P2「裂紋還是像素階梯狀；SR2 是平滑彎曲的細線」）。

材質卡（Step 0）
1. 是什麼：Boom Slime 身體，紅色果凍上有一圈圈發亮的黃色裂紋（快爆炸的熔岩殼）。
2. 特性：裂紋是硬邊亮黃細線（使用者：不要漸變），旁邊一點橘色焦邊；底色平滑紅。
3. 現實參照：熔岩冷卻殼的龜裂紋（pahoehoe 表面裂縫）——裂縫是連續彎曲的細線，不是方塊階梯。
4. 原版參照：entity/creeper 的身體 box UV（只借 box UV 的分面方式）；史萊姆身體是平滑果凍材質，不受 16 texel／格限制。

做法：保留使用者選的 Antigravity 裂紋圖樣（64×64 原圖），每個外殼面先拼回 12×12（外圈取 FRAME、內部取 FULL），
放大 4 倍後把裂紋／焦邊遮罩做高斯平滑再取門檻（邊緣仍是硬邊，只是階梯變成平滑曲線），寫成 256×256。
SlimeBodyMesh 的 UV 是除以 64 的正規化座標，所以換成 256×256 對位不變。
Run: python -I smooth_boom_cracks.py <in 64x64.png> <out 256x256.png>
"""
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

S = 4
SHELL_FRAME = [(0, 0), (12, 0), (24, 0), (36, 0), (48, 0), (0, 24)]
SHELL_FULL = [(1, 13), (13, 13), (25, 13), (37, 13), (49, 13), (13, 25)]
CRACK = np.array([248, 216, 80])
EMBER = np.array([241, 77, 49])


def near(a, c, tol=40):
    return np.abs(a[..., :3].astype(int) - c).sum(-1) < tol


def blur_mask(m, sigma, thr):
    im = Image.fromarray((m * 255).astype(np.uint8)).resize((m.shape[1] * S, m.shape[0] * S), Image.NEAREST)
    im = im.filter(ImageFilter.GaussianBlur(sigma))
    return np.asarray(im) / 255.0 > thr


def crack_lines(m, width=3.6, sigma=1.4, thr=0.5):
    """裂紋像素中心 → 相鄰（4 鄰＋沒有 4 鄰轉角的斜鄰）連線，畫成 1 texel 寬的線，再輕微平滑轉角。"""
    h, w = m.shape
    im = Image.new("L", (w * S, h * S), 0)
    d = ImageDraw.Draw(im)
    c = lambda x, y: ((x + 0.5) * S - 0.5, (y + 0.5) * S - 0.5)
    for y, x in zip(*np.where(m)):
        r = width / 2
        d.ellipse([c(x, y)[0] - r, c(x, y)[1] - r, c(x, y)[0] + r, c(x, y)[1] + r], fill=255)
        for dx, dy in ((1, 0), (0, 1), (1, 1), (-1, 1)):
            X, Y = x + dx, y + dy
            if not (0 <= X < w and 0 <= Y < h and m[Y, X]):
                continue
            if dx and dy and (m[y, X] or m[Y, x]):   # 已經由 4 鄰的 L 形連起來，不再加斜線（避免三角形實心角）
                continue
            d.line([c(x, y), c(X, Y)], fill=255, width=int(round(width)))
    im = im.filter(ImageFilter.GaussianBlur(sigma))
    return np.asarray(im) / 255.0 > thr


def main(src, dst):
    a = np.asarray(Image.open(src).convert("RGBA")).copy()
    out = np.asarray(Image.fromarray(a).resize((64 * S, 64 * S), Image.NEAREST)).copy()
    for (fu, fv), (cu, cv) in zip(SHELL_FRAME, SHELL_FULL):
        face = a[fv:fv + 12, fu:fu + 12].copy()
        face[1:11, 1:11] = a[cv:cv + 10, cu:cu + 10]
        crack = near(face, CRACK)
        ember = near(face, EMBER, 30) & ~crack
        # 底色：裂紋／焦邊位置用周圍紅色補，再平滑放大
        base = face[..., :3].astype(float)
        red = ~(crack | ember)
        fill = base.copy()
        for y, x in zip(*np.where(~red)):
            ys, xs = slice(max(0, y - 2), y + 3), slice(max(0, x - 2), x + 3)
            nb = red[ys, xs]
            fill[y, x] = base[ys, xs][nb].mean(0) if nb.any() else base[red].mean(0)
        big = np.asarray(Image.fromarray(fill.astype(np.uint8)).resize((12 * S, 12 * S), Image.BILINEAR)).astype(float)
        em = blur_mask(ember, 2.4, 0.45)
        cr = crack_lines(crack)
        em |= crack_lines(crack, 7.0, 1.6, 0.5) & blur_mask(ember, 3.2, 0.2)
        big[em] = EMBER
        big[cr] = CRACK
        rgba = np.zeros((12 * S, 12 * S, 4), np.uint8)
        rgba[..., :3] = big.astype(np.uint8)
        alpha = np.asarray(Image.fromarray(face[..., 3]).resize((12 * S, 12 * S), Image.NEAREST))
        rgba[..., 3] = alpha
        rgba[cr, 3] = 235
        out[fv * S:(fv + 12) * S, fu * S:(fu + 12) * S] = rgba
        out[cv * S:(cv + 10) * S, cu * S:(cu + 10) * S] = rgba[S:11 * S, S:11 * S]
    Image.fromarray(out, "RGBA").save(dst)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
