"""原版式著色（工法 H 的上色步驟；依據 docs/art_spec_v7/audit/vanilla_3d_painting.md）。

- 每種材質一條 5 階色階（tools/ssbrush_baker.hue_ramp：亮部往暖、暗部往冷），每格都是色階裡的某一階。
- 不畫上亮下暗的漸層（遊戲會依面向打光）；只用 ±1 階的 2 px 像素簇做質感。
- 箱形零件畫 1 px 邊框：側面頂列 +1、底列 −1，頂面外圈 +1；細零件不畫。
- 大件物體貼地的最下 1 列暗一階（接地陰影）。
- 筆刷（反光、裂縫、苔）刷完吸回色盤，最後左右共用顏色（使用者 2026-12-09）。
同一種材質（黃銅、Labyrinth 石）在每個模型上用同一條色階，像原版鐵砧、講台直接沿用方塊貼圖的質感。
"""
from __future__ import annotations

import sys
from dataclasses import dataclass, field
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path('tools')))
import ssbrush_baker as sb  # noqa: E402


def rgb(hx):
    hx = hx.lstrip('#')
    return np.array([int(hx[i:i + 2], 16) / 255 for i in (0, 2, 4)])


@dataclass
class Mat:
    base: str                      # 中間那一階
    value_step: float = 0.10       # 每階明度差
    rim: bool = True               # 箱形零件畫邊框
    up: float = 0.22               # 亮一階的簇的比例
    down: float = 0.22             # 暗一階的簇的比例
    ground: bool = True            # 貼地最下一列暗一階
    extra: list = field(default_factory=list)   # 額外允許的顏色（筆刷重點：反光白、裂縫暗色）
    n: int = 5                     # 色階數；要做立體漸層的材質（球、圓管、弧形金屬）用 7

    def ramp(self):
        return sb.hue_ramp(rgb(self.base), self.n, self.value_step)


MATS = {
    # Prisma／Grey Labyrinth
    'stone': Mat('#8f8aa8', 0.09),
    'dark': Mat('#4a4562', 0.08),
    'brass': Mat('#c3902f', 0.085, up=0.12, down=0.12, n=7),   # 7 階：弧形金屬要做立體漸層（form_steps）
    'bezel': Mat('#c3902f', 0.085, rim=False, up=0.0, down=0.0, ground=False, n=7),   # 鏡框（包住鏡面的一圈）
    'glow': Mat('#62dcef', 0.07, rim=False, up=0.3, down=0.0, ground=False, extra=['#c8fbff']),
    'mirror': Mat('#a9e6f0', 0.06, rim=False, up=0.0, down=0.0, ground=False, extra=['#effdff']),
    'ball': Mat('#cfa23a', 0.11, rim=False),
    'door': Mat('#5a4f74', 0.08),
    'core': Mat('#4b2a72', 0.09, rim=False, extra=['#b07cf0']),
    'pipe': Mat('#3b4552', 0.06, rim=False, up=0.12, down=0.12, n=7),   # 圓管：form_steps 做圓柱明暗
    # 資源點
    'rock': Mat('#847a6b', 0.09, extra=['#463b33']),
    'moss': Mat('#748f45', 0.08, rim=False, ground=False),
    'mossrock': Mat('#878363', 0.08, rim=False, ground=False, up=0.1, down=0.1),   # 苔和石頭之間的過渡
    'wood': Mat('#5f4330', 0.09),
    'hive': Mat('#a68052', 0.10, rim=False, ground=False),
}


def keymap_from_faces(cv: sb.ScreenSpaceCanvas, face_key) -> np.ndarray:
    """face_key(rect) → 材質名；回傳每個 texel 的材質名陣列。"""
    keys = np.array([face_key(r) for r in cv.rects], dtype=object)
    return np.where(cv.face_id >= 0, keys[np.maximum(cv.face_id, 0)], '')


def ground_steps(cv, y0: float = 0.0) -> np.ndarray:
    side = np.abs(cv.nrm[..., 1]) < 0.5
    return np.where(cv.mask & side & (cv.pos[..., 1] < y0 + 1.0), -1, 0)


