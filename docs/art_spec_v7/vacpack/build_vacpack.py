"""真空槍（Vacpack）：SR2 造型的 3D 手持模型＋物品欄平面圖示

用法：python3 docs/art_spec_v7/vacpack/build_vacpack.py [--install]
  預設輸出到 docs/art_spec_v7/vacpack/generated/；--install 寫進 src/main/resources/assets/mcslime/。
  previews/ 有 3D 預覽（用機器預覽的渲染器）與圖示放大圖。

繪製前設定卡（minecraft-texture-crafter Step 0）
1. 是什麼：牧場主的主要工具，吸入／射出史萊姆與晶粉的真空槍（SR2 Vacpack，原版塗裝 Original）。
2. 特性：射出成型的硬塑膠外殼（橘黃，半光澤、柔和明暗）＋烤漆深灰金屬槍管（啞光）＋自發光的青色儲存槽窗（80／20：
   大面積低彩度灰與橘，小面積高彩度青），槍口是一圈橘色護環＋藍色內環＋深色吸入口（凹陷，光影和凸起相反）。
3. 現實參考：吸塵器／吹葉機的塑膠外殼與吸口；水槍的透明儲水槽。
4. 原版基準：item/crossbow_standby、item/spyglass（手持器械的 1 px 冷色外框、左上光源）；方塊貼圖部分照 block/smooth_stone 的 1 px 斜面外框。
參考：references/vacpack/（wiki.gg 的 IconVacPalette_Original、YouTube 縮圖）。

模型座標（px）：槍口朝 −z，x 中心 8，y 中心 8；長 28（z 0–28）。物品模型座標允許 −16～32。
"""
from __future__ import annotations

import colorsys
import importlib.util
import json
import math
import subprocess
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
INSTALL = "--install" in sys.argv
OUT = (ROOT / "src/main/resources/assets/mcslime") if INSTALL else HERE / "generated"


def H(h, s, v, a=255):
    r, g, b = colorsys.hsv_to_rgb((h % 360) / 360, max(0, min(100, s)) / 100, max(0, min(100, v)) / 100)
    return (round(r * 255), round(g * 255), round(b * 255), a)


# 色盤（亮部往黃、暗部往藍紫）
ORG = dict(W=H(46, 40, 99), L=H(40, 70, 99), B=H(32, 84, 96), b=H(30, 84, 92), S=H(20, 86, 82), D=H(10, 82, 66), O=H(356, 74, 48))
YEL = dict(W=H(54, 34, 99), L=H(48, 66, 99), B=H(42, 84, 97), S=H(34, 86, 86), D=H(24, 84, 70))
GUN = dict(W=H(210, 6, 78), L=H(214, 9, 68), B=H(220, 12, 58), b=H(222, 13, 55), S=H(228, 16, 49), D=H(238, 19, 40), O=H(248, 22, 30))   # 使用者：深灰柔和一點（明度提高、對比收窄）
CYAN = dict(W=H(172, 26, 99), L=H(180, 50, 98), B=H(188, 74, 94), S=H(198, 80, 80), D=H(210, 78, 62))
BLUE = dict(L=H(204, 56, 96), B=H(214, 74, 88), S=H(226, 80, 70))
CLEAR = (0, 0, 0, 0)


def blank(c=CLEAR, n=16):
    return [[c] * n for _ in range(n)]


def cleanup(g):
    """清孤兒像素：周圍 8 格沒有同色的，換成鄰居裡明度最接近的顏色。"""
    lum = lambda c: 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]
    n = len(g)
    for _ in range(3):
        for y in range(n):
            for x in range(n):
                c = g[y][x]
                if c[3] == 0:
                    continue
                nb = [g[y + dy][x + dx] for dy in (-1, 0, 1) for dx in (-1, 0, 1)
                      if (dx or dy) and 0 <= x + dx < n and 0 <= y + dy < n and g[y + dy][x + dx][3]]
                if nb and c not in nb:
                    g[y][x] = min(nb, key=lambda q: abs(lum(q) - lum(c)))
    return g


