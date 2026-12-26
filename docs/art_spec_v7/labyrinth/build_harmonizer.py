"""The Labyrinth's Harmonizers: the great bell (build_big_bell.py) made small, in a yoke of its own, 1 x 2 blocks. The user chose this look
on 2026-12-24 (sheet 68, the first one). SR2 has no such small bell (its gadgetHarmonizer is the Nullifier's old name), so there is nothing to
copy: everything here is the great bell's, the bodies one inside the other, the round frame with the region's sign, the lobes, the plate.

STEP 0, Material Brief
1. What:     a small bell of old bronze in a round bronze yoke on a stone foot. Rung, it swings to and fro in the yoke and its sign lights
             up. Until then the sign can be made out, dark, so that one sees whose bell it is.
2. Surface:  as the great bell's; the foot is labyrinth_sky_smooth's stone.
3. Real:     a ship's bell in its yoke.
4. Vanilla:  bell (its size), cut_copper_weathered (two metals in one ramp).
STYLE         soft patches, light upper edges, dark lower ones; the texture carries the light of the parts that hollow it.

Its front looks south, as the blockstates of the five have it. HarmonizerRenderer draws the bell and swings it round (8, 28.6, 8):
  models/block/harmonizer_stand             the yoke and its foot, with their light painted in; all the block itself shows
  models/part/harmonizer_bell               the outer bell with the sign's frame
  models/part/harmonizer_inner, _plate      the two inside it, and what hangs lowest
  models/part/harmonizer_sign_<c>_<on|off>  the sign, on the bell's front

    python docs/art_spec_v7/labyrinth/build_harmonizer.py [--check]
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_big_bell as big  # noqa: E402
import sky_kit as kit  # noqa: E402
from build_big_bell import WORN, Parts, cone, eight, on, ring  # noqa: E402
from sky_kit import ROSE, STEP, El, Thing, box, fine, flicker, hexes, num, rot, save  # noqa: E402

TOP, SIGN, YOKE = 28.6, 17.2, 23.2                              # px up: where it hangs, the sign's middle, the middle of the yoke's arch
LEG = 5.8                                                       # the legs' inner sides are that far from the middle
kit.MATS['stone'] = (kit.WALL, -1.5, 0.0, 0.8, 0.35)               # the foot: labyrinth_sky_smooth's own greys
SIGNS = {                                                       # the great bell's, 7 x 7
    'gold': ('.XXXXX.', 'X.....X', '..XXX..', 'X.X.X.X', '..XXX..', 'X.....X', '.XXXXX.'),
    'blue': ('.X...X.', 'XXX.XXX', 'X.XXX.X', '.......', '.X...X.', 'XXX.XXX', 'X.XXX.X'),
    'red': ('..X....', '..XX...', '.X..X.X', 'X....XX', 'X.XX..X', 'X..X..X', '.XXXXX.'),
    'violet': ('..XXX..', '.XX....', 'XX.....', 'XX.....', 'XX....X', '.XX..XX', '..XXXX.'),
    'emerald': ('...XXXX', '.XX...X', '.X..X.X', 'X..X.XX', 'X.X..X.', 'XX..XX.', 'XXXX...'),
}


def wheel(y, r0, r1, z0, z1, n=16, name='frame', faces='south up down'):
    """Bars round the point y px up in the plane of the front, n of them, r0 to r1 from it; every other one a hair thinner."""
    out = []
    for j in range(n):
        a = 360 / n * j
        d, t, m = STEP * (j % 2), math.radians(a), (r0 + r1) / 2
        out.append(on(0, j, (m * math.sin(t), y + m * math.cos(t), (z0 + z1) / 2), (2 * r1 * math.tan(math.pi / n) + 0.03, r1 - r0, z1 - z0 - 2 * d), faces, -a, (0, y, z1)))
    return out


def bell():
    out, low, plate, n = Parts(), Parts(), Parts(), 12
    y = TOP - 23.0                                              # everything below is measured for a bell that hangs from 23
    f = y - 4.0                                                 # its walls are longer than that: they carry the sign
    out.put([on(0, 0, (0, y + 22.1, 0), (2, 2, 2), 'south north east west')], 'neck')
    out.put(cone(y + 19.8, 3.9, 1.4, 3, n), 'cap', 3)
    out.put(ring(4.5, 1.6, y + 19.0, y + 20.0, 'south up down', n), 'collar', 3)
    out.put(cone(y + 16.6, 5.3, 4.1, 3, n), 'shoulder', 3)
    out.put(ring(5.65, 1.6, y + 15.8, y + 16.8, 'south up down', n), 'band', 3)
    out.put(ring(5.1, 2.4, f + 10.3, y + 16.3, 'south down', n), 'barrel', 3)
    for i in range(6):
        k = 60 * i + 30
        less = 0.8 * (k in (90, 270))                           # those beside the legs lie flatter, so that the bell swings past them
        out.put(eight(k, i, f + 10.6, 5.7 - less, 2, 2, 1.6, False), 'lobe', 3)
        out.put([on(k, i, (0, f + 10.6, 6.1 - 0.4 - less), (2, 2, 0.8), 'south east west up down')], 'boss', 1)
    out.put(wheel(SIGN, 3.4, 4.4, 2.8, 6.2), 'frame', 16)
    out.put([on(0, 0, (0, SIGN, 4.9), (7, 7, 1), 'south')], 'dish')

    low.put(ring(4.2, 2, f + 8.2, f + 11.2, 'south down', n), 'middle', 3)
    low.put(ring(3.1, 1, f + 6.4, f + 10.4, 'south north down', 8), 'inner', 2)
    low.put([on(0, 0, (0, f + 9.9, 0), (5, 1, 5), 'down')], 'lid')
    plate.put([on(45, 0, (0, f + 8.3, 0), (1, 3, 1), 'south north east west')], 'rod')
    plate.put(eight(0, 0, f + 5.1, 0.5, 2, 2, 1, free=True), 'plate')
    return {'bell': out, 'inner': low, 'plate': plate}


# ------------------------------------------------------------------------------------------------ the stand

def slab(hx, hz, y0, y1, cut, mat='stone', tag=''):
    """A slab 2 hx by 2 hz with its corners cut off, cut px in; its top is level but for the corners, which lie a hair lower."""
    out = [box(8 - hx + cut, 8 + hx - cut, y0, y1, 8 - hz, 8 + hz, mat, 'south north up', tag=tag)]
    for s, f in ((-1, 'west'), (1, 'east')):
        a, b = sorted((8 + s * (hx - cut), 8 + s * hx))
        out.append(box(a, b, y0, y1, 8 - hz + cut, 8 + hz - cut, mat, f + ' up', tag=tag))
    w, deep = cut * math.sqrt(2) + 0.03, cut / math.sqrt(2) + 0.6
    for i, (sx, sz) in enumerate(((1, 1), (-1, 1), (-1, -1), (1, -1))):
        a = math.degrees(math.atan2(sx, sz))
        c = np.array([8 + sx * (hx - cut / 2), (y0 + y1 - STEP) / 2, 8 + sz * (hz - cut / 2)]) - rot(y=a) @ np.array([0, 0, deep / 2])
        out.append(El(c, (w, y1 - y0 - STEP, deep), rot(y=a), mat, 'south up', tag=tag))
        out[-1].true = True
    return out


def yoke():
    """Two legs and a round arch."""
    els, yc = slab(8, 5, 0, 2, 3, tag='foot'), YOKE
    r0, r1, w = LEG, LEG + 2, math.tan(math.radians(11.25))
    for s in (-1, 1):
        a, b, c, d = sorted((8 + s * r0, 8 + s * r1)), sorted((8 + s * 5.4, 8 + s * 8)), sorted((8 + s * 5.5, 8 + s * 8.1)), yc + r1 * w
        els += [box(*a, 2, d, 6.5, 9.5, 'copper', 'south north east west', tag='leg'),
                box(*b, 2, 4, 6, 10, 'copper', 'south north east west up', tag='shoe'),
                box(*c, yc - 1, yc, 6.1, 9.9, 'copper', 'south north east west up down', tag='collar')]
        for e in els[-3:]:
            e.true = True
    bars = kit.arc(yc, r0, r1, 6.5, 9.5, [22.5 * j for j in range(-3, 4)], 'copper', 'south north up down', tag='arch')
    for e in bars:
        e.h[0], e.true = r1 * w + 0.015, True
    els += bars + [box(6, 10, yc + r0 - 0.9, yc + r0 + 0.3, 6.2, 9.8, 'copper', 'south north east west down', tag='seat')]
    els[-1].true = True
    return els


def tones(P, L, N, tags):
    t = np.zeros(P.shape[:2])
    side = np.abs(N[..., 1]) < 0.5
    t += np.where(np.isin(tags, ('leg', 'arch', 'seat')), -1.0, 0)
    t += np.where(np.isin(tags, ('shoe', 'collar')), -0.3, 0)
    t += np.where((tags == 'leg') & side & (P[..., 1] < 5.2), -0.8, 0)
    t += np.where((tags == 'arch') & (N[..., 1] < -0.2), -0.7, 0)
    return t


def green(P, tags):
    n = np.sin(P[..., 0] * 2.1 + 1.3) + np.sin(P[..., 1] * 1.7 + P[..., 2])
    return (tags == 'shoe') & (P[..., 1] < 3) | (tags == 'collar') & (n > 0.4) | (tags == 'leg') & (P[..., 1] < 6) & (n > 0.2) | (tags == 'arch') & (n > 1.2)


# ------------------------------------------------------------------------------------------------ the bell's colours

class Small(big.Bell):
    def paint(self):
        cv, P, N, m = self.cv, self.cv.pos, self.cv.nrm, self.cv.mask
        get = lambda f, none, t=None: np.array([f(e) for e in self.els] + [none], t)[cv.owner]
        name = get(lambda e: e.name, '', object)
        row, col, fh, fw = cv.face_rc()
        S, Q, y = get(lambda e: e.side, np.eye(3)), P - get(lambda e: e.at, np.zeros(3)), P[..., 1]
        u, dy = (Q * S[..., :, 0]).sum(-1), Q[..., 1]
        L = np.einsum('...i,...ij->...j', P - get(lambda e: e.c, np.zeros(3)), get(lambda e: e.m, np.eye(3)))
        turn = (N * S[..., :, 2]).sum(-1)
        front, back, up, down = turn > 0.6, turn < -0.6, N[..., 1] > 0.6, N[..., 1] < -0.6
        r, first, last = np.hypot(u, dy), row == 0, row == fh - 1
        is_ = lambda *n: np.isin(name, n)
        soft = self.soft((4, 3), 0.17)
        lv = 3.9 + 0.35 * soft
        w = is_('barrel') & front
        lv = np.where(w, 4.3 + 0.3 * soft - 0.9 * (row < 1) - 0.4 * (row == 1), lv)
        lv = np.where(is_('shoulder'), 4.1 + 0.3 * soft + 0.6 * first - 0.8 * last, lv)
        lv = np.where(is_('cap'), 4.2 + 0.3 * soft - 0.7 * last + 0.4 * first, lv)
        lv = np.where(is_('neck'), 3.7, lv)
        w = is_('collar', 'band', 'rope', 'line')
        lv = np.where(w & front, 4.9 + 0.25 * soft + 0.6 * first - 0.8 * (last & ~first), lv)
        lv = np.where(w & up, 5.0, np.where(w & down, 3.1, lv))
        w = is_('lobe')
        lv = np.where(w & front, 4.7 + 0.4 * (dy > 1) - 0.6 * (dy < -1), np.where(w & back, 1.8, np.where(w, 2.8 + 0.8 * N[..., 1], lv)))
        w = is_('boss')
        lv = np.where(w & front, 5.0 + 0.9 * ((u < 0) & (dy > 0)) - 0.7 * ((u > 0) & (dy < 0)), np.where(w, 3.3 + 0.8 * N[..., 1], lv))
        w = is_('frame')
        lv = np.where(w & front, 5.1 + 0.7 * dy / 4.7, np.where(w, np.where((N * Q).sum(-1) > 0, 3.6 + 0.9 * N[..., 1], 1.9), lv))
        lv = np.where(is_('barrel') & down, 1.1, lv)
        lv = np.where(is_('middle') & front, 3.6 + 0.3 * soft - 1.0 * (row < fh - 2), np.where(is_('middle') & down, 1.2, lv))
        lv = np.where(is_('inner') & front, 4.4 + 0.3 * soft - 1.2 * (row < fh - 2), np.where(is_('inner') & back, 1.4, np.where(is_('inner') & down, 2.2, lv)))
        lv = np.where(is_('lid'), 0.4, np.where(is_('rod'), 3.0, lv))
        w = is_('plate') & (front | back)
        lv = np.where(w, 4.3 + 0.8 * (np.maximum(np.abs(u), np.abs(dy)) > 1.9) - 0.5 * ((r > 0.8) & (r < 1.6)), np.where(is_('plate'), 3.5 + 0.7 * N[..., 1], lv))
        dark = is_('lid') | is_('inner') & (back | down) | is_('barrel', 'middle') & down | is_('lobe') & back
        steep = is_('shoulder', 'cap')
        lv = lv + np.where(dark, 0, np.where(up, 0.1, np.where(steep, 0.5, 1.0)))
        steps = np.round(2 * lv).astype(int)
        cv.paint_ramp(fine(ROSE), m, 0, steps)
        blot = self.soft((3, 2), 0.24) > 0
        wet = is_('barrel') & front & (row == 0) & (self.soft((4, 9), 0.4) > 0) | is_('barrel', 'shoulder') & blot & (row > 0) & last | is_('lobe') & front
        cv.paint_ramp(fine(WORN), m & wet, 0, steps)
        cv.share_horizontal(0.45, 0.05, self.seed, m)
        cv.paint_ramp(fine(WORN), m & is_('dish'), 0, np.round(2 * (3.6 + 0.3 * soft - 0.7 * (r > 2.9))).astype(int))
        self.cut = np.zeros(m.shape, bool)
        for q in self.rects:
            h = kit.holes_of(self.els[q.cube.idx], q.pw, q.ph)
            if h is not None:
                self.cut[q.py:q.py + q.ph, q.px:q.px + q.pw] = h
        x_, y_ = np.abs(L[..., 0]), np.abs(L[..., 1])
        half, arm = get(lambda e: getattr(e, 'eight', (0, 0))[0], 0.0), get(lambda e: getattr(e, 'eight', (0, 0))[1], 0.0)
        face = np.abs((N * get(lambda e: e.m[:, 2], np.zeros(3))).sum(-1)) > 0.6
        self.cut |= (half > 0) & np.where(face, (np.minimum(np.abs(u), np.abs(dy)) > arm) & (np.abs(u) + np.abs(dy) > half + arm - 2.4),
                                         np.where(np.abs(N[..., 1]) > 0.6, np.abs(u), np.abs(dy)) > arm)
        self.cut |= is_('dish') & (r > 4.2)


def signs():
    """Two rows: lit, dark. 64 x 32."""
    sheet, uv = np.zeros((32, 64, 4), np.uint8), {}
    for i, (c, rows) in enumerate(SIGNS.items()):
        g = np.array([[ch == 'X' for ch in line] for line in rows])
        assert g.shape == (7, 7), (c, g.shape)
        col, (jj, ii) = np.array(hexes(big.SIGNS[c][0])[0]) * 255, np.mgrid[0:7, 0:7]
        near = np.zeros_like(g)
        for a in ((0, 1), (0, -1), (1, 0), (-1, 0)):
            near |= np.roll(g, a, (0, 1))
        disc = np.hypot(ii - 3, jj - 3) < 3.8
        tone = np.where(g[..., None], col * 0.62 + 255 * 0.38, np.where(near[..., None], col * 0.40, col * 0.24))
        x = 1 + 10 * i
        sheet[1:8, x:x + 7] = np.dstack([tone, np.where(disc, 255, 0)]).round()
        off = col * 0.34 + np.array([58, 44, 42]) * 0.55
        sheet[11:18, x:x + 7] = np.dstack([np.broadcast_to(off, (7, 7, 3)), np.where(g & disc, 255, 0)]).round()
        uv[c] = [[x / 4, 1 / 2, (x + 7) / 4, 8 / 2], [x / 4, 11 / 2, (x + 7) / 4, 18 / 2]]
    return sheet, uv


def files():
    b, t = Small(bell()).bake(), Thing('harmonizer_stand', yoke(), seed=3, extra=tones, patina=green, copper=ROSE)
    t.bake()
    sheet, uv = signs()
    tex = lambda n: {'textures': {'all': f'mcslime:block/{n}', 'particle': f'mcslime:block/{n}'}}
    out = {'textures/block/harmonizer_bell.png': b.rgba, 'textures/block/harmonizer_stand.png': t.rgba, 'textures/block/harmonizer_sign.png': sheet,
           'models/block/harmonizer_stand.json': t.models(yaws=(0.0,), shifts=(0,))[(0, 0)]}
    for p, els in b.parts.items():
        out[f'models/part/harmonizer_{p}.json'] = tex('harmonizer_bell') | {'elements': b.model(els, yaw=0.0)}
    stand = t.item(15.0)                                         # the item: as in the game, the stand and the sign as bright as their pictures
    k, show = 15.0 / 31.0, {q: stand[q] for q in ('parent', 'display')}
    lift, small = 8 / k - 15.5, lambda v: [num(8 + (v[0] - 8) * k, 4), num((v[1] + 8 / k - 15.5) * k, 4), num(8 + (v[2] - 8) * k, 4)]
    out['models/item/harmonizer_stand.json'] = stand
    out['models/item/harmonizer_bell.json'] = show | tex('harmonizer_bell') | {'elements': [e for els in b.parts.values() for e in b.model(els, yaw=0.0, k=k, lift=lift)]}
    for c, both in uv.items():
        for v, q in zip(('on', 'off'), both):
            a, z = [4.5, SIGN - 3.5, 13.5], [11.5, SIGN + 3.5, 13.8]
            face = {'faces': {'south': {'uv': [num(x, 4) for x in q], 'texture': '#all'}}}
            out[f'models/part/harmonizer_sign_{c}_{v}.json'] = tex('harmonizer_sign') | {'elements': [{'from': a, 'to': z} | face]}
            if v == 'on':
                out[f'models/item/harmonizer_sign_{c}.json'] = show | tex('harmonizer_sign') | {'elements': [{'from': small(a), 'to': small(z), 'light_emission': 15} | face]}
        even = lambda n: {'type': 'mcslime:evenly_lit', 'model': f'mcslime:item/{n}'}
        out[f'items/harmonizer_{c}.json'] = {'model': {'type': 'minecraft:composite', 'models': [
            even('harmonizer_stand'), {'type': 'minecraft:model', 'model': 'mcslime:item/harmonizer_bell'}, even(f'harmonizer_sign_{c}')]}}
        out[f'blockstates/harmonizer_{c}.json'] = {'variants': {
            f'active={a},facing={d}': {'model': 'mcslime:block/harmonizer_stand'} | ({'y': y} if y else {})
            for a in ('false', 'true') for d, y in (('south', 0), ('west', 90), ('north', 180), ('east', 270))}}
    return b, t, out


def tell(b, t):
    parts = [e for els in b.parts.values() for e in els]
    count = lambda els: f'{len(els)} boxes {sum(len(e.faces) for e in els)} faces'
    for p, els in b.parts.items():
        print(f'{p:6} {count(els)}, flicker {len(flicker(els))}')
    print(f'stand  {count(t.els)}, flicker {len(flicker(t.els))}; all together {count(t.els + parts)}, flicker {len(flicker(t.els + parts))}; sheets {t.tw}x{t.th}, {b.tw}x{b.th} {b.area():.0%}')


if __name__ == '__main__':
    b, t, out = files()
    tell(b, t)
    sys.exit(bool(save(out)) and '--check' in sys.argv)
