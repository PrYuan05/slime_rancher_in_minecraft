#!/usr/bin/env python3
"""灰色迷宮的剖半圓管（labyrinth_pipe_trough），2026-12-14。

使用者：熔岩管、水閘口、雕像嘴巴的階梯，兩側的擋邊改成「一條圓弧水管」——流體在剖開的圓管裡流，
左右是圓弧管壁（不是完整方塊），只從前端流出。

材質設定卡（Material Brief）
1 是什麼：古文明輸水管的下半截（上半剖開），接在大水管（labyrinth_pipe）的管口前，托住流出的熔岩或水。
2 特性：和 labyrinth_pipe 同一種上過漆的深靛灰金屬，半啞光，圓柱明暗；剖開的上緣是切面，亮一階；
  朝管心的內壁背光，暗一階。
3 現實參照：維多利亞時代鑄鐵水槽、剖半的鑄鐵排水管（half-round cast iron gutter）。
4 原版：沿用 labyrinth_pipe 的色盤（build_l3_models.MATS['pipe']），block/iron_block 的窄明度。

幾何（16 texel／格，ppm=1，整數像素）：截面沿 x–y，沿 z 擠出（管線沿 z）。標準方向：管心在 +x（east），
blockstate 依 FACING 轉 y。圓心在流體那一列的頂面、管槽中線上；內半徑剛好包住流體方塊的下角，外半徑多 4 px。
- 寬管（2 格寬的管槽：熔岩管、水閘口）：內 23、外 27 px。
  side：流體旁那格（圓心 (32,16)）；corner：side 下面那格（圓心 (32,32)）；bottom：流體下面那格（圓心 (16,32)，左右各一塊）。
- 窄管（1 格寬：雕像的階梯）：內 18.5、外 22.5 px。
  narrow_side（圓心 (24,16)）、narrow_corner（圓心 (24,32)）、narrow_bottom（圓心 (8,32)，左右對稱）。
體素（texel 中心）距圓心在 [內, 外] 之間就是實心；java 端 LabyrinthPipeTroughBlock.solid 用同一條公式算碰撞箱。

輸出：models/block/labyrinth_pipe_trough_<part>.json 與 textures/block/labyrinth_pipe_trough_<part>.png。
用法（worktree 根目錄）：python -I docs/art_spec_v7/labyrinth_l3/build_pipe_trough.py [--dry-run]
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_l3_models as l3  # noqa: E402

vp = l3.vp

# part -> (centre x, centre y, inner r, outer r); must match LabyrinthPipeTroughBlock.Part
PARTS = {
    'side': (32, 16, 23.0, 27.0),
    'corner': (32, 32, 23.0, 27.0),
    'bottom': (16, 32, 23.0, 27.0),
    'narrow_side': (24, 16, 18.5, 22.5),
    'narrow_corner': (24, 32, 18.5, 22.5),
    'narrow_bottom': (8, 32, 18.5, 22.5),
}


def mask(part):
    cx, cy, ri, ro = PARTS[part]
    c = np.arange(16) + 0.5
    X, Y = np.meshgrid(c, c, indexing='ij')
    d = np.hypot(X - cx, Y - cy)
    return (d >= ri) & (d <= ro)


def rects(m):
    """2D greedy: 1 px rows (along x) merged downward when equal."""
    vis = np.zeros_like(m)
    out = []
    for y in range(16):
        x = 0
        while x < 16:
            if not m[x, y] or vis[x, y]:
                x += 1
                continue
            x1 = x
            while x1 + 1 < 16 and m[x1 + 1, y] and not vis[x1 + 1, y]:
                x1 += 1
            y1 = y
            while y1 + 1 < 16 and m[x:x1 + 1, y1 + 1].all() and not vis[x:x1 + 1, y1 + 1].any() \
                    and (x == 0 or not m[x - 1, y1 + 1]) and (x1 == 15 or not m[x1 + 1, y1 + 1]):
                y1 += 1
            vis[x:x1 + 1, y:y1 + 1] = True
            out.append((x, y, x1 + 1, y1 + 1))
            x = x1 + 1
    return out


def elements(part):
    m = mask(part)
    els = []
    for x0, y0, x1, y1 in rects(m):
        faces = ['north', 'south']
        if x0 == 0 or not m[x0 - 1, y0:y1].all():
            faces.append('west')
        if x1 == 16 or not m[x1, y0:y1].all():
            faces.append('east')
        if y0 == 0 or not m[x0:x1, y0 - 1].all():
            faces.append('down')
        if y1 == 16 or not m[x0:x1, y1].all():
            faces.append('up')
        els.append(((x0, y0, 0, x1, y1, 16), 'pipe', faces))
    return els


def design(part):
    cx, cy, ri, ro = PARTS[part]

    def run(cv, keymap):
        p, n = cv.pos, cv.nrm
        x, y = p[..., 0], p[..., 1]
        steps = np.zeros(keymap.shape, np.int32)
        body = cv.mask & (keymap == 'pipe')
        out_dir = np.stack([x - cx, y - cy, np.zeros_like(x)], -1)
        endf = np.abs(n[..., 2]) > 0.5
        side = body & ~endf
        r = np.hypot(x - cx, y - cy)
        inner = side & ((n[..., 0] * (x - cx) + n[..., 1] * (y - cy)) < -0.1) & (r < (ri + ro) / 2)
        outer = side & ~inner
        # the outer wall as a cylinder lit from above; the inner wall faces the pipe's centre and sits in its shade
        steps[outer] += vp.form_steps(cv, out_dir, levels=2, face_weight=0.25)[outer]
        steps[inner] += vp.form_steps(cv, -out_dir, levels=1, face_weight=0.25)[inner] - 1
        # the cut rim (top faces of the side pieces, at the pipe's centre height) a step lighter
        rim = side & (n[..., 1] > 0.5) & (np.abs(y - cy) < 0.6)
        steps[rim] = 1
        # the pipe's open end shows its wall's section: lighter toward the outside
        steps[body & endf] += np.where(r[body & endf] > (ri + ro) / 2, 0, -1)
        # a faint seam halfway along each block (rolled plates), like labyrinth_pipe
        seam = side & (np.abs(p[..., 2] - 8) < 0.5) & (l3._hash3(np.floor(p).astype(np.int64), 5) < 0.7)
        steps[seam] -= 1
        return keymap, {'pipe': steps}
    return run


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    for i, part in enumerate(PARTS):
        name = f'labyrinth_pipe_trough_{part}'
        cx, cy = PARTS[part][:2]
        model, img = l3.bake(name, elements(part), design(part), 731 + i, preview_center=(8, 8, 8), span=20)
        l3.write(l3.RES / f'models/block/{name}.json', model)
        l3.write(l3.RES / f'textures/block/{name}.png', img)


if __name__ == '__main__':
    main()
