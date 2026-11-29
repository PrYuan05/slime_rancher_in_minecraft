"""Parametric vector slime face (spec §2.6) -- Python reference implementation.

This file mirrors what examples/SlimeFace.java does in Minecraft:

  * build_face(params) turns a FaceParams into a list of QUADS (4 vertices each,
    triangles are emitted as quads whose last vertex repeats -- the same thing the
    Java code has to do because RenderType.entityTranslucent uses QUADS mode).
    Every vertex = (x, y, r, g, b, a) in face space: model pixels, origin at the
    centre of the shell's front face, x to the viewer's right, y up.
    Every quad also carries a layer index; layer k sits FACE_Z + k * LAYER_DZ in
    front of the shell (Minecraft sorts translucent quads by distance, so the
    layers must not be coplanar or blush/mouth/eyes/glint could swap order).
  * every shape gets a FEATHER ring: a strip just outside its outline whose inner
    vertices have the shape's alpha and outer vertices alpha 0 -> soft,
    anti-aliased edges at any distance.
  * raster(quads, to_screen, w, h, ss) is a tiny supersampled triangle rasteriser
    (vertex colours interpolated, src-over blending in submission order, then
    box-downsampled) used only for previews.

Run `python3 -I face.py` for a quick self-test image (face_selftest.png next to
this file) and the quad count of every preset.
"""
from __future__ import annotations

import math
from dataclasses import dataclass, fields, replace

import numpy as np

# ---------------------------------------------------------------------------
# constants (keep in sync with SlimeFace.java)
# ---------------------------------------------------------------------------
FEATHER = 0.08       # anti-alias ring width (model px); the features are small
BLUSH_FEATHER = 0.4  # blush is meant to be soft
FACE_Z = 0.02        # distance in front of the shell front face
LAYER_DZ = 0.002     # extra offset per layer (see module doc)
SEG_EYE = 12         # columns per eye dot  -> 24 outline segments
SEG_MOUTH = 16       # segments along the mouth
SEG_CAP = 6          # segments per round (half-disc) cap

INK = (0x1A, 0x0A, 0x10)         # eyes + closed mouth line (near-black red-brown)
MOUTH_IN = (0x5A, 0x0F, 0x24)    # inside of the open "O" mouth
MOUTH_RIM = (0x3A, 0x08, 0x18)   # rim of the open mouth
TONGUE = (0xFF, 0x5E, 0x8E)      # tongue
GLINT = (0xFF, 0xFF, 0xFF)       # minuscule eye glint (alpha 0.8)
TOOTH = (0xFF, 0xF3, 0xF6)       # fangs (teeth param; not used by a preset any more)
BLUSH = (0xFF, 0x8F, 0xB8)       # lighter pink on the hot-pink body, alpha blush * 0.6

# feral (spec 2.6.1 `feral` / `shade`): the dot eye morphs into a glowing half-moon under an angry lid
FERAL_RX, FERAL_RY = 1.6, 1.35     # glowing eye ellipse = eyeR x these (the dot is 1 x 1.15)
LID_K = 0.9          # lid slope: rises 0.9 per model px towards the OUTER corner ("\ /" frown)
LID_D = 0.0          # lid height above the eye centre at full feral, x ry
RIM = 0.06           # dark frame left visible along the lid (the glow rings are cut this much lower)
FOCUS_IN, FOCUS_DOWN = 0.3, 0.22   # ring centre: 0.3 rx towards the inner corner, 0.22 ry under the lid
# glow rings, outside -> in: (scale about the ring centre, palette colour)
RINGS = ((0.88, "pale"), (0.7, "ring"), (0.6, "core"), (0.38, "ring2"), (0.26, "core"))
SEG_RING = 10        # samples across a ring (lod: 5)
SMOKE_RX, SMOKE_RY = 1.1, 0.85     # smoky frame around the eye (feathered, translucent)
SMOKE_DX, SMOKE_DY = 0.35, 0.18    # its centre: towards the outer corner (x rx) and up (model px)
WISP, WISP_W = 0.8, 0.2            # pointed wisp above the outer corner: + WISP x radius, angular width (rad)
WISP_ANG = 2 * math.pi * 5 / 28     # wisp direction (= sample 5 of SEG_SMOKE 28, so the tip is a vertex)
SMOKE_A, SMOKE_EDGE_A = 0.95, 0.5  # smoke alpha at the centre / on the outline, then feathered to 0
SMOKE_FEATHER = 0.3
SEG_SMOKE = 28
LASH_W = 0.06
# lashes in eye-local units: start (x rx outward, x ry up) then bezier control + end offsets (model px)
LASHES = (((0.9, -0.4), (0.35, -0.1), (0.6, -0.02)),
          ((-1.0, None), (-0.25, -0.05), (-0.45, -0.02)))   # None: start at the inner tip of the eye
