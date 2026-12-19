"""Boom 史萊姆身體：用 Screen Space Brush（工法 H）畫裂紋（使用者：「Boom的外觀要用Space Brush去畫」）。

材質卡（Step 0）
1. 是什麼：Boom Slime 身體，Ember Valley 的爆炸史萊姆；紅色果凍表面布滿發亮的黃色裂紋（體內快爆的火光透出來）。
2. 特性：裂紋是硬邊亮黃細線（使用者：不要漸變），線旁一圈窄橘邊；底色平滑紅，下暗上亮（只做很淡的漸層，打光交給遊戲）。
3. 現實參照：熔岩冷卻殼（pahoehoe）的龜裂——連續彎折、會分岔的細縫，縫裡透出亮黃熔岩，縫邊一圈橘紅。
4. 原版參照：entity/magmacube 的亮縫配色（暗紅底＋亮黃橘縫），只借配色；形狀改成連續的熔岩龜裂而不是方格條紋。
   史萊姆身體是平滑果凍材質，不受 16 texel／格限制（工法 G 第 7 點），所以用 256×256（每格 4 texel）讓裂紋是平滑曲線。

做法（工法 H）：每個 256 貼圖像素先換回身體表面的 3D 位置與法線（slime_body_preview 的網格、四邊形內雙線性內插），
再從身體周圍 8 個方向＋正上方的虛擬相機，在螢幕平面上用 ssbrush_baker 的 screen_space_brush 一筆一筆刷裂紋：
只塗面向相機的面（背向剔除），所以跨面、跨轉角是同一道連續的筆觸。臉（眼睛、嘴）周圍留空。
SlimeBodyMesh 的 UV 是除以 64 的正規化座標，256×256 對位不變。
Run: python -I paint_boom_ssbrush.py <原 64×64 boom_slime.png（取核心區）> <out 256×256.png> [preview.png]
"""
import math
import random
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(HERE.parents[2] / "tools"))
import slime_body_preview as sb   # noqa: E402
import ssbrush_baker as ss        # noqa: E402

K = 4                      # 每個 64 texel 拆 4×4
N = 64 * K
RED_LO = np.array([200, 26, 44]) / 255.0     # 底緣 SR2 暗紅
RED_HI = np.array([242, 42, 56]) / 255.0     # SR2 Boom 紅 (232,40,48) 稍亮
EMBER = (241, 77, 49)
CRACK = (248, 216, 80)     # SR2 裂紋黃
A_BODY, A_CRACK = 210, 235
CENTER = (0.0, 5.5, 0.0)


class BodyCanvas(ss.ScreenSpaceCanvas):
    """史萊姆身體版的 ScreenSpaceCanvas：texel → 外殼表面位置／法線（不是方塊元素）。身體是凸的，只需背向剔除。"""

    def __init__(self):
        self.w = self.h = N
        self.rgba = np.zeros((N, N, 4), np.float32)
        self.pos = np.zeros((N, N, 3))
        self.nrm = np.zeros((N, N, 3))
        self.mask = np.zeros((N, N), bool)
        pos, quads, uvs, _ = sb.SHELL
        nrm = sb.SHELL_N
        for qi, q in enumerate(quads):
            uv = uvs[qi]
            u0, u1, v0, v1 = uv[:, 0].min(), uv[:, 0].max(), uv[:, 1].min(), uv[:, 1].max()
            if u1 - u0 < 1e-6:          # 倒角角落：單一 texel
                continue
            P, Nn = pos[q], nrm[q]      # 順序 (i,j) (i,j+1) (i+1,j+1) (i+1,j)；u 跟 i、v 跟 j
            for x in range(int(round(u0 * K)), int(round(u1 * K))):
                for y in range(int(round(v0 * K)), int(round(v1 * K))):
                    s = ((x + 0.5) / K - u0) / (u1 - u0)
                    t = ((y + 0.5) / K - v0) / (v1 - v0)
                    w = np.array([(1 - s) * (1 - t), (1 - s) * t, s * t, s * (1 - t)])
                    p = w @ P
                    n = w @ Nn
                    self.pos[y, x] = p
                    self.nrm[y, x] = n / max(1e-9, np.linalg.norm(n))
                    self.mask[y, x] = True

    def _visible_from(self, to_eye, where=None):
        fwd, _, _ = ss.camera_basis(to_eye)
        m = self.mask if where is None else (self.mask & where)
        m = m & ((self.nrm @ fwd) > 0.05)
        return np.nonzero(m)


def to_eye(yaw_deg, pitch_deg):
    y, p = math.radians(yaw_deg), math.radians(pitch_deg)
    return (math.sin(y) * math.cos(p), math.sin(p), -math.cos(y) * math.cos(p))   # yaw 0 = 正面（臉在 -z）


