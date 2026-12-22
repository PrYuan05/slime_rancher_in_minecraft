"""史萊姆食物（蔬菜作物、果樹、花蜜）貼圖：Minecraft 原版作物的畫法＋SR2 的造型與顏色

用法：python3 docs/art_spec_v7/foods/paint_foods.py [--install]
  預設只輸出到 docs/art_spec_v7/foods/generated/ 與對照預覽 foods_sheet.png（不動遊戲資源）；--install 才寫進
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
sys.path.insert(0, str(HERE.parent))
from hand_painted import locked  # noqa: E402  手繪定稿的圖不覆寫
RES = ROOT / "src/main/resources/assets/mcslime/textures"
OUT = HERE / "generated"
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
    if not locked(d / f"{name}.png"):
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


def remap(src, rules, drop=lambda x, y, c: False, fine=False):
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
            if fine and n > 4:                                       # 色多（樹皮、年輪）：在 D→L 之間內插，保留原版的細階與柔和邊界
                P = rules[i][1]
                stops = [P["D"], P["S"], P["B"], P["L"]]
                t = j / (n - 1) * 3
                a_, b_ = stops[int(min(2, t))], stops[int(min(2, t)) + 1]
                f = t - int(min(2, t))
                lut[(i, c)] = tuple(round(a_[q] + (b_[q] - a_[q]) * f) for q in range(3)) + (255,)
                continue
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


# ---------------------------------------------------------------- 果樹：樹苗 → 中型樹（細樹幹＋樹葉方塊）→ 樹葉下掛果（3 階段）
ANY = lambda h, s, v: True
REF = HERE.parent / "references" / "foods"


def tree_blocks(bark, leaf, leaf_src="oak_leaves"):
    """細樹幹（側面＋頂面年輪）與樹葉方塊：結構照原版 oak_log／oak_log_top／oak_leaves，換成這種果樹的色階。
    樹幹模型只有 6 px 寬（x、z 5–11），側面 UV 取 x 5–11。"""
    side = remap(vanilla("oak_log"), [(ANY, bark)], fine=True)
    top = remap(vanilla("oak_log_top"), [(lambda h, s, v: v < 0.45, bark), (ANY, ramp(38, 34, 74))], fine=True)
    leaves = remap(vanilla(leaf_src), [(ANY, leaf)])
    return cleanup(side), cleanup(top), leaves


def sapling(leaf, stem, bud=None):
    """樹苗：照原版 oak_sapling 的結構（細枝＋葉叢，像素顆粒感），bud 是葉間的小花苞顏色。"""
    g = remap(vanilla("oak_sapling"), [(GREEN, leaf), (NOT_GREEN, stem)])
    if bud:
        for (x, y) in ((5, 4), (6, 4), (10, 3), (10, 2)):
            g[y][x] = bud["L"] if y < 4 else bud["B"]
    return cleanup(g)


def hang_stem(g, leaf, stem):
    """懸掛果上方：從樹葉方塊底面垂下來的短梗＋兩片小葉（y 0–4）。"""
    for y in range(0, 4):
        g[y][8] = stem["B"]; g[y][7] = stem["S"] if y > 1 else g[y][7]
    for (x, y, k) in ((5, 1, "B"), (6, 1, "L"), (6, 2, "B"), (4, 2, "S"), (5, 2, "S"),
                      (10, 1, "B"), (9, 1, "L"), (9, 2, "B"), (11, 2, "S"), (10, 2, "S")):
        g[y][x] = leaf[k]


# ---- 波果（SR2 Pogofruit：紅色圓果、表面橘色斑點、頂上咖啡色短梗＋兩片綠葉）
POGO = ramp(4, 82, 88)
POGO_SPOT = ramp(24, 80, 98)


def pogo_fruit(g, cx, cy, r):
    m = disc(cx, cy, r)
    shade(g, m, POGO, spec=((int(cx - r * 0.5), int(cy - r * 0.55)), (int(cx - r * 0.5) + 1, int(cy - r * 0.55))))
    if r >= 2.5:                                                 # 橘色斑點（2 px 簇），照 SR2 圖示的分布
        for dx, dy in ((-0.45, 0.15), (0.35, -0.35), (0.25, 0.45), (-0.05, -0.05)):
            x, y = int(cx + dx * r), int(cy + dy * r)
            for q in ((x, y), (x + 1, y)):
                if q in m and g[q[1]][q[0]] not in (POGO["W"], POGO["O"]):
                    g[q[1]][q[0]] = POGO_SPOT["B"] if dy < 0.3 else POGO_SPOT["S"]
    return m


def pick(name, gen, kind="block", tries=400):
    """從種子 0 起找沒有 ❌、⚠️ 最少的程序貼圖（先清孤兒像素）。"""
    import importlib.util
    spec = importlib.util.spec_from_file_location("ta", ROOT / "tools" / "texture_audit" / "inspect_texture.py")
    ta = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(ta)
    best = None
    for seed in range(tries):
        g = cleanup(gen(seed))
        im = Image.new("RGBA", (16, 16))
        for y in range(16):
            for x in range(16):
                im.putpixel((x, y), g[y][x])
        rep, _ = ta.audit(im, kind)
        levels = [l for _, _, l, _ in rep.rows]
        if "❌" in levels:
            continue
        warn = levels.count("⚠️")
        if best is None or warn < best[0]:
            best = (warn, seed, g)
        if warn == 0:
            break
    if best is None:
        raise SystemExit(f"{name}：找不到沒有 ❌ 的種子")
    print(f"   {name}：種子 {best[1]}（⚠️ {best[0]} 項，零 ❌）")
    return best[2]


# ---- 3D 果實：單一立方體（成熟 6 px、小果 4 px），果皮是專用的小圖塊材質（每個面一張和面一樣大的圖）
# 使用者定案（波果）：模型維持「一個立方體」，要加細節只改這張單層貼圖，不再加模型元素或疊層。
# fruit 貼圖配置（16×16）：(0,0) 成熟側面 6×6、(6,0) 成熟頂面 6×6、(0,6) 成熟底面 6×6、(12,0) 小果側面 4×4、(12,4) 小果頂面 4×4、(12,8) 小果底面 4×4
SKIN_TILES = {
    "side6": (0, 0, ["LLLBBS", "LWBooS", "LBBooS", "BooBBS", "BooBSD", "SSSDDD"]),
    "top6": (6, 0, ["LLLLBB", "LLBBBS", "LBttBS", "LBtgBS", "BBBggS", "BSSSSD"]),
    "bot6": (0, 6, ["BBBBSS", "BSSSSD", "BSooSD", "BSooSD", "SSSSDD", "SDDDDD"]),
    "side4": (12, 0, ["LLBS", "LooS", "BooD", "SSDD"]),
    "top4": (12, 4, ["LLBB", "LttS", "BtgS", "BSSD"]),
    "bot4": (12, 8, ["BBSS", "BSSD", "SSDD", "SDDD"]),
}


def fruit_tex(P, spot, stem, leaf):
    """果皮圖塊：左上亮、右下暗；o＝斑點、W＝反光、t＝果梗、g＝小葉。每個面都是乾淨的小圖，不用雜訊。"""
    g = blank()
    col = {"L": P["L"], "B": P["B"], "S": P["S"], "D": P["D"], "W": P["W"], "o": spot["B"], "t": stem["B"], "g": leaf["B"]}
    for _, (ox, oy, rows) in SKIN_TILES.items():
        for y, r in enumerate(rows):
            for x, ch in enumerate(r):
                g[oy + y][ox + x] = col[ch]
    return g


def skin_uv(tile, d):
    """立方體的某一面要用哪一塊圖：頂面 top、底面 bot、四個側面 side。"""
    size = 6 if tile == 6 else 4
    key = ("top" if d == "up" else "bot" if d == "down" else "side") + str(size)
    ox, oy, _ = SKIN_TILES[key]
    return [ox, oy, ox + size, oy + size]


def blossom():
    """花：6×6 的五瓣小白花（粉色花心），畫在貼圖 x、y 5–10；模型上用和面一樣大的 6×6 窗。"""
    fl, core = ramp(350, 16, 96), ramp(20, 70, 96)
    g = blank()
    for (x, y, k) in ((7, 5, "L"), (8, 5, "B"), (5, 7, "L"), (6, 7, "B"), (9, 7, "B"), (10, 7, "S"), (5, 8, "B"), (6, 8, "S"),
                      (9, 8, "S"), (10, 8, "D"), (6, 10, "B"), (7, 10, "S"), (8, 10, "S"), (9, 10, "D"), (6, 6, "B"), (9, 6, "B"),
                      (6, 9, "S"), (9, 9, "S"), (7, 6, "B"), (8, 6, "S"), (7, 9, "S"), (8, 9, "D")):
        g[y][x] = fl[k]
    for (x, y, k) in ((7, 7, "L"), (8, 7, "B"), (7, 8, "B"), (8, 8, "S")):
        g[y][x] = core[k]
    return g


LAYOUTS = 4                                                      # 每個階段幾種隨機排法（再乘上 4 個方向）


def fruit_spots(stage, layout):
    """這一階段、這一種排法的果實（或花）位置：隨機選 1–3 個面（底面、四個側面），面上的位置也隨機。
    回傳 [(face, u, v)]：u、v 是面上的位置（px），側面的 v 是高度。"""
    import random
    rnd = random.Random(stage * 100 + layout * 7 + 3)
    n = rnd.choice((1, 2) if stage == 1 else (2, 2, 3))
    faces = rnd.sample(["down", "down", "north", "south", "east", "west"], n)
    out = []
    for f in faces:
        if f == "down":
            out.append((f, rnd.uniform(3.5, 12.5), rnd.uniform(3.5, 12.5)))
        else:
            out.append((f, rnd.uniform(3.5, 12.5), rnd.uniform(3.0, 9.0)))
    return out


def fruit_leaves_elements(stage, layout=0):
    """樹葉方塊（完整方塊）＋這一階段的果實元素。座標是方塊內 px（可以超出 0–16，模型允許 −16～32）。
    stage 0：只有樹葉；1：1–2 朵花；2：2–3 顆小果（4 px 立方體）；3：2–3 顆成熟果（6 px 立方體）。
    果實的面與位置每種排法（layout）都不同，方塊狀態再隨機轉 0／90／180／270°。果實只埋 1 px 進樹葉，其餘露在外面。"""
    E = [dict(frm=[0, 0, 0], to=[16, 16, 16], tex="leaves")]
    if stage == 0:
        return E
    for f, u, v in fruit_spots(stage, layout):
        if stage == 1:                                           # 花：貼在面外 0.02 px 的 6×6 平面
            h = 3
            if f == "down":
                E.append(dict(frm=[u - h, -0.02, v - h], to=[u + h, -0.01, v + h], tex="blossom", uv=[5, 5, 11, 11], only="down"))
            else:
                E.append(dict(frm=face_box(f, u, v, h, 0.01, 0.02)[0], to=face_box(f, u, v, h, 0.01, 0.02)[1], tex="blossom", uv=[5, 5, 11, 11], only=f))
            continue
        size = 6 if stage == 3 else 4
        h = size / 2
        out = size - 1                                           # 露出面外的深度（只埋 1 px 進樹葉）
        if f == "down":
            E.append(dict(frm=[u - h, -out, v - h], to=[u + h, size - out, v + h], tex="fruit", tile=size))
            E.append(dict(frm=[u - 0.5, size - out, v - 0.5], to=[u + 0.5, size - out + 1, v + 0.5], tex="stem"))
        else:
            lo, hi = face_box(f, u, v, h, size - out, out)
            E.append(dict(frm=lo, to=hi, tex="fruit", tile=size))
    return E


def face_box(f, u, v, h, inside, outside):
    """側面上的方塊：u 是沿著面的水平位置、v 是高度；往方塊內 inside px、往外 outside px。"""
    y0, y1 = v - h, v + h
    if f == "north":
        return [u - h, y0, -outside], [u + h, y1, inside]
    if f == "south":
        return [u - h, y0, 16 - inside], [u + h, y1, 16 + outside]
    if f == "west":
        return [-outside, y0, u - h], [inside, y1, u + h]
    return [16 - inside, y0, u - h], [16 + outside, y1, u + h]


def pogofruit():
    leaf, stem = ramp(150, 60, 62), ramp(26, 56, 44)
    tree = tree_blocks(ramp(24, 44, 46), ramp(128, 54, 58))
    sap = sapling(ramp(128, 54, 62), stem, bud=ramp(4, 60, 92))
    item = blank()
    pogo_fruit(item, 8, 9.2, 5.6)
    for y in (2, 3):
        item[y][8] = stem["B"]; item[y][9] = stem["S"]
    for (x, y, k) in ((5, 2, "L"), (6, 2, "B"), (6, 3, "B"), (7, 3, "S"), (10, 1, "L"), (11, 1, "B"), (10, 2, "B"), (11, 2, "S"), (12, 2, "S")):
        item[y][x] = leaf[k]
    return dict(sapling=sap, log=tree[0], log_top=tree[1], leaves=tree[2], item=cleanup(item),
                fruit=fruit_tex(POGO, POGO_SPOT, stem, leaf), blossom=blossom())


def model_json(name, stage, layout):
    """Minecraft 方塊模型 JSON（elements）：樹葉＋果實。"""
    els = []
    for e in fruit_leaves_elements(stage, layout):
        f, t = [round(c, 2) for c in e["frm"]], [round(c, 2) for c in e["to"]]
        faces = {}
        for d in ("north", "south", "east", "west", "up", "down"):
            if e.get("only") and d != e["only"]:
                continue
            uv = skin_uv(e["tile"], d) if e["tex"] == "fruit" else [7, 0, 8, 1] if e["tex"] == "stem" else e.get("uv", [0, 0, 16, 16])
            faces[d] = {"texture": "#" + e["tex"], "uv": uv}
            if e["tex"] == "leaves":
                faces[d]["cullface"] = d
        els.append({"from": f, "to": t, "faces": faces})
    return {"render_type": "minecraft:cutout_mipped", "ambientocclusion": True,
            "textures": {"particle": f"mcslime:block/{name}_leaves", "leaves": f"mcslime:block/{name}_leaves",
                         "fruit": f"mcslime:block/{name}_fruit", "blossom": f"mcslime:block/{name}_blossom", "stem": f"mcslime:block/{name}_log"},
            "elements": els}


def _layer(y, kind):
    if kind == "square":
        return [(x, y, z) for x in range(3) for z in range(3)]
    if kind == "plus":
        return [(x, y, z) for x in range(3) for z in range(3) if abs(x - 1) + abs(z - 1) <= 1]
    return [(1, y, 1)]


# 每種果樹的樹形（方塊座標，3×3 佔地，中心是 (1, *, 1)；樹幹是 6 px 細幹 (x0, y0, z0, y1)，單位 px）
# 依 SR2 遊戲內畫面（references/fruit_trees/）：
TREE_SHAPES = {
    "pogofruit": dict(trunk=[(21, 0, 21, 48)], leaves=_layer(2, "square") + _layer(3, "plus") + _layer(4, "center")),             # 中型圓樹
    "mint_mango": dict(trunk=[(21, 0, 21, 32), (23, 32, 22, 64)], leaves=_layer(3, "square") + _layer(4, "plus")),                # 高、樹幹微彎、圓蓬樹冠
    "cuberry": dict(trunk=[(21, 0, 21, 24)], leaves=_layer(1, "square") + _layer(2, "square") + _layer(3, "plus")),               # 矮圓灌木，果掛在樹冠下
    "pomegranite": dict(trunk=[(21, 0, 21, 88)], leaves=_layer(2, "plus") + _layer(3, "square") + _layer(5, "plus")),            # 細高、分層的樹冠
    "phase_lemon": dict(trunk=[(21, 0, 21, 48)], leaves=_layer(2, "plus") + _layer(3, "square") + _layer(4, "plus")),            # 倒錐形樹冠
    "prickle_pear": dict(trunk=[(21, 0, 21, 40)], leaves=_layer(2, "square") + _layer(3, "square") + _layer(4, "plus")),         # 茂密的寬樹冠
    "polaricherry": dict(trunk=[(21, 0, 21, 20)], leaves=_layer(1, "plus") + _layer(2, "square") + _layer(3, "plus")),           # 低矮的深藍圓灌木
}


def tree_preview(name, t, path):
    """用機器預覽的渲染器畫：左邊一棵長大的樹（細樹幹 3 格高、樹葉兩層＋頂一格，樹葉方塊各在不同階段：花／小果／成熟果），
    右邊一排單一樹葉方塊的 4 個階段，最右是樹苗。"""
    sys.path.insert(0, str(HERE.parent / "machines"))
    import importlib
    bm = importlib.import_module("build_machines")
    import numpy as np
    for k in ("log", "log_top", "leaves", "sapling", "fruit", "blossom"):
        g = t[k]
        im = Image.new("RGBA", (16, 16))
        for y in range(16):
            for x in range(16):
                im.putpixel((x, y), g[y][x])
        bm._TEX[f"{name}_{k}"] = np.asarray(im, dtype=np.float32) / 255.0
    TEXMAP = {"leaves": f"{name}_leaves", "fruit": f"{name}_fruit", "blossom": f"{name}_blossom", "stem": f"{name}_log"}
    m = bm.Machine(name, name, 9, 3, 5, "", "", {}, "", [])

    import random
    rnd = random.Random(5)

    def visible(stage, layout, rot):                             # 預覽鏡頭看得到的面：南、東（轉向後）
        turn = {0: {}, 90: {"north": "east", "east": "south", "south": "west", "west": "north"},
                180: {"north": "south", "south": "north", "east": "west", "west": "east"},
                270: {"north": "west", "west": "south", "south": "east", "east": "north"}}[rot]
        return sum(turn.get(f, f) in ("south", "east") for f, _, _ in fruit_spots(stage, layout)) if stage else 0

    def leaf_block(ox, oy, oz, stage, best=False):
        if best:
            layout, rot = max(((l, r) for l in range(LAYOUTS) for r in (0, 90, 180, 270)), key=lambda lr: visible(stage, *lr))
        else:
            layout, rot = rnd.randrange(LAYOUTS), rnd.choice((0, 90, 180, 270))
        for e in fruit_leaves_elements(stage, layout):
            f = [e["frm"][0] + ox, e["frm"][1] + oy, e["frm"][2] + oz]
            to = [e["to"][0] + ox, e["to"][1] + oy, e["to"][2] + oz]
            faces = None
            if e["tex"] == "fruit":
                faces = {d: {"uv": skin_uv(e["tile"], d)} for d in bm.DIRS}
            elif e["tex"] == "stem":
                faces = {d: {"uv": [7, 0, 8, 1]} for d in bm.DIRS}
            elif e.get("uv"):
                faces = {d: {"uv": e["uv"]} for d in bm.DIRS}
            if e.get("only"):
                faces = {e["only"]: {"tex": TEXMAP[e["tex"]], "uv": e["uv"]}}
                m.box(f, to, {}, faces=faces, rot=rot, origin=[ox + 8, oy, oz + 8])
                continue
            m.box(f, to, TEXMAP[e["tex"]], rot=rot, origin=[ox + 8, oy, oz + 8], faces=faces)

    shape = TREE_SHAPES.get(name, TREE_SHAPES["pogofruit"])
    for (x0, y0, z0, y1) in shape["trunk"]:                      # 細樹幹（6 px），可以分段錯開做出彎曲
        m.box([x0, y0, z0], [x0 + 6, y1, z0 + 6], {"side": f"{name}_log", "up": f"{name}_log_top", "down": f"{name}_log_top"},
              faces={d: {"uv": [5, 0, 11, y1 - y0]} for d in ("north", "south", "east", "west")})
    trunk_cells = {(bx, by, bz) for (x0, y0, z0, y1) in shape["trunk"] for by in range(y0 // 16, (y1 + 15) // 16)
                   for bx, bz in [((x0 + 3) // 16, (z0 + 3) // 16)]}
    for (bx, by, bz) in shape["leaves"]:
        if (bx, by, bz) in trunk_cells:
            continue
        below = (bx, by - 1, bz) not in shape["leaves"]
        leaf_block(bx * 16, by * 16, bz * 16, rnd.choice((2, 3, 3, 1)) if below or rnd.random() < 0.4 else 0)
    for i in range(4):                                           # 單一樹葉方塊的 4 階段（往右排）
        leaf_block(64 + i * 24, 16, 24, i, best=True)
    for rot in (45, -45):
        m.box([160, 0, 31.99], [176, 16, 32.01], f"{name}_sapling", rot=rot, origin=[168, 8, 32])
    bm.render(m, s=6).save(path)


INSTALL = "--install" in sys.argv


def save(g, path):
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), g[y][x])
    path.parent.mkdir(parents=True, exist_ok=True)
    if not locked(path):
        im.save(path)
    return path


# ---------------------------------------------------------------- 其他 6 種果樹（同一套：細樹幹、樹葉方塊長立方體果實、隨機位置）
# 果實圖塊字母：大寫 W L B S D＝果實主色階、小寫 w l b s d＝副色階（斑點、花紋、雙色）、t＝果梗、g＝小葉
def tiles_tex(tiles, P, A, stem, leaf):
    col = {**{k: P[k] for k in "WLBSD"}, **{k.lower(): A[k] for k in "WLBSD"}, "t": stem["B"], "g": leaf["B"], "h": leaf["L"]}
    g = blank()
    for key, rows in tiles.items():
        ox, oy, _ = SKIN_TILES[key]
        for y, r in enumerate(rows):
            for x, ch in enumerate(r):
                g[oy + y][ox + x] = col[ch]
    return g


def item_round(P, A, stem, leaf, mask, accents=(), spec=(), top=(8, 3), leaves=((-1, -0.6), (1, 0.7)), pair=((0, 0), (1, 1))):
    """物品：mask 打光＋accents（[(x, y, 'l'/'b'/…)] 副色像素）＋頂上果梗與小葉。"""
    g = blank()
    shade(g, mask, P, spec=spec)
    for x, y, k in accents:                                      # 每個副色點畫成 2 px 斜對（清孤兒像素時不會被吃掉）
        for q in ((x + dx, y + dy) for dx, dy in pair):
            if q in mask:
                g[q[1]][q[0]] = (A if k.islower() else P)[k.upper()]
    tx, ty = top
    if stem:
        g[ty][tx] = stem["B"]; g[ty - 1][tx] = stem["B"]; g[ty - 1][tx + 1] = stem["S"]
    for dx, lean in leaves:
        blade(g, tx + dx, ty, 3, lean, leaf)
    return cleanup(g)


def item_cuberry(P, A, stem, leaf):
    """方莓物品：和晶粉同一個等角立方體輪廓（頂面亮、左面固有、右面暗），種子是 2 px 斜對的黃點，頂上三片綠葉。"""
    import importlib.util
    spec = importlib.util.spec_from_file_location("pp", HERE.parent / "plorts" / "paint_plorts.py")
    pp = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(pp)
    key = {"O": "O", "W": "L", "L": "L", "B": "B", "S": "S", "D": "D", "*": "W"}
    g = blank()
    for y, r in enumerate(pp.TEMPLATE):
        for x, ch in enumerate(r):
            if ch != ".":
                g[y][x] = P[key[ch]]
    for x, y in ((3, 7), (6, 9), (3, 10), (10, 8), (12, 10), (9, 11), (5, 4), (9, 3)):
        g[y][x] = A["B"]; g[y + 1][x + 1] = A["S"] if pp.TEMPLATE[y + 1][x + 1] in "BSD" else A["B"]
    for (x, y, k) in ((6, 1, "L"), (7, 1, "B"), (7, 2, "B"), (8, 1, "B"), (9, 1, "L"), (8, 2, "S"), (5, 2, "B"), (10, 2, "B"), (7, 0, "S"), (8, 0, "S")):
        g[y][x] = leaf[k]
    return cleanup(g)


def hexcube(cx, top, w, h):
    """等角立方體的輪廓（方莓用）：頂面菱形＋兩側面。"""
    m = set()
    for y in range(16):
        for x in range(16):
            dx = abs(x + 0.5 - cx)
            if dx <= w and top + dx * 0.5 <= y + 0.5 <= top + h + (w - dx) * 0.5:
                m.add((x, y))
    return m


def fruit_specs():
    F = {}
    # 薄荷芒果：薄荷綠橢圓果、淡綠葉、灰褐樹皮
    P, A = ramp(150, 52, 84), ramp(120, 40, 92)
    F["mint_mango"] = dict(P=P, A=A, leaf=ramp(110, 46, 70), bark=ramp(32, 30, 52), stem=ramp(26, 56, 44), bud=ramp(60, 30, 96), tiles={
        "side6": ["LLLBBS", "LWLBBS", "LLBBBS", "BBBBBS", "BBBBSD", "SSSDDD"], "top6": ["LLLLBB", "LLBBBS", "LBtgBS", "LBtgBS", "BBBBBS", "BSSSSD"],
        "bot6": ["BBBBSS", "BSSSSD", "BSSSSD", "BSSSSD", "SSSSDD", "SDDDDD"], "side4": ["LLBS", "LWBS", "BBSD", "SSDD"],
        "top4": ["LLBB", "LtgS", "BtgS", "BSSD"], "bot4": ["BBSS", "BSSD", "SSDD", "SDDD"]},
        item=lambda P, A, st, lf: item_round(P, A, st, lf, disc(7.5, 9, 5.2, 5.8), accents=[(4, 6, "l")], spec=((5, 6), (6, 5))))
    # 方莓：紅色方塊草莓、黃色種子、頂上綠葉
    P, A = ramp(354, 82, 88), ramp(48, 70, 98)
    F["cuberry"] = dict(P=P, A=A, leaf=ramp(118, 62, 66), bark=ramp(24, 44, 46), stem=ramp(26, 56, 44), bud=ramp(350, 20, 96), tiles={
        "side6": ["LLlBBS", "LBBBlS", "lBBBBS", "BBlBBS", "BBBBlD", "SlSDDD"], "top6": ["ghLgBh", "gLBBgS", "LBttBS", "hBtgBg", "BgBBgS", "BSgSSD"],
        "bot6": ["BBlBSS", "BSSSlD", "lSSSSD", "BSlSSD", "SSSSlD", "SDDDDD"], "side4": ["LlBS", "LBBl", "lBBD", "SSlD"],
        "top4": ["gLBg", "LttS", "BtgS", "gSSg"], "bot4": ["BlSS", "BSSl", "SlSD", "SDDD"]},
        item=item_cuberry)
    # 石榴（Pomegranite）：灰紫色的岩石果，深色裂紋、頂上小冠
    P, A = ramp(262, 22, 46), ramp(250, 30, 30)
    F["pomegranite"] = dict(P=P, A=A, leaf=ramp(192, 44, 62), bark=ramp(250, 14, 40), stem=ramp(250, 20, 34), bud=ramp(280, 30, 80), tiles={
        "side6": ["LLLBBS", "LWBbBS", "LBbBBS", "BbBBbS", "BBBbSD", "SSSDDD"], "top6": ["LLbLBB", "LbBBbS", "LBttBS", "bBtgBb", "BBbBBS", "BSSbSD"],
        "bot6": ["BBBBSS", "BSbSSD", "BSSbSD", "bSSSSD", "SSbSDD", "SDDDDD"], "side4": ["LLBS", "LbBS", "BBbD", "SSDD"],
        "top4": ["LbBB", "LttS", "BtgS", "BSbD"], "bot4": ["BBSS", "BbSD", "SSbD", "SDDD"]},
        item=lambda P, A, st, lf: item_round(P, A, st, lf, disc(8, 9.2, 5.6), accents=[(x, y, "b") for x, y in ((6, 7), (7, 8), (7, 9), (10, 9), (11, 10), (9, 12), (5, 11))],
                                             spec=((5, 6), (6, 6))))
    # 相位檸檬：黃色檸檬、淡色方格（相位窗格）
    P, A = ramp(48, 76, 94), ramp(54, 40, 99)
    F["phase_lemon"] = dict(P=P, A=A, leaf=ramp(96, 56, 66), bark=ramp(36, 36, 54), stem=ramp(26, 56, 44), bud=ramp(56, 30, 99), tiles={
        "side6": ["llLLBS", "llLLBS", "LLbbBS", "LLbbBS", "BBBBbD", "SSSDdD"], "top6": ["llLLBB", "llLLBS", "LLttbS", "LLtgbS", "BBBBBS", "BSSSSD"],
        "bot6": ["BBbbSS", "BBbbSD", "bbSSSD", "bbSSSD", "SSSSDD", "SDDDDD"], "side4": ["llBS", "llBS", "BBbD", "SSDD"],
        "top4": ["llBB", "ltgS", "BBbS", "BSSD"], "bot4": ["BBSS", "BbSD", "SSDD", "SDDD"]},
        item=lambda P, A, st, lf: item_round(P, A, st, lf, disc(8, 9, 6.0, 4.8) | {(2, 9), (13, 9)},
                                             accents=[(x, y, "l") for x, y in ((4, 6), (8, 6), (6, 8), (10, 8), (4, 10), (8, 10))],
                                             pair=((0, 0), (1, 0), (0, 1), (1, 1)),
                                             spec=((4, 7),), top=(8, 4)))
    # 刺梨：紫色梨形、黃綠色斑點
    P, A = ramp(262, 52, 76), ramp(78, 60, 90)
    F["prickle_pear"] = dict(P=P, A=A, leaf=ramp(140, 50, 58), bark=ramp(30, 40, 46), stem=ramp(26, 56, 44), bud=ramp(300, 30, 96), tiles={
        "side6": ["LLLBBS", "LlBBlS", "LBBBBS", "BBlBBS", "BlBBlD", "SSSDDD"], "top6": ["LLLLBB", "LlBBBS", "LBttlS", "LBtgBS", "BlBBBS", "BSSSSD"],
        "bot6": ["BBBBSS", "BSlSSD", "BSSSlD", "lSSSSD", "SSSlDD", "SDDDDD"], "side4": ["LLBS", "LlBl", "BBBD", "SlDD"],
        "top4": ["LLBB", "LttS", "BtgS", "BSlD"], "bot4": ["BBSS", "BlSD", "SSDD", "SDlD"]},
        item=lambda P, A, st, lf: item_round(P, A, st, lf, disc(8, 10.2, 5.0) | disc(8, 5.6, 3.0),
                                             accents=[(x, y, "l") for x, y in ((6, 6), (9, 5), (5, 9), (10, 9), (7, 11), (11, 12), (5, 13))], spec=((6, 4), (5, 8)), top=(8, 2)))
    # 極地櫻桃：米白＋洋紅雙色（左米白、右洋紅），中間一道凹槽，淡藍綠的冰葉
    P, A = ramp(318, 60, 74), ramp(30, 28, 96)
    F["polaricherry"] = dict(P=P, A=A, leaf=ramp(232, 46, 54), bark=ramp(220, 16, 46), stem=ramp(30, 40, 40), bud=ramp(330, 30, 99), tiles={
        # 上半米白、下半洋紅（水平分色），頂面全米白、底面全洋紅：四個側面和頂／底面的接縫顏色都接得上
        "side6": ["lllllb", "lwlllb", "lllbbs", "LLBBBS", "BBBBSD", "SSSDDD"], "top6": ["llllll", "lwlllb", "lltgbb", "llggbb", "lbbbbs", "bbbbss"],
        "bot6": ["BBBBSS", "BSSSSD", "BSSSSD", "BSSSSD", "SSSSDD", "SDDDDD"], "side4": ["lllb", "lwbs", "LBBS", "SSDD"],
        "top4": ["llll", "ltgb", "lggb", "bbbs"], "bot4": ["BBSS", "BSSD", "SSDD", "SDDD"]},
        item=lambda P, A, st, lf: item_round(P, A, st, lf, disc(8, 9.4, 5.6),
                                             accents=[(x, y, "l") for y in range(3, 16) for x in range(2, 7)], spec=((4, 7), (5, 6))))
    return F


def make_fruit_tree(name, sp):
    tree = tree_blocks(sp["bark"], sp["leaf"])
    return dict(sapling=sapling(sp["leaf"], sp["stem"], bud=sp["bud"]), log=tree[0], log_top=tree[1], leaves=tree[2],
                fruit=tiles_tex(sp["tiles"], sp["P"], sp["A"], sp["stem"], sp["leaf"]), blossom=blossom(),
                item=sp["item"](sp["P"], sp["A"], sp["stem"], sp["leaf"]))


def write_tree(name, t, base, audit, bad):
    import json
    files = {f"block/{name}_sapling": (t["sapling"], "item"), f"block/{name}_log": (t["log"], "block"),
             f"block/{name}_log_top": (t["log_top"], "block"), f"block/{name}_leaves": (t["leaves"], "block"),
             f"block/{name}_fruit": (t["fruit"], "overlay"), f"block/{name}_blossom": (t["blossom"], "overlay"),
             f"item/{name}": (t["item"], "item")}
    for rel, (g, kind) in files.items():
        p = save(g, base / "textures" / f"{rel}.png" if not INSTALL else base / f"{rel}.png")
        r = subprocess.run([sys.executable, "-I", str(audit), str(p), "--kind", kind], capture_output=True, text=True)
        fails = [l for l in r.stdout.splitlines() if "❌" in l]
        bad.append(bool(fails))
        print(("❌ " if fails else "✅ ") + rel + "".join("\n     " + l for l in fails))
    mdir = (ROOT / "src/main/resources/assets/mcslime/models/block") if INSTALL else OUT / "models" / "block"
    mdir.mkdir(parents=True, exist_ok=True)
    for old in mdir.glob(f"{name}_leaves_stage*.json"):
        old.unlink()
    for st in range(4):
        for lay in range(LAYOUTS if st else 1):
            (mdir / f"{name}_leaves_stage{st}_{lay}.json").write_text(json.dumps(model_json(name, st, lay), indent=1) + "\n", encoding="utf-8")
    bs = {"variants": {f"age={st}": [{"model": f"mcslime:block/{name}_leaves_stage{st}_{lay}", **({"y": r} if r else {})}
                                     for lay in range(LAYOUTS if st else 1) for r in (0, 90, 180, 270)] for st in range(4)}}
    bdir = (ROOT / "src/main/resources/assets/mcslime/blockstates") if INSTALL else OUT / "blockstates"
    bdir.mkdir(parents=True, exist_ok=True)
    (bdir / f"{name}_leaves.json").write_text(json.dumps(bs, indent=1) + "\n", encoding="utf-8")


# ---------------------------------------------------------------- 蔬菜作物：原版作物平面（葉子）＋土裡冒出的立方體作物（和果實同一套圖塊材質）
# 胡蘿蔔用原版（使用者決定），這裡做另外 5 種。
def crop_planes(src_name, leaf, stem):
    """葉子：原版作物某一階段的結構，綠色換成這種蔬菜的葉色，非綠色（原版的根頭）去掉或換成莖色。
    使用者回饋「太稀疏」：每一階段再疊上同結構的左右鏡射（錯開 2 px），第 2 階段起再疊一層原版 potatoes 的寬葉，把空隙補滿（原本的像素優先）。"""
    def one(name, mirror=False, shift=0):
        src = vanilla(name)
        if mirror:
            src = [[row[(15 - x + shift) % 16] for x in range(16)] for row in src]
        if stem:
            return remap(src, [(GREEN, leaf), (NOT_GREEN, stem)], drop=lambda x, y, c: y >= 12 and not GREEN(*hue_of(c)))
        return remap(src, [(GREEN, leaf)], drop=lambda x, y, c: not GREEN(*hue_of(c)))

    def fill(g, h):
        for y in range(16):
            for x in range(16):
                if g[y][x][3] == 0 and h[y][x][3]:
                    g[y][x] = h[y][x]
        return g

    out = []
    for st in range(4):
        g = one(f"{src_name}_stage{st}")
        g = fill(g, one(f"{src_name}_stage{st}", mirror=True, shift=2))
        if st >= 2 and src_name != "potatoes":
            g = fill(g, one(f"potatoes_stage{st}", mirror=st == 3))
        out.append(cleanup(de_checker(g)))
    return out


def de_checker(g):
    """拿掉 3×3 棋盤格混色（疊圖時偶爾會出現）：把棋盤中心換成上方像素的顏色。"""
    for _ in range(3):
        hit = False
        for y in range(14):
            for x in range(14):
                a, b = g[y][x], g[y][x + 1]
                if a == b:
                    continue
                if all(g[y + j][x + i] == (a if (i + j) % 2 == 0 else b) for i in range(3) for j in range(3)):
                    g[y + 1][x + 1] = g[y][x + 1]
                    hit = True
        if not hit:
            break
    return g


def veg_specs():
    V = {}
    leaf_stub = lambda c: c
    # 心形甜菜：深紅甜菜、青綠寬葉＋紅莖
    V["heart_beet"] = dict(src="beetroots", leaf=ramp(166, 56, 60), stem=ramp(350, 70, 62), P=ramp(350, 80, 70), A=ramp(336, 50, 92),
        cubes={2: [(8, 8, 4)], 3: [(8, 8, 6)]}, tiles={
        "side6": ["LLLBBS", "LaLBBS", "LBBBBS", "BBBaBS", "BBBBSD", "SSSDDD"], "top6": ["LLgLBB", "LgBgBS", "LBggBS", "LBBBBS", "BBBBBS", "BSSSSD"],
        "bot6": ["BBBBSS", "BSSSSD", "BSSSSD", "BSSSSD", "SSSSDD", "SDDDDD"], "side4": ["LLBS", "LaBS", "BBSD", "SSDD"],
        "top4": ["LgBB", "LggS", "BBBS", "BSSD"], "bot4": ["BBSS", "BSSD", "SSDD", "SDDD"]})
    # Oca Oca：咖啡色小塊莖（3 顆）、紅葉
    V["oca_oca"] = dict(src="potatoes", leaf=ramp(354, 60, 66), stem=None, P=ramp(28, 52, 64), A=ramp(36, 40, 80),
        cubes={2: [(8, 8, 4)], 3: [(6, 6, 4), (10.5, 9, 4), (7, 11, 4)]}, tiles={
        "side6": ["LLLBBS", "LaLBBS", "LBBBaS", "BaBBBS", "BBBBSD", "SSSDDD"], "top6": ["LLgLBB", "LgBBBS", "LBBaBS", "LBBBBS", "BaBBBS", "BSSSSD"],
        "bot6": ["BBBBSS", "BSSSSD", "BSSSSD", "BSSSSD", "SSSSDD", "SDDDDD"], "side4": ["LLBS", "LaBS", "BBSD", "SSDD"],
        "top4": ["LgBB", "gaBS", "BBBS", "BSSD"], "bot4": ["BBSS", "BSSD", "SSDD", "SDDD"]})
    # 怪洋蔥：白色球莖＋紅色漩渦、紫色細葉
    V["odd_onion"] = dict(src="carrots", leaf=ramp(274, 50, 82), stem=None, P=ramp(40, 10, 88), A=ramp(6, 70, 82),
        cubes={2: [(8, 8, 4)], 3: [(8, 8, 6)]}, tiles={
        "side6": ["LLLBBS", "LaaaaS", "LaBBaS", "BaBaaS", "BBBBSD", "SSSDDD"], "top6": ["LLLLBB", "LLggBS", "LgggBS", "LBggBS", "BBBBBS", "BSSSSD"],
        "bot6": ["BBBBSS", "BSSSSD", "BSaaSD", "BSaaSD", "SSSSDD", "SDDDDD"], "side4": ["LaaS", "LaBS", "BaaD", "SSDD"],
        "top4": ["LLBB", "LggS", "BggS", "BSSD"], "bot4": ["BBSS", "BaaD", "SSDD", "SDDD"]})
    # 銀色歐防風：米灰色根頭（環紋）、淡灰綠細葉
    V["silver_parsnip"] = dict(src="carrots", leaf=ramp(100, 26, 66), stem=None, P=ramp(40, 14, 80), A=ramp(200, 8, 94),
        cubes={2: [(8, 8, 4)], 3: [(8, 8, 6)]}, tiles={
        "side6": ["LaLBBS", "LLLBBS", "SSSSSD", "LBBBBS", "BBBBSD", "SSSDDD"], "top6": ["LLLLBB", "LLggBS", "LgggBS", "LBggBS", "BBBBBS", "BSSSSD"],
        "bot6": ["BBBBSS", "BSSSSD", "BSSSSD", "BSSSSD", "SSSSDD", "SDDDDD"], "side4": ["LaBS", "SSSD", "BBSD", "SSDD"],
        "top4": ["LLBB", "LggS", "BggS", "BSSD"], "bot4": ["BBSS", "BSSD", "SSDD", "SDDD"]})
    # 水生菜：紫色外葉包著青色菜心（菜球）
    V["water_lettuce"] = dict(src="potatoes", leaf=ramp(284, 44, 58), stem=None, P=ramp(180, 62, 84), A=ramp(282, 46, 66),
        cubes={2: [(8, 8, 4)], 3: [(8, 8, 6)]}, tiles={
        "side6": ["BLBBBS", "LBBBBS", "llllbs", "lbbbbs", "bbbbsd", "sssddd"], "top6": ["llllll", "lLLBBl", "lLWBSl", "lBBSSl", "lBSSSl", "llllll"],
        "bot6": ["bbbbss", "bsssd", "bsssd", "bsssd", "sssdd", "sdddd"], "side4": ["LBBS", "llbs", "bbsd", "ssdd"],
        "top4": ["llll", "lLBl", "lBSl", "llll"], "bot4": ["bbss", "bssd", "ssdd", "sddd"]})
    return V


def veg_tiles_tex(tiles, P, A, leaf):
    col = {**{k: P[k] for k in "WLBSD"}, "a": A["B"], "l": A["L"], "b": A["B"], "s": A["S"], "d": A["D"], "g": leaf["B"]}
    g = blank()
    for key, rows in tiles.items():
        ox, oy, _ = SKIN_TILES[key]
        for y, r in enumerate(rows):
            for x, ch in enumerate(r.ljust(len(rows[0]), r[-1])):
                g[oy + y][ox + x] = col[ch]
    return g


def veg_items():
    """物品圖示（照 SR2 圖示重畫）。"""
    out = {}
    # 心形甜菜：深紅心形＋青綠大葉
    P, L, st = ramp(350, 80, 70), ramp(166, 56, 62), ramp(350, 70, 62)
    g = blank()
    m = disc(6, 9, 3.4) | disc(10.5, 9, 3.4) | {(x, y) for y in range(9, 16) for x in range(16) if abs(x + 0.5 - 8.25) <= (15.5 - y) * 0.95}
    m = {p for p in m if p[1] >= 6}
    shade(g, m, P, spec=((5, 8), (6, 7)))
    for (x, y) in ((9, 11), (10, 12)):
        g[y][x] = ramp(336, 50, 92)["B"]
    leafm = {(x, y) for y in range(16) for x in range(16) if ((x + 0.5 - 4.6) * 0.8 + (y + 0.5 - 4.2) * 0.6) ** 2 / 10 + ((x + 0.5 - 4.6) * -0.6 + (y + 0.5 - 4.2) * 0.8) ** 2 / 3.2 <= 1}
    leafm -= m
    shade(g, leafm, L, spec=((3, 3),))
    for i in range(4):                                            # 葉脈
        q = (3 + i, 3 + i // 2)
        if q in leafm:
            g[q[1]][q[0]] = L["S"]
    for x0, lean, n in ((8, 0.0, 4), (9, 0.8, 4)):
        blade(g, x0, 6, n, lean, L, st)
    out["heart_beet"] = cleanup(g)
    # Oca Oca：三顆咖啡色塊莖＋紅葉
    P, L = ramp(28, 52, 64), ramp(354, 60, 66)
    g = blank()
    for cx, cy, rx, ry in ((10.5, 9.0, 3.2, 2.8), (5.2, 10.2, 3.0, 2.6), (8.6, 13.0, 3.0, 2.2)):    # 由後往前畫，每顆都有自己的外框
        mm = disc(cx, cy, rx, ry)
        for (x, y) in list(mm):
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                q = (x + dx, y + dy)
                if 0 <= q[0] < 16 and 0 <= q[1] < 16 and q not in mm:
                    g[q[1]][q[0]] = P["O"]
        for q in mm:
            g[q[1]][q[0]] = CLEAR
        shade(g, mm, P, spec=((int(cx - 1), int(cy - 1)),), outline=False)
        for (x, y) in ((int(cx), int(cy)), (int(cx) + 1, int(cy))):          # 芽眼
            if (x, y) in mm:
                g[y][x] = ramp(36, 40, 80)["B"]
    for x0, lean, n in ((7, -0.7, 5), (8, 0.3, 6), (9, 1.0, 4)):
        blade(g, x0, 7, n, lean, L)
    out["oca_oca"] = cleanup(g)
    # 怪洋蔥：白色球莖＋紅色漩渦＋紫色細葉
    P, A, L = ramp(40, 10, 88), ramp(6, 70, 82), ramp(272, 52, 60)
    g = blank()
    m = disc(8, 10.5, 5.0) | {(x, y) for y in range(4, 7) for x in range(16) if abs(x + 0.5 - 8) <= (y - 3) * 0.9}
    shade(g, m, P, spec=((5, 8), (6, 7)))
    for (x, y) in ((8, 10), (9, 10), (9, 11), (8, 12), (7, 12), (6, 11), (6, 10), (6, 9), (7, 8), (8, 8), (9, 8), (10, 9), (11, 10), (11, 11)):
        g[y][x] = A["B"]                                          # 紅色漩渦（由中心往外繞）
    for x0, lean, n in ((7, -0.9, 4), (8, -0.2, 5), (9, 0.8, 4)):
        blade(g, x0, 4, n, lean, L)
    out["odd_onion"] = cleanup(g)
    # 銀色歐防風：斜放的米灰色長根＋淡灰綠葉
    P, L = ramp(40, 14, 80), ramp(100, 26, 66)
    g = blank()
    m = set()
    for i in range(12):
        t = i / 11
        cx, cy, r = 3 + t * 8, 13 - t * 8, 0.6 + t * 2.2
        m |= {(x, y) for y in range(16) for x in range(16) if (x + 0.5 - cx) ** 2 + (y + 0.5 - cy) ** 2 <= r * r}
    shade(g, m, P, spec=((9, 5), (10, 5)))
    for (x, y) in ((5, 10), (6, 11), (8, 8), (9, 9)):
        if (x, y) in m:
            g[y][x] = P["S"]
    for lean, n in ((0.2, 4), (0.9, 4), (1.6, 3)):
        blade(g, 12, 4, n, lean, L)
    out["silver_parsnip"] = cleanup(g)
    # 水生菜：紫色外葉、青色菜心漩渦
    P, A = ramp(282, 46, 66), ramp(180, 62, 84)
    g = blank()
    shade(g, disc(8, 9, 6.2, 5.8), P)
    inner = disc(8.5, 8, 3.6)
    for (x, y) in inner:
        g[y][x] = A["L"] if x + y < 15 else A["B"] if x + y < 18 else A["S"]
    for (x, y) in ((7, 7), (8, 7), (9, 8)):
        g[y][x] = A["W"]
    out["water_lettuce"] = cleanup(g)
    # 月露花蜜：紫色泡泡裡的青綠色漩渦液體
    P, A = ramp(190, 72, 92), ramp(158, 62, 70)                  # 青藍色液珠＋右下一道綠色漩渦
    g = blank()
    m = disc(8, 8.5, 6.2)
    shade(g, m, P, spec=((5, 5), (6, 5), (5, 6)))
    for (x, y) in m:
        if (y + 0.5) - 8.5 > -(x + 0.5 - 8) * 0.9 + math.sin((x + 0.5) * 0.6) * 1.3 + 1 and g[y][x] != P["O"]:
            g[y][x] = A["S"] if (x, y) not in disc(8, 8.5, 5.0) else A["B"] if y > 10 else A["L"]
    out["moondew_nectar"] = cleanup(g)
    return out


VEG_RISE = {}                                                   # 作物方塊離土面的高度（px）；使用者決定維持原本（貼著土面）


# ---- 水生菜（依 SR2 遊戲內影片重做；references/veg_crops/water_lettuce_*）：
#      不是高麗菜，而是「蓮座」：一圈往上張開的藍色大葉片（半透明蠟質、葉緣淡青、葉基帶紫粉），中間一顆小小的紫色菜心（頂上青色）。
#      繪製前設定卡見 docs/art_spec_v7/foods/README_water_lettuce.md。每個階段各一套貼圖，葉片照實際大小畫（1 texel = 1 px）。
LOTUS = {   # stage: (菜心邊長, 外葉 寬, 外葉 高, 內葉 寬, 內葉 高)
    0: (0, 4, 5, 0, 0),
    1: (4, 6, 7, 0, 0),                                          # 使用者回饋：中心菜心再大一點
    2: (6, 8, 10, 6, 8),
    3: (8, 10, 12, 8, 10),
}


# 水生菜的連續色帶（使用者回饋：藍、紫、淺藍要自然過渡）：紫粉 → 紫 → 藍紫 → 藍 → 淺藍 → 淡藍 → 淡青，
# 每階 ΔH 約 15–25°、ΔV 約 4–8%，畫的時候在交界用 2 px 的錯開像素簇過渡（不是棋盤格）。
LETTUCE_BAND = [(300, 38, 78), (282, 42, 75), (258, 48, 74), (228, 56, 78), (212, 48, 86), (198, 38, 92), (184, 30, 96)]


def band(i, shade=0):
    """色帶第 i 階（可為小數，四捨五入），shade>0 往暗（背光面：V −10%、往藍紫 +6°）。"""
    i = max(0, min(len(LETTUCE_BAND) - 1, i))
    h, s_, v = LETTUCE_BAND[int(round(i))]
    return H(h + 6 * shade, s_ + 4 * shade, v - 10 * shade)


def band_px(x, y, f, shade=0):
    """把連續的色帶位置 f 量化成一階，在兩階交界用 2×2 像素簇錯開（自然過渡）。"""
    lo = math.floor(f)
    frac = f - lo
    cluster = ((x // 2) * 7 + (y // 2) * 3) % 4 / 4 + 0.125     # 2×2 簇的門檻
    return band(lo + (1 if frac > cluster else 0), shade)


def lotus_petal(stage, W, Hh):
    """一片葉子（倒卵形、頂端圓、往下收窄成葉基），畫在貼圖底部中央、和葉子實際一樣大。
    顏色沿色帶過渡：葉基紫粉 → 紫 → 藍（葉身）→ 淺藍 → 葉緣淡青；越成熟葉身越藍、越飽和。"""
    g = blank()
    if not W:
        return g
    body = {0: 3.6, 1: 3.3, 2: 3.1, 3: 3.0}[stage]                    # 葉身在色帶上的位置（幼葉偏淺藍）
    top = 16 - Hh
    for y in range(top, 16):
        t = (y + 0.5 - top) / Hh                                 # 0 葉頂 → 1 葉基
        half = W / 2 * (math.sqrt(max(0.0, 1 - ((t - 0.42) / 0.58) ** 2)) if t < 0.42 else 1 - (t - 0.42) / 0.58 * 0.72)
        for x in range(16):
            dx = x + 0.5 - 8
            if abs(dx) > half + 0.15:
                continue
            edge = half - abs(dx)                                # 離葉緣的距離
            f = body
            f -= max(0.0, (t - 0.55) / 0.45) * 3.0                # 往葉基漸漸變紫粉
            if edge < 1.1:
                f += 2.2 if dx < 0 or t < 0.3 else 1.2           # 葉緣：受光側淡青、背光側淺藍
            elif edge < 2.0:
                f += 1.0                                         # 葉緣內側的緩衝淺藍
            elif stage >= 2 and abs(abs(dx) - (1 - t) * W * 0.35) < 0.5 and 0.3 < t < 0.75:
                f += 0.8                                         # 側脈
            shade = 1 if (dx > 1.5 and t > 0.45 and edge >= 1.1) else 0
            if abs(dx) < 0.6 and 0.25 < t < 0.8:
                shade = 1                                        # 主脈較深
            g[y][x] = band_px(x, y, f, shade)
    return cleanup(g)


def cabbage_textures(stage=3):
    """回傳 (菜心側面, 菜心頂面, 外葉, 內葉)：每個階段各一套。
    菜心不是純紫：側面由下往上 紫粉 → 紫 → 藍紫 → 藍 → 淺藍，最上緣淡青；頂面中間淡青、往外漸漸變藍、外圈藍紫。"""
    import random
    rnd = random.Random(40 + stage)
    hs, W, Hh, W2, H2 = LOTUS[stage]
    side, top = blank(), blank()
    n = max(1, hs)
    for y in range(16):
        for x in range(16):
            u = min(1.0, y / n)                                   # 0 頂 → 1 底（菜心側面只用到最上面 hs 列）
            f = 5.6 - u * 5.0 + (0.6 if (x * 5 + y * 3) % 11 == 0 else 0)
            side[y][x] = band_px(x, y, f, 1 if x > 11 else 0)
    for _ in range(10):                                          # 柔和斑駁（2 px 簇，往色帶上或下一階）
        x, y = rnd.randrange(16), rnd.randrange(n)
        f = 5.6 - min(1.0, y / n) * 5.0 + rnd.choice((-1, 1))
        for dx in (0, 1):
            side[y][(x + dx) % 16] = band(f)
    for y in range(16):
        for x in range(16):
            r = math.hypot(x + 0.5 - 8, y + 0.5 - 8)
            f = 6.0 - r / max(1.0, hs / 2) * 3.4                  # 中心淡青 → 外圈藍紫
            top[y][x] = band_px(x, y, f, 1 if (x - 8) + (y - 8) > hs * 0.6 else 0)
    return cleanup(side), cleanup(top), lotus_petal(stage, W, Hh), lotus_petal(stage, W2, H2)


def cabbage_elements(stage):
    """回傳 [dict(frm, to, tex, uv{face:uv}, tilt/rot, origin)]，座標是方塊內 px（土面 y = -1）。"""
    hs, W, Hh, W2, H2 = LOTUS[stage]
    E = []
    off = hs / 2 + 0.4
    uv = [8 - W / 2, 16 - Hh, 8 + W / 2, 16]
    for d, axis, deg in (("north", "x", -22.5), ("south", "x", 22.5), ("west", "z", 22.5), ("east", "z", -22.5)):
        if stage == 0 and d in ("west", "east"):
            continue
        if d in ("north", "south"):
            z = 8 - off if d == "north" else 8 + off
            frm, to, faces = [8 - W / 2, -1, z], [8 + W / 2, -1 + Hh, z], ("north", "south")
        else:
            x = 8 - off if d == "west" else 8 + off
            frm, to, faces = [x, -1, 8 - W / 2], [x, -1 + Hh, 8 + W / 2], ("east", "west")
        E.append(dict(frm=frm, to=to, tex="leaf", uv={f: uv for f in faces}, tilt=(axis, deg),
                      origin=[(frm[0] + to[0]) / 2, -1, (frm[2] + to[2]) / 2]))
    if W2:                                                       # 內圈兩片斜向交叉的葉子（轉 45°）
        uv2 = [8 - W2 / 2, 16 - H2, 8 + W2 / 2, 16]
        for rot in (45, -45):
            E.append(dict(frm=[8 - W2 / 2, -1, 8], to=[8 + W2 / 2, -1 + H2, 8], tex="leaf2", uv={"north": uv2, "south": uv2},
                          rot=rot, origin=[8, -1, 8]))
    if hs:
        lo, hi = 8 - hs / 2, 8 + hs / 2
        E.append(dict(frm=[lo, -1, lo], to=[hi, -1 + hs, hi], tex="head",
                      uv={d: [8 - hs / 2, 0, 8 + hs / 2, hs] for d in ("north", "south", "east", "west")},
                      top_uv=[8 - hs / 2, 8 - hs / 2, 8 + hs / 2, 8 + hs / 2]))
    return E


def cabbage_model_json(name, stage):
    els = []
    for e in cabbage_elements(stage):
        faces = {d: {"texture": "#" + e["tex"], "uv": [round(v, 2) for v in u]} for d, u in e["uv"].items()}
        if e["tex"] == "head":
            faces["up"] = {"texture": "#head_top", "uv": e["top_uv"]}
        el = {"from": [round(v, 2) for v in e["frm"]], "to": [round(v, 2) for v in e["to"]], "faces": faces}
        if e.get("tilt"):
            el["rotation"] = {"origin": e["origin"], "axis": e["tilt"][0], "angle": e["tilt"][1]}
        elif e.get("rot"):
            el["rotation"] = {"origin": e["origin"], "axis": "y", "angle": e["rot"]}
        els.append(el)
    return {"ambientocclusion": False, "render_type": "minecraft:cutout",
            "textures": {"particle": f"mcslime:block/{name}_leaf_stage{stage}", "head": f"mcslime:block/{name}_head_stage{max(1, stage)}",
                         "head_top": f"mcslime:block/{name}_head_top_stage{max(1, stage)}", "leaf": f"mcslime:block/{name}_leaf_stage{stage}",
                         "leaf2": f"mcslime:block/{name}_leaf2_stage{max(2, stage)}"},
            "elements": els}


def veg_model_json(name, stage, cubes):
    """作物模型：原版 crop 的 4 片平面（葉子）＋從土裡冒出來的立方體作物。水生菜改用高麗菜模型。"""
    if name == "water_lettuce":
        return cabbage_model_json(name, stage)
    els = []
    for (f, t, faces) in (([4, -1, 0], [4, 15, 16], ("west", "east")), ([12, -1, 0], [12, 15, 16], ("west", "east")),
                          ([0, -1, 4], [16, 15, 4], ("north", "south")), ([0, -1, 12], [16, 15, 12], ("north", "south"))):
        els.append({"from": f, "to": t, "shade_direction_override": "up",
                    "faces": {faces[0]: {"uv": [0, 0, 16, 16], "texture": "#crop"}, faces[1]: {"uv": [16, 0, 0, 16], "texture": "#crop"}}})
    for (cx, cz, size) in cubes.get(stage, []):
        h = size / 2
        rise = VEG_RISE.get(stage, 0)
        els.append({"from": [cx - h, -1 + rise, cz - h], "to": [cx + h, size - 1 + rise, cz + h],
                    "faces": {d: {"texture": "#produce", "uv": skin_uv(size if size in (4, 6) else 4, d)} for d in ("north", "south", "east", "west", "up")}})
    return {"ambientocclusion": False, "render_type": "minecraft:cutout",
            "textures": {"particle": f"mcslime:block/{name}_stage{stage}", "crop": f"mcslime:block/{name}_stage{stage}", "produce": f"mcslime:block/{name}_produce"},
            "elements": els}


def veg_preview(V, planes, produce, path):
    """每種一列：耕地上 4 個生長階段（原版 farmland_moist）。"""
    sys.path.insert(0, str(HERE.parent / "machines"))
    import importlib
    bm = importlib.import_module("build_machines")
    import numpy as np

    def reg(key, g):
        im = Image.new("RGBA", (16, 16))
        for y in range(16):
            for x in range(16):
                im.putpixel((x, y), g[y][x])
        bm._TEX[key] = np.asarray(im, dtype=np.float32) / 255.0
    m = bm.Machine("veg", "veg", 4, len(V), 2, "", "", {}, "", [])
    for row, name in enumerate(V):
        reg(f"{name}_produce", produce[name])
        for st in range(4):
            reg(f"{name}_s{st}", planes[name][st])
            ox, oz = st * 20, row * 22
            m.box([ox, 0, oz], [ox + 16, 15, oz + 16], {"up": "mc:farmland_moist", "side": "mc:dirt", "down": "mc:dirt"})
            if name == "water_lettuce":
                hs_, ht_, lf_, lf2_ = cabbage_textures(st)
                reg("cab_head", hs_); reg("cab_top", ht_); reg("cab_leaf", lf_); reg("cab_leaf2", lf2_)
                for e in cabbage_elements(st):
                    f = [e["frm"][0] + ox, e["frm"][1] + 15, e["frm"][2] + oz]
                    t = [e["to"][0] + ox, e["to"][1] + 15, e["to"][2] + oz]
                    tex = {"head": "cab_head", "leaf": "cab_leaf", "leaf2": "cab_leaf2"}[e["tex"]]
                    faces = {d: {"uv": u, "tex": tex} for d, u in e["uv"].items()}
                    if e["tex"] == "head":
                        faces["up"] = {"tex": "cab_top", "uv": e["top_uv"]}
                    org = [e["origin"][0] + ox, e["origin"][1] + 15, e["origin"][2] + oz] if e.get("origin") else None
                    if e["tex"] != "head":                       # 平面：給一點厚度，雙面都畫
                        if e["tex"] == "leaf2" or e.get("tilt", ("", 0))[0] == "x":
                            f[2] -= 0.01; t[2] += 0.01
                        else:
                            f[0] -= 0.01; t[0] += 0.01
                    m.box(f, t, {} if e["tex"] != "head" else tex, faces=faces, tilt=e.get("tilt"), rot=e.get("rot", 0), origin=org)
                continue
            for (f, t, faces) in (([4, 14, 0], [4.01, 30, 16], ("west", "east")), ([12, 14, 0], [12.01, 30, 16], ("west", "east")),
                                  ([0, 14, 4], [16, 30, 4.01], ("north", "south")), ([0, 14, 12], [16, 30, 12.01], ("north", "south"))):
                m.box([f[0] + ox, f[1], f[2] + oz], [t[0] + ox, t[1], t[2] + oz], {}, faces={d: {"tex": f"{name}_s{st}", "uv": [0, 0, 16, 16]} for d in faces})
            for (cx, cz, size) in V[name]["cubes"].get(st, []):
                h = size / 2
                rise = VEG_RISE.get(st, 0)
                m.box([ox + cx - h, 14 + rise, oz + cz - h], [ox + cx + h, 14 + size + rise, oz + cz + h], f"{name}_produce",
                      faces={d: {"uv": skin_uv(size, d)} for d in bm.DIRS})
    bm.render(m, s=6).save(path)


def main():
    import json
    audit = ROOT / "tools" / "texture_audit" / "inspect_texture.py"
    base = RES if INSTALL else OUT
    bad = []
    trees = {"pogofruit": pogofruit()}
    for name, sp in fruit_specs().items():
        trees[name] = make_fruit_tree(name, sp)
    pv = HERE / "previews"
    pv.mkdir(exist_ok=True)
    for name, t in trees.items():
        write_tree(name, t, base, audit, bad)
        tree_preview(name, t, pv / f"{name}_tree.png")
    # 蔬菜
    V = veg_specs()
    items = veg_items()
    planes, produce = {}, {}
    for name, v in V.items():
        planes[name] = crop_planes(v["src"], v["leaf"], v["stem"])
        produce[name] = veg_tiles_tex(v["tiles"], v["P"], v["A"], v["leaf"])
        if name == "water_lettuce":
            files = {}
            for st in range(4):                                  # 每個階段各一套貼圖
                hs_, ht_, lf_, lf2_ = cabbage_textures(st)
                if st:
                    files[f"block/{name}_head_stage{st}"] = (hs_, "overlay")
                    files[f"block/{name}_head_top_stage{st}"] = (ht_, "overlay")
                files[f"block/{name}_leaf_stage{st}"] = (lf_, "item")
                if st >= 2:
                    files[f"block/{name}_leaf2_stage{st}"] = (lf2_, "item")
            for pat in (f"{name}_head.png", f"{name}_head_top.png", f"{name}_leaf.png"):
                for old in (OUT / "textures" / "block").glob(pat):
                    old.unlink()
            for old in (OUT / "textures" / "block").glob(f"{name}_stage*.png"):
                old.unlink()
            for old in (OUT / "textures" / "block").glob(f"{name}_produce.png"):
                old.unlink()
        else:
            files = {f"block/{name}_stage{i}": (g, "item") for i, g in enumerate(planes[name])}
            files[f"block/{name}_produce"] = (produce[name], "overlay")
        files[f"item/{name}"] = (items[name], "item")
        for rel, (g, kind) in files.items():
            p = save(g, base / "textures" / f"{rel}.png" if not INSTALL else base / f"{rel}.png")
            r = subprocess.run([sys.executable, "-I", str(audit), str(p), "--kind", kind], capture_output=True, text=True)
            fails = [l for l in r.stdout.splitlines() if "❌" in l]
            bad.append(bool(fails))
            print(("❌ " if fails else "✅ ") + rel + "".join("\n     " + l for l in fails))
        mdir = (ROOT / "src/main/resources/assets/mcslime/models/block") if INSTALL else OUT / "models" / "block"
        mdir.mkdir(parents=True, exist_ok=True)
        for st in range(4):
            (mdir / f"{name}_crop_stage{st}.json").write_text(json.dumps(veg_model_json(name, st, v["cubes"]), indent=1) + "\n", encoding="utf-8")
        bdir = (ROOT / "src/main/resources/assets/mcslime/blockstates") if INSTALL else OUT / "blockstates"
        bdir.mkdir(parents=True, exist_ok=True)
        bs = {"variants": {f"age={st}": [{"model": f"mcslime:block/{name}_crop_stage{st}", **({"y": r} if r else {})} for r in (0, 90, 180, 270)] for st in range(4)}}
        (bdir / f"{name}_crop.json").write_text(json.dumps(bs, indent=1) + "\n", encoding="utf-8")
    p = save(items["moondew_nectar"], base / "textures" / "item/moondew_nectar.png" if not INSTALL else base / "item/moondew_nectar.png")
    r = subprocess.run([sys.executable, "-I", str(audit), str(p), "--kind", "item"], capture_output=True, text=True)
    bad.append("❌" in r.stdout)
    print(("❌ " if "❌" in r.stdout else "✅ ") + "item/moondew_nectar")
    veg_preview(V, planes, produce, pv / "veg_crops.png")
    refname = {"heart_beet": "heartbeet", "oca_oca": "ocaoca", "odd_onion": "oddonion", "silver_parsnip": "silverparsnip",
               "water_lettuce": "waterlettuce", "moondew_nectar": "moondewnectar"}
    sheet = Image.new("RGBA", (len(refname) * 136 + 8, 272), (52, 54, 64, 255))
    for i, name in enumerate(refname):
        im = Image.new("RGBA", (16, 16))
        for y in range(16):
            for x in range(16):
                im.putpixel((x, y), items[name][y][x])
        sheet.alpha_composite(im.resize((128, 128), Image.NEAREST), (8 + i * 136, 4))
        ref = Image.open(REF / f"{refname[name]}_sr2.png").convert("RGBA")
        ref = ref.crop(ref.getbbox()); ref.thumbnail((120, 120))
        sheet.alpha_composite(ref, (12 + i * 136, 140))
    sheet.save(pv / "veg_items.png")
    # 物品對照：本作（放大）｜SR2 圖示
    refname = {"pogofruit": "pogofruit", "mint_mango": "mintmango", "cuberry": "cuberry", "pomegranite": "pomegranite",
               "phase_lemon": "phaselemon", "prickle_pear": "pricklepear", "polaricherry": "polaricherry"}
    sheet = Image.new("RGBA", (len(trees) * 136 + 8, 272), (52, 54, 64, 255))
    for i, (name, t) in enumerate(trees.items()):
        im = Image.new("RGBA", (16, 16))
        for y in range(16):
            for x in range(16):
                im.putpixel((x, y), t["item"][y][x])
        sheet.alpha_composite(im.resize((128, 128), Image.NEAREST), (8 + i * 136, 4))
        ref = Image.open(REF / f"{refname[name]}_sr2.png").convert("RGBA")
        ref = ref.crop(ref.getbbox()); ref.thumbnail((120, 120))
        sheet.alpha_composite(ref, (12 + i * 136, 140))
    sheet.save(pv / "fruit_items.png")
    print("FAILED" if any(bad) else "ALL PASS (no ❌)")


if __name__ == "__main__":
    main()
