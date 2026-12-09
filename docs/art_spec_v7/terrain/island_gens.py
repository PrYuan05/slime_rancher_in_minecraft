#!/usr/bin/env python3
"""其他島嶼方塊的圖樣產生器（2026-12-10）。每個產生器回傳 gen(n, macro_rng, micro_rng, io) -> 索引圖。

規則：
- macro_rng 只決定大結構（岩層線、板塊、磚縫、葉瓣、裂縫主幹），而且用的次數和順序不能依賴 micro，4 組才會有同一個大結構。
- micro_rng 決定細節（顆粒、凹洞、小裂紋、亮點）；io=True（變體組）時，離散的細節只能放在單一塊 16×16 的內部，
  才不會被共用的外框切成半個。
- 索引 0 最暗（縫）… 5 最亮；6 以上是各方塊自己的點綴色（發光、星點、透空）。
"""
from __future__ import annotations

import math
import random

import numpy as np

from ctm_core import deorphan, grain, hshare, interior, tnoise, wd


def voronoi(n: int, pts, aspect=1.0) -> tuple[np.ndarray, np.ndarray]:
    """Periodic Voronoi labels and the distance to the nearest site."""
    y, x = np.mgrid[0:n, 0:n].astype(float) + .5
    best = np.full((n, n), 1e9)
    lab = np.zeros((n, n), int)
    for i, (px, py) in enumerate(pts):
        dx = (x - px + n / 2) % n - n / 2
        dy = ((y - py + n / 2) % n - n / 2) * aspect
        d = np.hypot(dx, dy)
        m = d < best
        best[m] = d[m]
        lab[m] = i
    return lab, best


# ---------------------------------------------------------------- strata: layered rock / clay / sandstone sides
def strata(lines=10, amp=2.0, ks=(1, 1, 2), tones=(2, 3, 3), seam_dark=0.85, lip=0.5, pockets=6, joints=4,
           grains=((1, 300), (-1, 280)), fade=(-.5, .1), band_mode=False, wiggle=0.7):
    def gen(n, mr, ur, io):
        sc = n / 64
        nl = max(2, round(lines * sc))
        gap = n / nl
        a_amp = amp * max(.55, sc)
        L, shows = [], []
        for i in range(nl):
            base = gap * (i + .5) + mr.uniform(-.25, .25) * gap
            k = mr.choice(ks); a = a_amp * mr.uniform(.55, 1.0); ph = mr.uniform(0, 6.28); ph2 = mr.uniform(0, 6.28)
            L.append([int(base + a * math.sin(2 * math.pi * k * x / n + ph) + .5 * math.sin(2 * math.pi * 3 * x / n + ph2)
                          + wiggle * math.sin(2 * math.pi * 7 * x / n + ph) + .5) for x in range(n)])
            k3 = mr.choice((1, 2)); ph3 = mr.uniform(0, 6.28); cut = mr.uniform(*fade)
            shows.append([math.sin(2 * math.pi * k3 * x / n + ph3) > cut for x in range(n)])
        tone = [mr.choice(tones) for _ in range(nl)]
        for i in range(1, nl):
            if tone[i] == tone[i - 1] and not band_mode and tone[i] == min(tones):
                tone[i] = max(tones)
        idx = np.zeros((n, n), int)
        for x in range(n):
            for y in range(n):
                idx[y, x] = tone[sum(1 for ln in L if ln[x] <= y) % nl]
        grain(ur, idx, grains, size=(2, 4), rows=(1, 2), lo=1, hi=4)
        for ln, sh in zip(L, shows):
            for x in range(n):
                if not sh[x]:
                    continue
                y = ln[x] % n
                if seam_dark:
                    idx[y, x] = 1 if ur.random() < seam_dark else 0
                if ur.random() < lip:
                    idx[(y + 1) % n, x] = 4
        for _ in range(int(pockets * sc * sc + (ur.random() < pockets * sc * sc % 1))):
            cx, cy = ur.uniform(0, n), ur.uniform(0, n); rx, ry = ur.uniform(1.6, 2.6), ur.uniform(.9, 1.3)
            if not interior(int(cx), int(cy), 3.5, io):
                continue
            for y in range(n):
                for x in range(n):
                    dx, dy = wd(x + .5, cx, n) / rx, wd(y + .5, cy, n) / ry
                    e = dx * dx + dy * dy
                    if e <= 1:
                        idx[y, x] = 1 if dy < .2 else 2
                    elif e <= 1.9 and dy > .5:
                        idx[y, x] = 4
        for _ in range(int(joints * sc * sc + (ur.random() < joints * sc * sc % 1))):
            x = ur.randrange(n); y = ur.randrange(n)
            if not interior(x, y, 3, io):
                continue
            for i in range(ur.randint(2, 3)):
                idx[(y + i) % n, x] = 0
                idx[(y + i) % n, (x - 1) % n] = max(idx[(y + i) % n, (x - 1) % n], 4)
        for y in range(n):
            for x in range(n):
                if idx[y, x] == 4 and ur.random() < 0.10:
                    idx[y, x] = 5
        idx = hshare(idx, ur, 0.4, keep=(0,))
        return deorphan(idx, keep=(0,))
    return gen


