"""Deformable "gravity-sag" slime body (spec 2.6A) -- Python reference implementation.

This file mirrors examples/SlimeBodyMesh.java (geometry functions line for line;
keep the constants in sync):

  * build_base(part)    rounded cube of spec 2.2, every face cut into 8x8 cells,
                        UVs on the UNCHANGED 64x64 layout of pink_slime.png
                        (build_assets.py: SHELL_FRAME/SHELL_FULL, CORE_FRAME/CORE_FULL).
  * deform(p0, bp)      spec 2.6A.2: sag bulge, flat foot, dome, volume, breathing wobble,
                        squash/stretch.  p0 = undeformed positions (N, 3).
  * vertex_normals()    recomputed from the deformed, welded neighbours.
  * BodyAnim            client-side animation state: spring for landing, takeoff stretch,
                        anticipation squash, breathing, core lagging 2 ticks at 0.6.
  * render_slime()      numpy software renderer for previews: smooth per-vertex shading,
                        translucent shell over the cutout core, sheen pass, vector face
                        wrapped onto the deformed front, additive halo, contact shadow.

Coordinates: model pixels, Blockbench space (origin = bottom centre, y up, front = north = -z,
seen from the front the viewer's right is -x).  Run `python3 -I body_mesh.py` for a self-test.
"""
from __future__ import annotations

import math
from dataclasses import dataclass, replace
from pathlib import Path

import sys

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_assets as BA  # noqa: E402
import face as F  # noqa: E402
import geo_render as GR  # noqa: E402

EX = Path(__file__).resolve().parent.parent / "examples"

# ---------------------------------------------------------------------------
# constants (spec 2.6A -- keep in sync with SlimeBodyMesh.java)
# ---------------------------------------------------------------------------
BODY_H = 12.0          # shell height; h = y / BODY_H for BOTH shell and core (one jelly field)
# cell edges along each face (composite pixels).  8 cells; the 1 px outer ring of the
# texture composite is its own cell so every cell samples ONE atlas region.
GRID = {"shell": (0, 1, 2.5, 4, 6, 8, 9.5, 11, 12), "core": (0, 1, 2, 3, 4, 5, 6, 7, 8)}
BOX = {"shell": ((-6, 0, -6), (6, 12, 6)), "core": ((-4, 1, -4), (4, 9, 4))}
# rounding radii (side, top, bottom): a gumdrop = round dome, tight rim at the ground
RADII = {"shell": (3.5, 5.0, 2.5), "core": (3.0, 3.5, 2.0)}

SAG0 = 0.18            # rest sag
SAG_K = 1.2            # horizontal scale 1 + sag * SAG_K * (1 - smoothstep(h))
FOOT_H = 0.08          # foot weight w = 1 - smoothstep(0, 2 * FOOT_H, h) (grounded only) ...
FOOT_W = 0.04          # ... horizontal + 4 % * w
DOME_H = 0.65          # dome weight = smoothstep(DOME_H, 1, h): drawn in 7 %, centre lifted 0.9 px
DOME_IN, DOME_UP = 0.07, 0.9
VOL = 0.5              # height x 1 / (1 + VOL * sag)
BREATH_AMP, BREATH_T = 0.03, 2.4
WOB_AMP, WOB_W, WOB_K = 0.02, 3.0, 0.6
# squash / stretch targets (offsets from rest)
ANTIC_SAG = 0.15                      # 3 ticks before the jump
AIR_SAG, AIR_STRETCH = -0.12, 0.12    # in the air: height x 1.12
LAND_SAG, LAND_STRETCH = 0.30, -0.20  # landing impulse: height x 0.8
SPRING_K, SPRING_C = 180.0, 14.0      # damped spring (1/s^2, 1/s)
CORE_LAG_TICKS, CORE_AMP = 2, 0.6
CORE_TOP_GAP, CORE_SIDE_GAP = 1.5, 1.5        # the core never pokes out of the shell
FACE_WIDEN = 0.08                     # eyeGap / mouthW +8 % at full landing squash
# shading of the previews (Minecraft does its own per-vertex lighting from our normals)
LIGHT_DIR = np.array([0.35, 1.0, -0.6]) / np.linalg.norm([0.35, 1.0, -0.6])   # top-left-front
SHEEN_DIR = np.array([0.3, 1.0, -0.55]) / np.linalg.norm([0.3, 1.0, -0.55])
SHEEN_A = 0.6          # big soft top highlight (near-white hl)
BOUNCE_A = 0.45        # ground bounce light on the bulge (l2, one step lighter)


