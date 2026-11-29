"""史萊姆食物（蔬菜作物、果樹、花蜜）貼圖：Minecraft 原版作物的畫法＋SR2 的造型與顏色

用法：python3 docs/art_spec_v7/foods/paint_foods.py [--install]
  預設只輸出到 docs/art_spec_v7/foods/out/ 與對照預覽 foods_sheet.png（不動遊戲資源）；--install 才寫進
  src/main/resources/assets/mcslime/textures/{item,block}/。

畫法（照原版）：
- 蔬菜作物 4 階段（crop 模型，4 片交叉平面）：0 小芽、1 葉叢、2 高葉叢＋根頭剛露出、3 滿葉＋根頭露出土面（像 carrots／beetroots）。
  葉子是 1 px 寬的葉片筆觸，基部暗、尖端亮；每種蔬菜的葉形與莖色不同。
- 果實掛在葉叢下（像 sweet_berry_bush／cave_vines 的果）：樹苗 1 張、懸掛果 3 階段、物品 1 張。
- 物品：照原版食物物品的 3/4 視角、左上光源、外框是暗色（不是純黑）。
"""
from __future__ import annotations

import colorsys
import math
import subprocess
import sys
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
RES = ROOT / "src/main/resources/assets/mcslime/textures"
OUT = HERE / "out"
CLEAR = (0, 0, 0, 0)


def H(h, s, v, a=255):
    r, g, b = colorsys.hsv_to_rgb((h % 360) / 360, max(0, min(100, s)) / 100, max(0, min(100, v)) / 100)
    return (round(r * 255), round(g * 255), round(b * 255), a)


def toward(h, target, deg):
    d = (target - h + 540) % 360 - 180
    return h + max(-abs(d), min(abs(d), deg)) * (1 if d >= 0 else -1)


def ramp(h, s, v, dark=250):
    """W 反光 / L 亮 / B 固有 / S 暗 / D 極暗 / O 外框：亮部往黃、暗部往藍紫，結構階 ΔV 約 11–14%。"""
    return dict(W=H(toward(h, 60, 16), s * 0.35, min(99, v + 20)), L=H(toward(h, 60, 8), s * 0.78, min(98, v + 11)),
                B=H(h, s, v), S=H(toward(h, dark, 12), min(94, s + 6), v - 13), D=H(toward(h, dark, 22), min(95, s + 10), v - 25),
                O=H(toward(h, dark, 30), min(95, s + 12), max(12, v - 40)))


def blank():
    return [[CLEAR] * 16 for _ in range(16)]


# ---------------------------------------------------------------- 形狀＋自動打光
def shade(g, mask, P, outline=True, spec=()):
    """mask 內：左上緣亮（L）、右下緣兩層暗（S、D）、其他固有色（B）；spec 是反光點（W）；mask 外一圈外框（O）。"""
    m = set(mask)
    for (x, y) in m:
        up, left = (x, y - 1) not in m, (x - 1, y) not in m
        dn1, rt1 = (x, y + 1) not in m, (x + 1, y) not in m
        dn2, rt2 = (x, y + 2) not in m, (x + 2, y) not in m
        k = "B"
        if dn1 or rt1:
            k = "D"
        elif dn2 or rt2:
            k = "S"
        elif up or left:
            k = "L"
        g[y][x] = P[k]
    for p in spec:
        if p in m:
            g[p[1]][p[0]] = P["W"]
    if outline:
        for (x, y) in m:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                q = (x + dx, y + dy)
                if 0 <= q[0] < 16 and 0 <= q[1] < 16 and q not in m and g[q[1]][q[0]] == CLEAR:
                    g[q[1]][q[0]] = P["O"]


def disc(cx, cy, rx, ry=None):
    ry = rx if ry is None else ry
    return {(x, y) for y in range(16) for x in range(16) if ((x + 0.5 - cx) / rx) ** 2 + ((y + 0.5 - cy) / ry) ** 2 <= 1}


