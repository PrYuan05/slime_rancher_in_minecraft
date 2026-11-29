#!/usr/bin/env python3
"""mcslime art_spec_v7 — 9 台現有機器的方塊模型（Minecraft 元素格式）＋貼圖預覽。

執行（repo 根目錄，先跑 paint_textures.py）：
  python3 docs/art_spec_v7/machines/build_machines.py
輸出：
  docs/art_spec_v7/machines/machines.json            每台機器的元素清單（from/to/rotation/faces，Minecraft 方塊模型格式，px）
  docs/art_spec_v7/machines/previews/<id>.png        貼圖預覽（原版方向明暗：頂 1.0、南北 0.8、東西 0.6；發光層全亮）
  docs/art_spec_v7/machines/previews/_all.png        總覽

座標：x 往機器右側、y 往上、z 往機器正面（south）。原點＝佔地左後下角。16 px = 1 格。
圓柱：cyl16() 用 8 根繞 y 軸旋轉 22.5° 倍數的長條組成正 16 邊形（原版模型允許的角度），不再用階梯圓。
貼圖密度固定 16 texel／格：大於 16 px 的面以 16 px 重複（匯出時切成 ≤16 px 的元素），小面用 uv 裁切，不拉伸。
"""
from __future__ import annotations

import json
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
TEXDIR = HERE / "textures"
ROOT = HERE.parents[2]
EXTRA_TEX = {   # 專案現有貼圖（菜園用）
    "nutrient_soil": ROOT / "src/main/resources/assets/mcslime/textures/block/nutrient_soil.png",
    "nutrient_soil_side": ROOT / "src/main/resources/assets/mcslime/textures/block/nutrient_soil_side.png",
    "nutrient_overlay": ROOT / "src/main/resources/assets/mcslime/textures/block/nutrient_overlay.png",
    "nutrient_crystal": ROOT / "src/main/resources/assets/mcslime/textures/block/nutrient_crystal.png",
    "slime_carrot_stage3": ROOT / "src/main/resources/assets/mcslime/textures/block/slime_carrot_stage3.png",
    "water_lettuce_stage3": ROOT / "src/main/resources/assets/mcslime/textures/block/water_lettuce_stage3.png",
}

_TEX = {}
# 原版貼圖（mc:xxx）只在預覽時讀取，不放進 repo：從環境變數 MC_VANILLA_TEXTURES（原版 assets/minecraft/textures 目錄）讀；
# 找不到時用一個平均色代替，腳本照樣能跑。
import os
VANILLA_DIR = Path(os.environ.get("MC_VANILLA_TEXTURES", "/tmp/claude-0/-home-user-slime-rancher-in-minecraft/9c8566cb-8f8f-5ce7-8a14-2edf5efb6490/scratchpad/vanilla/x/assets/minecraft/textures"))
VANILLA_FALLBACK = {"spruce_log": (0.33, 0.23, 0.12), "spruce_planks": (0.45, 0.33, 0.19), "stripped_spruce_log": (0.45, 0.33, 0.2),
                    "white_wool": (0.92, 0.92, 0.9), "lime_wool": (0.44, 0.73, 0.1), "spruce_log_top": (0.4, 0.3, 0.18)}


def tex(name):
    if name not in _TEX:
        if name.startswith("mc:"):
            n = name[3:]
            p = VANILLA_DIR / "block" / f"{n}.png"
            if p.exists():
                _TEX[name] = np.asarray(Image.open(p).convert("RGBA"), dtype=np.float32)[:16, :16] / 255.0
            else:
                a = np.ones((16, 16, 4), np.float32)
                a[..., :3] = VANILLA_FALLBACK.get(n, (0.5, 0.5, 0.5))
                _TEX[name] = a
        else:
            p = EXTRA_TEX.get(name, TEXDIR / f"{name}.png")
            _TEX[name] = np.asarray(Image.open(p).convert("RGBA"), dtype=np.float32) / 255.0
    return _TEX[name]


# ---------------------------------------------------------------- 文字（照原版字型：font/include/default.json 的點陣字＋陰影＋名牌底）
_FONT = None


def mc_font():
    global _FONT
    if _FONT is None:
        _FONT = {" ": (None, 4)}
        fd = VANILLA_DIR.parent / "font" / "include" / "default.json"
        if fd.exists():
            for pv in json.loads(fd.read_text(encoding="utf-8"))["providers"]:
                if pv.get("type") != "bitmap":
                    continue
                img = Image.open(VANILLA_DIR / pv["file"].split(":")[1]).convert("RGBA")
                rows = pv["chars"]
                cw, ch = img.width // len(rows[0]), img.height // len(rows)
                for r, row in enumerate(rows):
                    for c, k in enumerate(row):
                        if k in _FONT or k == "\u0000":
                            continue
                        cell = img.crop((c * cw, r * ch, c * cw + cw, r * ch + ch))
                        a = np.asarray(cell)[..., 3]
                        cols = np.where(a.max(0) > 0)[0]
                        if len(cols):
                            _FONT[k] = (cell.crop((0, 0, cols.max() + 1, ch)).resize((cols.max() + 1, 8), Image.NEAREST) if ch != 8 else cell.crop((0, 0, cols.max() + 1, 8)), cols.max() + 2)
    return _FONT


def label_image(parts, bg=True, shadow=True):
    """一行文字（浮空名牌或牌面上的字），1 字型像素 = 1 px：[(物品貼圖路徑或 None, 文字, (r,g,b))]。物品圖示 8×8（像聊天列的物品圖示）。
    原版 Font 的畫法：每字寬＋1 px 間距、陰影＝字色 ×0.25 往右下 1 px；底是名牌的半透明黑（alpha 0.25）。"""
    F = mc_font()
    items = []
    for icon, text, col in parts:
        if icon:
            items.append(("icon", icon if isinstance(icon, Image.Image) else Image.open(icon).convert("RGBA").resize((8, 8), Image.LANCZOS), 9, None))
        for k in text:
            g, adv = F.get(k, F[" "]) if k in F else (None, 6)
            items.append(("ch", g, adv, col))
    w = sum(it[2] for it in items) - 1
    im = Image.new("RGBA", (w + 2, 10), (0, 0, 0, 64) if bg else (0, 0, 0, 0))
    x = 1
    for kind, g, adv, col in items:
        if kind == "icon":
            im.alpha_composite(g, (x, 1))
        elif g is not None:
            a = np.asarray(g)[..., 3:4] > 0
            sh = Image.fromarray(np.where(a, np.array([*(int(c * 0.25) for c in col), 255]), 0).astype(np.uint8), "RGBA")
            fg = Image.fromarray(np.where(a, np.array([*col, 255]), 0).astype(np.uint8), "RGBA")
            if shadow:
                im.alpha_composite(sh, (x + 1, 2))
            im.alpha_composite(fg, (x, 1))
        x += adv
    return im


# ---------------------------------------------------------------- 模型
DIRS = ("north", "south", "east", "west", "up", "down")


class Machine:
    def __init__(self, mid, name_zh, w, d, h, existing, notes, hotspots, anim, refs):
        self.id, self.name_zh, self.w, self.d, self.h = mid, name_zh, w, d, h
        self.existing, self.notes, self.hotspots, self.anim, self.refs = existing, notes, hotspots, anim, refs
        self.el = []
        self.extra_views = []
        self.labels = []        # 浮在方塊上方的文字（BER 畫，面向鏡頭）：(錨點 xyz px, [(icon 路徑 | None, 文字, 顏色), ...])

    def box(self, frm, to, t, rot=0.0, origin=None, glow=None, faces=None, bake=True, tilt=None):
        """t：貼圖名（全部面）或 {'side','up','down','south','north','east','west'} 的 dict；faces：個別面的 {'tex','uv','glow'}。"""
        fd = {}
        for dname in DIRS:
            if isinstance(t, dict):
                tn = t.get(dname) or (t.get("side") if dname not in ("up", "down") else t.get(dname, t.get("side")))
            else:
                tn = t
            if tn is None:
                continue
            fd[dname] = {"tex": tn}
            if glow and (glow is True or dname in glow):
                fd[dname]["glow"] = tn + "_glow"
        for k, v in (faces or {}).items():
            fd.setdefault(k, {}).update(v)
        if origin is None:
            origin = [(frm[0] + to[0]) / 2, frm[1], (frm[2] + to[2]) / 2]
        self.el.append({"from": list(frm), "to": list(to), "rot": rot, "origin": list(origin), "faces": fd, "bake": bake, "tilt": tilt})
        return self

    def cyl16(self, cx, cz, r, y0, y1, side, up=None, glow=False, bake=True):
        """正 16 邊形柱：8 根長條（寬 = 2r·tan11.25°），旋轉 0、±22.5、±45、±67.5、90。r 是邊心距。
        8 根長條的頂面互相重疊、方向各不同，所以頂面一律只取貼圖中央的一個平色 texel（uv 8,8–9,9），
        看起來是一整片；頂面要有圖案時，另外疊一塊內接的方形頂板（cap_square）。"""
        s = 2 * r * math.tan(math.radians(11.25))
        cap = up or side
        for k, ang in enumerate((0, 22.5, 45, 67.5, 90, -67.5, -45, -22.5)):
            dy = 0.004 * k                                        # 頂面極小高度差，避免共面 z-fighting
            self.box([cx - r, y0, cz - s / 2], [cx + r, y1 + dy, cz + s / 2],
                     {"side": side, "up": cap, "down": cap}, rot=ang, origin=[cx, y0, cz],
                     glow=("north", "south", "east", "west") if glow else None, bake=bake,
                     faces={"up": {"uv": [8, 8, 9, 9]}, "down": {"uv": [8, 8, 9, 9]},
                            **({d: {"uv": [4, 5, 4 + min(9, s), min(11, 5 + (y1 - y0))]} for d in ("north", "south", "east", "west")}
                               if side == "lime_light" else {})})            # 燈條貼圖的萊姆綠在第 3–12 欄、第 5–10 列，側面從 (4, 5) 開始取
        return self

    def cap_square(self, cx, cz, r, y, t, glow=False, h=0.5):
        """內接在 16 邊形頂面上的方形頂板（邊長 = 1.41r），承載功能口等圖案；uv 從 16×16 貼圖中央裁切，不拉伸。"""
        a = r * 1.41 / 2
        lo, hi = 8 - min(a, 8), 8 + min(a, 8)
        return self.box([cx - a, y, cz - a], [cx + a, y + h, cz + a], {"up": t, "side": t}, glow=("up",) if glow else None,
                        faces={"up": {"uv": [lo, lo, hi, hi]}})


