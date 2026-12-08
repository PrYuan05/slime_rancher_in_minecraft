#!/usr/bin/env python3
"""
Minecraft 3D 模型「零重疊 UV 打包 + 程式版 Screen Space Brush」烘焙引擎（mcslime）。

流程（工法 H，見 .claude/skills/minecraft-texture-crafter/SKILL.md）：
  1. 白模：模型 JSON 只需要 elements 的 from / to / rotation（可有可無 faces）。
  2. pack_unique_uvs：剔除被貼死的內部面、去掉零面積面，每個可見面一塊獨立 UV，1 px 間距，
     owner 陣列斷言零重疊。
  3. ScreenSpaceCanvas：每個 texel 中心反算成世界座標與法向量；用世界座標連續著色
     （漸層、雜訊、逐元素底色），再用虛擬相機 screen_space_brush / project_image 刷局部花紋
     （背向剔除 + Ray-OBB 遮蔽，不會穿透到背面或被擋住的元素）。
  4. save_png（含 1 px edge bleed）＋ write_uvs_back_to_model（保留 cullface / tintindex 等欄位）。
  5. render_preview：前／後／左／右／頂／45° 等角 6 視角（含 Minecraft 面向打光）＋ 標籤 UV 展開圖。

座標慣例：模型單位 0..16 = 1 格；ppm = 每模型單位幾個 texel（1 = 原版 16 texel／格，2 = 32 texel／格）。
六面 UV 軸向（u 左→右、v 上→下），和原版預設 UV 一致：
  north (-Z): (x1-u·dx, y1-v·dy, z0)   south (+Z): (x0+u·dx, y1-v·dy, z1)
  east  (+X): (x1, y1-v·dy, z1-u·dz)   west  (-X): (x0, y1-v·dy, z0+u·dz)
  up    (+Y): (x0+u·dx, y1, z0+v·dz)   down  (-Y): (x0+u·dx, y0, z1-v·dz)

依賴：numpy、pillow。執行時用 `python -I`。

CLI（快速試用）：
  python -I tools/ssbrush_baker.py demo <白模.json> --out <資料夾> [--ppm 1] [--name foo]
    → 打包 UV、上高度漸層底色、寫出 <name>.json、<name>.png、<name>_preview.png
"""
from __future__ import annotations

import argparse
import copy
import json
import math
from dataclasses import dataclass, field
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

FACES = ("north", "south", "east", "west", "up", "down")
FACE_NORMALS = {
    "north": (0.0, 0.0, -1.0), "south": (0.0, 0.0, 1.0),
    "east": (1.0, 0.0, 0.0), "west": (-1.0, 0.0, 0.0),
    "up": (0.0, 1.0, 0.0), "down": (0.0, -1.0, 0.0),
}
OPPOSITE = {"north": "south", "south": "north", "east": "west", "west": "east", "up": "down", "down": "up"}
EPS = 1e-4


# --------------------------------------------------------------------------- geometry

def rot_matrix(axis: str, angle_deg: float) -> np.ndarray:
    """右手法則逆時針（和 Minecraft 模型 rotation 一致）。"""
    rad = math.radians(angle_deg)
    c, s = math.cos(rad), math.sin(rad)
    if axis == "x":
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]], dtype=np.float64)
    if axis == "y":
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]], dtype=np.float64)
    if axis == "z":
        return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]], dtype=np.float64)
    raise ValueError(f"unknown rotation axis {axis!r}")


@dataclass
class Cube:
    idx: int
    frm: np.ndarray
    to: np.ndarray
    origin: np.ndarray
    rot: np.ndarray                 # 3x3 旋轉（局部 -> 世界，不含縮放）
    inv_rot: np.ndarray             # rot 的轉置
    scale: np.ndarray               # rescale 的逐軸縮放（局部座標、旋轉前套用；沒開 rescale 時 1,1,1）
    rotated: bool
    faces: list[str] = field(default_factory=list)
    skipped: list[str] = field(default_factory=list)   # 保留原 UV／貼圖、不打包的面（例：動畫貼圖）

    # Minecraft 26.3 CuboidRotation：transform = R · S，頂點 = transform · (p − origin) + origin
    def to_world(self, p_local: np.ndarray) -> np.ndarray:
        """p_local: (..., 3)。"""
        return ((p_local - self.origin) * self.scale) @ self.rot.T + self.origin

    def to_local(self, p_world: np.ndarray) -> np.ndarray:
        return ((p_world - self.origin) @ self.rot) / self.scale + self.origin

    def dir_to_local(self, d_world: np.ndarray) -> np.ndarray:
        return (d_world @ self.rot) / self.scale

    def normal_to_world(self, n_local) -> np.ndarray:
        n = (np.asarray(n_local, dtype=np.float64) / self.scale) @ self.rot.T
        return n / np.linalg.norm(n)


