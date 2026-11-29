"""Face system previews: face_expressions.png, face_morph.png, face_morph.gif.
Run: python3 -I face_previews.py <examples_dir>   (needs pink_slime.* from build_assets.py)

Every image is the real pink slime (geo_render.py) with the vector face from
face.py projected onto the shell front -- the same quads SlimeFace.java emits.
"""
import math
import sys
from dataclasses import fields, replace
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, str(Path(__file__).resolve().parent))
import body_mesh as B  # noqa: E402
import face as F  # noqa: E402
import geo_render as GR  # noqa: E402

EX = Path(__file__).resolve().parent.parent / "examples"
FONT = "/usr/share/fonts/truetype/wqy/wqy-zenhei.ttc"
GREY, DARK, PANEL = (124, 124, 128), (22, 20, 30), (44, 42, 52)
INK, SUB = (240, 236, 244), (190, 186, 200)


def font(sz):
    return ImageFont.truetype(FONT, sz)


class Stage:
    """A fixed camera + pre-rendered slime without face; faces are drawn per frame.

    Default body = the deformable sagging mesh at rest (body_mesh.py, spec 2.6A); the face is
    wrapped onto its deformed front.  box=True renders the old rigid three-box geo instead
    (the spec 2.6A.4 fallback)."""

    def __init__(self, yaw, pitch, size, scale, bg=GREY, ss=3, light=1.0, halo=False, center=(0, 6, 0), box=False):
        w, h = size if isinstance(size, tuple) else (size, size)
        self.cam = GR.Camera(yaw, pitch, scale * ss, (w * ss, h * ss), center=center)
        self.size, self.ss, self.light, self.box = (w, h), ss, light, box
        # the halo is additive and drawn last; the face is composited over the finished slime
        if box:
            bones = GR.load_geo(EX / "pink_slime.geo.json")
            tex = np.asarray(Image.open(EX / "pink_slime.png").convert("RGBA"))
            htex = np.asarray(Image.open(EX / "pink_slime_halo.png").convert("RGBA")) if halo else None
            self.base = GR.render(self.cam, bones, tex, htex, bg, light=light)
        else:
            self.body = B.rest_frame(face=None)
            self.base = B.render_slime(self.cam, self.body, bg, light=light, halo=halo)

    def frame(self, params, face_ss=2):
        img = self.base.copy()
        if params is not None:
            if self.box:
                GR.draw_face(self.cam, img, F.build_face(params).quads, self.light, ss=face_ss)
            else:
                B.draw_face_on_body(self.cam, img, replace(self.body, face=params), self.light)
        im = Image.fromarray((np.clip(img, 0, 1) * 255 + 0.5).astype(np.uint8), "RGB")
        return im.resize(self.size, Image.Resampling.BOX)


def diff_text(p):
    out = []
    first = ("feral", "shade", "mouthWave")            # the feral params first, so the caption shows them
    for f in sorted(fields(F.FaceParams), key=lambda f: f.name not in first):
        v, d = getattr(p, f.name), getattr(F.N, f.name)
        if abs(v - d) > 1e-6:
            out.append(f"{f.name} {v:g}")
    return out


