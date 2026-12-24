"""The Labyrinth's great bell: the parts that LabyrinthBigBellRenderer draws and swings, their texture and the item's models.

Step 0:
  what      SR2's DiscordantBell (labySwitchBell), one in every zone's bell room. It hangs from the ceiling; whatever is thrown at
            it rings it, and the zone's sign lights up in the round frame on its front.
  shape     SR2's own model as it stands in zoneLabyrinthCorePath.glb, at 70 % (11.2 px to SR2's metre), measured from its walls laid
            flat: three bells one inside the other. The outer one has eight round lobes, each with a boss on it, and a thick rope in
            waves over them; the middle one a rope in six waves; the inner one six lobes. Three plates hang on rods below them.
            SR2's loop at the top is a neck here: in the Waterworks bell room a round plate holds the bell under the ceiling.
  made of   old bronze, brown with a rose tinge, green in some hollows; half shining
  colours   SR2's model under even light: barrel #9d7460, cap #c19172, bosses #ae7a67, the middle bell #8d6157, the bosses' rings grey
            green; in the recording #ac736f on the barrel. The ramp is the Labyrinth's copper gate's and geyser's (sky_kit.COPPER), so
            that they look like one metal; it stands a tone lighter here, for the game darkens every upright side.
  like      a Japanese temple bell: bands, bosses, a rope pattern
  vanilla   bell (how the light runs over it), cut_copper and exposed_copper (steps between tones)
  frames    sr2_capture/last_bell_room.jpg (the Sky's golden bell room), waterworks_ref/06_room_bell.jpg (SR2's model)

In px from the low north-west corner of the bell's main block, the axis at 8, 8, the front to the north, from y 9 to 108:
  part_models/labyrinth_big_bell_seat                  stands still
  part_models/labyrinth_big_bell_{upper,middle,lower}  swing round (8, 100, 8)
  part_models/labyrinth_big_bell_sign_<colour>         swings with the upper one, coloured already; only while it is lit (in SR2 a dark one
                                                shows the bare round plate)
The game shades these parts by the way each side faces (N and S 0.74, E and W 0.5, down 0.4), so the texture holds no such light.
The parts reach past the -16 to 32 px of the game's own models, so they lie in part_models/ (PartModel.large), not under models/.
The items are the whole bell made small, each with its zone's sign lit: item/labyrinth_big_bell and item/labyrinth_big_bell_sign_<colour>.
There the sign is three times as large as on the bell, or nobody could tell the five apart in a slot.

Usage: python -I -X utf8 docs/art_spec_v7/labyrinth/build_big_bell.py [--check] [--to <an assets/mcslime folder>]
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sky_kit as kit  # noqa: E402
from sky_kit import AX, COPPER, PATINA, STEP, El, Thing, crystal, drop_unseen, fine, flicker, hexes, num, rot, save  # noqa: E402

NAME = 'labyrinth_big_bell'
WORN = (np.asarray(COPPER, float) * 0.4 + np.asarray(PATINA, float) * 0.6).tolist()       # bronze with a thin green skin
# colour name in the code: (the zone's light, its sign 9 x 9)
SIGNS = {
    'gold': ('#59ff4f', ('..XXXXX..', '.X.....X.', '...XXX...', 'XX.X.X.XX', 'X.XX.XX.X', 'XX.X.X.XX', '...XXX...', '.X.....X.', '..XXXXX..')),
    'blue': ('#498dff', ('.........', 'X...X...X', 'XX.XXX.XX', '.XXX.XXX.', '.........', 'X...X...X', 'XX.XXX.XX', '.XXX.XXX.', '.........')),
    'red': ('#fb7423', ('...X.....', '...XX....', '..X..X...', '.X....X.X', 'X..XX.X.X', 'X.X...X.X', 'X..XXX..X', '.X.....X.', '..XXXXX..')),
    'violet': ('#964fff', ('...XXX...', '.XX.X....', '.X.X.....', 'X..X.....', 'X..X....X', 'X...X..XX', '.X...XX.X', '.XX...XX.', '...XXX...')),
    'emerald': ('#ffd60a', ('...XXXX..', '.XX....X.', '.X.....XX', 'X...X.X.X', 'X..X.X..X', 'X.X.....X', 'XX.....X.', 'XX...XX..', 'XXXXX....')),
}


# ------------------------------------------------------------------------------------------------ shape

def flat(r, n):
    """How wide a side of n is, r px from the axis."""
    return 2 * r * math.tan(math.pi / n)


class Parts(list):
    def put(self, els, name, share=4, **k):
        """share: after so many sides round the bell the texture comes again."""
        seen = {}
        for e in els:
            e.mat, e.name, e.sub = 'metal', name, getattr(e, 'sub', '')
            e.k = getattr(e, 'k', 0)
            e.key = (name, e.sub, e.k % share, tuple(np.round(2 * e.h, 3)))
            e.true = bool((np.abs(2 * e.h - np.round(2 * e.h)) > 1e-6).any())
            e.side, e.at = getattr(e, 'side', np.eye(3)), getattr(e, 'at', e.c.copy())
            for a, b in k.items():
                setattr(e, a, b)
            seen[e.sub] = seen.get(e.sub, 0) + 1
            self.append(e)


def on(a, k, c, size, faces, turn=0.0, at=None, sub='', n=16):
    """A box on the side that looks a degrees round from the front: c = right of its middle, height, out from the axis."""
    s = rot(y=a)
    e = El(s @ np.array(c, float) + AX, size, s @ rot(z=turn), 'metal', faces)
    e.side, e.at, e.k, e.sub = s, s @ np.array(c if at is None else at, float) + AX, k, sub
    return e


def ring(r, deep, y0, y1, faces, n=16):
    """Upright plates round the axis, r px to their fronts, each as wide as its neighbours leave it. Every other one is a hair lower,
    so that no two tops lie in one plane."""
    return [on(360 / n * k, k, (0, (y0 + y1) / 2 - STEP * (k % 2), r - deep / 2), (flat(r, n) + 0.03, y1 - y0, deep), faces) for k in range(n)]


def cone(y, r0, r1, length, n=16):
    """A round slope from r0 at height y up to r1. Its sides are cut to what their neighbours leave them."""
    els = crystal(y, (r0, r1), (length,), n=n)[0]
    for k, e in enumerate(els):
        e.h[0] = max(e.trim) / 2 + 0.03
        e.side, e.at, e.k = rot(y=360 / n * k), e.c.copy(), k
    return els


def wave(r, deep, n, full, mid, high, faces):
    """A thick rope in waves: level at height full on every odd side, and on the even ones between them sloping at 45 degrees to a short
    level piece at height mid. The slopes stand a hair back: their fronts must not lie in one plane with the level piece's, nor their ends
    show in front of the next side's."""
    out, half, over, end = [], flat(r, n) / 2, 0.8, high / 2 * math.tan(math.pi / 8)
    x1, dy = half - over, full - mid
    x0 = x1 - abs(dy)
    for k in range(n):
        a = 360 / n * k
        if k % 2:
            out.append(on(a, k, (0, full, r - deep / 2), (2 * (half + over), high, deep), faces + ' east west', sub='full'))
            continue
        out.append(on(a, k, (0, mid, r - deep / 2), (2 * (x0 + end), high, deep), faces, sub='mid'))
        for s in (-1, 1):
            turn = s * math.copysign(45, dy)
            more = 0.3 / math.sqrt(8)                           # at its outer end only, or the two would cross in the middle
            out.append(on(a, k, (s * ((x0 + x1) / 2 + more), (full + mid) / 2 + math.copysign(more, dy), r - 0.3 - deep / 2), (abs(dy) * math.sqrt(2) + 0.3, high, deep), faces, turn, sub=f'slope{s}'))
    return out


