"""迷宮黃銅的色階圖 labyrinth_brass_tones.png（64x64，4x4 格、每格 16x16 一個色階）。

Step 0 設定卡
1. 是什麼：灰色迷宮水道的黃銅配件（手輪閥、水閘的斜條與框），藍紫色的暗環境光。
2. 特性：拉絲黃銅，金屬 -> 面與面之間明度差大（明暗由模型上每一面取哪一格色階決定，使用者：「缺乏陰影變化」）。
   側面（第 0～4 格，只給手輪閥用）要看得出材質（使用者 2026-12-19：「側面要調一下材質現在太平了」）：
   - 車床拉絲：水平的 1x3~1x6 亮／暗短紋（沿圓周方向），亮的格子加幾條 1 px 高光、暗的格子加幾條深紋；
   - 沿軸向的明暗：格子的列對應模型的高度（v = 16 - y），圓鼓（y 0~8 -> 第 8～15 列）前緣亮、往牆那邊暗；
     薄的層（2 px 高：第 3-4、5-6 列）前面那列亮、後面那列暗，像倒角；
   - 不畫單點雜點（使用者嫌管線配件「太雜」）；每格收斂成 7 階（往相鄰色階內插，亮往黃、暗往紅褐）。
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

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from materials import ints, tones  # noqa: E402

LIGHTER, *TONES, DARKER = ints(tones('brass'))[::-1]   # materials.json，由亮到暗；LIGHTER、DARKER 是最亮、最暗那格再往外內插的端點
FLAT_NAMES = ('hi', 'light', 'mid', 'dark', 'deep')

LEVELS = (-0.6, -0.4, -0.2, 0.0, 0.2, 0.4, 0.6)       # 每格 7 階：往相鄰色階走的比例
# 每一列沿軸向的明暗（列 = 16 - 模型高度 y）：第 2 列頂蓋、3-4 圓頂小層、5-6 圓頂大層、7 亮帶、8~15 圓鼓（前緣到牆）
ROW = [0.0, 0.0, 0.15, 0.25, -0.2, 0.25, -0.2, 0.15, 0.35, 0.2, 0.1, 0.0, -0.1, -0.2, -0.3, -0.45]


def toward(k, q):
    """第 k 個色階往亮（q > 0，往上一階）或往暗（q < 0，往下一階）走 |q| 的比例。"""
    c = TONES[k]
    o = (TONES[k - 1] if k > 0 else LIGHTER) if q > 0 else (TONES[k + 1] if k + 1 < len(TONES) else DARKER)
    return tuple(round(a + (b - a) * abs(q)) for a, b in zip(c, o))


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
        if k >= len(TONES): continue                 # 其餘格：固有色
        t = [[ROW[y]] * 16 for y in range(16)]
        # 拉絲：每列 1~2 段 3~6 px 的亮或暗短紋
        for y in range(16):
            for _ in range(rnd.choice((1, 2, 2))):
                L = rnd.randint(3, 6); x0 = rnd.randint(0, 16 - L); f = rnd.choice((0.3, -0.3))
                for x in range(x0, x0 + L): t[y][x] += f
        # 高光（亮的三格）或深紋（暗的三格）：1 px 高、3~5 px 長
        for _ in range(4):
            L = rnd.randint(3, 5); x0 = rnd.randint(0, 16 - L); y = rnd.randint(0, 15)
            for x in range(x0, x0 + L): t[y][x] += 0.6 if k <= 1 else -0.5 if k >= 3 else rnd.choice((0.5, -0.4))
        for y in range(16):
            for x in range(16):
                q = min(LEVELS, key=lambda v: abs(v - t[y][x]))
                px[tx + x, ty + y] = toward(k, q)
    img.save(out)
    for name, c in zip(FLAT_NAMES, TONES):
        Image.new('RGB', (16, 16), c).save(os.path.join(os.path.dirname(out), f'labyrinth_brass_flat_{name}.png'))


if __name__ == '__main__':
    main(sys.argv[1])