@dataclass
class FaceRect:
    cube: Cube
    face: str
    px: int
    py: int
    pw: int
    ph: int


def face_size(cube: Cube, face: str) -> tuple[float, float]:
    dx, dy, dz = cube.to - cube.frm
    if face in ("north", "south"):
        return dx, dy
    if face in ("east", "west"):
        return dz, dy
    return dx, dz


def uv_to_local_3d(cube: Cube, face: str, u: np.ndarray, v: np.ndarray) -> np.ndarray:
    """u, v 是 0..1 的陣列（同形狀）；回傳 (..., 3) 的局部座標。"""
    x0, y0, z0 = cube.frm
    x1, y1, z1 = cube.to
    dx, dy, dz = x1 - x0, y1 - y0, z1 - z0
    one = np.ones_like(u)
    if face == "north":
        return np.stack([x1 - u * dx, y1 - v * dy, z0 * one], -1)
    if face == "south":
        return np.stack([x0 + u * dx, y1 - v * dy, z1 * one], -1)
    if face == "east":
        return np.stack([x1 * one, y1 - v * dy, z1 - u * dz], -1)
    if face == "west":
        return np.stack([x0 * one, y1 - v * dy, z0 + u * dz], -1)
    if face == "up":
        return np.stack([x0 + u * dx, y1 * one, z0 + v * dz], -1)
    if face == "down":
        return np.stack([x0 + u * dx, y0 * one, z1 - v * dz], -1)
    raise ValueError(f"unknown face {face!r}")


def rotation_of(rc: dict | None) -> np.ndarray:
    """Minecraft 26.3 兩種寫法：{"axis","angle"} 單軸，或 {"x","y","z"} 三軸（rotationZYX：先 X、再 Y、最後 Z）。"""
    if not rc:
        return np.eye(3)
    if "axis" in rc or "angle" in rc:
        return rot_matrix(rc["axis"], float(rc.get("angle", 0)))
    x, y, z = (float(rc.get(k, 0)) for k in ("x", "y", "z"))
    return rot_matrix("z", z) @ rot_matrix("y", y) @ rot_matrix("x", x)


def rescale_of(rm: np.ndarray) -> np.ndarray:
    """26.3 的 rescale：每個局部軸乘 1 / max(|R·軸| 的分量)。單軸 22.5° 時就是垂直兩軸 × 1/cos。"""
    return 1.0 / np.abs(rm).max(axis=0)


def parse_mc_model(model_json: dict, skip_textures: set[str] = frozenset()) -> list[Cube]:
    """skip_textures：face 的 "texture"（例 "#anim"）在這個集合裡的面保留原樣、不打包。
    動畫貼圖（.mcmeta）、BER 共用零件貼圖這類不能換成單張圖集的面用它排除。"""
    cubes: list[Cube] = []
    for i, el in enumerate(model_json.get("elements", [])):
        frm = np.array(el["from"], dtype=np.float64)
        to = np.array(el["to"], dtype=np.float64)
        rc = el.get("rotation")
        rm = rotation_of(rc)
        rotated = not np.allclose(rm, np.eye(3))
        origin = np.array(rc.get("origin", [8, 8, 8]), dtype=np.float64) if rc else np.array([8.0, 8.0, 8.0])
        scale = rescale_of(rm) if (rc and rc.get("rescale") and rotated) else np.ones(3)
        el_faces = el.get("faces", {})
        faces = [f for f in FACES if f in el_faces] or list(FACES)
        skipped = [f for f in faces if el_faces.get(f, {}).get("texture") in skip_textures]
        faces = [f for f in faces if f not in skipped]
        cubes.append(Cube(i, frm, to, origin, rm, rm.T, scale, rotated, faces, skipped))
    return cubes


def cull_hidden_faces(cubes: list[Cube]) -> list[tuple[int, str]]:
    """移除零面積面，以及被另一個未旋轉元素整面貼住的面。回傳被移除的 (元素, 面)。"""
    removed: list[tuple[int, str]] = []
    axis_of = {"east": 0, "west": 0, "up": 1, "down": 1, "south": 2, "north": 2}
    for a in cubes:
        keep = []
        for f in a.faces:
            w, h = face_size(a, f)
            if w < EPS or h < EPS:
                removed.append((a.idx, f))
                continue
            covered = False
            if not a.rotated:
                ax = axis_of[f]
                plane = a.to[ax] if f in ("east", "up", "south") else a.frm[ax]
                others = [k for k in range(3) if k != ax]
                for b in cubes:
                    if b is a or b.rotated:
                        continue
                    b_plane = b.frm[ax] if f in ("east", "up", "south") else b.to[ax]
                    if abs(b_plane - plane) > EPS:
                        continue
                    if all(b.frm[k] <= a.frm[k] + EPS and b.to[k] >= a.to[k] - EPS for k in others):
                        covered = True
                        break
            if covered:
                removed.append((a.idx, f))
            else:
                keep.append(f)
        a.faces = keep
    return removed


