"""SR2's Nullifier, the gadget that holds an unstable wall open: textures, block models (idle and working), block state and item.

Step 0:
  what      a gadget on castors that the player puts down: a domed tray, a blue collar with two green lamps in front, a pale neck,
            a dark ring open at the top with a pale prong at each end, a ball in the ring. Beside an unstable wall it works: the
            ball shines, a wave stands between the prongs, and ring and prongs turn round the ball.
  shape     SR2's own model, gadgetHarmonizer.glb (that this is the Nullifier: its icon is what the user's hand holds as "Nullifier
            996", play5/seg_010 4:28). 3.32 m high, tray 1.59 m, ring 2.03 m wide, ball 1.18 m. Times 0.6 here: two blocks high
            and one block wide, so that one cell holds the model; the cell above it has to be free.
  made of   painted sheet metal and plastic: pale warm grey, dark violet for ring and bands, blue for the collar; soft shades and a
            lighter upper edge, no scratches. Lamps and buttons shine by themselves, always.
  colours   the icon's own (iconGadgetHarmonizer.png); the working ball from the recording
  like      an enamelled laboratory stand; a plasma ball
  vanilla   lodestone (range of the metal), beacon (a light body in a frame), sea_lantern (its soft light patches)
  frames    working: play5/seg_011 0:09.0, 0:09.6, 0:10.0, 0:32.4; idle: play5/seg_010 4:22.9, 4:28.4, 4:33.0
  not here  the rainbow light on the floor round it, and the film that stays on the edge of the opened wall

  moves     working, ring, prongs and the wave turn once in 4 s, clockwise seen from above: NullifierRenderer draws them from
            models/part/nullifier_arms(_lamp).json. Idle, all of it is block model and stands still

Usage: python -I -X utf8 docs/art_spec_v7/labyrinth/build_nullifier.py [--check] [--to <an assets/mcslime folder>]
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sky_kit as kit  # noqa: E402
from sky_kit import STEP, El, Thing, arc, box, crystal, fine, flicker, hexes, holes_of, rot, save, staves  # noqa: E402

SHELL = hexes('#7d7888', '#938e9b', '#aaa5ae', '#c0bbbf', '#d3cecd', '#e1ddd8', '#ece9e3', '#f5f3ee')
DARK = hexes('#17131f', '#1f1a2b', '#292337', '#342c45', '#403654', '#4f4364', '#625577', '#7b6c90', '#9687ab')
BLUE = hexes('#1d2a5c', '#263676', '#314592', '#3d57ae', '#4b6bc6', '#5f84d9', '#7ba1e8', '#9dbff3')
LAMP = hexes('#18a01c', '#25cf1d', '#39f526', '#6dff55', '#b4ff9c')
BALL = hexes('#0a69bd', '#0d86d2', '#12a3e4', '#22bef2', '#4ad6fa', '#8cebfe', '#c8f9ff', '#effeff')     # working
ICON = hexes('#3a66b8', '#4676c8', '#5186d4', '#58a2d8', '#5fb8dc', '#8fd3ea', '#d6f1fa', '#f6fdff')     # in hand and in the slot
GLASS = hexes('#7fa8dc', '#9dc3ec', '#c4e0f8', '#eef8ff')
CYAN = np.array([0.20, 0.84, 1.0])
BALL_Y, BALL_R, RING = 19.2, 5.8, (7.7, 9.7)


# ------------------------------------------------------------------------------------------------ shape

def chamfer(x, y, r, wide, thick, side):
    """One slanted plate of an arch round (y, z = 8) that runs along x: 2 px of it, r from the middle, to the front or the back."""
    m = rot(x=side * 45.0)
    return El(np.array([x, y, 8.0]) + m @ np.array([0.0, r - thick / 2, 0.0]), (wide, thick, 2), m, 'metal', 'up east west')


def parts():
    els = []

    def add(new, mat, tag, name=''):
        new = new[0] if isinstance(new, tuple) else new         # crystal() also tells how high it is
        for e in new if isinstance(new, list) else [new]:
            e.mat, e.skin, e.tag, e.name = 'metal', mat, tag, name        # one material for the kit, my own for the colours
            e.true = bool((np.abs(2 * e.h - np.round(2 * e.h)) > 1e-6).any())     # 16 texels a block on odd sizes too
            els.append(e)

    for k in range(4):                                          # castors, on the diagonals
        a = 45 + 90 * k
        c = rot(y=a) @ np.array([0.0, 0.0, 5.2]) + np.array([8, 1.6, 8])
        add(El(c, (2, 3.2, 3), rot(y=a), 'dark', 'south east west'), 'dark', 'foot', 'castor')
    add(crystal(2.4, (7.5, 6.8, 3.2), (2, 4), n=16), 'shell', 'foot', 'tray')
    add(staves(2.6, 3.62, 5.6, 8.6, n=8, faces='south up', span=180), 'blue', 'foot', 'collar')
    # the neck: a block with an arched top, its arch running from front to back
    add(box(5.5, 10.5, 8.0, 12.7, 5.5, 10.5, faces='north south east west'), 'shell', 'foot', 'neck')
    add(box(5.5 + 2 * STEP, 10.5 - 2 * STEP, 12.2, 14.2, 7.0, 9.0, faces='north south east west up'), 'shell', 'foot', 'neck')
    add([chamfer(8.0, 11.7, 2.5, 5 - 2 * STEP, 1.1, s) for s in (-1, 1)], 'shell', 'foot', 'neck')
    for x in (6.5, 8.5):
        add(box(x, x + 1, 8.6, 10.6, 10.3, 11.3, faces='south east west'), 'lamp', 'foot', 'lamp')
        add(box(x, x + 1, 10.6, 11.6, 10.3, 11.3, faces='south east west up'), 'dark', 'foot', 'hood')
    ring = [s * a for a in (45.0, 67.5, 90.0, 112.5, 135.0, 157.5) for s in (1, -1)]
    add(arc(BALL_Y, *RING, 7.0, 9.0, ring, faces='south north up down', inset=STEP), 'dark', 'arms', 'ring')
    for s in (1, -1):
        x0, x1 = sorted((8 + s * 3.7, 8 + s * 5.7))
        into = 'west' if s > 0 else 'east'
        add(box(x0, x1, 23.6, 30.6, 6.0, 10.0, faces='north south east west down'), 'shell', 'arms', 'prong')
        add(box(x0 + 0.32, x1 - 0.32, 29.8, 31.8, 7.0, 9.0, faces='north south east west up'), 'shell', 'arms', 'prong')
        add([chamfer((x0 + x1) / 2, 29.8, 2.0, 2 - 0.32, 1.0, k) for k in (-1, 1)], 'shell', 'arms', 'prong')
        # the button in the prong, sticking in towards the wave
        for w, h, d in ((3, 2, 1.2), (2, 3, 1.0)):
            a, b = sorted((8 + s * 3.7, 8 + s * (3.7 - d)))
            add(box(a, b, 29.5 - h / 2, 29.5 + h / 2, 8 - w / 2, 8 + w / 2, faces=f'{into} north south up down'), 'lamp', 'arms', 'button')
    lat = [math.radians(v) for v in (-60, -30, 0, 30, 60)]
    add(crystal(BALL_Y - BALL_R * math.sin(lat[-1]), [BALL_R * math.cos(v) for v in lat], [3] * 4, n=8, phase=0.0), 'ball', 'ball', 'ball')
    add(El((8, BALL_Y + BALL_R * math.sin(lat[-1]) - 0.5, 8), (6, 1, 6), None, 'ball', 'up'), 'ball', 'ball', 'cap')
    return els


# ------------------------------------------------------------------------------------------------ colour

GLEAMS = [(-0.45, 0.62, 0.64, 1.0), (0.45, 0.62, -0.64, 1.0), (0.5, -0.45, 0.74, 0.45), (-0.5, -0.45, -0.74, 0.45)]
BLOBS = [(0.35, 0.15, 0.92), (-0.75, -0.1, 0.65), (0.95, 0.3, 0.1), (0.1, -0.6, 0.8), (-0.9, 0.35, -0.2), (-0.3, 0.05, -0.95), (0.7, -0.35, -0.6), (0.0, 0.95, 0.3), (0.55, 0.5, 0.65)]


def near(Q, spots, wide):
    """How much a point of the ball (Q, its direction) lies in one of the spots, 0 to 1."""
    out = np.zeros(Q.shape[:-1])
    for x, y, z, *s in spots:
        d = np.array([x, y, z]) / math.sqrt(x * x + y * y + z * z)
        out = np.maximum(out, (s[0] if s else 1.0) * np.clip(1 - (1 - (Q * d).sum(-1)) / wide, 0, 1))
    return out


class Device(Thing):
    look = 'idle'                                               # idle, lit or item

    def paint(self):
        cv, P, N, m = self.cv, self.cv.pos, self.cv.nrm, self.cv.mask
        get = lambda f, none, t=None: np.array([f(e) for e in self.els] + [none], t)[cv.owner]
        mat, name = get(lambda e: e.skin, '', object), get(lambda e: e.name, '', object)
        row, col, fh, fw = cv.face_rc()
        side = np.abs(N[..., 1]) < 0.75
        lv = 3.7 + 1.5 * N[..., 1] - 0.35 * np.abs(N[..., 0]) + 0.45 * self.soft((5, 3), 0.18)
        lv = lv + np.where(side & (row == 0) & (fh >= 3), 0.7, 0) - np.where(side & (row == fh - 1) & (fh >= 3), 0.7, 0)
        far = np.hypot(P[..., 0] - 8, P[..., 2] - 8)
        # the tray: a dark foot, a wide pale band, a dark line where the dome begins; the castors' forks are pale, the wheels dark
        dark = (mat == 'dark') & ~((name == 'castor') & (row <= 1))
        dark |= (name == 'tray') & ((P[..., 1] < 3.3) | ((far > 5.9) & (P[..., 1] > 4.3)))
        shell = ((mat == 'shell') | (name == 'castor')) & ~dark
        lv = lv - np.where(name == 'castor', 1.2, 0) + np.where((name == 'tray') & ~dark, 0.35, 0) - np.where((name == 'ring') & (N[..., 1] < -0.3), 0.3, 0)
        for ramp, w in ((SHELL, shell), (DARK, dark), (BLUE, mat == 'blue')):
            cv.paint_ramp(fine(ramp), m & w, 0, np.round(2 * lv).astype(int))
        cv.share_horizontal(0.45, 0.05, self.seed, m & (shell | dark | (mat == 'blue')))
        if self.look == 'lit':                                  # the ball's and the wave's light on what stands round them
            g = np.zeros(m.shape)
            for p, s, reach in (((8, BALL_Y, 8), 1.0, 7.5), ((8, 29.5, 8), 0.75, 4.0)):
                d = np.array(p, float) - P
                ln = np.linalg.norm(d, axis=-1) + 1e-6
                g += s * np.clip((d * N).sum(-1) / ln * 0.85 + 0.15, 0, 1) / (1 + (ln / reach) ** 2)
            g = np.round(np.clip(g * 1.25, 0, 0.85) * 5)[..., None] / 5
            w = m & (shell | dark | (mat == 'blue'))
            c = cv.rgba[..., :3]
            c[w] = np.clip(c * (1 - 0.35 * g) + CYAN * g * (0.30 + 0.45 * c.max(-1, keepdims=True)), 0, 1)[w]
        w = m & (mat == 'lamp')
        cv.paint_ramp(LAMP, w, 0, np.round(2.2 + 1.2 * (N[..., 1] > 0.5) - 1.0 * (N[..., 1] < -0.5) + np.where(side & (row == 0), 0.8, 0) - np.where(side & (row == fh - 1), 0.5, 0)).astype(int))
        self.alpha = np.full(m.shape, 255)
        w = m & (mat == 'ball')
        Q = (P - np.array([8, BALL_Y, 8])) / BALL_R
        Q = Q / (np.linalg.norm(Q, axis=-1, keepdims=True) + 1e-9)
        gleam, blob = near(Q, GLEAMS, 0.10), near(Q, BLOBS, 0.13)
        if self.look == 'lit':
            cv.paint_ramp(BALL, w, 0, np.round(2.3 + 1.3 * Q[..., 1] + 2.1 * blob ** 0.7 + 3.4 * gleam + 0.6 * self.soft((3, 2), 0.2)).astype(int))
        elif self.look == 'item':
            cv.paint_ramp(ICON, w, 0, np.round(1.9 + 1.5 * Q[..., 1] + 1.6 * np.clip(np.abs(Q[..., 1]) - 0.55, 0, 1) + 5.5 * gleam + 0.4 * self.soft((3, 2), 0.2)).astype(int))
        else:
            edge = np.clip((np.abs(Q[..., 1]) - 0.80) / 0.2, 0, 1)
            line = (np.abs(Q[..., 1] - 0.42 - 0.18 * Q[..., 0]) < 0.055) & (gleam < 0.2)      # a faint reflection of the room across the glass
            tone = np.where(gleam > 0.55, 3, np.where((gleam > 0.2) | line, 2, np.where(edge > 0.4, 1, 0)))
            cv.paint_ramp(GLASS, w, 0, tone)
            self.alpha[w] = np.array([46, 84, 120, 205])[tone][w]
        self.cut = (name == 'cap') & (np.abs(P[..., 0] - 8) > 2) & (np.abs(P[..., 2] - 8) > 2)
        for r in self.rects:
            h = holes_of(self.els[r.cube.idx], r.pw, r.ph)
            if h is not None:
                self.cut[r.py:r.py + r.ph, r.px:r.px + r.pw] = h
                if self.look == 'idle' and self.els[r.cube.idx].name == 'ball':      # glass over glass where two sides meet: half as thick there
                    for y in range(r.ph):
                        kept = np.flatnonzero(~h[y])
                        a = self.alpha[r.py + y, r.px:r.px + r.pw]
                        a[kept[[0, -1]]] = np.maximum(27, a[kept[[0, -1]]] * 0.55)

    def sheet(self, look):
        """The picture with that look: same places, other colours."""
        self.look = look
        self.cv.rgba[...] = 0
        kept, kit.pack = kit.pack, lambda cubes, els: (self.rects, self.tw, self.th)
        try:
            self.bake()
        finally:
            kit.pack = kept
        a = self.alpha.copy()
        for r in self.rects:                                    # the frame goes on with the face's edge
            at = np.s_[r.py - 1:r.py + r.ph + 1, r.px - 1:r.px + r.pw + 1]
            a[at] = a[np.ix_(r.py + np.clip(np.arange(-1, r.ph + 1), 0, r.ph - 1), r.px + np.clip(np.arange(-1, r.pw + 1), 0, r.pw - 1))]
        out = self.rgba.copy()
        out[..., 3] = np.where(out[..., 3] == 0, 0, a)
        return out


# ------------------------------------------------------------------------------------------------ files

def build():
    els = parts()
    bad = flicker(els)
    if bad:
        raise SystemExit(f'{len(bad)} pairs of faces would flicker: {bad[:4]}')
    t = Device('nullifier', els, seed=5).bake()
    files = {f'textures/block/nullifier{end}.png': t.sheet(look) for end, look in (('', 'idle'), ('_lit', 'lit'), ('_item', 'item'))}
    whole = t.models(yaws=(180.0,), shifts=(0,))[(0, 0)]['elements']
    assert len(whole) == len(t.els)
    for e, j in zip(t.els, whole):
        if e.skin == 'lamp':
            j['light_emission'] = 15
    tex = lambda n: {'0': f'mcslime:block/{n}', 'particle': f'mcslime:block/{n}'}
    head = lambda n, kind: {'ambientocclusion': False, 'render_type': f'minecraft:{kind}', 'textures': tex(n)}
    of = lambda tag, lamps=None: [j for e, j in zip(t.els, whole) if e.tag == tag and lamps in (None, e.skin == 'lamp')]
    d = 'models/block/nullifier/'
    for tag in ('foot', 'arms'):
        files[f'{d}{tag}.json'] = {**head('nullifier', 'cutout'), 'elements': of(tag)}
    files[f'{d}foot_lit.json'] = {'parent': 'mcslime:block/nullifier/foot', 'textures': tex('nullifier_lit')}
    # while it works NullifierRenderer draws the arms, turning; the lamps apart, for they shine
    files['models/part/nullifier_arms.json'] = {**head('nullifier_lit', 'cutout'), 'elements': of('arms', False)}
    files['models/part/nullifier_arms_lamp.json'] = {**head('nullifier_lit', 'cutout'), 'elements': of('arms', True)}
    files[f'{d}ball.json'] = {**head('nullifier', 'translucent'), 'elements': of('ball')}
    files[f'{d}ball_lit.json'] = {**head('nullifier_lit', 'cutout'), 'elements': [{**j, 'light_emission': 15} for j in of('ball')]}
    turn = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    files['blockstates/nullifier.json'] = {'multipart': [
        {'when': {'facing': f, 'lit': lit}, 'apply': {'model': f'mcslime:block/nullifier/{p}', **({'y': y} if y else {})}}
        for lit, names in (('false', ('foot', 'arms', 'ball')), ('true', ('foot_lit', 'ball_lit'))) for f, y in turn.items() for p in names]}
    item = t.item(15.0, (15, 25, 0))
    item['textures'] = tex('nullifier_item')
    item['gui_light'] = 'front'
    for e, j in zip(t.els, item['elements']):
        j.pop('shade_direction_override', None)
        if e.skin == 'lamp':
            j['light_emission'] = 15
    files['models/item/nullifier.json'] = item
    faces = sum(len(e.faces) for e in t.els)
    print(f'{len(t.els)} elements, {faces} faces, sheet {t.tw}x{t.th}, 0 flickering pairs')
    return files


if __name__ == '__main__':
    to = sys.argv[sys.argv.index('--to') + 1] if '--to' in sys.argv else None
    sys.exit(1 if save(build(), to) and '--check' in sys.argv else 0)
