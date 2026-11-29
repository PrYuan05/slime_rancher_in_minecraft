"""Feral (野化) expression previews: face_feral.png and face_feral.gif.
Run: python3 -I feral_previews.py <examples_dir>   (needs pink_slime.* from build_assets.py)

Compares the user's SR2 screenshot (references/sr2_feral.png) with the vector face of face.py
(`feral`, `shade`, `mouthWave`) wrapped onto the deformable body (body_mesh.py), day and night.
"""
import math
import sys
from dataclasses import replace
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parent))
import body_mesh as B  # noqa: E402
import face as F  # noqa: E402
import face_previews as FP  # noqa: E402

font = FP.font
PANEL, DARK, INK, SUB = FP.PANEL, FP.DARK, FP.INK, FP.SUB
BODY = (232, 74, 128)          # flat stand-in for the shell front colour in the close-ups


def to_img(a):
    return Image.fromarray((np.clip(a, 0, 1) * 255 + 0.5).astype(np.uint8), "RGB")


def flat(quads, size, scale, cx, cy, bg=BODY, ss=4):
    """Face quads on a flat colour, face point (cx, cy) at the tile centre."""
    w, h = size
    f = F.raster(quads, lambda x, y, l: (w / 2 + (x - cx) * scale, h / 2 - (y - cy) * scale), w, h, ss)
    base = np.ones((h, w, 3), np.float32) * np.array(bg, np.float32) / 255
    return to_img(F.composite(base, f))


def ref_image():
    return Image.open(FP.EX.resolve().parent / "references" / "sr2_feral.png").convert("RGB")


def label(d, xy, title, sub=None, size=17):
    d.text(xy, title, font=font(size), fill=INK)
    if sub:
        d.text((xy[0], xy[1] + size + 5), sub, font=font(12), fill=SUB)