def pack_unique_uvs(cubes: list[Cube], ppm: float = 1.0, pad: int = 1,
                    min_size: int = 16) -> tuple[list[FaceRect], int, int]:
    """零重疊 shelf 打包（1 px 間距），回傳 (rects, W, H)，W=H=2 的次方。"""
    items = []
    for c in cubes:
        for f in c.faces:
            w, h = face_size(c, f)
            items.append((c, f, max(1, int(round(w * ppm))), max(1, int(round(h * ppm)))))
    items.sort(key=lambda t: (-t[3], -t[2], t[0].idx, t[1]))
    size = min_size
    while size <= 1024:
        rects, cx, cy, row_h, ok = [], pad, pad, 0, True
        for c, f, pw, ph in items:
            if cx + pw + pad > size:
                cx, cy, row_h = pad, cy + row_h + pad, 0
            if cy + ph + pad > size or pw + 2 * pad > size:
                ok = False
                break
            rects.append(FaceRect(c, f, cx, cy, pw, ph))
            cx += pw + pad
            row_h = max(row_h, ph)
        if ok:
            owner = np.full((size, size), -1, dtype=np.int32)
            for rid, r in enumerate(rects):
                region = owner[r.py:r.py + r.ph, r.px:r.px + r.pw]
                if not np.all(region == -1):
                    raise AssertionError(f"UV 重疊：元素 {r.cube.idx} 的 {r.face} 面")
                region[:] = rid
            return rects, size, size
        size *= 2
    raise RuntimeError("貼圖超過 1024×1024：降低 ppm 或拆成多張貼圖")


# --------------------------------------------------------------------------- occlusion

def _rays_hit_box(ro: np.ndarray, rd: np.ndarray, bmin: np.ndarray, bmax: np.ndarray) -> np.ndarray:
    """向量化 slab 測試：ro (N,3)、rd (3,) 或 (N,3)。回傳 (N,) bool，只算 t > 1e-3 的命中。"""
    rd = np.broadcast_to(rd, ro.shape)
    with np.errstate(divide="ignore", invalid="ignore"):
        inv = 1.0 / rd
        t1 = (bmin - ro) * inv
        t2 = (bmax - ro) * inv
    parallel = np.abs(rd) < 1e-9
    inside = (ro >= bmin - 1e-9) & (ro <= bmax + 1e-9)
    tlo = np.where(parallel, np.where(inside, -np.inf, np.inf), np.minimum(t1, t2))
    thi = np.where(parallel, np.where(inside, np.inf, -np.inf), np.maximum(t1, t2))
    tmin = np.maximum(tlo.max(axis=1), 1e-3)
    tmax = thi.min(axis=1)
    return tmin <= tmax


def occluded(points: np.ndarray, owners: np.ndarray, to_eye: np.ndarray, cubes: list[Cube]) -> np.ndarray:
    """points (N,3) 世界座標朝 to_eye 射出，被「別的」元素擋住就 True。"""
    hit = np.zeros(len(points), dtype=bool)
    for c in cubes:
        mask = owners != c.idx
        if not mask.any():
            continue
        ro = c.to_local(points[mask])
        rd = c.dir_to_local(to_eye)
        hit[np.flatnonzero(mask)] |= _rays_hit_box(ro, rd, c.frm, c.to)
    return hit


def camera_basis(to_eye) -> tuple[np.ndarray, np.ndarray, np.ndarray]:
    fwd = np.asarray(to_eye, dtype=np.float64)
    fwd = fwd / np.linalg.norm(fwd)
    world_up = np.array([0.0, 1.0, 0.0]) if abs(fwd[1]) < 0.95 else np.array([0.0, 0.0, -1.0])
    right = np.cross(world_up, fwd)
    right /= np.linalg.norm(right)
    up = np.cross(fwd, right)
    return fwd, right, up


# --------------------------------------------------------------------------- canvas