SHADE_X, SHADE_Y = 0.0, -1.3      # face darkening: soft dark ellipse behind the features
SHADE_RX, SHADE_RY = 5.6, 5.0
SHADE_A = 0.62
SHADE_RINGS, SEG_SHADE = 6, 32    # fine tessellation: the big quads must hug the curved front
WAVE_A = 0.09        # mouthWave: sine wiggle amplitude, x mouth width
BISECT = 30

L_SHADE, L_BLUSH, L_MOUTH, L_TONGUE, L_LINE, L_SMOKE, L_EYE = range(7)
L_RING0 = 7                                   # one layer per glow ring (they are nested, order matters)
L_GLINT = L_RING0 + len(RINGS)
EMISSIVE = frozenset(range(L_RING0, L_GLINT + 1))   # FULL_BRIGHT: the glow rings and the glint


def iround(v):
    """Math.round() semantics (Python's round() is banker's rounding)."""
    return int(math.floor(v + 0.5))


def clamp(v, lo=0.0, hi=1.0):
    return lo if v < lo else hi if v > hi else v


def lerp3(a, b, t):
    return tuple(x + (y - x) * t for x, y in zip(a, b))


def smooth01(t):
    t = clamp(t)
    return t * t * (3 - 2 * t)


# ---------------------------------------------------------------------------
# feral palette: pink reference, other species get the same colours hue-rotated
# ---------------------------------------------------------------------------
def rgb_to_hsv(c):
    r, g, b = (v / 255 for v in c)
    mx, mn = max(r, g, b), min(r, g, b)
    d = mx - mn
    if d <= 0:
        h = 0.0
    elif mx == r:
        h = ((g - b) / d) % 6
    elif mx == g:
        h = (b - r) / d + 2
    else:
        h = (r - g) / d + 4
    return h * 60, (d / mx if mx > 0 else 0.0), mx


def hsv_to_rgb(h, s, v):
    h = (h % 360) / 60
    c = v * s
    x = c * (1 - abs(h % 2 - 1))
    i = int(math.floor(h)) % 6
    r, g, b = ((c, x, 0), (x, c, 0), (0, c, x), (0, x, c), (x, 0, c), (c, 0, x))[i]
    m = v - c
    return ((r + m) * 255, (g + m) * 255, (b + m) * 255)


PINK_BODY = (0xFF, 0x2F, 0x78)
PINK_FERAL = {               # the SR2 feral pink slime (references/sr2_feral.png)
    "frame": (0x1A, 0x06, 0x10),   # eye rim, smoke, lashes: near-black maroon
    "core":  (0xFF, 0xF3, 0xF6),   # white-hot centre and inner band
    "pale":  (0xFF, 0xB8, 0xC8),   # outer glow band
    "ring":  (0xE8, 0x20, 0x3C),   # red ring
    "ring2": (0xB0, 0x10, 0x2A),   # deeper inner red ring
    "mouth": (0x6A, 0x08, 0x1C),   # thin wavy frown
    "shade": (0x3A, 0x04, 0x18),   # face darkening
}


def feral_palette(body=PINK_BODY):
    """Feral colours for a species: the pink reference rotated by (species hue - pink hue).
    Saturation and value stay, so every slime keeps the dark frame + white core and gets its own
    tinted ring (honey: orange-red, puddle: blue ...)."""
    dh = rgb_to_hsv(body)[0] - rgb_to_hsv(PINK_BODY)[0]
    out = {}
    for k, c in PINK_FERAL.items():
        h, s_, v = rgb_to_hsv(c)
        out[k] = tuple(c) if dh == 0 else hsv_to_rgb(h + dh, s_, v)
    return out


# ---------------------------------------------------------------------------
# parameters + presets (spec 2.6.1 / 2.6.2)
# ---------------------------------------------------------------------------
@dataclass(frozen=True)
class FaceParams:
    eyeR: float = 0.5
    eyeOpen: float = 1.0
    eyeArc: float = 0.0
    eyeGap: float = 5.6
    eyeY: float = 0.8
    glint: float = 0.3
    lookX: float = 0.0
    lookY: float = 0.0
    mouthX: float = 1.3
    mouthY: float = -0.6
    mouthW: float = 1.4
    mouthCurve: float = 0.6
    mouthTilt: float = 0.35
    mouthOpen: float = 0.0
    tongue: float = 0.0
    teeth: float = 0.0
    blush: float = 0.0
    lineW: float = 0.22
    feral: float = 0.0       # 0 dot eyes .. 1 angry glowing half-moon eyes (+ smoke, lashes, dark-red mouth)
    shade: float = 0.0       # 0 .. 1 soft dark-maroon darkening of the middle / lower face
    mouthWave: float = 0.0   # 0 .. 1 sine wiggle of the mouth line ("~")

    def lerp(self, o: "FaceParams", t: float) -> "FaceParams":
        return FaceParams(*[getattr(self, f.name) + (getattr(o, f.name) - getattr(self, f.name)) * t
                            for f in fields(self)])

    @staticmethod
    def blend(weighted):
        """Mixed expressions: sum(w_i * p_i) / sum(w_i)."""
        tot = sum(w for w, _ in weighted)
        return FaceParams(*[sum(w * getattr(p, f.name) for w, p in weighted) / tot
                            for f in fields(FaceParams)])


