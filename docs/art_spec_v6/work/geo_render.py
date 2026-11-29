"""Tiny numpy software renderer for Bedrock/GeckoLib geo files (preview only).

Orthographic camera, z-buffer for opaque/cutout layers, back-to-front alpha
blending for the translucent layer, additive blending for the RenderType.eyes
layer.  Texture sampling is nearest-neighbour so texels stay crisp.

Face orientation follows Blockbench: every face's texture is upright and
unmirrored when seen from outside; bedrock up/down faces are stored rotated
180 deg (negative uv_size), and bedrock x = -(Blockbench x).
"""
import json
import math

import numpy as np

DIRS = ["north", "south", "east", "west", "up", "down"]
NORMALS = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0),
           "west": (-1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}
# simple face shading requested for the previews (top 1.0, front 0.85, side 0.7)
SHADE = {"up": 1.0, "north": 0.85, "south": 0.7, "east": 0.7, "west": 0.7, "down": 0.5}


def face_frame(d, lo, hi):
    """(P00, Pu, Pv) = texture top-left, top-right, bottom-left corners."""
    x0, y0, z0 = lo
    x1, y1, z1 = hi
    return {
        "north": ((x1, y1, z0), (x0, y1, z0), (x1, y0, z0)),
        "south": ((x0, y1, z1), (x1, y1, z1), (x0, y0, z1)),
        "east": ((x1, y1, z1), (x1, y1, z0), (x1, y0, z1)),
        "west": ((x0, y1, z0), (x0, y1, z1), (x0, y0, z0)),
        "up": ((x0, y1, z0), (x1, y1, z0), (x0, y1, z1)),
        "down": ((x0, y0, z1), (x1, y0, z1), (x0, y0, z0)),
    }[d]


def load_geo(path):
    geo = json.load(open(path, encoding="utf-8"))["minecraft:geometry"][0]
    bones = {}
    for bone in geo["bones"]:
        quads = []
        for cube in bone.get("cubes", []):
            ox, oy, oz = cube["origin"]
            sx, sy, sz = cube["size"]
            inf = cube.get("inflate", 0.0)
            lo = (-(ox + sx) - inf, oy - inf, oz - inf)
            hi = (-ox + inf, oy + sy + inf, oz + sz + inf)
            for d, f in cube["uv"].items():
                quads.append({"dir": d, "pts": face_frame(d, lo, hi),
                              "uv": f["uv"], "size": f["uv_size"]})
        bones[bone["name"]] = quads
    return bones


class Camera:
    def __init__(self, yaw_deg, pitch_deg, scale, size, center=(0, 6, 0)):
        y, p = math.radians(yaw_deg), math.radians(pitch_deg)
        # camera sits north (-z) of the model, swung towards west (-x)
        o = np.array([-math.sin(y) * math.cos(p), math.sin(p), -math.cos(y) * math.cos(p)])
        f = -o
        up = np.array([0.0, 1.0, 0.0])
        r = np.cross(f, up)
        r /= np.linalg.norm(r)
        u = np.cross(r, f)
        self.o, self.f, self.r, self.u = o, f, r, u
        self.scale, self.size = scale, size
        self.c = np.array(center, float)

    def project(self, p):
        q = np.asarray(p, float) - self.c
        sx = self.size[0] / 2 + (q @ self.r) * self.scale
        sy = self.size[1] / 2 - (q @ self.u) * self.scale
        return np.array([sx, sy]), q @ self.f


def raster_quad(cam, quad, tex):
    """Yield (ys, xs, depth, rgba[N,4] float 0..1) for the quad's covered pixels."""
    p00, pu, pv = (np.array(p, float) for p in quad["pts"])
    s00, d00 = cam.project(p00)
    su, du = cam.project(pu)
    sv, dv = cam.project(pv)
    es, et = su - s00, sv - s00
    det = es[0] * et[1] - es[1] * et[0]
    if abs(det) < 1e-9:
        return None
    corners = np.array([s00, su, sv, su + et])
    W, H = cam.size
    x0 = max(int(math.floor(corners[:, 0].min())), 0)
    x1 = min(int(math.ceil(corners[:, 0].max())), W)
    y0 = max(int(math.floor(corners[:, 1].min())), 0)
    y1 = min(int(math.ceil(corners[:, 1].max())), H)
    if x0 >= x1 or y0 >= y1:
        return None
    ys, xs = np.mgrid[y0:y1, x0:x1]
    qx = xs + 0.5 - s00[0]
    qy = ys + 0.5 - s00[1]
    s = (qx * et[1] - qy * et[0]) / det
    t = (es[0] * qy - es[1] * qx) / det
    m = (s >= 0) & (s < 1) & (t >= 0) & (t < 1)
    if not m.any():
        return None
    s, t, ys, xs = s[m], t[m], ys[m], xs[m]
    depth = d00 + s * (du - d00) + t * (dv - d00)
    if quad["dir"] in ("up", "down"):  # bedrock stores these rotated 180 deg
        s, t = 1 - s, 1 - t
    u, v = quad["uv"]
    w, h = quad["size"]
    tu = np.floor(u + s * w).astype(int)
    tv = np.floor(v + t * h).astype(int)
    tu = np.clip(tu, min(u, u + w), max(u, u + w) - 1)
    tv = np.clip(tv, min(v, v + h), max(v, v + h) - 1)
    col = tex[tv, tu].astype(float) / 255.0
    return ys, xs, depth, col


