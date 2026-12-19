"""Lucky 史萊姆身體：用 Screen Space Brush（工法 H）畫灰條紋（使用者：「Lucky 條紋也用 Space Brush 畫」）。

材質卡（Step 0）
1. 是什麼：Lucky Slime 身體，招財貓樣子的淡灰史萊姆；SR2 圖示額頭三條、兩頰各兩條、背上幾條深一點的灰虎斑條紋。
2. 特性：短毛貓的虎斑——條紋是柔順的長條、末端收尖並淡出，邊緣柔和地融進底色（使用者：blend into it）；底色淡灰、下方略暗（打光交給遊戲，只做很淡的漸層）。
3. 現實參照：灰色虎斑貓（silver tabby）額頭的「M」字三條紋、臉頰往後的兩條頰紋、背上的直條紋。
4. 原版參照：entity/cat/tabby.png、british_shorthair.png 的條紋分布（額頭三條、頰紋）；只借位置和比例，筆觸改成平滑曲線。
   史萊姆身體是平滑果凍材質，不受 16 texel／格限制，用 256×256（每格 4 texel），條紋是平滑曲線而不是方塊條。

做法同 paint_boom_ssbrush.py：每個 256 像素換回身體表面位置／法線，條紋用「身體上的方位角、仰角」定兩端，
從正對那段條紋的虛擬相機在螢幕平面上刷（背向剔除），跨面、跨轉角連續。
Run: python -I paint_lucky_ssbrush.py <原 64×64 lucky_slime.png（取核心區）> <out 256×256.png> [preview.png]
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import paint_boom_ssbrush as pb   # noqa: E402  （BodyCanvas、ss、sb）

ss, sb, N, K = pb.ss, pb.sb, pb.N, pb.K
GREY_LO = np.array([210, 214, 224]) / 255.0   # 使用者「又 white 又亮」：SR2 實機近白、陰影微藍
GREY_HI = np.array([240, 242, 246]) / 255.0
STRIPE = np.array([194, 198, 210]) / 255.0  # SR2 實機條紋很淡   # 中灰略帶藍（使用者「條紋要再調整 blend into it」：比身體暗約 45，邊緣柔和融進身體）
C = np.array([0.0, 6.0, 0.0])
R = 6.0

# (方位角起, 仰角起, 方位角止, 仰角止, 半寬)；方位角 0＝正面（臉在 -z），正值往身體左側（+x）
STROKES = [
    (0, 24, 0, 56, 0.50),          # 額頭中間一條（最長）；眼睛在仰角約 8°
    (-19, 28, -20, 52, 0.44),      # 額頭兩側，和中間平行
    (19, 28, 20, 52, 0.44),
    (50, 1, 76, 5, 0.42),          # 左頰兩條，往後略往上
    (52, -11, 76, -8, 0.40),
    (-50, 1, -76, 5, 0.42),        # 右頰
    (-52, -11, -76, -8, 0.40),
    (180, 18, 180, 60, 0.48),      # 背上三條，平行
    (160, 22, 160, 56, 0.42),
    (200, 22, 200, 56, 0.42),
]


def pt(az, el):
    a, e = math.radians(az), math.radians(el)
    return C + R * np.array([math.sin(a) * math.cos(e), math.sin(e), -math.cos(a) * math.cos(e)])


def paint(src, dst, preview=None):
    cv = pb.BodyCanvas()
    m = cv.mask
    t = np.clip(cv.pos[..., 1] / 12.0, 0, 1)[..., None]
    base = GREY_LO * (1 - t) + GREY_HI * t
    st = pb.BodyCanvas.__new__(pb.BodyCanvas); st.__dict__.update(cv.__dict__); st.rgba = np.zeros_like(cv.rgba)
    for az0, el0, az1, el1, w in STROKES:
        p0, p1 = pt(az0, el0), pt(az1, el1)
        mid = (p0 + p1) / 2
        eye = (mid - C) / np.linalg.norm(mid - C)
        _, right, up = ss.camera_basis(eye)
        s0 = np.array([(p0 - C) @ right, (p0 - C) @ up])
        s1 = np.array([(p1 - C) @ right, (p1 - C) @ up])
        # 末端收尖：沿筆畫分 6 段，兩端半寬變小
        for i in range(6):
            a, b = i / 6, (i + 1) / 6
            taper = math.sin(math.pi * (a + b) / 2) ** 0.5
            st.screen_space_brush(eye, C, s0 + (s1 - s0) * a, s0 + (s1 - s0) * b, 1.3 * w * (0.45 + 0.55 * taper),
                                  (1, 1, 1), 0.85 * (0.55 + 0.45 * taper), 0.35, (cv.nrm @ eye) > 0.15)
    sa = st.rgba[..., 3:4]          # 柔邊：筆刷透明度直接當混色比例
    old = np.asarray(Image.open(src).convert("RGBA").resize((N, N), Image.NEAREST)).copy()
    out = old.copy()
    out[m, :3] = (base[m] * 255).astype(np.uint8)
    out[m, 3] = 255
    col = base * (1 - sa) + STRIPE * sa
    out[m, :3] = (col[m] * 255).astype(np.uint8)
    Image.fromarray(out, "RGBA").save(dst)
    print("stripe texels", int((m & (sa[..., 0] > 0.3)).sum()))
    if preview:
        sb.TRIS_SHELL = [(p, n, uv * K) for p, n, uv in sb.TRIS_SHELL]
        sb.TRIS_CORE = [(p, n, uv * K) for p, n, uv in sb.TRIS_CORE]
        img = Image.open(dst)
        shots = [sb.render(img, yaw, pitch, px=300) for yaw, pitch in ((0, 10), (40, 18), (90, 8), (180, 10), (20, 62))]
        sheet = Image.new("RGB", (300 * len(shots), 300))
        for i, s in enumerate(shots):
            sheet.paste(s, (300 * i, 0))
        sheet.save(preview)


if __name__ == "__main__":
    paint(sys.argv[1], sys.argv[2], sys.argv[3] if len(sys.argv) > 3 else None)
