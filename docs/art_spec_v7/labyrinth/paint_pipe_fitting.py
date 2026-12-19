"""迷宮 2x2 水管銅配件（銅蓋、圓格柵、牆面管座、管夾、觀察窗銅框、手輪閥、影子收集器的銅件）的三階黃銅，16x16、環面無縫。
設定卡（2026-12-18 改版，使用者：原本「太雜」、要「再金屬一點」）：
  現實參照：車床拉絲的鑄造黃銅管件。拉絲金屬的特徵是沿加工方向的長條光澤（異向性高光），不是一塊塊的斑點；
  明度對比比石材高：亮帶直逼暖黃白的最亮階，下一列緊貼紅棕暗帶，中間調只佔四成多。
  原版參照：block/copper_block、block/gold_block 的長條反光；色盤取迷宮銅帶（labyrinth_brass_band）那一套，亮部往黃、暗部往紅褐。
  畫法：每列是 1~3 段長游程（6~16 px），只有少數列放亮帶／高光、少數列放暗帶，其餘是固有色；
  第 0~2 列固定是「暗邊、高光、亮」：細的銅條（模型 UV 從貼圖左上角取）會帶一條亮邊，像圓棒的反光。
三張：
  labyrinth_pipe_fitting_light  外緣、凸緣、螺栓、窗框、管夾腳掌（受光的亮帶）
  labyrinth_pipe_fitting        本體圓盤、柵條、管夾銅帶
  labyrinth_pipe_fitting_dark   內凹的階面、螺栓頭
  labyrinth_pipe_fitting_bright 烘焙明暗用：16 邊形朝左上（受光）的斜條"""
import sys
from PIL import Image

# 每張的色階：d 最暗、s 暗、b 固有色、c 微差副色（固有色往亮帶的過渡）、l 亮、h 高光
RAMPS = {   # 2026-12-18 第二版：使用者「反光加強」——高光推到暖黃白、緊貼一條紅棕／紫棕暗帶，中間色約 45%
    'bright': {'d': (120, 62, 44), 's': (176, 116, 64), 'b': (226, 178, 110), 'c': (236, 194, 126), 'l': (248, 220, 158), 'h': (253, 242, 206)},
    'light': {'d': (96, 46, 38), 's': (150, 92, 52), 'b': (206, 152, 88), 'c': (220, 170, 104), 'l': (240, 206, 140), 'h': (252, 238, 196)},
    'base': {'d': (78, 36, 34), 's': (128, 70, 44), 'b': (182, 126, 70), 'c': (198, 144, 84), 'l': (230, 188, 118), 'h': (250, 230, 180)},
    'dark': {'d': (58, 26, 30), 's': (96, 50, 36), 'b': (140, 88, 52), 'c': (156, 102, 62), 'l': (196, 146, 86), 'h': (228, 196, 138)},
}

# 16 列，每列 (色 長度) 游程合計 16。第四版（協調 session 看圖：「一條條等寬亮帶貼暗帶，像木紋或年輪」）：
# 亮線只有 1 px 高、長短不一（3~10 px，斷續錯開），上下兩列都是固有色；暗線也是 1 px、短（3~6 px），不貼著亮線；
# 第 3 列整列固有色（模型的前後面取這一格當單色）
ROWS = [   # 第五版：亮線斷成 3~10 px 的幾段、錯開；只有兩道亮線下方放 1 px 暗線（第 6、12 列）
    'b5 c6 b5', 'b2 l1 h4 l1 b3 h2 l1 b2', 'b16', 'b16', 'c3 b13', 'b9 l1 h5 l1', 'b10 s4 b2', 'c5 b11',
    'h2 l1 b6 l1 h3 b3', 'b16', 'b4 c5 b7', 'b6 l1 h8 l1', 'b7 s3 b6', 'b16', 'c4 b4 c4 b4', 'b3 h3 l1 b9']


def paint(ramp, path):
    im = Image.new('RGBA', (16, 16))
    for y, row in enumerate(ROWS):
        x = 0
        for tok in row.split():
            for _ in range(int(tok[1:])):
                im.putpixel((x, y), ramp[tok[0]] + (255,)); x += 1
        assert x == 16, (path, y, x)
    im.save(path)
    print('wrote', path)


if __name__ == '__main__':
    out = sys.argv[1] if len(sys.argv) > 1 else 'src/main/resources/assets/mcslime/textures/block/'
    paint(RAMPS['bright'], out + 'labyrinth_pipe_fitting_bright.png')   # 烘焙明暗的第四階（受光最多的斜條）
    paint(RAMPS['light'], out + 'labyrinth_pipe_fitting_light.png')
    paint(RAMPS['base'], out + 'labyrinth_pipe_fitting.png')
    paint(RAMPS['dark'], out + 'labyrinth_pipe_fitting_dark.png')