def smoothstep(e0, e1, x):
    t = np.clip((np.asarray(x, float) - e0) / (e1 - e0), 0.0, 1.0)
    return t * t * (3 - 2 * t)


# ---------------------------------------------------------------------------
# 1. base mesh
# ---------------------------------------------------------------------------
@dataclass
class BaseMesh:
    part: str
    pos: np.ndarray        # (V, 3) welded, undeformed (rounded) positions p0
    quads: np.ndarray      # (Q, 4) vertex indices, order TL, BL, BR, TR seen from outside (CCW)
    uv: np.ndarray         # (Q, 4, 2) texel coordinates (divide by 64 for 0..1)
    qdir: list             # (Q,) face direction of each quad


def round_point(p, lo, hi, radii):
    """Cube surface point -> rounded cube (ellipsoidal edges/corners, spec 2.2 made smooth)."""
    rs, rt, rb = radii
    p = np.asarray(p, float)
    inner_lo = np.array([lo[0] + rs, lo[1] + rb, lo[2] + rs])
    inner_hi = np.array([hi[0] - rs, hi[1] - rt, hi[2] - rs])
    c = np.clip(p, inner_lo, inner_hi)
    d = p - c
    r = np.array([rs, rt if d[1] > 0 else rb, rs])
    e = d / r
    n = math.sqrt(float(e @ e))
    if n < 1e-9:
        return p
    return c + e / n * r


def build_base(part: str) -> BaseMesh:
    lo, hi = BOX[part]
    n = hi[0] - lo[0]
    G = GRID[part]
    frame, full = (BA.SHELL_FRAME, BA.SHELL_FULL) if part == "shell" else (BA.CORE_FRAME, BA.CORE_FULL)
    keys, pos, quads, uvs, dirs = {}, [], [], [], []

    def vid(p):
        k = tuple(np.round(p, 4))
        if k not in keys:
            keys[k] = len(pos)
            pos.append(round_point(p, lo, hi, RADII[part]))
        return keys[k]

    for d in BA.DIRS:
        p00, pu, pv = (np.array(x, float) for x in GR.face_frame(d, lo, hi))
        eu, ev = (pu - p00) / n, (pv - p00) / n
        idx = [[vid(p00 + a * eu + b * ev) for b in G] for a in G]   # idx[i][j], i = column, j = row
        fu, fv = frame[d]
        cu, cv = full[d]
        for i in range(8):
            for j in range(8):
                ring_c, ring_r = i in (0, 7), j in (0, 7)
                corner = []
                for a, b in ((G[i], G[j]), (G[i], G[j + 1]), (G[i + 1], G[j + 1]), (G[i + 1], G[j])):
                    if ring_c and ring_r:
                        # chamfer corner of the old box model: no texel there -> sample the
                        # neighbouring ring texel of the same row (degenerate UV, one colour)
                        c0 = 1 if i == 0 else n - 2
                        corner.append((fu + c0 + 0.5, fv + G[j] + 0.5))
                    elif ring_c or ring_r:
                        corner.append((fu + a, fv + b))          # FRAME region (12x12 / 8x8 ring)
                    else:
                        corner.append((cu + a - 1, cv + b - 1))  # FULL region (10x10 / 6x6)
                quads.append((idx[i][j], idx[i][j + 1], idx[i + 1][j + 1], idx[i + 1][j]))
                uvs.append(corner)
                dirs.append(d)
    return BaseMesh(part, np.array(pos), np.array(quads), np.array(uvs, float), dirs)


# ---------------------------------------------------------------------------
# 2. deformation (spec 2.6A.2)
# ---------------------------------------------------------------------------
@dataclass(frozen=True)
class BodyParams:
    sag: float = SAG0        # gravity sag (breathing and squash already added in)
    stretch: float = 0.0     # height x (1 + stretch)
    ground: float = 1.0      # 1 = resting on the ground (foot pressed flat), 0 = airborne
    t: float = 0.0           # seconds, for the wobble wave
    wobble: float = WOB_AMP


