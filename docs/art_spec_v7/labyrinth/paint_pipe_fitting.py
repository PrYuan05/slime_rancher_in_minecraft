"""labyrinth_pipe_fitting.png：迷宮 2x2 水管的銅配件（管口銅蓋、管口圓格柵、牆面管座圓盤）共用的 16x16 舊黃銅。
設定卡：鑄造黃銅管件（法蘭、閥蓋）＋拉絲痕＋角落銅綠；色盤接 labyrinth_brass_block，整體暗一階（舊化）。
模型用原版自動 UV（16 texel/格），所以貼圖要環面無縫。"""
import random, sys
from PIL import Image

PAL = {  # 亮→暗：暖黃高光 → 固有色 → 往紅紫褐的暗部；另有銅綠兩階
    'spec': (239, 215, 154), 'lite': (214, 174, 108), 'base': (184, 134, 80), 'base2': (172, 122, 72), 'base3': (197, 148, 90),
    'shad': (138, 90, 54), 'deep': (100, 60, 42), 'verd': (94, 143, 130), 'verd2': (68, 112, 106),
}
rnd = random.Random(7)
W = 16
g = [['base'] * W for _ in range(W)]
# 微紋理：base2 的橫向拉絲簇（長 3~6，環面）
for k in range(26):
    x, y, n = rnd.randrange(W), rnd.randrange(W), rnd.randint(2, 4)
    for i in range(n): g[y][(x + i) % W] = 'base2' if k % 2 else 'base3'
# 結構：暗部凹痕（橫向 2~4），下方補次暗緩衝，上方補亮邊
for _ in range(7):
    x, y, n = rnd.randrange(W), rnd.randrange(W), rnd.randint(2, 3)
    for i in range(n):
        xx = (x + i) % W
        g[y][xx] = 'deep'
        if g[(y + 1) % W][xx] not in ('deep',): g[(y + 1) % W][xx] = 'shad'
        if g[(y - 1) % W][xx] in ('base', 'base2'): g[(y - 1) % W][xx] = 'shad' if i == n - 1 else 'base2'
# 受光拉絲：lite 長條（3~5），中間托一格 spec
for _ in range(14):
    x, y, n = rnd.randrange(W), rnd.randrange(W), rnd.randint(3, 4)
    if any(g[y][(x + i) % W] in ('deep', 'shad') for i in range(n)): continue
    for i in range(n): g[y][(x + i) % W] = 'lite'
    if n >= 4: g[y][(x + 1) % W] = 'spec'
# 銅綠：兩小塊 2x2（暗格上方）
for _ in range(2):
    x, y = rnd.randrange(W), rnd.randrange(W)
    for dx in range(2):
        for dy in range(2): g[(y + dy) % W][(x + dx) % W] = 'verd2' if dy else 'verd'
im = Image.new('RGBA', (W, W))
for y in range(W):
    for x in range(W): im.putpixel((x, y), PAL[g[y][x]] + (255,))
out = sys.argv[1] if len(sys.argv) > 1 else 'src/main/resources/assets/mcslime/textures/block/labyrinth_pipe_fitting.png'
im.save(out)
print('wrote', out)
