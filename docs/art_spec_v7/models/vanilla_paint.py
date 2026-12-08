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

    def ramp(self):
        return sb.hue_ramp(rgb(self.base), 5, self.value_step)


MATS = {
    # Prisma／Grey Labyrinth
    'stone': Mat('#8f8aa8', 0.09),
    'dark': Mat('#4a4562', 0.08),
    'brass': Mat('#c3902f', 0.12, up=0.15, down=0.15),
    'glow': Mat('#62dcef', 0.07, rim=False, up=0.3, down=0.0, ground=False, extra=['#c8fbff']),
    'mirror': Mat('#a9e6f0', 0.06, rim=False, up=0.0, down=0.0, ground=False, extra=['#effdff']),
    'ball': Mat('#cfa23a', 0.11, rim=False),
    'door': Mat('#5a4f74', 0.08),
    'core': Mat('#4b2a72', 0.09, rim=False, extra=['#b07cf0']),
    'pipe': Mat('#3b4552', 0.08, rim=False),
    # 資源點
    'rock': Mat('#847a6b', 0.09, extra=['#463b33']),
    'moss': Mat('#748f45', 0.08, rim=False, ground=False),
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
        cv.paint_ramp(mat.ramp(), where=m, steps=steps)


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