class ScreenSpaceCanvas:
    """每個 UV texel 對應一個世界座標與法向量；所有著色都用世界座標，轉角天然連續。"""

    def __init__(self, cubes: list[Cube], rects: list[FaceRect], width: int, height: int):
        self.cubes, self.rects, self.w, self.h = cubes, rects, width, height
        self.rgba = np.zeros((height, width, 4), dtype=np.float32)
        self.pos = np.zeros((height, width, 3))
        self.nrm = np.zeros((height, width, 3))
        self.owner = np.full((height, width), -1, dtype=np.int32)
        self.face_id = np.full((height, width), -1, dtype=np.int32)
        for rid, r in enumerate(rects):
            c = r.cube
            jj, ii = np.mgrid[0:r.ph, 0:r.pw]
            u = (ii + 0.5) / r.pw
            v = (jj + 0.5) / r.ph
            p = c.to_world(uv_to_local_3d(c, r.face, u, v))
            n = c.normal_to_world(FACE_NORMALS[r.face])
            sl = (slice(r.py, r.py + r.ph), slice(r.px, r.px + r.pw))
            self.pos[sl] = p
            self.nrm[sl] = n
            self.owner[sl] = c.idx
            self.face_id[sl] = rid
        self.mask = self.owner >= 0

    # ---- 底色（世界座標連續）
    def fill(self, rgb, where=None) -> None:
        m = self.mask if where is None else (self.mask & where)
        self.rgba[m] = [*rgb, 1.0]

    def fill_elements(self, colors: dict[int, tuple[float, float, float]]) -> None:
        """依元素編號上固有色（例：菌柄一色、菌傘一色）。"""
        for idx, rgb in colors.items():
            self.fill(rgb, self.owner == idx)

    def fill_vertical_gradient(self, y_min, y_max, col_low, col_high, where=None, top_light=0.0) -> None:
        """依世界 y 的連續漸層。top_light > 0 會讓朝上的面再亮一點（遊戲本身也會依面向打光，通常留 0）。"""
        m = self.mask if where is None else (self.mask & where)
        t = np.clip((self.pos[..., 1] - y_min) / max(1e-6, y_max - y_min), 0, 1)[..., None]
        c = np.array(col_low) * (1 - t) + np.array(col_high) * t
        c = c * (1.0 + top_light * self.nrm[..., 1:2])
        self.rgba[m, :3] = np.clip(c[m], 0, 1)
        self.rgba[m, 3] = 1.0

    def world_noise(self, cell: float, amount: float, seed: int = 0, where=None) -> None:
        """以世界座標量化成 cell 大小的格子做明度擾動 → 2~6 px 像素簇，跨面接得上。"""
        m = self.mask if where is None else (self.mask & where)
        q = np.floor(self.pos / cell).astype(np.int64)
        hsh = (q[..., 0] * 73856093) ^ (q[..., 1] * 19349663) ^ (q[..., 2] * 83492791) ^ (seed * 2654435761)
        r = ((hsh & 0xFFFF) / 65535.0 - 0.5) * 2 * amount
        self.rgba[m, :3] = np.clip(self.rgba[m, :3] * (1 + r[m, None]), 0, 1)

    # ---- 虛擬相機筆刷
    def _visible_from(self, to_eye, where=None) -> tuple[np.ndarray, np.ndarray]:
        fwd, right, up = camera_basis(to_eye)
        m = self.mask if where is None else (self.mask & where)
        m = m & ((self.nrm @ fwd) > 0.05)                      # 背向剔除
        ys, xs = np.nonzero(m)
        pts = self.pos[ys, xs] + self.nrm[ys, xs] * 0.01
        vis = ~occluded(pts, self.owner[ys, xs], fwd, self.cubes)   # Ray-OBB 遮蔽
        return ys[vis], xs[vis]

    def _screen(self, ys, xs, to_eye, center):
        _, right, up = camera_basis(to_eye)
        rel = self.pos[ys, xs] - np.asarray(center, dtype=np.float64)
        return np.stack([rel @ right, rel @ up], -1)

    def _blend(self, ys, xs, rgb, alpha) -> None:
        a = np.clip(alpha, 0, 1)[:, None].astype(np.float32)
        dst = self.rgba[ys, xs]
        out_rgb = np.where(dst[:, 3:4] == 0, np.array(rgb, np.float32), dst[:, :3] * (1 - a) + np.array(rgb, np.float32) * a)
        self.rgba[ys, xs, :3] = out_rgb
        self.rgba[ys, xs, 3] = np.maximum(dst[:, 3], a[:, 0])

    def screen_space_brush(self, to_eye, center, p0, p1, radius, rgb,
                           opacity=0.85, hardness=0.4, where=None) -> int:
        """從 to_eye 方向的虛擬相機，在螢幕平面上沿 p0→p1（模型單位）刷一筆。回傳塗到的 texel 數。"""
        ys, xs = self._visible_from(to_eye, where)
        if len(ys) == 0:
            return 0
        s = self._screen(ys, xs, to_eye, center)
        a, b = np.asarray(p0, float), np.asarray(p1, float)
        ab = b - a
        L2 = float(ab @ ab)
        t = np.zeros(len(s)) if L2 < 1e-9 else np.clip(((s - a) @ ab) / L2, 0, 1)
        d = np.linalg.norm(s - (a + t[:, None] * ab), axis=1)
        inside = d < radius
        f = 1 - np.clip((d - radius * hardness) / max(1e-6, radius * (1 - hardness)), 0, 1)
        alpha = opacity * f * f * (3 - 2 * f)
        self._blend(ys[inside], xs[inside], rgb, alpha[inside])
        return int(inside.sum())

    def project_image(self, image: Image.Image, to_eye, center, half_w, half_h,
                      opacity=1.0, where=None) -> int:
        """把參考圖（例：SR2 截圖裁切）從虛擬相機正投影到可見面上；透明處不塗。"""
        ys, xs = self._visible_from(to_eye, where)
        if len(ys) == 0:
            return 0
        s = self._screen(ys, xs, to_eye, center)
        img = np.asarray(image.convert("RGBA"), dtype=np.float32) / 255.0
        H, W = img.shape[:2]
        u = (s[:, 0] / half_w + 1) / 2
        v = 1 - (s[:, 1] / half_h + 1) / 2
        ok = (u >= 0) & (u < 1) & (v >= 0) & (v < 1)
        px = np.clip((u * W).astype(int), 0, W - 1)
        py = np.clip((v * H).astype(int), 0, H - 1)
        smp = img[py, px]
        ok &= smp[:, 3] > 0.01
        sel = np.flatnonzero(ok)
        if len(sel):
            a = (smp[sel, 3] * opacity)[:, None]
            dst = self.rgba[ys[sel], xs[sel]]
            self.rgba[ys[sel], xs[sel], :3] = np.where(dst[:, 3:4] == 0, smp[sel, :3], dst[:, :3] * (1 - a) + smp[sel, :3] * a)
            self.rgba[ys[sel], xs[sel], 3] = np.maximum(dst[:, 3], a[:, 0])
        return len(sel)

    # ---- 原版式色階著色（docs/art_spec_v7/audit/vanilla_3d_painting.md：每種材質 5 階、不畫漸層、箱形零件畫邊框）
    def face_rc(self) -> tuple[np.ndarray, np.ndarray, np.ndarray, np.ndarray]:
        """每個 texel 在自己那一面裡的 (列, 行, 面高, 面寬)；列 0 是面的上緣（側面就是世界的上方）。"""
        row = np.full((self.h, self.w), -1, np.int32)
        col = np.full((self.h, self.w), -1, np.int32)
        fh = np.zeros((self.h, self.w), np.int32)
        fw = np.zeros((self.h, self.w), np.int32)
        for r in self.rects:
            jj, ii = np.mgrid[0:r.ph, 0:r.pw]
            sl = (slice(r.py, r.py + r.ph), slice(r.px, r.px + r.pw))
            row[sl], col[sl], fh[sl], fw[sl] = jj, ii, r.ph, r.pw
        return row, col, fh, fw

    def rim_steps(self, where=None, min_side: int = 3) -> np.ndarray:
        """邊框（原版箱形零件的做法）：側面頂列 +1、底列 −1；頂面外圈 +1。任一邊 < min_side 的細零件不畫。"""
        m = self.mask if where is None else (self.mask & where)
        row, col, fh, fw = self.face_rc()
        face_name = np.full((self.h, self.w), '', dtype=object)
        for rid, r in enumerate(self.rects):
            face_name[r.py:r.py + r.ph, r.px:r.px + r.pw] = r.face
        big = (fh >= min_side) & (fw >= min_side)
        side = np.isin(face_name, ['north', 'south', 'east', 'west'])
        top = face_name == 'up'
        out = np.zeros((self.h, self.w), np.int32)
        out[m & big & side & (row == 0)] += 1
        out[m & big & side & (row == fh - 1)] -= 1
        ring = (row == 0) | (col == 0) | (row == fh - 1) | (col == fw - 1)
        out[m & big & top & (fh >= 4) & (fw >= 4) & ring] += 1
        return out

    def cluster_steps(self, cell: float = 2.0, up: float = 0.22, down: float = 0.22, seed: int = 0) -> np.ndarray:
        """±1 階的像素簇：世界座標的格子（2 px）隨機挑亮一階或暗一階，跨面接得上。"""
        def h(s):
            q = np.floor((self.pos + (s % 7) * 0.37) / cell).astype(np.int64)
            v = (q[..., 0] * 73856093) ^ (q[..., 1] * 19349663) ^ (q[..., 2] * 83492791) ^ (s * 2654435761)
            return (v & 0xFFFF) / 65535.0
        a, b = h(seed), h(seed + 101)
        return np.where(a < up, 1, 0) - np.where((b < down) & ~(a < up), 1, 0)

    def paint_ramp(self, ramp, where=None, base: int = 2, steps=None) -> None:
        """依整數階數上色：顏色一定是 ramp 裡的某一階（沒有中間色）。steps 是額外的階數陣列（簇、邊框、花紋）。"""
        m = self.mask if where is None else (self.mask & where)
        idx = np.full((self.h, self.w), base, np.int32)
        if steps is not None:
            idx = idx + steps
        idx = np.clip(idx, 0, len(ramp) - 1)
        pal = np.asarray(ramp, dtype=np.float32)
        self.rgba[m, :3] = pal[idx[m]]
        self.rgba[m, 3] = 1.0

    def snap_to_palette(self, colors, where=None) -> None:
        """筆刷之後把顏色吸回指定色盤（最近色），不留中間色。"""
        m = self.mask if where is None else (self.mask & where)
        pal = np.asarray(colors, dtype=np.float32)
        px = self.rgba[m, :3]
        d = ((px[:, None, :] - pal[None, :, :]) ** 2).sum(-1)
        self.rgba[m, :3] = pal[d.argmin(1)]

    def share_horizontal(self, prob: float = 0.45, max_delta: float = 0.12, seed: int = 0, where=None) -> None:
        """左右共用顏色（使用者 2026-12-09：「顏色可以時不時左右共享同個顏色」）：每一面的每一列，
        相鄰 texel 明度差小於 max_delta 時，有 prob 的機率直接沿用左邊的顏色，連起來成 2~4 px 的橫向色段。
        機率用世界座標雜湊，同一個模型每次結果相同。在 quantize 之後呼叫。"""
        m = self.mask if where is None else (self.mask & where)
        q = np.floor(self.pos * 4).astype(np.int64)
        hsh = (q[..., 0] * 2654435761) ^ (q[..., 1] * 40503) ^ (q[..., 2] * 2246822519) ^ (seed * 97)
        rnd = ((hsh >> 7) & 0xFFFF) / 65535.0
        lum = self.rgba[..., :3] @ np.array([0.299, 0.587, 0.114], dtype=np.float32)
        for r in self.rects:
            for i in range(r.px + 1, r.px + r.pw):
                ys = np.arange(r.py, r.py + r.ph)
                ok = m[ys, i] & m[ys, i - 1] & (rnd[ys, i] < prob) & (np.abs(lum[ys, i] - lum[ys, i - 1]) < max_delta)
                if ok.any():
                    self.rgba[ys[ok], i] = self.rgba[ys[ok], i - 1]
                    lum[ys[ok], i] = lum[ys[ok], i - 1]

    # ---- 輸出
    def quantize(self, levels: int = 32) -> None:
        """把顏色量化到有限色階，避免噴槍式平滑漸層（像素藝術需要明確色階）。"""
        m = self.mask
        self.rgba[m, :3] = np.round(self.rgba[m, :3] * (levels - 1)) / (levels - 1)

    def bleed_padding(self) -> None:
        """每個面的外圈往外複製 1 px（填進間距），mipmap 不會從鄰面或透明處滲色。"""
        for r in self.rects:
            x0, y0, x1, y1 = r.px, r.py, r.px + r.pw, r.py + r.ph
            if y0 > 0:
                self.rgba[y0 - 1, x0:x1] = self.rgba[y0, x0:x1]
            if y1 < self.h:
                self.rgba[y1, x0:x1] = self.rgba[y1 - 1, x0:x1]
            ya, yb = max(0, y0 - 1), min(self.h, y1 + 1)
            if x0 > 0:
                self.rgba[ya:yb, x0 - 1] = self.rgba[ya:yb, x0]
            if x1 < self.w:
                self.rgba[ya:yb, x1] = self.rgba[ya:yb, x1 - 1]

    def to_image(self, bleed: bool = True) -> Image.Image:
        if bleed:
            self.bleed_padding()
        arr = np.clip(np.round(self.rgba * 255), 0, 255).astype(np.uint8)
        return Image.fromarray(arr, "RGBA")

    def save_png(self, path: Path) -> None:
        Path(path).parent.mkdir(parents=True, exist_ok=True)
        self.to_image().save(path)