def crack_paths(rng, n):
    """螢幕平面上的熔岩裂紋：彎折的折線，中途可能分岔。座標是模型單位（身體半徑約 6）。"""
    paths = []
    for _ in range(n):
        r, a = 0.5 + 3.8 * rng.random(), rng.random() * math.tau
        p = np.array([r * math.cos(a), r * math.sin(a) - 1.2])   # 往下偏，下半身也有裂紋
        ang = rng.random() * math.tau
        pts = [p.copy()]
        for _ in range(rng.randint(4, 6)):
            ang += rng.uniform(-0.75, 0.75)
            p = p + (1.1 + 1.1 * rng.random()) * np.array([math.cos(ang), math.sin(ang)])
            pts.append(p.copy())
        paths.append(pts)
        if rng.random() < 0.45:          # 分岔
            k = rng.randint(1, len(pts) - 2)
            q, b = pts[k].copy(), ang + rng.choice((-1, 1)) * rng.uniform(0.7, 1.3)
            br = [q.copy()]
            for _ in range(rng.randint(2, 3)):
                b += rng.uniform(-0.6, 0.6)
                q = q + (0.9 + 0.8 * rng.random()) * np.array([math.cos(b), math.sin(b)])
                br.append(q.copy())
            paths.append(br)
    return paths


def paint(src, dst, preview=None):
    rng = random.Random(1907)
    cv = BodyCanvas()
    m = cv.mask
    t = np.clip(cv.pos[..., 1] / 12.0, 0, 1)[..., None]
    base = RED_LO * (1 - t) + RED_HI * t
    # 臉（眼睛 y≈6.8、嘴 y≈5，貼在 z=-6）周圍不刷裂紋
    face = (cv.pos[..., 2] < -2.5) & (np.abs(cv.pos[..., 0]) < 3.4) & (cv.pos[..., 1] > 3.6) & (cv.pos[..., 1] < 8.8)

    ember = BodyCanvas.__new__(BodyCanvas); ember.__dict__.update(cv.__dict__); ember.rgba = np.zeros_like(cv.rgba)
    crack = BodyCanvas.__new__(BodyCanvas); crack.__dict__.update(cv.__dict__); crack.rgba = np.zeros_like(cv.rgba)
    views = [(yaw, 18) for yaw in range(0, 360, 45)] + [(20, 80)]
    for yaw, pitch in views:
        eye = to_eye(yaw, pitch)
        fwd, _, _ = ss.camera_basis(eye)
        facing = (cv.nrm @ fwd) > 0.42            # 只刷正對相機的那一面，斜面不會被拉長
        for pts in crack_paths(rng, 1 if pitch < 60 else 2):
            for a, b in zip(pts[:-1], pts[1:]):
                ember.screen_space_brush(eye, CENTER, a, b, 0.46, (1, 1, 1), 1.0, 0.92, facing & ~face)
                crack.screen_space_brush(eye, CENTER, a, b, 0.24, (1, 1, 1), 1.0, 0.92, facing & ~face)
    em = ember.rgba[..., 3] > 0.5                 # 硬邊（使用者：不要漸變）
    cr = crack.rgba[..., 3] > 0.5

    old = np.asarray(Image.open(src).convert("RGBA").resize((N, N), Image.NEAREST)).copy()
    out = old.copy()
    out[m, :3] = (base[m] * 255).astype(np.uint8)
    out[m, 3] = A_BODY
    out[m & em] = (*EMBER, A_BODY)
    out[m & cr] = (*CRACK, A_CRACK)
    # 每個外殼 FRAME 區沒被網格用到的內部（12×12 的中間）也填身體紅，免得 mipmap 滲色
    Image.fromarray(out, "RGBA").save(dst)
    print("crack texels", int((m & cr).sum()), "ember", int((m & em & ~cr).sum()))

    if preview:
        def up(tris):
            return [(p, n, uv * K) for p, n, uv in tris]
        sb.TRIS_SHELL, sb.TRIS_CORE = up(sb.TRIS_SHELL), up(sb.TRIS_CORE)
        img = Image.open(dst)
        shots = [sb.render(img, yaw, pitch, px=300) for yaw, pitch in ((0, 10), (40, 18), (90, 8), (180, 10), (20, 62))]
        sheet = Image.new("RGB", (300 * len(shots), 300))
        for i, s in enumerate(shots):
            sheet.paste(s, (300 * i, 0))
        sheet.save(preview)


if __name__ == "__main__":
    paint(sys.argv[1], sys.argv[2], sys.argv[3] if len(sys.argv) > 3 else None)
