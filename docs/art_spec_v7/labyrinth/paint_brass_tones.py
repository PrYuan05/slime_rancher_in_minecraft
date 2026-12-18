"""迷宮黃銅的色階圖 labyrinth_brass_tones.png（64x64，4x4 格、每格 16x16 一個色階）。

Step 0 設定卡
1. 是什麼：灰色迷宮水道的黃銅配件（手輪閥、水閘的斜條與框），藍紫色的暗環境光。
2. 特性：拉絲黃銅，金屬 -> 面與面之間明度差大；每一面本身只有很淡的水平拉絲紋（1x3~1x6 的像素簇，±4% 明度），
   不畫雜點（使用者嫌管線配件「太雜」）。明暗由模型上每一面取哪一格色階決定（使用者：「缺乏陰影變化」）。
3. 現實參考：拉絲黃銅的閥門手輪、老黃銅凹處積暗。
4. 原版基準：block/gold_block（金屬色階跨度）、block/copper_block（平整金屬面）。
色階（色相偏移：亮往黃、暗往紅褐）：0 亮邊、1 亮面、2 固有色、3 暗面、4 凹處最暗。
第 8～12 格是 0～4 同樣的色階、整格同一色不畫拉絲（skill G-2：疊在同一平面的正面取整張單色，遠處 mipmap 也同色），
其餘格是固有色。
另外寫五張 16x16 整張單色的 labyrinth_brass_flat_<hi|light|mid|dark|deep>.png（skill G-2 1-2 的 A 做法：疊在同一
平面的面只能用整張單色的貼圖）。
"""
import os, sys, random
from PIL import Image

TONES = [(246, 222, 152), (230, 190, 120), (206, 156, 94), (160, 106, 66), (104, 64, 50)]
FLAT_NAMES = ('hi', 'light', 'mid', 'dark', 'deep')


def main(out):
    img = Image.new('RGB', (64, 64))
    px = img.load()
    rnd = random.Random(20261218)
    for k in range(16):
        base = TONES[k] if k < len(TONES) else TONES[k - 8] if 8 <= k < 8 + len(TONES) else TONES[2]
        tx, ty = (k % 4) * 16, (k // 4) * 16
        for y in range(16):
            for x in range(16): px[tx + x, ty + y] = base
        if 8 <= k < 8 + len(TONES): continue        # 單色格
        # 拉絲：每列 1~2 段 3~6 px 的亮或暗短紋（不碰左上角那格）
        for y in range(16):
            for _ in range(rnd.choice((1, 1, 2))):
                L = rnd.randint(3, 6); x0 = rnd.randint(0, 16 - L)
                f = rnd.choice((0.96, 1.04))
                for x in range(x0, x0 + L):
                    if x == 0 and y == 0: continue
                    px[tx + x, ty + y] = tuple(max(0, min(255, round(c * f))) for c in base)
    img.save(out)
    for name, c in zip(FLAT_NAMES, TONES):
        Image.new('RGB', (16, 16), c).save(os.path.join(os.path.dirname(out), f'labyrinth_brass_flat_{name}.png'))


if __name__ == '__main__':
    main(sys.argv[1])