def facing(cam, quad):
    return np.dot(NORMALS[quad["dir"]], cam.o) > 1e-6


def render(cam, bones, tex, halo_tex, bg, opaque=("core",), translucent=("shell",),
           additive=("halo",), shadow=True, back_faces=True, light=1.0, face_quads=None):
    W, H = cam.size
    img = np.empty((H, W, 3), float)
    img[:] = np.array(bg, float) / 255.0
    if shadow:
        _ground_shadow(cam, img)
    zbuf = np.full((H, W), np.inf)
    # 1. opaque / cutout (entityCutoutNoCull): alpha < 0.1 discarded, depth written
    for b in opaque:
        for q in bones.get(b, []):
            if not facing(cam, q):
                continue
            r = raster_quad(cam, q, tex)
            if r is None:
                continue
            ys, xs, d, c = r
            keep = (c[:, 3] >= 0.1) & (d < zbuf[ys, xs])
            ys, xs, d, c = ys[keep], xs[keep], d[keep], c[keep]
            zbuf[ys, xs] = d
            img[ys, xs] = c[:, :3] * SHADE[q["dir"]] * light
    # 2. translucent (entityTranslucent): sorted far -> near, depth-tested vs. opaque
    tq = []
    for b in translucent:
        for q in bones.get(b, []):
            front = facing(cam, q)
            if not front and not back_faces:
                continue
            ctr = np.mean([cam.project(p)[1] for p in q["pts"]])
            tq.append((ctr + (0 if front else 1000), q))  # all back faces first
    for _, q in sorted(tq, key=lambda e: -e[0]):
        r = raster_quad(cam, q, tex)
        if r is None:
            continue
        ys, xs, d, c = r
        keep = (c[:, 3] >= 0.1) & (d < zbuf[ys, xs])
        ys, xs, c = ys[keep], xs[keep], c[keep]
        a = c[:, 3:4]
        shade = SHADE[q["dir"]] if facing(cam, q) else SHADE[q["dir"]] * 0.8
        img[ys, xs] = c[:, :3] * shade * light * a + img[ys, xs] * (1 - a)
    # 2b. vector face (spec 2.6): entityTranslucent quads 0.02+ in front of the shell front
    if face_quads is not None:
        draw_face(cam, img, face_quads, light)
    # 3. additive glow (RenderType.eyes): full-bright, black = nothing, no depth write
    if halo_tex is not None:
        for b in additive:
            for q in bones.get(b, []):
                if not facing(cam, q):
                    continue
                r = raster_quad(cam, q, halo_tex)
                if r is None:
                    continue
                ys, xs, d, c = r
                keep = d < zbuf[ys, xs]
                img[ys[keep], xs[keep]] += c[keep, :3]
    return np.clip(img, 0, 1)


FRONT_Z = -6.0  # shell front face (north, Blockbench coords)


def face_to_model(x, y, layer):
    """Face space (model px, origin = centre of the shell front, x = viewer's right,
    y up) -> Blockbench model coords.  Seen from the north, the viewer's right is -x."""
    import face as F
    return (-x, 6.0 + y, FRONT_Z - (F.FACE_Z + layer * F.LAYER_DZ))


def draw_face(cam, img, quads, light=1.0, ss=2):
    """Project the face polygons with the camera and rasterise them over img."""
    import face as F
    if not np.dot(NORMALS["north"], cam.o) > 1e-6:
        return
    H, W = img.shape[:2]
    # features are lit like the shell front they sit on; the tiny eye glint is
    # emitted with FULL_BRIGHT light and an upward normal (SlimeFace.java), so
    # it stays a white pin-point in the dark
    lit = []
    for layer, vs in quads:
        k = 1.0 if layer in F.EMISSIVE else SHADE["north"] * light
        lit.append((layer, [(v[0], v[1], v[2] * k, v[3] * k, v[4] * k, v[5]) for v in vs]))
    f = F.raster(lit, lambda x, y, layer: tuple(cam.project(face_to_model(x, y, layer))[0]), W, H, ss)
    img[:] = f[..., :3] + img * (1 - f[..., 3:4])


def _ground_shadow(cam, img, radius=7.0, strength=0.35):
    from PIL import Image, ImageDraw
    pts = []
    for i in range(64):
        a = i / 64 * 2 * math.pi
        s, _ = cam.project((radius * math.cos(a), 0.0, radius * math.sin(a)))
        pts.append(tuple(s))
    H, W = img.shape[:2]
    m = Image.new("L", (W, H), 0)
    ImageDraw.Draw(m).polygon(pts, fill=255)
    from PIL import ImageFilter
    m = m.filter(ImageFilter.GaussianBlur(radius=max(2, cam.scale * 0.6)))
    k = np.asarray(m, float)[..., None] / 255.0 * strength
    img *= 1 - k