# ---------------------------------------------------------------- plates: hardened lava / slab rock / ice rock with veins
def plates(count=22, aspect=1.3, tones=(2, 3, 3, 4), edge='dark', cracks=10, grains=((1, 170), (-1, 170)), lit=0.85):
    def gen(n, mr, ur, io):
        sc = n / 64
        k = max(3, round(count * sc * sc))
        pts = [(mr.uniform(0, n), mr.uniform(0, n)) for _ in range(k)]
        tone = [mr.choice(tones) for _ in pts]
        lab, _ = voronoi(n, pts, aspect)
        idx = np.array([[tone[lab[y, x]] for x in range(n)] for y in range(n)])
        grain(ur, idx, grains, size=(2, 4), rows=(1, 2), lo=2, hi=4)
        for y in range(n):
            for x in range(n):
                l = lab[y, x]
                r, dn = lab[y, (x + 1) % n], lab[(y + 1) % n, x]
                lf, up = lab[y, (x - 1) % n], lab[(y - 1) % n, x]
                if edge == 'dark':
                    if r != l or dn != l:
                        idx[y, x] = 1 if ur.random() < 0.8 else 0
                    elif (lf != l or up != l) and ur.random() < lit:
                        idx[y, x] = 4 if ur.random() < 0.85 else 5
                else:                                   # light veins (ice web): bright line, shadow under it
                    if r != l or dn != l:
                        idx[y, x] = 5 if ur.random() < 0.75 else 4
                    elif lf != l or up != l:
                        idx[y, x] = 1 if ur.random() < .6 else min(idx[y, x], 2)
        for _ in range(int(cracks * sc * sc + .5)):         # fine cracks inside plates
            x, y = ur.randrange(n), ur.randrange(n)
            if not interior(x, y, 4, io):
                continue
            dx, dy = ur.choice(((1, 0), (1, 1), (0, 1), (1, -1)))
            for i in range(ur.randint(3, 5)):
                xx, yy = (x + dx * i + (ur.random() < .3)) % n, (y + dy * i) % n
                idx[yy, xx] = 1 if edge == 'dark' else 5
                if edge == 'dark':
                    idx[(yy - 1) % n, xx] = max(idx[(yy - 1) % n, xx], 4) if idx[(yy - 1) % n, xx] > 1 else idx[(yy - 1) % n, xx]
        idx = hshare(idx, ur, 0.3, keep=(0, 5))
        return deorphan(idx, keep=(0,))
    return gen