FOOT_PRESS = 0.6       # grounded foot: y x (1 - FOOT_PRESS * w)


def sag_profile(h):
    """1 - smoothstep(h): outward-convex belly, widest about 1/5 up (not a flared skirt)."""
    return 1.0 - h * h * (3 - 2 * h)


def deform(p0: np.ndarray, bp: BodyParams) -> np.ndarray:
    x, y, z = p0[:, 0], p0[:, 1], p0[:, 2]
    h = np.clip(y / BODY_H, 0.0, 1.0)
    # 1. gravity sag: the lower part bulges out
    s = 1.0 + bp.sag * sag_profile(h) * SAG_K
    # 2. foot: pressed flat onto the ground, a little wider (only while grounded)
    foot = (1.0 - smoothstep(0.0, FOOT_H * 2.0, h)) * bp.ground
    s = s * (1.0 + FOOT_W * foot)
    # 3. dome: top drawn in and lifted
    wd = smoothstep(DOME_H, 1.0, h)
    s = s * (1.0 - DOME_IN * wd)
    rr = np.clip((x * x + z * z) / 36.0, 0.0, 1.0)      # pillow: the top centre rises most
    lift = DOME_UP * wd * (1.0 - rr)
    # 5. wobble: tiny travelling wave around the waist
    s = s * (1.0 + bp.wobble * np.sin(bp.t * WOB_W + y * WOB_K))
    # 4. volume: wider -> lower; stretched -> thinner
    hm = (1.0 + bp.stretch) / (1.0 + VOL * bp.sag)
    s = s / math.sqrt(1.0 + max(bp.stretch, 0.0))      # (squash widens through sag already)
    ny = (y * (1.0 - FOOT_PRESS * foot) + lift) * hm
    return np.stack([x * s, ny, z * s], axis=1)


def vertex_normals(pos: np.ndarray, quads: np.ndarray) -> np.ndarray:
    """Area-weighted quad normals accumulated on the welded vertices."""
    a, b, c, d = (pos[quads[:, k]] for k in range(4))
    fn = np.cross(b - d, c - a)          # TL,BL,BR,TR: (BL - TR) x (BR - TL) = outward
    n = np.zeros_like(pos)
    for k in range(4):
        np.add.at(n, quads[:, k], fn)
    return n / np.maximum(np.linalg.norm(n, axis=1, keepdims=True), 1e-9)


# ---------------------------------------------------------------------------
# 3. client-side animation state (spec 2.6A.2 items 5-7)
# ---------------------------------------------------------------------------
class BodyAnim:
    """Tick events (anticipate / takeoff / land) + a damped spring, sampled every frame.

    Minecraft: the client sees onGround go false -> takeoff(), false -> true -> land();
    anticipate() comes from an entity event the server sends 3 ticks before the jump."""
    SUB = 1 / 120.0

    def __init__(self):
        self.x = np.zeros(2)       # (sag offset, stretch)
        self.v = np.zeros(2)
        self.target = np.zeros(2)
        self.ground = 1.0
        self.ground_target = 1.0
        self.t = 0.0
        self.hist = []             # (t, sag offset, stretch, breath) -> lagged core
        self.acc = 0.0

    def anticipate(self):
        self.target = np.array([ANTIC_SAG, 0.0])

    def takeoff(self):
        self.target = np.array([AIR_SAG, AIR_STRETCH])
        self.ground_target = 0.0

    def land(self):
        self.x = np.array([LAND_SAG, LAND_STRETCH])   # impulse: instantly squashed ...
        self.v = np.zeros(2)
        self.target = np.zeros(2)                     # ... then spring back with overshoot
        self.ground_target = 1.0
        self.ground = 1.0

    def step(self, dt):
        self.acc += dt
        while self.acc >= self.SUB:
            self.acc -= self.SUB
            a = SPRING_K * (self.target - self.x) - SPRING_C * self.v
            self.v += a * self.SUB                # semi-implicit Euler, fixed 1/120 s
            self.x += self.v * self.SUB
            self.ground += (self.ground_target - self.ground) * (1 - math.exp(-30 * self.SUB))
            self.t += self.SUB
        self.hist.append((self.t, self.x[0], self.x[1], self.breath(self.t)))
        self.hist = self.hist[-40:]

    def breath(self, t):
        return BREATH_AMP * math.sin(2 * math.pi * t / BREATH_T)

    def shell(self) -> BodyParams:
        g = self.ground
        return BodyParams(sag=SAG0 + self.breath(self.t) * g + self.x[0], stretch=self.x[1], ground=g, t=self.t)

    def core(self) -> BodyParams:
        tl = self.t - CORE_LAG_TICKS / 20.0
        h = [e for e in self.hist if e[0] <= tl + 1e-6]
        _, so, st, br = h[-1] if h else (0, self.x[0], self.x[1], self.breath(self.t))
        return BodyParams(sag=SAG0 + CORE_AMP * (br * self.ground + so), stretch=CORE_AMP * st,
                          ground=self.ground, t=tl, wobble=WOB_AMP * CORE_AMP)

    def squash01(self):
        return float(np.clip(self.x[0] / LAND_SAG, 0, 1))


