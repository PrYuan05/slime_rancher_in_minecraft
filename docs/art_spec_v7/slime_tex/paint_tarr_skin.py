"""The Tarr's skin (sheet 79; the user on 2026-12-24: 「底色的炫彩要修一下」, 「我覺得炫彩在淡一點」): textures/entity/slime/tarr_skin.png, 512 x 256, once
round the body, crown at the top, and two smaller copies for farther away. Drawn here from nothing but noise, no texture of SR2 is copied.

Material brief: (1) the evil tar slime, the darkest thing in the game. (2) thick wet tar, close to black, under a film of oil: the film is dim and its
colours follow the flow as on a puddle, each running into the next; a few brighter streaks with tapered ends lie along the same flow; low down the tar
runs in pale drops. (3) crude oil and the film on a wet road. (4) no vanilla texture is like it; the smooth skin is the slimes' own style here.

python -I -X utf8 docs/art_spec_v7/slime_tex/paint_tarr_skin.py [--check]"""
import sys, numpy as np
from PIL import Image
def waves(seed, w, h, f, n=30, lim=None):
    rng = np.random.default_rng(seed); x, y = np.meshgrid((np.arange(w) + .5) / w * 2 * np.pi, (np.arange(h) + .5) / h * 2 * np.pi); s = np.zeros((h, w)); fx, fy = f if isinstance(f, tuple) else (f, f)
    for _ in range(n): a, b = rng.integers(-fx, fx + 1), rng.integers(-fy, fy + 1); s += rng.normal() * np.cos(a * x + b * y + rng.random() * 6.283) / (1 + (a * a / fx / fx + b * b / fy / fy)) * (a != 0 or b != 0)
    return s / s.std()