# ---------------------------------------------------------------- cobbles: rounded ash stones
def cobbles(count=34, rmin=0.65, tones=(2, 3), grains=((1, 120), (-1, 160)), speck=40):
    def gen(n, mr, ur, io):
        sc = n / 64
        k = max(3, round(count * sc * sc))
        pts = [(mr.uniform(0, n), mr.uniform(0, n)) for _ in range(k)]
        tone = [mr.choice(tones) for _ in pts]
        lab, d1 = voronoi(n, pts)
        idx = np.zeros((n, n), int)
        for y in range(n):
            for x in range(n):
                l = lab[y, x]
                px, py = pts[l]
                dx, dy = wd(x + .5, px, n), wd(y + .5, py, n)
                edge = lab[y, (x + 1) % n] != l or lab[(y + 1) % n, x] != l
                edge2 = lab[y, (x - 1) % n] != l or lab[(y - 1) % n, x] != l
                t = tone[l]
                s = -(dx + dy) / 5.0                         # lit from the top-left
                v = t + (1 if s > .55 else -1 if s < -.75 else 0)
                if edge:
                    v = 0 if ur.random() < .7 else 1
                elif edge2:
                    v = max(v, t + 1)
                idx[y, x] = max(0, min(5, v))
        grain(ur, idx, grains, size=(2, 3), rows=(1, 2), lo=2, hi=4)
        for _ in range(int(speck * sc * sc)):                # ash flecks
            x, y = ur.randrange(n), ur.randrange(n)
            if idx[y, x] >= 2 and interior(x, y, 1, io):
                idx[y, x] = 5 if idx[y, x] >= 4 else idx[y, x] - 1
                idx[y, (x + 1) % n] = idx[y, x] if idx[y, (x + 1) % n] >= 2 else idx[y, (x + 1) % n]
        idx = hshare(idx, ur, 0.3, keep=(0,))
        return deorphan(idx, keep=(0,))
    return gen