def eight(a, k, y, r, half, t, deep, inside=True, x=0.0, free=False):
    """An eight-sided plate, half px from its middle to its upright and level edges, which are t px long, its front r px from the axis: a
    square cut down to a cross with a filled middle, so that its texels never reach a slanted edge, and two strips across, just as deep
    but a hair further back, that make those. On a plate that hangs free they are thinner instead, so that both its faces show whole.
    2 half and t are both even or both odd: the cuts run between texels."""
    back = ' north' * inside
    out = [on(a, k, (x, y, r - deep / 2), (2 * half, 2 * half, deep), 'south east west up down' + back, sub='plate')]
    out[0].eight = (half, t / 2)
    for j, s in enumerate((-1, 1)):
        d = STEP * (1 + j)
        out.append(on(a, k, (x, y, r - deep / 2 - d * (not free)), ((half - t / 2) * math.sqrt(2) + 0.03, (2 * half + t) / math.sqrt(2), deep - 2 * d * free), 'south up down' + back, 45 * s, sub=f'strip{s}'))
        out[-1].keep = True                                     # drop_unseen knows nothing of the corners that paint() cuts
    return out


def lobe(a, k, y, r, half, t, deep, down):
    """The lower part of such a plate, y the height of its whole's middle: it hangs from the wall as if it were the wall going on, so its
    front lies just behind the wall's and it is cut off down px over its foot, a little over the wall's lower edge."""
    long, at = (2 * half + t) / math.sqrt(8), (0, y, r)
    out = [on(a, k, (0, y - half + down / 2, r - deep / 2), (2 * half, down, deep), 'south north east west up down', at=at, sub='plate')]
    out[0].eight = (half, t / 2)
    for j, s in enumerate((-1, 1)):
        c = (s * long / math.sqrt(8), y - long / math.sqrt(8), r - STEP * (1 + j) - deep / 2)
        out.append(on(a, k, c, ((half - t / 2) * math.sqrt(2) + 0.03, long, deep), 'south north down', 45 * s, at, f'strip{s}'))
        out[-1].keep = True
    return out