N = FaceParams()  # neutral = the SR2 smirk
PRESETS = {
    # id: (zh, en, params)   -- table in spec 2.6.2 lists exactly these overrides
    "neutral":   ("平常", "neutral",   N),
    "happy":     ("開心", "happy",     replace(N, mouthW=1.8, mouthCurve=0.9, mouthTilt=0.4, eyeOpen=0.15, eyeArc=0.8)),
    "excited":   ("興奮", "excited",   replace(N, mouthOpen=0.9, mouthW=3.2, mouthX=0.0, tongue=0.6)),
    "hungry":    ("飢餓", "hungry",    replace(N, mouthOpen=0.35, mouthW=1.8, mouthX=0.4, tongue=0.8, lookY=-0.5)),
    "feeding":   ("進食", "feeding",   replace(N, mouthOpen=1.0, mouthW=3.8, mouthX=0.0, tongue=0.4, eyeOpen=0.2,
                                               eyeArc=0.8)),
    "surprised": ("驚訝", "surprised", replace(N, mouthOpen=0.9, mouthW=1.3, mouthX=0.2, eyeR=0.6)),
    "shy":       ("害羞", "shy",       replace(N, blush=0.8, mouthW=1.0, mouthCurve=0.5, lookX=0.6, lookY=-0.3)),
    "agitated":  ("煩躁", "agitated",  replace(N, mouthCurve=-0.6, mouthTilt=-0.3, mouthW=1.6, eyeR=0.45)),
    "sleeping":  ("睡覺", "sleeping",  replace(N, eyeOpen=0.0, eyeArc=-0.8, mouthW=1.0, mouthCurve=0.2)),
    "feral":     ("野化", "feral",     replace(N, feral=1.0, shade=0.85, glint=0.0, eyeGap=6.0, eyeY=0.9,
                                               mouthX=-0.3, mouthY=-0.9, mouthW=2.1, mouthCurve=-0.25,
                                               mouthTilt=-0.35, mouthWave=0.7, lineW=0.2)),
}


# ---------------------------------------------------------------------------
# geometry primitives
# ---------------------------------------------------------------------------
class Mesh:
    def __init__(self):
        self.quads = []  # (layer, [(x, y, r, g, b, a)] * 4)

    def quad(self, layer, v0, v1, v2, v3):
        self.quads.append((layer, (v0, v1, v2, v3)))

    def tri(self, layer, v0, v1, v2):
        self.quad(layer, v0, v1, v2, v2)  # degenerate quad = triangle

    @property
    def vertex_count(self):
        return 4 * len(self.quads)


def V(p, col, a):
    return (p[0], p[1], col[0] / 255, col[1] / 255, col[2] / 255, a)


def _signed_area(pts):
    s = 0.0
    for i in range(len(pts)):
        x0, y0 = pts[i]
        x1, y1 = pts[(i + 1) % len(pts)]
        s += x0 * y1 - x1 * y0
    return s / 2


def feather(m, layer, outline, col, alpha, width=FEATHER):
    """Ring of quads outside a closed outline: inner edge = alpha, outer edge = 0."""
    n = len(outline)
    if n < 3 or alpha <= 0:
        return
    sgn = 1.0 if _signed_area(outline) > 0 else -1.0  # CCW -> outward normal = (dy, -dx)
    outer = []
    for i in range(n):
        p = outline[i]
        # previous / next DISTINCT points (strips may contain repeated points)
        j = (i - 1) % n
        while j != i and _d2(outline[j], p) < 1e-10:
            j = (j - 1) % n
        k = (i + 1) % n
        while k != i and _d2(outline[k], p) < 1e-10:
            k = (k + 1) % n
        e1 = _norm((p[0] - outline[j][0], p[1] - outline[j][1]))
        e2 = _norm((outline[k][0] - p[0], outline[k][1] - p[1]))
        n1 = (e1[1] * sgn, -e1[0] * sgn)
        n2 = (e2[1] * sgn, -e2[0] * sgn)
        nm = _norm((n1[0] + n2[0], n1[1] + n2[1]))
        miter = 1.0 / max(0.5, nm[0] * n2[0] + nm[1] * n2[1])
        outer.append((p[0] + nm[0] * width * miter, p[1] + nm[1] * width * miter))
    for i in range(n):
        i2 = (i + 1) % n
        m.quad(layer, V(outline[i], col, alpha), V(outline[i2], col, alpha),
               V(outer[i2], col, 0.0), V(outer[i], col, 0.0))


