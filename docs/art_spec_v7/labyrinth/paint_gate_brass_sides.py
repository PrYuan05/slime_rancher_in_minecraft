"""水閘黃銅的側面貼圖 labyrinth_gate_brass_sides.png（64x64，4x4 格、每格 16x16）。

使用者 2026-12-19：「水閘側面也加材質」（手輪閥的側面上一輪已經加了，水閘的側面還是一面一個顏色）。

Step 0 設定卡
1. 是什麼：灰色迷宮水道的長方形水閘（SR2 labyWater_gate01），黃銅雕花板，厚 12 px，貼在牆上、整片上下移動。
   側面 = 雕花每一根條的厚度那一面（洞的內緣、外框的四邊），正面維持整張單色（疊在同一平面，skill G-2 1-2 A）。
2. 特性：拉絲黃銅，金屬。側面是窄長的邊，紋理沿長邊方向拉（skill G 第 6 點：細長元素的紋理沿長軸）：
   - 沿長邊的 1x3~1x6 亮／暗短紋，亮的格子加幾條 1 px 高光、暗的格子加幾條深紋；可以沿長邊無縫接（長邊方向 mod 16）；
   - 沿厚度（深度）的明暗：最前緣那一列亮（像倒角），往牆那邊越來越暗（積灰、背光）；
   - 不畫單點雜點；每格收斂成 7 階（往相鄰色階內插，亮往黃、暗往紅褐，和手輪閥同一套 paint_brass_tones.toward）。
3. 現實參考：拉絲黃銅板的切邊（沿板邊方向的拉絲、前緣倒角反光）、老黃銅靠牆那側積暗。
4. 原版基準：block/gold_block（金屬色階跨度）、block/copper_block（平整金屬面）；色階和 labyrinth_brass_tones 一樣。

格子：第 0 列（格 0～3）＝亮邊、亮面、固有色、暗面四個色階，拉絲橫向（u 沿長邊、v 是深度）——給 up／down 面；
第 1 列（格 4～7）＝同樣四格轉置（u 是深度、v 沿長邊）——給 east／west 面（PartModel 不讀面的 rotation，所以另畫一份）。
深度：第 r 列（轉置格是第 r 欄）= 真實 z + 16。斜條 z -12..0 -> 第 4～15 列，亮邊壓條 z -14..-12 -> 第 2～3 列，
填塊 z -10..0 -> 第 6～15 列。其他格是固有色。
用法：python -I docs/art_spec_v7/labyrinth/paint_gate_brass_sides.py src/main/resources/assets/mcslime/textures/block/labyrinth_gate_brass_sides.png
"""
import os, sys, random
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))           # python -I 不會自己加腳本目錄
from paint_brass_tones import TONES, LEVELS, toward

# 每一列（深度）的明暗：第 2 列亮邊壓條前緣、第 4 列斜條前緣（倒角），往後到牆（第 15 列）越來越暗
DEPTH = [0.0, 0.0, 0.35, 0.1, 0.4, 0.2, 0.1, 0.05, 0.0, -0.05, -0.1, -0.15, -0.2, -0.25, -0.35, -0.45]
SIDE_TONES = 4                                                         # 亮邊、亮面、固有色、暗面（側面不會取到凹處）


def tile(k, rnd):
    """一格 16x16 的值（列 = 深度、欄 = 沿長邊），回傳 [列][欄] 的 RGB。"""
    t = [[DEPTH[y]] * 16 for y in range(16)]
    for y in range(16):                                                # 拉絲：每列 1~2 段 3~6 px，沿長邊可以接回來（mod 16）
        for _ in range(rnd.choice((1, 2, 2))):
            L = rnd.randint(3, 6); x0 = rnd.randint(0, 15); f = rnd.choice((0.3, -0.3))
            for x in range(x0, x0 + L): t[y][x % 16] += f
    for _ in range(4):                                                 # 1 px 高的高光（亮的格子）或深紋（暗的格子）
        L = rnd.randint(3, 5); x0 = rnd.randint(0, 15); y = rnd.randint(4, 15)
        for x in range(x0, x0 + L): t[y][x % 16] += 0.6 if k <= 1 else -0.5 if k >= 3 else rnd.choice((0.5, -0.4))
    return [[toward(k, min(LEVELS, key=lambda v: abs(v - t[y][x]))) for x in range(16)] for y in range(16)]


def main(out):
    img = Image.new('RGB', (64, 64), TONES[2])
    px = img.load()
    rnd = random.Random(20261219)
    for k in range(SIDE_TONES):
        t = tile(k, rnd)
        for y in range(16):
            for x in range(16):
                px[k * 16 + x, y] = t[y][x]                            # 第 0 列：橫向拉絲
                px[k * 16 + y, 16 + x] = t[y][x]                       # 第 1 列：轉置（直向拉絲，深度在欄）
    img.save(out)


if __name__ == '__main__':
    main(sys.argv[1])