# ---------------------------------------------------------------- sandy: sand, soil, snow, clay tops, smooth stone
def sandy(base=3, patch=0.9, ripple=0, ripple_amp=1.2, cracks=0, crack_lit=0.6, pebbles=0, pebble_tones=(1, 4),
          sparkle=0, sparkle_idx=5, grains=((1, 420), (-1, 420)), pits=0, hair=0, lo=1, hi=4):
    def gen(n, mr, ur, io):
        sc = n / 64
        f = tnoise(mr, n, ks=(1, 2, 3, 4), amps=(1, .6, .4, .25))
        idx = np.clip(np.rint(base + f * patch * 1.4), lo, hi).astype(int)
        if ripple:                                           # wind ripples: lit crest, shaded trough below
            nr = max(2, round(ripple * sc))
            show = tnoise(mr, n, ks=(1, 2), amps=(1, .5))
            for i in range(nr):
                y0 = n * (i + .5) / nr; k = mr.choice((1, 2)); ph = mr.uniform(0, 6.28); ph2 = mr.uniform(0, 6.28)
                for x in range(n):
                    y = int(y0 + ripple_amp * math.sin(2 * math.pi * k * x / n + ph) + .6 * math.sin(2 * math.pi * 5 * x / n + ph2) + .5) % n
                    if show[y, x] > -.25:
                        idx[y, x] = min(hi + 1, idx[y, x] + 1)
                        idx[(y + 1) % n, x] = max(lo, idx[(y + 1) % n, x] - 1)
        if cracks:                                           # dried-mud polygons
            k = max(3, round(cracks * sc * sc))
            pts = [(mr.uniform(0, n), mr.uniform(0, n)) for _ in range(k)]
            lab, _ = voronoi(n, pts, 1.1)
            for y in range(n):
                for x in range(n):
                    l = lab[y, x]
                    if lab[y, (x + 1) % n] != l or lab[(y + 1) % n, x] != l:
                        idx[y, x] = lo if ur.random() < .85 else lo - 1 if lo > 0 else lo
                    elif (lab[y, (x - 1) % n] != l or lab[(y - 1) % n, x] != l) and ur.random() < crack_lit:
                        idx[y, x] = min(hi, idx[y, x] + 1)
        grain(ur, idx, grains, size=(2, 4), rows=(1, 2), lo=lo, hi=hi)
        for _ in range(int(hair * sc * sc + .5)):            # hairline cracks (smooth stone)
            x, y = mr.randrange(n), mr.randrange(n)
            dx = mr.choice((1, -1))
            for i in range(mr.randint(4, 9)):
                xx, yy = (x + i * dx) % n, (y + (i // 2 if mr.random() < .5 else i // 3)) % n
                idx[yy, xx] = max(0, lo - 1) if lo > 0 else 0
                idx[(yy - 1) % n, xx] = min(hi, idx[(yy - 1) % n, xx] + 1)
        for _ in range(int(pits * sc * sc + (ur.random() < pits * sc * sc % 1))):   # small pits: dark dish, lit lower lip
            x, y = ur.randrange(n), ur.randrange(n)
            if not interior(x, y, 2, io):
                continue
            w = ur.choice((1, 2))
            for i in range(w):
                idx[y, (x + i) % n] = lo
                idx[(y + 1) % n, (x + i) % n] = min(hi, idx[(y + 1) % n, (x + i) % n] + 1)
        for _ in range(int(pebbles * sc * sc + (ur.random() < pebbles * sc * sc % 1))):
            x, y = ur.randrange(n), ur.randrange(n)
            if not interior(x, y, 2, io):
                continue
            w, h = ur.choice(((2, 1), (2, 2), (3, 2)))
            dark, light = pebble_tones
            for j in range(h):
                for i in range(w):
                    idx[(y + j) % n, (x + i) % n] = light if (i == 0 or j == 0) else max(lo, light - 1)
            for i in range(w):
                idx[(y + h) % n, (x + i) % n] = dark
        for _ in range(int(sparkle * sc * sc + (ur.random() < sparkle * sc * sc % 1))):
            x, y = ur.randrange(n), ur.randrange(n)
            if interior(x, y, 1, io):
                idx[y, x] = sparkle_idx
                idx[y, (x + 1) % n] = max(idx[y, (x + 1) % n], hi)
        idx = hshare(idx, ur, 0.45, keep=(sparkle_idx,) if sparkle else ())
        return deorphan(idx, keep=(sparkle_idx,) if sparkle else ())
    return gen


# ---------------------------------------------------------------- cracks: glowing magma crust / cracked ice
def crack_net(crust: dict, mains=5, length=(22, 40), branches=3, side=8, line=6, hot=7, rim=8, rim_p=0.55,
              under=None):
    """crust = plates() keyword arguments for the dark rock between cracks. line/hot/rim are palette indices."""
    base = plates(**crust)

    def gen(n, mr, ur, io):
        sc = n / 64
        idx = base(n, mr, ur, io)
        cr = np.zeros((n, n), int)                  # 0 none, 1 crack, 2 hot crack

        def walk(x, y, ang, ln, heat, r, inside=False):
            pts = []
            fx, fy = x, y
            for _ in range(ln):
                ang += r.uniform(-.45, .45)
                fx += math.cos(ang); fy += math.sin(ang)
                xi, yi = int(fx) % n, int(fy) % n
                if inside and not interior(xi, yi, 1, io):
                    break
                cr[yi, xi] = max(cr[yi, xi], heat)
                pts.append((xi, yi, ang))
            return pts
        nm = max(1, round(mains * sc * sc + (mr.random() < .5 if n == 16 else 0)))
        g = max(1, int(math.ceil(math.sqrt(nm))))
        cells = [(i, j) for j in range(g) for i in range(g)]
        mr.shuffle(cells)
        for m in range(nm):
            i, j = cells[m % len(cells)]
            x, y = (i + mr.uniform(.15, .85)) * n / g, (j + mr.uniform(.15, .85)) * n / g
            ang = mr.uniform(0, 6.28)
            ln = int(mr.randint(*length) * max(.45, sc))
            pts = walk(x, y, ang, ln, 2 if mr.random() < .6 else 1, mr)
            for _ in range(branches):
                if not pts:
                    break
                px, py, a = pts[mr.randrange(len(pts))]
                walk(px, py, a + mr.choice((-1, 1)) * mr.uniform(.7, 1.3), int(mr.randint(4, 10) * max(.5, sc)), 1, mr)
        for _ in range(int(side * sc * sc + .5)):          # small side branches: micro
            ys, xs = np.nonzero(cr)
            if len(xs) == 0:
                break
            j = ur.randrange(len(xs))
            walk(xs[j], ys[j], ur.uniform(0, 6.28), ur.randint(2, 4), 1, ur, inside=True)
        for y in range(n):
            for x in range(n):
                if cr[y, x]:
                    idx[y, x] = hot if cr[y, x] == 2 else line
        for y in range(n):
            for x in range(n):
                if cr[y, x]:
                    continue
                nb = [cr[(y + dy) % n, (x + dx) % n] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))]
                if any(nb):
                    if under is not None and cr[(y - 1) % n, x]:
                        idx[y, x] = under
                    elif ur.random() < rim_p:
                        idx[y, x] = rim
        return idx
    return gen