def _d2(a, b):
    return (a[0] - b[0]) ** 2 + (a[1] - b[1]) ** 2


def _norm(v):
    L = math.hypot(v[0], v[1])
    return (v[0] / L, v[1] / L) if L > 1e-12 else (0.0, 0.0)


def ellipse(m, layer, c, rx, ry, col, alpha, seg=24, feather_w=FEATHER):
    """Triangle fan + feather ring."""
    if alpha <= 0 or rx <= 1e-4 or ry <= 1e-4:
        return
    pts = [(c[0] + rx * math.cos(2 * math.pi * i / seg), c[1] + ry * math.sin(2 * math.pi * i / seg))
           for i in range(seg)]
    for i in range(seg):
        m.tri(layer, V(c, col, alpha), V(pts[i], col, alpha), V(pts[(i + 1) % seg], col, alpha))
    feather(m, layer, pts, col, alpha, feather_w)


def bez(p0, p1, p2, t):
    """Point on a quadratic Bezier."""
    u = 1 - t
    return (u * u * p0[0] + 2 * u * t * p1[0] + t * t * p2[0],
            u * u * p0[1] + 2 * u * t * p1[1] + t * t * p2[1])


def stroke(m, layer, pts, width, col, alpha, cap_seg=SEG_CAP):
    """Thick polyline with round caps (triangle strip + two half-disc fans) + feather."""
    if alpha <= 0 or len(pts) < 2:
        return
    h = width / 2
    nrm = []
    for i in range(len(pts)):
        a = pts[max(i - 1, 0)]
        b = pts[min(i + 1, len(pts) - 1)]
        t = _norm((b[0] - a[0], b[1] - a[1]))
        nrm.append((-t[1], t[0]))
    L = [(p[0] + n[0] * h, p[1] + n[1] * h) for p, n in zip(pts, nrm)]
    R = [(p[0] - n[0] * h, p[1] - n[1] * h) for p, n in zip(pts, nrm)]
    for i in range(len(pts) - 1):
        m.quad(layer, V(L[i], col, alpha), V(L[i + 1], col, alpha), V(R[i + 1], col, alpha), V(R[i], col, alpha))

    def cap(c, n, sign):
        # half disc from +n round to -n, bulging along sign * tangent
        ang0 = math.atan2(n[1], n[0])
        arc = [(c[0] + h * math.cos(ang0 + sign * math.pi * k / cap_seg),
                c[1] + h * math.sin(ang0 + sign * math.pi * k / cap_seg)) for k in range(cap_seg + 1)]
        for k in range(cap_seg):
            m.tri(layer, V(c, col, alpha), V(arc[k], col, alpha), V(arc[k + 1], col, alpha))
        return arc

    end = cap(pts[-1], nrm[-1], -1)    # L[-1] -> R[-1] through the forward side
    start = cap(pts[0], nrm[0], +1)    # L[0]  -> R[0]  through the backward side
    outline = L + end[1:-1] + R[::-1] + start[::-1][1:-1]
    feather(m, layer, outline, col, alpha)


def fill_between(m, layer, top, bot, col, alpha):
    """Fill the region between two polylines sampled at the same parameters."""
    if alpha <= 0:
        return
    for i in range(len(top) - 1):
        m.quad(layer, V(top[i], col, alpha), V(top[i + 1], col, alpha), V(bot[i + 1], col, alpha), V(bot[i], col, alpha))
    feather(m, layer, top + bot[::-1], col, alpha)


def blob(m, layer, c, pts, col, a_c, a_e, feather_w):
    """Fan with a radial alpha gradient (centre a_c, outline a_e) + feather ring to 0 (smoke)."""
    if a_c <= 0 and a_e <= 0:
        return
    n = len(pts)
    for i in range(n):
        m.tri(layer, V(c, col, a_c), V(pts[i], col, a_e), V(pts[(i + 1) % n], col, a_e))
    feather(m, layer, pts, col, a_e, feather_w)


def soft_disc(m, layer, c, rx, ry, col, alpha, rings, seg):
    """Big feathered ellipse: alpha * (1 - smoothstep(0.3, 1, r)) over `rings` concentric bands
    (fine tessellation so the quads follow the curved shell front)."""
    if alpha <= 0:
        return
    def a_of(r):
        t = clamp((r - 0.3) / 0.7)
        return alpha * (1 - t * t * (3 - 2 * t))
    def pt(r, i):
        a = 2 * math.pi * i / seg
        return (c[0] + rx * r * math.cos(a), c[1] + ry * r * math.sin(a))
    r1 = 1 / rings
    for i in range(seg):
        m.tri(layer, V(c, col, a_of(0)), V(pt(r1, i), col, a_of(r1)), V(pt(r1, i + 1), col, a_of(r1)))
    for k in range(1, rings):
        r0, r1 = k / rings, (k + 1) / rings
        for i in range(seg):
            m.quad(layer, V(pt(r0, i), col, a_of(r0)), V(pt(r1, i), col, a_of(r1)),
                   V(pt(r1, i + 1), col, a_of(r1)), V(pt(r0, i + 1), col, a_of(r0)))


