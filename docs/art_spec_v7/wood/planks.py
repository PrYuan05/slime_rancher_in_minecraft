"""木板貼圖：每種木頭一張 16x16，4 列、每列 4 px，接頭錯開（原版木板的骨架）；顏色取自原木切面。
用法：python -I docs/art_spec_v7/wood/planks.py <輸出資料夾> [名稱...]
"""
import colorsys
import random
import sys
from pathlib import Path

from PIL import Image

# 切面的 暗、中、亮；木紋：straight 直紋、broken 短碎紋、wavy 斜波紋、knot 帶節疤；joint 每列直向接頭的 x；鋸痕種子
WOODS = {
    "rf_cypress": (("664224", "7d542e", "986c3e"), "straight", (7, 15, 3, 11), 3),
    "ev_amber": (("584a4c", "6c5c5a", "86756c"), "knot", (12, 4, 14, 6), 5),
    "ss_mangrove": (("7e5e5c", "96766c", "ae8f7e"), "wavy", (5, 13, 9, 1), 8),
    "redwood": (("6a3636", "824640", "9e5c50"), "broken", (10, 2, 13, 6), 13),
    "rf_bonsai": (("506a98", "6888ac", "88aac2"), "wavy", (9, 1, 13, 5), 21),
    "ev_charwood": (("47454c", "59575e", "706e74"), "broken", (4, 12, 7, 15), 23),
    "ev_palm": (("61597c", "736a8f", "8b83ab"), "straight", (11, 3, 6, 14), 26),
    "crimson_spruce": (("56384e", "6a465a", "82586a"), "knot", (2, 10, 5, 13), 29),
    "ss_puffball": (("8d6b8a", "a8849f", "c29bb6"), "straight", (6, 14, 1, 9), 31),
    "aurora_pine": (("3a6676", "4e808a", "6c9ea0"), "broken", (13, 5, 10, 2), 34),
    # 果樹：切面太淡，改取定稿的樹皮（fruit_trees/trunks.py）
    "pogofruit": (("b28663", "c4976d", "d8b184"), "wavy", (3, 11, 8, 0), 37),
    "mint_mango": (("7a7c64", "989a7c", "b2b490"), "straight", (12, 5, 1, 9), 40),
    "cuberry": (("a26331", "b87c40", "cb925d"), "broken", (8, 0, 11, 4), 43),
    "phase_lemon": (("a8a48b", "c4c09e", "d8d2b0"), "knot", (1, 9, 14, 6), 46),
    "pomegranite": (("9680a2", "b094ba", "c6aed0"), "wavy", (14, 6, 2, 10), 49),
    "prickle_pear": (("3c353c", "50454e", "64565c"), "knot", (5, 13, 8, 1), 52),
    "polaricherry": (("6e3a4b", "8c4a5a", "a15a64"), "straight", (10, 2, 15, 7), 55),
}


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def mix(a, b, t):
    return tuple(max(0, min(255, round(p + (q - p) * t))) for p, q in zip(a, b))


def ramp(cut):
    """7 色：0 最深的縫 … 2 縫的緩衝、3~6 板面（彼此差很小，板面才不會花）。"""
    d, m, l = map(rgb, cut)
    return [mix(m, d, 1.35), mix(m, d, 0.95), mix(m, d, 0.5), mix(m, l, 0.1), mix(m, l, 0.36), mix(m, l, 0.62), mix(m, l, 0.9)]


def paint(cut, grain, joints, seed):
    r, c = random.Random(seed), ramp(cut)
    a = [[4] * 16 for _ in range(16)]
    for row in range(4):
        tone = (4, 5, 4, 3)[(row + seed) % 4]                         # 每塊板子深淺差一點點
        for y in range(3):
            x, last = r.randrange(16), -1
            left = 16
            while left > 0:                                          # 沿著木紋一段一段放，同色 3~7 px，左右接得起來
                n = min(left, {"straight": r.randint(4, 8), "broken": r.randint(2, 4), "wavy": r.randint(3, 6), "knot": r.randint(3, 6)}[grain])
                t = r.choice([v for v in (tone - 1, tone, tone, tone + 1) if v != last])
                t = max(3, min(6, t + (y == 0) - (y == 2)))
                for i in range(n):
                    a[row * 4 + y][(x + i) % 16] = t
                x, left, last = x + n, left - n, t
        yy = row * 4
        if grain == "wavy":                                          # 一道跨兩排的斜紋
            x = r.randrange(16)
            for i in range(7):
                a[yy + (1 if 2 <= i <= 4 else 2)][(x + i) % 16] = 3
        if grain == "knot" and row % 2 == 0:                         # 節疤：一小團深色，外面一圈亮
            x = joints[row] + 7
            for dx, dy, t in ((0, 0, 5), (1, 0, 6), (2, 0, 5), (-1, 1, 5), (0, 1, 2), (1, 1, 2), (2, 1, 3), (0, 2, 3), (1, 2, 3)):
                a[yy + dy][(x + dx) % 16] = t
        for x in range(16):                                          # 底下的縫，深淺成段
            a[yy + 3][x] = 1 if (x * 3 + row * 5 + seed) % 16 < 10 else 0
        for x in range(r.randrange(16), 32, 1)[:3]:
            a[yy + 3][x % 16] = 2
        j = joints[row]                                              # 直向接頭
        for y in range(3):
            a[yy + y][j] = 1 if y else 2
            a[yy + y][(j + 1) % 16] = min(6, max(4, a[yy + y][(j + 2) % 16]))   # 下一塊板子的頭受光，和旁邊同色
    im = Image.new("RGB", (16, 16))
    im.putdata([c[v] for line in a for v in line])
    return im


def main():
    out = Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    for name in sys.argv[2:] or WOODS:
        paint(*WOODS[name]).save(out / f"{name}_planks.png")


if __name__ == "__main__":
    main()