def blade(g, x, y, n, lean, P, stem=None):
    """一片 1 px 寬的葉片：從 (x, y) 往上 n 格，lean 是每格的水平偏移（可為小數）。基部 S、中段 B、尖端 L。"""
    fx = float(x)
    for i in range(n):
        px, py = int(round(fx)), y - i
        if 0 <= px < 16 and 0 <= py < 16:
            k = "S" if i < n * 0.3 else "B" if i < n * 0.75 else "L"
            g[py][px] = (stem or P)[k] if (stem and i < 2) else P[k]
        fx += lean


def cleanup(g, keep="O"):
    """清孤兒像素：周圍 8 格沒有同色的，換成鄰居裡明度最接近的顏色（外框不動）。"""
    lum = lambda c: 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]
    for _ in range(3):
        for y in range(16):
            for x in range(16):
                c = g[y][x]
                if c[3] == 0:
                    continue
                nb = [g[y + dy][x + dx] for dy in (-1, 0, 1) for dx in (-1, 0, 1)
                      if (dx or dy) and 0 <= x + dx < 16 and 0 <= y + dy < 16 and g[y + dy][x + dx][3]]
                if nb and c not in nb:
                    g[y][x] = min(nb, key=lambda n: abs(lum(n) - lum(c)))
    return g


# ---------------------------------------------------------------- 共用：作物葉叢（4 叢，位置照原版 x≈2、6、10、14）
LEAF = ramp(104, 66, 62)


def crop_leaves(g, stage, shape, P=LEAF, stem=None):
    """shape：'feather'（胡蘿蔔：細長、成簇）、'broad'（甜菜：寬葉、紅莖）、'rosette'（生菜：低矮捲葉）。"""
    tall = {0: 2, 1: 4, 2: 7, 3: 9}[stage]
    base = 15 if stage < 2 else 12 if shape != "rosette" else 13
    for i, cx in enumerate((2, 6, 10, 14)):
        if stage == 0 and i % 2:
            continue
        if shape == "feather":
            for lean, dn in ((-0.35, 0), (0.0, 1), (0.35, 0)):
                blade(g, cx + (lean > 0) - (lean < 0), base, tall - dn, lean, P, stem)
        elif shape == "broad":
            for lean in (-0.5, 0.5):
                blade(g, cx, base, tall, lean, P, stem)
                blade(g, cx + (1 if lean > 0 else -1), base - 1, tall - 2, lean, P)
        else:
            for lean in (-0.9, 0.9):
                blade(g, cx, base, max(2, tall // 2), lean, P, stem)
    return g


def install_or_out(name, sub, g):
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), g[y][x])
    d = (RES / sub) if INSTALL else (OUT / sub)
    d.mkdir(parents=True, exist_ok=True)
    im.save(d / f"{name}.png")
    return d / f"{name}.png"


# ---------------------------------------------------------------- 原版結構重塑（技能工法 1）：取原版作物的葉叢結構，依色相分群、依明度排序換成我們的色階
import os
VAN = Path(os.environ.get("MC_VANILLA_TEXTURES", "/tmp/claude-0/-home-user-slime-rancher-in-minecraft/9c8566cb-8f8f-5ce7-8a14-2edf5efb6490/scratchpad/vanilla/x/assets/minecraft/textures"))


def vanilla(name):
    im = Image.open(VAN / "block" / f"{name}.png").convert("RGBA").crop((0, 0, 16, 16))
    return [[im.getpixel((x, y)) for x in range(16)] for y in range(16)]


def hue_of(c):
    h, s, v = colorsys.rgb_to_hsv(*(t / 255 for t in c[:3]))
    return h * 360, s, v