def hue_ramp(base_rgb, steps: int = 5, value_step: float = 0.11, warm: float = 12.0, cool: float = 18.0):
    """skill 第二步的色相偏移色階：base 放在中間；亮部往黃（60°）偏 warm 度、飽和略降，暗部往藍（235°）偏 cool 度、飽和略升。
    回傳由暗到亮的 steps 個 RGB（0..1）。灰系材質（S < 0.1）色相幾乎不動，只做冷暖灰。"""
    import colorsys
    h, s, v = colorsys.rgb_to_hsv(*[float(c) for c in base_rgb])
    mid = (steps - 1) / 2

    def toward(hh, target, deg):
        d = ((target - hh * 360 + 180) % 360) - 180
        return (hh * 360 + max(-deg, min(deg, d))) % 360 / 360

    out = []
    for i in range(steps):
        t = (i - mid) / max(1, mid)          # −1（最暗）…＋1（最亮）
        k = abs(t)
        if t > 0:
            hh = toward(h, 60, warm * k) if s >= 0.1 else h
            ss = s * (1 - 0.25 * k) if s >= 0.1 else min(0.08, s + 0.03 * k)
        else:
            hh = toward(h, 235, cool * k) if s >= 0.1 else 0.66
            ss = min(0.9, s * (1 + 0.2 * k)) if s >= 0.1 else min(0.12, s + 0.05 * k)
        vv = max(0.06, min(0.95, v + t * value_step * mid))
        out.append(colorsys.hsv_to_rgb(hh, ss, vv))
    return out