def boss(a, k, y, r, size, deep):
    e = on(a, k, (0, y, r - deep / 2), (size, size, deep), 'south east west up down')
    e.blunt = size / 2 if size > 4 else 0
    return [e]


def hoop(y, r0, r1, z0, z1, angles, faces='south up down', first=0):
    """Bars on the front, round the point y px up: from r0 to r1 from it. Every other one is a hair thinner."""
    out = []
    for j, a in enumerate(angles):
        d, t, m = STEP * ((j + first) % 2), math.radians(a), (r0 + r1) / 2
        e = on(0, j, (m * math.sin(t), y + m * math.cos(t), (z0 + z1) / 2), (2 * r1 * math.tan(math.radians(11.25)) + 0.03, r1 - r0, z1 - z0 - 2 * d), faces, -a, (0, y, z1))
        out.append(e)
    return out


def bell():
    """{part: its boxes}. The front looks to +z here; the files are turned."""
    seat, up, mid, low = Parts(), Parts(), Parts(), Parts()
    odd16, even12 = [k for k in range(16) if k % 2], [k for k in range(12) if k % 2 == 0]

    seat.put(ring(14, 7, 105, 108, 'south down'), 'seat')
    seat.put([on(0, 0, (0, 106.4, 0), (15, 2, 15), 'down')], 'seat')

    # the outer bell: neck, cap, a ring, the shoulder, two bands, the barrel
    up.put(cone(100.65, 8.5, 4.8, 6), 'neck')
    up.put(cone(96.9, 15.4, 8.4, 8), 'cap')
    up.put(ring(17.8, 3, 94.2, 97.2, 'south up down'), 'collar')
    up.put(cone(82.3, 22.1, 17.0, 13), 'shoulder')
    up.put(ring(24.2, 3, 78.6, 82.6, 'south up down'), 'band')
    up.put(ring(23.8, 2, 75.2, 77.2, 'south up down'), 'line')
    up.put(ring(22.8, 9.8, 51.4, 79.4, 'south down'), 'barrel')
    up.put(wave(24.8, 2.6, 16, 61, 58, 3, 'south up down'), 'wave')
    for i, k in enumerate(odd16):
        a = 22.5 * k
        up.put(lobe(a, i, 52.8, 22.6, 7, 6, 3, 6), 'lobe', 2)
        up.put(eight(a, i, 52.8, 24.8, 5, 4, 2.4, False), 'medal', 2)
        up.put(boss(a, i, 52.8, 25.6, 6, 0.9), 'boss', 2)
    # on its front the round frame of the sign and the strap under it
    up.put(hoop(79, 4.6, 7.5, 21.5, 26.2, [22.5 * j for j in range(16)]), 'frame', 16)
    up.put([on(0, 0, (0, 79, 24.1), (10, 10, 1), 'south')], 'dish')
    up.put(hoop(64, 4.9, 7.3, 21.5, 25.3, [101.25 + 22.5 * j for j in range(8)]), 'strap', 16)
    for s in (-1, 1):
        up.put([on(0, 0, (6.1 * s, 70, 23.4), (2.4, 12, 3.8 - 4 * STEP), 'south east west', at=(0, 64, 25.3), sub=f'leg{s}')], 'strap', 16)

    # the middle bell: only its foot shows
    mid.put(ring(17.5, 7, 43.9, 53.9, 'south down', 12), 'wall')
    mid.put(wave(18.7, 2.4, 12, 42.5, 45.2, 3, 'south up down north'), 'wave2')

    # the inner bell, hollow, and what hangs in it
    low.put(ring(13.9, 2, 36.2, 47.2, 'south north down', 12), 'inner')
    low.put([on(0, 0, (0, 46.5, 0), (24, 1, 24), 'down')], 'lid')
    for i, k in enumerate(even12):
        a = 30 * k
        low.put(lobe(a, i, 36.9, 13.7, 6, 4, 2.5, 6), 'lobe2', 2)
        low.put(eight(a, i, 36.9, 15.6, 4, 4, 2.3, False), 'medal2', 2)
        low.put(boss(a, i, 36.9, 16.4, 4, 0.9), 'boss2', 2)
    for i, (x, z, a, y) in enumerate(((-4.3, 3.3, -54, 15.4), (5.2, 2.7, 36, 21.2), (-0.3, -4.4, 160, 26.4))):
        s = rot(y=a)
        c = s.T @ np.array([x, 0, z])                           # the plate's middle seen from its own front
        low.put(eight(a, i, y, c[2] + 0.9, 5.5, 5, 1.8, x=c[0], free=True), 'plate', 3)
        low.put([on(a + 90, i, tuple(rot(y=90).T @ np.array([c[0], y + 6, c[2]])), (3, 4, 1), 'south north east west up down', sub='link')], 'link', 3)
        low.put([on(a, i, (c[0], (y + 8 + 46.2) / 2, c[2]), (1, 46.2 - y - 8, 1), 'south north east west')], 'rod', 3)
    return {'seat': seat, 'upper': up, 'middle': mid, 'lower': low}


