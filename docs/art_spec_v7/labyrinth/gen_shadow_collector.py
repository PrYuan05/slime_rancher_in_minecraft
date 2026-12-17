"""SR2 Shadow Plort 收集器（objLabyShadowPlortCollector）的方塊模型，照 sr2_resource 原檔量的尺寸：
  plortCollector_base／stonetrim  圓鼓座直徑 3.08 m、高 2.96 m；後半是圓頂罩（正面看是拱形，側面看是四分之一橢圓），前半低（約 1 m）
  ShadowPlortDial                半圓刻度盤，半徑 1.0 m，圓心高 1.5 m，貼在罩的正面
  techDepositorPort01            進料口：黃銅圈半徑 0.4 m、青色口半徑 0.25 m，圓心高 1.55 m
  leftWing／rightWing            前面兩片黃銅蓋板（x -1..1 m，高 0.5~1.03 m），領完獎勵後往兩邊翻開
比例 1 m = 15.6 px（3.08 m 剛好 3 格寬，玩家尺度，收集器是要站在前面餵的機器），方塊放在 3x3x3 的正中間，
模型座標 -16..32。朝北（刻度盤看 -z），blockstate 依 facing 轉 y。
本體用 2 px 體素、刻度盤用 1 px，合併成長方體，在 0 和 16 切開，每一面的 UV 照原版自動 UV 的規則落在 0..16（16 texel/格，工法 G）。
輸出 fill_0..8（亮了幾格）和 claimed（全亮、蓋板翻開）。"""
import json, math, os

ROOT = 'src/main/resources/assets/mcslime'
K = 48 / 3.08                       # px per SR2 metre
T = {'s': 'mcslime:block/shadow_collector_stone', 't': 'mcslime:block/shadow_collector_trim',
     'd': 'mcslime:block/shadow_collector_dial', 'g': 'mcslime:block/shadow_collector_dial_lit',
     'p': 'mcslime:block/shadow_collector_port', 'b': 'mcslime:block/labyrinth_pipe_fitting',
     'l': 'mcslime:block/labyrinth_pipe_fitting_light'}


def X(xm): return 8 + xm * K           # SR2 x (m) -> model x
def Y(ym): return -16 + ym * K         # SR2 y -> model y
def Z(zm): return 8 - zm * K           # SR2 front (+z) -> model north (-z)


def body_mat(x, y, z):
    """The stone at model point (x, y, z) (a voxel's middle), or None."""
    xm, ym, zm = (x - 8) / K, (y + 16) / K, (8 - z) / K
    r = math.hypot(xm, zm)
    if ym < 0 or r > 1.54: return None
    if ym < 0.36: return 't'                                  # the cream trim ring round the foot
    if zm > 0.12:                                             # the front half: a low drum with a raised rim
        if ym < 0.84: return 's'
        if ym < 1.02 and r > 1.18: return 's'
        return None
    if r > 1.53: return None                                  # the hood behind the dial
    if ym <= 1.0: return 's'
    if (zm / 1.53) ** 2 + ((ym - 1.0) / 1.96) ** 2 > 1: return None
    if ym > 1.55 and xm * xm + (ym - 1.55) ** 2 > 1.41 ** 2: return None
    return 's'


def voxels(fn, step, lo=-16, hi=32):
    """{(i, j, k): mat} on a grid of {@code step} px."""
    out = {}
    for x in range(lo, hi, step):
        for y in range(lo, hi, step):
            for z in range(lo, hi, step):
                m = fn(x + step / 2, y + step / 2, z + step / 2)
                if m: out[(x, y, z)] = m
    return out


def merge(vox, step):
    """Greedy boxes over a voxel dict: runs along x, grown along z, then along y. [(x0,y0,z0,x1,y1,z1,mat)]"""
    left = dict(vox)
    boxes = []
    for key in sorted(vox, key=lambda k: (k[1], k[2], k[0])):
        if key not in left: continue
        x, y, z = key
        m = left[key]
        x1 = x
        while (x1 + step, y, z) in left and left[(x1 + step, y, z)] == m: x1 += step
        z1 = z
        while all(left.get((xx, y, z1 + step)) == m for xx in range(x, x1 + 1, step)): z1 += step
        y1 = y
        while all(left.get((xx, y1 + step, zz)) == m for xx in range(x, x1 + 1, step) for zz in range(z, z1 + 1, step)): y1 += step
        for xx in range(x, x1 + 1, step):
            for yy in range(y, y1 + 1, step):
                for zz in range(z, z1 + 1, step):
                    del left[(xx, yy, zz)]
        boxes.append((x, y, z, x1 + step, y1 + step, z1 + step, m))
    return boxes


def split16(b):
    """A box cut at 0 and 16 on every axis, so each piece's faces map into one tile."""
    x0, y0, z0, x1, y1, z1, m = b[:7]
    rest = b[7:]
    def cuts(a, c): return [v for v in (a, 0, 16, c) if a <= v <= c and (v == a or v == c or a < v < c)]
    out = []
    xs, ys, zs = sorted(set(cuts(x0, x1))), sorted(set(cuts(y0, y1))), sorted(set(cuts(z0, z1)))
    for i in range(len(xs) - 1):
        for j in range(len(ys) - 1):
            for k in range(len(zs) - 1):
                out.append((xs[i], ys[j], zs[k], xs[i + 1], ys[j + 1], zs[k + 1], m) + rest)
    return out


def tile(a0, a1):
    """The tile offset of a span that sits inside one 16 tile."""
    return 16 * math.floor(a0 / 16) if a0 % 16 or a1 - a0 == 16 or True else 0


