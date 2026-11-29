"""晶粉物品貼圖（16×16，Minecraft 物品風格＋SR2 晶粉造型）

用法：python3 docs/art_spec_v7/plorts/paint_plorts.py
輸出：src/main/resources/assets/mcslime/textures/item/<species>_plort.png，並跑 texture-crafter 18 項檢核（--kind item），
      預覽圖在 docs/art_spec_v7/plorts/plorts_sheet.png（左：本作 16×16 放大；右：SR2 原作圖示）。

共用造型：SR2 晶粉是「圓角的小方塊」，這裡畫成等角視角的圓角方塊（頂面亮、左面固有色、右面暗，像原版方塊物品），
頂面右上一顆白色反光點（SR2 晶粉的招牌反光）。每一種再疊上自己的特徵（虎斑條紋、尖刺、火焰、葉子……），照 SR2 晶粉圖示。
色盤：主色取自 SR2 晶粉圖示（references/icons），再照 Step 2 推出色階：亮部往黃（暖）、暗部往藍紫（冷）。
"""
from __future__ import annotations

import colorsys
import subprocess
import sys
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
OUT = ROOT / "src/main/resources/assets/mcslime/textures/item"
REF = HERE.parent / "references" / "icons"


def H(h, s, v):
    r, g, b = colorsys.hsv_to_rgb((h % 360) / 360, max(0, min(100, s)) / 100, max(0, min(100, v)) / 100)
    return (round(r * 255), round(g * 255), round(b * 255), 255)


def toward(h, target, deg):
    d = (target - h + 540) % 360 - 180
    return h + max(-abs(d), min(abs(d), deg)) * (1 if d >= 0 else -1)


def ramp(h, s, v, dark_target=250):
    """W 反光 / L 亮 / B 固有 / S 暗 / D 極暗 / O 外框：亮部往黃 60°、暗部往藍紫；結構階 ΔV 約 10–14%。"""
    return dict(
        W=H(toward(h, 60, 16), s * 0.30, min(99, v + 20)),
        L=H(toward(h, 60, 8), s * 0.72, min(98, v + 11)),
        B=H(h, s, v),
        S=H(toward(h, dark_target, 12), min(92, s + 6), v - 13),
        D=H(toward(h, dark_target, 22), min(94, s + 10), v - 25),
        O=H(toward(h, dark_target, 32), min(95, s + 14), max(14, v - 40)),
        X=H(toward(h, 60, 20), 6, 99),                       # SR2 的白色反光點
    )


# 共用造型（等角視角的方塊，四角各倒 1 px）：O 外框、W 頂面左上緣反光、L 頂面、B 左面（固有色）、S 右面（暗）、D 下緣暗部、* 反光點（近白）
TEMPLATE = [
    "................",
    "......OOOO......",
    "....OOWWLLOO....",
    "..OOWWLLLL**OO..",
    ".OWWLLLLLLLLLLO.",
    ".OBBBLLLLLLSSSO.",
    ".OBBBBBLLSSSSSO.",
    ".OBBBBBBSSSSSSO.",
    ".OBBBBBBSSSSSSO.",
    ".OBBBBBBSSSSSSO.",
    ".OBBBBBBSSSSSSO.",
    ".ODBBBBBSSSSSDO.",
    "..ODDBBBSSSDDO..",
    "....OODDDDOO....",
    "......OOOO......",
    "................",
]
KEY = {"O": "O", "W": "W", "L": "L", "B": "B", "S": "S", "D": "D", "*": "X"}
TOP = {(x, y) for y, r in enumerate(TEMPLATE) for x, c in enumerate(r) if c in "WL*"}


def base(P):
    g = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
    for y, row in enumerate(TEMPLATE):
        for x, ch in enumerate(row):
            if ch != ".":
                g[y][x] = P[KEY[ch]]
    return g


def put(g, pts, c):
    for x, y in pts:
        g[y][x] = c


def spike(g, x, y, R, flip=False):
    """2 px 寬的小尖刺（亮面在左、暗面在右；flip 左右相反），尖端在 (x, y)。"""
    d = -1 if flip else 1
    put(g, [(x, y), (x, y + 1)], R["L"])
    put(g, [(x + d, y + 1), (x + d, y + 2), (x, y + 2)], R["S"])


