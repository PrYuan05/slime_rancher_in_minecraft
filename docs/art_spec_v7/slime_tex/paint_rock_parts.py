"""Rock 史萊姆背上岩塊的貼圖 rock_parts.png（64×32）。

設定卡
  是什麼：長在 Rock 史萊姆頭頂到背後的岩塊（Largo、Gordo、雕像共用）。
  特性：啞光的硬石頭；明度跨度窄，用 2~6 px 的像素簇和一兩條裂縫表現凹凸，不畫高光點。
  現實參考：風化的藍灰色板岩／玄武岩，頂端被磨亮、下半部顏色深。
  參考圖：SR2 rockslime_attachment_grey（頂端亮、往下變暗、有放射狀裂紋）、iconSlimeRock（頂端亮面、斜的分界、幾個小亮斑）。
  原版基準：block/cobblestone 的明度層次，block/deepslate 的冷色暗部。

排列（和 SlimeTraitMeshes.emitRockSpike 一致，每 px 2 個貼圖像素，第 0 列＝岩塊頂端）
  大岩塊側面 5 款 12×12：x = 0,12,24,36,48；y = 0
  小石側面 5 款 8×8：x = 0,8,16,24,32；y = 13
  頂面 4 款 5×5：x = 0,5,10,15；y = 22
  底面（埋在身體裡）4×4：x = 0；y = 27

用法：python -I paint_rock_parts.py <輸出 png>
"""
import sys
from PIL import Image

C = {"h": 0x8FA0B4, "l": 0x7789A2, "m": 0x697B93, "n": 0x5C6B80, "o": 0x515F75, "d": 0x465268, "k": 0x39425A}

BIG = [
    """hhhhhhhhhhhh
       lhhhllhhhlll
       lllhhlllhhll
       llllllllllmm
       mllllllmllmn
       nmmllmmnmmnn
       nnnmmnnnnnnn
       nnonnnnllnno
       oonnnonlmnoo
       oonnkoonnnoo
       dooonkoooood
       dddoodkodddd""",
    """hhhhhhhhhhhh
       hhllhhhhllhh
       llllllhhllll
       lllmlllllllm
       mlmnmllllmmn
       mmnnnmllmnnn
       nnnnnnmmnnko
       nnoonnnnnkon
       noonnnnokoon
       oonnnoonnnoo
       oooodoooonod
       ddddddoodddd""",
    """hhhhhhhhhhhh
       llhhhhhhhhll
       llllhhllllll
       mlllllllmlll
       nmllllmmnmll
       nnmllmnnnnmm
       nnnmmnnnonnn
       onnnnnoonnmn
       onmmnnnnnnoo
       oommnkkonnoo
       doonkooooood
       ddkkdoodoodd""",
    """hhhhhhhhhhhh
       hhhllhhllhhh
       llllllllhhll
       llllmmllllll
       mmlmnnmlllmm
       nnmnnnnmlmnn
       nnnnoonnmnnn
       onnknoonnnno
       oonnkonnnnoo
       ooonnnnmmooo
       oodoooommood
       ddddodooddkd""",
    """hhhhhhhhhhhh
       lllhhhhhllhh
       llllhhlllhll
       llllllllllll
       mmllmmllmllm
       nmmmnnmmnmmn
       nnnnnnnnnnnn
       nnoonnmnnoon
       onnoonnnnnko
       oonnnnoonkoo
       ddooonnokood
       ddddooddkddd""",
]
SMALL = [
    """hhhhhhhh
       llhhhlll
       mlllllmm
       nmllmmnn
       nnmmnnno
       oonnnnoo
       ooonkood
       dddoodkd""",
    """hhhhhhhh
       lhllhhll
       llllllll
       mmlmlmnm
       nnnnmnnn
       onnnnoko
       ooonnkoo
       ddoooddd""",
    """hhhhhhhh
       hhllhhhl
       lllllllm
       lmmllmnn
       mnnmmnnn
       onnnoonn
       oonnnooo
       dkkodddd""",
    """hhhhhhhh
       llhhllhh
       mlllllll
       nmmllmlm
       nnnmnnnn
       nkonnnoo
       ookoonno
       dddddood""",
    """hhhhhhhh
       lllhhhll
       llmlllll
       mmnmllmm
       nnnnmmnn
       noonnnno
       oooonnod
       ddodoodd""",
]
TOP = [
    """hhhhh
       hhhhl
       hhhll
       hhhhh
       lhhhh""",
    """hhhll
       hhhhh
       hlhhh
       hllhh
       hhhhh""",
    """lhhhh
       hhhhh
       hhhlh
       hhllh
       hhhhh""",
    """hhhhh
       hllhh
       hhlhh
       hhhhh
       hhhhl""",
]


def main(out):
    im = Image.new("RGBA", (64, 32), (0, 0, 0, 0))

    def put(rows, x0, y0, w, h):
        rows = rows.split()
        assert len(rows) == h and all(len(r) == w for r in rows), (x0, y0, [len(r) for r in rows])
        for y, r in enumerate(rows):
            for x, ch in enumerate(r):
                c = C[ch]
                im.putpixel((x0 + x, y0 + y), (c >> 16, c >> 8 & 255, c & 255, 255))

    for i, s in enumerate(BIG):
        put(s, i * 12, 0, 12, 12)
    for i, s in enumerate(SMALL):
        put(s, i * 8, 13, 8, 8)
    for i, s in enumerate(TOP):
        put(s, i * 5, 22, 5, 5)
    put("dddd " * 4, 0, 27, 4, 4)
    im.save(out)


if __name__ == "__main__":
    main(sys.argv[1])