def lidded(x, top, bot, lid, w, side, n):
    """Region between top(u) and bot(u), u in [-1, 1], cut from above by the line lid(x) with
    weight w (0 = no cut).  Returns (top points, bottom points) for fill_between.

    The shape is sampled over v in [v_in, 1], u = side * v (v = 1 is the OUTER end): v_in is where
    the lid meets the bottom curve (the pointed inner corner), found by bisection, and the sample
    nearest to the lid / top crossing is moved onto it so the outer-top corner stays sharp."""
    def teff(u):
        t = top(u)
        return t + (min(t, lid(x(u))) - t) * w

    def D(v):
        u = side * v
        return teff(u) - bot(u)

    v_in = -1.0
    if D(-1.0) < 0 and D(0.0) > 0:
        lo, hi = -1.0, 0.0
        for _ in range(BISECT):
            mid = (lo + hi) / 2
            if D(mid) > 0:
                hi = mid
            else:
                lo = mid
        v_in = hi
    vs = [v_in + (1 - v_in) * (1 - math.cos(math.pi * i / n)) / 2 for i in range(n + 1)]
    vs[0], vs[n] = v_in, 1.0                     # exact ends (the outer tip must be a duplicate point)
    if w > 0:
        def K(v):
            u = side * v
            return lid(x(u)) - top(u)
        ks = [K(v) for v in vs]
        orig = list(vs)
        for i in range(1, n + 1):
            if (ks[i - 1] < 0) != (ks[i] < 0):
                lo, hi = orig[i - 1], orig[i]
                for _ in range(BISECT):
                    mid = (lo + hi) / 2
                    if (K(mid) < 0) == (ks[i - 1] < 0):
                        lo = mid
                    else:
                        hi = mid
                vk = (lo + hi) / 2
                j = i - 1 if vk - orig[i - 1] < orig[i] - vk else i
                if 0 < j < n:
                    vs[j] = vk
    T, Bt = [], []
    for v in vs:
        u = side * v
        xx, b = x(u), bot(u)
        T.append((xx, max(b, teff(u))))
        Bt.append((xx, b))
    return T, Bt


# ---------------------------------------------------------------------------
# the face
# ---------------------------------------------------------------------------
class Eye:
    """A small dot that closes CONTINUOUSLY into a short arc band (no cross-fade).

    The eye is the region between top(u) and bottom(u), u in [-1, 1] across its width.
    feral > 0 grows the dot into a slightly bigger ellipse and lowers an angry lid line(x) onto it
    (inner corner low, outer corner high); at feral 0 the lid is far above the dot (no effect)."""

    def __init__(self, p: FaceParams, side: int):
        op = clamp(p.eyeOpen)
        c = clamp((0.6 - op) / 0.6)
        self.close = c * c * (3 - 2 * c)                   # 0 open dot .. 1 closed arc
        self.fe = fe = smooth01(p.feral)
        self.side = side
        self.rx = p.eyeR * (1 + (FERAL_RX - 1) * fe)
        ry0 = p.eyeR * (1.15 + (FERAL_RY - 1.15) * fe)     # slightly tall dot ...
        self.ry = ry0 * op                                  # ... squashes while blinking
        self.aw = self.rx * (1 + 0.7 * self.close)         # the closed arc is a bit wider than the dot
        self.cx = side * p.eyeGap / 2 + p.lookX * 0.4
        self.cy = p.eyeY + p.lookY * 0.4
        self.arc = max(-1.0, min(1.0, p.eyeArc))
        self.hl = p.lineW / 2
        d0 = ry0 + 2 * self.rx + 0.2                        # clears the dot and the closed arc
        self.fl = smooth01(p.feral / 0.6)                  # the lid comes down first ...
        self.fr = smooth01((p.feral - 0.15) / 0.85)        # ... then the glow rings grow
        self.lid_d = d0 + (LID_D * ry0 - d0) * self.fl     # lid height above the centre
        self.lid_w = 1 - self.close                        # a closed eye is not cut

    def x(self, u):
        return self.cx + self.aw * u

    def lid(self, x):
        return self.cy + self.lid_d + LID_K * self.side * (x - self.cx)

    def _band(self, u):
        e = math.sqrt(max(0.0, 1 - u * u))
        mid = self.cy + self.arc * 0.8 * self.rx * ((1 - u * u) - 0.5)   # "^" for arc > 0, "‿" for arc < 0
        hw = self.hl * (0.45 + 0.55 * math.sqrt(e))
        return e, mid, hw

    def top(self, u):
        e, mid, hw = self._band(u)
        t = self.cy + self.ry * e
        return t + (mid + hw - t) * self.close

    def bottom(self, u):
        e, mid, hw = self._band(u)
        b = self.cy - self.ry * e
        return b + (mid - hw - b) * self.close