# ---------------------------------------------------------------- 每種的特徵（全部 ≥2 px 的像素簇，不留孤兒像素）
def f_none(g, P):
    pass


def f_tabby(g, P):                                    # 灰色虎斑：頂面兩道斜紋、左右面各兩道
    put(g, [(5, 3), (6, 4), (8, 3), (9, 4)], P["S"])
    put(g, [(3, 7), (4, 8), (3, 10), (4, 11)], P["S"])
    put(g, [(12, 7), (11, 8), (12, 10), (11, 11)], P["D"])


def f_rock(g, P):                                     # 藍色晶粉＋頂上灰色岩刺
    st = ramp(220, 12, 66)
    spike(g, 3, 0, st, flip=True)
    spike(g, 12, 0, st)
    put(g, [(7, 0), (8, 0)], st["L"])


def f_phosphor(g, P):                                 # 淡紫＋頂面中央的暖白光球
    gl = ramp(42, 34, 96)
    put(g, [(7, 4), (8, 4), (7, 5), (8, 5)], gl["W"])
    put(g, [(6, 4), (6, 5), (9, 4), (9, 5), (7, 3), (8, 3), (7, 6), (8, 6)], gl["L"])


def f_cotton(g, P):                                   # 奶油色，頂面多一簇柔軟的亮面
    put(g, [(6, 4), (7, 4), (7, 5)], P["W"])


def f_angler(g, P):                                   # 藍色＋右上黃色誘餌燈
    lu = ramp(46, 80, 96)
    put(g, [(13, 1), (14, 1)], lu["W"])
    put(g, [(13, 2), (14, 2)], lu["B"])
    put(g, [(13, 0), (14, 0), (15, 1), (15, 2)], lu["O"])


def f_batty(g, P):                                    # 深紫＋下緣洋紅
    m = ramp(312, 72, 88)
    put(g, [(x, 11) for x in range(3, 13)], m["B"])


def f_flutter(g, P):                                  # 粉橘＋紫色斑點
    sp = ramp(300, 50, 72)
    put(g, [(4, 7), (5, 7), (4, 8), (10, 9), (11, 9), (11, 10), (8, 4), (9, 4)], sp["B"])


def f_ringtail(g, P):                                 # 棕色＋兩道淺色環紋
    put(g, [(2, 7), (3, 7), (4, 8), (5, 8), (2, 10), (3, 10), (4, 11), (5, 11)], P["L"])
    put(g, [(13, 7), (12, 7), (11, 8), (10, 8), (13, 10), (12, 10), (11, 11), (10, 11)], P["B"])


def f_boom(g, P):                                     # 紅色＋黃色裂紋
    cr = ramp(50, 72, 99)
    put(g, [(5, 3), (6, 4), (6, 5), (7, 6), (3, 8), (4, 9), (5, 9), (11, 8), (12, 9), (12, 10)], cr["B"])


def f_rad(g, P):                                      # 綠色晶體：深色刻面
    put(g, [(6, 3), (7, 3), (6, 4), (8, 5), (9, 5), (4, 9), (5, 9), (5, 10), (10, 7), (11, 7)], P["D"])


def f_crystal(g, P):                                  # 藍紫＋青色晶刺
    cy = ramp(188, 70, 96)
    spike(g, 3, 0, cy, flip=True)
    spike(g, 8, 0, cy)
    put(g, [(14, 3), (15, 2)], cy["L"])
    put(g, [(14, 4), (15, 3)], cy["S"])


def f_hunter(g, P):                                   # 深栗色，頂面更深（雙色）
    put(g, [p for p in TOP if TEMPLATE[p[1]][p[0]] == "L"], P["S"])


def f_fire(g, P):                                     # 紅橘＋左上火焰
    fl = ramp(36, 92, 99)
    put(g, [(3, 0), (2, 1)], fl["B"])
    put(g, [(3, 1), (2, 2)], fl["W"])
    put(g, [(1, 1), (1, 2)], fl["S"])


def f_quantum(g, P):                                  # 黃色＋錯位的殘影條紋（量子）
    for y in (5, 9):
        row = g[y][:]
        for x in range(16):
            g[y][x] = row[x - 1] if x > 0 else (0, 0, 0, 0)
    put(g, [(4, 7), (5, 7), (10, 11), (11, 11)], P["W"])