def face_for_body(p: F.FaceParams, squash: float, airborne: float) -> F.FaceParams:
    """Spec 2.6.3: squashed -> eyeGap and mouthW +8 %; jumping -> eyeR +10 %."""
    k = 1 + FACE_WIDEN * squash
    return replace(p, eyeGap=p.eyeGap * k, mouthW=p.mouthW * k, eyeR=p.eyeR * (1 + 0.1 * airborne))


# ---------------------------------------------------------------------------
# 4. face on the deformed front (spec 2.6A.3)
# ---------------------------------------------------------------------------
def face_surface(fx, fy, bp: BodyParams, dz=F.FACE_Z):
    """Face space (model px, origin = shell front centre, x = viewer's right, y up) -> points on
    the DEFORMED shell front, pushed out along the surface normal by dz.  The face therefore
    follows the front-centre point, bulges with the jelly and widens when squashed."""
    lo, hi = BOX["shell"]
    fx, fy = np.atleast_1d(fx).astype(float), np.atleast_1d(fy).astype(float)
    cube = np.stack([-fx, 6.0 + fy, np.full_like(fx, -6.0)], 1)
    cube[:, 0] = np.clip(cube[:, 0], -6, 6)
    cube[:, 1] = np.clip(cube[:, 1], 0, 12)
    p0 = np.array([round_point(c, lo, hi, RADII["shell"]) for c in cube])
    e = 0.05
    pc = deform(p0, bp)
    px = deform(np.array([round_point(c + (e, 0, 0), lo, hi, RADII["shell"]) for c in cube]), bp)
    py = deform(np.array([round_point(c + (0, e, 0), lo, hi, RADII["shell"]) for c in cube]), bp)
    n = np.cross(py - pc, px - pc)     # outward (towards -z) for the north face
    n /= np.maximum(np.linalg.norm(n, axis=1, keepdims=True), 1e-9)
    return pc + n * np.asarray(dz)[..., None] if np.ndim(dz) else pc + n * dz, n


# ---------------------------------------------------------------------------
# 5. preview renderer
# ---------------------------------------------------------------------------
_TEX = {}


def textures(halo=True):
    from PIL import Image
    if "tex" not in _TEX:
        _TEX["tex"] = np.asarray(Image.open(EX / "pink_slime.png").convert("RGBA")).astype(np.float32) / 255
        _TEX["halo"] = np.asarray(Image.open(EX / "pink_slime_halo.png").convert("RGBA")).astype(np.float32) / 255
    return _TEX["tex"], _TEX["halo"] if halo else None


_BASE = {}


def base(part):
    if part not in _BASE:
        _BASE[part] = build_base(part)
    return _BASE[part]


def shade_of(n, light=1.0):
    """Smooth version of spec 1.1 (top 1.0 / front ~0.9 / sides 0.84-0.66 / bottom 0.5)."""
    return np.clip(0.75 + 0.3 * (n @ LIGHT_DIR), 0.45, 1.0) * light


def _tri_list(bm: BaseMesh, pos, nrm):
    """Expand quads into triangles: (T,3) vertex index, (T,3,2) uv."""
    q, uv = bm.quads, bm.uv
    tri = np.concatenate([q[:, [0, 1, 2]], q[:, [0, 2, 3]]])
    tuv = np.concatenate([uv[:, [0, 1, 2]], uv[:, [0, 2, 3]]])
    return tri, tuv


