"""Rock 史萊姆背上岩塊的貼圖：rock_parts.png 和雕像用的 rock_parts_stone.png（都是 64×16）。

設定卡
  是什麼：長在 Rock 史萊姆頭頂到背後的岩塊（Largo、Gordo 共用；plort 雕像、石化的 Largo 用石頭灰的那張）。
  特性：啞光的硬石頭；明度跨度窄，用像素簇和一兩條短裂縫表現凹凸，不畫高光點。
  現實參考：風化的藍灰色板岩／玄武岩，頂端被磨亮、下半部顏色深。
  參考圖：SR2 rockslime_attachment_grey（頂端亮、往下變暗、有裂紋）、iconSlimeRock（頂端亮面、斜的分界、幾個小亮斑）。
  原版基準：block/cobblestone 的明度層次，block/deepslate 的冷色暗部。

排列（和 SlimeTraitMeshes.emitRockSpike 一致，16 texel／格，第 0 列＝岩塊頂端）
  大岩塊側面 8 款 6×6：x = 0,6,…,42；y = 0
  小石側面 8 款 4×4：x = 0,4,…,28；y = 6
  頂面 4 款 3×3：x = 0,3,6,9；y = 10
  底面（埋在身體裡）2×2：x = 0；y = 13

用法：python -I paint_rock_parts.py <輸出資料夾>
"""
import os
import sys
from PIL import Image

C = {"h": 0x8FA0B4, "l": 0x7789A2, "m": 0x697B93, "n": 0x5C6B80, "o": 0x515F75, "d": 0x465268, "k": 0x39425A}

BIG = """
hhhhhh hhhhhh hhhhhh hhhhhh hhhhhh hhhhhh hhhhhh hhhhhh
llhhll lhhlll hllhhl lllhhl llhhhl lhllhh hhlllh lhhhll
mllllm lllmll mlllmm lmmlll mmllll lllmml lllmll mlmmll
nmlmnn mmnnml nmmnkn mnnmmn nnmmnm mmnnmn mnknmm nmnnlm
onnkno nnonnn onnknn nkonno onnnkn nlmnoo nnonnn nonnno
dokood ddoood doodod oodkod oddoko dmoodd oddood ddokdo
"""
SMALL = """
hhhh hhhh hhhh hhhh hhhh hhhh hhhh hhhh
lhll llhl hlll lllh lhhl llll hllh llhl
mlmn nmlm nmml mlnm nmmn mmln lnmm mnlm
onnd dnno nonn onko dnon nnod onnd nkno
"""
TOP = """
hll hhh hhh llh
hhl hhh lhh hhh
hhh hll llh hhh
"""   # 缺一角，不要中間一點：那樣看起來像一圈框


def stone(rgb):
    """StoneTintConsumer 的公式（keep = 0），雕像身體的顏色也是這樣來的。"""
    r, g, b = rgb
    v = 0.30 + 0.62 * (0.299 * r + 0.587 * g + 0.114 * b) / 255
    return tuple(round(v * t * 255) for t in (0.86, 0.88, 0.92))


def main(folder):
    im = Image.new("RGBA", (64, 16), (0, 0, 0, 0))

    def put(rows, y0, w, h):
        rows = [r.split() for r in rows.split("\n") if r]
        assert len(rows) == h
        for y, row in enumerate(rows):
            for i, cell in enumerate(row):
                assert len(cell) == w, (y0, y, i, cell)
                for x, ch in enumerate(cell):
                    c = C[ch]
                    im.putpixel((i * w + x, y0 + y), (c >> 16, c >> 8 & 255, c & 255, 255))

    put(BIG, 0, 6, 6)
    put(SMALL, 6, 4, 4)
    put(TOP, 10, 3, 3)
    put("dd\ndd", 13, 2, 2)
    im.save(os.path.join(folder, "rock_parts.png"))
    grey = im.copy()
    for y in range(16):
        for x in range(64):
            r, g, b, a = im.getpixel((x, y))
            if a:
                grey.putpixel((x, y), stone((r, g, b)) + (255,))
    grey.save(os.path.join(folder, "rock_parts_stone.png"))


if __name__ == "__main__":
    main(sys.argv[1])