def paint(cv: sb.ScreenSpaceCanvas, keymap, seed: int, mats=None, extra_steps=None, ground_y=0.0):
    """依材質上色。extra_steps：{材質: 額外階數陣列}（花紋、條紋）。"""
    mats = mats or MATS
    rims = cv.rim_steps()
    gnd = ground_steps(cv, ground_y)
    for i, (k, mat) in enumerate(mats.items()):
        m = cv.mask & (keymap == k)
        if not m.any():
            continue
        steps = cv.cluster_steps(2.0, mat.up, mat.down, seed + 17 * i)
        if mat.rim:
            steps = steps + rims
        if mat.ground:
            steps = steps + gnd
        if extra_steps and k in extra_steps:
            steps = steps + extra_steps[k]
        cv.paint_ramp(mat.ramp(), where=m, base=mat.n // 2, steps=steps)


# ------------------------------------------------------------------ 立體漸層（使用者 2026-12-09：「No gradients 這件事我覺得可以視情況調整」）
# 原版靠遊戲打光，但我們的球、圓管、弧形金屬只有幾個平面，一面一個顏色看起來太平。這些部位改用「假法線」算明暗：
# 把 texel 當成在球面／圓柱面上，跟光的方向做 lambert，再換成整數階數（仍然是色階裡的顏色，不是任意漸層）。
LIGHT = np.array([-0.35, 1.0, -0.55]) / np.linalg.norm([-0.35, 1.0, -0.55])   # 上方偏西北（正面＝北）


def form_steps(cv: sb.ScreenSpaceCanvas, pseudo_n: np.ndarray, levels: int = 2, face_weight: float = 0.3,
               light=LIGHT) -> np.ndarray:
    """假法線 → −levels…+levels 的階數。face_weight：真正面向占多少（0＝全靠假法線）。"""
    n = pseudo_n / np.maximum(np.linalg.norm(pseudo_n, axis=-1, keepdims=True), 1e-6)
    n = (1 - face_weight) * n + face_weight * cv.nrm
    n = n / np.maximum(np.linalg.norm(n, axis=-1, keepdims=True), 1e-6)
    lam = n @ np.asarray(light, dtype=float)
    return np.clip(np.round(lam * levels), -levels, levels).astype(np.int32)


def sphere_normals(cv, center) -> np.ndarray:
    return cv.pos - np.asarray(center, dtype=float)


def axis_normals(cv: sb.ScreenSpaceCanvas) -> np.ndarray:
    """每個元素當成沿最長軸的圓柱（三邊差不多長就當成球）：假法線＝texel 到元素中心線的方向。"""
    out = np.zeros(cv.pos.shape)
    for rid, r in enumerate(cv.rects):
        c = r.cube
        m = cv.face_id == rid
        size = c.to - c.frm
        center = c.rot @ ((c.frm + c.to) / 2 - c.origin) + c.origin
        d = cv.pos[m] - center
        if size.max() > 1.3 * np.sort(size)[1]:
            ax = c.rot @ np.eye(3)[int(np.argmax(size))]
            d = d - np.outer(d @ ax, ax)
        out[m] = d
    return out


def finish(cv: sb.ScreenSpaceCanvas, keymap, seed: int, mats=None):
    """筆刷之後：每種材質吸回自己的色階（＋重點色），再左右共用顏色。"""
    mats = mats or MATS
    for k, mat in mats.items():
        m = cv.mask & (keymap == k)
        if m.any():
            cv.snap_to_palette(list(mat.ramp()) + [rgb(e) for e in mat.extra], where=m)
    cv.share_horizontal(seed=seed)


def color_count(cv, keymap) -> dict:
    out = {}
    for k in set(keymap[cv.mask]):
        px = cv.rgba[cv.mask & (keymap == k), :3]
        out[k] = len({tuple(np.round(p * 255).astype(int)) for p in px})
    return out