# ---------------------------------------------------------------------------
def sheet():
    M = 16
    T = 400
    W = M + 5 * (T + M)
    H = 2380
    out = Image.new("RGB", (W, H), PANEL)
    d = ImageDraw.Draw(out)
    fer = F.PRESETS["feral"][2]
    neu = F.PRESETS["neutral"][2]
    d.text((M, 12), "野化表情 feral（§2.6.1 feral／shade／mouthWave）｜ SR2 feral pink slime vs. 向量臉", font=font(26), fill=INK)
    d.text((M, 48), "小黑點眼連續長成「怒眉斜切的發光半月眼」：內眼角低、外眼角高（\\ /），眼裡白熱核心＋紅色同心環，"
                    "外面一圈煙霧暗框、外眼角上方一縷尖煙、往兩側伸出的細睫毛；嘴是偏左的細波浪撇嘴；臉中下方壓暗。",
           font=font(14), fill=SUB)

    # ---- row 1: reference + front / 3/4, day / night ----------------------------
    y = 84
    ref = ref_image()
    out.paste(ref.resize((T, int(ref.height * T / ref.width)), Image.Resampling.LANCZOS), (M, y))
    views = [
        ("正面・白天", "front, day", FP.Stage(0, 0, (T, T), 23, center=(0, 5.8, 0))),
        ("3/4・白天", "3/4, day", FP.Stage(35, 22, (T, T), 22, center=(0, 5.6, 0))),
        ("正面・夜晚（光環全亮）", "front, night: rings FULL_BRIGHT", FP.Stage(0, 0, (T, T), 23, bg=DARK, light=0.42,
                                                                          halo=True, center=(0, 5.8, 0))),
        ("3/4・夜晚", "3/4, night", FP.Stage(-32, 20, (T, T), 22, bg=DARK, light=0.42, halo=True,
                                           center=(0, 5.6, 0))),
    ]
    for i, (zh, en, st) in enumerate(views):
        out.paste(st.frame(fer), (M + (i + 1) * (T + M), y))
    ly = y + T + 6
    label(d, (M, ly), "原作 SR2（使用者截圖 sr2_feral.png）", "references/sr2_feral.png")
    for i, (zh, en, _) in enumerate(views):
        label(d, (M + (i + 1) * (T + M), ly), zh, en + " — 下垂果凍網格＋臉貼在變形後的正面")

    # ---- row 2: eye close-up layer breakdown ---------------------------------------
    y = ly + 58
    d.text((M, y), "單眼特寫：圖層拆解（觀看者右邊的眼睛；由下往上疊）｜ one eye, layer by layer", font=font(20), fill=INK)
    y += 34
    C = 280
    e = F.Eye(fer, 1)
    sc = 92                                   # px per model px
    q = F.build_face(fer).quads
    eye_x = e.cx + 0.25
    eye_y = e.cy + 0.3
    steps = [
        ("① 煙霧暗框＋尖煙", "smoke: radial alpha 0.95→0.5, feather 0.3", {F.L_SMOKE}),
        ("② 眼框（被眼瞼斜切）＋睫毛", "rim #1A0610 under the lid line, lashes 0.06", {F.L_SMOKE, F.L_EYE}),
        ("③ 外圈淡粉光＋紅環", "pale #FFB8C8 (0.88), ring #E8203C (0.70)",
         {F.L_SMOKE, F.L_EYE, F.L_RING0, F.L_RING0 + 1}),
        ("④ 白環＋深紅環＋白熱核心", "core #FFF3F6 (0.60, 0.26), ring2 #B0102A (0.38)",
         set(range(F.L_SMOKE, F.L_GLINT + 1))),
    ]
    rx0 = M
    rc = ref.crop((440, 300, 640, 470)).resize((C, int(C * 170 / 200)), Image.Resampling.LANCZOS)
    out.paste(rc, (rx0, y))
    label(d, (rx0, y + C + 6), "原作（右眼放大）", "SR2 screenshot, right eye")
    for i, (zh, en, keep) in enumerate(steps):
        x = M + (i + 1) * (C + M)
        im = flat([qq for qq in q if qq[0] in keep], (C, C), sc, eye_x, eye_y)
        dd = ImageDraw.Draw(im)
        if i == 1:   # show the lid line
            def S(px, py):
                return (C / 2 + (px - eye_x) * sc, C / 2 - (py - eye_y) * sc)
            x0, x1 = e.cx - 1.2, e.cx + 1.2
            pts = [S(x0, e.lid(x0)), S(x1, e.lid(x1))]
            for k in range(0, 20, 2):
                a, b = k / 20, (k + 1) / 20
                dd.line([(pts[0][0] + (pts[1][0] - pts[0][0]) * a, pts[0][1] + (pts[1][1] - pts[0][1]) * a),
                         (pts[0][0] + (pts[1][0] - pts[0][0]) * b, pts[0][1] + (pts[1][1] - pts[0][1]) * b)],
                        fill=(120, 230, 255), width=2)
            dd.text((8, 8), "眼瞼線 lid: y = cy + LID_D·ry + 0.9·(x - cx)", font=font(12), fill=(120, 230, 255))
            ox = e.cx - F.FOCUS_IN * e.rx
            oy = e.cy + (F.LID_D - F.FOCUS_DOWN) * e.ry - F.LID_K * F.FOCUS_IN * e.rx
            px, py = S(ox, oy)
            dd.ellipse([px - 4, py - 4, px + 4, py + 4], outline=(255, 240, 120), width=2)
            dd.text((px + 6, py + 4), "光環中心", font=font(11), fill=(255, 240, 120))
        out.paste(im, (x, y))
        label(d, (x, y + C + 6), zh, en)
    # final with shade + night version
    x = M + 5 * (C + M)
    im = flat(q, (C, C), sc, eye_x, eye_y)
    out.paste(im, (x, y))
    label(d, (x, y + C + 6), "⑤ 完成（含壓暗、嘴）", "all layers")
    x2 = x + C + M
    lit = [(l, [(v[0], v[1], *(np.array(v[2:5]) * (1.0 if l in F.EMISSIVE else 0.42)), v[5]) for v in vs])
           for l, vs in q]
    im = flat(lit, (C, C), sc, eye_x, eye_y, bg=tuple(int(c * 0.42) for c in BODY))
    if x2 + C <= W:
        out.paste(im, (x2, y))
        label(d, (x2, y + C + 6), "⑥ 夜晚：光環全亮", "rings + glint FULL_BRIGHT")

    # ---- row 3: neutral -> feral morph ------------------------------------------------
    y += C + 64
    d.text((M, y), "平常 → 野化 連續變形（8 格，參數 lerp；形狀是縮放／變形，只有光環亮度與壓暗是淡入）"
                   "｜ neutral → feral, no cross-fade", font=font(20), fill=INK)
    y += 34
    n8 = 8
    TT = (W - M) // n8 - M
    st = FP.Stage(0, 0, (TT, TT), TT / 17.4, center=(0, 5.8, 0))
    for i in range(n8):
        t = i / (n8 - 1)
        p = neu.lerp(fer, t)
        x = M + i * (TT + M)
        out.paste(st.frame(p), (x, y))
        e2 = F.Eye(p, 1)
        d.text((x, y + TT + 4), f"t = {t:.2f}", font=font(15), fill=INK)
        d.text((x, y + TT + 24), f"feral {p.feral:.2f}  shade {p.shade:.2f}", font=font(12), fill=SUB)
        d.text((x, y + TT + 40), f"lid {e2.fl:.2f}  rings {e2.fr:.2f}", font=font(12), fill=SUB)
    # zoomed eye strip
    y += TT + 64
    ZE = TT
    for i in range(n8):
        t = i / (n8 - 1)
        p = neu.lerp(fer, t)
        x = M + i * (ZE + M)
        im = flat(F.build_face(p).quads, (ZE, ZE // 2 + 40), 62, 2.95, 1.0)
        out.paste(im, (x, y))
    d.text((M, y + ZE // 2 + 46), "放大右眼：黑點先被眼瞼從外上方斜切成半月（lid 先到），再從光環中心長出同心環；"
                                  "煙霧與睫毛從黑點長出來；反光點縮小消失；嘴從偏右的偷笑滑到偏左、變成暗紅波浪。",
           font=font(13), fill=SUB)

    # ---- row 4: near in-game sizes -------------------------------------------------------
    y += ZE // 2 + 84
    d.text((M, y), "接近遊戲內的大小：每模型像素 6 px（近距離）與 3 px（約 2～3 格外），白天／夜晚"
                   "｜ near in-game sizes", font=font(20), fill=INK)
    y += 34
    x = M
    sizes = [(96, 5.5), (48, 2.75)]
    for night in (False, True):
        for key in ("neutral", "agitated", "feral"):
            p = F.PRESETS[key][2]
            for j, (sz, scl) in enumerate(sizes):
                kw = dict(bg=DARK, light=0.42, halo=True) if night else {}
                s_ = FP.Stage(35, 25, (sz, sz), scl, ss=4, center=(0, 5.2, 0), **kw)
                out.paste(s_.frame(p), (x + (0 if j == 0 else 24), y + (0 if j == 0 else 102)))
            d.text((x, y + 154), f"{F.PRESETS[key][0]}{'・夜' if night else ''}", font=font(13), fill=SUB)
            x += 96 + 18
        x += 20
    # tiny reference for scale
    rs = ref.resize((96, 95), Image.Resampling.LANCZOS)
    out.paste(rs, (x + 10, y))
    out.paste(ref.resize((48, 48), Image.Resampling.LANCZOS), (x + 34, y + 102))
    d.text((x + 10, y + 154), "原作縮小", font=font(13), fill=SUB)
    d.text((x + 130, y + 6), "3 px／模型像素時\n眼睛剩一個亮點\n＋暗框，仍看得出\n「發光的怒眼」", font=font(13), fill=SUB)

    # ---- row 5: per-species palette -------------------------------------------------------
    y += 190
    d.text((M, y), "物種色調：feral_palette(主色) 把整組顏色轉「物種色相 - 粉紅色相」，暗框與白熱核心不變，"
                   "紅環換成物種自己的顏色｜ per-species tinted glow", font=font(20), fill=INK)
    y += 34
    species = [("粉紅 Pink", (0xFF, 0x2F, 0x78)), ("蜂蜜 Honey", (0xFF, 0xC4, 0x3A)), ("水窪 Puddle", (0x3A, 0xA0, 0xFF)),
               ("岩石 Rock", (0x8A, 0x6A, 0x4A)), ("放射 Rad", (0x7A, 0xE0, 0x3A)), ("Tarr 紫黑", (0x7A, 0x2B, 0xD0))]
    CW = (W - M) // len(species) - M
    for i, (nm, body) in enumerate(species):
        pal = F.feral_palette(body)
        x = M + i * (CW + M)
        bodyc = tuple(int(c * 0.9) for c in body)
        im = flat(F.build_face(fer, pal=pal).quads, (CW, 190), 40, 0.0, 0.1, bg=bodyc, ss=3)
        out.paste(im, (x, y))
        d.text((x, y + 196), nm, font=font(15), fill=INK)
        for k, key in enumerate(("frame", "pale", "ring", "ring2", "core", "mouth", "shade")):
            c = tuple(int(round(v)) for v in pal[key])
            d.rectangle([x + k * 30, y + 222, x + k * 30 + 26, y + 244], fill=c, outline=(90, 86, 100))
        d.text((x, y + 248), "frame pale ring ring2 core mouth shade", font=font(9), fill=SUB)
    y += 270
    out = out.crop((0, 0, W, y + 10))
    out.save(FP.EX / "face_feral.png")
    print("face_feral.png", out.size)


# ---------------------------------------------------------------------------
def gif():
    fps = 20
    T = 160
    st = FP.Stage(0, 0, (T, T), 9.2, center=(0, 5.8, 0))
    plan = {0: "neutral", 12: "feral", 52: "neutral"}
    end = 80
    anim = F.FaceAnimator(F.PRESETS["neutral"][2])
    anim.blink_t = -1
    # slower approach than the default 12/s so the morph is visible: feral builds up over ~0.8 s
    frames = []
    label_ = "neutral"
    for i in range(end):
        if i in plan:
            anim.target = F.PRESETS[plan[i]][2]
            label_ = plan[i]
        if i:
            k = 1 - math.exp(-4 * (1 / fps))
            anim.current = anim.current.lerp(anim.target, k)
        im = st.frame(anim.current, face_ss=2)
        dd = ImageDraw.Draw(im)
        dd.text((6, 4), f"{F.PRESETS[label_][0]} {label_}  feral {anim.current.feral:.2f}", font=font(12),
                fill=(250, 246, 252))
        frames.append(im.convert("P", palette=Image.Palette.ADAPTIVE, colors=64))
    frames[0].save(FP.EX / "face_feral.gif", save_all=True, append_images=frames[1:], duration=50, loop=0,
                   optimize=True, disposal=1)
    print("face_feral.gif", len(frames), "frames")


if __name__ == "__main__":
    if len(sys.argv) > 1:
        FP.EX = Path(sys.argv[1])
        B.EX = FP.EX
    which = sys.argv[2:] or ["sheet", "gif"]
    if "sheet" in which:
        sheet()
    if "gif" in which:
        gif()
