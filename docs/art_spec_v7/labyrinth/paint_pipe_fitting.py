"""迷宮 2x2 水管銅配件（銅蓋、圓格柵、牆面管座、管夾、觀察窗銅框、手輪閥、影子收集器的銅件）的三階黃銅，16x16、環面無縫。
設定卡（2026-12-18 改版，使用者：原本「太雜」、要「再金屬一點」）：
  現實參照：車床拉絲的鑄造黃銅管件。拉絲金屬的特徵是沿加工方向的長條光澤（異向性高光），不是一塊塊的斑點；
  明度對比比石材高（亮帶直逼最亮階，緊貼暗帶），大面積是中間調。
  原版參照：block/copper_block、block/gold_block 的長條反光；色盤取迷宮銅帶（labyrinth_brass_band）那一套，亮部往黃、暗部往紅褐。
  畫法：每列是 1~3 段長游程（6~16 px），只有少數列放亮帶／高光、少數列放暗帶，其餘是固有色；
  第 0~2 列固定是「暗邊、高光、亮」：細的銅條（模型 UV 從貼圖左上角取）會帶一條亮邊，像圓棒的反光。
三張：
  labyrinth_pipe_fitting_light  外緣、凸緣、螺栓、窗框、管夾腳掌（受光的亮帶）
  labyrinth_pipe_fitting        本體圓盤、柵條、管夾銅帶
  labyrinth_pipe_fitting_dark   內凹的階面、螺栓頭"""
import sys
from PIL import Image

# 每張的色階：d 最暗、s 暗、b 固有色、c 微差副色（固有色往亮帶的過渡）、l 亮、h 高光
RAMPS = {
    'light': {'d': (140, 88, 56), 's': (172, 118, 70), 'b': (198, 148, 88), 'c': (209, 163, 102), 'l': (226, 186, 122), 'h': (247, 226, 170)},
    'base': {'d': (118, 66, 46), 's': (148, 96, 58), 'b': (176, 124, 72), 'c': (190, 141, 84), 'l': (212, 166, 102), 'h': (240, 212, 150)},
    'dark': {'d': (88, 44, 34), 's': (112, 64, 42), 'b': (138, 88, 56), 'c': (150, 100, 62), 'l': (168, 118, 72), 'h': (198, 152, 94)},
}

# 16 列，每列 (色 長度) 游程合計 16；長條拉絲，亮帶與暗帶錯開
ROWS = [
    's3 b13', 'l5 h4 l7', 'c2 l9 c2 b3', 'b7 c5 b4', 'b6 s7 b3', 's2 b11 s3', 'b8 c1 l6 c1', 'b2 c1 l4 h3 l2 c1 b3',
    'c4 b12', 's5 b8 s3', 'b9 s1 d4 s1 b1', 'b9 c6 b1', 'l7 c6 l3', 'c2 l10 c2 b2', 'b5 s6 b5', 'b8 s8']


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
    paint(RAMPS['light'], out + 'labyrinth_pipe_fitting_light.png')
    paint(RAMPS['base'], out + 'labyrinth_pipe_fitting.png')
    paint(RAMPS['dark'], out + 'labyrinth_pipe_fitting_dark.png')