def f_dervish(g, P):                                  # 紫色＋淡紫漩渦帶
    sw = ramp(278, 26, 92)
    put(g, [(2, 9), (3, 10), (4, 10), (5, 9), (6, 9), (7, 10), (8, 10), (9, 9), (10, 9), (11, 10), (12, 10), (13, 9)], sw["B"])


def f_tangle(g, P):                                   # 綠色＋兩側黃色葉片
    lf = ramp(56, 85, 96)
    put(g, [(0, 5), (0, 6), (1, 6), (15, 5), (15, 6), (14, 6)], lf["L"])
    put(g, [(0, 7), (1, 7), (15, 7), (14, 7)], lf["S"])


def f_mosaic(g, P):                                   # 琉璃拼塊（使用者選定版）：三個面切成多塊不同顏色（藍、綠、橘、黃、洋紅），保留各面的明暗，每片右下緣暗一階；白色星芒
    hues = {"b": P, "g": ramp(112, 68, 80), "o": ramp(26, 80, 94), "y": ramp(50, 72, 94), "m": ramp(318, 58, 86)}
    PATCH = [                                         # 每格屬於哪一片琉璃（只看輪廓內的像素）
        "................",
        "......gggg......",
        "....ggggyyyy....",
        "..ggggggyyyyyy..",
        ".bbbbmmmmyyyyyy.",
        ".bbbbmmmmmmoooo.",
        ".bbbbbmmmmoooooo",
        ".ooobbbbggggoooo",
        ".ooooobbggggbbb.",
        ".oooooyyggggbbb.",
        ".gggyyyyggmmmbb.",
        ".gggyyyymmmmmbb.",
        "..ggyyyymmmmmm..",
        "....ggggmmmm....",
        "......gggg......",
        "................",
    ]
    darker = {"W": "L", "L": "B", "B": "S", "S": "D", "D": "O"}
    for y, row in enumerate(TEMPLATE):
        for x, ch in enumerate(row):
            if ch in "LBSDW":
                k = KEY[ch]
                if any(TEMPLATE[y + dy][x + dx] in "LBSDW" and PATCH[y + dy][x + dx] != PATCH[y][x] for dx, dy in ((1, 0), (0, 1))):
                    k = darker[k]                               # 每片琉璃的右、下緣暗一階（一點陰影，讓拼塊有厚度）
                g[y][x] = hues[PATCH[y][x]][k]
    put(g, [(5, 3), (4, 4), (5, 4), (6, 4), (5, 5)], P["X"])
    lum = lambda c: 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]
    for _ in range(4):                                  # 清孤兒像素：周圍 8 格沒有同色的，換成鄰居裡明度最接近的那一色（陰影的位置大致不變）
        for y in range(16):
            for x in range(16):
                c = g[y][x]
                if c[3] == 0 or TEMPLATE[y][x] in "O*":
                    continue
                nb = [g[y + dy][x + dx] for dy in (-1, 0, 1) for dx in (-1, 0, 1) if (dx or dy) and 0 <= x + dx < 16 and 0 <= y + dy < 16
                      and g[y + dy][x + dx][3] and TEMPLATE[y + dy][x + dx] not in "O"]
                if nb and c not in nb:
                    g[y][x] = min(nb, key=lambda n: abs(lum(n) - lum(c)))


def f_saber(g, P):                                    # 棕褐＋下半部深色鋸齒（劍齒）
    put(g, [(3, 10), (4, 9), (5, 10), (6, 9), (7, 10), (9, 10), (10, 9), (11, 10), (12, 9)], P["D"])


def f_yolky(g, P):                                    # 奶油＋頂面一片蛋黃
    yo = ramp(42, 80, 99)
    put(g, [(6, 3), (7, 3), (5, 4), (6, 4), (7, 4), (8, 4), (9, 4), (6, 5), (7, 5), (8, 5)], yo["B"])
    put(g, [(6, 3), (7, 3)], yo["L"])


def f_twin(g, P):                                     # 照立方體分色：頂面藍、兩個側面紅，頂面和側面的交界一道淺藍線
    bl = ramp(222, 76, 76)
    for (x, y) in TOP:                                           # 頂面用較飽和的藍（反光邊用亮階、其餘用固有色）
        g[y][x] = bl[{"W": "L", "L": "B", "*": "X"}[TEMPLATE[y][x]]]
    for y in range(1, 14):                                       # 頂面正下方第一排側面像素（沿著頂面的 V 形下緣）
        for x in range(16):
            if TEMPLATE[y][x] in "BS" and (x, y - 1) in TOP:
                g[y][x] = ramp(196, 40, 96)["L"]
    for y in range(1, 6):                                        # 頂面外圈的外框也換成藍色系
        for x in range(16):
            if TEMPLATE[y][x] == "O":
                g[y][x] = bl["O"]


