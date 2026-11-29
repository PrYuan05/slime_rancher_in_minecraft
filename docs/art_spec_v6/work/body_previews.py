"""Body-mesh previews (spec 2.6A): body_sag.png and body_sag.gif.
Run: python3 -I body_previews.py <examples_dir>     (needs pink_slime.* from build_assets.py)

Every pose comes from ONE simulated hop (BodyAnim, 20 ticks/s): idle breathing ->
anticipation squash -> takeoff stretch -> landing impulse -> damped spring -> idle.
The PNG picks frames out of the same timeline the GIF plays.
"""
import math
import sys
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
INK, SUB, ACC = (240, 236, 244), (190, 186, 200), (255, 150, 190)

# hop timeline (ticks)
CY = 9.3             # camera centre height of the state rows (room for the hop)
T_ANTIC, T_TAKEOFF, T_LAND, T_CALM, T_LOOP = 40, 43, 55, 78, 96
HOP_H = 7.0          # apex height (model px) -- previews only; in game it is the entity's motion


def font(sz):
    return ImageFont.truetype(FONT, sz)


def simulate():
    """-> list of (tick, Frame, info) for one seamless 96-tick loop."""
    anim = B.BodyAnim()
    fa = F.FaceAnimator(F.PRESETS["neutral"][2])
    out = []
    for tick in range(T_LOOP):
        if tick == T_ANTIC:
            anim.anticipate()
            fa.target = F.PRESETS["excited"][2]
        if tick == T_TAKEOFF:
            anim.takeoff()
        if tick == T_LAND:
            anim.land()
            fa.target = F.PRESETS["happy"][2]
        if tick == T_CALM:
            fa.target = F.PRESETS["neutral"][2]
        if tick in (14, 88):
            fa.blink()
        if T_TAKEOFF <= tick < T_LAND:
            u = (tick - T_TAKEOFF + 1) / (T_LAND - T_TAKEOFF + 1)
            alt = 4 * HOP_H * u * (1 - u)
        else:
            alt = 0.0
        airborne = 1.0 - anim.ground
        face = B.face_for_body(fa.shown(), anim.squash01(), airborne)
        sp, cp = anim.shell(), anim.core()
        out.append((tick, B.Frame(sp, cp, alt, face),
                    dict(sag=sp.sag, h=(1 + sp.stretch) / (1 + B.VOL * sp.sag), core_sag=cp.sag,
                         ground=anim.ground, alt=alt)))
        anim.step(0.05)
        fa.step(0.05, auto_blink=False)
    return out


def render(frame, yaw, pitch, size, scale, bg=GREY, ss=3, center=(0, 5.5, 0), **kw):
    cam = GR.Camera(yaw, pitch, scale * ss, (size[0] * ss, size[1] * ss), center=center)
    return B.to_image(B.render_slime(cam, frame, bg, **kw), size)


def old_box(size, scale, yaw=35, pitch=22, face="neutral", center=(0, 5.5, 0)):
    bones = GR.load_geo(EX / "pink_slime.geo.json")
    tex = np.asarray(Image.open(EX / "pink_slime.png").convert("RGBA"))
    ss = 3
    cam = GR.Camera(yaw, pitch, scale * ss, (size[0] * ss, size[1] * ss), center=center)
    img = GR.render(cam, bones, tex, None, GREY, face_quads=F.build_face(F.PRESETS[face][2]).quads)
    return B.to_image(img, size)


def silhouette(frame, yaw, pitch, size, scale, center=(0, 5.5, 0)):
    """Alpha mask of the body (for outline overlays)."""
    cam = GR.Camera(yaw, pitch, scale * 2, (size[0] * 2, size[1] * 2), center=center)
    a = B.render_slime(cam, frame, (0, 0, 0), light=1.0, shadow=False, sheen=False)
    m = (a.max(axis=2) > 0.02).astype(np.uint8) * 255
    return Image.fromarray(m, "L").resize(size, Image.Resampling.BOX)


def outline(mask, col, width=2):
    from PIL import ImageFilter
    m = mask.point(lambda v: 255 if v > 127 else 0)
    edge = Image.fromarray((np.asarray(m.filter(ImageFilter.MaxFilter(2 * width + 1)), np.int16)
                            - np.asarray(m, np.int16)).clip(0, 255).astype(np.uint8))
    lay = Image.new("RGBA", mask.size, col + (0,))
    lay.putalpha(edge)
    return lay


