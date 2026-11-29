"""Make preview_slime.png, preview_plort.png, preview_textures.png.
Run: python3 -I make_previews.py <examples_dir>"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, str(Path(__file__).resolve().parent))
import body_mesh as BM  # noqa: E402
import build_assets as BA  # noqa: E402
import face as F  # noqa: E402
import geo_render as GR  # noqa: E402

EX = Path(__file__).resolve().parent.parent / "examples"
FONT = "/usr/share/fonts/truetype/wqy/wqy-zenhei.ttc"
GREY, DARK = (124, 124, 128), (22, 20, 30)
INK_L, INK_D = (240, 236, 244), (30, 28, 36)


def font(sz):
    return ImageFont.truetype(FONT, sz)


def render_view(yaw, pitch, bg, size=512, ss=3, scale=24, halo=True, back_faces=True, light=1.0,
                face="neutral", box=False, center=(0, 6, 0)):
    """face: preset id, a FaceParams, or None (no face).
    Default body = the deformable gravity-sag mesh at rest (body_mesh.py, spec 2.6A);
    box=True = the old rigid three-box geo (pink_slime.geo.json, the spec 2.6A.4 fallback)."""
    if isinstance(face, str):
        face = F.PRESETS[face][2]
    cam = GR.Camera(yaw, pitch, scale * ss, (size * ss, size * ss), center=center)
    if not box:
        fr = BM.rest_frame(face=None)
        fr.face = face
        img = BM.render_slime(cam, fr, bg, light=light, halo=halo, back_faces=back_faces)
        return BM.to_image(img, (size, size))
    bones = GR.load_geo(EX / "pink_slime.geo.json")
    tex = np.asarray(Image.open(EX / "pink_slime.png").convert("RGBA"))
    htex = np.asarray(Image.open(EX / "pink_slime_halo.png").convert("RGBA")) if halo else None
    quads = F.build_face(face).quads if face is not None else None
    img = GR.render(cam, bones, tex, htex, bg, back_faces=back_faces, light=light, face_quads=quads)
    im = Image.fromarray((img * 255 + 0.5).astype(np.uint8), "RGB")
    return im.resize((size, size), Image.Resampling.BOX)


def label(draw, xy, text, sz=22, fill=INK_L, anchor="la"):
    draw.text(xy, text, font=font(sz), fill=fill, anchor=anchor)


def preview_slime():
    P, M, T = 480, 16, 50
    views = [
        ("3/4 視角（yaw 35°、pitch 25°）", 35, 25),
        ("正面", 0, 0),
    ]
    # (label, background, halo on?, light level of the lit layers; eyes layer is always full-bright)
    cols = [("中灰背景・白天（只有 ① 內核 ＋ ② 外殼 ＋ 光澤）", GREY, False, 1.0),
            ("暗背景・夜間（＋ ③ 光暈，光照 ×0.5）", DARK, True, 0.5)]
    W = M + len(cols) * (P + M)
    H = 112 + len(views) * (P + T + M) + 150
    out = Image.new("RGB", (W, H), (44, 42, 52))
    d = ImageDraw.Draw(out)
    label(d, (M, 14), "Pink Slime 範例：受重力下垂的果凍網格（§2.6A）＋ 光暈 ＋ 向量臉（平常）", 24)
    label(d, (M, 44), "身體＝每面 8×8 格的圓角立方網格（body_mesh.py），每幀變形：底部外鼓、貼地攤平、頂部圓頂；法線重算、逐頂點平滑明暗；"
                      "貼圖不變（64×64）", 14, (190, 186, 200))
    label(d, (M, 64), "內核 cutout ＋ 外殼 translucent（由遠到近混色）＋ 光澤 ＋ 光暈 eyes 加法（只在輪廓亮）＋ 地面接觸陰影。", 14,
          (190, 186, 200))
    label(d, (M, 84), "舊的三盒硬方塊 pink_slime.geo.json 保留為 §2.6A.4 的退路（右下角縮圖；對照見 body_sag.png）", 14,
          (190, 186, 200))
    y = 112
    for title, yaw, pitch in views:
        for i, (cname, bg, halo, light) in enumerate(cols):
            x = M + i * (P + M)
            im = render_view(yaw, pitch, bg, size=P, scale=24, halo=halo, light=light, center=(0, 5.6, 0))
            out.paste(im, (x, y + T))
            label(d, (x, y + 4), title, 19)
            label(d, (x, y + 26), cname, 14, (190, 186, 200))
        y += P + T + M
    # in-game-size strip: what it looks like at small sizes
    label(d, (M, y + 4), "接近遊戲內的大小（每單位 2 px 與 4 px，無縮放濾鏡）；最右：舊的硬方塊（退路）", 19)
    x = M
    for bg, halo, light in ((GREY, False, 1.0), (DARK, True, 0.5)):
        for sc, sz in ((2, 48), (4, 96)):
            im = render_view(35, 25, bg, size=sz, ss=4, scale=sc, halo=halo, light=light, center=(0, 5.6, 0))
            out.paste(im, (x, y + 36 + (96 - sz)))
            x += sz + 12
        x += 24
    im = render_view(35, 25, GREY, size=96, ss=4, scale=4, halo=False, box=True)
    out.paste(im, (x + 24, y + 36))
    out.save(EX / "preview_slime.png")


def preview_plort():
    plort = Image.open(EX / "pink_plort.png").convert("RGBA")
    W, H = 820, 500
    out = Image.new("RGB", (W, H), (44, 42, 52))
    d = ImageDraw.Draw(out)
    label(d, (16, 12), "Pink Plort（16×16，10 色，§1 ＋ §3.2）", 24)
    # 8x with faint pixel grid, on a dark and on a light tile
    for i, bg in enumerate([(30, 28, 38), (150, 150, 156)]):
        ox, oy = 16 + i * 148, 52
        tile = Image.new("RGBA", (128, 128), bg + (255,))
        big = plort.resize((128, 128), Image.Resampling.NEAREST)
        tile.alpha_composite(big)
        td = ImageDraw.Draw(tile)
        gc = (255, 255, 255, 28) if i == 0 else (0, 0, 0, 30)
        ov = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
        od = ImageDraw.Draw(ov)
        for k in range(0, 129, 8):
            od.line([(k, 0), (k, 127)], fill=gc)
            od.line([(0, k), (127, k)], fill=gc)
        if i == 1:
            tile.alpha_composite(ov)
        out.paste(tile.convert("RGB"), (ox, oy))
    label(d, (16, 186), "8×（暗底／亮底＋格線，1 格 = 1 px）", 16, (190, 186, 200))
    # palette swatches
    px = 330
    label(d, (px, 52), "色票（亮 → 暗）", 18)
    for j, (k, hx) in enumerate(BA.PLORT_PAL.items()):
        yy = 80 + j * 21
        d.rectangle([px, yy, px + 28, yy + 17], fill=BA.hexrgb(hx))
        label(d, (px + 36, yy), f"{k}  {hx}", 15)
    notes = ["W 主高光 3×2（左上切面）", "A 左上切面　B 頂切面／反射光",
             "K 1 px 過渡、邊緣光、底部透光", "C 主色（右切面）　c 1 px 過渡",
             "D 左下切面　E 底切面", "o／O 選擇性外框（左上亮一階）"]
    for j, t in enumerate(notes):
        label(d, (px + 190, 80 + j * 24), t, 15, (210, 206, 220))
    # hotbar strips
    def hotbar(scale, y):
        slot = 20 * scale
        bar = Image.new("RGBA", (slot * 9 + 2 * scale, slot + 2 * scale), (0, 0, 0, 0))
        bd = ImageDraw.Draw(bar)
        bd.rectangle([0, 0, bar.width - 1, bar.height - 1], fill=(22, 22, 22, 235))
        for s in range(9):
            sx = scale + s * slot
            bd.rectangle([sx, scale, sx + slot - 1, scale + slot - 1], fill=(139, 139, 139, 255))
            bd.rectangle([sx + scale, 2 * scale, sx + slot - 1 - scale, slot - 1], fill=(55, 55, 58, 255))
        icon = plort.resize((16 * scale, 16 * scale), Image.Resampling.NEAREST)
        for s in (0, 1, 4):
            bar.alpha_composite(icon, (scale + s * slot + 2 * scale, 3 * scale))
        sel = scale + 1 * slot
        bd.rectangle([sel - scale, 0, sel + slot + scale - 1, slot + 2 * scale - 1],
                     outline=(235, 235, 235, 255), width=scale)
        return bar
    y = 304
    label(d, (16, y), "快捷欄 1×（原尺寸）", 16, (190, 186, 200))
    b1 = hotbar(1, 0)
    scene = Image.new("RGB", (W - 32, 40), (92, 120, 76))   # grass-ish world behind the hotbar
    scene.paste(b1, (8, 9), b1)
    out.paste(scene, (16, y + 24))
    label(d, (16, y + 76), "快捷欄 2×（GUI 縮放 2）", 16, (190, 186, 200))
    b2 = hotbar(2, 0)
    scene = Image.new("RGB", (W - 32, 60), (92, 120, 76))
    scene.paste(b2, (8, 7), b2)
    out.paste(scene, (16, y + 100))
    out.save(EX / "preview_plort.png")


def _checker(w, h, cell):
    chk = Image.new("RGBA", (w, h))
    cd = ImageDraw.Draw(chk)
    for yy in range(0, h, cell):
        for xx in range(0, w, cell):
            c = (70, 70, 76, 255) if ((xx + yy) // cell) % 2 else (96, 96, 102, 255)
            cd.rectangle([xx, yy, xx + cell - 1, yy + cell - 1], fill=c)
    return chk


def preview_textures():
    S = 6
    tex = Image.open(EX / "pink_slime.png").convert("RGBA")
    halo = Image.open(EX / "pink_slime_halo.png").convert("RGBA")
    pad, top = 24, 92
    mapw = 64 * S
    compx = pad + 2 * (mapw + pad)
    W = compx + 3 * (12 * 8 + 14) + pad
    H = top + mapw + 330
    out = Image.new("RGB", (W, H), (44, 42, 52))
    d = ImageDraw.Draw(out)
    label(d, (pad, 14), "Pink Slime 貼圖配置（64×64，6× 放大）", 24)
    label(d, (pad, 48), "pink_slime.png（棋盤格 = 透明）", 17, (200, 196, 210))
    label(d, (pad + mapw + pad, 48), "pink_slime_halo.png（黑 = 不發光）", 17, (200, 196, 210))
    label(d, (compx, 48), "組合後（每個方向從外面看）", 17, (200, 196, 210))
    abbr = {"north": "N", "south": "S", "east": "E", "west": "W", "up": "U", "down": "D"}
    regions = []
    for dd in BA.DIRS:
        regions.append((BA.SHELL_FRAME[dd], 12, (110, 210, 255), abbr[dd] + "框"))
        regions.append((BA.SHELL_FULL[dd], 10, (255, 214, 80), abbr[dd]))
        regions.append((BA.CORE_FRAME[dd], 8, (140, 240, 140), abbr[dd]))
        regions.append((BA.CORE_FULL[dd], 6, (255, 150, 90), ""))
    for k, src in enumerate([tex, halo]):
        ox = pad + k * (mapw + pad)
        base = _checker(mapw, mapw, 2 * S) if k == 0 else Image.new("RGBA", (mapw, mapw), (0, 0, 0, 255))
        base.alpha_composite(src.resize((mapw, mapw), Image.Resampling.NEAREST))
        ld = ImageDraw.Draw(base)
        for (u, v), n, col, name in regions:
            ld.rectangle([u * S, v * S, (u + n) * S - 1, (v + n) * S - 1], outline=col + (255,), width=1)
        for (u, v), n, col, name in regions:
            if name:
                f = font(11)
                tw = ld.textlength(name, font=f)
                ld.rectangle([u * S + 1, v * S + 1, u * S + tw + 4, v * S + 13], fill=(20, 18, 26, 255))
                ld.text((u * S + 3, v * S + 1), name, font=f, fill=col + (255,))
        out.paste(base.convert("RGB"), (ox, top))
        d.rectangle([ox - 1, top - 1, ox + mapw, top + mapw], outline=(160, 156, 170))
    # assembled composites: frame ring + full face, as each direction is seen from outside
    cs = 8
    for i, dd in enumerate(BA.DIRS):
        cx = compx + (i % 3) * (12 * cs + 14)
        cy = top + (i // 3) * (12 * cs + 34)
        comp = Image.new("RGBA", (12, 12), (0, 0, 0, 0))
        fu, fv = BA.SHELL_FRAME[dd]
        comp.alpha_composite(tex.crop((fu, fv, fu + 12, fv + 12)), (0, 0))
        cu, cv = BA.SHELL_FULL[dd]
        comp.alpha_composite(tex.crop((cu, cv, cu + 10, cv + 10)), (1, 1))
        tile = _checker(12 * cs, 12 * cs, cs)
        tile.alpha_composite(comp.resize((12 * cs, 12 * cs), Image.Resampling.NEAREST))
        out.paste(tile.convert("RGB"), (cx, cy + 18))
        name = {"north": "殼 N 正面", "south": "殼 S 背面", "east": "殼 E 東側",
                "west": "殼 W 西側", "up": "殼 U 頂面", "down": "殼 D 底面"}[dd]
        label(d, (cx, cy), name, 13, (215, 211, 225))
    cy = top + 2 * (12 * cs + 34) + 8
    for i, dd in enumerate(BA.DIRS):
        cx = compx + (i % 3) * (12 * cs + 14)
        yy = cy + (i // 3) * (8 * 8 + 30)
        comp = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
        fu, fv = BA.CORE_FRAME[dd]
        comp.alpha_composite(tex.crop((fu, fv, fu + 8, fv + 8)), (0, 0))
        cu, cv = BA.CORE_FULL[dd]
        comp.alpha_composite(tex.crop((cu, cv, cu + 6, cv + 6)), (1, 1))
        tile = _checker(64, 64, 8)
        tile.alpha_composite(comp.resize((64, 64), Image.Resampling.NEAREST))
        out.paste(tile.convert("RGB"), (cx, yy + 18))
        label(d, (cx, yy), "核 " + abbr[dd], 13, (215, 211, 225))
    lines = [
        "每個方向（N 正面／S 背面／E 東／W 西／U 頂／D 底）畫成一張「從外面看」的圖，拆成兩塊放：",
        "　藍「框」12×12：外圈 1 px = 另外兩個盒子露出的倒角條（左右兩欄、上下兩列），中間 10×10 一定要透明",
        "　　（那兩個盒子的這一面大部分埋在別的盒子裡；不透明的話會在半透明外殼裡多一層面）",
        "　黃 10×10：該方向整面的盒子（N/S = C 盒、E/W = A 盒、U/D = B 盒）",
        "　綠 8×8 框 ＋ 橘 6×6：內核，同樣做法。臉不在貼圖裡：由程式即時畫成向量圖形（§2.6、face.py）",
        "光暈貼圖沿用外殼 UV（halo 骨骼 = 外殼三盒 inflate 0.5 = 13×13×13）：框 = 最外 1 px 亮度 60%",
        "　（鄰近倒角處 40%，讓光暈收圓），整面的外圈 1 px = 25%，其餘全黑；內核的區域也是黑的",
        "透明度只用 45／60／75／90／100%：正面中央 45、蓋住內核邊緣的一圈 60、外圈與邊緣光與下緣 75、",
        "　上緣與高光 90；頂面中央 60、外圈 75；底面 90；內核 100",
    ]
    for j, t in enumerate(lines):
        label(d, (pad, top + mapw + 22 + j * 32), t, 15, (215, 211, 225))
    out.save(EX / "preview_textures.png")


if __name__ == "__main__":
    if len(sys.argv) > 1:
        EX = Path(sys.argv[1])
        BM.EX = EX
    which = sys.argv[2:] or ["slime", "plort", "textures"]
    if "slime" in which:
        preview_slime()
    if "plort" in which:
        preview_plort()
    if "textures" in which:
        preview_textures()
    print("ok")