# ---------------------------------------------------------------- 9 台機器
M: list[Machine] = []


def machine(*a, **k):
    m = Machine(*a, **k)
    M.append(m)
    return m


# 1. 精煉爐（玩家蓋 3×3×3 結構 → 終端組成 → 變成 SR2 的球形精煉爐）
REF_PATTERN = [                                                              # 由後（z=0）往前（z=2）；B 底座、C 外殼、T 終端、. 空氣
    ["BBB", "BBB", "BBB"],                                                   # 第 1 層（y=0）
    ["CCC", "C.C", "CTC"],                                                   # 第 2 層（y=1）：中間留空當爐膛，正面中間是終端
    [".C.", "CCC", ".C."],                                                   # 第 3 層（y=2）：十字形，四角留空 → 輪廓接近圓形
]
m = machine("refinery_unformed", "精煉爐結構（玩家要蓋的 3×3×3）", 3, 3, 3, "refinery（終端）＋ refinery_casing ＋ refinery_base",
            "玩家照藍圖蓋：第 1 層 9 塊底座、第 2 層 8 塊（7 外殼＋正面中間的終端，中心留空）、第 3 層十字形 5 塊外殼。蓋好後對終端操作即組成。",
            {"終端（refinery）": "空手右鍵：結構完整就組成；不完整時顯示缺哪幾格（幽靈方塊）"},
            "組成時從終端往外一格一格亮起萊姆綠，最後換成球形外觀", ["fandom_Refinery_SR2.jpg"])
for ly, layer in enumerate(REF_PATTERN):
    for lz, row in enumerate(layer):
        for lx, ch in enumerate(row):
            if ch == ".":
                continue
            f, to_ = [lx * 16, ly * 16, lz * 16], [lx * 16 + 16, ly * 16 + 16, lz * 16 + 16]
            if ch == "B":
                m.box(f, to_, {"up": "refinery_base_top", "side": "refinery_base_side", "down": "refinery_casing"})
            elif ch == "C":
                m.box(f, to_, "refinery_casing")
            else:
                m.box(f, to_, "refinery_casing", faces={"south": {"tex": "refinery_terminal_front", "glow": "refinery_terminal_front_glow"}})

m = machine("refinery", "精煉爐 Refinery（組成後）", 3, 3, 4, "refinery",
            "SR2 精煉爐：深槍灰球殼（16 邊形分層疊出球體）、中段淺灰環帶、頂上三根煙囪（萊姆綠環發光）、正面投入艙口（萊姆綠凸環＋深色投入孔，上方橘色護簷）、四角直立管線、橘黃底座。",
            {"正面投入艙口（原本終端那格）": "射入／丟入晶粉與資源（送進物品的地方）",
             "艙口上方的護簷": "空手右鍵開精煉爐 GUI（原本終端的功能）"},
            "投入時艙口萊姆綠環亮一圈、煙囪冒一團白煙；運作中三根煙囪的綠環依序呼吸",
            ["fandom_Refinery_SR2.jpg（使用者提供的 Fandom 圖示）"])
m.box([0, 0, 0], [48, 2, 48], {"up": "refinery_casing", "side": "refinery_base_side"},
      faces={d: {"uv": [0, 4, 16, 6]} for d in ("north", "south", "east", "west")})
m.box([1, 2, 1], [47, 4, 47], {"up": "refinery_base_top", "side": "refinery_base_side"},
      faces={d: {"uv": [0, 0, 16, 2]} for d in ("north", "south", "east", "west")})
CY, RS = 26.0, 22.0                                                          # 球心 y、球半徑：撐滿 3×3×3（寬 44 px ≈ 2.75 格，底 y 4、頂 y 48）
bands = [4, 6, 9, 13, 18, 24, 30, 35, 40, 44, 47, 48]
for k, (y0, y1) in enumerate(zip(bands, bands[1:])):
    yn = min(max(CY, y0), y1)                                                # 這一層裡最靠近球心的高度 → 半徑最大處
    r = math.sqrt(max(0.0, RS * RS - (yn - CY) ** 2))
    m.cyl16(24, 24, r, y0, y1, "refinery_shell", up="refinery_casing")      # 頂面取外殼貼圖中央的中灰色
    w = 2 * r * math.tan(math.radians(11.25))
    for q in range(8):
        for d in ("north", "south", "east", "west"):
            m.el[-1 - q]["faces"][d]["uv"] = [0, (k * 5) % 12, min(16, w), (k * 5) % 12 + (y1 - y0)]
m.cyl16(24, 24, 22.8, 27, 31, "metal_band", up="metal_band")                 # 中段淺灰環帶
for cx, y0, y1 in ((13, 42, 52), (24, 45, 56), (35, 42, 52)):                # 三根煙囪（中間最高），冒出結構頂部；頂端一圈萊姆綠
    m.cyl16(cx, 24, 3.0, y0, y1 - 1.8, "metal_band", up="metal_band")
    m.cyl16(cx, 24, 3.4, y1 - 1.8, y1, "lime_light", up="refinery_casing", glow=True)
for phi in (45, 135, 225, 315):                                              # 四根管線：上段貼著球身直立，下段斜 22.5° 往外接到底座
    a = math.radians(phi)
    ux, uz = math.cos(a), math.sin(a)
    tx_, tz_ = 24 + ux * 22.0, 24 + uz * 22.0
    m.box([tx_ - 1, 14, tz_ - 1], [tx_ + 1, 27, tz_ + 1], "metal_band")       # 上段（接到環帶）
    bx_, bz_ = 24 + ux * 25.2, 24 + uz * 25.2                                # 下段的底端（在底座上）
    yr = -phi
    tilt = 22.5
    while yr <= -90:
        yr += 180; tilt = -tilt
    while yr > 90:
        yr -= 180; tilt = -tilt
    m.box([bx_ - 1, 4, bz_ - 1], [bx_ + 1, 15, bz_ + 1], "metal_band", rot=yr, tilt=("z", tilt), origin=[bx_, 4, bz_])
m.box([16.5, 8, 42.0], [31.5, 24, 46.5], "refinery_casing",                  # 正面投入艙口（原本終端那格）
      faces={"south": {"tex": "refinery_hatch", "glow": "refinery_hatch_glow", "uv": [0.5, 0, 15.5, 16]}})
m.box([15.5, 24, 41.0], [32.5, 26, 47.5], {"up": "refinery_base_top", "side": "refinery_base_side"},   # 艙口上方的橘色護簷
      faces={d: {"uv": [0, 0, 16, 2]} for d in ("north", "south", "east", "west")})


# 2. 晶粉市場（村莊）：三個獨立方塊＋用它們和原版方塊拼成的攤位
# 價格像告示牌一樣寫在牌面上（BER 用原版字型畫在方塊正面，不浮空、不畫死在貼圖上）；圖示是物品本身的貼圖。
ZF = 12                                                                      # 預覽合成圖：1 texel = 12 px
PLANK = "mc:spruce_planks"
SPECIES = ["pink", "honey", "puddle"] + list(json.loads((HERE.parent / "slime_specs.json").read_text(encoding="utf-8"))["species"])
CHALK_TXT = {"": (236, 236, 222), "up": (140, 232, 120), "down": (240, 128, 112), "flat": (190, 196, 186)}
INK_TXT = (58, 28, 17)
TREND_CH = {"up": "▲", "down": "▼", "flat": "-"}
EMERALD = VANILLA_DIR / "item" / "emerald.png"