def _raster(img, zbuf, P, D, tris, cb, depth_test=True, depth_write=False, order=None):
    """Generic triangle rasteriser.  P (V,2) screen, D (V,) depth.  For every triangle calls
    cb(k, w0, w1, w2, ys, xs) -> (rgb, alpha) or None; blends src-over."""
    H, W = img.shape[:2]
    off = 0.5 + 1.37e-4
    seq = range(len(tris)) if order is None else order
    for k in seq:
        i0, i1, i2 = tris[k]
        (x0, y0), (x1, y1), (x2, y2) = P[i0], P[i1], P[i2]
        det = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0)
        if abs(det) < 1e-9:
            continue
        bx0 = max(int(math.floor(min(x0, x1, x2))), 0)
        bx1 = min(int(math.ceil(max(x0, x1, x2))) + 1, W)
        by0 = max(int(math.floor(min(y0, y1, y2))), 0)
        by1 = min(int(math.ceil(max(y0, y1, y2))) + 1, H)
        if bx0 >= bx1 or by0 >= by1:
            continue
        ys, xs = np.mgrid[by0:by1, bx0:bx1]
        px, py = xs + off, ys + off
        w1 = ((px - x0) * (y2 - y0) - (x2 - x0) * (py - y0)) / det
        w2 = ((x1 - x0) * (py - y0) - (px - x0) * (y1 - y0)) / det
        w0 = 1 - w1 - w2
        m = (w0 >= 0) & (w1 >= 0) & (w2 >= 0)
        if not m.any():
            continue
        w0, w1, w2, ys, xs = w0[m], w1[m], w2[m], ys[m], xs[m]
        d = w0 * D[i0] + w1 * D[i1] + w2 * D[i2]
        if depth_test:
            keep = d < zbuf[ys, xs]
            if not keep.any():
                continue
            w0, w1, w2, ys, xs, d = w0[keep], w1[keep], w2[keep], ys[keep], xs[keep], d[keep]
        r = cb(k, w0, w1, w2, ys, xs)
        if r is None:
            continue
        rgb, a, keep = r
        if keep is not None:
            rgb, a, ys, xs, d = rgb[keep], a[keep], ys[keep], xs[keep], d[keep]
        img[ys, xs] = rgb * a[:, None] + img[ys, xs] * (1 - a[:, None])
        if depth_write:
            zbuf[ys, xs] = d


def _sample(tex, tri_uv, w0, w1, w2):
    u = w0 * tri_uv[0, 0] + w1 * tri_uv[1, 0] + w2 * tri_uv[2, 0]
    v = w0 * tri_uv[0, 1] + w1 * tri_uv[1, 1] + w2 * tri_uv[2, 1]
    lo = tri_uv.min(0)
    hi = tri_uv.max(0)
    tu = np.clip(np.floor(u), np.floor(lo[0]), max(np.ceil(hi[0]) - 1, np.floor(lo[0]))).astype(int)
    tv = np.clip(np.floor(v), np.floor(lo[1]), max(np.ceil(hi[1]) - 1, np.floor(lo[1]))).astype(int)
    return tex[tv, tu]   # nearest neighbour: texels stay visible


@dataclass
class Frame:
    """Everything needed for one rendered pose."""
    shell: BodyParams
    core: BodyParams
    alt: float = 0.0          # hop altitude (model px)
    face: F.FaceParams | None = F.PRESETS["neutral"][2]


def contact_shadow(cam, img, frame: Frame, shell_pos):
    """Flat translucent dark ellipse under the body: grows when squashed, shrinks/fades in the air."""
    from PIL import Image, ImageDraw, ImageFilter
    low = shell_pos[shell_pos[:, 1] < 1.6]
    r = float(np.max(np.hypot(low[:, 0], low[:, 2]))) if len(low) else 6.5
    r *= 0.98 / (1 + frame.alt / 10.0)
    strength = 0.42 * (1 - min(frame.alt / 16.0, 0.6))
    H, W = img.shape[:2]
    m = Image.new("L", (W, H), 0)
    pts = [tuple(cam.project((r * math.cos(a), 0.0, r * 0.92 * math.sin(a)))[0])
           for a in np.linspace(0, 2 * math.pi, 72, endpoint=False)]
    ImageDraw.Draw(m).polygon(pts, fill=255)
    m = m.filter(ImageFilter.GaussianBlur(radius=max(2, cam.scale * 0.9)))
    k = np.asarray(m, np.float32)[..., None] / 255.0 * strength
    img *= 1 - k