def build_face(p: FaceParams, lod: bool = False, pal=None) -> Mesh:
    """pal = feral_palette(species body colour); None = the pink slime."""
    m = Mesh()
    pal = pal or PINK_FERAL
    seg_eye = 6 if lod else SEG_EYE
    seg_mouth = 6 if lod else SEG_MOUTH

    # ---- shade: soft dark-maroon darkening of the middle / lower face (feral) -----------
    if p.shade > 0.005:
        soft_disc(m, L_SHADE, (SHADE_X, SHADE_Y), SHADE_RX, SHADE_RY, pal["shade"], SHADE_A * clamp(p.shade),
                  3 if lod else SHADE_RINGS, 16 if lod else SEG_SHADE)

    # ---- blush (shy only) ----------------------------------------------------
    if p.blush > 0.01:
        for s in (-1, 1):
            c = (s * (p.eyeGap / 2 + 0.2), p.eyeY - 0.85)
            ellipse(m, L_BLUSH, c, 0.75, 0.32, BLUSH, clamp(p.blush) * 0.6, seg=12 if lod else 20,
                    feather_w=BLUSH_FEATHER)

    # ---- mouth: smirk line that opens into an "O" --------------------------------
    w = p.mouthW
    op = clamp(p.mouthOpen)
    cx = p.mouthX + p.lookX * 0.2
    cy = p.mouthY + p.lookY * 0.15
    curve = max(-1.0, min(1.0, p.mouthCurve)) * (1 - 0.75 * op)   # an O is round, not curved
    tilt = max(-1.0, min(1.0, p.mouthTilt)) * (1 - 0.75 * op)
    sag = 0.3 * w * curve                                          # middle sits sag/2 below the corners
    P0 = (cx - w / 2, cy + sag / 2 - tilt * w * 0.15)              # tilt > 0: right corner higher (smirk)
    P2 = (cx + w / 2, cy + sag / 2 + tilt * w * 0.15)
    P1 = (cx, cy - sag * 1.5)
    ts = [(1 - math.cos(math.pi * i / seg_mouth)) / 2 for i in range(seg_mouth + 1)]  # denser at the corners
    base = [bez(P0, P1, P2, t) for t in ts]
    wave = clamp(p.mouthWave) * WAVE_A * w * (1 - 0.75 * op)                   # feral "~" wiggle
    if wave > 0:
        base = [(x, y + wave * math.sin(2 * math.pi * t)) for (x, y), t in zip(base, ts)]
    rim = lerp3(lerp3(INK, pal["mouth"], clamp(p.feral)), MOUTH_RIM, clamp(op / 0.3))
    upper = base
    if op > 0.005:
        H = 0.85 * w * op                                          # O height ~ 0.85 x width
        prof = [2 * math.sqrt(max(0.0, t * (1 - t))) for t in ts]  # ellipse profile: round corners
        upper = [(x, y + 0.42 * H * k) for (x, y), k in zip(base, prof)]
        lower = [(x, y - 0.58 * H * k) for (x, y), k in zip(base, prof)]
        fill_between(m, L_MOUTH, upper, lower, MOUTH_IN, 1.0)
        tg = clamp(p.tongue)
        if tg > 0.01:                                              # lighter pink dome at the bottom
            i0, i1 = iround(seg_mouth * 0.2), iround(seg_mouth * 0.8)
            mid = seg_mouth // 2
            bottom = lower[mid][1] + p.lineW * 0.4
            height = tg * 0.5 * (upper[mid][1] - lower[mid][1])
            half = (lower[i1][0] - lower[i0][0]) / 2
            tb, tt = [], []
            for i in range(i0, i1 + 1):
                x, yl = lower[i]
                s_ = (x - lower[mid][0]) / half
                y0 = yl + p.lineW * 0.4                            # sits on the lower rim
                dome = bottom + height * math.sqrt(max(0.0, 1 - s_ * s_))
                yt = min(dome, upper[i][1] - p.lineW * 0.5)
                tb.append((x, y0))
                tt.append((x, max(y0, yt)))
            fill_between(m, L_TONGUE, tt, tb, TONGUE, 1.0)
        th = clamp(p.teeth)
        if th > 0.01:                                              # feral: 4 small fangs on the upper rim
            for tpar in (0.22, 0.4, 0.6, 0.78):
                i = iround(seg_mouth * tpar)
                x, y = upper[i]
                y -= p.lineW * 0.3
                d = upper[i][1] - lower[i][1]
                hw = 0.16 * th
                tip = (x, y - min(0.5 * th, d * 0.4))
                m.tri(L_LINE, V((x - hw, y), TOOTH, 1.0), V((x + hw, y), TOOTH, 1.0), V(tip, TOOTH, 1.0))
                feather(m, L_LINE, [(x - hw, y), tip, (x + hw, y)], TOOTH, 1.0, FEATHER * 0.7)
        stroke(m, L_LINE, lower, p.lineW, rim, clamp(op / 0.1))
    stroke(m, L_LINE, upper, p.lineW, rim, 1.0)

    # ---- eyes: tiny dots + minuscule glint; feral: angry glowing half-moons ------------
    op = clamp(p.eyeOpen)
    for side in (-1, 1):
        e = Eye(p, side)
        fe = e.fe
        frame = lerp3(INK, pal["frame"], fe)
        top, bot = lidded(e.x, e.top, e.bottom, e.lid, e.lid_w if fe > 0 else 0.0, side, seg_eye)
        if fe > 0.001:
            # smoky dark frame: grows out of the dot, pointed wisp above the outer corner
            ry0 = p.eyeR * 1.15
            sc = (e.cx + side * SMOKE_DX * e.rx * fe, e.cy + SMOKE_DY * fe)
            Rx = e.rx + (SMOKE_RX - e.rx) * fe
            Ry = ry0 + (SMOKE_RY - ry0) * fe
            ns = 14 if lod else SEG_SMOKE
            pts = []
            for i in range(ns):
                a = 2 * math.pi * i / ns
                d = (a - WISP_ANG + math.pi) % (2 * math.pi) - math.pi
                k = 1 + WISP * fe * math.exp(-abs(d) / WISP_W)
                pts.append((sc[0] + side * Rx * math.cos(a) * k, sc[1] + Ry * math.sin(a) * k))
            blob(m, L_SMOKE, sc, pts, pal["frame"], SMOKE_A * fe, SMOKE_EDGE_A * fe, SMOKE_FEATHER)
        fill_between(m, L_EYE, top, bot, frame, 1.0)
        if fe > 0.02:
            # thin lashes sticking out sideways (grow with feral)
            la = 0.8 * clamp(fe / 0.3)
            for st, c1, c2 in LASHES:
                s0 = top[0] if st[1] is None else (e.cx + side * st[0] * e.rx, e.cy + st[1] * e.ry)
                q1 = (s0[0] + side * c1[0] * fe, s0[1] + c1[1] * fe)
                q2 = (s0[0] + side * c2[0] * fe, s0[1] + c2[1] * fe)
                nl = 3 if lod else 5
                stroke(m, L_EYE, [bez(s0, q1, q2, j / nl) for j in range(nl + 1)], LASH_W, pal["frame"], la)
            # concentric glow rings (nested ellipses scaled about a centre near the inner-lower lid)
            ga = smooth01(e.fr / 0.5) * clamp((op - 0.15) / 0.35)
            if ga > 0:
                ox = e.cx - side * FOCUS_IN * e.rx
                oy = e.cy + (LID_D - FOCUS_DOWN) * e.ry - LID_K * FOCUS_IN * e.rx * op
                nr = 5 if lod else SEG_RING
                for i, (sg, key) in enumerate(RINGS):
                    sg *= e.fr
                    rcx, rcy = ox + (e.cx - ox) * sg, oy + (e.cy - oy) * sg
                    rrx, rry = e.rx * sg, e.ry * sg
                    if rrx < 1e-3 or rry < 1e-3:
                        continue
                    rt, rb = lidded(lambda u: rcx + rrx * u,
                                    lambda u: rcy + rry * math.sqrt(max(0.0, 1 - u * u)),
                                    lambda u: rcy - rry * math.sqrt(max(0.0, 1 - u * u)),
                                    lambda x: e.lid(x) - RIM, e.lid_w, side, nr)
                    fill_between(m, L_RING0 + i, rt, rb, pal[key], ga)
        r = (0.04 + 0.08 * clamp(p.glint)) * clamp((op - 0.5) / 0.4) * (1 - fe) if p.glint > 0 else 0.0
        if r > 0.005:
            ellipse(m, L_GLINT, (e.cx + 0.35 * e.rx, e.cy + 0.4 * e.ry), r, r, GLINT, 0.8,
                    seg=6 if lod else 8, feather_w=FEATHER * 0.5)
    return m