def plort_icon(sp, size):
    p = ROOT / "src/main/resources/assets/mcslime/textures/item" / f"{sp}_plort.png"
    if not p.exists():                                                       # 還沒做物品貼圖的品種：預覽暫用 SR2 圖示（只給人看）
        p = next((HERE.parent / "references" / "icons").glob(f"{sp}_plort_sr*.png"))
    im = Image.open(p).convert("RGBA")
    im = im.crop(im.getbbox())
    side = max(im.size)
    sq = Image.new("RGBA", (side, side))
    sq.paste(im, ((side - im.width) // 2, (side - im.height) // 2))
    return sq.resize((size, size), Image.NEAREST if size % 16 == 0 and side == 16 else Image.LANCZOS)


def demo_price(sp):
    h = sum(map(ord, sp))
    return 2 + h % 14, ("up", "down", "flat")[h % 3]


def put_text(img, parts, x, y, fp):
    """把一行字照原版字型畫到牌面上（fp = 每個字型像素幾 px；像告示牌：沒有底色、沒有陰影）。x 為 None 時水平置中。"""
    t = label_image(parts, bg=False, shadow=False)
    t = t.crop((1, 0, t.width - 1, 10))
    t = t.resize((t.width * fp, t.height * fp), Image.NEAREST)
    img.alpha_composite(t, (int((img.width - t.width) / 2) if x is None else int(x), int(y)))


def board_face(W, H, entries, page=None):
    """W×H 塊相連的價格看板牌面（RGBA，W·16·ZF × H·16·ZF）。
    外圍用 market_chalk_tile 的 2 px 木框，相連的那一側換成無框的 market_chalk；
    1×1＝單品模式（大圖示＋一行價格）；2 塊以上＝清單模式（標題列＋每列一種晶粉）。"""
    tile = np.asarray(Image.open(TEXDIR / "market_chalk_tile.png").convert("RGBA"))
    plain = np.asarray(Image.open(TEXDIR / "market_chalk.png").convert("RGBA"))
    face = Image.new("RGBA", (W * 16 * ZF, H * 16 * ZF))
    for cy in range(H):
        for cx in range(W):
            L, R, U, D = cx > 0, cx < W - 1, cy > 0, cy < H - 1
            c = plain.copy()
            for y in range(16):
                for x in range(16):
                    fl, fr, fu, fd = x < 2 and not L, x > 13 and not R, y < 2 and not U, y > 13 and not D
                    if fl or fr or fu or fd:                         # 外框：相連那一側的框條延伸過去（取框條中段），角只在兩側都不相連時才有
                        sx = x if (fl or fr) else (7 if x < 2 else 8 if x > 13 else x)
                        sy = y if (fu or fd) else (7 if y < 2 else 8 if y > 13 else y)
                        c[y, x] = tile[sy, sx]
            face.paste(Image.fromarray(c).resize((16 * ZF, 16 * ZF), Image.NEAREST), (cx * 16 * ZF, cy * 16 * ZF))
    fp = ZF // 3                                                             # 1 字型像素 = 1/3 texel（縮放 1/48 格）
    if W == H == 1:
        sp, price, tr = entries[0]
        face.alpha_composite(plort_icon(sp, 8 * ZF), (4 * ZF, 2 * ZF))
        put_text(face, [(Image.open(EMERALD).convert("RGBA").resize((8, 8), Image.LANCZOS), f" {price}", CHALK_TXT[""]),
                        (None, " " + TREND_CH[tr], CHALK_TXT[tr])], None, 10.5 * ZF, fp)
        return face
    row = 3.5 * ZF
    rows = int((H * 16 - 4) * ZF // row)
    colw = (W * 16 - 4) * ZF / W
    put_text(face, [(Image.open(EMERALD).convert("RGBA").resize((8, 8), Image.LANCZOS), " Plort Prices" + (f"  {page}" if page else ""), CHALK_TXT[""])],
             None, 2 * ZF + 0.5 * ZF, fp)
    for i, (sp, price, tr) in enumerate(entries[:(rows - 1) * W]):
        col, r = divmod(i, rows - 1)
        x, y = 2 * ZF + col * colw + 1 * ZF, 2 * ZF + (r + 1) * row + 0.5 * ZF
        put_text(face, [(plort_icon(sp, 8), f" {price}", CHALK_TXT[""]), (None, " " + TREND_CH[tr], CHALK_TXT[tr])], x, y, fp)
    return face


def sign_face(sp):
    """價格牌：上排晶粉 ▸ 綠寶石兩個物品圖示（y 3–7）、下方墨水字價格（1 字型像素 = 0.5 texel，縮放 1/32 格）。"""
    face = Image.open(TEXDIR / "market_sign.png").convert("RGBA").resize((16 * ZF, 16 * ZF), Image.NEAREST)
    face.alpha_composite(plort_icon(sp, 5 * ZF), (2 * ZF, 3 * ZF))
    face.alpha_composite(Image.open(EMERALD).convert("RGBA").resize((5 * ZF, 5 * ZF), Image.NEAREST if (5 * ZF) % 16 == 0 else Image.LANCZOS), (9 * ZF, 3 * ZF))
    put_text(face, [(None, str(demo_price(sp)[0]), INK_TXT)], None, 9.5 * ZF, ZF // 2)
    return face


def reg(name, img):
    """預覽合成圖：存到 textures/examples/（不放進資源）並註冊成可用的貼圖名稱。"""
    exd = TEXDIR / "examples"
    exd.mkdir(exist_ok=True)
    img.save(exd / f"{name}.png")
    _TEX[name] = np.asarray(img, dtype=np.float32) / 255.0
    return [0, 0, img.width, img.height]


for _old in (TEXDIR / "examples").glob("*.png"):
    _old.unlink()
ENT = [(sp, *demo_price(sp)) for sp in SPECIES]

m = machine("plort_price_board", "晶粉價格看板 Plort Price Board（單格＝單品模式）", 1, 1, 1, "plort_market_board",
            "掛在牆上的 1 px 薄黑板（像物品展示框）：雲杉木框＋墨綠黑板。拿晶粉右鍵設定品種；"
            "BER 像告示牌一樣把內容寫在牌面上：上方晶粉物品圖示（8×8）、下方一行粉筆字「綠寶石圖示＋價格＋漲跌 ▲▼」。",
            {"看板正面": "拿晶粉右鍵＝設定品種；空手右鍵＝聊天列顯示詳情（收購職業、昨日價格、今日已賣出量）"},
            "清晨換價時舊價被擦掉、新價從左到右寫上（約 0.5 秒），漲跌符號閃一下",
            ["fandom_SR2PlortMarket.jpg", "原版告示牌"])
uv = reg("board_1x1_pink", board_face(1, 1, ENT[:1]))
m.box([0, 0, 0], [16, 16, 1], PLANK, faces={"south": {"tex": "board_1x1_pink", "uv": uv}})

m = machine("plort_price_board_wall", "晶粉價格看板（3×2 相連＝清單模式）", 3, 1, 2, "plort_market_board ×6",
            "相鄰、同面向的看板自動相連成一整塊（外框只畫在外圍）。2 塊以上就切成清單模式：最上一列標題（綠寶石圖示＋「晶粉收購價」＋頁碼），"
            "下面每列一種晶粉（物品圖示＋價格＋漲跌），每塊寬放一欄、每塊高約放 4 列。放不下就每 5 秒自動翻頁（標題顯示 1/2）。"
            "示範：24 種晶粉放在 3×2 上 → 一頁 21 種、共 2 頁。",
            {"任一塊看板": "空手右鍵＝翻下一頁；拿晶粉右鍵＝把這種晶粉釘在第一列"},
            "翻頁時整面一欄一欄擦掉再寫上",
            ["原版告示牌", "Create 的 Display Board（相連看板的概念）"])
uv = reg("board_3x2_list", board_face(3, 2, ENT, page="1/2"))
m.box([0, 0, 0], [48, 32, 1], PLANK, faces={"south": {"tex": "board_3x2_list", "uv": uv}})

m = machine("plort_price_sign", "晶粉價格牌 Plort Price Sign（獨立方塊）", 1, 1, 1, "（新）plort_price_sign",
            "雲杉框＋羊皮紙的價格牌，可以掛牆或貼在櫃台正面。BER 寫在牌面上：上排「晶粉 ▸ 綠寶石」兩個物品圖示（綠寶石用原版 item/emerald），"
            "下方墨水大字＝1 顆晶粉換幾顆綠寶石。拿晶粉右鍵設定品種。價格牌不相連（每塊一種）。",
            {"牌子正面": "拿晶粉右鍵＝設定品種"},
            "換價時舊價被劃掉、新價寫上",
            ["原版告示牌"])
uv = reg("sign_pink", sign_face("pink"))
m.box([0, 0, 0], [16, 16, 2], PLANK, faces={"south": {"tex": "sign_pink", "uv": uv}})
m = machine("plort_intake", "晶粉投入口 Plort Intake（獨立方塊）", 1, 1, 1, "（新）plort_intake",
            "SR2 米白機身＋深藍底座，頂面萊姆綠功能口朝上。把晶粉丟進／射進去＝賣給這個村莊裡收購該晶粉的村民，"
            "綠寶石從正面出料口吐出（或進綠寶石錢袋）。只在村莊範圍內（附近有收購職業的村民）能用，否則口是暗的。",
            {"頂面投入口": "丟入／射入晶粉即賣出", "正面出料口": "吐出綠寶石"},
            "成交時萊姆綠環亮一圈、附近收購村民點頭並冒綠寶石粒子；村莊外時燈環熄滅",
            ["fandom_SR2PlortMarket.jpg"])
m.box([0, 0, 0], [16, 3, 16], "navy_panel", faces={d: {"uv": [0, 13, 16, 16]} for d in ("north", "south", "east", "west")})
m.box([1, 3, 1], [15, 13, 15], "cream_panel", faces={d: {"uv": [1, 3, 15, 13]} for d in ("north", "south", "east", "west")})
m.cap_square(8, 8, 7, 13, "port_ring", glow=True)
m.box([5, 4, 15], [11, 8, 16], "navy_vent")                                  # 正面出料口

m = machine("plort_market", "晶粉收購攤 Plort Market Stall（村莊結構，用上面三個獨立方塊拼成）", 3, 2, 4, "結構模板（村莊生成時放置）",
            "全部對齊方塊格：後排 3×3 雲杉木板牆（中間一排掛 3 面相連的價格看板＝3×1 清單）；前排櫃台＝去皮雲杉原木｜晶粉投入口｜去皮雲杉原木，"
            "兩側原木正面各貼一塊價格牌；前角兩根 2 格高雲杉柵欄撐起雲杉半磚屋頂（第 4 層），上面鋪白／萊姆綠地毯當條紋遮陽棚。"
            "除了三個獨立方塊外都是原版方塊，玩家也可以自己蓋。",
            {"投入口": "見 plort_intake", "價格看板／價格牌": "見 plort_price_board／plort_price_sign"},
            "見各獨立方塊",
            ["fandom_SR2PlortMarket.jpg", "原版 village 市集攤位"])
m.box([0, 0, 0], [48, 48, 16], PLANK)                                        # 後排：3×3 雲杉木板
uv = reg("board_3x1_stall", board_face(3, 1, ENT[:6]))                       # 三面看板相連成 3×1 清單（本村收購的晶粉才列出）
m.box([0, 16, 16], [48, 32, 17], PLANK, faces={"south": {"tex": "board_3x1_stall", "uv": uv}})
for x in (0, 32):                                                            # 櫃台兩側：去皮雲杉原木（直立）
    m.box([x, 0, 16], [x + 16, 16, 32], {"side": "mc:stripped_spruce_log", "up": "mc:stripped_spruce_log_top", "down": "mc:stripped_spruce_log_top"})
for x, n in ((0, "pink"), (32, "honey")):                                    # 價格牌貼在原木正面
    uv = reg(f"sign_{n}", sign_face(n))
    m.box([x, 0, 32], [x + 16, 16, 34], PLANK, faces={"south": {"tex": f"sign_{n}", "uv": uv}})
m.box([16, 0, 16], [32, 3, 32], "navy_panel", faces={d: {"uv": [0, 13, 16, 16]} for d in ("north", "south", "east", "west")})   # 中間：晶粉投入口
m.box([17, 3, 17], [31, 13, 31], "cream_panel", faces={d: {"uv": [1, 3, 15, 13]} for d in ("north", "south", "east", "west")})
m.cap_square(24, 24, 7, 13, "port_ring", glow=True)
m.box([21, 4, 31], [27, 8, 32], "navy_vent")
for x in (0, 32):                                                            # 前角雲杉柵欄（柵欄柱 4×16×4，置中）
    m.box([x + 6, 16, 26], [x + 10, 48, 30], PLANK)
m.box([0, 48, 0], [48, 56, 32], PLANK)                                       # 雲杉半磚屋頂（第 4 層的下半磚，蓋住前後排）
for i in range(3):                                                           # 地毯條紋遮陽棚（每格一色，沿 x 方向白／綠／白）
    t_ = "mc:white_wool" if i % 2 == 0 else "mc:lime_wool"
    m.box([i * 16, 56, 0], [i * 16 + 16, 57, 32], t_)


# 3. 寶藏艙（1×1×2）
m = machine("treasure_pod", "寶藏艙 Treasure Pod", 1, 1, 2, "treasure_pod",
            "16 邊形金屬膠囊：灰色環帶身體、正面彩虹斜紋窗、頂部小燈。",
            {"正面窗": "開啟（需要對應等級的破解器）"},
            "未開啟時窗內斜紋慢慢流動（UV 捲動）；開啟時窗片上滑、噴星星粒子；開過後窗變暗",
            ["fandom_TreasurePod1SR2.jpg"])
m.cyl16(8, 8, 7.5, 0, 3, "navy_panel").cyl16(8, 8, 6.5, 3, 20, "metal_band", up="metal_band").cyl16(8, 8, 4.5, 20, 23, "cream_stave", up="cream_panel")
m.box([2, 6, 12], [14, 18, 15.2], "metal_band", faces={"south": {"tex": "pod_window", "uv": [2, 2, 14, 14]}})
m.box([7, 23, 7], [9, 25, 9], "lime_light", glow=True)


# 4–6. 圍欄升級塔（各 1×1×3）
def tower(mid, nm, existing, front, hot, anim, refs, top=None):
    m = machine(mid, nm, 1, 1, 3, existing,
                "升級塔家族：深藍底座、16 邊形米白直條紋塔身、藍色下段、萊姆綠腰環、正面功能面板、頂部小燈。放在圍欄邊，作用範圍是圍欄的區域（§圍欄）。",
                hot, anim, refs)
    m.box([0, 0, 0], [16, 4, 16], "navy_panel")
    m.cyl16(8, 8, 6.5, 4, 40, "cream_stave", up="cream_panel")
    m.cyl16(8, 8, 6.9, 4, 11, "corral_post", up="corral_post")
    m.cyl16(8, 8, 7.1, 11, 12, "lime_light", up="lime_light", glow=True)
    if top:
        top(m)
    else:
        m.cyl16(8, 8, 7.2, 40, 44, "cream_stave", up="cream_panel").box([6, 44, 6], [10, 45, 10], "lime_light", glow=True)
    front(m)
    return m


tower("plort_collector", "晶粉收集器 Plort Collector", "plort_collector",
      lambda m: m.box([4, 25, 12], [12, 37, 15.5], "cream_panel", faces={"south": {"tex": "screen", "glow": "screen_glow", "uv": [4, 2, 12, 14]}})
               .box([3, 13, 12], [13, 23, 15.5], "cream_panel", faces={"south": {"tex": "port_ring", "glow": "port_ring_glow", "uv": [3, 3, 13, 13]}}),
      {"正面螢幕": "顯示已收集數量；空手右鍵＝全部吸出", "下方艙口": "晶粉從這裡跳出"},
      "收集時艙口萊姆綠環亮；螢幕數字跳動", ["fandom_SR2CorralPlortCollector.jpg", "yt_ewZHjTz-X2Q.jpg"])
tower("auto_feeder", "自動餵食器 Auto-Feeder", "auto_feeder",
      lambda m: m.box([3, 22, 12], [13, 37, 15.5], "cream_panel", faces={"south": {"tex": "feeder_panel", "uv": [3, 1, 13, 16]}})
               .box([4, 13, 12], [12, 21, 15.5], "cream_panel", faces={"south": {"tex": "port_ring", "glow": "port_ring_glow", "uv": [4, 4, 12, 12]}}),
      {"頂部漏斗": "丟入食物補貨", "正面圓鈕": "＋出餌／O 暫停"},
      "出餌時下方圓口的萊姆綠環轉一圈並彈出食物；漏斗內食物堆高度跟著庫存變", ["fandom_SR2CorralAutofeeder.jpg"],
      top=lambda m: m.cyl16(8, 8, 7.6, 40, 46, "navy_vent", up="navy_panel").cap_square(8, 8, 7.6, 46, "port_ring", glow=True))
tower("slime_music_box", "音樂盒 Music Box", "slime_music_box",
      lambda m: m.box([2, 24, 12], [14, 36, 15.5], "cream_panel", faces={"south": {"tex": "speaker", "uv": [2, 2, 14, 14]}})
               .box([4, 13, 12], [12, 21, 15.5], "cream_panel", faces={"south": {"tex": "speaker", "uv": [4, 4, 12, 12]}}),
      {"正面喇叭": "開關音樂／換曲"}, "喇叭隨節拍前後彈 0.5 px；頭頂飄音符粒子", ["fandom_SR2CorralMusicBox.jpg"])

# 7. 灑水器（1×1×2）
m = machine("sprinkler", "灑水器 Sprinkler", 1, 1, 2, "sprinkler",
            "菜園中央的細桿＋旋轉噴頭：深藍底座、金屬桿、米白噴頭、四支 45° 噴管、萊姆綠頂燈。",
            {"噴頭": "開關"}, "噴頭每 2 秒轉一圈、四向噴出水粒子", ["fandom_GardenSprinkler_SR2.jpg"])
m.cyl16(8, 8, 5, 0, 3, "navy_panel").box([7, 3, 7], [9, 22, 9], "metal_band").cyl16(8, 8, 4, 22, 25, "cream_stave", up="cream_panel")
m.box([1, 23, 7], [15, 24, 9], "metal_band", rot=45, origin=[8, 23, 8]).box([1, 23, 7], [15, 24, 9], "metal_band", rot=-45, origin=[8, 23, 8])
m.box([7, 25, 7], [9, 27, 9], "lime_light", glow=True)

# ---------------------------------------------------------------- 營養土的 3D 碎晶與小石子
YROTS = (0, 22.5, 45, 67.5, -22.5, -45, -67.5)


def nutrient_bits(variant):
    """回傳一格營養土頂面上的 3D 碎晶（方塊座標 px，頂面 y = 16）。只有碎晶、沒有小石子（使用者要求）。
    碎晶平躺：橫放的細長晶柱（長 2.2–3.0、寬 1.0、高 0.75 px），貼著土面；
    位置與方向取自 overlay 貼圖上那 5 道青色粉末（textures/nutrient_overlay_flecks.json，由 paint_textures.py 寫出），
    碎晶順著粉末的斜向（對齊到 22.5° 倍數），往旁邊偏 0.7 px，讓粉末從碎晶旁露出來，像掉落時灑出的粉。
    擺法 0／1 位置相同（才對得上同一張 overlay），差在長度、翻滾角與旁枝；方塊狀態再隨機轉 180°。"""
    import random
    flecks = json.loads((TEXDIR / "nutrient_overlay_flecks.json").read_text(encoding="utf-8"))
    rnd = random.Random(1009 + variant * 77)
    out = []
    for k, f in enumerate(flecks):
        ang = -math.degrees(math.atan2(f["dz"], f["dx"]))       # 讓元素的 +x 長軸順著粉末方向（rot_y 的正角把 +x 轉向 −z）
        ang = ((ang + 90) % 180) - 90
        ang = round(ang / 22.5) * 22.5
        if ang == -90:
            ang = 90
        L = rnd.uniform(2.2, 3.0)
        a = math.radians(ang)
        ux, uz = math.cos(a), -math.sin(a)                       # 長軸方向
        px_, pz_ = -uz, ux                                       # 垂直方向
        side = 0.7 if (k + variant) % 2 else -0.7
        cx, cz = f["cx"] + px_ * side, f["cz"] + pz_ * side
        roll = ("x", 22.5 if (k + variant) % 3 == 0 else -22.5 if (k + variant) % 3 == 1 else 0)
        u, v = (k * 5 + 1) % 13, (k * 3 + 2) % 11
        out.append(dict(frm=[cx - L / 2, 15.85, cz - 0.5], to=[cx + L / 2, 16.6, cz + 0.5], tex="nutrient_crystal",
                        rot=ang, tilt=roll if roll[1] else None, origin=[cx, 15.85, cz], uv=(u, v)))
        if (k + variant) % 2 == 0:                               # 旁枝：一小段，和主晶柱夾 45°，也平躺
            ang2 = ang + 45 if ang <= 45 else ang - 45
            ex, ez = cx + ux * (L / 2 - 0.3), cz + uz * (L / 2 - 0.3)
            out.append(dict(frm=[ex - 0.7, 15.85, ez - 0.4], to=[ex + 0.7, 16.45, ez + 0.4], tex="nutrient_crystal",
                            rot=ang2, tilt=None, origin=[ex, 15.85, ez], uv=(v, u)))
    return out


def bit_faces(b):
    """每個小元件的面從材質上不同位置取小窗（不拉伸：窗的大小 = 面的 px 大小）。"""
    (x0, y0, z0), (x1, y1, z1) = b["frm"], b["to"]
    w, h, d = x1 - x0, y1 - y0, z1 - z0
    u, v = b["uv"]
    clamp = lambda a, n: min(a, 16 - n)
    def win(a, bb, du, dv):
        a, bb = clamp(a, du), clamp(bb, dv)
        return [round(a, 3), round(bb, 3), round(a + du, 3), round(bb + dv, 3)]
    return {"up": win(u, v, w, d), "down": win(v, u, w, d), "north": win(u + 1, v, w, h), "south": win(u, v + 1, w, h),
            "east": win(v, u + 2, d, h), "west": win(v + 2, u, d, h)}


def add_soil_block(m, ox, oy, oz, variant, flip):
    """一格完整的營養土（底圖＋overlay＋3D 元件），flip = 方塊狀態的 y:180。"""
    m.box([ox, oy, oz], [ox + 16, oy + 16, oz + 16], {"side": "nutrient_soil_side", "up": "nutrient_soil", "down": "nutrient_soil_side"})
    m.box([ox, oy, oz], [ox + 16, oy + 16.02, oz + 16], {"up": "nutrient_overlay"})
    for b in nutrient_bits(variant):
        f, to_, org = list(b["frm"]), list(b["to"]), list(b["origin"])
        rot = b["rot"]
        if flip:
            f, to_ = [16 - to_[0], f[1], 16 - to_[2]], [16 - f[0], to_[1], 16 - f[2]]
            org = [16 - org[0], org[1], 16 - org[2]]
        sh = lambda p: [p[0] + ox, p[1] + oy, p[2] + oz]
        m.box(sh(f), sh(to_), b["tex"], rot=rot, origin=sh(org), tilt=b["tilt"],
              faces={k: {"uv": uv} for k, uv in bit_faces(b).items()})


m = machine("nutrient_soil_patch", "營養土 3×3 近照（平躺的 3D 碎晶）", 3, 3, 1, "nutrient_soil",
            "營養土方塊：耕地底圖＋營養粉末 overlay＋頂面平躺的 3D 碎晶（貼著粉末擺）。兩種擺法 × 方塊狀態隨機轉 180°，菜園大片鋪開時不會一眼看出重複。",
            {"頂面": "種植"}, "（靜態；之後可讓碎晶的發光層在夜晚微亮）", ["fandom_GardenNutrientSoil_SR2.jpg"])
for i in range(3):
    for j in range(3):
        add_soil_block(m, i * 16, -16, j * 16, (i + j) % 2, (i * 3 + j) % 3 == 0)


# 8. 菜園（7×7 營養土＋外圈一圈欄杆地磚 = 9×9 佔地）
m = machine("garden_plot", "菜園地塊 Garden（7×7 土＋外圈欄杆）", 9, 9, 1, "nutrient_soil",
            "7×7 營養土（全部可種）＋外圍一圈「欄杆方塊」：本體是淺灰地磚，白色寬欄杆（頂面藍螺栓）只立在靠土那一半的頂面上，"
            "和土方塊完全不重疊（不穿模）。右前角那格放投放圓頂（三層倒角方塊由下往上收小：藍底座＋白殼、四角各一顆小方塊黃燈、正面綠色齒輪投放口＋向上箭頭）。",
            {"角落圓頂投放口": "丟入作物＝種植／更換作物", "土壤": "收成"},
            "種下時齒輪圖示的萊姆綠環轉一圈；兩顆黃燈閃一下", ["fandom_GardenDefault_SR2.jpg", "fandom_GardenNutrientSoil_SR2.jpg"])
G = 144                                                                      # 9×9 格
GY = -13                                                                     # 方塊底（預覽裡地面＝y 3）
for i in range(9):
    for j in range(9):
        ox, oz = i * 16, j * 16
        if 1 <= i <= 7 and 1 <= j <= 7:
            add_soil_block(m, ox, GY, oz, (i * 7 + j) % 2, (i + 2 * j) % 3 == 0)    # 7×7 營養土
        else:
            m.box([ox, GY, oz], [ox + 16, GY + 16, oz + 16], {"up": "garden_paver", "side": "garden_paver"})   # 外圈地磚
FW, FH, TOP = 8, 5, GY + 16                                                  # 欄杆：寬 8 px（地磚靠土那一半）、高出地面 5 px
for a, b in (([8, TOP, 8], [G - 8, TOP + FH, 16]), ([8, TOP, G - 16], [G - 16, TOP + FH, G - 8])):   # 沿 x 的兩條
    L = b[0] - a[0]
    m.box(a, b, {"up": "garden_rail_top", "side": "garden_rail_side"},
          faces={"up": {"uv": [0, 4, L, 12]}, **{d: {"uv": [0, 0, (L if d in ("north", "south") else FW), FH]} for d in ("north", "south", "east", "west")}})
for a, b in (([8, TOP, 16], [16, TOP + FH, G - 16]), ([G - 16, TOP, 16], [G - 8, TOP + FH, G - 16])):   # 沿 z 的兩條：頂面貼圖轉 90°
    L = b[2] - a[2]
    m.box(a, b, {"up": "garden_rail_top", "side": "garden_rail_side"},
          faces={"up": {"uv": [0, 4, L, 12], "uvrot": 90}, **{d: {"uv": [0, 0, (L if d in ("east", "west") else FW), FH]} for d in ("north", "south", "east", "west")}})
for x, z in ((12, 12), (G - 12, 12), (12, G - 12)):                          # 三個內角：圓形收邊柱（16 邊形）
    m.cyl16(x, z, 4.5, TOP, TOP + 7, "garden_dome_side", up="cream_panel")
    for k in range(8):
        m.el[-1 - k]["faces"].update({d: {"tex": "garden_dome_side", "uv": [0, 0, 3.6, 7]} for d in ("north", "south", "east", "west")})
# 投放圓頂：坐在右前角那格地磚上（半徑 7.5，不超出這一格），多層收小的 16 邊形疊出半球
DX = DZ = G - 8
def chamfer_tier(cx, cz, h, y0, y1, side_rows, top_tex):
    """倒角方塊（兩個錯開 1 px 的方塊，四角各缺一格）。頂面 UV 和世界座標對齊（以中心為貼圖中心），兩個方塊重疊處取到同一批像素。"""
    for (ax, az), dy in (((h, h - 1), 0.0), ((h - 1, h), 0.004)):
        f, to_ = [cx - ax, y0, cz - az], [cx + ax, y1 + dy, cz + az]
        top_uv = [f[0] - cx + 8, f[2] - cz + 8, to_[0] - cx + 8, to_[2] - cz + 8]
        faces = {"up": {"tex": top_tex, "uv": top_uv}}
        for d in ("north", "south"):
            faces[d] = {"tex": "garden_dome_side", "uv": [8 - ax, side_rows[0], 8 + ax, side_rows[1]]}
        for d in ("east", "west"):
            faces[d] = {"tex": "garden_dome_side", "uv": [8 - az, side_rows[0], 8 + az, side_rows[1]]}
        m.box(f, to_, {"up": top_tex, "side": "garden_dome_side"}, faces=faces)


# 三層倒角方塊（由下往上收小）：第 1 層下半藍底座、上半白殼；第 2 層白殼；第 3 層頂蓋（圓形接縫）
T1 = 12.5                                                                    # 第 1 層加高到 12.5 px，高過正面的投放面板（面板頂在 11.5）
chamfer_tier(DX, DZ, 7.5, TOP + 0, TOP + T1, (0, 12.5), "cream_panel")    # 貼圖 v 0–12.5：上 8 px 白殼、下 4.5 px 藍底座
T2 = 2.5                                                                     # 第 2 層高 2.5 px（使用者要求稍微變矮）
chamfer_tier(DX, DZ, 6.0, TOP + T1, TOP + T1 + T2, (0, 2.5), "cream_panel")
chamfer_tier(DX, DZ, 4.5, TOP + T1 + T2, TOP + T1 + T2 + 2.5, (1, 3.5), "garden_dome_top")
for sx, sz in ((-1, -1), (1, -1), (-1, 1), (1, 1)):                         # 四顆小方塊黃燈：第 2 層頂面的四個角
    lx, lz = DX + sx * 4.6, DZ + sz * 4.6
    m.box([lx - 0.8, TOP + T1 + T2, lz - 0.8], [lx + 0.8, TOP + T1 + T2 + 1.3, lz + 0.8], "lamp_yellow", glow=True,
          faces={d: {"uv": [9, 9, 10.6, 10.3] if d != "up" else [7.5, 7.5, 9.1, 9.1]} for d in ("north", "south", "east", "west", "up")})   # 側面取偏黃的那段、頂面取亮一點
m.box([DX - 4, TOP + 1.5, DZ + 6.6], [DX + 4, TOP + 11.5, DZ + 7.9], "cream_panel",       # 正面投放面板（朝外，玩家從欄杆外投）
      faces={"south": {"tex": "garden_dome_front", "glow": "garden_dome_front_glow", "uv": [4, 4, 12, 14]}})
for i, x in enumerate(range(24, G - 16, 16)):                               # 作物種在格子中心，隔一格一株（讓土上的碎晶看得到）
    for j, z in enumerate(range(24, G - 16, 16)):
        if (i + j) % 2:
            continue
        crop = "slime_carrot_stage3" if i % 2 else "water_lettuce_stage3"
        m.box([x - 6, TOP, z], [x + 6, TOP + 12, z + 0.01], {"south": crop, "north": crop}, faces={}).box([x, TOP, z - 6], [x + 0.01, TOP + 12, z + 6], {"east": crop, "west": crop})


# 8b. 菜園角落近照（投放圓頂＋欄杆）：從菜園模型裡取右前角 3×3 格的元素
_g = m
m = machine("garden_corner", "菜園角落近照（投放圓頂＋欄杆）", 3, 3, 1, "nutrient_soil",
            "菜園右前角：投放圓頂（白殼＋藍底座、頂蓋黃燈、正面綠色齒輪投放口＋向上箭頭）與欄杆（頂面藍螺栓）。",
            {"圓頂正面投放口": "丟入作物＝種植／更換作物"}, "種下時齒輪圖示的萊姆綠環轉一圈；黃燈閃一下", ["fandom_GardenDefault_SR2.jpg"])
def _inside(e):
    xs = [e["from"][0], e["to"][0]]; zs = [e["from"][2], e["to"][2]]
    return min(xs) >= G - 48 - 1e-6 and min(zs) >= G - 48 - 1e-6
for e in _g.el:
    if not _inside(e) and not e["rot"] and not e.get("tilt") and max(e["to"][0], e["from"][0]) > G - 48 and max(e["to"][2], e["from"][2]) > G - 48:
        e = dict(e); e["from"] = [max(e["from"][0], G - 48), e["from"][1], max(e["from"][2], G - 48)]   # 沒旋轉的長方塊（欄杆）裁到角落範圍
    if _inside(e):
        e2 = dict(e); e2["faces"] = {k: dict(v) for k, v in e["faces"].items()}
        sh = lambda p: [p[0] - (G - 48), p[1], p[2] - (G - 48)]
        e2["from"], e2["to"], e2["origin"] = sh(e["from"]), sh(e["to"]), sh(e["origin"])
        m.el.append(e2)
m = machine("garden_dome", "投放圓頂近照（三層倒角方塊）", 1, 1, 1, "nutrient_soil",
            "三層倒角方塊由下往上收小：第 1 層下半藍底座、上半白殼；第 2 層白殼（頂面四個角各一顆小方塊黃燈）；第 3 層頂蓋（圓形接縫）。正面投放面板：深色凹口裡的萊姆綠齒輪＋藍帶向上箭頭。",
            {"正面投放口": "丟入作物＝種植／更換作物"}, "種下時齒輪的萊姆綠環轉一圈；四顆黃燈依序閃一下", ["fandom_GardenDefault_SR2.jpg"])
for e in _g.el:
    xs = [e["from"][0], e["to"][0]]; zs = [e["from"][2], e["to"][2]]
    if min(xs) >= G - 16 - 1e-6 and min(zs) >= G - 16 - 1e-6 and e["from"][1] >= TOP - 0.01:
        e2 = dict(e); e2["faces"] = {k: dict(v) for k, v in e["faces"].items()}
        sh = lambda p: [p[0] - (G - 16), p[1] - TOP, p[2] - (G - 16)]
        e2["from"], e2["to"], e2["origin"] = sh(e["from"]), sh(e["to"]), sh(e["origin"])
        m.el.append(e2)
m = _g


# 9. 圍欄（玩家自己拉的範圍：多邊形或圓形；牆真的擋史萊姆）
def corral(mid, nm, pts, note):
    m = machine(mid, nm, 0, 0, 3, "air_net_projector / solar_shield（區域裝置）＋新的圍欄柱",
                note, {"任一圍欄柱": "開啟該圍欄的升級／範圍 GUI；用牧場規劃工具拖曳頂點改範圍"},
                "史萊姆撞牆時該段玻璃閃青光；Air Net 頂網、Solar Shield 遮陽頂緩慢呼吸透明度",
                ["fandom_SR2CorralDefault.jpg", "fandom_SR2CorralHighWalls.jpg", "fandom_CorralFullUpgradesSR2.jpg"])
    xs, zs = [p[0] for p in pts], [p[1] for p in pts]
    ox, oz = min(xs) - 8, min(zs) - 8
    pts = [(x - ox, z - oz) for x, z in pts]
    m.w = math.ceil((max(xs) - min(xs) + 16) / 16)
    m.d = math.ceil((max(zs) - min(zs) + 16) / 16)
    # 地面（示意）
    m.box([0, -1, 0], [m.w * 16, 0, m.d * 16], {"up": "nutrient_soil"}, bake=False)
    for i, (x, z) in enumerate(pts):
        x2, z2 = pts[(i + 1) % len(pts)]
        L = math.hypot(x2 - x, z2 - z)
        ang = -math.degrees(math.atan2(z2 - z, x2 - x))
        # 玻璃牆：BER 畫的任意角度四邊形（不是方塊），高 2 格；底下一條米白底座
        m.box([x, 0, z - 0.5], [x + L, 2, z + 0.5], "cream_panel", rot=ang, origin=[x, 0, z], bake=False)
        m.box([x, 2, z - 0.1], [x + L, 32, z + 0.1], {"south": "barrier_glass", "north": "barrier_glass"}, rot=ang, origin=[x, 0, z], bake=False)
    for x, z in pts:
        m.box([x - 3, 0, z - 3], [x + 3, 4, z + 3], "cream_panel")
        m.cyl16(x, z, 2.4, 4, 38, "corral_post", up="corral_post", glow=True)
        m.cyl16(x, z, 3.2, 38, 42, "cream_stave", up="cream_panel")
    return m


corral("corral_polygon", "圍欄（多邊形，含斜邊）",
       [(0, 0), (96, 0), (128, 40), (96, 112), (0, 96)],
       "玩家用牧場規劃工具放置 3–12 個頂點，任意角度（含斜邊）。每個頂點一根圍欄柱（米白底座、16 邊形藍柱、萊姆綠燈條、米白柱帽），柱間是 2 格高的半透明玻璃牆。")
corral("corral_circle", "圍欄（圓形）",
       [(56 + 56 * math.cos(math.radians(a)), 56 + 56 * math.sin(math.radians(a))) for a in range(0, 360, 30)],
       "圓形模式：給圓心與半徑，柱子沿圓周每 30°（或每 ≤3 格）一根，柱間玻璃牆是弦，看起來就是圓形圍欄。")


# ---------------------------------------------------------------- 渲染（z-buffer、原版方向明暗、發光層全亮、半透明第二趟混色）
C30, S30 = math.cos(math.radians(30)), math.sin(math.radians(30))


def rot_y(p, ang, o, tilt=None):
    """先繞 origin 傾斜（tilt = ('x'|'z', 角度)），再繞 y 軸旋轉（和匯出的 rotation {x/z, y} 一致）。"""
    x, y, z = p[0] - o[0], p[1] - o[1], p[2] - o[2]
    if tilt:
        ax, ta = tilt
        c, s = math.cos(math.radians(ta)), math.sin(math.radians(ta))
        if ax == "x":
            y, z = y * c - z * s, y * s + z * c
        else:
            x, y = x * c - y * s, x * s + y * c
    a = math.radians(ang)
    c, s = math.cos(a), math.sin(a)
    return np.array([o[0] + x * c + z * s, o[1] + y, o[2] - x * s + z * c])


def face_corners(f, t, d):
    x0, y0, z0 = f
    x1, y1, z1 = t
    return {
        "south": ((x0, y1, z1), (x1, y1, z1), (x0, y0, z1)),
        "north": ((x1, y1, z0), (x0, y1, z0), (x1, y0, z0)),
        "east": ((x1, y1, z1), (x1, y1, z0), (x1, y0, z1)),
        "west": ((x0, y1, z0), (x0, y1, z1), (x0, y0, z0)),
        "up": ((x0, y1, z0), (x1, y1, z0), (x0, y1, z1)),
        "down": ((x0, y0, z1), (x1, y0, z1), (x0, y0, z0)),
    }[d]


def render(m: Machine, s=6.0, ss=2):
    s *= ss
    faces = []
    for e in m.el:
        for d, fd in e["faces"].items():
            TL, TR, BL = (rot_y(p, e["rot"], e["origin"], e.get("tilt")) for p in face_corners(e["from"], e["to"], d))
            n = np.cross(BL - TL, TR - TL)
            nn = np.linalg.norm(n)
            if nn == 0:
                continue
            n = n / nn
            if n @ np.array([1.0, 1.0, 1.0]) <= 1e-6:
                continue
            faces.append((TL, TR, BL, n, fd))
    extra = [np.array(a) + d for a, _ in m.labels for d in ((0, 9, 0), (12, 0, -12), (-12, 0, 12))]
    allp = np.array([p for f in faces for p in f[:3]] + [f[1] + f[2] - f[0] for f in faces] + extra)
    sx = (allp[:, 0] - allp[:, 2]) * C30 * s
    sy = (allp[:, 0] + allp[:, 2]) * S30 * s - allp[:, 1] * s
    pad = 10 * ss
    ox, oy = -sx.min() + pad, -sy.min() + pad
    Wd, Hd = int(sx.max() - sx.min() + 2 * pad), int(sy.max() - sy.min() + 2 * pad)
    img = np.zeros((Hd, Wd, 3), np.float32)
    img[:] = (0.16, 0.17, 0.22)
    zb = np.full((Hd, Wd), -1e9, np.float32)

    def proj(p):
        return np.array([(p[0] - p[2]) * C30 * s + ox, (p[0] + p[2]) * S30 * s - p[1] * s + oy])

    def draw(TL, TR, BL, n, fd, transparent):
        T = tex(fd["tex"])
        G = tex(fd["glow"]) if fd.get("glow") else None
        su, sv = np.linalg.norm(TR - TL), np.linalg.norm(BL - TL)
        uv = fd.get("uv") or [0, 0, su, sv]
        a, b, c = proj(TL), proj(TR), proj(BL)
        eu, ev = b - a, c - a
        Mx = np.array([[eu[0], ev[0]], [eu[1], ev[1]]])
        if abs(np.linalg.det(Mx)) < 1e-6:
            return
        Mi = np.linalg.inv(Mx)
        d = b + c - a
        xs = [a[0], b[0], c[0], d[0]]
        ys = [a[1], b[1], c[1], d[1]]
        x0, x1 = max(0, int(min(xs))), min(Wd, int(max(xs)) + 1)
        y0, y1 = max(0, int(min(ys))), min(Hd, int(max(ys)) + 1)
        if x0 >= x1 or y0 >= y1:
            return
        X, Y = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
        U = Mi[0, 0] * (X - a[0]) + Mi[0, 1] * (Y - a[1])
        V = Mi[1, 0] * (X - a[0]) + Mi[1, 1] * (Y - a[1])
        msk = (U >= 0) & (U <= 1) & (V >= 0) & (V <= 1)
        if not msk.any():
            return
        P = TL[None, None, :] + U[..., None] * (TR - TL) + V[..., None] * (BL - TL)
        depth = P.sum(-1)
        if fd.get("uvrot") == 90:                                # 面的 UV 轉 90°：面的長邊對到貼圖的 u
            tx = (uv[0] + V * (uv[2] - uv[0])).astype(int) % T.shape[1]
            ty = (uv[1] + U * (uv[3] - uv[1])).astype(int) % T.shape[0]
        else:
            tx = (uv[0] + U * (uv[2] - uv[0])).astype(int) % T.shape[1]
            ty = (uv[1] + V * (uv[3] - uv[1])).astype(int) % T.shape[0]
        tx = np.clip(tx, 0, T.shape[1] - 1)
        ty = np.clip(ty, 0, T.shape[0] - 1)
        col = T[ty, tx]
        alpha = col[..., 3]
        shade = 1.0 * n[1] ** 2 + 0.8 * n[2] ** 2 + 0.6 * n[0] ** 2
        rgb = col[..., :3] * shade
        if G is not None:
            g = G[ty, tx]
            rgb = np.where(g[..., 3:4] > 0, np.minimum(1, g[..., :3] * 1.05), rgb)
        zs = zb[y0:y1, x0:x1]
        target = img[y0:y1, x0:x1]
        if transparent:
            m_ = msk & (alpha > 0) & (depth > zs)
            target[m_] = target[m_] * (1 - alpha[m_, None]) + rgb[m_] * alpha[m_, None]
        else:
            m_ = msk & (alpha > 0.5) & (depth > zs)
            target[m_] = rgb[m_]
            zs[m_] = depth[m_]

    def is_tr(fd):
        T = tex(fd["tex"])
        return bool(((T[..., 3] > 0) & (T[..., 3] < 1)).any())

    opaque = [f for f in faces if not is_tr(f[4])]
    trans = [f for f in faces if is_tr(f[4])]
    for f in opaque:
        draw(*f, False)
    trans.sort(key=lambda f: (f[0] + f[1] + f[2]).sum())
    for f in trans:
        draw(*f, True)
    im = Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8)).resize((Wd // ss, Hd // ss), Image.LANCZOS).convert("RGBA")
    fp = max(2, round(s / ss * 0.5))                       # 1 字型像素 = 0.5 texel（BER 縮放 1/32 格）
    for anchor, parts in sorted(m.labels, key=lambda l: sum(l[0])):
        lb = label_image(parts)
        lb = lb.resize((lb.width * fp, lb.height * fp), Image.NEAREST)
        px_, py_ = proj(np.array(anchor, float)) / ss
        im.alpha_composite(lb, (int(px_ - lb.width / 2), int(py_ - lb.height)))
    return im.convert("RGB")


def export_json(m: Machine):
    els = []
    for e in m.el:
        el = {"from": [round(v, 3) for v in e["from"]], "to": [round(v, 3) for v in e["to"]],
              "faces": {d: {"texture": "#" + fd["tex"], **({"uv": fd["uv"]} if fd.get("uv") else {}),
                            **({"rotation": 90} if fd.get("uvrot") == 90 else {}),
                            **({"glow_layer": "#" + fd["glow"]} if fd.get("glow") else {})} for d, fd in e["faces"].items()}}
        if e.get("tilt"):
            ax, ta = e["tilt"]
            el["rotation"] = {"x": ta if ax == "x" else 0, "y": round(e["rot"], 4), "z": ta if ax == "z" else 0,
                              "origin": [round(v, 3) for v in e["origin"]]}
        elif e["rot"]:
            el["rotation"] = {"angle": round(e["rot"], 4), "axis": "y", "origin": [round(v, 3) for v in e["origin"]]}
        if not e["bake"]:
            el["render"] = "BER（任意角度，不烘焙）"
        els.append(el)
    return {"id": m.id, "name_zh": m.name_zh, "footprint_blocks": {"w": m.w, "d": m.d, "h": m.h},
            "existing_block": m.existing, "notes": m.notes, "hotspots": m.hotspots, "animation": m.anim,
            "sr2_refs": m.refs, "elements": els}


def write_soil_models():
    """把營養土的兩種擺法寫成遊戲用的方塊模型（同 grass_block：第二個同尺寸元素畫 overlay），並寫隨機方塊狀態。"""
    res = ROOT / "src/main/resources/assets/mcslime"
    for variant, name in ((0, "nutrient_soil"), (1, "nutrient_soil_alt")):
        els = [
            {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {
                "down": {"uv": [0, 0, 16, 16], "texture": "#bottom", "cullface": "down"},
                "up": {"uv": [0, 0, 16, 16], "texture": "#top", "cullface": "up"},
                **{d: {"uv": [0, 0, 16, 16], "texture": "#side", "cullface": d} for d in ("north", "south", "west", "east")}}},
            {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {"up": {"uv": [0, 0, 16, 16], "texture": "#overlay", "cullface": "up"}}},
        ]
        for b in nutrient_bits(variant):
            el = {"from": [round(v, 3) for v in b["frm"]], "to": [round(v, 3) for v in b["to"]],
                  "faces": {k: {"uv": uv, "texture": "#crystal"} for k, uv in bit_faces(b).items()}}
            if b["tilt"]:
                ax, ta = b["tilt"]
                el["rotation"] = {"x": ta if ax == "x" else 0, "y": b["rot"], "z": ta if ax == "z" else 0, "origin": [round(v, 3) for v in b["origin"]]}
            elif b["rot"]:
                el["rotation"] = {"angle": b["rot"], "axis": "y", "origin": [round(v, 3) for v in b["origin"]]}
            els.append(el)
        model = {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",
                 "textures": {"particle": "mcslime:block/nutrient_soil_side", "top": "mcslime:block/nutrient_soil",
                              "side": "mcslime:block/nutrient_soil_side", "bottom": "mcslime:block/nutrient_soil_side",
                              "overlay": "mcslime:block/nutrient_overlay", "crystal": "mcslime:block/nutrient_crystal"},
                 "elements": els}
        (res / "models/block" / f"{name}.json").write_text(json.dumps(model, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    bs = {"variants": {"": [{"model": "mcslime:block/nutrient_soil"}, {"model": "mcslime:block/nutrient_soil", "y": 180},
                            {"model": "mcslime:block/nutrient_soil_alt"}, {"model": "mcslime:block/nutrient_soil_alt", "y": 180}]}}
    (res / "blockstates/nutrient_soil.json").write_text(json.dumps(bs, indent=2) + "\n", encoding="utf-8")


def refinery_blueprint(path):
    """給玩家看的建造藍圖：三層俯視（後→前由上往下），每格放該方塊的貼圖。"""
    from PIL import ImageFont
    try:
        font = ImageFont.truetype("/usr/share/fonts/truetype/wqy/wqy-zenhei.ttc", 15)   # 中文字型（沒有就退回預設字型）
    except OSError:
        font = ImageFont.load_default()
    cell, gap = 56, 40
    W_ = 3 * (3 * cell) + 4 * gap
    img = Image.new("RGB", (W_, 3 * cell + 100), (34, 36, 46))
    d = ImageDraw.Draw(img)
    texmap = {"B": "refinery_base_top", "C": "refinery_casing", "T": "refinery_terminal_front"}
    names = {"B": "底座", "C": "外殼", "T": "終端"}
    for ly, layer in enumerate(REF_PATTERN):
        x0 = gap + ly * (3 * cell + gap)
        d.text((x0, 8), f"第 {ly + 1} 層", fill="white", font=font)
        for lz, row in enumerate(layer):
            for lx, ch in enumerate(row):
                x, y = x0 + lx * cell, 30 + lz * cell
                if ch == ".":
                    d.rectangle([x + 2, y + 2, x + cell - 3, y + cell - 3], outline=(80, 84, 96))
                    continue
                tx = Image.fromarray((tex(texmap[ch]) * 255).astype("uint8")).convert("RGB").resize((cell - 4, cell - 4), Image.NEAREST)
                img.paste(tx, (x + 2, y + 2))
        d.text((x0, 30 + 3 * cell + 8), "↓ 正面（玩家站這邊）", fill=(190, 230, 190), font=font)
    d.text((gap, 30 + 3 * cell + 30), "底座 ×9　外殼 ×12　終端 ×1；空格＝必須是空氣（第 2 層中心是爐膛）", fill="white", font=font)
    img.save(path)


def main():
    write_soil_models()
    out = HERE / "previews"
    out.mkdir(exist_ok=True)
    for old in out.glob("*.png"):
        old.unlink()
    data = {"meta": {"unit": "px（16 px = 1 格）；x 右、y 上、z 正面；原點＝佔地左後下角",
                     "round": "cyl16 = 8 根長條繞 y 軸旋轉 0/±22.5/±45/±67.5/90°，組成正 16 邊形",
                     "texture_density": "16 texel／格；>16 px 的面匯出時切成 ≤16 px 的元素（預覽以重複貼圖表示）"},
            "machines": []}
    tiles = []
    for m in M:
        big = max(m.w, m.d)
        s = 20 if m.id == "garden_dome" else 7 if big <= 1 else 5 if big <= 3 else 3.2 if big <= 5 else 2.4
        img = render(m, s=s)
        img.save(out / f"{m.id}.png", optimize=True)
        tiles.append((m, img))
        data["machines"].append(export_json(m))
    refinery_blueprint(out / "refinery_blueprint.png")
    (HERE / "machines.json").write_text(json.dumps(data, ensure_ascii=False, indent=1), encoding="utf-8")
    cw, ch, cols = 440, 440, 4
    rows = (len(tiles) + cols - 1) // cols
    sheet = Image.new("RGB", (cw * cols, ch * rows), (30, 33, 42))
    d = ImageDraw.Draw(sheet)
    for i, (m, img) in enumerate(tiles):
        im = img.copy()
        im.thumbnail((cw - 12, ch - 36), Image.LANCZOS)
        x, y = (i % cols) * cw, (i // cols) * ch
        sheet.paste(im, (x + (cw - im.width) // 2, y + 6))
        d.text((x + 8, y + ch - 26), f"{m.id}  {m.w}x{m.d}x{m.h}", fill="white")
    sheet.save(out / "_all.png", optimize=True)
    print("machines:", len(M))


if __name__ == "__main__":
    main()