def element(b, glow=False, rot=None):
    x0, y0, z0, x1, y1, z1, m = b[:7]
    ox, oy, oz = 16 * math.floor(x0 / 16), 16 * math.floor(y0 / 16), 16 * math.floor(z0 / 16)
    a, c, e, bb, d, f = x0 - ox, y0 - oy, z0 - oz, x1 - ox, y1 - oy, z1 - oz
    uv = {'north': [16 - bb, 16 - d, 16 - a, 16 - c], 'south': [a, 16 - d, bb, 16 - c],
          'east': [16 - f, 16 - d, 16 - e, 16 - c], 'west': [e, 16 - d, f, 16 - c],
          'up': [a, e, bb, f], 'down': [a, 16 - f, bb, 16 - e]}
    el = {'from': [x0, y0, z0], 'to': [x1, y1, z1],
          'faces': {s: {'texture': '#' + m, 'uv': uv[s]} for s in uv}}
    if glow: el['light_emission'] = 12
    if rot: el['rotation'] = rot
    return el


def dial_boxes(fill):
    """The half-round dial on the hood's face (1 px proud), its 8 wedges lit up to {@code fill}; the port over it."""
    zf = Z(0.12)                                     # the hood's face
    z0, z1 = math.floor(zf) - 1, math.floor(zf)
    cx, cy = X(0), Y(1.5)
    R = 1.0 * K
    rows = []
    for y in range(int(cy), int(cy + R) + 1):
        run = None
        for x in range(int(cx - R) - 1, int(cx + R) + 2):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            if dy < 0 or dx * dx + dy * dy > R * R: m = None
            else:
                ang = math.degrees(math.atan2(dy, -dx))          # 0 at the left, 180 at the right
                m = 'g' if int(ang // 22.5) < fill else 'd'
            if run and (m != run[2] or m is None):
                rows.append((run[0], y, z0, x, y + 1, z1, run[2])); run = None
            if m and not run: run = [x, y, m]
        if run: rows.append((run[0], y, z0, int(cx + R) + 2, y + 1, z1, run[2]))
    # the port: a brass ring and a cyan eye, proud of the dial
    pcx, pcy = X(0), Y(1.55)
    for (r_out, r_in, mat, dz) in [(0.40 * K, 0.25 * K, 'l', 2), (0.25 * K, 0, 'p', 3)]:
        for y in range(int(pcy - r_out) - 1, int(pcy + r_out) + 2):
            dy = y + 0.5 - pcy
            if abs(dy) >= r_out: continue
            wo = math.sqrt(r_out * r_out - dy * dy)
            if r_in and abs(dy) < r_in:
                wi = math.sqrt(r_in * r_in - dy * dy)
                for a, b in [(-wo, -wi), (wi, wo)]:
                    if round(b) > round(a): rows.append((round(pcx + a), y, z0 - dz, round(pcx + b), y + 1, z1, mat))
            elif round(wo) > 0:
                rows.append((round(pcx - wo), y, z0 - dz, round(pcx + wo), y + 1, z1, mat))
    return rows


def flaps(open_):
    """The two brass flaps over the front bowl, split down the middle; open, each turned 45 degrees up about its outer hinge."""
    out = []
    y0, y1 = math.floor(Y(0.84)), math.floor(Y(0.84)) + 2
    R = 1.14 * K
    zc = 8
    for side in (-1, 1):
        for z in range(int(zc - R), zc, 2):
            dz = z + 1 - zc
            w = math.sqrt(max(0, R * R - dz * dz))
            if w < 2: continue
            xa, xb = (8 - round(w), 7) if side < 0 else (9, 8 + round(w))
            rot = None
            if open_:
                rot = {'angle': -45 * side, 'axis': 'z', 'origin': [xa if side < 0 else xb, y0, 8]}
            out.append(((xa, y0, z, xb, y1, z + 2, 'b' if (z // 2) % 2 else 'l'), rot))
    return out


def model(fill, claimed):
    els = []
    for b in merge(voxels(body_mat, 2), 2):
        for p in split16(b): els.append(element(p))
    for b in dial_boxes(8 if claimed else fill):
        for p in split16(b): els.append(element(p, glow=p[6] in 'gp'))
    for b, rot in flaps(claimed):
        for p in split16(b): els.append(element(p, rot=rot))   # the pieces of a turned flap share its hinge
    return {'parent': 'minecraft:block/block', 'ambientocclusion': False,
            'textures': dict(T, particle=T['s']), 'elements': els}


def main():
    md = os.path.join(ROOT, 'models/block/shadow_plort_collector')
    os.makedirs(md, exist_ok=True)
    n = {}
    for f in range(9):
        m = model(f, False)
        n[f] = len(m['elements'])
        json.dump(m, open(os.path.join(md, 'fill_%d.json' % f), 'w'), indent=1)
    json.dump(model(8, True), open(os.path.join(md, 'claimed.json'), 'w'), indent=1)
    variants = {}
    for facing, yrot in [('north', 0), ('east', 90), ('south', 180), ('west', 270)]:
        for f in range(9):
            for c in (False, True):
                v = {'model': 'mcslime:block/shadow_plort_collector/' + ('claimed' if c else 'fill_%d' % f)}
                if yrot: v['y'] = yrot
                variants['claimed=%s,facing=%s,fill=%d' % (str(c).lower(), facing, f)] = v
    json.dump({'variants': variants}, open(os.path.join(ROOT, 'blockstates/shadow_plort_collector.json'), 'w'), indent=1)
    print('elements per model', n)


if __name__ == '__main__':
    main()