# ---------------------------------------------------------------------------
# animation (client side): exponential approach + blink
# ---------------------------------------------------------------------------
class FaceAnimator:
    BLINK_TICKS = 4

    def __init__(self, start: FaceParams, rng_seed=1):
        self.current = start
        self.target = start
        self.blink_t = -1.0          # <0: not blinking, else ticks since blink start
        self.rng = np.random.default_rng(rng_seed)
        self.next_blink = self.rng.uniform(2.5, 6.0)

    def step(self, dt: float, auto_blink=True) -> FaceParams:
        k = 1 - math.exp(-12 * dt)
        self.current = self.current.lerp(self.target, k)
        if self.blink_t >= 0:
            self.blink_t += dt * 20
            if self.blink_t >= self.BLINK_TICKS:
                self.blink_t = -1.0
        elif auto_blink:
            self.next_blink -= dt
            if self.next_blink <= 0:
                self.blink()
        return self.shown()

    def blink(self):
        self.blink_t = 0.0
        self.next_blink = self.rng.uniform(2.5, 6.0)

    def blink_factor(self):
        if self.blink_t < 0:
            return 1.0
        return 0.5 + 0.5 * math.cos(2 * math.pi * self.blink_t / self.BLINK_TICKS)  # 1 -> 0 -> 1

    def shown(self) -> FaceParams:
        return replace(self.current, eyeOpen=self.current.eyeOpen * self.blink_factor())


