"""SR2 Shadow Plort 收集器（objLabyShadowPlortCollector）的五張 16x16 貼圖，環面無縫。
設定卡（Step 0）：
  1. 是什麼：灰色迷宮裡的 Shadow plort 收集器。灰石鼓座、奶油色底邊，後半是圓頂罩，罩面上是半圓的 Shadow 刻度盤（餵一點亮一格），
     中間一個青色進料口。位在迷宮各區的牆邊，迷宮的冷紫灰環境光。
  2. 物理特性：石座啞光、窄明度、2~6 px 像素簇；刻度盤是深紫琺瑯，亮格是自發光的粉紫；進料口是青色玻璃，亮度高。
  3. 現實參考：雕琢的石灰岩／花崗岩基座；鐘錶的琺瑯錶盤；青色玻璃透鏡。
  4. 原版基準：block/smooth_stone（石面密度）、block/purpur_block（紫色色階數）、block/light_blue_stained_glass（玻璃）。
     模型面是遊戲打光，所以貼圖只畫很淡的上亮下暗，不畫左上光源或外框（工法 G 6）。
色盤：石面接迷宮 pale brick 的冷紫灰（再灰一階），刻度盤接 shadow_sundial_door 的紫。"""
import sys
from PIL import Image

PAL = {
    'stone': {'L': (184, 182, 194), 'B': (166, 164, 178), 'b': (156, 154, 169), 'M': (138, 135, 152), 'D': (118, 114, 133),
              'm': (160, 158, 172)},
    'trim': {'L': (238, 230, 210), 'B': (224, 214, 192), 'b': (214, 203, 181), 'M': (196, 184, 162), 'D': (176, 163, 142),
             'm': (219, 209, 187)},
    'dial': {'L': (88, 70, 116), 'B': (68, 52, 94), 'b': (60, 45, 85), 'M': (50, 37, 73), 'D': (40, 29, 61),
             'm': (64, 48, 89)},
    'dial_lit': {'L': (246, 204, 255), 'B': (222, 160, 244), 'b': (210, 144, 238), 'M': (190, 118, 226), 'D': (168, 96, 210),
                 'm': (216, 152, 241)},
    'port': {'L': (196, 248, 252), 'B': (120, 218, 236), 'b': (104, 206, 230), 'M': (78, 186, 216), 'D': (56, 158, 194),
             'm': (112, 212, 233)},
}

# 每列 (色, 長度) 的游程，長度合計 16；相鄰列的接縫錯開，主色 B 每列交替一段換成微差色 m
ROWS = [
    'B5 L3 B4 b4', 'b3 B6 L3 B4', 'B4 b4 B5 M3', 'L2 B5 b3 B6', 'B3 b5 B4 L4', 'b4 B4 M2 B6',
    'B6 L4 B3 b3', 'M3 B5 b4 B4', 'B4 b3 L4 B5', 'b2 B6 b4 B4', 'B5 M2 B5 L4', 'L3 B4 b5 B4',
    'B4 L2 B6 b4', 'b5 B4 M3 B4', 'B3 b4 B5 D2 B2', 'B6 b3 L3 B4']


def paint(pal, path):
    im = Image.new('RGBA', (16, 16))
    for y, row in enumerate(ROWS):
        x, k = 0, 0
        for tok in row.split():
            c, n = tok[0], int(tok[1:])
            if c == 'B':
                k += 1
                if (k + y) % 2 == 0: c = 'm'
            for _ in range(n):
                im.putpixel((x, y), pal[c] + (255,)); x += 1
        assert x == 16, (path, y)
    im.save(path)
    print('wrote', path)


if __name__ == '__main__':
    out = sys.argv[1] if len(sys.argv) > 1 else 'src/main/resources/assets/mcslime/textures/block/'
    for name, pal in PAL.items():
        paint(pal, out + 'shadow_collector_' + name + '.png')