def render_slime(cam, frame: Frame, bg, light=1.0, halo=False, shadow=True, sheen=True,
                 core_on=True, back_faces=True, wire=False):
    tex, htex = textures(halo)
    H, W = cam.size[1], cam.size[0]
    img = np.empty((H, W, 3), np.float32)
    img[:] = np.array(bg, np.float32) / 255
    zbuf = np.full((H, W), np.inf)
    lift = np.array([0.0, frame.alt, 0.0])

    sb, cbm = base("shell"), base("core")
    spos = deform(sb.pos, frame.shell)
    snrm = vertex_normals(spos, sb.quads)
    cpos = contain_core(deform(cbm.pos, frame.core), spos)
    cnrm = vertex_normals(cpos, cbm.quads)
    if shadow:
        contact_shadow(cam, img, frame, spos)

    def proj(pos):
        q = pos + lift - cam.c
        P = np.stack([cam.size[0] / 2 + (q @ cam.r) * cam.scale, cam.size[1] / 2 - (q @ cam.u) * cam.scale], 1)
        return P, q @ cam.f

    # 1. core: entityCutoutNoCull -- alpha < 0.1 discarded, depth written
    if core_on:
        P, D = proj(cpos)
        tri, tuv = _tri_list(cbm, cpos, cnrm)
        sh = shade_of(cnrm, light)

        def cb_core(k, w0, w1, w2, ys, xs):
            c = _sample(tex, tuv[k], w0, w1, w2)
            i0, i1, i2 = tri[k]
            s = w0 * sh[i0] + w1 * sh[i1] + w2 * sh[i2]
            keep = c[:, 3] >= 0.1
            return c[:, :3] * s[:, None], np.ones(len(s), np.float32), keep
        _raster(img, zbuf, P, D, tri, cb_core, depth_write=True)

    # 2. shell: entityTranslucent (no cull), quads sorted far -> near
    P, D = proj(spos)
    tri, tuv = _tri_list(sb, spos, snrm)
    sh = shade_of(snrm, light)
    fn = np.cross(spos[tri[:, 1]] - spos[tri[:, 0]], spos[tri[:, 2]] - spos[tri[:, 0]])
    front = (fn @ cam.o) > 0   # triangle (TL, BL, BR) cross product points outward
    # sort by quad (both triangles of a quad together), back faces first like MC's distance sort
    qn = len(sb.quads)
    qdepth = D[sb.quads].mean(1)
    qorder = np.argsort(-qdepth)
    order = [k for qi in qorder for k in (qi, qi + qn)]
    if not back_faces:
        order = [k for k in order if front[k]]

    def cb_shell(k, w0, w1, w2, ys, xs):
        c = _sample(tex, tuv[k], w0, w1, w2)
        i0, i1, i2 = tri[k]
        s = w0 * sh[i0] + w1 * sh[i1] + w2 * sh[i2]
        if not front[k]:
            s = s * 0.8
        keep = c[:, 3] >= 0.1
        return c[:, :3] * s[:, None], c[:, 3], keep
    _raster(img, zbuf, P, D, tri, cb_shell, order=order)

    # 3. sheen: big soft top highlight + ground-bounce light on the bulge
    #    (entityTranslucentCull + 1x1 white texture, colour/alpha per vertex)
    if sheen:
        sa, scol = sheen_alpha(spos, snrm)
        sa = sa * min(1.0, light * 1.25)

        def cb_sheen(k, w0, w1, w2, ys, xs):
            i0, i1, i2 = tri[k]
            a = w0 * sa[i0] + w1 * sa[i1] + w2 * sa[i2]
            rgb = (w0[:, None] * scol[i0] + w1[:, None] * scol[i1] + w2[:, None] * scol[i2]) * light ** 0.5
            return rgb, a, a > 0.003
        _raster(img, zbuf, P, D, tri, cb_sheen, order=[k for k in order if front[k]])

    # 4. vector face wrapped onto the deformed front
    if frame.face is not None:
        draw_face_on_body(cam, img, frame, light)

    # 5. halo: RenderType.eyes, additive, full-bright: shell pushed out 0.5 along the normals
    if halo and htex is not None:
        hp = spos + snrm * HALO_OUT
        P, D = proj(hp)
        hk = halo_rim(snrm, cam.o)
        halo_uv = halo_uvs(sb)

        def cb_halo(k, w0, w1, w2, ys, xs):
            u, v = halo_uv[k % len(sb.quads)]
            c = htex[int(v), int(u), :3]                  # one glow colour per face (60 % ring texel)
            i0, i1, i2 = tri[k]
            f = w0 * hk[i0] + w1 * hk[i1] + w2 * hk[i2]
            return c[None, :] * f[:, None], None, None
        _raster_add(img, zbuf, P, D, tri, cb_halo, [k for k in range(len(tri)) if front[k]])

    if wire:
        draw_wire(cam, img, spos + lift, sb.quads, front_only=True)
    return np.clip(img, 0, 1)