# ---------------------------------------------------------------------------
# preview rasteriser
# ---------------------------------------------------------------------------
def raster(quads, to_screen, w, h, ss=4):
    """Rasterise quads (in submission order, src-over) -> premultiplied RGBA float (h, w, 4).

    to_screen(x, y, layer) -> (sx, sy) in OUTPUT pixels.  Supersampled ss x ss."""
    W, H = w * ss, h * ss
    acc = np.zeros((H, W, 4), np.float32)
    off = 0.5 + 1.37e-4   # sample at pixel centres, nudged off exact edges
    for layer, vs in quads:
        P = []
        for v in vs:
            sx, sy = to_screen(v[0], v[1], layer)
            P.append((sx * ss, sy * ss, v[2], v[3], v[4], v[5]))
        for tri in ((P[0], P[1], P[2]), (P[0], P[2], P[3])):
            _raster_tri(acc, tri, off)
    acc = acc.reshape(h, ss, w, ss, 4).mean(axis=(1, 3))
    return acc


def _raster_tri(acc, tri, off):
    (x0, y0, *c0), (x1, y1, *c1), (x2, y2, *c2) = tri
    det = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0)
    if abs(det) < 1e-9:
        return
    H, W = acc.shape[:2]
    bx0 = max(int(math.floor(min(x0, x1, x2) - off)), 0)
    bx1 = min(int(math.ceil(max(x0, x1, x2))), W)
    by0 = max(int(math.floor(min(y0, y1, y2) - off)), 0)
    by1 = min(int(math.ceil(max(y0, y1, y2))), H)
    if bx0 >= bx1 or by0 >= by1:
        return
    ys, xs = np.mgrid[by0:by1, bx0:bx1]
    px = xs + off
    py = ys + off
    w1 = ((px - x0) * (y2 - y0) - (x2 - x0) * (py - y0)) / det
    w2 = ((x1 - x0) * (py - y0) - (px - x0) * (y1 - y0)) / det
    w0 = 1 - w1 - w2
    msk = (w0 >= 0) & (w1 >= 0) & (w2 >= 0)
    if not msk.any():
        return
    w0, w1, w2 = w0[msk], w1[msk], w2[msk]
    col = (np.outer(w0, c0) + np.outer(w1, c1) + np.outer(w2, c2)).astype(np.float32)  # straight rgba
    a = col[:, 3:4]
    yy, xx = ys[msk], xs[msk]
    dst = acc[yy, xx]
    dst[:, :3] = col[:, :3] * a + dst[:, :3] * (1 - a)
    dst[:, 3:4] = a + dst[:, 3:4] * (1 - a)
    acc[yy, xx] = dst


def composite(bg_rgb, face_premul):
    """bg float (h, w, 3) 0..1  +  premultiplied face -> float rgb."""
    a = face_premul[..., 3:4]
    return face_premul[..., :3] + bg_rgb * (1 - a)


def flat_to_screen(cx, cy, scale):
    return lambda x, y, layer: (cx + x * scale, cy - y * scale)


if __name__ == "__main__":
    from pathlib import Path
    from PIL import Image
    tiles = []
    for key, (zh, en, p) in PRESETS.items():
        m = build_face(p)
        S = 200
        f = raster(m.quads, flat_to_screen(S / 2, S / 2, 14), S, S)
        bg = np.ones((S, S, 3), np.float32) * np.array([255, 47, 120], np.float32) / 255
        tiles.append(composite(bg, f))
        print(f"{key:9s} quads={len(m.quads):4d} verts={m.vertex_count}")
    img = np.concatenate(tiles, axis=1)
    out = Path(__file__).resolve().parent / "face_selftest.png"
    Image.fromarray((np.clip(img, 0, 1) * 255 + 0.5).astype(np.uint8)).save(out)
    print(out)