def remap(src, rules, drop=lambda x, y, c: False):
    """rules：[(判斷函式(h,s,v)->bool, 色階 dict)]；每群把原版的顏色依明度排序，平均分到 O D S B L W。"""
    keys = ["O", "D", "S", "B", "L", "W"]
    groups = {}
    for y in range(16):
        for x in range(16):
            c = src[y][x]
            if c[3] == 0 or drop(x, y, c):
                continue
            for i, (pred, P) in enumerate(rules):
                if pred(*hue_of(c)):
                    groups.setdefault(i, set()).add(c[:3])
                    break
    lut = {}
    for i, cols in groups.items():
        order = sorted(cols, key=lambda c: 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2])
        n = len(order)
        for j, c in enumerate(order):
            lo = 1 if n > 2 else 2                                   # 色少時不用 O（外框色），避免整叢太暗
            k = keys[min(5, lo + round(j * (4 - lo) / max(1, n - 1)))] if n > 1 else "B"
            lut[(i, c)] = rules[i][1][k]
    g = blank()
    for y in range(16):
        for x in range(16):
            c = src[y][x]
            if c[3] == 0 or drop(x, y, c):
                continue
            for i, (pred, P) in enumerate(rules):
                if pred(*hue_of(c)):
                    g[y][x] = lut[(i, c[:3])]
                    break
    return g


GREEN = lambda h, s, v: 50 <= h <= 175
NOT_GREEN = lambda h, s, v: not (50 <= h <= 175)
LEAF = ramp(102, 64, 66)


# ---------------------------------------------------------------- 蔬菜
def veg(name, van, P, leaf=LEAF, stem=None, item=None):
    """4 階段：葉叢照原版 van_stage0–3 的結構，根頭（原版的非綠色像素）換成這種蔬菜的色階。"""
    stages = []
    for st in range(4):
        rules = [(GREEN, leaf), (NOT_GREEN, P if st == 3 or van != "beetroots" else (stem or P))]
        stages.append(cleanup(remap(vanilla(f"{van}_stage{st}"), rules)))
    return stages, item()


def item_carrot():
    """牧場胡蘿蔔物品：斜放、飽滿圓頭、亮橘＋綠葉。"""
    P = ramp(26, 86, 96)
    g = blank()
    m = set()
    for i in range(12):
        t = i / 11
        cx, cy = 3 + t * 8, 13 - t * 8
        r = 0.6 + t * 2.3
        m |= {(x, y) for y in range(16) for x in range(16) if (x + 0.5 - cx) ** 2 + (y + 0.5 - cy) ** 2 <= r * r}
    shade(g, m, P, spec=((9, 5), (10, 5), (8, 6)))
    for (x, y) in ((5, 10), (6, 11), (8, 8), (9, 9)):
        if (x, y) in m:
            g[y][x] = P["S"]
    L = ramp(110, 70, 70)
    for lean, n in ((0.2, 4), (0.9, 4), (1.6, 3)):
        blade(g, 12, 4, n, lean, L)
    g[3][12] = L["S"]; g[4][12] = L["S"]
    return cleanup(g)


def item_heart_beet():
    """心形甜菜物品：洋紅心形根＋紅莖綠葉。"""
    P = ramp(334, 78, 72)
    stem = ramp(350, 70, 70)
    g = blank()
    m = disc(6, 8, 3.4) | disc(10.5, 8, 3.4) | {(x, y) for y in range(8, 15) for x in range(16) if abs(x + 0.5 - 8.25) <= (15 - y) * 0.95}
    m = {p for p in m if p[1] >= 5}
    shade(g, m, P, spec=((5, 7), (6, 6), (5, 6)))
    L = ramp(112, 66, 64)
    for x0, lean in ((7, -0.6), (8, 0.1), (9, 0.7)):
        blade(g, x0, 5, 5, lean, L, stem)
    return cleanup(g)


# ---------------------------------------------------------------- 果實（樹苗＋懸掛 3 階段＋物品）
def fruit_pogo(cx, cy, r, g):
    """波果（SR2 Pogofruit）：圓潤的粉橘色彈力果，中段一圈淺色環紋。"""
    P = ramp(8, 62, 96)
    m = disc(cx, cy, r)
    shade(g, m, P, spec=((int(cx - r * 0.45), int(cy - r * 0.5)), (int(cx - r * 0.45) + 1, int(cy - r * 0.5))))
    if r > 2:
        for (x, y) in m:
            if abs(y + 0.5 - (cy + r * 0.15)) < 0.6 and abs(x + 0.5 - cx) < r - 1:
                g[y][x] = P["L"]
    return m