# ------------------------------------------------------------------------------------------------ colours

class Bell(Thing):
    """All parts' boxes on one sheet: those with the same key share their places on it."""

    def __init__(self, parts, seed=5):
        self.parts, self.seed, self.masters = {}, seed, {}
        for name, els in parts.items():
            self.parts[name] = drop_unseen(els)
        faces = {}
        for els in self.parts.values():
            for e in els:
                faces.setdefault(e.key, []).extend(f for f in e.faces if f not in faces.get(e.key, []))
                self.masters.setdefault(e.key, e)
        self.els, self.of = [], {}
        for key, e in self.masters.items():
            m = El(e.c, 2 * e.h, e.m, e.mat, ' '.join(faces[key]), e.trim)
            for a in ('name', 'sub', 'k', 'side', 'at', 'true', 'eight', 'blunt'):
                if hasattr(e, a):
                    setattr(m, a, getattr(e, a))
            self.of[key] = len(self.els)
            self.els.append(m)

    def bake(self):
        cubes = kit.sb.parse_mc_model({'elements': [e.json() for e in self.els]})
        self.rects, self.tw, self.th = kit.pack(cubes, self.els)
        self.cv = kit.sb.ScreenSpaceCanvas(cubes, self.rects, self.tw, self.th)
        self.paint()
        c, known = self.cv.rgba[..., :3], self.cv.mask.copy()
        for r in self.rects:                                    # the frame goes on with the face's edge, cut or not
            at = np.s_[r.py - 1:r.py + r.ph + 1, r.px - 1:r.px + r.pw + 1]
            edge = np.ix_(r.py + np.clip(np.arange(-1, r.ph + 1), 0, r.ph - 1), r.px + np.clip(np.arange(-1, r.pw + 1), 0, r.pw - 1))
            c[at], self.cut[at], known[at] = c[edge], self.cut[edge], True
        while not known.all():
            for ax, d in ((0, 1), (0, -1), (1, 1), (1, -1)):
                k, n = np.roll(known, d, ax), np.roll(c, d, ax)
                new = k & ~known
                c[new], known[new] = n[new], True
        self.rgba = np.dstack([np.clip(np.round(c * 255), 0, 255), np.where(self.cut, 0, 255)]).astype(np.uint8)
        self.uv = {}
        for r in self.rects:
            w, h = kit.sb.face_size(r.cube, r.face) if self.els[r.cube.idx].true else (r.pw, r.ph)
            x, y = r.px + (r.pw - w) / 2, r.py + (r.ph - h) / 2
            self.uv[(r.cube.idx, r.face)] = [num(v, 4) for v in (x / self.tw * 16, y / self.th * 16, (x + w) / self.tw * 16, (y + h) / self.th * 16)]
        return self

    def paint(self):
        cv, P, N, m = self.cv, self.cv.pos, self.cv.nrm, self.cv.mask
        get = lambda f, none, t=None: np.array([f(e) for e in self.els] + [none], t)[cv.owner]
        name, sub = get(lambda e: e.name, '', object), get(lambda e: e.sub, '', object)
        row, col, fh, fw = cv.face_rc()
        S, Q, y = get(lambda e: e.side, np.eye(3)), P - get(lambda e: e.at, np.zeros(3)), P[..., 1]
        u, dy = (Q * S[..., :, 0]).sum(-1), Q[..., 1]           # from the middle of the round thing it belongs to: right, up
        L = np.einsum('...i,...ij->...j', P - get(lambda e: e.c, np.zeros(3)), get(lambda e: e.m, np.eye(3)))
        turn = (N * S[..., :, 2]).sum(-1)
        front, back, up, down = turn > 0.6, turn < -0.6, N[..., 1] > 0.6, N[..., 1] < -0.6
        r, first, last = np.hypot(u, dy), row == 0, row == fh - 1
        is_ = lambda *n: np.isin(name, n)
        soft, fleck = self.soft((5, 3), 0.17), self.soft((3, 2), 0.10)
        lv = 3.9 + 0.35 * soft

        # the smooth walls: darker under what stands out over them
        w = is_('barrel') & front
        lv = np.where(w, 4.1 + 0.35 * soft - 1.2 * (y > 74.2) - 0.6 * ((y > 73.2) & (y <= 74.2)) - 0.5 * ((y > 62) & (y < 64)) - 0.5 * ((r < 6.1) & (y < 59)), lv)
        w = is_('shoulder')
        lv = np.where(w, 4.0 + 0.35 * soft + 0.6 * (row < 2) - 0.8 * last + 0.6 * (1 - row / np.maximum(fh, 1)), lv)
        lv = np.where(is_('cap'), 4.1 + 0.35 * soft - 0.7 * last + 0.4 * first, lv)
        lv = np.where(is_('neck'), 4.3 - 0.9 * ((col == 0) | (col == fw - 1)) + 0.5 * first, lv)
        # what stands out: a light upper edge, a dark lower one
        w = is_('collar', 'band', 'line', 'seat', 'wave', 'wave2')
        lv = np.where(w & front, 4.8 + 0.25 * soft + 0.8 * first - 1.0 * last, lv)
        lv = np.where(w & up, 5.0, np.where(w & down, 3.2, lv))
        far = np.hypot(P[..., 0] - 8, P[..., 2] - 8)
        lv = np.where(is_('seat') & down, 3.4 + 0.4 * soft + 0.9 * (far > 13) - 1.0 * ((far > 10.6) & (far < 11.7)) + 0.5 * ((far > 9.6) & (far <= 10.6)), lv)
        # lobes, their round bosses, the plates on the rods
        rim = np.maximum(np.maximum(np.abs(u), np.abs(dy)), (np.abs(u) + np.abs(dy)) / math.sqrt(2))      # from the middle, for eight sides
        for n, big, med in (('lobe', 7, 5), ('lobe2', 6, 4)):
            w = is_(n)
            lv = np.where(w & front, 4.1 + 0.35 * soft + 0.4 * ((rim > big - 1.05) & (dy < -1)) - 0.5 * (rim < med + 1.0), lv)
            lv = np.where(w & ~front & ~back, 2.6 - 0.9 * N[..., 1], np.where(w & back, 1.7 + 0.5 * ((rim > big - 1.1) & (dy < 0)), lv))
        for n, big in (('medal', 5), ('medal2', 4)):
            w = is_(n)
            lv = np.where(w & front, np.where(rim > big - 1.3, 5.0 + 0.8 * dy / big, 2.2), np.where(w, 3.5 + 1.0 * N[..., 1], lv))
        w = is_('boss', 'boss2')
        lv = np.where(w & front, 4.6 + 0.5 * np.clip(np.round(dy / 1.6), -1, 1) + 0.7 * ((np.abs(u) < 1.1) & (dy > 0.4) & (dy < 1.6)), np.where(w, 3.3 + 0.8 * N[..., 1], lv))
        lv = np.where(is_('boss2') & front & (np.abs(u) > 1) & (np.abs(dy) > 1), 3.4, lv)
        w = is_('plate') & (front | back)
        hole = (np.abs(L[..., 0]) < 1.1) & (dy > 2.4) & (dy < 4.6) & (sub == 'plate')
        lv = np.where(w, 4.1 + 0.3 * soft + 0.8 * (rim > 4.45) - 0.7 * ((r > 2.6) & (r < 3.7)) + 0.4 * (r < 1.6), np.where(is_('plate'), 3.5 + 0.7 * N[..., 1], lv))
        w0 = w & hole
        lv = np.where(w0, 0.8, lv)
        lv = np.where(is_('rod'), 3.0 + 0.6 * (row % 6 == 0), np.where(is_('link'), 4.3, lv))
        # the sign's frame and the strap under it
        w = is_('frame')
        lv = np.where(w & front, 5.0 + 0.8 * dy / 7.5 + 0.5 * (r > 6.6) - 0.9 * (r < 5.6), np.where(w, np.where((N * Q).sum(-1) > 0, 3.6 + 0.9 * N[..., 1], 1.9), lv))
        w = is_('strap')
        mid = np.abs(np.where(dy > 0, np.abs(u), r) - 6.1)
        lv = np.where(w & front, 4.9 - 0.6 * (mid > 0.7) + 0.2 * soft, np.where(w, 3.0 + 0.7 * N[..., 1], lv))
        # inside: the deeper the darker
        lv = np.where(is_('barrel', 'wall') & down, 1.0 + 0.7 * (far > 21.4) * is_('barrel'), lv)
        lv = np.where(is_('wall') & front, 2.6 + 0.4 * soft - 0.7 * (y > 47), lv)
        lv = np.where(is_('wave2') & back, 1.8, lv)
        lv = np.where(is_('wave2') & up, 3.0, lv)                 # seen from above only through the gaps between the lobes
        lv = np.where(is_('inner') & front, 3.8 + 0.35 * soft - 1.2 * (y > 41.5), lv)
        lv = np.where(is_('inner') & back, np.clip(2.1 - 0.17 * (y - 36), 0.5, 2.1), np.where(is_('inner') & down, 2.0, lv))
        lv = np.where(is_('lid'), 0.4, lv)
        dark = is_('lid') | is_('inner') & (back | down) | is_('barrel', 'wall') & down | is_('lobe', 'lobe2', 'wave2') & back | w0
        steep = is_('shoulder', 'cap', 'neck')
        lv = lv + np.where(dark, 0, np.where(up, 0.1, np.where(steep, 0.5, 1.0)))
        steps = np.round(2 * lv).astype(int)
        cv.paint_ramp(fine(COPPER), m, 0, steps)
        # green where water stands: in the row under the bands, over the rope's low places, on the bosses' rings
        run, blot = self.soft((5, 40), 0.33) > 0, self.soft((4, 2), 0.24) > 0
        wet = is_('barrel') & front & (y > 73.2) & (y < 75.2) & run | is_('shoulder') & last & (self.soft((6, 40), 0.3) > 0)
        wet |= is_('barrel') & front & (y > 60) & (y < 66) & blot | is_('shoulder') & (row < 3) & blot | is_('lobe') & front & (dy > 0) & (rim > 5.9) & blot
        wet |= is_('medal') & (rim > 3.7) | is_('medal2') & (rim > 2.7)
        cv.paint_ramp(fine(WORN), m & wet, 0, steps)
        cv.share_horizontal(0.45, 0.05, self.seed, m)
        w = is_('dish')
        cv.paint_ramp(fine(WORN), m & w, 0, np.round(2 * (3.9 + 0.4 * soft - 0.9 * (r > 3.9) - 0.5 * (dy > 2.8))).astype(int))

        # what is cut away
        self.cut = np.zeros(m.shape, bool)
        for q in self.rects:
            h = kit.holes_of(self.els[q.cube.idx], q.pw, q.ph)
            if h is not None:
                self.cut[q.py:q.py + q.ph, q.px:q.px + q.pw] = h
        half, arm, blunt = get(lambda e: getattr(e, 'eight', (0, 0))[0], 0.0), get(lambda e: getattr(e, 'eight', (0, 0))[1], 0.0), get(lambda e: getattr(e, 'blunt', 0.0), 0.0)
        x_, y_ = np.abs(L[..., 0]), np.abs(L[..., 1])
        face = np.abs((N * get(lambda e: e.m[:, 2], np.zeros(3))).sum(-1)) > 0.6
        side = np.where(np.abs((N * get(lambda e: e.m[:, 0], np.zeros(3))).sum(-1)) > 0.6, y_, x_)       # along a side: from its middle
        self.cut |= (half > 0) & np.where(face, (np.minimum(np.abs(u), np.abs(dy)) > arm) & (np.abs(u) + np.abs(dy) > half + arm - 2.4),
                                         np.where(np.abs(N[..., 1]) > 0.6, np.abs(u), np.abs(dy)) > np.where(up & is_('lobe', 'lobe2'), half, arm))
        self.cut |= (blunt > 0) & np.where(face, x_ + y_ > 2 * blunt - 1.6, side > blunt - 0.8)
        self.cut |= is_('link') & face & (x_ < 0.6) & (y_ < 1.1)

    def model(self, els, yaw=180.0, k=1.0, lift=0.0):
        out = []
        for e in els:
            j = e.json(yaw=yaw)
            j.pop('shade_direction_override', None)
            j['faces'] = {f: {'uv': self.uv[(self.of[e.key], f)], 'texture': '#all'} for f in e.faces}
            if k != 1.0 or lift:
                g = lambda v: [num(8 + (v[0] - 8) * k, 4), num((v[1] + lift) * k, 4), num(8 + (v[2] - 8) * k, 4)]
                j['from'], j['to'] = g(j['from']), g(j['to'])
                if 'rotation' in j:
                    j['rotation']['origin'] = g(j['rotation']['origin'])
            out.append(j)
        return out