# ---------------------------------------------------------------- glow clumps (amber glow, star glow)
def clumps(count=16, r=(1.6, 4.2), bg=(1, 2), core=5, grains=((1, 150), (-1, 150)), stars=0, star_idx=(6, 7)):
    def gen(n, mr, ur, io):
        sc = n / 64
        f = tnoise(mr, n, ks=(1, 2, 3), amps=(1, .6, .4))
        edges = np.linspace(-1, 1, len(bg) + 1)[1:-1]
        idx = np.array(bg)[np.digitize(f, edges)].astype(int)
        k = max(2, round(count * sc * sc))
        blobs = []
        while len(blobs) < k:
            c = (mr.uniform(0, n), mr.uniform(0, n), mr.uniform(*r) * max(.6, sc ** .3))
            if all(math.hypot(wd(c[0], b[0], n), wd(c[1], b[1], n)) > (c[2] + b[2]) * .75 for b in blobs):
                blobs.append(c)
        y, x = np.mgrid[0:n, 0:n].astype(float) + .5
        for cx, cy, rr in blobs:
            dx = (x - cx + n / 2) % n - n / 2
            dy = (y - cy + n / 2) % n - n / 2
            d = np.hypot(dx, dy) / rr
            s = -(dx + dy) / (rr * 1.6)
            v = np.where(d < .45, core, np.where(d < .8, core - 1, np.where(d < 1.0, core - 2, -1)))
            v = np.where((v >= 0) & (s > .25) & (d < 1.0), np.minimum(core, v + 1), v)
            rim = (d >= 1.0) & (d < 1.25) & ((dx + dy) > 0)
            idx = np.where(v >= 0, np.maximum(idx, v), idx)
            idx = np.where(rim & (idx < core - 2), 0, idx)
        grain(ur, idx, grains, size=(2, 3), rows=(1, 2), lo=1, hi=core - 1)
        for _ in range(int(stars * sc * sc + (ur.random() < stars * sc * sc % 1))):     # tiny four-point stars
            cx, cy = ur.randrange(n), ur.randrange(n)
            if not interior(cx, cy, 2, io):
                continue
            idx[cy, cx] = star_idx[1]
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                if ur.random() < .75:
                    idx[(cy + dy) % n, (cx + dx) % n] = star_idx[0]
        idx = hshare(idx, ur, 0.3, keep=(0, core) + tuple(star_idx))
        return deorphan(idx, keep=(0,) + tuple(star_idx))
    return gen