def write_uvs_back_to_model(model_json: dict, rects: list[FaceRect], tex_w: int, tex_h: int,
                            tex_ref: str, removed: list[tuple[int, str]] = ()) -> dict:
    """UV 換回 0..16 寫入模型；保留每面原有的 cullface、tintindex、rotation 以外的欄位，刪掉被剔除的面。"""
    out = copy.deepcopy(model_json)
    out.setdefault("textures", {})
    out["textures"]["0"] = tex_ref
    out["textures"].setdefault("particle", tex_ref)
    for idx, f in removed:
        out["elements"][idx].get("faces", {}).pop(f, None)
    for r in rects:
        el = out["elements"][r.cube.idx]
        old = el.setdefault("faces", {}).get(r.face, {})
        new = {k: v for k, v in old.items() if k not in ("uv", "texture", "rotation")}
        new["uv"] = [round(r.px / tex_w * 16, 4), round(r.py / tex_h * 16, 4),
                     round((r.px + r.pw) / tex_w * 16, 4), round((r.py + r.ph) / tex_h * 16, 4)]
        new["texture"] = "#0"
        el["faces"][r.face] = new
    return out


# --------------------------------------------------------------------------- preview

def _face_shade(n: np.ndarray) -> np.ndarray:
    """Minecraft 方塊面向打光：上 1.0、南北 0.8、東西 0.6、下 0.5。"""
    up = np.where(n[..., 1] > 0, 1.0, 0.5)
    return n[..., 0] ** 2 * 0.6 + n[..., 2] ** 2 * 0.8 + n[..., 1] ** 2 * up


