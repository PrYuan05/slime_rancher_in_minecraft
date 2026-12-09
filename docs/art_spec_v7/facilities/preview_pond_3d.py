"""3D texture check for the code-drawn pond (minecraft-texture-crafter, 工法 G/H 驗收):
rebuilds CorralZoneRenderer's pond rim stones (slab / shadedObox), white curb (obox) and pump (sbox / xCylinder)
with the same geometry and UV maths, samples ranch_atlas.png texel by texel and draws an isometric preview, so
creases, per-stone variety and face shading can be checked before going in game.

    python -I docs/art_spec_v7/facilities/preview_pond_3d.py [out.png]
"""
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[3]
ATLAS = Image.open(ROOT / 'src/main/resources/assets/mcslime/textures/block/ranch_atlas.png').convert('RGBA')
R_WHITE, R_BLUE, R_STONE, R_NAVY = 0, 1, 5, 7
R_STONE_B, R_STONE_C, R_PUMP_DRUM = 19, 20, 21
STONE_VARIANTS = (R_STONE, R_STONE_B, R_STONE_C)
STONE_TINTS = ((1.0, 1.0, 1.0), (0.92, 0.96, 1.0), (0.98, 0.97, 0.95))


def top(region):
    return region + 8 if region < 8 else region


def texel(region, s, t):
    u = int((s % 1.0) * 16) % 16
    v = 15 - int((t % 1.0) * 16) % 16
    return ATLAS.getpixel(((region % 8) * 16 + u, (region // 8) * 16 + v))


def world_shade(nx, ny, nz):
    hl = nx * nx + nz * nz
    side = 0.7 if hl < 1e-6 else 0.6 + 0.2 * (nz * nz / hl)
    return side + (1.0 - side) * ny if ny >= 0 else side + (0.5 - side) * -ny


FACES = []   # (cells: [(poly3d, rgb)], normal)


def dq(p0, p1, p2, p3, s0, s1, t0, t1, region, r, g, b, n):
    """Port of IncineratorRenderer.dqRaw: split the face at every texel line and sample each texel."""
    if abs(s1 - s0) < 1e-6 or abs(t1 - t0) < 1e-6:
        return

    def cuts(a0, a1):
        lo, hi = min(a0, a1), max(a0, a1)
        ks = [lo] + [k / 16 for k in range(math.floor(lo * 16) + 1, math.ceil(hi * 16))] + [hi]
        return ks if a1 > a0 else ks[::-1]

    def bil(a, bb):
        bot = [p0[k] + (p1[k] - p0[k]) * a for k in range(3)]
        tp = [p3[k] + (p2[k] - p3[k]) * a for k in range(3)]
        return [bot[k] + (tp[k] - bot[k]) * bb for k in range(3)]

    ss, ts = cuts(s0, s1), cuts(t0, t1)
    cells = []
    for i in range(len(ss) - 1):
        for j in range(len(ts) - 1):
            a0, a1 = (ss[i] - s0) / (s1 - s0), (ss[i + 1] - s0) / (s1 - s0)
            b0, b1 = (ts[j] - t0) / (t1 - t0), (ts[j + 1] - t0) / (t1 - t0)
            c = texel(region, (ss[i] + ss[i + 1]) / 2, (ts[j] + ts[j + 1]) / 2)
            if c[3] < 128:
                continue
            rgb = (min(255, int(c[0] * r)), min(255, int(c[1] * g)), min(255, int(c[2] * b)))
            cells.append(([bil(a0, b0), bil(a1, b0), bil(a1, b1), bil(a0, b1)], rgb))
    FACES.append((cells, n))


def obox(cx, cz, y0, y1, ux, uz, hl, hw, region, t):
    """CorralZoneRenderer.obox (white curb: flat 0.92 sides, region-centred side V)."""
    vx, vz = -uz, ux
    p = [(cx - ux * hl - vx * hw, cz - uz * hl - vz * hw), (cx + ux * hl - vx * hw, cz + uz * hl - vz * hw),
         (cx + ux * hl + vx * hw, cz + uz * hl + vz * hw), (cx - ux * hl + vx * hw, cz - uz * hl + vz * hw)]
    along = cx * ux + cz * uz
    sA, sB, tA, tB = along - hl, along + hl, 0.5 - hw, 0.5 + hw
    dq(*[(q[0], y1, q[1]) for q in p], sA, sB, tA, tB, top(region), t, t, t, (0, 1, 0))
    nrm = [(-vx, -vz), (ux, uz), (vx, vz), (-ux, -uz)]
    h = y1 - y0
    s0a, s1a = [sA, tA, sB, tB], [sB, tB, sA, tA]
    for i in range(4):
        a, b = p[i], p[(i + 1) % 4]
        dq((a[0], y0, a[1]), (b[0], y0, b[1]), (b[0], y1, b[1]), (a[0], y1, a[1]), s0a[i], s1a[i], 1 - h, 1,
           region, t * .92, t * .92, t * .92, (nrm[i][0], 0, nrm[i][1]))


def shaded_obox(cx, cz, y0, y1, ux, uz, hl, hw, region, r, g, b, so, to):
    vx, vz = -uz, ux
    p = [(cx - ux * hl - vx * hw, cz - uz * hl - vz * hw), (cx + ux * hl - vx * hw, cz + uz * hl - vz * hw),
         (cx + ux * hl + vx * hw, cz + uz * hl + vz * hw), (cx - ux * hl + vx * hw, cz - uz * hl + vz * hw)]
    along = cx * ux + cz * uz + so
    sA, sB, tA, tB = along - hl, along + hl, 0.5 - hw + to, 0.5 + hw + to
    dq(*[(q[0], y1, q[1]) for q in p], sA, sB, tA, tB, top(region), r, g, b, (0, 1, 0))
    nrm = [(-vx, -vz), (ux, uz), (vx, vz), (-ux, -uz)]
    h = y1 - y0
    s0a, s1a = [sA, tA, sB, tB], [sB, tB, sA, tA]
    vbot, vtop = [tA - h, sB + h, tB + h, sA - h], [tA, sB, tB, sA]
    for i in range(4):
        a, bb = p[i], p[(i + 1) % 4]
        sh = world_shade(nrm[i][0], 0, nrm[i][1])
        dq((a[0], y0, a[1]), (bb[0], y0, bb[1]), (bb[0], y1, bb[1]), (a[0], y1, a[1]), s0a[i], s1a[i], vbot[i], vtop[i],
           region, r * sh, g * sh, b * sh, (nrm[i][0], 0, nrm[i][1]))


def slab(cx, cz, y0, y1, ux, uz, hl, hw, hsh, bright):
    region = STONE_VARIANTS[hsh % 3]
    tint = STONE_TINTS[(hsh // 3) % 3]
    so, to = (hsh * 7) % 16 / 16, (hsh * 11 + 5) % 16 / 16
    r, g, b = (c * bright for c in tint)
    cap, inset = min(0.06, (y1 - y0) * 0.3), 0.05
    shaded_obox(cx, cz, y0, y1 - cap, ux, uz, hl, hw, region, r, g, b, so, to)
    shaded_obox(cx, cz, y1 - cap, y1, ux, uz, max(.04, hl - inset), max(.04, hw - inset), region, r, g, b, so, to)


def rim(pts, zone_hash=12345):
    n = len(pts)
    mx = sum(p[0] for p in pts) / n
    mz = sum(p[1] for p in pts) / n
    for i in range(n):
        a, b = pts[i], pts[(i + 1) % n]
        ex, ez = b[0] - a[0], b[1] - a[1]
        ln = math.hypot(ex, ez)
        ux, uz = ex / ln, ez / ln
        ins = 1 if (-uz) * (mx - a[0]) + ux * (mz - a[1]) >= 0 else -1
        obox((a[0] + b[0]) / 2 - (-uz) * ins * .12, (a[1] + b[1]) / 2 - ux * ins * .12, -.14, .13, ux, uz, ln / 2 + .10, .26,
             R_WHITE, .96)
        segs = max(2, round(ln / .64))
        for j in range(segs):
            t = (j + .5) / segs
            h = (i * 31 + j * 17 + zone_hash) % 97
            off = ins * (.24 + ((h % 5) - 2) * .025)
            cx, cz = a[0] + ex * t + (-uz) * off, a[1] + ez * t + ux * off
            slab(cx, cz, -.20, .27 + (h % 4) * .055, ux, uz, ln / segs * .52 + .05, .32 + (h % 3) * .03, h, .94 + (h % 3) * .03)
        hc = (i * 13 + zone_hash) % 97
        slab(a[0] + (-uz) * ins * .12, a[1] + ux * ins * .12, -.20, .42, .7071, .7071, .36, .36, hc, .99)
        slab(a[0] + (-uz) * ins * .16, a[1] + ux * ins * .16, .38, .54, .3827, .9239, .22, .20, hc + 1, .99)


class Turned:
    """Local pump frame: Matrix4f.rotateY(yaw) then translate."""

    def __init__(self, ox, oy, oz, yaw):
        self.o, self.c, self.s = (ox, oy, oz), math.cos(yaw), math.sin(yaw)

    def p(self, x, y, z):
        return (self.o[0] + x * self.c + z * self.s, self.o[1] + y, self.o[2] - x * self.s + z * self.c)

    def n(self, x, y, z):
        return (x * self.c + z * self.s, y, -x * self.s + z * self.c)


def tdq(T, p0, p1, p2, p3, s0, s1, t0, t1, region, r, g, b, nl):
    sh = world_shade(*T.n(*nl)) if nl[1] < 0.99 else 1.0
    dq(T.p(*p0), T.p(*p1), T.p(*p2), T.p(*p3), s0, s1, t0, t1, region, r * sh, g * sh, b * sh, T.n(*nl))


def sbox(T, x0, y0, z0, x1, y1, z1, region, r=1, g=1, b=1):
    tr = top(region)
    tdq(T, (x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0), x0, x1, -z1, -z0, tr, r, g, b, (0, 1, 0))
    tdq(T, (x1, y0, z0), (x0, y0, z0), (x0, y1, z0), (x1, y1, z0), x1, x0, y0, y1, region, r, g, b, (0, 0, -1))
    tdq(T, (x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1), x0, x1, y0, y1, region, r, g, b, (0, 0, 1))
    tdq(T, (x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0), z0, z1, y0, y1, region, r, g, b, (-1, 0, 0))
    tdq(T, (x1, y0, z1), (x1, y0, z0), (x1, y1, z0), (x1, y1, z1), z1, z0, y0, y1, region, r, g, b, (1, 0, 0))


def xcyl(T, x0, x1, cy, cz, rad, region, r=1, g=1, b=1, ends=False):
    n = 12
    for k in range(n):
        a0, a1 = k * 2 * math.pi / n, (k + 1) * 2 * math.pi / n
        am = (a0 + a1) / 2
        y0, z0 = cy - rad * math.cos(a0), cz + rad * math.sin(a0)
        y1, z1 = cy - rad * math.cos(a1), cz + rad * math.sin(a1)
        nl = (0, -math.cos(am), math.sin(am))
        sh = world_shade(*T.n(*nl))
        dq(T.p(x0, y0, z0), T.p(x1, y0, z0), T.p(x1, y1, z1), T.p(x0, y1, z1), x0, x1, rad * a0, rad * a1, region,
           r * sh, g * sh, b * sh, T.n(*nl))
        if ends:
            for x, nx in ((x0, -1), (x1, 1)):
                she = world_shade(*T.n(nx, 0, 0))
                dq(T.p(x, cy, cz), T.p(x, y0, z0), T.p(x, y1, z1), T.p(x, cy, cz), 0, rad, 0, rad, region,
                   r * she, g * she, b * she, T.n(nx, 0, 0))


def pump(T):
    cy, cz, rad = .36, -.04, .24
    sbox(T, -.58, 0, -.32, .58, .10, .22, R_WHITE, .97, .98, 1)
    for s in (-1, 1):
        sbox(T, s * .30 - .07, .10, -.24, s * .30 + .07, .20, .16, R_WHITE)
    xcyl(T, -.44, .44, cy, cz, rad, R_PUMP_DRUM, ends=True)
    for s in (-1, 1):
        x0, x1 = (-.52, -.44) if s < 0 else (.44, .52)
        xcyl(T, x0, x1, cy, cz, rad + .02, top(R_WHITE), .97, .98, 1, ends=True)
        xcyl(T, s * .30 - .035, s * .30 + .035, cy, cz, rad + .012, top(R_WHITE))
    for k in range(4):
        sx = -.20 + k * .08
        sbox(T, sx - .02, .28, -.29, sx + .02, .44, -.26, R_NAVY)
    for s in (-1, 1):
        px = s * .14
        sbox(T, px - .055, .54, -.04, px + .055, .65, 1.12, R_NAVY)
        sbox(T, px - .055, -.16, 1.01, px + .055, .54, 1.12, R_NAVY)
    sbox(T, .24, .58, -.12, .34, .64, -.02, R_WHITE)


def render(eye, ppb, size, centre, bg=(40, 44, 52)):
    """Orthographic view from direction `eye` (towards the camera); painter's order per texel cell."""
    ex, ey, ez = eye
    ln = math.sqrt(ex * ex + ey * ey + ez * ez)
    ex, ey, ez = ex / ln, ey / ln, ez / ln
    rx, rz = ez, -ex                                   # screen right = up x eye (horizontal)
    rl = math.hypot(rx, rz)
    rx, rz = rx / rl, rz / rl
    upx, upy, upz = ey * rz - 0, ez * rx - ex * rz, -ey * rx   # up = eye x right
    ul = math.sqrt(upx * upx + upy * upy + upz * upz)
    upx, upy, upz = upx / ul, upy / ul, upz / ul
    im = Image.new('RGB', size, bg)
    d = ImageDraw.Draw(im)
    cells = []
    for fc, n in FACES:
        if n[0] * ex + n[1] * ey + n[2] * ez <= 0.02:
            continue
        for poly, rgb in fc:
            cx = sum(q[0] for q in poly) / 4
            cyy = sum(q[1] for q in poly) / 4
            cz = sum(q[2] for q in poly) / 4
            cells.append((cx * ex + cyy * ey + cz * ez, poly, rgb))
    cells.sort(key=lambda c: c[0])
    for _, poly, rgb in cells:
        pts = []
        for x, y, z in poly:
            x, y, z = x - centre[0], y - centre[1], z - centre[2]
            pts.append((size[0] / 2 + (x * rx + z * rz) * ppb, size[1] / 2 - (x * upx + y * upy + z * upz) * ppb))
        d.polygon(pts, fill=rgb, outline=rgb)
    return im


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else str(ROOT / 'docs/collab/models_review/ranch_towers/pond_3d_check.png')
    pts = [(0, 0), (6, 0), (6, 6), (0, 6)]
    rim(pts)
    # pump on edge 0 (as CorralZoneRenderer: midpoint, pushed 0.56 outward, yaw = atan2(inward normal))
    nx, nz = 0, 1
    pump(Turned(3 - nx * .56, 0, 0 - nz * .56, math.atan2(nx, nz)))
    sheet = Image.new('RGB', (1600, 1160), (30, 32, 38))
    sheet.paste(render((-1, 1.1, -1), 64, (800, 560), (3, 0, 3)), (0, 0))       # from the pump side (north-west)
    sheet.paste(render((1, 1.1, 1), 64, (800, 560), (3, 0, 3)), (800, 0))       # opposite corner
    sheet.paste(render((-0.7, 0.8, -1), 230, (800, 600), (3, .25, -.4)), (0, 560))   # pump close-up
    sheet.paste(render((0.3, 0.9, 1), 150, (800, 600), (5.2, .2, 0.6)), (800, 560))  # stones + corner close-up
    sheet.save(out)
    print('wrote', out, 'faces', len(FACES))


if __name__ == '__main__':
    main()