def _raster_add(img, zbuf, P, D, tris, cb, order):
    H, W = img.shape[:2]
    acc = np.zeros_like(img)
    tmp = np.zeros((H, W, 3), np.float32)

    def cb2(k, w0, w1, w2, ys, xs):
        rgb, _, _ = cb(k, w0, w1, w2, ys, xs)
        tmp[ys, xs] = np.maximum(tmp[ys, xs], rgb)   # one halo sheet per pixel (no double add on seams)
        return None
    _raster(acc, zbuf, P, D, tris, cb2, order=order)
    img += tmp


HALO_OUT = 0.5         # halo sheet = shell pushed out 0.5 px along the normals (13x13x13 like before)


def halo_uvs(bm: BaseMesh):
    """Mesh halo: every quad samples the middle texel of its face's top ring in pink_slime_halo.png
    (the 60 % glow colour); the shape of the glow comes from halo_rim(), not from the texture."""
    fr = BA.SHELL_FRAME if bm.part == "shell" else BA.CORE_FRAME
    n = 12 if bm.part == "shell" else 8
    return np.array([(fr[d][0] + n // 2 + 0.5, fr[d][1] + 0.5) for d in bm.qdir])


def contain_core(cpos, spos, top_gap=CORE_TOP_GAP, side_gap=CORE_SIDE_GAP):
    """The lagging core must stay inside the jelly: if its top (or side) gets closer than the gap
    to the shell's, squeeze it (y about the ground, x/z about the axis)."""
    cpos = cpos.copy()
    st, ct = spos[:, 1].max(), cpos[:, 1].max()
    if ct > st - top_gap:
        cpos[:, 1] *= (st - top_gap) / ct
    sr = np.hypot(spos[:, 0], spos[:, 2]).max()
    cr = np.hypot(cpos[:, 0], cpos[:, 2]).max()
    if cr > sr - side_gap:
        cpos[:, [0, 2]] *= (sr - side_gap) / cr
    return cpos


def halo_rim(nrm, to_cam):
    """Per-vertex halo strength: the glow gathers on the silhouette (Fresnel-like), so the old cube
    edges painted in pink_slime_halo.png do not show up as bright bars across the rounded body."""
    c = np.abs(nrm @ np.asarray(to_cam, float))
    return np.clip(0.15 + 1.5 * (1.0 - c) ** 1.5, 0, 1.3).astype(np.float32)


def sheen_alpha(pos, nrm):
    h = np.clip(pos[:, 1] / BODY_H, 0, 1)
    gloss = SHEEN_A * smoothstep(0.55, 0.97, nrm @ SHEEN_DIR)
    bounce = BOUNCE_A * np.clip(1 - np.abs(nrm[:, 1] + 0.12) / 0.3, 0, 1) * (h < 0.35) \
        * np.clip(-(nrm @ np.array([0.0, 0.0, 1.0])) + 0.3, 0, 1)
    hl = np.array(BA.hexrgb(BA.SL["hl"]), np.float32) / 255
    l1 = np.array(BA.hexrgb(BA.SL["l2"]), np.float32) / 255
    a = gloss + bounce
    t = (bounce / np.maximum(a, 1e-6))[:, None]
    col = hl[None] * (1 - t) + l1[None] * t
    return np.clip(a, 0, 0.9).astype(np.float32), col.astype(np.float32)


def draw_face_on_body(cam, img, frame: Frame, light, pal=None):
    """pal: face.feral_palette(species colour) for the feral glow (None = pink)."""
    bp = frame.shell
    # facing: fade the face out when the front turns away (side views)
    pc, n = face_surface(np.array([0.0]), np.array([0.0]), bp)
    vis = float(smoothstep(0.08, 0.3, -(n[0] @ cam.f)))
    if vis <= 0:
        return
    quads = F.build_face(frame.face, pal=pal).quads
    k = SHADE_FRONT * light
    lit = []
    for layer, vs in quads:
        kk = 1.0 if layer in F.EMISSIVE else k     # glint + feral glow rings: FULL_BRIGHT
        lit.append((layer, [(v[0], v[1], v[2] * kk, v[3] * kk, v[4] * kk, v[5] * vis) for v in vs]))
    # map every face vertex onto the deformed front surface (vectorised, then looked up)
    xs = np.array([v[0] for _, vs in lit for v in vs])
    ys = np.array([v[1] for _, vs in lit for v in vs])
    ls = np.array([layer for layer, vs in lit for _ in vs])
    pts, _ = face_surface(xs, ys, bp, dz=F.FACE_Z + ls * F.LAYER_DZ)
    pts = pts + np.array([0.0, frame.alt, 0.0])
    scr = _proj_many(cam, pts)
    it = iter(scr)
    lut = {}
    for layer, vs in lit:
        for v in vs:
            lut[(v[0], v[1], layer)] = tuple(next(it))
    H, W = img.shape[:2]
    f = F.raster(lit, lambda x, y, layer: lut[(x, y, layer)], W, H, 2)
    img[:] = f[..., :3] + img * (1 - f[..., 3:4])


SHADE_FRONT = 0.9


def _proj_many(cam, pts):
    q = pts - cam.c
    return np.stack([cam.size[0] / 2 + (q @ cam.r) * cam.scale, cam.size[1] / 2 - (q @ cam.u) * cam.scale], 1)


def draw_wire(cam, img, pos, quads, front_only=True, col=(1, 1, 1), alpha=0.55):
    from PIL import Image, ImageDraw
    H, W = img.shape[:2]
    P = _proj_many(cam, pos)
    D = (pos - cam.c) @ cam.f
    lay = Image.new("L", (W, H), 0)
    dr = ImageDraw.Draw(lay)
    for q in quads:
        a, b, c = pos[q[0]], pos[q[1]], pos[q[2]]
        if front_only and np.cross(b - a, c - a) @ cam.o >= 0:
            continue
        dr.line([tuple(P[i]) for i in list(q) + [q[0]]], fill=255, width=max(1, int(cam.scale / 30)))
    m = np.asarray(lay, np.float32)[..., None] / 255 * alpha
    img[:] = img * (1 - m) + np.array(col, np.float32) * m


def to_image(img, out_size):
    from PIL import Image
    im = Image.fromarray((np.clip(img, 0, 1) * 255 + 0.5).astype(np.uint8), "RGB")
    return im.resize(out_size, Image.Resampling.BOX)


def rest_frame(face="neutral") -> Frame:
    a = BodyAnim()
    for _ in range(3):
        a.step(0.05)
    a.t = 0.0
    return Frame(a.shell(), replace(a.core(), t=0.0), 0.0, F.PRESETS[face][2] if face else None)


if __name__ == "__main__":
    for part in ("shell", "core"):
        bm = build_base(part)
        n = vertex_normals(bm.pos, bm.quads)
        ctr = np.array([0, 6 if part == "shell" else 5, 0])
        out = ((bm.pos - ctr) * n).sum(1)
        print(f"{part}: vertices {len(bm.pos)} (welded), quads {len(bm.quads)}, "
              f"outward normals {np.mean(out > 0) * 100:.0f}%, "
              f"uv range {bm.uv.min():.1f}..{bm.uv.max():.1f}")
    p = deform(base("shell").pos, BodyParams())
    print("rest: height %.2f, max half-width %.2f, at y %.2f" % (p[:, 1].max(), np.abs(p[:, 0]).max(),
                                                              p[np.argmax(np.abs(p[:, 0])), 1]))