def bevel(g, P, inset=0):
    """1 px 斜面外框：上、左亮，下、右暗。"""
    n = len(g)
    for i in range(inset, n - inset):
        g[inset][i] = P["L"]; g[i][inset] = P["L"]
        g[n - 1 - inset][i] = P["D"]; g[i][n - 1 - inset] = P["S"]
    g[n - 1 - inset][n - 1 - inset] = P["D"]
    return g


# ---------------------------------------------------------------- 方塊貼圖（模型用）
def tex_orange():
    """橘色塑膠外殼：大面積固有色，上方一道淡亮帶、下方淡暗帶，2 px 柔和簇。"""
    g = blank(ORG["B"])
    for y in range(16):
        for x in range(16):
            if y < 3 and (x // 2) % 3 != 2:
                g[y][x] = ORG["L"]
            elif y > 12 and (x // 2) % 3 != 1:
                g[y][x] = ORG["S"]
            elif (x + y * 3) % 7 in (0, 1) and 3 <= y <= 12:
                g[y][x] = ORG["b"]
            elif (x * 2 + y) % 9 == 0 and 3 <= y <= 12:
                g[y][x] = ORG["L"]
    return bevel(g, ORG)


def tex_gun():
    """深灰金屬：橫向拉絲（2–4 px 的亮、暗短條）＋ 1 px 斜面。"""
    g = blank(GUN["B"])
    for y in range(16):
        for x in range(16):
            if y % 3 == 1 and (x + y) % 6 < 3:
                g[y][x] = GUN["L"]
            elif y % 3 == 2 and (x * 2 + y) % 7 < 3:
                g[y][x] = GUN["b"]
            elif (x + y) % 5 == 0:
                g[y][x] = GUN["b"]
    return bevel(g, GUN)


def tex_stripe():
    """後方儲氣筒：黃黑相間的 4 px 環帶（每帶上緣亮、下緣暗）。"""
    g = blank()
    for y in range(16):
        band = (y // 4) % 2
        for x in range(16):
            P = YEL if band == 0 else GUN
            k = "L" if y % 4 == 0 else "S" if y % 4 == 3 else "B"
            g[y][x] = P[k]
    for y in range(16):
        g[y][0] = (YEL if (y // 4) % 2 == 0 else GUN)["L"]; g[y][15] = (YEL if (y // 4) % 2 == 0 else GUN)["D"]
    return g


def tex_window():
    """青色儲存槽窗（自發光）：1 px 深灰框＋青色玻璃，3 道直向深色隔條（SR2 窗裡的 |||），左上一塊亮反光。回傳 (底圖, 發光層)。"""
    g = blank(GUN["S"])
    glow = blank()
    for y in range(1, 15):
        for x in range(1, 15):
            k = "W" if (x < 4 and y < 4) else "L" if y < 6 else "B" if y < 11 else "S"
            bar = x in (5, 9) or x in (6, 10) and y > 12
            c = GUN["D"] if bar else CYAN[k]
            g[y][x] = c
            if not bar:
                glow[y][x] = c
    for i in range(16):
        g[0][i] = GUN["B"]; g[i][0] = GUN["B"]; g[15][i] = GUN["L"]; g[i][15] = GUN["L"]   # 凹陷：上左暗框、下右亮框
    return g, glow


def tex_muzzle():
    """槍口正面：橘色護環 → 藍色內環 → 深色吸入口（凹陷：洞的左上暗、右下有一點反光）。回傳 (底圖, 發光層)。"""
    g = blank()
    glow = blank()
    for y in range(16):
        for x in range(16):
            r = math.hypot(x + 0.5 - 8, y + 0.5 - 8)
            lit = (x + y) < 15
            if r <= 8.0:
                g[y][x] = ORG["L" if lit else "S"] if r > 6.4 else ORG["B"] if r > 5.4 else None
            if r <= 5.4:
                g[y][x] = BLUE["L" if lit else "S"] if r > 4.2 else None
                if r > 4.2:
                    glow[y][x] = g[y][x]
            if r <= 4.2:
                g[y][x] = GUN["D"] if lit else GUN["S"] if r > 2.5 else GUN["O"]
            if g[y][x] is None:
                g[y][x] = CLEAR
    return g, glow


# ---------------------------------------------------------------- 物品欄圖示（16×16，沿 y = 15 − x 對角線：槍口在右上、儲氣筒在左下）
# 照 SR2 圖示：深灰槍身為主、橘色外殼包在中段、大塊青色窗、右上一個大的橘色槍口環（藍內環＋深洞）、左下黃黑條紋儲氣筒。
ICON = [
    "...........oOOO.",
    "..........OaaaAO",
    ".........OabbbbO",
    "........oOabhhbs",
    ".......oGgabhhbs",
    "......oGgksbbbsO",
    ".....oaAAksssOO.",
    "....oaawcCAoo...",
    "...oaAwcCcAs....",
    "..ooAcCCcAso....",
    ".oyyoAAAAso.....",
    "oyYyyosssko.....",
    "oykYyyookgo.....",
    "oyykkyo.ogko....",
    ".oyyyo...oo.....",
    "..ooo...........",
]
ICON_KEY = {"o": GUN["O"], "O": ORG["O"], "a": ORG["L"], "A": ORG["B"], "s": ORG["S"], "b": BLUE["B"], "h": GUN["O"],
            "G": GUN["L"], "g": GUN["B"], "k": GUN["S"], "w": CYAN["W"], "c": CYAN["L"], "C": CYAN["B"],
            "y": YEL["B"], "Y": YEL["L"]}


def icon():
    return [[ICON_KEY.get(ch, CLEAR) for ch in row.ljust(16, ".")[:16]] for row in ICON]


# ---------------------------------------------------------------- 3D 模型
sys.path.insert(0, str(HERE.parent / "machines"))
spec = importlib.util.spec_from_file_location("bm", HERE.parent / "machines" / "build_machines.py")


GRIP_SHIFT = (0, 3, -13)   # 使用者：握的位置不對 → 整把槍平移，讓握把落在手持點（物品原點 8,8,8）


def build_model(bm, texmap):
    m = bm.Machine("vacpack", "真空槍", 1, 2, 1, "", "", {}, "", [])
    T = texmap
    # 槍口：10×10 方塊＋轉 45° 的同尺寸方塊（八角形護環），正面貼槍口圖
    for rot in (0, 45):
        m.box([3, 3, 0], [13, 13, 3], T["orange"], rot=rot, origin=[8, 8, 1.5],
              faces={"north": {"tex": T["muzzle"], "glow": T["muzzle_glow"]}} if rot == 0 else None)
    m.box([4, 4, 3], [12, 12, 4], T["gun"])                      # 槍口後的深色頸圈
    m.box([5, 5, 4], [11, 11, 13], T["gun"])                     # 槍管
    m.box([4, 3, 12], [12, 12, 23], T["orange"])                 # 本體（橘色外殼）
    m.box([3.9, 4, 13], [12.1, 11, 22], T["gun"],                # 兩側青色窗（凸出 0.1 px）
          faces={"east": {"tex": T["window"], "glow": T["window_glow"]}, "west": {"tex": T["window"], "glow": T["window_glow"]}})
    m.box([5, 12, 13], [11, 13.5, 22], T["gun"])                 # 背上提把座
    m.box([6.5, -3, 19], [9.5, 3, 22.5], T["gun"], tilt=("x", 22.5), origin=[8, 3, 21])   # 握把（往後傾，靠後：手握在這裡，後面只剩短短的儲氣筒，不會穿進身體）
    m.box([6.8, 1, 15], [9.2, 3, 19], T["gun"])                  # 扳機護弓（握把前方）
    m.box([4.5, 4, 23], [11.5, 11, 28], T["stripe"], faces={d: {"uvrot": 90} for d in ("east", "west", "up", "down")})   # 後方黃黑儲氣筒
    m.box([5.5, 5, 28], [10.5, 10, 29], T["gun"])                # 尾蓋
    dx, dy, dz = GRIP_SHIFT
    for e in m.el:
        for k in ("from", "to", "origin"):
            e[k] = [e[k][0] + dx, e[k][1] + dy, e[k][2] + dz]
    return m


def main():
    bm = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(bm)
    tex = {"orange": bevel(cleanup(tex_orange()), ORG), "gun": bevel(cleanup(tex_gun()), GUN), "stripe": tex_stripe()}
    tex["window"], tex["window_glow"] = tex_window()
    tex["muzzle"], tex["muzzle_glow"] = tex_muzzle()
    ic = icon()
    names = {k: f"vacpack_{k}" for k in tex}
    tdir = OUT / "textures"
    (tdir / "item").mkdir(parents=True, exist_ok=True)
    audit = ROOT / "tools" / "texture_audit" / "inspect_texture.py"
    bad = 0

    def save(g, path):
        n = len(g)
        im = Image.new("RGBA", (n, n))
        for y in range(n):
            for x in range(n):
                im.putpixel((x, y), g[y][x])
        im.save(path)
        return im
    for k, g in tex.items():
        p = tdir / "item" / f"{names[k]}.png"
        im = save(g, p)
        bm._TEX[names[k]] = np.asarray(im, dtype=np.float32) / 255.0
        kind = "overlay" if k.endswith("glow") or k in ("muzzle", "window", "stripe") else "chiseled"   # 不平鋪的面貼圖只查色彩規則
        r = subprocess.run([sys.executable, "-I", str(audit), str(p), "--kind", kind], capture_output=True, text=True)
        fails = [l for l in r.stdout.splitlines() if "❌" in l]
        bad += bool(fails)
        print(("❌ " if fails else "✅ ") + names[k] + "".join("\n     " + l for l in fails))
    p = tdir / "item" / "vacpack.png"
    save(ic, p)
    r = subprocess.run([sys.executable, "-I", str(audit), str(p), "--kind", "item"], capture_output=True, text=True)
    fails = [l for l in r.stdout.splitlines() if "❌" in l]
    bad += bool(fails)
    print(("❌ " if fails else "✅ ") + "vacpack (icon)" + "".join("\n     " + l for l in fails))

    m = build_model(bm, names)
    pv = HERE / "previews"
    pv.mkdir(exist_ok=True)
    bm.render(m, s=14).save(pv / "vacpack_3d.png")
    Image.open(p).resize((256, 256), Image.NEAREST).save(pv / "vacpack_icon.png")

    # 匯出模型 JSON（Minecraft 物品模型）：元素＋手持顯示角度
    els = bm.export_json(m)["elements"] if "elements" in bm.export_json(m) else None
    data = bm.export_json(m)
    model = {"textures": {"particle": "mcslime:item/vacpack_orange", **{v: f"mcslime:item/{v}" for v in names.values()}},
             "elements": data.get("elements") or data.get("parts") or [],
             "display": {
                 "firstperson_righthand": {"rotation": [0, 0, 0], "translation": [3, 1, -2], "scale": [0.6, 0.6, 0.6]},
                 "firstperson_lefthand": {"rotation": [0, 0, 0], "translation": [3, 1, -2], "scale": [0.6, 0.6, 0.6]},
                 "thirdperson_righthand": {"rotation": [-90, 0, 0], "translation": [1.5, 3, -1], "scale": [0.45, 0.45, 0.45]},
                 "thirdperson_lefthand": {"rotation": [-90, 0, 0], "translation": [1.5, 3, -1], "scale": [0.45, 0.45, 0.45]},
                 "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.4, 0.4, 0.4]},
                 "fixed": {"rotation": [0, 90, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]}}}
    mdir = OUT / "models" / "item"
    mdir.mkdir(parents=True, exist_ok=True)
    (mdir / "vacpack_held.json").write_text(json.dumps(model, indent=1) + "\n", encoding="utf-8")
    (mdir / "vacpack.json").write_text(json.dumps({"parent": "minecraft:item/handheld", "textures": {"layer0": "mcslime:item/vacpack"}}, indent=2) + "\n", encoding="utf-8")
    idir = OUT / "items"
    idir.mkdir(parents=True, exist_ok=True)
    (idir / "vacpack.json").write_text(json.dumps({"model": {
        "type": "minecraft:select", "property": "minecraft:display_context",
        "cases": [{"when": ["gui", "ground", "fixed"], "model": {"type": "minecraft:model", "model": "mcslime:item/vacpack"}}],
        "fallback": {"type": "minecraft:model", "model": "mcslime:item/vacpack_held"}}}, indent=2) + "\n", encoding="utf-8")
    print("FAILED" if bad else "ALL PASS (no ❌)")


if __name__ == "__main__":
    main()