# ---------------------------------------------------------------- bricks (stone bricks, ruin seam courses)
def bricks(course=8, lmin=6, lmax=13, tones=(2, 3, 3), chips=8, grains=((1, 180), (-1, 180)), mortar=0):
    def gen(n, mr, ur, io):
        sc = n / 64
        idx = np.zeros((n, n), int)
        ncourse = max(1, n // course)
        for c in range(ncourse):
            y0 = c * course
            x = mr.randrange(n)
            start = x
            bricks_ = []
            while True:
                ln = mr.randint(lmin, lmax) if n > 16 else 8
                end = x + ln
                if end - start >= n - lmin + 1:
                    end = start + n
                bricks_.append((x, end, mr.choice(tones)))
                if end >= start + n:
                    break
                x = end
            for x0, x1, t in bricks_:
                for xx in range(x0, x1):
                    for yy in range(y0, y0 + course):
                        X, Y = xx % n, yy % n
                        ly = yy - y0
                        lx = xx - x0
                        if ly == course - 1 or lx == x1 - x0 - 1:
                            v = mortar
                        elif ly == 0 or lx == 0:
                            v = t + 1                      # lit top / left bevel
                        elif ly == course - 2 or lx == x1 - x0 - 2:
                            v = max(1, t - 1)              # shaded lower / right bevel
                        else:
                            v = t
                        idx[Y, X] = v
        grain(ur, idx, grains, size=(2, 3), rows=(1, 1), lo=2, hi=4)
        for _ in range(int(chips * sc * sc + .5)):            # chipped corners / short cracks inside a brick
            x, y = ur.randrange(n), ur.randrange(n)
            if idx[y, x] < 2 or not interior(x, y, 2, io):
                continue
            for i in range(ur.randint(2, 3)):
                xx, yy = (x + i) % n, (y + (i if ur.random() < .5 else 0)) % n
                if idx[yy, xx] >= 2:
                    idx[yy, xx] = 1
                    if idx[(yy - 1) % n, xx] >= 2:
                        idx[(yy - 1) % n, xx] = 4
        idx = hshare(idx, ur, 0.3, keep=(0, 1))
        return deorphan(idx, keep=(0,))
    return gen


# ---------------------------------------------------------------- leaves: soft lobes with see-through gaps
def lobes(count=20, r=(2.6, 4.6), elong=1.0, angle=0.0, hole=9, holes=0.16, veins=30, tilt=0.0):
    def gen(n, mr, ur, io):
        sc = n / 64
        k = max(4, round(count * sc * sc * (1.25 if n == 16 else 1)))
        L = [(mr.uniform(0, n), mr.uniform(0, n), mr.uniform(*r) * max(.7, sc ** .25), angle + mr.uniform(-tilt, tilt)) for _ in range(k)]
        idx = np.full((n, n), 1, int)
        cover = np.zeros((n, n), bool)
        back = np.zeros((n, n), bool)
        y, x = np.mgrid[0:n, 0:n].astype(float) + .5
        Lb = [(mr.uniform(0, n), mr.uniform(0, n), mr.uniform(*r) * max(.7, sc ** .25), angle + mr.uniform(-tilt, tilt)) for _ in range(k // 2)]
        for cx, cy, rr, ang in Lb:                         # back layer: deep-shaded lobes in the gaps
            dx = (x - cx + n / 2) % n - n / 2
            dy = (y - cy + n / 2) % n - n / 2
            ca, sa = math.cos(ang), math.sin(ang)
            d = np.hypot((dx * ca + dy * sa) / (rr * elong), (-dx * sa + dy * ca) / rr)
            s_ = -(dx + dy) / (rr * 1.5)
            idx = np.where(d < 1.0, np.where(s_ > .2, 2, 1), idx)
            back |= d < 1.0
        for cx, cy, rr, ang in L:
            dx = (x - cx + n / 2) % n - n / 2
            dy = (y - cy + n / 2) % n - n / 2
            ca, sa = math.cos(ang), math.sin(ang)
            u, v = (dx * ca + dy * sa) / (rr * elong), (-dx * sa + dy * ca) / rr
            d = np.hypot(u, v)
            s = -(dx + dy) / (rr * 1.5)
            val = np.where(d < 1.0, np.where(s > .45, 5, np.where(s > .05, 4, np.where(s > -.45, 3, 2))), -1)
            edge = (d >= .82) & (d < 1.0) & ((dx + dy) > 0)
            val = np.where(edge, 1, val)
            idx = np.where(val >= 0, val, idx)
            cover |= d < 1.0
        # gaps: deep shadow, the darkest of them see-through
        g = tnoise(mr, n, ks=(2, 3, 4), amps=(1, .7, .5)) + np.where(back, -.6, 0)
        gap = ~cover
        thr = np.quantile(g[gap], 1 - min(.95, holes / max(.01, gap.mean()))) if gap.any() else 9
        idx = np.where(gap & (g >= thr), hole, idx)
        idx = np.where(gap & (g < thr) & ~back, 0, idx)
        for _ in range(int(veins * sc * sc + .5)):            # a few lit vein flecks
            xx, yy = ur.randrange(n), ur.randrange(n)
            if 2 <= idx[yy, xx] <= 4 and interior(xx, yy, 1, io):
                idx[yy, xx] += 1
                if 2 <= idx[yy, (xx + 1) % n] <= 4:
                    idx[yy, (xx + 1) % n] += 1
        return deorphan(idx, keep=(hole,))
    return gen


# ---------------------------------------------------------------- grass tops: 7-tone soft diagonal clumps
def grass7(base=3, patch=.8, strokes=150, shade=90):
    def gen(n, mr, ur, io):
        sc = n / 64
        f = tnoise(ur, n, ks=(2, 3, 5), amps=(1, .7, .5))
        idx = np.clip(np.rint(base + f * patch * 1.5), 1, 5).astype(int)
        for _ in range(int(strokes * sc * sc)):             # blade tips: short diagonal strokes, light at the top
            x, y = ur.randrange(n), ur.randrange(n)
            ln = ur.randint(2, 3)
            d = ur.choice((1, -1))
            for i in range(ln):
                xx, yy = (x + d * (i // 2)) % n, (y + i) % n
                idx[yy, xx] = min(6, max(idx[yy, xx], base + 2 - (i == ln - 1)))
        for _ in range(int(shade * sc * sc)):                # shadow pockets between blades
            x, y = ur.randrange(n), ur.randrange(n)
            for i in range(ur.randint(2, 3)):
                idx[(y + i // 2) % n, (x + i) % n] = max(0, min(idx[(y + i // 2) % n, (x + i) % n], base - 1))
        idx = hshare(idx, ur, 0.45)
        return deorphan(idx)
    return gen


# ---------------------------------------------------------------- log tops (16 px, random variants only)
def log_top(seed: int, rings=4, offset=(0, 0), bark=(0, 1), wood=(2, 3, 4, 5), cracks=1, square=0.6, fibrous=False):
    """Vanilla-style end grain: 1 px bark ring (bark tones), growth rings around a slightly off-centre pith."""
    r = random.Random(seed)
    n = 16
    idx = np.zeros((n, n), int)
    cx, cy = 7.5 + offset[0], 7.5 + offset[1]
    for y in range(n):
        for x in range(n):
            if x in (0, 15) or y in (0, 15):
                idx[y, x] = bark[0] if (x + y + seed) % 3 else bark[1]
                continue
            dx, dy = x - cx, y - cy
            d = max(abs(dx), abs(dy)) * square + math.hypot(dx, dy) * (1 - square)
            if fibrous:
                idx[y, x] = wood[1] if r.random() < .55 else wood[2]
                continue
            band = int(d * rings / 7.0 + r.uniform(-.25, .25))
            idx[y, x] = wood[band % 2 + (1 if d < 2.2 else 0) + (1 if d < 1.0 else 0)] if d > .6 else wood[-1]
    if fibrous:                                            # palm: fibre bundles as short dark dots, rim darker
        for _ in range(16):
            x, y = r.randrange(2, 14), r.randrange(2, 14)
            idx[y, x] = wood[0]
            if r.random() < .5:
                idx[y + 1, x] = wood[0]
        for y in range(1, 15):
            for x in range(1, 15):
                if x in (1, 14) or y in (1, 14):
                    idx[y, x] = bark[1] if r.random() < .5 else wood[0]
    for _ in range(cracks):                                 # a radial drying crack
        ang = r.uniform(0, 6.28)
        for t in range(2, 6):
            x, y = int(cx + .5 + math.cos(ang) * t), int(cy + .5 + math.sin(ang) * t)
            if 1 <= x <= 14 and 1 <= y <= 14:
                idx[y, x] = wood[0]
    return idx


# ---------------------------------------------------------------- carving: one full relief per block (chiseled stone)
def flutter_mask() -> np.ndarray:
    """14x14 relief of a Flutter slime head (Starlight Strand's creature, skill B-2.3): round body, moth wings,
    two curled antennae; eyes are cut in. Left-right symmetric."""
    m = np.zeros((14, 14), bool)
    for y in range(14):
        for x in range(14):
            xs = abs(x - 6.5)
            if (xs / 3.9) ** 2 + ((y - 8.2) / 3.6) ** 2 <= 1:          # body
                m[y, x] = True
            if ((xs - 5.0) / 1.7) ** 2 + ((y - 6.6) / 3.3) ** 2 <= 1:  # wings
                m[y, x] = True
    for x, y in ((5, 4), (4, 3), (4, 2), (3, 1), (2, 1), (2, 2)):      # antennae with curled tips
        m[y, x] = m[y, 13 - x] = True
    for x, y in ((5, 8), (5, 9)):                                       # eyes (cut)
        m[y, x] = m[y, 13 - x] = False
    m[11, 6] = m[11, 7] = False                                         # small smile
    return m


def carving(mask_fn=flutter_mask, wear=6, grains=((1, 120), (-1, 120))):
    mask = mask_fn()

    def tile(ur: random.Random, io: bool) -> np.ndarray:
        t = np.full((16, 16), 2, int)
        for y in range(1, 15):
            for x in range(1, 15):
                on = mask[y - 1, x - 1]
                up = mask[y - 2, x - 1] if y >= 2 else False
                lf = mask[y - 1, x - 2] if x >= 2 else False
                if on:
                    t[y, x] = 5 if (not up and not lf) else 4 if (not up or not lf) else 3
                elif up or lf:
                    t[y, x] = 1                                       # cast shadow, lower-right of the relief
                elif 0 < y - 1 < 13 and 0 < x - 1 < 13 and mask[y - 1, x - 2] and mask[y - 1, x] and mask[y - 2, x - 1]:
                    t[y, x] = 0                                       # cut-in eyes and mouth: the deepest tone
        t[0, :] = 4; t[:, 0] = 4; t[15, :] = 1; t[:, 15] = 1            # bevelled frame (same on every block)
        t[0, 15] = t[15, 0] = 3
        for _ in range(wear):                                           # worn chips: a dull pixel pair on the relief
            x, y = ur.randrange(2, 14), ur.randrange(2, 14)
            if t[y, x] >= 3:
                t[y, x] = 2
                if t[y, x + 1] >= 3:
                    t[y, x + 1] = 2
        return t

    def gen(n, mr, ur, io):
        idx = np.zeros((n, n), int)
        for j in range(n // 16):
            for i in range(n // 16):
                idx[j * 16:j * 16 + 16, i * 16:i * 16 + 16] = tile(ur, io)
        g = idx.copy()
        grain(ur, g, grains, size=(2, 3), rows=(1, 1), lo=2, hi=3)
        g[ring_px(n)] = idx[ring_px(n)]
        return g
    return gen


def ring_px(n: int) -> np.ndarray:
    m = np.zeros((n, n), bool)
    for k in range(n // 16):
        m[:, k * 16] = m[:, k * 16 + 15] = True
        m[k * 16, :] = m[k * 16 + 15, :] = True
    return m
