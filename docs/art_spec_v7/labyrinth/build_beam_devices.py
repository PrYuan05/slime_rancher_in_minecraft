"""SR2's light puzzle: the emitter (light_source), the projector (radiant_projector) and the receiver (light_orb): textures, block
models, block states and items.

Step 0:
  what      three devices of one puzzle. The emitter always shines: light comes out of a laughing slime's face. The projector
            takes light in with the glass ball at its back and throws it out of the dish in front. The receiver, a glass ball on
            a stone foot, opens a door when light reaches it.
  shape     SR2's own models, times 0.6 (9.6 px to SR2's metre): Mesh/energyBeam_emitter.glb and energyBeam_receiver.glb as they
            stand in zoneLabyrinthDreamland_B.glb, and gadgetEnergyBeamNode.glb. Its laserOrigin lies at the dish and its
            laserReceiveOrigin at the ball. At 0.6 those points are 0.51 and 0.84 blocks from the middle, the emitter's 0.39 and
            the glass ball's radius 0.42: what RadiantBeamNetwork has. The beam runs at the height of the upper block's middle,
            higher than SR2's at this size: the projector has a longer tube, the other two stand on a plinth.
  made of   emitter and receiver: the maze's pale lilac stone, bronze and glass. Projector: painted metal, cream and teal, with
            dark brown rims.
  colours   the projector's own icon and the recordings below. Rings, axle lamps and the emitter's face are always gold; the
            projector's ball, the receiver's glass and its triangles tell the state: red with no light, gold with it.
  like      a stage lamp in its yoke; a paper lantern of stone
  vanilla   lodestone (range of the stone), copper_bulb_lit and ochre_froglight (bodies that shine), lightning_rod
  frames    lit: play4 seg_006 0:48, 0:49, 1:27; play5 seg_003 0:58. Red: play4 seg_006 0:50, play5 seg_002 4:21.5
  not here  SR2's third look, blue: projectors that see each other but no emitter. The mod has no such light.

Usage: python -I -X utf8 docs/art_spec_v7/labyrinth/build_beam_devices.py [--check] [--to <an assets/mcslime folder>]
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sky_kit as kit  # noqa: E402
from sky_kit import STEP, El, Thing, arc, box, crystal, drop_unseen, euler, fine, flicker, hexes, holes_of, num, post, rot, save, staves  # noqa: E402

EYE = 24.0                                                      # the beam's height over the floor
STONE = hexes('#5d586b', '#6f6a7d', '#837e8f', '#9893a0', '#aca7b1', '#bebac2', '#cecbd0', '#dedadc', '#ece7e4')
CREAM = hexes('#7f747b', '#978b90', '#aea2a4', '#c4b9b7', '#d6ccc7', '#e4dbd4', '#efe7de', '#f8f2e9')
DARK = hexes('#1d161c', '#271d24', '#33272d', '#403136', '#4e3c40', '#5f4a4c', '#745c5b', '#8d7371')
TEAL = hexes('#123a4d', '#184b61', '#1e5e76', '#26728a', '#30879b', '#429dad', '#5fb5bf', '#8bcfd3')
POST = hexes('#41353c', '#504349', '#615257', '#736265', '#867474', '#9b8886', '#b39f9a', '#cbb8b0')
GOLD = hexes('#f0a445', '#f9bd63', '#ffd385', '#ffe5ac', '#fff2cf', '#fffae8')
RED = hexes('#a3213c', '#c1364b', '#db4d5c', '#ee6c6f', '#f98f8a', '#ffbbb0', '#ffdfd6')
VIOLET = hexes('#444a8b', '#5359a0', '#646cb4', '#7981c7', '#949ddb', '#bdc4ec', '#eff1ff')
LENS = hexes('#5f4433', '#7a5638', '#966c3e', '#b28549', '#cd9f58', '#e3ba70', '#f3d391', '#fde8b8')
BRONZE = hexes('#5e3c2c', '#7a4f33', '#98663b', '#b47f45', '#cd9a54', '#e2b66c', '#f2d190', '#fce8ba')
RAMPS = {'stone': STONE, 'cream': CREAM, 'dark': DARK, 'teal': TEAL, 'post': POST, 'lens': LENS, 'bronze': BRONZE}
LIGHT = {'on': GOLD, 'off': RED, 'item': VIOLET, '': GOLD}
GLOWS = ('gold', 'glow', 'lens')                        # drawn at full brightness


# ------------------------------------------------------------------------------------------------ shape

def turned(els, m, at):
    """els built round (0, 0, 0): turned by m and put at at. They remember that frame for the painter."""
    for e in els:
        e.c, e.m = m @ e.c + np.array(at, float), m @ e.m
        e.fr, e.at = m, np.array(at, float)
    return els


class Parts(list):
    def put(self, new, skin, name='', tag='', state='', **k):
        new = new[0] if isinstance(new, tuple) else new         # crystal() also tells how high it is
        for e in new if isinstance(new, list) else [new]:
            e.mat, e.skin, e.name, e.tag, e.state = 'metal', skin, name, tag, state     # one material for the kit, my own for the colours
            e.true = bool((np.abs(2 * e.h - np.round(2 * e.h)) > 1e-6).any())            # 16 texels a block on odd sizes too
            e.fr, e.at = getattr(e, 'fr', np.eye(3)), getattr(e, 'at', np.array([8.0, 0.0, 8.0]))
            for a, b in k.items():
                setattr(e, a, b)
            self.append(e)


def exact(els, r=0.0, n=0):
    """The sides of a round part, each just as wide as its neighbours leave it (r px from the axis to the flats of n sides; without
    them, what a crystal's side is cut to), so that no corners stand out all round."""
    for e in els[0] if isinstance(els, tuple) else els:
        e.h[0] = (r * math.tan(math.pi / n) if n else max(e.trim) / 2) + 0.03
    return els


def over(els):
    """The same boxes, each turned over and its faces renamed: a model's own boxes end at 32 px, turned ones do not."""
    for e in els:
        e.m = e.m @ rot(x=180)
        e.faces = [{'up': 'down', 'down': 'up', 'north': 'south', 'south': 'north'}.get(f, f) for f in e.faces]
        e.over = True
    return els


def top(x0, x1, y, z0, z1, **k):
    """A level face at y, drawn as the underside of a box turned over: a model's own boxes end at 32 px, turned ones do not."""
    return El(((x0 + x1) / 2, y - 0.5, (z0 + z1) / 2), (x1 - x0, 1, z1 - z0), rot(x=180), 'metal', 'down', **k)


def end8(r, y, more=0.0):
    """The flat end of an eight-sided part, r px from its axis to its flats, at height y: four strips across each other, each as wide as
    a side. Every one lies a hair higher than the last: were they lower, a gap would show inside the edge. Those on top have all four
    sides, or a gap would show under them. more: how far they stand out over sides that run straight on."""
    return [El((0, y - 0.5 + STEP * k, 0), (2 * r * math.tan(math.pi / 8), 1, 2 * (r + more)), rot(y=45 * k), 'metal',
               'up north south' + ' east west' * (k > 0)) for k in range(4)]


def lid(r, y):
    """Such an end with one level part to lay something on, the slime's face: a square without its corner texels, and two strips across
    under it that fill what is left of the corners."""
    t = 2 * r * math.tan(math.pi / 8)
    out = [box(-r, r, y - 1, y, -r, r, faces='up')]
    out[0].cap = True
    for k in (0, 1):
        out.append(El((0, y - 0.5 - STEP * (1 + k), 0), (t, 1, 2 * r), rot(y=45 + 90 * k), 'metal', 'up'))
        out[-1].keep = True                                     # drop_unseen knows nothing of the corners that paint() cuts
    return out


def dish():
    """The dish, open to +y, round (0, 0, 0) = the axle: SR2's three rings of light lie on its dark floor."""
    flat = lambda els: turned(els, rot(x=-90), (0, 0, 0))
    return ((exact(crystal(4.9, (3.3, 7.0), (4,), n=16, x=0, z=0)), 'teal', 'cone'),
            (exact(staves(6.0, 8.0, 6.5, 8.5, n=16, faces='south up down north', span=180, x=0, z=0), 8.0, 16), 'dark', 'rim'),
            (box(-6, 6, 6.2, 7.2, -6, 6, faces='up'), 'dark', 'floor'),
            (flat(exact(arc(0, 4.6, 5.8, 6.7, 7.7, [a * 22.5 for a in range(16)], faces='south', x=0.0), 5.8, 16)), 'gold', 'rings'),
            (flat(exact(arc(0, 2.5, 3.5, 6.7, 7.7, [a * 30 for a in range(12)], faces='south', x=0.0, step=30), 3.5, 12)), 'gold', 'rings'),
            ([El((0, 7.2 - STEP * k, 0), (2, 1, 2), rot(y=45 * k), 'metal', 'up') for k in (0, 1)], 'gold', 'rings'))


def projector():
    out, axle = Parts(), (8, EYE, 8)
    # the stand: a round foot, a tube in two lengths, a yoke
    out.put(exact(crystal(0, (7.0, 6.5), (4,), n=16)), 'cream', 'foot')
    out.put(exact(crystal(3.95, (6.5, 2.6), (4,), n=16)), 'cream', 'top')
    out.put(exact(staves(1.5, 2.6, 4.6, 10.6, n=8, faces='south up', span=180), 2.6, 8), 'dark', 'sleeve')
    out.put(exact(staves(1.0, 2.0, 10.2, 16.0, n=8, faces='south', span=180), 2.0, 8), 'post', 'tube')
    out.put(box(4.7, 11.3, 15.8, 17.2, 5, 11, faces='north south up down'), 'cream', 'sill')
    for s in (-1, 1):
        x0, x1 = sorted((8 + s * 2.7, 8 + s * 4.7))
        far, near = ('east', 'west') if s > 0 else ('west', 'east')
        out.put(box(x0, x1, 17.2, 24.88, 5, 11, faces='north south east west'), 'cream', 'arm')
        out.put(box(x0, x1, 24.88, 27.0, 7.12, 8.88, faces='up east west'), 'cream', 'arm')
        for k in (-1, 1):
            m = rot(x=k * 45.0) if k < 0 else rot(y=180) @ rot(x=-45.0)
            out.put(El(np.array([(x0 + x1) / 2, 25.94, 8 - k * 1.94]) - m @ np.array([0, 0, 0.8]), (2 - (3 + k) * STEP, 3, 1.6), m, 'metal', 'south east west'), 'cream', 'arm')
        m = rot(z=s * 45.0)
        out.put(El(np.array([8 + s * 4.0, 16.5, 8]) + m @ np.array([0, 0.5, 0]), (2, 1, 6 - 2 * STEP), m, 'metal', 'down north south'), 'cream', 'sill')
        a, b = sorted((8 + s * 4.7, 8 + s * 5.5))
        out.put(box(a, b, EYE - 2, EYE + 2, 6, 10, faces=f'{far} up down north south'), 'dark', 'knob')
        a, b = sorted((8 + s * 5.0, 8 + s * 6.0))
        out.put(box(a, b, EYE - 1, EYE + 1, 7, 9, faces=f'{far} up down north south'), 'gold', 'lamp')
    # the barrel and the ball's cup, to the back
    back = rot(x=-90)
    out.put(turned(exact(crystal(-4.95, (3.4, 3.4, 2.4), (8, 2), n=8, x=0, z=0))[0], back, axle), 'dark', 'barrel')
    out.put(turned(exact(crystal(4.75, (2.4, 4.1, 4.6), (2, 3), n=8, x=0, z=0))[0], back, axle), 'teal', 'cup')
    for state in ('off', 'on', 'item'):
        els, end = exact(crystal(8.0, (4.2, 4.2, 3.35, 1.9), (2, 2, 2), n=8, x=0, z=0))
        out.put(turned(els + end8(1.9, end), back, axle), 'glow', 'ball', state=state)
    # the dish, to the front or up
    for tag, m in (('level', rot(x=90)), ('up', np.eye(3))):
        for els, skin, name in dish():
            els = els[0] if isinstance(els, tuple) else els if isinstance(els, list) else [els]
            out.put(turned(over(els) if tag == 'up' and name == 'rim' else els, m, axle), skin, name, tag)
    out.put(turned(end8(3.4, 4.95, STEP), rot(x=90), axle), 'dark', 'lid', 'up')
    out.put(exact(staves(1.0, 2.6, 26.4, 29.0, n=8, faces='south', span=180), 2.6, 8), 'dark', 'neck', 'up')
    return out


TILT, EDGE = 19.3, 31.4                                         # how far the emitter's faces and its three edges lean back
FACE, RIDGE = 5.9, 8.9                                          # px from the upright line to them, at the beam's height
SIDE = 24.8                                                     # a face's sides, from its own upright line


def bars(half, foot, long, wide, deep, front, base=True):
    """Three bars round a triangle in the plane z = front: its sides pass (half, 0) and lean SIDE inwards; foot: the lower bar's
    foot. No two fronts lie in one plane."""
    out, t = [], math.radians(SIDE)
    for i, s in enumerate((1, -1)):
        c = np.array([half, 0.0]) + (foot + long * math.cos(t) / 2) * np.array([-math.tan(t), 1.0]) - wide / 2 * np.array([math.cos(t), math.sin(t)])
        out.append(El((s * c[0], c[1], front - i * STEP - deep / 2), (wide, long, deep), rot(z=s * SIDE), 'metal', 'south east west up down'))
    if base:
        w = 2 * math.floor(half - (foot + wide / 2) * math.tan(t) + 0.3)
        out.append(El((0, foot + wide / 2, front - 2 * STEP - deep / 2), (w, wide, deep), None, 'metal', 'south up down'))
    return out


def smile(z, deep):
    """SR2's laughing mouth, 4.4 px across: three plates along an arc with its middle above, whose lower corners meet, and a shorter one
    at each end that rounds it off. Plates that overlap lie STEP apart; its front is at z."""
    r0, r1, step, out = 2.45, 4.8, 18.0, []
    for a, r0, r1, wide, low in ((0, r0, r1, 0, 0), (step, r0, r1, 0, 1), (-step, r0, r1, 0, 1), (step * 1.5, 3.05, 4.25, 0.9, 2), (-step * 1.5, 3.05, 4.25, 0.9, 2)):
        t, r = math.radians(a), (r0 + r1) / 2
        out.append(El((r * math.sin(t), 3.2 - r * math.cos(t), z - STEP * low - deep / 2), (wide or 2 * r1 * math.tan(math.radians(step / 2)), r1 - r0, deep), rot(z=a), 'metal', 'south up down east west'))
    return out


def slime(out, m, at):
    """The laughing slime in the ring, as on SR2's emitter: a round face, two eyes that slant down outwards, a wide open mouth."""
    els, end = exact(crystal(0.6, (4.83, 4.83, 3.62), (1.6, 1.6), n=8, x=0, z=0))
    out.put(turned(els + lid(3.62, end), m @ rot(x=90), at), 'lens', 'face')
    for e in out[-len(els) - 3:]:
        e.fr = m
    out.put(turned(smile(end + 0.75, 0.8), m, at), 'glow', 'mouth')
    for s in (-1, 1):
        for k, (w, h) in enumerate(((0.8, 1.5), (1.2, 0.9))):
            out.put(turned([El((s * 2.8, 1.95, end - 0.6 - STEP * k), (w, h, 2.0), rot(z=s * 40.0), 'metal', 'south east west up down')], m, at), 'glow', 'eye')


def emitter():
    out = Parts()
    for k, yaw in enumerate((0, 120, -120)):
        turn = rot(y=yaw)
        m, at = turn @ rot(x=-TILT), np.array([8, EYE, 8]) + turn @ np.array([0, 0, FACE])
        out.put(turned(bars(6.9, -7.6, 18, 3, 3, 0.0), m, at), 'stone', 'rim')
        plate = El((0, 3, -2.6), (16, 16, 1), None, 'metal', 'south', trim=(1.03, 15.2))            # up into the cap: any shorter and the sky shows under it
        out.put(turned([plate], m, at), 'stone', 'plate' if k else 'back')
        if k:                                                   # the two sides: a triangle that shines, in a frame of its own
            out.put(turned(bars(4.45, -6.3, 16, 2, 1.6, -0.9), m, at), 'stone', 'lip')
            out.put(turned([El((0, 0.4, -2.1), (10, 10, 1), None, 'metal', 'south', trim=(1.0, 10.0))], m, at), 'glow', 'triangle')
        else:                                                   # the front: a ring round a slime's face
            out.put(turned(exact(arc(0, 5.0, 7.0, -1.0, 2.0, [a * 22.5 for a in range(16)], faces='south up down', x=0.0), 7.0, 16), m, at), 'stone', 'ring')
            slime(out, m, at)
        turn = rot(y=yaw + 180)
        m, at = turn @ rot(x=-EDGE), np.array([8, EYE, 8]) + turn @ np.array([0, 0, RIDGE])
        out.put(turned([El((0, 1.35, -1.5), (3, 19, 3), None, 'metal', 'south east west down')], m, at), 'stone', 'edge')
        # the foot's sides
        out.put(turned([box(-4.5, 4.5, 9.8, 16.8, 3.485, 5.485, faces='south')], rot(y=yaw), (8, 0, 8)), 'stone', 'panel')
        out.put(turned([box(-2.5, 2.5, 9.8, 16.8, 4.639, 6.639, faces='south')], rot(y=yaw + 180), (8, 0, 8)), 'stone', 'panel')
    els, end = exact(crystal(33.873 - 2.81, (3.75, 2.7), (3,), n=6))          # its foot lies inside the edges, which leave gaps from below
    out.put(els, 'stone', 'cap')
    for k in range(3):                                          # a hexagon is three strips across each other
        out.put(El((8, end - 0.5 + STEP * k, 8), (2 * 2.7 / math.sqrt(3), 1, 5.4), rot(y=60 * k) @ rot(x=180), 'metal', 'down north south' + ' east west' * (k > 0)), 'stone', 'cap')
    out.put(box(-3, 19, 16.9, 17.9, -3, 16, faces='down'), 'stone', 'under')
    out.put(post(8, 0, 9.8, 3.5, front=False), 'stone', 'plinth')
    out.put(box(0, 16, 8.2, 9.2, 0, 16, faces='up'), 'stone', 'fill')         # shows in the gaps at its corners, which lie a hair lower
    out[-1].keep = True
    return out


def receiver():
    out = Parts()
    out.put(exact(staves(4.4, 7.9, 0, 3.0, n=12, faces='south up', span=180), 7.9, 12), 'stone', 'step')
    out.put(exact(staves(1.0, 7.2, 2.6, 6.6, n=12, faces='south', span=180), 7.2, 12), 'stone', 'drum')
    y = 6.3
    out.put(exact(crystal(y, (7.2, 5.6, 4.3, 3.8, 4.9, 4.6), (6, 2, 2, 2, 1), n=12)), 'stone', 'foot')
    lip = 6.3 + sum(math.sqrt(n * n - d * d) for n, d in ((6, 1.6), (2, 1.3), (2, 0.5), (2, 1.1), (1, 0.3)))
    out.put(box(3, 13, lip - 1.3, lip - 0.3, 3, 13, faces='up'), 'stone', 'bowl')
    lean = math.degrees(math.asin(1.6 / 6))
    for state in ('off', 'on'):
        for k in range(4):                                      # it has no front: a panel on each of its four sides
            m = rot(y=90 * k) @ rot(x=-lean)
            at = np.array([8, y, 8]) + rot(y=90 * k) @ np.array([0, 0, 7.2])
            if state == 'on':
                out.put(turned(bars(4.9, 0.2, 10, 1, 2, 1.0), m, at), 'stone', 'frame')
            first = k == 0
            out.put(turned([El((0, 3.7, -0.2), (8, 6, 1), None, 'metal', 'south', trim=(1.51, 7.05))], m, at), 'glow', 'triangle', f'{state}_first' if first else state, state=state, **({} if first else {'like': f'{state}_first'}))
        # the sign in the glass: a pyramid that shines, so that every side sees SR2's triangle
        out.put(crystal(21.9, (2.5, 0.35), (5,), n=4)[0], 'glow', 'sign', state, state=state)
        lat = [math.radians(v) for v in (-65, -39, -13, 13, 39, 65)]
        els, _ = exact(crystal(EYE - 6.7 * math.sin(lat[-1]), [6.7 * math.cos(v) for v in lat], [3] * 5, n=8, x=0, z=0))
        for e in els:
            e.c = e.c + np.array([8, 0, 8])
        els.append(top(5, 11, EYE + 6.7 * math.sin(lat[-1]), 5, 11))
        els[-1].cap = True
        out.put(els, 'glass', 'glass', state, state=state)
    out.put(box(5, 11, 20.9, 22.1, 5, 11, faces='north south east west up down'), 'bronze', 'base')
    lean = math.degrees(math.atan(2.7 * math.sqrt(2) / 5.4))
    for k in range(4):
        m = rot(y=45 + 90 * k) @ rot(x=-lean)
        out.put(El(np.array([8, 21.6, 8]) + rot(y=45 + 90 * k) @ np.array([0, 0, 2.75 * math.sqrt(2)]) + m @ np.array([0, 3.2, -0.6]), (1.4 - 0.4 * (k // 2), 7, 1.4), m, 'metal', 'south east west north'), 'bronze', 'rib')
        m = rot(y=45 + 90 * k - 90)
        out.put(El(np.array([8, 24.9, 8]) + rot(y=45 + 90 * k) @ np.array([0, 0, 2.7]), (3, 3, 0.8 - 0.2 * (k // 2)), m @ rot(z=45), 'metal', 'south north'), 'bronze', 'loop')     # on its corner, half behind the edge: upright ones look like a face's eyes
    for k in (0, 1):
        out.put(El((8, 20.4, 8), (3, 3, 0.8 - 0.4 * k), rot(y=90 * k) @ rot(z=45), 'metal', 'south north'), 'bronze', 'loop')
    return out


# ------------------------------------------------------------------------------------------------ colour

class Device(Thing):
    def paint(self):
        cv, P, N, m = self.cv, self.cv.pos, self.cv.nrm, self.cv.mask
        get = lambda f, none, t=None: np.array([f(e) for e in self.els] + [none], t)[cv.owner]
        skin, name, state = (get(lambda e, k=k: getattr(e, k), '', object) for k in ('skin', 'name', 'state'))
        L = np.einsum('...i,...ij->...j', P - get(lambda e: e.at, np.zeros(3)), get(lambda e: e.fr, np.eye(3)))
        row, col, fh, fw = cv.face_rc()
        side = np.abs(N[..., 1]) < 0.75
        row = np.where(get(lambda e: getattr(e, 'over', False), False), fh - 1 - row, row)
        self.cut, self.alpha = np.zeros(m.shape, bool), np.full(m.shape, 255)
        for r in self.rects:
            h = holes_of(self.els[r.cube.idx], r.pw, r.ph)
            if h is not None:
                self.cut[r.py:r.py + r.ph, r.px:r.px + r.pw] = h
        lv = 3.8 + 1.5 * N[..., 1] - 0.35 * np.abs(N[..., 0]) + 0.45 * self.soft((5, 3), 0.18)
        # round parts: by the place on them and not by the side it is on, so that the sides' ends do not show where they meet
        along = get(lambda e: e.fr[:, 1], np.array([0.0, 1.0, 0.0]))
        out = P - get(lambda e: e.at, np.zeros(3))
        out = out - (out * along).sum(-1, keepdims=True) * along
        up = out[..., 1] / (np.linalg.norm(out, axis=-1) + 1e-9)
        lying, standing = np.isin(name, ('cone', 'cup', 'barrel', 'lid', 'rim')) & (skin != 'stone'), np.isin(name, ('sleeve', 'tube', 'foot', 'top', 'neck')) & (skin != 'stone')
        lv = np.where(lying | standing, 3.8 + 1.3 * np.where(lying, up, 0) + 0.45 * self.soft((5, 3), 0.12), lv)
        lv = lv + np.where(side & (row == 0) & (fh >= 3) & ~lying, 0.7, 0) - np.where(side & (row == fh - 1) & (fh >= 3) & ~lying, 0.7, 0)
        warm = np.zeros(m.shape)                                # the shining parts' colour on the stone beside them
        lv, warm = self.details(lv, warm, name, L, P, N, row, col, fh, fw, get(lambda e: e.fr, np.eye(3)))
        tab = np.abs((np.degrees(np.arctan2(P[..., 0] - 8, P[..., 2] - 8)) + 45) % 90 - 45) < 19       # wider than a side, so that no edge of one shows
        skin = np.where((name == 'foot') & (skin == 'cream') & (P[..., 1] < 1.9 + tab), 'dark', skin)
        skin = np.where((name == 'cup') & (row == 0) & (L[..., 1] > 7), 'dark', skin)
        skin = np.where((name == 'back') & (np.hypot(L[..., 0], L[..., 1]) < 5.4), 'bronze', skin)     # what shows round the face's edge
        for k, ramp in RAMPS.items():
            cv.paint_ramp(fine(ramp), m & (skin == k), 0, np.round(2 * lv).astype(int))
        cv.share_horizontal(0.45, 0.05, self.seed, m & np.isin(skin, list(RAMPS)) & (name != 'face'))
        w = np.round(np.clip(warm, 0, 0.6) * 6)[..., None] / 6
        cv.rgba[..., :3] = np.clip(cv.rgba[..., :3] * (1 - 0.35 * w) + np.array([1.0, 0.78, 0.45]) * w * 0.55, 0, 1)
        # what shines
        r = np.hypot(L[..., 0], L[..., 2])
        self.cut |= m & (name == 'floor') & (r > 6.95)
        cv.paint_ramp(GOLD, m & (name == 'rings'), 0, np.round(3.9 - 0.33 * r).astype(int))
        cv.paint_ramp(GOLD, m & (skin == 'gold') & (name != 'rings'), 0, np.round(3.4 + 0.9 * N[..., 1]).astype(int))
        for st, ramp in LIGHT.items():
            w = m & (skin == 'glow') & (state == st)
            if w.any():
                lv = self.glow(name, L, (N * along).sum(-1) > 0.9, row, fh)
                cv.paint_ramp(ramp, w, 0, np.round(lv * (len(ramp) - 1) / 5).astype(int))
        for st, ramp in LIGHT.items():
            w = m & (skin == 'glass') & (state == st)
            if w.any():
                Q = (P - np.array([8, EYE, 8])) / 6.7
                Q /= np.linalg.norm(Q, axis=-1, keepdims=True) + 1e-9
                spot = lambda x, y, z, wide: np.clip(1 - (1 - (Q * (np.array([x, y, z]) / math.sqrt(x * x + y * y + z * z))).sum(-1)) / wide, 0, 1)
                gleam = np.maximum.reduce([spot(a, 0.75, b, 0.075) for a, b in ((-0.5, 0.75), (0.75, 0.5), (0.5, -0.75), (-0.75, -0.5))])
                low = np.maximum.reduce([spot(a, -0.6, b, 0.05) for a, b in ((0.5, 0.75), (0.75, -0.5), (-0.5, -0.75), (-0.75, 0.5))])
                edge = np.abs(Q[..., 1]) > 0.8
                tone = np.where(gleam > 0.55, 3, np.where((gleam > 0.25) | (low > 0.45), 2, np.where(edge, 1, 0)))
                cv.paint_ramp([ramp[i] for i in (2, 3, 4, -1)], w, 0, tone)
                self.alpha[w] = np.array([158, 174, 194, 235] if st == 'on' else [92, 114, 145, 220])[tone][w]
                self.cut |= w & get(lambda e: getattr(e, 'cap', False), False) & (np.abs(P[..., 0] - 8) + np.abs(P[..., 2] - 8) > 4.1)
        cap = get(lambda e: getattr(e, 'cap', False), False)
        x, y = L[..., 0], L[..., 1]
        self.cut |= m & cap & (name == 'face') & (np.abs(x) + np.abs(y) > 4.6)
        a = np.abs(P[..., 0] - 8)
        self.cut |= m & (name == 'knob') & (np.abs(P[..., 1] - EYE) > 1) & (np.abs(P[..., 2] - 8) > 1)
        self.cut |= m & (name == 'fill') & (np.abs(P[..., 0] - 8) + np.abs(P[..., 2] - 8) > 11.5)
        self.cut |= m & (name == 'bowl') & (np.hypot(P[..., 0] - 8, P[..., 2] - 8) > 4.9)
        if (name == 'under').any():
            d = [P[..., 2] - 8, -0.5 * (P[..., 2] - 8) + 0.866 * a]
            self.cut |= m & (name == 'under') & ((d[0] > 7.9) | (d[1] > 10.6) | (-(P[..., 2] - 8) > 10.6) | (0.866 * a + 0.5 * -(P[..., 2] - 8) > 7.9))
        self.cut |= m & (name == 'loop') & (row == 1) & (col == 1)

    def details(self, lv, warm, name, L, P, N, row, col, fh, fw, frame):
        """Tones that belong to one part."""
        on = lambda *n: np.isin(name, n)
        lv = lv + np.where(on('ring'), 0.8, 0) - np.where(on('plate', 'back'), 1.5, 0) - np.where(on('lip'), 0.8, 0) + np.where(on('frame'), 0.5, 0)
        lv = lv - np.where(on('bowl'), 1.6, 0) - np.where(on('under'), 0.6, 0)
        lv = lv + np.where(on('panel', 'plinth') & (N[..., 1] < 0.5) & ((col == 0) | (col == fw - 1)), 0.5, 0)
        lv = lv - np.where(on('plinth') & (N[..., 1] < 0.5) & (row == 2), 1.3, 0) + np.where(on('plinth') & (N[..., 1] < 0.5) & (row == 3), 0.5, 0)
        lv = lv + np.where(on('arm', 'sill', 'top', 'foot'), 0.7, 0) + np.where(on('rim') & (P[..., 1] > 17), 0, 0)
        d = np.hypot(L[..., 0], L[..., 1] - 0.3)
        warm = warm + np.where(on('lip') & (L[..., 1] < 6.5), 0.55, 0) + np.where(on('plate'), np.clip(0.55 - 0.07 * np.abs(d - 4), 0, 0.5), 0)
        face = on('face')
        if face.any():
            n = np.einsum('...i,...ij->...j', N, frame)         # one tone to a facet: they are too small for more
            lv = np.where(face, 3.0 + 0.6 * n[..., 1] + 0.5 * (n[..., 2] > 0.9), lv)
        return lv, warm

    def glow(self, name, L, tip, row, fh):
        """0 to 5 for the shining parts. The ball has one tone all round to each of its rings, the lightest at its end."""
        ball = np.where(tip, 5.0, np.select([L[..., 1] < 10.02, L[..., 1] < 11.83], [2.0, 3.0], 4.0))
        tri = 4.4 - np.clip((row + 1) / np.maximum(fh, 1) - 0.35, 0, 1) * 1.6 - 0.10 * np.abs(L[..., 0])
        sign = 3.2 + 1.6 * (row + 0.5) / np.maximum(fh, 1)
        return np.select([name == 'ball', name == 'triangle', name == 'sign'], [ball, tri, sign], 4.4)


# ------------------------------------------------------------------------------------------------ files

def seen(els, looks):
    """Without the faces that show in none of the looks (each: which elements are there), and no pair in any of them that flickers.
    The states' own parts are the same boxes: what holds for those of state on holds for the others."""
    keep = {id(e): set() for e in els}
    for look in looks:
        some = [e for e in els if look(e)]
        bad = flicker(some)
        if bad:
            raise SystemExit(f'{len(bad)} pairs of faces would flicker: ' + '; '.join(f'{some[i].name} {f} / {some[j].name} {g} {a} px apart, {n} px2' for i, f, j, g, a, n in bad[:12]))
        had = [list(e.faces) for e in some]
        drop_unseen(some)
        for e, f in zip(some, had):
            keep[id(e)] |= set(e.faces)
            e.faces = f
    on = [e for e in els if e.state == 'on']
    for state in {e.state for e in els} - {'', 'on'}:
        some = [e for e in els if e.state == state]
        assert len(some) == len(on) and all(np.allclose(p.c, q.c) and np.allclose(p.h, q.h) for p, q in zip(on, some))
        keep.update((id(q), keep[id(p)]) for p, q in zip(on, some))
    for e in els:
        e.faces = [f for f in e.faces if f in keep[id(e)]]
    return Parts(e for e in els if e.faces)


def baked(name, els, looks, seed):
    t = Device(name, seen(els, looks), seed=seed)
    kept, kit.drop_unseen = kit.drop_unseen, lambda some, **k: some
    try:
        t.bake()
    finally:
        kit.drop_unseen = kept
    a = t.alpha.copy()
    for r in t.rects:                                           # the frame goes on with the face's edge
        at = np.s_[r.py - 1:r.py + r.ph + 1, r.px - 1:r.px + r.pw + 1]
        a[at] = a[np.ix_(r.py + np.clip(np.arange(-1, r.ph + 1), 0, r.ph - 1), r.px + np.clip(np.arange(-1, r.pw + 1), 0, r.pw - 1))]
    t.picture = t.rgba.copy()
    t.picture[..., 3] = np.where(t.rgba[..., 3] == 0, 0, a)
    return t


def model(t, pick, yaw=180.0, kind='cutout'):
    """The elements that pick takes, facing north (or yaw), as a block model."""
    whole = t.grid([(0, 0, 0)], yaw)[(0, 0, 0)]['elements']
    assert len(whole) == len(t.els)
    tex = f'mcslime:block/{t.name}'
    some = [{**j, **({'light_emission': 15} if e.skin in GLOWS or e.skin == 'glass' and e.state == 'on' else {})} for e, j in zip(t.els, whole) if pick(e)]
    return {'ambientocclusion': False, 'render_type': f'minecraft:{kind}', 'textures': {'0': tex, 'particle': tex}, 'elements': some}


def item(t, pick, size, turn, kind='cutout'):
    """The elements that pick takes, made as small as an item: size px at their longest; in the inventory 15 px, in the middle."""
    some = [(n, e) for n, e in enumerate(t.els) if pick(e)]
    p = np.concatenate([[e.c + e.m @ (e.h * (2 * np.array(s) - 1)) for s in np.ndindex(2, 2, 2)] for _, e in some])
    lo, hi = p.min(0), p.max(0)
    k, mid, els = size / (hi - lo).max(), (lo + hi) / 2, []
    for n, e in some:
        c, h, turns = 8 + k * (e.c - mid), k * e.h, [num(v) for v in euler(e.m)]
        j = {'from': [num(v, 4) for v in c - h], 'to': [num(v, 4) for v in c + h]}
        if any(turns):
            j['rotation'] = {'origin': [num(v, 4) for v in c], 'x': turns[0], 'y': turns[1], 'z': turns[2]}
        if e.skin in GLOWS:
            j['light_emission'] = 15
        j['faces'] = {f: {'uv': t.short(n, f, 0), 'texture': '#0'} for f in e.faces}
        els.append(j)
    show = lambda s, turn=(0, 0, 0), up=0: {'rotation': list(turn), 'translation': [0, up, 0], 'scale': [s, s, s]}
    seen = k * (p - mid).reshape(-1, 3) @ (rot(x=turn[0]) @ rot(y=turn[1])).T         # as the slot shows them
    a, b = seen.min(0)[:2], seen.max(0)[:2]
    s = 15 / (b - a).max()
    gui = {'rotation': list(turn), 'translation': [num(v, 3) for v in -s * (a + b) / 2] + [0], 'scale': [num(s, 4)] * 3}
    tex = f'mcslime:block/{t.name}'
    return {'parent': 'minecraft:block/block', 'gui_light': 'front', 'ambientocclusion': False, 'render_type': f'minecraft:{kind}',
            'display': {'gui': gui, 'ground': show(0.6, up=3), 'fixed': show(1.0, (0, 180, 0)), 'thirdperson_righthand': show(0.6, (75, 45, 0), 2.5), 'firstperson_righthand': show(0.6, (0, 45, 0))},
            'textures': {'0': tex, 'particle': tex}, 'elements': els}


TURN = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
BOTH = ('false', 'true')
at = lambda m, y=0: {'model': f'mcslime:block/{m}', **({'y': y} if y else {})}


def build(only=''):
    files = {}

    def tell(t, looks):
        for what, pick in looks.items():
            n = [e for e in t.els if pick(e)]
            print(f'{t.name} {what}: {len(n)} elements, {sum(len(e.faces) for e in n)} faces, sheet {t.tw}x{t.th}')

    if not only or only == 'projector':
        pick = lambda pose, state: lambda e: e.tag in ('', pose) and e.state in ('', state)
        t = baked('beam_projector', projector(), [pick('level', 'on'), pick('up', 'on')], 3)
        files['textures/block/beam_projector.png'] = t.picture
        for pose in ('level', 'up'):
            for way, yaw in (('', 180.0), ('_diagonal', 135.0)):
                for state in ('off', 'on'):
                    files[f'models/block/beam_projector/{pose}{way}_{state}.json'] = model(t, pick(pose, state), yaw)
        files['blockstates/radiant_projector.json'] = {'variants': {
            f'aim_up={u},diagonal={d},facing={f},lit={l}': at(f"beam_projector/{'up' if u == 'true' else 'level'}{'_diagonal' if d == 'true' else ''}_{'on' if l == 'true' else 'off'}", y)
            for u in BOTH for d in BOTH for f, y in TURN.items() for l in BOTH}}
        files['models/item/radiant_projector.json'] = item(t, pick('level', 'item'), 15.5, (12, -58, 0))
        tell(t, {'level': pick('level', 'on'), 'up': pick('up', 'on')})
    if not only or only == 'emitter':
        t = baked('beam_emitter', emitter(), [lambda e: True], 4)
        files['textures/block/beam_emitter.png'] = t.picture
        files['models/block/beam_emitter.json'] = model(t, lambda e: True)
        files['blockstates/light_source.json'] = {'variants': {f'facing={f}': at('beam_emitter', y) for f, y in TURN.items()}}
        files['models/item/light_source.json'] = item(t, lambda e: True, 16.0, (12, 28, 0))
        tell(t, {'': lambda e: True})
    if not only or only == 'receiver':
        solid = lambda state: lambda e: e.skin != 'glass' and e.state in ('', state)
        glass = lambda state: lambda e: e.skin == 'glass' and e.state == state
        t = baked('beam_receiver', receiver(), [solid('on'), lambda e: e.state in ('', 'on')], 6)
        files['textures/block/beam_receiver.png'] = t.picture
        for state in ('off', 'on'):
            files[f'models/block/beam_receiver/{state}.json'] = model(t, solid(state))
            files[f'models/block/beam_receiver/glass_{state}.json'] = model(t, glass(state), kind='translucent')
        files['blockstates/light_orb.json'] = {'multipart': [{'when': {'activated': a}, 'apply': at(f'beam_receiver/{m}')} for a, s in (('false', 'off'), ('true', 'on')) for m in (s, f'glass_{s}')]}
        files['models/item/light_orb.json'] = item(t, lambda e: e.state in ('', 'on'), 16.0, (12, 28, 0), 'translucent')
        tell(t, {'without glass': solid('on'), 'glass': glass('on')})
    for name in [f[12:-5] for f in files if f.startswith('models/item/')]:
        files[f'items/{name}.json'] = {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{name}'}}
    return files


if __name__ == '__main__':
    to = sys.argv[sys.argv.index('--to') + 1] if '--to' in sys.argv else None
    sys.exit(1 if save(build(sys.argv[sys.argv.index('--only') + 1] if '--only' in sys.argv else ''), to) and '--check' in sys.argv else 0)