def at(f, x, y): h, w = f.shape; return f[np.floor(y).astype(int) % h, np.floor(x).astype(int) % w]
def film(t, sat=.8): c = np.stack([.5 + .5 * np.cos(6.2832 * (t + q)) for q in (0, .36, .68)], -1); g = c.mean(-1, keepdims=True); return g + (c - g) * (sat / .8) ** 1.0
def skin(w=512, h=256, open=True, seed=3, grain=None, streaks=24, dim=.34, vivid=.56, base=(12, 9, 20)):
    k = grain or (5, 3); X, Y = np.meshgrid(np.arange(w) + .5, np.arange(h) + .5); u1, u2 = waves(seed, w, h, k, 18), waves(seed + 1, w, h, k, 18); warp = h * .055; flow = at(waves(seed + 2, w, h, (k[0] + 1, k[1] + 1), 26), X + u1 * warp, Y + u2 * warp)
    for _ in range(3): flow = (flow + np.roll(flow, 1, 0) + np.roll(flow, -1, 0) + np.roll(flow, 1, 1) + np.roll(flow, -1, 1)) / 5
    where = waves(seed + 5, w, h, k, 20); band = np.exp(-(flow / .62) ** 2) * np.clip(.70 + .5 * where, 0, 1.2); v = (Y / h)
    if open: band = band * np.clip((v - .05) / .12, 0, 1) * np.clip((.97 - v) / .12, 0, 1)
    col = film(flow * .80 + where * .16 + .1 + X / w); im = np.array(base) / 255 * (1 + .25 * waves(seed + 8, w, h, k, 14)[..., None] * .4) + col * (band ** 1.3 * dim)[..., None]
    gy, gx = np.gradient(flow); rng = np.random.default_rng(seed + 9); m = np.zeros((h, w)); hue = np.zeros((h, w)); seeds = []; gap = h * .19
    for _ in range(6000):
        c = np.array([rng.random() * w, h * ((.16 + .66 * rng.random()) if open else rng.random())])
        if all(np.hypot((c[0] - q[0] + w / 2) % w - w / 2, ((c[1] - q[1]) if open else (c[1] - q[1] + h / 2) % h - h / 2)) > gap for q in seeds): seeds.append(c)
        if len(seeds) == streaks: break
    for i, c in enumerate(seeds):                                                  # each streak follows the flow both ways from its seed
        big = (1.0, .6, .8, .5)[i % 4]; half = big * h * rng.uniform(.10, .16); path = []
        for d in (-1, 1):
            p = c.copy(); P = []; last = None
            for _ in range(int(half)):
                g = np.array([at(gx, *p), at(gy, *p)]); q = np.array([-g[1], g[0]]) * d; q /= max(1e-9, np.hypot(*q)); q = q if last is None or q @ last > 0 else -q; q = q if last is None else (q * .25 + last * .75); q /= max(1e-9, np.hypot(*q)); last = q; p = p + q; P.append(p.copy())
            path = P[::-1] + [c] if d < 0 else path + P
        path = np.array(path); n = len(path); fat = (.4 + .6 * big) * h * rng.uniform(.0085, .0145); h0 = rng.random()
        for j in range(0, n, 1):
            s = j / (n - 1); r = fat * np.sin(np.pi * s ** .7) ** 1.2 + .05; sx = 1 / max(.4, np.sin(np.pi * np.clip(path[j, 1] / h, 0, 1))) if open else 1.0; cx, cy = path[j]; R = int(r * max(1, sx) + 2); ix = (np.arange(int(cx) - R, int(cx) + R + 1)); iy = np.arange(int(cy) - R, int(cy) + R + 1)
            if open: iy = iy[(iy >= 0) & (iy < h)]
            gx2, gy2 = np.meshgrid(ix + .5, iy + .5); a = np.clip(r - np.hypot((gx2 - cx) / sx, gy2 - cy) + .5, 0, 1) * (.35 + .65 * min(1, r / fat * 1.25)); I = np.ix_(iy % h, ix % w); g = a > m[I]; mm, hh = m[I], hue[I]; mm[g] = a[g]; hh[g] = h0 + s * .42; m[I] = mm; hue[I] = hh
    im = im * (1 - vivid * m[..., None]) + np.clip(film(hue, .88) * 1.05, 0, 1) * vivid * m[..., None]          # vivid: how strongly the streaks show (the user wanted them fainter)
    if open:
        rng = np.random.default_rng(seed + 20); N = 34; d = np.zeros((h, w))
        for i in range(N):
            cx, y1, l, r = (i + rng.random() * .8) * w / N, h * rng.uniform(.66, .90), h * rng.uniform(.07, .17), h * rng.uniform(.006, .011); dx = (X - cx - h * .006 * np.sin((Y + cx) * 20 / h) + w / 2) % w - w / 2; s = np.clip((Y - (y1 - l)) / l, 0, 1); body = np.clip(r * (.2 + .8 * s ** 2) - np.abs(dx) + .5, 0, 1) * (Y > y1 - l) * (Y <= y1); foot = np.clip(r - np.hypot(dx, Y - y1) + .5, 0, 1); d = np.maximum(d, np.maximum(body * (.25 + .6 * s), foot * .85) * rng.uniform(.3, .8))
        im = im + (d * (1 - m))[..., None] * np.array((.26, .30, .40))
    return np.dstack([np.clip(im, 0, 1), np.ones((h, w))])


OUT = 'src/main/resources/assets/mcslime/textures/entity/slime/tarr_skin%s.png'
def copies():
    """The skin and its half and quarter size copies for farther away (the mean of what each texel covers)."""
    a = skin(); out = {}
    for name in ('', '_half', '_quarter'): out[OUT % name] = (a * 255).round().astype(np.uint8); a = (a[::2, ::2] + a[1::2, ::2] + a[::2, 1::2] + a[1::2, 1::2]) / 4
    return out
if __name__ == '__main__':
    for path, im in copies().items():
        if '--check' in sys.argv: print(path, 'up to date' if np.abs(np.array(Image.open(path).convert('RGBA')).astype(int) - im).max() <= 1 else 'NOT up to date')
        else: Image.fromarray(im).save(path, optimize=True); print(path, im.shape, 'mean', im[..., :3].reshape(-1, 3).mean(0).round(1))