# ---------------------------------------------------------------------------
def body_sag_png(sim):
    by_tick = {t: (fr, info) for t, fr, info in sim}
    reb = min(range(T_LAND + 1, T_LAND + 14), key=lambda t: by_tick[t][1]["sag"])
    cols = [
        ("靜止", "rest", 0),
        ("待機呼吸・吐氣", "breath, sag max", 12),
        ("待機呼吸・吸氣", "breath, sag min", 36),
        ("蓄力壓扁", "anticipation", T_TAKEOFF - 1),
        ("空中拉長", "mid-air stretch", (T_TAKEOFF + T_LAND) // 2),
        ("落地瞬間", "landing impact", T_LAND),
        ("回彈", "rebound overshoot", reb),
    ]
    TW, TH, M = 232, 232, 12
    W = M + len(cols) * (TW + M)
    top = 92
    rows = [("側面（yaw 90°）：細線是地面", 90, 0, 10.5), ("3/4 視角（yaw 35°、pitch 22°）", 35, 22, 10.5)]
    graph_h = 190
    cmp_h = 330
    H = top + len(rows) * (TH + 30) + 96 + graph_h + 40 + cmp_h + 20
    out = Image.new("RGB", (W, H), PANEL)
    d = ImageDraw.Draw(out)
    d.text((M, 12), "受重力往下擠壓的果凍身體（§2.6A）｜ 同一隻 Pink Slime、同一次跳躍的 7 個時刻", font=font(24), fill=INK)
    d.text((M, 46), f"網格：圓角立方每面 8×8 格（386 個頂點、384 個四邊形），貼圖不變（64×64，像素格仍看得見）；"
                    f"sag {B.SAG0}、底部外鼓 1 + sag × {B.SAG_K} × (1 - smoothstep(h))、貼地 +{B.FOOT_W:.0%}、頂部圓頂、保持體積；",
           font=font(13), fill=SUB)
    d.text((M, 66), f"呼吸 ±{B.BREATH_AMP}／{B.BREATH_T} 秒；落地彈簧 k {B.SPRING_K:g}、阻尼 {B.SPRING_C:g}；"
                    f"內核延遲 {B.CORE_LAG_TICKS} tick、幅度 ×{B.CORE_AMP}；地面接觸陰影跟著 sag 與高度變化。",
           font=font(13), fill=SUB)
    y = top
    for title, yaw, pitch, sc in rows:
        d.text((M, y), title, font=font(17), fill=INK)
        for i, (zh, en, t) in enumerate(cols):
            fr, info = by_tick[t]
            im = render(fr, yaw, pitch, (TW, TH), sc, center=(0, CY, 0))
            x = M + i * (TW + M)
            out.paste(im, (x, y + 26))
            gd = ImageDraw.Draw(out)
            if yaw == 90:   # ground line in the side view
                gy = y + 26 + TH // 2 + int(CY * sc)
                gd.line([(x + 4, gy), (x + TW - 5, gy)], fill=(96, 96, 100), width=1)
        y += TH + 30
    for i, (zh, en, t) in enumerate(cols):
        fr, info = by_tick[t]
        x = M + i * (TW + M)
        d.text((x, y), f"{zh}", font=font(18), fill=INK)
        d.text((x, y + 24), f"{en}・tick {t}", font=font(12), fill=SUB)
        d.text((x, y + 42), f"sag {info['sag']:.2f}・高 ×{info['h']:.2f}", font=font(13), fill=ACC)
        d.text((x, y + 60), f"內核 sag {info['core_sag']:.2f}" + (f"・離地 {info['alt']:.1f}" if info['alt'] else ""),
               font=font(12), fill=SUB)
    y += 96
    # ---- curves ----
    gx0, gx1 = M + 240, W - M - 10
    d.text((M, y + 4), "時間曲線（20 tick／秒）", font=font(16), fill=INK)
    d.text((M, y + 28), "— 外殼 sag", font=font(13), fill=ACC)
    d.text((M, y + 46), "— 高度倍率", font=font(13), fill=(140, 210, 255))
    d.text((M, y + 64), "— 內核 sag（慢 2 tick、×0.6）", font=font(13), fill=(255, 214, 110))
    d.text((M, y + 82), "▒ 離地", font=font(13), fill=(150, 150, 160))
    gt, gb = y + 8, y + graph_h - 22
    d.rectangle([gx0, gt, gx1, gb], outline=(80, 78, 90))
    ts = [t for t, _, _ in sim]

    def X(t):
        return gx0 + (gx1 - gx0) * t / (len(ts) - 1)

    def Yv(v, lo, hi):
        return gb - (gb - gt) * (v - lo) / (hi - lo)
    for t, fr, info in sim:
        if info["alt"] > 0:
            d.rectangle([X(t) - 3, gt + 1, X(t) + 3, gb - 1], fill=(58, 56, 68))
    for key, col, lo, hi in (("sag", ACC, -0.1, 0.55), ("core_sag", (255, 214, 110), -0.1, 0.55),
                             ("h", (140, 210, 255), 0.55, 1.15)):
        pts = [(X(t), Yv(info[key], lo, hi)) for t, _, info in sim]
        d.line(pts, fill=col, width=2)
    for zh, en, t in cols:
        d.line([(X(t), gt), (X(t), gb)], fill=(120, 118, 130))
        d.text((X(t) + 2, gb + 2), zh, font=font(11), fill=SUB)
    y += graph_h + 20
    # ---- comparison row ----
    d.text((M, y), "對照：SR2 原作 ｜ 舊的硬方塊（§2.6A.4 的退路仍用它） ｜ 新的可變形網格 ｜ 側面輪廓疊圖 ｜ 變形後的 8×8 網格", font=font(17), fill=INK)
    y += 30
    CW = 280
    ref = Image.open(EX.resolve().parent / "references" / "sr2_face_5.png").convert("RGB")
    ref = ref.resize((int(ref.width * 280 / ref.height), 280), Image.Resampling.LANCZOS)
    out.paste(ref.crop((0, 0, min(CW, ref.width), 280)), (M, y))
    d.text((M, y + 284), "SR2：底部攤開、頂部圓、大片柔和高光", font=font(12), fill=SUB)
    x = M + CW + M
    out.paste(old_box((CW, 280), 15.5), (x, y))
    d.text((x, y + 284), "舊：三盒交叉的硬方塊（像玻璃箱）", font=font(12), fill=SUB)
    x += CW + M
    rest = by_tick[0][0]
    out.paste(render(rest, 35, 22, (CW, 280), 15.5), (x, y))
    d.text((x, y + 284), "新：同一張貼圖，網格受重力下垂", font=font(12), fill=SUB)
    x += CW + M
    side = render(rest, 90, 0, (CW, 280), 17, center=(0, 6, 0)).convert("RGBA")
    old_m = silhouette_old((CW, 280), 17)
    side.alpha_composite(outline(old_m, (120, 220, 255), 1))
    side.alpha_composite(outline(silhouette(by_tick[T_LAND][0], 90, 0, (CW, 280), 17, center=(0, 6, 0)),
                                 (255, 214, 110), 1))
    out.paste(side.convert("RGB"), (x, y))
    d.text((x, y + 284), "藍＝舊方塊輪廓　黃＝落地壓扁輪廓", font=font(12), fill=SUB)
    x += CW + M
    if x + CW <= W:
        cam = GR.Camera(35, 22, 15.5 * 3, (CW * 3, 280 * 3), center=(0, 5.5, 0))
        img = B.render_slime(cam, rest, GREY, wire=True)
        out.paste(B.to_image(img, (CW, 280)), (x, y))
        d.text((x, y + 284), "外殼網格：每面 8×8，邊緣較密", font=font(12), fill=SUB)
    out.save(EX / "body_sag.png")
    return out


def silhouette_old(size, scale):
    bones = GR.load_geo(EX / "pink_slime.geo.json")
    tex = np.asarray(Image.open(EX / "pink_slime.png").convert("RGBA"))
    cam = GR.Camera(90, 0, scale * 2, (size[0] * 2, size[1] * 2), center=(0, 6, 0))
    a = GR.render(cam, bones, tex, None, (0, 0, 0), shadow=False)
    m = (a.max(axis=2) > 0.02).astype(np.uint8) * 255
    return Image.fromarray(m, "L").resize(size, Image.Resampling.BOX)


def body_sag_gif(sim, size=(220, 220), scale=8.6, colors=80):
    frames = [render(fr, 35, 20, size, scale, center=(0, 8.2, 0)) for t, fr, info in sim]
    # one shared palette built from a montage of key frames (mouth colours, squash, air)
    keys = [0, 44, 49, 55, 60, 70]
    mont = Image.new("RGB", (size[0] * len(keys), size[1]))
    for i, k in enumerate(keys):
        mont.paste(frames[k], (i * size[0], 0))
    pal = mont.quantize(colors=colors, method=Image.Quantize.MEDIANCUT)
    q = [f.quantize(palette=pal, dither=Image.Dither.NONE) for f in frames]
    q[0].save(EX / "body_sag.gif", save_all=True, append_images=q[1:], duration=50, loop=0,
              optimize=True, disposal=1)
    return frames


if __name__ == "__main__":
    if len(sys.argv) > 1:
        EX = Path(sys.argv[1])
        B.EX = EX
    which = sys.argv[2:] or ["png", "gif"]
    sim = simulate()
    if "png" in which:
        body_sag_png(sim)
    if "gif" in which:
        body_sag_gif(sim)
    print("ok")
