"""迷宮 2x2 水管銅配件（管口銅蓋、管口圓格柵、牆面管座圓盤）的三階黃銅，16x16、環面無縫。
設定卡：鑄造黃銅管件（法蘭、閥蓋），亮面拋光、沿長邊的拉絲光澤；色盤就是迷宮黃銅方塊（labyrinth_brass_block）那一套，
不另調色。三張分給配件的不同圈（gen_pipe_fittings.py）：
  labyrinth_pipe_fitting_light  外緣、凸緣、螺栓、套環、頂凸（受光的亮帶和高光）
  labyrinth_pipe_fitting        本體圓盤、柵條
  labyrinth_pipe_fitting_dark   內凹的階面（目前沒用到時也留著做陰影帶）
所以亮帶沿著圓周走（每一圈一種亮度），貼圖本身只用 2~6 px 的橫向像素簇，不加隨機雜點。"""
import sys
from PIL import Image

C = {'S': (247, 230, 178), 'L': (230, 192, 129), 'B': (209, 162, 100), 'b': (199, 148, 90),
     'M': (173, 120, 73), 'm': (163, 108, 65), 'D': (128, 73, 48),
     # 微差副色（ΔLum ≈ 0.03，打散大面積同色）：亮面、本體、暗面各一
     'l': (221, 180, 117), 'c': (216, 171, 109), 'n': (168, 114, 69)}

MICRO = {'L': 'l', 'B': 'c', 'M': 'n'}

# 每張 16 列，每列用 (長度, 色) 的游程寫，長度合計 16；相鄰列的接縫錯開，讓簇是 2~6 px 的橫條
LIGHT = [
    'L4 B2 L5 S3 L2', 'L6 S4 L3 B3', 'B3 L5 B2 L6', 'L2 S3 L6 B3 L2', 'L5 B3 L4 S2 L2', 'L3 B4 L6 B3',
    'S2 L5 B3 L4 S2', 'L6 B2 L3 B5', 'B4 L4 S3 L5', 'L3 S2 L5 B4 L2', 'L5 B4 L3 S2 L2', 'B2 L6 B3 L5',
    'L4 S4 L4 B4', 'L2 B5 L6 B3', 'S3 L5 B2 L6', 'L6 B4 L2 S2 L2']
BASE = [
    'B5 L3 B4 b4', 'b3 B6 L3 B4', 'B4 b4 B5 M3', 'L2 B5 b3 B6', 'B3 b5 B4 L4', 'b4 B4 M2 B6',
    'B6 L4 B3 b3', 'M3 B5 b4 B4', 'B4 b3 L4 B5', 'b2 B6 b4 B4', 'B5 M2 B5 L4', 'L3 B4 b5 B4',
    'B4 L2 B6 b4', 'b5 B4 L3 B4', 'B3 b4 B5 M2 B2', 'B6 b3 L3 B4']
DARK = [
    'M5 m3 M4 b4', 'm4 M6 m3 M3', 'M3 D2 M5 m6', 'b3 M5 m4 M4', 'M4 m5 M3 D2 M2', 'm3 M4 b3 M6',
    'M6 m4 D3 M3', 'D2 M5 m5 M4', 'M4 b3 M5 m4', 'm5 M4 m3 M4', 'M3 D3 M6 m4', 'b2 M5 m5 M4',
    'M5 m4 M3 b4', 'm4 M3 D2 M7', 'M4 m5 M4 b3', 'D3 M5 m4 M4']


def paint(rows, path, main):
    im = Image.new('RGBA', (16, 16))
    for y, row in enumerate(rows):
        x = 0
        k = 0
        for tok in row.split():
            if tok[0] == main:   # 主色的游程，每列交替一段換成微差副色（列與列錯開）
                k += 1
                if (k + y) % 2 == 0: tok = MICRO[main] + tok[1:]
            n = int(tok[1:])
            for _ in range(n):
                im.putpixel((x, y), C[tok[0]] + (255,)); x += 1
        assert x == 16, (path, y, x)
    im.save(path)
    print('wrote', path)


if __name__ == '__main__':
    out = sys.argv[1] if len(sys.argv) > 1 else 'src/main/resources/assets/mcslime/textures/block/'
    paint(LIGHT, out + 'labyrinth_pipe_fitting_light.png', 'L')
    paint(BASE, out + 'labyrinth_pipe_fitting.png', 'B')
    paint(DARK, out + 'labyrinth_pipe_fitting_dark.png', 'M')