def f_sloomber(g, P):                                 # 淡紫＋白色星芒
    put(g, [(4, 8), (3, 9), (4, 9), (5, 9), (4, 10), (11, 6), (10, 7), (11, 7), (12, 7), (11, 8)], P["W"])


def f_honey(g, P):                                    # 琥珀＋頂面蜂巢格
    put(g, [(5, 4), (6, 4), (9, 4), (10, 4), (7, 3), (8, 3), (7, 6), (8, 6)], P["B"])


def f_puddle(g, P):                                   # 水藍＋水波亮線
    put(g, [(3, 8), (4, 7), (5, 7), (6, 8), (9, 9), (10, 8), (11, 8), (12, 9)], P["L"])


# id：(主色 H, S, V, 特徵, 參考圖)
SPECIES = {
    "pink": (339, 62, 94, f_none), "honey": (40, 80, 94, f_honey), "puddle": (196, 66, 90, f_puddle),
    "tabby": (205, 6, 70, f_tabby), "rock": (217, 60, 85, f_rock), "phosphor": (237, 39, 85, f_phosphor),
    "cotton": (42, 26, 95, f_cotton), "angler": (202, 72, 86, f_angler), "batty": (266, 70, 78, f_batty),
    "flutter": (16, 62, 92, f_flutter), "ringtail": (24, 49, 66, f_ringtail), "boom": (352, 80, 82, f_boom),
    "rad": (120, 72, 66, f_rad), "crystal": (245, 57, 82, f_crystal), "hunter": (9, 48, 52, f_hunter),
    "fire": (8, 88, 92, f_fire), "quantum": (49, 70, 90, f_quantum), "dervish": (289, 48, 76, f_dervish),
    "tangle": (153, 72, 86, f_tangle), "mosaic": (211, 70, 76, f_mosaic), "saber": (32, 46, 78, f_saber),
    "yolky": (45, 24, 96, f_yolky), "twin": (6, 70, 86, f_twin), "sloomber": (251, 40, 94, f_sloomber),
}


def main():
    audit = ROOT / "tools" / "texture_audit" / "inspect_texture.py"
    prev = HERE / "audit"
    prev.mkdir(exist_ok=True)
    tiles, bad = [], 0
    for sp, (h, s, v, feat) in SPECIES.items():
        P = ramp(h, s, v)
        g = base(P)
        feat(g, P)
        im = Image.new("RGBA", (16, 16))
        for y in range(16):
            for x in range(16):
                im.putpixel((x, y), g[y][x])
        im.save(OUT / f"{sp}_plort.png")
        r = subprocess.run([sys.executable, "-I", str(audit), str(OUT / f"{sp}_plort.png"), "--kind", "item", "--out", str(prev)],
                           capture_output=True, text=True)
        lines = [l for l in r.stdout.splitlines() if "❌" in l or "⚠️" in l]
        bad += r.returncode != 0
        print(("❌" if r.returncode else "⚠️" if lines else "✅") + f" {sp}" + "".join("\n     " + l for l in lines))
        tiles.append((sp, im))
    # 預覽：每格 本作 128×128 ＋ SR2 原作
    cols = 6
    sheet = Image.new("RGBA", (cols * 272, ((len(tiles) + cols - 1) // cols) * 144), (48, 50, 60, 255))
    for i, (sp, im) in enumerate(tiles):
        x, y = (i % cols) * 272, (i // cols) * 144
        sheet.alpha_composite(im.resize((128, 128), Image.NEAREST), (x + 4, y + 8))
        refp = next(REF.glob(f"{sp}_plort_sr*.png"), None)
        if refp:
            ref = Image.open(refp).convert("RGBA")
            ref = ref.crop(ref.getbbox())
            ref.thumbnail((120, 120))
            sheet.alpha_composite(ref, (x + 140, y + 12))
    sheet.save(HERE / "plorts_sheet.png")
    print("FAILED" if bad else "ALL PASS (no ❌)")


if __name__ == "__main__":
    main()