def fruit_set(fruit):
    """懸掛果：上半部的葉叢照原版 cave_vines 的結構（只取 y 0–7），下面掛果，3 階段由小到大；
    樹苗照原版 oak_sapling 的結構，葉叢裡點兩顆小果。"""
    stem = ramp(30, 46, 42)
    top = vanilla("cave_vines")
    stages = []
    for st, r in enumerate((1.6, 2.6, 3.8)):
        g = remap(top, [(GREEN, LEAF), (NOT_GREEN, LEAF)], drop=lambda x, y, c: y > 6 or not GREEN(*hue_of(c)))
        g[6][7] = LEAF["S"]; g[7][7] = LEAF["S"]; g[6][8] = LEAF["D"]
        fruit(8, 8 + r, r, g)
        stages.append(cleanup(g))
    sap = remap(vanilla("oak_sapling"), [(GREEN, LEAF), (NOT_GREEN, stem)])
    fruit(5, 5, 1.1, sap); fruit(11, 4, 1.1, sap)
    item = blank()
    fruit(8, 9, 5.4, item)
    for dx, lean in ((0, -0.5), (1, 0.6)):
        blade(item, 8 + dx, 3, 3, lean, LEAF)
    return stages, cleanup(sap), cleanup(item)


INSTALL = "--install" in sys.argv


def main():
    audit = ROOT / "tools" / "texture_audit" / "inspect_texture.py"
    rows = []
    st, it = veg("slime_carrot", "carrots", ramp(26, 86, 96), item=item_carrot)
    rows.append(("slime_carrot", [install_or_out(f"slime_carrot_stage{i}", "block", g) for i, g in enumerate(st)] + [install_or_out("slime_carrot", "item", it)]))
    st, it = veg("heart_beet", "beetroots", ramp(334, 78, 72), stem=ramp(350, 70, 70), item=item_heart_beet)
    rows.append(("heart_beet", [install_or_out(f"heart_beet_stage{i}", "block", g) for i, g in enumerate(st)] + [install_or_out("heart_beet", "item", it)]))
    st, sap, it = fruit_set(fruit_pogo)
    rows.append(("pogofruit", [install_or_out("pogofruit_sapling", "block", sap)] + [install_or_out(f"hanging_pogofruit_stage{i}", "block", g) for i, g in enumerate(st)]
                 + [install_or_out("pogofruit", "item", it)]))
    bad = 0
    for name, paths in rows:
        for p in paths:
            r = subprocess.run([sys.executable, "-I", str(audit), str(p), "--kind", "item"], capture_output=True, text=True)
            fails = [l for l in r.stdout.splitlines() if "❌" in l]
            bad += bool(fails)
            print(("❌ " if fails else "✅ ") + p.name + "".join("\n     " + l for l in fails))
    # 對照預覽：每列 舊（目前資源）｜新
    old = {"slime_carrot": ["block/slime_carrot_stage0", "block/slime_carrot_stage1", "block/slime_carrot_stage2", "block/slime_carrot_stage3", "item/slime_carrot"],
           "pogofruit": ["block/pogofruit_sapling", "block/hanging_pogofruit_stage0", "block/hanging_pogofruit_stage1", "block/hanging_pogofruit_stage2", "item/pogofruit"]}
    Z = 6
    sheet = Image.new("RGBA", (5 * (16 * Z + 8) + 8, len(rows) * 2 * (16 * Z + 8) + 8), (52, 54, 64, 255))
    y = 4
    for name, paths in rows:
        for line in ([RES / f"{o}.png" for o in old[name]] if name in old else None, paths):
            if line:
                for i, p in enumerate(line):
                    if Path(p).exists():
                        sheet.alpha_composite(Image.open(p).convert("RGBA").resize((16 * Z, 16 * Z), Image.NEAREST), (4 + i * (16 * Z + 8), y))
            y += 16 * Z + 8
    sheet.save(HERE / "foods_sheet.png")
    print("FAILED" if bad else "ALL PASS (no ❌)")


if __name__ == "__main__":
    main()