# ---------------------------------------------------------------------------
def face_expressions():
    T, M, LBL = 262, 14, 56
    RW = 176                                   # reference column width
    keys = list(F.PRESETS)
    cols = 5
    rows = (len(keys) + cols - 1) // cols
    gx = M + RW + 2 * M                        # grid left
    W = gx + cols * (T + M)
    gy = 70
    grid_h = rows * (T + LBL + M)
    y34 = gy + grid_h + 8
    H = y34 + 30 + 420 + 40 + 230
    out = Image.new("RGB", (W, H), PANEL)
    d = ImageDraw.Draw(out)
    d.text((M, 12), "向量表情 10 種（§2.6.2）｜ Parametric vector faces, 10 presets", font=font(24), fill=INK)
    d.text((M, 44), "SR2 的臉：兩顆分得很開的小黑點眼睛、偏右的偷笑小嘴，興奮或吃東西時張成大 O（深紅褐內部＋粉紅舌頭）。"
                    "每一幀由 FaceParams 算出多邊形，投影到外殼正面前 0.02。", font=font(14), fill=SUB)
    # SR2 reference column
    d.text((M, gy - 2), "原作參考 SR2", font=font(17), fill=INK)
    ry = gy + 24
    notes = {1: "O 嘴＋舌頭", 2: "O 嘴（Honey 混種）", 3: "小 o 嘴", 4: "O 嘴偏右", 5: "偏右的偷笑小嘴"}
    ref_dir = EX.resolve().parent / "references"
    for i in range(1, 6):
        fp = ref_dir / f"sr2_face_{i}.png"
        if not fp.exists():
            continue
        im = Image.open(fp).convert("RGB")
        h = int(im.height * RW / im.width)
        if h > 190:
            im = im.resize((int(im.width * 190 / im.height), 190), Image.Resampling.LANCZOS)
        else:
            im = im.resize((RW, h), Image.Resampling.LANCZOS)
        out.paste(im, (M, ry))
        d.text((M, ry + im.height + 2), f"圖 {i}：{notes[i]}", font=font(12), fill=SUB)
        ry += im.height + 22
    # the 10 presets on the slime front
    front = Stage(0, 0, (T, T), 15.5, center=(0, 5.8, 0))
    for i, key in enumerate(keys):
        zh, en, p = F.PRESETS[key]
        x = gx + (i % cols) * (T + M)
        y = gy + (i // cols) * (T + LBL + M)
        out.paste(front.frame(p), (x, y))
        d.text((x, y + T + 3), f"{zh}  {en}", font=font(19), fill=INK)
        txt = ", ".join(diff_text(p)) or "全部預設值（偷笑小嘴） all defaults"
        lines, cur = [], ""
        for part in txt.split(", "):
            if len(cur) + len(part) > 40:
                lines.append(cur.rstrip(", "))
                cur = ""
            cur += part + ", "
        lines.append(cur.rstrip(", "))
        for j, ln in enumerate(lines[:2]):
            d.text((x, y + T + 25 + j * 15), ln, font=font(11), fill=SUB)
    # 3/4 views
    d.text((gx, y34), "3/4 視角：臉貼在殼上（臉的多邊形用同一台攝影機投影）", font=font(18), fill=INK)
    q = Stage(35, 25, (420, 420), 19.5, center=(0, 5.5, 0))
    out.paste(q.frame(F.PRESETS["neutral"][2]), (gx, y34 + 30))
    q2 = Stage(-30, 18, (300, 300), 13.5, center=(0, 5.5, 0))
    out.paste(q2.frame(F.PRESETS["excited"][2]), (gx + 420 + M, y34 + 30))
    nq = Stage(35, 25, (300, 300), 13.5, bg=DARK, light=0.5, halo=True, center=(0, 5.5, 0))
    img = nq.base.copy()
    GR.draw_face(nq.cam, img, F.build_face(F.PRESETS["happy"][2]).quads, 0.5)
    out.paste(Image.fromarray((np.clip(img, 0, 1) * 255 + .5).astype(np.uint8)).resize((300, 300), Image.Resampling.BOX),
              (gx + 420 + 300 + 2 * M, y34 + 30))
    d.text((gx, y34 + 30 + 424), "平常（偷笑）", font=font(13), fill=SUB)
    d.text((gx + 420 + M, y34 + 30 + 304), "另一側 3/4：興奮（O 嘴）", font=font(13), fill=SUB)
    d.text((gx + 720 + 2 * M, y34 + 30 + 304), "夜間＋光暈：開心（^ ^）", font=font(13), fill=SUB)
    # near in-game sizes
    y0 = y34 + 30 + 420 + 34
    d.text((M, y0), "接近遊戲內的大小：每模型像素 6 px（近距離）與 3 px（約 2～3 格外）｜ near in-game sizes", font=font(18), fill=INK)
    x = M
    small = Stage(35, 25, (48, 48), 2.75, ss=4, center=(0, 5.2, 0))
    mid = Stage(35, 25, (96, 96), 5.5, ss=4, center=(0, 5.2, 0))
    for key in keys:
        p = F.PRESETS[key][2]
        out.paste(mid.frame(p), (x, y0 + 32))
        out.paste(small.frame(p), (x + 24, y0 + 32 + 102))
        d.text((x + 2, y0 + 32 + 154), F.PRESETS[key][0], font=font(13), fill=SUB)
        x += 96 + 14
    d.text((x + 10, y0 + 40), "上：6 px／模型像素\n下：3 px／模型像素\n小黑點眼睛在遠處\n仍然看得出來", font=font(13), fill=SUB)
    out.save(EX / "face_expressions.png")


# ---------------------------------------------------------------------------
def face_morph():
    T, M = 196, 10
    st = Stage(0, 0, (T, T), 14.5, center=(0, 5.8, 0))
    # neutral (settled) -> target happy at frame 1 -> target feeding at frame 6
    fps = 20
    anim = F.FaceAnimator(F.PRESETS["neutral"][2])
    seq = []
    for i in range(11):
        if i == 1:
            anim.target = F.PRESETS["excited"][2]
        if i == 6:
            anim.target = F.PRESETS["feeding"][2]
        if i > 0:
            anim.step(1 / fps, auto_blink=False)
        seq.append((i, anim.current, "neutral" if i < 1 else "excited" if i < 6 else "feeding"))
    n = len(seq)
    W = M + n * (T + M)
    H = 60 + (T + 58) + 30 + (T + 58) + 230
    out = Image.new("RGB", (W, H), PANEL)
    d = ImageDraw.Draw(out)
    d.text((M, 10), "連續變形，不是換圖 ｜ continuous interpolation, not frame swapping", font=font(24), fill=INK)
    d.text((M, 40), "每幀 current = lerp(current, target, 1 - exp(-12·dt))，20 fps → dt 0.05 s，每幀走剩餘差距的 45.1%；"
                    "第 1 幀目標改為「興奮」，第 6 幀改為「進食」", font=font(14), fill=SUB)
    y = 66
    k = 1 - math.exp(-12 / fps)
    for j, (i, p, tgt) in enumerate(seq):
        x = M + j * (T + M)
        out.paste(st.frame(p), (x, y))
        zh = F.PRESETS[tgt][0]
        d.text((x, y + T + 4), f"#{i}  t={i / fps:.2f}s", font=font(14), fill=INK)
        d.text((x, y + T + 22), f"目標 {zh} {tgt}", font=font(12), fill=SUB)
        d.text((x, y + T + 38), f"open {p.mouthOpen:.2f} W {p.mouthW:.2f} X {p.mouthX:.2f} eye {p.eyeOpen:.2f}",
               font=font(11), fill=SUB)
    # blink row: eyeOpen 1 -> 0 -> 1 over 4 ticks, shown every half tick (partialTick)
    y2 = y + T + 58 + 24
    d.text((M, y2 - 24), "眨眼：4 tick 內 eyeOpen 1 → 0 → 1（每半 tick 一格，用 partialTick 插值；小黑點連續壓扁成一條短弧再張開，不是換圖）",
           font=font(15), fill=INK)
    base = F.PRESETS["neutral"][2]
    for j in range(n):
        t = j * 0.5 * 4 / 4  # half ticks, 0 .. 5
        x = M + j * (T + M)
        if t <= 4:
            f = 0.5 + 0.5 * math.cos(2 * math.pi * t / 4)
        else:
            f = 1.0
        out.paste(st.frame(replace(base, eyeOpen=f)), (x, y2))
        d.text((x, y2 + T + 4), f"tick {t:.1f}", font=font(14), fill=INK)
        d.text((x, y2 + T + 22), f"eyeOpen {f:.2f}", font=font(12), fill=SUB)
    # parameter chart (continuous curves, 4x finer than the frames)
    y3 = y2 + T + 58
    cw, ch = W - 2 * M - 180, 180
    cx0 = M + 40
    d.rectangle([cx0, y3, cx0 + cw, y3 + ch], outline=(90, 86, 100))
    d.text((M, y3 - 2), "1", font=font(12), fill=SUB)
    d.text((M, y3 + ch - 14), "0", font=font(12), fill=SUB)
    series = {"mouthOpen": (120, 200, 255), "mouthW / 4": (255, 160, 205), "eyeOpen": (255, 214, 90),
              "tongue": (150, 235, 150)}
    sub = 8
    a = F.FaceAnimator(F.PRESETS["neutral"][2])
    pts = {k_: [] for k_ in series}
    steps = (n - 1) * sub
    for s in range(steps + 1):
        fi = s / sub
        # same schedule as the frames: the step that ENDS at frame 1 already chases "happy"
        if s > 0:
            a.target = F.PRESETS["excited" if fi <= 5 else "feeding"][2]
            a.step(1 / fps / sub, auto_blink=False)
        for k_ in series:
            v = a.current.mouthW / 4 if k_ == "mouthW / 4" else getattr(a.current, k_)
            pts[k_].append((cx0 + cw * s / steps, y3 + ch - v * ch))
    for j in range(n):
        xx = cx0 + cw * j / (n - 1)
        d.line([(xx, y3), (xx, y3 + ch)], fill=(64, 62, 74))
    for k_, col in series.items():
        d.line(pts[k_], fill=col, width=2)
        # frame samples
        for j in range(n):
            px_, py_ = pts[k_][j * sub]
            d.ellipse([px_ - 3, py_ - 3, px_ + 3, py_ + 3], fill=col)
    for j, (k_, col) in enumerate(series.items()):
        d.line([(cx0 + cw + 20, y3 + 14 + j * 24), (cx0 + cw + 44, y3 + 14 + j * 24)], fill=col, width=3)
        d.text((cx0 + cw + 50, y3 + 6 + j * 24), k_, font=font(13), fill=INK)
    d.text((cx0, y3 + ch + 6), f"參數隨時間連續變化（點 = 上面各幀；k = {k:.3f}／幀，約 0.25 秒走完 95%）", font=font(13), fill=SUB)
    out.save(EX / "face_morph.png")


def face_gif():
    fps = 20
    T = 200
    st = Stage(0, 0, (T, T), 13, center=(0, 5.8, 0))
    plan = [(0, "neutral"), (14, "neutral*blink"), (26, "happy"), (48, "excited"), (70, "feeding"),
            (92, "shy"), (114, "neutral"), (134, None)]
    anim = F.FaceAnimator(F.PRESETS["neutral"][2])
    frames = []
    events = dict(plan)
    label = "neutral"
    for i in range(plan[-1][0]):
        ev = events.get(i)
        if ev:
            if ev.endswith("*blink"):
                anim.blink()
            else:
                anim.target = F.PRESETS[ev][2]
                label = ev
        p = anim.step(1 / fps, auto_blink=False) if i else anim.shown()
        im = st.frame(p, face_ss=2)
        dd = ImageDraw.Draw(im)
        zh = F.PRESETS[label][0]
        dd.text((6, 4), f"{zh} {label}", font=font(14), fill=(250, 246, 252))
        frames.append(im.convert("P", palette=Image.Palette.ADAPTIVE, colors=64))
    frames[0].save(EX / "face_morph.gif", save_all=True, append_images=frames[1:], duration=50, loop=0,
                   optimize=True, disposal=1)


if __name__ == "__main__":
    if len(sys.argv) > 1:
        EX = Path(sys.argv[1])
        B.EX = EX
    which = sys.argv[2:] or ["expressions", "morph", "gif"]
    if "expressions" in which:
        face_expressions()
    if "morph" in which:
        face_morph()
    if "gif" in which:
        face_gif()
    print("ok")