def signs():
    """The five lit signs' own sheet, 64 x 16, one beside the other."""
    sheet, uv = np.zeros((16, 64, 4), np.uint8), {}
    for i, (c, (rgb, rows)) in enumerate(SIGNS.items()):
        g = np.array([[ch == 'X' for ch in line] for line in rows])
        assert g.shape == (9, 9), (c, g.shape)
        col, (jj, ii) = np.array(hexes(rgb)[0]) * 255, np.mgrid[0:9, 0:9]
        near = np.zeros_like(g)
        for a in ((0, 1), (0, -1), (1, 0), (-1, 0)):
            near |= np.roll(g, a, (0, 1))
        tone = np.where(g[..., None], col * 0.62 + 255 * 0.38, np.where(near[..., None], col * 0.40, col * 0.24))
        sheet[1:10, 1 + 12 * i:10 + 12 * i] = np.dstack([tone, np.where(g | (np.hypot(ii - 4, jj - 4) < 4.7), 255, 0)]).round()
        uv[c] = [(1 + 12 * i) / 4, 1, (10 + 12 * i) / 4, 10]
    return sheet, uv


def files():
    b = Bell(bell()).bake()
    tex = lambda n=NAME: {'textures': {'all': f'mcslime:block/{n}', 'particle': f'mcslime:block/{n}'}}
    out = {f'textures/block/{NAME}.png': b.rgba}
    for p, els in b.parts.items():
        out[f'part_models/{NAME}_{p}.json'] = tex() | {'elements': b.model(els)}
    out[f'models/block/{NAME}.json'] = {'textures': {'particle': f'mcslime:block/{NAME}'}}       # both blocks': nothing but the dust of breaking
    sheet, uv = signs()
    out[f'textures/block/{NAME}_sign.png'] = sheet
    k, lift = 0.156, 8 / 0.156 - (9.4 + 108) / 2                 # 15.5 px high, its middle in the slot's
    small = lambda v: [num(8 + (v[0] - 8) * k, 4), num((v[1] + lift) * k, 4), num(8 + (v[2] - 8) * k, 4)]
    show = {'parent': 'minecraft:block/block', 'display': {
        'gui': {'rotation': [14, 200, 0], 'scale': [1, 1, 1]}, 'fixed': {'rotation': [0, 180, 0], 'scale': [1, 1, 1]}, 'ground': {'translation': [0, 3, 0], 'scale': [0.6, 0.6, 0.6]},
        'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.6, 0.6, 0.6]}, 'firstperson_righthand': {'rotation': [0, 200, 0], 'translation': [0, 1, 0], 'scale': [0.7, 0.7, 0.7]}}}
    out[f'models/item/{NAME}.json'] = show | tex() | {'elements': [e for els in b.parts.values() for e in b.model(els, k=k, lift=lift)]}
    for c in SIGNS:
        plate = {'from': [3.5, 74.5, 8 - 24.9], 'to': [12.5, 83.5, 8 - 24.1], 'faces': {'north': {'uv': [num(v, 4) for v in uv[c]], 'texture': '#all'}}}
        out[f'part_models/{NAME}_sign_{c}.json'] = tex(f'{NAME}_sign') | {'elements': [plate]}
        out[f'models/item/{NAME}_sign_{c}.json'] = show | tex(f'{NAME}_sign') | {'elements': [plate | {'from': small([8 - 13.5, 74 - 13.5, 8 - 30]), 'to': small([8 + 13.5, 74 + 13.5, 8 - 29.2]), 'light_emission': 15}]}
        out[f'items/{NAME}_{c}.json'] = {'model': {'type': 'minecraft:composite', 'models': [{'type': 'minecraft:model', 'model': f'mcslime:item/{NAME}'}, {'type': 'mcslime:evenly_lit', 'model': f'mcslime:item/{NAME}_sign_{c}'}]}}
    return b, out


def tell(b):
    n = f = 0
    for p, els in b.parts.items():
        n, f = n + len(els), f + sum(len(e.faces) for e in els)
        print(f'{p:8} {len(els):4} boxes {sum(len(e.faces) for e in els):4} faces, flicker {len(flicker(els))}')
    every = [e for els in b.parts.values() for e in els]
    print(f'{"all":8} {n:4} boxes {f:4} faces, flicker {len(flicker(every))}; sheet {b.tw} x {b.th}, {b.area():.0%} full')
    return every


if __name__ == '__main__':
    bake, made = files()
    tell(bake)
    off = save(made, *([Path(sys.argv[sys.argv.index('--to') + 1])] if '--to' in sys.argv else []))
    sys.exit('--check' in sys.argv and bool(off))
