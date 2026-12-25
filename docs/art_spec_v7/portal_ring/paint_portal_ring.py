"""傳送門石環的三張貼圖：python -I paint_portal_ring.py [輸出資料夾]

設定卡
1. 這是什麼：主世界各區之間的大傳送門外圈（SR2 objLabyrinthPortal）。石磚環、銅盤、白石和彩虹磚環。形狀由 PortalRingShape 算，貼圖只畫質感。
2. 特性：石磚是風化的灰紫石（啞光、窄明度）；銅盤是一條條弧形銅板（暖橘褐，沿弧長的刷痕，內緣一條深縫）；中間是磨亮的白石（顏色由頂點色染成粉、藍、黃、綠）。
3. 現實參照：風化的紫灰石灰岩鋪面；氧化後擦亮的青銅板。SR2 實機：docs/collab/reference_sr2_switch/sr2_walkthrough_RF_to_ember_teleport_1443-1449.jpg。
4. 原版骨架：block/tuff（像素簇的密度）、block/cut_copper（窄對比的金屬面）。
生成時的鄰居：各區的遺跡石和草地，墊子是 story_portal（灰石加金環）。
每張 32x32，左右兩半相同（16 texel 一循環），16 texel/格；明暗交給遊戲打光，不畫左上光源。
"""
import sys, random, os
from PIL import Image
OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', '..', 'src', 'main', 'resources', 'assets', 'mcslime', 'textures', 'block')

def hexs(*c): return [tuple(int(x[i:i + 2], 16) for i in (0, 2, 4)) for x in c]
STONE = hexs('8E8599', 'A096AB', 'ACA2B6', 'B8AEC0', 'C4BACB', 'D0C6D4')
BRONZE = hexs('7A3F33', '96543A', 'A86341', 'B66F47', 'C27C4F', 'D08D5B')
TILE = hexs('CFC6D8', 'DDD5E2', 'E7E1EA', 'EFEAF0', 'F6F2F4')

def cluster(w, h, seed, lens, tall, base, spread):
    """a 16-periodic field of small horizontal clumps: index offsets"""
    r = random.Random(seed); f = [[base] * w for _ in range(h)]
    for _ in range(w * h // 5):
        x, y, n, t, d = r.randrange(w), r.randrange(h), r.randint(*lens), r.randint(1, tall), r.choice(spread)
        for j in range(t):
            for i in range(n - (j % 2)): f[(y + j) % h][(x + i + j) % w] = base + d
    return f

def save(name, f, pal):
    im = Image.new('RGBA', (32, 32))
    for y in range(32):
        for x in range(32): im.putpixel((x, y), pal[max(0, min(len(pal) - 1, f[y][x % 16]))] + (255,))
    im.save(os.path.join(OUT, name + '.png')); print(name, len(im.getcolors()), 'colours')

# stone: clumps of 2-4 texels, a few short cracks
s = cluster(16, 32, 11, (2, 4), 2, 3, (-1, -1, 0, 1, 1)); r = random.Random(5)
for _ in range(5):
    x, y = r.randrange(16), r.randrange(32)
    for k in range(r.randint(2, 4)): s[(y + k // 2) % 32][(x + k) % 16] = 1
save('portal_ring_stone', s, STONE)
# bronze: long brushed strokes along the arc; v 0 is each row's outer edge, about v 13 its inner one: a pale lip, a dark seam
b = cluster(16, 32, 23, (4, 8), 1, 3, (-1, 0, 0, 1))
for x in range(16):
    b[0][x] = 4 if x % 5 else 5; b[12][x] = 1; b[13][x] = 0
save('portal_ring_bronze', b, BRONZE)
# tile: almost white, soft clumps
save('portal_ring_tile', cluster(16, 32, 37, (2, 5), 2, 3, (-1, 0, 0, 1)), TILE)