def render_view(canvas: ScreenSpaceCanvas, to_eye, px_per_unit: int = 8, sub: int = 4,
                size: int = 0, bg=(46, 46, 52), center=(8.0, 8.0, 8.0), span: float = 24.0) -> Image.Image:
    """正交投影＋z-buffer 的預覽（點雲 splat，每 texel 取 sub×sub 個樣本）。
    center／span：取景中心與寬度（模型單位）；兩格高的模型用 center=(8, 16, 8)、span=40。"""
    fwd, right, up = camera_basis(to_eye)
    pts, cols = [], []
    img_rgba = canvas.rgba
    for r in canvas.rects:
        c = r.cube
        n = c.normal_to_world(FACE_NORMALS[r.face])
        if n @ fwd <= 0:
            continue
        fw, fh = face_size(c, r.face)
        smax = float(c.scale.max())
        # 每個螢幕像素至少 2 個樣本，避免點雲之間露出空洞
        nu = int(math.ceil(max(r.pw * sub, fw * smax * px_per_unit * 2)))
        nv = int(math.ceil(max(r.ph * sub, fh * smax * px_per_unit * 2)))
        jj, ii = np.mgrid[0:nv, 0:nu]
        u = (ii + 0.5) / nu
        v = (jj + 0.5) / nv
        p = c.to_world(uv_to_local_3d(c, r.face, u, v)).reshape(-1, 3)
        tex = img_rgba[r.py + (v * r.ph).astype(int), r.px + (u * r.pw).astype(int)].reshape(-1, 4)
        shade = float(_face_shade(n[None])[0])
        keep = tex[:, 3] > 0.01
        pts.append(p[keep])
        cols.append(np.clip(tex[keep, :3] * shade, 0, 1))
    if not pts:
        return Image.new("RGB", (64, 64), bg)
    P = np.concatenate(pts)
    C = np.concatenate(cols)
    sx, sy, depth = P @ right, P @ up, P @ fwd
    ctr = np.asarray(center, dtype=np.float64)
    S = size or int(span * px_per_unit)
    cx = (sx - ctr @ right + span / 2) * px_per_unit
    cy = (-(sy - ctr @ up) + span / 2) * px_per_unit
    xi, yi = cx.astype(int), cy.astype(int)
    ok = (xi >= 0) & (xi < S) & (yi >= 0) & (yi < S)
    xi, yi, depth, C = xi[ok], yi[ok], depth[ok], C[ok]
    order = np.argsort(depth)                    # 遠的先寫，近的覆蓋
    out = np.zeros((S, S, 3), dtype=np.float32) + np.array(bg, np.float32) / 255
    out[yi[order], xi[order]] = C[order]
    return Image.fromarray((out * 255).astype(np.uint8), "RGB")


def render_preview(canvas: ScreenSpaceCanvas, path: Path, title: str = "",
                   center=(8.0, 8.0, 8.0), span: float = 24.0, px_per_unit: int = 8) -> None:
    """6 視角＋UV 展開（每塊標元素編號與面名）。兩格高的模型傳 center=(8, 16, 8)、span=40、px_per_unit=6。"""
    views = [("north", (0, 0, -1)), ("south", (0, 0, 1)), ("west", (-1, 0, 0)),
             ("east", (1, 0, 0)), ("top", (0, 1, 0.0001)), ("iso", (1, 0.8, 1))]
    tiles = [(name, render_view(canvas, d, px_per_unit=px_per_unit, center=center, span=span)) for name, d in views]
    tw = tiles[0][1].width
    tex = canvas.to_image(bleed=False)
    k = max(1, (tw * 2) // tex.width)
    uv = Image.new("RGB", (tex.width * k, tex.height * k), (30, 30, 34))
    uv.paste(tex.resize((tex.width * k, tex.height * k), Image.NEAREST), (0, 0), tex.resize((tex.width * k, tex.height * k), Image.NEAREST))
    d = ImageDraw.Draw(uv)
    for r in canvas.rects:
        d.rectangle([r.px * k, r.py * k, (r.px + r.pw) * k - 1, (r.py + r.ph) * k - 1], outline=(255, 210, 60))
        d.text((r.px * k + 2, r.py * k + 1), f"{r.cube.idx}{r.face[0].upper()}", fill=(255, 255, 255))
    W = tw * 3 + uv.width + 40
    H = max(tw * 2 + 50, uv.height + 30)
    sheet = Image.new("RGB", (W, H), (20, 20, 24))
    sd = ImageDraw.Draw(sheet)
    sd.text((10, 4), title, fill=(230, 230, 230))
    for i, (name, im) in enumerate(tiles):
        x, y = 10 + (i % 3) * tw, 22 + (i // 3) * (tw + 14)
        sheet.paste(im, (x, y))
        sd.text((x + 4, y + 2), name, fill=(240, 240, 120))
    sheet.paste(uv, (tw * 3 + 30, 22))
    Path(path).parent.mkdir(parents=True, exist_ok=True)
    sheet.save(path)


# --------------------------------------------------------------------------- CLI

def bake_white_model(model_path: Path, out_dir: Path, name: str, ppm: float, tex_ref: str) -> dict:
    model = json.loads(Path(model_path).read_text(encoding="utf-8"))
    cubes = parse_mc_model(model)
    removed = cull_hidden_faces(cubes)
    rects, W, H = pack_unique_uvs(cubes, ppm=ppm)
    cv = ScreenSpaceCanvas(cubes, rects, W, H)
    ys = cv.pos[cv.mask][:, 1]
    cv.fill_vertical_gradient(ys.min(), ys.max(), (0.36, 0.40, 0.48), (0.80, 0.84, 0.88))
    cv.world_noise(cell=2.0 / ppm, amount=0.05, seed=1)
    cv.quantize(24)
    cv.save_png(out_dir / f"{name}.png")
    (out_dir / f"{name}.json").write_text(
        json.dumps(write_uvs_back_to_model(model, rects, W, H, tex_ref, removed), indent=2, ensure_ascii=False) + "\n",
        encoding="utf-8")
    render_preview(cv, out_dir / f"{name}_preview.png", f"{name}  {W}x{H}  ppm={ppm}  faces={len(rects)}  culled={len(removed)}")
    return {"texture": [W, H], "faces": len(rects), "culled": len(removed)}


def main() -> None:
    import sys
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sp = ap.add_subparsers(dest="cmd", required=True)
    d = sp.add_parser("demo", help="白模 → 打包 UV、灰階漸層底色、預覽圖")
    d.add_argument("model", type=Path)
    d.add_argument("--out", type=Path, required=True)
    d.add_argument("--ppm", type=float, default=1.0)
    d.add_argument("--name", default=None)
    d.add_argument("--tex-ref", default=None, help="寫進模型的貼圖 id，預設 mcslime:block/<name>")
    a = ap.parse_args()
    name = a.name or a.model.stem
    info = bake_white_model(a.model, a.out, name, a.ppm, a.tex_ref or f"mcslime:block/{name}")
    print(json.dumps(info, ensure_ascii=False))


if __name__ == "__main__":
    main()
